package com.example.cashbookbd.ui.hrm.payroll

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.HrmRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.AppAlertDialog
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.FieldFrame
import com.example.cashbookbd.ui.components.FieldTextInput
import com.example.cashbookbd.ui.components.FormMessage
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.RowIconButton
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.hrm.model.AttendanceSummary
import com.example.cashbookbd.ui.hrm.model.SalaryViewEmployee
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.ceil
import kotlin.math.max

/**
 * Salary Sheet Update — the port of the web's SalarySheetUpdate.tsx: the
 * generated sheet's lines, the loan (and on an overtime sheet the OT amount)
 * editable, a line deleted (`hrms/salary-sheet-row-delete`), an employee not
 * yet on it added, and the whole sheet saved (`hrms/salary-sheet-update`).
 * The server re-reads the attendance and re-prices every line itself, so the
 * figures here are the web's preview, not the posting. The web's drag-to-
 * reorder is not ported: lines keep their saved order.
 */

/** One line of the sheet being edited (web UpdateRow, SalarySheetUpdate.tsx:42-69). */
data class UpdateLine(
    /** The salary payment row id; negative for a line added here. */
    val id: Long,
    val employeeId: Long,
    val isNew: Boolean,
    val name: String,
    val designation: String,
    val employmentType: String,
    val monthlyBasic: Double,
    val monthlyOthers: Double,
    val overtimeMinutes: Double,
    val overtimeAmount: Double,
    val loan: Double,
    val loanText: String,
    val overtimeText: String,
    val monthDays: Double,
    val workingDays: Double,
    val payment: Double,
    val attendanceDeduction: Double,
    val absentDays: Double,
    val unpaidLeaveDays: Double,
    val halfDays: Double,
    val lateCount: Double,
    val lateDeductionDays: Double,
    val earlyOutCount: Double,
    val earlyOutDeductionDays: Double,
    val history: JsonObject,
) {
    val isDailyLabour: Boolean get() = employmentType.lowercase().contains("daily")
}

data class SalarySheetUpdateUiState(
    val isLoading: Boolean = true,
    val isOvertime: Boolean = false,
    val monthDays: Int = 30,
    val lines: List<UpdateLine> = emptyList(),
    val available: List<SalaryViewEmployee> = emptyList(),
    val selectedEmployeeId: String = "",
    val confirmDelete: UpdateLine? = null,
    val deletingId: Long? = null,
    val isSaving: Boolean = false,
    val saved: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    val sessionExpired: Boolean = false,
) {
    private fun prorated(amount: Double, days: Double): Double {
        val md = if (monthDays > 0) monthDays.toDouble() else 30.0
        if (days <= 0.0) return 0.0
        if (days >= md) return amount
        return ceil(amount / md * days / 10.0) * 10.0
    }

    fun basicOf(line: UpdateLine) = prorated(line.monthlyBasic, line.workingDays)
    fun othersOf(line: UpdateLine) = if (isOvertime) 0.0 else prorated(line.monthlyOthers, line.workingDays)
    fun grossOf(line: UpdateLine) = basicOf(line) + othersOf(line) + if (isOvertime) line.overtimeAmount else 0.0
    fun attendanceOf(line: UpdateLine) = if (line.isDailyLabour) 0.0 else line.attendanceDeduction
    fun netOf(line: UpdateLine) = grossOf(line) - line.loan - attendanceOf(line)

    val totalGross: Double get() = lines.sumOf { grossOf(it) }
    val totalLoan: Double get() = lines.sumOf { it.loan }
    val totalAttendance: Double get() = lines.sumOf { attendanceOf(it) }
    val totalNet: Double get() = lines.sumOf { netOf(it) }

    /** Who can still be added: not on the sheet by id or by name (web :438-469). */
    val addable: List<SalaryViewEmployee>
        get() {
            val ids = lines.map { it.employeeId }.toSet()
            val names = lines.map { it.name.trim().lowercase() }.filter { it.isNotBlank() }.toSet()
            return available.filter { it.id !in ids && it.name.trim().lowercase() !in names }
        }
}

class SalarySheetUpdateViewModel(
    private val sourceRow: JsonObject,
    private val hrmRepository: HrmRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SalarySheetUpdateUiState())
    val uiState: StateFlow<SalarySheetUpdateUiState> = _uiState.asStateFlow()

    private val paymentMonth = sourceRow.str("payment_month")
    private val month = paymentMonth.take(2).toIntOrNull() ?: 0
    private val year = paymentMonth.drop(2).take(4).toIntOrNull() ?: 0
    private val branchId: Long = listOf(
        sourceRow.str("branch_id"),
        sourceRow.get("main_trx")?.takeIf { it.isJsonObject }?.asJsonObject?.str("branch_id").orEmpty(),
    ).firstNotNullOfOrNull { it.toLongOrNull()?.takeIf { id -> id > 0 } } ?: 0L
    private var summaries: Map<Long, AttendanceSummary> = emptyMap()

    init {
        load()
    }

    private fun monthDays(): Int {
        if (month !in 1..12 || year <= 0) return 30
        val calendar = Calendar.getInstance()
        calendar.set(year, month - 1, 1)
        return calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    private fun load() {
        viewModelScope.launch {
            val sheet = hrmRepository.sheetLines("hrms/salary-sheet-print", sourceRow)
            if (sheet !is Resource.Success) {
                val error = sheet as? Resource.Error
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = error?.message,
                        sessionExpired = error?.isUnauthorized == true,
                    )
                }
                return@launch
            }
            val lines = sheet.data.lines
            val isOvertime = isOvertimeSheet(sourceRow, lines)
            val monthDays = monthDays()
            // The monthly sheet re-reads the month's attendance (web :305-333).
            summaries = if (!isOvertime && branchId > 0 && month in 1..12) {
                (hrmRepository.monthlySummary(branchId, month, year, monthlyOnly = false) as? Resource.Success)?.data
                    ?: emptyMap()
            } else {
                emptyMap()
            }
            // Who may still be added (web :334-361).
            val available = if (branchId > 0 && month in 1..12) {
                (
                    hrmRepository.salaryView(
                        branchId = branchId,
                        monthId = String.format(java.util.Locale.US, "%02d-%04d", month, year),
                        sheetType = if (isOvertime) "overtime" else "monthly",
                    ) as? Resource.Success
                    )?.data.orEmpty()
            } else {
                emptyList()
            }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isOvertime = isOvertime,
                    monthDays = monthDays,
                    available = available,
                    lines = lines.map { line -> toLine(line, isOvertime, monthDays, available) },
                )
            }
        }
    }

    /** A saved line → an editable one (web :363-436). */
    private fun toLine(row: JsonObject, isOvertime: Boolean, monthDays: Int, available: List<SalaryViewEmployee>): UpdateLine {
        val history = row.history()
        val employee = row.get("employee")?.takeIf { it.isJsonObject }?.asJsonObject
        val employeeId = pickNumber(
            listOf(row, history, employee),
            listOf("employee_id", "hrms_employee_id", "employee_master_id", "id"),
        ).toLong()
        val viewEmployee = available.firstOrNull { it.id == employeeId }
        val summary = summaries[employeeId]
        val workingDays = summary?.let { s ->
            minOf(monthDays.toDouble(), max(0.0, s.payableDays ?: (monthDays - s.deductionDays)))
        } ?: pickNumber(listOf(row, history), listOf("working_days"))
        val basic = row.num("basic_salary")
        val others = if (isOvertime) 0.0 else row.num("others_allowance")
        fun infer(current: Double): Double =
            if (workingDays <= 0 || workingDays >= monthDays) current else ceil(current / workingDays * monthDays / 10.0) * 10.0
        val monthlyBasic = pickNumber(listOf(row, history), listOf("monthly_basic_salary", "employee_basic_salary", "original_basic_salary"))
            .takeIf { it > 0 } ?: viewEmployee?.basicSalary?.takeIf { it > 0 } ?: infer(basic)
        val monthlyOthers = pickNumber(listOf(history, row), listOf("monthly_others_allowance", "employee_others_allowance", "original_others_allowance"))
            .takeIf { it > 0 } ?: viewEmployee?.othersAllowance?.takeIf { it > 0 } ?: infer(others)
        val otAmount = pickNumber(listOf(row, history), listOf("overtime_amount"))
        val loan = row.num("loan_deduction")
        return UpdateLine(
            id = row.str("id").toLongOrNull() ?: 0L,
            employeeId = employeeId,
            isNew = false,
            name = history.str("name").ifBlank { row.str("employee_name") },
            designation = history.str("designation_name"),
            employmentType = row.str("employment_type").ifBlank { history.str("employment_type") }
                .ifBlank { viewEmployee?.employmentType.orEmpty() },
            monthlyBasic = monthlyBasic,
            monthlyOthers = monthlyOthers,
            overtimeMinutes = pickNumber(listOf(row, history), listOf("overtime_minutes")),
            overtimeAmount = otAmount,
            loan = loan,
            loanText = loan.compactNumber(),
            overtimeText = otAmount.compactNumber(),
            monthDays = monthDays.toDouble(),
            workingDays = workingDays,
            payment = row.num("payment_amount"),
            // The saved row holds the real amount; the summary stores 0 (web :415-418).
            attendanceDeduction = pickNumber(listOf(row, history), listOf("attendance_deduction_amount")),
            absentDays = summary?.absentDays ?: row.num("attendance_absent_days"),
            unpaidLeaveDays = summary?.unpaidLeaveDays ?: row.num("attendance_unpaid_leave_days"),
            halfDays = summary?.halfDays ?: row.num("attendance_half_days"),
            lateCount = summary?.lateCount ?: row.num("attendance_late_count"),
            lateDeductionDays = summary?.lateDeductionDays ?: row.num("attendance_late_deduction_days"),
            earlyOutCount = summary?.earlyOutCount ?: row.num("attendance_early_out_count"),
            earlyOutDeductionDays = summary?.earlyOutDeductionDays ?: row.num("attendance_early_out_deduction_days"),
            history = history,
        )
    }

    fun onLoanChanged(id: Long, text: String) = editLine(id) {
        val clean = text.filter { c -> c.isDigit() || c == '.' }
        it.copy(loanText = clean, loan = clean.toDoubleOrNull() ?: 0.0)
    }

    fun onOvertimeChanged(id: Long, text: String) = editLine(id) {
        val clean = text.filter { c -> c.isDigit() || c == '.' }
        it.copy(overtimeText = clean, overtimeAmount = clean.toDoubleOrNull() ?: 0.0)
    }

    private fun editLine(id: Long, change: (UpdateLine) -> UpdateLine) = _uiState.update { state ->
        state.copy(lines = state.lines.map { if (it.id == id) change(it) else it })
    }

    fun onEmployeeSelected(id: String) = _uiState.update { it.copy(selectedEmployeeId = id) }

    /** Adds an employee not yet on the sheet, priced like the web (web :471-543). */
    fun addEmployee() {
        val state = _uiState.value
        val employee = state.available.firstOrNull { it.id.toString() == state.selectedEmployeeId } ?: return
        val summary = summaries[employee.id]
        val md = state.monthDays
        val workingDays = summary?.let { s -> minOf(md.toDouble(), max(0.0, s.payableDays ?: (md - s.deductionDays))) }
            ?: md.toDouble()
        val others = if (state.isOvertime) 0.0 else employee.othersAllowance
        val otMinutes = if (state.isOvertime) summary?.overtimeMinutes ?: 0.0 else 0.0
        val otAmount = if (state.isOvertime) summary?.overtimeAmount ?: 0.0 else 0.0
        val draft = UpdateLine(
            id = -System.currentTimeMillis(),
            employeeId = employee.id,
            isNew = true,
            name = employee.name,
            designation = employee.designationName,
            employmentType = employee.employmentType,
            monthlyBasic = employee.basicSalary,
            monthlyOthers = others,
            overtimeMinutes = otMinutes,
            overtimeAmount = otAmount,
            loan = employee.loanBalance,
            loanText = employee.loanBalance.compactNumber(),
            overtimeText = otAmount.compactNumber(),
            monthDays = md.toDouble(),
            workingDays = workingDays,
            payment = 0.0,
            attendanceDeduction = 0.0,
            absentDays = summary?.absentDays ?: 0.0,
            unpaidLeaveDays = summary?.unpaidLeaveDays ?: 0.0,
            halfDays = summary?.halfDays ?: 0.0,
            lateCount = summary?.lateCount ?: 0.0,
            lateDeductionDays = summary?.lateDeductionDays ?: 0.0,
            earlyOutCount = summary?.earlyOutCount ?: 0.0,
            earlyOutDeductionDays = summary?.earlyOutDeductionDays ?: 0.0,
            history = JsonObject().apply {
                addProperty("id", employee.id)
                addProperty("employee_id", employee.id)
                addProperty("name", employee.name)
                addProperty("designation_name", employee.designationName)
                addProperty("employment_type", employee.employmentType)
                addProperty("salary_sheet_type", if (state.isOvertime) "overtime" else "monthly")
            },
        )
        // The penalty days priced the server's way (web penaltyDeductionAmount, :219-223).
        val penaltyDays = draft.lateDeductionDays + draft.earlyOutDeductionDays
        val baseGross = state.basicOf(draft) + state.othersOf(draft)
        val attendance = if (draft.isDailyLabour || penaltyDays <= 0 || baseGross <= 0) {
            0.0
        } else {
            val perDay = Math.round(baseGross / 30.0 * 100.0) / 100.0
            Math.round(penaltyDays * perDay / 10.0) * 10.0
        }
        _uiState.update {
            it.copy(lines = it.lines + draft.copy(attendanceDeduction = attendance.toDouble()), selectedEmployeeId = "")
        }
    }

    /** A new line just goes; a paid one cannot; a saved one asks first (web :682-695). */
    fun requestDelete(line: UpdateLine) {
        when {
            line.isNew -> _uiState.update { s -> s.copy(lines = s.lines.filterNot { it.id == line.id }) }
            line.payment > 0 -> _uiState.update { it.copy(error = "A paid row cannot be deleted.") }
            else -> _uiState.update { it.copy(confirmDelete = line) }
        }
    }

    fun cancelDelete() = _uiState.update { it.copy(confirmDelete = null) }

    fun confirmDelete() {
        val line = _uiState.value.confirmDelete ?: return
        _uiState.update { it.copy(confirmDelete = null, deletingId = line.id, error = null, message = null) }
        viewModelScope.launch {
            when (val result = hrmRepository.salarySheetRowDelete(sourceRow, line.id)) {
                is Resource.Success -> _uiState.update { s ->
                    val left = s.lines.filterNot { it.id == line.id }
                    // The last line gone leaves no sheet: back to the list (web :717-723).
                    s.copy(deletingId = null, lines = left, message = result.data, saved = left.isEmpty())
                }
                is Resource.Error -> _uiState.update {
                    it.copy(deletingId = null, error = result.message, sessionExpired = it.sessionExpired || result.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    /** The web's Update Salary payload, key for key (web :613-680). */
    fun save() {
        val state = _uiState.value
        if (state.isSaving || state.lines.isEmpty()) return
        val sheetType = if (state.isOvertime) "overtime" else "monthly"
        val body = JsonObject().apply {
            add("row", sourceRow)
            addProperty("salary_sheet_type", sheetType)
            add(
                "employees",
                JsonArray().apply {
                    state.lines.forEachIndexed { index, line ->
                        val serial = index + 1
                        val ot = state.isOvertime
                        add(
                            JsonObject().apply {
                                addProperty("id", if (line.isNew) line.employeeId else line.id)
                                if (line.isNew) add("salary_payment_id", com.google.gson.JsonNull.INSTANCE)
                                else addProperty("salary_payment_id", line.id)
                                addProperty("employee_id", line.employeeId)
                                addProperty("is_new", line.isNew)
                                addProperty("serial_no", serial)
                                addProperty("sequence", serial)
                                addProperty("sort_order", serial)
                                add(
                                    "history",
                                    line.history.deepCopy().apply {
                                        addProperty("serial_no", serial)
                                        addProperty("month_days", line.monthDays)
                                        addProperty("working_days", line.workingDays)
                                        addProperty("monthly_basic_salary", line.monthlyBasic)
                                        addProperty("monthly_others_allowance", line.monthlyOthers)
                                        addProperty("employment_type", line.employmentType)
                                        addProperty("overtime_minutes", if (ot) line.overtimeMinutes else 0.0)
                                        addProperty("overtime_amount", if (ot) line.overtimeAmount else 0.0)
                                        addProperty("salary_sheet_type", sheetType)
                                    },
                                )
                                addProperty("month_days", line.monthDays)
                                addProperty("working_days", line.workingDays)
                                addProperty("monthly_basic_salary", line.monthlyBasic)
                                addProperty("monthly_others_allowance", if (ot) 0.0 else line.monthlyOthers)
                                addProperty("basic_salary", state.basicOf(line))
                                addProperty("others_allowance", state.othersOf(line))
                                addProperty("overtime_minutes", if (ot) line.overtimeMinutes else 0.0)
                                addProperty("overtime_amount", if (ot) line.overtimeAmount else 0.0)
                                addProperty("salary_sheet_type", sheetType)
                                addProperty("loan_deduction", line.loan)
                                addProperty("attendance_deduction_amount", state.attendanceOf(line))
                                addProperty("attendance_absent_days", line.absentDays)
                                addProperty("attendance_unpaid_leave_days", line.unpaidLeaveDays)
                                addProperty("attendance_half_days", line.halfDays)
                                addProperty("attendance_late_count", line.lateCount)
                                addProperty("attendance_late_deduction_days", line.lateDeductionDays)
                                addProperty("attendance_early_out_count", line.earlyOutCount)
                                addProperty("attendance_early_out_deduction_days", line.earlyOutDeductionDays)
                            },
                        )
                    }
                },
            )
        }
        _uiState.update { it.copy(isSaving = true, error = null, message = null) }
        viewModelScope.launch {
            when (val result = hrmRepository.updateSheet("hrms/salary-sheet-update", body)) {
                is Resource.Success -> _uiState.update { it.copy(isSaving = false, saved = true, message = result.data) }
                is Resource.Error -> _uiState.update {
                    it.copy(isSaving = false, error = result.message, sessionExpired = it.sessionExpired || result.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    companion object {
        fun provideFactory(context: Context, sourceRow: JsonObject) = viewModelFactory {
            initializer {
                SalarySheetUpdateViewModel(sourceRow, ServiceLocator.provideHrmRepository(context.applicationContext))
            }
        }
    }
}

/**
 * The update page, drawn inside the Salary Reports screen. [onDone] is called
 * with the server's message after a save (or after the last line is deleted),
 * so the list reloads; [onBack] leaves without saving.
 */
@Composable
fun SalarySheetUpdateView(
    sourceRow: JsonObject,
    title: String,
    onBack: () -> Unit,
    onDone: (String?) -> Unit,
    onSessionExpired: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val viewModel: SalarySheetUpdateViewModel = viewModel(
        key = "salary-sheet-update-" + sourceRow.get("main_trx")?.toString().orEmpty() + sourceRow.str("payment_month"),
        factory = SalarySheetUpdateViewModel.provideFactory(context, sourceRow),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.saved) { if (state.saved) onDone(state.message) }
    LaunchedEffect(state.sessionExpired) { if (state.sessionExpired) onSessionExpired() }

    state.confirmDelete?.let { line ->
        AppAlertDialog(
            title = "Confirm Deletion",
            message = "Delete ${line.name.ifBlank { "this employee" }} from this salary sheet?",
            confirmText = "Delete",
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::cancelDelete,
            dismissText = "Cancel",
            destructive = true,
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RowIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack)
            Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = AppFontWeight.SemiBold)
                Text(
                    if (state.isOvertime) "Overtime Salary" else "Monthly Salary",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.appColors.textOnScreenMuted,
                )
            }
        }
        if (state.isLoading) {
            LoadingState()
            return@Column
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                val options = state.addable.map {
                    SelectorOption(it.id.toString(), it.name + if (it.designationName.isNotBlank()) " - ${it.designationName}" else "")
                }
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppSelectDropdown(
                        label = "Select Employee",
                        options = options,
                        selected = options.firstOrNull { it.id == state.selectedEmployeeId },
                        onSelected = { viewModel.onEmployeeSelected(it.id) },
                        modifier = Modifier.weight(1f),
                    )
                    SecondaryButton(
                        text = "Add Employee",
                        onClick = viewModel::addEmployee,
                        enabled = state.selectedEmployeeId.isNotBlank(),
                    )
                }
                Spacer(Modifier.height(8.dp))
                FormMessage(text = state.error, isError = true)
                FormMessage(text = state.message, isError = false)
                Spacer(Modifier.height(4.dp))
                Row {
                    Total("Gross", state.totalGross, Modifier.weight(1f))
                    Total("Loan", state.totalLoan, Modifier.weight(1f))
                    Total("Att. Ded", state.totalAttendance, Modifier.weight(1f))
                    Total("Net", state.totalNet, Modifier.weight(1f))
                }
            }
            items(state.lines, key = { it.id }) { line ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(line.name.ifBlank { "-" }, style = MaterialTheme.typography.bodyMedium, fontWeight = AppFontWeight.SemiBold)
                                if (line.designation.isNotBlank()) {
                                    Text(line.designation, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            LinkButton(
                                text = if (state.deletingId == line.id) "Deleting…" else "Delete",
                                onClick = { viewModel.requestDelete(line) },
                                enabled = state.deletingId == null && !state.isSaving && line.payment <= 0,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row {
                            Value("Days", "${line.workingDays.compactNumber()}/${line.monthDays.compactNumber()}", Modifier.weight(1f))
                            Value("Monthly Basic", AmountFormat.formatOrDash(line.monthlyBasic), Modifier.weight(1f))
                            Value("Salary", AmountFormat.formatOrDash(state.basicOf(line)), Modifier.weight(1f))
                        }
                        Row {
                            if (state.isOvertime) {
                                Value("OT Hr.", otHours(line.overtimeMinutes), Modifier.weight(1f))
                            } else {
                                Value("Allowance", AmountFormat.formatOrDash(state.othersOf(line)), Modifier.weight(1f))
                            }
                            Value("Gross", AmountFormat.formatOrDash(state.grossOf(line)), Modifier.weight(1f))
                            Value("Att. Ded", if (line.isDailyLabour) "-" else AmountFormat.formatOrDash(line.attendanceDeduction), Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Column(modifier = Modifier.width(110.dp)) {
                                FieldFrame(label = "Loan") {
                                    FieldTextInput(value = line.loanText, onValueChange = { viewModel.onLoanChanged(line.id, it) }, placeholder = "0")
                                }
                            }
                            if (state.isOvertime) {
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.width(110.dp)) {
                                    FieldFrame(label = "OT Amount") {
                                        FieldTextInput(value = line.overtimeText, onValueChange = { viewModel.onOvertimeChanged(line.id, it) }, placeholder = "0")
                                    }
                                }
                            }
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                Text("Net Salary", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(AmountFormat.format(state.netOf(line)), style = MaterialTheme.typography.bodyMedium, fontWeight = AppFontWeight.Bold)
                                if (line.payment > 0) {
                                    Text("Paid ${AmountFormat.format(line.payment)}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
        PrimaryButton(
            text = "Update Salary",
            onClick = viewModel::save,
            enabled = state.lines.isNotEmpty() && !state.isSaving && state.deletingId == null,
            isLoading = state.isSaving,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun Value(label: String, value: String, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Total(label: String, value: Double, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(AmountFormat.format(value), style = MaterialTheme.typography.bodySmall, fontWeight = AppFontWeight.SemiBold)
    }
}
