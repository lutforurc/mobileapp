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

    /** The formatter is cached per thread; a reused one must print the same. */
    @Test fun `cached formatter prints the same every time`() {
        repeat(3) {
            assertEquals("46,75,000.00", AmountFormat.format(4675000.0, 2))
            assertEquals("-46,75,000", AmountFormat.format(-4675000.0, 0))
            assertEquals("2,000", AmountFormat.format(2000.99, 0))
            assertEquals("0.00", AmountFormat.format(0.0, 2))
            assertEquals("-", AmountFormat.formatOrDash(0.0, 2))
            assertEquals("1,000.5", AmountFormat.formatOrDash(1000.5, 1))
        }
    }

    @Test fun `bangla digits and switching back`() {
        try {
            LocalDigits.setBangla(true)
            assertEquals("৪৬,৭৫,০০০", AmountFormat.format(4675000.0, 0))
            assertEquals("-১২,৩৪,৫৬৭.৫০", AmountFormat.format(-1234567.5, 2))
            assertEquals("-", AmountFormat.formatOrDash(0.0, 2))
        } finally {
            LocalDigits.setBangla(false)
        }
        assertEquals("46,75,000", AmountFormat.format(4675000.0, 0))
    }
}
