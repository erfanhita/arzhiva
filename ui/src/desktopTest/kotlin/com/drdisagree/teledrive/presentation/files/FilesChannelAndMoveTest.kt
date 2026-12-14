package com.drdisagree.teledrive.presentation.files

import androidx.lifecycle.SavedStateHandle
import androidx.paging.PagingData
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.files.FileImporter
import com.drdisagree.teledrive.core.files.ImportSource
import com.drdisagree.teledrive.core.files.ImportedFile
import com.drdisagree.teledrive.core.files.PendingShare
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.DriveChannel
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.FileQuerySpec
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.SortDirection
import com.drdisagree.teledrive.domain.model.TransferSection
import com.drdisagree.teledrive.domain.model.TransferTask
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.repository.ChannelRepository
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.StorageSourceRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.domain.storage.CrossSourceTransferMode
import com.drdisagree.teledrive.domain.storage.StorageEntry
import com.drdisagree.teledrive.domain.storage.StorageProviderType
import com.drdisagree.teledrive.domain.storage.StorageSource
import com.drdisagree.teledrive.domain.usecase.MakeAvailableOfflineUseCase
import com.drdisagree.teledrive.testing.unused
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FilesChannelAndMoveTest {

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
    fun `selectSource on secondary Telegram channel switches active channel via ChannelRepository`() =
        runTest(dispatcher) {
            val h = Harness()
            advanceUntilIdle()

            h.viewModel.selectSource(h.tgSecondary)
            advanceUntilIdle()

            assertEquals(listOf(200L), h.switchedChats)
            assertEquals(200L, h.activeChannelIdFlow.value)
        }

    @Test
    fun `uploadEntriesToSource from Local to Telegram honors targetChatId and MOVE transfer mode`() =
        runTest(dispatcher) {
            val h = Harness()
            advanceUntilIdle()

            h.viewModel.selectSource(h.localSource)
            advanceUntilIdle()

            val localEntry = StorageEntry(
                entryId = "e-1",
                sourceId = h.localSource.id,
                sourceType = StorageProviderType.LOCAL,
                parentPath = "/tmp",
                path = "/tmp/clip.mp4",
                name = "clip.mp4",
                isDirectory = false,
                sizeBytes = 2048L,
                mimeType = "video/mp4",
                localPath = "/tmp/clip.mp4"
            )
            h.viewModel.uploadEntriesToSource(
                entries = listOf(localEntry),
                destination = h.tgSecondary,
                mode = CrossSourceTransferMode.MOVE
            )
            withContext(Dispatchers.Default) {
                withTimeout(5_000L) { h.moveQueuedSignal.await() }
            }
            advanceUntilIdle()

            assertEquals(listOf(Triple("/tmp/clip.mp4", null, 200L)), h.importedCalls)
            assertEquals(listOf("imp-1"), h.moveQueuedFileIds)
            assertTrue(h.copyQueuedFileIds.isEmpty())
        }

    private inner class Harness {
        val localSource = StorageSource(
            id = "local:device",
            type = StorageProviderType.LOCAL,
            displayName = "This Device",
            rootPath = "/tmp",
            isEnabled = true,
            isDefault = true
        )
        val tgPrimary = StorageSource(
            id = "tg:100",
            type = StorageProviderType.TELEGRAM,
            displayName = "Primary Vault",
            legacyChatId = 100L,
            isEnabled = true
        )
        val tgSecondary = StorageSource(
            id = "tg:200",
            type = StorageProviderType.TELEGRAM,
            displayName = "Archive Vault",
            legacyChatId = 200L,
            isEnabled = true
        )

        val activeChannelIdFlow = MutableStateFlow<Long?>(100L)
        val switchedChats = mutableListOf<Long>()
        val importedCalls = mutableListOf<Triple<String, String?, Long?>>()
        val copyQueuedFileIds = mutableListOf<String>()
        val moveQueuedFileIds = mutableListOf<String>()
        val moveQueuedSignal = CompletableDeferred<Unit>()

        private val settings = object : SettingsRepository by unused() {
            private val state = MutableStateFlow(UserPreferences(storageChatId = 100L))
            override val preferences: Flow<UserPreferences> = state.asStateFlow()
            override suspend fun update(transform: (UserPreferences) -> UserPreferences) {
                state.update(transform)
            }
        }

        private val channelRepo = object : ChannelRepository by unused() {
            override fun observeActiveChannelId(): Flow<Long?> = activeChannelIdFlow
            override fun observeChannels(): Flow<List<DriveChannel>> = flowOf(emptyList())
            override suspend fun switchTo(chatId: Long, index: Boolean): AppResult<Unit> {
                switchedChats += chatId
                activeChannelIdFlow.value = chatId
                return AppResult.Success(Unit)
            }
        }

        private val sourceRepo = object : StorageSourceRepository by unused() {
            private val all = listOf(tgPrimary, tgSecondary, localSource)
            override fun observeSources(): Flow<List<StorageSource>> = flowOf(all)
            override fun observeEnabledSources(): Flow<List<StorageSource>> = flowOf(all)
            override suspend fun getSources(): List<StorageSource> = all
            override suspend fun ensureLocalSource(): StorageSource = localSource
            override suspend fun listEntries(
                sourceId: String,
                path: String,
                includeHidden: Boolean
            ): AppResult<List<StorageEntry>> = AppResult.Success(emptyList())
        }

        private var nextImportSeq = 0
        private val fileRepo = object : FileRepository by unused() {
            override fun pagedFiles(spec: FileQuerySpec): Flow<PagingData<DriveFile>> =
                flowOf(PagingData.empty())

            override fun observeFolders(
                parentId: String?,
                showHidden: Boolean,
                showArchived: Boolean,
                sortField: FileSortField,
                sortDirection: SortDirection
            ): Flow<List<DriveFolder>> = flowOf(emptyList())

            override fun observeReclaimableBytes(): Flow<Long> = flowOf(0L)

            override suspend fun folderNamesIn(parentId: String?, targetChatId: Long?): List<String> =
                emptyList()

            override suspend fun resolveImportFolder(
                relativePath: String,
                parentId: String?,
                targetChatId: Long?
            ): String? = parentId

            override suspend fun findDuplicate(localPath: String, targetChatId: Long?): DriveFile? = null

            override suspend fun fileIdsNamed(
                folderId: String?,
                name: String,
                targetChatId: Long?
            ): List<String> = emptyList()

            override suspend fun importLocalFile(
                localPath: String,
                folderId: String?,
                displayName: String?,
                targetChatId: Long?
            ): AppResult<DriveFile> {
                importedCalls += Triple(localPath, folderId, targetChatId)
                nextImportSeq++
                val id = "imp-$nextImportSeq"
                return AppResult.Success(
                    DriveFile(
                        id = id,
                        folderId = folderId,
                        name = displayName ?: "clip.mp4",
                        sizeBytes = 2048L,
                        mimeType = "video/mp4",
                        category = FileCategory.VIDEO,
                        localPath = localPath,
                        contentHash = null,
                        chatId = targetChatId ?: 100L,
                        messageId = null,
                        remoteFileId = null,
                        remoteUniqueId = null,
                        backupState = BackupState.NONE,
                        isHidden = false,
                        isArchived = false,
                        isFavorite = false,
                        isAvailableOffline = false,
                        isEncrypted = false,
                        width = null,
                        height = null,
                        durationMs = null,
                        trashedAt = null,
                        partCount = 0,
                        createdAt = 1L,
                        modifiedAt = 1L,
                        addedAt = 1L
                    )
                )
            }
        }

        private val transferRepo = object : TransferRepository by unused() {
            override fun observeSection(section: TransferSection, limit: Int): Flow<List<TransferTask>> =
                flowOf(emptyList())

            override fun observeSectionCount(section: TransferSection): Flow<Int> = flowOf(0)
            override fun observeActiveCount(): Flow<Int> = flowOf(0)

            override suspend fun enqueueUpload(
                fileId: String,
                priority: Int
            ): AppResult<String> {
                copyQueuedFileIds += fileId
                return AppResult.Success("tr-copy-$fileId")
            }

            override suspend fun enqueueMoveUpload(fileId: String, priority: Int): AppResult<String> {
                moveQueuedFileIds += fileId
                moveQueuedSignal.complete(Unit)
                return AppResult.Success("tr-move-$fileId")
            }
        }

        private val importer = object : FileImporter by unused() {
            override fun import(reference: String): ImportedFile =
                ImportedFile(path = reference, name = "clip.mp4", sizeBytes = 2048L)

            override fun expand(reference: String): List<ImportSource> =
                listOf(ImportSource(reference = reference, relativeFolder = ""))

            override fun discard(imported: ImportedFile) = Unit
        }

        private val pendingShare = object : PendingShare {
            override val uris = MutableStateFlow<List<String>>(emptyList())
            override val text = MutableStateFlow<String?>(null)
            override val pairingCode = MutableStateFlow<String?>(null)
            override fun offer(incoming: List<String>) = Unit
            override fun clear() = Unit
            override fun offerText(incoming: String?) = Unit
            override fun clearText() = Unit
            override fun offerPairingCode(incoming: String?) = Unit
            override fun clearPairingCode() = Unit
        }

        val viewModel = FilesViewModel(
            savedStateHandle = SavedStateHandle(),
            fileRepository = fileRepo,
            trashRepository = unused(),
            transferRepository = transferRepo,
            settingsRepository = settings,
            syncRepository = unused(),
            fileImporter = importer,
            pendingShare = pendingShare,
            makeAvailableOffline = MakeAvailableOfflineUseCase(fileRepo, transferRepo),
            clipboard = FileClipboard(),
            storageSourceRepository = sourceRepo,
            channelRepository = channelRepo
        )
    }
}
