package com.drdisagree.teledrive.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.automirrored.filled.OpenInNew
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.AccountCircle
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.BugReport
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Check
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.CloudDone
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Code
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.ContentCopy
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Description
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.EnhancedEncryption
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Layers
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Link
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaBadgeChip
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaBrandMark
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaStatusPill
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTone
import com.drdisagree.teledrive.presentation.platform.system.LocalAppVersion
import com.drdisagree.teledrive.presentation.platform.system.LocalPlatformCapabilities
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.about_backend_connected
import com.drdisagree.teledrive.resources.about_backend_summary
import com.drdisagree.teledrive.resources.about_backend_title
import com.drdisagree.teledrive.resources.about_cache_title
import com.drdisagree.teledrive.resources.about_copied
import com.drdisagree.teledrive.resources.about_copy_summary
import com.drdisagree.teledrive.resources.about_copy_summary_subtitle
import com.drdisagree.teledrive.resources.about_developer_subtitle
import com.drdisagree.teledrive.resources.about_developer_title
import com.drdisagree.teledrive.resources.about_encryption_off
import com.drdisagree.teledrive.resources.about_encryption_on
import com.drdisagree.teledrive.resources.about_encryption_title
import com.drdisagree.teledrive.resources.about_github_profile_subtitle
import com.drdisagree.teledrive.resources.about_github_profile_title
import com.drdisagree.teledrive.resources.about_github_subtitle
import com.drdisagree.teledrive.resources.about_github_title
import com.drdisagree.teledrive.resources.about_license_subtitle
import com.drdisagree.teledrive.resources.about_license_title
import com.drdisagree.teledrive.resources.about_maintainer_credit
import com.drdisagree.teledrive.resources.about_platform_android
import com.drdisagree.teledrive.resources.about_platform_desktop
import com.drdisagree.teledrive.resources.about_section_architecture
import com.drdisagree.teledrive.resources.about_section_diagnostics
import com.drdisagree.teledrive.resources.about_section_project
import com.drdisagree.teledrive.resources.about_status_active
import com.drdisagree.teledrive.resources.about_status_off
import com.drdisagree.teledrive.resources.about_tagline
import com.drdisagree.teledrive.resources.about_transfers_summary
import com.drdisagree.teledrive.resources.about_transfers_title
import com.drdisagree.teledrive.resources.about_version
import com.drdisagree.teledrive.resources.app_name
import com.drdisagree.teledrive.resources.settings_share_debug_log
import com.drdisagree.teledrive.resources.settings_share_debug_log_subtitle
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

private const val GITHUB_REPO_URL = "https://github.com/erfanhita/arzhiva"
private const val GITHUB_PROFILE_URL = "https://github.com/erfanhita"
private const val LICENSE_URL = "https://github.com/erfanhita/arzhiva/blob/main/LICENSE"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutSection(state: SettingsUiState, viewModel: SettingsViewModel) {
    val palette = LocalArzhivaPalette.current
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val openExternalUrl: (String) -> Unit = { url -> runCatching { uriHandler.openUri(url) } }
    val capabilities = LocalPlatformCapabilities.current
    val appVersion = LocalAppVersion.current
    val platformLabel = stringResource(
        if (capabilities.supportsStartWithComputer) Res.string.about_platform_desktop
        else Res.string.about_platform_android
    )
    val encryptionActive = state.preferences.encryptFiles
    val encryptionStatus = stringResource(
        if (encryptionActive) Res.string.about_status_active else Res.string.about_status_off
    )
    val cacheSizeText = Formatters.bytes(state.cacheStats.totalBytes)
    var copiedSummary by remember { mutableStateOf(false) }

    LaunchedEffect(copiedSummary) {
        if (copiedSummary) {
            delay(2_000)
            copiedSummary = false
        }
    }

    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.FROSTED,
        shape = RoundedCornerShape(ArzhivaSpacing.RadiusSheet),
        accentBorder = true,
        shadowElevation = 14.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 22.dp)
        ) {
            ArzhivaBrandMark(size = 80.dp)
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(Res.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                color = palette.inkPrimary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ArzhivaBadgeChip(
                    text = stringResource(Res.string.about_version, appVersion),
                    tone = ArzhivaTone.TEAL,
                    forceLtrText = true
                )
                ArzhivaBadgeChip(
                    text = platformLabel,
                    tone = ArzhivaTone.COBALT
                )
            }
            Text(
                text = stringResource(Res.string.about_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(Res.string.about_maintainer_credit),
                style = MaterialTheme.typography.labelMedium,
                color = palette.accentPrimary,
                textAlign = TextAlign.Center
            )
        }
    }

    val externalLinkIcon: @Composable () -> Unit = {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = null,
            tint = palette.inkTertiary,
            modifier = Modifier.size(16.dp)
        )
    }

    SettingsSectionTitle(stringResource(Res.string.about_section_project))
    SettingsGroup {
        add {
            SettingsInfoRow(
                title = stringResource(Res.string.about_developer_title),
                subtitle = stringResource(Res.string.about_developer_subtitle),
                icon = Icons.Filled.AccountCircle
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.about_github_title),
                subtitle = stringResource(Res.string.about_github_subtitle),
                icon = Icons.Filled.Code,
                trailing = externalLinkIcon,
                onClick = { openExternalUrl(GITHUB_REPO_URL) }
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.about_github_profile_title),
                subtitle = stringResource(Res.string.about_github_profile_subtitle),
                icon = Icons.Filled.Link,
                trailing = externalLinkIcon,
                onClick = { openExternalUrl(GITHUB_PROFILE_URL) }
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.about_license_title),
                subtitle = stringResource(Res.string.about_license_subtitle),
                icon = Icons.Filled.Description,
                trailing = externalLinkIcon,
                onClick = { openExternalUrl(LICENSE_URL) }
            )
        }
    }

    SettingsSectionTitle(stringResource(Res.string.about_section_architecture))
    SettingsGroup {
        add {
            SettingsInfoRow(
                title = stringResource(Res.string.about_encryption_title),
                subtitle = stringResource(
                    if (encryptionActive) Res.string.about_encryption_on
                    else Res.string.about_encryption_off
                ),
                icon = Icons.Filled.EnhancedEncryption,
                trailing = {
                    ArzhivaStatusPill(
                        text = encryptionStatus,
                        dotColor = if (encryptionActive) palette.statusSuccess else palette.vaultAmber
                    )
                }
            )
        }
        add {
            SettingsInfoRow(
                title = stringResource(Res.string.about_transfers_title),
                subtitle = stringResource(Res.string.about_transfers_summary),
                icon = Icons.Filled.Layers
            )
        }
        add {
            val formattedPhone = state.user?.phoneNumber
                ?.takeIf { it.isNotBlank() }
                ?.let { raw -> if (raw.startsWith("+")) raw else "+$raw" }
            SettingsInfoRow(
                title = stringResource(Res.string.about_backend_title),
                subtitle = if (formattedPhone != null) {
                    stringResource(Res.string.about_backend_connected, formattedPhone)
                } else {
                    stringResource(Res.string.about_backend_summary)
                },
                icon = Icons.Filled.CloudDone
            )
        }
        add {
            SettingsInfoRow(
                title = stringResource(Res.string.about_cache_title),
                subtitle = cacheSizeText,
                icon = Icons.Filled.Storage
            )
        }
    }

    val copySummaryText = buildString {
        append("ARZHIVA ")
        append(appVersion)
        append(" (")
        append(platformLabel)
        append(")\n")
        append("Developer: Erfan Hita (")
        append(GITHUB_PROFILE_URL)
        append(")\n")
        append("Repository: ")
        append(GITHUB_REPO_URL)
        append('\n')
        append("Encryption: ")
        append(if (encryptionActive) "AES-256-GCM + PBKDF2-HMAC-SHA256" else "Off")
        append('\n')
        append("Local Cache: ")
        append(cacheSizeText)
    }

    SettingsSectionTitle(stringResource(Res.string.about_section_diagnostics))
    SettingsGroup {
        add {
            SettingsClickRow(
                title = stringResource(Res.string.about_copy_summary),
                subtitle = stringResource(Res.string.about_copy_summary_subtitle),
                icon = if (copiedSummary) Icons.Filled.Check else Icons.Filled.ContentCopy,
                onClick = {
                    clipboard.setText(AnnotatedString(copySummaryText))
                    copiedSummary = true
                },
                trailing = if (copiedSummary) {
                    {
                        ArzhivaBadgeChip(
                            text = stringResource(Res.string.about_copied),
                            tone = ArzhivaTone.SUCCESS
                        )
                    }
                } else {
                    null
                }
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_share_debug_log),
                subtitle = stringResource(Res.string.settings_share_debug_log_subtitle),
                icon = Icons.Filled.BugReport,
                onClick = viewModel::shareDebugLog
            )
        }
    }
}
