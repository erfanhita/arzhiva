package com.arzhiva.core.downloader

import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.common.runCatchingCancellable
import com.arzhiva.core.downloader.pro.DownloadSegment
import com.arzhiva.core.downloader.pro.OkioSpeedLimiter
import com.arzhiva.core.downloader.pro.SegmentedHttpDownloader
import com.arzhiva.core.files.FileNameUtils
import com.arzhiva.domain.downloader.DownloadedMediaArtifact
import com.arzhiva.domain.downloader.ExtractedMediaInfo
import com.arzhiva.domain.downloader.MediaDownloadProgress
import com.arzhiva.domain.downloader.MediaDownloadTask
import com.arzhiva.domain.downloader.MediaFormatOption
import com.arzhiva.domain.downloader.MediaSourceKind
import com.arzhiva.domain.downloader.QualityPreset
import com.arzhiva.domain.downloader.QualityPresetOption
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.head
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.request
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentLength
import io.ktor.http.isSuccess
import io.ktor.utils.io.readAvailable
import java.io.File
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * Resumable multi-connection HTTP range downloader powered by AB Download Manager's
 * Apache-2.0 segmented core ([SegmentedHttpDownloader] + [OkioSpeedLimiter]) with Ktor inspection.
 */
class DirectHttpDownloadEngine {

    val speedLimiter = OkioSpeedLimiter()
    private val segmentedDownloader = SegmentedHttpDownloader(speedLimiter)

    private val client = HttpClient(OkHttp) {
        followRedirects = true
        install(HttpTimeout) {
            connectTimeoutMillis = 20_000
            socketTimeoutMillis = 45_000
        }
    }

    fun cancelTask(taskId: String) {
        segmentedDownloader.cancelTask(taskId)
    }

    fun applySpeedLimitKbps(limitKbps: Int) {
        val bps = if (limitKbps <= 0) 0L else limitKbps.toLong() * 1024L
        speedLimiter.setBytesPerSecond(bps, changeImmediately = true)
    }

    fun decodeSegmentFractions(raw: String?): List<Float> =
        segmentedDownloader.decodeSegmentsState(raw)
            ?.segments
            ?.map(DownloadSegment::progressFraction)
            .orEmpty()

    suspend fun fetchText(url: String): AppResult<String> = runCatchingCancellable {
        val response = client.get(url)
        if (!response.status.isSuccess()) {
            return AppResult.Failure(AppError.TransferFailed("HTTP ${response.status.value}"))
        }
        AppResult.Success(response.bodyAsText())
    }.getOrElse { error ->
        AppResult.Failure(AppError.TransferFailed(error.message ?: "Failed to fetch URL"))
    }

    suspend fun downloadFile(
        url: String,
        target: File,
        onProgress: (Float) -> Unit = {}
    ): AppResult<Unit> = runCatchingCancellable {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, "${target.name}.part")
        client.prepareGet(url).execute { response ->
            if (!response.status.isSuccess()) {
                throw IllegalStateException("HTTP ${response.status.value}")
            }
            val total = response.contentLength() ?: -1L
            val channel = response.bodyAsChannel()
            val buf = ByteArray(IO_BUFFER_BYTES)
            var copied = 0L
            tmp.outputStream().use { out ->
                while (!channel.isClosedForRead) {
                    val n = channel.readAvailable(buf, 0, buf.size)
                    if (n <= 0) break
                    out.write(buf, 0, n)
                    copied += n
                    if (total > 0L) onProgress((copied.toFloat() / total).coerceIn(0f, 1f))
                }
            }
        }
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
        AppResult.Success(Unit)
    }.getOrElse { error ->
        AppResult.Failure(AppError.TransferFailed(error.message ?: "Failed to download file"))
    }

    suspend fun extractInfo(url: String): AppResult<ExtractedMediaInfo> = runCatchingCancellable {
        if (!UrlExtractorUtils.isValidHttpUrl(url)) {
            return AppResult.Failure(AppError.UnsupportedOperation("Invalid HTTP/HTTPS link"))
        }
        val headResp = runCatchingCancellable { client.head(url) }.getOrNull()
        if (headResp != null && (headResp.status == HttpStatusCode.Unauthorized || headResp.status == HttpStatusCode.Forbidden)) {
            return AppResult.Failure(AppError.PermissionDenied("This link requires authorization or access is restricted"))
        }
        if (headResp != null && headResp.status == HttpStatusCode.NotFound) {
            return AppResult.Failure(AppError.NotFound)
        }
        val contentLength = headResp?.contentLength()
        val finalUrl = headResp?.request?.url?.toString() ?: url
        val dispositionName = parseContentDispositionFileName(headResp?.headers?.get(HttpHeaders.ContentDisposition))
        val rawName = dispositionName ?: fileNameFromUrl(finalUrl)
        val ext = rawName.substringAfterLast('.', "").lowercase().ifBlank { "bin" }
        val title = rawName.substringBeforeLast('.').ifBlank { rawName }

        val format = MediaFormatOption(
            formatId = "direct",
            selectorExpression = "direct",
            ext = ext,
            resolutionLabel = "Direct (${ext.uppercase()})",
            fileSizeBytes = contentLength,
            hasVideo = true,
            hasAudio = true,
            isMuxRequired = false
        )
        val preset = QualityPresetOption(
            preset = QualityPreset.HIGHEST,
            formatId = "direct",
            selectorExpression = "direct",
            outputExt = ext,
            title = "Original File (${ext.uppercase()})",
            subtitle = "Direct Server Download",
            estimatedSizeBytes = contentLength,
            isMuxRequired = false
        )
        AppResult.Success(
            ExtractedMediaInfo(
                url = url,
                title = title,
                uploader = runCatching { URI(url).host }.getOrNull(),
                extractorName = "Direct HTTP",
                sourceKind = MediaSourceKind.DIRECT_HTTP,
                presets = listOf(preset),
                formats = listOf(format)
            )
        )
    }.getOrElse { error ->
        AppResult.Failure(AppError.TransferFailed(error.message ?: "Failed to inspect direct link"))
    }

    suspend fun download(
        task: MediaDownloadTask,
        stagingDirPath: String,
        isCancelled: () -> Boolean,
        onProgress: suspend (MediaDownloadProgress) -> Unit
    ): AppResult<DownloadedMediaArtifact> = runCatchingCancellable {
        segmentedDownloader.download(
            taskId = task.id,
            url = task.url,
            title = task.title,
            outputExt = task.outputExt.ifBlank { "mp4" },
            stagingDir = File(stagingDirPath),
            connectionCount = task.connectionCount.coerceIn(1, 16),
            initialSegmentsJson = task.segmentsJson,
            previousEtag = task.etag,
            expectedSizeHint = task.totalBytes,
            isCancelled = isCancelled,
            onProgress = { seg ->
                val encoded = segmentedDownloader.encodeSegmentsState(
                    etag = seg.etag,
                    totalBytes = seg.totalBytes,
                    segments = seg.segments
                )
                onProgress(
                    MediaDownloadProgress(
                        downloadedBytes = seg.downloadedBytes,
                        totalBytes = seg.totalBytes,
                        percent = seg.percent,
                        speedBytesPerSecond = seg.speedBytesPerSecond,
                        etaSeconds = seg.etaSeconds,
                        activeConnections = seg.activeConnections,
                        segmentsJson = encoded,
                        etag = seg.etag,
                        status = seg.status
                    )
                )
            }
        )
    }.getOrElse { error ->
        if (error is kotlinx.coroutines.CancellationException) throw error
        AppResult.Failure(AppError.TransferFailed(error.message ?: "Direct download failed"))
    }

    private fun parseContentDispositionFileName(header: String?): String? {
        if (header.isNullOrBlank()) return null
        val match = Regex("""filename\*?=([^;]+)""", RegexOption.IGNORE_CASE).find(header) ?: return null
        val raw = match.groupValues[1].trim().removePrefix("UTF-8''").removePrefix("utf-8''").trim('"', '\'')
        val decoded = decodePercentEncoded(raw)
        return FileNameUtils.sanitize(decoded).takeIf { it.isNotBlank() }
    }

    private fun fileNameFromUrl(url: String): String {
        val path = runCatching { URI(url).rawPath ?: URI(url).path }.getOrNull().orEmpty()
        val last = path.substringAfterLast('/').takeIf { it.isNotBlank() } ?: "download.bin"
        return FileNameUtils.sanitize(decodePercentEncoded(last))
    }

    private fun decodePercentEncoded(raw: String): String =
        if (raw.contains('%')) {
            runCatching { URLDecoder.decode(raw, StandardCharsets.UTF_8.name()) }.getOrDefault(raw)
        } else {
            raw
        }

    private companion object {
        const val IO_BUFFER_BYTES = 64 * 1024
        const val PROGRESS_INTERVAL_MS = 350L
    }
}
