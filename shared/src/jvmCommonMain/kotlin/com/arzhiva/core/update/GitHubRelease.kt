package com.arzhiva.core.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class LocalizedText(
    val en: String? = null,
    val fa: String? = null
) {
    fun resolve(languageTag: String): String {
        val preferFa = languageTag.startsWith("fa", ignoreCase = true)
        return if (preferFa) {
            fa?.takeIf { it.isNotBlank() } ?: en.orEmpty()
        } else {
            en?.takeIf { it.isNotBlank() } ?: fa.orEmpty()
        }.trim()
    }
}

@Serializable
internal data class SiteReleaseDownloads(
    @SerialName("android_arm64") val androidArm64: String? = null,
    @SerialName("android_universal") val androidUniversal: String? = null,
    @SerialName("windows_msi") val windowsMsi: String? = null,
    @SerialName("linux_appimage") val linuxAppImage: String? = null,
    @SerialName("linux_deb") val linuxDeb: String? = null,
    @SerialName("macos_dmg") val macosDmg: String? = null
) {
    fun urlFor(platform: UpdatePlatform): String? = when (platform) {
        UpdatePlatform.ANDROID_ARM64 -> androidArm64 ?: androidUniversal
        UpdatePlatform.ANDROID_UNIVERSAL -> androidUniversal ?: androidArm64
        UpdatePlatform.WINDOWS -> windowsMsi
        UpdatePlatform.LINUX_DEB -> linuxDeb ?: linuxAppImage
        UpdatePlatform.LINUX_APPIMAGE -> linuxAppImage ?: linuxDeb
        UpdatePlatform.MACOS -> macosDmg
        UpdatePlatform.UNKNOWN -> null
    }?.takeIf { it.isNotBlank() }
}

@Serializable
internal data class SiteLatestRelease(
    val version: String,
    val versionCode: Int? = null,
    val minSupportedVersion: String? = null,
    val pageUrl: LocalizedText? = null,
    val releaseUrl: String? = null,
    val notes: LocalizedText? = null,
    val downloads: SiteReleaseDownloads? = null
)

@Serializable
internal data class GitHubReleaseAsset(
    val name: String = "",
    @SerialName("browser_download_url") val downloadUrl: String = ""
)

@Serializable
internal data class GitHubRelease(
    @SerialName("tag_name") val tag: String,
    @SerialName("html_url") val pageUrl: String,
    val body: String? = null,
    val draft: Boolean = false,
    @SerialName("prerelease") val preRelease: Boolean = false,
    val assets: List<GitHubReleaseAsset> = emptyList()
) {
    fun assetUrlFor(platform: UpdatePlatform): String? {
        fun find(predicate: (String) -> Boolean): String? =
            assets.firstOrNull { predicate(it.name.lowercase()) }
                ?.downloadUrl
                ?.takeIf { it.isNotBlank() }

        return when (platform) {
            UpdatePlatform.ANDROID_ARM64 ->
                find { it.endsWith(".apk") && it.contains("arm64") }
                    ?: find { it.endsWith(".apk") && it.contains("universal") }
                    ?: find { it.endsWith(".apk") }

            UpdatePlatform.ANDROID_UNIVERSAL ->
                find { it.endsWith(".apk") && it.contains("universal") }
                    ?: find { it.endsWith(".apk") }

            UpdatePlatform.WINDOWS -> find { it.endsWith(".msi") }
            UpdatePlatform.LINUX_DEB -> find { it.endsWith(".deb") } ?: find { it.endsWith(".appimage") }
            UpdatePlatform.LINUX_APPIMAGE -> find { it.endsWith(".appimage") } ?: find { it.endsWith(".deb") }
            UpdatePlatform.MACOS -> find { it.endsWith(".dmg") }
            UpdatePlatform.UNKNOWN -> null
        }
    }
}
