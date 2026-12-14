package com.drdisagree.teledrive.core.localsend

import com.drdisagree.teledrive.core.common.AppError
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.files.Hashing
import com.drdisagree.teledrive.core.files.MimeTypes
import com.drdisagree.teledrive.domain.localsend.LocalSendDestination
import com.drdisagree.teledrive.domain.localsend.LocalSendDeviceType
import com.drdisagree.teledrive.domain.localsend.LocalSendPeer
import com.drdisagree.teledrive.domain.localsend.LocalSendRepository
import com.drdisagree.teledrive.domain.localsend.LocalSendState
import com.drdisagree.teledrive.domain.localsend.LocalSendTransferItem
import com.drdisagree.teledrive.domain.localsend.LocalSendTransferStatus
import com.drdisagree.teledrive.domain.repository.StorageSourceRepository
import com.drdisagree.teledrive.domain.storage.StorageEntry
import com.drdisagree.teledrive.domain.storage.StorageProviderRegistry
import com.drdisagree.teledrive.domain.storage.StreamingStorageProvider
import java.io.File
import java.net.InetAddress
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

class LocalSendRepositoryImpl(
    private val discovery: LocalSendDiscovery,
    private val server: LocalSendServer,
    private val client: LocalSendClient,
    private val sourceRepository: StorageSourceRepository,
    private val providerRegistry: StorageProviderRegistry
) : LocalSendRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fingerprint = UUID.randomUUID().toString().replace("-", "")
    private val outboundJobs = ConcurrentHashMap<String, Pair<Job, LocalSendPeer>>()
    private val recentReverseRegistrations = ConcurrentHashMap<String, Long>()
    private val scanInFlight = AtomicBoolean(false)

    private val _state = MutableStateFlow(
        LocalSendState(
            deviceAlias = defaultAlias(),
            fingerprint = fingerprint,
            localAddresses = discovery.detectLanAddresses(),
            vpnActive = discovery.isVpnActive()
        )
    )
    override val state: StateFlow<LocalSendState> = _state.asStateFlow()

    override suspend fun startReceiving(preferredPort: Int): AppResult<Unit> {
        return runCatching {
            val boundPort = server.start(
                port = preferredPort,
                callbacks = LocalSendServer.Callbacks(
                    selfInfo = { selfDeviceInfo() },
                    pinCode = { _state.value.pinCode },
                    quickSave = { _state.value.quickSave },
                    destination = { _state.value.destination },
                    onPeerSeen = ::upsertPeer,
                    onIncomingRequest = { req ->
                        _state.update { current ->
                            current.copy(incomingRequests = current.incomingRequests + req)
                        }
                    },
                    onIncomingResolved = { sessionId ->
                        _state.update { current ->
                            current.copy(
                                incomingRequests = current.incomingRequests.filterNot { it.sessionId == sessionId }
                            )
                        }
                    },
                    onTransferUpdated = ::upsertTransfer
                )
            )
            _state.update {
                it.copy(
                    receivingEnabled = true,
                    port = boundPort,
                    localAddresses = discovery.detectLanAddresses(),
                    vpnActive = discovery.isVpnActive(),
                    vpnBlockingLan = false,
                    lastError = null
                )
            }
            discovery.startListening(
                selfInfoProvider = { selfDeviceInfo() },
                onPeerDiscovered = ::onPeerDiscoveredFromLan
            )
            discovery.announce(selfDeviceInfo())
            // Also notify peers directly over /24 TCP in case VPN drops UDP multicast/broadcast.
            scope.launch { probeSubnetAndAnnounce(includeReverseRegister = true) }
            AppResult.Success(Unit)
        }.getOrElse {
            _state.update { st -> st.copy(lastError = it.message ?: "Could not start receiver") }
            AppResult.Failure(AppError.Unknown(it.message))
        }
    }

    override suspend fun stopReceiving() {
        discovery.stopListening()
        server.stop()
        _state.update { it.copy(receivingEnabled = false, incomingRequests = emptyList()) }
    }

    override suspend fun setQuickSave(enabled: Boolean) {
        _state.update { it.copy(quickSave = enabled) }
    }

    override suspend fun setDeviceAlias(alias: String) {
        val clean = alias.trim().ifBlank { defaultAlias() }
        _state.update { it.copy(deviceAlias = clean) }
        if (_state.value.receivingEnabled) {
            discovery.announce(selfDeviceInfo())
        }
    }

    override suspend fun setPinCode(pin: String?) {
        _state.update { it.copy(pinCode = pin?.trim()?.takeIf { p -> p.isNotEmpty() }) }
    }

    override suspend fun setDestination(destination: LocalSendDestination) {
        _state.update { it.copy(destination = destination) }
    }

    override suspend fun scanPeers() {
        if (!scanInFlight.compareAndSet(false, true)) return
        val vpnNow = discovery.isVpnActive()
        _state.update {
            it.copy(
                scanning = true,
                localAddresses = discovery.detectLanAddresses(),
                vpnActive = vpnNow,
                vpnBlockingLan = false,
                lastError = null
            )
        }
        try {
            discovery.startListening(
                selfInfoProvider = { selfDeviceInfo() },
                onPeerDiscovered = ::onPeerDiscoveredFromLan
            )
            val announceOutcome = discovery.announce(selfDeviceInfo())
            val probeOutcome = probeSubnetAndAnnounce(includeReverseRegister = _state.value.receivingEnabled)
            val sawBlocked = announceOutcome.blockedByPolicyOrRoute || probeOutcome.blockedByPolicyOrRoute
            val anyPeersNow = probeOutcome.foundCount > 0 || _state.value.peers.isNotEmpty()
            _state.update {
                it.copy(
                    vpnActive = discovery.isVpnActive(),
                    vpnBlockingLan = it.vpnActive && !anyPeersNow && sawBlocked
                )
            }
        } finally {
            scanInFlight.set(false)
            _state.update { it.copy(scanning = false) }
        }
    }

    private data class SubnetScanOutcome(
        val foundCount: Int,
        val blockedByPolicyOrRoute: Boolean
    )

    private suspend fun probeSubnetAndAnnounce(includeReverseRegister: Boolean): SubnetScanOutcome {
        val candidates = discovery.candidateSubnetHosts(maxHosts = 512)
        if (candidates.isEmpty()) return SubnetScanOutcome(foundCount = 0, blockedByPolicyOrRoute = false)

        val limiter = Semaphore(64)
        var foundCount = 0
        var sawBlocked = false
        val selfInfo = selfDeviceInfo()

        val results = coroutineScope {
            candidates.map { ip ->
                async(Dispatchers.IO) {
                    limiter.withPermit {
                        client.probeFastSubnetHost(ip, LocalSendRepository.DEFAULT_PORT)
                    }
                }
            }.awaitAll()
        }

        for (outcome in results) {
            when (outcome) {
                is LocalSendClient.SubnetProbeResult.Found -> {
                    val peer = outcome.peer
                    if (peer.fingerprint == selfInfo.fingerprint) continue
                    foundCount++
                    upsertPeer(peer)
                    if (includeReverseRegister) {
                        reverseRegisterIfNeeded(peer, selfInfo)
                    }
                }

                is LocalSendClient.SubnetProbeResult.BlockedByPolicyOrRoute -> sawBlocked = true
                is LocalSendClient.SubnetProbeResult.Unreachable -> Unit
            }
        }
        return SubnetScanOutcome(foundCount = foundCount, blockedByPolicyOrRoute = sawBlocked)
    }

    private fun onPeerDiscoveredFromLan(peer: LocalSendPeer) {
        upsertPeer(peer)
        if (_state.value.receivingEnabled) {
            val selfInfo = selfDeviceInfo()
            scope.launch { reverseRegisterIfNeeded(peer, selfInfo) }
        }
    }

    private suspend fun reverseRegisterIfNeeded(peer: LocalSendPeer, selfInfo: LocalSendDeviceInfoDto) {
        val key = "${peer.ipAddress}:${peer.port}:${peer.fingerprint}"
        val now = System.currentTimeMillis()
        val last = recentReverseRegistrations[key] ?: 0L
        if (now - last < 10_000L) return
        recentReverseRegistrations[key] = now
        client.register(peer.ipAddress, peer.port, peer.protocol, selfInfo)
    }

    override suspend fun probePeer(
        ipAddress: String,
        port: Int,
        protocol: String
    ): AppResult<LocalSendPeer> {
        val cleanIp = ipAddress.trim()
        if (cleanIp.isBlank()) return AppResult.Failure(AppError.UnsupportedOperation("Enter an IP address"))
        val res = client.fetchInfo(cleanIp, port, protocol).let { first ->
            if (first is AppResult.Failure && first.error !is AppError.PermissionDenied && protocol == "http") {
                client.fetchInfo(cleanIp, port, "https")
            } else {
                first
            }
        }
        when (res) {
            is AppResult.Success -> {
                upsertPeer(res.value)
                if (_state.value.receivingEnabled) {
                    val selfInfo = selfDeviceInfo()
                    scope.launch { reverseRegisterIfNeeded(res.value, selfInfo) }
                }
            }
            is AppResult.Failure -> {
                if (res.error is AppError.PermissionDenied && discovery.isVpnActive()) {
                    _state.update { it.copy(vpnActive = true, vpnBlockingLan = true) }
                }
            }
        }
        return res
    }

    override suspend fun respondToIncoming(sessionId: String, accept: Boolean) {
        server.resolveApproval(sessionId, accept)
        _state.update { current ->
            current.copy(
                incomingRequests = current.incomingRequests.filterNot { it.sessionId == sessionId }
            )
        }
    }

    override suspend fun sendLocalFiles(
        peer: LocalSendPeer,
        filePaths: List<String>,
        pin: String?
    ): AppResult<String> {
        val files = filePaths.map(::File).filter { it.isFile }
        if (files.isEmpty()) {
            return AppResult.Failure(AppError.NotFound)
        }
        val payloads = files.map { file ->
            val id = UUID.randomUUID().toString()
            val meta = LocalSendFileMetadataDto(
                id = id,
                fileName = file.name,
                size = file.length(),
                fileType = MimeTypes.fromFileName(file.name),
                sha256 = Hashing.sha256(file)
            )
            Triple(id, meta) { file.inputStream().buffered(256 * 1024) }
        }
        return launchOutbound(peer, payloads, pin)
    }

    override suspend fun sendStorageEntries(
        peer: LocalSendPeer,
        sourceId: String,
        entries: List<StorageEntry>,
        pin: String?
    ): AppResult<String> {
        val files = entries.filter { !it.isDirectory }
        if (files.isEmpty()) {
            return AppResult.Failure(AppError.UnsupportedOperation("Select at least one file to send"))
        }
        val source = sourceRepository.getSource(sourceId)
            ?: return AppResult.Failure(AppError.NotFound)
        val provider = providerRegistry.providerOf(source.type) as? StreamingStorageProvider
            ?: return AppResult.Failure(AppError.UnsupportedOperation("Provider cannot stream files"))

        val payloads = files.map { entry ->
            val id = UUID.randomUUID().toString()
            val meta = LocalSendFileMetadataDto(
                id = id,
                fileName = entry.name,
                size = entry.sizeBytes,
                fileType = entry.mimeType.ifBlank { MimeTypes.fromFileName(entry.name) },
                sha256 = entry.contentHashSha256
            )
            Triple(id, meta) {
                val res = kotlinx.coroutines.runBlocking { provider.openReadStream(source, entry, 0L) }
                when (res) {
                    is AppResult.Success -> res.value
                    is AppResult.Failure -> error(res.error.toString())
                }
            }
        }
        return launchOutbound(peer, payloads, pin)
    }

    private suspend fun launchOutbound(
        peer: LocalSendPeer,
        payloads: List<Triple<String, LocalSendFileMetadataDto, () -> java.io.InputStream>>,
        pin: String?
    ): AppResult<String> {
        val fileMap = payloads.associate { (id, meta, _) -> id to meta }
        val totalBytes = payloads.sumOf { it.second.size.coerceAtLeast(0L) }
        val fileNames = payloads.map { it.second.fileName }
        val prepareRes = client.prepareUpload(peer, selfDeviceInfo(), fileMap, pin)
        val prepared = when (prepareRes) {
            is AppResult.Success -> prepareRes.value
            is AppResult.Failure -> return prepareRes
        }
        val sessionId = prepared.sessionId
        upsertTransfer(
            LocalSendTransferItem(
                sessionId = sessionId,
                peerAlias = peer.alias,
                isIncoming = false,
                fileNames = fileNames,
                totalBytes = totalBytes,
                transferredBytes = 0L,
                status = LocalSendTransferStatus.TRANSFERRING
            )
        )
        val job = scope.launch {
            var completedPrefixBytes = 0L
            var failedMsg: String? = null
            for ((fileId, meta, streamFn) in payloads) {
                val token = prepared.files[fileId] ?: continue
                val uploadRes = client.uploadFile(
                    peer = peer,
                    sessionId = sessionId,
                    fileId = fileId,
                    token = token,
                    contentLength = meta.size,
                    streamProvider = streamFn,
                    onBytesSent = { sent ->
                        upsertTransfer(
                            LocalSendTransferItem(
                                sessionId = sessionId,
                                peerAlias = peer.alias,
                                isIncoming = false,
                                fileNames = fileNames,
                                totalBytes = totalBytes,
                                transferredBytes = (completedPrefixBytes + sent).coerceAtMost(totalBytes),
                                status = LocalSendTransferStatus.TRANSFERRING
                            )
                        )
                    }
                )
                if (uploadRes is AppResult.Failure) {
                    failedMsg = uploadRes.error.toString()
                    break
                }
                completedPrefixBytes += meta.size
            }
            outboundJobs.remove(sessionId)
            upsertTransfer(
                LocalSendTransferItem(
                    sessionId = sessionId,
                    peerAlias = peer.alias,
                    isIncoming = false,
                    fileNames = fileNames,
                    totalBytes = totalBytes,
                    transferredBytes = if (failedMsg == null) totalBytes else completedPrefixBytes,
                    status = if (failedMsg == null) LocalSendTransferStatus.COMPLETED else LocalSendTransferStatus.FAILED,
                    errorMessage = failedMsg
                )
            )
        }
        outboundJobs[sessionId] = job to peer
        return AppResult.Success(sessionId)
    }

    override suspend fun cancelTransfer(sessionId: String) {
        server.cancelSession(sessionId)
        outboundJobs.remove(sessionId)?.let { (job, peer) ->
            job.cancel()
            client.cancel(peer, sessionId)
        }
        _state.update { current ->
            current.copy(
                transfers = current.transfers.map { item ->
                    if (item.sessionId == sessionId) {
                        item.copy(status = LocalSendTransferStatus.CANCELLED)
                    } else {
                        item
                    }
                }
            )
        }
    }

    private fun upsertPeer(peer: LocalSendPeer) {
        _state.update { current ->
            val others = current.peers.filterNot { it.fingerprint == peer.fingerprint || it.ipAddress == peer.ipAddress }
            current.copy(
                peers = (listOf(peer) + others).sortedByDescending { it.lastSeenAtMs },
                vpnBlockingLan = false
            )
        }
    }

    private fun upsertTransfer(item: LocalSendTransferItem) {
        _state.update { current ->
            val others = current.transfers.filterNot { it.sessionId == item.sessionId }
            current.copy(transfers = listOf(item) + others)
        }
    }

    private fun selfDeviceInfo(): LocalSendDeviceInfoDto {
        val current = _state.value
        val os = System.getProperty("os.name").orEmpty()
        val isAndroid = System.getProperty("java.vm.vendor").orEmpty().contains("Android", ignoreCase = true)
        return LocalSendDeviceInfoDto(
            alias = current.deviceAlias,
            version = "2.0",
            deviceModel = os.ifBlank { "ARZHIVA" },
            deviceType = if (isAndroid) LocalSendDeviceType.MOBILE.wireName else LocalSendDeviceType.DESKTOP.wireName,
            fingerprint = fingerprint,
            port = current.port,
            protocol = "http",
            download = false
        )
    }

    private fun defaultAlias(): String =
        runCatching { InetAddress.getLocalHost().hostName }
            .getOrNull()
            ?.takeIf { it.isNotBlank() && it != "localhost" }
            ?: "ARZHIVA"
}
