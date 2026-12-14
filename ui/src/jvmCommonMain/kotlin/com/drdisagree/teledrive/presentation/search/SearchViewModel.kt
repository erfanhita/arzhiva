package com.drdisagree.teledrive.presentation.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.FileQuerySpec
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.SortDirection
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.StorageSourceRepository
import com.drdisagree.teledrive.domain.repository.TagRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.domain.repository.TrashRepository
import com.drdisagree.teledrive.domain.repository.UnifiedSearchHit
import com.drdisagree.teledrive.domain.repository.UnifiedSearchRepository
import com.drdisagree.teledrive.domain.usecase.MakeAvailableOfflineUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

/** Queries only the local index; nothing remote happens while typing. */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class SearchViewModel(
    private val fileRepository: FileRepository,
    private val trashRepository: TrashRepository,
    private val transferRepository: TransferRepository,
    private val makeAvailableOffline: MakeAvailableOfflineUseCase,
    private val unifiedSearchRepository: UnifiedSearchRepository? = null,
    private val tagRepository: TagRepository? = null,
    private val storageSourceRepository: StorageSourceRepository? = null
) : ViewModel() {

    private val selection = MutableStateFlow<Set<String>>(emptySet())
    private val _clickSelection = MutableStateFlow(false)
    val clickSelection: StateFlow<Boolean> = _clickSelection.asStateFlow()

    private val query = MutableStateFlow("")
    private val filters = MutableStateFlow(SearchFilters())
    private val selectedSourceId = MutableStateFlow<String?>(null)
    private val selectedTagId = MutableStateFlow<String?>(null)
    private val searching = MutableStateFlow(false)

    private val availableSources = (storageSourceRepository?.observeEnabledSources() ?: flowOf(emptyList()))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val availableTags = (tagRepository?.observeAllTags() ?: flowOf(emptyList()))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val results = combine(
        query.debounce(250.milliseconds).distinctUntilChanged(),
        filters
    ) { text, filterValues -> text to filterValues }
        .flatMapLatest { (text, filterValues) ->
            if (text.isBlank() && filterValues.category == null &&
                !filterValues.backedUpOnly && !filterValues.notBackedUpOnly &&
                filterValues.minSizeMb == null
            ) {
                flowOf(emptyList())
            } else {
                searching.update { true }
                fileRepository.observeFiles(
                    FileQuerySpec(
                        nameQuery = text.takeIf { it.isNotBlank() },
                        categories = filterValues.category?.let { listOf(it) } ?: emptyList(),
                        backedUpOnly = filterValues.backedUpOnly,
                        notBackedUpOnly = filterValues.notBackedUpOnly,
                        minSizeBytes = filterValues.minSizeMb?.let { it.toLong() * 1024 * 1024 },
                        showArchived = true,
                        sortField = filterValues.sortField,
                        sortDirection = filterValues.sortDirection
                    )
                ).map { list ->
                    searching.update { false }
                    list.take(500)
                }
            }
        }

    private val folderResults = combine(
        query.debounce(250.milliseconds).distinctUntilChanged(),
        filters
    ) { text, filterValues -> text to filterValues }
        .flatMapLatest { (text, filterValues) ->
            val fileOnlyFilterActive = filterValues.category != null ||
                    filterValues.backedUpOnly ||
                    filterValues.notBackedUpOnly ||
                    filterValues.minSizeMb != null
            if (text.isBlank() || fileOnlyFilterActive) {
                flowOf(emptyList())
            } else {
                fileRepository.searchFolders(text, showArchived = true)
            }
        }

    private val unifiedHits: Flow<List<UnifiedSearchHit>> = combine(
        query.debounce(200.milliseconds).distinctUntilChanged(),
        selectedSourceId,
        selectedTagId
    ) { text, sourceId, tagId ->
        Triple(text, sourceId, tagId)
    }.flatMapLatest { (text, sourceId, tagId) ->
        val repo = unifiedSearchRepository
        if (repo == null || (text.isBlank() && sourceId == null && tagId == null)) {
            flowOf(emptyList())
        } else {
            kotlinx.coroutines.flow.flow {
                emit(repo.search(query = text, sourceIdFilter = sourceId, tagIdFilter = tagId))
            }
        }
    }

    private val base: Flow<SearchUiState> = combine(
        query,
        filters,
        results,
        searching,
        folderResults,
        unifiedHits
    ) { arr ->
        val text = arr[0] as String
        @Suppress("UNCHECKED_CAST")
        val filterValues = arr[1] as SearchFilters
        @Suppress("UNCHECKED_CAST")
        val resultList = arr[2] as List<com.drdisagree.teledrive.domain.model.DriveFile>
        val isSearching = arr[3] as Boolean
        @Suppress("UNCHECKED_CAST")
        val folderList = arr[4] as List<com.drdisagree.teledrive.domain.model.DriveFolder>
        @Suppress("UNCHECKED_CAST")
        val hits = arr[5] as List<UnifiedSearchHit>
        SearchUiState(
            query = text,
            filters = filterValues,
            results = resultList,
            folders = folderList,
            unifiedHits = hits,
            searching = isSearching,
            searched = text.isNotBlank() || filterValues != SearchFilters()
        )
    }

    val uiState: StateFlow<SearchUiState> = combine(
        base,
        selection,
        availableSources,
        availableTags,
        selectedSourceId,
        selectedTagId
    ) { arr ->
        val state = arr[0] as SearchUiState
        @Suppress("UNCHECKED_CAST")
        val selected = arr[1] as Set<String>
        @Suppress("UNCHECKED_CAST")
        val sourcesList = arr[2] as List<com.drdisagree.teledrive.domain.storage.StorageSource>
        @Suppress("UNCHECKED_CAST")
        val tagsList = arr[3] as List<com.drdisagree.teledrive.domain.storage.FileTag>
        val srcId = arr[4] as String?
        val tId = arr[5] as String?
        state.copy(
            sources = sourcesList,
            tags = tagsList,
            selectedSourceId = srcId,
            selectedTagId = tId,
            searched = state.searched || srcId != null || tId != null,
            selection = selected.intersect(state.results.map { it.id }.toSet())
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    fun toggleSelection(id: String) {
        _clickSelection.update { false }
        selection.update { current -> if (id in current) current - id else current + id }
    }

    fun clearSelection() = selection.update { emptySet() }

    fun selectOnly(id: String, byClick: Boolean) {
        _clickSelection.update { byClick }
        selection.update { setOf(id) }
    }

    fun selectRange(ids: List<String>) {
        _clickSelection.update { false }
        selection.update { ids.toSet() }
    }

    fun selectAll() {
        _clickSelection.update { false }
        selection.value = uiState.value.results.map { it.id }.toSet()
    }

    fun downloadSelected() {
        val ids = selection.value.toList()
        clearSelection()
        viewModelScope.launch { ids.forEach { transferRepository.enqueueDownload(it) } }
    }

    fun favoriteSelected() {
        val ids = selection.value.toList()
        clearSelection()
        viewModelScope.launch { fileRepository.setFilesFavorite(ids, true) }
    }

    fun setSelectedAvailableOffline(available: Boolean) {
        val ids = selection.value.toList()
        clearSelection()
        viewModelScope.launch { makeAvailableOffline(ids, available = available) }
    }

    fun trashSelected() {
        val ids = selection.value.toList()
        clearSelection()
        viewModelScope.launch {
            withContext(NonCancellable) { trashRepository.moveFilesToTrash(ids) }
        }
    }

    fun deleteSelectedPermanently() {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return
        clearSelection()
        viewModelScope.launch {
            withContext(NonCancellable) { trashRepository.deleteFilesPermanently(ids) }
        }
    }

    fun setQuery(value: String) = query.update { value }

    fun setSourceFilter(sourceId: String?) = selectedSourceId.update { sourceId }

    fun setTagFilter(tagId: String?) = selectedTagId.update { tagId }

    fun setCategory(category: FileCategory?) = filters.update { it.copy(category = category) }

    fun setBackedUpOnly(value: Boolean) = filters.update {
        it.copy(backedUpOnly = value, notBackedUpOnly = if (value) false else it.notBackedUpOnly)
    }

    fun setNotBackedUpOnly(value: Boolean) = filters.update {
        it.copy(notBackedUpOnly = value, backedUpOnly = if (value) false else it.backedUpOnly)
    }

    fun setSort(field: FileSortField, direction: SortDirection) = filters.update {
        it.copy(sortField = field, sortDirection = direction)
    }
}
