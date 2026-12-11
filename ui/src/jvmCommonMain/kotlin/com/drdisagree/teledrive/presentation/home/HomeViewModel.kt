package com.drdisagree.teledrive.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.dispatchers.DispatcherProvider
import com.drdisagree.teledrive.core.files.FileImporter
import com.drdisagree.teledrive.core.network.NetworkMonitor
import com.drdisagree.teledrive.core.network.NetworkStatus
import com.drdisagree.teledrive.presentation.permissions.PermissionChecker
import com.drdisagree.teledrive.core.power.PowerMonitor
import com.drdisagree.teledrive.core.publish.PublishScheduler
import com.drdisagree.teledrive.core.security.AppLockManager
import com.drdisagree.teledrive.core.transfer.BackupGate
import com.drdisagree.teledrive.domain.insights.StorageInsights
import com.drdisagree.teledrive.domain.model.BackupTrigger
import com.drdisagree.teledrive.domain.model.DriveChannel
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.FileQuerySpec
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.SortDirection
import com.drdisagree.teledrive.domain.model.StorageSlice
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.model.ViewMode
import com.drdisagree.teledrive.domain.repository.BackupRepository
import com.drdisagree.teledrive.domain.repository.ChannelRepository
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.SyncRepository
import com.drdisagree.teledrive.domain.repository.TelegramAuthRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.domain.repository.TrashRepository
import com.drdisagree.teledrive.domain.usecase.ObserveStorageInsightsUseCase
import com.drdisagree.teledrive.presentation.common.UiText
import com.drdisagree.teledrive.presentation.common.toUiText
import com.drdisagree.teledrive.presentation.files.MyDataFilter
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.files_import_duplicates
import com.drdisagree.teledrive.resources.files_import_failed
import com.drdisagree.teledrive.resources.files_import_preparing
import com.drdisagree.teledrive.resources.files_import_restored
import com.drdisagree.teledrive.resources.files_import_uploading
import com.drdisagree.teledrive.resources.files_import_uploading_duplicates
import com.drdisagree.teledrive.resources.files_import_uploading_failed
import com.drdisagree.teledrive.resources.files_import_uploading_restored
import com.drdisagree.teledrive.resources.files_queued_for_download
import com.drdisagree.teledrive.resources.home_backing_up_new_files
import com.drdisagree.teledrive.resources.home_nothing_new_to_back_up
import com.drdisagree.teledrive.resources.home_queued_files
import com.drdisagree.teledrive.resources.home_switched_drive
import com.drdisagree.teledrive.resources.message_moved_to_trash_count
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val fileRepository: FileRepository,
    private val transferRepository: TransferRepository,
    private val backupRepository: BackupRepository,
    private val syncRepository: SyncRepository,
    private val telegramAuthRepository: TelegramAuthRepository,
    private val networkMonitor: NetworkMonitor,
    private val permissionChecker: PermissionChecker,
    private val appLockManager: AppLockManager,
    private val settingsRepository: SettingsRepository,
    private val channelRepository: ChannelRepository,
    private val powerMonitor: PowerMonitor,
    private val publishScheduler: PublishScheduler,
    private val fileImporter: FileImporter,
    private val trashRepository: TrashRepository,
    observeStorageInsights: ObserveStorageInsightsUseCase,
    dispatchers: DispatcherProvider
) : ViewModel() {

    private val missingPermissions = MutableStateFlow(permissionChecker.missingCritical())
    private val _scanning = MutableStateFlow(false)
    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 4)
    private val _selectedFilter = MutableStateFlow(MyDataFilter.ALL)

    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()
    val messages: SharedFlow<UiText> = _messages.asSharedFlow()
    val selectedFilter: StateFlow<MyDataFilter> = _selectedFilter.asStateFlow()

    val viewMode: StateFlow<ViewMode> = settingsRepository.preferences
        .map { it.viewMode }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ViewMode.GRID)

    val pagedFiles: Flow<PagingData<DriveFile>> = combine(
        _selectedFilter,
        settingsRepository.preferences
    ) { filter, prefs ->
        FileQuerySpec(
            filterByFolder = false,
            categories = filter.categories,
            showHidden = prefs.showHiddenFiles,
            showArchived = prefs.showArchivedFiles,
            sortField = FileSortField.DATE_ADDED,
            sortDirection = SortDirection.DESCENDING
        )
    }.distinctUntilChanged()
        .flatMapLatest { spec -> fileRepository.pagedFiles(spec) }
        .cachedIn(viewModelScope)

    private val activeDrive: Flow<DriveChannel?> = channelRepository.observeActiveChannel()

    val driveCount: StateFlow<Int> = channelRepository.observeChannels()
        .map { it.size }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 1)

    val storageInsights: StateFlow<StorageInsights> = observeStorageInsights()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StorageInsights())

    fun cycleDrive(direction: Int) {
        viewModelScope.launch {
            val channels = channelRepository.observeChannels().first()
            if (channels.size < 2) return@launch
            val index = channels.indexOfFirst { it.isActive }
            if (index < 0) return@launch
            val target = channels[(index + direction).mod(channels.size)]
            if (channelRepository.switchTo(target.chatId) is AppResult.Success) {
                _messages.tryEmit(
                    UiText.Resource(Res.string.home_switched_drive, target.displayName)
                )
            }
        }
    }

    @OptIn(FlowPreview::class)
    private val counts: Flow<HomeCounts> = fileRepository.observeDriveMetrics()
        .debounce(COUNTS_DEBOUNCE_MS.milliseconds)
        .distinctUntilChanged()
        .map { metrics ->
            HomeCounts(
                total = metrics.total,
                remoteBytes = metrics.remoteBytes,
                backedUp = metrics.backedUp,
                pending = metrics.pending,
                failed = metrics.failed,
                localOnly = metrics.localOnly,
                offlineBytes = metrics.offlineBytes
            )
        }

    private val countsAndStorage: Flow<Triple<HomeCounts, List<StorageSlice>, Long?>> = combine(
        counts,
        fileRepository.observeStorageByCategory(),
        backupRepository.observeLastBackupAt()
    ) { totals, slices, lastBackupAt -> Triple(totals, slices, lastBackupAt) }

    val uiState: StateFlow<HomeUiState> = combine(
        countsAndStorage,
        fileRepository.observeRecent(12),
        fileRepository.observeFavoriteFolders(),
        transferRepository.observeActiveCount(),
        combine(
            backupRepository.observeActiveSession(),
            telegramAuthRepository.connectionState,
            networkMonitor.status,
            missingPermissions,
            combine(
                settingsRepository.preferences,
                syncRepository.syncing,
                activeDrive,
                powerMonitor.charging,
                ::HomeSettings
            )
        ) { session, connection, network, missing, settings ->
            val (prefs, syncing, drive, charging) = settings
            HomeMisc(
                syncing,
                session,
                connection,
                network,
                missing,
                drive,
                prefs.autoBackupEnabled,
                prefs.appLockEnabled,
                prefs.showArchivedFiles,
                prefs.showHiddenFiles,
                prefs.showRecentFiles,
                BackupGate.hold(prefs, network, charging)
            )
        }
    ) { countsWithStorage, recents, favorites, activeTransfers, misc ->
        val (counts, storage, lastBackupAt) = countsWithStorage
        val (syncing, session, connection, network, missing, drive) = misc
        val appLockEnabled = misc.appLockEnabled
        val showArchived = misc.showArchivedSection
        val showHidden = misc.showHiddenSection
        HomeUiState(
            loading = false,
            connection = connection,
            offline = network == NetworkStatus.UNAVAILABLE,
            totalFiles = counts.total,
            remoteBytes = counts.remoteBytes,
            backedUpCount = counts.backedUp,
            pendingCount = counts.pending,
            localOnlyCount = counts.localOnly,
            failedCount = counts.failed,
            recentFiles = recents,
            favoriteFolders = favorites,
            activeBackup = session,
            missingPermissions = missing,
            backupFoldersSelected = drive?.activeBackupFolders?.isNotEmpty() == true,
            activeChannel = drive,
            storage = storage,
            autoBackupEnabled = misc.autoBackupEnabled,
            lastBackupAt = lastBackupAt,
            appLockEnabled = appLockEnabled,
            rebuilding = syncing,
            showArchivedSection = showArchived,
            showHiddenSection = showHidden,
            showRecentSection = misc.showRecentSection,
            activeTransferCount = activeTransfers,
            offlineBytes = counts.offlineBytes,
            backupHold = misc.backupHold
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    /** A folder scan never reaches files added by hand, or canceled or failed on their way up. */
    fun backUpPending() {
        if (_scanning.value) return
        viewModelScope.launch {
            _scanning.value = true
            val message = when (val result = transferRepository.enqueuePendingUploads()) {
                is AppResult.Success -> if (result.value == 0) {
                    UiText.Resource(Res.string.home_nothing_new_to_back_up)
                } else {
                    UiText.PluralResource(
                        Res.plurals.home_queued_files, result.value,
                        result.value
                    )
                }

                is AppResult.Failure -> result.error.toUiText()
            }
            _scanning.value = false
            _messages.tryEmit(message)
        }
    }

    val pendingSync: StateFlow<PendingSync> = fileRepository.observePendingPublishSummary()
        .map { summary -> PendingSync(summary.pendingFiles, summary.hasPendingFolders) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PendingSync())

    fun syncNow() = publishScheduler.kick()

    val sections: StateFlow<HomeSections> = settingsRepository.preferences
        .map(HomeSections::of)
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeSections.of(UserPreferences()))

    fun claimFirstConnect(): Boolean = firstConnectClaimed.compareAndSet(false, true)

    private val lockedPromptDismissed = MutableStateFlow(false)

    val lockedFilesPrompt: StateFlow<Int> = combine(
        channelRepository.observeActiveChannelId(),
        syncRepository.lockedFileCounts,
        lockedPromptDismissed
    ) { chatId, counts, dismissed ->
        if (dismissed || chatId == null) 0 else counts[chatId] ?: 0
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun dismissLockedFilesPrompt() {
        lockedPromptDismissed.value = true
    }

    fun scanNow() {
        if (_scanning.value) return
        viewModelScope.launch {
            _scanning.value = true
            val message = when (val result = backupRepository.startBackup(BackupTrigger.MANUAL)) {
                is AppResult.Success ->
                    if (result.value == null) {
                        UiText.Resource(Res.string.home_nothing_new_to_back_up)
                    } else {
                        UiText.Resource(Res.string.home_backing_up_new_files)
                    }

                is AppResult.Failure -> result.error.toUiText()
            }
            _scanning.value = false
            _messages.tryEmit(message)
        }
    }

    fun pauseBackup(sessionId: String) {
        viewModelScope.launch { backupRepository.pauseBackup(sessionId) }
    }

    fun resumeBackup(sessionId: String) {
        viewModelScope.launch { backupRepository.resumeBackup(sessionId) }
    }

    fun cancelBackup(sessionId: String) {
        viewModelScope.launch { backupRepository.cancelBackup(sessionId) }
    }

    fun lockNow() = appLockManager.lockNow()

    fun refreshPermissions() {
        missingPermissions.value = permissionChecker.missingCritical()
    }

    fun setFilter(filter: MyDataFilter) {
        _selectedFilter.value = filter
    }

    fun toggleViewMode() {
        viewModelScope.launch {
            settingsRepository.update { prefs ->
                val next = if (prefs.viewMode == ViewMode.GRID) ViewMode.LIST else ViewMode.GRID
                prefs.copy(viewMode = next)
            }
        }
    }

    fun createFolder(name: String, onCreated: (String) -> Unit = {}) {
        viewModelScope.launch {
            when (val result = fileRepository.createFolder(parentId = null, name = name)) {
                is AppResult.Success -> onCreated(result.value.id)
                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    fun downloadFile(file: DriveFile) {
        viewModelScope.launch {
            when (val result = transferRepository.enqueueDownload(file.id)) {
                is AppResult.Success ->
                    _messages.tryEmit(UiText.Resource(Res.string.files_queued_for_download, 1))
                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    fun toggleFavorite(file: DriveFile) {
        viewModelScope.launch {
            fileRepository.setFilesFavorite(listOf(file.id), !file.isFavorite)
        }
    }

    fun renameFile(fileId: String, newName: String) {
        viewModelScope.launch {
            fileRepository.renameFile(fileId, newName).let {
                if (it is AppResult.Failure) _messages.tryEmit(it.error.toUiText())
            }
        }
    }

    fun moveToTrash(file: DriveFile) {
        viewModelScope.launch {
            trashRepository.moveFilesToTrash(listOf(file.id))
            _messages.tryEmit(UiText.Resource(Res.string.message_moved_to_trash_count, 1))
        }
    }

    private val importScope = CoroutineScope(SupervisorJob() + dispatchers.io)

    override fun onCleared() {
        super.onCleared()
        importScope.cancel()
    }

    fun importAndUpload(uris: List<String>) {
        if (uris.isEmpty()) return
        importScope.launch {
            _messages.tryEmit(UiText.Resource(Res.string.files_import_preparing))
            val sources = uris.flatMap { uri -> fileImporter.expand(uri) }
            var imported = 0
            var restored = 0
            var duplicates = 0
            var failed = 0
            for (source in sources) {
                val destination = fileRepository.resolveImportFolder(source.relativeFolder, null)
                val file = fileImporter.import(source.reference)
                if (file == null) {
                    failed++
                    continue
                }
                val existing = fileRepository.findDuplicate(file.path)
                if (existing != null && existing.folderId == destination) {
                    duplicates++
                    fileImporter.discard(file)
                    continue
                }
                when (val result = fileRepository.importLocalFile(file.path, destination, file.name)) {
                    is AppResult.Success -> if (result.value.hasRemoteCopy) {
                        restored++
                    } else {
                        transferRepository.enqueueUpload(result.value.id)
                        imported++
                    }
                    is AppResult.Failure -> {
                        fileImporter.discard(file)
                        failed++
                    }
                }
            }
            if (imported + restored + duplicates + failed > 0) {
                val summary = when {
                    imported == 0 && restored == 0 && duplicates > 0 ->
                        UiText.Resource(Res.string.files_import_duplicates, duplicates)
                    imported > 0 && duplicates > 0 ->
                        UiText.Resource(Res.string.files_import_uploading_duplicates, imported, duplicates)
                    imported == 0 && restored > 0 && failed == 0 ->
                        UiText.Resource(Res.string.files_import_restored, restored)
                    imported == 0 && restored == 0 ->
                        UiText.Resource(Res.string.files_import_failed)
                    restored > 0 && failed == 0 ->
                        UiText.Resource(Res.string.files_import_uploading_restored, imported, restored)
                    failed == 0 ->
                        UiText.Resource(Res.string.files_import_uploading, imported)
                    else ->
                        UiText.Resource(Res.string.files_import_uploading_failed, imported, failed)
                }
                _messages.tryEmit(summary)
            }
        }
    }

    private companion object {
        const val COUNTS_DEBOUNCE_MS = 300L
        val firstConnectClaimed = AtomicBoolean(false)
    }
}
