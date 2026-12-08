package com.example.cashbookbd.ui.login

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cashbookbd.BuildConfig
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.AuthRepository
import com.example.cashbookbd.data.repository.LoginResult
import com.example.cashbookbd.data.repository.SessionRepository
import com.example.cashbookbd.di.ServiceLocator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Asks up to [tries] times, waiting [waitMs] (of the attempt, from 0) between
 * them, while [ask] fails with null. The first answer is final, an empty one too.
 */
internal suspend fun <T : Any> askUntilAnswered(
    tries: Int,
    waitMs: (Int) -> Long,
    ask: suspend () -> T?,
): T? {
    repeat(tries) { attempt ->
        ask()?.let { return it }
        if (attempt < tries - 1) kotlinx.coroutines.delay(waitMs(attempt))
    }
    return null
}

class LoginViewModel(
    private val authRepository: AuthRepository,
    private val sessionRepository: SessionRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(initialState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onIdentifierChange(value: String) {
        _uiState.update { it.copy(identifier = value, errorMessage = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, errorMessage = null) }
    }

    fun togglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun onRememberMeChange(value: Boolean) {
        _uiState.update { it.copy(rememberMe = value) }
    }

    /** Clears a shown error after the UI has consumed it (e.g. snackbar dismissed). */
    fun onErrorShown() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun login() {
        val state = _uiState.value
        if (!state.isSubmitEnabled) return

        signIn { authRepository.login(state.identifier, state.password, state.rememberMe) }
    }

    /** The staging demo cards under the form (web DemoLoginAccounts); empty off staging. */
    private val _demoCards = MutableStateFlow<List<com.example.cashbookbd.data.remote.dto.DemoCard>>(emptyList())
    val demoCards: StateFlow<List<com.example.cashbookbd.data.remote.dto.DemoCard>> = _demoCards.asStateFlow()

    private var demoCardsJob: kotlinx.coroutines.Job? = null

    init {
        loadDemoCards()
    }

    /**
     * Asks the current server for its demo cards. Called again when the server
     * changes: the list belongs to a server, so the old one's cards are dropped
     * at once and never shown (or missing) on the new one.
     */
    fun loadDemoCards() {
        demoCardsJob?.cancel()
        _demoCards.value = emptyList()
        // Asked again when the ask itself fails: right after a logout the first
        // request can die on a DNS blip, and one silent failure used to leave
        // the cards off until the app was restarted. Waits 2, 4, 6, 8 seconds.
        demoCardsJob = viewModelScope.launch {
            askUntilAnswered(tries = 5, waitMs = { 2_000L * (it + 1) }) { authRepository.demoCards() }
                ?.let { _demoCards.value = it }
        }
    }

    /** Signs in as a demo business; the server holds its login, so no fields are needed. */
    fun demoLogin(key: String) {
        if (_uiState.value.isLoading) return
        signIn { authRepository.demoLogin(key, _uiState.value.rememberMe) }
    }

    private fun signIn(call: suspend () -> LoginResult) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null, deviceLimit = null, deviceLimitError = null) }

        viewModelScope.launch {
            when (val result = call()) {
                is LoginResult.Success -> {
                    // Load the user's permissions before entering the app so menus
                    // and screens gate correctly. A settings failure here isn't fatal:
                    // the token is valid, so continue with no permissions (the user
                    // can still reach non-gated screens) and let boot/refresh retry.
                    // (An account with no company yet has no settings to load --
                    // the server would answer 409; the business form is already up.)
                    if (!result.data.needsBusiness) sessionRepository.refresh()
                    _uiState.update {
                        it.copy(isLoading = false, isLoginSuccessful = true)
                    }
                }

                // Plan device limit full — show the sign-out panel instead of an error.
                is LoginResult.Blocked -> _uiState.update {
                    it.copy(isLoading = false, deviceLimit = result.block)
                }

                is LoginResult.Failure -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = result.message)
                }

                // Google sign-in's answer only; a password login never gets it.
                is LoginResult.PasswordRequired -> _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    /** Signs a device out from the device-limit panel, then retries login (like the web). */
    fun releaseDevice(tokenId: Long) {
        val state = _uiState.value
        if (state.releasingDeviceId != null) return
        _uiState.update { it.copy(releasingDeviceId = tokenId, deviceLimitError = null) }
        viewModelScope.launch {
            when (val result = authRepository.releaseDeviceAtLogin(state.identifier, state.password, tokenId)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(releasingDeviceId = null) }
                    // A slot is free now — retry the login automatically.
                    login()
                }
                is Resource.Error -> _uiState.update {
                    it.copy(releasingDeviceId = null, deviceLimitError = result.message)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun dismissDeviceLimit() = _uiState.update { it.copy(deviceLimit = null, deviceLimitError = null) }

    companion object {
        // Login prefill comes from BuildConfig, which is sourced from
        // local.properties for debug and is always empty for release (see
        // app/build.gradle.kts). No credentials are hardcoded here, so nothing
        // sensitive ships in a built/installed app.
        private fun initialState(): LoginUiState {
            val identifier = BuildConfig.DEV_LOGIN_IDENTIFIER
            val password = BuildConfig.DEV_LOGIN_PASSWORD
            return if (identifier.isNotBlank() || password.isNotBlank()) {
                LoginUiState(identifier = identifier, password = password)
            } else {
                LoginUiState()
            }
        }

        /** Builds the ViewModel with its repository dependency resolved from the [ServiceLocator]. */
        fun provideFactory(context: Context) = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                LoginViewModel(
                    authRepository = ServiceLocator.provideAuthRepository(appContext),
                    sessionRepository = ServiceLocator.provideSessionRepository(appContext),
                )
            }
        }
    }
}
