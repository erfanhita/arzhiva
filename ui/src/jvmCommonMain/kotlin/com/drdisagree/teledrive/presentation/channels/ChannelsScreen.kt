package com.drdisagree.teledrive.presentation.channels

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.automirrored.filled.KeyboardArrowRight
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Add
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.AddAPhoto
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Check
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.CleaningServices
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Cloud
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.CloudQueue
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.CloudSync
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.ContentCopy
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Delete
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.DriveFileRenameOutline
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.FolderOpen
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Lock
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.MoreVert
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Refresh
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.domain.insights.StorageInsights
import com.drdisagree.teledrive.domain.model.DriveChannel
import com.drdisagree.teledrive.domain.storage.StorageProviderType
import com.drdisagree.teledrive.domain.storage.StorageSource
import com.drdisagree.teledrive.domain.webdav.LocalWebDavState
import com.drdisagree.teledrive.presentation.common.CollectSnackbarMessages
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.common.UiText
import com.drdisagree.teledrive.presentation.common.resolve
import com.drdisagree.teledrive.presentation.components.menu.ActionMenu
import com.drdisagree.teledrive.presentation.components.menu.BottomBarSnackbarHost
import com.drdisagree.teledrive.presentation.components.menu.ChannelAvatar
import com.drdisagree.teledrive.presentation.components.collection.CollectionShortcuts
import com.drdisagree.teledrive.presentation.components.pointer.FocusRingHost
import com.drdisagree.teledrive.presentation.components.menu.MenuAction
import com.drdisagree.teledrive.presentation.components.pointer.dpadExit
import com.drdisagree.teledrive.presentation.components.collection.keyboardCollection
import com.drdisagree.teledrive.presentation.components.collection.keyboardCollectionItem
import com.drdisagree.teledrive.presentation.components.collection.rememberKeyboardCollection
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaAmbientCanvas
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaBadgeChip
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaEmptyState
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassDialog
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassIconButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassTextField
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaPrimaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaProgressTrack
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaResponsiveContainer
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSecondaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSectionHeader
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaStatTile
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTone
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTopBar
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaViewportClass
import com.drdisagree.teledrive.presentation.designsystem.arzhivaBackdropBlur
import com.drdisagree.teledrive.presentation.designsystem.rememberArzhivaViewportClass
import com.drdisagree.teledrive.presentation.navigation.LocalBottomBarInset
import com.drdisagree.teledrive.presentation.platform.picker.LocalImagePicker
import com.drdisagree.teledrive.presentation.platform.picker.PickResult
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.channels_change_picture
import com.drdisagree.teledrive.resources.channels_create_one_arzhiva_store
import com.drdisagree.teledrive.resources.channels_creates_private_channel_account
import com.drdisagree.teledrive.resources.channels_delete_confirm_hint
import com.drdisagree.teledrive.resources.channels_delete_message
import com.drdisagree.teledrive.resources.channels_delete_telegram
import com.drdisagree.teledrive.resources.channels_delete_title
import com.drdisagree.teledrive.resources.channels_drive_actions
import com.drdisagree.teledrive.resources.channels_drive_name
import com.drdisagree.teledrive.resources.channels_encrypted_files
import com.drdisagree.teledrive.resources.channels_look_drives
import com.drdisagree.teledrive.resources.channels_new_drive
import com.drdisagree.teledrive.resources.channels_no_drives_yet
import com.drdisagree.teledrive.resources.channels_open_drive
import com.drdisagree.teledrive.resources.channels_rename_drive
import com.drdisagree.teledrive.resources.channels_renames_channel_telegram_well
import com.drdisagree.teledrive.resources.common_back
import com.drdisagree.teledrive.resources.common_cancel
import com.drdisagree.teledrive.resources.common_create
import com.drdisagree.teledrive.resources.common_delete_forever
import com.drdisagree.teledrive.resources.common_rename
import com.drdisagree.teledrive.resources.common_storage_channels
import com.drdisagree.teledrive.resources.error_image_unreadable
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ChannelsScreen(
    onBack: () -> Unit,
    onOpenSource: (String) -> Unit = {},
    onConnectTelegram: () -> Unit = {},
    viewModel: ChannelsViewModel = koinViewModel()
) {
    val palette = LocalArzhivaPalette.current
    val viewport = rememberArzhivaViewportClass()
    val sources by viewModel.sources.collectAsStateWithLifecycle()
    val channels by viewModel.channels.collectAsStateWithLifecycle()
    val working by viewModel.working.collectAsStateWithLifecycle()
    val insights by viewModel.storageInsights.collectAsStateWithLifecycle()
    val webDav by viewModel.webDavState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val deviceAndCloudSources = remember(sources) {
        sources.filter { it.type != StorageProviderType.TELEGRAM }
    }
    val hasTelegramSource = remember(sources, channels) {
        channels.isNotEmpty() || sources.any { it.type == StorageProviderType.TELEGRAM }
    }
    val activeChannel = remember(channels) { channels.firstOrNull { it.isActive } ?: channels.firstOrNull() }
    val primaryNonTelegram = remember(deviceAndCloudSources) {
        deviceAndCloudSources.firstOrNull { it.isDefault } ?: deviceAndCloudSources.firstOrNull()
    }
    val activeBrowseSourceId = remember(activeChannel, primaryNonTelegram) {
        activeChannel?.let { "tg:${it.chatId}" } ?: primaryNonTelegram?.id ?: "local:device"
    }
    val activeSummaryName = remember(activeChannel, primaryNonTelegram) {
        activeChannel?.displayName ?: primaryNonTelegram?.displayName ?: "This Device"
    }

    var showCreate by remember { mutableStateOf(false) }
    var showAddSource by remember { mutableStateOf(false) }
    var confirmFreeSpace by remember { mutableStateOf(false) }
    var renameSourceTarget by remember { mutableStateOf<StorageSource?>(null) }
    var renameTarget by remember { mutableStateOf<DriveChannel?>(null) }
    var deleteTarget by remember { mutableStateOf<DriveChannel?>(null) }
    var pictureTarget by remember { mutableStateOf<DriveChannel?>(null) }
    val imagePicker = LocalImagePicker.current

    CollectSnackbarMessages(viewModel.messages, snackbarHostState)

    val listState = rememberLazyListState()
    val hasModalOpen = showCreate || showAddSource || confirmFreeSpace || renameSourceTarget != null ||
        renameTarget != null || deleteTarget != null || pictureTarget != null
    val safeBottom = WindowInsets.navigationBars.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
    )
    val bottomClearance = LocalBottomBarInset.current + 28.dp

    ArzhivaAmbientCanvas(
        modifier = Modifier
            .fillMaxSize()
            .arzhivaBackdropBlur(active = hasModalOpen)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ArzhivaTopBar(
                title = "Clouds & Drives",
                subtitle = "Manage your device, vaults & cloud accounts",
                onBack = onBack,
                backContentDescription = stringResource(Res.string.common_back),
                actions = {
                    ArzhivaGlassIconButton(
                        icon = Icons.Filled.Refresh,
                        contentDescription = stringResource(Res.string.channels_look_drives),
                        onClick = viewModel::refresh
                    )
                    if (viewport != ArzhivaViewportClass.COMPACT) {
                        ArzhivaPrimaryButton(
                            text = "Add Cloud",
                            icon = Icons.Filled.Add,
                            onClick = { showAddSource = true }
                        )
                    } else {
                        ArzhivaGlassIconButton(
                            icon = Icons.Filled.Add,
                            contentDescription = "Add Cloud",
                            tone = ArzhivaTone.TEAL,
                            onClick = { showAddSource = true }
                        )
                    }
                }
            )

            val keyboard = rememberKeyboardCollection(listState)
            val shortcuts = CollectionShortcuts(
                onDelete = { index ->
                    if (channels.size > 1) channels.getOrNull(index)?.let { deleteTarget = it }
                },
                onRename = { index -> channels.getOrNull(index)?.let { renameTarget = it } },
                onBack = onBack
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .windowInsetsPadding(safeBottom)
            ) {
                ArzhivaResponsiveContainer(
                    maxWidth = ArzhivaSpacing.MaxContentWidth,
                    modifier = Modifier.fillMaxSize()
                ) { isWide ->
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .keyboardCollection(keyboard, channels.size, shortcuts),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 14.dp,
                            bottom = bottomClearance
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        working?.let { label ->
                            item(key = "working-banner") {
                                ArzhivaGlassSurface(
                                    variant = ArzhivaGlassVariant.TINTED,
                                    accentBorder = true,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = label.resolve(),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = palette.accentPrimary
                                        )
                                        ArzhivaProgressTrack(
                                            progress = null,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "storage-overview") {
                            StorageOverviewCard(
                                activeName = activeSummaryName,
                                deviceCloudCount = deviceAndCloudSources.size,
                                telegramVaultCount = channels.size,
                                reclaimableMirrorBytes = insights.reclaimableLocalMirrorBytes,
                                isWide = isWide,
                                onBrowseActive = { onOpenSource(activeBrowseSourceId) },
                                onFreeSpace = { confirmFreeSpace = true }
                            )
                        }

                        item(key = "sources-header") {
                            ArzhivaSectionHeader(
                                title = "Device & Cloud Drives",
                                subtitle = "Phone, computer folders, S3, WebDAV, NAS & SFTP",
                                modifier = Modifier.padding(top = 10.dp)
                            )
                        }

                        if (deviceAndCloudSources.isEmpty()) {
                            item(key = "sources-empty") {
                                ArzhivaGlassSurface(
                                    variant = ArzhivaGlassVariant.SOLID,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Add a Local folder, S3 / Cloudflare R2 / Backblaze B2 bucket, WebDAV, Home NAS (SMB), or SFTP server.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        } else if (isWide && deviceAndCloudSources.size > 1) {
                            itemsIndexed(
                                deviceAndCloudSources.chunked(2),
                                key = { _, pair -> "src-row:${pair.first().id}" }
                            ) { _, pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    pair.forEach { source ->
                                        StorageSourceRow(
                                            source = source,
                                            onOpen = { onOpenSource(source.id) },
                                            onSetDefault = { viewModel.setDefaultSource(source.id) },
                                            onRename = { renameSourceTarget = source },
                                            onRemove = { viewModel.removeSource(source.id) },
                                            canRemove = source.id != "local:device",
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        } else {
                            itemsIndexed(deviceAndCloudSources, key = { _, it -> "src:${it.id}" }) { _, source ->
                                StorageSourceRow(
                                    source = source,
                                    onOpen = { onOpenSource(source.id) },
                                    onSetDefault = { viewModel.setDefaultSource(source.id) },
                                    onRename = { renameSourceTarget = source },
                                    onRemove = { viewModel.removeSource(source.id) },
                                    canRemove = source.id != "local:device"
                                )
                            }
                        }

                        item(key = "vaults-header") {
                            ArzhivaSectionHeader(
                                title = "Telegram Private Vaults",
                                subtitle = if (hasTelegramSource) {
                                    "Tap a vault to make it active or browse its files"
                                } else {
                                    "Optional unlimited private encrypted vaults"
                                },
                                trailing = if (hasTelegramSource) {
                                    {
                                        ArzhivaSecondaryButton(
                                            text = stringResource(Res.string.channels_new_drive),
                                            onClick = { showCreate = true }
                                        )
                                    }
                                } else {
                                    null
                                },
                                modifier = Modifier.padding(top = 10.dp)
                            )
                        }

                        if (channels.isEmpty()) {
                            item(key = "empty-vaults") {
                                if (hasTelegramSource) {
                                    ArzhivaEmptyState(
                                        icon = Icons.Filled.CloudQueue,
                                        title = stringResource(Res.string.channels_no_drives_yet),
                                        description = stringResource(Res.string.channels_create_one_arzhiva_store),
                                        actionLabel = stringResource(Res.string.channels_new_drive),
                                        onAction = { showCreate = true }
                                    )
                                } else {
                                    ArzhivaGlassSurface(
                                        variant = ArzhivaGlassVariant.TINTED,
                                        accentBorder = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(ArzhivaSpacing.RadiusCard))
                                            .clickable(role = Role.Button, onClick = onConnectTelegram)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(44.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(palette.telemetryCobaltSubtle),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.CloudQueue,
                                                        contentDescription = null,
                                                        tint = palette.telemetryCobalt,
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                }
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = "Telegram Cloud Not Connected",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = palette.inkPrimary
                                                    )
                                                    Text(
                                                        text = "Connect Telegram anytime for unlimited encrypted vaults. Your local & NAS drives already work offline.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = palette.inkSecondary
                                                    )
                                                }
                                                if (isWide) {
                                                    ArzhivaSecondaryButton(
                                                        text = "Connect Telegram",
                                                        tone = ArzhivaTone.COBALT,
                                                        onClick = onConnectTelegram
                                                    )
                                                }
                                            }
                                            if (!isWide) {
                                                ArzhivaSecondaryButton(
                                                    text = "Connect Telegram",
                                                    tone = ArzhivaTone.COBALT,
                                                    onClick = onConnectTelegram,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            itemsIndexed(channels, key = { _, it -> it.chatId }) { index, channel ->
                                ChannelRow(
                                    channel = channel,
                                    isWide = isWide,
                                    onOpen = { viewModel.switchTo(channel.chatId) },
                                    onBrowse = { onOpenSource("tg:${channel.chatId}") },
                                    onRename = { renameTarget = channel },
                                    onChangePicture = { pictureTarget = channel },
                                    onDelete = { deleteTarget = channel },
                                    canDelete = channels.size > 1,
                                    actionsFocusable = keyboard.current == index,
                                    modifier = Modifier
                                        .keyboardCollectionItem(keyboard, index)
                                        .animateItem()
                                )
                            }
                        }

                        item(key = "insights-section") {
                            StorageInsightsCard(
                                insights = insights,
                                isWide = isWide,
                                onFreeUpLocalSpace = { confirmFreeSpace = true }
                            )
                        }

                        if (webDav.supported) {
                            item(key = "webdav-section") {
                                LocalWebDavCard(
                                    state = webDav,
                                    isWide = isWide,
                                    onStart = viewModel::startWebDav,
                                    onStop = viewModel::stopWebDav,
                                    onRegenerateToken = viewModel::regenerateWebDavToken,
                                    onCopied = {
                                        viewModel.notify(UiText.Plain("Local WebDAV URL copied to clipboard"))
                                    }
                                )
                            }
                        }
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

    if (showAddSource) {
        AddSourceDialog(
            onConnectTelegram = onConnectTelegram,
            onTestConnection = viewModel::testSourceConnection,
            onSave = { source, secretJson ->
                showAddSource = false
                viewModel.addOrUpdateSource(source, secretJson)
            },
            onDismiss = { showAddSource = false }
        )
    }

    renameSourceTarget?.let { source ->
        ChannelNameDialog(
            title = "Rename Source",
            description = "Update how this storage source appears in Arzhiva",
            confirmLabel = stringResource(Res.string.common_rename),
            initialValue = source.displayName,
            onConfirm = { newName ->
                renameSourceTarget = null
                viewModel.renameSource(source.id, newName)
            },
            onDismiss = { renameSourceTarget = null }
        )
    }

    if (showCreate) {
        ChannelNameDialog(
            title = stringResource(Res.string.channels_new_drive),
            description = stringResource(Res.string.channels_creates_private_channel_account),
            confirmLabel = stringResource(Res.string.common_create),
            onConfirm = { label ->
                showCreate = false
                viewModel.create(label)
            },
            onDismiss = { showCreate = false }
        )
    }

    renameTarget?.let { channel ->
        ChannelNameDialog(
            title = stringResource(Res.string.channels_rename_drive),
            description = stringResource(Res.string.channels_renames_channel_telegram_well),
            confirmLabel = stringResource(Res.string.common_rename),
            initialValue = channel.label,
            onConfirm = { label ->
                renameTarget = null
                viewModel.rename(channel.chatId, label)
            },
            onDismiss = { renameTarget = null }
        )
    }

    pictureTarget?.let { channel ->
        DrivePictureDialog(
            hasPicture = channel.photoPath != null,
            onPreset = { pixels, size ->
                pictureTarget = null
                viewModel.setPresetPicture(channel.chatId, pixels, size)
            },
            onChooseImage = {
                pictureTarget = null
                imagePicker.pick { result ->
                    when (result) {
                        is PickResult.Picked -> viewModel.setPicture(channel.chatId, result.path)
                        is PickResult.Unreadable -> viewModel.notify(
                            UiText.Resource(Res.string.error_image_unreadable)
                        )
                        is PickResult.Canceled -> Unit
                    }
                }
            },
            onRemove = {
                pictureTarget = null
                viewModel.removePicture(channel.chatId)
            },
            onDismiss = { pictureTarget = null }
        )
    }

    deleteTarget?.let { channel ->
        DeleteChannelDialog(
            channel = channel,
            onConfirm = {
                deleteTarget = null
                viewModel.deleteRemotely(channel.chatId)
            },
            onDismiss = { deleteTarget = null }
        )
    }

    if (confirmFreeSpace && insights.crossSourceMirrors.isNotEmpty()) {
        val paths = insights.crossSourceMirrors.flatMap { it.localPaths }.distinct()
        ArzhivaGlassDialog(
            onDismissRequest = { confirmFreeSpace = false },
            title = "Free Up Local Space",
            subtitle = "${paths.size} verified file(s) already mirrored to cloud/NAS (${Formatters.bytes(insights.reclaimableLocalMirrorBytes)}) will be removed from local device storage only.",
            actions = {
                ArzhivaSecondaryButton(
                    text = stringResource(Res.string.common_cancel),
                    onClick = { confirmFreeSpace = false }
                )
                Spacer(Modifier.width(10.dp))
                ArzhivaPrimaryButton(
                    text = "Free Up Space",
                    enabled = paths.isNotEmpty(),
                    onClick = {
                        confirmFreeSpace = false
                        viewModel.freeUpLocalMirrors(paths)
                    }
                )
            }
        ) {
            Text(
                text = insights.crossSourceMirrors.take(5).joinToString("\n") {
                    "• ${it.displayName} (${it.cloudSourceNames.joinToString(", ")})"
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary
            )
        }
    }
}

@Composable
private fun StorageOverviewCard(
    activeName: String,
    deviceCloudCount: Int,
    telegramVaultCount: Int,
    reclaimableMirrorBytes: Long,
    isWide: Boolean,
    onBrowseActive: () -> Unit,
    onFreeSpace: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val summaryText = buildString {
        append(if (deviceCloudCount == 1) "1 drive ready" else "$deviceCloudCount drives ready")
        if (telegramVaultCount > 0) {
            append(" · ")
            append(if (telegramVaultCount == 1) "1 Telegram vault" else "$telegramVaultCount Telegram vaults")
        }
    }
    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.FROSTED,
        shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.accentSubtle),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Storage,
                        contentDescription = null,
                        tint = palette.accentPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Active: $activeName",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isWide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ArzhivaSecondaryButton(
                            text = "Browse Files",
                            icon = Icons.Filled.FolderOpen,
                            onClick = onBrowseActive
                        )
                        if (reclaimableMirrorBytes > 0L) {
                            ArzhivaSecondaryButton(
                                text = "Free ${Formatters.bytes(reclaimableMirrorBytes)}",
                                icon = Icons.Filled.CleaningServices,
                                tone = ArzhivaTone.AMBER,
                                onClick = onFreeSpace
                            )
                        }
                    }
                } else {
                    ArzhivaSecondaryButton(
                        text = "Open",
                        onClick = onBrowseActive
                    )
                }
            }
            if (!isWide && reclaimableMirrorBytes > 0L) {
                ArzhivaSecondaryButton(
                    text = "Free ${Formatters.bytes(reclaimableMirrorBytes)} on Device",
                    icon = Icons.Filled.CleaningServices,
                    tone = ArzhivaTone.AMBER,
                    onClick = onFreeSpace,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun StorageInsightsCard(
    insights: StorageInsights,
    isWide: Boolean,
    onFreeUpLocalSpace: () -> Unit = {}
) {
    val palette = LocalArzhivaPalette.current
    Column(
        modifier = Modifier.padding(top = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ArzhivaSectionHeader(
            title = "Storage Health",
            subtitle = "Deduplication, large transfers & encryption status"
        )
        if (isWide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ArzhivaStatTile(
                    label = "Duplicates",
                    value = insights.duplicateGroups.size.toString(),
                    caption = Formatters.bytes(insights.reclaimableDuplicateBytes) + " reclaimable",
                    tone = if (insights.duplicateGroups.isEmpty()) ArzhivaTone.TEAL else ArzhivaTone.AMBER,
                    modifier = Modifier.weight(1f)
                )
                ArzhivaStatTile(
                    label = "Large Files",
                    value = insights.largeFilesCount.toString(),
                    caption = "${insights.multiPartVaultFiles} multi-part",
                    tone = ArzhivaTone.COBALT,
                    modifier = Modifier.weight(1f)
                )
                ArzhivaStatTile(
                    label = "Protected Files",
                    value = insights.hashVerifiedFiles.toString(),
                    caption = "${insights.encryptedFiles} encrypted",
                    tone = ArzhivaTone.NEUTRAL,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArzhivaStatTile(
                        label = "Duplicates",
                        value = insights.duplicateGroups.size.toString(),
                        caption = Formatters.bytes(insights.reclaimableDuplicateBytes) + " reclaimable",
                        tone = if (insights.duplicateGroups.isEmpty()) ArzhivaTone.TEAL else ArzhivaTone.AMBER,
                        modifier = Modifier.weight(1f)
                    )
                    ArzhivaStatTile(
                        label = "Large Files",
                        value = insights.largeFilesCount.toString(),
                        caption = "${insights.multiPartVaultFiles} multi-part",
                        tone = ArzhivaTone.COBALT,
                        modifier = Modifier.weight(1f)
                    )
                }
                ArzhivaStatTile(
                    label = "Protected Files",
                    value = insights.hashVerifiedFiles.toString(),
                    caption = "${insights.encryptedFiles} encrypted vault items",
                    tone = ArzhivaTone.NEUTRAL,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        if (insights.crossSourceMirrors.isNotEmpty()) {
            ArzhivaGlassSurface(
                variant = ArzhivaGlassVariant.TINTED,
                accentBorder = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${insights.crossSourceMirrors.size} Cloud-Verified Local Mirror(s)",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "${Formatters.bytes(insights.reclaimableLocalMirrorBytes)} safely mirrored in remote vaults",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    ArzhivaSecondaryButton(
                        text = "Free Up Local Space",
                        tone = ArzhivaTone.AMBER,
                        onClick = onFreeUpLocalSpace
                    )
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun LocalWebDavCard(
    state: LocalWebDavState,
    isWide: Boolean,
    onStart: (Int) -> Unit,
    onStop: () -> Unit,
    onRegenerateToken: () -> Unit,
    onCopied: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val clipboard = LocalClipboardManager.current
    var portInput by remember(state.port) { mutableStateOf(state.port.toString()) }

    Column(
        modifier = Modifier.padding(top = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ArzhivaSectionHeader(
            title = "Local WebDAV Server",
            subtitle = "Mount your active vault on 127.0.0.1 in your computer file manager"
        )
        ArzhivaGlassSurface(
            variant = if (state.running) ArzhivaGlassVariant.TINTED else ArzhivaGlassVariant.SOLID,
            accentBorder = state.running,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "Local Network Access (127.0.0.1)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "Open folders & cached files from Windows Explorer, Finder, or Linux Files in read-only mode.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                    ArzhivaBadgeChip(
                        text = if (state.running) "Running" else "Off",
                        tone = if (state.running) ArzhivaTone.TEAL else ArzhivaTone.NEUTRAL
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Port (1024-65535)",
                        style = MaterialTheme.typography.labelMedium,
                        color = LocalArzhivaPalette.current.inkSecondary,
                        fontWeight = FontWeight.Medium
                    )
                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ArzhivaGlassTextField(
                                value = portInput,
                                onValueChange = { if (it.length <= 5 && it.all(Char::isDigit)) portInput = it },
                                placeholder = "8085",
                                label = null,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                forceLtrInput = true,
                                modifier = Modifier.width(132.dp)
                            )
                            if (state.running) {
                                ArzhivaSecondaryButton(
                                    text = "Stop",
                                    tone = ArzhivaTone.DANGER,
                                    onClick = onStop
                                )
                                ArzhivaSecondaryButton(
                                    text = "Rotate Token",
                                    onClick = onRegenerateToken
                                )
                            } else {
                                ArzhivaPrimaryButton(
                                    text = "Start WebDAV",
                                    onClick = { onStart(portInput.toIntOrNull() ?: LocalWebDavState.DEFAULT_PORT) }
                                )
                            }
                        }
                    } else {
                        ArzhivaGlassTextField(
                            value = portInput,
                            onValueChange = { if (it.length <= 5 && it.all(Char::isDigit)) portInput = it },
                            placeholder = "8085",
                            label = null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            forceLtrInput = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (state.running) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ArzhivaSecondaryButton(
                                    text = "Stop",
                                    tone = ArzhivaTone.DANGER,
                                    onClick = onStop,
                                    modifier = Modifier.weight(1f)
                                )
                                ArzhivaSecondaryButton(
                                    text = "Rotate",
                                    onClick = onRegenerateToken,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        } else {
                            ArzhivaPrimaryButton(
                                text = "Start WebDAV",
                                onClick = { onStart(portInput.toIntOrNull() ?: LocalWebDavState.DEFAULT_PORT) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                state.endpointUrl?.let { url ->
                    ArzhivaGlassSurface(
                        variant = ArzhivaGlassVariant.ELEVATED,
                        shape = RoundedCornerShape(ArzhivaSpacing.RadiusControl),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = url,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.accentPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            ArzhivaSecondaryButton(
                                text = "Copy",
                                icon = Icons.Filled.ContentCopy,
                                onClick = {
                                    clipboard.setText(AnnotatedString(url))
                                    onCopied()
                                }
                            )
                        }
                    }
                }

                state.lastError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.statusDanger
                    )
                }
            }
        }
    }
}

@Composable
private fun ChannelRow(
    channel: DriveChannel,
    isWide: Boolean,
    onOpen: () -> Unit,
    onBrowse: () -> Unit,
    onRename: () -> Unit,
    onChangePicture: () -> Unit,
    onDelete: () -> Unit,
    canDelete: Boolean,
    actionsFocusable: Boolean,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    val palette = LocalArzhivaPalette.current
    val actions = buildList {
        add(
            MenuAction(
                label = "Browse Files",
                icon = Icons.Filled.FolderOpen,
                emphasized = true,
                onClick = {
                    if (!channel.isActive) onOpen()
                    onBrowse()
                }
            )
        )
        add(
            MenuAction(
                label = stringResource(Res.string.common_rename),
                icon = Icons.Filled.DriveFileRenameOutline,
                onClick = onRename
            )
        )
        add(
            MenuAction(
                label = stringResource(Res.string.channels_change_picture),
                icon = Icons.Filled.AddAPhoto,
                onClick = onChangePicture
            )
        )
        if (canDelete) {
            add(
                MenuAction(
                    label = stringResource(Res.string.channels_delete_telegram),
                    icon = Icons.Filled.Delete,
                    destructive = true,
                    onClick = onDelete
                )
            )
        }
    }

    ArzhivaGlassSurface(
        variant = if (channel.isActive) ArzhivaGlassVariant.TINTED else ArzhivaGlassVariant.SOLID,
        accentBorder = channel.isActive,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ArzhivaSpacing.RadiusCard))
            .clickable(
                role = Role.Button,
                onClick = if (channel.isActive) onBrowse else onOpen
            )
            .focusable(enabled = channel.isActive)
            .semantics { selected = channel.isActive }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            ChannelAvatar(channel = channel, size = 46.dp)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = channel.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (channel.isActive) {
                        ArzhivaBadgeChip(
                            text = "Active",
                            tone = ArzhivaTone.TEAL,
                            icon = Icons.Filled.Check
                        )
                    }
                }
                Text(
                    text = channelSubtitle(
                        channel,
                        encrypted = channel.lockedFiles.takeIf { it > 0 && channel.fileCount == 0 }
                            ?.let { pluralStringResource(Res.plurals.channels_encrypted_files, it, it) }
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isWide) {
                ArzhivaSecondaryButton(
                    text = if (channel.isActive) "Open" else "Use",
                    onClick = if (channel.isActive) onBrowse else onOpen
                )
            } else if (channel.isActive) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Open drive",
                    tint = palette.accentPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Box {
                ArzhivaGlassIconButton(
                    icon = Icons.Filled.MoreVert,
                    contentDescription = stringResource(Res.string.channels_drive_actions),
                    onClick = { showMenu = true },
                    modifier = Modifier.focusProperties { canFocus = actionsFocusable }
                )
                ActionMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    actions = actions
                )
            }
        }
    }
}

private fun channelSubtitle(channel: DriveChannel, encrypted: String?): String = buildString {
    val count = if (channel.isIndexed) channel.fileCount else channel.remoteFileCount
    if (encrypted != null) {
        append(encrypted)
    } else {
        append(if (count == 1) "1 file" else "$count files")
        if (channel.isIndexed) {
            append(" · ")
            append(Formatters.bytes(channel.storedBytes))
        } else {
            append(" · opens on first use")
        }
    }
    val activeFolders = channel.activeBackupFolders.size
    if (activeFolders > 0) {
        append(" · ")
        append(if (activeFolders == 1) "1 backup folder" else "$activeFolders backup folders")
    }
}

@Composable
private fun DeleteChannelDialog(
    channel: DriveChannel,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    var typed by remember { mutableStateOf("") }
    val matches = typed.trim().equals(channel.displayName, ignoreCase = true)

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.channels_delete_title, channel.displayName),
        subtitle = stringResource(
            Res.string.channels_delete_message,
            channel.fileCount,
            Formatters.bytes(channel.storedBytes)
        ),
        actions = {
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss
            )
            Spacer(Modifier.width(10.dp))
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_delete_forever),
                tone = ArzhivaTone.DANGER,
                enabled = matches,
                onClick = onConfirm
            )
        }
    ) {
        FocusRingHost {
            ArzhivaGlassTextField(
                value = typed,
                onValueChange = { typed = it },
                placeholder = "",
                label = stringResource(Res.string.channels_delete_confirm_hint, channel.displayName),
                isError = typed.isNotEmpty() && !matches,
                modifier = Modifier.fillMaxWidth().dpadExit()
            )
        }
    }
}

@Composable
private fun ChannelNameDialog(
    title: String,
    description: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    initialValue: String = ""
) {
    var label by remember { mutableStateOf(initialValue) }

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = title,
        subtitle = description,
        actions = {
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss
            )
            Spacer(Modifier.width(10.dp))
            ArzhivaPrimaryButton(
                text = confirmLabel,
                enabled = label.isNotBlank(),
                onClick = { onConfirm(label.trim()) }
            )
        }
    ) {
        FocusRingHost {
            ArzhivaGlassTextField(
                value = label,
                onValueChange = { label = it },
                placeholder = stringResource(Res.string.channels_drive_name),
                label = stringResource(Res.string.channels_drive_name),
                keyboardOptions = KeyboardOptions(),
                modifier = Modifier.fillMaxWidth().dpadExit()
            )
        }
    }
}

@Composable
private fun StorageSourceRow(
    source: StorageSource,
    onOpen: () -> Unit,
    onSetDefault: () -> Unit,
    onRename: () -> Unit,
    onRemove: () -> Unit,
    canRemove: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    var showMenu by remember { mutableStateOf(false) }

    val (providerIcon: ImageVector, iconTint, iconBg) = when (source.type) {
        StorageProviderType.LOCAL -> Triple(Icons.Filled.FolderOpen, palette.accentPrimary, palette.accentSubtle)
        StorageProviderType.S3 -> Triple(Icons.Filled.Cloud, palette.telemetryCobalt, palette.telemetryCobaltSubtle)
        StorageProviderType.WEBDAV -> Triple(Icons.Filled.CloudSync, palette.statusSuccess, palette.statusSuccessSubtle)
        StorageProviderType.SMB -> Triple(Icons.Filled.Storage, palette.vaultAmber, palette.vaultAmberSubtle)
        StorageProviderType.SFTP -> Triple(Icons.Filled.Lock, palette.accentPrimary, palette.accentSubtle)
        else -> Triple(Icons.Filled.CloudQueue, palette.inkSecondary, palette.surfaceOverlay)
    }

    val actions = buildList {
        add(
            MenuAction(
                label = "Open in Files",
                icon = Icons.Filled.FolderOpen,
                emphasized = true,
                onClick = onOpen
            )
        )
        if (!source.isDefault) {
            add(
                MenuAction(
                    label = "Set as Default",
                    icon = Icons.Filled.Check,
                    onClick = onSetDefault
                )
            )
        }
        add(
            MenuAction(
                label = "Rename",
                icon = Icons.Filled.DriveFileRenameOutline,
                onClick = onRename
            )
        )
        if (canRemove) {
            add(
                MenuAction(
                    label = "Remove Source",
                    icon = Icons.Filled.Delete,
                    destructive = true,
                    onClick = onRemove
                )
            )
        }
    }

    val locationSubtitle = remember(source) {
        when {
            source.id == "local:device" -> "Device storage, photos, PDFs & folders"
            else -> listOfNotNull(
                source.type.displayName,
                source.endpoint?.takeIf { it.isNotBlank() },
                source.rootPath?.takeIf { it.isNotBlank() }
            ).joinToString(" · ")
        }
    }

    ArzhivaGlassSurface(
        variant = if (source.isDefault) ArzhivaGlassVariant.TINTED else ArzhivaGlassVariant.SOLID,
        accentBorder = source.isDefault,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ArzhivaSpacing.RadiusCard))
            .clickable(role = Role.Button, onClick = onOpen)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = providerIcon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(21.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = source.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (source.isDefault) {
                        ArzhivaBadgeChip(
                            text = "Default",
                            tone = ArzhivaTone.TEAL
                        )
                    }
                }
                Text(
                    text = locationSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box {
                ArzhivaGlassIconButton(
                    icon = Icons.Filled.MoreVert,
                    contentDescription = "Source options",
                    onClick = { showMenu = true }
                )
                ActionMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    actions = actions
                )
            }
        }
    }
}
