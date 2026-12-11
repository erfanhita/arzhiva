package com.drdisagree.teledrive.presentation.components.collection

import com.drdisagree.teledrive.presentation.components.file.LocalFolderItem

sealed interface FolderListResult {
    data class Success(val items: List<LocalFolderItem>) : FolderListResult
    data object Unreadable : FolderListResult
}
