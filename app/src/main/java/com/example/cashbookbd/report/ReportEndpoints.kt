package com.example.cashbookbd.report

/**
 * Maps each report's [ReportConfig.endpointKey] to its API path, mirroring the
 * web app's `reportEndpoints`.
 *
 * Paths are RELATIVE to `BuildConfig.BASE_URL` (which already ends in `/api/`),
 * so they carry no leading slash and no `/api` prefix — Retrofit's `@Url`
 * resolves them against the base URL.
 */
object ReportEndpoints {

    val map: Map<String, String> = mapOf(
        "dateWiseTotal" to "reports/date-wise-total-data",
        "cashbook" to "reports/cashbook",
        "bankbook" to "reports/bankbook",
        "profitLoss" to "reports/profit-loss",
        "profitLossExpenseSummary" to "reports/profit-loss-expense-summary",
        "balanceSheet" to "reports/balance-sheet",
        "trialBalanceLevel3" to "reports/trialbalance-level3",
        "trialBalanceLevel4" to "reports/trialbalance-level4",
        // The two financial statements below Trial Balance Details.
        "cashFlowStatement" to "reports/cash-flow-statement",
        "generalLedger" to "reports/general-ledger",
        "generalLedgerAccounts" to "reports/general-ledger/accounts",
        // Financial Statement → Invoice Wise Profit (react f0028a3b).
        "invoiceWiseProfit" to "reports/invoice-wise-profit",
        "cashBankReceivedPayment" to "reports/cash-bank-received-payment",
        "bankInformation" to "reports/bank-information-data",
        "connectedMember" to "reports/connected-member-data",
        "productProfitLoss" to "reports/product-profit-loss",
        // Financial Statement: Profit Analysis / Periodic Statements / Final Accounts.
        "productProfitSummary" to "reports/product-profit-summary",
        "profitLossDateWise" to "reports/profit-loss-date-wise",
        "monthlyStatement" to "reports/monthly-statement",
        "businessSummary" to "reports/business-summary",
        "businessSummaryDetail" to "reports/business-summary-detail",
        // Branch Transfer → Product Out: the Material Issue reports.
        "materialIssueProductWise" to "material-issue/report/product-wise",
        "materialIssueSummary" to "material-issue/report/summary",
        "customerSupplierStatement" to "reports/ledger-with-product",
        "dueInstallments" to "accounts/installment/filter",
        "employeeInstallments" to "accounts/installment/employees",
        "dueList" to "reports/duelist",
        // The two accounts reports (api c2ffabbf) — native screens; listed so
        // the registry stays complete.
        "ageing" to "ageing",
        "auditTrail" to "audit-trail",
        "ledger" to "reports/api-ledger",
        "productLedgerData" to "reports/product-ledger-data",
        "labourLedger" to "reports/labour/ledger",
        "purchaseLedger" to "reports/purchase/ledger",
        // Needs the API's TilesPurchaseReportController (worktree, not yet on Reseller).
        "tilesPurchase" to "reports/tiles-purchase",
        "salesLedger" to "reports/sales/ledger",
        "mitchMatch" to "reports/mitch-match/data",
        "groupReport" to "reports/group/report/data",
        "collectionSheet" to "somity-report/collection-sheet",
        "monthlyReport" to "somity-report/monthly-report/data",
        "employeeCollection" to "somity-report/emp-wise-aday/data",
        "areaBalance" to "area/list",
        "areaCollection" to "area/collection",
        "areaCollectionDate" to "area/collection-date",
        "closingStock" to "reports/closing-stock",
        "productStock" to "reports/product-stock",
        "imeiStock" to "reports/stock-imei-data",
        "imeiHistory" to "reports/imei-history",
        "godownStock" to "reports/godown-stock/data",
        "categoryWiseInOut" to "reports/category-wise-in-out",
        "dateWiseInOut" to "reports/in-out/date-wise/data",
        "dateWiseInOutDetails" to "reports/in-out/date-wise/details",
        "branchTransferReport" to "reports/branch-transfer",
        "branchReceiveReport" to "reports/branch-receive",
        "branchStockReport" to "reports/branch-stock",

        // Requisition section (RequisitionController in the Laravel api.php).
        "requisitionComparison" to "requisition/comparison",

        // Import section (Import/ImportReportController — import.report + the
        // branch's import_module switch).
        "importRegister" to "import/report/register",
        "importSupplierDue" to "import/report/due",
        "importLcStatus" to "import/report/lc-status",
        "importProductHistory" to "import/report/product-history",
        "importLeadTime" to "import/report/supplier-lead-time",

        // HRM section (see the hrms route group in the Laravel api.php).
        "hrmAttendanceReport" to "hrms/attendance/entries/report",
        "hrmAuditHistory" to "hrms/attendance/entries/audit-history",
        "hrmMonthlySummary" to "hrms/attendance/monthly-summary",
        "hrmHolidays" to "hrms/attendance/holidays",
        "hrmLoanBalance" to "hrms/loan/balance",
        "hrmLoanLedger" to "hrms/loan/ledger",
        "hrmSalarySheet" to "hrms/salary-sheet",
        "hrmMismatchPayment" to "reports/hrm-mismatch-payment/data",
        "hrmBonusSheet" to "hrms/festival-bonus-sheet",
        "hrmLeaveBalance" to "hrms/attendance/leave-balances",
        "hrmDepartmentSalaryCost" to "hrms/salary-department-cost",
        "hrmDailyCostVsProduction" to "hrms/reports/daily-cost-vs-production",
        "hrmWageSheet" to "hrms/salary-wage-sheet",
    )

    fun path(endpointKey: String): String? = map[endpointKey]
}
