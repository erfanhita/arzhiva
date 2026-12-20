package com.arzhiva.desktop

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Notification
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberTrayState
import androidx.compose.ui.window.rememberWindowState
import java.awt.GraphicsEnvironment
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.key.Keyer
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.Options
import coil3.request.crossfade
import coil3.svg.SvgDecoder
import com.arzhiva.core.common.SafeLog
import com.arzhiva.core.files.AppStoragePaths
import com.arzhiva.core.files.PendingShare
import com.arzhiva.core.logging.DebugLogController
import com.arzhiva.core.media.LocalEntryThumbnailModel
import com.arzhiva.presentation.media.LocalThumbnailFetcherFactory
import com.arzhiva.presentation.media.ThumbnailFetcherFactory
import com.arzhiva.core.media.ThumbnailModel
import com.arzhiva.core.media.ThumbnailStore
import com.arzhiva.core.media.thumbnailCacheKey
import com.arzhiva.presentation.preview.PlatformImageTranscoder
import com.arzhiva.presentation.preview.PlatformPdfRenderer
import com.arzhiva.presentation.preview.PlatformVideoThumbnailer
import com.arzhiva.desktop.di.desktopModule
import com.arzhiva.desktop.resources.Res
import com.arzhiva.desktop.resources.Res as DesktopRes
import com.arzhiva.desktop.resources.app_already_running
import com.arzhiva.desktop.resources.app_icon
import com.arzhiva.desktop.resources.tray_back_up_now
import com.arzhiva.desktop.resources.tray_open
import com.arzhiva.desktop.resources.tray_quit
import com.arzhiva.desktop.resources.tray_running_message
import com.arzhiva.desktop.resources.tray_running_title
import com.arzhiva.desktop.startup.DesktopAutoStart
import com.arzhiva.desktop.tray.DesktopBackgroundPolicy
import com.arzhiva.desktop.tray.TrayHint
import com.arzhiva.desktop.ui.FullscreenController
import com.arzhiva.desktop.ui.LocalFullscreenController
import com.arzhiva.desktop.ui.ProvideDesktopPlatformActions
import com.arzhiva.desktop.window.WindowsTitleBar
import com.arzhiva.domain.localsend.LocalSendRepository
import com.arzhiva.domain.webdav.LocalWebDavController
import com.arzhiva.domain.model.AppTheme
import com.arzhiva.domain.model.BackupTrigger
import com.arzhiva.domain.repository.BackupRepository
import com.arzhiva.domain.repository.SettingsRepository
import com.arzhiva.domain.usecase.RunStartupMaintenanceUseCase
import com.arzhiva.presentation.ArzhivaApp
import com.arzhiva.presentation.theme.systemDarkTheme
import com.arzhiva.resources.Res as SharedRes
import com.arzhiva.resources.app_name
import java.awt.Dimension
import javax.swing.JOptionPane
import kotlin.system.exitProcess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.core.context.startKoin
import org.koin.java.KoinJavaComponent.getKoin

fun main(args: Array<String>) {
    LinuxHiDpi.configureIfUnset()
    SafeLog.verbose = true
    startKoin {
        modules(desktopModule)
    }
    val storagePaths = getKoin().get<AppStoragePaths>()
    val instanceSignal = InstanceSignal(storagePaths.filesDir)
    val singleInstanceLock = SingleInstanceLock(storagePaths.filesDir)
    if (!singleInstanceLock.acquire()) {
        if (!instanceSignal.requestShow()) {
            JOptionPane.showMessageDialog(
                null,
                runBlocking { getString(DesktopRes.string.app_already_running) },
                runBlocking { getString(SharedRes.string.app_name) },
                JOptionPane.INFORMATION_MESSAGE
            )
        }
        exitProcess(0)
    }
    Runtime.getRuntime().addShutdownHook(Thread { singleInstanceLock.release() })
    val settingsRepository = getKoin().get<SettingsRepository>()
    val startHidden = DesktopAutoStart.BACKGROUND_ARG in args && runBlocking {
        settingsRepository.preferences.first().let { it.onboardingComplete && it.autoBackupEnabled }
    }
    val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    getKoin().get<DebugLogController>().start(backgroundScope, alwaysVerbose = true)
    backgroundScope.launch {
        getKoin().get<RunStartupMaintenanceUseCase>()(repairLegacyOwnership = false)
    }
    backgroundScope.launch {
        val localSend = getKoin().get<LocalSendRepository>()
        if (!localSend.state.value.receivingEnabled) {
            runCatching { localSend.startReceiving() }
        }
    }
    val autoStart = getKoin().get<DesktopAutoStart>()
    settingsRepository.preferences
        .map { it.onboardingComplete && it.autoBackupEnabled && it.startWithComputer }
        .distinctUntilChanged()
        .onEach { autoStart.apply(it) }
        .launchIn(backgroundScope)
    val backgroundPolicy = getKoin().get<DesktopBackgroundPolicy>()
    val trayHint = TrayHint(storagePaths.filesDir)
    application {
        val maxBounds = remember {
            runCatching { GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds }
                .getOrNull()
        }
        val initialWidth = maxBounds?.let { (it.width * 0.72f).dp.coerceIn(780.dp, 1100.dp) } ?: 1040.dp
        val initialHeight = maxBounds?.let { (it.height * 0.78f).dp.coerceIn(560.dp, 720.dp) } ?: 680.dp
        val windowState = rememberWindowState(
            width = initialWidth,
            height = initialHeight,
            position = WindowPosition.Aligned(Alignment.Center)
        )
        var windowVisible by remember { mutableStateOf(!startHidden) }
        var focusRequests by remember { mutableIntStateOf(0) }
        val keepRunning by remember { backgroundPolicy.keepRunning }
            .collectAsState(initial = null)
        val trayState = rememberTrayState()
        val showWindow: () -> Unit = {
            windowVisible = true
            windowState.isMinimized = false
            focusRequests += 1
        }
        val localSendRepo = remember { getKoin().get<LocalSendRepository>() }
        LaunchedEffect(localSendRepo) {
            localSendRepo.state
                .map { it.incomingRequests.firstOrNull()?.sessionId }
                .distinctUntilChanged()
                .collect { pendingId ->
                    if (pendingId != null && (!windowVisible || windowState.isMinimized)) {
                        showWindow()
                    }
                }
        }
        LaunchedEffect(Unit) {
            instanceSignal.showRequests().collect { showWindow() }
        }
        LaunchedEffect(windowVisible, keepRunning) {
            if (!windowVisible && keepRunning == false) exitApplication()
        }
        val hintTitle = stringResource(DesktopRes.string.tray_running_title)
        val hintMessage = stringResource(DesktopRes.string.tray_running_message)
        if (keepRunning == true || !windowVisible) {
            Tray(
                icon = painterResource(Res.drawable.app_icon),
                state = trayState,
                tooltip = stringResource(SharedRes.string.app_name),
                onAction = showWindow,
                menu = {
                    Item(stringResource(DesktopRes.string.tray_open), onClick = showWindow)
                    Item(stringResource(DesktopRes.string.tray_back_up_now), onClick = {
                        backgroundScope.launch {
                            getKoin().get<BackupRepository>().startBackup(BackupTrigger.MANUAL)
                        }
                    })
                    Separator()
                    Item(stringResource(DesktopRes.string.tray_quit), onClick = ::exitApplication)
                }
            )
        }
        val fullscreenController = remember {
            FullscreenController(
                isFullscreen = { windowState.placement == WindowPlacement.Fullscreen },
                toggle = {
                    windowState.placement =
                        if (windowState.placement == WindowPlacement.Fullscreen) {
                            WindowPlacement.Floating
                        } else {
                            WindowPlacement.Fullscreen
                        }
                }
            )
        }
        Window(
            onCloseRequest = {
                if (keepRunning == true) {
                    windowVisible = false
                    if (trayHint.claimFirstTime()) {
                        trayState.sendNotification(Notification(hintTitle, hintMessage))
                    }
                } else {
                    exitApplication()
                }
            },
            visible = windowVisible,
            title = stringResource(SharedRes.string.app_name),
            icon = painterResource(Res.drawable.app_icon),
            state = windowState
        ) {
            window.minimumSize = Dimension(MIN_WINDOW_WIDTH, MIN_WINDOW_HEIGHT)
            LaunchedEffect(focusRequests) {
                if (focusRequests > 0) window.toFront()
            }
            setSingletonImageLoaderFactory { context ->
                ImageLoader.Builder(context)
                    .components {
                        add(KtorNetworkFetcherFactory())
                        add(SvgDecoder.Factory())
                        add(ThumbnailFetcherFactory(getKoin().get<ThumbnailStore>()))
                        add(Keyer<ThumbnailModel> { data, _: Options ->
                            thumbnailCacheKey(data.fileId)
                        })
                        add(
                            LocalThumbnailFetcherFactory(
                                imageTranscoder = getKoin().get<PlatformImageTranscoder>(),
                                pdfRenderer = getKoin().get<PlatformPdfRenderer>(),
                                videoThumbnailer = getKoin().get<PlatformVideoThumbnailer>(),
                                allowRawVideoDecode = false
                            )
                        )
                        add(Keyer<LocalEntryThumbnailModel> { data, _: Options ->
                            "local:${data.path}:${data.modifiedAt}"
                        })
                    }
                    .crossfade(true)
                    .build()
            }
            val theme by remember {
                settingsRepository.preferences.map { it.theme }.distinctUntilChanged()
            }.collectAsState(initial = AppTheme.SYSTEM)
            val systemDark = systemDarkTheme()
            val darkTitleBar = when (theme) {
                AppTheme.LIGHT -> false
                AppTheme.DARK -> true
                AppTheme.SYSTEM -> systemDark
            }
            LaunchedEffect(darkTitleBar) { WindowsTitleBar.setDark(window, darkTitleBar) }
            CompositionLocalProvider(LocalFullscreenController provides fullscreenController) {
                ProvideDesktopPlatformActions {
                    ArzhivaApp(
                        pendingShare = getKoin().get<PendingShare>(),
                        notificationDestination = null,
                        onDestinationHandled = {}
                    )
                }
            }
        }
    }
}

private const val MIN_WINDOW_WIDTH = 480
private const val MIN_WINDOW_HEIGHT = 600
