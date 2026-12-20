package com.arzhiva.core.update

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.arzhiva.BuildConfig
import com.arzhiva.R
import com.arzhiva.core.common.AppNotifications
import com.arzhiva.domain.model.AppLanguage
import com.arzhiva.domain.repository.SettingsRepository
import java.util.Locale
import kotlinx.coroutines.flow.first

/**
 * Only notifies; tapping opens the app, which checks again, so release notes never come from a
 * stale copy. Also checks static broadcast announcements on all flavors (including Iran stores).
 */
class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters,
    private val updateChecker: UpdateChecker,
    private val announcementChecker: AnnouncementChecker,
    private val settingsRepository: SettingsRepository,
    private val appNotifications: AppNotifications
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = settingsRepository.preferences.first()

        // 1. Broadcast announcements (runs on ALL flavors and local-first users without Telegram).
        val lang = when (prefs.language) {
            AppLanguage.PERSIAN -> "fa"
            AppLanguage.ENGLISH -> "en"
            else -> if (BuildConfig.DEFAULT_LANGUAGE_CODE == "fa") "fa" else Locale.getDefault().language
        }
        val announcement = announcementChecker.nextActiveAnnouncement(
            languageCode = lang,
            dismissedIds = prefs.dismissedAnnouncementIds + prefs.notifiedAnnouncementIds
        )
        settingsRepository.update { it.copy(lastAnnouncementCheckAt = System.currentTimeMillis()) }
        if (announcement != null && announcement.showSystemNotification) {
            appNotifications.createChannels()
            appNotifications.notifyAnnouncement(
                id = announcement.id,
                title = announcement.title,
                message = announcement.body
            )
            settingsRepository.update {
                it.copy(notifiedAnnouncementIds = it.notifiedAnnouncementIds + announcement.id)
            }
        }

        // 2. App update checks (skipped on Iran stores where UpdateChecker URLs are null).
        if (!prefs.onboardingComplete || !prefs.updateCheckEnabled) return Result.success()
        val release = updateChecker.newerRelease()
        settingsRepository.update { it.copy(lastUpdateCheckAt = System.currentTimeMillis()) }
        if (release == null) return Result.success()
        if (release.version == prefs.notifiedUpdateVersion) return Result.success()
        if (release.version == prefs.skippedUpdateVersion) return Result.success()

        appNotifications.createChannels()
        appNotifications.notifyUpdate(
            title = applicationContext.getString(R.string.notification_update_title),
            message = applicationContext.getString(
                R.string.notification_update_message,
                applicationContext.getString(R.string.app_name),
                release.version
            ),
            version = release.version
        )
        settingsRepository.update { it.copy(notifiedUpdateVersion = release.version) }
        return Result.success()
    }

    companion object {
        const val UNIQUE_NAME = "update-check"
    }
}
