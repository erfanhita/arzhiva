package com.drdisagree.teledrive.presentation.applock

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Fingerprint
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.LockOpen
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaAmbientCanvas
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaBrandMark
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaInlineBanner
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaPrimaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTone
import com.drdisagree.teledrive.presentation.platform.system.LocalDeviceOwnerGate
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.lock_prompt_title
import com.drdisagree.teledrive.resources.lock_screen_title
import com.drdisagree.teledrive.resources.lock_unlock
import org.jetbrains.compose.resources.stringResource

/** Falls back to the device credential when biometrics are unavailable or locked out. */
@Composable
fun LockScreen(onUnlocked: () -> Unit) {
    val deviceOwnerGate = LocalDeviceOwnerGate.current
    var statusText by remember { mutableStateOf<String?>(null) }
    var promptTrigger by remember { mutableIntStateOf(0) }
    val promptTitle = stringResource(Res.string.lock_prompt_title)
    val palette = LocalArzhivaPalette.current

    LaunchedEffect(promptTrigger) {
        deviceOwnerGate.require(
            title = promptTitle,
            subtitle = "",
            onDenied = { error -> statusText = error }
        ) {
            onUnlocked()
        }
    }

    ArzhivaAmbientCanvas(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            ArzhivaGlassSurface(
                variant = ArzhivaGlassVariant.FROSTED,
                shape = RoundedCornerShape(ArzhivaSpacing.RadiusSheet),
                accentBorder = true,
                shadowElevation = 24.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(palette.accentSubtle, palette.telemetryCobaltSubtle)
                                )
                            )
                            .border(
                                1.dp,
                                palette.accentPrimary.copy(alpha = 0.45f),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        ArzhivaBrandMark(size = 52.dp)
                    }

                    Text(
                        text = stringResource(Res.string.lock_screen_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.inkPrimary,
                        textAlign = TextAlign.Center
                    )

                    if (statusText != null) {
                        ArzhivaInlineBanner(
                            title = statusText.orEmpty(),
                            icon = Icons.Outlined.WarningAmber,
                            tone = ArzhivaTone.DANGER
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.surfaceElevated)
                                .border(1.dp, palette.borderHairline, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LockOpen,
                                contentDescription = null,
                                tint = palette.accentPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    ArzhivaPrimaryButton(
                        text = stringResource(Res.string.lock_unlock),
                        icon = Icons.Filled.Fingerprint,
                        onClick = { promptTrigger++ },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
