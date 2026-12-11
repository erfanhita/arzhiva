package com.drdisagree.teledrive.presentation.components.status

import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.rounded.WarningAmber
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.drdisagree.teledrive.presentation.permissions.AppPermission
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaInlineBanner
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTone
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.backup_paused
import com.drdisagree.teledrive.resources.common_grant_permissions
import com.drdisagree.teledrive.resources.permission_missing_message
import com.drdisagree.teledrive.resources.permission_separator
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
