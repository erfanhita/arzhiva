package com.drdisagree.teledrive.core.transfer

/**
 * Pure telemetry math for multi-part (512 MiB) and single-part transfers: computes active part
 * number, total parts, remaining bytes, and ETA without touching platform or database types.
 */
object TransferTelemetry {

    const val DEFAULT_PART_SIZE_BYTES: Long = 512L * 1024 * 1024

    data class Snapshot(
        val transferredBytes: Long,
        val totalBytes: Long,
        val partCount: Int,
        val currentPart: Int,
        val speedBytesPerSecond: Long,
        val etaSeconds: Long?
    ) {
        val isMultipart: Boolean get() = partCount > 1

        val progressFraction: Float
            get() = if (totalBytes > 0L) {
                (transferredBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f)
            } else {
                0f
            }
    }

    fun snapshot(
        transferredBytes: Long,
        totalBytes: Long,
        speedBytesPerSecond: Long,
        partSizeBytes: Long = DEFAULT_PART_SIZE_BYTES,
        explicitPartCount: Int = 0
    ): Snapshot {
        val safeTotal = totalBytes.coerceAtLeast(0L)
        val safeTransferred = transferredBytes.coerceIn(0L, safeTotal)
        val computedParts = if (safeTotal <= 0L) {
            1
        } else {
            val whole = safeTotal / partSizeBytes
            val rem = safeTotal % partSizeBytes
            (whole + if (rem > 0L) 1L else 0L).toInt().coerceAtLeast(1)
        }
        val partCount = if (explicitPartCount > 1) explicitPartCount else computedParts
        val currentPart = if (partCount <= 1 || safeTransferred == 0L) {
            1
        } else if (safeTransferred >= safeTotal) {
            partCount
        } else {
            ((safeTransferred / partSizeBytes).toInt() + 1).coerceIn(1, partCount)
        }
        val eta = if (speedBytesPerSecond > 0L && safeTotal > safeTransferred) {
            (safeTotal - safeTransferred) / speedBytesPerSecond
        } else {
            null
        }
        return Snapshot(
            transferredBytes = safeTransferred,
            totalBytes = safeTotal,
            partCount = partCount,
            currentPart = currentPart,
            speedBytesPerSecond = speedBytesPerSecond.coerceAtLeast(0L),
            etaSeconds = eta
        )
    }
}
