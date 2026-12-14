package com.arzhiva.data.local.dao

import androidx.room.Embedded
import com.arzhiva.data.local.entity.FolderEntity

data class FolderWithCount(
    @Embedded val folder: FolderEntity,
    val fileCount: Int,
    val folderCount: Int
)
