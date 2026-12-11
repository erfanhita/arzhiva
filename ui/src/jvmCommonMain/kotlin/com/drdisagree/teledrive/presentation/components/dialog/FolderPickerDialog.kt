package com.drdisagree.teledrive.presentation.components.dialog

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.automirrored.filled.ArrowBack
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.CreateNewFolder
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Folder
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassDialog
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassIconButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassTextField
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaPrimaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSecondaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTone
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_cancel
import com.drdisagree.teledrive.resources.common_create
import com.drdisagree.teledrive.resources.common_drive_root
import com.drdisagree.teledrive.resources.common_folder_name
import com.drdisagree.teledrive.resources.common_no_subfolders
import com.drdisagree.teledrive.resources.common_one_level
import com.drdisagree.teledrive.resources.files_new_folder
import org.jetbrains.compose.resources.stringResource
import com.drdisagree.teledrive.presentation.components.pointer.FocusRingHost
import com.drdisagree.teledrive.presentation.components.collection.backspaceUp
import com.drdisagree.teledrive.presentation.components.pointer.dpadExit
import com.drdisagree.teledrive.presentation.components.collection.keyboardCollection
import com.drdisagree.teledrive.presentation.components.collection.keyboardCollectionItem
import com.drdisagree.teledrive.presentation.components.file.label
import com.drdisagree.teledrive.presentation.components.collection.rememberKeyboardCollection

/** Navigating into a folder does not select it; confirming targets the folder being shown. */
@Composable
fun FolderPickerDialog(
    title: String,
    confirmLabel: String,
    childrenOf: (String?) -> List<DriveFolder>,
    nameOf: (String) -> String,
    parentOf: (String) -> String?,
    excludedFolderIds: Set<String> = emptySet(),
    onCreateFolder: ((parentId: String?, name: String) -> Unit)? = null,
    onConfirm: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    var currentId by remember { mutableStateOf<String?>(null) }
    var naming by remember { mutableStateOf(false) }
    val children = childrenOf(currentId).filterNot { it.id in excludedFolderIds }

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = title,
        maxWidth = 480.dp,
        headerTrailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (currentId != null) {
                    ArzhivaGlassIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(Res.string.common_one_level),
                        onClick = { currentId = parentOf(currentId!!) }
                    )
                }
                if (onCreateFolder != null) {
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
                text = confirmLabel,
                onClick = { onConfirm(currentId) }
            )
        }
    ) {
        FocusRingHost {
            Column(
                modifier = Modifier.backspaceUp(currentId?.let { id -> { currentId = parentOf(id) } }),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ArzhivaGlassSurface(
                    variant = ArzhivaGlassVariant.TINTED,
                    shape = RoundedCornerShape(ArzhivaSpacing.RadiusControl),
                    accentBorder = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Home,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = palette.accentPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = currentId?.let(nameOf) ?: stringResource(Res.string.common_drive_root),
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (children.isEmpty()) {
                    Text(
                        text = stringResource(Res.string.common_no_subfolders),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    val listState = remember(currentId) { LazyListState() }
                    val keyboard = rememberKeyboardCollection(listState)
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .heightIn(max = 280.dp)
                            .keyboardCollection(keyboard, children.size),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(children, key = { _, it -> it.id }) { index, folder ->
                            val rowShape = RoundedCornerShape(ArzhivaSpacing.RadiusControl)
                            ArzhivaGlassSurface(
                                variant = ArzhivaGlassVariant.SOLID,
                                shape = rowShape,
                                modifier = Modifier
                                    .keyboardCollectionItem(keyboard, index)
                                    .fillMaxWidth()
                                    .clip(rowShape)
                                    .clickable(role = Role.Button) { currentId = folder.id }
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
                                        text = folder.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (naming && onCreateFolder != null) {
        var name by remember { mutableStateOf("") }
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
                        onCreateFolder(currentId, name.trim())
                        naming = false
                    }
                )
            }
        ) {
            FocusRingHost {
                ArzhivaGlassTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = stringResource(Res.string.common_folder_name),
                    label = stringResource(Res.string.common_folder_name),
                    modifier = Modifier.fillMaxWidth().dpadExit()
                )
            }
        }
    }
}
