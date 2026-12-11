package com.drdisagree.teledrive.domain.storage

import com.drdisagree.teledrive.core.common.AppResult
import kotlinx.coroutines.flow.Flow

/**
 * Vendor-neutral storage provider contract. All MTProto/FloodWait/512 MiB details stay inside the
 * Telegram adapter; future providers (Google Drive, OneDrive, Dropbox, S3, WebDAV, Local)
 * implement this interface without modifying Domain or Transfer UI contracts.
 */
interface StorageProvider {

    val type: StorageProviderType

    val capabilities: StorageCapabilities

    suspend fun listContainers(): AppResult<List<StorageContainer>>

    suspend fun createContainer(name: String): AppResult<StorageContainer>

    fun upload(request: StorageUploadRequest): Flow<StorageTransferProgress>

    fun download(request: StorageDownloadRequest): Flow<StorageTransferProgress>

    suspend fun delete(containerId: String, objectId: String): AppResult<Unit>

    suspend fun move(containerId: String, objectId: String, destinationFolderId: String?): AppResult<Unit>

    suspend fun verifyIntegrity(containerId: String, objectId: String, expectedSha256: String): AppResult<Boolean>
}
