package com.arzhiva.domain.webdav

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LocalWebDavState(
    val supported: Boolean = false,
    val running: Boolean = false,
    val port: Int = DEFAULT_PORT,
    val endpointUrl: String? = null,
    val lanUrls: List<String> = emptyList(),
    val lanAccessEnabled: Boolean = true,
    val lastError: String? = null
) {
    companion object {
        const val DEFAULT_PORT = 8551
    }
}

interface LocalWebDavController {
    val state: StateFlow<LocalWebDavState>
    fun start(port: Int = LocalWebDavState.DEFAULT_PORT): Boolean
    fun start(port: Int, allowLan: Boolean): Boolean = start(port)
    fun setLanAccessEnabled(enabled: Boolean) {}
    fun stop()
    fun regenerateToken(): String?
}

class UnsupportedLocalWebDavController : LocalWebDavController {
    private val _state = MutableStateFlow(LocalWebDavState(supported = false))
    override val state: StateFlow<LocalWebDavState> = _state.asStateFlow()
    override fun start(port: Int): Boolean = false
    override fun stop() = Unit
    override fun regenerateToken(): String? = null
}
