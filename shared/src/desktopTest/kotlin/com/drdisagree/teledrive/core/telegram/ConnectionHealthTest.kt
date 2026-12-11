package com.drdisagree.teledrive.core.telegram

import com.drdisagree.teledrive.core.network.NetworkStatus
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

class ConnectionHealthTest {

    @Test
    fun `blocked VPN-off connection promotes to UNREACHABLE, retries cleanly, and recovers on READY`() =
        runBlocking {
            val connection = MutableStateFlow(TelegramConnectionState.CONNECTING)
            val network = MutableStateFlow(NetworkStatus.UNMETERED)
            val retries = MutableStateFlow(0)
            val observed = mutableListOf<ConnectionHealth>()

            val collector = launch {
                observeConnectionHealth(
                    connectionState = connection,
                    networkStatus = network,
                    retrySignals = retries,
                    connectTimeoutMs = 120L,
                    retryTimeoutMs = 100L,
                    offlineDebounceMs = 50L
                ).collect { observed += it }
            }

            try {
                withTimeout(5.seconds) {
                    // Initial connecting -> times out into UNREACHABLE while Wi-Fi is up (VPN off)
                    while (observed.lastOrNull() != ConnectionHealth.UNREACHABLE) delay(15)
                    assertEquals(
                        listOf(ConnectionHealth.CONNECTING, ConnectionHealth.UNREACHABLE),
                        observed.toList()
                    )

                    // Manual Retry while VPN is still off -> RECONNECTING -> back to UNREACHABLE
                    retries.value = 1
                    while (observed.size < 4) delay(15)
                    assertEquals(ConnectionHealth.RECONNECTING, observed[2])
                    assertEquals(ConnectionHealth.UNREACHABLE, observed[3])

                    // VPN turns ON -> TDLib syncs and reaches READY -> CONNECTED
                    retries.value = 2
                    while (observed.lastOrNull() != ConnectionHealth.RECONNECTING) delay(10)
                    connection.value = TelegramConnectionState.UPDATING
                    while (observed.lastOrNull() != ConnectionHealth.SYNCING) delay(10)
                    connection.value = TelegramConnectionState.READY
                    while (observed.lastOrNull() != ConnectionHealth.CONNECTED) delay(10)
                }
            } finally {
                collector.cancel()
            }
        }

    @Test
    fun `device offline state promotes to OFFLINE instead of UNREACHABLE`() = runBlocking {
        val connection = MutableStateFlow(TelegramConnectionState.WAITING_FOR_NETWORK)
        val network = MutableStateFlow(NetworkStatus.UNAVAILABLE)
        val retries = MutableStateFlow(0)
        val observed = mutableListOf<ConnectionHealth>()

        val collector = launch {
            observeConnectionHealth(
                connectionState = connection,
                networkStatus = network,
                retrySignals = retries,
                connectTimeoutMs = 200L,
                retryTimeoutMs = 200L,
                offlineDebounceMs = 40L
            ).collect { observed += it }
        }

        try {
            withTimeout(5.seconds) {
                while (observed.lastOrNull() != ConnectionHealth.OFFLINE) delay(15)
            }
            assertEquals(listOf(ConnectionHealth.OFFLINE), observed.toList())
        } finally {
            collector.cancel()
        }
    }
}
