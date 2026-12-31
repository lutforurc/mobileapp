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

    /** [text] with 0-9 replaced by ০-৯ while Bangla is the screen language (see [banglaDigits]). */
    fun of(text: String?): String {
        val value = text.orEmpty()
        if (!bangla || value.isEmpty()) return value
        return banglaDigits(value)
    }

    private val TIME_MARK = Regex("\\b[AaPp]\\.?[Mm]\\.?(?![A-Za-z])")
    private val WORD = Regex("[A-Za-z0-9]+")
    private fun hasLatin(s: String) = s.any { it in 'A'..'Z' || it in 'a'..'z' }
    private fun hasBangla(s: String) = s.any { it in '\u0980'..'\u09FF' }
    private fun turn(s: String) = buildString(s.length) { s.forEach { append(if (it in '0'..'9') '০' + (it - '0') else it) } }

    /**
     * ⚠️ ONLY WHAT IS BANGLA GETS BANGLA DIGITS (owner, 31 Dec 2026), as the
     * web's toLocalDigits. English left untranslated -- "SenseFace 7B - Main
     * Gate", a serial "VJE42549000073" -- keeps its digits: English letters and
     * no Bangla letter, the text stays as it is. Mixed text turns every digit
     * but those inside a word with English letters ("৫ জন SenseFace 7B-এ").
     * Figures, dates and times (letters none, or only AM/PM) still turn.
     */
    fun banglaDigits(value: String): String {
        if (value.none { it in '0'..'9' }) return value
        val letters = value.replace(TIME_MARK, "")
        if (hasLatin(letters) && !hasBangla(letters)) return value
        return WORD.replace(value) { m -> if (hasLatin(m.value.replace(TIME_MARK, ""))) m.value else turn(m.value) }
    }
}
