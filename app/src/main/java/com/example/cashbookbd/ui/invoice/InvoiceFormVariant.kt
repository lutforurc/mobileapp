package com.example.cashbookbd.ui.invoice

import com.example.cashbookbd.invoice.ELECTRONICS_INVENTORY_SYSTEM_ID
import com.example.cashbookbd.invoice.TRADING_INVENTORY_SYSTEM_ID

/**
 * Which of the web's Sales / Purchase forms a branch writes on, as Branch Setup
 * -> Forms Setup names them:
 *
 * - Sales: Smart (Electronics), Partner (Company Scheme), Standard (General),
 *   Essential (Trading), Elegant (Tiles).
 * - Purchase: Smart (Electronics), Classic (Construction), Essential (Trading),
 *   Elegant (Tiles).
 *
 * The app's one invoice form draws Smart, Essential and Standard/Classic;
 * Partner is its own screen and Elegant the Tiles screen.
 */
enum class InvoiceFormKind { SMART, PARTNER, ESSENTIAL, STANDARD, TILES }

/** The Company Scheme sale form's route (the Partner sales variant). */
const val COMPANY_SCHEME_SALE_ROUTE = "company-scheme/sale"

/** Construction's inventory system: Classic is its purchase form (web PurchaseIndex map). */
private const val CONSTRUCTION_INVENTORY_SYSTEM_ID = 3

object InvoiceFormVariant {

    /**
     * Web SalesIndex.tsx:129-148, after the workflow pick has settled on the
     * branch's own form. An explicit choice wins; Partner only while Company
     * Scheme is on (otherwise the choice falls through, as on the web); then the
     * Tiles flag; then the inventory system, where an Electronics branch with
     * Company Scheme on also sells on Partner.
     */
    fun sales(preferred: String, isTiles: Boolean, inventorySystemId: Int?, companyScheme: Boolean): InvoiceFormKind =
        when {
            preferred == InvoiceWorkflow.TILES -> InvoiceFormKind.TILES
            preferred == "electronics" -> InvoiceFormKind.SMART
            preferred == "company_scheme" && companyScheme -> InvoiceFormKind.PARTNER
            preferred == "trading" -> InvoiceFormKind.ESSENTIAL
            preferred == "general" -> InvoiceFormKind.STANDARD
            isTiles -> InvoiceFormKind.TILES
            inventorySystemId == ELECTRONICS_INVENTORY_SYSTEM_ID ->
                if (companyScheme) InvoiceFormKind.PARTNER else InvoiceFormKind.SMART
            inventorySystemId == TRADING_INVENTORY_SYSTEM_ID -> InvoiceFormKind.ESSENTIAL
            else -> InvoiceFormKind.STANDARD
        }

    /** Web PurchaseIndex.tsx:121-144: the same order; anything unknown buys on Classic. */
    fun purchase(preferred: String, isTiles: Boolean, inventorySystemId: Int?): InvoiceFormKind =
        when {
            preferred == InvoiceWorkflow.TILES -> InvoiceFormKind.TILES
            preferred == "electronics" -> InvoiceFormKind.SMART
            preferred == "construction" -> InvoiceFormKind.STANDARD
            preferred == "trading" -> InvoiceFormKind.ESSENTIAL
            isTiles -> InvoiceFormKind.TILES
            inventorySystemId == ELECTRONICS_INVENTORY_SYSTEM_ID -> InvoiceFormKind.SMART
            inventorySystemId == CONSTRUCTION_INVENTORY_SYSTEM_ID -> InvoiceFormKind.STANDARD
            inventorySystemId == TRADING_INVENTORY_SYSTEM_ID -> InvoiceFormKind.ESSENTIAL
            else -> InvoiceFormKind.STANDARD
        }

    /**
     * The form THIS screen (the app's own invoice form) draws for a Sales or
     * Purchase visit. With Forms Setup "Both" the screen is the Order Management
     * form (web pickInvoiceForm: Essential), except an Edit on a branch whose own
     * form is neither workflow, which reopens on that own form (legacy edit).
     * Tiles is drawn elsewhere: reaching this screen with it means the Order
     * Management form was asked for (a voucher written on it), so Essential.
     */
    fun forOwnForm(
        sales: Boolean,
        preferred: String,
        isTiles: Boolean,
        inventorySystemId: Int?,
        companyScheme: Boolean,
        editing: Boolean,
    ): InvoiceFormKind {
        if (preferred == InvoiceWorkflow.BOTH) {
            val own = InvoiceWorkflow.own(preferred, isTiles, inventorySystemId)
            if (!(editing && own == null)) return InvoiceFormKind.ESSENTIAL
        }
        val chosen = if (preferred == InvoiceWorkflow.BOTH) "" else preferred
        val kind = if (sales) sales(chosen, isTiles, inventorySystemId, companyScheme)
        else purchase(chosen, isTiles, inventorySystemId)
        return if (kind == InvoiceFormKind.TILES) InvoiceFormKind.ESSENTIAL else kind
    }
}
