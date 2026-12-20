package com.arzhiva.presentation.transfers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.filled.CleaningServices
import com.arzhiva.presentation.designsystem.icons.filled.Download
import com.arzhiva.presentation.designsystem.icons.filled.MoreVert
import com.arzhiva.presentation.designsystem.icons.outlined.SwapVert
import com.arzhiva.presentation.designsystem.icons.rounded.Cancel
import com.arzhiva.presentation.designsystem.icons.rounded.ChevronRight
import com.arzhiva.presentation.designsystem.icons.rounded.Pause
import com.arzhiva.presentation.designsystem.icons.rounded.PlayArrow
import com.arzhiva.presentation.designsystem.icons.rounded.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arzhiva.core.transfer.TransferTelemetry
import com.arzhiva.domain.localsend.LocalSendTransferItem
import com.arzhiva.domain.localsend.LocalSendTransferStatus
import com.arzhiva.domain.model.TransferStage
import com.arzhiva.domain.model.TransferState
import com.arzhiva.domain.model.TransferTask
import com.arzhiva.domain.model.TransferType
import com.arzhiva.presentation.common.CollectSnackbarMessages
import com.arzhiva.presentation.common.Formatters
import com.arzhiva.presentation.common.add
import com.arzhiva.presentation.components.menu.ActionMenu
import com.arzhiva.presentation.components.menu.BottomBarSnackbarHost
import com.arzhiva.presentation.components.collection.CollectionShortcuts
import com.arzhiva.presentation.components.dialog.ConfirmDialog
import com.arzhiva.presentation.components.menu.MenuAction
import com.arzhiva.presentation.components.collection.keyboardCollection
import com.arzhiva.presentation.components.collection.keyboardCollectionItem
import com.arzhiva.presentation.components.collection.rememberKeyboardCollection
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.ArzhivaBadgeChip
import com.arzhiva.presentation.designsystem.ArzhivaEmptyState
import com.arzhiva.presentation.designsystem.ArzhivaGlassIconButton
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaProgressTrack
import com.arzhiva.presentation.designsystem.ArzhivaSectionHeader
import com.arzhiva.presentation.designsystem.ArzhivaSkeletonList
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.designsystem.ArzhivaStatTile
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.designsystem.ArzhivaTopBar
import com.arzhiva.presentation.navigation.LocalBottomBarInset
import com.arzhiva.resources.Res
import com.arzhiva.resources.common_actions
import com.arzhiva.resources.common_back
import com.arzhiva.resources.common_cancel
import com.arzhiva.resources.common_clear
import com.arzhiva.resources.common_dismiss
import com.arzhiva.resources.common_pause
import com.arzhiva.resources.common_resume
import com.arzhiva.resources.common_retry
import com.arzhiva.resources.transfer_stage_joining
import com.arzhiva.resources.transfer_stage_sealing
import com.arzhiva.resources.transfer_stage_verifying
import com.arzhiva.resources.transfer_type_backup
import com.arzhiva.resources.transfer_type_download
import com.arzhiva.resources.transfer_type_restore
import com.arzhiva.resources.transfer_type_upload
import com.arzhiva.resources.transfers
import com.arzhiva.resources.transfers_cancel
import com.arzhiva.resources.transfers_cancel_transfers
import com.arzhiva.resources.transfers_clear_finished
import com.arzhiva.resources.transfers_clear_finished_transfers
import com.arzhiva.resources.transfers_completed_canceled_entries_removed
import com.arzhiva.resources.transfers_failed
import com.arzhiva.resources.transfers_failed_downloads
import com.arzhiva.resources.transfers_failed_transfers
import com.arzhiva.resources.transfers_failed_uploads
import com.arzhiva.resources.transfers_more_queued
import com.arzhiva.resources.transfers_no_transfers
import com.arzhiva.resources.transfers_pause
import com.arzhiva.resources.transfers_queued_running_paused_failed
import com.arzhiva.resources.transfers_resume
import com.arzhiva.resources.transfers_section_active
import com.arzhiva.resources.transfers_subtitle_active
import com.arzhiva.resources.transfers_subtitle_idle
import com.arzhiva.resources.transfers_subtitle_paused
import com.arzhiva.resources.transfers_subtitle_queued
import com.arzhiva.resources.transfers_section_finished
import com.arzhiva.resources.transfers_section_paused
import com.arzhiva.resources.transfers_uploads_downloads_appear_here
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import com.arzhiva.resources.common_cancel_cleanup
import com.arzhiva.resources.tr_cancel_all_title
import com.arzhiva.resources.tr_media_downloader_cd
import com.arzhiva.resources.tr_nearby_section
import com.arzhiva.resources.tr_part_of
import com.arzhiva.resources.tr_tab_active
import com.arzhiva.resources.tr_tab_paused
import com.arzhiva.resources.tr_tab_resumable

@Composable
fun TransfersScreen(
    onBack: (() -> Unit)? = null,
    onOpenPreview: (String) -> Unit = {},
    onOpenDownloader: () -> Unit = {},
    viewModel: TransfersViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val localSendTransfers by viewModel.localSendTransfers.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var confirmClearFinished by remember { mutableStateOf(false) }
    var confirmCancelAll by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.previewRequests.collect { fileId ->
            onOpenPreview(fileId)
        }
    }
    CollectSnackbarMessages(viewModel.messages, snackbarHostState)

    if (confirmClearFinished) {
        ConfirmDialog(
            title = stringResource(Res.string.transfers_clear_finished_transfers),
            message = stringResource(Res.string.transfers_completed_canceled_entries_removed),
            confirmLabel = stringResource(Res.string.common_clear),
            onConfirm = {
                confirmClearFinished = false
                viewModel.clearFinished()
            },
            onDismiss = { confirmClearFinished = false }
        )
    }

    if (confirmCancelAll) {
        ConfirmDialog(
            title = stringResource(Res.string.tr_cancel_all_title),
            message = "Stops all active, paused, and failed transfers and cleans temporary upload data. Your original files are never deleted.",
            confirmLabel = stringResource(Res.string.common_cancel_cleanup),
            destructive = true,
            onConfirm = {
                confirmCancelAll = false
                viewModel.cancelAllAndCleanup()
            },
            onDismiss = { confirmCancelAll = false }
        )
    }

    val listState = rememberLazyListState()
    val palette = LocalArzhivaPalette.current
    val aggregateSpeed = remember(state.active) {
        state.active.filter { it.state == TransferState.RUNNING }.sumOf { it.speedBytesPerSecond }
    }
    val subtitle = when {
        aggregateSpeed > 0 -> stringResource(Res.string.transfers_subtitle_active, state.activeTotal, Formatters.speed(aggregateSpeed))
        state.activeTotal > 0 -> stringResource(Res.string.transfers_subtitle_queued, state.activeTotal)
        state.pausedTotal > 0 -> stringResource(Res.string.transfers_subtitle_paused, state.pausedTotal)
        else -> stringResource(Res.string.transfers_subtitle_idle)
    }

    val safeBottom = WindowInsets.navigationBars.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            ArzhivaTopBar(
                title = stringResource(Res.string.transfers),
                subtitle = subtitle,
                onBack = onBack,
                backContentDescription = stringResource(Res.string.common_back),
                actions = {
                    ArzhivaGlassIconButton(
                        icon = Icons.Filled.Download,
                        contentDescription = stringResource(Res.string.tr_media_downloader_cd),
                        onClick = onOpenDownloader,
                        tone = ArzhivaTone.COBALT
                    )
                    if (state.active.isNotEmpty()) {
                        ArzhivaGlassIconButton(
                            icon = Icons.Rounded.Pause,
                            contentDescription = stringResource(Res.string.transfers_pause),
                            onClick = viewModel::pauseAll,
                            tone = ArzhivaTone.AMBER
                        )
                    } else if (state.paused.isNotEmpty()) {
                        ArzhivaGlassIconButton(
                            icon = Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(Res.string.transfers_resume),
                            onClick = viewModel::resumeAll,
                            tone = ArzhivaTone.TEAL
                        )
                    }
                    val hasUnfinished = state.active.isNotEmpty() ||
                        state.paused.isNotEmpty() ||
                        state.failed.isNotEmpty()
                    if (hasUnfinished) {
                        ArzhivaGlassIconButton(
                            icon = Icons.Rounded.Cancel,
                            contentDescription = stringResource(Res.string.common_cancel_cleanup),
                            tone = ArzhivaTone.DANGER,
                            onClick = { confirmCancelAll = true }
                        )
                    }
                    Box {
                        ArzhivaGlassIconButton(
                            icon = Icons.Filled.MoreVert,
                            contentDescription = stringResource(Res.string.common_actions),
                            onClick = { showMenu = true }
                        )
                        ActionMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            actions = buildList {
                                if (hasUnfinished) {
                                    add(
                                        MenuAction(
                                            label = stringResource(Res.string.common_cancel_cleanup),
                                            icon = Icons.Rounded.Cancel,
                                            destructive = true,
                                            onClick = { confirmCancelAll = true }
                                        )
                                    )
                                }
                                if (state.completed.isNotEmpty()) {
                                    add(
                                        MenuAction(
                                            label = stringResource(Res.string.transfers_clear_finished),
                                            icon = Icons.Filled.CleaningServices,
                                            onClick = { confirmClearFinished = true }
                                        )
                                    )
                                }
                            }
                        )
                    }
                }
            )
        }
    ) { padding ->
        val isEmpty = state.active.isEmpty() && state.paused.isEmpty() &&
            state.failed.isEmpty() && state.completed.isEmpty() &&
            localSendTransfers.isEmpty()

        if (state.loading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding.add(horizontal = 20.dp, top = 20.dp))
            ) {
                ArzhivaSkeletonList(rows = 5)
            }
            return@Scaffold
        }

        if (isEmpty) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding.add(horizontal = 24.dp, bottom = LocalBottomBarInset.current)),
                contentAlignment = Alignment.Center
            ) {
                ArzhivaEmptyState(
                    icon = Icons.Outlined.SwapVert,
                    title = stringResource(Res.string.transfers_no_transfers),
                    description = stringResource(Res.string.transfers_uploads_downloads_appear_here)
                )
            }
            return@Scaffold
        }

        val activeTitle = stringResource(Res.string.transfers_section_active)
        val pausedTitle = stringResource(Res.string.transfers_section_paused)
        val finishedTitle = stringResource(Res.string.transfers_section_finished)
        val failedTitle = failedSectionTitle(state.failed)
        val rows = buildList {
            listOf(
                state.active to state.activeTotal,
                state.paused to state.pausedTotal,
                state.failed to state.failedTotal,
                state.completed to state.completedTotal
            ).forEach { (transfers, total) ->
                if (transfers.isEmpty()) return@forEach
                add(null)
                addAll(transfers)
                if (total > transfers.size) add(null)
            }
        }
        val keyboard = rememberKeyboardCollection(listState) { rows.getOrNull(it) != null }
        val shortcuts = CollectionShortcuts(
            onDelete = { index ->
                rows.getOrNull(index)
                    ?.takeIf { it !in state.completed }
                    ?.let { viewModel.cancel(it.id) }
            },
            onBack = onBack
        )

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 880.dp
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .keyboardCollection(keyboard, rows.count { it != null }, shortcuts),
                contentPadding = padding.add(
                    horizontal = if (isWide) 24.dp else 16.dp,
                    top = 16.dp,
                    bottom = 24.dp + LocalBottomBarInset.current
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "telemetry-kpis") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ArzhivaStatTile(
                            label = stringResource(Res.string.tr_tab_active),
                            value = state.activeTotal.toString(),
                            subtitle = if (aggregateSpeed > 0) Formatters.speed(aggregateSpeed) else "512M queue",
                            tone = ArzhivaTone.COBALT,
                            modifier = Modifier.weight(1f)
                        )
                        ArzhivaStatTile(
                            label = stringResource(Res.string.tr_tab_paused),
                            value = state.pausedTotal.toString(),
                            subtitle = stringResource(Res.string.tr_tab_resumable),
                            tone = ArzhivaTone.AMBER,
                            modifier = Modifier.weight(1f)
                        )
                        ArzhivaStatTile(
                            label = if (state.failedTotal > 0) "Failed" else "Done",
                            value = if (state.failedTotal > 0) {
                                "${state.failedTotal} / ${state.completedTotal}"
                            } else {
                                state.completedTotal.toString()
                            },
                            subtitle = if (state.failedTotal > 0) "Needs retry" else "Verified",
                            tone = if (state.failedTotal > 0) ArzhivaTone.DANGER else ArzhivaTone.TEAL,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (localSendTransfers.isNotEmpty()) {
                    item(key = "localsend-header") {
                        ArzhivaSectionHeader(title = stringResource(Res.string.tr_nearby_section))
                    }
                    items(localSendTransfers, key = { "ls:${it.sessionId}" }) { item ->
                        LocalSendTransferCard(
                            item = item,
                            onCancel = { viewModel.cancelLocalSendTransfer(item.sessionId) }
                        )
                    }
                }

                transferSection("active", activeTitle, state.active, state.activeTotal) { transfer ->
                    TransferRowCard(
                        transfer = transfer,
                        onClick = { viewModel.openPreview(transfer) },
                        primaryIcon = Icons.Rounded.Pause,
                        primaryLabel = stringResource(Res.string.common_pause),
                        onPrimary = { viewModel.pause(transfer.id) },
                        onCancel = { viewModel.cancel(transfer.id) },
                        actionsFocusable = keyboard.current == rows.indexOf(transfer),
                        modifier = Modifier.keyboardCollectionItem(keyboard, rows.indexOf(transfer))
                    )
                }

                transferSection("paused", pausedTitle, state.paused, state.pausedTotal) { transfer ->
                    TransferRowCard(
                        transfer = transfer,
                        onClick = { viewModel.openPreview(transfer) },
                        primaryIcon = Icons.Rounded.PlayArrow,
                        primaryLabel = stringResource(Res.string.common_resume),
                        onPrimary = { viewModel.resume(transfer.id) },
                        onCancel = { viewModel.cancel(transfer.id) },
                        actionsFocusable = keyboard.current == rows.indexOf(transfer),
                        modifier = Modifier.keyboardCollectionItem(keyboard, rows.indexOf(transfer))
                    )
                }

                transferSection("failed", failedTitle, state.failed, state.failedTotal) { transfer ->
                    TransferRowCard(
                        transfer = transfer,
                        onClick = { viewModel.openPreview(transfer) },
                        primaryIcon = Icons.Rounded.Refresh,
                        primaryLabel = stringResource(Res.string.common_retry),
                        onPrimary = { viewModel.retry(transfer.id) },
                        onCancel = { viewModel.cancel(transfer.id) },
                        actionsFocusable = keyboard.current == rows.indexOf(transfer),
                        modifier = Modifier.keyboardCollectionItem(keyboard, rows.indexOf(transfer))
                    )
                }

                transferSection("finished", finishedTitle, state.completed, state.completedTotal) { transfer ->
                    TransferRowCard(
                        transfer = transfer,
                        onClick = { viewModel.openPreview(transfer) },
                        modifier = Modifier.keyboardCollectionItem(keyboard, rows.indexOf(transfer))
                    )
                }
            }
        }
        }

        BottomBarSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(safeBottom)
                .padding(bottom = LocalBottomBarInset.current + 12.dp)
        )
    }
}

private fun LazyListScope.transferSection(
    sectionKey: String,
    title: String,
    transfers: List<TransferTask>,
    total: Int,
    content: @Composable (TransferTask) -> Unit
) {
    if (transfers.isEmpty()) return
    item(key = "header-$sectionKey") {
        ArzhivaSectionHeader(
            title = title,
            modifier = Modifier
                .padding(top = 6.dp)
                .semantics { heading() }
        )
    }
    items(transfers, key = { "$sectionKey-${it.id}" }) { transfer ->
        content(transfer)
    }
    val hidden = total - transfers.size
    if (hidden > 0) {
        item(key = "more-$sectionKey") {
            Text(
                text = pluralStringResource(Res.plurals.transfers_more_queued, hidden, hidden),
                style = MaterialTheme.typography.bodySmall,
                color = LocalArzhivaPalette.current.inkSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun failedSectionTitle(failed: List<TransferTask>): String {
    val uploads = failed.count {
        it.type == TransferType.UPLOAD || it.type == TransferType.BACKUP
    }
    return when {
        failed.isEmpty() -> stringResource(Res.string.transfers_failed)
        uploads == failed.size -> stringResource(Res.string.transfers_failed_uploads)
        uploads == 0 -> stringResource(Res.string.transfers_failed_downloads)
        else -> stringResource(Res.string.transfers_failed_transfers)
    }
}

@Composable
private fun transferRate(transfer: TransferTask): String {
    val stage = transfer.stage
    if (stage != null) {
        return stringResource(
            when (stage) {
                TransferStage.SEALING -> Res.string.transfer_stage_sealing
                TransferStage.JOINING -> Res.string.transfer_stage_joining
                TransferStage.VERIFYING -> Res.string.transfer_stage_verifying
            }
        )
    }
    if (transfer.state != TransferState.RUNNING || transfer.speedBytesPerSecond <= 0) return ""
    val speed = Formatters.speed(transfer.speedBytesPerSecond)
    val eta = transfer.etaSeconds?.let { Formatters.eta(it) } ?: return speed
    return "$speed · $eta"
}

@Composable
private fun TransferRowCard(
    transfer: TransferTask,
    onClick: (() -> Unit)? = null,
    primaryIcon: ImageVector? = null,
    primaryLabel: String? = null,
    onPrimary: (() -> Unit)? = null,
    onCancel: (() -> Unit)? = null,
    actionsFocusable: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    val actions = Modifier.focusProperties { canFocus = actionsFocusable }
    val telemetry = remember(transfer.transferredBytes, transfer.sizeBytes, transfer.speedBytesPerSecond) {
        TransferTelemetry.snapshot(
            transferredBytes = transfer.transferredBytes,
            totalBytes = transfer.sizeBytes,
            speedBytesPerSecond = transfer.speedBytesPerSecond
        )
    }

    val variant = when (transfer.state) {
        TransferState.RUNNING -> ArzhivaGlassVariant.ELEVATED
        TransferState.FAILED -> ArzhivaGlassVariant.DANGER_TINTED
        else -> ArzhivaGlassVariant.SOLID
    }

    ArzhivaGlassSurface(
        variant = variant,
        shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
        accentBorder = transfer.state == TransferState.RUNNING,
        onClick = if (transfer.fileId != null) onClick else null,
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TransferThumbnail(transfer = transfer)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = transfer.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (telemetry.isMultipart) {
                            ArzhivaBadgeChip(
                                text = stringResource(Res.string.tr_part_of, telemetry.currentPart, telemetry.partCount),
                                tone = ArzhivaTone.AMBER,
                                forceLtrText = true
                            )
                        }
                    }
                    Text(
                        text = buildString {
                            append(
                                when (transfer.type) {
                                    TransferType.UPLOAD -> stringResource(Res.string.transfer_type_upload)
                                    TransferType.DOWNLOAD -> stringResource(Res.string.transfer_type_download)
                                    TransferType.BACKUP -> stringResource(Res.string.transfer_type_backup)
                                    TransferType.RESTORE -> stringResource(Res.string.transfer_type_restore)
                                }
                            )
                            append(" · ")
                            append(Formatters.bytes(transfer.sizeBytes))
                            transfer.errorMessage?.let {
                                append(" · ")
                                append(it)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = if (transfer.state == TransferState.FAILED) {
                            palette.statusDanger
                        } else {
                            palette.inkSecondary
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (primaryIcon != null && onPrimary != null) {
                    ArzhivaGlassIconButton(
                        icon = primaryIcon,
                        contentDescription = primaryLabel,
                        onClick = onPrimary,
                        tone = if (transfer.state == TransferState.FAILED) ArzhivaTone.DANGER else ArzhivaTone.TEAL,
                        modifier = actions
                    )
                }
                if (onCancel != null) {
                    ArzhivaGlassIconButton(
                        icon = Icons.Rounded.Cancel,
                        contentDescription = if (transfer.state.isTerminal) {
                            stringResource(Res.string.common_dismiss)
                        } else {
                            stringResource(Res.string.common_cancel)
                        },
                        onClick = onCancel,
                        modifier = actions
                    )
                }
                if (transfer.fileId != null && primaryIcon == null && onCancel == null) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = palette.inkTertiary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (transfer.state == TransferState.RUNNING || transfer.state == TransferState.PAUSED) {
                Spacer(Modifier.height(10.dp))
                ArzhivaProgressTrack(
                    progress = transfer.progress,
                    color = if (transfer.state == TransferState.RUNNING) {
                        palette.telemetryCobalt
                    } else {
                        palette.vaultAmber
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${Formatters.percent(transfer.progress)} · ${Formatters.bytes(transfer.transferredBytes)} / ${Formatters.bytes(transfer.sizeBytes)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = transferRate(transfer),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.inkPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun LocalSendTransferCard(
    item: LocalSendTransferItem,
    onCancel: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val progress = if (item.totalBytes > 0L) {
        (item.transferredBytes.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val tone = when (item.status) {
        LocalSendTransferStatus.COMPLETED -> ArzhivaTone.SUCCESS
        LocalSendTransferStatus.FAILED, LocalSendTransferStatus.DECLINED, LocalSendTransferStatus.CANCELLED -> ArzhivaTone.DANGER
        LocalSendTransferStatus.TRANSFERRING -> ArzhivaTone.TEAL
        else -> ArzhivaTone.COBALT
    }
    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.SOLID,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.fileNames.joinToString(", ").ifBlank { "LocalSend Batch" },
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${if (item.isIncoming) "From" else "To"} ${item.peerAlias} · ${Formatters.bytes(item.transferredBytes)} / ${Formatters.bytes(item.totalBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                ArzhivaBadgeChip(
                    text = item.status.name,
                    tone = tone,
                    forceLtrText = true
                )
                if (item.status == LocalSendTransferStatus.TRANSFERRING ||
                    item.status == LocalSendTransferStatus.PREPARING ||
                    item.status == LocalSendTransferStatus.AWAITING_APPROVAL
                ) {
                    Spacer(Modifier.width(6.dp))
                    ArzhivaGlassIconButton(
                        icon = Icons.Rounded.Cancel,
                        contentDescription = stringResource(Res.string.common_cancel),
                        tone = ArzhivaTone.DANGER,
                        onClick = onCancel
                    )
                }
            }
            if (item.status == LocalSendTransferStatus.TRANSFERRING) {
                ArzhivaProgressTrack(
                    progress = progress,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item.errorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.statusDanger
                )
            }
        }
    }
}
