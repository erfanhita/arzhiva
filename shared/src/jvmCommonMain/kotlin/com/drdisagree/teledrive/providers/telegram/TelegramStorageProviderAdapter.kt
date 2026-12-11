package com.drdisagree.teledrive.providers.telegram

import com.drdisagree.teledrive.core.common.AppError
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.files.Hashing
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramLimits
import com.drdisagree.teledrive.core.transfer.FileParts
import com.drdisagree.teledrive.data.local.dao.FilePartDao
import com.drdisagree.teledrive.domain.repository.ChannelRepository
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.domain.storage.StorageCapabilities
import com.drdisagree.teledrive.domain.storage.StorageContainer
import com.drdisagree.teledrive.domain.storage.StorageDownloadRequest
import com.drdisagree.teledrive.domain.storage.StorageProvider
import com.drdisagree.teledrive.domain.storage.StorageProviderType
import com.drdisagree.teledrive.domain.storage.StorageTransferProgress
import com.drdisagree.teledrive.domain.storage.StorageUploadRequest
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow

/**
 * Operational Phase 1 [StorageProvider] backed by ARZHIVA's Telegram MTProto engine,
 * 512 MiB multipart chunking ([FileParts]), and Room manifest index.
 *
 * All Telegram-specific mechanics (TDLib/TDLight, FloodWait, per-document caps, chunking) stay
 * strictly encapsulated inside this adapter.
 */
class TelegramStorageProviderAdapter(
    private val telegramClient: TelegramClient,
    private val channelRepository: ChannelRepository,
    private val fileRepository: FileRepository,
    private val transferRepository: TransferRepository,
    private val filePartDao: FilePartDao
) : StorageProvider {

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
}
