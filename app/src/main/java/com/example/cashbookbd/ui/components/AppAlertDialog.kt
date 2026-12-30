package com.example.cashbookbd.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.cashbookbd.R
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.LocalAppColors
import com.example.cashbookbd.ui.theme.SheetCornerRadius
import com.example.cashbookbd.ui.theme.SheetShape
import com.example.cashbookbd.ui.theme.appColors

/*
 * ⚠️ THE APP'S ONLY DIALOGS. Every dialog goes through one of the three below;
 * `scripts/design-check` fails the build on a raw `AlertDialog(` anywhere else.
 *
 * There used to be ~120 hand-written AlertDialogs: the confirm was a
 * PrimaryButton on one screen and a LinkButton on the next, a destructive
 * confirm was red on some and plain on others, the title weight varied, and
 * "Cancel/OK/Save" were English literals on a Bangla screen. The look of every
 * dialog -- title, shape, buttons -- is decided here now.
 *
 *  - [AppAlertDialog]  a title and a message (the plain confirmation)
 *  - [AppDialog]       a title, any content, the standard button pair
 *  - [AppDialogFrame]  a title, any content, buttons the caller draws itself
 *                      (for the few dialogs whose actions fit no pair)
 */

/** The title every dialog wears, on the navy zone across its top. */
@Composable
private fun DialogTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = AppFontWeight.SemiBold,
        color = MaterialTheme.appColors.onHeroZone,
    )
}

/**
 * The plain confirmation: a title, a message, a confirm and a Cancel.
 * [destructive] fills the confirm with the danger colour; [isLoading] spins it.
 */
@Composable
fun AppAlertDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dismissText: String? = null,
    destructive: Boolean = false,
    isLoading: Boolean = false,
    confirmEnabled: Boolean = true,
    dismissEnabled: Boolean = !isLoading,
) {
    AppDialog(
        dismissEnabled = dismissEnabled,
        title = title,
        confirmText = confirmText,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        modifier = modifier,
        dismissText = dismissText,
        destructive = destructive,
        isLoading = isLoading,
        confirmEnabled = confirmEnabled,
        content = if (message.isBlank()) null else {
            { Text(message, style = MaterialTheme.typography.bodyMedium) }
        },
    )
}

/**
 * A dialog with any [content] and the standard buttons: a filled confirm and a
 * borderless dismiss.
 *
 * @param title null for a dialog that is all content.
 * @param dismissText the dismiss button's label; defaults to Cancel (localised).
 * @param showDismiss false for an info dialog with a single button.
 * @param destructive the confirm deletes, voids or removes: drawn in danger red.
 * @param isLoading the confirm spins; the dismiss is disabled with it unless
 *   [dismissEnabled] says otherwise.
 * @param neutralText / [onNeutral] an optional third, borderless action drawn
 *   before the dismiss ("Not now", "Print", ...).
 * @param dismissOnOutside false keeps the dialog up on a tap outside or Back --
 *   for a form that would lose what was typed.
 */
@Composable
fun AppDialog(
    title: String?,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dismissText: String? = null,
    showDismiss: Boolean = true,
    destructive: Boolean = false,
    isLoading: Boolean = false,
    confirmEnabled: Boolean = true,
    dismissEnabled: Boolean = !isLoading,
    neutralText: String? = null,
    onNeutral: (() -> Unit)? = null,
    dismissOnOutside: Boolean = true,
    sheetStyle: Boolean = false,
    fullWidth: Boolean = true,
    content: (@Composable () -> Unit)? = null,
) {
    AppDialogFrame(
        title = title,
        onDismiss = onDismiss,
        modifier = modifier,
        dismissOnOutside = dismissOnOutside && dismissEnabled,
        sheetStyle = sheetStyle,
        fullWidth = fullWidth,
        confirmButton = {
            PrimaryButton(
                text = confirmText,
                onClick = onConfirm,
                enabled = confirmEnabled && !isLoading,
                isLoading = isLoading,
                compact = true,
                containerColor = if (destructive) MaterialTheme.colorScheme.error else null,
            )
        },
        dismissButton = if (!showDismiss && neutralText == null) null else {
            {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (neutralText != null && onNeutral != null) {
                        LinkButton(text = neutralText, onClick = onNeutral, enabled = dismissEnabled)
                    }
                    if (showDismiss) {
                        LinkButton(
                            text = dismissText ?: stringResource(R.string.common_cancel),
                            onClick = onDismiss,
                            enabled = dismissEnabled,
                        )
                    }
                }
            }
        },
        content = content,
    )
}

/**
 * @param sheetStyle draw the dialog as the sign-in sheet (square, its tinted fill).
 *
 * The shared frame for a dialog whose buttons fit no standard pair: the title
 * style, shape and colours come from here, the buttons from the caller. Prefer
 * [AppDialog]; reach for this only when it genuinely cannot say it.
 *
 * @param fullWidth the dialog runs the screen's full width instead of
 * 280-560dp, with less side padding and square corners. The default for every
 * pop-up since 30 Dec 2026 (owner: "every pop-up 100% wide, radius 0"); false
 * keeps the old floating card where a caller truly needs it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppDialogFrame(
    title: String?,
    onDismiss: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    dismissOnOutside: Boolean = true,
    sheetStyle: Boolean = false,
    fullWidth: Boolean = true,
    content: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.appColors
    // A dialog is a small screen (owner, 2026-12-07: "match the theme"): the
    // title sits on the navy zone, the rest on the sheet below it, and the
    // links (Cancel, Not now) are inked in the same blue family as the filled
    // confirm -- they were teal beside a navy button.
    // sheetStyle: the sign-in sheet's own look -- square, its tinted fill, white
    // fields, and links in the zone's navy -- for a dialog on a signed-out screen.
    val inks = if (sheetStyle) {
        colors.copy(fieldFill = colors.authFieldFill, action = colors.heroZone, actionInk = colors.heroZone)
    } else {
        colors.copy(action = colors.onButtonSoft, actionInk = colors.onButtonSoft)
    }
    // A dialog is not a page: a loader in it keeps its own small height.
    CompositionLocalProvider(LocalAppColors provides inks, LocalPageBounds provides null) {
    // Not Material's AlertDialog: it pads its title, so the zone could not run
    // edge to edge. The rest of its layout is kept -- 280-560dp wide, the
    // content shrinking (and scrolling, if it can) before the buttons leave.
    Dialog(
        onDismissRequest = { if (dismissOnOutside) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = dismissOnOutside,
            dismissOnClickOutside = dismissOnOutside,
            usePlatformDefaultWidth = !fullWidth,
        ),
    ) {
        val sidePadding = if (fullWidth) 16.dp else 24.dp
        Surface(
            modifier = if (fullWidth) modifier.fillMaxWidth() else modifier.widthIn(min = 280.dp, max = 560.dp),
            // The sheet's 28dp corner on all four sides, flat: the scrim alone
            // separates it from the page.
            // A full-width paper is square: rounded corners at the screen's
            // edges only showed the page behind them (owner, 29 Dec 2026).
            shape = when {
                fullWidth -> RectangleShape
                sheetStyle -> SheetShape
                else -> RoundedCornerShape(SheetCornerRadius)
            },
            color = if (sheetStyle) colors.authSheet else MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column {
                if (title != null) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .background(colors.heroZone)
                            .padding(horizontal = sidePadding, vertical = 16.dp),
                    ) { DialogTitle(title) }
                }
                if (content != null) {
                    Box(Modifier.weight(1f, fill = false).padding(start = sidePadding, end = sidePadding, top = 20.dp)) {
                        ProvideTextStyle(MaterialTheme.typography.bodyMedium, content)
                    }
                }
                FlowRow(
                    // A full-width paper is long; its buttons sit on a lighter
                    // band so the foot reads apart from the paper above it.
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (fullWidth) Modifier.background(colors.cardRaised) else Modifier)
                        .padding(horizontal = sidePadding, vertical = if (fullWidth) 4.dp else 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    dismissButton?.invoke()
                    confirmButton()
                }
            }
        }
    }
    }
}
