package com.drdisagree.teledrive.presentation.onboarding

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.automirrored.filled.HelpOutline
import com.drdisagree.teledrive.presentation.designsystem.icons.automirrored.filled.OpenInNew
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.ContentPaste
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Key
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.CloudUpload
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.Devices
import com.drdisagree.teledrive.presentation.designsystem.icons.outlined.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.presentation.common.UiText
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaBadgeChip
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaBrandMark
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassDialog
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassTextField
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaPrimaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSecondaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTone
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.app_name
import com.drdisagree.teledrive.resources.onboarding_action_continue
import com.drdisagree.teledrive.resources.onboarding_api_access
import com.drdisagree.teledrive.resources.onboarding_api_hash
import com.drdisagree.teledrive.resources.onboarding_api_id
import com.drdisagree.teledrive.resources.onboarding_get_api_keys
import com.drdisagree.teledrive.resources.onboarding_get_started
import com.drdisagree.teledrive.resources.onboarding_got
import com.drdisagree.teledrive.resources.onboarding_my_telegram_org
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun WelcomeStep(
    envCredentialsAvailable: Boolean,
    onContinue: () -> Unit,
    onOpenPairDialog: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ArzhivaBrandMark(size = 50.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.app_name),
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.inkPrimary
                    )
                    if (envCredentialsAvailable) {
                        ArzhivaBadgeChip(text = "API Ready", tone = ArzhivaTone.TEAL)
                    }
                }
                Text(
                    text = "Your personal cloud, powered by your own Telegram.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WelcomeFeatureRow(
                icon = Icons.Outlined.VerifiedUser,
                title = "Private & yours",
                subtitle = "Files live inside your own private Telegram channel — never on third-party servers."
            )
            WelcomeFeatureRow(
                icon = Icons.Outlined.CloudUpload,
                title = "Big files & smooth resume",
                subtitle = "Upload photos, videos, and large archives without worrying about connection drops."
            )
            WelcomeFeatureRow(
                icon = Icons.Outlined.Devices,
                title = "Phone & Desktop together",
                subtitle = "Keep the same drive accessible across Android and Linux with optional encryption."
            )
        }

        Spacer(Modifier.height(20.dp))
        ArzhivaPrimaryButton(
            text = stringResource(Res.string.onboarding_get_started),
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        ArzhivaSecondaryButton(
            text = "Sync from another device",
            icon = Icons.Outlined.Devices,
            onClick = onOpenPairDialog,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun WelcomeFeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    val palette = LocalArzhivaPalette.current
    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.ELEVATED,
        shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.accentSubtle),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.accentPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
            }
        }
    }
}

@Composable
internal fun CredentialsStep(
    envCredentialsAvailable: Boolean,
    working: Boolean,
    error: UiText?,
    onSubmit: (String, String) -> Unit,
    onOpenPairDialog: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val clipboard = LocalClipboardManager.current
    var apiId by rememberSaveable { mutableStateOf("") }
    var apiHash by rememberSaveable { mutableStateOf("") }
    var showGuide by rememberSaveable { mutableStateOf(false) }

    OnboardingPage(
        icon = Icons.Filled.Key,
        title = stringResource(Res.string.onboarding_api_access),
        description = if (envCredentialsAvailable) {
            "Local keys are ready, or enter your own Telegram API keys below."
        } else {
            "One-time setup to connect directly from your device to Telegram."
        },
        compact = true
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ArzhivaSecondaryButton(
                text = "How to get keys",
                icon = Icons.AutoMirrored.Filled.HelpOutline,
                tone = ArzhivaTone.TEAL,
                onClick = { showGuide = true },
                modifier = Modifier.weight(1.3f)
            )
            ArzhivaSecondaryButton(
                text = "Sync",
                icon = Icons.Outlined.Devices,
                onClick = onOpenPairDialog,
                modifier = Modifier.weight(0.7f)
            )
        }

        Spacer(Modifier.height(14.dp))

        ArzhivaGlassTextField(
            value = apiId,
            onValueChange = { apiId = it.filter(Char::isDigit) },
            placeholder = "e.g. 12345678",
            label = stringResource(Res.string.onboarding_api_id),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            forceLtrInput = true,
            trailing = {
                IconButton(
                    enabled = !working,
                    onClick = {
                        clipboard.getText()?.text?.trim()?.filter(Char::isDigit)
                            ?.takeIf { it.isNotEmpty() }
                            ?.let { apiId = it }
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Filled.ContentPaste,
                        contentDescription = "Paste API ID",
                        tint = palette.accentPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        )
        Spacer(Modifier.height(10.dp))
        ArzhivaGlassTextField(
            value = apiHash,
            onValueChange = { apiHash = it.trim() },
            placeholder = "32-character secret hash",
            label = stringResource(Res.string.onboarding_api_hash),
            forceLtrInput = true,
            trailing = {
                IconButton(
                    enabled = !working,
                    onClick = {
                        clipboard.getText()?.text?.trim()?.takeIf { it.isNotEmpty() }?.let { apiHash = it }
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Filled.ContentPaste,
                        contentDescription = "Paste API Hash",
                        tint = palette.accentPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        )

        ErrorAndAction(
            working = working,
            error = error,
            actionLabel = stringResource(Res.string.onboarding_action_continue),
            enabled = apiId.isNotBlank() && apiHash.isNotBlank(),
            onAction = { onSubmit(apiId, apiHash) }
        )
    }

    if (showGuide) {
        ApiGuideDialog(onDismiss = { showGuide = false })
    }
}

@Composable
internal fun StepMiniRow(step: String, text: String) {
    val palette = LocalArzhivaPalette.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(palette.accentSubtle),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = step,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = palette.accentPrimary
            )
        }
        Text(text = text, style = MaterialTheme.typography.bodySmall, color = palette.inkPrimary)
    }
}

@Composable
internal fun ApiGuideDialog(onDismiss: () -> Unit) {
    val palette = LocalArzhivaPalette.current
    val uriHandler = LocalUriHandler.current
    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.onboarding_get_api_keys),
        subtitle = "Follow these 3 quick steps once. Your keys stay encrypted on this device.",
        maxWidth = 460.dp,
        actions = {
            ArzhivaPrimaryButton(text = stringResource(Res.string.onboarding_got), onClick = onDismiss)
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GuideCard(1) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Open my.telegram.org and log in with your phone number. Enter the confirmation code Telegram sends to your chat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkPrimary
                    )
                    ArzhivaSecondaryButton(
                        text = stringResource(Res.string.onboarding_my_telegram_org),
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                        tone = ArzhivaTone.TEAL,
                        onClick = { uriHandler.openUri("https://my.telegram.org") }
                    )
                }
            }
            GuideCard(2) {
                Text(
                    text = "Tap \"API development tools\". If asked to create an app, type any title and short name (for example Arzhiva), choose Other, and submit.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkPrimary
                )
            }
            GuideCard(3) {
                Text(
                    text = "Copy the numeric \"App api_id\" and the 32-character \"App api_hash\", then use the Paste icons on the previous screen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkPrimary
                )
            }
        }
    }
}

@Composable
private fun GuideCard(number: Int, content: @Composable () -> Unit) {
    val palette = LocalArzhivaPalette.current
    ArzhivaGlassSurface(variant = ArzhivaGlassVariant.ELEVATED, modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(13.dp), verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(palette.accentPrimary),
                contentAlignment = Alignment.Center
            ) {
                Text(number.toString(), style = MaterialTheme.typography.labelMedium, color = palette.onAccentPrimary)
            }
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) { content() }
        }
    }
}
