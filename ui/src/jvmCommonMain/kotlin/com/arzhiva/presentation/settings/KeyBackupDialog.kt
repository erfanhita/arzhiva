package com.arzhiva.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.outlined.Delete
import com.arzhiva.presentation.designsystem.icons.outlined.Key
import com.arzhiva.presentation.designsystem.icons.outlined.Lock
import com.arzhiva.presentation.designsystem.icons.outlined.Visibility
import com.arzhiva.presentation.designsystem.icons.outlined.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arzhiva.domain.repository.LockedRemoteFile
import com.arzhiva.presentation.common.Formatters
import com.arzhiva.presentation.components.dialog.ConfirmDialog
import com.arzhiva.presentation.components.pointer.FocusRingHost
import com.arzhiva.presentation.components.pointer.dpadExit
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.ArzhivaGlassDialog
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassTextField
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaPrimaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.resources.Res
import com.arzhiva.resources.common_cancel
import com.arzhiva.resources.common_restore
import com.arzhiva.resources.settings_back_encryption_key
import com.arzhiva.resources.settings_enter_passphrase_used_backing
import com.arzhiva.resources.settings_forgot_show_hint
import com.arzhiva.resources.settings_hint_optional
import com.arzhiva.resources.settings_no_key_backup_found
import com.arzhiva.resources.settings_passphrase
import com.arzhiva.resources.settings_passphrase_min_length
import com.arzhiva.resources.settings_passphrases_do_not_match
import com.arzhiva.resources.settings_reading_hint
import com.arzhiva.resources.settings_repeat_passphrase
import com.arzhiva.resources.settings_required_encryption_key_wrapped
import com.arzhiva.resources.settings_restore_encryption_key
import com.arzhiva.resources.settings_save_backup
import com.arzhiva.resources.settings_stored_unencrypted_never_put
import org.jetbrains.compose.resources.stringResource
import com.arzhiva.resources.common_close
import com.arzhiva.resources.set_key_also_delete_locked
import com.arzhiva.resources.set_key_delete_all_title
import com.arzhiva.resources.common_delete
import com.arzhiva.resources.set_key_clear_btn
import com.arzhiva.resources.set_key_clear_turn_off
import com.arzhiva.resources.set_key_clear_warning
import com.arzhiva.resources.set_key_delete_all_btn
import com.arzhiva.resources.set_key_delete_locked_one
import com.arzhiva.resources.set_key_delete_tg
import com.arzhiva.resources.set_key_locked_subtitle
import com.arzhiva.resources.set_key_locked_title
import com.arzhiva.resources.set_key_new_btn
import com.arzhiva.resources.set_key_new_passphrase
import com.arzhiva.resources.set_key_none_found
import com.arzhiva.resources.set_key_replace_btn
import com.arzhiva.resources.set_key_replace_subtitle
import com.arzhiva.resources.set_key_scanning
import com.arzhiva.resources.set_replace_reset_key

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

@Composable
fun LockedFilesDialog(
    loading: Boolean,
    working: Boolean,
    files: List<LockedRemoteFile>,
    onDeleteOne: (Long) -> Unit,
    onDeleteAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    var confirmDeleteAll by remember { mutableStateOf(false) }
    var pendingDeleteOne by remember { mutableStateOf<LockedRemoteFile?>(null) }

    if (confirmDeleteAll) {
        ConfirmDialog(
            title = stringResource(Res.string.set_key_delete_all_title, files.size),
            message = "This permanently deletes these unreadable encrypted files from your Telegram drive. They cannot be recovered.",
            confirmLabel = stringResource(Res.string.set_key_delete_tg),
            destructive = true,
            onConfirm = {
                confirmDeleteAll = false
                onDeleteAll()
            },
            onDismiss = { confirmDeleteAll = false }
        )
    }

    pendingDeleteOne?.let { target ->
        ConfirmDialog(
            title = stringResource(Res.string.set_key_delete_locked_one),
            message = "\"${target.fileName}\" (${Formatters.bytes(target.sizeBytes)}) will be permanently deleted from your Telegram drive.",
            confirmLabel = stringResource(Res.string.common_delete),
            destructive = true,
            onConfirm = {
                pendingDeleteOne = null
                onDeleteOne(target.messageId)
            },
            onDismiss = { pendingDeleteOne = null }
        )
    }

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.set_key_locked_title),
        subtitle = stringResource(Res.string.set_key_locked_subtitle),
        actions = {
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_close),
                onClick = onDismiss
            )
            if (files.isNotEmpty()) {
                Spacer(Modifier.width(10.dp))
                ArzhivaSecondaryButton(
                    text = stringResource(Res.string.set_key_delete_all_btn, files.size),
                    tone = ArzhivaTone.DANGER,
                    enabled = !working && !loading,
                    onClick = { confirmDeleteAll = true }
                )
            }
        }
    ) {
        when {
            loading -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    CircularProgressIndicator(
                        color = palette.accentPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(Res.string.set_key_scanning),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                }
            }

            files.isEmpty() -> {
                ArzhivaGlassSurface(
                    variant = ArzhivaGlassVariant.TINTED,
                    shape = RoundedCornerShape(ArzhivaSpacing.RadiusControl),
                    accentBorder = true
                ) {
                    Text(
                        text = stringResource(Res.string.set_key_none_found),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkPrimary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            else -> {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    files.forEach { file ->
                        ArzhivaGlassSurface(
                            variant = ArzhivaGlassVariant.ELEVATED,
                            shape = RoundedCornerShape(ArzhivaSpacing.RadiusControl),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = palette.vaultAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = file.fileName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${Formatters.bytes(file.sizeBytes)} · Message #${file.messageId}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    enabled = !working,
                                    onClick = { pendingDeleteOne = file }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = stringResource(Res.string.set_key_delete_locked_one),
                                        tint = palette.statusDanger,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ResetEncryptionKeyDialog(
    working: Boolean,
    lockedFileCount: Int,
    onConfirm: (newPassphrase: String?, hint: String, deleteLockedFiles: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    var replaceWithNew by remember { mutableStateOf(true) }
    var passphrase by remember { mutableStateOf("") }
    var repeated by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf("") }
    var showPassphrase by remember { mutableStateOf(false) }
    var deleteLocked by remember(lockedFileCount) { mutableStateOf(lockedFileCount > 0) }
    val mismatch = repeated.isNotEmpty() && passphrase != repeated
    val tooShort = passphrase.isNotEmpty() && passphrase.length < MIN_LENGTH
    val canSubmit = !working && (!replaceWithNew || (passphrase.length >= MIN_LENGTH && passphrase == repeated))

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.set_replace_reset_key),
        subtitle = stringResource(Res.string.set_key_replace_subtitle),
        actions = {
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss
            )
            Spacer(Modifier.width(10.dp))
            if (replaceWithNew) {
                ArzhivaPrimaryButton(
                    text = stringResource(Res.string.set_key_replace_btn),
                    enabled = canSubmit,
                    loading = working,
                    onClick = { onConfirm(passphrase, hint.trim(), deleteLocked) }
                )
            } else {
                ArzhivaSecondaryButton(
                    text = stringResource(Res.string.set_key_clear_btn),
                    tone = ArzhivaTone.DANGER,
                    enabled = canSubmit,
                    onClick = { onConfirm(null, "", deleteLocked) }
                )
            }
        }
    ) {
        FocusRingHost {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ArzhivaSecondaryButton(
                        text = stringResource(Res.string.set_key_new_btn),
                        tone = if (replaceWithNew) ArzhivaTone.TEAL else ArzhivaTone.NEUTRAL,
                        onClick = { replaceWithNew = true },
                        modifier = Modifier.weight(1f)
                    )
                    ArzhivaSecondaryButton(
                        text = stringResource(Res.string.set_key_clear_turn_off),
                        tone = if (!replaceWithNew) ArzhivaTone.DANGER else ArzhivaTone.NEUTRAL,
                        onClick = { replaceWithNew = false },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (replaceWithNew) {
                    ArzhivaGlassTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        placeholder = stringResource(Res.string.set_key_new_passphrase),
                        label = stringResource(Res.string.set_key_new_passphrase),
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
                        modifier = Modifier.fillMaxWidth().dpadExit()
                    )
                } else {
                    ArzhivaGlassSurface(
                        variant = ArzhivaGlassVariant.DANGER_TINTED,
                        shape = RoundedCornerShape(ArzhivaSpacing.RadiusControl)
                    ) {
                        Text(
                            text = stringResource(Res.string.set_key_clear_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.statusDanger,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (lockedFileCount > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = deleteLocked,
                            onCheckedChange = { deleteLocked = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = palette.statusDanger,
                                uncheckedColor = palette.inkSecondary
                            )
                        )
                        Text(
                            text = stringResource(Res.string.set_key_also_delete_locked, lockedFileCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

private const val MIN_LENGTH = 8
