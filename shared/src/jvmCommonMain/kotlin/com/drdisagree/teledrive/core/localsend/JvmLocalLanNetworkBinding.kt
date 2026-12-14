package com.drdisagree.teledrive.core.localsend

import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.NetworkInterface
import javax.net.SocketFactory

/**
 * Standard JVM / Desktop implementation inspecting [NetworkInterface] tables while filtering out
 * VPN/TUN adapters and Clash/proxy fake-IP ranges (`198.18.0.0/15`).
 */
open class JvmLocalLanNetworkBinding : LocalLanNetworkBinding {

    override fun lanAddresses(): List<LanInterfaceAddress> = runCatching {
        val result = linkedMapOf<String, LanInterfaceAddress>()
        NetworkInterface.getNetworkInterfaces()
            .toList()
            .filter { isPhysicalLanInterface(it) }
            .forEach { iface ->
                iface.interfaceAddresses.forEach { ifAddr ->
                    val ipv4 = ifAddr.address as? Inet4Address ?: return@forEach
                    val host = ipv4.hostAddress ?: return@forEach
                    if (ipv4.isLoopbackAddress || ipv4.isLinkLocalAddress || isFakeProxyIp(ipv4)) {
                        return@forEach
                    }
                    val broadcast = (ifAddr.broadcast as? Inet4Address)?.hostAddress
                        ?: computeDirectedBroadcast(ipv4.address, ifAddr.networkPrefixLength.toInt())
                    result.putIfAbsent(
                        host,
                        LanInterfaceAddress(
                            interfaceName = iface.name,
                            hostAddress = host,
                            broadcastAddress = broadcast,
                            prefixLength = ifAddr.networkPrefixLength.toInt().coerceIn(8, 30)
                        )
                    )
                }
            }
        result.values.toList()
    }.getOrDefault(emptyList())

    override fun isVpnActive(): Boolean = runCatching {
        NetworkInterface.getNetworkInterfaces()
            .toList()
            .any { iface ->
                iface.isUp && !iface.isLoopback &&
                    (isTunnelInterfaceName(iface.name) || isTunnelInterfaceName(iface.displayName))
            }
    }.getOrDefault(false)

    override fun directLanSocketFactory(): SocketFactory? = null

    override fun bindUdpSocket(socket: DatagramSocket): Boolean = false

    fun listMulticastLanInterfaces(): List<NetworkInterface> = runCatching {
        NetworkInterface.getNetworkInterfaces()
            .toList()
            .filter { iface ->
                isPhysicalLanInterface(iface) && iface.supportsMulticast()
            }
    }.getOrDefault(emptyList())

    protected fun isPhysicalLanInterface(iface: NetworkInterface): Boolean {
        if (!iface.isUp || iface.isLoopback || iface.isVirtual) return false
        if (isTunnelInterfaceName(iface.name) || isTunnelInterfaceName(iface.displayName)) return false
        return true
    }

    companion object {
        fun isTunnelInterfaceName(raw: String?): Boolean {
            val name = raw.orEmpty().lowercase()
            return name.startsWith("tun") ||
                name.startsWith("tap") ||
                name.startsWith("wg") ||
                name.startsWith("ppp") ||
                name.startsWith("utun") ||
                name.contains("tailscale") ||
                name.contains("wireguard") ||
                name.contains("v2ray") ||
                name.contains("xray") ||
                name.contains("clash") ||
                name.contains("mihomo") ||
                name.contains("sing-box") ||
                name.contains("nekoray") ||
                name.contains("nekobox") ||
                name.contains("hiddify") ||
                name.contains("mullvad") ||
                name.contains("proton")
        }

        private fun isFakeProxyIp(addr: Inet4Address): Boolean {
            val b = addr.address
            val first = b[0].toInt() and 0xFF
            val second = b[1].toInt() and 0xFF
            // Clash / Sing-box Fake-IP default range: 198.18.0.0/15
            return first == 198 && (second == 18 || second == 19)
        }

        fun computeDirectedBroadcast(addrBytes: ByteArray, prefixLen: Int): String? {
            if (addrBytes.size != 4) return null
            val clamped = prefixLen.coerceIn(8, 30)
            val ipInt = ((addrBytes[0].toInt() and 0xFF) shl 24) or
                ((addrBytes[1].toInt() and 0xFF) shl 16) or
                ((addrBytes[2].toInt() and 0xFF) shl 8) or
                (addrBytes[3].toInt() and 0xFF)
            val mask = if (clamped == 0) 0 else (-1 shl (32 - clamped))
            val broadcast = ipInt or mask.inv()
            return "${(broadcast ushr 24) and 0xFF}.${(broadcast ushr 16) and 0xFF}.${(broadcast ushr 8) and 0xFF}.${broadcast and 0xFF}"
        }
    }
}
