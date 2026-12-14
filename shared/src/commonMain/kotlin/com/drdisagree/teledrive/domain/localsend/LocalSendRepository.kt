package com.drdisagree.teledrive.domain.localsend

import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.domain.storage.StorageEntry
import kotlinx.coroutines.flow.StateFlow

interface LocalSendRepository {

    val state: StateFlow<LocalSendState>

    suspend fun startReceiving(preferredPort: Int = DEFAULT_PORT): AppResult<Unit>

    suspend fun stopReceiving()

    suspend fun setQuickSave(enabled: Boolean)

    suspend fun setDeviceAlias(alias: String)

    suspend fun setPinCode(pin: String?)

    suspend fun setDestination(destination: LocalSendDestination)

    suspend fun scanPeers()

    suspend fun probePeer(
        ipAddress: String,
        port: Int = DEFAULT_PORT,
        protocol: String = "http"
    ): AppResult<LocalSendPeer>

    suspend fun respondToIncoming(sessionId: String, accept: Boolean)

    suspend fun sendLocalFiles(
        peer: LocalSendPeer,
        filePaths: List<String>,
        pin: String? = null
    ): AppResult<String>

    suspend fun sendStorageEntries(
        peer: LocalSendPeer,
        sourceId: String,
        entries: List<StorageEntry>,
        pin: String? = null
    ): AppResult<String>

    suspend fun cancelTransfer(sessionId: String)

    companion object {
        const val DEFAULT_PORT = 53317
    }
}
