package com.drdisagree.teledrive.core.localsend

import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.domain.localsend.LocalSendPeer
import java.net.DatagramPacket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Multi-path LAN discovery engine for LocalSend Protocol v2:
 * 1) UDP Multicast (`224.0.0.167:53317`) bound explicitly per non-VPN LAN interface (`IP_MULTICAST_IF`)
 *    and pinned to the underlying Wi-Fi/Ethernet [android.net.Network] on Android.
 * 2) Directed subnet UDP broadcast (e.g. `192.168.1.255:53317`) for networks/VPNs that drop multicast.
 * 3) Candidate `/24` unicast host generation for fast TCP fallback sweeping when UDP discovery is filtered.
 */
class LocalSendDiscovery(
    private val multicastLock: MulticastLockController,
    private val lanBinding: LocalLanNetworkBinding = LocalLanNetworkBinding.Default
) {

    data class AnnounceResult(
        val sentPackets: Int,
        val blockedByPolicyOrRoute: Boolean
    )

    private val json = Json { ignoreUnknownKeys = true }
    private val running = AtomicBoolean(false)
    private var listenerThread: Thread? = null
    private var socket: MulticastSocket? = null

    fun detectLanAddresses(): List<String> =
        lanBinding.lanAddresses().map { it.hostAddress }.distinct()

    fun lanInterfaceAddresses(): List<LanInterfaceAddress> =
        lanBinding.lanAddresses()

    fun isVpnActive(): Boolean = lanBinding.isVpnActive()

    /**
     * Generates peer candidate IPv4 addresses on local LAN `/24` (or narrower) subnets, excluding
     * this device's own IPs and capped cleanly for sub-2-second parallel probing.
     */
    fun candidateSubnetHosts(maxHosts: Int = 512): List<String> {
        val addrs = lanBinding.lanAddresses()
        if (addrs.isEmpty()) return emptyList()
        val ownIps = addrs.map { it.hostAddress }.toSet()
        val candidates = linkedSetOf<String>()

        for (entry in addrs) {
            val bytes = (runCatching { InetAddress.getByName(entry.hostAddress) }.getOrNull() as? Inet4Address)
                ?.address ?: continue
            val selfIpInt = bytesToInt(bytes)
            // Clamp prefix to at least /24 so /16 enterprise/carrier LANs don't scan 65k hosts.
            val effectivePrefix = entry.prefixLength.coerceIn(24, 30)
            val mask = -1 shl (32 - effectivePrefix)
            val network = selfIpInt and mask
            val broadcast = network or mask.inv()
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

    fun startListening(
        selfInfoProvider: () -> LocalSendDeviceInfoDto,
        onPeerDiscovered: (LocalSendPeer) -> Unit
    ) {
        if (!running.compareAndSet(false, true)) return
        multicastLock.acquire()
        val group = InetAddress.getByName(MULTICAST_GROUP)
        val ms = runCatching {
            MulticastSocket(null).apply {
                reuseAddress = true
                broadcast = true
                soTimeout = 1_200
                bind(InetSocketAddress(MULTICAST_PORT))
                lanBinding.bindUdpSocket(this)
                joinGroupOnLanInterfaces(this, group)
            }
        }.getOrNull()
        if (ms == null) {
            SafeLog.w(TAG, "Failed to bind LocalSend multicast socket on port $MULTICAST_PORT")
            running.set(false)
            multicastLock.release()
            return
        }
        socket = ms
        listenerThread = Thread({
            val buf = ByteArray(8192)
            while (running.get()) {
                val packet = DatagramPacket(buf, buf.size)
                try {
                    ms.receive(packet)
                    val senderIp = packet.address?.hostAddress ?: continue
                    val raw = String(packet.data, 0, packet.length, StandardCharsets.UTF_8)
                    val dto = runCatching { json.decodeFromString<LocalSendDeviceInfoDto>(raw) }.getOrNull()
                        ?: continue
                    val self = selfInfoProvider()
                    if (dto.fingerprint == self.fingerprint) continue
                    onPeerDiscovered(dto.toPeer(senderIp))
                    if (dto.announce == true) {
                        sendUdpReply(senderIp, self.copy(announce = false))
                    }
                } catch (_: SocketTimeoutException) {
                    // Normal poll cycle
                } catch (_: Throwable) {
                    if (!running.get()) break
                }
            }
        }, "arzhiva-localsend-udp").apply {
            isDaemon = true
            start()
        }
    }

    fun stopListening() {
        if (!running.compareAndSet(true, false)) return
        runCatching { socket?.close() }
        socket = null
        listenerThread?.interrupt()
        listenerThread = null
        multicastLock.release()
    }

    suspend fun announce(selfInfo: LocalSendDeviceInfoDto): AnnounceResult = withContext(Dispatchers.IO) {
        sendMulticastAndBroadcastAnnouncement(selfInfo.copy(announce = true))
    }

    private fun sendUdpReply(targetIp: String, replyInfo: LocalSendDeviceInfoDto) {
        // Send both direct unicast reply to requester and LAN multicast/broadcast reply.
        runCatching {
            val payload = json.encodeToString(replyInfo).toByteArray(StandardCharsets.UTF_8)
            val destAddr = InetAddress.getByName(targetIp)
            val packet = DatagramPacket(payload, payload.size, destAddr, MULTICAST_PORT)
            MulticastSocket().use { s ->
                lanBinding.bindUdpSocket(s)
                s.send(packet)
            }
        }
        sendMulticastAndBroadcastAnnouncement(replyInfo)
    }

    private fun sendMulticastAndBroadcastAnnouncement(info: LocalSendDeviceInfoDto): AnnounceResult {
        val payload = runCatching {
            json.encodeToString(info).toByteArray(StandardCharsets.UTF_8)
        }.getOrElse { return AnnounceResult(0, false) }

        val group = InetAddress.getByName(MULTICAST_GROUP)
        var sentCount = 0
        var sawBlockedError = false

        val lanIfaces = listMulticastLanInterfaces()
        for (iface in lanIfaces) {
            runCatching {
                MulticastSocket().use { sender ->
                    sender.broadcast = true
                    sender.timeToLive = 4
                    lanBinding.bindUdpSocket(sender)
                    runCatching { sender.networkInterface = iface }
                    sender.send(DatagramPacket(payload, payload.size, group, MULTICAST_PORT))
                    sentCount++

                    iface.interfaceAddresses
                        .mapNotNull { it.broadcast as? Inet4Address }
                        .distinctBy { it.hostAddress }
                        .forEach { bcast ->
                            runCatching {
                                sender.send(DatagramPacket(payload, payload.size, bcast, MULTICAST_PORT))
                                sentCount++
                            }
                        }
                }
            }.onFailure { err ->
                if (isSocketBlockedError(err)) sawBlockedError = true
            }
        }

        // Also send direct subnet broadcasts for Wi-Fi networks Android only exposes via LinkProperties
        // (e.g. when NetworkInterface multicast flag differs across hotspot/Wi-Fi adapters).
        val directedBroadcasts = lanBinding.lanAddresses()
            .mapNotNull { it.broadcastAddress }
            .distinct()
        if (directedBroadcasts.isNotEmpty()) {
            runCatching {
                MulticastSocket().use { sender ->
                    sender.broadcast = true
                    lanBinding.bindUdpSocket(sender)
                    for (bcastIp in directedBroadcasts) {
                        runCatching {
                            val bcastAddr = InetAddress.getByName(bcastIp)
                            sender.send(DatagramPacket(payload, payload.size, bcastAddr, MULTICAST_PORT))
                            sentCount++
                        }.onFailure { err ->
                            if (isSocketBlockedError(err)) sawBlockedError = true
                        }
                    }
                }
            }.onFailure { err ->
                if (isSocketBlockedError(err)) sawBlockedError = true
            }
        }

        if (sentCount == 0) {
            val activeSocket = socket
            if (activeSocket != null && !activeSocket.isClosed) {
                runCatching {
                    activeSocket.send(DatagramPacket(payload, payload.size, group, MULTICAST_PORT))
                    sentCount++
                }.onFailure { err ->
                    if (isSocketBlockedError(err)) sawBlockedError = true
                }
            } else {
                runCatching {
                    MulticastSocket().use { temp ->
                        temp.broadcast = true
                        temp.timeToLive = 4
                        lanBinding.bindUdpSocket(temp)
                        temp.send(DatagramPacket(payload, payload.size, group, MULTICAST_PORT))
                        sentCount++
                    }
                }.onFailure { err ->
                    if (isSocketBlockedError(err)) sawBlockedError = true
                }
            }
        }

        return AnnounceResult(
            sentPackets = sentCount,
            blockedByPolicyOrRoute = sawBlockedError && sentCount == 0
        )
    }

    private fun joinGroupOnLanInterfaces(ms: MulticastSocket, group: InetAddress) {
        var joinedAny = false
        val groupAddr = InetSocketAddress(group, MULTICAST_PORT)
        listMulticastLanInterfaces().forEach { iface ->
            runCatching {
                ms.joinGroup(groupAddr, iface)
                joinedAny = true
            }
        }
        if (!joinedAny) {
            @Suppress("DEPRECATION")
            runCatching { ms.joinGroup(group) }
        }
    }

    private fun listMulticastLanInterfaces(): List<NetworkInterface> = runCatching {
        NetworkInterface.getNetworkInterfaces()
            .toList()
            .filter {
                it.isUp &&
                    !it.isLoopback &&
                    !it.isVirtual &&
                    it.supportsMulticast() &&
                    !JvmLocalLanNetworkBinding.isTunnelInterfaceName(it.name) &&
                    !JvmLocalLanNetworkBinding.isTunnelInterfaceName(it.displayName)
            }
    }.getOrDefault(emptyList())

    private fun isSocketBlockedError(t: Throwable): Boolean {
        val msg = t.message.orEmpty().lowercase()
        return t is SecurityException ||
            msg.contains("eperm") ||
            msg.contains("operation not permitted") ||
            msg.contains("permission denied") ||
            msg.contains("network is unreachable")
    }

    private fun bytesToInt(bytes: ByteArray): Int =
        ((bytes[0].toInt() and 0xFF) shl 24) or
            ((bytes[1].toInt() and 0xFF) shl 16) or
            ((bytes[2].toInt() and 0xFF) shl 8) or
            (bytes[3].toInt() and 0xFF)

    private fun intToIpString(ip: Int): String =
        "${(ip ushr 24) and 0xFF}.${(ip ushr 16) and 0xFF}.${(ip ushr 8) and 0xFF}.${ip and 0xFF}"

    companion object {
        const val MULTICAST_GROUP = "224.0.0.167"
        const val MULTICAST_PORT = 53317
        private const val TAG = "LocalSendDiscovery"
    }
}
