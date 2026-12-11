package com.drdisagree.teledrive.core.telegram

import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class TelegramRetryPolicyTest {

    @Test
    fun `backoff doubles deterministically and caps cleanly`() {
        assertEquals(500L, TelegramRetryPolicy.backoffDelayMs(0, 500L, 10_000L))
        assertEquals(1_000L, TelegramRetryPolicy.backoffDelayMs(1, 500L, 10_000L))
        assertEquals(2_000L, TelegramRetryPolicy.backoffDelayMs(2, 500L, 10_000L))
        assertEquals(10_000L, TelegramRetryPolicy.backoffDelayMs(10, 500L, 10_000L))
    }

    @Test
    fun `jitter stays inside zero to delay inclusive`() {
        val rng = Random(42)
        repeat(20) {
            val jitter = TelegramRetryPolicy.jitteredDelayMs(1_000L, rng)
            assertTrue(jitter in 0L..1_000L)
        }
    }

    @Test
    fun `unauthorized error fails fast without retrying`() = runBlocking {
        var calls = 0
        try {
            TelegramRetryPolicy.executeWithRetry(maxAttempts = 4, delayFn = {}) {
                calls += 1
                throw TelegramException(401, "Unauthorized")
            }
            fail("Expected TelegramException")
        } catch (_: TelegramException) {
            // expected
        }
        assertEquals(1, calls)
    }

    @Test
    fun `flood wait honors retryAfterSeconds and succeeds on retry`() = runBlocking {
        val waits = mutableListOf<Long>()
        var calls = 0
        val result = TelegramRetryPolicy.executeWithRetry(
            maxAttempts = 3,
            baseMs = 500L,
            maxDelayMs = 30_000L,
            delayFn = { waits += it }
        ) {
            calls += 1
            if (calls == 1) throw TelegramException(429, "Too Many Requests: retry after 4", retryAfterSeconds = 4)
            "ok"
        }
        assertEquals("ok", result)
        assertEquals(listOf(4_000L), waits)
    }
}
