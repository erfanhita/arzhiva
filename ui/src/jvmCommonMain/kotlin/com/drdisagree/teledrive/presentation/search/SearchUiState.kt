package com.drdisagree.teledrive.presentation.search

import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.repository.UnifiedSearchHit
import com.drdisagree.teledrive.domain.storage.FileTag
import com.drdisagree.teledrive.domain.storage.StorageSource
import com.drdisagree.teledrive.presentation.components.collection.SelectionCapabilities

data class SearchUiState(
    val query: String = "",
    val filters: SearchFilters = SearchFilters(),
    val results: List<DriveFile> = emptyList(),
    val folders: List<DriveFolder> = emptyList(),
    val unifiedHits: List<UnifiedSearchHit> = emptyList(),
    val sources: List<StorageSource> = emptyList(),
    val selectedSourceId: String? = null,
    val tags: List<FileTag> = emptyList(),
    val selectedTagId: String? = null,
    val searching: Boolean = false,
    val searched: Boolean = false,
    val selection: Set<String> = emptySet()
) {
    val selectionMode: Boolean get() = selection.isNotEmpty()
    val selectedFiles: List<DriveFile> get() = results.filter { it.id in selection }
    val capabilities: SelectionCapabilities get() = SelectionCapabilities.of(selectedFiles)
    val allSelectedAvailableOffline: Boolean get() = selectionMode && !capabilities.anyNotAvailableOffline
    val soleFolderId: String? get() = selectedFiles.singleOrNull()?.folderId
}
