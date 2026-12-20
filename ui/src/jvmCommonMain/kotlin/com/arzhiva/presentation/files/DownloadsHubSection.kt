package com.arzhiva.presentation.files

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.arzhiva.domain.downloader.DuplicateDownloadConflict
import com.arzhiva.domain.downloader.DownloaderEngineState
import com.arzhiva.domain.downloader.DuplicateConflictStrategy
import com.arzhiva.domain.downloader.MediaDownloadStatus
import com.arzhiva.domain.downloader.MediaDownloadTask
import com.arzhiva.domain.downloader.MediaDownloaderEngine
import com.arzhiva.domain.downloader.MediaSourceKind
import com.arzhiva.presentation.platform.system.LocalSystemScreens
import com.arzhiva.presentation.common.Formatters
import com.arzhiva.presentation.designsystem.ArzhivaBadgeChip
import com.arzhiva.presentation.designsystem.ArzhivaGlassDialog
import com.arzhiva.presentation.designsystem.ArzhivaGlassIconButton
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassTextField
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaInlineBanner
import com.arzhiva.presentation.designsystem.ArzhivaPrimaryButton
import com.arzhiva.presentation.designsystem.ArzhivaProgressTrack
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.filled.AccountCircle
import com.arzhiva.presentation.designsystem.icons.filled.Bolt
import com.arzhiva.presentation.designsystem.icons.filled.CheckCircle
import com.arzhiva.presentation.designsystem.icons.filled.CloudUpload
import com.arzhiva.presentation.designsystem.icons.filled.ContentCopy
import com.arzhiva.presentation.designsystem.icons.filled.ContentPaste
import com.arzhiva.presentation.designsystem.icons.filled.Download
import com.arzhiva.presentation.designsystem.icons.filled.ExpandLess
import com.arzhiva.presentation.designsystem.icons.filled.ExpandMore
import com.arzhiva.presentation.designsystem.icons.filled.FolderOpen
import com.arzhiva.presentation.designsystem.icons.filled.Link
import com.arzhiva.presentation.designsystem.icons.filled.SystemUpdateAlt
import com.arzhiva.presentation.designsystem.icons.filled.Warning
import com.arzhiva.presentation.designsystem.icons.outlined.VideoFile
import com.arzhiva.presentation.designsystem.icons.rounded.Close
import com.arzhiva.presentation.designsystem.icons.rounded.Pause
import com.arzhiva.presentation.designsystem.icons.rounded.PlayArrow
import com.arzhiva.presentation.designsystem.icons.rounded.Refresh
import com.arzhiva.presentation.designsystem.icons.rounded.Settings
import com.arzhiva.presentation.downloader.BatchDownloadCandidate
import com.arzhiva.presentation.downloader.DownloaderUiState
import com.arzhiva.presentation.downloader.DownloaderViewModel
import com.arzhiva.resources.Res
import com.arzhiva.resources.common_cancel
import com.arzhiva.resources.common_clear_link
import com.arzhiva.resources.common_close
import com.arzhiva.resources.common_copy_sha256
import com.arzhiva.resources.common_dismiss
import com.arzhiva.resources.common_enable
import com.arzhiva.resources.common_keep_both
import com.arzhiva.resources.common_paste
import com.arzhiva.resources.common_paste_link
import com.arzhiva.resources.common_pause
import com.arzhiva.resources.common_resume
import com.arzhiva.resources.common_retry
import com.arzhiva.resources.common_save
import com.arzhiva.resources.common_update
import com.arzhiva.resources.dl_active_count_badge
import com.arzhiva.resources.dl_auto_org_subtitle
import com.arzhiva.resources.dl_auto_org_title
import com.arzhiva.resources.dl_batch_deselect_all
import com.arzhiva.resources.dl_batch_detected
import com.arzhiva.resources.dl_batch_download_n
import com.arzhiva.resources.dl_batch_review_btn
import com.arzhiva.resources.dl_batch_review_subtitle
import com.arzhiva.resources.dl_batch_review_title
import com.arzhiva.resources.dl_batch_select_all
import com.arzhiva.resources.dl_batch_size_unknown
import com.arzhiva.resources.dl_batch_total_size
import com.arzhiva.resources.dl_best_speed_btn
import com.arzhiva.resources.dl_best_speed_hint
import com.arzhiva.resources.dl_check_and_download
import com.arzhiva.resources.dl_checking_btn
import com.arzhiva.resources.dl_checksum_mismatch
import com.arzhiva.resources.dl_clear_completed
import com.arzhiva.resources.dl_enable_social_title
import com.arzhiva.resources.dl_hub_subtitle
import com.arzhiva.resources.dl_new_link_btn
import com.arzhiva.resources.dl_preparing_media
import com.arzhiva.resources.dl_queue_active_completed
import com.arzhiva.resources.dl_queue_header
import com.arzhiva.resources.dl_speed_max
import com.arzhiva.resources.dl_status_completed
import com.arzhiva.resources.dl_status_failed
import com.arzhiva.resources.dl_status_inspecting
import com.arzhiva.resources.dl_status_muxing
import com.arzhiva.resources.dl_status_paused
import com.arzhiva.resources.dl_status_queued
import com.arzhiva.resources.dl_status_upload_paused
import com.arzhiva.resources.dl_status_uploading
import com.arzhiva.resources.dl_status_waiting_upload
import com.arzhiva.resources.dl_checksum_verified
import com.arzhiva.resources.dl_chip_audio
import com.arzhiva.resources.dl_chip_batch
import com.arzhiva.resources.dl_chip_youtube
import com.arzhiva.resources.dl_connections_per_file
import com.arzhiva.resources.dl_could_not_open_link
import com.arzhiva.resources.dl_dialog_subtitle
import com.arzhiva.resources.dl_dialog_title
import com.arzhiva.resources.dl_engine_setup_hint
import com.arzhiva.resources.dl_fresh_url_placeholder
import com.arzhiva.resources.dl_from_web
import com.arzhiva.resources.dl_multi_thread_badge
import com.arzhiva.resources.dl_open_existing
import com.arzhiva.resources.dl_retry_cloud
import com.arzhiva.resources.dl_segments_title
import com.arzhiva.resources.dl_settings_cd
import com.arzhiva.resources.dl_settings_subtitle
import com.arzhiva.resources.dl_settings_title
import com.arzhiva.resources.dl_sha256_placeholder
import com.arzhiva.resources.dl_sha256_title
import com.arzhiva.resources.dl_simultaneous_downloads
import com.arzhiva.resources.dl_speed_limit
import com.arzhiva.resources.dl_speed_unlimited
import com.arzhiva.resources.dl_threads_subtitle
import com.arzhiva.resources.dl_update_expired_link
import com.arzhiva.resources.dl_update_link_resume
import com.arzhiva.resources.dl_url_placeholder
import com.arzhiva.resources.dl_wifi_only_subtitle
import com.arzhiva.resources.dl_wifi_only_title
import com.arzhiva.resources.dl_yt_account_title
import com.arzhiva.resources.dl_yt_connected
import com.arzhiva.resources.dl_yt_connected_chip
import com.arzhiva.resources.dl_yt_cookies_btn
import com.arzhiva.resources.dl_yt_cookies_dialog_desc
import com.arzhiva.resources.dl_yt_cookies_dialog_title
import com.arzhiva.resources.dl_yt_cookies_invalid
import com.arzhiva.resources.dl_yt_cookies_placeholder
import com.arzhiva.resources.dl_yt_cookies_save
import com.arzhiva.resources.dl_yt_cookies_saved
import com.arzhiva.resources.dl_yt_not_connected
import com.arzhiva.resources.dl_yt_setup_banner_desc
import com.arzhiva.resources.dl_yt_setup_banner_title
import com.arzhiva.resources.dl_yt_sign_in_btn
import com.arzhiva.resources.dl_yt_sign_out
import com.arzhiva.resources.dl_yt_verify_desc
import com.arzhiva.resources.dl_yt_verify_title
import org.jetbrains.compose.resources.stringResource

private val EaseOutQuart = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

/**
 * Interactive Design Studio Downloads Hub embedded inside the dedicated `Downloads` drive.
 * Renders a compact action bar that keeps the file browser spacious (matching `This Device`) and
 * opens a focused popup modal for pasting YouTube, Instagram, TikTok, X, or direct file links.
 */
@Composable
internal fun DownloadsHubSection(
    state: DownloaderUiState,
    viewModel: DownloaderViewModel,
    onOpenLocalFile: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    val systemScreens = LocalSystemScreens.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var showLinkDialog by remember { mutableStateOf(false) }
    var showProSettings by remember { mutableStateOf(false) }
    var showCookiesDialog by remember { mutableStateOf(false) }
    var queueExpanded by remember { mutableStateOf(true) }
    var inspectingTaskId by remember { mutableStateOf<String?>(null) }
    val inspectingTask = remember(inspectingTaskId, state.tasks) {
        inspectingTaskId?.let { id -> state.tasks.firstOrNull { it.id == id } }
    }

    LaunchedEffect(state.extractedInfo, state.pendingBatchItems) {
        if (state.extractedInfo != null || state.pendingBatchItems.isNotEmpty()) {
            showLinkDialog = false
        }
    }

    val activeOrPendingTasks = remember(state.tasks) {
        state.tasks.filter {
            it.status.isActive ||
                it.status == MediaDownloadStatus.PAUSED ||
                it.status == MediaDownloadStatus.FAILED ||
                (it.status == MediaDownloadStatus.COMPLETED && !it.uploadErrorMessage.isNullOrBlank())
        }
    }
    val activeCount = remember(activeOrPendingTasks) {
        activeOrPendingTasks.count { it.status != MediaDownloadStatus.COMPLETED }
    }
    val completedCount = remember(activeOrPendingTasks) {
        activeOrPendingTasks.count { it.status == MediaDownloadStatus.COMPLETED }
    }

    val engineNeedsInstall = state.engineStatus.state == DownloaderEngineState.NOT_INSTALLED ||
        state.engineStatus.state == DownloaderEngineState.ERROR
    val engineBusy = state.engineStatus.state == DownloaderEngineState.PREPARING ||
        state.engineStatus.state == DownloaderEngineState.UPDATING ||
        state.engineBusyProgress != null
    val showEngineUpdate = state.engineStatus.state == DownloaderEngineState.READY &&
        state.engineStatus.updateAvailable

    val triggerYouTubeSignIn: (retryAfter: Boolean) -> Unit = { retryAfter ->
        val opened = systemScreens.openYouTubeSignIn(isPersian = isRtl) { ok ->
            if (ok) {
                viewModel.refreshYouTubeSession()
                if (retryAfter && state.urlInput.isNotBlank()) {
                    viewModel.analyzeUrl()
                }
            }
        }
        if (!opened) {
            viewModel.importYouTubeFromDesktopBrowser { browser ->
                if (browser != null) {
                    if (retryAfter && state.urlInput.isNotBlank()) {
                        viewModel.analyzeUrl()
                    }
                } else {
                    showCookiesDialog = true
                }
            }
        }
    }

    if (showLinkDialog) {
        DownloadFromLinkDialog(
            state = state,
            engineNeedsInstall = engineNeedsInstall,
            engineBusy = engineBusy,
            showEngineUpdate = showEngineUpdate,
            onUrlChanged = viewModel::onUrlChanged,
            onPasteAndAnalyze = {
                val text = clipboard.getText()?.text.orEmpty().trim()
                if (text.isNotBlank()) {
                    viewModel.onUrlChanged(text)
                    viewModel.analyzeUrl()
                }
            },
            onAnalyze = {
                if (state.batchPreviewUrls.size > 1) {
                    showLinkDialog = false
                }
                viewModel.analyzeUrl()
            },
            onPrepareEngine = viewModel::installOrPrepareEngine,
            onUpdateEngine = viewModel::updateEngine,
            onOpenSettings = {
                showLinkDialog = false
                showProSettings = true
            },
            onSignInYouTube = { triggerYouTubeSignIn(true) },
            onImportCookies = {
                showLinkDialog = false
                showCookiesDialog = true
            },
            onDismiss = { showLinkDialog = false }
        )
    }

    if (showCookiesDialog) {
        YouTubeCookiesImportDialog(
            onSave = { raw, onInvalid ->
                viewModel.saveYouTubeCookiesText(raw) { ok ->
                    if (ok) {
                        showCookiesDialog = false
                        if (state.urlInput.isNotBlank()) {
                            viewModel.analyzeUrl()
                        }
                    } else {
                        onInvalid()
                    }
                }
            },
            onDismiss = { showCookiesDialog = false }
        )
    }

    if (state.pendingBatchItems.isNotEmpty()) {
        BatchDownloadReviewDialog(
            items = state.pendingBatchItems,
            connectionsPerFile = state.dlConnectionsPerFile,
            onToggleItem = viewModel::toggleBatchItem,
            onToggleSelectAll = viewModel::toggleSelectAllBatch,
            onConfirm = {
                queueExpanded = true
                viewModel.confirmBatchDownload()
            },
            onDismiss = viewModel::dismissBatchReview
        )
    }

    if (showProSettings) {
        ProDownloadSettingsDialog(
            state = state,
            onSignInYouTube = { triggerYouTubeSignIn(false) },
            onImportCookies = {
                showProSettings = false
                showCookiesDialog = true
            },
            onSignOutYouTube = viewModel::clearYouTubeSession,
            onSave = { connections, concurrent, speedKbps, wifiOnly, autoCat ->
                viewModel.updateProSettings(
                    connectionsPerFile = connections,
                    maxConcurrent = concurrent,
                    speedLimitKbps = speedKbps,
                    wifiOnly = wifiOnly,
                    autoCategorize = autoCat
                )
                showProSettings = false
            },
            onDismiss = { showProSettings = false }
        )
    }

    if (inspectingTask != null) {
        DownloadTaskDetailsDialog(
            task = inspectingTask,
            onUpdateUrl = { newUrl -> viewModel.refreshTaskUrl(inspectingTask.id, newUrl) },
            onPause = { viewModel.pause(inspectingTask.id) },
            onResume = { viewModel.resume(inspectingTask.id) },
            onRetry = { viewModel.retry(inspectingTask.id) },
            onDismiss = { inspectingTaskId = null }
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val barInteraction = remember { MutableInteractionSource() }
        val barPressed by barInteraction.collectIsPressedAsState()
        val barScale by animateFloatAsState(
            targetValue = if (barPressed) 0.988f else 1f,
            animationSpec = tween(durationMillis = 130, easing = EaseOutQuart),
            label = "downloadsBarScale"
        )

        ArzhivaGlassSurface(
            variant = ArzhivaGlassVariant.FROSTED,
            shape = RoundedCornerShape(18.dp),
            accentBorder = true,
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = barScale
                    scaleY = barScale
                }
                .clickable(
                    interactionSource = barInteraction,
                    indication = null,
                    onClick = { showLinkDialog = true }
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    palette.accentPrimary.copy(alpha = 0.24f),
                                    palette.telemetryCobaltSubtle
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = palette.accentPrimary.copy(alpha = 0.36f),
                            shape = RoundedCornerShape(11.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Download,
                        contentDescription = null,
                        tint = palette.accentPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.dl_from_web),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            state.isExtracting -> stringResource(Res.string.dl_status_inspecting)
                            !state.extractError.isNullOrBlank() -> stringResource(Res.string.dl_could_not_open_link)
                            else -> stringResource(Res.string.dl_hub_subtitle)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (!state.extractError.isNullOrBlank() && !state.isExtracting) {
                            palette.statusDanger
                        } else {
                            palette.inkSecondary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                AnimatedVisibility(
                    visible = showEngineUpdate && !engineBusy,
                    enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.94f, animationSpec = tween(180, easing = EaseOutQuart)),
                    exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.94f, animationSpec = tween(140))
                ) {
                    ArzhivaBadgeChip(
                        text = stringResource(Res.string.common_update),
                        tone = ArzhivaTone.AMBER,
                        modifier = Modifier
                            .heightIn(min = 32.dp)
                            .clickable(onClick = viewModel::updateEngine)
                    )
                }

                ArzhivaPrimaryButton(
                    text = if (state.isExtracting) {
                        stringResource(Res.string.dl_checking_btn)
                    } else {
                        stringResource(Res.string.dl_new_link_btn)
                    },
                    icon = Icons.Filled.Link,
                    loading = state.isExtracting,
                    onClick = { showLinkDialog = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 40.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = !state.hasYouTubeSession,
            enter = fadeIn(tween(180)) + expandVertically(tween(220, easing = EaseOutQuart)),
            exit = fadeOut(tween(150)) + shrinkVertically(tween(180))
        ) {
            ArzhivaInlineBanner(
                title = stringResource(Res.string.dl_yt_setup_banner_title),
                subtitle = stringResource(Res.string.dl_yt_setup_banner_desc),
                icon = Icons.Filled.AccountCircle,
                tone = ArzhivaTone.AMBER,
                actionLabel = stringResource(Res.string.dl_yt_sign_in_btn),
                onAction = { triggerYouTubeSignIn(false) },
                stackAction = true,
                modifier = Modifier
                    .clip(RoundedCornerShape(ArzhivaSpacing.RadiusCard))
                    .clickable { triggerYouTubeSignIn(false) }
            )
        }

        AnimatedVisibility(
            visible = engineNeedsInstall || engineBusy,
            enter = fadeIn(tween(180)) + expandVertically(tween(220, easing = EaseOutQuart)),
            exit = fadeOut(tween(150)) + shrinkVertically(tween(180))
        ) {
            EngineSetupBanner(
                state = state,
                engineNeedsInstall = engineNeedsInstall,
                engineBusy = engineBusy,
                onPrepareEngine = viewModel::installOrPrepareEngine
            )
        }

        AnimatedVisibility(
            visible = activeOrPendingTasks.isNotEmpty(),
            enter = fadeIn(tween(180)) + expandVertically(tween(220, easing = EaseOutQuart)),
            exit = fadeOut(tween(150)) + shrinkVertically(tween(180))
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { queueExpanded = !queueExpanded }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (completedCount > 0) {
                            stringResource(Res.string.dl_queue_active_completed, activeCount, completedCount)
                        } else {
                            stringResource(Res.string.dl_queue_header, activeOrPendingTasks.size)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (completedCount > 0) {
                        ArzhivaBadgeChip(
                            text = stringResource(Res.string.dl_clear_completed),
                            tone = ArzhivaTone.NEUTRAL,
                            modifier = Modifier.clickable(onClick = viewModel::clearFinished)
                        )
                    }
                    Icon(
                        imageVector = if (queueExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        tint = palette.inkSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                AnimatedVisibility(visible = queueExpanded) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        activeOrPendingTasks.forEach { task ->
                            CompactDownloadQueueCard(
                                task = task,
                                onOpenDetails = { inspectingTaskId = task.id },
                                onOpenLocalFile = task.localPath?.takeIf { it.isNotBlank() }?.let { path ->
                                    { onOpenLocalFile(path) }
                                },
                                onPause = { viewModel.pause(task.id) },
                                onResume = { viewModel.resume(task.id) },
                                onRetry = { viewModel.retry(task.id) },
                                onCancel = { viewModel.cancel(task.id) },
                                onRetryUpload = { viewModel.retryCloudUpload(task.id) },
                                onSignInYouTube = {
                                    val opened = systemScreens.openYouTubeSignIn(isPersian = isRtl) { ok ->
                                        if (ok) {
                                            viewModel.refreshYouTubeSession()
                                            viewModel.retry(task.id)
                                        }
                                    }
                                    if (!opened) {
                                        showCookiesDialog = true
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DownloadFromLinkDialog(
    state: DownloaderUiState,
    engineNeedsInstall: Boolean,
    engineBusy: Boolean,
    showEngineUpdate: Boolean,
    onUrlChanged: (String) -> Unit,
    onPasteAndAnalyze: () -> Unit,
    onAnalyze: () -> Unit,
    onPrepareEngine: () -> Unit,
    onUpdateEngine: () -> Unit,
    onOpenSettings: () -> Unit,
    onSignInYouTube: () -> Unit,
    onImportCookies: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scrollState = rememberScrollState()
    val batchCount = state.batchPreviewUrls.size
    LaunchedEffect(state.extractError) {
        if (!state.extractError.isNullOrBlank()) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }
    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.dl_dialog_title),
        subtitle = stringResource(Res.string.dl_dialog_subtitle),
        headerTrailing = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showEngineUpdate && !engineBusy) {
                    ArzhivaBadgeChip(
                        text = stringResource(Res.string.common_update),
                        tone = ArzhivaTone.AMBER,
                        modifier = Modifier
                            .heightIn(min = 32.dp)
                            .clickable(onClick = onUpdateEngine)
                    )
                }
                ArzhivaGlassIconButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = stringResource(Res.string.dl_settings_cd),
                    onClick = onOpenSettings
                )
            }
        },
        actions = {
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss
            )
            Spacer(Modifier.width(10.dp))
            ArzhivaPrimaryButton(
                text = when {
                    state.isExtracting -> stringResource(Res.string.dl_checking_btn)
                    batchCount > 1 -> stringResource(Res.string.dl_batch_review_btn, batchCount)
                    else -> stringResource(Res.string.dl_check_and_download)
                },
                icon = Icons.Filled.Download,
                loading = state.isExtracting,
                enabled = state.urlInput.isNotBlank() && !state.isExtracting,
                onClick = {
                    keyboardController?.hide()
                    onAnalyze()
                },
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = Modifier.heightIn(min = 44.dp)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.extractError.isNullOrBlank()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (state.hasYouTubeSession) {
                        ArzhivaBadgeChip(
                            text = stringResource(Res.string.dl_yt_connected_chip),
                            tone = ArzhivaTone.TEAL,
                            modifier = Modifier.clickable(onClick = onOpenSettings)
                        )
                    }
                    CapabilityPill(text = stringResource(Res.string.dl_multi_thread_badge, state.dlConnectionsPerFile))
                    CapabilityPill(
                        text = if (state.dlSpeedLimitKbps > 0) "${state.dlSpeedLimitKbps} KB/s" else stringResource(Res.string.dl_speed_max)
                    )
                    CapabilityPill(text = stringResource(Res.string.dl_chip_youtube))
                    CapabilityPill(text = stringResource(Res.string.dl_chip_audio))
                    CapabilityPill(text = stringResource(Res.string.dl_chip_batch))
                }
            }

            ArzhivaGlassTextField(
                value = state.urlInput,
                onValueChange = onUrlChanged,
                placeholder = stringResource(Res.string.dl_url_placeholder),
                leadingIcon = Icons.Filled.Link,
                singleLine = false,
                maxLines = 4,
                forceLtrInput = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = {
                    keyboardController?.hide()
                    onAnalyze()
                }),
                trailing = {
                    AnimatedContent(
                        targetState = state.urlInput.isNotBlank(),
                        transitionSpec = {
                            (fadeIn(tween(150)) + scaleIn(initialScale = 0.92f, animationSpec = tween(150, easing = EaseOutQuart)))
                                .togetherWith(fadeOut(tween(120)) + scaleOut(targetScale = 0.92f))
                        },
                        label = "dialogUrlTrailingAction"
                    ) { hasText ->
                        if (hasText) {
                            ArzhivaGlassIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = stringResource(Res.string.common_clear_link),
                                onClick = { onUrlChanged("") }
                            )
                        } else {
                            InlinePasteChip(
                                enabled = !state.isExtracting,
                                onClick = onPasteAndAnalyze
                            )
                        }
                    }
                }
            )

            if (batchCount > 1) {
                ArzhivaBadgeChip(
                    text = stringResource(Res.string.dl_batch_detected, batchCount),
                    tone = ArzhivaTone.COBALT
                )
            }

            if (!state.hasYouTubeSession && state.extractError.isNullOrBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ArzhivaInlineBanner(
                        title = stringResource(Res.string.dl_yt_setup_banner_title),
                        subtitle = stringResource(Res.string.dl_yt_setup_banner_desc),
                        icon = Icons.Filled.AccountCircle,
                        tone = ArzhivaTone.COBALT,
                        actionLabel = stringResource(Res.string.dl_yt_sign_in_btn),
                        onAction = onSignInYouTube,
                        stackAction = true,
                        modifier = Modifier
                            .clip(RoundedCornerShape(ArzhivaSpacing.RadiusCard))
                            .clickable(onClick = onSignInYouTube)
                    )
                    ArzhivaSecondaryButton(
                        text = stringResource(Res.string.dl_yt_cookies_btn),
                        onClick = onImportCookies,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            AnimatedVisibility(
                visible = !state.extractError.isNullOrBlank(),
                enter = fadeIn(tween(180)) + expandVertically(tween(200, easing = EaseOutQuart)),
                exit = fadeOut(tween(140)) + shrinkVertically(tween(180))
            ) {
                state.extractError?.let { err ->
                    if (err == MediaDownloaderEngine.YOUTUBE_VERIFICATION_REQUIRED) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ArzhivaInlineBanner(
                                title = stringResource(Res.string.dl_yt_verify_title),
                                subtitle = stringResource(Res.string.dl_yt_verify_desc),
                                icon = Icons.Filled.Warning,
                                tone = ArzhivaTone.AMBER,
                                actionLabel = stringResource(Res.string.dl_yt_sign_in_btn),
                                onAction = onSignInYouTube,
                                stackAction = true,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(ArzhivaSpacing.RadiusCard))
                                    .clickable(onClick = onSignInYouTube)
                            )
                            ArzhivaSecondaryButton(
                                text = stringResource(Res.string.dl_yt_cookies_btn),
                                onClick = onImportCookies,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        ArzhivaInlineBanner(
                            title = stringResource(Res.string.dl_could_not_open_link),
                            subtitle = err,
                            icon = Icons.Rounded.Close,
                            tone = ArzhivaTone.DANGER
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = engineNeedsInstall || engineBusy,
                enter = fadeIn(tween(180)) + expandVertically(tween(220, easing = EaseOutQuart)),
                exit = fadeOut(tween(150)) + shrinkVertically(tween(180))
            ) {
                EngineSetupBanner(
                    state = state,
                    engineNeedsInstall = engineNeedsInstall,
                    engineBusy = engineBusy,
                    onPrepareEngine = onPrepareEngine
                )
            }
        }
    }
}

@Composable
private fun EngineSetupBanner(
    state: DownloaderUiState,
    engineNeedsInstall: Boolean,
    engineBusy: Boolean,
    onPrepareEngine: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfaceOverlay)
            .border(1.dp, palette.borderHairline, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.SystemUpdateAlt,
                contentDescription = null,
                tint = palette.vaultAmber,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (engineBusy) {
                        state.engineBusyMessage ?: stringResource(Res.string.dl_preparing_media)
                    } else {
                        stringResource(Res.string.dl_enable_social_title)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.inkPrimary
                )
                if (!engineBusy) {
                    Text(
                        text = stringResource(Res.string.dl_engine_setup_hint, state.engineStatus.approxSizeMb),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
            }
            if (engineNeedsInstall && !engineBusy) {
                ArzhivaPrimaryButton(
                    text = stringResource(Res.string.common_enable),
                    onClick = onPrepareEngine,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 40.dp)
                )
            }
        }
        if (engineBusy) {
            ArzhivaProgressTrack(progress = state.engineBusyProgress)
        }
    }
}

@Composable
private fun CapabilityPill(text: String) {
    val palette = LocalArzhivaPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(palette.surfaceOverlay.copy(alpha = 0.72f))
            .border(1.dp, palette.borderHairline, RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun InlinePasteChip(
    enabled: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = tween(durationMillis = 120, easing = EaseOutQuart),
        label = "pasteChipScale"
    )
    Row(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(palette.accentSubtle)
            .border(1.dp, palette.accentPrimary.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.ContentPaste,
            contentDescription = stringResource(Res.string.common_paste_link),
            tint = palette.accentPrimary,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = stringResource(Res.string.common_paste),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = palette.accentPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun BatchDownloadReviewDialog(
    items: List<BatchDownloadCandidate>,
    connectionsPerFile: Int,
    onToggleItem: (String) -> Unit,
    onToggleSelectAll: (Boolean) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val selectedItems = items.filter { it.selected }
    val allSelected = selectedItems.size == items.size && items.isNotEmpty()
    val knownTotalBytes = selectedItems.mapNotNull { it.sizeBytes }.sum()
    val anyProbing = items.any { it.probing }

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.dl_batch_review_title, items.size),
        subtitle = stringResource(Res.string.dl_batch_review_subtitle),
        actions = {
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss
            )
            Spacer(Modifier.width(10.dp))
            ArzhivaPrimaryButton(
                text = stringResource(Res.string.dl_batch_download_n, selectedItems.size),
                icon = Icons.Filled.Download,
                enabled = selectedItems.isNotEmpty(),
                onClick = onConfirm,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = Modifier.heightIn(min = 44.dp)
            )
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ArzhivaBadgeChip(
                text = stringResource(Res.string.dl_multi_thread_badge, connectionsPerFile),
                tone = ArzhivaTone.COBALT
            )
            if (knownTotalBytes > 0L) {
                ArzhivaBadgeChip(
                    text = stringResource(Res.string.dl_batch_total_size, Formatters.bytes(knownTotalBytes)),
                    tone = ArzhivaTone.TEAL,
                    forceLtrText = true
                )
            } else if (anyProbing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = palette.accentPrimary
                )
            }
            Spacer(Modifier.weight(1f))
            ArzhivaBadgeChip(
                text = stringResource(
                    if (allSelected) Res.string.dl_batch_deselect_all else Res.string.dl_batch_select_all
                ),
                tone = ArzhivaTone.NEUTRAL,
                modifier = Modifier.clickable { onToggleSelectAll(!allSelected) }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 340.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (item.selected) palette.accentSubtle.copy(alpha = 0.18f)
                            else palette.surfaceOverlay
                        )
                        .border(
                            width = 1.dp,
                            color = if (item.selected) palette.accentPrimary.copy(alpha = 0.42f) else palette.borderHairline,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onToggleItem(item.url) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(
                        checked = item.selected,
                        onCheckedChange = { onToggleItem(item.url) }
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = item.fileName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = palette.inkPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ArzhivaBadgeChip(
                                text = item.ext.uppercase(),
                                tone = ArzhivaTone.COBALT,
                                forceLtrText = true
                            )
                            when {
                                item.probing -> CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 1.5.dp,
                                    color = palette.inkSecondary
                                )
                                item.sizeBytes != null && item.sizeBytes > 0L -> Text(
                                    text = Formatters.bytes(item.sizeBytes),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = palette.inkSecondary
                                )
                                else -> Text(
                                    text = stringResource(Res.string.dl_batch_size_unknown),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkTertiary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactDownloadQueueCard(
    task: MediaDownloadTask,
    onOpenDetails: () -> Unit,
    onOpenLocalFile: (() -> Unit)? = null,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onRetryUpload: () -> Unit,
    onSignInYouTube: () -> Unit = {}
) {
    val palette = LocalArzhivaPalette.current
    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.SOLID,
        shape = RoundedCornerShape(ArzhivaSpacing.RadiusControl),
        onClick = onOpenDetails,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 60.dp, height = 42.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(palette.surfaceOverlay),
                    contentAlignment = Alignment.Center
                ) {
                    if (!task.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = task.thumbnailUrl,
                            contentDescription = task.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.VideoFile,
                            contentDescription = null,
                            tint = palette.accentPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = compactPrimaryTelemetry(task),
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = when (task.status) {
                            MediaDownloadStatus.FAILED -> palette.statusDanger
                            MediaDownloadStatus.PAUSED -> palette.vaultAmber
                            else -> palette.inkSecondary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    compactSpeedLine(task)?.let { speedMeta ->
                        Text(
                            text = speedMeta,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.accentPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    when {
                        task.status == MediaDownloadStatus.QUEUED ||
                            task.status == MediaDownloadStatus.EXTRACTING ||
                            task.status == MediaDownloadStatus.DOWNLOADING -> {
                            ArzhivaGlassIconButton(
                                icon = Icons.Rounded.Pause,
                                contentDescription = stringResource(Res.string.common_pause),
                                onClick = onPause
                            )
                            ArzhivaGlassIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = stringResource(Res.string.common_cancel),
                                onClick = onCancel
                            )
                        }
                        task.status == MediaDownloadStatus.PAUSED -> {
                            ArzhivaGlassIconButton(
                                icon = Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(Res.string.common_resume),
                                tone = ArzhivaTone.TEAL,
                                onClick = onResume
                            )
                            ArzhivaGlassIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = stringResource(Res.string.common_cancel),
                                onClick = onCancel
                            )
                        }
                        task.status == MediaDownloadStatus.FAILED -> {
                            ArzhivaGlassIconButton(
                                icon = Icons.Rounded.Refresh,
                                contentDescription = stringResource(Res.string.common_retry),
                                tone = ArzhivaTone.TEAL,
                                onClick = onRetry
                            )
                            ArzhivaGlassIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = stringResource(Res.string.common_dismiss),
                                onClick = onCancel
                            )
                        }
                        task.status == MediaDownloadStatus.COMPLETED && !task.uploadErrorMessage.isNullOrBlank() -> {
                            ArzhivaSecondaryButton(
                                text = stringResource(Res.string.dl_retry_cloud),
                                icon = Icons.Filled.CloudUpload,
                                onClick = onRetryUpload
                            )
                        }
                        task.status == MediaDownloadStatus.COMPLETED -> {
                            if (onOpenLocalFile != null) {
                                ArzhivaGlassIconButton(
                                    icon = Icons.Filled.FolderOpen,
                                    contentDescription = stringResource(Res.string.dl_open_existing),
                                    tone = ArzhivaTone.TEAL,
                                    onClick = onOpenLocalFile
                                )
                            }
                            ArzhivaGlassIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = stringResource(Res.string.common_dismiss),
                                onClick = onCancel
                            )
                        }
                        else -> Unit
                    }
                }
            }

            if (task.status.isActive) {
                if (task.segmentFractions.size > 1 && task.status == MediaDownloadStatus.DOWNLOADING) {
                    SegmentProgressBar(fractions = task.segmentFractions)
                } else {
                    ArzhivaProgressTrack(
                        progress = task.progressFraction.takeIf { it > 0f },
                        height = 4.dp
                    )
                }
            }

            task.errorMessage?.takeIf { it.isNotBlank() && task.status == MediaDownloadStatus.FAILED }?.let { err ->
                if (err == MediaDownloaderEngine.YOUTUBE_VERIFICATION_REQUIRED) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onSignInYouTube),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.dl_yt_verify_title),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.vaultAmber,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        ArzhivaBadgeChip(
                            text = stringResource(Res.string.dl_yt_sign_in_btn),
                            tone = ArzhivaTone.TEAL,
                            modifier = Modifier.clickable(onClick = onSignInYouTube)
                        )
                    }
                } else {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.statusDanger,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun SegmentProgressBar(
    fractions: List<Float>,
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(5.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        fractions.forEach { frac ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(5.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(palette.surfaceOverlay)
            ) {
                if (frac > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(frac.coerceIn(0f, 1f))
                            .height(5.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(palette.accentPrimary)
                    )
                }
            }
        }
    }
}

@Composable
internal fun DuplicateDownloadDialog(
    conflict: DuplicateDownloadConflict,
    onOpenExisting: (() -> Unit)?,
    onResolve: (DuplicateConflictStrategy) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val existingPath = conflict.existingLocalPath
    val canResumePaused = conflict.existingTaskId != null &&
        (conflict.existingStatus == MediaDownloadStatus.PAUSED ||
            conflict.existingStatus == MediaDownloadStatus.FAILED)

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = if (conflict.matchedBySameQuality) {
            "Same video & quality exists"
        } else {
            "File already in Downloads"
        },
        subtitle = buildString {
            append(conflict.existingFileName)
            append(" · ")
            append(conflict.request.formatLabel)
            if (conflict.existingSizeBytes > 0L) {
                append(" (${Formatters.bytes(conflict.existingSizeBytes)})")
            }
        },
        actions = {
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss
            )
            Spacer(Modifier.width(8.dp))
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_keep_both),
                onClick = { onResolve(DuplicateConflictStrategy.KEEP_BOTH) }
            )
            Spacer(Modifier.width(8.dp))
            ArzhivaPrimaryButton(
                text = if (canResumePaused) "Resume" else "Replace",
                onClick = {
                    if (canResumePaused) onResolve(DuplicateConflictStrategy.ASK)
                    else onResolve(DuplicateConflictStrategy.REPLACE)
                }
            )
        }
    ) {
        Text(
            text = when {
                canResumePaused ->
                    "This download is paused or incomplete in your queue. You can resume it, keep both, or replace it."
                !existingPath.isNullOrBlank() ->
                    "This exact quality is already saved on your device. Replace will overwrite the previous file; Keep Both saves a numbered copy."
                else ->
                    "A matching download already exists. Choose Replace or Keep Both."
            },
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary
        )

        if (!existingPath.isNullOrBlank() && onOpenExisting != null) {
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.dl_open_existing),
                icon = Icons.Filled.FolderOpen,
                onClick = onOpenExisting,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProDownloadSettingsDialog(
    state: DownloaderUiState,
    onSignInYouTube: () -> Unit,
    onImportCookies: () -> Unit,
    onSignOutYouTube: () -> Unit,
    onSave: (connections: Int, concurrent: Int, speedLimitKbps: Int, wifiOnly: Boolean, autoCategorize: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    var connections by remember(state.dlConnectionsPerFile) { mutableStateOf(state.dlConnectionsPerFile) }
    var concurrent by remember(state.dlMaxConcurrent) { mutableStateOf(state.dlMaxConcurrent) }
    var speedLimitKbps by remember(state.dlSpeedLimitKbps) { mutableStateOf(state.dlSpeedLimitKbps) }
    var wifiOnly by remember(state.dlWifiOnly) { mutableStateOf(state.dlWifiOnly) }
    var autoCategorize by remember(state.dlAutoCategorize) { mutableStateOf(state.dlAutoCategorize) }

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.dl_settings_title),
        subtitle = stringResource(Res.string.dl_settings_subtitle),
        actions = {
            ArzhivaSecondaryButton(text = stringResource(Res.string.common_cancel), onClick = onDismiss)
            Spacer(Modifier.width(10.dp))
            ArzhivaPrimaryButton(
                text = stringResource(Res.string.common_save),
                icon = Icons.Filled.CheckCircle,
                onClick = { onSave(connections, concurrent, speedLimitKbps, wifiOnly, autoCategorize) }
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 380.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(Res.string.dl_best_speed_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                    modifier = Modifier.weight(1f)
                )
                ArzhivaBadgeChip(
                    text = stringResource(Res.string.dl_best_speed_btn),
                    tone = if (connections == 8 && concurrent == 3 && speedLimitKbps == 0 && !wifiOnly) {
                        ArzhivaTone.TEAL
                    } else {
                        ArzhivaTone.COBALT
                    },
                    modifier = Modifier.clickable {
                        connections = 8
                        concurrent = 3
                        speedLimitKbps = 0
                        wifiOnly = false
                    }
                )
            }
            Text(
                text = stringResource(Res.string.dl_connections_per_file, connections),
                style = MaterialTheme.typography.labelLarge,
                color = palette.inkPrimary
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(1, 2, 4, 8, 12, 16).forEach { count ->
                    ArzhivaBadgeChip(
                        text = "${count}×",
                        tone = if (connections == count) ArzhivaTone.TEAL else ArzhivaTone.NEUTRAL,
                        modifier = Modifier.clickable { connections = count }
                    )
                }
            }

            Text(
                text = stringResource(Res.string.dl_simultaneous_downloads, concurrent),
                style = MaterialTheme.typography.labelLarge,
                color = palette.inkPrimary
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(1, 2, 3, 4).forEach { max ->
                    ArzhivaBadgeChip(
                        text = stringResource(Res.string.dl_active_count_badge, max),
                        tone = if (concurrent == max) ArzhivaTone.TEAL else ArzhivaTone.NEUTRAL,
                        modifier = Modifier.clickable { concurrent = max }
                    )
                }
            }

            Text(
                text = stringResource(Res.string.dl_speed_limit),
                style = MaterialTheme.typography.labelLarge,
                color = palette.inkPrimary
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    0 to stringResource(Res.string.dl_speed_unlimited),
                    512 to "512 KB/s",
                    1024 to "1 MB/s",
                    2048 to "2 MB/s",
                    5120 to "5 MB/s"
                ).forEach { (kbps, label) ->
                    ArzhivaBadgeChip(
                        text = label,
                        tone = if (speedLimitKbps == kbps) ArzhivaTone.COBALT else ArzhivaTone.NEUTRAL,
                        modifier = Modifier.clickable { speedLimitKbps = kbps }
                    )
                }
            }

            SettingToggleRow(
                title = stringResource(Res.string.dl_wifi_only_title),
                subtitle = stringResource(Res.string.dl_wifi_only_subtitle),
                checked = wifiOnly,
                onCheckedChange = { wifiOnly = it }
            )

            SettingToggleRow(
                title = stringResource(Res.string.dl_auto_org_title),
                subtitle = stringResource(Res.string.dl_auto_org_subtitle),
                checked = autoCategorize,
                onCheckedChange = { autoCategorize = it }
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surfaceOverlay)
                    .border(1.dp, palette.borderHairline, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.dl_yt_account_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.inkPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    ArzhivaBadgeChip(
                        text = stringResource(
                            if (state.hasYouTubeSession) Res.string.dl_yt_connected
                            else Res.string.dl_yt_not_connected
                        ),
                        tone = if (state.hasYouTubeSession) ArzhivaTone.TEAL else ArzhivaTone.NEUTRAL
                    )
                }
                if (state.hasYouTubeSession) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ArzhivaSecondaryButton(
                            text = stringResource(Res.string.dl_yt_cookies_btn),
                            onClick = onImportCookies,
                            modifier = Modifier.weight(1f)
                        )
                        ArzhivaSecondaryButton(
                            text = stringResource(Res.string.dl_yt_sign_out),
                            onClick = onSignOutYouTube,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ArzhivaPrimaryButton(
                            text = stringResource(Res.string.dl_yt_sign_in_btn),
                            onClick = onSignInYouTube,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f)
                        )
                        ArzhivaSecondaryButton(
                            text = stringResource(Res.string.dl_yt_cookies_btn),
                            onClick = onImportCookies,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun YouTubeCookiesImportDialog(
    onSave: (raw: String, onInvalid: () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    var text by remember { mutableStateOf("") }
    var invalid by remember { mutableStateOf(false) }

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.dl_yt_cookies_dialog_title),
        subtitle = stringResource(Res.string.dl_yt_cookies_dialog_desc),
        actions = {
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss
            )
            Spacer(Modifier.width(10.dp))
            ArzhivaPrimaryButton(
                text = stringResource(Res.string.dl_yt_cookies_save),
                enabled = text.isNotBlank(),
                onClick = { onSave(text) { invalid = true } }
            )
        }
    ) {
        ArzhivaGlassTextField(
            value = text,
            onValueChange = {
                text = it
                invalid = false
            },
            placeholder = stringResource(Res.string.dl_yt_cookies_placeholder),
            singleLine = false,
            forceLtrInput = true,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp, max = 220.dp)
        )
        if (invalid) {
            Text(
                text = stringResource(Res.string.dl_yt_cookies_invalid),
                style = MaterialTheme.typography.bodySmall,
                color = palette.statusDanger
            )
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalArzhivaPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfaceOverlay)
            .border(1.dp, palette.borderHairline, RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.labelLarge, color = palette.inkPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun DownloadTaskDetailsDialog(
    task: MediaDownloadTask,
    onUpdateUrl: (String) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var replacementUrl by remember(task.id, task.url) { mutableStateOf(task.url) }
    var expectedHashInput by remember(task.id) { mutableStateOf("") }
    val normalizedActual = task.actualSha256?.trim()?.lowercase()
    val normalizedExpected = expectedHashInput.trim().lowercase()
    val hashMatched = !normalizedActual.isNullOrBlank() &&
        normalizedExpected.isNotBlank() &&
        normalizedActual == normalizedExpected

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = task.title,
        subtitle = stringResource(Res.string.dl_threads_subtitle, task.extractorName, task.formatLabel, task.connectionCount),
        actions = {
            ArzhivaSecondaryButton(text = stringResource(Res.string.common_close), onClick = onDismiss)
            if (task.status == MediaDownloadStatus.DOWNLOADING) {
                Spacer(Modifier.width(8.dp))
                ArzhivaPrimaryButton(text = stringResource(Res.string.common_pause), icon = Icons.Rounded.Pause, onClick = onPause)
            } else if (task.status == MediaDownloadStatus.PAUSED) {
                Spacer(Modifier.width(8.dp))
                ArzhivaPrimaryButton(text = stringResource(Res.string.common_resume), icon = Icons.Rounded.PlayArrow, onClick = onResume)
            } else if (task.status == MediaDownloadStatus.FAILED) {
                Spacer(Modifier.width(8.dp))
                ArzhivaPrimaryButton(text = stringResource(Res.string.common_retry), icon = Icons.Rounded.Refresh, onClick = onRetry)
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (task.segmentFractions.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(Res.string.dl_segments_title, task.segmentFractions.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.inkPrimary
                    )
                    if (task.activeConnections > 0) {
                        ArzhivaBadgeChip(
                            text = stringResource(Res.string.dl_active_count_badge, task.activeConnections),
                            tone = ArzhivaTone.TEAL
                        )
                    }
                }
                SegmentProgressBar(fractions = task.segmentFractions)
            }

            if (task.sourceKind == MediaSourceKind.DIRECT_HTTP &&
                (task.status == MediaDownloadStatus.PAUSED || task.status == MediaDownloadStatus.FAILED)
            ) {
                Text(
                    text = stringResource(Res.string.dl_update_expired_link),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkPrimary
                )
                ArzhivaGlassTextField(
                    value = replacementUrl,
                    onValueChange = { replacementUrl = it },
                    placeholder = stringResource(Res.string.dl_fresh_url_placeholder),
                    singleLine = true,
                    forceLtrInput = true
                )
                ArzhivaSecondaryButton(
                    text = stringResource(Res.string.dl_update_link_resume),
                    icon = Icons.Rounded.Refresh,
                    onClick = {
                        onUpdateUrl(replacementUrl)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (!normalizedActual.isNullOrBlank()) {
                Text(
                    text = stringResource(Res.string.dl_sha256_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkPrimary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.surfaceOverlay)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = normalizedActual,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    ArzhivaGlassIconButton(
                        icon = Icons.Filled.ContentCopy,
                        contentDescription = stringResource(Res.string.common_copy_sha256),
                        onClick = { clipboard.setText(AnnotatedString(normalizedActual)) }
                    )
                }
                ArzhivaGlassTextField(
                    value = expectedHashInput,
                    onValueChange = { expectedHashInput = it },
                    placeholder = stringResource(Res.string.dl_sha256_placeholder),
                    singleLine = true,
                    forceLtrInput = true
                )
                if (normalizedExpected.isNotBlank()) {
                    ArzhivaBadgeChip(
                        text = stringResource(if (hashMatched) Res.string.dl_checksum_verified else Res.string.dl_checksum_mismatch),
                        tone = if (hashMatched) ArzhivaTone.SUCCESS else ArzhivaTone.DANGER
                    )
                }
            }
        }
    }
}

@Composable
private fun compactPrimaryTelemetry(task: MediaDownloadTask): String = when (task.status) {
    MediaDownloadStatus.QUEUED -> "${task.formatLabel} · ${stringResource(Res.string.dl_status_queued)}"
    MediaDownloadStatus.EXTRACTING -> stringResource(Res.string.dl_status_inspecting)
    MediaDownloadStatus.DOWNLOADING -> buildList {
        val compactLabel = Regex("""\(([^)]+)\)""").find(task.formatLabel)?.groupValues?.getOrNull(1)
            ?: task.formatLabel
        add(compactLabel)
        if (task.totalBytes > 0L) {
            add("${Formatters.bytes(task.downloadedBytes)} / ${Formatters.bytes(task.totalBytes)}")
        } else if (task.progressPercent > 0f) {
            add("${task.progressPercent.toInt()}%")
        }
    }.joinToString(" · ")
    MediaDownloadStatus.MUXING -> stringResource(Res.string.dl_status_muxing)
    MediaDownloadStatus.WAITING_UPLOAD -> stringResource(Res.string.dl_status_waiting_upload)
    MediaDownloadStatus.UPLOADING -> stringResource(Res.string.dl_status_uploading)
    MediaDownloadStatus.PAUSED -> "${task.formatLabel} · ${stringResource(Res.string.dl_status_paused)}"
    MediaDownloadStatus.FAILED -> "${task.formatLabel} · ${stringResource(Res.string.dl_status_failed)}"
    MediaDownloadStatus.COMPLETED -> if (!task.uploadErrorMessage.isNullOrBlank()) {
        stringResource(Res.string.dl_status_upload_paused)
    } else if (task.totalBytes > 0L) {
        "${stringResource(Res.string.dl_status_completed)} · ${Formatters.bytes(task.totalBytes)}"
    } else {
        stringResource(Res.string.dl_status_completed)
    }
    MediaDownloadStatus.CANCELLED -> ""
}

private fun compactSpeedLine(task: MediaDownloadTask): String? {
    if (task.status != MediaDownloadStatus.DOWNLOADING) return null
    val parts = buildList {
        if (task.activeConnections > 1) add("${task.activeConnections}×")
        if (task.progressPercent > 0f) add("${task.progressPercent.toInt()}%")
        if (task.speedBytesPerSecond > 0L) add("${Formatters.bytes(task.speedBytesPerSecond)}/s")
        task.etaSeconds?.takeIf { it > 0L }?.let { add("${it}s left") }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}
