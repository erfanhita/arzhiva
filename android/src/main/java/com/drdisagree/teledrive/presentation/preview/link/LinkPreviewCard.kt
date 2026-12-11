package com.drdisagree.teledrive.presentation.preview.link

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.automirrored.filled.OpenInNew
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Link
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.drdisagree.teledrive.domain.model.LinkMetadata
import com.drdisagree.teledrive.presentation.common.scaledBy
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaPrimaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.preview_open_link
import java.io.File
import org.jetbrains.compose.resources.stringResource

/** A link with nothing to show stays a plain open action rather than an empty card. */
@Composable
fun SavedLink(
    url: String,
    onOpen: () -> Unit,
    loadMetadata: suspend (String) -> LinkMetadata?,
    modifier: Modifier = Modifier,
    textScale: Float = 1f
) {
    val palette = LocalArzhivaPalette.current
    val state by produceState<LinkState>(initialValue = LinkState.Loading, url) {
        val metadata = loadMetadata(url)
        value = when {
            metadata == null -> LinkState.Bare
            metadata.title == null &&
                metadata.description == null &&
                metadata.imagePath == null -> LinkState.Bare

            else -> LinkState.Article(metadata)
        }
    }

    when (val current = state) {
        LinkState.Loading -> Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 32.dp)
        ) {
            CircularProgressIndicator(
                color = palette.accentPrimary,
                modifier = Modifier.size(SPINNER_SIZE),
                strokeWidth = SPINNER_STROKE
            )
        }

        LinkState.Bare -> BareLink(url, onOpen, textScale, modifier)
        is LinkState.Article -> ArticleCard(url, current.metadata, onOpen, textScale, modifier)
    }
}

@Composable
private fun BareLink(
    url: String,
    onOpen: () -> Unit,
    textScale: Float,
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.FROSTED,
        shape = RoundedCornerShape(ArzhivaSpacing.RadiusSheet),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Link,
                contentDescription = null,
                tint = palette.accentPrimary,
                modifier = Modifier.size(BARE_ICON_SIZE)
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = url,
                style = MaterialTheme.typography.bodyLarge.scaledBy(textScale),
                color = palette.inkPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(18.dp))
            ArzhivaPrimaryButton(
                text = stringResource(Res.string.preview_open_link),
                icon = Icons.AutoMirrored.Filled.OpenInNew,
                onClick = onOpen
            )
        }
    }
}

@Composable
private fun ArticleCard(
    url: String,
    metadata: LinkMetadata,
    onOpen: () -> Unit,
    textScale: Float,
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    val cardShape = RoundedCornerShape(ArzhivaSpacing.RadiusSheet)
    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.ELEVATED,
        shape = cardShape,
        onClick = onOpen,
        modifier = modifier.fillMaxWidth()
    ) {
        metadata.imagePath?.let { path ->
            AsyncImage(
                model = File(path),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(PREVIEW_ASPECT)
                    .clip(RoundedCornerShape(topStart = ArzhivaSpacing.RadiusSheet, topEnd = ArzhivaSpacing.RadiusSheet))
            )
        }
        Column(modifier = Modifier.padding(18.dp)) {
            metadata.title?.let { title ->
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.scaledBy(textScale),
                    color = palette.inkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
            }
            Text(
                text = metadata.siteName ?: url,
                style = MaterialTheme.typography.bodySmall.scaledBy(textScale),
                color = palette.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            metadata.description?.let { description ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium.scaledBy(textScale),
                    color = palette.inkSecondary,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(16.dp))
            ArzhivaPrimaryButton(
                text = stringResource(Res.string.preview_open_link),
                icon = Icons.AutoMirrored.Filled.OpenInNew,
                onClick = onOpen
            )
        }
    }
}

private const val PREVIEW_ASPECT = 16f / 9f
private val SPINNER_SIZE = 22.dp
private val SPINNER_STROKE = 2.dp
private val BARE_ICON_SIZE = 48.dp
