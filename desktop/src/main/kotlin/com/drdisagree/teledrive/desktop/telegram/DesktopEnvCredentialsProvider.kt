package com.drdisagree.teledrive.desktop.telegram

import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.telegram.EnvTelegramCredentialsParser
import com.drdisagree.teledrive.core.telegram.TelegramCredentials
import com.drdisagree.teledrive.core.telegram.TelegramEnvCredentialsProvider
import java.io.File

/**
 * Reads `TELEGRAM_API_ID` and `TELEGRAM_API_HASH` from local `.env` files (workspace root,
 * current working directory, user app-data directory, or explicit property/env override) with a
 * fallback to OS environment variables.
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
}
