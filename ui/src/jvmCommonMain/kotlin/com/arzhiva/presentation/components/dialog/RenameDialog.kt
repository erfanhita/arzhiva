package com.arzhiva.presentation.components.dialog

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arzhiva.presentation.designsystem.ArzhivaGlassDialog
import com.arzhiva.presentation.designsystem.ArzhivaGlassTextField
import com.arzhiva.presentation.designsystem.ArzhivaPrimaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.resources.Res
import com.arzhiva.resources.common_cancel
import com.arzhiva.resources.common_name
import org.jetbrains.compose.resources.stringResource
import com.arzhiva.presentation.components.pointer.dpadExit
import com.arzhiva.presentation.components.file.label

@Composable
fun RenameDialog(
    title: String,
    initialValue: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var value by rememberSaveable(initialValue) { mutableStateOf(initialValue) }
    val trimmed = value.trim()
    val valid = trimmed.isNotEmpty() && trimmed != initialValue

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = title,
        actions = {
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss
            )
            Spacer(Modifier.width(10.dp))
            ArzhivaPrimaryButton(
                text = confirmLabel,
                enabled = valid,
                onClick = { onConfirm(trimmed) }
            )
        }
    ) {
        ArzhivaGlassTextField(
            value = value,
            onValueChange = { value = it },
            placeholder = stringResource(Res.string.common_name),
            label = stringResource(Res.string.common_name),
            modifier = Modifier.dpadExit()
        )
    }
}
