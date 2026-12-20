package com.arzhiva.presentation.trash

import com.arzhiva.domain.model.TrashItem
import com.arzhiva.domain.storage.DeviceTrashItem
import com.arzhiva.presentation.common.UiText

enum class TrashTab {
    CLOUD,
    DEVICE
}

data class TrashUiState(
    val items: List<TrashItem> = emptyList(),
    val rows: List<TrashRow> = emptyList(),
    val selection: Set<String> = emptySet(),
    val autoClearDays: Int = 30,
    val working: UiText? = null,
    val loading: Boolean = true,
    val activeTab: TrashTab = TrashTab.CLOUD,
    val supportsDeviceTrash: Boolean = false,
    val isTelegramConfigured: Boolean = false,
    val deviceItems: List<DeviceTrashItem> = emptyList(),
    val deviceSelection: Set<String> = emptySet(),
    val deviceLoading: Boolean = false
) {
    val selectionMode: Boolean
        get() = when (activeTab) {
            TrashTab.CLOUD -> selection.isNotEmpty()
            TrashTab.DEVICE -> deviceSelection.isNotEmpty()
        }

    val activeSelectionCount: Int
        get() = when (activeTab) {
            TrashTab.CLOUD -> selection.size
            TrashTab.DEVICE -> deviceSelection.size
        }
}
