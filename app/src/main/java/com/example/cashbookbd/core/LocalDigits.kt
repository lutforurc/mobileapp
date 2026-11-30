package com.example.cashbookbd.core

/**
 * Shows digits in the language the app is drawing in.
 *
 * The app stores, sends and parses every figure in ASCII: amounts are read with
 * [java.util.Locale.US] and dates are parsed from Latin strings, so converting
 * the stored value would break the arithmetic. This maps only what is *drawn*.
 *
 * [isBangla] mirrors the activity's resolved language; [MainActivity] sets it
 * before the first frame and the language functions update it when the choice
 * changes. English leaves text untouched.
 */
object LocalDigits {

    @Volatile
    private var bangla: Boolean = false

    fun setBangla(on: Boolean) {
        bangla = on
    }

    val isBangla: Boolean get() = bangla

    /** [text] with 0-9 replaced by ০-৯ while Bangla is the screen language. */
    fun of(text: String?): String {
        val value = text.orEmpty()
        if (!bangla || value.isEmpty()) return value

        val out = StringBuilder(value.length)
        for (ch in value) {
            out.append(if (ch in '0'..'9') ('০' + (ch - '0')) else ch)
        }
        return out.toString()
    }
}
