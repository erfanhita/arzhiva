package com.arzhiva.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.arzhiva.core.localsend.JvmLocalLanNetworkBinding
import com.arzhiva.core.localsend.LanInterfaceAddress
import com.arzhiva.core.localsend.LocalLanNetworkBinding
import java.net.DatagramSocket
import java.net.Inet4Address
import javax.net.SocketFactory

/**
 * Android-specific [com.arzhiva.core.localsend.LocalLanNetworkBinding] that binds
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
        val cm = connectivityManager
        if (cm != null) {
            for (network in allLanCandidateNetworks(cm)) {
                val linkProps = runCatching { cm.getLinkProperties(network) }.getOrNull() ?: continue
                val ifaceName = linkProps.interfaceName ?: "wlan0"
                if (isNonLanInterfaceName(ifaceName)) continue
                val gateway = runCatching {
                    linkProps.routes.firstOrNull { route ->
                        route.isDefaultRoute && route.gateway is Inet4Address
                    }?.gateway?.hostAddress?.takeIf { LocalLanNetworkBinding.isPrivateOrLinkLocalLanIp(it) }
                }.getOrNull()
                linkProps.linkAddresses.forEach { linkAddr ->
                    val ipv4 = linkAddr.address as? Inet4Address ?: return@forEach
                    val host = ipv4.hostAddress ?: return@forEach
                    if (ipv4.isLoopbackAddress ||
                        ipv4.isLinkLocalAddress ||
                        !LocalLanNetworkBinding.isPrivateOrLinkLocalLanIp(host)
                    ) {
                        return@forEach
                    }
                    val prefix = linkAddr.prefixLength.coerceIn(8, 30)
                    val next = LanInterfaceAddress(
                        interfaceName = ifaceName,
                        hostAddress = host,
                        broadcastAddress = computeDirectedBroadcast(ipv4.address, prefix),
                        prefixLength = prefix,
                        gatewayAddress = gateway
                    )
                    val existing = merged[host]
                    if (existing == null || (existing.gatewayAddress == null && gateway != null)) {
                        merged[host] = next
                    }
                }
            }
        }
        // Append physical NetworkInterface entries (filtered strictly to private LANs) as fallback
        // for Wi-Fi hotspots where ConnectivityManager omits link addresses on older OEM builds.
        super.lanAddresses().forEach { entry ->
            merged.putIfAbsent(entry.hostAddress, entry)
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

    override fun directLanSocketFactory(): SocketFactory? {
        if (!isVpnActive()) return null
        return findPreferredLanNetwork()?.socketFactory
    }

    override fun bindUdpSocket(socket: DatagramSocket): Boolean {
        if (!isVpnActive()) return false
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
    override fun isNonBypassableVpn(): Boolean {
        val cm = connectivityManager ?: return false
        return runCatching {
            cm.allNetworks.any { network ->
                val caps = cm.getNetworkCapabilities(network) ?: return@any false
                if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return@any false
                val transportInfo = caps.transportInfo
                val isBypassable = transportInfo?.let { info ->
                    runCatching {
                        info.javaClass.getMethod("isBypassable").invoke(info) as? Boolean
                    }.getOrNull()
                }
                isBypassable == false
            }
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    private fun allLanCandidateNetworks(cm: ConnectivityManager): List<Network> =
        runCatching {
            val scored = mutableListOf<Pair<Int, Network>>()
            cm.allNetworks.forEach { network ->
                val caps = cm.getNetworkCapabilities(network) ?: return@forEach
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return@forEach
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return@forEach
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
