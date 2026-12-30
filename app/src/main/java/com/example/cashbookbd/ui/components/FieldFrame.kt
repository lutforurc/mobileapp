package com.example.cashbookbd.ui.components

import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.AppFontWeight
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * THE height of every input and dropdown in the app. Text fields, dropdowns,
 * searchable pickers, date fields and form-row buttons all read this one value
 * — change it here and they all follow. 44dp (owner trimmed design C's 56dp twice on 2026-12-03): the field
 * (owner, 2026-12-03 — it replaced the earlier 44dp). It is a minimum: a
 * multiline field, or a very large font scale, grows the box instead of
 * clipping the text.
 */
val FormFieldHeight = 44.dp

/**
 * How tall a field (and a button beside it) is drawn. [Regular] is the 44dp
 * form field; [Compact] is the 44dp field of a report's filter bar, where the
 * filters must not push the table off the screen. Same label-above-value
 * layout in both -- 12sp/16 label + 14sp/20 value = 36, which is exactly what
 * Compact's 4dp padding leaves -- and both are minimums, so a larger font
 * scale grows the box instead of clipping.
 *
 * [FieldFrame] and the full-height buttons in AppButtons.kt read
 * [LocalFieldDensity]; nothing else decides a field's height.
 */
enum class FieldDensity(
    val height: Dp,
    internal val paddingHorizontal: Dp,
    internal val paddingVertical: Dp,
    internal val gap: Dp,
) {
    Regular(FormFieldHeight, 14.dp, 4.dp, 8.dp),
    Compact(44.dp, 12.dp, 4.dp, 8.dp),
}

val LocalFieldDensity = compositionLocalOf { FieldDensity.Regular }

/** Draws every field and field-height button in [content] at the 44dp filter-bar size. */
@Composable
fun CompactFields(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalFieldDensity provides FieldDensity.Compact, content = content)

/**
 * The corner shape of every form control — input, dropdown, date field.
 * Design C (2026-12-03) replaced the earlier square corners: it is the one
 * shared corner (Shape.kt `BoxCornerRadius`, 16dp), so inputs, dropdowns,
 * cards and buttons all change together.
 */
val FormFieldRadius = com.example.cashbookbd.ui.theme.ControlCornerRadius
val FormFieldShape = RoundedCornerShape(FormFieldRadius)

/** Design C's focus (and error) ring. */
private val FieldRingWidth = 2.dp

/**
 * `true` draws every field under it the way a focused one looks -- the card's
 * fill inside the action-coloured ring -- whether focused or not. For fields on
 * a coloured surface, where the quiet fill would not stand out: the sign-in
 * card (owner, 2026-12-04).
 */
val LocalFieldOutlined = androidx.compose.runtime.compositionLocalOf { false }

/**
 * The shared chrome for every form field — design C's field: a borderless soft
 * fill with the field's name INSIDE the box, small and muted above the value.
 * While the input inside has focus the box turns to the sheet's own colour and
 * takes a 2dp teal ring, so the user can see which field the keyboard belongs
 * to; [isError] draws the same ring in the danger colour.
 *
 * This is the single definition of what a field looks like — the read-only
 * [com.example.cashbookbd.ui.reports.PickerField] and the searchable dropdowns
 * both render through it, so branch, ledger and date fields line up and a change
 * to the height, radius or colour lands everywhere at once.
 *
 * @param label the field's name, drawn above the value; blank draws no label
 *   and the body is centred in the box.
 * @param onClick when set, the whole box becomes tappable. Read-only fields use
 *   this; editable ones leave it null so the text field owns the taps.
 * @param multiline when true the body is top-aligned and grows with its lines
 *   — for textarea-style fields.
 * @param trailingIcon drawn at the end of the row (chevron, calendar, spinner…).
 * @param leadingIcon drawn before the label and value, centred on the box.
 * @param isError the field holds an invalid value: danger ring and label.
 * @param content the field's body, laid out in the remaining width.
 */
@Composable
fun FieldFrame(
    label: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    multiline: Boolean = false,
    trailingIcon: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.appColors
    val density = LocalFieldDensity.current
    var focused by remember { mutableStateOf(false) }
    // Outlined: the focused look at rest too (see [LocalFieldOutlined]).
    val lit = focused || LocalFieldOutlined.current
    val ring = when {
        isError -> colors.dangerText
        lit -> colors.actionInk
        else -> null
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = density.height)
            .onFocusChanged { focused = it.hasFocus }
            .clip(FormFieldShape)
            .background(if (lit) colors.card else colors.fieldFill)
            .then(ring?.let { Modifier.border(FieldRingWidth, it, FormFieldShape) } ?: Modifier)
            .then(onClick?.let { Modifier.clickable(onClick = it) } ?: Modifier)
            // Vertical padding is on the text column, not the row: a 48dp
            // trailing IconButton (the pickers' clear x) must not grow the box.
            .padding(horizontal = density.paddingHorizontal),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(density.gap),
    ) {
        leadingIcon?.invoke()
        Column(modifier = Modifier.weight(1f).padding(vertical = density.paddingVertical)) {
            if (label.isNotBlank()) Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (ring == colors.action) colors.onActionSoft else ring ?: colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = if (multiline) Alignment.Top else Alignment.CenterVertically,
                content = content,
            )
        }
        if (trailingIcon != null) {
            Box(Modifier.heightIn(max = density.height), contentAlignment = Alignment.Center) { trailingIcon() }
        }
    }
}

/** The text style a field's value is drawn in, shared so every field matches. */
@Composable
fun fieldValueTextStyle() = MaterialTheme.typography.bodyMedium.copy(
    fontWeight = AppFontWeight.SemiBold,
    color = MaterialTheme.colorScheme.onSurface,
)

/**
 * The style of a field's empty-state hint. Same size and metrics as
 * [fieldValueTextStyle] so the text does not shift when the user types, but
 * normal weight in the muted ink — a hint must not read as an entered value.
 */
@Composable
fun fieldPlaceholderTextStyle() = fieldValueTextStyle().copy(
    fontWeight = AppFontWeight.Normal,
    // Fainter than the label above it (owner, 2026-12-03 / 2026-12-08: placeholders
    // read too dark, like a typed value): the one placeholder token, as on the web.
    color = MaterialTheme.appColors.placeholder,
)

/**
 * The editable body of a [FieldFrame] — a single-line input styled to match the
 * read-only [com.example.cashbookbd.ui.reports.PickerField]'s text exactly.
 *
 * [androidx.compose.material3.OutlinedTextField] is not used here: it carries
 * its own frame and notched label. This draws only the text, letting
 * [FieldFrame] own the box and the label inside it.
 */
@Composable
fun RowScope.FieldTextInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    /** Null keeps the field's own start alignment; End right-aligns a number box. */
    textAlign: androidx.compose.ui.text.style.TextAlign? = null,
    /**
     * A numeric field (Decimal or Number keyboard) refuses an edit that would
     * make it negative -- the app-wide rule in NonNegative.kt. True only for a
     * party/money opening balance, which may be a credit.
     */
    allowNegative: Boolean = false,
) {
    val refusesNegative = !allowNegative && keyboardOptions.keyboardType.isNumericEntry()
    BasicTextField(
        value = value,
        // A refused edit is simply not passed on, so the box keeps what it had.
        // A value that was already negative (a loaded record) still takes
        // edits, so it can be corrected; AppTextField rings it red meanwhile.
        onValueChange = if (refusesNegative) {
            { text -> if (!startsNegative(text) || startsNegative(value)) onValueChange(text) }
        } else {
            onValueChange
        },
        enabled = enabled,
        singleLine = singleLine,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        textStyle = fieldValueTextStyle().let { if (textAlign != null) it.copy(textAlign = textAlign) else it },
        cursorBrush = SolidColor(MaterialTheme.appColors.actionInk),
        modifier = modifier.weight(1f),
        decorationBox = { inner ->
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = fieldPlaceholderTextStyle(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    // A right-aligned number box shows its 0 where the number will stand.
                    textAlign = textAlign,
                    modifier = if (textAlign != null) Modifier.fillMaxWidth() else Modifier,
                )
            }
            inner()
        },
    )
}
