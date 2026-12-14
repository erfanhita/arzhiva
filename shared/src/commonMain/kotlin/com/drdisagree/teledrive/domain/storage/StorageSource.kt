package com.drdisagree.teledrive.domain.storage

import com.drdisagree.teledrive.domain.model.FileCategory

data class StorageSource(
    val id: String,
    val type: StorageProviderType,
    val displayName: String,
    val rootPath: String? = null,
    val endpoint: String? = null,
    val credentialsKey: String? = null,
    val legacyChatId: Long? = null,
    val isEnabled: Boolean = true,
    val isDefault: Boolean = false,
    val lastIndexedAt: Long = 0L,
    val createdAt: Long = 0L
)

data class FileLocationBadge(
    val sourceId: String,
    val sourceName: String,
    val sourceType: StorageProviderType,
    val remoteObjectId: String,
    val isEncrypted: Boolean = false,
    val verifiedAt: Long? = null
)

data class StorageEntry(
    val entryId: String,
    val sourceId: String,
    val sourceType: StorageProviderType,
    val parentPath: String,
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val mimeType: String,
    val category: FileCategory = FileCategory.fromMimeType(mimeType),
    val modifiedAt: Long = 0L,
    val contentHashSha256: String? = null,
    val localPath: String? = null,
    val remoteObjectId: String? = null,
    val legacyFileId: String? = null,
    val isEncrypted: Boolean = false,
    val locations: List<FileLocationBadge> = emptyList()
)

data class FileTag(
    val id: String,
    val name: String,
    val colorHex: String,
    val createdAt: Long = 0L
)

data class FileVersion(
    val versionId: String,
    val fileId: String,
    val sourceId: String,
    val remoteObjectId: String,
    val versionNumber: Int,
    val sizeBytes: Long,
    val sha256: String? = null,
    val retentionTag: String = "MANUAL",
    val createdAt: Long
)

enum class CrossSourceTransferMode {
    COPY,
    MOVE
}

data class CrossSourceTransferRequest(
    val entry: StorageEntry,
    val source: StorageSource,
    val destination: StorageSource,
    val destinationParentPath: String = "",
    val mode: CrossSourceTransferMode = CrossSourceTransferMode.COPY,
    val encryptDestination: Boolean = false
)

sealed interface CrossSourceTransferProgress {
    data class InProgress(
        val transferredBytes: Long,
        val totalBytes: Long,
        val stage: String
    ) : CrossSourceTransferProgress

    data class Completed(
        val destinationEntry: StorageEntry,
        val verifiedSha256: String?
    ) : CrossSourceTransferProgress
}
