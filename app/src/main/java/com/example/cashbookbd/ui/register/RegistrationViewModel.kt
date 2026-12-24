package com.example.cashbookbd.ui.register

import android.content.Context
import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cashbookbd.R
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.withAppLanguage
import com.example.cashbookbd.data.remote.dto.RegisterOtpRequest
import com.example.cashbookbd.data.repository.RegistrationRepository
import com.example.cashbookbd.data.repository.SessionRepository
import com.example.cashbookbd.di.ServiceLocator
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Drives the two-step company sign-up. Step 1 requests an OTP with the form;
 * step 2 verifies it, which creates the account and returns a token the
 * repository stores — so, like the web, this refreshes the session and reports
 * success for the screen to enter the dashboard.
 */
class RegistrationViewModel(
    private val repository: RegistrationRepository,
    private val sessionRepository: SessionRepository,
    /** The app's own strings, in the language the app is drawn in. */
    private val str: (Int) -> String = { "" },
) : ViewModel() {

    private val _uiState = MutableStateFlow(RegistrationUiState())
    val uiState: StateFlow<RegistrationUiState> = _uiState.asStateFlow()

    private var resendTicker: Job? = null

    init {
        // Which registration does this server want? Anything but a clear "the
        // new one" -- off, an older server, no network -- keeps the long form.
        viewModelScope.launch {
            val signup = (repository.signupConfig() as? Resource.Success)?.data == true
            _uiState.update { it.copy(mode = if (signup) RegisterMode.SIGNUP else RegisterMode.CLASSIC) }
        }
    }

    fun onCompanyName(v: String) = edit { it.copy(companyName = v) }
    fun onUserName(v: String) = edit { it.copy(userName = v) }
    fun onContactPerson(v: String) = edit { it.copy(contactPerson = v) }
    fun onMobile(v: String) = edit { it.copy(mobile = v, mobileInvalid = false) }
    fun onEmail(v: String) = edit { it.copy(email = v) }
    fun onAddress(v: String) = edit { it.copy(address = v) }
    fun onPassword(v: String) = edit { it.copy(password = v) }
    fun onConfirmPassword(v: String) = edit { it.copy(confirmPassword = v) }
    fun onOtp(v: String) = edit { it.copy(otp = v.filter(Char::isDigit).take(8)) }

    fun togglePasswordVisibility() =
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }

    fun toggleConfirmPasswordVisibility() =
        _uiState.update { it.copy(isConfirmPasswordVisible = !it.isConfirmPasswordVisible) }

    /** Field edits clear any showing error so a stale message doesn't linger. */
    private fun edit(transform: (RegistrationUiState) -> RegistrationUiState) =
        _uiState.update { transform(it).copy(errorMessage = null) }

    /** Step 1. Validates locally, then requests the OTP and moves to the OTP step. */
    fun requestOtp() {
        val state = _uiState.value
        if (!state.canRequestOtp) return
        if (!Patterns.EMAIL_ADDRESS.matcher(state.email.trim()).matches()) {
            _uiState.update { it.copy(errorMessage = str(R.string.register_err_email)) }
            return
        }

        _uiState.update { it.copy(isSubmitting = true, errorMessage = null, infoMessage = null) }
        viewModelScope.launch {
            val result = repository.requestOtp(
                RegisterOtpRequest(
                    companyName = state.companyName.trim(),
                    userName = state.userName.trim(),
                    contactPerson = state.contactPerson.trim(),
                    mobile = state.mobile.trim(),
                    email = state.email.trim(),
                    address = state.address.trim(),
                    password = state.password,
                    passwordConfirmation = state.confirmPassword,
                )
            )
            when (result) {
                is Resource.Success -> _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        step = RegisterStep.OTP,
                        otpSessionId = result.data,
                        otp = "",
                        infoMessage = str(R.string.register_code_sent).replace("%1\$s", state.mobile.trim()),
                    )
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = result.message)
                }
                Resource.Loading -> Unit
            }
        }
    }

    /** Step 2. Verifies the code; on success the token is stored — enter the app. */
    fun verifyOtp() {
        val state = _uiState.value
        if (!state.canVerify || state.otpSessionId.isBlank()) return

        _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
        viewModelScope.launch {
            when (val result = repository.verifyOtp(state.otpSessionId, state.mobile.trim(), state.otp)) {
                is Resource.Success -> {
                    // Load permissions before entering, exactly as login does; a
                    // failure here isn't fatal — the token is valid, boot retries.
                    sessionRepository.refresh()
                    _uiState.update { it.copy(isSubmitting = false, isRegistered = true) }
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = result.message)
                }
                Resource.Loading -> Unit
            }
        }
    }

    // ---- The new short sign-up: mobile + password, then the SMS code ----

    /** Stage 1 (and "send again"): checks the number and password here, then asks for the code. */
    fun sendSignupCode() {
        val state = _uiState.value
        if (state.isSubmitting || state.resendInSeconds > 0 && state.step == RegisterStep.OTP) return
        if (!state.mobileValid) {
            _uiState.update { it.copy(mobileInvalid = true) }
            return
        }
        if (state.password.length < RegistrationUiState.MIN_PASSWORD) return

        _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
        viewModelScope.launch {
            when (val result = repository.requestSignupOtp(state.mobileDigits)) {
                is Resource.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            step = RegisterStep.OTP,
                            otpSessionId = result.data.otpSessionId,
                            otp = "",
                        )
                    }
                    startResendCountdown(result.data.resendAfterSeconds)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = result.message)
                }
                Resource.Loading -> Unit
            }
        }
    }

    /** Stage 2: the code and the chosen password make the account; the token is stored -- enter the app. */
    fun verifySignupCode() {
        val state = _uiState.value
        if (!state.canVerifyCode || state.otpSessionId.isBlank()) return

        _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
        viewModelScope.launch {
            when (val result = repository.verifySignupOtp(state.otpSessionId, state.otp, state.password)) {
                is Resource.Success -> {
                    // The same hand-over as the long form's: load the session, then
                    // enter. The account has no company yet; the app's own guard
                    // sends it to the business form.
                    sessionRepository.refresh()
                    _uiState.update { it.copy(isSubmitting = false, isRegistered = true) }
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = result.message)
                }
                Resource.Loading -> Unit
            }
        }
    }

    private fun startResendCountdown(seconds: Int) {
        resendTicker?.cancel()
        _uiState.update { it.copy(resendInSeconds = seconds) }
        resendTicker = viewModelScope.launch {
            while (_uiState.value.resendInSeconds > 0) {
                delay(1_000)
                _uiState.update { it.copy(resendInSeconds = (it.resendInSeconds - 1).coerceAtLeast(0)) }
            }
        }
    }

    /** Re-request a fresh code with the same form (the OTP step's "Resend"). */
    fun resendOtp() {
        _uiState.update { it.copy(step = RegisterStep.FORM) }
        requestOtp()
    }

    /** Back from the OTP step to edit the form; keeps every entered value. */
    fun backToForm() = _uiState.update { it.copy(step = RegisterStep.FORM, otp = "", errorMessage = null) }

    fun onErrorShown() = _uiState.update { it.copy(errorMessage = null) }
    fun onInfoShown() = _uiState.update { it.copy(infoMessage = null) }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                RegistrationViewModel(
                    repository = ServiceLocator.provideRegistrationRepository(appContext),
                    sessionRepository = ServiceLocator.provideSessionRepository(appContext),
                    str = { id -> appContext.withAppLanguage().getString(id) },
                )
            }
        }
    }
}
