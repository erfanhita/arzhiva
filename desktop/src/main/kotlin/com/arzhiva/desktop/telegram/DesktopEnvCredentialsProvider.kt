package com.arzhiva.desktop.telegram

import com.arzhiva.core.files.AppStoragePaths
import com.arzhiva.core.telegram.EnvTelegramCredentialsParser
import com.arzhiva.core.telegram.TelegramCredentials
import com.arzhiva.core.telegram.TelegramEnvCredentialsProvider
import com.arzhiva.domain.storage.GoogleDriveOAuthClientConfig
import java.io.File

/**
 * Reads `TELEGRAM_API_ID`, `TELEGRAM_API_HASH`, and optional `GOOGLE_DRIVE_DESKTOP_CLIENT_*` keys
 * from local `.env` files (workspace root, current working directory, user app-data directory, or
 * explicit property/env override) with a fallback to OS environment variables.
 */
class DesktopEnvCredentialsProvider(
    private val storagePaths: AppStoragePaths
) : TelegramEnvCredentialsProvider {

    override fun load(): TelegramCredentials? {
        candidateEnvFiles().forEach { file ->
            if (file.isFile && file.canRead()) {
                val parsed = runCatching { EnvTelegramCredentialsParser.parse(file.readText()) }.getOrNull()
                if (parsed != null) return parsed
            }
        }
        return EnvTelegramCredentialsParser.fromValues(
            apiIdRaw = System.getenv(EnvTelegramCredentialsParser.KEY_API_ID),
            apiHashRaw = System.getenv(EnvTelegramCredentialsParser.KEY_API_HASH)
        )
    }

    fun loadGoogleDriveClientConfig(): GoogleDriveOAuthClientConfig {
        val values = mutableMapOf<String, String>()
        candidateEnvFiles().forEach { file ->
            if (file.isFile && file.canRead()) {
                runCatching { file.readLines() }.getOrNull().orEmpty().forEach { rawLine ->
                    val line = rawLine.trim()
                    if (line.isEmpty() || line.startsWith("#")) return@forEach
                    val idx = line.indexOf('=')
                    if (idx <= 0) return@forEach
                    val key = line.substring(0, idx).trim()
                    val value = line.substring(idx + 1).trim().trim('"', '\'')
                    if (key !in values && value.isNotEmpty()) {
                        values[key] = value
                    }
                }
            }
        }
        val clientId = values[KEY_GOOGLE_CLIENT_ID]
            ?: System.getenv(KEY_GOOGLE_CLIENT_ID)?.trim().orEmpty()
        val clientSecret = values[KEY_GOOGLE_CLIENT_SECRET]
            ?: System.getenv(KEY_GOOGLE_CLIENT_SECRET)?.trim().orEmpty()
        return GoogleDriveOAuthClientConfig(
            clientId = clientId,
            clientSecret = clientSecret
        )
    }

    private fun candidateEnvFiles(): List<File> {
        val candidates = mutableListOf<File>()
        System.getProperty("arzhiva.env.file")?.takeIf { it.isNotBlank() }?.let {
            candidates += File(it)
        }
        System.getenv("ARZHIVA_ENV_FILE")?.takeIf { it.isNotBlank() }?.let {
            candidates += File(it)
        }
        var current: File? = File(System.getProperty("user.dir")).absoluteFile
        repeat(3) {
            val dir = current
            if (dir != null) {
                candidates += File(dir, ".env")
                current = dir.parentFile
            }
        }
        candidates += File(storagePaths.filesDir, ".env")
        return candidates.distinctBy { it.absolutePath }
    }

    companion object {
        const val KEY_GOOGLE_CLIENT_ID = "GOOGLE_DRIVE_DESKTOP_CLIENT_ID"
        const val KEY_GOOGLE_CLIENT_SECRET = "GOOGLE_DRIVE_DESKTOP_CLIENT_SECRET"
    }
}
