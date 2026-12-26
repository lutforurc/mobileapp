package com.example.cashbookbd.data.repository

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The popup's closing figures must equal the web paper's. */
class InvoiceSummaryTest {

    private fun leg(head: Int, debit: Int, credit: Int, name: String = ""): JsonObject = JsonParser.parseString(
        """{"coa4_id":$head,"debit":"$debit","credit":"$credit","coa_l4":{"name":"$name"}}""",
    ).asJsonObject

    private fun line(amount: Double) = VoucherLine("P", "", 1.0, amount, amount)

    @Test
    fun saleWithInstallmentCharge() {
        val s = invoiceSummary(
            "sales_master", listOf(line(31000.0)), null,
            listOf(leg(900, 35040, 0), leg(41, 0, 4040, "Installment Charge"), leg(17, 7000, 0)),
        )!!
        assertEquals(listOf("Installment Charge" to 4040.0), s.charges)
        assertEquals(35040.0, s.net, 0.0)
        assertEquals(7000.0, s.paid, 0.0)
        assertEquals(28040.0, s.due, 0.0)
    }

    @Test
    fun saleWithDiscountPaidInFull() {
        val s = invoiceSummary(
            "sales_master", listOf(line(1134.0), line(200.0)), null, listOf(leg(23, 34, 0), leg(17, 1300, 0)),
        )!!
        assertEquals(1300.0, s.net, 0.0)
        assertEquals(0.0, s.due, 0.0)
    }

    @Test
    fun purchaseReadsTheOtherSide() {
        val s = invoiceSummary(
            "purchase_master", listOf(line(1000.0)), null,
            listOf(leg(197, 50, 0, "Carrying Inward"), leg(40, 0, 20), leg(17, 0, 600)),
        )!!
        assertEquals(1030.0, s.net, 0.0)
        assertEquals(430.0, s.due, 0.0)
    }

    @Test
    fun otherVouchersHaveNone() = assertNull(invoiceSummary(null, emptyList(), null, emptyList()))

    @Test
    fun cashVoucherListsOnlyItsOwnSide() {
        val legs = listOf(leg(900, 4500, 0, "Party"), leg(17, 0, 4500, "Cash"))
        assertEquals(listOf("Party"), accountLines("2-1", legs).map { it.head })
        assertEquals(listOf("Cash"), accountLines("1-1", legs).map { it.head })
        assertEquals(0, accountLines("5-1", legs).size)
    }

    @Test
    fun takaInWords() {
        val of = com.example.cashbookbd.core.TakaInWords::of
        assertEquals("Thirty Five Thousand Forty Taka Only", of(35040.0))
        assertEquals("Five Lakh Six Thousand One Hundred Eighty Five Taka Only", of(506185.0))
        assertEquals("One Hundred Crore Taka And Fifty Paisa Only", of(1_000_000_000.5))
    }
}
