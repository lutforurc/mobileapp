package com.example.cashbookbd.ui.hrm.payroll

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.cashbookbd.ui.components.AppAlertDialog
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.components.showDatePicker
import com.example.cashbookbd.ui.hrm.HrmBranchDropdown
import com.example.cashbookbd.ui.reports.PickerField
import com.example.cashbookbd.ui.reports.ReportColWidth
import com.example.cashbookbd.ui.reports.ReportColumn
import com.example.cashbookbd.ui.reports.ReportTable
import com.example.cashbookbd.ui.reports.ReportTableCell
import com.example.cashbookbd.ui.reports.cellText
import com.example.cashbookbd.ui.reports.model.BranchOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

// ============================================================================
// Salary Mismatch: the web's HrmMismatchPayment page
// (reports/hrm-mismatch-payment/HrmMismatchPayment.tsx). Branch plus optional
// start/end dates over the vouchers that deducted one employee's loan more than
// once in a month; each row's Clear keeps one deduction and removes the rest
// after a confirm. The web asks for no remarks: the row's own `remarks` (the
// month text) is sent back. Web route gate hrm.mismatch.payment.view
// (App.tsx:2097).
// ============================================================================

data class SalaryMismatchUiState(
    val branches: List<BranchOption> = emptyList(),
    val selectedBranch: BranchOption? = null,
    val isBranchesLoading: Boolean = false,
    /** Both optional, as on the web: no date sends no date filter. */
    val startDate: SimpleDate? = null,
    val endDate: SimpleDate? = null,

    val rows: List<JsonObject> = emptyList(),
    val isLoading: Boolean = false,
    val loaded: Boolean = false,
    val error: String? = null,
    val message: String? = null,

    /** The row awaiting the Clear confirm (web pendingRow). */
    val pendingRow: JsonObject? = null,
    /** "main_trx_id-emp_id" of the row being cleared (web deletingKey). */
    val clearingKey: String? = null,

    val sessionExpired: Boolean = false,
) {
    val canApply: Boolean get() = selectedBranch != null && !isLoading
}

internal fun JsonObject.mismatchKey(): String = "${str("main_trx_id")}-${str("emp_id")}"

class SalaryMismatchViewModel(
    private val hrmRepository: HrmRepository,
    private val reportRepository: ReportRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SalaryMismatchUiState())
    val uiState: StateFlow<SalaryMismatchUiState> = _uiState.asStateFlow()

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

    fun onBranchSelected(branch: BranchOption) = _uiState.update { it.copy(selectedBranch = branch) }
    fun onStartDate(date: SimpleDate?) = _uiState.update { it.copy(startDate = date) }
    fun onEndDate(date: SimpleDate?) = _uiState.update { it.copy(endDate = date) }

    /** GET reports/hrm-mismatch-payment/data (web runReport, :58-66). */
    fun load(keepMessage: Boolean = false) {
        val state = _uiState.value
        val branch = state.selectedBranch ?: return
        if (state.isLoading) return
        _uiState.update { it.copy(isLoading = true, error = null, message = if (keepMessage) it.message else null) }
        viewModelScope.launch {
            when (val result = hrmRepository.mismatchRows(branch.id, state.startDate?.toWire(), state.endDate?.toWire())) {
                is Resource.Success -> _uiState.update { it.copy(isLoading = false, loaded = true, rows = result.data) }
                is Resource.Error -> _uiState.update {
                    it.copy(isLoading = false, error = result.message, sessionExpired = it.sessionExpired || result.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun requestClear(row: JsonObject) = _uiState.update { it.copy(pendingRow = row) }
    fun cancelClear() = _uiState.update { if (it.clearingKey == null) it.copy(pendingRow = null) else it }

    /** POST reports/hrm-mismatch-payment/delete {main_trx_id, emp_id, remarks} (web :76-99). */
    fun confirmClear() {
        val row = _uiState.value.pendingRow ?: return
        if (_uiState.value.clearingKey != null) return
        _uiState.update { it.copy(clearingKey = row.mismatchKey(), error = null) }
        viewModelScope.launch {
            when (val result = hrmRepository.mismatchClear(row)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(clearingKey = null, pendingRow = null, message = result.data) }
                    load(keepMessage = true)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        clearingKey = null,
                        pendingRow = null,
                        error = result.message.ifBlank { "Unable to remove duplicate deductions." },
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    private fun SimpleDate.toWire(): String = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                SalaryMismatchViewModel(
                    hrmRepository = ServiceLocator.provideHrmRepository(appContext),
                    reportRepository = ServiceLocator.provideReportRepository(appContext),
                )
            }
        }
    }
}

/** dd/mm/yyyy for the optional date fields; blank when none. */
private fun SimpleDate?.label(): String =
    this?.let { String.format(Locale.US, "%02d/%02d/%04d", it.day, it.month, it.year) }.orEmpty()

/** "2026-01-05..." → "05/01/2026"; anything else passes through. */
private fun displayDate(raw: String): String {
    val match = Regex("""^(\d{4})-(\d{2})-(\d{2})""").find(raw.trim()) ?: return raw.ifBlank { "-" }
    val (y, m, d) = match.destructured
    return "$d/$m/$y"
}

/**
 * Salary Mismatch, the native replacement for the generic "hrmSalaryMismatch"
 * report: the same rows plus the web's per-row Clear.
 */
@Composable
fun SalaryMismatchScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val viewModel: SalaryMismatchViewModel = viewModel(factory = SalaryMismatchViewModel.provideFactory(context))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.sessionExpired) {
        LaunchedEffect(Unit) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    state.pendingRow?.let { row ->
        val count = row.str("dup_count").ifBlank { "0" }
        AppAlertDialog(
            title = "Confirm Deletion",
            message = "Voucher ${row.str("vr_no")} — ${row.str("employee_name")} (${row.str("remarks")})\n" +
                "$count deductions found. One will be kept and the rest removed.\n" +
                "Are you sure?",
            confirmText = "Confirm",
            onConfirm = viewModel::confirmClear,
            onDismiss = viewModel::cancelClear,
            dismissText = "Cancel",
            destructive = true,
            isLoading = state.clearingKey != null,
        )
    }

    AuthenticatedShell(
        title = "Salary Mismatch",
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
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PickerField(
                        label = "Start Date",
                        value = state.startDate.label(),
                        placeholder = "dd/mm/yyyy",
                        trailingIcon = Icons.Filled.DateRange,
                        modifier = Modifier.weight(1f),
                        onClick = { showDatePicker(context, state.startDate) { viewModel.onStartDate(it) } },
                    )
                    PickerField(
                        label = "End Date",
                        value = state.endDate.label(),
                        placeholder = "dd/mm/yyyy",
                        trailingIcon = Icons.Filled.DateRange,
                        modifier = Modifier.weight(1f),
                        onClick = { showDatePicker(context, state.endDate) { viewModel.onEndDate(it) } },
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    PrimaryButton(
                        text = "Search",
                        onClick = { viewModel.load() },
                        enabled = state.canApply,
                        isLoading = state.isLoading,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.startDate != null || state.endDate != null) {
                        SecondaryButton(
                            text = "Clear Dates",
                            onClick = { viewModel.onStartDate(null); viewModel.onEndDate(null) },
                            modifier = Modifier.weight(1f),
                        )
                    }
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
                    val dangerColor = MaterialTheme.appColors.danger
                    val columns = listOf(
                        ReportColumn<JsonObject>(
                            header = "Sl",
                            width = ReportColWidth.Fixed(44.dp),
                            align = TextAlign.Center,
                        ) { _, index -> cellText((index + 1).toString(), align = TextAlign.Center) },
                        ReportColumn(
                            header = "Vr. No.",
                            width = ReportColWidth.Fixed(120.dp),
                            align = TextAlign.Start,
                        ) { row, _ -> cellText(row.str("vr_no").ifBlank { "-" }, align = TextAlign.Start) },
                        ReportColumn(
                            header = "VR Date",
                            width = ReportColWidth.Fixed(96.dp),
                            align = TextAlign.Center,
                        ) { row, _ -> cellText(displayDate(row.str("vr_date")), align = TextAlign.Center) },
                        ReportColumn(
                            header = "Employee",
                            width = ReportColWidth.Fixed(150.dp),
                            align = TextAlign.Start,
                        ) { row, _ -> cellText(row.str("employee_name").ifBlank { "-" }, align = TextAlign.Start, maxLines = 2) },
                        // Web :129-133: the remarks without their fixed prefix.
                        ReportColumn(
                            header = "Month",
                            width = ReportColWidth.Fixed(120.dp),
                            align = TextAlign.Start,
                        ) { row, _ ->
                            cellText(row.str("remarks").replace("Loan deduction for the month of ", ""), align = TextAlign.Start, maxLines = 2)
                        },
                        ReportColumn(
                            header = "Times",
                            width = ReportColWidth.Fixed(64.dp),
                            align = TextAlign.Center,
                        ) { row, _ -> cellText(row.str("dup_count"), align = TextAlign.Center, bold = true, color = dangerColor) },
                        ReportColumn(
                            header = "Amounts",
                            width = ReportColWidth.Fixed(120.dp),
                            align = TextAlign.Start,
                        ) { row, _ -> cellText(row.str("amounts"), align = TextAlign.Start, maxLines = 2) },
                        ReportColumn(
                            header = "Total Deducted (Tk)",
                            width = ReportColWidth.Fixed(130.dp),
                            align = TextAlign.End,
                        ) { row, _ -> cellText(AmountFormat.formatOrDash(row.num("total_deducted")), align = TextAlign.End) },
                        ReportColumn(
                            header = "Action",
                            width = ReportColWidth.Fixed(100.dp),
                            align = TextAlign.Center,
                        ) { row, _ ->
                            ReportTableCell.Slot {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    LinkButton(
                                        text = if (state.clearingKey == row.mismatchKey()) "Clearing..." else "Clear",
                                        onClick = { viewModel.requestClear(row) },
                                        enabled = state.clearingKey == null,
                                    )
                                }
                            }
                        },
                    )
                    ReportTable(
                        columns = columns,
                        data = state.rows,
                        modifier = Modifier.weight(1f),
                        noDataMessage = "No data found.",
                        reloading = state.isLoading,
                    )
                }
            }
        }
    }
}
