package com.arzhiva.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.storage.DeviceFileCategory
import com.arzhiva.presentation.channels.ChannelsScreen
import org.koin.compose.viewmodel.koinViewModel
import com.arzhiva.presentation.collection.CollectionScreen
import com.arzhiva.presentation.files.FilesScreen
import com.arzhiva.presentation.home.HomeScreen
import com.arzhiva.presentation.navigation.NavigationTransitions.isPeerSwitch
import com.arzhiva.presentation.navigation.NavigationTransitions.movesForward
import com.arzhiva.presentation.nearby.NearbyScreen
import com.arzhiva.presentation.note.NoteEditorScreen
import com.arzhiva.presentation.onboarding.OnboardingScreen
import com.arzhiva.presentation.platform.system.LocalPlatformScreens
import com.arzhiva.presentation.proxy.ProxyScreen
import com.arzhiva.presentation.search.SearchScreen
import com.arzhiva.presentation.settings.ExclusionsScreen
import com.arzhiva.presentation.settings.SettingsScreen
import com.arzhiva.presentation.settings.SettingsSectionScreen
import com.arzhiva.presentation.settings.SettingsSectionType
import com.arzhiva.presentation.transfers.TransfersScreen
import com.arzhiva.presentation.trash.TrashScreen

@Composable
fun AppNavHost(
    navController: NavHostController,
    startDestination: Route,
    modifier: Modifier = Modifier,
    verticalTabMotion: Boolean = false,
    onOpenPairDevices: () -> Unit = {},
    pendingPairingCode: String? = null,
    onConsumePairingCode: () -> Unit = {}
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
        enterTransition = {
            if (isPeerSwitch()) tabEnterFor(verticalTabMotion, movesForward())
            else NavigationTransitions.sharedAxisEnter(forward = true)
        },
        exitTransition = {
            if (isPeerSwitch()) tabExitFor(verticalTabMotion, movesForward())
            else NavigationTransitions.sharedAxisExit(forward = true)
        },
        popEnterTransition = {
            if (isPeerSwitch()) tabEnterFor(verticalTabMotion, movesForward())
            else NavigationTransitions.sharedAxisEnter(forward = false)
        },
        popExitTransition = {
            if (isPeerSwitch()) tabExitFor(verticalTabMotion, movesForward())
            else NavigationTransitions.sharedAxisExit(forward = false)
        }
    ) {
        composable<Route.Onboarding> {
            OnboardingScreen(
                onOpenProxy = { navController.navigateOnce(Route.Proxy) },
                onFinished = { exitOnboarding(navController) },
                onCancel = { exitOnboarding(navController) },
                initialPairingCode = pendingPairingCode,
                onConsumePairingCode = onConsumePairingCode
            )
        }
        composable<Route.Home> {
            UnderBottomBar {
                HomeScreen(
                    onOpenFile = { id, sequence ->
                        navController.navigateOnce(sequence.routeFor(id))
                    },
                    onOpenFolder = { navController.navigateOnce(Route.Files(it)) },
                    onOpenMyData = { navController.navigateOnce(Route.Files()) },
                    onOpenFilterInMyData = { filter ->
                        navController.navigateOnce(Route.Files(initialFilter = filter.name))
                    },
                    onOpenCollection = { type ->
                        navController.navigateOnce(Route.Collection(type.name))
                    },
                    onOpenTrash = { navController.navigateOnce(Route.Trash()) },
                    onOpenTransfers = { navController.navigateOnce(Route.Transfers) },
                    onOpenChannels = { navController.navigateOnce(Route.Channels) },
                    onOpenBackupSettings = {
                        navController.navigateOnce(
                            Route.SettingsSection(SettingsSectionType.BACKUP.name)
                        )
                    },
                    onOpenSecuritySettings = {
                        navController.navigateOnce(
                            Route.SettingsSection(SettingsSectionType.SECURITY.name)
                        )
                    },
                    onOpenSearch = { navController.navigateOnce(Route.Search) },
                    onNewNote = { navController.navigateOnce(Route.NoteEditor()) },
                    onOpenPairDevices = onOpenPairDevices,
                    onOpenSource = { sourceId ->
                        navController.navigateOnce(Route.Files(sourceId = sourceId))
                    },
                    onOpenDeviceCategory = { category ->
                        navController.navigateOnce(
                            Route.Files(
                                sourceId = "local:device",
                                initialFilter = category.takeIf { it != DeviceFileCategory.FOLDERS }?.name
                            )
                        )
                    },
                    onOpenNearby = { navController.navigateOnce(Route.Nearby) },
                    onConnectTelegram = { navController.navigateOnce(Route.Onboarding) },
                    onOpenDownloader = {
                        navController.navigateOnce(
                            Route.Files(sourceId = StorageSourceRepository.LOCAL_DOWNLOADS_SOURCE_ID)
                        )
                    }
                )
            }
        }
        composable<Route.Nearby> {
            UnderBottomBar {
                NearbyScreen(
                    onBack = null,
                    onOpenLocalFile = { localPath ->
                        navController.navigateOnce(
                            Route.Preview(fileId = "local:$localPath", localPath = localPath)
                        )
                    }
                )
            }
        }
        composable<Route.Files> { entry ->
            UnderBottomBar {
                val filesRoute = entry.toRoute<Route.Files>()
                val isRoot = filesRoute.folderId == null &&
                    filesRoute.sourceId == null &&
                    filesRoute.initialFilter == null
                FilesScreen(
                    focusFileId = filesRoute.focusFileId,
                    onOpenFolder = { navController.navigateOnce(Route.Files(it)) },
                    onOpenCrumb = { folderId ->
                        val route = Route.Files(folderId)
                        if (!navController.popBackStack(route, inclusive = false)) {
                            navController.navigateOnce(route)
                        }
                    },
                    onOpenFile = { id, sequence ->
                        navController.navigateOnce(sequence.routeFor(id))
                    },
                    onOpenSearch = { navController.navigateOnce(Route.Search) },
                    onNewNote = { folderId ->
                        navController.navigateOnce(Route.NoteEditor(folderId = folderId))
                    },
                    onEditNote = { fileId, title ->
                        navController.navigateOnce(
                            Route.NoteEditor(fileId = fileId, title = title)
                        )
                    },
                    onBack = if (isRoot) null else ({ navController.popBackStackOnce() }),
                    onOpenLocalFile = { localPath ->
                        navController.navigateOnce(
                            Route.Preview(fileId = "local:$localPath", localPath = localPath)
                        )
                    },
                    onOpenNearby = { navController.navigateOnce(Route.Nearby) },
                    onOpenTrash = { navController.navigateOnce(Route.Trash()) },
                    onOpenDeviceTrash = { navController.navigateOnce(Route.Trash(source = "device")) },
                    onConnectTelegram = { navController.navigateOnce(Route.Onboarding) },
                    downloaderViewModel = koinViewModel()
                )
            }
        }
        composable<Route.Gallery> {
            UnderBottomBar {
                FilesScreen(
                    onOpenFolder = { navController.navigateOnce(Route.Files(it)) },
                    onOpenCrumb = { folderId ->
                        val route = Route.Files(folderId)
                        if (!navController.popBackStack(route, inclusive = false)) {
                            navController.navigateOnce(route)
                        }
                    },
                    onOpenFile = { id, sequence ->
                        navController.navigateOnce(sequence.routeFor(id))
                    },
                    onOpenSearch = { navController.navigateOnce(Route.Search) },
                    onNewNote = { folderId ->
                        navController.navigateOnce(Route.NoteEditor(folderId = folderId))
                    },
                    onEditNote = { fileId, title ->
                        navController.navigateOnce(
                            Route.NoteEditor(fileId = fileId, title = title)
                        )
                    },
                    onBack = { navController.popBackStackOnce() },
                    onConnectTelegram = { navController.navigateOnce(Route.Onboarding) }
                )
            }
        }
        composable<Route.GalleryAlbum> {
            UnderBottomBar {
                FilesScreen(
                    onOpenFolder = { navController.navigateOnce(Route.Files(it)) },
                    onOpenCrumb = { folderId ->
                        val route = Route.Files(folderId)
                        if (!navController.popBackStack(route, inclusive = false)) {
                            navController.navigateOnce(route)
                        }
                    },
                    onOpenFile = { id, sequence ->
                        navController.navigateOnce(sequence.routeFor(id))
                    },
                    onOpenSearch = { navController.navigateOnce(Route.Search) },
                    onNewNote = { folderId ->
                        navController.navigateOnce(Route.NoteEditor(folderId = folderId))
                    },
                    onEditNote = { fileId, title ->
                        navController.navigateOnce(
                            Route.NoteEditor(fileId = fileId, title = title)
                        )
                    },
                    onBack = { navController.popBackStackOnce() },
                    onConnectTelegram = { navController.navigateOnce(Route.Onboarding) }
                )
            }
        }
        composable<Route.Preview>(
            enterTransition = { NavigationTransitions.previewEnter() },
            exitTransition = { NavigationTransitions.fadeThroughExit() },
            popEnterTransition = { NavigationTransitions.fadeThroughEnter() },
            popExitTransition = { NavigationTransitions.previewExit() }
        ) {
            LocalPlatformScreens.current.Preview(
                onBack = { navController.popBackStackOnce() },
                onEditNote = { fileId, title ->
                    navController.navigateOnce(
                        Route.NoteEditor(fileId = fileId, title = title)
                    )
                }
            )
        }
        composable<Route.Transfers> {
            UnderBottomBar {
                TransfersScreen(
                    onBack = null,
                    onOpenPreview = { fileId ->
                        navController.navigateOnce(Route.Preview(fileId = fileId))
                    },
                    onOpenDownloader = {
                        navController.navigateOnce(
                            Route.Files(sourceId = StorageSourceRepository.LOCAL_DOWNLOADS_SOURCE_ID)
                        )
                    }
                )
            }
        }
        composable<Route.Search> {
            SearchScreen(
                onBack = { navController.popBackStackOnce() },
                onOpenFile = { id, sequence ->
                    navController.navigateOnce(sequence.routeFor(id))
                },
                onOpenFolder = { folderId, fileId ->
                    navController.navigateOnce(Route.Files(folderId, fileId))
                },
                onOpenUnifiedHit = { hit ->
                    if (!hit.isDirectory && !hit.localPath.isNullOrBlank()) {
                        navController.navigateOnce(
                            Route.Preview(fileId = "local:${hit.localPath}", localPath = hit.localPath)
                        )
                    } else {
                        val targetPath = if (hit.isDirectory) {
                            hit.relativePath
                        } else {
                            hit.relativePath.substringBeforeLast('/', "").ifBlank { hit.relativePath.substringBeforeLast('\\', "") }
                        }
                        navController.navigateOnce(Route.Files(sourceId = hit.sourceId, path = targetPath))
                    }
                }
            )
        }
        composable<Route.Collection> {
            CollectionScreen(
                onBack = { navController.popBackStackOnce() },
                onOpenFile = { id, sequence ->
                    navController.navigateOnce(sequence.routeFor(id))
                },
                onOpenFolder = { navController.navigateOnce(Route.Files(it)) }
            )
        }
        composable<Route.NoteEditor> {
            NoteEditorScreen(onBack = { navController.popBackStackOnce() })
        }
        composable<Route.Channels> {
            ChannelsScreen(
                onBack = { navController.popBackStackOnce() },
                onOpenSource = { sourceId ->
                    navController.navigateOnce(Route.Files(sourceId = sourceId))
                },
                onConnectTelegram = {
                    navController.navigateOnce(Route.Onboarding)
                }
            )
        }
        composable<Route.Trash> { entry ->
            val route = runCatching { entry.toRoute<Route.Trash>() }.getOrNull()
            TrashScreen(
                onBack = { navController.popBackStackOnce() },
                initialTab = if (route?.source == "device") {
                    com.arzhiva.presentation.trash.TrashTab.DEVICE
                } else {
                    com.arzhiva.presentation.trash.TrashTab.CLOUD
                }
            )
        }
        composable<Route.Settings> {
            UnderBottomBar {
                SettingsScreen(
                    onBack = null,
                    onOpenSection = { section ->
                        navController.navigateOnce(Route.SettingsSection(section.name))
                    },
                    onConnectTelegram = { navController.navigateOnce(Route.Onboarding) }
                )
            }
        }
        composable<Route.SettingsSection> { entry ->
            val route = entry.toRoute<Route.SettingsSection>()
            val section = SettingsSectionType.entries
                .firstOrNull { it.name == route.section }
                ?: SettingsSectionType.ACCOUNT
            SettingsSectionScreen(
                section = section,
                onOpenChannels = { navController.navigateOnce(Route.Channels) },
                onBack = { navController.popBackStackOnce() },
                onOpenExclusions = { navController.navigateOnce(Route.Exclusions) },
                onOpenProxy = { navController.navigateOnce(Route.Proxy) },
                onLoggedOut = {
                    navController.navigateOnce(Route.Home) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onConnectTelegram = { navController.navigateOnce(Route.Onboarding) }
            )
        }
        composable<Route.Exclusions> {
            ExclusionsScreen(onBack = { navController.popBackStackOnce() })
        }
        composable<Route.Proxy> {
            ProxyScreen(onBack = { navController.popBackStackOnce() })
        }
    }
}

private fun tabEnterFor(vertical: Boolean, forward: Boolean) =
    if (vertical) NavigationTransitions.tabEnterVertical(forward)
    else NavigationTransitions.tabEnter(forward)

private fun tabExitFor(vertical: Boolean, forward: Boolean) =
    if (vertical) NavigationTransitions.tabExitVertical(forward)
    else NavigationTransitions.tabExit(forward)

/** Read per screen so floating glass bars leave crisp scroll clearance behind them. */
@Composable
private fun UnderBottomBar(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalBottomBarInset provides LocalBottomBarHeight.current,
        content = content
    )
}
