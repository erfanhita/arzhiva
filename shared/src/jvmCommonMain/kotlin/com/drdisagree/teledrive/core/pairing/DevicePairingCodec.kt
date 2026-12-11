package com.drdisagree.teledrive.core.pairing

import com.drdisagree.teledrive.core.crypto.PassphraseKdf
import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.domain.pairing.DevicePairingPayload
import java.net.URLDecoder
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.util.Base64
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
        val salt = passphraseKdf.newSalt()
        val key = passphraseKdf.deriveKey(pin, salt, PAIRING_KDF_ITERATIONS)
        val sealed = streamCrypto.encryptBytes(key, rawJson)
        val blob = ByteBuffer.allocate(1 + salt.size + sealed.size)
            .put(FORMAT_VERSION)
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
        require(version == FORMAT_VERSION) { "Unsupported pairing version" }
        val salt = ByteArray(SALT_LENGTH).also(buffer::get)
        val sealed = ByteArray(buffer.remaining()).also(buffer::get)
        val key = passphraseKdf.deriveKey(pin, salt, PAIRING_KDF_ITERATIONS)
        val plain = streamCrypto.decryptBytes(key, sealed)
        val text = String(plain, StandardCharsets.UTF_8)
        json.decodeFromString(DevicePairingPayload.serializer(), text)
    }.getOrNull()

    companion object {
        const val TOKEN_PREFIX = "ARZ1:"
        const val QR_URI_PREFIX = "arzhiva://pair?code="
        private const val FORMAT_VERSION: Byte = 1
        private const val SALT_LENGTH = 16
        private const val PAIRING_KDF_ITERATIONS = 120_000

        fun toQrUri(token: String): String {
            val extracted = extractToken(token)
            return "$QR_URI_PREFIX$extracted"
        }

        fun extractToken(rawInput: String): String {
            val trimmed = rawInput.trim()
            if (trimmed.startsWith("arzhiva://", ignoreCase = true)) {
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
