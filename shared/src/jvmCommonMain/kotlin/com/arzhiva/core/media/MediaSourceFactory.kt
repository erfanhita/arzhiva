package com.arzhiva.core.media

import com.arzhiva.core.crypto.CryptoKeys
import com.arzhiva.core.crypto.StreamCrypto
import com.arzhiva.core.crypto.WrappedKeyRepository
import com.arzhiva.core.telegram.TelegramClient
import com.arzhiva.data.local.dao.FilePartDao
import com.arzhiva.domain.model.DriveFile

class MediaSourceFactory(
    private val telegramClient: TelegramClient,
    private val streamCrypto: StreamCrypto,
    private val wrappedKeyRepository: WrappedKeyRepository,
    private val filePartDao: FilePartDao
) {

    suspend fun sourceFor(file: DriveFile): MediaByteSource? {
        val remoteFileId = file.remoteFileId ?: return null
        val stored = filePartDao.partsOf(file.id)
        val parts = stored.mapNotNull { part ->
            part.remoteFileId?.let { MediaPart(it, part.plainOffset, part.plainSize) }
        }
        if (parts.size != stored.size) return null
        return when {
            parts.isNotEmpty() -> sourceFor(remoteFileId, parts, file.isEncrypted)
            file.isEncrypted -> sourceFor(
                remoteFileId,
                listOf(MediaPart(remoteFileId, 0, file.sizeBytes)),
                encrypted = true
            )

            else -> sourceFor(remoteFileId, emptyList(), encrypted = false)
        }
    }

    fun sourceFor(remoteFileId: String, parts: List<MediaPart>, encrypted: Boolean): MediaByteSource? {
        if (parts.isEmpty()) return TelegramMediaByteSource(telegramClient, remoteFileId)
        val key = if (encrypted) wrappedKeyRepository.get(CryptoKeys.CONTENT) ?: return null else null
        return PartedMediaByteSource(
            telegramClient = telegramClient,
            streamCrypto = streamCrypto,
            parts = parts,
            encrypted = encrypted,
            contentKey = key
        )
    }
}
