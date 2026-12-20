package com.arzhiva.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.dispatchers.DispatcherProvider
import com.arzhiva.core.files.DeleteConsentRequest
import com.arzhiva.core.files.SpaceCleanupScheduler
import com.arzhiva.core.logging.DebugLogRecorder
import com.arzhiva.presentation.permissions.PermissionChecker
import com.arzhiva.core.telegram.TelegramUser
import com.arzhiva.core.transfer.MaintenanceScheduler
import com.arzhiva.core.transfer.TransferScheduler
import com.arzhiva.core.update.UpdateCheckResult
import com.arzhiva.core.update.UpdateChecker
import com.arzhiva.domain.model.BackupTrigger
import com.arzhiva.domain.model.UserPreferences
import com.arzhiva.domain.sync.SyncConflictPolicy
import com.arzhiva.domain.repository.BackupRepository
import com.arzhiva.domain.repository.CacheRepository
import com.arzhiva.domain.repository.ChannelRepository
import com.arzhiva.domain.repository.EncryptionStatus
import com.arzhiva.domain.repository.FileRepository
import com.arzhiva.domain.repository.KeyBackupRepository
import com.arzhiva.domain.repository.LocalDataWiper
import com.arzhiva.domain.repository.LockedRemoteFile
import com.arzhiva.domain.repository.SettingsRepository
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.repository.SyncRepository
import com.arzhiva.domain.repository.TelegramAuthRepository
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.presentation.common.UiText
import com.arzhiva.presentation.common.toUiText
import com.arzhiva.presentation.files.ShareRequest
import com.arzhiva.resources.Res
import com.arzhiva.resources.about_no_update
import com.arzhiva.resources.files_removed_local_copies
import com.arzhiva.resources.message_backing_up_new_folder
import com.arzhiva.resources.message_cache_cleared
import com.arzhiva.resources.message_key_backup_saved
import com.arzhiva.resources.message_key_restored
import com.arzhiva.resources.message_rebuild_done
import com.arzhiva.resources.message_thumbnails_cleared
import com.arzhiva.resources.message_wrong_passphrase
import com.arzhiva.resources.rebuild_locked_files
import com.arzhiva.resources.settings_debug_log_empty
import com.arzhiva.resources.settings_free_up_none
import com.arzhiva.resources.settings_free_up_space_started
import com.arzhiva.resources.settings_nothing_to_remove
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val telegramAuthRepository: TelegramAuthRepository,
    private val cacheRepository: CacheRepository,
    private val fileRepository: FileRepository,
    private val keyBackupRepository: KeyBackupRepository,
    private val syncRepository: SyncRepository,
    private val localDataWiper: LocalDataWiper,
    private val channelRepository: ChannelRepository,
    private val backupRepository: BackupRepository,
    private val maintenanceScheduler: MaintenanceScheduler,
    private val transferScheduler: TransferScheduler,
    val permissionChecker: PermissionChecker,
    private val updateChecker: UpdateChecker,
    private val debugLogRecorder: DebugLogRecorder,
    private val spaceCleanupScheduler: SpaceCleanupScheduler,
    private val dispatchers: DispatcherProvider,
    private val storageSourceRepository: StorageSourceRepository
) : ViewModel() {

    private val user = MutableStateFlow<TelegramUser?>(null)

    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val updateState: StateFlow<UpdateState> = _updateState.asStateFlow()

    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val _shareRequests = MutableSharedFlow<ShareRequest>(extraBufferCapacity = 1)
    val shareRequests = _shareRequests.asSharedFlow()

    private val _keyBackupWorking = MutableStateFlow(false)
    val keyBackupWorking: StateFlow<Boolean> = _keyBackupWorking.asStateFlow()

    private val remoteCloudCount = storageSourceRepository.observeSources()
        .map { sources ->
            sources.count {
                it.isEnabled &&
                    it.type != StorageProviderType.LOCAL &&
                    it.type != StorageProviderType.TELEGRAM
            }
        }
        .distinctUntilChanged()

    val uiState: StateFlow<SettingsUiState> = combine(
        combine(
            settingsRepository.preferences,
            user,
            telegramAuthRepository.connectionState,
            remoteCloudCount
        ) { prefs, currentUser, connection, extraClouds ->
            Quad(prefs, currentUser, connection, extraClouds)
        },
        cacheRepository.observeStats(),
        syncRepository.syncing
    ) { (prefs, currentUser, connection, extraClouds), cacheStats, syncing ->
        SettingsUiState(
            preferences = prefs,
            user = currentUser,
            connection = connection,
            connectedCloudCount = extraClouds + (if (prefs.onboardingComplete) 1 else 0),
            cacheStats = cacheStats,
            envCredentialsAvailable = telegramAuthRepository.hasEnvCredentials(),
            syncing = syncing,
            loading = false
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    private data class Quad(
        val prefs: UserPreferences,
        val user: TelegramUser?,
        val connection: com.arzhiva.core.telegram.TelegramConnectionState,
        val extraClouds: Int
    )

    init {
        viewModelScope.launch {
            cacheRepository.refreshStats()
            when (val result = telegramAuthRepository.getCurrentUser()) {
                is AppResult.Success -> user.value = result.value
                is AppResult.Failure -> Unit
            }
        }
    }

    fun update(transform: (UserPreferences) -> UserPreferences) {
        viewModelScope.launch {
            val previous = settingsRepository.preferences.first()
            settingsRepository.update(transform)
            val current = settingsRepository.preferences.first()
            if (current.linkPreviews != previous.linkPreviews) {
                cacheRepository.clearLinkThumbnails()
            }
            if (current.allowMeteredTransfers != previous.allowMeteredTransfers ||
                current.backupChargingOnly != previous.backupChargingOnly ||
                current.backupWifiOnly != previous.backupWifiOnly
            ) {
                transferScheduler.rekick(current.allowMeteredTransfers)
            }
            if (current.updateCheckEnabled != previous.updateCheckEnabled) {
                maintenanceScheduler.scheduleUpdateCheck(current.updateCheckEnabled)
            }
            backupRepository.syncActiveSessionWithSelection()
            rescheduleWork()
        }
    }

    private suspend fun scanForNewBackupWork() {
        when (val result = backupRepository.startBackup(BackupTrigger.MANUAL)) {
            is AppResult.Success -> result.value?.let {
                _messages.tryEmit(UiText.Resource(Res.string.message_backing_up_new_folder))
            }

            is AppResult.Failure -> Unit
        }
    }

    private suspend fun rescheduleWork() {
        val prefs = settingsRepository.preferences.first()
        maintenanceScheduler.scheduleAll(
            backupEnabled = prefs.autoBackupEnabled && prefs.backupIntervalHours > 0,
            backupIntervalHours = prefs.backupIntervalHours,
            wifiOnly = prefs.backupWifiOnly,
            chargingOnly = prefs.backupChargingOnly,
            instantBackup = prefs.instantBackupEnabled,
            updateChecks = prefs.updateCheckEnabled
        )
    }

    private val activeDrive = settingsRepository.preferences
        .map { it.storageChatId }
        .distinctUntilChanged()
        .flatMapLatest { chatId ->
            channelRepository.observeChannels().map { channels ->
                channels.firstOrNull { it.chatId == chatId }
            }
        }

    val backupFolders: StateFlow<Set<String>> = activeDrive
        .map { it?.backupFolders.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val pausedBackupFolders: StateFlow<Set<String>> = activeDrive
        .map { it?.pausedBackupFolders.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    fun addBackupFolder(path: String) {
        editBackupFolders { it + path }
    }

    fun removeBackupFolder(path: String) {
        editBackupFolders { it - path }
    }

    fun setBackupFolderPaused(path: String, paused: Boolean) {
        viewModelScope.launch {
            val chatId = settingsRepository.preferences.first().storageChatId ?: return@launch
            channelRepository.setBackupFolderPaused(chatId, path, paused)
            backupRepository.syncActiveSessionWithSelection()
            rescheduleWork()
            if (!paused) scanForNewBackupWork()
        }
    }

    private fun editBackupFolders(transform: (Set<String>) -> Set<String>) {
        viewModelScope.launch {
            val chatId = settingsRepository.preferences.first().storageChatId ?: return@launch
            val before = channelRepository.backupFolders(chatId)
            val after = transform(before)
            if (after == before) return@launch
            channelRepository.setBackupFolders(chatId, after)
            backupRepository.syncActiveSessionWithSelection()
            rescheduleWork()
            if ((after - before).isNotEmpty()) scanForNewBackupWork()
        }
    }

    fun notify(message: UiText) {
        _messages.tryEmit(message)
    }

    /**
     * Turns encryption on only after the key backup is saved, so nothing is sealed with an
     * unrecoverable key.
     */
    fun backUpEncryptionKey(passphrase: String, hint: String, enableEncryption: Boolean) {
        _keyBackupWorking.value = true
        viewModelScope.launch {
            val result = keyBackupRepository.createBackup(
                passphrase.toCharArray(),
                hint.takeIf { it.isNotBlank() }
            )
            _keyBackupWorking.value = false
            when (result) {
                is AppResult.Success -> {
                    settingsRepository.update {
                        it.copy(
                            keyBackupCreated = true,
                            encryptFiles = if (enableEncryption) true else it.encryptFiles
                        )
                    }
                    _messages.tryEmit(UiText.Resource(Res.string.message_key_backup_saved))
                    refreshEncryptionStatus()
                }

                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    /** Only callable once a key backup exists. */
    fun enableEncryption() {
        update { it.copy(encryptFiles = true) }
    }

    fun disableEncryption() {
        update { it.copy(encryptFiles = false) }
    }

    fun setSyncConflictPolicy(policy: SyncConflictPolicy) {
        update { it.copy(syncConflictPolicy = policy) }
    }

    private val _keyHint = MutableStateFlow<KeyHint>(KeyHint.Unknown)
    val keyHint: StateFlow<KeyHint> = _keyHint.asStateFlow()

    private val _encryptionStatus = MutableStateFlow<EncryptionStatus?>(null)
    val encryptionStatus: StateFlow<EncryptionStatus?> = _encryptionStatus.asStateFlow()

    private val _encryptionStatusLoading = MutableStateFlow(false)
    val encryptionStatusLoading: StateFlow<Boolean> = _encryptionStatusLoading.asStateFlow()

    private val _lockedFiles = MutableStateFlow<List<LockedRemoteFile>>(emptyList())
    val lockedFiles: StateFlow<List<LockedRemoteFile>> = _lockedFiles.asStateFlow()

    private val _lockedFilesLoading = MutableStateFlow(false)
    val lockedFilesLoading: StateFlow<Boolean> = _lockedFilesLoading.asStateFlow()

    val activeDriveLockedCount: StateFlow<Int> = combine(
        settingsRepository.preferences.map { it.storageChatId }.distinctUntilChanged(),
        syncRepository.lockedFileCounts,
        _encryptionStatus
    ) { chatId, counts, status ->
        status?.lockedFileCount ?: (chatId?.let { counts[it] } ?: 0)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun refreshEncryptionStatus() {
        viewModelScope.launch {
            _encryptionStatusLoading.value = true
            when (val result = keyBackupRepository.getEncryptionStatus()) {
                is AppResult.Success -> _encryptionStatus.value = result.value
                is AppResult.Failure -> Unit
            }
            _encryptionStatusLoading.value = false
        }
    }

    fun loadLockedFiles() {
        viewModelScope.launch {
            _lockedFilesLoading.value = true
            when (val result = keyBackupRepository.listLockedFiles()) {
                is AppResult.Success -> _lockedFiles.value = result.value
                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
            _lockedFilesLoading.value = false
        }
    }

    fun deleteLockedFile(messageId: Long) {
        viewModelScope.launch {
            _keyBackupWorking.value = true
            val result = keyBackupRepository.deleteLockedFiles(listOf(messageId))
            _keyBackupWorking.value = false
            when (result) {
                is AppResult.Success -> {
                    _lockedFiles.value = _lockedFiles.value.filterNot { it.messageId == messageId }
                    _messages.tryEmit(UiText.Plain("Deleted locked encrypted file from Telegram."))
                    syncRepository.fullResync()
                    refreshEncryptionStatus()
                }

                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    fun deleteAllLockedFiles() {
        viewModelScope.launch {
            _keyBackupWorking.value = true
            val result = keyBackupRepository.deleteAllLockedFiles()
            _keyBackupWorking.value = false
            when (result) {
                is AppResult.Success -> {
                    _lockedFiles.value = emptyList()
                    val count = result.value
                    _messages.tryEmit(
                        UiText.Plain(
                            if (count == 0) "No locked encrypted files found on this drive."
                            else if (count == 1) "Deleted 1 locked encrypted file from Telegram."
                            else "Deleted $count locked encrypted files from Telegram."
                        )
                    )
                    syncRepository.fullResync()
                    refreshEncryptionStatus()
                }

                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    fun deleteCloudKeyBackup() {
        viewModelScope.launch {
            _keyBackupWorking.value = true
            val result = keyBackupRepository.deleteKeyBackup()
            _keyBackupWorking.value = false
            when (result) {
                is AppResult.Success -> {
                    settingsRepository.update { it.copy(keyBackupCreated = false) }
                    _keyHint.value = KeyHint.Unknown
                    _messages.tryEmit(
                        UiText.Plain(
                            if (result.value) "Deleted cloud key backup from Telegram."
                            else "No cloud key backup was found on this drive."
                        )
                    )
                    refreshEncryptionStatus()
                }

                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    fun resetEncryptionKey(
        newPassphrase: String?,
        hint: String,
        deleteLockedFiles: Boolean
    ) {
        viewModelScope.launch {
            _keyBackupWorking.value = true
            val result = keyBackupRepository.resetEncryptionKey(
                newPassphrase = newPassphrase?.toCharArray(),
                hint = hint.takeIf { it.isNotBlank() },
                deleteLockedFiles = deleteLockedFiles
            )
            _keyBackupWorking.value = false
            when (result) {
                is AppResult.Success -> {
                    val hasNewKey = newPassphrase != null
                    settingsRepository.update {
                        it.copy(
                            keyBackupCreated = hasNewKey,
                            encryptFiles = hasNewKey
                        )
                    }
                    _keyHint.value = KeyHint.Unknown
                    if (deleteLockedFiles) {
                        _lockedFiles.value = emptyList()
                    }
                    _messages.tryEmit(
                        UiText.Plain(
                            if (hasNewKey) "Encryption key replaced and new backup saved."
                            else "Encryption key and cloud backup cleared."
                        )
                    )
                    syncRepository.fullResync()
                    refreshEncryptionStatus()
                }

                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    fun loadKeyHint() {
        _keyHint.value = KeyHint.Loading
        viewModelScope.launch {
            _keyHint.value = when (val result = keyBackupRepository.backupHint()) {
                is AppResult.Success -> KeyHint.Loaded(result.value)
                is AppResult.Failure -> KeyHint.Missing
            }
        }
    }

    fun restoreEncryptionKey(passphrase: String) {
        _keyBackupWorking.value = true
        viewModelScope.launch {
            val result = keyBackupRepository.restore(passphrase.toCharArray())
            _keyBackupWorking.value = false
            when (result) {
                is AppResult.Success -> {
                    if (result.value) {
                        settingsRepository.update { it.copy(keyBackupCreated = true) }
                        _messages.tryEmit(UiText.Resource(Res.string.message_key_restored))
                        syncRepository.fullResync()
                        refreshEncryptionStatus()
                    } else {
                        _messages.tryEmit(UiText.Resource(Res.string.message_wrong_passphrase))
                    }
                }

                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    val reclaimableBytes: StateFlow<Long> = fileRepository.observeReclaimableBytes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    private val _deleteConsentRequests = MutableSharedFlow<DeleteConsentRequest>(extraBufferCapacity = 1)
    val deleteConsentRequests = _deleteConsentRequests.asSharedFlow()

    val indexedSoFar: StateFlow<Int> = syncRepository.indexedSoFar
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun reportNothingToFree() {
        _messages.tryEmit(UiText.Resource(Res.string.settings_free_up_none))
    }

    fun freeUpSpace() {
        if (!fileRepository.needsLocalCopyConsent()) {
            spaceCleanupScheduler.freeUpSpace()
            _messages.tryEmit(UiText.Resource(Res.string.settings_free_up_space_started))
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
                            if (result.value.deletedCount == 0) {
                                UiText.Resource(Res.string.settings_nothing_to_remove)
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

    fun clearCache() {
        viewModelScope.launch {
            cacheRepository.clearAll()
            _messages.tryEmit(UiText.Resource(Res.string.message_cache_cleared))
        }
    }

    fun clearThumbnails() {
        viewModelScope.launch {
            cacheRepository.clearThumbnails()
            _messages.tryEmit(UiText.Resource(Res.string.message_thumbnails_cleared))
        }
    }

    fun checkForUpdates() {
        if (_updateState.value is UpdateState.Checking) return
        viewModelScope.launch {
            _updateState.value = UpdateState.Checking
            when (val result = updateChecker.checkForUpdate()) {
                is UpdateCheckResult.UpdateAvailable -> {
                    settingsRepository.update {
                        it.copy(
                            notifiedUpdateVersion = result.release.version,
                            lastUpdateCheckAt = System.currentTimeMillis()
                        )
                    }
                    _updateState.value = UpdateState.Available(result.release)
                }

                is UpdateCheckResult.UpToDate -> {
                    settingsRepository.update {
                        it.copy(
                            notifiedUpdateVersion = "",
                            lastUpdateCheckAt = System.currentTimeMillis()
                        )
                    }
                    _updateState.value = UpdateState.UpToDate(result.latestVersion, result.source)
                    _messages.tryEmit(UiText.Resource(Res.string.about_no_update))
                }

                is UpdateCheckResult.CheckFailed -> {
                    _updateState.value = UpdateState.Failed(result.reason)
                }
            }
        }
    }

    fun dismissUpdate() {
        val current = _updateState.value
        if (current !is UpdateState.Available) {
            _updateState.value = UpdateState.Idle
        }
    }

    fun shareDebugLog() {
        viewModelScope.launch {
            val log = withContext(dispatchers.io) { debugLogRecorder.export() }
            if (log == null) {
                _messages.tryEmit(UiText.Resource(Res.string.settings_debug_log_empty))
            } else {
                _shareRequests.tryEmit(ShareRequest(listOf(log.absolutePath), "text/plain"))
            }
        }
    }

    fun resync() {
        viewModelScope.launch {
            when (val result = syncRepository.fullResync()) {
                is AppResult.Success -> _messages.tryEmit(
                    if (result.value.lockedFiles > 0) {
                        UiText.PluralResource(Res.plurals.rebuild_locked_files, result.value.lockedFiles,
                            result.value.lockedFiles
                        )
                    } else {
                        UiText.Resource(Res.string.message_rebuild_done,
                            result.value.inserted,
                            result.value.updated,
                            result.value.detachedFromRemote
                        )
                    }
                )

                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    fun logout(onLoggedOut: () -> Unit) {
        viewModelScope.launch {
            when (val result = telegramAuthRepository.logout()) {
                is AppResult.Success -> {
                    withContext(NonCancellable) {
                        localDataWiper.wipe()
                        settingsRepository.clearTelegramCredentials()
                        settingsRepository.update {
                            it.copy(
                                onboardingComplete = false,
                                storageChatId = null,
                                backupFolders = emptySet()
                            )
                        }
                    }
                    onLoggedOut()
                }

                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }
}
