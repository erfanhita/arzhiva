package com.arzhiva.presentation.settings

import org.jetbrains.compose.resources.StringResource
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.filled.AccountCircle
import com.arzhiva.presentation.designsystem.icons.filled.CloudUpload
import com.arzhiva.presentation.designsystem.icons.filled.Info
import com.arzhiva.presentation.designsystem.icons.filled.Lock
import com.arzhiva.presentation.designsystem.icons.filled.Notifications
import com.arzhiva.presentation.designsystem.icons.filled.Palette
import com.arzhiva.presentation.designsystem.icons.filled.PlayCircle
import com.arzhiva.presentation.designsystem.icons.filled.Shield
import com.arzhiva.presentation.designsystem.icons.filled.Storage
import com.arzhiva.presentation.designsystem.icons.filled.Tune
import androidx.compose.ui.graphics.vector.ImageVector
import com.arzhiva.resources.Res
import com.arzhiva.resources.settings_section_about_subtitle
import com.arzhiva.resources.settings_section_about_title
import com.arzhiva.resources.settings_section_account_subtitle
import com.arzhiva.resources.settings_section_account_title
import com.arzhiva.resources.settings_section_advanced_subtitle
import com.arzhiva.resources.settings_section_advanced_title
import com.arzhiva.resources.settings_section_appearance_subtitle
import com.arzhiva.resources.settings_section_appearance_title
import com.arzhiva.resources.settings_section_backup_subtitle
import com.arzhiva.resources.settings_section_backup_title
import com.arzhiva.resources.settings_section_notifications_subtitle
import com.arzhiva.resources.settings_section_notifications_title
import com.arzhiva.resources.settings_section_permissions_subtitle
import com.arzhiva.resources.settings_section_permissions_title
import com.arzhiva.resources.settings_section_playback_subtitle
import com.arzhiva.resources.settings_section_playback_title
import com.arzhiva.resources.settings_section_security_subtitle
import com.arzhiva.resources.settings_section_security_title
import com.arzhiva.resources.settings_section_storage_subtitle
import com.arzhiva.resources.settings_section_storage_title

enum class SettingsSectionType(
    val titleRes: StringResource,
    val subtitleRes: StringResource,
    val icon: ImageVector
) {
    ACCOUNT(
        Res.string.settings_section_account_title,
        Res.string.settings_section_account_subtitle,
        Icons.Filled.AccountCircle
    ),
    BACKUP(
        Res.string.settings_section_backup_title,
        Res.string.settings_section_backup_subtitle,
        Icons.Filled.CloudUpload
    ),
    STORAGE(
        Res.string.settings_section_storage_title,
        Res.string.settings_section_storage_subtitle,
        Icons.Filled.Storage
    ),
    PERMISSIONS(
        Res.string.settings_section_permissions_title,
        Res.string.settings_section_permissions_subtitle,
        Icons.Filled.Shield
    ),
    SECURITY(
        Res.string.settings_section_security_title,
        Res.string.settings_section_security_subtitle,
        Icons.Filled.Lock
    ),
    APPEARANCE(
        Res.string.settings_section_appearance_title,
        Res.string.settings_section_appearance_subtitle,
        Icons.Filled.Palette
    ),
    PLAYBACK(
        Res.string.settings_section_playback_title,
        Res.string.settings_section_playback_subtitle,
        Icons.Filled.PlayCircle
    ),
    NOTIFICATIONS(
        Res.string.settings_section_notifications_title,
        Res.string.settings_section_notifications_subtitle,
        Icons.Filled.Notifications
    ),
    ADVANCED(
        Res.string.settings_section_advanced_title,
        Res.string.settings_section_advanced_subtitle,
        Icons.Filled.Tune
    ),
    ABOUT(
        Res.string.settings_section_about_title,
        Res.string.settings_section_about_subtitle,
        Icons.Filled.Info
    )
}
