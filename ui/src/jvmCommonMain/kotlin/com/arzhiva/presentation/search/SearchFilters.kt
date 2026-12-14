package com.arzhiva.presentation.search

import com.arzhiva.domain.model.FileCategory
import com.arzhiva.domain.model.FileSortField
import com.arzhiva.domain.model.SortDirection

data class SearchFilters(
    val category: FileCategory? = null,
    val backedUpOnly: Boolean = false,
    val notBackedUpOnly: Boolean = false,
    val minSizeMb: Int? = null,
    val sortField: FileSortField = FileSortField.DATE_MODIFIED,
    val sortDirection: SortDirection = SortDirection.DESCENDING
)
