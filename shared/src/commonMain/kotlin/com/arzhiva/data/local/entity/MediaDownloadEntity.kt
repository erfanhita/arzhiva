package com.arzhiva.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.arzhiva.domain.downloader.MediaDownloadStatus
import com.arzhiva.domain.downloader.MediaSourceKind

@Entity(
    tableName = "media_downloads",
    indices = [Index("status"), Index("createdAt"), Index("canonicalUrl")]
)
data class MediaDownloadEntity(
    @PrimaryKey val id: String,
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
    val etag: String? = null,
    val actualSha256: String? = null,
    val replaceExisting: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val completedAt: Long? = null
)
