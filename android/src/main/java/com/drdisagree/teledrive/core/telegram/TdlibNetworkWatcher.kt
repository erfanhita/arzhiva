package com.drdisagree.teledrive.core.telegram

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.drdisagree.teledrive.core.common.SafeLog
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope

class TdlibNetworkWatcher(
    context: Context,
    scope: CoroutineScope,
    onChange: () -> Unit
) {

    private data class RouteKey(val network: Network, val vpnActive: Boolean)

    private val manager = context.getSystemService(ConnectivityManager::class.java)
    private val started = AtomicBoolean(false)
    private val settler = NetworkSettler<RouteKey>(scope, SETTLE_MS, onChange)

    @Volatile
    private var lastRoute: RouteKey? = null

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            val hasVpn = manager?.getNetworkCapabilities(network)
                ?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            val route = RouteKey(network, hasVpn)
            lastRoute = route
            settler.available(route)
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            val route = RouteKey(
                network,
                networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
            )
            if (route != lastRoute) {
                lastRoute = route
                settler.available(route)
            }
        }

        override fun onLost(network: Network) {
            val previous = lastRoute
            if (previous != null && previous.network == network) {
                lastRoute = null
                settler.lost(previous)
            }
        }
    }

    fun start() {
        val connectivity = manager ?: return
        if (!started.compareAndSet(false, true)) return
        runCatching { connectivity.registerDefaultNetworkCallback(callback) }
            .onFailure {
                started.set(false)
                SafeLog.w(TAG, "Could not watch network changes", it)
            }
    }

    private companion object {
        const val TAG = "TdlibNetworkWatcher"
        const val SETTLE_MS = 3_000L
    }
}
