package com.example.cashbookbd.ui.quotation

import org.junit.Assert.assertEquals
import org.junit.Test

/** Web quotationShared: line = qty × rate, total = subtotal + VAT − discount; blanks count as 0. */
class QuotationTotalsTest {

    @Test
    fun totalsMatchTheWeb() {
        val t = quotationTotals(listOf("2" to "150.5", "1.5" to "100", "" to "99", "3" to ""), discount = "20", vat = "15")
        assertEquals(451.0, t.subtotal, 1e-9)
        assertEquals(15.0, t.vat, 1e-9)
        assertEquals(20.0, t.discount, 1e-9)
        assertEquals(446.0, t.total, 1e-9)
        assertEquals(0.0, quotationTotals(emptyList(), "", "").total, 1e-9)
    }

    @Test
    fun quotationNumberAddsRevisionAfterTheFirst() {
        assertEquals("Q-1", quotationNo("Q-1", 0))
        assertEquals("Q-1 Rev 2", quotationNo("Q-1", 2))
    }
}
