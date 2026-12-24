package com.example.cashbookbd.ui.quotation

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.DateFormat
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jNumOrNull
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.remote.WebApi
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.FilterActions
import com.example.cashbookbd.ui.components.HeroSheet
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.components.PaperDialog
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.SearchableLedgerDropdown
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.components.CompactFields
import com.example.cashbookbd.ui.reports.DateRangeFields
import com.example.cashbookbd.ui.reports.LogoutOnExpiry
import com.example.cashbookbd.ui.reports.ReportColWidth
import com.example.cashbookbd.ui.reports.ReportColumn
import com.example.cashbookbd.ui.reports.ReportError
import com.example.cashbookbd.ui.reports.ReportFooterCell
import com.example.cashbookbd.ui.reports.ReportHero
import com.example.cashbookbd.ui.reports.ReportLoading
import com.example.cashbookbd.ui.reports.ReportNote
import com.example.cashbookbd.ui.reports.ReportTable
import com.example.cashbookbd.ui.reports.ReportTableCell
import com.example.cashbookbd.ui.reports.cellText
import com.example.cashbookbd.ui.reports.kitMoneyDash
import com.example.cashbookbd.ui.reports.kitRangeText
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonObject
import kotlinx.coroutines.launch
import java.util.Locale

/*
 * Quotation → Reports (web quotation/reports/..., permission quotation.report):
 * Quotation Register, Conversion Summary, Expiring Soon. All three are GETs of
 * quotation/reports/{register|conversion|expiring}; the server works on the
 * current branch (the web sends no branch_id). Conversion Summary and Expiring
 * Soon show their paper in a popup (View, where the web prints); the
 * Register's print stays on the web, since with no saved layout it prints its
 * own sheet, which is not a designer paper.
 */

private const val REGISTER = "quotation/reports/register"
private const val CONVERSION = "quotation/reports/conversion"
private const val EXPIRING = "quotation/reports/expiring"

/** web STATUSES (Superseded = 6 never appears in a report). */
private val STATUS_LABELS = mapOf(
    1 to "Draft", 2 to "Sent", 3 to "Accepted", 4 to "Rejected",
    5 to "Converted", 6 to "Superseded", 7 to "Partly Invoiced",
)
private val REGISTER_STATUSES = listOf(1, 2, 3, 4, 5, 7)
private val DAY_CHOICES = listOf(3, 7, 15, 30)
private val ALL_STATUS = SelectorOption("", "All")

/** Filters and the last answer, kept across a trip to a quotation and back. */
class QuotationReportViewModel(private val api: WebApi) : ViewModel() {
    var from by mutableStateOf<SimpleDate?>(SimpleDate.today().copy(day = 1))
    var to by mutableStateOf<SimpleDate?>(SimpleDate.today())
    var status by mutableStateOf("")
    var customer by mutableStateOf<LedgerDropdownItem?>(null)
    var days by mutableStateOf(7)
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var data by mutableStateOf<JsonObject?>(null)
    var sessionExpired by mutableStateOf(false)

    /** An answer is on screen: not loading, no error. */
    val showsTable: Boolean get() = data != null && !loading && error == null

    fun load(path: String, params: Map<String, String>) {
        loading = true
        error = null
        viewModelScope.launch {
            when (val r = api.get(path, params)) {
                is Resource.Success -> data = r.data.jPayload()
                is Resource.Error -> {
                    error = r.message
                    data = null
                    sessionExpired = r.isUnauthorized
                }
                Resource.Loading -> Unit
            }
            loading = false
        }
    }

    fun reset() {
        from = SimpleDate.today().copy(day = 1)
        to = SimpleDate.today()
        status = ""
        customer = null
        data = null
        error = null
    }

    companion object {
        fun factory(context: Context) = viewModelFactory {
            initializer { QuotationReportViewModel(ServiceLocator.provideWebApi(context.applicationContext)) }
        }
    }
}

@Composable
private fun rememberVm(key: String): QuotationReportViewModel {
    val context = LocalContext.current
    return viewModel(key = key, factory = QuotationReportViewModel.factory(context))
}

/**
 * The shell every screen wears: the blue zone with the report's [figure] (the
 * [placeholder] until there is one), then the sheet. A lapsed session goes back
 * to login the way AppNavigation's backToLogin does.
 */
@Composable
private fun QuotationReportShell(
    title: String,
    navController: NavController,
    vm: QuotationReportViewModel,
    placeholder: String,
    figure: String? = null,
    figureLabel: String = "",
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val logout: () -> Unit = remember(navController) {
        {
            ServiceLocator.provideAuthRepository(context).logout()
            navController.navigate(Routes.LOGIN) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }
    LogoutOnExpiry(vm.sessionExpired, { vm.sessionExpired = false }, logout)
    AuthenticatedShell(
        title = title,
        currentRoute = navController.currentBackStackEntry?.destination?.route.orEmpty(),
        // ponytail: the app's NavController is always the NavHost's; widen AuthenticatedShell if that changes.
        navController = navController as NavHostController,
        onLogout = logout,
    ) {
        HeroSheet(
            hero = { ReportHero(figure = figure.takeIf { vm.error == null }, label = figureLabel, placeholder = placeholder) },
        ) { content() }
    }
}

/**
 * A report's filter block: the screen gutter, compact fields, and a hairline
 * under it while there is no table yet -- it closes the block on an otherwise
 * blank sheet and goes once the data is in (owner, 2026-12-07).
 */
@Composable
private fun Filters(vm: QuotationReportViewModel, content: @Composable () -> Unit) {
    CompactFields {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenGutter, vertical = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            content()
            if (!vm.showsTable) HorizontalDivider(modifier = Modifier.padding(top = Spacing.xs))
        }
    }
}

/** Loading / error / prompt under the filters; true while there is nothing to draw. */
@Composable
private fun Pending(vm: QuotationReportViewModel, prompt: String, onRetry: () -> Unit): Boolean {
    when {
        vm.error != null -> ReportError(vm.error.orEmpty(), onRetry)
        vm.loading -> ReportLoading()
        vm.data == null -> ReportNote(prompt)
        else -> return false
    }
    return true
}

// ---------------------------------------------------------------- shared cells

private fun count(n: Double): String = if (n == 0.0) "-" else String.format(Locale.US, "%,d", n.toLong())
private fun percent(n: Double): String = if (n == 0.0) "-" else String.format(Locale.US, "%.1f%%", n)

/** The customer on file, else the prospect typed on the quote. */
private fun partyText(r: JsonObject): String =
    r.jStr("customer_name").ifBlank { listOf(r.jStr("prospect_name"), r.jStr("prospect_mobile")).filter { it.isNotBlank() }.joinToString(" — ") }

private fun quotationNo(r: JsonObject): String {
    val rev = r.jInt("revision") ?: 0
    return r.jStr("quotation_no") + if (rev != 0) " (Rev $rev)" else ""
}

/** "Accepted" or "Sent, Expired": expired is never stored, the API flags it. */
private fun statusText(r: JsonObject): String {
    val s = r.jInt("status") ?: 0
    val label = STATUS_LABELS[s] ?: r.jStr("status_label").ifBlank { "$s" }
    return if (r.jBool("is_expired")) "$label, Expired" else label
}

/** Quotation No. opening the quotation, as the web's link does. */
private fun noColumn(navController: NavController, link: Color) =
    ReportColumn<JsonObject>("Quotation No.", ReportColWidth.Fixed(150.dp)) { r, _ ->
        ReportTableCell.Slot {
            Text(
                quotationNo(r),
                color = link,
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { navController.navigate("quotation/view/${r.jInt("id") ?: 0}") }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }

private fun dateColumn(header: String, key: String) =
    ReportColumn<JsonObject>(header, ReportColWidth.Fixed(100.dp), TextAlign.Center) { r, _ -> cellText(DateFormat.dayMonthYear(r.jStr(key), "")) }

private fun partyColumn() =
    ReportColumn<JsonObject>("Customer / Prospect", ReportColWidth.Fixed(180.dp)) { r, _ -> cellText(partyText(r), maxLines = 2) }

private fun statusColumn(danger: Color) =
    ReportColumn<JsonObject>("Status", ReportColWidth.Fixed(130.dp)) { r, _ ->
        cellText(statusText(r), color = if (r.jBool("is_expired") || r.jInt("status") == 4) danger else Color.Unspecified, maxLines = 2)
    }

private fun totalColumn() =
    ReportColumn<JsonObject>("Total", ReportColWidth.Fixed(120.dp), TextAlign.End) { r, _ -> cellText(kitMoneyDash(r.jNum("total"))) }

// ---------------------------------------------------------------- papers (web quotationReportPrint)

/** web ConversionSummary's paper count: toLocaleString('en-IN'), zero included. */
private fun paperCount(n: Double): String {
    val whole = n.toLong()
    if (whole.toDouble() != n) return n.toString()
    val digits = kotlin.math.abs(whole).toString()
    val head = digits.dropLast(3)
    val grouped = if (head.isEmpty()) digits else head.reversed().chunked(2).joinToString(",").reversed() + "," + digits.takeLast(3)
    return (if (whole < 0) "-" else "") + grouped
}

private fun paperPercent(n: Double): String = String.format(Locale.US, "%.1f%%", n)

private fun paperDate(value: String): String = DateFormat.dayMonthYear(value, "")

private fun epochDay(d: SimpleDate): Long =
    java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).run {
        clear()
        set(d.year, d.month - 1, d.day)
        timeInMillis / 86_400_000L
    }

/** web daysLeftOf: the API's days_left, else counted from valid_until. */
private fun daysLeftOf(r: JsonObject): String =
    r.jStr("days_left").ifBlank {
        SimpleDate.fromApi(r.jStr("valid_until").take(10))?.let { "${epochDay(it) - epochDay(SimpleDate.today())}" }.orEmpty()
    }

/** web quoteLine. */
private fun quoteLine(r: JsonObject): JsonObject = JsonObject().apply {
    addProperty("qt_no", quotationNo(r))
    addProperty("qt_date", paperDate(r.jStr("quotation_date")))
    addProperty("qt_party", partyText(r))
    addProperty("qt_valid_until", paperDate(r.jStr("valid_until")))
    addProperty("qt_status", statusText(r))
    addProperty("amount", r.jNum("total"))
}

/** web toExpiringDocumentData. */
private fun expiringPaperData(soon: List<JsonObject>, expired: List<JsonObject>, days: Int): Pair<JsonObject, List<JsonObject>> {
    val basic = JsonObject().apply {
        addProperty("qt_within", "$days days")
        addProperty("as_on_date", paperDate(SimpleDate.today().toApi()))
        addProperty("qt_soon_count", "${soon.size}")
        addProperty("qt_expired_count", "${expired.size}")
    }
    fun line(r: JsonObject) = quoteLine(r).apply { addProperty("qt_days_left", daysLeftOf(r)) }
    fun heading(text: String) = JsonObject().apply { addProperty("__heading", text) }
    val products = listOf(heading("Expiring soon")) + soon.map(::line) +
        listOf(heading("Already expired, still open")) + expired.map(::line)
    return basic to products
}

/** web toConversionDocumentData. */
private fun conversionPaperData(d: JsonObject, from: SimpleDate?, to: SimpleDate?): Pair<JsonObject, List<JsonObject>> {
    val avg = d.jNumOrNull("avg_days_to_convert")
    val basic = JsonObject().apply {
        addProperty("report_period", "${paperDate(from?.toApi().orEmpty())} — ${paperDate(to?.toApi().orEmpty())}")
        addProperty("qt_total_count", paperCount(d.jNum("total_count")))
        addProperty("qt_quoted_amount", d.jNum("quoted_amount"))
        addProperty("qt_converted_count", paperCount(d.jNum("converted_count")))
        addProperty("qt_partly_count", paperCount(d.jNum("partly_count")))
        addProperty("qt_rejected_count", paperCount(d.jNum("rejected_count")))
        addProperty("qt_open_count", paperCount(d.jNum("open_count")))
        addProperty("qt_expired_count", paperCount(d.jNum("expired_count")))
        addProperty("qt_conversion_rate", paperPercent(d.jNum("conversion_rate")))
        addProperty("qt_invoiced_amount", d.jNum("invoiced_amount"))
        addProperty("qt_avg_days", if (avg == null) "—" else String.format(Locale.US, "%.1f", avg))
    }
    val products = d.jObjs("by_user").mapIndexed { i, r ->
        JsonObject().apply {
            addProperty("sl", i + 1)
            addProperty("qt_user", r.jStr("name").ifBlank { "#${r.jStr("user_id")}" })
            addProperty("qt_user_count", paperCount(r.jNum("count")))
            addProperty("qt_user_converted", paperCount(r.jNum("converted")))
            addProperty("qt_user_rate", paperPercent(r.jNum("rate")))
            addProperty("amount", r.jNum("amount"))
        }
    }
    return basic to products
}

/**
 * The report's View button (web PrintButton, label Print): fetches the branch's
 * layout for [docType] at the click and shows the paper in a popup.
 */
@Composable
private fun ReportPaperButton(docType: String, title: String, enabled: Boolean, build: () -> Pair<JsonObject, List<JsonObject>>) {
    val context = LocalContext.current
    val api = remember { ServiceLocator.provideWebApi(context) }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var paper by remember { mutableStateOf<QuotationPaper?>(null) }
    SecondaryButton(
        text = "View",
        onClick = {
            val (basic, products) = build()
            busy = true
            scope.launch {
                paper = loadReportPaper(api, docType, title, sessionBranchId(context), basic, products)
                busy = false
            }
        },
        enabled = enabled && !busy,
        isLoading = busy,
        modifier = Modifier.fillMaxWidth(),
    )
    paper?.let { p -> PaperDialog(title = p.title, kind = p.kind, dataJson = p.dataJson, onDismiss = { paper = null }) }
}

// ---------------------------------------------------------------- Quotation Register

/** Every quotation in a range, latest revision only, with the sales invoices made from it (web QuotationRegister). */
@Composable
fun QuotationRegisterReportScreen(navController: NavController) {
    val vm = rememberVm(REGISTER)
    val context = LocalContext.current
    val ledgers = remember { ServiceLocator.provideLedgerRepository(context) }
    val run = {
        val s = vm.from
        val e = vm.to
        when {
            s == null || e == null -> { vm.error = "Pick both dates." }
            e.toApi() < s.toApi() -> { vm.error = "End Date cannot be earlier than Start Date." }
            else -> vm.load(
                REGISTER,
                buildMap {
                    put("from", s.toApi())
                    put("to", e.toApi())
                    if (vm.status.isNotEmpty()) put("status", vm.status)
                    vm.customer?.let { put("customer_id", it.id.toString()) }
                },
            )
        }
    }
    val data = vm.data
    val rows = data?.jObjs("rows").orEmpty()
    val grand = data?.jObj("totals")?.jNumOrNull("total") ?: rows.sumOf { it.jNum("total") }
    val link = MaterialTheme.appColors.textLink
    val danger = MaterialTheme.appColors.danger
    val ink = MaterialTheme.colorScheme.onSecondaryContainer
    val statusOptions = listOf(ALL_STATUS) + REGISTER_STATUSES.map { SelectorOption("$it", STATUS_LABELS.getValue(it)) }

    QuotationReportShell(
        "Quotation Register", navController, vm,
        placeholder = kitRangeText(vm.from, vm.to),
        figure = if (rows.isEmpty()) null else kitMoneyDash(grand),
        figureLabel = "Total",
    ) {
        ReportTable(
            columns = listOf(
                ReportColumn<JsonObject>("Sl No.", ReportColWidth.Fixed(56.dp), TextAlign.Center) { _, i -> cellText("${i + 1}") },
                noColumn(navController, link),
                dateColumn("Date", "quotation_date"),
                partyColumn(),
                dateColumn("Valid Until", "valid_until"),
                statusColumn(danger),
                totalColumn(),
                ReportColumn<JsonObject>("Invoice No.", ReportColWidth.Fixed(150.dp)) { r, _ -> cellText(r.jStr("invoice_numbers"), maxLines = 3) },
            ),
            data = rows,
            rowKey = { r, i -> r.jInt("id") ?: i },
            noDataMessage = "No quotations found.",
            footerRows = if (rows.isEmpty()) emptyList() else listOf(
                listOf(
                    ReportFooterCell(cellText("Total", TextAlign.End, bold = true, color = ink), colSpan = 6),
                    ReportFooterCell(cellText(kitMoneyDash(grand), TextAlign.End, bold = true, color = ink)),
                    ReportFooterCell(cellText("")),
                ),
            ),
            above = {
                Filters(vm) {
                    DateRangeFields(vm.from, vm.to, { vm.from = it }, { vm.to = it })
                    AppSelectDropdown(
                        label = "Status",
                        options = statusOptions,
                        selected = statusOptions.firstOrNull { it.id == vm.status },
                        onSelected = { vm.status = it.id },
                    )
                    SearchableLedgerDropdown(
                        selectedLedger = vm.customer,
                        onLedgerSelected = { vm.customer = it },
                        searchLedgers = { q -> ledgers.searchLedgers(q, "") },
                        label = "Customer / Prospect",
                        placeholder = "Type to search customer…",
                        onCleared = { vm.customer = null },
                    )
                    FilterActions(onApply = run, onReset = vm::reset, isLoading = vm.loading, canApply = !vm.loading, modifier = Modifier.fillMaxWidth())
                }
                Pending(vm, "Choose the filters, then press Apply.", run)
            },
            showTable = vm.showsTable,
        )
    }
}

// ---------------------------------------------------------------- Conversion Summary

/** How many quotations became sales in a range, and by whom (web ConversionSummary). */
@Composable
fun QuotationConversionReportScreen(navController: NavController) {
    val vm = rememberVm(CONVERSION)
    val run = {
        val s = vm.from
        val e = vm.to
        when {
            s == null || e == null -> { vm.error = "Pick both dates." }
            e.toApi() < s.toApi() -> { vm.error = "End Date cannot be earlier than Start Date." }
            else -> vm.load(CONVERSION, mapOf("from" to s.toApi(), "to" to e.toApi()))
        }
    }
    val d = vm.data
    val byUser = d?.jObjs("by_user").orEmpty()

    QuotationReportShell(
        "Quotation Conversion Summary", navController, vm,
        placeholder = kitRangeText(vm.from, vm.to),
        figure = d?.let { percent(it.jNum("conversion_rate")) },
        figureLabel = "Conversion rate",
    ) {
        ReportTable(
            columns = listOf(
                ReportColumn<JsonObject>("User", ReportColWidth.Fixed(160.dp)) { r, _ ->
                    cellText(r.jStr("name").ifBlank { "#${r.jStr("user_id")}" }, maxLines = 2)
                },
                ReportColumn<JsonObject>("Quotations", ReportColWidth.Fixed(96.dp), TextAlign.End) { r, _ -> cellText(count(r.jNum("count"))) },
                ReportColumn<JsonObject>("Converted", ReportColWidth.Fixed(96.dp), TextAlign.End) { r, _ -> cellText(count(r.jNum("converted"))) },
                ReportColumn<JsonObject>("Conversion Rate", ReportColWidth.Fixed(110.dp), TextAlign.End) { r, _ -> cellText(percent(r.jNum("rate"))) },
                ReportColumn<JsonObject>("Total", ReportColWidth.Fixed(120.dp), TextAlign.End) { r, _ -> cellText(kitMoneyDash(r.jNum("amount"))) },
            ),
            data = byUser,
            noDataMessage = "No quotations found.",
            above = {
                Filters(vm) {
                    DateRangeFields(vm.from, vm.to, { vm.from = it }, { vm.to = it }, onApply = run, canApply = !vm.loading, isApplying = vm.loading)
                    // Web: Print beside Apply, off until there is an answer.
                    ReportPaperButton("quotation_conversion", "Quotation Conversion Summary", enabled = d != null && !vm.loading) {
                        conversionPaperData(d ?: JsonObject(), vm.from, vm.to)
                    }
                }
                if (!Pending(vm, "Choose the filters, then press Apply.", run) && d != null) ConversionTiles(d)
            },
            showTable = vm.showsTable,
        )
    }
}

/** web's nine tiles, as compact label · value lines. */
@Composable
private fun ConversionTiles(d: JsonObject) {
    val avg = d.jNumOrNull("avg_days_to_convert")
    val tiles = listOf(
        "Quoted" to "${count(d.jNum("total_count"))}  ·  ${kitMoneyDash(d.jNum("quoted_amount"))}",
        "Converted" to count(d.jNum("converted_count")),
        "Partly Invoiced" to count(d.jNum("partly_count")),
        "Rejected" to count(d.jNum("rejected_count")),
        "Open" to count(d.jNum("open_count")),
        "Expired" to count(d.jNum("expired_count")),
        "Conversion Rate" to percent(d.jNum("conversion_rate")),
        "Invoiced Amount" to kitMoneyDash(d.jNum("invoiced_amount")),
        "Avg. Days to Convert" to if (avg == null || avg == 0.0) "-" else String.format(Locale.US, "%.1f", avg),
    )
    ReportTable(
        columns = listOf(
            ReportColumn<Pair<String, String>>("Summary", ReportColWidth.Weight(1f)) { t, _ -> cellText(t.first, bold = true) },
            ReportColumn<Pair<String, String>>("", ReportColWidth.Weight(1f), TextAlign.End) { t, _ -> cellText(t.second, maxLines = 2) },
        ),
        data = tiles,
        scrollable = false,
        modifier = Modifier.padding(horizontal = ScreenGutter, vertical = Spacing.sm),
    )
    Text(
        "By user",
        fontWeight = AppFontWeight.SemiBold,
        color = MaterialTheme.appColors.textOnScreen,
        modifier = Modifier.padding(horizontal = ScreenGutter, vertical = Spacing.xs),
    )
}

// ---------------------------------------------------------------- Expiring Soon

/** One line of the Expiring list: a section heading, its empty note, or a quotation. */
private sealed interface ExpLine {
    data class Band(val title: String, val alert: Boolean) : ExpLine
    data object Empty : ExpLine
    data class Item(val row: JsonObject) : ExpLine
}

/**
 * Open quotations (Draft, Sent, Accepted) running out within the chosen days,
 * then the open ones already past their date (web ExpiringSoon). Loads on
 * every change of days, as the web does.
 */
@Composable
fun QuotationExpiringReportScreen(navController: NavController) {
    val vm = rememberVm(EXPIRING)
    val run = { vm.load(EXPIRING, mapOf("days" to vm.days.toString())) }
    LaunchedEffect(vm.days) { run() }
    val all = vm.data?.jObjs("rows").orEmpty()
    val lines = remember(all) {
        fun section(title: String, alert: Boolean, rows: List<JsonObject>): List<ExpLine> =
            listOf(ExpLine.Band(title, alert)) + (if (rows.isEmpty()) listOf(ExpLine.Empty) else rows.map { ExpLine.Item(it) })
        section("Expiring soon", false, all.filterNot { it.jBool("is_expired") }) +
            section("Already expired, still open", true, all.filter { it.jBool("is_expired") })
    }
    val link = MaterialTheme.appColors.textLink
    val danger = MaterialTheme.appColors.danger
    val ink = MaterialTheme.appColors.textOnScreen
    // A band is as wide as the table: a centred note would sit off screen.
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val dayOptions = DAY_CHOICES.map { SelectorOption("$it", "$it days") }

    // Only Item lines reach a cell: the others are drawn as bands.
    fun col(c: ReportColumn<JsonObject>) = ReportColumn<ExpLine>(c.header, c.width, c.align) { l, i ->
        c.render((l as? ExpLine.Item)?.row ?: JsonObject(), i)
    }

    QuotationReportShell("Quotations Expiring Soon", navController, vm, placeholder = "Expiring within ${vm.days} days") {
        ReportTable(
            columns = listOf(
                col(noColumn(navController, link)),
                col(dateColumn("Date", "quotation_date")),
                col(partyColumn()),
                col(dateColumn("Valid Until", "valid_until")),
                col(ReportColumn<JsonObject>("Days Left", ReportColWidth.Fixed(80.dp), TextAlign.End) { r, _ ->
                    val left = r.jInt("days_left") ?: 0
                    cellText(if (left == 0) "-" else "$left")
                }),
                col(statusColumn(danger)),
                col(totalColumn()),
            ),
            data = lines,
            bandRow = { l, _ ->
                val band: (@Composable () -> Unit)? = when (l) {
                    is ExpLine.Band -> {
                        { Text(l.title, fontWeight = AppFontWeight.Bold, color = if (l.alert) danger else ink, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
                    }
                    ExpLine.Empty -> {
                        { Text("No quotations found.", color = muted, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
                    }
                    is ExpLine.Item -> null
                }
                band
            },
            above = {
                Filters(vm) {
                    AppSelectDropdown(
                        label = "Expiring within",
                        options = dayOptions,
                        selected = dayOptions.firstOrNull { it.id == "${vm.days}" },
                        onSelected = { vm.days = it.id.toInt() },
                    )
                    // Web: Print beside the days, off while the list is empty.
                    ReportPaperButton("quotation_expiring", "Quotations Expiring Soon", enabled = all.isNotEmpty() && !vm.loading) {
                        expiringPaperData(all.filterNot { it.jBool("is_expired") }, all.filter { it.jBool("is_expired") }, vm.days)
                    }
                }
                Pending(vm, "", run)
            },
            showTable = vm.showsTable,
        )
    }
}
