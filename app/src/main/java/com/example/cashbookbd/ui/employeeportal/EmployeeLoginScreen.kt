package com.example.cashbookbd.ui.employeeportal

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Business
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cashbookbd.R
import com.example.cashbookbd.core.ServerConfig
import com.example.cashbookbd.data.repository.EmployeePortalRepository
import com.example.cashbookbd.data.repository.EmployeePortalRepository.LoginOutcome
import com.example.cashbookbd.data.repository.PortalResult
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.FormMessage
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.customerportal.PasswordField
import com.example.cashbookbd.ui.customerportal.PortalMessage
import com.example.cashbookbd.ui.customerportal.problem
import com.example.cashbookbd.ui.login.AuthCardFields
import com.example.cashbookbd.ui.login.AuthScaffold
import com.example.cashbookbd.ui.login.AuthTitle
import com.example.cashbookbd.ui.login.LogoMark
import com.example.cashbookbd.ui.login.ServerSelectorDialog
import com.example.cashbookbd.ui.login.hiddenServerDoor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EmployeeLoginUiState(
    val login: String = "",
    val password: String = "",
    val companyCode: String = "",
    /** Shown once the server says this number is in more than one company. */
    val askCompany: Boolean = false,
    val isBusy: Boolean = false,
    val problem: PortalMessage? = null,
    val done: Boolean = false,
)

class EmployeeLoginViewModel(private val repository: EmployeePortalRepository) : ViewModel() {

    private val _state = MutableStateFlow(EmployeeLoginUiState())
    val state: StateFlow<EmployeeLoginUiState> = _state.asStateFlow()

    fun onCompanyChanged() = _state.update { it.copy(problem = null) }
    fun onLogin(v: String) = _state.update { it.copy(login = v.trim().take(30), problem = null) }
    fun onPassword(v: String) = _state.update { it.copy(password = v, problem = null) }
    fun onCompanyCode(v: String) = _state.update { it.copy(companyCode = v.filter(Char::isDigit).take(9), problem = null) }

    fun login() {
        val form = _state.value
        if (form.isBusy) return
        val server = ServerConfig.currentBaseUrl.takeUnless { ServerConfig.isCentral }
        val problem = when {
            server == null -> R.string.portal_need_company
            form.login.isBlank() -> R.string.emp_need_login
            form.password.isBlank() -> R.string.portal_need_password
            else -> null
        }
        if (server == null || problem != null) {
            _state.update { it.copy(problem = PortalMessage(problem)) }
            return
        }
        _state.update { it.copy(isBusy = true, problem = null) }
        viewModelScope.launch {
            val outcome = repository.login(server, form.login, form.password, form.companyCode.takeIf { form.askCompany })
            _state.update {
                when (outcome) {
                    LoginOutcome.Ok -> it.copy(isBusy = false, done = true)
                    is LoginOutcome.NeedsCompany -> it.copy(isBusy = false, askCompany = true, problem = PortalMessage(text = outcome.message))
                    is LoginOutcome.Failed -> it.copy(
                        isBusy = false,
                        problem = when (outcome.result) {
                            PortalResult.NoNetwork, PortalResult.BadAnswer -> PortalMessage(R.string.portal_company_unreachable)
                            else -> outcome.result.problem()
                        },
                    )
                }
            }
        }
    }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer { EmployeeLoginViewModel(ServiceLocator.provideEmployeePortalRepository(context.applicationContext)) }
        }
    }
}

/**
 * The employee's sign-in: card number or mobile number, and the password HR
 * handed over. As on the customer page, the company (server) is set by tapping
 * the logo five times.
 */
@Composable
fun EmployeeLoginScreen(
    onSignedIn: () -> Unit,
    onStaffLogin: () -> Unit,
    viewModel: EmployeeLoginViewModel = viewModel(factory = EmployeeLoginViewModel.provideFactory(LocalContext.current)),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(state.done) { if (state.done) onSignedIn() }
    val submit = { keyboard?.hide(); viewModel.login() }

    var choosingCompany by remember { mutableStateOf(false) }
    if (choosingCompany) {
        ServerSelectorDialog(onClose = { choosingCompany = false }, onServerChanged = viewModel::onCompanyChanged)
    }

    AuthScaffold(
        snackbarHostState = remember { SnackbarHostState() },
        hero = {
            LogoMark(Modifier.hiddenServerDoor { choosingCompany = true })
            Spacer(Modifier.height(16.dp))
            AuthTitle(stringResource(R.string.emp_login_title), stringResource(R.string.emp_login_subtitle))
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AuthCardFields {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppTextField(
                        value = state.login,
                        onValueChange = viewModel::onLogin,
                        label = "",
                        caption = stringResource(R.string.emp_login_id),
                        enabled = !state.isBusy,
                        leadingIcon = Icons.Filled.Badge,
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Next,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (state.askCompany) {
                        AppTextField(
                            value = state.companyCode,
                            onValueChange = viewModel::onCompanyCode,
                            label = "",
                            caption = stringResource(R.string.emp_company_code),
                            enabled = !state.isBusy,
                            leadingIcon = Icons.Filled.Business,
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    PasswordField(
                        value = state.password,
                        onValueChange = viewModel::onPassword,
                        caption = stringResource(R.string.login_password_caption),
                        enabled = !state.isBusy,
                        onDone = submit,
                    )
                }
            }
            Text(
                text = stringResource(R.string.emp_password_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FormMessage(state.problem?.asText(), isError = true)
            PrimaryButton(
                text = stringResource(R.string.login_button),
                onClick = submit,
                icon = Icons.AutoMirrored.Filled.Login,
                isLoading = state.isBusy,
                modifier = Modifier.fillMaxWidth(),
            )
            LinkButton(text = stringResource(R.string.portal_staff_login), onClick = onStaffLogin, enabled = !state.isBusy)
        }
    }
}
