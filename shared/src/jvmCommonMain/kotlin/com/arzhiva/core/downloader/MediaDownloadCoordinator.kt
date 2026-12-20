package com.arzhiva.core.downloader

import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.common.SafeLog
import com.arzhiva.core.common.runCatchingCancellable
import com.arzhiva.core.downloader.pro.DownloadSegment
import com.arzhiva.core.files.AppStoragePaths
import com.arzhiva.core.files.DownloadWriter
import com.arzhiva.core.files.Hashing
import com.arzhiva.core.files.MimeTypes
import com.arzhiva.core.transfer.CrossSourceTransferCoordinator
import com.arzhiva.data.local.dao.MediaDownloadDao
import com.arzhiva.data.local.entity.MediaDownloadEntity
import com.arzhiva.domain.downloader.MediaDownloadProgress
import com.arzhiva.domain.downloader.MediaDownloadStatus
import com.arzhiva.domain.downloader.MediaDownloadTask
import com.arzhiva.domain.downloader.MediaDownloaderEngine
import com.arzhiva.domain.downloader.MediaSourceKind
import com.arzhiva.domain.model.FileCategory
import com.arzhiva.domain.repository.SettingsRepository
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.storage.CrossSourceTransferMode
import com.arzhiva.domain.storage.CrossSourceTransferProgress
import com.arzhiva.domain.storage.CrossSourceTransferRequest
import com.arzhiva.domain.storage.StorageEntry
import com.arzhiva.domain.storage.StorageProviderType
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Executes pending media downloads and optional independent cloud uploads.
 * Download and upload stages are strictly separated: a cloud upload interruption never discards
 * or restarts a completed local download. Supports up to `maxConcurrent` parallel downloads and
 * live speed-limit updates.
 */
class MediaDownloadCoordinator(
    private val dao: MediaDownloadDao,
    private val engine: MediaDownloaderEngine,
    private val directHttpEngine: DirectHttpDownloadEngine,
    private val downloadWriter: DownloadWriter,
    private val storagePaths: AppStoragePaths,
    private val storageSourceRepository: StorageSourceRepository,
    private val crossSourceTransferCoordinator: CrossSourceTransferCoordinator,
    private val settingsRepository: SettingsRepository
) {
    private val stoppedTaskIds = ConcurrentHashMap.newKeySet<String>()
    private val inFlightTaskIds = ConcurrentHashMap.newKeySet<String>()
    private val claimMutex = Mutex()

    fun cancelActiveTask(taskId: String) {
        stoppedTaskIds.add(taskId)
        engine.cancelTask(taskId)
        directHttpEngine.cancelTask(taskId)
    }

    suspend fun recoverInterruptedTasks() {
        val now = System.currentTimeMillis()
        dao.resetInterruptedDownloads(now)
        dao.resetInterruptedUploads(now)
    }

    suspend fun hasPendingWork(): Boolean = dao.nextPending() != null

    suspend fun drainNext(isStopped: () -> Boolean): Boolean {
        val entity = claimNextPending() ?: return false
        try {
            when (entity.status) {
                MediaDownloadStatus.QUEUED,
                MediaDownloadStatus.DOWNLOADING -> processDownload(entity, isStopped)
                MediaDownloadStatus.WAITING_UPLOAD,
                MediaDownloadStatus.UPLOADING -> processCloudUpload(entity, isStopped)
                else -> Unit
            }
        } finally {
            inFlightTaskIds.remove(entity.id)
        }
        return true
    }

    /**
     * Drains all pending downloads and uploads using up to `dlMaxConcurrent` worker coroutines
     * in parallel, applying the configured speed limit dynamically.
     */
    suspend fun drainQueueConcurrently(isStopped: () -> Boolean) {
        val prefs = runCatching { settingsRepository.preferences.first() }.getOrNull()
        if (prefs != null) {
            directHttpEngine.applySpeedLimitKbps(prefs.dlSpeedLimitKbps)
        }
        val concurrency = (prefs?.dlMaxConcurrent ?: 3).coerceIn(1, 4)
        if (concurrency <= 1) {
            while (!isStopped()) {
                if (!drainNext(isStopped)) break
            }
            return
        }
        coroutineScope {
            val workers = (0 until concurrency).map { slot ->
                async(Dispatchers.IO) {
                    if (slot > 0) delay(slot * 80L)
                    while (!isStopped()) {
                        val processed = drainNext(isStopped)
                        if (!processed) break
                    }
                }
            }
            workers.awaitAll()
        }
    }

    private suspend fun claimNextPending(): MediaDownloadEntity? = claimMutex.withLock {
        val candidates = dao.nextPendingBatch(limit = 8)
        val candidate = candidates.firstOrNull { it.id !in inFlightTaskIds } ?: return@withLock null
        inFlightTaskIds.add(candidate.id)
        val claimedStatus = if (candidate.status == MediaDownloadStatus.WAITING_UPLOAD) {
            MediaDownloadStatus.UPLOADING
        } else {
            MediaDownloadStatus.DOWNLOADING
        }
        dao.updateStatus(candidate.id, claimedStatus, null, System.currentTimeMillis())
        candidate.copy(status = claimedStatus)
    }

    private suspend fun processDownload(
        entity: MediaDownloadEntity,
        isStopped: () -> Boolean
    ) {
        val task = entity.toDomain()
        stoppedTaskIds.remove(task.id)
        val stageDir = File(storagePaths.cacheDir, "media_dl_staging/${task.id}").apply { mkdirs() }
        val isCancelledOrPaused: () -> Boolean = {
            isStopped() || task.id in stoppedTaskIds
        }

        dao.updateProgress(
            id = task.id,
            status = MediaDownloadStatus.DOWNLOADING,
            downloadedBytes = task.downloadedBytes,
            totalBytes = task.totalBytes,
            progressPercent = task.progressPercent,
            speedBytesPerSecond = 0L,
            etaSeconds = null,
            activeConnections = 0,
            segmentsJson = task.segmentsJson,
            etag = task.etag,
            updatedAt = System.currentTimeMillis()
        )

        var lastDbProgressMs = 0L
        val onProgress: suspend (MediaDownloadProgress) -> Unit = { progress ->
            val now = System.currentTimeMillis()
            val forceFlush = progress.status == MediaDownloadStatus.PAUSED ||
                progress.status == MediaDownloadStatus.MUXING
            if (forceFlush || now - lastDbProgressMs >= DB_PROGRESS_THROTTLE_MS) {
                lastDbProgressMs = now
                dao.updateProgress(
                    id = task.id,
                    status = progress.status,
                    downloadedBytes = progress.downloadedBytes,
                    totalBytes = progress.totalBytes,
                    progressPercent = progress.percent,
                    speedBytesPerSecond = progress.speedBytesPerSecond,
                    etaSeconds = progress.etaSeconds,
                    activeConnections = progress.activeConnections,
                    segmentsJson = progress.segmentsJson,
                    etag = progress.etag,
                    updatedAt = now
                )
            }
        }

        val result = try {
            if (task.sourceKind == MediaSourceKind.DIRECT_HTTP) {
                directHttpEngine.download(task, stageDir.absolutePath, isCancelledOrPaused, onProgress)
            } else {
                engine.download(task, stageDir.absolutePath, isCancelledOrPaused, onProgress)
            }
        } catch (e: CancellationException) {
            val latest = dao.getById(task.id)
            if (latest != null && latest.status != MediaDownloadStatus.PAUSED && latest.status != MediaDownloadStatus.CANCELLED) {
                dao.updateStatus(task.id, MediaDownloadStatus.QUEUED, null, System.currentTimeMillis())
            }
            return
        }

        when (result) {
            is AppResult.Failure -> {
                val latest = dao.getById(task.id)
                if (latest?.status == MediaDownloadStatus.PAUSED || latest?.status == MediaDownloadStatus.CANCELLED) {
                    if (latest.status == MediaDownloadStatus.CANCELLED) {
                        stageDir.deleteRecursively()
                    }
                    return
                }
                dao.updateStatus(
                    id = task.id,
                    status = MediaDownloadStatus.FAILED,
                    errorMessage = formatError(result.error),
                    updatedAt = System.currentTimeMillis()
                )
            }

            is AppResult.Success -> {
                val artifact = result.value
                val stagedFile = File(artifact.stagedFilePath)
                if (!stagedFile.exists() || stagedFile.length() <= 0L) {
                    dao.updateStatus(
                        id = task.id,
                        status = MediaDownloadStatus.FAILED,
                        errorMessage = "Downloaded file could not be verified",
                        updatedAt = System.currentTimeMillis()
                    )
                    stageDir.deleteRecursively()
                    return
                }

                val prefs = runCatching { settingsRepository.preferences.first() }.getOrNull()
                val targetFolder = resolveLocalSubfolder(
                    fileName = artifact.fileName,
                    mimeType = artifact.mimeType,
                    autoCategorize = prefs?.dlAutoCategorize == true
                )
                val savedPath = withContext(Dispatchers.IO) {
                    downloadWriter.write(
                        fileName = artifact.fileName,
                        mimeType = artifact.mimeType,
                        folderPath = targetFolder,
                        replaceExisting = task.replaceExisting
                    ) { out ->
                        stagedFile.inputStream().buffered(IO_BUFFER_BYTES).use { input ->
                            input.copyTo(out, IO_BUFFER_BYTES)
                        }
                    }
                }

                if (savedPath.isNullOrBlank()) {
                    dao.updateStatus(
                        id = task.id,
                        status = MediaDownloadStatus.FAILED,
                        errorMessage = "Could not save file to device Downloads",
                        updatedAt = System.currentTimeMillis()
                    )
                    return
                }

                val sha256 = withContext(Dispatchers.IO) {
                    Hashing.sha256(stagedFile)
                }
                stageDir.deleteRecursively()

                indexDownloadedLocalFile(
                    localPath = savedPath,
                    fileName = artifact.fileName,
                    mimeType = artifact.mimeType,
                    sizeBytes = artifact.sizeBytes,
                    sha256 = sha256
                )

                val shouldUpload = task.autoUploadToCloud &&
                    !task.destinationSourceId.isNullOrBlank() &&
                    task.destinationSourceId != "local:device"

                val now = System.currentTimeMillis()
                dao.updateActualSha256(task.id, sha256)
                dao.markFinished(
                    id = task.id,
                    status = if (shouldUpload) MediaDownloadStatus.WAITING_UPLOAD else MediaDownloadStatus.COMPLETED,
                    localPath = savedPath,
                    sizeBytes = artifact.sizeBytes,
                    uploadErrorMessage = null,
                    updatedAt = now,
                    completedAt = if (shouldUpload) null else now
                )

                if (shouldUpload) {
                    val refreshed = dao.getById(task.id)
                    if (refreshed != null && !isStopped()) {
                        processCloudUpload(refreshed, isStopped)
                    }
                }
            }
        }
    }

    private suspend fun processCloudUpload(
        entity: MediaDownloadEntity,
        isStopped: () -> Boolean
    ) {
        if (isStopped()) return
        val localPath = entity.localPath?.takeIf { File(it).exists() }
        if (localPath == null) {
            dao.markFinished(
                id = entity.id,
                status = MediaDownloadStatus.COMPLETED,
                localPath = entity.localPath.orEmpty(),
                sizeBytes = entity.totalBytes,
                uploadErrorMessage = "Local file unavailable for cloud upload",
                updatedAt = System.currentTimeMillis(),
                completedAt = System.currentTimeMillis()
            )
            return
        }

        val destSourceId = entity.destinationSourceId
        val destSource = destSourceId?.let { storageSourceRepository.getSource(it) }
        val localSource = storageSourceRepository.ensureLocalSource()
        if (destSource == null || destSource.type == StorageProviderType.LOCAL) {
            dao.markFinished(
                id = entity.id,
                status = MediaDownloadStatus.COMPLETED,
                localPath = localPath,
                sizeBytes = entity.totalBytes,
                uploadErrorMessage = null,
                updatedAt = System.currentTimeMillis(),
                completedAt = System.currentTimeMillis()
            )
            return
        }

        val file = File(localPath)
        val mimeType = MimeTypes.byExtension[entity.outputExt.lowercase()] ?: MimeTypes.GENERIC
        val entry = StorageEntry(
            entryId = "local:${file.absolutePath}",
            sourceId = localSource.id,
            sourceType = StorageProviderType.LOCAL,
            parentPath = file.parent.orEmpty(),
            path = file.absolutePath,
            name = file.name,
            isDirectory = false,
            sizeBytes = file.length(),
            mimeType = mimeType,
            category = FileCategory.fromMimeType(mimeType),
            modifiedAt = file.lastModified(),
            localPath = file.absolutePath
        )

        dao.updateStatus(entity.id, MediaDownloadStatus.UPLOADING, null, System.currentTimeMillis())

        var uploadFailure: String? = null
        runCatchingCancellable {
            crossSourceTransferCoordinator.transfer(
                CrossSourceTransferRequest(
                    entry = entry,
                    source = localSource,
                    destination = destSource,
                    destinationParentPath = entity.destinationFolderPath,
                    mode = CrossSourceTransferMode.COPY,
                    encryptDestination = false
                )
            ).collect { result ->
                when (result) {
                    is AppResult.Failure -> uploadFailure = formatError(result.error)
                    is AppResult.Success -> {
                        if (result.value is CrossSourceTransferProgress.Completed) {
                            uploadFailure = null
                        }
                    }
                }
            }
        }.onFailure { error ->
            if (error is CancellationException) throw error
            uploadFailure = error.message ?: "Cloud upload failed"
        }

        val now = System.currentTimeMillis()
        dao.markFinished(
            id = entity.id,
            status = MediaDownloadStatus.COMPLETED,
            localPath = localPath,
            sizeBytes = file.length(),
            uploadErrorMessage = uploadFailure,
            updatedAt = now,
            completedAt = now
        )
    }

    private suspend fun indexDownloadedLocalFile(
        localPath: String,
        fileName: String,
        mimeType: String,
        sizeBytes: Long,
        sha256: String?
    ) {
        val file = File(localPath)
        if (!file.exists()) return
        runCatching {
            val localSource = storageSourceRepository.ensureLocalSource()
            storageSourceRepository.indexEntryLocation(
                entry = StorageEntry(
                    entryId = "local:${file.absolutePath}",
                    sourceId = localSource.id,
                    sourceType = StorageProviderType.LOCAL,
                    parentPath = file.parent.orEmpty(),
                    path = file.absolutePath,
                    name = fileName,
                    isDirectory = false,
                    sizeBytes = sizeBytes,
                    mimeType = mimeType,
                    category = FileCategory.fromMimeType(mimeType),
                    modifiedAt = file.lastModified(),
                    contentHashSha256 = sha256,
                    localPath = file.absolutePath
                ),
                sha256 = sha256
            )
        }.onFailure { SafeLog.w(TAG, "Failed to index downloaded media in Room", it) }
    }

    private fun formatError(error: AppError): String = when (error) {
        AppError.NetworkUnavailable -> "No internet connection"
        is AppError.Timeout -> "Connection timed out"
        AppError.NotFound -> "Media not found or removed"
        AppError.AuthenticationRequired -> "Login or authentication required for this source"
        is AppError.AuthenticationFailed -> error.reason ?: "Authentication failed"
        is AppError.PermissionDenied -> error.permission ?: "Access restricted by source"
        is AppError.UnsupportedOperation -> error.reason ?: "Unsupported URL or format"
        is AppError.InsufficientStorage -> "Not enough free space on device"
        is AppError.TransferFailed -> error.reason ?: "Download failed"
        is AppError.Unknown -> error.message ?: "Unexpected error"
        else -> error.toString()
    }

    companion object {
        private const val TAG = "MediaDownloadCoordinator"
        const val LOCAL_SUBFOLDER = "Downloads"
        private const val IO_BUFFER_BYTES = 64 * 1024
        private const val DB_PROGRESS_THROTTLE_MS = 350L

        fun resolveLocalSubfolder(
            fileName: String,
            mimeType: String,
            autoCategorize: Boolean
        ): String {
            if (!autoCategorize) return LOCAL_SUBFOLDER
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return when {
                ext in setOf("zip", "rar", "7z", "tar", "gz", "xz", "bz2") -> "$LOCAL_SUBFOLDER/Archives"
                ext in setOf("apk", "deb", "exe", "msi", "dmg", "appimage") -> "$LOCAL_SUBFOLDER/Apps"
                mimeType.startsWith("video/") -> "$LOCAL_SUBFOLDER/Videos"
                mimeType.startsWith("audio/") -> "$LOCAL_SUBFOLDER/Music"
                mimeType.startsWith("image/") -> "$LOCAL_SUBFOLDER/Images"
                mimeType == "application/pdf" || mimeType.startsWith("text/") || ext in setOf("doc", "docx", "xls", "xlsx", "ppt", "pptx") ->
                    "$LOCAL_SUBFOLDER/Documents"
                else -> "$LOCAL_SUBFOLDER/Other"
            }
        }
    }
}

internal fun MediaDownloadEntity.toDomain(
    segmentFractions: List<Float> = emptyList()
): MediaDownloadTask = MediaDownloadTask(
    id = id,
    url = url,
    canonicalUrl = canonicalUrl.ifBlank { url },
    title = title,
    uploader = uploader,
    thumbnailUrl = thumbnailUrl,
    extractorName = extractorName,
    sourceKind = sourceKind,
    formatId = formatId,
    formatLabel = formatLabel,
    outputExt = outputExt,
    totalBytes = totalBytes,
    downloadedBytes = downloadedBytes,
    progressPercent = progressPercent,
    speedBytesPerSecond = speedBytesPerSecond,
    etaSeconds = etaSeconds,
    status = status,
    localPath = localPath,
    destinationSourceId = destinationSourceId,
    destinationFolderPath = destinationFolderPath,
    autoUploadToCloud = autoUploadToCloud,
    uploadErrorMessage = uploadErrorMessage,
    errorMessage = errorMessage,
    connectionCount = connectionCount,
    activeConnections = activeConnections,
    segmentsJson = segmentsJson,
    segmentFractions = segmentFractions,
    etag = etag,
    actualSha256 = actualSha256,
    replaceExisting = replaceExisting,
    createdAt = createdAt,
    updatedAt = updatedAt,
    completedAt = completedAt
)
