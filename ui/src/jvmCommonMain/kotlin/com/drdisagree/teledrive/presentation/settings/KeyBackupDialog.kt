package com.drdisagree.teledrive.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Key
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Visibility
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.presentation.components.pointer.FocusRingHost
import com.drdisagree.teledrive.presentation.components.pointer.dpadExit
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassDialog
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassTextField
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaPrimaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSecondaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTone
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_cancel
import com.drdisagree.teledrive.resources.common_restore
import com.drdisagree.teledrive.resources.settings_back_encryption_key
import com.drdisagree.teledrive.resources.settings_enter_passphrase_used_backing
import com.drdisagree.teledrive.resources.settings_forgot_show_hint
import com.drdisagree.teledrive.resources.settings_hint_optional
import com.drdisagree.teledrive.resources.settings_no_key_backup_found
import com.drdisagree.teledrive.resources.settings_passphrase
import com.drdisagree.teledrive.resources.settings_passphrase_min_length
import com.drdisagree.teledrive.resources.settings_passphrases_do_not_match
import com.drdisagree.teledrive.resources.settings_reading_hint
import com.drdisagree.teledrive.resources.settings_repeat_passphrase
import com.drdisagree.teledrive.resources.settings_required_encryption_key_wrapped
import com.drdisagree.teledrive.resources.settings_restore_encryption_key
import com.drdisagree.teledrive.resources.settings_save_backup
import com.drdisagree.teledrive.resources.settings_stored_unencrypted_never_put
import org.jetbrains.compose.resources.stringResource

@Composable
fun KeyBackupDialog(
    working: Boolean,
    onConfirm: (passphrase: String, hint: String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    var passphrase by remember { mutableStateOf("") }
    var repeated by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf("") }
    var showPassphrase by remember { mutableStateOf(false) }
    val mismatch = repeated.isNotEmpty() && passphrase != repeated
    val tooShort = passphrase.isNotEmpty() && passphrase.length < MIN_LENGTH

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.settings_back_encryption_key),
        subtitle = stringResource(Res.string.settings_required_encryption_key_wrapped),
        actions = {
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss
            )
            Spacer(Modifier.width(10.dp))
            ArzhivaPrimaryButton(
                text = stringResource(Res.string.settings_save_backup),
                enabled = !working && passphrase.length >= MIN_LENGTH && passphrase == repeated,
                loading = working,
                onClick = { onConfirm(passphrase, hint.trim()) }
            )
        }
    ) {
        FocusRingHost {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ArzhivaGlassTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    placeholder = stringResource(Res.string.settings_passphrase),
                    label = stringResource(Res.string.settings_passphrase),
                    leadingIcon = Icons.Outlined.Key,
                    isError = tooShort,
                    supportingText = if (tooShort) {
                        stringResource(Res.string.settings_passphrase_min_length, MIN_LENGTH)
                    } else null,
                    visualTransformation = if (showPassphrase) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailing = {
                        IconButton(onClick = { showPassphrase = !showPassphrase }) {
                            Icon(
                                imageVector = if (showPassphrase) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = null,
                                tint = palette.inkSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().dpadExit()
                )

                ArzhivaGlassTextField(
                    value = repeated,
                    onValueChange = { repeated = it },
                    placeholder = stringResource(Res.string.settings_repeat_passphrase),
                    label = stringResource(Res.string.settings_repeat_passphrase),
                    leadingIcon = Icons.Outlined.Key,
                    isError = mismatch,
                    supportingText = if (mismatch) {
                        stringResource(Res.string.settings_passphrases_do_not_match)
                    } else null,
                    visualTransformation = if (showPassphrase) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth().dpadExit()
                )

                ArzhivaGlassTextField(
                    value = hint,
                    onValueChange = { hint = it },
                    placeholder = stringResource(Res.string.settings_hint_optional),
                    label = stringResource(Res.string.settings_hint_optional),
                    supportingText = stringResource(Res.string.settings_stored_unencrypted_never_put),
                    modifier = Modifier.fillMaxWidth().dpadExit()
                )
            }
        }
    }
}

@Composable
fun KeyRestoreDialog(
    working: Boolean,
    hint: KeyHint,
    onShowHint: () -> Unit,
    onConfirm: (passphrase: String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    var passphrase by remember { mutableStateOf("") }
    var showPassphrase by remember { mutableStateOf(false) }

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.settings_restore_encryption_key),
        subtitle = stringResource(Res.string.settings_enter_passphrase_used_backing),
        actions = {
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss
            )
            Spacer(Modifier.width(10.dp))
            ArzhivaPrimaryButton(
                text = stringResource(Res.string.common_restore),
                enabled = passphrase.isNotEmpty() && !working,
                loading = working,
                onClick = { onConfirm(passphrase) }
            )
        }
    ) {
        FocusRingHost {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (hint) {
                    is KeyHint.Unknown -> {
                        ArzhivaSecondaryButton(
                            text = stringResource(Res.string.settings_forgot_show_hint),
                            tone = ArzhivaTone.TEAL,
                            onClick = onShowHint
                        )
                    }

                    is KeyHint.Loading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                color = palette.accentPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(Res.string.settings_reading_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkSecondary
                            )
                        }
                    }

                    is KeyHint.Missing -> {
                        ArzhivaGlassSurface(
                            variant = ArzhivaGlassVariant.DANGER_TINTED,
                            shape = RoundedCornerShape(ArzhivaSpacing.RadiusControl)
                        ) {
                            Text(
                                text = stringResource(Res.string.settings_no_key_backup_found),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.statusDanger,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    is KeyHint.Loaded -> {
                        ArzhivaGlassSurface(
                            variant = ArzhivaGlassVariant.TINTED,
                            shape = RoundedCornerShape(ArzhivaSpacing.RadiusControl),
                            accentBorder = true
                        ) {
                            Text(
                                text = hint.text?.let { saved -> "Hint: $saved" }
                                    ?: "No hint was saved with this backup.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkPrimary,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                ArzhivaGlassTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    placeholder = stringResource(Res.string.settings_passphrase),
                    label = stringResource(Res.string.settings_passphrase),
                    leadingIcon = Icons.Outlined.Key,
                    visualTransformation = if (showPassphrase) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailing = {
                        IconButton(onClick = { showPassphrase = !showPassphrase }) {
                            Icon(
                                imageVector = if (showPassphrase) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = null,
                                tint = palette.inkSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().dpadExit()
                )
            }
        }
    }
}

private const val MIN_LENGTH = 8
