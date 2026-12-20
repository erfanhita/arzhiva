package com.arzhiva.presentation.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.rememberCoroutineScope
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.OpenInNew
import com.arzhiva.presentation.designsystem.icons.filled.AccountCircle
import com.arzhiva.presentation.designsystem.icons.filled.BugReport
import com.arzhiva.presentation.designsystem.icons.filled.Check
import com.arzhiva.presentation.designsystem.icons.filled.CloudDone
import com.arzhiva.presentation.designsystem.icons.filled.Code
import com.arzhiva.presentation.designsystem.icons.filled.ContentCopy
import com.arzhiva.presentation.designsystem.icons.filled.Description
import com.arzhiva.presentation.designsystem.icons.filled.EnhancedEncryption
import com.arzhiva.presentation.designsystem.icons.filled.Favorite
import com.arzhiva.presentation.designsystem.icons.filled.Layers
import com.arzhiva.presentation.designsystem.icons.filled.Link
import com.arzhiva.presentation.designsystem.icons.filled.Refresh
import com.arzhiva.presentation.designsystem.icons.filled.Star
import com.arzhiva.presentation.designsystem.icons.filled.Storage
import com.arzhiva.presentation.designsystem.icons.filled.SystemUpdateAlt
import com.arzhiva.presentation.designsystem.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arzhiva.presentation.common.Formatters
import com.arzhiva.presentation.components.dialog.UpdateDialog
import com.arzhiva.presentation.designsystem.ArzhivaBadgeChip
import com.arzhiva.presentation.designsystem.ArzhivaBrandMark
import com.arzhiva.presentation.designsystem.ArzhivaGlassDialog
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaPrimaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.designsystem.ArzhivaStatusPill
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.platform.system.CoffeePurchaseOutcome
import com.arzhiva.presentation.platform.system.CoffeeTier
import com.arzhiva.presentation.platform.system.LocalAppVersion
import com.arzhiva.presentation.platform.system.LocalPlatformCapabilities
import com.arzhiva.presentation.platform.system.LocalStoreSupportActions
import com.arzhiva.presentation.platform.system.StoreSupportActions
import com.arzhiva.presentation.support.SupportArzhivaDialog
import com.arzhiva.resources.Res
import com.arzhiva.resources.about_store_check_update_subtitle
import com.arzhiva.resources.about_store_check_update_title
import com.arzhiva.resources.about_store_other_apps_subtitle
import com.arzhiva.resources.about_store_other_apps_title
import com.arzhiva.resources.about_store_rate_subtitle
import com.arzhiva.resources.about_store_rate_title
import com.arzhiva.resources.about_supporter_badge
import com.arzhiva.resources.about_tipjar_dialog_intro
import com.arzhiva.resources.about_tipjar_dialog_title
import com.arzhiva.resources.about_tipjar_subtitle
import com.arzhiva.resources.about_tipjar_thanks
import com.arzhiva.resources.about_tipjar_title
import com.arzhiva.resources.about_backend_connected
import com.arzhiva.resources.about_backend_summary
import com.arzhiva.resources.about_backend_title
import com.arzhiva.resources.about_cache_title
import com.arzhiva.resources.about_check_updates_available
import com.arzhiva.resources.about_check_updates_checking
import com.arzhiva.resources.about_check_updates_failed
import com.arzhiva.resources.about_check_updates_idle
import com.arzhiva.resources.about_check_updates_retry
import com.arzhiva.resources.about_check_updates_title
import com.arzhiva.resources.about_check_updates_up_to_date_badge
import com.arzhiva.resources.about_copied
import com.arzhiva.resources.about_copy_summary
import com.arzhiva.resources.about_copy_summary_subtitle
import com.arzhiva.resources.about_developer_subtitle
import com.arzhiva.resources.about_developer_title
import com.arzhiva.resources.about_encryption_off
import com.arzhiva.resources.about_encryption_on
import com.arzhiva.resources.about_encryption_title
import com.arzhiva.resources.about_github_profile_subtitle
import com.arzhiva.resources.about_github_profile_title
import com.arzhiva.resources.about_github_subtitle
import com.arzhiva.resources.about_github_title
import com.arzhiva.resources.about_license_subtitle
import com.arzhiva.resources.about_license_title
import com.arzhiva.resources.about_maintainer_credit
import com.arzhiva.resources.about_no_update
import com.arzhiva.resources.about_platform_android
import com.arzhiva.resources.about_platform_desktop
import com.arzhiva.resources.about_section_architecture
import com.arzhiva.resources.about_section_diagnostics
import com.arzhiva.resources.about_section_project
import com.arzhiva.resources.about_section_updates
import com.arzhiva.resources.about_status_active
import com.arzhiva.resources.about_status_off
import com.arzhiva.resources.about_support_address_label
import com.arzhiva.resources.about_support_asset
import com.arzhiva.resources.about_support_close
import com.arzhiva.resources.about_support_copy_address
import com.arzhiva.resources.about_support_dialog_intro
import com.arzhiva.resources.about_support_dialog_title
import com.arzhiva.resources.about_support_direct_note
import com.arzhiva.resources.about_support_network
import com.arzhiva.resources.about_support_qr_description
import com.arzhiva.resources.about_support_standard
import com.arzhiva.resources.about_support_subtitle
import com.arzhiva.resources.about_support_title
import com.arzhiva.resources.about_support_warning
import com.arzhiva.resources.about_tagline
import com.arzhiva.resources.about_transfers_summary
import com.arzhiva.resources.about_transfers_title
import com.arzhiva.resources.about_version
import com.arzhiva.resources.about_website_subtitle
import com.arzhiva.resources.about_website_title
import com.arzhiva.resources.app_name
import com.arzhiva.resources.settings_share_debug_log
import com.arzhiva.resources.settings_share_debug_log_subtitle
import com.arzhiva.resources.usdt_bep20_qr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val WEBSITE_URL = "https://erfanhita.com"
private const val GITHUB_REPO_URL = "https://github.com/erfanhita/arzhiva"
private const val GITHUB_PROFILE_URL = "https://github.com/erfanhita"
private const val LICENSE_URL = "https://github.com/erfanhita/arzhiva/blob/main/LICENSE"

internal const val SUPPORT_USDT_BEP20_ADDRESS = "0x8035a4dEbC778803934A343FF27a2C702eb70BcA"

@Composable
fun AboutSection(state: SettingsUiState, viewModel: SettingsViewModel) {
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    AboutContent(
        state = state,
        updateState = updateState,
        onCheckForUpdates = viewModel::checkForUpdates,
        onShareDebugLog = viewModel::shareDebugLog,
        onMarkSupporter = { viewModel.update { it.copy(hasSupportedDevelopment = true) } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AboutContent(
    state: SettingsUiState,
    updateState: UpdateState,
    onCheckForUpdates: () -> Unit,
    onShareDebugLog: () -> Unit,
    onOpenExternalUrl: ((String) -> Unit)? = null,
    onMarkSupporter: () -> Unit = {}
) {
    val palette = LocalArzhivaPalette.current
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val openExternalUrl: (String) -> Unit = onOpenExternalUrl
        ?: { url -> runCatching { uriHandler.openUri(url) } }
    val capabilities = LocalPlatformCapabilities.current
    val storeSupportActions = LocalStoreSupportActions.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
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
    var showSupportDialog by remember { mutableStateOf(false) }
    var showStoreTipJarDialog by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }

    LaunchedEffect(updateState) {
        if (updateState is UpdateState.Available) {
            showUpdateDialog = true
        }
    }

    LaunchedEffect(copiedSummary) {
        if (copiedSummary) {
            delay(2_000)
            copiedSummary = false
        }
    }

    if (showSupportDialog) {
        SupportDevelopmentDialog(
            onDismiss = { showSupportDialog = false }
        )
    }

    if (showStoreTipJarDialog) {
        StoreTipJarDialog(
            storeSupportActions = storeSupportActions,
            isPersian = isRtl,
            onSupporterUnlocked = onMarkSupporter,
            onDismiss = { showStoreTipJarDialog = false }
        )
    }

    if (showUpdateDialog && updateState is UpdateState.Available) {
        val release = updateState.release
        UpdateDialog(
            release = release,
            currentVersion = appVersion,
            onOpenUrl = openExternalUrl,
            onDownload = {
                showUpdateDialog = false
                openExternalUrl(release.preferredOpenUrl)
            },
            onDismiss = { showUpdateDialog = false }
        )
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
                if (state.preferences.hasSupportedDevelopment) {
                    ArzhivaBadgeChip(
                        text = stringResource(Res.string.about_supporter_badge),
                        tone = ArzhivaTone.AMBER
                    )
                }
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

    val storeLabel = if (isRtl) storeSupportActions.storeNameFa else storeSupportActions.storeNameEn
    if (capabilities.isIranStoreBuild && storeSupportActions.supportsStoreIabTipJar) {
        SettingsSectionTitle(stringResource(Res.string.about_section_updates))
        SettingsGroup {
            add {
                SettingsClickRow(
                    title = stringResource(Res.string.about_store_check_update_title),
                    subtitle = stringResource(Res.string.about_store_check_update_subtitle, storeLabel),
                    icon = Icons.Filled.SystemUpdateAlt,
                    trailing = externalLinkIcon,
                    onClick = { storeSupportActions.checkStoreUpdate() }
                )
            }
        }
    } else if (!capabilities.isIranStoreBuild) {
        SettingsSectionTitle(stringResource(Res.string.about_section_updates))
        SettingsGroup {
            add {
                val updateSubtitle = when (updateState) {
                    UpdateState.Idle -> stringResource(Res.string.about_check_updates_idle)
                    UpdateState.Checking -> stringResource(Res.string.about_check_updates_checking)
                    is UpdateState.UpToDate -> stringResource(Res.string.about_no_update)
                    is UpdateState.Available -> stringResource(
                        Res.string.about_check_updates_available,
                        updateState.release.version
                    )

                    is UpdateState.Failed -> stringResource(
                        Res.string.about_check_updates_failed,
                        updateState.reason
                    )
                }
                SettingsClickRow(
                    title = stringResource(Res.string.about_check_updates_title),
                    subtitle = updateSubtitle,
                    titleColor = if (updateState is UpdateState.Failed) palette.statusDanger else null,
                    icon = if (updateState is UpdateState.Failed) Icons.Filled.Refresh else Icons.Filled.SystemUpdateAlt,
                    trailing = {
                        when (updateState) {
                            UpdateState.Checking -> {
                                CircularProgressIndicator(
                                    color = palette.accentPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            is UpdateState.UpToDate -> {
                                ArzhivaBadgeChip(
                                    text = stringResource(Res.string.about_check_updates_up_to_date_badge),
                                    tone = ArzhivaTone.SUCCESS
                                )
                            }

                            is UpdateState.Available -> {
                                ArzhivaBadgeChip(
                                    text = "v${updateState.release.version}",
                                    tone = ArzhivaTone.TEAL,
                                    forceLtrText = true
                                )
                            }

                            is UpdateState.Failed -> {
                                ArzhivaSecondaryButton(
                                    text = stringResource(Res.string.about_check_updates_retry),
                                    tone = ArzhivaTone.DANGER,
                                    onClick = onCheckForUpdates
                                )
                            }

                            UpdateState.Idle -> Unit
                        }
                    },
                    onClick = {
                        if (updateState is UpdateState.Available) {
                            showUpdateDialog = true
                        } else if (updateState !is UpdateState.Checking) {
                            onCheckForUpdates()
                        }
                    }
                )
            }
        }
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
                title = stringResource(Res.string.about_website_title),
                subtitle = stringResource(Res.string.about_website_subtitle),
                icon = Icons.Filled.Link,
                trailing = externalLinkIcon,
                onClick = { openExternalUrl(WEBSITE_URL) }
            )
        }
        if (!capabilities.isIranStoreBuild) {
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
        if (capabilities.isIranStoreBuild && storeSupportActions.supportsStoreIabTipJar) {
            add {
                SettingsClickRow(
                    title = stringResource(Res.string.about_tipjar_title),
                    subtitle = stringResource(Res.string.about_tipjar_subtitle, storeLabel),
                    icon = Icons.Filled.Favorite,
                    onClick = { showStoreTipJarDialog = true }
                )
            }
            add {
                SettingsClickRow(
                    title = stringResource(Res.string.about_store_rate_title),
                    subtitle = stringResource(Res.string.about_store_rate_subtitle, storeLabel),
                    icon = Icons.Filled.Star,
                    trailing = externalLinkIcon,
                    onClick = { storeSupportActions.openStoreComment() }
                )
            }
            add {
                SettingsClickRow(
                    title = stringResource(Res.string.about_store_other_apps_title),
                    subtitle = stringResource(Res.string.about_store_other_apps_subtitle, storeLabel),
                    icon = Icons.Filled.Layers,
                    trailing = externalLinkIcon,
                    onClick = { storeSupportActions.openDeveloperOtherApps() }
                )
            }
        } else if (!capabilities.isIranStoreBuild) {
            add {
                SettingsClickRow(
                    title = stringResource(Res.string.about_support_title),
                    subtitle = stringResource(Res.string.about_support_subtitle),
                    icon = Icons.Filled.Favorite,
                    onClick = { showSupportDialog = true }
                )
            }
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
        append(WEBSITE_URL)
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
                onClick = onShareDebugLog
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SupportDevelopmentDialog(
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val clipboard = LocalClipboardManager.current
    var copiedAddress by remember { mutableStateOf(false) }

    LaunchedEffect(copiedAddress) {
        if (copiedAddress) {
            delay(2_000)
            copiedAddress = false
        }
    }

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.about_support_dialog_title),
        maxWidth = 480.dp,
        actions = {
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.about_support_close),
                onClick = onDismiss
            )
        }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = stringResource(Res.string.about_support_dialog_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary,
                modifier = Modifier.fillMaxWidth()
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                ArzhivaBadgeChip(
                    text = stringResource(Res.string.about_support_asset),
                    tone = ArzhivaTone.TEAL,
                    forceLtrText = true
                )
                ArzhivaBadgeChip(
                    text = stringResource(Res.string.about_support_network),
                    tone = ArzhivaTone.AMBER,
                    forceLtrText = true
                )
                ArzhivaBadgeChip(
                    text = stringResource(Res.string.about_support_standard),
                    tone = ArzhivaTone.COBALT,
                    forceLtrText = true
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .widthIn(max = 220.dp)
                    .fillMaxWidth(0.7f)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .padding(12.dp)
            ) {
                Image(
                    painter = painterResource(Res.drawable.usdt_bep20_qr),
                    contentDescription = stringResource(Res.string.about_support_qr_description),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            ArzhivaGlassSurface(
                variant = ArzhivaGlassVariant.ELEVATED,
                shape = RoundedCornerShape(ArzhivaSpacing.RadiusControl),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.about_support_address_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkTertiary
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        SelectionContainer {
                            Text(
                                text = SUPPORT_USDT_BEP20_ADDRESS,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = palette.inkPrimary,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    ArzhivaPrimaryButton(
                        text = stringResource(
                            if (copiedAddress) Res.string.about_copied
                            else Res.string.about_support_copy_address
                        ),
                        icon = if (copiedAddress) Icons.Filled.Check else Icons.Filled.ContentCopy,
                        onClick = {
                            clipboard.setText(AnnotatedString(SUPPORT_USDT_BEP20_ADDRESS))
                            copiedAddress = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            ArzhivaGlassSurface(
                variant = ArzhivaGlassVariant.DANGER_TINTED,
                shape = RoundedCornerShape(ArzhivaSpacing.RadiusControl),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = palette.statusDanger,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(18.dp)
                    )
                    Text(
                        text = stringResource(Res.string.about_support_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.statusDanger,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Text(
                text = stringResource(Res.string.about_support_direct_note),
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
internal fun StoreTipJarDialog(
    storeSupportActions: StoreSupportActions,
    isPersian: Boolean,
    onSupporterUnlocked: () -> Unit,
    onDismiss: () -> Unit
) {
    SupportArzhivaDialog(
        storeSupportActions = storeSupportActions,
        isPersian = isPersian,
        hasSupported = false,
        onSupporterUnlocked = onSupporterUnlocked,
        onDismiss = onDismiss,
        startOnThanksIfSupported = false
    )
}
