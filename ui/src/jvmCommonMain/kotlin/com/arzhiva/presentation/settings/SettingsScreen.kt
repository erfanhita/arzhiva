package com.arzhiva.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.KeyboardArrowRight
import com.arzhiva.presentation.designsystem.icons.filled.Devices
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.presentation.pairing.ShareDevicePairingDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arzhiva.core.telegram.TelegramConnectionState
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.ArzhivaAmbientCanvas
import com.arzhiva.presentation.designsystem.ArzhivaBadgeChip
import com.arzhiva.presentation.designsystem.ArzhivaBrandMark
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaResponsiveContainer
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.designsystem.ArzhivaStatusPill
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.designsystem.ArzhivaTopBar
import com.arzhiva.presentation.navigation.LocalBottomBarInset
import com.arzhiva.presentation.platform.system.LocalPlatformCapabilities
import com.arzhiva.resources.Res
import com.arzhiva.resources.app_name
import com.arzhiva.resources.common_back
import com.arzhiva.resources.nav_sync_phone_pc
import com.arzhiva.resources.settings
import com.arzhiva.resources.settings_badge_active_vault
import com.arzhiva.resources.settings_badge_e2ee
import com.arzhiva.resources.settings_badge_local_mode
import com.arzhiva.resources.settings_identity_clouds_connected
import com.arzhiva.resources.settings_identity_local_subtitle
import com.arzhiva.resources.settings_state_connected
import com.arzhiva.resources.settings_state_connecting
import com.arzhiva.resources.settings_state_ready
import com.arzhiva.resources.settings_state_syncing
import com.arzhiva.resources.settings_state_waiting_network
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import com.arzhiva.resources.set_subtitle

@Composable
fun SettingsScreen(
    onBack: (() -> Unit)?,
    onOpenSection: (SettingsSectionType) -> Unit,
    onConnectTelegram: () -> Unit = {},
    viewModel: SettingsViewModel = koinViewModel()
) {
    val palette = LocalArzhivaPalette.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()
    var showPairDialog by remember { mutableStateOf(false) }

    if (showPairDialog) {
        ShareDevicePairingDialog(
            onDismiss = { showPairDialog = false },
            onOpenSignIn = onConnectTelegram
        )
    }
    val capabilities = LocalPlatformCapabilities.current
    val hiddenSections = buildSet {
        if (!capabilities.supportsAutoBackup) add(SettingsSectionType.BACKUP)
        if (!capabilities.requiresPermissions) add(SettingsSectionType.PERMISSIONS)
    }
    val visibleSections = SettingsSectionType.entries.filterNot { it in hiddenSections }
    val safeBottom = WindowInsets.navigationBars.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
    )

    ArzhivaAmbientCanvas(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            ArzhivaTopBar(
                title = stringResource(Res.string.settings),
                subtitle = stringResource(Res.string.set_subtitle),
                onBack = onBack,
                backContentDescription = stringResource(Res.string.common_back)
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .windowInsetsPadding(safeBottom)
            ) {
                ArzhivaResponsiveContainer(
                    maxWidth = ArzhivaSpacing.MaxContentWidth,
                    modifier = Modifier.fillMaxSize()
                ) { isWide ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(
                                top = 16.dp,
                                bottom = 24.dp + LocalBottomBarInset.current
                            ),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        SettingsIdentityCard(
                            state = state,
                            onOpenSyncDevices = { showPairDialog = true },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )

                        if (isWide) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                visibleSections.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        pair.forEach { section ->
                                            SectionGridCard(
                                                section = section,
                                                onClick = { onOpenSection(section) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (pair.size == 1) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        } else {
                            SettingsGroup {
                                visibleSections.forEach { section ->
                                    add {
                                        SectionRow(
                                            section = section,
                                            onClick = { onOpenSection(section) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsIdentityCard(
    state: SettingsUiState,
    onOpenSyncDevices: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    val isTelegramSignedIn = state.preferences.onboardingComplete
    val displayName = state.user?.takeIf { isTelegramSignedIn }?.let { user ->
        listOf(user.firstName, user.lastName)
            .filter(String::isNotBlank)
            .joinToString(" ")
            .ifBlank { null }
    } ?: stringResource(Res.string.app_name)
    val subtitleText = when {
        isTelegramSignedIn && !state.user?.phoneNumber.isNullOrBlank() ->
            "\u2066+${state.user.phoneNumber}\u2069"
        state.connectedCloudCount > 0 ->
            stringResource(Res.string.settings_identity_clouds_connected, state.connectedCloudCount)
        else ->
            stringResource(Res.string.settings_identity_local_subtitle)
    }
    val connectionLabel = if (!isTelegramSignedIn) {
        stringResource(Res.string.settings_state_ready)
    } else {
        when (state.connection) {
            TelegramConnectionState.READY -> stringResource(Res.string.settings_state_connected)
            TelegramConnectionState.UPDATING -> stringResource(Res.string.settings_state_syncing)
            TelegramConnectionState.CONNECTING -> stringResource(Res.string.settings_state_connecting)
            TelegramConnectionState.WAITING_FOR_NETWORK -> stringResource(Res.string.settings_state_waiting_network)
        }
    }
    val connectionDot = if (!isTelegramSignedIn) {
        palette.statusSuccess
    } else {
        when (state.connection) {
            TelegramConnectionState.READY -> palette.statusSuccess
            TelegramConnectionState.UPDATING -> palette.telemetryCobalt
            TelegramConnectionState.CONNECTING -> palette.vaultAmber
            TelegramConnectionState.WAITING_FOR_NETWORK -> palette.statusDanger
        }
    }

    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.FROSTED,
        shape = RoundedCornerShape(ArzhivaSpacing.RadiusSheet),
        accentBorder = true,
        shadowElevation = 12.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ArzhivaBrandMark(size = 46.dp)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.preferences.encryptFiles) {
                    ArzhivaBadgeChip(
                        text = stringResource(Res.string.settings_badge_e2ee),
                        tone = ArzhivaTone.TEAL
                    )
                } else if (!isTelegramSignedIn && state.connectedCloudCount == 0) {
                    ArzhivaBadgeChip(
                        text = stringResource(Res.string.settings_badge_local_mode),
                        tone = ArzhivaTone.COBALT
                    )
                }
                ArzhivaStatusPill(
                    text = connectionLabel,
                    dotColor = connectionDot
                )
            }
            ArzhivaSecondaryButton(
                text = stringResource(Res.string.nav_sync_phone_pc),
                icon = Icons.Filled.Devices,
                onClick = onOpenSyncDevices,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SectionGridCard(
    section: SettingsSectionType,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    val shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard)
    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.ELEVATED,
        shape = shape,
        onClick = onClick,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionIconBadge(section)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(section.titleRes),
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(section.subtitleRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.inkTertiary
            )
        }
    }
}

@Composable
private fun SectionRow(section: SettingsSectionType, onClick: () -> Unit) {
    val palette = LocalArzhivaPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SectionIconBadge(section)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = stringResource(section.titleRes),
                style = MaterialTheme.typography.bodyLarge,
                color = palette.inkPrimary
            )
            Text(
                text = stringResource(section.subtitleRes),
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.inkTertiary
        )
    }
}

@Composable
private fun SectionIconBadge(section: SettingsSectionType) {
    val palette = LocalArzhivaPalette.current
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(shape)
            .background(palette.accentSubtle)
            .border(1.dp, palette.accentPrimary.copy(alpha = 0.28f), shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = section.icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = palette.accentPrimary
        )
    }
}
