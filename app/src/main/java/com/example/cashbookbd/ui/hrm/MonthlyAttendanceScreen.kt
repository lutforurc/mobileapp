package com.example.cashbookbd.ui.hrm

import com.example.cashbookbd.ui.components.AppTab
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.CardShape
import com.example.cashbookbd.ui.theme.muted
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.brand
import com.example.cashbookbd.ui.theme.AppFontWeight
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.LoadingOverlay
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.HrmRepository
import com.example.cashbookbd.data.repository.ReportRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.hrm.model.MonthlySummaryRow
import com.example.cashbookbd.ui.reports.model.BranchOption
import com.example.cashbookbd.ui.reports.model.MonthYear
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

/** One matrix row: an employee and their day → glyph map. */
data class MatrixRow(
    val employeeId: Long,
    val name: String,
    val serial: String,
    val days: Map<Int, String>,
    /**
     * Days marked at another branch, day → branch name. The status glyph still
     * says what the day was; the outline says where it was given.
     */
    val otherBranchDays: Map<Int, String> = emptyMap(),
    /** Manual days, day → who entered / changed it (web 72ba1150). */
    val manualDays: Map<Int, com.example.cashbookbd.ui.hrm.model.ManualEntryNote> = emptyMap(),
)

data class MonthlyAttendanceUiState(
    val branches: List<BranchOption> = emptyList(),
    val selectedBranch: BranchOption? = null,
    val isBranchesLoading: Boolean = false,

    val monthYear: MonthYear = MonthYear.current(),
    /** Departments to pick from; blank id = All Department (web 2026-12-31). */
    val departments: List<com.example.cashbookbd.ui.reports.model.SelectorOption> = emptyList(),
    val departmentId: String = "",
    /** 0 = Matrix (opens first, as on the web since 66ed1d6f), 1 = Summary. */
    val tab: Int = 0,

    val isLoading: Boolean = false,
    val error: String? = null,
    val loaded: Boolean = false,
    val summaryRows: List<MonthlySummaryRow> = emptyList(),
    val matrixRows: List<MatrixRow> = emptyList(),
    val daysInMonth: Int = 30,

    val sessionExpired: Boolean = false,
) {
    val canLoad: Boolean get() = selectedBranch != null && !isLoading
}

class MonthlyAttendanceViewModel(
    private val hrmRepository: HrmRepository,
    private val reportRepository: ReportRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MonthlyAttendanceUiState())
    val uiState: StateFlow<MonthlyAttendanceUiState> = _uiState.asStateFlow()

    init {
        loadBranches()
        loadDepartments()
    }

    /** Opens on the department with the lowest id, as the web does: a big branch's whole month is slow. */
    private fun loadDepartments() {
        viewModelScope.launch {
            val result = hrmRepository.payrollFilterOptions()
            if (result is Resource.Success) {
                val list = result.data.departments
                val first = list.minByOrNull { it.id.toLongOrNull() ?: Long.MAX_VALUE }
                _uiState.update { it.copy(departments = list, departmentId = it.departmentId.ifBlank { first?.id.orEmpty() }) }
            }
        }
    }

    fun onDepartmentSelected(id: String) = _uiState.update { it.copy(departmentId = id, loaded = false) }

    private fun loadBranches() {
        _uiState.update { it.copy(isBranchesLoading = true) }
        viewModelScope.launch {
            when (val result = reportRepository.getBranches()) {
                is Resource.Success -> _uiState.update {
                    it.copy(
                        isBranchesLoading = false,
                        branches = result.data.branches,
                        selectedBranch = it.selectedBranch ?: result.data.branches.firstOrNull(),
                    )
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isBranchesLoading = false,
                        error = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onBranchSelected(branch: BranchOption) =
        _uiState.update { it.copy(selectedBranch = branch, loaded = false) }

    fun onMonthSelected(monthYear: MonthYear) =
        _uiState.update { it.copy(monthYear = monthYear, loaded = false) }

    fun onTabSelected(tab: Int) = _uiState.update { it.copy(tab = tab) }

    fun load() {
        val state = _uiState.value
        val branch = state.selectedBranch ?: return
        if (state.isLoading) return

        val calendar = Calendar.getInstance()
        calendar.set(state.monthYear.year, state.monthYear.month - 1, 1)
        val daysInMonth = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
        val monthPart = String.format(Locale.US, "%02d", state.monthYear.month)
        val dateFrom = "${state.monthYear.year}-$monthPart-01"
        val dateTo = "${state.monthYear.year}-$monthPart-" +
            String.format(Locale.US, "%02d", daysInMonth)

        _uiState.update { it.copy(isLoading = true, error = null, daysInMonth = daysInMonth) }
        viewModelScope.launch {
            val summary = hrmRepository.monthlySummaryRows(
                branchId = branch.id,
                month = state.monthYear.month,
                year = state.monthYear.year,
                departmentId = state.departmentId,
            )
            if (summary is Resource.Error) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = summary.message,
                        sessionExpired = it.sessionExpired || summary.isUnauthorized,
                    )
                }
                return@launch
            }

            val cells = hrmRepository.attendanceMatrix(
                branchId = branch.id,
                dateFrom = dateFrom,
                dateTo = dateTo,
                departmentId = state.departmentId,
            )
            if (cells is Resource.Error) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = cells.message,
                        sessionExpired = it.sessionExpired || cells.isUnauthorized,
                    )
                }
                return@launch
            }

            // Group day cells per employee. A leave row wins over a same-day
            // entry (server may send both when leave overlaps an entry).
            val byEmployee = LinkedHashMap<Long, MatrixRow>()
            (cells as Resource.Success).data.forEach { cell ->
                val existing = byEmployee[cell.employeeId]
                val glyph = glyphFor(cell.status, cell.approvalStatus)
                val days = existing?.days.orEmpty().toMutableMap()
                val otherDays = existing?.otherBranchDays.orEmpty().toMutableMap()
                val manualDays = existing?.manualDays.orEmpty().toMutableMap()
                val current = days[cell.day]
                if (current == null || glyph == GLYPH_LEAVE) {
                    days[cell.day] = glyph
                    if (cell.manual != null) manualDays[cell.day] = cell.manual else manualDays.remove(cell.day)
                    // Marked at another site — flagged rather than hidden,
                    // because this branch pays for the day.
                    if (cell.otherBranchName.isNotBlank()) {
                        otherDays[cell.day] = cell.otherBranchName
                    } else {
                        otherDays.remove(cell.day)
                    }
                }
                byEmployee[cell.employeeId] = MatrixRow(
                    employeeId = cell.employeeId,
                    name = existing?.name?.ifBlank { cell.employeeName } ?: cell.employeeName,
                    serial = existing?.serial?.ifBlank { cell.employeeSerial } ?: cell.employeeSerial,
                    days = days,
                    otherBranchDays = otherDays,
                    manualDays = manualDays,
                )
            }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    loaded = true,
                    summaryRows = (summary as Resource.Success).data,
                    // The web sorts by numeric employee serial, then name.
                    matrixRows = byEmployee.values.sortedWith(
                        compareBy(
                            { row -> row.serial.toDoubleOrNull() ?: Double.MAX_VALUE },
                            { row -> row.name },
                        )
                    ),
                )
            }
        }
    }

    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                MonthlyAttendanceViewModel(
                    hrmRepository = ServiceLocator.provideHrmRepository(appContext),
                    reportRepository = ServiceLocator.provideReportRepository(appContext),
                )
            }
        }
    }
}

// The web matrix's status glyphs.
private const val GLYPH_LEAVE = "L"

private fun glyphFor(status: String, approvalStatus: String): String {
    if (approvalStatus.equals("rejected", ignoreCase = true)) return "✕"
    return when (status.lowercase(Locale.US)) {
        "present", "early_out" -> "✓"
        "late" -> "!"
        "absent", "rejected" -> "✕"
        "leave" -> GLYPH_LEAVE
        "holiday", "weekly_holiday" -> "○"
        "half_day" -> "½"
        else -> "•"
    }
}

/**
 * Monthly Attendance — the web page's two tabs: the per-employee summary and
 * the day-by-day glyph matrix ("Attendance for the Month of …").
 */
@Composable
fun MonthlyAttendanceScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val viewModel: MonthlyAttendanceViewModel =
        viewModel(factory = MonthlyAttendanceViewModel.provideFactory(context))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.sessionExpired) {
        LaunchedEffect(Unit) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    AuthenticatedShell(
        title = "Monthly Attendance",
        currentRoute = Routes.HRM,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.padding(horizontal = ScreenGutter, vertical = 8.dp)) {
                HrmBranchDropdown(
                    branches = state.branches,
                    selected = state.selectedBranch,
                    isLoading = state.isBranchesLoading,
                    onSelected = viewModel::onBranchSelected,
                )
                if (state.departments.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    val departments = listOf(com.example.cashbookbd.ui.reports.model.SelectorOption("", "All Department")) + state.departments
                    com.example.cashbookbd.ui.components.AppSelectDropdown(
                        label = "Department",
                        options = departments,
                        selected = departments.firstOrNull { it.id == state.departmentId },
                        onSelected = { viewModel.onDepartmentSelected(it.id) },
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    HrmMonthField(
                        label = "Month / Year",
                        value = state.monthYear,
                        onSelected = viewModel::onMonthSelected,
                        modifier = Modifier.weight(1f),
                    )
                    PrimaryButton(
                        text = "Load",
                        onClick = viewModel::load,
                        enabled = state.canLoad,
                        isLoading = state.isLoading,
                    )
                }
                state.error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodySmall)
                }
            }

            TabRow(selectedTabIndex = state.tab) {
                AppTab(
                    selected = state.tab == 0,
                    onClick = { viewModel.onTabSelected(0) },
                    text = { Text("Month Matrix") },
                )
                AppTab(
                    selected = state.tab == 1,
                    onClick = { viewModel.onTabSelected(1) },
                    text = { Text("Summary") },
                )
            }

            Box(modifier = Modifier.fillMaxSize()) {
                when {
                    // First load only: a reload keeps the last result up under the overlay.
                    state.isLoading && !state.loaded -> Box(
                        Modifier.fillMaxSize().padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) { LoadingState() }

                    !state.loaded -> Box(
                        Modifier.fillMaxSize().padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "Choose your filters, then tap Load.",
                            color = MaterialTheme.appColors.textOnScreenMuted,
                        )
                    }

                    state.tab == 0 -> MatrixTab(state)

                    else -> SummaryTab(state)
                }
                // Over the result, not in it: the rows stay put while it reloads.
                LoadingOverlay(state.isLoading && state.loaded)
            }
        }
    }
}

@Composable
private fun SummaryTab(state: MonthlyAttendanceUiState) {
    if (state.summaryRows.isEmpty()) {
        EmptyNote("No attendance summary for this month.")
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 24.dp),
    ) {
        items(state.summaryRows, key = { it.employeeId }) { row ->
            SummaryCard(
                title = row.employeeName +
                    row.employeeSerial.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty(),
                present = row.presentDays,
                paidLeave = row.paidLeaveDays,
                unpaidLeave = row.unpaidLeaveDays,
                absent = row.absentDays,
                late = row.lateCount,
                earlyOut = row.earlyOutCount,
                halfDay = row.halfDays,
                payable = row.payableDays,
                deduction = row.deductionDays,
            )
            Spacer(Modifier.height(8.dp))
        }
        // The web's totals footer, as a closing card over every row.
        item {
            val rows = state.summaryRows
            SummaryCard(
                title = "Total",
                present = rows.sumOf { it.presentDays },
                paidLeave = rows.sumOf { it.paidLeaveDays },
                unpaidLeave = rows.sumOf { it.unpaidLeaveDays },
                absent = rows.sumOf { it.absentDays },
                late = rows.sumOf { it.lateCount },
                earlyOut = rows.sumOf { it.earlyOutCount },
                halfDay = rows.sumOf { it.halfDays },
                payable = rows.sumOf { it.payableDays },
                deduction = rows.sumOf { it.deductionDays },
            )
        }
    }
}

@Composable
private fun SummaryCard(
    title: String,
    present: Double,
    paidLeave: Double,
    unpaidLeave: Double,
    absent: Double,
    late: Double,
    earlyOut: Double,
    halfDay: Double,
    payable: Double,
    deduction: Double,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = AppFontWeight.SemiBold,
            )
            Spacer(Modifier.height(6.dp))
            Row {
                LabelValue("Present", present.dash(), Modifier.weight(1f))
                LabelValue("Paid Lv", paidLeave.dash(), Modifier.weight(1f))
                LabelValue("Unpaid Lv", unpaidLeave.dash(), Modifier.weight(1f))
                LabelValue("Absent", absent.dash(), Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            Row {
                LabelValue("Late", late.dash(), Modifier.weight(1f))
                LabelValue("Early Out", earlyOut.dash(), Modifier.weight(1f))
                LabelValue("Half Day", halfDay.dash(), Modifier.weight(1f))
                LabelValue("Payable", payable.dash(), Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            Row {
                LabelValue("Deduction", deduction.dash(), Modifier.weight(1f))
                Spacer(Modifier.weight(3f))
            }
        }
    }
}

private val NAME_COL = 128.dp
private val DAY_COL = 30.dp
private val TOTAL_COL = 48.dp

/** The web's per-day counting weight: worked/holiday/leave 1, half day ½. */
private fun glyphWeight(glyph: String?): Double = when (glyph) {
    "✓", "!", "○", GLYPH_LEAVE -> 1.0
    "½" -> 0.5
    else -> 0.0
}

/** The web's formatTotal: integers plain, fractions to one decimal; a nought is a dash. */
private fun formatTotal(value: Double): String =
    if (value == 0.0) {
        "-"
    } else if (value == value.toLong().toDouble()) {
        value.toLong().toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }

@Composable
private fun MatrixTab(state: MonthlyAttendanceUiState) {
    if (state.matrixRows.isEmpty()) {
        EmptyNote("No attendance entries for this month.")
        return
    }
    val hScroll = rememberScrollState()
    val days = (1..state.daysInMonth).toList()
    // A manual day, tapped: who entered it and when (the web's hover tooltip).
    var manualShown by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Pair<String, com.example.cashbookbd.ui.hrm.model.ManualEntryNote>?>(null) }
    manualShown?.let { (title, note) ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { manualShown = null },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { manualShown = null }) { Text("Close") } },
            title = { Text(title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (note.corrected) "Face · corrected by hand" else "Manual entry", fontWeight = AppFontWeight.Bold)
                    if (!note.corrected) {
                        Text("Entered by", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted)
                        Text(note.enteredBy, fontWeight = AppFontWeight.SemiBold)
                        if (note.enteredAt.isNotBlank()) Text(com.example.cashbookbd.core.DateFormat.auto(note.enteredAt) ?: note.enteredAt)
                    }
                    if (note.corrected) {
                        Text("Machine", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted)
                        Text(note.machineTimes.ifBlank { "machine time not recorded" }, fontWeight = AppFontWeight.SemiBold)
                        Text("Now", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted)
                        Text(note.nowTimes, fontWeight = AppFontWeight.SemiBold)
                    }
                    if (note.changedBy.isNotBlank()) {
                        Text("Last changed by", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted)
                        Text(note.changedBy, fontWeight = AppFontWeight.SemiBold)
                        Text(com.example.cashbookbd.core.DateFormat.auto(note.changedAt) ?: note.changedAt)
                    }
                }
            },
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = androidx.compose.ui.res.stringResource(com.example.cashbookbd.R.string.hrm_month_attendance_title, state.monthYear.toDisplay()),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = AppFontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        // Header: employee column + one column per day, sharing one scroll state
        // with every body row so the grid pans as a unit.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(vertical = 6.dp),
        ) {
            Text(
                text = "Employee",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = AppFontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.width(NAME_COL).padding(start = 16.dp),
            )
            Row(modifier = Modifier.horizontalScroll(hScroll)) {
                days.forEach { day ->
                    Text(
                        text = day.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = AppFontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(DAY_COL),
                    )
                }
                Text(
                    text = "Total",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = AppFontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(TOTAL_COL),
                )
            }
        }
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(state.matrixRows, key = { it.employeeId }) { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = row.name,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(NAME_COL).padding(start = 16.dp),
                    )
                    Row(modifier = Modifier.horizontalScroll(hScroll)) {
                        days.forEach { day ->
                            val glyph = row.days[day] ?: "-"
                            // An outline, not a tint: the status colour still
                            // says what the day was; the ring says it was
                            // marked at another branch.
                            val elsewhere = row.otherBranchDays.containsKey(day)
                            val manual = row.manualDays[day]
                            Box(
                                modifier = Modifier.width(DAY_COL).then(
                                    if (manual != null) Modifier.clickable { manualShown = "${row.name} · $day" to manual } else Modifier
                                ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    // "*" marks a manual day, "✎" a face day corrected by hand; tap for who and when.
                                    text = when {
                                        manual == null -> glyph
                                        manual.corrected -> "$glyph✎"
                                        else -> "$glyph*"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center,
                                    color = when (glyph) {
                                        "✕" -> MaterialTheme.appColors.dangerText
                                        // Pink, not red or amber (web 8608682):
                                        // late shared its colour with absent
                                        // here, and the two were being told
                                        // apart by their glyph alone. The
                                        // palette's highlight pink is the one
                                        // hue this legend has not spent.
                                        "!" -> MaterialTheme.brand.highlight["pink"]
                                            ?: MaterialTheme.appColors.dangerText
                                        "✓" -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onBackground
                                    },
                                    modifier = if (elsewhere) {
                                        Modifier
                                            .border(
                                                width = 1.dp,
                                                color = MaterialTheme.colorScheme.primary,
                                                shape = CardShape,
                                            )
                                            .padding(horizontal = 4.dp)
                                    } else {
                                        Modifier
                                    },
                                )
                            }
                        }
                        // The web's per-employee Total column.
                        Text(
                            text = formatTotal(days.sumOf { glyphWeight(row.days[it]) }),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = AppFontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(TOTAL_COL),
                        )
                    }
                }
            }
            // The web's day-total footer row, plus the grand total.
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Total",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = AppFontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(NAME_COL).padding(start = 16.dp),
                    )
                    Row(modifier = Modifier.horizontalScroll(hScroll)) {
                        days.forEach { day ->
                            Text(
                                text = formatTotal(
                                    state.matrixRows.sumOf { glyphWeight(it.days[day]) }
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = AppFontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(DAY_COL),
                            )
                        }
                        Text(
                            text = formatTotal(
                                state.matrixRows.sumOf { row ->
                                    days.sumOf { glyphWeight(row.days[it]) }
                                }
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = AppFontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(TOTAL_COL),
                        )
                    }
                }
            }
            item {
                Text(
                    text = "✓ Present   ! Late   ✕ Absent   L Leave   ○ Holiday   ½ Half Day",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.appColors.textOnScreenMuted,
                    modifier = Modifier.padding(16.dp),
                )
                if (state.matrixRows.any { it.manualDays.isNotEmpty() }) {
                    Text(
                        text = "* Manual entry, ✎ face day corrected by hand: tap the day to see who and when.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.appColors.textOnScreenMuted,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                // A screen cannot be hovered over, so the branches the boxed
                // days came from are named once beneath the legend instead.
                val otherBranches = state.matrixRows
                    .flatMap { it.otherBranchDays.values }
                    .distinct()
                if (otherBranches.isNotEmpty()) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(
                            com.example.cashbookbd.R.string.hrm_boxed_marks,
                            otherBranches.joinToString(", "),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.appColors.textOnScreenMuted,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyNote(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.appColors.textOnScreenMuted)
    }
}

/** Counts render as the report tables do: 0 shows as a dash. */
private fun Double.dash(): String =
    if (this == 0.0) "-" else if (this == toLong().toDouble()) toLong().toString() else toString()
