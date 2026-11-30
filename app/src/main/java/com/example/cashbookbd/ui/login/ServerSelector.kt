package com.example.cashbookbd.ui.login

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.example.cashbookbd.R
import com.example.cashbookbd.core.ServerConfig
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.Text
import kotlinx.coroutines.launch

/**
 * A "Change server" link; its dialog shows the current URL. Saving validates the address
 * first; when the server really changes, the old session (token, caches) is
 * wiped so nothing from one server is ever sent to another.
 */
@Composable
fun ServerSelector(onServerChanged: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun apply(changed: Boolean) {
        if (changed) {
            ServiceLocator.provideAuthRepository(context).logout()
            onServerChanged()
        }
        open = false
    }

    // Only the link shows; the current server is seen inside the dialog.
    LinkButton(
        text = stringResource(R.string.server_change),
        onClick = { input = ServerConfig.currentBaseUrl; error = null; open = true },
    )

    if (!open) return
    AlertDialog(
        onDismissRequest = { if (!busy) open = false },
        title = { Text(stringResource(R.string.server_change)) },
        text = {
            Column {
                AppTextField(
                    value = input,
                    onValueChange = { input = it; error = null },
                    label = stringResource(R.string.server_dialog_hint),
                    enabled = !busy,
                    keyboardType = KeyboardType.Uri,
                )
                error?.let {
                    Text(stringResource(it), color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall)
                }
                LinkButton(
                    text = stringResource(R.string.server_reset),
                    onClick = { apply(ServerConfig.resetToDefault()) },
                    enabled = !busy && !ServerConfig.isDefault,
                )
            }
        },
        confirmButton = {
            PrimaryButton(
                text = stringResource(R.string.server_save),
                isLoading = busy,
                compact = true,
                onClick = {
                    val url = ServerConfig.normalize(input)
                    if (url == null) { error = R.string.server_invalid; return@PrimaryButton }
                    if (url == ServerConfig.currentBaseUrl) { open = false; return@PrimaryButton }
                    busy = true
                    scope.launch {
                        val ok = ServerConfig.isReachable(url)
                        busy = false
                        if (ok) apply(ServerConfig.set(url)) else error = R.string.server_unreachable
                    }
                },
            )
        },
        dismissButton = {
            LinkButton(text = stringResource(R.string.server_cancel), onClick = { open = false }, enabled = !busy)
        },
    )
}
