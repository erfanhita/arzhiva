package com.arzhiva.presentation.common

data class CloudStorageUsage(
    val usedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val freeBytes: Long = 0L,
    val fileCount: Int? = null
) {
    val hasQuota: Boolean get() = totalBytes > 0L

    val usedFraction: Float
        get() = if (totalBytes > 0L) {
            (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}
