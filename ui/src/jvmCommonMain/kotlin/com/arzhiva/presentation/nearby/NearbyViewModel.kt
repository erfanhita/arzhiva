package com.arzhiva.presentation.nearby

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import com.arzhiva.domain.localsend.LocalSendDestination
import com.arzhiva.domain.localsend.LocalSendPeer
import com.arzhiva.domain.localsend.LocalSendRepository
import com.arzhiva.domain.localsend.LocalSendState
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.storage.DeviceFileCategory
import com.arzhiva.domain.storage.StorageEntry
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource
import com.arzhiva.domain.webdav.LocalWebDavController
import com.arzhiva.domain.webdav.LocalWebDavState
import com.arzhiva.domain.webdav.UnsupportedLocalWebDavController
import com.arzhiva.presentation.common.UiText
import com.arzhiva.presentation.common.toUiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NearbyPickerState(
    val targetPeer: LocalSendPeer,
    val selectedSourceId: String,
    val category: DeviceFileCategory = DeviceFileCategory.PHOTOS,
    val currentPath: String = "",
    val pathStack: List<String> = emptyList(),
    val entries: List<StorageEntry> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val selectedEntries: Map<String, StorageEntry> = emptyMap(),
    val searchQuery: String = ""
) {
    val selectedCount: Int get() = selectedEntries.size
    val selectedTotalBytes: Long get() = selectedEntries.values.sumOf { it.sizeBytes.coerceAtLeast(0L) }

    fun entryKey(entry: StorageEntry): String = "${entry.sourceId}:${entry.entryId}"
}

class NearbyViewModel(
    private val localSendRepository: LocalSendRepository,
    private val storageSourceRepository: StorageSourceRepository,
    private val localWebDavController: LocalWebDavController = UnsupportedLocalWebDavController()
) : ViewModel() {

    val state: StateFlow<LocalSendState> = localSendRepository.state
    val webDavState: StateFlow<LocalWebDavState> = localWebDavController.state

    val sources: StateFlow<List<StorageSource>> = storageSourceRepository.observeEnabledSources()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 6)
    val messages = _messages.asSharedFlow()

    private val _selectedPeer = MutableStateFlow<LocalSendPeer?>(null)
    val selectedPeer: StateFlow<LocalSendPeer?> = _selectedPeer.asStateFlow()

    private val _pickerState = MutableStateFlow<NearbyPickerState?>(null)
    val pickerState: StateFlow<NearbyPickerState?> = _pickerState.asStateFlow()

    private var pickerLoadJob: Job? = null

    @Volatile
    private var autoStarted = false

    @Volatile
    private var userDisabledReceiving = false

    init {
        ensureDiscoveryActive()
    }

    fun ensureDiscoveryActive() {
        viewModelScope.launch {
            if (!autoStarted && !userDisabledReceiving && !localSendRepository.state.value.receivingEnabled) {
                autoStarted = true
                localSendRepository.startReceiving()
            } else {
                localSendRepository.scanPeers()
            }
        }
    }

    fun toggleReceiving(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) {
                userDisabledReceiving = false
                when (val res = localSendRepository.startReceiving()) {
                    is AppResult.Success -> _messages.tryEmit(UiText.Plain("Ready to receive files over Wi-Fi"))
                    is AppResult.Failure -> _messages.tryEmit(res.error.toUiText())
                }
            } else {
                userDisabledReceiving = true
                localSendRepository.stopReceiving()
            }
        }
    }

    fun startWebDav(port: Int) {
        localWebDavController.setLanAccessEnabled(true)
        localWebDavController.start(port)
    }

    fun stopWebDav() {
        localWebDavController.stop()
    }

    fun regenerateWebDavToken() {
        localWebDavController.regenerateToken()
    }

    fun notify(message: UiText) {
        _messages.tryEmit(message)
    }

    fun setQuickSave(enabled: Boolean) {
        viewModelScope.launch { localSendRepository.setQuickSave(enabled) }
    }

    fun setDeviceAlias(alias: String) {
        viewModelScope.launch { localSendRepository.setDeviceAlias(alias) }
    }

    fun setPinCode(pin: String?) {
        viewModelScope.launch { localSendRepository.setPinCode(pin) }
    }

    fun setDestination(destination: LocalSendDestination) {
        viewModelScope.launch { localSendRepository.setDestination(destination) }
    }

    fun scanPeers() {
        viewModelScope.launch { localSendRepository.scanPeers() }
    }

    fun selectPeer(peer: LocalSendPeer?) {
        _selectedPeer.value = peer
    }

    fun openFilePicker(peer: LocalSendPeer) {
        _selectedPeer.value = peer
        val defaultSource = sources.value.firstOrNull { it.type == StorageProviderType.LOCAL }
            ?: sources.value.firstOrNull()
        val initialSourceId = defaultSource?.id ?: LOCAL_SOURCE_ID
        val isLocal = defaultSource?.type == StorageProviderType.LOCAL || initialSourceId == LOCAL_SOURCE_ID
        _pickerState.value = NearbyPickerState(
            targetPeer = peer,
            selectedSourceId = initialSourceId,
            category = if (isLocal) DeviceFileCategory.PHOTOS else DeviceFileCategory.FOLDERS
        )
        loadPickerEntries()
    }

    fun closeFilePicker() {
        pickerLoadJob?.cancel()
        _pickerState.value = null
    }

    fun selectPickerSource(sourceId: String) {
        val current = _pickerState.value ?: return
        val source = sources.value.firstOrNull { it.id == sourceId }
        val isLocal = source?.type == StorageProviderType.LOCAL || sourceId == LOCAL_SOURCE_ID
        _pickerState.value = current.copy(
            selectedSourceId = sourceId,
            category = if (isLocal) DeviceFileCategory.PHOTOS else DeviceFileCategory.FOLDERS,
            currentPath = "",
            pathStack = emptyList(),
            searchQuery = "",
            error = null
        )
        loadPickerEntries()
    }

    fun selectPickerCategory(category: DeviceFileCategory) {
        val current = _pickerState.value ?: return
        _pickerState.value = current.copy(
            category = category,
            currentPath = "",
            pathStack = emptyList(),
            searchQuery = "",
            error = null
        )
        loadPickerEntries()
    }

    fun openPickerFolder(entry: StorageEntry) {
        if (!entry.isDirectory) return
        val current = _pickerState.value ?: return
        _pickerState.value = current.copy(
            category = DeviceFileCategory.FOLDERS,
            pathStack = current.pathStack + current.currentPath,
            currentPath = entry.path,
            searchQuery = "",
            error = null
        )
        loadPickerEntries()
    }

    fun navigatePickerUp() {
        val current = _pickerState.value ?: return
        if (current.pathStack.isEmpty() && current.currentPath.isEmpty()) return
        val previous = current.pathStack.lastOrNull().orEmpty()
        _pickerState.value = current.copy(
            pathStack = if (current.pathStack.isNotEmpty()) current.pathStack.dropLast(1) else emptyList(),
            currentPath = previous,
            error = null
        )
        loadPickerEntries()
    }

    fun refreshPicker() {
        loadPickerEntries()
    }

    fun updatePickerQuery(query: String) {
        _pickerState.update { it?.copy(searchQuery = query) }
    }

    fun togglePickerEntry(entry: StorageEntry) {
        if (entry.isDirectory) return
        _pickerState.update { current ->
            if (current == null) return@update null
            val key = current.entryKey(entry)
            val updated = if (current.selectedEntries.containsKey(key)) {
                current.selectedEntries - key
            } else {
                current.selectedEntries + (key to entry)
            }
            current.copy(selectedEntries = updated)
        }
    }

    fun clearPickerSelection() {
        _pickerState.update { it?.copy(selectedEntries = emptyMap()) }
    }

    fun sendSelectedPickerEntries() {
        val current = _pickerState.value ?: return
        val selected = current.selectedEntries.values.toList()
        if (selected.isEmpty()) return
        val peer = current.targetPeer
        closeFilePicker()
        _messages.tryEmit(UiText.Plain("Requesting ${peer.alias} to accept ${selected.size} file(s)…"))
        viewModelScope.launch {
            val grouped = selected.groupBy { it.sourceId }
            var anySuccess = false
            grouped.forEach { (sourceId, entries) ->
                when (val res = localSendRepository.sendStorageEntries(peer, sourceId, entries)) {
                    is AppResult.Success -> anySuccess = true
                    is AppResult.Failure -> _messages.tryEmit(res.error.toUiText())
                }
            }
            if (anySuccess) {
                _messages.tryEmit(UiText.Plain("Sending ${selected.size} file(s) to ${peer.alias}"))
            }
        }
    }

    private fun loadPickerEntries() {
        val snapshot = _pickerState.value ?: return
        pickerLoadJob?.cancel()
        _pickerState.update { it?.copy(loading = true, error = null) }
        pickerLoadJob = viewModelScope.launch {
            val sourceObj = sources.value.firstOrNull { it.id == snapshot.selectedSourceId }
            val isLocal = sourceObj?.type == StorageProviderType.LOCAL || snapshot.selectedSourceId == LOCAL_SOURCE_ID
            val res = if (isLocal && snapshot.category != DeviceFileCategory.FOLDERS && snapshot.currentPath.isEmpty()) {
                storageSourceRepository.scanLocalCategory(
                    sourceId = snapshot.selectedSourceId,
                    category = snapshot.category,
                    includeHidden = false,
                    limit = 500
                )
            } else {
                storageSourceRepository.listEntries(
                    sourceId = snapshot.selectedSourceId,
                    path = snapshot.currentPath,
                    includeHidden = false
                )
            }
            _pickerState.update { current ->
                if (current == null ||
                    current.selectedSourceId != snapshot.selectedSourceId ||
                    current.category != snapshot.category ||
                    current.currentPath != snapshot.currentPath
                ) {
                    return@update current
                }
                when (res) {
                    is AppResult.Success -> current.copy(entries = res.value, loading = false, error = null)
                    is AppResult.Failure -> {
                        val msg = when (val err = res.error) {
                            is AppError.PermissionDenied -> err.permission ?: "Storage permission required"
                            else -> "Could not load files"
                        }
                        current.copy(entries = emptyList(), loading = false, error = msg)
                    }
                }
            }
        }
    }

    fun connectManualPeer(ipAddress: String, portText: String, protocol: String = "http") {
        val port = portText.toIntOrNull() ?: LocalSendRepository.DEFAULT_PORT
        viewModelScope.launch {
            when (val res = localSendRepository.probePeer(ipAddress, port, protocol)) {
                is AppResult.Success -> {
                    _selectedPeer.value = res.value
                    _messages.tryEmit(UiText.Plain("Connected to ${res.value.alias}"))
                }
                is AppResult.Failure -> _messages.tryEmit(res.error.toUiText())
            }
        }
    }

    fun respondToIncoming(sessionId: String, accept: Boolean) {
        viewModelScope.launch {
            localSendRepository.respondToIncoming(sessionId, accept)
        }
    }

    fun sendLocalFiles(peer: LocalSendPeer, paths: List<String>, pin: String? = null) {
        if (paths.isEmpty()) return
        _messages.tryEmit(UiText.Plain("Requesting ${peer.alias} to accept ${paths.size} file(s)…"))
        viewModelScope.launch {
            when (val res = localSendRepository.sendLocalFiles(peer, paths, pin)) {
                is AppResult.Success -> _messages.tryEmit(UiText.Plain("Sending ${paths.size} file(s) to ${peer.alias}"))
                is AppResult.Failure -> _messages.tryEmit(res.error.toUiText())
            }
        }
    }

    fun sendStorageEntries(
        peer: LocalSendPeer,
        sourceId: String,
        entries: List<StorageEntry>,
        pin: String? = null
    ) {
        if (entries.isEmpty()) return
        viewModelScope.launch {
            when (val res = localSendRepository.sendStorageEntries(peer, sourceId, entries, pin)) {
                is AppResult.Success -> _messages.tryEmit(UiText.Plain("Sending ${entries.size} item(s) to ${peer.alias}"))
                is AppResult.Failure -> _messages.tryEmit(res.error.toUiText())
            }
        }
    }

    fun cancelTransfer(sessionId: String) {
        viewModelScope.launch { localSendRepository.cancelTransfer(sessionId) }
    }

    companion object {
        private const val LOCAL_SOURCE_ID = "local:device"
    }
}
