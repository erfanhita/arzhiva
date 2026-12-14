package com.drdisagree.teledrive.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.drdisagree.teledrive.domain.model.FileCategory

@Entity(
    tableName = "content_objects",
    indices = [
        Index("sha256"),
        Index("category")
    ]
)
data class ContentObjectEntity(
    @PrimaryKey val contentId: String,
    val sha256: String? = null,
    val sizeBytes: Long,
    val mimeType: String,
    val category: FileCategory,
    val width: Int? = null,
    val height: Int? = null,
    val durationMs: Long? = null,
    val capturedAt: Long? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val cameraModel: String? = null,
    val updatedAt: Long
)
