package com.drdisagree.teledrive.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.drdisagree.teledrive.core.localsend.JvmLocalLanNetworkBinding
import com.drdisagree.teledrive.core.localsend.LanInterfaceAddress
import java.net.DatagramSocket
import java.net.Inet4Address
import javax.net.SocketFactory

/**
 * Android-specific [com.drdisagree.teledrive.core.localsend.LocalLanNetworkBinding] that binds
 * Send Nearby UDP discovery and TCP file transfers directly to the underlying `TRANSPORT_WIFI`
 * or `TRANSPORT_ETHERNET` [Network] so LAN traffic bypasses active VPN tunnels whenever the VPN
 * does not enforce OS lockdown.
 */
class AndroidLocalLanNetworkBinding(
    private val context: Context
) : JvmLocalLanNetworkBinding() {

    private val connectivityManager: ConnectivityManager?
        get() = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    override fun lanAddresses(): List<LanInterfaceAddress> {
        val merged = linkedMapOf<String, LanInterfaceAddress>()
        super.lanAddresses().forEach { merged.putIfAbsent(it.hostAddress, it) }

        val cm = connectivityManager ?: return merged.values.toList()
        for (network in allLanCandidateNetworks(cm)) {
            val linkProps = runCatching { cm.getLinkProperties(network) }.getOrNull() ?: continue
            val ifaceName = linkProps.interfaceName ?: "wlan0"
            if (isTunnelInterfaceName(ifaceName)) continue
            linkProps.linkAddresses.forEach { linkAddr ->
                val ipv4 = linkAddr.address as? Inet4Address ?: return@forEach
                val host = ipv4.hostAddress ?: return@forEach
                if (ipv4.isLoopbackAddress || ipv4.isLinkLocalAddress) return@forEach
                val prefix = linkAddr.prefixLength.coerceIn(8, 30)
                merged.putIfAbsent(
                    host,
                    LanInterfaceAddress(
                        interfaceName = ifaceName,
                        hostAddress = host,
                        broadcastAddress = computeDirectedBroadcast(ipv4.address, prefix),
                        prefixLength = prefix
                    )
                )
            }
        }
        return merged.values.toList()
    }

    override fun isVpnActive(): Boolean {
        val cm = connectivityManager
        if (cm != null) {
            val hasVpnTransport = runCatching {
                cm.allNetworks.any { network ->
                    cm.getNetworkCapabilities(network)
                        ?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
                }
            }.getOrDefault(false)
            if (hasVpnTransport) return true
        }
        return super.isVpnActive()
    }

    override fun directLanSocketFactory(): SocketFactory? =
        findPreferredLanNetwork()?.socketFactory

    override fun bindUdpSocket(socket: DatagramSocket): Boolean {
        val network = findPreferredLanNetwork() ?: return false
        return runCatching {
            network.bindSocket(socket)
            true
        }.getOrDefault(false)
    }

    private fun findPreferredLanNetwork(): Network? {
        val cm = connectivityManager ?: return null
        return allLanCandidateNetworks(cm).firstOrNull()
    }

    @Suppress("DEPRECATION")
    private fun allLanCandidateNetworks(cm: ConnectivityManager): List<Network> =
        runCatching {
            val scored = mutableListOf<Pair<Int, Network>>()
            cm.allNetworks.forEach { network ->
                val caps = cm.getNetworkCapabilities(network) ?: return@forEach
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return@forEach
                val score = when {
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> 0
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> 1
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI_AWARE) -> 2
                    else -> return@forEach
                }
                scored.add(score to network)
            }
            scored.sortedBy { it.first }.map { it.second }
        }.getOrDefault(emptyList())
}
