package com.example.cashbookbd.ui.hrm

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cashbookbd.R
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.HrmRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.AppAlertDialog
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SearchableSelectDropdown
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.hrm.model.AttendanceSaveResult
import com.example.cashbookbd.ui.reports.model.MonthYear
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

/*
 * Attendance Register -> Single Employee (web 7bfb276f, SingleEmployeeAttendance):
 * one employee at a time, a whole month or one day. Reads the days from
 * `entries/employee-days` and saves each changed day through the register's own
 * store endpoint, so joining date, the approved-day confirm, the salary-sheet
 * lock and overtime all stay the server's rules.
 */

private val NO_TIME_STATUSES = setOf("absent", "leave", "holiday", "weekly_holiday")

/** One day as the server sent it, plus what the clerk has typed. */
data class SingleDay(
    val date: String,
    val dayType: String,
    val holidayName: String,
    val leave: String,
    val beforeJoining: Boolean,
    val future: Boolean,
    val locked: Boolean,
    val shiftStart: String,
    val shiftEnd: String,
    /** The saved entry; null when nothing is entered yet. */
    val entryStatus: String?,
    val entryIn: String,
    val entryOut: String,
    val entryRemarks: String,
    val approval: String,
    val status: String,
    val inTime: String,
    val outTime: String,
    val remarks: String,
    val confirmApproved: Boolean = false,
    val error: String = "",
) {
    val hasEntry: Boolean get() = entryStatus != null
    val isApproved: Boolean get() = approval == "approved"
    val blocked: Boolean get() = beforeJoining || future || locked || leave.isNotBlank()
    val editable: Boolean get() = !blocked && (!isApproved || confirmApproved)
    val changed: Boolean
        get() = status != entryStatus.orEmpty() || inTime != entryIn || outTime != entryOut || remarks != entryRemarks
    val toSave: Boolean get() = editable && status.isNotBlank() && changed
}

data class SingleEmployeeUiState(
    val employee: SelectorOption? = null,
    val wholeMonth: Boolean = true,
    val month: MonthYear = MonthYear.current(),
    val day: SimpleDate = today(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val loaded: Boolean = false,
    val employeeName: String = "",
    val joiningDate: String = "",
    val branchId: Long? = null,
    val lockMessage: String = "",
    val days: List<SingleDay> = emptyList(),
    val approvedAsk: SingleDay? = null,
    /** A one-off message for the screen: (string or plural id, count). */
    val notice: Pair<Int, Int>? = null,
    val error: String? = null,
    val sessionExpired: Boolean = false,
) {
    val saveCount: Int get() = days.count { it.toSave }
}

private fun today(): SimpleDate {
    val c = Calendar.getInstance()
    return SimpleDate(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
}

class SingleEmployeeAttendanceViewModel(private val repository: HrmRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(SingleEmployeeUiState())
    val uiState: StateFlow<SingleEmployeeUiState> = _uiState.asStateFlow()

    fun onEmployee(option: SelectorOption) =
        _uiState.update { it.copy(employee = option, loaded = false, days = emptyList()) }

    fun onWholeMonth(value: Boolean) = _uiState.update { it.copy(wholeMonth = value, loaded = false, days = emptyList()) }
    fun onMonth(value: MonthYear) = _uiState.update { it.copy(month = value) }
    fun onDay(value: SimpleDate) = _uiState.update { it.copy(day = value) }
    fun onNoticeShown() = _uiState.update { it.copy(notice = null, error = null) }
    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    fun load() {
        val state = _uiState.value
        val employeeId = state.employee?.id?.toLongOrNull()
        if (employeeId == null) {
            _uiState.update { it.copy(notice = R.string.hrm_single_pick_employee to 0) }
            return
        }
        val (from, to) = if (state.wholeMonth) {
            val m = state.month
            val last = Calendar.getInstance().apply { set(m.year, m.month - 1, 1) }.getActualMaximum(Calendar.DAY_OF_MONTH)
            String.format(Locale.US, "%04d-%02d-01", m.year, m.month) to String.format(Locale.US, "%04d-%02d-%02d", m.year, m.month, last)
        } else {
            state.day.toApi() to state.day.toApi()
        }
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            when (val result = repository.employeeAttendanceDays(employeeId, from, to)) {
                is Resource.Success -> _uiState.update { applyPayload(it, result.data) }
                is Resource.Error -> _uiState.update {
                    it.copy(isLoading = false, error = result.message, sessionExpired = result.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    private fun applyPayload(state: SingleEmployeeUiState, data: JsonObject): SingleEmployeeUiState {
        val employee = data.obj("employee")
        val days = data.get("days")?.takeIf { it.isJsonArray }?.asJsonArray.orEmptyObjects().map { d ->
            val entry = d.obj("entry")
            val dayType = d.str("day_type")
            val entryStatus = entry?.str("status")
            SingleDay(
                date = d.str("date"),
                dayType = dayType,
                holidayName = d.str("holiday_name"),
                leave = d.str("leave"),
                beforeJoining = d.bool("before_joining"),
                future = d.bool("future"),
                locked = d.bool("locked"),
                shiftStart = d.str("shift_start_time"),
                shiftEnd = d.str("shift_end_time"),
                entryStatus = entryStatus,
                entryIn = entry?.str("in_time").orEmpty(),
                entryOut = entry?.str("out_time").orEmpty(),
                entryRemarks = entry?.str("remarks").orEmpty(),
                approval = entry?.str("approval_status").orEmpty(),
                // A holiday comes marked as one (web startValues).
                status = entryStatus ?: if (dayType == "holiday" || dayType == "weekly_holiday") dayType else "",
                inTime = entry?.str("in_time").orEmpty(),
                outTime = entry?.str("out_time").orEmpty(),
                remarks = entry?.str("remarks").orEmpty(),
            )
        }
        return state.copy(
            isLoading = false,
            loaded = true,
            employeeName = employee?.str("name").orEmpty(),
            joiningDate = employee?.str("joining_date").orEmpty(),
            branchId = employee?.str("branch_id")?.toLongOrNull(),
            lockMessage = data.str("lock_message"),
            days = days,
        )
    }

    fun setDay(date: String, change: (SingleDay) -> SingleDay) = _uiState.update { s ->
        s.copy(days = s.days.map { if (it.date == date) change(it).copy(error = "") else it })
    }

    /** Fills only working days with no saved entry; an entered day is changed by hand. */
    fun markBlank(present: Boolean) = _uiState.update { s ->
        val target = { d: SingleDay -> d.editable && !d.hasEntry && d.dayType == "working" }
        s.copy(
            days = s.days.map { d ->
                when {
                    !target(d) -> d
                    present -> d.copy(status = "present", inTime = d.shiftStart, outTime = d.shiftEnd, error = "")
                    else -> d.copy(status = "absent", inTime = "", outTime = "", error = "")
                }
            },
            notice = R.plurals.hrm_single_marked to s.days.count(target),
        )
    }

    fun askApproved(day: SingleDay?) = _uiState.update { it.copy(approvedAsk = day) }

    fun confirmApproved() {
        val day = _uiState.value.approvedAsk ?: return
        setDay(day.date) { it.copy(confirmApproved = true) }
        askApproved(null)
    }

    /** [saveFailed] is the screen's own "Save failed", for a refusal that carries no words. */
    fun save(saveFailed: String) {
        val state = _uiState.value
        val employeeId = state.employee?.id?.toLongOrNull() ?: return
        val pending = state.days.filter { it.toSave }
        if (pending.isEmpty()) {
            _uiState.update { it.copy(notice = R.string.hrm_single_nothing_to_save to 0) }
            return
        }
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val errors = mutableMapOf<String, String>()
            var saved = 0
            // ponytail: one day at a time (at most 31); the web sends ten at once.
            for (d in pending) {
                val noTime = d.status in NO_TIME_STATUSES
                val result = repository.saveAttendance(
                    branchId = state.branchId ?: 0L,
                    employeeId = employeeId,
                    shiftId = null,
                    date = d.date,
                    inTime = if (noTime) null else d.inTime.ifBlank { null },
                    outTime = if (noTime) null else d.outTime.ifBlank { null },
                    status = d.status,
                    remarks = d.remarks.ifBlank { null },
                    employmentType = null,
                    overtimeMinutes = null,
                    replaceExisting = d.hasEntry,
                    confirmApproved = d.confirmApproved,
                )
                when (result) {
                    is Resource.Success -> when (val r = result.data) {
                        is AttendanceSaveResult.Saved -> saved++
                        is AttendanceSaveResult.ApprovedEntry -> errors[d.date] = r.message
                        is AttendanceSaveResult.Exists -> errors[d.date] = saveFailed
                    }
                    is Resource.Error -> {
                        if (result.isUnauthorized) {
                            _uiState.update { it.copy(isSaving = false, sessionExpired = true) }
                            return@launch
                        }
                        errors[d.date] = result.message.ifBlank { saveFailed }
                    }
                    Resource.Loading -> Unit
                }
            }
            _uiState.update {
                it.copy(
                    isSaving = false,
                    notice = if (errors.isNotEmpty()) R.plurals.hrm_single_some_failed to errors.size
                    else R.plurals.hrm_single_saved to saved,
                )
            }
            // Read the days back, then pin each failure's reason on its day.
            load()
            if (errors.isNotEmpty()) {
                uiState.collectUntilLoaded()
                _uiState.update { s -> s.copy(days = s.days.map { d -> errors[d.date]?.let { d.copy(error = it) } ?: d }) }
            }
        }
    }

    private suspend fun StateFlow<SingleEmployeeUiState>.collectUntilLoaded() {
        first { !it.isLoading }
    }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer {
                SingleEmployeeAttendanceViewModel(ServiceLocator.provideHrmRepository(context.applicationContext))
            }
        }
    }
}

private fun JsonObject.str(key: String): String =
    get(key)?.takeUnless { it.isJsonNull }?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()

private fun JsonObject.bool(key: String): Boolean {
    val v = get(key)?.takeUnless { it.isJsonNull }?.takeIf { it.isJsonPrimitive }?.asJsonPrimitive ?: return false
    return if (v.isBoolean) v.asBoolean else v.asString.let { it == "1" || it.equals("true", true) }
}

private fun JsonObject.obj(key: String): JsonObject? = get(key)?.takeIf { it.isJsonObject }?.asJsonObject

private fun com.google.gson.JsonArray?.orEmptyObjects(): List<JsonObject> =
    this?.mapNotNull { it.takeIf { e -> e.isJsonObject }?.asJsonObject }.orEmpty()

/** The Single Employee tab's body. [searchEmployees] is the register's own typeahead. */
@Composable
internal fun SingleEmployeeAttendanceTab(
    searchEmployees: suspend (String) -> Resource<List<SelectorOption>>,
    statuses: List<SelectorOption>,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SingleEmployeeAttendanceViewModel = viewModel(
        factory = SingleEmployeeAttendanceViewModel.provideFactory(LocalContext.current),
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }
    val notice = state.notice?.let { (id, count) ->
        if (id == R.plurals.hrm_single_marked || id == R.plurals.hrm_single_saved || id == R.plurals.hrm_single_some_failed) {
            pluralStringResource(id, count, count)
        } else {
            stringResource(id)
        }
    } ?: state.error
    LaunchedEffect(notice) {
        notice ?: return@LaunchedEffect
        Toast.makeText(context, com.example.cashbookbd.core.NavigationLabels.of("${notice}"), Toast.LENGTH_LONG).show()
        viewModel.onNoticeShown()
    }

    state.approvedAsk?.let { day ->
        AppAlertDialog(
            title = stringResource(R.string.hrm_att_approved_edit_title),
            message = stringResource(
                R.string.hrm_att_approved_edit_message,
                state.employeeName,
                SimpleDate.fromApi(day.date)?.toDisplay() ?: day.date,
            ),
            confirmText = stringResource(R.string.hrm_att_approved_edit_yes),
            onConfirm = viewModel::confirmApproved,
            onDismiss = { viewModel.askApproved(null) },
            dismissText = stringResource(R.string.common_cancel),
        )
    }

    val saveFailedText = stringResource(R.string.hrm_single_save_failed)
    val statusOptions = listOf(SelectorOption("", stringResource(R.string.hrm_single_not_entered))) + statuses
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SearchableSelectDropdown(
                    selected = state.employee,
                    onSelected = viewModel::onEmployee,
                    search = searchEmployees,
                    label = stringResource(R.string.hrm_single_employee),
                )
                AppSelectDropdown(
                    label = stringResource(R.string.hrm_single_entry_for),
                    options = listOf(
                        SelectorOption("month", stringResource(R.string.hrm_single_whole_month)),
                        SelectorOption("day", stringResource(R.string.hrm_single_one_day)),
                    ),
                    selected = if (state.wholeMonth) {
                        SelectorOption("month", stringResource(R.string.hrm_single_whole_month))
                    } else {
                        SelectorOption("day", stringResource(R.string.hrm_single_one_day))
                    },
                    onSelected = { viewModel.onWholeMonth(it.id == "month") },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                    if (state.wholeMonth) {
                        HrmMonthField(
                            label = stringResource(R.string.hrm_single_month),
                            value = state.month,
                            onSelected = viewModel::onMonth,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        HrmDateField(
                            label = stringResource(R.string.hrm_single_date),
                            value = state.day,
                            context = context,
                            onSelected = viewModel::onDay,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    PrimaryButton(
                        text = stringResource(R.string.hrm_single_load),
                        onClick = viewModel::load,
                        isLoading = state.isLoading,
                    )
                }
            }
        }
        if (state.loaded) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(state.employeeName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.appColors.textOnScreen)
                    if (state.joiningDate.isNotBlank()) {
                        Text(
                            stringResource(R.string.hrm_single_joined, SimpleDate.fromApi(state.joiningDate)?.toDisplay() ?: state.joiningDate),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.appColors.textOnScreenMuted,
                        )
                    }
                    SecondaryButton(
                        text = stringResource(R.string.hrm_single_mark_present),
                        onClick = { viewModel.markBlank(true) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    SecondaryButton(
                        text = stringResource(R.string.hrm_single_mark_absent),
                        onClick = { viewModel.markBlank(false) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton(
                            text = stringResource(R.string.hrm_single_reset),
                            onClick = viewModel::load,
                            modifier = Modifier.weight(1f),
                        )
                        PrimaryButton(
                            text = stringResource(R.string.hrm_single_save, state.saveCount),
                            onClick = { viewModel.save(saveFailedText) },
                            enabled = !state.isSaving && state.saveCount > 0,
                            isLoading = state.isSaving,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (state.lockMessage.isNotBlank()) {
                        Text(
                            stringResource(R.string.hrm_single_locked_banner) + " " + state.lockMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.appColors.warning,
                        )
                    }
                }
            }
            items(state.days, key = { it.date }) { day ->
                DayCard(day, statusOptions, context, viewModel)
            }
            item {
                Text(
                    stringResource(R.string.hrm_single_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.appColors.textOnScreenMuted,
                )
            }
        }
    }
}

@Composable
private fun DayCard(day: SingleDay, statuses: List<SelectorOption>, context: Context, viewModel: SingleEmployeeAttendanceViewModel) {
    val muted = MaterialTheme.appColors.textMuted
    val dayTypeText = if (day.dayType == "working") stringResource(R.string.hrm_single_working_day)
    else statuses.firstOrNull { it.id == day.dayType }?.label ?: day.dayType
    val reason = when {
        day.beforeJoining -> stringResource(R.string.hrm_single_before_joining)
        day.future -> stringResource(R.string.hrm_single_future)
        day.locked -> stringResource(R.string.hrm_single_locked)
        day.leave.isNotBlank() -> stringResource(R.string.hrm_single_on_leave, day.leave)
        day.isApproved -> stringResource(if (day.confirmApproved) R.string.hrm_single_approved_editing else R.string.hrm_single_approved)
        day.hasEntry -> if (day.approval == "rejected") "Rejected" else "Pending"
        else -> day.holidayName
    }
    val weekday = SimpleDate.fromApi(day.date)?.let { d ->
        Calendar.getInstance().apply { set(d.year, d.month - 1, d.day) }
            .getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, Locale.getDefault()).orEmpty()
    }.orEmpty()
    Card(Modifier.fillMaxWidth().alpha(if (day.editable) 1f else 0.7f)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "${SimpleDate.fromApi(day.date)?.toDisplay() ?: day.date}  $weekday",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(dayTypeText, style = MaterialTheme.typography.labelSmall, color = muted)
                }
                if (day.isApproved && !day.confirmApproved && !day.blocked) {
                    IconButton(onClick = { viewModel.askApproved(day) }) {
                        Icon(Icons.Filled.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            val note = day.error.ifBlank { reason } +
                if (day.error.isBlank() && day.toSave) " " + stringResource(R.string.hrm_single_unsaved) else ""
            if (note.isNotBlank()) {
                Text(
                    note,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (day.error.isNotBlank()) MaterialTheme.colorScheme.error else muted,
                )
            }
            AppSelectDropdown(
                label = stringResource(R.string.hrm_single_status),
                options = statuses,
                selected = statuses.firstOrNull { it.id == day.status },
                onSelected = { opt -> viewModel.setDay(day.date) { it.copy(status = opt.id) } },
                enabled = day.editable,
            )
            if (day.editable && day.status !in NO_TIME_STATUSES) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HrmTimeField(
                        label = stringResource(R.string.hrm_single_in_time),
                        value = day.inTime,
                        context = context,
                        onSelected = { t -> viewModel.setDay(day.date) { it.copy(inTime = t) } },
                        modifier = Modifier.weight(1f),
                    )
                    HrmTimeField(
                        label = stringResource(R.string.hrm_single_out_time),
                        value = day.outTime,
                        context = context,
                        onSelected = { t -> viewModel.setDay(day.date) { it.copy(outTime = t) } },
                        modifier = Modifier.weight(1f),
                    )
                }
            } else if (day.inTime.isNotBlank() || day.outTime.isNotBlank()) {
                Text(
                    "${stringResource(R.string.hrm_single_in_time)} ${day.inTime.ifBlank { "--:--" }} · " +
                        "${stringResource(R.string.hrm_single_out_time)} ${day.outTime.ifBlank { "--:--" }}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (day.editable) {
                AppTextField(
                    value = day.remarks,
                    onValueChange = { v -> viewModel.setDay(day.date) { it.copy(remarks = v) } },
                    label = "",
                    caption = stringResource(R.string.hrm_single_remarks),
                    modifier = Modifier.fillMaxWidth(),
                )
            } else if (day.remarks.isNotBlank()) {
                Text(day.remarks, style = MaterialTheme.typography.bodySmall, color = muted)
            }
            Spacer(Modifier.height(0.dp))
        }
    }
}
