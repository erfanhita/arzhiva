package com.arzhiva.data.repository

import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.files.AppStoragePaths
import com.arzhiva.core.files.MimeTypes
import com.arzhiva.data.local.dao.ContentLocationDao
import com.arzhiva.data.local.dao.StorageSourceDao
import com.arzhiva.data.local.dao.UnifiedSearchFtsDao
import com.arzhiva.data.local.entity.ContentObjectEntity
import com.arzhiva.data.local.entity.FileLocationEntity
import com.arzhiva.data.local.entity.StorageSourceEntity
import com.arzhiva.data.local.entity.UnifiedSearchFtsEntity
import com.arzhiva.domain.insights.CrossSourceLocationRecord
import com.arzhiva.domain.insights.CrossSourceMirrorGroup
import com.arzhiva.domain.insights.StorageInsightsAnalyzer
import com.arzhiva.domain.model.FileCategory
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.storage.DeviceFileCategory
import com.arzhiva.domain.storage.DeviceTrashItem
import com.arzhiva.domain.storage.DeviceTrashOperationResult
import com.arzhiva.domain.storage.FileLocationBadge
import com.arzhiva.domain.storage.GoogleDriveCredentialsConfig
import com.arzhiva.domain.storage.StorageEntry
import kotlinx.serialization.json.Json
import com.arzhiva.domain.storage.StorageProviderRegistry
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource
import com.arzhiva.domain.storage.StreamingStorageProvider
import com.arzhiva.providers.local.LocalStorageProvider
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class StorageSourceRepositoryImpl(
    private val sourceDao: StorageSourceDao,
    private val contentLocationDao: ContentLocationDao,
    private val ftsDao: UnifiedSearchFtsDao,
    private val providerRegistry: StorageProviderRegistry,
    private val credentialStore: EncryptedSourceCredentialStore,
    private val storagePaths: AppStoragePaths
) : StorageSourceRepository {

    private val previewLocks = ConcurrentHashMap<String, Mutex>()

    override fun observeSources(): Flow<List<StorageSource>> =
        sourceDao.observeAll().map { rows -> rows.mapNotNull { it.toDomain() } }

    override fun observeEnabledSources(): Flow<List<StorageSource>> =
        sourceDao.observeEnabled().map { rows -> rows.mapNotNull { it.toDomain() } }

    override suspend fun getSources(): List<StorageSource> =
        sourceDao.all().mapNotNull { it.toDomain() }

    override suspend fun getSource(id: String): StorageSource? =
        sourceDao.byId(id)?.toDomain()

    override suspend fun ensureLocalSource(): StorageSource {
        val existing = sourceDao.byId(LOCAL_DEVICE_SOURCE_ID)?.toDomain()
        if (existing != null) return existing
        val now = System.currentTimeMillis()
        val hasAnyDefault = sourceDao.all().any { it.isDefault }
        val defaultRoot = defaultLocalRootPath()
        val entity = StorageSourceEntity(
            id = LOCAL_DEVICE_SOURCE_ID,
            type = StorageProviderType.LOCAL.name,
            displayName = "This Device",
            rootPath = defaultRoot,
            endpoint = null,
            credentialsKey = null,
            legacyChatId = null,
            isEnabled = true,
            isDefault = !hasAnyDefault,
            lastIndexedAt = 0L,
            createdAt = now
        )
        sourceDao.upsert(entity)
        return entity.toDomain()!!
    }

    override suspend fun ensureDownloadsSource(): StorageSource {
        val folderPath = defaultDownloadsRootPath()
        File(folderPath).mkdirs()
        val existing = sourceDao.byId(LOCAL_DOWNLOADS_SOURCE_ID)?.toDomain()
        if (existing != null) {
            if (existing.rootPath != folderPath || !existing.isEnabled) {
                val updated = existing.copy(rootPath = folderPath, isEnabled = true)
                sourceDao.upsert(
                    StorageSourceEntity(
                        id = updated.id,
                        type = updated.type.name,
                        displayName = updated.displayName,
                        rootPath = updated.rootPath,
                        endpoint = updated.endpoint,
                        credentialsKey = updated.credentialsKey,
                        legacyChatId = updated.legacyChatId,
                        isEnabled = true,
                        isDefault = updated.isDefault,
                        lastIndexedAt = updated.lastIndexedAt,
                        createdAt = updated.createdAt
                    )
                )
                return updated
            }
            return existing
        }
        val now = System.currentTimeMillis()
        val entity = StorageSourceEntity(
            id = LOCAL_DOWNLOADS_SOURCE_ID,
            type = StorageProviderType.LOCAL.name,
            displayName = "Downloads",
            rootPath = folderPath,
            endpoint = null,
            credentialsKey = null,
            legacyChatId = null,
            isEnabled = true,
            isDefault = false,
            lastIndexedAt = 0L,
            createdAt = now
        )
        sourceDao.upsert(entity)
        return entity.toDomain()!!
    }

    override suspend fun addOrUpdateSource(
        source: StorageSource,
        rawSecretJson: String?
    ): AppResult<StorageSource> {
        // Deduplicate Google Drive sources by accountEmail so reconnecting the same account
        // updates tokens/scope in place instead of creating duplicate tabs and cards.
        var matchedExisting: StorageSourceEntity? = null
        if (source.type == StorageProviderType.GOOGLE_DRIVE && !rawSecretJson.isNullOrBlank()) {
            val incomingEmail = parseGoogleDriveEmail(rawSecretJson)
            if (!incomingEmail.isNullOrBlank()) {
                val gdriveRows = sourceDao.all().filter {
                    StorageProviderType.fromIdOrName(it.type) == StorageProviderType.GOOGLE_DRIVE
                }
                val matching = gdriveRows.filter { row ->
                    val domainRow = row.toDomain() ?: return@filter false
                    val existingSecret = credentialStore.getDecryptedSecret(domainRow)
                    val existingEmail = existingSecret?.let(::parseGoogleDriveEmail)
                    existingEmail.equals(incomingEmail, ignoreCase = true) ||
                        row.displayName.contains(incomingEmail, ignoreCase = true)
                }
                matchedExisting = matching.firstOrNull { it.id == source.id } ?: matching.firstOrNull()
                // Clean up any extra stale duplicates for this same Google account.
                matching.filter { it.id != matchedExisting?.id }.forEach { dup ->
                    dup.credentialsKey?.let { key ->
                        if (key != matchedExisting?.credentialsKey) credentialStore.deleteSecret(key)
                    }
                    contentLocationDao.deleteLocationsForSource(dup.id)
                    ftsDao.deleteBySourceId(dup.id)
                    sourceDao.delete(dup.id)
                }
            }
        }

        val id = matchedExisting?.id
            ?: source.id.ifBlank { "${source.type.id}:${UUID.randomUUID().toString().take(8)}" }
        val credKey = if (!rawSecretJson.isNullOrBlank()) {
            matchedExisting?.credentialsKey ?: source.credentialsKey ?: "src_${id.replace(":", "_")}"
        } else {
            matchedExisting?.credentialsKey ?: source.credentialsKey
        }
        if (!rawSecretJson.isNullOrBlank() && credKey != null) {
            credentialStore.writeSecret(credKey, rawSecretJson)
        }
        val entity = StorageSourceEntity(
            id = id,
            type = source.type.name,
            displayName = source.displayName.trim().ifBlank { source.type.displayName },
            rootPath = source.rootPath?.takeIf { it.isNotBlank() },
            endpoint = source.endpoint?.takeIf { it.isNotBlank() },
            credentialsKey = credKey,
            legacyChatId = source.legacyChatId,
            isEnabled = source.isEnabled,
            isDefault = matchedExisting?.isDefault ?: source.isDefault,
            lastIndexedAt = matchedExisting?.lastIndexedAt ?: source.lastIndexedAt,
            createdAt = matchedExisting?.createdAt
                ?: if (source.createdAt > 0L) source.createdAt else System.currentTimeMillis()
        )
        sourceDao.upsert(entity)
        if (entity.isDefault) {
            sourceDao.setDefault(entity.id)
        }
        return AppResult.Success(entity.toDomain()!!)
    }

    private fun parseGoogleDriveEmail(rawSecretJson: String): String? =
        runCatching {
            dedupJson.decodeFromString(GoogleDriveCredentialsConfig.serializer(), rawSecretJson)
                .accountEmail
                .trim()
                .lowercase()
                .takeIf { it.isNotBlank() }
        }.getOrNull()

    override suspend fun getDecryptedSecret(source: StorageSource): String? =
        credentialStore.getDecryptedSecret(source)

    override suspend fun renameSource(id: String, newName: String): AppResult<Unit> {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return AppResult.Failure(AppError.UnsupportedOperation("Source name cannot be empty"))
        sourceDao.rename(id, trimmed)
        return AppResult.Success(Unit)
    }

    override suspend fun setDefaultSource(id: String): AppResult<Unit> {
        sourceDao.byId(id) ?: return AppResult.Failure(AppError.NotFound)
        sourceDao.setDefault(id)
        return AppResult.Success(Unit)
    }

    override suspend fun removeSource(id: String): AppResult<Unit> {
        if (id == LOCAL_DEVICE_SOURCE_ID || id == LOCAL_DOWNLOADS_SOURCE_ID) {
            return AppResult.Failure(AppError.UnsupportedOperation("Built-in local drives cannot be removed"))
        }
        val existing = sourceDao.byId(id) ?: return AppResult.Failure(AppError.NotFound)
        existing.credentialsKey?.let { key ->
            credentialStore.deleteSecret(key)
        }
        contentLocationDao.deleteLocationsForSource(id)
        ftsDao.deleteBySourceId(id)
        sourceDao.delete(id)
        return AppResult.Success(Unit)
    }

    override suspend fun testConnection(
        source: StorageSource,
        rawSecretJson: String?
    ): AppResult<Unit> {
        val provider = providerRegistry.providerOf(source.type)
            ?: return AppResult.Failure(AppError.UnsupportedOperation("Provider ${source.type.displayName} is not registered"))
        val tempKey = if (!rawSecretJson.isNullOrBlank()) {
            "tmp_${UUID.randomUUID().toString().replace("-", "")}".also {
                credentialStore.writeSecret(it, rawSecretJson)
            }
        } else {
            null
        }
        return try {
            val effective = if (tempKey != null) source.copy(credentialsKey = tempKey) else source
            provider.testConnection(effective)
        } finally {
            if (tempKey != null) {
                credentialStore.deleteSecret(tempKey)
            }
        }
    }

    override suspend fun listEntries(
        sourceId: String,
        path: String,
        includeHidden: Boolean
    ): AppResult<List<StorageEntry>> {
        val source = getSource(sourceId) ?: return AppResult.Failure(AppError.NotFound)
        val provider = providerRegistry.providerOf(source.type)
            ?: return AppResult.Failure(AppError.UnsupportedOperation("Provider ${source.type.displayName} is not available"))
        val result = provider.listEntries(source, path, includeHidden)
        if (result is AppResult.Success) {
            val now = System.currentTimeMillis()
            sourceDao.setLastIndexedAt(sourceId, now)
            val sourcesById = getSources().associateBy { it.id }
            val visible = if (includeHidden) {
                result.value
            } else {
                result.value.filterNot { it.name.startsWith(".") }
            }
            val enriched = visible.map { entry ->
                if (!entry.isDirectory) {
                    indexEntryLocationInternal(entry, entry.contentHashSha256)
                }
                val hash = entry.contentHashSha256
                val badges = if (!hash.isNullOrBlank()) {
                    locationsForHashWithSources(hash, sourcesById)
                } else {
                    entry.locations
                }
                val cachedPreviewPath = if (!entry.isDirectory && entry.localPath.isNullOrBlank()) {
                    remotePreviewFileFor(entry)
                        .takeIf { isValidCachedPreview(it, entry.sizeBytes) }
                        ?.absolutePath
                } else {
                    null
                }
                when {
                    badges.isNotEmpty() && cachedPreviewPath != null ->
                        entry.copy(locations = badges, localPath = cachedPreviewPath)
                    badges.isNotEmpty() -> entry.copy(locations = badges)
                    cachedPreviewPath != null -> entry.copy(localPath = cachedPreviewPath)
                    else -> entry
                }
            }
            return AppResult.Success(enriched)
        }
        return result
    }

    override suspend fun scanLocalCategory(
        sourceId: String,
        category: DeviceFileCategory,
        includeHidden: Boolean,
        limit: Int
    ): AppResult<List<StorageEntry>> {
        val source = getSource(sourceId) ?: return AppResult.Failure(AppError.NotFound)
        val provider = providerRegistry.providerOf(source.type)
            ?: return AppResult.Failure(AppError.UnsupportedOperation("Provider ${source.type.displayName} is not available"))
        val result = provider.scanByCategory(source, category, includeHidden, limit)
        if (result is AppResult.Success) {
            val sourcesById = getSources().associateBy { it.id }
            val visible = if (includeHidden) {
                result.value
            } else {
                result.value.filterNot { it.name.startsWith(".") }
            }
            val enriched = visible.map { entry ->
                val hash = entry.contentHashSha256
                val badges = if (!hash.isNullOrBlank()) {
                    locationsForHashWithSources(hash, sourcesById)
                } else {
                    entry.locations
                }
                val cachedPreviewPath = if (!entry.isDirectory && entry.localPath.isNullOrBlank()) {
                    remotePreviewFileFor(entry)
                        .takeIf { isValidCachedPreview(it, entry.sizeBytes) }
                        ?.absolutePath
                } else {
                    null
                }
                when {
                    badges.isNotEmpty() && cachedPreviewPath != null ->
                        entry.copy(locations = badges, localPath = cachedPreviewPath)
                    badges.isNotEmpty() -> entry.copy(locations = badges)
                    cachedPreviewPath != null -> entry.copy(localPath = cachedPreviewPath)
                    else -> entry
                }
            }
            return AppResult.Success(enriched)
        }
        return result
    }

    override suspend fun createFolder(
        sourceId: String,
        parentPath: String,
        name: String
    ): AppResult<StorageEntry> {
        val source = getSource(sourceId) ?: return AppResult.Failure(AppError.NotFound)
        val provider = providerRegistry.providerOf(source.type)
            ?: return AppResult.Failure(AppError.UnsupportedOperation("Provider ${source.type.displayName} is not available"))
        return provider.createFolder(source, parentPath, name)
    }

    override suspend fun uploadLocalFile(
        sourceId: String,
        parentPath: String,
        localFilePath: String,
        fileName: String,
        mimeType: String?
    ): AppResult<StorageEntry> = withContext(Dispatchers.IO) {
        val source = getSource(sourceId) ?: return@withContext AppResult.Failure(AppError.NotFound)
        val provider = providerRegistry.providerOf(source.type) as? StreamingStorageProvider
            ?: return@withContext AppResult.Failure(
                AppError.UnsupportedOperation("Provider ${source.type.displayName} does not support uploads")
            )
        val file = File(localFilePath)
        if (!file.isFile) {
            return@withContext AppResult.Failure(AppError.NotFound)
        }
        val cleanName = fileName.trim().ifBlank { file.name }
        val resolvedMime = mimeType?.takeIf { it.isNotBlank() } ?: MimeTypes.fromFileName(cleanName)
        val result = runCatching {
            file.inputStream().buffered().use { input ->
                provider.writeStream(
                    source = source,
                    parentPath = parentPath,
                    name = cleanName,
                    mimeType = resolvedMime,
                    sizeBytes = file.length(),
                    input = input,
                    onProgress = {}
                )
            }
        }.getOrElse { err ->
            AppResult.Failure(AppError.TransferFailed(err.message ?: "Upload failed"))
        }
        if (result is AppResult.Success) {
            runCatching { indexEntryLocation(result.value, result.value.contentHashSha256) }
        }
        result
    }

    override suspend fun renameEntry(
        sourceId: String,
        path: String,
        newName: String
    ): AppResult<StorageEntry> {
        val source = getSource(sourceId) ?: return AppResult.Failure(AppError.NotFound)
        val provider = providerRegistry.providerOf(source.type)
            ?: return AppResult.Failure(AppError.UnsupportedOperation("Provider ${source.type.displayName} is not available"))
        return provider.renameEntry(source, path, newName)
    }

    override suspend fun deleteEntry(sourceId: String, path: String): AppResult<Unit> {
        val source = getSource(sourceId) ?: return AppResult.Failure(AppError.NotFound)
        val provider = providerRegistry.providerOf(source.type)
            ?: return AppResult.Failure(AppError.UnsupportedOperation("Provider ${source.type.displayName} is not available"))
        val result = provider.deleteEntry(source, path)
        if (result is AppResult.Success) {
            contentLocationDao.locationByRemoteObject(sourceId, path)?.let { loc ->
                contentLocationDao.deleteLocation(loc.locationId)
            }
            ftsDao.deleteByEntryId("$sourceId::$path")
        }
        return result
    }

    override suspend fun moveEntry(
        sourceId: String,
        sourcePath: String,
        targetParentPath: String
    ): AppResult<StorageEntry> {
        val source = getSource(sourceId) ?: return AppResult.Failure(AppError.NotFound)
        val provider = providerRegistry.providerOf(source.type)
            ?: return AppResult.Failure(AppError.UnsupportedOperation("Provider ${source.type.displayName} is not available"))
        return provider.moveEntry(source, sourcePath, targetParentPath)
    }

    override suspend fun copyEntry(
        sourceId: String,
        sourcePath: String,
        targetParentPath: String
    ): AppResult<StorageEntry> {
        val source = getSource(sourceId) ?: return AppResult.Failure(AppError.NotFound)
        val provider = providerRegistry.providerOf(source.type)
            ?: return AppResult.Failure(AppError.UnsupportedOperation("Provider ${source.type.displayName} is not available"))
        return provider.copyEntry(source, sourcePath, targetParentPath)
    }

    override suspend fun freeAndTotalBytes(sourceId: String, path: String?): Pair<Long, Long>? {
        val source = getSource(sourceId) ?: return null
        val provider = providerRegistry.providerOf(source.type) ?: return null
        return provider.freeAndTotalBytes(source, path)
    }

    override suspend fun indexEntryLocation(entry: StorageEntry, sha256: String?) {
        indexEntryLocationInternal(entry, sha256)
    }

    private suspend fun indexEntryLocationInternal(entry: StorageEntry, sha256: String?) {
        val now = System.currentTimeMillis()
        val normalizedHash = sha256?.takeIf { it.isNotBlank() }
        val existingContent = normalizedHash?.let { contentLocationDao.contentBySha256(it) }
        val contentId = existingContent?.contentId
            ?: normalizedHash?.let { "sha256:$it" }
            ?: "entry:${entry.sourceId}:${entry.remoteObjectId ?: entry.path}"
        val mime = entry.mimeType.ifBlank { MimeTypes.fromFileName(entry.name) }
        contentLocationDao.upsertContent(
            ContentObjectEntity(
                contentId = contentId,
                sha256 = normalizedHash ?: existingContent?.sha256,
                sizeBytes = entry.sizeBytes,
                mimeType = mime,
                category = FileCategory.fromMimeType(mime),
                updatedAt = now
            )
        )
        val remoteId = entry.remoteObjectId ?: entry.path
        val locationId = "${entry.sourceId}::$remoteId"
        contentLocationDao.upsertLocation(
            FileLocationEntity(
                locationId = locationId,
                contentId = contentId,
                sourceId = entry.sourceId,
                containerId = entry.parentPath,
                remoteObjectId = remoteId,
                relativePath = entry.path,
                displayName = entry.name,
                isEncrypted = entry.isEncrypted,
                partCount = 1,
                verifiedAt = if (normalizedHash != null) now else null,
                syncStatus = "SYNCED",
                modifiedAt = entry.modifiedAt.takeIf { it > 0L } ?: now
            )
        )
        ftsDao.insert(
            UnifiedSearchFtsEntity(
                entryId = entry.entryId,
                sourceId = entry.sourceId,
                name = entry.name,
                relativePath = entry.path,
                tagsText = "",
                noteText = ""
            )
        )
    }

    override fun observeLocationsForHash(sha256: String): Flow<List<FileLocationBadge>> = combine(
        contentLocationDao.observeAllLocations(),
        sourceDao.observeAll()
    ) { locations, sources ->
        val sourcesById = sources.mapNotNull { it.toDomain() }.associateBy { it.id }
        val contentId = "sha256:$sha256"
        locations
            .filter { it.contentId == contentId }
            .mapNotNull { loc -> loc.toBadge(sourcesById[loc.sourceId]) }
    }

    override suspend fun locationsForHash(sha256: String): List<FileLocationBadge> {
        val sourcesById = getSources().associateBy { it.id }
        return locationsForHashWithSources(sha256, sourcesById)
    }

    override fun observeAllLocations(): Flow<List<FileLocationBadge>> = combine(
        contentLocationDao.observeAllLocations(),
        sourceDao.observeAll()
    ) { locations, sources ->
        val sourcesById = sources.mapNotNull { it.toDomain() }.associateBy { it.id }
        locations.mapNotNull { loc -> loc.toBadge(sourcesById[loc.sourceId]) }
    }

    override fun observeCrossSourceMirrors(): Flow<List<CrossSourceMirrorGroup>> = combine(
        contentLocationDao.observeAllContents(),
        contentLocationDao.observeAllLocations(),
        sourceDao.observeAll()
    ) { contents, locations, sources ->
        val contentById = contents.associateBy { it.contentId }
        val sourcesById = sources.mapNotNull { it.toDomain() }.associateBy { it.id }
        val records = locations.mapNotNull { loc ->
            val content = contentById[loc.contentId] ?: return@mapNotNull null
            val sha = content.sha256?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val source = sourcesById[loc.sourceId] ?: return@mapNotNull null
            CrossSourceLocationRecord(
                sha256 = sha,
                displayName = loc.displayName,
                sizeBytes = content.sizeBytes,
                sourceId = source.id,
                sourceType = source.type,
                sourceName = source.displayName,
                locationId = loc.locationId,
                localPath = if (source.type == StorageProviderType.LOCAL) loc.remoteObjectId else null
            )
        }
        StorageInsightsAnalyzer.analyzeCrossSourceMirrors(records)
    }

    override suspend fun freeUpLocalMirrors(localPaths: List<String>): AppResult<Int> {
        var deleted = 0
        for (path in localPaths.distinct()) {
            val res = deleteEntry(LOCAL_DEVICE_SOURCE_ID, path)
            if (res is AppResult.Success) {
                deleted++
            }
        }
        return AppResult.Success(deleted)
    }

    override suspend fun materializeEntryForPreview(
        entry: StorageEntry,
        maxBytes: Long
    ): AppResult<String> = withContext(Dispatchers.IO) {
        val existingLocal = entry.localPath?.takeIf { it.isNotBlank() && File(it).isFile }
        if (existingLocal != null) {
            return@withContext AppResult.Success(existingLocal)
        }
        if (entry.isDirectory) {
            return@withContext AppResult.Failure(AppError.UnsupportedOperation("Cannot preview a folder"))
        }
        if (entry.sizeBytes > 0L && entry.sizeBytes > maxBytes) {
            return@withContext AppResult.Failure(AppError.UnsupportedOperation("File exceeds preview limit"))
        }

        val cacheFile = remotePreviewFileFor(entry)
        val lock = previewLocks.computeIfAbsent(cacheFile.absolutePath) { Mutex() }
        lock.withLock {
            if (isValidCachedPreview(cacheFile, entry.sizeBytes)) {
                cacheFile.setLastModified(System.currentTimeMillis())
                return@withContext AppResult.Success(cacheFile.absolutePath)
            }

            val source = getSource(entry.sourceId)
                ?: return@withContext AppResult.Failure(AppError.NotFound)
            val provider = providerRegistry.providerOf(source.type) as? StreamingStorageProvider
                ?: return@withContext AppResult.Failure(
                    AppError.UnsupportedOperation("${source.type.displayName} does not support streaming preview")
                )

            val streamResult = provider.openReadStream(source, entry, offset = 0L)
            if (streamResult is AppResult.Failure) {
                return@withContext streamResult
            }
            val input = (streamResult as AppResult.Success).value
            cacheFile.parentFile?.mkdirs()
            val tmpFile = File(cacheFile.parentFile, "${cacheFile.name}.part.${UUID.randomUUID().toString().take(8)}")
            try {
                var written = 0L
                input.use { src ->
                    tmpFile.outputStream().buffered().use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val read = src.read(buf)
                            if (read <= 0) break
                            written += read
                            if (written > maxBytes) {
                                return@withContext AppResult.Failure(
                                    AppError.UnsupportedOperation("File exceeds preview limit")
                                )
                            }
                            out.write(buf, 0, read)
                        }
                    }
                }
                if (cacheFile.exists()) cacheFile.delete()
                if (!tmpFile.renameTo(cacheFile)) {
                    tmpFile.copyTo(cacheFile, overwrite = true)
                    tmpFile.delete()
                }
                evictRemotePreviewCacheIfNeeded(keepFile = cacheFile)
                AppResult.Success(cacheFile.absolutePath)
            } catch (e: CancellationException) {
                tmpFile.delete()
                throw e
            } catch (e: Exception) {
                tmpFile.delete()
                AppResult.Failure(AppError.TransferFailed(e.message ?: "Could not load remote file"))
            } finally {
                if (tmpFile.exists()) tmpFile.delete()
            }
        }
    }

    private fun remotePreviewFileFor(entry: StorageEntry): File {
        val root = File(storagePaths.cacheDir, REMOTE_PREVIEW_DIR)
        val identity = "${entry.sourceId}|${entry.remoteObjectId.orEmpty()}|${entry.path}|${entry.sizeBytes}|${entry.modifiedAt}"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(identity.toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(24)
        val cleaned = entry.name
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[\\r\\n\\u0000/:*?\"<>|]"), "_")
            .trim()
            .ifBlank { digest }
        val safeName = if (cleaned.length <= 120) {
            cleaned
        } else {
            val dot = cleaned.lastIndexOf('.')
            if (dot > 0 && cleaned.length - dot <= 12) {
                val ext = cleaned.substring(dot)
                cleaned.substring(0, (120 - ext.length).coerceAtLeast(1)) + ext
            } else {
                cleaned.take(120)
            }
        }
        return File(File(root, digest), safeName)
    }

    private fun isValidCachedPreview(file: File, expectedSize: Long): Boolean {
        if (!file.isFile) return false
        val len = file.length()
        if (len <= 0L) return false
        return expectedSize <= 0L || len == expectedSize
    }

    private fun evictRemotePreviewCacheIfNeeded(keepFile: File) {
        val root = File(storagePaths.cacheDir, REMOTE_PREVIEW_DIR)
        if (!root.isDirectory) return
        val files = root.walkTopDown()
            .filter { it.isFile && !it.name.contains(".part.") }
            .toList()
        var total = files.sumOf { it.length() }
        if (total <= MAX_REMOTE_PREVIEW_CACHE_BYTES) return
        for (candidate in files.sortedBy { it.lastModified() }) {
            if (total <= MAX_REMOTE_PREVIEW_CACHE_BYTES) break
            if (candidate.absolutePath == keepFile.absolutePath) continue
            val len = candidate.length()
            if (candidate.delete()) {
                total -= len
                candidate.parentFile?.takeIf { it != root && it.list()?.isEmpty() == true }?.delete()
            }
        }
    }

    private suspend fun locationsForHashWithSources(
        sha256: String,
        sourcesById: Map<String, StorageSource>
    ): List<FileLocationBadge> {
        val content = contentLocationDao.contentBySha256(sha256) ?: return emptyList()
        return contentLocationDao.locationsForContent(content.contentId)
            .mapNotNull { loc -> loc.toBadge(sourcesById[loc.sourceId]) }
    }

    private fun FileLocationEntity.toBadge(source: StorageSource?): FileLocationBadge? {
        val resolvedSource = source ?: return null
        return FileLocationBadge(
            sourceId = resolvedSource.id,
            sourceName = resolvedSource.displayName,
            sourceType = resolvedSource.type,
            remoteObjectId = remoteObjectId,
            isEncrypted = isEncrypted,
            verifiedAt = verifiedAt
        )
    }

    private fun localProviderOrNull(): LocalStorageProvider? =
        providerRegistry.providerOf(StorageProviderType.LOCAL) as? LocalStorageProvider

    override fun supportsDeviceTrash(): Boolean =
        localProviderOrNull()?.supportsDeviceTrash == true

    override suspend fun isMediaStoreTrashCandidate(path: String): Boolean =
        localProviderOrNull()?.isMediaStoreTrashCandidate(path) == true

    override suspend fun moveToDeviceTrash(paths: List<String>): DeviceTrashOperationResult =
        localProviderOrNull()?.moveToDeviceTrash(paths) ?: DeviceTrashOperationResult.Unsupported

    override suspend fun listDeviceTrash(): List<DeviceTrashItem> =
        localProviderOrNull()?.listDeviceTrash().orEmpty()

    override suspend fun restoreDeviceTrash(items: List<DeviceTrashItem>): DeviceTrashOperationResult =
        localProviderOrNull()?.restoreFromDeviceTrash(items) ?: DeviceTrashOperationResult.Unsupported

    override suspend fun deleteDeviceTrashForever(items: List<DeviceTrashItem>): DeviceTrashOperationResult =
        localProviderOrNull()?.deleteFromDeviceTrashForever(items) ?: DeviceTrashOperationResult.Unsupported

    private fun StorageSourceEntity.toDomain(): StorageSource? {
        val parsedType = StorageProviderType.fromIdOrName(type) ?: return null
        return StorageSource(
            id = id,
            type = parsedType,
            displayName = displayName,
            rootPath = rootPath,
            endpoint = endpoint,
            credentialsKey = credentialsKey,
            legacyChatId = legacyChatId,
            isEnabled = isEnabled,
            isDefault = isDefault,
            lastIndexedAt = lastIndexedAt,
            createdAt = createdAt
        )
    }

    private fun defaultLocalRootPath(): String {
        val ext = storagePaths.externalStorageRoot?.takeIf { it.isDirectory }?.absolutePath
        if (ext != null) return ext
        val home = System.getProperty("user.home")?.takeIf { it.isNotBlank() }
        return if (home != null && File(home).isDirectory) {
            home
        } else {
            storagePaths.filesDir.absolutePath
        }
    }

    private fun defaultDownloadsRootPath(): String {
        val ext = storagePaths.externalStorageRoot?.takeIf { it.isDirectory }
        if (ext != null) {
            val downloadsPlural = File(ext, "Downloads")
            val downloadSingular = File(ext, "Download")
            return when {
                // Desktop (Linux/Windows/macOS) uses plural "Downloads"; Android uses singular "Download".
                downloadsPlural.isDirectory -> File(downloadsPlural, "Arzhiva/Downloads").absolutePath
                downloadSingular.isDirectory -> File(downloadSingular, "Arzhiva/Downloads").absolutePath
                else -> File(downloadSingular, "Arzhiva/Downloads").absolutePath
            }
        }
        val home = System.getProperty("user.home")?.takeIf { it.isNotBlank() }?.let(::File)
        return if (home != null && home.isDirectory) {
            File(home, "Downloads/Arzhiva/Downloads").absolutePath
        } else {
            File(storagePaths.filesDir, "Downloads").absolutePath
        }
    }

    companion object {
        private val dedupJson = Json { ignoreUnknownKeys = true }
        const val LOCAL_DEVICE_SOURCE_ID = StorageSourceRepository.LOCAL_DEVICE_SOURCE_ID
        const val LOCAL_DOWNLOADS_SOURCE_ID = StorageSourceRepository.LOCAL_DOWNLOADS_SOURCE_ID
        private const val REMOTE_PREVIEW_DIR = "remote_preview"
        private const val MAX_REMOTE_PREVIEW_CACHE_BYTES = 250L * 1024L * 1024L
    }
}
