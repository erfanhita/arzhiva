package com.drdisagree.teledrive.data.repository

import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.data.local.dao.FileVersionDao
import com.drdisagree.teledrive.data.local.entity.FileVersionEntity
import com.drdisagree.teledrive.domain.repository.FileVersionRepository
import com.drdisagree.teledrive.domain.storage.FileVersion
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FileVersionRepositoryImpl(
    private val versionDao: FileVersionDao
) : FileVersionRepository {

    override suspend fun recordVersion(
        fileId: String,
        sourceId: String,
        remoteObjectId: String,
        sizeBytes: Long,
        sha256: String?,
        retentionTag: String
    ): AppResult<FileVersion> {
        val nextNum = versionDao.maxVersionNumber(fileId) + 1
        val entity = FileVersionEntity(
            versionId = "ver:${UUID.randomUUID().toString().take(8)}",
            fileId = fileId,
            sourceId = sourceId,
            remoteObjectId = remoteObjectId,
            versionNumber = nextNum,
            sizeBytes = sizeBytes,
            sha256 = sha256,
            retentionTag = retentionTag,
            createdAt = System.currentTimeMillis()
        )
        versionDao.upsert(entity)
        return AppResult.Success(entity.toDomain())
    }

    override fun observeVersions(fileId: String): Flow<List<FileVersion>> =
        versionDao.observeForFile(fileId).map { list -> list.map { it.toDomain() } }

    override suspend fun getVersions(fileId: String): List<FileVersion> =
        versionDao.forFile(fileId).map { it.toDomain() }

    override suspend fun pruneRetention(fileId: String, keepCount: Int): AppResult<Int> {
        val keep = keepCount.coerceAtLeast(1)
        val versions = versionDao.forFile(fileId) // sorted DESC by versionNumber/createdAt
        if (versions.size <= keep) return AppResult.Success(0)
        val toDelete = versions.drop(keep)
        toDelete.forEach { versionDao.delete(it.versionId) }
        return AppResult.Success(toDelete.size)
    }

    override suspend fun deleteVersion(versionId: String): AppResult<Unit> {
        versionDao.delete(versionId)
        return AppResult.Success(Unit)
    }

    override suspend fun verifyVersionIntegrity(versionId: String, actualSha256: String): Boolean {
        val expected = versionDao.byId(versionId)?.sha256?.takeIf { it.isNotBlank() } ?: return false
        return expected.equals(actualSha256.trim(), ignoreCase = true)
    }

    private fun FileVersionEntity.toDomain() = FileVersion(
        versionId = versionId,
        fileId = fileId,
        sourceId = sourceId,
        remoteObjectId = remoteObjectId,
        versionNumber = versionNumber,
        sizeBytes = sizeBytes,
        sha256 = sha256,
        retentionTag = retentionTag,
        createdAt = createdAt
    )
}
