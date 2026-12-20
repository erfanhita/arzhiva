/*
 * Multi-connection HTTP range downloader with dynamic part splitting & persistent chunk resume,
 * adapted from AB Download Manager (https://github.com/amir1376/ab-download-manager)
 * Copyright (c) amir1376 - Licensed under the Apache License, Version 2.0.
 */
package com.arzhiva.core.downloader.pro

import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.files.FileNameUtils
import com.arzhiva.core.files.MimeTypes
import com.arzhiva.domain.downloader.DownloadedMediaArtifact
import com.arzhiva.domain.downloader.MediaDownloadStatus
import java.io.File
import java.io.RandomAccessFile
import java.net.URI
import java.nio.ByteBuffer
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okio.Buffer

data class SegmentedProbeResult(
    val finalUrl: String,
    val totalBytes: Long,
    val supportsRanges: Boolean,
    val etag: String?,
    val lastModified: String?,
    val suggestedFileName: String?
)

@Serializable
data class PersistedSegmentState(
    val etag: String? = null,
    val totalBytes: Long = 0L,
    val segments: List<DownloadSegment> = emptyList()
)

data class SegmentedProgressUpdate(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val percent: Float,
    val speedBytesPerSecond: Long,
    val etaSeconds: Long?,
    val activeConnections: Int,
    val etag: String?,
    val segments: List<DownloadSegment>,
    val status: MediaDownloadStatus = MediaDownloadStatus.DOWNLOADING
)

/**
 * Multi-connection segmented HTTP downloader using OkHttp + Okio [OkioSpeedLimiter].
 * Supports dynamic part work-stealing ([PartSplitSupport]), persistent byte-offset resume with
 * `ETag`/`If-Range` safety validation, and graceful fallback to single-stream downloads.
 */
class SegmentedHttpDownloader(
    val speedLimiter: OkioSpeedLimiter = OkioSpeedLimiter()
) {
    private val client = OkHttpClient.Builder()
        .dispatcher(
            Dispatcher().apply {
                maxRequests = 64
                maxRequestsPerHost = MAX_CONNECTIONS
            }
        )
        .connectionPool(ConnectionPool(MAX_CONNECTIONS, 5, TimeUnit.MINUTES))
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val activeCalls = ConcurrentHashMap<String, CopyOnWriteArrayList<Call>>()

    fun cancelTask(taskId: String) {
        activeCalls.remove(taskId)?.forEach { call ->
            runCatching { call.cancel() }
        }
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun probe(url: String, customHeaders: Map<String, String> = emptyMap()): AppResult<SegmentedProbeResult> {
        val headReq = Request.Builder()
            .url(url)
            .head()
            .applyHeaders(customHeaders)
            .build()

        val headResult = runCatching {
            client.newCall(headReq).execute().use { resp ->
                if (resp.code == 401 || resp.code == 403) {
                    return AppResult.Failure(AppError.PermissionDenied("Authorization required (HTTP ${resp.code})"))
                }
                if (resp.code == 404) {
                    return AppResult.Failure(AppError.NotFound)
                }
                if (resp.isSuccessful) {
                    val len = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                    val acceptRanges = resp.header("Accept-Ranges")?.equals("bytes", ignoreCase = true) == true
                    val etag = resp.header("ETag") ?: resp.header("Last-Modified")
                    val name = parseContentDisposition(resp.header("Content-Disposition"))
                    return@use SegmentedProbeResult(
                        finalUrl = resp.request.url.toString(),
                        totalBytes = len,
                        supportsRanges = acceptRanges && len > 0L,
                        etag = etag,
                        lastModified = resp.header("Last-Modified"),
                        suggestedFileName = name
                    )
                }
                null
            }
        }.getOrNull()

        if (headResult != null && (headResult.totalBytes > 0L || headResult.supportsRanges)) {
            return AppResult.Success(headResult)
        }

        // Many CDNs ignore HEAD or omit Accept-Ranges on HEAD; probe with bytes=0-0.
        val rangeReq = Request.Builder()
            .url(url)
            .header("Range", "bytes=0-0")
            .applyHeaders(customHeaders)
            .build()

        return runCatching {
            client.newCall(rangeReq).execute().use { resp ->
                when (resp.code) {
                    401, 403 -> return AppResult.Failure(AppError.PermissionDenied("Access denied (HTTP ${resp.code})"))
                    404 -> return AppResult.Failure(AppError.NotFound)
                }
                if (!resp.isSuccessful && resp.code != 206) {
                    return AppResult.Failure(AppError.TransferFailed("HTTP ${resp.code}"))
                }
                val contentRange = resp.header("Content-Range")
                val rangeTotal = parseContentRangeTotal(contentRange)
                val len = rangeTotal ?: resp.header("Content-Length")?.toLongOrNull() ?: -1L
                val supportsRange = resp.code == 206 && (rangeTotal ?: 0L) > 0L
                val etag = resp.header("ETag") ?: resp.header("Last-Modified")
                val name = parseContentDisposition(resp.header("Content-Disposition"))
                AppResult.Success(
                    SegmentedProbeResult(
                        finalUrl = resp.request.url.toString(),
                        totalBytes = len,
                        supportsRanges = supportsRange,
                        etag = etag,
                        lastModified = resp.header("Last-Modified"),
                        suggestedFileName = name
                    )
                )
            }
        }.getOrElse { error ->
            AppResult.Failure(AppError.TransferFailed(error.message ?: "Failed to inspect URL"))
        }
    }

    suspend fun download(
        taskId: String,
        url: String,
        title: String,
        outputExt: String,
        stagingDir: File,
        connectionCount: Int,
        initialSegmentsJson: String?,
        previousEtag: String?,
        expectedSizeHint: Long,
        customHeaders: Map<String, String> = emptyMap(),
        isCancelled: () -> Boolean,
        onProgress: suspend (SegmentedProgressUpdate) -> Unit
    ): AppResult<DownloadedMediaArtifact> = coroutineScope {
        stagingDir.mkdirs()
        val probe = when (val p = probe(url, customHeaders)) {
            is AppResult.Success -> p.value
            is AppResult.Failure -> return@coroutineScope p
        }

        val effectiveUrl = probe.finalUrl
        val totalBytes = probe.totalBytes.takeIf { it > 0L } ?: expectedSizeHint.coerceAtLeast(0L)
        val rawName = probe.suggestedFileName ?: buildFileName(title, outputExt)
        val fileName = FileNameUtils.sanitize(rawName).ifBlank { "download.$outputExt" }
        val finalStageFile = File(stagingDir, fileName)
        val partFile = File(stagingDir, "$fileName.part")

        val etagChanged = !previousEtag.isNullOrBlank() &&
            !probe.etag.isNullOrBlank() &&
            !previousEtag.equals(probe.etag, ignoreCase = false)

        val persisted = initialSegmentsJson
            ?.takeIf { !etagChanged }
            ?.let { runCatching { json.decodeFromString(PersistedSegmentState.serializer(), it) }.getOrNull() }
            ?.takeIf { it.segments.isNotEmpty() && (totalBytes <= 0L || it.totalBytes == totalBytes) }

        val segments = CopyOnWriteArrayList<DownloadSegment>()
        if (persisted != null && partFile.exists() && partFile.length() > 0L) {
            persisted.segments.mapTo(segments) { seg ->
                seg.copy(
                    status = if (seg.isCompleted) SegmentStatus.COMPLETED else SegmentStatus.IDLE
                )
            }
        } else {
            if (partFile.exists()) partFile.delete()
            if (probe.supportsRanges && totalBytes > MIN_PART_SIZE_BYTES) {
                val maxConnections = connectionCount.coerceIn(1, MAX_CONNECTIONS)
                val ranges = splitToRanges(totalBytes, MIN_PART_SIZE_BYTES, maxConnections)
                ranges.forEachIndexed { idx, r ->
                    segments.add(
                        DownloadSegment(
                            index = idx,
                            from = r.first,
                            to = r.last,
                            current = r.first,
                            status = SegmentStatus.IDLE
                        )
                    )
                }
            } else {
                segments.add(
                    DownloadSegment(
                        index = 0,
                        from = 0L,
                        to = totalBytes.takeIf { it > 0L }?.minus(1L),
                        current = 0L,
                        status = SegmentStatus.IDLE
                    )
                )
            }
        }

        if (totalBytes > 0L) {
            RandomAccessFile(partFile, "rw").use { raf ->
                if (raf.length() != totalBytes) {
                    raf.setLength(totalBytes)
                }
            }
        }

        val partSplitLock = Any()
        val activeSplits = CopyOnWriteArrayList<PartSplitSupport>()
        val nextSegmentIndex = AtomicInteger(segments.size)
        val activeWorkers = AtomicInteger(0)
        val totalWindowBytes = AtomicLong(0L)
        val windowStartMs = AtomicLong(System.currentTimeMillis())

        val monitorJob: Job = launch(Dispatchers.IO) {
            while (isActive) {
                delay(PROGRESS_INTERVAL_MS)
                val now = System.currentTimeMillis()
                val elapsedSec = ((now - windowStartMs.get()).coerceAtLeast(1L)) / 1000.0
                val downloaded = segments.sumOf { it.downloadedBytes }
                val windowBytes = totalWindowBytes.get()
                val speed = (windowBytes / elapsedSec).toLong()
                if (now - windowStartMs.get() >= SPEED_WINDOW_MS) {
                    totalWindowBytes.set(0L)
                    windowStartMs.set(now)
                }
                val percent = if (totalBytes > 0L) {
                    (downloaded * 100f / totalBytes).coerceIn(0f, 100f)
                } else 0f
                val eta = if (speed > 0L && totalBytes > downloaded) {
                    (totalBytes - downloaded) / speed
                } else null

                onProgress(
                    SegmentedProgressUpdate(
                        downloadedBytes = downloaded,
                        totalBytes = totalBytes,
                        percent = percent,
                        speedBytesPerSecond = speed,
                        etaSeconds = eta,
                        activeConnections = activeWorkers.get(),
                        etag = probe.etag,
                        segments = segments.map { it.copy() }
                    )
                )
            }
        }

        try {
            val pending = segments.filter { !it.isCompleted }.toMutableList()
            val workerSlots = if (probe.supportsRanges && totalBytes > MIN_PART_SIZE_BYTES) {
                connectionCount.coerceIn(1, MAX_CONNECTIONS)
            } else {
                1
            }

            RandomAccessFile(partFile, "rw").use { raf ->
                val channel = raf.channel
                coroutineScope {
                    val workers = (0 until workerSlots).map {
                        async(Dispatchers.IO) {
                            while (isActive && !isCancelled()) {
                                val nextSeg = synchronized(partSplitLock) {
                                    pending.removeFirstOrNull() ?: stealLargestRemainingSegment(
                                        activeSplits = activeSplits,
                                        nextSegmentIndex = nextSegmentIndex,
                                        allSegments = segments
                                    )
                                } ?: break

                                val splitSupport = PartSplitSupport(
                                    segment = nextSeg,
                                    partEndLock = partSplitLock,
                                    minPartSizeBytes = MIN_PART_SIZE_BYTES
                                )
                                activeSplits.add(splitSupport)
                                activeWorkers.incrementAndGet()
                                nextSeg.status = SegmentStatus.DOWNLOADING
                                try {
                                    downloadSingleSegment(
                                        taskId = taskId,
                                        url = effectiveUrl,
                                        etag = probe.etag,
                                        supportsRanges = probe.supportsRanges && nextSeg.to != null,
                                        splitSupport = splitSupport,
                                        fileChannel = channel,
                                        customHeaders = customHeaders,
                                        isCancelled = isCancelled,
                                        onBytesWritten = { delta -> totalWindowBytes.addAndGet(delta) }
                                    )
                                    nextSeg.status = SegmentStatus.COMPLETED
                                } catch (e: CancellationException) {
                                    nextSeg.status = SegmentStatus.IDLE
                                    throw e
                                } catch (e: Exception) {
                                    nextSeg.status = SegmentStatus.FAILED
                                    throw e
                                } finally {
                                    activeWorkers.decrementAndGet()
                                    activeSplits.remove(splitSupport)
                                }
                            }
                        }
                    }
                    workers.awaitAll()
                }
            }
        } finally {
            monitorJob.cancel()
        }

        if (isCancelled()) {
            val flushedDownloaded = segments.sumOf { it.downloadedBytes }
            val flushedPercent = if (totalBytes > 0L) {
                (flushedDownloaded * 100f / totalBytes).coerceIn(0f, 100f)
            } else 0f
            withContext(NonCancellable) {
                onProgress(
                    SegmentedProgressUpdate(
                        downloadedBytes = flushedDownloaded,
                        totalBytes = totalBytes,
                        percent = flushedPercent,
                        speedBytesPerSecond = 0L,
                        etaSeconds = null,
                        activeConnections = 0,
                        etag = probe.etag,
                        segments = segments.map {
                            it.copy(status = if (it.isCompleted) SegmentStatus.COMPLETED else SegmentStatus.IDLE)
                        },
                        status = MediaDownloadStatus.PAUSED
                    )
                )
            }
            throw CancellationException("Download cancelled or paused")
        }

        val finalDownloaded = segments.sumOf { it.downloadedBytes }
        if (totalBytes > 0L && finalDownloaded < totalBytes && probe.supportsRanges) {
            return@coroutineScope AppResult.Failure(
                AppError.TransferFailed("Incomplete segmented transfer ($finalDownloaded / $totalBytes bytes)")
            )
        }

        if (finalStageFile.exists()) finalStageFile.delete()
        if (!partFile.renameTo(finalStageFile)) {
            partFile.copyTo(finalStageFile, overwrite = true)
            partFile.delete()
        }
        val finalSize = finalStageFile.length()
        if (finalSize <= 0L) {
            return@coroutineScope AppResult.Failure(AppError.TransferFailed("Downloaded file is empty"))
        }

        onProgress(
            SegmentedProgressUpdate(
                downloadedBytes = finalSize,
                totalBytes = finalSize,
                percent = 100f,
                speedBytesPerSecond = 0L,
                etaSeconds = 0L,
                activeConnections = 0,
                etag = probe.etag,
                segments = segments.map { it.copy(status = SegmentStatus.COMPLETED) },
                status = MediaDownloadStatus.DOWNLOADING
            )
        )

        val ext = fileName.substringAfterLast('.', outputExt).lowercase()
        val mime = MimeTypes.byExtension[ext] ?: MimeTypes.GENERIC
        AppResult.Success(
            DownloadedMediaArtifact(
                stagedFilePath = finalStageFile.absolutePath,
                fileName = fileName,
                mimeType = mime,
                sizeBytes = finalSize
            )
        )
    }

    private fun downloadSingleSegment(
        taskId: String,
        url: String,
        etag: String?,
        supportsRanges: Boolean,
        splitSupport: PartSplitSupport,
        fileChannel: java.nio.channels.FileChannel,
        customHeaders: Map<String, String>,
        isCancelled: () -> Boolean,
        onBytesWritten: (Long) -> Unit
    ) {
        val segment = splitSupport.segment
        var retries = 0
        while (!isCancelled()) {
            val startAt = segment.current
            val endAt = segment.to
            if (endAt != null && startAt > endAt) return

            val reqBuilder = Request.Builder().url(url).applyHeaders(customHeaders)
            if (supportsRanges && endAt != null) {
                reqBuilder.header("Range", "bytes=$startAt-$endAt")
                if (!etag.isNullOrBlank() && startAt > segment.from) {
                    reqBuilder.header("If-Range", etag)
                }
            }

            try {
                val call = client.newCall(reqBuilder.build())
                val taskCalls = activeCalls.getOrPut(taskId) { CopyOnWriteArrayList() }
                taskCalls.add(call)
                try {
                    call.execute().use { resp ->
                        validateSegmentResponse(resp, expectsPartial = supportsRanges && startAt > 0L)
                        val body = resp.body
                        val throttled = speedLimiter.wrap(body.source())
                        val okioBuf = Buffer()
                        val tempBytes = ByteArray(IO_BUFFER_BYTES)

                        throttled.use { source ->
                            while (!isCancelled()) {
                                val allowed = if (supportsRanges && segment.to != null) {
                                    splitSupport.howMuchCanRead(IO_BUFFER_BYTES.toLong()).toInt()
                                } else {
                                    IO_BUFFER_BYTES
                                }
                                if (supportsRanges && segment.to != null && allowed <= 0) {
                                    return
                                }
                                val read = source.read(okioBuf, allowed.toLong())
                                if (read <= 0L) break

                                val count = read.toInt()
                                var offset = 0
                                while (offset < count) {
                                    val chunk = okioBuf.read(tempBytes, offset, count - offset)
                                    if (chunk <= 0) break
                                    offset += chunk
                                }
                                val writePos = segment.current
                                val byteBuf = ByteBuffer.wrap(tempBytes, 0, offset)
                                var writtenPos = writePos
                                while (byteBuf.hasRemaining()) {
                                    writtenPos += fileChannel.write(byteBuf, writtenPos)
                                }
                                segment.current = writePos + offset
                                onBytesWritten(offset.toLong())
                            }
                        }
                        if (!supportsRanges || segment.to == null || segment.current > segment.to!!) {
                            return
                        }
                    }
                } finally {
                    taskCalls.remove(call)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isCancelled()) throw CancellationException("Download cancelled or paused")
                retries++
                if (retries > MAX_SEGMENT_RETRIES || !supportsRanges) {
                    throw e
                }
                Thread.sleep(500L * retries)
            }
        }
    }

    private fun validateSegmentResponse(resp: Response, expectsPartial: Boolean) {
        if (resp.code == 401 || resp.code == 403 || resp.code == 410) {
            throw IllegalStateException("Link expired or unauthorized (HTTP ${resp.code}) — use Update Link to resume")
        }
        if (resp.code == 412) {
            throw IllegalStateException("Remote file changed on server (ETag mismatch)")
        }
        if (!resp.isSuccessful && resp.code != 206) {
            throw IllegalStateException("HTTP ${resp.code}: ${resp.message}")
        }
        if (expectsPartial && resp.code != 206) {
            throw IllegalStateException("Server did not honor byte-range resume")
        }
    }

    private fun stealLargestRemainingSegment(
        activeSplits: List<PartSplitSupport>,
        nextSegmentIndex: AtomicInteger,
        allSegments: MutableList<DownloadSegment>
    ): DownloadSegment? {
        val candidate = activeSplits
            .filter { it.canSplit() }
            .maxByOrNull { it.segment.remainingLength ?: 0L }
            ?: return null
        val stolen = candidate.splitSegment(nextSegmentIndex.getAndIncrement()) ?: return null
        allSegments.add(stolen)
        return stolen
    }

    fun encodeSegmentsState(etag: String?, totalBytes: Long, segments: List<DownloadSegment>): String =
        json.encodeToString(
            PersistedSegmentState.serializer(),
            PersistedSegmentState(etag = etag, totalBytes = totalBytes, segments = segments)
        )

    fun decodeSegmentsState(raw: String?): PersistedSegmentState? =
        raw?.takeIf { it.isNotBlank() }?.let {
            runCatching { json.decodeFromString(PersistedSegmentState.serializer(), it) }.getOrNull()
        }

    private fun Request.Builder.applyHeaders(headers: Map<String, String>): Request.Builder {
        headers.forEach { (k, v) -> if (k.isNotBlank() && v.isNotBlank()) header(k, v) }
        return this
    }

    private fun parseContentRangeTotal(header: String?): Long? {
        if (header.isNullOrBlank()) return null
        val slash = header.substringAfterLast('/').trim()
        return slash.toLongOrNull()
    }

    private fun parseContentDisposition(header: String?): String? {
        if (header.isNullOrBlank()) return null
        val match = Regex("""filename\*?=([^;]+)""", RegexOption.IGNORE_CASE).find(header) ?: return null
        val raw = match.groupValues[1].trim().removePrefix("UTF-8''").trim('"', '\'')
        return raw.takeIf { it.isNotBlank() }
    }

    private fun buildFileName(title: String, ext: String): String {
        val clean = FileNameUtils.sanitize(title).ifBlank { "download" }
        val cleanExt = ext.ifBlank { "bin" }
        return if (clean.endsWith(".$cleanExt", ignoreCase = true)) clean else "$clean.$cleanExt"
    }

    companion object {
        private const val MIN_PART_SIZE_BYTES = 512L * 1024L
        private const val MAX_CONNECTIONS = 16
        private const val IO_BUFFER_BYTES = 128 * 1024
        private const val MAX_SEGMENT_RETRIES = 3
        private const val PROGRESS_INTERVAL_MS = 350L
        private const val SPEED_WINDOW_MS = 1800L
    }
}
