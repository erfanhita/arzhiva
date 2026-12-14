package com.arzhiva.core.update

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    private fun sampleSiteJson(
        version: String,
        versionCode: Int
    ): String = """
        {
          "schemaVersion": 1,
          "app": "arzhiva",
          "version": "$version",
          "versionCode": $versionCode,
          "minSupportedVersion": "1.0.0",
          "pageUrl": {
            "en": "https://erfanhita.com/projects/arzhiva/",
            "fa": "https://erfanhita.com/fa/projects/arzhiva/"
          },
          "releaseUrl": "https://github.com/erfanhita/arzhiva/releases/tag/v$version",
          "notes": {
            "en": "English release notes for $version",
            "fa": "توضیحات فارسی نسخه $version"
          },
          "downloads": {
            "android_arm64": "https://example.com/Arzhiva-$version-arm64-v8a-release.apk",
            "android_universal": "https://example.com/Arzhiva-$version-universal-release.apk",
            "windows_msi": "https://example.com/Arzhiva-$version.msi",
            "linux_appimage": "https://example.com/Arzhiva-$version-x86_64.AppImage",
            "linux_deb": "https://example.com/arzhiva_${version}_amd64.deb",
            "macos_dmg": "https://example.com/Arzhiva-$version.dmg"
          }
        }
    """.trimIndent()

    @Test
    fun upToDateWhenInstalledBuildIsNewerOrEqual() = runBlocking {
        var capturedHeaders: Map<String, String> = emptyMap()
        val checker = UpdateChecker(
            currentVersion = "2.0.0",
            currentVersionCode = 2,
            platform = UpdatePlatform.LINUX_DEB,
            httpFetcher = { url, headers ->
                assertEquals(UpdateChecker.DEFAULT_SITE_URL, url)
                capturedHeaders = headers
                sampleSiteJson(version = "1.0.0", versionCode = 1)
            }
        )

        val result = checker.checkForUpdate()
        assertTrue(result is UpdateCheckResult.UpToDate)
        val upToDate = result as UpdateCheckResult.UpToDate
        assertEquals("1.0.0", upToDate.latestVersion)
        assertEquals(UpdateSource.PRIMARY_SITE, upToDate.source)
        assertEquals("application/json", capturedHeaders["Accept"])
        assertEquals("no-cache", capturedHeaders["Cache-Control"])
        assertEquals("ARZHIVA/2.0.0", capturedHeaders["User-Agent"])
    }

    @Test
    fun updateAvailableSelectsOsSpecificDownloadAndRespectsVersionCodeTieBreak() = runBlocking {
        val platformExpectations = listOf(
            UpdatePlatform.ANDROID_ARM64 to "https://example.com/Arzhiva-2.1.0-arm64-v8a-release.apk",
            UpdatePlatform.ANDROID_UNIVERSAL to "https://example.com/Arzhiva-2.1.0-universal-release.apk",
            UpdatePlatform.WINDOWS to "https://example.com/Arzhiva-2.1.0.msi",
            UpdatePlatform.LINUX_DEB to "https://example.com/arzhiva_2.1.0_amd64.deb",
            UpdatePlatform.LINUX_APPIMAGE to "https://example.com/Arzhiva-2.1.0-x86_64.AppImage",
            UpdatePlatform.MACOS to "https://example.com/Arzhiva-2.1.0.dmg"
        )

        for ((platform, expectedUrl) in platformExpectations) {
            val checker = UpdateChecker(
                currentVersion = "2.0.0",
                currentVersionCode = 2,
                platform = platform,
                languageTagProvider = { "fa" },
                httpFetcher = { _, _ -> sampleSiteJson(version = "2.1.0", versionCode = 3) }
            )
            val result = checker.checkForUpdate()
            assertTrue("Expected UpdateAvailable for $platform", result is UpdateCheckResult.UpdateAvailable)
            val release = (result as UpdateCheckResult.UpdateAvailable).release
            assertEquals("2.1.0", release.version)
            assertEquals(expectedUrl, release.downloadUrl)
            assertEquals(expectedUrl, release.preferredOpenUrl)
            assertEquals("https://erfanhita.com/fa/projects/arzhiva/", release.pageUrl)
            assertEquals("توضیحات فارسی نسخه 2.1.0", release.notes)
            assertEquals(UpdateSource.PRIMARY_SITE, release.source)
        }

        // Same SemVer (2.0.0) with higher versionCode (3 > 2) must also be detected as newer.
        val tieBreakChecker = UpdateChecker(
            currentVersion = "2.0.0",
            currentVersionCode = 2,
            platform = UpdatePlatform.WINDOWS,
            httpFetcher = { _, _ -> sampleSiteJson(version = "2.0.0", versionCode = 3) }
        )
        assertTrue(tieBreakChecker.checkForUpdate() is UpdateCheckResult.UpdateAvailable)
    }

    @Test
    fun fallsBackToGitHubReleasesApiWithRequiredUserAgentWhenPrimaryFails() = runBlocking {
        val calls = mutableListOf<Pair<String, Map<String, String>>>()
        val githubJson = """
            {
              "tag_name": "v2.2.0",
              "html_url": "https://github.com/erfanhita/arzhiva/releases/tag/v2.2.0",
              "body": "GitHub fallback release notes",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "Arzhiva-2.2.0.msi",
                  "browser_download_url": "https://github.com/erfanhita/arzhiva/releases/download/v2.2.0/Arzhiva-2.2.0.msi"
                },
                {
                  "name": "arzhiva_2.2.0_amd64.deb",
                  "browser_download_url": "https://github.com/erfanhita/arzhiva/releases/download/v2.2.0/arzhiva_2.2.0_amd64.deb"
                }
              ]
            }
        """.trimIndent()

        val checker = UpdateChecker(
            currentVersion = "2.0.0",
            currentVersionCode = 2,
            platform = UpdatePlatform.WINDOWS,
            httpFetcher = { url, headers ->
                calls += url to headers
                if (url == UpdateChecker.DEFAULT_SITE_URL) {
                    error("HTTP 503")
                }
                githubJson
            }
        )

        val result = checker.checkForUpdate()
        assertEquals(2, calls.size)
        assertEquals(UpdateChecker.DEFAULT_SITE_URL, calls[0].first)
        assertEquals(UpdateChecker.DEFAULT_GITHUB_RELEASES_URL, calls[1].first)
        assertEquals("ARZHIVA/2.0.0", calls[1].second["User-Agent"])
        assertEquals("application/vnd.github+json", calls[1].second["Accept"])

        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        val release = (result as UpdateCheckResult.UpdateAvailable).release
        assertEquals("2.2.0", release.version)
        assertEquals(UpdateSource.GITHUB_FALLBACK, release.source)
        assertEquals(
            "https://github.com/erfanhita/arzhiva/releases/download/v2.2.0/Arzhiva-2.2.0.msi",
            release.downloadUrl
        )
    }

    @Test
    fun returnsCheckFailedWhenBothPrimaryAndFallbackFail() = runBlocking {
        val checker = UpdateChecker(
            currentVersion = "2.0.0",
            currentVersionCode = 2,
            platform = UpdatePlatform.LINUX_DEB,
            httpFetcher = { _, _ -> throw java.io.IOException("Network unreachable") }
        )

        val result = checker.checkForUpdate()
        assertTrue(result is UpdateCheckResult.CheckFailed)
        val failed = result as UpdateCheckResult.CheckFailed
        assertTrue(failed.reason.contains("Network unreachable"))
    }
}
