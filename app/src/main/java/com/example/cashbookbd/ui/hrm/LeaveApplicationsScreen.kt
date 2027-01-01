package com.example.cashbookbd.ui.hrm

import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.muted
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.AppFontWeight
import android.content.Context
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.LoadingOverlay
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.FieldFrame
import com.example.cashbookbd.ui.components.FieldTextInput
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SearchableSelectDropdown
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.hrm.model.HrmOption
import com.example.cashbookbd.data.repository.HrmAttendanceRepository
import com.example.cashbookbd.data.repository.LeaveRow
import com.example.cashbookbd.session.Permissions
import com.example.cashbookbd.ui.reports.model.BranchOption
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LeaveApplicationsUiState(
    val branches: List<BranchOption> = emptyList(),
    val selectedBranch: BranchOption? = null,
    val isBranchesLoading: Boolean = false,

    val leaveTypes: List<HrmOption> = emptyList(),
    val selectedLeaveType: HrmOption? = null,
    val employee: SelectorOption? = null,
    val fromDate: SimpleDate = SimpleDate.today(),
    val toDate: SimpleDate = SimpleDate.today(),
    val reason: String = "",

    val isSaving: Boolean = false,
    val saveMessage: String? = null,
    val saveError: String? = null,

    /** The list's own filter row (web LeaveApplications.tsx:71, 237-277): From, To, Branch, Load. */
    val filterFrom: SimpleDate = SimpleDate.today(),
    val filterTo: SimpleDate = SimpleDate.today(),
    /** "" = All Branches. */
    val filterBranchId: String = "",

    val applications: List<LeaveRow> = emptyList(),
    val isListLoading: Boolean = false,
    val listError: String? = null,
    val approvingId: String? = null,
    /** hrm.leave.approve: without it Approve / Reject stay hidden (web LeaveApplications.tsx:63). */
    val canApprove: Boolean = false,

    val sessionExpired: Boolean = false,
) {
    val canSave: Boolean
        get() = selectedBranch != null && employee != null && selectedLeaveType != null && !isSaving
}

class LeaveApplicationsViewModel(
    private val hrmRepository: HrmRepository,
    private val reportRepository: ReportRepository,
    private val selectorRepository: SelectorRepository,
    private val attendanceRepository: HrmAttendanceRepository,
    canApprove: Boolean,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LeaveApplicationsUiState(canApprove = canApprove))
    val uiState: StateFlow<LeaveApplicationsUiState> = _uiState.asStateFlow()

    init {
        loadBranches()
        loadLeaveTypes()
    }

    private fun loadBranches() {
        _uiState.update { it.copy(isBranchesLoading = true) }
        viewModelScope.launch {
            when (val result = reportRepository.getBranches()) {
                is Resource.Success -> {
                    val today = result.data.transactionDate ?: SimpleDate.today()
                    _uiState.update {
                        it.copy(
                            isBranchesLoading = false,
                            branches = result.data.branches,
                            selectedBranch = it.selectedBranch ?: result.data.branches.firstOrNull(),
                            fromDate = today,
                            toDate = today,
                            filterFrom = today,
                            filterTo = today,
                            filterBranchId = (it.selectedBranch ?: result.data.branches.firstOrNull())?.id?.toString().orEmpty(),
                        )
                    }
                    loadApplications()
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isBranchesLoading = false,
                        listError = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    private fun loadLeaveTypes() {
        viewModelScope.launch {
            val result = hrmRepository.getLeaveTypeOptions()
            if (result is Resource.Success) {
                _uiState.update { it.copy(leaveTypes = result.data) }
            }
        }
    }

    /** The list follows its own filter row, not the apply form (web LeaveApplications.tsx:92-94). */
    fun loadApplications() {
        val state = _uiState.value
        if (state.filterTo.toApi() < state.filterFrom.toApi()) {
            _uiState.update { it.copy(listError = "To date cannot be before From date") }
            return
        }
        _uiState.update { it.copy(isListLoading = true, listError = null) }
        viewModelScope.launch {
            val result = attendanceRepository.leaveApplications(
                branchId = state.filterBranchId.toLongOrNull(),
                dateFrom = state.filterFrom.toApi(),
                dateTo = state.filterTo.toApi(),
            )
            when (result) {
                is Resource.Success -> _uiState.update {
                    it.copy(isListLoading = false, applications = result.data)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isListLoading = false,
                        listError = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onBranchSelected(branch: BranchOption) {
        _uiState.update { it.copy(selectedBranch = branch, employee = null) }
    }

    fun onFromDate(date: SimpleDate) {
        _uiState.update {
            // Keep To >= From (ISO strings compare correctly).
            val to = if (it.toDate.toApi() < date.toApi()) date else it.toDate
            it.copy(fromDate = date, toDate = to)
        }
    }

    fun onToDate(date: SimpleDate) = _uiState.update { it.copy(toDate = date) }
    fun onFilterFrom(date: SimpleDate) = _uiState.update { it.copy(filterFrom = date) }
    fun onFilterTo(date: SimpleDate) = _uiState.update { it.copy(filterTo = date) }
    fun onFilterBranch(option: SelectorOption) = _uiState.update { it.copy(filterBranchId = option.id) }
    fun onEmployeeSelected(option: SelectorOption) = _uiState.update { it.copy(employee = option) }
    fun onLeaveTypeSelected(option: HrmOption) = _uiState.update { it.copy(selectedLeaveType = option) }
    fun onReason(value: String) = _uiState.update { it.copy(reason = value) }

    suspend fun searchEmployees(query: String): Resource<List<SelectorOption>> =
        selectorRepository.fetch(
            source = ReportSelectorSource.EMPLOYEE,
            query = query,
            branchId = _uiState.value.selectedBranch?.id,
        )

    fun save() {
        val state = _uiState.value
        val branch = state.selectedBranch ?: return
        val employeeId = state.employee?.id?.toLongOrNull() ?: return
        val leaveType = state.selectedLeaveType ?: return
        if (state.isSaving) return

        _uiState.update { it.copy(isSaving = true, saveMessage = null, saveError = null) }
        viewModelScope.launch {
            val result = hrmRepository.saveLeaveApplication(
                branchId = branch.id,
                employeeId = employeeId,
                leaveTypeId = leaveType.id,
                fromDate = state.fromDate.toApi(),
                toDate = state.toDate.toApi(),
                reason = state.reason,
            )
            when (result) {
                is Resource.Success -> {
                    _uiState.update {
                        it.copy(isSaving = false, saveMessage = result.data, employee = null, reason = "")
                    }
                    loadApplications()
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isSaving = false,
                        saveError = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    /**
     * Approved or rejected from the list, either way round: an approved leave
     * can be rejected and a rejected one approved (web LeaveApplications.tsx:121-135, 157-166).
     */
    fun approve(applicationId: String, approve: Boolean) {
        if (_uiState.value.approvingId != null || !_uiState.value.canApprove) return
        _uiState.update { it.copy(approvingId = applicationId, saveError = null, saveMessage = null) }
        viewModelScope.launch {
            val result = attendanceRepository.approveLeave(
                id = applicationId,
                status = if (approve) "approved" else "rejected",
                remarks = if (approve) "Approved from leave list" else "Rejected from leave list",
            )
            when (result) {
                is Resource.Success -> {
                    _uiState.update { it.copy(approvingId = null, saveMessage = result.data) }
                    loadApplications()
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        approvingId = null,
                        saveError = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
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
                LeaveApplicationsViewModel(
                    hrmRepository = ServiceLocator.provideHrmRepository(appContext),
                    reportRepository = ServiceLocator.provideReportRepository(appContext),
                    selectorRepository = ServiceLocator.provideSelectorRepository(appContext),
                    attendanceRepository = HrmAttendanceRepository(ServiceLocator.provideWebApi(appContext)),
                    canApprove = Permissions.has(
                        ServiceLocator.provideSessionManager(appContext).state.value.settings?.permissions,
                        "hrm.leave.approve",
                    ),
                )
            }
        }
    }
}

/**
 * Leave Applications: the web page's apply form (employee, leave type, dates,
 * reason) over the application list, with its own From / To / Branch filter, and approve/reject actions.
 */
@Composable
fun LeaveApplicationsScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val viewModel: LeaveApplicationsViewModel =
        viewModel(factory = LeaveApplicationsViewModel.provideFactory(context))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.sessionExpired) {
        LaunchedEffect(Unit) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    AuthenticatedShell(
        title = "Leave Applications",
        currentRoute = Routes.HRM,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
            ) {
                item {
                    HrmBranchDropdown(
                        branches = state.branches,
                        selected = state.selectedBranch,
                        isLoading = state.isBranchesLoading,
                        onSelected = viewModel::onBranchSelected,
                    )
                    Spacer(Modifier.height(12.dp))
                    SearchableSelectDropdown(
                        selected = state.employee,
                        onSelected = viewModel::onEmployeeSelected,
                        search = viewModel::searchEmployees,
                        label = "Select Employee",
                    )
                    Spacer(Modifier.height(12.dp))
                    AppSelectDropdown(
                        label = "Leave Type",
                        options = state.leaveTypes.map { SelectorOption(it.id, it.name) },
                        selected = state.selectedLeaveType?.let { SelectorOption(it.id, it.name) },
                        onSelected = { option -> viewModel.onLeaveTypeSelected(HrmOption(option.id, option.label)) },
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                        HrmDateField(
                            label = "From",
                            value = state.fromDate,
                            context = context,
                            onSelected = viewModel::onFromDate,
                            modifier = Modifier.weight(1f),
                        )
                        HrmDateField(
                            label = "To",
                            value = state.toDate,
                            context = context,
                            onSelected = viewModel::onToDate,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    FieldFrame(label = "Reason (optional)") {
                        FieldTextInput(
                            value = state.reason,
                            onValueChange = viewModel::onReason,
                            placeholder = "",
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    PrimaryButton(
                        text = "Apply Leave",
                        onClick = viewModel::save,
                        enabled = state.canSave,
                        isLoading = state.isSaving,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    state.saveMessage?.let {
                        Spacer(Modifier.height(10.dp))
                        Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                    }
                    state.saveError?.let {
                        Spacer(Modifier.height(10.dp))
                        Text(it, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodySmall)
                    }

                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = "Applications",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = AppFontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(8.dp))
                    // The list's own filter row (web LeaveApplications.tsx:237-277).
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                        HrmDateField(
                            label = "From",
                            value = state.filterFrom,
                            context = context,
                            onSelected = viewModel::onFilterFrom,
                            modifier = Modifier.weight(1f),
                        )
                        HrmDateField(
                            label = "To",
                            value = state.filterTo,
                            context = context,
                            onSelected = viewModel::onFilterTo,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    val branchOptions = listOf(SelectorOption("", "All Branches")) +
                        state.branches.map { SelectorOption(it.id.toString(), it.name) }
                    AppSelectDropdown(
                        label = "Branch",
                        options = branchOptions,
                        selected = branchOptions.firstOrNull { it.id == state.filterBranchId },
                        onSelected = viewModel::onFilterBranch,
                    )
                    Spacer(Modifier.height(12.dp))
                    SecondaryButton(
                        text = "Load",
                        onClick = viewModel::loadApplications,
                        isLoading = state.isListLoading,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                }

                when {
                    // First load only: a reload keeps the last list up under the overlay.
                    state.isListLoading && state.applications.isEmpty() -> item {
                        LoadingState()
                    }
                    state.listError != null -> item {
                        Text(
                            text = state.listError.orEmpty(),
                            color = MaterialTheme.colorScheme.onBackground,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    state.applications.isEmpty() -> item {
                        Text(
                            text = "No leave applications in this period.",
                            color = MaterialTheme.appColors.textOnScreenMuted,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    else -> items(state.applications, key = { it.id }) { application ->
                        LeaveApplicationRow(
                            application = application,
                            isApproving = state.approvingId == application.id,
                            canApprove = state.canApprove,
                            onApprove = { viewModel.approve(application.id, approve = true) },
                            onReject = { viewModel.approve(application.id, approve = false) },
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
            // Over the list, not in it: the applications stay put while it reloads.
            LoadingOverlay(state.isListLoading && state.applications.isNotEmpty())
        }
    }
}

@Composable
private fun LeaveApplicationRow(
    application: LeaveRow,
    isApproving: Boolean,
    canApprove: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = application.employeeName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = AppFontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                // An icon, as on the web (StateIcon, 64375b5e); a tap says the word.
                application.approvalStatus.lowercase().let { v ->
                    val shown = if (v == "approved" || v == "rejected") v else "pending"
                    StateIcon(shown, stateWord(shown))
                }
            }
            Spacer(Modifier.height(4.dp))
            Row {
                // The API answers in yyyy-MM-dd; the office reads dates day
                // first, the same way the pickers above this list show them.
                LabelValue("From", displayDate(application.fromDate), Modifier.weight(1f))
                LabelValue("To", displayDate(application.toDate), Modifier.weight(1f))
                LabelValue("Type", application.leaveTypeName.ifBlank { "-" }, Modifier.weight(1f))
                LabelValue("Days", application.requestedDays.ifBlank { "-" }, Modifier.weight(1f))
            }
            // The approved split (web LeaveApplications.tsx:145-146): blank until approved.
            Spacer(Modifier.height(4.dp))
            Row {
                LabelValue("Paid", application.paidDays.ifBlank { "-" }, Modifier.weight(1f))
                LabelValue("Unpaid", application.unpaidDays.ifBlank { "-" }, Modifier.weight(1f))
                Spacer(Modifier.weight(2f))
            }
            if (application.reason.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = application.reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Approve shows unless already approved, Reject unless already
            // rejected, so either decision can be reversed (web :157-166).
            val status = application.approvalStatus.lowercase()
            val showApprove = canApprove && status != "approved"
            val showReject = canApprove && status != "rejected"
            if (showApprove || showReject) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (showApprove) {
                        PrimaryButton(
                            text = "Approve",
                            onClick = onApprove,
                            isLoading = isApproving,
                            compact = true,
                        )
                    }
                    if (showReject) {
                        SecondaryButton(
                            text = "Reject",
                            onClick = onReject,
                            enabled = !isApproving,
                            compact = true,
                        )
                    }
                }
            }
        }
    }
}

/** yyyy-MM-dd -> dd/MM/yyyy; anything else passes through untouched. */
private fun displayDate(raw: String): String {
    val parts = raw.trim().substringBefore('T').substringBefore(' ').split('-')
    if (parts.size == 3 && parts[0].length == 4 && parts.all { it.toIntOrNull() != null }) {
        val (y, m, d) = parts
        return "${d.padStart(2, '0')}/${m.padStart(2, '0')}/$y"
    }
    return raw
}
