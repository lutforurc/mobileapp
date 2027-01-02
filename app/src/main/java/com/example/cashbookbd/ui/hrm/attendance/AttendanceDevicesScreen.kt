package com.example.cashbookbd.ui.hrm.attendance

import com.example.cashbookbd.ui.components.AppTab
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import com.example.cashbookbd.core.jArr
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jLong
import com.example.cashbookbd.core.jNumOrNull
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.repository.DeviceSettings
import com.example.cashbookbd.data.repository.HrmAttendanceRepository
import com.example.cashbookbd.data.repository.ReportRepository
import com.example.cashbookbd.data.repository.SelectorRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.report.ReportSelectorSource
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.FieldFrame
import com.example.cashbookbd.ui.components.FieldTextInput
import com.example.cashbookbd.ui.components.LoadingOverlay
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SearchableSelectDropdown
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.StatusChip
import com.example.cashbookbd.ui.components.StatusTone
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.hrm.HrmDateField
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.brand
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * One row per device code: the software's mapping and the terminal's own user
 * side by side, or a branch employee with no code yet (web AttendanceDevices.tsx:177-218).
 */
data class DeviceMember(
    val code: String,
    val mapping: JsonObject? = null,
    val user: JsonObject? = null,
    val pending: JsonObject? = null,
    /** both / software / device / nocode / left / removing. */
    val status: String,
) {
    val employeeName: String
        get() = mapping?.jStr("employee_name")?.ifBlank { null } ?: pending?.jStr("employee_name").orEmpty()
    val hasFace: Int? get() = user?.jInt("has_face")
}

/** The web's member list, built from the three answers exactly as it builds it. */
fun deviceMembers(mappings: List<JsonObject>, users: List<JsonObject>, unmapped: List<JsonObject>): List<DeviceMember> {
    val byCode = LinkedHashMap<String, Pair<JsonObject?, JsonObject?>>()
    mappings.forEach { m -> byCode[m.jStr("device_employee_code")] = m to null }
    users.forEach { u ->
        val code = u.jStr("device_employee_code")
        byCode[code] = (byCode[code]?.first) to u
    }
    val coded = byCode.mapNotNull { (code, pair) ->
        val (mapping, user) = pair
        val left = mapping != null && (mapping.jInt("employee_status") ?: 1) != 1
        val leftState = if (!left) null else {
            when (mapping!!.jStr("delete_status")) {
                "pending", "sent" -> "removing"
                "done" -> if (user == null) return@mapNotNull null else "left"
                else -> if (user == null && users.isNotEmpty()) return@mapNotNull null else "left"
            }
        }
        DeviceMember(
            code = code,
            mapping = mapping,
            user = user,
            status = leftState ?: when {
                mapping != null && user != null -> "both"
                mapping != null -> "software"
                else -> "device"
            },
        )
    }.sortedWith(compareBy<DeviceMember>({ it.code.toLongOrNull() ?: Long.MAX_VALUE }, { it.code }))
    val noCode = unmapped.map { e -> DeviceMember(code = e.jStr("suggested_code"), pending = e, status = "nocode") }
    return coded + noCode
}

private val MEMBER_FILTERS = listOf(
    "all" to "All", "nocode" to "No code", "software" to "Not on device", "both" to "On both",
    "device" to "Not mapped", "left" to "Left, still on device", "removing" to "Removing…", "face" to "Face taken", "noface" to "No face yet",
)

data class AttendanceDevicesUiState(
    val branches: List<SelectorOption> = emptyList(),
    val branchId: String = "",
    val tab: Int = 0, // 0 devices, 1 analytics, 2 settings
    val devices: List<JsonObject> = emptyList(),
    val analytics: JsonObject? = null,
    val showAbsent: Boolean = false,
    /** The Settings tab: what the server holds, and the two number fields as typed. */
    val settings: DeviceSettings = DeviceSettings(),
    val retentionText: String = "0",
    val perCallText: String = "10",
    /** One line per device after "Give codes and send" (web bulkResult). */
    val bulkResult: List<JsonObject> = emptyList(),
    val isLoading: Boolean = false,

    val device: JsonObject? = null,
    val deviceTab: Int = 0, // 0 employees, 1 punches
    val mappings: List<JsonObject> = emptyList(),
    val users: List<JsonObject> = emptyList(),
    val unmapped: List<JsonObject> = emptyList(),
    val rowCodes: Map<String, String> = emptyMap(),
    val memberFilter: String = "all",
    val memberSearch: String = "",
    val showManual: Boolean = false,
    val manualCode: String = "",
    val manualEmployee: SelectorOption? = null,
    val editingMapping: JsonObject? = null,

    val punchFrom: SimpleDate = SimpleDate.today().plusDays(-7),
    val punchTo: SimpleDate = SimpleDate.today(),
    val punches: List<JsonObject> = emptyList(),
    val commands: List<JsonObject> = emptyList(),

    /** The action in flight ("auto_map", "send_missing", "rebuild", "map_12", …). */
    val busy: String = "",
    val message: String? = null,
    val error: String? = null,
    val sessionExpired: Boolean = false,
) {
    val members: List<DeviceMember> get() = deviceMembers(mappings, users, unmapped)

    fun count(key: String): Int = members.count { matches(it, key) }

    fun matches(m: DeviceMember, key: String): Boolean = when (key) {
        "all" -> true
        "noface" -> m.status == "both" && m.hasFace == 0
        // Web ee056e02: those already done.
        "face" -> m.status == "both" && m.hasFace == 1
        else -> m.status == key
    }

    val visibleMembers: List<DeviceMember>
        get() {
            val words = memberSearch.trim().lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
            return members.filter { m ->
                matches(m, memberFilter) && words.all { w ->
                    listOf(
                        m.code, m.mapping?.jStr("employee_name"), m.user?.jStr("name"),
                        m.mapping?.jStr("employee_serial"), m.pending?.jStr("employee_name"), m.pending?.jStr("employee_serial"),
                    ).filterNotNull().joinToString(" ").lowercase().contains(w)
                }
            }
        }
}

class AttendanceDevicesViewModel(
    private val repository: HrmAttendanceRepository,
    private val reportRepository: ReportRepository,
    private val selectorRepository: SelectorRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AttendanceDevicesUiState())
    val uiState: StateFlow<AttendanceDevicesUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            (reportRepository.getBranches() as? Resource.Success)?.let { r ->
                _uiState.update { s ->
                    s.copy(branches = listOf(SelectorOption("", "All Branches")) + r.data.branches.map { SelectorOption(it.id.toString(), it.name) })
                }
            }
        }
        loadDevices()
    }

    private val branch: Long? get() = _uiState.value.branchId.toLongOrNull()

    private fun fail(r: Resource.Error, fallback: String) = _uiState.update {
        it.copy(busy = "", isLoading = false, error = r.message.ifBlank { fallback }, message = null, sessionExpired = it.sessionExpired || r.isUnauthorized)
    }

    private fun done(message: String?) = _uiState.update { it.copy(busy = "", message = message?.ifBlank { null }, error = null) }

    fun onBranch(option: SelectorOption) {
        _uiState.update { it.copy(branchId = option.id) }
        loadDevices()
        if (_uiState.value.tab == 1) loadAnalytics()
        if (_uiState.value.tab == 2) loadSettings()
    }

    fun onTab(tab: Int) {
        _uiState.update { it.copy(tab = tab) }
        if (tab == 1) loadAnalytics()
        if (tab == 2) loadSettings()
    }

    fun toggleAbsent() = _uiState.update { it.copy(showAbsent = !it.showAbsent) }

    // ---- Device settings (web AttendanceDevices.tsx:568-612) ----

    private fun applySettings(value: DeviceSettings) = _uiState.update {
        it.copy(settings = value, retentionText = value.retentionDays.toString(), perCallText = value.commandsPerCall.toString())
    }

    private fun loadSettings() {
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            when (val r = repository.deviceSettings(branch)) {
                is Resource.Success -> { applySettings(r.data); _uiState.update { it.copy(isLoading = false) } }
                is Resource.Error -> fail(r, "Could not load the device settings")
                Resource.Loading -> Unit
            }
        }
    }

    fun onAutoApprove(on: Boolean) = _uiState.update { it.copy(settings = it.settings.copy(autoApprove = on)) }
    fun onMissingOutApproval(on: Boolean) = _uiState.update { it.copy(settings = it.settings.copy(missingOutApproval = on)) }
    fun onRetention(value: String) = _uiState.update { it.copy(retentionText = value.filter(Char::isDigit).take(4)) }
    fun onPerCall(value: String) = _uiState.update { it.copy(perCallText = value.filter(Char::isDigit).take(3)) }

    fun saveSettings() {
        val s = _uiState.value
        val value = s.settings.copy(
            retentionDays = s.retentionText.toIntOrNull() ?: 0,
            commandsPerCall = (s.perCallText.toIntOrNull() ?: 10).coerceIn(1, 100),
        )
        _uiState.update { it.copy(busy = "settings") }
        viewModelScope.launch {
            when (val r = repository.saveDeviceSettings(branch, value)) {
                is Resource.Success -> { applySettings(r.data); done("Device settings saved") }
                is Resource.Error -> fail(r, "The settings could not be saved")
                Resource.Loading -> Unit
            }
        }
    }

    // ---- Every device at once (web AttendanceDevices.tsx:650-676) ----

    fun bulkSync(step: String) {
        if (_uiState.value.busy.isNotBlank()) return
        _uiState.update { it.copy(busy = "bulk_$step") }
        viewModelScope.launch {
            when (val r = repository.bulkSync(step, branch)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(bulkResult = if (step == "send") r.data.second else emptyList()) }
                    done(if (step == "fetch") "Asked. Wait a minute for the devices to answer, then press 2." else r.data.first)
                    if (step == "send") loadDevices()
                }
                is Resource.Error -> fail(r, "Could not reach the devices")
                Resource.Loading -> Unit
            }
        }
    }

    fun loadDevices() {
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            when (val r = repository.devices(branch)) {
                is Resource.Success -> _uiState.update { it.copy(isLoading = false, devices = r.data) }
                is Resource.Error -> fail(r, "Could not load the devices")
                Resource.Loading -> Unit
            }
        }
    }

    private fun loadAnalytics() {
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            when (val r = repository.deviceAnalytics(branch)) {
                is Resource.Success -> _uiState.update { it.copy(isLoading = false, analytics = r.data) }
                is Resource.Error -> fail(r, "Could not load the analytics")
                Resource.Loading -> Unit
            }
        }
    }

    fun toggleStatus(device: JsonObject) {
        val on = (device.jInt("status") ?: 0) != 1
        viewModelScope.launch {
            when (val r = repository.deviceStatus(device.jStr("id"), on)) {
                is Resource.Success -> { done(r.data); loadDevices() }
                is Resource.Error -> fail(r, "Could not change the device")
                Resource.Loading -> Unit
            }
        }
    }

    // ---- A device's own page ---------------------------------------------

    fun openDevice(device: JsonObject, tab: Int = 0) {
        _uiState.update {
            it.copy(
                device = device, deviceTab = tab, mappings = emptyList(), users = emptyList(), unmapped = emptyList(),
                punches = emptyList(), commands = emptyList(), showManual = false, editingMapping = null,
                manualCode = "", manualEmployee = null, message = null, error = null,
            )
        }
        if (tab == 0) { loadMappings(); loadUsers() } else { loadPunches(); loadCommands() }
    }

    fun openDeviceById(id: String) {
        _uiState.value.devices.firstOrNull { it.jStr("id") == id }?.let { openDevice(it) }
    }

    fun closeDevice() = _uiState.update { it.copy(device = null) }

    fun onDeviceTab(tab: Int) {
        val device = _uiState.value.device ?: return
        if (tab != _uiState.value.deviceTab) openDevice(device, tab)
    }

    private val deviceId: String? get() = _uiState.value.device?.jStr("id")

    fun loadUsers() {
        val id = deviceId ?: return
        viewModelScope.launch {
            val r = repository.deviceUsers(id)
            _uiState.update { it.copy(users = (r as? Resource.Success)?.data.orEmpty()) }
        }
    }

    private fun loadMappings() {
        val id = deviceId ?: return
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            when (val r = repository.deviceMappings(id)) {
                is Resource.Success -> {
                    val unmapped = (repository.deviceUnmapped(id) as? Resource.Success)?.data.orEmpty()
                    _uiState.update { it.copy(isLoading = false, mappings = r.data, unmapped = unmapped, rowCodes = emptyMap()) }
                }
                is Resource.Error -> fail(r, "Could not load the employees on this device")
                Resource.Loading -> Unit
            }
        }
    }

    fun onFilter(key: String) = _uiState.update { it.copy(memberFilter = key) }
    fun onSearch(value: String) = _uiState.update { it.copy(memberSearch = value) }
    fun onRowCode(employeeId: String, value: String) = _uiState.update { it.copy(rowCodes = it.rowCodes + (employeeId to value)) }
    fun showManual(code: String = "") = _uiState.update { it.copy(showManual = true, manualCode = code.ifBlank { it.manualCode }) }
    fun onManualCode(value: String) = _uiState.update { it.copy(manualCode = value) }
    fun onManualEmployee(option: SelectorOption) = _uiState.update { it.copy(manualEmployee = option) }
    fun cancelManual() = _uiState.update { it.copy(showManual = false, editingMapping = null, manualCode = "", manualEmployee = null) }

    fun startEditMapping(mapping: JsonObject) = _uiState.update {
        it.copy(
            showManual = true,
            editingMapping = mapping,
            manualCode = mapping.jStr("device_employee_code"),
            manualEmployee = mapping.jStr("employee_id").takeIf { id -> id.isNotBlank() }?.let { id ->
                SelectorOption(id, mapping.jStr("employee_name").ifBlank { "Employee $id" })
            },
        )
    }

    suspend fun searchEmployees(query: String): Resource<List<SelectorOption>> =
        selectorRepository.fetch(ReportSelectorSource.EMPLOYEE, query = query, branchId = branch)

    /** Maps one "No code" row with the code on that row (web mapRow). */
    fun mapRow(pending: JsonObject) {
        val id = deviceId ?: return
        val employeeId = pending.jStr("employee_id")
        val code = (_uiState.value.rowCodes[employeeId] ?: pending.jStr("suggested_code")).trim()
        if (code.isBlank()) { _uiState.update { it.copy(error = "The device code for this employee is required") }; return }
        _uiState.update { it.copy(busy = "map_$employeeId") }
        viewModelScope.launch {
            when (val r = repository.mapEmployee(id, code, employeeId)) {
                is Resource.Success -> { done("Mapped"); loadMappings(); loadDevices() }
                is Resource.Error -> fail(r, "The code could not be mapped")
                Resource.Loading -> Unit
            }
        }
    }

    /** The by-hand map, or a correction of an existing mapping (web addMapping). */
    fun saveManual() {
        val s = _uiState.value
        val id = deviceId ?: return
        val code = s.manualCode.trim()
        val employee = s.manualEmployee
        when {
            code.isBlank() -> { _uiState.update { it.copy(error = "The device code for this employee is required") }; return }
            employee == null -> { _uiState.update { it.copy(error = "Choose the employee this code belongs to") }; return }
        }
        _uiState.update { it.copy(busy = "manual") }
        viewModelScope.launch {
            val editing = s.editingMapping
            val r: Resource<String> = if (editing != null) {
                when (val u = repository.updateMapping(editing.jStr("id"), code, employee!!.id)) {
                    is Resource.Success -> Resource.Success(
                        "Mapping updated. The punches this code already sent now belong to the employee named here, and their days were rebuilt.",
                    )
                    is Resource.Error -> u
                    Resource.Loading -> Resource.Loading
                }
            } else {
                when (val m = repository.mapEmployee(id, code, employee!!.id)) {
                    is Resource.Success -> Resource.Success(
                        if (m.data > 0) "Mapped. ${m.data} earlier day(s) rebuilt from the punches already on file." else "Mapped",
                    )
                    is Resource.Error -> m
                    Resource.Loading -> Resource.Loading
                }
            }
            when (r) {
                is Resource.Success -> {
                    done(r.data)
                    _uiState.update { it.copy(manualCode = "", manualEmployee = null, editingMapping = null, showManual = false) }
                    loadMappings(); loadDevices()
                }
                is Resource.Error -> fail(r, "The code could not be mapped")
                Resource.Loading -> Unit
            }
        }
    }

    fun autoMap() {
        val id = deviceId ?: return
        _uiState.update { it.copy(busy = "auto_map") }
        viewModelScope.launch {
            when (val r = repository.autoMap(id)) {
                is Resource.Success -> { done(r.data); loadMappings(); loadDevices() }
                is Resource.Error -> fail(r, "Could not map")
                Resource.Loading -> Unit
            }
        }
    }

    fun copyMapping(mapping: JsonObject) {
        val others = _uiState.value.devices.mapNotNull { it.jLong("id") }.filter { it.toString() != deviceId }
        if (others.isEmpty()) { done("No other device is registered yet"); return }
        viewModelScope.launch {
            when (val r = repository.copyMapping(mapping.jStr("id"), others)) {
                is Resource.Success -> { done(r.data); loadMappings() }
                is Resource.Error -> fail(r, "The code could not be copied")
                Resource.Loading -> Unit
            }
        }
    }

    fun removeMapping(mapping: JsonObject) {
        viewModelScope.launch {
            when (val r = repository.deleteMapping(mapping.jStr("id"))) {
                is Resource.Success -> { done(r.data); loadMappings(); loadDevices() }
                is Resource.Error -> fail(r, "Could not remove the mapping")
                Resource.Loading -> Unit
            }
        }
    }

    /** A command waits on the server until the terminal next calls in (web queueCommand). */
    fun queue(action: String, code: String? = null) {
        val id = deviceId ?: return
        val s = _uiState.value
        _uiState.update { it.copy(busy = action) }
        viewModelScope.launch {
            when (val r = repository.queueCommand(id, action, s.punchFrom.toApi(), s.punchTo.toApi(), code)) {
                is Resource.Success -> {
                    done(
                        when (action) {
                            "send_user", "send_all", "send_missing", "delete_left" -> r.data
                            "pull_users" -> "Queued. The terminal sends its user list on its next call — press Refresh after a minute."
                            "pull" -> "Queued. The terminal will send its records the next time it calls in."
                            "sync_clock" -> "Queued. The clock is set the next time the terminal calls in."
                            "delete_user" -> "Queued. Code $code is removed from the terminal on its next call — the attendance already recorded stays."
                            else -> "Queued. The terminal answers on its next call."
                        },
                    )
                    if (s.deviceTab == 1) loadCommands()
                    if (s.deviceTab == 0 && (action == "delete_user" || action == "delete_left")) loadMappings()
                }
                is Resource.Error -> fail(r, "The command could not be queued")
                Resource.Loading -> Unit
            }
        }
    }

    // ---- Punches ----------------------------------------------------------

    fun onPunchFrom(date: SimpleDate) = _uiState.update { it.copy(punchFrom = date) }
    fun onPunchTo(date: SimpleDate) = _uiState.update { it.copy(punchTo = date) }

    fun loadPunches() {
        val id = deviceId ?: return
        val s = _uiState.value
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            when (val r = repository.punches(id, s.punchFrom.toApi(), s.punchTo.toApi())) {
                is Resource.Success -> _uiState.update { it.copy(isLoading = false, punches = r.data) }
                is Resource.Error -> fail(r, "Could not load the punches")
                Resource.Loading -> Unit
            }
        }
    }

    private fun loadCommands() {
        val id = deviceId ?: return
        viewModelScope.launch {
            // A site a patch behind has no command queue; the punches still show.
            val r = repository.commands(id)
            _uiState.update { it.copy(commands = (r as? Resource.Success)?.data.orEmpty()) }
        }
    }

    /** Rewrites the stored days of the range from the punches on file; nothing is asked of the device. */
    fun rebuildDays() {
        val id = deviceId ?: return
        val s = _uiState.value
        _uiState.update { it.copy(busy = "rebuild") }
        viewModelScope.launch {
            when (val r = repository.rebuildDays(id, s.punchFrom.toApi(), s.punchTo.toApi())) {
                is Resource.Success -> { done(r.data); loadPunches() }
                is Resource.Error -> fail(r, "The days could not be rebuilt")
                Resource.Loading -> Unit
            }
        }
    }

    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer {
                val app = context.applicationContext
                AttendanceDevicesViewModel(
                    repository = HrmAttendanceRepository(ServiceLocator.provideWebApi(app)),
                    reportRepository = ServiceLocator.provideReportRepository(app),
                    selectorRepository = ServiceLocator.provideSelectorRepository(app),
                )
            }
        }
    }
}

/** "2026-12-24 09:02:11" -> "24/12/2026 09:02"; blank -> "Never". */
private fun stamp(raw: String): String {
    if (raw.isBlank()) return "Never"
    val m = Regex("""^(\d{4})-(\d{2})-(\d{2})[ T](\d{2}):(\d{2})""").find(raw) ?: return raw
    val (y, mo, d, h, mi) = m.destructured
    return "$d/$mo/$y $h:$mi"
}

/** 13312 minutes -> "9d 6h 52m" (web offlineDuration). */
private fun duration(minutes: Long): String {
    val d = minutes / 1440
    val h = (minutes % 1440) / 60
    val m = minutes % 60
    return listOfNotNull(
        "${d}d".takeIf { d > 0 }, "${h}h".takeIf { h > 0 }, "${m}m".takeIf { m > 0 || (d == 0L && h == 0L) },
    ).joinToString(" ")
}

/**
 * Attendance Devices (web AttendanceDevices.tsx): the registered terminals,
 * then each device's own page -- its Employees (codes, mapping, send/remove)
 * and its Punches (raw records, clock sync, pull, rebuild days, command
 * history) -- plus the Analytics tab. Registering and editing a device stays on
 * the existing HRM form.
 */
@Composable
fun AttendanceDevicesScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val viewModel: AttendanceDevicesViewModel = viewModel(factory = AttendanceDevicesViewModel.provideFactory(context))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.sessionExpired) {
        LaunchedEffect(Unit) { viewModel.onSessionExpiredHandled(); onLogout() }
    }
    BackHandler(enabled = state.device != null) { viewModel.closeDevice() }

    val device = state.device
    AuthenticatedShell(
        title = device?.jStr("device_name")?.ifBlank { null } ?: "Attendance Devices",
        currentRoute = Routes.HRM,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxSize()) {
            if (device == null) {
                TabRow(selectedTabIndex = state.tab) {
                    AppTab(selected = state.tab == 0, onClick = { viewModel.onTab(0) }, text = { Text("Devices") })
                    AppTab(selected = state.tab == 1, onClick = { viewModel.onTab(1) }, text = { Text("Analytics") })
                    AppTab(selected = state.tab == 2, onClick = { viewModel.onTab(2) }, text = { Text("Device Settings") })
                }
            } else {
                TabRow(selectedTabIndex = state.deviceTab) {
                    AppTab(selected = state.deviceTab == 0, onClick = { viewModel.onDeviceTab(0) }, text = { Text("Employees") })
                    AppTab(selected = state.deviceTab == 1, onClick = { viewModel.onDeviceTab(1) }, text = { Text("Punches") })
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item { Messages(state) }
                    when {
                        device != null && state.deviceTab == 0 -> employeesTab(state, viewModel)
                        device != null -> punchesTab(state, viewModel, context)
                        state.tab == 1 -> analyticsTab(state, viewModel)
                        state.tab == 2 -> settingsTab(state, viewModel)
                        else -> devicesTab(state, viewModel, navController)
                    }
                }
                LoadingOverlay(state.isLoading)
            }
        }
    }
}

@Composable
private fun Messages(state: AttendanceDevicesUiState) {
    Column {
        state.message?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
private fun Muted(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun BranchPicker(state: AttendanceDevicesUiState, viewModel: AttendanceDevicesViewModel) {
    AppSelectDropdown(
        label = "Branch",
        options = state.branches,
        selected = state.branches.firstOrNull { it.id == state.branchId },
        onSelected = viewModel::onBranch,
    )
}

// ---- Devices tab ------------------------------------------------------------

private fun androidx.compose.foundation.lazy.LazyListScope.devicesTab(
    state: AttendanceDevicesUiState,
    viewModel: AttendanceDevicesViewModel,
    navController: NavHostController,
) {
    item {
        BranchPicker(state, viewModel)
        Spacer(Modifier.height(10.dp))
        // The web's four figures over the list.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "Devices" to state.devices.size,
                "Online Now" to state.devices.count { (it.jInt("status") ?: 0) == 1 },
                "Employees Enrolled" to state.devices.sumOf { it.jInt("mapped_employees") ?: 0 },
                "Punches Kept" to state.devices.sumOf { it.jInt("punch_total") ?: 0 },
            ).forEach { (label, value) ->
                Card(Modifier.weight(1f)) {
                    Column(Modifier.padding(8.dp)) {
                        Text(value.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = AppFontWeight.SemiBold)
                        Muted(label)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        PrimaryButton(
            text = "Register a Device",
            onClick = { navController.navigate(Routes.hrmCrudAdd("hrmAttendanceDevices")) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    // All devices at once: two buttons in order, then what each device got (web :1137-1177).
    if (state.devices.isNotEmpty()) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Send to every device", style = MaterialTheme.typography.bodyMedium, fontWeight = AppFontWeight.SemiBold)
                    Muted(
                        "For the branch chosen above. Press 1, wait a minute for the devices to answer, then press 2. " +
                            "Each person keeps one code on every device; faces are still taken on each terminal.",
                    )
                    PrimaryButton(
                        text = "1. Get every device's list",
                        onClick = { viewModel.bulkSync("fetch") },
                        isLoading = state.busy == "bulk_fetch",
                        enabled = state.busy.isBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    PrimaryButton(
                        text = "2. Give codes and send",
                        onClick = { viewModel.bulkSync("send") },
                        isLoading = state.busy == "bulk_send",
                        enabled = state.busy.isBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    state.bulkResult.forEach { r ->
                        val removed = r.jInt("removed") ?: 0
                        Text(
                            r.jStr("device_name") + ": ${r.jInt("mapped") ?: 0} given a code, ${r.jInt("queued") ?: 0} sent" +
                                (if (removed > 0) ", $removed who left removed" else ""),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
    if (state.devices.isEmpty() && !state.isLoading) {
        item { Muted("No attendance device is registered yet") }
    }
    items(state.devices, key = { it.jStr("id") }) { d ->
        val on = (d.jInt("status") ?: 0) == 1
        val offlineMinutes = d.jLong("minutes_since_seen")
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(d.jStr("device_name"), style = MaterialTheme.typography.bodyMedium, fontWeight = AppFontWeight.SemiBold)
                        Muted(listOf(d.jStr("serial_no"), d.jStr("branch_name")).filter { it.isNotBlank() }.joinToString(" · "))
                    }
                    StatusChip(if (on) "On" else "Off", tone = if (on) StatusTone.Success else StatusTone.Neutral, compact = true)
                }
                Muted(
                    "Employees ${d.jInt("mapped_employees") ?: 0} · Punches ${d.jInt("punch_total") ?: 0} · " +
                        "Last Contact ${stamp(d.jStr("last_seen_at"))}",
                )
                if (on && offlineMinutes != null && offlineMinutes > 15) {
                    Text("Offline ${duration(offlineMinutes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(text = "Employees", onClick = { viewModel.openDevice(d, 0) }, compact = true)
                    SecondaryButton(text = "Punches", onClick = { viewModel.openDevice(d, 1) }, compact = true)
                    SecondaryButton(
                        text = "Edit",
                        onClick = { navController.navigate(Routes.hrmCrudEditBase("hrmAttendanceDevices") + "/" + d.jStr("id")) },
                        compact = true,
                    )
                    SecondaryButton(text = if (on) "Switch off" else "Switch on", onClick = { viewModel.toggleStatus(d) }, compact = true)
                }
            }
        }
    }
}

// ---- A device's Employees tab -----------------------------------------------

private fun androidx.compose.foundation.lazy.LazyListScope.employeesTab(
    state: AttendanceDevicesUiState,
    viewModel: AttendanceDevicesViewModel,
) {
    val left = state.count("left")
    val noCode = state.count("nocode")
    val software = state.count("software")
    if (left > 0) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "$left employee(s) who left are still on this device and can still punch.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Muted("Remove them from the device — their attendance and history stay.")
                    PrimaryButton(
                        text = "Remove from device ($left)",
                        onClick = { viewModel.queue("delete_left") },
                        isLoading = state.busy == "delete_left",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
    // The three steps, in order (web AttendanceDevices.tsx:1382-1478).
    item {
        StepCard(1, "Get the device's list", "${state.users.size} user(s) on the device. Fetch, wait a minute, then refresh.", state.users.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(
                    text = "Fetch Users", onClick = { viewModel.queue("pull_users") },
                    isLoading = state.busy == "pull_users", compact = true,
                )
                SecondaryButton(text = "Refresh", onClick = viewModel::loadUsers, compact = true)
            }
        }
    }
    item {
        StepCard(2, "Give codes", "$noCode employee(s) without a code", noCode == 0) {
            PrimaryButton(
                text = "Auto Code ($noCode)", onClick = viewModel::autoMap,
                enabled = noCode > 0, isLoading = state.busy == "auto_map", compact = true,
            )
        }
    }
    item {
        StepCard(3, "Send to the device", "$software not on the device yet. Then take each face on the terminal.", state.users.isNotEmpty() && software == 0) {
            PrimaryButton(
                text = "Send ($software)", onClick = { viewModel.queue("send_missing") },
                enabled = software > 0, isLoading = state.busy == "send_missing", compact = true,
            )
        }
    }
    item {
        if (!state.showManual) {
            SecondaryButton(text = "+ Map one by hand", onClick = { viewModel.showManual() }, compact = true)
        } else {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.editingMapping?.let {
                        Text(
                            "Editing code ${it.jStr("device_employee_code")} — the punches it already sent will move to the employee chosen above, and their days will be rebuilt.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.appColors.warning,
                        )
                    }
                    FieldFrame(label = "Device Code") {
                        FieldTextInput(value = state.manualCode, onValueChange = viewModel::onManualCode, placeholder = "The id typed on the terminal")
                    }
                    SearchableSelectDropdown(
                        selected = state.manualEmployee,
                        onSelected = viewModel::onManualEmployee,
                        search = viewModel::searchEmployees,
                        label = "Employee",
                        placeholder = "Search employee",
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryButton(
                            text = if (state.editingMapping != null) "Update" else "Map",
                            onClick = viewModel::saveManual,
                            isLoading = state.busy == "manual",
                            modifier = Modifier.weight(1f),
                        )
                        SecondaryButton(text = "Cancel", onClick = viewModel::cancelManual, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
    item {
        FieldFrame(label = "Search") {
            FieldTextInput(value = state.memberSearch, onValueChange = viewModel::onSearch, placeholder = "Code, employee or name on device")
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MEMBER_FILTERS.forEach { (key, label) ->
                val count = state.count(key)
                // left / removing / no face show only when there are any (web :1553).
                if (key in listOf("left", "removing", "noface") && count == 0) return@forEach
                // Face taken shows once the device has said anything about faces.
                if (key == "face" && count == 0 && state.count("noface") == 0) return@forEach
                val chosen = state.memberFilter == key
                if (chosen) PrimaryButton(text = "$label ($count)", onClick = { viewModel.onFilter(key) }, compact = true)
                else SecondaryButton(text = "$label ($count)", onClick = { viewModel.onFilter(key) }, compact = true)
            }
        }
    }
    val visible = state.visibleMembers
    if (visible.isEmpty()) item { Muted("Nothing matches") }
    items(visible, key = { m -> (m.mapping?.let { "m${m.code}" } ?: m.pending?.let { "e${it.jStr("employee_id")}" } ?: "d${m.code}") }) { m ->
        MemberRow(m, state, viewModel)
    }
}

@Composable
private fun StepCard(no: Int, title: String, hint: String, done: Boolean, action: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusChip(if (done) "✓" else no.toString(), tone = if (done) StatusTone.Success else StatusTone.Primary, compact = true)
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = AppFontWeight.SemiBold)
            }
            Muted(hint)
            action()
        }
    }
}

@Composable
private fun MemberRow(m: DeviceMember, state: AttendanceDevicesUiState, viewModel: AttendanceDevicesViewModel) {
    val (label, tone) = when (m.status) {
        "both" -> "On both" to StatusTone.Success
        "software" -> "Not on device" to StatusTone.Warning
        "nocode" -> (if (m.pending?.jInt("kept_off") == 1) "Unmapped — kept off this device" else "No code") to StatusTone.Neutral
        "left" -> "Left, still on device" to StatusTone.Danger
        "removing" -> "Removing…" to StatusTone.Neutral
        else -> "Not mapped" to StatusTone.Danger
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(m.employeeName.ifBlank { "—" }, style = MaterialTheme.typography.bodyMedium)
                    Muted(
                        listOfNotNull(
                            if (m.status != "nocode") "Code ${m.code}" else null,
                            m.user?.jStr("name")?.takeIf { it.isNotBlank() }?.let { "On device: $it" },
                            m.user?.jStr("card_no")?.takeIf { it.isNotBlank() }?.let { "Card $it" },
                            when (m.hasFace) { 1 -> "Face taken"; 0 -> "No face yet"; else -> null }.takeIf { m.user != null },
                        ).joinToString(" · "),
                    )
                }
                StatusChip(label, tone = tone, compact = true)
            }
            if (m.status == "nocode") {
                val employeeId = m.pending?.jStr("employee_id").orEmpty()
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.width(120.dp)) {
                        Row {
                            FieldTextInput(
                                value = state.rowCodes[employeeId] ?: m.code,
                                onValueChange = { viewModel.onRowCode(employeeId, it) },
                                placeholder = "Code",
                            )
                        }
                    }
                    PrimaryButton(
                        text = "Map", onClick = { m.pending?.let(viewModel::mapRow) },
                        isLoading = state.busy == "map_$employeeId", compact = true,
                    )
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                when (m.status) {
                    "left" -> PrimaryButton(text = "Remove", onClick = { viewModel.queue("delete_user", m.code) }, compact = true)
                    "software" -> PrimaryButton(text = "Send", onClick = { viewModel.queue("send_user", m.code) }, compact = true)
                    "device" -> PrimaryButton(text = "Map", onClick = { viewModel.showManual(m.code) }, compact = true)
                    else -> Unit
                }
                m.mapping?.let { mapping ->
                    SecondaryButton(text = "Edit", onClick = { viewModel.startEditMapping(mapping) }, compact = true)
                    SecondaryButton(text = "Copy", onClick = { viewModel.copyMapping(mapping) }, compact = true)
                    if (m.status == "both") SecondaryButton(text = "Send again", onClick = { viewModel.queue("send_user", m.code) }, compact = true)
                    SecondaryButton(text = "Unmap", onClick = { viewModel.removeMapping(mapping) }, compact = true)
                }
                if (m.status == "both" || m.status == "device") {
                    SecondaryButton(text = "Delete on Device", onClick = { viewModel.queue("delete_user", m.code) }, compact = true)
                }
            }
        }
    }
}

// ---- A device's Punches tab -------------------------------------------------

private fun androidx.compose.foundation.lazy.LazyListScope.punchesTab(
    state: AttendanceDevicesUiState,
    viewModel: AttendanceDevicesViewModel,
    context: Context,
) {
    item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HrmDateField(label = "From", value = state.punchFrom, context = context, onSelected = viewModel::onPunchFrom, modifier = Modifier.weight(1f))
            HrmDateField(label = "To", value = state.punchTo, context = context, onSelected = viewModel::onPunchTo, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton(text = "Load", onClick = viewModel::loadPunches, modifier = Modifier.weight(1f))
            PrimaryButton(
                text = "Sync Clock", onClick = { viewModel.queue("sync_clock") },
                isLoading = state.busy == "sync_clock", modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton(
                text = "Pull Punches", onClick = { viewModel.queue("pull") },
                isLoading = state.busy == "pull", modifier = Modifier.weight(1f),
            )
            PrimaryButton(
                text = "Rebuild Days", onClick = viewModel::rebuildDays,
                isLoading = state.busy == "rebuild", modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(6.dp))
        Muted(
            "The terminal cannot be reached directly — a command waits here until it next calls in, then takes effect. " +
                "Pull Punches asks it to re-send the records it is holding for the dates above.",
        )
    }
    if (state.punches.isEmpty() && !state.isLoading) item { Muted("No punches from this device in that range") }
    items(state.punches.withIndex().toList(), key = { (i, p) -> p.jStr("id").ifBlank { "p$i" } }) { (i, p) ->
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${i + 1}. " + p.jStr("employee_name").ifBlank { "Unmatched" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (p.jStr("employee_name").isBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Muted("Code ${p.jStr("device_employee_code")}")
                }
                Muted(
                    "Device Time ${stamp(p.jStr("punch_at"))} · Received ${stamp(p.jStr("received_at"))}" +
                        p.jStr("verify_mode").takeIf { it.isNotBlank() }?.let { " · Verify $it" }.orEmpty(),
                )
            }
        }
    }
    item {
        Spacer(Modifier.height(6.dp))
        Text("Command History", style = MaterialTheme.typography.bodyMedium, fontWeight = AppFontWeight.SemiBold)
        if (state.commands.isEmpty()) Muted("Nothing has been asked of this device yet")
    }
    items(state.commands.withIndex().toList(), key = { (i, c) -> "c" + c.jStr("id").ifBlank { i.toString() } }) { (_, c) ->
        val status = c.jStr("status")
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(c.jStr("action"), style = MaterialTheme.typography.bodyMedium, fontWeight = AppFontWeight.SemiBold, modifier = Modifier.weight(1f))
                    StatusChip(
                        status,
                        tone = when (status) {
                            "done" -> StatusTone.Success
                            "failed" -> StatusTone.Danger
                            "sent" -> StatusTone.Warning
                            else -> StatusTone.Neutral
                        },
                        compact = true,
                    )
                }
                if (c.jStr("command").isNotBlank()) Muted(c.jStr("command"))
                Muted("Sent ${stamp(c.jStr("sent_at"))} · Answered ${stamp(c.jStr("acked_at"))}")
            }
        }
    }
}

// ---- Analytics tab ----------------------------------------------------------

private fun androidx.compose.foundation.lazy.LazyListScope.analyticsTab(
    state: AttendanceDevicesUiState,
    viewModel: AttendanceDevicesViewModel,
) {
    val data = state.analytics
    val s = data?.jObj("summary")
    val devices = data?.jObjs("devices").orEmpty()
    item {
        BranchPicker(state, viewModel)
        Spacer(Modifier.height(6.dp))
        Muted("\"On device\" counts come from each device's last fetched list.")
    }
    if (s != null) {
        item {
            val tiles = listOf(
                "Devices online" to "${s.jInt("online") ?: 0} / ${s.jInt("devices") ?: 0}",
                "Active employees" to "${s.jInt("active_employees") ?: 0}",
                "Punched today" to "${s.jInt("present_today") ?: 0} / ${s.jInt("active_employees") ?: 0}",
                "To send" to "${s.jInt("to_send") ?: 0}",
                "No code" to "${s.jInt("no_code") ?: 0}",
                "Left, still on device" to "${s.jInt("left_on_device") ?: 0}",
                "Face not taken" to "${s.jInt("no_face") ?: 0}",
                "Punches with no owner" to "${s.jInt("unmatched_punches") ?: 0}",
                "Failed (7 days)" to "${s.jInt("failed_7d") ?: 0}",
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tiles.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { (label, value) ->
                            Card(Modifier.weight(1f)) {
                                Column(Modifier.padding(8.dp)) {
                                    Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = AppFontWeight.SemiBold)
                                    Muted(label)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    // Things to do, worst first; each opens the device it is about (web :86-115).
    val todo = buildList {
        devices.forEach { d ->
            val name = d.jStr("device_name")
            val id = d.jStr("device_id")
            if ((d.jInt("status") ?: 0) == 1 && d.jBool("is_offline")) {
                val ago = d.jLong("minutes_since_seen")?.let { duration(it) + " ago" } ?: "never"
                add(id to "$name has not called in since $ago — check its power and network.")
            }
            (d.jInt("left_on_device") ?: 0).takeIf { it > 0 }?.let { add(id to "$it employee(s) who left are still on $name.") }
            d.jNumOrNull("clock_skew_minutes")?.takeIf { kotlin.math.abs(it) >= 5 }?.let { m ->
                val skew = if (m > 0) "${m.toInt()} min behind" else "${(-m).toInt()} min ahead"
                add(id to "$name's clock is $skew — open it and press Sync Clock on the Punches tab.")
            }
            (d.jInt("no_face") ?: 0).takeIf { it > 0 }?.let {
                add(id to "$it employee(s) on $name have no face yet — they cannot punch until it is taken on the terminal.")
            }
            (d.jInt("unmatched_punches") ?: 0).takeIf { it > 0 }?.let {
                add(id to "$it punch(es) from ${d.jInt("unmatched_codes") ?: 0} code(s) on $name belong to nobody — map those codes.")
            }
            (d.jInt("failed_7d") ?: 0).takeIf { it > 0 }?.let { add(id to "$it command(s) failed on $name in the last 7 days.") }
            if (!d.jBool("fetched")) add(id to "$name's user list was never fetched — figures for it are unknown.")
        }
        if (s != null && ((s.jInt("to_send") ?: 0) > 0 || (s.jInt("no_code") ?: 0) > 0)) {
            add("" to "${s.jInt("to_send") ?: 0} to send and ${s.jInt("no_code") ?: 0} without a code across the devices.")
        }
    }
    item {
        Text("To do", style = MaterialTheme.typography.bodyMedium, fontWeight = AppFontWeight.SemiBold)
        if (data != null && todo.isEmpty()) Muted("Nothing to do — every device is up to date.")
    }
    items(todo.withIndex().toList(), key = { (i, _) -> "t$i" }) { (_, item) ->
        val (deviceId, text) = item
        // A device's line opens it; the "to send" line goes to the Devices tab's send-to-every-device card (web :277-283).
        Card(
            Modifier.fillMaxWidth().clickable { if (deviceId.isNotBlank()) viewModel.openDeviceById(deviceId) else viewModel.onTab(0) },
        ) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                Text(
                    if (deviceId.isNotBlank()) "Open" else "Send to every device",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
    items(devices, key = { "a" + it.jStr("device_id") }) { d ->
        val on = (d.jInt("status") ?: 0) == 1
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(d.jStr("device_name"), style = MaterialTheme.typography.bodyMedium, fontWeight = AppFontWeight.SemiBold)
                        Muted(d.jStr("branch_name"))
                    }
                    StatusChip(
                        if (!on) "Switched off" else if (d.jBool("is_offline")) "Offline" else "Online",
                        tone = if (!on) StatusTone.Neutral else if (d.jBool("is_offline")) StatusTone.Danger else StatusTone.Success,
                        compact = true,
                    )
                }
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Muted(
                    "On device ${if (d.jBool("fetched")) (d.jInt("on_device") ?: 0).toString() else "—"} · " +
                        "To send ${d.jInt("to_send") ?: 0} · No code ${d.jInt("no_code") ?: 0} · " +
                        "Punches today ${d.jInt("punches_today") ?: 0} · Queued ${d.jInt("queued_commands") ?: 0} · " +
                        "Failed (7 days) ${d.jInt("failed_7d") ?: 0}",
                )
            }
        }
    }
    if (data == null) return
    // Charts (web AttendanceDeviceAnalytics.tsx:117-157, 353-382).
    item {
        val palette = MaterialTheme.brand.chartSeries
        val daily = data.jObj("daily")
        val days = daily?.jArr("days")?.mapNotNull { it.takeIf { e -> e.isJsonPrimitive }?.asString }.orEmpty()
        // "2026-12-24" -> "24/12", as the web's axis.
        val labels = days.map { d -> d.drop(5).split("-").reversed().joinToString("/") }
        val lines = daily?.jObjs("series").orEmpty().mapIndexed { i, x ->
            ChartLine(x.jStr("device_name"), palette[i % palette.size], x.jArr("data").map { it.asIntOr0() })
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Punches, last 14 days", style = MaterialTheme.typography.bodyMedium, fontWeight = AppFontWeight.SemiBold)
                SmoothLineChart(labels, lines)
            }
        }
    }
    item {
        val c7 = data.jObj("commands_7d")
        val done = c7?.jInt("done") ?: 0
        val pending = c7?.jInt("pending") ?: 0
        val failed = c7?.jInt("failed") ?: 0
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Commands, last 7 days", style = MaterialTheme.typography.bodyMedium, fontWeight = AppFontWeight.SemiBold)
                if (done + pending + failed == 0) {
                    Muted("No commands this week")
                } else {
                    CommandDonut(
                        listOf(
                            Triple("Done", MaterialTheme.appColors.success, done),
                            Triple("Waiting", MaterialTheme.appColors.warning, pending),
                            Triple("Failed", MaterialTheme.appColors.danger, failed),
                        ),
                        totalLabel = "Total",
                    )
                }
            }
        }
    }
    val today = data.jObj("today") ?: return
    item {
        val palette = MaterialTheme.brand.chartSeries
        val hourly = today.jArr("hourly").map { it.asIntOr0() }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Today's punches by hour", style = MaterialTheme.typography.bodyMedium, fontWeight = AppFontWeight.SemiBold)
                SmoothLineChart(
                    labels = (0 until 24).map { it.toString().padStart(2, '0') },
                    lines = listOf(ChartLine("Punches today", palette[0], List(24) { hourly.getOrElse(it) { 0 } })),
                    height = 160.dp,
                )
            }
        }
    }
    // Today: present against active, and who has not punched yet (web :383-437).
    val present = today.jInt("present") ?: 0
    val active = today.jInt("active") ?: 0
    val absent = today.jObjs("absent")
    item {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Today", style = MaterialTheme.typography.bodyMedium, fontWeight = AppFontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Muted("$present / $active")
                }
                PresentBar(present, active)
                if (absent.isEmpty()) {
                    Text("Everyone has punched today.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.success)
                } else {
                    Text(
                        if (state.showAbsent) "Hide the list" else "Not punched yet (${active - present})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { viewModel.toggleAbsent() },
                    )
                }
            }
        }
    }
    if (state.showAbsent && absent.isNotEmpty()) {
        items(absent, key = { "ab" + it.jStr("id") }) { e ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(e.jStr("name"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                (e.jInt("serial") ?: 0).takeIf { it > 0 }?.let { Muted("#$it") }
            }
            HorizontalDivider(Modifier.padding(top = 4.dp))
        }
    }
}

private fun com.google.gson.JsonElement.asIntOr0(): Int =
    if (isJsonPrimitive && asJsonPrimitive.isNumber) asInt else (if (isJsonPrimitive) asString.toIntOrNull() ?: 0 else 0)

// ---- Device Settings tab (web AttendanceDevices.tsx:994-1097) -----------------

private fun androidx.compose.foundation.lazy.LazyListScope.settingsTab(
    state: AttendanceDevicesUiState,
    viewModel: AttendanceDevicesViewModel,
) {
    item {
        BranchPicker(state, viewModel)
        Spacer(Modifier.height(6.dp))
        Muted(
            "These apply to the branch chosen above. Leave the branch on “All Branches” to set them for the whole company; " +
                "a branch with no answer of its own follows the company.",
        )
    }
    item {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val choices = listOf(SelectorOption("1", "Yes — approve as they land"), SelectorOption("0", "No — wait for an admin"))
                AppSelectDropdown(
                    label = "Auto-approve device punches",
                    options = choices,
                    selected = choices.first { it.id == if (state.settings.autoApprove) "1" else "0" },
                    onSelected = { viewModel.onAutoApprove(it.id == "1") },
                )
                Muted(
                    "On: a punch is approved the moment the terminal sends it, carrying its real status (present / late / half day). " +
                        "Off: every device row waits in the Attendance Register for an admin, as it does now.",
                )
            }
        }
    }
    // Web 53a4fd00: a day with an In and no Out waits for approval once its shift is over.
    item {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val choices = listOf(SelectorOption("1", "Yes — hold it as Pending"), SelectorOption("0", "No — paid as Present"))
                AppSelectDropdown(
                    label = "No Out needs approval",
                    options = choices,
                    selected = choices.first { it.id == if (state.settings.missingOutApproval) "1" else "0" },
                    onSelected = { viewModel.onMissingOutApproval(it.id == "1") },
                )
                Muted(
                    "On: a machine-approved day with an In and no Out goes back to Pending two hours after its shift ends, and payroll " +
                        "does not count it until someone approves or corrects it. Off: the day stays Present and is paid in full, as before.",
                )
            }
        }
    }
    item {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FieldFrame(label = "Keep punches for (days)") {
                    FieldTextInput(value = state.retentionText, onValueChange = viewModel::onRetention, placeholder = "0")
                }
                Muted(
                    "0 = keep every punch forever. The attendance rows are never deleted — only the raw log expires, in a nightly job. " +
                        "A punch log is the evidence behind a day’s pay; set this only when the branch has decided how long it is worth keeping.",
                )
            }
        }
    }
    item {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FieldFrame(label = "Commands per call") {
                    FieldTextInput(value = state.perCallText, onValueChange = viewModel::onPerCall, placeholder = "10")
                }
                Muted(
                    "How many waiting commands a device takes each time it calls in (about every 10 seconds). 10 is safe; " +
                        "raise it (up to 100) to send hundreds of employees faster. If a device cannot take that many it simply " +
                        "gets the rest again five minutes later — nothing is lost, only time.",
                )
            }
        }
    }
    item {
        PrimaryButton(
            text = "Save Settings",
            onClick = viewModel::saveSettings,
            isLoading = state.busy == "settings",
            enabled = state.busy.isBlank(),
            modifier = Modifier.fillMaxWidth(),
        )
    }
    // The two the pilot deliberately does not do, said plainly (web :1069-1087).
    item {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Enrollment from the server", style = MaterialTheme.typography.bodyMedium, fontWeight = AppFontWeight.SemiBold)
                Muted(
                    "Not built, on purpose. Faces are enrolled on the terminal itself, and no face template or photo is ever stored on " +
                        "this server — when Fetch Users asks which users have a face, only that yes/no is kept and the rest is discarded. " +
                        "Pushing templates from here would change that, and the law on biometric data.",
                )
            }
        }
    }
    item {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("The same employee on several terminals", style = MaterialTheme.typography.bodyMedium, fontWeight = AppFontWeight.SemiBold)
                Muted(
                    "A code and its employee can be copied to the branch’s other devices from the employee list (Copy on each row). " +
                        "Each terminal still has to enrol the face itself — templates are never moved between devices through this server.",
                )
            }
        }
    }
}
