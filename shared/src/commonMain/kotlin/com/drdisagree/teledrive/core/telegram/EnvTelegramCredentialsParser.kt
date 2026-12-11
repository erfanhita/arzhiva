package com.drdisagree.teledrive.core.telegram

/**
 * Parses `TELEGRAM_API_ID` and `TELEGRAM_API_HASH` from a `.env`-formatted text payload.
 * Never logs raw credential values.
 */
object EnvTelegramCredentialsParser {

    const val KEY_API_ID = "TELEGRAM_API_ID"
    const val KEY_API_HASH = "TELEGRAM_API_HASH"

    fun parse(content: String): TelegramCredentials? {
        val values = mutableMapOf<String, String>()
        content.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith('#')) return@forEach
            val cleaned = if (line.startsWith("export ")) line.removePrefix("export ").trim() else line
            val eqIndex = cleaned.indexOf('=')
            if (eqIndex <= 0) return@forEach
            val key = cleaned.substring(0, eqIndex).trim()
            var value = cleaned.substring(eqIndex + 1).trim()
            if ((value.startsWith('"') && value.endsWith('"') && value.length >= 2) ||
                (value.startsWith('\'') && value.endsWith('\'') && value.length >= 2)
            ) {
                value = value.substring(1, value.length - 1)
            }
            if (key == KEY_API_ID || key == KEY_API_HASH) {
                values[key] = value.trim()
            }
        }
        return fromMap(values)
    }

    fun fromValues(apiIdRaw: String?, apiHashRaw: String?): TelegramCredentials? {
        val apiId = apiIdRaw?.trim()?.toIntOrNull()?.takeIf { it > 0 } ?: return null
        val apiHash = apiHashRaw?.trim()?.takeIf { it.length >= MIN_API_HASH_LENGTH } ?: return null
        return TelegramCredentials(apiId = apiId, apiHash = apiHash)
    }

    private fun fromMap(values: Map<String, String>): TelegramCredentials? =
        fromValues(values[KEY_API_ID], values[KEY_API_HASH])

    private const val MIN_API_HASH_LENGTH = 16
}
