package com.drdisagree.teledrive.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.drdisagree.teledrive.data.local.entity.UnifiedSearchFtsEntity

@Dao
interface UnifiedSearchFtsDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: UnifiedSearchFtsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<UnifiedSearchFtsEntity>)

    @Query("DELETE FROM unified_search_fts WHERE entryId = :entryId")
    suspend fun deleteByEntryId(entryId: String)

    @Query("DELETE FROM unified_search_fts WHERE sourceId = :sourceId")
    suspend fun deleteBySourceId(sourceId: String)

    @Query(
        """SELECT entryId FROM unified_search_fts
           WHERE unified_search_fts MATCH :ftsQuery"""
    )
    suspend fun searchEntryIds(ftsQuery: String): List<String>

    @Query(
        """SELECT entryId FROM unified_search_fts
           WHERE sourceId = :sourceId AND unified_search_fts MATCH :ftsQuery"""
    )
    suspend fun searchEntryIdsInSource(sourceId: String, ftsQuery: String): List<String>
}
