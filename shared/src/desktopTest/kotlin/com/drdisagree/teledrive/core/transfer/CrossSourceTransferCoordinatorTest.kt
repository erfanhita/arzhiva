package com.drdisagree.teledrive.core.transfer

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.drdisagree.teledrive.core.common.AppError
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.crypto.CredentialCipher
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
import com.drdisagree.teledrive.data.repository.EncryptedSourceCredentialStore
import com.drdisagree.teledrive.data.repository.StorageSourceRepositoryImpl
import com.drdisagree.teledrive.domain.storage.CrossSourceTransferMode
import com.drdisagree.teledrive.domain.storage.CrossSourceTransferRequest
import com.drdisagree.teledrive.domain.storage.StorageCapabilities
import com.drdisagree.teledrive.domain.storage.StorageContainer
import com.drdisagree.teledrive.domain.storage.StorageDownloadRequest
import com.drdisagree.teledrive.domain.storage.StorageEntry
import com.drdisagree.teledrive.domain.storage.StorageProviderRegistry
import com.drdisagree.teledrive.domain.storage.StorageProviderType
import com.drdisagree.teledrive.domain.storage.StorageSource
import com.drdisagree.teledrive.domain.storage.StorageTransferProgress
import com.drdisagree.teledrive.domain.storage.StorageUploadRequest
import com.drdisagree.teledrive.domain.storage.StreamingStorageProvider
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrossSourceTransferCoordinatorTest {

    @Test
    fun `copies and moves objects between streaming providers with sha256 verification and location tracking`() = runBlocking {
        val tempRoot = Files.createTempDirectory("arzhiva-xsource-test").toFile()
        val db = Room.databaseBuilder<TeleDriveDatabase>(name = File(tempRoot, "test.db").absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        try {
            val localProvider = InMemoryStreamingProvider(StorageProviderType.LOCAL)
            val s3Provider = InMemoryStreamingProvider(StorageProviderType.S3)
            val registry = StorageProviderRegistry(listOf(localProvider, s3Provider))
            val storagePaths = object : AppStoragePaths {
                override val filesDir = File(tempRoot, "files").apply { mkdirs() }
                override val cacheDir = File(tempRoot, "cache").apply { mkdirs() }
                override val externalCacheDir: File? = null
                override val externalStorageRoot = File(tempRoot, "downloads").apply { mkdirs() }
            }
            val cipher = object : CredentialCipher {
                override fun encrypt(plaintext: ByteArray) = plaintext
                override fun decrypt(ciphertext: ByteArray) = ciphertext
            }
            val sourceRepo = StorageSourceRepositoryImpl(
                sourceDao = db.storageSourceDao(),
                contentLocationDao = db.contentLocationDao(),
                ftsDao = db.unifiedSearchFtsDao(),
                providerRegistry = registry,
                credentialStore = EncryptedSourceCredentialStore(cipher, storagePaths),
                storagePaths = storagePaths
            )
            val localSrc = sourceRepo.ensureLocalSource()
            val s3Src = (sourceRepo.addOrUpdateSource(
                StorageSource(id = "s3:bucket", type = StorageProviderType.S3, displayName = "R2 Bucket")
            ) as AppResult.Success).value

            val payload = "ARZHIVA multi-source payload 1234567890".encodeToByteArray()
            val expectedSha = MessageDigest.getInstance("SHA-256").digest(payload)
                .joinToString("") { "%02x".format(it) }
            localProvider.objects["/docs/hello.txt"] = payload

            val entry = StorageEntry(
                entryId = "local::/docs/hello.txt",
                sourceId = localSrc.id,
                sourceType = StorageProviderType.LOCAL,
                parentPath = "/docs",
                path = "/docs/hello.txt",
                name = "hello.txt",
                isDirectory = false,
                sizeBytes = payload.size.toLong(),
                mimeType = "text/plain",
                contentHashSha256 = expectedSha,
                remoteObjectId = "/docs/hello.txt"
            )

            val coordinator = CrossSourceTransferCoordinator(registry, sourceRepo, storagePaths)
            val copyResult = coordinator.copyOrMove(
                CrossSourceTransferRequest(
                    entry = entry,
                    source = localSrc,
                    destination = s3Src,
                    destinationParentPath = "archive",
                    mode = CrossSourceTransferMode.COPY
                )
            )
            assertTrue(copyResult is AppResult.Success)
            val completed = (copyResult as AppResult.Success).value
            assertEquals(expectedSha, completed.verifiedSha256)
            assertArrayEquals(payload, s3Provider.objects["archive/hello.txt"])
            assertTrue(localProvider.objects.containsKey("/docs/hello.txt"))

            // Both locations indexed under same SHA-256
            val locations = sourceRepo.locationsForHash(expectedSha)
            assertEquals(2, locations.size)

            // Integrity mismatch fails safely
            val badResult = coordinator.copyOrMove(
                CrossSourceTransferRequest(
                    entry = entry.copy(contentHashSha256 = "0000badhash"),
                    source = localSrc,
                    destination = s3Src,
                    destinationParentPath = "archive",
                    mode = CrossSourceTransferMode.COPY
                )
            )
            assertTrue(badResult is AppResult.Failure)
            assertTrue((badResult as AppResult.Failure).error is AppError.TransferFailed)

            // Move deletes source object after verified destination write
            val moveResult = coordinator.copyOrMove(
                CrossSourceTransferRequest(
                    entry = entry,
                    source = localSrc,
                    destination = s3Src,
                    destinationParentPath = "moved",
                    mode = CrossSourceTransferMode.MOVE
                )
            )
            assertTrue(moveResult is AppResult.Success)
            assertFalse(localProvider.objects.containsKey("/docs/hello.txt"))
            assertArrayEquals(payload, s3Provider.objects["moved/hello.txt"])
        } finally {
            db.close()
            tempRoot.deleteRecursively()
        }
    }

    private class InMemoryStreamingProvider(
        override val type: StorageProviderType
    ) : StreamingStorageProvider {
        val objects = LinkedHashMap<String, ByteArray>()

        override val capabilities = StorageCapabilities(
            maxSingleObjectBytes = Long.MAX_VALUE,
            defaultChunkSizeBytes = 64L * 1024 * 1024,
            supportsMultipartChunking = false,
            supportsResumableDownload = true,
            supportsResumableMultipartUpload = false,
            supportsClientSideEncryption = false,
            supportsStreamingPlayback = true,
            supportsServerSideMove = true
        )

        override suspend fun listContainers(): AppResult<List<StorageContainer>> = AppResult.Success(emptyList())
        override suspend fun createContainer(name: String): AppResult<StorageContainer> = AppResult.Failure(AppError.NotFound)
        override fun upload(request: StorageUploadRequest): Flow<StorageTransferProgress> = emptyFlow()
        override fun download(request: StorageDownloadRequest): Flow<StorageTransferProgress> = emptyFlow()
        override suspend fun delete(containerId: String, objectId: String): AppResult<Unit> = AppResult.Success(Unit)
        override suspend fun move(containerId: String, objectId: String, destinationFolderId: String?): AppResult<Unit> = AppResult.Success(Unit)
        override suspend fun verifyIntegrity(containerId: String, objectId: String, expectedSha256: String): AppResult<Boolean> = AppResult.Success(true)

        override suspend fun deleteEntry(source: StorageSource, path: String): AppResult<Unit> {
            objects.remove(path)
            return AppResult.Success(Unit)
        }

        override suspend fun openReadStream(source: StorageSource, entry: StorageEntry, offset: Long): AppResult<InputStream> {
            val bytes = objects[entry.path] ?: return AppResult.Failure(AppError.NotFound)
            val stream = ByteArrayInputStream(bytes)
            if (offset > 0) stream.skip(offset)
            return AppResult.Success(stream)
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
            val targetPath = if (parentPath.isBlank()) name else "${parentPath.trimEnd('/')}/$name"
            val bytes = input.readBytes()
            onProgress(bytes.size.toLong())
            objects[targetPath] = bytes
            return AppResult.Success(
                StorageEntry(
                    entryId = "${source.id}::$targetPath",
                    sourceId = source.id,
                    sourceType = type,
                    parentPath = parentPath,
                    path = targetPath,
                    name = name,
                    isDirectory = false,
                    sizeBytes = bytes.size.toLong(),
                    mimeType = mimeType,
                    remoteObjectId = targetPath
                )
            )
        }
    }
}
