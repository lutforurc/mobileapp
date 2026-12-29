package com.example.cashbookbd.ui.hrm.payroll

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import com.example.cashbookbd.R
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.DateFormat
import com.example.cashbookbd.core.LocalDigits
import com.example.cashbookbd.core.NavigationLabels
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jArr
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jLong
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.remote.WebApi
import com.example.cashbookbd.data.repository.ReportRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.report.ReportMenu
import com.example.cashbookbd.ui.components.AppAlertDialog
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.CompactFields
import com.example.cashbookbd.ui.components.FilterActions
import com.example.cashbookbd.ui.components.FormMessage
import com.example.cashbookbd.ui.components.HeroSheet
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.StatusTone
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.components.VoucherRef
import com.example.cashbookbd.ui.components.VoucherViewDialog
import com.example.cashbookbd.ui.components.statusToneColor
import com.example.cashbookbd.ui.hrm.HrmMonthField
import com.example.cashbookbd.ui.reports.BranchField
import com.example.cashbookbd.ui.reports.BranchPick
import com.example.cashbookbd.ui.reports.LogoutOnExpiry
import com.example.cashbookbd.ui.reports.ReportColWidth
import com.example.cashbookbd.ui.reports.ReportColumn
import com.example.cashbookbd.ui.reports.ReportFooterCell
import com.example.cashbookbd.ui.reports.ReportHero
import com.example.cashbookbd.ui.reports.ReportTable
import com.example.cashbookbd.ui.reports.ReportTableCell
import com.example.cashbookbd.ui.reports.cellText
import com.example.cashbookbd.ui.reports.kitMoneyDash
import com.example.cashbookbd.ui.reports.loadBranchPick
import com.example.cashbookbd.ui.reports.model.MonthYear
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonObject
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs

// ============================================================================
// Monthly Wage Sheet (web hrms/salary/WageSheet.tsx, API WageSheetController):
// the sheet, its warnings, the month-before comparison, the lock and the salary
// voucher made from the locked sheet. The 30-column paper, its print and the
// department split stay on the web. The lock and voucher buttons ask for
// salary.generate, as the server does.
// ============================================================================

private const val PATH = "hrms/salary-wage-sheet"

/** One worker whose payable moved by a fifth or more. */
internal data class PayChange(val row: JsonObject, val was: Double, val now: Double)

internal data class MonthComparison(
    val before: Double,
    val now: Double,
    val jumps: List<PayChange>,
    val joined: List<JsonObject>,
    val left: List<JsonObject>,
) {
    val worthSeeing: Int get() = jumps.size + joined.size + left.size
}

/** The web's MonthCompare: null when either month has no sheet. */
internal fun compareMonths(rows: List<JsonObject>, previous: List<JsonObject>): MonthComparison? {
    if (rows.isEmpty() || previous.isEmpty()) return null
    val before = previous.associate { it.jLong("employee_id") to it.jNum("payable") }
    val now = rows.associate { it.jLong("employee_id") to it.jNum("payable") }
    return MonthComparison(
        before = before.values.sum(),
        now = now.values.sum(),
        jumps = rows.mapNotNull { row ->
            val was = before[row.jLong("employee_id")] ?: return@mapNotNull null
            val pay = row.jNum("payable")
            val jumped = if (was == 0.0) pay != 0.0 else abs(pay - was) / abs(was) >= 0.2
            if (jumped) PayChange(row, was, pay) else null
        }.sortedByDescending { abs(it.now - it.was) },
        joined = rows.filter { it.jLong("employee_id") !in before },
        left = previous.filter { it.jLong("employee_id") !in now },
    )
}

/** What a sheet's buttons do; [path] is the endpoint's last step. */
internal enum class WageAction(val path: String) { Lock("lock"), Unlock("unlock"), Post("post") }

/** A loaded sheet, with the branch and month it was loaded FOR — the filters may have moved on since. */
internal data class LoadedWageSheet(val branchId: Long, val month: MonthYear, val data: JsonObject, val previous: List<JsonObject>) {
    val rows: List<JsonObject> = data.jObjs("rows")
    val comparison: MonthComparison? = compareMonths(rows, previous)
}

internal data class WageSheetUiState(
    val pick: BranchPick = BranchPick(),
    val month: MonthYear = MonthYear.current().previous(),
    val loading: Boolean = false,
    val sheet: LoadedWageSheet? = null,
    val message: String? = null,
    val isError: Boolean = false,
    val pending: WageAction? = null,
    val acting: Boolean = false,
    val sessionExpired: Boolean = false,
)

internal class WageSheetViewModel(
    private val api: WebApi,
    private val reports: ReportRepository,
    private val ownBranchId: Long?,
    val canGenerate: Boolean,
) : ViewModel() {
    private val _uiState = MutableStateFlow(WageSheetUiState())
    val uiState: StateFlow<WageSheetUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            when (val r = reports.loadBranchPick(ownBranchId)) {
                is Resource.Success -> _uiState.update { it.copy(pick = r.data) }
                is Resource.Error -> _uiState.update { it.copy(pick = BranchPick(loading = false)).failed(r) }
                Resource.Loading -> Unit
            }
        }
    }

    fun onBranch(id: String) = _uiState.update { it.copy(pick = it.pick.pick(id)) }
    fun onMonth(month: MonthYear) = _uiState.update { it.copy(month = month) }
    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }
    fun ask(action: WageAction?) = _uiState.update { if (it.acting) it else it.copy(pending = action) }

    fun load() {
        val state = _uiState.value
        val branch = state.pick.selectedId ?: return
        if (state.loading) return
        _uiState.update { it.copy(loading = true, message = null) }
        viewModelScope.launch { fetch(branch, state.month) }
    }

    /** The month and the one before it, side by side; the sheet does not wait on the older one failing. */
    private suspend fun fetch(branch: Long, month: MonthYear) {
        val older = viewModelScope.async { api.post(PATH, body(branch, month.previous())) }
        when (val r = api.post(PATH, body(branch, month))) {
            is Resource.Success -> {
                val previous = (older.await() as? Resource.Success)?.data?.jPayload()?.jObjs("rows").orEmpty()
                _uiState.update { it.copy(loading = false, sheet = LoadedWageSheet(branch, month, r.data.jPayload(), previous)) }
            }
            // The sheet goes too: a failed reload must not leave old buttons under a new month.
            is Resource.Error -> _uiState.update { it.copy(loading = false, sheet = null).failed(r) }
            Resource.Loading -> Unit
        }
    }

    /** Lock, unlock or post the sheet on screen, then read it again whatever the answer was. */
    fun confirm() {
        val state = _uiState.value
        val action = state.pending ?: return
        val sheet = state.sheet ?: return
        if (state.acting) return
        _uiState.update { it.copy(acting = true, message = null) }
        viewModelScope.launch {
            val r = api.post("$PATH/${action.path}", body(sheet.branchId, sheet.month))
            _uiState.update {
                val done = it.copy(acting = false, pending = null, loading = true)
                when (r) {
                    is Resource.Success -> done.copy(message = r.data.jStr("message"), isError = false)
                    is Resource.Error -> done.failed(r)
                    Resource.Loading -> done
                }
            }
            fetch(sheet.branchId, sheet.month)
        }
    }

    private fun WageSheetUiState.failed(r: Resource.Error) =
        copy(message = r.message, isError = true, sessionExpired = sessionExpired || r.isUnauthorized)

    private fun body(branch: Long, month: MonthYear) = JsonObject().apply {
        addProperty("branch_id", branch)
        addProperty("month_id", month.toParam().replace('/', '-'))
    }

    companion object {
        fun factory(context: Context) = viewModelFactory {
            initializer {
                val app = context.applicationContext
                val session = ServiceLocator.provideSessionManager(app)
                WageSheetViewModel(
                    api = ServiceLocator.provideWebApi(app),
                    reports = ServiceLocator.provideReportRepository(app),
                    ownBranchId = session.state.value.settings?.branchId,
                    canGenerate = session.canAny(listOf("salary.generate")),
                )
            }
        }
    }
}

@Composable
fun WageSheetScreen(navController: NavHostController, onLogout: () -> Unit) {
    val context = LocalContext.current
    val vm: WageSheetViewModel = viewModel(factory = WageSheetViewModel.factory(context))
    val state by vm.uiState.collectAsStateWithLifecycle()
    var voucher by remember { mutableStateOf<VoucherRef?>(null) }
    val sheet = state.sheet
    val rows = sheet?.rows.orEmpty()

    LogoutOnExpiry(state.sessionExpired, vm::onSessionExpiredHandled, onLogout)

    AuthenticatedShell(
        title = "Monthly Wage Sheet",
        currentRoute = Routes.REPORTS,
        navController = navController,
        onLogout = onLogout,
    ) {
        HeroSheet(
            hero = {
                ReportHero(
                    figure = sheet?.takeIf { rows.isNotEmpty() }?.let { kitMoneyDash(rows.sumOf { r -> r.jNum("payable") }) },
                    label = sheet?.let { stringResource(R.string.wage_total_payable, monthName(it.month)) }.orEmpty(),
                    placeholder = monthName(state.month),
                )
            },
        ) {
            ReportTable(
                columns = remember(sheet) { wageColumns() },
                data = rows,
                footerRows = remember(sheet) { listOf(wageTotals(rows)) },
                showTable = rows.isNotEmpty(),
                reloading = state.loading && sheet != null,
                above = {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = ScreenGutter, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(Spacing.field),
                    ) {
                        BranchField(state.pick, vm::onBranch)
                        CompactFields { HrmMonthField("Month", state.month, vm::onMonth, Modifier.fillMaxWidth()) }
                        FilterActions(
                            onApply = vm::load,
                            canApply = state.pick.selectedId != null && !state.loading,
                            isLoading = state.loading,
                        )
                        FormMessage(state.message, isError = state.isError)
                        if (state.loading && sheet == null) LoadingState()
                        sheet?.let { SheetNotes(it, vm.canGenerate, vm::ask) { v -> voucher = v } }
                    }
                },
            )
        }
    }

    val pending = state.pending
    if (pending != null && sheet != null) {
        val month = monthName(sheet.month)
        AppAlertDialog(
            title = stringResource(pending.label()),
            message = when (pending) {
                WageAction.Lock -> stringResource(R.string.wage_lock_ask, month)
                WageAction.Unlock -> stringResource(R.string.wage_unlock_ask, month)
                WageAction.Post -> listOfNotNull(
                    stringResource(R.string.wage_post_ask, month),
                    stringResource(R.string.wage_post_ask_changed).takeIf { sheet.data.jObj("lock")?.jBool("changed") == true },
                    stringResource(R.string.wage_post_ask_end),
                ).joinToString(" ")
            },
            confirmText = stringResource(pending.label()),
            onConfirm = vm::confirm,
            onDismiss = { vm.ask(null) },
            dismissText = "Cancel",
            isLoading = state.acting,
        )
    }
    voucher?.let { VoucherViewDialog(it, onDismiss = { voucher = null }) }
}

private fun WageAction.label(): Int = when (this) {
    WageAction.Lock -> R.string.wage_lock
    WageAction.Unlock -> R.string.wage_unlock
    WageAction.Post -> R.string.wage_post
}

/** "November 2026", the month in the screen's language. */
private fun monthName(month: MonthYear): String =
    month.toDisplay().split(' ').let { (name, year) -> "${NavigationLabels.of(name)} $year" }

private fun JsonObject.worker(): String =
    (if (LocalDigits.isBangla) jStr("name_local") else "").ifBlank { jStr("name") }

private fun signed(value: Double): String =
    (if (value > 0) "+" else if (value < 0) "−" else "") + AmountFormat.format(abs(value))

// ------------------------------------------------------------------ the notes

/** What is worth knowing before the sheet is paid from, in the web's order. */
@Composable
private fun SheetNotes(sheet: LoadedWageSheet, canGenerate: Boolean, ask: (WageAction) -> Unit, onVoucher: (VoucherRef) -> Unit) {
    val rows = sheet.rows
    val attendance = sheet.data.jObj("attendance")
    val lock = sheet.data.jObj("lock")

    if (attendance?.jBool("not_started") == true) {
        Note(StatusTone.Warning, stringResource(R.string.wage_no_attendance))
    } else if (rows.isEmpty()) {
        Note(StatusTone.Info, stringResource(R.string.wage_no_worker))
    }
    if (rows.isNotEmpty()) sheet.comparison?.let { CompareNote(it, sheet.month) }

    if (lock != null) {
        LockNote(lock, canGenerate, ask, onVoucher)
    } else if (canGenerate && rows.isNotEmpty()) {
        SecondaryButton(
            stringResource(R.string.wage_lock),
            onClick = { ask(WageAction.Lock) },
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Filled.Lock,
            compact = true,
        )
    }

    if (attendance?.jBool("incomplete") == true) {
        Note(
            StatusTone.Warning,
            stringResource(
                R.string.wage_incomplete,
                DateFormat.branch(attendance.jStr("window_end")),
                DateFormat.branch(attendance.jStr("month_end")),
            ),
        )
    }
    val gaps = rows.filter { it.jNum("missing_days") > 0 }
    if (gaps.isNotEmpty()) {
        Note(
            StatusTone.Warning,
            stringResource(R.string.wage_gaps, gaps.size, gaps.sumOf { it.jInt("missing_days") ?: 0 }),
        ) {
            gaps.forEach { row ->
                val dates = row.jArr("missing_dates").map { it.asString }
                Detail(
                    stringResource(R.string.wage_gap_line, row.worker(), row.jInt("missing_days") ?: 0) + " " +
                        dates.take(12).joinToString(", ") + if (dates.size > 12) " …" else "",
                )
            }
        }
    }
    if (rows.isNotEmpty()) sheet.data.jObj("voucher")?.let { VoucherMatchNote(it) }
}

@Composable
private fun CompareNote(c: MonthComparison, month: MonthYear) {
    val previous = monthName(month.previous())
    val headline = stringResource(
        R.string.wage_compare, previous, AmountFormat.format(c.before), AmountFormat.format(c.now), signed(c.now - c.before),
    )
    if (c.worthSeeing == 0) {
        Note(StatusTone.Info, headline + "\n" + stringResource(R.string.wage_compare_quiet))
        return
    }
    Note(StatusTone.Info, headline + "\n" + stringResource(R.string.wage_compare_items, c.worthSeeing), startOpen = true) {
        if (c.jumps.isNotEmpty()) {
            FigureRow(stringResource(R.string.wage_compare_jumps), listOf(previous, monthName(month), "Difference"), head = true)
            c.jumps.forEach {
                FigureRow(
                    it.row.worker(),
                    listOf(AmountFormat.format(it.was), AmountFormat.format(it.now), signed(it.now - it.was)),
                    tone = if (it.now < it.was) StatusTone.Danger else StatusTone.Success,
                )
            }
        }
        if (c.joined.isNotEmpty()) Detail(stringResource(R.string.wage_compare_joined, c.joined.joinToString(", ") { it.worker() }))
        if (c.left.isNotEmpty()) Detail(stringResource(R.string.wage_compare_left, c.left.joinToString(", ") { it.worker() }))
    }
}

@Composable
private fun LockNote(lock: JsonObject, canGenerate: Boolean, ask: (WageAction) -> Unit, onVoucher: (VoucherRef) -> Unit) {
    val changed = lock.jBool("changed")
    val posted = lock.jObj("posted")
    val live = posted?.jBool("active") == true
    val at = lock.jStr("locked_at")
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            NoteLine(
                StatusTone.Neutral,
                stringResource(R.string.wage_locked, lock.jStr("locked_by"), DateFormat.auto(at) ?: at) +
                    lock.jStr("note").let { if (it.isBlank()) "" else " ($it)" },
                Icons.Filled.Lock,
            )
            if (changed) {
                NoteLine(
                    StatusTone.Danger,
                    stringResource(
                        R.string.wage_lock_changed,
                        AmountFormat.format(lock.jNum("payable_total")),
                        AmountFormat.format(lock.jNum("live_payable_total")),
                    ),
                )
            }
            if (posted != null) {
                val ref = VoucherRef(posted.jStr("vr_no"), posted.jLong("main_trx_id") ?: 0L)
                NoteLine(
                    if (live) StatusTone.Success else StatusTone.Warning,
                    stringResource(if (live) R.string.wage_posted else R.string.wage_posted_cancelled),
                )
                if (live && ref.no.isNotBlank()) LinkButton(ref.no, onClick = { onVoucher(ref) })
            }
            if (canGenerate) {
                // A cancelled voucher can be made again; the server clears what it left behind.
                if (!live) {
                    SecondaryButton(
                        stringResource(R.string.wage_post),
                        onClick = { ask(WageAction.Post) },
                        modifier = Modifier.fillMaxWidth(),
                        compact = true,
                    )
                }
                if (lock.jBool("can_unlock")) {
                    SecondaryButton(
                        stringResource(R.string.wage_unlock),
                        onClick = { ask(WageAction.Unlock) },
                        modifier = Modifier.fillMaxWidth(),
                        compact = true,
                    )
                }
            }
        }
    }
}

/** The sheet against what the month's salary vouchers actually hold. */
@Composable
private fun VoucherMatchNote(v: JsonObject) {
    val sheetTotal = AmountFormat.format(v.jNum("sheet_total"))
    val postedTotal = AmountFormat.format(v.jNum("posted_total"))
    val mismatches = v.jObjs("mismatches")
    val unposted = v.jInt("unposted") ?: 0
    when {
        !v.jBool("posted") -> Note(StatusTone.Info, stringResource(R.string.wage_not_posted, sheetTotal))
        mismatches.isEmpty() && unposted == 0 ->
            Note(StatusTone.Success, stringResource(R.string.wage_match, sheetTotal, postedTotal))
        else -> Note(
            StatusTone.Danger,
            listOfNotNull(
                stringResource(R.string.wage_mismatch, sheetTotal, postedTotal, signed(v.jNum("difference"))),
                stringResource(R.string.wage_mismatch_unposted, unposted).takeIf { unposted > 0 },
                stringResource(R.string.wage_mismatch_differ, mismatches.size).takeIf { mismatches.isNotEmpty() },
            ).joinToString("\n"),
            startOpen = mismatches.size in 1..5,
            details = if (mismatches.isEmpty()) null else ({
                FigureRow("Employee", listOf(stringResource(R.string.wage_sheet), "Voucher", "Difference"), head = true)
                mismatches.forEach {
                    FigureRow(
                        it.jStr("name"),
                        listOf(AmountFormat.format(it.jNum("sheet")), AmountFormat.format(it.jNum("posted")), signed(it.jNum("difference"))),
                        tone = StatusTone.Danger,
                    )
                }
            }),
        )
    }
}

/** One message card; with [details] it opens and closes on a tap, as the web's do. */
@Composable
private fun Note(tone: StatusTone, text: String, startOpen: Boolean = false, details: (@Composable () -> Unit)? = null) {
    var open by rememberSaveable(text) { mutableStateOf(startOpen) }
    Card(Modifier.fillMaxWidth()) {
        Column(
            (if (details != null) Modifier.clickable { open = !open } else Modifier).fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NoteLine(tone, text, modifier = Modifier.weight(1f))
                if (details != null) {
                    Icon(
                        if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = stringResource(if (open) R.string.wage_hide else R.string.wage_show),
                        tint = MaterialTheme.appColors.textMuted,
                    )
                }
            }
            if (open) details?.invoke()
        }
    }
}

@Composable
private fun NoteLine(
    tone: StatusTone,
    text: String,
    icon: ImageVector = when (tone) {
        StatusTone.Success -> Icons.Filled.CheckCircle
        StatusTone.Danger, StatusTone.Warning -> Icons.Filled.Warning
        else -> Icons.Filled.Info
    },
    modifier: Modifier = Modifier,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, tint = statusToneColor(tone), modifier = Modifier.size(18.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (tone == StatusTone.Danger) MaterialTheme.appColors.dangerText else MaterialTheme.appColors.text,
        )
    }
}

@Composable
private fun Detail(text: String) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.text)

/** A name with three figures beside it; the last one carries the [tone]. */
@Composable
private fun FigureRow(name: String, figures: List<String>, head: Boolean = false, tone: StatusTone? = null) {
    val style = MaterialTheme.typography.bodySmall
    val weight = if (head) AppFontWeight.Bold else null
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1.4f), style = style, fontWeight = weight, color = MaterialTheme.appColors.text)
        figures.forEachIndexed { i, figure ->
            Text(
                figure,
                Modifier.weight(1f),
                style = style,
                fontWeight = weight,
                textAlign = TextAlign.End,
                color = when (tone.takeIf { i == figures.lastIndex }) {
                    StatusTone.Danger -> MaterialTheme.appColors.dangerText
                    null -> MaterialTheme.appColors.text
                    else -> statusToneColor(tone!!)
                },
            )
        }
    }
}

// ------------------------------------------------------------------ the table

/** Which columns, in what order and under what heading: the report's own config. */
private val CONFIG by lazy { ReportMenu.byKey("hrmWageSheet")!! }

/** Counted, not money: shown without forced decimals. */
private val COUNTS = setOf("working_days", "present_days", "absent_days", "ot_hours")

private fun figure(key: String, value: Double): String = when {
    key !in COUNTS -> kitMoneyDash(value)
    value % 1.0 == 0.0 -> AmountFormat.format(value, 0)
    else -> AmountFormat.format(value, 2)
}

private fun wageColumns(): List<ReportColumn<JsonObject>> =
    listOf(
        ReportColumn<JsonObject>("Sl", ReportColWidth.Fixed(44.dp), TextAlign.Center) { _, i ->
            cellText((i + 1).toString(), TextAlign.Center)
        },
    ) + CONFIG.columnOrder.map { key ->
        val header = CONFIG.columnLabels[key] ?: key
        if (key in CONFIG.textColumns) {
            ReportColumn(header, ReportColWidth.Fixed(if (key == "card_no") 84.dp else 140.dp)) { row, _ ->
                cellText((if (key == "name") row.worker() else row.jStr(key)).ifBlank { "-" }, maxLines = 2)
            }
        } else {
            ReportColumn(header, ReportColWidth.Fixed(88.dp), TextAlign.End) { row, _ ->
                cellText(figure(key, row.jNum(key)), TextAlign.End, bold = key == "payable")
            }
        }
    }

private fun wageTotals(rows: List<JsonObject>): List<ReportFooterCell> =
    listOf(
        ReportFooterCell(ReportTableCell.Empty),
        ReportFooterCell(cellText("Total", TextAlign.Start, bold = true)),
    ) + CONFIG.columnOrder.drop(1).map { key ->
        ReportFooterCell(
            if (key in CONFIG.textColumns) ReportTableCell.Empty
            else cellText(figure(key, rows.sumOf { it.jNum(key) }), TextAlign.End, bold = true),
        )
    }
