package com.example.cashbookbd.report

import com.example.cashbookbd.ui.components.datePresets
import com.example.cashbookbd.ui.reports.model.SimpleDate
import org.junit.Assert.assertEquals
import org.junit.Test

class DatePresetsTest {
    private fun d(y: Int, m: Int, day: Int) = SimpleDate(y, m, day)
    private fun range(today: SimpleDate, fy: Int = 7) = datePresets(today, range = true, fyStartMonth = fy).map { it.start to it.end }

    @Test fun singleDateOffersOnlyTodayAndYesterday() {
        assertEquals(2, datePresets(d(2026, 3, 1), range = false).size)
    }

    @Test fun leapYearLastMonthAndYesterday() {
        val r = range(d(2028, 3, 1))
        assertEquals(d(2028, 2, 29) to d(2028, 2, 29), r[1]) // yesterday
        assertEquals(d(2028, 2, 1) to d(2028, 2, 29), r[3])  // last month
        assertEquals(d(2028, 3, 1) to d(2028, 3, 1), r[2])   // this month
    }

    @Test fun monthEnd31ToThirtyDayMonth() {
        val r = range(d(2026, 5, 31))
        assertEquals(d(2026, 4, 1) to d(2026, 4, 30), r[3])
        assertEquals(d(2026, 5, 1) to d(2026, 5, 31), r[2])
    }

    @Test fun financialYearStartingInJuly() {
        assertEquals(d(2025, 7, 1) to d(2026, 3, 10), range(d(2026, 3, 10))[4])
        assertEquals(d(2026, 7, 1) to d(2026, 7, 1), range(d(2026, 7, 1))[4])
        assertEquals(d(2025, 7, 1) to d(2026, 6, 30), range(d(2026, 6, 30))[4])
    }

    @Test fun financialYearStartingInJanuary() {
        assertEquals(d(2026, 1, 1) to d(2026, 12, 15), range(d(2026, 12, 15), fy = 1)[4])
    }

    @Test fun yearBoundaryLastMonth() {
        assertEquals(d(2025, 12, 1) to d(2025, 12, 31), range(d(2026, 1, 15))[3])
    }
}
