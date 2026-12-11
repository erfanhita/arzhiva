package com.drdisagree.teledrive.domain.insights

import com.drdisagree.teledrive.core.transfer.FileParts
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.FileCategory
import org.junit.Assert.assertEquals
import org.junit.Test

class StorageInsightsAnalyzerTest {

    @Test
    fun `analyze detects duplicates, large files, multipart vaults and encrypted files`() {
        val now = 2_000_000_000_000L
        val twoYearsAgo = now - (StorageInsightsAnalyzer.OLD_FILE_AGE_MS * 2)
        val files = listOf(
            sampleFile(id = "1", name = "archive.iso", size = 1_200_000_000L, partCount = 3, encrypted = true, hash = "abc", modifiedAt = now),
            sampleFile(id = "2", name = "archive-copy.iso", size = 1_200_000_000L, partCount = 3, encrypted = true, hash = "abc", modifiedAt = twoYearsAgo),
            sampleFile(id = "3", name = "small.txt", size = 2048L, partCount = 0, encrypted = false, hash = null, modifiedAt = now),
            sampleFile(id = "4", name = "trashed.bin", size = FileParts.PART_SIZE, trashed = true, hash = "abc", modifiedAt = now)
        )

        val insights = StorageInsightsAnalyzer.analyze(files, nowMs = now)

        assertEquals(3, insights.totalFiles)
        assertEquals(2, insights.encryptedFiles)
        assertEquals(2, insights.hashVerifiedFiles)
        assertEquals(2, insights.multiPartVaultFiles)
        assertEquals(2, insights.largeFilesCount)
        assertEquals(1, insights.oldFilesCount)
        assertEquals(1, insights.duplicateGroups.size)
        assertEquals(1_200_000_000L, insights.reclaimableDuplicateBytes)
    }

    private fun sampleFile(
        id: String,
        name: String,
        size: Long,
        partCount: Int = 1,
        encrypted: Boolean = false,
        hash: String? = null,
        modifiedAt: Long = 1_000L,
        trashed: Boolean = false
    ) = DriveFile(
        id = id,
        folderId = null,
        name = name,
        sizeBytes = size,
        mimeType = "application/octet-stream",
        category = FileCategory.OTHER,
        localPath = null,
        contentHash = hash,
        chatId = 1L,
        messageId = 10L,
        remoteFileId = "r-$id",
        remoteUniqueId = "u-$id",
        backupState = BackupState.BACKED_UP,
        isHidden = false,
        isArchived = false,
        isFavorite = false,
        isEncrypted = encrypted,
        width = null,
        height = null,
        durationMs = null,
        partCount = partCount,
        trashedAt = if (trashed) 100L else null,
        createdAt = 1_000L,
        modifiedAt = modifiedAt,
        addedAt = 1_000L
    )
}
