package com.drdisagree.teledrive.presentation.components.dialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.GppBad
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaPrimaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.session_broken_action
import com.drdisagree.teledrive.resources.session_broken_message
import com.drdisagree.teledrive.resources.session_broken_title
import com.drdisagree.teledrive.resources.session_revoked_message
import com.drdisagree.teledrive.resources.session_revoked_title
import org.jetbrains.compose.resources.stringResource
import com.drdisagree.teledrive.presentation.components.pointer.FocusRingHost

/** No way out but signing in again, since the app cannot reach Telegram at all. */
@Composable
fun SessionBrokenDialog(revoked: Boolean, onSignInAgain: () -> Unit) {
    val palette = LocalArzhivaPalette.current
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            ArzhivaGlassSurface(
                variant = ArzhivaGlassVariant.CHROME,
                shape = RoundedCornerShape(ArzhivaSpacing.RadiusSheet),
                shadowElevation = 24.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
            ) {
                FocusRingHost {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.GppBad,
                                contentDescription = null,
                                tint = palette.statusDanger,
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = stringResource(
                                    if (revoked) Res.string.session_revoked_title
                                    else Res.string.session_broken_title
                                ),
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.inkPrimary
                            )
                        }
                        Text(
                            text = stringResource(
                                if (revoked) Res.string.session_revoked_message
                                else Res.string.session_broken_message
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            ArzhivaPrimaryButton(
                                text = stringResource(Res.string.session_broken_action),
                                onClick = onSignInAgain
                            )
                        }
                    }
                }
            }
        }
    }
}
