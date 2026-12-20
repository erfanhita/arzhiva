package com.arzhiva.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import com.arzhiva.presentation.designsystem.icons.filled.FolderOpen
import com.arzhiva.presentation.designsystem.icons.filled.Home
import com.arzhiva.presentation.designsystem.icons.outlined.Home
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.currentBackStackEntryAsState
import kotlinx.coroutines.delay
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.window.core.layout.WindowSizeClass
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.arzhiva.core.common.NotificationDestinations
import com.arzhiva.core.files.PendingShare
import com.arzhiva.core.telegram.ConnectionHealth
import com.arzhiva.core.telegram.TelegramAuthState
import com.arzhiva.domain.localsend.LocalSendIncomingRequest
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.model.AppLanguage
import com.arzhiva.domain.model.AppTheme
import com.arzhiva.presentation.applock.LockScreen
import com.arzhiva.presentation.common.Formatters
import com.arzhiva.presentation.common.ProvideAppLocale
import com.arzhiva.presentation.components.dialog.AnnouncementDialog
import com.arzhiva.presentation.components.dialog.DamagedUploadsDialog
import com.arzhiva.presentation.components.status.ConnectionErrorBanner
import com.arzhiva.presentation.components.status.LocalCompactLayout
import com.arzhiva.presentation.components.status.LocalConnectionHealth
import com.arzhiva.presentation.components.dialog.SessionBrokenDialog
import com.arzhiva.presentation.components.dialog.UpdateDialog
import com.arzhiva.presentation.designsystem.ArzhivaAmbientCanvas
import com.arzhiva.presentation.designsystem.ArzhivaBrandMark
import com.arzhiva.presentation.designsystem.ArzhivaGlassDialog
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaMotion
import com.arzhiva.presentation.designsystem.ArzhivaPrimaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSkeletonList
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.designsystem.ArzhivaBadgeChip
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.arzhivaBackdropBlur
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.filled.Check
import com.arzhiva.presentation.designsystem.icons.filled.Close
import com.arzhiva.presentation.navigation.AppNavHost
import com.arzhiva.presentation.navigation.BottomBarHeight
import com.arzhiva.presentation.navigation.LocalBottomBarHeight
import com.arzhiva.presentation.navigation.Route
import com.arzhiva.presentation.navigation.TopLevelDestination
import com.arzhiva.presentation.navigation.navigateOnce
import com.arzhiva.presentation.navigation.navigateTopLevel
import com.arzhiva.presentation.navigation.navigateWorkspaceRoute
import com.arzhiva.presentation.pairing.ShareDevicePairingDialog
import com.arzhiva.presentation.pairing.SyncDialogRole
import com.arzhiva.presentation.platform.system.LocalAppVersion
import com.arzhiva.presentation.platform.system.LocalUrlOpener
import com.arzhiva.presentation.theme.ArzhivaTheme
import com.arzhiva.presentation.theme.systemDarkTheme
import com.arzhiva.resources.Res
import com.arzhiva.resources.common_accept
import com.arzhiva.resources.common_decline
import com.arzhiva.resources.common_files_count_one
import com.arzhiva.resources.common_files_count_other
import com.arzhiva.resources.common_more_count
import com.arzhiva.resources.nearby_incoming_sender_wants
import com.arzhiva.resources.nearby_incoming_title
import com.arzhiva.resources.nearby_saves_to
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ArzhivaApp(
    pendingShare: PendingShare,
    notificationDestination: String? = null,
    onDestinationHandled: () -> Unit = {},
    viewModel: AppViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> viewModel.onAppStopped()
                Lifecycle.Event.ON_START -> viewModel.onAppStarted()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val darkTheme = when (state.theme) {
        AppTheme.LIGHT -> false
        AppTheme.DARK -> true
        AppTheme.SYSTEM -> systemDarkTheme()
    }

    val pendingUpdate by viewModel.pendingUpdate.collectAsStateWithLifecycle()
    val pendingAnnouncement by viewModel.pendingAnnouncement.collectAsStateWithLifecycle()
    val sessionBroken by viewModel.sessionBroken.collectAsStateWithLifecycle()
    val sessionRevoked by viewModel.sessionRevoked.collectAsStateWithLifecycle()
    val damagedUploadNames by viewModel.damagedUploadNames.collectAsStateWithLifecycle()
    val incomingNearbyRequests by viewModel.incomingNearbyRequests.collectAsStateWithLifecycle()
    val urlOpener = LocalUrlOpener.current

    var minSplashDone by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(550L)
        minSplashDone = true
    }
    val showSplash = state.loading || !minSplashDone

    val hasGlobalModal =
        sessionBroken || sessionRevoked ||
            (damagedUploadNames.isNotEmpty() && !showSplash && !state.locked) ||
            (pendingUpdate != null && !showSplash && !state.locked) ||
            (pendingAnnouncement != null && !showSplash && !state.locked)

    ProvideAppLocale(language = state.language) { isPersian ->
        ArzhivaTheme(
            darkTheme = darkTheme,
            dynamicColor = state.dynamicColor,
            isPersian = isPersian
        ) {
            CompositionLocalProvider(
                LocalCompactLayout provides state.compactLayout,
                LocalConnectionHealth provides state.connectionHealth
            ) {
                ArzhivaAmbientCanvas {
                    Crossfade(
                        targetState = when {
                            showSplash -> 0
                            state.locked -> 1
                            else -> 2
                        },
                        animationSpec = tween(durationMillis = 260),
                        label = "arzhivaRootStage"
                    ) { stage ->
                        when (stage) {
                            0 -> ArzhivaStartupSplash(isPersian = isPersian)
                            1 -> LockScreen(onUnlocked = viewModel::unlock)
                            else -> MainScaffold(
                                appState = state,
                                pendingShare = pendingShare,
                                notificationDestination = notificationDestination,
                                onDestinationHandled = onDestinationHandled,
                                onUpdateRequested = { viewModel.checkForUpdate(force = true) },
                                onAnnouncementRequested = { viewModel.checkForAnnouncements(force = true) },
                                onRetryConnection = viewModel::retryConnection,
                                driveMissing = viewModel.driveMissing,
                                openSignIn = viewModel.openSignIn,
                                incomingNearbyRequests = incomingNearbyRequests,
                                onRespondIncomingNearby = viewModel::respondToIncomingNearby,
                                externalModalActive = hasGlobalModal
                            )
                        }
                    }
                }

                if (sessionBroken || sessionRevoked) {
                    SessionBrokenDialog(
                        revoked = sessionRevoked && !sessionBroken,
                        onSignInAgain = viewModel::resetSession
                    )
                }
                if (damagedUploadNames.isNotEmpty() && !state.loading && !state.locked) {
                    DamagedUploadsDialog(
                        fileNames = damagedUploadNames,
                        onDismiss = viewModel::dismissDamagedUploads
                    )
                }
                pendingUpdate?.takeIf { !state.loading && !state.locked }?.let { release ->
                    UpdateDialog(
                        currentVersion = LocalAppVersion.current,
                        onOpenUrl = urlOpener::open,
                        release = release,
                        onDownload = {
                            viewModel.dismissUpdate()
                            urlOpener.open(release.preferredOpenUrl)
                        },
                        onDismiss = viewModel::dismissUpdate
                    )
                }
                pendingAnnouncement?.takeIf { pendingUpdate == null && !state.loading && !state.locked }?.let { announcement ->
                    AnnouncementDialog(
                        announcement = announcement,
                        onOpenAction = { url ->
                            viewModel.dismissAnnouncement(announcement.id)
                            urlOpener.open(url)
                        },
                        onDismiss = { viewModel.dismissAnnouncement(announcement.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MainScaffold(
    appState: AppUiState,
    pendingShare: PendingShare,
    notificationDestination: String?,
    onDestinationHandled: () -> Unit,
    onUpdateRequested: () -> Unit,
    onAnnouncementRequested: () -> Unit,
    onRetryConnection: () -> Unit,
    driveMissing: Flow<Unit>,
    openSignIn: Flow<Unit>,
    incomingNearbyRequests: List<LocalSendIncomingRequest>,
    onRespondIncomingNearby: (String, Boolean) -> Unit,
    externalModalActive: Boolean
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val activeCollectionType = remember(backStackEntry) {
        runCatching { backStackEntry?.toRoute<Route.Collection>()?.type }.getOrNull()
    }
    val activeSettingsSection = remember(backStackEntry) {
        runCatching { backStackEntry?.toRoute<Route.SettingsSection>()?.section }.getOrNull()
    }

    val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    val useRail = windowSizeClass.isWidthAtLeastBreakpoint(
        WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND
    )
    val canShowWorkspaceShell =
        !currentDestination.isFullBleedRoute(useRail)
    val startDestination: Route = Route.Home

    LaunchedEffect(Unit) {
        openSignIn.collect {
            val graphReady = withTimeoutOrNull(NAV_READY_TIMEOUT_MS.milliseconds) {
                while (navController.currentBackStackEntry == null) {
                    delay(NAV_READY_POLL_MS.milliseconds)
                }
                true
            } == true
            if (graphReady && navController.currentDestination?.hasRoute(Route.Onboarding::class) != true) {
                navController.navigate(Route.Onboarding) {
                    launchSingleTop = true
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        driveMissing.collect {
            val graphReady = withTimeoutOrNull(NAV_READY_TIMEOUT_MS.milliseconds) {
                while (navController.currentBackStackEntry == null) {
                    delay(NAV_READY_POLL_MS.milliseconds)
                }
                while (navController.currentBackStackEntry?.destination?.hasRoute(Route.Onboarding::class) == true) {
                    delay(NAV_READY_POLL_MS.milliseconds)
                }
                true
            } == true
            if (graphReady && navController.currentDestination?.hasRoute(Route.Channels::class) != true) {
                navController.navigate(Route.Channels) {
                    launchSingleTop = true
                }
            }
        }
    }

    LaunchedEffect(notificationDestination) {
        val target = notificationDestination ?: return@LaunchedEffect

        val graphReady = withTimeoutOrNull(NAV_READY_TIMEOUT_MS.milliseconds) {
            while (navController.currentBackStackEntry == null) {
                delay(NAV_READY_POLL_MS.milliseconds)
            }
            true
        } == true
        if (!graphReady) return@LaunchedEffect

        when (target) {
            NotificationDestinations.TRANSFERS -> navController.navigate(Route.Transfers)
            NotificationDestinations.FILES -> navController.navigate(Route.Files())
            NotificationDestinations.NOTE -> navController.navigate(
                Route.NoteEditor(sharedText = pendingShare.text.value)
            )
            NotificationDestinations.DOWNLOADER -> navController.navigateOnce(
                Route.Files(sourceId = StorageSourceRepository.LOCAL_DOWNLOADS_SOURCE_ID)
            )
            NotificationDestinations.UPDATE -> onUpdateRequested()
            NotificationDestinations.ANNOUNCEMENT -> onAnnouncementRequested()
            else -> Unit
        }
        onDestinationHandled()
    }

    var showPairDialog by remember { mutableStateOf(false) }
    val pendingPairingCode by pendingShare.pairingCode.collectAsStateWithLifecycle()
    val pendingMediaUrl by pendingShare.mediaUrl.collectAsStateWithLifecycle()
    val onOnboardingRoute = currentDestination?.hasRoute(Route.Onboarding::class) == true
    val onFilesRoute = currentDestination?.hasRoute(Route.Files::class) == true
    val activeFilesSourceId = remember(backStackEntry) {
        runCatching { backStackEntry?.toRoute<Route.Files>()?.sourceId }.getOrNull()
    }
    val onDownloadsDrive = onFilesRoute &&
        activeFilesSourceId == StorageSourceRepository.LOCAL_DOWNLOADS_SOURCE_ID
    val onDownloaderRoute = onDownloadsDrive
    val openPairWithCode = !onOnboardingRoute && !pendingPairingCode.isNullOrBlank()

    LaunchedEffect(pendingMediaUrl, onOnboardingRoute, onDownloaderRoute) {
        if (!onOnboardingRoute && !onDownloaderRoute && !pendingMediaUrl.isNullOrBlank()) {
            navController.navigateOnce(
                Route.Files(sourceId = StorageSourceRepository.LOCAL_DOWNLOADS_SOURCE_ID)
            )
        }
    }

    if (showPairDialog || openPairWithCode) {
        ShareDevicePairingDialog(
            initialRole = if (openPairWithCode) SyncDialogRole.RECEIVE else SyncDialogRole.SEND,
            initialSyncCode = if (openPairWithCode) pendingPairingCode else null,
            onOpenSignIn = { navController.navigateOnce(Route.Onboarding) },
            onDismiss = {
                showPairDialog = false
                if (openPairWithCode) pendingShare.clearPairingCode()
            }
        )
    }

    val activeIncomingNearby = if (!onOnboardingRoute) {
        incomingNearbyRequests.firstOrNull()
    } else {
        null
    }

    if (activeIncomingNearby != null) {
        val palette = LocalArzhivaPalette.current
        ArzhivaGlassDialog(
            title = stringResource(Res.string.nearby_incoming_title),
            onDismissRequest = { onRespondIncomingNearby(activeIncomingNearby.sessionId, false) },
            actions = {
                ArzhivaSecondaryButton(
                    text = stringResource(Res.string.common_decline),
                    icon = Icons.Filled.Close,
                    onClick = { onRespondIncomingNearby(activeIncomingNearby.sessionId, false) }
                )
                Spacer(Modifier.width(8.dp))
                ArzhivaPrimaryButton(
                    text = stringResource(Res.string.common_accept),
                    icon = Icons.Filled.Check,
                    onClick = { onRespondIncomingNearby(activeIncomingNearby.sessionId, true) }
                )
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(Res.string.nearby_incoming_sender_wants, activeIncomingNearby.sender.alias),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkPrimary
                )
                val incomingFileCountText = stringResource(
                    if (activeIncomingNearby.files.size == 1) Res.string.common_files_count_one else Res.string.common_files_count_other,
                    activeIncomingNearby.files.size
                )
                ArzhivaBadgeChip(
                    text = "$incomingFileCountText · ${Formatters.bytes(activeIncomingNearby.totalBytes)}",
                    tone = ArzhivaTone.TEAL
                )
                activeIncomingNearby.files.take(3).forEach { file ->
                    Text(
                        text = "• ${file.fileName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (activeIncomingNearby.files.size > 3) {
                    Text(
                        text = stringResource(Res.string.common_more_count, activeIncomingNearby.files.size - 3),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary
                    )
                }
                activeIncomingNearby.destinationLabel?.takeIf { it.isNotBlank() }?.let { destLabel ->
                    ArzhivaGlassSurface(
                        variant = ArzhivaGlassVariant.ELEVATED,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FolderOpen,
                                contentDescription = null,
                                tint = palette.accentPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(Res.string.nearby_saves_to),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary
                                )
                                Text(
                                    text = destLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val blurUnderlying = externalModalActive || showPairDialog || openPairWithCode || activeIncomingNearby != null
    val clientStarted = appState.isTelegramConfigured &&
        appState.authState != TelegramAuthState.Uninitialized &&
        appState.authState != TelegramAuthState.Closed
    val onPreviewRoute = currentDestination?.hasRoute(Route.Preview::class) == true
    val onProxyRoute = currentDestination?.hasRoute(Route.Proxy::class) == true
    var connectionBannerDismissed by remember { mutableStateOf(false) }
    LaunchedEffect(appState.connectionHealth, clientStarted) {
        if (!clientStarted || appState.connectionHealth == ConnectionHealth.CONNECTED) {
            connectionBannerDismissed = false
        }
    }
    val showConnectionBanner = clientStarted && !onPreviewRoute && !connectionBannerDismissed && (
        appState.connectionHealth == ConnectionHealth.UNREACHABLE ||
            appState.connectionHealth == ConnectionHealth.OFFLINE ||
            appState.connectionHealth == ConnectionHealth.RECONNECTING
        )
    val openProxy: () -> Unit = {
        if (!onProxyRoute) {
            navController.navigate(Route.Proxy) { launchSingleTop = true }
        }
    }

    if (useRail && canShowWorkspaceShell) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .arzhivaBackdropBlur(blurUnderlying)
        ) {
            ArzhivaFloatingWorkspaceSidebar(
                appState = appState,
                currentDestination = currentDestination,
                activeCollectionType = activeCollectionType,
                activeSettingsSection = activeSettingsSection,
                onNavigateRoute = { route ->
                    val requiresTelegram = route is Route.Collection
                    if (!appState.isTelegramConfigured && requiresTelegram) {
                        navController.navigateOnce(Route.Onboarding)
                    } else {
                        navigateWorkspaceRoute(navController, route)
                    }
                },
                onOpenPairDevices = { showPairDialog = true },
                onRetryConnection = onRetryConnection
            )
            CompositionLocalProvider(LocalBottomBarHeight provides 0.dp) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .consumeWindowInsets(
                            WindowInsets.systemBars.only(WindowInsetsSides.Start)
                        )
                ) {
                    AnimatedVisibility(
                        visible = showConnectionBanner,
                        enter = slideInVertically(ArzhivaMotion.slideOffsetTween()) { -it } +
                            fadeIn(ArzhivaMotion.microTween()),
                        exit = slideOutVertically(ArzhivaMotion.slideOffsetTween()) { -it } +
                            fadeOut(ArzhivaMotion.microTween())
                    ) {
                        ConnectionErrorBanner(
                            health = appState.connectionHealth,
                            showProxyAction = !onProxyRoute,
                            onRetry = onRetryConnection,
                            onOpenProxy = openProxy,
                            onDismiss = { connectionBannerDismissed = true },
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)
                        )
                    }
                    AppNavHost(
                        navController = navController,
                        startDestination = startDestination,
                        onOpenPairDevices = { showPairDialog = true },
                        pendingPairingCode = pendingPairingCode,
                        onConsumePairingCode = pendingShare::clearPairingCode,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalTabMotion = true
                    )
                }
            }
        }
    } else {
        val showMobileBar = canShowWorkspaceShell && TopLevelDestination.entries.any { destination ->
            currentDestination.belongsTo(destination, rail = false)
        }
        val topLevelIndex = TopLevelDestination.entries.indexOfFirst { destination ->
            currentDestination.belongsTo(destination, rail = false)
        }
        var selectedNavIndex by remember { mutableIntStateOf(0) }
        LaunchedEffect(topLevelIndex) {
            if (topLevelIndex >= 0) selectedNavIndex = topLevelIndex
        }

        val resolvedNavIndex = if (topLevelIndex >= 0) topLevelIndex else selectedNavIndex

        val mobileBarReserve = if (showMobileBar) BottomBarHeight else 0.dp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .arzhivaBackdropBlur(blurUnderlying)
        ) {
            CompositionLocalProvider(LocalBottomBarHeight provides mobileBarReserve) {
                Column(modifier = Modifier.fillMaxSize()) {
                    AnimatedVisibility(
                        visible = showConnectionBanner,
                        enter = slideInVertically(ArzhivaMotion.slideOffsetTween()) { -it } +
                            fadeIn(ArzhivaMotion.microTween()),
                        exit = slideOutVertically(ArzhivaMotion.slideOffsetTween()) { -it } +
                            fadeOut(ArzhivaMotion.microTween())
                    ) {
                        ConnectionErrorBanner(
                            health = appState.connectionHealth,
                            showProxyAction = !onProxyRoute,
                            onRetry = onRetryConnection,
                            onOpenProxy = openProxy,
                            onDismiss = { connectionBannerDismissed = true },
                            modifier = Modifier
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 4.dp)
                        )
                    }
                    AppNavHost(
                        navController = navController,
                        startDestination = startDestination,
                        onOpenPairDevices = { showPairDialog = true },
                        pendingPairingCode = pendingPairingCode,
                        onConsumePairingCode = pendingShare::clearPairingCode,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .then(
                                if (showConnectionBanner) {
                                    Modifier.consumeWindowInsets(WindowInsets.statusBars)
                                } else {
                                    Modifier
                                }
                            )
                    )
                }
            }

            AnimatedVisibility(
                visible = showMobileBar,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(ArzhivaMotion.slideOffsetTween()) { it } +
                    fadeIn(ArzhivaMotion.microTween()),
                exit = slideOutVertically(ArzhivaMotion.slideOffsetTween()) { it } +
                    fadeOut(ArzhivaMotion.microTween())
            ) {
                ArzhivaFloatingTabDock(
                    selectedIndex = resolvedNavIndex,
                    activeTransferCount = appState.activeTransferCount,
                    onNavigate = { navigateTopLevel(navController, it) }
                )
            }
        }
    }
}

private fun NavDestination?.isFullBleedRoute(useRail: Boolean): Boolean {
    if (this == null) return false
    if (hasRoute(Route.Onboarding::class) ||
        hasRoute(Route.Preview::class) ||
        hasRoute(Route.NoteEditor::class)
    ) {
        return true
    }
    if (!useRail) {
        return !TopLevelDestination.entries.any { belongsTo(it, rail = false) }
    }
    return false
}

internal fun NavDestination?.belongsTo(destination: TopLevelDestination, rail: Boolean): Boolean {
    if (this == null) return false
    if (hasRoute(destination.route::class)) return true
    return when (destination) {
        TopLevelDestination.MY_DATA ->
            hasRoute(Route.Gallery::class) || hasRoute(Route.GalleryAlbum::class)
        TopLevelDestination.SETTINGS -> rail && (
            hasRoute(Route.SettingsSection::class) ||
                hasRoute(Route.Channels::class) ||
                hasRoute(Route.Exclusions::class) ||
                hasRoute(Route.Proxy::class)
            )
        else -> false
    }
}

@Composable
private fun ArzhivaStartupSplash(isPersian: Boolean = false) {
    val palette = LocalArzhivaPalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(144.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                palette.accentPrimary.copy(alpha = 0.24f),
                                palette.accentPrimary.copy(alpha = 0.06f),
                                Color.Transparent
                            )
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                ArzhivaBrandMark(size = 98.dp)
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = if (isPersian) "آرژیوا" else "ARZHIVA",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = if (isPersian) 0.sp else 4.sp,
                        color = palette.inkPrimary
                    )
                }
                Text(
                    text = if (isPersian) "مدیریت فایل و فضای ابری شخصی" else "Personal Cloud & Media Hub",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
            }
            LinearProgressIndicator(
                color = palette.accentPrimary,
                trackColor = palette.surfaceOverlay,
                modifier = Modifier
                    .width(128.dp)
                    .height(3.dp)
                    .clip(CircleShape)
            )
        }
    }
}

private const val NAV_READY_TIMEOUT_MS = 5_000L
private const val NAV_READY_POLL_MS = 50L
