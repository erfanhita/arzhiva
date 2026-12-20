/*
 * Segment models and range-splitting utilities adapted from AB Download Manager
 * (https://github.com/amir1376/ab-download-manager)
 * Copyright (c) amir1376 - Licensed under the Apache License, Version 2.0.
 */
package com.arzhiva.core.downloader.pro

import kotlinx.serialization.Serializable

enum class SegmentStatus {
    IDLE,
    DOWNLOADING,
    COMPLETED,
    FAILED
}

@Serializable
data class DownloadSegment(
    val index: Int,
    val from: Long,
    @Volatile var to: Long?,
    @Volatile var current: Long = from,
    @Volatile var status: SegmentStatus = SegmentStatus.IDLE
) {
    val totalLength: Long?
        get() = to?.let { (it - from + 1L).coerceAtLeast(0L) }

    val downloadedBytes: Long
        get() = (current - from).coerceAtLeast(0L)

    val remainingLength: Long?
        get() = to?.let { (it - current + 1L).coerceAtLeast(0L) }

    val isCompleted: Boolean
        get() = to?.let { current > it } == true

    val progressFraction: Float
        get() {
            val len = totalLength ?: return if (status == SegmentStatus.COMPLETED) 1f else 0f
            if (len <= 0L) return 1f
            return (downloadedBytes.toFloat() / len.toFloat()).coerceIn(0f, 1f)
        }
}

/**
 * Splits a known byte [size] into evenly distributed inclusive byte ranges respecting [minPartSize]
 * and [maxPartCount] so servers never receive tiny redundant connections.
 */
fun splitToRanges(
    size: Long,
    minPartSize: Long,
    maxPartCount: Int
): List<LongRange> {
    require(size >= 1L) { "size must be >= 1, got $size" }
    require(minPartSize >= 1L) { "minPartSize must be >= 1, got $minPartSize" }
    require(maxPartCount >= 1) { "maxPartCount must be >= 1, got $maxPartCount" }

    val minParts = (size + minPartSize - 1L) / minPartSize
    val actualPartCount = minOf(maxPartCount.toLong(), minParts).toInt().coerceAtLeast(1)
    val idealPartSize = size / actualPartCount
    val remainder = size % actualPartCount

    val ranges = ArrayList<LongRange>(actualPartCount)
    var start = 0L
    for (i in 1..actualPartCount) {
        var end = start + idealPartSize - 1L
        if (i <= remainder) end++
        ranges.add(start..end)
        start = end + 1L
    }
    return ranges
}
