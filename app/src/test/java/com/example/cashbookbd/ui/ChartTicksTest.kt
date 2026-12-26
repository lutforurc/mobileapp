package com.example.cashbookbd.ui

import com.example.cashbookbd.ui.components.chartTicks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartTicksTest {
    @Test
    fun `the axis goes up in round steps and covers the highest figure`() {
        assertEquals(listOf(0.0, 200000.0, 400000.0, 600000.0, 800000.0, 1000000.0), chartTicks(930000.0))
        assertEquals(1000000.0, chartTicks(1000000.0).last(), 0.0)
        assertEquals(listOf(0.0, 1.0), chartTicks(0.0))
        for (m in listOf(0.4, 1.0, 7.0, 99.5, 1234.0, 261330.0, 98765432.0)) {
            val t = chartTicks(m)
            assertTrue("$m -> $t", t.last() >= m * 0.99999 && t.size in 3..7)
        }
    }
}
