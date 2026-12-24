package com.example.cashbookbd.ui.hrm.payroll

import android.content.Context
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.HrmRepository
import com.example.cashbookbd.data.repository.ReportRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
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
import com.example.cashbookbd.ui.hrm.HrmBranchDropdown
import com.example.cashbookbd.ui.hrm.HrmYearField
import com.example.cashbookbd.ui.hrm.model.BonusEmployee
import com.example.cashbookbd.ui.reports.ReportColWidth
import com.example.cashbookbd.ui.reports.ReportColumn
import com.example.cashbookbd.ui.reports.ReportTable
import com.example.cashbookbd.ui.reports.ReportTableCell
import com.example.cashbookbd.ui.reports.cellText
import com.example.cashbookbd.ui.reports.model.BranchOption
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.PillShape
import com.example.cashbookbd.ui.theme.ScreenGutter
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

// ============================================================================
// Bonus Reports: the web's FestivalBonus page (hrms/bonus/FestivalBonus.tsx).
// Branch + year over the generated bonus sheets, with the Due column and the
// per-row Update and Payment actions. Web route gate festival.bonus.view
// (App.tsx:2094).
// ============================================================================

data class BonusReportsUiState(
    val branches: List<BranchOption> = emptyList(),
    val selectedBranch: BranchOption? = null,
    val isBranchesLoading: Boolean = false,
    val year: Int = Calendar.getInstance().get(Calendar.YEAR),

    val rows: List<JsonObject> = emptyList(),
    val isLoading: Boolean = false,
    val loaded: Boolean = false,
    val error: String? = null,
    val message: String? = null,

    /** The sheet whose payment selection is open (web FestivalBonusPaymentSelectionModal). */
    val paymentRow: JsonObject? = null,
    val payLines: List<PayLine> = emptyList(),
    val isOpening: Boolean = false,
    val isPaying: Boolean = false,
    val paymentMessage: String? = null,
    val paymentError: String? = null,

    /** The sheet open in the Update page (web FestivalBonusUpdate). */
    val updateRow: JsonObject? = null,

    val sessionExpired: Boolean = false,
) {
    val canApply: Boolean get() = selectedBranch != null && !isLoading
}

class BonusReportsViewModel(
    private val hrmRepository: HrmRepository,
    private val reportRepository: ReportRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BonusReportsUiState())
    val uiState: StateFlow<BonusReportsUiState> = _uiState.asStateFlow()

    init {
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
                    it.copy(isBranchesLoading = false, error = result.message, sessionExpired = it.sessionExpired || result.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onBranchSelected(branch: BranchOption) =
        _uiState.update { it.copy(selectedBranch = branch, loaded = false, rows = emptyList()) }

    fun onYearSelected(year: Int) =
        _uiState.update { it.copy(year = year, loaded = false, rows = emptyList()) }

    /** POST hrms/festival-bonus-sheet {branch_id, year_id} (web FestivalBonus.tsx:115-122). */
    fun load() {
        val state = _uiState.value
        val branch = state.selectedBranch ?: return
        if (state.isLoading) return
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            when (val result = hrmRepository.bonusSheetRows(branch.id, state.year)) {
                is Resource.Success -> _uiState.update { it.copy(isLoading = false, loaded = true, rows = result.data) }
                is Resource.Error -> _uiState.update {
                    it.copy(isLoading = false, error = result.message, sessionExpired = it.sessionExpired || result.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    /** Payment: the sheet's lines, each payable in part (web FestivalBonus.tsx:158-170). */
    fun openPayment(row: JsonObject) {
        if (_uiState.value.isOpening) return
        _uiState.update { it.copy(isOpening = true, error = null, message = null, paymentMessage = null, paymentError = null) }
        viewModelScope.launch {
            when (val lines = hrmRepository.sheetLines("hrms/festival-bonus-sheet-print", row)) {
                is Resource.Success -> _uiState.update {
                    it.copy(isOpening = false, paymentRow = row, payLines = lines.data.lines.map(::bonusPayLineOf))
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isOpening = false, error = lines.message, sessionExpired = it.sessionExpired || lines.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun closePayment() = _uiState.update { it.copy(paymentRow = null, payLines = emptyList()) }

    /**
     * POST hrms/festival-bonus-payment {data: {...row, bonus_payment_ids,
     * payment_rows, pay_amount}} (web FestivalBonus.tsx:189-216).
     */
    fun paySelected(payments: List<Pair<Long, Double>>) {
        val row = _uiState.value.paymentRow ?: return
        if (_uiState.value.isPaying || payments.isEmpty()) return
        _uiState.update { it.copy(isPaying = true, paymentMessage = null, paymentError = null) }
        viewModelScope.launch {
            val result = hrmRepository.payLines(
                path = "hrms/festival-bonus-payment",
                idsKey = "bonus_payment_ids",
                row = row,
                payments = payments,
                sendTotal = true,
            )
            when (result) {
                is Resource.Success -> {
                    // The web closes its modal here; the list reloads underneath.
                    _uiState.update {
                        it.copy(isPaying = false, paymentRow = null, payLines = emptyList(), message = result.data)
                    }
                    load()
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isPaying = false, paymentError = result.message, sessionExpired = it.sessionExpired || result.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun openUpdate(row: JsonObject) = _uiState.update { it.copy(updateRow = row, message = null, error = null) }

    fun closeUpdate(message: String?) {
        _uiState.update { it.copy(updateRow = null, message = message) }
        if (message != null) load()
    }

    fun onSessionExpired() = _uiState.update { it.copy(sessionExpired = true) }

    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                BonusReportsViewModel(
                    hrmRepository = ServiceLocator.provideHrmRepository(appContext),
                    reportRepository = ServiceLocator.provideReportRepository(appContext),
                )
            }
        }
    }
}

/** One bonus line → a payable line: bonus_amount less payment_amount is due. */
private fun bonusPayLineOf(line: JsonObject): PayLine {
    val history = line.history()
    return PayLine(
        id = line.str("id").toLongOrNull() ?: 0L,
        serial = line.str("serial_no"),
        name = history.str("name"),
        designation = history.str("designation_name"),
        days = "",
        amount = line.num("bonus_amount"),
        paid = line.num("payment_amount"),
    )
}

/** Bonus amount less paid; the web's Due (FestivalBonus.tsx:262-274). */
private fun JsonObject.bonusDue(): Double = num("bonus_amount") - num("payment_amount")

/** "012026" / "01-2026" → "January 2026" (web formatPaymentMonth). */
internal fun paymentMonthLabel(raw: String): String {
    val match = Regex("""^(\d{2})-?(\d{4})$""").find(raw.trim()) ?: return raw
    val month = match.groupValues[1].toIntOrNull() ?: return raw
    if (month !in 1..12) return raw
    val names = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )
    return "${names[month - 1]} ${match.groupValues[2]}"
}

/**
 * Bonus Reports, the native replacement for the generic "hrmBonusReports"
 * report: same rows and columns plus the web's Update / Payment row actions.
 */
@Composable
fun BonusReportsScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val viewModel: BonusReportsViewModel = viewModel(factory = BonusReportsViewModel.provideFactory(context))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.sessionExpired) {
        LaunchedEffect(Unit) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    androidx.activity.compose.BackHandler(enabled = state.paymentRow != null || state.updateRow != null) {
        if (state.updateRow != null) viewModel.closeUpdate(null) else viewModel.closePayment()
    }

    AuthenticatedShell(
        title = "Bonus Reports",
        currentRoute = Routes.HRM,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        state.updateRow?.let { row ->
            BonusSheetUpdateView(
                sourceRow = row,
                fallbackBranchId = state.selectedBranch?.id ?: 0L,
                title = listOf(row.str("bonus_title"), paymentMonthLabel(row.str("payment_month")))
                    .filter { it.isNotBlank() }.joinToString(" · "),
                onBack = { viewModel.closeUpdate(null) },
                onDone = { viewModel.closeUpdate(it ?: "Bonus sheet updated successfully") },
                onSessionExpired = viewModel::onSessionExpired,
            )
            return@AuthenticatedShell
        }
        state.paymentRow?.let { row ->
            SheetPaymentView(
                title = "Bonus Payment",
                subtitle = listOf(row.str("bonus_title"), paymentMonthLabel(row.str("payment_month")))
                    .filter { it.isNotBlank() }.joinToString(" · "),
                amountLabel = "Bonus Amount",
                lines = state.payLines,
                isPaying = state.isPaying,
                message = state.paymentMessage,
                error = state.paymentError,
                onBack = viewModel::closePayment,
                onPay = viewModel::paySelected,
            )
            return@AuthenticatedShell
        }

        Column(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.padding(horizontal = ScreenGutter, vertical = 8.dp)) {
                HrmBranchDropdown(
                    branches = state.branches,
                    selected = state.selectedBranch,
                    isLoading = state.isBranchesLoading,
                    onSelected = viewModel::onBranchSelected,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                    HrmYearField(
                        label = "Year",
                        value = state.year,
                        onSelected = viewModel::onYearSelected,
                        modifier = Modifier.weight(1f),
                    )
                    PrimaryButton(
                        text = "Search",
                        onClick = viewModel::load,
                        enabled = state.canApply,
                        isLoading = state.isLoading,
                    )
                }
                state.message?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                }
                state.error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodySmall)
                }
            }

            when {
                state.isLoading && !state.loaded -> Box(
                    Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) { LoadingState() }

                !state.loaded -> Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text("Choose your filters, then tap Search.", color = MaterialTheme.appColors.textOnScreenMuted)
                }

                else -> {
                    val dueColor = MaterialTheme.appColors.danger
                    val paidColor = MaterialTheme.appColors.action
                    val columns = listOf(
                        ReportColumn<JsonObject>(
                            header = "Sl",
                            width = ReportColWidth.Fixed(44.dp),
                            align = TextAlign.Center,
                        ) { row, index -> cellText(row.str("serial_no").ifBlank { (index + 1).toString() }, align = TextAlign.Center) },
                        ReportColumn(
                            header = "Bonus Title",
                            width = ReportColWidth.Fixed(140.dp),
                            align = TextAlign.Start,
                        ) { row, _ -> cellText(row.str("bonus_title").ifBlank { "-" }, align = TextAlign.Start, bold = true, maxLines = 2) },
                        ReportColumn(
                            header = "Month",
                            width = ReportColWidth.Fixed(124.dp),
                            align = TextAlign.Start,
                        ) { row, _ -> cellText(paymentMonthLabel(row.str("payment_month")), align = TextAlign.Start) },
                        ReportColumn(
                            header = "Employees",
                            width = ReportColWidth.Fixed(88.dp),
                            align = TextAlign.End,
                        ) { row, _ -> cellText(AmountFormat.count(row.num("total_employee")), align = TextAlign.End) },
                        ReportColumn(
                            header = "Bonus Amount",
                            width = ReportColWidth.Fixed(110.dp),
                            align = TextAlign.End,
                        ) { row, _ -> cellText(AmountFormat.formatOrDash(row.num("bonus_amount")), align = TextAlign.End) },
                        ReportColumn(
                            header = "Paid",
                            width = ReportColWidth.Fixed(104.dp),
                            align = TextAlign.End,
                        ) { row, _ ->
                            val paid = row.num("payment_amount")
                            cellText(
                                if (paid > 0) AmountFormat.format(paid) else "-",
                                align = TextAlign.End,
                                color = if (paid > 0) paidColor else Color.Unspecified,
                            )
                        },
                        ReportColumn(
                            header = "Due",
                            width = ReportColWidth.Fixed(104.dp),
                            align = TextAlign.End,
                        ) { row, _ ->
                            val due = row.bonusDue()
                            cellText(
                                if (due > 0) AmountFormat.format(due) else "-",
                                align = TextAlign.End,
                                bold = due > 0,
                                color = if (due > 0) dueColor else Color.Unspecified,
                            )
                        },
                        ReportColumn(
                            header = "Action",
                            width = ReportColWidth.Fixed(112.dp),
                            align = TextAlign.Center,
                        ) { row, _ ->
                            ReportTableCell.Slot {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    // Web FestivalBonus.tsx:283-303: nothing due → the Paid pill.
                                    if (row.bonusDue() <= 0) {
                                        BonusPaidBadge()
                                    } else {
                                        BonusActionSelect(
                                            onUpdate = { viewModel.openUpdate(row) },
                                            onPayment = { viewModel.openPayment(row) },
                                        )
                                    }
                                }
                            }
                        },
                    )
                    ReportTable(
                        columns = columns,
                        data = state.rows,
                        modifier = Modifier.weight(1f),
                        noDataMessage = "No bonus sheets for this year.",
                        reloading = state.isLoading || state.isOpening,
                    )
                }
            }
        }
    }
}

@Composable
private fun BonusPaidBadge() {
    Box(
        modifier = Modifier
            .background(MaterialTheme.appColors.action, PillShape)
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Text(
            text = "Paid",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = AppFontWeight.SemiBold,
            color = MaterialTheme.appColors.textOnAccent,
        )
    }
}

/** The web's Action "Select": Update and Payment. */
@Composable
private fun BonusActionSelect(onUpdate: () -> Unit, onPayment: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        SecondaryButton(text = "Select ▾", onClick = { expanded = true }, compact = true)
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Update") }, onClick = { expanded = false; onUpdate() })
            DropdownMenuItem(text = { Text("Payment") }, onClick = { expanded = false; onPayment() })
        }
    }
}

// ============================================================================
// Bonus sheet Update: the web's FestivalBonusUpdate.tsx. Edit basic, percent
// (re-rounds the amount up to the nearest 10) or amount; add an employee from
// festival-bonus-view; remove an unpaid line; save through
// hrms/festival-bonus-sheet-update {row, employees}. Drag-to-reorder is not
// ported: the sequence is the list order.
// ============================================================================

data class BonusUpdateLine(
    /** The bonus_payment id; negative for an employee added on this page. */
    val id: Long,
    val employeeId: Long,
    val isNew: Boolean,
    val history: JsonObject,
    val basicText: String,
    val percentText: String,
    val amountText: String,
    val payment: Double,
) {
    val name: String get() = history.str("name")
    val designation: String get() = history.str("designation_name")
    val basic: Double get() = basicText.toDoubleOrNull() ?: 0.0
    val percent: Double get() = percentText.toDoubleOrNull() ?: 0.0
    val amount: Double get() = amountText.toDoubleOrNull() ?: 0.0
    val isPaid: Boolean get() = payment > 0
}

data class BonusUpdateUiState(
    val isLoading: Boolean = true,
    val lines: List<BonusUpdateLine> = emptyList(),
    val available: List<BonusEmployee> = emptyList(),
    val selectedEmployeeId: String = "",
    val isSaving: Boolean = false,
    val saved: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    val sessionExpired: Boolean = false,
) {
    /** Employees not already on the sheet, by id or by name (web employeeOptions). */
    val addable: List<BonusEmployee>
        get() {
            val ids = lines.map { it.employeeId }.filter { it > 0 }.toSet()
            val names = lines.map { it.name.trim().lowercase() }.filter { it.isNotBlank() }.toSet()
            return available.filter { it.id !in ids && it.name.trim().lowercase() !in names }
        }
    val totalBasic: Double get() = lines.sumOf { it.basic }
    val totalBonus: Double get() = lines.sumOf { it.amount }
    val totalPaid: Double get() = lines.sumOf { it.payment }
}

class BonusSheetUpdateViewModel(
    private val sourceRow: JsonObject,
    private val fallbackBranchId: Long,
    private val hrmRepository: HrmRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BonusUpdateUiState())
    val uiState: StateFlow<BonusUpdateUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            when (val result = hrmRepository.sheetLines("hrms/festival-bonus-sheet-print", sourceRow)) {
                is Resource.Success -> _uiState.update {
                    it.copy(isLoading = false, lines = result.data.lines.map(::lineOf))
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isLoading = false, error = result.message, sessionExpired = it.sessionExpired || result.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
            loadAvailable()
        }
    }

    private fun lineOf(row: JsonObject): BonusUpdateLine {
        val history = row.history()
        val employee = row.get("employee")?.takeIf { it.isJsonObject }?.asJsonObject
        val employeeInfo = row.get("employee_info")?.takeIf { it.isJsonObject }?.asJsonObject
        return BonusUpdateLine(
            id = row.str("id").toLongOrNull() ?: 0L,
            employeeId = pickNumber(
                listOf(row, history, employee, employeeInfo),
                listOf("employee_id", "hrms_employee_id", "employee_master_id", "id"),
            ).toLong(),
            isNew = false,
            history = history,
            basicText = row.num("basic_salary").compactNumber(),
            percentText = row.num("bonus_percent").compactNumber(),
            amountText = row.num("bonus_amount").compactNumber(),
            payment = row.num("payment_amount"),
        )
    }

    /** festival-bonus-view for this sheet's branch, month and title (web :145-171). */
    private suspend fun loadAvailable() {
        val main = sourceRow.get("main_trx")?.takeIf { it.isJsonObject }?.asJsonObject
        val branch = main?.get("branch")?.takeIf { it.isJsonObject }?.asJsonObject
        val branchId = sourceRow.str("branch_id").toLongOrNull()
            ?: main?.str("branch_id")?.toLongOrNull()
            ?: branch?.str("id")?.toLongOrNull()
            ?: fallbackBranchId
        val paymentMonth = sourceRow.str("payment_month")
        val title = sourceRow.str("bonus_title")
        if (branchId <= 0 || !Regex("""^\d{6}$""").matches(paymentMonth) || title.isBlank()) return
        val monthId = "${paymentMonth.substring(0, 2)}-${paymentMonth.substring(2)}"
        (hrmRepository.bonusView(branchId, monthId, title) as? Resource.Success)?.let { result ->
            _uiState.update { it.copy(available = result.data) }
        }
    }

    private fun edit(id: Long, change: (BonusUpdateLine) -> BonusUpdateLine) =
        _uiState.update { state -> state.copy(lines = state.lines.map { if (it.id == id) change(it) else it }) }

    fun onBasicChanged(id: Long, text: String) = edit(id) { it.copy(basicText = text) }

    /** A new percent re-rounds the amount up to the nearest 10 (web :236-251). */
    fun onPercentChanged(id: Long, text: String) = edit(id) {
        val percent = text.toDoubleOrNull() ?: 0.0
        it.copy(percentText = text, amountText = roundUpToTen(it.basic * percent / 100.0).compactNumber())
    }

    fun onAmountChanged(id: Long, text: String) = edit(id) { it.copy(amountText = text) }

    fun onEmployeeSelected(id: String) = _uiState.update { it.copy(selectedEmployeeId = id) }

    /** Web handleAddEmployee (:255-290): the sheet's percent on the employee's basic. */
    fun addEmployee() {
        val state = _uiState.value
        val employee = state.available.firstOrNull { it.id.toString() == state.selectedEmployeeId } ?: run {
            _uiState.update { it.copy(error = "Please select an employee.") }
            return
        }
        val percent = sourceRow.numOrNull("bonus_percent")?.takeIf { it != 0.0 }
            ?: state.lines.firstOrNull()?.percent ?: 0.0
        val line = BonusUpdateLine(
            id = -System.currentTimeMillis(),
            employeeId = employee.id,
            isNew = true,
            history = JsonObject().apply {
                addProperty("id", employee.id)
                addProperty("employee_id", employee.id)
                addProperty("name", employee.name)
                addProperty("designation_name", employee.designationName)
            },
            basicText = employee.basicSalary.compactNumber(),
            percentText = percent.compactNumber(),
            amountText = roundUpToTen(employee.basicSalary * percent / 100.0).compactNumber(),
            payment = 0.0,
        )
        _uiState.update { it.copy(lines = it.lines + line, selectedEmployeeId = "", error = null) }
    }

    /** A paid line stays (web handleRemoveRow :307-314). */
    fun remove(line: BonusUpdateLine) {
        if (line.isPaid) {
            _uiState.update { it.copy(error = "A paid row cannot be removed.") }
            return
        }
        _uiState.update { state -> state.copy(lines = state.lines.filterNot { it.id == line.id }) }
    }

    /** POST hrms/festival-bonus-sheet-update, key for key as web handleUpdate (:333-370). */
    fun save() {
        val state = _uiState.value
        if (state.isSaving) return
        if (state.lines.isEmpty()) {
            _uiState.update { it.copy(error = "There are no rows to update.") }
            return
        }
        val employees = JsonArray().apply {
            state.lines.forEachIndexed { index, line ->
                val serial = index + 1
                add(
                    JsonObject().apply {
                        addProperty("id", if (line.isNew) line.employeeId else line.id)
                        if (line.isNew) add("bonus_payment_id", com.google.gson.JsonNull.INSTANCE) else addProperty("bonus_payment_id", line.id)
                        val employeeId = line.employeeId.takeIf { it > 0 }
                            ?: line.history.numOrNull("employee_id")?.toLong()
                            ?: line.history.numOrNull("id")?.toLong()
                            ?: line.id
                        addProperty("employee_id", employeeId)
                        addProperty("is_new", line.isNew)
                        addProperty("serial_no", serial)
                        addProperty("sequence", serial)
                        addProperty("sort_order", serial)
                        add("history", line.history.deepCopy().apply { addProperty("serial_no", serial) })
                        addProperty("basic_salary", line.basic)
                        addProperty("bonus_percent", line.percent)
                        addProperty("bonus_amount", line.amount)
                    },
                )
            }
        }
        val body = JsonObject().apply {
            add("row", sourceRow)
            add("employees", employees)
        }
        _uiState.update { it.copy(isSaving = true, error = null, message = null) }
        viewModelScope.launch {
            when (val result = hrmRepository.updateSheet("hrms/festival-bonus-sheet-update", body)) {
                is Resource.Success -> _uiState.update { it.copy(isSaving = false, saved = true, message = result.data) }
                is Resource.Error -> _uiState.update {
                    it.copy(isSaving = false, error = result.message, sessionExpired = it.sessionExpired || result.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    private fun roundUpToTen(value: Double): Double = ceil(value / 10.0) * 10.0

    companion object {
        fun provideFactory(context: Context, sourceRow: JsonObject, fallbackBranchId: Long) = viewModelFactory {
            initializer {
                BonusSheetUpdateViewModel(sourceRow, fallbackBranchId, ServiceLocator.provideHrmRepository(context.applicationContext))
            }
        }
    }
}

/** The bonus Update page, drawn inside Bonus Reports. */
@Composable
fun BonusSheetUpdateView(
    sourceRow: JsonObject,
    fallbackBranchId: Long,
    title: String,
    onBack: () -> Unit,
    onDone: (String?) -> Unit,
    onSessionExpired: () -> Unit,
) {
    val context = LocalContext.current
    val viewModel: BonusSheetUpdateViewModel = viewModel(
        key = "bonus-sheet-update-" + sourceRow.str("main_trx_id") + sourceRow.str("payment_month") + sourceRow.str("bonus_title"),
        factory = BonusSheetUpdateViewModel.provideFactory(context, sourceRow, fallbackBranchId),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.saved) { if (state.saved) onDone(state.message) }
    LaunchedEffect(state.sessionExpired) { if (state.sessionExpired) onSessionExpired() }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RowIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack)
            Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                Text("Update Bonus Sheet", style = MaterialTheme.typography.titleSmall, fontWeight = AppFontWeight.SemiBold)
                if (title.isNotBlank()) {
                    Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textOnScreenMuted)
                }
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
                Spacer(Modifier.height(4.dp))
                Row {
                    BonusTotal("Basic Salary", state.totalBasic, Modifier.weight(1f))
                    BonusTotal("Bonus Amount", state.totalBonus, Modifier.weight(1f))
                    BonusTotal("Paid", state.totalPaid, Modifier.weight(1f))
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
                                text = "Remove",
                                onClick = { viewModel.remove(line) },
                                enabled = !state.isSaving && !line.isPaid,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                FieldFrame(label = "Basic Salary") {
                                    FieldTextInput(
                                        value = line.basicText,
                                        onValueChange = { viewModel.onBasicChanged(line.id, it) },
                                        placeholder = "0",
                                        enabled = !line.isPaid,
                                    )
                                }
                            }
                            Column(modifier = Modifier.width(80.dp)) {
                                FieldFrame(label = "Bonus %") {
                                    FieldTextInput(
                                        value = line.percentText,
                                        onValueChange = { viewModel.onPercentChanged(line.id, it) },
                                        placeholder = "0",
                                        enabled = !line.isPaid,
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                FieldFrame(label = "Bonus Amount") {
                                    FieldTextInput(
                                        value = line.amountText,
                                        onValueChange = { viewModel.onAmountChanged(line.id, it) },
                                        placeholder = "0",
                                        enabled = !line.isPaid,
                                    )
                                }
                            }
                        }
                        if (line.isPaid) {
                            Spacer(Modifier.height(4.dp))
                            Text("Paid ${AmountFormat.format(line.payment)}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        PrimaryButton(
            text = "Update Bonus",
            onClick = viewModel::save,
            enabled = state.lines.isNotEmpty() && !state.isSaving,
            isLoading = state.isSaving,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun BonusTotal(label: String, value: Double, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(AmountFormat.format(value), style = MaterialTheme.typography.bodySmall, fontWeight = AppFontWeight.SemiBold)
    }
}
