package com.example.cashbookbd.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.NavigationLabels
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.invoice.InvoiceMenu
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.navigation.quickEntryRoute
import com.example.cashbookbd.report.ReportConfig
import com.example.cashbookbd.report.ReportMenu
import com.example.cashbookbd.session.Permissions
import com.example.cashbookbd.transaction.TransactionItem
import com.example.cashbookbd.transaction.TransactionMenu
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.MenuListRow
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.components.VoucherViewDialog
import com.example.cashbookbd.ui.invoice.CurrentBranchCache
import com.example.cashbookbd.ui.invoice.TilesBranch

/** One screen the search can open: the web's GlobalSearchItem (title, group, keywords). */
private data class SearchTarget(
    val key: String,
    val title: String,
    val group: String,
    val keywords: List<String> = emptyList(),
    val open: () -> Unit,
)

// web GlobalSearch.tsx RESULT_LIMIT / VOUCHER_NO_PATTERN / QUICK_ACTION_TITLES.
private const val RESULT_LIMIT = 10
private val VOUCHER_NO = Regex("""^\d+-[\w-]+$""")
private val QUICK_KEYS = listOf(
    "invoice:sales", "invoice:purchase", "txn:cashReceived", "txn:cashPayment",
    "customer:add", "product:add", "report:ledger", "report:cashbook", "report:productStock",
)
// web QUICK_ACTION_LABELS: the quick list names a few entries as actions.
private val QUICK_LABELS = mapOf(
    "invoice:sales" to "New Sale",
    "invoice:purchase" to "New Purchase",
    "txn:cashReceived" to "Cash Receive",
    "txn:cashPayment" to "Cash Payment",
    "customer:add" to "New Customer",
    "product:add" to "New Product",
)

/**
 * The web header's Global Search (components/Header/GlobalSearch.tsx): type a
 * screen's name to open it, or a voucher number ("2-1234") to open that
 * voucher. With nothing typed it lists the quick actions.
 *
 * Every entry follows its own menu's rule (TransactionMenu / InvoiceMenu /
 * ReportMenu.visible), so search never offers a screen the menu hides
 * (web canShowItem). [openReport] / [openTransaction] let the caller route the
 * entries that have a native screen the way their home screens do; without
 * them the generic report / transaction route is used.
 */
@Composable
fun GlobalSearchScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    openReport: ((ReportConfig) -> Unit)? = null,
    openTransaction: ((TransactionItem) -> Unit)? = null,
) {
    val context = LocalContext.current
    val session by remember { ServiceLocator.provideSessionManager(context) }
        .state.collectAsStateWithLifecycle()
    var branchInfo by remember { mutableStateOf(CurrentBranchCache.value) }
    androidx.compose.runtime.LaunchedEffect(session.settings?.branchId) {
        branchInfo = CurrentBranchCache.load(ServiceLocator.provideWebApi(context.applicationContext))
    }
    val isTiles = TilesBranch.isTiles(session.settings, branchInfo)
    var query by rememberSaveable { mutableStateOf("") }
    var voucher by rememberSaveable { mutableStateOf<String?>(null) }

    fun go(route: String) = navController.navigate(route)

    val targets = remember(session.permissions, session.settings, isTiles) {
        buildList {
            add(SearchTarget("dashboard", "Dashboard", "Dashboard", listOf("home")) { go(Routes.HOME) })
            add(SearchTarget("profile", "Profile", "Account") { go(Routes.PROFILE) })
            TransactionMenu.visible(session.permissions, session.settings).forEach { item ->
                add(
                    SearchTarget("txn:${item.key}", item.title, "Transaction") {
                        openTransaction?.invoke(item) ?: go(quickEntryRoute(item.key, isTiles))
                    },
                )
            }
            InvoiceMenu.visible(
                session.permissions,
                businessTypeId = session.settings?.businessTypeId,
                deductStockOnDelivery = session.settings?.deductStockOnDelivery == true,
                settings = session.settings,
            ).forEach { item ->
                add(SearchTarget("invoice:${item.key}", item.title, "Invoice") { go(quickEntryRoute(item.key, isTiles)) })
            }
            if (Permissions.hasAny(session.permissions, listOf("cs.view"))) {
                add(SearchTarget("customer:list", "Customer & Supplier", "Customer & Supplier") { go(Routes.CUSTOMERS) })
                add(SearchTarget("customer:add", "Add Customer & Supplier", "Customer & Supplier", listOf("new customer")) { go(Routes.CUSTOMER_ADD) })
            }
            if (Permissions.hasAny(session.permissions, listOf("products.view"))) {
                add(SearchTarget("product:add", "Add Product", "Products", listOf("new product", "create product")) { go(Routes.PRODUCT_ADD) })
            }
            ReportMenu.visible(session.permissions).forEach { report ->
                add(
                    SearchTarget("report:${report.key}", report.title, "Reports") {
                        openReport?.invoke(report) ?: go(Routes.reportView(report.key))
                    },
                )
            }
        }
    }

    val text = query.trim()
    val isVoucher = VOUCHER_NO.matches(text)
    val results = if (text.isEmpty()) {
        QUICK_KEYS.mapNotNull { k -> targets.firstOrNull { it.key == k } }
    } else {
        // match-sorter's order, roughly: title starts with it, then a word of
        // it does, then it is anywhere (title, Bangla title, group, keywords).
        val needle = text.lowercase()
        fun haystack(t: SearchTarget) = listOf(t.title, NavigationLabels.of(t.title), t.group, NavigationLabels.of(t.group)) + t.keywords
        targets.mapNotNull { t ->
            val names = listOf(t.title, NavigationLabels.of(t.title)).map { it.lowercase() }
            val rank = when {
                names.any { it == needle } -> 0
                names.any { it.startsWith(needle) } -> 1
                names.any { n -> n.split(' ').any { it.startsWith(needle) } } -> 2
                haystack(t).any { it.lowercase().contains(needle) } -> 3
                else -> null
            }
            rank?.let { it to t }
        }.sortedBy { it.first }.map { it.second }
    }.take(RESULT_LIMIT)

    fun submit() {
        when {
            isVoucher -> voucher = text
            else -> results.firstOrNull()?.open?.invoke()
        }
    }

    AuthenticatedShell(
        title = "Search",
        currentRoute = ROUTE_GLOBAL_SEARCH,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item(key = "box") {
                AppTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = "Search or quick action",
                    modifier = Modifier.fillMaxWidth(),
                    imeAction = androidx.compose.ui.text.input.ImeAction.Search,
                    keyboardActions = KeyboardActions(onSearch = { submit() }, onDone = { submit() }),
                )
            }
            if (isVoucher) {
                item(key = "voucher") {
                    PrimaryButton(
                        text = "Open voucher $text",
                        onClick = { voucher = text },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            item(key = "heading") {
                Text(
                    if (text.isEmpty()) "Quick actions" else "Screens",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (results.isEmpty() && !isVoucher) {
                item(key = "none") {
                    Text(
                        "No match found.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(results, key = { it.key }) { t ->
                MenuListRow(
                    title = if (text.isEmpty()) QUICK_LABELS[t.key] ?: t.title else t.title,
                    subtitle = t.group,
                    onClick = t.open,
                )
            }
        }
    }

    voucher?.let { no -> VoucherViewDialog(voucherNo = no, onDismiss = { voucher = null }) }
}

/** The route to wire for this screen (navigation is lead-owned). */
const val ROUTE_GLOBAL_SEARCH = "search/global"
