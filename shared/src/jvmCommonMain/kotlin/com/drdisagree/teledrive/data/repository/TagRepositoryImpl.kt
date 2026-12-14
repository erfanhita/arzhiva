package com.drdisagree.teledrive.data.repository

import com.drdisagree.teledrive.core.common.AppError
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.data.local.dao.TagDao
import com.drdisagree.teledrive.data.local.entity.FileTagEntity
import com.drdisagree.teledrive.data.local.entity.TagEntity
import com.drdisagree.teledrive.domain.repository.TagRepository
import com.drdisagree.teledrive.domain.storage.FileTag
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TagRepositoryImpl(
    private val tagDao: TagDao
) : TagRepository {

    override fun observeAllTags(): Flow<List<FileTag>> =
        tagDao.observeAllTags().map { list -> list.map { it.toDomain() } }

    override fun observeTagsForFile(fileId: String): Flow<List<FileTag>> =
        tagDao.observeTagsForFile(fileId).map { list -> list.map { it.toDomain() } }

    override fun observeFileIdsForTag(tagId: String): Flow<List<String>> =
        tagDao.observeFileIdsForTag(tagId)

    override suspend fun createTag(name: String, colorHex: String): AppResult<FileTag> {
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            return AppResult.Failure(AppError.UnsupportedOperation("Tag name cannot be blank"))
        }
        val existing = tagDao.allTags().firstOrNull { it.name.equals(cleanName, ignoreCase = true) }
        if (existing != null) return AppResult.Success(existing.toDomain())

        val entity = TagEntity(
            id = "tag:${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            colorHex = colorHex,
            createdAt = System.currentTimeMillis()
        )
        tagDao.upsertTag(entity)
        return AppResult.Success(entity.toDomain())
    }

    override suspend fun deleteTag(tagId: String): AppResult<Unit> {
        tagDao.deleteTag(tagId)
        return AppResult.Success(Unit)
    }

    override suspend fun attachTag(fileId: String, tagId: String): AppResult<Unit> {
        tagDao.attachTag(FileTagEntity(fileId = fileId, tagId = tagId))
        return AppResult.Success(Unit)
    }

    override suspend fun detachTag(fileId: String, tagId: String): AppResult<Unit> {
        tagDao.detachTag(fileId, tagId)
        return AppResult.Success(Unit)
    }

    private fun TagEntity.toDomain() = FileTag(
        id = id,
        name = name,
        colorHex = colorHex,
        createdAt = createdAt
    )
}
