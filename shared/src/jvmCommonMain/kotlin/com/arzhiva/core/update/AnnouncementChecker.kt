package com.arzhiva.core.update

import com.arzhiva.core.common.SafeLog
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
internal data class AnnouncementFeed(
    val schemaVersion: Int = 1,
    val announcements: List<RemoteAnnouncement> = emptyList()
)

@Serializable
internal data class RemoteAnnouncement(
    val id: String = "",
    val active: Boolean = true,
    val channels: List<String> = listOf("all"),
    val minVersion: String? = null,
    val maxVersion: String? = null,
    val expiresAt: String? = null,
    val priority: String = "normal",
    val showSystemNotification: Boolean = true,
    val title: LocalizedText? = null,
    val body: LocalizedText? = null,
    val ctaLabel: LocalizedText? = null,
    val actionUrl: LocalizedText? = null
)

data class AppAnnouncement(
    val id: String,
    val title: String,
    val body: String,
    val ctaLabel: String? = null,
    val actionUrl: String? = null,
    val priority: String = "normal",
    val showSystemNotification: Boolean = true
)

/**
 * Fetches static, read-only broadcast announcements from erfanhita.com with automatic
 * fallback to GitHub raw content. Zero tracking, zero personal data, HTTPS-only actions.
 */
class AnnouncementChecker(
    private val currentVersion: String,
    private val storeChannel: String = "direct",
    private val primaryUrl: String? = DEFAULT_SITE_URL,
    private val fallbackGitHubUrl: String? = DEFAULT_GITHUB_RAW_URL,
    private val nowMillisProvider: () -> Long = System::currentTimeMillis,
    private val httpFetcher: (url: String, headers: Map<String, String>) -> String = ::defaultAnnouncementFetch
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun nextActiveAnnouncement(
        languageCode: String,
        dismissedIds: Set<String> = emptySet()
    ): AppAnnouncement? = withContext(Dispatchers.IO) {
        val cleanVersion = currentVersion.removePrefix("v").removePrefix("V").trim().ifBlank { "0.0.0" }
        val headers = mapOf(
            "Accept" to "application/json",
            "Cache-Control" to "no-cache",
            "User-Agent" to "ARZHIVA/$cleanVersion"
        )

        val candidates = listOfNotNull(
            primaryUrl?.takeIf { it.isNotBlank() },
            fallbackGitHubUrl?.takeIf { it.isNotBlank() }
        )

        for (endpoint in candidates) {
            val result = runCatching {
                val payload = httpFetcher(endpoint, headers)
                parseAndPick(payload, cleanVersion, languageCode, dismissedIds)
            }
            result.onSuccess { return@withContext it }
            result.onFailure { err ->
                SafeLog.w(TAG, "Announcement fetch failed for $endpoint", err)
            }
        }
        null
    }

    internal fun parseAndPick(
        payload: String,
        cleanCurrentVersion: String,
        languageCode: String,
        dismissedIds: Set<String>
    ): AppAnnouncement? {
        val feed = json.decodeFromString(AnnouncementFeed.serializer(), payload)
        val nowMs = nowMillisProvider()
        val channel = storeChannel.trim().lowercase()

        for (item in feed.announcements) {
            val id = item.id.trim()
            if (!item.active || id.isEmpty() || id in dismissedIds) continue

            val allowedChannels = item.channels.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
            if (allowedChannels.isNotEmpty() && "all" !in allowedChannels && channel !in allowedChannels) {
                continue
            }

            val minVer = item.minVersion?.trim()?.takeIf { it.isNotEmpty() }
            if (minVer != null && UpdateChecker.compareSemVer(cleanCurrentVersion, minVer) < 0) {
                continue
            }

            val maxVer = item.maxVersion?.trim()?.takeIf { it.isNotEmpty() }
            if (maxVer != null && UpdateChecker.compareSemVer(cleanCurrentVersion, maxVer) > 0) {
                continue
            }

            val expiresRaw = item.expiresAt?.trim()?.takeIf { it.isNotEmpty() }
            if (expiresRaw != null) {
                val expiresMs = runCatching { Instant.parse(expiresRaw).toEpochMilli() }.getOrNull()
                if (expiresMs == null || expiresMs <= nowMs) continue
            }

            val title = item.title?.resolve(languageCode).orEmpty()
            val body = item.body?.resolve(languageCode).orEmpty()
            if (title.isBlank() || body.isBlank()) continue

            val rawActionUrl = item.actionUrl?.resolve(languageCode)?.takeIf { it.isNotBlank() }
            val safeActionUrl = rawActionUrl?.takeIf { it.startsWith("https://", ignoreCase = true) }
            val ctaLabel = if (safeActionUrl != null) {
                item.ctaLabel?.resolve(languageCode)?.takeIf { it.isNotBlank() }
            } else {
                null
            }

            return AppAnnouncement(
                id = id,
                title = title,
                body = body,
                ctaLabel = ctaLabel,
                actionUrl = safeActionUrl,
                priority = item.priority.trim().ifBlank { "normal" },
                showSystemNotification = item.showSystemNotification
            )
        }
        return null
    }

    companion object {
        const val TAG = "AnnouncementChecker"
        const val DEFAULT_SITE_URL = "https://erfanhita.com/api/arzhiva/announcements.json"
        const val DEFAULT_GITHUB_RAW_URL =
            "https://raw.githubusercontent.com/erfanhita/erfanhita.github.io/main/web/public/api/arzhiva/announcements.json"
        private const val TIMEOUT_MS = 6_000

        private fun defaultAnnouncementFetch(endpoint: String, headers: Map<String, String>): String {
            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                useCaches = false
                headers.forEach { (key, value) -> setRequestProperty(key, value) }
            }
            return try {
                val code = connection.responseCode
                if (code != HttpURLConnection.HTTP_OK) {
                    error("HTTP $code")
                }
                connection.inputStream.bufferedReader().use { it.readText() }
            } finally {
                connection.disconnect()
            }
        }
    }
}
