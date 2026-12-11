package com.drdisagree.teledrive.presentation.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.presentation.common.CollectSnackbarMessages
import com.drdisagree.teledrive.presentation.components.menu.BottomBarSnackbarHost
import com.drdisagree.teledrive.presentation.components.dialog.ConfirmDialog
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaAmbientCanvas
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaResponsiveContainer
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSkeletonList
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTopBar
import com.drdisagree.teledrive.presentation.designsystem.arzhivaBackdropBlur
import com.drdisagree.teledrive.presentation.navigation.LocalBottomBarInset
import com.drdisagree.teledrive.presentation.platform.system.LocalDeleteConsentLauncher
import com.drdisagree.teledrive.presentation.platform.system.LocalFileSharer
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.backup_interval_labels
import com.drdisagree.teledrive.resources.backup_size_limit_labels
import com.drdisagree.teledrive.resources.common_back
import com.drdisagree.teledrive.resources.lock_timeout_labels
import com.drdisagree.teledrive.resources.settings_cached_previews_thumbnails_temporary
import com.drdisagree.teledrive.resources.settings_clear_cache_action
import com.drdisagree.teledrive.resources.settings_clear_cache_title
import com.drdisagree.teledrive.resources.settings_files_stay_telegram_channel
import com.drdisagree.teledrive.resources.settings_log
import com.drdisagree.teledrive.resources.settings_log_telegram
import com.drdisagree.teledrive.resources.settings_share_debug_log
import com.drdisagree.teledrive.resources.trash_clear_labels
import org.jetbrains.compose.resources.StringArrayResource
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SettingsSectionScreen(
    section: SettingsSectionType,
    onOpenChannels: () -> Unit,
    onBack: () -> Unit,
    onOpenExclusions: () -> Unit,
    onOpenProxy: () -> Unit,
    onLoggedOut: () -> Unit,
    viewModel: SettingsViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var confirmLogout by remember { mutableStateOf(false) }
    var confirmClearCache by remember { mutableStateOf(false) }

    val deleteConsentLauncher = LocalDeleteConsentLauncher.current
    CollectSnackbarMessages(viewModel.messages, snackbarHostState)
    val fileSharer = LocalFileSharer.current
    val logChooserTitle = stringResource(Res.string.settings_share_debug_log)
    LaunchedEffect(Unit) {
        viewModel.shareRequests.collect { request ->
            fileSharer.share(request.paths, request.mimeType, logChooserTitle)
        }
    }
    LaunchedEffect(Unit) {
        viewModel.deleteConsentRequests.collect { request ->
            deleteConsentLauncher.launch(request) { granted ->
                if (granted) viewModel.freeUpSpace()
            }
        }
    }

    val scrollState = rememberScrollState()
    val safeBottom = WindowInsets.navigationBars.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
    )

    ArzhivaAmbientCanvas(
        modifier = Modifier
            .fillMaxSize()
            .arzhivaBackdropBlur(active = confirmLogout || confirmClearCache)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ArzhivaTopBar(
                title = stringResource(section.titleRes),
                subtitle = stringResource(section.subtitleRes),
                onBack = onBack,
                backContentDescription = stringResource(Res.string.common_back)
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .windowInsetsPadding(safeBottom)
            ) {
                if (state.loading) {
                    ArzhivaResponsiveContainer(maxWidth = ArzhivaSpacing.MaxContentWidth) {
                        ArzhivaSkeletonList(
                            rows = 5,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
                        )
                    }
                } else {
                    ArzhivaResponsiveContainer(
                        maxWidth = ArzhivaSpacing.MaxContentWidth,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(scrollState)
                        ) {
                            Spacer(Modifier.height(14.dp))
                            when (section) {
                                SettingsSectionType.ACCOUNT -> AccountSection(
                                    onPickChannel = onOpenChannels,
                                    state = state,
                                    viewModel = viewModel,
                                    onLogout = { confirmLogout = true }
                                )

                                SettingsSectionType.BACKUP -> BackupSection(
                                    state = state,
                                    viewModel = viewModel,
                                    onOpenExclusions = onOpenExclusions
                                )

                                SettingsSectionType.STORAGE -> StorageSection(
                                    state = state,
                                    viewModel = viewModel,
                                    onClearCache = { confirmClearCache = true }
                                )

                                SettingsSectionType.PERMISSIONS ->
                                    PermissionsSection(viewModel.permissionChecker)

                                SettingsSectionType.SECURITY -> SecuritySection(state, viewModel)
                                SettingsSectionType.APPEARANCE -> AppearanceSection(state, viewModel)
                                SettingsSectionType.PLAYBACK -> PlaybackSection(state, viewModel)
                                SettingsSectionType.NOTIFICATIONS -> NotificationsSection(state, viewModel)
                                SettingsSectionType.ADVANCED -> AdvancedSection(
                                    state = state,
                                    viewModel = viewModel,
                                    onOpenProxy = onOpenProxy
                                )
                                SettingsSectionType.ABOUT -> AboutSection(state, viewModel)
                            }
                            Spacer(Modifier.height(28.dp + LocalBottomBarInset.current))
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

    if (confirmLogout) {
        ConfirmDialog(
            title = stringResource(Res.string.settings_log_telegram),
            message = stringResource(Res.string.settings_files_stay_telegram_channel),
            confirmLabel = stringResource(Res.string.settings_log),
            destructive = true,
            onConfirm = {
                confirmLogout = false
                viewModel.logout(onLoggedOut)
            },
            onDismiss = { confirmLogout = false }
        )
    }
    if (confirmClearCache) {
        ConfirmDialog(
            title = stringResource(Res.string.settings_clear_cache_title),
            message = stringResource(Res.string.settings_cached_previews_thumbnails_temporary),
            confirmLabel = stringResource(Res.string.settings_clear_cache_action),
            onConfirm = {
                confirmClearCache = false
                viewModel.clearCache()
            },
            onDismiss = { confirmClearCache = false }
        )
    }
}

internal val intervalOptions = listOf(1, 2, 4, 6, 12, 24, 48)

@Composable
internal fun intervalLabel(hours: Int): String =
    labelFor(Res.array.backup_interval_labels, intervalOptions, hours) { "$it h" }

internal val sizeLimitOptions = listOf(0, 100, 500, 1000, 2000, 4000)

@Composable
internal fun sizeLimitLabel(mb: Int): String =
    labelFor(Res.array.backup_size_limit_labels, sizeLimitOptions, mb) { "$it MB" }

internal val lockTimeoutOptions = listOf(0, 1, 5, 10, 15, 30)

@Composable
internal fun lockTimeoutLabel(minutes: Int): String =
    labelFor(Res.array.lock_timeout_labels, lockTimeoutOptions, minutes) { "$it min" }

internal val trashDayOptions = listOf(0, 1, 7, 30, 90, 365)

@Composable
internal fun trashDaysLabel(days: Int): String =
    labelFor(Res.array.trash_clear_labels, trashDayOptions, days) { "$it d" }

@Composable
internal fun labelFor(
    arrayId: StringArrayResource,
    values: List<Int>,
    value: Int,
    fallback: (Int) -> String
): String {
    val labels = stringArrayResource(arrayId)
    val index = values.indexOf(value)
    return labels.getOrNull(index) ?: fallback(value)
}
