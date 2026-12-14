package com.drdisagree.teledrive.data.repository

import com.drdisagree.teledrive.core.files.MimeTypes
import com.drdisagree.teledrive.data.local.dao.ContentLocationDao
import com.drdisagree.teledrive.data.local.dao.StorageSourceDao
import com.drdisagree.teledrive.data.local.dao.TagDao
import com.drdisagree.teledrive.data.local.dao.UnifiedSearchFtsDao
import com.drdisagree.teledrive.data.local.entity.UnifiedSearchFtsEntity
import com.drdisagree.teledrive.domain.repository.StorageSourceRepository
import com.drdisagree.teledrive.domain.repository.UnifiedSearchHit
import com.drdisagree.teledrive.domain.repository.UnifiedSearchRepository
import com.drdisagree.teledrive.domain.storage.StorageEntry
import com.drdisagree.teledrive.domain.storage.StorageProviderType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class UnifiedSearchRepositoryImpl(
    private val ftsDao: UnifiedSearchFtsDao,
    private val contentLocationDao: ContentLocationDao,
    private val sourceDao: StorageSourceDao,
    private val tagDao: TagDao,
    private val sourceRepository: StorageSourceRepository
) : UnifiedSearchRepository {

    override suspend fun indexEntries(sourceId: String, entries: List<StorageEntry>) {
        if (entries.isEmpty()) return
        withContext(Dispatchers.IO) {
            val ftsRows = entries.map { entry ->
                val tagsText = tagDao.tagsForFile(entry.entryId).joinToString(" ") { it.name }
                UnifiedSearchFtsEntity(
                    entryId = entry.entryId,
                    sourceId = sourceId,
                    name = entry.name,
                    relativePath = entry.path,
                    tagsText = tagsText,
                    noteText = ""
                )
            }
            ftsRows.forEach { ftsRow ->
                ftsDao.deleteByEntryId(ftsRow.entryId)
            }
            ftsDao.insertAll(ftsRows)
            entries.forEach { entry ->
                if (!entry.isDirectory) {
                    sourceRepository.indexEntryLocation(entry, entry.contentHashSha256)
                }
            }
        }
    }

    override suspend fun removeSourceIndex(sourceId: String) {
        withContext(Dispatchers.IO) {
            ftsDao.deleteBySourceId(sourceId)
        }
    }

    override suspend fun search(
        query: String,
        sourceIdFilter: String?,
        tagIdFilter: String?,
        limit: Int
    ): List<UnifiedSearchHit> = withContext(Dispatchers.IO) {
        val ftsQuery = buildFtsPrefixQuery(query)
        val taggedIds = tagIdFilter?.let { tagDao.observeFileIdsForTag(it).first().toSet() }

        if (ftsQuery == null && taggedIds == null && sourceIdFilter == null) {
            return@withContext emptyList()
        }

        val matchingIds = if (ftsQuery != null) {
            runCatching {
                if (sourceIdFilter != null) {
                    ftsDao.searchEntryIdsInSource(sourceIdFilter, ftsQuery)
                } else {
                    ftsDao.searchEntryIds(ftsQuery)
                }
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val sourcesById = sourceDao.all().mapNotNull { row ->
            val type = StorageProviderType.fromIdOrName(row.type) ?: return@mapNotNull null
            row.id to (row.displayName to type)
        }.toMap()

        val allLocations = contentLocationDao.observeAllLocations().first()
        val locByLocationId = allLocations.associateBy { it.locationId }
        val contentsById = contentLocationDao.observeAllContents().first().associateBy { it.contentId }

        val candidateIds = when {
            ftsQuery != null && taggedIds != null -> matchingIds.filter { it in taggedIds }
            ftsQuery != null -> matchingIds
            taggedIds != null -> taggedIds.toList()
            else -> allLocations
                .filter { sourceIdFilter == null || it.sourceId == sourceIdFilter }
                .map { it.locationId }
        }

        candidateIds
            .distinct()
            .mapNotNull { entryId ->
                val loc = locByLocationId[entryId]
                val resolvedSourceId = loc?.sourceId ?: entryId.substringBefore("::", "")
                if (sourceIdFilter != null && resolvedSourceId != sourceIdFilter) return@mapNotNull null
                val (sourceName, sourceType) = sourcesById[resolvedSourceId]
                    ?: ("Source" to StorageProviderType.LOCAL)
                val content = loc?.let { contentsById[it.contentId] }
                val path = loc?.relativePath ?: entryId.substringAfter("::", "")
                val name = loc?.displayName ?: path.substringAfterLast('/').substringAfterLast('\\').ifBlank { entryId }
                val tags = tagDao.tagsForFile(entryId).map { it.id }
                UnifiedSearchHit(
                    entryId = entryId,
                    sourceId = resolvedSourceId,
                    sourceName = sourceName,
                    sourceType = sourceType,
                    name = name,
                    relativePath = path,
                    isDirectory = content?.mimeType == "inode/directory",
                    sizeBytes = content?.sizeBytes ?: 0L,
                    mimeType = content?.mimeType ?: MimeTypes.fromFileName(name),
                    localPath = if (sourceType == StorageProviderType.LOCAL) loc?.remoteObjectId ?: path else null,
                    legacyFileId = null,
                    tagIds = tags
                )
            }
            .take(limit)
    }

    internal fun buildFtsPrefixQuery(rawQuery: String): String? {
        val tokens = rawQuery
            .trim()
            .split(Regex("\\s+"))
            .map { token -> token.filter { it.isLetterOrDigit() || it == '_' } }
            .filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return null
        return tokens.joinToString(" ") { "$it*" }
    }
}
