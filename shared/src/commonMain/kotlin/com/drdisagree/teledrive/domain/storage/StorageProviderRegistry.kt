package com.drdisagree.teledrive.domain.storage

/**
 * Holds operational [StorageProvider] implementations and publishes the full provider catalog
 * (Phase 1 active Telegram provider + Phase 2 architectural targets).
 */
class StorageProviderRegistry(
    providers: List<StorageProvider>
) {
    private val byType: Map<StorageProviderType, StorageProvider> = providers.associateBy { it.type }

    fun providerOf(type: StorageProviderType): StorageProvider? = byType[type]

    fun activeProvider(): StorageProvider =
        byType[StorageProviderType.LOCAL]
            ?: byType[StorageProviderType.TELEGRAM]
            ?: byType.values.firstOrNull()
            ?: error("No operational storage provider registered")

    fun registeredProviders(): List<StorageProvider> = byType.values.toList()

    fun supportedProviderCatalog(): List<StorageProviderDescriptor> =
        StorageProviderType.entries.map { type ->
            val registered = byType[type]
            StorageProviderDescriptor(
                type = type,
                capabilities = registered?.capabilities ?: defaultPlannedCapabilities(type),
                isRegistered = registered != null,
                isOperational = registered != null
            )
        }

    private fun defaultPlannedCapabilities(type: StorageProviderType): StorageCapabilities =
        when (type) {
            StorageProviderType.TELEGRAM -> StorageCapabilities(
                maxSingleObjectBytes = 2L * 1024 * 1024 * 1024,
                defaultChunkSizeBytes = 512L * 1024 * 1024,
                supportsMultipartChunking = true,
                supportsResumableDownload = true,
                supportsResumableMultipartUpload = true,
                supportsClientSideEncryption = true,
                supportsStreamingPlayback = true,
                supportsServerSideMove = true
            )

            StorageProviderType.S3 -> StorageCapabilities(
                maxSingleObjectBytes = 5L * 1024 * 1024 * 1024,
                defaultChunkSizeBytes = 64L * 1024 * 1024,
                supportsMultipartChunking = true,
                supportsResumableDownload = true,
                supportsResumableMultipartUpload = true,
                supportsClientSideEncryption = true,
                supportsStreamingPlayback = true,
                supportsServerSideMove = false
            )

            else -> StorageCapabilities(
                maxSingleObjectBytes = Long.MAX_VALUE,
                defaultChunkSizeBytes = 64L * 1024 * 1024,
                supportsMultipartChunking = true,
                supportsResumableDownload = true,
                supportsResumableMultipartUpload = true,
                supportsClientSideEncryption = true,
                supportsStreamingPlayback = true,
                supportsServerSideMove = true
            )
        }
}
