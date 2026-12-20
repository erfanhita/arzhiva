package com.arzhiva.presentation.trash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.files.DeleteConsentRequest
import com.arzhiva.domain.model.TrashItem
import com.arzhiva.domain.repository.SettingsRepository
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.repository.TrashRepository
import com.arzhiva.domain.storage.DeviceTrashItem
import com.arzhiva.domain.storage.DeviceTrashOperationResult
import com.arzhiva.presentation.common.UiText
import com.arzhiva.presentation.common.toUiText
import com.arzhiva.resources.Res
import com.arzhiva.resources.message_trash_emptied
import com.arzhiva.resources.trash_delete_partial
import com.arzhiva.resources.trash_deleted_permanently
import com.arzhiva.resources.trash_deleting_items
import com.arzhiva.resources.trash_emptying
import com.arzhiva.resources.trash_restored
import com.arzhiva.resources.trash_restored_partial
import com.arzhiva.resources.trash_restoring_items
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TrashViewModel(
    private val trashRepository: TrashRepository,
    private val settingsRepository: SettingsRepository,
    private val storageSourceRepository: StorageSourceRepository? = null
) : ViewModel() {

    private val selection = MutableStateFlow<Set<String>>(emptySet())
    private val deviceSelection = MutableStateFlow<Set<String>>(emptySet())
    private val working = MutableStateFlow<UiText?>(null)
    private val expanded = MutableStateFlow<Set<String>>(emptySet())
    private val cache = MutableStateFlow(TrashTreeCache())
    private val supportsDeviceTrash = storageSourceRepository?.supportsDeviceTrash() == true
    private val activeTab = MutableStateFlow(if (supportsDeviceTrash) TrashTab.CLOUD else TrashTab.CLOUD)
    private val deviceItems = MutableStateFlow<List<DeviceTrashItem>>(emptyList())
    private val deviceLoading = MutableStateFlow(false)
    private var rangeBase: Set<String>? = null
    private var tabInitialized = false
    private var pendingDeviceActionMessage: String? = null

    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val _deleteConsentRequests = MutableSharedFlow<DeleteConsentRequest>(extraBufferCapacity = 1)
    val deleteConsentRequests = _deleteConsentRequests.asSharedFlow()

    init {
        if (supportsDeviceTrash) {
            refreshDeviceTrash()
        }
    }

    private val trashTree = trashRepository.observeTrash().map { items ->
        val folderIds = items.filterIsInstance<TrashItem.Folder>().map { it.folder.id }
        items to trashRepository.trashedChildCounts(folderIds)
    }

    val uiState: StateFlow<TrashUiState> = combine(
        trashTree,
        combine(selection, working, activeTab) { selected, busy, tab -> Triple(selected, busy, tab) },
        settingsRepository.preferences,
        combine(expanded, cache) { exp, c -> exp to c },
        combine(deviceItems, deviceSelection, deviceLoading) { devItems, devSel, devLoad ->
            Triple(devItems, devSel, devLoad)
        }
    ) { tree, (selected, busy, tab), prefs, (expandedIds, loaded), (devItems, devSel, devLoad) ->
        val (items, rootCounts) = tree
        val childMap = loaded.children
        val childCounts = rootCounts + loaded.counts
        val telegramActive = prefs.onboardingComplete
        val resolvedTab = when {
            tab == TrashTab.CLOUD && !telegramActive && supportsDeviceTrash -> TrashTab.DEVICE
            else -> tab
        }
        TrashUiState(
            items = items,
            rows = flatten(items, expandedIds, childMap, childCounts, depth = 0),
            selection = selected,
            autoClearDays = prefs.trashAutoClearDays,
            working = busy,
            loading = false,
            activeTab = resolvedTab,
            supportsDeviceTrash = supportsDeviceTrash,
            isTelegramConfigured = telegramActive,
            deviceItems = devItems,
            deviceSelection = devSel,
            deviceLoading = devLoad
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TrashUiState(supportsDeviceTrash = supportsDeviceTrash))

    fun applyInitialTab(tab: TrashTab) {
        if (tabInitialized) return
        tabInitialized = true
        if (tab == TrashTab.DEVICE && supportsDeviceTrash) {
            activeTab.value = TrashTab.DEVICE
            refreshDeviceTrash()
        } else {
            activeTab.value = TrashTab.CLOUD
        }
    }

    fun selectTab(tab: TrashTab) {
        if (tab == TrashTab.DEVICE && !supportsDeviceTrash) return
        activeTab.value = tab
        if (tab == TrashTab.DEVICE) {
            refreshDeviceTrash()
        }
    }

    fun refreshDeviceTrash() {
        val repo = storageSourceRepository ?: return
        if (!supportsDeviceTrash) return
        viewModelScope.launch {
            deviceLoading.value = deviceItems.value.isEmpty()
            val items = runCatching { repo.listDeviceTrash() }.getOrDefault(emptyList())
            deviceItems.value = items
            val validUris = items.mapTo(HashSet()) { it.uri }
            deviceSelection.update { it.intersect(validUris) }
            deviceLoading.value = false
        }
    }

    fun onDeviceTrashConsentCompleted(granted: Boolean) {
        val message = pendingDeviceActionMessage
        pendingDeviceActionMessage = null
        if (granted) {
            if (!message.isNullOrBlank()) {
                _messages.tryEmit(UiText.Plain(message))
            }
            refreshDeviceTrash()
        }
    }

    fun toggleExpanded(folderId: String) {
        val opening = folderId !in expanded.value
        if (opening) {
            expanded.update { it + folderId }
            if (folderId !in cache.value.children) {
                viewModelScope.launch {
                    val loaded = trashRepository.trashedChildren(folderId)
                    val nestedFolderIds = loaded
                        .filterIsInstance<TrashItem.Folder>()
                        .map { it.folder.id }
                    val nestedCounts = trashRepository.trashedChildCounts(nestedFolderIds)
                    cache.update { current ->
                        current.copy(
                            children = current.children + (folderId to loaded),
                            counts = current.counts + nestedCounts
                        )
                    }
                }
            }
        } else {
            val closing = descendantFolderIds(folderId) + folderId
            expanded.update { it - closing }
        }
    }

    private fun descendantFolderIds(folderId: String): Set<String> {
        val result = mutableSetOf<String>()
        var frontier = listOf(folderId)
        var guard = 0
        while (frontier.isNotEmpty() && guard++ < MAX_TREE_DEPTH) {
            frontier = frontier.flatMap { parent ->
                cache.value.children[parent]
                    .orEmpty()
                    .filterIsInstance<TrashItem.Folder>()
                    .map { it.folder.id }
            }
            result += frontier
        }
        return result
    }

    private fun flatten(
        items: List<TrashItem>,
        expandedIds: Set<String>,
        childMap: Map<String, List<TrashItem>>,
        childCounts: Map<String, Int>,
        depth: Int
    ): List<TrashRow> = items.flatMap { item ->
        val loaded = childMap[item.id]
        val hasChildren = when {
            loaded != null -> loaded.isNotEmpty()
            item is TrashItem.Folder -> (childCounts[item.id] ?: 0) > 0
            else -> false
        }
        val isOpen = hasChildren && item.id in expandedIds
        val row = TrashRow(
            item = item,
            depth = depth,
            expandable = hasChildren,
            expanded = isOpen
        )
        if (isOpen) {
            listOf(row) + flatten(
                loaded.orEmpty(),
                expandedIds,
                childMap,
                childCounts,
                depth + 1
            )
        } else {
            listOf(row)
        }
    }

    fun toggleSelection(id: String) {
        if (uiState.value.activeTab == TrashTab.DEVICE) {
            deviceSelection.update { if (id in it) it - id else it + id }
        } else {
            selection.update { if (id in it) it - id else it + id }
        }
    }

    fun clearSelection() {
        selection.update { emptySet() }
        deviceSelection.update { emptySet() }
    }

    fun selectAll() {
        if (uiState.value.activeTab == TrashTab.DEVICE) {
            deviceSelection.value = deviceItems.value.mapTo(HashSet()) { it.uri }
        } else {
            selection.value = uiState.value.rows
                .filter { row -> row.selectable }
                .map { row -> row.item.id }
                .toSet()
        }
    }

    fun startRangeSelection() {
        rangeBase = if (uiState.value.activeTab == TrashTab.DEVICE) {
            deviceSelection.value
        } else {
            selection.value
        }
    }

    fun extendRangeSelection(ids: List<String>) {
        val base = rangeBase ?: return
        if (uiState.value.activeTab == TrashTab.DEVICE) {
            deviceSelection.update { base + ids }
        } else {
            selection.update { base + ids }
        }
    }

    fun endRangeSelection() {
        rangeBase = null
    }

    fun restoreSelected() {
        if (uiState.value.activeTab == TrashTab.DEVICE) {
            val selectedUris = deviceSelection.value
            val targets = deviceItems.value.filter { it.uri in selectedUris }
            if (targets.isEmpty()) return
            clearSelection()
            restoreDeviceItems(targets)
            return
        }
        val (fileIds, folderIds) = partitionSelection()
        val total = fileIds.size + folderIds.size
        clearSelection()
        viewModelScope.launch {
            working.value = UiText.PluralResource(Res.plurals.trash_restoring_items, total, total)
            var failed = 0
            withContext(NonCancellable) {
                if (fileIds.isNotEmpty() &&
                    trashRepository.restoreFiles(fileIds) is AppResult.Failure
                ) {
                    failed += fileIds.size
                }
                folderIds.forEach { folderId ->
                    if (trashRepository.restoreFolder(folderId) is AppResult.Failure) failed++
                }
            }
            working.value = null
            _messages.tryEmit(
                if (failed == 0) {
                    UiText.Resource(Res.string.trash_restored, total)
                } else {
                    UiText.Resource(Res.string.trash_restored_partial, total - failed, failed)
                }
            )
        }
    }

    fun deleteSelectedForever() {
        if (uiState.value.activeTab == TrashTab.DEVICE) {
            val selectedUris = deviceSelection.value
            val targets = deviceItems.value.filter { it.uri in selectedUris }
            if (targets.isEmpty()) return
            clearSelection()
            deleteDeviceItemsForever(targets)
            return
        }
        val (fileIds, folderIds) = partitionSelection()
        val total = fileIds.size + folderIds.size
        clearSelection()
        viewModelScope.launch {
            working.value = UiText.PluralResource(Res.plurals.trash_deleting_items, total, total)
            var failed = 0
            var lastError: UiText? = null
            withContext(NonCancellable) {
                if (fileIds.isNotEmpty()) {
                    val result = trashRepository.deleteFilesPermanently(fileIds)
                    if (result is AppResult.Failure) {
                        failed += fileIds.size
                        lastError = result.error.toUiText()
                    }
                }
                folderIds.forEach { folderId ->
                    val result = trashRepository.deleteFolderPermanently(folderId)
                    if (result is AppResult.Failure) {
                        failed++
                        lastError = result.error.toUiText()
                    }
                }
            }
            working.value = null
            _messages.tryEmit(
                when {
                    failed == 0 -> UiText.Resource(Res.string.trash_deleted_permanently, total)
                    else -> lastError
                        ?: UiText.Resource(Res.string.trash_delete_partial, failed, total)
                }
            )
        }
    }

    fun emptyTrash() {
        if (uiState.value.activeTab == TrashTab.DEVICE) {
            val targets = deviceItems.value
            if (targets.isEmpty()) return
            clearSelection()
            deleteDeviceItemsForever(targets, emptyAll = true)
            return
        }
        viewModelScope.launch {
            working.value = UiText.Resource(Res.string.trash_emptying)
            val result = withContext(NonCancellable) { trashRepository.emptyTrash() }
            working.value = null
            when (result) {
                is AppResult.Success -> _messages.tryEmit(UiText.Resource(Res.string.message_trash_emptied))
                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    private fun restoreDeviceItems(targets: List<DeviceTrashItem>) {
        val repo = storageSourceRepository ?: return
        viewModelScope.launch {
            when (val res = repo.restoreDeviceTrash(targets)) {
                is DeviceTrashOperationResult.Completed -> {
                    val restoredUris = targets.mapTo(HashSet()) { it.uri }
                    deviceItems.update { list -> list.filterNot { it.uri in restoredUris } }
                    _messages.tryEmit(UiText.Plain("Restored ${res.count} ${if (res.count == 1) "item" else "items"} to device"))
                    refreshDeviceTrash()
                }
                is DeviceTrashOperationResult.NeedsConsent -> {
                    pendingDeviceActionMessage = "Restored ${targets.size} ${if (targets.size == 1) "item" else "items"} to device"
                    _deleteConsentRequests.tryEmit(res.request)
                }
                is DeviceTrashOperationResult.Unsupported -> {
                    _messages.tryEmit(UiText.Plain("Could not restore selected items from MediaStore Trash."))
                }
            }
        }
    }

    private fun deleteDeviceItemsForever(targets: List<DeviceTrashItem>, emptyAll: Boolean = false) {
        val repo = storageSourceRepository ?: return
        viewModelScope.launch {
            when (val res = repo.deleteDeviceTrashForever(targets)) {
                is DeviceTrashOperationResult.Completed -> {
                    val deletedUris = targets.mapTo(HashSet()) { it.uri }
                    deviceItems.update { list -> list.filterNot { it.uri in deletedUris } }
                    _messages.tryEmit(
                        if (emptyAll) UiText.Plain("Emptied device MediaStore Trash.")
                        else UiText.Plain("Permanently deleted ${res.count} ${if (res.count == 1) "item" else "items"}")
                    )
                    refreshDeviceTrash()
                }
                is DeviceTrashOperationResult.NeedsConsent -> {
                    pendingDeviceActionMessage = if (emptyAll) {
                        "Emptied device MediaStore Trash."
                    } else {
                        "Permanently deleted ${targets.size} ${if (targets.size == 1) "item" else "items"}"
                    }
                    _deleteConsentRequests.tryEmit(res.request)
                }
                is DeviceTrashOperationResult.Unsupported -> {
                    _messages.tryEmit(UiText.Plain("Could not delete selected items from MediaStore Trash."))
                }
            }
        }
    }

    private fun partitionSelection(): Pair<List<String>, List<String>> {
        val selected = selection.value
        val items = uiState.value.items
        val fileIds = items.filterIsInstance<TrashItem.File>()
            .map { it.file.id }
            .filter { it in selected }
        val folderIds = items.filterIsInstance<TrashItem.Folder>()
            .map { it.folder.id }
            .filter { it in selected }
        return fileIds to folderIds
    }

    private companion object {
        const val MAX_TREE_DEPTH = 64
    }
}
