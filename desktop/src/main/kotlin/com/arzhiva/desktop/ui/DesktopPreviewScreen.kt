package com.arzhiva.desktop.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.ArrowBack
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.InsertDriveFile
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.KeyboardArrowLeft
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.KeyboardArrowRight
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.OpenInNew
import com.arzhiva.presentation.designsystem.icons.filled.Archive
import com.arzhiva.presentation.designsystem.icons.filled.Audiotrack
import com.arzhiva.presentation.designsystem.icons.filled.BrokenImage
import com.arzhiva.presentation.designsystem.icons.filled.CleaningServices
import com.arzhiva.presentation.designsystem.icons.filled.DeleteOutline
import com.arzhiva.presentation.designsystem.icons.filled.Download
import com.arzhiva.presentation.designsystem.icons.filled.DriveFileRenameOutline
import com.arzhiva.presentation.designsystem.icons.filled.Folder
import com.arzhiva.presentation.designsystem.icons.filled.FolderOpen
import com.arzhiva.presentation.designsystem.icons.filled.Info
import com.arzhiva.presentation.designsystem.icons.filled.MoreVert
import com.arzhiva.presentation.designsystem.icons.filled.Movie
import com.arzhiva.presentation.designsystem.icons.filled.PictureAsPdf
import com.arzhiva.presentation.designsystem.icons.filled.PlayArrow
import com.arzhiva.presentation.designsystem.icons.filled.Star
import com.arzhiva.presentation.designsystem.icons.filled.StarOutline
import com.arzhiva.presentation.designsystem.icons.filled.Upload
import com.arzhiva.presentation.designsystem.icons.filled.VisibilityOff
import com.arzhiva.presentation.designsystem.icons.outlined.Description
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import com.arzhiva.core.crypto.CryptoKeys
import com.arzhiva.core.crypto.StreamCrypto
import com.arzhiva.core.crypto.WrappedKeyRepository
import com.arzhiva.core.files.MimeTypes
import com.arzhiva.core.media.PartedMediaByteSource
import com.arzhiva.core.media.TelegramMediaByteSource
import com.arzhiva.core.telegram.TelegramClient
import com.arzhiva.desktop.media.ExternalMediaPlayer
import com.arzhiva.desktop.media.MediaStreamServer
import com.arzhiva.desktop.media.player.DesktopMediaPlayer
import com.arzhiva.desktop.media.player.LocalPlayerKeys
import com.arzhiva.desktop.media.player.PlayerKeys
import com.arzhiva.desktop.media.player.VlcPlayback
import com.arzhiva.desktop.resources.Res as DesktopRes
import com.arzhiva.desktop.resources.preview_open_externally
import com.arzhiva.desktop.resources.preview_open_failed
import com.arzhiva.desktop.resources.preview_stream
import com.arzhiva.domain.model.DriveFile
import com.arzhiva.domain.model.FileCategory
import com.arzhiva.presentation.common.Formatters
import com.arzhiva.presentation.common.LinkedText
import com.arzhiva.presentation.common.MarkdownText
import com.arzhiva.presentation.common.load
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.ArzhivaBadgeChip
import com.arzhiva.presentation.designsystem.ArzhivaGlassIconButton
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaPrimaryButton
import com.arzhiva.presentation.designsystem.ArzhivaProgressTrack
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.designsystem.arzhivaBackdropBlur
import com.arzhiva.presentation.components.dialog.ConfirmDialog
import com.arzhiva.presentation.components.dialog.DeleteChoiceDialog
import com.arzhiva.presentation.components.menu.ActionMenu
import com.arzhiva.presentation.components.menu.MenuAction
import com.arzhiva.presentation.components.status.EmptyState
import com.arzhiva.presentation.components.status.ErrorState
import com.arzhiva.presentation.components.file.FileInfoSheet
import com.arzhiva.presentation.components.status.LoadingState
import com.arzhiva.presentation.components.dialog.RenameDialog
import com.arzhiva.presentation.platform.system.LocalFileRevealer
import com.arzhiva.presentation.platform.system.LocalUrlOpener
import com.arzhiva.presentation.preview.DataTableViewer
import com.arzhiva.presentation.preview.PlatformPdfRenderer
import com.arzhiva.presentation.preview.PreviewContent
import com.arzhiva.presentation.preview.PreviewViewModel
import com.arzhiva.presentation.preview.RichDocumentViewer
import com.arzhiva.resources.Res
import com.arzhiva.resources.common_actions
import com.arzhiva.resources.common_back
import com.arzhiva.resources.common_download
import com.arzhiva.resources.common_free_space
import com.arzhiva.resources.common_move_trash
import com.arzhiva.resources.common_rename
import com.arzhiva.resources.common_rename_file
import com.arzhiva.resources.common_upload
import com.arzhiva.resources.files_hide
import com.arzhiva.resources.files_show_in_file_manager
import com.arzhiva.resources.files_unhide
import com.arzhiva.resources.preview_add_favorites
import com.arzhiva.resources.preview_archive
import com.arzhiva.resources.preview_confirm_trash_file_message
import com.arzhiva.resources.preview_download_view
import com.arzhiva.resources.preview_file_info
import com.arzhiva.resources.preview_image_undecodable
import com.arzhiva.resources.preview_move_to_trash
import com.arzhiva.resources.preview_next
import com.arzhiva.resources.preview_no_player_app
import com.arzhiva.resources.preview_no_preview
import com.arzhiva.resources.preview_play_in_another_app
import com.arzhiva.resources.preview_preparing
import com.arzhiva.resources.preview_previous
import com.arzhiva.resources.preview_progress_bytes
import com.arzhiva.resources.preview_remove_favorites
import com.arzhiva.resources.preview_requires_download
import com.arzhiva.resources.preview_stream_failed
import com.arzhiva.resources.preview_truncated_download_view
import com.arzhiva.resources.preview_unarchive
import java.awt.Desktop
import java.io.File
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.ZoomableContentLocation
import me.saket.telephoto.zoomable.rememberZoomableState
import me.saket.telephoto.zoomable.zoomable
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * Media never plays in the window; anything the shared resolver cannot render inline opens in the
 * system viewer.
 */
@Composable
fun DesktopPreviewScreen(
    onBack: () -> Unit,
    viewModel: PreviewViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(state.closed) { if (state.closed) onBack() }

    var index by remember(state.ready) { mutableStateOf(state.initialIndex) }
    val pagedFile = state.files.getOrNull(
        index.coerceIn(0, (state.files.size - 1).coerceAtLeast(0))
    )
    val liveFile by remember(pagedFile?.id) {
        pagedFile?.let { viewModel.observeFile(it.id) } ?: flowOf(null)
    }.collectAsState(initial = pagedFile)
    val file = liveFile?.takeIf { it.id == pagedFile?.id } ?: pagedFile
    val infoTarget by viewModel.infoTarget.collectAsState()
    var showOverflow by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<DriveFile?>(null) }
    var trashTarget by remember { mutableStateOf<DriveFile?>(null) }
    var playerChromeVisible by remember { mutableStateOf(true) }
    val playerKeys = remember { PlayerKeys() }
    LaunchedEffect(file?.id) { playerChromeVisible = true }

    val snackbarHostState = remember { SnackbarHostState() }
    val playScope = rememberCoroutineScope()
    val externalPlayer = koinInject<ExternalMediaPlayer>()
    val streamFailedMessage = stringResource(Res.string.preview_stream_failed)
    val noPlayerMessage = stringResource(Res.string.preview_no_player_app)
    val playInAnotherApp: (DriveFile) -> Unit = { target ->
        playScope.launch {
            val local = target.localPath?.takeIf { File(it).isFile }
            val message = when {
                local != null -> noPlayerMessage.takeUnless { openExternally(local) }
                else -> {
                    val url = viewModel.externalStreamUrl(target)
                    when {
                        url == null -> streamFailedMessage
                        !externalPlayer.play(url) -> noPlayerMessage
                        else -> null
                    }
                }
            }
            message?.let { snackbarHostState.showSnackbar(it) }
        }
    }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it.load()) }
    }

    val previewPalette = LocalArzhivaPalette.current
    val hasModalOpen = renameTarget != null || trashTarget != null || infoTarget != null
    Scaffold(
        containerColor = previewPalette.bgCanvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = Modifier.arzhivaBackdropBlur(active = hasModalOpen)
    ) { padding ->
        val focusRequester = remember { FocusRequester() }
        LaunchedEffect(state.ready) { if (state.ready) focusRequester.requestFocus() }
        @Composable
        fun PreviewTopBar() {
            ArzhivaGlassSurface(
                variant = ArzhivaGlassVariant.CHROME,
                shape = RoundedCornerShape(ArzhivaSpacing.RadiusSheet),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArzhivaGlassIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(Res.string.common_back),
                        onClick = onBack
                    )
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = file?.name.orEmpty(),
                            style = MaterialTheme.typography.titleMedium,
                            color = previewPalette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        file?.let { currentFile ->
                            ArzhivaBadgeChip(
                                text = buildString {
                                    append(Formatters.bytes(currentFile.sizeBytes))
                                    if (currentFile.partCount > 1) append(" · ${currentFile.partCount}×512M")
                                    if (currentFile.isEncrypted) append(" · AES-256")
                                },
                                tone = if (currentFile.isEncrypted) ArzhivaTone.AMBER else ArzhivaTone.NEUTRAL,
                                forceLtrText = true
                            )
                        }
                    }
                    file?.let { currentFile ->
                        ArzhivaGlassIconButton(
                            icon = Icons.Filled.Info,
                            contentDescription = stringResource(Res.string.preview_file_info),
                            onClick = { viewModel.showInfo(currentFile) }
                        )
                        Box {
                            ArzhivaGlassIconButton(
                                icon = Icons.Filled.MoreVert,
                                contentDescription = stringResource(Res.string.common_actions),
                                onClick = { showOverflow = true }
                            )
                            PreviewOverflowMenu(
                                expanded = showOverflow,
                                file = currentFile,
                                viewModel = viewModel,
                                onDismiss = { showOverflow = false },
                                onRename = { renameTarget = it },
                                onTrash = { trashTarget = it },
                                onPlayInAnotherApp = playInAnotherApp
                            )
                        }
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .focusRequester(focusRequester)
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    if (playerKeys.handler?.invoke(event) == true) return@onPreviewKeyEvent true
                    when (event.key) {
                        Key.DirectionLeft, Key.PageUp -> {
                            if (index > 0) index--
                            true
                        }

                        Key.DirectionRight, Key.PageDown -> {
                            if (index < state.files.lastIndex) index++
                            true
                        }

                        Key.Escape -> {
                            onBack()
                            true
                        }

                        else -> false
                    }
                }
        ) {
            when {
                !state.ready || file == null -> LoadingState()
                else -> AnimatedContent(
                    targetState = index to file,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        val forward = targetState.first >= initialState.first
                        val enter = slideInHorizontally { width ->
                            if (forward) width else -width
                        } + fadeIn()
                        val exit = slideOutHorizontally { width ->
                            if (forward) -width else width
                        } + fadeOut()
                        enter togetherWith exit
                    },
                    contentKey = { it.second.id }
                ) { (_, pageFile) ->
                    CompositionLocalProvider(LocalPlayerKeys provides playerKeys) {
                        PreviewPane(
                            viewModel = viewModel,
                            file = pageFile,
                            snackbarHostState = snackbarHostState,
                            onPlayerControlsVisibilityChange = { playerChromeVisible = it },
                            onImageClick = { playerChromeVisible = !playerChromeVisible }
                        )
                    }
                }
            }
            AnimatedVisibility(
                visible = playerChromeVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                PreviewTopBar()
            }
            if (state.files.size > 1 && playerChromeVisible) {
                PreviewPagerButton(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = stringResource(Res.string.preview_previous),
                    enabled = index > 0,
                    onClick = { index-- },
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 16.dp)
                )
                PreviewPagerButton(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = stringResource(Res.string.preview_next),
                    enabled = index < state.files.lastIndex,
                    onClick = { index++ },
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp)
                )
            }
        }
    }

    renameTarget?.let { target ->
        RenameDialog(
            title = stringResource(Res.string.common_rename_file),
            initialValue = target.name,
            confirmLabel = stringResource(Res.string.common_rename),
            onConfirm = {
                viewModel.rename(target, it)
                renameTarget = null
            },
            onDismiss = { renameTarget = null }
        )
    }
    trashTarget?.let { target ->
        if (target.hasRemoteCopy) {
            DeleteChoiceDialog(
                title = stringResource(Res.string.preview_move_to_trash),
                subtitle = target.name,
                onMoveToTrash = {
                    viewModel.moveToTrash(target)
                    trashTarget = null
                },
                onDeletePermanently = {
                    viewModel.deletePermanently(target)
                    trashTarget = null
                },
                onDismiss = { trashTarget = null }
            )
        } else {
            ConfirmDialog(
                title = "Delete ${target.name}?",
                message = "Permanently delete \"${target.name}\" from this device?",
                confirmLabel = "Delete",
                destructive = true,
                onConfirm = {
                    viewModel.deletePermanently(target)
                    trashTarget = null
                },
                onDismiss = { trashTarget = null }
            )
        }
    }
    infoTarget?.let { target ->
        FileInfoSheet(file = target, onDismiss = viewModel::dismissInfo)
    }
}

@Composable
private fun PreviewOverflowMenu(
    expanded: Boolean,
    file: DriveFile,
    viewModel: PreviewViewModel,
    onDismiss: () -> Unit,
    onRename: (DriveFile) -> Unit,
    onTrash: (DriveFile) -> Unit,
    onPlayInAnotherApp: (DriveFile) -> Unit
) {
    val fileRevealer = LocalFileRevealer.current
    val favLabel = if (file.isFavorite) {
        stringResource(Res.string.preview_remove_favorites)
    } else {
        stringResource(Res.string.preview_add_favorites)
    }
    val playOtherLabel = stringResource(Res.string.preview_play_in_another_app)
    val revealLabel = stringResource(Res.string.files_show_in_file_manager)
    val downloadLabel = stringResource(Res.string.common_download)
    val uploadLabel = stringResource(Res.string.common_upload)
    val freeSpaceLabel = stringResource(Res.string.common_free_space)
    val hiddenLabel = if (file.isHidden) {
        stringResource(Res.string.files_unhide)
    } else {
        stringResource(Res.string.files_hide)
    }
    val archiveLabel = if (file.isArchived) {
        stringResource(Res.string.preview_unarchive)
    } else {
        stringResource(Res.string.preview_archive)
    }
    val renameLabel = stringResource(Res.string.common_rename)
    val trashLabel = if (file.hasRemoteCopy) {
        stringResource(Res.string.common_move_trash)
    } else {
        "Delete"
    }
    val openExternallyLabel = stringResource(DesktopRes.string.preview_open_externally)
    val localPath = file.localPath
    val localExists = remember(localPath) { localPath != null && File(localPath).exists() }

    ActionMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        actions = buildList {
            if (localPath != null && localExists) {
                add(
                    MenuAction(
                        label = openExternallyLabel,
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                        onClick = { openExternally(localPath) }
                    )
                )
            }
            add(
                MenuAction(
                    label = favLabel,
                    icon = if (file.isFavorite) Icons.Filled.Star else Icons.Filled.StarOutline,
                    onClick = { viewModel.setFavorite(file, !file.isFavorite) }
                )
            )
            if (file.category == FileCategory.VIDEO || file.category == FileCategory.AUDIO) {
                add(
                    MenuAction(
                        label = playOtherLabel,
                        icon = Icons.Filled.PlayArrow,
                        onClick = { onPlayInAnotherApp(file) }
                    )
                )
            }
            if (fileRevealer != null && localPath != null && localExists) {
                add(
                    MenuAction(
                        label = revealLabel,
                        icon = Icons.Filled.FolderOpen,
                        onClick = { fileRevealer.reveal(localPath) }
                    )
                )
            }
            if (file.hasRemoteCopy && !file.hasLocalCopy) {
                add(
                    MenuAction(
                        label = downloadLabel,
                        icon = Icons.Filled.Download,
                        onClick = { viewModel.download(file) }
                    )
                )
            }
            if (!file.hasRemoteCopy) {
                add(
                    MenuAction(
                        label = uploadLabel,
                        icon = Icons.Filled.Upload,
                        emphasized = true,
                        onClick = { viewModel.upload(file) }
                    )
                )
            }
            if (file.hasRemoteCopy && file.hasLocalCopy) {
                add(
                    MenuAction(
                        label = freeSpaceLabel,
                        icon = Icons.Filled.CleaningServices,
                        onClick = { viewModel.freeUpSpace(file) }
                    )
                )
            }
            add(
                MenuAction(
                    label = hiddenLabel,
                    icon = Icons.Filled.VisibilityOff,
                    onClick = { viewModel.setHidden(file, !file.isHidden) }
                )
            )
            add(
                MenuAction(
                    label = archiveLabel,
                    icon = Icons.Filled.Archive,
                    onClick = { viewModel.setArchived(file, !file.isArchived) }
                )
            )
            add(
                MenuAction(
                    label = renameLabel,
                    icon = Icons.Filled.DriveFileRenameOutline,
                    onClick = { onRename(file) }
                )
            )
            add(
                MenuAction(
                    label = trashLabel,
                    icon = Icons.Filled.DeleteOutline,
                    destructive = true,
                    onClick = { onTrash(file) }
                )
            )
        }
    )
}

@Composable
private fun PreviewPagerButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ArzhivaGlassIconButton(
        icon = icon,
        contentDescription = contentDescription,
        enabled = enabled,
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
private fun PreviewPane(
    viewModel: PreviewViewModel,
    file: DriveFile,
    snackbarHostState: SnackbarHostState,
    onPlayerControlsVisibilityChange: (Boolean) -> Unit,
    onImageClick: () -> Unit
) {
    val content by viewModel.contentFor(file).collectAsState()
    val urlOpener = LocalUrlOpener.current
    val preferredAudioLanguage by viewModel.preferredAudioLanguage.collectAsState()
    val preferredSubtitleLanguage by viewModel.preferredSubtitleLanguage.collectAsState()

    val edgeToEdge = when (content) {
        is PreviewContent.Image,
        is PreviewContent.LocalMedia,
        is PreviewContent.StreamedMedia -> true

        else -> false
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = if (edgeToEdge) 0.dp else TOP_BAR_INSET)
    ) {
        when (val current = content) {
            is PreviewContent.Loading -> LoadingState()

            is PreviewContent.DownloadProgress -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                ArzhivaGlassSurface(
                    variant = ArzhivaGlassVariant.FROSTED,
                    shape = RoundedCornerShape(ArzhivaSpacing.RadiusSheet),
                    modifier = Modifier.widthIn(max = 440.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(Res.string.preview_preparing, file.name),
                            style = MaterialTheme.typography.titleMedium,
                            color = LocalArzhivaPalette.current.inkPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        ArzhivaProgressTrack(
                            progress = if (current.total > 0) {
                                (current.transferred.toFloat() / current.total).coerceIn(0f, 1f)
                            } else null,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = stringResource(
                                Res.string.preview_progress_bytes,
                                Formatters.bytes(current.transferred),
                                Formatters.bytes(current.total)
                            ),
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = LocalArzhivaPalette.current.inkSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            is PreviewContent.Image -> {
                var undecodable by remember(current.model) { mutableStateOf(false) }
                if (undecodable) {
                    EmptyState(
                        icon = Icons.Filled.BrokenImage,
                        title = stringResource(Res.string.preview_image_undecodable)
                    )
                } else {
                    DesktopZoomableImage(
                        model = current.model,
                        contentDescription = file.name,
                        onClick = onImageClick,
                        onError = { undecodable = true },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            is PreviewContent.LocalMedia -> if (VlcPlayback.available) {
                DesktopMediaPlayer(
                    mrl = current.path,
                    isAudio = current.isAudio,
                    preferredAudioLanguage = preferredAudioLanguage,
                    preferredSubtitleLanguage = preferredSubtitleLanguage,
                    onPreferredAudioLanguage = viewModel::setPreferredAudioLanguage,
                    onPreferredSubtitleLanguage = viewModel::setPreferredSubtitleLanguage,
                    onControlsVisibilityChange = onPlayerControlsVisibilityChange
                )
            } else {
                OpenExternallyState(
                    icon = if (current.isAudio) Icons.Filled.Audiotrack else Icons.Filled.Movie,
                    file = file,
                    path = current.path,
                    snackbarHostState = snackbarHostState
                )
            }

            is PreviewContent.Pdf -> DesktopPdfViewer(
                file = file,
                path = current.path,
                snackbarHostState = snackbarHostState
            )

            is PreviewContent.RichDocument -> RichDocumentViewer(
                document = current.document,
                onOpenUrl = { url -> urlOpener.open(url) },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(24.dp)
            )

            is PreviewContent.Table -> DataTableViewer(
                table = current.table,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(24.dp)
            )

            is PreviewContent.StreamedMedia -> if (VlcPlayback.available) {
                InlineStreamPlayer(
                    file = file,
                    content = current,
                    preferredAudioLanguage = preferredAudioLanguage,
                    preferredSubtitleLanguage = preferredSubtitleLanguage,
                    onPreferredAudioLanguage = viewModel::setPreferredAudioLanguage,
                    onPreferredSubtitleLanguage = viewModel::setPreferredSubtitleLanguage,
                    onControlsVisibilityChange = onPlayerControlsVisibilityChange
                )
            } else {
                StreamState(
                    file = file,
                    content = current,
                    onDownload = { viewModel.download(file) },
                    snackbarHostState = snackbarHostState
                )
            }

            is PreviewContent.PlainText -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp)
            ) {
                if (MimeTypes.isMarkdown(file.mimeType, file.name)) {
                    MarkdownText(
                        text = current.text,
                        onOpenUrl = { url -> urlOpener.open(url) }
                    )
                } else {
                    LinkedText(
                        text = current.text,
                        style = MaterialTheme.typography.bodySmall
                            .copy(fontFamily = FontFamily.Monospace)
                            .copy(color = MaterialTheme.colorScheme.onSurface),
                        linkColor = MaterialTheme.colorScheme.primary,
                        onOpenUrl = { url -> urlOpener.open(url) }
                    )
                }
                if (current.truncated) {
                    Text(
                        text = stringResource(Res.string.preview_truncated_download_view),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            is PreviewContent.Archive -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)
            ) {
                items(current.entries) { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (entry.isDirectory) {
                                Icons.Filled.Folder
                            } else {
                                Icons.AutoMirrored.Filled.InsertDriveFile
                            },
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!entry.isDirectory) {
                            Text(
                                text = Formatters.bytes(entry.sizeBytes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            is PreviewContent.RequiresDownload -> DownloadState(
                sizeBytes = current.sizeBytes,
                onDownload = { viewModel.download(file) }
            )

            is PreviewContent.Unsupported -> EmptyState(
                icon = Icons.Outlined.Description,
                title = stringResource(Res.string.preview_no_preview),
                description = stringResource(current.reasonRes),
                actionLabel = if (file.hasLocalCopy) stringResource(DesktopRes.string.preview_open_externally) else stringResource(Res.string.common_download),
                onAction = if (file.hasLocalCopy) {
                    { file.localPath?.let(::openExternally) }
                } else {
                    { viewModel.download(file) }
                }
            )

            is PreviewContent.Failed -> ErrorState(message = stringResource(current.messageRes))
        }
    }
}

private val TOP_BAR_INSET = 72.dp

@Composable
private fun DesktopPdfViewer(
    file: DriveFile,
    path: String,
    snackbarHostState: SnackbarHostState
) {
    val pdfRenderer = koinInject<PlatformPdfRenderer>()
    val pdfFile = remember(path) { File(path) }
    var pageCount by remember(path) { mutableIntStateOf(0) }
    var activePage by remember(path) { mutableIntStateOf(0) }
    var pageBytes by remember(path) { mutableStateOf<ByteArray?>(null) }
    var loadingPage by remember(path) { mutableStateOf(true) }

    LaunchedEffect(path) {
        pageCount = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            pdfRenderer.pageCount(pdfFile)
        }
        activePage = 0
    }

    LaunchedEffect(path, activePage, pageCount) {
        if (pageCount <= 0) {
            loadingPage = false
            return@LaunchedEffect
        }
        loadingPage = true
        pageBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            pdfRenderer.renderPagePng(pdfFile, activePage, widthPx = 1440)
        }
        loadingPage = false
    }

    if (!loadingPage && pageCount <= 0) {
        OpenExternallyState(
            icon = Icons.Filled.PictureAsPdf,
            file = file,
            path = path,
            snackbarHostState = snackbarHostState
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ArzhivaGlassSurface(
            variant = ArzhivaGlassVariant.ELEVATED,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ArzhivaBadgeChip(
                    text = if (pageCount > 0) "Page ${activePage + 1} / $pageCount" else "PDF",
                    tone = ArzhivaTone.TEAL
                )
                PreviewPagerButton(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Previous page",
                    enabled = activePage > 0,
                    onClick = { activePage = (activePage - 1).coerceAtLeast(0) }
                )
                PreviewPagerButton(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Next page",
                    enabled = activePage + 1 < pageCount,
                    onClick = { activePage = (activePage + 1).coerceAtMost((pageCount - 1).coerceAtLeast(0)) }
                )
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                ArzhivaSecondaryButton(
                    text = stringResource(DesktopRes.string.preview_open_externally),
                    icon = Icons.AutoMirrored.Filled.OpenInNew,
                    onClick = { openExternally(path) }
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            val renderedPage = pageBytes
            if (loadingPage || renderedPage == null) {
                LoadingState()
            } else {
                DesktopZoomableImage(
                    model = renderedPage,
                    contentDescription = "Page ${activePage + 1}",
                    onClick = {},
                    onError = {},
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun OpenExternallyState(
    icon: ImageVector,
    file: DriveFile,
    path: String,
    snackbarHostState: SnackbarHostState
) {
    var openFailed by remember(path) { mutableStateOf(false) }
    if (openFailed) {
        LaunchedEffect(path) {
            snackbarHostState.showSnackbar(getString(DesktopRes.string.preview_open_failed))
            openFailed = false
        }
    }
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = Formatters.bytes(file.sizeBytes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        ArzhivaPrimaryButton(
            text = stringResource(DesktopRes.string.preview_open_externally),
            onClick = { if (!openExternally(path)) openFailed = true }
        )
    }
}

@Composable
private fun InlineStreamPlayer(
    file: DriveFile,
    content: PreviewContent.StreamedMedia,
    preferredAudioLanguage: String,
    preferredSubtitleLanguage: String,
    onPreferredAudioLanguage: (String) -> Unit,
    onPreferredSubtitleLanguage: (String) -> Unit,
    onControlsVisibilityChange: (Boolean) -> Unit
) {
    val streamServer = koinInject<MediaStreamServer>()
    val telegramClient = koinInject<TelegramClient>()
    val streamCrypto = koinInject<StreamCrypto>()
    val wrappedKeyRepository = koinInject<WrappedKeyRepository>()
    val url = remember(file.id) {
        streamServer.serve(file.name, file.mimeType) {
            if (content.parts.isEmpty()) {
                TelegramMediaByteSource(telegramClient, content.remoteFileId)
            } else {
                PartedMediaByteSource(
                    telegramClient = telegramClient,
                    streamCrypto = streamCrypto,
                    parts = content.parts,
                    encrypted = content.encrypted,
                    contentKey = if (content.encrypted) {
                        wrappedKeyRepository.get(CryptoKeys.CONTENT)
                    } else {
                        null
                    }
                )
            }
        }
    }
    DesktopMediaPlayer(
        mrl = url,
        isAudio = content.isAudio,
        preferredAudioLanguage = preferredAudioLanguage,
        preferredSubtitleLanguage = preferredSubtitleLanguage,
        onPreferredAudioLanguage = onPreferredAudioLanguage,
        onPreferredSubtitleLanguage = onPreferredSubtitleLanguage,
        onControlsVisibilityChange = onControlsVisibilityChange
    )
}

@Composable
private fun StreamState(
    file: DriveFile,
    content: PreviewContent.StreamedMedia,
    onDownload: () -> Unit,
    snackbarHostState: SnackbarHostState
) {
    val streamServer = koinInject<MediaStreamServer>()
    val player = koinInject<ExternalMediaPlayer>()
    val telegramClient = koinInject<TelegramClient>()
    val streamCrypto = koinInject<StreamCrypto>()
    val wrappedKeyRepository = koinInject<WrappedKeyRepository>()

    var playFailed by remember(file.id) { mutableStateOf(false) }
    if (playFailed) {
        LaunchedEffect(file.id) {
            snackbarHostState.showSnackbar(getString(DesktopRes.string.preview_open_failed))
            playFailed = false
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = if (content.isAudio) Icons.Filled.Audiotrack else Icons.Filled.Movie,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = Formatters.bytes(file.sizeBytes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        ArzhivaPrimaryButton(
            text = stringResource(DesktopRes.string.preview_stream),
            onClick = {
                val url = streamServer.serve(file.name, file.mimeType) {
                    if (content.parts.isEmpty()) {
                        TelegramMediaByteSource(telegramClient, content.remoteFileId)
                    } else {
                        PartedMediaByteSource(
                            telegramClient = telegramClient,
                            streamCrypto = streamCrypto,
                            parts = content.parts,
                            encrypted = content.encrypted,
                            contentKey = if (content.encrypted) {
                                wrappedKeyRepository.get(CryptoKeys.CONTENT)
                            } else {
                                null
                            }
                        )
                    }
                }
                if (!player.play(url)) playFailed = true
            }
        )
        ArzhivaSecondaryButton(
            text = stringResource(Res.string.common_download),
            onClick = onDownload
        )
    }
}

@Composable
private fun DownloadState(sizeBytes: Long, onDownload: () -> Unit) {
    EmptyState(
        icon = Icons.Filled.Download,
        title = stringResource(Res.string.preview_download_view),
        description = stringResource(
            Res.string.preview_requires_download,
            Formatters.bytes(sizeBytes)
        ),
        actionLabel = stringResource(Res.string.common_download),
        onAction = onDownload
    )
}

private fun openExternally(path: String): Boolean = runCatching {
    val target = File(path)
    check(target.exists())
    Desktop.getDesktop().open(target)
}.isSuccess

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun DesktopZoomableImage(
    model: Any,
    contentDescription: String?,
    onClick: () -> Unit,
    onError: () -> Unit,
    modifier: Modifier = Modifier
) {
    var scale by remember(model) { mutableStateOf(1f) }
    var offset by remember(model) { mutableStateOf(Offset.Zero) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }

    fun clampOffset(raw: Offset, currentScale: Float): Offset {
        if (currentScale <= 1f || viewport.width == 0 || viewport.height == 0) return Offset.Zero
        val maxX = (viewport.width * (currentScale - 1f)) / 2f
        val maxY = (viewport.height * (currentScale - 1f)) / 2f
        return Offset(
            x = raw.x.coerceIn(-maxX, maxX),
            y = raw.y.coerceIn(-maxY, maxY)
        )
    }

    Box(
        modifier = modifier
            .onSizeChanged { viewport = it }
            .onPointerEvent(PointerEventType.Scroll) { event ->
                val deltaY = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                if (deltaY != 0f) {
                    val factor = if (deltaY < 0f) 1.15f else 1f / 1.15f
                    val nextScale = (scale * factor).coerceIn(1f, MAX_ZOOM)
                    scale = nextScale
                    offset = clampOffset(offset, nextScale)
                }
            }
            .pointerInput(model) {
                detectTapGestures(
                    onTap = { onClick() },
                    onDoubleTap = {
                        if (scale > 1.05f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                            offset = Offset.Zero
                        }
                    }
                )
            }
            .pointerInput(model) {
                detectDragGestures { change, dragAmount ->
                    if (scale > 1.01f) {
                        change.consume()
                        offset = clampOffset(offset + dragAmount, scale)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = model,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            alignment = Alignment.Center,
            onState = { state ->
                if (state is AsyncImagePainter.State.Error) onError()
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                }
        )
        if (scale > 1.05f) {
            ArzhivaSecondaryButton(
                text = "Fit (${(scale * 100).toInt()}%)",
                onClick = {
                    scale = 1f
                    offset = Offset.Zero
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 20.dp)
            )
        }
    }
}

private const val MAX_ZOOM = 6f
