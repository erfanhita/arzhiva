package com.arzhiva.presentation.pairing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.pairing.DevicePairingCodec
import com.arzhiva.core.pairing.LanPairingService
import com.arzhiva.domain.pairing.DevicePairingHostSession
import com.arzhiva.domain.pairing.DevicePairingImportResult
import com.arzhiva.domain.pairing.DevicePairingReceiveSession
import com.arzhiva.domain.pairing.DeviceSyncRepository
import com.arzhiva.domain.pairing.DiscoveredPairingHost
import com.arzhiva.domain.pairing.SyncedDeviceRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class DevicePairingViewModel(
    private val deviceSyncRepository: DeviceSyncRepository
) : ViewModel() {

    val hostSession: StateFlow<DevicePairingHostSession> = deviceSyncRepository.hostSession
    val receiveSession: StateFlow<DevicePairingReceiveSession> = deviceSyncRepository.receiveSession
    val incomingImported: StateFlow<DevicePairingImportResult?> = deviceSyncRepository.incomingImported
    val discoveredHosts: StateFlow<List<DiscoveredPairingHost>> = deviceSyncRepository.discoveredHosts
    val scanning: StateFlow<Boolean> = deviceSyncRepository.scanning
    val syncedDevices: StateFlow<List<SyncedDeviceRecord>> = deviceSyncRepository.syncedDevices

    private val _working = MutableStateFlow(false)
    val working: StateFlow<Boolean> = _working.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _pushSuccess = MutableStateFlow<String?>(null)
    val pushSuccess: StateFlow<String?> = _pushSuccess.asStateFlow()

    fun startHosting(includeEncryptionKey: Boolean = true) {
        _error.value = null
        _working.value = true
        viewModelScope.launch {
            val res = deviceSyncRepository.startHosting(includeEncryptionKey = includeEncryptionKey)
            _working.value = false
            if (res is AppResult.Failure) {
                _error.value = reasonOf(res.error)
                    ?: "Could not start pairing session. Make sure you are signed in."
            }
        }
    }

    fun stopHosting() {
        deviceSyncRepository.stopHosting()
    }

    fun startReceivingSession() {
        _error.value = null
        viewModelScope.launch {
            val res = deviceSyncRepository.startReceivingSession()
            if (res is AppResult.Failure) {
                val msg = reasonOf(res.error)
                if (msg != null && msg != "Not supported") {
                    _error.value = msg
                }
            }
        }
    }

    fun stopReceivingSession() {
        deviceSyncRepository.stopReceivingSession()
    }

    fun pushToReceiver(
        endpointInput: String,
        portOverride: Int? = null,
        pin: String,
        includeEncryptionKey: Boolean = true,
        onSuccess: ((String) -> Unit)? = null
    ) {
        val cleanPin = pin.trim()
        if (cleanPin.length != 6) {
            _error.value = "Enter the 6-digit PIN shown on the receiving device."
            return
        }
        val (address, port) = parseEndpoint(endpointInput, portOverride)
        if (address.isEmpty() || port !in 1..65535) {
            _error.value = "Enter a valid IP or IP:Port (for example 192.168.1.10:${LanPairingService.PREFERRED_PAIR_TCP_PORT})."
            return
        }
        _error.value = null
        _pushSuccess.value = null
        _working.value = true
        viewModelScope.launch {
            when (
                val res = deviceSyncRepository.pushToReceiver(
                    address = address,
                    port = port,
                    pin = cleanPin,
                    includeEncryptionKey = includeEncryptionKey
                )
            ) {
                is AppResult.Success -> {
                    _working.value = false
                    _pushSuccess.value = "Account sent to ${res.value}"
                    onSuccess?.invoke(res.value)
                }

                is AppResult.Failure -> {
                    _working.value = false
                    _error.value = reasonOf(res.error)
                        ?: "Could not send account to $address:$port. Check Wi-Fi and PIN."
                }
            }
        }
    }

    fun pushToQrUri(
        qrUri: String,
        includeEncryptionKey: Boolean = true,
        onSuccess: ((String) -> Unit)? = null
    ) {
        _error.value = null
        _pushSuccess.value = null
        _working.value = true
        viewModelScope.launch {
            when (
                val res = deviceSyncRepository.pushToQrUri(
                    qrUri = qrUri,
                    includeEncryptionKey = includeEncryptionKey
                )
            ) {
                is AppResult.Success -> {
                    _working.value = false
                    _pushSuccess.value = "Account sent to ${res.value}"
                    onSuccess?.invoke(res.value)
                }

                is AppResult.Failure -> {
                    _working.value = false
                    _error.value = reasonOf(res.error)
                        ?: "Could not send account to scanned device. Check Wi-Fi and try again."
                }
            }
        }
    }

    fun scanNearby() {
        _error.value = null
        viewModelScope.launch {
            deviceSyncRepository.scanNearbyHosts()
        }
    }

    fun connectLan(
        endpointInput: String,
        portOverride: Int? = null,
        pin: String,
        onSuccess: (DevicePairingImportResult) -> Unit
    ) {
        val cleanPin = pin.trim()
        if (cleanPin.length != 6) {
            _error.value = "Enter the 6-digit pairing PIN shown on your other device."
            return
        }
        val (address, port) = parseEndpoint(endpointInput, portOverride)
        if (address.isEmpty() || port !in 1..65535) {
            _error.value = "Enter a valid IP or IP:Port (for example 192.168.1.10:${LanPairingService.PREFERRED_PAIR_TCP_PORT})."
            return
        }
        _error.value = null
        _working.value = true
        viewModelScope.launch {
            when (val res = deviceSyncRepository.importFromLan(address, port, cleanPin)) {
                is AppResult.Success -> {
                    _working.value = false
                    onSuccess(res.value)
                }

                is AppResult.Failure -> {
                    _working.value = false
                    _error.value = reasonOf(res.error)
                        ?: "Could not connect to $address:$port. Check your local network settings or scan the QR code instead."
                }
            }
        }
    }

    fun importToken(
        token: String,
        pin: String,
        onSuccess: (DevicePairingImportResult) -> Unit
    ) {
        val normalized = DevicePairingCodec.extractToken(token)
        val cleanPin = pin.trim()
        if (!DevicePairingCodec.looksLikePairingPayload(normalized) || cleanPin.length != 6) {
            _error.value = "Scan the pairing QR (or paste ARZ1:...) and enter the 6-digit PIN."
            return
        }
        _error.value = null
        _working.value = true
        viewModelScope.launch {
            when (val res = deviceSyncRepository.importFromToken(normalized, cleanPin)) {
                is AppResult.Success -> {
                    _working.value = false
                    onSuccess(res.value)
                }

                is AppResult.Failure -> {
                    _working.value = false
                    _error.value = reasonOf(res.error)
                        ?: "Invalid QR / Sync Code or wrong 6-digit PIN."
                }
            }
        }
    }

    fun setError(message: String) {
        _error.value = message
    }

    fun clearError() {
        _error.value = null
    }

    fun clearPushSuccess() {
        _pushSuccess.value = null
    }

    fun forgetSyncedDevice(deviceName: String) {
        viewModelScope.launch {
            deviceSyncRepository.forgetSyncedDevice(deviceName)
        }
    }

    private fun parseEndpoint(raw: String, portOverride: Int?): Pair<String, Int> {
        val cleaned = raw.trim()
        if (portOverride != null) return cleaned to portOverride
        val colonIdx = cleaned.lastIndexOf(':')
        if (colonIdx > 0) {
            val host = cleaned.substring(0, colonIdx).trim()
            val port = cleaned.substring(colonIdx + 1).trim().toIntOrNull() ?: -1
            return host to port
        }
        return cleaned to LanPairingService.PREFERRED_PAIR_TCP_PORT
    }

    private fun reasonOf(error: AppError): String? = when (error) {
        is AppError.UnsupportedOperation -> error.reason?.takeIf { it.isNotBlank() }
        is AppError.Unknown -> error.message?.takeIf { it.isNotBlank() }
        is AppError.TelegramError -> error.message.takeIf { it.isNotBlank() }
        else -> null
    }

    override fun onCleared() {
        deviceSyncRepository.stopHosting()
        deviceSyncRepository.stopReceivingSession()
        super.onCleared()
    }
}
