package com.drdisagree.teledrive.presentation.components.file

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.CheckCircle
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Lock
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.OfflinePin
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.core.transfer.FileParts
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaBadgeChip
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTone
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_content_description_available_offline
import com.drdisagree.teledrive.resources.common_content_description_favorite
import com.drdisagree.teledrive.resources.common_content_description_selected
import com.drdisagree.teledrive.resources.common_select
import org.jetbrains.compose.resources.stringResource
import com.drdisagree.teledrive.presentation.components.collection.tileRole

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileGridItem(
    file: DriveFile,
    selected: Boolean,
    showFavorite: Boolean = true,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    checked: Boolean = selected
) {
    val palette = LocalArzhivaPalette.current
    val shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard)

    val effectiveParts = if (file.partCount > 1) {
        file.partCount
    } else if (file.sizeBytes > FileParts.PART_SIZE) {
        FileParts.countFor(file.sizeBytes)
    } else {
        0
    }

    val bgBrush = if (selected) {
        Brush.verticalGradient(
            listOf(
                palette.accentPrimary.copy(alpha = if (palette.isDark) 0.24f else 0.16f),
                palette.accentPrimary.copy(alpha = if (palette.isDark) 0.12f else 0.08f)
            )
        )
    } else {
        Brush.verticalGradient(listOf(palette.surfacePrimary, palette.surfaceElevated.copy(alpha = 0.7f)))
    }
    val borderBrush = if (selected) {
        Brush.verticalGradient(
            listOf(palette.accentPrimary, palette.accentPrimary.copy(alpha = 0.45f))
        )
    } else {
        Brush.verticalGradient(listOf(palette.borderHairline, palette.borderHairline))
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(bgBrush)
            .border(width = if (selected) 1.5.dp else 1.dp, brush = borderBrush, shape = shape)
            .combinedClickable(
                onLongClickLabel = stringResource(Res.string.common_select),
                onClick = onClick,
                onLongClick = onLongClick
            )
            .then(if (compact) Modifier.semantics { tileRole() } else Modifier)
    ) {
        Box {
            FileThumbnail(
                file = file,
                contentDescription = if (compact) file.name else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            )
            if (checked) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(palette.glassChromeTop)
                        .border(1.dp, palette.glassSpecularRim, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = stringResource(Res.string.common_content_description_selected),
                        modifier = Modifier.size(19.dp),
                        tint = palette.accentPrimary
                    )
                }
            }
            if (effectiveParts > 1 && !compact) {
                ArzhivaBadgeChip(
                    text = "${effectiveParts}×512M",
                    tone = ArzhivaTone.AMBER,
                    forceLtrText = true,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                )
            }
            if (file.backupState != BackupState.BACKED_UP) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(palette.glassChromeTop)
                        .border(1.dp, palette.glassBorderBottom, CircleShape)
                        .padding(4.dp)
                ) {
                    BackupStateBadge(file = file)
                }
            }
        }
        if (!compact) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = file.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (file.isEncrypted) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = palette.vaultAmber
                        )
                    }
                    if (file.isFavorite && showFavorite) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = stringResource(
                                Res.string.common_content_description_favorite
                            ),
                            modifier = Modifier.size(14.dp),
                            tint = palette.vaultAmber
                        )
                    }
                    if (file.isAvailableOffline) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Filled.OfflinePin,
                            contentDescription = stringResource(
                                Res.string.common_content_description_available_offline
                            ),
                            modifier = Modifier.size(14.dp),
                            tint = palette.telemetryCobalt
                        )
                    }
                }
                Text(
                    text = Formatters.bytes(file.sizeBytes),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
