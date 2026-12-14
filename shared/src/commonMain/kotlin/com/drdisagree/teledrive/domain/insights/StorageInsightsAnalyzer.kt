package com.drdisagree.teledrive.domain.insights

import com.drdisagree.teledrive.core.transfer.FileParts
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.storage.StorageProviderType

/**
 * Storage health & deduplication analyzer adapted from `caamer20/Telegram-Drive`
 * (`app/src-tauri/src/commands/storage_insights.rs`).
 */
object StorageInsightsAnalyzer {

    const val LARGE_FILE_THRESHOLD_BYTES: Long = 100L * 1024L * 1024L
    const val OLD_FILE_AGE_MS: Long = 365L * 24L * 60L * 60L * 1000L

    fun analyze(
        files: List<DriveFile>,
        nowMs: Long = System.currentTimeMillis()
    ): StorageInsights {
        if (files.isEmpty()) return StorageInsights()

        val active = files.filter { !it.isTrashed }
        if (active.isEmpty()) return StorageInsights()

        val groups = active
            .groupBy { file ->
                val hash = file.contentHash?.takeIf { it.isNotBlank() }
                if (hash != null) "sha256:$hash"
                else "name:${file.name.trim().lowercase()}|${file.sizeBytes}"
            }
            .mapNotNull { (key, grouped) ->
                if (grouped.size < 2) return@mapNotNull null
                val sorted = grouped.sortedByDescending { it.addedAt }
                val keepSize = sorted.first().sizeBytes.coerceAtLeast(0L)
                val totalGroupBytes = sorted.sumOf { it.sizeBytes.coerceAtLeast(0L) }
                val reclaimable = (totalGroupBytes - keepSize).coerceAtLeast(0L)
                DuplicateGroup(
                    key = key,
                    displayName = sorted.first().name,
                    sizeBytes = keepSize,
                    files = sorted,
                    reclaimableBytes = reclaimable
                )
            }
            .sortedByDescending { it.reclaimableBytes }

        val large = active.filter { it.sizeBytes >= LARGE_FILE_THRESHOLD_BYTES }
        val cutoffMs = nowMs - OLD_FILE_AGE_MS
        val oldFiles = active.filter { it.modifiedAt > 0L && it.modifiedAt < cutoffMs }
        val multiPartCount = active.count { it.partCount > 1 || it.sizeBytes > FileParts.PART_SIZE }

        return StorageInsights(
            totalFiles = active.size,
            totalBytes = active.sumOf { it.sizeBytes.coerceAtLeast(0L) },
            encryptedFiles = active.count { it.isEncrypted },
            hashVerifiedFiles = active.count { !it.contentHash.isNullOrBlank() },
            multiPartVaultFiles = multiPartCount,
            largeFilesCount = large.size,
            largeFilesBytes = large.sumOf { it.sizeBytes.coerceAtLeast(0L) },
            oldFilesCount = oldFiles.size,
            oldFilesBytes = oldFiles.sumOf { it.sizeBytes.coerceAtLeast(0L) },
            duplicateGroups = groups,
            reclaimableDuplicateBytes = groups.sumOf { it.reclaimableBytes }
        )
    }

    /**
     * Groups indexed content locations by SHA-256 across all sources to distinguish
     * redundant copies within one source from verified mirrors residing on both
     * local device storage and at least one remote/cloud vault.
     */
    fun analyzeCrossSourceMirrors(records: List<CrossSourceLocationRecord>): List<CrossSourceMirrorGroup> {
        if (records.isEmpty()) return emptyList()
        return records
            .filter { it.sha256.isNotBlank() }
            .groupBy { it.sha256.lowercase() }
            .mapNotNull { (sha, grouped) ->
                val localEntries = grouped.filter { it.sourceType == StorageProviderType.LOCAL }
                val remoteEntries = grouped.filter { it.sourceType != StorageProviderType.LOCAL }
                if (localEntries.isEmpty() || remoteEntries.isEmpty()) return@mapNotNull null
                val size = grouped.maxOf { it.sizeBytes.coerceAtLeast(0L) }
                CrossSourceMirrorGroup(
                    sha256 = sha,
                    displayName = localEntries.first().displayName,
                    sizeBytes = size,
                    localLocationIds = localEntries.map { it.locationId },
                    localPaths = localEntries.mapNotNull { it.localPath?.takeIf(String::isNotBlank) }.distinct(),
                    cloudSourceNames = remoteEntries.map { it.sourceName }.distinct(),
                    reclaimableLocalBytes = size * localEntries.size
                )
            }
            .sortedByDescending { it.reclaimableLocalBytes }
    }
}
