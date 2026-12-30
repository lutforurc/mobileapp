package com.example.cashbookbd.ui.reports

import com.example.cashbookbd.ui.reports.model.MonthYear
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jAsObj
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.remote.ReportApiService
import com.example.cashbookbd.data.repository.ReportRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.ParityRoutes
import com.example.cashbookbd.report.ReportEndpoints
import com.example.cashbookbd.ui.components.AppDialog
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.FilterActions
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

/*
 * Financial Statement → Profit Loss (Date Wise), Monthly Statement and
 * Business Summary: three bespoke statements whose layouts do not fit the
 * generic table. They share one view model: a branch, a range, and the
 * server's `data.data` object, read by each screen as it draws. Printing
 * stays on the web.
 */

data class StatementUiState(
    val branch: BranchPick = BranchPick(),
    val startDate: SimpleDate? = null,
    val endDate: SimpleDate? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val data: JsonObject? = null,
    val sessionExpired: Boolean = false,
) {
    val canApply: Boolean
        get() = branch.selected != null && startDate != null && endDate != null && !isLoading
}

class StatementViewModel(
    private val endpointKey: String,
    private val api: ReportApiService,
    reportRepository: ReportRepository,
    ownBranchId: Long?,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StatementUiState())
    val uiState: StateFlow<StatementUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            when (val result = reportRepository.loadBranchPick(ownBranchId)) {
                is Resource.Success -> {
                    val trx = result.data.trxDate ?: SimpleDate.today()
                    // The web opens every one of the three on the month so far.
                    _uiState.update { it.copy(branch = result.data, startDate = trx.copy(day = 1), endDate = trx) }
                }
                is Resource.Error -> _uiState.update {
                    it.copy(branch = it.branch.copy(loading = false), error = result.message, sessionExpired = result.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onBranch(id: String) = _uiState.update { it.copy(branch = it.branch.pick(id)) }
    fun onStart(date: SimpleDate) = _uiState.update { it.copy(startDate = date) }
    fun onEnd(date: SimpleDate) = _uiState.update { it.copy(endDate = date) }
    fun onError(message: String) = _uiState.update { it.copy(error = message) }
    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    /** Posts [body] (branch_id is added) and keeps the answer's payload. */
    fun apply(body: Map<String, Any>) {
        val branch = _uiState.value.branch.selected ?: return
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, error = null, data = null) }
        viewModelScope.launch {
            val result = call(endpointKey, body + ("branch_id" to branch.id))
            _uiState.update {
                when (result) {
                    is Resource.Success -> it.copy(isLoading = false, data = result.data)
                    is Resource.Error -> it.copy(isLoading = false, error = result.message, sessionExpired = result.isUnauthorized)
                    Resource.Loading -> it
                }
            }
        }
    }

    /** One POST read: `success` decides, the payload is `data.data`; a refusal's message is shown as is. */
    suspend fun call(key: String, body: Map<String, Any>): Resource<JsonObject> = try {
        val response = api.postAny(ReportEndpoints.path(key).orEmpty(), body)
        val root = (response.body() ?: response.errorBody()?.string()?.let { JsonParser.parseString(it) }).jAsObj()
        when {
            response.code() == 401 -> Resource.Error("Your session has expired. Please log in again.", isUnauthorized = true)
            root != null && root.jBool("success") -> Resource.Success(root.jPayload())
            else -> Resource.Error(
                root?.let { it.jStr("message").ifBlank { it.jObj("error")?.jStr("message").orEmpty() } }
                    ?.ifBlank { null } ?: "Could not load the report (${response.code()})."
            )
        }
    } catch (e: IOException) {
        Resource.Error("No internet connection. Please check your network and try again.")
    } catch (e: Exception) {
        Resource.Error("Something went wrong. Please try again.")
    }

    companion object {
        fun factory(context: Context, endpointKey: String) = viewModelFactory {
            initializer {
                val app = context.applicationContext
                StatementViewModel(
                    endpointKey = endpointKey,
                    api = ServiceLocator.provideReportApiService(app),
                    reportRepository = ServiceLocator.provideReportRepository(app),
                    ownBranchId = ServiceLocator.provideSessionManager(app).state.value.settings?.branchId,
                )
            }
        }
    }
}

/** "1,234" / "(1,234)" for a loss — the accounting convention the web uses. */
private fun signed(value: Double): String = if (value < 0) "(${kitMoney(-value)})" else kitMoneyDash(value)

/** The filter bar the three share: branch, the two dates, Apply. */
@Composable
private fun StatementFilters(
    state: StatementUiState,
    vm: StatementViewModel,
    onApply: () -> Unit,
    startLabel: String = "Start Date",
    endLabel: String = "End Date",
    /** Whole months instead of days (Business Summary). */
    months: Boolean = false,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BranchField(state.branch, vm::onBranch)
        if (months) {
            // Business Summary asks for whole months (start_month / end_month),
            // so its two fields pick a month, as on the web -- not a day.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MonthYearField(
                    value = state.startDate.toMonthYear(),
                    onSelected = { vm.onStart(SimpleDate(it.year, it.month, 1)) },
                    label = startLabel,
                    modifier = Modifier.weight(1f),
                )
                MonthYearField(
                    value = state.endDate.toMonthYear(),
                    onSelected = { vm.onEnd(SimpleDate(it.year, it.month, 1)) },
                    label = endLabel,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            DateRangeFields(state.startDate, state.endDate, vm::onStart, vm::onEnd, startLabel = startLabel, endLabel = endLabel)
        }
        FilterActions(onApply = onApply, canApply = state.canApply, isLoading = state.isLoading, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun rememberStatementVm(endpointKey: String): StatementViewModel {
    val context = LocalContext.current
    return viewModel(key = endpointKey, factory = StatementViewModel.factory(context, endpointKey))
}

/** The body under the filters while there is nothing to draw yet. */
@Composable
private fun StatementPending(state: StatementUiState, vm: StatementViewModel, prompt: String, onRetry: () -> Unit): Boolean {
    when {
        state.error != null -> ReportError(state.error, onRetry)
        state.isLoading -> ReportLoading()
        state.data == null -> ReportNote(prompt)
        else -> return false
    }
    return true
}

// ---------------------------------------------------------------- Profit Loss (Date Wise)

/**
 * The trading account a day at a time (web ProfitLossDateWise): per date the
 * cost of what was sold, the sales, and the profit or (loss). The Adjustment
 * line brings the Total onto the Profit & Loss Account's Gross Profit.
 */
@Composable
fun ProfitLossDateWiseScreen(navController: NavHostController, onLogout: () -> Unit) {
    val vm = rememberStatementVm("profitLossDateWise")
    val state by vm.uiState.collectAsStateWithLifecycle()
    LogoutOnExpiry(state.sessionExpired, vm::onSessionExpiredHandled, onLogout)
    val run = {
        val s = state.startDate
        val e = state.endDate
        if (s != null && e != null) {
            if (e.toApi() < s.toApi()) vm.onError("End Date cannot be earlier than Start Date.")
            else vm.apply(mapOf("start_date" to s.toApi(), "end_date" to e.toApi()))
        }
    }
    val data = state.data
    val rows = data?.jObjs("rows").orEmpty()
    val danger = MaterialTheme.appColors.danger
    val totalInk = MaterialTheme.colorScheme.onSecondaryContainer

    fun plCell(o: JsonObject, bold: Boolean = false, ink: Color = Color.Unspecified): ReportTableCell {
        val profit = o.jNum("profit")
        val loss = o.jNum("loss")
        return when {
            profit > 0 -> cellText(kitMoney(profit), bold = bold, color = ink)
            loss > 0 -> cellText("(${kitMoney(loss)})", bold = bold, color = danger)
            else -> cellText("-", bold = bold, color = ink)
        }
    }

    fun footer(label: String, o: JsonObject): List<ReportFooterCell> = listOf(
        ReportFooterCell(cellText(label, TextAlign.End, bold = true, color = totalInk), colSpan = 2),
        ReportFooterCell(cellText(kitMoneyDash(o.jNum("purchase")), TextAlign.End, bold = true, color = totalInk)),
        ReportFooterCell(cellText(kitMoneyDash(o.jNum("sales")), TextAlign.End, bold = true, color = totalInk)),
        ReportFooterCell(plCell(o, bold = true, ink = totalInk)),
    )

    AuthenticatedShell(
        title = "Profit Loss (Date Wise)",
        currentRoute = ParityRoutes.FINANCIAL_STATEMENT,
        navController = navController,
        onLogout = onLogout,
    ) {
        ReportTable(
            columns = listOf(
                ReportColumn<JsonObject>("Sl No", ReportColWidth.Fixed(56.dp), TextAlign.Center) { _, i -> cellText("${i + 1}") },
                ReportColumn<JsonObject>("Date", ReportColWidth.Fixed(100.dp), TextAlign.Center) { r, _ -> cellText(r.jStr("date_display")) },
                ReportColumn<JsonObject>("Total Purchase", ReportColWidth.Fixed(120.dp), TextAlign.End) { r, _ -> cellText(kitMoneyDash(r.jNum("purchase"))) },
                ReportColumn<JsonObject>("Total Sales", ReportColWidth.Fixed(120.dp), TextAlign.End) { r, _ -> cellText(kitMoneyDash(r.jNum("sales"))) },
                ReportColumn<JsonObject>("Profit or Loss", ReportColWidth.Fixed(120.dp), TextAlign.End) { r, _ -> plCell(r) },
            ),
            data = rows,
            noDataMessage = "Dates with no purchase or sale are not listed.",
            footerRows = if (data == null || rows.isEmpty()) emptyList() else listOfNotNull(
                data.jObj("adjustment")?.let { footer("Adjustment (to P&L Gross Profit)", it) },
                footer("Total", data.jObj("totals") ?: JsonObject()),
            ),
            above = {
                StatementFilters(state, vm, run)
                StatementPending(state, vm, "Select a branch and a date range, then tap Apply.", run)
            },
            showTable = data != null && !state.isLoading && state.error == null,
        )
    }
}

// ---------------------------------------------------------------- Monthly Statement

/**
 * Cash in hand, bank and profit for a From–To range on one page (web
 * MonthlyStatement): Opening + Receipts − Payments = Closing for the till,
 * credit business that moved no cash beside it, the bank accounts, then the
 * Profit & Loss Account's own figures for the same range.
 */
@Composable
fun MonthlyStatementScreen(navController: NavHostController, onLogout: () -> Unit) {
    val vm = rememberStatementVm("monthlyStatement")
    val state by vm.uiState.collectAsStateWithLifecycle()
    LogoutOnExpiry(state.sessionExpired, vm::onSessionExpiredHandled, onLogout)
    val run = {
        val s = state.startDate
        val e = state.endDate
        if (s != null && e != null) {
            if (e.toApi() < s.toApi()) vm.onError("End Date cannot be earlier than Start Date.")
            else vm.apply(mapOf("start_date" to s.toApi(), "end_date" to e.toApi()))
        }
    }

    AuthenticatedShell(
        title = "Monthly Statement",
        currentRoute = ParityRoutes.FINANCIAL_STATEMENT,
        navController = navController,
        onLogout = onLogout,
    ) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            StatementFilters(state, vm, run)
            if (!StatementPending(state, vm, "Tap Apply to view the statement.", run)) {
                MonthlyStatementBody(state.data ?: return@Column)
            }
        }
    }
}

@Composable
private fun MonthlyStatementBody(data: JsonObject) {
    val colors = MaterialTheme.appColors
    val cash = data.jObj("cash") ?: JsonObject()
    val memo = data.jObjs("memo")
    val bank = data.jObj("bank") ?: JsonObject()
    val bankRows = bank.jObjs("rows")
    val profit = data.jObj("profit") ?: JsonObject()
    val net = profit.jNum("net_profit")

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StatementBand("Cash in Hand (Opening)", signed(cash.jNum("opening")))
        StatementSide("Cash Receipts", cash.jObjs("credit"), "Total Receipts", cash.jNum("total_credit"))
        StatementSide("Cash Payments", cash.jObjs("debit"), "Total Payments", cash.jNum("total_debit"))
        StatementBand("Cash in Hand (Closing)", signed(cash.jNum("closing")))

        // Business that moved no cash: shown, added to neither side.
        if (memo.any { it.jNum("amount") != 0.0 }) {
            StatementBand("Credit Transactions (No Cash Movement)", null)
            memo.forEach { StatementLine(it.jStr("title"), kitMoney(it.jNum("amount"))) }
        }

        if (bankRows.isNotEmpty()) {
            StatementBand("Bank Accounts", null)
            val totals = bank.jObj("totals") ?: JsonObject()
            val ink = MaterialTheme.colorScheme.onSecondaryContainer
            ReportTable(
                columns = listOf(
                    ReportColumn<JsonObject>("Bank Account", ReportColWidth.Fixed(180.dp)) { r, _ -> cellText(r.jStr("name"), maxLines = 2) },
                    ReportColumn<JsonObject>("Opening", ReportColWidth.Fixed(110.dp), TextAlign.End) { r, _ -> cellText(signed(r.jNum("opening"))) },
                    ReportColumn<JsonObject>("Deposit", ReportColWidth.Fixed(110.dp), TextAlign.End) { r, _ -> cellText(kitMoneyDash(r.jNum("deposit"))) },
                    ReportColumn<JsonObject>("Withdraw", ReportColWidth.Fixed(110.dp), TextAlign.End) { r, _ -> cellText(kitMoneyDash(r.jNum("withdraw"))) },
                    ReportColumn<JsonObject>("Closing", ReportColWidth.Fixed(110.dp), TextAlign.End) { r, _ -> cellText(signed(r.jNum("closing"))) },
                ),
                data = bankRows,
                scrollable = false,
                footerRows = listOf(
                    listOf(
                        ReportFooterCell(cellText("Total", TextAlign.End, bold = true, color = ink)),
                        ReportFooterCell(cellText(signed(totals.jNum("opening")), TextAlign.End, bold = true, color = ink)),
                        ReportFooterCell(cellText(kitMoneyDash(totals.jNum("deposit")), TextAlign.End, bold = true, color = ink)),
                        ReportFooterCell(cellText(kitMoneyDash(totals.jNum("withdraw")), TextAlign.End, bold = true, color = ink)),
                        ReportFooterCell(cellText(signed(totals.jNum("closing")), TextAlign.End, bold = true, color = ink)),
                    ),
                ),
            )
        }

        // The Profit & Loss Account for the same range, read, not re-derived.
        StatementBand("Gross Profit", signed(profit.jNum("gross_profit")))
        if (profit.jNum("other_income") != 0.0) StatementBand("Other Income", kitMoney(profit.jNum("other_income")))
        StatementBand("Expenses", kitMoney(profit.jNum("expenses")), tint = colors.dangerTint)
        StatementBand(
            if (net < 0) "Net Loss" else "Net Profit",
            signed(net),
            tint = if (net < 0) colors.dangerTint else colors.successTint,
        )
    }
}

/** A full-width heading band, the value (when any) beside its label. */
@Composable
private fun StatementBand(label: String, value: String?, tint: Color? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(tint ?: MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.small)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        val ink = MaterialTheme.colorScheme.onSecondaryContainer
        Text(label, fontWeight = AppFontWeight.SemiBold, color = ink, modifier = Modifier.weight(1f))
        if (value != null) Text(value, fontWeight = AppFontWeight.Bold, color = ink)
    }
}

/** One title · amount line under a band. */
@Composable
private fun StatementLine(title: String, amount: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        val ink = MaterialTheme.appColors.textOnScreen
        Text(title, color = ink, modifier = Modifier.weight(1f))
        Text(amount, color = ink, fontWeight = if (bold) AppFontWeight.Bold else AppFontWeight.SemiBold)
    }
}

@Composable
private fun StatementSide(title: String, lines: List<JsonObject>, totalLabel: String, total: Double) {
    StatementBand(title, null)
    lines.forEach { StatementLine(it.jStr("title"), kitMoney(it.jNum("amount"))) }
    StatementBand(totalLabel, kitMoney(total))
}

// ---------------------------------------------------------------- Business Summary

/** One line of the sheet: a section heading, a group, or a total. */
private data class BizLine(
    val section: String? = null,
    val group: JsonObject? = null,
    val label: String = "",
    val values: Map<String, Pair<Double, Double>> = emptyMap(),
)

private val BIZ_SECTIONS = listOf("assets" to "Assets", "liabilities" to "Liabilities", "equity" to "Equity")

/** web businessBlocks(): each section under its heading closing on its total, then the Difference. */
private fun bizLines(data: JsonObject, months: List<String>): List<BizLine> {
    fun totals(key: String) = months.associateWith { m ->
        val v = data.jObj("totals")?.jObj(key)?.jObj(m)
        (v?.jNum("opening") ?: 0.0) to (v?.jNum("closing") ?: 0.0)
    }
    val out = mutableListOf<BizLine>()
    val present = BIZ_SECTIONS.filter { (key, _) -> data.jObj("sections")?.jObjs(key).orEmpty().isNotEmpty() }
    present.forEach { (key, title) ->
        out += BizLine(section = title)
        data.jObj("sections")?.jObjs(key).orEmpty().forEach { g ->
            out += BizLine(group = g, label = g.jStr("name"), values = months.associateWith { m ->
                val v = g.jObj("months")?.jObj(m)
                (v?.jNum("opening") ?: 0.0) to (v?.jNum("closing") ?: 0.0)
            })
        }
        out += BizLine(label = "Total $title", values = totals(key))
    }
    if (present.isNotEmpty()) {
        val a = totals("assets"); val l = totals("liabilities"); val e = totals("equity")
        fun r(x: Double) = Math.round(x * 100) / 100.0
        out += BizLine(label = "Difference", values = months.associateWith { m ->
            r(a.getValue(m).first - l.getValue(m).first - e.getValue(m).first) to
                r(a.getValue(m).second - l.getValue(m).second - e.getValue(m).second)
        })
    }
    return out
}

/**
 * The Balance Sheet one column per month (web BusinessSummary): the first
 * month shows its Opening and Closing, each later month its Closing (it opens
 * at the month before's). A group's name opens its accounts, month by month.
 */
@Composable
fun BusinessSummaryScreen(navController: NavHostController, onLogout: () -> Unit) {
    val vm = rememberStatementVm("businessSummary")
    val state by vm.uiState.collectAsStateWithLifecycle()
    LogoutOnExpiry(state.sessionExpired, vm::onSessionExpiredHandled, onLogout)
    val run = {
        val s = state.startDate
        val e = state.endDate
        if (s != null && e != null) {
            val span = (e.year - s.year) * 12 + (e.month - s.month) + 1
            when {
                span < 1 -> vm.onError("End month cannot be before start month.")
                span > 12 -> vm.onError("Start month to end month can be 12 months at the most.")
                else -> vm.apply(
                    mapOf(
                        "start_month" to "%04d-%02d".format(s.year, s.month),
                        "end_month" to "%04d-%02d".format(e.year, e.month),
                    )
                )
            }
        }
    }
    val data = state.data
    val months = data?.jObjs("months").orEmpty()
    val keys = months.map { it.jStr("month") }
    val lines = remember(data) { if (data == null) emptyList() else bizLines(data, keys) }
    var detail by remember { mutableStateOf<JsonObject?>(null) }
    val totalBg = MaterialTheme.colorScheme.secondaryContainer
    val totalInk = MaterialTheme.colorScheme.onSecondaryContainer
    val link = MaterialTheme.colorScheme.primary

    fun figure(line: BizLine, m: String, closing: Boolean, ink: Color): ReportTableCell {
        val v = line.values[m] ?: return cellText("-")
        return cellText(kitMoneyDash(if (closing) v.second else v.first), bold = line.group == null, color = ink)
    }

    val columns = buildList {
        add(ReportColumn<BizLine>("Description", ReportColWidth.Fixed(200.dp)) { line, _ ->
            val g = line.group
            if (g != null) {
                ReportTableCell.Slot {
                    Text(
                        line.label,
                        color = link,
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth().clickable { detail = g }.padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            } else {
                cellText(line.label, TextAlign.End, bold = true, color = totalInk)
            }
        })
        keys.forEachIndexed { i, m ->
            if (i == 0) {
                add(ReportColumn<BizLine>("Opening", ReportColWidth.Fixed(110.dp), TextAlign.End) { line, _ ->
                    figure(line, m, closing = false, ink = if (line.group == null) totalInk else Color.Unspecified)
                })
            }
            add(ReportColumn<BizLine>("Closing", ReportColWidth.Fixed(110.dp), TextAlign.End) { line, _ ->
                figure(line, m, closing = true, ink = if (line.group == null) totalInk else Color.Unspecified)
            })
        }
    }

    AuthenticatedShell(
        title = "Business Summary",
        currentRoute = ParityRoutes.FINANCIAL_STATEMENT,
        navController = navController,
        onLogout = onLogout,
    ) {
        ReportTable(
            columns = columns,
            data = lines,
            headerGroups = listOf(ReportHeaderGroup("", 1)) + months.mapIndexed { i, m ->
                ReportHeaderGroup(m.jStr("label"), if (i == 0) 2 else 1)
            },
            noDataMessage = "No month in this range has a voucher yet.",
            rowBackground = { line, _ -> if (line.group == null && line.section == null) totalBg else null },
            bandRow = { line, _ ->
                line.section?.let { title ->
                    val band: @Composable () -> Unit = {
                        Text(
                            title,
                            fontWeight = AppFontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    band
                }
            },
            above = {
                StatementFilters(state, vm, run, startLabel = "Start Month", endLabel = "End Month", months = true)
                StatementPending(state, vm, "Pick a branch and a run of months (twelve at the most), then tap Apply.", run)
            },
            showTable = data != null && !state.isLoading && state.error == null,
        )
    }

    val group = detail
    val branchId = state.branch.selected?.id
    if (group != null && branchId != null) {
        BusinessSummaryDetailDialog(vm, branchId, months, group) { detail = null }
    }
}

/** A group's accounts for one month: Opening (the month before's Closing), Movement, Closing. */
@Composable
private fun BusinessSummaryDetailDialog(
    vm: StatementViewModel,
    branchId: Long,
    months: List<JsonObject>,
    group: JsonObject,
    onDismiss: () -> Unit,
) {
    // Opens on the latest month the report shows.
    var month by remember { mutableStateOf(months.lastOrNull()) }
    var result by remember { mutableStateOf<Resource<JsonObject>>(Resource.Loading) }
    LaunchedEffect(month) {
        val m = month ?: return@LaunchedEffect
        result = Resource.Loading
        result = vm.call(
            "businessSummaryDetail",
            mapOf(
                "branch_id" to branchId,
                "year" to (m.jInt("year") ?: 0),
                "month" to (m.jInt("month_no") ?: 0),
                "side" to group.jStr("side"),
                "group" to group.jStr("name"),
            ),
        )
    }
    AppDialog(title = group.jStr("name"), confirmText = "Close", onConfirm = onDismiss, onDismiss = onDismiss, showDismiss = false) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppSelectDropdown(
                label = "Month",
                options = months.map { SelectorOption(it.jStr("month"), it.jStr("label")) },
                selected = month?.let { SelectorOption(it.jStr("month"), it.jStr("label")) },
                onSelected = { pick -> month = months.firstOrNull { it.jStr("month") == pick.id } },
            )
            when (val r = result) {
                Resource.Loading -> ReportLoading()
                is Resource.Error -> ReportError(r.message)
                is Resource.Success -> {
                    val items = r.data.jObjs("items")
                    val total = r.data.jObj("total") ?: JsonObject()
                    val ink = MaterialTheme.colorScheme.onSecondaryContainer
                    ReportTable(
                        columns = listOf(
                            ReportColumn<JsonObject>("SL", ReportColWidth.Fixed(40.dp), TextAlign.Center) { _, i -> cellText("${i + 1}") },
                            ReportColumn<JsonObject>("Account", ReportColWidth.Fixed(160.dp)) { a, _ -> cellText(a.jStr("name"), maxLines = 2) },
                            ReportColumn<JsonObject>("Opening", ReportColWidth.Fixed(104.dp), TextAlign.End) { a, _ -> cellText(kitMoneyDash(a.jNum("opening"))) },
                            ReportColumn<JsonObject>("Movement", ReportColWidth.Fixed(104.dp), TextAlign.End) { a, _ -> cellText(kitMoneyDash(a.jNum("movement"))) },
                            ReportColumn<JsonObject>("Closing", ReportColWidth.Fixed(104.dp), TextAlign.End) { a, _ -> cellText(kitMoneyDash(a.jNum("closing"))) },
                        ),
                        data = items,
                        scrollable = false,
                        noDataMessage = "No accounts found",
                        footerRows = if (items.isEmpty()) emptyList() else listOf(
                            listOf(
                                ReportFooterCell(cellText("Total", bold = true, color = ink), colSpan = 2),
                                ReportFooterCell(cellText(kitMoneyDash(total.jNum("opening")), TextAlign.End, bold = true, color = ink)),
                                ReportFooterCell(cellText(kitMoneyDash(total.jNum("movement")), TextAlign.End, bold = true, color = ink)),
                                ReportFooterCell(cellText(kitMoneyDash(total.jNum("closing")), TextAlign.End, bold = true, color = ink)),
                            ),
                        ),
                    )
                }
            }
        }
    }
}

/** The month a picked day falls in; the current month while none is picked. */
private fun SimpleDate?.toMonthYear(): MonthYear =
    this?.let { MonthYear(it.year, it.month) } ?: MonthYear.current()
