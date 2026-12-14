package com.drdisagree.teledrive.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "storage_sources",
    indices = [
        Index("type"),
        Index("legacyChatId")
    ]
)
data class StorageSourceEntity(
    @PrimaryKey val id: String,
    val type: String,
    val displayName: String,
    val rootPath: String? = null,
    val endpoint: String? = null,
    val credentialsKey: String? = null,
    val legacyChatId: Long? = null,
    val isEnabled: Boolean = true,
    val isDefault: Boolean = false,
    val lastIndexedAt: Long = 0L,
    val createdAt: Long
)
