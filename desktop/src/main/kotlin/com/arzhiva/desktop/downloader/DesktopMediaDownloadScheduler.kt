package com.arzhiva.desktop.downloader

import com.arzhiva.core.common.SafeLog
import com.arzhiva.core.downloader.MediaDownloadCoordinator
import com.arzhiva.domain.downloader.MediaDownloadScheduler
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class DesktopMediaDownloadScheduler(
    private val coordinator: MediaDownloadCoordinator
) : MediaDownloadScheduler {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val recovered = AtomicBoolean(false)
    private var drainJob: Job? = null

    @Synchronized
    override fun kick() {
        if (drainJob?.isActive == true) return
        drainJob = scope.launch {
            if (recovered.compareAndSet(false, true)) {
                runCatching { coordinator.recoverInterruptedTasks() }
            }
            runCatching {
                coordinator.drainQueueConcurrently(isStopped = { !isActive })
            }.onFailure {
                SafeLog.w(TAG, "Desktop media download loop error", it)
            }
        }
    }

    override fun cancel(taskId: String) {
        coordinator.cancelActiveTask(taskId)
    }

    private companion object {
        const val TAG = "DesktopDownloadScheduler"
    }
}
