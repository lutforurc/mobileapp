package com.example.cashbookbd.core

import org.junit.Assert.assertEquals
import org.junit.Test

/** Bangladeshi grouping: the last three digits, then pairs. */
class AmountFormatTest {
    @Test fun `lakh and crore grouping`() {
        assertEquals("999", AmountFormat.format(999.0, 0))
        assertEquals("1,000", AmountFormat.format(1000.0, 0))
        assertEquals("46,75,000", AmountFormat.format(4675000.0, 0))
        assertEquals("1,23,45,678.90", AmountFormat.format(12345678.9, 2))
        assertEquals("-12,34,567.50", AmountFormat.format(-1234567.5, 2))
    }
}
