package com.example.cashbookbd.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material3.SnackbarHost as MaterialSnackbarHost

/**
 * The app's snackbar host: Material's, with the message drawn by the app's own
 * [Text], so it reads in the screen's language.
 *
 * ⚠️ THE MESSAGE IS MOSTLY THE SERVER'S. Nearly every showSnackbar() is handed a
 * sentence the API wrote in English ("Customer saved successfully"), and
 * Material's snackbar draws it with Material's Text -- which the app's
 * translator never sees, so a Bangla screen showed it in English. The app's
 * [Text] looks it up in the same shipped table the web uses (its
 * bn/messages.json included, see scripts/sync-i18n.mjs) and gives Bangla digits;
 * on an English screen it passes the sentence through untouched.
 *
 * Same name and parameters as Material's, so a screen only swaps the import.
 */
@Composable
fun SnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    MaterialSnackbarHost(hostState = hostState, modifier = modifier) { data ->
        val label = data.visuals.actionLabel
        Snackbar(
            modifier = Modifier.padding(12.dp),
            action = label?.let {
                {
                    TextButton(onClick = { data.performAction() }, colors = linkOnSnackbar()) { Text(it) }
                }
            },
            dismissAction = if (data.visuals.withDismissAction) {
                {
                    TextButton(onClick = { data.dismiss() }, colors = linkOnSnackbar()) { Text("Close") }
                }
            } else {
                null
            },
        ) {
            Text(data.visuals.message)
        }
    }
}

/** A snackbar's buttons in its own link colour -- a TextButton's default, primary, sinks into the bar. */
@Composable
private fun linkOnSnackbar() = ButtonDefaults.textButtonColors(contentColor = SnackbarDefaults.actionColor)
