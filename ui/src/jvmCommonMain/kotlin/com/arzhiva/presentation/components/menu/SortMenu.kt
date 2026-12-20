package com.arzhiva.presentation.components.menu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.arzhiva.domain.model.FileSortField
import com.arzhiva.domain.model.SortDirection
import com.arzhiva.presentation.components.pointer.FocusRingHost
import com.arzhiva.presentation.designsystem.ArzhivaGlassSheetSurface
import com.arzhiva.presentation.designsystem.ArzhivaViewportClass
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.arzhivaPressScale
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.filled.ArrowDownward
import com.arzhiva.presentation.designsystem.icons.filled.ArrowUpward
import com.arzhiva.presentation.designsystem.rememberArzhivaViewportClass
import com.arzhiva.resources.Res
import com.arzhiva.resources.files_sort
import com.arzhiva.resources.files_sort_ascending
import com.arzhiva.resources.files_sort_backup_status
import com.arzhiva.resources.files_sort_date_added
import com.arzhiva.resources.files_sort_date_modified
import com.arzhiva.resources.files_sort_date_taken
import com.arzhiva.resources.files_sort_descending
import com.arzhiva.resources.files_sort_name
import com.arzhiva.resources.files_sort_size
import com.arzhiva.resources.files_sort_type
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SortMenu(
    expanded: Boolean,
    current: FileSortField,
    direction: SortDirection,
    onDismiss: () -> Unit,
    onSelect: (FileSortField, SortDirection) -> Unit,
    fields: List<FileSortField> = FILE_SORT_FIELDS
) {
    val palette = LocalArzhivaPalette.current
    val isCompact = rememberArzhivaViewportClass() == ArzhivaViewportClass.COMPACT

    if (isCompact) {
        if (expanded) {
            ModalBottomSheet(
                onDismissRequest = onDismiss,
                containerColor = Color.Transparent,
                dragHandle = null
            ) {
                ArzhivaGlassSheetSurface {
                    Text(
                        text = stringResource(Res.string.files_sort),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkPrimary,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                    )
                    SortMenuItems(
                        fields = fields,
                        current = current,
                        direction = direction,
                        isSheet = true,
                        onSelect = onSelect
                    )
                }
            }
        }
        return
    }

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        offset = DpOffset(x = (-8).dp, y = 4.dp),
        shape = RoundedCornerShape(18.dp),
        containerColor = palette.surfaceElevated,
        tonalElevation = 0.dp,
        shadowElevation = 20.dp,
        border = BorderStroke(1.dp, palette.borderStrong),
        modifier = Modifier.widthIn(min = 220.dp, max = 280.dp)
    ) {
        FocusRingHost {
            SortMenuItems(
                fields = fields,
                current = current,
                direction = direction,
                isSheet = false,
                onSelect = onSelect
            )
        }
    }
}

@Composable
private fun SortMenuItems(
    fields: List<FileSortField>,
    current: FileSortField,
    direction: SortDirection,
    isSheet: Boolean,
    onSelect: (FileSortField, SortDirection) -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val ascending = direction == SortDirection.ASCENDING
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (isSheet) 0.dp else 8.dp, vertical = if (isSheet) 4.dp else 6.dp),
        verticalArrangement = Arrangement.spacedBy(if (isSheet) 4.dp else 2.dp)
    ) {
        fields.forEach { field ->
            val selected = field == current
            val interactionSource = remember { MutableInteractionSource() }
            val hovered by interactionSource.collectIsHoveredAsState()
            val rowShape = RoundedCornerShape(if (isSheet) 14.dp else 12.dp)
            val bg = when {
                selected -> palette.accentSubtle
                hovered -> palette.surfaceOverlay
                else -> Color.Transparent
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (isSheet) 50.dp else 42.dp)
                    .arzhivaPressScale(interactionSource, pressedScale = 0.985f)
                    .clip(rowShape)
                    .background(bg, rowShape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClick = {
                            val newDirection = if (selected) {
                                if (ascending) SortDirection.DESCENDING else SortDirection.ASCENDING
                            } else {
                                when (field) {
                                    FileSortField.SIZE,
                                    FileSortField.DATE_MODIFIED,
                                    FileSortField.DATE_TAKEN,
                                    FileSortField.DATE_ADDED -> SortDirection.DESCENDING
                                    else -> SortDirection.ASCENDING
                                }
                            }
                            onSelect(field, newDirection)
                        }
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(
                        when (field) {
                            FileSortField.NAME -> Res.string.files_sort_name
                            FileSortField.SIZE -> Res.string.files_sort_size
                            FileSortField.DATE_MODIFIED -> Res.string.files_sort_date_modified
                            FileSortField.DATE_TAKEN -> Res.string.files_sort_date_taken
                            FileSortField.DATE_ADDED -> Res.string.files_sort_date_added
                            FileSortField.TYPE -> Res.string.files_sort_type
                            FileSortField.BACKUP_STATUS -> Res.string.files_sort_backup_status
                        }
                    ),
                    style = if (isSheet) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) palette.accentPrimary else palette.inkPrimary,
                    modifier = Modifier.weight(1f)
                )
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.accentPrimary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (ascending) Icons.Filled.ArrowUpward else Icons.Filled.ArrowDownward,
                            contentDescription = stringResource(
                                if (ascending) Res.string.files_sort_ascending
                                else Res.string.files_sort_descending
                            ),
                            tint = palette.accentPrimary,
                            modifier = Modifier.size(SORT_ICON_SIZE)
                        )
                    }
                }
            }
        }
    }
}

private val FILE_SORT_FIELDS = FileSortField.entries - FileSortField.DATE_TAKEN

internal val GALLERY_SORT_FIELDS = FileSortField.entries - FileSortField.DATE_MODIFIED

private val SORT_ICON_SIZE = 16.dp
