package com.drdisagree.teledrive.core.telegram

import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.min
import kotlin.random.Random
import kotlinx.coroutines.delay

/**
 * Exponential backoff + full jitter + FLOOD_WAIT-aware retry helper adapted from
 * `NeritonDias/telecollection` (`internal/telegram/retry/retry.go`).
 */
object TelegramRetryPolicy {

    fun backoffDelayMs(attempt: Int, baseMs: Long, maxDelayMs: Long): Long {
        if (baseMs <= 0L || maxDelayMs <= 0L) return 0L
        val clampedAttempt = attempt.coerceAtLeast(0)
        var current = min(baseMs, maxDelayMs)
        repeat(clampedAttempt) {
            if (current >= maxDelayMs) return maxDelayMs
            current = if (current > maxDelayMs / 2L) maxDelayMs else current * 2L
        }
        return min(current, maxDelayMs)
    }

    fun jitteredDelayMs(delayMs: Long, random: Random = Random.Default): Long {
        if (delayMs <= 0L) return 0L
        return random.nextLong(delayMs + 1L)
    }

    suspend fun <T> executeWithRetry(
        maxAttempts: Int = 3,
        baseMs: Long = 800L,
        maxDelayMs: Long = 15_000L,
        random: Random = Random.Default,
        delayFn: suspend (Long) -> Unit = { delay(it) },
        block: suspend (attempt: Int) -> T
    ): T {
        val attempts = maxAttempts.coerceAtLeast(1)
        var lastError: TelegramException? = null
        for (attempt in 0 until attempts) {
            try {
                return block(attempt)
            } catch (ce: CancellationException) {
                throw ce
            } catch (te: TelegramException) {
                if (te.isUnauthorized || te.isChannelLimit) throw te
                lastError = te
                if (attempt == attempts - 1) throw te
                val waitMs = if (te.isRateLimit && (te.retryAfterSeconds ?: 0) > 0) {
                    (te.retryAfterSeconds!!.toLong() * 1_000L).coerceAtMost(maxDelayMs)
                } else {
                    jitteredDelayMs(backoffDelayMs(attempt, baseMs, maxDelayMs), random)
                }
                if (waitMs > 0L) delayFn(waitMs)
            }
        }
        throw lastError ?: TelegramException(500, "Telegram operation failed")
    }
}
