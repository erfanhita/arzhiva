package com.arzhiva.domain.repository

import com.arzhiva.core.common.AppResult
import com.arzhiva.domain.insights.CrossSourceMirrorGroup
import com.arzhiva.domain.storage.DeviceFileCategory
import com.arzhiva.domain.storage.DeviceTrashItem
import com.arzhiva.domain.storage.DeviceTrashOperationResult
import com.arzhiva.domain.storage.FileLocationBadge
import com.arzhiva.domain.storage.StorageEntry
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface StorageSourceRepository {

    fun observeSources(): Flow<List<StorageSource>>

    fun observeEnabledSources(): Flow<List<StorageSource>>

    suspend fun getSources(): List<StorageSource>

    suspend fun getSource(id: String): StorageSource?

    suspend fun ensureLocalSource(): StorageSource

    suspend fun ensureDownloadsSource(): StorageSource = ensureLocalSource()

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

    suspend fun uploadLocalFile(
        sourceId: String,
        parentPath: String,
        localFilePath: String,
        fileName: String,
        mimeType: String? = null
    ): AppResult<StorageEntry> = AppResult.Failure(
        com.arzhiva.core.common.AppError.UnsupportedOperation("Direct upload not supported")
    )

    suspend fun renameEntry(sourceId: String, path: String, newName: String): AppResult<StorageEntry>

    suspend fun deleteEntry(sourceId: String, path: String): AppResult<Unit>

    suspend fun moveEntry(
        sourceId: String,
        sourcePath: String,
        targetParentPath: String
    ): AppResult<StorageEntry>

    suspend fun copyEntry(
        sourceId: String,
        sourcePath: String,
        targetParentPath: String
    ): AppResult<StorageEntry> =
        AppResult.Failure(com.arzhiva.core.common.AppError.UnsupportedOperation("Copy not implemented"))

    suspend fun freeAndTotalBytes(sourceId: String, path: String? = null): Pair<Long, Long>? = null

    fun supportsDeviceTrash(): Boolean = false

    suspend fun isMediaStoreTrashCandidate(path: String): Boolean = false

    suspend fun moveToDeviceTrash(paths: List<String>): DeviceTrashOperationResult =
        DeviceTrashOperationResult.Unsupported

    suspend fun listDeviceTrash(): List<DeviceTrashItem> = emptyList()

    suspend fun restoreDeviceTrash(items: List<DeviceTrashItem>): DeviceTrashOperationResult =
        DeviceTrashOperationResult.Unsupported

    suspend fun deleteDeviceTrashForever(items: List<DeviceTrashItem>): DeviceTrashOperationResult =
        DeviceTrashOperationResult.Unsupported

    suspend fun indexEntryLocation(
        entry: StorageEntry,
        sha256: String? = entry.contentHashSha256
    )

    fun observeLocationsForHash(sha256: String): Flow<List<FileLocationBadge>>

    suspend fun locationsForHash(sha256: String): List<FileLocationBadge>

    fun observeAllLocations(): Flow<List<FileLocationBadge>>

    fun observeCrossSourceMirrors(): Flow<List<CrossSourceMirrorGroup>> = flowOf(emptyList())

    suspend fun freeUpLocalMirrors(localPaths: List<String>): AppResult<Int> = AppResult.Success(0)

    /**
     * Ensures [entry] is available at a local file path for preview or thumbnail rendering.
     * Local entries return their existing path; remote entries stream into a bounded cache.
     */
    suspend fun materializeEntryForPreview(
        entry: StorageEntry,
        maxBytes: Long = Long.MAX_VALUE
    ): AppResult<String> = AppResult.Failure(
        com.arzhiva.core.common.AppError.UnsupportedOperation("Preview unavailable")
    )

    companion object {
        const val LOCAL_DEVICE_SOURCE_ID = "local:device"
        const val LOCAL_DOWNLOADS_SOURCE_ID = "local:downloads"
    }
}
