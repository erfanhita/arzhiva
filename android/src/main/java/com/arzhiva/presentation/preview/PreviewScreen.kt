package com.arzhiva.presentation.preview

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.ArrowBack
import com.arzhiva.presentation.designsystem.icons.filled.Download
import com.arzhiva.presentation.designsystem.icons.filled.DriveFileRenameOutline
import com.arzhiva.presentation.designsystem.icons.filled.Edit
import com.arzhiva.presentation.designsystem.icons.filled.ExpandMore
import com.arzhiva.presentation.designsystem.icons.filled.FolderOpen
import com.arzhiva.presentation.designsystem.icons.filled.Info
import com.arzhiva.presentation.designsystem.icons.filled.MoreVert
import com.arzhiva.presentation.designsystem.icons.filled.Share
import com.arzhiva.presentation.designsystem.icons.filled.Star
import com.arzhiva.presentation.designsystem.icons.filled.StarOutline
import com.arzhiva.presentation.designsystem.icons.filled.Upload
import com.arzhiva.presentation.designsystem.icons.filled.VisibilityOff
import com.arzhiva.presentation.designsystem.icons.filled.Archive
import com.arzhiva.presentation.designsystem.icons.filled.CleaningServices
import com.arzhiva.presentation.designsystem.icons.filled.DeleteOutline
import com.arzhiva.presentation.designsystem.icons.filled.PlayArrow
import com.arzhiva.presentation.designsystem.icons.outlined.Description
import com.arzhiva.presentation.designsystem.icons.outlined.Folder
import com.arzhiva.presentation.designsystem.icons.outlined.FolderOpen
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.ArzhivaBadgeChip
import com.arzhiva.presentation.designsystem.ArzhivaGlassIconButton
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaProgressTrack
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.designsystem.arzhivaBackdropBlur
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.arzhiva.core.files.MimeTypes
import com.arzhiva.core.media.PipController
import com.arzhiva.core.media.StreamingService
import com.arzhiva.core.media.TelegramDataSourceFactory
import com.arzhiva.domain.model.DriveFile
import com.arzhiva.domain.model.FileCategory
import com.arzhiva.domain.model.LinkMetadata
import com.arzhiva.presentation.common.CollectSnackbarMessages
import com.arzhiva.presentation.common.Formatters
import com.arzhiva.presentation.common.LinkedText
import com.arzhiva.presentation.common.MarkdownText
import com.arzhiva.presentation.common.add
import com.arzhiva.presentation.common.normalizeUrl
import com.arzhiva.presentation.common.scaledBy
import com.arzhiva.presentation.common.soleUrlOf
import com.arzhiva.presentation.components.dialog.ConfirmDialog
import com.arzhiva.presentation.components.dialog.DeleteChoiceDialog
import com.arzhiva.presentation.components.menu.ActionMenu
import com.arzhiva.presentation.components.menu.MenuAction
import com.arzhiva.presentation.components.status.EmptyState
import com.arzhiva.presentation.components.status.ErrorState
import com.arzhiva.presentation.components.file.FileInfoSheet
import com.arzhiva.presentation.components.pointer.FocusRingHost
import com.arzhiva.presentation.components.status.LoadingState
import com.arzhiva.presentation.components.dialog.RenameDialog
import com.arzhiva.presentation.components.file.iconFor
import com.arzhiva.presentation.platform.rememberIsTv
import com.arzhiva.resources.Res
import com.arzhiva.resources.common_actions
import com.arzhiva.resources.common_back
import com.arzhiva.resources.common_collapse
import com.arzhiva.resources.common_download
import com.arzhiva.resources.common_expand
import com.arzhiva.resources.common_free_space
import com.arzhiva.resources.common_move_trash
import com.arzhiva.resources.common_rename
import com.arzhiva.resources.common_rename_file
import com.arzhiva.resources.common_upload
import com.arzhiva.resources.file_count
import com.arzhiva.resources.files_hide
import com.arzhiva.resources.files_unhide
import com.arzhiva.resources.folder_count
import com.arzhiva.resources.item_count
import com.arzhiva.resources.note_edit_action
import com.arzhiva.resources.preview_add_favorites
import com.arzhiva.resources.preview_archive
import com.arzhiva.resources.preview_no_copy_available
import com.arzhiva.resources.preview_archive_format_title
import com.arzhiva.resources.preview_archive_packed_summary
import com.arzhiva.resources.preview_archive_packed_summary_saved
import com.arzhiva.resources.preview_chevron
import com.arzhiva.resources.preview_confirm_trash_file_message
import com.arzhiva.resources.preview_download_view
import com.arzhiva.resources.preview_extraction_supported_yet_download
import com.arzhiva.resources.preview_file_info
import com.arzhiva.resources.preview_move_to_trash
import com.arzhiva.resources.preview_no_player_app
import com.arzhiva.resources.preview_no_preview
import com.arzhiva.resources.preview_play_in_another_app
import com.arzhiva.resources.preview_preparing
import com.arzhiva.resources.preview_progress_bytes
import com.arzhiva.resources.preview_remove_favorites
import com.arzhiva.resources.preview_requires_download
import com.arzhiva.resources.preview_share_chooser_title
import com.arzhiva.resources.preview_share_copy
import com.arzhiva.resources.preview_stream_failed
import com.arzhiva.resources.preview_truncated_download_view
import com.arzhiva.resources.preview_unarchive
import java.io.File
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import com.arzhiva.presentation.preview.archive.ArchiveNode
import com.arzhiva.presentation.preview.archive.ArchiveRowState
import com.arzhiva.presentation.preview.player.MediaPlayer
import com.arzhiva.presentation.preview.pdf.PdfPreview
import com.arzhiva.presentation.preview.player.PlayFailure
import com.arzhiva.presentation.preview.player.PlayerSession
import com.arzhiva.presentation.preview.link.SavedLink
import com.arzhiva.resources.common_delete
import com.arzhiva.resources.common_delete_item_title

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreviewScreen(
    onBack: () -> Unit,
    onEditNote: (String, String) -> Unit,
    viewModel: PreviewViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val infoTarget by viewModel.infoTarget.collectAsStateWithLifecycle()
    val backgroundPlayback by viewModel.backgroundPlayback.collectAsStateWithLifecycle()
    val preferredAudioLanguage by viewModel.preferredAudioLanguage.collectAsStateWithLifecycle()
    val preferredSubtitleLanguage by
    viewModel.preferredSubtitleLanguage.collectAsStateWithLifecycle()
    val storedTextScale by viewModel.textScale.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val playScope = rememberCoroutineScope()
    val noPlayerMessage = stringResource(Res.string.preview_no_player_app)
    val streamFailedMessage = stringResource(Res.string.preview_stream_failed)
    val shareChooserTitle = stringResource(Res.string.preview_share_chooser_title)
    val dataSourceFactory = koinInject<TelegramDataSourceFactory>()

    var renameTarget by remember { mutableStateOf<DriveFile?>(null) }
    var deleteTarget by remember { mutableStateOf<DriveFile?>(null) }
    var showOverflow by remember { mutableStateOf(false) }

    val deleteConsentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) viewModel.retryLocalCopyRemoval()
    }

    CollectSnackbarMessages(viewModel.messages, snackbarHostState)
    LaunchedEffect(Unit) {
        viewModel.deleteConsentRequests.collect { request ->
            deleteConsentLauncher.launch(IntentSenderRequest.Builder(request).build())
        }
    }
    LaunchedEffect(state.closed) {
        if (state.closed) onBack()
    }

    if (!state.ready) {
        LoadingState()
        return
    }
    if (state.files.isEmpty()) {
        onBack()
        return
    }

    val pagerState = rememberPagerState(
        initialPage = state.initialIndex.coerceAtMost(state.files.lastIndex),
        pageCount = { state.files.size }
    )
    val pagedFile = state.files[pagerState.currentPage.coerceAtMost(state.files.lastIndex)]
    // The pager holds a snapshot, so the open row is read live and edits made elsewhere show at
    // once.
    val liveFile by remember(pagedFile.id) { viewModel.observeFile(pagedFile.id) }
        .collectAsStateWithLifecycle(initialValue = pagedFile)
    val currentFile = liveFile ?: pagedFile

    val immersive = currentFile.category == FileCategory.IMAGE ||
            currentFile.category == FileCategory.VIDEO
    var chromeVisible by remember { mutableStateOf(true) }
    val playerSession = remember { PlayerSession() }
    val inPipMode by koinInject<PipController>().inPipMode.collectAsStateWithLifecycle()
    val chromeShown = (chromeVisible || !immersive) && !inPipMode

    val view = LocalView.current
    val activity = LocalActivity.current

    LaunchedEffect(chromeShown, activity) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowInsetsControllerCompat(window, view)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (chromeShown) controller.show(WindowInsetsCompat.Type.systemBars())
        else controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    DisposableEffect(activity) {
        onDispose {
            val window = activity?.window ?: return@onDispose
            WindowInsetsControllerCompat(window, view)
                .show(WindowInsetsCompat.Type.systemBars())
            if (activity.requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            if (window.attributes.screenBrightness >= 0f) {
                window.attributes = window.attributes.apply {
                    screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
            }
        }
    }

    val tv = rememberIsTv()
    val stageFocus = remember { FocusRequester() }
    val backFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val pageScope = rememberCoroutineScope()
    var stageFocused by remember { mutableStateOf(false) }
    var focusTopBarOnShow by remember { mutableStateOf(false) }
    LaunchedEffect(tv) {
        if (tv) runCatching { stageFocus.requestFocus() }
    }
    LaunchedEffect(chromeShown, focusTopBarOnShow) {
        if (!chromeShown || !focusTopBarOnShow) return@LaunchedEffect
        focusTopBarOnShow = false
        withFrameNanos { }
        runCatching { backFocus.requestFocus() }
    }

    val previewPalette = LocalArzhivaPalette.current
    val hasModalOpen = renameTarget != null || deleteTarget != null || infoTarget != null
    val safeTop = WindowInsets.statusBars.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    )
    Scaffold(
        containerColor = previewPalette.bgCanvas,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = Modifier.arzhivaBackdropBlur(active = hasModalOpen)
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .fillMaxSize()
                    .background(previewPalette.bgCanvas)
                    .focusRequester(stageFocus)
                    .onFocusChanged { stageFocused = it.isFocused }
                    .onKeyEvent { event ->
                        if (!stageFocused || event.type != KeyEventType.KeyDown) {
                            return@onKeyEvent false
                        }
                        val keyCode = event.nativeKeyEvent.keyCode
                        val target = when (keyCode) {
                            KeyEvent.KEYCODE_DPAD_LEFT -> pagerState.currentPage - 1
                            KeyEvent.KEYCODE_DPAD_RIGHT -> pagerState.currentPage + 1
                            else -> null
                        }
                        when {
                            target != null -> {
                                if (target in state.files.indices) {
                                    pageScope.launch { pagerState.animateScrollToPage(target) }
                                }
                                true
                            }

                            keyCode == KeyEvent.KEYCODE_DPAD_UP -> {
                                chromeVisible = true
                                focusTopBarOnShow = true
                                true
                            }

                            RemoteKeys.isSelect(keyCode) -> {
                                chromeVisible = !chromeVisible
                                true
                            }

                            else -> false
                        }
                    }
                    .focusable(),
                key = { state.files[it].id }
            ) { page ->
                val file = state.files[page]
                val content by viewModel.contentFor(file).collectAsStateWithLifecycle()
                PreviewPage(
                    loadLinkMetadata = { url -> viewModel.linkPreview(url) },
                    storedTextScale = storedTextScale,
                    onTextScaleChange = viewModel::setTextScale,
                    file = file,
                    content = content,
                    isActivePage = pagerState.currentPage == page,
                    dataSourceFactory = dataSourceFactory,
                    onDownload = { viewModel.download(file) },
                    chromeVisible = chromeVisible,
                    holdControlsVisible = showOverflow || infoTarget != null || renameTarget != null || deleteTarget != null,
                    allowBackgroundPlayback = backgroundPlayback,
                    preferredAudioLanguage = preferredAudioLanguage,
                    preferredSubtitleLanguage = preferredSubtitleLanguage,
                    onPreferredAudioLanguage = viewModel::setPreferredAudioLanguage,
                    onPreferredSubtitleLanguage = viewModel::setPreferredSubtitleLanguage,
                    onToggleChrome = { chromeVisible = !chromeVisible },
                    onChromeRequested = { visible -> chromeVisible = visible },
                    onRetry = { viewModel.retry(file) },
                    playerSession = playerSession
                )
            }

            AnimatedVisibility(
                visible = chromeShown,
                enter = slideInVertically { height -> -height } + fadeIn(),
                exit = slideOutVertically { height -> -height } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .onPreviewKeyEvent { event ->
                        val down = event.type == KeyEventType.KeyDown &&
                                event.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                        if (!down || focusManager.moveFocus(FocusDirection.Down)) {
                            return@onPreviewKeyEvent down
                        }
                        runCatching { stageFocus.requestFocus() }
                        true
                    }
            ) {
                ArzhivaGlassSurface(
                    variant = ArzhivaGlassVariant.CHROME,
                    shape = RoundedCornerShape(ArzhivaSpacing.RadiusSheet),
                    shadowElevation = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(safeTop)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ArzhivaGlassIconButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(Res.string.common_back),
                            onClick = onBack,
                            modifier = Modifier.focusRequester(backFocus)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                currentFile.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleMedium,
                                color = previewPalette.inkPrimary
                            )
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
                        if (MimeTypes.isText(currentFile.mimeType, currentFile.name) &&
                            !currentFile.id.startsWith("local:")
                        ) {
                            ArzhivaGlassIconButton(
                                icon = Icons.Filled.Edit,
                                contentDescription = stringResource(Res.string.note_edit_action),
                                onClick = {
                                    onEditNote(
                                        currentFile.id,
                                        currentFile.name.substringBeforeLast('.')
                                    )
                                }
                            )
                        }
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
                            val favLabel = if (currentFile.isFavorite) {
                                stringResource(Res.string.preview_remove_favorites)
                            } else {
                                stringResource(Res.string.preview_add_favorites)
                            }
                            val playOtherLabel = stringResource(Res.string.preview_play_in_another_app)
                            val shareLabel = stringResource(Res.string.preview_share_copy)
                            val downloadLabel = stringResource(Res.string.common_download)
                            val uploadLabel = stringResource(Res.string.common_upload)
                            val freeSpaceLabel = stringResource(Res.string.common_free_space)
                            val hiddenLabel = if (currentFile.isHidden) {
                                stringResource(Res.string.files_unhide)
                            } else {
                                stringResource(Res.string.files_hide)
                            }
                            val archiveLabel = if (currentFile.isArchived) {
                                stringResource(Res.string.preview_unarchive)
                            } else {
                                stringResource(Res.string.preview_archive)
                            }
                            val renameLabel = stringResource(Res.string.common_rename)
                            val trashLabel = if (currentFile.hasRemoteCopy) {
                                stringResource(Res.string.common_move_trash)
                            } else {
                                stringResource(Res.string.common_delete)
                            }
                            ActionMenu(
                                expanded = showOverflow,
                                onDismissRequest = { showOverflow = false },
                                actions = buildList {
                                    add(
                                        MenuAction(
                                            label = favLabel,
                                            icon = if (currentFile.isFavorite) Icons.Filled.Star else Icons.Filled.StarOutline,
                                            onClick = { viewModel.setFavorite(currentFile, !currentFile.isFavorite) }
                                        )
                                    )
                                    if (currentFile.category == FileCategory.VIDEO ||
                                        currentFile.category == FileCategory.AUDIO
                                    ) {
                                        add(
                                            MenuAction(
                                                label = playOtherLabel,
                                                icon = Icons.Filled.PlayArrow,
                                                onClick = {
                                                    val target = currentFile
                                                    playScope.launch {
                                                        val failure = playInAnotherApp(context, target, viewModel)
                                                        when (failure) {
                                                            PlayFailure.NO_APP -> noPlayerMessage
                                                            PlayFailure.NO_STREAM -> streamFailedMessage
                                                            null -> null
                                                        }?.let { message ->
                                                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                                                        }
                                                    }
                                                }
                                            )
                                        )
                                    }
                                    if (currentFile.hasLocalCopy) {
                                        add(
                                            MenuAction(
                                                label = shareLabel,
                                                icon = Icons.Filled.Share,
                                                onClick = { shareFile(context, currentFile, shareChooserTitle) }
                                            )
                                        )
                                    }
                                    if (currentFile.hasRemoteCopy && !currentFile.hasLocalCopy) {
                                        add(
                                            MenuAction(
                                                label = downloadLabel,
                                                icon = Icons.Filled.Download,
                                                onClick = { viewModel.download(currentFile) }
                                            )
                                        )
                                    }
                                    if (!currentFile.hasRemoteCopy) {
                                        add(
                                            MenuAction(
                                                label = uploadLabel,
                                                icon = Icons.Filled.Upload,
                                                emphasized = true,
                                                onClick = { viewModel.upload(currentFile) }
                                            )
                                        )
                                    }
                                    if (currentFile.hasRemoteCopy && currentFile.hasLocalCopy) {
                                        add(
                                            MenuAction(
                                                label = freeSpaceLabel,
                                                icon = Icons.Filled.CleaningServices,
                                                onClick = { viewModel.freeUpSpace(currentFile) }
                                            )
                                        )
                                    }
                                    add(
                                        MenuAction(
                                            label = hiddenLabel,
                                            icon = Icons.Filled.VisibilityOff,
                                            onClick = { viewModel.setHidden(currentFile, !currentFile.isHidden) }
                                        )
                                    )
                                    add(
                                        MenuAction(
                                            label = archiveLabel,
                                            icon = Icons.Filled.Archive,
                                            onClick = { viewModel.setArchived(currentFile, !currentFile.isArchived) }
                                        )
                                    )
                                    add(
                                        MenuAction(
                                            label = renameLabel,
                                            icon = Icons.Filled.DriveFileRenameOutline,
                                            onClick = { renameTarget = currentFile }
                                        )
                                    )
                                    add(
                                        MenuAction(
                                            label = trashLabel,
                                            icon = Icons.Filled.DeleteOutline,
                                            destructive = true,
                                            onClick = { deleteTarget = currentFile }
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { file ->
        RenameDialog(
            title = stringResource(Res.string.common_rename_file),
            initialValue = file.name,
            confirmLabel = stringResource(Res.string.common_rename),
            onConfirm = {
                viewModel.rename(file, it)
                renameTarget = null
            },
            onDismiss = { renameTarget = null }
        )
    }
    deleteTarget?.let { file ->
        if (file.hasRemoteCopy) {
            DeleteChoiceDialog(
                title = stringResource(Res.string.preview_move_to_trash),
                subtitle = file.name,
                onMoveToTrash = {
                    viewModel.moveToTrash(file)
                    deleteTarget = null
                },
                onDeletePermanently = {
                    viewModel.deletePermanently(file)
                    deleteTarget = null
                },
                onDismiss = { deleteTarget = null }
            )
        } else {
            ConfirmDialog(
                title = stringResource(Res.string.common_delete_item_title, file.name),
                message = "Permanently delete \"${file.name}\" from this device?",
                confirmLabel = stringResource(Res.string.common_delete),
                destructive = true,
                onConfirm = {
                    viewModel.deletePermanently(file)
                    deleteTarget = null
                },
                onDismiss = { deleteTarget = null }
            )
        }
    }
    infoTarget?.let { file ->
        FileInfoSheet(file = file, onDismiss = viewModel::dismissInfo)
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun PreviewPage(
    file: DriveFile,
    content: PreviewContent,
    isActivePage: Boolean,
    dataSourceFactory: TelegramDataSourceFactory,
    onDownload: () -> Unit,
    chromeVisible: Boolean,
    holdControlsVisible: Boolean = false,
    allowBackgroundPlayback: Boolean,
    preferredAudioLanguage: String,
    preferredSubtitleLanguage: String,
    onPreferredAudioLanguage: (String) -> Unit,
    onPreferredSubtitleLanguage: (String) -> Unit,
    onToggleChrome: () -> Unit,
    onChromeRequested: (Boolean) -> Unit,
    onRetry: () -> Unit = {},
    loadLinkMetadata: suspend (String) -> LinkMetadata?,
    playerSession: PlayerSession,
    storedTextScale: Float,
    onTextScaleChange: (Float) -> Unit
) {
    // One state for the screen's life: re-creating it on save would leave the gesture writing to a
    // state nothing renders.
    var textScale by remember { mutableFloatStateOf(storedTextScale) }
    LaunchedEffect(storedTextScale) {
        if (storedTextScale != textScale) textScale = storedTextScale
    }
    val pinchToScale = Modifier.pointerInput(file.id) {
        awaitEachGesture {
            do {
                val event = awaitPointerEvent()
                if (event.changes.count { it.pressed } >= 2) {
                    val zoom = event.calculateZoom()
                    if (zoom != 1f) {
                        textScale = (textScale * zoom).coerceIn(TEXT_SCALE_MIN, TEXT_SCALE_MAX)
                        event.changes.forEach { it.consume() }
                    }
                }
            } while (event.changes.any { it.pressed })
        }
    }
    // Written once the pinch settles, not on every frame of the gesture.
    LaunchedEffect(textScale) {
        if (textScale != storedTextScale) {
            delay(TEXT_SCALE_SAVE_DELAY_MS.milliseconds)
            onTextScaleChange(textScale)
        }
    }
    when (content) {
        is PreviewContent.Loading -> LoadingState()
        is PreviewContent.DownloadProgress -> Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(Res.string.preview_preparing, file.name),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 20.dp)
            )
            if (content.total > 0) {
                ArzhivaProgressTrack(
                    progress = (content.transferred.toFloat() / content.total).coerceIn(0f, 1f),
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                ArzhivaProgressTrack(
                    progress = null,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Text(
                text = stringResource(
                    Res.string.preview_progress_bytes,
                    Formatters.bytes(content.transferred),
                    Formatters.bytes(content.total)
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp)
            )
        }

        is PreviewContent.Image -> ZoomableImage(
            model = content.model,
            contentDescription = file.name,
            onTap = onToggleChrome
        )

        is PreviewContent.LocalMedia,
        is PreviewContent.StreamedMedia ->
            MediaPlayer(
                content = content,
                title = file.name,
                fileId = file.id,
                dataSourceFactory = dataSourceFactory,
                isActivePage = isActivePage,
                controlsVisible = chromeVisible,
                holdControlsVisible = holdControlsVisible,
                allowBackgroundPlayback = allowBackgroundPlayback,
                preferredAudioLanguage = preferredAudioLanguage,
                preferredSubtitleLanguage = preferredSubtitleLanguage,
                onPreferredAudioLanguage = onPreferredAudioLanguage,
                onPreferredSubtitleLanguage = onPreferredSubtitleLanguage,
                onControlsVisibilityChanged = onChromeRequested,
                onRetry = onRetry,
                session = playerSession
            )

        is PreviewContent.Pdf -> PdfPreview(path = content.path)
        is PreviewContent.RichDocument -> {
            val linkContext = LocalContext.current
            RichDocumentViewer(
                document = content.document,
                onOpenUrl = { url -> openUrl(linkContext, url) },
                textScale = textScale,
                contentPadding = previewContentPadding(),
                modifier = Modifier.then(pinchToScale)
            )
        }
        is PreviewContent.Table -> DataTableViewer(
            table = content.table,
            contentPadding = previewContentPadding()
        )
        is PreviewContent.PlainText -> if (soleUrlOf(content.text) != null) {
            val url = normalizeUrl(soleUrlOf(content.text).orEmpty())
            val linkContext = LocalContext.current
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .then(pinchToScale)
                    .padding(previewContentPadding())
            ) {
                SavedLink(
                    textScale = textScale,
                    url = url,
                    onOpen = { openUrl(linkContext, url) },
                    loadMetadata = loadLinkMetadata
                )
            }
        } else Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .then(pinchToScale)
                .padding(previewContentPadding())
        ) {
            val linkContext = LocalContext.current
            if (MimeTypes.isMarkdown(file.mimeType, file.name)) {
                MarkdownText(
                    text = content.text,
                    textScale = textScale,
                    onOpenUrl = { url -> openUrl(linkContext, url) }
                )
            } else {
                LinkedText(
                    text = content.text,
                    style = MaterialTheme.typography.bodySmall
                        .copy(fontFamily = FontFamily.Monospace)
                        .copy(color = MaterialTheme.colorScheme.onSurface)
                        .scaledBy(textScale),
                    linkColor = MaterialTheme.colorScheme.primary,
                    onOpenUrl = { url -> openUrl(linkContext, url) }
                )
            }
            if (content.truncated) {
                Text(
                    text = stringResource(Res.string.preview_truncated_download_view),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        is PreviewContent.Archive -> ArchiveList(content)
        is PreviewContent.RequiresDownload -> EmptyState(
            icon = Icons.Filled.Download,
            title = stringResource(Res.string.preview_download_view),
            description = stringResource(
                Res.string.preview_requires_download,
                Formatters.bytes(content.sizeBytes)
            ),
            actionLabel = stringResource(Res.string.common_download),
            onAction = onDownload
        )

        is PreviewContent.Unsupported -> EmptyState(
            icon = Icons.Outlined.Description,
            title = stringResource(Res.string.preview_no_preview),
            description = stringResource(content.reasonRes),
            actionLabel = if (file.hasLocalCopy) null else stringResource(Res.string.common_download),
            onAction = if (file.hasLocalCopy) null else onDownload
        )

        is PreviewContent.Failed -> ErrorState(
            message = stringResource(content.messageRes),
            onRetry = if (content.messageRes != Res.string.preview_no_copy_available) onRetry else null
        )
    }
}

/**
 * Previews draw edge to edge under the toolbar and system bars, so scrollable ones pad themselves.
 */
@Composable
private fun previewContentPadding(): PaddingValues =
    WindowInsets.systemBars
        .asPaddingValues()
        .add(horizontal = 16.dp, top = PreviewTopBarHeight + 8.dp, bottom = 16.dp)

@Composable
private fun ArchiveList(archive: PreviewContent.Archive) {
    val root = remember(archive) { buildArchiveTree(archive.entries) }
    var expanded by remember(archive) { mutableStateOf(emptySet<String>()) }
    val rows = remember(root, expanded) { flattenArchive(root, expanded) }
    val files = remember(archive) { archive.entries.filterNot { it.isDirectory } }
    val folderCount = remember(root) { countFolders(root) }
    val originalBytes = remember(files) { files.sumOf { it.sizeBytes } }
    val storedBytes = remember(files) { files.sumOf { it.compressedBytes } }
    val saved = remember(originalBytes, storedBytes) {
        if (originalBytes <= 0) 0 else (100 - storedBytes * 100 / originalBytes).toInt()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = previewContentPadding(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        item {
            val archivePalette = LocalArzhivaPalette.current
            ArzhivaGlassSurface(
                variant = ArzhivaGlassVariant.ELEVATED,
                shape = RoundedCornerShape(ArzhivaSpacing.RadiusSheet),
                accentBorder = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = stringResource(
                            Res.string.preview_archive_format_title,
                            archive.format
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = archivePalette.accentPrimary
                    )
                    Text(
                        text = buildString {
                            append(
                                pluralStringResource(
                                    Res.plurals.file_count,
                                    files.size,
                                    files.size
                                )
                            )
                            if (folderCount > 0) {
                                append(", ")
                                append(
                                    pluralStringResource(
                                        Res.plurals.folder_count,
                                        folderCount,
                                        folderCount
                                    )
                                )
                            }
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = archivePalette.inkPrimary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Text(
                        text = if (saved > 0) {
                            stringResource(
                                Res.string.preview_archive_packed_summary_saved,
                                Formatters.bytes(storedBytes),
                                Formatters.bytes(originalBytes),
                                saved
                            )
                        } else {
                            stringResource(
                                Res.string.preview_archive_packed_summary,
                                Formatters.bytes(storedBytes),
                                Formatters.bytes(originalBytes)
                            )
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = archivePalette.inkSecondary,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
        items(rows, key = { it.node.path }) { row ->
            ArchiveRow(
                row = row,
                onToggle = {
                    expanded = if (row.node.path in expanded) {
                        expanded - row.node.path
                    } else {
                        expanded + row.node.path
                    }
                },
                modifier = Modifier.animateItem(
                    fadeInSpec = tween(ROW_FADE_MS),
                    fadeOutSpec = tween(ROW_FADE_MS),
                    placementSpec = spring(
                        stiffness = Spring.StiffnessMediumLow,
                        visibilityThreshold = IntOffset.VisibilityThreshold
                    )
                )
            )
        }
        item {
            Text(
                text = stringResource(Res.string.preview_extraction_supported_yet_download),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp)
            )
        }
    }
}

@Composable
private fun ArchiveRow(
    row: ArchiveRowState,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val node = row.node
    val icon = if (node.isDirectory) {
        if (row.expanded) Icons.Outlined.FolderOpen else Icons.Outlined.Folder
    } else {
        iconFor(FileCategory.fromMimeType(MimeTypes.fromFileName(node.name)))
    }
    val chevronRotation by animateFloatAsState(
        targetValue = if (row.expanded) 180f else 0f,
        animationSpec = tween(CHEVRON_ROTATE_MS),
        label = stringResource(Res.string.preview_chevron)
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = INDENT_STEP * row.depth)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .then(
                if (node.isDirectory) {
                    Modifier.clickable(role = Role.Button) { onToggle() }
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    if (node.isDirectory) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    }
                )
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (node.isDirectory) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(20.dp)
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 14.dp)
        ) {
            Text(
                text = node.name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (node.isDirectory) {
                    val items = node.children.size
                    val label = pluralStringResource(Res.plurals.item_count, items, items)
                    "$label · ${Formatters.bytes(node.sizeBytes)}"
                } else {
                    Formatters.bytes(node.sizeBytes)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        if (node.isDirectory) {
            Icon(
                imageVector = Icons.Filled.ExpandMore,
                contentDescription = if (row.expanded) stringResource(Res.string.common_collapse) else stringResource(
                    Res.string.common_expand
                ),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.rotate(chevronRotation)
            )
        } else {
            Text(
                text = Formatters.bytes(node.compressedBytes),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * ZIP stores flat paths, so folders without their own entry are created from the paths below them.
 */
private fun buildArchiveTree(entries: List<ArchiveEntry>): ArchiveNode {
    val root = ArchiveNode(path = "", name = "", isDirectory = true)
    for (entry in entries) {
        val segments = entry.name.split(SEPARATOR).filter { it.isNotEmpty() }
        if (segments.isEmpty()) continue
        var current = root
        segments.forEachIndexed { index, segment ->
            val leaf = index == segments.lastIndex && !entry.isDirectory
            val path = if (current.path.isEmpty()) segment else current.path + SEPARATOR + segment
            val child = current.children.getOrPut(segment) {
                ArchiveNode(path = path, name = segment, isDirectory = !leaf)
            }
            if (leaf) {
                child.sizeBytes = entry.sizeBytes
                child.compressedBytes = entry.compressedBytes
            }
            current = child
        }
    }
    aggregateSizes(root)
    return root
}

private fun aggregateSizes(node: ArchiveNode): Pair<Long, Long> {
    if (!node.isDirectory) return node.sizeBytes to node.compressedBytes
    var size = 0L
    var packed = 0L
    node.children.values.forEach { child ->
        val (childSize, childPacked) = aggregateSizes(child)
        size += childSize
        packed += childPacked
    }
    node.sizeBytes = size
    node.compressedBytes = packed
    return size to packed
}

private fun countFolders(node: ArchiveNode): Int =
    node.children.values.sumOf { child ->
        if (child.isDirectory) 1 + countFolders(child) else 0
    }

private fun flattenArchive(
    root: ArchiveNode,
    expanded: Set<String>,
    depth: Int = 0,
    out: MutableList<ArchiveRowState> = mutableListOf()
): List<ArchiveRowState> {
    val sorted = root.children.values.sortedWith(
        compareByDescending<ArchiveNode> { it.isDirectory }
            .thenBy { it.name.lowercase() }
    )
    for (child in sorted) {
        val isOpen = child.isDirectory && child.path in expanded
        out.add(ArchiveRowState(child, depth, isOpen))
        if (isOpen) flattenArchive(child, expanded, depth + 1, out)
    }
    return out
}

private const val SEPARATOR = "/"
private const val ROW_FADE_MS = 180
private const val CHEVRON_ROTATE_MS = 220
private val INDENT_STEP = 16.dp

private suspend fun playInAnotherApp(
    context: Context,
    file: DriveFile,
    viewModel: PreviewViewModel
): PlayFailure? {
    val local = file.localPath?.let(::File)?.takeIf { it.isFile }
    val uri = if (local != null) {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", local)
    } else {
        val url = viewModel.externalStreamUrl(file) ?: return PlayFailure.NO_STREAM
        StreamingService.start(context, file.name)
        Uri.parse(url)
    }
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, file.mimeType.ifBlank { "video/*" })
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    return try {
        context.startActivity(intent)
        null
    } catch (_: ActivityNotFoundException) {
        PlayFailure.NO_APP
    }
}

private fun shareFile(context: Context, file: DriveFile, chooserTitle: String) {
    val localPath = file.localPath ?: return
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        File(localPath)
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = file.mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(
        Intent.createChooser(
            intent,
            chooserTitle
        )
    )
}

val PreviewTopBarHeight = 84.dp

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    }
}

private const val TEXT_SCALE_MIN = 0.7f
private const val TEXT_SCALE_MAX = 3f
private const val TEXT_SCALE_SAVE_DELAY_MS = 400L
