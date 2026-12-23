package com.example.cashbookbd.ui.invoice

import com.example.cashbookbd.data.repository.parseInvoiceEdit
import com.example.cashbookbd.core.Resource
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** A sale raised from a sales order sells only what the order has open. */
class SalesOrderLockTest {
    private val item = """{"product_id":4918,"product_name":"Marco Polo","product_code":"321LBE","unit":"Pcs","order_rate":25.5,"remaining_qty":210}"""

    @Test
    fun `a line sells up to what is left and no more`() {
        val order = SalesOrderLock("22", "OR-7021", parseOrderItems(JsonParser.parseString("""{"items":[$item]}""").asJsonObject))
        assertEquals(25.5, order.item("4918")!!.rate, 0.0)
        assertNull(order.over("4918", 210.0))
        assertNotNull(order.over("4918", 210.01))
        assertNull(order.item("5"))
    }

    @Test
    fun `an edit brings its order back, and one without an order has none`() {
        fun edit(order: String) = parseInvoiceEdit(
            JsonParser.parseString("""{"success":true,"data":{"data":{"mtmId":"x","sales_order":$order,"transaction":{"sales_master":{"customer_id":1701,"details":[]}}}}}""").asJsonObject,
            sales = true,
        ) as Resource.Success
        assertEquals("OR-7021", edit("""{"id":22,"number":"OR-7021","items":[$item]}""").data.salesOrder?.number)
        assertNull(edit("null").data.salesOrder)
    }

    @Test
    fun `a Trading edit keeps its order link even where nothing is held to it`() {
        val e = parseInvoiceEdit(
            JsonParser.parseString("""{"success":true,"data":{"data":{"mtmId":"x","sales_order":null,"transaction":{"sales_master":{"customer_id":1,"details":[],"sales_order":{"id":7,"order_number":"Dec-24"}}}}}}""").asJsonObject,
            sales = true,
        ) as Resource.Success
        assertEquals("7", e.data.salesOrderId)
        assertEquals("Dec-24", e.data.salesOrderText)
        assertNull(e.data.salesOrder)
    }

    @Test
    fun `lines of one product count together against the order`() {
        val product = com.example.cashbookbd.ui.invoice.model.InvoiceProduct("4918", "Marco Polo", "Pcs", null)
        val line = com.example.cashbookbd.ui.invoice.model.InvoiceLine(product, qty = 105.0, price = 25.5)
        val state = InvoiceFormUiState(lines = listOf(line, line))
        assertEquals(210.0, state.qtyOnInvoice("4918"), 0.0)
        assertEquals(0.0, state.qtyOnInvoice("5"), 0.0)
    }
}
