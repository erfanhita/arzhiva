package com.arzhiva.core.update

import com.arzhiva.core.common.SafeLog
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Checks for newer ARZHIVA releases using erfanhita.com as the primary manifest endpoint and
 * GitHub Releases API as an automatic fallback.
 */
class UpdateChecker(
    private val currentVersion: String,
    private val currentVersionCode: Int? = null,
    private val platform: UpdatePlatform = detectCurrentPlatform(),
    private val primaryUrl: String? = DEFAULT_SITE_URL,
    private val fallbackGitHubUrl: String? = DEFAULT_GITHUB_RELEASES_URL,
    private val languageTagProvider: () -> String = { Locale.getDefault().language.orEmpty() },
    private val httpFetcher: (url: String, headers: Map<String, String>) -> String = ::defaultHttpFetch
) {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun newerRelease(): AppRelease? =
        (checkForUpdate() as? UpdateCheckResult.UpdateAvailable)?.release

    suspend fun checkForUpdate(): UpdateCheckResult = withContext(Dispatchers.IO) {
        val cleanCurrent = currentVersion.removePrefix("v").removePrefix("V").trim().ifBlank { "0.0.0" }
        val userAgent = "ARZHIVA/$cleanCurrent"
        var lastError: String? = null

        val primary = primaryUrl?.takeIf { it.isNotBlank() }
        if (primary != null) {
            val primaryResult = runCatching {
                val payload = httpFetcher(
                    primary,
                    mapOf(
                        "Accept" to "application/json",
                        "Cache-Control" to "no-cache",
                        "User-Agent" to userAgent
                    )
                )
                parsePrimaryRelease(payload)
            }
            primaryResult.onSuccess { return@withContext it }
            primaryResult.onFailure { err ->
                SafeLog.w(TAG, "Primary update check failed, trying GitHub fallback", err)
                lastError = err.message ?: err::class.simpleName
            }
        }

        val fallback = fallbackGitHubUrl?.takeIf { it.isNotBlank() }
        if (fallback != null) {
            val fallbackResult = runCatching {
                val payload = httpFetcher(
                    fallback,
                    mapOf(
                        "Accept" to "application/vnd.github+json",
                        "Cache-Control" to "no-cache",
                        "User-Agent" to userAgent
                    )
                )
                parseGitHubRelease(payload)
            }
            fallbackResult.onSuccess { return@withContext it }
            fallbackResult.onFailure { err ->
                SafeLog.w(TAG, "GitHub fallback update check failed", err)
                lastError = err.message ?: err::class.simpleName
            }
        }

        UpdateCheckResult.CheckFailed(
            reason = lastError?.takeIf { it.isNotBlank() } ?: "Could not reach update server"
        )
    }

    private fun parsePrimaryRelease(payload: String): UpdateCheckResult {
        val manifest = json.decodeFromString(SiteLatestRelease.serializer(), payload)
        val latest = manifest.version.removePrefix("v").removePrefix("V").trim()
        require(latest.isNotEmpty()) { "Missing version in update manifest" }
        if (!isNewer(latest, manifest.versionCode)) {
            return UpdateCheckResult.UpToDate(
                latestVersion = latest,
                source = UpdateSource.PRIMARY_SITE
            )
        }
        val lang = languageTagProvider()
        val pageUrl = manifest.pageUrl?.resolve(lang)?.takeIf { it.isNotBlank() }
            ?: manifest.releaseUrl?.takeIf { it.isNotBlank() }
            ?: DEFAULT_PROJECT_PAGE_URL
        val releaseUrl = manifest.releaseUrl?.takeIf { it.isNotBlank() } ?: pageUrl
        val downloadUrl = manifest.downloads?.urlFor(platform) ?: releaseUrl
        val notes = manifest.notes?.resolve(lang).orEmpty()

        return UpdateCheckResult.UpdateAvailable(
            AppRelease(
                version = latest,
                versionCode = manifest.versionCode,
                minSupportedVersion = manifest.minSupportedVersion?.takeIf { it.isNotBlank() },
                notes = notes,
                pageUrl = pageUrl,
                releaseUrl = releaseUrl,
                downloadUrl = downloadUrl,
                source = UpdateSource.PRIMARY_SITE
            )
        )
    }

    private fun parseGitHubRelease(payload: String): UpdateCheckResult {
        val release = json.decodeFromString(GitHubRelease.serializer(), payload)
        val latest = release.tag.removePrefix("v").removePrefix("V").trim()
        require(latest.isNotEmpty()) { "Missing tag_name in GitHub release" }
        if (release.draft || release.preRelease || !isNewer(latest, candidateVersionCode = null)) {
            return UpdateCheckResult.UpToDate(
                latestVersion = latest,
                source = UpdateSource.GITHUB_FALLBACK
            )
        }
        val downloadUrl = release.assetUrlFor(platform) ?: release.pageUrl
        return UpdateCheckResult.UpdateAvailable(
            AppRelease(
                version = latest,
                versionCode = null,
                minSupportedVersion = null,
                notes = release.body.orEmpty().trim(),
                pageUrl = release.pageUrl,
                releaseUrl = release.pageUrl,
                downloadUrl = downloadUrl,
                source = UpdateSource.GITHUB_FALLBACK
            )
        )
    }

    internal fun isNewer(candidateVersion: String, candidateVersionCode: Int?): Boolean {
        val cmp = compareSemVer(candidateVersion, currentVersion)
        if (cmp != 0) return cmp > 0
        if (candidateVersionCode != null && currentVersionCode != null) {
            return candidateVersionCode > currentVersionCode
        }
        return false
    }

    companion object {
        const val TAG = "UpdateChecker"
        const val DEFAULT_SITE_URL = "https://erfanhita.com/api/arzhiva/latest.json"
        const val DEFAULT_GITHUB_RELEASES_URL = "https://api.github.com/repos/erfanhita/arzhiva/releases/latest"
        const val DEFAULT_PROJECT_PAGE_URL = "https://erfanhita.com/projects/arzhiva/"
        private const val TIMEOUT_MS = 15_000

        fun compareSemVer(candidate: String, current: String): Int {
            val left = parseSemVer(candidate)
            val right = parseSemVer(current)
            val maxLen = maxOf(left.numbers.size, right.numbers.size)
            for (i in 0 until maxLen) {
                val a = left.numbers.getOrElse(i) { 0 }
                val b = right.numbers.getOrElse(i) { 0 }
                if (a != b) return a.compareTo(b)
            }
            return when {
                left.preRelease == null && right.preRelease != null -> 1
                left.preRelease != null && right.preRelease == null -> -1
                left.preRelease != null && right.preRelease != null ->
                    left.preRelease.compareTo(right.preRelease)

                else -> 0
            }
        }

        private data class ParsedSemVer(val numbers: List<Int>, val preRelease: String?)

        private fun parseSemVer(raw: String): ParsedSemVer {
            val clean = raw.trim().removePrefix("v").removePrefix("V").substringBefore('+')
            val dashIndex = clean.indexOf('-')
            val core = if (dashIndex >= 0) clean.substring(0, dashIndex) else clean
            val pre = if (dashIndex >= 0) clean.substring(dashIndex + 1).takeIf { it.isNotBlank() } else null
            val numbers = core.split('.')
                .mapNotNull { part -> part.takeWhile(Char::isDigit).toIntOrNull() }
            return ParsedSemVer(numbers = numbers, preRelease = pre)
        }

        fun detectCurrentPlatform(): UpdatePlatform {
            val os = System.getProperty("os.name").orEmpty().lowercase(Locale.ROOT)
            val vm = System.getProperty("java.vm.name").orEmpty().lowercase(Locale.ROOT)
            val vendor = System.getProperty("java.vendor").orEmpty().lowercase(Locale.ROOT)
            if (vm.contains("dalvik") || vendor.contains("android")) {
                val arch = System.getProperty("os.arch").orEmpty().lowercase(Locale.ROOT)
                return if (arch.contains("aarch64") || arch.contains("arm64")) {
                    UpdatePlatform.ANDROID_ARM64
                } else {
                    UpdatePlatform.ANDROID_UNIVERSAL
                }
            }
            return when {
                os.contains("win") -> UpdatePlatform.WINDOWS
                os.contains("mac") || os.contains("darwin") -> UpdatePlatform.MACOS
                os.contains("linux") -> {
                    if (!System.getenv("APPIMAGE").isNullOrBlank()) {
                        UpdatePlatform.LINUX_APPIMAGE
                    } else if (File("/etc/debian_version").exists() || File("/opt/arzhiva").exists()) {
                        UpdatePlatform.LINUX_DEB
                    } else {
                        UpdatePlatform.LINUX_APPIMAGE
                    }
                }

                else -> UpdatePlatform.UNKNOWN
            }
        }

        internal fun defaultHttpFetch(endpoint: String, headers: Map<String, String>): String {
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
