package com.drdisagree.teledrive.core.localsend

import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import javax.net.SocketFactory

data class LanInterfaceAddress(
    val interfaceName: String,
    val hostAddress: String,
    val broadcastAddress: String?,
    val prefixLength: Int
)

/**
 * Platform abstraction for routing Send Nearby UDP discovery and TCP HTTP transfers directly over
 * physical Wi-Fi / Ethernet interfaces even when a VPN tunnel is active.
 */
interface LocalLanNetworkBinding {

    /** Active physical LAN IPv4 addresses (excluding loopback, link-local, and VPN tunnel adapters). */
    fun lanAddresses(): List<LanInterfaceAddress>

    /** True when a system VPN / tunnel network or virtual VPN interface is active. */
    fun isVpnActive(): Boolean

    /**
     * Optional Android `Network.socketFactory` pinned to `TRANSPORT_WIFI` / `TRANSPORT_ETHERNET` so
     * private LAN sockets bypass non-lockdown VPN tunnels at the kernel level.
     */
    fun directLanSocketFactory(): SocketFactory? = null

    /** Binds a UDP discovery socket directly to the underlying physical Wi-Fi / Ethernet network. */
    fun bindUdpSocket(socket: DatagramSocket): Boolean = false

    companion object {
        val Default: LocalLanNetworkBinding = JvmLocalLanNetworkBinding()

        fun isPrivateOrLinkLocalLanIp(host: String): Boolean {
            val addr = runCatching { InetAddress.getByName(host) }.getOrNull() as? Inet4Address
                ?: return false
            return addr.isSiteLocalAddress || addr.isLinkLocalAddress
        }
    }
}
