package com.arzhiva.core.update

enum class UpdatePlatform {
    ANDROID_ARM64,
    ANDROID_UNIVERSAL,
    WINDOWS,
    LINUX_DEB,
    LINUX_APPIMAGE,
    MACOS,
    UNKNOWN
}

enum class UpdateSource {
    PRIMARY_SITE,
    GITHUB_FALLBACK
}

data class AppRelease(
    val version: String,
    val versionCode: Int? = null,
    val minSupportedVersion: String? = null,
    val notes: String,
    val pageUrl: String,
    val releaseUrl: String = pageUrl,
    val downloadUrl: String = pageUrl,
    val source: UpdateSource = UpdateSource.PRIMARY_SITE
) {
    val preferredOpenUrl: String
        get() = downloadUrl.ifBlank { releaseUrl.ifBlank { pageUrl } }
}

sealed interface UpdateCheckResult {
    data class UpToDate(
        val latestVersion: String,
        val source: UpdateSource
    ) : UpdateCheckResult

    data class UpdateAvailable(
        val release: AppRelease
    ) : UpdateCheckResult

    data class CheckFailed(
        val reason: String
    ) : UpdateCheckResult
}
