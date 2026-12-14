package com.arzhiva.domain.repository

import com.arzhiva.core.common.AppResult
import com.arzhiva.domain.storage.FileVersion
import kotlinx.coroutines.flow.Flow

interface FileVersionRepository {

    suspend fun recordVersion(
        fileId: String,
        sourceId: String,
        remoteObjectId: String,
        sizeBytes: Long,
        sha256: String? = null,
        retentionTag: String = "MANUAL"
    ): AppResult<FileVersion>

    fun observeVersions(fileId: String): Flow<List<FileVersion>>

    suspend fun getVersions(fileId: String): List<FileVersion>

    suspend fun pruneRetention(fileId: String, keepCount: Int): AppResult<Int>

    suspend fun deleteVersion(versionId: String): AppResult<Unit>

    suspend fun verifyVersionIntegrity(versionId: String, actualSha256: String): Boolean
}
