package com.drdisagree.teledrive.presentation.components.dialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassDialog
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaPrimaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_dismiss
import com.drdisagree.teledrive.resources.upload_damaged_message_many
import com.drdisagree.teledrive.resources.upload_damaged_message_one
import com.drdisagree.teledrive.resources.upload_damaged_title
import org.jetbrains.compose.resources.stringResource
import com.drdisagree.teledrive.presentation.components.pointer.FocusRingHost

@Composable
fun DamagedUploadsDialog(fileNames: List<String>, onDismiss: () -> Unit) {
    val palette = LocalArzhivaPalette.current
    val distinctNames = fileNames.distinct()
    val single = distinctNames.singleOrNull()

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.upload_damaged_title),
        actions = {
            ArzhivaPrimaryButton(
                text = stringResource(Res.string.common_dismiss),
                onClick = onDismiss
            )
        }
    ) {
        FocusRingHost {
            if (single != null) {
                Text(
                    text = stringResource(Res.string.upload_damaged_message_one, single),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(Res.string.upload_damaged_message_many),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                    ArzhivaGlassSurface(
                        variant = ArzhivaGlassVariant.DANGER_TINTED,
                        shape = RoundedCornerShape(ArzhivaSpacing.RadiusControl),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = distinctNames.joinToString("\n"),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkPrimary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }
    }
}
