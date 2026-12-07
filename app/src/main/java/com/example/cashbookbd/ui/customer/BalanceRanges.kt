package com.example.cashbookbd.ui.customer

import java.math.BigDecimal

/**
 * The balance ranges beside the Customers list's search box — the web's
 * BalanceRangeMenu (React 79d59b0d). A range is only a shorthand for what the
 * box already understands ("> 0 and < 1000"); the server's
 * PartyController::balanceComparisons does the narrowing. The branch's own
 * list lives in `metas` (customer_balance_ranges); until one is saved the
 * defaults below are offered.
 */
data class BalanceRange(val name: String, val from: Double?, val to: Double?)

/** A row of the Arrange editor, as typed. */
data class BalanceRangeDraft(val name: String = "", val from: String = "", val to: String = "")

object BalanceRanges {
    const val MAX_RANGES = 20

    /** The defaults, with their names in both languages (web locales `balanceRanges`). */
    private class Default(val from: Double?, val to: Double?, val en: String, val bn: String)

    private val DEFAULTS = listOf(
        Default(0.0, null, "All due", "সব বাকি"),
        Default(0.0, 1000.0, "0 – 1,000", "০ – ১,০০০"),
        Default(1000.0, 10000.0, "1,000 – 10,000", "১,০০০ – ১০,০০০"),
        Default(10000.0, 100000.0, "10,000 – 1 lakh", "১০,০০০ – ১ লাখ"),
        Default(100000.0, null, "Over 1 lakh", "১ লাখের বেশি"),
        Default(null, 0.0, "Advance / payable (< 0)", "অগ্রিম / পাওনা (< 0)"),
    )

    fun defaults(bangla: Boolean): List<BalanceRange> =
        DEFAULTS.map { BalanceRange(if (bangla) it.bn else it.en, it.from, it.to) }

    /**
     * The list the menu offers: the branch's saved one, or the defaults while it
     * has none. A saved row that is still a default — same limits, and its name is
     * that default's name in either language — shows in the current language.
     */
    fun shown(saved: List<BalanceRange>, bangla: Boolean): List<BalanceRange> {
        if (saved.isEmpty()) return defaults(bangla)
        return saved.map { row ->
            val d = DEFAULTS.firstOrNull { it.from == row.from && it.to == row.to }
            if (d != null && (row.name == d.en || row.name == d.bn)) row.copy(name = if (bangla) d.bn else d.en) else row
        }
    }

    /** What a range types into the search box. Plain numbers, no separators. */
    fun expression(range: BalanceRange): String =
        listOfNotNull(range.from?.let { "> ${plain(it)}" }, range.to?.let { "< ${plain(it)}" })
            .joinToString(" and ")

    /** The range whose expression is the search text, if any. */
    fun matching(ranges: List<BalanceRange>, search: String): BalanceRange? =
        search.trim().takeIf { it.isNotEmpty() }?.let { s -> ranges.firstOrNull { expression(it) == s } }

    fun plain(value: Double): String = BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()

    /**
     * A from/to box: Bangla digits and thousand separators are accepted, blank is
     * no limit. Returns [Double.NaN] for text that is not a number.
     */
    fun readBound(raw: String): Double? {
        val text = raw.map { c -> if (c in '০'..'৯') '0' + (c - '০') else c }
            .joinToString("").replace(",", "").trim()
        if (text.isEmpty()) return null
        return text.toDoubleOrNull()?.takeIf { it.isFinite() } ?: Double.NaN
    }

    fun toDraft(range: BalanceRange) = BalanceRangeDraft(
        name = range.name,
        from = range.from?.let(::plain).orEmpty(),
        to = range.to?.let(::plain).orEmpty(),
    )

    enum class Problem { NAME, NUMBER, LIMIT, ORDER }

    /** A refused row: [row] counts from 1. */
    data class Invalid(val row: Int, val problem: Problem)

    /** The rows to save, or the first row the server would refuse. */
    fun validate(draft: List<BalanceRangeDraft>): Pair<List<BalanceRange>?, Invalid?> {
        val rows = draft.mapIndexed { i, row ->
            val n = i + 1
            val from = readBound(row.from)
            val to = readBound(row.to)
            val problem = when {
                row.name.isBlank() -> Problem.NAME
                from?.isNaN() == true || to?.isNaN() == true -> Problem.NUMBER
                from == null && to == null -> Problem.LIMIT
                from != null && to != null && from >= to -> Problem.ORDER
                else -> null
            }
            if (problem != null) return null to Invalid(n, problem)
            BalanceRange(row.name.trim(), from, to)
        }
        return rows to null
    }
}
