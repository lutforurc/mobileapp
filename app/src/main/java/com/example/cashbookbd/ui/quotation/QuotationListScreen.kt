package com.example.cashbookbd.ui.quotation

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import com.example.cashbookbd.ui.components.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jLong
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jRows
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.quotation.QuotationMenu
import com.example.cashbookbd.session.Permissions
import com.example.cashbookbd.ui.common.ReloadOnResume
import com.example.cashbookbd.ui.components.AppDateField
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.MenuListRow
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SearchableLedgerDropdown
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.SectionMenuList
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.LogoutOnExpiry
import com.example.cashbookbd.ui.reports.ReportColWidth
import com.example.cashbookbd.ui.reports.ReportColumn
import com.example.cashbookbd.ui.reports.ReportError
import com.example.cashbookbd.ui.reports.ReportLoading
import com.example.cashbookbd.ui.reports.ReportTable
import com.example.cashbookbd.ui.reports.ReportTableCell
import com.example.cashbookbd.ui.reports.SnackOnMessage
import com.example.cashbookbd.ui.reports.cellText
import com.example.cashbookbd.ui.reports.kitMoneyDash
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonObject
import kotlinx.coroutines.launch

// ---- Home ---------------------------------------------------------------------

/** The Quotation section's menu, in the web sidebar's order and dividers. */
@Composable
fun QuotationHomeScreen(navController: NavHostController, onLogout: () -> Unit) {
    val context = LocalContext.current
    val session by remember { ServiceLocator.provideSessionManager(context) }.state.collectAsStateWithLifecycle()
    // The user's own inside-the-menu arrangement (the web's sidebar-sub).
    val menuPrefs = remember { ServiceLocator.provideMenuPreferencesRepository(context) }
    val subPrefs by menuPrefs.subState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { menuPrefs.refreshSub() }
    val items = com.example.cashbookbd.navigation.WebMenuIds.arrange(
        "quotation", QuotationMenu.visible(session.permissions), subPrefs,
    ) { it.key }

    AuthenticatedShell(title = "Quotation", currentRoute = QuotationMenu.ROUTE_HOME, navController = navController, onLogout = onLogout) {
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = "You don't have access to any quotation screen.",
                    color = MaterialTheme.appColors.textOnScreenMuted,
                    textAlign = TextAlign.Center,
                )
            }
            return@AuthenticatedShell
        }
        SectionMenuList(
            menuId = "quotation",
            items = items,
            keyOf = { it.key },
            arranged = com.example.cashbookbd.navigation.WebMenuIds.isArranged("quotation", subPrefs),
        ) { item ->
            MenuListRow(title = item.title, onClick = { navController.navigate(item.route) })
        }
    }
}

// ---- List ---------------------------------------------------------------------

/** The status tabs → the list's `status` filter (web QuotationList TABS). Expired is computed server-side. */
private val TABS = listOf(
    "" to "All", "1" to "Draft", "2" to "Sent", "3" to "Accepted", "7" to "Partly Invoiced",
    "5" to "Converted", "expired" to "Expired", "4" to "Rejected",
)

private const val PER_PAGE = 20

private data class Page(val rows: List<JsonObject>, val lastPage: Int, val total: Int)

/** Quotation List: every quotation of the branch, latest revision only (web QuotationList). */
@Composable
fun QuotationListScreen(navController: NavHostController, onLogout: () -> Unit) {
    val context = LocalContext.current
    val api = remember { ServiceLocator.provideWebApi(context) }
    val ledgers = remember { ServiceLocator.provideLedgerRepository(context) }
    val session by remember { ServiceLocator.provideSessionManager(context) }.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var tab by remember { mutableStateOf("") }
    var from by remember { mutableStateOf<SimpleDate?>(null) }
    var to by remember { mutableStateOf<SimpleDate?>(null) }
    var customer by remember { mutableStateOf<LedgerDropdownItem?>(null) }
    var search by remember { mutableStateOf("") }
    var page by remember { mutableIntStateOf(1) }
    var result by remember { mutableStateOf<Page?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var expired by remember { mutableStateOf(false) }
    LogoutOnExpiry(expired, { expired = false }, onLogout)
    SnackOnMessage(message, snackbar) { message = null }

    fun load(nextPage: Int = page) {
        loading = true
        scope.launch {
            val params = buildMap {
                if (tab.isNotEmpty()) put("status", tab)
                from?.let { put("from", it.toApi()) }
                to?.let { put("to", it.toApi()) }
                customer?.let { put("customer_id", it.id.toString()) }
                search.trim().takeIf { it.isNotEmpty() }?.let { put("search", it) }
                put("page", nextPage.toString())
                put("per_page", PER_PAGE.toString())
                put("latest_only", "1")
            }
            when (val r = api.get("quotation/list", params)) {
                is Resource.Success -> {
                    val p = r.data.jPayload()
                    result = Page(r.data.jRows(), p.jInt("last_page") ?: 1, p.jInt("total") ?: 0)
                    page = nextPage
                    error = null
                }
                is Resource.Error -> { error = r.message; expired = r.isUnauthorized }
                Resource.Loading -> Unit
            }
            loading = false
        }
    }
    LaunchedEffect(tab) { load(1) }
    // Back from a form or view: the row may have changed.
    ReloadOnResume { load() }

    val end = TextAlign.End
    val columns = listOf(
        ReportColumn<JsonObject>("QUOTATION NO.", ReportColWidth.Fixed(130.dp)) { r, _ ->
            ReportTableCell.Slot {
                LinkButton(text = quotationRef(r), onClick = { r.jLong("id")?.let { navController.navigate(QuotationMenu.view(it)) } })
            }
        },
        ReportColumn<JsonObject>("DATE", ReportColWidth.Fixed(90.dp)) { r, _ -> cellText(qDmy(r.jStr("quotation_date"))) },
        ReportColumn<JsonObject>("CUSTOMER / PROSPECT", ReportColWidth.Fixed(170.dp)) { r, _ ->
            val name = r.jStr("customer_name").ifBlank { r.jStr("prospect_name") }.ifBlank { "-" }
            val prospect = r.jLong("customer_id") == null && r.jStr("prospect_name").isNotBlank()
            val sub = if (prospect) "Prospect" + r.jStr("prospect_mobile").let { if (it.isBlank()) "" else " · $it" } else ""
            cellText(if (sub.isEmpty()) name else "$name\n$sub", maxLines = 2)
        },
        ReportColumn<JsonObject>("VALID UNTIL", ReportColWidth.Fixed(110.dp)) { r, _ ->
            ReportTableCell.Slot {
                Column {
                    Text(qDmy(r.jStr("valid_until")), style = MaterialTheme.typography.bodySmall)
                    if (r.jBool("is_expired")) ExpiredChip()
                }
            }
        },
        ReportColumn<JsonObject>("TOTAL", ReportColWidth.Fixed(100.dp), end) { r, _ -> cellText(kitMoneyDash(r.jNum("total")), bold = true) },
        ReportColumn<JsonObject>("STATUS", ReportColWidth.Fixed(120.dp)) { r, _ ->
            ReportTableCell.Slot { QuotationStatusChip(r.jInt("status") ?: 1) }
        },
        ReportColumn<JsonObject>("INVOICE", ReportColWidth.Fixed(80.dp)) { r, _ -> cellText(if (r.jBool("invoiced")) "Invoiced" else "-") },
        ReportColumn<JsonObject>("ACTIONS", ReportColWidth.Fixed(350.dp)) { r, _ ->
            ReportTableCell.Slot {
                QuotationActions(
                    row = r,
                    navController = navController,
                    onMessage = { message = it },
                    onExpired = { expired = true },
                    onChanged = { load() },
                    compact = true,
                )
            }
        },
    )

    AuthenticatedShell(title = "Quotation List", currentRoute = QuotationMenu.ROUTE_HOME, navController = navController, onLogout = onLogout) {
        Box(Modifier.fillMaxSize()) {
            val rows = result?.rows.orEmpty()
            ReportTable(
                columns = columns,
                data = rows,
                rowKey = { r, i -> r.jLong("id") ?: i.toLong() },
                noDataMessage = "No quotation found.",
                showTable = result != null,
                reloading = loading && result != null,
                above = {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TABS.forEach { (value, label) ->
                                FilterChip(selected = tab == value, onClick = { tab = value }, label = { Text(label) })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppDateField("From", from, { from = it }, Modifier.weight(1f))
                            AppDateField("To", to, { to = it }, Modifier.weight(1f))
                        }
                        if (from != null || to != null) LinkButton(text = "Clear dates", onClick = { from = null; to = null })
                        SearchableLedgerDropdown(
                            selectedLedger = customer,
                            onLedgerSelected = { customer = it },
                            searchLedgers = { q -> ledgers.searchLedgers(q, "3") },
                            label = "Customer",
                            placeholder = "All customers",
                            onCleared = { customer = null },
                        )
                        AppTextField(
                            value = search,
                            onValueChange = { search = it },
                            label = "Search",
                            caption = "Quotation no., name or mobile",
                            imeAction = ImeAction.Search,
                            keyboardActions = KeyboardActions(onSearch = { load(1) }),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryButton(text = "Search", onClick = { load(1) }, isLoading = loading, modifier = Modifier.weight(1f))
                            if (Permissions.has(session.permissions, QuotationMenu.PERM_CREATE)) {
                                SecondaryButton(text = "New Quotation", onClick = { navController.navigate(QuotationMenu.ROUTE_NEW) }, modifier = Modifier.weight(1f))
                            }
                        }
                        // Closes the filter block until the rows are in, as the quotation reports do (owner, 2026-12-07).
                        if (result == null) HorizontalDivider()
                        when {
                            error != null && result == null -> ReportError(error!!, { load(1) })
                            result == null -> ReportLoading()
                        }
                    }
                },
                below = {
                    val r = result
                    if (r != null && r.lastPage > 1) {
                        Row(
                            Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LinkButton(text = "Previous", enabled = page > 1 && !loading, onClick = { load(page - 1) })
                            Text(
                                "Page $page of ${r.lastPage} | ${r.total} quotation(s)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.appColors.textOnScreen,
                            )
                            LinkButton(text = "Next", enabled = page < r.lastPage && !loading, onClick = { load(page + 1) })
                        }
                    }
                },
            )
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }
}
