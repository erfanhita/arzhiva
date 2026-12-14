package com.drdisagree.teledrive.data.repository

import com.drdisagree.teledrive.core.common.AppError
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.MimeTypes
import com.drdisagree.teledrive.data.local.dao.ContentLocationDao
import com.drdisagree.teledrive.data.local.dao.StorageSourceDao
import com.drdisagree.teledrive.data.local.dao.UnifiedSearchFtsDao
import com.drdisagree.teledrive.data.local.entity.ContentObjectEntity
import com.drdisagree.teledrive.data.local.entity.FileLocationEntity
import com.drdisagree.teledrive.data.local.entity.StorageSourceEntity
import com.drdisagree.teledrive.data.local.entity.UnifiedSearchFtsEntity
import com.drdisagree.teledrive.domain.insights.CrossSourceLocationRecord
import com.drdisagree.teledrive.domain.insights.CrossSourceMirrorGroup
import com.drdisagree.teledrive.domain.insights.StorageInsightsAnalyzer
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.repository.StorageSourceRepository
import com.drdisagree.teledrive.domain.storage.DeviceFileCategory
import com.drdisagree.teledrive.domain.storage.FileLocationBadge
import com.drdisagree.teledrive.domain.storage.StorageEntry
import com.drdisagree.teledrive.domain.storage.StorageProviderRegistry
import com.drdisagree.teledrive.domain.storage.StorageProviderType
import com.drdisagree.teledrive.domain.storage.StorageSource
import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class StorageSourceRepositoryImpl(
    private val sourceDao: StorageSourceDao,
    private val contentLocationDao: ContentLocationDao,
    private val ftsDao: UnifiedSearchFtsDao,
    private val providerRegistry: StorageProviderRegistry,
    private val credentialStore: EncryptedSourceCredentialStore,
    private val storagePaths: AppStoragePaths
) : StorageSourceRepository {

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
                if (badges.isNotEmpty()) entry.copy(locations = badges) else entry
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
                if (badges.isNotEmpty()) entry.copy(locations = badges) else entry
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
    }
}
