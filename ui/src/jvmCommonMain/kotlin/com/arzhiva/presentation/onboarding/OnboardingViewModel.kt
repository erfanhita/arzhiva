package com.arzhiva.presentation.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arzhiva.core.common.AppError
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.telegram.CodeDeliveryChannel
import com.arzhiva.core.telegram.TelegramAuthState
import com.arzhiva.core.telegram.TelegramCredentials
import com.arzhiva.core.transfer.MaintenanceScheduler
import com.arzhiva.domain.model.Country
import com.arzhiva.domain.repository.ChannelRepository
import com.arzhiva.domain.repository.SettingsRepository
import com.arzhiva.domain.repository.SyncRepository
import com.arzhiva.domain.repository.TelegramAuthRepository
import com.arzhiva.presentation.common.UiText
import com.arzhiva.presentation.common.toUiText
import com.arzhiva.presentation.platform.system.PlatformCapabilities
import com.arzhiva.presentation.platform.system.StandardFolderPaths
import com.arzhiva.resources.Res
import com.arzhiva.resources.onboarding_api_hash_short
import com.arzhiva.resources.onboarding_api_id_number
import com.arzhiva.resources.onboarding_enter_phone
import com.arzhiva.resources.onboarding_no_account
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

class OnboardingViewModel(
    private val telegramAuthRepository: TelegramAuthRepository,
    private val settingsRepository: SettingsRepository,
    private val syncRepository: SyncRepository,
    private val maintenanceScheduler: MaintenanceScheduler,
    private val channelRepository: ChannelRepository,
    private val standardFolderPaths: StandardFolderPaths,
    private val platformCapabilities: PlatformCapabilities
) : ViewModel() {

    private val preferQrSignIn: Boolean
        get() = platformCapabilities.usesPointerSelection

    private val _uiState = MutableStateFlow(
        OnboardingUiState(
            envCredentialsAvailable = telegramAuthRepository.hasEnvCredentials(),
            qrMode = preferQrSignIn,
            backupConditionsAvailable = platformCapabilities.supportsBackupConditions
        )
    )
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    init {
        telegramAuthRepository.authState
            .onEach(::onAuthStateChanged)
            .launchIn(viewModelScope)
    }

    private fun onAuthStateChanged(state: TelegramAuthState) {
        var autoRequestQr = false
        var shouldFinish = false
        _uiState.update { current ->
            when (state) {
                // Falling back from a QR wait means the token expired; re-request automatically if still in QR mode.
                is TelegramAuthState.WaitingForPhoneNumber -> when {
                    (current.step == OnboardingStep.API_CREDENTIALS ||
                        current.step == OnboardingStep.WELCOME) && current.working -> {
                        if (preferQrSignIn) {
                            autoRequestQr = true
                            current.copy(
                                step = OnboardingStep.PHONE,
                                qrMode = true,
                                qrLink = null,
                                working = true,
                                error = null
                            )
                        } else {
                            current.copy(
                                step = OnboardingStep.PHONE,
                                qrMode = false,
                                qrLink = null,
                                working = false,
                                error = null
                            )
                        }
                    }

                    current.step == OnboardingStep.PHONE && current.qrMode -> {
                        autoRequestQr = true
                        current.copy(working = true, qrLink = null)
                    }

                    current.qrLink != null -> current.copy(working = false, qrLink = null)
                    else -> current
                }

                is TelegramAuthState.WaitingForCode -> current.copy(
                    step = OnboardingStep.CODE,
                    working = false,
                    error = null,
                    codePhoneNumber = state.phoneNumber,
                    codeChannel = state.channel,
                    codeLength = state.codeLength
                )
                is TelegramAuthState.WaitingForQrScan -> current.copy(
                    step = if (current.step == OnboardingStep.API_CREDENTIALS || current.step == OnboardingStep.WELCOME) {
                        OnboardingStep.PHONE
                    } else {
                        current.step
                    },
                    qrMode = true,
                    working = false,
                    error = null,
                    qrLink = state.link
                )

                is TelegramAuthState.WaitingForEmailAddress -> current.copy(
                    step = OnboardingStep.EMAIL_ADDRESS,
                    working = false,
                    error = null
                )

                is TelegramAuthState.WaitingForEmailCode -> current.copy(
                    step = OnboardingStep.EMAIL_CODE,
                    working = false,
                    error = null,
                    codePhoneNumber = state.emailPattern,
                    codeChannel = CodeDeliveryChannel.EMAIL,
                    codeLength = state.codeLength
                )

                is TelegramAuthState.WaitingForPassword -> current.copy(
                    step = OnboardingStep.PASSWORD,
                    working = false,
                    error = null,
                    passwordHint = state.passwordHint
                )

                is TelegramAuthState.RegistrationRequired -> current.copy(
                    working = false,
                    registrationRequired = true,
                    error = UiText.Resource(Res.string.onboarding_no_account)
                )

                is TelegramAuthState.Failed -> current.copy(
                    working = false,
                    error = UiText.Plain(state.message)
                )

                is TelegramAuthState.Ready ->
                    // A signed-in user reopening the app resumes past sign-in.
                    if (current.step in listOf(
                            OnboardingStep.WELCOME,
                            OnboardingStep.PHONE,
                            OnboardingStep.CODE,
                            OnboardingStep.EMAIL_ADDRESS,
                            OnboardingStep.EMAIL_CODE,
                            OnboardingStep.PASSWORD,
                            OnboardingStep.API_CREDENTIALS
                        )
                    ) {
                        shouldFinish = true
                        current.copy(working = true, error = null)
                    } else current

                else -> current
            }
        }
        if (autoRequestQr) {
            runAction { telegramAuthRepository.requestQrCodeAuthentication() }
        }
        if (shouldFinish) {
            finishSetup()
        }
    }

    fun goBack(): Boolean {
        val current = _uiState.value
        if (!current.canGoBack ||
            current.finishing ||
            current.step == OnboardingStep.DONE ||
            telegramAuthRepository.authState.value is TelegramAuthState.Ready
        ) {
            return false
        }
        when (current.step) {
            OnboardingStep.API_CREDENTIALS -> {
                _uiState.update { it.copy(step = OnboardingStep.WELCOME, working = false, error = null) }
            }

            OnboardingStep.PHONE -> {
                val target = if (current.envCredentialsAvailable) {
                    OnboardingStep.WELCOME
                } else {
                    OnboardingStep.API_CREDENTIALS
                }
                _uiState.update {
                    it.copy(step = target, working = false, error = null, qrLink = null)
                }
            }

            OnboardingStep.CODE,
            OnboardingStep.EMAIL_ADDRESS,
            OnboardingStep.EMAIL_CODE,
            OnboardingStep.PASSWORD -> {
                _uiState.update {
                    it.copy(
                        step = OnboardingStep.PHONE,
                        qrMode = false,
                        qrLink = null,
                        working = false,
                        error = null
                    )
                }
                viewModelScope.launch { telegramAuthRepository.restartAuthentication() }
            }

            OnboardingStep.BACKUP_SETUP -> {
                _uiState.update {
                    it.copy(step = OnboardingStep.CHANNEL_SELECT, working = false, error = null)
                }
            }

            else -> return false
        }
        return true
    }

    fun start() {
        if (telegramAuthRepository.authState.value is TelegramAuthState.Ready) {
            if (!_uiState.value.finishing && _uiState.value.step != OnboardingStep.DONE) {
                finishSetup()
            }
            return
        }
        val hasEnv = telegramAuthRepository.hasEnvCredentials()
        if (hasEnv) {
            val currentAuth = telegramAuthRepository.authState.value
            if (currentAuth == TelegramAuthState.WaitingForPhoneNumber) {
                if (preferQrSignIn) {
                    _uiState.update {
                        it.copy(
                            step = OnboardingStep.PHONE,
                            qrMode = true,
                            qrLink = null,
                            envCredentialsAvailable = true,
                            working = true,
                            error = null
                        )
                    }
                    runAction { telegramAuthRepository.requestQrCodeAuthentication() }
                } else {
                    _uiState.update {
                        it.copy(
                            step = OnboardingStep.PHONE,
                            qrMode = false,
                            qrLink = null,
                            envCredentialsAvailable = true,
                            working = false,
                            error = null
                        )
                    }
                }
                return
            }
            if (currentAuth is TelegramAuthState.WaitingForQrScan) {
                _uiState.update {
                    it.copy(
                        step = OnboardingStep.PHONE,
                        qrMode = true,
                        qrLink = currentAuth.link,
                        envCredentialsAvailable = true,
                        working = false,
                        error = null
                    )
                }
                return
            }
            _uiState.update {
                it.copy(
                    step = OnboardingStep.API_CREDENTIALS,
                    envCredentialsAvailable = true,
                    working = true,
                    error = null
                )
            }
            viewModelScope.launch {
                when (val result = telegramAuthRepository.startFromStoredCredentials()) {
                    is AppResult.Success -> {
                        if (result.value) {
                            onAuthStateChanged(telegramAuthRepository.authState.value)
                            val afterState = _uiState.value
                            if (afterState.step == OnboardingStep.API_CREDENTIALS) {
                                if (preferQrSignIn) {
                                    _uiState.update {
                                        it.copy(
                                            step = OnboardingStep.PHONE,
                                            qrMode = true,
                                            working = true,
                                            error = null
                                        )
                                    }
                                    runAction { telegramAuthRepository.requestQrCodeAuthentication() }
                                } else {
                                    _uiState.update {
                                        it.copy(
                                            step = OnboardingStep.PHONE,
                                            qrMode = false,
                                            working = false,
                                            error = null
                                        )
                                    }
                                }
                            }
                        } else {
                            _uiState.update { it.copy(working = false) }
                        }
                    }

                    is AppResult.Failure -> {
                        _uiState.update {
                            it.copy(working = false, error = result.error.toUiText())
                        }
                    }
                }
            }
            return
        }
        _uiState.update { it.copy(step = OnboardingStep.API_CREDENTIALS, error = null) }
    }

    fun editCredentialsManually() {
        _uiState.update { it.copy(step = OnboardingStep.API_CREDENTIALS, working = false, error = null) }
    }

    fun onDevicePaired() {
        val currentAuth = telegramAuthRepository.authState.value
        var shouldRequestQr = false
        _uiState.update { current ->
            when (currentAuth) {
                is TelegramAuthState.WaitingForPhoneNumber -> {
                    if (preferQrSignIn) {
                        shouldRequestQr = true
                        current.copy(
                            step = OnboardingStep.PHONE,
                            working = true,
                            error = null,
                            qrMode = true,
                            qrLink = null
                        )
                    } else {
                        current.copy(
                            step = OnboardingStep.PHONE,
                            working = false,
                            error = null,
                            qrMode = false,
                            qrLink = null
                        )
                    }
                }
                is TelegramAuthState.WaitingForQrScan -> current.copy(
                    step = OnboardingStep.PHONE,
                    working = false,
                    error = null,
                    qrMode = true,
                    qrLink = currentAuth.link
                )
                else -> current.copy(
                    step = OnboardingStep.API_CREDENTIALS,
                    working = true,
                    error = null
                )
            }
        }
        if (shouldRequestQr) {
            runAction { telegramAuthRepository.requestQrCodeAuthentication() }
        } else {
            onAuthStateChanged(currentAuth)
        }
    }

    fun submitCredentials(apiIdText: String, apiHash: String) {
        val apiId = apiIdText.trim().toIntOrNull()
        if (apiId == null || apiId <= 0) {
            _uiState.update { it.copy(error = UiText.Resource(Res.string.onboarding_api_id_number)) }
            return
        }
        if (apiHash.trim().length < 16) {
            _uiState.update { it.copy(error = UiText.Resource(Res.string.onboarding_api_hash_short)) }
            return
        }
        runAction {
            val result =
                telegramAuthRepository.configure(TelegramCredentials(apiId, apiHash.trim()))
            if (result is AppResult.Success) {
                onAuthStateChanged(telegramAuthRepository.authState.value)
            }
            result
        }
    }

    /**
     * A failure is not surfaced: the field still takes a full number, and whatever broke this
     * breaks login too.
     */
    fun loadCountries() {
        if (_uiState.value.countries.isNotEmpty()) return
        _uiState.update { it.copy(countryLoadState = CountryLoadState.LOADING) }
        viewModelScope.launch {
            val fetched = withTimeoutOrNull(COUNTRY_LOAD_TIMEOUT_MS.milliseconds) {
                telegramAuthRepository.countries()
            }
            if (fetched == null) {
                _uiState.update { it.copy(countryLoadState = CountryLoadState.FAILED) }
                return@launch
            }
            when (fetched) {
                is AppResult.Success -> _uiState.update { current ->
                    current.copy(
                        countries = fetched.value.countries,
                        selectedCountry = current.selectedCountry ?: fetched.value.detected,
                        countryLoadState = if (fetched.value.countries.isEmpty()) {
                            CountryLoadState.FAILED
                        } else {
                            CountryLoadState.READY
                        }
                    )
                }

                is AppResult.Failure -> _uiState.update {
                    it.copy(countryLoadState = CountryLoadState.FAILED)
                }
            }
        }
    }

    fun selectCountry(country: Country) {
        _uiState.update { it.copy(selectedCountry = country) }
    }

    fun submitPhone(phone: String) {
        if (phone.isBlank()) {
            _uiState.update { it.copy(error = UiText.Resource(Res.string.onboarding_enter_phone)) }
            return
        }
        _uiState.update { it.copy(qrLink = null, qrMode = false) }
        runAction { telegramAuthRepository.submitPhoneNumber(phone.trim()) }
    }

    /**
     * TDLib stays in the QR state and repeating the request there is an error, so a link in hand
     * just reopens the page.
     */
    fun startQrLogin() {
        _uiState.update { it.copy(qrMode = true, error = null) }
        if (_uiState.value.qrLink != null) return
        runAction { telegramAuthRepository.requestQrCodeAuthentication() }
    }

    fun refreshQrLoginIfNeeded() {
        val state = _uiState.value
        if (state.step == OnboardingStep.PHONE && state.qrMode && state.qrLink == null && !state.working) {
            runAction { telegramAuthRepository.requestQrCodeAuthentication() }
        }
    }

    /**
     * TDLib rejects a phone number while waiting for another device, so the session restarts only
     * if TDLib is currently in QR scan state.
     */
    fun cancelQrLogin() {
        if (_uiState.value.finishing || telegramAuthRepository.authState.value is TelegramAuthState.Ready) return
        val needsRestart = telegramAuthRepository.authState.value is TelegramAuthState.WaitingForQrScan
        _uiState.update { it.copy(qrMode = false, qrLink = null, working = false, error = null) }
        if (needsRestart) {
            viewModelScope.launch { telegramAuthRepository.restartAuthentication() }
        }
    }

    fun submitEmailAddress(email: String) {
        if (email.isBlank()) return
        runAction { telegramAuthRepository.submitEmailAddress(email.trim()) }
    }

    fun submitEmailCode(code: String) {
        if (code.isBlank()) return
        runAction { telegramAuthRepository.submitEmailCode(code.trim()) }
    }

    fun submitCode(code: String) {
        if (code.isBlank()) return
        runAction { telegramAuthRepository.submitCode(code.trim()) }
    }

    fun submitPassword(password: String) {
        if (password.isEmpty()) return
        runAction { telegramAuthRepository.submitPassword(password) }
    }

    fun resendCode() {
        runAction { telegramAuthRepository.resendCode() }
    }

    /**
     * The drive is always shown first, so the user sees where files will live; an account with none
     * gets one.
     */
    fun onPermissionsResolved() {
        _uiState.update { it.copy(working = true, error = null) }
        viewModelScope.launch { loadExistingDrives() }
    }

    fun retryDriveSetup() {
        if (_uiState.value.working) return
        _uiState.update { it.copy(working = true, error = null) }
        viewModelScope.launch { loadExistingDrives() }
    }

    private suspend fun loadExistingDrives() {
        val refreshed = channelRepository.refresh()
        refreshed.errorOrNull()?.let { error ->
            showDriveFailure(error)
            return
        }

        val channels = refreshed.getOrNull().orEmpty()
        if (channels.isEmpty()) {
            _uiState.update {
                it.copy(
                    step = OnboardingStep.CHANNEL_SELECT,
                    channels = emptyList(),
                    channelCreated = false,
                    needsDriveCreation = true,
                    selectedChatId = null,
                    error = null,
                    working = false
                )
            }
            return
        }

        val preferredChatId = runCatching {
            settingsRepository.preferences.first().preferredSyncChatId
        }.getOrNull()
        val resolvedChatId = preferredChatId
            ?.takeIf { pref -> channels.any { it.chatId == pref } }
            ?: channels.firstOrNull { channel -> channel.isActive }?.chatId
            ?: channels.firstOrNull()?.chatId

        _uiState.update {
            it.copy(
                step = OnboardingStep.CHANNEL_SELECT,
                channels = channels,
                channelCreated = false,
                needsDriveCreation = false,
                selectedChatId = resolvedChatId,
                error = null,
                working = false
            )
        }
    }

    fun createFirstDrive(customName: String, photoPath: String?) {
        if (_uiState.value.working) return
        _uiState.update { it.copy(working = true, error = null) }
        viewModelScope.launch {
            val label = customName.trim().ifEmpty { DEFAULT_DRIVE_LABEL }
            when (val result = channelRepository.create(label)) {
                is AppResult.Success -> {
                    val created = result.value
                    if (!photoPath.isNullOrBlank()) {
                        runCatching { channelRepository.setPhoto(created.chatId, photoPath) }
                    }
                    channelRepository.switchTo(created.chatId, index = false)
                    runCatching {
                        settingsRepository.update { it.copy(preferredSyncChatId = null) }
                    }
                    _uiState.update {
                        it.copy(
                            channels = listOf(created),
                            selectedChatId = created.chatId,
                            channelCreated = true,
                            needsDriveCreation = false,
                            working = false,
                            error = null
                        )
                    }
                    advancePastChannel()
                }
                is AppResult.Failure -> {
                    _uiState.update {
                        it.copy(working = false, error = result.error.toUiText())
                    }
                }
            }
        }
    }

    /**
     * A failed lookup must not fall through to drive creation: that is how a
     * slow or offline sign-in used to leave a duplicate ARZHIVA channel
     * behind. Show the error and let the drive step retry instead.
     */
    private fun showDriveFailure(error: AppError) {
        _uiState.update {
            it.copy(
                step = OnboardingStep.CHANNEL_SELECT,
                channels = emptyList(),
                selectedChatId = null,
                channelCreated = false,
                needsDriveCreation = false,
                error = error.toUiText(),
                working = false
            )
        }
    }

    fun selectChannel(chatId: Long) = _uiState.update { it.copy(selectedChatId = chatId) }

    fun confirmChannel() {
        val chatId = _uiState.value.selectedChatId ?: run {
            advancePastChannel()
            return
        }
        _uiState.update { it.copy(working = true) }
        viewModelScope.launch {
            channelRepository.switchTo(chatId, index = false)
            runCatching {
                settingsRepository.update { it.copy(preferredSyncChatId = null) }
            }
            _uiState.update { it.copy(working = false) }
            advancePastChannel()
        }
    }

    private fun advancePastChannel() {
        if (platformCapabilities.supportsAutoBackup) {
            _uiState.update {
                it.copy(
                    step = OnboardingStep.BACKUP_SETUP,
                    cameraFolderAvailable = standardFolderPaths.camera != null
                )
            }
        } else {
            _uiState.update { it.copy(autoBackupEnabled = false) }
            finishSetup()
        }
    }

    fun setBackupDcim(enabled: Boolean) = _uiState.update { it.copy(backupDcim = enabled) }

    fun setBackupPictures(enabled: Boolean) = _uiState.update { it.copy(backupPictures = enabled) }

    fun setBackupMovies(enabled: Boolean) = _uiState.update { it.copy(backupMovies = enabled) }

    fun setAutoBackup(enabled: Boolean) = _uiState.update { it.copy(autoBackupEnabled = enabled) }

    fun setWifiOnly(enabled: Boolean) = _uiState.update { it.copy(wifiOnly = enabled) }

    fun finishSetup() {
        val state = _uiState.value
        _uiState.update { it.copy(finishing = true) }
        viewModelScope.launch {
            val currentPrefs = settingsRepository.preferences.first()
            if (currentPrefs.storageChatId == null) {
                val refreshed = channelRepository.refresh()
                val existing = refreshed.getOrNull().orEmpty()
                val targetChatId = existing.firstOrNull { it.isActive }?.chatId
                    ?: existing.firstOrNull()?.chatId
                    ?: (channelRepository.create(DEFAULT_DRIVE_LABEL) as? AppResult.Success)?.value?.chatId
                if (targetChatId != null) {
                    channelRepository.switchTo(targetChatId)
                }
            }
            val folders = buildSet {
                if (state.backupDcim) standardFolderPaths.camera?.let(::add)
                if (state.backupPictures) standardFolderPaths.pictures?.let(::add)
                if (state.backupMovies) standardFolderPaths.movies?.let(::add)
            }
            settingsRepository.update {
                it.copy(
                    onboardingComplete = true,
                    autoBackupEnabled = state.autoBackupEnabled,
                    backupWifiOnly = state.wifiOnly,
                    preferredSyncChatId = null
                )
            }
            maintenanceScheduler.scheduleAll(
                backupEnabled = state.autoBackupEnabled,
                backupIntervalHours = 24,
                wifiOnly = state.wifiOnly,
                chargingOnly = false,
                instantBackup = state.autoBackupEnabled
            )
            settingsRepository.preferences.first().storageChatId?.let { chatId ->
                channelRepository.setBackupFolders(chatId, folders)
            }
            syncRepository.fullResync()
            _uiState.update { it.copy(step = OnboardingStep.DONE, finishing = false) }
        }
    }

    private fun runAction(block: suspend () -> AppResult<*>) {
        _uiState.update { it.copy(working = true, error = null) }
        viewModelScope.launch {
            when (val result = block()) {
                is AppResult.Success -> Unit
                is AppResult.Failure -> _uiState.update {
                    it.copy(working = false, error = result.error.toUiText())
                }
            }
        }
    }

    private companion object {
        const val COUNTRY_LOAD_TIMEOUT_MS = 8_000L
        const val DEFAULT_DRIVE_LABEL = ""
    }
}
