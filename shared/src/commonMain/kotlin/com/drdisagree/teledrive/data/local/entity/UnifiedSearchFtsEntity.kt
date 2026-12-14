package com.drdisagree.teledrive.data.local.entity

import androidx.room.Entity
import androidx.room.Fts4

@Fts4
@Entity(tableName = "unified_search_fts")
data class UnifiedSearchFtsEntity(
    val entryId: String,
    val sourceId: String,
    val name: String,
    val relativePath: String,
    val tagsText: String,
    val noteText: String
)
