package com.arzhiva.presentation.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.filled.AddAPhoto
import com.arzhiva.presentation.designsystem.icons.filled.Close
import com.arzhiva.presentation.designsystem.icons.filled.CloudDone
import com.arzhiva.presentation.designsystem.icons.filled.CloudQueue
import com.arzhiva.presentation.designsystem.icons.filled.Photo
import com.arzhiva.presentation.designsystem.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import com.arzhiva.presentation.permissions.AppPermission
import com.arzhiva.presentation.permissions.PermissionChecker
import com.arzhiva.domain.model.DriveChannel
import com.arzhiva.presentation.common.UiText
import com.arzhiva.presentation.common.resolve
import com.arzhiva.presentation.components.menu.ChannelAvatar
import com.arzhiva.presentation.components.pointer.dpadExit
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassTextField
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaPrimaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.platform.picker.LocalImagePicker
import com.arzhiva.presentation.platform.system.LocalPermissionRequester
import com.arzhiva.presentation.platform.system.LocalSystemScreens
import com.arzhiva.presentation.platform.picker.PickResult
import java.io.File
import com.arzhiva.resources.Res
import com.arzhiva.resources.backup
import com.arzhiva.resources.common_try_again
import com.arzhiva.resources.onboarding_allow_all_files
import com.arzhiva.resources.onboarding_allow_media
import com.arzhiva.resources.onboarding_channel_files_in_channel
import com.arzhiva.resources.onboarding_choose_drive
import com.arzhiva.resources.onboarding_continue
import com.arzhiva.resources.onboarding_continue_without
import com.arzhiva.resources.onboarding_drive_created_desc
import com.arzhiva.resources.onboarding_drive_ready
import com.arzhiva.resources.onboarding_files_access_covers_documents
import com.arzhiva.resources.onboarding_looking_for_drives
import com.arzhiva.resources.onboarding_arzhiva_needs_media_files
import com.arzhiva.resources.onboarding_no_drive_yet
import com.arzhiva.resources.onboarding_opening
import com.arzhiva.resources.onboarding_pick_drive_desc
import com.arzhiva.resources.onboarding_section_behavior
import com.arzhiva.resources.onboarding_section_folders
import com.arzhiva.resources.onboarding_single_drive_desc
import com.arzhiva.resources.onboarding_storage_access
import com.arzhiva.resources.onboarding_toggle_auto_backup
import com.arzhiva.resources.onboarding_toggle_camera
import com.arzhiva.resources.onboarding_toggle_movies
import com.arzhiva.resources.onboarding_toggle_pictures
import com.arzhiva.resources.onboarding_toggle_wifi_only
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import com.arzhiva.resources.onb_create_drive_desc
import com.arzhiva.resources.onb_create_drive_title
import com.arzhiva.resources.onb_drive_name_label
import com.arzhiva.resources.onb_drive_photo_cd
import com.arzhiva.resources.onb_drive_photo_hint
import com.arzhiva.resources.onb_how_backup_body
import com.arzhiva.resources.onb_how_backup_desc
import com.arzhiva.resources.onb_how_backup_title
import com.arzhiva.resources.onb_remove_photo_cd

@Composable
internal fun PermissionsStep(working: Boolean, onResolved: () -> Unit) {
    var mediaRequested by rememberSaveable { mutableStateOf(false) }
    val mediaPermissions = listOf(AppPermission.MEDIA_IMAGES, AppPermission.MEDIA_VIDEO, AppPermission.NOTIFICATIONS)
    val permissionChecker = koinInject<PermissionChecker>()
    val permissionRequester = LocalPermissionRequester.current
    val systemScreens = LocalSystemScreens.current

    fun mediaAccess(): Boolean = mediaPermissions.all { permissionChecker.isGranted(it) }
    var mediaGranted by remember { mutableStateOf(mediaAccess()) }
    var allFilesGranted by remember { mutableStateOf(permissionChecker.hasAllFilesAccess()) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                mediaGranted = mediaAccess()
                allFilesGranted = permissionChecker.hasAllFilesAccess()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    OnboardingPage(
        icon = Icons.Filled.Photo,
        title = stringResource(Res.string.onboarding_storage_access),
        description = stringResource(Res.string.onboarding_arzhiva_needs_media_files)
    ) {
        val askForMedia = !mediaGranted && !mediaRequested
        ArzhivaPrimaryButton(
            text = when {
                working -> stringResource(Res.string.onboarding_looking_for_drives)
                askForMedia -> stringResource(Res.string.onboarding_allow_media)
                !allFilesGranted -> stringResource(Res.string.onboarding_allow_all_files)
                else -> stringResource(Res.string.onboarding_continue)
            },
            enabled = !working,
            loading = working,
            onClick = {
                when {
                    askForMedia -> permissionRequester.request(mediaPermissions) { mediaRequested = true }
                    !allFilesGranted -> systemScreens.openAllFilesAccess()
                    else -> onResolved()
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        if ((mediaRequested || mediaGranted) && !allFilesGranted) {
            Spacer(Modifier.height(12.dp))
            Text(stringResource(Res.string.onboarding_files_access_covers_documents), style = MaterialTheme.typography.bodySmall, color = LocalArzhivaPalette.current.inkSecondary)
            Spacer(Modifier.height(10.dp))
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.onboarding_continue_without),
                enabled = !working,
                onClick = onResolved,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
internal fun ChannelSelectStep(
    channels: List<DriveChannel>,
    selectedChatId: Long?,
    justCreated: Boolean,
    needsDriveCreation: Boolean,
    working: Boolean,
    error: UiText?,
    onSelect: (Long) -> Unit,
    onCreateDrive: (name: String, photoPath: String?) -> Unit,
    onRetry: () -> Unit,
    onContinue: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val imagePicker = LocalImagePicker.current
    var driveName by rememberSaveable { mutableStateOf("") }
    var drivePhotoPath by rememberSaveable { mutableStateOf<String?>(null) }

    if (needsDriveCreation && channels.isEmpty()) {
        OnboardingPage(
            icon = Icons.Filled.CloudQueue,
            title = stringResource(Res.string.onb_create_drive_title),
            description = stringResource(Res.string.onb_create_drive_desc),
            compact = true
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ArzhivaSpacing.RadiusCard))
                    .background(palette.surfaceElevated)
                    .border(1.dp, palette.borderHairline, RoundedCornerShape(ArzhivaSpacing.RadiusCard))
                    .clickable(enabled = !working) {
                        imagePicker.pick { result ->
                            if (result is PickResult.Picked) {
                                drivePhotoPath = result.path
                            }
                        }
                    }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(palette.accentSubtle)
                        .border(1.dp, palette.accentPrimary.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    val path = drivePhotoPath
                    if (path != null) {
                        AsyncImage(
                            model = File(path),
                            contentDescription = stringResource(Res.string.onb_drive_photo_cd),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.AddAPhoto,
                            contentDescription = null,
                            tint = palette.accentPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (drivePhotoPath != null) "Drive photo selected" else "Drive photo (optional)",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = stringResource(Res.string.onb_drive_photo_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
                if (drivePhotoPath != null) {
                    IconButton(onClick = { drivePhotoPath = null }, enabled = !working) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(Res.string.onb_remove_photo_cd), tint = palette.inkSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            ArzhivaGlassTextField(
                value = driveName,
                onValueChange = { driveName = it },
                placeholder = "ARZHIVA",
                label = stringResource(Res.string.onb_drive_name_label),
                supportingText = "Leave blank to use \"ARZHIVA\"",
                modifier = Modifier.dpadExit()
            )

            ErrorAndAction(
                working = working,
                error = error,
                actionLabel = if (driveName.isBlank() && drivePhotoPath == null) {
                    "Create default drive"
                } else {
                    "Create drive & continue"
                },
                enabled = !working,
                onAction = { onCreateDrive(driveName, drivePhotoPath) }
            )
        }
        return
    }

    OnboardingPage(
        icon = Icons.Filled.CloudQueue,
        title = when {
            channels.isEmpty() && error != null -> stringResource(Res.string.onboarding_no_drive_yet)
            justCreated -> stringResource(Res.string.onboarding_drive_ready)
            else -> stringResource(Res.string.onboarding_choose_drive)
        },
        description = when {
            channels.isEmpty() && error != null -> error.resolve()
            justCreated -> stringResource(Res.string.onboarding_drive_created_desc)
            channels.size > 1 -> stringResource(Res.string.onboarding_pick_drive_desc)
            else -> stringResource(Res.string.onboarding_single_drive_desc)
        }
    ) {
        channels.forEach { channel ->
            val selected = channel.chatId == selectedChatId
            val single = channels.size == 1
            ArzhivaGlassSurface(
                variant = if (selected) ArzhivaGlassVariant.TINTED else ArzhivaGlassVariant.ELEVATED,
                accentBorder = selected,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .selectable(selected = selected, enabled = !single, role = Role.RadioButton, onClick = { onSelect(channel.chatId) })
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (single) ChannelAvatar(channel = channel, size = 40.dp)
                    else RadioButton(selected = selected, onClick = null)
                    Column(modifier = Modifier.padding(start = 12.dp)) {
                        Text(channel.displayName, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            stringResource(Res.string.onboarding_channel_files_in_channel, channel.remoteFileCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (channels.isEmpty()) {
            ArzhivaPrimaryButton(
                text = stringResource(if (working) Res.string.onboarding_looking_for_drives else Res.string.common_try_again),
                enabled = !working,
                loading = working,
                onClick = onRetry,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            ArzhivaPrimaryButton(
                text = stringResource(if (working) Res.string.onboarding_opening else Res.string.onboarding_continue),
                enabled = selectedChatId != null && !working,
                loading = working,
                onClick = onContinue,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
internal fun BackupSetupStep(
    state: OnboardingUiState,
    onDcim: (Boolean) -> Unit,
    onPictures: (Boolean) -> Unit,
    onMovies: (Boolean) -> Unit,
    onAutoBackup: (Boolean) -> Unit,
    onWifiOnly: (Boolean) -> Unit,
    onFinish: () -> Unit,
    finishing: Boolean
) {
    val palette = LocalArzhivaPalette.current
    OnboardingPage(
        icon = Icons.Filled.CloudDone,
        title = stringResource(Res.string.onb_how_backup_title),
        description = stringResource(Res.string.onb_how_backup_desc),
        compact = true
    ) {
        ArzhivaGlassSurface(
            variant = ArzhivaGlassVariant.TINTED,
            shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
            accentBorder = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(13.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = palette.accentPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(Res.string.onb_how_backup_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkPrimary
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            "${stringResource(Res.string.onboarding_section_folders)} (optional)",
            style = MaterialTheme.typography.labelLarge,
            color = palette.accentPrimary,
            modifier = Modifier.padding(bottom = 4.dp).semantics { heading() }
        )
        if (state.cameraFolderAvailable) {
            OnboardingToggleRow(stringResource(Res.string.onboarding_toggle_camera), state.backupDcim, onDcim)
        }
        OnboardingToggleRow(stringResource(Res.string.onboarding_toggle_pictures), state.backupPictures, onPictures)
        OnboardingToggleRow(stringResource(Res.string.onboarding_toggle_movies), state.backupMovies, onMovies)

        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(Res.string.onboarding_section_behavior),
            style = MaterialTheme.typography.labelLarge,
            color = palette.accentPrimary,
            modifier = Modifier.padding(bottom = 4.dp).semantics { heading() }
        )
        OnboardingToggleRow(stringResource(Res.string.onboarding_toggle_auto_backup), state.autoBackupEnabled, onAutoBackup)
        if (state.backupConditionsAvailable) {
            OnboardingToggleRow(stringResource(Res.string.onboarding_toggle_wifi_only), state.wifiOnly, onWifiOnly)
        }

        Spacer(Modifier.height(18.dp))
        ArzhivaPrimaryButton(
            text = if (finishing) "Finishing setup…" else "Finish setup",
            onClick = onFinish,
            enabled = !finishing,
            loading = finishing,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
