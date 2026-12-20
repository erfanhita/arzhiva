package com.arzhiva.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.arzhiva.data.local.entity.MediaDownloadEntity
import com.arzhiva.domain.downloader.MediaDownloadStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaDownloadDao {

    @Query("SELECT * FROM media_downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<MediaDownloadEntity>>

    @Query(
        "SELECT COUNT(*) FROM media_downloads " +
            "WHERE status IN ('QUEUED', 'EXTRACTING', 'DOWNLOADING', 'MUXING', 'WAITING_UPLOAD', 'UPLOADING')"
    )
    fun observeActiveCount(): Flow<Int>

    @Query(
        "SELECT * FROM media_downloads " +
            "WHERE status IN ('QUEUED', 'EXTRACTING', 'DOWNLOADING', 'MUXING', 'WAITING_UPLOAD', 'UPLOADING') " +
            "ORDER BY createdAt ASC"
    )
    suspend fun listRunnable(): List<MediaDownloadEntity>

    @Query(
        "SELECT * FROM media_downloads " +
            "WHERE status IN ('QUEUED', 'WAITING_UPLOAD') " +
            "ORDER BY createdAt ASC LIMIT 1"
    )
    suspend fun nextPending(): MediaDownloadEntity?

    @Query(
        "SELECT * FROM media_downloads " +
            "WHERE status IN ('QUEUED', 'WAITING_UPLOAD') " +
            "ORDER BY createdAt ASC LIMIT :limit"
    )
    suspend fun nextPendingBatch(limit: Int): List<MediaDownloadEntity>

    @Query("SELECT * FROM media_downloads WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MediaDownloadEntity?

    @Query(
        "SELECT * FROM media_downloads " +
            "WHERE (canonicalUrl = :canonicalUrl OR url = :rawUrl) " +
            "AND status != 'CANCELLED' " +
            "ORDER BY updatedAt DESC"
    )
    suspend fun findByUrl(canonicalUrl: String, rawUrl: String): List<MediaDownloadEntity>

    @Query("DELETE FROM media_downloads WHERE id = :id")
    suspend fun deleteById(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: MediaDownloadEntity)

    @Query(
        "UPDATE media_downloads SET " +
            "status = CASE WHEN status IN ('PAUSED', 'CANCELLED') THEN status ELSE :status END, " +
            "downloadedBytes = :downloadedBytes, " +
            "totalBytes = CASE WHEN :totalBytes > 0 THEN :totalBytes ELSE totalBytes END, " +
            "progressPercent = :progressPercent, " +
            "speedBytesPerSecond = :speedBytesPerSecond, " +
            "etaSeconds = :etaSeconds, " +
            "activeConnections = :activeConnections, " +
            "segmentsJson = COALESCE(:segmentsJson, segmentsJson), " +
            "etag = COALESCE(:etag, etag), " +
            "updatedAt = :updatedAt " +
            "WHERE id = :id"
    )
    suspend fun updateProgress(
        id: String,
        status: MediaDownloadStatus,
        downloadedBytes: Long,
        totalBytes: Long,
        progressPercent: Float,
        speedBytesPerSecond: Long,
        etaSeconds: Long?,
        activeConnections: Int = 0,
        segmentsJson: String? = null,
        etag: String? = null,
        updatedAt: Long
    )

    @Query("UPDATE media_downloads SET url = :newUrl, status = 'QUEUED', errorMessage = NULL, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateSourceUrlAndRequeue(id: String, newUrl: String, updatedAt: Long)

    @Query("UPDATE media_downloads SET actualSha256 = :sha256 WHERE id = :id")
    suspend fun updateActualSha256(id: String, sha256: String?)

    @Query(
        "UPDATE media_downloads SET status = :status, errorMessage = :errorMessage, updatedAt = :updatedAt WHERE id = :id"
    )
    suspend fun updateStatus(
        id: String,
        status: MediaDownloadStatus,
        errorMessage: String?,
        updatedAt: Long
    )

    @Query(
        "UPDATE media_downloads SET " +
            "status = :status, " +
            "localPath = :localPath, " +
            "totalBytes = CASE WHEN :sizeBytes > 0 THEN :sizeBytes ELSE totalBytes END, " +
            "downloadedBytes = CASE WHEN :sizeBytes > 0 THEN :sizeBytes ELSE downloadedBytes END, " +
            "progressPercent = 100.0, " +
            "speedBytesPerSecond = 0, " +
            "etaSeconds = 0, " +
            "errorMessage = NULL, " +
            "uploadErrorMessage = :uploadErrorMessage, " +
            "updatedAt = :updatedAt, " +
            "completedAt = :completedAt " +
            "WHERE id = :id"
    )
    suspend fun markFinished(
        id: String,
        status: MediaDownloadStatus,
        localPath: String,
        sizeBytes: Long,
        uploadErrorMessage: String?,
        updatedAt: Long,
        completedAt: Long?
    )

    @Query(
        "UPDATE media_downloads SET status = 'QUEUED', speedBytesPerSecond = 0, etaSeconds = NULL, updatedAt = :updatedAt " +
            "WHERE status IN ('EXTRACTING', 'DOWNLOADING', 'MUXING')"
    )
    suspend fun resetInterruptedDownloads(updatedAt: Long)

    @Query(
        "UPDATE media_downloads SET status = 'WAITING_UPLOAD', updatedAt = :updatedAt " +
            "WHERE status = 'UPLOADING'"
    )
    suspend fun resetInterruptedUploads(updatedAt: Long)

    @Query("DELETE FROM media_downloads WHERE status IN ('COMPLETED', 'FAILED', 'CANCELLED')")
    suspend fun clearFinished()
}
