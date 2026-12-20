package com.arzhiva.presentation.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arzhiva.core.telegram.TelegramConnectionState
import com.arzhiva.domain.sync.SyncConflictPolicy
import com.arzhiva.presentation.common.UiText
import com.arzhiva.presentation.components.dialog.ChoiceDialog
import com.arzhiva.presentation.components.dialog.ConfirmDialog
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.ArzhivaGlassSwitch
import com.arzhiva.presentation.designsystem.ArzhivaInlineBanner
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.pairing.ShareDevicePairingDialog
import com.arzhiva.presentation.platform.picker.LocalFolderPicker
import com.arzhiva.presentation.platform.system.LocalPlatformCapabilities
import com.arzhiva.presentation.platform.system.LocalStandardFolders
import com.arzhiva.presentation.platform.picker.PickResult
import com.arzhiva.resources.Res
import com.arzhiva.resources.backup_folder_remove_message
import com.arzhiva.resources.backup_folder_subtitle
import com.arzhiva.resources.backup_interval_with_sweep
import com.arzhiva.resources.common_storage_channels
import com.arzhiva.resources.rebuild_indexed_files
import com.arzhiva.resources.settings_add_another_folder
import com.arzhiva.resources.settings_automatic_backup
import com.arzhiva.resources.settings_back_new_files_instantly
import com.arzhiva.resources.settings_back_new_media_instantly
import com.arzhiva.resources.settings_backup_folders_title
import com.arzhiva.resources.settings_backup_interval
import com.arzhiva.resources.settings_choose_folder_device
import com.arzhiva.resources.settings_exclusions
import com.arzhiva.resources.settings_files_folders_skipped_backup
import com.arzhiva.resources.settings_folder_unreadable
import com.arzhiva.resources.settings_log
import com.arzhiva.resources.settings_no_folders_selected
import com.arzhiva.resources.settings_only_charging
import com.arzhiva.resources.settings_reading_channel
import com.arzhiva.resources.settings_rebuild_index_telegram
import com.arzhiva.resources.settings_remove
import com.arzhiva.resources.settings_remove_backup_folder
import com.arzhiva.resources.settings_removes_session_stored_api
import com.arzhiva.resources.settings_restores_file_list
import com.arzhiva.resources.settings_skip_files_larger_than
import com.arzhiva.resources.settings_start_with_computer
import com.arzhiva.resources.settings_start_with_computer_summary
import com.arzhiva.resources.settings_state_connected
import com.arzhiva.resources.settings_state_connecting
import com.arzhiva.resources.settings_state_syncing
import com.arzhiva.resources.settings_state_waiting_network
import com.arzhiva.resources.settings_telegram_section_title
import com.arzhiva.resources.settings_switch_drives_create_another
import com.arzhiva.resources.settings_telegram_account
import com.arzhiva.resources.settings_uploads_new_files_soon
import com.arzhiva.resources.settings_uploads_photos_videos_soon
import com.arzhiva.resources.settings_wi_fi_only
import com.arzhiva.resources.settings_wi_fi_only_summary
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import com.arzhiva.resources.set_sync_conflict_policy
import com.arzhiva.resources.set_sync_conflict_title
import com.arzhiva.resources.set_sync_devices_subtitle
import com.arzhiva.resources.set_sync_devices_title
import com.arzhiva.resources.set_tg_login_subtitle
import com.arzhiva.resources.set_tg_login_title
import com.arzhiva.resources.set_tg_not_signed_in
import com.arzhiva.resources.set_workspace_clouds

@Composable
internal fun AccountSection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onPickChannel: () -> Unit,
    onConnectTelegram: () -> Unit = {},
    onLogout: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val indexedSoFar by viewModel.indexedSoFar.collectAsStateWithLifecycle()
    var showPairingDialog by remember { mutableStateOf(false) }

    if (showPairingDialog) {
        ShareDevicePairingDialog(onDismiss = { showPairingDialog = false })
    }

    SettingsSectionTitle(title = stringResource(Res.string.settings_telegram_section_title))
    SettingsGroup {
        if (!state.preferences.onboardingComplete) {
            add {
                SettingsClickRow(
                    title = stringResource(Res.string.settings_telegram_account),
                    subtitle = stringResource(Res.string.set_tg_not_signed_in),
                    onClick = onConnectTelegram
                )
            }
            add {
                SettingsClickRow(
                    title = stringResource(Res.string.set_tg_login_title),
                    subtitle = stringResource(Res.string.set_tg_login_subtitle),
                    titleColor = palette.accentPrimary,
                    onClick = onConnectTelegram
                )
            }
        } else {
            add {
                SettingsClickRow(
                    title = state.user?.let {
                        listOf(it.firstName, it.lastName).filter(String::isNotBlank)
                            .joinToString(" ")
                    } ?: stringResource(Res.string.settings_telegram_account),
                    subtitle = buildString {
                        state.user?.phoneNumber?.let { append("+$it · ") }
                        append(
                            when (state.connection) {
                                TelegramConnectionState.READY -> stringResource(Res.string.settings_state_connected)
                                TelegramConnectionState.UPDATING -> stringResource(Res.string.settings_state_syncing)
                                TelegramConnectionState.CONNECTING -> stringResource(Res.string.settings_state_connecting)
                                TelegramConnectionState.WAITING_FOR_NETWORK ->
                                    stringResource(Res.string.settings_state_waiting_network)
                            }
                        )
                        if (state.user?.isPremium == true) append(" · Premium")
                    },
                    onClick = { }
                )
            }
            add {
                SettingsClickRow(
                    title = stringResource(Res.string.settings_rebuild_index_telegram),
                    subtitle = when {
                        state.syncing && indexedSoFar > 0 -> pluralStringResource(
                            Res.plurals.rebuild_indexed_files,
                            indexedSoFar,
                            indexedSoFar
                        )
                        state.syncing -> stringResource(Res.string.settings_reading_channel)
                        else -> stringResource(Res.string.settings_restores_file_list)
                    },
                    onClick = { if (!state.syncing) viewModel.resync() },
                    trailing = if (state.syncing) {
                        {
                            CircularProgressIndicator(
                                color = palette.accentPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else null
                )
            }
            add {
                SettingsClickRow(
                    title = stringResource(Res.string.settings_log),
                    subtitle = stringResource(Res.string.settings_removes_session_stored_api),
                    titleColor = palette.statusDanger,
                    onClick = onLogout
                )
            }
        }
    }

    SettingsSectionTitle(title = stringResource(Res.string.set_workspace_clouds))
    SettingsGroup {
        add {
            SettingsClickRow(
                title = stringResource(Res.string.common_storage_channels),
                subtitle = stringResource(Res.string.settings_switch_drives_create_another),
                onClick = onPickChannel
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.set_sync_devices_title),
                subtitle = stringResource(Res.string.set_sync_devices_subtitle),
                onClick = { showPairingDialog = true }
            )
        }
    }
}

@Composable
internal fun BackupSection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onOpenExclusions: () -> Unit
) {
    val prefs = state.preferences
    val capabilities = LocalPlatformCapabilities.current
    var folderToRemove by remember { mutableStateOf<String?>(null) }
    val folderUnreadableMessage = UiText.Resource(Res.string.settings_folder_unreadable)
    val folderPicker = LocalFolderPicker.current
    val onPickBackupFolder = {
        folderPicker.pick { result ->
            when (result) {
                is PickResult.Canceled -> Unit
                is PickResult.Unreadable -> viewModel.notify(folderUnreadableMessage)
                is PickResult.Picked -> viewModel.addBackupFolder(result.path)
            }
        }
    }
    var showIntervalDialog by remember { mutableStateOf(false) }
    var showSizeLimitDialog by remember { mutableStateOf(false) }
    var showConflictPolicyDialog by remember { mutableStateOf(false) }

    if (showConflictPolicyDialog) {
        ChoiceDialog(
            title = stringResource(Res.string.set_sync_conflict_title),
            options = listOf(
                SyncConflictPolicy.KEEP_BOTH to "Keep both copies (numbered backup)",
                SyncConflictPolicy.PREFER_NEWER to "Prefer newer modified timestamp",
                SyncConflictPolicy.PREFER_LOCAL to "Prefer local file version",
                SyncConflictPolicy.PREFER_REMOTE to "Prefer existing remote copy"
            ),
            selected = prefs.syncConflictPolicy,
            onSelect = { policy ->
                showConflictPolicyDialog = false
                viewModel.setSyncConflictPolicy(policy)
            },
            onDismiss = { showConflictPolicyDialog = false }
        )
    }

    if (showIntervalDialog) {
        ChoiceDialog(
            title = stringResource(Res.string.settings_backup_interval),
            options = intervalOptions.map { it to intervalLabel(it) },
            selected = prefs.backupIntervalHours,
            onSelect = { hours ->
                showIntervalDialog = false
                viewModel.update { it.copy(backupIntervalHours = hours) }
            },
            onDismiss = { showIntervalDialog = false }
        )
    }
    if (showSizeLimitDialog) {
        ChoiceDialog(
            title = stringResource(Res.string.settings_skip_files_larger_than),
            options = sizeLimitOptions.map { it to sizeLimitLabel(it) },
            selected = prefs.backupMaxFileSizeMb,
            onSelect = { limit ->
                showSizeLimitDialog = false
                viewModel.update { it.copy(backupMaxFileSizeMb = limit) }
            },
            onDismiss = { showSizeLimitDialog = false }
        )
    }

    folderToRemove?.let { folder ->
        ConfirmDialog(
            title = stringResource(Res.string.settings_remove_backup_folder),
            message = stringResource(Res.string.backup_folder_remove_message, folder),
            confirmLabel = stringResource(Res.string.settings_remove),
            destructive = true,
            onConfirm = {
                folderToRemove = null
                viewModel.removeBackupFolder(folder)
            },
            onDismiss = { folderToRemove = null }
        )
    }

    SettingsGroup {
        add {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_automatic_backup),
                checked = prefs.autoBackupEnabled,
                onChange = { value ->
                    viewModel.update { it.copy(autoBackupEnabled = value) }
                }
            )
        }
        add(visible = prefs.autoBackupEnabled) {
            SettingsSwitchRow(
                title = stringResource(
                    if (capabilities.supportsBackupConditions) {
                        Res.string.settings_back_new_media_instantly
                    } else {
                        Res.string.settings_back_new_files_instantly
                    }
                ),
                subtitle = stringResource(
                    if (capabilities.supportsBackupConditions) {
                        Res.string.settings_uploads_photos_videos_soon
                    } else {
                        Res.string.settings_uploads_new_files_soon
                    }
                ),
                checked = prefs.instantBackupEnabled,
                onChange = { value ->
                    viewModel.update { it.copy(instantBackupEnabled = value) }
                }
            )
        }
        add(visible = prefs.autoBackupEnabled && capabilities.supportsStartWithComputer) {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_start_with_computer),
                subtitle = stringResource(Res.string.settings_start_with_computer_summary),
                checked = prefs.startWithComputer,
                onChange = { value ->
                    viewModel.update { it.copy(startWithComputer = value) }
                }
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_backup_interval),
                subtitle = if (prefs.instantBackupEnabled && prefs.autoBackupEnabled) {
                    stringResource(
                        Res.string.backup_interval_with_sweep,
                        intervalLabel(prefs.backupIntervalHours)
                    )
                } else {
                    intervalLabel(prefs.backupIntervalHours)
                },
                onClick = { showIntervalDialog = true }
            )
        }
        add(visible = capabilities.supportsBackupConditions) {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_wi_fi_only),
                subtitle = stringResource(Res.string.settings_wi_fi_only_summary),
                checked = prefs.backupWifiOnly,
                onChange = { value -> viewModel.update { it.copy(backupWifiOnly = value) } }
            )
        }
        add(visible = capabilities.supportsBackupConditions) {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_only_charging),
                checked = prefs.backupChargingOnly,
                onChange = { value ->
                    viewModel.update { it.copy(backupChargingOnly = value) }
                }
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_skip_files_larger_than),
                subtitle = sizeLimitLabel(prefs.backupMaxFileSizeMb),
                onClick = { showSizeLimitDialog = true }
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.set_sync_conflict_policy),
                subtitle = when (prefs.syncConflictPolicy) {
                    SyncConflictPolicy.KEEP_BOTH -> "Keep both copies · 3-way safety guard active"
                    SyncConflictPolicy.PREFER_NEWER -> "Prefer newer timestamp · 3-way safety guard active"
                    SyncConflictPolicy.PREFER_LOCAL -> "Prefer local version · 3-way safety guard active"
                    SyncConflictPolicy.PREFER_REMOTE -> "Prefer remote copy · 3-way safety guard active"
                },
                onClick = { showConflictPolicyDialog = true }
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_exclusions),
                subtitle = stringResource(Res.string.settings_files_folders_skipped_backup),
                onClick = onOpenExclusions
            )
        }
    }

    SettingsSectionTitle(stringResource(Res.string.settings_backup_folders_title))

    val backupFolders by viewModel.backupFolders.collectAsStateWithLifecycle()
    val pausedFolders by viewModel.pausedBackupFolders.collectAsStateWithLifecycle()

    if (prefs.autoBackupEnabled && (backupFolders - pausedFolders).isEmpty()) {
        ArzhivaInlineBanner(
            title = stringResource(Res.string.settings_no_folders_selected),
            icon = Icons.Filled.Warning,
            tone = ArzhivaTone.DANGER,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )
        Spacer(Modifier.height(8.dp))
    }

    val standardFolders = LocalStandardFolders.current
    val standardPaths = standardFolders.map { it.path }.toSet()
    val customFolders = backupFolders.filterNot { it in standardPaths }
    SettingsGroup {
        standardFolders.forEach { folder ->
            add {
                SettingsSwitchRow(
                    title = stringResource(folder.label),
                    subtitle = folder.path,
                    checked = folder.path in backupFolders,
                    onChange = { checked ->
                        if (checked) {
                            viewModel.addBackupFolder(folder.path)
                        } else {
                            viewModel.removeBackupFolder(folder.path)
                        }
                    }
                )
            }
        }
        customFolders.forEach { folder ->
            add {
                SettingsClickRow(
                    title = folder.trimEnd('/', '\\')
                        .substringAfterLast('/')
                        .substringAfterLast('\\'),
                    subtitle = stringResource(Res.string.backup_folder_subtitle, folder),
                    onClick = { folderToRemove = folder },
                    trailing = {
                        ArzhivaGlassSwitch(
                            checked = folder !in pausedFolders,
                            onCheckedChange = { on ->
                                viewModel.setBackupFolderPaused(folder, paused = !on)
                            }
                        )
                    }
                )
            }
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_add_another_folder),
                subtitle = stringResource(Res.string.settings_choose_folder_device),
                onClick = { onPickBackupFolder() }
            )
        }
    }
}
