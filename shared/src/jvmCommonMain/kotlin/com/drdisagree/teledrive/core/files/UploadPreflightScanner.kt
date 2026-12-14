package com.drdisagree.teledrive.core.files

import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.repository.StorageSourceRepository
import com.drdisagree.teledrive.domain.storage.StorageEntry
import com.drdisagree.teledrive.domain.storage.StorageProviderType
import com.drdisagree.teledrive.domain.storage.StorageSource
import com.drdisagree.teledrive.domain.storage.UploadPreflightSummary
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Fast, cancellable IO scanner that computes total size, file/folder counts, category mix,
 * and sample names for a pending upload without copying any bytes to staging.
 */
object UploadPreflightScanner {

    private const val PROGRESS_STRIDE = 200
    private const val SAMPLE_LIMIT = 5
    private const val MAX_REMOTE_DIRS = 24

    suspend fun scanLocalReferences(
        references: List<String>,
        destinationName: String,
        fileImporter: FileImporter? = null,
        includeHidden: Boolean = false,
        onProgress: (files: Int, bytes: Long) -> Unit = { _, _ -> }
    ): UploadPreflightSummary = withContext(Dispatchers.IO) {
        var totalFiles = 0
        var totalFolders = 0
        var totalBytes = 0L
        var truncated = false
        val categories = linkedMapOf<FileCategory, Int>()
        val samples = mutableListOf<String>()

        fun recordFile(name: String, sizeBytes: Long, addAsSample: Boolean) {
            totalFiles++
            totalBytes += sizeBytes.coerceAtLeast(0L)
            val category = FileCategory.fromMimeType(MimeTypes.fromFileName(name))
            categories[category] = (categories[category] ?: 0) + 1
            if (addAsSample && samples.size < SAMPLE_LIMIT) {
                samples += name
            }
            if (totalFiles % PROGRESS_STRIDE == 0) {
                onProgress(totalFiles, totalBytes)
            }
        }

        for (ref in references) {
            currentCoroutineContext().ensureActive()
            if (totalFiles >= UploadPreflightSummary.MAX_SCAN_FILES) {
                truncated = true
                break
            }
            val direct = runCatching { File(ref) }.getOrNull()?.takeIf { it.exists() }
            when {
                direct != null && direct.isDirectory -> {
                    totalFolders++
                    if (samples.size < SAMPLE_LIMIT) {
                        samples += "${direct.name}/"
                    }
                    val queue = ArrayDeque<File>()
                    queue.add(direct)
                    while (queue.isNotEmpty()) {
                        currentCoroutineContext().ensureActive()
                        if (totalFiles >= UploadPreflightSummary.MAX_SCAN_FILES) {
                            truncated = true
                            break
                        }
                        val dir = queue.removeFirst()
                        val children = dir.listFiles() ?: continue
                        for (child in children) {
                            currentCoroutineContext().ensureActive()
                            if (!includeHidden && (child.name.startsWith(".") || child.isHidden)) {
                                continue
                            }
                            if (child.isDirectory) {
                                totalFolders++
                                queue.add(child)
                            } else if (child.isFile) {
                                recordFile(child.name, child.length(), addAsSample = false)
                                if (totalFiles >= UploadPreflightSummary.MAX_SCAN_FILES) {
                                    truncated = true
                                    break
                                }
                            }
                        }
                    }
                }

                direct != null && direct.isFile -> {
                    recordFile(direct.name, direct.length(), addAsSample = true)
                }

                else -> {
                    val inspected = fileImporter?.inspect(ref)
                    if (inspected != null) {
                        recordFile(inspected.first, inspected.second, addAsSample = true)
                    } else {
                        val fallbackName = ref.substringAfterLast('/').substringAfterLast('\\').ifBlank { "File" }
                        recordFile(fallbackName, 0L, addAsSample = true)
                    }
                }
            }
        }

        onProgress(totalFiles, totalBytes)
        UploadPreflightSummary(
            destinationName = destinationName,
            totalFiles = totalFiles,
            totalFolders = totalFolders,
            totalBytes = totalBytes,
            categoryCounts = categories,
            sampleNames = samples,
            truncated = truncated
        )
    }

    suspend fun scanStorageEntries(
        source: StorageSource,
        entries: List<StorageEntry>,
        destinationName: String,
        repository: StorageSourceRepository?,
        includeHidden: Boolean = false,
        onProgress: (files: Int, bytes: Long) -> Unit = { _, _ -> }
    ): UploadPreflightSummary = withContext(Dispatchers.IO) {
        if (source.type == StorageProviderType.LOCAL) {
            val localPaths = entries.mapNotNull { entry ->
                entry.localPath?.takeIf(String::isNotBlank) ?: entry.path.takeIf(String::isNotBlank)
            }
            if (localPaths.isNotEmpty() && localPaths.all { runCatching { File(it).exists() }.getOrDefault(false) }) {
                return@withContext scanLocalReferences(
                    references = localPaths,
                    destinationName = destinationName,
                    includeHidden = includeHidden,
                    onProgress = onProgress
                )
            }
        }

        var totalFiles = 0
        var totalFolders = 0
        var totalBytes = 0L
        var truncated = false
        var visitedDirs = 0
        val categories = linkedMapOf<FileCategory, Int>()
        val samples = mutableListOf<String>()

        fun recordEntry(entry: StorageEntry, addSample: Boolean) {
            totalFiles++
            totalBytes += entry.sizeBytes.coerceAtLeast(0L)
            val mime = MimeTypes.effective(entry.mimeType, entry.name)
            val category = FileCategory.fromMimeType(mime)
            categories[category] = (categories[category] ?: 0) + 1
            if (addSample && samples.size < SAMPLE_LIMIT) {
                samples += entry.name
            }
            if (totalFiles % PROGRESS_STRIDE == 0) {
                onProgress(totalFiles, totalBytes)
            }
        }

        val dirQueue = ArrayDeque<StorageEntry>()
        for (entry in entries) {
            currentCoroutineContext().ensureActive()
            if (entry.isDirectory) {
                totalFolders++
                if (samples.size < SAMPLE_LIMIT) samples += "${entry.name}/"
                dirQueue.add(entry)
            } else {
                recordEntry(entry, addSample = true)
            }
        }

        while (dirQueue.isNotEmpty() && repository != null) {
            currentCoroutineContext().ensureActive()
            if (visitedDirs >= MAX_REMOTE_DIRS || totalFiles >= UploadPreflightSummary.MAX_SCAN_FILES) {
                truncated = true
                break
            }
            val dir = dirQueue.removeFirst()
            visitedDirs++
            val children = (repository.listEntries(source.id, dir.path, includeHidden = includeHidden) as? AppResult.Success)
                ?.value.orEmpty()
            for (child in children) {
                currentCoroutineContext().ensureActive()
                if (child.isDirectory) {
                    totalFolders++
                    dirQueue.add(child)
                } else {
                    recordEntry(child, addSample = false)
                    if (totalFiles >= UploadPreflightSummary.MAX_SCAN_FILES) {
                        truncated = true
                        break
                    }
                }
            }
        }

        onProgress(totalFiles, totalBytes)
        UploadPreflightSummary(
            destinationName = destinationName,
            totalFiles = totalFiles,
            totalFolders = totalFolders,
            totalBytes = totalBytes,
            categoryCounts = categories,
            sampleNames = samples,
            truncated = truncated
        )
    }
}
