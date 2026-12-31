package com.example.cashbookbd.ui.hrm

import android.content.Context
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.HrmRepository
import com.example.cashbookbd.data.repository.ReportRepository
import com.example.cashbookbd.data.repository.SelectorRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.report.ReportSelectorSource
import com.example.cashbookbd.ui.components.AppDialog
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SearchableSelectDropdown
import com.example.cashbookbd.ui.components.SummaryTile
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.ReportColWidth
import com.example.cashbookbd.ui.reports.ReportColumn
import com.example.cashbookbd.ui.reports.ReportTable
import com.example.cashbookbd.ui.reports.ReportTableCell
import com.example.cashbookbd.ui.reports.cellText
import com.example.cashbookbd.ui.reports.model.BranchOption
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.appColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

/** One device code the terminal knows and the software does not. */
data class UnmatchedPunch(
    val deviceId: String,
    val code: String,
    val deviceName: String,
    val punchTotal: Long,
    val firstPunchAt: String,
    val lastPunchAt: String,
)

private val ALL_BRANCHES = BranchOption(id = 0L, name = "All Branches")

data class UnmatchedPunchesUiState(
    val branches: List<BranchOption> = listOf(ALL_BRANCHES),
    val selectedBranch: BranchOption = ALL_BRANCHES,
    val isBranchesLoading: Boolean = true,
    val isLoading: Boolean = false,
    val rows: List<UnmatchedPunch> = emptyList(),
    val error: String? = null,
    val notice: String? = null,
    /** The row whose Map dialog is open, and the employee picked in it. */
    val mapping: UnmatchedPunch? = null,
    val picked: SelectorOption? = null,
    val isSaving: Boolean = false,
    /** The row whose Delete confirm is open. */
    val deleting: UnmatchedPunch? = null,
    val sessionExpired: Boolean = false,
)

class UnmatchedPunchesViewModel(
    private val hrmRepository: HrmRepository,
    private val reportRepository: ReportRepository,
    private val selectorRepository: SelectorRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(UnmatchedPunchesUiState())
    val uiState: StateFlow<UnmatchedPunchesUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            // The web opens on the user's own branch (listed first), with All Branches above it.
            when (val result = reportRepository.getBranches()) {
                is Resource.Success -> _uiState.update {
                    it.copy(
                        isBranchesLoading = false,
                        branches = listOf(ALL_BRANCHES) + result.data.branches,
                        selectedBranch = result.data.branches.firstOrNull() ?: ALL_BRANCHES,
                    )
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isBranchesLoading = false, sessionExpired = it.sessionExpired || result.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
            load()
        }
    }

    fun onBranchSelected(branch: BranchOption) {
        _uiState.update { it.copy(selectedBranch = branch) }
        load()
    }

    fun load() {
        val branchId = _uiState.value.selectedBranch.id
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            when (val result = hrmRepository.unmatchedPunches(branchId)) {
                is Resource.Success -> _uiState.update { it.copy(isLoading = false, rows = result.data) }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun openMap(row: UnmatchedPunch) = _uiState.update { it.copy(mapping = row, picked = null, error = null) }

    fun closeMap() = _uiState.update { it.copy(mapping = null, picked = null) }

    fun onPicked(option: SelectorOption) = _uiState.update { it.copy(picked = option) }

    suspend fun searchEmployees(query: String): Resource<List<SelectorOption>> =
        selectorRepository.fetch(source = ReportSelectorSource.EMPLOYEE, query = query)

    /** POST assign — rebuilds attendance from the code's punches (not a voucher). */
    fun assign() {
        val state = _uiState.value
        val row = state.mapping ?: return
        val employee = state.picked ?: return
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            when (val result = hrmRepository.assignUnmatched(row.deviceId, row.code, employee.id)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isSaving = false, mapping = null, picked = null, notice = result.data) }
                    load()
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isSaving = false,
                        error = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun askDelete(row: UnmatchedPunch) = _uiState.update { it.copy(deleting = row, error = null) }
    fun closeDelete() = _uiState.update { it.copy(deleting = null) }

    /** For good, from the database: only this code's unclaimed punches. */
    fun delete() {
        val row = _uiState.value.deleting ?: return
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            when (val result = hrmRepository.deleteUnmatched(row.deviceId, row.code)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isSaving = false, deleting = null, notice = result.data) }
                    load()
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isSaving = false, deleting = null, error = result.message, sessionExpired = it.sessionExpired || result.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                UnmatchedPunchesViewModel(
                    hrmRepository = ServiceLocator.provideHrmRepository(appContext),
                    reportRepository = ServiceLocator.provideReportRepository(appContext),
                    selectorRepository = ServiceLocator.provideSelectorRepository(appContext),
                )
            }
        }
    }
}

/** "2026-11-30 08:05:00" → "30/11/2026, 08:05 am" (the web's en-GB format). */
private fun punchTime(value: String): String {
    if (value.isBlank()) return "-"
    val parsed = runCatching {
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(value.replace('T', ' ').take(19))
    }.getOrNull() ?: return value
    return SimpleDateFormat("dd/MM/yyyy, hh:mm a", Locale.US).format(parsed).lowercase(Locale.US)
}

/**
 * Unmatched Punches — the web's Attendance tab of codes on a terminal that no
 * employee owns. Punches are kept until claimed; mapping a code to an employee
 * rebuilds every day it ever sent. The web's per-row picker + Map button is a
 * Map link here that opens the picker in a dialog.
 */
@Composable
fun UnmatchedPunchesScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val viewModel: UnmatchedPunchesViewModel =
        viewModel(factory = UnmatchedPunchesViewModel.provideFactory(context))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.sessionExpired) {
        LaunchedEffect(Unit) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    val columns = listOf(
        ReportColumn<UnmatchedPunch>("SL. NO.", ReportColWidth.Fixed(56.dp), TextAlign.Center) { _, index ->
            cellText((index + 1).toString(), align = TextAlign.Center)
        },
        ReportColumn<UnmatchedPunch>("DEVICE CODE", ReportColWidth.Fixed(100.dp)) { r, _ ->
            cellText(r.code, bold = true)
        },
        ReportColumn<UnmatchedPunch>("DEVICE", ReportColWidth.Fixed(120.dp)) { r, _ ->
            cellText(r.deviceName.ifBlank { "-" }, maxLines = 2)
        },
        ReportColumn<UnmatchedPunch>("PUNCHES", ReportColWidth.Fixed(76.dp), TextAlign.Center) { r, _ ->
            cellText(if (r.punchTotal == 0L) "-" else r.punchTotal.toString(), align = TextAlign.Center)
        },
        ReportColumn<UnmatchedPunch>("FIRST PUNCH", ReportColWidth.Fixed(150.dp)) { r, _ ->
            cellText(punchTime(r.firstPunchAt))
        },
        ReportColumn<UnmatchedPunch>("LAST PUNCH", ReportColWidth.Fixed(150.dp)) { r, _ ->
            cellText(punchTime(r.lastPunchAt))
        },
        ReportColumn<UnmatchedPunch>("ACTION", ReportColWidth.Fixed(130.dp), TextAlign.Center) { r, _ ->
            ReportTableCell.Slot {
                androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinkButton(text = "Map", onClick = { viewModel.openMap(r) })
                    LinkButton(text = "Delete", onClick = { viewModel.askDelete(r) })
                }
            }
        },
    )

    AuthenticatedShell(
        title = "Unmatched Punches",
        currentRoute = Routes.HRM,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.padding(horizontal = ScreenGutter, vertical = 8.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    HrmBranchDropdown(
                        branches = state.branches,
                        selected = state.selectedBranch,
                        isLoading = state.isBranchesLoading,
                        onSelected = viewModel::onBranchSelected,
                        modifier = Modifier.weight(1f),
                    )
                    PrimaryButton(
                        text = "Refresh",
                        onClick = viewModel::load,
                        enabled = !state.isLoading,
                        isLoading = state.isLoading,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "These codes are on a terminal but not on any employee. The punches are kept until " +
                        "they are claimed — mapping a code rebuilds every day it ever sent.",
                    color = MaterialTheme.appColors.textOnScreenMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
                (state.error ?: state.notice)?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodySmall)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PunchTile("Unmatched Codes", com.example.cashbookbd.core.AmountFormat.count(state.rows.size))
                PunchTile("Punches Waiting", com.example.cashbookbd.core.AmountFormat.count(state.rows.sumOf { it.punchTotal }))
            }

            ReportTable(
                columns = columns,
                data = state.rows,
                noDataMessage = "Every code on every terminal belongs to an employee",
                reloading = state.isLoading,
            )
        }

        state.deleting?.let { row ->
            com.example.cashbookbd.ui.components.AppAlertDialog(
                title = "Delete these punches?",
                message = "Delete the ${row.punchTotal} unmatched punches of code ${row.code} (${row.deviceName}) from the database? They cannot be brought back.",
                confirmText = "Delete",
                onConfirm = viewModel::delete,
                onDismiss = viewModel::closeDelete,
                dismissText = "Keep them",
                destructive = true,
                isLoading = state.isSaving,
            )
        }

        state.mapping?.let { row ->
            AppDialog(
                title = androidx.compose.ui.res.stringResource(com.example.cashbookbd.R.string.hrm_map_code, row.code),
                confirmText = "Map",
                onConfirm = viewModel::assign,
                onDismiss = viewModel::closeMap,
                isLoading = state.isSaving,
                confirmEnabled = state.picked != null,
            ) {
                Column {
                    Text(
                        row.deviceName,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(8.dp))
                    SearchableSelectDropdown(
                        selected = state.picked,
                        onSelected = viewModel::onPicked,
                        search = viewModel::searchEmployees,
                        label = "Match To Employee",
                        placeholder = "Search employee",
                    )
                    state.error?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun PunchTile(label: String, value: String) {
    SummaryTile {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = AppFontWeight.Bold,
            maxLines = 1,
        )
    }
}
