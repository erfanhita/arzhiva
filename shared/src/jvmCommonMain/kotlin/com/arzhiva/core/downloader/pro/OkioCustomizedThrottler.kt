/*
 * Nanosecond token-bucket bandwidth throttler adapted from AB Download Manager
 * (https://github.com/amir1376/ab-download-manager)
 * Copyright (c) amir1376 - Licensed under the Apache License, Version 2.0.
 */
package com.arzhiva.core.downloader.pro

import java.io.InterruptedIOException
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import okio.Buffer
import okio.ForwardingSource
import okio.Source

/**
 * Shared dynamic speed limiter applied across all active HTTP download streams.
 * Setting `bytesPerSecond <= 0L` removes the limit immediately without restarting transfers.
 */
class OkioSpeedLimiter {

    private val lock = ReentrantLock()
    private val condition = lock.newCondition()

    @Volatile
    private var bytesPerSecond: Long = 0L
    private var waitByteCount: Long = 8L * 1024L
    private var maxByteCount: Long = 64L * 1024L
    private var allocatedUntil: Long = System.nanoTime()

    fun setBytesPerSecond(bytesPerSecond: Long, changeImmediately: Boolean = true) {
        lock.withLock {
            if (bytesPerSecond <= 0L) {
                this.bytesPerSecond = 0L
                condition.signalAll()
                return
            }
            val safeRate = bytesPerSecond.coerceAtLeast(4L * 1024L)
            this.waitByteCount = (safeRate / 16L).coerceIn(1024L, 16L * 1024L)
            this.maxByteCount = (safeRate / 2L).coerceIn(this.waitByteCount, 256L * 1024L)
            if (changeImmediately) {
                this.allocatedUntil = System.nanoTime()
            }
            this.bytesPerSecond = safeRate
            condition.signalAll()
        }
    }

    fun bytesPerSecondLimit(): Long = bytesPerSecond

    fun wrap(source: Source): Source = object : ForwardingSource(source) {
        override fun read(sink: Buffer, byteCount: Long): Long {
            val allowed = take(byteCount.coerceAtLeast(1L))
            return super.read(sink, allowed)
        }
    }

    internal fun take(byteCount: Long): Long {
        if (bytesPerSecond <= 0L) return byteCount
        lock.withLock {
            while (true) {
                if (bytesPerSecond <= 0L) return byteCount
                val now = System.nanoTime()
                val decision = byteCountOrWaitNanos(now, byteCount)
                if (decision >= 0L) return decision
                try {
                    condition.awaitNanos(-decision)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    throw InterruptedIOException("Speed limiter wait interrupted")
                }
            }
        }
    }

    private fun byteCountOrWaitNanos(now: Long, byteCount: Long): Long {
        val rate = bytesPerSecond
        if (rate <= 0L) return byteCount

        val idleNanos = maxOf(allocatedUntil - now, 0L)
        val immediateBytes = maxByteCount - (idleNanos * rate / 1_000_000_000L)

        if (immediateBytes >= byteCount) {
            allocatedUntil = now + idleNanos + (byteCount * 1_000_000_000L / rate)
            return byteCount
        }
        if (immediateBytes >= waitByteCount) {
            allocatedUntil = now + (maxByteCount * 1_000_000_000L / rate)
            return immediateBytes
        }

        val minBytes = minOf(waitByteCount, byteCount)
        val minWaitNanos = idleNanos + ((minBytes - maxByteCount) * 1_000_000_000L / rate)
        if (minWaitNanos <= 0L) {
            allocatedUntil = now + (maxByteCount * 1_000_000_000L / rate)
            return minBytes
        }
        return -minWaitNanos
    }
}
