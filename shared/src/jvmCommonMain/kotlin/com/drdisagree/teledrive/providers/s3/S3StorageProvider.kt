package com.drdisagree.teledrive.providers.s3

import com.drdisagree.teledrive.core.common.AppError
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.files.MimeTypes
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.storage.S3CredentialsConfig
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
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.w3c.dom.Element

/**
 * Lightweight Ktor + AWS SigV4 [StreamingStorageProvider] supporting AWS S3, Cloudflare R2,
 * Backblaze B2, MinIO, ArvanCloud, and any S3-compatible object storage.
 */
class S3StorageProvider(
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

    override val type: StorageProviderType = StorageProviderType.S3

    override val capabilities: StorageCapabilities = StorageCapabilities(
        maxSingleObjectBytes = 5L * 1024 * 1024 * 1024,
        defaultChunkSizeBytes = 64L * 1024 * 1024,
        supportsMultipartChunking = true,
        supportsResumableDownload = true,
        supportsResumableMultipartUpload = true,
        supportsClientSideEncryption = false,
        supportsStreamingPlayback = true,
        supportsServerSideMove = false
    )

    override suspend fun testConnection(source: StorageSource): AppResult<Unit> =
        when (val res = listEntries(source, "")) {
            is AppResult.Success -> AppResult.Success(Unit)
            is AppResult.Failure -> res
        }

    override suspend fun listContainers(): AppResult<List<StorageContainer>> =
        AppResult.Success(emptyList())

    override suspend fun createContainer(name: String): AppResult<StorageContainer> =
        AppResult.Failure(AppError.UnsupportedOperation("Create bucket from your S3 provider console"))

    override suspend fun listEntries(
        source: StorageSource,
        path: String
    ): AppResult<List<StorageEntry>> = withContext(Dispatchers.IO) {
        val config = loadConfig(source) ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired)
        val prefix = normalizePrefix(config.basePrefix, path)
        val query = linkedMapOf(
            "delimiter" to "/",
            "list-type" to "2"
        ).apply {
            if (prefix.isNotEmpty()) put("prefix", prefix)
        }
        val response = signedRequest(
            config = config,
            method = HttpMethod.Get,
            objectKey = "",
            queryParams = query
        )
        if (!response.status.isSuccess()) {
            return@withContext AppResult.Failure(
                if (response.status.value == 401 || response.status.value == 403) {
                    AppError.AuthenticationFailed("S3 returned ${response.status.value}")
                } else {
                    AppError.TransferFailed("S3 list failed (${response.status.value})")
                }
            )
        }
        val xml = response.bodyAsText()
        AppResult.Success(parseListXml(source.id, prefix, xml))
    }

    override suspend fun createFolder(
        source: StorageSource,
        parentPath: String,
        name: String
    ): AppResult<StorageEntry> = withContext(Dispatchers.IO) {
        val config = loadConfig(source) ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired)
        val folderKey = buildKey(config.basePrefix, parentPath, name).trimEnd('/') + "/"
        val res = signedRequest(
            config = config,
            method = HttpMethod.Put,
            objectKey = folderKey,
            payloadBytes = ByteArray(0)
        )
        if (!res.status.isSuccess()) {
            return@withContext AppResult.Failure(AppError.TransferFailed("Create folder failed (${res.status.value})"))
        }
        AppResult.Success(
            StorageEntry(
                entryId = "${source.id}::$folderKey",
                sourceId = source.id,
                sourceType = StorageProviderType.S3,
                parentPath = parentPath,
                path = folderKey,
                name = name.trim('/'),
                isDirectory = true,
                sizeBytes = 0L,
                mimeType = "inode/directory",
                modifiedAt = System.currentTimeMillis(),
                remoteObjectId = folderKey
            )
        )
    }

    override suspend fun renameEntry(
        source: StorageSource,
        path: String,
        newName: String
    ): AppResult<StorageEntry> {
        val parent = path.trimEnd('/').substringBeforeLast('/', "")
        val destKey = if (parent.isBlank()) newName else "$parent/$newName"
        return copyAndDelete(source, path, destKey, parent, newName)
    }

    override suspend fun moveEntry(
        source: StorageSource,
        sourcePath: String,
        targetParentPath: String
    ): AppResult<StorageEntry> {
        val name = sourcePath.trimEnd('/').substringAfterLast('/')
        val destKey = if (targetParentPath.isBlank()) name else "${targetParentPath.trimEnd('/')}/$name"
        return copyAndDelete(source, sourcePath, destKey, targetParentPath, name)
    }

    private suspend fun copyAndDelete(
        source: StorageSource,
        sourceKey: String,
        destKey: String,
        parentPath: String,
        name: String
    ): AppResult<StorageEntry> = withContext(Dispatchers.IO) {
        val config = loadConfig(source) ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired)
        val encodedSource = "/${config.bucket}/${urlEncodePath(sourceKey.trimStart('/'))}"
        val copyRes = signedRequest(
            config = config,
            method = HttpMethod.Put,
            objectKey = destKey,
            extraHeaders = mapOf("x-amz-copy-source" to encodedSource)
        )
        if (!copyRes.status.isSuccess()) {
            return@withContext AppResult.Failure(AppError.TransferFailed("S3 copy failed (${copyRes.status.value})"))
        }
        deleteEntry(source, sourceKey)
        val mime = MimeTypes.fromFileName(name)
        AppResult.Success(
            StorageEntry(
                entryId = "${source.id}::$destKey",
                sourceId = source.id,
                sourceType = StorageProviderType.S3,
                parentPath = parentPath,
                path = destKey,
                name = name,
                isDirectory = sourceKey.endsWith("/"),
                sizeBytes = 0L,
                mimeType = mime,
                category = FileCategory.fromMimeType(mime),
                modifiedAt = System.currentTimeMillis(),
                remoteObjectId = destKey
            )
        )
    }

    override suspend fun deleteEntry(source: StorageSource, path: String): AppResult<Unit> =
        withContext(Dispatchers.IO) {
            val config = loadConfig(source) ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired)
            val res = signedRequest(
                config = config,
                method = HttpMethod.Delete,
                objectKey = path
            )
            if (res.status.isSuccess() || res.status.value == 204) {
                AppResult.Success(Unit)
            } else {
                AppResult.Failure(AppError.TransferFailed("S3 delete failed (${res.status.value})"))
            }
        }

    override suspend fun openReadStream(
        source: StorageSource,
        entry: StorageEntry,
        offset: Long
    ): AppResult<InputStream> = withContext(Dispatchers.IO) {
        val config = loadConfig(source) ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired)
        val extra = if (offset > 0L) mapOf("Range" to "bytes=$offset-") else emptyMap()
        val res = signedRequest(
            config = config,
            method = HttpMethod.Get,
            objectKey = entry.path,
            extraHeaders = extra
        )
        if (!res.status.isSuccess()) {
            return@withContext AppResult.Failure(AppError.TransferFailed("S3 read failed (${res.status.value})"))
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
        val key = buildKey(config.basePrefix, parentPath, name)
        val bytes = input.readBytes()
        onProgress(bytes.size.toLong())
        val res = signedRequest(
            config = config,
            method = HttpMethod.Put,
            objectKey = key,
            payloadBytes = bytes,
            contentType = mimeType.ifBlank { "application/octet-stream" }
        )
        if (!res.status.isSuccess()) {
            return@withContext AppResult.Failure(AppError.TransferFailed("S3 upload failed (${res.status.value})"))
        }
        val mime = mimeType.ifBlank { MimeTypes.fromFileName(name) }
        AppResult.Success(
            StorageEntry(
                entryId = "${source.id}::$key",
                sourceId = source.id,
                sourceType = StorageProviderType.S3,
                parentPath = parentPath,
                path = key,
                name = name,
                isDirectory = false,
                sizeBytes = bytes.size.toLong(),
                mimeType = mime,
                category = FileCategory.fromMimeType(mime),
                modifiedAt = System.currentTimeMillis(),
                remoteObjectId = key
            )
        )
    }

    override fun upload(request: StorageUploadRequest): Flow<StorageTransferProgress> = emptyFlow()
    override fun download(request: StorageDownloadRequest): Flow<StorageTransferProgress> = emptyFlow()
    override suspend fun delete(containerId: String, objectId: String) = AppResult.Failure(AppError.UnsupportedOperation())
    override suspend fun move(containerId: String, objectId: String, destinationFolderId: String?) = AppResult.Failure(AppError.UnsupportedOperation())
    override suspend fun verifyIntegrity(containerId: String, objectId: String, expectedSha256: String) = AppResult.Success(false)

    private suspend fun loadConfig(source: StorageSource): S3CredentialsConfig? {
        val raw = credentialResolver.getDecryptedSecret(source) ?: return null
        return runCatching { json.decodeFromString<S3CredentialsConfig>(raw) }.getOrNull()
    }

    private suspend fun signedRequest(
        config: S3CredentialsConfig,
        method: HttpMethod,
        objectKey: String,
        queryParams: Map<String, String> = emptyMap(),
        extraHeaders: Map<String, String> = emptyMap(),
        payloadBytes: ByteArray? = null,
        contentType: String? = null
    ) = run {
        val uri = URI(config.endpointUrl.trimEnd('/'))
        val scheme = uri.scheme ?: "https"
        val portSuffix = if (uri.port > 0 && uri.port != 80 && uri.port != 443) ":${uri.port}" else ""
        val cleanKey = objectKey.trimStart('/')
        val hostHeader: String
        val rawPath: String
        if (config.pathStyle) {
            hostHeader = "${uri.host}$portSuffix"
            val basePath = uri.path.orEmpty().trimEnd('/')
            rawPath = buildString {
                if (basePath.isNotEmpty()) append(basePath)
                append("/${config.bucket}")
                if (cleanKey.isNotEmpty()) append("/$cleanKey")
            }
        } else {
            hostHeader = "${config.bucket}.${uri.host}$portSuffix"
            rawPath = if (cleanKey.isNotEmpty()) "/$cleanKey" else "/"
        }

        val canonicalUri = urlEncodePath(rawPath)
        val sortedQuery = queryParams.entries.sortedBy { it.key }
        val canonicalQuery = sortedQuery.joinToString("&") { (k, v) ->
            "${urlEncode(k)}=${urlEncode(v)}"
        }

        val now = Instant.now()
        val amzDate = AMZ_DATE_FORMAT.format(now)
        val dateStamp = DATE_STAMP_FORMAT.format(now)
        val payloadHash = sha256Hex(payloadBytes ?: ByteArray(0))

        val headersToSign = sortedMapOf<String, String>(
            "host" to hostHeader,
            "x-amz-content-sha256" to payloadHash,
            "x-amz-date" to amzDate
        )
        extraHeaders.forEach { (k, v) -> headersToSign[k.lowercase()] = v.trim() }

        val canonicalHeaders = headersToSign.entries.joinToString("") { (k, v) -> "$k:$v\n" }
        val signedHeaders = headersToSign.keys.joinToString(";")
        val canonicalRequest = listOf(
            method.value,
            canonicalUri,
            canonicalQuery,
            canonicalHeaders,
            signedHeaders,
            payloadHash
        ).joinToString("\n")

        val scope = "$dateStamp/${config.region}/s3/aws4_request"
        val stringToSign = listOf(
            "AWS4-HMAC-SHA256",
            amzDate,
            scope,
            sha256Hex(canonicalRequest.toByteArray(StandardCharsets.UTF_8))
        ).joinToString("\n")

        val signingKey = deriveSigningKey(config.secretKey, dateStamp, config.region, "s3")
        val signature = hmacSha256(signingKey, stringToSign.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val authorization =
            "AWS4-HMAC-SHA256 Credential=${config.accessKey}/$scope, SignedHeaders=$signedHeaders, Signature=$signature"

        val fullUrl = buildString {
            append("$scheme://$hostHeader$canonicalUri")
            if (canonicalQuery.isNotEmpty()) append("?$canonicalQuery")
        }

        client.request(fullUrl) {
            this.method = method
            header(HttpHeaders.Authorization, authorization)
            header("x-amz-date", amzDate)
            header("x-amz-content-sha256", payloadHash)
            extraHeaders.forEach { (k, v) -> header(k, v) }
            if (payloadBytes != null) {
                val parsedCt = contentType?.let { runCatching { ContentType.parse(it) }.getOrNull() }
                    ?: ContentType.Application.OctetStream
                setBody(object : OutgoingContent.WriteChannelContent() {
                    override val contentType: ContentType = parsedCt
                    override val contentLength: Long = payloadBytes.size.toLong()
                    override suspend fun writeTo(channel: ByteWriteChannel) {
                        channel.writeFully(payloadBytes, 0, payloadBytes.size)
                    }
                })
            }
        }
    }

    private fun parseListXml(sourceId: String, currentPrefix: String, xml: String): List<StorageEntry> {
        if (xml.isBlank()) return emptyList()
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
        }
        val doc = factory.newDocumentBuilder().parse(xml.byteInputStream(StandardCharsets.UTF_8))
        val entries = mutableListOf<StorageEntry>()

        // Folders (CommonPrefixes)
        val prefixes = doc.getElementsByTagName("CommonPrefixes")
        for (i in 0 until prefixes.length) {
            val elem = prefixes.item(i) as? Element ?: continue
            val prefixVal = elem.textOf("Prefix")?.takeIf { it.isNotBlank() } ?: continue
            val folderName = prefixVal.removePrefix(currentPrefix).trimEnd('/')
            if (folderName.isBlank()) continue
            entries.add(
                StorageEntry(
                    entryId = "$sourceId::$prefixVal",
                    sourceId = sourceId,
                    sourceType = StorageProviderType.S3,
                    parentPath = currentPrefix,
                    path = prefixVal,
                    name = folderName,
                    isDirectory = true,
                    sizeBytes = 0L,
                    mimeType = "inode/directory",
                    remoteObjectId = prefixVal
                )
            )
        }

        // Objects (Contents)
        val contents = doc.getElementsByTagName("Contents")
        for (i in 0 until contents.length) {
            val elem = contents.item(i) as? Element ?: continue
            val key = elem.textOf("Key") ?: continue
            if (key == currentPrefix || key.endsWith("/")) continue
            val name = key.removePrefix(currentPrefix).substringAfterLast('/')
            if (name.isBlank()) continue
            val size = elem.textOf("Size")?.toLongOrNull() ?: 0L
            val modifiedAt = elem.textOf("LastModified")?.let {
                runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
            } ?: 0L
            val mime = MimeTypes.fromFileName(name)
            entries.add(
                StorageEntry(
                    entryId = "$sourceId::$key",
                    sourceId = sourceId,
                    sourceType = StorageProviderType.S3,
                    parentPath = currentPrefix,
                    path = key,
                    name = name,
                    isDirectory = false,
                    sizeBytes = size,
                    mimeType = mime,
                    category = FileCategory.fromMimeType(mime),
                    modifiedAt = modifiedAt,
                    remoteObjectId = key
                )
            )
        }
        return entries.sortedWith(compareBy<StorageEntry>({ !it.isDirectory }, { it.name.lowercase() }))
    }

    private fun Element.textOf(tag: String): String? =
        getElementsByTagName(tag).item(0)?.textContent?.trim()

    private fun normalizePrefix(basePrefix: String, path: String): String {
        val combined = if (path.isNotBlank()) path else basePrefix
        val trimmed = combined.trim('/')
        return if (trimmed.isEmpty()) "" else "$trimmed/"
    }

    private fun buildKey(basePrefix: String, parentPath: String, name: String): String {
        val prefix = normalizePrefix(basePrefix, parentPath)
        val cleanName = name.trim('/')
        return if (prefix.isEmpty()) cleanName else "$prefix$cleanName"
    }

    private fun deriveSigningKey(secretKey: String, dateStamp: String, region: String, service: String): ByteArray {
        val kSecret = ("AWS4$secretKey").toByteArray(StandardCharsets.UTF_8)
        val kDate = hmacSha256(kSecret, dateStamp.toByteArray(StandardCharsets.UTF_8))
        val kRegion = hmacSha256(kDate, region.toByteArray(StandardCharsets.UTF_8))
        val kService = hmacSha256(kRegion, service.toByteArray(StandardCharsets.UTF_8))
        return hmacSha256(kService, "aws4_request".toByteArray(StandardCharsets.UTF_8))
    }

    private fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").run {
            init(SecretKeySpec(key, "HmacSHA256"))
            doFinal(data)
        }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun urlEncode(raw: String): String =
        URLEncoder.encode(raw, StandardCharsets.UTF_8.name()).replace("+", "%20").replace("*", "%2A").replace("%7E", "~")

    private fun urlEncodePath(path: String): String =
        path.split("/").joinToString("/") { segment ->
            if (segment.isEmpty()) "" else urlEncode(segment)
        }.ifEmpty { "/" }

    companion object {
        private val AMZ_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC)
        private val DATE_STAMP_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC)
    }
}
