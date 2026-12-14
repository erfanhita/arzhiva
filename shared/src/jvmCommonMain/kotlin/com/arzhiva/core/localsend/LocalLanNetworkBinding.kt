package com.arzhiva.core.localsend

import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import javax.net.SocketFactory

data class LanInterfaceAddress(
    val interfaceName: String,
    val hostAddress: String,
    val broadcastAddress: String?,
    val prefixLength: Int,
    val gatewayAddress: String? = null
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

    /** Default IPv4 gateway addresses on active physical LAN interfaces (crucial on mobile hotspots). */
    fun gatewayAddresses(): List<String> =
        lanAddresses().mapNotNull { it.gatewayAddress }.distinct()

    /** Active local ARP/neighbor IPv4 addresses on physical LAN interfaces, if readable by the OS. */
    fun arpNeighborAddresses(): List<String> = emptyList()

    /**
     * Optional Android `Network.socketFactory` pinned to `TRANSPORT_WIFI` / `TRANSPORT_ETHERNET` so
     * private LAN sockets bypass non-lockdown VPN tunnels at the kernel level.
     */
    fun directLanSocketFactory(): SocketFactory? = null

    /** Binds a UDP discovery socket directly to the underlying physical Wi-Fi / Ethernet network. */
    fun bindUdpSocket(socket: DatagramSocket): Boolean = false

    /**
     * True when the active OS VPN enforces non-bypassable routing (`bypassable=false`), which can
     * drop inbound LAN replies on Android's `IngressToVpnAddressFiltering` even when UDP announces go out.
     */
    fun isNonBypassableVpn(): Boolean = false

    companion object {
        val Default: LocalLanNetworkBinding = JvmLocalLanNetworkBinding()

        fun isPrivateOrLinkLocalLanIp(host: String): Boolean {
            val addr = runCatching { InetAddress.getByName(host) }.getOrNull() as? Inet4Address
                ?: return false
            return addr.isSiteLocalAddress || addr.isLinkLocalAddress
        }

        /**
         * Generates peer candidate IPv4 addresses on local LAN `/24` (or narrower) subnets,
         * prioritizing known ARP neighbors, default gateways, and `.1` routers, excluding this
         * device's own IPs.
         */
        fun candidateSubnetHosts(
            lanAddresses: List<LanInterfaceAddress>,
            gatewayAddresses: List<String>,
            maxHosts: Int = 512,
            arpNeighbors: List<String> = emptyList()
        ): List<String> {
            if (lanAddresses.isEmpty()) return emptyList()
            val ownIps = lanAddresses.map { it.hostAddress }.toSet()
            val candidates = linkedSetOf<String>()

            for (neighbor in arpNeighbors) {
                if (neighbor.isNotBlank() &&
                    neighbor !in ownIps &&
                    isPrivateOrLinkLocalLanIp(neighbor) &&
                    candidates.size < maxHosts
                ) {
                    candidates.add(neighbor)
                }
            }
            for (gw in gatewayAddresses) {
                if (gw.isNotBlank() &&
                    gw !in ownIps &&
                    isPrivateOrLinkLocalLanIp(gw) &&
                    candidates.size < maxHosts
                ) {
                    candidates.add(gw)
                }
            }
            for (entry in lanAddresses) {
                val bytes = (runCatching { InetAddress.getByName(entry.hostAddress) }.getOrNull() as? Inet4Address)
                    ?.address ?: continue
                val selfIpInt = bytesToInt(bytes)
                val effectivePrefix = entry.prefixLength.coerceIn(24, 30)
                val mask = -1 shl (32 - effectivePrefix)
                val network = selfIpInt and mask
                val broadcast = network or mask.inv()
                val firstHost = intToIpString(network + 1)
                if (network + 1 < broadcast && firstHost !in ownIps && candidates.size < maxHosts) {
                    candidates.add(firstHost)
                }
                var host = network + 1
                while (host < broadcast && candidates.size < maxHosts) {
                    val ipStr = intToIpString(host)
                    if (ipStr !in ownIps) {
                        candidates.add(ipStr)
                    }
                    host++
                }
                if (candidates.size >= maxHosts) break
            }
            return candidates.toList()
        }

        private fun bytesToInt(bytes: ByteArray): Int =
            ((bytes[0].toInt() and 0xFF) shl 24) or
                ((bytes[1].toInt() and 0xFF) shl 16) or
                ((bytes[2].toInt() and 0xFF) shl 8) or
                (bytes[3].toInt() and 0xFF)

        private fun intToIpString(ip: Int): String =
            "${(ip ushr 24) and 0xFF}.${(ip ushr 16) and 0xFF}.${(ip ushr 8) and 0xFF}.${ip and 0xFF}"
    }
}
