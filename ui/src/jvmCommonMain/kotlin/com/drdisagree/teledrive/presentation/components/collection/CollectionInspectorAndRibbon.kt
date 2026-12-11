package com.drdisagree.teledrive.presentation.components.collection

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.automirrored.filled.DriveFileMove
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Close
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Deselect
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Download
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.MoreVert
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.SelectAll
import com.drdisagree.teledrive.presentation.designsystem.icons.rounded.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaBadgeChip
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassIconButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaPrimaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSecondaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTone
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_actions
import com.drdisagree.teledrive.resources.common_clear_selection
import com.drdisagree.teledrive.resources.common_deselect_all
import com.drdisagree.teledrive.resources.common_download
import com.drdisagree.teledrive.resources.common_move_trash
import com.drdisagree.teledrive.resources.common_rename
import com.drdisagree.teledrive.resources.common_select_all
import com.drdisagree.teledrive.resources.common_selection_count
import com.drdisagree.teledrive.resources.files_move
import org.jetbrains.compose.resources.stringResource
import com.drdisagree.teledrive.presentation.components.menu.ActionMenu
import com.drdisagree.teledrive.presentation.components.file.FileThumbnail
import com.drdisagree.teledrive.presentation.components.menu.MenuAction
import com.drdisagree.teledrive.presentation.components.file.label

@Composable
fun DesktopSelectionRibbon(
    count: Int,
    allSelected: Boolean,
    overflowExpanded: Boolean,
    onOverflowChange: (Boolean) -> Unit,
    onClear: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onMove: () -> Unit,
    actions: List<MenuAction>,
    modifier: Modifier = Modifier,
    onDownload: (() -> Unit)? = null
) {
    val palette = LocalArzhivaPalette.current
    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.TINTED,
        shape = RoundedCornerShape(14.dp),
        accentBorder = true,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ArzhivaGlassIconButton(
                icon = Icons.Filled.Close,
                contentDescription = stringResource(Res.string.common_clear_selection),
                onClick = onClear
            )
            Text(
                text = stringResource(Res.string.common_selection_count, count),
                style = MaterialTheme.typography.titleSmall,
                color = palette.inkPrimary,
                modifier = Modifier.weight(1f)
            )
            ArzhivaGlassIconButton(
                icon = if (allSelected) Icons.Filled.Deselect else Icons.Filled.SelectAll,
                contentDescription = stringResource(
                    if (allSelected) Res.string.common_deselect_all else Res.string.common_select_all
                ),
                onClick = onToggleSelectAll
            )
            if (onDownload != null) {
                ArzhivaGlassIconButton(
                    icon = Icons.Filled.Download,
                    contentDescription = stringResource(Res.string.common_download),
                    onClick = onDownload
                )
            }
            ArzhivaGlassIconButton(
                icon = Icons.AutoMirrored.Filled.DriveFileMove,
                contentDescription = stringResource(Res.string.files_move),
                onClick = onMove
            )
            Box {
                ArzhivaGlassIconButton(
                    icon = Icons.Filled.MoreVert,
                    contentDescription = stringResource(Res.string.common_actions),
                    onClick = { onOverflowChange(true) }
                )
                ActionMenu(
                    expanded = overflowExpanded,
                    onDismissRequest = { onOverflowChange(false) },
                    actions = actions
                )
            }
        }
    }
}

@Composable
fun ArzhivaFileInspectorPanel(
    file: DriveFile,
    onOpenPreview: () -> Unit,
    onDownload: () -> Unit,
    onRename: () -> Unit,
    onTrash: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.CHROME,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 14.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "INSPECTOR",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accentPrimary
                )
                ArzhivaGlassIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close inspector",
                    onClick = onDismiss
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surfaceElevated)
                    .border(1.dp, palette.borderHairline, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                FileThumbnail(
                    file = file,
                    contentDescription = file.name,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Text(
                text = file.name,
                style = MaterialTheme.typography.titleMedium,
                color = palette.inkPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                ArzhivaBadgeChip(
                    text = Formatters.bytes(file.sizeBytes),
                    tone = ArzhivaTone.NEUTRAL,
                    forceLtrText = true
                )
                if (file.partCount > 1) {
                    ArzhivaBadgeChip(
                        text = "${file.partCount} × 512M",
                        tone = ArzhivaTone.COBALT,
                        forceLtrText = true
                    )
                }
                if (file.isEncrypted) {
                    ArzhivaBadgeChip(
                        text = "AES-256-GCM",
                        tone = ArzhivaTone.AMBER,
                        forceLtrText = true
                    )
                }
            }

            ArzhivaGlassSurface(
                variant = ArzhivaGlassVariant.ELEVATED,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InspectorRow("Type", file.mimeType)
                    val w = file.width
                    val h = file.height
                    if (w != null && h != null && w > 0 && h > 0) {
                        InspectorRow("Dimensions", "$w × $h")
                    }
                    file.durationMs?.takeIf { it > 0 }?.let { duration ->
                        InspectorRow("Duration", Formatters.duration(duration))
                    }
                    InspectorRow("Backup", file.backupState.name)
                    InspectorRow("Modified", Formatters.date(file.modifiedAt))
                    file.contentHash?.takeIf { it.isNotBlank() }?.let { hash ->
                        InspectorRow("SHA-256", hash.take(16) + "…")
                    }
                }
            }

            Spacer(Modifier.weight(1f, fill = false))

            ArzhivaPrimaryButton(
                text = "Open / Preview",
                onClick = onOpenPreview,
                modifier = Modifier.fillMaxWidth()
            )
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_download),
                onClick = onDownload,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ArzhivaSecondaryButton(
                    text = stringResource(Res.string.common_rename),
                    onClick = onRename,
                    modifier = Modifier.weight(1f)
                )
                ArzhivaSecondaryButton(
                    text = stringResource(Res.string.common_move_trash),
                    onClick = onTrash,
                    tone = ArzhivaTone.DANGER,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun InspectorRow(label: String, value: String) {
    val palette = LocalArzhivaPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.inkTertiary)
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = palette.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
