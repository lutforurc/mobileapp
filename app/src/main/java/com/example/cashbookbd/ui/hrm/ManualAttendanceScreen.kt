package com.example.cashbookbd.ui.hrm

import com.example.cashbookbd.ui.components.AppTab
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.example.cashbookbd.ui.components.RowIconButton
import com.example.cashbookbd.ui.components.StatusChip
import com.example.cashbookbd.ui.components.StatusTone
import com.example.cashbookbd.ui.reports.ReportColWidth
import com.example.cashbookbd.ui.reports.ReportColumn
import com.example.cashbookbd.ui.reports.ReportTable
import com.example.cashbookbd.ui.reports.ReportTableCell
import com.example.cashbookbd.ui.reports.cellText
import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.PillShape
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.CardShape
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import com.example.cashbookbd.ui.components.AppAlertDialog
import com.example.cashbookbd.ui.components.LoadingOverlay
import com.example.cashbookbd.ui.components.AppLoader
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.cashbookbd.data.repository.HrmAttendanceRepository
import com.example.cashbookbd.data.repository.HrmRepository
import com.example.cashbookbd.session.Permissions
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
import com.example.cashbookbd.ui.hrm.model.AttendanceEntry
import com.example.cashbookbd.ui.hrm.model.AttendanceSaveResult
import com.example.cashbookbd.ui.hrm.model.ExistingAttendance
import com.example.cashbookbd.ui.hrm.model.HrmOption
import com.example.cashbookbd.ui.reports.model.BranchOption
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The attendance statuses the store endpoint accepts, in the web's order. */
internal val ATTENDANCE_STATUSES = listOf(
    SelectorOption("present", "Present"),
    SelectorOption("absent", "Absent"),
    SelectorOption("half_day", "Half Day"),
    SelectorOption("leave", "Leave"),
    SelectorOption("holiday", "Holiday"),
    SelectorOption("weekly_holiday", "Weekly Holiday"),
    SelectorOption("late", "Late"),
    SelectorOption("early_out", "Early Out"),
    SelectorOption("pending", "Pending"),
)

/** The web's Attendance Type dropdown (employment types). */
private val ATTENDANCE_TYPES = listOf(
    SelectorOption("monthly", "Monthly Employee"),
    SelectorOption("daily", "Daily Labour"),
    SelectorOption("shifting", "Shift Based Employee"),
)

/**
 * Every day of a date range, one at a time — the web's `rangeDays` (d236bd59).
 * A backwards range yields nothing, and the walk stops at 31 days so a typo in
 * the year cannot turn a range approval into hundreds of requests.
 *
 * Pure, so the rule can be tested without a device.
 */
fun attendanceRangeDays(from: SimpleDate, to: SimpleDate): List<SimpleDate> {
    if (to.toApi() < from.toApi()) return emptyList()
    val days = mutableListOf<SimpleDate>()
    var cursor = from
    while (cursor.toApi() <= to.toApi() && days.size < 31) {
        days += cursor
        cursor = cursor.plusDays(1)
    }
    return days
}

data class ManualAttendanceUiState(
    val branches: List<BranchOption> = emptyList(),
    val selectedBranch: BranchOption? = null,
    val isBranchesLoading: Boolean = false,

    val shifts: List<HrmOption> = emptyList(),
    val selectedShift: HrmOption? = null,

    val employee: SelectorOption? = null,
    val employmentType: SelectorOption = ATTENDANCE_TYPES.first(),
    val date: SimpleDate = SimpleDate.today(),
    val inTime: String = "",
    val outTime: String = "",
    val otHours: String = "",
    val status: SelectorOption = ATTENDANCE_STATUSES.first(),
    val remarks: String = "",

    val isSaving: Boolean = false,
    /** The day already on file: asked about before it is replaced. */
    val existingAttendance: ExistingAttendance? = null,
    /** An approved row's pencil: asked first, as saving sends it back to pending. */
    val approvedEditEntry: AttendanceEntry? = null,
    /** The server's 422 approved_entry message, offered as the same confirm. */
    val approvedRefusal: String? = null,
    /** The clerk confirmed changing an approved day: Save sends confirm_approved. */
    val confirmApproved: Boolean = false,
    val showBulkConfirm: Boolean = false,
    val isBulkSaving: Boolean = false,
    val saveMessage: String? = null,
    val saveError: String? = null,

    // The web's Filter & Approval panel: its own branch + date range, independent
    // of the entry form's branch (web binds these to `filters.*`, not `form.*`).
    val listBranch: BranchOption? = null,
    /** The list's department ("" = all); opens on the smallest (web AttendanceEntries, owner 31 Dec 2026). */
    val listDepartments: List<com.example.cashbookbd.ui.reports.model.SelectorOption> = emptyList(),
    val listDepartment: com.example.cashbookbd.ui.reports.model.SelectorOption? = null,
    val listFrom: SimpleDate = SimpleDate.today(),
    val listTo: SimpleDate = SimpleDate.today(),
    /** "No Out only" pressed: the list holds just the days with an In and no Out (web 53a4fd00). */
    val listMissingOut: Boolean = false,
    val entries: List<AttendanceEntry> = emptyList(),
    val isEntriesLoading: Boolean = false,
    val entriesError: String? = null,
    /** Entry id whose approve/reject/delete call is in flight. */
    val actingId: String? = null,
    val isBulkApproving: Boolean = false,
    val showClearConfirm: Boolean = false,
    val isBulkClearing: Boolean = false,
    /** The web's Approve Range: read every day, approve what is still pending. */
    val showRangeApproveConfirm: Boolean = false,
    val isRangeApproving: Boolean = false,

    /** hrm.attendance.approve: approving is its own permission (web AttendanceEntries.tsx:216). */
    val canApprove: Boolean = false,
    /** The web's Fill Range: the entry form's Date is the first day, this the last. */
    val fillTo: SimpleDate = SimpleDate.today(),
    val showFillConfirm: Boolean = false,
    val isFilling: Boolean = false,
    /** A rejected row's delete, asked first (web AttendanceEntries.tsx:887-920). */
    val deleteTarget: AttendanceEntry? = null,

    val sessionExpired: Boolean = false,
) {
    /** Days the fill covers, both ends included (web rangeDayCount). */
    val fillDayCount: Int
        get() = if (fillTo.toApi() < date.toApi()) 0 else attendanceRangeDays(date, fillTo).size

    val canSave: Boolean
        get() = selectedBranch != null && employee != null && !isSaving && !isBulkSaving

    val canBulk: Boolean
        get() = selectedBranch != null && !isSaving && !isBulkSaving

    // Anything not already approved is approvable in bulk — pending AND rejected,
    // matching the web's `approval_status !== 'approved'` filter (a rejected entry
    // flips back to approved).
    val approvableCount: Int get() = entries.count { !it.isApproved }

    val approvedIds: List<String> get() = entries.filter { it.isApproved }.map { it.id }

    /** OT hours ("1.5") → minutes, null when blank/invalid. */
    val overtimeMinutes: Int?
        get() = otHours.trim().toDoubleOrNull()?.takeIf { it > 0 }?.times(60)?.toInt()
}

class ManualAttendanceViewModel(
    private val hrmRepository: HrmRepository,
    private val reportRepository: ReportRepository,
    private val selectorRepository: SelectorRepository,
    private val attendanceRepository: HrmAttendanceRepository,
    canApprove: Boolean,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ManualAttendanceUiState(canApprove = canApprove))
    val uiState: StateFlow<ManualAttendanceUiState> = _uiState.asStateFlow()

    init {
        loadBranches()
        loadShifts()
    }

    private fun loadBranches() {
        _uiState.update { it.copy(isBranchesLoading = true) }
        viewModelScope.launch {
            when (val result = reportRepository.getBranches()) {
                is Resource.Success -> {
                    _uiState.update {
                        val today = result.data.transactionDate ?: it.date
                        val firstBranch = result.data.branches.firstOrNull()
                        it.copy(
                            isBranchesLoading = false,
                            branches = result.data.branches,
                            selectedBranch = it.selectedBranch ?: firstBranch,
                            listBranch = it.listBranch ?: firstBranch,
                            date = today,
                            fillTo = today,
                            // The Register always opens on the real today (face-device punches
                            // arrive for today, web today()), not the transaction date.
                            listFrom = SimpleDate.today(),
                            listTo = SimpleDate.today(),
                        )
                    }
                    loadDepartments()
                    loadEntries()
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isBranchesLoading = false,
                        entriesError = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    /** All Department first; the smallest department (most staff last) chosen, so the first list is quick. */
    private suspend fun loadDepartments() {
        val (departments, _) = (attendanceRepository.departmentsAndGrades() as? Resource.Success)?.data ?: return
        if (departments.isEmpty()) return
        val counts = (attendanceRepository.gradePayRule() as? Resource.Success)?.data?.departmentCounts.orEmpty()
        val options = listOf(com.example.cashbookbd.ui.reports.model.SelectorOption("", "All Department")) +
            departments.map { com.example.cashbookbd.ui.reports.model.SelectorOption(it.id, it.name) }
        val smallest = departments
            .filter { (counts[it.id] ?: 0) > 0 }
            .sortedWith(compareBy({ counts[it.id] ?: 0 }, { it.id.toLongOrNull() ?: Long.MAX_VALUE }))
            .firstOrNull()
        _uiState.update { s ->
            s.copy(
                listDepartments = options,
                listDepartment = s.listDepartment ?: options.firstOrNull { it.id == smallest?.id } ?: options.first(),
            )
        }
    }

    fun onListDepartmentSelected(option: com.example.cashbookbd.ui.reports.model.SelectorOption) {
        _uiState.update { it.copy(listDepartment = option) }
        loadEntries()
    }

    private fun loadShifts() {
        viewModelScope.launch {
            val result = hrmRepository.getShiftOptions()
            if (result is Resource.Success) {
                _uiState.update { it.copy(shifts = result.data) }
            }
        }
    }

    /** The Filter & Approval panel's Load: existing entries for a branch + range. */
    fun loadEntries() {
        val state = _uiState.value
        // The list is driven by the filter panel's own branch (web: filters.branch_id),
        // falling back to the entry branch before the panel has initialised.
        val branch = state.listBranch ?: state.selectedBranch ?: return
        _uiState.update { it.copy(isEntriesLoading = true, entriesError = null) }
        viewModelScope.launch {
            applyEntriesResult(
                hrmRepository.getAttendanceEntries(
                    branchId = branch.id,
                    dateFrom = state.listFrom.toApi(),
                    dateTo = state.listTo.toApi(),
                    departmentId = state.listDepartment?.id.orEmpty(),
                    missingOut = state.listMissingOut,
                )
            )
        }
    }

    /** "No Out only": pressed, just those days; pressed again, every day. */
    fun toggleMissingOut() {
        _uiState.update { it.copy(listMissingOut = !it.listMissingOut) }
        loadEntries()
    }

    /** Success/error handling shared by both loads. */
    private fun applyEntriesResult(result: Resource<List<AttendanceEntry>>) {
        when (result) {
            is Resource.Success -> _uiState.update {
                it.copy(isEntriesLoading = false, entries = result.data)
            }
            is Resource.Error -> _uiState.update {
                it.copy(
                    isEntriesLoading = false,
                    entriesError = result.message,
                    sessionExpired = it.sessionExpired || result.isUnauthorized,
                )
            }
            Resource.Loading -> Unit
        }
    }

    fun onBranchSelected(branch: BranchOption) {
        // Point the list's branch at the entry branch too, so the list keeps
        // tracking it as before; the filter panel can still override it.
        _uiState.update { it.copy(selectedBranch = branch, listBranch = branch, employee = null) }
        loadEntries()
    }

    /** The filter panel's own branch — changed here does not reload until Load. */
    fun onListBranchSelected(branch: BranchOption) =
        _uiState.update { it.copy(listBranch = branch) }

    /**
     * The entry date also refocuses the list on that day, like before — but it
     * leaves the filter panel's branch alone, so changing a date never discards
     * the branch the user picked there (the entry "Load" button is the explicit
     * way to pull the list back to the entry branch).
     */
    fun onDateSelected(date: SimpleDate) {
        // The Register's From/To stay on today (face-device punches arrive for today);
        // only its own From/To fields move them.
        _uiState.update { it.copy(date = date, confirmApproved = false) }
    }

    fun onListFrom(date: SimpleDate) {
        _uiState.update {
            val to = if (it.listTo.toApi() < date.toApi()) date else it.listTo
            it.copy(listFrom = date, listTo = to)
        }
    }

    fun onListTo(date: SimpleDate) = _uiState.update { it.copy(listTo = date) }

    fun onEmployeeSelected(option: SelectorOption) = _uiState.update { it.copy(employee = option, confirmApproved = false) }
    fun onShiftSelected(option: HrmOption) = _uiState.update { it.copy(selectedShift = option) }
    fun onTypeSelected(option: SelectorOption) = _uiState.update { it.copy(employmentType = option) }
    fun onStatusSelected(option: SelectorOption) = _uiState.update { it.copy(status = option) }
    fun onInTime(value: String) = _uiState.update { it.copy(inTime = value) }
    fun onOutTime(value: String) = _uiState.update { it.copy(outTime = value) }
    fun onOtHours(value: String) = _uiState.update { it.copy(otHours = value) }
    fun onRemarks(value: String) = _uiState.update { it.copy(remarks = value) }

    /**
     * The table's edit (pencil) action: pull a row's values back into the entry
     * form so it can be adjusted and re-saved (Save Single sends update_existing).
     * Shift isn't restored — a row carries only the shift name, not its id, and
     * the field is optional anyway.
     */
    fun startEdit(entry: AttendanceEntry) {
        // An approved day is asked about first: saving sends it back to pending.
        if (entry.isApproved) _uiState.update { it.copy(approvedEditEntry = entry) }
        else applyEdit(entry, confirmApproved = false)
    }

    fun onApprovedEditDismiss() = _uiState.update { it.copy(approvedEditEntry = null) }

    fun onApprovedEditConfirm() {
        val entry = _uiState.value.approvedEditEntry ?: return
        _uiState.update { it.copy(approvedEditEntry = null) }
        applyEdit(entry, confirmApproved = true)
    }

    private fun applyEdit(entry: AttendanceEntry, confirmApproved: Boolean) = _uiState.update {
        it.copy(
            confirmApproved = confirmApproved,
            employee = SelectorOption(entry.employeeId, entry.employeeName),
            employmentType = ATTENDANCE_TYPES.firstOrNull { t -> t.id == entry.employmentType }
                ?: it.employmentType,
            date = SimpleDate.fromApi(entry.date) ?: it.date,
            inTime = entry.inTime,
            outTime = entry.outTime,
            otHours = if (entry.overtimeMinutes > 0) {
                String.format(java.util.Locale.US, "%.2f", entry.overtimeMinutes / 60.0)
            } else {
                ""
            },
            status = ATTENDANCE_STATUSES.firstOrNull { s -> s.id == entry.status } ?: it.status,
            remarks = entry.remarks,
            saveMessage = null,
            saveError = null,
        )
    }

    /**
     * The web's Reset: clear the entry form back to its defaults. Branch and date
     * are kept — on mobile the date drives the loaded list below, so resetting it
     * to today would silently jump that list; the web can afford to because its
     * list has its own separate date filter.
     */
    fun reset() = _uiState.update {
        it.copy(
            employee = null,
            selectedShift = null,
            employmentType = ATTENDANCE_TYPES.first(),
            inTime = "",
            outTime = "",
            otHours = "",
            status = ATTENDANCE_STATUSES.first(),
            remarks = "",
            confirmApproved = false,
            saveMessage = null,
            saveError = null,
        )
    }

    /**
     * The web's form-panel Load: (re)fetch the list for the entry Date as a single
     * day, mirroring handleBulkLoad's date_from == date_to == attendance_date. The
     * Filter & Approval panel keeps its own range-based Load.
     */
    fun loadForEntryDate() {
        val state = _uiState.value
        val branch = state.selectedBranch ?: return
        // Point the filter panel at the entry's day/branch so the two stay in step,
        // then run the roster load (include_employee_list=1) for that single day —
        // the web's handleBulkLoad, distinct from the filter panel's range Load.
        _uiState.update {
            it.copy(
                listBranch = it.selectedBranch,
                listFrom = it.date,
                listTo = it.date,
                isEntriesLoading = true,
                entriesError = null,
            )
        }
        viewModelScope.launch {
            applyEntriesResult(
                hrmRepository.getAttendanceRoster(
                    branchId = branch.id,
                    date = state.date.toApi(),
                    shiftId = state.selectedShift?.id?.toLongOrNull(),
                    employmentType = state.employmentType.id,
                    inTime = state.inTime,
                    outTime = state.outTime,
                    status = state.status.id,
                    remarks = state.remarks,
                )
            )
        }
    }

    /** Employee typeahead, branch + type scoped like the web's dropdown. */
    suspend fun searchEmployees(query: String): Resource<List<SelectorOption>> =
        selectorRepository.fetch(
            source = ReportSelectorSource.EMPLOYEE,
            query = query,
            branchId = _uiState.value.selectedBranch?.id,
        )

    fun onReplaceDismiss() = _uiState.update { it.copy(existingAttendance = null) }

    fun onReplaceConfirm() {
        // Replacing an approved day is the clerk's confirm too (web: confirm_approved).
        val approved = _uiState.value.existingAttendance?.approvalStatus == "approved"
        _uiState.update { it.copy(existingAttendance = null) }
        save(replaceExisting = true, confirmApproved = approved)
    }

    fun onApprovedRefusalDismiss() = _uiState.update { it.copy(approvedRefusal = null) }

    fun onApprovedRefusalConfirm() {
        _uiState.update { it.copy(approvedRefusal = null) }
        save(replaceExisting = true, confirmApproved = true)
    }

    fun save() = save(replaceExisting = false)

    private fun save(replaceExisting: Boolean, confirmApproved: Boolean = false) {
        val state = _uiState.value
        val branch = state.selectedBranch ?: return
        val employeeId = state.employee?.id?.toLongOrNull() ?: return
        if (!state.canSave) return

        _uiState.update { it.copy(isSaving = true, saveMessage = null, saveError = null) }
        viewModelScope.launch {
            val result = hrmRepository.saveAttendance(
                branchId = branch.id,
                employeeId = employeeId,
                shiftId = state.selectedShift?.id?.toLongOrNull(),
                date = state.date.toApi(),
                inTime = state.inTime,
                outTime = state.outTime,
                status = state.status.id,
                remarks = state.remarks,
                employmentType = state.employmentType.id,
                overtimeMinutes = state.overtimeMinutes,
                // A confirmed approved row is that very row: no second ask (web).
                replaceExisting = replaceExisting || state.confirmApproved,
                confirmApproved = confirmApproved || state.confirmApproved,
            )
            when (result) {
                is Resource.Success -> when (val outcome = result.data) {
                    is AttendanceSaveResult.ApprovedEntry -> _uiState.update {
                        it.copy(isSaving = false, approvedRefusal = outcome.message)
                    }
                    // The day already has an entry: ask before replacing it.
                    is AttendanceSaveResult.Exists -> _uiState.update {
                        it.copy(isSaving = false, existingAttendance = outcome.existing)
                    }
                    is AttendanceSaveResult.Saved -> {
                        _uiState.update {
                            it.copy(
                                isSaving = false,
                                saveMessage = outcome.message,
                                confirmApproved = false,
                                employee = null,
                                inTime = "",
                                outTime = "",
                                otHours = "",
                                remarks = "",
                            )
                        }
                        loadEntries()
                    }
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

    fun onBulkClick() = _uiState.update { it.copy(showBulkConfirm = true) }
    fun onBulkDismiss() = _uiState.update { it.copy(showBulkConfirm = false) }

    /** The web's Bulk Entry: every active employee of the branch, one call. */
    fun bulkSave() {
        val state = _uiState.value
        val branch = state.selectedBranch ?: return
        if (state.isBulkSaving) return

        _uiState.update {
            it.copy(showBulkConfirm = false, isBulkSaving = true, saveMessage = null, saveError = null)
        }
        viewModelScope.launch {
            val result = hrmRepository.bulkStoreAttendance(
                branchId = branch.id,
                shiftId = state.selectedShift?.id?.toLongOrNull(),
                employmentType = state.employmentType.id,
                date = state.date.toApi(),
                inTime = state.inTime,
                outTime = state.outTime,
                status = state.status.id,
                remarks = state.remarks,
                overtimeMinutes = state.overtimeMinutes,
            )
            when (result) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isBulkSaving = false, saveMessage = result.data) }
                    loadEntries()
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isBulkSaving = false,
                        saveError = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onFillTo(date: SimpleDate) = _uiState.update { it.copy(fillTo = date) }

    /** Fill Range asks first: which days and how many (web AttendanceEntries.tsx:1474-1494). */
    fun onFillClick() {
        val state = _uiState.value
        when {
            state.fillTo.toApi() < state.date.toApi() ->
                _uiState.update { it.copy(saveError = "The last day cannot be before the first", saveMessage = null) }
            else -> _uiState.update { it.copy(showFillConfirm = true) }
        }
    }

    fun onFillDismiss() = _uiState.update { it.copy(showFillConfirm = false) }

    /**
     * The web's Fill Range (AttendanceEntries.tsx:665-700): the same payload as
     * the day's Bulk Entry, with `date_to`; days already on file keep their entry.
     */
    fun fillRange() {
        val state = _uiState.value
        val branch = state.selectedBranch ?: return
        if (state.isFilling) return
        _uiState.update { it.copy(showFillConfirm = false, isFilling = true, saveError = null, saveMessage = null) }
        viewModelScope.launch {
            val result = attendanceRepository.fillRange(
                branchId = branch.id,
                shiftId = state.selectedShift?.id,
                employmentType = state.employmentType.id,
                dateFrom = state.date.toApi(),
                dateTo = state.fillTo.toApi(),
                inTime = state.inTime,
                outTime = state.outTime,
                status = state.status.id,
                remarks = state.remarks,
            )
            when (result) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isFilling = false, saveMessage = result.data) }
                    loadEntries()
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isFilling = false,
                        saveError = result.message.ifBlank { "Range fill failed" },
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onDeleteClick(entry: AttendanceEntry) = _uiState.update { it.copy(deleteTarget = entry) }
    fun onDeleteDismiss() = _uiState.update { it.copy(deleteTarget = null) }
    fun onDeleteConfirm() {
        val entry = _uiState.value.deleteTarget ?: return
        _uiState.update { it.copy(deleteTarget = null) }
        delete(entry.id)
    }

    /**
     * One row's approval with the web's remark (AttendanceEntries.tsx:866-885,
     * 1114-1141): approve, reject, cancel an approval, or restore a rejected day.
     */
    fun setApproval(entryId: String, status: String, remarks: String) {
        if (_uiState.value.actingId != null || !_uiState.value.canApprove) return
        _uiState.update { it.copy(actingId = entryId, saveError = null, saveMessage = null) }
        viewModelScope.launch {
            val result = attendanceRepository.approveAttendance(entryId, status, remarks)
            when (result) {
                is Resource.Success -> {
                    _uiState.update { it.copy(actingId = null, saveMessage = result.data) }
                    loadEntries()
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        actingId = null,
                        saveError = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun delete(entryId: String) {
        if (_uiState.value.actingId != null) return
        _uiState.update { it.copy(actingId = entryId, saveError = null) }
        viewModelScope.launch {
            val result = hrmRepository.deleteAttendance(entryId)
            when (result) {
                is Resource.Success -> {
                    _uiState.update { it.copy(actingId = null, saveMessage = result.data) }
                    loadEntries()
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        actingId = null,
                        saveError = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    /** The web's Bulk Approve: approves every not-yet-approved entry (pending or
     *  rejected) in the list. */
    fun bulkApprove() {
        val approvable = _uiState.value.entries.filter { !it.isApproved }
        if (approvable.isEmpty() || _uiState.value.isBulkApproving || !_uiState.value.canApprove) return

        _uiState.update { it.copy(isBulkApproving = true, saveError = null, saveMessage = null) }
        viewModelScope.launch {
            var approved = 0
            var failed = 0
            approvable.forEach { entry ->
                when (attendanceRepository.approveAttendance(entry.id, "approved", "Bulk approved from attendance list")) {
                    is Resource.Success -> approved++
                    else -> failed++
                }
            }
            _uiState.update {
                it.copy(
                    isBulkApproving = false,
                    saveMessage = "Approved $approved entr${if (approved == 1) "y" else "ies"}" +
                        if (failed > 0) ", $failed failed" else "",
                )
            }
            loadEntries()
        }
    }

    fun onClearClick() = _uiState.update { it.copy(showClearConfirm = true) }
    fun onClearDismiss() = _uiState.update { it.copy(showClearConfirm = false) }

    fun onRangeApproveClick() = _uiState.update { it.copy(showRangeApproveConfirm = true) }
    fun onRangeApproveDismiss() = _uiState.update { it.copy(showRangeApproveConfirm = false) }

    /**
     * The web's Approve Range (d236bd59): read every day of the Fill From/Fill
     * To range one at a time — the path the daily list has always used — and
     * approve what came back still pending. Skipping leave days and entries
     * already approved; the approved days are then read back, so the message
     * reports what actually changed rather than what the servers accepted.
     */
    fun approveRange() {
        val state = _uiState.value
        val branch = state.selectedBranch ?: state.listBranch ?: return
        if (state.isRangeApproving || !state.canApprove) return
        val from = state.date
        val to = state.fillTo
        if (to.toApi() < from.toApi()) {
            _uiState.update { it.copy(showRangeApproveConfirm = false, saveError = "The last day cannot be before the first.") }
            return
        }
        val days = rangeDays(from, to)
        if (days.isEmpty()) {
            _uiState.update { it.copy(showRangeApproveConfirm = false, saveError = "Select the first and the last day of the range.") }
            return
        }

        _uiState.update {
            it.copy(showRangeApproveConfirm = false, isRangeApproving = true, saveError = null, saveMessage = null)
        }
        viewModelScope.launch {
            // Each day read on its own, like the daily list.
            val approvableEntries = mutableListOf<AttendanceEntry>()
            for (day in days) {
                when (val result = hrmRepository.getAttendanceEntries(
                    branchId = branch.id,
                    dateFrom = day.toApi(),
                    dateTo = day.toApi(),
                )) {
                    is Resource.Success -> approvableEntries += result.data.filter { entry ->
                        entry.id.isNotBlank() && !entry.isLeaveDay && !entry.isApproved
                    }
                    is Resource.Error -> if (result.isUnauthorized) {
                        _uiState.update { it.copy(isRangeApproving = false, sessionExpired = true) }
                        return@launch
                    }
                    Resource.Loading -> Unit
                }
            }

            if (approvableEntries.isEmpty()) {
                _uiState.update {
                    it.copy(isRangeApproving = false, saveMessage = "No pending attendance found in this range.")
                }
                return@launch
            }

            // Approve in ten-entry groups, the same per-entry endpoint the web
            // paces (web: approveEntryRows).
            var accepted = 0
            var firstMessage = ""
            for (chunk in approvableEntries.chunked(10)) {
                for (entry in chunk) {
                    when (val result = attendanceRepository.approveAttendance(entry.id, "approved", "Bulk approved from attendance list")) {
                        is Resource.Success -> {
                            accepted++
                            if (firstMessage.isBlank()) firstMessage = result.data
                        }
                        is Resource.Error -> {
                            if (firstMessage.isBlank()) firstMessage = result.message
                            if (result.isUnauthorized) {
                                _uiState.update { it.copy(isRangeApproving = false, sessionExpired = true) }
                                return@launch
                            }
                        }
                        Resource.Loading -> Unit
                    }
                }
            }

            // The HTTP code only says the request arrived; read the days back to
            // see what actually turned approved.
            val touchedDays = approvableEntries
                .map { it.date.take(10) }
                .filter { it.isNotBlank() }
                .distinct()
            var stillPending = 0
            for (day in touchedDays) {
                when (val result = hrmRepository.getAttendanceEntries(
                    branchId = branch.id,
                    dateFrom = day,
                    dateTo = day,
                )) {
                    is Resource.Success -> stillPending += result.data.count { entry ->
                        entry.id.isNotBlank() && !entry.isLeaveDay && !entry.isApproved
                    }
                    else -> Unit
                }
            }
            val approvedCount = (approvableEntries.size - stillPending).coerceAtLeast(0)

            _uiState.update {
                it.copy(
                    isRangeApproving = false,
                    saveMessage = if (approvedCount > 0) {
                        "Range approval completed. Approved: $approvedCount" +
                            (if (stillPending > 0) ", Still pending: $stillPending" else "")
                    } else {
                        firstMessage.ifBlank {
                            "The server accepted $accepted requests but none of the entries turned approved."
                        }
                    },
                )
            }
            loadEntries()
        }
    }

    /** Every day of the range, one day at a time (web rangeDays). */
    private fun rangeDays(from: SimpleDate, to: SimpleDate): List<SimpleDate> =
        attendanceRangeDays(from, to)

    /** The web's Bulk Clear: removes the list's APPROVED entries. */
    fun bulkClear() {
        val approvedIds = _uiState.value.approvedIds
        if (approvedIds.isEmpty() || _uiState.value.isBulkClearing) return

        _uiState.update {
            it.copy(showClearConfirm = false, isBulkClearing = true, saveError = null, saveMessage = null)
        }
        viewModelScope.launch {
            when (val result = hrmRepository.bulkClearAttendance(approvedIds)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isBulkClearing = false, saveMessage = result.data) }
                    loadEntries()
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isBulkClearing = false,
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
                ManualAttendanceViewModel(
                    hrmRepository = ServiceLocator.provideHrmRepository(appContext),
                    reportRepository = ServiceLocator.provideReportRepository(appContext),
                    selectorRepository = ServiceLocator.provideSelectorRepository(appContext),
                    attendanceRepository = HrmAttendanceRepository(ServiceLocator.provideWebApi(appContext)),
                    canApprove = Permissions.has(
                        ServiceLocator.provideSessionManager(appContext).state.value.settings?.permissions,
                        "hrm.attendance.approve",
                    ),
                )
            }
        }
    }
}

/**
 * Manual Attendance — the web page's three panels: the single/bulk entry form,
 * the Filter & Approval range with bulk actions, and the entry list with
 * approve/reject/delete per row.
 */
@Composable
fun ManualAttendanceScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    // true: the menu's Attendance Entry page (form only); false: the Register (filter + list).
    entryOnly: Boolean = false,
) {
    val context = LocalContext.current
    val viewModel: ManualAttendanceViewModel =
        viewModel(factory = ManualAttendanceViewModel.provideFactory(context))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.sessionExpired) {
        LaunchedEffect(Unit) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    if (state.showBulkConfirm) {
        AppAlertDialog(
            title = "Bulk attendance?",
            message = androidx.compose.ui.res.stringResource(
                com.example.cashbookbd.R.string.hrm_bulk_confirm,
                com.example.cashbookbd.core.NavigationLabels.of(state.status.label),
                com.example.cashbookbd.core.NavigationLabels.of(state.employmentType.label).lowercase(),
                state.date.toDisplay(),
            ),
            confirmText = "Save All",
            onConfirm = viewModel::bulkSave,
            onDismiss = viewModel::onBulkDismiss,
            dismissText = "Cancel",
        )
    }

    state.existingAttendance?.let { existing ->
        val approval = when (existing.approvalStatus) {
            "approved" -> "Approved"
            "rejected" -> "Rejected"
            else -> "Pending"
        }
        AppAlertDialog(
            title = "Attendance already exists",
            message = androidx.compose.ui.res.stringResource(
                com.example.cashbookbd.R.string.hrm_att_exists_message,
                existing.employeeName,
                SimpleDate.fromApi(existing.date)?.toDisplay() ?: existing.date,
                existing.inTime ?: "—",
                existing.outTime ?: "—",
                com.example.cashbookbd.core.NavigationLabels.of(approval),
            ) +
                if (existing.approvalStatus == "approved") {
                    "\n\n" + androidx.compose.ui.res.stringResource(com.example.cashbookbd.R.string.hrm_att_approved_replace_note)
                } else {
                    ""
                },
            confirmText = "Yes, replace",
            onConfirm = viewModel::onReplaceConfirm,
            onDismiss = viewModel::onReplaceDismiss,
            dismissText = "No",
        )
    }

    // An approved day: changing it sends it back to pending (web 799169a8).
    state.approvedEditEntry?.let { entry ->
        AppAlertDialog(
            title = androidx.compose.ui.res.stringResource(com.example.cashbookbd.R.string.hrm_att_approved_edit_title),
            message = androidx.compose.ui.res.stringResource(
                com.example.cashbookbd.R.string.hrm_att_approved_edit_message,
                entry.employeeName,
                SimpleDate.fromApi(entry.date)?.toDisplay() ?: entry.date,
            ),
            confirmText = androidx.compose.ui.res.stringResource(com.example.cashbookbd.R.string.hrm_att_approved_edit_yes),
            onConfirm = viewModel::onApprovedEditConfirm,
            onDismiss = viewModel::onApprovedEditDismiss,
            dismissText = androidx.compose.ui.res.stringResource(com.example.cashbookbd.R.string.common_cancel),
        )
    }

    // The server's own approved_entry refusal, shown as-is, same confirm.
    state.approvedRefusal?.let { message ->
        AppAlertDialog(
            title = androidx.compose.ui.res.stringResource(com.example.cashbookbd.R.string.hrm_att_approved_edit_title),
            message = message,
            confirmText = androidx.compose.ui.res.stringResource(com.example.cashbookbd.R.string.hrm_att_approved_edit_yes),
            onConfirm = viewModel::onApprovedRefusalConfirm,
            onDismiss = viewModel::onApprovedRefusalDismiss,
            dismissText = androidx.compose.ui.res.stringResource(com.example.cashbookbd.R.string.common_cancel),
        )
    }

    if (state.showRangeApproveConfirm) {
        AppAlertDialog(
            title = "Confirm Range Approval",
            message = androidx.compose.ui.res.stringResource(
                com.example.cashbookbd.R.string.hrm_range_approve_confirm,
                state.date.toDisplay(),
                state.fillTo.toDisplay(),
            ),
            confirmText = "Approve Range",
            onConfirm = viewModel::approveRange,
            onDismiss = viewModel::onRangeApproveDismiss,
            dismissText = "Cancel",
        )
    }

    // A range writes many rows, so it says which days and how many first (web :1474-1494).
    if (state.showFillConfirm) {
        AppAlertDialog(
            title = "Confirm Range Fill",
            message = "Fill attendance for\n" +
                "${state.date.toDisplay()} to ${state.fillTo.toDisplay()} — ${state.fillDayCount} days\n\n" +
                "Days the holiday calendar or the weekly policy keeps off are written as holidays, " +
                "and a day that already has an entry is left exactly as it is.",
            confirmText = "Fill Range",
            onConfirm = viewModel::fillRange,
            onDismiss = viewModel::onFillDismiss,
            dismissText = "Cancel",
        )
    }

    state.deleteTarget?.let { entry ->
        AppAlertDialog(
            title = "Confirm Deletion",
            message = "Delete attendance for\n${entry.employeeName}, " +
                (SimpleDate.fromApi(entry.date)?.toDisplay() ?: entry.date),
            confirmText = "Confirm",
            onConfirm = viewModel::onDeleteConfirm,
            onDismiss = viewModel::onDeleteDismiss,
            dismissText = "Cancel",
            destructive = true,
        )
    }

    if (state.showClearConfirm) {
        AppAlertDialog(
            title = "Clear approved entries?",
            message = androidx.compose.ui.res.pluralStringResource(
                com.example.cashbookbd.R.plurals.hrm_clear_approved_confirm,
                state.approvedIds.size,
                state.approvedIds.size,
            ),
            confirmText = "Clear",
            onConfirm = viewModel::bulkClear,
            onDismiss = viewModel::onClearDismiss,
            dismissText = "Cancel",
            destructive = true,
        )
    }

    AuthenticatedShell(
        title = if (entryOnly) "Attendance Entry" else "Attendance Register",
        currentRoute = Routes.HRM,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        // Register = many employees per day; Single = one employee, a month or a day (web 7bfb276f).
        var singleTab by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
        // The entry form is a popup: opened by the Attendance Entry button, or on the Register while a row is edited.
        var formOpen by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
        // One row's approval popup.
        // Columns the user hid (web Table's Columns menu), kept in the phone's preferences.
        val columnPrefs = androidx.compose.runtime.remember { context.getSharedPreferences("attendance_register", android.content.Context.MODE_PRIVATE) }
        var hiddenColumns by androidx.compose.runtime.remember {
            androidx.compose.runtime.mutableStateOf(columnPrefs.getStringSet("hidden_columns", emptySet()).orEmpty().toSet())
        }
        var columnsOpen by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
        if (columnsOpen) {
            ColumnsDialog(
                hidden = hiddenColumns,
                onToggle = { header ->
                    val next = if (header in hiddenColumns) hiddenColumns - header else hiddenColumns + header
                    // A table needs at least one column (web).
                    if (ATTENDANCE_COLUMNS.any { it !in next }) {
                        hiddenColumns = next
                        columnPrefs.edit().putStringSet("hidden_columns", next).apply()
                    }
                },
                onDismiss = { columnsOpen = false },
            )
        }
        // The web's Advanced drawer: Fill Range and Approve Range.
        var advancedOpen by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
        var approvalTarget by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<AttendanceEntry?>(null) }
        if (formOpen) {
            EntryFormSheet(onDismiss = { formOpen = false }) {
                Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
                    SectionTitle("Attendance Entry")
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
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                        Column(Modifier.weight(1f)) {
                            AppSelectDropdown(
                                label = "Shift (optional)",
                                options = state.shifts.map { SelectorOption(it.id, it.name) },
                                selected = state.selectedShift?.let { SelectorOption(it.id, it.name) },
                                onSelected = { option ->
                                    viewModel.onShiftSelected(HrmOption(option.id, option.label))
                                },
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            AppSelectDropdown(
                                label = "Attendance Type",
                                options = ATTENDANCE_TYPES,
                                selected = state.employmentType,
                                onSelected = viewModel::onTypeSelected,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                        HrmDateField(
                            label = "Date",
                            value = state.date,
                            context = context,
                            onSelected = viewModel::onDateSelected,
                            modifier = Modifier.weight(1f),
                        )
                        HrmTimeField(
                            label = "In Time",
                            value = state.inTime,
                            context = context,
                            onSelected = viewModel::onInTime,
                            modifier = Modifier.weight(1f),
                        )
                        HrmTimeField(
                            label = "Out Time",
                            value = state.outTime,
                            context = context,
                            onSelected = viewModel::onOutTime,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    // Status right after the clock fields — what came of the day —
                    // and OT last among the extras, since it is worked out rather
                    // than decided (the web's reordering, f4dbdd0: each row is one
                    // question — who and where, then when, then what came of it).
                    AppSelectDropdown(
                        label = "Status",
                        options = ATTENDANCE_STATUSES,
                        selected = state.status,
                        onSelected = viewModel::onStatusSelected,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                        Column(Modifier.weight(2f)) {
                            FieldFrame(label = "Remarks (optional)") {
                                FieldTextInput(
                                    value = state.remarks,
                                    onValueChange = viewModel::onRemarks,
                                    placeholder = "",
                                )
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            FieldFrame(label = "OT Hr.") {
                                FieldTextInput(
                                    value = state.otHours,
                                    onValueChange = viewModel::onOtHours,
                                    placeholder = "0.00",
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    // The web's four-button command row: Save Single, Bulk Entry,
                    // Reset, Load — two per row so the labels stay readable on a phone.
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                        PrimaryButton(
                            text = "Save Single",
                            onClick = viewModel::save,
                            enabled = state.canSave,
                            isLoading = state.isSaving,
                            icon = Icons.Filled.Check,
                            modifier = Modifier.weight(1f),
                        )
                        SecondaryButton(
                            text = "Bulk Entry",
                            onClick = viewModel::onBulkClick,
                            enabled = state.canBulk,
                            icon = Icons.Filled.Person,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                        SecondaryButton(
                            text = "Reset",
                            onClick = { viewModel.reset(); if (!entryOnly) formOpen = false },
                            enabled = !state.isSaving && !state.isBulkSaving,
                            icon = Icons.Filled.Refresh,
                            modifier = Modifier.weight(1f),
                        )
                        if (!entryOnly) SecondaryButton(
                            text = "Load",
                            onClick = viewModel::loadForEntryDate,
                            enabled = state.selectedBranch != null && !state.isEntriesLoading,
                            icon = Icons.Filled.Search,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (state.isBulkSaving) {
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppLoader(modifier = Modifier.height(18.dp), color = MaterialTheme.colorScheme.onBackground)
                            Spacer(Modifier.height(0.dp))
                            Text(
                                "  " + com.example.cashbookbd.core.NavigationLabels.of("Saving bulk attendance…"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.appColors.textOnScreenMuted,
                            )
                        }
                    }

                    state.saveMessage?.let {
                        Spacer(Modifier.height(10.dp))
                        Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                    }
                    state.saveError?.let {
                        Spacer(Modifier.height(10.dp))
                        Text(it, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodySmall)
                    }

                }
            }
        }
        if (advancedOpen) {
            EntryFormSheet(onDismiss = { advancedOpen = false }) {
                Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
                    // The web's Advanced > Fill Date Range (AttendanceEntries.tsx:1282-1335):
                    // the Date above is the first day; type, shift, times and
                    // status come from the entry fields above.
                    Spacer(Modifier.height(16.dp))
                    SectionTitle("Fill Date Range")
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.field),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        HrmDateField(
                            label = "Fill From",
                            value = state.date,
                            context = context,
                            onSelected = viewModel::onDateSelected,
                            modifier = Modifier.weight(1f),
                        )
                        HrmDateField(
                            label = "Fill To",
                            value = state.fillTo,
                            context = context,
                            onSelected = viewModel::onFillTo,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    PrimaryButton(
                        text = "Fill Range",
                        onClick = viewModel::onFillClick,
                        enabled = state.canBulk && !state.isFilling,
                        isLoading = state.isFilling,
                        icon = Icons.Filled.Check,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Every day from the first to the last, at most 31 days and never past today. " +
                            "Holidays are written as holidays, and a day that already has an entry keeps it. " +
                            "Employee type, shift, times and status come from the Attendance Entry form.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.appColors.textOnScreenMuted,
                    )
                    // Approve Range beside Fill Range, on the same Fill From/To days (web Advanced drawer).
                    if (state.canApprove) {
                        Spacer(Modifier.height(10.dp))
                        PrimaryButton(
                            text = "Approve Range",
                            onClick = viewModel::onRangeApproveClick,
                            enabled = !state.isRangeApproving && state.fillTo.toApi() >= state.date.toApi(),
                            isLoading = state.isRangeApproving,
                            icon = Icons.Filled.Check,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
        approvalTarget?.let { target ->
            // The list reloads after a decision: follow the row to its new state.
            val row = state.entries.firstOrNull { it.id.isNotBlank() && it.id == target.id } ?: target
            ApprovalDialog(
                entry = row,
                canApprove = state.canApprove,
                busy = state.actingId != null,
                onDecide = { status, remarks -> viewModel.setApproval(row.id, status, remarks); approvalTarget = null },
                onEdit = { approvalTarget = null; viewModel.startEdit(row); formOpen = true },
                onDismiss = { approvalTarget = null },
            )
        }
        Column(modifier = Modifier.fillMaxSize()) {
        if (!entryOnly) androidx.compose.material3.TabRow(selectedTabIndex = if (singleTab) 1 else 0) {
            AppTab(
                selected = !singleTab,
                onClick = { singleTab = false },
                text = { Text(androidx.compose.ui.res.stringResource(com.example.cashbookbd.R.string.hrm_single_tab_register)) },
            )
            AppTab(
                selected = singleTab,
                onClick = { singleTab = true },
                text = { Text(androidx.compose.ui.res.stringResource(com.example.cashbookbd.R.string.hrm_single_tab_single)) },
            )
        }
        if (singleTab) {
            SingleEmployeeAttendanceTab(
                searchEmployees = viewModel::searchEmployees,
                statuses = ATTENDANCE_STATUSES,
                onLogout = onLogout,
            )
        } else
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
            ) {
                item {
                  if (entryOnly) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                        SecondaryButton(
                            text = "Advanced",
                            onClick = { advancedOpen = true },
                            icon = Icons.Filled.Check,
                            modifier = Modifier.weight(1f),
                        )
                        PrimaryButton(
                            text = "Attendance Entry",
                            onClick = { formOpen = true },
                            icon = Icons.Rounded.Edit,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                  }
                  if (!entryOnly) {
                    // The web's Filter & Approval panel: a badged header, then the
                    // list's own branch + date range, then the three bulk actions.
                    FilterApprovalHeader()
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.field),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        HrmDateField(
                            label = "From",
                            value = state.listFrom,
                            context = context,
                            onSelected = viewModel::onListFrom,
                            modifier = Modifier.weight(1f),
                        )
                        HrmDateField(
                            label = "To",
                            value = state.listTo,
                            context = context,
                            onSelected = viewModel::onListTo,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.field),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        HrmBranchDropdown(
                            branches = state.branches,
                            selected = state.listBranch,
                            isLoading = state.isBranchesLoading,
                            onSelected = viewModel::onListBranchSelected,
                            modifier = Modifier.weight(1f),
                        )
                        SecondaryButton(
                            text = "Load",
                            onClick = viewModel::loadEntries,
                            enabled = !state.isEntriesLoading,
                            icon = Icons.Filled.Search,
                        )
                    }
                    if (state.listDepartments.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        com.example.cashbookbd.ui.components.AppSelectDropdown(
                            label = "Department",
                            options = state.listDepartments,
                            selected = state.listDepartment,
                            onSelected = viewModel::onListDepartmentSelected,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                        if (state.canApprove) {
                            PrimaryButton(
                                text = "Bulk Approve",
                                onClick = viewModel::bulkApprove,
                                enabled = state.approvableCount > 0 && !state.isBulkApproving,
                                isLoading = state.isBulkApproving,
                                icon = Icons.Filled.Check,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        SecondaryButton(
                            text = "Bulk Clear",
                            onClick = viewModel::onClearClick,
                            enabled = state.approvedIds.isNotEmpty() && !state.isBulkClearing,
                            icon = Icons.Filled.Delete,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton(
                            text = "Advanced",
                            onClick = { advancedOpen = true },
                            icon = Icons.Filled.Check,
                            modifier = Modifier.weight(1f),
                        )
                        // Web 53a4fd00: only the days with an In and no Out; pressed again, every day.
                        if (state.listMissingOut) {
                            PrimaryButton(text = "No Out only", onClick = viewModel::toggleMissingOut, modifier = Modifier.weight(1f))
                        } else {
                            SecondaryButton(text = "No Out only", onClick = viewModel::toggleMissingOut, modifier = Modifier.weight(1f))
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    AttendanceListHeader(count = state.entries.size)
                    Spacer(Modifier.height(8.dp))
                  }
                }

                when {
                    // First load only: a reload keeps the last table up under the overlay.
                    state.isEntriesLoading && state.entries.isEmpty() -> item {
                        LoadingState()
                    }
                    state.entriesError != null -> item {
                        Text(
                            text = state.entriesError.orEmpty(),
                            color = MaterialTheme.colorScheme.onBackground,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    state.entries.isEmpty() -> item {
                        Text(
                            text = "No attendance entries in this range.",
                            color = MaterialTheme.appColors.textOnScreenMuted,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    // The whole table is one item: header and rows share a single
                    // horizontal scroll so their columns stay aligned, and the outer
                    // LazyColumn keeps handling the vertical scroll.
                    else -> item {
                        // The web table's Columns switch: hide what you do not need; remembered on this phone.
                        androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                            androidx.compose.material3.TextButton(onClick = { columnsOpen = true }) { Text("Columns") }
                        }
                        AttendanceTable(
                            hidden = hiddenColumns,
                            entries = state.entries,
                            onEdit = { viewModel.startEdit(it); formOpen = true },
                            onApprovalTap = { approvalTarget = it },
                            canApprove = state.canApprove,
                            actingId = state.actingId,
                            onApproval = viewModel::setApproval,
                            onDelete = viewModel::onDeleteClick,
                        )
                    }
                }
            }
            // Over the list, not in it: the entries stay put while it reloads.
            LoadingOverlay(state.isEntriesLoading && state.entries.isNotEmpty())
        }
        }
    }
}

/** A small label over its value — the compact report-row cell used across HRM. */
@Composable
internal fun LabelValue(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = value, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = AppFontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(bottom = 10.dp),
    )
}

/** The web panel's badged header: a tinted search icon over title + subtitle. */
@Composable
private fun FilterApprovalHeader() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.field),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(
                    MaterialTheme.appColors.primaryTint,
                    CardShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
        Column {
            Text(
                text = "Filter & Approval",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = AppFontWeight.SemiBold,
            )
            Text(
                text = "Load entries and approve in bulk",
                style = MaterialTheme.typography.bodySmall,
                // onSurfaceVariant reads as a low-contrast maroon on this screen's
                // teal background (the header isn't inside a surface/card); the
                // dimmed onBackground the rest of the screen uses stays legible.
                color = MaterialTheme.appColors.textOnScreenMuted,
            )
        }
    }
}

/** The list header: a badged people icon, the title, and an "N entries" pill. */
@Composable
private fun AttendanceListHeader(count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.field),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(MaterialTheme.appColors.primaryTint, CardShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = "Attendance List",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = AppFontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .background(MaterialTheme.appColors.primaryTint, PillShape)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                text = androidx.compose.ui.res.pluralStringResource(com.example.cashbookbd.R.plurals.hrm_entries_count, count, count),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = AppFontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/**
 * The web's Attendance List, on the shared report table so it reads like every
 * other table in the app: the same header, stripes, grid lines and sideways
 * scroll. Not lazy -- the page's own list keeps the vertical scroll.
 */
@Composable
private fun AttendanceTable(
    hidden: Set<String> = emptySet(),
    entries: List<AttendanceEntry>,
    onEdit: (AttendanceEntry) -> Unit,
    canApprove: Boolean,
    actingId: String?,
    onApproval: (entryId: String, status: String, remarks: String) -> Unit,
    onDelete: (AttendanceEntry) -> Unit,
    onApprovalTap: (AttendanceEntry) -> Unit = {},
) {
    val columns = listOf<ReportColumn<AttendanceEntry>>(
        ReportColumn("#", ReportColWidth.Fixed(36.dp), TextAlign.Center) { _, index -> cellText("${index + 1}", align = TextAlign.Center) },
        // dd/MM/yy -- the row carries the yyyy-MM-dd wire date.
        ReportColumn("Date", ReportColWidth.Fixed(76.dp)) { e, _ -> cellText(SimpleDate.fromApi(e.date)?.toShortDisplay() ?: e.date) },
        ReportColumn("Employee", ReportColWidth.Fixed(150.dp)) { e, _ ->
            cellText(e.employeeName + e.employeeSerial.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty())
        },
        ReportColumn("Type", ReportColWidth.Fixed(72.dp)) { e, _ -> cellText(e.employmentType.ifBlank { "-" }) },
        ReportColumn("Shift", ReportColWidth.Fixed(72.dp)) { e, _ -> cellText(e.shiftName.ifBlank { "-" }) },
        // Face / hand / face corrected by hand (web SourceIcon); a tap says which.
        ReportColumn("Source", ReportColWidth.Fixed(60.dp), TextAlign.Center) { e, _ ->
            ReportTableCell.Slot {
                val corrected = e.source.equals("biometric", ignoreCase = true) && e.correctedAt.isNotBlank()
                val L = com.example.cashbookbd.core.NavigationLabels::of
                val word = when {
                    e.source.equals("biometric", ignoreCase = true) -> L("Face device")
                    e.source.equals("manual", ignoreCase = true) -> L("Manual")
                    else -> e.source
                }
                val label = if (corrected) {
                    word + " · " + L("corrected by hand") + " — " + e.correctedBy.ifBlank { "-" } + ", " +
                        (SimpleDate.fromApi(e.correctedAt.take(10))?.toDisplay() ?: e.correctedAt.take(10)) + " " + e.correctedAt.drop(11).take(5) +
                        // What the terminal recorded, then the day now.
                        "\n" + L("Machine") + ": " + e.machineTimes.ifBlank { L("machine time not recorded") } +
                        "\n" + L("Now") + ": " + com.example.cashbookbd.ui.hrm.model.dayTimes(e.inTime, e.outTime)
                } else word
                androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    SourceIcon(e.source, label, corrected)
                }
            }
        },
        ReportColumn("In", ReportColWidth.Fixed(56.dp)) { e, _ -> cellText(clockOf(e.inTime)) },
        // Web 53a4fd00: an In, no Out and the shift long over reads "No Out"; a tap says why.
        ReportColumn("Out", ReportColWidth.Fixed(64.dp)) { e, _ ->
            if (e.missingOut) ReportTableCell.Slot { NoOutBadge() } else cellText(clockOf(e.outTime))
        },
        ReportColumn("OT Hr.", ReportColWidth.Fixed(60.dp), TextAlign.End) { e, _ ->
            cellText(if (e.overtimeMinutes > 0) String.format(java.util.Locale.US, "%.2f", e.overtimeMinutes / 60.0) else "-")
        },
        // Icons, as on the web (StateIcon, 64375b5e); a tap says the word.
        ReportColumn("Status", ReportColWidth.Fixed(64.dp), TextAlign.Center) { e, _ ->
            ReportTableCell.Slot {
                androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { StateIcon(e.status, stateWord(e.status)) }
            }
        },
        ReportColumn("Approval", ReportColWidth.Fixed(72.dp), TextAlign.Center) { e, _ ->
            ReportTableCell.Slot {
                // A tap opens the row's approval popup (not the word toast).
                androidx.compose.foundation.layout.Box(
                    Modifier.fillMaxWidth().then(if (e.isLeaveDay) Modifier else Modifier.clickable { onApprovalTap(e) }),
                    contentAlignment = Alignment.Center,
                ) { StateIcon(e.approvalStatus, stateWord(e.approvalStatus), tappable = e.isLeaveDay) }
            }
        },
        // The web's row actions (AttendanceEntries.tsx:1093-1150): a leave day
        // shows its remark; otherwise Edit, then -- with hrm.attendance.approve --
        // restore a rejected day, approve, reject or cancel an approval, and
        // delete once rejected.
        ReportColumn("Action", ReportColWidth.Fixed(176.dp), TextAlign.Center) { e, _ ->
            ReportTableCell.Slot {
                val approval = e.approvalStatus.lowercase()
                val busy = actingId == e.id
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (e.isLeaveDay) {
                        Text(
                            e.remarks.ifBlank { "Approved leave" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        return@Row
                    }
                    RowIconButton(Icons.Rounded.Edit, "Edit ${e.employeeName}") { onEdit(e) }
                    if (canApprove && e.id.isNotBlank() && e.status.equals("rejected", ignoreCase = true)) {
                        RowIconButton(Icons.Filled.Refresh, "Cancel rejected", enabled = actingId == null) {
                            onApproval(e.id, "approved", "Rejected attendance restored")
                        }
                    }
                    if (canApprove && e.id.isNotBlank() && approval != "approved" && !e.status.equals("rejected", ignoreCase = true)) {
                        RowIconButton(
                            Icons.Filled.Check, "Approve",
                            tone = MaterialTheme.appColors.success,
                            enabled = actingId == null, isLoading = busy,
                        ) { onApproval(e.id, "approved", "Approved from attendance list") }
                    }
                    if (canApprove && e.id.isNotBlank() && approval != "rejected") {
                        RowIconButton(
                            Icons.Filled.Close,
                            if (approval == "approved") "Cancel approval" else "Reject",
                            tone = MaterialTheme.colorScheme.error,
                            enabled = actingId == null,
                        ) {
                            onApproval(
                                e.id, "rejected",
                                if (approval == "approved") "Attendance approval cancelled" else "Attendance rejected from list",
                            )
                        }
                    }
                    if (e.id.isNotBlank() && approval == "rejected") {
                        RowIconButton(
                            Icons.Filled.Delete, "Delete attendance",
                            tone = MaterialTheme.colorScheme.error,
                            enabled = actingId == null, isLoading = busy,
                        ) { onDelete(e) }
                    }
                }
            }
        },
    )
    ReportTable(columns = columns.filter { it.header !in hidden }, data = entries, scrollable = false)
}

/** A status in a table cell; "-" where a roster row has none yet. */

/** The clock time of a punch: the API sends "2026-12-07 09:02:11", the cell wants "09:02". */
private fun clockOf(stamp: String): String =
    Regex("""(\d{1,2}:\d{2})""").find(stamp)?.groupValues?.get(1) ?: stamp.ifBlank { "-" }

/** The entry form as a popup sheet over the page. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun EntryFormSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) { content() }
    }
}

/** One row's approval: what the day is, then Approve / Reject / Cancel approval. */
@Composable
private fun ApprovalDialog(
    entry: AttendanceEntry,
    canApprove: Boolean,
    busy: Boolean,
    onDecide: (status: String, remarks: String) -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val approval = entry.approvalStatus.lowercase()
    val L = com.example.cashbookbd.core.NavigationLabels::of
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(L("Approval")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "Employee" to entry.employeeName,
                    "Date" to (SimpleDate.fromApi(entry.date)?.toDisplay() ?: entry.date),
                    "In Time" to clockOf(entry.inTime),
                    "Out Time" to clockOf(entry.outTime),
                    "Status" to L(stateWord(entry.status)),
                    "Approval" to L(stateWord(entry.approvalStatus)),
                ).forEach { (label, value) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(L(label), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textOnScreenMuted)
                        Text(value.ifBlank { "-" }, style = MaterialTheme.typography.bodyMedium, fontWeight = AppFontWeight.SemiBold)
                    }
                }
                when {
                    entry.id.isBlank() -> Text(L("Not saved yet: save the entry first, then approve it."), style = MaterialTheme.typography.bodySmall)
                    !canApprove -> Text(L("You do not have permission to approve attendance."), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            when {
                entry.id.isBlank() -> androidx.compose.material3.TextButton(onClick = onEdit) { Text(L("Edit")) }
                canApprove && approval != "approved" -> androidx.compose.material3.Button(
                    onClick = { onDecide("approved", "Approved from attendance list") }, enabled = !busy,
                ) { Text(L("Approve")) }
                else -> {}
            }
        },
        dismissButton = {
            Row {
                if (canApprove && entry.id.isNotBlank() && approval != "rejected") {
                    androidx.compose.material3.TextButton(
                        onClick = {
                            onDecide("rejected", if (approval == "approved") "Attendance approval cancelled" else "Attendance rejected from list")
                        },
                        enabled = !busy,
                    ) { Text(L(if (approval == "approved") "Cancel approval" else "Reject"), color = MaterialTheme.colorScheme.error) }
                }
                androidx.compose.material3.TextButton(onClick = onDismiss) { Text(L("Close")) }
            }
        },
    )
}

/** The register's columns the user can hide ("#" always stays). */
private val ATTENDANCE_COLUMNS = listOf("Date", "Employee", "Type", "Shift", "Source", "In", "Out", "OT Hr.", "Status", "Approval", "Action")

/** The web Table's Columns menu: a switch per column, on = shown. */
@Composable
private fun ColumnsDialog(hidden: Set<String>, onToggle: (String) -> Unit, onDismiss: () -> Unit) {
    val L = com.example.cashbookbd.core.NavigationLabels::of
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(L("Columns")) },
        text = {
            Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                ATTENDANCE_COLUMNS.forEach { header ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onToggle(header) }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(L(header), modifier = Modifier.weight(1f))
                        androidx.compose.material3.Switch(checked = header !in hidden, onCheckedChange = { onToggle(header) })
                    }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(L("Close")) } },
    )
}

/** The register's amber "No Out" chip (web AttendanceEntries.tsx Out column); a tap gives the hint. */
@Composable
private fun NoOutBadge() {
    val context = LocalContext.current
    val L = com.example.cashbookbd.core.NavigationLabels::of
    val hint = L("Came in, no way out was punched, and the shift ended over two hours ago. The day reads Present without the Out; correct the Out time, or approve or reject the day.")
    Text(
        text = L("No Out"),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.appColors.warning,
        maxLines = 1,
        modifier = Modifier
            .background(MaterialTheme.appColors.warningTint, androidx.compose.foundation.shape.RoundedCornerShape(50))
            .clickable { android.widget.Toast.makeText(context, hint, android.widget.Toast.LENGTH_LONG).show() }
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}
