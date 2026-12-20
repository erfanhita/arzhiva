package com.arzhiva.core.pairing

import com.arzhiva.core.crypto.PassphraseKdf
import com.arzhiva.core.crypto.StreamCrypto
import com.arzhiva.domain.pairing.DevicePairingPayload
import com.arzhiva.domain.pairing.SyncedCloudSourcePayload
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DevicePairingCodecAndLanTest {

    private val codec = DevicePairingCodec(PassphraseKdf(), StreamCrypto())

    @Test
    fun `pairing token round-trips with right PIN and rejects wrong PIN`() {
        val payload = DevicePairingPayload(
            sourceDeviceName = "Pixel-Workstation",
            apiId = 123456,
            apiHash = "0123456789abcdef0123456789abcdef",
            activeStorageChatId = -1001234567890L,
            contentKeyBase64 = "c2VjcmV0LWtleS1ieXRlcw==",
            conflictPolicy = "PREFER_NEWER",
            createdAtEpochMs = 1730000000000L
        )
        val token = codec.encode(payload, "482913".toCharArray())
        assertTrue(token.startsWith(DevicePairingCodec.TOKEN_PREFIX))

        val decoded = codec.decode(token, "482913".toCharArray())
        assertNotNull(decoded)
        assertEquals(payload, decoded)

        assertNull(codec.decode(token, "000000".toCharArray()))
        assertNull(codec.decode("INVALID:abc", "482913".toCharArray()))

        val qrUri = DevicePairingCodec.toQrUri(token)
        assertTrue(qrUri.startsWith(DevicePairingCodec.QR_URI_PREFIX))
        assertEquals(payload, codec.decode(qrUri, "482913".toCharArray()))
        assertTrue(DevicePairingCodec.looksLikePairingPayload(qrUri))
    }

    @Test
    fun `lan host serves token over loopback TCP and enforces PIN lockout`() = runBlocking {
        val service = LanPairingService()
        val payload = DevicePairingPayload(
            sourceDeviceName = "Arzhiva-Desktop",
            apiId = 654321,
            apiHash = "fedcba9876543210fedcba9876543210",
            activeStorageChatId = -1009999999L
        )
        val pin = service.generatePin()
        val token = codec.encode(payload, pin.toCharArray())
        var pairedClient: String? = null
        val handle = service.startHost(
            deviceName = "Arzhiva-Desktop",
            pin = pin,
            encryptedToken = token,
            onPaired = { pairedClient = it }
        )

        try {
            val bad = service.fetchTokenFromHost("127.0.0.1", handle.tcpPort, "111111", "Phone")
            assertTrue(bad.isFailure)

            val good = service.fetchTokenFromHost("127.0.0.1", handle.tcpPort, pin, "Phone")
            assertTrue(good.isSuccess)
            val decoded = codec.decode(good.getOrThrow(), pin.toCharArray())
            assertEquals(payload, decoded)
            assertEquals("Phone", pairedClient)
        } finally {
            service.stopHost()
        }
    }

    @Test
    fun `lan client explains connection refusal clearly with QR fallback`() = runBlocking {
        val service = LanPairingService()
        val closedPort = java.net.ServerSocket(0).use { it.localPort }
        val result = service.fetchTokenFromHost("127.0.0.1", closedPort, "123456", "Phone")
        assertTrue(result.isFailure)
        val msg = result.exceptionOrNull()?.message.orEmpty()
        assertTrue(msg.contains("Connection refused") || msg.contains("Scan QR"))
    }

    @Test
    fun `lan TCP probe fallback discovers host without consuming PIN lockout attempts`() = runBlocking {
        val service = LanPairingService()
        val payload = DevicePairingPayload(
            sourceDeviceName = "Hotspot-Phone",
            apiId = 987654,
            apiHash = "0123456789abcdef0123456789abcdef",
            activeStorageChatId = -100555L
        )
        val pin = service.generatePin()
        val token = codec.encode(payload, pin.toCharArray())
        val handle = service.startHost(
            deviceName = "Hotspot-Phone",
            pin = pin,
            encryptedToken = token,
            onPaired = {}
        )
        try {
            repeat(8) {
                val discovered = service.discoverHosts(
                    timeoutMs = 150L,
                    tcpProbePort = handle.tcpPort,
                    probeHostsOverride = listOf("127.0.0.1")
                )
                assertEquals(1, discovered.size)
                assertEquals("Hotspot-Phone", discovered.first().deviceName)
                assertEquals(handle.tcpPort, discovered.first().port)
            }
            // PIN must still work after repeated probe scans.
            val fetched = service.fetchTokenFromHost("127.0.0.1", handle.tcpPort, pin, "Desktop")
            assertTrue(fetched.isSuccess)
            assertEquals(payload, codec.decode(fetched.getOrThrow(), pin.toCharArray()))
        } finally {
            service.stopHost()
        }
    }

    @Test
    fun `pairing token v2 gzip round-trips Google Drive and S3 clouds without Telegram`() {
        val payload = DevicePairingPayload(
            version = 2,
            sourceDeviceName = "Galaxy-S24",
            apiId = 0,
            apiHash = "",
            cloudSources = listOf(
                SyncedCloudSourcePayload(
                    id = "gdrive:acc1",
                    type = "GOOGLE_DRIVE",
                    displayName = "Google Drive (user@example.com)",
                    rootPath = "",
                    isEnabled = true,
                    secretJson = """{"clientId":"123.apps.googleusercontent.com","refreshToken":"1//test-refresh-token","accountEmail":"user@example.com","useFullDriveScope":false}"""
                ),
                SyncedCloudSourcePayload(
                    id = "s3:arvan",
                    type = "S3",
                    displayName = "Arvan S3",
                    endpoint = "https://s3.ir-thr-at1.arvanstorage.ir",
                    isEnabled = true,
                    secretJson = """{"accessKey":"AKIA","secretKey":"SECRET","bucket":"backup"}"""
                )
            ),
            createdAtEpochMs = 1730000000000L
        )
        val token = codec.encode(payload, "654321".toCharArray())
        assertTrue(token.startsWith(DevicePairingCodec.TOKEN_PREFIX))
        val decoded = codec.decode(token, "654321".toCharArray())
        assertNotNull(decoded)
        assertEquals(payload, decoded)
        assertEquals(2, decoded!!.cloudSources.size)
        assertEquals("GOOGLE_DRIVE", decoded.cloudSources[0].type)
        assertNull(codec.decode(token, "111111".toCharArray()))
    }

    @Test
    fun `generatePin always returns 6 ASCII digits even under Persian locale and normalizePin converts Persian digits`() {
        val previousLocale = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("fa-IR"))
            val service = LanPairingService()
            repeat(20) {
                val pin = service.generatePin()
                assertTrue("Expected 6 ASCII digits, got '$pin'", pin.matches(Regex("[0-9]{6}")))
            }
        } finally {
            java.util.Locale.setDefault(previousLocale)
        }
        assertEquals("869271", DevicePairingCodec.normalizePin("۸۶۹ ۲۷۱"))
        assertEquals("123456", DevicePairingCodec.normalizePin("١٢٣٤٥٦"))
        assertEquals("904512", DevicePairingCodec.normalizePin("904-512"))
    }
}
