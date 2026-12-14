package com.arzhiva.core.localsend

import com.arzhiva.core.common.AppResult
import com.arzhiva.core.files.AppStoragePaths
import com.arzhiva.core.files.MimeTypes
import com.arzhiva.domain.localsend.LocalSendDestination
import com.arzhiva.domain.localsend.LocalSendIncomingRequest
import com.arzhiva.domain.localsend.LocalSendPeer
import com.arzhiva.domain.localsend.LocalSendTransferItem
import com.arzhiva.domain.localsend.LocalSendTransferStatus
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.storage.StorageProviderRegistry
import com.arzhiva.domain.storage.StreamingStorageProvider
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.origin
import io.ktor.server.request.receive
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.respond
import io.ktor.server.response.respondOutputStream
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.utils.io.readAvailable
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json

/**
 * Embedded Ktor CIO HTTP server implementing LocalSend Protocol v2 receiver endpoints:
 * `GET /api/localsend/v2/info`, `POST /register`, `POST /prepare-upload`, `POST /upload`, `POST /cancel`.
 */
class LocalSendServer(
    private val storagePaths: AppStoragePaths,
    private val providerRegistry: StorageProviderRegistry,
    private val sourceRepository: StorageSourceRepository
) {

    data class Callbacks(
        val selfInfo: () -> LocalSendDeviceInfoDto,
        val pinCode: () -> String?,
        val quickSave: () -> Boolean,
        val destination: () -> LocalSendDestination,
        val onPeerSeen: (LocalSendPeer) -> Unit,
        val onIncomingRequest: (LocalSendIncomingRequest) -> Unit,
        val onIncomingResolved: (sessionId: String) -> Unit,
        val onTransferUpdated: (LocalSendTransferItem) -> Unit
    )

    data class SavedLocation(
        val localPath: String?,
        val displayLabel: String
    )

    fun interface PullPayloadOpener {
        fun openStream(fileId: String): InputStream
    }

    data class PullOfferHandle(
        val offerId: String,
        val awaitDelivered: suspend (timeoutMs: Long) -> Boolean,
        val awaitDecision: suspend (timeoutMs: Long) -> Boolean,
        val awaitCompleted: suspend (timeoutMs: Long) -> Boolean
    )

    private data class ActiveSession(
        val sessionId: String,
        val senderIp: String,
        val senderAlias: String,
        val files: Map<String, LocalSendFileMetadataDto>,
        val tokens: Map<String, String>,
        val destination: LocalSendDestination,
        val resolvedDestinationLabel: String,
        val totalBytes: Long,
        @Volatile var transferredBytes: Long = 0L,
        val completedFileIds: MutableSet<String> = ConcurrentHashMap.newKeySet(),
        val completedPaths: CopyOnWriteArrayList<String> = CopyOnWriteArrayList(),
        @Volatile var cancelled: Boolean = false
    )

    private data class OutboundPullOffer(
        val offerId: String,
        val targetFingerprint: String,
        val files: Map<String, LocalSendFileMetadataDto>,
        val tokens: Map<String, String>,
        val totalBytes: Long,
        val openPayload: PullPayloadOpener,
        val onProgress: (Long) -> Unit,
        val deliveredDeferred: CompletableDeferred<Boolean> = CompletableDeferred(),
        val decisionDeferred: CompletableDeferred<Boolean> = CompletableDeferred(),
        val completionDeferred: CompletableDeferred<Boolean> = CompletableDeferred(),
        val downloadedBytes: AtomicLong = AtomicLong(0L),
        @Volatile var accepted: Boolean = false,
        @Volatile var cancelled: Boolean = false
    )

    private var server: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>? = null
    private val pendingApprovals = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()
    private val sessions = ConcurrentHashMap<String, ActiveSession>()
    private val pullOffers = ConcurrentHashMap<String, OutboundPullOffer>()
    private val pullWaiters = CopyOnWriteArrayList<CompletableDeferred<Unit>>()

    suspend fun start(port: Int, callbacks: Callbacks): Int {
        stop()
        val configured = runCatching {
            createServer(port, callbacks).also { it.start(wait = false) }
        }.getOrElse {
            createServer(0, callbacks).also { it.start(wait = false) }
        }
        server = configured
        val connectors = configured.engine.resolvedConnectors()
        return connectors.firstOrNull()?.port ?: port
    }

    fun stop() {
        pendingApprovals.values.forEach { it.complete(false) }
        pendingApprovals.clear()
        sessions.clear()
        pullOffers.values.forEach { offer ->
            offer.cancelled = true
            offer.deliveredDeferred.complete(false)
            offer.decisionDeferred.complete(false)
            offer.completionDeferred.complete(false)
        }
        pullOffers.clear()
        pullWaiters.forEach { it.complete(Unit) }
        pullWaiters.clear()
        runCatching { server?.stop(200, 500) }
        server = null
    }

    fun resolveApproval(sessionId: String, accept: Boolean) {
        pendingApprovals.remove(sessionId)?.complete(accept)
    }

    fun cancelSession(sessionId: String) {
        pendingApprovals.remove(sessionId)?.complete(false)
        sessions.remove(sessionId)?.let { it.cancelled = true }
        val pullKey = sessionId.removePrefix("pull:")
        pullOffers.remove(pullKey)?.let { offer ->
            offer.cancelled = true
            offer.deliveredDeferred.complete(false)
            offer.decisionDeferred.complete(false)
            offer.completionDeferred.complete(false)
        }
    }

    fun publishPullOffer(
        offerId: String,
        targetFingerprint: String,
        files: Map<String, LocalSendFileMetadataDto>,
        openPayload: PullPayloadOpener,
        onProgress: (Long) -> Unit
    ): PullOfferHandle {
        val tokens = files.keys.associateWith { UUID.randomUUID().toString() }
        val totalBytes = files.values.sumOf { it.size.coerceAtLeast(0L) }
        val offer = OutboundPullOffer(
            offerId = offerId,
            targetFingerprint = targetFingerprint,
            files = files,
            tokens = tokens,
            totalBytes = totalBytes,
            openPayload = openPayload,
            onProgress = onProgress
        )
        pullOffers[offerId] = offer
        pullWaiters.forEach { it.complete(Unit) }
        return PullOfferHandle(
            offerId = offerId,
            awaitDelivered = { timeoutMs ->
                withTimeoutOrNull(timeoutMs) { offer.deliveredDeferred.await() } ?: false
            },
            awaitDecision = { timeoutMs ->
                withTimeoutOrNull(timeoutMs) { offer.decisionDeferred.await() } ?: false
            },
            awaitCompleted = { timeoutMs ->
                withTimeoutOrNull(timeoutMs) { offer.completionDeferred.await() } ?: false
            }
        )
    }

    fun cancelPullOffer(offerId: String) {
        pullOffers.remove(offerId)?.let { offer ->
            offer.cancelled = true
            offer.deliveredDeferred.complete(false)
            offer.decisionDeferred.complete(false)
            offer.completionDeferred.complete(false)
        }
    }

    private fun createServer(port: Int, callbacks: Callbacks) =
        embeddedServer(CIO, port = port, host = "0.0.0.0") {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true; encodeDefaults = true })
            }
            routing {
                get("/api/localsend/v2/info") {
                    call.respond(callbacks.selfInfo())
                }
                post("/api/localsend/v2/register") {
                    val peerDto = call.receive<LocalSendDeviceInfoDto>()
                    val remoteIp = call.request.origin.remoteAddress
                    val self = callbacks.selfInfo()
                    if (peerDto.fingerprint != self.fingerprint) {
                        callbacks.onPeerSeen(peerDto.toPeer(remoteIp))
                    }
                    call.respond(self)
                }
                post("/api/localsend/v2/prepare-upload") {
                    val expectedPin = callbacks.pinCode()?.takeIf { it.isNotBlank() }
                    val suppliedPin = call.request.queryParameters["pin"]
                    if (expectedPin != null && suppliedPin != expectedPin) {
                        call.respondText("PIN required or invalid", status = HttpStatusCode.Unauthorized)
                        return@post
                    }
                    val req = call.receive<LocalSendPrepareUploadRequestDto>()
                    if (req.files.isEmpty()) {
                        call.respond(HttpStatusCode.NoContent)
                        return@post
                    }
                    val remoteIp = call.request.origin.remoteAddress
                    val peer = req.info.toPeer(remoteIp)
                    callbacks.onPeerSeen(peer)

                    val sessionId = UUID.randomUUID().toString()
                    val totalBytes = req.files.values.sumOf { it.size.coerceAtLeast(0L) }
                    val fileSummaries = req.files.values.map { it.toSummary() }
                    val currentDestination = callbacks.destination()
                    val destLabel = resolveDestinationDisplay(currentDestination)

                    val accepted = if (callbacks.quickSave()) {
                        true
                    } else {
                        val deferred = CompletableDeferred<Boolean>()
                        pendingApprovals[sessionId] = deferred
                        callbacks.onIncomingRequest(
                            LocalSendIncomingRequest(
                                sessionId = sessionId,
                                sender = peer,
                                files = fileSummaries,
                                totalBytes = totalBytes,
                                destinationLabel = destLabel
                            )
                        )
                        callbacks.onTransferUpdated(
                            LocalSendTransferItem(
                                sessionId = sessionId,
                                peerAlias = peer.alias,
                                isIncoming = true,
                                fileNames = fileSummaries.map { it.fileName },
                                totalBytes = totalBytes,
                                transferredBytes = 0L,
                                status = LocalSendTransferStatus.AWAITING_APPROVAL,
                                destinationLabel = destLabel
                            )
                        )
                        val decision = withTimeoutOrNull(APPROVAL_TIMEOUT_MS) { deferred.await() } ?: false
                        pendingApprovals.remove(sessionId)
                        callbacks.onIncomingResolved(sessionId)
                        decision
                    }

                    if (!accepted) {
                        callbacks.onTransferUpdated(
                            LocalSendTransferItem(
                                sessionId = sessionId,
                                peerAlias = peer.alias,
                                isIncoming = true,
                                fileNames = fileSummaries.map { it.fileName },
                                totalBytes = totalBytes,
                                transferredBytes = 0L,
                                status = LocalSendTransferStatus.DECLINED,
                                destinationLabel = destLabel
                            )
                        )
                        call.respondText("Transfer declined", status = HttpStatusCode.Forbidden)
                        return@post
                    }

                    val fileTokens = req.files.keys.associateWith { UUID.randomUUID().toString() }
                    val session = ActiveSession(
                        sessionId = sessionId,
                        senderIp = remoteIp,
                        senderAlias = peer.alias,
                        files = req.files,
                        tokens = fileTokens,
                        destination = currentDestination,
                        resolvedDestinationLabel = destLabel,
                        totalBytes = totalBytes
                    )
                    sessions[sessionId] = session
                    callbacks.onTransferUpdated(
                        LocalSendTransferItem(
                            sessionId = sessionId,
                            peerAlias = peer.alias,
                            isIncoming = true,
                            fileNames = fileSummaries.map { it.fileName },
                            totalBytes = totalBytes,
                            transferredBytes = 0L,
                            status = LocalSendTransferStatus.TRANSFERRING,
                            destinationLabel = destLabel
                        )
                    )
                    call.respond(
                        LocalSendPrepareUploadResponseDto(
                            sessionId = sessionId,
                            files = fileTokens
                        )
                    )
                }
                post("/api/localsend/v2/upload") {
                    val sessionId = call.request.queryParameters["sessionId"]
                    val fileId = call.request.queryParameters["fileId"]
                    val token = call.request.queryParameters["token"]
                    val session = sessionId?.let { sessions[it] }
                    if (session == null || session.cancelled || fileId == null || token == null) {
                        call.respondText("Forbidden", status = HttpStatusCode.Forbidden)
                        return@post
                    }
                    if (session.tokens[fileId] != token) {
                        call.respondText("Invalid token", status = HttpStatusCode.Forbidden)
                        return@post
                    }
                    val meta = session.files[fileId]
                    if (meta == null) {
                        call.respondText("Unknown file", status = HttpStatusCode.BadRequest)
                        return@post
                    }

                    val stageDir = File(storagePaths.cacheDir, "localsend_in").apply { mkdirs() }
                    val tempFile = File(stageDir, "${session.sessionId}_${UUID.randomUUID()}.part")
                    try {
                        val channel = call.receiveChannel()
                        val digest = MessageDigest.getInstance("SHA-256")
                        val buf = ByteArray(IO_BUFFER)
                        withContext(Dispatchers.IO) {
                            tempFile.outputStream().buffered(IO_BUFFER).use { out ->
                                while (!channel.isClosedForRead) {
                                    if (session.cancelled) error("Cancelled")
                                    val read = channel.readAvailable(buf, 0, buf.size)
                                    if (read <= 0) break
                                    out.write(buf, 0, read)
                                    digest.update(buf, 0, read)
                                    session.transferredBytes += read
                                    callbacks.onTransferUpdated(
                                        LocalSendTransferItem(
                                            sessionId = session.sessionId,
                                            peerAlias = session.senderAlias,
                                            isIncoming = true,
                                            fileNames = session.files.values.map { it.fileName },
                                            totalBytes = session.totalBytes,
                                            transferredBytes = session.transferredBytes.coerceAtMost(session.totalBytes),
                                            status = LocalSendTransferStatus.TRANSFERRING,
                                            destinationLabel = session.resolvedDestinationLabel
                                        )
                                    )
                                }
                            }
                        }
                        val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                        if (!meta.sha256.isNullOrBlank() && !meta.sha256.equals(actualSha, ignoreCase = true)) {
                            call.respondText("Checksum mismatch", status = HttpStatusCode.UnprocessableEntity)
                            return@post
                        }

                        val saved = persistReceivedFile(session.destination, meta, tempFile, actualSha)
                        saved.localPath?.let { session.completedPaths.add(it) }
                        session.completedFileIds.add(fileId)
                        if (session.completedFileIds.size >= session.files.size) {
                            sessions.remove(session.sessionId)
                            callbacks.onTransferUpdated(
                                LocalSendTransferItem(
                                    sessionId = session.sessionId,
                                    peerAlias = session.senderAlias,
                                    isIncoming = true,
                                    fileNames = session.files.values.map { it.fileName },
                                    totalBytes = session.totalBytes,
                                    transferredBytes = session.totalBytes,
                                    status = LocalSendTransferStatus.COMPLETED,
                                    savedPaths = session.completedPaths.toList(),
                                    destinationLabel = saved.displayLabel
                                )
                            )
                        }
                        call.respondText("", ContentType.Text.Plain, HttpStatusCode.OK)
                    } catch (t: Throwable) {
                        val status = if (session.cancelled) {
                            LocalSendTransferStatus.CANCELLED
                        } else {
                            LocalSendTransferStatus.FAILED
                        }
                        callbacks.onTransferUpdated(
                            LocalSendTransferItem(
                                sessionId = session.sessionId,
                                peerAlias = session.senderAlias,
                                isIncoming = true,
                                fileNames = session.files.values.map { it.fileName },
                                totalBytes = session.totalBytes,
                                transferredBytes = session.transferredBytes,
                                status = status,
                                savedPaths = session.completedPaths.toList(),
                                destinationLabel = session.resolvedDestinationLabel,
                                errorMessage = t.message
                            )
                        )
                        call.respondText(t.message ?: "Upload failed", status = HttpStatusCode.InternalServerError)
                    } finally {
                        tempFile.delete()
                    }
                }
                post("/api/localsend/v2/cancel") {
                    val sessionId = call.request.queryParameters["sessionId"]
                    if (sessionId != null) {
                        cancelSession(sessionId)
                        callbacks.onIncomingResolved(sessionId)
                    }
                    call.respondText("", ContentType.Text.Plain, HttpStatusCode.OK)
                }
                get("/api/arzhiva/v1/pull/watch") {
                    val targetFp = call.request.queryParameters["targetFingerprint"].orEmpty()
                    val excluded = call.request.queryParameters["exclude"]
                        ?.split(',')
                        ?.map { it.trim() }
                        ?.filter { it.isNotEmpty() }
                        ?.toSet()
                        ?: emptySet()

                    fun nextOffer(): OutboundPullOffer? = pullOffers.values.firstOrNull { offer ->
                        !offer.cancelled &&
                            !offer.decisionDeferred.isCompleted &&
                            offer.offerId !in excluded &&
                            (targetFp.isBlank() || offer.targetFingerprint == targetFp)
                    }

                    var matched = nextOffer()
                    if (matched == null) {
                        val waiter = CompletableDeferred<Unit>()
                        pullWaiters.add(waiter)
                        try {
                            matched = nextOffer()
                            if (matched == null) {
                                withTimeoutOrNull(PULL_WATCH_TIMEOUT_MS) { waiter.await() }
                                matched = nextOffer()
                            }
                        } finally {
                            pullWaiters.remove(waiter)
                        }
                    }

                    if (matched == null) {
                        call.respond(HttpStatusCode.NoContent)
                    } else {
                        matched.deliveredDeferred.complete(true)
                        call.respond(
                            ArzhivaPullOfferDto(
                                offerId = matched.offerId,
                                targetFingerprint = matched.targetFingerprint,
                                info = callbacks.selfInfo(),
                                files = matched.files
                            )
                        )
                    }
                }
                post("/api/arzhiva/v1/pull/respond") {
                    val offerId = call.request.queryParameters["offerId"].orEmpty()
                    val accept = call.request.queryParameters["accept"]?.toBooleanStrictOrNull() ?: false
                    val offer = pullOffers[offerId]
                    if (offer == null || offer.cancelled) {
                        call.respondText("Offer not found", status = HttpStatusCode.NotFound)
                        return@post
                    }
                    offer.accepted = accept
                    offer.decisionDeferred.complete(accept)
                    if (!accept) {
                        pullOffers.remove(offerId)
                        offer.completionDeferred.complete(false)
                        call.respond(ArzhivaPullRespondResponseDto(accepted = false))
                    } else {
                        call.respond(ArzhivaPullRespondResponseDto(accepted = true, files = offer.tokens))
                    }
                }
                get("/api/arzhiva/v1/pull/download") {
                    val offerId = call.request.queryParameters["offerId"].orEmpty()
                    val fileId = call.request.queryParameters["fileId"].orEmpty()
                    val token = call.request.queryParameters["token"].orEmpty()
                    val offer = pullOffers[offerId]
                    if (offer == null || offer.cancelled || !offer.accepted || offer.tokens[fileId] != token) {
                        call.respondText("Forbidden", status = HttpStatusCode.Forbidden)
                        return@get
                    }
                    if (offer.files[fileId] == null) {
                        call.respondText("Unknown file", status = HttpStatusCode.BadRequest)
                        return@get
                    }
                    call.respondOutputStream(ContentType.Application.OctetStream, HttpStatusCode.OK) {
                        withContext(Dispatchers.IO) {
                            offer.openPayload.openStream(fileId).use { input ->
                                val buf = ByteArray(IO_BUFFER)
                                while (true) {
                                    if (offer.cancelled) error("Cancelled")
                                    val read = input.read(buf)
                                    if (read <= 0) break
                                    write(buf, 0, read)
                                    val totalSent = offer.downloadedBytes.addAndGet(read.toLong())
                                    offer.onProgress(totalSent.coerceAtMost(offer.totalBytes))
                                }
                                flush()
                            }
                        }
                    }
                }
                post("/api/arzhiva/v1/pull/complete") {
                    val offerId = call.request.queryParameters["offerId"].orEmpty()
                    val success = call.request.queryParameters["success"]?.toBooleanStrictOrNull() ?: true
                    pullOffers.remove(offerId)?.completionDeferred?.complete(success)
                    call.respondText("", ContentType.Text.Plain, HttpStatusCode.OK)
                }
            }
        }

    suspend fun resolveDestinationDisplay(destination: LocalSendDestination): String = when (destination) {
        is LocalSendDestination.LocalFolder ->
            destination.path.takeIf { it.isNotBlank() } ?: defaultLocalReceiveDir().absolutePath

        is LocalSendDestination.StorageSourceTarget -> {
            val source = sourceRepository.getSource(destination.sourceId)
            val baseName = source?.displayName ?: destination.sourceId
            if (destination.parentPath.isNotBlank()) {
                "$baseName / ${destination.parentPath.trimStart('/')}"
            } else {
                baseName
            }
        }
    }

    fun defaultLocalReceiveDirPath(): String = defaultLocalReceiveDir().absolutePath

    fun createPullStageFile(offerId: String): File {
        val stageDir = File(storagePaths.cacheDir, "localsend_in").apply { mkdirs() }
        return File(stageDir, "${offerId}_${UUID.randomUUID()}.part")
    }

    suspend fun persistReceivedFile(
        destination: LocalSendDestination,
        meta: LocalSendFileMetadataDto,
        tempFile: File,
        sha256: String
    ): SavedLocation {
        val cleanName = meta.fileName.replace('\\', '/').substringAfterLast('/').ifBlank { "received.bin" }
        val mime = meta.fileType.ifBlank { MimeTypes.fromFileName(cleanName) }
        return when (destination) {
            is LocalSendDestination.LocalFolder -> withContext(Dispatchers.IO) {
                val targetDir = destination.path.takeIf { it.isNotBlank() }?.let(::File)
                    ?: defaultLocalReceiveDir()
                targetDir.mkdirs()
                var candidate = File(targetDir, cleanName)
                if (candidate.exists()) {
                    val dot = cleanName.lastIndexOf('.')
                    val stem = if (dot > 0) cleanName.substring(0, dot) else cleanName
                    val ext = if (dot > 0) cleanName.substring(dot) else ""
                    var idx = 1
                    while (candidate.exists()) {
                        candidate = File(targetDir, "$stem ($idx)$ext")
                        idx++
                    }
                }
                if (!tempFile.renameTo(candidate)) {
                    tempFile.inputStream().use { input ->
                        candidate.outputStream().use { output -> input.copyTo(output) }
                    }
                }
                SavedLocation(
                    localPath = candidate.absolutePath,
                    displayLabel = targetDir.absolutePath
                )
            }

            is LocalSendDestination.StorageSourceTarget -> {
                val source = sourceRepository.getSource(destination.sourceId)
                    ?: error("Destination source not found")
                val provider = providerRegistry.providerOf(source.type) as? StreamingStorageProvider
                    ?: error("Destination source does not support streaming")
                val written = tempFile.inputStream().buffered(IO_BUFFER).use { input ->
                    provider.writeStream(
                        source = source,
                        parentPath = destination.parentPath,
                        name = cleanName,
                        mimeType = mime,
                        sizeBytes = tempFile.length(),
                        input = input
                    )
                }
                if (written is AppResult.Success) {
                    sourceRepository.indexEntryLocation(written.value, sha256)
                    val label = if (destination.parentPath.isNotBlank()) {
                        "${source.displayName} / ${destination.parentPath.trimStart('/')}"
                    } else {
                        source.displayName
                    }
                    SavedLocation(localPath = null, displayLabel = label)
                } else if (written is AppResult.Failure) {
                    error(written.error.toString())
                } else {
                    error("Upload destination failed")
                }
            }
        }
    }

    private fun defaultLocalReceiveDir(): File {
        val ext = storagePaths.externalStorageRoot
        if (ext != null) {
            val downloads = File(ext, "Download/ARZHIVA")
            if (downloads.exists() || downloads.mkdirs()) return downloads
        }
        val homeDownloads = System.getProperty("user.home")?.let { File(it, "Downloads/ARZHIVA") }
        if (homeDownloads != null && (homeDownloads.exists() || homeDownloads.mkdirs())) {
            return homeDownloads
        }
        return File(storagePaths.filesDir, "received").apply { mkdirs() }
    }

    companion object {
        private const val IO_BUFFER = 256 * 1024
        private const val APPROVAL_TIMEOUT_MS = 90_000L
        private const val PULL_WATCH_TIMEOUT_MS = 15_000L
    }
}
