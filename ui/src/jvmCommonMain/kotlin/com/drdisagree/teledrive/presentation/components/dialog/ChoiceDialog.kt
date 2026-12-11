package com.drdisagree.teledrive.presentation.components.dialog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassDialog
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSecondaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_cancel
import org.jetbrains.compose.resources.stringResource
import com.drdisagree.teledrive.presentation.components.file.label

@Composable
fun <T> ChoiceDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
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
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (value, label) ->
                val isSelected = value == selected
                val shape = RoundedCornerShape(ArzhivaSpacing.RadiusControl)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(
                            if (isSelected) palette.accentSubtle else palette.surfaceElevated
                        )
                        .border(
                            width = 1.dp,
                            color = if (isSelected) palette.accentPrimary.copy(alpha = 0.65f) else palette.borderHairline,
                            shape = shape
                        )
                        .selectable(
                            selected = isSelected,
                            role = Role.RadioButton,
                            onClick = { onSelect(value) }
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (isSelected) palette.inkPrimary else palette.inkSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) palette.accentPrimary else palette.surfaceOverlay)
                            .border(
                                1.dp,
                                if (isSelected) palette.accentPrimary else palette.borderStrong,
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = palette.onAccentPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
