package com.drdisagree.teledrive.presentation.home

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassDialog
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaPrimaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSecondaryButton
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.home_encrypted_later
import com.drdisagree.teledrive.resources.home_encrypted_message
import com.drdisagree.teledrive.resources.home_encrypted_open_settings
import com.drdisagree.teledrive.resources.home_encrypted_title
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun EncryptedFilesDialog(
    count: Int,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.home_encrypted_title),
        actions = {
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.home_encrypted_later),
                onClick = onDismiss
            )
            Spacer(Modifier.width(10.dp))
            ArzhivaPrimaryButton(
                text = stringResource(Res.string.home_encrypted_open_settings),
                onClick = onOpenSettings
            )
        }
    ) {
        Text(
            text = pluralStringResource(Res.plurals.home_encrypted_message, count, count),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.inkSecondary
        )
    }
}
