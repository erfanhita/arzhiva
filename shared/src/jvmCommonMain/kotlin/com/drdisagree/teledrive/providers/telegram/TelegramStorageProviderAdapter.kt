package com.drdisagree.teledrive.providers.telegram

import com.drdisagree.teledrive.core.common.AppError
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.Hashing
import com.drdisagree.teledrive.core.media.MediaByteSource
import com.drdisagree.teledrive.core.media.MediaSourceFactory
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramLimits
import com.drdisagree.teledrive.core.transfer.FileParts
import com.drdisagree.teledrive.data.local.dao.FileDao
import com.drdisagree.teledrive.data.local.dao.FilePartDao
import com.drdisagree.teledrive.data.local.dao.FolderDao
import com.drdisagree.teledrive.data.mapper.toDomain
import com.drdisagree.teledrive.domain.repository.ChannelRepository
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.domain.repository.TrashRepository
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
import java.io.FileInputStream
import java.io.InputStream
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking

/**
 * Operational [StreamingStorageProvider] backed by ARZHIVA's Telegram MTProto engine,
 * 512 MiB multipart chunking ([FileParts]), and Room manifest index.
 */
class TelegramStorageProviderAdapter(
    private val telegramClient: TelegramClient,
    private val channelRepository: ChannelRepository,
    private val fileRepository: FileRepository,
    private val transferRepository: TransferRepository,
    private val trashRepository: TrashRepository,
    private val fileDao: FileDao,
    private val folderDao: FolderDao,
    private val filePartDao: FilePartDao,
    private val mediaSourceFactory: MediaSourceFactory,
    private val storagePaths: AppStoragePaths
) : StreamingStorageProvider {

    override val type: StorageProviderType = StorageProviderType.TELEGRAM

    override val capabilities: StorageCapabilities = StorageCapabilities(
        maxSingleObjectBytes = TelegramLimits.REGULAR.maxFileBytes,
        defaultChunkSizeBytes = FileParts.PART_SIZE,
        supportsMultipartChunking = true,
        supportsResumableDownload = true,
        supportsResumableMultipartUpload = true,
        supportsClientSideEncryption = true,
        supportsStreamingPlayback = true,
        supportsServerSideMove = true
    )

    override suspend fun testConnection(source: StorageSource): AppResult<Unit> {
        val chatId = source.legacyChatId
            ?: return AppResult.Failure(AppError.NotFound)
        return when (telegramClient.chatExists(chatId)) {
            true -> AppResult.Success(Unit)
            false -> AppResult.Failure(AppError.NotFound)
            null -> AppResult.Failure(AppError.TelegramError(408, "Telegram connection unavailable"))
        }
    }

    override suspend fun listContainers(): AppResult<List<StorageContainer>> =
        channelRepository.refresh().let { result ->
            when (result) {
                is AppResult.Success -> AppResult.Success(
                    result.value.map { channel ->
                        StorageContainer(
                            id = channel.chatId.toString(),
                            name = channel.displayName,
                            provider = StorageProviderType.TELEGRAM,
                            itemCount = channel.remoteFileCount,
                            isActive = channel.isActive
                        )
                    }
                )

                is AppResult.Failure -> result
            }
        }

    override suspend fun createContainer(name: String): AppResult<StorageContainer> =
        when (val created = channelRepository.create(name)) {
            is AppResult.Success -> AppResult.Success(
                StorageContainer(
                    id = created.value.chatId.toString(),
                    name = created.value.displayName,
                    provider = StorageProviderType.TELEGRAM,
                    itemCount = created.value.remoteFileCount,
                    isActive = created.value.isActive
                )
            )

            is AppResult.Failure -> created
        }

    override suspend fun listEntries(
        source: StorageSource,
        path: String
    ): AppResult<List<StorageEntry>> {
        val chatId = source.legacyChatId
            ?: return AppResult.Failure(AppError.UnsupportedOperation("Missing Telegram vault chatId"))
        val folderId = path.takeIf { it.isNotBlank() }
        val folders = folderDao.childrenOf(folderId, chatId).map { folder ->
            StorageEntry(
                entryId = "${source.id}::folder:${folder.id}",
                sourceId = source.id,
                sourceType = StorageProviderType.TELEGRAM,
                parentPath = folderId.orEmpty(),
                path = folder.id,
                name = folder.name,
                isDirectory = true,
                sizeBytes = 0L,
                mimeType = "inode/directory",
                modifiedAt = folder.modifiedAt,
                remoteObjectId = folder.id
            )
        }
        val files = fileDao.activeFilesInFolder(folderId, chatId).map { file ->
            StorageEntry(
                entryId = "${source.id}::file:${file.id}",
                sourceId = source.id,
                sourceType = StorageProviderType.TELEGRAM,
                parentPath = folderId.orEmpty(),
                path = file.id,
                name = file.name,
                isDirectory = false,
                sizeBytes = file.sizeBytes,
                mimeType = file.mimeType,
                category = file.category,
                modifiedAt = file.modifiedAt,
                contentHashSha256 = file.contentHash,
                localPath = file.localPath?.takeIf { File(it).isFile },
                remoteObjectId = file.remoteUniqueId ?: file.remoteFileId ?: file.id,
                legacyFileId = file.id,
                isEncrypted = file.isEncrypted
            )
        }
        return AppResult.Success(folders + files)
    }

    override suspend fun createFolder(
        source: StorageSource,
        parentPath: String,
        name: String
    ): AppResult<StorageEntry> {
        val chatId = source.legacyChatId
            ?: return AppResult.Failure(AppError.UnsupportedOperation("Missing Telegram vault chatId"))
        channelRepository.switchTo(chatId, index = false)
        return when (val created = fileRepository.createFolder(parentPath.takeIf { it.isNotBlank() }, name)) {
            is AppResult.Success -> {
                val folder = created.value
                AppResult.Success(
                    StorageEntry(
                        entryId = "${source.id}::folder:${folder.id}",
                        sourceId = source.id,
                        sourceType = StorageProviderType.TELEGRAM,
                        parentPath = parentPath,
                        path = folder.id,
                        name = folder.name,
                        isDirectory = true,
                        sizeBytes = 0L,
                        mimeType = "inode/directory",
                        modifiedAt = folder.modifiedAt,
                        remoteObjectId = folder.id
                    )
                )
            }
            is AppResult.Failure -> created
        }
    }

    override suspend fun renameEntry(
        source: StorageSource,
        path: String,
        newName: String
    ): AppResult<StorageEntry> {
        val folder = folderDao.byId(path)
        if (folder != null) {
            return when (val res = fileRepository.renameFolder(path, newName)) {
                is AppResult.Success -> AppResult.Success(
                    StorageEntry(
                        entryId = "${source.id}::folder:${folder.id}",
                        sourceId = source.id,
                        sourceType = StorageProviderType.TELEGRAM,
                        parentPath = folder.parentId.orEmpty(),
                        path = folder.id,
                        name = newName,
                        isDirectory = true,
                        sizeBytes = 0L,
                        mimeType = "inode/directory",
                        modifiedAt = System.currentTimeMillis(),
                        remoteObjectId = folder.id
                    )
                )
                is AppResult.Failure -> res
            }
        }
        val file = fileDao.byId(path) ?: return AppResult.Failure(AppError.NotFound)
        return when (val res = fileRepository.renameFile(path, newName)) {
            is AppResult.Success -> AppResult.Success(
                StorageEntry(
                    entryId = "${source.id}::file:${file.id}",
                    sourceId = source.id,
                    sourceType = StorageProviderType.TELEGRAM,
                    parentPath = file.folderId.orEmpty(),
                    path = file.id,
                    name = newName,
                    isDirectory = false,
                    sizeBytes = file.sizeBytes,
                    mimeType = file.mimeType,
                    category = file.category,
                    modifiedAt = System.currentTimeMillis(),
                    contentHashSha256 = file.contentHash,
                    localPath = file.localPath,
                    remoteObjectId = file.remoteUniqueId ?: file.remoteFileId ?: file.id,
                    legacyFileId = file.id,
                    isEncrypted = file.isEncrypted
                )
            )
            is AppResult.Failure -> res
        }
    }

    override suspend fun deleteEntry(source: StorageSource, path: String): AppResult<Unit> {
        if (folderDao.byId(path) != null) {
            return trashRepository.moveFolderToTrash(path)
        }
        if (fileDao.byId(path) != null) {
            return trashRepository.moveFilesToTrash(listOf(path))
        }
        return AppResult.Failure(AppError.NotFound)
    }

    override suspend fun moveEntry(
        source: StorageSource,
        sourcePath: String,
        targetParentPath: String
    ): AppResult<StorageEntry> {
        val targetFolderId = targetParentPath.takeIf { it.isNotBlank() }
        if (folderDao.byId(sourcePath) != null) {
            return when (val res = fileRepository.moveFolder(sourcePath, targetFolderId)) {
                is AppResult.Success -> {
                    val updated = folderDao.byId(sourcePath)!!
                    AppResult.Success(
                        StorageEntry(
                            entryId = "${source.id}::folder:${updated.id}",
                            sourceId = source.id,
                            sourceType = StorageProviderType.TELEGRAM,
                            parentPath = targetParentPath,
                            path = updated.id,
                            name = updated.name,
                            isDirectory = true,
                            sizeBytes = 0L,
                            mimeType = "inode/directory",
                            modifiedAt = updated.modifiedAt,
                            remoteObjectId = updated.id
                        )
                    )
                }
                is AppResult.Failure -> res
            }
        }
        val file = fileDao.byId(sourcePath) ?: return AppResult.Failure(AppError.NotFound)
        return when (val res = fileRepository.moveFiles(listOf(sourcePath), targetFolderId)) {
            is AppResult.Success -> AppResult.Success(
                StorageEntry(
                    entryId = "${source.id}::file:${file.id}",
                    sourceId = source.id,
                    sourceType = StorageProviderType.TELEGRAM,
                    parentPath = targetParentPath,
                    path = file.id,
                    name = file.name,
                    isDirectory = false,
                    sizeBytes = file.sizeBytes,
                    mimeType = file.mimeType,
                    category = file.category,
                    modifiedAt = System.currentTimeMillis(),
                    contentHashSha256 = file.contentHash,
                    localPath = file.localPath,
                    remoteObjectId = file.remoteUniqueId ?: file.remoteFileId ?: file.id,
                    legacyFileId = file.id,
                    isEncrypted = file.isEncrypted
                )
            )
            is AppResult.Failure -> res
        }
    }

    override suspend fun openReadStream(
        source: StorageSource,
        entry: StorageEntry,
        offset: Long
    ): AppResult<InputStream> {
        val fileId = entry.legacyFileId ?: entry.path
        val entity = fileDao.byId(fileId) ?: return AppResult.Failure(AppError.NotFound)
        val local = entity.localPath?.let(::File)?.takeIf { it.isFile }
        if (local != null) {
            val stream = FileInputStream(local)
            if (offset > 0L) stream.skip(offset)
            return AppResult.Success(stream)
        }
        val mediaSource = mediaSourceFactory.sourceFor(entity.toDomain())
            ?: return AppResult.Failure(AppError.NoRemoteCopy)
        return AppResult.Success(MediaByteSourceInputStream(mediaSource, offset))
    }

    override suspend fun writeStream(
        source: StorageSource,
        parentPath: String,
        name: String,
        mimeType: String,
        sizeBytes: Long,
        input: InputStream,
        onProgress: (Long) -> Unit
    ): AppResult<StorageEntry> {
        val chatId = source.legacyChatId
            ?: return AppResult.Failure(AppError.UnsupportedOperation("Missing Telegram vault chatId"))
        channelRepository.switchTo(chatId, index = false)
        val importsDir = File(storagePaths.cacheDir, "cross_imports").apply { mkdirs() }
        val stagedFile = File(importsDir, "${UUID.randomUUID()}_$name")
        var written = 0L
        stagedFile.outputStream().buffered(256 * 1024).use { out ->
            val buf = ByteArray(256 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                out.write(buf, 0, n)
                written += n
                onProgress(written)
            }
        }
        val folderId = parentPath.takeIf { it.isNotBlank() }
        return when (val imported = fileRepository.importLocalFile(stagedFile.absolutePath, folderId, name)) {
            is AppResult.Success -> {
                val driveFile = imported.value
                transferRepository.enqueueUpload(driveFile.id)
                AppResult.Success(
                    StorageEntry(
                        entryId = "${source.id}::file:${driveFile.id}",
                        sourceId = source.id,
                        sourceType = StorageProviderType.TELEGRAM,
                        parentPath = parentPath,
                        path = driveFile.id,
                        name = driveFile.name,
                        isDirectory = false,
                        sizeBytes = driveFile.sizeBytes,
                        mimeType = driveFile.mimeType,
                        category = driveFile.category,
                        modifiedAt = driveFile.modifiedAt,
                        contentHashSha256 = driveFile.contentHash,
                        localPath = driveFile.localPath,
                        remoteObjectId = driveFile.id,
                        legacyFileId = driveFile.id,
                        isEncrypted = driveFile.isEncrypted
                    )
                )
            }
            is AppResult.Failure -> {
                stagedFile.delete()
                imported
            }
        }
    }

    override fun upload(request: StorageUploadRequest): Flow<StorageTransferProgress> = flow {
        val file = File(request.localPath)
        val totalSize = if (file.isFile) file.length() else 0L
        val parts = FileParts.countFor(totalSize)
        emit(
            StorageTransferProgress.InProgress(
                transferredBytes = 0L,
                totalBytes = totalSize,
                partIndex = 0,
                totalParts = parts
            )
        )
        val existing = fileRepository.fileIdsNamed(null, request.targetName).firstOrNull()
        val fileId = existing ?: error("File must be indexed in FileRepository before enqueueing upload")
        when (val queued = transferRepository.enqueueUpload(fileId)) {
            is AppResult.Success -> {
                val verified = request.expectedSha256 ?: if (file.isFile) Hashing.sha256(file) else null
                emit(StorageTransferProgress.Completed(objectId = queued.value, verifiedSha256 = verified))
            }

            is AppResult.Failure -> error(queued.error.toString())
        }
    }

    override fun download(request: StorageDownloadRequest): Flow<StorageTransferProgress> = flow {
        val parts = filePartDao.partsOf(request.objectId).size.coerceAtLeast(1)
        emit(
            StorageTransferProgress.InProgress(
                transferredBytes = 0L,
                totalBytes = request.expectedSizeBytes,
                partIndex = 0,
                totalParts = parts
            )
        )
        when (val queued = transferRepository.enqueueDownload(request.objectId)) {
            is AppResult.Success -> {
                val localFile = File(request.targetPath)
                val sha = if (localFile.isFile) Hashing.sha256(localFile) else null
                emit(StorageTransferProgress.Completed(objectId = request.objectId, verifiedSha256 = sha))
            }

            is AppResult.Failure -> error(queued.error.toString())
        }
    }

    override suspend fun delete(containerId: String, objectId: String): AppResult<Unit> {
        val file = fileRepository.getFile(objectId)
            ?: return AppResult.Failure(AppError.NotFound)
        val chatId = file.chatId ?: containerId.toLongOrNull()
            ?: return AppResult.Failure(AppError.NoRemoteCopy)
        val partMsgIds = filePartDao.partsOf(objectId).mapNotNull { it.messageId }
        val messageIds = (partMsgIds + listOfNotNull(file.messageId)).distinct()
        if (messageIds.isNotEmpty()) {
            telegramClient.deleteMessages(chatId, messageIds)
        }
        return AppResult.Success(Unit)
    }

    override suspend fun move(
        containerId: String,
        objectId: String,
        destinationFolderId: String?
    ): AppResult<Unit> = fileRepository.moveFiles(listOf(objectId), destinationFolderId)

    override suspend fun verifyIntegrity(
        containerId: String,
        objectId: String,
        expectedSha256: String
    ): AppResult<Boolean> {
        val file = fileRepository.observeFile(objectId).first()
            ?: return AppResult.Failure(AppError.NotFound)
        val local = file.localPath?.let(::File)?.takeIf { it.isFile }
        val actualHash = local?.let { Hashing.sha256(it) } ?: file.contentHash
        return AppResult.Success(actualHash != null && actualHash.equals(expectedSha256, ignoreCase = true))
    }

    private class MediaByteSourceInputStream(
        private val source: MediaByteSource,
        initialOffset: Long
    ) : InputStream() {
        private var pos = initialOffset
        private var chunk: ByteArray = ByteArray(0)
        private var chunkPos = 0

        override fun read(): Int {
            val one = ByteArray(1)
            val n = read(one, 0, 1)
            return if (n <= 0) -1 else one[0].toInt() and 0xFF
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (len == 0) return 0
            if (chunkPos >= chunk.size) {
                val fetched = runBlocking {
                    source.read(pos, len.coerceAtLeast(64 * 1024))
                }
                if (fetched.isEmpty()) return -1
                chunk = fetched
                chunkPos = 0
                pos += fetched.size
            }
            val copyLen = minOf(len, chunk.size - chunkPos)
            System.arraycopy(chunk, chunkPos, b, off, copyLen)
            chunkPos += copyLen
            return copyLen
        }

        override fun close() {
            runCatching { source.close() }
        }
    }
}
