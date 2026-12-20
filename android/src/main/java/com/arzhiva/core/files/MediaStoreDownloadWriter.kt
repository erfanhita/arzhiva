package com.arzhiva.core.files

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import com.arzhiva.core.common.SafeLog
import java.io.File
import java.io.OutputStream

/**
 * Downloads/Arzhiva survives uninstall and gets indexed; MediaStore owns the entry from Android
 * 10, older releases write directly.
 */
class MediaStoreDownloadWriter(
    private val context: Context
) : DownloadWriter {

    /**
     * [folderPath] mirrors the drive folder, so downloading a folder recreates its tree; null when
     * the copy could not be written.
     */
    override fun write(
        fileName: String,
        mimeType: String,
        folderPath: String?,
        body: (OutputStream) -> Unit
    ): String? = write(fileName, mimeType, folderPath, replaceExisting = false, body = body)

    override fun write(
        fileName: String,
        mimeType: String,
        folderPath: String?,
        replaceExisting: Boolean,
        body: (OutputStream) -> Unit
    ): String? {
        if (replaceExisting) {
            deleteExisting(fileName = fileName, folderPath = folderPath)
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            writeThroughMediaStore(fileName, mimeType, folderPath, body)
        } else {
            writeDirectly(fileName, folderPath, body)
        }
    }

    override fun findExistingPath(fileName: String, folderPath: String?): String? = runCatching {
        val clean = FileNameUtils.sanitize(fileName)
        if (clean.isBlank()) return@runCatching null
        val directFile = File(directoryFor(folderPath), clean)
        if (directFile.exists() && directFile.isFile) {
            return@runCatching directFile.absolutePath
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val rel = relativePath(folderPath).trimEnd('/') + "/"
            val sel = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?"
            resolver.query(
                collection,
                arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DATA),
                sel,
                arrayOf(clean, rel),
                null
            )?.use { c ->
                if (c.moveToFirst()) {
                    val dataIdx = c.getColumnIndex(MediaStore.MediaColumns.DATA)
                    val dataPath = if (dataIdx >= 0) c.getString(dataIdx) else null
                    return@runCatching dataPath?.takeIf { File(it).exists() }
                        ?: android.content.ContentUris.withAppendedId(collection, c.getLong(0)).toString()
                }
            }
        }
        null
    }.getOrNull()

    override fun deleteExisting(localPath: String?, fileName: String?, folderPath: String?): Boolean {
        var deleted = false
        if (!localPath.isNullOrBlank()) {
            if (localPath.startsWith("content://")) {
                runCatching {
                    val count = context.contentResolver.delete(android.net.Uri.parse(localPath), null, null)
                    if (count > 0) deleted = true
                }
            } else {
                val f = File(localPath)
                if (f.exists() && f.delete()) deleted = true
            }
        }
        if (!fileName.isNullOrBlank()) {
            val clean = FileNameUtils.sanitize(fileName)
            val directFile = File(directoryFor(folderPath), clean)
            if (directFile.exists() && directFile.delete()) deleted = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    val resolver = context.contentResolver
                    val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    val rel = relativePath(folderPath).trimEnd('/') + "/"
                    val sel = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?"
                    val count = resolver.delete(collection, sel, arrayOf(clean, rel))
                    if (count > 0) deleted = true
                }
            }
        }
        return deleted
    }

    override fun openPartial(
        fileName: String,
        mimeType: String,
        folderPath: String?,
        token: String?
    ): PartialDownload? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStorePartialDownload.open(
                context.contentResolver,
                fileName,
                mimeType,
                relativePath(folderPath),
                token
            )
        } else {
            FilePartialDownload.open(directoryFor(folderPath), fileName, token)
        }
    }.onFailure { SafeLog.w(TAG, "Could not open a partial download", it) }.getOrNull()

    override fun freeBytes(folderPath: String?): Long? = runCatching {
        StatFs(Environment.getExternalStorageDirectory().path).availableBytes
    }.getOrNull()

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun writeThroughMediaStore(
        fileName: String,
        mimeType: String,
        folderPath: String?,
        body: (OutputStream) -> Unit
    ): String? {
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath(folderPath))
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val resolver = context.contentResolver
        val uri = runCatching { resolver.insert(collection, values) }.getOrNull() ?: return null

        val written = runCatching {
            resolver.openOutputStream(uri)?.use(body) ?: error("No output stream")
        }.isSuccess

        if (!written) {
            runCatching { resolver.delete(uri, null, null) }
            return null
        }

        runCatching {
            resolver.update(
                uri,
                ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                null,
                null
            )
        }

        return resolver.query(
            uri,
            arrayOf(MediaStore.MediaColumns.DATA),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: uri.toString()
    }

    private fun writeDirectly(
        fileName: String,
        folderPath: String?,
        body: (OutputStream) -> Unit
    ): String? {
        val directory = directoryFor(folderPath)
        if (!directory.exists() && !directory.mkdirs()) return null

        val existingNames = directory.list()?.toSet().orEmpty()
        val target = File(directory, FileNameUtils.uniqueName(fileName) { it in existingNames })
        return runCatching {
            target.outputStream().buffered().use(body)
            target.absolutePath
        }.getOrElse {
            SafeLog.w(TAG, "Download write failed", it)
            target.delete()
            null
        }
    }

    private fun directoryFor(folderPath: String?): File {
        val root = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            FOLDER_NAME
        )
        return folderPath?.takeIf { it.isNotBlank() }?.let { File(root, it) } ?: root
    }

    private fun relativePath(folderPath: String?): String {
        val suffix = folderPath?.trim('/')?.takeIf { it.isNotBlank() } ?: return RELATIVE_PATH
        return "$RELATIVE_PATH/$suffix"
    }

    private companion object {
        const val TAG = "DownloadWriter"
        const val FOLDER_NAME = "Arzhiva"
        val RELATIVE_PATH = "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER_NAME"
    }
}
