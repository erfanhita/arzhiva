package com.drdisagree.teledrive.domain.repository

import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.domain.model.TransferTask
import com.drdisagree.teledrive.domain.model.TransferSection
import kotlinx.coroutines.flow.Flow

data class TransferCleanupSummary(
    val cancelledTransfers: Int = 0,
    val removedPendingFiles: Int = 0,
    val freedScratchBytes: Long = 0L
)

interface TransferRepository {

    /** Bounded, because a backup can queue tens of thousands of transfers. */
    fun observeSection(section: TransferSection, limit: Int): Flow<List<TransferTask>>

    fun observeSectionCount(section: TransferSection): Flow<Int>

    fun observeActiveCount(): Flow<Int>

    fun observeActiveForFile(fileId: String): Flow<TransferTask?>

    fun observeActiveDownloads(): Flow<List<TransferTask>>

    suspend fun enqueueUpload(fileId: String, priority: Int = 0): AppResult<String>

    suspend fun enqueueMoveUpload(fileId: String, priority: Int = 0): AppResult<String> =
        enqueueUpload(fileId, priority)

    suspend fun enqueuePendingUploads(): AppResult<Int>

    /**
     * Checks are answered once per run and rows written in batches, so a large scan avoids a round
     * trip per file.
     */
    suspend fun enqueueBackupBatch(fileIds: List<String>, sessionId: String): AppResult<Int>

    suspend fun enqueueDownload(fileId: String, priority: Int = 0): AppResult<String>

    suspend fun pause(id: String)

    suspend fun resume(id: String)

    suspend fun cancel(id: String)

    suspend fun cancelForFiles(fileIds: List<String>)

    suspend fun retry(id: String)

    suspend fun pauseAll()

    suspend fun resumeAll()

    suspend fun cancelAll()

    /**
     * Cancels all queued, running, paused, and failed transfers, removes unfinished local-only
     * catalog rows for those cancelled uploads, clears cancelled queue entries, and wipes temporary
     * encrypted/chunk staging files without ever touching original files on the user's device.
     */
    suspend fun cancelAllAndCleanup(): TransferCleanupSummary {
        cancelAll()
        return TransferCleanupSummary()
    }

    suspend fun clearFinished()

    suspend fun recoverOrphanedTransfers()
}
