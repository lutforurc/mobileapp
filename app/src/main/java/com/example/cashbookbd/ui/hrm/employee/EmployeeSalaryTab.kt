package com.example.cashbookbd.ui.hrm.employee

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.HrmAttendanceRepository
import com.example.cashbookbd.data.repository.IdName
import com.example.cashbookbd.data.repository.PayLine
import com.example.cashbookbd.data.repository.SalaryRevision
import com.example.cashbookbd.data.repository.WageSplit
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.AppAlertDialog
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.FieldFrame
import com.example.cashbookbd.ui.components.FieldTextInput
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.RowIconButton
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.hrm.HrmMonthField
import com.example.cashbookbd.ui.reports.model.MonthYear
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.google.gson.JsonArray
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.roundToLong

/** The first of next month: a new revision opens there by default (web SalaryTab.tsx:56-60, 80). */
private fun nextMonth(): MonthYear {
    val c = Calendar.getInstance().apply { add(Calendar.MONTH, 1) }
    return MonthYear(year = c.get(Calendar.YEAR), month = c.get(Calendar.MONTH) + 1)
}

private fun MonthYear.firstDay(): String = String.format(java.util.Locale.US, "%04d-%02d-01", year, month)

private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** "2027-01-01" -> "Jan 2027" (web formatMonth). */
private fun monthLabel(raw: String): String {
    val parts = raw.take(10).split('-')
    val year = parts.getOrNull(0)?.toIntOrNull() ?: return raw.ifBlank { "—" }
    val month = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..12 } ?: return raw
    return "${MONTHS[month - 1]} $year"
}

data class EmployeeSalaryUiState(
    val isLoading: Boolean = true,
    val revisions: List<SalaryRevision> = emptyList(),
    val wageSplit: WageSplit? = null,
    val components: List<PayLine> = emptyList(),
    val structures: List<IdName> = emptyList(),
    val structureId: String = "",
    val effectiveFrom: MonthYear = nextMonth(),
    val note: String = "",
    val drafts: List<PayLine> = emptyList(),
    val grossInput: String = "",
    val cancelTarget: SalaryRevision? = null,
    val deleteTarget: SalaryRevision? = null,
    val isSaving: Boolean = false,
    val isCancelling: Boolean = false,
    val isDeleting: Boolean = false,
    /** The grade's structure pays: its heads shown read-only, nothing to edit (web SalaryTab locked). */
    val locked: Boolean = false,
    val message: String? = null,
    val error: String? = null,
) {
    val live: List<SalaryRevision> get() = revisions.filterNot { it.isCancelled }
    val cancelled: List<SalaryRevision> get() = revisions.filter { it.isCancelled }

    /** Pay heads not on the draft yet (web `available`). */
    val available: List<PayLine>
        get() = drafts.map { it.componentId }.toSet().let { chosen -> components.filter { it.componentId !in chosen } }

    private val basic: Double get() = drafts.firstOrNull { it.code == "basic" }?.amount?.toDoubleOrNull() ?: 0.0

    /** A percent head is that share of Basic, as the server prices it. */
    fun monthlyOf(line: PayLine): Double =
        if (line.isPercent) Math.round(basic * (line.percent.toDoubleOrNull() ?: 0.0)) / 100.0
        else line.amount.toDoubleOrNull() ?: 0.0

    /** Earnings only; a per-day head's money depends on days present, so it is left out. */
    val gross: Double get() = drafts.filter { !it.isDeduction && !it.isPerDay }.sumOf { monthlyOf(it) }
    val perDayRate: Double get() = drafts.filter { it.isPerDay }.sumOf { it.amount.toDoubleOrNull() ?: 0.0 }
}

class EmployeeSalaryViewModel(
    private val employeeId: String,
    private val repository: HrmAttendanceRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(EmployeeSalaryUiState())
    val uiState: StateFlow<EmployeeSalaryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val components = (repository.salaryComponents() as? Resource.Success)?.data.orEmpty()
            val structures = (repository.salaryStructures() as? Resource.Success)?.data.orEmpty()
            _uiState.update { it.copy(components = components, structures = structures) }
            loadRevisions()
        }
    }

    private suspend fun loadRevisions() {
        when (val r = repository.salaryRevisions(employeeId)) {
            is Resource.Success -> _uiState.update { s ->
                val next = s.copy(isLoading = false, revisions = r.data.revisions, wageSplit = r.data.wageSplit)
                // A fresh form starts from the LATEST revision, not today's: a
                // raise saved for next month is the newest pay (web SalaryTab.tsx:107-150).
                if (next.drafts.isNotEmpty() || next.locked) next
                else next.live.maxByOrNull { it.effectiveFrom }?.let { latest ->
                    next.copy(drafts = latest.lines, structureId = latest.structureId.ifBlank { next.structureId })
                } ?: next
            }
            is Resource.Error -> _uiState.update { it.copy(isLoading = false, error = r.message) }
            Resource.Loading -> Unit
        }
    }

    fun onStructure(option: SelectorOption) {
        _uiState.update { it.copy(structureId = option.id) }
        if (option.id.isBlank()) return
        viewModelScope.launch {
            when (val r = repository.structureLines(option.id)) {
                is Resource.Success -> if (r.data.isNotEmpty()) _uiState.update { it.copy(drafts = r.data) }
                is Resource.Error -> _uiState.update { it.copy(error = r.message.ifBlank { "Could not load the structure" }) }
                Resource.Loading -> Unit
            }
        }
    }

    fun onMonth(value: MonthYear) = _uiState.update { it.copy(effectiveFrom = value) }
    fun onNote(value: String) = _uiState.update { it.copy(note = value) }
    fun onGross(value: String) = _uiState.update { it.copy(grossInput = value.filter { c -> c.isDigit() || c == '.' }) }

    fun add(line: PayLine) = _uiState.update { s ->
        s.copy(drafts = s.drafts + line.copy(sortOrder = (s.drafts.size + 1) * 10))
    }

    fun remove(line: PayLine) = _uiState.update { s ->
        s.copy(
            drafts = s.drafts.filterNot { it.componentId == line.componentId }
                .mapIndexed { i, d -> d.copy(sortOrder = (i + 1) * 10) },
        )
    }

    fun onAmount(line: PayLine, value: String) = editLine(line) { it.copy(amount = value.filter { c -> c.isDigit() || c == '.' }) }
    fun onPercent(line: PayLine, value: String) = editLine(line) { it.copy(percent = value.filter { c -> c.isDigit() || c == '.' }) }

    private fun editLine(line: PayLine, change: (PayLine) -> PayLine) = _uiState.update { s ->
        s.copy(drafts = s.drafts.map { if (it.componentId == line.componentId) change(it) else it })
    }

    /**
     * The branch's wage split (web SalaryTab.tsx:315-372): the fixed allowances
     * come off the gross first, Basic is what is left over the divisor, House
     * Rent a share of Basic. The heads land in the table and stay editable.
     */
    fun splitGross() {
        val s = _uiState.value
        val split = s.wageSplit ?: return
        val total = s.grossInput.toDoubleOrNull() ?: 0.0
        if (total <= 0) return
        val basic = ((total - split.medical - split.transport - split.food) / split.divisor).roundToLong()
        if (basic <= 0) {
            _uiState.update { it.copy(error = "The gross is too small for this branch's allowances.") }
            return
        }
        val houseRent = (basic * split.houseRentPercent / 100).roundToLong()
        val wanted = linkedMapOf(
            "basic" to basic.toDouble(),
            "house_rent" to houseRent.toDouble(),
            "medical_allowance" to split.medical,
            "conveyance" to split.transport,
            "lunch_bill" to split.food,
        )
        val next = s.drafts.toMutableList()
        wanted.forEach { (code, amount) ->
            if (amount <= 0 && code != "basic") return@forEach
            val text = HrmAttendanceRepository.plain(amount)
            val at = next.indexOfFirst { it.code == code }
            if (at >= 0) {
                next[at] = next[at].copy(amount = text)
            } else {
                s.components.firstOrNull { it.code == code }?.let { c ->
                    next += c.copy(amount = text, percent = "", sortOrder = (next.size + 1) * 10)
                }
            }
        }
        _uiState.update { it.copy(drafts = next, error = null) }
    }

    /** Opens a revision nobody has been paid on for correction (web SalaryTab.tsx:274-294). */
    fun edit(revision: SalaryRevision) {
        val parts = revision.effectiveFrom.take(7).split('-')
        _uiState.update {
            it.copy(
                drafts = revision.lines,
                structureId = revision.structureId,
                effectiveFrom = MonthYear(
                    year = parts.getOrNull(0)?.toIntOrNull() ?: it.effectiveFrom.year,
                    month = parts.getOrNull(1)?.toIntOrNull() ?: it.effectiveFrom.month,
                ),
                note = revision.note,
                message = "Editing the ${monthLabel(revision.effectiveFrom)} revision — Save writes over it.",
                error = null,
            )
        }
    }

    /**
     * Grade mode (web SalaryTab gradeStructureId): the grade's structure fills
     * the draft, read-only; leaving it goes back to the employee's latest revision.
     */
    fun lockTo(structureId: String?) {
        val wasLocked = _uiState.value.locked
        if (structureId.isNullOrBlank()) {
            if (wasLocked) {
                _uiState.update { it.copy(locked = false, drafts = emptyList(), structureId = "") }
                viewModelScope.launch { loadRevisions() }
            }
            return
        }
        _uiState.update { it.copy(locked = true, structureId = structureId) }
        viewModelScope.launch {
            when (val r = repository.structureLines(structureId)) {
                is Resource.Success -> _uiState.update { it.copy(drafts = r.data) }
                is Resource.Error -> _uiState.update { it.copy(error = r.message.ifBlank { "Could not load the structure" }) }
                Resource.Loading -> Unit
            }
        }
    }

    fun askDelete(revision: SalaryRevision) = _uiState.update { it.copy(deleteTarget = revision) }
    fun dismissDelete() = _uiState.update { it.copy(deleteTarget = null) }

    /** For good -- the server allows it only when no salary sheet used it. */
    fun confirmDelete() {
        val target = _uiState.value.deleteTarget ?: return
        _uiState.update { it.copy(isDeleting = true) }
        viewModelScope.launch {
            val r = repository.purgeSalaryRevision(employeeId, target.id)
            _uiState.update {
                it.copy(
                    isDeleting = false,
                    deleteTarget = null,
                    message = (r as? Resource.Success)?.data,
                    error = (r as? Resource.Error)?.message?.ifBlank { "Could not delete the salary revision" },
                    drafts = if (r is Resource.Success && !it.locked) emptyList() else it.drafts,
                )
            }
            if (r is Resource.Success) loadRevisions()
        }
    }

    fun askCancel(revision: SalaryRevision) = _uiState.update { it.copy(cancelTarget = revision) }
    fun dismissCancel() = _uiState.update { it.copy(cancelTarget = null) }

    fun confirmCancel() {
        val target = _uiState.value.cancelTarget ?: return
        _uiState.update { it.copy(isCancelling = true) }
        viewModelScope.launch {
            val r = repository.deleteSalaryRevision(employeeId, target.id)
            _uiState.update {
                it.copy(
                    isCancelling = false,
                    cancelTarget = null,
                    message = (r as? Resource.Success)?.data,
                    error = (r as? Resource.Error)?.message?.ifBlank { "The revision could not be cancelled" },
                    drafts = if (r is Resource.Success) emptyList() else it.drafts,
                )
            }
            if (r is Resource.Success) loadRevisions()
        }
    }

    /** Appends (or, on the same month, replaces) a revision (web SalaryTab.tsx:374-423). */
    fun save() {
        val s = _uiState.value
        if (s.isSaving) return
        if (s.drafts.isEmpty()) {
            _uiState.update { it.copy(error = "Add at least one pay head.", message = null) }
            return
        }
        val payload = JsonObject().apply {
            if (s.structureId.isBlank()) add("structure_id", JsonNull.INSTANCE) else addProperty("structure_id", s.structureId)
            addProperty("effective_from", s.effectiveFrom.firstDay())
            addProperty("note", s.note)
            add(
                "components",
                JsonArray().apply {
                    s.drafts.forEach { d ->
                        add(
                            JsonObject().apply {
                                addProperty("component_id", d.componentId.toLongOrNull() ?: 0L)
                                if (d.isPercent) {
                                    addProperty("amount", s.monthlyOf(d))
                                    if (d.percent.isBlank()) add("percent", JsonNull.INSTANCE) else addProperty("percent", d.percent)
                                } else {
                                    addProperty("amount", d.amount.ifBlank { "0" })
                                }
                                addProperty("prorate", if ((d.prorate.toDoubleOrNull() ?: 0.0) != 0.0) 1 else 0)
                                addProperty("sort_order", d.sortOrder)
                            },
                        )
                    }
                },
            )
        }
        _uiState.update { it.copy(isSaving = true, error = null, message = null) }
        viewModelScope.launch {
            when (val r = repository.saveSalaryRevision(employeeId, payload)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isSaving = false, message = r.data, note = "", drafts = emptyList()) }
                    loadRevisions()
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isSaving = false, error = r.message.ifBlank { "Failed to save salary revision" })
                }
                Resource.Loading -> Unit
            }
        }
    }

    companion object {
        fun provideFactory(context: Context, employeeId: String) = viewModelFactory {
            initializer {
                EmployeeSalaryViewModel(
                    employeeId = employeeId,
                    repository = HrmAttendanceRepository(ServiceLocator.provideWebApi(context.applicationContext)),
                )
            }
        }
    }
}

/**
 * The employee's own pay, effective dated (web SalaryTab.tsx), under the edit
 * form's Salary step.
 *
 * It APPENDS a revision and never edits a paid one: a saved salary is what a
 * payslip was priced against. The server keeps the legacy Basic / Others
 * columns in step with it.
 */
@Composable
fun EmployeeSalaryTab(employeeId: String, gradeStructureId: String? = null) {
    val context = LocalContext.current
    val viewModel: EmployeeSalaryViewModel = viewModel(
        key = "employee-salary-$employeeId",
        factory = EmployeeSalaryViewModel.provideFactory(context, employeeId),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(gradeStructureId) { viewModel.lockTo(gradeStructureId) }

    state.deleteTarget?.let { target ->
        AppAlertDialog(
            title = "Delete this salary?",
            message = "The salary from ${monthLabel(target.effectiveFrom)} will be deleted for good. No salary sheet used it. It cannot be brought back.",
            confirmText = "Delete",
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::dismissDelete,
            dismissText = "Keep it",
            destructive = true,
            isLoading = state.isDeleting,
        )
    }

    state.cancelTarget?.let { target ->
        AppAlertDialog(
            title = "Cancel this revision?",
            message = "The ${monthLabel(target.effectiveFrom)} revision will be cancelled. It stays in the history, greyed out, and pays nobody.",
            confirmText = "Cancel revision",
            onConfirm = viewModel::confirmCancel,
            onDismiss = viewModel::dismissCancel,
            dismissText = "Keep it",
            destructive = true,
            isLoading = state.isCancelling,
        )
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Salary",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = AppFontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        if (!state.locked) {
        val structureOptions = listOf(SelectorOption("", "Select structure")) + state.structures.map { SelectorOption(it.id, it.name) }
        AppSelectDropdown(
            label = "Structure",
            options = structureOptions,
            selected = structureOptions.firstOrNull { it.id == state.structureId },
            onSelected = viewModel::onStructure,
        )
        HrmMonthField(label = "Effective From", value = state.effectiveFrom, onSelected = viewModel::onMonth)
        Muted("A revision opens on the first of a month.")
        FieldFrame(label = "Note") {
            FieldTextInput(value = state.note, onValueChange = viewModel::onNote, placeholder = "e.g. yearly raise")
        }
        if (state.wageSplit != null) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    FieldFrame(label = "Gross wage") {
                        FieldTextInput(value = state.grossInput, onValueChange = viewModel::onGross, placeholder = "e.g. 15800")
                    }
                }
                SecondaryButton(text = "Split", onClick = viewModel::splitGross, compact = true)
            }
        }
        }
        Column {
            Muted("Monthly Gross")
            Text(AmountFormat.format(state.gross), style = MaterialTheme.typography.titleMedium, fontWeight = AppFontWeight.SemiBold)
            if (state.perDayRate > 0) Muted("+ ${AmountFormat.format(state.perDayRate)} a day present")
        }

        // This salary: the draft's pay heads.
        Text("This salary", style = MaterialTheme.typography.bodyMedium, fontWeight = AppFontWeight.SemiBold)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (state.drafts.isEmpty()) {
                    Muted("Pick a structure, or add pay heads from the list below.")
                }
                state.drafts.forEachIndexed { index, line ->
                    if (index > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(line.name.ifBlank { line.code }, style = MaterialTheme.typography.bodyMedium)
                            Muted(line.code + if (line.isDeduction) " · Deduction" else "")
                        }
                        if (state.locked) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(AmountFormat.format(state.monthlyOf(line)), style = MaterialTheme.typography.bodyMedium)
                                if (line.isPercent) Muted("${line.percent}% of Basic")
                            }
                        } else Column(Modifier.width(120.dp)) {
                            if (line.isPercent) {
                                Row { FieldTextInput(value = line.percent, onValueChange = { viewModel.onPercent(line, it) }, placeholder = "% of Basic") }
                                Muted("% of Basic = ${AmountFormat.format(state.monthlyOf(line))}")
                            } else {
                                Row { FieldTextInput(value = line.amount, onValueChange = { viewModel.onAmount(line, it) }, placeholder = "0") }
                            }
                            if (line.isPerDay) Muted("A day's rate")
                        }
                        if (!state.locked) RowIconButton(Icons.Filled.Close, "Remove ${line.name}") { viewModel.remove(line) }
                    }
                }
            }
        }
        state.message?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        if (!state.locked) {
        PrimaryButton(
            text = "Save Revision",
            onClick = viewModel::save,
            isLoading = state.isSaving,
            enabled = !state.isLoading,
            modifier = Modifier.fillMaxWidth(),
        )

        // Available pay heads.
        Text("Available", style = MaterialTheme.typography.bodyMedium, fontWeight = AppFontWeight.SemiBold)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (state.available.isEmpty()) Muted("Every pay head is already on this salary.")
                state.available.forEach { c ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(c.name.ifBlank { c.code }, style = MaterialTheme.typography.bodyMedium)
                            Muted(c.code)
                        }
                        RowIconButton(Icons.Filled.Add, "Add ${c.name}") { viewModel.add(c) }
                    }
                }
            }
        }
        }

        // History, newest first; cancelled ones greyed at the foot.
        Text("Salary history", style = MaterialTheme.typography.bodyMedium, fontWeight = AppFontWeight.SemiBold)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (state.revisions.isEmpty()) Muted(if (state.isLoading) "Loading…" else "No salary revision yet.")
                (state.live + state.cancelled).forEachIndexed { index, r ->
                    if (index > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    RevisionRow(
                        revision = r,
                        canCancel = state.live.size > 1,
                        canEdit = !state.locked,
                        onEdit = { viewModel.edit(r) },
                        onCancel = { viewModel.askCancel(r) },
                        onDelete = { viewModel.askDelete(r) },
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun RevisionRow(
    revision: SalaryRevision,
    canCancel: Boolean,
    canEdit: Boolean,
    onEdit: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
) {
    val strike = if (revision.isCancelled) TextDecoration.LineThrough else null
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${monthLabel(revision.effectiveFrom)} – " +
                    if (revision.effectiveTo.isBlank()) (if (revision.isCancelled) "—" else "Open") else monthLabel(revision.effectiveTo),
                style = MaterialTheme.typography.bodyMedium,
                textDecoration = strike,
                modifier = Modifier.weight(1f),
            )
            Text(AmountFormat.format(revision.gross), style = MaterialTheme.typography.bodyMedium, textDecoration = strike)
        }
        Muted(
            listOf(
                revision.structureName.ifBlank { "—" },
                if (revision.isCancelled) "Cancelled" else revision.status.replaceFirstChar { it.uppercase() },
                if (revision.isCancelled) {
                    listOfNotNull(
                        revision.updatedByName.takeIf { it.isNotBlank() }?.let { "by $it" },
                        revision.updatedAt.take(10).takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                } else {
                    revision.note
                },
            ).filter { it.isNotBlank() }.joinToString(" · "),
        )
        // Until a salary sheet is made from it, nobody has been paid on it: it may
        // be edited, cancelled, or (cancelled or not) deleted for good.
        val canChange = !revision.isCancelled && revision.editable
        if (canChange || revision.deletable) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                if (canChange && canEdit) SecondaryButton(text = "Edit", onClick = onEdit, compact = true)
                if (canChange && canCancel) SecondaryButton(text = "Cancel", onClick = onCancel, compact = true)
                if (revision.deletable) SecondaryButton(text = "Delete", onClick = onDelete, compact = true)
            }
        } else if (!revision.isCancelled) {
            Muted("Paid")
        }
    }
}

@Composable
private fun Muted(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
