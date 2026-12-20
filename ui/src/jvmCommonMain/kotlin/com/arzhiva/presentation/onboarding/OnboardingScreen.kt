package com.arzhiva.presentation.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.automirrored.rounded.ArrowBack
import com.arzhiva.presentation.designsystem.icons.filled.Key
import com.arzhiva.presentation.designsystem.icons.filled.Shield
import com.arzhiva.presentation.designsystem.icons.filled.VpnKey
import com.arzhiva.presentation.designsystem.icons.outlined.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.arzhiva.presentation.common.AppBackHandler
import com.arzhiva.presentation.common.UiText
import com.arzhiva.presentation.common.resolve
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.ArzhivaBadgeChip
import com.arzhiva.presentation.designsystem.ArzhivaBrandMark
import com.arzhiva.presentation.designsystem.ArzhivaGlassIconButton
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassSwitch
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaInlineBanner
import com.arzhiva.presentation.designsystem.ArzhivaMotion
import com.arzhiva.presentation.designsystem.ArzhivaPrimaryButton
import com.arzhiva.presentation.designsystem.ArzhivaProgressTrack
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.designsystem.arzhivaBackdropBlur
import com.arzhiva.presentation.pairing.ReceiveDevicePairingDialog
import com.arzhiva.presentation.platform.system.LocalPlatformCapabilities
import com.arzhiva.resources.Res
import com.arzhiva.resources.app_name
import com.arzhiva.resources.onboarding_step
import com.arzhiva.resources.onboarding_step_counter
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import com.arzhiva.resources.common_back
import com.arzhiva.resources.onb_check_input
import com.arzhiva.resources.onb_configure_proxy
import com.arzhiva.resources.onb_proxy_btn
import com.arzhiva.resources.onb_welcome_tagline

@Composable
fun OnboardingScreen(
    onOpenProxy: () -> Unit,
    onFinished: () -> Unit,
    onCancel: (() -> Unit)? = null,
    initialPairingCode: String? = null,
    onConsumePairingCode: () -> Unit = {},
    viewModel: OnboardingViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(state.step) {
        if (state.step == OnboardingStep.DONE) {
            onFinished()
        }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && viewModel.uiState.value.step == OnboardingStep.DONE) {
                onFinished()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    if (state.step == OnboardingStep.DONE) {
        return
    }

    var showPairDialog by rememberSaveable { mutableStateOf(false) }
    var deepLinkSyncCode by rememberSaveable { mutableStateOf<String?>(null) }

    val allowBackAction = state.canGoBack || (onCancel != null && !state.finishing && state.step != OnboardingStep.DONE)
    AppBackHandler(enabled = (allowBackAction || state.finishing) && !showPairDialog) {
        if (state.finishing || state.step == OnboardingStep.DONE) {
            return@AppBackHandler
        }
        if (state.canGoBack) {
            viewModel.goBack()
        } else {
            onCancel?.invoke()
        }
    }

    LaunchedEffect(initialPairingCode) {
        if (!initialPairingCode.isNullOrBlank()) {
            deepLinkSyncCode = initialPairingCode
            showPairDialog = true
            onConsumePairingCode()
        }
    }

    if (showPairDialog) {
        ReceiveDevicePairingDialog(
            initialSyncCode = deepLinkSyncCode,
            onImported = {
                showPairDialog = false
                deepLinkSyncCode = null
                viewModel.onDevicePaired()
            },
            onDismiss = {
                showPairDialog = false
                deepLinkSyncCode = null
            }
        )
    }

    val palette = LocalArzhivaPalette.current
    val safeAreaInsets = WindowInsets.statusBars
        .union(WindowInsets.navigationBars)
        .union(WindowInsets.displayCutout)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .arzhivaBackdropBlur(showPairDialog)
            .windowInsetsPadding(safeAreaInsets)
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        val isWide = maxWidth >= 860.dp
        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1080.dp)
                    .padding(horizontal = 32.dp, vertical = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(32.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArzhivaGateBrandPanel(
                    envCredentialsAvailable = state.envCredentialsAvailable,
                    onOpenProxy = onOpenProxy,
                    modifier = Modifier.weight(0.45f)
                )
                ArzhivaGlassSurface(
                    variant = ArzhivaGlassVariant.CHROME,
                    shape = RoundedCornerShape(ArzhivaSpacing.RadiusSheet),
                    shadowElevation = 20.dp,
                    accentBorder = true,
                    modifier = Modifier
                        .weight(0.55f)
                        .widthIn(max = MAX_ONBOARDING_WIDTH)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 26.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        StepHeader(
                            step = state.step,
                            canGoBack = allowBackAction,
                            onBack = {
                                if (state.canGoBack) viewModel.goBack() else onCancel?.invoke()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(14.dp))
                        OnboardingStepBody(
                            state = state,
                            viewModel = viewModel,
                            onOpenProxy = onOpenProxy,
                            onOpenPairDialog = { showPairDialog = true }
                        )
                        if (state.step == OnboardingStep.API_CREDENTIALS) {
                            Spacer(Modifier.height(14.dp))
                            OnboardingSupportLinksCard()
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = MAX_ONBOARDING_WIDTH)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ArzhivaBrandMark(size = 34.dp)
                        Text(
                            text = stringResource(Res.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.inkPrimary
                        )
                    }
                    ArzhivaSecondaryButton(
                        text = stringResource(Res.string.onb_proxy_btn),
                        icon = Icons.Filled.VpnKey,
                        onClick = onOpenProxy
                    )
                }

                StepHeader(
                    step = state.step,
                    canGoBack = allowBackAction,
                    onBack = {
                        if (state.canGoBack) viewModel.goBack() else onCancel?.invoke()
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                ArzhivaGlassSurface(
                    variant = ArzhivaGlassVariant.FROSTED,
                    shape = RoundedCornerShape(ArzhivaSpacing.RadiusSheet),
                    shadowElevation = 14.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp)) {
                        OnboardingStepBody(
                            state = state,
                            viewModel = viewModel,
                            onOpenProxy = onOpenProxy,
                            onOpenPairDialog = { showPairDialog = true }
                        )
                    }
                }
                if (state.step == OnboardingStep.API_CREDENTIALS) {
                    OnboardingSupportLinksCard()
                }
            }
        }
    }
}

@Composable
private fun ArzhivaGateBrandPanel(
    envCredentialsAvailable: Boolean,
    onOpenProxy: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ArzhivaBrandMark(size = 56.dp)
        Text(
            text = stringResource(Res.string.app_name),
            style = MaterialTheme.typography.displaySmall,
            color = palette.inkPrimary
        )
        Text(
            text = stringResource(Res.string.onb_welcome_tagline),
            style = MaterialTheme.typography.bodyLarge,
            color = palette.inkSecondary
        )
        ArzhivaBadgeChip(
            text = if (envCredentialsAvailable) "Local Keys Loaded" else "Zero-Knowledge Vault",
            tone = ArzhivaTone.TEAL,
            icon = Icons.Outlined.VerifiedUser
        )
        ArzhivaGlassSurface(
            variant = ArzhivaGlassVariant.FROSTED,
            shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GateSpecLine("Your Own API Keys", "Direct MTProto channel without shared limits")
                GateSpecLine("Client-Side Sealed", "Optional AES-256-GCM encryption & Key Backup")
                GateSpecLine("Phone + PC Pairing", "Transfer API session securely via QR or LAN")
            }
        }
        ArzhivaSecondaryButton(
            text = stringResource(Res.string.onb_configure_proxy),
            icon = Icons.Filled.VpnKey,
            onClick = onOpenProxy
        )
    }
}

@Composable
private fun GateSpecLine(title: String, detail: String) {
    val palette = LocalArzhivaPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = palette.accentPrimary)
        Spacer(Modifier.width(8.dp))
        Text(detail, style = MaterialTheme.typography.labelSmall, color = palette.inkSecondary)
    }
}

@Composable
private fun OnboardingStepBody(
    state: OnboardingUiState,
    viewModel: OnboardingViewModel,
    onOpenProxy: () -> Unit,
    onOpenPairDialog: () -> Unit
) {
    AnimatedContent(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
        targetState = state.step,
        transitionSpec = {
            val forward = targetState.ordinal >= initialState.ordinal
            val spec = tween<IntOffset>(durationMillis = STEP_SLIDE_MS, easing = ArzhivaMotion.FastOutEase)
            slideInHorizontally(spec) { width -> if (forward) width else -width }.togetherWith(
                slideOutHorizontally(spec) { width -> if (forward) -width else width }
            ).using(SizeTransform(clip = true) { _, _ -> snap() })
        },
        label = stringResource(Res.string.onboarding_step)
    ) { step ->
        when (step) {
            OnboardingStep.WELCOME -> WelcomeStep(
                envCredentialsAvailable = state.envCredentialsAvailable,
                onContinue = viewModel::start,
                onOpenPairDialog = onOpenPairDialog
            )
            OnboardingStep.API_CREDENTIALS -> CredentialsStep(
                envCredentialsAvailable = state.envCredentialsAvailable,
                working = state.working,
                error = state.error,
                onSubmit = viewModel::submitCredentials,
                onOpenPairDialog = onOpenPairDialog
            )
            OnboardingStep.EMAIL_ADDRESS -> EmailAddressStep(
                working = state.working,
                error = state.error,
                onSubmit = viewModel::submitEmailAddress
            )
            OnboardingStep.EMAIL_CODE -> EmailCodeStep(
                working = state.working,
                error = state.error,
                emailPattern = state.codePhoneNumber,
                codeLength = state.codeLength,
                onSubmit = viewModel::submitEmailCode
            )
            OnboardingStep.PHONE -> if (state.qrMode) {
                QrStep(
                    working = state.working,
                    error = state.error,
                    link = state.qrLink,
                    onRefreshIfNeeded = viewModel::refreshQrLoginIfNeeded,
                    onOpenProxy = onOpenProxy,
                    onCancel = viewModel::cancelQrLogin
                )
            } else {
                PhoneStep(
                    countries = state.countries,
                    selectedCountry = state.selectedCountry,
                    countryLoadState = state.countryLoadState,
                    onLoadCountries = viewModel::loadCountries,
                    onSelectCountry = viewModel::selectCountry,
                    onUseQrCode = viewModel::startQrLogin,
                    onOpenProxy = onOpenProxy,
                    working = state.working,
                    error = state.error,
                    registrationRequired = state.registrationRequired,
                    onSubmit = viewModel::submitPhone
                )
            }
            OnboardingStep.CODE -> CodeStep(
                working = state.working,
                error = state.error,
                phoneNumber = state.codePhoneNumber,
                channel = state.codeChannel,
                codeLength = state.codeLength,
                onSubmit = viewModel::submitCode,
                onResend = viewModel::resendCode
            )
            OnboardingStep.PASSWORD -> PasswordStep(
                working = state.working,
                error = state.error,
                hint = state.passwordHint,
                onSubmit = viewModel::submitPassword
            )
            OnboardingStep.PERMISSIONS -> PermissionsStep(
                working = state.working,
                onResolved = viewModel::onPermissionsResolved
            )
            OnboardingStep.CHANNEL_SELECT -> ChannelSelectStep(
                channels = state.channels,
                selectedChatId = state.selectedChatId,
                justCreated = state.channelCreated,
                needsDriveCreation = state.needsDriveCreation,
                working = state.working,
                error = state.error,
                onSelect = viewModel::selectChannel,
                onCreateDrive = viewModel::createFirstDrive,
                onRetry = viewModel::retryDriveSetup,
                onContinue = viewModel::confirmChannel
            )
            OnboardingStep.BACKUP_SETUP -> BackupSetupStep(
                state = state,
                onDcim = viewModel::setBackupDcim,
                onPictures = viewModel::setBackupPictures,
                onMovies = viewModel::setBackupMovies,
                onAutoBackup = viewModel::setAutoBackup,
                onWifiOnly = viewModel::setWifiOnly,
                onFinish = viewModel::finishSetup,
                finishing = state.finishing
            )
            OnboardingStep.DONE -> Unit
        }
    }
}

@Composable
internal fun StepHeader(
    step: OnboardingStep,
    canGoBack: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    val capabilities = LocalPlatformCapabilities.current
    val counted = OnboardingStep.counted(
        includePermissions = capabilities.requiresPermissions,
        includeBackup = capabilities.supportsAutoBackup,
        includePassword = step == OnboardingStep.PASSWORD
    )
    val stepNumber = step.displayNumber(counted)
    val totalSteps = counted.size
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (canGoBack) {
                ArzhivaGlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(Res.string.common_back),
                    onClick = onBack,
                    modifier = Modifier.size(34.dp)
                )
            }
            ArzhivaBadgeChip(
                text = stringResource(Res.string.onboarding_step_counter, stepNumber, totalSteps),
                tone = ArzhivaTone.TEAL
            )
        }
        Spacer(Modifier.height(10.dp))
        ArzhivaProgressTrack(
            progress = stepNumber.toFloat() / totalSteps,
            height = 4.dp,
            color = palette.accentPrimary,
            trackColor = palette.surfaceOverlay
        )
    }
}

@Composable
internal fun OnboardingPage(
    icon: ImageVector,
    title: String,
    description: String,
    compact: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalArzhivaPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 44.dp else 48.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(palette.accentSubtle)
                    .border(1.dp, palette.accentPrimary.copy(alpha = 0.42f), RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(if (compact) 22.dp else 24.dp),
                    tint = palette.accentPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary)
                Spacer(Modifier.height(2.dp))
                Text(text = description, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
            }
        }
        Spacer(Modifier.height(if (compact) 14.dp else 18.dp))
        content()
    }
}

@Composable
internal fun OnboardingToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val palette = LocalArzhivaPalette.current
    ArzhivaGlassSurface(
        variant = if (checked) ArzhivaGlassVariant.TINTED else ArzhivaGlassVariant.ELEVATED,
        accentBorder = checked,
        onClick = { onChange(!checked) },
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            ArzhivaGlassSwitch(checked = checked, onCheckedChange = onChange)
        }
    }
}

@Composable
internal fun ErrorAndAction(
    working: Boolean,
    error: UiText?,
    actionLabel: String,
    enabled: Boolean,
    onAction: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        error?.let {
            Spacer(Modifier.height(14.dp))
            ArzhivaInlineBanner(
                title = stringResource(Res.string.onb_check_input),
                subtitle = it.resolve(),
                icon = Icons.Filled.Shield,
                tone = ArzhivaTone.DANGER
            )
        }
        Spacer(Modifier.height(20.dp))
        ArzhivaPrimaryButton(
            text = actionLabel,
            onClick = onAction,
            enabled = enabled && !working,
            loading = working,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
