package com.example.cashbookbd.ui.hrm

import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.components.showDatePicker
import com.example.cashbookbd.ui.reports.model.SimpleDate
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.MaterialTheme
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
import com.example.cashbookbd.data.repository.HrmAttendanceRepository
import com.example.cashbookbd.data.repository.HrmRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.FieldFrame
import com.example.cashbookbd.ui.components.FieldTextInput
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.AppStepBar
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.example.cashbookbd.ui.hrm.model.EmployeeSettings
import com.example.cashbookbd.ui.hrm.model.HrmOption
import com.example.cashbookbd.ui.reports.PickerField
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

// Static choice lists, mirroring the web form's DataConstant values.
private val STATUS_OPTIONS = listOf(
    SelectorOption("1", "Active"),
    SelectorOption("0", "Inactive"),
    SelectorOption("2", "Pending"),
)
/**
 * The grade's salary structure, when it prices this employee: a grade with a
 * structure, on a branch paid by pay heads (web EmployeeEdit.tsx). Then the
 * form's own pay boxes are not used and are hidden; "No grade" brings them back.
 */
private val EmployeeFormUiState.gradeStructureId: String?
    get() {
        val grade = selectedGrade?.id?.takeIf { it.isNotBlank() } ?: return null
        val branch = selectedBranch?.id ?: return null
        if (branch !in gradeRule.payheadBranchIds) return null
        return gradeRule.structureByGrade[grade]
    }

private val EMPLOYMENT_TYPES = listOf(
    SelectorOption("monthly", "Monthly Employee"),
    SelectorOption("daily", "Daily Labour"),
    SelectorOption("shifting", "Shift Based Employee"),
)
private val PAYABLE_OPTIONS = listOf(
    SelectorOption("1", "Payable"),
    SelectorOption("0", "Not Payable"),
)
private val YES_NO_OPTIONS = listOf(
    SelectorOption("0", "No"),
    SelectorOption("1", "Yes"),
)

/** The web's blood groups, with no group as the first choice (web EmployeePhotoField.tsx:11-17). */
private val BLOOD_GROUPS = listOf("A+", "A-", "B+", "B-", "O+", "O-", "AB+", "AB-").map { SelectorOption(it, it) }

/** The web form's three steps; each one is saved on its own (owner, 4 Dec 2026). */
private val EMPLOYEE_STEPS = listOf("Personal Information", "Employment & Attendance", "Salary & Payroll")

data class EmployeeFormUiState(
    /** Null while adding; the raw list-row id while editing. */
    val employeeId: String? = null,
    val isLoading: Boolean = false,
    val loadError: String? = null,

    val settings: EmployeeSettings? = null,
    val shifts: List<HrmOption> = emptyList(),
    val policies: List<HrmOption> = emptyList(),

    // Personal
    val name: String = "",
    val fatherName: String = "",
    val mobile: String = "",
    val nid: String = "",
    val dateOfBirth: String = "",
    val selectedSex: SelectorOption? = null,
    val qualification: String = "",
    val presentAddress: String = "",
    val permanentAddress: String = "",
    val cardNo: String = "",
    val selectedBloodGroup: SelectorOption? = null,
    /** The photo on file (served path), and one just picked to upload on save. */
    val photoPath: String = "",
    val photoUri: android.net.Uri? = null,
    val photoName: String? = null,
    /** False only while editing and the extra fields above could not be read. */
    val extrasLoaded: Boolean = employeeId == null,

    // Job
    val selectedBranch: SelectorOption? = null,
    val selectedDesignation: SelectorOption? = null,
    val employeeSerial: String = "",
    val joiningDate: String = "",
    val selectedStatus: SelectorOption = STATUS_OPTIONS.first(),
    val selectedEmploymentType: SelectorOption = EMPLOYMENT_TYPES.first(),
    // Optional: an employee may sit in no department and no grade (web EmployeeEdit.tsx:445-476).
    val departments: List<HrmOption> = emptyList(),
    val grades: List<HrmOption> = emptyList(),
    val selectedDepartment: SelectorOption? = null,
    val selectedGrade: SelectorOption? = null,
    /** Grade -> structure, and the pay-head branches (web EmployeeEdit gradeStructureId). */
    val gradeRule: com.example.cashbookbd.data.repository.GradePayRule = com.example.cashbookbd.data.repository.GradePayRule(),
    /** The saved name and card, for the title (web: beside "Employee Edit"). */
    val titleName: String = "",
    /** "Show in Attendance Register" (web manual_attendance, default Yes). */
    val selectedManualAttendance: SelectorOption = YES_NO_OPTIONS.last(),

    // Salary
    val basicSalary: String = "",
    val houseRent: String = "",
    val medical: String = "",
    val othersAllowance: String = "",
    val loanDeduction: String = "",
    val othersDeduction: String = "",
    val selectedPayable: SelectorOption = PAYABLE_OPTIONS.first(),

    // Attendance / overtime
    val selectedPolicy: SelectorOption? = null,
    val selectedShift: SelectorOption? = null,
    val selectedOvertimeEligible: SelectorOption = YES_NO_OPTIONS.first(),
    val dailyWage: String = "",
    val otRate: String = "",
    val standardWorkMinutes: String = "480",

    /** Which of [EMPLOYEE_STEPS] is on screen. */
    val currentStep: Int = 0,
    /**
     * The employee the steps save into: the edited one, or -- when adding --
     * the one step 1 created. Null until then; steps 2 and 3 wait for it.
     */
    val savedId: String? = employeeId,
    /** "Saved. Next step." after a step's save; cleared on the next action. */
    val stepNotice: String? = null,

    val isSaving: Boolean = false,
    val saveError: String? = null,
    /** Set on success; the screen posts it back to the list and pops. */
    val savedMessage: String? = null,

    val sessionExpired: Boolean = false,
) {
    val isEdit: Boolean get() = employeeId != null

    val isLastStep: Boolean get() = currentStep == EMPLOYEE_STEPS.lastIndex
}

class EmployeeFormViewModel(
    private val employeeId: String?,
    private val hrmRepository: HrmRepository,
    private val attendanceRepository: HrmAttendanceRepository,
    private val appContext: Context,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        EmployeeFormUiState(employeeId = employeeId, isLoading = true),
    )
    val uiState: StateFlow<EmployeeFormUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            // Lookups first, so an edit can resolve its selections against them.
            val settings = hrmRepository.getEmployeeSettings()
            if (settings is Resource.Error) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        loadError = settings.message,
                        sessionExpired = it.sessionExpired || settings.isUnauthorized,
                    )
                }
                return@launch
            }
            val bundle = (settings as Resource.Success).data
            val shifts = (hrmRepository.getShiftOptions() as? Resource.Success)?.data.orEmpty()
            val policies = (hrmRepository.getPolicyOptions() as? Resource.Success)?.data.orEmpty()
            val (departments, grades) = (attendanceRepository.departmentsAndGrades() as? Resource.Success)?.data
                ?: (emptyList<com.example.cashbookbd.data.repository.IdName>() to emptyList())
            val gradeRule = (attendanceRepository.gradePayRule() as? Resource.Success)?.data
                ?: com.example.cashbookbd.data.repository.GradePayRule()
            _uiState.update {
                it.copy(
                    settings = bundle,
                    shifts = shifts,
                    policies = policies,
                    departments = departments.map { d -> HrmOption(d.id, d.name) },
                    grades = grades.map { g -> HrmOption(g.id, g.name) },
                    gradeRule = gradeRule,
                )
            }

            if (employeeId == null) {
                // As on the web, the branch starts filled: step 1 already saves
                // the employee, and a branch is part of that row.
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        selectedBranch = it.selectedBranch
                            ?: bundle.branches.firstOrNull()?.let { b -> SelectorOption(b.id, b.name) },
                        // Male to start with, as on the web (its sex '1').
                        selectedSex = it.selectedSex
                            ?: (bundle.sexes.firstOrNull { s -> s.name.trim().equals("Male", ignoreCase = true) }
                                ?: bundle.sexes.firstOrNull { s -> s.id == "1" })
                                ?.let { s -> SelectorOption(s.id, s.name) },
                    )
                }
                return@launch
            }

            // Card, blood group, department, grade, register and photo (web
            // EmployeeEdit.tsx:170-200), read before the form opens. If they
            // cannot be read the save leaves them out, so nothing on file is blanked.
            val extras = (attendanceRepository.employeeExtras(employeeId) as? Resource.Success)?.data
            when (val employee = hrmRepository.getEmployee(employeeId)) {
                is Resource.Success -> {
                    val detail = employee.data
                    fun pick(options: List<HrmOption>, id: String): SelectorOption? =
                        options.firstOrNull { it.id == id }?.let { SelectorOption(it.id, it.name) }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            name = detail.name,
                            titleName = detail.name,
                            fatherName = detail.fatherName,
                            mobile = detail.mobile,
                            nid = detail.nid,
                            dateOfBirth = toDisplayDate(detail.dateOfBirth),
                            selectedSex = pick(bundle.sexes, detail.sexId),
                            qualification = detail.qualification,
                            presentAddress = detail.presentAddress,
                            permanentAddress = detail.permanentAddress,
                            // The employee's branch may not be in this user's own
                            // branch list — keep it selectable anyway so an update
                            // can't silently move (or blank) the employee's project.
                            selectedBranch = pick(bundle.branches, detail.projectId)
                                ?: detail.projectId.takeIf { id -> id.isNotBlank() }?.let { id ->
                                    SelectorOption(id, detail.branchName.ifBlank { "Branch #$id" })
                                },
                            selectedDesignation = pick(bundle.designations, detail.designationId),
                            employeeSerial = detail.employeeSerial,
                            joiningDate = toDisplayDate(detail.joiningDate),
                            selectedStatus = STATUS_OPTIONS.firstOrNull { s -> s.id == detail.status }
                                ?: STATUS_OPTIONS.first(),
                            selectedEmploymentType = EMPLOYMENT_TYPES
                                .firstOrNull { t -> t.id == detail.employmentType }
                                ?: EMPLOYMENT_TYPES.first(),
                            basicSalary = detail.basicSalary,
                            houseRent = detail.houseRent,
                            medical = detail.medicalAllowance,
                            othersAllowance = detail.othersAllowance,
                            loanDeduction = detail.loanDeduction,
                            othersDeduction = detail.othersDeduction,
                            selectedPayable = PAYABLE_OPTIONS
                                .firstOrNull { p -> p.id == detail.salaryPayable }
                                ?: PAYABLE_OPTIONS.first(),
                            selectedPolicy = pick(policies, detail.attendancePolicyId),
                            selectedShift = pick(shifts, detail.defaultShiftId),
                            selectedOvertimeEligible = YES_NO_OPTIONS
                                .firstOrNull { o -> o.id == detail.overtimeEligible }
                                ?: YES_NO_OPTIONS.first(),
                            dailyWage = detail.dailyWage,
                            otRate = detail.otRate,
                            standardWorkMinutes = detail.standardWorkMinutes.ifBlank { "480" },
                        )
                    }
                    extras?.let { x ->
                        _uiState.update {
                            it.copy(
                                extrasLoaded = true,
                                cardNo = x.cardNo,
                                titleName = listOf(it.titleName, x.cardNo.takeIf { c -> c.isNotBlank() }?.let { c -> "($c)" })
                                    .filterNotNull().filter { t -> t.isNotBlank() }.joinToString(" "),
                                selectedBloodGroup = BLOOD_GROUPS.firstOrNull { b -> b.id == x.bloodGroup },
                                selectedDepartment = it.departments.firstOrNull { d -> d.id == x.departmentId }
                                    ?.let { d -> SelectorOption(d.id, d.name) },
                                selectedGrade = it.grades.firstOrNull { g -> g.id == x.gradeId }
                                    ?.let { g -> SelectorOption(g.id, g.name) },
                                selectedManualAttendance = YES_NO_OPTIONS.firstOrNull { o -> o.id == x.manualAttendance }
                                    ?: YES_NO_OPTIONS.last(),
                                photoPath = x.photoPath,
                            )
                        }
                    }
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        loadError = employee.message,
                        sessionExpired = it.sessionExpired || employee.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    /** "2001-02-13" (DB) or "13/02/2001" (already display) → "13/02/2001". */
    private fun toDisplayDate(raw: String): String {
        val trimmed = raw.trim()
        Regex("""^(\d{4})-(\d{2})-(\d{2})""").find(trimmed)?.let { match ->
            val (year, month, day) = match.destructured
            return "$day/$month/$year"
        }
        return if (Regex("""^\d{2}/\d{2}/\d{4}$""").matches(trimmed)) trimmed else ""
    }

    // Plain field setters.
    fun set(transform: (EmployeeFormUiState) -> EmployeeFormUiState) = _uiState.update(transform)

    /** What one step must have before it is saved, or null. */
    private fun stepProblem(state: EmployeeFormUiState, index: Int): String? = when (index) {
        0 -> when {
            state.name.isBlank() -> "Please enter name"
            state.fatherName.isBlank() -> "Please enter father name"
            state.mobile.isBlank() -> "Please enter mobile number"
            state.dateOfBirth.isBlank() -> "Please enter date of birth"
            // On step 1 because the employee row cannot be made without it.
            state.joiningDate.isBlank() -> "Please enter date of joining"
            state.selectedSex == null -> "Please select gender"
            state.selectedBranch == null -> "Please select branch"
            else -> null
        }
        1 -> if (state.selectedDesignation == null) "Please select designation" else null
        else -> null
    }

    /** Steps 2 and 3 have no employee to belong to until step 1 is saved. */
    fun goToStep(index: Int) {
        val state = _uiState.value
        if (state.isSaving || index !in EMPLOYEE_STEPS.indices) return
        if (index > 0 && state.savedId == null) {
            _uiState.update { it.copy(saveError = "Save Personal Information first.", stepNotice = null) }
            return
        }
        _uiState.update { it.copy(currentStep = index, saveError = null, stepNotice = null) }
    }

    fun back() = goToStep(_uiState.value.currentStep - 1)

    /**
     * Saves the step on screen, then moves on. Step 1 of a new employee creates
     * it; every other save updates it -- always with the whole form, as the
     * update endpoint rewrites every column it is given. The last step leaves.
     */
    fun saveStep() {
        val state = _uiState.value
        if (state.isSaving) return
        // The last step answers for all three: nothing half-checked is finished.
        val upTo = if (state.isLastStep) EMPLOYEE_STEPS.lastIndex else state.currentStep
        for (index in 0..upTo) {
            stepProblem(state, index)?.let { problem ->
                _uiState.update { it.copy(currentStep = index, saveError = problem, stepNotice = null) }
                return
            }
        }
        val branch = state.selectedBranch ?: return
        val sex = state.selectedSex ?: return

        _uiState.update { it.copy(isSaving = true, saveError = null, stepNotice = null) }
        viewModelScope.launch {
            fun String.orZero(): String = trim().ifBlank { "0" }
            val payload = JsonObject().apply {
                addProperty("name", state.name.trim())
                addProperty("father_name", state.fatherName.trim())
                addProperty("nid", state.nid.trim())
                addProperty("designation", state.selectedDesignation?.id ?: "")
                addProperty("qualification", state.qualification.trim())
                addProperty("date_of_birth", state.dateOfBirth)
                addProperty("joning_dt", state.joiningDate)
                addProperty("present_address", state.presentAddress.trim())
                addProperty("permanent_address", state.permanentAddress.trim())
                addProperty("mobile", state.mobile.trim())
                addProperty("sex", sex.id)
                addProperty("project_id", branch.id.toLongOrNull() ?: 0L)
                addProperty("status", state.selectedStatus.id.toIntOrNull() ?: 1)
                addProperty("basic_salary", state.basicSalary.orZero())
                addProperty("house_rent", state.houseRent.orZero())
                // The store endpoint reads medical_allowance, the update endpoint
                // reads medical — send both so neither call drops the value.
                addProperty("medical_allowance", state.medical.orZero())
                addProperty("medical", state.medical.orZero())
                addProperty("others_allowance", state.othersAllowance.orZero())
                addProperty("loan_deduction", state.loanDeduction.orZero())
                addProperty("others_deduction", state.othersDeduction.orZero())
                addProperty("salary_payable", state.selectedPayable.id)
                addProperty("employment_type", state.selectedEmploymentType.id)
                val policyId = state.selectedPolicy?.id
                if (policyId.isNullOrBlank()) add("attendance_policy_id", JsonNull.INSTANCE)
                else addProperty("attendance_policy_id", policyId)
                val shiftId = state.selectedShift?.id
                if (shiftId.isNullOrBlank()) {
                    add("default_shift_id", JsonNull.INSTANCE)
                    add("attendance_shift_id", JsonNull.INSTANCE)
                } else {
                    addProperty("default_shift_id", shiftId)
                    addProperty("attendance_shift_id", shiftId)
                }
                addProperty("overtime_eligible", state.selectedOvertimeEligible.id.toIntOrNull() ?: 0)
                addProperty("daily_wage", state.dailyWage.orZero())
                addProperty("ot_rate", state.otRate.orZero())
                addProperty("standard_work_minutes", state.standardWorkMinutes.trim().ifBlank { "480" })
                addProperty("employee_serial", state.employeeSerial.orZero())
                // Card No, Blood Group, Department, Grade and "Show in Attendance
                // Register" (web EmployeeCreate.tsx:213-241, EmployeeEdit.tsx:264-274);
                // a blank goes as null. Left out of an edit whose values were never read.
                if (state.extrasLoaded) {
                    fun nullable(key: String, value: String?) {
                        if (value.isNullOrBlank()) add(key, JsonNull.INSTANCE) else addProperty(key, value.trim())
                    }
                    nullable("card_no", state.cardNo)
                    nullable("blood_group", state.selectedBloodGroup?.id)
                    nullable("department_id", state.selectedDepartment?.id)
                    nullable("grade_id", state.selectedGrade?.id)
                    addProperty("manual_attendance", state.selectedManualAttendance.id.toIntOrNull() ?: 1)
                }
            }

            val result: Resource<String> = when (val id = state.savedId) {
                null -> when (val created = hrmRepository.createEmployee(payload)) {
                    is Resource.Success -> {
                        _uiState.update { it.copy(savedId = created.data.second) }
                        Resource.Success(created.data.first)
                    }
                    is Resource.Error -> created
                    Resource.Loading -> Resource.Loading
                }
                else -> hrmRepository.saveEmployee(payload, id)
            }

            // The photo goes up once the employee exists (web EmployeeEdit.tsx:280-287);
            // a failed upload is said, and the saved employee stays saved.
            var photoProblem: String? = null
            val photoUri = state.photoUri
            val photoOwner = _uiState.value.savedId
            if (result is Resource.Success && photoUri != null && photoOwner != null) {
                val part = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.example.cashbookbd.core.UriParts.part(appContext, photoUri, "photo")
                }
                val uploaded = part?.let { attendanceRepository.uploadEmployeePhoto(photoOwner, it) }
                if (uploaded is Resource.Success) {
                    _uiState.update { it.copy(photoUri = null, photoName = null, photoPath = uploaded.data.ifBlank { it.photoPath }) }
                } else {
                    photoProblem = (uploaded as? Resource.Error)?.message?.takeIf { it.isNotBlank() }
                        ?.let { "Employee saved, but the photo could not be uploaded. $it" }
                        ?: "Employee saved, but the photo could not be uploaded."
                }
            }

            when (result) {
                is Resource.Success -> _uiState.update {
                    when {
                        // Stay on the form so the photo can be tried again.
                        photoProblem != null -> it.copy(isSaving = false, saveError = photoProblem)
                        it.isLastStep -> it.copy(isSaving = false, savedMessage = result.data)
                        else -> it.copy(isSaving = false, currentStep = it.currentStep + 1, stepNotice = "Saved. Next step.")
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

    /** A picked photo: JPG, PNG or WEBP of 3 MB or less (web EmployeePhotoField.tsx:19-20, 57-64). */
    fun onPhotoPicked(uri: android.net.Uri) {
        val resolver = appContext.contentResolver
        val type = resolver.getType(uri).orEmpty()
        val size = runCatching {
            resolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
        }.getOrNull() ?: -1L
        if (type !in listOf("image/jpeg", "image/png", "image/webp") || size > 3L * 1024 * 1024) {
            _uiState.update { it.copy(saveError = "Photo must be a JPG, PNG or WEBP image of 3 MB or less.", stepNotice = null) }
            return
        }
        _uiState.update {
            it.copy(
                photoUri = uri,
                photoName = com.example.cashbookbd.core.UriParts.displayName(appContext, uri, "photo"),
                saveError = null,
            )
        }
    }

    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context, employeeId: String?) = viewModelFactory {
            initializer {
                val app = context.applicationContext
                EmployeeFormViewModel(
                    employeeId = employeeId,
                    hrmRepository = ServiceLocator.provideHrmRepository(app),
                    attendanceRepository = HrmAttendanceRepository(ServiceLocator.provideWebApi(app)),
                    appContext = app,
                )
            }
        }
    }
}

/**
 * Add/Edit Employee — the web form's three steps, each saved on its own (owner,
 * 4 Dec 2026). Every save posts the full key set (the update endpoint rewrites
 * every column, so everything the form knows must go back).
 */
@Composable
fun EmployeeFormScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    employeeId: String? = null,
) {
    val context = LocalContext.current
    val viewModel: EmployeeFormViewModel =
        viewModel(factory = EmployeeFormViewModel.provideFactory(context, employeeId))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.sessionExpired) {
        LaunchedEffect(Unit) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    // Success: hand the message to the list below and leave.
    LaunchedEffect(state.savedMessage) {
        val message = state.savedMessage ?: return@LaunchedEffect
        navController.previousBackStackEntry
            ?.savedStateHandle
            ?.set(Routes.CREATED_MESSAGE, message)
        navController.popBackStack()
    }

    AuthenticatedShell(
        // Whose record this is (web: the name beside "Employee Edit").
        title = if (state.isEdit) listOf("Edit Employee", state.titleName).filter { it.isNotBlank() }.joinToString(" · ") else "Add Employee",
        currentRoute = Routes.HRM,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        if (state.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                LoadingState()
            }
            return@AuthenticatedShell
        }
        state.loadError?.let { error ->
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(error, color = MaterialTheme.colorScheme.onBackground)
            }
            return@AuthenticatedShell
        }

        Column(Modifier.fillMaxSize()) {
            AppStepBar(
                steps = EMPLOYEE_STEPS,
                currentStep = state.currentStep,
                onStepClick = viewModel::goToStep,
            )

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
            ) {
                item {
                    when (state.currentStep) {
                        0 -> PersonalStep(state, viewModel, context)
                        1 -> EmploymentStep(state, viewModel)
                        else -> SalaryStep(state, viewModel)
                    }
                }
            }

            StepActions(state, onBack = viewModel::back, onSave = viewModel::saveStep)
        }
    }
}

@Composable
private fun PersonalStep(state: EmployeeFormUiState, viewModel: EmployeeFormViewModel, context: Context) {
    SectionHeader("Personal Information")
    TextRow("Employee Name", state.name, placeholder = "Full name") { value ->
        viewModel.set { it.copy(name = value) }
    }
    TextRow("Father's Name", state.fatherName) { value ->
        viewModel.set { it.copy(fatherName = value) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
        Column(Modifier.weight(1f)) {
            TextRow("Mobile", state.mobile, placeholder = "01XXXXXXXXX") { value ->
                viewModel.set { it.copy(mobile = value) }
            }
        }
        Column(Modifier.weight(1f)) {
            TextRow("NID", state.nid) { value ->
                viewModel.set { it.copy(nid = value) }
            }
        }
    }
    // Card No and Blood Group beside each other, then the photo (web EmployeeEdit.tsx:347-365).
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
        Column(Modifier.weight(1f)) {
            TextRow("Card No", state.cardNo, placeholder = "Enter card no") { value ->
                viewModel.set { it.copy(cardNo = value) }
            }
        }
        Column(Modifier.weight(1f)) {
            StaticDropdownRow(
                "Blood Group",
                listOf(SelectorOption("", "Select blood group")) + BLOOD_GROUPS,
                state.selectedBloodGroup,
            ) { option -> viewModel.set { it.copy(selectedBloodGroup = option.takeIf { o -> o.id.isNotBlank() }) } }
        }
    }
    com.example.cashbookbd.ui.hrm.employee.EmployeePhotoField(
        photoPath = state.photoPath,
        pickedUri = state.photoUri,
        pickedName = state.photoName,
        onPicked = viewModel::onPhotoPicked,
    )
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
        OptionalDateField(
            label = "Date of Birth",
            value = state.dateOfBirth,
            context = context,
            onSelected = { value -> viewModel.set { it.copy(dateOfBirth = value) } },
            modifier = Modifier.weight(1f),
        )
        // Here, not under Job: the employee is saved at the end of this step,
        // and the row cannot be made without it.
        OptionalDateField(
            label = "Joining Date",
            value = state.joiningDate,
            context = context,
            onSelected = { value -> viewModel.set { it.copy(joiningDate = value) } },
            modifier = Modifier.weight(1f),
        )
    }
    Spacer(Modifier.height(12.dp))
    DropdownRow(
        label = "Gender",
        options = state.settings?.sexes.orEmpty(),
        selected = state.selectedSex,
    ) { option -> viewModel.set { it.copy(selectedSex = option) } }
    Spacer(Modifier.height(12.dp))
    TextRow("Qualification", state.qualification) { value ->
        viewModel.set { it.copy(qualification = value) }
    }
    TextRow("Present Address", state.presentAddress) { value ->
        viewModel.set { it.copy(presentAddress = value) }
    }
    TextRow("Permanent Address", state.permanentAddress) { value ->
        viewModel.set { it.copy(permanentAddress = value) }
    }
}

@Composable
private fun EmploymentStep(state: EmployeeFormUiState, viewModel: EmployeeFormViewModel) {
    SectionHeader("Employment & Attendance")
    DropdownRow(
        label = "Project / Branch",
        options = state.settings?.branches.orEmpty(),
        selected = state.selectedBranch,
    ) { option -> viewModel.set { it.copy(selectedBranch = option) } }
    Spacer(Modifier.height(12.dp))
    DropdownRow(
        label = "Designation",
        options = state.settings?.designations.orEmpty(),
        selected = state.selectedDesignation,
    ) { option -> viewModel.set { it.copy(selectedDesignation = option) } }
    Spacer(Modifier.height(12.dp))
    // Optional, so each list starts with its "none" choice (web EmployeeEdit.tsx:445-476).
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
        Column(Modifier.weight(1f)) {
            DropdownRow(
                label = "Department (optional)",
                options = listOf(HrmOption("", "No department")) + state.departments,
                selected = state.selectedDepartment ?: SelectorOption("", "No department"),
            ) { option -> viewModel.set { it.copy(selectedDepartment = option.takeIf { o -> o.id.isNotBlank() }) } }
        }
        Column(Modifier.weight(1f)) {
            DropdownRow(
                label = "Grade (optional)",
                options = listOf(HrmOption("", "No grade")) + state.grades,
                selected = state.selectedGrade ?: SelectorOption("", "No grade"),
            ) { option -> viewModel.set { it.copy(selectedGrade = option.takeIf { o -> o.id.isNotBlank() }) } }
        }
    }
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
        Column(Modifier.weight(1f)) {
            StaticDropdownRow("Status", STATUS_OPTIONS, state.selectedStatus) { option ->
                viewModel.set { it.copy(selectedStatus = option) }
            }
        }
        Column(Modifier.weight(1f)) {
            StaticDropdownRow(
                "Employment Type", EMPLOYMENT_TYPES, state.selectedEmploymentType,
            ) { option -> viewModel.set { it.copy(selectedEmploymentType = option) } }
            if (state.gradeStructureId != null && state.selectedEmploymentType.id == "daily") {
                Warn("This grade pays a monthly salary. A Daily employee is not on the monthly salary sheet.")
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    DropdownRow(
        label = "Attendance Policy (optional)",
        options = state.policies,
        selected = state.selectedPolicy,
    ) { option -> viewModel.set { it.copy(selectedPolicy = option) } }
    Spacer(Modifier.height(12.dp))
    DropdownRow(
        label = "Default Shift (optional)",
        options = state.shifts,
        selected = state.selectedShift,
    ) { option -> viewModel.set { it.copy(selectedShift = option) } }
    Spacer(Modifier.height(12.dp))
    // Off: the employee is left out of the Attendance Register's lists (web EmployeeEdit.tsx:527-535).
    StaticDropdownRow(
        "Show in Attendance Register", YES_NO_OPTIONS, state.selectedManualAttendance,
    ) { option -> viewModel.set { it.copy(selectedManualAttendance = option) } }
    if (state.selectedManualAttendance.id == "0") {
        Warn("\"No\": this employee is left out of the attendance register and the salary sheet.")
    }
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
        Column(Modifier.weight(1f)) {
            StaticDropdownRow(
                "Overtime Eligible", YES_NO_OPTIONS, state.selectedOvertimeEligible,
            ) { option -> viewModel.set { it.copy(selectedOvertimeEligible = option) } }
        }
        Column(Modifier.weight(1f)) {
            TextRow("Std. Work Minutes", state.standardWorkMinutes, spaced = false) { value ->
                viewModel.set { it.copy(standardWorkMinutes = value) }
            }
        }
    }
}

@Composable
private fun SalaryStep(state: EmployeeFormUiState, viewModel: EmployeeFormViewModel) {
    SectionHeader("Salary & Payroll")
    StaticDropdownRow("Salary Payable", PAYABLE_OPTIONS, state.selectedPayable) { option ->
        viewModel.set { it.copy(selectedPayable = option) }
    }
    val gradeStructure = state.gradeStructureId
    if (gradeStructure != null) {
        // The grade prices this employee: its own pay boxes are not used.
        Spacer(Modifier.height(12.dp))
        com.example.cashbookbd.ui.components.Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text(
                    "Salary comes from the grade: ${state.selectedGrade?.label.orEmpty()}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = com.example.cashbookbd.ui.theme.AppFontWeight.SemiBold,
                )
                Text(
                    "Basic, house rent, medical and the other pay heads are taken from this grade's salary structure. Choose \"No grade\" to enter this employee's own salary.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        TextRow("OT Rate", state.otRate, spaced = false) { value ->
            viewModel.set { it.copy(otRate = value) }
        }
        Text(
            "Leave blank to use the grade's overtime rate. A figure here replaces it for this employee only.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
        Column(Modifier.weight(1f)) {
            TextRow("Basic Salary", state.basicSalary, spaced = false) { value ->
                viewModel.set { it.copy(basicSalary = value) }
            }
        }
        Column(Modifier.weight(1f)) {
            TextRow("House Rent", state.houseRent, spaced = false) { value ->
                viewModel.set { it.copy(houseRent = value) }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
        Column(Modifier.weight(1f)) {
            TextRow("Medical Allowance", state.medical, spaced = false) { value ->
                viewModel.set { it.copy(medical = value) }
            }
        }
        Column(Modifier.weight(1f)) {
            TextRow("Others Allowance", state.othersAllowance, spaced = false) { value ->
                viewModel.set { it.copy(othersAllowance = value) }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
        Column(Modifier.weight(1f)) {
            TextRow("Daily Wage", state.dailyWage, spaced = false) { value ->
                viewModel.set { it.copy(dailyWage = value) }
            }
        }
        Column(Modifier.weight(1f)) {
            TextRow("OT Rate", state.otRate, spaced = false) { value ->
                viewModel.set { it.copy(otRate = value) }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
        Column(Modifier.weight(1f)) {
            TextRow("Loan Deduction", state.loanDeduction, spaced = false) { value ->
                viewModel.set { it.copy(loanDeduction = value) }
            }
        }
        Column(Modifier.weight(1f)) {
            TextRow("Others Deduction", state.othersDeduction, spaced = false) { value ->
                viewModel.set { it.copy(othersDeduction = value) }
            }
        }
    }
    }
    Spacer(Modifier.height(12.dp))
    TextRow("Salary Sl No", state.employeeSerial, spaced = false) { value ->
        viewModel.set { it.copy(employeeSerial = value) }
    }
    // The component-based salary, effective dated -- on the edit form only,
    // as on the web (EmployeeEdit.tsx:653-656).
    if (state.isEdit) {
        state.savedId?.let { id ->
            Spacer(Modifier.height(16.dp))
            com.example.cashbookbd.ui.hrm.employee.EmployeeSalaryTab(employeeId = id, gradeStructureId = gradeStructure)
        }
    }
}

/**
 * Back, and the step's own save: Save & Next (Update & Next once the employee
 * exists, and always when editing), then Save / Update on the last step.
 */
@Composable
private fun StepActions(state: EmployeeFormUiState, onBack: () -> Unit, onSave: () -> Unit) {
    val label = when {
        !state.isLastStep && state.savedId == null -> "Save & Next"
        !state.isLastStep -> "Update & Next"
        state.isEdit -> "Update"
        else -> "Save"
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
        (state.saveError ?: state.stepNotice)?.let { message ->
            Text(
                message,
                color = if (state.saveError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(8.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
            SecondaryButton(
                text = "Back",
                onClick = onBack,
                enabled = state.currentStep > 0 && !state.isSaving,
                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                modifier = Modifier.weight(1f),
            )
            PrimaryButton(
                text = label,
                onClick = onSave,
                isLoading = state.isSaving,
                icon = if (state.isLastStep) null else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun Warn(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = AppFontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 18.dp, bottom = 10.dp),
    )
}

/** A labelled text field with the standard 12dp gap below (unless [spaced] off). */
@Composable
private fun TextRow(
    label: String,
    value: String,
    placeholder: String = "",
    spaced: Boolean = true,
    onValueChange: (String) -> Unit,
) {
    FieldFrame(label = label) {
        FieldTextInput(value = value, onValueChange = onValueChange, placeholder = placeholder)
    }
    if (spaced) Spacer(Modifier.height(12.dp))
}

/** An [HrmOption]-backed dropdown in the shared select component. */
@Composable
private fun DropdownRow(
    label: String,
    options: List<HrmOption>,
    selected: SelectorOption?,
    onSelected: (SelectorOption) -> Unit,
) {
    AppSelectDropdown(
        label = label,
        options = options.map { SelectorOption(it.id, it.name) },
        selected = selected,
        onSelected = onSelected,
    )
}

@Composable
private fun StaticDropdownRow(
    label: String,
    options: List<SelectorOption>,
    selected: SelectorOption?,
    onSelected: (SelectorOption) -> Unit,
) {
    AppSelectDropdown(
        label = label,
        options = options,
        selected = selected,
        onSelected = onSelected,
    )
}

/** A DD/MM/YYYY date field that may stay blank until first picked. */
@Composable
private fun OptionalDateField(
    label: String,
    value: String,
    context: Context,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    PickerField(
        label = label,
        value = value,
        placeholder = "dd/mm/yyyy",
        trailingIcon = Icons.Filled.DateRange,
        modifier = modifier,
        onClick = {
            val current = Regex("""^(\d{2})/(\d{2})/(\d{4})$""").find(value)?.let { match ->
                val (day, month, year) = match.destructured
                SimpleDate(year = year.toInt(), month = month.toInt(), day = day.toInt())
            }
            showDatePicker(context, current) { picked ->
                onSelected(
                    String.format(Locale.US, "%02d/%02d/%04d", picked.day, picked.month, picked.year),
                )
            }
        },
    )
}
