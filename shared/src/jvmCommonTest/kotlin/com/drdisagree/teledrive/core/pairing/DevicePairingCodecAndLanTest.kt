package com.drdisagree.teledrive.core.pairing

import com.drdisagree.teledrive.core.crypto.PassphraseKdf
import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.domain.pairing.DevicePairingPayload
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
}
