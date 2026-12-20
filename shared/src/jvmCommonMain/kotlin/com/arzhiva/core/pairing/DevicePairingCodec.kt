package com.arzhiva.core.pairing

import com.arzhiva.core.crypto.PassphraseKdf
import com.arzhiva.core.crypto.StreamCrypto
import com.arzhiva.domain.pairing.DevicePairingPayload
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlinx.serialization.json.Json

/**
 * Encodes and decodes cross-device pairing payloads encrypted with a short-lived pairing PIN
 * using PBKDF2-HMAC-SHA256 + AES-256-GCM.
 */
class DevicePairingCodec(
    private val passphraseKdf: PassphraseKdf,
    private val streamCrypto: StreamCrypto
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(payload: DevicePairingPayload, pin: CharArray): String {
        val rawJson = json.encodeToString(DevicePairingPayload.serializer(), payload)
            .toByteArray(StandardCharsets.UTF_8)
        val useGzip = payload.cloudSources.isNotEmpty() || rawJson.size > GZIP_THRESHOLD_BYTES
        val version = if (useGzip) FORMAT_VERSION_GZIP else FORMAT_VERSION_RAW
        val bodyBytes = if (useGzip) gzip(rawJson) else rawJson
        val salt = passphraseKdf.newSalt()
        val key = passphraseKdf.deriveKey(pin, salt, PAIRING_KDF_ITERATIONS)
        val sealed = streamCrypto.encryptBytes(key, bodyBytes)
        val blob = ByteBuffer.allocate(1 + salt.size + sealed.size)
            .put(version)
            .put(salt)
            .put(sealed)
            .array()
        return TOKEN_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(blob)
    }

    fun decode(token: String, pin: CharArray): DevicePairingPayload? = runCatching {
        val cleaned = extractToken(token)
        require(cleaned.startsWith(TOKEN_PREFIX)) { "Invalid pairing token prefix" }
        val encoded = cleaned.removePrefix(TOKEN_PREFIX).filterNot(Char::isWhitespace)
        val blob = Base64.getUrlDecoder().decode(encoded)
        require(blob.size > 1 + SALT_LENGTH) { "Truncated pairing token" }
        val buffer = ByteBuffer.wrap(blob)
        val version = buffer.get()
        require(version == FORMAT_VERSION_RAW || version == FORMAT_VERSION_GZIP) {
            "Unsupported pairing version"
        }
        val salt = ByteArray(SALT_LENGTH).also(buffer::get)
        val sealed = ByteArray(buffer.remaining()).also(buffer::get)
        val key = passphraseKdf.deriveKey(pin, salt, PAIRING_KDF_ITERATIONS)
        val plain = streamCrypto.decryptBytes(key, sealed)
        val jsonBytes = if (version == FORMAT_VERSION_GZIP) gunzip(plain) else plain
        val text = String(jsonBytes, StandardCharsets.UTF_8)
        json.decodeFromString(DevicePairingPayload.serializer(), text)
    }.getOrNull()

    private fun gzip(bytes: ByteArray): ByteArray =
        ByteArrayOutputStream().use { out ->
            GZIPOutputStream(out).use { it.write(bytes) }
            out.toByteArray()
        }

    private fun gunzip(bytes: ByteArray): ByteArray =
        GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes() }

    companion object {
        const val TOKEN_PREFIX = "ARZ1:"
        const val QR_URI_PREFIX = "arzhiva://pair?code="
        const val PUSH_QR_URI_PREFIX = "arzhiva://pair-push?"
        private const val FORMAT_VERSION_RAW: Byte = 1
        private const val FORMAT_VERSION_GZIP: Byte = 2
        private const val GZIP_THRESHOLD_BYTES = 300
        private const val SALT_LENGTH = 16
        private const val PAIRING_KDF_ITERATIONS = 120_000

        data class PushTargetQr(
            val hosts: List<String>,
            val port: Int,
            val pin: String,
            val deviceName: String
        )

        fun toQrUri(token: String): String {
            val extracted = extractToken(token)
            return "$QR_URI_PREFIX$extracted"
        }

        fun toPushQrUri(
            hosts: List<String>,
            port: Int,
            pin: String,
            deviceName: String
        ): String {
            val encHosts = URLEncoder.encode(hosts.joinToString(","), StandardCharsets.UTF_8.name())
            val encPin = URLEncoder.encode(pin.trim(), StandardCharsets.UTF_8.name())
            val encName = URLEncoder.encode(deviceName.take(36), StandardCharsets.UTF_8.name())
            return "${PUSH_QR_URI_PREFIX}hosts=$encHosts&port=$port&pin=$encPin&name=$encName"
        }

        fun normalizePin(raw: String): String = buildString(raw.length) {
            for (ch in raw) {
                when (ch) {
                    in '0'..'9' -> append(ch)
                    in '\u06F0'..'\u06F9' -> append(('0'.code + (ch.code - 0x06F0)).toChar())
                    in '\u0660'..'\u0669' -> append(('0'.code + (ch.code - 0x0660)).toChar())
                }
            }
        }

        fun parsePushQrUri(rawInput: String): PushTargetQr? {
            val trimmed = rawInput.trim()
            if (!trimmed.startsWith(PUSH_QR_URI_PREFIX, ignoreCase = true)) return null
            val query = trimmed.substringAfter("?", "")
            val params = query.split("&").mapNotNull { part ->
                val idx = part.indexOf('=')
                if (idx <= 0) null
                else {
                    val key = part.substring(0, idx).lowercase()
                    val rawVal = part.substring(idx + 1)
                    val decoded = runCatching {
                        URLDecoder.decode(rawVal, StandardCharsets.UTF_8.name())
                    }.getOrDefault(rawVal)
                    key to decoded.trim()
                }
            }.toMap()
            val hosts = params["hosts"]
                ?.split(',')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()
            val port = params["port"]?.toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
            val pin = params["pin"]?.let(::normalizePin)?.takeIf { it.length == 6 } ?: return null
            val name = params["name"]?.takeIf { it.isNotBlank() } ?: "ARZHIVA"
            if (hosts.isEmpty()) return null
            return PushTargetQr(hosts = hosts, port = port, pin = pin, deviceName = name)
        }

        fun extractToken(rawInput: String): String {
            val trimmed = rawInput.trim()
            if (trimmed.startsWith("arzhiva://pair?", ignoreCase = true)) {
                val query = trimmed.substringAfter("?", "")
                val codeParam = query.split("&")
                    .firstOrNull { it.startsWith("code=", ignoreCase = true) }
                    ?.substringAfter("=", "")
                if (!codeParam.isNullOrBlank()) {
                    val decoded = runCatching {
                        URLDecoder.decode(codeParam, StandardCharsets.UTF_8.name())
                    }.getOrDefault(codeParam)
                    return decoded.trim()
                }
            }
            return trimmed
        }

        fun looksLikePairingPayload(rawInput: String): Boolean {
            val normalized = extractToken(rawInput)
            return normalized.startsWith(TOKEN_PREFIX)
        }
    }
}
