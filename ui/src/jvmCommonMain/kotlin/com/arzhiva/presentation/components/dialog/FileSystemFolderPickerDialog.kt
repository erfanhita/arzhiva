package com.arzhiva.presentation.components.dialog

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.arzhiva.presentation.designsystem.desktopHorizontalScroll
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.ArrowBack
import com.arzhiva.presentation.designsystem.icons.filled.CreateNewFolder
import com.arzhiva.presentation.designsystem.icons.filled.Folder
import com.arzhiva.presentation.designsystem.icons.filled.Home
import com.arzhiva.presentation.designsystem.icons.filled.Lock
import com.arzhiva.presentation.designsystem.icons.filled.SystemUpdateAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.ArzhivaFilterChip
import com.arzhiva.presentation.designsystem.ArzhivaGlassDialog
import com.arzhiva.presentation.designsystem.ArzhivaGlassIconButton
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassTextField
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaInlineBanner
import com.arzhiva.presentation.designsystem.ArzhivaPrimaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.resources.Res
import com.arzhiva.resources.common_cancel
import com.arzhiva.resources.common_create
import com.arzhiva.resources.common_folder_name
import com.arzhiva.resources.common_no_subfolders
import com.arzhiva.resources.common_one_level
import com.arzhiva.resources.files_new_folder
import com.arzhiva.resources.picker_folder_create_failed
import com.arzhiva.resources.picker_folder_unreadable
import com.arzhiva.resources.picker_folder_unreadable_hint
import com.arzhiva.resources.picker_internal_storage
import com.arzhiva.resources.picker_select_this_folder
import com.arzhiva.resources.picker_title_select_folder
import com.arzhiva.resources.picker_use_saf
import java.io.File
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import com.arzhiva.presentation.components.pointer.FocusRingHost
import com.arzhiva.presentation.components.collection.FolderListResult
import com.arzhiva.presentation.components.file.QuickFolderChip
import com.arzhiva.presentation.components.collection.backspaceUp
import com.arzhiva.presentation.components.pointer.dpadExit
import com.arzhiva.presentation.components.collection.keyboardCollection
import com.arzhiva.presentation.components.collection.keyboardCollectionItem
import com.arzhiva.presentation.components.file.label
import com.arzhiva.presentation.components.collection.rememberKeyboardCollection

@Composable
fun FileSystemFolderPickerDialog(
    rootPath: String,
    listSubfolders: suspend (String) -> FolderListResult,
    createSubfolder: (suspend (parentPath: String, name: String) -> Boolean)? = null,
    onUseSaf: (() -> Unit)? = null,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    var currentPath by remember { mutableStateOf(rootPath) }
    var resultState by remember {
        mutableStateOf<FolderListResult>(FolderListResult.Success(emptyList()))
    }
    var loading by remember { mutableStateOf(true) }
    var naming by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(currentPath, listSubfolders) {
        loading = true
        resultState = listSubfolders(currentPath)
        loading = false
    }

    val parentPath = remember(currentPath, rootPath) {
        val trimmed = currentPath.trimEnd('/')
        val rootTrimmed = rootPath.trimEnd('/')
        if (trimmed.isEmpty() || trimmed == rootTrimmed) null
        else {
            val idx = trimmed.lastIndexOf('/')
            if (idx <= 0) "/" else trimmed.substring(0, idx)
        }
    }

    val quickChips = remember(rootPath) {
        val base = rootPath.trimEnd('/')
        val candidates = listOf(
            QuickFolderChip(label = "", path = base, isHome = true),
            QuickFolderChip(label = "Download", path = "$base/Download"),
            QuickFolderChip(label = "Documents", path = "$base/Documents"),
            QuickFolderChip(label = "DCIM", path = "$base/DCIM"),
            QuickFolderChip(label = "Pictures", path = "$base/Pictures")
        )
        candidates.filter { it.isHome || File(it.path).exists() }
    }

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.picker_title_select_folder),
        maxWidth = 520.dp,
        headerTrailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (parentPath != null) {
                    ArzhivaGlassIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(Res.string.common_one_level),
                        onClick = { currentPath = parentPath }
                    )
                }
                if (createSubfolder != null && resultState is FolderListResult.Success) {
                    ArzhivaGlassIconButton(
                        icon = Icons.Filled.CreateNewFolder,
                        contentDescription = stringResource(Res.string.files_new_folder),
                        tone = ArzhivaTone.TEAL,
                        onClick = { naming = true }
                    )
                }
            }
        },
        actions = {
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss
            )
            Spacer(Modifier.width(10.dp))
            ArzhivaPrimaryButton(
                text = stringResource(Res.string.picker_select_this_folder),
                enabled = resultState is FolderListResult.Success,
                onClick = { onConfirm(currentPath) }
            )
        }
    ) {
        FocusRingHost {
            Column(
                modifier = Modifier.backspaceUp(parentPath?.let { path -> { currentPath = path } }),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (quickChips.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .desktopHorizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickChips.forEach { chip ->
                            ArzhivaFilterChip(
                                label = if (chip.isHome) stringResource(Res.string.picker_internal_storage) else chip.label,
                                selected = currentPath == chip.path,
                                icon = when {
                                    chip.isHome -> Icons.Filled.Home
                                    chip.label == "Download" -> Icons.Filled.SystemUpdateAlt
                                    else -> Icons.Filled.Folder
                                },
                                onClick = { currentPath = chip.path }
                            )
                        }
                    }
                }

                Text(
                    text = currentPath,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accentPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                when (val res = resultState) {
                    is FolderListResult.Unreadable -> {
                        ArzhivaInlineBanner(
                            title = stringResource(Res.string.picker_folder_unreadable),
                            subtitle = stringResource(Res.string.picker_folder_unreadable_hint),
                            icon = Icons.Filled.Lock,
                            tone = ArzhivaTone.DANGER
                        )
                    }

                    is FolderListResult.Success -> {
                        val subfolders = res.items
                        if (subfolders.isEmpty() && !loading) {
                            Text(
                                text = stringResource(Res.string.common_no_subfolders),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkSecondary,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        } else {
                            val listState = remember(currentPath) { LazyListState() }
                            val keyboard = rememberKeyboardCollection(listState)
                            Box(modifier = Modifier.heightIn(max = 260.dp)) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.keyboardCollection(keyboard, subfolders.size),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    itemsIndexed(subfolders, key = { _, it -> it.path }) { index, item ->
                                        val rowShape = RoundedCornerShape(ArzhivaSpacing.RadiusControl)
                                        ArzhivaGlassSurface(
                                            variant = ArzhivaGlassVariant.SOLID,
                                            shape = rowShape,
                                            modifier = Modifier
                                                .keyboardCollectionItem(keyboard, index)
                                                .fillMaxWidth()
                                                .clip(rowShape)
                                                .clickable(role = Role.Button) {
                                                    currentPath = item.path
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Folder,
                                                    contentDescription = null,
                                                    tint = palette.accentPrimary
                                                )
                                                Spacer(Modifier.width(12.dp))
                                                Text(
                                                    text = item.name,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = palette.inkPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                                ScrollEdgeFade(
                                    visible = listState.canScrollBackward,
                                    top = true,
                                    modifier = Modifier.align(Alignment.TopCenter)
                                )
                                ScrollEdgeFade(
                                    visible = listState.canScrollForward,
                                    top = false,
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                )
                            }
                        }
                    }
                }

                if (onUseSaf != null) {
                    ArzhivaSecondaryButton(
                        text = stringResource(Res.string.picker_use_saf),
                        tone = ArzhivaTone.TEAL,
                        onClick = onUseSaf,
                        modifier = Modifier.align(Alignment.End)
                    )
                }
            }
        }
    }

    if (naming && createSubfolder != null) {
        var name by remember { mutableStateOf("") }
        var createError by remember { mutableStateOf(false) }
        ArzhivaGlassDialog(
            onDismissRequest = { naming = false },
            title = stringResource(Res.string.files_new_folder),
            actions = {
                ArzhivaSecondaryButton(
                    text = stringResource(Res.string.common_cancel),
                    onClick = { naming = false }
                )
                Spacer(Modifier.width(10.dp))
                ArzhivaPrimaryButton(
                    text = stringResource(Res.string.common_create),
                    enabled = name.isNotBlank(),
                    onClick = {
                        scope.launch {
                            val ok = createSubfolder(currentPath, name.trim())
                            if (ok) {
                                resultState = listSubfolders(currentPath)
                                naming = false
                            } else {
                                createError = true
                            }
                        }
                    }
                )
            }
        ) {
            FocusRingHost {
                ArzhivaGlassTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        createError = false
                    },
                    placeholder = stringResource(Res.string.common_folder_name),
                    label = stringResource(Res.string.common_folder_name),
                    isError = createError,
                    supportingText = if (createError) {
                        stringResource(Res.string.picker_folder_create_failed)
                    } else null,
                    modifier = Modifier.fillMaxWidth().dpadExit()
                )
            }
        }
    }
}

@Composable
private fun ScrollEdgeFade(
    visible: Boolean,
    top: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        val container = palette.glassChromeBottom
        val colors = if (top) {
            listOf(container, Color.Transparent)
        } else {
            listOf(Color.Transparent, container)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .background(Brush.verticalGradient(colors))
        )
    }
}
