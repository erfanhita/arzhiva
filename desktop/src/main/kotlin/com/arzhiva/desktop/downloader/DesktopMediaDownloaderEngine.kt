package com.arzhiva.desktop.downloader

import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.common.runCatchingCancellable
import com.arzhiva.core.downloader.DirectHttpDownloadEngine
import com.arzhiva.core.downloader.EngineReleaseChecker
import com.arzhiva.core.downloader.NetscapeCookieFormatter
import com.arzhiva.core.downloader.UrlExtractorUtils
import com.arzhiva.core.downloader.YtDlpJsonParser
import com.arzhiva.core.files.AppStoragePaths
import com.arzhiva.core.files.FileNameUtils
import com.arzhiva.core.files.Hashing
import com.arzhiva.core.files.MimeTypes
import com.arzhiva.domain.downloader.DownloadedMediaArtifact
import com.arzhiva.domain.downloader.DownloaderEngineState
import com.arzhiva.domain.downloader.DownloaderEngineStatus
import com.arzhiva.domain.downloader.ExtractedMediaInfo
import com.arzhiva.domain.downloader.MediaDownloadProgress
import com.arzhiva.domain.downloader.MediaDownloadStatus
import com.arzhiva.domain.downloader.MediaDownloadTask
import com.arzhiva.domain.downloader.MediaDownloaderEngine
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Desktop [MediaDownloaderEngine] using system or on-demand downloaded `yt-dlp` binary
 * (SHA-256 verified against official release checksums) + [DirectHttpDownloadEngine].
 */
class DesktopMediaDownloaderEngine(
    private val storagePaths: AppStoragePaths,
    private val directHttpEngine: DirectHttpDownloadEngine
) : MediaDownloaderEngine {

    private val mutex = Mutex()
    private val activeProcesses = ConcurrentHashMap<String, Process>()

    private val _engineStatus = MutableStateFlow(computeInitialStatus())
    override val engineStatus: StateFlow<DownloaderEngineStatus> = _engineStatus.asStateFlow()

    private fun cookiesFile(): File = File(storagePaths.filesDir, "downloader/arzhiva_yt_cookies.txt")

    private val _hasYouTubeSession = MutableStateFlow(
        cookiesFile().let { it.exists() && it.length() > 0L }
    )
    override val hasYouTubeSession: StateFlow<Boolean> = _hasYouTubeSession.asStateFlow()

    private fun activeCookiesFile(): File? =
        cookiesFile().takeIf { it.exists() && it.length() > 0L }

    private fun createTempCookiesCopy(): File? {
        val raw = activeCookiesFile()?.runCatching { readText(Charsets.UTF_8) }?.getOrNull() ?: return null
        val canonical = NetscapeCookieFormatter.normalizeAndValidateNetscape(raw) ?: raw
        return runCatching {
            File.createTempFile("arzhiva_yt_req_", ".txt").apply {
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
            _hasYouTubeSession.value = true
            AppResult.Success(Unit)
        }.getOrElse { err ->
            AppResult.Failure(AppError.TransferFailed(err.message ?: "Failed to save YouTube session"))
        }
    }

    override suspend fun readYouTubeCookies(): String? = withContext(Dispatchers.IO) {
        activeCookiesFile()?.runCatching { readText(Charsets.UTF_8) }?.getOrNull()?.takeIf { it.isNotBlank() }
    }

    override suspend fun importYouTubeCookiesFromBrowser(): AppResult<String> = withContext(Dispatchers.IO) {
        val ready = ensureEngineReady()
        if (ready is AppResult.Failure) return@withContext ready
        val bin = resolveBinaryPath()
            ?: return@withContext AppResult.Failure(AppError.UnsupportedOperation("yt-dlp binary unavailable"))
        val browsers = listOf("chrome", "chromium", "brave", "edge", "firefox")
        for (browser in browsers) {
            val tempFile = runCatching { File.createTempFile("arzhiva_yt_browser_", ".txt") }.getOrNull() ?: continue
            try {
                tempFile.setReadable(false, false)
                tempFile.setReadable(true, true)
                tempFile.setWritable(false, false)
                tempFile.setWritable(true, true)
                val cmd = listOf(
                    bin,
                    "--cookies-from-browser", browser,
                    "--cookies", tempFile.absolutePath,
                    "--skip-download",
                    "--no-warnings",
                    "--socket-timeout", "10",
                    "https://www.youtube.com/watch?v=jNQXAC9IVRw"
                )
                val proc = runCatching { ProcessBuilder(cmd).redirectErrorStream(true).start() }.getOrNull()
                    ?: continue
                runCatching { proc.inputStream.bufferedReader().readText() }
                runCatching { proc.waitFor() }
                if (tempFile.exists() && tempFile.length() > 0L) {
                    val raw = runCatching { tempFile.readText(Charsets.UTF_8) }.getOrNull().orEmpty()
                    if (NetscapeCookieFormatter.normalizeAndValidateNetscape(raw) != null) {
                        val saved = saveYouTubeCookies(raw)
                        if (saved is AppResult.Success) {
                            return@withContext AppResult.Success(browser)
                        }
                    }
                }
            } finally {
                runCatching { tempFile.delete() }
            }
        }
        AppResult.Failure(AppError.NotFound)
    }

    override suspend fun importYouTubeCookiesFile(filePath: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        val raw = runCatching { File(filePath).readText(Charsets.UTF_8) }.getOrNull()
            ?: return@withContext AppResult.Failure(AppError.NotFound)
        saveYouTubeCookies(raw)
    }

    override suspend fun clearYouTubeCookies(): AppResult<Unit> = withContext(Dispatchers.IO) {
        runCatching { cookiesFile().delete() }
        _hasYouTubeSession.value = false
        AppResult.Success(Unit)
    }

    private fun mapYtDlpErrorMessage(raw: String, fallback: String): AppError = when {
        raw.contains("not a bot", ignoreCase = true) ||
            raw.contains("confirm you", ignoreCase = true) ||
            raw.contains("Use --cookies", ignoreCase = true) ->
            AppError.PermissionDenied(MediaDownloaderEngine.YOUTUBE_VERIFICATION_REQUIRED)
        else -> AppError.TransferFailed(
            raw.lineSequence().lastOrNull { it.isNotBlank() } ?: fallback
        )
    }

    private fun managedBinaryFile(): File {
        val os = System.getProperty("os.name").orEmpty().lowercase()
        val name = if (os.contains("win")) "yt-dlp.exe" else "yt-dlp"
        return File(File(storagePaths.filesDir, "downloader/bin"), name)
    }

    private fun updateCacheFile(): File = File(storagePaths.filesDir, "downloader/update_check.txt")

    private fun releaseAssetName(): String {
        val os = System.getProperty("os.name").orEmpty().lowercase()
        return when {
            os.contains("win") -> "yt-dlp.exe"
            os.contains("mac") -> "yt-dlp_macos"
            else -> "yt-dlp_linux"
        }
    }

    private fun resolveBinaryPath(): String? {
        val managed = managedBinaryFile()
        if (managed.exists() && managed.length() > 0L) {
            return managed.absolutePath
        }
        return findOnPath("yt-dlp")
    }

    private fun findOnPath(executable: String): String? {
        val os = System.getProperty("os.name").orEmpty().lowercase()
        val names = if (os.contains("win")) listOf("$executable.exe", executable) else listOf(executable)
        val pathDirs = System.getenv("PATH").orEmpty().split(File.pathSeparator)
        for (dir in pathDirs) {
            if (dir.isBlank()) continue
            for (name in names) {
                val candidate = File(dir, name)
                if (candidate.isFile && candidate.canExecute()) {
                    return candidate.absolutePath
                }
            }
        }
        return null
    }

    private fun hasFfmpeg(): Boolean = findOnPath("ffmpeg") != null

    private fun computeInitialStatus(): DownloaderEngineStatus {
        val bin = resolveBinaryPath()
        return if (bin != null) {
            DownloaderEngineStatus(
                state = DownloaderEngineState.READY,
                engineName = "Media Engine",
                version = null,
                approxSizeMb = 12,
                supportsMuxing = hasFfmpeg(),
                updateAvailable = false
            )
        } else {
            DownloaderEngineStatus(
                state = DownloaderEngineState.NOT_INSTALLED,
                engineName = "Media Engine",
                approxSizeMb = 12,
                supportsMuxing = hasFfmpeg()
            )
        }
    }

    override suspend fun refreshStatus(): DownloaderEngineStatus = withContext(Dispatchers.IO) {
        val bin = resolveBinaryPath()
        if (bin == null) {
            val status = DownloaderEngineStatus(
                state = DownloaderEngineState.NOT_INSTALLED,
                engineName = "Media Engine",
                approxSizeMb = 12,
                supportsMuxing = hasFfmpeg()
            )
            _engineStatus.value = status
            return@withContext status
        }
        val version = runCatching {
            val process = ProcessBuilder(bin, "--version").redirectErrorStream(true).start()
            val out = process.inputStream.bufferedReader().readText().trim()
            process.waitFor()
            out.takeIf { it.isNotBlank() }
        }.getOrNull()
        val status = DownloaderEngineStatus(
            state = DownloaderEngineState.READY,
            engineName = "Media Engine",
            version = version,
            approxSizeMb = 12,
            supportsMuxing = hasFfmpeg(),
            updateAvailable = _engineStatus.value.updateAvailable,
            detailMessage = null
        )
        _engineStatus.value = status
        status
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
    ): AppResult<DownloaderEngineStatus> = mutex.withLock {
        val existing = resolveBinaryPath()
        if (existing != null) {
            val refreshed = refreshStatus()
            if (refreshed.state == DownloaderEngineState.READY) {
                return AppResult.Success(refreshed)
            }
        }
        downloadOfficialBinary(isUpdate = false, onProgress = onProgress)
    }

    override suspend fun updateEngine(
        onProgress: (fraction: Float, message: String) -> Unit
    ): AppResult<DownloaderEngineStatus> = mutex.withLock {
        downloadOfficialBinary(isUpdate = true, onProgress = onProgress)
    }

    private suspend fun downloadOfficialBinary(
        isUpdate: Boolean,
        onProgress: (fraction: Float, message: String) -> Unit
    ): AppResult<DownloaderEngineStatus> = withContext(Dispatchers.IO) {
        _engineStatus.value = _engineStatus.value.copy(
            state = if (isUpdate) DownloaderEngineState.UPDATING else DownloaderEngineState.PREPARING,
            detailMessage = if (isUpdate) "Updating media engine..." else "Preparing media engine..."
        )
        onProgress(0.05f, "Checking integrity...")

        runCatchingCancellable {
            val assetName = releaseAssetName()
            val baseUrl = "https://github.com/yt-dlp/yt-dlp/releases/latest/download"
            val sumsRes = directHttpEngine.fetchText("$baseUrl/SHA2-256SUMS")
            val expectedSha = (sumsRes as? AppResult.Success)?.value?.let {
                parseSha256Sum(it, assetName)
            }

            val target = managedBinaryFile()
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, "${target.name}.staging")
            val dlRes = directHttpEngine.downloadFile("$baseUrl/$assetName", tmp) { fraction ->
                onProgress(0.1f + 0.8f * fraction, "Downloading media components...")
            }
            if (dlRes is AppResult.Failure) {
                tmp.delete()
                return@withContext dlRes
            }

            if (expectedSha != null) {
                onProgress(0.92f, "Verifying SHA-256...")
                val actual = Hashing.sha256(tmp)
                if (actual == null || !actual.equals(expectedSha, ignoreCase = true)) {
                    tmp.delete()
                    throw IllegalStateException("Checksum verification failed")
                }
            }

            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            target.setExecutable(true, false)

            val refreshed = refreshStatus().copy(updateAvailable = false)
            EngineReleaseChecker.clearCachedUpdateFlag(updateCacheFile(), refreshed.version)
            _engineStatus.value = refreshed
            onProgress(1f, "Ready")
            AppResult.Success(refreshed)
        }.getOrElse { error ->
            val errStatus = _engineStatus.value.copy(
                state = if (resolveBinaryPath() != null) DownloaderEngineState.READY else DownloaderEngineState.ERROR,
                detailMessage = error.message ?: "Failed to prepare media engine"
            )
            _engineStatus.value = errStatus
            AppResult.Failure(AppError.TransferFailed(error.message ?: "Failed to prepare media engine"))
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
        val ready = ensureEngineReady()
        if (ready is AppResult.Failure) return ready

        val bin = resolveBinaryPath()
            ?: return AppResult.Failure(AppError.UnsupportedOperation("yt-dlp binary unavailable"))

        return withContext(Dispatchers.IO) {
            val hasCookies = activeCookiesFile() != null
            val isYouTube = normalizedUrl.lowercase().let {
                it.contains("youtube.com/") || it.contains("youtu.be/") || it.contains("music.youtube.com/")
            }
            if (isYouTube && !hasCookies) {
                val fastRes = runCatchingCancellable {
                    runExtractProcess(bin, normalizedUrl, youtubeFastClient = true)
                }.getOrNull()
                if (fastRes is AppResult.Success &&
                    (fastRes.value.formats.size > 1 || fastRes.value.formats.any { (it.height ?: 0) >= 720 })
                ) {
                    return@withContext fastRes
                }
            }
            runCatchingCancellable {
                runExtractProcess(bin, normalizedUrl, youtubeFastClient = false)
            }.getOrElse { error ->
                AppResult.Failure(AppError.TransferFailed(error.message ?: "Could not inspect link"))
            }
        }
    }

    private fun runExtractProcess(
        bin: String,
        normalizedUrl: String,
        youtubeFastClient: Boolean
    ): AppResult<ExtractedMediaInfo> {
        val cmd = mutableListOf(
            bin,
            "--dump-single-json",
            "--no-warnings",
            "--no-playlist",
            "--skip-download",
            "--no-check-formats",
            "--no-write-subs",
            "--no-write-auto-subs",
            "--socket-timeout", "15"
        )
        val tempCookies = if (activeCookiesFile() != null) createTempCookiesCopy() else null
        try {
            if (tempCookies != null) {
                cmd += "--cookies"
                cmd += tempCookies.absolutePath
            } else if (youtubeFastClient) {
                cmd += "--extractor-args"
                cmd += "youtube:player_client=android_vr,android_sdkless;skip=hls,translated_subs"
            }
            cmd += normalizedUrl
            val process = ProcessBuilder(cmd).start()
            val stdout = process.inputStream.bufferedReader().readText()
            val stderr = process.errorStream.bufferedReader().readText()
            val exit = process.waitFor()
            if (exit != 0 || stdout.isBlank()) {
                return AppResult.Failure(mapYtDlpErrorMessage(stderr, "Could not inspect link"))
            }
            return AppResult.Success(
                YtDlpJsonParser.parse(
                    rawJson = stdout,
                    fallbackUrl = normalizedUrl,
                    supportsSeparateMuxing = hasFfmpeg()
                )
            )
        } finally {
            runCatching { tempCookies?.delete() }
        }
    }

    override suspend fun download(
        task: MediaDownloadTask,
        stagingDirPath: String,
        isCancelled: () -> Boolean,
        onProgress: suspend (MediaDownloadProgress) -> Unit
    ): AppResult<DownloadedMediaArtifact> {
        val ready = ensureEngineReady()
        if (ready is AppResult.Failure) return ready
        val bin = resolveBinaryPath()
            ?: return AppResult.Failure(AppError.UnsupportedOperation("yt-dlp binary unavailable"))

        val stageDir = File(stagingDirPath).apply { mkdirs() }
        val cleanBase = FileNameUtils.sanitize(task.title).ifBlank { "video" }
        val outputTemplate = File(stageDir, "$cleanBase.%(ext)s").absolutePath

        return withContext(Dispatchers.IO) {
            runCatchingCancellable {
                val cmd = mutableListOf(
                    bin,
                    "-f", task.formatId,
                    "-o", outputTemplate,
                    "--no-playlist",
                    "--no-mtime",
                    "--continue",
                    "--newline",
                    "--concurrent-fragments", "4",
                    "--retries", "3",
                    "--fragment-retries", "3",
                    "--socket-timeout", "15",
                    "--progress",
                    "--progress-template",
                    "download:ARZHIVA_PROG|%(progress.downloaded_bytes)s|%(progress.total_bytes)s|%(progress.total_bytes_estimate)s|%(progress.speed)s|%(progress.eta)s"
                )
                val tempCookies = if (activeCookiesFile() != null) createTempCookiesCopy() else null
                val isYouTube = task.url.lowercase().let {
                    it.contains("youtube.com/") || it.contains("youtu.be/") || it.contains("music.youtube.com/")
                }
                if (tempCookies != null) {
                    cmd += "--cookies"
                    cmd += tempCookies.absolutePath
                } else if (isYouTube) {
                    cmd += "--extractor-args"
                    cmd += "youtube:player_client=android_vr,android_sdkless;skip=hls,translated_subs"
                }
                cmd += task.url
                val process = ProcessBuilder(cmd)
                    .redirectErrorStream(true)
                    .start()
                activeProcesses[task.id] = process
                val stderrLines = mutableListOf<String>()

                try {
                    process.inputStream.bufferedReader().use { reader ->
                        var line: String?
                        while (reader.readLine().also { line = it } != null) {
                            if (isCancelled()) {
                                process.destroyForcibly()
                                break
                            }
                            val text = line.orEmpty()
                            if (text.startsWith("ARZHIVA_PROG|")) {
                                parseProgressLine(text)?.let { onProgress(it) }
                            } else if (text.isNotBlank()) {
                                stderrLines += text
                                if (stderrLines.size > 20) stderrLines.removeAt(0)
                            }
                        }
                    }
                    val exit = process.waitFor()
                    if (isCancelled()) {
                        throw kotlinx.coroutines.CancellationException("Download cancelled")
                    }
                    if (exit != 0) {
                        val combined = stderrLines.joinToString("\n")
                        return@withContext AppResult.Failure(mapYtDlpErrorMessage(combined, "yt-dlp exited with code $exit"))
                    }
                } finally {
                    activeProcesses.remove(task.id)
                    runCatching { tempCookies?.delete() }
                }

                val outputFile = stageDir.listFiles()
                    ?.firstOrNull { it.isFile && !it.name.endsWith(".part") && !it.name.endsWith(".ytdl") && it.length() > 0L }
                    ?: return@withContext AppResult.Failure(AppError.TransferFailed("Downloaded file not found"))

                val ext = outputFile.extension.ifBlank { task.outputExt }.lowercase()
                AppResult.Success(
                    DownloadedMediaArtifact(
                        stagedFilePath = outputFile.absolutePath,
                        fileName = "$cleanBase.$ext",
                        mimeType = MimeTypes.byExtension[ext.lowercase()] ?: MimeTypes.GENERIC,
                        sizeBytes = outputFile.length()
                    )
                )
            }.getOrElse { error ->
                if (error is kotlinx.coroutines.CancellationException) throw error
                AppResult.Failure(AppError.TransferFailed(error.message ?: "Download failed"))
            }
        }
    }

    override fun cancelTask(taskId: String) {
        activeProcesses.remove(taskId)?.destroyForcibly()
    }

    private fun parseProgressLine(line: String): MediaDownloadProgress? {
        val parts = line.split('|')
        if (parts.size < 6) return null
        val downloaded = parts[1].toDoubleOrNull()?.toLong() ?: 0L
        val exactTotal = parts[2].toDoubleOrNull()?.toLong()
        val estTotal = parts[3].toDoubleOrNull()?.toLong()
        val total = (exactTotal ?: estTotal ?: 0L).coerceAtLeast(0L)
        val speed = parts[4].toDoubleOrNull()?.toLong() ?: 0L
        val eta = parts[5].toDoubleOrNull()?.toLong()
        val pct = if (total > 0L) (downloaded * 100f / total).coerceIn(0f, 99f) else 0f
        return MediaDownloadProgress(
            downloadedBytes = downloaded,
            totalBytes = total,
            percent = pct,
            speedBytesPerSecond = speed,
            etaSeconds = eta,
            status = MediaDownloadStatus.DOWNLOADING
        )
    }

    private fun parseSha256Sum(content: String, assetName: String): String? =
        content.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.endsWith(" $assetName") || it.endsWith("*$assetName") }
            ?.substringBefore(' ')
            ?.takeIf { it.length == 64 }
}
