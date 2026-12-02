package com.example.cashbookbd.ui.components

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.example.cashbookbd.R

/**
 * While [dirty], system Back asks "Discard?" before leaving the form, instead of
 * silently throwing away a half-typed voucher or invoice. Place it before the
 * screen's AuthenticatedShell, so an open drawer still closes on Back first.
 */
@Composable
fun UnsavedChangesGuard(dirty: Boolean) {
    var asking by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher

    BackHandler(enabled = dirty && !leaving) { asking = true }

    // Re-send Back once this guard has stood aside, so it reaches the NavHost.
    LaunchedEffect(leaving) {
        if (leaving) dispatcher?.onBackPressed()
    }

    if (asking) {
        AppAlertDialog(
            title = stringResource(R.string.unsaved_title),
            message = stringResource(R.string.unsaved_message),
            confirmText = stringResource(R.string.unsaved_discard),
            destructive = true,
            onConfirm = { asking = false; leaving = true },
            onDismiss = { asking = false },
        )
    }
}
