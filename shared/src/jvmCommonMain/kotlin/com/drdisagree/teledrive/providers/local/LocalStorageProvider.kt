package com.drdisagree.teledrive.providers.local

import com.drdisagree.teledrive.core.common.AppError
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.files.Hashing
import com.drdisagree.teledrive.core.files.MimeTypes
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.storage.DeviceFileCategory
import com.drdisagree.teledrive.domain.storage.StorageCapabilities
import com.drdisagree.teledrive.domain.storage.StorageContainer
import com.drdisagree.teledrive.domain.storage.StorageDownloadRequest
import com.drdisagree.teledrive.domain.storage.StorageEntry
import com.drdisagree.teledrive.domain.storage.StorageProviderType
import com.drdisagree.teledrive.domain.storage.StorageSource
import com.drdisagree.teledrive.domain.storage.StorageTransferProgress
import com.drdisagree.teledrive.domain.storage.StorageUploadRequest
import com.drdisagree.teledrive.domain.storage.StreamingStorageProvider
import java.io.File
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

/**
 * Operational [StreamingStorageProvider] for local device storage, SD cards, USB drives,
 * and mounted folders across Desktop and Android.
 */
class LocalStorageProvider(
    private val bridge: LocalFileSystemBridge
) : StreamingStorageProvider {

    override val type: StorageProviderType = StorageProviderType.LOCAL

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

    override suspend fun testConnection(source: StorageSource): AppResult<Unit> = runCatching {
        val root = source.rootPath
        if (root.isNullOrBlank()) {
            bridge.roots(null)
            AppResult.Success(Unit)
        } else if (bridge.exists(root)) {
            AppResult.Success(Unit)
        } else {
            AppResult.Failure(AppError.NotFound)
        }
    }.getOrElse { AppResult.Failure(AppError.PermissionDenied(it.message)) }

    override suspend fun listContainers(): AppResult<List<StorageContainer>> = runCatching {
        val roots = bridge.roots(null)
        AppResult.Success(
            roots.map { entry ->
                StorageContainer(
                    id = entry.path,
                    name = entry.name,
                    provider = StorageProviderType.LOCAL,
                    itemCount = 0,
                    isActive = false
                )
            }
        )
    }.getOrElse { AppResult.Failure(AppError.Unknown(it.message)) }

    override suspend fun createContainer(name: String): AppResult<StorageContainer> = runCatching {
        val created = bridge.mkdir("", name)
        AppResult.Success(
            StorageContainer(
                id = created.path,
                name = created.name,
                provider = StorageProviderType.LOCAL,
                itemCount = 0,
                isActive = false
            )
        )
    }.getOrElse { AppResult.Failure(AppError.Unknown(it.message)) }

    override suspend fun listEntries(
        source: StorageSource,
        path: String
    ): AppResult<List<StorageEntry>> = listEntries(source, path, includeHidden = false)

    override suspend fun listEntries(
        source: StorageSource,
        path: String,
        includeHidden: Boolean
    ): AppResult<List<StorageEntry>> = runCatching {
        val entries = if (path.isBlank()) {
            bridge.roots(source.rootPath, includeHidden)
        } else {
            bridge.list(path, includeHidden)
        }
        AppResult.Success(entries.map { it.toStorageEntry(source.id) })
    }.getOrElse { AppResult.Failure(AppError.PermissionDenied(it.message)) }

    override suspend fun scanByCategory(
        source: StorageSource,
        category: DeviceFileCategory,
        includeHidden: Boolean,
        limit: Int
    ): AppResult<List<StorageEntry>> = runCatching {
        if (category == DeviceFileCategory.FOLDERS) {
            return@runCatching listEntries(source, "", includeHidden)
        }
        val scanned = bridge.scanByCategory(
            customRootPath = source.rootPath,
            category = category,
            includeHidden = includeHidden,
            limit = limit
        )
        AppResult.Success(scanned.map { it.toStorageEntry(source.id) })
    }.getOrElse { AppResult.Failure(AppError.PermissionDenied(it.message)) }

    override suspend fun createFolder(
        source: StorageSource,
        parentPath: String,
        name: String
    ): AppResult<StorageEntry> = runCatching {
        val effectiveParent = parentPath.ifBlank { source.rootPath.orEmpty() }
        val created = bridge.mkdir(effectiveParent, name)
        AppResult.Success(created.toStorageEntry(source.id))
    }.getOrElse { AppResult.Failure(AppError.Unknown(it.message)) }

    override suspend fun renameEntry(
        source: StorageSource,
        path: String,
        newName: String
    ): AppResult<StorageEntry> = runCatching {
        AppResult.Success(bridge.rename(path, newName).toStorageEntry(source.id))
    }.getOrElse { AppResult.Failure(AppError.Unknown(it.message)) }

    override suspend fun deleteEntry(source: StorageSource, path: String): AppResult<Unit> =
        runCatching {
            if (bridge.delete(path)) AppResult.Success(Unit) else AppResult.Failure(AppError.NotFound)
        }.getOrElse { AppResult.Failure(AppError.Unknown(it.message)) }

    override suspend fun moveEntry(
        source: StorageSource,
        sourcePath: String,
        targetParentPath: String
    ): AppResult<StorageEntry> = runCatching {
        AppResult.Success(bridge.move(sourcePath, targetParentPath).toStorageEntry(source.id))
    }.getOrElse { AppResult.Failure(AppError.Unknown(it.message)) }

    override suspend fun openReadStream(
        source: StorageSource,
        entry: StorageEntry,
        offset: Long
    ): AppResult<InputStream> = runCatching {
        AppResult.Success(bridge.openRead(entry.path, offset))
    }.getOrElse { AppResult.Failure(AppError.Unknown(it.message)) }

    override suspend fun writeStream(
        source: StorageSource,
        parentPath: String,
        name: String,
        mimeType: String,
        sizeBytes: Long,
        input: InputStream,
        onProgress: (Long) -> Unit
    ): AppResult<StorageEntry> = runCatching {
        val effectiveParent = parentPath.ifBlank { source.rootPath.orEmpty() }
        val written = bridge.write(effectiveParent, name, input, onProgress)
        AppResult.Success(written.toStorageEntry(source.id))
    }.getOrElse { AppResult.Failure(AppError.TransferFailed(it.message)) }

    override fun upload(request: StorageUploadRequest): Flow<StorageTransferProgress> = flow {
        val src = File(request.localPath)
        if (!src.isFile) error("Source file not found: ${request.localPath}")
        val total = src.length()
        emit(StorageTransferProgress.InProgress(0L, total, 0, 1))
        val entry = src.inputStream().use { input ->
            bridge.write(request.containerId, request.targetName, input)
        }
        val sha = Hashing.sha256(File(entry.path))
        emit(StorageTransferProgress.Completed(entry.path, sha))
    }.flowOn(Dispatchers.IO)

    override fun download(request: StorageDownloadRequest): Flow<StorageTransferProgress> = flow {
        val target = File(request.targetPath)
        target.parentFile?.mkdirs()
        emit(StorageTransferProgress.InProgress(0L, request.expectedSizeBytes, 0, 1))
        bridge.openRead(request.objectId).use { input ->
            target.outputStream().use { out -> input.copyTo(out) }
        }
        val sha = Hashing.sha256(target)
        emit(StorageTransferProgress.Completed(target.absolutePath, sha))
    }.flowOn(Dispatchers.IO)

    override suspend fun delete(containerId: String, objectId: String): AppResult<Unit> =
        if (bridge.delete(objectId)) AppResult.Success(Unit) else AppResult.Failure(AppError.NotFound)

    override suspend fun move(
        containerId: String,
        objectId: String,
        destinationFolderId: String?
    ): AppResult<Unit> = runCatching {
        bridge.move(objectId, destinationFolderId ?: containerId)
        AppResult.Success(Unit)
    }.getOrElse { AppResult.Failure(AppError.Unknown(it.message)) }

    override suspend fun verifyIntegrity(
        containerId: String,
        objectId: String,
        expectedSha256: String
    ): AppResult<Boolean> = runCatching {
        val file = File(objectId)
        if (!file.isFile) return@runCatching AppResult.Failure(AppError.NotFound)
        AppResult.Success(Hashing.sha256(file).equals(expectedSha256, ignoreCase = true))
    }.getOrElse { AppResult.Failure(AppError.Unknown(it.message)) }

    private fun LocalFileEntry.toStorageEntry(sourceId: String): StorageEntry {
        val mime = if (isDirectory) "inode/directory" else MimeTypes.fromFileName(name)
        return StorageEntry(
            entryId = "$sourceId::$path",
            sourceId = sourceId,
            sourceType = StorageProviderType.LOCAL,
            parentPath = parentPath,
            path = path,
            name = name,
            isDirectory = isDirectory,
            sizeBytes = sizeBytes,
            mimeType = mime,
            category = FileCategory.fromMimeType(mime),
            modifiedAt = modifiedAt,
            localPath = if (!isDirectory && path.startsWith("/")) path else null,
            remoteObjectId = path
        )
    }
}
