package com.drdisagree.teledrive.presentation.nearby

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.domain.localsend.LocalSendDestination
import com.drdisagree.teledrive.domain.localsend.LocalSendPeer
import com.drdisagree.teledrive.domain.localsend.LocalSendRepository
import com.drdisagree.teledrive.domain.localsend.LocalSendState
import com.drdisagree.teledrive.domain.repository.StorageSourceRepository
import com.drdisagree.teledrive.domain.storage.StorageEntry
import com.drdisagree.teledrive.domain.storage.StorageSource
import com.drdisagree.teledrive.presentation.common.UiText
import com.drdisagree.teledrive.presentation.common.toUiText
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NearbyViewModel(
    private val localSendRepository: LocalSendRepository,
    private val storageSourceRepository: StorageSourceRepository
) : ViewModel() {

    val state: StateFlow<LocalSendState> = localSendRepository.state

    val sources: StateFlow<List<StorageSource>> = storageSourceRepository.observeEnabledSources()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 6)
    val messages = _messages.asSharedFlow()

    private val _selectedPeer = MutableStateFlow<LocalSendPeer?>(null)
    val selectedPeer: StateFlow<LocalSendPeer?> = _selectedPeer.asStateFlow()

    init {
        viewModelScope.launch {
            localSendRepository.scanPeers()
        }
    }

    fun toggleReceiving(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) {
                when (val res = localSendRepository.startReceiving()) {
                    is AppResult.Success -> _messages.tryEmit(UiText.Plain("Ready to receive files over Wi-Fi"))
                    is AppResult.Failure -> _messages.tryEmit(res.error.toUiText())
                }
            } else {
                localSendRepository.stopReceiving()
            }
        }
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
}
