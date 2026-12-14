package com.arzhiva.presentation.preview

import androidx.lifecycle.SavedStateHandle
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.crypto.StreamCrypto
import com.arzhiva.core.dispatchers.DispatcherProvider
import com.arzhiva.core.files.AppStoragePaths
import com.arzhiva.core.media.LocalStreamServer
import com.arzhiva.core.media.MediaSourceFactory
import com.arzhiva.domain.model.BackupState
import com.arzhiva.domain.model.DriveFile
import com.arzhiva.domain.model.FileCategory
import com.arzhiva.domain.model.UserPreferences
import com.arzhiva.domain.repository.FileRepository
import com.arzhiva.domain.repository.SettingsRepository
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.repository.TrashRepository
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource
import com.arzhiva.presentation.common.UiText
import com.arzhiva.testing.unused
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PreviewDeleteTest {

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
    fun `deleting local preview file removes physical file on disk without calling Telegram trash`() = runTest(dispatcher) {
        val tempRoot = Files.createTempDirectory("arzhiva-preview-del-local").toFile()
        val photoFile = File(tempRoot, "received-photo.jpg").apply { writeText("pixels") }
        val trashRepo = RecordingTrashRepository()
        val sourceRepo = RecordingStorageSourceRepository()
        val fileRepo = FakeFileRepository(emptyMap())
        val vm = buildViewModel(
            savedStateHandle = SavedStateHandle(
                mapOf(
                    "fileId" to "local:${photoFile.absolutePath}",
                    "localPath" to photoFile.absolutePath
                )
            ),
            fileRepository = fileRepo,
            trashRepository = trashRepo,
            storageSourceRepository = sourceRepo,
            tempRoot = tempRoot
        )
        val collectedMessages = mutableListOf<UiText>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.messages.collect { collectedMessages += it }
        }
        advanceUntilIdle()

        val target = vm.uiState.value.files.single()
        assertFalse(target.hasRemoteCopy)
        vm.deletePermanently(target)
        val deadline = System.currentTimeMillis() + 3_000L
        while (photoFile.exists() && System.currentTimeMillis() < deadline) {
            Thread.sleep(10)
            advanceUntilIdle()
        }
        advanceUntilIdle()

        assertFalse("Expected disk file to be deleted", photoFile.exists())
        assertTrue(vm.uiState.value.closed)
        assertTrue("Local delete must not call TrashRepository", trashRepo.deletedIds.isEmpty())
        assertEquals(listOf("local:device" to photoFile.absolutePath), sourceRepo.deletedEntries)
        assertEquals(
            listOf(UiText.Plain("Deleted ${photoFile.name}")),
            collectedMessages
        )
        tempRoot.deleteRecursively()
    }

    @Test
    fun `deleting indexed file distinguishes local-only from Telegram-backed copy`() = runTest(dispatcher) {
        val tempRoot = Files.createTempDirectory("arzhiva-preview-del-db").toFile()
        val localOnlyFile = File(tempRoot, "pending.jpg").apply { writeText("local") }
        val localOnlyRow = DriveFile(
            id = "f-local-only",
            folderId = null,
            name = "pending.jpg",
            sizeBytes = 5L,
            mimeType = "image/jpeg",
            category = FileCategory.IMAGE,
            localPath = localOnlyFile.absolutePath,
            contentHash = null,
            chatId = null,
            messageId = null,
            remoteFileId = null,
            remoteUniqueId = null,
            backupState = BackupState.NONE,
            isHidden = false,
            isArchived = false,
            isFavorite = false,
            isEncrypted = false,
            width = null,
            height = null,
            durationMs = null,
            trashedAt = null,
            createdAt = 1L,
            modifiedAt = 1L,
            addedAt = 1L
        )
        val remoteBackedRow = localOnlyRow.copy(
            id = "f-remote",
            name = "uploaded.jpg",
            chatId = -100123L,
            messageId = 99L,
            remoteFileId = "tg-99",
            backupState = BackupState.BACKED_UP
        )
        val trashRepo = RecordingTrashRepository()
        val sourceRepo = RecordingStorageSourceRepository()
        val fileRepo = FakeFileRepository(
            mapOf(
                localOnlyRow.id to localOnlyRow,
                remoteBackedRow.id to remoteBackedRow
            )
        )
        val vm = buildViewModel(
            savedStateHandle = SavedStateHandle(mapOf("fileId" to localOnlyRow.id)),
            fileRepository = fileRepo,
            trashRepository = trashRepo,
            storageSourceRepository = sourceRepo,
            tempRoot = tempRoot
        )
        val collectedMessages = mutableListOf<UiText>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.messages.collect { collectedMessages += it }
        }
        advanceUntilIdle()

        assertFalse(localOnlyRow.hasRemoteCopy)
        assertTrue(remoteBackedRow.hasRemoteCopy)

        vm.deletePermanently(localOnlyRow)
        val localDeadline = System.currentTimeMillis() + 3_000L
        while (localOnlyFile.exists() && System.currentTimeMillis() < localDeadline) {
            Thread.sleep(10)
            advanceUntilIdle()
        }
        advanceUntilIdle()
        assertFalse(localOnlyFile.exists())
        val msgDeadline = System.currentTimeMillis() + 2_000L
        while (collectedMessages.isEmpty() && System.currentTimeMillis() < msgDeadline) {
            Thread.sleep(10)
            advanceUntilIdle()
        }
        assertEquals(UiText.Plain("Deleted pending.jpg"), collectedMessages.last())

        vm.deletePermanently(remoteBackedRow)
        val remoteDeadline = System.currentTimeMillis() + 3_000L
        while (!trashRepo.deletedIds.contains("f-remote") && System.currentTimeMillis() < remoteDeadline) {
            Thread.sleep(10)
            advanceUntilIdle()
        }
        advanceUntilIdle()
        assertEquals(UiText.Plain("Deleted uploaded.jpg from app & Telegram"), collectedMessages.last())
        assertEquals(listOf("f-local-only", "f-remote"), trashRepo.deletedIds)

        tempRoot.deleteRecursively()
    }

    private fun buildViewModel(
        savedStateHandle: SavedStateHandle,
        fileRepository: FileRepository,
        trashRepository: TrashRepository,
        storageSourceRepository: StorageSourceRepository,
        tempRoot: File
    ): PreviewViewModel {
        val dispatchers = object : DispatcherProvider {
            override val io: CoroutineDispatcher = dispatcher
            override val main: CoroutineDispatcher = dispatcher
            override val default: CoroutineDispatcher = dispatcher
        }
        val settingsRepo = object : SettingsRepository by unused() {
            override val preferences: Flow<UserPreferences> = flowOf(UserPreferences())
        }
        val storagePaths = object : AppStoragePaths {
            override val filesDir = tempRoot
            override val cacheDir = tempRoot
            override val externalCacheDir: File? = null
            override val externalStorageRoot: File? = null
        }
        val streamCrypto = StreamCrypto()
        val contentResolver = PreviewContentResolver(
            storagePaths = storagePaths,
            telegramClient = unused(),
            streamCrypto = streamCrypto,
            wrappedKeyRepository = unused(),
            cacheRepository = unused(),
            fileRepository = fileRepository,
            settingsRepository = settingsRepo,
            thumbnailStore = unused(),
            dispatchers = dispatchers
        )
        val mediaSourceFactory = MediaSourceFactory(
            telegramClient = unused(),
            streamCrypto = streamCrypto,
            wrappedKeyRepository = unused(),
            filePartDao = unused()
        )
        return PreviewViewModel(
            savedStateHandle = savedStateHandle,
            fileRepository = fileRepository,
            trashRepository = trashRepository,
            transferRepository = unused(),
            settingsRepository = settingsRepo,
            contentResolver = contentResolver,
            mediaSourceFactory = mediaSourceFactory,
            localStreamServer = LocalStreamServer(),
            storageSourceRepository = storageSourceRepository
        )
    }

    private class FakeFileRepository(
        private val files: Map<String, DriveFile>
    ) : FileRepository by unused() {
        override suspend fun getFile(id: String): DriveFile? = files[id]
        override suspend fun getFiles(ids: List<String>): List<DriveFile> = ids.mapNotNull { files[it] }
        override fun observeFile(id: String): Flow<DriveFile?> = MutableStateFlow(files[id])
        override fun observeFiles(spec: com.arzhiva.domain.model.FileQuerySpec): Flow<List<DriveFile>> =
            flowOf(files.values.toList())
    }

    private class RecordingTrashRepository : TrashRepository by unused() {
        val deletedIds = mutableListOf<String>()
        override suspend fun deleteFilesPermanently(ids: List<String>): AppResult<Unit> {
            deletedIds += ids
            return AppResult.Success(Unit)
        }
    }

    private class RecordingStorageSourceRepository : StorageSourceRepository by unused() {
        val deletedEntries = mutableListOf<Pair<String, String>>()
        private val localSource = StorageSource("local:device", StorageProviderType.LOCAL, "This Device")
        override suspend fun getSource(id: String) = if (id == localSource.id) localSource else null
        override suspend fun deleteEntry(sourceId: String, path: String): AppResult<Unit> {
            deletedEntries += sourceId to path
            return AppResult.Success(Unit)
        }
    }
}
