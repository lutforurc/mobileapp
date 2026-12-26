package com.example.cashbookbd.ui

import com.example.cashbookbd.ui.reports.isMissingEndpoint
import com.example.cashbookbd.ui.transaction.model.CollectionFilter
import com.example.cashbookbd.ui.transaction.model.InstallmentRow
import com.example.cashbookbd.ui.transaction.model.collectionRows
import com.example.cashbookbd.ui.transaction.model.receiptVoucherNo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectionTest {
    private fun row(no: String, due: String) = InstallmentRow(
        slNumber = "", invoiceNo = "", installmentId = no, installmentNo = no, dueDate = due, amount = 100.0,
        paidAmount = 0.0, paidAt = null, dueAmount = 100.0, status = "", receivedDate = "",
        earlyPaymentDiscount = 0.0, earlyPaymentDate = null, earlyPaymentApplied = false, payments = emptyList(),
    )

    @Test
    fun todayComesFirstThenTheNewestOverdue() {
        val rows = listOf(row("a", "28/11/2026"), row("b", "05/12/2026"), row("c", "26/12/2026"), row("d", "30/12/2025"))
        fun ids(f: CollectionFilter) = collectionRows(rows, "26/12/2026", f).map { it.installmentNo }
        assertEquals(listOf("c", "b", "a", "d"), ids(CollectionFilter.ALL))
        assertEquals(listOf("c"), ids(CollectionFilter.TODAY))
        assertEquals(listOf("b", "a", "d"), ids(CollectionFilter.OVERDUE))
    }

    @Test
    fun theReceiptNamesItsVoucher() {
        assertEquals("1-261200029", receiptVoucherNo("Vr. No. 1-261200029"))
        assertEquals("", receiptVoucherNo("Saved"))
    }

    @Test
    fun aServerWithoutTheEndpointIsTold() {
        assertTrue(isMissingEndpoint("The route api/reports/imei-history could not be found."))
        assertTrue(isMissingEndpoint("Server error (404). Please try again later."))
        assertFalse(isMissingEndpoint("You do not have permission to view IMEI history."))
    }
}
