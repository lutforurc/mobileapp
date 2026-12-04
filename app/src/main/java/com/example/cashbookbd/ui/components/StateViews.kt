package com.example.cashbookbd.ui.components

import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import com.example.cashbookbd.ui.components.AppLoader
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.R
import com.example.cashbookbd.ui.theme.SmallShape
import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.appColors

/**
 * The three things a screen shows while it has no content yet — working,
 * empty and failed.
 *
 * Reports, lists and forms each drew these by hand, so the spinner's colour, the
 * empty text's muted token and the retry button's type all varied screen to
 * screen, and six files re-declared the same private `Center`. These are the one
 * implementation; `ReportKit`'s old helpers now delegate here too.
 */

/** A centred spinner — the screen is loading. */
@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth().padding(Spacing.xl),
        contentAlignment = Alignment.Center,
    ) {
        AppLoader(color = MaterialTheme.appColors.action)
    }
}

/**
 * The spinner floating over content that stays where it is, for a reload of a
 * screen that already shows something: a loader placed in the flow shoved the
 * rows down and back (owner, 2026-12-04). Call it last inside the [Box] that
 * holds the content. It sits on a small plate so rows behind do not blur it.
 */
@Composable
fun BoxScope.LoadingOverlay(visible: Boolean) {
    if (!visible) return
    // Swallows every touch on what it covers: the rows behind are the last
    // answer, and a button on them (Receive, Edit, Approve) would act on data
    // that no longer matches the selection being loaded.
    Box(
        Modifier
            .matchParentSize()
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
    )
    Surface(
        modifier = Modifier.align(Alignment.Center),
        shape = SmallShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 6.dp,
    ) {
        AppLoader(modifier = Modifier.padding(Spacing.lg), color = MaterialTheme.appColors.action)
    }
}

/** A centred, muted line — nothing to show (yet). */
@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth().padding(Spacing.xl),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = MaterialTheme.appColors.textOnScreenMuted,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** A centred error, with the shared filled Retry button when [onRetry] is given. */
@Composable
fun ErrorState(
    text: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text(
            text = text,
            color = dangerTextColor(),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (onRetry != null) {
            PrimaryButton(text = stringResource(R.string.common_retry), onClick = onRetry)
        }
    }
}
