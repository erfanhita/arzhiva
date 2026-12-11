package com.drdisagree.teledrive.data.repository

import com.drdisagree.teledrive.core.common.AppError
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.crypto.CryptoKeys
import com.drdisagree.teledrive.core.crypto.WrappedKeyRepository
import com.drdisagree.teledrive.core.pairing.DevicePairingCodec
import com.drdisagree.teledrive.core.pairing.LanPairingService
import com.drdisagree.teledrive.core.telegram.TelegramCredentials
import com.drdisagree.teledrive.domain.pairing.DevicePairingHostSession
import com.drdisagree.teledrive.domain.pairing.DevicePairingImportResult
import com.drdisagree.teledrive.domain.pairing.DevicePairingPayload
import com.drdisagree.teledrive.domain.pairing.DeviceSyncRepository
import com.drdisagree.teledrive.domain.pairing.DiscoveredPairingHost
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.TelegramAuthRepository
import com.drdisagree.teledrive.domain.sync.SyncConflictPolicy
import java.net.InetAddress
import java.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update

class DeviceSyncRepositoryImpl(
    private val settingsRepository: SettingsRepository,
    private val wrappedKeyRepository: WrappedKeyRepository,
    private val telegramAuthRepository: TelegramAuthRepository,
    private val pairingCodec: DevicePairingCodec,
    private val lanPairingService: LanPairingService
) : DeviceSyncRepository {

    private val _hostSession = MutableStateFlow(DevicePairingHostSession())
    override val hostSession: StateFlow<DevicePairingHostSession> = _hostSession.asStateFlow()

    private val _discoveredHosts = MutableStateFlow<List<DiscoveredPairingHost>>(emptyList())
    override val discoveredHosts: StateFlow<List<DiscoveredPairingHost>> = _discoveredHosts.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    override val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    override suspend fun startHosting(includeEncryptionKey: Boolean): AppResult<DevicePairingHostSession> {
        val credentials = settingsRepository.getTelegramCredentials()
            ?: return AppResult.Failure(
                AppError.UnsupportedOperation("Sign in with your Telegram API keys before pairing another device.")
            )
        val prefs = settingsRepository.preferences.first()
        val contentKey = wrappedKeyRepository.get(CryptoKeys.CONTENT)
        val encodedKey = if (includeEncryptionKey && contentKey != null) {
            Base64.getEncoder().encodeToString(contentKey)
        } else null

        val pin = lanPairingService.generatePin()
        val deviceName = localDeviceLabel()
        val payload = DevicePairingPayload(
            sourceDeviceName = deviceName,
            apiId = credentials.apiId,
            apiHash = credentials.apiHash,
            activeStorageChatId = prefs.storageChatId,
            contentKeyBase64 = encodedKey,
            conflictPolicy = prefs.syncConflictPolicy.name,
            createdAtEpochMs = System.currentTimeMillis()
        )
        val token = pairingCodec.encode(payload, pin.toCharArray())
        val handle = lanPairingService.startHost(
            deviceName = deviceName,
            pin = pin,
            encryptedToken = token,
            onPaired = { clientDevice ->
                _hostSession.update {
                    it.copy(
                        pairedCount = it.pairedCount + 1,
                        lastPairedDevice = clientDevice,
                        error = null
                    )
                }
            },
            onExpiredOrLocked = { reason ->
                _hostSession.update { it.copy(active = false, error = reason) }
            }
        )
        val endpoints = handle.addresses.map { "$it:${handle.tcpPort}" }
        val session = DevicePairingHostSession(
            active = true,
            pin = pin,
            offlineToken = token,
            qrUri = DevicePairingCodec.toQrUri(token),
            endpoints = endpoints,
            tcpPort = handle.tcpPort,
            includeEncryptionKey = encodedKey != null,
            hasEncryptionKeyAvailable = contentKey != null,
            vpnDetected = handle.vpnActive,
            expiresAtEpochMs = handle.expiresAtEpochMs
        )
        _hostSession.value = session
        return AppResult.Success(session)
    }

    override fun stopHosting() {
        lanPairingService.stopHost()
        _hostSession.value = DevicePairingHostSession()
    }

    override suspend fun scanNearbyHosts() {
        if (_scanning.value) return
        _scanning.value = true
        try {
            _discoveredHosts.value = lanPairingService.discoverHosts()
        } finally {
            _scanning.value = false
        }
    }

    override suspend fun importFromLan(
        address: String,
        port: Int,
        pin: String
    ): AppResult<DevicePairingImportResult> {
        val fetched = lanPairingService.fetchTokenFromHost(
            address = address,
            port = port,
            pin = pin,
            clientDeviceName = localDeviceLabel()
        )
        val token = fetched.getOrElse { err ->
            return AppResult.Failure(AppError.UnsupportedOperation(err.message ?: "Failed to connect to peer device"))
        }
        return importFromToken(token, pin)
    }

    override suspend fun importFromToken(
        token: String,
        pin: String
    ): AppResult<DevicePairingImportResult> {
        val payload = pairingCodec.decode(token, pin.trim().toCharArray())
            ?: return AppResult.Failure(
                AppError.UnsupportedOperation("Invalid sync code or wrong 6-digit PIN.")
            )
        var importedKey = false
        payload.contentKeyBase64?.let { rawB64 ->
            runCatching { Base64.getDecoder().decode(rawB64) }
                .getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?.let { keyBytes ->
                    wrappedKeyRepository.store(CryptoKeys.CONTENT, keyBytes)
                    importedKey = true
                }
        }
        val parsedConflictPolicy = runCatching {
            SyncConflictPolicy.valueOf(payload.conflictPolicy)
        }.getOrDefault(SyncConflictPolicy.KEEP_BOTH)
        settingsRepository.update { prefs ->
            prefs.copy(
                preferredSyncChatId = payload.activeStorageChatId ?: prefs.preferredSyncChatId,
                syncConflictPolicy = parsedConflictPolicy,
                encryptFiles = if (importedKey) true else prefs.encryptFiles,
                keyBackupCreated = if (importedKey) true else prefs.keyBackupCreated
            )
        }
        val configured = telegramAuthRepository.configure(
            TelegramCredentials(apiId = payload.apiId, apiHash = payload.apiHash)
        )
        if (configured is AppResult.Failure) {
            return configured
        }
        return AppResult.Success(
            DevicePairingImportResult(
                sourceDeviceName = payload.sourceDeviceName,
                importedEncryptionKey = importedKey,
                syncedVaultChatId = payload.activeStorageChatId,
                requiresTelegramSignIn = true
            )
        )
    }

    private fun localDeviceLabel(): String {
        val host = runCatching { InetAddress.getLocalHost().hostName }.getOrNull().orEmpty()
        val os = System.getProperty("os.name").orEmpty()
        return when {
            host.isNotBlank() && host != "localhost" -> host.take(28)
            os.isNotBlank() -> "Arzhiva $os".take(28)
            else -> "Arzhiva Device"
        }
    }
}
