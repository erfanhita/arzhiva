package com.arzhiva.core.localsend

import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.files.FileImporter
import com.arzhiva.core.files.Hashing
import com.arzhiva.core.files.ImportedFile
import com.arzhiva.core.files.MimeTypes
import com.arzhiva.domain.localsend.LocalSendDestination
import com.arzhiva.domain.localsend.LocalSendDeviceType
import com.arzhiva.domain.localsend.LocalSendIncomingRequest
import com.arzhiva.domain.localsend.LocalSendPeer
import com.arzhiva.domain.localsend.LocalSendRepository
import com.arzhiva.domain.localsend.LocalSendState
import com.arzhiva.domain.localsend.LocalSendTransferItem
import com.arzhiva.domain.localsend.LocalSendTransferStatus
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.storage.StorageEntry
import com.arzhiva.domain.storage.StorageProviderRegistry
import com.arzhiva.domain.storage.StreamingStorageProvider
import java.io.File
import java.net.InetAddress
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

class LocalSendRepositoryImpl(
    private val discovery: LocalSendDiscovery,
    private val server: LocalSendServer,
    private val client: LocalSendClient,
    private val sourceRepository: StorageSourceRepository,
    private val providerRegistry: StorageProviderRegistry,
    private val fileImporter: FileImporter? = null
) : LocalSendRepository {

    private data class PendingPullContext(
        val peer: LocalSendPeer,
        val offer: ArzhivaPullOfferDto,
        val destination: LocalSendDestination,
        val destinationLabel: String
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fingerprint = UUID.randomUUID().toString().replace("-", "")
    private val outboundJobs = ConcurrentHashMap<String, Pair<Job, LocalSendPeer>>()
    private val pullWatchers = ConcurrentHashMap<String, Pair<String, Job>>()
    private val activePullRequests = ConcurrentHashMap<String, PendingPullContext>()
    private val recentReverseRegistrations = ConcurrentHashMap<String, Long>()
    private val scanInFlight = AtomicBoolean(false)

    private val _state = MutableStateFlow(
        LocalSendState(
            deviceAlias = defaultAlias(),
            fingerprint = fingerprint,
            localAddresses = discovery.detectLanAddresses(),
            vpnActive = discovery.isVpnActive(),
            resolvedDestinationPath = server.defaultLocalReceiveDirPath()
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
                            val others = current.incomingRequests.filterNot { it.sessionId == req.sessionId }
                            current.copy(incomingRequests = others + req)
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
            val resolvedDest = server.resolveDestinationDisplay(_state.value.destination)
            _state.update {
                it.copy(
                    receivingEnabled = true,
                    port = boundPort,
                    localAddresses = discovery.detectLanAddresses(),
                    vpnActive = discovery.isVpnActive(),
                    vpnBlockingLan = false,
                    resolvedDestinationPath = resolvedDest,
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
            _state.value.peers.forEach(::ensurePullWatcher)
            AppResult.Success(Unit)
        }.getOrElse {
            _state.update { st -> st.copy(lastError = it.message ?: "Could not start receiver") }
            AppResult.Failure(AppError.Unknown(it.message))
        }
    }

    override suspend fun stopReceiving() {
        stopAllPullWatchers()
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
        val resolvedDest = server.resolveDestinationDisplay(destination)
        _state.update { it.copy(destination = destination, resolvedDestinationPath = resolvedDest) }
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

        val limiter = Semaphore(24)
        val foundCount = AtomicInteger(0)
        val sawBlocked = AtomicBoolean(false)
        val selfInfo = selfDeviceInfo()

        coroutineScope {
            candidates.map { ip ->
                async(Dispatchers.IO) {
                    limiter.withPermit {
                        val outcome = client.probeFastSubnetHost(ip, LocalSendRepository.DEFAULT_PORT)
                        when (outcome) {
                            is LocalSendClient.SubnetProbeResult.Found -> {
                                val peer = outcome.peer
                                if (peer.fingerprint != selfInfo.fingerprint) {
                                    foundCount.incrementAndGet()
                                    upsertPeer(peer)
                                    if (includeReverseRegister) {
                                        reverseRegisterIfNeeded(peer, selfInfo)
                                    }
                                }
                            }

                            is LocalSendClient.SubnetProbeResult.BlockedByPolicyOrRoute ->
                                sawBlocked.set(true)

                            is LocalSendClient.SubnetProbeResult.Unreachable -> Unit
                        }
                    }
                }
            }.awaitAll()
        }
        return SubnetScanOutcome(
            foundCount = foundCount.get(),
            blockedByPolicyOrRoute = sawBlocked.get()
        )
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
        _state.update { current ->
            current.copy(
                incomingRequests = current.incomingRequests.filterNot { it.sessionId == sessionId }
            )
        }
        val pullCtx = activePullRequests[sessionId]
        if (pullCtx != null) {
            if (!accept) {
                activePullRequests.remove(sessionId)
                val fileNames = pullCtx.offer.files.values.map { it.fileName }
                val totalBytes = pullCtx.offer.files.values.sumOf { it.size.coerceAtLeast(0L) }
                scope.launch {
                    runCatching { client.respondToPullOffer(pullCtx.peer, pullCtx.offer.offerId, accept = false) }
                }
                upsertTransfer(
                    LocalSendTransferItem(
                        sessionId = sessionId,
                        peerAlias = pullCtx.peer.alias,
                        isIncoming = true,
                        fileNames = fileNames,
                        totalBytes = totalBytes,
                        transferredBytes = 0L,
                        status = LocalSendTransferStatus.DECLINED,
                        destinationLabel = pullCtx.destinationLabel
                    )
                )
            } else {
                scope.launch { executePullDownload(sessionId, pullCtx) }
            }
            return
        }
        server.resolveApproval(sessionId, accept)
    }

    override suspend fun sendLocalFiles(
        peer: LocalSendPeer,
        filePaths: List<String>,
        pin: String?
    ): AppResult<String> {
        val stagedForCleanup = mutableListOf<ImportedFile>()
        val payloads = withContext(Dispatchers.IO) {
            val resolved = mutableListOf<Triple<File, String, Long>>()
            for (ref in filePaths) {
                val importer = fileImporter
                if (importer != null) {
                    val existingDirect = runCatching { File(ref) }.getOrNull()?.takeIf { it.isFile && it.canRead() }
                    val imported = importer.import(ref)
                    if (imported != null) {
                        val file = File(imported.path)
                        if (file.isFile && file.canRead()) {
                            if (existingDirect == null && importer.isStaged(imported.path)) {
                                stagedForCleanup += imported
                            }
                            resolved += Triple(file, imported.name.ifBlank { file.name }, file.length())
                            continue
                        }
                    }
                }
                val direct = runCatching { File(ref) }.getOrNull()?.takeIf { it.isFile && it.canRead() }
                if (direct != null) {
                    resolved += Triple(direct, direct.name, direct.length())
                }
            }
            if (resolved.isEmpty()) return@withContext emptyList()
            resolved.map { (file, displayName, size) ->
                val id = UUID.randomUUID().toString()
                val meta = LocalSendFileMetadataDto(
                    id = id,
                    fileName = displayName,
                    size = size,
                    fileType = MimeTypes.fromFileName(displayName),
                    sha256 = Hashing.sha256(file)
                )
                Triple(id, meta) { file.inputStream().buffered(256 * 1024) }
            }
        }
        if (payloads.isEmpty()) {
            stagedForCleanup.forEach { runCatching { fileImporter?.discard(it) } }
            return AppResult.Failure(AppError.NotFound)
        }
        return launchOutbound(peer, payloads, pin) {
            stagedForCleanup.forEach { runCatching { fileImporter?.discard(it) } }
        }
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
        pin: String?,
        onFinishedCleanup: () -> Unit = {}
    ): AppResult<String> {
        val fileMap = payloads.associate { (id, meta, _) -> id to meta }
        val totalBytes = payloads.sumOf { it.second.size.coerceAtLeast(0L) }
        val fileNames = payloads.map { it.second.fileName }
        val pendingSessionId = "pending-${UUID.randomUUID()}"
        upsertTransfer(
            LocalSendTransferItem(
                sessionId = pendingSessionId,
                peerAlias = peer.alias,
                isIncoming = false,
                fileNames = fileNames,
                totalBytes = totalBytes,
                transferredBytes = 0L,
                status = LocalSendTransferStatus.AWAITING_APPROVAL
            )
        )
        val prepareRes = client.prepareUpload(peer, selfDeviceInfo(), fileMap, pin)
        val prepared = when (prepareRes) {
            is AppResult.Success -> prepareRes.value
            is AppResult.Failure -> {
                if (shouldFallbackToReversePull(prepareRes.error, peer)) {
                    val pullOutcome = tryReversePullOutbound(
                        peer = peer,
                        payloads = payloads,
                        fileMap = fileMap,
                        fileNames = fileNames,
                        totalBytes = totalBytes,
                        pendingSessionId = pendingSessionId,
                        onFinishedCleanup = onFinishedCleanup
                    )
                    if (pullOutcome != null) return pullOutcome
                }
                onFinishedCleanup()
                val failureStatus = if (prepareRes.error is AppError.PermissionDenied &&
                    prepareRes.error.permission.orEmpty().contains("rejected", ignoreCase = true)
                ) {
                    LocalSendTransferStatus.DECLINED
                } else {
                    LocalSendTransferStatus.FAILED
                }
                val errText = when (val err = prepareRes.error) {
                    is AppError.PermissionDenied -> err.permission ?: "Transfer rejected"
                    is AppError.TransferFailed -> err.reason
                    AppError.AuthenticationRequired -> "PIN required by receiver"
                    AppError.NetworkUnavailable -> "Could not reach ${peer.alias}"
                    else -> err.toString()
                }
                upsertTransfer(
                    LocalSendTransferItem(
                        sessionId = pendingSessionId,
                        peerAlias = peer.alias,
                        isIncoming = false,
                        fileNames = fileNames,
                        totalBytes = totalBytes,
                        transferredBytes = 0L,
                        status = failureStatus,
                        errorMessage = errText
                    )
                )
                return prepareRes
            }
        }
        val sessionId = prepared.sessionId
        _state.update { current ->
            val cleaned = current.transfers.filterNot {
                it.sessionId == pendingSessionId || it.sessionId == sessionId
            }
            current.copy(
                transfers = listOf(
                    LocalSendTransferItem(
                        sessionId = sessionId,
                        peerAlias = peer.alias,
                        isIncoming = false,
                        fileNames = fileNames,
                        totalBytes = totalBytes,
                        transferredBytes = 0L,
                        status = LocalSendTransferStatus.TRANSFERRING
                    )
                ) + cleaned
            )
        }
        val job = scope.launch {
            var completedPrefixBytes = 0L
            var failedMsg: String? = null
            try {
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
                        failedMsg = when (val err = uploadRes.error) {
                            is AppError.TransferFailed -> err.reason
                            is AppError.PermissionDenied -> err.permission ?: "Permission denied"
                            else -> err.toString()
                        }
                        break
                    }
                    completedPrefixBytes += meta.size
                }
            } finally {
                onFinishedCleanup()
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
        server.cancelPullOffer(sessionId.removePrefix("pull-out-"))
        outboundJobs.remove(sessionId)?.let { (job, peer) ->
            job.cancel()
            client.cancel(peer, sessionId)
        }
        activePullRequests.remove(sessionId)?.let { pullCtx ->
            scope.launch {
                runCatching { client.respondToPullOffer(pullCtx.peer, pullCtx.offer.offerId, accept = false) }
            }
        }
        _state.update { current ->
            current.copy(
                incomingRequests = current.incomingRequests.filterNot { it.sessionId == sessionId },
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

    private fun shouldFallbackToReversePull(error: AppError, peer: LocalSendPeer): Boolean {
        if (!_state.value.receivingEnabled || peer.fingerprint.isBlank()) return false
        if (error is AppError.AuthenticationRequired) return false
        if (error is AppError.PermissionDenied && error.permission.orEmpty().contains("rejected", ignoreCase = true)) {
            return false
        }
        val tfMsg = (error as? AppError.TransferFailed)?.reason.orEmpty()
        if (tfMsg.startsWith("Prepare upload failed (")) return false
        return true
    }

    private suspend fun tryReversePullOutbound(
        peer: LocalSendPeer,
        payloads: List<Triple<String, LocalSendFileMetadataDto, () -> java.io.InputStream>>,
        fileMap: Map<String, LocalSendFileMetadataDto>,
        fileNames: List<String>,
        totalBytes: Long,
        pendingSessionId: String,
        onFinishedCleanup: () -> Unit
    ): AppResult<String>? {
        val offerId = UUID.randomUUID().toString()
        val pullSessionId = "pull-out-$offerId"
        val streamLookup = payloads.associate { (id, _, streamFn) -> id to streamFn }
        val handle = server.publishPullOffer(
            offerId = offerId,
            targetFingerprint = peer.fingerprint,
            files = fileMap,
            openPayload = LocalSendServer.PullPayloadOpener { fileId ->
                streamLookup[fileId]?.invoke() ?: error("Missing payload $fileId")
            },
            onProgress = { transferred ->
                upsertTransfer(
                    LocalSendTransferItem(
                        sessionId = pullSessionId,
                        peerAlias = peer.alias,
                        isIncoming = false,
                        fileNames = fileNames,
                        totalBytes = totalBytes,
                        transferredBytes = transferred.coerceAtMost(totalBytes),
                        status = LocalSendTransferStatus.TRANSFERRING
                    )
                )
            }
        )
        val pickedUp = handle.awaitDelivered(PULL_PICKUP_TIMEOUT_MS)
        if (!pickedUp) {
            server.cancelPullOffer(offerId)
            return null
        }

        _state.update { current ->
            val cleaned = current.transfers.filterNot {
                it.sessionId == pendingSessionId || it.sessionId == pullSessionId
            }
            current.copy(
                transfers = listOf(
                    LocalSendTransferItem(
                        sessionId = pullSessionId,
                        peerAlias = peer.alias,
                        isIncoming = false,
                        fileNames = fileNames,
                        totalBytes = totalBytes,
                        transferredBytes = 0L,
                        status = LocalSendTransferStatus.AWAITING_APPROVAL
                    )
                ) + cleaned
            )
        }

        val job = scope.launch {
            var completed = false
            var finalStatus = LocalSendTransferStatus.FAILED
            var errorMsg: String? = null
            try {
                val accepted = handle.awaitDecision(APPROVAL_TIMEOUT_MS)
                if (!accepted) {
                    finalStatus = LocalSendTransferStatus.DECLINED
                    return@launch
                }
                upsertTransfer(
                    LocalSendTransferItem(
                        sessionId = pullSessionId,
                        peerAlias = peer.alias,
                        isIncoming = false,
                        fileNames = fileNames,
                        totalBytes = totalBytes,
                        transferredBytes = 0L,
                        status = LocalSendTransferStatus.TRANSFERRING
                    )
                )
                completed = handle.awaitCompleted(PULL_TRANSFER_TIMEOUT_MS)
                if (completed) {
                    finalStatus = LocalSendTransferStatus.COMPLETED
                } else {
                    errorMsg = "Receiver did not complete transfer"
                }
            } catch (_: CancellationException) {
                finalStatus = LocalSendTransferStatus.CANCELLED
            } catch (t: Throwable) {
                errorMsg = t.message ?: "Reverse-pull transfer failed"
            } finally {
                server.cancelPullOffer(offerId)
                outboundJobs.remove(pullSessionId)
                onFinishedCleanup()
                upsertTransfer(
                    LocalSendTransferItem(
                        sessionId = pullSessionId,
                        peerAlias = peer.alias,
                        isIncoming = false,
                        fileNames = fileNames,
                        totalBytes = totalBytes,
                        transferredBytes = if (completed) totalBytes else 0L,
                        status = finalStatus,
                        errorMessage = errorMsg
                    )
                )
            }
        }
        outboundJobs[pullSessionId] = job to peer
        return AppResult.Success(pullSessionId)
    }

    private fun ensurePullWatcher(peer: LocalSendPeer) {
        if (!_state.value.receivingEnabled || peer.fingerprint.isBlank()) return
        val peerKey = peer.fingerprint
        val endpoint = "${peer.ipAddress}:${peer.port}"
        val existing = pullWatchers[peerKey]
        if (existing != null && existing.first == endpoint && existing.second.isActive) return
        existing?.second?.cancel()
        val job = scope.launch {
            while (coroutineContext.isActive && _state.value.receivingEnabled) {
                val excluded = activePullRequests.keys.map { it.removePrefix("pull:") }.toSet()
                when (val res = client.watchPullOffers(peer, fingerprint, excluded)) {
                    is LocalSendClient.PullWatchResult.Offer -> {
                        handleIncomingPullOffer(peer, res.dto)
                    }
                    is LocalSendClient.PullWatchResult.Empty -> Unit
                    is LocalSendClient.PullWatchResult.Unsupported -> delay(60_000L)
                    is LocalSendClient.PullWatchResult.NetworkError -> delay(3_000L)
                }
            }
        }
        pullWatchers[peerKey] = endpoint to job
    }

    private fun stopAllPullWatchers() {
        pullWatchers.values.forEach { (_, job) -> job.cancel() }
        pullWatchers.clear()
        activePullRequests.clear()
    }

    private suspend fun handleIncomingPullOffer(peer: LocalSendPeer, offer: ArzhivaPullOfferDto) {
        val sessionId = "pull:${offer.offerId}"
        if (activePullRequests.containsKey(sessionId)) return
        val dest = _state.value.destination
        val destLabel = server.resolveDestinationDisplay(dest)
        val ctx = PendingPullContext(
            peer = peer,
            offer = offer,
            destination = dest,
            destinationLabel = destLabel
        )
        val summaries = offer.files.values.map { it.toSummary() }
        val totalBytes = offer.files.values.sumOf { it.size.coerceAtLeast(0L) }
        val senderPeer = offer.info.toPeer(peer.ipAddress).copy(port = peer.port, protocol = peer.protocol)
        if (_state.value.quickSave) {
            activePullRequests[sessionId] = ctx
            scope.launch { executePullDownload(sessionId, ctx) }
            return
        }
        activePullRequests[sessionId] = ctx
        upsertTransfer(
            LocalSendTransferItem(
                sessionId = sessionId,
                peerAlias = senderPeer.alias,
                isIncoming = true,
                fileNames = summaries.map { it.fileName },
                totalBytes = totalBytes,
                transferredBytes = 0L,
                status = LocalSendTransferStatus.AWAITING_APPROVAL,
                destinationLabel = destLabel
            )
        )
        _state.update { current ->
            val others = current.incomingRequests.filterNot { it.sessionId == sessionId }
            current.copy(
                incomingRequests = others + LocalSendIncomingRequest(
                    sessionId = sessionId,
                    sender = senderPeer,
                    files = summaries,
                    totalBytes = totalBytes,
                    destinationLabel = destLabel
                )
            )
        }
    }

    private suspend fun executePullDownload(sessionId: String, ctx: PendingPullContext) {
        val offer = ctx.offer
        val fileNames = offer.files.values.map { it.fileName }
        val totalBytes = offer.files.values.sumOf { it.size.coerceAtLeast(0L) }
        var completedBytes = 0L
        val savedPaths = mutableListOf<String>()
        var finalLabel = ctx.destinationLabel
        var failedError: String? = null
        var pullCompletedOk = false
        var wasDeclined = false
        try {
            val respondRes = client.respondToPullOffer(ctx.peer, offer.offerId, accept = true)
            if (respondRes is AppResult.Failure) {
                failedError = (respondRes.error as? AppError.TransferFailed)?.reason ?: respondRes.error.toString()
                return
            }
            val respondBody = (respondRes as AppResult.Success).value
            if (!respondBody.accepted) {
                wasDeclined = true
                return
            }
            upsertTransfer(
                LocalSendTransferItem(
                    sessionId = sessionId,
                    peerAlias = ctx.peer.alias,
                    isIncoming = true,
                    fileNames = fileNames,
                    totalBytes = totalBytes,
                    transferredBytes = 0L,
                    status = LocalSendTransferStatus.TRANSFERRING,
                    destinationLabel = finalLabel
                )
            )
            for ((fileId, meta) in offer.files) {
                val token = respondBody.files[fileId]
                if (token.isNullOrBlank()) {
                    failedError = "Missing file token"
                    break
                }
                val tempFile = server.createPullStageFile(offer.offerId)
                try {
                    val dlRes = client.downloadPulledFile(
                        peer = ctx.peer,
                        offerId = offer.offerId,
                        fileId = fileId,
                        token = token,
                        destTempFile = tempFile,
                        expectedSha256 = meta.sha256,
                        onBytesReadForFile = { readNow ->
                            upsertTransfer(
                                LocalSendTransferItem(
                                    sessionId = sessionId,
                                    peerAlias = ctx.peer.alias,
                                    isIncoming = true,
                                    fileNames = fileNames,
                                    totalBytes = totalBytes,
                                    transferredBytes = (completedBytes + readNow).coerceAtMost(totalBytes),
                                    status = LocalSendTransferStatus.TRANSFERRING,
                                    destinationLabel = finalLabel
                                )
                            )
                        }
                    )
                    when (dlRes) {
                        is AppResult.Success -> {
                            val saved = server.persistReceivedFile(ctx.destination, meta, tempFile, dlRes.value)
                            finalLabel = saved.displayLabel
                            saved.localPath?.let { savedPaths += it }
                            completedBytes += meta.size.coerceAtLeast(0L)
                        }
                        is AppResult.Failure -> {
                            failedError = (dlRes.error as? AppError.TransferFailed)?.reason ?: dlRes.error.toString()
                            break
                        }
                    }
                } finally {
                    tempFile.delete()
                }
            }
            pullCompletedOk = failedError == null
        } catch (t: Throwable) {
            failedError = t.message ?: "Download failed"
        } finally {
            activePullRequests.remove(sessionId)
            runCatching { client.completePullOffer(ctx.peer, offer.offerId, pullCompletedOk) }
            val status = when {
                wasDeclined -> LocalSendTransferStatus.DECLINED
                pullCompletedOk -> LocalSendTransferStatus.COMPLETED
                else -> LocalSendTransferStatus.FAILED
            }
            upsertTransfer(
                LocalSendTransferItem(
                    sessionId = sessionId,
                    peerAlias = ctx.peer.alias,
                    isIncoming = true,
                    fileNames = fileNames,
                    totalBytes = totalBytes,
                    transferredBytes = if (pullCompletedOk) totalBytes else completedBytes,
                    status = status,
                    savedPaths = savedPaths,
                    destinationLabel = finalLabel,
                    errorMessage = failedError
                )
            )
        }
    }

    private fun isSelfPeer(peer: LocalSendPeer): Boolean {
        if (peer.fingerprint.isNotBlank() && peer.fingerprint == fingerprint) return true
        val selfPort = _state.value.port
        if (peer.port == selfPort) {
            if (peer.ipAddress == "127.0.0.1" || peer.ipAddress == "::1") return true
            if (peer.ipAddress in _state.value.localAddresses) return true
            if (peer.ipAddress in discovery.detectLanAddresses()) return true
        }
        return false
    }

    private fun upsertPeer(peer: LocalSendPeer) {
        if (isSelfPeer(peer)) return
        _state.update { current ->
            val others = current.peers.filterNot { it.fingerprint == peer.fingerprint || it.ipAddress == peer.ipAddress }
            current.copy(
                peers = (listOf(peer) + others).sortedByDescending { it.lastSeenAtMs },
                vpnBlockingLan = false
            )
        }
        if (_state.value.receivingEnabled) {
            ensurePullWatcher(peer)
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

    companion object {
        private const val APPROVAL_TIMEOUT_MS = 90_000L
        private const val PULL_PICKUP_TIMEOUT_MS = 8_000L
        private const val PULL_TRANSFER_TIMEOUT_MS = 3_600_000L
    }
}
