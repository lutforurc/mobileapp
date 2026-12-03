package com.example.cashbookbd.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

/**
 * The app's standard editable field: a [FieldFrame] (the same 44dp box every
 * dropdown and picker uses) with a [FieldTextInput] body, so typed fields,
 * dropdowns and date pickers all share one height and one look. Change
 * [FieldFrame] to restyle every field at once.
 *
 * @param label the field's name. Without a [caption] it rides the top border;
 *   with one it becomes the hint shown inside the box while empty.
 * @param caption the name on the border when [label] is wanted as a hint.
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
) {
    // A field with no caption of its own wears its name on the border, exactly
    // like the dropdowns and date fields beside it — so the name stays visible
    // once something is typed, and a typed field and a picked one in the same
    // row line up. A search box (leading icon, or a "…" prompt) is the
    // exception: its text is a prompt, not a name, and stays inside the box.
    val isPrompt = leadingIcon != null || label.endsWith("…") || label.endsWith("...")
    val floatsName = caption.isBlank() && !isPrompt
    FieldFrame(
        label = if (floatsName) label else caption,
        modifier = modifier,
        multiline = multiline,
        trailingIcon = trailingIcon,
    ) {
        leadingIcon?.let {
            Icon(
                imageVector = it,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 10.dp),
            )
        }
        FieldTextInput(
            value = value,
            onValueChange = onValueChange,
            placeholder = if (floatsName) "" else label,
            enabled = enabled,
            singleLine = !multiline,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
            keyboardActions = keyboardActions,
            visualTransformation = visualTransformation,
        )
    }
}
