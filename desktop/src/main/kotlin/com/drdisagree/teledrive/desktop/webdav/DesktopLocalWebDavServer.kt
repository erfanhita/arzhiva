package com.drdisagree.teledrive.desktop.webdav

import com.drdisagree.teledrive.data.local.dao.FileDao
import com.drdisagree.teledrive.data.local.dao.FolderDao
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.FolderEntity
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.webdav.LocalWebDavController
import com.drdisagree.teledrive.domain.webdav.LocalWebDavState
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.io.RandomAccessFile
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * Localhost-only read-only WebDAV bridge adapted from `caamer20/Telegram-Drive` (`WEBDAV_GUIDE.md`)
 * and `Hilbras/OmniCloud` (`apps/api/src/webdav/`). Exposes the active vault's folder tree and
 * locally cached/unencrypted files over `http://127.0.0.1:<port>/dav/<token>/`.
 */
class DesktopLocalWebDavServer(
    private val fileDao: FileDao,
    private val folderDao: FolderDao,
    private val settingsRepository: SettingsRepository
) : LocalWebDavController {

    private val _state = MutableStateFlow(LocalWebDavState(supported = true))
    override val state: StateFlow<LocalWebDavState> = _state.asStateFlow()

    private val random = SecureRandom()
    private var server: HttpServer? = null
    private var activeToken: String = generateSecretToken()
    private var activeTokenHash: ByteArray = sha256(activeToken)

    @Synchronized
    override fun start(port: Int): Boolean {
        if (port !in MIN_PORT..MAX_PORT) {
            _state.value = _state.value.copy(
                running = false,
                lastError = "Port must be between $MIN_PORT and $MAX_PORT"
            )
            return false
        }
        stopServerInternal()
        return try {
            val http = HttpServer.create(InetSocketAddress(LOOPBACK_HOST, port), 0)
            http.executor = Executors.newCachedThreadPool()
            http.createContext(DAV_PREFIX) { exchange -> handleExchange(exchange) }
            http.start()
            server = http
            val boundPort = http.address.port
            _state.value = LocalWebDavState(
                supported = true,
                running = true,
                port = boundPort,
                endpointUrl = "http://$LOOPBACK_HOST:$boundPort$DAV_PREFIX$activeToken/",
                lastError = null
            )
            true
        } catch (t: Throwable) {
            _state.value = _state.value.copy(
                running = false,
                endpointUrl = null,
                lastError = t.message ?: "Failed to bind WebDAV on 127.0.0.1:$port"
            )
            false
        }
    }

    @Synchronized
    override fun stop() {
        stopServerInternal()
        _state.value = _state.value.copy(
            running = false,
            endpointUrl = null,
            lastError = null
        )
    }

    @Synchronized
    override fun regenerateToken(): String {
        activeToken = generateSecretToken()
        activeTokenHash = sha256(activeToken)
        val current = _state.value
        val url = if (current.running) {
            "http://$LOOPBACK_HOST:${current.port}$DAV_PREFIX$activeToken/"
        } else {
            null
        }
        _state.value = current.copy(endpointUrl = url)
        return activeToken
    }

    private fun stopServerInternal() {
        server?.stop(0)
        server = null
    }

    private fun handleExchange(exchange: HttpExchange) {
        try {
            val rawPath = exchange.requestURI.rawPath ?: "/"
            val subPath = extractAuthenticatedSubPath(rawPath)
            if (subPath == null) {
                sendText(exchange, 401, "Unauthorized")
                return
            }

            when (exchange.requestMethod.uppercase()) {
                "OPTIONS" -> {
                    exchange.responseHeaders.set("DAV", "1")
                    exchange.responseHeaders.set("Allow", "OPTIONS, PROPFIND, GET, HEAD")
                    exchange.sendResponseHeaders(200, -1)
                }
                "PROPFIND" -> handlePropFind(exchange, subPath)
                "GET" -> handleGet(exchange, subPath, headOnly = false)
                "HEAD" -> handleGet(exchange, subPath, headOnly = true)
                else -> sendText(exchange, 405, "Read-only WebDAV vault: write methods are disabled")
            }
        } catch (t: Throwable) {
            runCatching { sendText(exchange, 500, t.message ?: "Internal server error") }
        } finally {
            exchange.close()
        }
    }

    private fun extractAuthenticatedSubPath(rawPath: String): String? {
        if (!rawPath.startsWith(DAV_PREFIX)) return null
        val rest = rawPath.removePrefix(DAV_PREFIX)
        val slash = rest.indexOf('/')
        val token = if (slash < 0) rest else rest.substring(0, slash)
        if (token.isEmpty() || !MessageDigest.isEqual(sha256(token), activeTokenHash)) {
            return null
        }
        val sub = if (slash < 0) "" else rest.substring(slash + 1)
        return sub.trim('/')
    }

    private fun handlePropFind(exchange: HttpExchange, subPath: String) {
        val depth = exchange.requestHeaders.getFirst("Depth") ?: "1"
        val resolved = resolvePath(subPath)
        if (resolved == null) {
            sendText(exchange, 404, "Not found")
            return
        }

        val entries = mutableListOf<String>()
        val baseHref = "$DAV_PREFIX$activeToken"
        when (resolved) {
            is ResolvedTarget.Folder -> {
                val folderHref = if (subPath.isEmpty()) "$baseHref/" else "$baseHref/${encodePath(subPath)}/"
                entries += propCollectionXml(
                    href = folderHref,
                    displayName = resolved.folder?.name ?: "ARZHIVA",
                    modifiedAt = resolved.folder?.modifiedAt ?: System.currentTimeMillis()
                )
                if (depth != "0") {
                    val (childFolders, childFiles) = listChildren(resolved.folder?.id)
                    for (folder in childFolders) {
                        val childSub = if (subPath.isEmpty()) folder.name else "$subPath/${folder.name}"
                        entries += propCollectionXml(
                            href = "$baseHref/${encodePath(childSub)}/",
                            displayName = folder.name,
                            modifiedAt = folder.modifiedAt
                        )
                    }
                    for (file in childFiles) {
                        val childSub = if (subPath.isEmpty()) file.name else "$subPath/${file.name}"
                        entries += propFileXml(
                            href = "$baseHref/${encodePath(childSub)}",
                            file = file
                        )
                    }
                }
            }
            is ResolvedTarget.VaultFile -> {
                entries += propFileXml(
                    href = "$baseHref/${encodePath(subPath)}",
                    file = resolved.file
                )
            }
        }

        val xml = buildString {
            append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n")
            append("<D:multistatus xmlns:D=\"DAV:\">\n")
            entries.forEach { append(it) }
            append("</D:multistatus>")
        }
        val bytes = xml.toByteArray(StandardCharsets.UTF_8)
        exchange.responseHeaders.set("Content-Type", "application/xml; charset=utf-8")
        exchange.sendResponseHeaders(207, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    private fun handleGet(exchange: HttpExchange, subPath: String, headOnly: Boolean) {
        val target = resolvePath(subPath) as? ResolvedTarget.VaultFile
        if (target == null) {
            sendText(exchange, 404, "File not found")
            return
        }
        val entity = target.file
        if (entity.isEncrypted) {
            sendText(exchange, 423, "File is client-side encrypted; decrypt via ARZHIVA first")
            return
        }
        val localFile = entity.localPath?.let { File(it) }?.takeIf { it.isFile && it.canRead() }
        if (localFile == null) {
            sendText(exchange, 404, "Local cached copy unavailable; download inside ARZHIVA first")
            return
        }

        val length = localFile.length()
        exchange.responseHeaders.set("Accept-Ranges", "bytes")
        exchange.responseHeaders.set("Content-Type", entity.mimeType.ifBlank { "application/octet-stream" })

        val rangeHeader = exchange.requestHeaders.getFirst("Range")
        val byteRange = parseByteRange(rangeHeader, length)
        if (rangeHeader != null && byteRange == null) {
            exchange.responseHeaders.set("Content-Range", "bytes */$length")
            exchange.sendResponseHeaders(416, -1)
            return
        }

        val start = byteRange?.first ?: 0L
        val end = byteRange?.second ?: (length - 1L).coerceAtLeast(0L)
        val contentLength = if (length == 0L) 0L else (end - start + 1L)

        if (byteRange != null) {
            exchange.responseHeaders.set("Content-Range", "bytes $start-$end/$length")
        }
        val status = if (byteRange != null) 206 else 200
        if (headOnly) {
            exchange.responseHeaders.set("Content-Length", contentLength.toString())
            exchange.sendResponseHeaders(status, -1)
            return
        }

        exchange.sendResponseHeaders(status, contentLength)
        if (contentLength <= 0L) return

        RandomAccessFile(localFile, "r").use { raf ->
            raf.seek(start)
            val buffer = ByteArray(IO_BUFFER_SIZE)
            var remaining = contentLength
            exchange.responseBody.use { out ->
                while (remaining > 0L) {
                    val read = raf.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                    if (read <= 0) break
                    out.write(buffer, 0, read)
                    remaining -= read
                }
            }
        }
    }

    private sealed interface ResolvedTarget {
        data class Folder(val folder: FolderEntity?) : ResolvedTarget
        data class VaultFile(val file: FileEntity) : ResolvedTarget
    }

    private fun resolvePath(subPath: String): ResolvedTarget? = runBlocking {
        val chatId = settingsRepository.preferences.first().storageChatId
        if (subPath.isBlank()) return@runBlocking ResolvedTarget.Folder(null)
        val segments = subPath.split('/')
            .filter { it.isNotEmpty() }
            .map { URLDecoder.decode(it, StandardCharsets.UTF_8) }

        var parentId: String? = null
        for (i in segments.indices) {
            val seg = segments[i]
            val folders = folderDao.childrenOf(parentId, chatId)
                .filter { !it.isHidden && it.trashedAt == null }
            val matchedFolder = folders.firstOrNull { it.name.equals(seg, ignoreCase = false) }
            if (matchedFolder != null) {
                if (i == segments.lastIndex) return@runBlocking ResolvedTarget.Folder(matchedFolder)
                parentId = matchedFolder.id
                continue
            }
            if (i == segments.lastIndex) {
                val files = fileDao.activeFilesInFolder(parentId, chatId)
                val matchedFile = files.firstOrNull { it.name.equals(seg, ignoreCase = false) }
                if (matchedFile != null) return@runBlocking ResolvedTarget.VaultFile(matchedFile)
            }
            return@runBlocking null
        }
        null
    }

    private fun listChildren(folderId: String?): Pair<List<FolderEntity>, List<FileEntity>> = runBlocking {
        val chatId = settingsRepository.preferences.first().storageChatId
        val folders = folderDao.childrenOf(folderId, chatId)
            .filter { !it.isHidden && it.trashedAt == null }
        val files = fileDao.activeFilesInFolder(folderId, chatId)
        folders to files
    }

    private fun propCollectionXml(href: String, displayName: String, modifiedAt: Long): String = buildString {
        append("  <D:response>\n")
        append("    <D:href>").append(xmlEscape(href)).append("</D:href>\n")
        append("    <D:propstat>\n")
        append("      <D:prop>\n")
        append("        <D:displayname>").append(xmlEscape(displayName)).append("</D:displayname>\n")
        append("        <D:resourcetype><D:collection/></D:resourcetype>\n")
        append("        <D:getlastmodified>").append(httpDate(modifiedAt)).append("</D:getlastmodified>\n")
        append("      </D:prop>\n")
        append("      <D:status>HTTP/1.1 200 OK</D:status>\n")
        append("    </D:propstat>\n")
        append("  </D:response>\n")
    }

    private fun propFileXml(href: String, file: FileEntity): String = buildString {
        append("  <D:response>\n")
        append("    <D:href>").append(xmlEscape(href)).append("</D:href>\n")
        append("    <D:propstat>\n")
        append("      <D:prop>\n")
        append("        <D:displayname>").append(xmlEscape(file.name)).append("</D:displayname>\n")
        append("        <D:resourcetype/>\n")
        append("        <D:getcontentlength>").append(file.sizeBytes.coerceAtLeast(0L)).append("</D:getcontentlength>\n")
        append("        <D:getcontenttype>").append(xmlEscape(file.mimeType.ifBlank { "application/octet-stream" })).append("</D:getcontenttype>\n")
        append("        <D:getlastmodified>").append(httpDate(file.modifiedAt)).append("</D:getlastmodified>\n")
        append("      </D:prop>\n")
        append("      <D:status>HTTP/1.1 200 OK</D:status>\n")
        append("    </D:propstat>\n")
        append("  </D:response>\n")
    }

    private fun sendText(exchange: HttpExchange, status: Int, body: String) {
        val bytes = body.toByteArray(StandardCharsets.UTF_8)
        exchange.responseHeaders.set("Content-Type", "text/plain; charset=utf-8")
        exchange.sendResponseHeaders(status, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    private fun generateSecretToken(): String {
        val bytes = ByteArray(18)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun sha256(value: String): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray(StandardCharsets.UTF_8))

    private fun encodePath(subPath: String): String =
        subPath.split('/')
            .filter { it.isNotEmpty() }
            .joinToString("/") { URLEncoder.encode(it, StandardCharsets.UTF_8).replace("+", "%20") }

    private fun xmlEscape(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun httpDate(millis: Long): String =
        DateTimeFormatter.RFC_1123_DATE_TIME.format(
            Instant.ofEpochMilli(millis.coerceAtLeast(0L)).atZone(ZoneOffset.UTC)
        )

    private fun parseByteRange(header: String?, totalLength: Long): Pair<Long, Long>? {
        if (header.isNullOrBlank() || totalLength <= 0L) return null
        if (!header.startsWith("bytes=")) return null
        val spec = header.removePrefix("bytes=").substringBefore(',').trim()
        val parts = spec.split('-', limit = 2)
        if (parts.size != 2) return null
        val start = parts[0].toLongOrNull() ?: return null
        val end = parts[1].toLongOrNull() ?: (totalLength - 1L)
        if (start < 0L || start >= totalLength || end < start) return null
        return start to minOf(end, totalLength - 1L)
    }

    private companion object {
        const val LOOPBACK_HOST = "127.0.0.1"
        const val DAV_PREFIX = "/dav/"
        const val MIN_PORT = 1024
        const val MAX_PORT = 65535
        const val IO_BUFFER_SIZE = 32 * 1024
    }
}
