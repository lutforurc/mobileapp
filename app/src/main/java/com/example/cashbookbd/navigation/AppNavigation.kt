package com.example.cashbookbd.navigation

import com.example.cashbookbd.ui.theme.appColors
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import com.example.cashbookbd.ui.components.AppLoader
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.admin.AdminMenu
import com.example.cashbookbd.customer.CustomerMenu
import com.example.cashbookbd.hrm.HrmCrudForms
import com.example.cashbookbd.hotel.HotelMenu
import com.example.cashbookbd.hrm.HrmMenu
import com.example.cashbookbd.products.ProductsMenu
import com.example.cashbookbd.invoice.InvoiceMenu
import com.example.cashbookbd.report.ReportMenu
import com.example.cashbookbd.transaction.TransactionMenu
import com.example.cashbookbd.vrsettings.VrSettingsMenu
import com.example.cashbookbd.ui.common.PermissionGate
import com.example.cashbookbd.ui.components.ErrorState
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.remote.SessionExpiredSignal
import com.example.cashbookbd.ui.dashboard.DashboardScreen
import com.example.cashbookbd.ui.reseller.ResellerDashboardScreen
import com.example.cashbookbd.ui.login.LoginScreen
import com.example.cashbookbd.ui.register.RegisterScreen
import com.example.cashbookbd.ui.reports.BalanceSheetReportScreen
import com.example.cashbookbd.ui.reports.BankBookScreen
import com.example.cashbookbd.ui.reports.CashBankScreen
import com.example.cashbookbd.ui.reports.CashBookScreen
import com.example.cashbookbd.ui.reports.DueInstallmentsScreen
import com.example.cashbookbd.ui.reports.DueListScreen
import com.example.cashbookbd.ui.reports.GenericReportScreen
import com.example.cashbookbd.ui.reports.LedgerScreen
import com.example.cashbookbd.ui.reports.ProfitLossReportScreen
import com.example.cashbookbd.ui.reports.ReportsHomeScreen
import com.example.cashbookbd.ui.reports.TrialBalanceScreen
import com.example.cashbookbd.ui.account.MyDevicesScreen
import com.example.cashbookbd.ui.admin.AdminFormScreen
import com.example.cashbookbd.ui.admin.AdminHomeScreen
import com.example.cashbookbd.ui.admin.HighlightRulesScreen
import com.example.cashbookbd.ui.branch.AddBranchScreen
import com.example.cashbookbd.ui.customer.AddCustomerScreen
import com.example.cashbookbd.ui.customer.BankOpeningScreen
import com.example.cashbookbd.ui.customer.CustomerHomeScreen
import com.example.cashbookbd.ui.customer.CustomerListScreen
import com.example.cashbookbd.ui.customer.EditCustomerScreen
import com.example.cashbookbd.ui.products.AddBrandScreen
import com.example.cashbookbd.ui.products.AddCategoryScreen
import com.example.cashbookbd.ui.products.AddProductScreen
import com.example.cashbookbd.ui.products.AddUnitScreen
import com.example.cashbookbd.ui.products.EditProductScreen
import com.example.cashbookbd.ui.products.ProductsHomeScreen
import com.example.cashbookbd.ui.subscription.MyPlanScreen
import com.example.cashbookbd.ui.subscription.PricingScreen
import com.example.cashbookbd.ui.subscription.SubscriptionHomeScreen
import com.example.cashbookbd.ui.roles.AddRoleScreen
import com.example.cashbookbd.ui.roles.RolePermissionScreen
import com.example.cashbookbd.ui.user.AddUserScreen
import com.example.cashbookbd.ui.user.EditUserScreen
import com.example.cashbookbd.ui.user.UserListScreen
import com.example.cashbookbd.ui.hrm.EmployeeFormScreen
import com.example.cashbookbd.ui.hrm.HrmCrudFormScreen
import com.example.cashbookbd.ui.hrm.HrmFormScreen
import com.example.cashbookbd.ui.hrm.HrmHomeScreen
import com.example.cashbookbd.ui.invoice.CombinedInvoiceScreen
import com.example.cashbookbd.ui.invoice.InvoiceFormScreen
import com.example.cashbookbd.ui.invoice.InvoiceHomeScreen
import com.example.cashbookbd.ui.transaction.CashVoucherForms
import com.example.cashbookbd.ui.transaction.CashVoucherScreen
import com.example.cashbookbd.ui.transaction.InstallmentsScreen
import com.example.cashbookbd.ui.transaction.TransactionFormScreen
import com.example.cashbookbd.ui.transaction.TransactionHomeScreen
import com.example.cashbookbd.ui.vrsettings.VrSettingsFormScreen
import com.example.cashbookbd.ui.vrsettings.VrSettingsHomeScreen
import com.example.cashbookbd.ui.vrsettings.VoucherHistoryScreen
import com.example.cashbookbd.ui.admin.SoftwareInfoScreen
import com.example.cashbookbd.ui.orders.AddOrderScreen
import com.example.cashbookbd.ui.orders.AveragePriceScreen
import com.example.cashbookbd.ui.orders.OrderWithTransactionScreen
import com.example.cashbookbd.ui.orders.UndeliveryReportScreen
import com.example.cashbookbd.ui.orders.DeliveryHistoryScreen
import com.example.cashbookbd.ui.sms.SmsLogsScreen
import com.example.cashbookbd.ui.sms.SmsTemplateFormScreen
import com.example.cashbookbd.ui.admin.AdminNotificationsScreen
import com.example.cashbookbd.ui.admin.EditCompanyScreen
import com.example.cashbookbd.ui.admin.GroupReportSetupScreen
import com.example.cashbookbd.ui.roles.AddPermissionScreen
import com.example.cashbookbd.ui.subscription.PaymentSubmitScreen
import com.example.cashbookbd.ui.subscription.SubscriptionAdminScreen
import com.example.cashbookbd.ui.customer.AddCoaL3Screen
import com.example.cashbookbd.ui.invoice.LabourInvoiceScreen
import com.example.cashbookbd.inventory.BranchTransferMenu
import com.example.cashbookbd.ui.inventory.BranchTransferHomeScreen
import com.example.cashbookbd.ui.inventory.InventoryMovementScreen
import com.example.cashbookbd.ui.inventory.TransferListScreen
import com.example.cashbookbd.ui.admin.InAppMessageFormScreen
import com.example.cashbookbd.ui.analytics.ComparisonScreen
import com.example.cashbookbd.data.repository.TradeLedgerKind
import com.example.cashbookbd.ui.account.ProfileScreen
import com.example.cashbookbd.ui.account.AccountDeletionScreen
import com.example.cashbookbd.ui.reports.ChallanPrintScreen
import com.example.cashbookbd.ui.reports.TradeLedgerScreen
import com.example.cashbookbd.ui.reports.GroupReportScreen
import com.example.cashbookbd.ui.reports.ConnectedMemberScreen
import com.example.cashbookbd.ui.reports.ExpenseReportScreen
import com.example.cashbookbd.ui.settings.ArrangeMenuScreen
import com.example.cashbookbd.ui.auth.ForgotPasswordScreen
import com.example.cashbookbd.ui.admin.InAppMessagesAdminScreen
import com.example.cashbookbd.ui.admin.InventorySystemsScreen
import com.example.cashbookbd.ui.hotel.HotelAllotmentScreen
import com.example.cashbookbd.ui.hotel.HotelBookingsScreen
import com.example.cashbookbd.ui.hotel.HotelNewBookingScreen
import com.example.cashbookbd.ui.hotel.HotelHomeScreen
import com.example.cashbookbd.ui.hotel.HotelSetupScreen
import com.example.cashbookbd.ui.admin.TutorialVideosScreen
import com.example.cashbookbd.ui.subscription.PlanFormScreen
import com.example.cashbookbd.ui.producttracking.ProductStatementScreen
import com.example.cashbookbd.ui.producttracking.ProductTrackingSettingsScreen
import com.example.cashbookbd.ui.producttracking.ProductTrackingSummaryScreen
import com.example.cashbookbd.ui.requisition.RequisitionFormScreen
import com.example.cashbookbd.ui.requisition.RequisitionHomeScreen
import com.example.cashbookbd.requisition.RequisitionMenu
import com.example.cashbookbd.realestate.RealEstateMenu
import com.example.cashbookbd.ui.realestate.FlatLayoutScreen
import com.example.cashbookbd.ui.realestate.InstallmentCreateScreen
import com.example.cashbookbd.ui.realestate.ProjectCostReportScreen
import com.example.cashbookbd.ui.realestate.ProjectExpenseScreen
import com.example.cashbookbd.ui.realestate.ProjectIncomeReportScreen
import com.example.cashbookbd.ui.realestate.ProjectIncomeScreen
import com.example.cashbookbd.ui.realestate.ProjectLabourScreen
import com.example.cashbookbd.ui.realestate.ProjectPurchaseScreen
import com.example.cashbookbd.ui.realestate.RealEstateCrudFormScreen
import com.example.cashbookbd.ui.realestate.RealEstateHomeScreen
import com.example.cashbookbd.ui.realestate.SalesSummaryScreen
import com.example.cashbookbd.ui.realestate.SoldUnitsScreen
import com.example.cashbookbd.ui.realestate.UnitPaymentScreen
import com.example.cashbookbd.ui.realestate.UnitSaleScreen
import com.example.cashbookbd.ui.products.MasterFormConfig

/** Product Group and Pack Size share MasterFormScreen — only these strings differ. */
private val PRODUCT_GROUP_FORM_CONFIG = MasterFormConfig(
    title = "Product Group",
    storeEndpoint = "product-group/api-store",
    nameField = "group_name",
    ddlEndpoint = "product-group/product-group-ddl",
)
private val PACK_SIZE_FORM_CONFIG = MasterFormConfig(
    title = "Pack Size",
    storeEndpoint = "pack-size/api-store",
    nameField = "pack_size_name",
    ddlEndpoint = "pack-size/pack-size-ddl",
)

object Routes {
    const val LOGIN = "login"
    const val REGISTER = "register"
    /** The customer's own sign-in and dashboard (the web's /customer), apart from the staff app. */
    const val CUSTOMER_LOGIN = "customer-portal/login"
    const val CUSTOMER_PORTAL = "customer-portal/home"

    /** The employee's own sign-in and pages (attendance, payslips, leave), apart from the staff app. */
    const val EMPLOYEE_LOGIN = "employee-portal/login"
    const val EMPLOYEE_PORTAL = "employee-portal/home"
    const val FORGOT_PASSWORD = "forgot-password"
    const val HOME = "home"

    // Reports
    const val REPORTS = "reports/home"
    const val CASHBOOK = "reports/cash_book"
    const val LEDGER = "reports/ledger"

    // The Ledger accepts an optional preselected account (the deep link behind
    // a customer's opening-balance voucher number); plain LEDGER still matches.
    const val LEDGER_PATTERN = "reports/ledger?accountId={accountId}&accountName={accountName}"
    const val LEDGER_ACCOUNT_ID_ARG = "accountId"
    const val LEDGER_ACCOUNT_NAME_ARG = "accountName"

    /** The Ledger opened on [accountId] and searched, like the web's link. */
    fun ledgerFor(accountId: String, accountName: String): String =
        "reports/ledger?accountId=$accountId&accountName=${android.net.Uri.encode(accountName)}"
    const val BANKBOOK = "reports/bank_book"
    const val CASH_BANK = "reports/cash_bank"
    const val TRIAL_BALANCE_L3 = "reports/trial_balance_l3"
    const val TRIAL_BALANCE_L4 = "reports/trial_balance_l4"
    const val PROFIT_LOSS = "reports/profit_loss"
    const val BALANCE_SHEET = "reports/balance_sheet"
    const val DUE_LIST = "reports/due_list"
    const val DUE_INSTALLMENTS = "reports/due_installments"
    /** The same screen opened from the dashboard on today's and the overdue ones. */
    const val TODAY_COLLECTION = "reports/due_installments/today"

    // Generic report flow: reports/view/{key}
    const val REPORT_VIEW = "reports/view/{key}"
    const val REPORT_KEY_ARG = "key"

    fun reportView(key: String): String = "reports/view/$key"

    // Transaction section
    const val TRANSACTIONS = "transactions/home"
    const val TXN_VIEW = "transactions/view/{key}"
    const val TXN_KEY_ARG = "key"

    fun txnView(key: String): String = "transactions/view/$key"

    /** The customer installment schedule (the web's Installments page), not the Due Installments report. */
    const val INSTALLMENTS = "transactions/installments"

    /** Money handed to staff to buy goods with (web `/accounts/purchase-advance`). */
    const val PURCHASE_ADVANCE = "transactions/purchase-advance"

    // Invoice section
    const val INVOICES = "invoices/home"
    const val INVOICE_VIEW = "invoices/view/{key}"
    const val INVOICE_KEY_ARG = "key"

    fun invoiceView(key: String): String = "invoices/view/$key"

    /** Combined Invoice (purchase + sales in one form) — its own screen. */
    const val COMBINED_INVOICE = "invoices/combined"

    /** Labour Invoice (construction labour bill) — its own screen. */
    const val LABOUR_INVOICE = "invoices/labour"

    // Inventory movement forms (Branch Issue / Branch Receive / Material Issue),
    // one screen parameterized by key.
    const val INVENTORY_VIEW = "inventory/view/{key}"
    const val INVENTORY_KEY_ARG = "key"

    fun inventoryView(key: String): String = "inventory/view/$key"

    /** The Branch Transfer parent section (forms + register + reports). */
    const val BRANCH_TRANSFER = "branchtransfer/home"

    /** The Labour Items parent section (category + item master lists). */
    const val LABOUR_ITEMS = "labouritems/home"

    /** The branch transfer register: issued/received challans + comparison. */
    const val TRANSFER_LIST = "inventory/transfers"

    /** Platform CRUD of the inventory systems the branch form picks from. */
    const val INVENTORY_SYSTEMS = "admin/inventory-systems"

    /** Platform CRUD of the trades a branch may say it is in (switch, no delete). */
    const val BUSINESS_TYPES = "admin/business-types"

    /** Platform CRUD of the walkthrough-video links every screen's tutorial button reads. */
    const val TUTORIAL_VIDEOS = "admin/tutorial-videos"

    /** The signed-in user's own page (name + profile photo). */
    const val PROFILE = "account/profile"
    const val ACCOUNT_DELETION = "account/request-deletion"

    // Purchase/Sales Ledger — one native screen keyed by kind.
    const val TRADE_LEDGER_PATTERN = "reports/trade-ledger/{kind}"
    const val TRADE_LEDGER_KIND_ARG = "kind"

    fun tradeLedger(kind: String): String = "reports/trade-ledger/$kind"

    /** The delivery challan, drawn and handed to Android's print service. */
    const val SALES_CHALLAN_PATTERN = "reports/sales-challan/{voucherId}"
    const val SALES_CHALLAN_ID_ARG = "voucherId"

    fun salesChallanPrint(voucherId: Long): String = "reports/sales-challan/$voucherId"

    /** Group Report's Operating/Purchase Cost pivot (native screen). */
    const val GROUP_REPORT = "reports/group-report"

    /** Connected Member's employee/area collection summary (native screen). */
    const val CONNECTED_MEMBER = "reports/connected-member"

    /** Expense Report — Trial Balance Group narrowed to expense heads (native). */
    const val EXPENSE_REPORT = "reports/expense-report"

    /** Voucher Monthly Register — Tally-style counts per month, drilling into vouchers (native). */
    const val VOUCHER_REGISTER = "reports/voucher-register"

    /** Cash & Bank Book — the paper double-column cash book (native). */
    const val CASH_BANK_BOOK = "reports/cash-book-two-column"

    /** The Analytics section's one screen: the two-period item comparison. */
    const val ANALYTICS_COMPARISON = "analytics/comparison"

    // In-app message campaigns: the admin list and its create/edit form.
    const val IN_APP_MESSAGES = "admin/in-app-messages"
    const val IN_APP_MESSAGE_ADD = "admin/in-app-messages/add"
    const val IN_APP_MESSAGE_EDIT_PATTERN = "admin/in-app-messages/edit/{messageId}"
    const val IN_APP_MESSAGE_ID_ARG = "messageId"

    fun inAppMessageEdit(id: Long): String = "admin/in-app-messages/edit/$id"

    // SaaS plan entry/edit (the plans list is the subscriptionAdminPlans AppList).
    const val PLAN_ADD = "subscription/plans/add"
    const val PLAN_EDIT = "subscription/plans/edit"
    const val PLAN_EDIT_PATTERN = "subscription/plans/edit/{planId}"
    const val PLAN_ID_ARG = "planId"

    // Product tracking: the admin settings screen and the two memo reports.
    const val PRODUCT_TRACKING_SETTINGS = "admin/product-tracking"
    const val PRODUCT_TRACKING_SUMMARY = "reports/product-tracking-summary"
    const val PRODUCT_STATEMENT = "reports/product-statement?productId={productId}"
    const val PRODUCT_STATEMENT_ID_ARG = "productId"

    /** [productId] pre-selects the product (the Summary screen's row tap). */
    fun productStatement(productId: Long?): String =
        "reports/product-statement" + (productId?.let { "?productId=$it" } ?: "")

    // Requisition section
    const val REQUISITIONS = "requisition/home"
    const val REQUISITION_CREATE = "requisition/create"

    // Real Estate section (business type 9 branches)
    const val REAL_ESTATE = "realestate/home"
    const val UNIT_SALE = "realestate/unit-sales"
    /** The same screen correcting a sale — reached from the sold-units report. */
    const val UNIT_SALE_PATTERN = "realestate/unit-sales?saleId={saleId}&unitId={unitId}&unitNo={unitNo}"
    const val UNIT_SALE_ID_ARG = "saleId"
    /** SavedStateHandle key the edit screen answers the sold-units report through. */
    const val UNIT_SALE_UPDATED_RESULT = "unit_sale_updated"
    const val SOLD_UNITS = "realestate/sold-units"

    /** Sales Summary — one line per buyer, and what they still owe. */
    const val SALES_SUMMARY = "realestate/sales-summary"

    fun unitSaleEditFor(saleId: String): String = "realestate/unit-sales?saleId=$saleId"
    const val RE_INSTALLMENT_CREATE = "realestate/installment-create"
    const val FLAT_LAYOUT = "realestate/layout"

    /** Check Register payment entry; edit appends the payment id. */
    /** Project Expense — cash payments tagged per project/building. The
     *  untagged report deep-links here with a voucher number to load. */
    const val PROJECT_EXPENSE = "realestate/project-expense"
    const val PROJECT_EXPENSE_PATTERN = "realestate/project-expense?vrNo={vrNo}"
    const val PROJECT_EXPENSE_VR_ARG = "vrNo"

    fun projectExpenseFor(vrNo: String): String =
        "realestate/project-expense?vrNo=${android.net.Uri.encode(vrNo)}"

    /** Project Purchase — the purchase invoice with Building for Warehouse. */
    const val PROJECT_PURCHASE = "realestate/project-purchase"
    /** Project Purchase filled from a purchase order: `…/order/{orderId}`. */
    const val PROJECT_PURCHASE_FROM_ORDER = "realestate/project-purchase/order"
    const val PROJECT_PURCHASE_ORDER_ARG = "orderId"

    /** Project Labour — the purchase form's twin, for work rather than material. */
    const val PROJECT_LABOUR = "realestate/project-labour"

    /** Project Income — the payment form pointed the other way. The untagged
     *  income report deep-links here with a voucher number to load. */
    const val PROJECT_INCOME = "realestate/project-income"
    const val PROJECT_INCOME_PATTERN = "realestate/project-income?vrNo={vrNo}"

    fun projectIncomeFor(vrNo: String): String =
        "realestate/project-income?vrNo=${android.net.Uri.encode(vrNo)}"

    /** Project Cost — summary / building detail / untagged, one screen. */
    const val PROJECT_COST_REPORT = "realestate/project-cost-report"

    /** The all-projects overview — units, costs, income, payment standing. */
    const val PROJECT_SUMMARY = "realestate/project-summary"

    /** Project Income — summary / detail / untagged, one screen. */
    const val PROJECT_INCOME_REPORT = "realestate/project-income-report"

    /** Project Entry → Bank Expense: the Cash Expense form paid out of a bank. */
    const val PROJECT_BANK_EXPENSE = "realestate/project-bank-expense"
    const val BUYER_DUES = "realestate/buyer-dues"
    const val UNIT_HANDOVER = "realestate/unit-handover"
    const val FITTING_TEMPLATES = "realestate/fitting-templates"
    const val UNIT_FITTINGS = "realestate/unit-fittings"

    const val UNIT_PAYMENT_ADD = "realestate/payment/add"
    const val UNIT_PAYMENT_EDIT = "realestate/payment/edit"
    const val UNIT_PAYMENT_ID_ARG = "paymentId"

    // Config-driven Real Estate add/edit forms (areas … charge types).
    const val RE_CRUD_ADD = "realestate/crud/{crudKey}/add"
    const val RE_CRUD_EDIT = "realestate/crud/{crudKey}/edit/{crudId}"
    const val RE_CRUD_KEY_ARG = "crudKey"
    const val RE_CRUD_ID_ARG = "crudId"

    fun reCrudAdd(key: String): String = "realestate/crud/$key/add"

    /** Base for a list's pencil — the list appends "/{id}" itself. */
    fun reCrudEditBase(key: String): String = "realestate/crud/$key/edit"

    // "Old Software" — the read-only archived-ERP screens (Legacy Records).
    const val LEGACY_HOME = "legacy/home"
    const val LEGACY_SEARCH = "legacy/search"
    const val LEGACY_PARTY = "legacy/party"
    const val LEGACY_INVOICE = "legacy/invoice"
    const val LEGACY_ARCHIVE_ARG = "archive"
    const val LEGACY_PARTY_TYPE_ARG = "partyType"
    const val LEGACY_SOURCE_ARG = "source"
    const val LEGACY_ID_ARG = "legacyId"
    const val LEGACY_INVOICE_ID_ARG = "invoiceId"

    fun legacySearch(archive: com.example.cashbookbd.data.repository.LegacyArchive): String =
        "$LEGACY_SEARCH/${archive.endpointPrefix}"

    fun legacyParty(
        archive: com.example.cashbookbd.data.repository.LegacyArchive,
        partyType: String,
        source: String,
        legacyId: String,
    ): String = "$LEGACY_PARTY/${archive.endpointPrefix}/${android.net.Uri.encode(partyType)}/" +
        "${android.net.Uri.encode(source)}/${android.net.Uri.encode(legacyId)}"

    fun legacyInvoice(archive: com.example.cashbookbd.data.repository.LegacyArchive, id: Long): String =
        "$LEGACY_INVOICE/${archive.endpointPrefix}/$id"

    /** Resolves the route's `{archive}` segment back to a [LegacyArchive], defaulting to the newer one. */
    fun legacyArchiveOf(prefix: String?): com.example.cashbookbd.data.repository.LegacyArchive =
        com.example.cashbookbd.data.repository.LegacyArchives.all.firstOrNull { it.endpointPrefix == prefix }
            ?: com.example.cashbookbd.data.repository.LegacyArchives.CURRENT

    // VR Settings section
    const val VR_SETTINGS = "vr-settings/home"

    /** Voucher History (branch + voucher no → change feed) — its own screen. */
    const val VOUCHER_HISTORY = "vr-settings/history"
    const val VR_SETTINGS_VIEW = "vr-settings/view/{key}"
    const val VR_SETTINGS_KEY_ARG = "key"

    fun vrSettingsView(key: String): String = "vr-settings/view/$key"

    // Admin section
    const val ADMIN = "admin/home"
    const val ADMIN_VIEW = "admin/view/{key}"
    const val ADMIN_KEY_ARG = "key"

    fun adminView(key: String): String = "admin/view/$key"

    /** Highlight-rules management (form + list on one screen, like the web). */
    const val HIGHLIGHT_RULES = "admin/highlight-rules"

    /** User List (search + paginated list with per-row edit and temp-password). */
    const val USER_LIST = "admin/user-list"

    /** Role & Permission management (role picker + grouped permission toggles). */
    const val ROLES = "admin/roles"

    /** Add Role form, opened from the Roles screen or the Admin menu. */
    const val ADD_ROLE = "admin/roles/add"
    /** Roles → Dashboard Cards for one role (web /user-management/roles/:id/dashboard-cards). */
    const val ROLE_DASHBOARD_CARDS = "admin/roles/{roleId}/dashboard-cards"
    fun roleDashboardCards(roleId: Long) = "admin/roles/$roleId/dashboard-cards"

    /** Jump Date, opened from the Day Close screen — jumps the transaction date to a chosen day. */
    const val JUMP_DATE = "admin/jumpdate"

    /** Software Information (report-footer name/mobile), a single-record form. */
    const val SOFTWARE_INFO = "admin/software-info"

    /** Create Order form, opened from the Orders list's "Create Order" button. */
    const val ORDER_ADD = "orders/add"

    /** Order-wise transaction statement (order picker → voucher rows + balance). */
    const val ORDER_WITH_TRANSACTION = "orders/with-transaction"

    /** Average landed price of an order (costs + other expenses per unit). */
    const val AVERAGE_PRICE = "orders/avg-price"

    /** Undelivery report: every product line still to come, across all orders. */
    const val ORDER_UNDELIVERY = "orders/undelivery"

    /** Delivery history: one order's deliveries, opened from its own tab or the list. */
    const val ORDER_DELIVERY_HISTORY = "orders/delivery-history"

    /** The two query arguments the Orders list passes when it opens a history. */
    const val ORDER_HISTORY_ID_ARG = "orderId"
    const val ORDER_HISTORY_NO_ARG = "orderNo"

    /** Deep link: `orders/delivery-history/{orderId}/{orderNo}`. */
    const val ORDER_DELIVERY_HISTORY_DEEP = "orders/delivery-history/{$ORDER_HISTORY_ID_ARG}/{$ORDER_HISTORY_NO_ARG}"

    // SMS module: the sent-log list and the template create/edit form.
    const val SMS_LOGS = "admin/sms/logs"
    const val SMS_TEMPLATE_ADD = "admin/sms/templates/add"
    const val SMS_TEMPLATE_EDIT = "admin/sms/templates/edit"
    const val SMS_TEMPLATE_ID_ARG = "templateId"

    /** Platform broadcasts (create + list); server allows company 1 only. */
    const val ADMIN_NOTIFICATIONS = "admin/notifications"

    /** Spatie permission create/rename (software-company admins only). */
    const val ADD_PERMISSION = "admin/permissions/add"

    /** Group Report's Operating/Purchase Cost ledger mapping. */
    const val GROUP_REPORT_SETUP = "admin/group-report-setup"

    /** Arrange Menu — the user's own drawer order (no permission, like the web). */
    const val ARRANGE_MENU = "settings/arrange-menu"

    /** Product Tracking home — the web's group of the settings + two reports. */
    const val PRODUCT_TRACKING = "product-tracking"

    // Hotel — the web's sidebar group. Gated on permission alone, never on a
    // business type: that id is auto-increment and differs per tenant.
    const val HOTEL = "hotel/home"
    const val HOTEL_SETUP = "hotel/setup"
    const val HOTEL_BOOKINGS = "hotel/bookings"

    /** Taking a booking — dates, then what is free, then who is booking. */
    const val HOTEL_NEW_BOOKING = "hotel/bookings/new"

    /** Allotment: the booking reopened on the day the guests arrive. */
    const val HOTEL_ALLOTMENT_PATTERN = "hotel/bookings/{bookingId}/allotment"
    const val HOTEL_BOOKING_ID_ARG = "bookingId"

    fun hotelAllotment(bookingId: Long): String = "hotel/bookings/$bookingId/allotment"

    // Phase 3: the screens opened every day beside the bookings list.
    const val HOTEL_HOUSEKEEPING = "hotel/housekeeping"
    const val HOTEL_CALENDAR = "hotel/calendar"
    const val HOTEL_REPORTS = "hotel/reports"
    const val HOTEL_DASHBOARD = "hotel/dashboard"

    /** Edit Company — base route; the list appends "/{id}" itself. */
    const val COMPANY_EDIT = "company/edit"
    const val COMPANY_ID_ARG = "companyId"

    // Subscription: manual payment submit + the platform admin console.
    const val PAYMENT_SUBMIT = "subscription/payment-submit"
    const val SUBSCRIPTION_ADMIN = "subscription/admin"

    // HRM section
    const val HRM = "hrm/home"
    const val HRM_VIEW = "hrm/view/{key}"
    const val HRM_KEY_ARG = "key"

    fun hrmView(key: String): String = "hrm/view/$key"

    // Create screens, opened from their list's "+ Add" button.
    const val BRANCH_ADD = "branch/add"
    const val USER_ADD = "user/add"

    // Edit screens, opened from their list's row pencil. The id is appended by
    // the list, so the base is stored bare and the pattern adds the argument.
    const val BRANCH_EDIT = "branch/edit"
    const val BRANCH_ID_ARG = "branchId"

    // User edit, opened from the User List row pencil. The hashed id is appended.
    const val USER_EDIT = "user/edit"
    const val USER_ID_ARG = "userId"

    // Employee create/edit (HRM), opened from the Employees list.
    const val EMPLOYEE_ADD = "employee/add"
    const val EMPLOYEE_EDIT = "employee/edit"
    const val EMPLOYEE_ID_ARG = "employeeId"

    // Config-driven HRM add/edit forms (designations, attendance setup).
    const val HRM_CRUD_ADD = "hrm/crud/{crudKey}/add"
    const val HRM_CRUD_EDIT = "hrm/crud/{crudKey}/edit/{crudId}"
    const val HRM_CRUD_KEY_ARG = "crudKey"
    const val HRM_CRUD_ID_ARG = "crudId"

    fun hrmCrudAdd(key: String): String = "hrm/crud/$key/add"

    /** Base for a list's pencil — the list appends "/{id}" itself. */
    fun hrmCrudEditBase(key: String): String = "hrm/crud/$key/edit"

    /** savedStateHandle key carrying a create confirmation back to the list. */
    const val CREATED_MESSAGE = "created_message"

    // Customers section
    const val CUSTOMERS = "customers/home"

    /** The bespoke Customers list (search + inline opening/ledger edit + Add). */
    const val CUSTOMERS_LIST = "customers/list"

    /** Add Customer form, opened from the Customers list's "+ Add" button. */
    const val CUSTOMER_ADD = "customers/add"

    /** Set a customer's opening/ledger, opened from the Customers list row pencil. */
    const val CUSTOMER_EDIT = "customer/edit"
    const val CUSTOMER_ID_ARG = "customerId"

    /** Bank/cash opening balances (the web's Bank Opening page). */
    const val BANK_OPENING = "customers/bank-opening"
    const val AREA_INFORMATION = "customers/area-information"
    const val AREA_MEMBERS = "reports/area-members"
    const val TRANSACTION_DUE_COLLECTION = "transaction/due-collection"

    /** Add CoA L3 form, opened from the CoA L3 list's "New COA L3" button. */
    const val COA_L3_ADD = "coa/l3/add"

    /** Edit CoA L3 — base route; the list appends "/{id}" itself. */
    const val COA_L3_EDIT = "coa/l3/edit"
    const val COA_L3_ID_ARG = "coaId"

    // Products section (master lists: Brand / Category / Product / Unit)
    const val PRODUCTS = "products/home"

    /** Add Brand form, opened from the Brand List's "New Brand" button. */
    const val BRAND_ADD = "products/brand/add"

    /** Add Category form, opened from the Category List's "New Category" button. */
    const val CATEGORY_ADD = "products/category/add"

    /** Add Unit form, opened from the Product Unit list's "New Unit" button. */
    const val UNIT_ADD = "products/unit/add"

    /** Add Product form, opened from the Product List's "New Product" button. */
    const val PRODUCT_ADD = "products/product/add"

    /** Edit Product form, opened from the Product List's row pencil. */
    const val PRODUCT_EDIT = "products/product/edit"
    const val PRODUCT_ID_ARG = "productId"

    /** Product Group add/edit — the branch's "Need Product Group?" master list. */
    const val PRODUCT_GROUP_ADD = "products/group/add"
    const val PRODUCT_GROUP_EDIT = "products/group/edit"

    /** Pack Size add/edit — the branch's "Need Package?" master list. */
    const val PACK_SIZE_ADD = "products/packsize/add"
    const val PACK_SIZE_EDIT = "products/packsize/edit"
    const val MASTER_ID_ARG = "id"

    // Account section (the top-bar avatar menu)
    const val MY_DEVICES = "account/my-devices"

    /** The personal todo board — no permission, like Profile (web db94f9f). */
    const val MY_TASKS = "account/my-tasks"

    // Reseller self-service dashboard (top-level; gated by reseller.dashboard.view)
    const val RESELLER_DASHBOARD = "reseller/dashboard"
    // Business Insights (web /insights): graphs only, under Dashboard.
    const val BUSINESS_INSIGHTS = "insights"

    // Subscription section
    const val SUBSCRIPTION = "subscription/home"
    const val SUBSCRIPTION_MY_PLAN = "subscription/my-plan"
    const val SUBSCRIPTION_PRICING = "subscription/pricing"

    // Shared read-only list screens (used by VR Settings and Admin).
    const val APP_LIST_VIEW = "list/view/{key}"
    const val APP_LIST_KEY_ARG = "key"

    fun appListView(key: String): String = "list/view/$key"
}

@Composable
fun AppNavigation(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    // Popups shared by every screen (the voucher popup) open routes through this.
    androidx.compose.runtime.DisposableEffect(navController) {
        com.example.cashbookbd.core.AppNavigator.navigate = { route -> navController.navigate(route) }
        onDispose { com.example.cashbookbd.core.AppNavigator.navigate = null }
    }
    val context = LocalContext.current
    val authRepository = remember { ServiceLocator.provideAuthRepository(context) }
    val sessionRepository = remember { ServiceLocator.provideSessionRepository(context) }

    // Skip the login screen if a token is already stored.
    var loggedIn by remember { mutableStateOf(authRepository.isLoggedIn()) }
    // Read once: the graph must not be rebuilt under a customer who signs in later.
    val customerAtStart = remember { ServiceLocator.provideCustomerPortalRepository(context).isLoggedIn() }
    val employeeAtStart = remember { ServiceLocator.provideEmployeePortalRepository(context).isLoggedIn() }
    val startDestination = when {
        loggedIn -> Routes.HOME
        customerAtStart -> Routes.CUSTOMER_PORTAL
        employeeAtStart -> Routes.EMPLOYEE_PORTAL
        else -> Routes.LOGIN
    }

    // Cold start with a stored token: permissions must be in memory before the
    // authenticated UI shows, so menus/screens gate correctly.
    //
    // Cached-first: MainActivity has already restored the last session's
    // settings (SessionRepository.restoreCached) when this token has a cached
    // copy, so the app opens at once and get-settings refreshes behind it.
    // Only a start with NO cached copy (first run, after logout) still waits
    // here. Either way the fresh answer is enforced when it lands:
    //  - 401                    -> logout + LOGIN, as always;
    //  - the server never answered (offline/timeout) -> stay in the app on the
    //    cached copy if there is one, else Retry as before;
    //  - any other failure (403, 5xx, a refusal) -> the Retry screen, exactly
    //    as before, even over a cached session (whose cache is dropped).
    val sessionManager = remember { ServiceLocator.provideSessionManager(context) }
    val refreshAtStart = remember { loggedIn }
    var booting by remember {
        mutableStateOf(loggedIn && sessionManager.state.value.settings == null)
    }
    var bootError by remember { mutableStateOf<String?>(null) }
    var bootAttempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(bootAttempt) {
        if (!refreshAtStart) return@LaunchedEffect
        val result = sessionRepository.refresh()
        // The user signed out while it was in flight: nothing left to enforce.
        if (!authRepository.isLoggedIn()) {
            booting = false
            return@LaunchedEffect
        }
        when {
            result is Resource.Error && result.isUnauthorized -> {
                val appShowing = !booting
                authRepository.logout()
                if (appShowing) {
                    // Already inside on the cached copy: leave the way any
                    // mid-session 401 does (see SessionExpiredSignal below).
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                } else {
                    loggedIn = false
                    booting = false
                }
            }
            // No answer at all, and a cached session is on screen: keep it.
            // The screens report their own network errors.
            result is Resource.Error && result.isAmbiguous && !booting -> Unit
            result is Resource.Error -> {
                bootError = result.message
                booting = true
            }
            else -> booting = false
        }
    }

    if (booting) {
        // The sign-in page without its card, so a cold start opens in the
        // login page's own blue rather than on white (owner, 2026-12-04).
        com.example.cashbookbd.ui.login.LoginBackdrop(modifier) {
            val error = bootError
            if (error == null) {
                AppLoader(color = MaterialTheme.appColors.onHeroZone)
            } else {
                ErrorState(text = error, onRetry = { bootError = null; bootAttempt++ })
                // A way out when the server keeps refusing (moved, shut down):
                // back to the login page, where Change server lives.
                com.example.cashbookbd.ui.components.LinkButton(
                    text = androidx.compose.ui.res.stringResource(com.example.cashbookbd.R.string.login_sign_out),
                    onClick = {
                        authRepository.logout()
                        loggedIn = false
                        booting = false
                    },
                    color = MaterialTheme.appColors.onHeroZone,
                )
            }
        }
        return
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
    ) {
        // Enter the app, clearing auth screens from the back stack so Back can't
        // return to them. Shared by login and a successful registration.
        val enterApp: () -> Unit = {
            navController.navigate(Routes.HOME) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }

        composable(Routes.LOGIN) {
            LoginScreen(
                onLoginSuccess = enterApp,
                onRegisterClick = {
                    navController.navigate(Routes.REGISTER) { launchSingleTop = true }
                },
                onForgotPasswordClick = {
                    navController.navigate(Routes.FORGOT_PASSWORD) { launchSingleTop = true }
                },
                onCustomerLoginClick = {
                    navController.navigate(Routes.CUSTOMER_LOGIN) { launchSingleTop = true }
                },
                onEmployeeLoginClick = {
                    navController.navigate(Routes.EMPLOYEE_LOGIN) { launchSingleTop = true }
                },
            )
        }

        composable(Routes.EMPLOYEE_LOGIN) {
            com.example.cashbookbd.ui.employeeportal.EmployeeLoginScreen(
                onSignedIn = {
                    navController.navigate(Routes.EMPLOYEE_PORTAL) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onStaffLogin = { navController.popBackStack() },
            )
        }

        composable(Routes.EMPLOYEE_PORTAL) {
            com.example.cashbookbd.ui.employeeportal.EmployeePortalScreen(
                onSignedOut = {
                    navController.navigate(Routes.LOGIN) { popUpTo(0) { inclusive = true } }
                    navController.navigate(Routes.EMPLOYEE_LOGIN)
                },
            )
        }

        composable(Routes.CUSTOMER_LOGIN) {
            com.example.cashbookbd.ui.customerportal.CustomerLoginScreen(
                onSignedIn = {
                    navController.navigate(Routes.CUSTOMER_PORTAL) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onStaffLogin = { navController.popBackStack() },
            )
        }

        composable(Routes.CUSTOMER_PORTAL) {
            com.example.cashbookbd.ui.customerportal.CustomerPortalScreen(
                onSignedOut = {
                    // The staff page underneath, so Back and "Staff login" both have somewhere to go.
                    navController.navigate(Routes.LOGIN) { popUpTo(0) { inclusive = true } }
                    navController.navigate(Routes.CUSTOMER_LOGIN)
                },
            )
        }

        composable(Routes.REGISTER) {
            RegisterScreen(
                onRegistered = enterApp,
                onBackToLogin = { navController.popBackStack() },
            )
        }

        composable(Routes.FORGOT_PASSWORD) {
            ForgotPasswordScreen(
                onBackToLogin = { navController.popBackStack() },
            )
        }

        val backToLogin: () -> Unit = {
            authRepository.logout()
            navController.navigate(Routes.LOGIN) {
                // Drop the whole authenticated stack so Back can't return to it.
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }

        // The forms and reports of the 2026-10 web parity pass.
        parityGraph(navController = navController, backToLogin = backToLogin)
        parityBuildGraph(navController = navController, backToLogin = backToLogin)
        importGraph(navController = navController, backToLogin = backToLogin)
        quotationGraph(navController = navController, backToLogin = backToLogin)
        lpgGraph(navController = navController, backToLogin = backToLogin)
        halkhataGraph(navController = navController, backToLogin = backToLogin)
        zakatGraph(navController = navController, backToLogin = backToLogin)

        composable(Routes.HOME) {
            DashboardScreen(
                navController = navController,
                onLogout = backToLogin,
                // Token expired / rejected (401): clear it and force re-login.
                onSessionExpired = backToLogin,
            )
        }

        composable(Routes.REPORTS) {
            PermissionGate(anyOf = ReportMenu.PARENT_PERMISSIONS) {
                ReportsHomeScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(
            route = Routes.REPORT_VIEW,
            arguments = listOf(navArgument(Routes.REPORT_KEY_ARG) { type = NavType.StringType }),
        ) { backStackEntry ->
            val key = backStackEntry.arguments?.getString(Routes.REPORT_KEY_ARG).orEmpty()
            val report = ReportMenu.byKey(key)
            PermissionGate(modules = listOfNotNull(ReportMenu.MODULE_OF[key]), anyOf = report?.anyOf ?: emptyList()) {
                // Three HRM reports do more than show rows (Update / Payment, Clear, lock / voucher), as on the web.
                when (key) {
                    "hrmBonusReports" -> {
                        com.example.cashbookbd.ui.hrm.payroll.BonusReportsScreen(navController = navController, onLogout = backToLogin)
                        return@PermissionGate
                    }
                    "hrmWageSheet" -> {
                        com.example.cashbookbd.ui.hrm.payroll.WageSheetScreen(navController = navController, onLogout = backToLogin)
                        return@PermissionGate
                    }
                    "hrmSalaryMismatch" -> {
                        com.example.cashbookbd.ui.hrm.payroll.SalaryMismatchScreen(navController = navController, onLogout = backToLogin)
                        return@PermissionGate
                    }
                }
                GenericReportScreen(
                    reportKey = key,
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.TRANSACTIONS) {
            PermissionGate(anyOf = TransactionMenu.all.flatMap { it.anyOf }) {
                TransactionHomeScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(
            route = Routes.TXN_VIEW,
            arguments = listOf(navArgument(Routes.TXN_KEY_ARG) { type = NavType.StringType }),
        ) { backStackEntry ->
            val key = backStackEntry.arguments?.getString(Routes.TXN_KEY_ARG).orEmpty()
            val item = TransactionMenu.byKey(key)
            // Cash Received/Payment have business-type variants (Head Office /
            // Trading / General), so they get their own multi-line screen.
            val cashVoucher = CashVoucherForms.byKey(key)
            // A real-estate branch pays out through the project form instead:
            // the same cash voucher, with the project dimension the ordinary
            // screen cannot record (web CashPaymentIndex, business type 9).
            val sessionManager = remember { ServiceLocator.provideSessionManager(context) }
            val sessionState by sessionManager.state.collectAsStateWithLifecycle()
            val realEstatePayment = cashVoucher?.key == CashVoucherForms.payment.key &&
                RealEstateMenu.visibleForBranch(sessionState.settings?.businessTypeId)
            // A report's Edit on a real-estate payment lands on the project form.
            val realEstateEditVrNo = remember(realEstatePayment) {
                if (realEstatePayment) VoucherEdit.take(VoucherEditTarget.CASH_PAYMENT) else null
            }
            PermissionGate(modules = listOfNotNull(item?.module), anyOf = item?.anyOf ?: emptyList()) {
                if (realEstatePayment) {
                    ProjectExpenseScreen(
                        navController = navController,
                        onLogout = backToLogin,
                        title = CashVoucherForms.payment.title,
                        drawerRoute = Routes.TRANSACTIONS,
                        initialVrNo = realEstateEditVrNo,
                    )
                } else if (cashVoucher != null) {
                    CashVoucherScreen(
                        spec = cashVoucher,
                        navController = navController,
                        onLogout = backToLogin,
                    )
                } else {
                    TransactionFormScreen(
                        txnKey = key,
                        navController = navController,
                        onLogout = backToLogin,
                    )
                }
            }
        }

        composable(Routes.TRANSACTION_DUE_COLLECTION) {
            PermissionGate(anyOf = listOf("due.collection")) {
                com.example.cashbookbd.ui.customer.DueCollectionScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.INSTALLMENTS) {
            // The web's Transaction → Installments page (customer schedule +
            // receive), gated like its menu entry.
            PermissionGate(anyOf = TransactionMenu.byKey("installments")?.anyOf ?: emptyList()) {
                InstallmentsScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.PURCHASE_ADVANCE) {
            PermissionGate(anyOf = listOf("purchase.advance.view")) {
                com.example.cashbookbd.ui.purchaseadvance.PurchaseAdvanceScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.INVOICES) {
            PermissionGate(module = "invoice", anyOf = InvoiceMenu.all.flatMap { it.anyOf }) {
                InvoiceHomeScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.COMBINED_INVOICE) {
            // The web route guard: trading.combined.create.
            PermissionGate(module = "invoice", anyOf = listOf("trading.combined.create")) {
                CombinedInvoiceScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(
            route = Routes.INVOICE_VIEW,
            arguments = listOf(navArgument(Routes.INVOICE_KEY_ARG) { type = NavType.StringType }),
        ) { backStackEntry ->
            val key = backStackEntry.arguments?.getString(Routes.INVOICE_KEY_ARG).orEmpty()
            val item = InvoiceMenu.byKey(key)
            PermissionGate(module = "invoice", modules = listOfNotNull(item?.module), anyOf = item?.anyOf ?: emptyList()) {
                InvoiceFormScreen(
                    invoiceKey = key,
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.LABOUR_INVOICE) {
            PermissionGate(modules = listOf("invoice", "labour_items"), anyOf = InvoiceMenu.byKey(InvoiceMenu.LABOUR_INVOICE_KEY)?.anyOf ?: emptyList()) {
                LabourInvoiceScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(
            route = Routes.INVENTORY_VIEW,
            arguments = listOf(navArgument(Routes.INVENTORY_KEY_ARG) { type = NavType.StringType }),
        ) { backStackEntry ->
            val key = backStackEntry.arguments?.getString(Routes.INVENTORY_KEY_ARG).orEmpty()
            // The inventory forms live in the Branch Transfer menu; gate like
            // their entries.
            PermissionGate(module = "branch-transfer", anyOf = BranchTransferMenu.byKey(key)?.anyOf ?: emptyList()) {
                InventoryMovementScreen(
                    formKey = key,
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(
            route = Routes.TRADE_LEDGER_PATTERN,
            arguments = listOf(navArgument(Routes.TRADE_LEDGER_KIND_ARG) { type = NavType.StringType }),
        ) { backStackEntry ->
            val kind = when (backStackEntry.arguments?.getString(Routes.TRADE_LEDGER_KIND_ARG)) {
                "sales" -> TradeLedgerKind.SALES
                "purchase-return" -> TradeLedgerKind.PURCHASE_RETURN
                "sales-return" -> TradeLedgerKind.SALES_RETURN
                else -> TradeLedgerKind.PURCHASE
            }
            // The returns answer to their ledger's own permission, as on the web.
            val gate = if (kind == TradeLedgerKind.SALES || kind == TradeLedgerKind.SALES_RETURN) {
                "sales.ledger"
            } else {
                "purchase.ledger"
            }
            PermissionGate(anyOf = listOf(gate)) {
                TradeLedgerScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    kind = kind,
                )
            }
        }

        composable(
            route = Routes.SALES_CHALLAN_PATTERN,
            arguments = listOf(navArgument(Routes.SALES_CHALLAN_ID_ARG) { type = NavType.LongType }),
        ) { backStackEntry ->
            val voucherId = backStackEntry.arguments?.getLong(Routes.SALES_CHALLAN_ID_ARG) ?: 0L
            // The same gate as the ledger's challan icon (the web's canPrintChallan).
            PermissionGate(anyOf = listOf("ledger.details")) {
                ChallanPrintScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    voucherId = voucherId,
                )
            }
        }

        composable(Routes.GROUP_REPORT) {
            PermissionGate(anyOf = listOf("group.report")) {
                GroupReportScreen(navController = navController, onLogout = backToLogin)
            }
        }

        composable(Routes.CONNECTED_MEMBER) {
            PermissionGate(anyOf = listOf("connected.member.view")) {
                ConnectedMemberScreen(navController = navController, onLogout = backToLogin)
            }
        }

        composable(Routes.EXPENSE_REPORT) {
            PermissionGate(anyOf = listOf("expense.report")) {
                ExpenseReportScreen(navController = navController, onLogout = backToLogin)
            }
        }

        composable(Routes.VOUCHER_REGISTER) {
            PermissionGate(anyOf = listOf("voucher.register")) {
                com.example.cashbookbd.ui.reports.VoucherRegisterScreen(navController = navController, onLogout = backToLogin)
            }
        }

        composable(Routes.CASH_BANK_BOOK) {
            PermissionGate(anyOf = listOf("bankbook.view")) {
                com.example.cashbookbd.ui.reports.CashBankBookScreen(navController = navController, onLogout = backToLogin)
            }
        }

        composable(Routes.PROFILE) {
            ProfileScreen(navController = navController, onLogout = backToLogin)
        }

        // account.deletion.request since 22 Dec 2026 (web c93c6572); the server refuses without it.
        composable(Routes.ACCOUNT_DELETION) {
            PermissionGate(anyOf = listOf("account.deletion.request")) {
                AccountDeletionScreen(navController = navController, onLogout = backToLogin)
            }
        }

        composable(Routes.ANALYTICS_COMPARISON) {
            PermissionGate(anyOf = listOf("analytics.comparison")) {
                ComparisonScreen(navController = navController, onLogout = backToLogin)
            }
        }

        composable(Routes.IN_APP_MESSAGES) {
            PermissionGate(anyOf = listOf("admin.in.app.messages.view")) {
                InAppMessagesAdminScreen(navController = navController, onLogout = backToLogin)
            }
        }

        composable(Routes.IN_APP_MESSAGE_ADD) {
            PermissionGate(anyOf = listOf("admin.in.app.messages.view")) {
                InAppMessageFormScreen(navController = navController, onLogout = backToLogin)
            }
        }

        composable(
            route = Routes.IN_APP_MESSAGE_EDIT_PATTERN,
            arguments = listOf(navArgument(Routes.IN_APP_MESSAGE_ID_ARG) { type = NavType.StringType }),
        ) { backStackEntry ->
            PermissionGate(anyOf = listOf("admin.in.app.messages.view")) {
                InAppMessageFormScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    messageId = backStackEntry.arguments
                        ?.getString(Routes.IN_APP_MESSAGE_ID_ARG)?.toLongOrNull(),
                )
            }
        }

        composable(Routes.PLAN_ADD) {
            PermissionGate(anyOf = listOf("subscription.plans")) {
                PlanFormScreen(navController = navController, onLogout = backToLogin)
            }
        }

        composable(
            route = Routes.PLAN_EDIT_PATTERN,
            arguments = listOf(navArgument(Routes.PLAN_ID_ARG) { type = NavType.StringType }),
        ) { backStackEntry ->
            PermissionGate(anyOf = listOf("subscription.plans")) {
                PlanFormScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    planId = backStackEntry.arguments?.getString(Routes.PLAN_ID_ARG)?.toLongOrNull(),
                )
            }
        }

        composable(Routes.INVENTORY_SYSTEMS) {
            PermissionGate(anyOf = listOf("inventory.systems.view")) {
                InventorySystemsScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.BUSINESS_TYPES) {
            // Its own key, business.create (web App.tsx); the server adds platform.admin.
            PermissionGate(anyOf = listOf("business.create")) {
                com.example.cashbookbd.ui.admin.BusinessTypesScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.TUTORIAL_VIDEOS) {
            // Its own key, tutorial.videos.manage (web App.tsx); the server additionally
            // restricts every tutorial-videos route to the platform admin.
            PermissionGate(anyOf = listOf("tutorial.videos.manage")) {
                TutorialVideosScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.PRODUCT_TRACKING_SETTINGS) {
            PermissionGate(module = "product_tracking", anyOf = listOf("product.tracking.settings.view")) {
                ProductTrackingSettingsScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.PRODUCT_TRACKING_SUMMARY) {
            PermissionGate(module = "product_tracking", anyOf = listOf("product.tracking.summary.view")) {
                ProductTrackingSummaryScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(
            route = Routes.PRODUCT_STATEMENT,
            arguments = listOf(
                navArgument(Routes.PRODUCT_STATEMENT_ID_ARG) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            ),
        ) { backStackEntry ->
            PermissionGate(module = "product_tracking", anyOf = listOf("product.tracking.report.view")) {
                ProductStatementScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    initialProductId = backStackEntry.arguments
                        ?.getString(Routes.PRODUCT_STATEMENT_ID_ARG)?.toLongOrNull(),
                )
            }
        }

        composable(Routes.LABOUR_ITEMS) {
            PermissionGate(module = "labour_items", anyOf = com.example.cashbookbd.labour.LabourMenu.all.flatMap { it.anyOf }) {
                com.example.cashbookbd.ui.labour.LabourHomeScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.BRANCH_TRANSFER) {
            PermissionGate(module = "branch-transfer", anyOf = BranchTransferMenu.all.flatMap { it.anyOf }) {
                BranchTransferHomeScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.TRANSFER_LIST) {
            PermissionGate(module = "branch-transfer",
                anyOf = BranchTransferMenu.byKey(BranchTransferMenu.TRANSFER_LIST_KEY)?.anyOf
                    ?: emptyList(),
            ) {
                TransferListScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.REQUISITIONS) {
            PermissionGate(module = "requisition", anyOf = RequisitionMenu.all.flatMap { it.anyOf }) {
                RequisitionHomeScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.REQUISITION_CREATE) {
            PermissionGate(module = "requisition", anyOf = listOf("requisition.create")) {
                RequisitionFormScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.REAL_ESTATE) {
            PermissionGate(anyOf = RealEstateMenu.all.flatMap { it.anyOf }) {
                RealEstateHomeScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(
            route = Routes.UNIT_SALE_PATTERN,
            arguments = listOf(
                navArgument(Routes.UNIT_SALE_ID_ARG) {
                    type = NavType.StringType
                    defaultValue = ""
                },
                // The layout popup opens a sale on its unit.
                navArgument("unitId") { type = NavType.StringType; defaultValue = "" },
                navArgument("unitNo") { type = NavType.StringType; defaultValue = "" },
            ),
        ) { entry ->
            PermissionGate(anyOf = RealEstateMenu.permissionsFor(RealEstateMenu.UNIT_SALES_KEY)) {
                UnitSaleScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    editSaleId = entry.arguments?.getString(Routes.UNIT_SALE_ID_ARG)
                        ?.toLongOrNull(),
                    unitId = entry.arguments?.getString("unitId")?.toIntOrNull(),
                    unitNo = entry.arguments?.getString("unitNo")?.takeIf { it.isNotBlank() },
                )
            }
        }

        composable(Routes.SOLD_UNITS) {
            PermissionGate(anyOf = RealEstateMenu.permissionsFor(RealEstateMenu.SOLD_UNITS_KEY)) {
                SoldUnitsScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.SALES_SUMMARY) {
            PermissionGate(anyOf = RealEstateMenu.permissionsFor(RealEstateMenu.SALES_SUMMARY_KEY)) {
                SalesSummaryScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.RE_INSTALLMENT_CREATE) {
            PermissionGate(anyOf = RealEstateMenu.permissionsFor(RealEstateMenu.INSTALLMENT_CREATE_KEY)) {
                InstallmentCreateScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.FLAT_LAYOUT) {
            PermissionGate(anyOf = RealEstateMenu.permissionsFor(RealEstateMenu.FLAT_LAYOUT_KEY)) {
                FlatLayoutScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(
            route = Routes.PROJECT_EXPENSE_PATTERN,
            arguments = listOf(
                navArgument(Routes.PROJECT_EXPENSE_VR_ARG) {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { entry ->
            PermissionGate(anyOf = RealEstateMenu.permissionsFor(RealEstateMenu.PROJECT_EXPENSE_KEY)) {
                ProjectExpenseScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    initialVrNo = entry.arguments?.getString(Routes.PROJECT_EXPENSE_VR_ARG)
                        ?.takeIf { it.isNotBlank() },
                )
            }
        }

        composable(Routes.PROJECT_BANK_EXPENSE) {
            PermissionGate(anyOf = RealEstateMenu.permissionsFor(RealEstateMenu.BANK_EXPENSE_KEY)) {
                ProjectExpenseScreen(navController = navController, onLogout = backToLogin, title = "Bank Expense", bank = true)
            }
        }
        composable(Routes.BUYER_DUES) {
            PermissionGate(anyOf = RealEstateMenu.permissionsFor(RealEstateMenu.BUYER_DUES_KEY)) {
                com.example.cashbookbd.ui.realestate.BuyerDuesScreen(navController = navController, onLogout = backToLogin)
            }
        }
        composable(Routes.UNIT_HANDOVER) {
            PermissionGate(anyOf = RealEstateMenu.permissionsFor(RealEstateMenu.UNIT_HANDOVER_KEY)) {
                com.example.cashbookbd.ui.realestate.UnitHandoverScreen(navController = navController, onLogout = backToLogin)
            }
        }
        composable(Routes.FITTING_TEMPLATES) {
            PermissionGate(anyOf = RealEstateMenu.permissionsFor(RealEstateMenu.FITTING_TEMPLATES_KEY)) {
                com.example.cashbookbd.ui.realestate.FittingTemplatesScreen(navController = navController, onLogout = backToLogin)
            }
        }
        composable(Routes.UNIT_FITTINGS) {
            PermissionGate(anyOf = RealEstateMenu.permissionsFor(RealEstateMenu.UNIT_FITTINGS_KEY)) {
                com.example.cashbookbd.ui.realestate.UnitFittingsScreen(navController = navController, onLogout = backToLogin)
            }
        }

        composable(Routes.PROJECT_PURCHASE) {
            PermissionGate(anyOf = RealEstateMenu.permissionsFor(RealEstateMenu.PROJECT_PURCHASE_KEY)) {
                ProjectPurchaseScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        // Opened from the Orders list's bag icon; both permissions, as the API asks.
        composable(
            route = "${Routes.PROJECT_PURCHASE_FROM_ORDER}/{${Routes.PROJECT_PURCHASE_ORDER_ARG}}",
            arguments = listOf(navArgument(Routes.PROJECT_PURCHASE_ORDER_ARG) { type = NavType.StringType }),
        ) { entry ->
            PermissionGate(allOf = listOf("order.project.purchase.create", "real.estate.project.purchase.view")) {
                ProjectPurchaseScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    orderId = entry.arguments?.getString(Routes.PROJECT_PURCHASE_ORDER_ARG),
                )
            }
        }

        composable(Routes.PROJECT_LABOUR) {
            PermissionGate(anyOf = RealEstateMenu.permissionsFor(RealEstateMenu.PROJECT_LABOUR_KEY)) {
                ProjectLabourScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(
            route = Routes.PROJECT_INCOME_PATTERN,
            arguments = listOf(
                navArgument(Routes.PROJECT_EXPENSE_VR_ARG) {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { entry ->
            PermissionGate(anyOf = RealEstateMenu.permissionsFor(RealEstateMenu.PROJECT_INCOME_KEY)) {
                ProjectIncomeScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    initialVrNo = entry.arguments?.getString(Routes.PROJECT_EXPENSE_VR_ARG)
                        ?.takeIf { it.isNotBlank() },
                )
            }
        }

        composable(Routes.PROJECT_INCOME_REPORT) {
            PermissionGate(anyOf = RealEstateMenu.permissionsFor(RealEstateMenu.PROJECT_INCOME_REPORT_KEY)) {
                ProjectIncomeReportScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.PROJECT_COST_REPORT) {
            PermissionGate(anyOf = RealEstateMenu.permissionsFor(RealEstateMenu.PROJECT_COST_REPORT_KEY)) {
                ProjectCostReportScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.PROJECT_SUMMARY) {
            PermissionGate(anyOf = RealEstateMenu.permissionsFor(RealEstateMenu.PROJECT_SUMMARY_KEY)) {
                com.example.cashbookbd.ui.realestate.ProjectSummaryScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(
            route = Routes.UNIT_PAYMENT_ADD + "?saleId={saleId}",
            arguments = listOf(navArgument("saleId") { type = NavType.StringType; defaultValue = "" }),
        ) { entry ->
            PermissionGate(anyOf = listOf("check.register.view")) {
                UnitPaymentScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    // The layout popup opens a payment on its sale.
                    saleId = entry.arguments?.getString("saleId")?.toLongOrNull(),
                )
            }
        }

        composable("${Routes.UNIT_PAYMENT_EDIT}/{${Routes.UNIT_PAYMENT_ID_ARG}}") { entry ->
            PermissionGate(anyOf = listOf("check.register.view")) {
                UnitPaymentScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    paymentId = entry.arguments?.getString(Routes.UNIT_PAYMENT_ID_ARG),
                )
            }
        }

        composable(
            route = Routes.RE_CRUD_ADD,
            arguments = listOf(navArgument(Routes.RE_CRUD_KEY_ARG) { type = NavType.StringType }),
        ) { entry ->
            // Each form on its own list's key (web App.tsx), not the retired real.estate.view.
            PermissionGate(anyOf = RealEstateMenu.permissionsFor(entry.arguments?.getString(Routes.RE_CRUD_KEY_ARG).orEmpty())) {
                RealEstateCrudFormScreen(
                    crudKey = entry.arguments?.getString(Routes.RE_CRUD_KEY_ARG).orEmpty(),
                    crudId = null,
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(
            route = Routes.RE_CRUD_EDIT,
            arguments = listOf(
                navArgument(Routes.RE_CRUD_KEY_ARG) { type = NavType.StringType },
                navArgument(Routes.RE_CRUD_ID_ARG) { type = NavType.StringType },
            ),
        ) { entry ->
            // Each form on its own list's key (web App.tsx), not the retired real.estate.view.
            PermissionGate(anyOf = RealEstateMenu.permissionsFor(entry.arguments?.getString(Routes.RE_CRUD_KEY_ARG).orEmpty())) {
                RealEstateCrudFormScreen(
                    crudKey = entry.arguments?.getString(Routes.RE_CRUD_KEY_ARG).orEmpty(),
                    crudId = entry.arguments?.getString(Routes.RE_CRUD_ID_ARG),
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.VOUCHER_HISTORY) {
            PermissionGate(anyOf = listOf("voucher.history")) {
                VoucherHistoryScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.ORDER_ADD) {
            PermissionGate(anyOf = listOf("order.view")) {
                AddOrderScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.ORDER_WITH_TRANSACTION) {
            PermissionGate(anyOf = listOf("order.view")) {
                OrderWithTransactionScreen(navController = navController, onLogout = backToLogin)
            }
        }

        composable(Routes.AVERAGE_PRICE) {
            PermissionGate(anyOf = listOf("order.avg.price")) {
                AveragePriceScreen(navController = navController, onLogout = backToLogin)
            }
        }

        composable(Routes.ORDER_UNDELIVERY) {
            PermissionGate(anyOf = listOf("order.view")) {
                UndeliveryReportScreen(navController = navController, onLogout = backToLogin)
            }
        }

        composable(Routes.ORDER_DELIVERY_HISTORY) {
            PermissionGate(anyOf = listOf("order.transaction.view")) {
                DeliveryHistoryScreen(navController = navController, onLogout = backToLogin)
            }
        }

        // Opened from the Orders list's Order No.: the id is in the path, so the
        // history loads without the reader picking the order again.
        composable(
            route = Routes.ORDER_DELIVERY_HISTORY_DEEP,
            arguments = listOf(
                navArgument(Routes.ORDER_HISTORY_ID_ARG) { type = NavType.StringType },
                navArgument(Routes.ORDER_HISTORY_NO_ARG) { type = NavType.StringType },
            ),
        ) { entry ->
            PermissionGate(anyOf = listOf("order.transaction.view")) {
                DeliveryHistoryScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    initialOrderId = entry.arguments?.getString(Routes.ORDER_HISTORY_ID_ARG),
                    initialOrderLabel = entry.arguments?.getString(Routes.ORDER_HISTORY_NO_ARG),
                )
            }
        }

        composable(Routes.SMS_LOGS) {
            PermissionGate(anyOf = listOf("sms.logs")) {
                SmsLogsScreen(navController = navController, onLogout = backToLogin)
            }
        }

        // Writing a template answers to its own permission (api 04be826b): the
        // list's New/pencil are gated the same way, and the server 403s
        // store/update without it. sms.templates alone still reads the list.
        composable(Routes.SMS_TEMPLATE_ADD) {
            PermissionGate(anyOf = listOf("sms.template.edit")) {
                SmsTemplateFormScreen(navController = navController, onLogout = backToLogin)
            }
        }

        composable("${Routes.SMS_TEMPLATE_EDIT}/{${Routes.SMS_TEMPLATE_ID_ARG}}") { entry ->
            PermissionGate(anyOf = listOf("sms.template.edit")) {
                SmsTemplateFormScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    templateId = entry.arguments?.getString(Routes.SMS_TEMPLATE_ID_ARG),
                )
            }
        }

        composable(Routes.ADMIN_NOTIFICATIONS) {
            PermissionGate(anyOf = listOf("admin.notifications.view")) {
                AdminNotificationsScreen(navController = navController, onLogout = backToLogin)
            }
        }

        composable(Routes.ADD_PERMISSION) {
            PermissionGate(anyOf = listOf("permission.create")) {
                AddPermissionScreen(navController = navController, onLogout = backToLogin)
            }
        }

        composable(Routes.GROUP_REPORT_SETUP) {
            PermissionGate(anyOf = listOf("group.report.setup")) {
                GroupReportSetupScreen(navController = navController, onLogout = backToLogin)
            }
        }

        // Arranging one's own drawer is a personal setting — there is nothing
        // here another user could see or change, so it carries no permission.
        composable(Routes.ARRANGE_MENU) {
            ArrangeMenuScreen(navController = navController, onLogout = backToLogin)
        }

        composable(Routes.PRODUCT_TRACKING) {
            PermissionGate(module = "product_tracking", anyOf = com.example.cashbookbd.producttracking.ProductTrackingMenu.PARENT_PERMISSIONS) {
                com.example.cashbookbd.ui.producttracking.ProductTrackingHomeScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.HOTEL) {
            PermissionGate(anyOf = HotelMenu.PARENT_PERMISSIONS) {
                HotelHomeScreen(navController = navController, onLogout = backToLogin)
            }
        }

        composable(Routes.HOTEL_SETUP) {
            PermissionGate(
                anyOf = listOf(
                    "hotel.building.view",
                    "hotel.floor.view",
                    "hotel.room.type.view",
                    "hotel.resource.view",
                ),
            ) {
                HotelSetupScreen(navController = navController, onLogout = backToLogin)
            }
        }

        composable(Routes.HOTEL_BOOKINGS) {
            PermissionGate(anyOf = listOf("hotel.booking.view")) {
                HotelBookingsScreen(navController = navController, onLogout = backToLogin)
            }
        }

        composable(Routes.HOTEL_NEW_BOOKING) {
            PermissionGate(anyOf = listOf("hotel.booking.view")) {
                HotelNewBookingScreen(navController = navController, onLogout = backToLogin)
            }
        }

        composable(
            route = Routes.HOTEL_ALLOTMENT_PATTERN,
            arguments = listOf(navArgument(Routes.HOTEL_BOOKING_ID_ARG) { type = NavType.LongType }),
        ) { backStackEntry ->
            val bookingId = backStackEntry.arguments?.getLong(Routes.HOTEL_BOOKING_ID_ARG) ?: 0L
            // Its own permission: the booking is taken by whoever answers the
            // telephone, the arrival is recorded by whoever is at the desk.
            PermissionGate(anyOf = listOf("hotel.booking.allot")) {
                HotelAllotmentScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    bookingId = bookingId,
                )
            }
        }

        // ---- Hotel phase 3: the desk's daily screens ------------------------
        composable(Routes.HOTEL_HOUSEKEEPING) {
            // Its own permission: housekeeping is its own job.
            PermissionGate(anyOf = listOf("hotel.housekeeping.view")) {
                com.example.cashbookbd.ui.hotel.HotelHousekeepingScreen(navController = navController, onLogout = backToLogin)
            }
        }
        composable(Routes.HOTEL_CALENDAR) {
            PermissionGate(anyOf = listOf("hotel.calendar.view")) {
                com.example.cashbookbd.ui.hotel.HotelCalendarScreen(navController = navController, onLogout = backToLogin)
            }
        }
        composable(Routes.HOTEL_REPORTS) {
            PermissionGate(anyOf = listOf("hotel.report.view")) {
                com.example.cashbookbd.ui.hotel.HotelReportsScreen(navController = navController, onLogout = backToLogin)
            }
        }
        composable(Routes.HOTEL_DASHBOARD) {
            // Four independent reads; whichever the session may see fills in.
            PermissionGate(anyOf = listOf("hotel.booking.view", "hotel.report.view", "hotel.housekeeping.view")) {
                com.example.cashbookbd.ui.hotel.HotelDashboardScreen(navController = navController, onLogout = backToLogin)
            }
        }

        // ---- Hotel setup: rooms, the property drawing, service charge ------
        run {
            val hotel = HotelMenu
            composable(hotel.ROUTE_ROOMS) {
                PermissionGate(anyOf = listOf("hotel.resource.view")) {
                    com.example.cashbookbd.ui.hotel.HotelRoomsScreen(navController = navController, onLogout = backToLogin)
                }
            }
            composable(hotel.ROUTE_AMENITY_KITS) {
                PermissionGate(anyOf = listOf("hotel.resource.view")) {
                    com.example.cashbookbd.ui.hotel.HotelAmenityKitsScreen(navController = navController, onLogout = backToLogin)
                }
            }
            composable(hotel.ROUTE_AMENITY_ISSUE) {
                PermissionGate(anyOf = listOf("hotel.amenity.issue.view")) {
                    com.example.cashbookbd.ui.hotel.HotelAmenityIssueScreen(navController = navController, onLogout = backToLogin)
                }
            }
            composable(
                route = hotel.ROUTE_ROOM_FORM,
                arguments = listOf(
                    navArgument(hotel.ROUTE_ROOM_ID_ARG) { type = NavType.StringType; nullable = true; defaultValue = null },
                ),
            ) { entry ->
                val roomId = entry.arguments?.getString(hotel.ROUTE_ROOM_ID_ARG)?.toLongOrNull()
                PermissionGate(anyOf = listOf("hotel.resource.view")) {
                    com.example.cashbookbd.ui.hotel.HotelRoomFormScreen(
                        roomId = roomId, navController = navController, onLogout = backToLogin,
                    )
                }
            }
            composable(hotel.ROUTE_LAYOUT) {
                PermissionGate(anyOf = listOf("hotel.resource.view")) {
                    com.example.cashbookbd.ui.hotel.HotelLayoutScreen(navController = navController, onLogout = backToLogin)
                }
            }
            composable(hotel.ROUTE_TAX_RATES) {
                PermissionGate(anyOf = listOf("hotel.charge.type.view")) {
                    com.example.cashbookbd.ui.hotel.HotelTaxRatesScreen(navController = navController, onLogout = backToLogin)
                }
            }
            composable(hotel.ROUTE_HALL_BOOKING) {
                PermissionGate(anyOf = listOf("hotel.booking.view")) {
                    com.example.cashbookbd.ui.hotel.HotelHallBookingScreen(navController = navController, onLogout = backToLogin)
                }
            }

            // ---- Hotel money side: the folio and what hangs off it ----------
            val bookingArg = navArgument(hotel.BOOKING_ID_ARG) { type = NavType.LongType }
            composable(route = hotel.ROUTE_FOLIO, arguments = listOf(bookingArg)) { entry ->
                val bookingId = entry.arguments?.getLong(hotel.BOOKING_ID_ARG) ?: 0L
                PermissionGate(anyOf = listOf("hotel.folio.view")) {
                    com.example.cashbookbd.ui.hotel.HotelFolioScreen(
                        navController = navController, onLogout = backToLogin, bookingId = bookingId,
                    )
                }
            }
            composable(
                route = hotel.ROUTE_BILL_PAPER,
                arguments = listOf(
                    bookingArg,
                    navArgument(hotel.PAYMENT_ID_ARG) { type = NavType.LongType; defaultValue = 0L },
                ),
            ) { entry ->
                val bookingId = entry.arguments?.getLong(hotel.BOOKING_ID_ARG) ?: 0L
                val paymentId = entry.arguments?.getLong(hotel.PAYMENT_ID_ARG)?.takeIf { it > 0L }
                PermissionGate(anyOf = listOf("hotel.folio.view")) {
                    com.example.cashbookbd.ui.hotel.HotelBillPaperScreen(
                        navController = navController, onLogout = backToLogin,
                        bookingId = bookingId, paymentId = paymentId,
                    )
                }
            }
            composable(route = hotel.ROUTE_CHECKOUT, arguments = listOf(bookingArg)) { entry ->
                val bookingId = entry.arguments?.getLong(hotel.BOOKING_ID_ARG) ?: 0L
                PermissionGate(anyOf = listOf("hotel.booking.checkout")) {
                    com.example.cashbookbd.ui.hotel.HotelCheckOutScreen(
                        navController = navController, onLogout = backToLogin, bookingId = bookingId,
                    )
                }
            }
            composable(route = hotel.ROUTE_CANCEL, arguments = listOf(bookingArg)) { entry ->
                val bookingId = entry.arguments?.getLong(hotel.BOOKING_ID_ARG) ?: 0L
                PermissionGate(anyOf = listOf("hotel.booking.cancel")) {
                    com.example.cashbookbd.ui.hotel.HotelCancelScreen(
                        navController = navController, onLogout = backToLogin, bookingId = bookingId,
                    )
                }
            }
            composable(route = hotel.ROUTE_NO_SHOW, arguments = listOf(bookingArg)) { entry ->
                val bookingId = entry.arguments?.getLong(hotel.BOOKING_ID_ARG) ?: 0L
                PermissionGate(anyOf = listOf("hotel.booking.cancel")) {
                    com.example.cashbookbd.ui.hotel.HotelNoShowScreen(
                        navController = navController, onLogout = backToLogin, bookingId = bookingId,
                    )
                }
            }
            composable(route = hotel.ROUTE_REGISTRATION_CARD, arguments = listOf(bookingArg)) { entry ->
                val bookingId = entry.arguments?.getLong(hotel.BOOKING_ID_ARG) ?: 0L
                PermissionGate(anyOf = listOf("hotel.booking.allot")) {
                    com.example.cashbookbd.ui.hotel.HotelRegistrationCardScreen(
                        navController = navController, onLogout = backToLogin, bookingId = bookingId,
                    )
                }
            }
            composable(route = hotel.ROUTE_MOVE_ROOM, arguments = listOf(bookingArg)) { entry ->
                val bookingId = entry.arguments?.getLong(hotel.BOOKING_ID_ARG) ?: 0L
                PermissionGate(anyOf = listOf("hotel.booking.view")) {
                    com.example.cashbookbd.ui.hotel.HotelMoveRoomScreen(
                        navController = navController, onLogout = backToLogin, bookingId = bookingId,
                    )
                }
            }
            composable(
                route = hotel.ROUTE_GUEST_PROFILE,
                arguments = listOf(
                    navArgument("nid") { type = NavType.StringType; defaultValue = "" },
                    navArgument("mobile") { type = NavType.StringType; defaultValue = "" },
                ),
            ) { entry ->
                val nationalId = entry.arguments?.getString("nid").orEmpty()
                val mobile = entry.arguments?.getString("mobile").orEmpty()
                PermissionGate(anyOf = listOf("hotel.booking.view")) {
                    com.example.cashbookbd.ui.hotel.HotelGuestProfileScreen(
                        navController = navController, onLogout = backToLogin,
                        nationalId = nationalId, mobile = mobile,
                    )
                }
            }
            composable(route = hotel.ROUTE_EDIT, arguments = listOf(bookingArg)) { entry ->
                val bookingId = entry.arguments?.getLong(hotel.BOOKING_ID_ARG) ?: 0L
                PermissionGate(anyOf = listOf("hotel.booking.view")) {
                    com.example.cashbookbd.ui.hotel.HotelBookingEditScreen(
                        navController = navController, onLogout = backToLogin, bookingId = bookingId,
                    )
                }
            }
            composable(hotel.ROUTE_WALK_IN) {
                PermissionGate(anyOf = listOf("hotel.booking.view")) {
                    com.example.cashbookbd.ui.hotel.HotelWalkInScreen(navController = navController, onLogout = backToLogin)
                }
            }
        }

        // ---- Assets: the fixed-asset register (web `asset` group) ----------
        // Permission alone, never a business type; the three permissions are
        // granted to nobody until the operator runs --asset-grant, so the
        // section stays invisible until then. Routes live on AssetMenu so an
        // entry and its destination are written down together.
        run {
            val asset = com.example.cashbookbd.asset.AssetMenu
            composable(asset.ROUTE_HOME) {
                PermissionGate(module = "asset", anyOf = asset.PARENT_PERMISSIONS) {
                    com.example.cashbookbd.ui.asset.AssetHomeScreen(navController = navController, onLogout = backToLogin)
                }
            }
            composable(asset.ROUTE_CATEGORIES) {
                PermissionGate(module = "asset", anyOf = listOf(asset.PERM_CATEGORY_VIEW)) {
                    com.example.cashbookbd.ui.asset.AssetCategoriesScreen(navController = navController, onLogout = backToLogin)
                }
            }
            composable(
                route = asset.ROUTE_CATEGORY_FORM,
                arguments = listOf(navArgument(asset.ARG_ID) { type = NavType.LongType; defaultValue = 0L }),
            ) { entry ->
                val id = entry.arguments?.getLong(asset.ARG_ID)?.takeIf { it > 0L }
                PermissionGate(module = "asset", anyOf = listOf(asset.PERM_CATEGORY_VIEW)) {
                    com.example.cashbookbd.ui.asset.AssetCategoryFormScreen(
                        navController = navController, onLogout = backToLogin, categoryId = id,
                    )
                }
            }
            composable(asset.ROUTE_REGISTER) {
                PermissionGate(module = "asset", anyOf = listOf(asset.PERM_REGISTER_VIEW)) {
                    com.example.cashbookbd.ui.asset.AssetRegisterScreen(navController = navController, onLogout = backToLogin)
                }
            }
            composable(
                route = asset.ROUTE_REGISTER_FORM,
                arguments = listOf(
                    navArgument(asset.ARG_ID) { type = NavType.LongType; defaultValue = 0L },
                    navArgument(asset.ARG_BRANCH) { type = NavType.LongType; defaultValue = 0L },
                ),
            ) { entry ->
                val id = entry.arguments?.getLong(asset.ARG_ID)?.takeIf { it > 0L }
                val branch = entry.arguments?.getLong(asset.ARG_BRANCH)?.takeIf { it > 0L }
                PermissionGate(module = "asset", anyOf = listOf(asset.PERM_REGISTER_VIEW)) {
                    com.example.cashbookbd.ui.asset.AssetRegisterFormScreen(
                        navController = navController, onLogout = backToLogin, assetId = id, branchId = branch,
                    )
                }
            }
            composable(
                route = asset.ROUTE_DISPOSAL,
                arguments = listOf(navArgument(asset.ARG_ASSET_ID) { type = NavType.LongType }),
            ) { entry ->
                val assetId = entry.arguments?.getLong(asset.ARG_ASSET_ID) ?: 0L
                // Deliberately the depreciation permission, not the register's:
                // selling an asset writes a voucher.
                PermissionGate(module = "asset", anyOf = listOf(asset.PERM_DEPRECIATION_RUN)) {
                    com.example.cashbookbd.ui.asset.AssetDisposalScreen(
                        navController = navController, onLogout = backToLogin, assetId = assetId,
                    )
                }
            }
            composable(
                route = asset.ROUTE_CARE,
                arguments = listOf(navArgument(asset.ARG_ASSET_ID) { type = NavType.LongType }),
            ) { entry ->
                val assetId = entry.arguments?.getLong(asset.ARG_ASSET_ID) ?: 0L
                PermissionGate(module = "asset", anyOf = listOf(asset.PERM_REGISTER_VIEW)) {
                    com.example.cashbookbd.ui.asset.AssetCareScreen(
                        navController = navController, onLogout = backToLogin, assetId = assetId,
                    )
                }
            }
            composable(asset.ROUTE_DEPRECIATION) {
                PermissionGate(module = "asset", anyOf = listOf(asset.PERM_DEPRECIATION_RUN)) {
                    com.example.cashbookbd.ui.asset.AssetDepreciationScreen(navController = navController, onLogout = backToLogin)
                }
            }
            composable(asset.ROUTE_SCHEDULE) {
                PermissionGate(module = "asset", anyOf = listOf(asset.PERM_REGISTER_VIEW)) {
                    com.example.cashbookbd.ui.asset.AssetScheduleScreen(navController = navController, onLogout = backToLogin)
                }
            }
            composable(asset.ROUTE_HANDOVERS) {
                PermissionGate(module = "asset", anyOf = listOf(asset.PERM_REGISTER_VIEW)) {
                    com.example.cashbookbd.ui.asset.AssetHandoversScreen(navController = navController, onLogout = backToLogin)
                }
            }
            composable(asset.ROUTE_VERIFICATION) {
                PermissionGate(module = "asset", anyOf = listOf(asset.PERM_REGISTER_VIEW)) {
                    com.example.cashbookbd.ui.asset.AssetVerificationScreen(navController = navController, onLogout = backToLogin)
                }
            }
            // Under construction: a thing being built is not in the register
            // yet and is not depreciated yet, so it sits between the two.
            composable(asset.ROUTE_CWIP) {
                PermissionGate(module = "asset", anyOf = listOf(asset.PERM_REGISTER_VIEW)) {
                    com.example.cashbookbd.ui.asset.AssetCwipScreen(navController = navController, onLogout = backToLogin)
                }
            }
            composable(
                route = asset.ROUTE_CWIP_COSTS,
                arguments = listOf(navArgument(asset.ARG_WORK_ID) { type = NavType.LongType }),
            ) { entry ->
                val workId = entry.arguments?.getLong(asset.ARG_WORK_ID) ?: 0L
                PermissionGate(module = "asset", anyOf = listOf(asset.PERM_REGISTER_VIEW)) {
                    com.example.cashbookbd.ui.asset.AssetCwipCostsScreen(
                        navController = navController, onLogout = backToLogin, workId = workId,
                    )
                }
            }
            // The QR label sheet for the rows on the register screen.
            composable(asset.ROUTE_LABELS) {
                PermissionGate(module = "asset", anyOf = listOf(asset.PERM_REGISTER_VIEW)) {
                    com.example.cashbookbd.ui.asset.AssetLabelsPrintScreen(navController = navController, onLogout = backToLogin)
                }
            }
        }

        // ---- The six accounts screens (web acd3d4f5 / api c2ffabbf) --------
        // Four under Transaction, two under Reports, each on the single
        // permission its controller checks.
        run {
            val accounts = com.example.cashbookbd.accounts.AccountsMenu
            composable(accounts.ROUTE_BANK_RECONCILIATION) {
                PermissionGate(anyOf = listOf(accounts.PERM_BANK_RECONCILIATION)) {
                    com.example.cashbookbd.ui.accounts.BankReconciliationScreen(navController = navController, onLogout = backToLogin)
                }
            }
            composable(accounts.ROUTE_CHEQUE_REGISTER) {
                PermissionGate(anyOf = listOf(accounts.PERM_CHEQUE_REGISTER)) {
                    com.example.cashbookbd.ui.accounts.ChequeRegisterScreen(navController = navController, onLogout = backToLogin)
                }
            }
            composable(accounts.ROUTE_YEAR_CLOSING) {
                PermissionGate(anyOf = listOf(accounts.PERM_YEAR_CLOSING)) {
                    com.example.cashbookbd.ui.accounts.YearClosingScreen(navController = navController, onLogout = backToLogin)
                }
            }
            composable(accounts.ROUTE_BUDGET) {
                PermissionGate(anyOf = listOf(accounts.PERM_BUDGET)) {
                    com.example.cashbookbd.ui.accounts.BudgetScreen(navController = navController, onLogout = backToLogin)
                }
            }
            composable(accounts.ROUTE_AGEING) {
                PermissionGate(anyOf = listOf(accounts.PERM_AGEING)) {
                    com.example.cashbookbd.ui.accounts.AgeingScreen(navController = navController, onLogout = backToLogin)
                }
            }
            composable(accounts.ROUTE_AUDIT_TRAIL) {
                PermissionGate(anyOf = listOf(accounts.PERM_AUDIT_TRAIL)) {
                    com.example.cashbookbd.ui.accounts.AuditTrailScreen(navController = navController, onLogout = backToLogin)
                }
            }
        }

        composable("${Routes.COMPANY_EDIT}/{${Routes.COMPANY_ID_ARG}}") { entry ->
            PermissionGate(anyOf = listOf("branch.view", "company.view")) {
                EditCompanyScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    companyId = entry.arguments?.getString(Routes.COMPANY_ID_ARG),
                )
            }
        }

        // Reachable for lapsed tenants, like the web's subscription-safe routes.
        composable(Routes.PAYMENT_SUBMIT) {
            PaymentSubmitScreen(navController = navController, onLogout = backToLogin)
        }

        composable(Routes.SUBSCRIPTION_ADMIN) {
            PermissionGate(anyOf = listOf("subscription.history")) {
                SubscriptionAdminScreen(navController = navController, onLogout = backToLogin)
            }
        }

        composable(Routes.SOFTWARE_INFO) {
            PermissionGate(anyOf = listOf("software.information")) {
                SoftwareInfoScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.BANK_OPENING) {
            PermissionGate(anyOf = listOf("bank.opening.view")) {
                BankOpeningScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.AREA_INFORMATION) {
            PermissionGate(anyOf = listOf("cs.view")) {
                com.example.cashbookbd.ui.customer.AreaInformationScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(
            "${Routes.AREA_MEMBERS}/{areaId}/{areaName}?as_of={asOf}",
            arguments = listOf(navArgument("asOf") { type = NavType.StringType; defaultValue = "" }),
        ) { entry ->
            PermissionGate(anyOf = listOf("cs.view")) {
                com.example.cashbookbd.ui.customer.AreaMembersScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    areaId = entry.arguments?.getString("areaId").orEmpty(),
                    areaName = entry.arguments?.getString("areaName").orEmpty(),
                    asOf = entry.arguments?.getString("asOf").orEmpty(),
                )
            }
        }

        composable(Routes.COA_L3_ADD) {
            PermissionGate(anyOf = listOf("coa.l3.view")) {
                AddCoaL3Screen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable("${Routes.COA_L3_EDIT}/{${Routes.COA_L3_ID_ARG}}") { entry ->
            PermissionGate(anyOf = listOf("coa.l3.view")) {
                AddCoaL3Screen(
                    navController = navController,
                    onLogout = backToLogin,
                    coaId = entry.arguments?.getString(Routes.COA_L3_ID_ARG),
                )
            }
        }

        composable(Routes.VR_SETTINGS) {
            PermissionGate(anyOf = VrSettingsMenu.all.flatMap { it.anyOf }) {
                VrSettingsHomeScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(
            route = Routes.VR_SETTINGS_VIEW,
            arguments = listOf(navArgument(Routes.VR_SETTINGS_KEY_ARG) { type = NavType.StringType }),
        ) { backStackEntry ->
            val key = backStackEntry.arguments?.getString(Routes.VR_SETTINGS_KEY_ARG).orEmpty()
            val item = VrSettingsMenu.byKey(key)
            PermissionGate(anyOf = item?.anyOf ?: emptyList()) {
                VrSettingsFormScreen(
                    settingKey = key,
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.ADMIN) {
            PermissionGate(anyOf = AdminMenu.all.flatMap { it.anyOf }) {
                AdminHomeScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.HIGHLIGHT_RULES) {
            // Same gate as the web sidebar's Highlight Rules entry.
            PermissionGate(anyOf = listOf("highlight.rules")) {
                HighlightRulesScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.USER_LIST) {
            PermissionGate(anyOf = listOf("all.user.view", "user.view")) {
                UserListScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable("${Routes.USER_EDIT}/{${Routes.USER_ID_ARG}}") { entry ->
            PermissionGate(anyOf = listOf("all.user.view", "user.view")) {
                EditUserScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    userId = entry.arguments?.getString(Routes.USER_ID_ARG),
                )
            }
        }

        composable(Routes.ROLES) {
            PermissionGate(anyOf = listOf("roles.view")) {
                RolePermissionScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        // The page checks can_manage_dashboard_cards itself, as on the web.
        composable(Routes.ROLE_DASHBOARD_CARDS) { entry ->
            com.example.cashbookbd.ui.admin.RoleDashboardCardsScreen(
                navController = navController,
                onLogout = backToLogin,
                roleId = entry.arguments?.getString("roleId").orEmpty(),
            )
        }

        composable(Routes.ADD_ROLE) {
            PermissionGate(anyOf = listOf("roles.create")) {
                AddRoleScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.JUMP_DATE) {
            PermissionGate(anyOf = listOf("dayclose.jumpdate")) {
                AdminFormScreen(
                    adminKey = "jumpDate",
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.CUSTOMER_ADD) {
            // Same gate as the Customers list this form is reached from.
            PermissionGate(anyOf = listOf("cs.view")) {
                AddCustomerScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable("${Routes.CUSTOMER_EDIT}/{${Routes.CUSTOMER_ID_ARG}}") { entry ->
            PermissionGate(anyOf = listOf("cs.view")) {
                EditCustomerScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    customerId = entry.arguments?.getString(Routes.CUSTOMER_ID_ARG),
                )
            }
        }

        composable(Routes.CUSTOMERS_LIST) {
            PermissionGate(anyOf = listOf("cs.view")) {
                CustomerListScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.HRM) {
            PermissionGate(module = "hrm", anyOf = HrmMenu.all.flatMap { it.anyOf }) {
                HrmHomeScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(
            route = Routes.HRM_VIEW,
            arguments = listOf(navArgument(Routes.HRM_KEY_ARG) { type = NavType.StringType }),
        ) { backStackEntry ->
            val key = backStackEntry.arguments?.getString(Routes.HRM_KEY_ARG).orEmpty()
            val item = HrmMenu.byKey(key)
            PermissionGate(module = "hrm", anyOf = item?.anyOf ?: emptyList()) {
                HrmFormScreen(
                    hrmKey = key,
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(
            route = Routes.ADMIN_VIEW,
            arguments = listOf(navArgument(Routes.ADMIN_KEY_ARG) { type = NavType.StringType }),
        ) { backStackEntry ->
            val key = backStackEntry.arguments?.getString(Routes.ADMIN_KEY_ARG).orEmpty()
            val item = AdminMenu.byKey(key)
            PermissionGate(anyOf = item?.anyOf ?: emptyList()) {
                AdminFormScreen(
                    adminKey = key,
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.BRANCH_ADD) {
            PermissionGate(anyOf = listOf("branch.view")) {
                AddBranchScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable("${Routes.BRANCH_EDIT}/{${Routes.BRANCH_ID_ARG}}") { entry ->
            PermissionGate(anyOf = listOf("branch.view")) {
                AddBranchScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    branchId = entry.arguments?.getString(Routes.BRANCH_ID_ARG),
                )
            }
        }

        composable(Routes.USER_ADD) {
            PermissionGate(anyOf = listOf("all.user.view", "user.view")) {
                AddUserScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        // The 2026-12-30 HRM screens (ui/hrm/plus).
        composable(com.example.cashbookbd.ui.hrm.plus.HrmPlusRoutes.DASHBOARD) {
            PermissionGate(module = "hrm", anyOf = listOf("employee.view")) {
                com.example.cashbookbd.ui.hrm.plus.HrmDashboardScreen(navController, backToLogin)
            }
        }
        composable(com.example.cashbookbd.ui.hrm.plus.HrmPlusRoutes.PROFILE) { entry ->
            PermissionGate(module = "hrm", anyOf = listOf("employee.view")) {
                com.example.cashbookbd.ui.hrm.plus.EmployeeProfileScreen(entry.arguments?.getString("id")?.toLongOrNull() ?: 0L, navController, backToLogin)
            }
        }
        composable(com.example.cashbookbd.ui.hrm.plus.HrmPlusRoutes.SEPARATIONS) {
            PermissionGate(module = "hrm", anyOf = listOf("employee.view")) {
                com.example.cashbookbd.ui.hrm.plus.SeparationListScreen(navController, backToLogin)
            }
        }
        composable(
            com.example.cashbookbd.ui.hrm.plus.HrmPlusRoutes.SEPARATION_FORM,
            arguments = listOf(
                navArgument("id") { type = NavType.StringType; defaultValue = "" },
                navArgument("employee") { type = NavType.StringType; defaultValue = "" },
            ),
        ) { entry ->
            PermissionGate(module = "hrm", anyOf = listOf("employee.view")) {
                com.example.cashbookbd.ui.hrm.plus.SeparationFormScreen(
                    separationId = entry.arguments?.getString("id")?.toLongOrNull(),
                    employeeId = entry.arguments?.getString("employee")?.toLongOrNull(),
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }
        composable(com.example.cashbookbd.ui.hrm.plus.HrmPlusRoutes.EARNED_LEAVE) {
            PermissionGate(module = "hrm", anyOf = listOf("employee.view")) {
                com.example.cashbookbd.ui.hrm.plus.EarnedLeaveScreen(navController, backToLogin)
            }
        }

        composable(Routes.EMPLOYEE_ADD) {
            PermissionGate(module = "hrm", anyOf = listOf("employee.view")) {
                EmployeeFormScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable("${Routes.EMPLOYEE_EDIT}/{${Routes.EMPLOYEE_ID_ARG}}") { entry ->
            PermissionGate(module = "hrm", anyOf = listOf("employee.view")) {
                EmployeeFormScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    employeeId = entry.arguments?.getString(Routes.EMPLOYEE_ID_ARG),
                )
            }
        }

        composable(
            route = Routes.HRM_CRUD_ADD,
            arguments = listOf(navArgument(Routes.HRM_CRUD_KEY_ARG) { type = NavType.StringType }),
        ) { entry ->
            val key = entry.arguments?.getString(Routes.HRM_CRUD_KEY_ARG).orEmpty()
            PermissionGate(module = "hrm", anyOf = HrmCrudForms.byKey(key)?.anyOf ?: emptyList()) {
                HrmCrudFormScreen(
                    crudKey = key,
                    crudId = null,
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(
            route = Routes.HRM_CRUD_EDIT,
            arguments = listOf(
                navArgument(Routes.HRM_CRUD_KEY_ARG) { type = NavType.StringType },
                navArgument(Routes.HRM_CRUD_ID_ARG) { type = NavType.StringType },
            ),
        ) { entry ->
            val key = entry.arguments?.getString(Routes.HRM_CRUD_KEY_ARG).orEmpty()
            PermissionGate(module = "hrm", anyOf = HrmCrudForms.byKey(key)?.anyOf ?: emptyList()) {
                HrmCrudFormScreen(
                    crudKey = key,
                    crudId = entry.arguments?.getString(Routes.HRM_CRUD_ID_ARG),
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(com.example.cashbookbd.ui.hrm.SalaryStructureForm.ADD_ROUTE) {
            PermissionGate(module = "hrm", anyOf = com.example.cashbookbd.ui.hrm.SalaryStructureForm.ANY_OF) {
                com.example.cashbookbd.ui.hrm.SalaryStructureFormScreen(
                    structureId = null,
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(com.example.cashbookbd.ui.hrm.SalaryStructureForm.EDIT_ROUTE) { entry ->
            PermissionGate(module = "hrm", anyOf = com.example.cashbookbd.ui.hrm.SalaryStructureForm.ANY_OF) {
                com.example.cashbookbd.ui.hrm.SalaryStructureFormScreen(
                    structureId = entry.arguments?.getString(com.example.cashbookbd.ui.hrm.SalaryStructureForm.ID_ARG),
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.CUSTOMERS) {
            PermissionGate(anyOf = CustomerMenu.all.flatMap { it.anyOf }) {
                CustomerHomeScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.PRODUCTS) {
            PermissionGate(anyOf = ProductsMenu.all.flatMap { it.anyOf }) {
                ProductsHomeScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.BRAND_ADD) {
            PermissionGate(anyOf = listOf("brand.list")) {
                AddBrandScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.CATEGORY_ADD) {
            PermissionGate(anyOf = listOf("category.view")) {
                AddCategoryScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.UNIT_ADD) {
            PermissionGate(anyOf = listOf("product.unit")) {
                AddUnitScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable("${Routes.PRODUCT_EDIT}/{${Routes.PRODUCT_ID_ARG}}") { entry ->
            PermissionGate(anyOf = listOf("products.view")) {
                EditProductScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    productId = entry.arguments?.getString(Routes.PRODUCT_ID_ARG).orEmpty(),
                )
            }
        }

        composable(Routes.PRODUCT_ADD) {
            PermissionGate(anyOf = listOf("products.view")) {
                AddProductScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.PRODUCT_GROUP_ADD) {
            PermissionGate(anyOf = listOf("product_group.update")) {
                com.example.cashbookbd.ui.products.MasterFormScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    config = PRODUCT_GROUP_FORM_CONFIG,
                    id = null,
                )
            }
        }
        composable("${Routes.PRODUCT_GROUP_EDIT}/{${Routes.MASTER_ID_ARG}}") { entry ->
            PermissionGate(anyOf = listOf("product_group.update")) {
                com.example.cashbookbd.ui.products.MasterFormScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    config = PRODUCT_GROUP_FORM_CONFIG,
                    id = entry.arguments?.getString(Routes.MASTER_ID_ARG),
                )
            }
        }

        composable(Routes.PACK_SIZE_ADD) {
            PermissionGate(anyOf = listOf("package.size.update")) {
                com.example.cashbookbd.ui.products.MasterFormScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    config = PACK_SIZE_FORM_CONFIG,
                    id = null,
                )
            }
        }
        composable("${Routes.PACK_SIZE_EDIT}/{${Routes.MASTER_ID_ARG}}") { entry ->
            PermissionGate(anyOf = listOf("package.size.update")) {
                com.example.cashbookbd.ui.products.MasterFormScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    config = PACK_SIZE_FORM_CONFIG,
                    id = entry.arguments?.getString(Routes.MASTER_ID_ARG),
                )
            }
        }

        composable(Routes.LEGACY_HOME) {
            PermissionGate(module = "legacy", anyOf = com.example.cashbookbd.session.MenuPermissions.map["legacy"].orEmpty()) {
                com.example.cashbookbd.ui.legacy.LegacyHomeScreen(navController = navController, onLogout = backToLogin)
            }
        }
        composable("${Routes.LEGACY_SEARCH}/{${Routes.LEGACY_ARCHIVE_ARG}}") { entry ->
            val archive = Routes.legacyArchiveOf(entry.arguments?.getString(Routes.LEGACY_ARCHIVE_ARG))
            PermissionGate(module = "legacy", anyOf = listOf(archive.permission)) {
                com.example.cashbookbd.ui.legacy.LegacyRecordSearchScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    archive = archive,
                )
            }
        }
        composable(
            "${Routes.LEGACY_PARTY}/{${Routes.LEGACY_ARCHIVE_ARG}}/{${Routes.LEGACY_PARTY_TYPE_ARG}}/" +
                "{${Routes.LEGACY_SOURCE_ARG}}/{${Routes.LEGACY_ID_ARG}}"
        ) { entry ->
            val archive = Routes.legacyArchiveOf(entry.arguments?.getString(Routes.LEGACY_ARCHIVE_ARG))
            PermissionGate(module = "legacy", anyOf = listOf(archive.permission)) {
                com.example.cashbookbd.ui.legacy.LegacyPartyLedgerScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    archive = archive,
                    partyType = entry.arguments?.getString(Routes.LEGACY_PARTY_TYPE_ARG).orEmpty(),
                    source = entry.arguments?.getString(Routes.LEGACY_SOURCE_ARG).orEmpty(),
                    legacyId = entry.arguments?.getString(Routes.LEGACY_ID_ARG).orEmpty(),
                )
            }
        }
        composable("${Routes.LEGACY_INVOICE}/{${Routes.LEGACY_ARCHIVE_ARG}}/{${Routes.LEGACY_INVOICE_ID_ARG}}") { entry ->
            val archive = Routes.legacyArchiveOf(entry.arguments?.getString(Routes.LEGACY_ARCHIVE_ARG))
            val id = entry.arguments?.getString(Routes.LEGACY_INVOICE_ID_ARG)?.toLongOrNull()
            PermissionGate(module = "legacy", anyOf = listOf(archive.permission)) {
                if (id != null) {
                    com.example.cashbookbd.ui.legacy.LegacyInvoiceScreen(
                        navController = navController,
                        onLogout = backToLogin,
                        archive = archive,
                        id = id,
                    )
                }
            }
        }

        composable(Routes.SUBSCRIPTION) {
            SubscriptionHomeScreen(navController = navController, onLogout = backToLogin)
        }

        composable(Routes.SUBSCRIPTION_MY_PLAN) {
            MyPlanScreen(navController = navController, onLogout = backToLogin)
        }

        composable(Routes.SUBSCRIPTION_PRICING) {
            PricingScreen(navController = navController, onLogout = backToLogin)
        }

        composable(
            route = Routes.APP_LIST_VIEW,
            arguments = listOf(navArgument(Routes.APP_LIST_KEY_ARG) { type = NavType.StringType }),
        ) { backStackEntry ->
            val key = backStackEntry.arguments?.getString(Routes.APP_LIST_KEY_ARG).orEmpty()
            val spec = com.example.cashbookbd.applist.AppLists.byKey(key)
            // An empty anyOf means "no permission required" — pass null, since
            // PermissionGate treats an empty list as an unsatisfiable requirement.
            PermissionGate(anyOf = spec?.anyOf?.takeIf { it.isNotEmpty() }) {
                // Attendance Devices has its own screen (mapping, punches, analytics), as on the web.
                if (key == "hrmAttendanceDevices") {
                    com.example.cashbookbd.ui.hrm.attendance.AttendanceDevicesScreen(navController, backToLogin)
                    return@PermissionGate
                }
                com.example.cashbookbd.ui.applist.AppListScreen(
                    listKey = key,
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.TRIAL_BALANCE_L3) {
            PermissionGate(anyOf = ReportMenu.permissionsFor("trialBalanceLevel3")) {
                TrialBalanceScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    title = "Trial Balance Group",
                    reportPath = com.example.cashbookbd.data.repository.TrialBalanceRepository.PATH_LEVEL3,
                )
            }
        }

        composable(Routes.BANKBOOK) {
            PermissionGate(anyOf = ReportMenu.permissionsFor("bankbook")) {
                BankBookScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.CASH_BANK) {
            PermissionGate(anyOf = ReportMenu.permissionsFor("cashBankReceivedPayment")) {
                CashBankScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.TRIAL_BALANCE_L4) {
            // Also "Trial Balance" (trial.balance): the web opens this same screen for it.
            PermissionGate(
                anyOf = ReportMenu.permissionsFor("trialBalanceLevel4") + ReportMenu.permissionsFor("trialBalance"),
            ) {
                TrialBalanceScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.PROFIT_LOSS) {
            PermissionGate(anyOf = ReportMenu.permissionsFor("profitLoss")) {
                ProfitLossReportScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.BALANCE_SHEET) {
            PermissionGate(anyOf = ReportMenu.permissionsFor("balanceSheet")) {
                BalanceSheetReportScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.DUE_LIST) {
            PermissionGate(anyOf = ReportMenu.permissionsFor("dueList")) {
                DueListScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.DUE_INSTALLMENTS) {
            PermissionGate(anyOf = ReportMenu.permissionsFor("dueInstallments")) {
                DueInstallmentsScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(Routes.TODAY_COLLECTION) {
            PermissionGate(anyOf = ReportMenu.permissionsFor("dueInstallments")) {
                DueInstallmentsScreen(navController = navController, onLogout = backToLogin, collection = true)
            }
        }

        composable(Routes.CASHBOOK) {
            PermissionGate(anyOf = ReportMenu.permissionsFor("cashbook")) {
                CashBookScreen(
                    navController = navController,
                    onLogout = backToLogin,
                )
            }
        }

        composable(
            route = Routes.LEDGER_PATTERN,
            arguments = listOf(
                navArgument(Routes.LEDGER_ACCOUNT_ID_ARG) {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument(Routes.LEDGER_ACCOUNT_NAME_ARG) {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { entry ->
            PermissionGate(anyOf = ReportMenu.permissionsFor("ledger")) {
                LedgerScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    initialAccountId = entry.arguments
                        ?.getString(Routes.LEDGER_ACCOUNT_ID_ARG).orEmpty(),
                    initialAccountName = entry.arguments
                        ?.getString(Routes.LEDGER_ACCOUNT_NAME_ARG).orEmpty(),
                )
            }
        }

        // No permission gate: every signed-in user may manage their own devices.
        composable(Routes.MY_DEVICES) {
            MyDevicesScreen(
                navController = navController,
                onLogout = backToLogin,
            )
        }

        // Personal, like Profile above — the server scopes every row to the
        // user, so there is nothing here a permission could protect.
        composable(Routes.MY_TASKS) {
            com.example.cashbookbd.ui.tasks.MyTasksScreen(
                navController = navController,
                onLogout = backToLogin,
            )
        }

        composable(Routes.BUSINESS_INSIGHTS) {
            PermissionGate(module = "insights", anyOf = listOf("business.insights.view")) {
                com.example.cashbookbd.ui.insights.BusinessInsightsScreen(navController = navController, onLogout = backToLogin)
            }
        }

        composable(Routes.RESELLER_DASHBOARD) {
            PermissionGate(module = "reseller", anyOf = listOf("reseller.dashboard.view")) {
                ResellerDashboardScreen(
                    navController = navController,
                    onLogout = backToLogin,
                    // Token expired / rejected (401): clear it and force re-login.
                    onSessionExpired = backToLogin,
                )
            }
        }
    }

    // Any 401 anywhere (see AuthInterceptor) ends the session here, once — so a
    // screen that does not plumb `sessionExpired` still lands on LOGIN.
    val sessionExpired by SessionExpiredSignal.expired.collectAsStateWithLifecycle()
    LaunchedEffect(sessionExpired) {
        if (!sessionExpired) return@LaunchedEffect
        authRepository.logout() // also clears the signal
        navController.navigate(Routes.LOGIN) {
            popUpTo(0) { inclusive = true }
            launchSingleTop = true
        }
    }
}
