package com.example.cashbookbd.ui.customerportal

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cashbookbd.R
import com.example.cashbookbd.core.ServerConfig
import com.example.cashbookbd.core.toLocalMobile
import com.example.cashbookbd.data.repository.CustomerPortalRepository
import com.example.cashbookbd.data.repository.PortalResult
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.FormMessage
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PasswordToggle
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.Text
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

/** A sentence for the customer: one of the app's own, or the server's word for word. */
data class PortalMessage(@param:StringRes val res: Int? = null, val text: String = "") {
    @Composable
    fun asText(): String = res?.let { stringResource(it) } ?: text
}

/** Why a call did not come to anything, in words; null for a success. */
internal fun PortalResult<*>.problem(): PortalMessage? = when (this) {
    is PortalResult.Ok -> null
    is PortalResult.Refused -> PortalMessage(text = message)
    PortalResult.Expired -> PortalMessage(R.string.portal_session_expired)
    PortalResult.NoNetwork -> PortalMessage(R.string.portal_no_network)
    PortalResult.BadAnswer -> PortalMessage(R.string.portal_bad_answer)
}

data class CustomerLoginUiState(
    val mobile: String = "",
    val password: String = "",
    val isBusy: Boolean = false,
    val problem: PortalMessage? = null,
    val done: Boolean = false,
)

class CustomerLoginViewModel(private val repository: CustomerPortalRepository) : ViewModel() {

    private val _state = MutableStateFlow(CustomerLoginUiState())
    val state: StateFlow<CustomerLoginUiState> = _state.asStateFlow()

    fun onCompanyChanged() = _state.update { it.copy(problem = null) }
    fun onMobile(v: String) = _state.update { it.copy(mobile = v.take(24), problem = null) }
    fun onPassword(v: String) = _state.update { it.copy(password = v, problem = null) }

    fun login() {
        val form = _state.value
        if (form.isBusy) return
        // The central server holds no company's customers: the company was never set.
        val server = ServerConfig.currentBaseUrl.takeUnless { ServerConfig.isCentral }
        val mobile = toLocalMobile(form.mobile)
        val problem = when {
            server == null -> R.string.portal_need_company
            mobile.isBlank() -> R.string.portal_need_mobile
            form.password.isBlank() -> R.string.portal_need_password
            else -> null
        }
        if (server == null || problem != null) {
            _state.update { it.copy(problem = PortalMessage(problem)) }
            return
        }
        _state.update { it.copy(isBusy = true, problem = null) }
        viewModelScope.launch {
            val result = repository.login(server, mobile, form.password)
            _state.update {
                it.copy(
                    isBusy = false,
                    done = result is PortalResult.Ok,
                    problem = when (result) {
                        // A wrong company code looks exactly like these two.
                        PortalResult.NoNetwork, PortalResult.BadAnswer -> PortalMessage(R.string.portal_company_unreachable)
                        else -> result.problem()
                    },
                )
            }
        }
    }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer { CustomerLoginViewModel(ServiceLocator.provideCustomerPortalRepository(context.applicationContext)) }
        }
    }
}

/**
 * The customer's sign-in, in the staff page's frame. The company code is not on
 * the page (owner, 2026-12-22): the shop tells its customer to tap the logo five
 * times and type it, as on the staff page.
 */
@Composable
fun CustomerLoginScreen(
    onSignedIn: () -> Unit,
    onStaffLogin: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CustomerLoginViewModel = viewModel(factory = CustomerLoginViewModel.provideFactory(LocalContext.current)),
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
        modifier = modifier,
        hero = {
            LogoMark(Modifier.hiddenServerDoor { choosingCompany = true })
            Spacer(Modifier.height(16.dp))
            AuthTitle(stringResource(R.string.portal_login_title), stringResource(R.string.portal_login_subtitle))
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AuthCardFields {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppTextField(
                        value = state.mobile,
                        onValueChange = viewModel::onMobile,
                        label = "01XXXXXXXXX",
                        caption = stringResource(R.string.portal_mobile),
                        enabled = !state.isBusy,
                        leadingIcon = Icons.Filled.PhoneAndroid,
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Next,
                        modifier = Modifier.fillMaxWidth(),
                    )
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
                text = stringResource(R.string.portal_password_hint),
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

/** A password box with its own show/hide eye. [onDone] makes it the form's last field. */
@Composable
internal fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    caption: String,
    enabled: Boolean,
    onDone: (() -> Unit)? = null,
) {
    var visible by remember { mutableStateOf(false) }
    AppTextField(
        value = value,
        onValueChange = onValueChange,
        label = "",
        caption = caption,
        enabled = enabled,
        leadingIcon = Icons.Filled.Lock,
        trailingIcon = { PasswordToggle(visible) { visible = !visible } },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardType = KeyboardType.Password,
        imeAction = if (onDone != null) ImeAction.Done else ImeAction.Next,
        keyboardActions = if (onDone != null) KeyboardActions(onDone = { onDone() }) else KeyboardActions.Default,
        modifier = Modifier.fillMaxWidth(),
    )
}
