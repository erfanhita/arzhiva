package com.drdisagree.teledrive.domain.insights

import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.storage.StorageProviderType

data class DuplicateGroup(
    val key: String,
    val displayName: String,
    val sizeBytes: Long,
    val files: List<DriveFile>,
    val reclaimableBytes: Long
)

data class CrossSourceLocationRecord(
    val sha256: String,
    val displayName: String,
    val sizeBytes: Long,
    val sourceId: String,
    val sourceType: StorageProviderType,
    val sourceName: String,
    val locationId: String,
    val localPath: String? = null
)

data class CrossSourceMirrorGroup(
    val sha256: String,
    val displayName: String,
    val sizeBytes: Long,
    val localLocationIds: List<String>,
    val localPaths: List<String>,
    val cloudSourceNames: List<String>,
    val reclaimableLocalBytes: Long
)

data class StorageInsights(
    val totalFiles: Int = 0,
    val totalBytes: Long = 0L,
    val encryptedFiles: Int = 0,
    val hashVerifiedFiles: Int = 0,
    val multiPartVaultFiles: Int = 0,
    val largeFilesCount: Int = 0,
    val largeFilesBytes: Long = 0L,
    val oldFilesCount: Int = 0,
    val oldFilesBytes: Long = 0L,
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val reclaimableDuplicateBytes: Long = 0L,
    val crossSourceMirrors: List<CrossSourceMirrorGroup> = emptyList(),
    val reclaimableLocalMirrorBytes: Long = 0L
)
