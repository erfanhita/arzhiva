package com.arzhiva.core.webdav

import com.arzhiva.core.common.AppResult
import com.arzhiva.core.files.MimeTypes
import com.arzhiva.core.localsend.LocalLanNetworkBinding
import com.arzhiva.data.local.dao.FileDao
import com.arzhiva.data.local.dao.FolderDao
import com.arzhiva.data.local.entity.FileEntity
import com.arzhiva.data.local.entity.FolderEntity
import com.arzhiva.domain.repository.SettingsRepository
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.storage.StorageEntry
import com.arzhiva.domain.storage.StorageProviderRegistry
import com.arzhiva.domain.storage.StorageSource
import com.arzhiva.domain.storage.StreamingStorageProvider
import com.arzhiva.domain.webdav.LocalWebDavController
import com.arzhiva.domain.webdav.LocalWebDavState
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * Cross-platform (Android + Desktop) RFC 4918 WebDAV server running on `ServerSocket` with
 * per-session bearer path tokens (`/dav/<token>/...`).
 *
 * - Defaults strictly to loopback (`127.0.0.1`) so file managers on the same machine can mount it.
 * - Optional LAN mode (`0.0.0.0`) exposes tokenized URLs on active Wi-Fi interfaces so phones and
 *   desktops can mount each other without cloud round-trips.
 * - Exposes active vault contents (read-only) at `/` and connected read/write sources under `/sources/`.
 */
class SharedLocalWebDavServer(
    private val fileDao: FileDao,
    private val folderDao: FolderDao,
    private val settingsRepository: SettingsRepository,
    private val storageSourceRepository: StorageSourceRepository? = null,
    private val providerRegistry: StorageProviderRegistry? = null,
    private val lanBinding: LocalLanNetworkBinding = LocalLanNetworkBinding.Default
) : LocalWebDavController {

    private val random = SecureRandom()
    private val runningFlag = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    private var workerPool: ExecutorService? = null

    @Volatile
    private var sessionToken: String = generateToken()

    @Volatile
    private var allowLanAccess: Boolean = true

    private val _state = MutableStateFlow(LocalWebDavState(supported = true))
    override val state: StateFlow<LocalWebDavState> = _state.asStateFlow()

    override fun start(port: Int): Boolean = start(port, allowLanAccess)

    @Synchronized
    override fun start(port: Int, allowLan: Boolean): Boolean {
        stop()
        val safePort = if (port in 1024..65535) port else LocalWebDavState.DEFAULT_PORT
        allowLanAccess = allowLan
        return runCatching {
            val bindHost = if (allowLan) "0.0.0.0" else "127.0.0.1"
            val socket = ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(InetAddress.getByName(bindHost), safePort), 32)
            }
            val pool = Executors.newCachedThreadPool { r ->
                Thread(r, "arzhiva-webdav-worker").apply { isDaemon = true }
            }
            serverSocket = socket
            workerPool = pool
            runningFlag.set(true)
            val boundPort = socket.localPort
            acceptThread = Thread({
                while (runningFlag.get() && !socket.isClosed) {
                    val conn = runCatching { socket.accept() }.getOrNull() ?: continue
                    pool.execute { handleSocket(conn) }
                }
            }, "arzhiva-webdav-accept").apply {
                isDaemon = true
                start()
            }
            publishRunningState(boundPort)
            true
        }.getOrElse { err ->
            stop()
            _state.value = LocalWebDavState(
                supported = true,
                running = false,
                port = safePort,
                lanAccessEnabled = allowLanAccess,
                lastError = err.message ?: "Failed to start local WebDAV server"
            )
            false
        }
    }

    @Synchronized
    override fun setLanAccessEnabled(enabled: Boolean) {
        if (allowLanAccess == enabled) return
        val wasRunning = runningFlag.get()
        val currentPort = _state.value.port
        allowLanAccess = enabled
        if (wasRunning) {
            start(currentPort, enabled)
        } else {
            _state.value = _state.value.copy(lanAccessEnabled = enabled)
        }
    }

    @Synchronized
    override fun stop() {
        runningFlag.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { acceptThread?.interrupt() }
        acceptThread = null
        runCatching { workerPool?.shutdownNow() }
        workerPool = null
        val prev = _state.value
        _state.value = prev.copy(
            running = false,
            endpointUrl = null,
            lanUrls = emptyList()
        )
    }

    @Synchronized
    override fun regenerateToken(): String? {
        sessionToken = generateToken()
        if (!runningFlag.get()) return null
        val boundPort = serverSocket?.localPort ?: _state.value.port
        publishRunningState(boundPort)
        return _state.value.endpointUrl
    }

    private fun publishRunningState(port: Int) {
        val basePath = "/dav/$sessionToken/"
        val lanList = if (allowLanAccess) {
            lanBinding.lanAddresses().map { "http://${it.hostAddress}:$port$basePath" }
        } else {
            emptyList()
        }
        _state.value = LocalWebDavState(
            supported = true,
            running = true,
            port = port,
            endpointUrl = "http://127.0.0.1:$port$basePath",
            lanUrls = lanList,
            lanAccessEnabled = allowLanAccess,
            lastError = null
        )
    }

    private fun handleSocket(socket: Socket) {
        socket.use { conn ->
            conn.soTimeout = SOCKET_IO_TIMEOUT_MS
            val rawIn = BufferedInputStream(conn.getInputStream(), 8192)
            val out = conn.getOutputStream()

            val requestLine = readAsciiLine(rawIn) ?: return
            if (requestLine.isBlank()) return
            val parts = requestLine.split(' ', limit = 3)
            if (parts.size < 2) {
                writeStatus(out, 400, "Bad Request")
                return
            }
            val method = parts[0].uppercase(Locale.US)
            val rawPath = extractRawPath(parts[1])

            val headers = LinkedHashMap<String, String>()
            while (true) {
                val line = readAsciiLine(rawIn) ?: break
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon > 0) {
                    val key = line.substring(0, colon).trim().lowercase(Locale.US)
                    val value = line.substring(colon + 1).trim()
                    headers[key] = value
                }
            }

            if (headers["expect"]?.contains("100-continue", ignoreCase = true) == true) {
                out.write("HTTP/1.1 100 Continue\r\n\r\n".toByteArray(StandardCharsets.ISO_8859_1))
                out.flush()
            }

            val bodyStream = createRequestBodyStream(rawIn, headers)
            processRequest(method, rawPath, headers, bodyStream, out)
            runCatching { out.flush() }
        }
    }

    private fun processRequest(
        method: String,
        rawPath: String,
        headers: Map<String, String>,
        bodyStream: InputStream?,
        out: OutputStream
    ) {
        val segments = rawPath.split('/').filter { it.isNotEmpty() }.map(::percentDecodeSegment)
        if (segments.size < 2 || segments[0] != "dav" || !constantTimeEquals(segments[1], sessionToken)) {
            writeStatus(
                out,
                401,
                "Unauthorized",
                mapOf("WWW-Authenticate" to "Bearer realm=\"ARZHIVA WebDAV\"")
            )
            return
        }
        val relSegments = segments.drop(2)
        if (relSegments.any { it == ".." || it.contains('\\') || it.contains('/') }) {
            writeStatus(out, 403, "Forbidden")
            return
        }

        if (method == "OPTIONS") {
            writeStatus(
                out,
                200,
                "OK",
                mapOf(
                    "DAV" to "1",
                    "MS-Author-Via" to "DAV",
                    "Allow" to "OPTIONS, PROPFIND, GET, HEAD, MKCOL, PUT, DELETE, MOVE"
                )
            )
            return
        }

        val isMultiSourcePath = storageSourceRepository != null && relSegments.firstOrNull() == "sources"
        if (isMultiSourcePath) {
            handleMultiSourceRequest(method, relSegments, headers, bodyStream, out)
            return
        }

        when (method) {
            "PUT", "MKCOL", "DELETE", "MOVE", "COPY", "LOCK", "UNLOCK" -> {
                writeStatus(out, 405, "Method Not Allowed")
            }
            "PROPFIND" -> handleVaultPropfind(relSegments, headers, out)
            "GET", "HEAD" -> handleVaultGetOrHead(relSegments, headers, headOnly = method == "HEAD", out = out)
            else -> writeStatus(out, 405, "Method Not Allowed")
        }
    }

    private fun handleVaultPropfind(
        relSegments: List<String>,
        headers: Map<String, String>,
        out: OutputStream
    ) {
        val depth = headers["depth"]?.trim() ?: "1"
        val resolved = runBlocking { resolveVaultNode(relSegments) }
        if (resolved == null) {
            writeStatus(out, 404, "Not Found")
            return
        }
        val entries = mutableListOf<DavPropEntry>()
        val encodedRel = relSegments.joinToString("/") { urlEncodeSegment(it) }
        val baseHref = "/dav/$sessionToken/"
        val selfHref = if (encodedRel.isEmpty()) baseHref else "$baseHref$encodedRel" +
            if (resolved.isDir) "/" else ""

        entries += DavPropEntry(
            href = selfHref,
            displayName = relSegments.lastOrNull() ?: "ARZHIVA Vault",
            isDir = resolved.isDir,
            sizeBytes = resolved.sizeBytes,
            mimeType = resolved.mimeType,
            modifiedAt = resolved.modifiedAt
        )

        if (resolved.isDir && depth != "0") {
            val children = runBlocking { listVaultChildren(resolved.folderId) }
            children.folders.forEach { folder ->
                entries += DavPropEntry(
                    href = "$selfHref${urlEncodeSegment(folder.name)}/",
                    displayName = folder.name,
                    isDir = true,
                    sizeBytes = 0L,
                    mimeType = "httpd/unix-directory",
                    modifiedAt = folder.modifiedAt
                )
            }
            children.files.forEach { file ->
                entries += DavPropEntry(
                    href = "$selfHref${urlEncodeSegment(file.name)}",
                    displayName = file.name,
                    isDir = false,
                    sizeBytes = file.sizeBytes,
                    mimeType = MimeTypes.effective(file.mimeType, file.name),
                    modifiedAt = file.modifiedAt
                )
            }
            if (relSegments.isEmpty() && storageSourceRepository != null) {
                entries += DavPropEntry(
                    href = "${baseHref}sources/",
                    displayName = "sources",
                    isDir = true,
                    sizeBytes = 0L,
                    mimeType = "httpd/unix-directory",
                    modifiedAt = System.currentTimeMillis()
                )
            }
        }
        writeMultistatus(out, entries)
    }

    private fun handleVaultGetOrHead(
        relSegments: List<String>,
        headers: Map<String, String>,
        headOnly: Boolean,
        out: OutputStream
    ) {
        val resolved = runBlocking { resolveVaultNode(relSegments) }
        if (resolved == null) {
            writeStatus(out, 404, "Not Found")
            return
        }
        if (resolved.isDir) {
            val encodedRel = relSegments.joinToString("/") { urlEncodeSegment(it) }
            val baseHref = "/dav/$sessionToken/"
            val selfHref = if (encodedRel.isEmpty()) baseHref else "$baseHref$encodedRel/"
            val parentHref = if (relSegments.isEmpty()) null else {
                val p = relSegments.dropLast(1).joinToString("/") { urlEncodeSegment(it) }
                if (p.isEmpty()) baseHref else "$baseHref$p/"
            }
            val children = runBlocking { listVaultChildren(resolved.folderId) }
            val rows = mutableListOf<HtmlBrowserRow>()
            if (relSegments.isEmpty() && storageSourceRepository != null) {
                rows += HtmlBrowserRow(
                    href = "${baseHref}sources/",
                    name = "Connected Drives & This Device",
                    isDir = true,
                    sizeBytes = 0L
                )
            }
            children.folders.forEach { folder ->
                rows += HtmlBrowserRow(
                    href = "$selfHref${urlEncodeSegment(folder.name)}/",
                    name = folder.name,
                    isDir = true,
                    sizeBytes = 0L
                )
            }
            children.files.forEach { file ->
                rows += HtmlBrowserRow(
                    href = "$selfHref${urlEncodeSegment(file.name)}",
                    name = file.name,
                    isDir = false,
                    sizeBytes = file.sizeBytes
                )
            }
            val title = relSegments.lastOrNull() ?: "ARZHIVA Drive"
            writeHtmlDirectoryPage(
                title = title,
                pathLabel = "/" + relSegments.joinToString("/"),
                parentHref = parentHref,
                rows = rows,
                headOnly = headOnly,
                out = out
            )
            return
        }
        val file = resolved.fileEntity?.localPath?.let(::File)?.takeIf { it.isFile }
        if (file == null) {
            writeStatus(out, 404, "Not Found")
            return
        }
        val mime = MimeTypes.effective(resolved.mimeType, file.name)
        serveLocalFile(file, mime, headers, headOnly, out)
    }

    private fun handleMultiSourceRequest(
        method: String,
        relSegments: List<String>,
        headers: Map<String, String>,
        bodyStream: InputStream?,
        out: OutputStream
    ) {
        val sourceRepo = storageSourceRepository ?: run {
            writeStatus(out, 404, "Not Found")
            return
        }
        val depth = headers["depth"]?.trim() ?: "1"
        val baseHref = "/dav/$sessionToken/sources/"

        if (relSegments.size == 1) {
            if (method == "GET" || method == "HEAD") {
                val sources = runBlocking { sourceRepo.getSources().filter { it.isEnabled } }
                val rows = sources.map { src ->
                    HtmlBrowserRow(
                        href = "$baseHref${urlEncodeSegment(src.id)}/",
                        name = src.displayName,
                        isDir = true,
                        sizeBytes = 0L
                    )
                }
                writeHtmlDirectoryPage(
                    title = "Connected Drives & This Device",
                    pathLabel = "/sources",
                    parentHref = "/dav/$sessionToken/",
                    rows = rows,
                    headOnly = method == "HEAD",
                    out = out
                )
                return
            }
            if (method != "PROPFIND") {
                writeStatus(out, 405, "Method Not Allowed")
                return
            }
            val entries = mutableListOf(
                DavPropEntry(
                    href = baseHref,
                    displayName = "sources",
                    isDir = true,
                    sizeBytes = 0L,
                    mimeType = "httpd/unix-directory",
                    modifiedAt = System.currentTimeMillis()
                )
            )
            if (depth != "0") {
                val sources = runBlocking { sourceRepo.getSources().filter { it.isEnabled } }
                sources.forEach { src ->
                    entries += DavPropEntry(
                        href = "$baseHref${urlEncodeSegment(src.id)}/",
                        displayName = src.displayName,
                        isDir = true,
                        sizeBytes = 0L,
                        mimeType = "httpd/unix-directory",
                        modifiedAt = src.createdAt.takeIf { it > 0L } ?: System.currentTimeMillis()
                    )
                }
            }
            writeMultistatus(out, entries)
            return
        }

        val sourceId = relSegments[1]
        val source = runBlocking { sourceRepo.getSource(sourceId) }
        if (source == null || !source.isEnabled) {
            writeStatus(out, 404, "Not Found")
            return
        }
        val pathInSource = relSegments.drop(2)
        val relPathString = pathInSource.joinToString("/")

        when (method) {
            "PROPFIND" -> handleSourcePropfind(sourceRepo, source, pathInSource, depth, out)
            "MKCOL" -> {
                if (pathInSource.isEmpty()) {
                    writeStatus(out, 405, "Method Not Allowed")
                    return
                }
                val parentPath = resolveSourceDirectoryPath(sourceRepo, source, pathInSource.dropLast(1))
                if (parentPath == null) {
                    writeStatus(out, 409, "Conflict")
                    return
                }
                val dirName = pathInSource.last()
                when (runBlocking { sourceRepo.createFolder(source.id, parentPath, dirName) }) {
                    is AppResult.Success -> writeStatus(out, 201, "Created")
                    is AppResult.Failure -> writeStatus(out, 405, "Method Not Allowed")
                }
            }
            "PUT" -> handleSourcePut(sourceRepo, source, pathInSource, headers, bodyStream, out)
            "DELETE" -> {
                if (pathInSource.isEmpty()) {
                    writeStatus(out, 405, "Method Not Allowed")
                    return
                }
                val targetEntry = resolveSourceEntry(sourceRepo, source, pathInSource)
                if (targetEntry == null) {
                    writeStatus(out, 404, "Not Found")
                    return
                }
                when (runBlocking { sourceRepo.deleteEntry(source.id, targetEntry.path) }) {
                    is AppResult.Success -> writeStatus(out, 204, "No Content")
                    is AppResult.Failure -> writeStatus(out, 404, "Not Found")
                }
            }
            "MOVE" -> handleSourceMove(sourceRepo, source, pathInSource, headers, out)
            "GET", "HEAD" -> handleSourceGetOrHead(sourceRepo, source, pathInSource, headers, method == "HEAD", out)
            else -> writeStatus(out, 405, "Method Not Allowed")
        }
    }

    private fun resolveSourceDirectoryPath(
        sourceRepo: StorageSourceRepository,
        source: StorageSource,
        dirSegments: List<String>
    ): String? {
        if (dirSegments.isEmpty()) return source.rootPath.orEmpty()
        return resolveSourceEntry(sourceRepo, source, dirSegments)
            ?.takeIf { it.isDirectory }
            ?.path
    }

    private fun resolveSourceEntry(
        sourceRepo: StorageSourceRepository,
        source: StorageSource,
        relSegments: List<String>
    ): StorageEntry? {
        if (relSegments.isEmpty()) return null
        var currentPath = ""
        var currentEntry: StorageEntry? = null
        for (segment in relSegments) {
            val listed = (runBlocking { sourceRepo.listEntries(source.id, currentPath) } as? AppResult.Success)?.value
                ?: return null
            val match = listed.firstOrNull { it.name == segment } ?: return null
            currentEntry = match
            currentPath = match.path
        }
        return currentEntry
    }

    private fun handleSourcePropfind(
        sourceRepo: StorageSourceRepository,
        source: StorageSource,
        pathInSource: List<String>,
        depth: String,
        out: OutputStream
    ) {
        val sourceHref = "/dav/$sessionToken/sources/${urlEncodeSegment(source.id)}/"
        val selfEntry: StorageEntry? = if (pathInSource.isEmpty()) {
            null
        } else {
            resolveSourceEntry(sourceRepo, source, pathInSource) ?: run {
                writeStatus(out, 404, "Not Found")
                return
            }
        }

        val isDir = selfEntry?.isDirectory ?: true
        val encodedRel = pathInSource.joinToString("/") { urlEncodeSegment(it) }
        val selfHref = if (encodedRel.isEmpty()) sourceHref else "$sourceHref$encodedRel" + if (isDir) "/" else ""

        val entries = mutableListOf(
            DavPropEntry(
                href = selfHref,
                displayName = selfEntry?.name ?: source.displayName,
                isDir = isDir,
                sizeBytes = selfEntry?.sizeBytes ?: 0L,
                mimeType = selfEntry?.mimeType ?: "httpd/unix-directory",
                modifiedAt = selfEntry?.modifiedAt ?: System.currentTimeMillis()
            )
        )

        if (isDir && depth != "0") {
            val listPath = selfEntry?.path ?: ""
            val listed = runBlocking { sourceRepo.listEntries(source.id, listPath) }
            if (listed is AppResult.Success) {
                listed.value.forEach { child ->
                    entries += DavPropEntry(
                        href = "$selfHref${urlEncodeSegment(child.name)}" + if (child.isDirectory) "/" else "",
                        displayName = child.name,
                        isDir = child.isDirectory,
                        sizeBytes = child.sizeBytes,
                        mimeType = if (child.isDirectory) "httpd/unix-directory" else child.mimeType,
                        modifiedAt = child.modifiedAt
                    )
                }
            }
        }
        writeMultistatus(out, entries)
    }

    private fun handleSourcePut(
        sourceRepo: StorageSourceRepository,
        source: StorageSource,
        pathInSource: List<String>,
        headers: Map<String, String>,
        bodyStream: InputStream?,
        out: OutputStream
    ) {
        if (pathInSource.isEmpty()) {
            writeStatus(out, 405, "Method Not Allowed")
            return
        }
        val parentPath = resolveSourceDirectoryPath(sourceRepo, source, pathInSource.dropLast(1))
        if (parentPath == null) {
            writeStatus(out, 409, "Conflict")
            return
        }
        val streaming = providerRegistry?.providerOf(source.type) as? StreamingStorageProvider
        if (streaming == null) {
            writeStatus(out, 405, "Method Not Allowed")
            return
        }
        val fileName = pathInSource.last()
        val mime = MimeTypes.effective(headers["content-type"], fileName)
        val contentLength = headers["content-length"]?.toLongOrNull() ?: -1L
        val payloadStream = bodyStream ?: ByteArrayInputStream(ByteArray(0))
        val res = runBlocking {
            streaming.writeStream(
                source = source,
                parentPath = parentPath,
                name = fileName,
                mimeType = mime,
                sizeBytes = contentLength,
                input = payloadStream
            )
        }
        when (res) {
            is AppResult.Success -> writeStatus(out, 201, "Created")
            is AppResult.Failure -> writeStatus(out, 500, "Internal Server Error")
        }
    }

    private fun handleSourceMove(
        sourceRepo: StorageSourceRepository,
        source: StorageSource,
        srcPathSegments: List<String>,
        headers: Map<String, String>,
        out: OutputStream
    ) {
        if (srcPathSegments.isEmpty()) {
            writeStatus(out, 405, "Method Not Allowed")
            return
        }
        val srcEntry = resolveSourceEntry(sourceRepo, source, srcPathSegments) ?: run {
            writeStatus(out, 404, "Not Found")
            return
        }
        val destRaw = headers["destination"]?.let(::extractRawPath) ?: run {
            writeStatus(out, 400, "Bad Request")
            return
        }
        val destSegments = destRaw.split('/').filter { it.isNotEmpty() }.map(::percentDecodeSegment)
        if (destSegments.size < 5 ||
            destSegments[0] != "dav" ||
            !constantTimeEquals(destSegments[1], sessionToken) ||
            destSegments[2] != "sources" ||
            destSegments[3] != source.id
        ) {
            writeStatus(out, 403, "Forbidden")
            return
        }
        val destRelSegments = destSegments.drop(4)
        val srcParentSegs = srcPathSegments.dropLast(1)
        val destParentSegs = destRelSegments.dropLast(1)
        val destName = destRelSegments.lastOrNull().orEmpty()
        if (destName.isBlank()) {
            writeStatus(out, 400, "Bad Request")
            return
        }
        val res = runBlocking {
            if (srcParentSegs == destParentSegs) {
                sourceRepo.renameEntry(source.id, srcEntry.path, destName)
            } else {
                val destParentPath = resolveSourceDirectoryPath(sourceRepo, source, destParentSegs)
                    ?: return@runBlocking AppResult.Failure(com.arzhiva.core.common.AppError.NotFound)
                val moved = sourceRepo.moveEntry(source.id, srcEntry.path, destParentPath)
                if (moved is AppResult.Success && moved.value.name != destName) {
                    sourceRepo.renameEntry(source.id, moved.value.path, destName)
                } else {
                    moved
                }
            }
        }
        when (res) {
            is AppResult.Success -> writeStatus(out, 204, "No Content")
            is AppResult.Failure -> writeStatus(out, 409, "Conflict")
        }
    }

    private fun handleSourceGetOrHead(
        sourceRepo: StorageSourceRepository,
        source: StorageSource,
        pathInSource: List<String>,
        headers: Map<String, String>,
        headOnly: Boolean,
        out: OutputStream
    ) {
        val entry = if (pathInSource.isEmpty()) null else resolveSourceEntry(sourceRepo, source, pathInSource)
        if (pathInSource.isNotEmpty() && entry == null) {
            writeStatus(out, 404, "Not Found")
            return
        }
        if (pathInSource.isEmpty() || entry?.isDirectory == true) {
            val sourceHref = "/dav/$sessionToken/sources/${urlEncodeSegment(source.id)}/"
            val encodedRel = pathInSource.joinToString("/") { urlEncodeSegment(it) }
            val selfHref = if (encodedRel.isEmpty()) sourceHref else "$sourceHref$encodedRel/"
            val parentHref = if (pathInSource.isEmpty()) {
                "/dav/$sessionToken/sources/"
            } else {
                val p = pathInSource.dropLast(1).joinToString("/") { urlEncodeSegment(it) }
                if (p.isEmpty()) sourceHref else "$sourceHref$p/"
            }
            val listPath = entry?.path ?: ""
            val listed = (runBlocking { sourceRepo.listEntries(source.id, listPath) } as? AppResult.Success)?.value
                .orEmpty()
                .sortedWith(compareByDescending<StorageEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
            val rows = listed.map { child ->
                HtmlBrowserRow(
                    href = "$selfHref${urlEncodeSegment(child.name)}" + if (child.isDirectory) "/" else "",
                    name = child.name,
                    isDir = child.isDirectory,
                    sizeBytes = child.sizeBytes
                )
            }
            writeHtmlDirectoryPage(
                title = entry?.name ?: source.displayName,
                pathLabel = "/" + (listOf(source.displayName) + pathInSource).joinToString("/"),
                parentHref = parentHref,
                rows = rows,
                headOnly = headOnly,
                out = out
            )
            return
        }
        val fileEntry = entry!!
        val localFile = fileEntry.localPath?.let(::File)?.takeIf { it.isFile }
        val mime = MimeTypes.effective(fileEntry.mimeType, fileEntry.name)
        if (localFile != null) {
            serveLocalFile(localFile, mime, headers, headOnly, out)
            return
        }

        val streaming = providerRegistry?.providerOf(source.type) as? StreamingStorageProvider
        if (streaming == null) {
            writeStatus(out, 404, "Not Found")
            return
        }
        val totalSize = fileEntry.sizeBytes.coerceAtLeast(0L)
        val range = parseByteRange(headers["range"], totalSize)
        if (headers["range"] != null && range == null && totalSize > 0L) {
            writeStatus(out, 416, "Range Not Satisfiable", mapOf("Content-Range" to "bytes */$totalSize"))
            return
        }
        val offset = range?.first ?: 0L
        val length = range?.let { it.second - it.first + 1L } ?: totalSize
        if (headOnly) {
            val extraHeaders = mutableMapOf(
                "Content-Type" to mime,
                "Accept-Ranges" to "bytes",
                "Content-Length" to length.toString(),
                "Last-Modified" to formatHttpDate(fileEntry.modifiedAt)
            )
            if (range != null) {
                extraHeaders["Content-Range"] = "bytes ${range.first}-${range.second}/$totalSize"
                writeStatus(out, 206, "Partial Content", extraHeaders)
            } else {
                writeStatus(out, 200, "OK", extraHeaders)
            }
            return
        }

        val opened = runBlocking { streaming.openReadStream(source, fileEntry, offset) }
        val stream = (opened as? AppResult.Success)?.value ?: run {
            writeStatus(out, 404, "Not Found")
            return
        }
        stream.use { input ->
            val extraHeaders = mutableMapOf(
                "Content-Type" to mime,
                "Accept-Ranges" to "bytes",
                "Last-Modified" to formatHttpDate(entry.modifiedAt)
            )
            if (range != null) {
                extraHeaders["Content-Length"] = length.toString()
                extraHeaders["Content-Range"] = "bytes ${range.first}-${range.second}/$totalSize"
                writeStatus(out, 206, "Partial Content", extraHeaders)
                copyBounded(input, out, length)
            } else if (totalSize > 0L) {
                extraHeaders["Content-Length"] = totalSize.toString()
                writeStatus(out, 200, "OK", extraHeaders)
                copyBounded(input, out, totalSize)
            } else {
                writeStatus(out, 200, "OK", extraHeaders)
                input.copyTo(out, STREAM_BUFFER_SIZE)
            }
        }
    }

    private fun serveLocalFile(
        file: File,
        mimeType: String,
        headers: Map<String, String>,
        headOnly: Boolean,
        out: OutputStream
    ) {
        val total = file.length().coerceAtLeast(0L)
        val range = parseByteRange(headers["range"], total)
        if (headers["range"] != null && range == null && total > 0L) {
            writeStatus(out, 416, "Range Not Satisfiable", mapOf("Content-Range" to "bytes */$total"))
            return
        }
        val offset = range?.first ?: 0L
        val length = range?.let { it.second - it.first + 1L } ?: total
        val respHeaders = mutableMapOf(
            "Content-Type" to mimeType,
            "Accept-Ranges" to "bytes",
            "Content-Length" to length.toString(),
            "Last-Modified" to formatHttpDate(file.lastModified())
        )
        if (range != null) {
            respHeaders["Content-Range"] = "bytes ${range.first}-${range.second}/$total"
            writeStatus(out, 206, "Partial Content", respHeaders)
        } else {
            writeStatus(out, 200, "OK", respHeaders)
        }
        if (headOnly || length == 0L) return

        RandomAccessFile(file, "r").use { raf ->
            raf.seek(offset)
            val buf = ByteArray(STREAM_BUFFER_SIZE)
            var remaining = length
            while (remaining > 0L) {
                val read = raf.read(buf, 0, minOf(buf.size.toLong(), remaining).toInt())
                if (read < 0) break
                out.write(buf, 0, read)
                remaining -= read
            }
        }
    }

    private suspend fun resolveVaultNode(relSegments: List<String>): ResolvedVaultNode? {
        val chatId = settingsRepository.preferences.first().storageChatId
        if (relSegments.isEmpty()) {
            return ResolvedVaultNode(
                isDir = true,
                folderId = null,
                fileEntity = null,
                sizeBytes = 0L,
                mimeType = "httpd/unix-directory",
                modifiedAt = System.currentTimeMillis()
            )
        }
        var currentFolderId: String? = null
        relSegments.dropLast(1).forEach { seg ->
            val next = folderDao.childrenOf(currentFolderId, chatId)
                .firstOrNull { it.trashedAt == null && it.name == seg }
                ?: return null
            currentFolderId = next.id
        }
        val leafName = relSegments.last()
        val folderMatch = folderDao.childrenOf(currentFolderId, chatId)
            .firstOrNull { it.trashedAt == null && it.name == leafName }
        if (folderMatch != null) {
            return ResolvedVaultNode(
                isDir = true,
                folderId = folderMatch.id,
                fileEntity = null,
                sizeBytes = 0L,
                mimeType = "httpd/unix-directory",
                modifiedAt = folderMatch.modifiedAt
            )
        }
        val fileMatch = fileDao.activeFilesInFolder(currentFolderId, chatId)
            .firstOrNull { it.trashedAt == null && it.name == leafName }
            ?: return null
        return ResolvedVaultNode(
            isDir = false,
            folderId = currentFolderId,
            fileEntity = fileMatch,
            sizeBytes = fileMatch.sizeBytes,
            mimeType = fileMatch.mimeType,
            modifiedAt = fileMatch.modifiedAt
        )
    }

    private suspend fun listVaultChildren(folderId: String?): VaultChildren {
        val chatId = settingsRepository.preferences.first().storageChatId
        val folders = folderDao.childrenOf(folderId, chatId)
            .filter { it.trashedAt == null && !it.isHidden && !it.isArchived }
        val files = fileDao.activeFilesInFolder(folderId, chatId)
            .filter { it.trashedAt == null && !it.isHidden && !it.isArchived }
        return VaultChildren(folders = folders, files = files)
    }

    private fun writeMultistatus(out: OutputStream, entries: List<DavPropEntry>) {
        val xml = buildString {
            append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n")
            append("<D:multistatus xmlns:D=\"DAV:\">\n")
            entries.forEach { entry ->
                append("  <D:response>\n")
                append("    <D:href>").append(xmlEscape(entry.href)).append("</D:href>\n")
                append("    <D:propstat>\n")
                append("      <D:prop>\n")
                append("        <D:displayname>").append(xmlEscape(entry.displayName)).append("</D:displayname>\n")
                append("        <D:getlastmodified>").append(formatHttpDate(entry.modifiedAt)).append("</D:getlastmodified>\n")
                if (entry.isDir) {
                    append("        <D:resourcetype><D:collection/></D:resourcetype>\n")
                } else {
                    append("        <D:resourcetype/>\n")
                    append("        <D:getcontentlength>").append(entry.sizeBytes.coerceAtLeast(0L)).append("</D:getcontentlength>\n")
                    append("        <D:getcontenttype>").append(xmlEscape(entry.mimeType)).append("</D:getcontenttype>\n")
                }
                append("      </D:prop>\n")
                append("      <D:status>HTTP/1.1 200 OK</D:status>\n")
                append("    </D:propstat>\n")
                append("  </D:response>\n")
            }
            append("</D:multistatus>\n")
        }.toByteArray(StandardCharsets.UTF_8)

        writeStatus(
            out,
            207,
            "Multi-Status",
            mapOf(
                "Content-Type" to "application/xml; charset=utf-8",
                "Content-Length" to xml.size.toString()
            )
        )
        out.write(xml)
    }

    private fun writeStatus(
        out: OutputStream,
        code: Int,
        reason: String,
        headers: Map<String, String> = emptyMap()
    ) {
        val sb = StringBuilder()
        sb.append("HTTP/1.1 ").append(code).append(' ').append(reason).append("\r\n")
        sb.append("Connection: close\r\n")
        sb.append("Cache-Control: no-store\r\n")
        headers.forEach { (k, v) ->
            sb.append(k).append(": ").append(v).append("\r\n")
        }
        sb.append("\r\n")
        out.write(sb.toString().toByteArray(StandardCharsets.ISO_8859_1))
    }

    private fun createRequestBodyStream(
        rawIn: BufferedInputStream,
        headers: Map<String, String>
    ): InputStream? {
        val transferEncoding = headers["transfer-encoding"].orEmpty()
        if (transferEncoding.contains("chunked", ignoreCase = true)) {
            return ChunkedDecodingInputStream(rawIn)
        }
        val length = headers["content-length"]?.toLongOrNull() ?: return null
        if (length <= 0L) return ByteArrayInputStream(ByteArray(0))
        return BoundedInputStream(rawIn, length)
    }

    private fun copyBounded(input: InputStream, out: OutputStream, bytes: Long) {
        val buf = ByteArray(STREAM_BUFFER_SIZE)
        var remaining = bytes
        while (remaining > 0L) {
            val n = input.read(buf, 0, minOf(buf.size.toLong(), remaining).toInt())
            if (n < 0) break
            out.write(buf, 0, n)
            remaining -= n
        }
    }

    private fun parseByteRange(header: String?, totalSize: Long): Pair<Long, Long>? {
        val raw = header?.trim() ?: return null
        if (!raw.startsWith("bytes=", ignoreCase = true) || totalSize <= 0L) return null
        val spec = raw.substringAfter('=')
            .substringBefore(',')
            .trim()
        val dash = spec.indexOf('-')
        if (dash < 0) return null
        val startPart = spec.substring(0, dash).trim()
        val endPart = spec.substring(dash + 1).trim()
        return if (startPart.isEmpty()) {
            val suffix = endPart.toLongOrNull()?.takeIf { it > 0L } ?: return null
            val start = (totalSize - suffix).coerceAtLeast(0L)
            start to (totalSize - 1L)
        } else {
            val start = startPart.toLongOrNull() ?: return null
            val end = (endPart.toLongOrNull() ?: (totalSize - 1L)).coerceAtMost(totalSize - 1L)
            if (start < 0L || start > end) null else start to end
        }
    }

    private fun extractRawPath(target: String): String {
        val noQuery = target.substringBefore('?')
        return if (noQuery.startsWith("http://", ignoreCase = true) ||
            noQuery.startsWith("https://", ignoreCase = true)
        ) {
            runCatching { URI(noQuery).rawPath }.getOrDefault("/")
        } else {
            noQuery
        }
    }

    private fun readAsciiLine(input: InputStream): String? {
        val baos = ByteArrayOutputStream(128)
        while (true) {
            val b = input.read()
            if (b < 0) {
                return if (baos.size() == 0) null else baos.toString(StandardCharsets.ISO_8859_1.name())
            }
            if (b == '\n'.code) break
            if (b != '\r'.code) baos.write(b)
            if (baos.size() > 16 * 1024) break
        }
        return baos.toString(StandardCharsets.ISO_8859_1.name())
    }

    private fun urlEncodeSegment(segment: String): String =
        URLEncoder.encode(segment, "UTF-8").replace("+", "%20")

    private fun percentDecodeSegment(segment: String): String {
        if (!segment.contains('%')) return segment
        val bytes = ByteArrayOutputStream(segment.length)
        var i = 0
        while (i < segment.length) {
            val c = segment[i]
            if (c == '%' && i + 2 < segment.length) {
                val hex = segment.substring(i + 1, i + 3).toIntOrNull(16)
                if (hex != null) {
                    bytes.write(hex)
                    i += 3
                    continue
                }
            }
            val utf = c.toString().toByteArray(StandardCharsets.UTF_8)
            bytes.write(utf)
            i++
        }
        return bytes.toString(StandardCharsets.UTF_8.name())
    }

    private fun xmlEscape(value: String): String = buildString(value.length) {
        value.forEach { ch ->
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }

    private fun formatHttpDate(epochMs: Long): String {
        val safe = if (epochMs > 0L) epochMs else System.currentTimeMillis()
        val fmt = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.format(Date(safe))
    }

    private fun generateToken(): String {
        val bytes = ByteArray(18)
        random.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    private fun constantTimeEquals(a: String, b: String): Boolean =
        MessageDigest.isEqual(
            a.toByteArray(StandardCharsets.UTF_8),
            b.toByteArray(StandardCharsets.UTF_8)
        )

    private data class ResolvedVaultNode(
        val isDir: Boolean,
        val folderId: String?,
        val fileEntity: FileEntity?,
        val sizeBytes: Long,
        val mimeType: String,
        val modifiedAt: Long
    )

    private data class VaultChildren(
        val folders: List<FolderEntity>,
        val files: List<FileEntity>
    )

    private data class DavPropEntry(
        val href: String,
        val displayName: String,
        val isDir: Boolean,
        val sizeBytes: Long,
        val mimeType: String,
        val modifiedAt: Long
    )

    private class BoundedInputStream(
        private val delegate: InputStream,
        private var remaining: Long
    ) : InputStream() {
        override fun read(): Int {
            if (remaining <= 0L) return -1
            val b = delegate.read()
            if (b >= 0) remaining--
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (remaining <= 0L) return -1
            val toRead = minOf(len.toLong(), remaining).toInt()
            val n = delegate.read(b, off, toRead)
            if (n > 0) remaining -= n
            return n
        }
    }

    private class ChunkedDecodingInputStream(
        private val delegate: InputStream
    ) : InputStream() {
        private var currentChunkRemaining = 0L
        private var finished = false

        override fun read(): Int {
            val single = ByteArray(1)
            val n = read(single, 0, 1)
            return if (n <= 0) -1 else single[0].toInt() and 0xFF
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (finished) return -1
            if (currentChunkRemaining <= 0L) {
                val sizeLine = readChunkLine() ?: run {
                    finished = true
                    return -1
                }
                val chunkSize = sizeLine.substringBefore(';').trim().toLongOrNull(16)
                    ?: throw EOFException("Malformed chunk size: $sizeLine")
                if (chunkSize == 0L) {
                    finished = true
                    return -1
                }
                currentChunkRemaining = chunkSize
            }
            val toRead = minOf(len.toLong(), currentChunkRemaining).toInt()
            val n = delegate.read(b, off, toRead)
            if (n < 0) {
                finished = true
                return -1
            }
            currentChunkRemaining -= n
            if (currentChunkRemaining == 0L) {
                readChunkLine()
            }
            return n
        }

        private fun readChunkLine(): String? {
            val baos = ByteArrayOutputStream(32)
            while (true) {
                val ch = delegate.read()
                if (ch < 0) return if (baos.size() == 0) null else baos.toString(StandardCharsets.ISO_8859_1.name())
                if (ch == '\n'.code) break
                if (ch != '\r'.code) baos.write(ch)
            }
            return baos.toString(StandardCharsets.ISO_8859_1.name())
        }
    }

    private data class HtmlBrowserRow(
        val href: String,
        val name: String,
        val isDir: Boolean,
        val sizeBytes: Long
    )

    private fun writeHtmlDirectoryPage(
        title: String,
        pathLabel: String,
        parentHref: String?,
        rows: List<HtmlBrowserRow>,
        headOnly: Boolean,
        out: OutputStream
    ) {
        val html = buildString {
            append("<!doctype html><html lang=\"en\"><head>")
            append("<meta charset=\"utf-8\">")
            append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
            append("<title>").append(htmlEscape(title)).append(" · ARZHIVA</title>")
            append("<style>")
            append("body{margin:0;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;background:#071317;color:#eef6f8;}")
            append(".wrap{max-width:760px;margin:0 auto;padding:20px 16px 40px;}")
            append(".head{display:flex;align-items:center;justify-content:space-between;gap:12px;margin-bottom:14px;}")
            append(".brand{font-size:13px;letter-spacing:2px;font-weight:700;color:#2dd4bf;}")
            append("h1{margin:4px 0 6px;font-size:22px;word-break:break-word;}")
            append(".path{font-size:13px;color:#8ba7b0;word-break:break-all;margin-bottom:16px;}")
            append(".list{display:flex;flex-direction:column;gap:8px;}")
            append("a.item{display:flex;align-items:center;justify-content:space-between;gap:12px;padding:13px 14px;border-radius:14px;background:#0e2027;border:1px solid #1b3640;color:#eef6f8;text-decoration:none;}")
            append("a.item:hover,a.item:active{background:#142d37;border-color:#2dd4bf;}")
            append(".name{display:flex;align-items:center;gap:10px;min-width:0;font-weight:500;word-break:break-word;}")
            append(".meta{font-size:12px;color:#8ba7b0;white-space:nowrap;}")
            append(".empty{padding:28px;text-align:center;border-radius:14px;background:#0e2027;color:#8ba7b0;border:1px solid #1b3640;}")
            append(".foot{margin-top:22px;font-size:12px;color:#73909a;text-align:center;}")
            append("</style></head><body><div class=\"wrap\">")
            append("<div class=\"head\"><span class=\"brand\">ARZHIVA WEBDAV</span></div>")
            append("<h1>").append(htmlEscape(title)).append("</h1>")
            append("<div class=\"path\">").append(htmlEscape(pathLabel)).append("</div>")
            append("<div class=\"list\">")
            if (parentHref != null) {
                append("<a class=\"item\" href=\"").append(htmlEscape(parentHref)).append("\">")
                append("<span class=\"name\">&#x21B0; Parent folder</span><span class=\"meta\">Up</span></a>")
            }
            if (rows.isEmpty()) {
                append("<div class=\"empty\">This folder is empty.</div>")
            } else {
                rows.forEach { row ->
                    val icon = if (row.isDir) "&#x1F4C1;" else "&#x1F4C4;"
                    val meta = if (row.isDir) "Folder" else formatHumanBytes(row.sizeBytes)
                    append("<a class=\"item\" href=\"").append(htmlEscape(row.href)).append("\">")
                    append("<span class=\"name\">").append(icon).append(' ').append(htmlEscape(row.name)).append("</span>")
                    append("<span class=\"meta\">").append(meta).append("</span></a>")
                }
            }
            append("</div>")
            append("<div class=\"foot\">Browse directly here or mount this exact URL in any WebDAV app.</div>")
            append("</div></body></html>")
        }
        val bytes = html.toByteArray(StandardCharsets.UTF_8)
        val headers = mapOf(
            "Content-Type" to "text/html; charset=utf-8",
            "Content-Length" to bytes.size.toString(),
            "Cache-Control" to "no-store"
        )
        writeStatus(out, 200, "OK", headers)
        if (!headOnly) {
            out.write(bytes)
        }
    }

    private fun htmlEscape(raw: String): String = buildString(raw.length) {
        raw.forEach { ch ->
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                else -> append(ch)
            }
        }
    }

    private fun formatHumanBytes(bytes: Long): String {
        val b = bytes.coerceAtLeast(0L)
        return when {
            b < 1024L -> "$b B"
            b < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", b / 1024.0)
            b < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", b / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", b / (1024.0 * 1024.0 * 1024.0))
        }
    }

    private companion object {
        const val SOCKET_IO_TIMEOUT_MS = 15_000
        const val STREAM_BUFFER_SIZE = 32 * 1024
    }
}
