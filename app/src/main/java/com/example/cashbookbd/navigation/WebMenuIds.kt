package com.example.cashbookbd.navigation

import com.example.cashbookbd.data.repository.MenuPreferences

/**
 * The web sidebar's per-entry ids, keyed by the mobile registry key — the
 * `sidebar-sub` record stores "menuId/webEntryId", so this table is what lets
 * one saved arrangement drive both clients. The web ids are whatever each
 * NavLink was written with (route keys or literal paths), verbatim.
 */
object WebMenuIds {

    /** Reports — five tab-group entries (web 5a0133e5), group ids as below. */
    private val REPORTS: Map<String, String> = group(
        "reports/cashbook" to listOf(
            "cashbook", "cashBankBook", "dailyAccountBook", "bankbook",
            "cashBankReceivedPayment", "bankInformation", "dateWiseTotal", "voucherRegister",
        ),
        "reports/ledger" to listOf(
            "ledger", "customerSupplierStatement", "labourLedger", "dueList", "ageing", "groupReport",
        ),
        "reports/purchase-ledger" to listOf(
            "purchaseLedger", "salesLedger", "purchaseReturnLedger", "salesReturnLedger",
            "customerSales", "deliveryReport", "salesReferrer",
        ),
        "reports/product/stock" to listOf(
            "productStock", "stockDetails", "godownStock", "imeiStock", "imeiHistory",
            "productInOut", "dateWiseInOut", "categoryWiseInOut",
        ),
        "reports/due-installments" to listOf(
            "dueInstallments", "employeeInstallments", "collectionSheet", "connectedMember", "monthlyReport",
            "employeeCollection", "areaBalance", "areaCollection", "areaCollectionDate",
        ),
    )

    private val TRANSACTION: Map<String, String> = mapOf(
        // The four accounts screens the web lists first (acd3d4f5).
        "bankReconciliation" to "accounts/bank/reconciliation",
        "chequeRegister" to "accounts/cheque-register",
        "yearClosing" to "accounts/year-closing",
        "budget" to "accounts/budget",
        "cashReceived" to "cash_receive",
        "dueCollection" to "due_collection",
        "cashPayment" to "accounts/cash/payment",
        "bankReceived" to "accounts/bank/receive",
        "bankPayment" to "accounts/bank/payment",
        "installments" to "installment_list",
        "employeeLoan" to "employee_loan",
        "purchaseAdvance" to "purchase_advance",
        "hotelReceivedEntry" to "hotel_received_entry",
        "hotelPaymentEntry" to "hotel_payment_entry",
        "journal" to "accounts/journal",
        "interBranchTransfers" to "accounts/inter-branch",
        "hotelAssetPurchase" to "hotel_asset_purchase",
    )

    private val INVOICE: Map<String, String> = mapOf(
        "sales" to "invoice/sales",
        "salesImport" to "inv_sales_import",
        "delivery" to "inv_delivery",
        "salesReturn" to "inv_sales_return",
        "purchase" to "invoice/purchase",
        "purchaseImport" to "inv_purchase_import",
        "purchaseReturn" to "inv_purchase_return",
        "tradingCombined" to "inv_trading_combined",
        "labourInvoice" to "invoice/labour-invoice",
    )

    /** Branch Transfer — four tab-group entries (web e0932d50, BT_*_TABS). */
    private val BRANCH_TRANSFER: Map<String, String> = group(
        "branch_transfer" to listOf("branchIssue", "branchReceive", "transferList", "receiveList"),
        "report_branch_transfer" to listOf("branchTransferReport", "branchReceiveReport", "branchStockReport"),
        "material_issue" to listOf("materialIssue", "materialIssueList", "materialIssueProductWise", "materialIssueSummary", "productOut", "productOutRegister", "productOutReasons"),
        "product_in" to listOf("productIn", "productInRegister", "productInReasons"),
    )

    /** Products — three tab-group entries. */
    private val PRODUCTS: Map<String, String> = group(
        "product/product-list" to listOf("productList", "productStockStatement", "productOpeningImport"),
        "category/category-list" to listOf("categoryList", "brandList", "productGroupList", "packSizeList", "productUnit"),
        "product_low_stock" to listOf("lowStock", "negativeStock", "slowMoving", "warehouseDifference"),
    )

    /** Customers — two tab-group entries. */
    private val CUSTOMER: Map<String, String> = group(
        "customer-supplier/list" to listOf("customers", "customerOpeningImport", "areaInformation"),
        "coal1/coal1-list" to listOf("coaL1", "coaL2", "coaL3", "coaL4", "bankOpening"),
    )

    /** VR Settings — two tab-group entries. */
    private val VR_SETTINGS: Map<String, String> = group(
        "admin_change_date" to listOf("voucherDateChange", "voucherDelete", "installmentDelete", "recycleBin"),
        "voucher_history" to listOf("history", "logChanges", "reportMismatch", "auditTrail", "mitchMatch"),
    )

    /**
     * Admin — nine tab-group entries since web 5a0133e5: the web's sidebar-sub
     * id is the GROUP's, so every tab of one group shares it.
     */
    private val ADMIN: Map<String, String> = group(
        "admin/dayclose" to listOf("dayClose", "approvalCenter", "voucherApproval", "approvalRemove", "changeVoucherType"),
        "order/order-list" to listOf("orders", "orderWithTransaction", "averagePrice", "orderUndelivery", "orderDeliveryHistory"),
        "admin/image-upload" to listOf("voucherUpload", "bulkUpload"),
        "company_list" to listOf("companyList", "branchList", "softwareInfo"),
        "user_list" to listOf("userList", "companyUser", "onlineUsers", "loginHistory"),
        "roles" to listOf("roles", "addRoles", "addPermission"),
        "menu_arrangement" to listOf("addGroupReport", "highlightRules", "arrangeMenu"),
        "reseller_admin" to listOf(
            "resellers", "adminNotifications", "inAppMessages", "businessTypes",
            "inventorySystems", "tutorialVideos", "websiteTemplates", "appVersions",
        ),
        "sms_send" to listOf("smsLogs", "smsTemplates"),
    )

    /** HRM — nine tab-group entries (web 8038c01b), group ids as above. */
    private val HRM: Map<String, String> = group(
        "hrms_dashboard" to listOf("hrmDashboard"),
        "hrms/employees" to listOf("hrmEmployees"),
        "hrms_separation_list" to listOf("hrmSeparations"),
        "hrms_designation_list" to listOf("hrmDesignations", "hrmDesignationLevels", "hrmDepartments", "hrmGrades"),
        "hrms_attendance_entries" to listOf(
            "attendanceEntry", "manualAttendance", "leaveApplications", "hrmLeaveBalance", "hrmEarnedLeave", "hrmUnmatchedPunches",
        ),
        "hrms_attendance_report" to listOf(
            "hrmAttendanceReport", "hrmMonthlyAttendance", "hrmOvertimeReport",
            "hrmEmployeeAttendance", "hrmBranchAttendance", "hrmAttendanceAlerts", "hrmHolidayCalendar",
        ),
        "hrms_attendance_setup" to listOf("attendanceSetup", "hrmAttendanceDevices", "hrmAuditHistory"),
        "hrms/salary/salary-generate" to listOf("salaryGenerate", "bonusGenerate"),
        "hrms_salary_component_list" to listOf("hrmSalaryComponents", "hrmSalaryStructures"),
        "hrms/salary-sheet" to listOf("hrmSalarySheet", "hrmBonusReports", "hrmDepartmentSalaryCost", "hrmDailyCostVsProduction", "hrmWageSheet", "hrmSalaryMismatch"),
        "employee_loan_balance" to listOf("hrmLoanBalance", "hrmLoanLedger"),
    )

    /** Real Estate — four tab-group entries (web e0932d50). */
    private val REAL_ESTATE: Map<String, String> = group(
        "real-estate/area-list" to listOf(
            "reAreas", "reProjects", "reBuildings", "reFloors", "reUnits", "reChargeTypes", "flatLayout", "reFittingTemplates",
        ),
        "real-estate/unit-sales" to listOf(
            "unitSales", "soldUnits", "reBuyerDues", "reInstallmentCreate", "reCheckRegister", "reSalesSummary",
            "reUnitHandover", "reUnitFittings",
        ),
        "real_estate_project_expense" to listOf("projectExpense", "projectBankExpense", "projectIncome", "projectPurchase", "projectLabour"),
        "real_estate_project_summary_report" to listOf("reProjectSummary", "projectCostReport", "projectIncomeReport"),
    )

    private fun group(vararg groups: Pair<String, List<String>>): Map<String, String> =
        groups.flatMap { (webId, keys) -> keys.map { it to webId } }.toMap()

    /** Hotel — the web's five-entry group. */
    private val HOTEL: Map<String, String> = mapOf(
        "hotelBookings" to "hotel_bookings",
        "hotelCalendar" to "hotel_calendar",
        "hotelHousekeeping" to "hotel_housekeeping",
        "hotelAmenityIssue" to "hotel_amenity_issue",
        "hotelReports" to "hotel_reports",
        "hotelBookingDue" to "hotel_booking_due",
        "hotelSetup" to "hotel_setup",
    )

    /** Financial Statement — the web's own top-level statements menu. */
    private val FINANCIAL_STATEMENT: Map<String, String> = group(
        "product_profit_loss" to listOf("productProfitLoss", "productProfitSummary", "invoiceWiseProfit"),
        "profit_loss_date_wise" to listOf("profitLossDateWise", "monthlyStatement", "expenseReport"),
        "trial_balance_level4" to listOf("trialBalanceLevel4", "trialBalanceLevel3", "trialBalance"),
        "profit_loss" to listOf("profitLoss", "balanceSheet", "businessSummary", "cashFlowStatement", "generalLedger"),
    )

    /** Production — three tab-group entries (web b07ecc8c), group ids as below. */
    private val PRODUCTION: Map<String, String> = group(
        "production_entry" to listOf("productionEntry", "productionSales", "productionPurchase", "productionSalesReturn"),
        "production_recipe" to listOf("productionRecipe", "productionScheme"),
        "production_register" to listOf("productionRegister", "productionFreeGoods", "productionExpiry"),
    )

    /** Assets — the web's one-child group; the app lists its tabs as entries. */
    private val ASSET: Map<String, String> = group(
        "asset_setup" to listOf(
            "assetItems", "assetRegister", "assetHandovers", "assetVerification",
            "assetCategories", "assetDepreciation", "assetSchedule", "assetCwip", "assetSetup",
        ),
    )

    /** Labour Items — arrangeable since web d933c6a. */
    private val LABOUR_ITEMS: Map<String, String> = mapOf(
        "labourCategories" to "labour_category",
        "labourItems" to "labour_item",
    )

    /** Quotation (web f8c08eab) — the mobile keys ARE the web sidebar ids. */
    private val QUOTATION: Map<String, String> =
        com.example.cashbookbd.quotation.QuotationMenu.all.associate { it.key to it.key }

    /** LPG Business (web 2026-12-06) — the mobile keys ARE the web sidebar ids. */
    private val LPG: Map<String, String> =
        com.example.cashbookbd.lpg.LpgMenu.all.associate { it.key to it.key }

    /** The drawer's two groups (AuthenticatedShell): their entries carry the web ids as keys. */
    private val DASHBOARD: Map<String, String> = mapOf(
        "dashboard" to "dashboard",
        "delivery_dashboard" to "delivery_dashboard",
        "lpg_dashboard" to "lpg_dashboard",
        "import_dashboard" to "import_dashboard",
        "reseller" to "reseller",
        "insights" to "insights",
    )
    private val ANALYTICS: Map<String, String> = mapOf("item/item-chart" to "item/item-chart")

    /** The arrangeable menus and their mobile-key → web-id tables. */
    val menus: Map<String, Map<String, String>> = mapOf(
        "dashboard" to DASHBOARD,
        "al-charts" to ANALYTICS,
        "reports" to REPORTS,
        "transaction" to TRANSACTION,
        "invoice" to INVOICE,
        "branch-transfer" to BRANCH_TRANSFER,
        "products" to PRODUCTS,
        "customer-supplier" to CUSTOMER,
        "vr_settings" to VR_SETTINGS,
        "admin" to ADMIN,
        "hrm" to HRM,
        "real-estate" to REAL_ESTATE,
        "labour_items" to LABOUR_ITEMS,
        "hotel" to HOTEL,
        "asset" to ASSET,
        "production" to PRODUCTION,
        "financial_statement" to FINANCIAL_STATEMENT,
        "quotation" to QUOTATION,
        "lpg" to LPG,
    )

    fun forMenu(menuId: String): Map<String, String> = menus[menuId].orEmpty()

    /**
     * The web's `divider:` ids in SIDEBAR_SUB_DEFAULTS, by the [MenuGroups]
     * heading each one is — so a first arrangement saved from the phone keeps
     * the headings the web drew before it (their keys are fixed on the web).
     */
    val defaultDividers: Map<String, Map<String, String>> = mapOf(
        "transaction" to listOf("tcash:Cash", "tbank:Bank", "tgen:Journal & Others", "tper:Period End"),
        "invoice" to listOf("isale:Sales", "ipur:Purchase", "ioth:Other"),
        "hotel" to listOf("hbook:Bookings", "hops:Operations", "hset:Reports & Setup"),
        "hrm" to listOf("hemp:Employees", "hatt:Attendance", "hsal:Salary & Bonus", "hloan:Loan"),
        "quotation" to listOf("qmain:Quotation", "qrep:Reports", "qset:Settings"),
        "lpg" to listOf("ltrx:Transactions", "lrep:Reports", "lset:Setup"),
    ).mapValues { (_, ids) -> ids.associate { it.substringAfter(':') to "divider:$it" } }

    /**
     * Whether the user's own arrangement has anything to say about this menu —
     * the web's `arranged(menuId)` verbatim: only a saved ORDER counts, so
     * hiding one entry leaves the menu on its [MenuGroups] defaults. While this
     * is false the section shows the web's grouped default; once it is true the
     * section shows the user's flat order as saved.
     */
    /**
     * The saved order with every entry it never saw (one added after the user
     * arranged the menu) put back beside its declared neighbour: right after
     * the nearest earlier entry already placed, or first when there is none.
     * Without this a new entry -- HRM Dashboard -- sank to the bottom.
     */
    private fun savedOrder(menuId: String, sub: MenuPreferences, declared: List<String>): List<String> {
        val prefix = "$menuId/"
        val merged = sub.order.filter { it.startsWith(prefix) }.map { it.removePrefix(prefix) }.toMutableList()
        val ids = declared.distinct()
        ids.forEachIndexed { i, id ->
            if (id in merged) return@forEachIndexed
            val prev = ids.subList(0, i).lastOrNull { it in merged }
            merged.add(if (prev == null) 0 else merged.indexOf(prev) + 1, id)
        }
        return merged
    }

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

        // A tab-group id carries every tab of its group, kept together.
        val byWebId = LinkedHashMap<String, MutableList<T>>()
        visible.forEach { item -> webIdByKey[keyOf(item)]?.let { byWebId.getOrPut(it) { mutableListOf() } += item } }
        val placed = mutableListOf<T>()
        savedOrder(menuId, sub, visible.mapNotNull { webIdByKey[keyOf(it)] })
            .forEach { id -> byWebId.remove(id)?.let { placed.addAll(it) } }
        // Whatever the saved order never saw keeps its declared position.
        visible.forEach { item ->
            val webId = webIdByKey[keyOf(item)]
            if (webId == null) placed.add(item) else byWebId.remove(webId)?.let { placed.addAll(it) }
        }
        return placed
    }

    /**
     * An arranged menu as the web draws it: [items] (already through [arrange])
     * in the saved entry order, each `divider:` the saved order holds as a
     * heading (dropped while nothing follows it), and a tab-group entry's
     * name ([MenuGroups] title) above its tabs. A menu the user has not
     * arranged comes back flat — the callers draw [MenuGroups.rows] for that.
     */
    fun <T> arrangedRows(
        menuId: String,
        items: List<T>,
        sub: MenuPreferences,
        keyOf: (T) -> String,
    ): List<MenuGroups.Row<T>> {
        if (!isArranged(menuId, sub)) return items.map { MenuGroups.Row.Entry(it) }
        val table = forMenu(menuId)
        val shared = table.values.groupingBy { it }.eachCount()
        // A divider heads tab-group headings where the menu has them (HRM).
        val major = shared.values.any { it > 1 }
        val byWebId = LinkedHashMap<String, MutableList<T>>()
        items.forEach { item -> table[keyOf(item)]?.let { byWebId.getOrPut(it) { mutableListOf() } += item } }

        val out = mutableListOf<MenuGroups.Row<T>>()
        var pending: String? = null
        fun flush() {
            pending?.let { out += MenuGroups.Row.Heading(it, major = major) }
            pending = null
        }
        savedOrder(menuId, sub, items.mapNotNull { table[keyOf(it)] }).forEach { id ->
            if (com.example.cashbookbd.data.repository.isMenuDivider(id)) {
                pending = com.example.cashbookbd.data.repository.menuDividerLabel(id)
                return@forEach
            }
            val members = byWebId.remove(id) ?: return@forEach
            flush()
            emitEntry(menuId, id, members, shared, keyOf, out)
        }
        // What the saved order never saw lands at the end, under the last heading.
        val placed = out.filterIsInstance<MenuGroups.Row.Entry<T>>().map { it.item }.toSet()
        val rest = items.filter { it !in placed }
        if (rest.isNotEmpty()) flush()
        rest.forEach { item ->
            val webId = table[keyOf(item)]
            if (webId == null) out += MenuGroups.Row.Entry(item)
            else byWebId.remove(webId)?.let { emitEntry(menuId, webId, it, shared, keyOf, out) }
        }
        return out
    }

    /** One web entry: a tab group's name above its tabs, a plain entry alone. */
    private fun <T> emitEntry(
        menuId: String,
        webId: String,
        members: List<T>,
        shared: Map<String, Int>,
        keyOf: (T) -> String,
        out: MutableList<MenuGroups.Row<T>>,
    ) {
        if ((shared[webId] ?: 0) > 1) {
            MenuGroups.groupsFor(menuId).firstOrNull { keyOf(members.first()) in it.keys }
                // "Loan" right under a "Loan" divider adds nothing.
                ?.takeIf { (out.lastOrNull() as? MenuGroups.Row.Heading)?.title != it.title }
                ?.let { out += MenuGroups.Row.Heading(it.title) }
        }
        members.forEach { out += MenuGroups.Row.Entry(it) }
    }
}
