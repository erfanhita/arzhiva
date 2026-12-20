package com.arzhiva.presentation.channels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import com.arzhiva.domain.insights.StorageInsights
import com.arzhiva.domain.model.DriveChannel
import com.arzhiva.domain.repository.ChannelRepository
import com.arzhiva.domain.repository.SettingsRepository
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource
import com.arzhiva.domain.usecase.ObserveStorageInsightsUseCase
import com.arzhiva.domain.webdav.LocalWebDavController
import com.arzhiva.domain.webdav.LocalWebDavState
import com.arzhiva.presentation.common.CloudStorageUsage
import com.arzhiva.presentation.common.UiText
import com.arzhiva.presentation.common.toUiText
import com.arzhiva.resources.Res
import com.arzhiva.resources.app_drive_recreated
import com.arzhiva.resources.ch_removing_source
import com.arzhiva.resources.ch_renaming_source
import com.arzhiva.resources.ch_repo_unavailable
import com.arzhiva.resources.ch_saving_source
import com.arzhiva.resources.ch_source_connected
import com.arzhiva.resources.ch_updating_default_source
import com.arzhiva.resources.channels_creating_drive
import com.arzhiva.resources.channels_deleting
import com.arzhiva.resources.channels_looking_for_drives
import com.arzhiva.resources.channels_opening_drive
import com.arzhiva.resources.channels_removed_missing
import com.arzhiva.resources.channels_renaming
import com.arzhiva.resources.channels_updating_picture
import com.arzhiva.resources.message_created_drive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class ChannelsViewModel(
    private val channelRepository: ChannelRepository,
    observeStorageInsights: ObserveStorageInsightsUseCase,
    private val localWebDavController: LocalWebDavController,
    private val storageSourceRepository: StorageSourceRepository? = null,
    private val settingsRepository: SettingsRepository? = null
) : ViewModel() {

    val webDavState: StateFlow<LocalWebDavState> = localWebDavController.state

    val storageInsights: StateFlow<StorageInsights> = observeStorageInsights()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StorageInsights())

    val channels: StateFlow<List<DriveChannel>> = channelRepository.observeChannels()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val sources: StateFlow<List<StorageSource>> =
        (storageSourceRepository?.observeSources() ?: flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val isTelegramConfigured: StateFlow<Boolean> =
        (settingsRepository?.preferences?.map { it.onboardingComplete } ?: flowOf(true))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), settingsRepository == null)

    private val _cloudQuotas = MutableStateFlow<Map<String, CloudStorageUsage>>(emptyMap())
    val cloudQuotas: StateFlow<Map<String, CloudStorageUsage>> = _cloudQuotas.asStateFlow()

    private val _working = MutableStateFlow<UiText?>(null)
    val working: StateFlow<UiText?> = _working.asStateFlow()

    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    private var quotaRefreshJob: Job? = null

    init {
        viewModelScope.launch {
            storageSourceRepository?.ensureLocalSource()
        }
        if (storageSourceRepository != null) {
            viewModelScope.launch {
                sources
                    .map { list ->
                        list.filter { it.type != StorageProviderType.LOCAL && it.type != StorageProviderType.TELEGRAM }
                    }
                    .distinctUntilChanged()
                    .collectLatest { cloudSources ->
                        fetchCloudQuotas(cloudSources)
                    }
            }
        }
        viewModelScope.launch {
            val tgReady = settingsRepository?.preferences?.first()?.onboardingComplete ?: true
            if (tgReady) {
                refresh(suppressAuthError = true)
            }
        }
    }

    fun refreshCloudQuotas() {
        val repo = storageSourceRepository ?: return
        quotaRefreshJob?.cancel()
        quotaRefreshJob = viewModelScope.launch {
            val cloudSources = sources.value.filter {
                it.type != StorageProviderType.LOCAL && it.type != StorageProviderType.TELEGRAM
            }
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
                async(Dispatchers.IO) {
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

    fun refresh() {
        refreshCloudQuotas()
        refresh(suppressAuthError = false)
    }

    private fun refresh(suppressAuthError: Boolean) = run(
        label = UiText.Resource(Res.string.channels_looking_for_drives),
        suppressAuthError = suppressAuthError
    ) {
        val pruned = channelRepository.pruneDeleted()
        if (pruned is AppResult.Success && pruned.value > 0) {
            _messages.tryEmit(
                UiText.Resource(Res.string.channels_removed_missing, pruned.value)
            )
        }
        val result = channelRepository.refresh()
        if (result is AppResult.Success && result.value.isEmpty()) {
            channelRepository.create(DEFAULT_DRIVE_LABEL).let { created ->
                if (created is AppResult.Success) {
                    channelRepository.switchTo(created.value.chatId)
                    _messages.tryEmit(UiText.Resource(Res.string.app_drive_recreated))
                }
            }
        }
        result
    }

    suspend fun testSourceConnection(source: StorageSource, rawSecretJson: String?): AppResult<Unit> =
        storageSourceRepository?.testConnection(source, rawSecretJson)
            ?: AppResult.Failure(AppError.UnsupportedOperation("Storage source repository unavailable"))

    fun addOrUpdateSource(source: StorageSource, rawSecretJson: String?) {
        val repo = storageSourceRepository ?: run {
            _messages.tryEmit(UiText.Resource(Res.string.ch_repo_unavailable))
            return
        }
        _working.value = UiText.Resource(Res.string.ch_saving_source, source.displayName)
        viewModelScope.launch {
            val res = repo.addOrUpdateSource(source, rawSecretJson)
            _working.value = null
            when (res) {
                is AppResult.Success -> {
                    _messages.tryEmit(UiText.Resource(Res.string.ch_source_connected, source.displayName))
                    refreshCloudQuotas()
                }
                is AppResult.Failure -> _messages.tryEmit(res.error.toUiText())
            }
        }
    }

    fun renameSource(id: String, newName: String) {
        val repo = storageSourceRepository ?: return
        run(UiText.Resource(Res.string.ch_renaming_source)) {
            repo.renameSource(id, newName)
        }
    }

    fun setDefaultSource(id: String) {
        val repo = storageSourceRepository ?: return
        run(UiText.Resource(Res.string.ch_updating_default_source)) {
            repo.setDefaultSource(id)
        }
    }

    fun removeSource(id: String) {
        val repo = storageSourceRepository ?: return
        run(UiText.Resource(Res.string.ch_removing_source)) {
            repo.removeSource(id)
        }
    }

    fun freeUpLocalMirrors(localPaths: List<String>) {
        val repo = storageSourceRepository ?: return
        if (localPaths.isEmpty()) return
        run(UiText.Plain("Freeing verified local copies...")) {
            val res = repo.freeUpLocalMirrors(localPaths)
            if (res is AppResult.Success) {
                _messages.tryEmit(UiText.Plain("Freed ${res.value} verified local file(s)"))
            }
            res
        }
    }

    fun create(label: String) = run(UiText.Resource(Res.string.channels_creating_drive)) {
        when (val result = channelRepository.create(label)) {
            is AppResult.Success -> {
                _messages.tryEmit(
                    UiText.Resource(Res.string.message_created_drive,
                        result.value.displayName
                    )
                )
                channelRepository.switchTo(result.value.chatId)
            }

            is AppResult.Failure -> result
        }
    }

    fun switchTo(chatId: Long) =
        run(UiText.Resource(Res.string.channels_opening_drive)) { channelRepository.switchTo(chatId) }

    fun rename(chatId: Long, label: String) = run(UiText.Resource(Res.string.channels_renaming)) {
        channelRepository.rename(chatId, label)
    }

    fun setPicture(chatId: Long, imagePath: String) =
        run(UiText.Resource(Res.string.channels_updating_picture)) {
            channelRepository.setPhoto(chatId, imagePath)
        }

    fun setPresetPicture(chatId: Long, pixels: IntArray, size: Int) =
        run(UiText.Resource(Res.string.channels_updating_picture)) {
            channelRepository.setGeneratedPhoto(chatId, pixels, size)
        }

    fun removePicture(chatId: Long) = run(UiText.Resource(Res.string.channels_updating_picture)) {
        channelRepository.setPhoto(chatId, null)
    }

    fun notify(message: UiText) {
        _messages.tryEmit(message)
    }

    fun deleteRemotely(chatId: Long) = run(UiText.Resource(Res.string.channels_deleting)) {
        channelRepository.deleteRemotely(chatId)
    }

    fun startWebDav(port: Int) {
        localWebDavController.start(port)
    }

    fun stopWebDav() {
        localWebDavController.stop()
    }

    fun regenerateWebDavToken() {
        localWebDavController.regenerateToken()
    }

    fun setWebDavLanAccess(enabled: Boolean) {
        localWebDavController.setLanAccessEnabled(enabled)
    }

    private fun run(
        label: UiText,
        suppressAuthError: Boolean = false,
        block: suspend () -> AppResult<*>
    ) {
        if (_working.value != null) return
        _working.value = label
        viewModelScope.launch {
            val result = block()
            _working.value = null
            if (result is AppResult.Failure) {
                val isUnauth = result.error is AppError.AuthenticationRequired ||
                    (result.error as? AppError.TelegramError)?.let {
                        it.code == 401 || it.message.contains("Unauthorized", ignoreCase = true)
                    } == true
                if (!isUnauth) {
                    _messages.tryEmit(result.error.toUiText())
                } else if (!suppressAuthError) {
                    _messages.tryEmit(UiText.Plain("Sign in to Telegram first to scan for Telegram drives."))
                }
            }
        }
    }

    private companion object {
        const val DEFAULT_DRIVE_LABEL = ""
    }
}
