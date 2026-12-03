package com.example.cashbookbd.navigation

import com.example.cashbookbd.data.repository.MenuPreferences

/**
 * The web sidebar's per-entry ids, keyed by the mobile registry key — the
 * `sidebar-sub` record stores "menuId/webEntryId", so this table is what lets
 * one saved arrangement drive both clients. The web ids are whatever each
 * NavLink was written with (route keys or literal paths), verbatim.
 */
object WebMenuIds {

    private val REPORTS: Map<String, String> = mapOf(
        // The two accounts reports the web lists first (acd3d4f5).
        "ageing" to "ageing_report",
        "auditTrail" to "audit_trail",
        "cashbook" to "reports/cashbook",
        "bankbook" to "report_bankbook",
        "cashBankReceivedPayment" to "cash_bank_received_payment",
        "profitLoss" to "profit_loss",
        "productProfitLoss" to "product_profit_loss",
        "bankInformation" to "bank_information",
        "connectedMember" to "connected_member",
        "balanceSheet" to "balance_sheet",
        "trialBalanceLevel3" to "trial_balance_level3",
        "trialBalanceLevel4" to "trial_balance_level4",
        "expenseReport" to "expense_report",
        "dueInstallments" to "reports/due-installments",
        "employeeInstallments" to "reports/employee-installment",
        "ledger" to "reports/ledger",
        "customerSupplierStatement" to "customer_supplier_statement",
        "productInOut" to "product_ledger_data",
        "dateWiseInOut" to "report_date_wise_in_out",
        "labourLedger" to "reports/labour/ledger",
        "dueList" to "reports/due-list",
        "collectionSheet" to "somity_collection_sheet",
        "monthlyReport" to "somity_monthly_report",
        "dateWiseTotal" to "reports/date-wise-total-data",
        "productStock" to "reports/product/stock",
        "stockDetails" to "somity_stock_details",
        "imeiStock" to "report_imei_stock",
        "godownStock" to "report_godown_stock",
        "categoryWiseInOut" to "reports/cat-wise/in-out",
        "purchaseLedger" to "reports/purchase-ledger",
        "salesLedger" to "reports/sales-ledger",
        "purchaseReturnLedger" to "reports/purchase-return-ledger",
        "salesReturnLedger" to "reports/sales-return-ledger",
        "deliveryReport" to "reports/delivery",
        "customerSales" to "report_customer_sales",
        "dailyAccountBook" to "reports/daily-account-book",
        "salesReferrer" to "reports/sales-referrer",
        "groupReport" to "reports/group-report",
        "mitchMatch" to "reports/mitch-match",
    )

    private val TRANSACTION: Map<String, String> = mapOf(
        // The four accounts screens the web lists first (acd3d4f5).
        "bankReconciliation" to "accounts/bank/reconciliation",
        "chequeRegister" to "accounts/cheque-register",
        "yearClosing" to "accounts/year-closing",
        "budget" to "accounts/budget",
        "cashReceived" to "cash_receive",
        "cashPayment" to "accounts/cash/payment",
        "bankReceived" to "accounts/bank/receive",
        "bankPayment" to "accounts/bank/payment",
        "installments" to "installment_list",
        "employeeLoan" to "employee_loan",
        "purchaseAdvance" to "purchase_advance",
        "journal" to "accounts/journal",
        "hotelAssetPurchase" to "hotel_asset_purchase",
    )

    private val ADMIN: Map<String, String> = mapOf(
        "companyList" to "company_list",
        "branchList" to "branch/branch-list",
        "softwareInfo" to "software_info",
        "arrangeMenu" to "menu_arrangement",
        "userList" to "user_list",
        "onlineUsers" to "online_users",
        "loginHistory" to "user_login_log",
        "companyUser" to "company_user_list",
        "resellers" to "reseller_admin",
        "adminNotifications" to "admin_notifications",
        "inAppMessages" to "admin_in_app_messages",
        "businessTypes" to "business_types",
        "inventorySystems" to "inventory_systems",
        "tutorialVideos" to "tutorial_videos",
        "websiteTemplates" to "website_templates",
        "appVersions" to "app_versions",
        "highlightRules" to "highlight_rules",
        "roles" to "roles",
        "addRoles" to "add_role",
        "addPermission" to "add_permission",
        "dayClose" to "admin/dayclose",
        "addGroupReport" to "group_report_setup",
        "orders" to "order/order-list",
        "orderWithTransaction" to "order_with_transaction",
        "averagePrice" to "orders/avg-price",
        "approvalCenter" to "approval_center",
        "voucherApproval" to "admin/voucher-approval",
        "removeApproval" to "admin/remove-approval",
        "changeVoucherType" to "admin/voucher/type-change",
        "voucherUpload" to "admin/image-upload",
        "bulkUpload" to "admin/bulk-upload",
        "smsLogs" to "sms_send",
        "smsTemplates" to "sms_template_list",
    )

    /** Hotel — the web's five-entry group. */
    private val HOTEL: Map<String, String> = mapOf(
        "hotelBookings" to "hotel_bookings",
        "hotelHallBookings" to "hotel_hall_bookings",
        "hotelCalendar" to "hotel_calendar",
        "hotelHousekeeping" to "hotel_housekeeping",
        "hotelAmenityIssue" to "hotel_amenity_issue",
        "hotelPaymentEntry" to "hotel_payment_entry",
        "hotelReceivedEntry" to "hotel_received_entry",
        "hotelReports" to "hotel_reports",
        "hotelSetup" to "hotel_setup",
    )

    /** Financial Statement — the web's own top-level statements menu. */
    private val FINANCIAL_STATEMENT: Map<String, String> = mapOf(
        "productProfitLoss" to "product_profit_loss",
        "productProfitSummary" to "product_profit_summary",
        "invoiceWiseProfit" to "invoice_wise_profit",
        "profitLossDateWise" to "profit_loss_date_wise",
        "monthlyStatement" to "monthly_statement",
        "trialBalanceLevel4" to "trial_balance_level4",
        "trialBalanceLevel3" to "trial_balance_level3",
        "trialBalance" to "trial_balance",
        "expenseReport" to "expense_report",
        "profitLoss" to "profit_loss",
        "balanceSheet" to "balance_sheet",
        "businessSummary" to "business_summary",
        "cashFlowStatement" to "cash_flow_statement",
        "generalLedger" to "general_ledger",
    )

    /** Production — the web's nine-entry group. */
    private val PRODUCTION: Map<String, String> = mapOf(
        "productionEntry" to "production_entry",
        "productionSales" to "production_sales",
        "productionPurchase" to "production_purchase",
        "productionSalesReturn" to "production_sales_return",
        "productionScheme" to "production_scheme",
        "productionRecipe" to "production_recipe",
        "productionRegister" to "production_register",
        "productionFreeGoods" to "production_free_goods",
        "productionExpiry" to "production_expiry",
    )

    /** Assets — the web's one-child group; the app lists its tabs as entries. */
    private val ASSET: Map<String, String> = mapOf(
        "assetCategories" to "asset_setup",
    )

    /** Labour Items — arrangeable since web d933c6a. */
    private val LABOUR_ITEMS: Map<String, String> = mapOf(
        "labourCategories" to "labour_category",
        "labourItems" to "labour_item",
    )

    /** The arrangeable menus and their mobile-key → web-id tables. */
    val menus: Map<String, Map<String, String>> = mapOf(
        "reports" to REPORTS,
        "transaction" to TRANSACTION,
        "admin" to ADMIN,
        "labour_items" to LABOUR_ITEMS,
        "hotel" to HOTEL,
        "asset" to ASSET,
        "production" to PRODUCTION,
        "financial_statement" to FINANCIAL_STATEMENT,
    )

    fun forMenu(menuId: String): Map<String, String> = menus[menuId].orEmpty()

    /**
     * Whether the user's own arrangement has anything to say about this menu —
     * the web's `arranged(menuId)` verbatim: only a saved ORDER counts, so
     * hiding one entry leaves the menu on its [MenuGroups] defaults. While this
     * is false the section shows the web's grouped default; once it is true the
     * section shows the user's flat order as saved.
     */
    fun isArranged(menuId: String, sub: MenuPreferences): Boolean =
        sub.order.any { it.startsWith("$menuId/") }

    /**
     * Applies the user's saved sidebar-sub arrangement to one menu's items —
     * the web's idsOf/slot verbatim: saved ids place their entries first,
     * unseen entries keep their declared order at the end, hidden entries are
     * dropped. A mobile key with no web id (a mobile-only entry) can never be
     * placed or hidden from the web, exactly like an id the web has that the
     * other client lacks.
     */
    fun <T> arrange(
        menuId: String,
        items: List<T>,
        sub: MenuPreferences,
        keyOf: (T) -> String,
    ): List<T> {
        val webIdByKey = forMenu(menuId)
        if (webIdByKey.isEmpty()) return items
        val prefix = "$menuId/"
        val hiddenWeb = sub.hidden.asSequence()
            .filter { it.startsWith(prefix) }
            .map { it.removePrefix(prefix) }
            .toSet()
        val visible = items.filter { webIdByKey[keyOf(it)] !in hiddenWeb }
        if (sub.order.none { it.startsWith(prefix) }) return visible

        val byWebId = LinkedHashMap<String, T>()
        visible.forEach { item -> webIdByKey[keyOf(item)]?.let { byWebId.putIfAbsent(it, item) } }
        val placed = mutableListOf<T>()
        sub.order.asSequence()
            .filter { it.startsWith(prefix) }
            .map { it.removePrefix(prefix) }
            .forEach { id -> byWebId.remove(id)?.let { placed.add(it) } }
        // Whatever the saved order never saw keeps its declared position.
        visible.forEach { item ->
            val webId = webIdByKey[keyOf(item)]
            if (webId == null || byWebId.containsKey(webId)) placed.add(item)
        }
        return placed
    }
}
