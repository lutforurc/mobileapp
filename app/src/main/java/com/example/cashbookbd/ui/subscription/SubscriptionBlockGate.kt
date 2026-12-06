package com.example.cashbookbd.ui.subscription

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.cashbookbd.R
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.remote.SubscriptionBlockSignal
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.Text
import kotlinx.coroutines.launch

/**
 * Shows [content] until the API says this company's subscription is over, and
 * [SubscriptionBlockedScreen] from then on.
 *
 * The signal is raised by SubscriptionBlockInterceptor on the first 403 with
 * error code 10031 -- so the app keeps working normally right up to the moment
 * the server first refuses it, which is exactly when the grace window closes.
 *
 * From the blocked screen the user can open the payment form (plans + submit
 * payment) and nothing else: no drawer, no other menu -- the web's
 * Subscription Expired page with its payment pages. Every call that form makes
 * (`subscription/plans`, `subscription/current`, `subscription/manual-payment`)
 * is on the API's always-allowed list, so submitting never re-raises the block.
 *
 * ⚠️ Retry asks `subscription/current`, not some ordinary screen's endpoint.
 * That route is on the API's always-allowed list, so it answers even to a
 * blocked company and can report `access_state` honestly. Clearing the flag and
 * hoping the next call succeeds would instead put the user back into an app
 * that fails everywhere and re-raises the block a second later.
 */
@Composable
fun SubscriptionBlockGate(content: @Composable () -> Unit) {
    val blocked by SubscriptionBlockSignal.blocked.collectAsStateWithLifecycle()
    val block = blocked

    if (block == null) {
        content()
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { ServiceLocator.provideSubscriptionRepository(context) }
    val auth = remember { ServiceLocator.provideAuthRepository(context) }
    var retrying by remember { mutableStateOf(false) }
    var paying by remember { mutableStateOf(false) }
    // The server's answer to a submitted payment, shown on the blocked screen.
    var submitted by remember { mutableStateOf<String?>(null) }

    if (paying) {
        BlockedPaymentSubmit(
            onBack = { paying = false },
            onSubmitted = { message -> submitted = message; paying = false },
            onLogout = { auth.logout() },
        )
        return
    }

    SubscriptionBlockedScreen(
        block = block,
        isRetrying = retrying,
        submittedMessage = submitted,
        onPay = { paying = true },
        onRetry = {
            if (!retrying) {
                retrying = true
                scope.launch {
                    val result = repository.getCurrent()
                    // Only a subscription the server itself now calls unblocked
                    // takes the screen down. Anything else -- an error, no
                    // connection, still blocked -- leaves it up, because the
                    // one thing worse than this screen is letting somebody back
                    // into an app where nothing will save.
                    if (result is Resource.Success && result.data?.accessState?.let { it != "blocked" } == true) {
                        SubscriptionBlockSignal.clear()
                    }
                    retrying = false
                }
            }
        },
        onLogout = {
            // logout() clears the signal itself, which is what returns the app
            // to the login screen rather than leaving this over the top of it.
            auth.logout()
        },
    )
}

/** The payment form with only a back arrow above it -- no app shell, no menu. */
@Composable
private fun BlockedPaymentSubmit(
    onBack: () -> Unit,
    onSubmitted: (String) -> Unit,
    onLogout: () -> Unit,
    viewModel: PaymentSubmitViewModel = viewModel(
        factory = PaymentSubmitViewModel.provideFactory(LocalContext.current),
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    BackHandler(onBack = onBack)

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }
    LaunchedEffect(state.error) {
        val message = state.error ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.onErrorShown()
    }
    LaunchedEffect(state.submittedMessage) {
        val message = state.submittedMessage ?: return@LaunchedEffect
        viewModel.onSubmittedHandled()
        onSubmitted(message)
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.subscription_blocked_back),
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    stringResource(R.string.subscription_blocked_pay_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            PaymentSubmitContent(viewModel, snackbarHostState)
        }
    }
}
