package com.arzhiva.presentation.files

import com.arzhiva.core.files.ImportedFile

data class PendingImport(
    val file: ImportedFile,
    val destination: String?,
    val clashingIds: List<String>,
    val targetChatId: Long? = null,
    val deleteAfterUpload: Boolean = false
)
