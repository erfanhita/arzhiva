package com.drdisagree.teledrive.domain.insights

import com.drdisagree.teledrive.domain.model.DriveFile

data class DuplicateGroup(
    val key: String,
    val displayName: String,
    val sizeBytes: Long,
    val files: List<DriveFile>,
    val reclaimableBytes: Long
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
    val reclaimableDuplicateBytes: Long = 0L
)
