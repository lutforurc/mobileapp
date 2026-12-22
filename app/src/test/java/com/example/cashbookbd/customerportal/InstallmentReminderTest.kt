package com.example.cashbookbd.customerportal

import com.example.cashbookbd.data.repository.PortalInstallment
import com.example.cashbookbd.ui.customerportal.DueSoon
import com.example.cashbookbd.ui.customerportal.dueSoon
import com.example.cashbookbd.ui.reports.model.SimpleDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InstallmentReminderTest {
    private fun item(due: String, owed: Double = 500.0) = PortalInstallment("3-1", "2", due, 500.0, 500.0 - owed, owed, "pending")
    private fun days(due: String, today: SimpleDate, owed: Double = 500.0) = dueSoon(listOf(item(due, owed)), today).map { it.daysLeft }

    @Test fun remindsFromThreeDaysBeforeToTheDayItself() {
        val due = "01/01/2027" // Over a month and a year end.
        assertEquals(emptyList<Int>(), days(due, SimpleDate(2026, 12, 28)))
        assertEquals(listOf(3), days(due, SimpleDate(2026, 12, 29)))
        assertEquals(listOf(1), days(due, SimpleDate(2026, 12, 31)))
        assertEquals(listOf(0), days(due, SimpleDate(2027, 1, 1)))
        assertEquals(emptyList<Int>(), days(due, SimpleDate(2027, 1, 2)))
    }

    @Test fun paidOrUndatedIsLeftAlone() {
        val today = SimpleDate(2026, 12, 22)
        assertTrue(days("22/12/2026", today, owed = 0.0).isEmpty() && days("", today).isEmpty())
        assertEquals(listOf(0), days("22/12/2026", today, owed = 100.0)) // Part paid still owes.
    }

    @Test fun eachReminderIsGivenOnce() {
        val i = item("25/12/2026")
        assertEquals(DueSoon(i, 3).key, DueSoon(i, 2).key)
        assertNotEquals(DueSoon(i, 2).key, DueSoon(i, 1).key)
        assertNotEquals(DueSoon(i, 1).key, DueSoon(i, 0).key)
    }

    @Test fun nearestComesFirst() {
        val near = dueSoon(listOf(item("25/12/2026"), item("23/12/2026")), SimpleDate(2026, 12, 22))
        assertEquals(listOf(1, 3), near.map { it.daysLeft })
    }
}
