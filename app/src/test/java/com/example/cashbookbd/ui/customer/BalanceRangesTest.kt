package com.example.cashbookbd.ui.customer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BalanceRangesTest {

    @Test
    fun expressionUsesPlainNumbers() {
        assertEquals("> 0", BalanceRanges.expression(BalanceRange("a", 0.0, null)))
        assertEquals("< 0", BalanceRanges.expression(BalanceRange("a", null, 0.0)))
        assertEquals("> 1000 and < 10000", BalanceRanges.expression(BalanceRange("a", 1000.0, 10000.0)))
        assertEquals("> -5000.5 and < 100000", BalanceRanges.expression(BalanceRange("a", -5000.5, 100000.0)))
    }

    @Test
    fun readBoundTakesBanglaDigitsAndSeparators() {
        assertEquals(1000.0, BalanceRanges.readBound("১,০০০")!!, 0.0)
        assertEquals(-5000.0, BalanceRanges.readBound(" -5,000 ")!!, 0.0)
        assertNull(BalanceRanges.readBound("  "))
        assertTrue(BalanceRanges.readBound("abc")!!.isNaN())
    }

    @Test
    fun defaultsWhenNoneSaved() {
        assertEquals("সব বাকি", BalanceRanges.shown(emptyList(), bangla = true).first().name)
        assertEquals(6, BalanceRanges.shown(emptyList(), bangla = false).size)
    }

    @Test
    fun savedDefaultNameFollowsLanguage() {
        val saved = listOf(
            BalanceRange("All due", 0.0, null), // English default name, shown in Bangla
            BalanceRange("০ – ১,০০০", 0.0, 1000.0), // Bangla default name, shown in English
            BalanceRange("Big ones", 100000.0, null), // renamed: kept as typed
            BalanceRange("Over 1 lakh", 50000.0, null), // default name, other limits: kept
        )
        assertEquals(listOf("সব বাকি", "০ – ১,০০০", "Big ones", "Over 1 lakh"),
            BalanceRanges.shown(saved, bangla = true).map { it.name })
        assertEquals(listOf("All due", "0 – 1,000", "Big ones", "Over 1 lakh"),
            BalanceRanges.shown(saved, bangla = false).map { it.name })
    }

    @Test
    fun matchingFindsTheRangeOfTheSearch() {
        val ranges = BalanceRanges.defaults(bangla = false)
        assertEquals("Over 1 lakh", BalanceRanges.matching(ranges, " > 100000 ")?.name)
        assertNull(BalanceRanges.matching(ranges, "rahim"))
    }

    @Test
    fun validateRefusesWhatTheServerWould() {
        fun problem(vararg rows: BalanceRangeDraft) = BalanceRanges.validate(rows.toList()).second
        assertEquals(BalanceRanges.Invalid(1, BalanceRanges.Problem.NAME), problem(BalanceRangeDraft(" ", "1", "")))
        assertEquals(BalanceRanges.Invalid(2, BalanceRanges.Problem.NUMBER),
            problem(BalanceRangeDraft("a", "1", ""), BalanceRangeDraft("b", "x", "")))
        assertEquals(BalanceRanges.Invalid(1, BalanceRanges.Problem.LIMIT), problem(BalanceRangeDraft("a", "", "")))
        assertEquals(BalanceRanges.Invalid(1, BalanceRanges.Problem.ORDER), problem(BalanceRangeDraft("a", "5", "5")))
        val (rows, invalid) = BalanceRanges.validate(listOf(BalanceRangeDraft(" a ", "১০০", "")))
        assertNull(invalid)
        assertEquals(listOf(BalanceRange("a", 100.0, null)), rows)
    }

    @Test
    fun defaultsRoundTripThroughTheEditor() {
        val drafts = BalanceRanges.defaults(bangla = true).map(BalanceRanges::toDraft)
        assertEquals(BalanceRanges.defaults(bangla = true), BalanceRanges.validate(drafts).first)
    }
}
