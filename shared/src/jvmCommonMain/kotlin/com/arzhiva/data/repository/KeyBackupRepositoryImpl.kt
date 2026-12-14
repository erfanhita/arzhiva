package com.arzhiva.data.repository

import com.arzhiva.core.common.AppError
import com.arzhiva.core.files.AppStoragePaths
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.crypto.CryptoKeys
import com.arzhiva.core.crypto.KeyBackupCodec
import com.arzhiva.core.crypto.KeyUnavailableException
import com.arzhiva.core.crypto.WrappedKeyRepository
import com.arzhiva.core.telegram.RemoteDocument
import com.arzhiva.core.telegram.TelegramClient
import com.arzhiva.core.telegram.TelegramDownloadEvent
import com.arzhiva.core.telegram.TelegramException
import com.arzhiva.core.telegram.TelegramUploadEvent
import com.arzhiva.data.remote.telegram.IndexSnapshotFile
import com.arzhiva.data.remote.telegram.ManifestCodec
import com.arzhiva.data.remote.telegram.RemoteFolderState
import com.arzhiva.domain.repository.EncryptionStatus
import com.arzhiva.domain.repository.KeyBackupRepository
import com.arzhiva.domain.repository.LockedRemoteFile
import com.arzhiva.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.first
import java.io.File

class KeyBackupRepositoryImpl(
    private val storagePaths: AppStoragePaths,
    private val telegramClient: TelegramClient,
    private val keyBackupCodec: KeyBackupCodec,
    private val wrappedKeyRepository: WrappedKeyRepository,
    private val settingsRepository: SettingsRepository,
    private val manifestCodec: ManifestCodec
) : KeyBackupRepository {

    override suspend fun createBackup(
        passphrase: CharArray,
        hint: String?
    ): AppResult<Unit> = runTelegram {
        val chatId = storageChatId()
        val previous = existingBackups(chatId)
        if (previous.isNotEmpty() && !wrappedKeyRepository.exists(CryptoKeys.CONTENT)) {
            return@runTelegram AppResult.Failure(
                AppError.UnsupportedOperation(
                    "This channel already holds a key backup, and this device has no " +
                            "key yet. Restore the existing backup with its passphrase first, " +
                            "or reset your encryption key in Security settings."
                )
            )
        }
        val contentKey = wrappedKeyRepository.getOrCreate(CryptoKeys.CONTENT)
        uploadBackupBlob(chatId, contentKey, passphrase, hint, previous)
        AppResult.Success(Unit)
    }

    override suspend fun restore(passphrase: CharArray): AppResult<Boolean> = runTelegram {
        val blob = downloadBackupBlob()
            ?: return@runTelegram AppResult.Failure(AppError.NotFound)
        val key = keyBackupCodec.decode(blob, passphrase)
            ?: return@runTelegram AppResult.Success(false)
        wrappedKeyRepository.store(CryptoKeys.CONTENT, key)
        AppResult.Success(true)
    }

    override suspend fun backupHint(): AppResult<String?> = runTelegram {
        val blob = downloadBackupBlob()
            ?: return@runTelegram AppResult.Failure(AppError.NotFound)
        AppResult.Success(keyBackupCodec.readInfo(blob)?.hint)
    }

    override suspend fun getEncryptionStatus(): AppResult<EncryptionStatus> = runTelegram {
        val chatId = storageChatId()
        val scan = scanChannelEncryption(chatId)
        val hint = scan.backups.firstOrNull()?.let { doc ->
            runCatching { downloadDocumentBytes(doc)?.let { keyBackupCodec.readInfo(it)?.hint } }.getOrNull()
        }
        AppResult.Success(
            EncryptionStatus(
                hasLocalKey = wrappedKeyRepository.exists(CryptoKeys.CONTENT),
                hasCloudBackup = scan.backups.isNotEmpty(),
                backupHint = hint,
                lockedFileCount = scan.lockedFiles.size,
                lockedTotalBytes = scan.lockedFiles.sumOf { it.sizeBytes.coerceAtLeast(0L) }
            )
        )
    }

    override suspend fun listLockedFiles(): AppResult<List<LockedRemoteFile>> = runTelegram {
        val chatId = storageChatId()
        val locked = scanChannelEncryption(chatId).lockedFiles
            .sortedByDescending { it.dateSeconds }
            .map { doc ->
                LockedRemoteFile(
                    messageId = doc.messageId,
                    chatId = doc.chatId,
                    fileName = doc.fileName.ifBlank { "Encrypted file #${doc.messageId}" },
                    sizeBytes = doc.sizeBytes.coerceAtLeast(0L),
                    uploadedAtSeconds = doc.dateSeconds.toLong()
                )
            }
        AppResult.Success(locked)
    }

    override suspend fun deleteLockedFiles(messageIds: List<Long>): AppResult<Int> = runTelegram {
        val uniqueIds = messageIds.distinct()
        if (uniqueIds.isEmpty()) return@runTelegram AppResult.Success(0)
        val chatId = storageChatId()
        uniqueIds.chunked(DELETE_BATCH_SIZE).forEach { batch ->
            telegramClient.deleteMessages(chatId, batch)
        }
        AppResult.Success(uniqueIds.size)
    }

    override suspend fun deleteAllLockedFiles(): AppResult<Int> = runTelegram {
        val chatId = storageChatId()
        val ids = scanChannelEncryption(chatId).lockedFiles.map { it.messageId }.distinct()
        if (ids.isEmpty()) return@runTelegram AppResult.Success(0)
        ids.chunked(DELETE_BATCH_SIZE).forEach { batch ->
            telegramClient.deleteMessages(chatId, batch)
        }
        AppResult.Success(ids.size)
    }

    override suspend fun deleteKeyBackup(): AppResult<Boolean> = runTelegram {
        val chatId = storageChatId()
        val backups = existingBackups(chatId)
        if (backups.isEmpty()) return@runTelegram AppResult.Success(false)
        backups.map { it.messageId }.chunked(DELETE_BATCH_SIZE).forEach { batch ->
            telegramClient.deleteMessages(chatId, batch)
        }
        AppResult.Success(true)
    }

    override suspend fun resetEncryptionKey(
        newPassphrase: CharArray?,
        hint: String?,
        deleteLockedFiles: Boolean
    ): AppResult<Unit> = runTelegram {
        val chatId = storageChatId()
        val scan = scanChannelEncryption(chatId)
        val toDelete = buildList {
            addAll(scan.backups.map { it.messageId })
            if (deleteLockedFiles) {
                addAll(scan.lockedFiles.map { it.messageId })
            }
        }.distinct()
        if (toDelete.isNotEmpty()) {
            toDelete.chunked(DELETE_BATCH_SIZE).forEach { batch ->
                telegramClient.deleteMessages(chatId, batch)
            }
        }
        wrappedKeyRepository.delete(CryptoKeys.CONTENT)
        if (newPassphrase != null) {
            val freshKey = wrappedKeyRepository.getOrCreate(CryptoKeys.CONTENT)
            uploadBackupBlob(chatId, freshKey, newPassphrase, hint, previous = emptyList())
        }
        AppResult.Success(Unit)
    }

    private suspend fun uploadBackupBlob(
        chatId: Long,
        contentKey: ByteArray,
        passphrase: CharArray,
        hint: String?,
        previous: List<RemoteDocument>
    ) {
        val blob = keyBackupCodec.encode(contentKey, passphrase, hint)
        if (previous.isNotEmpty()) {
            previous.map { it.messageId }.chunked(DELETE_BATCH_SIZE).forEach { batch ->
                telegramClient.deleteMessages(chatId, batch)
            }
        }
        val staging = File(storagePaths.cacheDir, KeyBackupCodec.BACKUP_FILE_NAME)
        staging.parentFile?.mkdirs()
        staging.writeBytes(blob)
        try {
            telegramClient.uploadDocument(
                chatId = chatId,
                localPath = staging.absolutePath,
                fileName = KeyBackupCodec.BACKUP_FILE_NAME,
                mimeType = "application/octet-stream",
                caption = BACKUP_MARKER
            ).collect { event ->
                if (event is TelegramUploadEvent.Completed) Unit
            }
        } finally {
            staging.delete()
        }
    }

    private suspend fun downloadBackupBlob(): ByteArray? {
        val chatId = storageChatId()
        val document = existingBackups(chatId).firstOrNull() ?: return null
        return downloadDocumentBytes(document)
    }

    private suspend fun downloadDocumentBytes(document: RemoteDocument): ByteArray? {
        var localPath: String? = null
        telegramClient.downloadDocument(document.remoteFileId).collect { event ->
            if (event is TelegramDownloadEvent.Completed) localPath = event.localPath
        }
        return localPath?.let(::File)?.takeIf { it.exists() }?.readBytes()
    }

    private suspend fun existingBackups(chatId: Long): List<RemoteDocument> =
        scanChannelEncryption(chatId).backups

    private suspend fun scanChannelEncryption(chatId: Long): ChannelEncryptionScan {
        val backups = mutableListOf<RemoteDocument>()
        val locked = mutableListOf<RemoteDocument>()
        var fromMessageId = 0L
        var pages = 0
        while (pages++ < MAX_PAGES) {
            val page = telegramClient.fetchDocuments(chatId, fromMessageId, PAGE_SIZE)
            for (doc in page.documents) {
                if (isBackupDocument(doc)) {
                    backups += doc
                } else if (!isInternalDocument(doc) && manifestCodec.isLocked(doc.caption)) {
                    locked += doc
                }
            }
            if (page.nextFromMessageId == 0L) break
            fromMessageId = page.nextFromMessageId
        }
        return ChannelEncryptionScan(backups = backups, lockedFiles = locked)
    }

    private fun isBackupDocument(doc: RemoteDocument): Boolean =
        doc.fileName == KeyBackupCodec.BACKUP_FILE_NAME ||
                doc.caption.startsWith(BACKUP_MARKER)

    private fun isInternalDocument(doc: RemoteDocument): Boolean =
        doc.fileName == RemoteFolderState.FILE_NAME ||
                doc.fileName == KeyBackupCodec.BACKUP_FILE_NAME ||
                doc.fileName == IndexSnapshotFile.FILE_NAME ||
                doc.caption.startsWith(RemoteFolderState.MARKER) ||
                doc.caption.startsWith(IndexSnapshotFile.MARKER) ||
                doc.caption.startsWith(BACKUP_MARKER) ||
                doc.caption.startsWith(ICON_MARKER)

    private suspend fun storageChatId(): Long {
        val prefs = settingsRepository.preferences.first()
        val chatId = telegramClient.ensureStorageChat(prefs.storageChatId)
        if (chatId != prefs.storageChatId) {
            settingsRepository.update { it.copy(storageChatId = chatId) }
        }
        return chatId
    }

    private suspend fun <T> runTelegram(block: suspend () -> AppResult<T>): AppResult<T> = try {
        block()
    } catch (e: TelegramException) {
        AppResult.Failure(
            if (e.isRateLimit) AppError.RateLimited(e.retryAfterSeconds ?: 0)
            else AppError.TelegramError(e.code, e.message)
        )
    } catch (_: KeyUnavailableException) {
        AppResult.Failure(AppError.KeyUnreadable)
    }

    private data class ChannelEncryptionScan(
        val backups: List<RemoteDocument>,
        val lockedFiles: List<RemoteDocument>
    )

    companion object {
        private const val BACKUP_MARKER = "#teledrive-keybackup"
        private const val ICON_MARKER = "#teledrive-icon"
        private const val PAGE_SIZE = 100
        private const val MAX_PAGES = 200
        private const val DELETE_BATCH_SIZE = 100
    }
}
