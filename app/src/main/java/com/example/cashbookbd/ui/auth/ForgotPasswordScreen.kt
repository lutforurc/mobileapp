package com.example.cashbookbd.ui.auth

import com.example.cashbookbd.ui.theme.Spacing
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.ui.res.stringResource
import com.example.cashbookbd.R
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.withAppLanguage
import com.example.cashbookbd.data.remote.ReportApiService
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.login.AuthScaffold
import com.example.cashbookbd.ui.login.AuthTitle
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The three stops of the reset: number → OTP → new password. */
enum class ResetStep { REQUEST, VERIFY, RESET }

data class ForgotPasswordUiState(
    val step: ResetStep = ResetStep.REQUEST,
    val mobile: String = "",
    val otp: String = "",
    val otpSessionId: String = "",
    val resetToken: String = "",
    val password: String = "",
    val passwordConfirm: String = "",
    val isBusy: Boolean = false,
    /**
     * Seconds until Resend may be pressed. Inside its cooldown the server still
     * answers "sent" but sends no SMS, so an early resend would leave the user
     * waiting for a code that never comes (the web's resendIn, react ee74b672).
     */
    val resendIn: Int = 0,
    val message: String? = null,
    /** Set once the password is updated; the screen returns to the login. */
    val done: Boolean = false,
)

class ForgotPasswordViewModel(
    private val api: ReportApiService,
    /** The app's own strings, in the language the app is drawn in (resources stay out of the view model). */
    private val str: (Int) -> String = { "" },
) : ViewModel() {

    private val _uiState = MutableStateFlow(ForgotPasswordUiState())
    val uiState: StateFlow<ForgotPasswordUiState> = _uiState.asStateFlow()

    private var resendTimer: Job? = null

    private fun startResendCountdown(seconds: Int) {
        resendTimer?.cancel()
        _uiState.update { it.copy(resendIn = seconds) }
        resendTimer = viewModelScope.launch {
            while (_uiState.value.resendIn > 0) {
                delay(1_000)
                _uiState.update { it.copy(resendIn = (it.resendIn - 1).coerceAtLeast(0)) }
            }
        }
    }

    fun onMobile(v: String) = _uiState.update { it.copy(mobile = v.take(20)) }
    fun onOtp(v: String) = _uiState.update { it.copy(otp = v.filter { c -> c.isDigit() }.take(8)) }
    fun onPassword(v: String) = _uiState.update { it.copy(password = v) }
    fun onPasswordConfirm(v: String) = _uiState.update { it.copy(passwordConfirm = v) }

    /** Step 1 — the server answers the same for unknown numbers (no enumeration). */
    fun requestOtp() {
        val state = _uiState.value
        if (state.mobile.isBlank()) {
            _uiState.update { it.copy(message = str(R.string.forgot_err_mobile)) }
            return
        }
        if (state.isBusy) return
        _uiState.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            val result = post("forgot-password/request-otp", mapOf("mobile" to state.mobile.trim()))
            when (result) {
                is Resource.Success -> {
                    val wait = result.data.getAsJsonObject("data")
                        ?.get("resend_after_seconds")?.takeUnless { e -> e.isJsonNull }
                        ?.asString?.toIntOrNull()?.takeIf { it > 0 } ?: 60
                    startResendCountdown(wait)
                    _uiState.update {
                    it.copy(
                        isBusy = false,
                        step = ResetStep.VERIFY,
                        otp = "",
                        otpSessionId = result.data.getAsJsonObject("data")
                            ?.get("otp_session_id")?.takeUnless { e -> e.isJsonNull }?.asString.orEmpty(),
                        message = result.data.msg() ?: str(R.string.forgot_otp_sent_generic),
                    )
                    }
                }
                is Resource.Error -> _uiState.update { it.copy(isBusy = false, message = result.message) }
                Resource.Loading -> Unit
            }
        }
    }

    /** Step 2 — five tries, five minutes. */
    fun verifyOtp() {
        val state = _uiState.value
        if (state.otp.isBlank()) {
            _uiState.update { it.copy(message = str(R.string.forgot_err_otp)) }
            return
        }
        if (state.otpSessionId.isBlank()) {
            _uiState.update { it.copy(message = str(R.string.forgot_err_session), step = ResetStep.REQUEST) }
            return
        }
        if (state.isBusy) return
        _uiState.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            val result = post(
                "forgot-password/verify-otp",
                mapOf(
                    "mobile" to state.mobile.trim(),
                    "otp" to state.otp,
                    "otp_session_id" to state.otpSessionId,
                ),
            )
            when (result) {
                is Resource.Success -> {
                    val token = result.data.getAsJsonObject("data")
                        ?.get("reset_token")?.takeUnless { e -> e.isJsonNull }?.asString.orEmpty()
                    _uiState.update {
                        if (token.isBlank()) {
                            it.copy(isBusy = false, message = str(R.string.forgot_err_token))
                        } else {
                            it.copy(isBusy = false, step = ResetStep.RESET, resetToken = token)
                        }
                    }
                }
                is Resource.Error -> _uiState.update { it.copy(isBusy = false, message = result.message) }
                Resource.Loading -> Unit
            }
        }
    }

    /** Step 3 — minimum 8, both boxes must agree. */
    fun resetPassword() {
        val state = _uiState.value
        if (state.password.isBlank() || state.passwordConfirm.isBlank()) {
            _uiState.update { it.copy(message = str(R.string.forgot_err_both)) }
            return
        }
        if (state.password != state.passwordConfirm) {
            _uiState.update { it.copy(message = str(R.string.forgot_err_mismatch)) }
            return
        }
        if (state.isBusy) return
        _uiState.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            val result = post(
                "forgot-password/reset",
                mapOf(
                    "mobile" to state.mobile.trim(),
                    "reset_token" to state.resetToken,
                    "password" to state.password,
                    "password_confirmation" to state.passwordConfirm,
                ),
            )
            when (result) {
                is Resource.Success -> _uiState.update {
                    it.copy(isBusy = false, done = true, message = result.data.msg() ?: str(R.string.forgot_done))
                }
                is Resource.Error -> _uiState.update { it.copy(isBusy = false, message = result.message) }
                Resource.Loading -> Unit
            }
        }
    }

    fun changeMobile() = _uiState.update {
        it.copy(step = ResetStep.REQUEST, otp = "", otpSessionId = "", resetToken = "")
    }

    fun onMessageShown() = _uiState.update { it.copy(message = null) }

    private fun JsonObject.msg(): String? =
        get("message")?.takeUnless { it.isJsonNull }?.asString?.ifBlank { null }

    /** Public endpoints; errors carry `error.message` or field errors. */
    private suspend fun post(url: String, body: Map<String, Any>): Resource<JsonObject> =
        withContext(Dispatchers.IO) {
            try {
                val response = api.postAny(url, body)
                val json = response.body()?.takeIf { it.isJsonObject }?.asJsonObject
                    ?: response.errorBody()?.string()
                        ?.let { runCatching { com.google.gson.JsonParser.parseString(it) }.getOrNull() }
                        ?.takeIf { it.isJsonObject }?.asJsonObject
                    ?: return@withContext Resource.Error(str(R.string.forgot_err_server).replace("%1\$d", response.code().toString()))
                val success = json.get("success")?.takeUnless { it.isJsonNull }?.asBoolean
                if (success == true) return@withContext Resource.Success(json)
                // The web's extraction order: message → error.message → errors.
                val message = json.msg()
                    ?: json.getAsJsonObject("error")?.get("message")
                        ?.takeUnless { it.isJsonNull }?.asString?.ifBlank { null }
                    ?: json.getAsJsonObject("errors")?.entrySet()
                        ?.flatMap { (_, v) -> if (v.isJsonArray) v.asJsonArray.map { it.asString } else emptyList() }
                        ?.joinToString(" | ")?.ifBlank { null }
                Resource.Error(message ?: str(R.string.forgot_err_generic))
            } catch (e: java.io.IOException) {
                Resource.Error(str(R.string.forgot_err_network))
            } catch (e: Exception) {
                Resource.Error(str(R.string.forgot_err_unknown))
            }
        }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                ForgotPasswordViewModel(
                    api = ServiceLocator.provideReportApiService(appContext),
                    str = { id -> appContext.withAppLanguage().getString(id) },
                )
            }
        }
    }
}

/**
 * Password reset by OTP, in the login's own three steps: the number, the code
 * it was texted, and the new password.
 */
@Composable
fun ForgotPasswordScreen(
    onBackToLogin: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ForgotPasswordViewModel = viewModel(
        factory = ForgotPasswordViewModel.provideFactory(LocalContext.current)
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.onMessageShown()
    }
    LaunchedEffect(state.done) {
        if (state.done) onBackToLogin()
    }

    // The sign-in's frame: the step's title on the blue zone, its form on the sheet.
    AuthScaffold(
        snackbarHostState = snackbarHostState,
        modifier = modifier,
        hero = {
            AuthTitle(
                title = stringResource(R.string.forgot_title),
                subtitle = when (state.step) {
                    ResetStep.REQUEST -> stringResource(R.string.forgot_subtitle)
                    ResetStep.VERIFY -> stringResource(R.string.forgot_otp_sent, maskMobile(state.mobile))
                    ResetStep.RESET -> stringResource(R.string.forgot_min8)
                },
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.field)) {
            when (state.step) {
                ResetStep.REQUEST -> {
                    AppTextField(
                        value = state.mobile,
                        onValueChange = viewModel::onMobile,
                        label = "017********",
                        caption = stringResource(R.string.forgot_mobile),
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Done,
                        keyboardActions = KeyboardActions(onDone = { viewModel.requestOtp() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    PrimaryButton(
                        text = if (state.isBusy) stringResource(R.string.forgot_sending) else stringResource(R.string.forgot_send),
                        onClick = viewModel::requestOtp,
                        isLoading = state.isBusy,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                ResetStep.VERIFY -> {
                    AppTextField(
                        value = state.otp,
                        onValueChange = viewModel::onOtp,
                        label = stringResource(R.string.forgot_enter_otp),
                        caption = stringResource(R.string.forgot_otp),
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                        keyboardActions = KeyboardActions(onDone = { viewModel.verifyOtp() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    PrimaryButton(
                        text = if (state.isBusy) stringResource(R.string.forgot_verifying) else stringResource(R.string.forgot_verify),
                        onClick = viewModel::verifyOtp,
                        isLoading = state.isBusy,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LinkButton(
                        text = if (state.resendIn > 0) stringResource(R.string.forgot_resend_in, state.resendIn) else stringResource(R.string.forgot_resend),
                        onClick = viewModel::requestOtp,
                        enabled = !state.isBusy && state.resendIn == 0,
                    )
                    LinkButton(text = stringResource(R.string.forgot_change_mobile), onClick = viewModel::changeMobile, enabled = !state.isBusy)
                }
                ResetStep.RESET -> {
                    AppTextField(
                        value = state.password,
                        onValueChange = viewModel::onPassword,
                        label = stringResource(R.string.forgot_min8),
                        caption = stringResource(R.string.forgot_new_password),
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Next,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    AppTextField(
                        value = state.passwordConfirm,
                        onValueChange = viewModel::onPasswordConfirm,
                        label = stringResource(R.string.forgot_type_again),
                        caption = stringResource(R.string.forgot_confirm),
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                        keyboardActions = KeyboardActions(onDone = { viewModel.resetPassword() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    PrimaryButton(
                        text = if (state.isBusy) stringResource(R.string.forgot_updating) else stringResource(R.string.forgot_update),
                        onClick = viewModel::resetPassword,
                        isLoading = state.isBusy,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            LinkButton(text = stringResource(R.string.forgot_back), onClick = onBackToLogin, enabled = !state.isBusy)
        }
    }
}

/** All but the last four digits as *, as the web shows the number back. */
private fun maskMobile(mobile: String): String =
    if (mobile.length <= 4) mobile
    else "*".repeat(mobile.length - 4) + mobile.takeLast(4)
