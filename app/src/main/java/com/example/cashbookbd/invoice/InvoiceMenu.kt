package com.example.cashbookbd.invoice

import com.example.cashbookbd.session.MenuPermissions
import com.example.cashbookbd.session.Permission
import com.example.cashbookbd.session.Permissions
import com.example.cashbookbd.session.Settings

/**
 * One entry in the Invoice menu, mirroring the web sidebar's "Invoice" group.
 * [supported] is false for entries whose web form has no mobile equivalent yet
 * (file imports, labour, branch transfer) — they still appear but open a
 * "not available yet" screen.
 */
data class InvoiceItem(
    val key: String,
    val title: String,
    val anyOf: List<String>,
    val supported: Boolean,
    /** Every one of these is also required (the web ANDs some sidebar gates). */
    val allOf: List<String> = emptyList(),
    /** Shown only to branches of this business type (web sidebar condition). */
    val businessTypeId: Int? = null,
    /** Shown only where the branch deducts stock on delivery (web 760144c6). */
    val needsDeliveryStock: Boolean = false,
    /** Shown only where the branch's Combined Invoice resolves to this form ("tiles"). */
    val combinedVariant: String? = null,
    /** Branch Settings → Modules menu id that must also be on, beside "invoice". */
    val module: String? = null,
)

/** The Invoice menu registry and its permission rules. */
object InvoiceMenu {

    /** Routes to the dedicated Combined Invoice screen (see InvoiceHomeScreen). */
    const val COMBINED_KEY = "tradingCombined"

    /** Routes to the Labour Invoice screen (see InvoiceHomeScreen). */
    const val LABOUR_INVOICE_KEY = "labourInvoice"

    /** Routes to the Delivery screen (ui/delivery). */
    const val DELIVERY_KEY = "delivery"

    /** Routes to the Tiles and Sanitary Combined Invoice (ParityRoutes.TILES_COMBINED). */
    const val TILES_COMBINED_KEY = "tilesCombined"

    val all: List<InvoiceItem> = listOf(
        InvoiceItem("purchase", "Purchase", listOf("purchase.create"), supported = true),
        // Import/return items are gated on their OWN permission in the web sidebar,
        // not on purchase.create/sales.create.
        InvoiceItem("purchaseImport", "Purchase Import", listOf("purchase.import"), supported = true),
        InvoiceItem("sales", "Sales", listOf("sales.create"), supported = true),
        InvoiceItem("salesImport", "Sales Import", listOf("sales.import"), supported = true),
        // The web sidebar shows this to Trading (business type 8) branches whose
        // user holds BOTH purchase.create and sales.create.
        InvoiceItem(
            COMBINED_KEY,
            "Combined Invoice",
            listOf("purchase.create", "sales.create"),
            supported = true,
            allOf = listOf("purchase.create", "sales.create"),
            businessTypeId = 8,
        ),
        // The Tiles and Sanitary shop's own combined form (web inv_tiles_combined):
        // Branch Setup's Invoice Setup choice, else the tiles trade, picks it.
        InvoiceItem(
            TILES_COMBINED_KEY,
            "Combined Invoice",
            listOf("tiles.combined.create"),
            supported = true,
            combinedVariant = "tiles",
        ),
        InvoiceItem("purchaseReturn", "Purchase Return", listOf("purchase.return.view"), supported = true),
        InvoiceItem("salesReturn", "Sales Return", listOf("sales.return"), supported = true),
        InvoiceItem("labourInvoice", "Labour Invoice", listOf("labour.invoice.create"), supported = true, module = "labour_items"),
        // Tiles and Sanitary: the voucher that takes the stock out when the
        // goods are sent rather than billed — only on a branch that works so.
        InvoiceItem(DELIVERY_KEY, "Delivery", listOf("delivery.view"), supported = true, needsDeliveryStock = true),
        // The movement forms and transfer reports moved to their own "Branch
        // Transfer" drawer section (inventory/BranchTransferMenu), as the web
        // moved them out of Invoice on 2026-08-02.
    )

    private val byKey: Map<String, InvoiceItem> = all.associateBy { it.key }

    fun byKey(key: String?): InvoiceItem? = key?.let { byKey[it] }

    /** True when the user can see the Invoice parent section at all. */
    // The web rule: a menu opens exactly when one of its entries does.
    fun hasParentAccess(permissions: List<Permission>?, settings: Settings? = null): Boolean =
        visible(permissions, settings = settings).isNotEmpty()

    /** Invoice entries the user is allowed to open, in registry order. */
    fun visible(
        permissions: List<Permission>?,
        businessTypeId: Int? = null,
        deductStockOnDelivery: Boolean = false,
        /** The branch's resolved Combined Invoice ("tiles", "trading", …); null = unknown. */
        combinedVariant: String? = null,
        /** Null = the module switches are not checked (the destination gate still is). */
        settings: Settings? = null,
    ): List<InvoiceItem> =
        all.filter { item ->
            Permissions.hasAny(permissions, item.anyOf) &&
                item.allOf.all { Permissions.has(permissions, it) } &&
                (item.businessTypeId == null || item.businessTypeId == businessTypeId) &&
                (!item.needsDeliveryStock || deductStockOnDelivery) &&
                (item.combinedVariant == null || item.combinedVariant == combinedVariant) &&
                (settings == null || item.module == null || MenuPermissions.isModuleOn(settings, item.module))
        }
}
