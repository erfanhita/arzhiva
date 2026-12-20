package com.arzhiva.core.downloader

import android.content.Context
import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.common.SafeLog
import com.arzhiva.core.common.runCatchingCancellable
import com.arzhiva.core.files.FileNameUtils
import com.arzhiva.core.files.MimeTypes
import com.arzhiva.domain.downloader.DownloadedMediaArtifact
import com.arzhiva.domain.downloader.DownloaderEngineState
import com.arzhiva.domain.downloader.DownloaderEngineStatus
import com.arzhiva.domain.downloader.ExtractedMediaInfo
import com.arzhiva.domain.downloader.MediaDownloadProgress
import com.arzhiva.domain.downloader.MediaDownloadStatus
import com.arzhiva.domain.downloader.MediaDownloadTask
import com.arzhiva.domain.downloader.MediaDownloaderEngine
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Android [MediaDownloaderEngine] backed by `youtubedl-android` (`yt-dlp`) + native
 * [AndroidMediaMuxer] for FFmpeg-free 1080p/4K muxing, plus [DirectHttpDownloadEngine] for
 * direct file links.
 */
class AndroidMediaDownloaderEngine(
    private val context: Context,
    private val directHttpEngine: DirectHttpDownloadEngine
) : MediaDownloaderEngine {

    private val engineMutex = Mutex()
    private var initialized = false
    private val extractCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, ExtractedMediaInfo>>()

    private val _engineStatus = MutableStateFlow(initialStatus())
    override val engineStatus: StateFlow<DownloaderEngineStatus> = _engineStatus.asStateFlow()

    private fun cookiesFile(): File = File(context.noBackupFilesDir, "arzhiva_yt_cookies.txt")

    private val _hasYouTubeSession = MutableStateFlow(
        cookiesFile().let { it.exists() && it.length() > 0L }
    )
    override val hasYouTubeSession: StateFlow<Boolean> = _hasYouTubeSession.asStateFlow()

    private fun activeCookiesFile(): File? =
        cookiesFile().takeIf { it.exists() && it.length() > 0L }

    /**
     * Creates an isolated per-process copy of canonicalized YouTube cookies so `yt-dlp`
     * never races or mutates the persisted [cookiesFile] during parallel video/audio downloads.
     */
    private fun createTempCookiesCopy(): File? {
        val raw = activeCookiesFile()?.runCatching { readText(Charsets.UTF_8) }?.getOrNull() ?: return null
        val canonical = NetscapeCookieFormatter.normalizeAndValidateNetscape(raw) ?: raw
        return runCatching {
            File.createTempFile("arzhiva_yt_req_", ".txt", context.cacheDir).apply {
                writeText(canonical, Charsets.UTF_8)
                setReadable(false, false)
                setReadable(true, true)
                setWritable(false, false)
                setWritable(true, true)
            }
        }.getOrNull()
    }

    override suspend fun saveYouTubeCookies(netscapeCookies: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        val normalized = NetscapeCookieFormatter.normalizeAndValidateNetscape(netscapeCookies)
            ?: return@withContext AppResult.Failure(
                AppError.UnsupportedOperation("No valid YouTube sign-in cookies found")
            )
        runCatchingCancellable {
            val file = cookiesFile()
            file.parentFile?.mkdirs()
            file.writeText(normalized, Charsets.UTF_8)
            file.setReadable(false, false)
            file.setReadable(true, true)
            file.setWritable(false, false)
            file.setWritable(true, true)
            extractCache.clear()
            _hasYouTubeSession.value = true
            AppResult.Success(Unit)
        }.getOrElse { err ->
            AppResult.Failure(AppError.TransferFailed(err.message ?: "Failed to save YouTube session"))
        }
    }

    override suspend fun readYouTubeCookies(): String? = withContext(Dispatchers.IO) {
        activeCookiesFile()?.runCatching { readText(Charsets.UTF_8) }?.getOrNull()?.takeIf { it.isNotBlank() }
    }

    override suspend fun importYouTubeCookiesFile(filePath: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        val raw = runCatching { File(filePath).readText(Charsets.UTF_8) }.getOrNull()
            ?: return@withContext AppResult.Failure(AppError.NotFound)
        saveYouTubeCookies(raw)
    }

    override suspend fun clearYouTubeCookies(): AppResult<Unit> = withContext(Dispatchers.IO) {
        runCatching { cookiesFile().delete() }
        extractCache.clear()
        _hasYouTubeSession.value = false
        AppResult.Success(Unit)
    }

    private fun markerFile(): File = File(context.noBackupFilesDir, "arzhiva_ytdlp_ready.marker")
    private fun autoUpdateStampFile(): File = File(context.noBackupFilesDir, "arzhiva_ytdlp_autoupdate_ts.txt")
    private fun updateCacheFile(): File = File(context.noBackupFilesDir, "arzhiva_dl_update_check.txt")

    private fun resolveInstalledYtDlpVersion(): String? {
        val fromPrefs = runCatching { YoutubeDL.getInstance().version(context.applicationContext) }
            .getOrNull()?.trim()?.takeIf { it.isNotBlank() }
        if (fromPrefs != null) return fromPrefs
        return runCatching {
            val req = YoutubeDLRequest(emptyList()).apply { addOption("--version") }
            YoutubeDL.getInstance().execute(req).out.trim().lineSequence().firstOrNull()?.trim()
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    private fun summarizeErrorLines(raw: String?): String {
        val lines = raw.orEmpty().lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toList()
        val errors = lines.filter { it.contains("ERROR", ignoreCase = true) }.takeLast(3)
        val warnings = lines.filter { it.contains("WARNING", ignoreCase = true) }.takeLast(2)
        return (errors + warnings).joinToString(" | ")
            .ifBlank { lines.lastOrNull().orEmpty() }
    }

    private fun initialStatus(): DownloaderEngineStatus {
        val ready = markerFile().exists()
        val version = markerFile().takeIf { it.exists() }?.runCatching { readText().trim() }?.getOrNull()
            ?.takeIf { it.isNotBlank() }
        return DownloaderEngineStatus(
            state = if (ready) DownloaderEngineState.READY else DownloaderEngineState.NOT_INSTALLED,
            engineName = "Media Engine",
            version = version,
            approxSizeMb = 18,
            supportsMuxing = true,
            updateAvailable = false
        )
    }

    override suspend fun refreshStatus(): DownloaderEngineStatus {
        val current = initialStatus()
        _engineStatus.value = current
        return current
    }

    override suspend fun checkForEngineUpdate(): Boolean {
        val current = refreshStatus()
        if (current.state != DownloaderEngineState.READY) return false
        val hasUpdate = EngineReleaseChecker.isUpdateAvailable(
            installedVersion = current.version,
            cacheFile = updateCacheFile()
        )
        _engineStatus.value = _engineStatus.value.copy(updateAvailable = hasUpdate)
        return hasUpdate
    }

    override suspend fun ensureEngineReady(
        onProgress: (fraction: Float, message: String) -> Unit
    ): AppResult<DownloaderEngineStatus> = engineMutex.withLock {
        if (initialized && markerFile().exists()) {
            val status = _engineStatus.value
            if (status.state == DownloaderEngineState.READY) {
                return AppResult.Success(status)
            }
        }
        _engineStatus.value = _engineStatus.value.copy(
            state = DownloaderEngineState.PREPARING,
            detailMessage = "Preparing media engine..."
        )
        onProgress(0.25f, "Preparing media engine...")

        return withContext(Dispatchers.IO) {
            runCatchingCancellable {
                YoutubeDL.getInstance().init(context.applicationContext)
                initialized = true
                onProgress(0.85f, "Finalizing media engine...")
                var version = resolveInstalledYtDlpVersion()
                if (version == null || version < "2026.") {
                    val lastAttempt = autoUpdateStampFile().takeIf { it.isFile }
                        ?.runCatching { readText().trim().toLongOrNull() }?.getOrNull() ?: 0L
                    val now = System.currentTimeMillis()
                    if (now - lastAttempt > 24L * 60L * 60L * 1000L) {
                        runCatching {
                            autoUpdateStampFile().parentFile?.mkdirs()
                            autoUpdateStampFile().writeText(now.toString())
                        }
                        android.util.Log.i(TAG, "Bundled yt-dlp ($version) is outdated; attempting one-time STABLE update...")
                        onProgress(0.9f, "Updating media engine...")
                        runCatching {
                            YoutubeDL.getInstance().updateYoutubeDL(
                                context.applicationContext,
                                YoutubeDL.UpdateChannel.STABLE
                            )
                        }.onFailure { err ->
                            android.util.Log.w(TAG, "One-time yt-dlp update failed: ${err.message}")
                        }
                        version = resolveInstalledYtDlpVersion()
                    }
                }
                android.util.Log.i(TAG, "yt-dlp version=${version.orEmpty()}")
                markerFile().parentFile?.mkdirs()
                markerFile().writeText(version.orEmpty())
                val ready = DownloaderEngineStatus(
                    state = DownloaderEngineState.READY,
                    engineName = "Media Engine",
                    version = version,
                    approxSizeMb = 18,
                    supportsMuxing = true,
                    updateAvailable = false,
                    detailMessage = null
                )
                _engineStatus.value = ready
                onProgress(1f, "Ready")
                AppResult.Success(ready)
            }.getOrElse { error ->
                SafeLog.w(TAG, "Failed to initialize media engine", error)
                val failed = DownloaderEngineStatus(
                    state = DownloaderEngineState.ERROR,
                    engineName = "Media Engine",
                    approxSizeMb = 18,
                    supportsMuxing = true,
                    detailMessage = error.message ?: "Could not initialize media engine"
                )
                _engineStatus.value = failed
                AppResult.Failure(AppError.Unknown(failed.detailMessage))
            }
        }
    }

    override suspend fun updateEngine(
        onProgress: (fraction: Float, message: String) -> Unit
    ): AppResult<DownloaderEngineStatus> {
        val ready = ensureEngineReady(onProgress)
        if (ready is AppResult.Failure) return ready

        return engineMutex.withLock {
            _engineStatus.value = _engineStatus.value.copy(
                state = DownloaderEngineState.UPDATING,
                detailMessage = "Updating media engine..."
            )
            onProgress(0.3f, "Downloading media update...")

            withContext(Dispatchers.IO) {
                runCatchingCancellable {
                    YoutubeDL.getInstance().updateYoutubeDL(
                        context.applicationContext,
                        YoutubeDL.UpdateChannel.STABLE
                    )
                    val version = resolveInstalledYtDlpVersion()
                    markerFile().writeText(version.orEmpty())
                    EngineReleaseChecker.clearCachedUpdateFlag(updateCacheFile(), version)
                    val updated = DownloaderEngineStatus(
                        state = DownloaderEngineState.READY,
                        engineName = "Media Engine",
                        version = version,
                        approxSizeMb = 18,
                        supportsMuxing = true,
                        updateAvailable = false,
                        detailMessage = null
                    )
                    _engineStatus.value = updated
                    onProgress(1f, "Up to date")
                    AppResult.Success(updated)
                }.getOrElse { error ->
                    val errStatus = _engineStatus.value.copy(
                        state = DownloaderEngineState.READY,
                        detailMessage = error.message ?: "Update failed; existing version kept"
                    )
                    _engineStatus.value = errStatus
                    AppResult.Failure(AppError.TransferFailed(error.message ?: "Failed to update media engine"))
                }
            }
        }
    }

    override suspend fun extractInfo(url: String): AppResult<ExtractedMediaInfo> {
        val normalizedUrl = url.trim()
        if (!UrlExtractorUtils.isValidHttpUrl(normalizedUrl)) {
            return AppResult.Failure(AppError.UnsupportedOperation("Please enter a valid http:// or https:// link"))
        }
        if (UrlExtractorUtils.isLikelyDirectFileUrl(normalizedUrl)) {
            return directHttpEngine.extractInfo(normalizedUrl)
        }
        val cached = extractCache[normalizedUrl]
        if (cached != null && System.currentTimeMillis() - cached.first < EXTRACT_CACHE_TTL_MS) {
            android.util.Log.i(TAG, "extractInfo cache hit (0ms)")
            return AppResult.Success(cached.second)
        }
        val initStart = System.currentTimeMillis()
        val ready = ensureEngineReady()
        if (ready is AppResult.Failure) return ready
        android.util.Log.i(TAG, "ensureEngineReady took ${System.currentTimeMillis() - initStart}ms")

        return withContext(Dispatchers.IO) {
            val hasCookies = activeCookiesFile() != null
            val fastAttempt = isYouTubeUrl(normalizedUrl) && !hasCookies
            if (fastAttempt) {
                val fastRes = runCatchingCancellable {
                    executeExtractRequest(normalizedUrl, youtubeFastClient = true)
                }.getOrNull()
                if (fastRes is AppResult.Success &&
                    (fastRes.value.formats.size > 1 || fastRes.value.formats.any { (it.height ?: 0) >= 720 })
                ) {
                    extractCache[normalizedUrl] = System.currentTimeMillis() to fastRes.value
                    return@withContext fastRes
                }
            }

            runCatchingCancellable {
                val primary = executeExtractRequest(normalizedUrl, youtubeFastClient = false)
                if (primary is AppResult.Failure && hasCookies && isYouTubeUrl(normalizedUrl)) {
                    android.util.Log.w(TAG, "extractInfo with cookies failed; retrying with fallback clients")
                    executeExtractRequest(
                        normalizedUrl = normalizedUrl,
                        youtubeFastClient = false,
                        youtubeCookieFallbackClient = true
                    )
                } else {
                    primary
                }
            }.getOrElse { error ->
                val mapped = mapYtDlpError(error.message, "Could not inspect this link")
                if (hasCookies && isYouTubeUrl(normalizedUrl)) {
                    android.util.Log.w(TAG, "extractInfo threw with cookies; retrying with fallback clients")
                    runCatchingCancellable {
                        executeExtractRequest(
                            normalizedUrl = normalizedUrl,
                            youtubeFastClient = false,
                            youtubeCookieFallbackClient = true
                        )
                    }.getOrElse { err2 ->
                        AppResult.Failure(mapYtDlpError(err2.message, "Could not inspect this link"))
                    }
                } else {
                    AppResult.Failure(mapped)
                }
            }.also { res ->
                if (res is AppResult.Success && res.value.formats.isNotEmpty()) {
                    extractCache[normalizedUrl] = System.currentTimeMillis() to res.value
                }
            }
        }
    }

    private fun executeExtractRequest(
        normalizedUrl: String,
        youtubeFastClient: Boolean,
        youtubeCookieFallbackClient: Boolean = false
    ): AppResult<ExtractedMediaInfo> {
        val startedMs = System.currentTimeMillis()
        val tempCookies = if (activeCookiesFile() != null) createTempCookiesCopy() else null
        try {
            val request = YoutubeDLRequest(normalizedUrl).apply {
                addOption("--dump-single-json")
                if (!youtubeCookieFallbackClient) {
                    addOption("--no-warnings")
                }
                addOption("--no-playlist")
                addOption("--skip-download")
                addOption("--no-check-formats")
                addOption("--no-write-subs")
                addOption("--no-write-auto-subs")
                addOption("--force-ipv4")
                addOption("--socket-timeout", "15")
                if (tempCookies != null) {
                    addOption("--cookies", tempCookies.absolutePath)
                    if (youtubeCookieFallbackClient) {
                        addOption("--extractor-args", "youtube:player_client=web_safari,tv_downgraded,mweb;skip=translated_subs")
                    }
                } else if (youtubeFastClient) {
                    addOption("--extractor-args", "youtube:player_client=android_vr,android_sdkless;skip=hls,translated_subs")
                }
            }
            val response = YoutubeDL.getInstance().execute(request)
            android.util.Log.i(TAG, "extractInfo(fast=$youtubeFastClient, fallback=$youtubeCookieFallbackClient) took ${System.currentTimeMillis() - startedMs}ms")
            val out = response.out
            if (out.isBlank()) {
                val errSummary = summarizeErrorLines(response.err)
                android.util.Log.w(TAG, "extractInfo(fallback=$youtubeCookieFallbackClient) failed: $errSummary")
                return AppResult.Failure(
                    mapYtDlpError(response.err, "Could not inspect this link")
                )
            }
            return AppResult.Success(
                YtDlpJsonParser.parse(
                    rawJson = out,
                    fallbackUrl = normalizedUrl,
                    supportsSeparateMuxing = true
                )
            )
        } finally {
            runCatching { tempCookies?.delete() }
        }
    }

    private fun isYouTubeUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("youtube.com/") ||
            lower.contains("youtu.be/") ||
            lower.contains("music.youtube.com/") ||
            lower.contains("youtube-nocookie.com/")
    }

    override suspend fun download(
        task: MediaDownloadTask,
        stagingDirPath: String,
        isCancelled: () -> Boolean,
        onProgress: suspend (MediaDownloadProgress) -> Unit
    ): AppResult<DownloadedMediaArtifact> {
        val ready = ensureEngineReady()
        if (ready is AppResult.Failure) return ready

        val stageDir = File(stagingDirPath).apply { mkdirs() }
        val cleanBase = FileNameUtils.sanitize(task.title).ifBlank { "video" }
        val ext = task.outputExt.ifBlank { "mp4" }
        val finalFileName = if (cleanBase.endsWith(".$ext", ignoreCase = true)) cleanBase else "$cleanBase.$ext"

        return withContext(Dispatchers.IO) {
            val split = splitSelector(task.formatId)
            if (split != null) {
                downloadAndMux(
                    task = task,
                    videoSelector = split.first,
                    audioSelector = split.second,
                    stageDir = stageDir,
                    finalFileName = finalFileName,
                    isCancelled = isCancelled,
                    onProgress = onProgress
                )
            } else {
                downloadSingleStream(
                    task = task,
                    selector = task.formatId,
                    stageDir = stageDir,
                    finalFileName = finalFileName,
                    isCancelled = isCancelled,
                    onProgress = onProgress
                )
            }
        }
    }

    override fun cancelTask(taskId: String) {
        runCatching { YoutubeDL.getInstance().destroyProcessById(taskId) }
        runCatching { YoutubeDL.getInstance().destroyProcessById("${taskId}_v") }
        runCatching { YoutubeDL.getInstance().destroyProcessById("${taskId}_a") }
    }

    private suspend fun downloadAndMux(
        task: MediaDownloadTask,
        videoSelector: String,
        audioSelector: String,
        stageDir: File,
        finalFileName: String,
        isCancelled: () -> Boolean,
        onProgress: suspend (MediaDownloadProgress) -> Unit
    ): AppResult<DownloadedMediaArtifact> {
        val videoDir = File(stageDir, "v").apply { mkdirs() }
        val audioDir = File(stageDir, "a").apply { mkdirs() }

        val videoEstimate = (task.totalBytes * 0.85f).toLong().coerceAtLeast(0L)
        val audioEstimate = (task.totalBytes - videoEstimate).coerceAtLeast(0L)
        val videoPctX10 = AtomicInteger(0)
        val audioPctX10 = AtomicInteger(0)
        val videoBytes = AtomicLong(0L)
        val audioBytes = AtomicLong(0L)
        val videoSpeed = AtomicLong(0L)
        val audioSpeed = AtomicLong(0L)
        val videoEta = AtomicLong(-1L)
        val audioEta = AtomicLong(-1L)

        suspend fun emitCombinedProgress() {
            val vPct = videoPctX10.get() / 10f
            val aPct = audioPctX10.get() / 10f
            val pct = (vPct * 0.80f + aPct * 0.14f).coerceIn(0f, 94f)
            val totalDownloaded = videoBytes.get() + audioBytes.get()
            val eta = maxOf(videoEta.get(), audioEta.get()).takeIf { it >= 0L }
            onProgress(
                MediaDownloadProgress(
                    downloadedBytes = totalDownloaded,
                    totalBytes = task.totalBytes,
                    percent = pct,
                    speedBytesPerSecond = videoSpeed.get() + audioSpeed.get(),
                    etaSeconds = eta,
                    status = MediaDownloadStatus.DOWNLOADING
                )
            )
        }

        val (videoRes, audioRes) = coroutineScope {
            val videoJob = async(Dispatchers.IO) {
                executeYtDlpDownload(
                    processId = "${task.id}_v",
                    url = task.url,
                    selector = videoSelector,
                    outputTemplate = File(videoDir, "video.%(ext)s").absolutePath,
                    isCancelled = isCancelled,
                    progressScale = 1f,
                    progressOffset = 0f,
                    estimatedTotalBytes = videoEstimate,
                    onProgress = { p ->
                        videoPctX10.set((p.percent * 10).toInt())
                        videoBytes.set(p.downloadedBytes)
                        videoSpeed.set(p.speedBytesPerSecond)
                        videoEta.set(p.etaSeconds ?: -1L)
                        emitCombinedProgress()
                    }
                )
            }
            val audioJob = async(Dispatchers.IO) {
                executeYtDlpDownload(
                    processId = "${task.id}_a",
                    url = task.url,
                    selector = audioSelector,
                    outputTemplate = File(audioDir, "audio.%(ext)s").absolutePath,
                    isCancelled = isCancelled,
                    progressScale = 1f,
                    progressOffset = 0f,
                    estimatedTotalBytes = audioEstimate,
                    onProgress = { p ->
                        audioPctX10.set((p.percent * 10).toInt())
                        audioBytes.set(p.downloadedBytes)
                        audioSpeed.set(p.speedBytesPerSecond)
                        audioEta.set(p.etaSeconds ?: -1L)
                        emitCombinedProgress()
                    }
                )
            }
            videoJob.await() to audioJob.await()
        }

        if (videoRes is AppResult.Failure || audioRes is AppResult.Failure) {
            if (isCancelled()) {
                return videoRes as? AppResult.Failure ?: audioRes as AppResult.Failure
            }
            // Fallback to best pre-merged single stream when split tracks are unavailable on the host.
            videoDir.deleteRecursively()
            audioDir.deleteRecursively()
            val fallbackSelector = fallbackSingleSelector(videoSelector)
            return downloadSingleStream(
                task = task,
                selector = fallbackSelector,
                stageDir = stageDir,
                finalFileName = finalFileName,
                isCancelled = isCancelled,
                onProgress = onProgress
            )
        }
        val videoFile = videoDir.listFiles()?.firstOrNull { it.isFile && !it.name.endsWith(".part") && it.length() > 0L }
            ?: return AppResult.Failure(AppError.TransferFailed("Video track missing after download"))
        val audioFile = audioDir.listFiles()?.firstOrNull { it.isFile && !it.name.endsWith(".part") && it.length() > 0L }
            ?: return AppResult.Failure(AppError.TransferFailed("Audio track missing after download"))

        onProgress(
            MediaDownloadProgress(
                downloadedBytes = videoFile.length() + audioFile.length(),
                totalBytes = videoFile.length() + audioFile.length(),
                percent = 95f,
                speedBytesPerSecond = 0L,
                etaSeconds = 1L,
                status = MediaDownloadStatus.MUXING
            )
        )

        val outExt = if (videoFile.extension.equals("webm", true) && audioFile.extension.equals("webm", true)) {
            "webm"
        } else {
            "mp4"
        }
        val baseName = finalFileName.substringBeforeLast('.')
        val muxedName = "$baseName.$outExt"
        val muxedFile = File(stageDir, muxedName)

        val muxOk = AndroidMediaMuxer.mux(videoFile, audioFile, muxedFile)
        if (muxOk) {
            videoDir.deleteRecursively()
            audioDir.deleteRecursively()
            val size = muxedFile.length()
            return AppResult.Success(
                DownloadedMediaArtifact(
                    stagedFilePath = muxedFile.absolutePath,
                    fileName = muxedName,
                    mimeType = MimeTypes.byExtension[outExt.lowercase()] ?: MimeTypes.GENERIC,
                    sizeBytes = size
                )
            )
        }

        // If codecs aren't compatible with MediaMuxer, cleanly fallback to pre-muxed single stream.
        videoDir.deleteRecursively()
        audioDir.deleteRecursively()
        return downloadSingleStream(
            task = task,
            selector = fallbackSingleSelector(videoSelector),
            stageDir = stageDir,
            finalFileName = finalFileName,
            isCancelled = isCancelled,
            onProgress = onProgress
        )
    }

    private suspend fun downloadSingleStream(
        task: MediaDownloadTask,
        selector: String,
        stageDir: File,
        finalFileName: String,
        isCancelled: () -> Boolean,
        onProgress: suspend (MediaDownloadProgress) -> Unit
    ): AppResult<DownloadedMediaArtifact> {
        val base = finalFileName.substringBeforeLast('.')
        val res = executeYtDlpDownload(
            processId = task.id,
            url = task.url,
            selector = selector,
            outputTemplate = File(stageDir, "$base.%(ext)s").absolutePath,
            isCancelled = isCancelled,
            progressScale = 1f,
            progressOffset = 0f,
            estimatedTotalBytes = task.totalBytes,
            onProgress = onProgress
        )
        if (res is AppResult.Failure) return res

        val outputFile = stageDir.listFiles()
            ?.firstOrNull { it.isFile && !it.name.endsWith(".part") && !it.name.endsWith(".ytdl") && it.length() > 0L }
            ?: return AppResult.Failure(AppError.TransferFailed("Downloaded media file not found"))

        val ext = outputFile.extension.ifBlank { task.outputExt }.lowercase()
        val finalName = "$base.$ext"
        return AppResult.Success(
            DownloadedMediaArtifact(
                stagedFilePath = outputFile.absolutePath,
                fileName = finalName,
                mimeType = MimeTypes.byExtension[ext.lowercase()] ?: MimeTypes.GENERIC,
                sizeBytes = outputFile.length()
            )
        )
    }

    private fun executeYtDlpDownload(
        processId: String,
        url: String,
        selector: String,
        outputTemplate: String,
        isCancelled: () -> Boolean,
        progressScale: Float,
        progressOffset: Float,
        estimatedTotalBytes: Long,
        onProgress: suspend (MediaDownloadProgress) -> Unit,
        youtubeCookieFallbackClient: Boolean = false
    ): AppResult<Unit> {
        val tempCookies = if (activeCookiesFile() != null) createTempCookiesCopy() else null
        val result = try {
            runCatchingCancellable {
                val request = YoutubeDLRequest(url).apply {
                    addOption("-f", selector)
                    addOption("-o", outputTemplate)
                    addOption("--no-playlist")
                    addOption("--no-mtime")
                    addOption("--continue")
                    if (!youtubeCookieFallbackClient) {
                        addOption("--no-warnings")
                    }
                    addOption("--newline")
                    addOption("--force-ipv4")
                    addOption("--concurrent-fragments", "4")
                    addOption("--retries", "3")
                    addOption("--fragment-retries", "3")
                    addOption("--socket-timeout", "15")
                    addOption("--buffer-size", "16K")
                    if (tempCookies != null) {
                        addOption("--cookies", tempCookies.absolutePath)
                        if (youtubeCookieFallbackClient) {
                            addOption("--extractor-args", "youtube:player_client=web_safari,tv_downgraded,mweb;skip=translated_subs")
                        }
                    } else if (isYouTubeUrl(url)) {
                        addOption("--extractor-args", "youtube:player_client=android_vr,android_sdkless;skip=hls,translated_subs")
                    }
                }

                YoutubeDL.getInstance().execute(request, processId) { progress, etaInSeconds, line ->
                    if (isCancelled()) {
                        runCatching { YoutubeDL.getInstance().destroyProcessById(processId) }
                        return@execute
                    }
                    val rawPct = progress.coerceIn(0f, 100f)
                    val scaledPct = (progressOffset + rawPct * progressScale).coerceIn(0f, 99f)
                    val downloaded = if (estimatedTotalBytes > 0L) {
                        (estimatedTotalBytes * (rawPct / 100f)).toLong()
                    } else 0L
                    val speed = parseSpeedBytesPerSec(line)
                    runBlocking {
                        onProgress(
                            MediaDownloadProgress(
                                downloadedBytes = downloaded,
                                totalBytes = estimatedTotalBytes,
                                percent = scaledPct,
                                speedBytesPerSecond = speed,
                                etaSeconds = etaInSeconds.takeIf { it >= 0 },
                                status = MediaDownloadStatus.DOWNLOADING
                            )
                        )
                    }
                }
                AppResult.Success(Unit)
            }.getOrElse { error ->
                val errSummary = summarizeErrorLines(error.message)
                android.util.Log.w(TAG, "download(fallback=$youtubeCookieFallbackClient) failed: $errSummary")
                AppResult.Failure(mapYtDlpError(error.message, "Download failed"))
            }
        } finally {
            runCatching { tempCookies?.delete() }
        }

        if (result is AppResult.Failure &&
            !youtubeCookieFallbackClient &&
            !isCancelled() &&
            activeCookiesFile() != null &&
            isYouTubeUrl(url)
        ) {
            android.util.Log.w(TAG, "Retrying YouTube download with cookie fallback clients (web_safari,tv_downgraded,mweb)")
            return executeYtDlpDownload(
                processId = processId,
                url = url,
                selector = selector,
                outputTemplate = outputTemplate,
                isCancelled = isCancelled,
                progressScale = progressScale,
                progressOffset = progressOffset,
                estimatedTotalBytes = estimatedTotalBytes,
                onProgress = onProgress,
                youtubeCookieFallbackClient = true
            )
        }
        return result
    }

    private fun splitSelector(selector: String): Pair<String, String>? {
        val primary = selector.substringBefore('/')
        if (!primary.contains('+')) return null
        val videoPart = primary.substringBefore('+').trim()
        val audioPart = primary.substringAfter('+').trim()
        if (videoPart.isBlank() || audioPart.isBlank()) return null
        val heightFilter = Regex("""\[height<=(\d+)]""").find(videoPart)?.value.orEmpty()
        val videoExpr = "$videoPart/$videoPart[ext=mp4]/bestvideo$heightFilter[ext=mp4]/bestvideo$heightFilter"
        val audioExpr = "$audioPart/bestaudio[ext=m4a]/bestaudio"
        return videoExpr to audioExpr
    }

    private fun fallbackSingleSelector(videoSelector: String): String {
        val heightFilter = Regex("""\[height<=(\d+)]""").find(videoSelector)?.value.orEmpty()
        return "best$heightFilter[ext=mp4][acodec!=none][vcodec!=none]/" +
            "best$heightFilter[acodec!=none][vcodec!=none]/best[ext=mp4]/best"
    }

    private fun parseSpeedBytesPerSec(line: String): Long {
        val match = SPEED_REGEX.find(line) ?: return 0L
        val value = match.groupValues[1].toDoubleOrNull() ?: return 0L
        return when (match.groupValues[2].uppercase()) {
            "K", "KI" -> (value * 1024).toLong()
            "M", "MI" -> (value * 1024 * 1024).toLong()
            "G", "GI" -> (value * 1024 * 1024 * 1024).toLong()
            else -> value.toLong()
        }
    }

    private fun mapYtDlpError(raw: String?, fallback: String): AppError {
        val msg = raw.orEmpty()
        return when {
            msg.contains("DRM", ignoreCase = true) || msg.contains("protected", ignoreCase = true) ->
                AppError.UnsupportedOperation("This media is DRM-protected and cannot be downloaded")
            msg.contains("not a bot", ignoreCase = true) ||
                msg.contains("confirm you", ignoreCase = true) ||
                msg.contains("Use --cookies", ignoreCase = true) ->
                AppError.PermissionDenied(MediaDownloaderEngine.YOUTUBE_VERIFICATION_REQUIRED)
            msg.contains("Private video", ignoreCase = true) ||
                msg.contains("Sign in", ignoreCase = true) ||
                msg.contains("HTTP Error 401", ignoreCase = true) ||
                msg.contains("HTTP Error 403", ignoreCase = true) ->
                AppError.PermissionDenied("This media is private or requires authentication")
            msg.contains("404", ignoreCase = true) || msg.contains("Video unavailable", ignoreCase = true) ->
                AppError.NotFound
            msg.contains("Unsupported URL", ignoreCase = true) ->
                AppError.UnsupportedOperation("This URL is not supported")
            msg.contains("Unable to resolve", ignoreCase = true) ||
                msg.contains("Failed to resolve", ignoreCase = true) ||
                msg.contains("Network is unreachable", ignoreCase = true) ->
                AppError.NetworkUnavailable
            else -> AppError.TransferFailed(msg.lineSequence().lastOrNull { it.isNotBlank() } ?: fallback)
        }
    }

    private companion object {
        const val TAG = "AndroidMediaDownloader"
        const val EXTRACT_CACHE_TTL_MS = 5 * 60 * 1000L
        val SPEED_REGEX = Regex("""(\d+(?:\.\d+)?)\s*(Ki?|Mi?|Gi?)?B/s""", RegexOption.IGNORE_CASE)
    }
}
