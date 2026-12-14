package com.arzhiva.presentation.files

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.files.DeleteConsentRequest
import com.arzhiva.core.files.FileImporter
import com.arzhiva.core.files.ImportSource
import com.arzhiva.core.files.ImportedFile
import com.arzhiva.core.files.MimeTypes
import com.arzhiva.core.files.PendingShare
import com.arzhiva.core.files.SpaceCleanupScheduler
import com.arzhiva.core.files.UploadPreflightScanner
import com.arzhiva.core.transfer.CrossSourceTransferCoordinator
import com.arzhiva.domain.localsend.LocalSendPeer
import com.arzhiva.domain.localsend.LocalSendRepository
import com.arzhiva.domain.model.DriveFile
import com.arzhiva.domain.model.DriveFolder
import com.arzhiva.domain.model.FileQuerySpec
import com.arzhiva.domain.model.FileSortField
import com.arzhiva.domain.model.SortDirection
import com.arzhiva.domain.model.UserPreferences
import com.arzhiva.domain.model.ViewMode
import com.arzhiva.domain.repository.ChannelRepository
import com.arzhiva.domain.repository.FileRepository
import com.arzhiva.domain.repository.FileVersionRepository
import com.arzhiva.domain.repository.SettingsRepository
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.repository.SyncRepository
import com.arzhiva.domain.repository.TagRepository
import com.arzhiva.domain.repository.TransferRepository
import com.arzhiva.domain.repository.TrashRepository
import com.arzhiva.domain.repository.UnifiedSearchRepository
import com.arzhiva.domain.storage.CrossSourceTransferMode
import com.arzhiva.domain.storage.CrossSourceTransferRequest
import com.arzhiva.domain.storage.FileTag
import com.arzhiva.domain.storage.DeviceFileCategory
import com.arzhiva.domain.storage.FileVersion
import com.arzhiva.domain.storage.StorageEntry
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource
import com.arzhiva.domain.usecase.MakeAvailableOfflineUseCase
import com.arzhiva.presentation.common.ListPosition
import com.arzhiva.presentation.common.UiText
import com.arzhiva.presentation.common.toUiText
import com.arzhiva.presentation.permissions.AppPermission
import com.arzhiva.presentation.permissions.PermissionChecker
import com.arzhiva.presentation.components.collection.GridZoomLevel
import com.arzhiva.presentation.components.collection.SelectionCapabilities
import com.arzhiva.presentation.components.collection.zoomedIn
import com.arzhiva.presentation.components.collection.zoomedOut
import com.arzhiva.presentation.components.dialog.UploadReviewUiState
import com.arzhiva.presentation.navigation.Route
import com.arzhiva.resources.Res
import com.arzhiva.resources.files_copied_all
import com.arzhiva.resources.files_copied_partial
import com.arzhiva.resources.files_cut_count
import com.arzhiva.resources.files_import_copied
import com.arzhiva.resources.files_import_duplicates
import com.arzhiva.resources.files_import_failed
import com.arzhiva.resources.files_import_preparing
import com.arzhiva.resources.files_import_restored
import com.arzhiva.resources.files_import_uploading
import com.arzhiva.resources.files_import_uploading_copied
import com.arzhiva.resources.files_import_uploading_duplicates
import com.arzhiva.resources.files_import_uploading_failed
import com.arzhiva.resources.files_import_uploading_restored
import com.arzhiva.resources.files_moving_to_trash
import com.arzhiva.resources.files_queued_for_download
import com.arzhiva.resources.files_queued_for_upload
import com.arzhiva.resources.files_queued_partial
import com.arzhiva.resources.files_kept_offline_copies
import com.arzhiva.resources.files_removed_local_copies
import com.arzhiva.resources.files_root_name
import com.arzhiva.resources.files_share_needs_local
import com.arzhiva.resources.files_sync_result
import com.arzhiva.resources.message_moved_count
import com.arzhiva.resources.message_moved_to_trash_count
import com.arzhiva.resources.message_nothing_to_download
import com.arzhiva.resources.note_not_editable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class FilesViewModel(
    savedStateHandle: SavedStateHandle,
    private val fileRepository: FileRepository,
    private val trashRepository: TrashRepository,
    private val transferRepository: TransferRepository,
    private val settingsRepository: SettingsRepository,
    private val syncRepository: SyncRepository,
    private val fileImporter: FileImporter,
    private val pendingShare: PendingShare,
    private val makeAvailableOffline: MakeAvailableOfflineUseCase,
    private val clipboard: FileClipboard,
    private val storageSourceRepository: StorageSourceRepository? = null,
    private val crossSourceTransferCoordinator: CrossSourceTransferCoordinator? = null,
    private val localSendRepository: LocalSendRepository? = null,
    private val unifiedSearchRepository: UnifiedSearchRepository? = null,
    private val tagRepository: TagRepository? = null,
    private val fileVersionRepository: FileVersionRepository? = null,
    private val permissionChecker: PermissionChecker? = null,
    private val channelRepository: ChannelRepository? = null,
    private val spaceCleanupScheduler: SpaceCleanupScheduler? = null
) : ViewModel() {

    private val filesRoute: Route.Files? = runCatching { savedStateHandle.toRoute<Route.Files>() }.getOrNull()
    private val albumRoute: Route.GalleryAlbum? = null
    private val galleryRoute: Route.Gallery? = null

    private val folderId: String? = filesRoute?.folderId ?: albumRoute?.folderId
    private val _selectedFilter = MutableStateFlow(
        when {
            filesRoute?.initialFilter != null -> MyDataFilter.fromRouteValue(filesRoute.initialFilter)
            albumRoute != null || galleryRoute != null -> MyDataFilter.MEDIA
            else -> MyDataFilter.ALL
        }
    )

    val listPosition = ListPosition(savedStateHandle)

    private val selection = MutableStateFlow<Set<String>>(emptySet())
    private val folderSelection = MutableStateFlow<Set<String>>(emptySet())

    private val _working = MutableStateFlow<UiText?>(null)
    val working: StateFlow<UiText?> = _working.asStateFlow()

    private var rangeBase: Pair<Set<String>, Set<String>>? = null
    private val _allSelected = MutableStateFlow(false)
    private val _clickSelection = MutableStateFlow(false)
    val clickSelection: StateFlow<Boolean> = _clickSelection.asStateFlow()
    val allSelected: StateFlow<Boolean> = _allSelected.asStateFlow()

    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val _folderInfoTarget = MutableStateFlow<DriveFolder?>(null)
    val folderInfoTarget: StateFlow<DriveFolder?> = _folderInfoTarget.asStateFlow()

    private val _editRequests = MutableSharedFlow<EditNoteRequest>(extraBufferCapacity = 2)
    val editRequests = _editRequests.asSharedFlow()

    private val _shareRequests = MutableSharedFlow<ShareRequest>(extraBufferCapacity = 2)
    val shareRequests = _shareRequests.asSharedFlow()

    private val _infoTarget = MutableStateFlow<DriveFile?>(null)
    val infoTarget: StateFlow<DriveFile?> = _infoTarget.asStateFlow()

    val allTags: StateFlow<List<FileTag>> =
        (tagRepository?.observeAllTags() ?: flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val infoTargetTags: StateFlow<List<FileTag>> = _infoTarget
        .flatMapLatest { file ->
            if (file == null) flowOf(emptyList())
            else tagRepository?.observeTagsForFile(file.id) ?: flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val infoTargetVersions: StateFlow<List<FileVersion>> = _infoTarget
        .flatMapLatest { file ->
            if (file == null) flowOf(emptyList())
            else fileVersionRepository?.observeVersions(file.id) ?: flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _copying = MutableStateFlow(false)
    val copying: StateFlow<Boolean> = _copying.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    val storageSources: StateFlow<List<StorageSource>> =
        (storageSourceRepository?.observeEnabledSources() ?: flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeChannelId: StateFlow<Long?> =
        (channelRepository?.observeActiveChannelId() ?: flowOf(null))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val reclaimableBytes: StateFlow<Long> = fileRepository.observeReclaimableBytes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    val hideFreeSpaceBanner: StateFlow<Boolean> = settingsRepository.preferences
        .map { it.hideFreeSpaceBanner }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun setHideFreeSpaceBanner(hidden: Boolean) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(hideFreeSpaceBanner = hidden) }
        }
    }

    val nearbyPeers: StateFlow<List<LocalSendPeer>> =
        (localSendRepository?.state?.map { it.peers } ?: flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _multiSourceState = MutableStateFlow(MultiSourceBrowserState())
    val multiSourceState: StateFlow<MultiSourceBrowserState> = _multiSourceState.asStateFlow()

    private sealed interface PendingUploadPayload {
        data class VaultImport(
            val uris: List<String>,
            val targetFolderId: String?,
            val targetChatId: Long?,
            val deleteAfterUpload: Boolean
        ) : PendingUploadPayload

        data class CrossSource(
            val source: StorageSource,
            val entries: List<StorageEntry>,
            val destination: StorageSource,
            val mode: CrossSourceTransferMode
        ) : PendingUploadPayload
    }

    private val _uploadReview = MutableStateFlow<UploadReviewUiState?>(null)
    val uploadReview: StateFlow<UploadReviewUiState?> = _uploadReview.asStateFlow()

    private val _workingCancellable = MutableStateFlow(false)
    val workingCancellable: StateFlow<Boolean> = _workingCancellable.asStateFlow()

    private var pendingUpload: PendingUploadPayload? = null
    private var preflightScanJob: Job? = null
    private var activeBatchJob: Job? = null

    init {
        viewModelScope.launch {
            val repo = storageSourceRepository ?: return@launch
            val routeSourceId = filesRoute?.sourceId
            val requestedDeviceCategory = filesRoute?.initialFilter?.let { raw ->
                DeviceFileCategory.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            }
            if (routeSourceId != null) {
                val src = if (routeSourceId == "local:device") {
                    repo.ensureLocalSource()
                } else {
                    repo.getSource(routeSourceId)
                }
                if (src != null && src.type != StorageProviderType.TELEGRAM) {
                    if (src.type == StorageProviderType.LOCAL &&
                        requestedDeviceCategory != null &&
                        requestedDeviceCategory != DeviceFileCategory.FOLDERS
                    ) {
                        loadLocalCategoryEntries(src, requestedDeviceCategory)
                    } else {
                        loadSourceEntries(src, filesRoute.path.orEmpty(), resetHistory = true)
                    }
                }
            } else {
                val prefs = settingsRepository.preferences.first()
                if (prefs.storageChatId == null) {
                    val local = repo.ensureLocalSource()
                    if (requestedDeviceCategory != null && requestedDeviceCategory != DeviceFileCategory.FOLDERS) {
                        loadLocalCategoryEntries(local, requestedDeviceCategory)
                    } else {
                        loadSourceEntries(local, "", resetHistory = true)
                    }
                }
            }
        }
        if (channelRepository != null) {
            viewModelScope.launch {
                combine(
                    channelRepository.observeActiveChannelId(),
                    storageSources
                ) { activeId, sources -> activeId to sources }
                    .collect { (activeId, sources) ->
                        val currentSource = _multiSourceState.value.activeSource
                        if (currentSource != null && currentSource.type != StorageProviderType.TELEGRAM) {
                            return@collect
                        }
                        val matching = sources.firstOrNull {
                            it.type == StorageProviderType.TELEGRAM &&
                                (activeId == null || it.legacyChatId == activeId)
                        }
                        if (matching != null && matching.id != currentSource?.id) {
                            _multiSourceState.update { it.copy(activeSource = matching) }
                        }
                    }
            }
        }
    }

    private fun activeTelegramSource(): StorageSource? {
        val activeChatId = activeChannelId.value
        val sources = storageSources.value
        return sources.firstOrNull {
            it.type == StorageProviderType.TELEGRAM &&
                activeChatId != null &&
                it.legacyChatId == activeChatId
        } ?: sources.firstOrNull { it.type == StorageProviderType.TELEGRAM }
    }

    fun selectSource(source: StorageSource) {
        val showHidden = _multiSourceState.value.showHidden
        val gridView = _multiSourceState.value.categoryGridView
        if (source.type == StorageProviderType.TELEGRAM) {
            clearSelection()
            _multiSourceState.value = MultiSourceBrowserState(
                activeSource = source,
                showHidden = showHidden,
                categoryGridView = gridView
            )
            val targetChatId = source.legacyChatId
            if (targetChatId != null && channelRepository != null) {
                viewModelScope.launch {
                    val result = channelRepository.switchTo(targetChatId)
                    if (result is AppResult.Failure) {
                        _messages.tryEmit(result.error.toUiText())
                    }
                }
            }
            return
        }
        viewModelScope.launch {
            loadSourceEntries(source, "", resetHistory = true, currentLabel = "")
        }
    }

    fun selectDeviceCategory(category: DeviceFileCategory) {
        val current = _multiSourceState.value
        val source = current.activeSource ?: return
        if (source.type != StorageProviderType.LOCAL) return
        viewModelScope.launch {
            if (category == DeviceFileCategory.FOLDERS) {
                loadSourceEntries(
                    source = source,
                    path = current.currentPath,
                    resetHistory = false,
                    customHistory = current.pathHistory,
                    currentLabel = current.currentLabel
                )
            } else {
                loadLocalCategoryEntries(source, category)
            }
        }
    }

    fun toggleCategoryGridView() {
        _multiSourceState.update { it.copy(categoryGridView = !it.categoryGridView) }
    }

    fun navigateSourcePath(path: String, label: String?) {
        val current = _multiSourceState.value
        val source = current.activeSource ?: return
        val resolvedLabel = label?.takeIf(String::isNotBlank)
            ?: path.trimEnd('/', '\\').substringAfterLast('/').substringAfterLast('\\')
        viewModelScope.launch {
            val nextHistory = if (path.isBlank()) {
                emptyList()
            } else {
                current.pathHistory + (current.currentPath to current.currentLabel.ifBlank { source.displayName })
            }
            loadSourceEntries(
                source = source,
                path = path,
                resetHistory = false,
                customHistory = nextHistory,
                currentLabel = if (path.isBlank()) "" else resolvedLabel
            )
        }
    }

    fun navigateSourceUp() {
        val current = _multiSourceState.value
        val source = current.activeSource ?: return
        val history = current.pathHistory
        val previous = history.lastOrNull()
        val previousPath = previous?.first.orEmpty()
        val previousLabel = if (previousPath.isBlank()) "" else previous?.second.orEmpty()
        val trimmedHistory = if (history.isNotEmpty()) history.dropLast(1) else emptyList()
        viewModelScope.launch {
            loadSourceEntries(
                source = source,
                path = previousPath,
                resetHistory = false,
                customHistory = trimmedHistory,
                currentLabel = previousLabel
            )
        }
    }

    fun navigateSourceBreadcrumb(index: Int) {
        val current = _multiSourceState.value
        val source = current.activeSource ?: return
        if (index <= 0) {
            viewModelScope.launch {
                loadSourceEntries(source, "", resetHistory = true, currentLabel = "")
            }
            return
        }
        if (index >= current.pathHistory.size) return
        val target = current.pathHistory[index]
        val trimmedHistory = current.pathHistory.take(index)
        viewModelScope.launch {
            loadSourceEntries(
                source = source,
                path = target.first,
                resetHistory = false,
                customHistory = trimmedHistory,
                currentLabel = if (target.first.isBlank()) "" else target.second
            )
        }
    }

    fun toggleSourceShowHidden() {
        val current = _multiSourceState.value
        val source = current.activeSource ?: return
        val nextShowHidden = !current.showHidden
        _multiSourceState.update { it.copy(showHidden = nextShowHidden) }
        if (source.type != StorageProviderType.TELEGRAM) {
            viewModelScope.launch {
                if (source.type == StorageProviderType.LOCAL && current.deviceCategory != DeviceFileCategory.FOLDERS) {
                    loadLocalCategoryEntries(
                        source = source,
                        category = current.deviceCategory,
                        includeHiddenOverride = nextShowHidden
                    )
                } else {
                    loadSourceEntries(
                        source = source,
                        path = current.currentPath,
                        resetHistory = false,
                        customHistory = current.pathHistory,
                        currentLabel = current.currentLabel,
                        includeHiddenOverride = nextShowHidden
                    )
                }
            }
        }
    }

    fun toggleSourceSelection(entry: StorageEntry) {
        _multiSourceState.update { state ->
            val next = if (entry.path in state.selectedPaths) {
                state.selectedPaths - entry.path
            } else {
                state.selectedPaths + entry.path
            }
            state.copy(selectedPaths = next)
        }
    }

    fun toggleSelectAllSourceEntries() {
        _multiSourceState.update { state ->
            val allPaths = state.entries.map { it.path }.toSet()
            val next = if (allPaths.isNotEmpty() && state.selectedPaths.size >= allPaths.size) {
                emptySet()
            } else {
                allPaths
            }
            state.copy(selectedPaths = next)
        }
    }

    fun clearSourceSelection() {
        _multiSourceState.update { it.copy(selectedPaths = emptySet()) }
    }

    fun deleteSelectedSourceEntries() {
        val current = _multiSourceState.value
        val repo = storageSourceRepository ?: return
        val targets = current.entries.filter { it.path in current.selectedPaths }
        if (targets.isEmpty()) return
        clearSourceSelection()
        viewModelScope.launch {
            var deleted = 0
            var failed = 0
            targets.forEach { entry ->
                when (repo.deleteEntry(entry.sourceId, entry.path)) {
                    is AppResult.Success -> deleted++
                    is AppResult.Failure -> failed++
                }
            }
            if (failed == 0) {
                _messages.tryEmit(UiText.Plain("Deleted $deleted ${if (deleted == 1) "item" else "items"}"))
            } else {
                _messages.tryEmit(UiText.Plain("Deleted $deleted, failed $failed"))
            }
            refreshSource()
        }
    }

    fun refreshSource() {
        val current = _multiSourceState.value
        val source = current.activeSource ?: return
        if (source.type == StorageProviderType.TELEGRAM) {
            refresh()
            return
        }
        remoteThumbAttempted.clear()
        viewModelScope.launch {
            if (source.type == StorageProviderType.LOCAL && current.deviceCategory != DeviceFileCategory.FOLDERS) {
                loadLocalCategoryEntries(source, current.deviceCategory)
            } else {
                loadSourceEntries(
                    source = source,
                    path = current.currentPath,
                    resetHistory = false,
                    customHistory = current.pathHistory,
                    currentLabel = current.currentLabel
                )
            }
        }
    }

    private val remoteThumbSemaphore = Semaphore(3)
    private val remoteThumbAttempted = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    fun openExternalEntry(entry: StorageEntry, onReady: (String) -> Unit) {
        val existing = entry.localPath?.takeIf(String::isNotBlank)
            ?: _multiSourceState.value.remotePreviewPaths[entry.entryId]
        if (existing != null) {
            onReady(existing)
            return
        }
        val repo = storageSourceRepository ?: return
        if (_multiSourceState.value.openingEntryId == entry.entryId) return
        viewModelScope.launch {
            _multiSourceState.update { it.copy(openingEntryId = entry.entryId) }
            val result = repo.materializeEntryForPreview(entry)
            _multiSourceState.update { state ->
                val updatedMap = if (result is AppResult.Success) {
                    state.remotePreviewPaths + (entry.entryId to result.value)
                } else {
                    state.remotePreviewPaths
                }
                state.copy(
                    openingEntryId = if (state.openingEntryId == entry.entryId) null else state.openingEntryId,
                    remotePreviewPaths = updatedMap
                )
            }
            when (result) {
                is AppResult.Success -> onReady(result.value)
                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    fun requestExternalThumbnail(entry: StorageEntry) {
        if (entry.isDirectory) return
        if (!entry.localPath.isNullOrBlank()) return
        if (_multiSourceState.value.remotePreviewPaths.containsKey(entry.entryId)) return
        if (entry.sizeBytes > MAX_REMOTE_THUMB_BYTES) return
        if (!com.arzhiva.core.files.MimeTypes.supportsInlineThumbnail(entry.mimeType, entry.name)) return
        val repo = storageSourceRepository ?: return
        if (!remoteThumbAttempted.add(entry.entryId)) return
        viewModelScope.launch {
            remoteThumbSemaphore.withPermit {
                val result = repo.materializeEntryForPreview(entry, maxBytes = MAX_REMOTE_THUMB_BYTES)
                if (result is AppResult.Success) {
                    _multiSourceState.update { state ->
                        state.copy(remotePreviewPaths = state.remotePreviewPaths + (entry.entryId to result.value))
                    }
                }
            }
        }
    }

    fun createSourceFolder(name: String) {
        val current = _multiSourceState.value
        val source = current.activeSource ?: return
        val repo = storageSourceRepository ?: return
        viewModelScope.launch {
            when (val res = repo.createFolder(source.id, current.currentPath, name)) {
                is AppResult.Success -> refreshSource()
                is AppResult.Failure -> _messages.tryEmit(res.error.toUiText())
            }
        }
    }

    fun renameSourceEntry(entry: StorageEntry, newName: String) {
        val repo = storageSourceRepository ?: return
        viewModelScope.launch {
            when (val res = repo.renameEntry(entry.sourceId, entry.path, newName)) {
                is AppResult.Success -> refreshSource()
                is AppResult.Failure -> _messages.tryEmit(res.error.toUiText())
            }
        }
    }

    fun deleteSourceEntry(entry: StorageEntry) {
        val repo = storageSourceRepository ?: return
        viewModelScope.launch {
            when (val res = repo.deleteEntry(entry.sourceId, entry.path)) {
                is AppResult.Success -> refreshSource()
                is AppResult.Failure -> _messages.tryEmit(res.error.toUiText())
            }
        }
    }

    fun transferEntryToSource(
        entry: StorageEntry,
        destination: StorageSource,
        mode: CrossSourceTransferMode
    ) {
        uploadEntriesToSource(listOf(entry), destination, mode)
    }

    fun requestVaultUploadReview(uris: List<String>, target: String? = folderId) {
        if (uris.isEmpty()) return
        preflightScanJob?.cancel()
        val activeSource = activeTelegramSource()
        val destName = activeSource?.displayName ?: "Telegram Cloud"
        pendingUpload = PendingUploadPayload.VaultImport(
            uris = uris,
            targetFolderId = target,
            targetChatId = activeSource?.legacyChatId,
            deleteAfterUpload = false
        )
        _uploadReview.value = UploadReviewUiState(
            destinationName = destName,
            actionLabel = "Start Upload",
            scanning = true,
            allowDeleteAfterUpload = true,
            deleteAfterUpload = false
        )
        preflightScanJob = viewModelScope.launch {
            val summary = UploadPreflightScanner.scanLocalReferences(
                references = uris,
                destinationName = destName,
                fileImporter = fileImporter,
                includeHidden = _multiSourceState.value.showHidden,
                onProgress = { files, bytes ->
                    _uploadReview.update { it?.copy(scannedFiles = files, scannedBytes = bytes) }
                }
            )
            _uploadReview.update {
                it?.copy(
                    scanning = false,
                    scannedFiles = summary.totalFiles,
                    scannedBytes = summary.totalBytes,
                    summary = summary
                )
            }
        }
    }

    fun requestCrossSourceUploadReview(
        entries: List<StorageEntry>,
        destination: StorageSource,
        mode: CrossSourceTransferMode = CrossSourceTransferMode.COPY,
        canChangeDestination: Boolean = false
    ) {
        val current = _multiSourceState.value
        val source = current.activeSource ?: return
        if (entries.isEmpty()) return
        preflightScanJob?.cancel()
        pendingUpload = PendingUploadPayload.CrossSource(source, entries, destination, mode)
        val allowMoveChoice = source.type == StorageProviderType.LOCAL
        val moveSelected = mode == CrossSourceTransferMode.MOVE
        _uploadReview.value = UploadReviewUiState(
            destinationName = destination.displayName,
            actionLabel = if (moveSelected) "Move Files" else "Start Upload",
            scanning = true,
            canChangeDestination = canChangeDestination,
            allowDeleteAfterUpload = allowMoveChoice,
            deleteAfterUpload = moveSelected
        )
        preflightScanJob = viewModelScope.launch {
            val summary = UploadPreflightScanner.scanStorageEntries(
                source = source,
                entries = entries,
                destinationName = destination.displayName,
                repository = storageSourceRepository,
                includeHidden = current.showHidden,
                onProgress = { files, bytes ->
                    _uploadReview.update { it?.copy(scannedFiles = files, scannedBytes = bytes) }
                }
            )
            _uploadReview.update {
                it?.copy(
                    scanning = false,
                    scannedFiles = summary.totalFiles,
                    scannedBytes = summary.totalBytes,
                    summary = summary
                )
            }
        }
    }

    fun setUploadDeleteAfterUpload(deleteAfterUpload: Boolean) {
        when (val payload = pendingUpload) {
            is PendingUploadPayload.VaultImport -> {
                pendingUpload = payload.copy(deleteAfterUpload = deleteAfterUpload)
            }
            is PendingUploadPayload.CrossSource -> {
                pendingUpload = payload.copy(
                    mode = if (deleteAfterUpload) CrossSourceTransferMode.MOVE else CrossSourceTransferMode.COPY
                )
            }
            null -> return
        }
        _uploadReview.update {
            it?.copy(
                deleteAfterUpload = deleteAfterUpload,
                actionLabel = if (deleteAfterUpload) "Move Files" else "Start Upload"
            )
        }
    }

    fun dismissUploadReview() {
        preflightJobOrScanCancel()
        pendingUpload = null
        _uploadReview.value = null
    }

    private fun preflightJobOrScanCancel() {
        preflightScanJob?.cancel()
        preflightScanJob = null
    }

    fun confirmPendingUpload() {
        val payload = pendingUpload ?: return
        preflightJobOrScanCancel()
        pendingUpload = null
        _uploadReview.value = null
        when (payload) {
            is PendingUploadPayload.VaultImport -> importAndUpload(
                uris = payload.uris,
                target = payload.targetFolderId,
                targetChatId = payload.targetChatId,
                deleteAfterUpload = payload.deleteAfterUpload
            )
            is PendingUploadPayload.CrossSource -> uploadEntriesToSource(
                entries = payload.entries,
                destination = payload.destination,
                mode = payload.mode
            )
        }
    }

    fun cancelActiveBatchAndCleanup() {
        activeBatchJob?.cancel()
        activeBatchJob = null
        _working.value = null
        _workingCancellable.value = false
        _folderConflict.value = null
        _fileConflict.value = null
        viewModelScope.launch {
            val res = transferRepository.cancelAllAndCleanup()
            val detail = if (res.cancelledTransfers > 0 || res.removedPendingFiles > 0) {
                "Upload cancelled & cleaned up (${res.cancelledTransfers} stopped)"
            } else {
                "Upload cancelled & cleaned up"
            }
            _messages.tryEmit(UiText.Plain(detail))
            refreshSource()
        }
    }

    fun uploadEntriesToSource(
        entries: List<StorageEntry>,
        destination: StorageSource,
        mode: CrossSourceTransferMode = CrossSourceTransferMode.COPY
    ) {
        val current = _multiSourceState.value
        val source = current.activeSource ?: return
        if (entries.isEmpty()) return
        clearSourceSelection()

        // Fast-path: Local -> Telegram Vault uses the native resumable multi-part FileImporter pipeline,
        // supporting both individual files and entire folders with deduplication and conflict resolution,
        // while honouring the chosen target channel and MOVE cleanup mode.
        if (destination.type == StorageProviderType.TELEGRAM && source.type == StorageProviderType.LOCAL) {
            val localPaths = entries.mapNotNull { entry ->
                entry.localPath?.takeIf(String::isNotBlank) ?: entry.path.takeIf(String::isNotBlank)
            }
            if (localPaths.isNotEmpty()) {
                importAndUpload(
                    uris = localPaths,
                    target = null,
                    targetChatId = destination.legacyChatId,
                    deleteAfterUpload = (mode == CrossSourceTransferMode.MOVE)
                )
                return
            }
        }

        val coordinator = crossSourceTransferCoordinator ?: return
        val repo = storageSourceRepository
        activeBatchJob?.cancel()
        activeBatchJob = viewModelScope.launch {
            val verb = if (mode == CrossSourceTransferMode.COPY) "Uploading" else "Moving"
            val label = if (entries.size == 1) entries.first().name else "${entries.size} items"
            _workingCancellable.value = true
            _working.value = UiText.Plain("$verb $label to ${destination.displayName}…")
            var succeeded = 0
            var failed = 0
            var lastError: UiText? = null

            suspend fun transferRecursively(entry: StorageEntry, destParent: String) {
                currentCoroutineContext().ensureActive()
                if (entry.isDirectory) {
                    if (repo == null) {
                        failed++
                        return
                    }
                    val created = repo.createFolder(destination.id, destParent, entry.name)
                    val nextParent = when (created) {
                        is AppResult.Success -> created.value.path
                        is AppResult.Failure -> {
                            if (destParent.isBlank()) entry.name else "$destParent/${entry.name}"
                        }
                    }
                    val children = (repo.listEntries(source.id, entry.path, includeHidden = current.showHidden) as? AppResult.Success)
                        ?.value.orEmpty()
                    children.forEach { child -> transferRecursively(child, nextParent) }
                    return
                }
                val result = coordinator.copyOrMove(
                    CrossSourceTransferRequest(
                        entry = entry,
                        source = source,
                        destination = destination,
                        destinationParentPath = destParent,
                        mode = mode
                    )
                )
                when (result) {
                    is AppResult.Success -> succeeded++
                    is AppResult.Failure -> {
                        failed++
                        lastError = result.error.toUiText()
                    }
                }
            }

            try {
                entries.forEach { entry -> transferRecursively(entry, "") }
                when {
                    succeeded > 0 && failed == 0 -> {
                        val msg = if (succeeded == 1 && entries.size == 1 && !entries.first().isDirectory) {
                            "${entries.first().name} uploaded to ${destination.displayName}"
                        } else {
                            "$succeeded ${if (succeeded == 1) "file" else "files"} uploaded to ${destination.displayName}"
                        }
                        _messages.tryEmit(UiText.Plain(msg))
                        refreshSource()
                    }
                    succeeded > 0 -> {
                        _messages.tryEmit(UiText.Plain("Uploaded $succeeded, failed $failed"))
                        refreshSource()
                    }
                    else -> {
                        _messages.tryEmit(lastError ?: UiText.Plain("Nothing to upload"))
                    }
                }
            } finally {
                _working.value = null
                _workingCancellable.value = false
            }
        }
    }

    fun sendEntryViaLocalSend(entry: StorageEntry, peer: LocalSendPeer) {
        sendEntriesViaLocalSend(listOf(entry), peer)
    }

    fun sendEntriesViaLocalSend(entries: List<StorageEntry>, peer: LocalSendPeer) {
        val localSend = localSendRepository ?: return
        val files = entries.filter { !it.isDirectory }
        if (files.isEmpty()) {
            _messages.tryEmit(UiText.Plain("Select one or more files to send nearby"))
            return
        }
        clearSourceSelection()
        viewModelScope.launch {
            val res = localSend.sendStorageEntries(peer, files.first().sourceId, files)
            when (res) {
                is AppResult.Success -> {
                    val label = if (files.size == 1) files.first().name else "${files.size} files"
                    _messages.tryEmit(UiText.Plain("Sending $label to ${peer.alias}"))
                }
                is AppResult.Failure -> _messages.tryEmit(res.error.toUiText())
            }
        }
    }

    suspend fun testSourceConnection(source: StorageSource, secret: String?): AppResult<Unit> {
        val repo = storageSourceRepository
            ?: return AppResult.Failure(AppError.UnsupportedOperation("Storage sources unavailable"))
        return repo.testConnection(source, secret)
    }

    fun addOrUpdateSource(source: StorageSource, secret: String?) {
        val repo = storageSourceRepository ?: return
        viewModelScope.launch {
            when (val res = repo.addOrUpdateSource(source, secret)) {
                is AppResult.Success -> {
                    _messages.tryEmit(UiText.Plain("Connected ${source.displayName}"))
                }
                is AppResult.Failure -> _messages.tryEmit(res.error.toUiText())
            }
        }
    }

    private suspend fun loadSourceEntries(
        source: StorageSource,
        path: String,
        resetHistory: Boolean,
        customHistory: List<Pair<String, String>>? = null,
        currentLabel: String? = null,
        includeHiddenOverride: Boolean? = null
    ) {
        val repo = storageSourceRepository ?: return
        val previousState = _multiSourceState.value
        val showHidden = includeHiddenOverride ?: previousState.showHidden
        val history = when {
            customHistory != null -> customHistory
            resetHistory -> emptyList()
            else -> previousState.pathHistory
        }
        val resolvedLabel = currentLabel ?: if (path.isBlank()) {
            ""
        } else {
            previousState.currentLabel.ifBlank {
                path.trimEnd('/', '\\').substringAfterLast('/').substringAfterLast('\\')
            }
        }
        _multiSourceState.update {
            it.copy(
                activeSource = source,
                currentPath = path,
                currentLabel = resolvedLabel,
                pathHistory = history,
                selectedPaths = emptySet(),
                showHidden = showHidden,
                deviceCategory = DeviceFileCategory.FOLDERS,
                missingCategoryPermission = null,
                loading = true,
                error = null
            )
        }
        when (val res = repo.listEntries(source.id, path, includeHidden = showHidden)) {
            is AppResult.Success -> {
                _multiSourceState.update {
                    it.copy(
                        entries = res.value,
                        loading = false,
                        error = null
                    )
                }
                val indexed = res.value
                viewModelScope.launch {
                    unifiedSearchRepository?.indexEntries(source.id, indexed)
                }
            }
            is AppResult.Failure -> {
                _multiSourceState.update {
                    it.copy(
                        entries = emptyList(),
                        loading = false,
                        error = res.error.toString()
                    )
                }
            }
        }
    }

    private suspend fun loadLocalCategoryEntries(
        source: StorageSource,
        category: DeviceFileCategory,
        includeHiddenOverride: Boolean? = null
    ) {
        val repo = storageSourceRepository ?: return
        val previousState = _multiSourceState.value
        val showHidden = includeHiddenOverride ?: previousState.showHidden
        val missingPermission = missingPermissionFor(category)
        _multiSourceState.update {
            it.copy(
                activeSource = source,
                selectedPaths = emptySet(),
                showHidden = showHidden,
                deviceCategory = category,
                missingCategoryPermission = missingPermission,
                loading = true,
                error = null
            )
        }
        when (val res = repo.scanLocalCategory(source.id, category, includeHidden = showHidden)) {
            is AppResult.Success -> {
                _multiSourceState.update {
                    it.copy(
                        entries = res.value,
                        missingCategoryPermission = missingPermissionFor(category),
                        loading = false,
                        error = null
                    )
                }
                val indexed = res.value
                viewModelScope.launch {
                    unifiedSearchRepository?.indexEntries(source.id, indexed)
                }
            }
            is AppResult.Failure -> {
                _multiSourceState.update {
                    it.copy(
                        entries = emptyList(),
                        missingCategoryPermission = missingPermissionFor(category),
                        loading = false,
                        error = res.error.toString()
                    )
                }
            }
        }
    }

    private fun missingPermissionFor(category: DeviceFileCategory): AppPermission? {
        val checker = permissionChecker ?: return null
        val required = when (category) {
            DeviceFileCategory.PHOTOS -> AppPermission.MEDIA_IMAGES
            DeviceFileCategory.VIDEOS -> AppPermission.MEDIA_VIDEO
            DeviceFileCategory.AUDIO -> AppPermission.MEDIA_AUDIO
            DeviceFileCategory.PDFS,
            DeviceFileCategory.DOCUMENTS,
            DeviceFileCategory.ARCHIVES -> AppPermission.ALL_FILES
            DeviceFileCategory.FOLDERS -> return null
        }
        return required.takeIf { !checker.isGranted(it) && checker.isRequestable(it) }
    }

    fun refresh() {
        if (_refreshing.value) return
        _refreshing.update { true }
        viewModelScope.launch {
            val startedAt = System.currentTimeMillis()
            when (val result = syncRepository.fullResync()) {
                is AppResult.Success -> {
                    val stats = result.value
                    if (stats.inserted > 0 || stats.updated > 0) {
                        _messages.tryEmit(
                            UiText.Resource(
                                Res.string.files_sync_result,
                                stats.inserted,
                                stats.updated
                            )
                        )
                    }
                }

                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
            val elapsed = System.currentTimeMillis() - startedAt
            if (elapsed < MIN_REFRESH_VISIBLE_MS) delay((MIN_REFRESH_VISIBLE_MS - elapsed).milliseconds)
            _refreshing.update { false }
        }
    }

    private val currentFolder: Flow<DriveFolder?> = folderFlow()

    private val querySpec: Flow<FileQuerySpec> =
        combine(settingsRepository.preferences, currentFolder, _selectedFilter) { prefs, folder, filter ->
            val categoryAcrossVault = folderId == null && filter.isCategoryScoped
            FileQuerySpec(
                folderId = folderId,
                filterByFolder = !categoryAcrossVault,
                categories = filter.categories,
                showHidden = folder?.isHidden == true,
                showArchived = folder?.isArchived == true,
                sortField = prefs.sortField,
                sortDirection = prefs.sortDirection
            )
        }.distinctUntilChanged()

    val pagedFiles: Flow<PagingData<DriveFile>> = combine(querySpec, _selectedFilter) { spec, filter ->
        spec to filter
    }.flatMapLatest { (spec, filter) ->
        if (filter == MyDataFilter.FOLDERS) flowOf(PagingData.empty())
        else fileRepository.pagedFiles(spec)
    }.cachedIn(viewModelScope)

    fun setFilter(filter: MyDataFilter) {
        clearSelection()
        _selectedFilter.value = filter
    }

    fun toggleViewMode() = updatePrefs { prefs ->
        val nextMode = if (prefs.viewMode == ViewMode.GRID) {
            com.arzhiva.domain.model.ViewMode.LIST
        } else {
            com.arzhiva.domain.model.ViewMode.GRID
        }
        prefs.copy(viewMode = nextMode)
    }

    /**
     * Follows the selected rows, so an action taken from the menu updates the menu that is still
     * open.
     */
    private val selectionCapabilities: Flow<Pair<Set<String>, SelectionCapabilities>> = selection
        .flatMapLatest { ids ->
            if (ids.isEmpty()) {
                flowOf(ids to SelectionCapabilities.of(emptyList()))
            } else {
                flow {
                    fileRepository.reconcileLocalCopies(ids.toList())
                    emitAll(
                        fileRepository.observeFilesByIds(ids.toList())
                            .map { files -> ids to SelectionCapabilities.of(files) }
                    )
                }
            }
        }

    val uiState: StateFlow<FilesUiState> = combine(
        settingsRepository.preferences,
        selectionCapabilities,
        folderSelection,
        currentFolder,
        combine(settingsRepository.preferences, currentFolder, _selectedFilter) { prefs, folder, filter ->
            Triple(prefs, folder, filter)
        }.flatMapLatest { (prefs, folder, filter) ->
            if (folderId == null && filter.isCategoryScoped) {
                flowOf(emptyList<DriveFolder>() to filter)
            } else {
                fileRepository.observeFolders(
                    parentId = folderId,
                    showHidden = folder?.isHidden == true,
                    showArchived = folder?.isArchived == true,
                    sortField = prefs.sortField,
                    sortDirection = prefs.sortDirection
                ).map { folders -> folders to filter }
            }
        }
    ) { prefs: UserPreferences, selectionState, selectedFolders, folder, foldersAndFilter ->
        val (selected, capabilities) = selectionState
        val (folders, filter) = foldersAndFilter
        FilesUiState(
            folderId = folderId,
            folderName = folder?.name?.let(UiText::Plain)
                ?: UiText.Resource(Res.string.files_root_name),
            breadcrumbs = breadcrumbsFor(folder),
            folders = folders,
            selection = selected,
            folderSelection = selectedFolders,
            activeFilter = filter,
            viewMode = prefs.viewMode,
            gridSize = prefs.gridSize,
            sortField = prefs.sortField,
            sortDirection = prefs.sortDirection,
            showHidden = prefs.showHiddenFiles,
            loaded = true,
            capabilities = capabilities
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FilesUiState())

    private fun folderFlow(): Flow<DriveFolder?> =
        folderId?.let { fileRepository.observeFolder(it) }
            ?: MutableStateFlow<DriveFolder?>(null)

    private suspend fun breadcrumbsFor(folder: DriveFolder?): List<FolderCrumb> {
        val trail = ArrayDeque<FolderCrumb>()
        var current = folder
        var guard = 0
        while (current != null && guard++ < MAX_BREADCRUMB_DEPTH) {
            trail.addFirst(FolderCrumb(current.id, UiText.Plain(current.name)))
            current = current.parentId?.let { fileRepository.getFolder(it) }
        }
        trail.addFirst(FolderCrumb(null, UiText.Resource(Res.string.files_root_name)))
        return trail.toList()
    }

    fun toggleSelection(fileId: String) {
        _allSelected.update { false }
        _clickSelection.update { false }
        selection.update { current ->
            if (fileId in current) current - fileId else current + fileId
        }
    }

    fun toggleFolderSelection(folderId: String) {
        _allSelected.update { false }
        _clickSelection.update { false }
        folderSelection.update { current ->
            if (folderId in current) current - folderId else current + folderId
        }
    }

    fun clearSelection() {
        _allSelected.update { false }
        selection.update { emptySet() }
        folderSelection.update { emptySet() }
    }

    fun selectAll() {
        viewModelScope.launch {
            val ids = fileRepository.fileIds(querySpec.first())
            folderSelection.update { uiState.value.folders.map { folder -> folder.id }.toSet() }
            selection.update { ids.toSet() }
            _allSelected.update { true }
            _clickSelection.update { false }
        }
    }

    fun selectOnly(fileId: String?, folderId: String?, byClick: Boolean) {
        _allSelected.update { false }
        _clickSelection.update { byClick }
        selection.update { setOfNotNull(fileId) }
        folderSelection.update { setOfNotNull(folderId) }
    }

    fun selectRange(fileIds: List<String>, folderIds: List<String>) {
        _allSelected.update { false }
        _clickSelection.update { false }
        selection.update { fileIds.toSet() }
        folderSelection.update { folderIds.toSet() }
    }

    fun startRangeSelection() {
        rangeBase = selection.value to folderSelection.value
    }

    fun extendRangeSelection(fileIds: List<String>, folderIds: List<String>) {
        val base = rangeBase ?: return
        _allSelected.update { false }
        _clickSelection.update { false }
        selection.update { base.first + fileIds }
        folderSelection.update { base.second + folderIds }
    }

    fun endRangeSelection() {
        rangeBase = null
    }

    fun zoomIn() = applyZoom(GridZoomLevel::zoomedIn)

    fun zoomOut() = applyZoom(GridZoomLevel::zoomedOut)

    private fun applyZoom(transform: (GridZoomLevel) -> GridZoomLevel) = updatePrefs { prefs ->
        val next = transform(GridZoomLevel(prefs.viewMode, prefs.gridSize))
        prefs.copy(viewMode = next.viewMode, gridSize = next.gridSize)
    }

    fun setSort(field: FileSortField, direction: SortDirection) =
        updatePrefs { it.copy(sortField = field, sortDirection = direction) }

    suspend fun createFolderIn(parentId: String?, name: String): Boolean =
        when (val result = fileRepository.createFolder(parentId, name)) {
            is AppResult.Success -> true
            is AppResult.Failure -> {
                _messages.tryEmit(result.error.toUiText())
                false
            }
        }

    fun createFolder(name: String) {
        viewModelScope.launch {
            when (val result = fileRepository.createFolder(folderId, name)) {
                is AppResult.Success -> Unit
                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    private val _renameTarget = MutableStateFlow<RenameTarget?>(null)
    val renameTarget: StateFlow<RenameTarget?> = _renameTarget.asStateFlow()

    fun requestRenameSelected() =
        requestRename(selection.value.singleOrNull(), folderSelection.value.singleOrNull())

    fun requestRename(fileId: String?, folderId: String?) {
        viewModelScope.launch {
            _renameTarget.value = when {
                fileId != null && folderId == null ->
                    fileRepository.getFile(fileId)?.let {
                        RenameTarget(it.id, it.name, isFolder = false)
                    }

                folderId != null && fileId == null ->
                    fileRepository.getFolder(folderId)?.let {
                        RenameTarget(it.id, it.name, isFolder = true)
                    }

                else -> null
            }
        }
    }

    fun dismissRename() {
        _renameTarget.value = null
    }

    fun confirmRename(newName: String) {
        val target = _renameTarget.value ?: return
        _renameTarget.value = null
        clearSelection()
        if (target.isFolder) renameFolder(target.id, newName) else renameFile(target.id, newName)
    }

    fun renameFile(fileId: String, newName: String) {
        viewModelScope.launch {
            fileRepository.renameFile(fileId, newName).let {
                if (it is AppResult.Failure) _messages.tryEmit(it.error.toUiText())
            }
        }
    }

    fun renameFolder(id: String, newName: String) {
        viewModelScope.launch {
            fileRepository.renameFolder(id, newName).let {
                if (it is AppResult.Failure) _messages.tryEmit(it.error.toUiText())
            }
        }
    }

    fun trashSelected() {
        val ids = selection.value.toList()
        val folderIds = folderSelection.value.toList()
        val total = ids.size + folderIds.size
        clearSelection()
        _working.value = UiText.Resource(Res.string.files_moving_to_trash, total)
        viewModelScope.launch {
            withContext(NonCancellable) {
                if (ids.isNotEmpty()) trashRepository.moveFilesToTrash(ids)
                folderIds.forEach { trashRepository.moveFolderToTrash(it) }
            }
            _working.value = null
            _messages.tryEmit(UiText.Resource(Res.string.message_moved_to_trash_count, total))
        }
    }

    fun deleteSelectedPermanently() {
        val ids = selection.value.toList()
        val folderIds = folderSelection.value.toList()
        val total = ids.size + folderIds.size
        if (total == 0) return
        val anyRemote = folderIds.isNotEmpty() || uiState.value.capabilities.anyHasRemoteCopy
        clearSelection()
        _working.value = UiText.Plain(
            if (anyRemote) "Deleting $total item(s) from app & Telegram…"
            else "Deleting $total item(s)…"
        )
        viewModelScope.launch {
            var error: AppError? = null
            withContext(NonCancellable) {
                if (ids.isNotEmpty()) {
                    val res = trashRepository.deleteFilesPermanently(ids)
                    if (res is AppResult.Failure) error = res.error
                }
                folderIds.forEach { folderId ->
                    val res = trashRepository.deleteFolderPermanently(folderId)
                    if (res is AppResult.Failure && error == null) error = res.error
                }
            }
            _working.value = null
            _messages.tryEmit(
                error?.toUiText() ?: UiText.Plain(
                    if (anyRemote) "Deleted $total item(s) from app & Telegram"
                    else "Deleted $total item(s)"
                )
            )
        }
    }

    fun uploadSelected() {
        val ids = selection.value.toList()
        clearSelection()
        viewModelScope.launch {
            var failures = 0
            ids.forEach { id ->
                if (transferRepository.enqueueUpload(id) is AppResult.Failure) failures++
            }
            _messages.tryEmit(
                if (failures == 0) {
                    UiText.Resource(Res.string.files_queued_for_upload, ids.size)
                } else {
                    UiText.Resource(Res.string.files_queued_partial, ids.size - failures, failures)
                }
            )
        }
    }

    fun downloadSelected() {
        val fileIds = selection.value.toList()
        val folderIds = folderSelection.value.toList()
        clearSelection()
        viewModelScope.launch {
            val ids = (
                    fileIds + folderIds.flatMap { fileRepository.fileIdsInTree(it) }
                    ).distinct()
            if (ids.isEmpty()) {
                _messages.tryEmit(UiText.Resource(Res.string.message_nothing_to_download))
                return@launch
            }
            var failures = 0
            ids.forEach { id ->
                if (transferRepository.enqueueDownload(id) is AppResult.Failure) failures++
            }
            _messages.tryEmit(
                if (failures == 0) {
                    UiText.Resource(Res.string.files_queued_for_download, ids.size)
                } else {
                    UiText.Resource(Res.string.files_queued_partial, ids.size - failures, failures)
                }
            )
        }
    }

    fun setSelectedAvailableOffline(available: Boolean) {
        val ids = selection.value.toList()
        val folderIds = folderSelection.value.toList()
        clearSelection()
        viewModelScope.launch {
            val queued = makeAvailableOffline(ids, folderIds, available)
            if (queued > 0) {
                _messages.tryEmit(UiText.Resource(Res.string.files_queued_for_download, queued))
            }
        }
    }

    fun favoriteSelected(favorite: Boolean) {
        val ids = selection.value.toList()
        val folderIds = folderSelection.value.toList()
        clearSelection()
        viewModelScope.launch {
            if (ids.isNotEmpty()) fileRepository.setFilesFavorite(ids, favorite)
            folderIds.forEach { fileRepository.setFolderFavorite(it, favorite) }
        }
    }

    fun hideSelected(hidden: Boolean) {
        val ids = selection.value.toList()
        val folderIds = folderSelection.value.toList()
        clearSelection()
        viewModelScope.launch {
            if (ids.isNotEmpty()) fileRepository.setFilesHidden(ids, hidden)
            folderIds.forEach { fileRepository.setFolderHidden(it, hidden) }
        }
    }

    fun archiveSelected(archived: Boolean) {
        val ids = selection.value.toList()
        val folderIds = folderSelection.value.toList()
        clearSelection()
        viewModelScope.launch {
            if (ids.isNotEmpty()) fileRepository.setFilesArchived(ids, archived)
            folderIds.forEach { fileRepository.setFolderArchived(it, archived) }
        }
    }

    fun moveSelected(targetFolderId: String?) {
        val ids = selection.value.toList()
        val folderIds = folderSelection.value.toList()
        clearSelection()
        move(ids, folderIds, targetFolderId)
    }

    fun cutSelected() {
        val items = CutItems(selection.value.toList(), folderSelection.value.toList())
        val total = items.fileIds.size + items.folderIds.size
        if (total == 0) return
        clearSelection()
        clipboard.cut(items)
        _messages.tryEmit(UiText.Resource(Res.string.files_cut_count, total))
    }

    fun paste() {
        val items = clipboard.take() ?: return
        move(items.fileIds, items.folderIds, folderId)
    }

    private fun move(ids: List<String>, folderIds: List<String>, targetFolderId: String?) {
        viewModelScope.launch {
            var failures = 0
            if (ids.isNotEmpty()) {
                val result = fileRepository.moveFiles(ids, targetFolderId)
                if (result is AppResult.Failure) {
                    _messages.tryEmit(result.error.toUiText())
                    return@launch
                }
            }
            folderIds.forEach { id ->
                val result = fileRepository.moveFolder(id, targetFolderId)
                if (result is AppResult.Failure) {
                    failures++
                    _messages.tryEmit(result.error.toUiText())
                }
            }
            if (failures == 0) _messages.tryEmit(
                UiText.Resource(
                    Res.string.message_moved_count,
                    ids.size + folderIds.size
                )
            )
        }
    }

    fun copySelected(targetFolderId: String?) {
        val ids = selection.value.toList()
        clearSelection()
        _copying.update { true }
        viewModelScope.launch {
            when (val result = fileRepository.copyFiles(ids, targetFolderId)) {
                is AppResult.Success -> _messages.tryEmit(
                    if (result.value == ids.size) {
                        UiText.Resource(Res.string.files_copied_all, result.value)
                    } else {
                        UiText.Resource(Res.string.files_copied_partial, result.value, ids.size)
                    }
                )

                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
            _copying.update { false }
        }
    }

    suspend fun childFolders(parentId: String?): List<DriveFolder> =
        fileRepository.observeFolders(parentId, showHidden = true, showArchived = true).first()

    suspend fun folderName(id: String): String =
        fileRepository.getFolder(id)?.name.orEmpty()

    suspend fun parentFolderId(id: String): String? = fileRepository.getFolder(id)?.parentId

    private val _deleteConsentRequests =
        MutableSharedFlow<DeleteConsentRequest>(extraBufferCapacity = 1)
    val deleteConsentRequests = _deleteConsentRequests.asSharedFlow()
    private var pendingLocalCopyIds: List<String> = emptyList()
    private var pendingFreeUpAll: Boolean = false

    fun deleteLocalCopies() {
        pendingFreeUpAll = false
        val ids = selection.value.toList()
        clearSelection()
        removeLocalCopies(ids)
    }

    fun freeUpBackedUpSpace() {
        if (!fileRepository.needsLocalCopyConsent() && spaceCleanupScheduler != null) {
            pendingFreeUpAll = false
            spaceCleanupScheduler.freeUpSpace()
            _messages.tryEmit(UiText.Plain("Freeing backed-up local files from this device…"))
            return
        }
        viewModelScope.launch {
            when (val result = fileRepository.freeUpSpace()) {
                is AppResult.Success -> {
                    val consent = result.value.consentRequest
                    if (consent != null) {
                        pendingFreeUpAll = true
                        _deleteConsentRequests.tryEmit(consent)
                    } else {
                        pendingFreeUpAll = false
                        _messages.tryEmit(
                            UiText.Resource(
                                Res.string.files_removed_local_copies,
                                result.value.deletedCount
                            )
                        )
                    }
                }
                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    fun retryLocalCopyRemoval() {
        if (pendingFreeUpAll) {
            freeUpBackedUpSpace()
        } else {
            removeLocalCopies(pendingLocalCopyIds)
        }
    }

    private fun removeLocalCopies(ids: List<String>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            when (val result = fileRepository.deleteLocalCopy(ids)) {
                is AppResult.Success -> {
                    val consent = result.value.consentRequest
                    if (consent != null) {
                        pendingLocalCopyIds = ids
                        _deleteConsentRequests.tryEmit(consent)
                    } else {
                        pendingLocalCopyIds = emptyList()
                        val kept = result.value.keptOffline
                        _messages.tryEmit(
                            if (kept > 0 && result.value.deletedCount == 0) {
                                UiText.Resource(Res.string.files_kept_offline_copies, kept)
                            } else {
                                UiText.Resource(
                                    Res.string.files_removed_local_copies,
                                    result.value.deletedCount
                                )
                            }
                        )
                    }
                }

                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    val sharedUris: StateFlow<List<String>> = pendingShare.uris

    fun acceptShare(uris: List<String>, target: String?) {
        pendingShare.clear()
        importAndUpload(uris, target)
    }

    fun dismissShare() = pendingShare.clear()

    /**
     * Imports run outside viewModelScope: preparing a large pick can take
     * minutes, and leaving this screen must not silently cancel it.
     */
    private val importScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _folderConflict = MutableStateFlow<FolderConflict?>(null)
    val folderConflict: StateFlow<FolderConflict?> = _folderConflict.asStateFlow()

    fun importAndUpload(
        uris: List<String>,
        target: String? = folderId,
        targetChatId: Long? = null,
        deleteAfterUpload: Boolean = false
    ) {
        if (uris.isEmpty()) return
        val resolvedChatId = targetChatId ?: activeChannelId.value
        activeBatchJob?.cancel()
        activeBatchJob = importScope.launch {
            val sources = uris.flatMap { uri ->
                currentCoroutineContext().ensureActive()
                fileImporter.expand(uri)
            }
            val existing = fileRepository.folderNamesIn(target, resolvedChatId)
            val clashes = sources
                .mapNotNull { it.relativeFolder.substringBefore('/').takeIf(String::isNotEmpty) }
                .distinct()
                .filter { name -> existing.any { it.equals(name, ignoreCase = true) } }
            if (clashes.isEmpty()) {
                runImport(sources, target, resolvedChatId, deleteAfterUpload)
                return@launch
            }
            val taken = existing.mapTo(mutableSetOf()) { it.lowercase() }
            val renamed = clashes.associateWith { name ->
                generateSequence(2) { it + 1 }
                    .map { "$name ($it)" }
                    .first { it.lowercase() !in taken }
                    .also { taken += it.lowercase() }
            }
            _folderConflict.value = FolderConflict(
                names = clashes,
                renamed = renamed,
                sources = sources,
                target = target,
                targetChatId = resolvedChatId,
                deleteAfterUpload = deleteAfterUpload
            )
        }
    }

    fun mergeIntoExistingFolders() {
        val conflict = _folderConflict.getAndUpdate { null } ?: return
        activeBatchJob?.cancel()
        activeBatchJob = importScope.launch {
            runImport(
                conflict.sources,
                conflict.target,
                conflict.targetChatId,
                conflict.deleteAfterUpload
            )
        }
    }

    fun keepBothFolders() {
        val conflict = _folderConflict.getAndUpdate { null } ?: return
        val sources = conflict.sources.map { source ->
            val top = source.relativeFolder.substringBefore('/')
            val replacement = conflict.renamed[top] ?: return@map source
            source.copy(relativeFolder = replacement + source.relativeFolder.removePrefix(top))
        }
        activeBatchJob?.cancel()
        activeBatchJob = importScope.launch {
            runImport(
                sources,
                conflict.target,
                conflict.targetChatId,
                conflict.deleteAfterUpload
            )
        }
    }

    fun cancelFolderImport() {
        _folderConflict.value = null
    }

    private val _fileConflict = MutableStateFlow<FileConflict?>(null)
    val fileConflict: StateFlow<FileConflict?> = _fileConflict.asStateFlow()

    private suspend fun runImport(
        sources: List<ImportSource>,
        target: String?,
        targetChatId: Long?,
        deleteAfterUpload: Boolean
    ) {
        val showBlocking = sources.size >= 15
        if (showBlocking) {
            _workingCancellable.value = true
            _working.value = UiText.Plain("Preparing ${sources.size} files for upload…")
        } else {
            _messages.tryEmit(UiText.Resource(Res.string.files_import_preparing))
        }
        var imported = 0
        var restored = 0
        var duplicates = 0
        var copied = 0
        var failed = 0
        val clashes = mutableListOf<PendingImport>()
        try {
            for ((index, source) in sources.withIndex()) {
                currentCoroutineContext().ensureActive()
                if (showBlocking && index > 0 && index % 50 == 0) {
                    _working.value = UiText.Plain("Preparing $index / ${sources.size} files…")
                }
                val destination = fileRepository.resolveImportFolder(
                    source.relativeFolder,
                    target,
                    targetChatId
                )
                val file = fileImporter.import(source.reference)
                if (file == null) {
                    failed++
                    continue
                }
                val existing = fileRepository.findDuplicate(file.path, targetChatId)
                if (existing != null) {
                    if (existing.folderId == destination) {
                        duplicates++
                        if (deleteAfterUpload && existing.hasRemoteCopy && existing.localPath != null) {
                            removeLocalCopies(listOf(existing.id))
                        }
                    } else if (fileRepository.copyFiles(listOf(existing.id), destination)
                                is AppResult.Success
                    ) {
                        copied++
                        if (deleteAfterUpload && existing.hasRemoteCopy && existing.localPath != null) {
                            removeLocalCopies(listOf(existing.id))
                        }
                    } else {
                        failed++
                    }
                    fileImporter.discard(file)
                    continue
                }
                val clashing = fileRepository.fileIdsNamed(destination, file.name, targetChatId)
                if (clashing.isNotEmpty()) {
                    clashes += PendingImport(
                        file = file,
                        destination = destination,
                        clashingIds = clashing,
                        targetChatId = targetChatId,
                        deleteAfterUpload = deleteAfterUpload
                    )
                    continue
                }
                when (uploadImported(file, destination, targetChatId, deleteAfterUpload)) {
                    ImportOutcome.IMPORTED -> imported++
                    ImportOutcome.RESTORED -> restored++
                    ImportOutcome.FAILED -> failed++
                }
            }
            if (imported + restored + duplicates + copied + failed > 0) {
                _messages.tryEmit(importSummary(imported, restored, duplicates, copied, failed))
            }
            if (clashes.isNotEmpty()) _fileConflict.value = FileConflict(clashes)
        } finally {
            if (showBlocking) {
                _working.value = null
                _workingCancellable.value = false
            }
        }
    }

    private suspend fun uploadImported(
        file: ImportedFile,
        destination: String?,
        targetChatId: Long?,
        deleteAfterUpload: Boolean
    ): ImportOutcome =
        when (val result = fileRepository.importLocalFile(file.path, destination, file.name, targetChatId)) {
            is AppResult.Success -> if (result.value.hasRemoteCopy) {
                if (deleteAfterUpload && result.value.localPath != null) {
                    removeLocalCopies(listOf(result.value.id))
                }
                ImportOutcome.RESTORED
            } else {
                if (deleteAfterUpload) {
                    transferRepository.enqueueMoveUpload(result.value.id)
                } else {
                    transferRepository.enqueueUpload(result.value.id)
                }
                ImportOutcome.IMPORTED
            }

            is AppResult.Failure -> {
                fileImporter.discard(file)
                ImportOutcome.FAILED
            }
        }

    fun replaceExistingFiles() = resolveFileConflict(replace = true)

    fun keepBothFiles() = resolveFileConflict(replace = false)

    private fun resolveFileConflict(replace: Boolean) {
        val conflict = _fileConflict.getAndUpdate { null } ?: return
        importScope.launch {
            if (replace) {
                trashRepository.moveFilesToTrash(
                    conflict.pending.flatMap { it.clashingIds }.distinct()
                )
            }
            val outcomes = conflict.pending.map {
                uploadImported(it.file, it.destination, it.targetChatId, it.deleteAfterUpload)
            }
            _messages.tryEmit(
                importSummary(
                    imported = outcomes.count { it == ImportOutcome.IMPORTED },
                    restored = outcomes.count { it == ImportOutcome.RESTORED },
                    duplicates = 0,
                    copied = 0,
                    failed = outcomes.count { it == ImportOutcome.FAILED }
                )
            )
        }
    }

    fun cancelFileImport() {
        val conflict = _fileConflict.getAndUpdate { null } ?: return
        conflict.pending.forEach { fileImporter.discard(it.file) }
    }

    private fun importSummary(
        imported: Int,
        restored: Int,
        duplicates: Int,
        copied: Int,
        failed: Int
    ): UiText = when {
        imported == 0 && restored == 0 && duplicates == 0 && copied > 0 ->
            UiText.Resource(Res.string.files_import_copied, copied)

        imported > 0 && copied > 0 ->
            UiText.Resource(Res.string.files_import_uploading_copied, imported, copied)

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

        failed == 0 -> UiText.Resource(Res.string.files_import_uploading, imported)
        else -> UiText.Resource(Res.string.files_import_uploading_failed, imported, failed)
    }

    fun editSelectedNote() {
        val fileId = selection.value.singleOrNull() ?: return
        clearSelection()
        viewModelScope.launch {
            val file = fileRepository.getFiles(listOf(fileId)).firstOrNull() ?: return@launch
            if (!MimeTypes.isText(file.mimeType)) {
                _messages.tryEmit(UiText.Resource(Res.string.note_not_editable))
                return@launch
            }
            _editRequests.tryEmit(
                EditNoteRequest(fileId = file.id, title = file.name.substringBeforeLast('.'))
            )
        }
    }

    fun shareSelected() {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return
        clearSelection()
        viewModelScope.launch {
            val files = fileRepository.getFiles(ids)
            val paths = files.mapNotNull { it.localPath }
            if (paths.isEmpty()) {
                _messages.tryEmit(UiText.Resource(Res.string.files_share_needs_local))
                return@launch
            }
            val mimeType = files.map { it.mimeType }.distinct().singleOrNull() ?: "*/*"
            _shareRequests.tryEmit(ShareRequest(paths, mimeType))
            if (paths.size < files.size) {
                _messages.tryEmit(UiText.Resource(Res.string.files_share_needs_local))
            }
        }
    }

    fun showInfo(file: DriveFile) = _infoTarget.update { file }

    fun showInfoForSelection() {
        val fileId = selection.value.singleOrNull()
        val folderId = folderSelection.value.singleOrNull()
        viewModelScope.launch {
            when {
                fileId != null ->
                    fileRepository.getFiles(listOf(fileId)).firstOrNull()?.let { file ->
                        _infoTarget.update { file }
                    }

                folderId != null ->
                    uiState.value.folders.firstOrNull { it.id == folderId }?.let { folder ->
                        _folderInfoTarget.update { folder }
                    }
            }
            clearSelection()
        }
    }

    fun dismissFolderInfo() = _folderInfoTarget.update { null }

    fun dismissInfo() = _infoTarget.update { null }

    fun createAndAttachTag(fileId: String, name: String) {
        val repo = tagRepository ?: return
        viewModelScope.launch {
            val tag = (repo.createTag(name) as? AppResult.Success)?.value ?: return@launch
            repo.attachTag(fileId, tag.id)
        }
    }

    fun detachTag(fileId: String, tagId: String) {
        val repo = tagRepository ?: return
        viewModelScope.launch { repo.detachTag(fileId, tagId) }
    }

    fun deleteVersion(versionId: String) {
        val repo = fileVersionRepository ?: return
        viewModelScope.launch { repo.deleteVersion(versionId) }
    }

    private fun updatePrefs(transform: (UserPreferences) -> UserPreferences) {
        viewModelScope.launch { settingsRepository.update(transform) }
    }

    companion object {
        private const val MIN_REFRESH_VISIBLE_MS = 700L
        private const val MAX_BREADCRUMB_DEPTH = 64
        private const val MAX_REMOTE_THUMB_BYTES = 16L * 1024L * 1024L
    }
}
