package com.drdisagree.teledrive.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Home
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Home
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
import androidx.compose.ui.platform.LocalLocaleList
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.window.core.layout.WindowSizeClass
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import com.drdisagree.teledrive.core.common.NotificationDestinations
import com.drdisagree.teledrive.core.files.PendingShare
import com.drdisagree.teledrive.core.telegram.ConnectionHealth
import com.drdisagree.teledrive.core.telegram.TelegramAuthState
import com.drdisagree.teledrive.domain.model.AppLanguage
import com.drdisagree.teledrive.domain.model.AppTheme
import com.drdisagree.teledrive.presentation.applock.LockScreen
import com.drdisagree.teledrive.presentation.common.platformConfiguration
import com.drdisagree.teledrive.presentation.components.dialog.DamagedUploadsDialog
import com.drdisagree.teledrive.presentation.components.status.ConnectionErrorBanner
import com.drdisagree.teledrive.presentation.components.status.LocalCompactLayout
import com.drdisagree.teledrive.presentation.components.status.LocalConnectionHealth
import com.drdisagree.teledrive.presentation.components.dialog.SessionBrokenDialog
import com.drdisagree.teledrive.presentation.components.dialog.UpdateDialog
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaAmbientCanvas
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaBrandMark
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaMotion
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSkeletonList
import com.drdisagree.teledrive.presentation.designsystem.arzhivaBackdropBlur
import com.drdisagree.teledrive.presentation.navigation.AppNavHost
import com.drdisagree.teledrive.presentation.navigation.BottomBarHeight
import com.drdisagree.teledrive.presentation.navigation.LocalBottomBarHeight
import com.drdisagree.teledrive.presentation.navigation.Route
import com.drdisagree.teledrive.presentation.navigation.TopLevelDestination
import com.drdisagree.teledrive.presentation.navigation.navigateTopLevel
import com.drdisagree.teledrive.presentation.navigation.navigateWorkspaceRoute
import com.drdisagree.teledrive.presentation.pairing.ShareDevicePairingDialog
import com.drdisagree.teledrive.presentation.platform.system.LocalAppVersion
import com.drdisagree.teledrive.presentation.platform.system.LocalUrlOpener
import com.drdisagree.teledrive.presentation.theme.ArzhivaTheme
import com.drdisagree.teledrive.presentation.theme.systemDarkTheme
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
    val sessionBroken by viewModel.sessionBroken.collectAsStateWithLifecycle()
    val sessionRevoked by viewModel.sessionRevoked.collectAsStateWithLifecycle()
    val damagedUploadNames by viewModel.damagedUploadNames.collectAsStateWithLifecycle()
    val urlOpener = LocalUrlOpener.current

    val systemLocaleList = LocalLocaleList.current
    val targetLocaleList = remember(state.language, systemLocaleList) {
        when (state.language) {
            AppLanguage.SYSTEM -> systemLocaleList
            AppLanguage.ENGLISH -> LocaleList(Locale("en"))
            AppLanguage.RUSSIAN -> LocaleList(Locale("ru"))
            AppLanguage.PORTUGUESE_BR -> LocaleList(Locale("pt-BR"))
            AppLanguage.CHINESE_SIMPLIFIED -> LocaleList(Locale("zh-CN"))
            AppLanguage.SPANISH -> LocaleList(Locale("es"))
            AppLanguage.INDONESIAN -> LocaleList(Locale("id"))
            AppLanguage.ITALIAN -> LocaleList(Locale("it"))
        }
    }

    val systemDefault = remember { java.util.Locale.getDefault() }
    val configuration = platformConfiguration()
    remember(state.language, configuration) {
        java.util.Locale.setDefault(
            when (state.language) {
                AppLanguage.SYSTEM -> systemDefault
                AppLanguage.ENGLISH -> java.util.Locale.forLanguageTag("en")
                AppLanguage.RUSSIAN -> java.util.Locale.forLanguageTag("ru")
                AppLanguage.PORTUGUESE_BR -> java.util.Locale.forLanguageTag("pt-BR")
                AppLanguage.CHINESE_SIMPLIFIED -> java.util.Locale.forLanguageTag("zh-CN")
                AppLanguage.SPANISH -> java.util.Locale.forLanguageTag("es")
                AppLanguage.INDONESIAN -> java.util.Locale.forLanguageTag("id")
                AppLanguage.ITALIAN -> java.util.Locale.forLanguageTag("it")
            }
        )
        true
    }

    val hasGlobalModal =
        sessionBroken || sessionRevoked ||
            (damagedUploadNames.isNotEmpty() && !state.loading && !state.locked) ||
            (pendingUpdate != null && !state.loading && !state.locked)

    ArzhivaTheme(darkTheme = darkTheme, dynamicColor = state.dynamicColor) {
        CompositionLocalProvider(
            (LocalLocaleList as ProvidableCompositionLocal<LocaleList>) provides targetLocaleList,
            LocalCompactLayout provides state.compactLayout,
            LocalConnectionHealth provides state.connectionHealth
        ) {
            ArzhivaAmbientCanvas {
                when {
                    state.loading -> Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier.widthIn(max = 460.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            ArzhivaBrandMark(size = 54.dp)
                            ArzhivaSkeletonList(rows = 3)
                        }
                    }

                    state.locked -> LockScreen(onUnlocked = viewModel::unlock)

                    else -> MainScaffold(
                        appState = state,
                        pendingShare = pendingShare,
                        notificationDestination = notificationDestination,
                        onDestinationHandled = onDestinationHandled,
                        onUpdateRequested = { viewModel.checkForUpdate(force = true) },
                        onRetryConnection = viewModel::retryConnection,
                        driveMissing = viewModel.driveMissing,
                        externalModalActive = hasGlobalModal
                    )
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
                        urlOpener.open(release.pageUrl)
                    },
                    onDismiss = viewModel::dismissUpdate
                )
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
    onRetryConnection: () -> Unit,
    driveMissing: Flow<Unit>,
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
        appState.onboardingComplete && !currentDestination.isFullBleedRoute(useRail)
    val startDestination: Route =
        if (appState.onboardingComplete) Route.Home else Route.Onboarding

    LaunchedEffect(Unit) {
        driveMissing.collect {
            val graphReady = withTimeoutOrNull(NAV_READY_TIMEOUT_MS.milliseconds) {
                while (navController.currentBackStackEntry == null) {
                    delay(NAV_READY_POLL_MS.milliseconds)
                }
                true
            } == true
            if (graphReady) navController.navigate(Route.Channels)
        }
    }

    LaunchedEffect(appState.onboardingComplete) {
        if (appState.onboardingComplete) return@LaunchedEffect
        val graphReady = withTimeoutOrNull(NAV_READY_TIMEOUT_MS.milliseconds) {
            while (navController.currentBackStackEntry == null) {
                delay(NAV_READY_POLL_MS.milliseconds)
            }
            true
        } == true
        if (!graphReady) return@LaunchedEffect
        if (navController.currentDestination?.hasRoute(Route.Onboarding::class) == true) {
            return@LaunchedEffect
        }
        navController.navigate(Route.Onboarding) { popUpTo(0) { inclusive = true } }
    }

    LaunchedEffect(notificationDestination, appState.onboardingComplete) {
        val target = notificationDestination ?: return@LaunchedEffect
        if (!appState.onboardingComplete) return@LaunchedEffect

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
            NotificationDestinations.UPDATE -> onUpdateRequested()
            else -> Unit
        }
        onDestinationHandled()
    }

    var showPairDialog by remember { mutableStateOf(false) }
    val pendingPairingCode by pendingShare.pairingCode.collectAsStateWithLifecycle()

    if (showPairDialog) {
        ShareDevicePairingDialog(onDismiss = { showPairDialog = false })
    }

    val blurUnderlying = externalModalActive || showPairDialog
    val clientStarted = appState.authState != TelegramAuthState.Uninitialized &&
        appState.authState != TelegramAuthState.Closed
    val onPreviewRoute = currentDestination?.hasRoute(Route.Preview::class) == true
    val onProxyRoute = currentDestination?.hasRoute(Route.Proxy::class) == true
    val showConnectionBanner = clientStarted && !onPreviewRoute && (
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
                onNavigateRoute = { route -> navigateWorkspaceRoute(navController, route) },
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

private const val NAV_READY_TIMEOUT_MS = 5_000L
private const val NAV_READY_POLL_MS = 50L
