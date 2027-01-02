package com.example.cashbookbd.navigation

/**
 * The web sidebar's `SIDEBAR_SUB_DEFAULTS` (react `components/Sidebar/
 * sidebarCustomization.tsx`): each top-level menu's entries grouped under
 * headings, in the order the web draws them *before the user arranges the menu*.
 *
 * The keys are this app's own registry keys, so a section-home screen can hand
 * its already-permission-filtered items straight to [rows] and get them back
 * under the web's headings. An entry no group names keeps its declared order
 * after every grouped entry, exactly as the web leaves a report with no group —
 * a screen added later is never lost, it simply has no heading until it is
 * given one here. A heading whose group ends up empty (a trade without
 * installments, a role without stock rights) is dropped by [rows].
 *
 * This is a *default* only: the moment the user's saved sidebar arrangement
 * says anything about a menu, the arranging clients draw their own order and
 * this map is not consulted (see [WebMenuIds.isArranged]).
 */
object MenuGroups {

    /**
     * [section] is the web's `divider:` heading above a tab-group entry (HRM's
     * "Attendance" above "Attendance Reports"); null where the web has none.
     */
    data class Group(val title: String, val keys: List<String>, val section: String? = null)

    /**
     * A row a section-home screen draws: a heading, or one of the menu's items.
     * Ordered exactly as it should appear. [major] marks a [Group.section].
     */
    sealed interface Row<out T> {
        data class Heading(val title: String, val major: Boolean = false) : Row<Nothing>
        data class Entry<out T>(val item: T) : Row<T>
    }

    private val REPORTS = listOf(
        Group(
            "Cash & Bank",
            listOf(
                "cashbook", "cashBankBook", "dailyAccountBook", "bankbook",
                "cashBankReceivedPayment", "bankInformation", "dateWiseTotal",
                "voucherRegister",
            ),
        ),
        Group(
            "Ledger & Due",
            listOf(
                "ledger", "customerSupplierStatement", "labourLedger", "dueList",
                "ageing", "groupReport",
            ),
        ),
        Group(
            "Purchase & Sales",
            listOf(
                "purchaseLedger", "salesLedger", "purchaseReturnLedger",
                "salesReturnLedger", "tilesPurchase", "customerSales", "deliveryReport", "salesReferrer",
            ),
        ),
        Group(
            "Stock",
            listOf(
                "productStock", "stockDetails", "godownStock", "imeiStock", "imeiHistory",
                "productInOut", "dateWiseInOut", "categoryWiseInOut",
            ),
        ),
        Group(
            "Installment & Somity",
            listOf(
                "dueInstallments", "employeeInstallments", "collectionSheet",
                "connectedMember", "monthlyReport", "employeeCollection",
                "areaBalance", "areaCollection", "areaCollectionDate",
            ),
        ),
    )

    /** The web's own top-level Financial Statement menu: its four `FIN_*_TABS` groups. */
    private val FINANCIAL_STATEMENT = listOf(
        Group("Profit Analysis", listOf("productProfitLoss", "productProfitSummary", "invoiceWiseProfit")),
        Group("Periodic Statements", listOf("profitLossDateWise", "monthlyStatement", "expenseReport")),
        Group("Trial Balance", listOf("trialBalanceLevel4", "trialBalanceLevel3", "trialBalance")),
        Group(
            "Final Accounts",
            listOf("profitLoss", "balanceSheet", "businessSummary", "cashFlowStatement", "generalLedger"),
        ),
    )

    private val TRANSACTION = listOf(
        Group("Cash", listOf("cashReceived", "dueCollection", "cashPayment")),
        Group("Bank", listOf("bankReceived", "bankPayment", "bankReconciliation", "chequeRegister")),
        Group(
            "Journal & Others",
            listOf("hotelReceivedEntry", "hotelPaymentEntry", "journal", "interBranchTransfers", "installments", "employeeLoan"),
        ),
        Group("Period End", listOf("budget", "yearClosing")),
    )

    private val INVOICE = listOf(
        Group("Sales", listOf("sales", "salesImport", "delivery", "salesReturn")),
        Group("Purchase", listOf("purchase", "purchaseImport", "purchaseReturn")),
        Group("Other", listOf("tradingCombined", "tilesCombined", "labourInvoice")),
    )

    private val BRANCH_TRANSFER = listOf(
        // The web's four tab groups (BT_*_TABS) as headings, tabs in its order.
        Group("Transfer", listOf("branchIssue", "branchReceive", "transferList", "receiveList")),
        Group("Transfer Reports", listOf("branchTransferReport", "branchReceiveReport", "branchStockReport")),
        Group("Product Out", listOf("materialIssue", "materialIssueList", "materialIssueProductWise", "materialIssueSummary", "productOut", "productOutRegister", "productOutReasons")),
        Group("Product In", listOf("productIn", "productInRegister", "productInReasons")),
    )

    private val PRODUCTS = listOf(
        Group("Products", listOf("productList", "productStockStatement", "productOpeningImport")),
        Group(
            "Classification",
            listOf("categoryList", "brandList", "productGroupList", "packSizeList", "productUnit"),
        ),
        Group("Stock Alerts", listOf("lowStock", "negativeStock", "slowMoving", "warehouseDifference")),
    )

    private val ADMIN = listOf(
        Group(
            "Daily Control",
            listOf("dayClose", "approvalCenter", "voucherApproval", "approvalRemove", "changeVoucherType"),
        ),
        Group(
            "Orders",
            listOf("orders", "orderWithTransaction", "averagePrice", "orderUndelivery", "orderDeliveryHistory"),
        ),
        Group("Uploads", listOf("voucherUpload", "bulkUpload")),
        Group("Company & Branch", listOf("companyList", "branchList", "softwareInfo")),
        Group("Users", listOf("userList", "companyUser", "onlineUsers", "loginHistory")),
        Group("Roles & Permissions", listOf("roles", "addRoles", "addPermission")),
        Group("Settings", listOf("addGroupReport", "highlightRules", "arrangeMenu")),
        Group(
            "Platform",
            listOf(
                "resellers", "adminNotifications", "inAppMessages", "businessTypes",
                "inventorySystems", "tutorialVideos", "websiteTemplates", "appVersions",
            ),
        ),
        Group("SMS", listOf("smsLogs", "smsTemplates")),
    )

    /**
     * HRM: the web's four dividers as sections, its tab-group entries as the
     * headings under them, each entry's tabs (tabGroups.ts) as the rows.
     */
    private val HRM = listOf(
        // Web order: HRM Dashboard, Employees, Separation under the Employees divider.
        Group("Employees", listOf("hrmDashboard", "hrmEmployees", "hrmSeparations"), section = "Employees"),
        Group(
            "Structure",
            listOf("hrmDesignations", "hrmDesignationLevels", "hrmDepartments", "hrmGrades"),
            section = "Employees",
        ),
        Group(
            "Attendance",
            listOf("attendanceEntry", "manualAttendance", "leaveApplications", "hrmLeaveBalance", "hrmUnmatchedPunches"),
            section = "Attendance",
        ),
        Group(
            "Attendance Reports",
            listOf(
                "hrmAttendanceReport", "hrmMonthlyAttendance", "hrmOvertimeReport",
                "hrmEmployeeAttendance", "hrmBranchAttendance", "hrmAttendanceAlerts",
                "hrmHolidayCalendar",
            ),
            section = "Attendance",
        ),
        Group(
            "Attendance Settings",
            listOf("attendanceSetup", "hrmAttendanceDevices", "hrmAuditHistory"),
            section = "Attendance",
        ),
        Group("Salary & Bonus Generate", listOf("salaryGenerate", "bonusGenerate"), section = "Salary & Bonus"),
        Group(
            "Salary Setup",
            listOf("hrmSalaryComponents", "hrmSalaryStructures"),
            section = "Salary & Bonus",
        ),
        Group(
            "Salary Reports",
            listOf("hrmSalarySheet", "hrmBonusReports", "hrmDepartmentSalaryCost", "hrmDailyCostVsProduction", "hrmWageSheet", "hrmSalaryMismatch"),
            section = "Salary & Bonus",
        ),
        Group("Loan", listOf("hrmLoanBalance", "hrmLoanLedger"), section = "Loan"),
    )

    private val REAL_ESTATE = listOf(
        Group(
            "Setup",
            listOf(
                "reAreas", "reProjects", "reBuildings", "reFloors", "reUnits",
                "reChargeTypes", "flatLayout", "reFittingTemplates",
            ),
        ),
        Group(
            "Sales",
            listOf(
                "unitSales", "soldUnits", "reBuyerDues", "reInstallmentCreate", "reCheckRegister",
                "reSalesSummary", "reUnitHandover", "reUnitFittings",
            ),
        ),
        Group("Project Entry", listOf("projectExpense", "projectBankExpense", "projectIncome", "projectPurchase", "projectLabour")),
        Group("Project Reports", listOf("reProjectSummary", "projectCostReport", "projectIncomeReport")),
    )

    /** Assets: the web's one entry, its page's tabs (AssetSetup.tsx) as the rows. */
    private val ASSET = listOf(
        Group(
            "Categories & Register",
            listOf(
                "assetItems", "assetRegister", "assetHandovers", "assetVerification",
                "assetCategories", "assetDepreciation", "assetSchedule", "assetCwip", "assetSetup",
            ),
        ),
    )

    private val HOTEL = listOf(
        Group("Bookings", listOf("hotelBookings", "hotelSettledBookings", "hotelCalendar")),
        Group(
            "Operations",
            listOf("hotelHousekeeping", "hotelAmenityIssue"),
        ),
        Group("Reports & Setup", listOf("hotelReports", "hotelBookingDue", "hotelSetup")),
    )

    private val CUSTOMER = listOf(
        Group("Customers", listOf("customers", "customerOpeningImport")),
        Group("Chart of Accounts", listOf("coaL1", "coaL2", "coaL3", "coaL4", "bankOpening")),
    )

    private val VR_SETTINGS = listOf(
        Group("Corrections", listOf("voucherDateChange", "voucherDelete", "installmentDelete", "recycleBin")),
        Group("Audit", listOf("history", "logChanges", "reportMismatch", "auditTrail", "mitchMatch")),
    )

    /** Keyed by the drawer/menu id the section-home screens pass in. */
    /** Production (Manufacturing): the web puts all nine entries in one group. */
    /**
     * Import (web 62b0b2a3): four pages with no heading, then a "Reports"
     * label row over the seven reports. A blank title draws no heading.
     */
    private val IMPORT = listOf(
        Group("", listOf("importFiles", "importHsCodes", "importSettings")),
        Group(
            "Reports",
            listOf(
                "importRegister", "importLandedCost", "importSupplierDue", "importLcStatus",
                "importEstimateVsActual", "importProductHistory", "importLeadTime",
            ),
        ),
    )

    /** Quotation (web f8c08eab): its three dividers, Quotation / Reports / Settings. */
    private val QUOTATION = listOf(
        Group("Quotation", listOf("quotation_list", "quotation_new")),
        Group("Reports", listOf("quotation_report_register", "quotation_report_conversion", "quotation_report_expiring")),
        Group("Settings", listOf("quotation_settings")),
    )

    /** LPG Business (web 2026-12-06): Dashboard, then Setup / Transactions / Reports. */
    private val LPG = listOf(
        Group(
            "Transactions",
            listOf("lpg_sale", "lpg_purchase", "lpg_empty_received", "lpg_empty_returned", "lpg_damaged", "lpg_swap", "lpg_vouchers"),
        ),
        Group(
            "Reports",
            listOf(
                "lpg_report_stock", "lpg_report_other_brand_empties", "lpg_report_customer_owed",
                "lpg_report_company_owed", "lpg_report_daily_sales", "lpg_report_cylinder_ledger",
            ),
        ),
        Group("Setup", listOf("lpg_cylinders", "lpg_exchange_settings", "lpg_opening_stock", "lpg_owed_opening")),
    )

    /** Production (web b07ecc8c): the sidebar's three tab groups. */
    private val PRODUCTION = listOf(
        Group(
            "Transactions",
            listOf("productionEntry", "productionSales", "productionPurchase", "productionSalesReturn"),
        ),
        Group("Setup", listOf("productionRecipe", "productionScheme")),
        Group("Reports", listOf("productionRegister", "productionFreeGoods", "productionExpiry")),
    )

    val menus: Map<String, List<Group>> = mapOf(
        "reports" to REPORTS,
        "financial_statement" to FINANCIAL_STATEMENT,
        "production" to PRODUCTION,
        "import" to IMPORT,
        "quotation" to QUOTATION,
        "lpg" to LPG,
        "transaction" to TRANSACTION,
        "invoice" to INVOICE,
        "branch-transfer" to BRANCH_TRANSFER,
        "products" to PRODUCTS,
        "admin" to ADMIN,
        "hrm" to HRM,
        "real-estate" to REAL_ESTATE,
        "asset" to ASSET,
        "hotel" to HOTEL,
        "customer-supplier" to CUSTOMER,
        "vr_settings" to VR_SETTINGS,
    )

    fun groupsFor(menuId: String): List<Group> = menus[menuId].orEmpty()

    /**
     * Lays [items] out under this menu's headings, in group order, dropping a
     * heading whose group shows nothing. Items no group names keep their
     * declared order after every grouped entry. A menu with no groups — or an
     * item list a group cannot fully claim — comes back as plain entries.
     */
    fun <T> rows(menuId: String, items: List<T>, keyOf: (T) -> String): List<Row<T>> {
        val groups = groupsFor(menuId)
        if (groups.isEmpty()) return items.map { Row.Entry(it) }

        val byKey = items.associateBy(keyOf)
        val used = HashSet<String>()
        val out = mutableListOf<Row<T>>()

        var section: String? = null
        groups.forEach { group ->
            val members = group.keys.mapNotNull { key -> byKey[key]?.also { used.add(key) } }
            if (members.isNotEmpty()) {
                if (group.section != null && group.section != section) out += Row.Heading(group.section, major = true)
                section = group.section
                // "Loan" under "Loan": the entry adds nothing to its own section heading.
                if (group.title.isNotEmpty() && group.title != group.section) out += Row.Heading(group.title)
                members.forEach { out += Row.Entry(it) }
            }
        }

        // Whatever no group named — a report the list has not caught up with —
        // keeps its place at the end, under no heading.
        items.filter { keyOf(it) !in used }.forEach { out += Row.Entry(it) }
        return out
    }
}
