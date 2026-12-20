package com.arzhiva.providers.googledrive

import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.files.MimeTypes
import com.arzhiva.domain.model.FileCategory
import com.arzhiva.domain.storage.DeviceFileCategory
import com.arzhiva.domain.storage.GoogleDriveCredentialsConfig
import com.arzhiva.domain.storage.SourceCredentialResolver
import com.arzhiva.domain.storage.StorageCapabilities
import com.arzhiva.domain.storage.StorageContainer
import com.arzhiva.domain.storage.StorageDownloadRequest
import com.arzhiva.domain.storage.StorageEntry
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource
import com.arzhiva.domain.storage.StorageTransferProgress
import com.arzhiva.domain.storage.StorageUploadRequest
import com.arzhiva.domain.storage.StreamingStorageProvider
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.content.ByteArrayContent
import io.ktor.http.content.TextContent
import io.ktor.http.isSuccess
import io.ktor.utils.io.jvm.javaio.toInputStream
import java.io.InputStream
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.put

/**
 * Lightweight Google Drive REST API v3 [StreamingStorageProvider] built directly on Ktor OkHttp:
 * - OAuth 2.0 + PKCE token refresh persisted atomically via [SourceCredentialResolver]
 * - Cached `path <-> fileId` mapping with query escaping and mutation invalidation
 * - rclone-style resumable chunked uploads (multiples of `256 KiB`, `308 Resume Incomplete` + `Range`)
 * - Native Google Workspace export support (`Docs -> .docx`, `Sheets -> .xlsx`, `Slides -> .pptx`, `Drawings -> .png`)
 */
class GoogleDriveStorageProvider(
    private val credentialResolver: SourceCredentialResolver,
    private val oauthFlow: GoogleDriveOAuthFlow = GoogleDriveOAuthFlow(),
    private val httpClient: HttpClient = GoogleDriveOAuthFlow.defaultHttpClient(),
    private val driveApiBaseUrl: String = GoogleDriveOAuthFlow.DEFAULT_DRIVE_API_BASE_URL,
    private val uploadApiBaseUrl: String = GoogleDriveOAuthFlow.DEFAULT_UPLOAD_API_BASE_URL,
    private val uploadChunkSizeBytes: Int = DEFAULT_CHUNK_SIZE_BYTES,
    private val nowEpochSec: () -> Long = { System.currentTimeMillis() / 1000L }
) : StreamingStorageProvider {

    init {
        require(uploadChunkSizeBytes >= MIN_CHUNK_GRANULARITY_BYTES && uploadChunkSizeBytes % MIN_CHUNK_GRANULARITY_BYTES == 0) {
            "Google Drive resumable upload chunk size must be a positive multiple of 256 KiB"
        }
    }

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val tokenMutexes = ConcurrentHashMap<String, Mutex>()
    private val pathCache = ConcurrentHashMap<String, CachedNode>()
    private val fileMetaCache = ConcurrentHashMap<String, CachedNode>()

    override val type: StorageProviderType = StorageProviderType.GOOGLE_DRIVE

    override val capabilities: StorageCapabilities = StorageCapabilities(
        maxSingleObjectBytes = Long.MAX_VALUE,
        defaultChunkSizeBytes = uploadChunkSizeBytes.toLong(),
        supportsMultipartChunking = true,
        supportsResumableDownload = true,
        supportsResumableMultipartUpload = true,
        supportsClientSideEncryption = false,
        supportsStreamingPlayback = true,
        supportsServerSideMove = true
    )

    override suspend fun testConnection(source: StorageSource): AppResult<Unit> =
        withContext(Dispatchers.IO) {
            when (val cfgRes = ensureValidConfig(source, forceRefresh = false)) {
                is AppResult.Failure -> cfgRes
                is AppResult.Success -> {
                    val aboutRes = executeWithAuth(source) { token ->
                        oauthFlow.fetchDriveAbout(token)
                    }
                    when (aboutRes) {
                        is AppResult.Failure -> aboutRes
                        is AppResult.Success -> {
                            when (val rootRes = resolveRootFolderId(source)) {
                                is AppResult.Failure -> rootRes
                                is AppResult.Success -> AppResult.Success(Unit)
                            }
                        }
                    }
                }
            }
        }

    override suspend fun listContainers(): AppResult<List<StorageContainer>> =
        AppResult.Success(emptyList())

    override suspend fun createContainer(name: String): AppResult<StorageContainer> =
        AppResult.Failure(AppError.UnsupportedOperation("Create folders inside a connected Google Drive source"))

    override suspend fun freeAndTotalBytes(source: StorageSource, path: String?): Pair<Long, Long>? =
        withContext(Dispatchers.IO) {
            val res = executeWithAuth(source) { token ->
                oauthFlow.fetchDriveAbout(token)
            }
            val quota = (res as? AppResult.Success)?.value?.storageQuota ?: return@withContext null
            val limit = quota.limit?.toLongOrNull() ?: return@withContext null
            val usage = quota.usage?.toLongOrNull() ?: 0L
            if (limit <= 0L) return@withContext null
            (limit - usage).coerceAtLeast(0L) to limit
        }

    override suspend fun listEntries(
        source: StorageSource,
        path: String
    ): AppResult<List<StorageEntry>> = listEntries(source, path, includeHidden = false)

    override suspend fun listEntries(
        source: StorageSource,
        path: String,
        includeHidden: Boolean
    ): AppResult<List<StorageEntry>> = withContext(Dispatchers.IO) {
        val normPath = normalizeRelPath(path)
        val parentIdRes = resolveFolderId(source, normPath)
        val parentId = when (parentIdRes) {
            is AppResult.Success -> parentIdRes.value
            is AppResult.Failure -> return@withContext parentIdRes
        }

        val collected = mutableListOf<StorageEntry>()
        var pageToken: String? = null
        do {
            val q = "'${escapeDriveQuery(parentId)}' in parents and trashed = false"
            val url = buildString {
                append("$driveApiBaseUrl/files?q=${encode(q)}")
                append("&fields=nextPageToken,files(id,name,mimeType,size,modifiedTime,sha256Checksum,parents)")
                append("&pageSize=200")
                if (!pageToken.isNullOrBlank()) {
                    append("&pageToken=${encode(pageToken)}")
                }
            }
            val pageRes = executeHttpWithAuth(source) { token ->
                httpClient.get(url) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
            }
            when (pageRes) {
                is AppResult.Failure -> return@withContext pageRes
                is AppResult.Success -> {
                    val body = pageRes.value.bodyAsText()
                    if (!pageRes.value.status.isSuccess()) {
                        return@withContext AppResult.Failure(
                            mapHttpError("list files", pageRes.value.status.value, body)
                        )
                    }
                    val parsed = json.decodeFromString(DriveFileListResponse.serializer(), body)
                    for (file in parsed.files) {
                        if (!includeHidden && file.name.startsWith(".")) continue
                        val entry = file.toStorageEntry(source.id, normPath) ?: continue
                        cacheNode(source.id, entry.path, file.id, entry.isDirectory, file.mimeType, entry.name)
                        collected += entry
                    }
                    pageToken = parsed.nextPageToken
                }
            }
        } while (!pageToken.isNullOrBlank())

        AppResult.Success(
            collected.sortedWith(compareBy<StorageEntry>({ !it.isDirectory }, { it.name.lowercase() }))
        )
    }

    override suspend fun scanByCategory(
        source: StorageSource,
        category: DeviceFileCategory,
        includeHidden: Boolean,
        limit: Int
    ): AppResult<List<StorageEntry>> = withContext(Dispatchers.IO) {
        val categoryQuery = driveCategoryQuery(category)
        val collected = mutableListOf<StorageEntry>()
        val safeLimit = limit.coerceIn(1, 2000)
        var pageToken: String? = null
        do {
            val pageSize = (safeLimit - collected.size).coerceIn(1, 200)
            val url = buildString {
                append("$driveApiBaseUrl/files?q=${encode(categoryQuery)}")
                append("&fields=nextPageToken,files(id,name,mimeType,size,modifiedTime,sha256Checksum,parents)")
                append("&pageSize=$pageSize")
                append("&orderBy=modifiedTime desc")
                if (!pageToken.isNullOrBlank()) {
                    append("&pageToken=${encode(pageToken)}")
                }
            }
            val pageRes = executeHttpWithAuth(source) { token ->
                httpClient.get(url) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
            }
            when (pageRes) {
                is AppResult.Failure -> return@withContext pageRes
                is AppResult.Success -> {
                    val body = pageRes.value.bodyAsText()
                    if (!pageRes.value.status.isSuccess()) {
                        return@withContext AppResult.Failure(
                            mapHttpError("scan ${category.name.lowercase()}", pageRes.value.status.value, body)
                        )
                    }
                    val parsed = json.decodeFromString(DriveFileListResponse.serializer(), body)
                    for (file in parsed.files) {
                        if (!includeHidden && file.name.startsWith(".")) continue
                        val entry = file.toStorageEntry(source.id, parentPath = "") ?: continue
                        val uniqueEntry = entry.copy(entryId = "${source.id}::id:${file.id}")
                        cacheNode(source.id, entry.path, file.id, entry.isDirectory, file.mimeType, entry.name)
                        collected += uniqueEntry
                        if (collected.size >= safeLimit) break
                    }
                    pageToken = parsed.nextPageToken
                }
            }
        } while (!pageToken.isNullOrBlank() && collected.size < safeLimit)

        AppResult.Success(collected)
    }

    override suspend fun createFolder(
        source: StorageSource,
        parentPath: String,
        name: String
    ): AppResult<StorageEntry> = withContext(Dispatchers.IO) {
        val cleanName = name.trim().trim('/')
        if (cleanName.isEmpty()) {
            return@withContext AppResult.Failure(AppError.UnsupportedOperation("Folder name cannot be empty"))
        }
        val normParent = normalizeRelPath(parentPath)
        val parentId = when (val res = resolveFolderId(source, normParent)) {
            is AppResult.Success -> res.value
            is AppResult.Failure -> return@withContext res
        }
        val payload = buildJsonObject {
            put("name", cleanName)
            put("mimeType", FOLDER_MIME_TYPE)
            put("parents", buildJsonArray { add(parentId) })
        }.toString()
        val httpRes = executeHttpWithAuth(source) { token ->
            httpClient.post("$driveApiBaseUrl/files?fields=id,name,mimeType,size,modifiedTime,parents") {
                header(HttpHeaders.Authorization, "Bearer $token")
                setBody(TextContent(payload, ContentType.Application.Json))
            }
        }
        when (httpRes) {
            is AppResult.Failure -> httpRes
            is AppResult.Success -> {
                val body = httpRes.value.bodyAsText()
                if (!httpRes.value.status.isSuccess()) {
                    return@withContext AppResult.Failure(
                        mapHttpError("create folder", httpRes.value.status.value, body)
                    )
                }
                val file = json.decodeFromString(DriveFileDto.serializer(), body)
                val relPath = joinRel(normParent, file.name)
                cacheNode(source.id, relPath, file.id, isDirectory = true, file.mimeType, file.name)
                AppResult.Success(file.toStorageEntry(source.id, normParent)!!)
            }
        }
    }

    override suspend fun renameEntry(
        source: StorageSource,
        path: String,
        newName: String
    ): AppResult<StorageEntry> = withContext(Dispatchers.IO) {
        val cleanName = newName.trim().trim('/')
        if (cleanName.isEmpty()) {
            return@withContext AppResult.Failure(AppError.UnsupportedOperation("Name cannot be empty"))
        }
        val normPath = normalizeRelPath(path)
        val node = when (val res = resolveNode(source, normPath)) {
            is AppResult.Success -> res.value
            is AppResult.Failure -> return@withContext res
        }
        val payload = buildJsonObject { put("name", cleanName) }.toString()
        val httpRes = executeHttpWithAuth(source) { token ->
            httpClient.patch("$driveApiBaseUrl/files/${encode(node.id)}?fields=id,name,mimeType,size,modifiedTime,sha256Checksum,parents") {
                header(HttpHeaders.Authorization, "Bearer $token")
                setBody(TextContent(payload, ContentType.Application.Json))
            }
        }
        when (httpRes) {
            is AppResult.Failure -> httpRes
            is AppResult.Success -> {
                val body = httpRes.value.bodyAsText()
                if (!httpRes.value.status.isSuccess()) {
                    return@withContext AppResult.Failure(
                        mapHttpError("rename", httpRes.value.status.value, body)
                    )
                }
                invalidatePathTree(source.id, normPath)
                val file = json.decodeFromString(DriveFileDto.serializer(), body)
                val parentPath = normPath.substringBeforeLast('/', "")
                val entry = file.toStorageEntry(source.id, parentPath)
                    ?: return@withContext AppResult.Failure(AppError.TransferFailed("Unsupported Drive entry type"))
                cacheNode(source.id, entry.path, file.id, entry.isDirectory, file.mimeType, entry.name)
                AppResult.Success(entry)
            }
        }
    }

    override suspend fun moveEntry(
        source: StorageSource,
        sourcePath: String,
        targetParentPath: String
    ): AppResult<StorageEntry> = withContext(Dispatchers.IO) {
        val normSrc = normalizeRelPath(sourcePath)
        val normTargetParent = normalizeRelPath(targetParentPath)
        val node = when (val res = resolveNode(source, normSrc)) {
            is AppResult.Success -> res.value
            is AppResult.Failure -> return@withContext res
        }
        val oldParentPath = normSrc.substringBeforeLast('/', "")
        val oldParentId = when (val res = resolveFolderId(source, oldParentPath)) {
            is AppResult.Success -> res.value
            is AppResult.Failure -> return@withContext res
        }
        val newParentId = when (val res = resolveFolderId(source, normTargetParent)) {
            is AppResult.Success -> res.value
            is AppResult.Failure -> return@withContext res
        }
        val url = "$driveApiBaseUrl/files/${encode(node.id)}" +
            "?addParents=${encode(newParentId)}&removeParents=${encode(oldParentId)}" +
            "&fields=id,name,mimeType,size,modifiedTime,sha256Checksum,parents"
        val httpRes = executeHttpWithAuth(source) { token ->
            httpClient.patch(url) {
                header(HttpHeaders.Authorization, "Bearer $token")
                setBody(TextContent("{}", ContentType.Application.Json))
            }
        }
        when (httpRes) {
            is AppResult.Failure -> httpRes
            is AppResult.Success -> {
                val body = httpRes.value.bodyAsText()
                if (!httpRes.value.status.isSuccess()) {
                    return@withContext AppResult.Failure(
                        mapHttpError("move", httpRes.value.status.value, body)
                    )
                }
                invalidatePathTree(source.id, normSrc)
                val file = json.decodeFromString(DriveFileDto.serializer(), body)
                val entry = file.toStorageEntry(source.id, normTargetParent)
                    ?: return@withContext AppResult.Failure(AppError.TransferFailed("Unsupported Drive entry type"))
                cacheNode(source.id, entry.path, file.id, entry.isDirectory, file.mimeType, entry.name)
                AppResult.Success(entry)
            }
        }
    }

    override suspend fun copyEntry(
        source: StorageSource,
        sourcePath: String,
        targetParentPath: String
    ): AppResult<StorageEntry> = withContext(Dispatchers.IO) {
        val normSrc = normalizeRelPath(sourcePath)
        val normTargetParent = normalizeRelPath(targetParentPath)
        val node = when (val res = resolveNode(source, normSrc)) {
            is AppResult.Success -> res.value
            is AppResult.Failure -> return@withContext res
        }
        if (node.isDirectory) {
            return@withContext AppResult.Failure(
                AppError.UnsupportedOperation("Folder copy is not supported directly on Google Drive")
            )
        }
        val newParentId = when (val res = resolveFolderId(source, normTargetParent)) {
            is AppResult.Success -> res.value
            is AppResult.Failure -> return@withContext res
        }
        val payload = buildJsonObject {
            put("name", node.name)
            put("parents", buildJsonArray { add(newParentId) })
        }.toString()
        val httpRes = executeHttpWithAuth(source) { token ->
            httpClient.post("$driveApiBaseUrl/files/${encode(node.id)}/copy?fields=id,name,mimeType,size,modifiedTime,sha256Checksum,parents") {
                header(HttpHeaders.Authorization, "Bearer $token")
                setBody(TextContent(payload, ContentType.Application.Json))
            }
        }
        when (httpRes) {
            is AppResult.Failure -> httpRes
            is AppResult.Success -> {
                val body = httpRes.value.bodyAsText()
                if (!httpRes.value.status.isSuccess()) {
                    return@withContext AppResult.Failure(
                        mapHttpError("copy", httpRes.value.status.value, body)
                    )
                }
                val file = json.decodeFromString(DriveFileDto.serializer(), body)
                val entry = file.toStorageEntry(source.id, normTargetParent)
                    ?: return@withContext AppResult.Failure(AppError.TransferFailed("Unsupported Drive entry type"))
                cacheNode(source.id, entry.path, file.id, entry.isDirectory, file.mimeType, entry.name)
                AppResult.Success(entry)
            }
        }
    }

    override suspend fun deleteEntry(source: StorageSource, path: String): AppResult<Unit> =
        withContext(Dispatchers.IO) {
            val normPath = normalizeRelPath(path)
            val node = when (val res = resolveNode(source, normPath)) {
                is AppResult.Success -> res.value
                is AppResult.Failure -> return@withContext res
            }
            val payload = buildJsonObject { put("trashed", true) }.toString()
            val httpRes = executeHttpWithAuth(source) { token ->
                httpClient.patch("$driveApiBaseUrl/files/${encode(node.id)}") {
                    header(HttpHeaders.Authorization, "Bearer $token")
                    setBody(TextContent(payload, ContentType.Application.Json))
                }
            }
            when (httpRes) {
                is AppResult.Failure -> httpRes
                is AppResult.Success -> {
                    if (!httpRes.value.status.isSuccess()) {
                        return@withContext AppResult.Failure(
                            mapHttpError("delete", httpRes.value.status.value, httpRes.value.bodyAsText())
                        )
                    }
                    invalidatePathTree(source.id, normPath)
                    AppResult.Success(Unit)
                }
            }
        }

    override suspend fun openReadStream(
        source: StorageSource,
        entry: StorageEntry,
        offset: Long
    ): AppResult<InputStream> = withContext(Dispatchers.IO) {
        val normPath = normalizeRelPath(entry.path)
        val cachedByPath = pathCache[cacheKey(source.id, normPath)]
        val fileId = entry.remoteObjectId?.takeIf { it.isNotBlank() }
            ?: when (val res = resolveNode(source, normPath)) {
                is AppResult.Success -> res.value.id
                is AppResult.Failure -> return@withContext res
            }
        val cachedById = fileMetaCache[fileMetaKey(source.id, fileId)]
        val originalMime = cachedById?.mimeType ?: cachedByPath?.mimeType ?: entry.mimeType
        val exportSpec = workspaceExportSpec(originalMime)

        val httpRes = executeHttpWithAuth(source) { token ->
            if (exportSpec != null) {
                httpClient.get("$driveApiBaseUrl/files/${encode(fileId)}/export?mimeType=${encode(exportSpec.exportMime)}") {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
            } else {
                httpClient.get("$driveApiBaseUrl/files/${encode(fileId)}?alt=media") {
                    header(HttpHeaders.Authorization, "Bearer $token")
                    if (offset > 0L) header(HttpHeaders.Range, "bytes=$offset-")
                }
            }
        }
        when (httpRes) {
            is AppResult.Failure -> httpRes
            is AppResult.Success -> {
                if (httpRes.value.status.isSuccess()) {
                    return@withContext AppResult.Success(httpRes.value.bodyAsChannel().toInputStream())
                }
                val errBody = httpRes.value.bodyAsText()
                // Cold cache or duplicate filename fallback: if Drive rejects alt=media on a native Workspace doc,
                // look up its true mimeType by fileId and retry via files.export.
                if (exportSpec == null &&
                    httpRes.value.status.value == 403 &&
                    (errBody.contains("fileNotDownloadable", ignoreCase = true) ||
                        errBody.contains("Use Export", ignoreCase = true))
                ) {
                    val fetchedMime = fetchFileMimeType(source, fileId)
                    val fallbackSpec = fetchedMime?.let(::workspaceExportSpec)
                    if (fallbackSpec != null) {
                        val exportRes = executeHttpWithAuth(source) { token ->
                            httpClient.get("$driveApiBaseUrl/files/${encode(fileId)}/export?mimeType=${encode(fallbackSpec.exportMime)}") {
                                header(HttpHeaders.Authorization, "Bearer $token")
                            }
                        }
                        return@withContext when (exportRes) {
                            is AppResult.Failure -> exportRes
                            is AppResult.Success -> {
                                if (!exportRes.value.status.isSuccess()) {
                                    AppResult.Failure(
                                        mapHttpError("export", exportRes.value.status.value, exportRes.value.bodyAsText())
                                    )
                                } else {
                                    AppResult.Success(exportRes.value.bodyAsChannel().toInputStream())
                                }
                            }
                        }
                    }
                }
                AppResult.Failure(mapHttpError("download", httpRes.value.status.value, errBody))
            }
        }
    }

    private suspend fun fetchFileMimeType(source: StorageSource, fileId: String): String? {
        val metaRes = executeHttpWithAuth(source) { token ->
            httpClient.get("$driveApiBaseUrl/files/${encode(fileId)}?fields=id,name,mimeType") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
        }
        val response = (metaRes as? AppResult.Success)?.value ?: return null
        if (!response.status.isSuccess()) return null
        val dto = runCatching {
            json.decodeFromString(DriveFileDto.serializer(), response.bodyAsText())
        }.getOrNull() ?: return null
        fileMetaCache[fileMetaKey(source.id, dto.id)] = CachedNode(
            id = dto.id,
            isDirectory = dto.mimeType == FOLDER_MIME_TYPE,
            mimeType = dto.mimeType,
            name = dto.name
        )
        return dto.mimeType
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
        val normParent = normalizeRelPath(parentPath)
        val parentId = when (val res = resolveFolderId(source, normParent)) {
            is AppResult.Success -> res.value
            is AppResult.Failure -> return@withContext res
        }
        val effectiveMime = mimeType.ifBlank { MimeTypes.fromFileName(name) }
        val existing = findChildByName(source, parentId, name)?.takeIf { !it.isDirectory }
        val sessionUriRes = initiateResumableSession(
            source = source,
            parentId = parentId,
            existingFileId = existing?.id,
            name = name,
            mimeType = effectiveMime,
            sizeBytes = sizeBytes
        )
        val sessionUri = when (sessionUriRes) {
            is AppResult.Success -> sessionUriRes.value
            is AppResult.Failure -> return@withContext sessionUriRes
        }

        // Empty file fast path
        if (sizeBytes == 0L) {
            val probe = input.read()
            if (probe == -1) {
                val emptyRes = httpClient.put(sessionUri) {
                    header(HttpHeaders.ContentRange, "bytes */0")
                    setBody(ByteArrayContent(ByteArray(0), parseContentType(effectiveMime)))
                }
                val body = emptyRes.bodyAsText()
                if (!emptyRes.status.isSuccess()) {
                    return@withContext AppResult.Failure(
                        mapHttpError("empty upload", emptyRes.status.value, body)
                    )
                }
                val file = json.decodeFromString(DriveFileDto.serializer(), body)
                val entry = file.toStorageEntry(source.id, normParent)!!
                cacheNode(source.id, entry.path, file.id, isDirectory = false, file.mimeType, file.name)
                onProgress(0L)
                return@withContext AppResult.Success(entry)
            }
            return@withContext uploadChunks(
                source = source,
                sessionUri = sessionUri,
                normParent = normParent,
                mimeType = effectiveMime,
                knownTotalSize = -1L,
                firstByte = probe,
                input = input,
                onProgress = onProgress
            )
        }

        uploadChunks(
            source = source,
            sessionUri = sessionUri,
            normParent = normParent,
            mimeType = effectiveMime,
            knownTotalSize = sizeBytes,
            firstByte = null,
            input = input,
            onProgress = onProgress
        )
    }

    private suspend fun initiateResumableSession(
        source: StorageSource,
        parentId: String,
        existingFileId: String?,
        name: String,
        mimeType: String,
        sizeBytes: Long
    ): AppResult<String> {
        val metaJson = if (existingFileId != null) {
            buildJsonObject { put("name", name) }.toString()
        } else {
            buildJsonObject {
                put("name", name)
                put("parents", buildJsonArray { add(parentId) })
            }.toString()
        }
        val fields = "id,name,mimeType,size,modifiedTime,sha256Checksum,parents"
        val initUrl = if (existingFileId != null) {
            "$uploadApiBaseUrl/files/${encode(existingFileId)}?uploadType=resumable&fields=$fields"
        } else {
            "$uploadApiBaseUrl/files?uploadType=resumable&fields=$fields"
        }

        val httpRes = executeHttpWithAuth(source) { token ->
            if (existingFileId != null) {
                httpClient.patch(initUrl) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                    header("X-Upload-Content-Type", mimeType)
                    if (sizeBytes > 0L) header("X-Upload-Content-Length", sizeBytes.toString())
                    setBody(TextContent(metaJson, ContentType.Application.Json))
                }
            } else {
                httpClient.post(initUrl) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                    header("X-Upload-Content-Type", mimeType)
                    if (sizeBytes > 0L) header("X-Upload-Content-Length", sizeBytes.toString())
                    setBody(TextContent(metaJson, ContentType.Application.Json))
                }
            }
        }
        return when (httpRes) {
            is AppResult.Failure -> httpRes
            is AppResult.Success -> {
                if (!httpRes.value.status.isSuccess()) {
                    return AppResult.Failure(
                        mapHttpError("start upload", httpRes.value.status.value, httpRes.value.bodyAsText())
                    )
                }
                val location = httpRes.value.headers[HttpHeaders.Location]
                    ?.takeIf { it.isNotBlank() }
                    ?: return AppResult.Failure(AppError.TransferFailed("Google Drive did not return an upload session URL"))
                AppResult.Success(location)
            }
        }
    }

    private suspend fun uploadChunks(
        source: StorageSource,
        sessionUri: String,
        normParent: String,
        mimeType: String,
        knownTotalSize: Long,
        firstByte: Int?,
        input: InputStream,
        onProgress: (Long) -> Unit
    ): AppResult<StorageEntry> {
        val buffer = ByteArray(uploadChunkSizeBytes)
        var pendingFirstByte = firstByte
        var offset = 0L
        var lookaheadByte: Int = -1

        while (true) {
            var filled = 0
            if (pendingFirstByte != null) {
                buffer[filled++] = pendingFirstByte.toByte()
                pendingFirstByte = null
            } else if (lookaheadByte != -1) {
                buffer[filled++] = lookaheadByte.toByte()
                lookaheadByte = -1
            }

            while (filled < buffer.size) {
                val read = input.read(buffer, filled, buffer.size - filled)
                if (read == -1) break
                filled += read
            }

            val isFinalChunk: Boolean = if (filled < buffer.size) {
                true
            } else {
                lookaheadByte = input.read()
                lookaheadByte == -1
            }

            if (filled == 0) {
                return AppResult.Failure(AppError.TransferFailed("Upload stream ended unexpectedly"))
            }

            val totalLabel = if (isFinalChunk) (offset + filled).toString()
            else if (knownTotalSize > 0L) knownTotalSize.toString() else "*"

            var chunkStartInBuffer = 0
            var attempt = 0
            while (chunkStartInBuffer < filled) {
                val sendLen = filled - chunkStartInBuffer
                val sendOffset = offset + chunkStartInBuffer
                val rangeEnd = sendOffset + sendLen - 1
                val chunkBytes = if (chunkStartInBuffer == 0 && sendLen == buffer.size) {
                    buffer
                } else {
                    buffer.copyOfRange(chunkStartInBuffer, filled)
                }

                val res = httpClient.put(sessionUri) {
                    header(HttpHeaders.ContentRange, "bytes $sendOffset-$rangeEnd/$totalLabel")
                    setBody(ByteArrayContent(chunkBytes, parseContentType(mimeType)))
                }
                val code = res.status.value
                when {
                    code == 200 || code == 201 -> {
                        val body = res.bodyAsText()
                        val file = json.decodeFromString(DriveFileDto.serializer(), body)
                        val entry = file.toStorageEntry(source.id, normParent)
                            ?: return AppResult.Failure(AppError.TransferFailed("Invalid uploaded file metadata"))
                        cacheNode(source.id, entry.path, file.id, isDirectory = false, file.mimeType, file.name)
                        onProgress(offset + filled)
                        return AppResult.Success(entry)
                    }
                    code == 308 -> {
                        val committedEnd = parseCommittedRangeEnd(res.headers[HttpHeaders.Range])
                        val committedOffset = if (committedEnd != null) committedEnd + 1L else sendOffset + sendLen
                        onProgress(committedOffset)
                        if (committedOffset <= sendOffset) {
                            attempt++
                            if (attempt > MAX_CHUNK_RETRIES) {
                                return AppResult.Failure(AppError.TransferFailed("Google Drive upload stalled at byte $committedOffset"))
                            }
                            delay(250L * attempt)
                        } else {
                            chunkStartInBuffer = (committedOffset - offset).toInt().coerceAtMost(filled)
                            attempt = 0
                        }
                    }
                    code == 429 || code in 500..599 -> {
                        attempt++
                        if (attempt > MAX_CHUNK_RETRIES) {
                            return AppResult.Failure(mapHttpError("upload chunk", code, res.bodyAsText()))
                        }
                        delay(400L * attempt)
                        val statusOffset = queryUploadStatusOffset(sessionUri, totalLabel)
                        if (statusOffset != null && statusOffset > offset) {
                            chunkStartInBuffer = (statusOffset - offset).toInt().coerceAtMost(filled)
                        }
                    }
                    else -> {
                        return AppResult.Failure(mapHttpError("upload chunk", code, res.bodyAsText()))
                    }
                }
            }

            offset += filled
            if (isFinalChunk) {
                return AppResult.Failure(AppError.TransferFailed("Google Drive did not finalize upload"))
            }
        }
    }

    private suspend fun queryUploadStatusOffset(sessionUri: String, totalLabel: String): Long? =
        runCatching {
            val res = httpClient.put(sessionUri) {
                header(HttpHeaders.ContentRange, "bytes */$totalLabel")
                setBody(ByteArrayContent(ByteArray(0), ContentType.Application.OctetStream))
            }
            if (res.status.value == 308) {
                parseCommittedRangeEnd(res.headers[HttpHeaders.Range])?.plus(1L)
            } else {
                null
            }
        }.getOrNull()

    override fun upload(request: StorageUploadRequest): Flow<StorageTransferProgress> = emptyFlow()
    override fun download(request: StorageDownloadRequest): Flow<StorageTransferProgress> = emptyFlow()
    override suspend fun delete(containerId: String, objectId: String): AppResult<Unit> =
        AppResult.Failure(AppError.UnsupportedOperation())
    override suspend fun move(containerId: String, objectId: String, destinationFolderId: String?): AppResult<Unit> =
        AppResult.Failure(AppError.UnsupportedOperation())
    override suspend fun verifyIntegrity(containerId: String, objectId: String, expectedSha256: String): AppResult<Boolean> =
        AppResult.Success(false)

    private suspend fun resolveRootFolderId(source: StorageSource): AppResult<String> {
        val rootCacheKey = cacheKey(source.id, "")
        val config = loadConfig(source) ?: return AppResult.Failure(AppError.AuthenticationRequired)
        val cachedRoot = pathCache[rootCacheKey]

        if (config.useFullDriveScope) {
            if (cachedRoot != null && cachedRoot.id != "root") {
                invalidatePathTree(source.id, "")
            }
            cacheNode(source.id, "", "root", isDirectory = true, FOLDER_MIME_TYPE, "My Drive")
            return AppResult.Success("root")
        }

        if (cachedRoot != null &&
            ((config.rootFolderId.isNotBlank() && cachedRoot.id == config.rootFolderId) ||
                (config.rootFolderId.isBlank() && cachedRoot.id != "root"))
        ) {
            return AppResult.Success(cachedRoot.id)
        }
        if (cachedRoot != null) {
            invalidatePathTree(source.id, "")
        }

        if (config.rootFolderId.isNotBlank()) {
            cacheNode(source.id, "", config.rootFolderId, isDirectory = true, FOLDER_MIME_TYPE, config.rootFolderName)
            return AppResult.Success(config.rootFolderId)
        }

        val folderName = config.rootFolderName.ifBlank { GoogleDriveCredentialsConfig.DEFAULT_ROOT_FOLDER_NAME }
        val existing = findChildByName(source, "root", folderName)?.takeIf { it.isDirectory }
        val folderId = if (existing != null) {
            existing.id
        } else {
            val payload = buildJsonObject {
                put("name", folderName)
                put("mimeType", FOLDER_MIME_TYPE)
                put("parents", buildJsonArray { add("root") })
            }.toString()
            val createRes = executeHttpWithAuth(source) { token ->
                httpClient.post("$driveApiBaseUrl/files?fields=id,name,mimeType") {
                    header(HttpHeaders.Authorization, "Bearer $token")
                    setBody(TextContent(payload, ContentType.Application.Json))
                }
            }
            when (createRes) {
                is AppResult.Failure -> return createRes
                is AppResult.Success -> {
                    val body = createRes.value.bodyAsText()
                    if (!createRes.value.status.isSuccess()) {
                        return AppResult.Failure(mapHttpError("create root folder", createRes.value.status.value, body))
                    }
                    json.decodeFromString(DriveFileDto.serializer(), body).id
                }
            }
        }

        // Persist resolved rootFolderId into encrypted store so future sessions reuse it directly.
        val mutex = tokenMutexes.computeIfAbsent(source.id) { Mutex() }
        mutex.withLock {
            val latest = loadConfig(source)
            if (latest != null && latest.rootFolderId.isBlank()) {
                saveConfig(source, latest.copy(rootFolderId = folderId, rootFolderName = folderName))
            }
        }
        cacheNode(source.id, "", folderId, isDirectory = true, FOLDER_MIME_TYPE, folderName)
        return AppResult.Success(folderId)
    }

    private suspend fun resolveFolderId(source: StorageSource, normPath: String): AppResult<String> {
        if (normPath.isEmpty()) return resolveRootFolderId(source)
        return when (val res = resolveNode(source, normPath)) {
            is AppResult.Success -> {
                if (res.value.isDirectory) AppResult.Success(res.value.id)
                else AppResult.Failure(AppError.NotFound)
            }
            is AppResult.Failure -> res
        }
    }

    private suspend fun resolveNode(source: StorageSource, normPath: String): AppResult<CachedNode> {
        if (normPath.isEmpty()) {
            return when (val rootRes = resolveRootFolderId(source)) {
                is AppResult.Success -> AppResult.Success(
                    CachedNode(rootRes.value, isDirectory = true, mimeType = FOLDER_MIME_TYPE, name = "")
                )
                is AppResult.Failure -> rootRes
            }
        }
        pathCache[cacheKey(source.id, normPath)]?.let { return AppResult.Success(it) }

        val segments = normPath.split('/').filter { it.isNotBlank() }
        var currentId = when (val rootRes = resolveRootFolderId(source)) {
            is AppResult.Success -> rootRes.value
            is AppResult.Failure -> return rootRes
        }
        var currentPath = ""
        var currentNode: CachedNode? = null

        for (segment in segments) {
            currentPath = joinRel(currentPath, segment)
            val hit = pathCache[cacheKey(source.id, currentPath)]
            if (hit != null) {
                currentId = hit.id
                currentNode = hit
                continue
            }
            val found = findChildByName(source, currentId, segment)
                ?: return AppResult.Failure(AppError.NotFound)
            cacheNode(source.id, currentPath, found.id, found.isDirectory, found.mimeType, found.name)
            currentId = found.id
            currentNode = found
        }

        return currentNode?.let { AppResult.Success(it) } ?: AppResult.Failure(AppError.NotFound)
    }

    private suspend fun findChildByName(
        source: StorageSource,
        parentId: String,
        name: String
    ): CachedNode? {
        val q = "'${escapeDriveQuery(parentId)}' in parents and name = '${escapeDriveQuery(name)}' and trashed = false"
        val url = "$driveApiBaseUrl/files?q=${encode(q)}&fields=files(id,name,mimeType)&pageSize=5"
        val res = executeHttpWithAuth(source) { token ->
            httpClient.get(url) {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
        }
        val response = (res as? AppResult.Success)?.value ?: return null
        if (!response.status.isSuccess()) return null
        val list = runCatching {
            json.decodeFromString(DriveFileListResponse.serializer(), response.bodyAsText())
        }.getOrNull() ?: return null
        val file = list.files.firstOrNull() ?: return null
        return CachedNode(
            id = file.id,
            isDirectory = file.mimeType == FOLDER_MIME_TYPE,
            mimeType = file.mimeType,
            name = file.name
        )
    }

    private suspend fun <T> executeWithAuth(
        source: StorageSource,
        block: suspend (accessToken: String) -> AppResult<T>
    ): AppResult<T> {
        val firstCfg = when (val res = ensureValidConfig(source, forceRefresh = false)) {
            is AppResult.Success -> res.value
            is AppResult.Failure -> return res
        }
        val first = block(firstCfg.accessToken)
        if (first is AppResult.Failure && first.error is AppError.AuthenticationFailed && firstCfg.refreshToken.isNotBlank()) {
            val refreshed = ensureValidConfig(source, forceRefresh = true)
            if (refreshed is AppResult.Success) {
                return block(refreshed.value.accessToken)
            }
        }
        return first
    }

    private suspend fun executeHttpWithAuth(
        source: StorageSource,
        block: suspend (accessToken: String) -> HttpResponse
    ): AppResult<HttpResponse> {
        val firstCfg = when (val res = ensureValidConfig(source, forceRefresh = false)) {
            is AppResult.Success -> res.value
            is AppResult.Failure -> return res
        }
        val firstRes = runCatching { block(firstCfg.accessToken) }.getOrElse { err ->
            return AppResult.Failure(AppError.TransferFailed(err.message ?: "Google Drive network error"))
        }
        if (firstRes.status.value == 401 && firstCfg.refreshToken.isNotBlank()) {
            val refreshed = ensureValidConfig(source, forceRefresh = true)
            if (refreshed is AppResult.Success) {
                return runCatching { AppResult.Success(block(refreshed.value.accessToken)) }.getOrElse { err ->
                    AppResult.Failure(AppError.TransferFailed(err.message ?: "Google Drive network error"))
                }
            }
        }
        return AppResult.Success(firstRes)
    }

    private suspend fun ensureValidConfig(
        source: StorageSource,
        forceRefresh: Boolean
    ): AppResult<GoogleDriveCredentialsConfig> {
        val mutex = tokenMutexes.computeIfAbsent(source.id) { Mutex() }
        return mutex.withLock {
            val config = loadConfig(source)
                ?: return@withLock AppResult.Failure(AppError.AuthenticationRequired)
            val now = nowEpochSec()
            val needsRefresh = forceRefresh ||
                config.accessToken.isBlank() ||
                (config.expiresAtEpochSec > 0L && now >= config.expiresAtEpochSec - TOKEN_REFRESH_SKEW_SEC)
            if (!needsRefresh) {
                return@withLock AppResult.Success(config)
            }
            if (config.refreshToken.isBlank()) {
                return@withLock AppResult.Failure(
                    AppError.AuthenticationFailed("Google Drive session expired. Please reconnect.")
                )
            }
            when (val refreshRes = oauthFlow.refreshAccessToken(config.clientId, config.clientSecret, config.refreshToken)) {
                is AppResult.Failure -> refreshRes
                is AppResult.Success -> {
                    val updated = config.copy(
                        accessToken = refreshRes.value.accessToken,
                        refreshToken = refreshRes.value.refreshToken.ifBlank { config.refreshToken },
                        expiresAtEpochSec = refreshRes.value.expiresAtEpochSec,
                        scope = refreshRes.value.scope.ifBlank { config.scope }
                    )
                    saveConfig(source, updated)
                    AppResult.Success(updated)
                }
            }
        }
    }

    private suspend fun loadConfig(source: StorageSource): GoogleDriveCredentialsConfig? {
        val raw = credentialResolver.getDecryptedSecret(source) ?: return null
        return runCatching { json.decodeFromString(GoogleDriveCredentialsConfig.serializer(), raw) }.getOrNull()
    }

    private suspend fun saveConfig(source: StorageSource, config: GoogleDriveCredentialsConfig) {
        val encoded = json.encodeToString(GoogleDriveCredentialsConfig.serializer(), config)
        credentialResolver.saveDecryptedSecret(source, encoded)
    }

    private fun DriveFileDto.toStorageEntry(sourceId: String, parentPath: String): StorageEntry? {
        val isDir = mimeType == FOLDER_MIME_TYPE
        val exportSpec = if (!isDir) workspaceExportSpec(mimeType) else null
        if (!isDir && mimeType.startsWith(GOOGLE_APPS_MIME_PREFIX) && exportSpec == null) {
            return null // Skip non-exportable native Workspace items (forms, shortcuts, maps, sites)
        }
        val effectiveName = if (exportSpec != null && !name.endsWith(exportSpec.extension, ignoreCase = true)) {
            "$name${exportSpec.extension}"
        } else {
            name
        }
        val effectiveMime = exportSpec?.exportMime ?: if (isDir) "inode/directory" else mimeType.ifBlank {
            MimeTypes.fromFileName(effectiveName)
        }
        val relPath = joinRel(parentPath, effectiveName)
        val modAt = modifiedTime?.let {
            runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
        } ?: 0L
        return StorageEntry(
            entryId = "$sourceId::$relPath",
            sourceId = sourceId,
            sourceType = StorageProviderType.GOOGLE_DRIVE,
            parentPath = parentPath,
            path = relPath,
            name = effectiveName,
            isDirectory = isDir,
            // Native Workspace docs are exported on demand; Drive's reported size is not the exported byte length.
            sizeBytes = if (exportSpec != null) 0L else size?.toLongOrNull() ?: 0L,
            mimeType = effectiveMime,
            category = FileCategory.fromMimeType(effectiveMime),
            modifiedAt = modAt,
            contentHashSha256 = sha256Checksum?.takeIf { it.isNotBlank() },
            remoteObjectId = id
        )
    }

    private fun mapHttpError(op: String, code: Int, body: String): AppError {
        val apiMsg = runCatching {
            val root = json.decodeFromString<JsonObject>(body)
            val errObj = root["error"] as? JsonObject
            errObj?.get("message")?.toString()?.trim('"')
        }.getOrNull()
        val detail = apiMsg?.takeIf { it.isNotBlank() }?.let { " ($code: $it)" } ?: " ($code)"
        return when (code) {
            401, 403 -> AppError.AuthenticationFailed("Google Drive $op denied$detail")
            404 -> AppError.NotFound
            429 -> AppError.RateLimited(5)
            else -> AppError.TransferFailed("Google Drive $op failed$detail")
        }
    }

    private fun cacheKey(sourceId: String, normPath: String): String = "$sourceId::$normPath"

    private fun fileMetaKey(sourceId: String, fileId: String): String = "$sourceId::$fileId"

    private fun cacheNode(
        sourceId: String,
        normPath: String,
        id: String,
        isDirectory: Boolean,
        mimeType: String,
        name: String
    ) {
        val node = CachedNode(id, isDirectory, mimeType, name)
        pathCache[cacheKey(sourceId, normPath)] = node
        fileMetaCache[fileMetaKey(sourceId, id)] = node
    }

    private fun invalidatePathTree(sourceId: String, normPath: String) {
        val prefix = cacheKey(sourceId, normPath)
        val keysToRemove = pathCache.keys.filter { it == prefix || it.startsWith("$prefix/") }
        keysToRemove.forEach { pathCache.remove(it) }
    }

    private fun normalizeRelPath(path: String): String = path.trim().trim('/').replace('\\', '/')

    private fun joinRel(parent: String, child: String): String {
        val p = normalizeRelPath(parent)
        val c = normalizeRelPath(child)
        return if (p.isEmpty()) c else "$p/$c"
    }

    private fun parseContentType(raw: String): ContentType =
        runCatching { ContentType.parse(raw) }.getOrNull() ?: ContentType.Application.OctetStream

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    private data class CachedNode(
        val id: String,
        val isDirectory: Boolean,
        val mimeType: String,
        val name: String
    )

    internal data class ExportSpec(val exportMime: String, val extension: String)

    @Serializable
    private data class DriveFileListResponse(
        val nextPageToken: String? = null,
        val files: List<DriveFileDto> = emptyList()
    )

    @Serializable
    private data class DriveFileDto(
        val id: String,
        val name: String,
        val mimeType: String = "application/octet-stream",
        val size: String? = null,
        val modifiedTime: String? = null,
        val sha256Checksum: String? = null,
        val parents: List<String> = emptyList()
    )

    companion object {
        const val FOLDER_MIME_TYPE = "application/vnd.google-apps.folder"
        private const val GOOGLE_APPS_MIME_PREFIX = "application/vnd.google-apps."
        const val MIN_CHUNK_GRANULARITY_BYTES = 256 * 1024 // 256 KiB required by Google Drive API
        const val DEFAULT_CHUNK_SIZE_BYTES = 4 * 1024 * 1024 // 4 MiB (16 * 256 KiB)
        private const val TOKEN_REFRESH_SKEW_SEC = 60L
        private const val MAX_CHUNK_RETRIES = 3

        internal fun escapeDriveQuery(raw: String): String =
            raw.replace("\\", "\\\\").replace("'", "\\'")

        internal fun driveCategoryQuery(category: DeviceFileCategory): String = when (category) {
            DeviceFileCategory.FOLDERS -> "mimeType = '$FOLDER_MIME_TYPE' and trashed = false"
            DeviceFileCategory.PHOTOS -> "mimeType contains 'image/' and trashed = false"
            DeviceFileCategory.VIDEOS -> "mimeType contains 'video/' and trashed = false"
            DeviceFileCategory.AUDIO -> "mimeType contains 'audio/' and trashed = false"
            DeviceFileCategory.PDFS -> "mimeType = 'application/pdf' and trashed = false"
            DeviceFileCategory.DOCUMENTS -> buildString {
                append("(")
                append("mimeType = 'application/vnd.google-apps.document'")
                append(" or mimeType = 'application/vnd.google-apps.spreadsheet'")
                append(" or mimeType = 'application/vnd.google-apps.presentation'")
                append(" or mimeType contains 'text/'")
                append(" or mimeType = 'application/json'")
                append(" or mimeType = 'application/xml'")
                append(" or mimeType = 'application/rtf'")
                append(" or mimeType = 'application/msword'")
                append(" or mimeType = 'application/vnd.ms-excel'")
                append(" or mimeType = 'application/vnd.ms-powerpoint'")
                append(" or mimeType = 'application/vnd.openxmlformats-officedocument.wordprocessingml.document'")
                append(" or mimeType = 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'")
                append(" or mimeType = 'application/vnd.openxmlformats-officedocument.presentationml.presentation'")
                append(" or mimeType = 'application/vnd.oasis.opendocument.text'")
                append(" or mimeType = 'application/vnd.oasis.opendocument.spreadsheet'")
                append(" or mimeType = 'application/vnd.oasis.opendocument.presentation'")
                append(" or mimeType = 'application/epub+zip'")
                append(") and trashed = false")
            }
            DeviceFileCategory.ARCHIVES -> buildString {
                append("(")
                append("mimeType = 'application/zip'")
                append(" or mimeType = 'application/x-zip-compressed'")
                append(" or mimeType = 'application/x-7z-compressed'")
                append(" or mimeType = 'application/x-rar-compressed'")
                append(" or mimeType = 'application/vnd.rar'")
                append(" or mimeType = 'application/x-tar'")
                append(" or mimeType = 'application/gzip'")
                append(" or mimeType = 'application/x-bzip2'")
                append(" or mimeType = 'application/x-xz'")
                append(" or mimeType = 'application/vnd.android.package-archive'")
                append(") and trashed = false")
            }
        }

        internal fun parseCommittedRangeEnd(rangeHeader: String?): Long? {
            if (rangeHeader.isNullOrBlank()) return null
            val match = Regex("""bytes=\d+-(\d+)""").find(rangeHeader) ?: return null
            return match.groupValues[1].toLongOrNull()
        }

        internal fun workspaceExportSpec(mimeType: String): ExportSpec? = when (mimeType) {
            "application/vnd.google-apps.document" -> ExportSpec(
                exportMime = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                extension = ".docx"
            )
            "application/vnd.google-apps.spreadsheet" -> ExportSpec(
                exportMime = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                extension = ".xlsx"
            )
            "application/vnd.google-apps.presentation" -> ExportSpec(
                exportMime = "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                extension = ".pptx"
            )
            "application/vnd.google-apps.drawing" -> ExportSpec(
                exportMime = "image/png",
                extension = ".png"
            )
            else -> null
        }
    }
}
