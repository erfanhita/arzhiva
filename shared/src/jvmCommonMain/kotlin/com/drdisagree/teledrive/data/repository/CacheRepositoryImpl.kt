package com.drdisagree.teledrive.data.repository

import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.StorageInspector
import com.drdisagree.teledrive.core.media.ThumbnailMemoryCache
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.data.local.dao.CacheDao
import com.drdisagree.teledrive.data.local.dao.FileDao
import com.drdisagree.teledrive.data.local.dao.ThumbnailDao
import com.drdisagree.teledrive.data.local.dao.TransferDao
import com.drdisagree.teledrive.data.local.entity.CacheEntryEntity
import com.drdisagree.teledrive.data.local.entity.CacheEntryType
import com.drdisagree.teledrive.domain.repository.CacheRepository
import com.drdisagree.teledrive.domain.repository.CacheStats
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class CacheRepositoryImpl(
    private val storagePaths: AppStoragePaths,
    private val telegramClient: TelegramClient,
    private val cacheDao: CacheDao,
    private val thumbnailDao: ThumbnailDao,
    private val storageInspector: StorageInspector,
    private val thumbnailMemoryCache: ThumbnailMemoryCache,
    private val fileDao: FileDao? = null,
    private val transferDao: TransferDao? = null
) : CacheRepository {

    private val stats = MutableStateFlow(CacheStats(0, 0, 0, 0, 0))

    override fun observeStats(): Flow<CacheStats> = stats

    override suspend fun refreshStats() {
        stats.value = CacheStats(
            thumbnailBytes = thumbnailDao.totalSizeBytes() +
                    storageInspector.directorySize(localVideoThumbnailDir()),
            previewBytes = cacheDao.sizeByType(CacheEntryType.PREVIEW),
            streamBytes = cacheDao.sizeByType(CacheEntryType.STREAM),
            tempBytes = cacheDao.sizeByType(CacheEntryType.TEMP) +
                    stagingSize() +
                    partSize() +
                    uploadThumbnailSize() +
                    crossImportsSize(),
            tdlibBytes = storageInspector.directorySize(tdlibFilesDir())
        )
    }

    override suspend fun clearThumbnails() {
        thumbnailDir().deleteRecursively()
        localVideoThumbnailDir().deleteRecursively()
        uploadThumbnailDir().deleteRecursively()
        thumbnailDao.deleteAll()
        thumbnailMemoryCache.clear()
        refreshStats()
    }

    override suspend fun clearLinkThumbnails() {
        for (thumbnail in thumbnailDao.textFileThumbnails()) {
            File(thumbnail.path).delete()
            thumbnailDao.delete(thumbnail.fileId)
            thumbnailMemoryCache.remove(thumbnail.fileId)
        }
        refreshStats()
    }

    override suspend fun clearTemp() {
        clearType(CacheEntryType.TEMP)
        stagingDir().deleteRecursively()
        assemblyDir().deleteRecursively()
        uploadThumbnailDir().deleteRecursively()
        clearUnreferencedCrossImports()
        refreshStats()
    }

    override suspend fun clearAll() {
        clearThumbnails()
        clearType(CacheEntryType.PREVIEW)
        clearType(CacheEntryType.STREAM)
        clearTemp()
        runCatching { telegramClient.clearDownloadedFiles() }
            .onFailure { SafeLog.w(TAG, "Clearing Telegram's downloads failed", it) }
        refreshStats()
    }

    override suspend fun enforceLimit(maxBytes: Long) {
        refreshStats()
        var total = stats.value.totalBytes
        if (total <= maxBytes && stats.value.tdlibBytes <= tdlibCapFor(maxBytes)) return

        uploadThumbnailDir().let { dir ->
            if (dir.exists()) {
                total -= storageInspector.directorySize(dir)
                dir.deleteRecursively()
            }
        }
        clearUnreferencedCrossImports()

        if (total > maxBytes) {
            total -= storageInspector.pruneOldestFirst(localVideoThumbnailDir(), total - maxBytes)
        }

        while (total > maxBytes) {
            val victims = cacheDao.leastRecentlyUsed(32)
            if (victims.isEmpty()) break
            for (victim in victims) {
                File(victim.path).delete()
                cacheDao.delete(victim.path)
                total -= victim.sizeBytes
                if (total <= maxBytes) break
            }
        }

        while (total > maxBytes) {
            val victims = thumbnailDao.leastRecentlyUsed(64)
            if (victims.isEmpty()) break
            for (victim in victims) {
                File(victim.path).delete()
                thumbnailDao.delete(victim.fileId)
                total -= victim.sizeBytes
                if (total <= maxBytes) break
            }
        }

        if (total > maxBytes || stats.value.tdlibBytes > tdlibCapFor(maxBytes)) {
            val active = runCatching { transferDao?.hasActiveTransfers() == true }.getOrDefault(false)
            if (!active) {
                runCatching { telegramClient.clearDownloadedFiles() }
                    .onFailure { SafeLog.w(TAG, "Trimming TDLib cache failed", it) }
            }
        }
        refreshStats()
    }

    private fun tdlibCapFor(maxBytes: Long): Long =
        maxOf(MIN_TDLIB_CACHE_BYTES, maxBytes / 2L)

    private suspend fun clearUnreferencedCrossImports() {
        val dir = crossImportsDir()
        if (!dir.exists()) return
        val referenced = runCatching { fileDao?.allLocalPaths()?.toSet() }.getOrNull().orEmpty()
        dir.listFiles()?.forEach { child ->
            if (child.isFile && child.absolutePath !in referenced) {
                runCatching { child.delete() }
            }
        }
    }

    override suspend fun touchPreviewCache(path: String) {
        cacheDao.touch(path, System.currentTimeMillis())
    }

    override suspend fun recordPreviewCache(fileId: String, path: String, sizeBytes: Long) {
        val now = System.currentTimeMillis()
        cacheDao.upsert(
            CacheEntryEntity(
                path = path,
                fileId = fileId,
                type = CacheEntryType.PREVIEW,
                sizeBytes = sizeBytes,
                encrypted = false,
                createdAt = now,
                lastAccessAt = now
            )
        )
    }

    override suspend fun dropOlderPreviewCaches(fileId: String, currentPath: String) {
        cacheDao.byFileId(fileId)
            .filter { it.type == CacheEntryType.PREVIEW && it.path != currentPath }
            .forEach { entry ->
                File(entry.path).delete()
                cacheDao.delete(entry.path)
            }
    }

    private suspend fun clearType(type: CacheEntryType) {
        for (entry in cacheDao.byType(type)) {
            File(entry.path).delete()
            cacheDao.delete(entry.path)
        }
    }

    private fun thumbnailDir(): File = File(storagePaths.cacheDir, "thumbnails")

    private fun localVideoThumbnailDir(): File = File(storagePaths.cacheDir, "local-video-thumbs")

    private fun uploadThumbnailDir(): File = File(storagePaths.cacheDir, "upload-thumbs")

    private fun uploadThumbnailSize(): Long = storageInspector.directorySize(uploadThumbnailDir())

    private fun crossImportsDir(): File = File(storagePaths.cacheDir, "cross_imports")

    private fun crossImportsSize(): Long = storageInspector.directorySize(crossImportsDir())

    private fun stagingDir(): File = File(storagePaths.cacheDir, "staging")

    private fun stagingSize(): Long = storageInspector.directorySize(stagingDir())

    private fun partsDir(): File = File(storagePaths.cacheDir, "parts")

    private fun assemblyDir(): File = File(storagePaths.cacheDir, "assembly")

    private fun partSize(): Long =
        storageInspector.directorySize(partsDir()) +
                storageInspector.directorySize(assemblyDir())

    private fun tdlibFilesDir(): File = File(File(storagePaths.filesDir, "tdlib"), "files")

    private companion object {
        const val TAG = "CacheRepository"
        const val MIN_TDLIB_CACHE_BYTES = 256L * 1024L * 1024L
    }
}
