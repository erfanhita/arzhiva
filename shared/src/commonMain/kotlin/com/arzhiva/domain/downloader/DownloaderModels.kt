package com.arzhiva.domain.downloader

import kotlinx.serialization.Serializable

enum class MediaSourceKind {
    VIDEO_SITE,
    DIRECT_HTTP
}

enum class QualityPreset(val label: String) {
    BEST_1080P("Full HD (1080p)"),
    HIGHEST("Highest Quality"),
    BALANCED_720P("HD (720p)"),
    DATA_SAVER_480P("Standard (480p)"),
    AUDIO_ONLY("Audio Only")
}

@Serializable
data class MediaFormatOption(
    val formatId: String,
    val selectorExpression: String,
    val ext: String,
    val resolutionLabel: String,
    val width: Int? = null,
    val height: Int? = null,
    val fps: Int? = null,
    val vcodec: String? = null,
    val acodec: String? = null,
    val fileSizeBytes: Long? = null,
    val approxBitrateKbps: Int? = null,
    val hasVideo: Boolean = true,
    val hasAudio: Boolean = true,
    val isMuxRequired: Boolean = false,
    val note: String? = null
)

data class QualityPresetOption(
    val preset: QualityPreset,
    val formatId: String,
    val selectorExpression: String,
    val outputExt: String,
    val title: String? = null,
    val subtitle: String,
    val estimatedSizeBytes: Long? = null,
    val isMuxRequired: Boolean = false
)

data class ExtractedMediaInfo(
    val url: String,
    val title: String,
    val uploader: String? = null,
    val durationSeconds: Long? = null,
    val thumbnailUrl: String? = null,
    val extractorName: String = "Web Media",
    val sourceKind: MediaSourceKind = MediaSourceKind.VIDEO_SITE,
    val isPlaylist: Boolean = false,
    val playlistCount: Int = 0,
    val presets: List<QualityPresetOption> = emptyList(),
    val formats: List<MediaFormatOption> = emptyList()
)

enum class MediaDownloadStatus {
    QUEUED,
    EXTRACTING,
    DOWNLOADING,
    MUXING,
    WAITING_UPLOAD,
    UPLOADING,
    COMPLETED,
    PAUSED,
    FAILED,
    CANCELLED;

    val isActive: Boolean
        get() = this == QUEUED || this == EXTRACTING || this == DOWNLOADING || this == MUXING || this == WAITING_UPLOAD || this == UPLOADING

    val isFinished: Boolean
        get() = this == COMPLETED || this == FAILED || this == CANCELLED
}

data class MediaDownloadTask(
    val id: String,
    val url: String,
    val canonicalUrl: String = url,
    val title: String,
    val uploader: String? = null,
    val thumbnailUrl: String? = null,
    val extractorName: String,
    val sourceKind: MediaSourceKind,
    val formatId: String,
    val formatLabel: String,
    val outputExt: String,
    val totalBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val progressPercent: Float = 0f,
    val speedBytesPerSecond: Long = 0L,
    val etaSeconds: Long? = null,
    val status: MediaDownloadStatus,
    val localPath: String? = null,
    val destinationSourceId: String? = null,
    val destinationFolderPath: String = "",
    val autoUploadToCloud: Boolean = false,
    val uploadErrorMessage: String? = null,
    val errorMessage: String? = null,
    val connectionCount: Int = 8,
    val activeConnections: Int = 0,
    val segmentsJson: String? = null,
    val segmentFractions: List<Float> = emptyList(),
    val etag: String? = null,
    val actualSha256: String? = null,
    val replaceExisting: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val completedAt: Long? = null
) {
    val progressFraction: Float
        get() = when {
            status == MediaDownloadStatus.COMPLETED -> 1f
            totalBytes > 0L -> (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
            else -> (progressPercent / 100f).coerceIn(0f, 1f)
        }
}

enum class DuplicateConflictStrategy {
    ASK,
    KEEP_BOTH,
    REPLACE
}

data class DuplicateDownloadConflict(
    val request: MediaDownloadRequest,
    val existingTaskId: String? = null,
    val existingStatus: MediaDownloadStatus? = null,
    val existingLocalPath: String? = null,
    val existingFileName: String,
    val existingSizeBytes: Long = 0L,
    val matchedBySameQuality: Boolean = true
)

data class MediaDownloadRequest(
    val url: String,
    val title: String,
    val uploader: String? = null,
    val thumbnailUrl: String? = null,
    val extractorName: String,
    val sourceKind: MediaSourceKind,
    val formatId: String,
    val formatLabel: String,
    val outputExt: String,
    val estimatedSizeBytes: Long = 0L,
    val destinationSourceId: String? = null,
    val destinationFolderPath: String = "",
    val autoUploadToCloud: Boolean = false,
    val connectionCount: Int = 8,
    val conflictStrategy: DuplicateConflictStrategy = DuplicateConflictStrategy.ASK
)

data class MediaDownloadProgress(
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val percent: Float = 0f,
    val speedBytesPerSecond: Long = 0L,
    val etaSeconds: Long? = null,
    val activeConnections: Int = 0,
    val segmentsJson: String? = null,
    val etag: String? = null,
    val status: MediaDownloadStatus = MediaDownloadStatus.DOWNLOADING
)

data class DownloadedMediaArtifact(
    val stagedFilePath: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long
)

enum class DownloaderEngineState {
    NOT_INSTALLED,
    PREPARING,
    READY,
    UPDATING,
    ERROR
}

data class DownloaderEngineStatus(
    val state: DownloaderEngineState,
    val engineName: String = "Media Engine",
    val version: String? = null,
    val approxSizeMb: Int = 18,
    val supportsMuxing: Boolean = true,
    val updateAvailable: Boolean = false,
    val detailMessage: String? = null
)
