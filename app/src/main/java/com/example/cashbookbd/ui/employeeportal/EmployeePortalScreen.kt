package com.example.cashbookbd.ui.employeeportal

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cashbookbd.R
import com.example.cashbookbd.core.DateFormat
import com.example.cashbookbd.data.repository.EmployeeAttendance
import com.example.cashbookbd.data.repository.EmployeeDay
import com.example.cashbookbd.data.repository.EmployeeLeave
import com.example.cashbookbd.data.repository.EmployeeLeaveApplication
import com.example.cashbookbd.data.repository.EmployeeMe
import com.example.cashbookbd.data.repository.EmployeePayslip
import com.example.cashbookbd.data.repository.EmployeePortalRepository
import com.example.cashbookbd.data.repository.PortalResult
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.AppDateField
import com.example.cashbookbd.ui.components.AppDialogFrame
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.ErrorState
import com.example.cashbookbd.ui.components.FigureCard
import com.example.cashbookbd.ui.components.FigureRow
import com.example.cashbookbd.ui.components.FormMessage
import com.example.cashbookbd.ui.components.LightStatusBarIcons
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.StatusChip
import com.example.cashbookbd.ui.components.StatusTone
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.customerportal.CustomerPasswordScreen
import com.example.cashbookbd.ui.customerportal.EntryCard
import com.example.cashbookbd.ui.customerportal.NothingHere
import com.example.cashbookbd.ui.customerportal.PortalMessage
import com.example.cashbookbd.ui.customerportal.figure
import com.example.cashbookbd.ui.customerportal.money
import com.example.cashbookbd.ui.customerportal.problem
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.appColors
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

data class EmployeePortalUiState(
    val isLoading: Boolean = true,
    val problem: PortalMessage? = null,
    val signedOut: Boolean = false,
    val me: EmployeeMe? = null,
    /** yyyy-MM */
    val month: String = SimpleDate.today().let { String.format(Locale.US, "%04d-%02d", it.year, it.month) },
    val attendance: EmployeeAttendance? = null,
    val payslips: List<EmployeePayslip>? = null,
    val leave: EmployeeLeave? = null,
    val isSavingPassword: Boolean = false,
    val passwordProblem: PortalMessage? = null,
    val passwordSaved: Boolean = false,
    val isApplying: Boolean = false,
    val applyProblem: PortalMessage? = null,
    val applied: Boolean = false,
)

class EmployeePortalViewModel(private val repository: EmployeePortalRepository) : ViewModel() {

    private val _state = MutableStateFlow(EmployeePortalUiState())
    val state: StateFlow<EmployeePortalUiState> = _state.asStateFlow()

    init { refresh() }

    fun refresh() {
        _state.update { it.copy(isLoading = true, problem = null) }
        viewModelScope.launch {
            val me = async { repository.me() }
            val att = async { repository.attendance(_state.value.month) }
            val pay = async { repository.payslips() }
            val leave = async { repository.leave() }
            val results = listOf(me.await(), att.await(), pay.await(), leave.await())
            if (results.any { expired(it) }) return@launch
            _state.update {
                it.copy(
                    isLoading = false,
                    me = me.await().ok() ?: it.me,
                    attendance = att.await().ok() ?: it.attendance,
                    payslips = pay.await().ok() ?: it.payslips,
                    leave = leave.await().ok() ?: it.leave,
                    problem = results.firstNotNullOfOrNull { r -> r.problem() },
                )
            }
        }
    }

    /** [step] months on from the one shown; never past this month. */
    fun shiftMonth(step: Int) {
        val (y, m) = _state.value.month.split('-').map { it.toInt() }
        val total = y * 12 + (m - 1) + step
        val today = SimpleDate.today()
        if (total > today.year * 12 + today.month - 1) return
        val month = String.format(Locale.US, "%04d-%02d", total / 12, total % 12 + 1)
        _state.update { it.copy(month = month) }
        viewModelScope.launch {
            val r = repository.attendance(month)
            if (expired(r)) return@launch
            _state.update { if (it.month == month) it.copy(attendance = r.ok() ?: it.attendance, problem = r.problem()) else it }
        }
    }

    fun changePassword(current: String?, new: String, confirm: String) {
        if (_state.value.isSavingPassword) return
        _state.update { it.copy(isSavingPassword = true, passwordProblem = null) }
        viewModelScope.launch {
            val r = repository.changePassword(current, new, confirm)
            if (expired(r)) return@launch
            _state.update {
                it.copy(
                    isSavingPassword = false,
                    passwordProblem = r.problem(),
                    passwordSaved = r is PortalResult.Ok,
                    me = if (r is PortalResult.Ok) it.me?.copy(mustChange = false) else it.me,
                )
            }
        }
    }

    fun onPasswordFormClosed() = _state.update { it.copy(passwordSaved = false, passwordProblem = null) }

    fun applyLeave(typeId: Long, from: SimpleDate, to: SimpleDate, reason: String) {
        if (_state.value.isApplying) return
        _state.update { it.copy(isApplying = true, applyProblem = null) }
        viewModelScope.launch {
            val r = repository.applyLeave(typeId, from.toApi(), to.toApi(), reason)
            if (expired(r)) return@launch
            val leave = if (r is PortalResult.Ok) repository.leave().ok() else null
            _state.update {
                it.copy(isApplying = false, applyProblem = r.problem(), applied = r is PortalResult.Ok, leave = leave ?: it.leave)
            }
        }
    }

    fun onApplyClosed() = _state.update { it.copy(applied = false, applyProblem = null) }

    fun logout() {
        repository.logout()
        _state.update { it.copy(signedOut = true) }
    }

    private fun <T> PortalResult<T>.ok(): T? = (this as? PortalResult.Ok)?.data

    private fun expired(result: PortalResult<*>): Boolean {
        if (result !is PortalResult.Expired) return false
        repository.logout()
        _state.update { it.copy(signedOut = true) }
        return true
    }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer { EmployeePortalViewModel(ServiceLocator.provideEmployeePortalRepository(context.applicationContext)) }
        }
    }
}

private enum class EmpTab(@param:StringRes val label: Int, val icon: ImageVector) {
    ATTENDANCE(R.string.emp_tab_attendance, Icons.Filled.Today),
    PAYSLIPS(R.string.emp_tab_payslips, Icons.Filled.Payments),
    LEAVE(R.string.emp_tab_leave, Icons.Filled.EventAvailable),
}

/** The signed-in employee's own side: attendance, payslips and leave, nothing of the staff app. */
@Composable
fun EmployeePortalScreen(
    onSignedOut: () -> Unit,
    viewModel: EmployeePortalViewModel = viewModel(factory = EmployeePortalViewModel.provideFactory(LocalContext.current)),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(EmpTab.ATTENDANCE) }
    var changingPassword by rememberSaveable { mutableStateOf(false) }
    var applying by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.signedOut) { if (state.signedOut) onSignedOut() }
    val savedText = stringResource(R.string.portal_password_saved)
    LaunchedEffect(state.passwordSaved) {
        if (state.passwordSaved) {
            Toast.makeText(context, savedText, Toast.LENGTH_LONG).show()
            changingPassword = false
            viewModel.onPasswordFormClosed()
        }
    }
    val appliedText = stringResource(R.string.emp_leave_sent)
    LaunchedEffect(state.applied) {
        if (state.applied) {
            Toast.makeText(context, appliedText, Toast.LENGTH_LONG).show()
            applying = false
            viewModel.onApplyClosed()
        }
    }

    val forced = state.me?.mustChange == true
    if (forced || changingPassword) {
        CustomerPasswordScreen(
            forced = forced,
            isBusy = state.isSavingPassword,
            serverProblem = state.passwordProblem,
            onSave = viewModel::changePassword,
            forcedHint = R.string.emp_password_forced,
            onLeave = {
                if (forced) viewModel.logout() else {
                    changingPassword = false
                    viewModel.onPasswordFormClosed()
                }
            },
        )
        return
    }

    BackHandler(enabled = tab != EmpTab.ATTENDANCE) { tab = EmpTab.ATTENDANCE }
    LightStatusBarIcons()
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = { EmpMenuBar(tab) { tab = it } },
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner)) {
            EmpHeader(state.me, state.isLoading, viewModel::refresh, { changingPassword = true }, viewModel::logout)
            Box(Modifier.fillMaxSize()) {
                when {
                    state.me != null -> when (tab) {
                        EmpTab.ATTENDANCE -> AttendanceTab(state, viewModel::shiftMonth)
                        EmpTab.PAYSLIPS -> PayslipsTab(state.payslips.orEmpty())
                        EmpTab.LEAVE -> LeaveTab(state.leave) { applying = true }
                    }
                    state.isLoading -> LoadingState()
                    else -> ErrorState(state.problem?.asText().orEmpty(), onRetry = viewModel::refresh)
                }
            }
        }
    }

    if (applying) {
        LeaveApplyDialog(
            leave = state.leave,
            isBusy = state.isApplying,
            problem = state.applyProblem?.asText(),
            onApply = viewModel::applyLeave,
            onClose = { applying = false; viewModel.onApplyClosed() },
        )
    }
}

@Composable
private fun EmpHeader(me: EmployeeMe?, isBusy: Boolean, onRefresh: () -> Unit, onChangePassword: () -> Unit, onLogout: () -> Unit) {
    val colors = MaterialTheme.appColors
    val bangla = LocalContext.current.resources.configuration.locales.get(0).language == "bn"
    Row(
        Modifier.fillMaxWidth().background(colors.heroZone).statusBarsPadding().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            val card = me?.card
            Text(
                text = card?.let { if (bangla) it.nameLocal.ifBlank { it.name } else it.name }.orEmpty(),
                color = colors.onHeroZone,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = AppFontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (card != null) {
                Text(
                    listOf(card.designation, card.cardNo.takeIf { it.isNotBlank() }?.let { stringResource(R.string.emp_card_no, it) }, card.company)
                        .filter { !it.isNullOrBlank() }.joinToString(" · "),
                    color = colors.onHeroZoneMuted,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                )
            }
        }
        IconButton(onClick = onRefresh, enabled = !isBusy) { Icon(Icons.Filled.Refresh, stringResource(R.string.portal_refresh), tint = colors.onHeroZone) }
        IconButton(onClick = onChangePassword) { Icon(Icons.Filled.Lock, stringResource(R.string.portal_change_password), tint = colors.onHeroZone) }
        IconButton(onClick = onLogout) { Icon(Icons.AutoMirrored.Filled.Logout, stringResource(R.string.login_sign_out), tint = colors.onHeroZone) }
    }
}

@Composable
private fun EmpMenuBar(selected: EmpTab, onSelect: (EmpTab) -> Unit) {
    val colors = MaterialTheme.appColors
    NavigationBar(containerColor = colors.card, tonalElevation = 0.dp) {
        EmpTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                icon = { Icon(tab.icon, contentDescription = null) },
                label = { Text(stringResource(tab.label), style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = colors.onAction,
                    indicatorColor = colors.action,
                    selectedTextColor = colors.action,
                    unselectedIconColor = colors.textMuted,
                    unselectedTextColor = colors.textMuted,
                ),
            )
        }
    }
}

/* ---------- Attendance ---------- */

@Composable
private fun AttendanceTab(state: EmployeePortalUiState, onShift: (Int) -> Unit) {
    val colors = MaterialTheme.appColors
    val att = state.attendance
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(ScreenGutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onShift(-1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.emp_prev_month)) }
                Text(monthLabel(state.month), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = AppFontWeight.Bold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                IconButton(onClick = { onShift(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.emp_next_month)) }
            }
        }
        if (att != null) {
            item {
                FigureRow {
                    FigureCard(stringResource(R.string.emp_present), att.present.toString(), Modifier.weight(1f), tone = colors.success)
                    FigureCard(stringResource(R.string.emp_late), att.late.toString(), Modifier.weight(1f), tone = colors.warning)
                    FigureCard(stringResource(R.string.emp_absent), att.absent.toString(), Modifier.weight(1f), tone = colors.danger)
                    FigureCard(stringResource(R.string.emp_leave), att.leave.toString(), Modifier.weight(1f))
                }
            }
            if (att.days.isEmpty()) item { NothingHere(stringResource(R.string.emp_no_attendance)) }
            items(att.days.reversed()) { DayRow(it) }
        }
    }
}

@Composable
private fun DayRow(day: EmployeeDay) {
    val (label, tone) = dayStatus(day)
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(DateFormat.branch(day.date), fontWeight = AppFontWeight.SemiBold)
                val times = listOf(clock(day.inTime), clock(day.outTime)).filter { it.isNotBlank() }.joinToString(" – ")
                if (times.isNotBlank()) Text(times, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textMuted)
                if (day.late && day.lateMinutes > 0) {
                    Text(stringResource(R.string.emp_late_minutes, day.lateMinutes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.warning)
                }
            }
            StatusChip(stringResource(label), tone = tone, compact = true)
        }
    }
}

private fun dayStatus(day: EmployeeDay): Pair<Int, StatusTone> = when {
    day.status == "absent" -> R.string.emp_absent to StatusTone.Danger
    day.status == "leave" -> R.string.emp_leave to StatusTone.Info
    day.status == "holiday" || day.status == "weekend" -> R.string.emp_holiday to StatusTone.Neutral
    day.late || day.status == "late" -> R.string.emp_late to StatusTone.Warning
    day.status == "half_day" -> R.string.emp_half_day to StatusTone.Warning
    else -> R.string.emp_present to StatusTone.Success
}

/** "2026-12-30 09:05:00" or "09:05:00" → "09:05". */
private fun clock(value: String): String = Regex("""(\d{2}:\d{2})""").find(value)?.value.orEmpty()

@Composable
private fun monthLabel(month: String): String {
    val (y, m) = month.split('-').map { it.toInt() }
    val names = stringArrayResource(R.array.emp_months)
    return "${names.getOrElse(m - 1) { m.toString() }} $y"
}

@Composable
private fun stringArrayResource(id: Int): Array<String> = LocalContext.current.resources.getStringArray(id)

/* ---------- Payslips ---------- */

@Composable
private fun PayslipsTab(slips: List<EmployeePayslip>) {
    var open by remember { mutableStateOf<EmployeePayslip?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(ScreenGutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (slips.isEmpty()) item { NothingHere(stringResource(R.string.emp_no_payslips)) }
        items(slips) { slip ->
            val colors = MaterialTheme.appColors
            EntryCard(
                icon = if (slip.paid) Icons.Filled.CheckCircle else Icons.Filled.Schedule,
                tone = if (slip.paid) colors.success else colors.warning,
                title = slip.month,
                amount = figure(slip.net),
                detail = stringResource(R.string.emp_gross_less, figure(slip.gross), figure(slip.deduction)),
                detailIcon = Icons.Filled.Payments,
                onClick = { open = slip },
            ) {
                StatusChip(stringResource(if (slip.paid) R.string.emp_paid else R.string.emp_unpaid), tone = if (slip.paid) StatusTone.Success else StatusTone.Warning, compact = true)
            }
        }
    }
    open?.let { PayslipDialog(it) { open = null } }
}

@Composable
private fun PayslipDialog(slip: EmployeePayslip, onClose: () -> Unit) {
    AppDialogFrame(
        title = stringResource(R.string.emp_payslip_of, slip.month),
        onDismiss = onClose,
        confirmButton = { PrimaryButton(stringResource(R.string.portal_close), onClick = onClose) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (slip.workingDays.isNotBlank()) PayLine(stringResource(R.string.emp_working_days), slip.workingDays)
            slip.lines.filter { !it.isDeduction }.forEach { PayLine(it.name, figure(it.amount)) }
            HorizontalDivider()
            PayLine(stringResource(R.string.emp_gross), figure(slip.gross), bold = true)
            slip.lines.filter { it.isDeduction }.forEach { PayLine(it.name, "- " + figure(it.amount), MaterialTheme.appColors.dangerText) }
            if (slip.deduction > 0) PayLine(stringResource(R.string.emp_deduction), "- " + figure(slip.deduction), MaterialTheme.appColors.dangerText)
            HorizontalDivider()
            PayLine(stringResource(R.string.emp_net), money(slip.net), bold = true)
        }
    }
}

@Composable
private fun PayLine(label: String, value: String, color: Color = Color.Unspecified, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), fontWeight = if (bold) AppFontWeight.Bold else null)
        Text(value, color = color, fontWeight = if (bold) AppFontWeight.Bold else AppFontWeight.SemiBold)
    }
}

/* ---------- Leave ---------- */

@Composable
private fun LeaveTab(leave: EmployeeLeave?, onApply: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(ScreenGutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { PrimaryButton(stringResource(R.string.emp_apply_leave), onClick = onApply, icon = Icons.Filled.Add, modifier = Modifier.fillMaxWidth()) }
        if (leave != null) {
            items(leave.types) { t ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(t.name, Modifier.weight(1f), fontWeight = AppFontWeight.SemiBold)
                        Text(stringResource(R.string.emp_left_of, figure(t.remaining), figure(t.quota)), color = MaterialTheme.appColors.textMuted)
                    }
                }
            }
            item { Text(stringResource(R.string.emp_my_applications), style = MaterialTheme.typography.titleMedium, fontWeight = AppFontWeight.Bold) }
            if (leave.applications.isEmpty()) item { NothingHere(stringResource(R.string.emp_no_applications)) }
            items(leave.applications) { ApplicationRow(it) }
        }
    }
}

@Composable
private fun ApplicationRow(a: EmployeeLeaveApplication) {
    val (label, tone) = when (a.status) {
        "approved" -> R.string.emp_approved to StatusTone.Success
        "rejected" -> R.string.emp_rejected to StatusTone.Danger
        "cancelled" -> R.string.emp_cancelled to StatusTone.Neutral
        else -> R.string.emp_pending to StatusTone.Warning
    }
    val colors = MaterialTheme.appColors
    EntryCard(
        icon = if (a.status == "rejected") Icons.Filled.EventBusy else Icons.Filled.EventAvailable,
        tone = when (tone) { StatusTone.Success -> colors.success; StatusTone.Danger -> colors.danger; StatusTone.Warning -> colors.warning; else -> colors.textMuted },
        title = a.type,
        amount = stringResource(R.string.emp_days, figure(a.days)),
        detail = DateFormat.branch(a.from) + " – " + DateFormat.branch(a.to),
        detailIcon = Icons.Filled.Today,
        extra = a.reason.ifBlank { null },
    ) {
        StatusChip(stringResource(label), tone = tone, compact = true)
    }
}

@Composable
private fun LeaveApplyDialog(
    leave: EmployeeLeave?,
    isBusy: Boolean,
    problem: String?,
    onApply: (Long, SimpleDate, SimpleDate, String) -> Unit,
    onClose: () -> Unit,
) {
    val options = leave?.types.orEmpty().map { SelectorOption(it.id.toString(), it.name, it.let { t -> "${figure(t.remaining)} / ${figure(t.quota)}" }) }
    var type by remember { mutableStateOf(options.firstOrNull()) }
    var from by remember { mutableStateOf(SimpleDate.today()) }
    var to by remember { mutableStateOf(SimpleDate.today()) }
    var reason by remember { mutableStateOf("") }
    AppDialogFrame(
        title = stringResource(R.string.emp_apply_leave),
        onDismiss = onClose,
        dismissOnOutside = !isBusy,
        confirmButton = {
            PrimaryButton(
                stringResource(R.string.emp_send),
                onClick = { type?.let { onApply(it.id.toLong(), from, if (to.toApi() < from.toApi()) from else to, reason) } },
                isLoading = isBusy,
                enabled = type != null,
            )
        },
        dismissButton = { LinkButton(stringResource(R.string.server_cancel), onClick = onClose, enabled = !isBusy) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AppSelectDropdown(stringResource(R.string.emp_leave_type), options, type, { type = it })
            AppDateField(stringResource(R.string.emp_from), from, { from = it; if (to.toApi() < it.toApi()) to = it })
            AppDateField(stringResource(R.string.emp_to), to, { to = it })
            AppTextField(value = reason, onValueChange = { reason = it.take(1000) }, label = "", caption = stringResource(R.string.emp_reason), modifier = Modifier.fillMaxWidth())
            Text(stringResource(R.string.emp_leave_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textMuted)
            FormMessage(problem, isError = true)
        }
    }
}
