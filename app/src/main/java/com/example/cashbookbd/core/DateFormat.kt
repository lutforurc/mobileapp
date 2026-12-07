package com.example.cashbookbd.core

/**
 * The one shape a date is shown in: dd/MM/yyyy (the web's formatDayMonthYear).
 *
 * The API speaks ISO — `2026-09-10`, and a timestamp where a column is DATETIME
 * — and every screen in both clients puts day first. Until now each screen that
 * needed it kept its own private copy of the conversion, which is how the
 * subscription screens came to print the raw ISO string in the middle of a
 * sentence.
 *
 * The year stays four digits on purpose: "10/09/26" invites the reader to
 * wonder which century, and these dates are read by people deciding whether to
 * pay a bill.
 */
object DateFormat {

    private val ISO = Regex("""^(\d{4})-(\d{1,2})-(\d{1,2})$""")
    private val DAY_FIRST = Regex("""^(\d{1,2})/(\d{1,2})/(\d{2,4})$""")

    /**
     * [value] as dd/MM/yyyy, whichever way round it arrives.
     *
     * A blank answers [blank]. Anything this cannot read is handed back
     * untouched rather than blanked — a date nobody anticipated is still worth
     * more on screen than a dash.
     */
    /**
     * [value] as dd/MM/yyyy after moving a UTC timestamp to this phone's zone.
     * For a date column the API serialises as UTC ("2026-10-05T18:00:00.000000Z"
     * is midnight 6 Oct in Dhaka): [dayMonthYear] cuts the text and would show
     * the day before. Anything that is not such a timestamp goes to [dayMonthYear].
     */
    fun dayMonthYearLocal(value: String?, blank: String = "-"): String =
        dayMonthYear(value?.trim()?.let { utcToLocalDate(it) } ?: value, blank)

    private fun utcToLocalDate(text: String): String? {
        if (text.length < 19 || text[10] != 'T' || !text.endsWith("Z")) return null
        return runCatching {
            val utc = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US)
                .apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
                .parse(text.take(19))!!
            java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(utc)
        }.getOrNull()
    }

    /** The branch's Date Format setting → its Java pattern (web appDateCore.ts DATE_FORMATS). */
    val BRANCH_PATTERNS = linkedMapOf(
        "dd/mm/yyyy" to "dd/MM/yyyy",
        "dd/mm/yy" to "dd/MM/yy",
        "dd-mm-yyyy" to "dd-MM-yyyy",
        "dd-mm-yy" to "dd-MM-yy",
        "dd.mm.yyyy" to "dd.MM.yyyy",
        "mm/dd/yyyy" to "MM/dd/yyyy",
        "yyyy-mm-dd" to "yyyy-MM-dd",
        "dd MMM yyyy" to "dd MMM yyyy",
    )

    /** Set by the session when settings load, like AmountFormat's decimal places. */
    @Volatile
    private var branchPattern: String = "dd/MM/yyyy"

    /** Unset or unknown is dd/mm/yyyy, what every screen showed before the setting. */
    fun setBranchFormat(id: String?) {
        branchPattern = BRANCH_PATTERNS[id?.trim()] ?: "dd/MM/yyyy"
    }

    /**
     * [value] in the branch's Date Format (the web's formatAppDate). Reads what
     * [dayMonthYear] reads; anything else comes back untouched.
     */
    fun branch(value: String?, blank: String = "-", pattern: String = branchPattern): String {
        val text = value?.trim().orEmpty()
        if (text.isEmpty()) return blank
        val date = text.take(10)
        val (y, m, d) = ISO.find(date)?.destructured?.let { (y, m, d) -> Triple(y.toInt(), m.toInt(), d.toInt()) }
            ?: DAY_FIRST.find(date)?.destructured?.let { (d, m, y) -> Triple(if (y.length == 2) 2000 + y.toInt() else y.toInt(), m.toInt(), d.toInt()) }
            ?: return LocalDigits.of(text)
        if (m !in 1..12 || d !in 1..31) return LocalDigits.of(text)
        val cal = java.util.GregorianCalendar(y, m - 1, d)
        return LocalDigits.of(java.text.SimpleDateFormat(pattern, java.util.Locale.ENGLISH).format(cal.time))
    }

    private val STAMP = Regex("""^(\d{4})-(\d{2})-(\d{2})(?:[T ](\d{2}):(\d{2})(?::(\d{2})(?:\.\d+)?)?)?(Z|[+-]\d{2}:?\d{2})?$""")

    /**
     * A raw API date or timestamp in the branch's Date Format, or null when
     * [text] is not one (the caller keeps its text). The web's formatAppDate
     * rules: plain date text is split, never moved; only text naming its own
     * zone ("...Z", "+06:00") is an instant and shown in this phone's day.
     * [time] adds HH:mm when the value carries a clock time.
     */
    // ponytail: local midnight prints as the date alone, because a DATE column
    // the API serialises as UTC lands there; a real event at 00:00 loses its
    // time. Give the column its own flag if that ever matters.
    fun auto(text: String?, time: Boolean = true): String? {
        val m = STAMP.find(text?.trim().orEmpty()) ?: return null
        val (y, mo, d, hh, mi, ss, zone) = m.destructured
        val cal = if (zone.isEmpty()) {
            java.util.GregorianCalendar(y.toInt(), mo.toInt() - 1, d.toInt(), hh.toIntOrNull() ?: 0, mi.toIntOrNull() ?: 0)
        } else {
            val offset = if (zone == "Z") 0 else {
                val digits = zone.drop(1).replace(":", "")
                (if (zone[0] == '-') -1 else 1) * (digits.take(2).toInt() * 60 + digits.drop(2).toInt())
            }
            val utc = java.util.GregorianCalendar(java.util.TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(y.toInt(), mo.toInt() - 1, d.toInt(), hh.toIntOrNull() ?: 0, mi.toIntOrNull() ?: 0, ss.toIntOrNull() ?: 0)
                add(java.util.Calendar.MINUTE, -offset)
            }
            java.util.GregorianCalendar().apply { timeInMillis = utc.timeInMillis }
        }
        val date = java.text.SimpleDateFormat(branchPattern, java.util.Locale.ENGLISH).format(cal.time)
        val h = cal.get(java.util.Calendar.HOUR_OF_DAY)
        val min = cal.get(java.util.Calendar.MINUTE)
        val clock = if (time && hh.isNotEmpty() && (h != 0 || min != 0)) " %02d:%02d".format(h, min) else ""
        return LocalDigits.of(date + clock)
    }

    fun dayMonthYear(value: String?, blank: String = "-"): String {
        val text = value?.trim().orEmpty()
        if (text.isEmpty()) return blank

        // Trims a timestamp down to its date before matching.
        val date = text.take(10)

        ISO.find(date)?.let { m ->
            val (year, month, day) = m.destructured
            return LocalDigits.of("${day.padStart(2, '0')}/${month.padStart(2, '0')}/$year")
        }

        DAY_FIRST.find(date)?.let { m ->
            val (day, month, rawYear) = m.destructured
            val year = if (rawYear.length == 2) "20$rawYear" else rawYear
            return LocalDigits.of("${day.padStart(2, '0')}/${month.padStart(2, '0')}/$year")
        }

        return LocalDigits.of(text)
    }

    /**
     * [value] as dd/MM/yy, keeping any time that follows the date.
     *
     * The compact form is for the My Devices cards, where the timestamp shares
     * a narrow row with its label. It is deliberately NOT the default: a
     * two-digit year is for a log line, not for a bill.
     */
    fun dayMonthYearShort(value: String?, blank: String = "-"): String {
        val text = value?.trim().orEmpty()
        if (text.isEmpty()) return blank

        val date = text.take(10)
        // A DATETIME with a `T` and a trailing `Z` reads like a log line; the
        // compact display keeps the clock but in the same shape as the rest.
        val time = text.drop(10)
            .replaceFirst('T', ' ')
            .removeSuffix("Z")

        ISO.find(date)?.let { m ->
            val (year, month, day) = m.destructured
            return LocalDigits.of("${day.padStart(2, '0')}/${month.padStart(2, '0')}/${year.takeLast(2)}$time")
        }

        DAY_FIRST.find(date)?.let { m ->
            val (day, month, rawYear) = m.destructured
            val year = if (rawYear.length == 2) rawYear else rawYear.takeLast(2)
            return LocalDigits.of("${day.padStart(2, '0')}/${month.padStart(2, '0')}/$year$time")
        }

        return LocalDigits.of(text)
    }
}
