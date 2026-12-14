package com.arzhiva.data.local.dao

import com.arzhiva.domain.model.FileCategory

data class CategoryUsage(
    val category: FileCategory,
    val fileCount: Int,
    val totalBytes: Long
)
