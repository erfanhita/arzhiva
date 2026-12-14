package com.arzhiva.presentation.collection

import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.filled.Archive
import com.arzhiva.presentation.designsystem.icons.filled.OfflinePin
import com.arzhiva.presentation.designsystem.icons.filled.Star
import com.arzhiva.presentation.designsystem.icons.filled.VisibilityOff
import androidx.compose.ui.graphics.vector.ImageVector
import com.arzhiva.resources.Res
import com.arzhiva.resources.collection_archived_empty
import com.arzhiva.resources.collection_archived_subtitle
import com.arzhiva.resources.collection_archived_title
import com.arzhiva.resources.collection_favorites_empty
import com.arzhiva.resources.collection_favorites_subtitle
import com.arzhiva.resources.collection_favorites_title
import com.arzhiva.resources.collection_hidden_empty
import com.arzhiva.resources.collection_hidden_subtitle
import com.arzhiva.resources.collection_hidden_title
import com.arzhiva.resources.collection_offline_empty
import com.arzhiva.resources.collection_offline_subtitle
import com.arzhiva.resources.collection_offline_title
import org.jetbrains.compose.resources.StringResource

enum class CollectionType(
    val titleRes: StringResource,
    val subtitleRes: StringResource,
    val icon: ImageVector,
    val emptyMessageRes: StringResource
) {
    FAVORITES(
        titleRes = Res.string.collection_favorites_title,
        subtitleRes = Res.string.collection_favorites_subtitle,
        icon = Icons.Filled.Star,
        emptyMessageRes = Res.string.collection_favorites_empty
    ),
    AVAILABLE_OFFLINE(
        titleRes = Res.string.collection_offline_title,
        subtitleRes = Res.string.collection_offline_subtitle,
        icon = Icons.Filled.OfflinePin,
        emptyMessageRes = Res.string.collection_offline_empty
    ),
    ARCHIVED(
        titleRes = Res.string.collection_archived_title,
        subtitleRes = Res.string.collection_archived_subtitle,
        icon = Icons.Filled.Archive,
        emptyMessageRes = Res.string.collection_archived_empty
    ),
    HIDDEN(
        titleRes = Res.string.collection_hidden_title,
        subtitleRes = Res.string.collection_hidden_subtitle,
        icon = Icons.Filled.VisibilityOff,
        emptyMessageRes = Res.string.collection_hidden_empty
    )
}
