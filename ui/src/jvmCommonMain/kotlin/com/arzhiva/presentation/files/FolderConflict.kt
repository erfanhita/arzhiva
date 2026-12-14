package com.arzhiva.presentation.files

import com.arzhiva.core.files.ImportSource

data class FolderConflict(
    val names: List<String>,
    val renamed: Map<String, String>,
    val sources: List<ImportSource>,
    val target: String?,
    val targetChatId: Long? = null,
    val deleteAfterUpload: Boolean = false
)
