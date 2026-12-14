package com.arzhiva.providers.smb

import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.files.MimeTypes
import com.arzhiva.domain.model.FileCategory
import com.arzhiva.domain.storage.SmbCredentialsConfig
import com.arzhiva.domain.storage.SourceCredentialResolver
import com.arzhiva.domain.storage.StorageCapabilities
import com.arzhiva.domain.storage.StorageContainer
import com.arzhiva.domain.storage.StorageDownloadRequest
import com.arzhiva.domain.storage.StorageEntry
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource
import com.arzhiva.domain.storage.StorageTransferProgress
import com.arzhiva.domain.storage.StorageUploadRequest
import com.arzhiva.domain.storage.StreamingStorageProvider
import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.msfscc.FileAttributes
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.share.DiskShare
import java.io.FilterInputStream
import java.io.InputStream
import java.util.EnumSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * SMB2/3 [StreamingStorageProvider] powered by `hierynomus/smbj` (Apache-2.0).
 * Connects to Windows File Sharing, macOS SMB, Samba, routers, and home NAS shares.
 */
class SmbStorageProvider(
    private val credentialResolver: SourceCredentialResolver
) : StreamingStorageProvider {

    private val json = Json { ignoreUnknownKeys = true }

    override val type: StorageProviderType = StorageProviderType.SMB

    override val capabilities: StorageCapabilities = StorageCapabilities(
        maxSingleObjectBytes = Long.MAX_VALUE,
        defaultChunkSizeBytes = 64L * 1024 * 1024,
        supportsMultipartChunking = false,
        supportsResumableDownload = true,
        supportsResumableMultipartUpload = false,
        supportsClientSideEncryption = false,
        supportsStreamingPlayback = true,
        supportsServerSideMove = true
    )

    override suspend fun testConnection(source: StorageSource): AppResult<Unit> =
        withShare(source) { share, config ->
            share.list(normalizeSmbPath(config.rootPath))
        }.let { res ->
            when (res) {
                is AppResult.Success -> AppResult.Success(Unit)
                is AppResult.Failure -> res
            }
        }

    override suspend fun listContainers(): AppResult<List<StorageContainer>> = AppResult.Success(emptyList())

    override suspend fun createContainer(name: String): AppResult<StorageContainer> =
        AppResult.Failure(AppError.UnsupportedOperation("Create folders inside an SMB share"))

    override suspend fun listEntries(
        source: StorageSource,
        path: String
    ): AppResult<List<StorageEntry>> = withShare(source) { share, config ->
        val relPath = normalizeSmbPath(path.ifBlank { config.rootPath })
        share.list(relPath)
            .filter { info -> info.fileName != "." && info.fileName != ".." }
            .map { info ->
                val isDir = (info.fileAttributes and FileAttributes.FILE_ATTRIBUTE_DIRECTORY.value) != 0L
                val childPath = if (relPath.isEmpty()) info.fileName else "$relPath\\${info.fileName}"
                val mime = if (isDir) "inode/directory" else MimeTypes.fromFileName(info.fileName)
                StorageEntry(
                    entryId = "${source.id}::$childPath",
                    sourceId = source.id,
                    sourceType = StorageProviderType.SMB,
                    parentPath = relPath,
                    path = childPath,
                    name = info.fileName,
                    isDirectory = isDir,
                    sizeBytes = if (isDir) 0L else info.endOfFile,
                    mimeType = mime,
                    category = FileCategory.fromMimeType(mime),
                    modifiedAt = info.changeTime.toEpochMillis(),
                    remoteObjectId = childPath
                )
            }
            .sortedWith(compareBy<StorageEntry>({ !it.isDirectory }, { it.name.lowercase() }))
    }

    override suspend fun createFolder(
        source: StorageSource,
        parentPath: String,
        name: String
    ): AppResult<StorageEntry> = withShare(source) { share, config ->
        val cleanParent = normalizeSmbPath(parentPath.ifBlank { config.rootPath })
        val cleanName = name.trim('/', '\\')
        val full = if (cleanParent.isEmpty()) cleanName else "$cleanParent\\$cleanName"
        if (!share.folderExists(full)) {
            share.mkdir(full)
        }
        StorageEntry(
            entryId = "${source.id}::$full",
            sourceId = source.id,
            sourceType = StorageProviderType.SMB,
            parentPath = cleanParent,
            path = full,
            name = cleanName,
            isDirectory = true,
            sizeBytes = 0L,
            mimeType = "inode/directory",
            modifiedAt = System.currentTimeMillis(),
            remoteObjectId = full
        )
    }

    override suspend fun renameEntry(
        source: StorageSource,
        path: String,
        newName: String
    ): AppResult<StorageEntry> = withShare(source) { share, _ ->
        val src = normalizeSmbPath(path)
        val parent = src.substringBeforeLast('\\', "")
        val cleanName = newName.trim('/', '\\')
        val dst = if (parent.isEmpty()) cleanName else "$parent\\$cleanName"
        val handle = share.openFile(
            src,
            EnumSet.of(AccessMask.DELETE, AccessMask.GENERIC_WRITE),
            null,
            SMB2ShareAccess.ALL,
            SMB2CreateDisposition.FILE_OPEN,
            null
        )
        handle.use { it.rename(dst, true) }
        val mime = MimeTypes.fromFileName(cleanName)
        StorageEntry(
            entryId = "${source.id}::$dst",
            sourceId = source.id,
            sourceType = StorageProviderType.SMB,
            parentPath = parent,
            path = dst,
            name = cleanName,
            isDirectory = false,
            sizeBytes = 0L,
            mimeType = mime,
            category = FileCategory.fromMimeType(mime),
            modifiedAt = System.currentTimeMillis(),
            remoteObjectId = dst
        )
    }

    override suspend fun deleteEntry(source: StorageSource, path: String): AppResult<Unit> =
        withShare(source) { share, _ ->
            val clean = normalizeSmbPath(path)
            if (share.folderExists(clean)) {
                share.rmdir(clean, true)
            } else {
                share.rm(clean)
            }
        }

    override suspend fun moveEntry(
        source: StorageSource,
        sourcePath: String,
        targetParentPath: String
    ): AppResult<StorageEntry> = withShare(source) { share, _ ->
        val src = normalizeSmbPath(sourcePath)
        val name = src.substringAfterLast('\\')
        val cleanParent = normalizeSmbPath(targetParentPath)
        val dst = if (cleanParent.isEmpty()) name else "$cleanParent\\$name"
        val handle = share.openFile(
            src,
            EnumSet.of(AccessMask.DELETE, AccessMask.GENERIC_WRITE),
            null,
            SMB2ShareAccess.ALL,
            SMB2CreateDisposition.FILE_OPEN,
            null
        )
        handle.use { it.rename(dst, true) }
        val mime = MimeTypes.fromFileName(name)
        StorageEntry(
            entryId = "${source.id}::$dst",
            sourceId = source.id,
            sourceType = StorageProviderType.SMB,
            parentPath = cleanParent,
            path = dst,
            name = name,
            isDirectory = false,
            sizeBytes = 0L,
            mimeType = mime,
            category = FileCategory.fromMimeType(mime),
            modifiedAt = System.currentTimeMillis(),
            remoteObjectId = dst
        )
    }

    override suspend fun openReadStream(
        source: StorageSource,
        entry: StorageEntry,
        offset: Long
    ): AppResult<InputStream> = withContext(Dispatchers.IO) {
        val config = loadConfig(source) ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired)
        runCatching {
            val client = SMBClient()
            val connection = client.connect(config.host, config.port)
            val auth = if (config.username.isBlank()) {
                AuthenticationContext.anonymous()
            } else {
                AuthenticationContext(config.username, config.password.toCharArray(), config.domain)
            }
            val session = connection.authenticate(auth)
            val share = session.connectShare(config.shareName) as DiskShare
            val smbFile = share.openFile(
                normalizeSmbPath(entry.path),
                EnumSet.of(AccessMask.GENERIC_READ),
                null,
                SMB2ShareAccess.ALL,
                SMB2CreateDisposition.FILE_OPEN,
                null
            )
            val raw = smbFile.inputStream
            if (offset > 0L) raw.skip(offset)
            val wrapped = object : FilterInputStream(raw) {
                override fun close() {
                    runCatching { super.close() }
                    runCatching { smbFile.close() }
                    runCatching { share.close() }
                    runCatching { session.close() }
                    runCatching { connection.close() }
                    runCatching { client.close() }
                }
            }
            AppResult.Success(wrapped as InputStream)
        }.getOrElse {
            AppResult.Failure(AppError.TransferFailed(it.message ?: "SMB read failed"))
        }
    }

    override suspend fun writeStream(
        source: StorageSource,
        parentPath: String,
        name: String,
        mimeType: String,
        sizeBytes: Long,
        input: InputStream,
        onProgress: (Long) -> Unit
    ): AppResult<StorageEntry> = withShare(source) { share, config ->
        val cleanParent = normalizeSmbPath(parentPath.ifBlank { config.rootPath })
        val cleanName = name.trim('/', '\\')
        val full = if (cleanParent.isEmpty()) cleanName else "$cleanParent\\$cleanName"
        val smbFile = share.openFile(
            full,
            EnumSet.of(AccessMask.GENERIC_WRITE),
            EnumSet.of(FileAttributes.FILE_ATTRIBUTE_NORMAL),
            SMB2ShareAccess.ALL,
            SMB2CreateDisposition.FILE_OVERWRITE_IF,
            null
        )
        var total = 0L
        smbFile.use { remote ->
            remote.outputStream.buffered(256 * 1024).use { out ->
                val buf = ByteArray(256 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    out.write(buf, 0, n)
                    total += n
                    onProgress(total)
                }
            }
        }
        val mime = mimeType.ifBlank { MimeTypes.fromFileName(cleanName) }
        StorageEntry(
            entryId = "${source.id}::$full",
            sourceId = source.id,
            sourceType = StorageProviderType.SMB,
            parentPath = cleanParent,
            path = full,
            name = cleanName,
            isDirectory = false,
            sizeBytes = total,
            mimeType = mime,
            category = FileCategory.fromMimeType(mime),
            modifiedAt = System.currentTimeMillis(),
            remoteObjectId = full
        )
    }

    override fun upload(request: StorageUploadRequest): Flow<StorageTransferProgress> = emptyFlow()
    override fun download(request: StorageDownloadRequest): Flow<StorageTransferProgress> = emptyFlow()
    override suspend fun delete(containerId: String, objectId: String) = AppResult.Failure(AppError.UnsupportedOperation())
    override suspend fun move(containerId: String, objectId: String, destinationFolderId: String?) = AppResult.Failure(AppError.UnsupportedOperation())
    override suspend fun verifyIntegrity(containerId: String, objectId: String, expectedSha256: String) = AppResult.Success(false)

    private suspend fun loadConfig(source: StorageSource): SmbCredentialsConfig? {
        val raw = credentialResolver.getDecryptedSecret(source) ?: return null
        return runCatching { json.decodeFromString<SmbCredentialsConfig>(raw) }.getOrNull()
    }

    private suspend fun <T> withShare(
        source: StorageSource,
        block: (DiskShare, SmbCredentialsConfig) -> T
    ): AppResult<T> = withContext(Dispatchers.IO) {
        val config = loadConfig(source) ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired)
        runCatching {
            SMBClient().use { client ->
                client.connect(config.host, config.port).use { connection ->
                    val auth = if (config.username.isBlank()) {
                        AuthenticationContext.anonymous()
                    } else {
                        AuthenticationContext(config.username, config.password.toCharArray(), config.domain)
                    }
                    connection.authenticate(auth).use { session ->
                        (session.connectShare(config.shareName) as DiskShare).use { share ->
                            AppResult.Success(block(share, config))
                        }
                    }
                }
            }
        }.getOrElse {
            AppResult.Failure(AppError.TransferFailed(it.message ?: "SMB connection failed"))
        }
    }

    internal fun normalizeSmbPath(raw: String): String =
        raw.replace('/', '\\').trim('\\')
}
