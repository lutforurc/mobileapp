package com.example.cashbookbd

import com.example.cashbookbd.ui.components.MenuIcons
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every submenu of every section has a glyph of its own: none falls back to a
 * letter, and no two items in one menu share a picture.
 */
class MenuIconCoverageTest {
    private val menus: Map<String, List<String>> = mapOf(
        "accounts" to com.example.cashbookbd.accounts.AccountsMenu.all.map { it.title },
        "admin" to com.example.cashbookbd.admin.AdminMenu.all.map { it.title },
        "asset" to com.example.cashbookbd.asset.AssetMenu.all.map { it.title },
        "customer" to com.example.cashbookbd.customer.CustomerMenu.all.map { it.title },
        "hotel" to com.example.cashbookbd.hotel.HotelMenu.all.map { it.title },
        "hrm" to com.example.cashbookbd.hrm.HrmMenu.all.map { it.title },
        "import" to com.example.cashbookbd.importmgmt.ImportMenu.all.map { it.title },
        "branchTransfer" to com.example.cashbookbd.inventory.BranchTransferMenu.all.map { it.title },
        "invoice" to com.example.cashbookbd.invoice.InvoiceMenu.all.map { it.title },
        "labour" to com.example.cashbookbd.labour.LabourMenu.all.map { it.title },
        "production" to com.example.cashbookbd.production.ProductionMenu.all.map { it.title },
        "quotation" to com.example.cashbookbd.quotation.QuotationMenu.all.map { it.title },
        "products" to com.example.cashbookbd.products.ProductsMenu.all.map { it.title },
        "productTracking" to com.example.cashbookbd.producttracking.ProductTrackingMenu.all.map { it.title },
        "realEstate" to com.example.cashbookbd.realestate.RealEstateMenu.all.map { it.title },
        "requisition" to com.example.cashbookbd.requisition.RequisitionMenu.all.map { it.title },
        "subscription" to com.example.cashbookbd.subscription.SubscriptionMenu.all.map { it.title },
        "transaction" to com.example.cashbookbd.transaction.TransactionMenu.all.map { it.title },
        "vrSettings" to com.example.cashbookbd.vrsettings.VrSettingsMenu.all.map { it.title },
    ) + com.example.cashbookbd.report.ReportMenu.all.groupBy({ "report:" + it.section }, { it.title })

    @Test fun everyItemHasAGlyph() {
        val missing = menus.flatMap { (menu, titles) ->
            titles.filter { MenuIcons.forTitle(it) == null }.map { "$menu: $it" }
        }
        assertTrue("No glyph: $missing", missing.isEmpty())
    }

    @Test fun noTwoItemsInAMenuShareAGlyph() {
        val clashes = menus.flatMap { (menu, titles) ->
            titles.distinct().groupBy { MenuIcons.forTitle(it)?.name }
                .filterValues { it.size > 1 }
                .map { (icon, same) -> "$menu: $icon <- $same" }
        }
        assertTrue("Shared glyphs: $clashes", clashes.isEmpty())
    }
}
