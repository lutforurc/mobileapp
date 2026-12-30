package com.example.cashbookbd.ui.components

import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.muted
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.painter.Painter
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
import com.example.cashbookbd.ui.components.AppLoader
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
// Design C: a button is a field's height -- 56dp, or 44dp inside a compact
// filter bar ([LocalFieldDensity]) -- so a Save or Apply lines up with the
// fields beside it. In the compact bar it also takes the tight side padding,
// so a short "Apply" fits next to two date fields.
@Composable
private fun buttonHeight(compact: Boolean) =
    if (compact) CompactButtonHeight else LocalFieldDensity.current.height

@Composable
private fun buttonPadding(compact: Boolean) =
    if (compact || LocalFieldDensity.current == FieldDensity.Compact) CompactPadding
    else ButtonDefaults.ContentPadding

/**
 * Toolbar sizing. Chrome beside a table — page size, "+ Add …" — reads as heavy
 * at the full field height, so those opt into `compact`.
 *
 * 40dp drawn; Compose's clickable extends the hit area to the 48dp minimum
 * touch target around it, so the smaller shape is not a smaller target.
 */
private val CompactButtonHeight = 40.dp
private val CompactIconSize = 16.dp
private val CompactPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)

// Design C: main buttons take the shared 16dp corner (Shape.kt `BoxShape`) with
// inputs, dropdowns and cards; the compact ones take the small 12dp corner.
private val CompactShape = com.example.cashbookbd.ui.theme.ControlShape
private val ButtonShape = com.example.cashbookbd.ui.theme.ControlShape
private val IconSize = 18.dp

/**
 * The outlined variants' edge: the action colour when enabled, the quiet field
 * border when not. Filled buttons carry no edge at all -- C is flat fills.
 */
@Composable
private fun buttonBorder(enabled: Boolean): BorderStroke = BorderStroke(
    width = 1.dp,
    color = if (enabled) MaterialTheme.appColors.actionInk else MaterialTheme.appColors.border,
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
    val fill = containerColor ?: MaterialTheme.appColors.buttonFill
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        shape = if (compact) CompactShape else ButtonShape,
        // Design C: a disabled primary is the soft blue with the header-blue ink --
        // still recognisably the action, never a grey slab.
        colors = ButtonDefaults.buttonColors(
            containerColor = fill,
            contentColor = MaterialTheme.appColors.onAction,
            disabledContainerColor = MaterialTheme.appColors.buttonSoft,
            disabledContentColor = MaterialTheme.appColors.onButtonSoft,
        ),
        elevation = null,
        contentPadding = buttonPadding(compact),
        modifier = modifier.height(buttonHeight(compact)),
    ) {
        ButtonContent(
            text = text,
            icon = icon,
            isLoading = isLoading,
            // While loading the button is disabled, i.e. on the soft teal
            // fill: the spinner takes that fill's own ink.
            spinnerColor = MaterialTheme.appColors.onButtonSoft,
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
    // A full-colour brand mark (Google's "G"), drawn as it is rather than tinted.
    logo: Painter? = null,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled && !isLoading,
        shape = if (compact) CompactShape else ButtonShape,
        // An enabled secondary action is still an action, so it carries the
        // same colour as the filled one — as its label and edge rather than a
        // fill, which is what keeps the two apart.
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.appColors.actionInk,
        ),
        border = buttonBorder(enabled = enabled && !isLoading),
        contentPadding = buttonPadding(compact),
        modifier = modifier.height(buttonHeight(compact)),
    ) {
        ButtonContent(
            text = text,
            icon = icon,
            isLoading = isLoading,
            spinnerColor = MaterialTheme.appColors.actionInk,
            compact = compact,
            logo = logo,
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
        ButtonDefaults.textButtonColors(contentColor = MaterialTheme.appColors.actionInk)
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
 * A button that acts as a form field — the date pickers. Exactly a field's
 * height and fill, so it lines up with the fields beside it.
 */
@Composable
fun FieldButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    // Design C: it is a field, so it looks like one -- the borderless soft
    // fill and the field's own shape, with the card ink rather than the action.
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = FormFieldShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.appColors.fieldFill,
            contentColor = MaterialTheme.appColors.text,
            disabledContainerColor = MaterialTheme.appColors.fieldFill,
            disabledContentColor = MaterialTheme.appColors.textMuted,
        ),
        elevation = null,
        modifier = modifier.height(LocalFieldDensity.current.height),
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
 *
 * Always the compact 44dp size: a filter's buttons must not cost the table a
 * 56dp row.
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
    CompactFields {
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
}

/** The label/spinner shared by the filled and outlined variants. */
@Composable
private fun ButtonContent(
    text: String,
    icon: ImageVector?,
    isLoading: Boolean,
    spinnerColor: androidx.compose.ui.graphics.Color,
    compact: Boolean = false,
    logo: Painter? = null,
) {
    val iconSize = if (compact) CompactIconSize else IconSize
    if (isLoading) {
        AppLoader(
            modifier = Modifier.size(iconSize),
            color = spinnerColor,
        )
        return
    }
    if (logo != null) {
        Image(logo, contentDescription = null, modifier = Modifier.size(iconSize))
        Spacer(Modifier.width(if (compact) 6.dp else 8.dp))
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
