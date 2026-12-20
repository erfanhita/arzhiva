package com.arzhiva.core.update

import android.os.Build
import com.arzhiva.BuildConfig
import org.koin.androidx.workmanager.dsl.workerOf
import org.koin.dsl.module

val updateModule = module {
    single {
        val platform = if (Build.SUPPORTED_ABIS.any { it.equals("arm64-v8a", ignoreCase = true) }) {
            UpdatePlatform.ANDROID_ARM64
        } else {
            UpdatePlatform.ANDROID_UNIVERSAL
        }
        val primaryUrl = if (BuildConfig.IS_IRAN_STORE) null else UpdateChecker.DEFAULT_SITE_URL
        val fallbackGitHubUrl = if (BuildConfig.IS_IRAN_STORE) null else UpdateChecker.DEFAULT_GITHUB_RELEASES_URL
        UpdateChecker(
            currentVersion = BuildConfig.VERSION_NAME,
            currentVersionCode = BuildConfig.VERSION_CODE,
            platform = platform,
            primaryUrl = primaryUrl,
            fallbackGitHubUrl = fallbackGitHubUrl
        )
    }
    single {
        AnnouncementChecker(
            currentVersion = BuildConfig.VERSION_NAME,
            storeChannel = BuildConfig.STORE_CHANNEL
        )
    }
    workerOf(::UpdateCheckWorker)
}
