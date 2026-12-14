package com.drdisagree.teledrive.domain.repository

import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.domain.storage.FileTag
import kotlinx.coroutines.flow.Flow

interface TagRepository {

    fun observeAllTags(): Flow<List<FileTag>>

    fun observeTagsForFile(fileId: String): Flow<List<FileTag>>

    fun observeFileIdsForTag(tagId: String): Flow<List<String>>

    suspend fun createTag(name: String, colorHex: String = "#14B8A6"): AppResult<FileTag>

    suspend fun deleteTag(tagId: String): AppResult<Unit>

    suspend fun attachTag(fileId: String, tagId: String): AppResult<Unit>

    suspend fun detachTag(fileId: String, tagId: String): AppResult<Unit>
}
