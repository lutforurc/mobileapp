package com.example.cashbookbd.ui.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.TextAutoSize
import com.example.cashbookbd.core.LocalDigits
import com.example.cashbookbd.core.NavigationLabels

/**
 * The app's `Text`, showing fixed English labels in the screen's language.
 *
 * Labels are declared as English literals throughout the screens (`Text("Save
 * Invoice")`, `Text("Select Customer")`), so there is no resource to switch.
 * Every screen imports the Text name; pointing that import here lets one lookup
 * — the web's own English → Bangla table ([com.example.cashbookbd.core.UiDictionary])
 * — cover every form, report and dialog without editing each call site.
 *
 * Exact matches only, so names and user data pass through untouched. Digits are
 * converted too ([LocalDigits]), which is what makes a count or a date read in
 * Bangla wherever a screen draws it.
 */
@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
) {
    val shown = localDigitsUnlessData(NavigationLabels.of(text))
    if (isNumberText(shown)) {
        // A number is never cut to "1,78,76,95,6...": it stays on one line and
        // shrinks just enough to fit its space (owner, 2026-12-04).
        val size = fontSize.takeIf { it != TextUnit.Unspecified } ?: style.fontSize
        MaterialText(
            text = shown,
            modifier = modifier,
            color = color,
            fontStyle = fontStyle,
            fontWeight = fontWeight,
            fontFamily = fontFamily,
            letterSpacing = letterSpacing,
            textDecoration = textDecoration,
            textAlign = textAlign,
            lineHeight = lineHeight,
            overflow = TextOverflow.Clip,
            softWrap = false,
            maxLines = 1,
            minLines = minLines,
            onTextLayout = onTextLayout,
            style = if (size != TextUnit.Unspecified) style.copy(fontSize = size) else style,
            autoSize = if (size.isSp) {
                TextAutoSize.StepBased(minFontSize = (size.value * MIN_SHRINK).sp, maxFontSize = size, stepSize = 0.5.sp)
            } else {
                null
            },
        )
        return
    }
    MaterialText(
        text = shown,
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        onTextLayout = onTextLayout,
        style = style,
    )
}

@Composable
fun Text(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current,
) {
    MaterialText(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        onTextLayout = onTextLayout,
        style = style,
    )
}

/** The smallest a number shrinks to, as a share of its own size. */
private const val MIN_SHRINK = 0.6f

private const val NUMBER_CHARS = "0123456789০১২৩৪৫৬৭৮৯,.-+()%৳/: "

/** An amount, count, date or time: digits and their punctuation only. */
internal fun isNumberText(text: String): Boolean =
    text.any { it.isDigit() } && text.all { it in NUMBER_CHARS }

/**
 * Bangla digits, except in text that is plainly data: Latin letters and no
 * Bangla letter, such as a product name ("GUM-15 - 100ml Solvent Cement A1")
 * or a code, which is shown as it was typed (owner, 30 Dec 2026).
 */
internal fun localDigitsUnlessData(text: String): String {
    val latin = text.any { it in 'A'..'Z' || it in 'a'..'z' }
    val bangla = text.any { it in '\u0980'..'\u09E5' || it in '\u09F0'..'\u09FF' }
    return if (latin && !bangla) text else LocalDigits.of(text)
}
