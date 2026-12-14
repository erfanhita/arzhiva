package com.drdisagree.teledrive.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.drdisagree.teledrive.data.local.entity.ContentObjectEntity
import com.drdisagree.teledrive.data.local.entity.FileLocationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ContentLocationDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContent(content: ContentObjectEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLocation(location: FileLocationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLocations(locations: List<FileLocationEntity>)

    @Query("SELECT * FROM content_objects WHERE contentId = :contentId")
    suspend fun contentById(contentId: String): ContentObjectEntity?

    @Query("SELECT * FROM content_objects WHERE sha256 = :sha256 LIMIT 1")
    suspend fun contentBySha256(sha256: String): ContentObjectEntity?

    @Query("SELECT * FROM file_locations WHERE contentId = :contentId ORDER BY modifiedAt DESC")
    suspend fun locationsForContent(contentId: String): List<FileLocationEntity>

    @Query("SELECT * FROM file_locations WHERE contentId = :contentId ORDER BY modifiedAt DESC")
    fun observeLocationsForContent(contentId: String): Flow<List<FileLocationEntity>>

    @Query("SELECT * FROM file_locations WHERE sourceId = :sourceId ORDER BY modifiedAt DESC")
    fun observeLocationsForSource(sourceId: String): Flow<List<FileLocationEntity>>

    @Query("SELECT * FROM file_locations WHERE sourceId = :sourceId AND remoteObjectId = :remoteObjectId LIMIT 1")
    suspend fun locationByRemoteObject(sourceId: String, remoteObjectId: String): FileLocationEntity?

    @Query("SELECT * FROM file_locations ORDER BY modifiedAt DESC")
    fun observeAllLocations(): Flow<List<FileLocationEntity>>

    @Query("SELECT * FROM content_objects")
    fun observeAllContents(): Flow<List<ContentObjectEntity>>

    @Query("DELETE FROM file_locations WHERE locationId = :locationId")
    suspend fun deleteLocation(locationId: String)

    @Query("DELETE FROM file_locations WHERE sourceId = :sourceId")
    suspend fun deleteLocationsForSource(sourceId: String)
}
