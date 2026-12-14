package com.drdisagree.teledrive.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.drdisagree.teledrive.data.local.entity.FileTagEntity
import com.drdisagree.teledrive.data.local.entity.TagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTag(tag: TagEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun attachTag(fileTag: FileTagEntity)

    @Query("DELETE FROM file_tags WHERE fileId = :fileId AND tagId = :tagId")
    suspend fun detachTag(fileId: String, tagId: String)

    @Query("DELETE FROM tags WHERE id = :tagId")
    suspend fun deleteTag(tagId: String)

    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE ASC")
    fun observeAllTags(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE ASC")
    suspend fun allTags(): List<TagEntity>

    @Query(
        """SELECT tags.* FROM tags
           INNER JOIN file_tags ON file_tags.tagId = tags.id
           WHERE file_tags.fileId = :fileId
           ORDER BY tags.name COLLATE NOCASE ASC"""
    )
    fun observeTagsForFile(fileId: String): Flow<List<TagEntity>>

    @Query(
        """SELECT tags.* FROM tags
           INNER JOIN file_tags ON file_tags.tagId = tags.id
           WHERE file_tags.fileId = :fileId
           ORDER BY tags.name COLLATE NOCASE ASC"""
    )
    suspend fun tagsForFile(fileId: String): List<TagEntity>

    @Query("SELECT fileId FROM file_tags WHERE tagId = :tagId")
    fun observeFileIdsForTag(tagId: String): Flow<List<String>>
}
