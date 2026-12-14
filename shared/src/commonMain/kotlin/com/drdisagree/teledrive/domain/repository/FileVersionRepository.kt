package com.drdisagree.teledrive.domain.repository

import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.domain.storage.FileVersion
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
