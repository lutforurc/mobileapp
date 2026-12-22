package com.example.cashbookbd.customerportal

import com.example.cashbookbd.core.toLocalMobile
import com.example.cashbookbd.data.repository.PortalTotals
import com.example.cashbookbd.data.repository.parseAccount
import com.example.cashbookbd.data.repository.parseVoucher
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomerPortalTest {
    private fun json(text: String) = JsonParser.parseString(text).asJsonObject

    @Test fun mobileHoweverItIsTyped() {
        listOf("01700000000", "+880 1700-000000", "8801700000000", "008801700000000", "1700000000", "০১৭০০০০০০০০", "+৮৮০১৭০০০০০০০০")
            .forEach { assertEquals(it, "01700000000", toLocalMobile(it)) }
    }

    @Test fun paidShareNeverRoundsUpToAll() {
        assertEquals(99, PortalTotals(received = 1000.0, paid = 999.9).paidPercent)
        assertEquals(100, PortalTotals(received = 100.0, paid = 130.0).paidPercent)
        assertEquals(100, PortalTotals(received = 0.0, paid = 0.0).paidPercent)
    }

    @Test fun accountWithoutInstallments() {
        // notFound() answers no `data` at all; that is "none due", not a failure.
        val account = parseAccount(json("""{"user":{"name":"A","mobile":"017","coa4_id":5},"must_change_password":true,
            "installments":{"original":{"success":false,"error":404}},
            "payments":{"original":{"data":{"data":{"summary":{"total_installments":0},"payments":[]}}}}}"""))
        assertTrue(account.mustChangePassword && account.installments.isEmpty() && account.payments.isEmpty())
    }

    @Test fun saleVoucherAddsUpToWhatWasBilled() {
        val v = parseVoucher(json("""{"voucher":{"vr_no":"3-1"},"head":{"amount":8000},
            "lines":[{"coa4_id":5,"debit":"50400.00","credit":"0.00"},{"coa4_id":17,"debit":"9200","credit":"0"},{"coa4_id":5,"debit":"0","credit":"9200.00"}],
            "invoice":{"type":"sales","data":{"sales_master":{"discount":"2100.00","details":[{"quantity":"1.00","sales_price":"44500.00","product":{"name":"P"}}]}}}}"""), 5)
        assertEquals(50400.0, v.amount, 0.001)
        assertEquals(8000.0, v.otherCharges, 0.001)
        assertEquals(9200.0, v.paidNow, 0.001)
    }
}
