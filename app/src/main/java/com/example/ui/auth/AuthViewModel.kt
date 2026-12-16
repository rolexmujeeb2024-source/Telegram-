package com.example.ui.auth

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CountryCatalog
import com.example.data.CountryOption
import com.example.i18n.AppLanguage
import com.example.services.telegram.AvatarCache
import com.example.services.telegram.MediaCache
import com.example.services.telegram.QrExportResult
import com.example.services.telegram.SentCodeInfo
import com.example.services.telegram.SessionRepository
import com.example.services.telegram.TelegramApiException
import com.example.services.telegram.TelegramClient
import com.example.services.telegram.TelegramConfig
import com.example.services.telegram.TelegramErrorCode
import com.example.services.telegram.TelegramUser
import com.example.services.telegram.TwoFaPasswordInfo
import com.example.ui.settings.AppSettings
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class AuthStep {
    PHONE,
    CODE,
    TWO_FA,
    QR,
    AUTHENTICATED,
}

sealed interface AuthUiError {
    data object PhoneInvalid : AuthUiError
    data object CodeInvalid : AuthUiError
    data object CodeExpired : AuthUiError
    data object PasswordInvalid : AuthUiError
    data class FloodWait(val remainingSeconds: Int) : AuthUiError
    data object SignUpRequired : AuthUiError
    data object MissingApiCredentials : AuthUiError
    data object Network : AuthUiError
    data class Generic(val raw: String) : AuthUiError
}

data class AFgramUiState(
    val isRestoringSession: Boolean = true,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val settings: AppSettings = AppSettings(),
    val isApiConfigured: Boolean = TelegramConfig.isConfigured,
    val authStep: AuthStep = AuthStep.PHONE,
    val selectedCountry: CountryOption = CountryCatalog.defaultCountry,
    val phoneInput: String = "",
    val fullPhoneNumber: String = "",
    val sentCodeInfo: SentCodeInfo? = null,
    val otpCode: String = "",
    val resendCountdownSeconds: Int = 0,
    val twoFaInfo: TwoFaPasswordInfo? = null,
    val passwordInput: String = "",
    val cameFromQrForTwoFa: Boolean = false,
    val qrLoginUrl: String? = null,
    val qrExpiresInSeconds: Int = 0,
    val isQrLoading: Boolean = false,
    val isLoading: Boolean = false,
    val isMigratingDc: Boolean = false,
    val isLoggingOut: Boolean = false,
    val error: AuthUiError? = null,
    val floodWaitSeconds: Int = 0,
    val authenticatedUser: TelegramUser? = null,
    val connectedDcId: Int = TelegramConfig.DEFAULT_DC_ID,
)

class AuthViewModel(application: Application) : AndroidViewModel(application) {
    private val sessionRepository = SessionRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(AFgramUiState())
    val uiState: StateFlow<AFgramUiState> = _uiState.asStateFlow()

    private val telegramClient = TelegramClient(
        langCodeProvider = { _uiState.value.language.code },
        onDcMigrating = { targetDc ->
            _uiState.update { it.copy(isMigratingDc = true, connectedDcId = targetDc) }
        },
    )

    val telegramClientInstance: TelegramClient
        get() = telegramClient

    private var resendTimerJob: Job? = null
    private var floodWaitTimerJob: Job? = null
    private var qrPollingJob: Job? = null
    private var qrCountdownJob: Job? = null

    init {
        observePreferences()
        restoreSavedSession()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            sessionRepository.languageFlow.collect { lang ->
                _uiState.update { it.copy(language = lang) }
            }
        }
        viewModelScope.launch {
            sessionRepository.themeModeFlow.collect { mode ->
                _uiState.update { state ->
                    state.copy(
                        themeMode = mode,
                        settings = state.settings.copy(themeMode = mode),
                    )
                }
            }
        }
        viewModelScope.launch {
            sessionRepository.settingsFlow.collect { loadedSettings ->
                _uiState.update { state ->
                    state.copy(
                        settings = loadedSettings,
                        themeMode = loadedSettings.themeMode,
                    )
                }
            }
        }
    }

    private fun restoreSavedSession() {
        viewModelScope.launch {
            try {
                val saved = sessionRepository.loadSession()
                if (saved != null && saved.user != null) {
                    telegramClient.restoreSession(saved)
                    _uiState.update {
                        it.copy(
                            isRestoringSession = false,
                            authStep = AuthStep.AUTHENTICATED,
                            authenticatedUser = saved.user,
                            connectedDcId = saved.dcId,
                        )
                    }
                    // Refresh user profile from Telegram in the background if configured
                    if (TelegramConfig.isConfigured) {
                        runCatching { telegramClient.getCurrentUser() }
                            .getOrNull()
                            ?.let { freshUser ->
                                telegramClient.exportSession(freshUser)?.let { updated ->
                                    sessionRepository.saveSession(updated)
                                }
                                _uiState.update {
                                    it.copy(
                                        authenticatedUser = freshUser,
                                        connectedDcId = telegramClient.currentDcId,
                                    )
                                }
                            }
                    }
                } else {
                    _uiState.update { it.copy(isRestoringSession = false) }
                }
            } catch (_: Exception) {
                _uiState.update { it.copy(isRestoringSession = false) }
            }
        }
    }

    fun setLanguage(language: AppLanguage) {
        _uiState.update { it.copy(language = language) }
        viewModelScope.launch {
            sessionRepository.saveLanguage(language)
        }
    }

    fun toggleTheme(currentlyDark: Boolean) {
        val next = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
        setThemeMode(next)
    }

    fun setThemeMode(mode: ThemeMode) {
        _uiState.update { state ->
            state.copy(
                themeMode = mode,
                settings = state.settings.copy(themeMode = mode),
            )
        }
        viewModelScope.launch {
            sessionRepository.saveThemeMode(mode)
        }
    }

    fun updateSettings(updated: AppSettings) {
        _uiState.update {
            it.copy(
                settings = updated,
                themeMode = updated.themeMode,
            )
        }
        viewModelScope.launch {
            sessionRepository.saveSettings(updated)
        }
    }

    fun applyUserProfileUpdate(updatedUser: TelegramUser) {
        _uiState.update { it.copy(authenticatedUser = updatedUser) }
        viewModelScope.launch {
            sessionRepository.saveUpdatedUser(updatedUser)
        }
    }

    fun selectCountry(country: CountryOption) {
        _uiState.update { it.copy(selectedCountry = country, error = null) }
    }

    fun onPhoneInputChanged(input: String) {
        val cleaned = input.filter { it.isDigit() || it == ' ' || it == '-' }.take(18)
        _uiState.update { it.copy(phoneInput = cleaned, error = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    /**
     * Step 1: Submit phone number to Telegram (auth.sendCode).
     */
    fun submitPhoneNumber() {
        val state = _uiState.value
        if (state.isLoading || state.floodWaitSeconds > 0) return

        val digits = state.phoneInput.filter { it.isDigit() }
        if (digits.length < 5) {
            _uiState.update { it.copy(error = AuthUiError.PhoneInvalid) }
            return
        }

        if (!TelegramConfig.isConfigured) {
            _uiState.update { it.copy(error = AuthUiError.MissingApiCredentials) }
            return
        }

        val normalizedPhone = "${state.selectedCountry.dialCode}$digits"

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    isMigratingDc = false,
                    error = null,
                    fullPhoneNumber = normalizedPhone,
                )
            }
            try {
                val sent = telegramClient.sendCode(normalizedPhone)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isMigratingDc = false,
                        sentCodeInfo = sent,
                        otpCode = "",
                        authStep = AuthStep.CODE,
                        connectedDcId = telegramClient.currentDcId,
                        error = null,
                    )
                }
                startResendTimer(sent.timeoutSeconds)
            } catch (e: TelegramApiException) {
                handleTelegramError(e)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isMigratingDc = false,
                        error = AuthUiError.Network,
                    )
                }
            }
        }
    }

    /**
     * Step 2: Update 5-digit OTP code; auto-submits once all expected digits are filled.
     */
    fun onOtpChanged(input: String) {
        val expectedLength = _uiState.value.sentCodeInfo?.codeLength ?: 5
        val digits = input.filter { it.isDigit() }.take(expectedLength)
        _uiState.update { it.copy(otpCode = digits, error = null) }
        if (digits.length == expectedLength && !_uiState.value.isLoading && _uiState.value.floodWaitSeconds == 0) {
            submitOtpCode()
        }
    }

    fun submitOtpCode() {
        val state = _uiState.value
        val sent = state.sentCodeInfo ?: return
        if (state.isLoading || state.floodWaitSeconds > 0) return

        if (state.otpCode.length < sent.codeLength) {
            _uiState.update { it.copy(error = AuthUiError.CodeInvalid) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val user = telegramClient.signIn(
                    phoneNumber = sent.phoneNumber,
                    phoneCodeHash = sent.phoneCodeHash,
                    code = state.otpCode,
                )
                completeLogin(user)
            } catch (e: TelegramApiException) {
                if (e.code == TelegramErrorCode.SESSION_PASSWORD_NEEDED) {
                    transitionToTwoFa(fromQr = false)
                } else {
                    handleTelegramError(e)
                }
            } catch (_: Exception) {
                _uiState.update { it.copy(isLoading = false, error = AuthUiError.Network) }
            }
        }
    }

    fun resendOtpCode() {
        val state = _uiState.value
        val sent = state.sentCodeInfo ?: return
        if (state.isLoading || state.resendCountdownSeconds > 0 || state.floodWaitSeconds > 0) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val refreshed = telegramClient.resendCode(sent.phoneNumber, sent.phoneCodeHash)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        sentCodeInfo = refreshed,
                        otpCode = "",
                        error = null,
                    )
                }
                startResendTimer(refreshed.timeoutSeconds)
            } catch (e: TelegramApiException) {
                handleTelegramError(e)
            } catch (_: Exception) {
                _uiState.update { it.copy(isLoading = false, error = AuthUiError.Network) }
            }
        }
    }

    private suspend fun transitionToTwoFa(fromQr: Boolean) {
        stopQrPolling()
        try {
            val passwordInfo = telegramClient.getPasswordInfo()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isQrLoading = false,
                    isMigratingDc = false,
                    twoFaInfo = passwordInfo,
                    passwordInput = "",
                    cameFromQrForTwoFa = fromQr,
                    authStep = AuthStep.TWO_FA,
                    error = null,
                )
            }
        } catch (e: TelegramApiException) {
            handleTelegramError(e)
        } catch (_: Exception) {
            _uiState.update { it.copy(isLoading = false, error = AuthUiError.Network) }
        }
    }

    fun onPasswordInputChanged(value: String) {
        _uiState.update { it.copy(passwordInput = value, error = null) }
    }

    /**
     * Step 3: Submit 2FA cloud password using real Telegram SRP-6a verification.
     */
    fun submitTwoFaPassword() {
        val state = _uiState.value
        val info = state.twoFaInfo ?: return
        if (state.isLoading || state.floodWaitSeconds > 0) return
        if (state.passwordInput.isEmpty()) {
            _uiState.update { it.copy(error = AuthUiError.PasswordInvalid) }
            return
        }

        val pwd = state.passwordInput
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val user = telegramClient.checkPassword(pwd, info)
                completeLogin(user)
            } catch (e: TelegramApiException) {
                handleTelegramError(e)
            } catch (_: Exception) {
                _uiState.update { it.copy(isLoading = false, error = AuthUiError.Network) }
            }
        }
    }

    /**
     * Opens QR Code login flow and starts exporting/polling Telegram login tokens (auth.exportLoginToken).
     */
    fun openQrLogin() {
        _uiState.update {
            it.copy(
                authStep = AuthStep.QR,
                error = null,
                qrLoginUrl = null,
                qrExpiresInSeconds = 0,
            )
        }
        if (!TelegramConfig.isConfigured) {
            _uiState.update { it.copy(error = AuthUiError.MissingApiCredentials) }
            return
        }
        startQrLoginFlow()
    }

    fun refreshQrCode() {
        if (!TelegramConfig.isConfigured) {
            _uiState.update { it.copy(error = AuthUiError.MissingApiCredentials) }
            return
        }
        startQrLoginFlow()
    }

    private fun startQrLoginFlow() {
        stopQrPolling()
        qrPollingJob = viewModelScope.launch {
            _uiState.update { it.copy(isQrLoading = true, error = null) }
            while (isActive && _uiState.value.authStep == AuthStep.QR) {
                try {
                    when (val result = telegramClient.exportLoginToken()) {
                        is QrExportResult.Authorized -> {
                            completeLogin(result.user)
                            return@launch
                        }

                        is QrExportResult.Token -> {
                            val nowSec = System.currentTimeMillis() / 1000L
                            val remaining = (result.expiresAtEpochSeconds - nowSec).toInt().coerceIn(5, 60)
                            _uiState.update {
                                it.copy(
                                    isQrLoading = false,
                                    isMigratingDc = false,
                                    qrLoginUrl = result.loginUrl,
                                    qrExpiresInSeconds = remaining,
                                    connectedDcId = telegramClient.currentDcId,
                                    error = null,
                                )
                            }
                            startQrCountdown(remaining)
                            delay(2_500L)
                        }
                    }
                } catch (e: TelegramApiException) {
                    if (e.code == TelegramErrorCode.SESSION_PASSWORD_NEEDED) {
                        transitionToTwoFa(fromQr = true)
                        return@launch
                    }
                    handleTelegramError(e)
                    return@launch
                } catch (_: Exception) {
                    _uiState.update {
                        it.copy(
                            isQrLoading = false,
                            isMigratingDc = false,
                            error = AuthUiError.Network,
                        )
                    }
                    return@launch
                }
            }
        }
    }

    private fun startQrCountdown(seconds: Int) {
        qrCountdownJob?.cancel()
        qrCountdownJob = viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0 && isActive) {
                delay(1_000L)
                remaining--
                _uiState.update { it.copy(qrExpiresInSeconds = remaining) }
            }
        }
    }

    private fun stopQrPolling() {
        qrPollingJob?.cancel()
        qrPollingJob = null
        qrCountdownJob?.cancel()
        qrCountdownJob = null
    }

    fun navigateBackToPhone() {
        stopQrPolling()
        resendTimerJob?.cancel()
        _uiState.update {
            it.copy(
                authStep = AuthStep.PHONE,
                otpCode = "",
                passwordInput = "",
                twoFaInfo = null,
                isLoading = false,
                isQrLoading = false,
                isMigratingDc = false,
                error = null,
            )
        }
    }

    fun navigateBackFromTwoFa() {
        val target = if (_uiState.value.cameFromQrForTwoFa) AuthStep.PHONE else AuthStep.CODE
        _uiState.update {
            it.copy(
                authStep = target,
                passwordInput = "",
                isLoading = false,
                error = null,
            )
        }
    }

    private suspend fun completeLogin(user: TelegramUser) {
        stopQrPolling()
        resendTimerJob?.cancel()
        floodWaitTimerJob?.cancel()

        telegramClient.exportSession(user)?.let { session ->
            sessionRepository.saveSession(session)
        }

        _uiState.update {
            it.copy(
                isLoading = false,
                isQrLoading = false,
                isMigratingDc = false,
                passwordInput = "",
                otpCode = "",
                error = null,
                floodWaitSeconds = 0,
                authenticatedUser = user,
                connectedDcId = telegramClient.currentDcId,
                authStep = AuthStep.AUTHENTICATED,
            )
        }
    }

    fun logOut() {
        if (_uiState.value.isLoggingOut) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingOut = true) }
            runCatching { telegramClient.logOut() }
            runCatching { sessionRepository.clearSession() }
            runCatching { MediaCache(getApplication()).clearAllDiskCache() }
            runCatching { AvatarCache(getApplication()).clearAllDiskCache() }
            _uiState.update {
                it.copy(
                    isLoggingOut = false,
                    authenticatedUser = null,
                    sentCodeInfo = null,
                    twoFaInfo = null,
                    otpCode = "",
                    passwordInput = "",
                    qrLoginUrl = null,
                    error = null,
                    authStep = AuthStep.PHONE,
                )
            }
        }
    }

    private fun handleTelegramError(e: TelegramApiException) {
        val mapped = when (e.code) {
            TelegramErrorCode.PHONE_NUMBER_INVALID -> AuthUiError.PhoneInvalid
            TelegramErrorCode.PHONE_CODE_INVALID -> AuthUiError.CodeInvalid
            TelegramErrorCode.PHONE_CODE_EXPIRED -> AuthUiError.CodeExpired
            TelegramErrorCode.PASSWORD_HASH_INVALID -> AuthUiError.PasswordInvalid
            TelegramErrorCode.SIGN_UP_REQUIRED -> AuthUiError.SignUpRequired
            TelegramErrorCode.MISSING_API_CREDENTIALS, TelegramErrorCode.API_ID_INVALID ->
                AuthUiError.MissingApiCredentials
            TelegramErrorCode.NETWORK_ERROR -> AuthUiError.Network
            TelegramErrorCode.FLOOD_WAIT -> {
                startFloodWaitTimer(e.waitSeconds.coerceAtLeast(1))
                AuthUiError.FloodWait(e.waitSeconds.coerceAtLeast(1))
            }
            else -> AuthUiError.Generic(e.rawMessage)
        }
        _uiState.update {
            it.copy(
                isLoading = false,
                isQrLoading = false,
                isMigratingDc = false,
                error = mapped,
            )
        }
    }

    private fun startResendTimer(seconds: Int) {
        resendTimerJob?.cancel()
        _uiState.update { it.copy(resendCountdownSeconds = seconds) }
        resendTimerJob = viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0 && isActive) {
                delay(1_000L)
                remaining--
                _uiState.update { it.copy(resendCountdownSeconds = remaining) }
            }
        }
    }

    private fun startFloodWaitTimer(seconds: Int) {
        floodWaitTimerJob?.cancel()
        _uiState.update { it.copy(floodWaitSeconds = seconds) }
        floodWaitTimerJob = viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0 && isActive) {
                delay(1_000L)
                remaining--
                _uiState.update { state ->
                    state.copy(
                        floodWaitSeconds = remaining,
                        error = if (remaining > 0 && state.error is AuthUiError.FloodWait) {
                            AuthUiError.FloodWait(remaining)
                        } else if (remaining == 0 && state.error is AuthUiError.FloodWait) {
                            null
                        } else {
                            state.error
                        },
                    )
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopQrPolling()
        resendTimerJob?.cancel()
        floodWaitTimerJob?.cancel()
    }
}
