package com.example.cashbookbd.navigation

import com.example.cashbookbd.data.repository.MenuPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

/** An arranged menu keeps the web's headings: saved dividers and tab-group names. */
class WebMenuIdsTest {

    private fun render(menuId: String, keys: List<String>, order: List<String>): List<String> {
        val sub = MenuPreferences(order = order.map { "$menuId/$it" })
        val items = WebMenuIds.arrange(menuId, keys, sub) { it }
        return WebMenuIds.arrangedRows(menuId, items, sub) { it }.map { row ->
            when (row) {
                is MenuGroups.Row.Heading -> "#${row.title}"
                is MenuGroups.Row.Entry -> row.item
            }
        }
    }

    @Test
    fun `saved dividers become headings and an empty one is dropped`() {
        val rows = render(
            "transaction",
            listOf("cashReceived", "cashPayment", "journal"),
            listOf("divider:tgen:Journal & Others", "accounts/journal", "divider:x:Empty", "divider:tcash:Cash", "cash_receive"),
        )
        assertEquals(listOf("#Journal & Others", "journal", "#Cash", "cashReceived", "cashPayment"), rows)
    }

    @Test
    fun `a web quotation arrangement orders and hides the phone's rows`() {
        val keys = com.example.cashbookbd.quotation.QuotationMenu.all.map { it.key }
        val sub = MenuPreferences(
            order = listOf("divider:qset:Settings", "quotation_settings", "divider:qmain:Quotation", "quotation_new")
                .map { "quotation/$it" },
            hidden = listOf("quotation/quotation_report_expiring"),
        )
        val items = WebMenuIds.arrange("quotation", keys, sub) { it }
        assertEquals(
            listOf("quotation_settings", "quotation_new", "quotation_list", "quotation_report_register", "quotation_report_conversion"),
            items,
        )
    }

    @Test
    fun `a tab-group entry keeps its name above its tabs`() {
        val rows = render(
            "reports",
            listOf("cashbook", "bankbook", "ledger"),
            listOf("reports/ledger", "reports/cashbook"),
        )
        assertEquals(listOf("#Ledger & Due", "ledger", "#Cash & Bank", "cashbook", "bankbook"), rows)
    }
}
