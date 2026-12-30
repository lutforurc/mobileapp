package com.example.cashbookbd.ui.customerportal

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.R
import com.example.cashbookbd.ui.components.FormMessage
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.login.AuthCardFields
import com.example.cashbookbd.ui.login.AuthScaffold
import com.example.cashbookbd.ui.login.AuthTitle

/** The server's own minimum (CustomerAuthController::changePassword). */
private const val MIN_PASSWORD = 8

/**
 * A new password for the customer. [forced] on the first sign-in, where the
 * password is still their mobile number: the old one is not asked for again and
 * the only other way out is to sign out.
 */
@Composable
internal fun CustomerPasswordScreen(
    forced: Boolean,
    isBusy: Boolean,
    serverProblem: PortalMessage?,
    onSave: (current: String?, new: String, confirm: String) -> Unit,
    onLeave: () -> Unit,
    /** The first-login line; the employee app's password came from HR, not the mobile number. */
    @androidx.annotation.StringRes forcedHint: Int = R.string.portal_password_forced,
) {
    var current by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf<Int?>(null) }
    if (!forced) BackHandler(onBack = onLeave)

    val save = {
        problem = when {
            !forced && current.isBlank() -> R.string.portal_need_current_password
            new.length < MIN_PASSWORD -> R.string.portal_password_short
            new != confirm -> R.string.portal_password_mismatch
            else -> null
        }
        if (problem == null && !isBusy) onSave(if (forced) null else current, new, confirm)
    }

    AuthScaffold(
        snackbarHostState = remember { SnackbarHostState() },
        hero = {
            AuthTitle(
                stringResource(R.string.portal_change_password),
                stringResource(if (forced) forcedHint else R.string.portal_password_short),
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AuthCardFields {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!forced) {
                        PasswordField(current, { current = it; problem = null }, stringResource(R.string.portal_current_password), !isBusy)
                    }
                    PasswordField(new, { new = it; problem = null }, stringResource(R.string.portal_new_password), !isBusy)
                    PasswordField(confirm, { confirm = it; problem = null }, stringResource(R.string.portal_confirm_password), !isBusy, save)
                }
            }
            FormMessage(problem?.let { stringResource(it) } ?: serverProblem?.asText(), isError = true)
            PrimaryButton(
                text = stringResource(R.string.portal_save_password),
                onClick = save,
                isLoading = isBusy,
                modifier = Modifier.fillMaxWidth(),
            )
            LinkButton(
                text = stringResource(if (forced) R.string.login_sign_out else R.string.server_cancel),
                onClick = onLeave,
                enabled = !isBusy,
            )
        }
    }
}
