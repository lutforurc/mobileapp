package com.example.cashbookbd.core

/**
 * Minutes as days, hours and minutes (web 9981da2e): 13312 -> "9d 5h 52m".
 * Zero parts are left out; 0 reads "0m".
 */
object MinutesSpan {
    fun format(minutes: Long): String {
        val total = minutes.coerceAtLeast(0)
        val d = total / 1440
        val h = total % 1440 / 60
        val m = total % 60
        return buildList {
            if (d > 0) add("${d}d")
            if (h > 0) add("${h}h")
            if (m > 0 || (d == 0L && h == 0L)) add("${m}m")
        }.joinToString(" ")
    }
}
