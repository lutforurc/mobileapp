package com.example.cashbookbd.navigation

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.cashbookbd.ui.common.PermissionGate

/**
 * Routes of the forms and reports brought across in the 2026-10 web parity
 * pass (react up to 2d0d2762). Kept apart from [Routes] so the pass reads as
 * one piece; every destination is gated on the permission its web page's own
 * route guard checks, so a deep link can never open what the menu hides.
 *
 * Printing is deliberately not carried: these screens show and save, and the
 * papers stay on the web.
 */
object ParityRoutes {
    // ---- Reports ----
    const val CUSTOMER_SALES = "reports/customer-sales"
    /** One IMEI's purchase, sale and dues; the app's own screen, the web has none. */
    const val IMEI_HISTORY = "reports/imei-history"
    // The two financial statements below Trial Balance Details (react 08ca7cf4).
    const val CASH_FLOW_STATEMENT = "reports/cash-flow-statement"
    const val GENERAL_LEDGER = "reports/general-ledger"
    const val INVOICE_WISE_PROFIT = "reports/invoice-wise-profit"
    // Financial Statement's bespoke statements (ui/reports/PeriodicStatementScreens.kt).
    const val PROFIT_LOSS_DATE_WISE = "reports/profit-loss-date-wise"
    const val MONTHLY_STATEMENT = "reports/monthly-statement"
    const val BUSINESS_SUMMARY = "reports/business-summary"
    const val FINANCIAL_STATEMENT = "reports/financial-statement"
    const val DAILY_ACCOUNT_BOOK = "reports/daily-account-book"
    const val SALES_REFERRER = "reports/sales-referrer"
    const val DELIVERY_REPORT = "reports/delivery"
    private const val DELIVERY_REPORT_PATTERN = "reports/delivery?from={from}&to={to}"

    fun deliveryReport(from: String?, to: String?): String =
        "reports/delivery?from=${Uri.encode(from.orEmpty())}&to=${Uri.encode(to.orEmpty())}"

    // ---- Delivery (Tiles and Sanitary) ----
    const val DELIVERY_DASHBOARD = "delivery/dashboard"
    private const val DELIVERY_PATTERN = "invoice/delivery?invoice_no={invoice_no}"

    fun delivery(invoiceNo: String?): String =
        "invoice/delivery?invoice_no=${Uri.encode(invoiceNo.orEmpty())}"

    // ---- Branch Transfer: Product Out / Product In and the split lists ----
    const val PRODUCT_OUT = "inventory/product-out"
    const val PRODUCT_OUT_REASONS = "inventory/product-out/reasons"
    const val PRODUCT_OUT_REGISTER = "inventory/product-out/register"
    const val PRODUCT_IN = "inventory/product-in"
    const val PRODUCT_IN_REASONS = "inventory/product-in/reasons"
    const val PRODUCT_IN_REGISTER = "inventory/product-in/register"
    const val TRANSFER_LIST = "reports/branch-transfer-list"
    const val RECEIVE_LIST = "reports/branch-receive-list"

    // ---- Company Scheme ----
    const val COMPANY_SCHEME = "company-scheme/home"
    const val COMPANY_SCHEME_RECEIVABLE = "company-scheme/receivable"
    const val COMPANY_SCHEME_RECEIPTS = "company-scheme/receipts"

    // ---- HRM attendance (built on the client like the web) ----
    const val ATTENDANCE_DAILY = "hrms/attendance/report"

    fun attendanceException(type: com.example.cashbookbd.ui.hrm.AttendanceReportType): String =
        "hrms/attendance/exception/${type.name}"

    // ---- Account (the user menu) ----
    const val SWITCH_BRANCH = "account/switch-branch"
    const val CHANGE_PASSWORD = "account/change-password"
    const val OFFICE_HOURS = "account/office-hours"

    // ---- Admin ----
    const val APPROVAL_CENTER = "admin/approval-center"
    const val APPROVAL_AUDIT = "admin/approval-center/audit"
    const val VOUCHER_UPLOAD = "admin/image-upload"
    const val BULK_UPLOAD = "admin/bulk-upload"
    const val WEBSITE_TEMPLATES = "admin/website-templates"
    const val APP_VERSIONS = "admin/app-versions"
    const val SERVER_MANAGEMENT = "admin/server-management"
    const val RESELLER_ADMIN = "admin/resellers"

    // ---- Old Software ----
    const val LEGACY_ACCOUNTS = "legacy/accounts"

    // ---- Excel imports ----
    const val PRODUCT_OPENING_IMPORT = "product/opening-import"
    const val PRODUCT_STOCK_STATEMENT = "product/product-statement"
    const val CUSTOMER_OPENING_IMPORT = "customer/opening-import"
    const val PURCHASE_IMPORT = "invoice/purchase-import"
    const val SALES_IMPORT = "invoice/sales-import"

    // ---- Tiles and Sanitary's own invoices ----
    const val TILES_SALES = "invoice/tiles/sales"
    /** A sale filled from a sales order, on the branch's own form: `…/{orderId}/{orderNo}`. */
    const val SALES_FROM_ORDER = "invoice/sales/order"
    const val TILES_PURCHASE = "invoice/tiles/purchase"
    const val TILES_SALES_RETURN = "invoice/tiles/sales-return"
    const val TILES_PURCHASE_RETURN = "invoice/tiles/purchase-return"
    const val TILES_COMBINED = "invoice/tiles/combined"

    // ---- VR Settings ----
    const val REPORT_MISMATCH = "vr-settings/report-mismatch"

    internal val deliveryPattern get() = DELIVERY_PATTERN
    internal val deliveryReportPattern get() = DELIVERY_REPORT_PATTERN
}

private fun optionalString(name: String) = navArgument(name) {
    type = NavType.StringType
    nullable = true
    defaultValue = null
}

fun NavGraphBuilder.parityGraph(
    navController: NavHostController,
    backToLogin: () -> Unit,
) {
    // ---- Reports ----
    composable(ParityRoutes.CASH_FLOW_STATEMENT) {
        PermissionGate(anyOf = com.example.cashbookbd.report.ReportMenu.permissionsFor("cashFlowStatement")) {
            com.example.cashbookbd.ui.reports.CashFlowStatementScreen(navController, backToLogin)
        }
    }
    composable(ParityRoutes.GENERAL_LEDGER) {
        PermissionGate(anyOf = com.example.cashbookbd.report.ReportMenu.permissionsFor("generalLedger")) {
            com.example.cashbookbd.ui.reports.GeneralLedgerScreen(navController, backToLogin)
        }
    }
    composable(ParityRoutes.INVOICE_WISE_PROFIT) {
        PermissionGate(anyOf = com.example.cashbookbd.report.ReportMenu.permissionsFor("invoiceWiseProfit")) {
            com.example.cashbookbd.ui.reports.InvoiceWiseProfitScreen(navController, backToLogin)
        }
    }
    composable(ParityRoutes.PROFIT_LOSS_DATE_WISE) {
        PermissionGate(anyOf = com.example.cashbookbd.report.ReportMenu.permissionsFor("profitLossDateWise")) {
            com.example.cashbookbd.ui.reports.ProfitLossDateWiseScreen(navController, backToLogin)
        }
    }
    composable(ParityRoutes.MONTHLY_STATEMENT) {
        PermissionGate(anyOf = com.example.cashbookbd.report.ReportMenu.permissionsFor("monthlyStatement")) {
            com.example.cashbookbd.ui.reports.MonthlyStatementScreen(navController, backToLogin)
        }
    }
    composable(ParityRoutes.BUSINESS_SUMMARY) {
        PermissionGate(anyOf = com.example.cashbookbd.report.ReportMenu.permissionsFor("businessSummary")) {
            com.example.cashbookbd.ui.reports.BusinessSummaryScreen(navController, backToLogin)
        }
    }

    // ---- Production (Manufacturing) ----
    // The menu also needs the branch's manufacture switch; the drawer checks
    // it, and the server refuses both endpoints when it is off.
    composable(com.example.cashbookbd.production.ProductionMenu.ROUTE_HOME) {
        PermissionGate(module = "production", anyOf = com.example.cashbookbd.production.ProductionMenu.PARENT_PERMISSIONS) {
            com.example.cashbookbd.ui.production.ProductionHomeScreen(navController, backToLogin)
        }
    }
    composable(com.example.cashbookbd.production.ProductionMenu.ROUTE_REGISTER) {
        PermissionGate(module = "production", anyOf = listOf("production.report.view")) {
            com.example.cashbookbd.ui.production.ProductionRegisterScreen(navController, backToLogin)
        }
    }
    composable(com.example.cashbookbd.production.ProductionMenu.ROUTE_RECIPE) {
        PermissionGate(module = "production", anyOf = listOf("production.view")) {
            com.example.cashbookbd.ui.production.RecipeScreen(navController, backToLogin)
        }
    }
    composable(com.example.cashbookbd.production.ProductionMenu.ROUTE_SCHEME) {
        PermissionGate(module = "production", anyOf = listOf("production.create")) {
            com.example.cashbookbd.ui.production.ProductionSchemeScreen(navController, backToLogin)
        }
    }
    composable(com.example.cashbookbd.production.ProductionMenu.ROUTE_ENTRY) {
        PermissionGate(module = "production", anyOf = listOf("production.create")) {
            com.example.cashbookbd.ui.production.ProductionEntryScreen(navController, backToLogin)
        }
    }
    composable(com.example.cashbookbd.production.ProductionMenu.ROUTE_SALES) {
        PermissionGate(module = "production", anyOf = listOf("production.create")) {
            com.example.cashbookbd.ui.production.ProductionInvoiceScreen(
                mode = com.example.cashbookbd.ui.production.model.ProductionInvoiceMode.SALE,
                navController = navController,
                onLogout = backToLogin,
            )
        }
    }
    composable(com.example.cashbookbd.production.ProductionMenu.ROUTE_PURCHASE) {
        PermissionGate(module = "production", anyOf = listOf("production.create")) {
            com.example.cashbookbd.ui.production.ProductionInvoiceScreen(
                mode = com.example.cashbookbd.ui.production.model.ProductionInvoiceMode.PURCHASE,
                navController = navController,
                onLogout = backToLogin,
            )
        }
    }
    composable(com.example.cashbookbd.production.ProductionMenu.ROUTE_SALES_RETURN) {
        PermissionGate(module = "production", anyOf = listOf("production.sales.return.create")) {
            com.example.cashbookbd.ui.production.ProductionInvoiceScreen(
                mode = com.example.cashbookbd.ui.production.model.ProductionInvoiceMode.SALES_RETURN,
                navController = navController,
                onLogout = backToLogin,
            )
        }
    }
    composable(com.example.cashbookbd.production.ProductionMenu.ROUTE_FREE_GOODS) {
        PermissionGate(module = "production", anyOf = listOf("production.report.view")) {
            com.example.cashbookbd.ui.production.FreeGoodsScreen(navController, backToLogin)
        }
    }
    composable(com.example.cashbookbd.production.ProductionMenu.ROUTE_EXPIRY) {
        PermissionGate(module = "production", anyOf = listOf("production.report.view")) {
            com.example.cashbookbd.ui.production.ProductionExpiryScreen(navController, backToLogin)
        }
    }
    composable(
        route = com.example.cashbookbd.production.ProductionMenu.ROUTE_COSTING,
        arguments = listOf(navArgument("batchId") { type = NavType.LongType }),
    ) { entry ->
        PermissionGate(module = "production", anyOf = listOf("production.report.view")) {
            com.example.cashbookbd.ui.production.ProductionCostingScreen(
                navController = navController,
                onLogout = backToLogin,
                batchId = entry.arguments?.getLong("batchId") ?: 0L,
            )
        }
    }
    composable(ParityRoutes.FINANCIAL_STATEMENT) {
        PermissionGate(
            anyOf = com.example.cashbookbd.ui.reports.FINANCIAL_PARENT_PERMISSIONS,
        ) {
            com.example.cashbookbd.ui.reports.FinancialStatementHomeScreen(
                navController,
                backToLogin,
            )
        }
    }
    composable(ParityRoutes.CUSTOMER_SALES) {
        PermissionGate(anyOf = listOf("sales.ledger")) {
            com.example.cashbookbd.ui.reports.CustomerSalesScreen(navController, backToLogin)
        }
    }
    composable(ParityRoutes.IMEI_HISTORY) {
        PermissionGate(anyOf = listOf("imei.stock")) {
            com.example.cashbookbd.ui.reports.ImeiHistoryScreen(navController, backToLogin)
        }
    }
    composable(ParityRoutes.DAILY_ACCOUNT_BOOK) {
        PermissionGate(anyOf = listOf("daily.accounts.book")) {
            com.example.cashbookbd.ui.reports.DailyAccountBookScreen(navController, backToLogin)
        }
    }
    composable(ParityRoutes.SALES_REFERRER) {
        PermissionGate(anyOf = listOf("sales.referrer")) {
            com.example.cashbookbd.ui.reports.SalesReferrerScreen(navController, backToLogin)
        }
    }
    composable(
        route = ParityRoutes.deliveryReportPattern,
        arguments = listOf(optionalString("from"), optionalString("to")),
    ) { entry ->
        // The web route guard: delivery.report.view (App.tsx), as the Reports entry.
        PermissionGate(module = "invoice", anyOf = listOf("delivery.report.view")) {
            com.example.cashbookbd.ui.delivery.DeliveryReportScreen(
                navController = navController,
                onLogout = backToLogin,
                from = entry.arguments?.getString("from")?.ifBlank { null },
                to = entry.arguments?.getString("to")?.ifBlank { null },
            )
        }
    }
    // The Reports menu opens the report with no window: the web's blank boxes.
    composable(ParityRoutes.DELIVERY_REPORT) {
        PermissionGate(module = "invoice", anyOf = listOf("delivery.report.view")) {
            com.example.cashbookbd.ui.delivery.DeliveryReportScreen(navController, backToLogin)
        }
    }

    // ---- Delivery ----
    composable(
        route = ParityRoutes.deliveryPattern,
        arguments = listOf(optionalString("invoice_no")),
    ) { entry ->
        PermissionGate(module = "invoice", anyOf = listOf("delivery.view")) {
            com.example.cashbookbd.ui.delivery.DeliveryScreen(
                navController = navController,
                onLogout = backToLogin,
                invoiceNo = entry.arguments?.getString("invoice_no")?.ifBlank { null },
            )
        }
    }
    composable(ParityRoutes.DELIVERY_DASHBOARD) {
        PermissionGate(module = "invoice", anyOf = listOf("delivery.dashboard.view")) {
            com.example.cashbookbd.ui.delivery.DeliveryDashboardScreen(navController, backToLogin)
        }
    }

    // ---- Account: one's own password asks for no permission; the other two do ----
    composable(ParityRoutes.SWITCH_BRANCH) {
        PermissionGate(anyOf = listOf("switch.branch")) {
            com.example.cashbookbd.ui.account.SwitchBranchScreen(navController, backToLogin)
        }
    }
    composable(ParityRoutes.OFFICE_HOURS) {
        PermissionGate(anyOf = listOf("user.edit")) {
            com.example.cashbookbd.ui.account.OfficeHoursScreen(navController, backToLogin)
        }
    }
    composable(ParityRoutes.CHANGE_PASSWORD) {
        com.example.cashbookbd.ui.account.ChangePasswordScreen(navController, backToLogin)
    }

    // ---- Admin: the Approval Center and its audit ----
    composable(ParityRoutes.APPROVAL_CENTER) {
        PermissionGate(anyOf = listOf("approval.center")) {
            com.example.cashbookbd.ui.admin.ApprovalCenterScreen(navController, backToLogin)
        }
    }
    composable(ParityRoutes.APPROVAL_AUDIT) {
        PermissionGate(anyOf = listOf("approval.center")) {
            com.example.cashbookbd.ui.admin.ApprovalAuditScreen(navController, backToLogin)
        }
    }

    composable(ParityRoutes.VOUCHER_UPLOAD) {
        PermissionGate(anyOf = listOf("voucher.photo.upload")) {
            com.example.cashbookbd.ui.admin.VoucherUploadScreen(navController, backToLogin)
        }
    }
    composable(ParityRoutes.WEBSITE_TEMPLATES) {
        PermissionGate(anyOf = listOf("website.templates.manage")) {
            com.example.cashbookbd.ui.admin.WebsiteTemplatesScreen(navController, backToLogin)
        }
    }
    composable(ParityRoutes.SERVER_MANAGEMENT) {
        // The server (PlatformAdmin) is the real gate; the menu entry only shows on the admin host.
        com.example.cashbookbd.ui.admin.ServerManagementScreen(navController, backToLogin)
    }
    composable(ParityRoutes.APP_VERSIONS) {
        PermissionGate(anyOf = listOf("app.version.manage")) {
            com.example.cashbookbd.ui.admin.AppVersionsScreen(navController, backToLogin)
        }
    }
    composable(ParityRoutes.RESELLER_ADMIN) {
        PermissionGate(anyOf = listOf("reseller.view")) {
            com.example.cashbookbd.ui.admin.ResellerAdminScreen(navController, backToLogin)
        }
    }
    composable(ParityRoutes.BULK_UPLOAD) {
        PermissionGate(anyOf = listOf("bulk.photo.upload")) {
            com.example.cashbookbd.ui.admin.BulkUploadScreen(navController, backToLogin)
        }
    }

    composable(ParityRoutes.TILES_SALES) {
        PermissionGate(module = "invoice", anyOf = listOf("sales.create")) {
            com.example.cashbookbd.ui.invoice.TilesInvoiceScreen(navController, backToLogin, com.example.cashbookbd.ui.invoice.TilesInvoiceKind.SALES)
        }
    }
    composable("${ParityRoutes.SALES_FROM_ORDER}/{orderId}/{orderNo}") { entry ->
        PermissionGate(module = "invoice", anyOf = listOf("sales.create")) {
            val orderId = entry.arguments?.getString("orderId").orEmpty()
            val orderNo = entry.arguments?.getString("orderNo").orEmpty()
            val context = androidx.compose.ui.platform.LocalContext.current
            // Settled once: a settings refresh must not swap the form under a half-written bill.
            val tiles = androidx.compose.runtime.saveable.rememberSaveable {
                com.example.cashbookbd.ui.invoice.TilesBranch.isTiles(
                    com.example.cashbookbd.di.ServiceLocator.provideSessionManager(context.applicationContext).state.value.settings,
                    com.example.cashbookbd.ui.invoice.CurrentBranchCache.value,
                )
            }
            if (tiles) {
                com.example.cashbookbd.ui.invoice.TilesInvoiceScreen(
                    navController, backToLogin, com.example.cashbookbd.ui.invoice.TilesInvoiceKind.SALES,
                    orderId = orderId, orderNo = orderNo,
                )
            } else {
                com.example.cashbookbd.ui.invoice.InvoiceFormScreen("sales", navController, backToLogin, orderId = orderId, orderNo = orderNo)
            }
        }
    }
    composable(ParityRoutes.TILES_PURCHASE) {
        PermissionGate(module = "invoice", anyOf = listOf("purchase.create")) {
            com.example.cashbookbd.ui.invoice.TilesInvoiceScreen(navController, backToLogin, com.example.cashbookbd.ui.invoice.TilesInvoiceKind.PURCHASE)
        }
    }
    composable(ParityRoutes.TILES_SALES_RETURN) {
        PermissionGate(module = "invoice", anyOf = listOf("sales.return", "sales.return.create", "sales.return.view", "sales.return.edit")) {
            com.example.cashbookbd.ui.invoice.TilesInvoiceScreen(navController, backToLogin, com.example.cashbookbd.ui.invoice.TilesInvoiceKind.SALES_RETURN)
        }
    }
    composable(ParityRoutes.TILES_PURCHASE_RETURN) {
        PermissionGate(module = "invoice", anyOf = listOf("purchase.return.view")) {
            com.example.cashbookbd.ui.invoice.TilesInvoiceScreen(navController, backToLogin, com.example.cashbookbd.ui.invoice.TilesInvoiceKind.PURCHASE_RETURN)
        }
    }
    composable(ParityRoutes.TILES_COMBINED) {
        PermissionGate(module = "invoice", anyOf = listOf("tiles.combined.create")) {
            com.example.cashbookbd.ui.invoice.TilesCombinedInvoiceScreen(navController, backToLogin)
        }
    }
    composable(com.example.cashbookbd.hotel.HotelMenu.ROUTE_SETTLED_BOOKINGS) {
        PermissionGate(anyOf = listOf("hotel.booking.view")) {
            com.example.cashbookbd.ui.hotel.HotelBookingsScreen(navController, backToLogin, settled = true)
        }
    }
    composable(com.example.cashbookbd.hotel.HotelMenu.ROUTE_BOOKING_DUE) {
        PermissionGate(anyOf = listOf("hotel.booking.due.view")) {
            com.example.cashbookbd.ui.hotel.HotelReportsScreen(navController, backToLogin, dueOnly = true)
        }
    }
    composable(com.example.cashbookbd.asset.AssetMenu.ROUTE_SETUP) {
        PermissionGate(module = "asset", anyOf = listOf(com.example.cashbookbd.asset.AssetMenu.PERM_CATEGORY_VIEW)) {
            com.example.cashbookbd.ui.asset.AssetChartSetupScreen(navController, backToLogin)
        }
    }
    composable(com.example.cashbookbd.ui.transaction.INTER_BRANCH_ROUTE) {
        PermissionGate(anyOf = listOf("interbranch.transfer.view")) {
            com.example.cashbookbd.ui.transaction.InterBranchTransfersScreen(navController, backToLogin)
        }
    }
    composable(com.example.cashbookbd.asset.AssetMenu.ROUTE_ITEMS) {
        PermissionGate(module = "asset", anyOf = listOf(com.example.cashbookbd.asset.AssetMenu.PERM_CATEGORY_VIEW)) {
            com.example.cashbookbd.ui.asset.AssetItemsScreen(navController, backToLogin)
        }
    }
    composable(ParityRoutes.PRODUCT_STOCK_STATEMENT) {
        PermissionGate(anyOf = com.example.cashbookbd.products.ProductsMenu.STOCK_STATEMENT_PERMISSIONS) {
            com.example.cashbookbd.ui.products.ProductStockStatementScreen(navController, backToLogin)
        }
    }
    composable(ParityRoutes.LEGACY_ACCOUNTS) {
        PermissionGate(module = "legacy", anyOf = listOf("legacy.accounts.view")) {
            com.example.cashbookbd.ui.legacy.LegacyAccountsScreen(navController, backToLogin)
        }
    }

    // ---- Excel imports ----
    composable(ParityRoutes.PRODUCT_OPENING_IMPORT) {
        PermissionGate(anyOf = listOf("product.opening.edit")) {
            com.example.cashbookbd.ui.imports.OpeningImportScreen(navController, backToLogin, com.example.cashbookbd.ui.imports.OpeningImportKind.PRODUCT)
        }
    }
    composable(ParityRoutes.CUSTOMER_OPENING_IMPORT) {
        PermissionGate(anyOf = listOf("party.opening.edit")) {
            com.example.cashbookbd.ui.imports.OpeningImportScreen(navController, backToLogin, com.example.cashbookbd.ui.imports.OpeningImportKind.CUSTOMER)
        }
    }
    composable(ParityRoutes.PURCHASE_IMPORT) {
        PermissionGate(module = "invoice", anyOf = listOf("purchase.import")) {
            com.example.cashbookbd.ui.imports.TradingImportScreen(navController, backToLogin, com.example.cashbookbd.ui.imports.TradingImportKind.PURCHASE)
        }
    }
    composable(ParityRoutes.SALES_IMPORT) {
        PermissionGate(module = "invoice", anyOf = listOf("sales.import")) {
            com.example.cashbookbd.ui.imports.TradingImportScreen(navController, backToLogin, com.example.cashbookbd.ui.imports.TradingImportKind.SALES)
        }
    }

    // ---- Hotel: the money side ----
    composable(com.example.cashbookbd.hotel.HotelMenu.ROUTE_ASSET_PURCHASE) {
        PermissionGate(anyOf = listOf("hotel.accounts.transaction.create")) {
            com.example.cashbookbd.ui.hotel.HotelAssetPurchaseScreen(navController, backToLogin)
        }
    }
    // Payment / Received Entry are Transaction entries now, each on its own
    // key (web App.tsx): no Hotel permission asked.
    composable(com.example.cashbookbd.hotel.HotelMenu.ROUTE_PAYMENT_ENTRY) {
        PermissionGate(anyOf = listOf("payment.entry.create")) {
            com.example.cashbookbd.ui.hotel.HotelAccountsEntryScreen(navController, backToLogin, com.example.cashbookbd.ui.hotel.HotelEntryKind.PAYMENT)
        }
    }
    composable(com.example.cashbookbd.hotel.HotelMenu.ROUTE_RECEIVED_ENTRY) {
        PermissionGate(anyOf = listOf("received.entry.create")) {
            com.example.cashbookbd.ui.hotel.HotelAccountsEntryScreen(navController, backToLogin, com.example.cashbookbd.ui.hotel.HotelEntryKind.RECEIVED)
        }
    }

    // ---- VR Settings ----
    composable(ParityRoutes.REPORT_MISMATCH) {
        PermissionGate(anyOf = listOf("mitmatch.report")) {
            com.example.cashbookbd.ui.vrsettings.ReportMismatchScreen(navController, backToLogin)
        }
    }

    // ---- HRM attendance ----
    com.example.cashbookbd.ui.hrm.AttendanceReportType.entries.forEach { type ->
        val route = if (type == com.example.cashbookbd.ui.hrm.AttendanceReportType.DAILY) {
            ParityRoutes.ATTENDANCE_DAILY
        } else {
            ParityRoutes.attendanceException(type)
        }
        composable(route) {
            // The web route guards (App.tsx): Daily on hrm.attendance.report.view,
            // the Alerts trio on hrm.attendance.exception.view.
            val gate = if (type == com.example.cashbookbd.ui.hrm.AttendanceReportType.DAILY) {
                "hrm.attendance.report.view"
            } else {
                "hrm.attendance.exception.view"
            }
            PermissionGate(module = "hrm", anyOf = listOf(gate)) {
                com.example.cashbookbd.ui.hrm.AttendanceReportScreen(navController, backToLogin, type)
            }
        }
    }

    // ---- Company Scheme ----
    composable(ParityRoutes.COMPANY_SCHEME) {
        PermissionGate(module = "company_scheme", anyOf = listOf("company.scheme.view")) {
            com.example.cashbookbd.ui.companyscheme.CompanySchemeHomeScreen(navController, backToLogin)
        }
    }
    composable(ParityRoutes.COMPANY_SCHEME_RECEIVABLE) {
        PermissionGate(module = "company_scheme", anyOf = listOf("company.scheme.view")) {
            com.example.cashbookbd.ui.companyscheme.CompanySchemeReceivableScreen(navController, backToLogin)
        }
    }
    composable(ParityRoutes.COMPANY_SCHEME_RECEIPTS) {
        PermissionGate(module = "company_scheme", anyOf = listOf("company.scheme.view")) {
            com.example.cashbookbd.ui.companyscheme.CompanySchemeReceiptsScreen(navController, backToLogin)
        }
    }

    // ---- Product Out / Product In ----
    stockSlipRoutes(navController, backToLogin)
    composable(ParityRoutes.TRANSFER_LIST) {
        PermissionGate(module = "branch-transfer",
            anyOf = listOf("branch.issue.list.view"),
        ) {
            com.example.cashbookbd.ui.inventory.TransferListScreen(navController, backToLogin, fixedTab = 0)
        }
    }
    composable(ParityRoutes.RECEIVE_LIST) {
        PermissionGate(module = "branch-transfer",
            anyOf = listOf("branch.received.list.view"),
        ) {
            com.example.cashbookbd.ui.inventory.TransferListScreen(navController, backToLogin, fixedTab = 1)
        }
    }
}

private fun NavGraphBuilder.stockSlipRoutes(navController: NavHostController, backToLogin: () -> Unit) {
    val kinds = listOf(
        com.example.cashbookbd.ui.stockslip.StockSlipKind.OUT to Triple(
            ParityRoutes.PRODUCT_OUT, ParityRoutes.PRODUCT_OUT_REASONS, ParityRoutes.PRODUCT_OUT_REGISTER,
        ),
        com.example.cashbookbd.ui.stockslip.StockSlipKind.IN to Triple(
            ParityRoutes.PRODUCT_IN, ParityRoutes.PRODUCT_IN_REASONS, ParityRoutes.PRODUCT_IN_REGISTER,
        ),
    )
    kinds.forEach { (kind, routes) ->
        composable(routes.first) {
            PermissionGate(module = "branch-transfer", anyOf = listOf(kind.createPermission)) {
                com.example.cashbookbd.ui.stockslip.StockSlipScreen(navController, backToLogin, kind)
            }
        }
        composable(routes.second) {
            PermissionGate(module = "branch-transfer", anyOf = listOf(kind.reasonsPermission)) {
                com.example.cashbookbd.ui.stockslip.StockSlipReasonsScreen(navController, backToLogin, kind)
            }
        }
        composable(routes.third) {
            PermissionGate(module = "branch-transfer", anyOf = listOf(kind.reportPermission)) {
                com.example.cashbookbd.ui.stockslip.StockSlipRegisterScreen(navController, backToLogin, kind)
            }
        }
    }
}
