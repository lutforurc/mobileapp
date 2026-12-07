package com.example.cashbookbd.ui.delivery

import com.example.cashbookbd.core.DateFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Web Delivery.tsx qtyProblem / cancelAmount, and formatAppDate for the delivery dates. */
class DeliveryQtyTest {

    @Test
    fun `quantity problems as the web says them`() {
        assertNull(deliveryQtyProblem("", 5.0))
        assertNull(deliveryQtyProblem("0", 5.0))
        assertNull(deliveryQtyProblem("0.01", 5.0))
        assertNull(deliveryQtyProblem("5", 5.0))
        assertEquals(QtyProblem.TOO_SMALL, deliveryQtyProblem("0.004", 5.0))
        assertEquals(QtyProblem.OVER, deliveryQtyProblem("5.01", 5.0))
        assertEquals(QtyProblem.NOT_NUMBER, deliveryQtyProblem(".", 5.0))
        assertEquals(QtyProblem.NOT_NUMBER, deliveryQtyProblem("1.2.3", 5.0))
        // One message for a negative, not two.
        assertEquals(QtyProblem.NOT_NUMBER, deliveryQtyProblem("-1", 5.0))
    }

    @Test
    fun `a wrong cancel line adds nothing to the credit`() {
        assertNull(cancelLineAmount("99999", 4.0, 250.0))
        assertNull(cancelLineAmount("0.001", 4.0, 250.0))
        assertEquals(500.0, cancelLineAmount("2", 4.0, 250.0)!!, 0.0)
        assertEquals(0.0, cancelLineAmount("", 4.0, 250.0)!!, 0.0)
    }

    @Test
    fun `dates follow the branch format`() {
        assertEquals("07/12/2026", DateFormat.branch("2026-12-07", pattern = "dd/MM/yyyy"))
        assertEquals("2026-12-07", DateFormat.branch("07/12/2026", pattern = "yyyy-MM-dd"))
        assertEquals("07 Dec 2026", DateFormat.branch("2026-12-07 10:00:00", pattern = "dd MMM yyyy"))
        assertEquals("12/07/26", DateFormat.branch("2026-12-07", pattern = "MM/dd/yy"))
        assertEquals("-", DateFormat.branch(""))
        assertEquals("Ongoing", DateFormat.branch("Ongoing"))
        DateFormat.setBranchFormat("dd-mm-yyyy")
        try {
            assertEquals("07-12-2026", DateFormat.branch("2026-12-07"))
        } finally {
            DateFormat.setBranchFormat(null)
        }
        assertEquals("07/12/2026", DateFormat.branch("2026-12-07"))
    }
}
