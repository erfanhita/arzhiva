package com.drdisagree.teledrive.domain.storage

/**
 * Declares what a [StorageProvider] natively supports so the transfer engine and UI adapt without
 * coupling to provider-specific SDKs.
 */
data class StorageCapabilities(
    val maxSingleObjectBytes: Long,
    val defaultChunkSizeBytes: Long,
    val supportsMultipartChunking: Boolean,
    val supportsResumableDownload: Boolean,
    val supportsResumableMultipartUpload: Boolean,
    val supportsClientSideEncryption: Boolean,
    val supportsStreamingPlayback: Boolean,
    val supportsServerSideMove: Boolean
)
