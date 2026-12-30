package com.example.cashbookbd.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pins the web's Branch Settings → Modules table (branchModules.ts) and its gate. */
class MenuModuleGateTest {

    @Test
    fun tableMatchesWeb() {
        assertEquals(
            mapOf(
                "invoice" to "invoice_module",
                "import" to "import_module",
                "production" to "manufactur_control",
                "branch-transfer" to "branch_transfer_module",
                "labour_items" to "labour_module",
                "hrm" to "hrm_module",
                "product_tracking" to "product_tracking",
                "company_scheme" to "company_scheme",
                "quotation" to "quotation_module",
                "requisition" to "requisition_module",
                "asset" to "asset_module",
                "help" to "help_module",
                "legacy" to "old_software_module",
                "reseller" to "reseller_dashboard_module",
                "lpg" to "lpg_business_module",
                "halkhata" to "halkhata_module",
                "zakat" to "zakat_module",
                "somity" to "somity_module",
                "insights" to "business_insights_module",
            ),
            MenuPermissions.branchModules,
        )
    }

    @Test
    fun onlyOneReadsOn() {
        val on = MenuPermissions.modulesOn(
            mapOf(
                "hrm_module" to "1",
                "manufactur_control" to "1",
                "requisition_module" to "0",
                "branch_transfer_module" to "",
                "product_tracking" to "false",
                "company_scheme" to null,
            ),
        )
        assertEquals(setOf("hrm", "production"), on)
    }

    @Test
    fun moduleOffHidesSection() {
        val settings = Settings(modulesOn = setOf("hrm"))
        assertTrue(MenuPermissions.isModuleOn(settings, "hrm"))
        assertFalse(MenuPermissions.isModuleOn(settings, "requisition"))
        assertFalse(MenuPermissions.isModuleOn(settings, "branch-transfer"))
        assertFalse(MenuPermissions.isModuleOn(settings, "help"))
        // Not a module: only the permission decides.
        assertTrue(MenuPermissions.isModuleOn(settings, "reports"))
        // No settings yet: every module reads off, as on the web.
        assertFalse(MenuPermissions.isModuleOn(null, "hrm"))
    }

    @Test
    fun moduleOffClosesEntriesAndEdit() {
        val off = Settings(modulesOn = emptySet())
        val loan = listOf(Permission(name = "hrm.loan.create"))
        assertTrue(com.example.cashbookbd.transaction.TransactionMenu.visible(loan, off).isEmpty())
        assertEquals(
            listOf("employeeLoan"),
            com.example.cashbookbd.transaction.TransactionMenu.visible(loan, Settings(modulesOn = setOf("hrm"))).map { it.key },
        )
        // No settings yet: the module reads off for the menu entries too.
        assertTrue(com.example.cashbookbd.transaction.TransactionMenu.visible(loan, null).isEmpty())
        val sale = listOf(Permission(name = "sales.edit"))
        val row = com.example.cashbookbd.navigation.VoucherEditRow("3-1")
        assertFalse(com.example.cashbookbd.navigation.VoucherEdit.canEdit(sale, row, off))
        assertTrue(com.example.cashbookbd.navigation.VoucherEdit.canEdit(sale, row, Settings(modulesOn = setOf("invoice"))))
        // No settings: the permission alone decides (old behaviour).
        assertTrue(com.example.cashbookbd.navigation.VoucherEdit.canEdit(sale, row))
    }

    /** Web Sidebar: Forms Setup modes and the company's Year Closing switch. */
    @Test
    fun transactionFollowsFormsSetupAndYearClosing() {
        val perms = listOf(
            "cash.received.create", "bank.payment.create", "received.entry.create",
            "payment.entry.create", "year.closing.run",
        ).map { Permission(name = it) }
        fun keys(s: Settings) = com.example.cashbookbd.transaction.TransactionMenu.visible(perms, s).map { it.key }
        assertEquals(
            listOf("cashReceived", "bankPayment", "hotelReceivedEntry", "hotelPaymentEntry"),
            keys(Settings()),
        )
        assertEquals(
            listOf("yearClosing", "bankPayment", "hotelReceivedEntry"),
            keys(Settings(receivedEntryMode = "unified", paymentEntryMode = "separate", yearClosingEnabled = true)),
        )
    }

    /** Web Sidebar: the branch's Invoice Setup choice wins over the business type. */
    @Test
    fun combinedInvoiceFollowsInvoiceSetup() {
        val perms = listOf(Permission(name = "trading.combined.create"), Permission(name = "tiles.combined.create"))
        fun keys(variant: String?, bt: Int?, tiles: Boolean) = com.example.cashbookbd.invoice.InvoiceMenu.visible(
            perms, businessTypeId = bt, combinedVariant = variant, isTiles = tiles,
            settings = Settings(modulesOn = setOf("invoice")),
        ).map { it.key }
        assertEquals(listOf("tradingCombined"), keys("", 8, false))
        assertEquals(listOf("tilesCombined"), keys(null, 3, true))
        assertEquals(listOf("tilesCombined"), keys("tiles", 8, false))
        assertEquals(emptyList<String>(), keys("not_applicable", 8, true))
    }

    @Test
    fun permissionStillRequired() {
        val perms = listOf(Permission(name = "company.scheme.receipts.view"))
        assertTrue(MenuPermissions.hasMenu(perms, "company_scheme"))
        assertFalse(MenuPermissions.hasMenu(emptyList(), "company_scheme"))
    }
}
