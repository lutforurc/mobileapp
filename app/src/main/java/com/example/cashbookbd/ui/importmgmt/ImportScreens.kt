package com.example.cashbookbd.ui.importmgmt

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jArr
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jLong
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jNumOrNull
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jRows
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.importmgmt.ImportItem
import com.example.cashbookbd.importmgmt.ImportMenu
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.KpiTile
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.components.MenuListRow
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SearchableLedgerDropdown
import com.example.cashbookbd.ui.components.SectionMenuList
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.DateRangeFields
import com.example.cashbookbd.ui.reports.LogoutOnExpiry
import com.example.cashbookbd.ui.reports.ReportColWidth
import com.example.cashbookbd.ui.reports.ReportColumn
import com.example.cashbookbd.ui.reports.ReportError
import com.example.cashbookbd.ui.reports.ReportFooterCell
import com.example.cashbookbd.ui.reports.ReportLoading
import com.example.cashbookbd.ui.reports.ReportNote
import com.example.cashbookbd.ui.reports.ReportTable
import com.example.cashbookbd.ui.reports.SnackOnMessage
import com.example.cashbookbd.ui.reports.cellText
import com.example.cashbookbd.ui.reports.kitMoneyDash
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonArray
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import kotlinx.coroutines.launch
import kotlin.math.abs

/*
 * Import Management (web 62b0b2a3). The section's home, its Dashboard and
 * Settings, and the two reports the generic engine cannot draw (the Landed
 * Cost Sheet's per-cost-type columns, Estimate vs Actual's two tables). Lists
 * and the other five reports ride AppLists / ReportConfig.
 *
 * Every endpoint is a foundData answer and refuses with success:false (403
 * when the branch's Import Module is off); WebApi turns those into messages.
 */

private fun dmy(value: String): String = SimpleDate.fromApi(value.take(10))?.toDisplay() ?: value.ifBlank { "-" }

private fun status(code: String): String = ImportMenu.STATUS_LABELS[code] ?: code.ifBlank { "-" }

private fun count(v: Double): String = if (v == 0.0) "-" else v.toLong().toString()

/** A plain number the web prints with its own places (rates, percents); 0 → "-". */
private fun plain(v: Double?): String = when {
    v == null || v == 0.0 -> "-"
    v == v.toLong().toDouble() -> v.toLong().toString()
    else -> v.toString()
}

/** One GET → its payload, with the lapsed-session flag lifted out for LogoutOnExpiry. */
private class Loader {
    var result by mutableStateOf<Resource<JsonObject>?>(null)
    var expired by mutableStateOf(false)

    suspend fun load(fetch: suspend () -> Resource<JsonObject>) {
        result = Resource.Loading
        val r = fetch()
        if (r is Resource.Error && r.isUnauthorized) expired = true
        result = r
    }
}

@Composable
private fun LoadedBody(loader: Loader, onRetry: () -> Unit, onLogout: () -> Unit, content: @Composable (JsonObject) -> Unit) {
    LogoutOnExpiry(loader.expired, { loader.expired = false }, onLogout)
    when (val r = loader.result) {
        null -> Unit
        Resource.Loading -> ReportLoading()
        is Resource.Error -> ReportError(r.message, onRetry)
        is Resource.Success -> content(r.data)
    }
}

// ---- Home ---------------------------------------------------------------------

@Composable
fun ImportHomeScreen(navController: NavHostController, onLogout: () -> Unit) {
    val context = LocalContext.current
    val sessionManager = remember { ServiceLocator.provideSessionManager(context) }
    val session by sessionManager.state.collectAsStateWithLifecycle()
    val items = ImportMenu.visible(session.permissions)

    AuthenticatedShell(title = "Import", currentRoute = ImportMenu.ROUTE_HOME, navController = navController, onLogout = onLogout) {
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = "You don't have access to any import screen.",
                    color = MaterialTheme.appColors.textOnScreenMuted,
                    textAlign = TextAlign.Center,
                )
            }
            return@AuthenticatedShell
        }
        SectionMenuList(menuId = "import", items = items, keyOf = { it.key }, arranged = false) { item ->
            MenuListRow(title = item.title, onClick = { navController.navigate(routeOf(item)) })
        }
    }
}

private fun routeOf(item: ImportItem): String = when (item.key) {
    ImportMenu.DASHBOARD_KEY -> ImportMenu.ROUTE_DASHBOARD
    ImportMenu.FILES_KEY, ImportMenu.HS_CODES_KEY -> Routes.appListView(item.key)
    ImportMenu.SETTINGS_KEY -> ImportMenu.ROUTE_SETTINGS
    ImportMenu.LANDED_COST_KEY -> ImportMenu.ROUTE_LANDED_COST
    ImportMenu.ESTIMATE_KEY -> ImportMenu.ROUTE_ESTIMATE
    else -> Routes.reportView(item.key) // the five generic reports
}

// ---- Dashboard -------------------------------------------------------------------

private val TILES = listOf(
    Triple("open_files", "Open files", "not yet posted or closed"),
    Triple("in_transit_bdt", "Goods in transit", "BDT value of shipped files"),
    Triple("arriving_7d", "Arriving in 7 days", "shipments by ETA, not yet arrived"),
    Triple("lc_expiring_15d", "LC expiring in 15 days", "open files"),
    Triple("demurrage_risk", "Demurrage risk", "free time ends within 3 days or has passed"),
    Triple("docs_missing", "Papers missing", "files short of a checklist paper"),
    Triple("foreign_payable_bdt", "Foreign payable", "due at file rate, files not closed"),
)
private val MONEY_TILES = setOf("in_transit_bdt", "foreign_payable_bdt")
private val WARN_TILES = setOf("lc_expiring_15d", "demurrage_risk", "docs_missing")

/** The web's importAlertText, in its English words. */
internal fun importAlertText(type: String, daysLeft: Int?, message: String): String {
    if (type == "missing_docs") return "Papers missing for this stage"
    if (daysLeft == null) return message.ifBlank { type }
    val n = abs(daysLeft)
    val d = if (n == 1) "day" else "days"
    return if (daysLeft < 0) when (type) {
        "lc_expiry" -> "LC expired $n $d ago"
        "last_shipment" -> "Last shipment date passed $n $d ago, nothing shipped"
        "eta" -> "Shipment $n $d late"
        "free_time" -> "Free time ended $n $d ago"
        "payment_due" -> "Payment overdue by $n $d"
        else -> message.ifBlank { type }
    } else when (type) {
        "lc_expiry" -> "LC expires in $n $d"
        "last_shipment" -> "Last shipment date in $n $d, nothing shipped yet"
        "eta" -> "Shipment due in $n $d"
        "free_time" -> "Free time ends in $n $d"
        "payment_due" -> "Payment due in $n $d"
        else -> message.ifBlank { type }
    }
}

@Composable
fun ImportDashboardScreen(navController: NavHostController, onLogout: () -> Unit) {
    val context = LocalContext.current
    val api = remember { ServiceLocator.provideWebApi(context) }
    val loader = remember { Loader() }
    val scope = rememberCoroutineScope()
    val refresh: () -> Unit = { scope.launch { loader.load { api.get("import/dashboard") } } }
    LaunchedEffect(Unit) { refresh() }

    AuthenticatedShell(title = "Import Dashboard", currentRoute = ImportMenu.ROUTE_DASHBOARD, navController = navController, onLogout = onLogout) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PrimaryButton(text = "Refresh", onClick = refresh, isLoading = loader.result is Resource.Loading, modifier = Modifier.fillMaxWidth())
            LoadedBody(loader, refresh, onLogout) { body ->
                val data = body.jPayload()
                val tiles = data.jObj("tiles") ?: JsonObject()
                TILES.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { (key, label, hint) ->
                            val v = tiles.jNum(key)
                            KpiTile(
                                label = label,
                                value = if (key in MONEY_TILES) kitMoneyDash(v) else count(v),
                                caption = hint,
                                accent = if (key in WARN_TILES && v > 0) MaterialTheme.appColors.danger else null,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }

                SectionTitle("Files by Stage", "last 365 days")
                ReportTable(
                    columns = listOf(
                        ReportColumn<JsonObject>("STAGE", ReportColWidth.Weight(1.2f)) { r, _ -> cellText(status(r.jStr("status"))) },
                        ReportColumn<JsonObject>("FILES", ReportColWidth.Weight(0.6f), TextAlign.End) { r, _ -> cellText(count(r.jNum("count")), bold = true) },
                        ReportColumn<JsonObject>("VALUE (BDT)", ReportColWidth.Weight(1.2f), TextAlign.End) { r, _ -> cellText(kitMoneyDash(r.jNum("total_bdt"))) },
                    ),
                    data = data.jObjs("pipeline"),
                    scrollable = false,
                )

                val alerts = data.jObjs("alerts")
                SectionTitle("Alerts", alerts.size.toString())
                val danger = MaterialTheme.appColors.danger
                ReportTable(
                    columns = listOf(
                        ReportColumn<JsonObject>("FILE", ReportColWidth.Fixed(110.dp)) { r, _ ->
                            cellText(r.jStr("file_no").ifBlank { "#" + r.jStr("file_id") }, bold = true)
                        },
                        ReportColumn<JsonObject>("ALERT", ReportColWidth.Fixed(240.dp)) { r, _ ->
                            val days = r.jInt("days_left")
                            cellText(
                                importAlertText(r.jStr("type"), days, r.jStr("message")),
                                color = if (days != null && days < 0) danger else Color.Unspecified,
                                maxLines = 3,
                            )
                        },
                        ReportColumn<JsonObject>("DATE", ReportColWidth.Fixed(96.dp), TextAlign.Center) { r, _ -> cellText(dmy(r.jStr("date"))) },
                    ),
                    data = alerts,
                    scrollable = false,
                    noDataMessage = "No alerts",
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String, hint: String) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = AppFontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted)
    }
}

// ---- Settings ----------------------------------------------------------------------

private data class HeadSetting(val key: String, val label: String, val head: LedgerDropdownItem?)

/**
 * Which account head each import posting uses (the server makes the defaults
 * on the first GET). Save posts every row: `{settings:[{setting_key, coa4_id}]}`.
 */
@Composable
fun ImportSettingsScreen(navController: NavHostController, onLogout: () -> Unit) {
    val context = LocalContext.current
    val api = remember { ServiceLocator.provideWebApi(context) }
    val ledgers = remember { ServiceLocator.provideLedgerRepository(context) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var rows by remember { mutableStateOf<List<HeadSetting>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var expired by remember { mutableStateOf(false) }
    LogoutOnExpiry(expired, { expired = false }, onLogout)
    SnackOnMessage(message, snackbar) { message = null }

    val load: () -> Unit = {
        scope.launch {
            error = null
            rows = null
            when (val r = api.get("import/settings")) {
                is Resource.Success -> rows = r.data.jRows().map { o ->
                    HeadSetting(
                        key = o.jStr("setting_key"),
                        label = o.jStr("label").ifBlank { o.jStr("setting_key") },
                        head = o.jLong("coa4_id")?.takeIf { it > 0 }?.let {
                            LedgerDropdownItem(it.toInt(), o.jStr("head_name").ifBlank { "#$it" }, null)
                        },
                    )
                }
                is Resource.Error -> { error = r.message; expired = r.isUnauthorized }
                Resource.Loading -> Unit
            }
        }
    }
    LaunchedEffect(Unit) { load() }

    val save: () -> Unit = {
        val list = rows.orEmpty()
        saving = true
        scope.launch {
            val body = JsonObject().apply {
                add("settings", JsonArray().apply {
                    list.forEach { s ->
                        add(JsonObject().apply {
                            addProperty("setting_key", s.key)
                            if (s.head != null) addProperty("coa4_id", s.head.id) else add("coa4_id", JsonNull.INSTANCE)
                        })
                    }
                })
            }
            when (val r = api.post("import/settings", body)) {
                is Resource.Success -> message = r.data.jStr("message").ifBlank { "Import settings saved." }
                is Resource.Error -> { message = r.message; expired = r.isUnauthorized }
                Resource.Loading -> Unit
            }
            saving = false
        }
    }

    AuthenticatedShell(title = "Import Settings", currentRoute = ImportMenu.ROUTE_HOME, navController = navController, onLogout = onLogout) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "The account head each import posting uses.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.appColors.textOnScreenMuted,
                )
                val list = rows
                when {
                    error != null -> ReportError(error!!, load)
                    list == null -> ReportLoading()
                    list.isEmpty() -> ReportNote("No import setting yet.")
                    else -> {
                        list.forEach { s ->
                            SearchableLedgerDropdown(
                                selectedLedger = s.head,
                                onLedgerSelected = { picked -> rows = list.map { if (it.key == s.key) it.copy(head = picked) else it } },
                                searchLedgers = { q -> ledgers.searchLedgers(q) },
                                label = s.label,
                            )
                        }
                        PrimaryButton(text = "Save", onClick = save, isLoading = saving, enabled = !saving, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }
}

// ---- Landed Cost Sheet --------------------------------------------------------------

/**
 * One file's landed cost, item by item, with each landed cost type's share in
 * its own column (web LandedCostSheet). Opened from the menu (pick a file) or
 * from an Import Files row ([initialFileId]).
 */
@Composable
fun LandedCostSheetScreen(navController: NavHostController, onLogout: () -> Unit, initialFileId: Long? = null, initialFileNo: String = "") {
    val context = LocalContext.current
    val api = remember { ServiceLocator.provideWebApi(context) }
    val loader = remember { Loader() }
    val scope = rememberCoroutineScope()
    var files by remember { mutableStateOf<List<SelectorOption>>(emptyList()) }
    var picked by remember {
        mutableStateOf(initialFileId?.let { SelectorOption(it.toString(), initialFileNo.ifBlank { "#$it" }) })
    }
    val run: () -> Unit = {
        picked?.let { f -> scope.launch { loader.load { api.get("import/report/landed-cost/${f.id}") } } }
    }
    LaunchedEffect(Unit) {
        (api.get("import/file/list") as? Resource.Success)?.data?.jRows()?.let { rows ->
            files = rows.map { r ->
                SelectorOption(r.jStr("id"), listOf(r.jStr("file_no"), r.jStr("supplier_name")).filter { it.isNotBlank() }.joinToString(" · "))
            }
        }
        run()
    }

    AuthenticatedShell(title = "Landed Cost Sheet", currentRoute = ImportMenu.ROUTE_HOME, navController = navController, onLogout = onLogout) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppSelectDropdown(
                label = "Import File",
                options = files,
                selected = picked?.let { p -> files.firstOrNull { it.id == p.id } ?: p },
                onSelected = { picked = it; run() },
                placeholder = "Select a file",
            )
            if (picked == null) ReportNote("Select a file to see its landed cost.")
            LoadedBody(loader, run, onLogout) { body -> LandedCostBody(body.jPayload()) }
        }
    }
}

@Composable
private fun LandedCostBody(data: JsonObject) {
    val file = data.jObj("file") ?: JsonObject()
    val types = data.jArr("cost_types").mapNotNull { it.takeIf { e -> e.isJsonPrimitive }?.asString }
    val items = data.jObjs("items")
    val totals = data.jObj("totals") ?: JsonObject()
    val showStock = items.any { it.jNum("stock_qty") != it.jNum("qty") }
    val currency = file.jStr("currency")

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        listOf(
            "File" to file.jStr("file_no"),
            "Supplier" to file.jStr("supplier_name"),
            "PI" to listOf(file.jStr("pi_no"), dmy(file.jStr("pi_date"))).filter { it.isNotBlank() && it != "-" }.joinToString(" · "),
            "LC" to file.jStr("lc_no"),
            "Status" to status(file.jStr("status")),
            "FX Rate" to "$currency ${plain(file.jNumOrNull("fx_rate"))}",
        ).filter { it.second.isNotBlank() }.forEach { (k, v) ->
            Text("$k: $v", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textOnScreen)
        }
        val basis = when (data.jStr("basis")) {
            "actual" -> "Basis: actual costs, as posted (late costs included)."
            "estimate" -> "Basis: estimated costs. The file is not posted yet, so these figures will change when the actual costs come in."
            "mixed" -> "Basis: mixed. Some cost types are actual, the rest are still estimates."
            else -> ""
        }
        if (basis.isNotEmpty()) Text(basis, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted)
    }

    val num = TextAlign.End
    val columns = buildList<ReportColumn<JsonObject>> {
        add(ReportColumn("PRODUCT", ReportColWidth.Fixed(170.dp)) { r, _ ->
            cellText(listOf(r.jStr("product_code"), r.jStr("product_name")).filter { it.isNotBlank() }.joinToString(" · "), maxLines = 2)
        })
        add(ReportColumn("HS CODE", ReportColWidth.Fixed(90.dp)) { r, _ -> cellText(r.jStr("hs_code").ifBlank { "-" }) })
        add(ReportColumn("QTY", ReportColWidth.Fixed(70.dp), num) { r, _ -> cellText(plain(r.jNum("qty"))) })
        if (showStock) add(ReportColumn("STOCK QTY", ReportColWidth.Fixed(80.dp), num) { r, _ -> cellText(plain(r.jNum("stock_qty"))) })
        add(ReportColumn("UNIT", ReportColWidth.Fixed(60.dp)) { r, _ -> cellText(r.jStr("unit")) })
        add(ReportColumn("UNIT PRICE ($currency)", ReportColWidth.Fixed(100.dp), num) { r, _ -> cellText(plain(r.jNum("unit_price_foreign"))) })
        add(ReportColumn("AMOUNT ($currency)", ReportColWidth.Fixed(110.dp), num) { r, _ -> cellText(kitMoneyDash(r.jNum("amount_foreign"))) })
        add(ReportColumn("FX RATE", ReportColWidth.Fixed(70.dp), num) { r, _ -> cellText(plain(r.jNum("fx_rate"))) })
        add(ReportColumn("AMOUNT (BDT)", ReportColWidth.Fixed(110.dp), num) { r, _ -> cellText(kitMoneyDash(r.jNum("amount_bdt"))) })
        types.forEach { t ->
            add(ReportColumn(ImportMenu.costTypeLabel(t).uppercase(), ReportColWidth.Fixed(100.dp), num) { r, _ ->
                cellText(kitMoneyDash(r.jObj("shares")?.jNum(t) ?: 0.0))
            })
        }
        add(ReportColumn("LANDED TOTAL", ReportColWidth.Fixed(110.dp), num) { r, _ -> cellText(kitMoneyDash(r.jNum("landed_total")), bold = true) })
        add(ReportColumn("LANDED UNIT COST", ReportColWidth.Fixed(100.dp), num) { r, _ -> cellText(kitMoneyDash(r.jNum("landed_unit_cost"))) })
        add(ReportColumn("SALES PRICE", ReportColWidth.Fixed(90.dp), num) { r, _ -> cellText(kitMoneyDash(r.jNum("sales_price"))) })
        add(ReportColumn("SUGGESTED PRICE", ReportColWidth.Fixed(100.dp), num) { r, _ -> cellText(kitMoneyDash(r.jNum("suggested_sales_price"))) })
    }
    // Footer: label across the columns before Amount (foreign), then the four totals.
    val lead = if (showStock) 6 else 5
    val footer = buildList {
        add(ReportFooterCell(cellText("Total", bold = true), colSpan = lead))
        add(ReportFooterCell(cellText(kitMoneyDash(totals.jNum("amount_foreign")), bold = true)))
        add(ReportFooterCell(cellText("")))
        add(ReportFooterCell(cellText(kitMoneyDash(totals.jNum("amount_bdt")), bold = true)))
        types.forEach { t -> add(ReportFooterCell(cellText(kitMoneyDash(totals.jObj("shares")?.jNum(t) ?: 0.0), bold = true))) }
        add(ReportFooterCell(cellText(kitMoneyDash(totals.jNum("landed_total")), bold = true)))
        add(ReportFooterCell(cellText(""), colSpan = 4))
    }
    ReportTable(
        columns = columns,
        data = items,
        scrollable = false,
        footerRows = if (items.isEmpty()) emptyList() else listOf(footer),
        noDataMessage = "This file has no items.",
    )

    val nonLanded = data.jObjs("non_landed")
    if (nonLanded.isNotEmpty()) {
        SectionTitle("Not in the landed cost", "")
        ReportTable(
            columns = listOf(
                ReportColumn<JsonObject>("COST TYPE", ReportColWidth.Weight(1.4f)) { r, _ -> cellText(ImportMenu.costTypeLabel(r.jStr("cost_type"))) },
                ReportColumn<JsonObject>("AMOUNT (BDT)", ReportColWidth.Weight(1f), TextAlign.End) { r, _ -> cellText(kitMoneyDash(r.jNum("amount_bdt"))) },
            ),
            data = nonLanded,
            scrollable = false,
            footerRows = listOf(
                listOf(
                    ReportFooterCell(cellText("Total", bold = true)),
                    ReportFooterCell(cellText(kitMoneyDash(nonLanded.sumOf { it.jNum("amount_bdt") }), bold = true)),
                ),
            ),
        )
    }
}

// ---- Estimate vs Actual -------------------------------------------------------------

/** Cost by cost type, estimated vs actual, then file by file (web ImportEstimateVsActualReport). */
@Composable
fun EstimateVsActualScreen(navController: NavHostController, onLogout: () -> Unit) {
    val context = LocalContext.current
    val api = remember { ServiceLocator.provideWebApi(context) }
    val loader = remember { Loader() }
    val scope = rememberCoroutineScope()
    val today = remember { SimpleDate.today() }
    var start by remember { mutableStateOf(SimpleDate(today.year, 1, 1)) }
    var end by remember { mutableStateOf(today) }
    val run: () -> Unit = {
        scope.launch {
            loader.load { api.get("import/report/estimate-vs-actual", mapOf("from_date" to start.toApi(), "to_date" to end.toApi())) }
        }
    }
    LaunchedEffect(Unit) { run() }

    AuthenticatedShell(title = "Estimate vs Actual", currentRoute = ImportMenu.ROUTE_HOME, navController = navController, onLogout = onLogout) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            DateRangeFields(start, end, { start = it }, { end = it }, onApply = run, isApplying = loader.result is Resource.Loading)
            LoadedBody(loader, run, onLogout) { body ->
                val data = body.jPayload()
                val danger = MaterialTheme.appColors.danger
                val variance: (JsonObject) -> com.example.cashbookbd.ui.reports.ReportTableCell = { r ->
                    val v = r.jNum("variance_bdt")
                    cellText(kitMoneyDash(v), color = if (v > 0) danger else Color.Unspecified)
                }
                val byType = data.jObjs("by_type")
                SectionTitle("By cost type", "")
                ReportTable(
                    columns = listOf(
                        ReportColumn<JsonObject>("COST TYPE", ReportColWidth.Fixed(140.dp)) { r, _ -> cellText(ImportMenu.costTypeLabel(r.jStr("cost_type"))) },
                        ReportColumn<JsonObject>("ESTIMATE (BDT)", ReportColWidth.Fixed(110.dp), TextAlign.End) { r, _ -> cellText(kitMoneyDash(r.jNum("estimate_bdt"))) },
                        ReportColumn<JsonObject>("ACTUAL (BDT)", ReportColWidth.Fixed(110.dp), TextAlign.End) { r, _ -> cellText(kitMoneyDash(r.jNum("actual_bdt"))) },
                        ReportColumn<JsonObject>("VARIANCE (BDT)", ReportColWidth.Fixed(110.dp), TextAlign.End) { r, _ -> variance(r) },
                        ReportColumn<JsonObject>("VARIANCE %", ReportColWidth.Fixed(90.dp), TextAlign.End) { r, _ -> cellText(plain(r.jNumOrNull("variance_pct"))) },
                    ),
                    data = byType,
                    scrollable = false,
                    noDataMessage = "No file in this range has actual costs yet.",
                    footerRows = if (byType.isEmpty()) emptyList() else listOf(
                        listOf(
                            ReportFooterCell(cellText("Total", bold = true)),
                            ReportFooterCell(cellText(kitMoneyDash(byType.sumOf { it.jNum("estimate_bdt") }), bold = true)),
                            ReportFooterCell(cellText(kitMoneyDash(byType.sumOf { it.jNum("actual_bdt") }), bold = true)),
                            ReportFooterCell(cellText(kitMoneyDash(byType.sumOf { it.jNum("variance_bdt") }), bold = true)),
                            ReportFooterCell(cellText("")),
                        ),
                    ),
                )
                val byFile = data.jObjs("by_file")
                if (byFile.isNotEmpty()) {
                    SectionTitle("By file", "")
                    ReportTable(
                        columns = listOf(
                            ReportColumn<JsonObject>("FILE NO", ReportColWidth.Fixed(110.dp)) { r, _ -> cellText(r.jStr("file_no")) },
                            ReportColumn<JsonObject>("COST TYPE", ReportColWidth.Fixed(140.dp)) { r, _ -> cellText(ImportMenu.costTypeLabel(r.jStr("cost_type"))) },
                            ReportColumn<JsonObject>("ESTIMATE (BDT)", ReportColWidth.Fixed(110.dp), TextAlign.End) { r, _ -> cellText(kitMoneyDash(r.jNum("estimate_bdt"))) },
                            ReportColumn<JsonObject>("ACTUAL (BDT)", ReportColWidth.Fixed(110.dp), TextAlign.End) { r, _ -> cellText(kitMoneyDash(r.jNum("actual_bdt"))) },
                            ReportColumn<JsonObject>("VARIANCE (BDT)", ReportColWidth.Fixed(110.dp), TextAlign.End) { r, _ -> variance(r) },
                        ),
                        data = byFile,
                        scrollable = false,
                    )
                }
            }
        }
    }
}

