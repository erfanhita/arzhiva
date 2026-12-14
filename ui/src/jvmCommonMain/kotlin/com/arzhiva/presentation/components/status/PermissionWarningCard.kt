package com.arzhiva.presentation.components.status

import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.rounded.WarningAmber
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.arzhiva.presentation.permissions.AppPermission
import com.arzhiva.presentation.designsystem.ArzhivaInlineBanner
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.resources.Res
import com.arzhiva.resources.backup_paused
import com.arzhiva.resources.common_grant_permissions
import com.arzhiva.resources.permission_missing_message
import com.arzhiva.resources.permission_separator
import org.jetbrains.compose.resources.stringResource

@Composable
fun PermissionWarningCard(
    missing: List<AppPermission>,
    onGrant: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (missing.isEmpty()) return
    val separator = stringResource(Res.string.permission_separator)
    val missingNames = missing.map { stringResource(it.titleRes).lowercase() }
    ArzhivaInlineBanner(
        title = stringResource(Res.string.backup_paused),
        subtitle = stringResource(
            Res.string.permission_missing_message,
            missingNames.joinToString(separator)
        ),
        icon = Icons.Rounded.WarningAmber,
        tone = ArzhivaTone.DANGER,
        actionLabel = stringResource(Res.string.common_grant_permissions),
        onAction = onGrant,
        modifier = modifier
    )
}
