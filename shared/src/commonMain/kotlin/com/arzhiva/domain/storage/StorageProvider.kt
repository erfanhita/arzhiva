package com.arzhiva.domain.storage

import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import kotlinx.coroutines.flow.Flow

/**
 * Vendor-neutral storage provider contract. All MTProto/FloodWait/512 MiB details stay inside the
 * Telegram adapter; Local, S3, WebDAV, SMB, SFTP, and future providers implement this interface
 * without modifying Domain or Transfer UI contracts.
 */
interface StorageProvider {

    val type: StorageProviderType

    val capabilities: StorageCapabilities

    suspend fun testConnection(source: StorageSource): AppResult<Unit> = AppResult.Success(Unit)

    suspend fun listContainers(): AppResult<List<StorageContainer>>

    suspend fun createContainer(name: String): AppResult<StorageContainer>

    suspend fun listEntries(
        source: StorageSource,
        path: String = ""
    ): AppResult<List<StorageEntry>> =
        AppResult.Failure(AppError.UnsupportedOperation("Listing not implemented for ${type.displayName}"))

    suspend fun listEntries(
        source: StorageSource,
        path: String,
        includeHidden: Boolean
    ): AppResult<List<StorageEntry>> = listEntries(source, path)

    suspend fun scanByCategory(
        source: StorageSource,
        category: DeviceFileCategory,
        includeHidden: Boolean = false,
        limit: Int = 1200
    ): AppResult<List<StorageEntry>> =
        AppResult.Failure(
            AppError.UnsupportedOperation("Category scanning is not available for ${type.displayName}")
        )

    suspend fun createFolder(
        source: StorageSource,
        parentPath: String,
        name: String
    ): AppResult<StorageEntry> =
        AppResult.Failure(AppError.UnsupportedOperation("Create folder not implemented for ${type.displayName}"))

    suspend fun renameEntry(
        source: StorageSource,
        path: String,
        newName: String
    ): AppResult<StorageEntry> =
        AppResult.Failure(AppError.UnsupportedOperation("Rename not implemented for ${type.displayName}"))

    suspend fun deleteEntry(
        source: StorageSource,
        path: String
    ): AppResult<Unit> =
        AppResult.Failure(AppError.UnsupportedOperation("Delete not implemented for ${type.displayName}"))

    suspend fun moveEntry(
        source: StorageSource,
        sourcePath: String,
        targetParentPath: String
    ): AppResult<StorageEntry> =
        AppResult.Failure(AppError.UnsupportedOperation("Move not implemented for ${type.displayName}"))

    fun upload(request: StorageUploadRequest): Flow<StorageTransferProgress>

    fun download(request: StorageDownloadRequest): Flow<StorageTransferProgress>

    suspend fun delete(containerId: String, objectId: String): AppResult<Unit>

    suspend fun move(containerId: String, objectId: String, destinationFolderId: String?): AppResult<Unit>

    suspend fun verifyIntegrity(containerId: String, objectId: String, expectedSha256: String): AppResult<Boolean>

    suspend fun copyEntry(
        source: StorageSource,
        sourcePath: String,
        targetParentPath: String
    ): AppResult<StorageEntry> =
        AppResult.Failure(AppError.UnsupportedOperation("Copy is not available for ${type.displayName}"))

    suspend fun freeAndTotalBytes(
        source: StorageSource,
        path: String? = null
    ): Pair<Long, Long>? = null
}
