package com.arzhiva.core.localsend

import java.io.File
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.NetworkInterface
import javax.net.SocketFactory

/**
 * Standard JVM / Desktop implementation inspecting [NetworkInterface] tables while filtering out
 * VPN/TUN adapters and Clash/proxy fake-IP ranges (`198.18.0.0/15`), plus reading Linux default
 * LAN gateway entries so hotspot peers (e.g. Android AP gateways) are discovered immediately.
 */
open class JvmLocalLanNetworkBinding : LocalLanNetworkBinding {

    override fun lanAddresses(): List<LanInterfaceAddress> = runCatching {
        val gatewaysByIface = readLinuxDefaultGatewaysByInterface()
        val result = linkedMapOf<String, LanInterfaceAddress>()
        NetworkInterface.getNetworkInterfaces()
            .toList()
            .filter { isPhysicalLanInterface(it) }
            .forEach { iface ->
                val gateway = gatewaysByIface[iface.name]
                iface.interfaceAddresses.forEach { ifAddr ->
                    val ipv4 = ifAddr.address as? Inet4Address ?: return@forEach
                    val host = ipv4.hostAddress ?: return@forEach
                    if (ipv4.isLoopbackAddress ||
                        ipv4.isLinkLocalAddress ||
                        isFakeProxyIp(ipv4) ||
                        !LocalLanNetworkBinding.isPrivateOrLinkLocalLanIp(host)
                    ) {
                        return@forEach
                    }
                    val prefix = ifAddr.networkPrefixLength.toInt().coerceIn(8, 30)
                    val broadcast = (ifAddr.broadcast as? Inet4Address)?.hostAddress
                        ?: computeDirectedBroadcast(ipv4.address, prefix)
                    result.putIfAbsent(
                        host,
                        LanInterfaceAddress(
                            interfaceName = iface.name,
                            hostAddress = host,
                            broadcastAddress = broadcast,
                            prefixLength = prefix,
                            gatewayAddress = gateway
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

    override fun arpNeighborAddresses(): List<String> = readLinuxArpNeighbors()

    protected fun isPhysicalLanInterface(iface: NetworkInterface): Boolean {
        if (!iface.isUp || iface.isLoopback || iface.isVirtual) return false
        if (isNonLanInterfaceName(iface.name) || isNonLanInterfaceName(iface.displayName)) return false
        return true
    }

    private fun readLinuxArpNeighbors(): List<String> = runCatching {
        val arpFile = File("/proc/net/arp")
        if (!arpFile.isFile || !arpFile.canRead()) return emptyList()
        arpFile.readLines()
            .drop(1)
            .mapNotNull { line ->
                val cols = line.trim().split(Regex("\\s+"))
                if (cols.size < 6) return@mapNotNull null
                val ip = cols[0]
                val flags = cols[2]
                val mac = cols[3]
                val dev = cols[5]
                if (flags == "0x0" || mac == "00:00:00:00:00:00") return@mapNotNull null
                if (isNonLanInterfaceName(dev)) return@mapNotNull null
                if (!LocalLanNetworkBinding.isPrivateOrLinkLocalLanIp(ip)) return@mapNotNull null
                ip
            }
            .distinct()
    }.getOrDefault(emptyList())

    private fun readLinuxDefaultGatewaysByInterface(): Map<String, String> = runCatching {
        val routeFile = File("/proc/net/route")
        if (!routeFile.isFile || !routeFile.canRead()) return emptyMap()
        val gateways = linkedMapOf<String, String>()
        routeFile.readLines().drop(1).forEach { line ->
            val cols = line.trim().split(Regex("\\s+"))
            if (cols.size < 3) return@forEach
            val ifaceName = cols[0]
            val destinationHex = cols[1]
            val gatewayHex = cols[2]
            if (isNonLanInterfaceName(ifaceName)) return@forEach
            if (destinationHex != "00000000" || gatewayHex == "00000000") return@forEach
            val gwIp = parseLittleEndianHexIpv4(gatewayHex) ?: return@forEach
            if (!LocalLanNetworkBinding.isPrivateOrLinkLocalLanIp(gwIp)) return@forEach
            gateways.putIfAbsent(ifaceName, gwIp)
        }
        gateways
    }.getOrDefault(emptyMap())

    companion object {
        internal fun parseLittleEndianHexIpv4(hex: String): String? {
            if (hex.length != 8) return null
            val value = hex.toLongOrNull(16) ?: return null
            val b0 = (value and 0xFF).toInt()
            val b1 = ((value ushr 8) and 0xFF).toInt()
            val b2 = ((value ushr 16) and 0xFF).toInt()
            val b3 = ((value ushr 24) and 0xFF).toInt()
            return "$b0.$b1.$b2.$b3"
        }

        fun isNonLanInterfaceName(raw: String?): Boolean {
            if (isTunnelInterfaceName(raw)) return true
            val name = raw.orEmpty().lowercase()
            return name == "lo" ||
                name.startsWith("rmnet") ||
                name.startsWith("r_rmnet") ||
                name.startsWith("v4-rmnet") ||
                name.startsWith("ccmni") ||
                name.startsWith("pdp") ||
                name.startsWith("wwan") ||
                name.startsWith("qmi") ||
                name.startsWith("clat") ||
                name.startsWith("dummy") ||
                name.startsWith("ipsec") ||
                name.startsWith("sit") ||
                name.startsWith("ip6tnl") ||
                name.startsWith("docker") ||
                name.startsWith("virbr") ||
                name.startsWith("veth") ||
                name.startsWith("br-")
        }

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
