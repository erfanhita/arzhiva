package com.arzhiva.data.repository

import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.crypto.CredentialCipher
import com.arzhiva.core.files.AppStoragePaths
import com.arzhiva.data.local.dao.ContentLocationDao
import com.arzhiva.data.local.dao.StorageSourceDao
import com.arzhiva.data.local.dao.UnifiedSearchFtsDao
import com.arzhiva.data.local.entity.StorageSourceEntity
import com.arzhiva.domain.storage.StorageCapabilities
import com.arzhiva.domain.storage.StorageContainer
import com.arzhiva.domain.storage.StorageDownloadRequest
import com.arzhiva.domain.storage.StorageEntry
import com.arzhiva.domain.storage.StorageProviderRegistry
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource
import com.arzhiva.domain.storage.StorageTransferProgress
import com.arzhiva.domain.storage.StorageUploadRequest
import com.arzhiva.domain.storage.StreamingStorageProvider
import com.arzhiva.testing.unused
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RemotePreviewCacheTest {

    @Test
    fun materializeStreamsRemoteS3FileOnceAndReusesDiskCache() = runBlocking {
        val dir = Files.createTempDirectory("remote-preview-cache").toFile()
        try {
            val payload = "FAKE_JPEG_DATA_1234567890".toByteArray()
            val readCount = AtomicInteger(0)
            val sourceEntity = StorageSourceEntity(
                id = "s3:arvan",
                type = StorageProviderType.S3.name,
                displayName = "ArvanCloud",
                rootPath = null,
                endpoint = "https://s3.ir-central1.arvanstorage.ir",
                credentialsKey = "s3:arvan",
                legacyChatId = null,
                isEnabled = true,
                isDefault = false,
                lastIndexedAt = 0L,
                createdAt = 1L
            )
            val entry = StorageEntry(
                entryId = "s3:arvan::photos/pic.jpg",
                sourceId = "s3:arvan",
                sourceType = StorageProviderType.S3,
                parentPath = "photos",
                path = "photos/pic.jpg",
                name = "pic.jpg",
                isDirectory = false,
                sizeBytes = payload.size.toLong(),
                mimeType = "image/jpeg",
                modifiedAt = 1000L,
                localPath = null
            )

            val fakeProvider = object : StreamingStorageProvider {
                override val type = StorageProviderType.S3
                override val capabilities = StorageCapabilities(
                    maxSingleObjectBytes = 1024L * 1024L,
                    defaultChunkSizeBytes = 64L * 1024L,
                    supportsMultipartChunking = true,
                    supportsResumableDownload = true,
                    supportsResumableMultipartUpload = true,
                    supportsClientSideEncryption = false,
                    supportsStreamingPlayback = true,
                    supportsServerSideMove = false
                )

                override suspend fun testConnection(source: StorageSource) = AppResult.Success(Unit)
                override suspend fun listContainers() = AppResult.Success(emptyList<StorageContainer>())
                override suspend fun createContainer(name: String) = AppResult.Failure(AppError.UnsupportedOperation())
                override suspend fun listEntries(source: StorageSource, path: String) = AppResult.Success(listOf(entry))
                override suspend fun openReadStream(
                    source: StorageSource,
                    entry: StorageEntry,
                    offset: Long
                ): AppResult<InputStream> {
                    readCount.incrementAndGet()
                    return AppResult.Success(ByteArrayInputStream(payload))
                }

                override suspend fun writeStream(
                    source: StorageSource,
                    parentPath: String,
                    name: String,
                    mimeType: String,
                    sizeBytes: Long,
                    input: InputStream,
                    onProgress: (Long) -> Unit
                ) = AppResult.Failure(AppError.UnsupportedOperation())

                override fun upload(request: StorageUploadRequest): Flow<StorageTransferProgress> = emptyFlow()
                override fun download(request: StorageDownloadRequest): Flow<StorageTransferProgress> = emptyFlow()
                override suspend fun delete(containerId: String, objectId: String) = AppResult.Failure(AppError.UnsupportedOperation())
                override suspend fun move(containerId: String, objectId: String, destinationFolderId: String?) = AppResult.Failure(AppError.UnsupportedOperation())
                override suspend fun verifyIntegrity(containerId: String, objectId: String, expectedSha256: String) = AppResult.Success(false)
            }

            val sourceDao = object : StorageSourceDao by unused() {
                override suspend fun byId(id: String): StorageSourceEntity? =
                    if (id == sourceEntity.id) sourceEntity else null
                override suspend fun all(): List<StorageSourceEntity> = listOf(sourceEntity)
                override suspend fun setLastIndexedAt(id: String, timestamp: Long) = Unit
            }
            val paths = object : AppStoragePaths {
                override val filesDir = File(dir, "files").apply { mkdirs() }
                override val cacheDir = File(dir, "cache").apply { mkdirs() }
                override val externalCacheDir: File? = null
                override val externalStorageRoot: File? = null
            }
            val passThroughCipher = object : CredentialCipher {
                override fun encrypt(plaintext: ByteArray): ByteArray = plaintext
                override fun decrypt(ciphertext: ByteArray): ByteArray = ciphertext
            }
            val registry = StorageProviderRegistry(listOf(fakeProvider))
            val repo = StorageSourceRepositoryImpl(
                sourceDao = sourceDao,
                contentLocationDao = unused<ContentLocationDao>(),
                ftsDao = unused<UnifiedSearchFtsDao>(),
                providerRegistry = registry,
                credentialStore = EncryptedSourceCredentialStore(passThroughCipher, paths),
                storagePaths = paths
            )

            // Rejects files above maxBytes (protects thumbnail prefetch from huge videos)
            val tooLarge = repo.materializeEntryForPreview(entry, maxBytes = 5L)
            assertTrue(tooLarge is AppResult.Failure)
            assertEquals(0, readCount.get())

            // First materialize downloads once and preserves .jpg extension
            val first = repo.materializeEntryForPreview(entry)
            assertTrue(first is AppResult.Success)
            val cachedFile = File((first as AppResult.Success).value)
            assertEquals("pic.jpg", cachedFile.name)
            assertArrayEquals(payload, cachedFile.readBytes())
            assertEquals(1, readCount.get())

            // Second materialize hits disk cache with zero network calls
            val second = repo.materializeEntryForPreview(entry)
            assertTrue(second is AppResult.Success)
            assertEquals(cachedFile.absolutePath, (second as AppResult.Success).value)
            assertEquals(1, readCount.get())
        } finally {
            dir.deleteRecursively()
        }
    }
}
