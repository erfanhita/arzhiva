package com.arzhiva.domain.downloader

import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Abstraction for media link extractors and download providers (yt-dlp, direct HTTP, etc.).
 * Adding new engines or sites requires implementing this contract without touching UI or queue storage.
 */
interface MediaDownloaderEngine {

    val engineStatus: StateFlow<DownloaderEngineStatus>

    val hasYouTubeSession: StateFlow<Boolean> get() = MutableStateFlow(false)

    suspend fun refreshStatus(): DownloaderEngineStatus

    suspend fun checkForEngineUpdate(): Boolean = false

    suspend fun saveYouTubeCookies(netscapeCookies: String): AppResult<Unit> =
        AppResult.Failure(AppError.UnsupportedOperation("Not supported"))

    suspend fun readYouTubeCookies(): String? = null

    suspend fun importYouTubeCookiesFromBrowser(): AppResult<String> =
        AppResult.Failure(AppError.UnsupportedOperation("Not supported"))

    suspend fun importYouTubeCookiesFile(filePath: String): AppResult<Unit> =
        AppResult.Failure(AppError.UnsupportedOperation("Not supported"))

    suspend fun clearYouTubeCookies(): AppResult<Unit> = AppResult.Success(Unit)

    suspend fun ensureEngineReady(
        onProgress: (fraction: Float, message: String) -> Unit = { _, _ -> }
    ): AppResult<DownloaderEngineStatus>

    suspend fun updateEngine(
        onProgress: (fraction: Float, message: String) -> Unit = { _, _ -> }
    ): AppResult<DownloaderEngineStatus>

    suspend fun extractInfo(url: String): AppResult<ExtractedMediaInfo>

    suspend fun download(
        task: MediaDownloadTask,
        stagingDirPath: String,
        isCancelled: () -> Boolean,
        onProgress: suspend (MediaDownloadProgress) -> Unit
    ): AppResult<DownloadedMediaArtifact>

    fun cancelTask(taskId: String) {}

    companion object {
        const val YOUTUBE_VERIFICATION_REQUIRED = "YOUTUBE_VERIFICATION_REQUIRED"
    }
}

interface MediaDownloadScheduler {
    fun kick()
    fun cancel(taskId: String)
}

interface MediaDownloadRepository {

    fun observeTasks(): Flow<List<MediaDownloadTask>>

    fun observeActiveCount(): Flow<Int>

    suspend fun getTask(id: String): MediaDownloadTask?

    suspend fun findDuplicate(request: MediaDownloadRequest): DuplicateDownloadConflict?

    suspend fun enqueue(request: MediaDownloadRequest): MediaDownloadTask

    suspend fun enqueueWithStrategy(
        request: MediaDownloadRequest,
        strategy: DuplicateConflictStrategy
    ): MediaDownloadTask

    suspend fun updateTaskUrl(id: String, newUrl: String): Boolean

    fun applySpeedLimitKbps(limitKbps: Int)

    suspend fun pause(id: String)

    suspend fun resume(id: String)

    suspend fun retry(id: String)

    suspend fun cancel(id: String)

    suspend fun clearFinished()

    suspend fun retryCloudUpload(id: String)
}
