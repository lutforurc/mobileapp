package com.example.cashbookbd.ui.components

import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.muted
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.R

/**
 * Every button in the app, in one place.
 *
 * Screens must build their buttons from here and never call Material's
 * [Button]/[OutlinedButton]/[TextButton] directly, so a colour, shape or size
 * change is made once and applies everywhere. When a screen wants a different
 * look, add a parameter — or a new variant — here rather than writing a one-off
 * button locally.
 *
 * The variants:
 *  - [PrimaryButton] — the main action (Save, Apply, Log in).
 *  - [SecondaryButton] — a lower-emphasis action beside a primary one (Reset).
 *  - [LinkButton] — a borderless action (Retry, OK/Cancel, Prev/Next).
 *  - [AddButton] — a list toolbar's "+ Add …".
 *  - [FieldButton] — a button that sits in a form row and must line up with the
 *    text fields next to it (the date pickers).
 */

/** Shared geometry, so every button in the app lines up. */
// v2: a field's height (44dp) -- the main actions are full-size touch targets.
private val ButtonHeight = FormFieldHeight

/** A button in a form row is exactly a field's height — the one [FormFieldHeight]. */
private val FieldHeight = FormFieldHeight

/**
 * Toolbar sizing. Chrome beside a table — page size, "+ Add …" — reads as heavy
 * at the full [ButtonHeight], so those opt into `compact`.
 *
 * 32dp is Material's chip height, and a chip is what this chrome really is. It
 * is below the 48dp touch-target guidance, which is the deliberate trade: these
 * buttons are wide, infrequent and non-destructive. The main actions stay at
 * [ButtonHeight] — shrinking a Save or Apply target is not the same bet.
 */
private val CompactButtonHeight = 32.dp
private val CompactIconSize = 15.dp
private val CompactPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)

// Buttons take the one shared corner (Shape.kt `BoxShape`) with inputs,
// dropdowns and cards: change BoxCornerRadius and all four follow.
private val CompactShape = com.example.cashbookbd.ui.theme.BoxShape
private val ButtonShape = com.example.cashbookbd.ui.theme.BoxShape
private val IconSize = 18.dp

/**
 * Every button carries an edge, drawn in the same border colour the form fields
 * use, so a button reads as a button on any backdrop.
 *
 * The case that forces this is the disabled state on the light theme: a
 * disabled button's fill is a near-white grey, and on the white canvas the
 * shape simply disappears without an outline. [fill] is the button's own
 * container colour — a filled button keeps its edge in its own colour rather
 * than being ringed in grey.
 */
@Composable
private fun buttonBorder(enabled: Boolean, fill: Color? = null): BorderStroke = BorderStroke(
    width = 1.dp,
    color = when {
        // The quiet field border: enough to hold the shape on the canvas
        // without a disabled button outweighing the enabled ones beside it.
        !enabled -> MaterialTheme.appColors.border
        else -> fill ?: MaterialTheme.appColors.action
    },
)

/**
 * The primary call to action — Save, Apply, Log in, "+ Add …".
 *
 * Shows a spinner and blocks further taps while [isLoading].
 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    isLoading: Boolean = false,
    compact: Boolean = false,
    /** Overrides the filled colour — the in-app campaigns' server-set button colour. */
    containerColor: androidx.compose.ui.graphics.Color? = null,
) {
    val fill = containerColor ?: MaterialTheme.appColors.action
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        shape = if (compact) CompactShape else ButtonShape,
        // M3's default disabled colours are onSurface at low alpha, which all
        // but vanishes against the screen. A solid surface fill with the muted
        // on-colour keeps a disabled button legible in both themes.
        colors = ButtonDefaults.buttonColors(
            containerColor = fill,
            contentColor = MaterialTheme.appColors.onAction,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        border = buttonBorder(enabled = enabled && !isLoading, fill = fill),
        contentPadding = if (compact) CompactPadding else ButtonDefaults.ContentPadding,
        modifier = modifier.height(if (compact) CompactButtonHeight else ButtonHeight),
    ) {
        ButtonContent(
            text = text,
            icon = icon,
            isLoading = isLoading,
            // The action colour, not the on-action white: while loading the
            // button is disabled and greys out, and a white ring would vanish
            // against it. The action colour stays visible and reads as "working".
            spinnerColor = MaterialTheme.appColors.action,
            compact = compact,
        )
    }
}

/** A lower-emphasis action shown beside a [PrimaryButton] — Reset, page size. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    trailingIconDescription: String? = null,
    isLoading: Boolean = false,
    compact: Boolean = false,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled && !isLoading,
        shape = if (compact) CompactShape else ButtonShape,
        // An enabled secondary action is still an action, so it carries the
        // same colour as the filled one — as its label and edge rather than a
        // fill, which is what keeps the two apart.
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.appColors.action,
        ),
        border = buttonBorder(enabled = enabled && !isLoading),
        contentPadding = if (compact) CompactPadding else ButtonDefaults.ContentPadding,
        modifier = modifier.height(if (compact) CompactButtonHeight else ButtonHeight),
    ) {
        ButtonContent(
            text = text,
            icon = icon,
            isLoading = isLoading,
            spinnerColor = MaterialTheme.appColors.action,
            compact = compact,
        )
        if (trailingIcon != null && !isLoading) {
            Icon(
                trailingIcon,
                contentDescription = trailingIconDescription,
                modifier = Modifier.size(if (compact) CompactIconSize else IconSize),
            )
        }
    }
}

/** A borderless action — Retry, a dialog's OK/Cancel, Prev/Next, Show/Hide. */
@Composable
fun LinkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    iconDescription: String? = null,
    /** Overrides the default primary link colour (e.g. for a low-contrast bg). */
    color: androidx.compose.ui.graphics.Color? = null,
) {
    val colors = if (color != null) {
        ButtonDefaults.textButtonColors(contentColor = color)
    } else {
        ButtonDefaults.textButtonColors(contentColor = MaterialTheme.appColors.action)
    }
    TextButton(
        onClick = onClick,
        enabled = enabled,
        shape = ButtonShape,
        modifier = modifier,
        colors = colors,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = iconDescription, modifier = Modifier.size(IconSize))
            Spacer(Modifier.width(4.dp))
        }
        Text(text)
        if (trailingIcon != null) {
            Spacer(Modifier.width(4.dp))
            Icon(trailingIcon, contentDescription = iconDescription, modifier = Modifier.size(IconSize))
        }
    }
}

/**
 * The "+ Add …" button a list toolbar shows when its list has a create screen.
 * Wraps [PrimaryButton] so the plus icon and wording stay identical everywhere.
 *
 * It keeps its filled background even when compact: this is the one action on
 * the screen that creates something, and beside the outlined page-size button
 * the fill is what separates the two at a glance.
 */
@Composable
fun AddButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    PrimaryButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        icon = Icons.Filled.Add,
        compact = compact,
    )
}

/**
 * A button that acts as a form field — the date pickers. Taller than the other
 * variants so it lines up with the OutlinedTextFields beside it.
 */
@Composable
fun FieldButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    // These sit on the screen backdrop, not on a card, so the label and icon
    // take the backdrop's on-colour rather than M3's primary.
    val onScreen = MaterialTheme.colorScheme.onBackground
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = ButtonShape,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = onScreen),
        border = buttonBorder(enabled = enabled),
        modifier = modifier.height(FieldHeight),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(IconSize))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * The Apply/Reset pair every report filter card ends with. Lives here so all the
 * report screens share one layout and one pair of styles; pass a null [onReset]
 * for a filter that has nothing to clear.
 */
@Composable
fun FilterActions(
    onApply: () -> Unit,
    modifier: Modifier = Modifier,
    onReset: (() -> Unit)? = null,
    canApply: Boolean = true,
    isLoading: Boolean = false,
    applyText: String? = null,
    resetText: String? = null,
) {
    val resolvedApply = applyText ?: stringResource(R.string.common_apply)
    val resolvedReset = resetText ?: stringResource(R.string.common_reset)
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PrimaryButton(
            text = resolvedApply,
            onClick = onApply,
            enabled = canApply,
            isLoading = isLoading,
            modifier = Modifier.weight(1f),
        )
        if (onReset != null) {
            SecondaryButton(
                text = resolvedReset,
                onClick = onReset,
                enabled = !isLoading,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** The label/spinner shared by the filled and outlined variants. */
@Composable
private fun ButtonContent(
    text: String,
    icon: ImageVector?,
    isLoading: Boolean,
    spinnerColor: androidx.compose.ui.graphics.Color,
    compact: Boolean = false,
) {
    val iconSize = if (compact) CompactIconSize else IconSize
    if (isLoading) {
        CircularProgressIndicator(
            modifier = Modifier.size(iconSize),
            strokeWidth = 2.dp,
            color = spinnerColor,
        )
        return
    }
    if (icon != null) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(iconSize))
        Spacer(Modifier.width(if (compact) 6.dp else 8.dp))
    }
    // A button label must never wrap: the fixed height clips a second line. Cap
    // it at one line and ellipsize instead, so a long or high-count label degrades
    // gracefully on a narrow screen rather than losing its bottom half.
    if (compact) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    } else {
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
