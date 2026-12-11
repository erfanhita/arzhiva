package com.drdisagree.teledrive.domain.storage

data class StorageContainer(
    val id: String,
    val name: String,
    val provider: StorageProviderType,
    val itemCount: Int = 0,
    val isActive: Boolean = false
)

data class StorageObject(
    val id: String,
    val containerId: String,
    val name: String,
    val sizeBytes: Long,
    val mimeType: String,
    val contentHashSha256: String? = null,
    val partCount: Int = 1,
    val isEncrypted: Boolean = false
)

data class StorageUploadRequest(
    val containerId: String,
    val localPath: String,
    val targetName: String,
    val mimeType: String,
    val encrypt: Boolean,
    val expectedSha256: String? = null
)

data class StorageDownloadRequest(
    val containerId: String,
    val objectId: String,
    val targetPath: String,
    val expectedSizeBytes: Long,
    val expectedSha256: String? = null,
    val encrypted: Boolean = false
)

sealed interface StorageTransferProgress {
    data class InProgress(
        val transferredBytes: Long,
        val totalBytes: Long,
        val partIndex: Int = 0,
        val totalParts: Int = 1
    ) : StorageTransferProgress

    data class Completed(
        val objectId: String,
        val verifiedSha256: String? = null
    ) : StorageTransferProgress
}

data class StorageProviderDescriptor(
    val type: StorageProviderType,
    val capabilities: StorageCapabilities,
    val isRegistered: Boolean,
    val isOperational: Boolean
)
