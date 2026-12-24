package com.example.cashbookbd.ui.register

import com.example.cashbookbd.ui.components.PasswordToggle
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.components.AppTextField
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.R
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.cashbookbd.ui.components.FormFieldHeight
import com.example.cashbookbd.ui.components.FormFieldShape
import com.example.cashbookbd.core.NavigationLabels
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.login.AuthScaffold
import com.example.cashbookbd.ui.login.AuthTitle
import com.example.cashbookbd.ui.login.GoogleSignInButton
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SecondaryButton

/**
 * Public sign-up. The server says which one ([RegisterMode]): the new short
 * sign-up (mobile + password, then the SMS code; the business is asked for after
 * entering the app) or the long company form. One screen, two steps either way:
 * the form, then the OTP entry. On successful verification the token is already stored, so
 * [onRegistered] enters the app (dashboard) just like a fresh login;
 * [onBackToLogin] returns to the sign-in screen.
 */
@Composable
fun RegisterScreen(
    onRegistered: () -> Unit,
    onBackToLogin: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RegistrationViewModel = viewModel(
        factory = RegistrationViewModel.provideFactory(LocalContext.current),
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.isRegistered) {
        if (state.isRegistered) onRegistered()
    }
    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.onErrorShown()
        }
    }
    LaunchedEffect(state.infoMessage) {
        state.infoMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.onInfoShown()
        }
    }

    // The sign-in's frame: the step's title on the blue zone, its form on the sheet.
    AuthScaffold(
        snackbarHostState = snackbarHostState,
        modifier = modifier,
        hero = {
            when {
                state.mode == RegisterMode.CHECKING -> AuthTitle(title = stringResource(R.string.register_title), subtitle = stringResource(R.string.register_loading))

                state.mode == RegisterMode.SIGNUP -> when (state.step) {
                    RegisterStep.FORM -> AuthTitle(
                        title = stringResource(R.string.register_create),
                        subtitle = stringResource(R.string.register_create_sub),
                    )

                    RegisterStep.OTP -> AuthTitle(
                        title = stringResource(R.string.register_verify_title),
                        subtitle = stringResource(R.string.register_verify_sub),
                    )
                }

                else -> when (state.step) {
                RegisterStep.FORM -> AuthTitle(
                    title = stringResource(R.string.register_company_title),
                    subtitle = stringResource(R.string.register_company_sub),
                )

                RegisterStep.OTP -> AuthTitle(
                    title = stringResource(R.string.register_verify),
                    subtitle = stringResource(R.string.register_otp_sent, maskMobile(state.mobile)),
                )
                }
            }
        },
    ) {
        when {
            state.mode == RegisterMode.CHECKING -> LoadingState()

            state.mode == RegisterMode.SIGNUP && state.step == RegisterStep.FORM -> SignupForm(
                state = state,
                viewModel = viewModel,
                snackbarHostState = snackbarHostState,
                onSignedIn = onRegistered,
                onBackToLogin = onBackToLogin,
            )

            state.mode == RegisterMode.SIGNUP -> {
                // "Code sent to: *******1636" -- the label is translated, the number kept.
                Text(
                    text = stringResource(R.string.register_code_sent_to, maskMobile(state.mobileDigits)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                val wait = state.resendInSeconds
                OtpStep(
                    otp = state.otp,
                    isSubmitting = state.isSubmitting,
                    onOtp = viewModel::onOtp,
                    canVerify = state.canVerifyCode,
                    onVerify = viewModel::verifySignupCode,
                    resendText = if (wait > 0) {
                        stringResource(R.string.register_resend_in, wait)
                    } else {
                        stringResource(R.string.register_resend)
                    },
                    resendEnabled = wait == 0,
                    onResend = viewModel::sendSignupCode,
                    backText = stringResource(R.string.register_change_number),
                    onBack = viewModel::backToForm,
                )
            }

            state.step == RegisterStep.FORM -> RegistrationForm(
                state = state,
                viewModel = viewModel,
                onBackToLogin = onBackToLogin,
            )

            else -> OtpStep(
                otp = state.otp,
                isSubmitting = state.isSubmitting,
                onOtp = viewModel::onOtp,
                canVerify = state.canVerify,
                onVerify = viewModel::verifyOtp,
                resendText = stringResource(R.string.register_resend),
                resendEnabled = true,
                onResend = viewModel::resendOtp,
                backText = stringResource(R.string.register_back),
                onBack = viewModel::backToForm,
            )
        }
    }
}

/** The new short sign-up's first stage: the number and a password, then "Send Code". */
@Composable
private fun SignupForm(
    state: RegistrationUiState,
    viewModel: RegistrationViewModel,
    snackbarHostState: SnackbarHostState,
    onSignedIn: () -> Unit,
    onBackToLogin: () -> Unit,
) {
    val keyboard = LocalSoftwareKeyboardController.current

    Field(
        label = stringResource(R.string.register_mobile),
        value = state.mobile,
        onChange = viewModel::onMobile,
        enabled = !state.isSubmitting,
        keyboardType = KeyboardType.Phone,
        placeholder = "01XXXXXXXXX",
        error = if (state.mobileInvalid) stringResource(R.string.register_err_mobile) else null,
    )
    PasswordField(
        label = stringResource(R.string.register_password_min),
        value = state.password,
        onChange = viewModel::onPassword,
        visible = state.isPasswordVisible,
        onToggle = viewModel::togglePasswordVisibility,
        enabled = !state.isSubmitting,
        error = if (state.passwordTooShort) stringResource(R.string.register_min8) else null,
        imeAction = ImeAction.Done,
    )

    Spacer(Modifier.height(20.dp))

    PrimaryButton(
        text = stringResource(R.string.register_send_code),
        onClick = {
            keyboard?.hide()
            viewModel.sendSignupCode()
        },
        enabled = state.canSendCode,
        isLoading = state.isSubmitting,
        modifier = Modifier.fillMaxWidth(),
    )

    // Draws nothing where the server has no Google client id.
    GoogleSignInButton(
        snackbarHostState = snackbarHostState,
        onSignedIn = onSignedIn,
        enabled = !state.isSubmitting,
    )

    Spacer(Modifier.height(8.dp))

    SignInLink(enabled = !state.isSubmitting, onBackToLogin = onBackToLogin)
}

@Composable
private fun RegistrationForm(
    state: RegistrationUiState,
    viewModel: RegistrationViewModel,
    onBackToLogin: () -> Unit,
) {
    val keyboard = LocalSoftwareKeyboardController.current

    // The web registration page's walkthrough link — pre-login, so no
    // settings gate exists to consult; it simply always shows.
    val context = androidx.compose.ui.platform.LocalContext.current
    com.example.cashbookbd.ui.components.LinkButton(
        text = "▶ Watch the video tutorial",
        onClick = {
            com.example.cashbookbd.ui.components.openTutorialVideo(
                context,
                com.example.cashbookbd.ui.components.TutorialScreens.REGISTRATION_URL,
            )
        },
    )
    Spacer(Modifier.height(8.dp))

    Field(
        label = stringResource(R.string.register_company),
        value = state.companyName,
        onChange = viewModel::onCompanyName,
        enabled = !state.isSubmitting,
        placeholder = stringResource(R.string.register_company_hint),
    )
    Field(
        label = stringResource(R.string.register_user),
        value = state.userName,
        onChange = viewModel::onUserName,
        enabled = !state.isSubmitting,
        placeholder = stringResource(R.string.register_user_hint),
    )
    Field(
        label = stringResource(R.string.register_contact),
        value = state.contactPerson,
        onChange = viewModel::onContactPerson,
        enabled = !state.isSubmitting,
        placeholder = stringResource(R.string.register_user_hint),
    )
    Field(
        label = stringResource(R.string.register_mobile_short),
        value = state.mobile,
        onChange = viewModel::onMobile,
        enabled = !state.isSubmitting,
        keyboardType = KeyboardType.Phone,
        placeholder = "0171x-xxxxxx",
    )
    Field(
        label = stringResource(R.string.register_email),
        value = state.email,
        onChange = viewModel::onEmail,
        enabled = !state.isSubmitting,
        keyboardType = KeyboardType.Email,
        placeholder = stringResource(R.string.register_email_hint),
    )
    Field(
        label = stringResource(R.string.register_address),
        value = state.address,
        onChange = viewModel::onAddress,
        enabled = !state.isSubmitting,
        placeholder = stringResource(R.string.register_address_hint),
    )
    PasswordField(
        label = stringResource(R.string.register_password_min),
        value = state.password,
        onChange = viewModel::onPassword,
        visible = state.isPasswordVisible,
        onToggle = viewModel::togglePasswordVisibility,
        enabled = !state.isSubmitting,
        error = if (state.passwordTooShort) stringResource(R.string.register_min8) else null,
    )
    PasswordField(
        label = stringResource(R.string.register_confirm),
        value = state.confirmPassword,
        onChange = viewModel::onConfirmPassword,
        visible = state.isConfirmPasswordVisible,
        onToggle = viewModel::toggleConfirmPasswordVisibility,
        enabled = !state.isSubmitting,
        error = if (state.passwordMismatch) stringResource(R.string.register_err_mismatch) else null,
        imeAction = ImeAction.Done,
    )

    Spacer(Modifier.height(20.dp))

    PrimaryButton(
        text = stringResource(R.string.register_request_otp),
        onClick = {
            keyboard?.hide()
            viewModel.requestOtp()
        },
        enabled = state.canRequestOtp,
        isLoading = state.isSubmitting,
        modifier = Modifier.fillMaxWidth(),
    )

    Spacer(Modifier.height(8.dp))

    SignInLink(enabled = !state.isSubmitting, onBackToLogin = onBackToLogin)
}

/** "Already have an account? Sign In" -- the way back to the login screen, under either form. */
@Composable
private fun SignInLink(enabled: Boolean, onBackToLogin: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.register_have_account),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LinkButton(text = stringResource(R.string.register_sign_in), onClick = onBackToLogin, enabled = enabled)
    }
}

/** The code entry both registrations and the onboarding mobile step share; the caller says what verify, resend and back do. */
@Composable
internal fun OtpStep(
    otp: String,
    isSubmitting: Boolean,
    onOtp: (String) -> Unit,
    canVerify: Boolean,
    onVerify: () -> Unit,
    resendText: String,
    resendEnabled: Boolean,
    onResend: () -> Unit,
    backText: String,
    onBack: () -> Unit,
) {
    val keyboard = LocalSoftwareKeyboardController.current

    Text(
        text = stringResource(R.string.register_otp_code),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(8.dp))
    OtpInput(
        value = otp,
        onValueChange = onOtp,
        enabled = !isSubmitting,
        onFilled = {
            keyboard?.hide()
            onVerify()
        },
    )

    Spacer(Modifier.height(20.dp))

    PrimaryButton(
        text = stringResource(R.string.register_verify),
        onClick = {
            keyboard?.hide()
            onVerify()
        },
        icon = Icons.AutoMirrored.Filled.Send,
        enabled = canVerify,
        isLoading = isSubmitting,
        modifier = Modifier.fillMaxWidth(),
    )

    Spacer(Modifier.height(10.dp))

    SecondaryButton(
        text = resendText,
        onClick = {
            keyboard?.hide()
            onResend()
        },
        enabled = resendEnabled && !isSubmitting,
        modifier = Modifier.fillMaxWidth(),
    )

    Spacer(Modifier.height(4.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
    ) {
        LinkButton(
            text = backText,
            onClick = onBack,
            enabled = !isSubmitting,
        )
    }
}

/** The web's `*******1636`: everything but the last four digits masked. */
private fun maskMobile(mobile: String): String {
    val trimmed = mobile.trim()
    if (trimmed.length <= 4) return trimmed
    return "*".repeat(trimmed.length - 4) + trimmed.takeLast(4)
}

private const val OTP_LENGTH = 6

/**
 * Six boxes backed by one hidden field, matching the web. The real
 * [BasicTextField] captures the keyboard; the boxes are drawn in its
 * decoration, each showing its digit, with the next-to-fill box highlighted.
 * Fires [onFilled] once all six digits are entered.
 */
@Composable
private fun OtpInput(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    onFilled: () -> Unit,
) {
    BasicTextField(
        value = value,
        modifier = Modifier.fillMaxWidth(),
        onValueChange = { new ->
            val digits = new.filter(Char::isDigit).take(OTP_LENGTH)
            onValueChange(digits)
            if (digits.length == OTP_LENGTH) onFilled()
        },
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
        // The field itself is never shown — the decoration is the whole UI.
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = {
            // Boxes shrink to share the width on a narrow phone: six 46dp
            // boxes plus gaps (316dp) overflowed a 360dp screen's content area.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                repeat(OTP_LENGTH) { index ->
                    val digit = value.getOrNull(index)?.toString() ?: ""
                    val active = index == value.length
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .width(46.dp)
                            .height(FormFieldHeight)
                            // A field like the others: a soft fill, and the
                            // action ring on the box being typed into.
                            .background(MaterialTheme.appColors.fieldFill, FormFieldShape)
                            .then(
                                if (active) {
                                    Modifier.border(2.dp, MaterialTheme.appColors.action, FormFieldShape)
                                } else {
                                    Modifier
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = digit,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = AppFontWeight.SemiBold,
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    enabled: Boolean,
    keyboardType: KeyboardType = KeyboardType.Text,
    placeholder: String? = null,
    error: String? = null,
) {
    AppTextField(
        value = value,
        onValueChange = onChange,
        label = placeholder ?: stringResource(R.string.register_enter_field, label.lowercase()),
        caption = label,
        enabled = enabled,
        keyboardType = keyboardType,
        imeAction = ImeAction.Next,
        modifier = Modifier.fillMaxWidth(),
    )
    error?.let {
        Text(
            text = it,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.appColors.dangerText,
            modifier = Modifier.padding(start = 4.dp, top = 4.dp),
        )
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun PasswordField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    visible: Boolean,
    onToggle: () -> Unit,
    enabled: Boolean,
    error: String? = null,
    imeAction: ImeAction = ImeAction.Next,
) {
    AppTextField(
        value = value,
        onValueChange = onChange,
        label = stringResource(R.string.register_enter_password),
        caption = label,
        enabled = enabled,
        // The shared eye toggle, the same as the login screen's.
        trailingIcon = { PasswordToggle(visible, onToggle) },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardType = KeyboardType.Password,
        imeAction = imeAction,
        modifier = Modifier.fillMaxWidth(),
    )
    error?.let {
        Text(
            text = it,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.appColors.dangerText,
            modifier = Modifier.padding(start = 4.dp, top = 4.dp),
        )
    }
    Spacer(Modifier.height(12.dp))
}
