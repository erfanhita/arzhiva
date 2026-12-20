package com.arzhiva.core.downloader

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.arzhiva.domain.downloader.MediaDownloadRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/** Handles Pause and Cancel notification actions for active background downloads. */
class MediaDownloadNotificationReceiver : BroadcastReceiver(), KoinComponent {

    private val repository: MediaDownloadRepository by inject()

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getStringExtra(EXTRA_TASK_ID)?.takeIf { it.isNotBlank() } ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_PAUSE -> repository.pause(taskId)
                    ACTION_CANCEL -> repository.cancel(taskId)
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_PAUSE = "com.arzhiva.DOWNLOAD_PAUSE"
        const val ACTION_CANCEL = "com.arzhiva.DOWNLOAD_CANCEL"
        const val EXTRA_TASK_ID = "task_id"
    }
}
