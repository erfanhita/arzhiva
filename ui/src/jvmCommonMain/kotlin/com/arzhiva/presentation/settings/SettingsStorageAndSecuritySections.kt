package com.arzhiva.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arzhiva.presentation.common.Formatters
import com.arzhiva.presentation.common.UiText
import com.arzhiva.presentation.components.dialog.ChoiceDialog
import com.arzhiva.presentation.components.dialog.ConfirmDialog
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaInlineBanner
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.platform.system.LocalDeviceOwnerGate
import com.arzhiva.presentation.platform.system.LocalDownloadLocationConfigurable
import com.arzhiva.presentation.platform.picker.LocalFolderPicker
import com.arzhiva.presentation.platform.system.LocalPlatformCapabilities
import com.arzhiva.presentation.platform.picker.PickResult
import com.arzhiva.resources.Res
import com.arzhiva.resources.common_clear
import com.arzhiva.resources.common_free_space
import com.arzhiva.resources.settings_app_lock
import com.arzhiva.resources.settings_auto_clear_trash
import com.arzhiva.resources.settings_auto_lock
import com.arzhiva.resources.settings_block_screenshots
import com.arzhiva.resources.settings_block_screenshots_app_lock
import com.arzhiva.resources.settings_cache_current_size
import com.arzhiva.resources.settings_cache_limit
import com.arzhiva.resources.settings_change_passphrase
import com.arzhiva.resources.settings_clear_cache_action
import com.arzhiva.resources.settings_clear_thumbnails_action
import com.arzhiva.resources.settings_clear_thumbnails_title
import com.arzhiva.resources.settings_confirm_removing_lock
import com.arzhiva.resources.settings_delete_after_upload
import com.arzhiva.resources.settings_delete_after_upload_summary
import com.arzhiva.resources.settings_download_location
import com.arzhiva.resources.settings_download_location_default
import com.arzhiva.resources.settings_download_location_reset
import com.arzhiva.resources.settings_encrypt_thumbnails
import com.arzhiva.resources.settings_encrypt_uploads
import com.arzhiva.resources.settings_encryption_stays_off
import com.arzhiva.resources.settings_files_sealed_leaving_device
import com.arzhiva.resources.settings_free_up_none
import com.arzhiva.resources.settings_free_up_space_title
import com.arzhiva.resources.settings_free_up_subtitle
import com.arzhiva.resources.settings_gallery_previews_regenerated_browse
import com.arzhiva.resources.settings_hides_app_screenshots_screen
import com.arzhiva.resources.settings_key_backup_stored
import com.arzhiva.resources.settings_local_copies_files_already
import com.arzhiva.resources.settings_no_recovery_passphrase
import com.arzhiva.resources.settings_protects_cached_previews_device
import com.arzhiva.resources.settings_require_fingerprint_screen_lock
import com.arzhiva.resources.settings_required_before_encrypt
import com.arzhiva.resources.settings_restore_encryption_key
import com.arzhiva.resources.settings_set
import com.arzhiva.resources.settings_set_passphrase
import com.arzhiva.resources.settings_turn_off_app_lock
import com.arzhiva.resources.settings_unlock_files_encrypted_earlier
import com.arzhiva.resources.settings_uploads_stay_unencrypted_set
import org.jetbrains.compose.resources.stringResource
import com.arzhiva.resources.common_manage
import com.arzhiva.resources.set_cloud_backup
import com.arzhiva.resources.set_delete_cloud_key
import com.arzhiva.resources.set_delete_cloud_key_confirm
import com.arzhiva.resources.set_delete_cloud_key_desc
import com.arzhiva.resources.set_delete_cloud_key_title
import com.arzhiva.resources.set_delete_local_step1_confirm
import com.arzhiva.resources.set_delete_local_step1_title
import com.arzhiva.resources.set_delete_local_step2_confirm
import com.arzhiva.resources.set_delete_local_step2_title
import com.arzhiva.resources.set_device_key
import com.arzhiva.resources.set_enc_checking
import com.arzhiva.resources.set_enc_status
import com.arzhiva.resources.set_locked_files
import com.arzhiva.resources.set_locked_files_hint
import com.arzhiva.resources.set_manage_locked_files
import com.arzhiva.resources.set_replace_reset_key
import com.arzhiva.resources.set_replace_reset_key_desc

@Composable
internal fun StorageSection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onClearCache: () -> Unit
) {
    val prefs = state.preferences
    val reclaimable by viewModel.reclaimableBytes.collectAsStateWithLifecycle()
    var showTrashDialog by remember { mutableStateOf(false) }
    var confirmFreeUpSpace by remember { mutableStateOf(false) }
    var confirmClearThumbnails by remember { mutableStateOf(false) }

    if (confirmClearThumbnails) {
        ConfirmDialog(
            title = stringResource(Res.string.settings_clear_thumbnails_title),
            message = stringResource(Res.string.settings_gallery_previews_regenerated_browse),
            confirmLabel = stringResource(Res.string.common_clear),
            onConfirm = {
                confirmClearThumbnails = false
                viewModel.clearThumbnails()
            },
            onDismiss = { confirmClearThumbnails = false }
        )
    }

    if (confirmFreeUpSpace) {
        ConfirmDialog(
            title = stringResource(
                Res.string.settings_free_up_space_title,
                Formatters.bytes(reclaimable)
            ),
            message = stringResource(Res.string.settings_local_copies_files_already),
            confirmLabel = stringResource(Res.string.common_free_space),
            destructive = true,
            onConfirm = {
                confirmFreeUpSpace = false
                viewModel.freeUpSpace()
            },
            onDismiss = { confirmFreeUpSpace = false }
        )
    }

    var deleteAfterUploadStep by remember { mutableStateOf(0) }

    if (deleteAfterUploadStep == 1) {
        ConfirmDialog(
            title = stringResource(Res.string.set_delete_local_step1_title),
            message = "Once a file is backed up and verified in your Telegram drive, its local copy on this device will be removed to save space. Files pinned for offline access are never removed.",
            confirmLabel = stringResource(Res.string.set_delete_local_step1_confirm),
            destructive = true,
            onConfirm = { deleteAfterUploadStep = 2 },
            onDismiss = { deleteAfterUploadStep = 0 }
        )
    }

    if (deleteAfterUploadStep == 2) {
        ConfirmDialog(
            title = stringResource(Res.string.set_delete_local_step2_title),
            message = "Are you sure you want to enable automatic deletion of backed-up files from this device? Only enable this if you intentionally want local copies removed after upload.",
            confirmLabel = stringResource(Res.string.set_delete_local_step2_confirm),
            destructive = true,
            onConfirm = {
                deleteAfterUploadStep = 0
                viewModel.update { it.copy(deleteAfterUpload = true) }
            },
            onDismiss = { deleteAfterUploadStep = 0 }
        )
    }

    if (showTrashDialog) {
        ChoiceDialog(
            title = stringResource(Res.string.settings_auto_clear_trash),
            options = trashDayOptions.map { it to trashDaysLabel(it) },
            selected = prefs.trashAutoClearDays,
            onSelect = { days ->
                showTrashDialog = false
                viewModel.update { it.copy(trashAutoClearDays = days) }
            },
            onDismiss = { showTrashDialog = false }
        )
    }

    val downloadLocationConfigurable = LocalDownloadLocationConfigurable.current
    val downloadFolderPicker = LocalFolderPicker.current
    SettingsGroup {
        add(visible = downloadLocationConfigurable) {
            SettingsClickRow(
                title = stringResource(Res.string.settings_download_location),
                subtitle = prefs.downloadDirectory
                    ?: stringResource(Res.string.settings_download_location_default),
                onClick = {
                    downloadFolderPicker.pick { result ->
                        if (result is PickResult.Picked) {
                            viewModel.update { it.copy(downloadDirectory = result.path) }
                        }
                    }
                }
            )
        }
        add(visible = downloadLocationConfigurable && prefs.downloadDirectory != null) {
            SettingsClickRow(
                title = stringResource(Res.string.settings_download_location_reset),
                subtitle = stringResource(Res.string.settings_download_location_default),
                onClick = { viewModel.update { it.copy(downloadDirectory = null) } }
            )
        }
        add {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_delete_after_upload),
                subtitle = stringResource(Res.string.settings_delete_after_upload_summary),
                checked = prefs.deleteAfterUpload,
                onChange = { value ->
                    if (value) {
                        deleteAfterUploadStep = 1
                    } else {
                        viewModel.update { it.copy(deleteAfterUpload = false) }
                    }
                }
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.common_free_space),
                subtitle = if (reclaimable > 0) {
                    stringResource(
                        Res.string.settings_free_up_subtitle,
                        Formatters.bytes(reclaimable)
                    )
                } else {
                    stringResource(Res.string.settings_free_up_none)
                },
                onClick = {
                    if (reclaimable > 0) {
                        confirmFreeUpSpace = true
                    } else {
                        viewModel.reportNothingToFree()
                    }
                }
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_clear_cache_action),
                subtitle = stringResource(
                    Res.string.settings_cache_current_size,
                    Formatters.bytes(state.cacheStats.totalBytes)
                ),
                onClick = onClearCache
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_clear_thumbnails_action),
                subtitle = Formatters.bytes(state.cacheStats.thumbnailBytes),
                onClick = { confirmClearThumbnails = true }
            )
        }
        add {
            SettingsSliderRow(
                title = stringResource(Res.string.settings_cache_limit),
                value = prefs.maxCacheSizeMb / 256,
                range = 1..16,
                onChange = { value ->
                    viewModel.update { it.copy(maxCacheSizeMb = value * 256) }
                },
                valueLabel = { Formatters.bytes(it * 256L * 1024 * 1024) }
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_auto_clear_trash),
                subtitle = trashDaysLabel(prefs.trashAutoClearDays),
                onClick = { showTrashDialog = true }
            )
        }
    }
}

@Composable
internal fun SecuritySection(state: SettingsUiState, viewModel: SettingsViewModel) {
    val palette = LocalArzhivaPalette.current
    val encryptionOffMessage = UiText.Resource(Res.string.settings_encryption_stays_off)
    val prefs = state.preferences
    val deviceOwnerGate = LocalDeviceOwnerGate.current
    val keyBackupWorking by viewModel.keyBackupWorking.collectAsStateWithLifecycle()
    val encryptionStatus by viewModel.encryptionStatus.collectAsStateWithLifecycle()
    val encryptionStatusLoading by viewModel.encryptionStatusLoading.collectAsStateWithLifecycle()
    val lockedFiles by viewModel.lockedFiles.collectAsStateWithLifecycle()
    val lockedFilesLoading by viewModel.lockedFilesLoading.collectAsStateWithLifecycle()
    val lockedCount by viewModel.activeDriveLockedCount.collectAsStateWithLifecycle()
    val lockPromptTitle = stringResource(Res.string.settings_turn_off_app_lock)
    val lockPromptSubtitle = stringResource(Res.string.settings_confirm_removing_lock)
    var showLockTimeoutDialog by remember { mutableStateOf(false) }
    var showKeyBackupDialog by remember { mutableStateOf(false) }
    var showKeyRestoreDialog by remember { mutableStateOf(false) }
    var showLockedFilesDialog by remember { mutableStateOf(false) }
    var showResetKeyDialog by remember { mutableStateOf(false) }
    var confirmDeleteBackup by remember { mutableStateOf(false) }
    val keyHint by viewModel.keyHint.collectAsStateWithLifecycle()
    var enablingEncryption by remember { mutableStateOf(false) }

    LaunchedEffect(prefs.storageChatId) {
        viewModel.refreshEncryptionStatus()
    }

    if (showKeyBackupDialog) {
        KeyBackupDialog(
            working = keyBackupWorking,
            onConfirm = { passphrase, hint ->
                showKeyBackupDialog = false
                viewModel.backUpEncryptionKey(passphrase, hint, enablingEncryption)
                enablingEncryption = false
            },
            onDismiss = {
                showKeyBackupDialog = false
                if (enablingEncryption) {
                    enablingEncryption = false
                    viewModel.notify(encryptionOffMessage)
                }
            }
        )
    }
    if (showKeyRestoreDialog) {
        KeyRestoreDialog(
            working = keyBackupWorking,
            hint = keyHint,
            onShowHint = viewModel::loadKeyHint,
            onConfirm = { passphrase ->
                showKeyRestoreDialog = false
                viewModel.restoreEncryptionKey(passphrase)
            },
            onDismiss = { showKeyRestoreDialog = false }
        )
    }
    if (showLockedFilesDialog) {
        LockedFilesDialog(
            loading = lockedFilesLoading,
            working = keyBackupWorking,
            files = lockedFiles,
            onDeleteOne = viewModel::deleteLockedFile,
            onDeleteAll = {
                showLockedFilesDialog = false
                viewModel.deleteAllLockedFiles()
            },
            onDismiss = { showLockedFilesDialog = false }
        )
    }
    if (showResetKeyDialog) {
        ResetEncryptionKeyDialog(
            working = keyBackupWorking,
            lockedFileCount = lockedCount,
            onConfirm = { newPassphrase, hint, deleteLocked ->
                showResetKeyDialog = false
                viewModel.resetEncryptionKey(newPassphrase, hint, deleteLocked)
            },
            onDismiss = { showResetKeyDialog = false }
        )
    }
    if (confirmDeleteBackup) {
        ConfirmDialog(
            title = stringResource(Res.string.set_delete_cloud_key_title),
            message = "Removes the encrypted key backup file from your Telegram drive. Your key stays on this device, but you will not be able to restore it on another device until you save a new backup.",
            confirmLabel = stringResource(Res.string.set_delete_cloud_key_confirm),
            destructive = true,
            onConfirm = {
                confirmDeleteBackup = false
                viewModel.deleteCloudKeyBackup()
            },
            onDismiss = { confirmDeleteBackup = false }
        )
    }

    if (lockedCount > 0) {
        ArzhivaInlineBanner(
            title = if (lockedCount == 1) "1 locked encrypted file found" else "$lockedCount locked encrypted files found",
            subtitle = stringResource(Res.string.set_locked_files_hint),
            icon = Icons.Filled.Warning,
            tone = ArzhivaTone.AMBER,
            actionLabel = stringResource(Res.string.common_manage),
            onAction = {
                viewModel.loadLockedFiles()
                showLockedFilesDialog = true
            },
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(Modifier.height(12.dp))
    }

    if (prefs.encryptFiles && !prefs.keyBackupCreated) {
        KeyBackupWarning(
            onSetPassphrase = {
                enablingEncryption = false
                showKeyBackupDialog = true
            }
        )
        Spacer(Modifier.height(12.dp))
    }

    EncryptionStatusCard(
        loading = encryptionStatusLoading && encryptionStatus == null,
        hasLocalKey = encryptionStatus?.hasLocalKey == true,
        hasCloudBackup = encryptionStatus?.hasCloudBackup ?: prefs.keyBackupCreated,
        backupHint = encryptionStatus?.backupHint,
        lockedCount = lockedCount,
        lockedTotalBytes = encryptionStatus?.lockedTotalBytes ?: 0L
    )
    Spacer(Modifier.height(12.dp))

    if (showLockTimeoutDialog) {
        ChoiceDialog(
            title = stringResource(Res.string.settings_auto_lock),
            options = lockTimeoutOptions.map { it to lockTimeoutLabel(it) },
            selected = prefs.autoLockTimeoutMinutes,
            onSelect = { minutes ->
                showLockTimeoutDialog = false
                viewModel.update { it.copy(autoLockTimeoutMinutes = minutes) }
            },
            onDismiss = { showLockTimeoutDialog = false }
        )
    }

    val capabilities = LocalPlatformCapabilities.current
    val hasLocalKey = encryptionStatus?.hasLocalKey == true
    val hasCloudBackup = encryptionStatus?.hasCloudBackup ?: prefs.keyBackupCreated
    SettingsGroup {
        add(visible = capabilities.supportsAppLock) {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_app_lock),
                subtitle = stringResource(Res.string.settings_require_fingerprint_screen_lock),
                checked = prefs.appLockEnabled,
                onChange = { value ->
                    if (value) {
                        viewModel.update { it.copy(appLockEnabled = true) }
                    } else {
                        deviceOwnerGate.require(
                            title = lockPromptTitle,
                            subtitle = lockPromptSubtitle,
                            onDenied = { error ->
                                error?.let { viewModel.notify(UiText.Plain(it)) }
                            }
                        ) {
                            viewModel.update { it.copy(appLockEnabled = false) }
                        }
                    }
                }
            )
        }
        add(visible = capabilities.supportsAppLock && prefs.appLockEnabled) {
            SettingsClickRow(
                title = stringResource(Res.string.settings_auto_lock),
                subtitle = lockTimeoutLabel(prefs.autoLockTimeoutMinutes),
                onClick = { showLockTimeoutDialog = true }
            )
        }
        add(visible = capabilities.supportsScreenCaptureBlocking) {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_block_screenshots),
                subtitle = if (prefs.appLockEnabled) {
                    stringResource(Res.string.settings_block_screenshots_app_lock)
                } else {
                    stringResource(Res.string.settings_hides_app_screenshots_screen)
                },
                checked = prefs.blockScreenCapture || prefs.appLockEnabled,
                enabled = !prefs.appLockEnabled,
                onChange = { value ->
                    viewModel.update { it.copy(blockScreenCapture = value) }
                }
            )
        }
        add {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_encrypt_uploads),
                subtitle = stringResource(Res.string.settings_files_sealed_leaving_device),
                checked = prefs.encryptFiles,
                onChange = { value ->
                    if (value) {
                        if (prefs.keyBackupCreated && hasLocalKey) {
                            viewModel.enableEncryption()
                        } else {
                            enablingEncryption = true
                            showKeyBackupDialog = true
                        }
                    } else {
                        viewModel.disableEncryption()
                    }
                }
            )
        }
        add(visible = prefs.encryptFiles || hasLocalKey) {
            SettingsClickRow(
                title = if (hasCloudBackup) {
                    stringResource(Res.string.settings_change_passphrase)
                } else {
                    stringResource(Res.string.settings_set_passphrase)
                },
                subtitle = if (hasCloudBackup) {
                    stringResource(Res.string.settings_key_backup_stored)
                } else {
                    stringResource(Res.string.settings_required_before_encrypt)
                },
                onClick = {
                    enablingEncryption = false
                    showKeyBackupDialog = true
                }
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_restore_encryption_key),
                subtitle = stringResource(Res.string.settings_unlock_files_encrypted_earlier),
                onClick = { showKeyRestoreDialog = true }
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.set_manage_locked_files),
                subtitle = when {
                    lockedCount > 0 -> {
                        val sizePart = (encryptionStatus?.lockedTotalBytes ?: 0L)
                            .takeIf { it > 0L }
                            ?.let { " (${Formatters.bytes(it)})" }
                            .orEmpty()
                        "$lockedCount unreadable file${if (lockedCount == 1) "" else "s"}$sizePart — view or delete from Telegram"
                    }

                    else -> "Inspect or remove unreadable encrypted files on this drive"
                },
                titleColor = if (lockedCount > 0) palette.vaultAmber else null,
                onClick = {
                    viewModel.loadLockedFiles()
                    showLockedFilesDialog = true
                }
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.set_replace_reset_key),
                subtitle = stringResource(Res.string.set_replace_reset_key_desc),
                onClick = { showResetKeyDialog = true }
            )
        }
        add(visible = hasCloudBackup) {
            SettingsClickRow(
                title = stringResource(Res.string.set_delete_cloud_key),
                subtitle = stringResource(Res.string.set_delete_cloud_key_desc),
                titleColor = palette.statusDanger,
                onClick = { confirmDeleteBackup = true }
            )
        }
        add {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_encrypt_thumbnails),
                subtitle = stringResource(Res.string.settings_protects_cached_previews_device),
                checked = prefs.encryptThumbnails,
                onChange = { value ->
                    viewModel.update { it.copy(encryptThumbnails = value) }
                }
            )
        }
    }
}

@Composable
private fun EncryptionStatusCard(
    loading: Boolean,
    hasLocalKey: Boolean,
    hasCloudBackup: Boolean,
    backupHint: String?,
    lockedCount: Int,
    lockedTotalBytes: Long
) {
    val palette = LocalArzhivaPalette.current
    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.ELEVATED,
        shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = stringResource(Res.string.set_enc_status),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.inkPrimary
            )
            if (loading) {
                Text(
                    text = stringResource(Res.string.set_enc_checking),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
            } else {
                StatusLine(
                    label = stringResource(Res.string.set_device_key),
                    value = if (hasLocalKey) "Active on this device" else "Not loaded",
                    valueColor = if (hasLocalKey) palette.accentPrimary else palette.inkSecondary
                )
                StatusLine(
                    label = stringResource(Res.string.set_cloud_backup),
                    value = when {
                        hasCloudBackup && !backupHint.isNullOrBlank() -> "Saved (Hint: $backupHint)"
                        hasCloudBackup -> "Saved in Telegram"
                        else -> "Not backed up"
                    },
                    valueColor = if (hasCloudBackup) palette.accentPrimary else palette.inkSecondary
                )
                StatusLine(
                    label = stringResource(Res.string.set_locked_files),
                    value = if (lockedCount == 0) {
                        "None"
                    } else {
                        val sizePart = lockedTotalBytes.takeIf { it > 0L }?.let { " · ${Formatters.bytes(it)}" }.orEmpty()
                        "$lockedCount unreadable$sizePart"
                    },
                    valueColor = if (lockedCount > 0) palette.vaultAmber else palette.accentPrimary
                )
            }
        }
    }
}

@Composable
private fun StatusLine(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color
) {
    val palette = LocalArzhivaPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = valueColor
        )
    }
}

@Composable
private fun KeyBackupWarning(onSetPassphrase: () -> Unit) {
    ArzhivaInlineBanner(
        title = stringResource(Res.string.settings_no_recovery_passphrase),
        subtitle = stringResource(Res.string.settings_uploads_stay_unencrypted_set),
        icon = Icons.Filled.Warning,
        tone = ArzhivaTone.DANGER,
        actionLabel = stringResource(Res.string.settings_set),
        onAction = onSetPassphrase,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}
