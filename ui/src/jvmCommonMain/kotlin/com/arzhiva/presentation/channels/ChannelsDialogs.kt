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

@Composable
internal fun DeleteChannelDialog(
    channel: DriveChannel,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    var typed by remember { mutableStateOf("") }
    val trimmed = typed.trim()
    val matches = trimmed.equals(channel.displayName, ignoreCase = true)
    val isValidPrefix = trimmed.isEmpty() || channel.displayName.startsWith(trimmed, ignoreCase = true)

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.channels_delete_title, channel.displayName),
        subtitle = stringResource(
            Res.string.channels_delete_message,
            channel.fileCount,
            Formatters.bytes(channel.storedBytes)
        ),
        actions = {
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss
            )
            Spacer(Modifier.width(10.dp))
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_delete_forever),
                tone = ArzhivaTone.DANGER,
                enabled = matches,
                onClick = onConfirm
            )
        }
    ) {
        FocusRingHost {
            ArzhivaGlassTextField(
                value = typed,
                onValueChange = { typed = it },
                placeholder = channel.displayName,
                label = stringResource(Res.string.channels_delete_confirm_hint, channel.displayName),
                isError = !isValidPrefix,
                modifier = Modifier.fillMaxWidth().dpadExit()
            )
        }
    }
}

@Composable
internal fun ChannelNameDialog(
    title: String,
    description: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    initialValue: String = ""
) {
    var label by remember { mutableStateOf(initialValue) }

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = title,
        subtitle = description,
        actions = {
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss
            )
            Spacer(Modifier.width(10.dp))
            ArzhivaPrimaryButton(
                text = confirmLabel,
                enabled = label.isNotBlank(),
                onClick = { onConfirm(label.trim()) }
            )
        }
    ) {
        FocusRingHost {
            ArzhivaGlassTextField(
                value = label,
                onValueChange = { label = it },
                placeholder = stringResource(Res.string.channels_drive_name),
                label = stringResource(Res.string.channels_drive_name),
                keyboardOptions = KeyboardOptions(),
                modifier = Modifier.fillMaxWidth().dpadExit()
            )
        }
    }
}

