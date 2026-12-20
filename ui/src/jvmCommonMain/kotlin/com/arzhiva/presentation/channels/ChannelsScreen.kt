package com.arzhiva.presentation.channels

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.KeyboardArrowRight
import com.arzhiva.presentation.designsystem.icons.filled.Add
import com.arzhiva.presentation.designsystem.icons.filled.AddAPhoto
import com.arzhiva.presentation.designsystem.icons.filled.Check
import com.arzhiva.presentation.designsystem.icons.filled.CleaningServices
import com.arzhiva.presentation.designsystem.icons.filled.Cloud
import com.arzhiva.presentation.designsystem.icons.filled.CloudQueue
import com.arzhiva.presentation.designsystem.icons.filled.CloudSync
import com.arzhiva.presentation.designsystem.icons.filled.ContentCopy
import com.arzhiva.presentation.designsystem.icons.filled.Delete
import com.arzhiva.presentation.designsystem.icons.filled.DriveFileRenameOutline
import com.arzhiva.presentation.designsystem.icons.filled.FolderOpen
import com.arzhiva.presentation.designsystem.icons.filled.Lock
import com.arzhiva.presentation.designsystem.icons.filled.MoreVert
import com.arzhiva.presentation.designsystem.icons.filled.QrCodeScanner
import com.arzhiva.presentation.designsystem.icons.filled.Refresh
import com.arzhiva.presentation.designsystem.icons.filled.Storage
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
import androidx.compose.ui.graphics.Color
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
import com.arzhiva.domain.insights.StorageInsights
import com.arzhiva.domain.model.DriveChannel
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource
import com.arzhiva.domain.webdav.LocalWebDavState
import com.arzhiva.presentation.common.CollectSnackbarMessages
import com.arzhiva.presentation.common.Formatters
import com.arzhiva.presentation.common.UiText
import com.arzhiva.presentation.common.resolve
import com.arzhiva.presentation.components.menu.ActionMenu
import com.arzhiva.presentation.components.menu.BottomBarSnackbarHost
import com.arzhiva.presentation.components.menu.ChannelAvatar
import com.arzhiva.presentation.components.collection.CollectionShortcuts
import com.arzhiva.presentation.components.pointer.FocusRingHost
import com.arzhiva.presentation.components.menu.MenuAction
import com.arzhiva.presentation.components.pointer.dpadExit
import com.arzhiva.presentation.components.collection.keyboardCollection
import com.arzhiva.presentation.components.collection.keyboardCollectionItem
import com.arzhiva.presentation.components.collection.rememberKeyboardCollection
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.pairing.ShareDevicePairingDialog
import com.arzhiva.resources.nav_sync_phone_pc
import com.arzhiva.presentation.designsystem.ArzhivaAmbientCanvas
import com.arzhiva.presentation.designsystem.ArzhivaBadgeChip
import com.arzhiva.presentation.designsystem.ArzhivaEmptyState
import com.arzhiva.presentation.designsystem.ArzhivaGlassDialog
import com.arzhiva.presentation.designsystem.ArzhivaGlassIconButton
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassSwitch
import com.arzhiva.presentation.designsystem.ArzhivaGlassTextField
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaInlineBanner
import com.arzhiva.presentation.designsystem.ArzhivaPrimaryButton
import com.arzhiva.presentation.designsystem.ArzhivaProgressTrack
import com.arzhiva.presentation.designsystem.ArzhivaResponsiveContainer
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSectionHeader
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.designsystem.ArzhivaStatTile
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.designsystem.ArzhivaTopBar
import com.arzhiva.presentation.designsystem.ArzhivaViewportClass
import com.arzhiva.presentation.designsystem.arzhivaBackdropBlur
import com.arzhiva.presentation.designsystem.rememberArzhivaViewportClass
import com.arzhiva.presentation.components.qr.QrCode
import com.arzhiva.presentation.navigation.LocalBottomBarInset
import com.arzhiva.presentation.platform.picker.LocalImagePicker
import com.arzhiva.presentation.platform.picker.PickResult
import com.arzhiva.presentation.platform.system.LocalPlatformCapabilities
import com.arzhiva.presentation.platform.system.LocalSystemScreens
import com.arzhiva.resources.Res
import com.arzhiva.resources.channels_change_picture
import com.arzhiva.resources.channels_create_one_arzhiva_store
import com.arzhiva.resources.channels_creates_private_channel_account
import com.arzhiva.resources.channels_delete_confirm_hint
import com.arzhiva.resources.channels_delete_message
import com.arzhiva.resources.channels_delete_telegram
import com.arzhiva.resources.channels_delete_title
import com.arzhiva.resources.channels_drive_actions
import com.arzhiva.resources.channels_drive_name
import com.arzhiva.resources.channels_encrypted_files
import com.arzhiva.resources.channels_look_drives
import com.arzhiva.resources.channels_new_drive
import com.arzhiva.resources.channels_no_drives_yet
import com.arzhiva.resources.channels_open_drive
import com.arzhiva.resources.channels_rename_drive
import com.arzhiva.resources.channels_renames_channel_telegram_well
import com.arzhiva.resources.common_back
import com.arzhiva.resources.common_cancel
import com.arzhiva.resources.common_create
import com.arzhiva.resources.common_delete_forever
import com.arzhiva.resources.common_rename
import com.arzhiva.resources.common_storage_channels
import com.arzhiva.resources.error_image_unreadable
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import com.arzhiva.presentation.common.CloudStorageUsage
import com.arzhiva.presentation.common.localizedDisplayName
import com.arzhiva.presentation.common.localizedLabel
import com.arzhiva.resources.ch_active_prefix
import com.arzhiva.resources.ch_add_vault_btn
import com.arzhiva.resources.ch_connected_clouds_empty
import com.arzhiva.resources.ch_connected_clouds_subtitle
import com.arzhiva.resources.ch_connected_clouds_title
import com.arzhiva.resources.ch_device_cloud_empty
import com.arzhiva.resources.ch_device_cloud_subtitle
import com.arzhiva.resources.ch_device_cloud_title
import com.arzhiva.resources.ch_device_section_subtitle
import com.arzhiva.resources.ch_device_section_title
import com.arzhiva.resources.ch_device_source_subtitle
import com.arzhiva.resources.ch_duplicates
import com.arzhiva.resources.ch_free_bytes
import com.arzhiva.resources.ch_free_bytes_device
import com.arzhiva.resources.ch_free_local_title
import com.arzhiva.resources.ch_health_encrypted
import com.arzhiva.resources.ch_health_mirrors_subtitle
import com.arzhiva.resources.ch_health_mirrors_title
import com.arzhiva.resources.ch_health_multipart
import com.arzhiva.resources.ch_health_reclaimable
import com.arzhiva.resources.ch_large_files
import com.arzhiva.resources.ch_overview_clouds_count
import com.arzhiva.resources.ch_overview_clouds_none
import com.arzhiva.resources.ch_overview_title
import com.arzhiva.resources.ch_protected_files
import com.arzhiva.resources.ch_provider_connected_pill
import com.arzhiva.resources.ch_quick_connect_subtitle
import com.arzhiva.resources.ch_quick_connect_title
import com.arzhiva.resources.ch_rename_source
import com.arzhiva.resources.ch_rename_source_desc
import com.arzhiva.resources.ch_storage_health_subtitle
import com.arzhiva.resources.ch_storage_health_title
import com.arzhiva.resources.ch_subtitle
import com.arzhiva.resources.ch_tg_not_connected
import com.arzhiva.resources.ch_tg_not_connected_desc
import com.arzhiva.resources.ch_tg_vaults_title
import com.arzhiva.resources.common_add_cloud
import com.arzhiva.resources.common_browse_files
import com.arzhiva.resources.common_connect_telegram
import com.arzhiva.resources.common_free_space
import com.arzhiva.resources.common_open
import com.arzhiva.resources.ch_open_drive
import com.arzhiva.resources.ch_open_in_files
import com.arzhiva.resources.ch_set_as_default
import com.arzhiva.resources.common_active
import com.arzhiva.resources.common_default
import com.arzhiva.resources.home_cloud_free_remaining
import com.arzhiva.resources.home_cloud_used_of_total
import com.arzhiva.resources.home_clouds_cd
import com.arzhiva.resources.provider_google_drive
import com.arzhiva.resources.src_gdrive_subtitle
import com.arzhiva.resources.src_local_subtitle
import com.arzhiva.resources.src_local_title
import com.arzhiva.resources.src_remove_source
import com.arzhiva.resources.src_s3_subtitle
import com.arzhiva.resources.src_s3_title
import com.arzhiva.resources.src_sftp_subtitle
import com.arzhiva.resources.src_sftp_title
import com.arzhiva.resources.src_smb_subtitle
import com.arzhiva.resources.src_smb_title
import com.arzhiva.resources.src_source_options
import com.arzhiva.resources.src_telegram_subtitle
import com.arzhiva.resources.src_telegram_title
import com.arzhiva.resources.src_webdav_subtitle
import com.arzhiva.resources.src_webdav_title
import com.arzhiva.resources.nav_clouds_and_drives

@Composable
fun ChannelsScreen(
    onBack: () -> Unit,
    onOpenSource: (String) -> Unit = {},
    onConnectTelegram: () -> Unit = {},
    viewModel: ChannelsViewModel = koinViewModel()
) {
    val palette = LocalArzhivaPalette.current
    val capabilities = LocalPlatformCapabilities.current
    val systemScreens = LocalSystemScreens.current
    val viewport = rememberArzhivaViewportClass()
    val sources by viewModel.sources.collectAsStateWithLifecycle()
    val channels by viewModel.channels.collectAsStateWithLifecycle()
    val isTelegramConfigured by viewModel.isTelegramConfigured.collectAsStateWithLifecycle()
    val working by viewModel.working.collectAsStateWithLifecycle()
    val insights by viewModel.storageInsights.collectAsStateWithLifecycle()
    val cloudQuotas by viewModel.cloudQuotas.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val cloudSources = remember(sources) {
        sources.filter { it.type != StorageProviderType.TELEGRAM && it.type != StorageProviderType.LOCAL }
    }
    val localSources = remember(sources) {
        sources.filter { it.type == StorageProviderType.LOCAL }
    }
    val hasTelegramSource = remember(isTelegramConfigured, sources, channels) {
        isTelegramConfigured && (channels.isNotEmpty() || sources.any { it.type == StorageProviderType.TELEGRAM })
    }
    val activeChannel = remember(isTelegramConfigured, channels) {
        if (isTelegramConfigured) channels.firstOrNull { it.isActive } ?: channels.firstOrNull()
        else null
    }
    val primaryNonTelegram = remember(cloudSources, localSources) {
        (cloudSources + localSources).firstOrNull { it.isDefault }
            ?: cloudSources.firstOrNull()
            ?: localSources.firstOrNull()
    }
    val activeBrowseSourceId = remember(activeChannel, primaryNonTelegram) {
        activeChannel?.let { "tg:${it.chatId}" } ?: primaryNonTelegram?.id ?: "local:device"
    }
    val totalKnownCloudBytes = remember(isTelegramConfigured, channels, cloudQuotas) {
        val tgBytes = if (isTelegramConfigured) channels.sumOf { it.storedBytes } else 0L
        tgBytes + cloudQuotas.values.sumOf { it.usedBytes }
    }
    val totalConnectedCloudCount = cloudSources.size + (if (isTelegramConfigured) channels.size else 0)

    var showCreate by remember { mutableStateOf(false) }
    var showAddSource by remember { mutableStateOf(false) }
    var showPairDialog by remember { mutableStateOf(false) }
    var addSourceInitialType by remember { mutableStateOf<StorageProviderType?>(null) }
    var confirmFreeSpace by remember { mutableStateOf(false) }
    var renameSourceTarget by remember { mutableStateOf<StorageSource?>(null) }
    var renameTarget by remember { mutableStateOf<DriveChannel?>(null) }
    var deleteTarget by remember { mutableStateOf<DriveChannel?>(null) }
    var pictureTarget by remember { mutableStateOf<DriveChannel?>(null) }
    val imagePicker = LocalImagePicker.current

    CollectSnackbarMessages(viewModel.messages, snackbarHostState)

    val listState = rememberLazyListState()
    val hasModalOpen = showCreate || showAddSource || showPairDialog || confirmFreeSpace || renameSourceTarget != null ||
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
                title = stringResource(
                    if (viewport == ArzhivaViewportClass.COMPACT) Res.string.home_clouds_cd
                    else Res.string.nav_clouds_and_drives
                ),
                subtitle = stringResource(Res.string.ch_subtitle),
                onBack = onBack,
                backContentDescription = stringResource(Res.string.common_back),
                actions = {
                    ArzhivaGlassIconButton(
                        icon = Icons.Filled.QrCodeScanner,
                        contentDescription = stringResource(Res.string.nav_sync_phone_pc),
                        onClick = { showPairDialog = true }
                    )
                    ArzhivaGlassIconButton(
                        icon = Icons.Filled.Refresh,
                        contentDescription = stringResource(Res.string.channels_look_drives),
                        onClick = viewModel::refresh
                    )
                    if (viewport != ArzhivaViewportClass.COMPACT) {
                        ArzhivaPrimaryButton(
                            text = stringResource(Res.string.common_add_cloud),
                            icon = Icons.Filled.Add,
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
                            MultiCloudOverviewCard(
                                connectedCloudCount = totalConnectedCloudCount,
                                totalKnownUsedBytes = totalKnownCloudBytes,
                                reclaimableMirrorBytes = insights.reclaimableLocalMirrorBytes,
                                isWide = isWide,
                                onAddCloud = {
                                    addSourceInitialType = null
                                    showAddSource = true
                                },
                                onBrowseActive = { onOpenSource(activeBrowseSourceId) },
                                onFreeSpace = { confirmFreeSpace = true }
                            )
                        }

                        // Section 1: Connected Clouds (equal-weight for Google Drive, S3, WebDAV, SMB, SFTP & Telegram Vaults)
                        item(key = "connected-clouds-header") {
                            ArzhivaSectionHeader(
                                title = stringResource(Res.string.ch_connected_clouds_title),
                                subtitle = stringResource(Res.string.ch_connected_clouds_subtitle),
                                trailing = if (hasTelegramSource) {
                                    {
                                        ArzhivaSecondaryButton(
                                            text = stringResource(Res.string.ch_add_vault_btn),
                                            onClick = { showCreate = true }
                                        )
                                    }
                                } else {
                                    null
                                },
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }

                        if (cloudSources.isEmpty() && (!isTelegramConfigured || channels.isEmpty())) {
                            item(key = "connected-clouds-empty") {
                                ArzhivaGlassSurface(
                                    variant = ArzhivaGlassVariant.SOLID,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = stringResource(Res.string.ch_connected_clouds_empty),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        } else {
                            if (isWide && cloudSources.size > 1) {
                                itemsIndexed(
                                    cloudSources.chunked(2),
                                    key = { _, pair -> "cloud-row:${pair.first().id}" }
                                ) { _, pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        pair.forEach { source ->
                                            StorageSourceRow(
                                                source = source,
                                                quota = cloudQuotas[source.id],
                                                onOpen = { onOpenSource(source.id) },
                                                onSetDefault = { viewModel.setDefaultSource(source.id) },
                                                onRename = { renameSourceTarget = source },
                                                onRemove = { viewModel.removeSource(source.id) },
                                                canRemove = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            } else {
                                itemsIndexed(cloudSources, key = { _, it -> "cloud:${it.id}" }) { _, source ->
                                    StorageSourceRow(
                                        source = source,
                                        quota = cloudQuotas[source.id],
                                        onOpen = { onOpenSource(source.id) },
                                        onSetDefault = { viewModel.setDefaultSource(source.id) },
                                        onRename = { renameSourceTarget = source },
                                        onRemove = { viewModel.removeSource(source.id) },
                                        canRemove = true
                                    )
                                }
                            }

                            if (isTelegramConfigured && channels.isNotEmpty()) {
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
                        }

                        // Section 2: Quick-Connect Cloud Catalog (equal visual grid)
                        item(key = "quick-connect-header") {
                            ArzhivaSectionHeader(
                                title = stringResource(Res.string.ch_quick_connect_title),
                                subtitle = stringResource(Res.string.ch_quick_connect_subtitle),
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }

                        item(key = "quick-connect-grid") {
                            QuickConnectProviderCatalog(
                                isWide = isWide,
                                connectedTypes = cloudSources.map { it.type }.toSet() +
                                    if (isTelegramConfigured && channels.isNotEmpty()) setOf(StorageProviderType.TELEGRAM) else emptySet(),
                                onSelectProvider = { type ->
                                    when (type) {
                                        StorageProviderType.TELEGRAM -> {
                                            if (hasTelegramSource) showCreate = true
                                            else onConnectTelegram()
                                        }
                                        else -> {
                                            addSourceInitialType = type
                                            showAddSource = true
                                        }
                                    }
                                }
                            )
                        }

                        // Section 3: Device Storage & System Integration
                        item(key = "device-header") {
                            ArzhivaSectionHeader(
                                title = stringResource(Res.string.ch_device_section_title),
                                subtitle = stringResource(Res.string.ch_device_section_subtitle),
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }

                        if (isWide && localSources.size > 1) {
                            itemsIndexed(
                                localSources.chunked(2),
                                key = { _, pair -> "local-row:${pair.first().id}" }
                            ) { _, pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    pair.forEach { source ->
                                        StorageSourceRow(
                                            source = source,
                                            quota = null,
                                            onOpen = { onOpenSource(source.id) },
                                            onSetDefault = { viewModel.setDefaultSource(source.id) },
                                            onRename = { renameSourceTarget = source },
                                            onRemove = { viewModel.removeSource(source.id) },
                                            canRemove = source.id != "local:device",
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        } else {
                            itemsIndexed(localSources, key = { _, it -> "local:${it.id}" }) { _, source ->
                                StorageSourceRow(
                                    source = source,
                                    quota = null,
                                    onOpen = { onOpenSource(source.id) },
                                    onSetDefault = { viewModel.setDefaultSource(source.id) },
                                    onRename = { renameSourceTarget = source },
                                    onRemove = { viewModel.removeSource(source.id) },
                                    canRemove = source.id != "local:device"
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

    if (showPairDialog) {
        ShareDevicePairingDialog(
            onDismiss = { showPairDialog = false },
            onOpenSignIn = onConnectTelegram
        )
    }

    if (showAddSource) {
        AddSourceDialog(
            initialType = addSourceInitialType,
            onConnectTelegram = {
                showAddSource = false
                addSourceInitialType = null
                onConnectTelegram()
            },
            onTestConnection = viewModel::testSourceConnection,
            onSave = { source, secretJson ->
                showAddSource = false
                addSourceInitialType = null
                viewModel.addOrUpdateSource(source, secretJson)
            },
            onDismiss = {
                showAddSource = false
                addSourceInitialType = null
            }
        )
    }

    renameSourceTarget?.let { source ->
        ChannelNameDialog(
            title = stringResource(Res.string.ch_rename_source),
            description = stringResource(Res.string.ch_rename_source_desc),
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
            title = stringResource(Res.string.ch_free_local_title),
            subtitle = "${paths.size} verified file(s) already mirrored to cloud/NAS (${Formatters.bytes(insights.reclaimableLocalMirrorBytes)}) will be removed from local device storage only.",
            actions = {
                ArzhivaSecondaryButton(
                    text = stringResource(Res.string.common_cancel),
                    onClick = { confirmFreeSpace = false }
                )
                Spacer(Modifier.width(10.dp))
                ArzhivaPrimaryButton(
                    text = stringResource(Res.string.common_free_space),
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
private fun MultiCloudOverviewCard(
    connectedCloudCount: Int,
    totalKnownUsedBytes: Long,
    reclaimableMirrorBytes: Long,
    isWide: Boolean,
    onAddCloud: () -> Unit,
    onBrowseActive: () -> Unit,
    onFreeSpace: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val summaryText = when {
        connectedCloudCount == 0 -> stringResource(Res.string.ch_overview_clouds_none)
        totalKnownUsedBytes > 0L -> "${stringResource(Res.string.ch_overview_clouds_count, connectedCloudCount)} · \u2066${Formatters.bytes(totalKnownUsedBytes)}\u2069"
        else -> stringResource(Res.string.ch_overview_clouds_count, connectedCloudCount)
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
                        .size(46.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(palette.accentSubtle),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudQueue,
                        contentDescription = null,
                        tint = palette.accentPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.ch_overview_title),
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
                        ArzhivaPrimaryButton(
                            text = stringResource(Res.string.common_add_cloud),
                            icon = Icons.Filled.Add,
                            onClick = onAddCloud
                        )
                        ArzhivaSecondaryButton(
                            text = stringResource(Res.string.common_browse_files),
                            icon = Icons.Filled.FolderOpen,
                            onClick = onBrowseActive
                        )
                        if (reclaimableMirrorBytes > 0L) {
                            ArzhivaSecondaryButton(
                                text = stringResource(Res.string.ch_free_bytes, Formatters.bytes(reclaimableMirrorBytes)),
                                icon = Icons.Filled.CleaningServices,
                                tone = ArzhivaTone.AMBER,
                                onClick = onFreeSpace
                            )
                        }
                    }
                }
            }
            if (!isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ArzhivaPrimaryButton(
                        text = stringResource(Res.string.common_add_cloud),
                        icon = Icons.Filled.Add,
                        onClick = onAddCloud,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier.weight(1.38f)
                    )
                    ArzhivaSecondaryButton(
                        text = stringResource(Res.string.common_browse_files),
                        icon = Icons.Filled.FolderOpen,
                        onClick = onBrowseActive,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (reclaimableMirrorBytes > 0L) {
                    ArzhivaSecondaryButton(
                        text = stringResource(Res.string.ch_free_bytes_device, Formatters.bytes(reclaimableMirrorBytes)),
                        icon = Icons.Filled.CleaningServices,
                        tone = ArzhivaTone.AMBER,
                        onClick = onFreeSpace,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

private data class CatalogProviderItem(
    val type: StorageProviderType,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color,
    val bg: Color
)

@Composable
private fun QuickConnectProviderCatalog(
    isWide: Boolean,
    connectedTypes: Set<StorageProviderType>,
    onSelectProvider: (StorageProviderType) -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val items = listOf(
        CatalogProviderItem(
            type = StorageProviderType.GOOGLE_DRIVE,
            title = stringResource(Res.string.provider_google_drive),
            subtitle = stringResource(Res.string.src_gdrive_subtitle),
            icon = Icons.Filled.Cloud,
            tint = palette.telemetryCobalt,
            bg = palette.telemetryCobaltSubtle
        ),
        CatalogProviderItem(
            type = StorageProviderType.TELEGRAM,
            title = stringResource(Res.string.src_telegram_title),
            subtitle = stringResource(Res.string.src_telegram_subtitle),
            icon = Icons.Filled.CloudQueue,
            tint = palette.accentPrimary,
            bg = palette.accentSubtle
        ),
        CatalogProviderItem(
            type = StorageProviderType.S3,
            title = stringResource(Res.string.src_s3_title),
            subtitle = stringResource(Res.string.src_s3_subtitle),
            icon = Icons.Filled.Storage,
            tint = palette.vaultAmber,
            bg = palette.vaultAmberSubtle
        ),
        CatalogProviderItem(
            type = StorageProviderType.WEBDAV,
            title = stringResource(Res.string.src_webdav_title),
            subtitle = stringResource(Res.string.src_webdav_subtitle),
            icon = Icons.Filled.CloudSync,
            tint = palette.statusSuccess,
            bg = palette.statusSuccessSubtle
        ),
        CatalogProviderItem(
            type = StorageProviderType.SMB,
            title = stringResource(Res.string.src_smb_title),
            subtitle = stringResource(Res.string.src_smb_subtitle),
            icon = Icons.Filled.Storage,
            tint = palette.vaultAmber,
            bg = palette.vaultAmberSubtle
        ),
        CatalogProviderItem(
            type = StorageProviderType.SFTP,
            title = stringResource(Res.string.src_sftp_title),
            subtitle = stringResource(Res.string.src_sftp_subtitle),
            icon = Icons.Filled.Lock,
            tint = palette.accentPrimary,
            bg = palette.accentSubtle
        ),
        CatalogProviderItem(
            type = StorageProviderType.LOCAL,
            title = stringResource(Res.string.src_local_title),
            subtitle = stringResource(Res.string.src_local_subtitle),
            icon = Icons.Filled.FolderOpen,
            tint = palette.inkSecondary,
            bg = palette.surfaceOverlay
        )
    )
    val columns = if (isWide) 3 else 2
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(columns).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { item ->
                    val isConnected = item.type in connectedTypes
                    ArzhivaGlassSurface(
                        variant = if (isConnected) ArzhivaGlassVariant.TINTED else ArzhivaGlassVariant.ELEVATED,
                        shape = RoundedCornerShape(14.dp),
                        accentBorder = isConnected,
                        onClick = { onSelectProvider(item.type) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(item.bg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = null,
                                        tint = item.tint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (isConnected) {
                                    ArzhivaBadgeChip(
                                        text = stringResource(Res.string.ch_provider_connected_pill),
                                        tone = ArzhivaTone.TEAL
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = null,
                                        tint = palette.inkTertiary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                repeat(columns - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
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
            title = stringResource(Res.string.ch_storage_health_title),
            subtitle = stringResource(Res.string.ch_storage_health_subtitle)
        )
        if (isWide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ArzhivaStatTile(
                    label = stringResource(Res.string.ch_duplicates),
                    value = insights.duplicateGroups.size.toString(),
                    caption = stringResource(Res.string.ch_health_reclaimable, Formatters.bytes(insights.reclaimableDuplicateBytes)),
                    tone = if (insights.duplicateGroups.isEmpty()) ArzhivaTone.TEAL else ArzhivaTone.AMBER,
                    modifier = Modifier.weight(1f)
                )
                ArzhivaStatTile(
                    label = stringResource(Res.string.ch_large_files),
                    value = insights.largeFilesCount.toString(),
                    caption = stringResource(Res.string.ch_health_multipart, insights.multiPartVaultFiles),
                    tone = ArzhivaTone.COBALT,
                    modifier = Modifier.weight(1f)
                )
                ArzhivaStatTile(
                    label = stringResource(Res.string.ch_protected_files),
                    value = insights.hashVerifiedFiles.toString(),
                    caption = stringResource(Res.string.ch_health_encrypted, insights.encryptedFiles),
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
                        label = stringResource(Res.string.ch_duplicates),
                        value = insights.duplicateGroups.size.toString(),
                        caption = stringResource(Res.string.ch_health_reclaimable, Formatters.bytes(insights.reclaimableDuplicateBytes)),
                        tone = if (insights.duplicateGroups.isEmpty()) ArzhivaTone.TEAL else ArzhivaTone.AMBER,
                        modifier = Modifier.weight(1f)
                    )
                    ArzhivaStatTile(
                        label = stringResource(Res.string.ch_large_files),
                        value = insights.largeFilesCount.toString(),
                        caption = stringResource(Res.string.ch_health_multipart, insights.multiPartVaultFiles),
                        tone = ArzhivaTone.COBALT,
                        modifier = Modifier.weight(1f)
                    )
                }
                ArzhivaStatTile(
                    label = stringResource(Res.string.ch_protected_files),
                    value = insights.hashVerifiedFiles.toString(),
                    caption = stringResource(Res.string.ch_health_encrypted, insights.encryptedFiles),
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
                            text = stringResource(Res.string.ch_health_mirrors_title, insights.crossSourceMirrors.size),
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = stringResource(Res.string.ch_health_mirrors_subtitle, Formatters.bytes(insights.reclaimableLocalMirrorBytes)),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    ArzhivaSecondaryButton(
                        text = stringResource(Res.string.ch_free_local_title),
                        tone = ArzhivaTone.AMBER,
                        onClick = onFreeUpLocalSpace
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
                label = stringResource(Res.string.common_browse_files),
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
                            text = stringResource(Res.string.common_active),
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
                    contentDescription = stringResource(Res.string.ch_open_drive),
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
private fun StorageSourceRow(
    source: StorageSource,
    quota: CloudStorageUsage? = null,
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
        StorageProviderType.GOOGLE_DRIVE -> Triple(Icons.Filled.Cloud, palette.telemetryCobalt, palette.telemetryCobaltSubtle)
        StorageProviderType.S3 -> Triple(Icons.Filled.Storage, palette.vaultAmber, palette.vaultAmberSubtle)
        StorageProviderType.WEBDAV -> Triple(Icons.Filled.CloudSync, palette.statusSuccess, palette.statusSuccessSubtle)
        StorageProviderType.SMB -> Triple(Icons.Filled.Storage, palette.vaultAmber, palette.vaultAmberSubtle)
        StorageProviderType.SFTP -> Triple(Icons.Filled.Lock, palette.accentPrimary, palette.accentSubtle)
        else -> Triple(Icons.Filled.CloudQueue, palette.inkSecondary, palette.surfaceOverlay)
    }

    val actions = buildList {
        add(
            MenuAction(
                label = stringResource(Res.string.ch_open_in_files),
                icon = Icons.Filled.FolderOpen,
                emphasized = true,
                onClick = onOpen
            )
        )
        if (!source.isDefault) {
            add(
                MenuAction(
                    label = stringResource(Res.string.ch_set_as_default),
                    icon = Icons.Filled.Check,
                    onClick = onSetDefault
                )
            )
        }
        add(
            MenuAction(
                label = stringResource(Res.string.common_rename),
                icon = Icons.Filled.DriveFileRenameOutline,
                onClick = onRename
            )
        )
        if (canRemove) {
            add(
                MenuAction(
                    label = stringResource(Res.string.src_remove_source),
                    icon = Icons.Filled.Delete,
                    destructive = true,
                    onClick = onRemove
                )
            )
        }
    }

    val providerLabel = source.type.localizedLabel()
    val deviceSubtitle = stringResource(Res.string.ch_device_source_subtitle)
    val freeRemainingSubtitle = if (quota != null && quota.hasQuota) {
        stringResource(Res.string.home_cloud_free_remaining, Formatters.bytes(quota.freeBytes))
    } else null
    val locationSubtitle = remember(source, providerLabel, deviceSubtitle, freeRemainingSubtitle) {
        when {
            source.id == "local:device" -> deviceSubtitle
            freeRemainingSubtitle != null -> "$providerLabel · $freeRemainingSubtitle"
            else -> listOfNotNull(
                providerLabel,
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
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
                            text = source.localizedDisplayName(),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (source.isDefault) {
                            ArzhivaBadgeChip(
                                text = stringResource(Res.string.common_default),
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

                if (quota != null && quota.hasQuota) {
                    ArzhivaBadgeChip(
                        text = stringResource(
                            Res.string.home_cloud_used_of_total,
                            Formatters.bytes(quota.usedBytes),
                            Formatters.bytes(quota.totalBytes)
                        ),
                        tone = if (quota.usedFraction > 0.9f) ArzhivaTone.DANGER else ArzhivaTone.COBALT,
                        forceLtrText = true
                    )
                }

                Box {
                    ArzhivaGlassIconButton(
                        icon = Icons.Filled.MoreVert,
                        contentDescription = stringResource(Res.string.src_source_options),
                        onClick = { showMenu = true }
                    )
                    ActionMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        actions = actions
                    )
                }
            }
            if (quota != null && quota.hasQuota) {
                ArzhivaProgressTrack(
                    progress = quota.usedFraction,
                    color = if (quota.usedFraction > 0.9f) palette.statusDanger else iconTint
                )
            }
        }
    }
}
