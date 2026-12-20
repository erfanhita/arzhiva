package com.arzhiva.core.downloader

import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lightweight, throttled (12h) checker that determines whether a newer media-engine release
 * actually exists before showing any update prompt in the UI.
 */
object EngineReleaseChecker {

    private const val LATEST_RELEASE_URL = "https://github.com/yt-dlp/yt-dlp/releases/latest"
    private const val CHECK_INTERVAL_MS = 12L * 60L * 60L * 1000L

    suspend fun isUpdateAvailable(
        installedVersion: String?,
        cacheFile: File,
        forceCheck: Boolean = false
    ): Boolean = withContext(Dispatchers.IO) {
        val current = normalizeVersion(installedVersion) ?: return@withContext false
        val cached = readCache(cacheFile)
        val now = System.currentTimeMillis()
        if (!forceCheck && cached != null && (now - cached.first) < CHECK_INTERVAL_MS) {
            return@withContext isNewer(cached.second, current)
        }
        val latestTag = fetchLatestTag() ?: return@withContext false
        writeCache(cacheFile, now, latestTag)
        isNewer(latestTag, current)
    }

    fun clearCachedUpdateFlag(cacheFile: File, currentVersion: String?) {
        val norm = normalizeVersion(currentVersion) ?: return
        writeCache(cacheFile, System.currentTimeMillis(), norm)
    }

    internal fun isNewer(remoteTag: String, installed: String): Boolean {
        val remoteParts = normalizeVersion(remoteTag)?.split('.')?.mapNotNull { it.toIntOrNull() } ?: return false
        val localParts = normalizeVersion(installed)?.split('.')?.mapNotNull { it.toIntOrNull() } ?: return false
        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r != l) return r > l
        }
        return false
    }

    private fun normalizeVersion(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val match = Regex("""\d{4}\.\d{1,2}\.\d{1,2}(?:\.\d+)?""").find(raw.trim())
        return match?.value
    }

    private fun fetchLatestTag(): String? = runCatching {
        val conn = (URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            requestMethod = "HEAD"
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("User-Agent", "ARZHIVA/2.0")
        }
        try {
            val code = conn.responseCode
            val location = conn.getHeaderField("Location")
            if (code in 300..399 && !location.isNullOrBlank()) {
                val tag = location.substringAfterLast('/').trim()
                normalizeVersion(tag)
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun readCache(file: File): Pair<Long, String>? = runCatching {
        if (!file.isFile) return null
        val lines = file.readText().trim().lines()
        if (lines.size < 2) return null
        val ts = lines[0].toLongOrNull() ?: return null
        val tag = lines[1].trim().takeIf { it.isNotBlank() } ?: return null
        ts to tag
    }.getOrNull()

    private fun writeCache(file: File, timestampMs: Long, tag: String) {
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText("$timestampMs\n$tag")
        }
    }
}
