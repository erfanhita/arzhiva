package com.drdisagree.teledrive.presentation.settings

import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.automirrored.filled.InsertDriveFile
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Add
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Delete
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Folder
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Block
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.domain.model.Exclusion
import com.drdisagree.teledrive.domain.model.ExclusionType
import com.drdisagree.teledrive.presentation.components.collection.CollectionShortcuts
import com.drdisagree.teledrive.presentation.components.dialog.ConfirmDialog
import com.drdisagree.teledrive.presentation.components.pointer.FocusRingHost
import com.drdisagree.teledrive.presentation.components.pointer.dpadExit
import com.drdisagree.teledrive.presentation.components.collection.keyboardCollection
import com.drdisagree.teledrive.presentation.components.collection.keyboardCollectionItem
import com.drdisagree.teledrive.presentation.components.collection.rememberKeyboardCollection
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaAmbientCanvas
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaEmptyState
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaFilterChip
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassDialog
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassIconButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSwitch
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassTextField
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaPrimaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaResponsiveContainer
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSecondaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTone
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTopBar
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaViewportClass
import com.drdisagree.teledrive.presentation.designsystem.arzhivaBackdropBlur
import com.drdisagree.teledrive.presentation.designsystem.rememberArzhivaViewportClass
import com.drdisagree.teledrive.presentation.navigation.LocalBottomBarInset
import com.drdisagree.teledrive.presentation.platform.picker.LocalFilePicker
import com.drdisagree.teledrive.presentation.platform.picker.LocalFolderPicker
import com.drdisagree.teledrive.presentation.platform.picker.PickResult
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_back
import com.drdisagree.teledrive.resources.common_cancel
import com.drdisagree.teledrive.resources.exclusions_change_file
import com.drdisagree.teledrive.resources.exclusions_change_folder
import com.drdisagree.teledrive.resources.exclusions_choose_file
import com.drdisagree.teledrive.resources.exclusions_choose_folder
import com.drdisagree.teledrive.resources.exclusions_dot_names
import com.drdisagree.teledrive.resources.exclusions_size_in_bytes
import com.drdisagree.teledrive.resources.exclusions_type_extension
import com.drdisagree.teledrive.resources.exclusions_type_file
import com.drdisagree.teledrive.resources.exclusions_type_folder
import com.drdisagree.teledrive.resources.exclusions_type_hidden
import com.drdisagree.teledrive.resources.exclusions_type_max_size
import com.drdisagree.teledrive.resources.exclusions_type_mime
import com.drdisagree.teledrive.resources.exclusions_type_pattern
import com.drdisagree.teledrive.resources.settings_add
import com.drdisagree.teledrive.resources.settings_add_exclusion
import com.drdisagree.teledrive.resources.settings_excluded_files_folders_skipped
import com.drdisagree.teledrive.resources.settings_exclusion_remove_message
import com.drdisagree.teledrive.resources.settings_exclusions
import com.drdisagree.teledrive.resources.settings_item_lives_app_cloud
import com.drdisagree.teledrive.resources.settings_no_exclusions
import com.drdisagree.teledrive.resources.settings_remove
import com.drdisagree.teledrive.resources.settings_remove_exclusion
import com.drdisagree.teledrive.resources.settings_skips_every_file_folder
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ExclusionsScreen(
    onBack: () -> Unit,
    viewModel: ExclusionsViewModel = koinViewModel()
) {
    val palette = LocalArzhivaPalette.current
    val viewport = rememberArzhivaViewportClass()
    val exclusions by viewModel.exclusions.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }
    var exclusionToRemove by remember { mutableStateOf<Exclusion?>(null) }

    val listState = rememberLazyListState()
    val safeBottom = WindowInsets.navigationBars.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
    )
    val bottomClearance = LocalBottomBarInset.current + if (viewport == ArzhivaViewportClass.COMPACT) 88.dp else 28.dp

    ArzhivaAmbientCanvas(
        modifier = Modifier
            .fillMaxSize()
            .arzhivaBackdropBlur(active = showAddDialog || exclusionToRemove != null)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ArzhivaTopBar(
                title = stringResource(Res.string.settings_exclusions),
                subtitle = stringResource(Res.string.settings_excluded_files_folders_skipped),
                onBack = onBack,
                backContentDescription = stringResource(Res.string.common_back),
                actions = {
                    if (viewport != ArzhivaViewportClass.COMPACT) {
                        ArzhivaPrimaryButton(
                            text = stringResource(Res.string.settings_add_exclusion),
                            icon = Icons.Filled.Add,
                            onClick = { showAddDialog = true }
                        )
                    }
                }
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .windowInsetsPadding(safeBottom)
            ) {
                if (exclusions.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        ArzhivaResponsiveContainer(
                            maxWidth = 540.dp,
                            contentAlignment = Alignment.Center
                        ) {
                            ArzhivaEmptyState(
                                icon = Icons.Outlined.Block,
                                title = stringResource(Res.string.settings_no_exclusions),
                                description = stringResource(Res.string.settings_excluded_files_folders_skipped),
                                actionLabel = stringResource(Res.string.settings_add_exclusion),
                                onAction = { showAddDialog = true }
                            )
                        }
                    }
                } else {
                    val keyboard = rememberKeyboardCollection(listState)
                    val shortcuts = CollectionShortcuts(
                        onToggleSelect = { index ->
                            exclusions.getOrNull(index)?.let { viewModel.setEnabled(it.id, !it.enabled) }
                        },
                        onDelete = { index -> exclusions.getOrNull(index)?.let { exclusionToRemove = it } },
                        onBack = onBack
                    )

                    ArzhivaResponsiveContainer(
                        maxWidth = ArzhivaSpacing.MaxContentWidth,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .keyboardCollection(keyboard, exclusions.size, shortcuts),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 14.dp,
                                bottom = bottomClearance
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(exclusions, key = { _, it -> it.id }) { index, exclusion ->
                                val interactionSource = remember { MutableInteractionSource() }
                                val actionsModifier = Modifier.focusProperties { canFocus = keyboard.current == index }
                                val exclusionLabel = displayValue(exclusion)
                                ArzhivaGlassSurface(
                                    variant = if (exclusion.enabled) ArzhivaGlassVariant.ELEVATED else ArzhivaGlassVariant.SOLID,
                                    accentBorder = exclusion.enabled,
                                    shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
                                    modifier = Modifier
                                        .keyboardCollectionItem(keyboard, index)
                                        .animateItem()
                                        .fillMaxWidth()
                                        .semantics(mergeDescendants = true) {}
                                        .indication(interactionSource, ripple())
                                        .focusable(interactionSource = interactionSource)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = exclusionLabel,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = palette.inkPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = labelFor(exclusion.type),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.inkSecondary
                                            )
                                        }
                                        ArzhivaGlassSwitch(
                                            checked = exclusion.enabled,
                                            onCheckedChange = { viewModel.setEnabled(exclusion.id, it) },
                                            modifier = actionsModifier.semantics {
                                                contentDescription = exclusionLabel
                                            }
                                        )
                                        ArzhivaGlassIconButton(
                                            icon = Icons.Filled.Delete,
                                            contentDescription = stringResource(Res.string.settings_remove),
                                            tone = ArzhivaTone.DANGER,
                                            onClick = { exclusionToRemove = exclusion },
                                            modifier = actionsModifier
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (viewport == ArzhivaViewportClass.COMPACT) {
            ArzhivaPrimaryButton(
                text = stringResource(Res.string.settings_add_exclusion),
                icon = Icons.Filled.Add,
                onClick = { showAddDialog = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(safeBottom)
                    .padding(end = 18.dp, bottom = LocalBottomBarInset.current + 16.dp)
            )
        }
    }

    exclusionToRemove?.let { exclusion ->
        ConfirmDialog(
            title = stringResource(Res.string.settings_remove_exclusion),
            message = stringResource(Res.string.settings_exclusion_remove_message, exclusion.value),
            confirmLabel = stringResource(Res.string.settings_remove),
            destructive = true,
            onConfirm = {
                exclusionToRemove = null
                viewModel.remove(exclusion.id)
            },
            onDismiss = { exclusionToRemove = null }
        )
    }

    if (showAddDialog) {
        AddExclusionDialog(
            onAdd = { type, value ->
                viewModel.add(type, value)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }
}

@Composable
private fun AddExclusionDialog(
    onAdd: (ExclusionType, String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    var type by remember { mutableStateOf(ExclusionType.FOLDER_PATH) }
    var value by remember { mutableStateOf("") }
    var pickerError by remember { mutableStateOf(false) }
    val folderPicker = LocalFolderPicker.current
    val filePicker = LocalFilePicker.current
    val onPick: (PickResult) -> Unit = { result ->
        pickerError = result is PickResult.Unreadable
        if (result is PickResult.Picked) value = result.path
    }

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.settings_add_exclusion),
        maxWidth = 520.dp,
        actions = {
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss
            )
            Spacer(Modifier.width(10.dp))
            ArzhivaPrimaryButton(
                text = stringResource(Res.string.settings_add),
                enabled = type == ExclusionType.HIDDEN || value.isNotBlank(),
                onClick = {
                    onAdd(type, if (type == ExclusionType.HIDDEN) "." else value.trim())
                }
            )
        }
    ) {
        FocusRingHost {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        ExclusionType.FOLDER_PATH,
                        ExclusionType.FILE_PATH,
                        ExclusionType.HIDDEN,
                        ExclusionType.EXTENSION,
                        ExclusionType.MIME_TYPE,
                        ExclusionType.PATH_PATTERN,
                        ExclusionType.MAX_SIZE
                    ).forEach { option ->
                        ArzhivaFilterChip(
                            label = labelFor(option),
                            selected = type == option,
                            onClick = {
                                if (type != option) {
                                    value = ""
                                    pickerError = false
                                }
                                type = option
                            }
                        )
                    }
                }

                when (type) {
                    ExclusionType.HIDDEN -> {
                        Text(
                            text = stringResource(Res.string.settings_skips_every_file_folder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary
                        )
                    }

                    ExclusionType.FILE_PATH, ExclusionType.FOLDER_PATH -> {
                        val isFile = type == ExclusionType.FILE_PATH
                        ArzhivaSecondaryButton(
                            text = when {
                                value.isNotEmpty() && isFile -> stringResource(Res.string.exclusions_change_file)
                                value.isNotEmpty() -> stringResource(Res.string.exclusions_change_folder)
                                isFile -> stringResource(Res.string.exclusions_choose_file)
                                else -> stringResource(Res.string.exclusions_choose_folder)
                            },
                            icon = if (isFile) Icons.AutoMirrored.Filled.InsertDriveFile else Icons.Filled.Folder,
                            tone = ArzhivaTone.TEAL,
                            onClick = {
                                pickerError = false
                                if (isFile) filePicker.pick(onPick) else folderPicker.pick(onPick)
                            }
                        )
                        if (value.isNotEmpty()) {
                            Text(
                                text = value,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                        }
                        if (pickerError) {
                            Text(
                                text = stringResource(Res.string.settings_item_lives_app_cloud),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.statusDanger
                            )
                        }
                    }

                    else -> {
                        ArzhivaGlassTextField(
                            value = value,
                            onValueChange = { value = it },
                            placeholder = hintFor(type),
                            label = hintFor(type),
                            forceLtrInput = true,
                            modifier = Modifier.fillMaxWidth().dpadExit()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun displayValue(exclusion: Exclusion): String = when (exclusion.type) {
    ExclusionType.HIDDEN -> stringResource(Res.string.exclusions_dot_names)
    else -> exclusion.value
}

@Composable
private fun labelFor(type: ExclusionType): String = when (type) {
    ExclusionType.FILE_PATH -> stringResource(Res.string.exclusions_type_file)
    ExclusionType.FOLDER_PATH -> stringResource(Res.string.exclusions_type_folder)
    ExclusionType.EXTENSION -> stringResource(Res.string.exclusions_type_extension)
    ExclusionType.MIME_TYPE -> stringResource(Res.string.exclusions_type_mime)
    ExclusionType.PATH_PATTERN -> stringResource(Res.string.exclusions_type_pattern)
    ExclusionType.MAX_SIZE -> stringResource(Res.string.exclusions_type_max_size)
    ExclusionType.HIDDEN -> stringResource(Res.string.exclusions_type_hidden)
}

@Composable
private fun hintFor(type: ExclusionType): String = when (type) {
    ExclusionType.FILE_PATH -> "/storage/emulated/0/.../file.jpg"
    ExclusionType.FOLDER_PATH -> "/storage/emulated/0/WhatsApp"
    ExclusionType.EXTENSION -> "tmp"
    ExclusionType.MIME_TYPE -> "video/"
    ExclusionType.PATH_PATTERN -> "**/Screenshots/**"
    ExclusionType.MAX_SIZE -> stringResource(Res.string.exclusions_size_in_bytes)
    ExclusionType.HIDDEN -> ""
}
