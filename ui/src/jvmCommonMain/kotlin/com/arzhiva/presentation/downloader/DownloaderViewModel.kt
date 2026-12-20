package com.arzhiva.presentation.downloader

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.downloader.UrlExtractorUtils
import com.arzhiva.core.files.PendingShare
import com.arzhiva.domain.downloader.DuplicateDownloadConflict
import com.arzhiva.domain.downloader.DownloaderEngineState
import com.arzhiva.domain.downloader.DuplicateConflictStrategy
import com.arzhiva.domain.downloader.ExtractedMediaInfo
import com.arzhiva.domain.downloader.MediaDownloadRepository
import com.arzhiva.domain.downloader.MediaDownloadRequest
import com.arzhiva.domain.downloader.MediaDownloadStatus
import com.arzhiva.domain.downloader.MediaDownloaderEngine
import com.arzhiva.domain.downloader.MediaSourceKind
import com.arzhiva.domain.downloader.QualityPreset
import com.arzhiva.domain.repository.SettingsRepository
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.presentation.common.UiText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

class DownloaderViewModel(
    savedStateHandle: SavedStateHandle,
    private val engine: MediaDownloaderEngine,
    private val repository: MediaDownloadRepository,
    private val storageSourceRepository: StorageSourceRepository,
    private val settingsRepository: SettingsRepository,
    private val pendingShare: PendingShare
) : ViewModel() {

    private val _uiState = MutableStateFlow(DownloaderUiState())
    val uiState: StateFlow<DownloaderUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    private var batchProbeJob: Job? = null

    init {
        viewModelScope.launch {
            val status = engine.refreshStatus()
            if (status.state == DownloaderEngineState.READY) {
                launch { engine.ensureEngineReady() }
            }
            engine.checkForEngineUpdate()
        }
        viewModelScope.launch {
            engine.engineStatus.collectLatest { status ->
                _uiState.update { it.copy(engineStatus = status) }
            }
        }
        viewModelScope.launch {
            engine.hasYouTubeSession.collectLatest { hasSession ->
                _uiState.update { it.copy(hasYouTubeSession = hasSession) }
            }
        }
        viewModelScope.launch {
            repository.observeTasks().collectLatest { tasks ->
                _uiState.update { it.copy(tasks = tasks) }
            }
        }
        viewModelScope.launch {
            storageSourceRepository.observeEnabledSources().collectLatest { sources ->
                val remotes = sources.filter { it.type != StorageProviderType.LOCAL }
                _uiState.update { state ->
                    val chosen = state.selectedRemoteSourceId?.takeIf { id -> remotes.any { it.id == id } }
                        ?: remotes.firstOrNull { it.isDefault }?.id
                        ?: remotes.firstOrNull()?.id
                    state.copy(
                        remoteSources = remotes,
                        selectedRemoteSourceId = chosen
                    )
                }
            }
        }

        viewModelScope.launch {
            settingsRepository.preferences.collectLatest { prefs ->
                repository.applySpeedLimitKbps(prefs.dlSpeedLimitKbps)
                _uiState.update {
                    it.copy(
                        dlConnectionsPerFile = prefs.dlConnectionsPerFile,
                        dlMaxConcurrent = prefs.dlMaxConcurrent,
                        dlSpeedLimitKbps = prefs.dlSpeedLimitKbps,
                        dlWifiOnly = prefs.dlWifiOnly,
                        dlAutoCategorize = prefs.dlAutoCategorize
                    )
                }
            }
        }
        val initialUrl = savedStateHandle.get<String>("initialUrl")?.takeIf { it.isNotBlank() }
        if (initialUrl != null) {
            onUrlChanged(initialUrl)
            analyzeUrl(initialUrl)
        }

        viewModelScope.launch {
            pendingShare.mediaUrl.collectLatest { shared ->
                val extracted = UrlExtractorUtils.extractFirstHttpUrl(shared)
                if (!extracted.isNullOrBlank()) {
                    pendingShare.clearMediaUrl()
                    onUrlChanged(extracted)
                    analyzeUrl(extracted)
                }
            }
        }
    }

    fun onUrlChanged(value: String) {
        val batch = if (value.contains('\n') || value.contains('[')) {
            UrlExtractorUtils.expandBatchUrls(value).takeIf { it.size > 1 }.orEmpty()
        } else {
            emptyList()
        }
        _uiState.update {
            it.copy(
                urlInput = value,
                batchPreviewUrls = batch,
                extractError = null
            )
        }
    }

    fun updateProSettings(
        connectionsPerFile: Int = _uiState.value.dlConnectionsPerFile,
        maxConcurrent: Int = _uiState.value.dlMaxConcurrent,
        speedLimitKbps: Int = _uiState.value.dlSpeedLimitKbps,
        wifiOnly: Boolean = _uiState.value.dlWifiOnly,
        autoCategorize: Boolean = _uiState.value.dlAutoCategorize
    ) {
        repository.applySpeedLimitKbps(speedLimitKbps.coerceAtLeast(0))
        viewModelScope.launch {
            settingsRepository.update {
                it.copy(
                    dlConnectionsPerFile = connectionsPerFile.coerceIn(1, 16),
                    dlMaxConcurrent = maxConcurrent.coerceIn(1, 4),
                    dlSpeedLimitKbps = speedLimitKbps.coerceAtLeast(0),
                    dlWifiOnly = wifiOnly,
                    dlAutoCategorize = autoCategorize
                )
            }
        }
    }

    fun installOrPrepareEngine() {
        val currentState = _uiState.value.engineStatus.state
        if (currentState == DownloaderEngineState.PREPARING || currentState == DownloaderEngineState.UPDATING) return

        viewModelScope.launch {
            _uiState.update { it.copy(engineBusyProgress = 0.05f, engineBusyMessage = "Preparing media support...") }
            val result = engine.ensureEngineReady { fraction, msg ->
                _uiState.update { it.copy(engineBusyProgress = fraction, engineBusyMessage = msg) }
            }
            _uiState.update { it.copy(engineBusyProgress = null, engineBusyMessage = null) }
            when (result) {
                is AppResult.Success -> _messages.tryEmit(UiText.Plain("Media support enabled"))
                is AppResult.Failure -> _messages.tryEmit(UiText.Plain(formatError(result.error)))
            }
        }
    }

    fun updateEngine() {
        val currentState = _uiState.value.engineStatus.state
        if (currentState == DownloaderEngineState.PREPARING || currentState == DownloaderEngineState.UPDATING) return

        viewModelScope.launch {
            _uiState.update { it.copy(engineBusyProgress = 0.05f, engineBusyMessage = "Updating media support...") }
            val result = engine.updateEngine { fraction, msg ->
                _uiState.update { it.copy(engineBusyProgress = fraction, engineBusyMessage = msg) }
            }
            _uiState.update { it.copy(engineBusyProgress = null, engineBusyMessage = null) }
            when (result) {
                is AppResult.Success -> _messages.tryEmit(UiText.Plain("Media support updated"))
                is AppResult.Failure -> _messages.tryEmit(UiText.Plain(formatError(result.error)))
            }
        }
    }

    fun analyzeUrl(explicitUrl: String? = null) {
        val candidate = explicitUrl ?: _uiState.value.urlInput
        val batchUrls = UrlExtractorUtils.expandBatchUrls(candidate)
        if (batchUrls.size > 1 && explicitUrl == null) {
            openBatchReview(batchUrls)
            return
        }
        val resolved = batchUrls.firstOrNull()
            ?: UrlExtractorUtils.extractFirstHttpUrl(candidate)
            ?: candidate.trim()
        if (!UrlExtractorUtils.isValidHttpUrl(resolved)) {
            _uiState.update { it.copy(extractError = "Enter a valid http:// or https:// link") }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    urlInput = resolved,
                    isExtracting = true,
                    extractError = null,
                    extractedInfo = null
                )
            }
            when (val res = engine.extractInfo(resolved)) {
                is AppResult.Success -> {
                    val info = res.value
                    val defaultPreset = info.presets.firstOrNull { it.preset == QualityPreset.BEST_1080P }
                        ?: info.presets.firstOrNull()
                    val defaultFormat = info.formats.firstOrNull()
                    _uiState.update {
                        it.copy(
                            isExtracting = false,
                            extractedInfo = info,
                            selectedPresetId = defaultPreset?.formatId,
                            selectedFormatId = defaultFormat?.formatId
                        )
                    }
                }
                is AppResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isExtracting = false,
                            extractError = formatError(res.error)
                        )
                    }
                }
            }
        }
    }

    fun dismissPicker() {
        _uiState.update { it.copy(extractedInfo = null) }
    }

    fun setAdvancedMode(advanced: Boolean) {
        _uiState.update { it.copy(advancedMode = advanced) }
    }

    fun selectPreset(formatId: String) {
        _uiState.update { it.copy(selectedPresetId = formatId) }
    }

    fun selectFormat(formatId: String) {
        _uiState.update { it.copy(selectedFormatId = formatId) }
    }

    fun setAutoUploadToCloud(enabled: Boolean) {
        _uiState.update { it.copy(autoUploadToCloud = enabled) }
    }

    fun selectRemoteSource(sourceId: String) {
        _uiState.update { it.copy(selectedRemoteSourceId = sourceId) }
    }

    fun setRemoteFolderPath(path: String) {
        _uiState.update { it.copy(remoteFolderPath = path) }
    }

    fun enqueueSelectedDownload() {
        val state = _uiState.value
        val info: ExtractedMediaInfo = state.extractedInfo ?: return

        val (selector, label, ext, size) = if (state.advancedMode) {
            val fmt = info.formats.firstOrNull { it.formatId == state.selectedFormatId }
                ?: info.formats.firstOrNull()
            if (fmt != null) {
                Quad(
                    fmt.selectorExpression,
                    "${fmt.resolutionLabel} · ${fmt.ext.uppercase()}",
                    fmt.ext,
                    fmt.fileSizeBytes ?: 0L
                )
            } else {
                Quad("best", "Best Available", "mp4", 0L)
            }
        } else {
            val preset = info.presets.firstOrNull { it.formatId == state.selectedPresetId }
                ?: info.presets.firstOrNull()
            if (preset != null) {
                Quad(
                    preset.selectorExpression,
                    preset.title ?: preset.preset.label,
                    preset.outputExt,
                    preset.estimatedSizeBytes ?: 0L
                )
            } else {
                Quad("best", "Best Available", "mp4", 0L)
            }
        }

        val uploadDest = if (state.autoUploadToCloud) state.selectedRemoteSourceId else null
        val request = MediaDownloadRequest(
            url = info.url,
            title = info.title,
            uploader = info.uploader,
            thumbnailUrl = info.thumbnailUrl,
            extractorName = info.extractorName,
            sourceKind = info.sourceKind,
            formatId = selector,
            formatLabel = label,
            outputExt = ext,
            estimatedSizeBytes = size,
            destinationSourceId = uploadDest,
            destinationFolderPath = state.remoteFolderPath.trim(),
            autoUploadToCloud = state.autoUploadToCloud && !uploadDest.isNullOrBlank(),
            connectionCount = state.dlConnectionsPerFile
        )
        viewModelScope.launch {
            val duplicate = repository.findDuplicate(request)
            if (duplicate != null) {
                if (duplicate.existingTaskId != null &&
                    duplicate.existingStatus?.isActive == true
                ) {
                    _uiState.update { it.copy(extractedInfo = null) }
                    _messages.tryEmit(UiText.Plain("This video & quality is already downloading"))
                    return@launch
                }
                _uiState.update {
                    it.copy(
                        extractedInfo = null,
                        pendingDuplicate = duplicate
                    )
                }
                return@launch
            }
            repository.enqueueWithStrategy(request, DuplicateConflictStrategy.KEEP_BOTH)
            _uiState.update { it.copy(extractedInfo = null, urlInput = "", batchPreviewUrls = emptyList()) }
            _messages.tryEmit(UiText.Plain("Added to download queue"))
        }
    }

    fun resolveDuplicate(strategy: DuplicateConflictStrategy) {
        val conflict = _uiState.value.pendingDuplicate ?: return
        _uiState.update { it.copy(pendingDuplicate = null) }
        viewModelScope.launch {
            val existingId = conflict.existingTaskId
            if (strategy == DuplicateConflictStrategy.ASK &&
                existingId != null &&
                (conflict.existingStatus == MediaDownloadStatus.PAUSED ||
                    conflict.existingStatus == MediaDownloadStatus.FAILED)
            ) {
                repository.resume(existingId)
                _messages.tryEmit(UiText.Plain("Resumed existing download"))
                return@launch
            }
            repository.enqueueWithStrategy(conflict.request, strategy)
            _uiState.update { it.copy(urlInput = "", batchPreviewUrls = emptyList()) }
            val msg = when (strategy) {
                DuplicateConflictStrategy.REPLACE -> "Replacing existing download"
                DuplicateConflictStrategy.KEEP_BOTH -> "Saved as a separate copy in queue"
                DuplicateConflictStrategy.ASK -> "Added to download queue"
            }
            _messages.tryEmit(UiText.Plain(msg))
        }
    }

    fun dismissDuplicate() {
        _uiState.update { it.copy(pendingDuplicate = null) }
    }

    fun openBatchReview(urls: List<String>) {
        if (urls.isEmpty()) return
        batchProbeJob?.cancel()
        val distinct = urls.distinct()
        val candidates = distinct.map { link ->
            val isDirect = UrlExtractorUtils.isLikelyDirectFileUrl(link)
            val decodedSegment = decodeLastPathSegment(link)
            val ext = decodedSegment
                .substringAfterLast('.', "")
                .lowercase()
                .takeIf { it.isNotBlank() && it.length <= 5 && it.all { ch -> ch.isLetterOrDigit() } }
                ?: if (isDirect) "bin" else "mp4"
            val baseName = decodedSegment
                .substringBeforeLast('.')
                .takeIf { it.isNotBlank() }
                ?: decodedSegment.ifBlank { "Download" }
            BatchDownloadCandidate(
                url = link,
                fileName = baseName,
                ext = ext,
                isDirect = isDirect,
                sizeBytes = null,
                selected = true,
                probing = isDirect
            )
        }
        _uiState.update {
            it.copy(
                pendingBatchItems = candidates,
                extractError = null
            )
        }
        batchProbeJob = viewModelScope.launch {
            val semaphore = Semaphore(4)
            candidates.filter { it.isDirect }.forEach { item ->
                launch(Dispatchers.IO) {
                    val probed = semaphore.withPermit { probeDirectLink(item.url) }
                    _uiState.update { state ->
                        state.copy(
                            pendingBatchItems = state.pendingBatchItems.map { existing ->
                                if (existing.url != item.url) existing
                                else existing.copy(
                                    fileName = probed.fileName ?: existing.fileName,
                                    ext = probed.ext ?: existing.ext,
                                    sizeBytes = probed.sizeBytes,
                                    probing = false
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    fun toggleBatchItem(url: String) {
        _uiState.update { state ->
            state.copy(
                pendingBatchItems = state.pendingBatchItems.map { item ->
                    if (item.url == url) item.copy(selected = !item.selected) else item
                }
            )
        }
    }

    fun toggleSelectAllBatch(selected: Boolean) {
        _uiState.update { state ->
            state.copy(
                pendingBatchItems = state.pendingBatchItems.map { it.copy(selected = selected) }
            )
        }
    }

    fun dismissBatchReview() {
        batchProbeJob?.cancel()
        _uiState.update { it.copy(pendingBatchItems = emptyList()) }
    }

    fun confirmBatchDownload() {
        val state = _uiState.value
        val selected = state.pendingBatchItems.filter { it.selected }
        if (selected.isEmpty()) return
        batchProbeJob?.cancel()
        viewModelScope.launch {
            var queued = 0
            selected.forEach { item ->
                val req = MediaDownloadRequest(
                    url = item.url,
                    title = item.fileName,
                    extractorName = if (item.isDirect) "Direct HTTP" else "Web Media",
                    sourceKind = if (item.isDirect) MediaSourceKind.DIRECT_HTTP else MediaSourceKind.VIDEO_SITE,
                    formatId = if (item.isDirect) "direct" else "bestvideo+bestaudio/best",
                    formatLabel = if (item.isDirect) "Direct (${item.ext.uppercase()})" else "Best Available",
                    outputExt = item.ext,
                    estimatedSizeBytes = item.sizeBytes ?: 0L,
                    connectionCount = state.dlConnectionsPerFile
                )
                repository.enqueueWithStrategy(req, DuplicateConflictStrategy.KEEP_BOTH)
                queued++
            }
            _uiState.update {
                it.copy(
                    pendingBatchItems = emptyList(),
                    urlInput = "",
                    batchPreviewUrls = emptyList()
                )
            }
            _messages.tryEmit(UiText.Plain("Added $queued links to download queue"))
        }
    }

    private fun decodeLastPathSegment(url: String): String {
        val raw = url.substringAfterLast('/').substringBefore('?').substringBefore('#')
        return runCatching { URLDecoder.decode(raw, StandardCharsets.UTF_8.name()) }.getOrDefault(raw)
    }

    private fun probeDirectLink(url: String): ProbeResult = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "HEAD"
            instanceFollowRedirects = true
            connectTimeout = 5000
            readTimeout = 5000
            setRequestProperty("User-Agent", "Mozilla/5.0")
        }
        try {
            val code = conn.responseCode
            val contentLength = conn.getHeaderField("Content-Length")?.toLongOrNull()?.takeIf { it > 0L }
            val disp = conn.getHeaderField("Content-Disposition")
            val dispName = disp?.let {
                Regex("""filename\*?=(?:UTF-8''|")?([^";\r\n]+)""", RegexOption.IGNORE_CASE)
                    .find(it)?.groupValues?.getOrNull(1)
                    ?.let { raw -> runCatching { URLDecoder.decode(raw, StandardCharsets.UTF_8.name()) }.getOrDefault(raw) }
            }?.takeIf { it.isNotBlank() }
            if (code in 200..399) {
                val ext = dispName?.substringAfterLast('.', "")?.lowercase()?.takeIf { it.length in 1..5 }
                val base = dispName?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
                ProbeResult(fileName = base, ext = ext, sizeBytes = contentLength)
            } else {
                ProbeResult(null, null, null)
            }
        } finally {
            conn.disconnect()
        }
    }.getOrDefault(ProbeResult(null, null, null))

    private data class ProbeResult(
        val fileName: String?,
        val ext: String?,
        val sizeBytes: Long?
    )

    fun enqueueBatchUrls(urls: List<String>) {
        if (urls.isEmpty()) return
        val state = _uiState.value
        viewModelScope.launch {
            var queued = 0
            urls.forEach { link ->
                val isDirect = UrlExtractorUtils.isLikelyDirectFileUrl(link)
                val guessedName = link.substringAfterLast('/').substringBefore('?')
                    .substringBeforeLast('.')
                    .takeIf { it.isNotBlank() } ?: "Download"
                val ext = link.substringAfterLast('/').substringBefore('?')
                    .substringAfterLast('.', "")
                    .lowercase()
                    .takeIf { it.isNotBlank() && it.length <= 5 }
                    ?: if (isDirect) "bin" else "mp4"
                val req = MediaDownloadRequest(
                    url = link,
                    title = guessedName,
                    extractorName = if (isDirect) "Direct HTTP" else "Web Media",
                    sourceKind = if (isDirect) MediaSourceKind.DIRECT_HTTP else MediaSourceKind.VIDEO_SITE,
                    formatId = if (isDirect) "direct" else "bestvideo+bestaudio/best",
                    formatLabel = if (isDirect) "Direct (${ext.uppercase()})" else "Best Available",
                    outputExt = ext,
                    connectionCount = state.dlConnectionsPerFile
                )
                repository.enqueueWithStrategy(req, DuplicateConflictStrategy.KEEP_BOTH)
                queued++
            }
            _uiState.update { it.copy(urlInput = "", batchPreviewUrls = emptyList()) }
            _messages.tryEmit(UiText.Plain("Added $queued links to download queue"))
        }
    }

    fun refreshTaskUrl(taskId: String, newUrl: String) {
        viewModelScope.launch {
            val ok = repository.updateTaskUrl(taskId, newUrl)
            _messages.tryEmit(
                UiText.Plain(
                    if (ok) "Link updated — resuming download"
                    else "Enter a valid http:// or https:// link"
                )
            )
        }
    }

    fun pause(id: String) = viewModelScope.launch { repository.pause(id) }

    fun resume(id: String) = viewModelScope.launch { repository.resume(id) }

    fun retry(id: String) = viewModelScope.launch { repository.retry(id) }

    fun cancel(id: String) = viewModelScope.launch { repository.cancel(id) }

    fun retryCloudUpload(id: String) = viewModelScope.launch { repository.retryCloudUpload(id) }

    fun clearFinished() = viewModelScope.launch { repository.clearFinished() }

    fun refreshYouTubeSession() {
        _uiState.update { it.copy(hasYouTubeSession = engine.hasYouTubeSession.value) }
    }

    fun saveYouTubeCookiesText(raw: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            when (engine.saveYouTubeCookies(raw)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(hasYouTubeSession = true, extractError = null) }
                    onResult(true)
                }
                is AppResult.Failure -> onResult(false)
            }
        }
    }

    fun importYouTubeFromDesktopBrowser(onResult: (importedBrowser: String?) -> Unit) {
        viewModelScope.launch {
            when (val res = engine.importYouTubeCookiesFromBrowser()) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(hasYouTubeSession = true, extractError = null) }
                    onResult(res.value)
                }
                is AppResult.Failure -> onResult(null)
            }
        }
    }

    fun clearYouTubeSession() {
        viewModelScope.launch {
            engine.clearYouTubeCookies()
            _uiState.update { it.copy(hasYouTubeSession = false) }
        }
    }

    private fun formatError(error: AppError): String = when (error) {
        AppError.NetworkUnavailable -> "No internet connection"
        is AppError.Timeout -> "Connection timed out"
        AppError.NotFound -> "Media not found or unavailable"
        AppError.AuthenticationRequired -> "Authentication required"
        is AppError.AuthenticationFailed -> error.reason ?: "Authentication failed"
        is AppError.PermissionDenied -> error.permission ?: "Access denied by source"
        is AppError.UnsupportedOperation -> error.reason ?: "Unsupported URL or format"
        is AppError.TransferFailed -> error.reason ?: "Download failed"
        is AppError.Unknown -> error.message ?: "Unexpected error"
        else -> error.toString()
    }

    private data class Quad(
        val selector: String,
        val label: String,
        val ext: String,
        val sizeBytes: Long
    )
}
