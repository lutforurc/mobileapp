package com.example.cashbookbd.core

import org.junit.Assert.assertEquals
import org.junit.Test

class MinutesSpanTest {
    @Test fun spans() {
        assertEquals("9d 5h 52m", MinutesSpan.format(9 * 1440L + 5 * 60 + 52))
        assertEquals("0m", MinutesSpan.format(0))
        assertEquals("1d", MinutesSpan.format(1440))
        assertEquals("2h 3m", MinutesSpan.format(123))
        assertEquals("0m", MinutesSpan.format(-5))
    }
}
