package com.arzhiva.data.repository

import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.crypto.CryptoKeys
import com.arzhiva.core.crypto.WrappedKeyRepository
import com.arzhiva.core.pairing.DevicePairingCodec
import com.arzhiva.core.pairing.LanPairingService
import com.arzhiva.core.telegram.TelegramCredentials
import com.arzhiva.domain.downloader.MediaDownloaderEngine
import com.arzhiva.domain.pairing.DevicePairingHostSession
import com.arzhiva.domain.pairing.DevicePairingImportResult
import com.arzhiva.domain.pairing.DevicePairingPayload
import com.arzhiva.domain.pairing.DevicePairingReceiveSession
import com.arzhiva.domain.pairing.DeviceSyncRepository
import com.arzhiva.domain.pairing.DiscoveredPairingHost
import com.arzhiva.domain.pairing.SyncedCloudSourcePayload
import com.arzhiva.domain.pairing.SyncedDeviceRecord
import com.arzhiva.domain.repository.SettingsRepository
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.repository.TelegramAuthRepository
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource
import com.arzhiva.domain.sync.SyncConflictPolicy
import java.net.InetAddress
import java.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class DeviceSyncRepositoryImpl(
    private val settingsRepository: SettingsRepository,
    private val wrappedKeyRepository: WrappedKeyRepository,
    private val telegramAuthRepository: TelegramAuthRepository,
    private val storageSourceRepository: StorageSourceRepository,
    private val pairingCodec: DevicePairingCodec,
    private val lanPairingService: LanPairingService,
    private val downloaderEngine: MediaDownloaderEngine? = null
) : DeviceSyncRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _hostSession = MutableStateFlow(DevicePairingHostSession())
    override val hostSession: StateFlow<DevicePairingHostSession> = _hostSession.asStateFlow()

    private val _receiveSession = MutableStateFlow(DevicePairingReceiveSession())
    override val receiveSession: StateFlow<DevicePairingReceiveSession> = _receiveSession.asStateFlow()

    private val _incomingImported = MutableStateFlow<DevicePairingImportResult?>(null)
    override val incomingImported: StateFlow<DevicePairingImportResult?> = _incomingImported.asStateFlow()

    private val _discoveredHosts = MutableStateFlow<List<DiscoveredPairingHost>>(emptyList())
    override val discoveredHosts: StateFlow<List<DiscoveredPairingHost>> = _discoveredHosts.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    override val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    override val syncedDevices: StateFlow<List<SyncedDeviceRecord>> =
        settingsRepository.preferences
            .map { it.syncedDevices }
            .stateIn(scope, SharingStarted.Eagerly, emptyList())

    private data class PreparedToken(
        val deviceName: String,
        val token: String,
        val includesKey: Boolean,
        val keyAvailable: Boolean
    )

    private suspend fun buildEncryptedToken(
        includeEncryptionKey: Boolean,
        pin: String
    ): AppResult<PreparedToken> {
        val credentials = settingsRepository.getTelegramCredentials()
        val cloudPayloads = storageSourceRepository.getSources()
            .filter { it.type != StorageProviderType.LOCAL && it.type != StorageProviderType.TELEGRAM }
            .map { src ->
                SyncedCloudSourcePayload(
                    id = src.id,
                    type = src.type.name,
                    displayName = src.displayName,
                    rootPath = src.rootPath,
                    endpoint = src.endpoint,
                    isEnabled = src.isEnabled,
                    isDefault = src.isDefault,
                    secretJson = storageSourceRepository.getDecryptedSecret(src)
                )
            }
        val ytCookies = downloaderEngine?.readYouTubeCookies()?.takeIf { it.isNotBlank() }
        if (credentials == null && cloudPayloads.isEmpty() && ytCookies == null) {
            return AppResult.Failure(
                AppError.UnsupportedOperation("Connect at least one cloud account before pairing another device.")
            )
        }
        val prefs = settingsRepository.preferences.first()
        val contentKey = wrappedKeyRepository.get(CryptoKeys.CONTENT)
        val encodedKey = if (includeEncryptionKey && contentKey != null) {
            Base64.getEncoder().encodeToString(contentKey)
        } else null

        val deviceName = localDeviceLabel()
        val payload = DevicePairingPayload(
            version = 2,
            sourceDeviceName = deviceName,
            apiId = credentials?.apiId ?: 0,
            apiHash = credentials?.apiHash.orEmpty(),
            activeStorageChatId = prefs.storageChatId,
            contentKeyBase64 = encodedKey,
            conflictPolicy = prefs.syncConflictPolicy.name,
            cloudSources = cloudPayloads,
            youtubeCookiesNetscape = ytCookies,
            createdAtEpochMs = System.currentTimeMillis()
        )
        val normalizedPin = DevicePairingCodec.normalizePin(pin)
        val token = pairingCodec.encode(payload, normalizedPin.toCharArray())
        return AppResult.Success(
            PreparedToken(
                deviceName = deviceName,
                token = token,
                includesKey = encodedKey != null,
                keyAvailable = contentKey != null
            )
        )
    }

    override suspend fun startHosting(includeEncryptionKey: Boolean): AppResult<DevicePairingHostSession> {
        val pin = lanPairingService.generatePin()
        val prepared = when (val res = buildEncryptedToken(includeEncryptionKey, pin)) {
            is AppResult.Success -> res.value
            is AppResult.Failure -> return res
        }
        val handle = lanPairingService.startHost(
            deviceName = prepared.deviceName,
            pin = pin,
            encryptedToken = prepared.token,
            onPaired = { clientDevice ->
                _hostSession.update {
                    it.copy(
                        pairedCount = it.pairedCount + 1,
                        lastPairedDevice = clientDevice,
                        error = null
                    )
                }
                scope.launch {
                    recordSyncedDevice(
                        deviceName = clientDevice,
                        direction = "SENT",
                        encryptionKeySynced = prepared.includesKey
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
            offlineToken = prepared.token,
            qrUri = DevicePairingCodec.toQrUri(prepared.token),
            endpoints = endpoints,
            tcpPort = handle.tcpPort,
            includeEncryptionKey = prepared.includesKey,
            hasEncryptionKeyAvailable = prepared.keyAvailable,
            vpnDetected = handle.vpnActive,
            expiresAtEpochMs = handle.expiresAtEpochMs
        )
        _receiveSession.value = DevicePairingReceiveSession()
        _hostSession.value = session
        return AppResult.Success(session)
    }

    override fun stopHosting() {
        lanPairingService.stopHost()
        _hostSession.value = DevicePairingHostSession()
    }

    override suspend fun startReceivingSession(): AppResult<DevicePairingReceiveSession> {
        val pin = lanPairingService.generatePin()
        val deviceName = localDeviceLabel()
        _incomingImported.value = null
        val handle = lanPairingService.startReceiver(
            deviceName = deviceName,
            pin = pin,
            onTokenReceived = { token, _ ->
                when (val imported = runBlocking { importFromToken(token, pin) }) {
                    is AppResult.Success -> {
                        _incomingImported.value = imported.value
                        _receiveSession.value = DevicePairingReceiveSession()
                        lanPairingService.stopHost()
                        true
                    }
                    is AppResult.Failure -> false
                }
            },
            onExpiredOrLocked = { reason ->
                _receiveSession.update { it.copy(active = false, error = reason) }
            }
        )
        val endpoints = handle.addresses.map { "$it:${handle.tcpPort}" }
        val qrUri = if (handle.addresses.isNotEmpty()) {
            DevicePairingCodec.toPushQrUri(
                hosts = handle.addresses,
                port = handle.tcpPort,
                pin = pin,
                deviceName = deviceName
            )
        } else {
            ""
        }
        val session = DevicePairingReceiveSession(
            active = true,
            pin = pin,
            qrUri = qrUri,
            endpoints = endpoints,
            tcpPort = handle.tcpPort,
            vpnDetected = handle.vpnActive,
            expiresAtEpochMs = handle.expiresAtEpochMs
        )
        _hostSession.value = DevicePairingHostSession()
        _receiveSession.value = session
        return AppResult.Success(session)
    }

    override fun stopReceivingSession() {
        lanPairingService.stopHost()
        _receiveSession.value = DevicePairingReceiveSession()
        _incomingImported.value = null
    }

    override suspend fun pushToReceiver(
        address: String,
        port: Int,
        pin: String,
        includeEncryptionKey: Boolean
    ): AppResult<String> {
        val normalizedPin = DevicePairingCodec.normalizePin(pin)
        val prepared = when (val res = buildEncryptedToken(includeEncryptionKey, normalizedPin)) {
            is AppResult.Success -> res.value
            is AppResult.Failure -> return res
        }
        val pushed = lanPairingService.pushTokenToReceiver(
            address = address,
            port = port,
            pin = normalizedPin,
            encryptedToken = prepared.token,
            clientDeviceName = prepared.deviceName
        )
        return pushed.fold(
            onSuccess = { receiverName ->
                recordSyncedDevice(
                    deviceName = receiverName,
                    direction = "SENT",
                    encryptionKeySynced = prepared.includesKey
                )
                AppResult.Success(receiverName)
            },
            onFailure = { err ->
                AppResult.Failure(AppError.UnsupportedOperation(err.message ?: "Failed to send to $address:$port"))
            }
        )
    }

    override suspend fun pushToQrUri(
        qrUri: String,
        includeEncryptionKey: Boolean
    ): AppResult<String> {
        val parsed = DevicePairingCodec.parsePushQrUri(qrUri)
            ?: return AppResult.Failure(AppError.UnsupportedOperation("Not an ARZHIVA receiver QR code."))
        var lastErr: AppResult.Failure? = null
        for (host in parsed.hosts) {
            when (val res = pushToReceiver(host, parsed.port, parsed.pin, includeEncryptionKey)) {
                is AppResult.Success -> return res
                is AppResult.Failure -> lastErr = res
            }
        }
        return lastErr ?: AppResult.Failure(AppError.UnsupportedOperation("Could not reach ${parsed.deviceName}"))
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
        val normalizedPin = DevicePairingCodec.normalizePin(pin)
        val fetched = lanPairingService.fetchTokenFromHost(
            address = address,
            port = port,
            pin = normalizedPin,
            clientDeviceName = localDeviceLabel()
        )
        val token = fetched.getOrElse { err ->
            return AppResult.Failure(AppError.UnsupportedOperation(err.message ?: "Failed to connect to peer device"))
        }
        return importFromToken(token, normalizedPin)
    }

    override suspend fun importFromToken(
        token: String,
        pin: String
    ): AppResult<DevicePairingImportResult> {
        val normalizedPin = DevicePairingCodec.normalizePin(pin)
        val payload = pairingCodec.decode(token, normalizedPin.toCharArray())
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
        val hasTelegram = payload.apiId > 0 && payload.apiHash.isNotBlank()
        if (hasTelegram) {
            val configured = telegramAuthRepository.configure(
                TelegramCredentials(apiId = payload.apiId, apiHash = payload.apiHash)
            )
            if (configured is AppResult.Failure) {
                return configured
            }
        }
        val importedCloudNames = mutableListOf<String>()
        for (cloud in payload.cloudSources) {
            val type = StorageProviderType.fromIdOrName(cloud.type) ?: continue
            if (type == StorageProviderType.LOCAL || type == StorageProviderType.TELEGRAM) continue
            val src = StorageSource(
                id = cloud.id,
                type = type,
                displayName = cloud.displayName,
                rootPath = cloud.rootPath,
                endpoint = cloud.endpoint,
                isEnabled = cloud.isEnabled,
                isDefault = false
            )
            val saved = storageSourceRepository.addOrUpdateSource(src, cloud.secretJson)
            if (saved is AppResult.Success) {
                importedCloudNames += saved.value.displayName
            }
        }
        val ytSaved = if (!payload.youtubeCookiesNetscape.isNullOrBlank()) {
            downloaderEngine?.saveYouTubeCookies(payload.youtubeCookiesNetscape) is AppResult.Success
        } else {
            false
        }
        recordSyncedDevice(
            deviceName = payload.sourceDeviceName,
            direction = "RECEIVED",
            encryptionKeySynced = importedKey
        )
        return AppResult.Success(
            DevicePairingImportResult(
                sourceDeviceName = payload.sourceDeviceName,
                importedEncryptionKey = importedKey,
                syncedVaultChatId = payload.activeStorageChatId,
                requiresTelegramSignIn = hasTelegram,
                importedTelegramCredentials = hasTelegram,
                importedCloudCount = importedCloudNames.size,
                importedCloudNames = importedCloudNames,
                importedYouTubeSession = ytSaved
            )
        )
    }

    override suspend fun forgetSyncedDevice(deviceName: String) {
        val target = deviceName.trim()
        if (target.isEmpty()) return
        settingsRepository.update { prefs ->
            prefs.copy(
                syncedDevices = prefs.syncedDevices.filterNot {
                    it.deviceName.equals(target, ignoreCase = true)
                }
            )
        }
    }

    private suspend fun recordSyncedDevice(
        deviceName: String,
        direction: String,
        encryptionKeySynced: Boolean
    ) {
        val cleanName = deviceName.trim().ifBlank { "ARZHIVA Device" }
        val entry = SyncedDeviceRecord(
            deviceName = cleanName,
            syncedAtEpochMs = System.currentTimeMillis(),
            direction = direction,
            encryptionKeySynced = encryptionKeySynced
        )
        settingsRepository.update { prefs ->
            val updated = listOf(entry) + prefs.syncedDevices.filterNot {
                it.deviceName.equals(cleanName, ignoreCase = true)
            }
            prefs.copy(syncedDevices = updated.take(10))
        }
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
