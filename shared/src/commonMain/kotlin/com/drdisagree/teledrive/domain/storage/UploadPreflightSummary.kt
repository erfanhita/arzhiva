package com.drdisagree.teledrive.domain.storage

import com.drdisagree.teledrive.domain.model.FileCategory

/**
 * Preflight inventory shown before starting an upload so users can verify total size,
 * item count, folder count, category mix, and sample file names — preventing accidental
 * uploads of huge directories (e.g., 10,000+ nested files).
 */
data class UploadPreflightSummary(
    val destinationName: String,
    val totalFiles: Int,
    val totalFolders: Int,
    val totalBytes: Long,
    val categoryCounts: Map<FileCategory, Int> = emptyMap(),
    val sampleNames: List<String> = emptyList(),
    val truncated: Boolean = false
) {
    val isLargeBatch: Boolean
        get() = truncated || totalFiles >= LARGE_FILE_COUNT || totalBytes >= LARGE_BATCH_BYTES

    companion object {
        const val LARGE_FILE_COUNT = 50
        const val LARGE_BATCH_BYTES = 500L * 1024L * 1024L
        const val MAX_SCAN_FILES = 50_000
    }
}
