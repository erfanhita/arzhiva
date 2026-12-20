package com.arzhiva.presentation.components.dialog

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arzhiva.core.update.AppAnnouncement
import com.arzhiva.presentation.components.pointer.FocusRingHost
import com.arzhiva.presentation.designsystem.ArzhivaGlassDialog
import com.arzhiva.presentation.designsystem.ArzhivaPrimaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.resources.Res
import com.arzhiva.resources.common_close
import org.jetbrains.compose.resources.stringResource

@Composable
fun AnnouncementDialog(
    announcement: AppAnnouncement,
    onOpenAction: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val actionUrl = announcement.actionUrl?.takeIf { it.startsWith("https://", ignoreCase = true) }
    val ctaLabel = announcement.ctaLabel?.takeIf { it.isNotBlank() && actionUrl != null }

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = announcement.title,
        maxWidth = 480.dp,
        actions = {
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_close),
                onClick = onDismiss
            )
            if (ctaLabel != null && actionUrl != null) {
                Spacer(Modifier.width(10.dp))
                ArzhivaPrimaryButton(
                    text = ctaLabel,
                    onClick = { onOpenAction(actionUrl) }
                )
            }
        }
    ) {
        FocusRingHost {
            Column(
                modifier = Modifier
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = announcement.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
            }
        }
    }
}
