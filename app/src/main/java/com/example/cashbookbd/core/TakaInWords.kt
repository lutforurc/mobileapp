package com.example.cashbookbd.core

import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * An amount spelled out in lakh and crore, as the web's numberToWords does.
 * ponytail: English and "... Taka Only" always; port the web's Bangla words and
 * the branch's money_format if someone asks for them.
 */
object TakaInWords {

    private val ONES = listOf(
        "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten", "Eleven", "Twelve",
        "Thirteen", "Fourteen", "Fifteen", "Sixteen", "Seventeen", "Eighteen", "Nineteen",
    )
    private val TENS = listOf("", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety")

    fun of(amount: Double): String {
        val paisa = (abs(amount) * 100).roundToLong()
        return listOf(
            if (amount < 0) "Minus" else "",
            spell(paisa / 100).ifBlank { "Zero" },
            "Taka",
            if (paisa % 100 > 0) "And ${spell(paisa % 100)} Paisa" else "",
            "Only",
        ).filter { it.isNotBlank() }.joinToString(" ")
    }

    private fun spell(n: Long): String = when {
        n < 20 -> ONES[n.toInt()]
        n < 100 -> join(TENS[(n / 10).toInt()], n % 10)
        n < 1_000 -> join("${spell(n / 100)} Hundred", n % 100)
        n < 100_000 -> join("${spell(n / 1_000)} Thousand", n % 1_000)
        n < 10_000_000 -> join("${spell(n / 100_000)} Lakh", n % 100_000)
        else -> join("${spell(n / 10_000_000)} Crore", n % 10_000_000)
    }

    private fun join(head: String, rest: Long): String = if (rest == 0L) head else "$head ${spell(rest)}"
}
