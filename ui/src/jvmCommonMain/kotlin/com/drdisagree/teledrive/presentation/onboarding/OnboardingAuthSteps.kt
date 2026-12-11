package com.drdisagree.teledrive.presentation.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import com.drdisagree.teledrive.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.drdisagree.teledrive.presentation.designsystem.icons.automirrored.filled.KeyboardArrowRight
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.ArrowDropDown
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.ContentPaste
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Email
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Lock
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.PhoneAndroid
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.QrCode2
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Shield
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.Sms
import com.drdisagree.teledrive.presentation.designsystem.icons.filled.VpnKey
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.drdisagree.teledrive.core.telegram.CodeDeliveryChannel
import com.drdisagree.teledrive.domain.model.Country
import com.drdisagree.teledrive.presentation.common.UiText
import com.drdisagree.teledrive.presentation.common.resolve
import com.drdisagree.teledrive.presentation.components.qr.QrCode
import com.drdisagree.teledrive.presentation.components.pointer.dpadExit
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassDialog
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassSurface
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassTextField
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaGlassVariant
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaInlineBanner
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSearchPill
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSecondaryButton
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaSpacing
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaTone
import com.drdisagree.teledrive.presentation.platform.system.LocalPlatformCapabilities
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.onboarding_choose_country
import com.drdisagree.teledrive.resources.onboarding_code
import com.drdisagree.teledrive.resources.onboarding_code_sent
import com.drdisagree.teledrive.resources.onboarding_code_via_call
import com.drdisagree.teledrive.resources.onboarding_code_via_email
import com.drdisagree.teledrive.resources.onboarding_code_via_flash_call
import com.drdisagree.teledrive.resources.onboarding_code_via_fragment
import com.drdisagree.teledrive.resources.onboarding_code_via_missed_call
import com.drdisagree.teledrive.resources.onboarding_code_via_sms
import com.drdisagree.teledrive.resources.onboarding_code_via_sms_phrase
import com.drdisagree.teledrive.resources.onboarding_code_via_sms_word
import com.drdisagree.teledrive.resources.onboarding_code_via_telegram
import com.drdisagree.teledrive.resources.onboarding_country
import com.drdisagree.teledrive.resources.onboarding_email_code_title
import com.drdisagree.teledrive.resources.onboarding_email_continue
import com.drdisagree.teledrive.resources.onboarding_email_description
import com.drdisagree.teledrive.resources.onboarding_email_label
import com.drdisagree.teledrive.resources.onboarding_email_title
import com.drdisagree.teledrive.resources.onboarding_enter_code
import com.drdisagree.teledrive.resources.onboarding_enter_password
import com.drdisagree.teledrive.resources.onboarding_include_country_code_like
import com.drdisagree.teledrive.resources.onboarding_no_country_match
import com.drdisagree.teledrive.resources.onboarding_number
import com.drdisagree.teledrive.resources.onboarding_password
import com.drdisagree.teledrive.resources.onboarding_phone_number
import com.drdisagree.teledrive.resources.onboarding_phone_number_telegram_account
import com.drdisagree.teledrive.resources.onboarding_qr_code_description
import com.drdisagree.teledrive.resources.onboarding_qr_description
import com.drdisagree.teledrive.resources.onboarding_qr_sign_in
import com.drdisagree.teledrive.resources.onboarding_qr_step_1
import com.drdisagree.teledrive.resources.onboarding_qr_step_2
import com.drdisagree.teledrive.resources.onboarding_qr_step_3
import com.drdisagree.teledrive.resources.onboarding_qr_title
import com.drdisagree.teledrive.resources.onboarding_qr_use_phone
import com.drdisagree.teledrive.resources.onboarding_qr_waiting
import com.drdisagree.teledrive.resources.onboarding_resend_code
import com.drdisagree.teledrive.resources.onboarding_search_country
import com.drdisagree.teledrive.resources.onboarding_send_code
import com.drdisagree.teledrive.resources.onboarding_set_up_proxy
import com.drdisagree.teledrive.resources.onboarding_sign
import com.drdisagree.teledrive.resources.onboarding_telegram_blocked
import com.drdisagree.teledrive.resources.onboarding_two_step_verification
import com.drdisagree.teledrive.resources.onboarding_verify
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun QrStep(
    working: Boolean,
    error: UiText?,
    link: String?,
    onRefreshIfNeeded: () -> Unit,
    onOpenProxy: () -> Unit,
    onCancel: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val isDesktop = LocalPlatformCapabilities.current.usesPointerSelection

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshIfNeeded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        onRefreshIfNeeded()
    }

    OnboardingPage(
        icon = Icons.Filled.QrCode2,
        title = stringResource(Res.string.onboarding_qr_title),
        description = if (isDesktop) {
            stringResource(Res.string.onboarding_qr_description)
        } else {
            "Scan this code with Telegram on another phone or tablet. Telegram requires scanning via its built-in scanner."
        },
        compact = true
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(204.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White)
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                if (link == null) {
                    CircularProgressIndicator(color = palette.accentPrimary)
                } else {
                    QrCode(
                        content = link,
                        contentDescription = stringResource(Res.string.onboarding_qr_code_description),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        StepMiniRow("1", stringResource(Res.string.onboarding_qr_step_1))
        Spacer(Modifier.height(5.dp))
        StepMiniRow("2", stringResource(Res.string.onboarding_qr_step_2))
        Spacer(Modifier.height(5.dp))
        StepMiniRow("3", stringResource(Res.string.onboarding_qr_step_3))

        Spacer(Modifier.height(12.dp))
        if (error != null) {
            ArzhivaInlineBanner(
                title = "Connection error",
                subtitle = error.resolve(),
                icon = Icons.Filled.Shield,
                tone = ArzhivaTone.DANGER,
                actionLabel = "Retry",
                onAction = onRefreshIfNeeded
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = palette.accentPrimary)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(Res.string.onboarding_qr_waiting), color = palette.inkSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }

        Spacer(Modifier.height(12.dp))
        ArzhivaSecondaryButton(
            text = stringResource(Res.string.onboarding_qr_use_phone),
            icon = Icons.Filled.PhoneAndroid,
            enabled = !working,
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth()
        )
        TextButton(
            onClick = onOpenProxy,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Icon(Icons.Filled.VpnKey, contentDescription = null, modifier = Modifier.size(15.dp), tint = palette.inkSecondary)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(Res.string.onboarding_set_up_proxy), color = palette.inkSecondary)
        }
    }
}

@Composable
internal fun PhoneStep(
    working: Boolean,
    error: UiText?,
    registrationRequired: Boolean,
    countries: List<Country>,
    selectedCountry: Country?,
    countryLoadState: CountryLoadState,
    onLoadCountries: () -> Unit,
    onSelectCountry: (Country) -> Unit,
    onUseQrCode: () -> Unit,
    onOpenProxy: () -> Unit,
    onSubmit: (String) -> Unit
) {
    val palette = LocalArzhivaPalette.current
    var national by rememberSaveable { mutableStateOf("") }
    var picking by rememberSaveable { mutableStateOf(false) }
    var typedBeforeCountries by rememberSaveable { mutableStateOf(false) }
    val manual = countryLoadState == CountryLoadState.FAILED || typedBeforeCountries
    val callingCode = if (manual) "" else selectedCountry?.callingCode.orEmpty()

    LaunchedEffect(Unit) { onLoadCountries() }

    OnboardingPage(
        icon = Icons.Filled.PhoneAndroid,
        title = stringResource(Res.string.onboarding_number),
        description = stringResource(Res.string.onboarding_phone_number_telegram_account)
    ) {
        if (!manual) {
            ArzhivaGlassSurface(
                variant = ArzhivaGlassVariant.ELEVATED,
                shape = RoundedCornerShape(ArzhivaSpacing.RadiusControl),
                onClick = if (!working && countries.isNotEmpty()) ({ picking = true }) else null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = ArzhivaSpacing.TouchMin)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(Res.string.onboarding_country), style = MaterialTheme.typography.labelSmall, color = palette.inkTertiary)
                        Text(
                            text = selectedCountry?.let { "${it.flag} ${it.name} (+${it.callingCode})" } ?: "Loading countries…",
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.inkPrimary
                        )
                    }
                    if (countryLoadState == CountryLoadState.LOADING) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = palette.accentPrimary)
                    } else {
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = palette.inkSecondary)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        ArzhivaGlassTextField(
            value = national,
            onValueChange = { entry ->
                if (countryLoadState == CountryLoadState.LOADING) typedBeforeCountries = true
                national = entry.filter { it.isDigit() }
            },
            placeholder = if (manual) "+1 555 123 4567" else "Mobile number",
            label = if (callingCode.isNotEmpty()) "${stringResource(Res.string.onboarding_phone_number)} (+$callingCode)"
            else stringResource(Res.string.onboarding_phone_number),
            supportingText = if (manual) stringResource(Res.string.onboarding_include_country_code_like) else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            forceLtrInput = true,
            modifier = Modifier.dpadExit()
        )

        ErrorAndAction(
            working = working,
            error = error,
            actionLabel = stringResource(Res.string.onboarding_send_code),
            enabled = national.isNotBlank() && !registrationRequired,
            onAction = { onSubmit("+$callingCode$national") }
        )

        val isDesktop = LocalPlatformCapabilities.current.usesPointerSelection
        Spacer(Modifier.height(8.dp))
        ArzhivaSecondaryButton(
            text = if (isDesktop) {
                stringResource(Res.string.onboarding_qr_sign_in)
            } else {
                "Sign in with QR code (another device)"
            },
            icon = Icons.Filled.QrCode2,
            enabled = !working,
            onClick = onUseQrCode,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))
        ArzhivaGlassSurface(
            variant = ArzhivaGlassVariant.ELEVATED,
            onClick = onOpenProxy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(palette.vaultAmberSubtle),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.VpnKey, contentDescription = null, tint = palette.vaultAmber, modifier = Modifier.size(18.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(Res.string.onboarding_telegram_blocked), style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
                    Text(stringResource(Res.string.onboarding_set_up_proxy), style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.inkSecondary)
            }
        }
    }

    if (picking) {
        CountryPickerSheet(
            countries = countries,
            onDismiss = { picking = false },
            onSelect = { country ->
                onSelectCountry(country)
                picking = false
            }
        )
    }
}

@Composable
private fun CountryPickerSheet(
    countries: List<Country>,
    onDismiss: () -> Unit,
    onSelect: (Country) -> Unit
) {
    val palette = LocalArzhivaPalette.current
    var query by rememberSaveable { mutableStateOf("") }
    val matches = remember(countries, query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) countries
        else countries.filter { country ->
            country.name.contains(trimmed, ignoreCase = true) ||
                country.callingCode.contains(trimmed) ||
                country.isoCode.equals(trimmed, ignoreCase = true)
        }
    }

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.onboarding_choose_country),
        maxWidth = 440.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 380.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ArzhivaSearchPill(
                query = query,
                onQueryChange = { query = it },
                placeholder = stringResource(Res.string.onboarding_search_country)
            )
            if (matches.isEmpty()) {
                Text(
                    stringResource(Res.string.onboarding_no_country_match),
                    color = palette.inkSecondary,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                ) {
                    items(matches, key = { "${it.isoCode}_${it.callingCode}" }) { country ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.Button) { onSelect(country) }
                                .padding(horizontal = 10.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = country.flag, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                country.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "+${country.callingCode}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = palette.inkSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun EmailAddressStep(working: Boolean, error: UiText?, onSubmit: (String) -> Unit) {
    var email by rememberSaveable { mutableStateOf("") }
    OnboardingPage(Icons.Filled.Email, stringResource(Res.string.onboarding_email_title), stringResource(Res.string.onboarding_email_description)) {
        ArzhivaGlassTextField(
            value = email,
            onValueChange = { email = it },
            placeholder = "name@example.com",
            label = stringResource(Res.string.onboarding_email_label),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            forceLtrInput = true
        )
        ErrorAndAction(working, error, stringResource(Res.string.onboarding_email_continue), email.isNotBlank()) { onSubmit(email) }
    }
}

@Composable
internal fun EmailCodeStep(working: Boolean, error: UiText?, emailPattern: String, codeLength: Int?, onSubmit: (String) -> Unit) {
    val palette = LocalArzhivaPalette.current
    val clipboard = LocalClipboardManager.current
    var code by rememberSaveable { mutableStateOf("") }
    var lastAutoSubmitted by rememberSaveable { mutableStateOf<String?>(null) }

    val tryAutoFillFromClipboard: () -> Unit = {
        val raw = clipboard.getText()?.text.orEmpty()
        val extracted = extractVerificationCode(raw, codeLength)
        if (extracted != null && extracted != lastAutoSubmitted && code.isEmpty()) {
            code = extracted
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, codeLength) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) tryAutoFillFromClipboard()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(code, codeLength, working) {
        val targetLen = codeLength ?: return@LaunchedEffect
        if (code.length == targetLen && !working && code != lastAutoSubmitted) {
            lastAutoSubmitted = code
            onSubmit(code)
        }
    }

    OnboardingPage(Icons.Filled.Email, stringResource(Res.string.onboarding_email_code_title), codeDeliveryText(CodeDeliveryChannel.EMAIL, emailPattern)) {
        ArzhivaGlassTextField(
            value = code,
            onValueChange = { input ->
                val filtered = input.filter(Char::isDigit).let { if (codeLength != null) it.take(codeLength) else it }
                code = filtered
            },
            placeholder = "Verification code",
            label = stringResource(Res.string.onboarding_code),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            forceLtrInput = true,
            modifier = Modifier.semantics { contentType = ContentType.SmsOtpCode },
            trailing = {
                IconButton(
                    enabled = !working,
                    onClick = {
                        val extracted = extractVerificationCode(clipboard.getText()?.text.orEmpty(), codeLength)
                        if (extracted != null) code = extracted
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Filled.ContentPaste, contentDescription = "Paste code", tint = palette.accentPrimary, modifier = Modifier.size(16.dp))
                }
            }
        )
        ErrorAndAction(working, error, stringResource(Res.string.onboarding_verify), code.isNotBlank()) {
            lastAutoSubmitted = code
            onSubmit(code)
        }
    }
}

@Composable
internal fun CodeStep(
    working: Boolean,
    error: UiText?,
    phoneNumber: String,
    channel: CodeDeliveryChannel,
    codeLength: Int?,
    onSubmit: (String) -> Unit,
    onResend: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val clipboard = LocalClipboardManager.current
    var code by rememberSaveable { mutableStateOf("") }
    var lastAutoSubmitted by rememberSaveable { mutableStateOf<String?>(null) }

    val tryAutoFillFromClipboard: () -> Unit = {
        val raw = clipboard.getText()?.text.orEmpty()
        val extracted = extractVerificationCode(raw, codeLength)
        if (extracted != null && extracted != lastAutoSubmitted && code.isEmpty()) {
            code = extracted
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, codeLength) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) tryAutoFillFromClipboard()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(code, codeLength, working) {
        val targetLen = codeLength ?: 5
        if (code.length == targetLen && !working && code != lastAutoSubmitted) {
            lastAutoSubmitted = code
            onSubmit(code)
        }
    }

    OnboardingPage(Icons.Filled.Sms, stringResource(Res.string.onboarding_enter_code), codeDeliveryText(channel, phoneNumber)) {
        ArzhivaGlassTextField(
            value = code,
            onValueChange = { input ->
                val filtered = input.filter(Char::isDigit).let { if (codeLength != null) it.take(codeLength) else it }
                code = filtered
            },
            placeholder = "12345",
            label = stringResource(Res.string.onboarding_code),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            forceLtrInput = true,
            modifier = Modifier.semantics { contentType = ContentType.SmsOtpCode },
            trailing = {
                IconButton(
                    enabled = !working,
                    onClick = {
                        val extracted = extractVerificationCode(clipboard.getText()?.text.orEmpty(), codeLength)
                        if (extracted != null) code = extracted
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Filled.ContentPaste, contentDescription = "Paste code", tint = palette.accentPrimary, modifier = Modifier.size(16.dp))
                }
            }
        )
        ErrorAndAction(working, error, stringResource(Res.string.onboarding_verify), code.isNotBlank()) {
            lastAutoSubmitted = code
            onSubmit(code)
        }
        TextButton(onClick = onResend, enabled = !working, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(stringResource(Res.string.onboarding_resend_code), color = palette.accentPrimary)
        }
    }
}

internal fun extractVerificationCode(raw: String, expectedLength: Int?): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val len = expectedLength ?: 5
    if (trimmed.length == len && trimmed.all(Char::isDigit)) return trimmed
    val contextual = Regex("(?:code|کد|login)[:\\s-]*?(\\d{$len})", RegexOption.IGNORE_CASE)
        .find(trimmed)?.groupValues?.getOrNull(1)
    if (contextual != null) return contextual
    val standalone = Regex("\\b(\\d{$len})\\b").find(trimmed)?.groupValues?.getOrNull(1)
    return standalone
}

@Composable
internal fun PasswordStep(working: Boolean, error: UiText?, hint: String?, onSubmit: (String) -> Unit) {
    var password by rememberSaveable { mutableStateOf("") }
    OnboardingPage(
        Icons.Filled.Lock,
        stringResource(Res.string.onboarding_two_step_verification),
        hint?.let { "Enter your Telegram password. Hint: $it" } ?: stringResource(Res.string.onboarding_enter_password)
    ) {
        ArzhivaGlassTextField(
            value = password,
            onValueChange = { password = it },
            placeholder = "Cloud password",
            label = stringResource(Res.string.onboarding_password),
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            forceLtrInput = true
        )
        ErrorAndAction(working, error, stringResource(Res.string.onboarding_sign), password.isNotEmpty()) { onSubmit(password) }
    }
}

@Composable
private fun codeDeliveryText(channel: CodeDeliveryChannel, target: String): String = when (channel) {
    CodeDeliveryChannel.TELEGRAM_APP -> stringResource(Res.string.onboarding_code_via_telegram)
    CodeDeliveryChannel.SMS -> stringResource(Res.string.onboarding_code_via_sms, target)
    CodeDeliveryChannel.SMS_WORD -> stringResource(Res.string.onboarding_code_via_sms_word, target)
    CodeDeliveryChannel.SMS_PHRASE -> stringResource(Res.string.onboarding_code_via_sms_phrase, target)
    CodeDeliveryChannel.CALL -> stringResource(Res.string.onboarding_code_via_call, target)
    CodeDeliveryChannel.FLASH_CALL -> stringResource(Res.string.onboarding_code_via_flash_call, target)
    CodeDeliveryChannel.MISSED_CALL -> stringResource(Res.string.onboarding_code_via_missed_call, target)
    CodeDeliveryChannel.FRAGMENT -> stringResource(Res.string.onboarding_code_via_fragment, target)
    CodeDeliveryChannel.FIREBASE -> stringResource(Res.string.onboarding_code_via_sms, target)
    CodeDeliveryChannel.EMAIL -> stringResource(Res.string.onboarding_code_via_email, target)
    CodeDeliveryChannel.OTHER -> stringResource(Res.string.onboarding_code_sent)
}

internal const val STEP_SLIDE_MS = 380
internal val MAX_ONBOARDING_WIDTH = 490.dp
