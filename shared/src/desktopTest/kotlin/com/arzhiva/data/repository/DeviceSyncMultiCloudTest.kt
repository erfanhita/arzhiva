package com.arzhiva.data.repository

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.crypto.CryptoKeys
import com.arzhiva.core.crypto.CredentialCipher
import com.arzhiva.core.crypto.PassphraseKdf
import com.arzhiva.core.crypto.StreamCrypto
import com.arzhiva.core.crypto.WrappedKeyRepository
import com.arzhiva.core.files.AppStoragePaths
import com.arzhiva.core.pairing.DevicePairingCodec
import com.arzhiva.core.pairing.LanPairingService
import com.arzhiva.core.telegram.TelegramConnectionState
import com.arzhiva.core.telegram.TelegramCredentials
import com.arzhiva.core.telegram.TelegramUser
import com.arzhiva.data.local.database.TeleDriveDatabase
import com.arzhiva.domain.model.UserPreferences
import com.arzhiva.domain.pairing.DevicePairingPayload
import com.arzhiva.domain.repository.SettingsRepository
import com.arzhiva.domain.repository.TelegramAuthRepository
import com.arzhiva.domain.storage.StorageProviderRegistry
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceSyncMultiCloudTest {

    @Test
    fun `pairing syncs Google Drive and S3 without Telegram and deduplicates on re-import`() = runBlocking {
        val tempRoot = Files.createTempDirectory("arzhiva-sync-multicloud-").toFile()
        val senderDb = openDb(File(tempRoot, "sender.db"))
        val receiverDb = openDb(File(tempRoot, "receiver.db"))
        try {
            val senderRepo = buildSourceRepo(senderDb, File(tempRoot, "sender"))
            val receiverRepo = buildSourceRepo(receiverDb, File(tempRoot, "receiver"))

            val gdriveSecret = """{"clientId":"cid.apps.googleusercontent.com","refreshToken":"1//rt-123","accountEmail":"User@Example.com","useFullDriveScope":false}"""
            val s3Secret = """{"accessKey":"AKIA123","secretKey":"SECRET456"}"""
            senderRepo.addOrUpdateSource(
                StorageSource(
                    id = "gdrive:sender",
                    type = StorageProviderType.GOOGLE_DRIVE,
                    displayName = "Google Drive (User@Example.com)",
                    isEnabled = true
                ),
                rawSecretJson = gdriveSecret
            )
            senderRepo.addOrUpdateSource(
                StorageSource(
                    id = "s3:r2",
                    type = StorageProviderType.S3,
                    displayName = "Cloudflare R2",
                    endpoint = "https://example.r2.cloudflarestorage.com",
                    isEnabled = true
                ),
                rawSecretJson = s3Secret
            )

            // Receiver already has an older row for the same Google email to confirm dedup.
            receiverRepo.addOrUpdateSource(
                StorageSource(
                    id = "gdrive:old",
                    type = StorageProviderType.GOOGLE_DRIVE,
                    displayName = "Google Drive (user@example.com)",
                    isEnabled = true
                ),
                rawSecretJson = """{"clientId":"cid.apps.googleusercontent.com","refreshToken":"1//old","accountEmail":"user@example.com","useFullDriveScope":false}"""
            )

            val codec = DevicePairingCodec(PassphraseKdf(), StreamCrypto())
            val senderSync = DeviceSyncRepositoryImpl(
                settingsRepository = FakeSettingsRepository(),
                wrappedKeyRepository = FakeWrappedKeyRepository(),
                telegramAuthRepository = FakeTelegramAuthRepository(),
                storageSourceRepository = senderRepo,
                pairingCodec = codec,
                lanPairingService = LanPairingService()
            )
            val receiverSync = DeviceSyncRepositoryImpl(
                settingsRepository = FakeSettingsRepository(),
                wrappedKeyRepository = FakeWrappedKeyRepository(),
                telegramAuthRepository = FakeTelegramAuthRepository(),
                storageSourceRepository = receiverRepo,
                pairingCodec = codec,
                lanPairingService = LanPairingService()
            )

            val hosted = senderSync.startHosting(includeEncryptionKey = true)
            assertTrue(hosted is AppResult.Success)
            val session = (hosted as AppResult.Success).value
            try {
                val importedRes = receiverSync.importFromToken(session.offlineToken, session.pin)
                assertTrue(importedRes is AppResult.Success)
                val imported = (importedRes as AppResult.Success).value
                assertFalse(imported.requiresTelegramSignIn)
                assertFalse(imported.importedTelegramCredentials)
                assertEquals(2, imported.importedCloudCount)

                val gdriveSources = receiverRepo.getSources().filter { it.type == StorageProviderType.GOOGLE_DRIVE }
                assertEquals(1, gdriveSources.size)
                assertEquals(gdriveSecret, receiverRepo.getDecryptedSecret(gdriveSources.first()))

                val s3Sources = receiverRepo.getSources().filter { it.type == StorageProviderType.S3 }
                assertEquals(1, s3Sources.size)
                assertEquals(s3Secret, receiverRepo.getDecryptedSecret(s3Sources.first()))
            } finally {
                senderSync.stopHosting()
            }
        } finally {
            senderDb.close()
            receiverDb.close()
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun `pairing syncs YouTube session cookies encrypted without cloud sources`() = runBlocking {
        val tempRoot = Files.createTempDirectory("arzhiva-sync-yt-").toFile()
        val senderDb = openDb(File(tempRoot, "sender.db"))
        val receiverDb = openDb(File(tempRoot, "receiver.db"))
        try {
            val senderRepo = buildSourceRepo(senderDb, File(tempRoot, "sender"))
            val receiverRepo = buildSourceRepo(receiverDb, File(tempRoot, "receiver"))
            val sampleCookies = "# Netscape HTTP Cookie File\n.youtube.com\tTRUE\t/\tTRUE\t1999999999\tSID\tabc123\n"
            val senderEngine = FakeDownloaderEngine(sampleCookies)
            val receiverEngine = FakeDownloaderEngine(null)

            val codec = DevicePairingCodec(PassphraseKdf(), StreamCrypto())
            val senderSync = DeviceSyncRepositoryImpl(
                settingsRepository = FakeSettingsRepository(),
                wrappedKeyRepository = FakeWrappedKeyRepository(),
                telegramAuthRepository = FakeTelegramAuthRepository(),
                storageSourceRepository = senderRepo,
                pairingCodec = codec,
                lanPairingService = LanPairingService(),
                downloaderEngine = senderEngine
            )
            val receiverSync = DeviceSyncRepositoryImpl(
                settingsRepository = FakeSettingsRepository(),
                wrappedKeyRepository = FakeWrappedKeyRepository(),
                telegramAuthRepository = FakeTelegramAuthRepository(),
                storageSourceRepository = receiverRepo,
                pairingCodec = codec,
                lanPairingService = LanPairingService(),
                downloaderEngine = receiverEngine
            )

            val hosted = senderSync.startHosting(includeEncryptionKey = false)
            assertTrue(hosted is AppResult.Success)
            val session = (hosted as AppResult.Success).value
            try {
                val importedRes = receiverSync.importFromToken(session.offlineToken, session.pin)
                assertTrue(importedRes is AppResult.Success)
                val imported = (importedRes as AppResult.Success).value
                assertTrue(imported.importedYouTubeSession)
                assertEquals(sampleCookies, receiverEngine.savedCookies)
            } finally {
                senderSync.stopHosting()
            }
        } finally {
            senderDb.close()
            receiverDb.close()
            tempRoot.deleteRecursively()
        }
    }

    private class FakeDownloaderEngine(var savedCookies: String?) : com.arzhiva.domain.downloader.MediaDownloaderEngine {
        override val engineStatus = MutableStateFlow(
            com.arzhiva.domain.downloader.DownloaderEngineStatus(
                state = com.arzhiva.domain.downloader.DownloaderEngineState.READY,
                engineName = "Fake",
                approxSizeMb = 1,
                supportsMuxing = false
            )
        )
        override suspend fun refreshStatus() = engineStatus.value
        override suspend fun readYouTubeCookies(): String? = savedCookies
        override suspend fun saveYouTubeCookies(netscapeCookies: String): AppResult<Unit> {
            savedCookies = netscapeCookies
            return AppResult.Success(Unit)
        }
        override suspend fun ensureEngineReady(
            onProgress: (Float, String) -> Unit
        ) = AppResult.Success(engineStatus.value)
        override suspend fun updateEngine(
            onProgress: (Float, String) -> Unit
        ) = AppResult.Success(engineStatus.value)
        override suspend fun extractInfo(url: String): AppResult<com.arzhiva.domain.downloader.ExtractedMediaInfo> =
            error("Unused")
        override suspend fun download(
            task: com.arzhiva.domain.downloader.MediaDownloadTask,
            stagingDirPath: String,
            isCancelled: () -> Boolean,
            onProgress: suspend (com.arzhiva.domain.downloader.MediaDownloadProgress) -> Unit
        ): AppResult<com.arzhiva.domain.downloader.DownloadedMediaArtifact> = error("Unused")
    }

    @Test
    fun `codec decodes legacy v1 raw pairing token`() {
        val kdf = PassphraseKdf()
        val crypto = StreamCrypto()
        val codec = DevicePairingCodec(kdf, crypto)
        val payload = DevicePairingPayload(
            version = 1,
            sourceDeviceName = "Legacy-Phone",
            apiId = 12345,
            apiHash = "0123456789abcdef0123456789abcdef",
            activeStorageChatId = -100123L
        )
        val json = Json { encodeDefaults = true }
        val raw = json.encodeToString(DevicePairingPayload.serializer(), payload).toByteArray(StandardCharsets.UTF_8)
        val salt = kdf.newSalt()
        val pin = "123456".toCharArray()
        val key = kdf.deriveKey(pin, salt, 120_000)
        val sealed = crypto.encryptBytes(key, raw)
        val blob = ByteBuffer.allocate(1 + salt.size + sealed.size)
            .put(1.toByte())
            .put(salt)
            .put(sealed)
            .array()
        val token = DevicePairingCodec.TOKEN_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(blob)

        val decoded = codec.decode(token, pin)
        assertNotNull(decoded)
        assertEquals(payload, decoded)
    }

    private fun openDb(file: File): TeleDriveDatabase =
        Room.databaseBuilder<TeleDriveDatabase>(name = file.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()

    private fun buildSourceRepo(db: TeleDriveDatabase, root: File): StorageSourceRepositoryImpl {
        val paths = object : AppStoragePaths {
            override val filesDir = File(root, "files").apply { mkdirs() }
            override val cacheDir = File(root, "cache").apply { mkdirs() }
            override val externalCacheDir: File? = null
            override val externalStorageRoot: File? = null
        }
        val cipher = object : CredentialCipher {
            override fun encrypt(plaintext: ByteArray) = plaintext.map { (it.toInt() xor 0x3C).toByte() }.toByteArray()
            override fun decrypt(ciphertext: ByteArray) = ciphertext.map { (it.toInt() xor 0x3C).toByte() }.toByteArray()
        }
        return StorageSourceRepositoryImpl(
            sourceDao = db.storageSourceDao(),
            contentLocationDao = db.contentLocationDao(),
            ftsDao = db.unifiedSearchFtsDao(),
            providerRegistry = StorageProviderRegistry(emptyList()),
            credentialStore = EncryptedSourceCredentialStore(cipher, paths),
            storagePaths = paths
        )
    }

    private class FakeSettingsRepository : SettingsRepository {
        private val flow = MutableStateFlow(UserPreferences())
        override val preferences: Flow<UserPreferences> = flow
        override suspend fun update(transform: (UserPreferences) -> UserPreferences) {
            flow.value = transform(flow.value)
        }
        override suspend fun getTelegramCredentials(): TelegramCredentials? = null
        override suspend fun setTelegramCredentials(credentials: TelegramCredentials) = Unit
        override suspend fun hasStoredTelegramCredentials(): Boolean = false
        override suspend fun clearTelegramCredentials() = Unit
    }

    private class FakeWrappedKeyRepository : WrappedKeyRepository {
        private val map = mutableMapOf<String, ByteArray>()
        override fun getOrCreate(name: String, sizeBytes: Int): ByteArray =
            map.getOrPut(name) { ByteArray(sizeBytes) }
        override fun wasRecreated(name: String): Boolean = false
        override fun get(name: String): ByteArray? = map[name]
        override fun exists(name: String): Boolean = name in map
        override fun store(name: String, key: ByteArray) { map[name] = key }
        override fun delete(name: String) { map.remove(name) }
    }

    private class FakeTelegramAuthRepository : TelegramAuthRepository {
        override val authState = MutableStateFlow<com.arzhiva.core.telegram.TelegramAuthState>(
            com.arzhiva.core.telegram.TelegramAuthState.Uninitialized
        )
        override val sessionRevoked: Flow<Unit> = kotlinx.coroutines.flow.emptyFlow()
        override val connectionState: StateFlow<TelegramConnectionState> =
            MutableStateFlow(TelegramConnectionState.CONNECTING)
        override fun hasCredentials(): Flow<Boolean> = kotlinx.coroutines.flow.flowOf(false)
        override suspend fun configure(credentials: TelegramCredentials): AppResult<Unit> = AppResult.Success(Unit)
        override suspend fun startFromStoredCredentials(): AppResult<Boolean> = AppResult.Success(false)
        override suspend fun countries(): AppResult<com.arzhiva.domain.model.CountryList> =
            error("Unexpected countries() call")
        override suspend fun submitPhoneNumber(phoneNumber: String): AppResult<Unit> = AppResult.Success(Unit)
        override suspend fun requestQrCodeAuthentication(): AppResult<Unit> = AppResult.Success(Unit)
        override suspend fun restartAuthentication(): AppResult<Unit> = AppResult.Success(Unit)
        override suspend fun submitEmailAddress(email: String): AppResult<Unit> = AppResult.Success(Unit)
        override suspend fun submitEmailCode(code: String): AppResult<Unit> = AppResult.Success(Unit)
        override suspend fun submitCode(code: String): AppResult<Unit> = AppResult.Success(Unit)
        override suspend fun submitPassword(password: String): AppResult<Unit> = AppResult.Success(Unit)
        override suspend fun resendCode(): AppResult<Unit> = AppResult.Success(Unit)
        override suspend fun logout(): AppResult<Unit> = AppResult.Success(Unit)
        override suspend fun getCurrentUser(): AppResult<TelegramUser> = error("Unexpected getCurrentUser() call")
    }
}
