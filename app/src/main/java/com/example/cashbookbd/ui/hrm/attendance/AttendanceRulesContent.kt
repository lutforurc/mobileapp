package com.example.cashbookbd.ui.hrm.attendance

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.HrmAttendanceRepository
import com.example.cashbookbd.data.repository.ReportRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.FieldFrame
import com.example.cashbookbd.ui.components.FieldTextInput
import com.example.cashbookbd.ui.components.LoadingOverlay
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.theme.appColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Every default is what the system did before these rules existed, so a branch
 * that never opens the tab is paid exactly as before (web AttendanceSetup.tsx:130-143).
 */
private val RULE_DEFAULTS = mapOf(
    "ot_basis" to "total",
    "ot_count_early_arrival" to "1",
    "ot_rounding" to "minute",
    "ot_round_threshold" to "30",
    "ot_round_at_threshold" to "up",
    "ot_holiday_all" to "0",
    "ot_holiday_multiplier" to "1",
    // 'fixed' = the OT Rate / pay line, as before; 'basic' = basic / hours x multiple.
    "ot_rate_basis" to "fixed",
    "ot_hours_divisor" to "208",
    "ot_basic_multiple" to "2",
    "ot_holiday_basic_multiple" to "",
    "pay_late_deduction" to "1",
    "pay_absent_deduction" to "1",
)

private val OT_BASIS = listOf(
    SelectorOption("total", "Worked time minus shift length"),
    SelectorOption("after_shift_end", "Only after shift end"),
)
private val ROUNDING = listOf(
    SelectorOption("minute", "Exact minutes"),
    SelectorOption("half_hour", "Half hour"),
    SelectorOption("hour", "Whole hour"),
)
private val ROUND_AT = listOf(
    SelectorOption("up", "Round up"),
    SelectorOption("down", "Round down"),
)
private val RATE_BASIS = listOf(
    SelectorOption("fixed", "Fixed amount (OT Rate / pay line)"),
    SelectorOption("basic", "Basic salary"),
)
private val YES_NO = listOf(
    SelectorOption("1", "Yes"),
    SelectorOption("0", "No"),
)

/** "" is the company-wide default (web: the "All Branch" first choice). */
private const val ALL_BRANCHES = ""

data class AttendanceRulesUiState(
    val branches: List<SelectorOption> = emptyList(),
    val branchId: String = ALL_BRANCHES,
    val values: Map<String, String> = RULE_DEFAULTS,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    val sessionExpired: Boolean = false,
)

class AttendanceRulesViewModel(
    private val repository: HrmAttendanceRepository,
    private val reportRepository: ReportRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AttendanceRulesUiState())
    val uiState: StateFlow<AttendanceRulesUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            (reportRepository.getBranches() as? Resource.Success)?.let { result ->
                _uiState.update { s ->
                    s.copy(
                        branches = listOf(SelectorOption(ALL_BRANCHES, "All Branch")) +
                            result.data.branches.map { SelectorOption(it.id.toString(), it.name) },
                    )
                }
            }
        }
        load(ALL_BRANCHES)
    }

    fun onBranch(option: SelectorOption) {
        _uiState.update { it.copy(branchId = option.id) }
        load(option.id)
    }

    fun onValue(key: String, value: String) = _uiState.update {
        it.copy(values = it.values + (key to value), message = null, error = null)
    }

    /** The branch's rules over the defaults (web AttendanceSetup.tsx:305-316). */
    private fun load(branchId: String) {
        _uiState.update { it.copy(isLoading = true, error = null, message = null) }
        viewModelScope.launch {
            when (val r = repository.attendanceRules(branchId.toLongOrNull())) {
                is Resource.Success -> _uiState.update {
                    val values = RULE_DEFAULTS + r.data
                    // Unset holiday multiple = normal x the old Holiday OT Rate (what the server uses).
                    val holiday = values["ot_holiday_basic_multiple"].orEmpty().ifBlank {
                        HrmAttendanceRepository.plain(
                            (values["ot_basic_multiple"]?.toDoubleOrNull() ?: 0.0) * (values["ot_holiday_multiplier"]?.toDoubleOrNull() ?: 1.0),
                        )
                    }
                    it.copy(isLoading = false, values = values + ("ot_holiday_basic_multiple" to holiday))
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        values = RULE_DEFAULTS,
                        error = r.message.ifBlank { "Failed to load rules" },
                        sessionExpired = it.sessionExpired || r.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun save() {
        val state = _uiState.value
        if (state.isSaving) return
        _uiState.update { it.copy(isSaving = true, error = null, message = null) }
        viewModelScope.launch {
            when (val r = repository.saveAttendanceRules(state.branchId.toLongOrNull(), state.values)) {
                is Resource.Success -> _uiState.update { it.copy(isSaving = false, message = r.data) }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isSaving = false,
                        error = r.message.ifBlank { "Failed to save" },
                        sessionExpired = it.sessionExpired || r.isUnauthorized,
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
                val app = context.applicationContext
                AttendanceRulesViewModel(
                    repository = HrmAttendanceRepository(ServiceLocator.provideWebApi(app)),
                    reportRepository = ServiceLocator.provideReportRepository(app),
                )
            }
        }
    }
}

/**
 * Attendance Setup's "OT & Pay Rules" tab (web AttendanceSetup.tsx:725-760):
 * per branch (or company-wide), how overtime is counted and rounded, holiday
 * overtime, and whether lateness and absence cut pay.
 */
@Composable
fun AttendanceRulesContent(onLogout: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val viewModel: AttendanceRulesViewModel = viewModel(factory = AttendanceRulesViewModel.provideFactory(context))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.sessionExpired) {
        LaunchedEffect(Unit) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    fun pick(options: List<SelectorOption>, key: String): SelectorOption? =
        options.firstOrNull { it.id == state.values[key] }

    Box(modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                AppSelectDropdown(
                    label = "Branch",
                    options = state.branches,
                    selected = state.branches.firstOrNull { it.id == state.branchId },
                    onSelected = viewModel::onBranch,
                )
            }
            item {
                AppSelectDropdown(
                    label = "Overtime Counted",
                    options = OT_BASIS,
                    selected = pick(OT_BASIS, "ot_basis"),
                    onSelected = { viewModel.onValue("ot_basis", it.id) },
                )
            }
            item {
                AppSelectDropdown(
                    label = "Early Arrival is Overtime",
                    options = YES_NO,
                    selected = pick(YES_NO, "ot_count_early_arrival"),
                    onSelected = { viewModel.onValue("ot_count_early_arrival", it.id) },
                )
            }
            item {
                AppSelectDropdown(
                    label = "Overtime Rounding",
                    options = ROUNDING,
                    selected = pick(ROUNDING, "ot_rounding"),
                    onSelected = { viewModel.onValue("ot_rounding", it.id) },
                )
            }
            item {
                FieldFrame(label = "Round Up After (minutes)") {
                    FieldTextInput(
                        value = state.values["ot_round_threshold"].orEmpty(),
                        onValueChange = { v -> viewModel.onValue("ot_round_threshold", v.filter(Char::isDigit)) },
                        placeholder = "30",
                    )
                }
            }
            item {
                AppSelectDropdown(
                    label = "Exactly at Threshold",
                    options = ROUND_AT,
                    selected = pick(ROUND_AT, "ot_round_at_threshold"),
                    onSelected = { viewModel.onValue("ot_round_at_threshold", it.id) },
                )
            }
            item {
                AppSelectDropdown(
                    label = "Holiday Work is All Overtime",
                    options = YES_NO,
                    selected = pick(YES_NO, "ot_holiday_all"),
                    onSelected = { viewModel.onValue("ot_holiday_all", it.id) },
                )
            }
            item {
                AppSelectDropdown(
                    label = "OT Rate From",
                    options = RATE_BASIS,
                    selected = pick(RATE_BASIS, "ot_rate_basis"),
                    onSelected = { viewModel.onValue("ot_rate_basis", it.id) },
                )
            }
            if (state.values["ot_rate_basis"] == "basic") {
                // Both multiples count from the basic hour, never one on top of the other.
                listOf(
                    Triple("ot_hours_divisor", "Monthly Working Hours", "208"),
                    Triple("ot_basic_multiple", "Normal Day OT (x basic hour)", "2"),
                    Triple("ot_holiday_basic_multiple", "Holiday OT (x basic hour)", "2"),
                ).forEach { (key, label, hint) ->
                    item(key = key) {
                        FieldFrame(label = label) {
                            FieldTextInput(
                                value = state.values[key].orEmpty(),
                                onValueChange = { v -> viewModel.onValue(key, v.filter { it.isDigit() || it == '.' }) },
                                placeholder = hint,
                            )
                        }
                    }
                }
            } else {
                item {
                    FieldFrame(label = "Holiday OT Rate (x)") {
                        FieldTextInput(
                            value = state.values["ot_holiday_multiplier"].orEmpty(),
                            onValueChange = { v -> viewModel.onValue("ot_holiday_multiplier", v.filter { it.isDigit() || it == '.' }) },
                            placeholder = "1",
                        )
                    }
                }
            }
            item {
                AppSelectDropdown(
                    label = "Deduct Pay for Late / Early Out",
                    options = YES_NO,
                    selected = pick(YES_NO, "pay_late_deduction"),
                    onSelected = { viewModel.onValue("pay_late_deduction", it.id) },
                )
            }
            item {
                AppSelectDropdown(
                    label = "Deduct Pay for Absence",
                    options = YES_NO,
                    selected = pick(YES_NO, "pay_absent_deduction"),
                    onSelected = { viewModel.onValue("pay_absent_deduction", it.id) },
                )
            }
            item {
                Column {
                    listOf(
                        "Example: the shift ends at 5:00; with Only after shift end + Whole hour + 30, leaving at 5:40 gives 1 hour and leaving at 5:25 gives 0.",
                        "Work on a holiday (weekly or listed) is all overtime, multiplied by the rate.",
                        "New rules apply from the next save or punch. To change past days, use Rebuild Days on the Devices screen.",
                    ).plus(basicHint(state.values)).forEach { hint ->
                        Text(
                            "• $hint",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.appColors.textOnScreenMuted,
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
            item {
                state.message?.let {
                    Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                }
                state.error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                }
                PrimaryButton(
                    text = "Save Rules",
                    onClick = viewModel::save,
                    isLoading = state.isSaving,
                    enabled = !state.isLoading,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        LoadingOverlay(state.isLoading)
    }
}

/** The worked example under the basic-basis fields (web otBasicHint), or nothing on the fixed basis. */
private fun basicHint(values: Map<String, String>): List<String> {
    if (values["ot_rate_basis"] != "basic") return emptyList()
    val divisor = values["ot_hours_divisor"]?.toDoubleOrNull()?.takeIf { it > 0 } ?: 1.0
    val normal = values["ot_basic_multiple"]?.toDoubleOrNull() ?: 0.0
    val holiday = values["ot_holiday_basic_multiple"]?.toDoubleOrNull() ?: 0.0
    val hour = 10400 / divisor
    fun m(v: Double) = "%.2f".format(v)
    return listOf(
        "Basic ÷ ${values["ot_hours_divisor"].orEmpty()} = basic hour; OT = basic hour × ${values["ot_basic_multiple"].orEmpty()}, " +
            "holiday OT = basic hour × ${values["ot_holiday_basic_multiple"].orEmpty()} (not on top of each other). " +
            "Basic 10,400 → hour ${m(hour)}, OT ${m(hour * normal)}, holiday OT ${m(hour * holiday)}. An employee's own OT Rate still wins.",
    )
}
