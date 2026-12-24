package com.example.cashbookbd.ui.hrm.payroll

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.HrmRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.FieldFrame
import com.example.cashbookbd.ui.components.FieldTextInput
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Salary Generate priced by the component engine — the port of the web's
 * ComponentSalaryGenerate.tsx.
 *
 * Every figure is what POST `hrms/salary/preview` answered; the screen only
 * sends adjustments back (a loan or other deduction typed over, an employee
 * taken off). Nothing the server priced is recomputed here — two formulas is
 * exactly what the engine exists to end (web ComponentSalaryGenerate.tsx:26-37).
 * Shown only where `hrms/salary/engine` answers "components" for the branch.
 */

/** What the clerk typed over a row (web RowDraft, ComponentSalaryGenerate.tsx:57-62). */
data class ComponentDraft(
    val loan: String,
    val others: String,
    val removed: Boolean = false,
)

data class ComponentSalaryUiState(
    val rows: List<ComponentPreviewRow> = emptyList(),
    val drafts: Map<Long, ComponentDraft> = emptyMap(),
    val isLoading: Boolean = false,
    val searched: Boolean = false,
    val isGenerating: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    val sessionExpired: Boolean = false,
) {
    fun draftOf(row: ComponentPreviewRow): ComponentDraft =
        drafts[row.employeeId] ?: ComponentDraft(
            loan = row.loanDeduction.compactNumber(),
            others = row.othersDeduction.compactNumber(),
        )

    /** The server's deductions with the typed loan / other swapped in (web :178-200). */
    fun totalDeductionOf(row: ComponentPreviewRow): Double {
        val draft = draftOf(row)
        return row.totalDeduction - row.loanDeduction - row.othersDeduction +
            (draft.loan.toDoubleOrNull() ?: 0.0) + (draft.others.toDoubleOrNull() ?: 0.0)
    }

    fun netOf(row: ComponentPreviewRow): Double = row.gross - totalDeductionOf(row)

    val payableRows: List<ComponentPreviewRow> get() = rows.filterNot { draftOf(it).removed }

    val totalGross: Double get() = payableRows.sumOf { it.gross }
    val totalAttendance: Double get() = payableRows.sumOf { it.attendanceDeduction }
    val totalNet: Double get() = payableRows.sumOf { netOf(it) }

    /** Earning heads in the order the server priced them (web :108-124). */
    val earningColumns: List<Pair<String, String>>
        get() = rows.flatMap { it.components }.filter { it.type == "earning" }
            .distinctBy { it.code }.map { it.code to it.name }

    /** Revision deduction heads without a column of their own (web :131-150). */
    val deductionColumns: List<Pair<String, String>>
        get() = rows.flatMap { it.components }
            .filter { it.type == "deduction" && it.code !in FIXED_DEDUCTION_CODES }
            .distinctBy { it.code }.map { it.code to it.name }
}

class ComponentSalaryViewModel(private val hrmRepository: HrmRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(ComponentSalaryUiState())
    val uiState: StateFlow<ComponentSalaryUiState> = _uiState.asStateFlow()

    fun clear() = _uiState.update { ComponentSalaryUiState() }

    private fun filterBody(
        branchId: Long,
        monthId: String,
        sheetType: String,
        levelIds: List<String>,
        departmentId: String,
    ) = JsonObject().apply {
        addProperty("branch_id", branchId)
        add("level_ids", JsonArray().apply { levelIds.forEach { id -> id.toLongOrNull()?.let { add(it) } } })
        addProperty("department_id", departmentId)
        addProperty("month_id", monthId)
        addProperty("salary_sheet_type", sheetType)
    }

    /** The web's Search (ComponentSalaryGenerate.tsx:217-241). */
    fun preview(branchId: Long, monthId: String, sheetType: String, levelIds: List<String>, departmentId: String) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, error = null, message = null, drafts = emptyMap()) }
        viewModelScope.launch {
            when (val result = hrmRepository.payrollPreview(filterBody(branchId, monthId, sheetType, levelIds, departmentId))) {
                is Resource.Success -> _uiState.update {
                    it.copy(isLoading = false, searched = true, rows = result.data)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        searched = true,
                        rows = emptyList(),
                        error = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onLoanChanged(row: ComponentPreviewRow, value: String) = _uiState.update { state ->
        state.copy(drafts = state.drafts + (row.employeeId to state.draftOf(row).copy(loan = value.filter { it.isDigit() || it == '.' })))
    }

    fun onOthersChanged(row: ComponentPreviewRow, value: String) = _uiState.update { state ->
        state.copy(drafts = state.drafts + (row.employeeId to state.draftOf(row).copy(others = value.filter { it.isDigit() || it == '.' })))
    }

    fun remove(row: ComponentPreviewRow) = _uiState.update { state ->
        state.copy(drafts = state.drafts + (row.employeeId to state.draftOf(row).copy(removed = true)))
    }

    /** generate-v2 with the payable ids, the changed deductions and who was taken off (web :243-300). */
    fun generate(branchId: Long, monthId: String, sheetType: String, levelIds: List<String>, departmentId: String) {
        val state = _uiState.value
        if (state.isGenerating || state.payableRows.isEmpty()) return
        _uiState.update { it.copy(isGenerating = true, error = null, message = null) }
        viewModelScope.launch {
            val body = filterBody(branchId, monthId, sheetType, levelIds, departmentId).apply {
                add("employee_ids", JsonArray().apply { state.payableRows.forEach { add(it.employeeId) } })
                add(
                    "adjustments",
                    JsonArray().apply {
                        state.payableRows.forEach { row ->
                            val draft = state.drafts[row.employeeId] ?: return@forEach
                            val loan = draft.loan.toDoubleOrNull() ?: 0.0
                            if (loan != row.loanDeduction) {
                                add(adjustment(row.employeeId, "loan_deduction", loan))
                            }
                            val others = draft.others.toDoubleOrNull() ?: 0.0
                            if (others != row.othersDeduction) {
                                add(adjustment(row.employeeId, "other_deduction", others))
                            }
                        }
                    },
                )
                add(
                    "excluded_employee_ids",
                    JsonArray().apply {
                        state.drafts.filterValues { it.removed }.keys.forEach { add(it) }
                    },
                )
            }
            when (val result = hrmRepository.payrollGenerate(body)) {
                is Resource.Success -> _uiState.update {
                    ComponentSalaryUiState(message = result.data)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isGenerating = false,
                        error = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    private fun adjustment(employeeId: Long, code: String, amount: Double) = JsonObject().apply {
        addProperty("employee_id", employeeId)
        addProperty("component_code", code)
        addProperty("amount", amount)
    }

    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer {
                ComponentSalaryViewModel(ServiceLocator.provideHrmRepository(context.applicationContext))
            }
        }
    }
}

/** The priced rows, one card each, and the web's footer totals. */
fun LazyListScope.componentSalaryItems(
    state: ComponentSalaryUiState,
    onLoanChanged: (ComponentPreviewRow, String) -> Unit,
    onOthersChanged: (ComponentPreviewRow, String) -> Unit,
    onRemove: (ComponentPreviewRow) -> Unit,
) {
    if (state.searched && state.payableRows.isEmpty() && !state.isLoading) {
        item {
            Text(
                text = "No eligible employees for this month.",
                color = MaterialTheme.appColors.textOnScreenMuted,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
    val earnings = state.earningColumns
    val deductions = state.deductionColumns
    items(state.payableRows, key = { it.employeeId }) { row ->
        ComponentRowCard(
            row = row,
            state = state,
            earnings = earnings,
            deductions = deductions,
            onLoanChanged = { onLoanChanged(row, it) },
            onOthersChanged = { onOthersChanged(row, it) },
            onRemove = { onRemove(row) },
        )
        Spacer(Modifier.height(8.dp))
    }
    if (state.payableRows.isNotEmpty()) {
        item {
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            TotalLine("Total Employees:", state.payableRows.size.toString())
            TotalLine("Total Salary:", AmountFormat.format(state.totalGross))
            TotalLine("Att. Deduction:", AmountFormat.format(state.totalAttendance))
            TotalLine("Net Total:", AmountFormat.format(state.totalNet), bold = true)
        }
    }
}

@Composable
private fun TotalLine(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) AppFontWeight.Bold else AppFontWeight.SemiBold,
        )
    }
}

@Composable
private fun ComponentRowCard(
    row: ComponentPreviewRow,
    state: ComponentSalaryUiState,
    earnings: List<Pair<String, String>>,
    deductions: List<Pair<String, String>>,
    onLoanChanged: (String) -> Unit,
    onOthersChanged: (String) -> Unit,
    onRemove: () -> Unit,
) {
    val draft = state.draftOf(row)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(row.name, style = MaterialTheme.typography.bodyMedium, fontWeight = AppFontWeight.SemiBold)
                    val sub = listOf(row.designation, row.cardNo.takeIf { it.isNotBlank() }?.let { "Card $it" })
                        .filterNot { it.isNullOrBlank() }.joinToString("  •  ")
                    if (sub.isNotBlank()) {
                        Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                LinkButton(text = "Remove", onClick = onRemove)
            }
            Spacer(Modifier.height(6.dp))
            Pair("Days", "${row.payableDays.compactNumber()}/${row.monthDays.compactNumber()}").let { (l, v) -> Figure(l, v) }
            // One line per earning head, in the server's order; a per-day head
            // says how it was counted (web :345-373).
            earnings.forEach { (code, name) ->
                val line = row.components.firstOrNull { it.code == code }
                val detail = if (line?.calculationType == "per_day") {
                    " (${line.quantity.compactNumber()} days × ${AmountFormat.format(line.rate)})"
                } else {
                    ""
                }
                Figure(name, AmountFormat.formatOrDash(row.amountOf(code)) + detail)
                if (code == "attendance_bonus" && row.attendanceBonusNote.isNotBlank()) {
                    Text(
                        row.attendanceBonusNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.appColors.danger,
                    )
                }
            }
            Figure("Total", AmountFormat.format(row.gross), bold = true)
            Figure("Att. Ded", if (row.isDailyLabour) "-" else AmountFormat.formatOrDash(row.attendanceDeduction))
            Figure("Revenue Stamp", AmountFormat.formatOrDash(row.amountOf("revenue_stamp")))
            deductions.forEach { (code, name) -> Figure(name, AmountFormat.formatOrDash(row.amountOf(code))) }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Column(modifier = Modifier.width(120.dp)) {
                    FieldFrame(label = "Loan Ded.") {
                        FieldTextInput(value = draft.loan, onValueChange = onLoanChanged, placeholder = "0")
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.width(120.dp)) {
                    FieldFrame(label = "Other Ded.") {
                        FieldTextInput(value = draft.others, onValueChange = onOthersChanged, placeholder = "0")
                    }
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text("Net Salary", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(AmountFormat.format(state.netOf(row)), style = MaterialTheme.typography.bodyMedium, fontWeight = AppFontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun Figure(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = if (bold) AppFontWeight.Bold else AppFontWeight.Normal)
    }
}
