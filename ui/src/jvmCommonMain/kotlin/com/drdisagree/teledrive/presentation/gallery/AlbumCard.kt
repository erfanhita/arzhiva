package com.drdisagree.teledrive.presentation.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.drdisagree.teledrive.core.media.ThumbnailModel
import com.drdisagree.teledrive.domain.model.MediaAlbum
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaBadgeChip
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTone
import com.drdisagree.teledrive.presentation.designsystem.arzhivaPressScale
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.album_not_in_folder
import com.drdisagree.teledrive.resources.item_count
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun AlbumCard(
    album: MediaAlbum,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false
) {
    val palette = LocalArzhivaPalette.current
    val albumName = album.name ?: stringResource(Res.string.album_not_in_folder)
    val shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard)
    val interactionSource = remember { MutableInteractionSource() }
    var thumbFailed by remember(album.coverFileId) { mutableStateOf(false) }

    val cardBrush = if (selected) {
        Brush.verticalGradient(listOf(palette.accentSubtle, palette.glassFillBottom))
    } else {
        Brush.verticalGradient(listOf(palette.glassFillTop, palette.glassFillBottom))
    }
    val borderBrush = if (selected) {
        Brush.verticalGradient(
            listOf(palette.accentPrimary, palette.accentPrimary.copy(alpha = 0.55f))
        )
    } else {
        Brush.verticalGradient(listOf(palette.glassSpecularRim, palette.glassBorderBottom))
    }

    Column(
        modifier = modifier
            .arzhivaPressScale(interactionSource, hoverScale = 1.01f)
            .clip(shape)
            .background(cardBrush)
            .border(1.dp, borderBrush, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.verticalGradient(listOf(palette.surfaceElevated, palette.surfaceOverlay))
                )
                .border(1.dp, palette.borderHairline.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            val coverFileId = album.coverFileId
            if (coverFileId != null && !thumbFailed) {
                AsyncImage(
                    model = ThumbnailModel(coverFileId),
                    contentDescription = albumName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    onError = { thumbFailed = true }
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.PhotoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(30.dp),
                    tint = palette.inkTertiary
                )
            }
            if (album.itemCount > 0) {
                ArzhivaBadgeChip(
                    text = album.itemCount.toString(),
                    tone = if (selected) ArzhivaTone.TEAL else ArzhivaTone.NEUTRAL,
                    forceLtrText = true,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                )
            }
        }
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = albumName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = pluralStringResource(Res.plurals.item_count, album.itemCount, album.itemCount),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = palette.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
