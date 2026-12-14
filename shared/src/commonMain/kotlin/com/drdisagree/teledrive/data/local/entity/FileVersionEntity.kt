package com.drdisagree.teledrive.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "file_versions",
    indices = [
        Index("fileId"),
        Index("sourceId")
    ]
)
data class FileVersionEntity(
    @PrimaryKey val versionId: String,
    val fileId: String,
    val sourceId: String,
    val remoteObjectId: String,
    val versionNumber: Int,
    val sizeBytes: Long,
    val sha256: String? = null,
    val retentionTag: String = "MANUAL",
    val createdAt: Long
)
