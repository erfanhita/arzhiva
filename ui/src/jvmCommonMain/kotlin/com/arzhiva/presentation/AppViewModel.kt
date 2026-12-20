package com.arzhiva.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.network.NetworkMonitor
import com.arzhiva.core.security.AppLockManager
import com.arzhiva.core.telegram.ConnectionHealth
import com.arzhiva.core.telegram.TelegramAuthState
import com.arzhiva.core.telegram.TelegramConnectionState
import com.arzhiva.core.telegram.observeConnectionHealth
import com.arzhiva.core.transfer.DamagedUploads
import com.arzhiva.core.update.AnnouncementChecker
import com.arzhiva.core.update.AppAnnouncement
import com.arzhiva.core.update.AppRelease
import com.arzhiva.core.update.UpdateChecker
import com.arzhiva.domain.model.AppLanguage
import java.util.Locale
import com.arzhiva.domain.localsend.LocalSendIncomingRequest
import com.arzhiva.domain.localsend.LocalSendRepository
import com.arzhiva.domain.model.BackupTrigger
import com.arzhiva.domain.model.LayoutDensity
import com.arzhiva.domain.repository.BackupRepository
import com.arzhiva.domain.repository.ChannelRepository
import com.arzhiva.domain.repository.LocalDataWiper
import com.arzhiva.domain.repository.SettingsRepository
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.repository.SyncRepository
import com.arzhiva.domain.repository.TelegramAuthRepository
import com.arzhiva.domain.repository.TransferRepository
import com.arzhiva.presentation.permissions.AppPermission
import com.arzhiva.presentation.permissions.PermissionChecker
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppViewModel(
    private val settingsRepository: SettingsRepository,
    private val telegramAuthRepository: TelegramAuthRepository,
    private val syncRepository: SyncRepository,
    private val backupRepository: BackupRepository,
    private val channelRepository: ChannelRepository,
    private val appLockManager: AppLockManager,
    private val localDataWiper: LocalDataWiper,
    private val updateChecker: UpdateChecker,
    private val damagedUploads: DamagedUploads,
    private val transferRepository: TransferRepository,
    private val networkMonitor: NetworkMonitor,
    private val storageSourceRepository: StorageSourceRepository,
    private val localSendRepository: LocalSendRepository? = null,
    private val permissionChecker: PermissionChecker? = null,
    private val announcementChecker: AnnouncementChecker? = null
) : ViewModel() {

    val damagedUploadNames: StateFlow<List<String>> = damagedUploads.pending

    private val _sessionBroken = MutableStateFlow(false)
    val sessionBroken: StateFlow<Boolean> = _sessionBroken.asStateFlow()

    private val _sessionRevoked = MutableStateFlow(false)
    val sessionRevoked: StateFlow<Boolean> = _sessionRevoked.asStateFlow()

    private val _driveMissing = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val driveMissing = _driveMissing.asSharedFlow()

    private val _openSignIn = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val openSignIn = _openSignIn.asSharedFlow()

    private val _pendingUpdate = MutableStateFlow<AppRelease?>(null)
    val pendingUpdate: StateFlow<AppRelease?> = _pendingUpdate.asStateFlow()

    private val _pendingAnnouncement = MutableStateFlow<AppAnnouncement?>(null)
    val pendingAnnouncement: StateFlow<AppAnnouncement?> = _pendingAnnouncement.asStateFlow()

    val incomingNearbyRequests: StateFlow<List<LocalSendIncomingRequest>> =
        localSendRepository?.state
            ?.map { it.incomingRequests }
            ?.distinctUntilChanged()
            ?.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
            ?: MutableStateFlow(emptyList())

    fun respondToIncomingNearby(sessionId: String, accept: Boolean) {
        viewModelScope.launch {
            localSendRepository?.respondToIncoming(sessionId, accept)
        }
    }

    @Volatile
    private var driveReady = false
    @Volatile
    private var autoStartedNearby = false
    private var following: Job? = null

    private val connectionRetries = MutableStateFlow(0)

    private val connectionHealth: StateFlow<ConnectionHealth> = observeConnectionHealth(
        connectionState = telegramAuthRepository.connectionState,
        networkStatus = networkMonitor.status,
        retrySignals = connectionRetries
    ).stateIn(viewModelScope, SharingStarted.Eagerly, ConnectionHealth.CONNECTING)

    private val telegramConfigured = MutableStateFlow(false)

    val uiState: StateFlow<AppUiState> = combine(
        settingsRepository.preferences,
        appLockManager.locked,
        telegramAuthRepository.authState,
        combine(
            telegramAuthRepository.connectionState,
            connectionHealth,
            telegramConfigured
        ) { connection, health, configured -> Triple(connection, health, configured) },
        combine(
            transferRepository.observeActiveCount(),
            channelRepository.observeChannels(),
            storageSourceRepository.observeEnabledSources()
        ) { activeTransfers, channels, sources ->
            Triple(
                activeTransfers,
                channels.firstOrNull { it.isActive }?.displayName,
                sources
            )
        }
    ) { prefs, locked, auth, (connection, health, configured), (activeTransfers, activeDriveName, sources) ->
        val defaultSourceName = sources.firstOrNull { it.isDefault }?.displayName
            ?: sources.firstOrNull()?.displayName
        AppUiState(
            loading = false,
            onboardingComplete = prefs.onboardingComplete,
            theme = prefs.theme,
            language = prefs.language,
            dynamicColor = prefs.dynamicColor,
            compactLayout = prefs.layoutDensity == LayoutDensity.COMPACT,
            locked = locked,
            authState = auth,
            connectionState = connection,
            connectionHealth = health,
            activeTransferCount = activeTransfers,
            activeDriveName = activeDriveName,
            isTelegramConfigured = prefs.onboardingComplete || auth == TelegramAuthState.Ready,
            activeSourceName = activeDriveName ?: defaultSourceName ?: "This Device",
            sourceCount = sources.size.coerceAtLeast(1)
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AppUiState())

    init {
        viewModelScope.launch {
            appLockManager.onAppStarted()
            storageSourceRepository.ensureLocalSource()
            storageSourceRepository.ensureDownloadsSource()
            transferRepository.recoverOrphanedTransfers()
            backupRepository.refreshActiveSession()
            val prefs = settingsRepository.preferences.first()
            val hasStored = settingsRepository.hasStoredTelegramCredentials()
            val shouldAutoStartTelegram = prefs.onboardingComplete &&
                (hasStored || telegramAuthRepository.hasEnvCredentials())
            telegramConfigured.value = shouldAutoStartTelegram
            if (shouldAutoStartTelegram) {
                val started = telegramAuthRepository.startFromStoredCredentials()
                if (started is AppResult.Failure) _sessionBroken.value = true
            }
        }
        checkForUpdate()
        checkForAnnouncements()
        telegramAuthRepository.sessionRevoked
            .onEach {
                if (uiState.value.onboardingComplete && telegramConfigured.value) {
                    _sessionRevoked.value = true
                }
            }
            .launchIn(viewModelScope)
        combine(telegramAuthRepository.authState, uiState) { auth, ui ->
            !ui.loading && ui.onboardingComplete && telegramConfigured.value && auth == TelegramAuthState.WaitingForPhoneNumber
        }
            .filter { it }
            .onEach { _sessionRevoked.value = true }
            .launchIn(viewModelScope)
        uiState.map { !it.loading && !it.onboardingComplete }
            .distinctUntilChanged()
            .filter { it }
            .onEach {
                telegramConfigured.value = false
                _sessionBroken.value = false
                _sessionRevoked.value = false
            }
            .launchIn(viewModelScope)
        combine(
            telegramAuthRepository.authState.map { it == TelegramAuthState.Ready },
            uiState.map { it.onboardingComplete }
        ) { ready, onboarded -> ready && onboarded }
            .distinctUntilChanged()
            .onEach { ready ->
                if (!ready) {
                    driveReady = false
                    stopFollowing()
                }
            }
            .filter { it }
            .onEach {
                telegramConfigured.value = true
                _sessionBroken.value = false
                _sessionRevoked.value = false
                channelRepository.refreshKnown()
                if (channelRepository.activeDriveMissing()) {
                    _driveMissing.tryEmit(Unit)
                    return@onEach
                }
                driveReady = true
                syncRepository.syncOnStart()
                catchUpBackup()
                viewModelScope.launch { syncRepository.catchUpWithRemote() }
                startFollowing()
            }
            .launchIn(viewModelScope)

        var previousHealth: ConnectionHealth? = null
        connectionHealth
            .onEach { current ->
                if (current == ConnectionHealth.CONNECTED) {
                    connectionRetries.value = 0
                    val recovered = previousHealth in setOf(
                        ConnectionHealth.UNREACHABLE,
                        ConnectionHealth.OFFLINE,
                        ConnectionHealth.RECONNECTING
                    )
                    if (recovered && driveReady) {
                        viewModelScope.launch {
                            syncRepository.catchUpWithRemote()
                            transferRepository.recoverOrphanedTransfers()
                        }
                    }
                }
                previousHealth = current
            }
            .launchIn(viewModelScope)
    }

    fun retryConnection() {
        connectionRetries.value += 1
        viewModelScope.launch {
            telegramAuthRepository.reconnect()
            if (driveReady && telegramAuthRepository.connectionState.value == TelegramConnectionState.READY) {
                syncRepository.catchUpWithRemote()
                transferRepository.recoverOrphanedTransfers()
            }
        }
    }

    /** Folders live with the active drive, so the check has to ask the channel. */
    private suspend fun catchUpBackup() {
        val chatId = settingsRepository.preferences.first().storageChatId ?: return
        if (channelRepository.activeBackupFolders(chatId).isEmpty()) return
        backupRepository.startBackup(BackupTrigger.SCHEDULED)
    }

    fun onAppStopped() {
        appLockManager.onAppStopped()
        stopFollowing()
    }

    fun onAppStarted() {
        viewModelScope.launch { appLockManager.onAppStarted() }
        if (!autoStartedNearby &&
            permissionChecker?.isGranted(AppPermission.LOCAL_NETWORK) == true
        ) {
            autoStartedNearby = true
            localSendRepository?.let { repo ->
                if (!repo.state.value.receivingEnabled) {
                    viewModelScope.launch { repo.startReceiving() }
                }
            }
        }
        if (driveReady) {
            viewModelScope.launch { syncRepository.catchUpWithRemote() }
            startFollowing()
        }
    }

    private fun startFollowing() {
        if (following?.isActive == true) return
        following = viewModelScope.launch { syncRepository.followRemoteChanges() }
    }

    private fun stopFollowing() {
        following?.cancel()
        following = null
    }

    /**
     * Runs at most once a day whatever the notification setting says;
     * [force] is for the notification tap, which asks for the answer now.
     */
    fun checkForUpdate(force: Boolean = false) {
        viewModelScope.launch {
            val prefs = settingsRepository.preferences.first()
            if (!prefs.onboardingComplete) return@launch
            val elapsed = System.currentTimeMillis() - prefs.lastUpdateCheckAt
            if (!force && elapsed < UPDATE_CHECK_INTERVAL_MS) return@launch

            settingsRepository.update { it.copy(lastUpdateCheckAt = System.currentTimeMillis()) }
            val release = updateChecker.newerRelease()
            if (!force && release?.version == prefs.skippedUpdateVersion) return@launch
            _pendingUpdate.value = release
        }
    }

    fun resetSession(openSignIn: Boolean = true) {
        viewModelScope.launch {
            withContext(NonCancellable) {
                telegramAuthRepository.logout()
                localDataWiper.wipe()
                settingsRepository.clearTelegramCredentials()
                settingsRepository.update {
                    it.copy(
                        onboardingComplete = false,
                        storageChatId = null,
                        backupFolders = emptySet()
                    )
                }
                storageSourceRepository.ensureLocalSource()
            }
            telegramConfigured.value = false
            _sessionBroken.value = false
            _sessionRevoked.value = false
            if (openSignIn) {
                _openSignIn.tryEmit(Unit)
            }
        }
    }

    fun checkForAnnouncements(force: Boolean = false) {
        val checker = announcementChecker ?: return
        viewModelScope.launch {
            val prefs = settingsRepository.preferences.first()
            val elapsed = System.currentTimeMillis() - prefs.lastAnnouncementCheckAt
            if (!force && elapsed < ANNOUNCEMENT_CHECK_INTERVAL_MS) return@launch

            val lang = when (prefs.language) {
                AppLanguage.PERSIAN -> "fa"
                AppLanguage.ENGLISH -> "en"
                else -> Locale.getDefault().language.ifBlank { "en" }
            }
            val announcement = checker.nextActiveAnnouncement(
                languageCode = lang,
                dismissedIds = prefs.dismissedAnnouncementIds
            )
            settingsRepository.update { it.copy(lastAnnouncementCheckAt = System.currentTimeMillis()) }
            _pendingAnnouncement.value = announcement
        }
    }

    fun dismissAnnouncement(id: String) {
        _pendingAnnouncement.value = null
        if (id.isBlank()) return
        viewModelScope.launch {
            settingsRepository.update {
                it.copy(dismissedAnnouncementIds = it.dismissedAnnouncementIds + id)
            }
        }
    }

    fun dismissUpdate() {
        _pendingUpdate.value = null
    }

    fun dismissDamagedUploads() = damagedUploads.dismiss()

    fun unlock() = appLockManager.unlock()

    private companion object {
        const val UPDATE_CHECK_INTERVAL_MS = 24L * 60 * 60 * 1000
        const val ANNOUNCEMENT_CHECK_INTERVAL_MS = 6L * 60 * 60 * 1000
    }
}
