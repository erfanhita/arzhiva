package com.drdisagree.teledrive.presentation.transfers

import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.TransferSection
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferTask
import com.drdisagree.teledrive.domain.model.TransferType
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.presentation.common.UiText
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.transfers_preview_unavailable
import com.drdisagree.teledrive.testing.unused
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TransfersViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `clicking a transfer with an existing file emits preview request`() = runTest(dispatcher) {
        val viewModel = TransfersViewModel(
            transferRepository = StubTransfers(),
            fileRepository = StubFiles(existingIds = setOf("file-1"))
        )
        val previews = mutableListOf<String>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.previewRequests.collect { previews += it }
        }

        viewModel.openPreview(sampleTransfer(id = "t1", fileId = "file-1"))
        advanceUntilIdle()

        assertEquals(listOf("file-1"), previews)
        job.cancel()
    }

    @Test
    fun `clicking a transfer whose file was removed shows unavailable message`() = runTest(dispatcher) {
        val viewModel = TransfersViewModel(
            transferRepository = StubTransfers(),
            fileRepository = StubFiles(existingIds = emptySet())
        )
        val previews = mutableListOf<String>()
        val messages = mutableListOf<UiText>()
        val pJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.previewRequests.collect { previews += it }
        }
        val mJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.messages.collect { messages += it }
        }

        viewModel.openPreview(sampleTransfer(id = "t2", fileId = "deleted-file"))
        viewModel.openPreview(sampleTransfer(id = "t3", fileId = null))
        advanceUntilIdle()

        assertTrue(previews.isEmpty())
        assertEquals(2, messages.size)
        assertTrue(
            messages.all {
                it is UiText.Resource && it.resource == Res.string.transfers_preview_unavailable
            }
        )
        pJob.cancel()
        mJob.cancel()
    }

    private fun sampleTransfer(id: String, fileId: String?) = TransferTask(
        id = id,
        type = TransferType.UPLOAD,
        fileId = fileId,
        displayName = "photo.jpg",
        sizeBytes = 2048L,
        transferredBytes = 2048L,
        state = TransferState.COMPLETED,
        priority = 0,
        errorMessage = null,
        speedBytesPerSecond = 0L,
        createdAt = 1L,
        updatedAt = 2L,
        completedAt = 2L
    )

    private class StubTransfers : TransferRepository by unused() {
        override fun observeSection(section: TransferSection, limit: Int): Flow<List<TransferTask>> =
            flowOf(emptyList())

        override fun observeSectionCount(section: TransferSection): Flow<Int> = flowOf(0)
    }

    private class StubFiles(private val existingIds: Set<String>) : FileRepository by unused() {
        override suspend fun getFile(id: String): DriveFile? =
            if (id in existingIds) {
                DriveFile(
                    id = id,
                    folderId = null,
                    name = "photo.jpg",
                    sizeBytes = 2048L,
                    mimeType = "image/jpeg",
                    category = FileCategory.IMAGE,
                    localPath = null,
                    contentHash = null,
                    chatId = 1L,
                    messageId = 10L,
                    remoteFileId = "r1",
                    remoteUniqueId = "u1",
                    backupState = BackupState.NONE,
                    isHidden = false,
                    isArchived = false,
                    isFavorite = false,
                    isEncrypted = false,
                    width = 100,
                    height = 100,
                    durationMs = null,
                    trashedAt = null,
                    createdAt = 1L,
                    modifiedAt = 1L,
                    addedAt = 1L
                )
            } else {
                null
            }
    }
}
