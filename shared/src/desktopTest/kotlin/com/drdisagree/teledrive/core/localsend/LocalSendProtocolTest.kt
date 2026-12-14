package com.drdisagree.teledrive.core.localsend

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.drdisagree.teledrive.core.common.AppError
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.crypto.CredentialCipher
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.Hashing
import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
import com.drdisagree.teledrive.data.repository.EncryptedSourceCredentialStore
import com.drdisagree.teledrive.data.repository.StorageSourceRepositoryImpl
import com.drdisagree.teledrive.domain.localsend.LocalSendDestination
import com.drdisagree.teledrive.domain.localsend.LocalSendDeviceType
import com.drdisagree.teledrive.domain.localsend.LocalSendPeer
import com.drdisagree.teledrive.domain.storage.StorageProviderRegistry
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
            sourceRepository = object : com.drdisagree.teledrive.domain.repository.StorageSourceRepository {
                override fun observeSources() = kotlinx.coroutines.flow.flowOf(emptyList<com.drdisagree.teledrive.domain.storage.StorageSource>())
                override fun observeEnabledSources() = kotlinx.coroutines.flow.flowOf(emptyList<com.drdisagree.teledrive.domain.storage.StorageSource>())
                override suspend fun getSources() = emptyList<com.drdisagree.teledrive.domain.storage.StorageSource>()
                override suspend fun getSource(id: String) = null
                override suspend fun ensureLocalSource() = error("unused")
                override suspend fun addOrUpdateSource(source: com.drdisagree.teledrive.domain.storage.StorageSource, rawSecretJson: String?) = error("unused")
                override suspend fun getDecryptedSecret(source: com.drdisagree.teledrive.domain.storage.StorageSource) = null
                override suspend fun renameSource(id: String, newName: String) = error("unused")
                override suspend fun setDefaultSource(id: String) = error("unused")
                override suspend fun removeSource(id: String) = error("unused")
                override suspend fun testConnection(source: com.drdisagree.teledrive.domain.storage.StorageSource, rawSecretJson: String?) = error("unused")
                override suspend fun listEntries(sourceId: String, path: String, includeHidden: Boolean) = error("unused")
                override suspend fun createFolder(sourceId: String, parentPath: String, name: String) = error("unused")
                override suspend fun renameEntry(sourceId: String, path: String, newName: String) = error("unused")
                override suspend fun deleteEntry(sourceId: String, path: String) = error("unused")
                override suspend fun moveEntry(sourceId: String, sourcePath: String, targetParentPath: String) = error("unused")
                override suspend fun indexEntryLocation(entry: com.drdisagree.teledrive.domain.storage.StorageEntry, sha256: String?) = Unit
                override fun observeLocationsForHash(sha256: String) = kotlinx.coroutines.flow.flowOf(emptyList<com.drdisagree.teledrive.domain.storage.FileLocationBadge>())
                override suspend fun locationsForHash(sha256: String) = emptyList<com.drdisagree.teledrive.domain.storage.FileLocationBadge>()
                override fun observeAllLocations() = kotlinx.coroutines.flow.flowOf(emptyList<com.drdisagree.teledrive.domain.storage.FileLocationBadge>())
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
}
