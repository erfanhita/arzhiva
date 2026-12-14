package com.drdisagree.teledrive.providers.sftp

import com.drdisagree.teledrive.core.common.AppError
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.files.MimeTypes
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.storage.SftpCredentialsConfig
import com.drdisagree.teledrive.domain.storage.SourceCredentialResolver
import com.drdisagree.teledrive.domain.storage.StorageCapabilities
import com.drdisagree.teledrive.domain.storage.StorageContainer
import com.drdisagree.teledrive.domain.storage.StorageDownloadRequest
import com.drdisagree.teledrive.domain.storage.StorageEntry
import com.drdisagree.teledrive.domain.storage.StorageProviderType
import com.drdisagree.teledrive.domain.storage.StorageSource
import com.drdisagree.teledrive.domain.storage.StorageTransferProgress
import com.drdisagree.teledrive.domain.storage.StorageUploadRequest
import com.drdisagree.teledrive.domain.storage.StreamingStorageProvider
import java.io.FilterInputStream
import java.io.InputStream
import java.util.EnumSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.sftp.FileMode
import net.schmizz.sshj.sftp.OpenMode
import net.schmizz.sshj.sftp.SFTPClient
import net.schmizz.sshj.transport.verification.PromiscuousVerifier

/**
 * SFTP / SSH [StreamingStorageProvider] powered by `hierynomus/sshj` (Apache-2.0).
 */
class SftpStorageProvider(
    private val credentialResolver: SourceCredentialResolver
) : StreamingStorageProvider {

    private val json = Json { ignoreUnknownKeys = true }

    override val type: StorageProviderType = StorageProviderType.SFTP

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
        withSftp(source) { sftp, config ->
            sftp.ls(config.rootPath.ifBlank { "/" })
            Unit
        }

    override suspend fun listContainers(): AppResult<List<StorageContainer>> = AppResult.Success(emptyList())

    override suspend fun createContainer(name: String): AppResult<StorageContainer> =
        AppResult.Failure(AppError.UnsupportedOperation("Create folders inside an SFTP source"))

    override suspend fun listEntries(
        source: StorageSource,
        path: String
    ): AppResult<List<StorageEntry>> = withSftp(source) { sftp, config ->
        val dir = normalizeRemotePath(path.ifBlank { config.rootPath })
        sftp.ls(dir)
            .filter { it.name != "." && it.name != ".." }
            .map { info ->
                val isDir = info.attributes.type == FileMode.Type.DIRECTORY
                val childPath = if (dir == "/") "/${info.name}" else "${dir.trimEnd('/')}/${info.name}"
                val mime = if (isDir) "inode/directory" else MimeTypes.fromFileName(info.name)
                StorageEntry(
                    entryId = "${source.id}::$childPath",
                    sourceId = source.id,
                    sourceType = StorageProviderType.SFTP,
                    parentPath = dir,
                    path = childPath,
                    name = info.name,
                    isDirectory = isDir,
                    sizeBytes = if (isDir) 0L else info.attributes.size,
                    mimeType = mime,
                    category = FileCategory.fromMimeType(mime),
                    modifiedAt = info.attributes.mtime * 1000L,
                    remoteObjectId = childPath
                )
            }
            .sortedWith(compareBy<StorageEntry>({ !it.isDirectory }, { it.name.lowercase() }))
    }

    override suspend fun createFolder(
        source: StorageSource,
        parentPath: String,
        name: String
    ): AppResult<StorageEntry> = withSftp(source) { sftp, config ->
        val parent = normalizeRemotePath(parentPath.ifBlank { config.rootPath })
        val cleanName = name.trim('/')
        val full = if (parent == "/") "/$cleanName" else "${parent.trimEnd('/')}/$cleanName"
        sftp.mkdirs(full)
        StorageEntry(
            entryId = "${source.id}::$full",
            sourceId = source.id,
            sourceType = StorageProviderType.SFTP,
            parentPath = parent,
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
    ): AppResult<StorageEntry> = withSftp(source) { sftp, _ ->
        val src = normalizeRemotePath(path)
        val parent = src.substringBeforeLast('/').ifEmpty { "/" }
        val cleanName = newName.trim('/')
        val dst = if (parent == "/") "/$cleanName" else "$parent/$cleanName"
        sftp.rename(src, dst)
        val mime = MimeTypes.fromFileName(cleanName)
        StorageEntry(
            entryId = "${source.id}::$dst",
            sourceId = source.id,
            sourceType = StorageProviderType.SFTP,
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
        withSftp(source) { sftp, _ ->
            val target = normalizeRemotePath(path)
            val attrs = sftp.stat(target)
            if (attrs.type == FileMode.Type.DIRECTORY) {
                sftp.rmdir(target)
            } else {
                sftp.rm(target)
            }
        }

    override suspend fun moveEntry(
        source: StorageSource,
        sourcePath: String,
        targetParentPath: String
    ): AppResult<StorageEntry> = withSftp(source) { sftp, _ ->
        val src = normalizeRemotePath(sourcePath)
        val name = src.substringAfterLast('/')
        val parent = normalizeRemotePath(targetParentPath)
        val dst = if (parent == "/") "/$name" else "${parent.trimEnd('/')}/$name"
        sftp.rename(src, dst)
        val mime = MimeTypes.fromFileName(name)
        StorageEntry(
            entryId = "${source.id}::$dst",
            sourceId = source.id,
            sourceType = StorageProviderType.SFTP,
            parentPath = parent,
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
            val ssh = connectSsh(config)
            val sftp = ssh.newSFTPClient()
            val remoteFile = sftp.open(normalizeRemotePath(entry.path), EnumSet.of(OpenMode.READ))
            val raw = remoteFile.ReadAheadRemoteFileInputStream(16)
            if (offset > 0L) raw.skip(offset)
            val wrapped = object : FilterInputStream(raw) {
                override fun close() {
                    runCatching { super.close() }
                    runCatching { remoteFile.close() }
                    runCatching { sftp.close() }
                    runCatching { ssh.disconnect() }
                    runCatching { ssh.close() }
                }
            }
            AppResult.Success(wrapped as InputStream)
        }.getOrElse {
            AppResult.Failure(AppError.TransferFailed(it.message ?: "SFTP read failed"))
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
    ): AppResult<StorageEntry> = withSftp(source) { sftp, config ->
        val parent = normalizeRemotePath(parentPath.ifBlank { config.rootPath })
        val cleanName = name.trim('/')
        val dst = if (parent == "/") "/$cleanName" else "${parent.trimEnd('/')}/$cleanName"
        val remoteFile = sftp.open(dst, EnumSet.of(OpenMode.WRITE, OpenMode.CREAT, OpenMode.TRUNC))
        var total = 0L
        remoteFile.use { rf ->
            rf.RemoteFileOutputStream().buffered(256 * 1024).use { out ->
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
            entryId = "${source.id}::$dst",
            sourceId = source.id,
            sourceType = StorageProviderType.SFTP,
            parentPath = parent,
            path = dst,
            name = cleanName,
            isDirectory = false,
            sizeBytes = total,
            mimeType = mime,
            category = FileCategory.fromMimeType(mime),
            modifiedAt = System.currentTimeMillis(),
            remoteObjectId = dst
        )
    }

    override fun upload(request: StorageUploadRequest): Flow<StorageTransferProgress> = emptyFlow()
    override fun download(request: StorageDownloadRequest): Flow<StorageTransferProgress> = emptyFlow()
    override suspend fun delete(containerId: String, objectId: String) = AppResult.Failure(AppError.UnsupportedOperation())
    override suspend fun move(containerId: String, objectId: String, destinationFolderId: String?) = AppResult.Failure(AppError.UnsupportedOperation())
    override suspend fun verifyIntegrity(containerId: String, objectId: String, expectedSha256: String) = AppResult.Success(false)

    private suspend fun loadConfig(source: StorageSource): SftpCredentialsConfig? {
        val raw = credentialResolver.getDecryptedSecret(source) ?: return null
        return runCatching { json.decodeFromString<SftpCredentialsConfig>(raw) }.getOrNull()
    }

    private fun connectSsh(config: SftpCredentialsConfig): SSHClient =
        SSHClient().apply {
            addHostKeyVerifier(PromiscuousVerifier())
            connectTimeout = 15_000
            connect(config.host, config.port)
            if (config.privateKeyPem.isNotBlank()) {
                authPublickey(config.username, loadKeys(config.privateKeyPem, null, null))
            } else {
                authPassword(config.username, config.password)
            }
        }

    private suspend fun <T> withSftp(
        source: StorageSource,
        block: (SFTPClient, SftpCredentialsConfig) -> T
    ): AppResult<T> = withContext(Dispatchers.IO) {
        val config = loadConfig(source) ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired)
        runCatching {
            val ssh = connectSsh(config)
            ssh.use { client ->
                client.newSFTPClient().use { sftp ->
                    AppResult.Success(block(sftp, config))
                }
            }
        }.getOrElse {
            AppResult.Failure(AppError.TransferFailed(it.message ?: "SFTP connection failed"))
        }
    }

    internal fun normalizeRemotePath(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.isEmpty()) "/" else if (trimmed.startsWith("/")) trimmed else "/$trimmed"
    }
}
