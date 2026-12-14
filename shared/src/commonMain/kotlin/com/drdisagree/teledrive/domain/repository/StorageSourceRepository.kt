package com.drdisagree.teledrive.domain.repository

import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.domain.insights.CrossSourceMirrorGroup
import com.drdisagree.teledrive.domain.storage.DeviceFileCategory
import com.drdisagree.teledrive.domain.storage.FileLocationBadge
import com.drdisagree.teledrive.domain.storage.StorageEntry
import com.drdisagree.teledrive.domain.storage.StorageProviderType
import com.drdisagree.teledrive.domain.storage.StorageSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface StorageSourceRepository {

    fun observeSources(): Flow<List<StorageSource>>

    fun observeEnabledSources(): Flow<List<StorageSource>>

    suspend fun getSources(): List<StorageSource>

    suspend fun getSource(id: String): StorageSource?

    suspend fun ensureLocalSource(): StorageSource

    suspend fun addOrUpdateSource(
        source: StorageSource,
        rawSecretJson: String? = null
    ): AppResult<StorageSource>

    suspend fun getDecryptedSecret(source: StorageSource): String?

    suspend fun renameSource(id: String, newName: String): AppResult<Unit>

    suspend fun setDefaultSource(id: String): AppResult<Unit>

    suspend fun removeSource(id: String): AppResult<Unit>

    suspend fun testConnection(source: StorageSource, rawSecretJson: String? = null): AppResult<Unit>

    suspend fun listEntries(
        sourceId: String,
        path: String = "",
        includeHidden: Boolean = false
    ): AppResult<List<StorageEntry>>

    suspend fun scanLocalCategory(
        sourceId: String,
        category: DeviceFileCategory,
        includeHidden: Boolean = false,
        limit: Int = 1200
    ): AppResult<List<StorageEntry>> = AppResult.Success(emptyList())

    suspend fun createFolder(sourceId: String, parentPath: String, name: String): AppResult<StorageEntry>

    suspend fun renameEntry(sourceId: String, path: String, newName: String): AppResult<StorageEntry>

    suspend fun deleteEntry(sourceId: String, path: String): AppResult<Unit>

    suspend fun moveEntry(
        sourceId: String,
        sourcePath: String,
        targetParentPath: String
    ): AppResult<StorageEntry>

    suspend fun indexEntryLocation(
        entry: StorageEntry,
        sha256: String? = entry.contentHashSha256
    )

    fun observeLocationsForHash(sha256: String): Flow<List<FileLocationBadge>>

    suspend fun locationsForHash(sha256: String): List<FileLocationBadge>

    fun observeAllLocations(): Flow<List<FileLocationBadge>>

    fun observeCrossSourceMirrors(): Flow<List<CrossSourceMirrorGroup>> = flowOf(emptyList())

    suspend fun freeUpLocalMirrors(localPaths: List<String>): AppResult<Int> = AppResult.Success(0)
}
