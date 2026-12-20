package com.arzhiva.data.repository

import com.arzhiva.core.downloader.DirectHttpDownloadEngine
import com.arzhiva.core.downloader.MediaDownloadCoordinator
import com.arzhiva.core.downloader.UrlExtractorUtils
import com.arzhiva.core.downloader.toDomain
import com.arzhiva.core.files.AppStoragePaths
import com.arzhiva.core.files.DownloadWriter
import com.arzhiva.core.files.FileNameUtils
import com.arzhiva.core.files.MimeTypes
import com.arzhiva.data.local.dao.MediaDownloadDao
import com.arzhiva.data.local.entity.MediaDownloadEntity
import com.arzhiva.domain.downloader.DuplicateDownloadConflict
import com.arzhiva.domain.downloader.DuplicateConflictStrategy
import com.arzhiva.domain.downloader.MediaDownloadRepository
import com.arzhiva.domain.downloader.MediaDownloadRequest
import com.arzhiva.domain.downloader.MediaDownloadScheduler
import com.arzhiva.domain.downloader.MediaDownloadStatus
import com.arzhiva.domain.downloader.MediaDownloadTask
import com.arzhiva.domain.downloader.MediaDownloaderEngine
import com.arzhiva.domain.downloader.MediaSourceKind
import com.arzhiva.domain.repository.SettingsRepository
import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class MediaDownloadRepositoryImpl(
    private val dao: MediaDownloadDao,
    private val scheduler: MediaDownloadScheduler,
    private val engine: MediaDownloaderEngine,
    private val directHttpEngine: DirectHttpDownloadEngine,
    private val downloadWriter: DownloadWriter,
    private val storagePaths: AppStoragePaths,
    private val settingsRepository: SettingsRepository
) : MediaDownloadRepository {

    override fun observeTasks(): Flow<List<MediaDownloadTask>> =
        dao.observeAll().map { list ->
            list.map { entity ->
                entity.toDomain(directHttpEngine.decodeSegmentFractions(entity.segmentsJson))
            }
        }

    override fun observeActiveCount(): Flow<Int> = dao.observeActiveCount()

    override suspend fun getTask(id: String): MediaDownloadTask? =
        dao.getById(id)?.let { it.toDomain(directHttpEngine.decodeSegmentFractions(it.segmentsJson)) }

    override suspend fun findDuplicate(request: MediaDownloadRequest): DuplicateDownloadConflict? {
        val rawUrl = request.url.trim()
        val canonical = UrlExtractorUtils.canonicalUrl(rawUrl)
        val matches = dao.findByUrl(canonical, rawUrl)
        val scopedTitle = qualityScopedTitle(request)

        val sameQualityMatch = matches.firstOrNull { row ->
            isSameQuality(row, request) &&
                when {
                    row.status.isActive || row.status == MediaDownloadStatus.PAUSED -> true
                    row.status == MediaDownloadStatus.COMPLETED ->
                        row.localPath?.let { pathExists(it) } == true
                    else -> false
                }
        }

        if (sameQualityMatch != null) {
            val existingName = sameQualityMatch.localPath?.let { File(it).name }
                ?: targetFileName(scopedTitle, request.outputExt)
            val diskSize = sameQualityMatch.localPath
                ?.let { runCatching { File(it).takeIf(File::exists)?.length() }.getOrNull() }
                ?: sameQualityMatch.totalBytes
            return DuplicateDownloadConflict(
                request = request,
                existingTaskId = sameQualityMatch.id,
                existingStatus = sameQualityMatch.status,
                existingLocalPath = sameQualityMatch.localPath,
                existingFileName = existingName,
                existingSizeBytes = diskSize,
                matchedBySameQuality = true
            )
        }

        val prefs = runCatching { settingsRepository.preferences.first() }.getOrNull()
        val targetName = targetFileName(scopedTitle, request.outputExt)
        val mime = MimeTypes.byExtension[request.outputExt.lowercase()] ?: MimeTypes.GENERIC
        val subfolder = MediaDownloadCoordinator.resolveLocalSubfolder(
            fileName = targetName,
            mimeType = mime,
            autoCategorize = prefs?.dlAutoCategorize == true
        )
        val existingDiskPath = downloadWriter.findExistingPath(targetName, subfolder)
        if (!existingDiskPath.isNullOrBlank()) {
            val size = runCatching { File(existingDiskPath).takeIf(File::exists)?.length() ?: 0L }.getOrDefault(0L)
            // If another quality already owns that untagged filename, do not raise a false conflict.
            val ownedByDifferentQuality = matches.any { row ->
                !isSameQuality(row, request) &&
                    (row.localPath == existingDiskPath ||
                        targetFileName(row.title, row.outputExt).equals(targetName, ignoreCase = true))
            }
            if (!ownedByDifferentQuality) {
                return DuplicateDownloadConflict(
                    request = request,
                    existingLocalPath = existingDiskPath,
                    existingFileName = targetName,
                    existingSizeBytes = size,
                    matchedBySameQuality = false
                )
            }
        }
        return null
    }

    override suspend fun enqueue(request: MediaDownloadRequest): MediaDownloadTask =
        enqueueWithStrategy(request, request.conflictStrategy)

    override suspend fun enqueueWithStrategy(
        request: MediaDownloadRequest,
        strategy: DuplicateConflictStrategy
    ): MediaDownloadTask {
        val rawUrl = request.url.trim()
        val canonical = UrlExtractorUtils.canonicalUrl(rawUrl)
        val prefs = runCatching { settingsRepository.preferences.first() }.getOrNull()
        val connections = (prefs?.dlConnectionsPerFile ?: request.connectionCount).coerceIn(1, 16)
        val mime = MimeTypes.byExtension[request.outputExt.lowercase()] ?: MimeTypes.GENERIC

        var finalTitle = qualityScopedTitle(request)
        var replaceExisting = false

        when (strategy) {
            DuplicateConflictStrategy.REPLACE -> {
                replaceExisting = true
                val matches = dao.findByUrl(canonical, rawUrl).filter { old ->
                    isSameQuality(old, request)
                }
                matches.forEach { old ->
                    if (old.status.isActive) {
                        engine.cancelTask(old.id)
                        scheduler.cancel(old.id)
                    }
                    val oldSub = MediaDownloadCoordinator.resolveLocalSubfolder(
                        fileName = targetFileName(old.title, old.outputExt),
                        mimeType = mime,
                        autoCategorize = prefs?.dlAutoCategorize == true
                    )
                    downloadWriter.deleteExisting(
                        localPath = old.localPath,
                        fileName = targetFileName(old.title, old.outputExt),
                        folderPath = oldSub
                    )
                    File(storagePaths.cacheDir, "media_dl_staging/${old.id}").deleteRecursively()
                    dao.deleteById(old.id)
                }
                val fileName = targetFileName(finalTitle, request.outputExt)
                val targetSub = MediaDownloadCoordinator.resolveLocalSubfolder(
                    fileName = fileName,
                    mimeType = mime,
                    autoCategorize = prefs?.dlAutoCategorize == true
                )
                downloadWriter.deleteExisting(fileName = fileName, folderPath = targetSub)
            }

            DuplicateConflictStrategy.KEEP_BOTH -> {
                val base = finalTitle
                val ext = request.outputExt.ifBlank { "mp4" }
                val targetSub = MediaDownloadCoordinator.resolveLocalSubfolder(
                    fileName = targetFileName(base, ext),
                    mimeType = mime,
                    autoCategorize = prefs?.dlAutoCategorize == true
                )
                val existingTitles = dao.findByUrl(canonical, rawUrl).map { it.title }.toSet()
                var counter = 2
                while (
                    existingTitles.contains(finalTitle) ||
                    downloadWriter.findExistingPath(targetFileName(finalTitle, ext), targetSub) != null
                ) {
                    finalTitle = "$base ($counter)"
                    counter++
                }
            }

            DuplicateConflictStrategy.ASK -> Unit
        }

        val now = System.currentTimeMillis()
        val entity = MediaDownloadEntity(
            id = UUID.randomUUID().toString(),
            url = rawUrl,
            canonicalUrl = canonical,
            title = finalTitle,
            uploader = request.uploader,
            thumbnailUrl = request.thumbnailUrl,
            extractorName = request.extractorName,
            sourceKind = request.sourceKind,
            formatId = request.formatId,
            formatLabel = request.formatLabel,
            outputExt = request.outputExt.ifBlank { "mp4" },
            totalBytes = request.estimatedSizeBytes.coerceAtLeast(0L),
            status = MediaDownloadStatus.QUEUED,
            destinationSourceId = request.destinationSourceId,
            destinationFolderPath = request.destinationFolderPath,
            autoUploadToCloud = request.autoUploadToCloud,
            connectionCount = connections,
            replaceExisting = replaceExisting,
            createdAt = now,
            updatedAt = now
        )
        dao.upsert(entity)
        scheduler.kick()
        return entity.toDomain()
    }

    override suspend fun updateTaskUrl(id: String, newUrl: String): Boolean {
        val cleaned = newUrl.trim()
        if (!UrlExtractorUtils.isValidHttpUrl(cleaned)) return false
        dao.getById(id) ?: return false
        dao.updateSourceUrlAndRequeue(id, cleaned, System.currentTimeMillis())
        scheduler.kick()
        return true
    }

    override fun applySpeedLimitKbps(limitKbps: Int) {
        directHttpEngine.applySpeedLimitKbps(limitKbps)
    }

    private fun qualityToken(
        formatLabel: String,
        sourceKind: MediaSourceKind
    ): String? {
        if (sourceKind == MediaSourceKind.DIRECT_HTTP) return null
        val resMatch = RESOLUTION_REGEX.find(formatLabel)
        if (resMatch != null) return resMatch.value.lowercase()
        if (formatLabel.contains("audio", ignoreCase = true)) return "Audio"
        return null
    }

    private fun qualityScopedTitle(request: MediaDownloadRequest): String {
        val base = request.title.ifBlank { "Video" }
        val token = qualityToken(request.formatLabel, request.sourceKind) ?: return base
        val bracketed = "[$token]"
        val parens = "($token)"
        return if (base.contains(bracketed, ignoreCase = true) || base.contains(parens, ignoreCase = true)) {
            base
        } else {
            "$base $bracketed"
        }
    }

    private fun isSameQuality(row: MediaDownloadEntity, request: MediaDownloadRequest): Boolean {
        val rowToken = qualityToken(row.formatLabel, row.sourceKind)
        val reqToken = qualityToken(request.formatLabel, request.sourceKind)
        if (rowToken != null && reqToken != null) {
            return rowToken.equals(reqToken, ignoreCase = true) &&
                row.outputExt.equals(request.outputExt.ifBlank { "mp4" }, ignoreCase = true)
        }
        return row.formatId == request.formatId || row.formatLabel.equals(request.formatLabel, ignoreCase = true)
    }

    private fun targetFileName(title: String, outputExt: String): String {
        val cleanBase = FileNameUtils.sanitize(title).ifBlank { "video" }
        val ext = outputExt.ifBlank { "mp4" }
        return if (cleanBase.endsWith(".$ext", ignoreCase = true)) cleanBase else "$cleanBase.$ext"
    }

    private fun pathExists(path: String): Boolean {
        if (path.startsWith("content://")) return true
        return runCatching { File(path).exists() }.getOrDefault(false)
    }

    override suspend fun pause(id: String) {
        val existing = dao.getById(id) ?: return
        if (!existing.status.isActive) return
        dao.updateStatus(id, MediaDownloadStatus.PAUSED, null, System.currentTimeMillis())
        engine.cancelTask(id)
        scheduler.cancel(id)
    }

    override suspend fun resume(id: String) {
        val existing = dao.getById(id) ?: return
        if (existing.status != MediaDownloadStatus.PAUSED && existing.status != MediaDownloadStatus.FAILED) return
        val nextStatus = if (!existing.localPath.isNullOrBlank() && existing.autoUploadToCloud) {
            MediaDownloadStatus.WAITING_UPLOAD
        } else {
            MediaDownloadStatus.QUEUED
        }
        dao.updateStatus(id, nextStatus, null, System.currentTimeMillis())
        scheduler.kick()
    }

    override suspend fun retry(id: String) {
        val existing = dao.getById(id) ?: return
        val nextStatus = if (!existing.localPath.isNullOrBlank() && existing.autoUploadToCloud && existing.uploadErrorMessage != null) {
            MediaDownloadStatus.WAITING_UPLOAD
        } else {
            MediaDownloadStatus.QUEUED
        }
        dao.updateStatus(id, nextStatus, null, System.currentTimeMillis())
        scheduler.kick()
    }

    override suspend fun cancel(id: String) {
        dao.updateStatus(id, MediaDownloadStatus.CANCELLED, null, System.currentTimeMillis())
        engine.cancelTask(id)
        scheduler.cancel(id)
        File(storagePaths.cacheDir, "media_dl_staging/$id").deleteRecursively()
    }

    override suspend fun clearFinished() {
        dao.clearFinished()
    }

    override suspend fun retryCloudUpload(id: String) {
        val existing = dao.getById(id) ?: return
        if (existing.localPath.isNullOrBlank()) return
        dao.updateStatus(id, MediaDownloadStatus.WAITING_UPLOAD, null, System.currentTimeMillis())
        scheduler.kick()
    }

    private companion object {
        val RESOLUTION_REGEX = Regex("(\\d{3,4}p(?:\\d{2})?)", RegexOption.IGNORE_CASE)
    }
}
