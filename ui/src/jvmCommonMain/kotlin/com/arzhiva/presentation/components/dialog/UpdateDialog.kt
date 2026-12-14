package com.arzhiva.presentation.components.dialog

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arzhiva.core.update.AppRelease
import com.arzhiva.presentation.common.MarkdownText
import com.arzhiva.presentation.designsystem.ArzhivaGlassDialog
import com.arzhiva.presentation.designsystem.ArzhivaPrimaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.resources.Res
import com.arzhiva.resources.about_update_download
import com.arzhiva.resources.about_update_from
import com.arzhiva.resources.about_update_later
import com.arzhiva.resources.about_update_title
import com.arzhiva.resources.about_update_view_page
import org.jetbrains.compose.resources.stringResource
import com.arzhiva.presentation.components.pointer.FocusRingHost

@Composable
fun UpdateDialog(
    release: AppRelease,
    currentVersion: String,
    onOpenUrl: (String) -> Unit,
    onDownload: () -> Unit,
    onDismiss: () -> Unit
) {
    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.about_update_title, release.version),
        subtitle = stringResource(
            Res.string.about_update_from,
            currentVersion,
            release.version
        ),
        maxWidth = 500.dp,
        actions = {
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.about_update_later),
                onClick = onDismiss
            )
            if (release.pageUrl.isNotBlank() && release.pageUrl != release.preferredOpenUrl) {
                Spacer(Modifier.width(8.dp))
                ArzhivaSecondaryButton(
                    text = stringResource(Res.string.about_update_view_page),
                    onClick = { onOpenUrl(release.pageUrl) }
                )
            }
            Spacer(Modifier.width(10.dp))
            ArzhivaPrimaryButton(
                text = stringResource(Res.string.about_update_download),
                onClick = onDownload
            )
        }
    ) {
        if (release.notes.isNotBlank()) {
            FocusRingHost {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    MarkdownText(
                        text = release.notes,
                        onOpenUrl = onOpenUrl
                    )
                }
            }
        }
    }
}
