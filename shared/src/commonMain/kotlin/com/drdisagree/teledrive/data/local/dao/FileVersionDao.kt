package com.drdisagree.teledrive.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.drdisagree.teledrive.data.local.entity.FileVersionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FileVersionDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(version: FileVersionEntity)

    @Query("SELECT * FROM file_versions WHERE fileId = :fileId ORDER BY versionNumber DESC, createdAt DESC")
    fun observeForFile(fileId: String): Flow<List<FileVersionEntity>>

    @Query("SELECT * FROM file_versions WHERE fileId = :fileId ORDER BY versionNumber DESC, createdAt DESC")
    suspend fun forFile(fileId: String): List<FileVersionEntity>

    @Query("SELECT * FROM file_versions WHERE versionId = :versionId LIMIT 1")
    suspend fun byId(versionId: String): FileVersionEntity?

    @Query("SELECT COALESCE(MAX(versionNumber), 0) FROM file_versions WHERE fileId = :fileId")
    suspend fun maxVersionNumber(fileId: String): Int

    @Query("DELETE FROM file_versions WHERE versionId = :versionId")
    suspend fun delete(versionId: String)

    @Query("DELETE FROM file_versions WHERE fileId = :fileId")
    suspend fun deleteForFile(fileId: String)
}
