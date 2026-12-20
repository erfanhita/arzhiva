package com.arzhiva.domain.pairing

import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

@Serializable
data class SyncedCloudSourcePayload(
    val id: String,
    val type: String,
    val displayName: String,
    val rootPath: String? = null,
    val endpoint: String? = null,
    val isEnabled: Boolean = true,
    val isDefault: Boolean = false,
    val secretJson: String? = null
)

@Serializable
data class DevicePairingPayload(
    val version: Int = 1,
    val sourceDeviceName: String,
    val apiId: Int = 0,
    val apiHash: String = "",
    val activeStorageChatId: Long? = null,
    val contentKeyBase64: String? = null,
    val conflictPolicy: String = "KEEP_BOTH",
    val cloudSources: List<SyncedCloudSourcePayload> = emptyList(),
    val youtubeCookiesNetscape: String? = null,
    val createdAtEpochMs: Long = 0L
)

data class DevicePairingHostSession(
    val active: Boolean = false,
    val pin: String = "",
    val offlineToken: String = "",
    val qrUri: String = "",
    val endpoints: List<String> = emptyList(),
    val tcpPort: Int = 0,
    val includeEncryptionKey: Boolean = false,
    val hasEncryptionKeyAvailable: Boolean = false,
    val vpnDetected: Boolean = false,
    val expiresAtEpochMs: Long = 0L,
    val pairedCount: Int = 0,
    val lastPairedDevice: String? = null,
    val error: String? = null
)

data class DevicePairingReceiveSession(
    val active: Boolean = false,
    val pin: String = "",
    val qrUri: String = "",
    val endpoints: List<String> = emptyList(),
    val tcpPort: Int = 0,
    val vpnDetected: Boolean = false,
    val expiresAtEpochMs: Long = 0L,
    val error: String? = null
)

data class DiscoveredPairingHost(
    val deviceName: String,
    val address: String,
    val port: Int,
    val isReceiver: Boolean = false
)

@Serializable
data class SyncedDeviceRecord(
    val deviceName: String,
    val syncedAtEpochMs: Long,
    val direction: String = "PAIRED",
    val encryptionKeySynced: Boolean = false
)

data class DevicePairingImportResult(
    val sourceDeviceName: String,
    val importedEncryptionKey: Boolean,
    val syncedVaultChatId: Long?,
    val requiresTelegramSignIn: Boolean,
    val importedTelegramCredentials: Boolean = true,
    val importedCloudCount: Int = 0,
    val importedCloudNames: List<String> = emptyList(),
    val importedYouTubeSession: Boolean = false
)

interface DeviceSyncRepository {
    val hostSession: StateFlow<DevicePairingHostSession>
    val receiveSession: StateFlow<DevicePairingReceiveSession>
        get() = MutableStateFlow(DevicePairingReceiveSession())
    val incomingImported: StateFlow<DevicePairingImportResult?>
        get() = MutableStateFlow(null)
    val discoveredHosts: StateFlow<List<DiscoveredPairingHost>>
    val scanning: StateFlow<Boolean>
    val syncedDevices: StateFlow<List<SyncedDeviceRecord>>
        get() = MutableStateFlow(emptyList())

    suspend fun startHosting(includeEncryptionKey: Boolean = true): AppResult<DevicePairingHostSession>
    fun stopHosting()
    suspend fun forgetSyncedDevice(deviceName: String) = Unit
    suspend fun startReceivingSession(): AppResult<DevicePairingReceiveSession> =
        AppResult.Failure(AppError.UnsupportedOperation("Not supported"))
    fun stopReceivingSession() = Unit
    suspend fun scanNearbyHosts()
    suspend fun importFromLan(address: String, port: Int, pin: String): AppResult<DevicePairingImportResult>
    suspend fun importFromToken(token: String, pin: String): AppResult<DevicePairingImportResult>
    suspend fun pushToReceiver(
        address: String,
        port: Int,
        pin: String,
        includeEncryptionKey: Boolean = true
    ): AppResult<String> = AppResult.Failure(AppError.UnsupportedOperation("Not supported"))
    suspend fun pushToQrUri(
        qrUri: String,
        includeEncryptionKey: Boolean = true
    ): AppResult<String> = AppResult.Failure(AppError.UnsupportedOperation("Not supported"))
}
