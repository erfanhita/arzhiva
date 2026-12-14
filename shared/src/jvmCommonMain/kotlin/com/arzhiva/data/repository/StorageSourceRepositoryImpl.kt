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
import com.arzhiva.domain.storage.FileLocationBadge
import com.arzhiva.domain.storage.StorageEntry
import com.arzhiva.domain.storage.StorageProviderRegistry
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource
import com.arzhiva.domain.storage.StreamingStorageProvider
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

    override suspend fun addOrUpdateSource(
        source: StorageSource,
        rawSecretJson: String?
    ): AppResult<StorageSource> {
        val id = source.id.ifBlank { "${source.type.id}:${UUID.randomUUID().toString().take(8)}" }
        val credKey = if (!rawSecretJson.isNullOrBlank()) {
            source.credentialsKey ?: "src_${id.replace(":", "_")}"
        } else {
            source.credentialsKey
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
            isDefault = source.isDefault,
            lastIndexedAt = source.lastIndexedAt,
            createdAt = if (source.createdAt > 0L) source.createdAt else System.currentTimeMillis()
        )
        sourceDao.upsert(entity)
        if (entity.isDefault) {
            sourceDao.setDefault(entity.id)
        }
        return AppResult.Success(entity.toDomain()!!)
    }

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
        if (id == LOCAL_DEVICE_SOURCE_ID) {
            return AppResult.Failure(AppError.UnsupportedOperation("Default device source cannot be removed"))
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
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("${entry.sourceId}|${entry.path}|${entry.sizeBytes}|${entry.modifiedAt}".toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(24)
        val safeName = entry.name
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[\\r\\n\\u0000/:*?\"<>|]"), "_")
            .trim()
            .ifBlank { digest }
            .take(120)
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

    companion object {
        const val LOCAL_DEVICE_SOURCE_ID = "local:device"
        private const val REMOTE_PREVIEW_DIR = "remote_preview"
        private const val MAX_REMOTE_PREVIEW_CACHE_BYTES = 250L * 1024L * 1024L
    }
}
