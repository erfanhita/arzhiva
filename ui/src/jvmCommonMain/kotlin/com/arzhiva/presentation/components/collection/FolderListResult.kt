package com.arzhiva.presentation.components.collection

import com.arzhiva.presentation.components.file.LocalFolderItem

sealed interface FolderListResult {
    data class Success(val items: List<LocalFolderItem>) : FolderListResult
    data object Unreadable : FolderListResult
}
