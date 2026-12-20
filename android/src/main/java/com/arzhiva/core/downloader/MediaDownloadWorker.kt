package com.arzhiva.core.downloader

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.text.format.Formatter
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.arzhiva.R
import com.arzhiva.core.common.AppNotifications
import com.arzhiva.core.common.NotificationDestinations
import com.arzhiva.data.local.dao.MediaDownloadDao
import com.arzhiva.data.local.entity.MediaDownloadEntity
import com.arzhiva.domain.downloader.MediaDownloadStatus
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch

/**
 * Background WorkManager worker for Arzhiva Media Downloader queue (runs independently of UI)
 * with live percentage, speed, byte counters, ETA, and Pause/Cancel notification actions.
 */
class MediaDownloadWorker(
    appContext: Context,
    params: WorkerParameters,
    private val coordinator: MediaDownloadCoordinator,
    private val dao: MediaDownloadDao,
    private val appNotifications: AppNotifications
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        coordinator.recoverInterruptedTasks()
        if (!coordinator.hasPendingWork()) return Result.success()

        appNotifications.createChannels()
        runCatching { setForeground(getForegroundInfo()) }

        val startedIds = mutableSetOf<String>()
        coroutineScope {
            val progressJob = launch { observeProgressNotification(startedIds) }
            try {
                coordinator.drainQueueConcurrently(isStopped = { isStopped })
            } finally {
                progressJob.cancel()
            }
        }

        if (!isStopped && startedIds.isNotEmpty()) {
            val snapshot = startedIds.mapNotNull { dao.getById(it) }
            val completed = snapshot.filter { it.status == MediaDownloadStatus.COMPLETED }
            val failed = snapshot.filter { it.status == MediaDownloadStatus.FAILED }
            if (completed.isNotEmpty()) {
                val title = if (completed.size == 1) {
                    "Download complete"
                } else {
                    "${completed.size} downloads complete"
                }
                val message = if (completed.size == 1) {
                    "${completed.first().title} (${Formatter.formatShortFileSize(applicationContext, completed.first().totalBytes)})"
                } else {
                    completed.joinToString(", ") { it.title }
                }
                appNotifications.notifyDownloadComplete(title, message)
            }
            if (failed.isNotEmpty()) {
                appNotifications.notifyFailure(
                    title = if (failed.size == 1) "Download failed" else "${failed.size} downloads failed",
                    message = failed.first().let { it.errorMessage ?: it.title }
                )
            }
        }

        return if (isStopped && coordinator.hasPendingWork()) {
            Result.retry()
        } else {
            Result.success()
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = foregroundInfo(
        baseBuilder()
            .setContentTitle("Preparing downloads…")
            .setProgress(0, 0, true)
            .build()
    )

    private suspend fun observeProgressNotification(startedIds: MutableSet<String>) {
        dao.observeAll().conflate().collect { items ->
            val active = items.filter { it.status.isActive }
            active.forEach { startedIds.add(it.id) }
            if (active.isNotEmpty()) {
                runCatching { setForeground(foregroundInfo(buildNotification(active))) }
            }
            delay(PROGRESS_THROTTLE_MS.milliseconds)
        }
    }

    private fun buildNotification(active: List<MediaDownloadEntity>): Notification {
        val primary = active.firstOrNull { it.status == MediaDownloadStatus.DOWNLOADING } ?: active.first()
        val pct = primary.progressPercent.toInt().coerceIn(0, 100)
        val totalBytesAll = active.sumOf { it.totalBytes.coerceAtLeast(0L) }
        val doneBytesAll = active.sumOf { it.downloadedBytes.coerceAtLeast(0L) }
        val avgPct = if (totalBytesAll > 0L) {
            (doneBytesAll * 100L / totalBytesAll).toInt().coerceIn(0, 100)
        } else {
            pct
        }

        val statusTitle = when {
            active.size > 1 -> "Downloading ${active.size} files · $avgPct%"
            primary.status == MediaDownloadStatus.EXTRACTING -> "Inspecting link…"
            primary.status == MediaDownloadStatus.MUXING -> "Combining video & audio · $pct%"
            primary.status == MediaDownloadStatus.UPLOADING ||
                primary.status == MediaDownloadStatus.WAITING_UPLOAD -> "Uploading to Cloud · $pct%"
            pct > 0 -> "Downloading · $pct%"
            else -> "Starting download…"
        }

        val metrics = buildList {
            if (primary.totalBytes > 0L) {
                val done = Formatter.formatShortFileSize(applicationContext, primary.downloadedBytes)
                val tot = Formatter.formatShortFileSize(applicationContext, primary.totalBytes)
                add("$done / $tot")
            }
            if (primary.speedBytesPerSecond > 0L) {
                add("${Formatter.formatShortFileSize(applicationContext, primary.speedBytesPerSecond)}/s")
            }
            primary.etaSeconds?.takeIf { it > 0L }?.let { add("${it}s left") }
            if (primary.activeConnections > 1) {
                add("${primary.activeConnections}× threads")
            }
        }.joinToString(" · ")

        val contentLine = if (active.size > 1) {
            "${primary.title} (+${active.size - 1} more)"
        } else {
            primary.title
        }

        return baseBuilder()
            .setContentTitle(statusTitle)
            .setContentText(contentLine)
            .setSubText(metrics.ifBlank { primary.formatLabel })
            .setProgress(100, if (active.size > 1) avgPct else pct, pct == 0 && primary.downloadedBytes == 0L)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(if (metrics.isNotBlank()) "$contentLine\n$metrics" else contentLine)
            )
            .addAction(
                0,
                "Pause",
                actionIntent(MediaDownloadNotificationReceiver.ACTION_PAUSE, primary.id, 1)
            )
            .addAction(
                0,
                "Cancel",
                actionIntent(MediaDownloadNotificationReceiver.ACTION_CANCEL, primary.id, 2)
            )
            .build()
    }

    private fun actionIntent(action: String, taskId: String, salt: Int): PendingIntent {
        val intent = Intent(applicationContext, MediaDownloadNotificationReceiver::class.java).apply {
            this.action = action
            putExtra(MediaDownloadNotificationReceiver.EXTRA_TASK_ID, taskId)
        }
        return PendingIntent.getBroadcast(
            applicationContext,
            taskId.hashCode() * 31 + salt,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun baseBuilder(): NotificationCompat.Builder =
        NotificationCompat.Builder(applicationContext, AppNotifications.CHANNEL_TRANSFERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(
                appNotifications.screenIntent(
                    NotificationDestinations.DOWNLOADER,
                    REQUEST_DOWNLOADER
                )
            )

    private fun foregroundInfo(notification: Notification): ForegroundInfo =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }

    companion object {
        const val UNIQUE_NAME = "arzhiva_media_download_queue"
        private const val NOTIFICATION_ID = 4108
        private const val REQUEST_DOWNLOADER = 4109
        private const val PROGRESS_THROTTLE_MS = 450L
    }
}
