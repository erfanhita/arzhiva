package com.arzhiva.presentation.files

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import com.arzhiva.core.media.LocalEntryThumbnailModel
import com.arzhiva.domain.storage.DeviceFileCategory
import com.arzhiva.domain.storage.StorageEntry
import com.arzhiva.presentation.common.Formatters
import com.arzhiva.presentation.components.menu.ActionMenu
import com.arzhiva.presentation.components.menu.MenuAction
import com.arzhiva.presentation.designsystem.ArzhivaActionDivider
import com.arzhiva.presentation.designsystem.ArzhivaActionPill
import com.arzhiva.presentation.designsystem.ArzhivaActionSegment
import com.arzhiva.presentation.designsystem.ArzhivaEmptyState
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaPrimaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.desktopHorizontalLazyWheel
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.ViewList
import com.arzhiva.presentation.designsystem.icons.filled.Check
import com.arzhiva.presentation.designsystem.icons.filled.CloudUpload
import com.arzhiva.presentation.designsystem.icons.filled.DeleteOutline
import com.arzhiva.presentation.designsystem.icons.filled.GridView
import com.arzhiva.presentation.designsystem.icons.filled.MoreVert
import com.arzhiva.presentation.designsystem.icons.filled.Movie
import com.arzhiva.presentation.designsystem.icons.filled.PictureAsPdf
import com.arzhiva.presentation.designsystem.icons.filled.PlayArrow
import com.arzhiva.presentation.designsystem.icons.filled.Refresh
import com.arzhiva.presentation.designsystem.icons.filled.SelectAll
import com.arzhiva.presentation.designsystem.icons.outlined.Archive
import com.arzhiva.presentation.designsystem.icons.outlined.AudioFile
import com.arzhiva.presentation.designsystem.icons.outlined.Description
import com.arzhiva.presentation.designsystem.icons.outlined.Folder
import com.arzhiva.presentation.designsystem.icons.outlined.FolderOpen
import com.arzhiva.presentation.designsystem.icons.outlined.Image
import com.arzhiva.presentation.designsystem.icons.outlined.LockOpen
import com.arzhiva.presentation.designsystem.icons.outlined.PhotoLibrary
import com.arzhiva.presentation.permissions.AppPermission
import com.arzhiva.presentation.platform.system.LocalPermissionRequester
import com.arzhiva.presentation.platform.system.LocalSystemScreens
import com.arzhiva.resources.Res
import com.arzhiva.resources.common_backed_up
import com.arzhiva.resources.common_browse_folders
import com.arzhiva.resources.common_category_options
import com.arzhiva.resources.common_device_trash
import com.arzhiva.resources.common_refresh
import com.arzhiva.resources.common_select_all_cd
import com.arzhiva.resources.common_selected
import com.arzhiva.resources.device_cat_allow
import com.arzhiva.resources.device_cat_archives
import com.arzhiva.resources.device_cat_audio
import com.arzhiva.resources.device_cat_docs
import com.arzhiva.resources.device_cat_folders
import com.arzhiva.resources.files_perm_downloads_all
import com.arzhiva.resources.device_cat_grant_all_files_hint
import com.arzhiva.resources.device_cat_grant_media_hint
import com.arzhiva.resources.device_cat_pdfs
import com.arzhiva.resources.device_cat_photos
import com.arzhiva.resources.device_cat_videos
import com.arzhiva.resources.files_cat_empty_desc
import com.arzhiva.resources.files_cat_empty_title
import java.io.File
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Large, high-contrast quick category bar inside "This Device" so any user can jump straight to
 * Photos, Videos, PDFs, Docs, Audio, or Archives while keeping full Folder browsing right at the start.
 */
@Composable
internal fun DeviceCategoryBar(
    selectedCategory: DeviceFileCategory,
    onSelectCategory: (DeviceFileCategory) -> Unit,
    firstCategoryLabel: String? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    val listState = rememberLazyListState()
    LazyRow(
        state = listState,
        modifier = modifier
            .fillMaxWidth()
            .desktopHorizontalLazyWheel(listState),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(DeviceFileCategory.entries, key = { it.name }) { category ->
            val selected = category == selectedCategory
            val icon = deviceCategoryIcon(category)
            val label = if (category == DeviceFileCategory.FOLDERS && !firstCategoryLabel.isNullOrBlank()) {
                firstCategoryLabel
            } else {
                stringResource(deviceCategoryLabelRes(category))
            }
            val accent = if (category == DeviceFileCategory.FOLDERS) {
                palette.vaultAmber
            } else {
                palette.accentPrimary
            }
            CategoryFilterPill(
                label = label,
                icon = icon,
                selected = selected,
                accent = accent,
                onClick = { onSelectCategory(category) }
            )
        }
    }
}

@Composable
internal fun CategoryFilterPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: Int? = null
) {
    val palette = LocalArzhivaPalette.current
    val bg = if (selected) accent.copy(alpha = 0.2f) else palette.surfaceOverlay
    val borderColor = if (selected) accent else palette.borderHairline

    Row(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) accent else palette.inkSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) palette.inkPrimary else palette.inkSecondary,
            maxLines = 1
        )
        if (count != null && count > 0) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) accent else palette.inkTertiary,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun DeviceCategoryHeaderBar(
    category: DeviceFileCategory,
    itemCount: Int,
    gridView: Boolean,
    showViewToggle: Boolean,
    onToggleGridView: () -> Unit,
    onSelectAll: () -> Unit,
    onRefresh: () -> Unit,
    onOpenDeviceTrash: (() -> Unit)? = null,
    sortAction: (@Composable () -> Unit)? = null
) {
    val palette = LocalArzhivaPalette.current
    val categoryLabel = stringResource(deviceCategoryLabelRes(category))
    var moreExpanded by remember { mutableStateOf(false) }

    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.ELEVATED,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = deviceCategoryIcon(category),
                contentDescription = null,
                tint = palette.accentPrimary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "$categoryLabel · $itemCount",
                style = MaterialTheme.typography.titleSmall,
                color = palette.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            ArzhivaActionPill {
                if (sortAction != null) {
                    sortAction()
                }
                if (showViewToggle) {
                    if (sortAction != null) ArzhivaActionDivider()
                    ArzhivaActionSegment(
                        icon = if (gridView) {
                            Icons.AutoMirrored.Filled.ViewList
                        } else {
                            Icons.Filled.GridView
                        },
                        contentDescription = if (gridView) "List view" else "Grid view",
                        onClick = onToggleGridView
                    )
                } else if (itemCount > 0) {
                    if (sortAction != null) ArzhivaActionDivider()
                    ArzhivaActionSegment(
                        icon = Icons.Filled.SelectAll,
                        contentDescription = stringResource(Res.string.common_select_all_cd),
                        onClick = onSelectAll
                    )
                }
                ArzhivaActionDivider()
                Box {
                    ArzhivaActionSegment(
                        icon = Icons.Filled.MoreVert,
                        contentDescription = stringResource(Res.string.common_category_options),
                        onClick = { moreExpanded = true }
                    )
                    ActionMenu(
                        expanded = moreExpanded,
                        onDismissRequest = { moreExpanded = false },
                        actions = buildList {
                            if (showViewToggle && itemCount > 0) {
                                add(
                                    MenuAction(
                                        label = stringResource(Res.string.common_select_all_cd),
                                        icon = Icons.Filled.SelectAll,
                                        onClick = onSelectAll
                                    )
                                )
                            }
                            if (onOpenDeviceTrash != null) {
                                add(
                                    MenuAction(
                                        label = stringResource(Res.string.common_device_trash),
                                        icon = Icons.Filled.DeleteOutline,
                                        onClick = onOpenDeviceTrash
                                    )
                                )
                            }
                            add(
                                MenuAction(
                                    label = stringResource(Res.string.common_refresh),
                                    icon = Icons.Filled.Refresh,
                                    onClick = onRefresh
                                )
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun DeviceCategoryPermissionBanner(
    category: DeviceFileCategory,
    missingPermission: AppPermission?,
    onPermissionGrantedOrReturned: () -> Unit
) {
    if (missingPermission == null) return
    val palette = LocalArzhivaPalette.current
    val permissionRequester = LocalPermissionRequester.current
    val systemScreens = LocalSystemScreens.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val categoryName = stringResource(deviceCategoryLabelRes(category))
    val hint = when {
        category == DeviceFileCategory.FOLDERS && missingPermission.isSpecialAccess ->
            stringResource(Res.string.files_perm_downloads_all)
        missingPermission.isSpecialAccess ->
            stringResource(Res.string.device_cat_grant_all_files_hint)
        else ->
            stringResource(Res.string.device_cat_grant_media_hint, categoryName)
    }

    var awaitedReturn by remember(missingPermission) { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner, awaitedReturn) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && awaitedReturn) {
                awaitedReturn = false
                onPermissionGrantedOrReturned()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.ELEVATED,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.LockOpen,
                contentDescription = null,
                tint = palette.vaultAmber,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkPrimary,
                modifier = Modifier.weight(1f)
            )
            ArzhivaPrimaryButton(
                text = stringResource(Res.string.device_cat_allow),
                onClick = {
                    if (missingPermission.isSpecialAccess) {
                        awaitedReturn = true
                        systemScreens.openAllFilesAccess()
                    } else {
                        permissionRequester.request(listOf(missingPermission)) {
                            onPermissionGrantedOrReturned()
                        }
                    }
                }
            )
        }
    }
}

@Composable
internal fun DeviceMediaCategoryGrid(
    entries: List<StorageEntry>,
    selectedPaths: Set<String>,
    selectionMode: Boolean,
    isVideoCategory: Boolean,
    bottomPadding: Dp,
    onOpenEntry: (StorageEntry) -> Unit,
    onToggleSelect: (StorageEntry) -> Unit,
    sortKey: Any? = null,
    remotePreviewPaths: Map<String, String> = emptyMap(),
    onRequestThumbnail: (StorageEntry) -> Unit = {}
) {
    val gridState = rememberLazyGridState()
    LaunchedEffect(sortKey) {
        gridState.scrollToItem(0)
    }
    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(minSize = 108.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = bottomPadding + 108.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(
            items = entries,
            key = { index, entry ->
                val base = entry.remoteObjectId?.takeIf { it.isNotBlank() } ?: entry.entryId
                "$base::$index"
            }
        ) { _, entry ->
            DeviceCategoryMediaTile(
                entry = entry,
                cachedPreviewPath = remotePreviewPaths[entry.entryId],
                selected = entry.path in selectedPaths,
                selectionMode = selectionMode,
                isVideo = isVideoCategory,
                onRequestThumbnail = { onRequestThumbnail(entry) },
                onClick = {
                    if (selectionMode) onToggleSelect(entry) else onOpenEntry(entry)
                },
                onLongClick = { onToggleSelect(entry) },
                onToggleCheck = { onToggleSelect(entry) }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DeviceCategoryMediaTile(
    entry: StorageEntry,
    cachedPreviewPath: String? = null,
    selected: Boolean,
    selectionMode: Boolean,
    isVideo: Boolean,
    onRequestThumbnail: () -> Unit = {},
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleCheck: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val effectivePath = entry.localPath?.takeIf { it.isNotBlank() } ?: cachedPreviewPath
    LaunchedEffect(entry.entryId, effectivePath) {
        if (effectivePath == null) onRequestThumbnail()
    }
    var thumbFailed by remember(entry.entryId, entry.modifiedAt, effectivePath) { mutableStateOf(false) }
    val borderColor = if (selected) palette.accentPrimary else palette.borderHairline
    val parentFolderName = remember(entry.parentPath) {
        File(entry.parentPath).name.ifBlank { "" }
    }

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surfaceOverlay)
            .border(if (selected) 2.5.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        if (!thumbFailed && effectivePath != null) {
            AsyncImage(
                model = LocalEntryThumbnailModel(
                    path = effectivePath,
                    name = entry.name,
                    mimeType = entry.mimeType,
                    modifiedAt = entry.modifiedAt
                ),
                contentDescription = entry.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onError = { thumbFailed = true }
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isVideo) Icons.Filled.Movie else Icons.Outlined.Image,
                    contentDescription = entry.name,
                    tint = palette.inkSecondary,
                    modifier = Modifier.size(32.dp)
                )
            }
        }

        if (isVideo) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.56f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (entry.locations.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(palette.statusSuccess.copy(alpha = 0.9f))
                    .padding(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudUpload,
                    contentDescription = stringResource(Res.string.common_backed_up),
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
            }
        }

        // Always-reachable check pill in the corner so users don't have to discover long-press.
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .clip(RoundedCornerShape(bottomStart = 12.dp))
                .clickable(onClick = onToggleCheck)
                .padding(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) palette.accentPrimary
                        else Color.Black.copy(alpha = if (selectionMode) 0.5f else 0.35f)
                    )
                    .border(
                        width = 1.5.dp,
                        color = if (selected) palette.accentPrimary else Color.White.copy(alpha = 0.85f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = stringResource(Res.string.common_selected),
                        tint = Color.Black,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                    )
                )
                .padding(horizontal = 7.dp, vertical = 5.dp)
        ) {
            Text(
                text = entry.name,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun DeviceCategoryEmptyState(
    category: DeviceFileCategory,
    onRefresh: () -> Unit,
    onSwitchToFolders: () -> Unit
) {
    val categoryLabel = stringResource(deviceCategoryLabelRes(category))
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ArzhivaEmptyState(
                icon = deviceCategoryIcon(category),
                title = stringResource(Res.string.files_cat_empty_title, categoryLabel),
                description = stringResource(Res.string.files_cat_empty_desc),
                actionLabel = stringResource(Res.string.common_browse_folders),
                onAction = onSwitchToFolders
            )
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_refresh),
                icon = Icons.Filled.Refresh,
                onClick = onRefresh
            )
        }
    }
}

internal fun deviceCategoryIcon(category: DeviceFileCategory): ImageVector = when (category) {
    DeviceFileCategory.FOLDERS -> Icons.Outlined.Folder
    DeviceFileCategory.PHOTOS -> Icons.Outlined.PhotoLibrary
    DeviceFileCategory.VIDEOS -> Icons.Filled.Movie
    DeviceFileCategory.PDFS -> Icons.Filled.PictureAsPdf
    DeviceFileCategory.DOCUMENTS -> Icons.Outlined.Description
    DeviceFileCategory.AUDIO -> Icons.Outlined.AudioFile
    DeviceFileCategory.ARCHIVES -> Icons.Outlined.Archive
}

internal fun deviceCategoryLabelRes(category: DeviceFileCategory): StringResource = when (category) {
    DeviceFileCategory.FOLDERS -> Res.string.device_cat_folders
    DeviceFileCategory.PHOTOS -> Res.string.device_cat_photos
    DeviceFileCategory.VIDEOS -> Res.string.device_cat_videos
    DeviceFileCategory.PDFS -> Res.string.device_cat_pdfs
    DeviceFileCategory.DOCUMENTS -> Res.string.device_cat_docs
    DeviceFileCategory.AUDIO -> Res.string.device_cat_audio
    DeviceFileCategory.ARCHIVES -> Res.string.device_cat_archives
}
