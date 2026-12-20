package com.arzhiva.presentation.downloader

import com.arzhiva.domain.downloader.DuplicateDownloadConflict
import com.arzhiva.domain.downloader.DownloaderEngineState
import com.arzhiva.domain.downloader.DownloaderEngineStatus
import com.arzhiva.domain.downloader.ExtractedMediaInfo
import com.arzhiva.domain.downloader.MediaDownloadTask
import com.arzhiva.domain.storage.StorageSource

data class BatchDownloadCandidate(
    val url: String,
    val fileName: String,
    val ext: String,
    val isDirect: Boolean,
    val sizeBytes: Long? = null,
    val selected: Boolean = true,
    val probing: Boolean = false
)

data class DownloaderUiState(
    val urlInput: String = "",
    val batchPreviewUrls: List<String> = emptyList(),
    val pendingBatchItems: List<BatchDownloadCandidate> = emptyList(),
    val isExtracting: Boolean = false,
    val extractError: String? = null,
    val extractedInfo: ExtractedMediaInfo? = null,
    val pendingDuplicate: DuplicateDownloadConflict? = null,
    val advancedMode: Boolean = false,
    val selectedPresetId: String? = null,
    val selectedFormatId: String? = null,
    val autoUploadToCloud: Boolean = false,
    val selectedRemoteSourceId: String? = null,
    val remoteFolderPath: String = "Downloads",
    val remoteSources: List<StorageSource> = emptyList(),
    val engineStatus: DownloaderEngineStatus = DownloaderEngineStatus(DownloaderEngineState.NOT_INSTALLED),
    val engineBusyProgress: Float? = null,
    val engineBusyMessage: String? = null,
    val dlConnectionsPerFile: Int = 8,
    val dlMaxConcurrent: Int = 3,
    val dlSpeedLimitKbps: Int = 0,
    val dlWifiOnly: Boolean = false,
    val dlAutoCategorize: Boolean = false,
    val hasYouTubeSession: Boolean = false,
    val tasks: List<MediaDownloadTask> = emptyList()
)
