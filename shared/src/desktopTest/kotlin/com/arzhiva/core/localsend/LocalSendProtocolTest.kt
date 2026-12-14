package com.arzhiva.core.localsend

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.crypto.CredentialCipher
import com.arzhiva.core.files.AppStoragePaths
import com.arzhiva.core.files.FileImporter
import com.arzhiva.core.files.Hashing
import com.arzhiva.core.files.ImportSource
import com.arzhiva.core.files.ImportedFile
import com.arzhiva.data.local.database.TeleDriveDatabase
import com.arzhiva.data.repository.EncryptedSourceCredentialStore
import com.arzhiva.data.repository.StorageSourceRepositoryImpl
import com.arzhiva.domain.localsend.LocalSendDestination
import com.arzhiva.domain.localsend.LocalSendDeviceType
import com.arzhiva.domain.localsend.LocalSendPeer
import com.arzhiva.domain.localsend.LocalSendTransferStatus
import com.arzhiva.domain.storage.StorageProviderRegistry
import java.io.File
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.Socket
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import javax.net.SocketFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalSendProtocolTest {

    @Test
    fun `transfers file over localhost Ktor server with sha256 verification and PIN enforcement`() = runBlocking {
        val tempRoot = Files.createTempDirectory("arzhiva-localsend-test").toFile()
        val db = Room.databaseBuilder<TeleDriveDatabase>(name = File(tempRoot, "test.db").absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        val storagePaths = object : AppStoragePaths {
            override val filesDir = File(tempRoot, "files").apply { mkdirs() }
            override val cacheDir = File(tempRoot, "cache").apply { mkdirs() }
            override val externalCacheDir: File? = null
            override val externalStorageRoot = File(tempRoot, "storage").apply { mkdirs() }
        }
        val receiveDir = File(tempRoot, "received").apply { mkdirs() }
        val registry = StorageProviderRegistry(emptyList())
        val cipher = object : CredentialCipher {
            override fun encrypt(plaintext: ByteArray) = plaintext
            override fun decrypt(ciphertext: ByteArray) = ciphertext
        }
        val sourceRepo = StorageSourceRepositoryImpl(
            sourceDao = db.storageSourceDao(),
            contentLocationDao = db.contentLocationDao(),
            ftsDao = db.unifiedSearchFtsDao(),
            providerRegistry = registry,
            credentialStore = EncryptedSourceCredentialStore(cipher, storagePaths),
            storagePaths = storagePaths
        )
        val server = LocalSendServer(storagePaths, registry, sourceRepo)
        val client = LocalSendClient()
        var currentPin: String? = null
        try {
            val receiverInfo = LocalSendDeviceInfoDto(
                alias = "ReceiverTest",
                deviceModel = "Linux",
                deviceType = LocalSendDeviceType.DESKTOP.wireName,
                fingerprint = "receiver-fp-1",
                port = 0,
                protocol = "http"
            )
            val port = server.start(
                port = 0,
                callbacks = LocalSendServer.Callbacks(
                    selfInfo = { receiverInfo },
                    pinCode = { currentPin },
                    quickSave = { true },
                    destination = { LocalSendDestination.LocalFolder(receiveDir.absolutePath, "Test") },
                    onPeerSeen = {},
                    onIncomingRequest = {},
                    onIncomingResolved = {},
                    onTransferUpdated = {}
                )
            )

            // 1. Handshake /info
            val fetched = client.fetchInfo("127.0.0.1", port, "http")
            assertTrue(fetched is AppResult.Success)
            assertEquals("ReceiverTest", (fetched as AppResult.Success).value.alias)

            val peer = LocalSendPeer(
                alias = "ReceiverTest",
                deviceModel = "Linux",
                deviceType = LocalSendDeviceType.DESKTOP,
                fingerprint = "receiver-fp-1",
                ipAddress = "127.0.0.1",
                port = port,
                protocol = "http"
            )
            val senderInfo = LocalSendDeviceInfoDto(
                alias = "SenderTest",
                deviceModel = "Android",
                deviceType = LocalSendDeviceType.MOBILE.wireName,
                fingerprint = "sender-fp-1",
                port = 53317,
                protocol = "http"
            )

            // 2. PIN gate returns AuthenticationRequired when wrong/missing
            currentPin = "2468"
            val srcFile = File(tempRoot, "payload.bin")
            val payload = ByteArray(128 * 1024) { (it % 251).toByte() }
            srcFile.writeBytes(payload)
            val sha = Hashing.sha256(srcFile)
            val filesMap = mapOf(
                "f1" to LocalSendFileMetadataDto(
                    id = "f1",
                    fileName = "payload.bin",
                    size = payload.size.toLong(),
                    fileType = "application/octet-stream",
                    sha256 = sha
                )
            )
            val unauthorized = client.prepareUpload(peer, senderInfo, filesMap, pin = "0000")
            assertTrue(unauthorized is AppResult.Failure)
            assertEquals(AppError.AuthenticationRequired, (unauthorized as AppResult.Failure).error)

            // 3. Valid PIN succeeds & uploads file intact
            val prepared = client.prepareUpload(peer, senderInfo, filesMap, pin = "2468")
            assertTrue(prepared is AppResult.Success)
            val prepDto = (prepared as AppResult.Success).value
            val token = prepDto.files.getValue("f1")

            var lastSent = 0L
            val uploaded = client.uploadFile(
                peer = peer,
                sessionId = prepDto.sessionId,
                fileId = "f1",
                token = token,
                contentLength = payload.size.toLong(),
                streamProvider = { srcFile.inputStream() },
                onBytesSent = { lastSent = it }
            )
            assertTrue(uploaded is AppResult.Success)
            assertEquals(payload.size.toLong(), lastSent)

            val receivedFile = File(receiveDir, "payload.bin")
            assertTrue(receivedFile.isFile)
            assertArrayEquals(payload, receivedFile.readBytes())
        } finally {
            server.stop()
            db.close()
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun `detects VPN tunnels, computes subnet broadcasts and candidate hosts, and diagnoses blocked LAN sockets`() = runBlocking {
        assertTrue(JvmLocalLanNetworkBinding.isTunnelInterfaceName("tun0"))
        assertTrue(JvmLocalLanNetworkBinding.isTunnelInterfaceName("wg0"))
        assertTrue(JvmLocalLanNetworkBinding.isTunnelInterfaceName("tailscale0"))
        assertTrue(JvmLocalLanNetworkBinding.isTunnelInterfaceName("nekobox_tun"))
        assertFalse(JvmLocalLanNetworkBinding.isTunnelInterfaceName("wlan0"))
        assertFalse(JvmLocalLanNetworkBinding.isTunnelInterfaceName("enp4s0"))

        assertEquals(
            "192.168.1.255",
            JvmLocalLanNetworkBinding.computeDirectedBroadcast(
                InetAddress.getByName("192.168.1.42").address,
                24
            )
        )
        assertTrue(LocalLanNetworkBinding.isPrivateOrLinkLocalLanIp("192.168.1.50"))
        assertTrue(LocalLanNetworkBinding.isPrivateOrLinkLocalLanIp("10.0.0.8"))
        assertTrue(LocalLanNetworkBinding.isPrivateOrLinkLocalLanIp("172.20.10.2"))
        assertFalse(LocalLanNetworkBinding.isPrivateOrLinkLocalLanIp("100.64.1.2"))
        assertFalse(LocalLanNetworkBinding.isPrivateOrLinkLocalLanIp("8.8.8.8"))

        val fakeLanBinding = object : LocalLanNetworkBinding {
            override fun lanAddresses(): List<LanInterfaceAddress> = listOf(
                LanInterfaceAddress("wlan0", "192.168.77.10", "192.168.77.255", 24),
                LanInterfaceAddress("eth0", "10.20.0.5", "10.20.255.255", 16)
            )

            override fun isVpnActive(): Boolean = true

            override fun directLanSocketFactory(): SocketFactory = object : SocketFactory() {
                override fun createSocket(): Socket = throw SecurityException("EPERM: Operation not permitted")
                override fun createSocket(host: String?, port: Int) = createSocket()
                override fun createSocket(host: String?, port: Int, localHost: InetAddress?, localPort: Int) = createSocket()
                override fun createSocket(host: InetAddress?, port: Int) = createSocket()
                override fun createSocket(address: InetAddress?, port: Int, localAddress: InetAddress?, localPort: Int) = createSocket()
            }

            override fun bindUdpSocket(socket: DatagramSocket): Boolean = true
        }

        val discovery = LocalSendDiscovery(MulticastLockController.Noop, fakeLanBinding)
        val candidates = discovery.candidateSubnetHosts(maxHosts = 512)
        assertFalse("192.168.77.10" in candidates)
        assertFalse("10.20.0.5" in candidates)
        assertTrue("192.168.77.1" in candidates)
        assertTrue("192.168.77.254" in candidates)
        assertTrue(candidates.size in 253..512)

        // Probe blocked private LAN IP under active VPN returns PermissionDenied diagnostic.
        val blockedClient = LocalSendClient(fakeLanBinding)
        val probe = blockedClient.fetchInfo("192.168.77.20", 53317)
        assertTrue(probe is AppResult.Failure)
        assertTrue((probe as AppResult.Failure).error is AppError.PermissionDenied)

        // Loopback/Tailscale non-LAN IP still uses default path cleanly instead of forcing direct LAN factory.
        val socketBypassCalls = AtomicInteger(0)
        val trackingBinding = object : LocalLanNetworkBinding {
            override fun lanAddresses() = emptyList<LanInterfaceAddress>()
            override fun isVpnActive() = true
            override fun directLanSocketFactory(): SocketFactory = object : SocketFactory() {
                override fun createSocket(): Socket {
                    socketBypassCalls.incrementAndGet()
                    return Socket()
                }
                override fun createSocket(host: String?, port: Int) = createSocket()
                override fun createSocket(host: String?, port: Int, localHost: InetAddress?, localPort: Int) = createSocket()
                override fun createSocket(host: InetAddress?, port: Int) = createSocket()
                override fun createSocket(address: InetAddress?, port: Int, localAddress: InetAddress?, localPort: Int) = createSocket()
            }
        }
        val trackingClient = LocalSendClient(trackingBinding)
        val server2 = LocalSendServer(
            storagePaths = object : AppStoragePaths {
                override val filesDir = Files.createTempDirectory("arzhiva-ls-2").toFile()
                override val cacheDir = filesDir
                override val externalCacheDir: File? = null
                override val externalStorageRoot: File? = null
            },
            providerRegistry = StorageProviderRegistry(emptyList()),
            sourceRepository = object : com.arzhiva.domain.repository.StorageSourceRepository {
                override fun observeSources() = kotlinx.coroutines.flow.flowOf(emptyList<com.arzhiva.domain.storage.StorageSource>())
                override fun observeEnabledSources() = kotlinx.coroutines.flow.flowOf(emptyList<com.arzhiva.domain.storage.StorageSource>())
                override suspend fun getSources() = emptyList<com.arzhiva.domain.storage.StorageSource>()
                override suspend fun getSource(id: String) = null
                override suspend fun ensureLocalSource() = error("unused")
                override suspend fun addOrUpdateSource(source: com.arzhiva.domain.storage.StorageSource, rawSecretJson: String?) = error("unused")
                override suspend fun getDecryptedSecret(source: com.arzhiva.domain.storage.StorageSource) = null
                override suspend fun renameSource(id: String, newName: String) = error("unused")
                override suspend fun setDefaultSource(id: String) = error("unused")
                override suspend fun removeSource(id: String) = error("unused")
                override suspend fun testConnection(source: com.arzhiva.domain.storage.StorageSource, rawSecretJson: String?) = error("unused")
                override suspend fun listEntries(sourceId: String, path: String, includeHidden: Boolean) = error("unused")
                override suspend fun createFolder(sourceId: String, parentPath: String, name: String) = error("unused")
                override suspend fun renameEntry(sourceId: String, path: String, newName: String) = error("unused")
                override suspend fun deleteEntry(sourceId: String, path: String) = error("unused")
                override suspend fun moveEntry(sourceId: String, sourcePath: String, targetParentPath: String) = error("unused")
                override suspend fun indexEntryLocation(entry: com.arzhiva.domain.storage.StorageEntry, sha256: String?) = Unit
                override fun observeLocationsForHash(sha256: String) = kotlinx.coroutines.flow.flowOf(emptyList<com.arzhiva.domain.storage.FileLocationBadge>())
                override suspend fun locationsForHash(sha256: String) = emptyList<com.arzhiva.domain.storage.FileLocationBadge>()
                override fun observeAllLocations() = kotlinx.coroutines.flow.flowOf(emptyList<com.arzhiva.domain.storage.FileLocationBadge>())
            }
        )
        try {
            val port2 = server2.start(
                port = 0,
                callbacks = LocalSendServer.Callbacks(
                    selfInfo = {
                        LocalSendDeviceInfoDto(
                            alias = "LoopbackPeer",
                            fingerprint = "fp-loop",
                            port = 0
                        )
                    },
                    pinCode = { null },
                    quickSave = { true },
                    destination = { LocalSendDestination.LocalFolder("", "Downloads") },
                    onPeerSeen = {},
                    onIncomingRequest = {},
                    onIncomingResolved = {},
                    onTransferUpdated = {}
                )
            )
            val loopRes = trackingClient.fetchInfo("127.0.0.1", port2)
            assertTrue(loopRes is AppResult.Success)
            assertEquals(0, socketBypassCalls.get())
        } finally {
            server2.stop()
        }
    }

    @Test
    fun `prioritizes mobile hotspot gateway ahead of dot-1 and parses proc net route hex IP`() {
        assertEquals("10.62.68.84", JvmLocalLanNetworkBinding.parseLittleEndianHexIpv4("54443E0A"))
        assertEquals("192.168.1.1", JvmLocalLanNetworkBinding.parseLittleEndianHexIpv4("0101A8C0"))

        val hosts = LocalLanNetworkBinding.candidateSubnetHosts(
            lanAddresses = listOf(
                LanInterfaceAddress(
                    interfaceName = "wlo1",
                    hostAddress = "10.62.68.109",
                    broadcastAddress = "10.62.68.255",
                    prefixLength = 24,
                    gatewayAddress = "10.62.68.84"
                )
            ),
            gatewayAddresses = listOf("10.62.68.84"),
            maxHosts = 256
        )
        assertEquals("10.62.68.84", hosts.first())
        assertTrue(hosts.indexOf("10.62.68.84") < hosts.indexOf("10.62.68.1"))
        assertTrue(hosts.indexOf("10.62.68.1") < hosts.indexOf("10.62.68.2"))
        assertFalse("10.62.68.109" in hosts)
    }

    @Test
    fun `excludes cellular and carrier interfaces, prioritizes ARP neighbors, and never leaks LAN probes into VPN`() = runBlocking {
        // 1. Cellular/IMS/carrier interfaces are rejected; real Wi-Fi/Hotspot/Ethernet pass.
        listOf("rmnet_data0", "rmnet_data8", "r_rmnet_data0", "ccmni0", "pdp0", "wwan0", "qmi0", "v4-rmnet0", "dummy0", "docker0", "veth1", "tun0")
            .forEach { iface ->
                assertTrue("Expected $iface to be rejected as non-LAN", JvmLocalLanNetworkBinding.isNonLanInterfaceName(iface))
            }
        listOf("wlan0", "swlan0", "ap0", "eth0", "enp3s0", "wlo1", "rndis0", "usb0")
            .forEach { iface ->
                assertFalse("Expected $iface to be accepted as physical LAN", JvmLocalLanNetworkBinding.isNonLanInterfaceName(iface))
            }

        // 2. ARP neighbors are probed first and carrier/non-private CGNAT IPs are never included.
        val candidates = LocalLanNetworkBinding.candidateSubnetHosts(
            lanAddresses = listOf(
                LanInterfaceAddress("swlan0", "10.62.68.84", "10.62.68.255", 24)
            ),
            gatewayAddresses = listOf("10.62.68.1", "100.73.23.1"),
            arpNeighbors = listOf("10.62.68.109", "100.73.23.5", "30.207.19.237"),
            maxHosts = 256
        )
        assertEquals("10.62.68.109", candidates.first())
        assertFalse("100.73.23.5" in candidates)
        assertFalse("100.73.23.1" in candidates)
        assertFalse("30.207.19.237" in candidates)

        // 3. When directLanSocketFactory is present under active VPN, probeFastSubnetHost must NOT fall back to default (tun0),
        //    and non-private carrier IPs must be skipped immediately without entering tun0.
        val lanSocketCalls = AtomicInteger(0)
        val vpnSafeBinding = object : LocalLanNetworkBinding {
            override fun lanAddresses(): List<LanInterfaceAddress> = listOf(
                LanInterfaceAddress("wlan0", "192.168.100.47", "192.168.100.255", 24)
            )
            override fun isVpnActive(): Boolean = true
            override fun directLanSocketFactory(): SocketFactory = object : SocketFactory() {
                override fun createSocket(): Socket {
                    lanSocketCalls.incrementAndGet()
                    throw java.net.ConnectException("Connection refused on LAN only")
                }
                override fun createSocket(host: String?, port: Int) = createSocket()
                override fun createSocket(host: String?, port: Int, localHost: InetAddress?, localPort: Int) = createSocket()
                override fun createSocket(host: InetAddress?, port: Int) = createSocket()
                override fun createSocket(address: InetAddress?, port: Int, localAddress: InetAddress?, localPort: Int) = createSocket()
            }
        }
        val vpnClient = LocalSendClient(vpnSafeBinding)

        // Start a local server on 127.0.0.1 and verify probing carrier CGNAT / non-LAN IP under VPN skips without touching sockets.
        assertEquals(LocalSendClient.SubnetProbeResult.Unreachable, vpnClient.probeFastSubnetHost("100.73.23.10", 53317))
        assertEquals(0, lanSocketCalls.get())

        // Probing private LAN IP tries fastProbeClient ONCE (does NOT fall back to defaultFastProbeClient / tun0).
        assertEquals(LocalSendClient.SubnetProbeResult.Unreachable, vpnClient.probeFastSubnetHost("192.168.100.99", 53317))
        assertEquals(1, lanSocketCalls.get())
    }

    @Test
    fun `sendLocalFiles resolves content URI via FileImporter, sends end-to-end, and cleans staged copy`() = runBlocking {
        val tempRoot = Files.createTempDirectory("arzhiva-localsend-uri-test").toFile()
        val stagedDir = File(tempRoot, "imports").apply { mkdirs() }
        val receiveDir = File(tempRoot, "received").apply { mkdirs() }
        val storagePaths = object : AppStoragePaths {
            override val filesDir = tempRoot
            override val cacheDir = File(tempRoot, "cache").apply { mkdirs() }
            override val externalCacheDir: File? = null
            override val externalStorageRoot: File? = null
        }
        val db = Room.databaseBuilder<TeleDriveDatabase>(name = File(tempRoot, "test.db").absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        val registry = StorageProviderRegistry(emptyList())
        val cipher = object : CredentialCipher {
            override fun encrypt(plaintext: ByteArray) = plaintext
            override fun decrypt(ciphertext: ByteArray) = ciphertext
        }
        val sourceRepo = StorageSourceRepositoryImpl(
            sourceDao = db.storageSourceDao(),
            contentLocationDao = db.contentLocationDao(),
            ftsDao = db.unifiedSearchFtsDao(),
            providerRegistry = registry,
            credentialStore = EncryptedSourceCredentialStore(cipher, storagePaths),
            storagePaths = storagePaths
        )
        val payloadBytes = "Hello from Android content URI!".encodeToByteArray()
        val stagedFile = File(stagedDir, "photo.jpg").apply { writeBytes(payloadBytes) }
        val discardedPaths = mutableListOf<String>()
        val fakeImporter = object : FileImporter {
            override fun import(reference: String): ImportedFile? =
                if (reference == "content://media/external/images/42") {
                    ImportedFile(stagedFile.absolutePath, "photo.jpg", payloadBytes.size.toLong())
                } else null

            override fun expand(reference: String): List<ImportSource> = listOf(ImportSource(reference, ""))
            override fun discard(imported: ImportedFile) {
                discardedPaths += imported.path
                File(imported.path).delete()
            }
            override fun isStaged(path: String): Boolean = File(path).parentFile == stagedDir
            override fun sweepOrphans(referencedPaths: Set<String>) = Unit
        }
        val receiverServer = LocalSendServer(storagePaths, registry, sourceRepo)
        val noopBinding = object : LocalLanNetworkBinding {
            override fun lanAddresses() = emptyList<LanInterfaceAddress>()
            override fun isVpnActive() = false
        }
        val senderRepo = LocalSendRepositoryImpl(
            discovery = LocalSendDiscovery(MulticastLockController.Noop, noopBinding),
            server = LocalSendServer(storagePaths, registry, sourceRepo),
            client = LocalSendClient(noopBinding),
            sourceRepository = sourceRepo,
            providerRegistry = registry,
            fileImporter = fakeImporter
        )
        try {
            val receiverPort = receiverServer.start(
                port = 0,
                callbacks = LocalSendServer.Callbacks(
                    selfInfo = {
                        LocalSendDeviceInfoDto(
                            alias = "DesktopReceiver",
                            fingerprint = "rx-fp-content",
                            port = 0
                        )
                    },
                    pinCode = { null },
                    quickSave = { true },
                    destination = { LocalSendDestination.LocalFolder(receiveDir.absolutePath, "Received") },
                    onPeerSeen = {},
                    onIncomingRequest = {},
                    onIncomingResolved = {},
                    onTransferUpdated = {}
                )
            )
            val peer = LocalSendPeer(
                alias = "DesktopReceiver",
                deviceModel = "Linux",
                deviceType = LocalSendDeviceType.DESKTOP,
                fingerprint = "rx-fp-content",
                ipAddress = "127.0.0.1",
                port = receiverPort,
                protocol = "http"
            )
            val res = senderRepo.sendLocalFiles(peer, listOf("content://media/external/images/42"))
            assertTrue("Expected content URI sendLocalFiles to succeed, got $res", res is AppResult.Success)
            val receivedFile = File(receiveDir, "photo.jpg")
            val deadline = System.currentTimeMillis() + 5_000L
            while (!receivedFile.isFile && System.currentTimeMillis() < deadline) {
                Thread.sleep(25)
            }
            assertTrue("Expected received file at ${receivedFile.absolutePath}", receivedFile.isFile)
            assertArrayEquals(payloadBytes, receivedFile.readBytes())
            val cleanupDeadline = System.currentTimeMillis() + 2_000L
            while (discardedPaths.isEmpty() && System.currentTimeMillis() < cleanupDeadline) {
                Thread.sleep(25)
            }
            assertEquals(listOf(stagedFile.absolutePath), discardedPaths)
            assertFalse(stagedFile.exists())
        } finally {
            receiverServer.stop()
            senderRepo.stopReceiving()
            db.close()
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun `falls back to reverse pull relay when receiver inbound port is unreachable`() = runBlocking {
        val tempRoot = Files.createTempDirectory("arzhiva-reverse-pull-test").toFile()
        val senderPaths = object : AppStoragePaths {
            override val filesDir = File(tempRoot, "s_files").apply { mkdirs() }
            override val cacheDir = File(tempRoot, "s_cache").apply { mkdirs() }
            override val externalCacheDir: File? = null
            override val externalStorageRoot = File(tempRoot, "s_ext").apply { mkdirs() }
        }
        val receiverPaths = object : AppStoragePaths {
            override val filesDir = File(tempRoot, "r_files").apply { mkdirs() }
            override val cacheDir = File(tempRoot, "r_cache").apply { mkdirs() }
            override val externalCacheDir: File? = null
            override val externalStorageRoot = File(tempRoot, "r_ext").apply { mkdirs() }
        }
        val db = Room.databaseBuilder<TeleDriveDatabase>(name = File(tempRoot, "pull.db").absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        val registry = StorageProviderRegistry(emptyList())
        val cipher = object : CredentialCipher {
            override fun encrypt(plaintext: ByteArray) = plaintext
            override fun decrypt(ciphertext: ByteArray) = ciphertext
        }
        val sourceRepo = StorageSourceRepositoryImpl(
            sourceDao = db.storageSourceDao(),
            contentLocationDao = db.contentLocationDao(),
            ftsDao = db.unifiedSearchFtsDao(),
            providerRegistry = registry,
            credentialStore = EncryptedSourceCredentialStore(cipher, senderPaths),
            storagePaths = senderPaths
        )
        val noopBinding = object : LocalLanNetworkBinding {
            override fun lanAddresses() = listOf(
                LanInterfaceAddress("lo0", "127.0.0.1", "127.0.0.255", 24)
            )
            override fun isVpnActive() = false
        }
        val senderRepo = LocalSendRepositoryImpl(
            discovery = LocalSendDiscovery(MulticastLockController.Noop, noopBinding),
            server = LocalSendServer(senderPaths, registry, sourceRepo),
            client = LocalSendClient(noopBinding),
            sourceRepository = sourceRepo,
            providerRegistry = registry
        )
        val receiverRepo = LocalSendRepositoryImpl(
            discovery = LocalSendDiscovery(MulticastLockController.Noop, noopBinding),
            server = LocalSendServer(receiverPaths, registry, sourceRepo),
            client = LocalSendClient(noopBinding),
            sourceRepository = sourceRepo,
            providerRegistry = registry
        )
        val receiveDir = File(tempRoot, "rx_dest").apply { mkdirs() }
        val payloadBytes = "reverse-pull-payload-through-vpn".repeat(512).toByteArray()
        val sampleFile = File(tempRoot, "hello-pull.bin").apply { writeBytes(payloadBytes) }

        try {
            assertTrue(senderRepo.startReceiving(0) is AppResult.Success)
            assertTrue(receiverRepo.startReceiving(0) is AppResult.Success)
            receiverRepo.setQuickSave(false)
            receiverRepo.setDestination(LocalSendDestination.LocalFolder(receiveDir.absolutePath, "Custom"))

            val senderPort = senderRepo.state.value.port
            // Receiver reaches sender over localhost (simulating Phone -> Desktop working while Phone inbound is VPN-blocked).
            val probeRes = receiverRepo.probePeer("127.0.0.1", senderPort, "http")
            assertTrue("Expected receiver to reach sender", probeRes is AppResult.Success)

            // Wait briefly until receiver's long-poll /pull/watch connects to sender.
            val closedPort = java.net.ServerSocket(0).use { it.localPort }
            val receiverPeerUnreachable = LocalSendPeer(
                alias = receiverRepo.state.value.deviceAlias,
                deviceModel = "Phone",
                deviceType = LocalSendDeviceType.MOBILE,
                fingerprint = receiverRepo.state.value.fingerprint,
                ipAddress = "127.0.0.1",
                port = closedPort,
                protocol = "http"
            )

            // Allow pull watcher coroutine on receiver to attach before send.
            Thread.sleep(250)
            val sendRes = senderRepo.sendLocalFiles(receiverPeerUnreachable, listOf(sampleFile.absolutePath))
            assertTrue("Expected Reverse-Pull relay launch to succeed, got $sendRes", sendRes is AppResult.Success)

            // Receiver should emit an incoming approval popup with exact destination label.
            val reqDeadline = System.currentTimeMillis() + 5_000L
            while (receiverRepo.state.value.incomingRequests.isEmpty() && System.currentTimeMillis() < reqDeadline) {
                Thread.sleep(25)
            }
            val incomingReq = receiverRepo.state.value.incomingRequests.firstOrNull()
            assertTrue("Expected incoming reverse-pull request on receiver", incomingReq != null)
            assertEquals(receiveDir.absolutePath, incomingReq!!.destinationLabel)

            // Accept on receiver -> pulls payload over GET /api/arzhiva/v1/pull/download and completes both sides.
            receiverRepo.respondToIncoming(incomingReq.sessionId, accept = true)

            val doneDeadline = System.currentTimeMillis() + 10_000L
            while (
                (receiverRepo.state.value.transfers.none { it.status == LocalSendTransferStatus.COMPLETED } ||
                    senderRepo.state.value.transfers.none { it.status == LocalSendTransferStatus.COMPLETED }) &&
                System.currentTimeMillis() < doneDeadline
            ) {
                Thread.sleep(30)
            }

            val rxTransfer = receiverRepo.state.value.transfers.firstOrNull { it.isIncoming }
            assertEquals(LocalSendTransferStatus.COMPLETED, rxTransfer?.status)
            assertEquals(receiveDir.absolutePath, rxTransfer?.destinationLabel)
            val expectedSaved = File(receiveDir, "hello-pull.bin")
            assertTrue(expectedSaved.isFile)
            assertArrayEquals(payloadBytes, expectedSaved.readBytes())
            assertEquals(listOf(expectedSaved.absolutePath), rxTransfer?.savedPaths)

            val txTransfer = senderRepo.state.value.transfers.firstOrNull { !it.isIncoming }
            assertEquals(LocalSendTransferStatus.COMPLETED, txTransfer?.status)

            // Probing this device's own IP/port must never list itself in Send to Device peers.
            senderRepo.probePeer("127.0.0.1", senderPort, "http")
            assertTrue(
                "Device must not list itself as a nearby peer",
                senderRepo.state.value.peers.none { it.fingerprint == senderRepo.state.value.fingerprint }
            )
        } finally {
            receiverRepo.stopReceiving()
            senderRepo.stopReceiving()
            db.close()
            tempRoot.deleteRecursively()
        }
    }
}
