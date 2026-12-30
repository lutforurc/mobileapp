package com.example.cashbookbd.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.cashbookbd.ui.theme.appColors

/**
 * Shared colours for every OutlinedTextField in the app — the one place the
 * input look is defined. Design C (2026-12-03): the same field as
 * [FieldFrame] — a borderless soft fill that turns to the sheet's colour and
 * takes a teal ring on focus. Pair it with `shape = FormFieldShape`.
 *
 * Only the login and register screens use this: the rest of the app builds its
 * inputs from [AppTextField].
 */
@Composable
fun appTextFieldColors(): TextFieldColors {
    val colors = MaterialTheme.appColors
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.card,
        unfocusedContainerColor = colors.fieldFill,
        disabledContainerColor = colors.fieldFill,
        errorContainerColor = colors.fieldFill,
        focusedTextColor = colors.text,
        unfocusedTextColor = colors.text,
        focusedBorderColor = colors.actionInk,
        unfocusedBorderColor = Color.Transparent,
        disabledBorderColor = Color.Transparent,
        errorBorderColor = colors.dangerText,
        focusedLabelColor = colors.actionInk,
        unfocusedLabelColor = colors.textMuted,
        errorLabelColor = colors.dangerText,
        errorSupportingTextColor = colors.dangerText,
        focusedLeadingIconColor = colors.actionInk,
        unfocusedLeadingIconColor = colors.textMuted,
        cursorColor = colors.actionInk,
        focusedPlaceholderColor = colors.placeholder,
        unfocusedPlaceholderColor = colors.placeholder,
        disabledPlaceholderColor = colors.placeholder,
    )
}
