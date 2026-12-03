package com.example.cashbookbd.core

import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * The single place every transaction amount is formatted, so the current
 * branch's `decimal_places` setting is honoured everywhere at once — the same
 * "one shared component" rule the buttons and fields follow.
 *
 * Before this, roughly a dozen screens each declared their own DecimalFormat,
 * mostly `#,##0.##` but with a couple on `#,##0.00` and `#,##0`, so amounts did
 * not even agree with each other. They now all route through [format].
 *
 * The decimal-place count is a single app-wide value — the current branch — that
 * changes only on login, settings refresh, or branch switch. [SessionManager]
 * pushes it here via [setDecimalPlaces] whenever settings load, so callers
 * (Composables and repositories alike) can format without threading it through.
 * Reads are a plain field, not Compose state: the screens that show amounts are
 * re-fetched / re-navigated on a branch switch, so they pick up the new value
 * when they rebuild.
 */
object AmountFormat {

    /** Used until settings load, and when the branch has no value stored. */
    const val DEFAULT_DECIMAL_PLACES = 2

    /** A sane upper bound; guards against a stray large meta value. */
    private const val MAX_DECIMAL_PLACES = 6

    @Volatile
    private var decimalPlaces: Int = DEFAULT_DECIMAL_PLACES

    /** Called by the session layer when settings load. Null resets to the default. */
    fun setDecimalPlaces(places: Int?) {
        decimalPlaces = places?.coerceIn(0, MAX_DECIMAL_PLACES) ?: DEFAULT_DECIMAL_PLACES
    }

    val current: Int get() = decimalPlaces

    /**
     * Formats [value] with grouping and exactly [places] fraction digits, cutting
     * off extra digits rather than rounding (per the branch setting's intent:
     * decimal_places=0 turns 2,000.99 into 2,000, not 2,001).
     */
    fun format(value: Double, places: Int = decimalPlaces): String {
        val f = formatterFor(places)
        return lakhGroup(f.format(value), f.decimalFormatSymbols.decimalSeparator)
    }

    /**
     * The Bangladeshi grouping: the last three digits, then pairs —
     * 4675000 → 46,75,000, 12345678 → 1,23,45,678. DecimalFormat only groups
     * evenly, so the formatter writes no separators and the integer part is
     * grouped here. Works on Bengali digits too: it only counts characters.
     */
    private fun lakhGroup(plain: String, decimalSeparator: Char): String {
        val sign = if (plain.startsWith("-")) "-" else ""
        val body = plain.removePrefix("-")
        val dot = body.indexOf(decimalSeparator)
        val int = if (dot >= 0) body.substring(0, dot) else body
        val frac = if (dot >= 0) body.substring(dot) else ""
        if (int.length <= 3) return sign + int + frac
        val head = int.dropLast(3)
        val pairs = head.reversed().chunked(2).joinToString(",").reversed()
        return "$sign$pairs,${int.takeLast(3)}$frac"
    }

    /**
     * As [format], but a zero amount renders as "-". Report and list tables read
     * cleaner when empty cells are a dash instead of a column of zeros.
     */
    fun formatOrDash(value: Double, places: Int = decimalPlaces): String =
        if (value == 0.0) "-" else format(value, places)

    /**
     * DecimalFormat is not thread-safe and amounts are formatted from many
     * screens at once, so each thread keeps its own, one per (places, language)
     * — at most 14 — instead of building one for every cell of a report.
     */
    private val formatters = ThreadLocal<HashMap<Int, DecimalFormat>>()

    private fun formatterFor(places: Int): DecimalFormat {
        val bangla = LocalDigits.isBangla
        val cache = formatters.get() ?: HashMap<Int, DecimalFormat>().also { formatters.set(it) }
        return cache.getOrPut(if (bangla) places + 100 else places) {
            val pattern = if (places > 0) "0." + "0".repeat(places) else "0"
            // Bangla screens draw Bengali digits; the value itself stays a Double and
            // every parse still reads ASCII, so only the glyphs change.
            val locale = if (bangla) Locale.forLanguageTag("bn-BD") else Locale.US
            DecimalFormat(pattern, DecimalFormatSymbols(locale)).apply {
                roundingMode = RoundingMode.DOWN
            }
        }
    }
}
