package com.drdisagree.teledrive.presentation.components.file

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSheetSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.info_contents
import com.drdisagree.teledrive.resources.info_created
import com.drdisagree.teledrive.resources.info_favorite
import com.drdisagree.teledrive.resources.info_modified
import com.drdisagree.teledrive.resources.info_no
import com.drdisagree.teledrive.resources.info_yes
import org.jetbrains.compose.resources.stringResource
import com.drdisagree.teledrive.presentation.components.collection.contentsLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderInfoSheet(folder: DriveFolder, onDismiss: () -> Unit) {
    val palette = LocalArzhivaPalette.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.Transparent,
        dragHandle = null
    ) {
        ArzhivaGlassSheetSurface {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.inkPrimary
                )
                ArzhivaGlassSurface(
                    variant = ArzhivaGlassVariant.ELEVATED,
                    shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FolderDetailRow(stringResource(Res.string.info_contents), folder.contentsLabel())
                        FolderDetailRow(stringResource(Res.string.info_created), Formatters.dateTime(folder.createdAt))
                        FolderDetailRow(stringResource(Res.string.info_modified), Formatters.dateTime(folder.modifiedAt))
                        FolderDetailRow(
                            stringResource(Res.string.info_favorite),
                            stringResource(if (folder.isFavorite) Res.string.info_yes else Res.string.info_no)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderDetailRow(label: String, value: String) {
    val palette = LocalArzhivaPalette.current
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary,
            modifier = Modifier
                .padding(end = 12.dp)
                .weight(0.36f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = palette.inkPrimary,
            modifier = Modifier.weight(0.64f)
        )
    }
}
