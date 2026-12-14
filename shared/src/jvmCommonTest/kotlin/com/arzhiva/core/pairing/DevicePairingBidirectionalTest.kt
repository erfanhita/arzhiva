package com.arzhiva.core.pairing

import com.arzhiva.core.crypto.PassphraseKdf
import com.arzhiva.core.crypto.StreamCrypto
import com.arzhiva.domain.pairing.DevicePairingPayload
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DevicePairingBidirectionalTest {

    private val codec = DevicePairingCodec(PassphraseKdf(), StreamCrypto())

    @Test
    fun pushQrUriRoundTripsWithoutCollidingWithPullQrFormat() {
        val qrUri = DevicePairingCodec.toPushQrUri(
            hosts = listOf("192.168.1.44", "10.0.0.2"),
            port = 45822,
            pin = "778899",
            deviceName = "Linux-Desktop"
        )

        assertTrue(qrUri.startsWith(DevicePairingCodec.PUSH_QR_URI_PREFIX))
        assertFalse(DevicePairingCodec.looksLikePairingPayload(qrUri))

        val parsed = DevicePairingCodec.parsePushQrUri(qrUri)
        assertNotNull(parsed)
        assertEquals(listOf("192.168.1.44", "10.0.0.2"), parsed!!.hosts)
        assertEquals(45822, parsed.port)
        assertEquals("778899", parsed.pin)
        assertEquals("Linux-Desktop", parsed.deviceName)

        assertNull(DevicePairingCodec.parsePushQrUri("arzhiva://pair?code=ARZ1:abc"))
    }

    @Test
    fun lanReceiverAcceptsEncryptedPushAndAdvertisesReceiverRole() = runBlocking {
        val receiver = LanPairingService()
        val sender = LanPairingService()
        val receivedPayloads = mutableListOf<Pair<String, DevicePairingPayload>>()

        val handle = receiver.startReceiver(
            deviceName = "Desktop-Linux",
            pin = "654321",
            bindPort = 0,
            onTokenReceived = { token, _ ->
                val decoded = codec.decode(token, "654321".toCharArray()) ?: return@startReceiver false
                receivedPayloads += token to decoded
                true
            }
        )

        try {
            val hosts = sender.discoverHosts(
                tcpProbePort = handle.tcpPort,
                probeHostsOverride = listOf("127.0.0.1")
            )
            assertEquals(1, hosts.size)
            assertEquals("Desktop-Linux", hosts.single().deviceName)
            assertTrue(hosts.single().isReceiver)

            val payload = DevicePairingPayload(
                sourceDeviceName = "Phone-S24",
                apiId = 998877,
                apiHash = "test-hash-value",
                activeStorageChatId = -100123456L,
                contentKeyBase64 = "c2VjcmV0LWtleS1iYXNlNjQ=",
                createdAtEpochMs = 1_700_000_000_000L
            )
            val encrypted = codec.encode(payload, "654321".toCharArray())

            // Wrong PIN must be rejected without importing.
            val wrongRes = sender.pushTokenToReceiver(
                address = "127.0.0.1",
                port = handle.tcpPort,
                pin = "000000",
                encryptedToken = encrypted,
                clientDeviceName = "Phone-S24"
            )
            assertTrue(wrongRes.isFailure)
            assertTrue(receivedPayloads.isEmpty())

            // Matching PIN must decrypt, import cleanly, and return receiver device name.
            val okRes = sender.pushTokenToReceiver(
                address = "127.0.0.1",
                port = handle.tcpPort,
                pin = "654321",
                encryptedToken = encrypted,
                clientDeviceName = "Phone-S24"
            )
            assertTrue(okRes.isSuccess)
            assertEquals("Desktop-Linux", okRes.getOrNull())
            assertEquals(1, receivedPayloads.size)
            val imported = receivedPayloads.single().second
            assertEquals("Phone-S24", imported.sourceDeviceName)
            assertEquals(998877, imported.apiId)
            assertEquals(-100123456L, imported.activeStorageChatId)
            assertEquals("c2VjcmV0LWtleS1iYXNlNjQ=", imported.contentKeyBase64)
        } finally {
            receiver.stopHost()
        }
    }
}
