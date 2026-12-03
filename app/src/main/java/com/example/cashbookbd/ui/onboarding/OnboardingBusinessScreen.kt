package com.example.cashbookbd.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cashbookbd.core.KnownLabels
import com.example.cashbookbd.core.LocalDigits
import com.example.cashbookbd.core.NavigationLabels
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.remote.BusinessRequiredSignal
import com.example.cashbookbd.data.remote.SessionExpiredSignal
import com.example.cashbookbd.data.remote.dto.OnboardingBusinessRequest
import com.example.cashbookbd.data.repository.OnboardingRepository
import com.example.cashbookbd.data.repository.OnboardingStart
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.AppLoader
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.ErrorState
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.login.AuthScaffold
import com.example.cashbookbd.ui.login.AuthTitle
import com.example.cashbookbd.ui.register.OtpStep
import com.example.cashbookbd.ui.register.RegistrationUiState
import com.example.cashbookbd.ui.reports.model.SelectorOption
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val COMPANY_NAME_MAX = 100
private const val ADDRESS_MAX = 250
private const val USER_NAME_MAX = 255

/**
 * Shows [content] -- the whole app -- unless the signed-in account has no
 * company yet; then the business form and nothing else, because the server
 * would refuse every call the dashboard shell makes (409 / 10040).
 *
 * Leaving the form (business made, or Log Out) clears [BusinessRequiredSignal];
 * [content] is then composed afresh, so AppNavigation starts over from the
 * stored token: HOME after a set-up, LOGIN after a logout.
 */
@Composable
fun BusinessRequiredGate(content: @Composable () -> Unit) {
    val required by BusinessRequiredSignal.required.collectAsStateWithLifecycle()
    if (required) OnboardingBusinessScreen() else content()
}

@Composable
private fun OnboardingBusinessScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { ServiceLocator.provideOnboardingRepository(context) }
    val auth = remember { ServiceLocator.provideAuthRepository(context) }
    val session = remember { ServiceLocator.provideSessionRepository(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val keyboard = LocalSoftwareKeyboardController.current

    var start by remember { mutableStateOf<Resource<OnboardingStart>>(Resource.Loading) }
    var attempt by remember { mutableIntStateOf(0) }
    var submitting by remember { mutableStateOf(false) }

    var userName by rememberSaveable { mutableStateOf("") }
    var companyName by rememberSaveable { mutableStateOf("") }
    var businessTypeId by rememberSaveable { mutableStateOf<String?>(null) }
    var address by rememberSaveable { mutableStateOf("") }
    // An account that came in through Google has no number: one is verified first.
    var mobileVerified by remember { mutableStateOf(false) }

    // What a fresh login does before entering: load settings/permissions (a
    // failure is not fatal -- AppNavigation's own boot refresh retries), then
    // let the app back in.
    val enterApp: suspend () -> Unit = {
        session.refresh()
        BusinessRequiredSignal.clear()
    }

    LaunchedEffect(attempt) {
        start = Resource.Loading
        val result = repository.start()
        if (result is Resource.Success && !result.data.needsBusiness) enterApp() else start = result
    }

    // AppNavigation is not on screen to handle a 401; logout() clears the
    // signal too, which is what brings the login screen back.
    val expired by SessionExpiredSignal.expired.collectAsStateWithLifecycle()
    LaunchedEffect(expired) { if (expired) auth.logout() }

    AuthScaffold(
        snackbarHostState = snackbarHostState,
        hero = {
            AuthTitle(
                title = "Set up your business",
                subtitle = "One short form and you are ready to start.",
            )
        },
    ) {
        when (val state = start) {
            Resource.Loading -> Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), Alignment.Center) {
                AppLoader()
            }

            is Resource.Error -> ErrorState(text = state.message, onRetry = { attempt++ })

            is Resource.Success -> {
                val account = state.data
                val bangla = LocalDigits.isBangla
                val options = remember(account, bangla) {
                    account.businessTypes.map { type ->
                        SelectorOption(
                            id = type.id.toString(),
                            // The row's own local name wins; else the app's fixed table.
                            label = type.nameLocal?.takeIf { bangla && it.isNotBlank() }
                                ?: KnownLabels.of(type.name),
                        )
                    }
                }

                if (account.needsMobile && !mobileVerified) {
                    MobileVerifyStep(
                        repository = repository,
                        snackbarHostState = snackbarHostState,
                        onVerified = { mobileVerified = true },
                    )
                } else {
                if (account.askName) {
                    AppTextField(
                        value = userName,
                        onValueChange = { userName = it.take(USER_NAME_MAX) },
                        label = "Your Name",
                        enabled = !submitting,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                }
                AppTextField(
                    value = companyName,
                    onValueChange = { companyName = it.take(COMPANY_NAME_MAX) },
                    label = "Business / Company Name",
                    enabled = !submitting,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                AppSelectDropdown(
                    label = "Business Type",
                    options = options,
                    selected = options.firstOrNull { it.id == businessTypeId },
                    onSelected = { businessTypeId = it.id },
                    enabled = !submitting,
                    placeholder = "Select Business Type",
                )
                Spacer(Modifier.height(12.dp))
                AppTextField(
                    value = address,
                    onValueChange = { address = it.take(ADDRESS_MAX) },
                    label = "Address",
                    enabled = !submitting,
                    imeAction = ImeAction.Done,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(20.dp))

                PrimaryButton(
                    text = "Start Using CashBookBD",
                    onClick = {
                        keyboard?.hide()
                        val typeId = businessTypeId?.toLongOrNull()
                        val complete = (!account.askName || userName.isNotBlank()) &&
                            companyName.isNotBlank() && address.isNotBlank()
                        scope.launch {
                            if (!complete || typeId == null) {
                                snackbarHostState.showSnackbar(
                                    NavigationLabels.of("Please fill in all the fields."),
                                )
                                return@launch
                            }
                            submitting = true
                            val result = repository.createBusiness(
                                OnboardingBusinessRequest(
                                    userName = userName.trim().takeIf { account.askName },
                                    companyName = companyName.trim(),
                                    address = address.trim(),
                                    businessTypeId = typeId,
                                ),
                            )
                            if (result is Resource.Success) {
                                enterApp() // the gate takes this screen away
                            } else {
                                submitting = false
                                (result as? Resource.Error)?.let { snackbarHostState.showSnackbar(it.message) }
                            }
                        }
                    },
                    enabled = !submitting,
                    isLoading = submitting,
                    modifier = Modifier.fillMaxWidth(),
                )
                }

                if (account.signedInAs.isNotBlank()) {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "${NavigationLabels.of("Signed in as")} ${account.signedInAs}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            LinkButton(text = "Log Out", onClick = { auth.logout() }, enabled = !submitting)
        }
    }
}

/**
 * Shown in place of the business form to an account without a mobile number
 * (Google sign-in): number -> one SMS code -> the number is on the account.
 * A port of the web's OnboardingMobileStep; the code entry is the sign-up's.
 */
@Composable
private fun MobileVerifyStep(
    repository: OnboardingRepository,
    snackbarHostState: SnackbarHostState,
    onVerified: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    var mobile by rememberSaveable { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }
    var sessionId by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var wait by remember { mutableIntStateOf(0) }

    LaunchedEffect(wait) {
        if (wait > 0) {
            delay(1_000)
            wait--
        }
    }

    // The sign-up form's own rule for a Bangladeshi number, and its digits-only form.
    val number = RegistrationUiState(mobile = mobile)

    val requestCode: () -> Unit = {
        keyboard?.hide()
        scope.launch {
            if (busy) return@launch
            if (!number.mobileValid) {
                snackbarHostState.showSnackbar(NavigationLabels.of("Enter a valid mobile number."))
                return@launch
            }
            busy = true
            val result = repository.requestMobileOtp(number.mobileDigits)
            busy = false
            when (result) {
                is Resource.Success -> {
                    sessionId = result.data.otpSessionId
                    otp = ""
                    wait = result.data.resendAfterSeconds
                }
                is Resource.Error -> snackbarHostState.showSnackbar(result.message)
                Resource.Loading -> Unit
            }
        }
    }

    if (sessionId.isEmpty()) {
        Text(
            text = "Verify your mobile number first.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        AppTextField(
            value = mobile,
            onValueChange = { mobile = it },
            label = "01XXXXXXXXX",
            caption = "Mobile Number",
            enabled = !busy,
            keyboardType = KeyboardType.Phone,
            imeAction = ImeAction.Done,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(20.dp))
        PrimaryButton(
            text = "Send Code",
            onClick = requestCode,
            enabled = !busy && mobile.isNotBlank(),
            isLoading = busy,
            modifier = Modifier.fillMaxWidth(),
        )
        return
    }

    Text(
        text = "Code sent to: ${number.mobileDigits}",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(12.dp))
    OtpStep(
        otp = otp,
        isSubmitting = busy,
        onOtp = { otp = it },
        canVerify = !busy && otp.length == RegistrationUiState.SIGNUP_OTP_LENGTH,
        onVerify = {
            scope.launch {
                if (busy || otp.length != RegistrationUiState.SIGNUP_OTP_LENGTH) return@launch
                busy = true
                val result = repository.verifyMobileOtp(sessionId, otp)
                busy = false
                when (result) {
                    is Resource.Success -> onVerified() // the business form takes this step's place
                    is Resource.Error -> snackbarHostState.showSnackbar(result.message)
                    Resource.Loading -> Unit
                }
            }
        },
        resendText = if (wait > 0) {
            NavigationLabels.of("Send again in {n} s").replace("{n}", wait.toString())
        } else {
            "Resend OTP"
        },
        resendEnabled = wait == 0,
        onResend = requestCode,
        backText = "Change number",
        onBack = {
            sessionId = ""
            otp = ""
        },
    )
}
