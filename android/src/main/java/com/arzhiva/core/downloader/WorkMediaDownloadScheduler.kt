package com.arzhiva.core.downloader

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.arzhiva.domain.downloader.MediaDownloadScheduler
import com.arzhiva.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class WorkMediaDownloadScheduler(
    private val context: Context,
    private val coordinator: MediaDownloadCoordinator,
    private val settingsRepository: SettingsRepository
) : MediaDownloadScheduler {

    override fun kick() {
        val wifiOnly = runCatching {
            runBlocking { settingsRepository.preferences.first().dlWifiOnly }
        }.getOrDefault(false)
        val networkType = if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
        val workManager = WorkManager.getInstance(context)
        val pending = workManager.getWorkInfosForUniqueWork(MediaDownloadWorker.UNIQUE_NAME)
        pending.addListener(
            {
                val states = runCatching { pending.get() }
                    .getOrNull()
                    .orEmpty()
                    .map { it.state }
                val policy = when {
                    WorkInfo.State.RUNNING in states -> ExistingWorkPolicy.APPEND_OR_REPLACE
                    WorkInfo.State.ENQUEUED in states -> ExistingWorkPolicy.KEEP
                    else -> ExistingWorkPolicy.REPLACE
                }
                val request = OneTimeWorkRequestBuilder<MediaDownloadWorker>()
                    .setConstraints(
                        Constraints.Builder()
                            .setRequiredNetworkType(networkType)
                            .build()
                    )
                    .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                    .build()
                workManager.enqueueUniqueWork(
                    MediaDownloadWorker.UNIQUE_NAME,
                    policy,
                    request
                )
            },
            Runnable::run
        )
    }

    override fun cancel(taskId: String) {
        coordinator.cancelActiveTask(taskId)
    }
}
