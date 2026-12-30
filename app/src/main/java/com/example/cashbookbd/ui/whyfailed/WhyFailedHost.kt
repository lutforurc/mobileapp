package com.example.cashbookbd.ui.whyfailed

import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.cashbookbd.BuildConfig
import com.example.cashbookbd.R
import com.example.cashbookbd.core.LocalDigits
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.WhyFailedCatalogue
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.remote.Refusal
import com.example.cashbookbd.data.remote.RefusalContext
import com.example.cashbookbd.di.ServiceLocator
import com.google.gson.JsonObject
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The one place the "Why did this fail?" button lives. RefusalInterceptor notes
 * every refusal the server sends to a signed-in call; for [RefusalContext.FRESH_MS]
 * of it a small bar sits at the bottom of the app (over whichever screen showed
 * the message), and its button opens the explanation. No screen is edited.
 * Hidden when nobody is signed in. Explains only; never changes data.
 */
@Composable
fun WhyFailedHost(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val tokens = remember { ServiceLocator.provideTokenManager(context) }
    val latest by RefusalContext.latest.collectAsStateWithLifecycle()
    var barFor by remember { mutableStateOf<Long?>(null) }
    var open by remember { mutableStateOf<Refusal?>(null) }

    LaunchedEffect(latest) {
        val r = latest ?: return@LaunchedEffect
        barFor = r.at
        delay(BAR_MS)
        if (barFor == r.at) barFor = null
    }

    Box(Modifier.fillMaxSize()) {
        content()
        val shown = latest?.takeIf { it.at == barFor && tokens.isLoggedIn() }
        if (shown != null && open == null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 72.dp),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.inverseSurface,
                shadowElevation = 6.dp,
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Text(
                        shown.message,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 3,
                    )
                    TextButton(onClick = { open = shown; barFor = null }) {
                        Text(stringResource(R.string.why_failed_button), color = MaterialTheme.colorScheme.inversePrimary)
                    }
                }
            }
        }
        open?.let { WhyFailedDialog(it, onClose = { open = null }) }
    }
}

private const val BAR_MS = 8_000L

private enum class Send { IDLE, SENDING, SENT, FAILED }

@Composable
private fun WhyFailedDialog(refusal: Refusal, onClose: () -> Unit) {
    val context = LocalContext.current
    val webApi = remember { ServiceLocator.provideWebApi(context) }
    val scope = rememberCoroutineScope()
    val bangla = LocalDigits.isBangla
    val explained = remember(refusal) { WhyFailedCatalogue.explain(refusal.message) }
    var formOpen by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var send by remember { mutableStateOf(Send.IDLE) }
    var mine by remember { mutableStateOf<List<JsonObject>?>(null) }
    var mineLoading by remember { mutableStateOf(false) }
    var mineFailed by remember { mutableStateOf(false) }
    val showForm = explained == null || formOpen

    AlertDialog(

        // Every pop-up the screen's full width, square (owner, 30 Dec 2026).

        properties = DialogProperties(usePlatformDefaultWidth = false),

        shape = RectangleShape,

        modifier = Modifier.fillMaxWidth(),
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.why_failed_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Label(stringResource(R.string.why_failed_server_said))
                Text(refusal.message, style = MaterialTheme.typography.bodyMedium)
                if (explained != null) {
                    Label(stringResource(R.string.why_failed_reason))
                    Text(explained.pick(bangla))
                    Label(stringResource(R.string.why_failed_fix))
                    Text(explained.fix.pick(bangla))
                } else {
                    Text(stringResource(R.string.why_failed_unknown))
                }
                if (showForm && send != Send.SENT) {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(1000) },
                        label = { Text(stringResource(R.string.why_failed_note_label)) },
                        placeholder = { Text(stringResource(R.string.why_failed_note_hint)) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(stringResource(R.string.why_failed_send_note), style = MaterialTheme.typography.bodySmall)
                }
                if (send == Send.SENT) Text(stringResource(R.string.why_failed_sent), color = MaterialTheme.colorScheme.primary)
                if (send == Send.FAILED) Text(stringResource(R.string.why_failed_send_failed), color = MaterialTheme.colorScheme.error)
                if (mineFailed) Text(stringResource(R.string.why_failed_mine_failed), color = MaterialTheme.colorScheme.error)
                mine?.let { list ->
                    Label(stringResource(R.string.why_failed_my_reports))
                    if (list.isEmpty()) Text(stringResource(R.string.why_failed_no_reports))
                    list.forEach { one ->
                        Column {
                            Text(one.jStr("message"), style = MaterialTheme.typography.bodyMedium)
                            Text(statusLabel(one.jStr("status")), style = MaterialTheme.typography.bodySmall)
                            one.jStr("reply").takeIf { it.isNotBlank() }?.let {
                                Text(stringResource(R.string.why_failed_owner_reply) + ": " + it, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row2 {
                if (send == Send.SENT && mine == null) {
                    TextButton(enabled = !mineLoading, onClick = {
                        mineLoading = true; mineFailed = false
                        scope.launch {
                            when (val r = webApi.get("support/my-reports")) {
                                is Resource.Success -> mine = r.data.jPayload().jObjs("reports")
                                else -> mineFailed = true
                            }
                            mineLoading = false
                        }
                    }) { Text(stringResource(R.string.why_failed_see_my_reports)) }
                }
                if (send != Send.SENT) {
                    TextButton(enabled = send != Send.SENDING, onClick = {
                        if (!showForm) {
                            formOpen = true
                        } else {
                            send = Send.SENDING
                            scope.launch {
                                val body = JsonObject().apply {
                                    addProperty("screen", "Android app ${BuildConfig.VERSION_NAME}".take(120))
                                    addProperty("message", refusal.message.take(1000))
                                    addProperty("detail", refusal.detail.take(4000))
                                    addProperty("voucher_ref", refusal.voucherRef.take(60))
                                    addProperty("client_note", note.trim())
                                }
                                send = if (webApi.post("support/problem-report", body) is Resource.Success) Send.SENT else Send.FAILED
                            }
                        }
                    }) {
                        Text(stringResource(if (send == Send.SENDING) R.string.why_failed_sending else R.string.why_failed_report))
                    }
                }
                TextButton(onClick = onClose) { Text(stringResource(R.string.why_failed_close)) }
            }
        },
    )
}

@Composable
private fun Label(text: String) =
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun statusLabel(status: String): String = stringResource(
    when (status) {
        "seen" -> R.string.why_failed_status_seen
        "solved" -> R.string.why_failed_status_solved
        else -> R.string.why_failed_status_open
    },
)

@Composable
private fun Row2(content: @Composable () -> Unit) =
    androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { content() }
