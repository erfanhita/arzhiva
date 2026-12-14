package com.drdisagree.teledrive.data.repository

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.crypto.CredentialCipher
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
import com.drdisagree.teledrive.domain.storage.StorageEntry
import com.drdisagree.teledrive.domain.storage.StorageProviderRegistry
import com.drdisagree.teledrive.domain.storage.StorageProviderType
import com.drdisagree.teledrive.domain.storage.StorageSource
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageSourceRepositoryTest {

    @Test
    fun `encrypts source credentials and indexes shared content across multiple sources`() = runBlocking {
        val tempRoot = Files.createTempDirectory("arzhiva-sources-test").toFile()
        val dbFile = File(tempRoot, "test.db")
        val db = Room.databaseBuilder<TeleDriveDatabase>(name = dbFile.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        try {
            val storagePaths = object : AppStoragePaths {
                override val filesDir = File(tempRoot, "files").apply { mkdirs() }
                override val cacheDir = File(tempRoot, "cache").apply { mkdirs() }
                override val externalCacheDir: File? = null
                override val externalStorageRoot = File(tempRoot, "downloads").apply { mkdirs() }
            }
            val xorCipher = object : CredentialCipher {
                override fun encrypt(plaintext: ByteArray) = plaintext.map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
                override fun decrypt(ciphertext: ByteArray) = ciphertext.map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
            }
            val credStore = EncryptedSourceCredentialStore(xorCipher, storagePaths)
            val repo = StorageSourceRepositoryImpl(
                sourceDao = db.storageSourceDao(),
                contentLocationDao = db.contentLocationDao(),
                ftsDao = db.unifiedSearchFtsDao(),
                providerRegistry = StorageProviderRegistry(emptyList()),
                credentialStore = credStore,
                storagePaths = storagePaths
            )

            val local = repo.ensureLocalSource()
            assertEquals(StorageProviderType.LOCAL, local.type)
            assertTrue(local.isDefault)

            val s3Res = repo.addOrUpdateSource(
                StorageSource(
                    id = "s3:r2",
                    type = StorageProviderType.S3,
                    displayName = "Cloudflare R2",
                    endpoint = "https://example.r2.cloudflarestorage.com"
                ),
                rawSecretJson = """{"accessKey":"AKIA123","secretKey":"SECRET456"}"""
            )
            assertTrue(s3Res is AppResult.Success)
            val s3 = (s3Res as AppResult.Success).value
            assertNotNull(s3.credentialsKey)
            assertEquals(
                """{"accessKey":"AKIA123","secretKey":"SECRET456"}""",
                repo.getDecryptedSecret(s3)
            )

            val sharedHash = "abc123sha256"
            repo.indexEntryLocation(
                StorageEntry(
                    entryId = "local::video.mp4",
                    sourceId = local.id,
                    sourceType = StorageProviderType.LOCAL,
                    parentPath = "",
                    path = "/tmp/video.mp4",
                    name = "video.mp4",
                    isDirectory = false,
                    sizeBytes = 4096L,
                    mimeType = "video/mp4",
                    contentHashSha256 = sharedHash,
                    remoteObjectId = "/tmp/video.mp4"
                )
            )
            repo.indexEntryLocation(
                StorageEntry(
                    entryId = "s3::video.mp4",
                    sourceId = s3.id,
                    sourceType = StorageProviderType.S3,
                    parentPath = "",
                    path = "backups/video.mp4",
                    name = "video.mp4",
                    isDirectory = false,
                    sizeBytes = 4096L,
                    mimeType = "video/mp4",
                    contentHashSha256 = sharedHash,
                    remoteObjectId = "backups/video.mp4"
                )
            )

            val locations = repo.locationsForHash(sharedHash)
            assertEquals(2, locations.size)
            assertTrue(locations.any { it.sourceType == StorageProviderType.LOCAL })
            assertTrue(locations.any { it.sourceType == StorageProviderType.S3 && it.sourceName == "Cloudflare R2" })
        } finally {
            db.close()
            tempRoot.deleteRecursively()
        }
    }
}
