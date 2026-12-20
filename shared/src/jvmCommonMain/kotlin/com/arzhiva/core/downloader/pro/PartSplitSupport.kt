/*
 * Dynamic part work-stealing helper adapted from AB Download Manager
 * (https://github.com/amir1376/ab-download-manager)
 * Copyright (c) amir1376 - Licensed under the Apache License, Version 2.0.
 */
package com.arzhiva.core.downloader.pro

import kotlin.math.min

/**
 * Coordinates safe-zone buffered reads for an active [DownloadSegment] so finished connections
 * can dynamically split a slow connection's remaining range in half without data races.
 */
class PartSplitSupport(
    val segment: DownloadSegment,
    private val partEndLock: Any,
    private val minPartSizeBytes: Long
) {
    @Volatile
    var safeZone: Long = segment.current - 1L

    fun remainingSafe(): Long = (safeZone + 1L - segment.current).coerceAtLeast(0L)

    fun howMuchCanRead(expandToBufferSize: Long): Long {
        val currentSafe = remainingSafe()
        if (currentSafe < expandToBufferSize) {
            if (extendSafeZone()) {
                return remainingSafe()
            }
        }
        return currentSafe
    }

    private fun extendSafeZone(): Boolean {
        synchronized(partEndLock) {
            val end = segment.to
            val remaining = segment.remainingLength ?: Long.MAX_VALUE
            if (remaining <= 0L) return false
            val oldSafeZone = safeZone
            val candidate = oldSafeZone + min(remaining, SAFE_ZONE_SIZE)
            val newSafeZone = if (end != null) candidate.coerceAtMost(end) else candidate
            if (newSafeZone <= oldSafeZone) return false
            safeZone = newSafeZone
            return true
        }
    }

    fun canSplit(): Boolean {
        val end = segment.to ?: return false
        val delta = end - safeZone
        val possibleNewSize = divideDelta(delta)
        return possibleNewSize >= minPartSizeBytes
    }

    fun splitSegment(nextIndex: Int): DownloadSegment? {
        synchronized(partEndLock) {
            val end = segment.to ?: return null
            if (!canSplit()) return null
            val delta = end - safeZone
            val newCurrentEnd = safeZone + divideDelta(delta)
            if (newCurrentEnd + 1L > end) return null

            val stolen = DownloadSegment(
                index = nextIndex,
                from = newCurrentEnd + 1L,
                to = end,
                current = newCurrentEnd + 1L,
                status = SegmentStatus.IDLE
            )
            segment.to = newCurrentEnd
            return stolen
        }
    }

    private fun divideDelta(delta: Long): Long = (delta / 2L) + (delta % 2L)

    companion object {
        const val SAFE_ZONE_SIZE: Long = 1024L * 1024L
    }
}
