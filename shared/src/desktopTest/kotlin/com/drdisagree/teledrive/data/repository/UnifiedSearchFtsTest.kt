package com.drdisagree.teledrive.data.repository

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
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
import org.junit.Assert.assertTrue
import org.junit.Test

class UnifiedSearchFtsTest {

    @Test
    fun `indexes multi-source entries into FTS4 and searches across sources and tags safely`() = runBlocking {
        val tempRoot = Files.createTempDirectory("arzhiva-fts-test").toFile()
        val db = Room.databaseBuilder<TeleDriveDatabase>(name = File(tempRoot, "fts.db").absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        val storagePaths = object : AppStoragePaths {
            override val filesDir = File(tempRoot, "files").apply { mkdirs() }
            override val cacheDir = File(tempRoot, "cache").apply { mkdirs() }
            override val externalCacheDir: File? = null
            override val externalStorageRoot = tempRoot
        }
        val cipher = object : CredentialCipher {
            override fun encrypt(plaintext: ByteArray) = plaintext
            override fun decrypt(ciphertext: ByteArray) = ciphertext
        }
        val sourceRepo = StorageSourceRepositoryImpl(
            sourceDao = db.storageSourceDao(),
            contentLocationDao = db.contentLocationDao(),
            ftsDao = db.unifiedSearchFtsDao(),
            providerRegistry = StorageProviderRegistry(emptyList()),
            credentialStore = EncryptedSourceCredentialStore(cipher, storagePaths),
            storagePaths = storagePaths
        )
        val searchRepo = UnifiedSearchRepositoryImpl(
            ftsDao = db.unifiedSearchFtsDao(),
            contentLocationDao = db.contentLocationDao(),
            sourceDao = db.storageSourceDao(),
            tagDao = db.tagDao(),
            sourceRepository = sourceRepo
        )
        val tagRepo = TagRepositoryImpl(db.tagDao())

        try {
            sourceRepo.ensureLocalSource()
            sourceRepo.addOrUpdateSource(
                StorageSource(
                    id = "s3:r2",
                    type = StorageProviderType.S3,
                    displayName = "R2 Vault"
                )
            )

            val localEntry = StorageEntry(
                entryId = "local:device::/tmp/budget_2026.pdf",
                sourceId = "local:device",
                sourceType = StorageProviderType.LOCAL,
                parentPath = "/tmp",
                path = "/tmp/budget_2026.pdf",
                name = "budget_2026.pdf",
                isDirectory = false,
                sizeBytes = 1024L,
                mimeType = "application/pdf",
                localPath = "/tmp/budget_2026.pdf",
                remoteObjectId = "/tmp/budget_2026.pdf"
            )
            val s3Entry = StorageEntry(
                entryId = "s3:r2::invoices/budget_2026_backup.pdf",
                sourceId = "s3:r2",
                sourceType = StorageProviderType.S3,
                parentPath = "invoices",
                path = "invoices/budget_2026_backup.pdf",
                name = "budget_2026_backup.pdf",
                isDirectory = false,
                sizeBytes = 2048L,
                mimeType = "application/pdf",
                remoteObjectId = "invoices/budget_2026_backup.pdf"
            )

            searchRepo.indexEntries("local:device", listOf(localEntry))
            searchRepo.indexEntries("s3:r2", listOf(s3Entry))

            val allHits = searchRepo.search("budget")
            assertEquals(2, allHits.size)

            val s3Only = searchRepo.search("budget", sourceIdFilter = "s3:r2")
            assertEquals(1, s3Only.size)
            assertEquals("R2 Vault", s3Only[0].sourceName)

            val financeTag = (tagRepo.createTag("finance") as com.drdisagree.teledrive.core.common.AppResult.Success).value
            tagRepo.attachTag(localEntry.entryId, financeTag.id)

            val tagFiltered = searchRepo.search("", tagIdFilter = financeTag.id)
            assertEquals(1, tagFiltered.size)
            assertEquals(localEntry.entryId, tagFiltered[0].entryId)

            // Special characters must never crash FTS MATCH syntax
            val safeSpecial = searchRepo.search("budget\"*()-:test")
            assertTrue(safeSpecial.isEmpty())
        } finally {
            db.close()
            tempRoot.deleteRecursively()
        }
    }
}
