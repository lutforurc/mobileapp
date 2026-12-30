package com.example.cashbookbd.ui.importmgmt

import androidx.compose.foundation.background
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Anchor
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsBoat
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.SnackbarHost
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
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.IconBadge
import com.example.cashbookbd.ui.components.FigureCard
import com.example.cashbookbd.ui.components.FigureRow
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.components.MenuListRow
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SearchableLedgerDropdown
import com.example.cashbookbd.ui.components.SectionMenuList
import com.example.cashbookbd.ui.components.StatusChip
import com.example.cashbookbd.ui.components.StatusTone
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
import com.example.cashbookbd.ui.theme.asTint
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
                // Two cards to a row; the odd one out (the payable) takes the full width.
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TILES.chunked(2).forEach { pair ->
                        FigureRow {
                            pair.forEach { (key, label, hint) ->
                                val v = tiles.jNum(key)
                                FigureCard(
                                    label = label,
                                    value = if (key in MONEY_TILES) kitMoneyDash(v) else count(v),
                                    working = hint,
                                    tone = if (key in WARN_TILES && v > 0) MaterialTheme.appColors.danger else null,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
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
                        ReportColumn<JsonObject>("FILE", ReportColWidth.Fixed(110.dp)) { r, _ -> fileLink(r, navController) },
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

/** A file's name plate: its number, its supplier and the stage it stands at. */
@Composable
private fun ImportFileTitle(file: JsonObject) {
    val colors = MaterialTheme.appColors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        IconBadge(icon = Icons.Rounded.DirectionsBoat, color = colors.action, size = 40.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(file.jStr("file_no").ifBlank { "-" }, style = MaterialTheme.typography.titleSmall, fontWeight = AppFontWeight.Bold)
            file.jStr("supplier_name").takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
            }
        }
        status(file.jStr("status")).takeIf { it.isNotBlank() }?.let { label ->
            StatusChip(
                text = label,
                tone = when (file.jStr("status").lowercase()) {
                    "draft" -> StatusTone.Warning
                    "posted", "closed", "completed" -> StatusTone.Success
                    else -> StatusTone.Primary
                },
                compact = true,
            )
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

    // The file at a glance, as a card like the rest of the app: what it is and
    // whose, its state, the three references, then how far to trust the figures.
    val colors = MaterialTheme.appColors
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ImportFileTitle(file)
            val facts = listOf(
                Triple("PI", file.jStr("pi_no"), dmy(file.jStr("pi_date")).takeIf { it != "-" }.orEmpty()),
                Triple("LC", file.jStr("lc_no"), ""),
                Triple("FX Rate", "$currency ${plain(file.jNumOrNull("fx_rate"))}".trim(), ""),
            ).filter { it.second.isNotBlank() || it.third.isNotBlank() }
            if (facts.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    facts.forEach { (label, value, under) ->
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                            Text(value.ifBlank { "-" }, style = MaterialTheme.typography.bodyMedium, fontWeight = AppFontWeight.SemiBold)
                            if (under.isNotBlank()) Text(under, style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                        }
                    }
                }
            }
            val (basis, basisTone) = when (data.jStr("basis")) {
                "actual" -> "Actual costs, as posted (late costs included)." to colors.success
                "estimate" -> "Estimated costs. The file is not posted yet, so these figures will change when the actual costs come in." to colors.warning
                "mixed" -> "Mixed. Some cost types are actual, the rest are still estimates." to colors.info
                else -> "" to colors.info
            }
            if (basis.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().background(basisTone.asTint()).padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = basisTone, modifier = Modifier.size(16.dp))
                    Text(basis, style = MaterialTheme.typography.labelSmall, color = colors.text)
                }
            }
        }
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
        add(ReportFooterCell(cellText(""), colSpan = 3))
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
                            ReportColumn<JsonObject>("FILE NO", ReportColWidth.Fixed(110.dp)) { r, _ -> fileLink(r, navController) },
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


// ---- File stages (an LC Status row) -------------------------------------------------

private class FileStage(val code: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val hint: String)

/** The seven stages a file walks through, in the server's order (ImportController::STATUSES). */
private val FILE_STAGES = listOf(
    FileStage("draft", Icons.Rounded.EditNote, "File opened, proforma invoice in hand"),
    FileStage("lc_open", Icons.Rounded.AccountBalance, "LC opened at the bank"),
    FileStage("shipped", Icons.Rounded.DirectionsBoat, "Goods on the way"),
    FileStage("arrived", Icons.Rounded.Anchor, "Goods at the port"),
    FileStage("cleared", Icons.Rounded.VerifiedUser, "Customs cleared"),
    FileStage("posted", Icons.Rounded.Inventory2, "Stock and costs posted"),
    FileStage("closed", Icons.Rounded.Lock, "File closed"),
)

/** A row's File No as a link to that file's stages (the row carries file_id and file_no). */
private fun fileLink(row: JsonObject, navController: NavHostController): com.example.cashbookbd.ui.reports.ReportTableCell {
    val id = row.jStr("file_id")
    val no = row.jStr("file_no").ifBlank { "#$id" }
    if (id.isBlank()) return cellText(no)
    return com.example.cashbookbd.ui.reports.cellLink(no) {
        navController.navigate("${ImportMenu.ROUTE_FILE_STAGES}/${android.net.Uri.encode(id)}/${android.net.Uri.encode(no)}")
    }
}

private fun day(value: String): String = dmy(value).takeIf { it != "-" }.orEmpty()

private fun dots(vararg parts: String): String = parts.filter { it.isNotBlank() }.joinToString(" · ")

/**
 * One import file's journey as a step bar that runs the height of the page:
 * done stages ticked, the current one lit, the rest waiting. Opened from an
 * LC Status row's File No or LC No.
 */
@Composable
fun ImportFileStagesScreen(navController: NavHostController, onLogout: () -> Unit, fileId: Long, fileNo: String) {
    val context = LocalContext.current
    val api = remember { ServiceLocator.provideWebApi(context) }
    val loader = remember { Loader() }
    val scope = rememberCoroutineScope()
    val run: () -> Unit = { scope.launch { loader.load { api.get("import/file/details/$fileId") } } }
    LaunchedEffect(fileId) { run() }
    // After a payment is added or cancelled: fetch again without the loading
    // state, so the open view (and its saved message) stays on screen.
    val reload: () -> Unit = {
        scope.launch {
            (api.get("import/file/details/$fileId") as? Resource.Success)?.let { loader.result = it }
        }
    }

    AuthenticatedShell(title = "File Stages", currentRoute = ImportMenu.ROUTE_HOME, navController = navController, onLogout = onLogout) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LoadedBody(loader, run, onLogout) { body -> FileStagesBody(body.jPayload(), fileNo, fileId, reload) }
        }
    }
}

@Composable
private fun FileStagesBody(data: JsonObject, fileNo: String, fileId: Long, onChanged: () -> Unit) {
    val file = (data.jObj("file") ?: JsonObject()).also { if (it.jStr("file_no").isBlank()) it.addProperty("file_no", fileNo) }
    val reached = data.jObj("stage_dates") ?: JsonObject()
    val shipments = data.jObjs("shipments")
    val current = FILE_STAGES.indexOfFirst { it.code == file.jStr("status") }.coerceAtLeast(0)

    // What each stage has to say for itself; a stage with nothing yet shows its hint.
    val shippedOn = shipments.filter { it.jStr("shipment_date").isNotBlank() }
    val arrivedOn = shipments.filter { it.jStr("arrival_date").isNotBlank() }
    val more: (List<JsonObject>) -> String = { if (it.size > 1) "+${it.size - 1} more" else "" }
    val lines: Map<String, List<String>> = mapOf(
        "draft" to listOf(dots(file.jStr("pi_no").let { if (it.isBlank()) "" else "PI $it" }, day(file.jStr("pi_date")))),
        "lc_open" to listOf(
            dots(file.jStr("lc_no").let { if (it.isBlank()) "" else "LC $it" }, file.jStr("lc_bank_name")),
            dots(
                day(file.jStr("lc_date")).let { if (it.isBlank()) "" else "Opened $it" },
                day(file.jStr("lc_expiry_date")).let { if (it.isBlank()) "" else "Expires $it" },
            ),
        ),
        "shipped" to (shippedOn.firstOrNull()?.let { sh ->
            listOf(
                dots("BL ${sh.jStr("bl_no")}", day(sh.jStr("shipment_date")), more(shippedOn)),
                dots(sh.jStr("vessel"), sh.jStr("shipping_line")),
            )
        } ?: listOf(day(file.jStr("last_shipment_date")).let { if (it.isBlank()) "" else "Ship by $it" })),
        "arrived" to (arrivedOn.firstOrNull()?.let { sh ->
            listOf(dots(file.jStr("port_of_discharge"), day(sh.jStr("arrival_date")), more(arrivedOn)))
        } ?: listOf(dots(
            file.jStr("port_of_discharge"),
            shipments.firstOrNull { it.jStr("eta").isNotBlank() }?.let { "ETA ${day(it.jStr("eta"))}" }.orEmpty(),
        ))),
        "cleared" to listOf(file.jStr("clearing_agent_name").let { if (it.isBlank()) "" else "Agent: $it" }),
    )

    // Stages, the file's payments, and the vouchers it posted (web
    // ImportPaymentsTab / ImportVouchersSection); a voucher number opens the
    // voucher popup. Payments can be added and cancelled (ImportPaymentForm.kt).
    val payments = data.jObjs("payments")
    val vouchers = data.jObjs("vouchers")
    var view by remember { mutableStateOf(0) }
    var openVoucher by remember { mutableStateOf<com.example.cashbookbd.ui.components.VoucherRef?>(null) }
    openVoucher?.let { com.example.cashbookbd.ui.components.VoucherViewDialog(voucher = it, onDismiss = { openVoucher = null }) }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.padding(12.dp)) { ImportFileTitle(file) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Stages", "Payments (${payments.size})", "Vouchers (${vouchers.size})").forEachIndexed { i, label ->
                com.example.cashbookbd.ui.components.FilterChip(
                    selected = view == i,
                    onClick = { view = i },
                    label = { Text(label) },
                )
            }
        }
        if (view == 1) {
            Column(modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                ImportPaymentsPanel(fileId = fileId, file = file, payments = payments, onVoucher = { openVoucher = it }, onChanged = onChanged)
            }
        } else if (view == 2) {
            Column(modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                ImportVouchersList(vouchers) { openVoucher = it }
            }
        } else Card(modifier = Modifier.fillMaxWidth().weight(1f)) {
            // The bar fills the card top to bottom; on a short screen the steps
            // keep a readable height and the card scrolls instead.
            BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                val step = (maxHeight / FILE_STAGES.size).coerceAtLeast(72.dp)
                Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    FILE_STAGES.forEachIndexed { i, stage ->
                        FileStageRow(
                            stage = stage,
                            index = i,
                            current = current,
                            date = day(reached.jStr(stage.code)),
                            lines = lines[stage.code].orEmpty().filter { it.isNotBlank() }.ifEmpty { listOf(stage.hint) },
                            modifier = Modifier.height(step),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FileStageRow(stage: FileStage, index: Int, current: Int, date: String, lines: List<String>, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.appColors
    val done = index < current
    val now = index == current
    val rail: @Composable androidx.compose.foundation.layout.ColumnScope.(Boolean, Boolean) -> Unit = { shown, lit ->
        if (shown) {
            Box(Modifier.weight(1f).width(3.dp).background(if (lit) colors.action else colors.cardBorder))
        } else {
            Spacer(Modifier.weight(1f))
        }
    }
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        // The rail: the line down to this stage, its badge, the line on to the next.
        Column(modifier = Modifier.width(48.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            rail(index > 0, index <= current)
            Box(
                modifier = Modifier
                    .size(if (now) 46.dp else 34.dp)
                    .then(if (now) Modifier.border(4.dp, colors.action.copy(alpha = 0.25f), CircleShape) else Modifier)
                    .padding(if (now) 4.dp else 0.dp)
                    .background(if (now || done) colors.action else colors.cardMuted, CircleShape)
                    .then(if (now || done) Modifier else Modifier.border(1.dp, colors.cardBorder, CircleShape)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (done) Icons.Rounded.Check else stage.icon,
                    contentDescription = null,
                    tint = if (now || done) colors.onAction else colors.textMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
            rail(index < FILE_STAGES.lastIndex, index < current)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .then(if (now) Modifier.background(colors.action.asTint()).padding(horizontal = 10.dp, vertical = 8.dp) else Modifier),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    status(stage.code),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = AppFontWeight.Bold,
                    color = if (now) colors.action else if (done) colors.text else colors.textMuted,
                    modifier = Modifier.weight(1f),
                )
                if (now) StatusChip(text = "Now", tone = StatusTone.Primary, compact = true)
                if (date.isNotBlank()) Text(date, style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
            }
            lines.take(2).forEach {
                Text(it, style = MaterialTheme.typography.bodySmall, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
