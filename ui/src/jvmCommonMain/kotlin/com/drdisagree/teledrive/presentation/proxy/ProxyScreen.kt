package com.drdisagree.teledrive.presentation.proxy

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Add
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Bolt
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Check
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.CheckCircle
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.ContentPaste
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Delete
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Edit
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.ErrorOutline
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.MoreVert
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.NetworkCheck
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.VpnKey
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.core.telegram.ProxyLink
import com.drdisagree.teledrive.core.telegram.TelegramProxyType
import com.drdisagree.teledrive.domain.model.ProxyServer
import com.drdisagree.teledrive.presentation.common.CollectSnackbarMessages
import com.drdisagree.teledrive.presentation.common.imeTargetBottomInset
import com.drdisagree.teledrive.presentation.components.menu.ActionMenu
import com.drdisagree.teledrive.presentation.components.menu.BottomBarSnackbarHost
import com.drdisagree.teledrive.presentation.components.collection.CollectionShortcuts
import com.drdisagree.teledrive.presentation.components.dialog.ConfirmDialog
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
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaFilterChip
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassIconButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSheetSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSwitch
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassTextField
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaPrimaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaResponsiveContainer
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSecondaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSectionHeader
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSkeletonList
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTone
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTopBar
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaViewportClass
import com.drdisagree.teledrive.presentation.designsystem.arzhivaBackdropBlur
import com.drdisagree.teledrive.presentation.designsystem.rememberArzhivaViewportClass
import com.drdisagree.teledrive.presentation.navigation.LocalBottomBarInset
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_actions
import com.drdisagree.teledrive.resources.common_back
import com.drdisagree.teledrive.resources.common_cancel
import com.drdisagree.teledrive.resources.common_save
import com.drdisagree.teledrive.resources.proxy_add
import com.drdisagree.teledrive.resources.proxy_delete_action
import com.drdisagree.teledrive.resources.proxy_delete_message
import com.drdisagree.teledrive.resources.proxy_delete_title
import com.drdisagree.teledrive.resources.proxy_edit
import com.drdisagree.teledrive.resources.proxy_endpoint
import com.drdisagree.teledrive.resources.proxy_host
import com.drdisagree.teledrive.resources.proxy_import
import com.drdisagree.teledrive.resources.proxy_link
import com.drdisagree.teledrive.resources.proxy_name_optional
import com.drdisagree.teledrive.resources.proxy_none_saved
import com.drdisagree.teledrive.resources.proxy_none_saved_summary
import com.drdisagree.teledrive.resources.proxy_password_optional
import com.drdisagree.teledrive.resources.proxy_paste_link
import com.drdisagree.teledrive.resources.proxy_paste_link_summary
import com.drdisagree.teledrive.resources.proxy_port
import com.drdisagree.teledrive.resources.proxy_reachable
import com.drdisagree.teledrive.resources.proxy_route_needs_one
import com.drdisagree.teledrive.resources.proxy_route_off_summary
import com.drdisagree.teledrive.resources.proxy_route_on_summary
import com.drdisagree.teledrive.resources.proxy_route_through
import com.drdisagree.teledrive.resources.proxy_saved
import com.drdisagree.teledrive.resources.proxy_secret
import com.drdisagree.teledrive.resources.proxy_server_reachable
import com.drdisagree.teledrive.resources.proxy_test
import com.drdisagree.teledrive.resources.proxy_testing
import com.drdisagree.teledrive.resources.proxy_title
import com.drdisagree.teledrive.resources.proxy_type_http
import com.drdisagree.teledrive.resources.proxy_type_mtproto
import com.drdisagree.teledrive.resources.proxy_type_socks5
import com.drdisagree.teledrive.resources.proxy_unreachable
import com.drdisagree.teledrive.resources.proxy_username_optional
import java.util.UUID
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProxyScreen(
    onBack: () -> Unit,
    viewModel: ProxyViewModel = koinViewModel()
) {
    val palette = LocalArzhivaPalette.current
    val viewport = rememberArzhivaViewportClass()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var editing by remember { mutableStateOf<ProxyServer?>(null) }
    var editorOpen by remember { mutableStateOf(false) }
    var importOpen by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ProxyServer?>(null) }

    CollectSnackbarMessages(viewModel.messages, snackbarHostState)

    val listState = rememberLazyListState()
    val safeBottom = WindowInsets.navigationBars.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
    )
    val hasModalOpen = editorOpen || importOpen || pendingDelete != null
    val bottomClearance = LocalBottomBarInset.current + if (viewport == ArzhivaViewportClass.COMPACT) 88.dp else 28.dp

    ArzhivaAmbientCanvas(
        modifier = Modifier
            .fillMaxSize()
            .arzhivaBackdropBlur(active = hasModalOpen)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ArzhivaTopBar(
                title = stringResource(Res.string.proxy_title),
                subtitle = "MTProto, SOCKS5 & HTTP Tunneling",
                onBack = onBack,
                backContentDescription = stringResource(Res.string.common_back),
                actions = {
                    ArzhivaGlassIconButton(
                        icon = Icons.Filled.ContentPaste,
                        contentDescription = stringResource(Res.string.proxy_paste_link),
                        tone = ArzhivaTone.TEAL,
                        onClick = { importOpen = true }
                    )
                    if (viewport != ArzhivaViewportClass.COMPACT) {
                        ArzhivaPrimaryButton(
                            text = stringResource(Res.string.proxy_add),
                            icon = Icons.Filled.Add,
                            onClick = {
                                editing = null
                                editorOpen = true
                            }
                        )
                    }
                }
            )

            val proxyStart = 2
            val keyboard = rememberKeyboardCollection(listState) { it >= proxyStart }
            val shortcuts = CollectionShortcuts(
                onDelete = { index -> state.proxies.getOrNull(index - proxyStart)?.let { pendingDelete = it } },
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
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .keyboardCollection(keyboard, state.proxies.size, shortcuts),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 14.dp,
                            bottom = bottomClearance
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item(key = ROUTING_CARD_KEY) {
                            RoutingCard(
                                enabled = state.enabled,
                                hasProxies = state.proxies.isNotEmpty(),
                                onChange = viewModel::setEnabled,
                                modifier = Modifier.animateItem()
                            )
                        }
                        if (state.loading) {
                            item(key = "proxy-skeleton") {
                                ArzhivaSkeletonList(rows = 3, modifier = Modifier.padding(top = 6.dp))
                            }
                        } else if (state.proxies.isEmpty()) {
                            item(key = EMPTY_STATE_KEY) {
                                ArzhivaEmptyState(
                                    icon = Icons.Outlined.VpnKey,
                                    title = stringResource(Res.string.proxy_none_saved),
                                    description = stringResource(Res.string.proxy_none_saved_summary),
                                    actionLabel = stringResource(Res.string.proxy_add),
                                    onAction = {
                                        editing = null
                                        editorOpen = true
                                    },
                                    secondaryActionLabel = stringResource(Res.string.proxy_paste_link),
                                    onSecondaryAction = { importOpen = true },
                                    modifier = Modifier
                                        .animateItem()
                                        .padding(top = 10.dp)
                                )
                            }
                        } else {
                            item(key = LIST_HEADER_KEY) {
                                ArzhivaSectionHeader(
                                    title = stringResource(Res.string.proxy_saved),
                                    modifier = Modifier
                                        .animateItem()
                                        .padding(top = 8.dp)
                                )
                            }
                            itemsIndexed(state.proxies, key = { _, it -> it.id }) { index, proxy ->
                                ProxyCard(
                                    proxy = proxy,
                                    routing = state.enabled,
                                    reachability = state.reachability[proxy.id],
                                    actionsFocusable = keyboard.current == proxyStart + index,
                                    modifier = Modifier
                                        .keyboardCollectionItem(keyboard, proxyStart + index, index)
                                        .animateItem(),
                                    onSelect = { viewModel.select(proxy.id) },
                                    onTest = { viewModel.test(proxy) },
                                    onEdit = {
                                        editing = proxy
                                        editorOpen = true
                                    },
                                    onDelete = { pendingDelete = proxy }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (viewport == ArzhivaViewportClass.COMPACT) {
            ArzhivaPrimaryButton(
                text = stringResource(Res.string.proxy_add),
                icon = Icons.Filled.Add,
                onClick = {
                    editing = null
                    editorOpen = true
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(safeBottom)
                    .padding(end = 18.dp, bottom = LocalBottomBarInset.current + 16.dp)
            )
        }

        BottomBarSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(safeBottom)
                .padding(bottom = bottomClearance)
        )
    }

    if (editorOpen) {
        ProxyEditorSheet(
            original = editing,
            onSave = {
                editorOpen = false
                viewModel.save(it)
            },
            onDismiss = { editorOpen = false }
        )
    }

    if (importOpen) {
        ImportLinkSheet(
            onImport = {
                importOpen = false
                viewModel.importLink(it)
            },
            onDismiss = { importOpen = false }
        )
    }

    pendingDelete?.let { proxy ->
        ConfirmDialog(
            title = stringResource(Res.string.proxy_delete_title),
            message = stringResource(Res.string.proxy_delete_message, proxy.label),
            confirmLabel = stringResource(Res.string.proxy_delete_action),
            destructive = true,
            onConfirm = {
                pendingDelete = null
                viewModel.delete(proxy.id)
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun RoutingCard(
    enabled: Boolean,
    hasProxies: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    val shape = RoundedCornerShape(ArzhivaSpacing.RadiusSheet)
    ArzhivaGlassSurface(
        variant = if (enabled) ArzhivaGlassVariant.TINTED else ArzhivaGlassVariant.ELEVATED,
        shape = shape,
        accentBorder = enabled,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .toggleable(value = enabled, role = Role.Switch, onValueChange = onChange)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.proxy_route_through),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkPrimary
                )
                Spacer(Modifier.height(4.dp))
                val summary = when {
                    !hasProxies -> Res.string.proxy_route_needs_one
                    enabled -> Res.string.proxy_route_on_summary
                    else -> Res.string.proxy_route_off_summary
                }
                AnimatedContent(targetState = summary, label = SUMMARY_LABEL) { line ->
                    Text(
                        text = stringResource(line),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
            ArzhivaGlassSwitch(
                checked = enabled,
                onCheckedChange = { onChange(it) }
            )
        }
    }
}

@Composable
private fun ProxyCard(
    proxy: ProxyServer,
    routing: Boolean,
    reachability: ProxyReachability?,
    actionsFocusable: Boolean,
    modifier: Modifier = Modifier,
    onSelect: () -> Unit,
    onTest: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    var menuOpen by remember { mutableStateOf(false) }
    val inUse = proxy.isActive && routing
    val shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard)

    val actions = listOf(
        MenuAction(
            label = stringResource(Res.string.proxy_test),
            icon = Icons.Filled.NetworkCheck,
            onClick = onTest
        ),
        MenuAction(
            label = stringResource(Res.string.proxy_edit),
            icon = Icons.Filled.Edit,
            onClick = onEdit
        ),
        MenuAction(
            label = stringResource(Res.string.proxy_delete_action),
            icon = Icons.Filled.Delete,
            onClick = onDelete
        )
    )

    ArzhivaGlassSurface(
        variant = when {
            inUse -> ArzhivaGlassVariant.TINTED
            proxy.isActive -> ArzhivaGlassVariant.ELEVATED
            else -> ArzhivaGlassVariant.SOLID
        },
        shape = shape,
        accentBorder = inUse || proxy.isActive,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .selectable(selected = proxy.isActive, role = Role.RadioButton, onClick = onSelect)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (proxy.isActive) palette.accentPrimary else palette.surfaceOverlay)
                    .border(
                        width = 1.5.dp,
                        color = if (proxy.isActive) palette.accentPrimary else palette.borderStrong,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (proxy.isActive) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = palette.onAccentPrimary,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = proxy.label.ifBlank { proxy.host },
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    ArzhivaBadgeChip(
                        text = typeLabel(proxy.type),
                        tone = if (inUse) ArzhivaTone.TEAL else ArzhivaTone.NEUTRAL,
                        forceLtrText = true
                    )
                }
                Text(
                    text = stringResource(
                        Res.string.proxy_endpoint,
                        typeLabel(proxy.type),
                        proxy.host,
                        proxy.port
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                AnimatedContent(
                    targetState = reachability,
                    label = REACHABILITY_LABEL
                ) { state ->
                    if (state != null) ReachabilityLine(state)
                }
            }

            Spacer(Modifier.width(8.dp))

            Box {
                ArzhivaGlassIconButton(
                    icon = Icons.Filled.MoreVert,
                    contentDescription = stringResource(Res.string.common_actions),
                    onClick = { menuOpen = true },
                    modifier = Modifier.focusProperties { canFocus = actionsFocusable }
                )
                ActionMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    actions = actions
                )
            }
        }
    }
}

@Composable
private fun ReachabilityLine(reachability: ProxyReachability) {
    val palette = LocalArzhivaPalette.current
    val tint: Color = when (reachability) {
        ProxyReachability.TESTING -> palette.inkSecondary
        ProxyReachability.ANSWERED -> palette.accentPrimary
        ProxyReachability.REACHABLE -> palette.statusSuccess
        ProxyReachability.UNREACHABLE -> palette.statusDanger
    }
    Row(
        modifier = Modifier.padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when (reachability) {
            ProxyReachability.TESTING -> CircularProgressIndicator(
                color = palette.accentPrimary,
                strokeWidth = 2.dp,
                modifier = Modifier.size(15.dp)
            )
            ProxyReachability.ANSWERED -> Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(15.dp)
            )
            ProxyReachability.REACHABLE -> Icon(
                imageVector = Icons.Filled.Bolt,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(15.dp)
            )
            ProxyReachability.UNREACHABLE -> Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(15.dp)
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(
                when (reachability) {
                    ProxyReachability.TESTING -> Res.string.proxy_testing
                    ProxyReachability.ANSWERED -> Res.string.proxy_reachable
                    ProxyReachability.REACHABLE -> Res.string.proxy_server_reachable
                    ProxyReachability.UNREACHABLE -> Res.string.proxy_unreachable
                }
            ),
            style = MaterialTheme.typography.labelMedium,
            color = tint
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ProxyEditorSheet(
    original: ProxyServer?,
    onSave: (ProxyServer) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    var type by remember { mutableStateOf(original?.type ?: TelegramProxyType.SOCKS5) }
    var label by remember { mutableStateOf(original?.label.orEmpty()) }
    var host by remember { mutableStateOf(original?.host.orEmpty()) }
    var port by remember { mutableStateOf(original?.port?.toString().orEmpty()) }
    var username by remember { mutableStateOf(original?.username.orEmpty()) }
    var password by remember { mutableStateOf(original?.password.orEmpty()) }
    var secret by remember { mutableStateOf(original?.secret.orEmpty()) }

    val portNumber = port.toIntOrNull()
    val valid = host.isNotBlank() &&
        portNumber != null &&
        portNumber in ProxyLink.MIN_PORT..ProxyLink.MAX_PORT &&
        (type != TelegramProxyType.MTPROTO || secret.isNotBlank())

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = formSheetState(),
        containerColor = Color.Transparent,
        dragHandle = null,
        scrimColor = Color.Black.copy(alpha = 0.45f),
        contentWindowInsets = { SheetTopInset }
    ) {
        ArzhivaGlassSheetSurface {
            FocusRingHost {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = sheetBottomPadding() + 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(
                            if (original == null) Res.string.proxy_add else Res.string.proxy_edit
                        ),
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.inkPrimary
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TelegramProxyType.entries.forEach { option ->
                            ArzhivaFilterChip(
                                label = typeLabel(option),
                                selected = type == option,
                                onClick = { type = option }
                            )
                        }
                    }

                    ArzhivaGlassTextField(
                        value = label,
                        onValueChange = { label = it },
                        placeholder = stringResource(Res.string.proxy_name_optional),
                        label = stringResource(Res.string.proxy_name_optional),
                        modifier = Modifier.fillMaxWidth().dpadExit()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ArzhivaGlassTextField(
                            value = host,
                            onValueChange = { host = it.trim() },
                            placeholder = "proxy.example.com",
                            label = stringResource(Res.string.proxy_host),
                            forceLtrInput = true,
                            modifier = Modifier.weight(2f).dpadExit()
                        )
                        ArzhivaGlassTextField(
                            value = port,
                            onValueChange = { value -> port = value.filter { it.isDigit() } },
                            placeholder = "1080",
                            label = stringResource(Res.string.proxy_port),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            forceLtrInput = true,
                            modifier = Modifier.weight(1f).dpadExit()
                        )
                    }

                    AnimatedContent(
                        targetState = type == TelegramProxyType.MTPROTO,
                        label = CREDENTIALS_LABEL
                    ) { mtproto ->
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (mtproto) {
                                ArzhivaGlassTextField(
                                    value = secret,
                                    onValueChange = { secret = it.trim() },
                                    placeholder = stringResource(Res.string.proxy_secret),
                                    label = stringResource(Res.string.proxy_secret),
                                    forceLtrInput = true,
                                    modifier = Modifier.fillMaxWidth().dpadExit()
                                )
                            } else {
                                ArzhivaGlassTextField(
                                    value = username,
                                    onValueChange = { username = it },
                                    placeholder = stringResource(Res.string.proxy_username_optional),
                                    label = stringResource(Res.string.proxy_username_optional),
                                    forceLtrInput = true,
                                    modifier = Modifier.fillMaxWidth().dpadExit()
                                )
                                ArzhivaGlassTextField(
                                    value = password,
                                    onValueChange = { password = it },
                                    placeholder = stringResource(Res.string.proxy_password_optional),
                                    label = stringResource(Res.string.proxy_password_optional),
                                    forceLtrInput = true,
                                    modifier = Modifier.fillMaxWidth().dpadExit()
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ArzhivaSecondaryButton(
                            text = stringResource(Res.string.common_cancel),
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f)
                        )
                        ArzhivaPrimaryButton(
                            text = stringResource(Res.string.common_save),
                            enabled = valid,
                            onClick = {
                                val resolvedPort = portNumber ?: return@ArzhivaPrimaryButton
                                onSave(
                                    ProxyServer(
                                        id = original?.id ?: UUID.randomUUID().toString(),
                                        label = label.trim().ifBlank { host.trim() },
                                        type = type,
                                        host = host.trim(),
                                        port = resolvedPort,
                                        username = username.takeIf {
                                            type != TelegramProxyType.MTPROTO && it.isNotBlank()
                                        },
                                        password = password.takeIf {
                                            type != TelegramProxyType.MTPROTO && it.isNotBlank()
                                        },
                                        secret = secret.takeIf {
                                            type == TelegramProxyType.MTPROTO && it.isNotBlank()
                                        },
                                        isActive = original?.isActive == true
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImportLinkSheet(onImport: (String) -> Unit, onDismiss: () -> Unit) {
    val palette = LocalArzhivaPalette.current
    var link by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = formSheetState(),
        containerColor = Color.Transparent,
        dragHandle = null,
        scrimColor = Color.Black.copy(alpha = 0.45f),
        contentWindowInsets = { SheetTopInset }
    ) {
        ArzhivaGlassSheetSurface {
            FocusRingHost {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = sheetBottomPadding() + 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.proxy_paste_link),
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = stringResource(Res.string.proxy_paste_link_summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                    ArzhivaGlassTextField(
                        value = link,
                        onValueChange = { link = it },
                        placeholder = "https://t.me/proxy?...",
                        label = stringResource(Res.string.proxy_link),
                        forceLtrInput = true,
                        modifier = Modifier.fillMaxWidth().dpadExit()
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ArzhivaSecondaryButton(
                            text = stringResource(Res.string.common_cancel),
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f)
                        )
                        ArzhivaPrimaryButton(
                            text = stringResource(Res.string.proxy_import),
                            enabled = link.isNotBlank(),
                            onClick = { onImport(link) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

private const val ROUTING_CARD_KEY = "routing"
private const val EMPTY_STATE_KEY = "empty"
private const val LIST_HEADER_KEY = "header"
private const val SUMMARY_LABEL = "summary"
private const val CREDENTIALS_LABEL = "credentials"
private const val INSET_LABEL = "keyboard"
private const val REACHABILITY_LABEL = "reachability"

private val InsetSpec = tween<Dp>(durationMillis = 250, easing = FastOutSlowInEasing)

private val SheetTopInset: WindowInsets
    @Composable get() = WindowInsets.safeDrawing.only(WindowInsetsSides.Top)

@Composable
private fun sheetBottomPadding(): Dp {
    val density = LocalDensity.current
    val keyboard = imeTargetBottomInset()
    val navigation = WindowInsets.navigationBars.getBottom(density)
    val target = with(density) { maxOf(keyboard, navigation).toDp() }
    val padding by animateDpAsState(
        targetValue = target,
        animationSpec = InsetSpec,
        label = INSET_LABEL
    )
    return padding
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun formSheetState(): SheetState = rememberBottomSheetState(
    initialValue = SheetValue.Hidden,
    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
)

@Composable
private fun typeLabel(type: TelegramProxyType): String = stringResource(
    when (type) {
        TelegramProxyType.SOCKS5 -> Res.string.proxy_type_socks5
        TelegramProxyType.MTPROTO -> Res.string.proxy_type_mtproto
        TelegramProxyType.HTTP -> Res.string.proxy_type_http
    }
)
