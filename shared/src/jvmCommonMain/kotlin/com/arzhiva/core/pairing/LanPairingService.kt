package com.arzhiva.core.pairing

import com.arzhiva.core.localsend.JvmLocalLanNetworkBinding
import com.arzhiva.core.localsend.LocalLanNetworkBinding
import com.arzhiva.domain.pairing.DiscoveredPairingHost
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.ConnectException
import java.net.DatagramPacket
import java.net.DatagramSocket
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
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Pure-JVM encrypted LAN pairing host, receiver, and client running over standard sockets so Android
 * and Desktop pair seamlessly with zero backend servers — supporting both Host-pull and Reverse-Push
 * (so a camera-less Desktop can show a QR code scanned by Phone even through strict Phone VPNs).
 */
class LanPairingService(
    private val lanBinding: LocalLanNetworkBinding = LocalLanNetworkBinding.Default
) {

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
        val pin: String = "",
        val clientDevice: String = "ARZHIVA",
        val probe: Boolean = false,
        val pushToken: String? = null
    )

    @Serializable
    private data class PairResponse(
        val ok: Boolean,
        val token: String? = null,
        val error: String? = null,
        val lockedOut: Boolean = false,
        val deviceName: String? = null,
        val tcpPort: Int? = null,
        val role: String? = null
    )

    fun generatePin(): String = String.format(java.util.Locale.ROOT, "%06d", random.nextInt(900_000) + 100_000)

    @Synchronized
    fun startHost(
        deviceName: String,
        pin: String,
        encryptedToken: String,
        ttlMs: Long = DEFAULT_TTL_MS,
        bindPort: Int? = null,
        onPaired: (clientDevice: String) -> Unit = {},
        onExpiredOrLocked: (reason: String) -> Unit = {}
    ): HostHandle = startSessionSocket(
        deviceName = deviceName,
        pin = pin,
        roleTag = ROLE_HOST,
        ttlMs = ttlMs,
        bindPort = bindPort,
        onExpiredOrLocked = onExpiredOrLocked
    ) { req, expectedPin, wrongAttempts, lockNow ->
        when {
            req.probe -> PairResponse(
                ok = true,
                deviceName = deviceName,
                tcpPort = activeHandle?.tcpPort,
                role = ROLE_HOST
            )
            constantTimeEquals(DevicePairingCodec.normalizePin(req.pin), expectedPin) -> {
                onPaired(req.clientDevice)
                PairResponse(ok = true, token = encryptedToken, deviceName = deviceName)
            }
            else -> handleWrongPin(wrongAttempts, lockNow)
        }
    }

    @Synchronized
    fun startReceiver(
        deviceName: String,
        pin: String,
        ttlMs: Long = DEFAULT_TTL_MS,
        bindPort: Int? = null,
        onTokenReceived: (token: String, senderDevice: String) -> Boolean,
        onExpiredOrLocked: (reason: String) -> Unit = {}
    ): HostHandle = startSessionSocket(
        deviceName = deviceName,
        pin = pin,
        roleTag = ROLE_RECEIVER,
        ttlMs = ttlMs,
        bindPort = bindPort,
        onExpiredOrLocked = onExpiredOrLocked
    ) { req, expectedPin, wrongAttempts, lockNow ->
        when {
            req.probe -> PairResponse(
                ok = true,
                deviceName = deviceName,
                tcpPort = activeHandle?.tcpPort,
                role = ROLE_RECEIVER
            )
            !req.pushToken.isNullOrBlank() -> {
                if (constantTimeEquals(DevicePairingCodec.normalizePin(req.pin), expectedPin)) {
                    val accepted = runCatching { onTokenReceived(req.pushToken, req.clientDevice) }
                        .getOrDefault(false)
                    if (accepted) {
                        PairResponse(ok = true, token = "ACK", deviceName = deviceName)
                    } else {
                        PairResponse(ok = false, error = "Could not verify encrypted sync payload.")
                    }
                } else {
                    handleWrongPin(wrongAttempts, lockNow)
                }
            }
            else -> PairResponse(ok = false, error = "Waiting for pairing payload from another device.")
        }
    }

    private fun handleWrongPin(wrongAttempts: AtomicInteger, lockNow: () -> Unit): PairResponse {
        val attempts = wrongAttempts.incrementAndGet()
        return if (attempts >= MAX_WRONG_PIN_ATTEMPTS) {
            lockNow()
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

    private fun startSessionSocket(
        deviceName: String,
        pin: String,
        roleTag: String,
        ttlMs: Long,
        bindPort: Int?,
        onExpiredOrLocked: (reason: String) -> Unit,
        requestHandler: (
            req: PairRequest,
            expectedPin: String,
            wrongAttempts: AtomicInteger,
            lockNow: () -> Unit
        ) -> PairResponse
    ): HostHandle {
        stopHost()
        val server = openServerSocket(bindPort)
        server.soTimeout = 1_500
        val running = AtomicBoolean(true)
        val wrongAttempts = AtomicInteger(0)
        val expiresAt = System.currentTimeMillis() + ttlMs
        val localIps = detectLanAddresses()
        val vpnActive = isVpnActive()
        val clientPool: ExecutorService = Executors.newCachedThreadPool { r ->
            Thread(r, "arzhiva-pair-worker").apply { isDaemon = true }
        }
        val udpSocket = runCatching {
            DatagramSocket(null).apply {
                reuseAddress = true
                soTimeout = 1_000
                bind(InetSocketAddress(DISCOVERY_UDP_PORT))
                lanBinding.bindUdpSocket(this)
            }
        }.getOrNull()

        val stopAll: () -> Unit = {
            if (running.compareAndSet(true, false)) {
                runCatching { server.close() }
                runCatching { udpSocket?.close() }
                runCatching { clientPool.shutdownNow() }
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
                clientPool.execute {
                    handleTcpClient(client) { req ->
                        requestHandler(req, pin, wrongAttempts) {
                            stopAll()
                            onExpiredOrLocked("Too many wrong PIN attempts. Session locked.")
                        }.let { resp ->
                            if (resp.probeResponseNeedsPort()) resp.copy(tcpPort = server.localPort) else resp
                        }
                    }
                }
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
                        val reply = "$DISCOVER_REPLY|${server.localPort}|$safeName|$roleTag"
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

    private fun PairResponse.probeResponseNeedsPort(): Boolean = ok && role != null && tcpPort == null

    private fun openServerSocket(requestedPort: Int?): ServerSocket {
        if (requestedPort != null) {
            return ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(requestedPort), 32)
            }
        }
        return runCatching {
            ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(PREFERRED_PAIR_TCP_PORT), 32)
            }
        }.getOrElse {
            ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(0), 32)
            }
        }
    }

    @Synchronized
    fun stopHost() {
        activeHandle?.stop?.invoke()
        activeHandle = null
    }

    private fun handleTcpClient(
        socket: Socket,
        handler: (PairRequest) -> PairResponse
    ) {
        socket.use { conn ->
            conn.soTimeout = SOCKET_IO_TIMEOUT_MS
            val reader = BufferedReader(InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))
            val writer = OutputStreamWriter(conn.getOutputStream(), StandardCharsets.UTF_8)
            val line = runCatching { reader.readLine() }.getOrNull().orEmpty()
            val req = runCatching { json.decodeFromString(PairRequest.serializer(), line) }.getOrNull()
            val response = if (req == null) {
                PairResponse(ok = false, error = "Invalid pairing request")
            } else {
                handler(req)
            }
            writer.write(json.encodeToString(PairResponse.serializer(), response) + "\n")
            writer.flush()
        }
    }

    suspend fun discoverHosts(
        timeoutMs: Long = 1_800L,
        tcpProbePort: Int = PREFERRED_PAIR_TCP_PORT,
        probeHostsOverride: List<String>? = null
    ): List<DiscoveredPairingHost> = withContext(Dispatchers.IO) {
        val found = LinkedHashMap<String, DiscoveredPairingHost>()
        if (probeHostsOverride == null) {
            coroutineScope {
                val udpJob = async(Dispatchers.IO) { discoverViaUdp(timeoutMs) }
                val arpNeighbors = lanBinding.arpNeighborAddresses()
                val arpJob = async(Dispatchers.IO) {
                    if (arpNeighbors.isEmpty()) emptyList()
                    else arpNeighbors.map { ip ->
                        async { probeTcpHost(ip, tcpProbePort) }
                    }.awaitAll().filterNotNull()
                }
                udpJob.await().forEach { host -> found["${host.address}:${host.port}"] = host }
                arpJob.await().forEach { host -> found.putIfAbsent("${host.address}:${host.port}", host) }
            }
        }
        // Fallback when UDP broadcast is dropped and peer wasn't in ARP cache yet:
        // probe gateways + /24 subnet peers cleanly over pairing TCP.
        if (found.isEmpty()) {
            val candidates = probeHostsOverride
                ?: LocalLanNetworkBinding.candidateSubnetHosts(
                    lanAddresses = lanBinding.lanAddresses(),
                    gatewayAddresses = lanBinding.gatewayAddresses(),
                    arpNeighbors = lanBinding.arpNeighborAddresses(),
                    maxHosts = 512
                )
            if (candidates.isNotEmpty()) {
                val semaphore = Semaphore(24)
                coroutineScope {
                    candidates.map { ip ->
                        async(Dispatchers.IO) {
                            semaphore.withPermit {
                                probeTcpHost(ip, tcpProbePort)
                            }
                        }
                    }.awaitAll()
                }.filterNotNull().forEach { host ->
                    found["${host.address}:${host.port}"] = host
                }
            }
        }
        found.values.toList()
    }

    private fun discoverViaUdp(timeoutMs: Long): List<DiscoveredPairingHost> {
        val found = LinkedHashMap<String, DiscoveredPairingHost>()
        runCatching {
            DatagramSocket().use { socket ->
                socket.broadcast = true
                socket.soTimeout = 300
                lanBinding.bindUdpSocket(socket)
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
                    val parts = text.split("|", limit = 4)
                    val port = parts.getOrNull(1)?.toIntOrNull() ?: continue
                    val name = parts.getOrNull(2)?.takeIf { it.isNotBlank() } ?: "ARZHIVA"
                    val isReceiver = parts.getOrNull(3)?.equals(ROLE_RECEIVER, ignoreCase = true) == true
                    val ip = packet.address.hostAddress ?: continue
                    found["$ip:$port"] = DiscoveredPairingHost(
                        deviceName = name,
                        address = ip,
                        port = port,
                        isReceiver = isReceiver
                    )
                }
            }
        }
        return found.values.toList()
    }

    private fun probeTcpHost(address: String, port: Int): DiscoveredPairingHost? {
        if (port !in 1..65535) return null
        return runCatching {
            connectPairSocket(address, port, TCP_PROBE_TIMEOUT_MS).use { socket ->
                socket.soTimeout = TCP_PROBE_TIMEOUT_MS
                val writer = OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8)
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))
                val req = json.encodeToString(
                    PairRequest.serializer(),
                    PairRequest(probe = true)
                )
                writer.write(req + "\n")
                writer.flush()
                val rawResp = reader.readLine() ?: return@runCatching null
                val resp = json.decodeFromString(PairResponse.serializer(), rawResp)
                if (!resp.ok) return@runCatching null
                val resolvedPort = resp.tcpPort ?: port
                val resolvedName = resp.deviceName?.takeIf { it.isNotBlank() } ?: "ARZHIVA"
                DiscoveredPairingHost(
                    deviceName = resolvedName,
                    address = address,
                    port = resolvedPort,
                    isReceiver = resp.role.equals(ROLE_RECEIVER, ignoreCase = true)
                )
            }
        }.getOrNull()
    }

    private fun connectPairSocket(address: String, port: Int, connectTimeoutMs: Int): Socket {
        val factory = lanBinding.directLanSocketFactory()
        if (factory != null && LocalLanNetworkBinding.isPrivateOrLinkLocalLanIp(address)) {
            try {
                val lanSock = factory.createSocket()
                lanSock.connect(InetSocketAddress(address, port), connectTimeoutMs)
                return lanSock
            } catch (t: Throwable) {
                val msg = t.message.orEmpty().lowercase()
                if (t is SecurityException || msg.contains("eperm") || msg.contains("operation not permitted")) {
                    throw t
                }
            }
        }
        return Socket().apply {
            connect(InetSocketAddress(address, port), connectTimeoutMs)
        }
    }

    suspend fun fetchTokenFromHost(
        address: String,
        port: Int,
        pin: String,
        clientDeviceName: String
    ): Result<String> = sendPairExchange(
        address = address,
        port = port,
        req = PairRequest(pin = pin.trim(), clientDevice = clientDeviceName)
    ) { resp ->
        resp.token?.takeIf { it.isNotBlank() } ?: throw IllegalStateException("Host did not return sync token")
    }

    suspend fun pushTokenToReceiver(
        address: String,
        port: Int,
        pin: String,
        encryptedToken: String,
        clientDeviceName: String
    ): Result<String> = sendPairExchange(
        address = address,
        port = port,
        req = PairRequest(pin = pin.trim(), clientDevice = clientDeviceName, pushToken = encryptedToken)
    ) { resp ->
        resp.deviceName?.takeIf { it.isNotBlank() } ?: address
    }

    private suspend fun sendPairExchange(
        address: String,
        port: Int,
        req: PairRequest,
        extractResult: (PairResponse) -> String
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanAddress = address.trim()
        if (cleanAddress.isEmpty() || port !in 1..65535) {
            return@withContext Result.failure(
                IllegalArgumentException("Enter a valid IP:Port (for example 192.168.1.10:$PREFERRED_PAIR_TCP_PORT).")
            )
        }
        runCatching {
            connectPairSocket(cleanAddress, port, SOCKET_CONNECT_TIMEOUT_MS).use { socket ->
                socket.soTimeout = SOCKET_IO_TIMEOUT_MS
                val writer = OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8)
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))
                writer.write(json.encodeToString(PairRequest.serializer(), req) + "\n")
                writer.flush()
                val rawResp = reader.readLine()
                    ?: throw IllegalStateException("Host closed connection without response")
                val resp = json.decodeFromString(PairResponse.serializer(), rawResp)
                if (!resp.ok) {
                    throw IllegalStateException(resp.error ?: "Pairing rejected")
                }
                extractResult(resp)
            }
        }.recoverCatching { err ->
            val friendly = when (err) {
                is SocketTimeoutException ->
                    "Timed out connecting to $cleanAddress:$port. Keep both devices on the same Wi-Fi (or scan the receiver's QR from your Phone)."
                is ConnectException ->
                    "Connection refused by $cleanAddress:$port. Keep 'Sync Phone / PC' open on the other device, or use Scan QR."
                is NoRouteToHostException ->
                    "Cannot reach $cleanAddress:$port. Check Wi-Fi connection or use Scan QR."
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
        lanBinding.lanAddresses().mapNotNull { it.broadcastAddress }.forEach { bcast ->
            runCatching { list += InetAddress.getByName(bcast) }
        }
        lanBinding.gatewayAddresses().forEach { gw ->
            runCatching { list += InetAddress.getByName(gw) }
        }
        lanBinding.arpNeighborAddresses().forEach { arp ->
            runCatching { list += InetAddress.getByName(arp) }
        }
        runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces()
            while (ifaces.hasMoreElements()) {
                val iface = ifaces.nextElement()
                if (!iface.isUp || iface.isLoopback || iface.isPointToPoint || iface.isVirtual) continue
                if (JvmLocalLanNetworkBinding.isNonLanInterfaceName(iface.name) ||
                    JvmLocalLanNetworkBinding.isNonLanInterfaceName(iface.displayName)
                ) {
                    continue
                }
                iface.interfaceAddresses.forEach { addr ->
                    addr.broadcast?.let { list += it }
                }
            }
        }
        return list.toList()
    }

    fun detectLanAddresses(): List<String> =
        lanBinding.lanAddresses().map { it.hostAddress }.distinct()

    fun isVpnActive(): Boolean = lanBinding.isVpnActive()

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
        private const val ROLE_HOST = "HOST"
        private const val ROLE_RECEIVER = "RECEIVER"
        private const val DEFAULT_TTL_MS = 180_000L
        private const val MAX_WRONG_PIN_ATTEMPTS = 5
        private const val SOCKET_CONNECT_TIMEOUT_MS = 4_000
        private const val SOCKET_IO_TIMEOUT_MS = 6_000
        private const val TCP_PROBE_TIMEOUT_MS = 650
    }
}
