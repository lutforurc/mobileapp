package com.example.cashbookbd.lpg

import com.example.cashbookbd.session.MenuPermissions
import com.example.cashbookbd.session.Permission
import com.example.cashbookbd.session.Permissions

/** One entry of the LPG Business menu (the web sidebar's `lpg` group). */
data class LpgItem(val key: String, val title: String, val anyOf: List<String>, val route: String)

/**
 * The web's LPG Business menu (react, 2026-12-06): one main menu holding setup,
 * transactions and reports. Keys are the web sidebar's own entry ids. The
 * drawer also needs the branch's `lpg_business_module` switch; every api/lpg
 * route refuses with 403 without it. Titles are drawn in Bangla through the
 * shared i18n_bn.json (web menuLabel).
 */
object LpgMenu {

    const val PERM_VIEW = "lpg.view"
    const val PERM_SETUP = "lpg.setup"
    const val PERM_PURCHASE = "lpg.purchase"
    const val PERM_SALE = "lpg.sale"
    const val PERM_ADJUST = "lpg.adjust"
    const val PERM_REPORT = "lpg.report"

    const val ARG_ID = "id"
    const val ARG_KIND = "kind"
    const val ROUTE_HOME = "lpg/home"
    const val ROUTE_DASHBOARD = "lpg/dashboard"
    const val ROUTE_CYLINDERS = "lpg/cylinders"
    const val ROUTE_EXCHANGE = "lpg/exchange"
    const val ROUTE_OPENING = "lpg/opening"
    const val ROUTE_OWED_OPENING = "lpg/owed-opening"
    const val ROUTE_SALE = "lpg/sale"
    const val ROUTE_SALE_EDIT = "lpg/sale/{id}"
    const val ROUTE_PURCHASE = "lpg/purchase"
    const val ROUTE_PURCHASE_EDIT = "lpg/purchase/{id}"
    /** Empty Received / Empty Returned / Damaged / Brand Swap: kind = the API path word. */
    const val ROUTE_ADJUST = "lpg/adjust/{kind}"
    const val ROUTE_ADJUST_EDIT = "lpg/adjust/{kind}/{id}"
    const val ROUTE_VOUCHERS = "lpg/vouchers"
    const val ROUTE_VOUCHER_VIEW = "lpg/voucher/{id}"
    const val ROUTE_REPORT = "lpg/report/{kind}"

    fun view(id: Long) = "lpg/voucher/$id"
    fun adjust(kind: String) = "lpg/adjust/$kind"
    fun report(kind: String) = "lpg/report/$kind"

    /** lpg_vouchers.type → the API path word (save endpoint and form). */
    val TYPE_KIND: Map<Int, String> = mapOf(
        1 to "purchase", 2 to "sale", 3 to "empty-received", 4 to "empty-returned",
        5 to "damaged", 6 to "swap", 7 to "owed-opening",
    )

    /** The permission a voucher type is saved, edited and deleted under. */
    fun typePermission(type: Int) = when (type) { 2 -> PERM_SALE; 1 -> PERM_PURCHASE; else -> PERM_ADJUST }

    /** Where Edit opens for a voucher row; null for an opening (no mtm_id) or owed opening. */
    fun editRoute(type: Int, id: Long, hasMtm: Boolean): String? {
        if (!hasMtm) return null
        return when (type) {
            2 -> "lpg/sale/$id"
            1 -> "lpg/purchase/$id"
            3, 4, 5, 6 -> "lpg/adjust/${TYPE_KIND[type]}/$id"
            else -> null
        }
    }

    val all: List<LpgItem> = listOf(
        LpgItem("lpg_dashboard", "Dashboard", listOf(PERM_VIEW), ROUTE_DASHBOARD),
        LpgItem("lpg_cylinders", "Cylinders", listOf(PERM_SETUP), ROUTE_CYLINDERS),
        LpgItem("lpg_exchange_settings", "Exchange Settings", listOf(PERM_SETUP), ROUTE_EXCHANGE),
        LpgItem("lpg_opening_stock", "Opening Stock", listOf(PERM_SETUP), ROUTE_OPENING),
        LpgItem("lpg_owed_opening", "Owed Opening", listOf(PERM_ADJUST), ROUTE_OWED_OPENING),
        LpgItem("lpg_sale", "LPG Sale", listOf(PERM_SALE), ROUTE_SALE),
        LpgItem("lpg_purchase", "Refill Purchase", listOf(PERM_PURCHASE), ROUTE_PURCHASE),
        LpgItem("lpg_empty_received", "Empty Received", listOf(PERM_ADJUST), adjust("empty-received")),
        LpgItem("lpg_empty_returned", "Empty Returned", listOf(PERM_ADJUST), adjust("empty-returned")),
        LpgItem("lpg_damaged", "Damaged", listOf(PERM_ADJUST), adjust("damaged")),
        LpgItem("lpg_swap", "Brand Swap", listOf(PERM_ADJUST), adjust("swap")),
        LpgItem("lpg_vouchers", "Voucher List", listOf(PERM_VIEW), ROUTE_VOUCHERS),
        LpgItem("lpg_report_stock", "Cylinder Stock", listOf(PERM_REPORT), report("stock")),
        LpgItem("lpg_report_other_brand_empties", "Other-Brand Empties", listOf(PERM_REPORT), report("other-brand-empties")),
        LpgItem("lpg_report_customer_owed", "Customer Owed", listOf(PERM_REPORT), report("customer-owed")),
        LpgItem("lpg_report_company_owed", "Company Owed", listOf(PERM_REPORT), report("company-owed")),
        LpgItem("lpg_report_daily_sales", "Daily LPG Sales", listOf(PERM_REPORT), report("daily-sales")),
        LpgItem("lpg_report_cylinder_ledger", "Cylinder Ledger", listOf(PERM_REPORT), report("cylinder-ledger")),
    )

    /** The web's `lpg` menuPermissions key. */
    val PARENT_PERMISSIONS: List<String> get() = MenuPermissions.map["lpg"].orEmpty()

    fun visible(permissions: List<Permission>?): List<LpgItem> =
        all.filter { Permissions.hasAny(permissions, it.anyOf) }
}
