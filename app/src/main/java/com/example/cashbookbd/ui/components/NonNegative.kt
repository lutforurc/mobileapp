package com.example.cashbookbd.ui.components

import androidx.compose.ui.text.input.KeyboardType

/**
 * Negative numbers are not a user input anywhere in this app -- the web's
 * `utils-functions/nonNegative.ts`, ported as one rule so it holds on every
 * numeric field rather than on the ones somebody remembered.
 *
 * The shared [FieldTextInput] (and so [AppTextField], and the dropdowns' text
 * bodies) refuses an edit that would make a numeric field (a Decimal or Number
 * keyboard) negative. A party/money opening balance is the one exception: its
 * caller passes `allowNegative = true`.
 *
 * A minus is not always U+002D (a paste can carry a typographic dash or U+2212),
 * and (12.50) is accounting's other minus, so the check reads the whole value
 * the way the web does. A hyphen inside a non-number ("14-261000019", a date, a
 * phone number) is not a minus: only a value that READS as a negative number,
 * or one that starts with a minus (the first key of one), is refused.
 */
const val NEGATIVE_VALUE_MESSAGE = "Negative values are not allowed."

/** Every dash-like character a reader would call a minus. */
private val DASHES = Regex("[\\u002D\\u2010\\u2011\\u2012\\u2013\\u2014\\u2015\\u2212\\uFE58\\uFE63\\uFF0D]")

/** The spaces a paste may carry: ordinary, no-break, figure and thin. */
private val SPACES = Regex("[\\s\\u00A0\\u2007\\u202F]")

/** What is left once normalised is a plain number, or it is nothing. */
private val PLAIN_NUMBER = Regex("^-?(?:\\d+(?:\\.\\d*)?|\\.\\d+)(?:[eE][+-]?\\d+)?$")

/** Separators and currency marks a pasted figure keeps. */
private val NOISE = Regex("[,\\u09F3\\u09F2\\u0024\\u00A3\\u20B9\\u00A5]")

/** Bengali ০-৯ and Arabic-Indic ٠-٩ as 0-9, so ১২ reads as 12. */
private fun toAsciiDigits(text: String): String = buildString(text.length) {
    for (c in text) {
        append(
            when (c) {
                in '\u09E6'..'\u09EF' -> '0' + (c - '\u09E6')
                in '\u0660'..'\u0669' -> '0' + (c - '\u0660')
                else -> c
            },
        )
    }
}

/** Spaces gone, digits ASCII, every dash a '-', (x) written as -x. */
private fun normalise(raw: String): String {
    var text = toAsciiDigits(raw).replace(SPACES, "").replace(DASHES, "-")
    if (text.length >= 2 && text.first() == '(' && text.last() == ')') {
        text = "-" + text.substring(1, text.length - 1)
    }
    return text.replace(NOISE, "")
}

/**
 * The number a box holds, or null when the text is not a plain number. Null,
 * not zero: "text", "12-3", "" and "-" are all "not a number".
 */
fun parseNumericInput(raw: String): Double? {
    val text = normalise(raw)
    if (!PLAIN_NUMBER.matches(text)) return null
    return text.toDoubleOrNull()?.takeIf { it.isFinite() }
}

/** True when the whole value reads as a negative number. */
fun isNegativeNumeric(raw: String): Boolean = parseNumericInput(raw)?.let { it < 0 } ?: false

/** True for a number the caller handed over as one. */
fun isNegativeNumeric(raw: Number): Boolean = raw.toDouble().let { it.isFinite() && it < 0 }

/**
 * The field-level test: the value reads as negative, or it starts with a minus
 * or an opening parenthesis -- the first key of a negative number, which on its
 * own is not yet a number and would otherwise slip through.
 */
fun startsNegative(raw: String): Boolean {
    val text = normalise(raw)
    return text.startsWith("-") || raw.trimStart().startsWith("(") || isNegativeNumeric(raw)
}

/** A Decimal or Number keyboard: the boxes that take a figure. */
fun KeyboardType.isNumericEntry(): Boolean =
    this == KeyboardType.Decimal || this == KeyboardType.Number

/**
 * Where in a request payload the first negative number sits, or null -- a path
 * ("lines.2.amount") so a refusal can name the field to change. Walks maps,
 * lists and arrays; reads strings and numbers. For a before-submit check.
 */
fun findNegativePath(data: Any?, path: String = ""): String? {
    val here = path.ifEmpty { "(value)" }
    when (data) {
        null -> return null
        is String -> return if (isNegativeNumeric(data)) here else null
        is Number -> return if (isNegativeNumeric(data)) here else null
        is Map<*, *> -> {
            for ((key, value) in data) {
                findNegativePath(value, if (path.isEmpty()) "$key" else "$path.$key")?.let { return it }
            }
        }
        is Iterable<*> -> {
            data.forEachIndexed { i, value ->
                findNegativePath(value, if (path.isEmpty()) "$i" else "$path.$i")?.let { return it }
            }
        }
        is Array<*> -> return findNegativePath(data.asList(), path)
    }
    return null
}
