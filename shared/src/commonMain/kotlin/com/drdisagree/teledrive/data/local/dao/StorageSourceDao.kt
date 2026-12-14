package com.drdisagree.teledrive.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.drdisagree.teledrive.data.local.entity.StorageSourceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StorageSourceDao {

    @Query("SELECT * FROM storage_sources ORDER BY isDefault DESC, createdAt ASC")
    fun observeAll(): Flow<List<StorageSourceEntity>>

    @Query("SELECT * FROM storage_sources WHERE isEnabled = 1 ORDER BY isDefault DESC, createdAt ASC")
    fun observeEnabled(): Flow<List<StorageSourceEntity>>

    @Query("SELECT * FROM storage_sources ORDER BY isDefault DESC, createdAt ASC")
    suspend fun all(): List<StorageSourceEntity>

    @Query("SELECT * FROM storage_sources WHERE id = :id")
    suspend fun byId(id: String): StorageSourceEntity?

    @Query("SELECT * FROM storage_sources WHERE legacyChatId = :chatId LIMIT 1")
    suspend fun byLegacyChatId(chatId: Long): StorageSourceEntity?

    @Query("SELECT * FROM storage_sources WHERE type = :type ORDER BY createdAt ASC")
    suspend fun byType(type: String): List<StorageSourceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(source: StorageSourceEntity)

    @Query("UPDATE storage_sources SET displayName = :name WHERE id = :id")
    suspend fun rename(id: String, name: String)

    @Query("UPDATE storage_sources SET lastIndexedAt = :timestamp WHERE id = :id")
    suspend fun setLastIndexedAt(id: String, timestamp: Long)

    @Query("UPDATE storage_sources SET isDefault = CASE WHEN id = :id THEN 1 ELSE 0 END")
    suspend fun setDefault(id: String)

    @Query("DELETE FROM storage_sources WHERE id = :id")
    suspend fun delete(id: String)
}
