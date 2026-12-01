package com.example.cashbookbd.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * The Modern Menu tile's glyph, picked from the submenu's English title.
 *
 * About 200 submenus have no icon of their own, so the first keyword found in
 * the title decides. Order matters: the subject wins over the kind, so
 * "Sales Return" is a return and "Bank Book" is a bank. A wrong glyph is a
 * one-line fix in [table]. When nothing matches, the result is null and the
 * tile shows the title's first letter instead.
 */
object MenuIcons {

    private val table: List<Pair<List<String>, ImageVector>> = listOf(
        // Checked first: these titles also carry "sales"/"trail" words that would
        // otherwise pick a less telling glyph.
        listOf("referrer", "referer") to Icons.Filled.Handshake,
        listOf("audit") to Icons.Filled.Policy,
        listOf("software") to Icons.Filled.Computer,
        listOf("housekeeping") to Icons.Filled.CleaningServices,
        listOf("average price", "price") to Icons.Filled.PriceChange,
        // The three profit statements, each its own glyph.
        listOf("product profit") to Icons.Filled.QueryStats,
        listOf("invoice wise profit", "invoice profit") to Icons.Filled.PriceCheck,
        listOf("profit loss", "profit & loss", "profit and loss") to Icons.AutoMirrored.Filled.TrendingUp,
        // The two returns get glyphs of their own: goods coming back from a buyer,
        // and goods going back to a supplier.
        listOf("sales return", "sale return") to Icons.AutoMirrored.Filled.AssignmentReturn,
        listOf("purchase return") to Icons.Filled.RemoveShoppingCart,
        listOf("return") to Icons.Filled.Replay,
        // Stock coming in and going out, both directions at once.
        listOf("in out", "in-out") to Icons.Filled.ImportExport,
        listOf("profit", "loss") to Icons.Filled.Insights,
        listOf("trial balance details") to Icons.AutoMirrored.Filled.FormatListBulleted,
        listOf("trial balance") to Icons.Filled.Balance,
        listOf("balance sheet", "account") to Icons.Filled.AccountBalanceWallet,
        listOf("cash") to Icons.Filled.Payments,
        listOf("bank") to Icons.Filled.AccountBalance,
        listOf("ledger") to Icons.Filled.MenuBook,
        listOf("loan", "subscription") to Icons.Filled.CreditCard,
        listOf("salary", "payroll", "wage", "advance") to Icons.Filled.Paid,
        listOf("attendance", "leave", "overtime", "holiday", "shift") to Icons.Filled.EventAvailable,
        listOf("employee", "staff") to Icons.Filled.Badge,
        listOf("department", "grade", "designation", "structure") to Icons.Filled.Groups,
        listOf("customer", "supplier", "member", "buyer", "reseller", "party") to Icons.Filled.People,
        listOf("role", "permission") to Icons.Filled.AdminPanelSettings,
        listOf("user", "profile") to Icons.Filled.Person,
        listOf("sms") to Icons.Filled.Sms,
        listOf("print", "label", "barcode") to Icons.Filled.Print,
        listOf("purchase") to Icons.Filled.ShoppingCart,
        listOf("sale", "sell") to Icons.Filled.PointOfSale,
        listOf("invoice", "voucher", "receipt", "bill") to Icons.Filled.Receipt,
        listOf("delivery", "order") to Icons.Filled.LocalShipping,
        listOf("transfer") to Icons.Filled.SwapHoriz,
        listOf("production", "recipe", "material") to Icons.Filled.Factory,
        listOf("stock", "inventory", "warehouse") to Icons.Filled.Inventory,
        listOf("product", "item", "brand", "category") to Icons.Filled.Category,
        listOf("room", "booking", "hotel", "check-in", "guest") to Icons.Filled.Hotel,
        listOf("fitting", "handover") to Icons.Filled.HomeWork,
        listOf("location", "area") to Icons.Filled.Place,
        listOf("building") to Icons.Filled.Domain,
        listOf("floor") to Icons.Filled.Layers,
        listOf("layout") to Icons.Filled.Dashboard,
        listOf("charge") to Icons.Filled.Bolt,
        listOf("unit", "project", "flat", "plot", "real estate") to Icons.Filled.Apartment,
        listOf("asset", "depreciation", "cwip") to Icons.Filled.Business,
        listOf("labour", "worker") to Icons.Filled.Engineering,
        listOf("expense", "cost") to Icons.Filled.RequestQuote,
        listOf("income", "receivable", "due", "installment", "collection") to Icons.Filled.Savings,
        listOf("scheme", "discount", "offer", "free") to Icons.Filled.LocalOffer,
        listOf("expiry", "expired") to Icons.Filled.EventBusy,
        listOf("approval", "verification", "verify") to Icons.Filled.Verified,
        listOf("requisition", "request") to Icons.Filled.Assignment,
        listOf("upload", "import", "backup") to Icons.Filled.CloudUpload,
        listOf("notification", "message") to Icons.Filled.Notifications,
        listOf("history", "log") to Icons.Filled.History,
        listOf("video", "tutorial") to Icons.Filled.VideoLibrary,
        listOf("website", "template") to Icons.Filled.Web,
        listOf("branch") to Icons.Filled.Store,
        listOf("company", "business") to Icons.Filled.Domain,
        listOf("chart", "analytics", "comparison") to Icons.Filled.PieChart,
        listOf("total") to Icons.Filled.Functions,
        listOf("report", "statement", "summary", "register", "list") to Icons.Filled.Assessment,
        listOf("setting", "setup", "config", "menu", "system") to Icons.Filled.Settings,
    )

    fun forTitle(title: String): ImageVector? {
        val t = title.lowercase()
        return table.firstOrNull { (keys, _) -> keys.any { it in t } }?.second
    }
}
