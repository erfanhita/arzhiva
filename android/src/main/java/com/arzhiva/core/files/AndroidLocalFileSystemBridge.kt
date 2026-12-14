package com.arzhiva.core.files

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.arzhiva.domain.storage.DeviceFileCategory
import com.arzhiva.providers.local.JvmLocalFileSystemBridge
import com.arzhiva.providers.local.LocalFileEntry
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Android local filesystem bridge supporting internal shared storage, standard public folders,
 * mounted SD/USB storage volumes, and `content://` SAF document trees.
 */
class AndroidLocalFileSystemBridge(
    private val context: Context,
    storagePaths: AppStoragePaths
) : JvmLocalFileSystemBridge(storagePaths) {

    override suspend fun roots(customRootPath: String?, includeHidden: Boolean): List<LocalFileEntry> =
        withContext(Dispatchers.IO) {
            if (!customRootPath.isNullOrBlank()) {
                return@withContext if (customRootPath.startsWith("content://")) {
                    list(customRootPath, includeHidden)
                } else {
                    val dir = File(customRootPath)
                    if (dir.isDirectory) list(dir.absolutePath, includeHidden) else emptyList()
                }
            }
            val entries = linkedMapOf<String, LocalFileEntry>()
            val primary = Environment.getExternalStorageDirectory()
            if (primary != null && primary.isDirectory) {
                listOf(
                    Environment.DIRECTORY_DOWNLOADS to "Downloads",
                    Environment.DIRECTORY_DCIM to "Camera (DCIM)",
                    Environment.DIRECTORY_PICTURES to "Pictures",
                    Environment.DIRECTORY_DOCUMENTS to "Documents",
                    Environment.DIRECTORY_MOVIES to "Movies",
                    Environment.DIRECTORY_MUSIC to "Music"
                ).forEach { (dirName, label) ->
                    val folder = File(primary, dirName)
                    if (folder.isDirectory) {
                        entries[folder.absolutePath] = folder.toLocalEntry("").copy(name = label)
                    }
                }
                entries[primary.absolutePath] = primary.toLocalEntry("").copy(name = "Internal Storage")
            }

            // Secondary volumes (SD Card / USB OTG) via StorageManager
            val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
            storageManager?.storageVolumes?.forEach { volume ->
                val dir = runCatching { volume.directory }.getOrNull()
                if (dir != null && dir.isDirectory && !entries.containsKey(dir.absolutePath)) {
                    val label = volume.getDescription(context)?.takeIf { it.isNotBlank() } ?: dir.name
                    entries[dir.absolutePath] = dir.toLocalEntry("").copy(name = label)
                }
            }

            // Persisted SAF document trees
            context.contentResolver.persistedUriPermissions.forEach { perm ->
                if (perm.isReadPermission) {
                    val doc = DocumentFile.fromTreeUri(context, perm.uri)
                    if (doc != null && doc.exists() && doc.isDirectory) {
                        val uriStr = perm.uri.toString()
                        entries[uriStr] = LocalFileEntry(
                            path = uriStr,
                            parentPath = "",
                            name = doc.name ?: "External Folder",
                            isDirectory = true,
                            sizeBytes = 0L,
                            modifiedAt = doc.lastModified()
                        )
                    }
                }
            }
            entries.values.toList()
        }

    override suspend fun list(path: String, includeHidden: Boolean): List<LocalFileEntry> =
        if (path.startsWith("content://")) {
            withContext(Dispatchers.IO) {
                val doc = DocumentFile.fromTreeUri(context, Uri.parse(path))
                    ?: DocumentFile.fromSingleUri(context, Uri.parse(path))
                    ?: throw IOException("Cannot open SAF URI: $path")
                doc.listFiles()
                    .filter { includeHidden || !(it.name ?: "").startsWith(".") }
                    .sortedWith(compareBy<DocumentFile>({ !it.isDirectory }, { (it.name ?: "").lowercase() }))
                    .map { child ->
                        LocalFileEntry(
                            path = child.uri.toString(),
                            parentPath = path,
                            name = child.name ?: "item",
                            isDirectory = child.isDirectory,
                            sizeBytes = if (child.isFile) child.length() else 0L,
                            modifiedAt = child.lastModified()
                        )
                    }
            }
        } else {
            super.list(path, includeHidden)
        }

    override suspend fun openRead(path: String, offset: Long): InputStream =
        if (path.startsWith("content://")) {
            withContext(Dispatchers.IO) {
                val stream = context.contentResolver.openInputStream(Uri.parse(path))
                    ?: throw IOException("Unable to read SAF URI: $path")
                if (offset > 0L) {
                    var remaining = offset
                    while (remaining > 0L) {
                        val skipped = stream.skip(remaining)
                        if (skipped <= 0L) break
                        remaining -= skipped
                    }
                }
                stream
            }
        } else {
            super.openRead(path, offset)
        }

    override suspend fun delete(path: String): Boolean =
        if (path.startsWith("content://")) {
            withContext(Dispatchers.IO) {
                DocumentFile.fromSingleUri(context, Uri.parse(path))?.delete() == true
            }
        } else {
            super.delete(path)
        }

    override suspend fun exists(path: String): Boolean =
        if (path.startsWith("content://")) {
            withContext(Dispatchers.IO) {
                DocumentFile.fromTreeUri(context, Uri.parse(path))?.exists() == true ||
                    DocumentFile.fromSingleUri(context, Uri.parse(path))?.exists() == true
            }
        } else {
            super.exists(path)
        }

    override suspend fun scanByCategory(
        customRootPath: String?,
        category: DeviceFileCategory,
        includeHidden: Boolean,
        limit: Int
    ): List<LocalFileEntry> = withContext(Dispatchers.IO) {
        if (category == DeviceFileCategory.FOLDERS) {
            return@withContext roots(customRootPath, includeHidden)
        }
        if (!customRootPath.isNullOrBlank()) {
            val customDir = File(customRootPath)
            val extCanonical = storagePaths.externalStorageRoot?.let {
                runCatching { it.canonicalPath }.getOrNull()
            }
            val customCanonical = runCatching { customDir.canonicalPath }.getOrNull()
            val isDefaultExternal = extCanonical != null && extCanonical == customCanonical
            if (!isDefaultExternal) {
                if (customDir.isDirectory) {
                    return@withContext scanDirectoriesByCategory(
                        roots = listOf(customDir),
                        category = category,
                        includeHidden = includeHidden,
                        limit = limit
                    )
                }
                return@withContext emptyList()
            }
        }

        val combined = LinkedHashMap<String, LocalFileEntry>()
        queryMediaStore(category, includeHidden, limit).forEach { entry ->
            val key = runCatching { File(entry.path).canonicalPath }.getOrDefault(entry.path)
            combined.putIfAbsent(key, entry)
        }

        val fsScanned = scanDirectoriesByCategory(
            roots = categorySearchRoots(category),
            category = category,
            includeHidden = includeHidden,
            limit = limit,
            maxDepth = 6,
            maxVisitedEntries = 18_000
        )
        fsScanned.forEach { entry ->
            val key = runCatching { File(entry.path).canonicalPath }.getOrDefault(entry.path)
            combined.putIfAbsent(key, entry)
        }

        combined.values
            .sortedByDescending { it.modifiedAt }
            .take(limit)
    }

    override fun categorySearchRoots(category: DeviceFileCategory): List<File> {
        val dirs = linkedSetOf<File>()
        val primary = Environment.getExternalStorageDirectory()
        if (primary != null && primary.isDirectory) {
            val ordered = when (category) {
                DeviceFileCategory.PHOTOS -> listOf(
                    Environment.DIRECTORY_DCIM,
                    Environment.DIRECTORY_PICTURES,
                    Environment.DIRECTORY_DOWNLOADS,
                    Environment.DIRECTORY_DOCUMENTS
                )

                DeviceFileCategory.VIDEOS -> listOf(
                    Environment.DIRECTORY_DCIM,
                    Environment.DIRECTORY_MOVIES,
                    Environment.DIRECTORY_PICTURES,
                    Environment.DIRECTORY_DOWNLOADS
                )

                DeviceFileCategory.AUDIO -> listOf(
                    Environment.DIRECTORY_MUSIC,
                    Environment.DIRECTORY_DOWNLOADS,
                    Environment.DIRECTORY_DOCUMENTS
                )

                else -> listOf(
                    Environment.DIRECTORY_DOWNLOADS,
                    Environment.DIRECTORY_DOCUMENTS,
                    Environment.DIRECTORY_PICTURES,
                    Environment.DIRECTORY_DCIM,
                    Environment.DIRECTORY_MOVIES,
                    Environment.DIRECTORY_MUSIC
                )
            }
            ordered.forEach { folderName ->
                val dir = File(primary, folderName)
                if (dir.isDirectory) dirs.add(dir)
            }
        }
        val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        storageManager?.storageVolumes?.forEach { volume ->
            val dir = runCatching { volume.directory }.getOrNull()
            if (dir != null && dir.isDirectory) dirs.add(dir)
        }
        storagePaths.externalStorageRoot?.takeIf { it.isDirectory }?.let(dirs::add)
        return dirs.toList()
    }

    @Suppress("DEPRECATION")
    private fun queryMediaStore(
        category: DeviceFileCategory,
        includeHidden: Boolean,
        limit: Int
    ): List<LocalFileEntry> {
        val uri = when (category) {
            DeviceFileCategory.PHOTOS -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            DeviceFileCategory.VIDEOS -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            DeviceFileCategory.AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            DeviceFileCategory.PDFS,
            DeviceFileCategory.DOCUMENTS,
            DeviceFileCategory.ARCHIVES -> MediaStore.Files.getContentUri("external")
            DeviceFileCategory.FOLDERS -> return emptyList()
        }
        val projection = arrayOf(
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.MIME_TYPE
        )
        val sortOrder = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC, ${MediaStore.MediaColumns.DATE_ADDED} DESC"
        val results = ArrayList<LocalFileEntry>()
        val isGenericFilesQuery =
            category == DeviceFileCategory.PDFS ||
                category == DeviceFileCategory.DOCUMENTS ||
                category == DeviceFileCategory.ARCHIVES
        val selection = if (category == DeviceFileCategory.PDFS) {
            "${MediaStore.MediaColumns.MIME_TYPE} = ? OR LOWER(${MediaStore.MediaColumns.DISPLAY_NAME}) LIKE ?"
        } else {
            null
        }
        val selectionArgs = if (category == DeviceFileCategory.PDFS) {
            arrayOf("application/pdf", "%.pdf")
        } else {
            null
        }

        runCatching {
            context.contentResolver.query(uri, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                val dataCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val dateCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val addedCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)
                val mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)

                while (cursor.moveToNext() && results.size < limit) {
                    val dataPath = if (dataCol >= 0) cursor.getString(dataCol) else null
                    if (dataPath.isNullOrBlank()) continue
                    val file = File(dataPath)
                    if (!file.isFile || !file.canRead()) continue
                    val name = (if (nameCol >= 0) cursor.getString(nameCol) else null)
                        ?.takeIf { it.isNotBlank() } ?: file.name
                    if (!includeHidden && (name.startsWith(".") || dataPath.contains("/."))) continue
                    if (DeviceFileCategoryMatcher.shouldSkipRelativeSubpath(dataPath)) continue

                    val rowMime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else ""
                    if (isGenericFilesQuery && !DeviceFileCategoryMatcher.matches(category, rowMime, name)) {
                        continue
                    }
                    val rowSize = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    val rowModSec = if (dateCol >= 0) cursor.getLong(dateCol) else 0L
                    val rowAddedSec = if (addedCol >= 0) cursor.getLong(addedCol) else 0L
                    val modifiedAt = maxOf(file.lastModified(), rowModSec * 1000L, rowAddedSec * 1000L)
                    results.add(
                        LocalFileEntry(
                            path = file.absolutePath,
                            parentPath = file.parent.orEmpty(),
                            name = name,
                            isDirectory = false,
                            sizeBytes = file.length().takeIf { it > 0L } ?: rowSize,
                            modifiedAt = modifiedAt
                        )
                    )
                }
            }
        }
        return results
    }
}
