package com.example.cashbookbd.ui

import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.ui.hrm.payroll.compareMonths
import com.example.cashbookbd.ui.reports.model.MonthYear
import com.google.gson.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WageSheetCompareTest {
    private fun row(id: Int, payable: Double) = JsonObject().apply {
        addProperty("employee_id", id)
        addProperty("payable", payable)
    }

    @Test
    fun `a fifth or more is a jump, biggest first`() {
        val c = compareMonths(
            rows = listOf(row(1, 11_900.0), row(2, 12_000.0), row(3, 5_000.0), row(4, 700.0), row(5, 0.0), row(6, 9_000.0)),
            previous = listOf(row(1, 10_000.0), row(2, 10_000.0), row(3, 10_000.0), row(4, 0.0), row(5, 0.0), row(7, 8_000.0)),
        )!!
        assertEquals(listOf(3, 2, 4), c.jumps.map { it.row.jInt("employee_id") }) // 19% is not one, 0 → 0 is not one
        assertEquals(listOf(6), c.joined.map { it.jInt("employee_id") })
        assertEquals(listOf(7), c.left.map { it.jInt("employee_id") })
        assertEquals(38_000.0, c.before, 0.0)
        assertEquals(38_600.0, c.now, 0.0)
        assertEquals(5, c.worthSeeing)
    }

    @Test
    fun `nothing to compare without a sheet on both sides`() {
        assertNull(compareMonths(listOf(row(1, 1.0)), emptyList()))
        assertNull(compareMonths(emptyList(), listOf(row(1, 1.0))))
    }

    @Test
    fun `January goes back to December`() {
        assertEquals(MonthYear(2025, 12), MonthYear(2026, 1).previous())
        assertEquals(MonthYear(2026, 10), MonthYear(2026, 11).previous())
    }
}
