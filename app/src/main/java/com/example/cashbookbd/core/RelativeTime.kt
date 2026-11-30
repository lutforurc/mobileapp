package com.example.cashbookbd.core

/**
 * The server's relative last-update line ("2 months ago") in the screen's
 * language.
 *
 * The API sends that phrase already written, so it cannot be looked up in
 * `strings.xml`; on a Bangla screen it read as an English tail under an
 * otherwise Bangla card. [localize] rewrites the pattern it ships and converts
 * the count's digits, leaving anything it does not recognise untouched.
 */
object RelativeTime {

    private data class Unit(val regex: Regex, val word: String)

    private val UNITS = listOf(
        Unit(Regex("""^(\d+)\s+seconds?\s+ago$""", RegexOption.IGNORE_CASE), "সেকেন্ড"),
        Unit(Regex("""^(\d+)\s+minutes?\s+ago$""", RegexOption.IGNORE_CASE), "মিনিট"),
        Unit(Regex("""^(\d+)\s+hours?\s+ago$""", RegexOption.IGNORE_CASE), "ঘণ্টা"),
        Unit(Regex("""^(\d+)\s+days?\s+ago$""", RegexOption.IGNORE_CASE), "দিন"),
        Unit(Regex("""^(\d+)\s+weeks?\s+ago$""", RegexOption.IGNORE_CASE), "সপ্তাহ"),
        Unit(Regex("""^(\d+)\s+months?\s+ago$""", RegexOption.IGNORE_CASE), "মাস"),
        Unit(Regex("""^(\d+)\s+years?\s+ago$""", RegexOption.IGNORE_CASE), "বছর"),
    )

    fun localize(text: String?): String {
        val value = text?.trim().orEmpty()
        if (value.isEmpty() || !LocalDigits.isBangla) return value

        if (value.equals("just now", ignoreCase = true) ||
            value.equals("a moment ago", ignoreCase = true)
        ) {
            return "এইমাত্র"
        }

        for (unit in UNITS) {
            val match = unit.regex.find(value) ?: continue
            return "${LocalDigits.of(match.groupValues[1])} ${unit.word} আগে"
        }

        return LocalDigits.of(value)
    }
}
