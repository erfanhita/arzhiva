package com.drdisagree.teledrive.domain.storage

import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.testing.unused
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageProviderRegistryTest {

    @Test
    fun `exposes telegram as operational in phase 1 and future providers as contract-ready`() {
        val telegram = FakeTelegramProvider()
        val registry = StorageProviderRegistry(listOf(telegram))

        assertEquals(StorageProviderType.TELEGRAM, registry.activeProvider().type)
        assertNotNull(registry.providerOf(StorageProviderType.TELEGRAM))
        assertNull(registry.providerOf(StorageProviderType.GOOGLE_DRIVE))

        val catalog = registry.supportedProviderCatalog()
        assertEquals(StorageProviderType.entries.size, catalog.size)

        val tgEntry = catalog.first { it.type == StorageProviderType.TELEGRAM }
        assertTrue(tgEntry.isOperational)
        assertTrue(tgEntry.isRegistered)
        assertEquals(512L * 1024 * 1024, tgEntry.capabilities.defaultChunkSizeBytes)

        listOf(
            StorageProviderType.GOOGLE_DRIVE,
            StorageProviderType.ONEDRIVE,
            StorageProviderType.DROPBOX,
            StorageProviderType.S3,
            StorageProviderType.WEBDAV,
            StorageProviderType.LOCAL
        ).forEach { futureType ->
            val entry = catalog.first { it.type == futureType }
            assertFalse(entry.isOperational)
            assertFalse(entry.isRegistered)
        }
    }

    private class FakeTelegramProvider : StorageProvider {
        override val type = StorageProviderType.TELEGRAM
        override val capabilities = StorageCapabilities(
            maxSingleObjectBytes = 2L * 1024 * 1024 * 1024,
            defaultChunkSizeBytes = 512L * 1024 * 1024,
            supportsMultipartChunking = true,
            supportsResumableDownload = true,
            supportsResumableMultipartUpload = true,
            supportsClientSideEncryption = true,
            supportsStreamingPlayback = true,
            supportsServerSideMove = true
        )

        override suspend fun listContainers(): AppResult<List<StorageContainer>> = unused()
        override suspend fun createContainer(name: String): AppResult<StorageContainer> = unused()
        override fun upload(request: StorageUploadRequest): Flow<StorageTransferProgress> = emptyFlow()
        override fun download(request: StorageDownloadRequest): Flow<StorageTransferProgress> = emptyFlow()
        override suspend fun delete(containerId: String, objectId: String): AppResult<Unit> = unused()
        override suspend fun move(containerId: String, objectId: String, destinationFolderId: String?) =
            unused<AppResult<Unit>>()
        override suspend fun verifyIntegrity(containerId: String, objectId: String, expectedSha256: String) =
            unused<AppResult<Boolean>>()
    }
}
