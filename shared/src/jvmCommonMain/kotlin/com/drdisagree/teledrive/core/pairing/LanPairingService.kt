package com.drdisagree.teledrive.core.pairing

import com.drdisagree.teledrive.domain.pairing.DiscoveredPairingHost
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.ConnectException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.NoRouteToHostException
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Pure-JVM encrypted LAN pairing host & client running over standard sockets so Android and
 * Desktop share the exact same pairing flow with zero backend servers.
 */
class LanPairingService {

    private val random = SecureRandom()
    private val json = Json { ignoreUnknownKeys = true }

    private var activeHandle: HostHandle? = null

    data class HostHandle(
        val pin: String,
        val tcpPort: Int,
        val addresses: List<String>,
        val vpnActive: Boolean,
        val expiresAtEpochMs: Long,
        val stop: () -> Unit
    )

    @Serializable
    private data class PairRequest(
        val pin: String,
        val clientDevice: String = "ARZHIVA"
    )

    @Serializable
    private data class PairResponse(
        val ok: Boolean,
        val token: String? = null,
        val error: String? = null,
        val lockedOut: Boolean = false
    )

    fun generatePin(): String = "%06d".format(random.nextInt(900_000) + 100_000)

    @Synchronized
    fun startHost(
        deviceName: String,
        pin: String,
        encryptedToken: String,
        ttlMs: Long = DEFAULT_TTL_MS,
        bindPort: Int? = null,
        onPaired: (clientDevice: String) -> Unit = {},
        onExpiredOrLocked: (reason: String) -> Unit = {}
    ): HostHandle {
        stopHost()
        val server = openServerSocket(bindPort)
        server.soTimeout = 1_500
        val running = AtomicBoolean(true)
        val wrongAttempts = AtomicInteger(0)
        val expiresAt = System.currentTimeMillis() + ttlMs
        val localIps = detectLanAddresses()
        val vpnActive = isVpnActive()
        val udpSocket = runCatching {
            DatagramSocket(null).apply {
                reuseAddress = true
                soTimeout = 1_000
                bind(InetSocketAddress(DISCOVERY_UDP_PORT))
            }
        }.getOrNull()

        val stopAll: () -> Unit = {
            if (running.compareAndSet(true, false)) {
                runCatching { server.close() }
                runCatching { udpSocket?.close() }
            }
        }

        val tcpThread = Thread({
            while (running.get()) {
                if (System.currentTimeMillis() > expiresAt) {
                    stopAll()
                    onExpiredOrLocked("Pairing code expired. Generate a fresh code to continue.")
                    break
                }
                val client = runCatching { server.accept() }.getOrNull() ?: continue
                handleTcpClient(
                    socket = client,
                    expectedPin = pin,
                    encryptedToken = encryptedToken,
                    wrongAttempts = wrongAttempts,
                    onPaired = onPaired,
                    onLockedOut = {
                        stopAll()
                        onExpiredOrLocked("Too many wrong PIN attempts. Session locked.")
                    }
                )
            }
        }, "arzhiva-pair-tcp").apply { isDaemon = true; start() }

        val udpThread = if (udpSocket != null) {
            Thread({
                val buf = ByteArray(256)
                while (running.get() && System.currentTimeMillis() <= expiresAt) {
                    val packet = DatagramPacket(buf, buf.size)
                    val ok = runCatching { udpSocket.receive(packet); true }.getOrDefault(false)
                    if (!ok) continue
                    val msg = String(packet.data, 0, packet.length, StandardCharsets.UTF_8).trim()
                    if (msg == DISCOVER_PROBE) {
                        val safeName = deviceName.replace("|", " ").take(48)
                        val reply = "$DISCOVER_REPLY|${server.localPort}|$safeName"
                            .toByteArray(StandardCharsets.UTF_8)
                        runCatching {
                            udpSocket.send(
                                DatagramPacket(reply, reply.size, packet.address, packet.port)
                            )
                        }
                    }
                }
            }, "arzhiva-pair-udp").apply { isDaemon = true; start() }
        } else null

        val handle = HostHandle(
            pin = pin,
            tcpPort = server.localPort,
            addresses = localIps,
            vpnActive = vpnActive,
            expiresAtEpochMs = expiresAt,
            stop = {
                stopAll()
                runCatching { tcpThread.interrupt() }
                runCatching { udpThread?.interrupt() }
            }
        )
        activeHandle = handle
        return handle
    }

    private fun openServerSocket(requestedPort: Int?): ServerSocket {
        if (requestedPort != null) return ServerSocket(requestedPort)
        return runCatching { ServerSocket(PREFERRED_PAIR_TCP_PORT) }
            .getOrElse { ServerSocket(0) }
    }

    @Synchronized
    fun stopHost() {
        activeHandle?.stop?.invoke()
        activeHandle = null
    }

    private fun handleTcpClient(
        socket: Socket,
        expectedPin: String,
        encryptedToken: String,
        wrongAttempts: AtomicInteger,
        onPaired: (String) -> Unit,
        onLockedOut: () -> Unit
    ) {
        socket.use { conn ->
            conn.soTimeout = SOCKET_IO_TIMEOUT_MS
            val reader = BufferedReader(InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))
            val writer = OutputStreamWriter(conn.getOutputStream(), StandardCharsets.UTF_8)
            val line = runCatching { reader.readLine() }.getOrNull().orEmpty()
            val req = runCatching { json.decodeFromString(PairRequest.serializer(), line) }.getOrNull()
            val response = when {
                req == null -> PairResponse(ok = false, error = "Invalid pairing request")
                constantTimeEquals(req.pin.trim(), expectedPin) -> {
                    onPaired(req.clientDevice)
                    PairResponse(ok = true, token = encryptedToken)
                }
                else -> {
                    val attempts = wrongAttempts.incrementAndGet()
                    if (attempts >= MAX_WRONG_PIN_ATTEMPTS) {
                        onLockedOut()
                        PairResponse(
                            ok = false,
                            error = "Too many wrong PIN attempts",
                            lockedOut = true
                        )
                    } else {
                        PairResponse(
                            ok = false,
                            error = "Incorrect 6-digit PIN (${MAX_WRONG_PIN_ATTEMPTS - attempts} tries left)"
                        )
                    }
                }
            }
            writer.write(json.encodeToString(PairResponse.serializer(), response) + "\n")
            writer.flush()
        }
    }

    suspend fun discoverHosts(timeoutMs: Long = 2_200L): List<DiscoveredPairingHost> = withContext(Dispatchers.IO) {
        val found = LinkedHashMap<String, DiscoveredPairingHost>()
        runCatching {
            DatagramSocket().use { socket ->
                socket.broadcast = true
                socket.soTimeout = 300
                val payload = DISCOVER_PROBE.toByteArray(StandardCharsets.UTF_8)
                val targets = buildBroadcastTargets()
                val start = System.currentTimeMillis()
                val deadline = start + timeoutMs
                var nextProbeAt = start
                val buffer = ByteArray(512)
                while (System.currentTimeMillis() < deadline) {
                    val now = System.currentTimeMillis()
                    if (now >= nextProbeAt) {
                        targets.forEach { target ->
                            runCatching {
                                socket.send(DatagramPacket(payload, payload.size, target, DISCOVERY_UDP_PORT))
                            }
                        }
                        nextProbeAt = now + 350L
                    }
                    val packet = DatagramPacket(buffer, buffer.size)
                    val got = runCatching { socket.receive(packet); true }.getOrDefault(false)
                    if (!got) continue
                    val text = String(packet.data, 0, packet.length, StandardCharsets.UTF_8).trim()
                    if (!text.startsWith("$DISCOVER_REPLY|")) continue
                    val parts = text.split("|", limit = 3)
                    val port = parts.getOrNull(1)?.toIntOrNull() ?: continue
                    val name = parts.getOrNull(2)?.takeIf { it.isNotBlank() } ?: "ARZHIVA"
                    val ip = packet.address.hostAddress ?: continue
                    found["$ip:$port"] = DiscoveredPairingHost(
                        deviceName = name,
                        address = ip,
                        port = port
                    )
                }
            }
        }
        found.values.toList()
    }

    suspend fun fetchTokenFromHost(
        address: String,
        port: Int,
        pin: String,
        clientDeviceName: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanAddress = address.trim()
        if (cleanAddress.isEmpty() || port !in 1..65535) {
            return@withContext Result.failure(
                IllegalArgumentException("Enter a valid IP:Port (for example 192.168.1.10:$PREFERRED_PAIR_TCP_PORT).")
            )
        }
        runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(cleanAddress, port), SOCKET_CONNECT_TIMEOUT_MS)
                socket.soTimeout = SOCKET_IO_TIMEOUT_MS
                val writer = OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8)
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))
                val req = json.encodeToString(
                    PairRequest.serializer(),
                    PairRequest(pin = pin.trim(), clientDevice = clientDeviceName)
                )
                writer.write(req + "\n")
                writer.flush()
                val rawResp = reader.readLine()
                    ?: throw IllegalStateException("Host closed connection without response")
                val resp = json.decodeFromString(PairResponse.serializer(), rawResp)
                if (!resp.ok || resp.token.isNullOrBlank()) {
                    throw IllegalStateException(resp.error ?: "Pairing rejected")
                }
                resp.token
            }
        }.recoverCatching { err ->
            val friendly = when (err) {
                is SocketTimeoutException ->
                    "Timed out connecting to $cleanAddress:$port. Make sure both devices are on the same Wi-Fi without VPN or firewall blocking, or use Scan QR."
                is ConnectException ->
                    "Connection refused by $cleanAddress:$port. Keep 'Sync Phone / PC' open on the other device, or use Scan QR."
                is NoRouteToHostException ->
                    "Cannot reach $cleanAddress:$port. Turn off VPN on both devices or use Scan QR."
                is UnknownHostException ->
                    "Invalid IP address '$cleanAddress'."
                else -> err.message ?: "Could not connect to $cleanAddress:$port"
            }
            throw IllegalStateException(friendly, err)
        }
    }

    private fun buildBroadcastTargets(): List<InetAddress> {
        val list = linkedSetOf<InetAddress>()
        runCatching { list += InetAddress.getByName("255.255.255.255") }
        runCatching { list += InetAddress.getByName("127.0.0.1") }
        runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces()
            while (ifaces.hasMoreElements()) {
                val iface = ifaces.nextElement()
                if (!iface.isUp || iface.isLoopback || isVirtualOrVpn(iface)) continue
                iface.interfaceAddresses.forEach { addr ->
                    addr.broadcast?.let { list += it }
                }
            }
        }
        return list.toList()
    }

    fun detectLanAddresses(): List<String> = runCatching {
        val ranked = mutableListOf<Pair<Int, String>>()
        val ifaces = NetworkInterface.getNetworkInterfaces()
        while (ifaces.hasMoreElements()) {
            val iface = ifaces.nextElement()
            if (!iface.isUp || iface.isLoopback || isVirtualOrVpn(iface)) continue
            val ifaceName = iface.name.lowercase()
            val enumAddrs = iface.inetAddresses
            while (enumAddrs.hasMoreElements()) {
                val addr = enumAddrs.nextElement()
                if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                    val host = addr.hostAddress ?: continue
                    val score = when {
                        (ifaceName.startsWith("wl") || ifaceName.startsWith("wi")) &&
                            host.startsWith("192.168.") -> 0
                        host.startsWith("192.168.") -> 1
                        host.startsWith("10.") -> 2
                        addr.isSiteLocalAddress -> 3
                        else -> 4
                    }
                    ranked += score to host
                }
            }
        }
        ranked.sortedBy { it.first }.map { it.second }.distinct()
    }.getOrDefault(emptyList())

    fun isVpnActive(): Boolean = runCatching {
        val ifaces = NetworkInterface.getNetworkInterfaces()
        while (ifaces.hasMoreElements()) {
            val iface = ifaces.nextElement()
            if (!iface.isUp || iface.isLoopback) continue
            val lower = "${iface.name} ${iface.displayName}".lowercase()
            if (iface.isPointToPoint || VPN_INTERFACE_PREFIXES.any { prefix ->
                    iface.name.lowercase().startsWith(prefix) || lower.contains(prefix)
                }
            ) {
                return@runCatching true
            }
        }
        false
    }.getOrDefault(false)

    private fun isVirtualOrVpn(iface: NetworkInterface): Boolean {
        if (iface.isPointToPoint || iface.isVirtual) return true
        val name = iface.name.lowercase()
        val display = iface.displayName.lowercase()
        return VIRTUAL_OR_VPN_PREFIXES.any { prefix ->
            name.startsWith(prefix) || display.contains(prefix)
        }
    }

    private fun constantTimeEquals(a: String, b: String): Boolean =
        MessageDigest.isEqual(
            a.toByteArray(StandardCharsets.UTF_8),
            b.toByteArray(StandardCharsets.UTF_8)
        )

    companion object {
        const val DISCOVERY_UDP_PORT = 45821
        const val PREFERRED_PAIR_TCP_PORT = 45822
        private const val DISCOVER_PROBE = "NV-DISCOVER-V1"
        private const val DISCOVER_REPLY = "NV-HOST-V1"
        private const val DEFAULT_TTL_MS = 180_000L
        private const val MAX_WRONG_PIN_ATTEMPTS = 5
        private const val SOCKET_CONNECT_TIMEOUT_MS = 4_000
        private const val SOCKET_IO_TIMEOUT_MS = 6_000

        private val VPN_INTERFACE_PREFIXES = listOf(
            "tun", "tap", "wg", "utun", "tailscale", "ppp", "zerotier", "nebula"
        )
        private val VIRTUAL_OR_VPN_PREFIXES = VPN_INTERFACE_PREFIXES + listOf(
            "docker", "veth", "br-", "virbr", "vmnet", "vboxnet", "dummy", "rmnet"
        )
    }
}
