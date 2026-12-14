package com.arzhiva.presentation.search

import com.arzhiva.domain.model.DriveFile
import com.arzhiva.domain.model.DriveFolder
import com.arzhiva.domain.repository.UnifiedSearchHit
import com.arzhiva.domain.storage.FileTag
import com.arzhiva.domain.storage.StorageSource
import com.arzhiva.presentation.components.collection.SelectionCapabilities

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
