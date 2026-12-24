package com.example.cashbookbd.ui.components

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation

/**
 * The app's standard editable field: a [FieldFrame] (the same 56dp box every
 * dropdown and picker uses) with a [FieldTextInput] body, so typed fields,
 * dropdowns and date pickers all share one height and one look. Change
 * [FieldFrame] to restyle every field at once.
 *
 * @param label the field's name. Without a [caption] it is the small label
 *   inside the box, above the value; with one it becomes the hint shown in the
 *   value's place while empty.
 * @param caption the small label when [label] is wanted as a hint.
 * @param isError draws the field's danger ring and label.
 * @param multiline textarea-style: the box grows with its lines (e.g. the
 *   Product List's IMEI/serial entry, one serial per line).
 */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    caption: String = "",
    enabled: Boolean = true,
    multiline: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    leadingIcon: ImageVector? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    textAlign: androidx.compose.ui.text.style.TextAlign? = null,
    /**
     * Numeric fields (Decimal/Number keyboard) refuse a negative value -- see
     * NonNegative.kt. Pass true only for a party/money opening balance.
     */
    allowNegative: Boolean = false,
) {
    // A negative figure that arrived from elsewhere (a loaded record) is shown
    // against the field, as the web's red ring; typing one is refused below.
    val negativeShown = enabled && !allowNegative && keyboardType.isNumericEntry() &&
        isNegativeNumeric(value)
    // A field with no caption of its own wears its name as the small label
    // inside the box, exactly like the dropdowns and date fields beside it —
    // so the name stays visible once something is typed, and it is never
    // repeated as the placeholder. A search box (leading icon, or a "…"
    // prompt) is the exception: its text is a prompt, not a name, so it is the
    // placeholder and the box carries no label (unless a caption is given).
    val isPrompt = leadingIcon != null || label.endsWith("…") || label.endsWith("...")
    val floatsName = caption.isBlank() && !isPrompt
    // Keyboard flow: a single-line form field whose caller chose no IME action
    // or handler gets "Next", which moves focus to the field below -- or, on
    // the last one, closes the keyboard -- so a form is filled in one go.
    // Search prompts and callers with their own action/handler are untouched.
    val focusManager = LocalFocusManager.current
    val autoNext = !multiline && !isPrompt &&
        imeAction == ImeAction.Default && keyboardActions === KeyboardActions.Default
    FieldFrame(
        label = if (floatsName) label else caption,
        modifier = modifier,
        multiline = multiline,
        trailingIcon = trailingIcon,
        leadingIcon = leadingIcon?.let {
            {
                Icon(
                    imageVector = it,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        isError = isError || negativeShown,
    ) {
        FieldTextInput(
            value = value,
            // A Bangla keyboard types ০-৯, which the number filters' isDigit()
            // keeps but toDoubleOrNull() rejects: numeric fields take them as 0-9.
            onValueChange = if (keyboardType == KeyboardType.Decimal || keyboardType == KeyboardType.Number ||
                keyboardType == KeyboardType.NumberPassword || keyboardType == KeyboardType.Phone
            ) {
                { text -> onValueChange(text.map { if (it in '০'..'৯') '0' + (it - '০') else it }.joinToString("")) }
            } else {
                onValueChange
            },
            placeholder = if (floatsName) "" else label,
            enabled = enabled,
            singleLine = !multiline,
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                imeAction = if (autoNext) ImeAction.Next else imeAction,
            ),
            keyboardActions = if (autoNext) {
                KeyboardActions(onNext = {
                    if (!focusManager.moveFocus(FocusDirection.Down)) focusManager.clearFocus()
                })
            } else {
                keyboardActions
            },
            visualTransformation = visualTransformation,
            textAlign = textAlign,
            allowNegative = allowNegative,
        )
    }
}
