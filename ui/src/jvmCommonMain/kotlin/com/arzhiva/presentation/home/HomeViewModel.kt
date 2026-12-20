package com.arzhiva.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.dispatchers.DispatcherProvider
import com.arzhiva.core.files.DeleteConsentRequest
import com.arzhiva.core.files.FileImporter
import com.arzhiva.core.files.SpaceCleanupScheduler
import com.arzhiva.core.files.UploadPreflightScanner
import com.arzhiva.core.network.NetworkMonitor
import com.arzhiva.core.network.NetworkStatus
import com.arzhiva.presentation.permissions.PermissionChecker
import com.arzhiva.core.power.PowerMonitor
import com.arzhiva.core.publish.PublishScheduler
import com.arzhiva.core.security.AppLockManager
import com.arzhiva.core.transfer.BackupGate
import com.arzhiva.domain.insights.StorageInsights
import com.arzhiva.domain.model.BackupTrigger
import com.arzhiva.domain.model.DriveChannel
import com.arzhiva.domain.model.DriveFile
import com.arzhiva.domain.model.FileQuerySpec
import com.arzhiva.domain.model.FileSortField
import com.arzhiva.domain.model.SortDirection
import com.arzhiva.domain.model.StorageSlice
import com.arzhiva.domain.model.UserPreferences
import com.arzhiva.domain.model.ViewMode
import com.arzhiva.domain.repository.BackupRepository
import com.arzhiva.domain.repository.ChannelRepository
import com.arzhiva.domain.repository.FileRepository
import com.arzhiva.domain.repository.SettingsRepository
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.repository.SyncRepository
import com.arzhiva.domain.repository.TelegramAuthRepository
import com.arzhiva.domain.repository.TransferRepository
import com.arzhiva.domain.repository.TrashRepository
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource
import com.arzhiva.domain.usecase.ObserveStorageInsightsUseCase
import com.arzhiva.presentation.common.CloudStorageUsage
import com.arzhiva.presentation.common.UiText
import com.arzhiva.presentation.common.toUiText
import com.arzhiva.presentation.components.dialog.UploadReviewUiState
import com.arzhiva.presentation.files.MyDataFilter
import com.arzhiva.resources.Res
import com.arzhiva.resources.files_import_duplicates
import com.arzhiva.resources.files_import_failed
import com.arzhiva.resources.files_import_preparing
import com.arzhiva.resources.files_import_restored
import com.arzhiva.resources.files_import_uploading
import com.arzhiva.resources.files_import_uploading_duplicates
import com.arzhiva.resources.files_import_uploading_failed
import com.arzhiva.resources.files_import_uploading_restored
import com.arzhiva.resources.files_queued_for_download
import com.arzhiva.resources.home_backing_up_new_files
import com.arzhiva.resources.home_nothing_new_to_back_up
import com.arzhiva.resources.home_queued_files
import com.arzhiva.resources.home_switched_drive
import com.arzhiva.resources.message_moved_to_trash_count
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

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
    dispatchers: DispatcherProvider,
    private val storageSourceRepository: StorageSourceRepository? = null,
    private val spaceCleanupScheduler: SpaceCleanupScheduler? = null
) : ViewModel() {

    private val missingPermissions = MutableStateFlow(permissionChecker.missingCritical())
    private val _scanning = MutableStateFlow(false)
    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 4)
    private val _selectedFilter = MutableStateFlow(MyDataFilter.ALL)
    private val _cloudQuotas = MutableStateFlow<Map<String, CloudStorageUsage>>(emptyMap())

    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()
    val messages: SharedFlow<UiText> = _messages.asSharedFlow()
    val selectedFilter: StateFlow<MyDataFilter> = _selectedFilter.asStateFlow()

    private val dispatchersProvider = dispatchers
    private var quotaRefreshJob: Job? = null

    private val enabledSources: Flow<List<StorageSource>> =
        storageSourceRepository?.observeEnabledSources() ?: kotlinx.coroutines.flow.flowOf(emptyList())

    init {
        viewModelScope.launch(dispatchersProvider.io) {
            if (settingsRepository.preferences.first().onboardingComplete) {
                runCatching { fileRepository.reconcileActiveLocalCopies() }
            }
        }
        if (storageSourceRepository != null) {
            viewModelScope.launch {
                enabledSources
                    .map { list ->
                        list.filter { it.type != StorageProviderType.LOCAL && it.type != StorageProviderType.TELEGRAM }
                    }
                    .distinctUntilChanged()
                    .collectLatest { cloudSources ->
                        fetchCloudQuotas(cloudSources)
                    }
            }
        }
    }

    fun markSupportedDevelopment() {
        viewModelScope.launch {
            settingsRepository.update { it.copy(hasSupportedDevelopment = true) }
        }
    }

    fun refreshCloudQuotas() {
        val repo = storageSourceRepository ?: return
        quotaRefreshJob?.cancel()
        quotaRefreshJob = viewModelScope.launch {
            val cloudSources = runCatching {
                repo.observeEnabledSources().first()
                    .filter { it.type != StorageProviderType.LOCAL && it.type != StorageProviderType.TELEGRAM }
            }.getOrDefault(emptyList())
            fetchCloudQuotas(cloudSources)
        }
    }

    private suspend fun fetchCloudQuotas(cloudSources: List<StorageSource>) {
        val repo = storageSourceRepository ?: return
        if (cloudSources.isEmpty()) {
            _cloudQuotas.value = emptyMap()
            return
        }
        val fetched = coroutineScope {
            cloudSources.map { src ->
                async(dispatchersProvider.io) {
                    val space = withTimeoutOrNull(8_000L) {
                        runCatching { repo.freeAndTotalBytes(src.id) }.getOrNull()
                    }
                    space?.let { (free, total) ->
                        if (total > 0L) {
                            src.id to CloudStorageUsage(
                                usedBytes = (total - free).coerceAtLeast(0L),
                                totalBytes = total,
                                freeBytes = free.coerceAtLeast(0L)
                            )
                        } else null
                    }
                }
            }.awaitAll().filterNotNull().toMap()
        }
        _cloudQuotas.value = fetched
    }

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

    private val deviceStorageInfo: Flow<DeviceStorageInfo?> = enabledSources.map { sources ->
        val repo = storageSourceRepository ?: return@map null
        withContext(Dispatchers.IO) {
            val space = runCatching {
                repo.freeAndTotalBytes(StorageSourceRepository.LOCAL_DEVICE_SOURCE_ID)
            }.getOrNull()
                ?: return@withContext null
            val downloadsDir = sources
                .firstOrNull { it.id == StorageSourceRepository.LOCAL_DOWNLOADS_SOURCE_ID }
                ?.rootPath
                ?.takeIf { it.isNotBlank() }
                ?.let(::File)
            var dlCount = 0
            var dlBytes = 0L
            if (downloadsDir != null && downloadsDir.isDirectory) {
                downloadsDir.walkTopDown().forEach { f ->
                    if (f.isFile) {
                        dlCount++
                        dlBytes += f.length()
                    }
                }
            }
            DeviceStorageInfo(
                freeBytes = space.first,
                totalBytes = space.second,
                downloadsCount = dlCount,
                downloadsBytes = dlBytes
            )
        }
    }

    val driveCount: StateFlow<Int> = channelRepository.observeChannels()
        .map { it.size }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 1)

    val storageInsights: StateFlow<StorageInsights> = observeStorageInsights()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StorageInsights())

    val reclaimableBytes: StateFlow<Long> = fileRepository.observeReclaimableBytes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    private val _deleteConsentRequests =
        MutableSharedFlow<DeleteConsentRequest>(extraBufferCapacity = 1)
    val deleteConsentRequests: SharedFlow<DeleteConsentRequest> = _deleteConsentRequests.asSharedFlow()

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

    private val sourcesAndQuotas = combine(enabledSources, _cloudQuotas) { sources, quotas ->
        sources to quotas
    }

    val uiState: StateFlow<HomeUiState> = combine(
        combine(countsAndStorage, sourcesAndQuotas, deviceStorageInfo) { a, sq, dev -> Triple(a, sq, dev) },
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
                BackupGate.hold(prefs, network, charging),
                prefs.onboardingComplete,
                prefs.hasSupportedDevelopment
            )
        }
    ) { (countsWithStorage, sourcesWithQuotas, deviceStorage), recents, favorites, activeTransfers, misc ->
        val (sources, cloudQuotas) = sourcesWithQuotas
        val (counts, storage, lastBackupAt) = countsWithStorage
        val (syncing, session, connection, network, missing, drive) = misc
        val appLockEnabled = misc.appLockEnabled
        val showArchived = misc.showArchivedSection
        val showHidden = misc.showHiddenSection
        val configured = misc.isTelegramConfigured
        HomeUiState(
            loading = false,
            connection = connection,
            offline = network == NetworkStatus.UNAVAILABLE,
            totalFiles = if (configured) counts.total else 0,
            remoteBytes = if (configured) counts.remoteBytes else 0L,
            backedUpCount = if (configured) counts.backedUp else 0,
            pendingCount = if (configured) counts.pending else 0,
            localOnlyCount = if (configured) counts.localOnly else 0,
            failedCount = if (configured) counts.failed else 0,
            recentFiles = if (configured) recents else emptyList(),
            favoriteFolders = if (configured) favorites else emptyList(),
            activeBackup = if (configured) session else null,
            missingPermissions = if (configured && misc.autoBackupEnabled) missing else emptyList(),
            backupFoldersSelected = configured && drive?.activeBackupFolders?.isNotEmpty() == true,
            activeChannel = if (configured) drive else null,
            storage = if (configured) storage else emptyList(),
            autoBackupEnabled = misc.autoBackupEnabled,
            lastBackupAt = if (configured) lastBackupAt else null,
            appLockEnabled = appLockEnabled,
            rebuilding = configured && syncing,
            showArchivedSection = showArchived,
            showHiddenSection = showHidden,
            showRecentSection = misc.showRecentSection,
            activeTransferCount = activeTransfers,
            offlineBytes = if (configured) counts.offlineBytes else 0L,
            backupHold = if (configured && misc.autoBackupEnabled) misc.backupHold else null,
            sources = if (configured) sources else sources.filter {
                it.type != StorageProviderType.TELEGRAM
            },
            deviceStorage = deviceStorage,
            isTelegramConfigured = configured,
            hasSupportedDevelopment = misc.hasSupportedDevelopment,
            cloudQuotas = cloudQuotas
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

    fun deletePermanently(file: DriveFile) {
        viewModelScope.launch {
            val hadRemoteCopy = file.hasRemoteCopy
            val result = withContext(NonCancellable) {
                trashRepository.deleteFilesPermanently(listOf(file.id))
            }
            _messages.tryEmit(
                when {
                    result is AppResult.Failure -> result.error.toUiText()
                    hadRemoteCopy -> UiText.Plain("Deleted ${file.name} from app & Telegram")
                    else -> UiText.Plain("Deleted ${file.name}")
                }
            )
        }
    }

    fun freeUpBackedUpSpace() {
        if (!fileRepository.needsLocalCopyConsent() && spaceCleanupScheduler != null) {
            spaceCleanupScheduler.freeUpSpace()
            _messages.tryEmit(UiText.Plain("Freeing backed-up local files from this device…"))
            return
        }
        viewModelScope.launch {
            when (val result = fileRepository.freeUpSpace()) {
                is AppResult.Success -> {
                    val consent = result.value.consentRequest
                    if (consent != null) {
                        _deleteConsentRequests.tryEmit(consent)
                    } else {
                        _messages.tryEmit(
                            UiText.Plain("Freed ${result.value.deletedCount} local file(s)")
                        )
                    }
                }
                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    private val importScope = CoroutineScope(SupervisorJob() + dispatchers.io)

    private val _uploadReview = MutableStateFlow<UploadReviewUiState?>(null)
    val uploadReview: StateFlow<UploadReviewUiState?> = _uploadReview.asStateFlow()

    private val _working = MutableStateFlow<UiText?>(null)
    val working: StateFlow<UiText?> = _working.asStateFlow()

    private var pendingUploadUris: List<String>? = null
    private var pendingDeleteAfterUpload: Boolean = false
    private var preflightJob: Job? = null
    private var activeImportJob: Job? = null

    override fun onCleared() {
        super.onCleared()
        importScope.cancel()
    }

    fun requestUploadReview(uris: List<String>) {
        if (uris.isEmpty()) return
        preflightJob?.cancel()
        val destName = uiState.value.activeChannel?.displayName ?: "Telegram Cloud"
        pendingUploadUris = uris
        pendingDeleteAfterUpload = false
        _uploadReview.value = UploadReviewUiState(
            destinationName = destName,
            actionLabel = "Start Upload",
            scanning = true,
            allowDeleteAfterUpload = true,
            deleteAfterUpload = false
        )
        preflightJob = viewModelScope.launch {
            val summary = UploadPreflightScanner.scanLocalReferences(
                references = uris,
                destinationName = destName,
                fileImporter = fileImporter,
                includeHidden = false,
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
        pendingDeleteAfterUpload = deleteAfterUpload
        _uploadReview.update {
            it?.copy(
                deleteAfterUpload = deleteAfterUpload,
                actionLabel = if (deleteAfterUpload) "Move Files" else "Start Upload"
            )
        }
    }

    fun dismissUploadReview() {
        preflightJob?.cancel()
        preflightJob = null
        pendingUploadUris = null
        pendingDeleteAfterUpload = false
        _uploadReview.value = null
    }

    fun confirmPendingUpload() {
        val uris = pendingUploadUris ?: return
        val deleteAfterUpload = pendingDeleteAfterUpload
        preflightJob?.cancel()
        preflightJob = null
        pendingUploadUris = null
        pendingDeleteAfterUpload = false
        _uploadReview.value = null
        importAndUpload(uris, deleteAfterUpload = deleteAfterUpload)
    }

    fun cancelActiveImportAndCleanup() {
        activeImportJob?.cancel()
        activeImportJob = null
        _working.value = null
        viewModelScope.launch {
            val res = transferRepository.cancelAllAndCleanup()
            val detail = if (res.cancelledTransfers > 0) {
                "Upload cancelled & cleaned up (${res.cancelledTransfers} stopped)"
            } else {
                "Upload cancelled & cleaned up"
            }
            _messages.tryEmit(UiText.Plain(detail))
        }
    }

    fun importAndUpload(uris: List<String>, deleteAfterUpload: Boolean = false) {
        if (uris.isEmpty()) return
        activeImportJob?.cancel()
        activeImportJob = importScope.launch {
            val sources = uris.flatMap { uri ->
                currentCoroutineContext().ensureActive()
                fileImporter.expand(uri)
            }
            val showBlocking = sources.size >= 15
            if (showBlocking) {
                _working.value = UiText.Plain("Preparing ${sources.size} files for upload…")
            } else {
                _messages.tryEmit(UiText.Resource(Res.string.files_import_preparing))
            }
            var imported = 0
            var restored = 0
            var duplicates = 0
            var failed = 0
            try {
                for ((index, source) in sources.withIndex()) {
                    currentCoroutineContext().ensureActive()
                    if (showBlocking && index > 0 && index % 50 == 0) {
                        _working.value = UiText.Plain("Preparing $index / ${sources.size} files…")
                    }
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
                        if (deleteAfterUpload && existing.hasRemoteCopy && existing.localPath != null) {
                            when (val del = fileRepository.deleteLocalCopy(listOf(existing.id))) {
                                is AppResult.Success -> del.value.consentRequest?.let {
                                    _deleteConsentRequests.tryEmit(it)
                                }
                                is AppResult.Failure -> Unit
                            }
                        }
                        continue
                    }
                    when (val result = fileRepository.importLocalFile(file.path, destination, file.name)) {
                        is AppResult.Success -> if (result.value.hasRemoteCopy) {
                            restored++
                            if (deleteAfterUpload && result.value.localPath != null) {
                                when (val del = fileRepository.deleteLocalCopy(listOf(result.value.id))) {
                                    is AppResult.Success -> del.value.consentRequest?.let {
                                        _deleteConsentRequests.tryEmit(it)
                                    }
                                    is AppResult.Failure -> Unit
                                }
                            }
                        } else {
                            if (deleteAfterUpload) {
                                transferRepository.enqueueMoveUpload(result.value.id)
                            } else {
                                transferRepository.enqueueUpload(result.value.id)
                            }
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
            } finally {
                if (showBlocking) _working.value = null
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
                is AppResult.Success -> _messages.tryEmit(UiText.Plain("Connected ${source.displayName}"))
                is AppResult.Failure -> _messages.tryEmit(res.error.toUiText())
            }
        }
    }

    private companion object {
        const val COUNTS_DEBOUNCE_MS = 300L
        val firstConnectClaimed = AtomicBoolean(false)
    }
}
