package com.example.cashbookbd.ui.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.R
import com.example.cashbookbd.core.ServerConfig
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.AppDialog
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.theme.appColors
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * The "Change server" dialog. It asks only for the company code ("krf"),
 * never the address -- https:// and .cashbookbd.com are the app's business
 * (see ServerConfig.normalize). Saving validates the server first; when it
 * really changes, the old session (token, caches) is wiped so nothing from one
 * server is ever sent to another.
 *
 * ⚠️ DELIBERATELY HIDDEN. There is no link on the login screen any more: the
 * dialog opens from five quick taps on the logo, or a long press on it (see
 * LoginScreen; the customer sign-in has the same door). Ordinary users never need it and only got confused by it; the
 * admins who move a phone to their company's server are told the gesture.
 * Composed only while open, so every opening starts from the current code.
 */
@Composable
fun ServerSelectorDialog(onClose: () -> Unit, onServerChanged: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf(ServerConfig.currentCode) }
    var error by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }

    // ⚠️ Logout FIRST, switch second. logout() pins the token's revoke to the
    // server current at that moment; switching first sent the old token to the
    // new server and left it alive on the old one.
    fun switchTo(url: String) {
        if (url != ServerConfig.currentBaseUrl) {
            ServiceLocator.provideAuthRepository(context).logout()
            ServerConfig.set(url)
            onServerChanged()
        }
        onClose()
    }

    AppDialog(
        title = stringResource(R.string.server_change),
        confirmText = stringResource(R.string.server_save),
        onConfirm = {
            val url = ServerConfig.normalize(input)
            if (input.isBlank()) {
                onClose() // nothing typed: keep the current server
            } else if (url == null) {
                error = R.string.server_invalid
            } else if (url == ServerConfig.currentBaseUrl) {
                onClose()
            } else {
                busy = true
                scope.launch {
                    val ok = ServerConfig.isReachable(url)
                    busy = false
                    if (ok) switchTo(url) else error = R.string.server_unreachable
                }
            }
        },
        onDismiss = onClose,
        isLoading = busy,
        // Reset sits with the other buttons; hidden when already on the default.
        neutralText = if (ServerConfig.isDefault) null else stringResource(R.string.server_reset),
        onNeutral = { switchTo(ServerConfig.defaultBaseUrl) },
        sheetStyle = true,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTextField(
                value = input,
                onValueChange = { input = ServerConfig.cleanCode(it); error = null },
                label = stringResource(R.string.server_dialog_hint),
                enabled = !busy,
                keyboardType = KeyboardType.Ascii,
                modifier = Modifier.fillMaxWidth(),
            )
            // The server the typed code leads to, or the one in use now.
            val host = ServerConfig.normalize(input)?.toHttpUrlOrNull()?.host ?: ServerConfig.host
            val problem = error
            if (problem != null) {
                Text(stringResource(problem), color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall)
            } else {
                Text(stringResource(R.string.server_current, host),
                    color = MaterialTheme.appColors.textMuted,
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
