package com.example.cashbookbd.ui.login

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.example.cashbookbd.R
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.cashbookbd.core.NavigationLabels
import com.example.cashbookbd.data.repository.DeviceLimitBlock
import com.example.cashbookbd.data.repository.LoginResult
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.AppDialog
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.Text
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * "Continue with Google", for under the sign-in and sign-up forms -- a port of
 * the web's GoogleSignInButton. Draws nothing until `auth/google/config` has
 * answered with a client id (off on this server, or the question failed: no button).
 *
 * Tap -> Google's account picker (Credential Manager) -> the id token goes to
 * `auth/google`, whose answer is a login's: [onSignedIn] is the host screen's
 * own "entered the app". Two refusals are handled here: the account's password
 * asked once (a dialog), and the plan's device limit (the login screen's panel).
 */
@Composable
fun GoogleSignInButton(
    snackbarHostState: SnackbarHostState,
    onSignedIn: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    rememberMe: Boolean = true,
    text: String = "Continue with Google",
    // A second button sharing the row (the web sign-in's "New Company"); it is
    // drawn even where Google is off, then alone across the row.
    beside: (@Composable RowScope.() -> Unit)? = null,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    val auth = remember { ServiceLocator.provideAuthRepository(context) }
    val session = remember { ServiceLocator.provideSessionRepository(context) }

    val clientId by produceState<String?>(initialValue = null) { value = auth.googleClientId() }
    if (clientId == null && beside == null) return

    var idToken by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    // The password dialog: the account's email while it is up, and what went wrong last time.
    var askEmail by remember { mutableStateOf<String?>(null) }
    var askError by remember { mutableStateOf<String?>(null) }
    var password by remember { mutableStateOf("") }
    var block by remember { mutableStateOf<DeviceLimitBlock?>(null) }
    var releasingId by remember { mutableStateOf<Long?>(null) }

    // Sends what is held: the id token, the password once one was asked for, and
    // (from the device panel) the device to sign out first.
    fun send(releaseTokenId: Long? = null) {
        busy = true
        releasingId = releaseTokenId
        askError = null
        scope.launch {
            val result = auth.googleLogin(idToken, password.ifEmpty { null }, releaseTokenId, rememberMe)
            releasingId = null
            when (result) {
                is LoginResult.Success -> {
                    // As the password login does: permissions before entering; an
                    // account with no company has none to load. `busy` stays set.
                    if (!result.data.needsBusiness) session.refresh()
                    onSignedIn()
                }

                is LoginResult.Blocked -> {
                    busy = false
                    askEmail = null
                    block = result.block
                }

                is LoginResult.PasswordRequired -> {
                    busy = false
                    block = null
                    askEmail = result.email ?: askEmail.orEmpty()
                    askError = result.error
                }

                is LoginResult.Failure -> {
                    busy = false
                    // A dialog is its own window: a snackbar would sit behind it.
                    if (askEmail != null) askError = result.message
                    else snackbarHostState.showSnackbar(result.message)
                }
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        clientId?.let { serverClientId ->
        SecondaryButton(
            text = text,
            onClick = {
                val host = activity ?: return@SecondaryButton
                busy = true
                scope.launch {
                    try {
                        val request = GetCredentialRequest.Builder()
                            .addCredentialOption(GetSignInWithGoogleOption.Builder(serverClientId).build())
                            .build()
                        val credential = CredentialManager.create(host).getCredential(host, request).credential
                        idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: GetCredentialCancellationException) {
                        // The person closed the picker: nothing to say.
                        busy = false
                        return@launch
                    } catch (e: Exception) {
                        busy = false
                        snackbarHostState.showSnackbar(
                            NavigationLabels.of(
                                if (e is NoCredentialException) "No Google account found on this phone."
                                else "Google sign-in failed. Please try again.",
                            ),
                        )
                        return@launch
                    }
                    password = ""
                    block = null
                    send()
                }
            },
            enabled = enabled && !busy,
            isLoading = busy && askEmail == null && releasingId == null,
            logo = painterResource(R.drawable.ic_google),
            modifier = Modifier.weight(1f),
        )
        }
        beside?.invoke(this)
        }

        block?.let {
            Spacer(Modifier.height(8.dp))
            DeviceLimitPanel(
                block = it,
                releasingId = releasingId,
                error = null,
                onSignOut = { id -> send(releaseTokenId = id) },
                onDismiss = { block = null },
            )
        }
    }

    askEmail?.let { email ->
        AppDialog(
            title = "Connect with Google",
            confirmText = "Continue",
            onConfirm = { send() },
            onDismiss = {
                askEmail = null
                askError = null
                password = ""
            },
            isLoading = busy,
            confirmEnabled = password.isNotEmpty(),
            dismissOnOutside = false,
            // Same look as the Change server dialog: the field stands out on the
            // tinted sheet instead of melting into a white one.
            sheetStyle = true,
        ) {
            Column {
                Text(
                    text = NavigationLabels.of(
                        "An account already uses {email}. Enter that account's password once to continue with Google.",
                    ).replace("{email}", email),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                AppTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = "Account password",
                    enabled = !busy,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                    modifier = Modifier.fillMaxWidth(),
                )
                askError?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
