package com.arzhiva.desktop.files

import com.arzhiva.core.files.PendingShare
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Desktop has no share sheet, so this only holds what the app puts in. */
class DesktopPendingShare : PendingShare {

    private val _uris = MutableStateFlow<List<String>>(emptyList())
    override val uris: StateFlow<List<String>> = _uris.asStateFlow()

    private val _text = MutableStateFlow<String?>(null)
    override val text: StateFlow<String?> = _text.asStateFlow()

    private val _pairingCode = MutableStateFlow<String?>(null)
    override val pairingCode: StateFlow<String?> = _pairingCode.asStateFlow()

    private val _mediaUrl = MutableStateFlow<String?>(null)
    override val mediaUrl: StateFlow<String?> = _mediaUrl.asStateFlow()

    override fun offer(incoming: List<String>) {
        if (incoming.isEmpty()) return
        _uris.update { incoming }
    }

    override fun clear() = _uris.update { emptyList() }

    override fun offerText(incoming: String?) {
        if (incoming.isNullOrBlank()) return
        _text.update { incoming }
    }

    override fun clearText() = _text.update { null }

    override fun offerPairingCode(incoming: String?) {
        if (incoming.isNullOrBlank()) return
        _pairingCode.update { incoming.trim() }
    }

    override fun clearPairingCode() = _pairingCode.update { null }

    override fun offerMediaUrl(incoming: String?) {
        if (incoming.isNullOrBlank()) return
        _mediaUrl.update { incoming.trim() }
    }

    override fun clearMediaUrl() = _mediaUrl.update { null }
}
