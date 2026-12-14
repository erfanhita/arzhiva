package com.drdisagree.teledrive.presentation.components.dialog

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassDialog
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaPrimaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSecondaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTone
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.DeleteForever
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.DeleteOutline
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_cancel
import org.jetbrains.compose.resources.stringResource

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false
) {
    val palette = LocalArzhivaPalette.current
    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = title,
        actions = {
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss
            )
            Spacer(Modifier.width(10.dp))
            if (destructive) {
                ArzhivaSecondaryButton(
                    text = confirmLabel,
                    onClick = onConfirm,
                    tone = ArzhivaTone.DANGER
                )
            } else {
                ArzhivaPrimaryButton(
                    text = confirmLabel,
                    onClick = onConfirm
                )
            }
        }
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.inkSecondary
        )
    }
}

/**
 * Gives the user an explicit choice between soft-deleting into ARZHIVA's recoverable Trash
 * vs. erasing both the app entry and the underlying Telegram channel message(s) immediately.
 */
@Composable
fun DeleteChoiceDialog(
    title: String,
    onMoveToTrash: () -> Unit,
    onDeletePermanently: () -> Unit,
    onDismiss: () -> Unit,
    subtitle: String? = "Originals kept elsewhere on your device are never deleted.",
    autoClearDays: Int = 30
) {
    val palette = LocalArzhivaPalette.current
    val trashHint = if (autoClearDays > 0) {
        "Hides from the app now and cleans Telegram after $autoClearDays days."
    } else {
        "Hides from the app now; stays in Telegram until you empty Trash."
    }
    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = title,
        subtitle = subtitle,
        actions = {
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss
            )
        }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DeleteOptionCard(
                title = "Move to Trash",
                subtitle = trashHint,
                icon = Icons.Filled.DeleteOutline,
                destructive = false,
                onClick = onMoveToTrash
            )
            DeleteOptionCard(
                title = "Delete from App & Telegram",
                subtitle = "Erases from ARZHIVA and permanently deletes from Telegram now.",
                icon = Icons.Filled.DeleteForever,
                destructive = true,
                onClick = onDeletePermanently
            )
        }
    }
}

@Composable
private fun DeleteOptionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    destructive: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val tint = if (destructive) palette.statusDanger else palette.accentPrimary
    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.ELEVATED,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (destructive) palette.statusDanger else palette.inkPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
            }
        }
    }
}
