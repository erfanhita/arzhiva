package com.drdisagree.teledrive.domain.repository

import kotlinx.coroutines.flow.Flow

interface CacheRepository {

    fun observeStats(): Flow<CacheStats>

    suspend fun refreshStats()

    suspend fun clearThumbnails()

    suspend fun clearLinkThumbnails()

    suspend fun clearTemp()

    suspend fun clearAll()

    suspend fun enforceLimit(maxBytes: Long)

    suspend fun touchPreviewCache(path: String)

    suspend fun recordPreviewCache(fileId: String, path: String, sizeBytes: Long)

    suspend fun dropOlderPreviewCaches(fileId: String, currentPath: String)
}
