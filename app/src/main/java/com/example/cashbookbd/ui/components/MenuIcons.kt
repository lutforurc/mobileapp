package com.example.cashbookbd.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AssignmentReturn
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * The Modern Menu tile's glyph, picked from the submenu's English title.
 *
 * About 200 submenus have no icon of their own, so the first keyword found in
 * the title decides. Order matters: the subject wins over the kind, so
 * "Sales Return" is a return and "Bank Book" is a bank. A wrong glyph is a
 * one-line fix in [table]. When nothing matches, the result is null and the
 * tile shows the title's first letter instead.
 *
 * Rounded glyphs throughout (softer than Filled, the v2 look). Reports, where
 * keywords collide most -- three stock reports, two bank ones -- also get an
 * [exact] glyph each, checked before the keyword table, so no two reports in
 * the menu share a picture.
 */
object MenuIcons {

    /**
     * One glyph per menu item title (lowercase) -- reports and every section
     * menu -- chosen so no two items in the same menu share a picture.
     */
    private val exact: Map<String, ImageVector> = mapOf(
        // Cash & bank
        "cash book" to Icons.Rounded.Payments,
        "cash & bank book" to Icons.Rounded.AccountBalanceWallet,
        "bank book" to Icons.Rounded.AccountBalance,
        "cash & bank summary" to Icons.Rounded.Summarize,
        "bank information" to Icons.Rounded.AssuredWorkload,
        "daily account book" to Icons.Rounded.Today,
        "datewise cash total" to Icons.Rounded.Functions,
        "voucher register" to Icons.AutoMirrored.Rounded.ReceiptLong,
        // Ledgers and dues
        "ledger" to Icons.Rounded.MenuBook,
        "general ledger" to Icons.Rounded.AutoStories,
        "labour ledger" to Icons.Rounded.Engineering,
        "purchase ledger" to Icons.Rounded.ShoppingBag,
        "sales ledger" to Icons.Rounded.Storefront,
        "loan ledger" to Icons.Rounded.RequestPage,
        "ledger details" to Icons.Rounded.ContactPage,
        "due list" to Icons.Rounded.PendingActions,
        "due installments" to Icons.Rounded.EventRepeat,
        "employee installments" to Icons.Rounded.WorkHistory,
        "ageing" to Icons.Rounded.HourglassBottom,
        "connected member" to Icons.Rounded.Diversity3,
        "group report" to Icons.Rounded.Workspaces,
        "collection sheet" to Icons.Rounded.Savings,
        "monthly report" to Icons.Rounded.CalendarMonth,
        // Purchase and sales
        "purchase return" to Icons.Rounded.RemoveShoppingCart,
        "sales return" to Icons.AutoMirrored.Rounded.AssignmentReturn,
        "delivery report" to Icons.Rounded.LocalShipping,
        "customer sales" to Icons.Rounded.Groups,
        "referer" to Icons.Rounded.Handshake,
        "mismatch" to Icons.Rounded.Rule,
        // Stock
        "closing stock" to Icons.Rounded.Inventory2,
        "stock details" to Icons.Rounded.ViewList,
        "product stock" to Icons.Rounded.Inventory,
        "imei stock" to Icons.Rounded.PhoneAndroid,
        "godown stock" to Icons.Rounded.Warehouse,
        "branch stock" to Icons.Rounded.Store,
        "product in out" to Icons.Rounded.ImportExport,
        "cat-wise in/out" to Icons.Rounded.Category,
        "date-wise in/out" to Icons.Rounded.DateRange,
        "issue report" to Icons.Rounded.Outbox,
        "receive report" to Icons.Rounded.MoveToInbox,
        // Statements
        "profit loss" to Icons.AutoMirrored.Rounded.TrendingUp,
        "product profit loss" to Icons.Rounded.QueryStats,
        "invoice wise profit" to Icons.Rounded.PriceCheck,
        "balance sheet" to Icons.Rounded.Balance,
        "trial balance" to Icons.Rounded.Scale,
        "trial balance group" to Icons.Rounded.AccountTree,
        "trial balance details" to Icons.Rounded.FactCheck,
        "cash flow statement" to Icons.Rounded.WaterfallChart,
        "expense report" to Icons.Rounded.RequestQuote,
        // Audit and HR
        "audit trail" to Icons.Rounded.Policy,
        "audit history" to Icons.Rounded.History,
        "attendance report" to Icons.Rounded.EventAvailable,
        "attendance alerts" to Icons.Rounded.NotificationImportant,
        "employee attendance" to Icons.Rounded.HowToReg,
        "loan balance" to Icons.Rounded.CreditCard,
        "salary mismatch" to Icons.Rounded.ReportProblem,
        "bonus reports" to Icons.Rounded.Redeem,
        "comparison" to Icons.Rounded.Compare,
        // Transaction menu
        "cash received" to Icons.Rounded.Payments,
        "cash payment" to Icons.Rounded.Money,
        "bank received" to Icons.Rounded.AccountBalance,
        "bank payment" to Icons.Rounded.Atm,
        "bank reconciliation" to Icons.Rounded.PublishedWithChanges,
        "cheque register" to Icons.Rounded.EditNote,
        "year closing" to Icons.Rounded.LockClock,
        "budget" to Icons.Rounded.DonutLarge,
        "installments" to Icons.Rounded.EventRepeat,
        "employee loan" to Icons.Rounded.CreditCard,
        "advance for purchase" to Icons.Rounded.ShoppingCartCheckout,
        "journal" to Icons.Rounded.Book,
        "accounts transaction" to Icons.Rounded.SyncAlt,
        // Invoice menu
        "sales" to Icons.Rounded.PointOfSale,
        "sales import" to Icons.Rounded.UploadFile,
        "purchase" to Icons.Rounded.ShoppingCart,
        "purchase import" to Icons.Rounded.DriveFolderUpload,
        "labour invoice" to Icons.Rounded.Construction,
        "combined invoice" to Icons.Rounded.Layers,
        "delivery" to Icons.Rounded.LocalShipping,
        // Admin menu
        "company settings" to Icons.Rounded.Domain,
        "branch settings" to Icons.Rounded.Store,
        "software information" to Icons.Rounded.Info,
        "arrange menu" to Icons.Rounded.DashboardCustomize,
        "user list" to Icons.Rounded.ManageAccounts,
        "online users" to Icons.Rounded.OnlinePrediction,
        "login history" to Icons.Rounded.Login,
        "company user" to Icons.Rounded.SupervisorAccount,
        "resellers" to Icons.Rounded.Storefront,
        "admin notifications" to Icons.Rounded.Campaign,
        "in-app messages" to Icons.Rounded.Forum,
        "inventory systems" to Icons.Rounded.Inventory,
        "tutorial videos" to Icons.Rounded.VideoLibrary,
        "website templates" to Icons.Rounded.Web,
        "app versions" to Icons.Rounded.SystemUpdate,
        "sms logs" to Icons.Rounded.MarkChatRead,
        "sms templates" to Icons.Rounded.Textsms,
        "roles" to Icons.Rounded.AdminPanelSettings,
        "add roles" to Icons.Rounded.GroupAdd,
        "add permission" to Icons.Rounded.Key,
        "day close" to Icons.Rounded.LockClock,
        "add group report" to Icons.Rounded.LibraryAdd,
        "orders" to Icons.Rounded.Assignment,
        "order with transaction" to Icons.Rounded.AssignmentTurnedIn,
        "average price" to Icons.Rounded.PriceChange,
        "pending deliveries" to Icons.Rounded.PendingActions,
        "delivery history" to Icons.Rounded.LocalShipping,
        "approval center" to Icons.Rounded.Verified,
        "voucher approval" to Icons.Rounded.TaskAlt,
        "approval remove" to Icons.Rounded.RemoveDone,
        "change voucher type" to Icons.Rounded.ChangeCircle,
        "voucher upload" to Icons.Rounded.UploadFile,
        "bulk upload" to Icons.Rounded.CloudUpload,
        "business types" to Icons.Rounded.BusinessCenter,
        "highlight rules" to Icons.Rounded.Highlight,
        // Branch transfer menu
        "branch issue" to Icons.Rounded.Unarchive,
        "branch receive" to Icons.Rounded.Archive,
        "material issue" to Icons.Rounded.Factory,
        "product out" to Icons.AutoMirrored.Rounded.Logout,
        "product in" to Icons.AutoMirrored.Rounded.Login,
        "out reasons" to Icons.Rounded.PlaylistRemove,
        "in reasons" to Icons.AutoMirrored.Rounded.PlaylistAdd,
        "write-off register" to Icons.Rounded.DeleteSweep,
        "stock in register" to Icons.Rounded.Inventory,
        "transfer list" to Icons.Rounded.SwapHoriz,
        "receive list" to Icons.Rounded.AllInbox,
        // Customers menu
        "customer & supplier" to Icons.Rounded.People,
        "opening import" to Icons.Rounded.UploadFile,
        "coa l1" to Icons.Rounded.LooksOne,
        "coa l2" to Icons.Rounded.LooksTwo,
        "coa l3" to Icons.Rounded.Looks3,
        "accounts head list" to Icons.Rounded.AccountTree,
        "bank opening" to Icons.Rounded.AccountBalance,
        // HRM menu
        "employees" to Icons.Rounded.Badge,
        "designation levels" to Icons.Rounded.Stairs,
        "designations" to Icons.Rounded.WorkspacePremium,
        // Web tab labels (tabGroups.ts ATTENDANCE_*_TABS).
        "attendance register" to Icons.Rounded.EditCalendar,
        "daily" to Icons.Rounded.EventAvailable,
        "monthly" to Icons.Rounded.CalendarMonth,
        "overtime" to Icons.Rounded.MoreTime,
        "employee" to Icons.Rounded.HowToReg,
        "branch" to Icons.Rounded.Apartment,
        "alerts" to Icons.Rounded.NotificationImportant,
        "holiday calendar" to Icons.Rounded.BeachAccess,
        "leave applications" to Icons.Rounded.FlightTakeoff,
        "attendance setup" to Icons.Rounded.Tune,
        "salary generate" to Icons.Rounded.Paid,
        "bonus generate" to Icons.Rounded.CardGiftcard,
        "salary reports" to Icons.AutoMirrored.Rounded.ReceiptLong,
        // Labour menu
        "category" to Icons.Rounded.Category,
        "brand" to Icons.Rounded.Loyalty,
        "item" to Icons.Rounded.Handyman,
        // Production menu
        "production entry" to Icons.Rounded.Factory,
        "scheme" to Icons.Rounded.LocalOffer,
        "recipe" to Icons.Rounded.Science,
        "register" to Icons.Rounded.AppRegistration,
        "free goods" to Icons.Rounded.CardGiftcard,
        "near expiry" to Icons.Rounded.EventBusy,
        // Products menu
        "brand list" to Icons.Rounded.Loyalty,
        "category list" to Icons.Rounded.Category,
        "product group" to Icons.Rounded.Workspaces,
        "pack size" to Icons.Rounded.AspectRatio,
        "product list" to Icons.Rounded.Inventory2,
        "low stock" to Icons.AutoMirrored.Rounded.TrendingDown,
        "negative stock" to Icons.Rounded.RemoveCircle,
        "slow moving" to Icons.Rounded.HourglassEmpty,
        "warehouse difference" to Icons.Rounded.Warehouse,
        "product unit" to Icons.Rounded.Scale,
        "product statement" to Icons.Rounded.Description,
        // Real estate menu
        "check register" to Icons.Rounded.EditNote,
        "location" to Icons.Rounded.Place,
        "projects" to Icons.Rounded.Architecture,
        "buildings" to Icons.Rounded.Domain,
        "floors" to Icons.Rounded.Layers,
        "units" to Icons.Rounded.MeetingRoom,
        "charges" to Icons.Rounded.Bolt,
        "layout" to Icons.Rounded.Dashboard,
        "unit sales" to Icons.Rounded.PointOfSale,
        "sold units" to Icons.Rounded.VpnKey,
        "sales summary" to Icons.Rounded.BarChart,
        "installment create" to Icons.Rounded.EventRepeat,
        "cash expense" to Icons.Rounded.RequestQuote,
        "project purchase" to Icons.Rounded.ShoppingCart,
        "project labour" to Icons.Rounded.Engineering,
        "project income" to Icons.Rounded.AttachMoney,
        "project summary" to Icons.Rounded.Summarize,
        "project cost" to Icons.Rounded.Calculate,
        "project income report" to Icons.AutoMirrored.Rounded.TrendingUp,
        // Requisition menu
        "requisitions" to Icons.Rounded.Assignment,
        "create" to Icons.Rounded.AddCircle,
        // Subscription menu
        "my plan" to Icons.Rounded.WorkspacePremium,
        "pricing" to Icons.Rounded.Sell,
        "payment submit" to Icons.Rounded.Payment,
        "billing history" to Icons.AutoMirrored.Rounded.ReceiptLong,
        "subscription admin" to Icons.Rounded.AdminPanelSettings,
        "subscription plans" to Icons.Rounded.Style,
        // Company scheme menu
        "company scheme receivable" to Icons.Rounded.Savings,
        "company scheme receipts" to Icons.Rounded.Receipt,
        "company scheme" to Icons.Rounded.LocalOffer,
        // VR settings menu
        "voucher delete" to Icons.Rounded.DeleteSweep,
        "installment delete" to Icons.Rounded.EventBusy,
        "voucher date change" to Icons.Rounded.EditCalendar,
        "recycle bin" to Icons.Rounded.RestoreFromTrash,
        "history" to Icons.Rounded.History,
        "log changes" to Icons.Rounded.ManageHistory,
        "report mismatch" to Icons.Rounded.ReportProblem,
        // Hotel menu
        "dashboard" to Icons.Rounded.SpaceDashboard,
        "bookings" to Icons.Rounded.BookOnline,
        "hall booking" to Icons.Rounded.MeetingRoom,
        "calendar" to Icons.Rounded.CalendarMonth,
        "housekeeping" to Icons.Rounded.CleaningServices,
        "amenity issue" to Icons.Rounded.RoomService,
        "payment entry" to Icons.Rounded.Outbox,
        "received entry" to Icons.Rounded.MoveToInbox,
        "reports" to Icons.Rounded.Assessment,
        "rooms & seats setup" to Icons.Rounded.Bed,
        // Assets menu
        "categories" to Icons.Rounded.Category,
        "items" to Icons.Rounded.Inventory2,
        "under construction" to Icons.Rounded.Construction,
        "depreciation" to Icons.AutoMirrored.Rounded.TrendingDown,
        "schedule" to Icons.Rounded.Schedule,
        "handovers" to Icons.Rounded.Handshake,
        "verification" to Icons.Rounded.FactCheck,
        // Product tracking menu
        "tracking" to Icons.Rounded.TrackChanges,
        "statement" to Icons.Rounded.Description,
        "receivable & payable" to Icons.Rounded.SwapVert,
    )

    private val table: List<Pair<List<String>, ImageVector>> = listOf(
        // Checked first: these titles also carry "sales"/"trail" words that would
        // otherwise pick a less telling glyph.
        listOf("referrer", "referer") to Icons.Rounded.Handshake,
        listOf("audit") to Icons.Rounded.Policy,
        listOf("software") to Icons.Rounded.Computer,
        listOf("housekeeping") to Icons.Rounded.CleaningServices,
        listOf("average price", "price") to Icons.Rounded.PriceChange,
        // The three profit statements, each its own glyph.
        listOf("product profit") to Icons.Rounded.QueryStats,
        listOf("invoice wise profit", "invoice profit") to Icons.Rounded.PriceCheck,
        listOf("profit loss", "profit & loss", "profit and loss") to Icons.AutoMirrored.Rounded.TrendingUp,
        // The two returns get glyphs of their own: goods coming back from a buyer,
        // and goods going back to a supplier.
        listOf("sales return", "sale return") to Icons.AutoMirrored.Rounded.AssignmentReturn,
        listOf("purchase return") to Icons.Rounded.RemoveShoppingCart,
        listOf("return") to Icons.Rounded.Replay,
        // Stock coming in and going out, both directions at once.
        listOf("in out", "in-out") to Icons.Rounded.ImportExport,
        listOf("profit", "loss") to Icons.Rounded.Insights,
        listOf("trial balance details") to Icons.AutoMirrored.Rounded.FormatListBulleted,
        listOf("trial balance") to Icons.Rounded.Balance,
        listOf("balance sheet", "account") to Icons.Rounded.AccountBalanceWallet,
        listOf("cash") to Icons.Rounded.Payments,
        listOf("bank") to Icons.Rounded.AccountBalance,
        listOf("ledger") to Icons.Rounded.MenuBook,
        listOf("loan", "subscription") to Icons.Rounded.CreditCard,
        listOf("salary", "payroll", "wage", "advance") to Icons.Rounded.Paid,
        listOf("attendance", "leave", "overtime", "holiday", "shift") to Icons.Rounded.EventAvailable,
        listOf("employee", "staff") to Icons.Rounded.Badge,
        listOf("department", "grade", "designation", "structure") to Icons.Rounded.Groups,
        listOf("customer", "supplier", "member", "buyer", "reseller", "party") to Icons.Rounded.People,
        listOf("role", "permission") to Icons.Rounded.AdminPanelSettings,
        listOf("user", "profile") to Icons.Rounded.Person,
        listOf("sms") to Icons.Rounded.Sms,
        listOf("print", "label", "barcode") to Icons.Rounded.Print,
        listOf("purchase") to Icons.Rounded.ShoppingCart,
        listOf("sale", "sell") to Icons.Rounded.PointOfSale,
        listOf("invoice", "voucher", "receipt", "bill") to Icons.Rounded.Receipt,
        listOf("delivery", "order") to Icons.Rounded.LocalShipping,
        listOf("transfer") to Icons.Rounded.SwapHoriz,
        listOf("production", "recipe", "material") to Icons.Rounded.Factory,
        listOf("stock", "inventory", "warehouse") to Icons.Rounded.Inventory,
        listOf("product", "item", "brand", "category") to Icons.Rounded.Category,
        listOf("room", "booking", "hotel", "check-in", "guest") to Icons.Rounded.Hotel,
        listOf("fitting", "handover") to Icons.Rounded.HomeWork,
        listOf("location", "area") to Icons.Rounded.Place,
        listOf("building") to Icons.Rounded.Domain,
        listOf("floor") to Icons.Rounded.Layers,
        listOf("layout") to Icons.Rounded.Dashboard,
        listOf("charge") to Icons.Rounded.Bolt,
        listOf("unit", "project", "flat", "plot", "real estate") to Icons.Rounded.Apartment,
        listOf("asset", "depreciation", "cwip") to Icons.Rounded.Business,
        listOf("labour", "worker") to Icons.Rounded.Engineering,
        listOf("expense", "cost") to Icons.Rounded.RequestQuote,
        listOf("income", "receivable", "due", "installment", "collection") to Icons.Rounded.Savings,
        listOf("scheme", "discount", "offer", "free") to Icons.Rounded.LocalOffer,
        listOf("expiry", "expired") to Icons.Rounded.EventBusy,
        listOf("approval", "verification", "verify") to Icons.Rounded.Verified,
        listOf("requisition", "request") to Icons.Rounded.Assignment,
        listOf("upload", "import", "backup") to Icons.Rounded.CloudUpload,
        listOf("notification", "message") to Icons.Rounded.Notifications,
        listOf("history", "log") to Icons.Rounded.History,
        listOf("video", "tutorial") to Icons.Rounded.VideoLibrary,
        listOf("website", "template") to Icons.Rounded.Web,
        listOf("branch") to Icons.Rounded.Store,
        listOf("company", "business") to Icons.Rounded.Domain,
        listOf("chart", "analytics", "comparison") to Icons.Rounded.PieChart,
        listOf("total") to Icons.Rounded.Functions,
        listOf("report", "statement", "summary", "register", "list") to Icons.Rounded.Assessment,
        listOf("setting", "setup", "config", "menu", "system") to Icons.Rounded.Settings,
    )

    fun forTitle(title: String): ImageVector? {
        val t = title.lowercase()
        exact[t.trim()]?.let { return it }
        return table.firstOrNull { (keys, _) -> keys.any { it in t } }?.second
    }
}
