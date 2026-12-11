package com.drdisagree.teledrive.core.telegram

import com.drdisagree.teledrive.core.network.NetworkStatus
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.transformLatest

enum class ConnectionHealth {
    CONNECTING,
    RECONNECTING,
    SYNCING,
    CONNECTED,
    OFFLINE,
    UNREACHABLE
}

/**
 * Turns raw TDLib [TelegramConnectionState] + OS [NetworkStatus] into user-actionable health.
 *
 * When a VPN is off or Telegram is blocked, OS network stays UP while TDLib sits in CONNECTING
 * indefinitely; after [connectTimeoutMs] (or [retryTimeoutMs] on manual retry) this promotes
 * CONNECTING -> UNREACHABLE so the UI surfaces an explicit error with a Retry action.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun observeConnectionHealth(
    connectionState: Flow<TelegramConnectionState>,
    networkStatus: Flow<NetworkStatus>,
    retrySignals: Flow<Int>,
    connectTimeoutMs: Long = DEFAULT_CONNECT_TIMEOUT_MS,
    retryTimeoutMs: Long = DEFAULT_RETRY_TIMEOUT_MS,
    offlineDebounceMs: Long = DEFAULT_OFFLINE_DEBOUNCE_MS
): Flow<ConnectionHealth> = combine(
    connectionState,
    networkStatus,
    retrySignals
) { connection, network, retryCount ->
    Triple(connection, network, retryCount)
}.transformLatest { (connection, network, retryCount) ->
    when {
        connection == TelegramConnectionState.READY -> emit(ConnectionHealth.CONNECTED)
        connection == TelegramConnectionState.UPDATING -> emit(ConnectionHealth.SYNCING)
        network == NetworkStatus.UNAVAILABLE -> {
            if (retryCount > 0) emit(ConnectionHealth.RECONNECTING)
            delay(offlineDebounceMs.milliseconds)
            emit(ConnectionHealth.OFFLINE)
        }
        else -> {
            val manualRetry = retryCount > 0
            emit(if (manualRetry) ConnectionHealth.RECONNECTING else ConnectionHealth.CONNECTING)
            delay((if (manualRetry) retryTimeoutMs else connectTimeoutMs).milliseconds)
            emit(ConnectionHealth.UNREACHABLE)
        }
    }
}.distinctUntilChanged()

const val DEFAULT_CONNECT_TIMEOUT_MS = 12_000L
const val DEFAULT_RETRY_TIMEOUT_MS = 10_000L
const val DEFAULT_OFFLINE_DEBOUNCE_MS = 2_000L
