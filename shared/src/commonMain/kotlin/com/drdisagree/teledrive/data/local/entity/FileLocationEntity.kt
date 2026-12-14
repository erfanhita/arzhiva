package com.drdisagree.teledrive.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "file_locations",
    indices = [
        Index("contentId"),
        Index("sourceId"),
        Index(value = ["sourceId", "remoteObjectId"])
    ]
)
data class FileLocationEntity(
    @PrimaryKey val locationId: String,
    val contentId: String,
    val sourceId: String,
    val containerId: String,
    val remoteObjectId: String,
    val relativePath: String? = null,
    val displayName: String,
    val isEncrypted: Boolean = false,
    val partCount: Int = 1,
    val verifiedAt: Long? = null,
    val syncStatus: String = "SYNCED",
    val modifiedAt: Long
)
