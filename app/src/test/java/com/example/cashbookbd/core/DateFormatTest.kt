package com.example.cashbookbd.core

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The web's formatDayMonthYear (react utils-functions/formatDate.tsx), case for
 * case — a subscription's end date must read the same on the phone as in the
 * browser, because the two say the same sentence about the same bill.
 */
class DateFormatTest {

    @Test
    fun `ISO goes in and day-first comes out`() {
        assertEquals("10/09/2026", DateFormat.dayMonthYear("2026-09-10"))
        assertEquals("05/01/2026", DateFormat.dayMonthYear("2026-1-5"))
    }

    @Test
    fun `a timestamp keeps its date and loses its time`() {
        // grace_period_end_at is a DATETIME, and "24/09/2026 23:59:59" on a
        // card headed "Grace period ended" is three numbers nobody asked for.
        assertEquals("24/09/2026", DateFormat.dayMonthYear("2026-09-24 23:59:59"))
        assertEquals("24/09/2026", DateFormat.dayMonthYear("2026-09-24T23:59:59Z"))
    }

    @Test
    fun `already day-first is normalised, not mangled`() {
        assertEquals("10/09/2026", DateFormat.dayMonthYear("10/09/2026"))
        assertEquals("05/01/2026", DateFormat.dayMonthYear("5/1/2026"))
        // Four digits on purpose: "10/09/26" invites the reader to wonder which
        // century, and these dates decide whether somebody pays a bill.
        assertEquals("10/09/2026", DateFormat.dayMonthYear("10/09/26"))
    }

    @Test
    fun `nothing to show answers the blank the caller asked for`() {
        assertEquals("-", DateFormat.dayMonthYear(null))
        assertEquals("-", DateFormat.dayMonthYear(""))
        assertEquals("-", DateFormat.dayMonthYear("   "))
        assertEquals("", DateFormat.dayMonthYear(null, blank = ""))
    }

    @Test
    fun `device timestamps use a short year and keep their time`() {
        assertEquals("14/11/26 10:32:52", DateFormat.dayMonthYearShort("2026-11-14 10:32:52"))
        assertEquals("13/11/26 12:06:55", DateFormat.dayMonthYearShort("2026-11-13T12:06:55Z"))
        assertEquals("14/11/26", DateFormat.dayMonthYearShort("14/11/2026"))
        assertEquals("14/11/26", DateFormat.dayMonthYearShort("14/11/26"))
        assertEquals("-", DateFormat.dayMonthYearShort(null))
    }

    @Test
    fun `what it cannot read is handed back, not swallowed`() {
        // A date in a shape nobody anticipated is still worth more on screen
        // than a dash.
        assertEquals("Ongoing", DateFormat.dayMonthYear("Ongoing"))
        assertEquals("10/09/2026", DateFormat.dayMonthYear("  2026-09-10  "))
    }

    @Test
    fun `a raw date or timestamp reads in the branch format`() {
        val zone = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Dhaka"))
            // A DATE column sent as UTC is local midnight: the date alone.
            assertEquals("07/12/2026", DateFormat.auto("2026-12-06T18:00:00.000000Z"))
            assertEquals("07/12/2026 14:30", DateFormat.auto("2026-12-07T08:30:00+00:00"))
            assertEquals("06/12/2026", DateFormat.auto("2026-12-06"))
            assertEquals("06/12/2026 09:05", DateFormat.auto("2026-12-06 09:05:00"))
            assertEquals("06/12/2026", DateFormat.auto("2026-12-06 09:05:00", time = false))
            assertEquals(null, DateFormat.auto("MR-20261207-L9WFLZ"))
            assertEquals(null, DateFormat.auto("2026"))
            DateFormat.setBranchFormat("dd MMM yyyy")
            assertEquals("07 Dec 2026", DateFormat.auto("2026-12-06T18:00:00.000000Z"))
        } finally {
            DateFormat.setBranchFormat(null)
            java.util.TimeZone.setDefault(zone)
        }
    }

    @Test
    fun `a UTC date column reads as the local day`() {
        val zone = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Dhaka"))
            assertEquals("06/10/2026", DateFormat.dayMonthYearLocal("2026-10-05T18:00:00.000000Z"))
            assertEquals("06/10/2026", DateFormat.dayMonthYearLocal("2026-10-06"))
        } finally {
            java.util.TimeZone.setDefault(zone)
        }
    }
}
