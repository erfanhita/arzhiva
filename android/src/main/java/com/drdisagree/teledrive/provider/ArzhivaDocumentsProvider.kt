package com.drdisagree.teledrive.provider

import android.database.Cursor
import android.database.MatrixCursor
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract.Document
import android.provider.DocumentsContract.Root
import android.provider.DocumentsProvider
import com.drdisagree.teledrive.R
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.domain.repository.StorageSourceRepository
import com.drdisagree.teledrive.domain.storage.StorageEntry
import com.drdisagree.teledrive.domain.storage.StorageProviderRegistry
import com.drdisagree.teledrive.domain.storage.StorageProviderType
import com.drdisagree.teledrive.domain.storage.StreamingStorageProvider
import java.io.File
import java.io.FileNotFoundException
import kotlinx.coroutines.runBlocking
import org.koin.core.context.GlobalContext

/**
 * Exposes all enabled ARZHIVA [StorageSource] roots (Local, S3, WebDAV, SMB, SFTP, Telegram)
 * to the Android Files app and any app using Storage Access Framework (`ACTION_OPEN_DOCUMENT`).
 */
class ArzhivaDocumentsProvider : DocumentsProvider() {

    private val sourceRepo: StorageSourceRepository?
        get() = GlobalContext.getOrNull()?.getOrNull<StorageSourceRepository>()

    private val providerRegistry: StorageProviderRegistry?
        get() = GlobalContext.getOrNull()?.getOrNull<StorageProviderRegistry>()

    override fun onCreate(): Boolean = true

    override fun queryRoots(projection: Array<out String>?): Cursor {
        val result = MatrixCursor(projection ?: DEFAULT_ROOT_PROJECTION)
        val repo = sourceRepo ?: return result
        val sources = runBlocking { repo.getSources().filter { it.isEnabled } }
        sources.forEach { source ->
            val rootDocId = encodeDocId(source.id, "")
            result.newRow().apply {
                add(Root.COLUMN_ROOT_ID, "root:${source.id}")
                add(Root.COLUMN_DOCUMENT_ID, rootDocId)
                add(Root.COLUMN_TITLE, source.displayName)
                add(Root.COLUMN_SUMMARY, source.type.displayName)
                add(
                    Root.COLUMN_FLAGS,
                    Root.FLAG_SUPPORTS_CREATE or Root.FLAG_SUPPORTS_IS_CHILD
                )
                add(Root.COLUMN_ICON, R.mipmap.ic_launcher)
            }
        }
        return result
    }

    override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor {
        val result = MatrixCursor(projection ?: DEFAULT_DOCUMENT_PROJECTION)
        val (sourceId, path) = decodeDocId(documentId) ?: return result
        val repo = sourceRepo ?: return result

        if (path.isEmpty()) {
            val source = runBlocking { repo.getSource(sourceId) } ?: return result
            includeRow(
                cursor = result,
                documentId = documentId,
                name = source.displayName,
                mimeType = Document.MIME_TYPE_DIR,
                size = 0L,
                modifiedAt = source.createdAt,
                flags = Document.FLAG_DIR_SUPPORTS_CREATE
            )
            return result
        }

        val parent = path.substringBeforeLast('/', "")
        val siblings = runBlocking { repo.listEntries(sourceId, parent) }
        val matched = (siblings as? AppResult.Success)?.value?.firstOrNull {
            it.path == path || it.path.trim('/') == path.trim('/')
        }
        if (matched != null) {
            includeEntryRow(result, matched)
        } else {
            // Fallback as directory if browsable
            val name = path.substringAfterLast('/').ifBlank { path }
            includeRow(
                cursor = result,
                documentId = documentId,
                name = name,
                mimeType = Document.MIME_TYPE_DIR,
                size = 0L,
                modifiedAt = System.currentTimeMillis(),
                flags = Document.FLAG_DIR_SUPPORTS_CREATE
            )
        }
        return result
    }

    override fun queryChildDocuments(
        parentDocumentId: String,
        projection: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        val result = MatrixCursor(projection ?: DEFAULT_DOCUMENT_PROJECTION)
        val (sourceId, path) = decodeDocId(parentDocumentId) ?: return result
        val repo = sourceRepo ?: return result
        val entries = (runBlocking { repo.listEntries(sourceId, path) } as? AppResult.Success)?.value.orEmpty()
        entries.forEach { entry ->
            includeEntryRow(result, entry)
        }
        return result
    }

    override fun isChildDocument(parentDocumentId: String, documentId: String): Boolean {
        val (pSrc, pPath) = decodeDocId(parentDocumentId) ?: return false
        val (cSrc, cPath) = decodeDocId(documentId) ?: return false
        if (pSrc != cSrc) return false
        if (pPath.isEmpty()) return true
        return cPath.startsWith(pPath)
    }

    override fun createDocument(parentDocumentId: String, mimeType: String, displayName: String): String {
        val (sourceId, parentPath) = decodeDocId(parentDocumentId)
            ?: throw FileNotFoundException("Invalid parent $parentDocumentId")
        val repo = sourceRepo ?: throw FileNotFoundException("Storage unavailable")
        if (mimeType == Document.MIME_TYPE_DIR) {
            val res = runBlocking { repo.createFolder(sourceId, parentPath, displayName) }
            val created = (res as? AppResult.Success)?.value
                ?: throw FileNotFoundException("Failed to create folder")
            return encodeDocId(sourceId, created.path)
        }
        val source = runBlocking { repo.getSource(sourceId) }
            ?: throw FileNotFoundException("Source not found")
        val streaming = providerRegistry?.providerOf(source.type) as? StreamingStorageProvider
            ?: throw FileNotFoundException("Source is not writable")
        val res = runBlocking {
            streaming.writeStream(
                source = source,
                parentPath = parentPath,
                name = displayName,
                mimeType = mimeType,
                sizeBytes = 0L,
                input = ByteArray(0).inputStream()
            ) {}
        }
        val created = (res as? AppResult.Success)?.value
            ?: throw FileNotFoundException("Failed to create document")
        return encodeDocId(sourceId, created.path)
    }

    override fun deleteDocument(documentId: String) {
        val (sourceId, path) = decodeDocId(documentId)
            ?: throw FileNotFoundException("Invalid doc $documentId")
        val repo = sourceRepo ?: throw FileNotFoundException("Storage unavailable")
        val res = runBlocking { repo.deleteEntry(sourceId, path) }
        if (res !is AppResult.Success) throw FileNotFoundException("Delete failed")
    }

    override fun openDocument(
        documentId: String,
        mode: String,
        signal: CancellationSignal?
    ): ParcelFileDescriptor {
        val (sourceId, path) = decodeDocId(documentId)
            ?: throw FileNotFoundException("Invalid document $documentId")
        val repo = sourceRepo ?: throw FileNotFoundException("Storage unavailable")
        val source = runBlocking { repo.getSource(sourceId) }
            ?: throw FileNotFoundException("Source not found")

        if (source.type == StorageProviderType.LOCAL) {
            val localFile = File(path)
            if (!localFile.exists() && 'w' !in mode) {
                throw FileNotFoundException("Local file missing: $path")
            }
            return ParcelFileDescriptor.open(localFile, ParcelFileDescriptor.parseMode(mode))
        }

        if ('w' in mode) {
            throw FileNotFoundException("Direct random-access write to remote sources is not supported via openDocument")
        }

        val streaming = providerRegistry?.providerOf(source.type) as? StreamingStorageProvider
            ?: throw FileNotFoundException("Streaming unavailable for ${source.type}")
        val parent = path.substringBeforeLast('/', "")
        val name = path.substringAfterLast('/')
        val entries = (runBlocking { repo.listEntries(sourceId, parent) } as? AppResult.Success)?.value.orEmpty()
        val entry = entries.firstOrNull { it.path == path || it.name == name }
            ?: StorageEntry(
                entryId = "$sourceId::$path",
                sourceId = sourceId,
                sourceType = source.type,
                parentPath = parent,
                path = path,
                name = name,
                isDirectory = false,
                sizeBytes = -1L,
                mimeType = "application/octet-stream",
                remoteObjectId = path
            )

        val cacheDir = File(context?.cacheDir ?: throw FileNotFoundException("No cache dir"), "saf_cache").apply {
            mkdirs()
        }
        val tempFile = File.createTempFile("arzhiva_", "_${name.replace('/', '_')}", cacheDir)
        val streamRes = runBlocking { streaming.openReadStream(source, entry, 0L) }
        if (streamRes !is AppResult.Success) {
            tempFile.delete()
            throw FileNotFoundException("Unable to read remote file")
        }
        streamRes.value.use { input ->
            tempFile.outputStream().use { output -> input.copyTo(output) }
        }
        return ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    private fun includeEntryRow(cursor: MatrixCursor, entry: StorageEntry) {
        val docId = encodeDocId(entry.sourceId, entry.path)
        val mime = if (entry.isDirectory) Document.MIME_TYPE_DIR else entry.mimeType.ifBlank { "application/octet-stream" }
        val flags = if (entry.isDirectory) {
            Document.FLAG_DIR_SUPPORTS_CREATE or Document.FLAG_SUPPORTS_DELETE
        } else {
            Document.FLAG_SUPPORTS_DELETE or Document.FLAG_SUPPORTS_WRITE
        }
        includeRow(
            cursor = cursor,
            documentId = docId,
            name = entry.name,
            mimeType = mime,
            size = entry.sizeBytes,
            modifiedAt = entry.modifiedAt,
            flags = flags
        )
    }

    private fun includeRow(
        cursor: MatrixCursor,
        documentId: String,
        name: String,
        mimeType: String,
        size: Long,
        modifiedAt: Long,
        flags: Int
    ) {
        cursor.newRow().apply {
            add(Document.COLUMN_DOCUMENT_ID, documentId)
            add(Document.COLUMN_DISPLAY_NAME, name)
            add(Document.COLUMN_MIME_TYPE, mimeType)
            add(Document.COLUMN_SIZE, size)
            add(Document.COLUMN_LAST_MODIFIED, modifiedAt)
            add(Document.COLUMN_FLAGS, flags)
        }
    }

    private fun encodeDocId(sourceId: String, path: String): String = "src:$sourceId::$path"

    private fun decodeDocId(documentId: String): Pair<String, String>? {
        if (!documentId.startsWith("src:")) return null
        val rest = documentId.removePrefix("src:")
        val sep = rest.indexOf("::")
        if (sep < 0) return null
        val sourceId = rest.substring(0, sep)
        val path = rest.substring(sep + 2)
        return sourceId to path
    }

    private companion object {
        val DEFAULT_ROOT_PROJECTION = arrayOf(
            Root.COLUMN_ROOT_ID,
            Root.COLUMN_MIME_TYPES,
            Root.COLUMN_FLAGS,
            Root.COLUMN_ICON,
            Root.COLUMN_TITLE,
            Root.COLUMN_SUMMARY,
            Root.COLUMN_DOCUMENT_ID
        )
        val DEFAULT_DOCUMENT_PROJECTION = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_LAST_MODIFIED,
            Document.COLUMN_FLAGS,
            Document.COLUMN_SIZE
        )
    }
}
