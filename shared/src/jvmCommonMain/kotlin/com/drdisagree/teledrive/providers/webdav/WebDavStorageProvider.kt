package com.drdisagree.teledrive.providers.webdav

import com.drdisagree.teledrive.core.common.AppError
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.files.MimeTypes
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.storage.SourceCredentialResolver
import com.drdisagree.teledrive.domain.storage.StorageCapabilities
import com.drdisagree.teledrive.domain.storage.StorageContainer
import com.drdisagree.teledrive.domain.storage.StorageDownloadRequest
import com.drdisagree.teledrive.domain.storage.StorageEntry
import com.drdisagree.teledrive.domain.storage.StorageProviderType
import com.drdisagree.teledrive.domain.storage.StorageSource
import com.drdisagree.teledrive.domain.storage.StorageTransferProgress
import com.drdisagree.teledrive.domain.storage.StorageUploadRequest
import com.drdisagree.teledrive.domain.storage.StreamingStorageProvider
import com.drdisagree.teledrive.domain.storage.WebDavCredentialsConfig
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.content.OutgoingContent
import io.ktor.http.isSuccess
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.jvm.javaio.toInputStream
import io.ktor.utils.io.writeFully
import java.io.InputStream
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Base64
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.w3c.dom.Element

/**
 * RFC 4918 WebDAV [StreamingStorageProvider] powered by Ktor OkHttp (supports Nextcloud,
 * ownCloud, Koofr, Synology/QNAP WebDAV, and standard Apache/Nginx WebDAV).
 */
class WebDavStorageProvider(
    private val credentialResolver: SourceCredentialResolver
) : StreamingStorageProvider {

    private val json = Json { ignoreUnknownKeys = true }
    private val client: HttpClient by lazy {
        HttpClient(OkHttp) {
            expectSuccess = false
            install(HttpTimeout) {
                connectTimeoutMillis = 15_000L
                socketTimeoutMillis = 60_000L
            }
        }
    }

    override val type: StorageProviderType = StorageProviderType.WEBDAV

    override val capabilities: StorageCapabilities = StorageCapabilities(
        maxSingleObjectBytes = Long.MAX_VALUE,
        defaultChunkSizeBytes = 64L * 1024 * 1024,
        supportsMultipartChunking = false,
        supportsResumableDownload = true,
        supportsResumableMultipartUpload = false,
        supportsClientSideEncryption = false,
        supportsStreamingPlayback = true,
        supportsServerSideMove = true
    )

    override suspend fun testConnection(source: StorageSource): AppResult<Unit> =
        when (val res = listEntries(source, "")) {
            is AppResult.Success -> AppResult.Success(Unit)
            is AppResult.Failure -> res
        }

    override suspend fun listContainers(): AppResult<List<StorageContainer>> = AppResult.Success(emptyList())

    override suspend fun createContainer(name: String): AppResult<StorageContainer> =
        AppResult.Failure(AppError.UnsupportedOperation("Create WebDAV folder inside a source"))

    override suspend fun listEntries(
        source: StorageSource,
        path: String
    ): AppResult<List<StorageEntry>> = withContext(Dispatchers.IO) {
        val config = loadConfig(source) ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired)
        val relPath = path.ifBlank { config.rootPath }.trim('/')
        val url = buildUrl(config.baseUrl, relPath, trailingSlash = true)
        val res = client.request(url) {
            method = HttpMethod("PROPFIND")
            header("Depth", "1")
            applyAuth(config)?.let { header(HttpHeaders.Authorization, it) }
            setBody(object : OutgoingContent.ByteArrayContent() {
                override val contentType: ContentType = ContentType.Application.Xml
                override fun bytes(): ByteArray = PROPFIND_BODY
            })
        }
        if (!res.status.isSuccess() && res.status.value != 207) {
            return@withContext AppResult.Failure(
                if (res.status.value == 401 || res.status.value == 403) {
                    AppError.AuthenticationFailed("WebDAV auth failed (${res.status.value})")
                } else {
                    AppError.TransferFailed("WebDAV PROPFIND failed (${res.status.value})")
                }
            )
        }
        val xml = res.bodyAsText()
        AppResult.Success(parsePropfindXml(source.id, config.baseUrl, relPath, xml))
    }

    override suspend fun createFolder(
        source: StorageSource,
        parentPath: String,
        name: String
    ): AppResult<StorageEntry> = withContext(Dispatchers.IO) {
        val config = loadConfig(source) ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired)
        val newRel = joinRel(parentPath.ifBlank { config.rootPath }, name)
        val res = client.request(buildUrl(config.baseUrl, newRel, trailingSlash = true)) {
            method = HttpMethod("MKCOL")
            applyAuth(config)?.let { header(HttpHeaders.Authorization, it) }
        }
        if (!res.status.isSuccess() && res.status.value != 201) {
            return@withContext AppResult.Failure(AppError.TransferFailed("WebDAV MKCOL failed (${res.status.value})"))
        }
        AppResult.Success(
            StorageEntry(
                entryId = "${source.id}::$newRel",
                sourceId = source.id,
                sourceType = StorageProviderType.WEBDAV,
                parentPath = parentPath,
                path = newRel,
                name = name.trim('/'),
                isDirectory = true,
                sizeBytes = 0L,
                mimeType = "inode/directory",
                modifiedAt = System.currentTimeMillis(),
                remoteObjectId = newRel
            )
        )
    }

    override suspend fun renameEntry(
        source: StorageSource,
        path: String,
        newName: String
    ): AppResult<StorageEntry> {
        val parent = path.trim('/').substringBeforeLast('/', "")
        val targetRel = joinRel(parent, newName)
        return moveInternal(source, path, targetRel, parent, newName)
    }

    override suspend fun moveEntry(
        source: StorageSource,
        sourcePath: String,
        targetParentPath: String
    ): AppResult<StorageEntry> {
        val name = sourcePath.trim('/').substringAfterLast('/')
        val targetRel = joinRel(targetParentPath, name)
        return moveInternal(source, sourcePath, targetRel, targetParentPath, name)
    }

    private suspend fun moveInternal(
        source: StorageSource,
        sourcePath: String,
        targetRel: String,
        parentPath: String,
        name: String
    ): AppResult<StorageEntry> = withContext(Dispatchers.IO) {
        val config = loadConfig(source) ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired)
        val srcUrl = buildUrl(config.baseUrl, sourcePath.trim('/'), trailingSlash = false)
        val dstUrl = buildUrl(config.baseUrl, targetRel, trailingSlash = false)
        val res = client.request(srcUrl) {
            method = HttpMethod("MOVE")
            header("Destination", dstUrl)
            header("Overwrite", "T")
            applyAuth(config)?.let { header(HttpHeaders.Authorization, it) }
        }
        if (!res.status.isSuccess()) {
            return@withContext AppResult.Failure(AppError.TransferFailed("WebDAV MOVE failed (${res.status.value})"))
        }
        val mime = MimeTypes.fromFileName(name)
        AppResult.Success(
            StorageEntry(
                entryId = "${source.id}::$targetRel",
                sourceId = source.id,
                sourceType = StorageProviderType.WEBDAV,
                parentPath = parentPath,
                path = targetRel,
                name = name,
                isDirectory = false,
                sizeBytes = 0L,
                mimeType = mime,
                category = FileCategory.fromMimeType(mime),
                modifiedAt = System.currentTimeMillis(),
                remoteObjectId = targetRel
            )
        )
    }

    override suspend fun deleteEntry(source: StorageSource, path: String): AppResult<Unit> =
        withContext(Dispatchers.IO) {
            val config = loadConfig(source) ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired)
            val res = client.request(buildUrl(config.baseUrl, path.trim('/'), trailingSlash = false)) {
                method = HttpMethod.Delete
                applyAuth(config)?.let { header(HttpHeaders.Authorization, it) }
            }
            if (res.status.isSuccess() || res.status.value == 204) {
                AppResult.Success(Unit)
            } else {
                AppResult.Failure(AppError.TransferFailed("WebDAV DELETE failed (${res.status.value})"))
            }
        }

    override suspend fun openReadStream(
        source: StorageSource,
        entry: StorageEntry,
        offset: Long
    ): AppResult<InputStream> = withContext(Dispatchers.IO) {
        val config = loadConfig(source) ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired)
        val res = client.request(buildUrl(config.baseUrl, entry.path.trim('/'), trailingSlash = false)) {
            method = HttpMethod.Get
            applyAuth(config)?.let { header(HttpHeaders.Authorization, it) }
            if (offset > 0L) header(HttpHeaders.Range, "bytes=$offset-")
        }
        if (!res.status.isSuccess()) {
            return@withContext AppResult.Failure(AppError.TransferFailed("WebDAV GET failed (${res.status.value})"))
        }
        AppResult.Success(res.bodyAsChannel().toInputStream())
    }

    override suspend fun writeStream(
        source: StorageSource,
        parentPath: String,
        name: String,
        mimeType: String,
        sizeBytes: Long,
        input: InputStream,
        onProgress: (Long) -> Unit
    ): AppResult<StorageEntry> = withContext(Dispatchers.IO) {
        val config = loadConfig(source) ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired)
        val rel = joinRel(parentPath.ifBlank { config.rootPath }, name)
        val bytes = input.readBytes()
        onProgress(bytes.size.toLong())
        val res = client.request(buildUrl(config.baseUrl, rel, trailingSlash = false)) {
            method = HttpMethod.Put
            applyAuth(config)?.let { header(HttpHeaders.Authorization, it) }
            val ct = runCatching { ContentType.parse(mimeType) }.getOrNull() ?: ContentType.Application.OctetStream
            setBody(object : OutgoingContent.WriteChannelContent() {
                override val contentType: ContentType = ct
                override val contentLength: Long = bytes.size.toLong()
                override suspend fun writeTo(channel: ByteWriteChannel) {
                    channel.writeFully(bytes, 0, bytes.size)
                }
            })
        }
        if (!res.status.isSuccess() && res.status.value != 201 && res.status.value != 204) {
            return@withContext AppResult.Failure(AppError.TransferFailed("WebDAV PUT failed (${res.status.value})"))
        }
        val mime = mimeType.ifBlank { MimeTypes.fromFileName(name) }
        AppResult.Success(
            StorageEntry(
                entryId = "${source.id}::$rel",
                sourceId = source.id,
                sourceType = StorageProviderType.WEBDAV,
                parentPath = parentPath,
                path = rel,
                name = name,
                isDirectory = false,
                sizeBytes = bytes.size.toLong(),
                mimeType = mime,
                category = FileCategory.fromMimeType(mime),
                modifiedAt = System.currentTimeMillis(),
                remoteObjectId = rel
            )
        )
    }

    override fun upload(request: StorageUploadRequest): Flow<StorageTransferProgress> = emptyFlow()
    override fun download(request: StorageDownloadRequest): Flow<StorageTransferProgress> = emptyFlow()
    override suspend fun delete(containerId: String, objectId: String) = AppResult.Failure(AppError.UnsupportedOperation())
    override suspend fun move(containerId: String, objectId: String, destinationFolderId: String?) = AppResult.Failure(AppError.UnsupportedOperation())
    override suspend fun verifyIntegrity(containerId: String, objectId: String, expectedSha256: String) = AppResult.Success(false)

    private suspend fun loadConfig(source: StorageSource): WebDavCredentialsConfig? {
        val raw = credentialResolver.getDecryptedSecret(source) ?: return null
        return runCatching { json.decodeFromString<WebDavCredentialsConfig>(raw) }.getOrNull()
    }

    private fun applyAuth(config: WebDavCredentialsConfig): String? {
        if (config.username.isBlank() && config.password.isBlank()) return null
        val token = Base64.getEncoder()
            .encodeToString("${config.username}:${config.password}".toByteArray(StandardCharsets.UTF_8))
        return "Basic $token"
    }

    private fun buildUrl(baseUrl: String, relPath: String, trailingSlash: Boolean): String {
        val base = baseUrl.trimEnd('/')
        val cleanRel = relPath.trim('/')
        if (cleanRel.isEmpty()) return if (trailingSlash) "$base/" else base
        val encodedRel = cleanRel.split("/").joinToString("/") { seg ->
            URLEncoder.encode(seg, StandardCharsets.UTF_8.name()).replace("+", "%20")
        }
        return if (trailingSlash) "$base/$encodedRel/" else "$base/$encodedRel"
    }

    private fun joinRel(parent: String, child: String): String {
        val p = parent.trim('/')
        val c = child.trim('/')
        return if (p.isEmpty()) c else "$p/$c"
    }

    private fun parsePropfindXml(
        sourceId: String,
        baseUrl: String,
        currentRelPath: String,
        xml: String
    ): List<StorageEntry> {
        if (xml.isBlank()) return emptyList()
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val doc = factory.newDocumentBuilder().parse(xml.byteInputStream(StandardCharsets.UTF_8))
        val basePath = runCatching { URI(baseUrl.trimEnd('/')).path.orEmpty().trim('/') }.getOrDefault("")
        val requestRel = currentRelPath.trim('/')

        val responses = doc.getElementsByTagNameNS("*", "response")
        val entries = mutableListOf<StorageEntry>()
        for (i in 0 until responses.length) {
            val resp = responses.item(i) as? Element ?: continue
            val hrefRaw = resp.localText("href") ?: continue
            val hrefPath = runCatching {
                val p = if (hrefRaw.startsWith("http")) URI(hrefRaw).rawPath else hrefRaw
                URLDecoder.decode(p.orEmpty(), StandardCharsets.UTF_8.name()).trim('/')
            }.getOrDefault("").trim('/')

            val rel = if (basePath.isNotEmpty() && hrefPath.startsWith(basePath)) {
                hrefPath.removePrefix(basePath).trim('/')
            } else {
                hrefPath
            }
            if (rel == requestRel) continue // Skip self entry

            val isDir = resp.getElementsByTagNameNS("*", "collection").length > 0 || hrefRaw.endsWith("/")
            val name = rel.substringAfterLast('/').ifBlank { continue }
            val size = resp.localText("getcontentlength")?.toLongOrNull() ?: 0L
            val modifiedAt = resp.localText("getlastmodified")?.let {
                runCatching { ZonedDateTime.parse(it, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }
                    .getOrNull()
            } ?: 0L
            val mime = if (isDir) "inode/directory" else (resp.localText("getcontenttype") ?: MimeTypes.fromFileName(name))
            entries.add(
                StorageEntry(
                    entryId = "$sourceId::$rel",
                    sourceId = sourceId,
                    sourceType = StorageProviderType.WEBDAV,
                    parentPath = requestRel,
                    path = rel,
                    name = name,
                    isDirectory = isDir,
                    sizeBytes = size,
                    mimeType = mime,
                    category = FileCategory.fromMimeType(mime),
                    modifiedAt = modifiedAt,
                    remoteObjectId = rel
                )
            )
        }
        return entries.sortedWith(compareBy<StorageEntry>({ !it.isDirectory }, { it.name.lowercase() }))
    }

    private fun Element.localText(localName: String): String? =
        getElementsByTagNameNS("*", localName).item(0)?.textContent?.trim()

    companion object {
        private val PROPFIND_BODY = """
            <?xml version="1.0" encoding="utf-8"?>
            <d:propfind xmlns:d="DAV:">
              <d:prop>
                <d:resourcetype/>
                <d:getcontentlength/>
                <d:getcontenttype/>
                <d:getlastmodified/>
              </d:prop>
            </d:propfind>
        """.trimIndent().toByteArray(StandardCharsets.UTF_8)
    }
}
