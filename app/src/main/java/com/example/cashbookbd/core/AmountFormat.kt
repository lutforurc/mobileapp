package com.example.cashbookbd.core

import java.math.BigDecimal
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

    @Volatile
    private var roundingMode: String? = null

    /** Branch Settings -> Rounding: "normal" (default), "up" or "down". */
    fun setRounding(mode: String?) {
        roundingMode = mode
    }

    /**
     * An invoice total brought to the branch's Decimal Places the way Rounding
     * says -- the rule the API saves with (web branchMoney.ts). Only for invoice
     * totals; line qty/rate never pass through here.
     */
    fun branchMoney(value: Double, places: Int = decimalPlaces, mode: String? = roundingMode): Double =
        BigDecimal.valueOf(value)
            // 6 places first, so float noise (100.0000000001) is not rounded up.
            .setScale(6, RoundingMode.HALF_UP)
            .setScale(
                places.coerceIn(0, 4),
                when (mode) {
                    "up" -> RoundingMode.CEILING
                    "down" -> RoundingMode.FLOOR
                    else -> RoundingMode.HALF_UP
                },
            )
            .toDouble()

    /**
     * Formats [value] with grouping and exactly [places] fraction digits, cutting
     * off extra digits rather than rounding (per the branch setting's intent:
     * decimal_places=0 turns 2,000.99 into 2,000, not 2,001).
     *
     * A nought prints as "-" (owner, 2026-12-07: "wherever the app shows 0, it
     * shows -"). That is decided on what would be printed, not on the value, so
     * 0.004 at two places -- "0.00" -- is a dash too. Text for an input box must
     * not come through here: a field holds a number, never a dash.
     */
    fun format(value: Double, places: Int = decimalPlaces): String {
        val f = formatterFor(places)
        val plain = f.format(value)
        if (plain.none { it in '1'..'9' || it in '১'..'৯' }) return "-"
        return lakhGroup(plain, f.decimalFormatSymbols.decimalSeparator)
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

    /** A whole-number figure (a count on a tile, a total of rows): grouped, and "-" for none. */
    fun count(n: Number): String = format(n.toDouble(), 0)

    /** The same as [format] since every nought became a dash; kept for its callers. */
    fun formatOrDash(value: Double, places: Int = decimalPlaces): String = format(value, places)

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
