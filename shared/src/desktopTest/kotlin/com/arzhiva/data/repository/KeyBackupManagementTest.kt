package com.arzhiva.data.repository

import com.arzhiva.core.common.AppResult
import com.arzhiva.core.crypto.CryptoKeys
import com.arzhiva.core.crypto.KeyBackupCodec
import com.arzhiva.core.crypto.PassphraseKdf
import com.arzhiva.core.crypto.StreamCrypto
import com.arzhiva.core.crypto.WrappedKeyRepository
import com.arzhiva.core.files.AppStoragePaths
import com.arzhiva.core.telegram.RemoteDocument
import com.arzhiva.core.telegram.RemoteDocumentPage
import com.arzhiva.core.telegram.TelegramClient
import com.arzhiva.core.telegram.TelegramDownloadEvent
import com.arzhiva.core.telegram.TelegramUploadEvent
import com.arzhiva.data.remote.telegram.ManifestCodec
import com.arzhiva.data.remote.telegram.RemoteFileManifest
import com.arzhiva.domain.model.UserPreferences
import com.arzhiva.testing.unused
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import java.security.SecureRandom
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyBackupManagementTest {

    @Test
    fun statusListsLockedFilesAndDeletesThemFromTelegram() = runBlocking {
        val dir = Files.createTempDirectory("key-mgmt-locked").toFile()
        try {
            val streamCrypto = StreamCrypto()
            val oldKeys = InMemoryKeyRepo().apply {
                store(CryptoKeys.CONTENT, ByteArray(32) { (it + 1).toByte() })
            }
            val oldCodec = ManifestCodec(streamCrypto, oldKeys)
            val encryptedCaption = oldCodec.encode(
                RemoteFileManifest(
                    fileId = "file-1",
                    name = "secret.jpg",
                    folderPath = "",
                    mimeType = "image/jpeg",
                    sizeBytes = 4096L,
                    encrypted = true,
                    createdAt = 1_700_000_000_000L,
                    modifiedAt = 1_700_000_000_000L
                ),
                encrypt = true
            )

            val freshKeys = InMemoryKeyRepo()
            val telegram = FakeTelegramForKeys(
                chatId = -100555L,
                docs = mutableListOf(
                    RemoteDocument(
                        chatId = -100555L,
                        messageId = 101L,
                        remoteFileId = "rf-101",
                        uniqueFileId = "uf-101",
                        fileName = "secret.jpg.enc",
                        mimeType = "application/octet-stream",
                        sizeBytes = 4096L,
                        caption = encryptedCaption,
                        dateSeconds = 1_700_000_000
                    ),
                    RemoteDocument(
                        chatId = -100555L,
                        messageId = 102L,
                        remoteFileId = "rf-102",
                        uniqueFileId = "uf-102",
                        fileName = "plain.txt",
                        mimeType = "text/plain",
                        sizeBytes = 512L,
                        caption = "td1:{\"fileId\":\"file-2\",\"folderPath\":\"\",\"originalName\":\"plain.txt\",\"mimeType\":\"text/plain\",\"sizeBytes\":512}",
                        dateSeconds = 1_700_000_010
                    )
                )
            )
            val repo = createRepo(dir, telegram, freshKeys, streamCrypto)

            val status = (repo.getEncryptionStatus() as AppResult.Success).value
            assertFalse(status.hasLocalKey)
            assertFalse(status.hasCloudBackup)
            assertEquals(1, status.lockedFileCount)
            assertEquals(4096L, status.lockedTotalBytes)

            val locked = (repo.listLockedFiles() as AppResult.Success).value
            assertEquals(1, locked.size)
            assertEquals(101L, locked.first().messageId)
            assertEquals("secret.jpg.enc", locked.first().fileName)

            val deleted = (repo.deleteAllLockedFiles() as AppResult.Success).value
            assertEquals(1, deleted)
            assertEquals(listOf(101L), telegram.deletedIds)
            assertEquals(1, telegram.docs.size)
            assertEquals(102L, telegram.docs.first().messageId)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun resetEncryptionKeyCanReplaceWithFreshKeyOrClearCompletely() = runBlocking {
        val dir = Files.createTempDirectory("key-mgmt-reset").toFile()
        try {
            val streamCrypto = StreamCrypto()
            val keys = InMemoryKeyRepo()
            val oldKey = ByteArray(32) { (it + 7).toByte() }
            keys.store(CryptoKeys.CONTENT, oldKey)

            val oldCodec = ManifestCodec(streamCrypto, keys)
            val lockedCaption = oldCodec.encode(
                RemoteFileManifest(
                    fileId = "file-old",
                    name = "old.png",
                    folderPath = "",
                    mimeType = "image/png",
                    sizeBytes = 2048L,
                    encrypted = true,
                    createdAt = 1_700_000_000_000L,
                    modifiedAt = 1_700_000_000_000L
                ),
                encrypt = true
            )

            val telegram = FakeTelegramForKeys(
                chatId = -100777L,
                docs = mutableListOf(
                    RemoteDocument(
                        chatId = -100777L,
                        messageId = 201L,
                        remoteFileId = "rf-201",
                        uniqueFileId = "uf-201",
                        fileName = "old.png.enc",
                        mimeType = "application/octet-stream",
                        sizeBytes = 2048L,
                        caption = lockedCaption,
                        dateSeconds = 1_700_000_000
                    )
                )
            )
            val repo = createRepo(dir, telegram, keys, streamCrypto)

            assertTrue(repo.createBackup("old-passphrase".toCharArray(), "old hint") is AppResult.Success)
            val statusBefore = (repo.getEncryptionStatus() as AppResult.Success).value
            assertTrue(statusBefore.hasLocalKey)
            assertTrue(statusBefore.hasCloudBackup)
            assertEquals("old hint", statusBefore.backupHint)

            // Replace key with a new passphrase while keeping old encrypted doc: doc becomes locked under new key!
            assertTrue(
                repo.resetEncryptionKey(
                    newPassphrase = "new-passphrase-123".toCharArray(),
                    hint = "new hint",
                    deleteLockedFiles = false
                ) is AppResult.Success
            )
            val replacedKey = keys.get(CryptoKeys.CONTENT)!!
            assertNotEquals(oldKey.toList(), replacedKey.toList())

            val statusAfterReplace = (repo.getEncryptionStatus() as AppResult.Success).value
            assertTrue(statusAfterReplace.hasLocalKey)
            assertTrue(statusAfterReplace.hasCloudBackup)
            assertEquals("new hint", statusAfterReplace.backupHint)
            assertEquals(1, statusAfterReplace.lockedFileCount)

            // Verify the new cloud backup restores the replaced key.
            keys.delete(CryptoKeys.CONTENT)
            assertFalse(keys.exists(CryptoKeys.CONTENT))
            assertEquals(
                true,
                (repo.restore("new-passphrase-123".toCharArray()) as AppResult.Success).value
            )
            assertArrayEquals(replacedKey, keys.get(CryptoKeys.CONTENT))

            // Now clear encryption completely and delete locked files.
            assertTrue(
                repo.resetEncryptionKey(
                    newPassphrase = null,
                    hint = null,
                    deleteLockedFiles = true
                ) is AppResult.Success
            )
            assertFalse(keys.exists(CryptoKeys.CONTENT))
            val statusAfterClear = (repo.getEncryptionStatus() as AppResult.Success).value
            assertFalse(statusAfterClear.hasLocalKey)
            assertFalse(statusAfterClear.hasCloudBackup)
            assertEquals(0, statusAfterClear.lockedFileCount)
        } finally {
            dir.deleteRecursively()
        }
    }

    private fun createRepo(
        dir: File,
        telegram: FakeTelegramForKeys,
        keys: WrappedKeyRepository,
        streamCrypto: StreamCrypto
    ): KeyBackupRepositoryImpl {
        val paths = object : AppStoragePaths {
            override val filesDir = File(dir, "files").apply { mkdirs() }
            override val cacheDir = File(dir, "cache").apply { mkdirs() }
            override val externalCacheDir: File? = null
            override val externalStorageRoot: File? = null
        }
        val settings = FakeSettings(UserPreferences(storageChatId = telegram.chatId))
        return KeyBackupRepositoryImpl(
            storagePaths = paths,
            telegramClient = telegram,
            keyBackupCodec = KeyBackupCodec(PassphraseKdf(), streamCrypto),
            wrappedKeyRepository = keys,
            settingsRepository = settings,
            manifestCodec = ManifestCodec(streamCrypto, keys)
        )
    }

    private class InMemoryKeyRepo : WrappedKeyRepository {
        private val map = mutableMapOf<String, ByteArray>()
        private val rng = SecureRandom()

        override fun getOrCreate(name: String, sizeBytes: Int): ByteArray =
            map.getOrPut(name) { ByteArray(sizeBytes).also(rng::nextBytes) }

        override fun wasRecreated(name: String): Boolean = false

        override fun get(name: String): ByteArray? = map[name]

        override fun exists(name: String): Boolean = map.containsKey(name)

        override fun store(name: String, key: ByteArray) {
            map[name] = key.copyOf()
        }

        override fun delete(name: String) {
            map.remove(name)
        }
    }

    private class FakeTelegramForKeys(
        val chatId: Long,
        val docs: MutableList<RemoteDocument>
    ) : TelegramClient by unused() {
        val deletedIds = mutableListOf<Long>()
        private val uploadedBlobs = mutableMapOf<String, ByteArray>()
        private var nextMsgId = 900L

        override suspend fun ensureStorageChat(existingChatId: Long?): Long = existingChatId ?: chatId

        override suspend fun fetchDocuments(
            chatId: Long,
            fromMessageId: Long,
            limit: Int
        ): RemoteDocumentPage = RemoteDocumentPage(
            documents = if (fromMessageId == 0L) docs.toList() else emptyList(),
            nextFromMessageId = 0L
        )

        override suspend fun deleteMessages(chatId: Long, messageIds: List<Long>) {
            deletedIds += messageIds
            docs.removeAll { it.messageId in messageIds }
        }

        override fun uploadDocument(
            chatId: Long,
            localPath: String,
            fileName: String,
            mimeType: String,
            caption: String,
            thumbnailPath: String?
        ): Flow<TelegramUploadEvent> = flow {
            val bytes = File(localPath).readBytes()
            val msgId = nextMsgId++
            val remoteId = "rf-$msgId"
            uploadedBlobs[remoteId] = bytes
            val doc = RemoteDocument(
                chatId = chatId,
                messageId = msgId,
                remoteFileId = remoteId,
                uniqueFileId = "uf-$msgId",
                fileName = fileName,
                mimeType = mimeType,
                sizeBytes = bytes.size.toLong(),
                caption = caption,
                dateSeconds = 1_700_000_500
            )
            docs += doc
            emit(TelegramUploadEvent.Completed(doc))
        }

        override fun downloadDocument(remoteFileId: String): Flow<TelegramDownloadEvent> {
            val bytes = uploadedBlobs[remoteFileId] ?: return flowOf()
            val tmp = File.createTempFile("kb-dl", ".bin").apply {
                writeBytes(bytes)
                deleteOnExit()
            }
            return flowOf(TelegramDownloadEvent.Completed(tmp.absolutePath, bytes.size.toLong()))
        }
    }
}
