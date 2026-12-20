package com.arzhiva.core.transfer

import com.arzhiva.core.common.SafeLog
import com.arzhiva.core.crypto.CryptoKeys
import com.arzhiva.core.crypto.KeyUnavailableException
import com.arzhiva.core.crypto.StreamCrypto
import com.arzhiva.core.crypto.WrappedKeyRepository
import com.arzhiva.core.files.AppStoragePaths
import com.arzhiva.core.files.DownloadWriter
import com.arzhiva.core.files.FileImporter
import com.arzhiva.core.files.Hashing
import com.arzhiva.core.files.LocalCopyDeleter
import com.arzhiva.core.files.MimeTypes
import com.arzhiva.core.files.PartialDownload
import com.arzhiva.core.media.ThumbnailStore
import com.arzhiva.core.telegram.TelegramClient
import com.arzhiva.core.telegram.TelegramConnectionState
import com.arzhiva.core.telegram.TelegramDownloadEvent
import com.arzhiva.core.telegram.TelegramException
import com.arzhiva.core.telegram.RemoteDocument
import com.arzhiva.core.telegram.TelegramLimits
import com.arzhiva.core.telegram.TelegramUploadEvent
import com.arzhiva.data.local.dao.BackupDao
import com.arzhiva.data.local.dao.FileDao
import com.arzhiva.data.local.dao.FilePartDao
import com.arzhiva.data.local.dao.TransferDao
import com.arzhiva.data.local.entity.BackupRecordEntity
import com.arzhiva.data.local.entity.FileEntity
import com.arzhiva.data.local.entity.FilePartEntity
import com.arzhiva.data.local.entity.TransferEntity
import com.arzhiva.data.remote.telegram.ManifestCodec
import com.arzhiva.data.remote.telegram.RemoteFileManifest
import com.arzhiva.data.sync.FileBase
import com.arzhiva.data.sync.FolderPathResolver
import com.arzhiva.domain.model.BackupState
import com.arzhiva.domain.model.FileCategory
import com.arzhiva.domain.model.TransferStage
import com.arzhiva.domain.model.TransferState
import com.arzhiva.domain.model.TransferType
import com.arzhiva.domain.repository.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds

/**
 * Pause and cancel are cooperative: the row is checked on each progress event and TDLib is stopped
 * by aborting collection.
 */
class TransferExecutor(
    private val messages: TransferErrorMessages,
    private val storagePaths: AppStoragePaths,
    private val telegramClient: TelegramClient,
    private val transferDao: TransferDao,
    private val fileDao: FileDao,
    private val backupDao: BackupDao,
    private val manifestCodec: ManifestCodec,
    private val folderPathResolver: FolderPathResolver,
    private val thumbnailStore: ThumbnailStore,
    private val streamCrypto: StreamCrypto,
    private val wrappedKeyRepository: WrappedKeyRepository,
    private val downloadWriter: DownloadWriter,
    private val fileImporter: FileImporter,
    private val settingsRepository: SettingsRepository,
    private val filePartDao: FilePartDao,
    private val partUploader: PartUploader,
    private val partDownloader: PartDownloader,
    private val apkIconUploader: ApkIconUploader,
    private val localCopyDeleter: LocalCopyDeleter,
    private val uploadVerifier: UploadVerifier
) {

    @Volatile
    internal var stallTimeoutMs: Long = STALL_TIMEOUT_MS

    @Volatile
    internal var disconnectedTimeoutMs: Long = DISCONNECTED_STALL_TIMEOUT_MS

    /**
     * A dead connection stops emitting without an error, which would leave the row RUNNING forever.
     * When TDLib itself is disconnected (e.g. VPN off / blocked), fail fast after
     * [disconnectedTimeoutMs] instead of waiting the full [stallTimeoutMs].
     */
    private fun <T> Flow<T>.failWhenIdle(
        message: String,
        disconnectedMessage: String = messages.connectionUnavailable
    ): Flow<T> = channelFlow {
        val relay = Channel<T>(Channel.BUFFERED)
        val connectionFlow = runCatching { telegramClient.connectionState }.getOrNull()
        val producer = launch {
            try {
                collect { relay.send(it) }
                relay.close()
            } catch (e: Throwable) {
                relay.close(e)
            }
        }
        val disconnectWatch = connectionFlow?.let { states ->
            launch {
                states.collectLatest { state ->
                    if (state == TelegramConnectionState.CONNECTING ||
                        state == TelegramConnectionState.WAITING_FOR_NETWORK
                    ) {
                        delay(disconnectedTimeoutMs.milliseconds)
                        relay.close(
                            TelegramException(CONNECTION_UNREACHABLE_CODE, disconnectedMessage)
                        )
                    }
                }
            }
        }
        try {
            while (true) {
                val received =
                    withTimeoutOrNull(stallTimeoutMs.milliseconds) { relay.receiveCatching() }
                        ?: throw TelegramException(STALL_CODE, message)
                received.exceptionOrNull()?.let { throw it }
                if (received.isClosed) break
                send(received.getOrThrow())
            }
        } finally {
            disconnectWatch?.cancel()
            producer.cancel()
        }
    }

    suspend fun reconnectIfNeeded() {
        val state = runCatching { telegramClient.connectionState.value }.getOrNull() ?: return
        if (state == TelegramConnectionState.CONNECTING ||
            state == TelegramConnectionState.WAITING_FOR_NETWORK
        ) {
            runCatching { telegramClient.reconnect() }
        }
    }

    suspend fun execute(transfer: TransferEntity): TransferOutcome = try {
        when (transfer.type) {
            TransferType.UPLOAD, TransferType.BACKUP -> executeUpload(transfer)
            TransferType.DOWNLOAD, TransferType.RESTORE -> executeDownload(transfer)
        }
    } catch (_: KeyUnavailableException) {
        TransferOutcome.Failed(messages.keyMissing)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        SafeLog.w(TAG, "Transfer ${transfer.id} failed unexpectedly", e)
        TransferOutcome.Failed(messages.unexpected)
    }

    private suspend fun executeUpload(transfer: TransferEntity): TransferOutcome {
        val fileId = transfer.fileId
            ?: return TransferOutcome.Failed(messages.noFileReference)
        val prefs = settingsRepository.preferences.first()
        val existingEntity = fileDao.byId(fileId)
        val entity = existingEntity ?: run {
            val path = transfer.localPath?.takeIf { File(it).exists() }
                ?: return TransferOutcome.Failed(messages.fileRecordMissing)
            val source = File(path)
            val mime = MimeTypes.fromFileName(transfer.displayName)
            val now = System.currentTimeMillis()
            FileEntity(
                id = fileId,
                folderId = null,
                name = transfer.displayName,
                sizeBytes = source.length().takeIf { it > 0 } ?: transfer.sizeBytes,
                mimeType = mime,
                category = FileCategory.fromMimeType(mime),
                localPath = path,
                contentHash = null,
                chatId = prefs.storageChatId ?: transfer.chatId,
                messageId = null,
                remoteFileId = null,
                remoteUniqueId = null,
                backupState = BackupState.UPLOADING,
                isAvailableOffline = true,
                createdAt = now,
                modifiedAt = now,
                addedAt = now
            ).also { fileDao.upsert(it) }
        }
        val localPath = entity.localPath
            ?: return TransferOutcome.Failed(messages.noLocalCopy, permanent = true)
        val sourceFile = File(localPath)
        if (!sourceFile.exists()) {
            fileDao.setLocalPath(entity.id, null)
            if (entity.messageId == null && entity.trashedAt == null) {
                fileDao.deleteByIds(listOf(entity.id))
                filePartDao.deleteFor(listOf(entity.id))
            } else {
                fileDao.setBackupStateIfLocalOnly(entity.id, BackupState.FAILED)
            }
            return TransferOutcome.Failed(messages.localFileGone, permanent = true)
        }

        val chatId = (if (existingEntity == null) prefs.storageChatId ?: transfer.chatId else transfer.chatId)
            ?: entity.chatId
            ?: telegramClient.ensureStorageChat(prefs.storageChatId).also { resolved ->
                if (resolved != prefs.storageChatId) {
                    settingsRepository.update { it.copy(storageChatId = resolved) }
                }
            }

        val encrypt = prefs.encryptFiles && prefs.keyBackupCreated
        val uploadSize = sourceFile.length()
        val sizeChanged = entity.sizeBytes != uploadSize
        val hashUpFront = uploadSize <= EAGER_HASH_LIMIT ||
                !splitsIntoParts(entity, sourceFile, encrypt)
        val contentHash = when {
            !hashUpFront -> entity.contentHash
            sizeChanged -> Hashing.sha256(sourceFile)
            else -> entity.contentHash ?: Hashing.sha256(sourceFile)
        }
        if (sizeChanged || (contentHash != null && contentHash != entity.contentHash)) {
            fileDao.upsert(entity.copy(sizeBytes = uploadSize, contentHash = contentHash))
        }
        val supersededMessageId = entity.messageId
            ?.takeIf { transfer.type != TransferType.BACKUP }
            ?.takeIf { entity.chatId == chatId && filePartDao.countOf(entity.id) == 0 }

        val rawIconPath = thumbnailStore.uploadThumbnailFile(entity.id)?.absolutePath
        val iconFileId = apkIconUploader.uploadIconIfApk(entity, chatId, encrypt)
        val previewPath = if (encrypt) null else rawIconPath

        val manifest = RemoteFileManifest(
            fileId = entity.id,
            name = entity.name,
            folderPath = folderPathResolver.pathOf(entity.folderId),
            folderId = entity.folderId,
            mimeType = entity.mimeType,
            sizeBytes = uploadSize,
            contentHash = contentHash,
            hidden = entity.isHidden,
            archived = entity.isArchived,
            encrypted = encrypt,
            createdAt = entity.createdAt,
            modifiedAt = entity.modifiedAt,
            width = entity.width,
            height = entity.height,
            durationMs = entity.durationMs,
            iconFileId = iconFileId
        )
        val caption = manifestCodec.encode(manifest, encrypt)

        fileDao.setBackupState(entity.id, BackupState.UPLOADING)

        if (splitsIntoParts(entity, sourceFile, encrypt)) {
            return uploadInParts(
                transfer = transfer,
                entity = entity,
                sourceFile = sourceFile,
                localPath = localPath,
                chatId = chatId,
                manifest = manifest,
                encrypt = encrypt,
                contentHash = contentHash,
                supersededMessageId = supersededMessageId,
                previewPath = previewPath
            )
        }

        var stagingFile: File? = null
        val (uploadPath, uploadName) = if (encrypt) {
            val staging = withContext(Dispatchers.IO) {
                prepareEncryptedStaging(entity.id, sourceFile, uploadSize)
            }
            stagingFile = staging
            staging.absolutePath to "${entity.id}.tde"
        } else {
            sourceFile.absolutePath to entity.name
        }

        val startedAt = System.currentTimeMillis()
        val ticker = ProgressTicker().apply { start(0, startedAt) }
        var cleanupStaging = false

        return try {
            var outcome: TransferOutcome =
                TransferOutcome.Failed(messages.uploadEnded)
            telegramClient.uploadDocument(
                chatId = chatId,
                localPath = uploadPath,
                fileName = uploadName,
                mimeType = if (encrypt) "application/octet-stream" else entity.mimeType,
                caption = caption,
                thumbnailPath = previewPath
            ).failWhenIdle(messages.uploadStalled).collect { event ->
                currentCoroutineContext().ensureActive()
                when (event) {
                    is TelegramUploadEvent.Started -> Unit
                    is TelegramUploadEvent.Progress -> {
                        val now = System.currentTimeMillis()
                        ticker.tick(event.transferredBytes, now)?.let { speed ->
                            transferDao.updateProgress(
                                transfer.id, event.transferredBytes, speed, now
                            )
                        }
                        checkControl(transfer.id)
                    }

                    is TelegramUploadEvent.Completed -> {
                        cleanupStaging = true
                        val document = event.document
                        val check = if (encrypt) {
                            verifySealed(document, sourceFile, uploadSize, stagingFile)
                        } else {
                            UploadCheck.VERIFIED
                        }
                        if (check == UploadCheck.DAMAGED) {
                            runCatching {
                                telegramClient.deleteMessages(
                                    document.chatId,
                                    listOf(document.messageId)
                                )
                            }
                            outcome = TransferOutcome.Failed(messages.uploadDamaged, damaged = true)
                            return@collect
                        }
                        fileDao.setRemoteMapping(
                            id = entity.id,
                            chatId = document.chatId,
                            messageId = document.messageId,
                            remoteFileId = document.remoteFileId,
                            remoteUniqueId = document.uniqueFileId,
                            state = BackupState.BACKED_UP,
                            encrypted = encrypt,
                            iconFileId = iconFileId
                        )
                        fileDao.setRemoteBase(entity.id, FileBase.of(manifest).toText())
                        if (transfer.type == TransferType.BACKUP) {
                            backupDao.upsertRecord(
                                BackupRecordEntity(
                                    id = UUID.randomUUID().toString(),
                                    sourcePath = localPath,
                                    fileId = entity.id,
                                    sizeBytes = uploadSize,
                                    modifiedAt = sourceFile.lastModified(),
                                    contentHash = contentHash,
                                    backedUpAt = System.currentTimeMillis(),
                                    chatId = document.chatId
                                )
                            )
                        }
                        supersededMessageId
                            ?.takeIf { it != document.messageId }
                            ?.let { stale ->
                                runCatching {
                                    telegramClient.deleteMessages(chatId, listOf(stale))
                                }
                            }
                        if (check == UploadCheck.VERIFIED) {
                            releaseLocalCopy(transfer, entity, localPath, contentHash, uploadSize)
                        }
                        transferDao.setCompleted(transfer.id, System.currentTimeMillis())
                        outcome = TransferOutcome.Completed
                    }
                }
            }
            outcome
        } catch (e: TransferControlException) {
            if (!e.paused) cleanupStaging = true
            fileDao.setBackupStateIfLocalOnly(
                entity.id,
                if (e.paused) BackupState.QUEUED else BackupState.NONE
            )
            if (e.paused) TransferOutcome.Paused else TransferOutcome.Canceled
        } catch (e: TelegramException) {
            fileDao.setBackupStateIfLocalOnly(entity.id, BackupState.FAILED)
            TransferOutcome.Failed(
                message = e.message,
                retryAfterSeconds = e.retryAfterSeconds,
                connectionUnavailable = e.code == CONNECTION_UNREACHABLE_CODE
            )
        } finally {
            // Preserve staging across Pause / network drops so TDLib resumes the same encrypted
            // bytes without re-encrypting; delete only on completion, damage, or explicit cancel.
            if (cleanupStaging) deleteStaging(stagingFile)
            clearUploadThumbnail(entity.id)
        }
    }

    /**
     * A file already split stays split; the limit is checked against the sealed size, which grows
     * by a frame header per megabyte.
     */
    private suspend fun splitsIntoParts(
        entity: FileEntity,
        source: File,
        encrypt: Boolean
    ): Boolean {
        if (filePartDao.countOf(entity.id) > 0) return true
        val limit = runCatching { telegramClient.getLimits() }
            .getOrDefault(TelegramLimits.REGULAR)
            .maxFileBytes
        val plainSize = source.length()
        val uploadSize = if (encrypt) streamCrypto.storedSize(plainSize) else plainSize
        return FileParts.splits(uploadSize, limit)
    }

    private suspend fun uploadInParts(
        transfer: TransferEntity,
        entity: FileEntity,
        sourceFile: File,
        localPath: String,
        chatId: Long,
        manifest: RemoteFileManifest,
        encrypt: Boolean,
        contentHash: String?,
        supersededMessageId: Long?,
        previewPath: String?
    ): TransferOutcome {
        val ticker = ProgressTicker().apply { start(0, System.currentTimeMillis()) }
        var outcome: TransferOutcome =
            TransferOutcome.Failed(messages.uploadEnded)

        return try {
            partUploader.upload(entity, sourceFile, chatId, manifest, encrypt, previewPath)
                .failWhenIdle(messages.uploadStalled)
                .collect { event ->
                    currentCoroutineContext().ensureActive()
                    when (event) {
                        is PartUploadEvent.Progress -> {
                            val now = System.currentTimeMillis()
                            ticker.tick(event.transferredBytes, now)?.let { speed ->
                                transferDao.updateProgress(
                                    transfer.id, event.transferredBytes, speed, now
                                )
                            }
                            checkControl(transfer.id)
                        }

                        is PartUploadEvent.Sealing -> {
                            transferDao.setStage(
                                transfer.id,
                                TransferStage.SEALING,
                                System.currentTimeMillis()
                            )
                            checkControl(transfer.id)
                        }

                        is PartUploadEvent.PartDone -> {
                            transferDao.setStage(transfer.id, null, System.currentTimeMillis())
                            checkControl(transfer.id)
                        }

                        is PartUploadEvent.Completed -> {
                            val check = piecesOf(event.parts)
                                ?.let { uploadVerifier.verify(sourceFile, it, encrypt) }
                                ?: UploadCheck.UNVERIFIED
                            if (check == UploadCheck.DAMAGED) {
                                partUploader.discardParts(entity.id)
                                outcome = TransferOutcome.Failed(
                                    messages.uploadDamaged,
                                    damaged = true
                                )
                                return@collect
                            }
                            val first = event.parts.firstOrNull()
                                ?: error("Upload finished with no parts")
                            event.contentHash
                                ?.takeIf { it != entity.contentHash }
                                ?.let { fileDao.setContentHash(entity.id, it) }
                            fileDao.setPartCount(entity.id, event.parts.size)
                            fileDao.setRemoteMapping(
                                id = entity.id,
                                chatId = first.chatId,
                                messageId = first.messageId,
                                remoteFileId = first.remoteFileId,
                                remoteUniqueId = first.remoteUniqueId,
                                state = BackupState.BACKED_UP,
                                encrypted = encrypt,
                                iconFileId = manifest.iconFileId
                            )
                            fileDao.setRemoteBase(entity.id, FileBase.of(manifest).toText())
                            if (transfer.type == TransferType.BACKUP) {
                                backupDao.upsertRecord(
                                    BackupRecordEntity(
                                        id = UUID.randomUUID().toString(),
                                        sourcePath = localPath,
                                        fileId = entity.id,
                                        sizeBytes = manifest.sizeBytes,
                                        modifiedAt = sourceFile.lastModified(),
                                        contentHash = contentHash,
                                        backedUpAt = System.currentTimeMillis(),
                                        chatId = first.chatId
                                    )
                                )
                            }
                            supersededMessageId?.let { stale ->
                                runCatching {
                                    telegramClient.deleteMessages(chatId, listOf(stale))
                                }
                            }
                            val verifiedHash = contentHash ?: event.contentHash
                            if (check == UploadCheck.VERIFIED) {
                                releaseLocalCopy(
                                    transfer,
                                    entity,
                                    localPath,
                                    verifiedHash,
                                    manifest.sizeBytes
                                )
                            }
                            transferDao.setCompleted(transfer.id, System.currentTimeMillis())
                            outcome = TransferOutcome.Completed
                        }
                    }
                }
            outcome
        } catch (e: TransferControlException) {
            fileDao.setBackupStateIfLocalOnly(
                entity.id,
                if (e.paused) BackupState.QUEUED else BackupState.NONE
            )
            if (!e.paused) {
                if (fileDao.byId(entity.id)?.messageId == null) {
                    partUploader.discardParts(entity.id)
                } else {
                    withContext(Dispatchers.IO) { partUploader.discardLocalScratch(entity.id) }
                }
            }
            if (e.paused) TransferOutcome.Paused else TransferOutcome.Canceled
        } catch (e: TelegramException) {
            fileDao.setBackupStateIfLocalOnly(entity.id, BackupState.FAILED)
            TransferOutcome.Failed(
                message = e.message,
                retryAfterSeconds = e.retryAfterSeconds,
                connectionUnavailable = e.code == CONNECTION_UNREACHABLE_CODE
            )
        } finally {
            clearUploadThumbnail(entity.id)
        }
    }

    private suspend fun executeDownload(transfer: TransferEntity): TransferOutcome {
        val fileId = transfer.fileId
            ?: return TransferOutcome.Failed(messages.noFileReference)
        val entity = fileDao.byId(fileId)
            ?: return TransferOutcome.Failed(messages.fileRecordMissing)

        if (filePartDao.countOf(entity.id) > 1) return downloadInParts(transfer, entity)

        val remoteFileId = entity.remoteFileId
            ?: return TransferOutcome.Failed(messages.noRemoteCopy, permanent = true)

        val startedAt = System.currentTimeMillis()
        val ticker = ProgressTicker().apply { start(0, startedAt) }

        return try {
            var outcome: TransferOutcome =
                TransferOutcome.Failed(messages.downloadEnded)
            telegramClient.downloadDocument(remoteFileId)
                .failWhenIdle(messages.downloadStalled)
                .collect { event ->
                    currentCoroutineContext().ensureActive()
                    when (event) {
                        is TelegramDownloadEvent.Progress -> {
                            val now = System.currentTimeMillis()
                            ticker.tick(event.transferredBytes, now)?.let { speed ->
                                transferDao.updateProgress(
                                    transfer.id, event.transferredBytes, speed, now
                                )
                            }
                            checkControl(transfer.id)
                        }

                        is TelegramDownloadEvent.Completed -> {
                            outcome = finalizeDownload(transfer, entity.id, event.localPath)
                            if (outcome == TransferOutcome.Completed) {
                                runCatching { telegramClient.deleteLocalCopy(remoteFileId) }
                            }
                        }
                    }
                }
            outcome
        } catch (e: TransferControlException) {
            if (e.paused) TransferOutcome.Paused else TransferOutcome.Canceled
        } catch (e: TelegramException) {
            val messageGone = e.code != CONNECTION_UNREACHABLE_CODE &&
                !e.isRateLimit &&
                entity.chatId != null &&
                entity.messageId != null &&
                runCatching {
                    telegramClient.chatExists(entity.chatId) == false ||
                        (telegramClient.connectionState.value == TelegramConnectionState.READY &&
                            telegramClient.getDocument(entity.chatId, entity.messageId) == null)
                }.getOrDefault(false)
            if (messageGone) {
                val hasValidLocal = !entity.localPath.isNullOrBlank() && File(entity.localPath).exists()
                if (hasValidLocal) {
                    fileDao.detachRemote(entity.id)
                } else {
                    fileDao.deleteByIds(listOf(entity.id))
                    filePartDao.deleteFor(listOf(entity.id))
                }
                TransferOutcome.Failed(
                    message = "File was deleted from Telegram",
                    permanent = true
                )
            } else {
                TransferOutcome.Failed(
                    message = e.message,
                    retryAfterSeconds = e.retryAfterSeconds,
                    connectionUnavailable = e.code == CONNECTION_UNREACHABLE_CODE
                )
            }
        }
    }

    private suspend fun downloadInParts(
        transfer: TransferEntity,
        entity: FileEntity
    ): TransferOutcome {
        val folderPath = folderPathResolver.pathOf(entity.folderId)
        val target = downloadWriter.openPartial(
            fileName = entity.name,
            mimeType = entity.mimeType,
            folderPath = folderPath,
            token = transfer.localPath
        ) ?: return TransferOutcome.Failed(messages.saveFailed)
        transferDao.setLocalPath(transfer.id, target.token)

        val needed = entity.sizeBytes - target.length()
        val free = downloadWriter.freeBytes(folderPath)
        if (free != null && free < needed + SPACE_MARGIN_BYTES) {
            return TransferOutcome.Failed(messages.destinationFull(needed))
        }
        val cacheNeeded = FileParts.PART_SIZE + SPACE_MARGIN_BYTES
        if (storagePaths.filesDir.usableSpace in 1 until cacheNeeded) {
            return TransferOutcome.Failed(messages.cacheFull(cacheNeeded))
        }

        val ticker = ProgressTicker().apply { start(0, System.currentTimeMillis()) }
        var outcome: TransferOutcome =
            TransferOutcome.Failed(messages.downloadEnded)

        return try {
            partDownloader.download(entity.id, entity.isEncrypted, target)
                .failWhenIdle(messages.downloadStalled)
                .collect { event ->
                    currentCoroutineContext().ensureActive()
                    when (event) {
                        is PartDownloadEvent.Progress -> {
                            val now = System.currentTimeMillis()
                            transferDao.setStage(transfer.id, null, now)
                            ticker.tick(event.transferredBytes, now)?.let { speed ->
                                transferDao.updateProgress(
                                    transfer.id, event.transferredBytes, speed, now
                                )
                            }
                            checkControl(transfer.id)
                        }

                        is PartDownloadEvent.Joining -> {
                            transferDao.setStage(
                                transfer.id,
                                TransferStage.JOINING,
                                System.currentTimeMillis()
                            )
                            checkControl(transfer.id)
                        }

                        is PartDownloadEvent.Completed -> {
                            outcome = finishParts(transfer, entity, target)
                        }
                    }
                }
            outcome
        } catch (e: TransferControlException) {
            if (!e.paused) {
                target.discard()
                transferDao.setLocalPath(transfer.id, null)
            }
            if (e.paused) TransferOutcome.Paused else TransferOutcome.Canceled
        } catch (e: TelegramException) {
            val messageGone = e.code != CONNECTION_UNREACHABLE_CODE &&
                !e.isRateLimit &&
                entity.chatId != null &&
                entity.messageId != null &&
                runCatching {
                    telegramClient.chatExists(entity.chatId) == false ||
                        (telegramClient.connectionState.value == TelegramConnectionState.READY &&
                            telegramClient.getDocument(entity.chatId, entity.messageId) == null)
                }.getOrDefault(false)
            if (messageGone) {
                val hasValidLocal = !entity.localPath.isNullOrBlank() && File(entity.localPath).exists()
                if (hasValidLocal) {
                    fileDao.detachRemote(entity.id)
                } else {
                    fileDao.deleteByIds(listOf(entity.id))
                    filePartDao.deleteFor(listOf(entity.id))
                }
                TransferOutcome.Failed(
                    message = "File was deleted from Telegram",
                    permanent = true
                )
            } else {
                TransferOutcome.Failed(
                    message = e.message,
                    retryAfterSeconds = e.retryAfterSeconds,
                    connectionUnavailable = e.code == CONNECTION_UNREACHABLE_CODE
                )
            }
        }
    }

    private suspend fun finishParts(
        transfer: TransferEntity,
        entity: FileEntity,
        target: PartialDownload
    ): TransferOutcome {
        transferDao.setStage(transfer.id, TransferStage.VERIFYING, System.currentTimeMillis())
        val intact = withContext(Dispatchers.IO) {
            target.length() == entity.sizeBytes && (
                    entity.contentHash == null ||
                            Hashing.sha256(target.read()) == entity.contentHash
                    )
        }
        transferDao.setStage(transfer.id, null, System.currentTimeMillis())
        if (!intact) {
            target.discard()
            transferDao.setLocalPath(transfer.id, null)
            return TransferOutcome.Failed(messages.verifyFailed)
        }
        val savedPath = target.finish() ?: return TransferOutcome.Failed(messages.saveFailed)
        transferDao.setLocalPath(transfer.id, null)
        fileDao.setLocalPath(entity.id, savedPath)
        transferDao.setCompleted(transfer.id, System.currentTimeMillis())
        return TransferOutcome.Completed
    }

    private suspend fun finalizeDownload(
        transfer: TransferEntity,
        fileId: String,
        tdlibPath: String,
        alreadyPlain: Boolean = false
    ): TransferOutcome {
        val entity = fileDao.byId(fileId)
            ?: return TransferOutcome.Failed(messages.fileRecordMissing)
        val source = File(tdlibPath)
        if (!source.exists()) return TransferOutcome.Failed(messages.downloadedMissing)

        val key = if (entity.isEncrypted && !alreadyPlain) {
            wrappedKeyRepository.get(CryptoKeys.CONTENT)
                ?: return TransferOutcome.Failed(messages.keyMissing)
        } else {
            null
        }

        val expectedHash = entity.contentHash
        val digest = if (expectedHash != null) java.security.MessageDigest.getInstance("SHA-256") else null
        var hashMismatch = false
        val folderPath = folderPathResolver.pathOf(entity.folderId)
        val savedPath = downloadWriter.write(
            fileName = entity.name,
            mimeType = entity.mimeType,
            folderPath = folderPath
        ) { output ->
            val bufferedOutput = output.buffered(IO_BUFFER_BYTES)
            val targetStream = if (digest != null) {
                java.security.DigestOutputStream(bufferedOutput, digest)
            } else {
                bufferedOutput
            }
            source.inputStream().buffered(IO_BUFFER_BYTES).use { input ->
                if (key != null) {
                    streamCrypto.decryptStream(key, input, targetStream)
                } else {
                    input.copyTo(targetStream, IO_BUFFER_BYTES)
                }
            }
            targetStream.flush()
            if (digest != null && expectedHash != null) {
                val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actualHash.equals(expectedHash, ignoreCase = true)) {
                    hashMismatch = true
                    throw IllegalStateException("SHA-256 mismatch on downloaded file")
                }
            }
        }
        if (hashMismatch) {
            savedPath?.let { runCatching { File(it).delete() } }
            return TransferOutcome.Failed(messages.verifyFailed)
        }
        if (savedPath == null) {
            return TransferOutcome.Failed(
                if (entity.isEncrypted) {
                    messages.decryptionFailed
                } else {
                    messages.saveFailed
                }
            )
        }

        fileDao.setLocalPath(fileId, savedPath)
        transferDao.setCompleted(transfer.id, System.currentTimeMillis())
        return TransferOutcome.Completed
    }

    /**
     * Staged import copies always go after upload; the user's own file only goes when this transfer
     * explicitly requested move-cleanup or auto-delete after backup is enabled, it is not kept
     * offline, and its content still matches what was uploaded.
     */
    private suspend fun releaseLocalCopy(
        transfer: TransferEntity,
        entity: FileEntity,
        localPath: String,
        contentHash: String?,
        expectedSizeBytes: Long
    ) {
        if (fileImporter.isStaged(localPath)) {
            File(localPath).delete()
            fileDao.setLocalPath(entity.id, null)
            return
        }
        val shouldDelete = transfer.deleteAfterUpload ||
                (transfer.type == TransferType.BACKUP &&
                        settingsRepository.preferences.first().deleteAfterUpload)
        if (!shouldDelete) return
        if (fileDao.isKeptOffline(entity.id)) return

        val source = File(localPath)
        if (!source.isFile || source.length() != expectedSizeBytes) return
        if (source.length() <= EAGER_HASH_LIMIT &&
            (contentHash == null || Hashing.sha256(source) != contentHash)
        ) {
            return
        }
        val cleanup = localCopyDeleter.delete(listOf(localPath))
        if (cleanup.deletedCount > 0) fileDao.setLocalPath(entity.id, null)
    }

    private fun clearUploadThumbnail(fileId: String) {
        runCatching { File(storagePaths.cacheDir, "upload-thumbs/$fileId.jpg").delete() }
    }

    private suspend fun verifySealed(
        document: RemoteDocument,
        source: File,
        plainSize: Long,
        staging: File?
    ): UploadCheck {
        val storedSize = staging?.length() ?: return UploadCheck.UNVERIFIED
        deleteStaging(staging)
        val piece = UploadedPiece(document.chatId, document.messageId, 0, plainSize, storedSize)
        return uploadVerifier.verify(source, listOf(piece), encrypted = true)
    }

    private fun prepareEncryptedStaging(
        entityId: String,
        sourceFile: File,
        plainSize: Long
    ): File {
        val staging = File(stagingDir(), "$entityId.tde")
        val meta = stagingMetaFile(staging)
        val expectedStoredSize = streamCrypto.storedSize(plainSize)
        val fingerprint = "$plainSize:${sourceFile.lastModified()}:$expectedStoredSize"

        val reusable = staging.isFile &&
            staging.length() == expectedStoredSize &&
            meta.isFile &&
            runCatching { meta.readText() }.getOrNull() == fingerprint
        if (reusable) return staging

        val tmp = stagingTempFile(staging)
        deleteStaging(staging)
        tmp.delete()
        try {
            val key = wrappedKeyRepository.getOrCreate(CryptoKeys.CONTENT)
            sourceFile.inputStream().buffered(IO_BUFFER_BYTES).use { input ->
                tmp.outputStream().buffered(IO_BUFFER_BYTES).use { output ->
                    streamCrypto.encryptStream(key, input, output)
                }
            }
            if (!tmp.renameTo(staging)) {
                tmp.copyTo(staging, overwrite = true)
                tmp.delete()
            }
            meta.writeText(fingerprint)
            return staging
        } catch (e: Throwable) {
            tmp.delete()
            deleteStaging(staging)
            throw e
        }
    }

    private fun deleteStaging(staging: File?) {
        if (staging == null) return
        staging.delete()
        stagingMetaFile(staging).delete()
        stagingTempFile(staging).delete()
    }

    private fun stagingMetaFile(staging: File): File =
        File(staging.parentFile, "${staging.name}.meta")

    private fun stagingTempFile(staging: File): File =
        File(staging.parentFile, "${staging.name}.tmp")

    private fun piecesOf(parts: List<FilePartEntity>): List<UploadedPiece>? = parts.map { part ->
        UploadedPiece(
            chatId = part.chatId ?: return null,
            messageId = part.messageId ?: return null,
            plainOffset = part.plainOffset,
            plainSize = part.plainSize,
            storedSize = part.storedSize
        )
    }

    private suspend fun checkControl(transferId: String) {
        when (transferDao.byId(transferId)?.state) {
            TransferState.PAUSED -> throw TransferControlException(paused = true)
            TransferState.CANCELLED -> throw TransferControlException(paused = false)
            else -> Unit
        }
    }

    private fun stagingDir(): File =
        File(storagePaths.cacheDir, "staging").apply { mkdirs() }

    companion object {
        private const val TAG = "TransferExecutor"
        private const val IO_BUFFER_BYTES = 256 * 1024
        private const val EAGER_HASH_LIMIT = 512L * 1024 * 1024
        private const val SPACE_MARGIN_BYTES = 256L * 1024 * 1024
        private const val STALL_TIMEOUT_MS = 180_000L
        private const val DISCONNECTED_STALL_TIMEOUT_MS = 15_000L
        private const val STALL_CODE = 408
        private const val CONNECTION_UNREACHABLE_CODE = 503
    }
}
