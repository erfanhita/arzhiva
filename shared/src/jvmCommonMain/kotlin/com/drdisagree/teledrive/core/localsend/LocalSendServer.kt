package com.drdisagree.teledrive.core.localsend

import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.MimeTypes
import com.drdisagree.teledrive.domain.localsend.LocalSendDestination
import com.drdisagree.teledrive.domain.localsend.LocalSendIncomingRequest
import com.drdisagree.teledrive.domain.localsend.LocalSendPeer
import com.drdisagree.teledrive.domain.localsend.LocalSendTransferItem
import com.drdisagree.teledrive.domain.localsend.LocalSendTransferStatus
import com.drdisagree.teledrive.domain.repository.StorageSourceRepository
import com.drdisagree.teledrive.domain.storage.StorageProviderRegistry
import com.drdisagree.teledrive.domain.storage.StreamingStorageProvider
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
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.utils.io.readAvailable
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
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

    private data class ActiveSession(
        val sessionId: String,
        val senderIp: String,
        val senderAlias: String,
        val files: Map<String, LocalSendFileMetadataDto>,
        val tokens: Map<String, String>,
        val destination: LocalSendDestination,
        val totalBytes: Long,
        @Volatile var transferredBytes: Long = 0L,
        val completedFileIds: MutableSet<String> = ConcurrentHashMap.newKeySet(),
        @Volatile var cancelled: Boolean = false
    )

    private var server: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>? = null
    private val pendingApprovals = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()
    private val sessions = ConcurrentHashMap<String, ActiveSession>()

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
        runCatching { server?.stop(200, 500) }
        server = null
    }

    fun resolveApproval(sessionId: String, accept: Boolean) {
        pendingApprovals.remove(sessionId)?.complete(accept)
    }

    fun cancelSession(sessionId: String) {
        pendingApprovals.remove(sessionId)?.complete(false)
        sessions.remove(sessionId)?.let { it.cancelled = true }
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
                                totalBytes = totalBytes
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
                                status = LocalSendTransferStatus.AWAITING_APPROVAL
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
                                status = LocalSendTransferStatus.DECLINED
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
                        destination = callbacks.destination(),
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
                            status = LocalSendTransferStatus.TRANSFERRING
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
                                            status = LocalSendTransferStatus.TRANSFERRING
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

                        saveReceivedFile(session.destination, meta, tempFile, actualSha)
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
                                    status = LocalSendTransferStatus.COMPLETED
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
            }
        }

    private suspend fun saveReceivedFile(
        destination: LocalSendDestination,
        meta: LocalSendFileMetadataDto,
        tempFile: File,
        sha256: String
    ) {
        val cleanName = meta.fileName.replace('\\', '/').substringAfterLast('/').ifBlank { "received.bin" }
        val mime = meta.fileType.ifBlank { MimeTypes.fromFileName(cleanName) }
        when (destination) {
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
                } else if (written is AppResult.Failure) {
                    error(written.error.toString())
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
    }
}
