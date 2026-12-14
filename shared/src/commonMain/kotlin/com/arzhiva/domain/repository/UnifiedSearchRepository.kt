package com.arzhiva.domain.repository

import com.arzhiva.domain.storage.StorageEntry
import com.arzhiva.domain.storage.StorageProviderType

data class UnifiedSearchHit(
    val entryId: String,
    val sourceId: String,
    val sourceName: String,
    val sourceType: StorageProviderType,
    val name: String,
    val relativePath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val mimeType: String,
    val localPath: String? = null,
    val legacyFileId: String? = null,
    val tagIds: List<String> = emptyList()
)

interface UnifiedSearchRepository {

    suspend fun indexEntries(sourceId: String, entries: List<StorageEntry>)

    suspend fun removeSourceIndex(sourceId: String)

    suspend fun search(
        query: String,
        sourceIdFilter: String? = null,
        tagIdFilter: String? = null,
        limit: Int = 200
    ): List<UnifiedSearchHit>
}
