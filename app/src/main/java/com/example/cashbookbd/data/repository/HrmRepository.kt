package com.example.cashbookbd.data.repository

import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.remote.HrmApiService
import com.example.cashbookbd.ui.hrm.model.AttendanceDayRow
import com.example.cashbookbd.ui.hrm.model.AttendanceEntry
import com.example.cashbookbd.ui.hrm.model.AttendanceSaveResult
import com.example.cashbookbd.ui.hrm.model.ExistingAttendance
import com.example.cashbookbd.ui.hrm.model.AttendanceSummary
import com.example.cashbookbd.ui.hrm.model.BranchAttendanceRow
import com.example.cashbookbd.ui.hrm.model.HolidayRecord
import com.example.cashbookbd.ui.hrm.model.MonthlySummaryRow
import com.example.cashbookbd.ui.hrm.model.OvertimeMatrixData
import com.example.cashbookbd.ui.hrm.model.OvertimeMatrixRow
import com.example.cashbookbd.ui.hrm.model.WeeklyHolidayPolicy
import com.example.cashbookbd.ui.hrm.model.SalaryDetailRow
import com.example.cashbookbd.ui.hrm.model.SalarySheetDetail
import com.example.cashbookbd.ui.hrm.model.SalarySheetSummary
import com.example.cashbookbd.ui.hrm.model.YearBonus
import com.example.cashbookbd.ui.hrm.model.YearEmployee
import com.example.cashbookbd.ui.hrm.model.YearLoan
import com.example.cashbookbd.ui.hrm.model.YearMonth
import com.example.cashbookbd.ui.hrm.model.BonusEmployee
import com.example.cashbookbd.ui.hrm.model.EmployeeDetail
import com.example.cashbookbd.ui.hrm.model.EmployeeSettings
import com.example.cashbookbd.ui.hrm.model.HrmOption
import com.example.cashbookbd.ui.hrm.model.LeaveApplication
import com.example.cashbookbd.ui.hrm.model.SalaryViewEmployee
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/**
 * Backs every HRM form screen (manual attendance, leave applications, salary and
 * bonus generation), mirroring the web app's hrms calls exactly.
 *
 * The Laravel side wraps responses in the `foundData`/`notFound` envelope
 * (payload at `data.data`, paginated rows one level deeper), except the salary
 * and bonus generate routes which mix raw json shapes — every parse here is
 * defensive for that reason. A `success:false` body carries its reason in
 * `message`, sometimes under HTTP 201.
 */
class HrmRepository(
    private val api: HrmApiService,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    // ---- Lookups ----

    /** Active shifts for the attendance form's dropdown. */
    suspend fun getShiftOptions(): Resource<List<HrmOption>> =
        fetchOptions("hrms/attendance/shifts", mapOf("per_page" to "100", "status" to "1"))

    /** Leave types for the leave form's dropdown. */
    suspend fun getLeaveTypeOptions(): Resource<List<HrmOption>> =
        fetchOptions("hrms/attendance/leave-types", mapOf("per_page" to "100", "status" to "1"))

    /** Attendance policies for the employee form's dropdown. */
    suspend fun getPolicyOptions(): Resource<List<HrmOption>> =
        fetchOptions("hrms/attendance/policies", mapOf("per_page" to "100", "status" to "1"))

    /** Designation levels for the designation form's dropdown. */
    suspend fun getLevelOptions(): Resource<List<HrmOption>> =
        fetchOptions("hrms/designation-levels/ddl", emptyMap())

    /**
     * A CRUD form's generic DDL — whatever GET path the field names (labour
     * categories, product units); rows carry id/name like every other ddl.
     */
    suspend fun getDdlOptions(path: String): Resource<List<HrmOption>> {
        // "path#key": the options are an array under `key` of a list response
        // (the hotel charge types' income `heads`, named "name — group" as on
        // the web ChargeTypesTab.tsx:81).
        val hash = path.indexOf('#')
        if (hash < 0) return fetchOptions(path, emptyMap())
        val key = path.substring(hash + 1)
        return request {
            val response = api.get(path.substring(0, hash), emptyMap())
            parseEnvelope(response) { payload ->
                (payload.asObjectOrNull()?.get(key)?.takeIf { it.isJsonArray }?.asJsonArray?.toList()
                    ?: emptyList()).mapNotNull { row ->
                    val obj = row.asObjectOrNull() ?: return@mapNotNull null
                    val id = obj.text("id") ?: return@mapNotNull null
                    val group = obj.text("group_name").orEmpty()
                    val name = obj.text("name").orEmpty()
                    HrmOption(id = id, name = if (group.isBlank()) name else "$name — $group")
                }
            }
        }
    }

    // ---- Generic CRUD (the config-driven HRM add/edit forms) ----

    /**
     * The row an edit form prefills from: a real edit endpoint when one exists
     * (designations/levels), else found in the list — the web's setup tabs
     * prefill from the table row the same way.
     */
    suspend fun fetchCrudRow(
        editPath: String?,
        listPath: String,
        id: String,
    ): Resource<JsonObject> = request {
        if (editPath != null) {
            val response = api.get("$editPath/$id", emptyMap())
            checkHttp(response)?.let { return@request it }
            val root = response.body()
                ?: return@request Resource.Error("Invalid response from server.")
            if (root.isJsonObject) {
                val success = root.asJsonObject.get("success")
                    ?.takeUnless { it.isJsonNull }?.asBoolean
                if (success == false) return@request Resource.Error("Record not found.")
            }
            return@request unwrap(root).asObjectOrNull()
                ?.let { Resource.Success(it) }
                ?: Resource.Error("Record not found.")
        }

        // Page through the list (server caps per_page at 100) until the row shows.
        for (page in 1..5) {
            val response = api.get(
                listPath,
                mapOf("page" to page.toString(), "per_page" to "100"),
            )
            checkHttp(response)?.let { return@request it }
            val root = response.body() ?: break
            if (root.isJsonObject) {
                val success = root.asJsonObject.get("success")
                    ?.takeUnless { it.isJsonNull }?.asBoolean
                if (success == false) break
            }
            val rows = rowsOf(unwrap(root))
            if (rows.isEmpty()) break
            rows.firstOrNull { it.asObjectOrNull()?.text("id") == id }
                ?.asObjectOrNull()
                ?.let { return@request Resource.Success(it) }
            if (rows.size < 100) break
        }
        Resource.Error("Record not found.")
    }

    /**
     * A ddl's whole rows (not just id/name) — the salary-structure builder
     * needs each pay head's code, type and defaults. success:false = empty.
     */
    suspend fun getDdlRows(path: String): Resource<List<JsonObject>> = request {
        val response = api.get(path, emptyMap())
        checkHttp(response)?.let { return@request it }
        val root = response.body() ?: return@request Resource.Success(emptyList())
        if (root.isJsonObject && root.asJsonObject.get("success")
                ?.takeUnless { it.isJsonNull }?.asBoolean == false
        ) {
            return@request Resource.Success(emptyList())
        }
        Resource.Success(rowsOf(unwrap(root)).mapNotNull { it.asObjectOrNull() })
    }

    /** Posts a CRUD store/update body; the message parse handles both envelopes. */
    suspend fun submitCrud(
        path: String,
        body: JsonObject,
        fallback: String,
    ): Resource<String> = request {
        parseMessage(api.post(path, body), fallback)
    }

    /**
     * The employee form's lookup bundle (`hrms/employee/settings`): branches,
     * designations and genders in one call, exactly what the web form loads.
     */
    suspend fun getEmployeeSettings(): Resource<EmployeeSettings> = request {
        val response = api.get("hrms/employee/settings", emptyMap())
        parseEnvelope(response) { payload ->
            val obj = payload.asObjectOrNull()
            fun options(key: String): List<HrmOption> =
                (obj?.get(key)?.takeIf { it.isJsonArray }?.asJsonArray?.toList() ?: emptyList())
                    .mapNotNull { row ->
                        val item = row.asObjectOrNull() ?: return@mapNotNull null
                        val id = item.text("id") ?: return@mapNotNull null
                        HrmOption(id = id, name = item.text("name").orEmpty())
                    }
            EmployeeSettings(
                branches = options("branchs"),
                designations = options("designation"),
                sexes = options("sex"),
            )
        }
    }

    /** One employee's full record for the edit form (`hrms/employee/edit/{id}`). */
    suspend fun getEmployee(employeeId: String): Resource<EmployeeDetail> = request {
        val response = api.get("hrms/employee/edit/$employeeId", emptyMap())
        checkHttp(response)?.let { return@request it }
        val root = response.body() ?: return@request Resource.Error("Invalid response from server.")
        if (root.isJsonObject) {
            val success = root.asJsonObject.get("success")
                ?.takeUnless { it.isJsonNull }?.asBoolean
            if (success == false) return@request Resource.Error("Employee not found.")
        }
        val obj = unwrap(root).asObjectOrNull()
            ?: return@request Resource.Error("Employee not found.")
        // The sex relation arrives as {id,name}; the raw column may also exist.
        val sexId = obj.get("sex")?.let { sex ->
            when {
                sex.isJsonObject -> sex.asJsonObject.text("id")
                sex.isJsonPrimitive -> sex.asString
                else -> null
            }
        }
        Resource.Success(
            EmployeeDetail(
                name = obj.text("name").orEmpty(),
                fatherName = obj.text("father_name").orEmpty(),
                nid = obj.text("nid").orEmpty(),
                mobile = obj.text("mobile").orEmpty(),
                dateOfBirth = obj.text("date_of_birth").orEmpty(),
                joiningDate = obj.text("joning_dt").orEmpty(),
                designationId = obj.text("designation").orEmpty(),
                qualification = obj.text("qualification").orEmpty(),
                status = obj.text("status").orEmpty(),
                sexId = sexId.orEmpty(),
                projectId = obj.text("project_id").orEmpty(),
                // The branch relation names the employee's own project, which
                // may not be in the editing user's branch list at all.
                branchName = obj.get("branch")?.takeIf { it.isJsonObject }
                    ?.asJsonObject?.text("name").orEmpty(),
                presentAddress = obj.text("present_address").orEmpty(),
                permanentAddress = obj.text("permanent_address").orEmpty(),
                basicSalary = obj.text("basic_salary").orEmpty(),
                houseRent = obj.text("house_rent").orEmpty(),
                medicalAllowance = obj.text("medical_allowance").orEmpty(),
                othersAllowance = obj.text("others_allowance").orEmpty(),
                loanDeduction = obj.text("loan_deduction").orEmpty(),
                othersDeduction = obj.text("others_deduction").orEmpty(),
                salaryPayable = obj.text("salary_payable").orEmpty(),
                employmentType = obj.text("employment_type").orEmpty(),
                attendancePolicyId = obj.text("attendance_policy_id").orEmpty(),
                defaultShiftId = obj.text("default_shift_id")
                    ?.takeIf { it.isNotBlank() }
                    ?: obj.text("attendance_shift_id").orEmpty(),
                overtimeEligible = obj.text("overtime_eligible").orEmpty(),
                dailyWage = obj.text("daily_wage").orEmpty(),
                otRate = obj.text("ot_rate").orEmpty(),
                standardWorkMinutes = obj.text("standard_work_minutes").orEmpty(),
                employeeSerial = obj.text("employee_serial").orEmpty(),
            )
        )
    }

    /**
     * Creates or updates an employee. [payload] must carry the web form's full
     * key set — the update endpoint rewrites every column with `?? 0`-style
     * defaults, so a partial payload would silently wipe fields.
     */
    suspend fun saveEmployee(payload: JsonObject, employeeId: String?): Resource<String> = request {
        val path = if (employeeId == null) {
            "hrms/employee/store"
        } else {
            "hrms/employee/update/$employeeId"
        }
        val response = api.post(path, payload)
        parseMessage(
            response,
            fallback = if (employeeId == null) {
                "Employee created successfully"
            } else {
                "Employee updated successfully"
            },
        )
    }

    /**
     * Creates an employee and hands back the new id with the message: the step
     * form (Save & Next) updates that same employee on its later steps.
     */
    suspend fun createEmployee(payload: JsonObject): Resource<Pair<String, String>> = request {
        val response = api.post("hrms/employee/store", payload)
        when (val result = parseMessage(response, fallback = "Employee created successfully")) {
            is Resource.Success -> {
                // foundData(): { data: { data: { id … } } }
                val id = response.body()
                    ?.takeIf { it.isJsonObject }?.asJsonObject
                    ?.getAsJsonObject("data")?.getAsJsonObject("data")
                    ?.get("id")?.takeUnless { it.isJsonNull }?.asString
                if (id.isNullOrBlank()) Resource.Error("Failed to save employee")
                else Resource.Success(result.data to id)
            }
            is Resource.Error -> result
            Resource.Loading -> Resource.Loading
        }
    }

    private suspend fun fetchOptions(
        path: String,
        params: Map<String, String>,
    ): Resource<List<HrmOption>> = request {
        val response = api.get(path, params)
        parseEnvelope(response) { payload ->
            rowsOf(payload).mapNotNull { row ->
                val obj = row.asObjectOrNull() ?: return@mapNotNull null
                val id = obj.text("id") ?: return@mapNotNull null
                HrmOption(id = id, name = obj.text("name").orEmpty())
            }
        }
    }

    // ---- Unmatched punches (web UnmatchedPunches.tsx) ----

    /** Device codes with punches but no employee; blank [branchId] = all branches. */
    suspend fun unmatchedPunches(branchId: Long): Resource<List<com.example.cashbookbd.ui.hrm.UnmatchedPunch>> = request {
        val response = api.get(
            "hrms/attendance/unmatched-punches",
            if (branchId > 0) mapOf("branch_id" to branchId.toString()) else emptyMap(),
        )
        parseEnvelope(response) { payload ->
            rowsOf(payload).mapNotNull { row ->
                val obj = row.asObjectOrNull() ?: return@mapNotNull null
                com.example.cashbookbd.ui.hrm.UnmatchedPunch(
                    deviceId = obj.text("device_id").orEmpty(),
                    code = obj.text("device_employee_code").orEmpty(),
                    deviceName = obj.text("device_name").orEmpty(),
                    punchTotal = obj.number("punch_total").toLong(),
                    firstPunchAt = obj.text("first_punch_at").orEmpty(),
                    lastPunchAt = obj.text("last_punch_at").orEmpty(),
                )
            }
        }
    }

    /**
     * Claims a code for an employee; the server rebuilds every day it sent.
     * Returns the web's toast text ("Mapped. N days rebuilt …").
     */
    /** Deletes the code's unclaimed punches for good (web UnmatchedPunches remove). */
    suspend fun deleteUnmatched(deviceId: String, code: String): Resource<String> = request {
        val body = JsonObject().apply {
            addProperty("device_id", deviceId.toLongOrNull() ?: 0L)
            addProperty("device_employee_code", code)
        }
        val response = api.post("hrms/attendance/unmatched-punches/delete", body)
        when (val result = parseMessage(response, "Deleted")) {
            is Resource.Success -> {
                val deleted = response.body()?.let { unwrap(it).asObjectOrNull() }?.number("deleted")?.toLong() ?: 0L
                Resource.Success("$deleted punch${if (deleted == 1L) "" else "es"} deleted")
            }
            else -> result
        }
    }

    suspend fun assignUnmatched(deviceId: String, code: String, employeeId: String): Resource<String> = request {
        val body = JsonObject().apply {
            addProperty("device_id", deviceId.toLongOrNull() ?: 0L)
            addProperty("device_employee_code", code)
            addProperty("employee_id", employeeId.toLongOrNull() ?: 0L)
        }
        val response = api.post("hrms/attendance/unmatched-punches/assign", body)
        when (val result = parseMessage(response, "Mapped")) {
            is Resource.Success -> {
                val rebuilt = response.body()?.let { unwrap(it).asObjectOrNull() }
                    ?.number("days_rebuilt")?.toLong() ?: 0L
                Resource.Success(
                    if (rebuilt > 0) {
                        "Mapped. $rebuilt day${if (rebuilt == 1L) "" else "s"} rebuilt from the punches on file."
                    } else {
                        "Mapped"
                    },
                )
            }
            else -> result
        }
    }

    // ---- Manual attendance ----

    /**
     * The Filter & Approval panel's Load: existing entries for one branch + date
     * range. No `include_employee_list`, so it returns only rows that exist —
     * the web's `loadEntries()` with its `filters` (date_from first).
     */
    suspend fun getAttendanceEntries(
        branchId: Long,
        dateFrom: String,
        dateTo: String,
        departmentId: String = "",
        /** Only the days with an In and no Out (web "No Out only"). */
        missingOut: Boolean = false,
    ): Resource<List<AttendanceEntry>> = request {
        // date_from first, matching the web's `filters` object — the range Load's
        // URL reads `?date_from=…`, distinct from the roster Load's `?branch_id=…`.
        // Every page (100 a page at most) until a short one: a busy day past
        // one page left people unseen, and Range Approve left them pending.
        val all = mutableListOf<AttendanceEntry>()
        for (page in 1..50) {
            val response = api.get(
                "hrms/attendance/entries",
                mapOf(
                    "date_from" to dateFrom,
                    "date_to" to dateTo,
                    "branch_id" to branchId.toString(),
                    "per_page" to "100",
                    "page" to page.toString(),
                ) + (if (departmentId.isNotBlank()) mapOf("department_id" to departmentId) else emptyMap()) +
                    (if (missingOut) mapOf("missing_out" to "1") else emptyMap()),
            )
            val rows = when (val r = parseEnvelope(response) { payload -> mapAttendanceRows(payload) }) {
                is Resource.Success -> r.data
                else -> return@request r
            }
            all += rows
            if (rows.size < 100) break
        }
        Resource.Success(all)
    }

    /**
     * The entry form's Load: the roster for a single day with
     * `include_employee_list=1`, so the list also carries active employees who
     * have no attendance yet — ready to bulk-enter. Mirrors the web's
     * handleBulkLoad / loadedListParams (branch + shift + type + the form's
     * in/out/status/remarks, date_from == date_to == the entry date).
     */
    suspend fun getAttendanceRoster(
        branchId: Long,
        date: String,
        shiftId: Long?,
        employmentType: String?,
        inTime: String?,
        outTime: String?,
        status: String?,
        remarks: String?,
    ): Resource<List<AttendanceEntry>> = request {
        val params = buildMap {
            put("branch_id", branchId.toString())
            shiftId?.let { put("shift_id", it.toString()) }
            employmentType?.takeIf { it.isNotBlank() }?.let { put("employment_type", it) }
            put("date_from", date)
            put("date_to", date)
            inTime?.takeIf { it.isNotBlank() }?.let { put("in_time", it) }
            outTime?.takeIf { it.isNotBlank() }?.let { put("out_time", it) }
            status?.takeIf { it.isNotBlank() }?.let { put("status", it) }
            remarks?.takeIf { it.isNotBlank() }?.let { put("remarks", it) }
            put("include_employee_list", "1")
            put("per_page", "100")
        }
        val response = api.get("hrms/attendance/entries", params)
        parseEnvelope(response) { payload -> mapAttendanceRows(payload) }
    }

    private fun mapAttendanceRows(payload: JsonElement): List<AttendanceEntry> =
        rowsOf(payload).mapNotNull { row ->
            val obj = row.asObjectOrNull() ?: return@mapNotNull null
            AttendanceEntry(
                id = obj.text("id").orEmpty(),
                employeeId = obj.text("employee_id").orEmpty(),
                date = obj.text("attendance_date").orEmpty(),
                employeeName = obj.text("employee_name").orEmpty(),
                employeeSerial = obj.text("employee_serial").orEmpty(),
                employmentType = obj.text("employment_type").orEmpty(),
                shiftName = obj.text("shift_name").orEmpty(),
                inTime = obj.text("in_time").orEmpty(),
                outTime = obj.text("out_time").orEmpty(),
                status = obj.text("status").orEmpty(),
                approvalStatus = obj.text("approval_status").orEmpty(),
                remarks = obj.text("remarks").orEmpty(),
                overtimeMinutes = obj.number("overtime_minutes"),
                isLeaveDay = obj.boolean("is_leave_day"),
                source = obj.text("attendance_source").orEmpty(),
                correctedAt = obj.text("corrected_at").orEmpty(),
                correctedBy = obj.text("corrected_by_name").orEmpty(),
                machineTimes = com.example.cashbookbd.ui.hrm.model.snapshotTimes(obj.text("machine_data")),
                missingOut = obj.boolean("missing_out"),
            )
        }

    /**
     * One employee's days for a month or one day (`entries/employee-days`,
     * web 7bfb276f): the raw payload -- `employee`, `lock_message` and `days`,
     * each day with its type, blocks (before joining, future, locked, leave),
     * shift times and saved entry. Read by the Single Employee tab.
     */
    suspend fun employeeAttendanceDays(employeeId: Long, dateFrom: String, dateTo: String): Resource<JsonObject> = request {
        val response = api.get(
            "hrms/attendance/entries/employee-days",
            mapOf("employee_id" to employeeId.toString(), "date_from" to dateFrom, "date_to" to dateTo),
        )
        val root = bodyOf(response)?.asObjectOrNull()
        val message = root?.text("message")
        checkHttp(response)?.let { return@request if (!message.isNullOrBlank() && response.code() != HTTP_UNAUTHORIZED) Resource.Error(message) else it }
        if (root?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean == false) {
            return@request Resource.Error(message ?: "Couldn't load the days.")
        }
        unwrap(root ?: JsonObject()).asObjectOrNull()?.let { Resource.Success(it) }
            ?: Resource.Error("Invalid response from server.")
    }

    /**
     * Saves one manual attendance entry (the web's single-entry form). Blank
     * optionals are sent as null, matching the web's `'' → null` conversion.
     */
    suspend fun saveAttendance(
        branchId: Long,
        employeeId: Long,
        shiftId: Long?,
        date: String,
        inTime: String?,
        outTime: String?,
        status: String,
        remarks: String?,
        employmentType: String?,
        overtimeMinutes: Int?,
        replaceExisting: Boolean = false,
        confirmApproved: Boolean = false,
    ): Resource<AttendanceSaveResult> = request {
        val body = JsonObject().apply {
            addProperty("branch_id", branchId)
            addProperty("employee_id", employeeId)
            addNullable("shift_id", shiftId?.toString())
            addProperty("attendance_date", date)
            addNullable("in_time", inTime)
            addNullable("out_time", outTime)
            addProperty("status", status)
            addNullable("remarks", remarks)
            addNullable("employment_type", employmentType)
            overtimeMinutes?.let { addProperty("overtime_minutes", it) }
            // The server never overwrites a day silently: without this it
            // answers code=entry_exists with the day as it stands.
            addProperty("update_existing", replaceExisting)
            // An approved day changes only when the clerk has confirmed it
            // goes back to pending (else 422 code=approved_entry).
            if (confirmApproved) addProperty("confirm_approved", 1)
        }
        val response = api.post("hrms/attendance/entries/store", body)
        // The 422 refusals ride the error body, read once here and shared.
        val raw = bodyOf(response)
        val root = raw?.asObjectOrNull()
        if (root?.text("code") == "approved_entry") {
            return@request Resource.Success(AttendanceSaveResult.ApprovedEntry(root.text("message").orEmpty()))
        }
        if (root?.text("code") == "entry_exists") {
            val e = root.getAsJsonObject("data")?.getAsJsonObject("data")?.getAsJsonObject("existing")
            return@request Resource.Success(
                AttendanceSaveResult.Exists(
                    ExistingAttendance(
                        employeeName = e?.text("employee_name").orEmpty(),
                        date = e?.text("attendance_date") ?: date,
                        inTime = e?.text("in_time"),
                        outTime = e?.text("out_time"),
                        approvalStatus = e?.text("approval_status").orEmpty(),
                    )
                )
            )
        }
        when (val saved = parseMessage(response, fallback = "Attendance saved successfully", root = raw)) {
            is Resource.Success -> Resource.Success(AttendanceSaveResult.Saved(saved.data))
            is Resource.Error -> saved
            Resource.Loading -> Resource.Loading
        }
    }

    /**
     * The web's Bulk Entry: one entry per active employee of the branch (and
     * optional type/shift) for the date. Existing rows update; approved rows
     * are never touched. Returns the server's created/updated/skipped message.
     */
    suspend fun bulkStoreAttendance(
        branchId: Long,
        shiftId: Long?,
        employmentType: String?,
        date: String,
        inTime: String?,
        outTime: String?,
        status: String,
        remarks: String?,
        overtimeMinutes: Int?,
    ): Resource<String> = request {
        val body = JsonObject().apply {
            addProperty("branch_id", branchId)
            addNullable("shift_id", shiftId?.toString())
            addNullable("employment_type", employmentType)
            addProperty("attendance_date", date)
            addNullable("in_time", inTime)
            addNullable("out_time", outTime)
            addProperty("status", status)
            addNullable("remarks", remarks)
            overtimeMinutes?.let { addProperty("overtime_minutes", it) }
            addProperty("update_existing", true)
        }
        val response = api.post("hrms/attendance/entries/bulk-store", body)
        parseMessage(response, fallback = "Bulk attendance completed")
    }

    /** Deletes one entry (approved ones are rejected server-side). */
    suspend fun deleteAttendance(entryId: String): Resource<String> = request {
        val response = api.post("hrms/attendance/entries/delete/$entryId", JsonObject())
        parseMessage(response, fallback = "Attendance deleted successfully")
    }

    /** The web's Bulk Clear: removes the given APPROVED entries. */
    suspend fun bulkClearAttendance(entryIds: List<String>): Resource<String> = request {
        val body = JsonObject().apply {
            add(
                "entry_ids",
                JsonArray().apply {
                    entryIds.forEach { id -> id.toLongOrNull()?.let(::add) }
                },
            )
        }
        val response = api.post("hrms/attendance/entries/bulk-clear", body)
        parseMessage(response, fallback = "Bulk attendance clear completed")
    }

    /** Approves or rejects one entry (POST `.../approve/{id}`). */
    suspend fun approveAttendance(
        entryId: String,
        approve: Boolean,
        remarks: String?,
    ): Resource<String> = request {
        val body = JsonObject().apply {
            addProperty("approval_status", if (approve) "approved" else "rejected")
            addNullable("remarks", remarks)
        }
        val response = api.post("hrms/attendance/entries/approve/$entryId", body)
        parseMessage(response, fallback = "Attendance approval updated")
    }

    // ---- Leave applications ----

    suspend fun getLeaveApplications(
        branchId: Long,
        dateFrom: String,
        dateTo: String,
    ): Resource<List<LeaveApplication>> = request {
        val response = api.get(
            "hrms/attendance/leave-applications",
            mapOf(
                "branch_id" to branchId.toString(),
                "date_from" to dateFrom,
                "date_to" to dateTo,
                "per_page" to "100",
            ),
        )
        parseEnvelope(response) { payload ->
            rowsOf(payload).mapNotNull { row ->
                val obj = row.asObjectOrNull() ?: return@mapNotNull null
                LeaveApplication(
                    id = obj.text("id").orEmpty(),
                    fromDate = obj.text("from_date").orEmpty(),
                    toDate = obj.text("to_date").orEmpty(),
                    employeeName = obj.text("employee_name").orEmpty(),
                    leaveTypeName = obj.text("leave_type_name").orEmpty(),
                    requestedDays = obj.text("requested_days").orEmpty(),
                    approvalStatus = obj.text("approval_status").orEmpty(),
                    reason = obj.text("reason").orEmpty(),
                )
            }
        }
    }

    suspend fun saveLeaveApplication(
        branchId: Long,
        employeeId: Long,
        leaveTypeId: String,
        fromDate: String,
        toDate: String,
        reason: String?,
    ): Resource<String> = request {
        val body = JsonObject().apply {
            addProperty("branch_id", branchId)
            addProperty("employee_id", employeeId)
            addProperty("leave_type_id", leaveTypeId)
            addProperty("from_date", fromDate)
            addProperty("to_date", toDate)
            addNullable("reason", reason)
        }
        val response = api.post("hrms/attendance/leave-applications/store", body)
        parseMessage(response, fallback = "Leave application saved")
    }

    suspend fun approveLeave(
        applicationId: String,
        approve: Boolean,
        remarks: String?,
    ): Resource<String> = request {
        val body = JsonObject().apply {
            addProperty("approval_status", if (approve) "approved" else "rejected")
            addNullable("remarks", remarks)
        }
        val response = api.post("hrms/attendance/leave-applications/approve/$applicationId", body)
        parseMessage(response, fallback = "Leave approval updated")
    }

    // ---- Salary generate ----

    /** Unpaid, eligible employees for the month (the web's Search step). */
    suspend fun salaryView(
        branchId: Long,
        monthId: String,
        sheetType: String,
        levelIds: List<String> = emptyList(),
        departmentId: String = "",
    ): Resource<List<SalaryViewEmployee>> = request {
        val body = JsonObject().apply {
            addProperty("branch_id", branchId)
            addProperty("month_id", monthId)
            addProperty("salary_sheet_type", sheetType)
            if (sheetType == "monthly") {
                addProperty("employment_type", "monthly")
            } else {
                addProperty("overtime_eligible", 1)
            }
            // Web SalarySheetGenerate.tsx:505-511.
            add("level_ids", levelIdArray(levelIds))
            addProperty("department_id", departmentId)
        }
        val response = api.post("hrms/salary-view", body)
        parseEnvelope(response) { payload ->
            rowsOf(payload).mapNotNull { row ->
                val obj = row.asObjectOrNull() ?: return@mapNotNull null
                val id = obj.text("id")?.toLongOrNull() ?: return@mapNotNull null
                SalaryViewEmployee(
                    id = id,
                    name = obj.text("name").orEmpty(),
                    designationName = obj.text("designation_name").orEmpty(),
                    employmentType = obj.text("employment_type").orEmpty(),
                    basicSalary = obj.number("basic_salary"),
                    othersAllowance = obj.number("others_allowance"),
                    loanBalance = obj.number("loan_balance"),
                    othersDeduction = obj.number("others_deduction"),
                    otRate = obj.number("ot_rate"),
                )
            }
        }
    }

    /**
     * Per-employee monthly attendance summary, used to prorate the salary rows
     * exactly like the web (working days = payable days, capped to the month).
     */
    suspend fun monthlySummary(
        branchId: Long,
        month: Int,
        year: Int,
        monthlyOnly: Boolean,
    ): Resource<Map<Long, AttendanceSummary>> = request {
        val params = buildMap {
            put("branch_id", branchId.toString())
            put("month", month.toString())
            put("year", year.toString())
            if (monthlyOnly) put("employment_type", "monthly")
        }
        val response = api.get("hrms/attendance/monthly-summary", params)
        parseEnvelope(response) { payload ->
            rowsOf(payload).mapNotNull { row ->
                val obj = row.asObjectOrNull() ?: return@mapNotNull null
                val employeeId = obj.text("employee_id")?.toLongOrNull() ?: return@mapNotNull null
                employeeId to AttendanceSummary(
                    payableDays = obj.numberOrNull("payable_days"),
                    deductionDays = obj.number("deduction_days"),
                    absentDays = obj.number("absent_days"),
                    unpaidLeaveDays = obj.number("unpaid_leave_days"),
                    halfDays = obj.number("half_days"),
                    lateCount = obj.number("late_count"),
                    lateDeductionDays = obj.number("late_deduction_days"),
                    earlyOutCount = obj.number("early_out_count"),
                    earlyOutDeductionDays = obj.number("early_out_deduction_days"),
                    overtimeMinutes = obj.number("overtime_minutes"),
                    overtimeAmount = obj.number("overtime_amount"),
                )
            }.toMap()
        }
    }

    /** The monthly summary as display rows (names included), for the Summary tab. */
    suspend fun monthlySummaryRows(
        branchId: Long,
        month: Int,
        year: Int,
        departmentId: String = "",
    ): Resource<List<MonthlySummaryRow>> = request {
        val response = api.get(
            "hrms/attendance/monthly-summary",
            mapOf(
                "branch_id" to branchId.toString(),
                "month" to month.toString(),
                "year" to year.toString(),
            ) + departmentParam(departmentId),
        )
        parseEnvelope(response) { payload ->
            rowsOf(payload).mapNotNull { row ->
                val obj = row.asObjectOrNull() ?: return@mapNotNull null
                val employeeId = obj.text("employee_id")?.toLongOrNull() ?: return@mapNotNull null
                MonthlySummaryRow(
                    employeeId = employeeId,
                    employeeName = obj.text("employee_name").orEmpty(),
                    employeeSerial = obj.text("employee_serial").orEmpty(),
                    presentDays = obj.number("present_days"),
                    paidLeaveDays = obj.number("paid_leave_days"),
                    unpaidLeaveDays = obj.number("unpaid_leave_days"),
                    absentDays = obj.number("absent_days"),
                    lateCount = obj.number("late_count"),
                    earlyOutCount = obj.number("early_out_count"),
                    halfDays = obj.number("half_days"),
                    payableDays = obj.number("payable_days"),
                    deductionDays = obj.number("deduction_days"),
                )
            }
        }
    }

    /**
     * Every (employee, day) attendance cell of a month, for the matrix tab.
     * The report endpoint already merges approved leave in as `leave` rows.
     */
    suspend fun attendanceMatrix(
        branchId: Long,
        dateFrom: String,
        dateTo: String,
        departmentId: String = "",
    ): Resource<List<AttendanceDayRow>> = request {
        val response = api.get(
            "hrms/attendance/entries/report",
            mapOf(
                "branch_id" to branchId.toString(),
                "date_from" to dateFrom,
                "date_to" to dateTo,
                "status" to "",
                "approval_status" to "",
                "per_page" to "1000",
            ) + departmentParam(departmentId),
        )
        parseEnvelope(response) { payload ->
            rowsOf(payload).mapNotNull { row ->
                val obj = row.asObjectOrNull() ?: return@mapNotNull null
                val employeeId = obj.text("employee_id")?.toLongOrNull() ?: return@mapNotNull null
                val day = obj.text("attendance_date")
                    ?.takeIf { it.length >= 10 }
                    ?.substring(8, 10)?.toIntOrNull()
                    ?: return@mapNotNull null
                AttendanceDayRow(
                    employeeId = employeeId,
                    employeeName = obj.text("employee_name").orEmpty(),
                    employeeSerial = obj.text("employee_serial").orEmpty(),
                    day = day,
                    status = obj.text("status").orEmpty(),
                    approvalStatus = obj.text("approval_status").orEmpty(),
                    // Marked at another site (a lent employee). The day counts
                    // here all the same — this branch pays for it.
                    otherBranchName = if (obj.text("is_other_branch")?.toDoubleOrNull()?.let { it != 0.0 } == true) {
                        obj.text("attendance_branch_name")?.takeIf { it.isNotBlank() } ?: "another branch"
                    } else {
                        ""
                    },
                    manual = obj.takeIf {
                        it.text("is_manual")?.toDoubleOrNull() == 1.0 || it.text("attendance_source") == "manual"
                    }?.let {
                        val enteredAt = it.text("entered_at").orEmpty()
                        val changedAt = it.text("changed_at").orEmpty()
                        // A later change, or by someone else, is said too (as on the web).
                        val changed = changedAt.isNotBlank() && changedAt != enteredAt && !it.text("changed_by_name").isNullOrBlank()
                        com.example.cashbookbd.ui.hrm.model.ManualEntryNote(
                            enteredBy = it.text("entered_by_name").orEmpty().ifBlank { "-" },
                            enteredAt = enteredAt,
                            changedBy = if (changed) it.text("changed_by_name").orEmpty() else "",
                            changedAt = if (changed) changedAt else "",
                        )
                    } ?: obj.takeIf {
                        // A face day with a hand correction (web: pencil on the cell).
                        it.text("attendance_source") == "biometric" && !it.text("corrected_at").isNullOrBlank()
                    }?.let {
                        com.example.cashbookbd.ui.hrm.model.ManualEntryNote(
                            enteredBy = "",
                            enteredAt = "",
                            changedBy = it.text("corrected_by_name").orEmpty().ifBlank { "-" },
                            changedAt = it.text("corrected_at").orEmpty(),
                            corrected = true,
                            machineTimes = com.example.cashbookbd.ui.hrm.model.snapshotTimes(it.text("machine_data")),
                            nowTimes = com.example.cashbookbd.ui.hrm.model.dayTimes(it.text("in_time").orEmpty(), it.text("out_time").orEmpty()),
                        )
                    },
                )
            }
        }
    }

    /**
     * The Overtime Report matrix: the entry report with the web's
     * `overtime_eligible=1&overtime_only=1` extras, grouped per employee with
     * OT minutes accumulated into hours per date — the web's client-side
     * matrix computation, verbatim.
     */
    suspend fun overtimeMatrix(
        branchId: Long,
        dateFrom: String,
        dateTo: String,
    ): Resource<OvertimeMatrixData> = request {
        val response = api.get(
            "hrms/attendance/entries/report",
            mapOf(
                "branch_id" to branchId.toString(),
                "date_from" to dateFrom,
                "date_to" to dateTo,
                // The web sends both filters even when blank.
                "status" to "",
                "approval_status" to "",
                "overtime_eligible" to "1",
                "overtime_only" to "1",
            ),
        )
        parseEnvelope(response) { payload ->
            val byEmployee = LinkedHashMap<String, OvertimeAgg>()
            var otMinutes = 0.0
            var otAmount = 0.0
            rowsOf(payload).forEach { row ->
                val obj = row.asObjectOrNull() ?: return@forEach
                // The web's getEmployeeId fallback chain.
                val key = obj.text("employee_id")?.takeIf { it.isNotBlank() }
                    ?: obj.text("id")?.takeIf { it.isNotBlank() }
                    ?: obj.text("employee_serial")?.takeIf { it.isNotBlank() }
                    ?: obj.text("employee_name").orEmpty()
                val date = obj.text("attendance_date").orEmpty().take(10)
                if (key.isBlank() || date.isBlank()) return@forEach
                val minutes = obj.number("overtime_minutes")
                otMinutes += minutes
                otAmount += obj.number("overtime_amount")
                val agg = byEmployee.getOrPut(key) { OvertimeAgg(key) }
                if (agg.serial.isBlank()) agg.serial = obj.text("employee_serial").orEmpty()
                if (agg.name.isBlank()) {
                    agg.name = obj.text("employee_name")?.takeIf { it.isNotBlank() }
                        ?: obj.text("name").orEmpty()
                }
                agg.hours[date] = (agg.hours[date] ?: 0.0) + minutes / 60.0
            }
            val rows = byEmployee.values
                .map { OvertimeMatrixRow(it.id, it.serial, it.name, it.hours) }
                .sortedWith(
                    compareBy(
                        { it.employeeSerial.toDoubleOrNull() ?: Double.MAX_VALUE },
                        { it.employeeName },
                    )
                )
            OvertimeMatrixData(rows = rows, totalOtMinutes = otMinutes, totalOtAmount = otAmount)
        }
    }

    /**
     * Stored holidays for the calendar month. The web sends only the date pair;
     * per_page dodges the server's 20-row default truncating a busy month.
     */
    suspend fun holidays(dateFrom: String, dateTo: String): Resource<List<HolidayRecord>> =
        request {
            val response = api.get(
                "hrms/attendance/holidays",
                mapOf("date_from" to dateFrom, "date_to" to dateTo, "per_page" to "100"),
            )
            parseEnvelope(response) { payload ->
                rowsOf(payload).mapNotNull { row ->
                    val obj = row.asObjectOrNull() ?: return@mapNotNull null
                    HolidayRecord(
                        id = obj.text("id").orEmpty(),
                        branchId = obj.text("branch_id").orEmpty(),
                        holidayDate = obj.text("holiday_date").orEmpty().take(10),
                        holidayName = obj.text("holiday_name").orEmpty(),
                        holidayType = obj.text("holiday_type").orEmpty(),
                        isPaid = obj.number("is_paid") != 0.0,
                        isOptional = obj.number("is_optional") != 0.0,
                        remarks = obj.text("remarks").orEmpty(),
                    )
                }
            }
        }

    /** Weekly-holiday policies (the web calls this with no filters at all). */
    suspend fun weeklyHolidays(): Resource<List<WeeklyHolidayPolicy>> = request {
        val response = api.get("hrms/attendance/weekly-holidays", mapOf("per_page" to "100"))
        parseEnvelope(response) { payload ->
            rowsOf(payload).mapNotNull { row ->
                val obj = row.asObjectOrNull() ?: return@mapNotNull null
                WeeklyHolidayPolicy(
                    id = obj.text("id").orEmpty(),
                    branchId = obj.text("branch_id").orEmpty(),
                    dayOfWeek = obj.number("day_of_week").toInt(),
                    isEnabled = obj.number("is_enabled") != 0.0,
                    effectiveFrom = obj.text("effective_from").orEmpty().take(10),
                    effectiveTo = obj.text("effective_to").orEmpty().take(10),
                    remarks = obj.text("remarks").orEmpty(),
                )
            }
        }
    }

    /**
     * The Branch Attendance summary: monthly-summary rows rolled up per branch,
     * exactly like the web's client-side branchRows aggregation. [branchId] 0
     * means All Branches (sent as ""); [branchNames] resolves ids the rows
     * don't carry a name for.
     */
    suspend fun branchAttendanceRows(
        branchId: Long,
        month: Int,
        year: Int,
        branchNames: Map<String, String> = emptyMap(),
    ): Resource<List<BranchAttendanceRow>> = request {
        val filterId = if (branchId == 0L) "" else branchId.toString()
        val response = api.get(
            "hrms/attendance/monthly-summary",
            mapOf(
                "branch_id" to filterId,
                "month" to month.toString(),
                "year" to year.toString(),
            ),
        )
        parseEnvelope(response) { payload ->
            val groups = LinkedHashMap<String, BranchAgg>()
            rowsOf(payload).forEach { row ->
                val obj = row.asObjectOrNull() ?: return@forEach
                val id = obj.text("branch_id")?.takeIf { it.isNotBlank() }
                    ?: filterId.ifBlank { "all" }
                val agg = groups.getOrPut(id) { BranchAgg(id) }
                if (agg.name.isBlank()) {
                    agg.name = obj.text("branch_name")?.takeIf { it.isNotBlank() }
                        ?: branchNames[id] ?: "All Branches"
                }
                agg.employeeCount += 1
                // `working_days` is a key the server never sends; the web sums
                // it anyway and shows 0 — kept for column parity.
                agg.workingDays += obj.number("working_days")
                agg.presentDays += obj.number("present_days")
                agg.paidLeaveDays += obj.number("paid_leave_days")
                agg.unpaidLeaveDays += obj.number("unpaid_leave_days")
                agg.absentDays += obj.number("absent_days")
                agg.lateCount += obj.number("late_count")
                agg.earlyOutCount += obj.number("early_out_count")
                agg.halfDays += obj.number("half_days")
                agg.payableDays += obj.number("payable_days")
                agg.deductionDays += obj.number("deduction_days")
            }
            groups.values
                .map { it.toRow() }
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.branchName })
        }
    }

    /**
     * Generates the salary sheet. The `employees` array must carry the same
     * client-computed rows the web sends — the server trusts them as given.
     */
    suspend fun salaryGenerate(
        branchId: Long,
        monthId: String,
        sheetType: String,
        employees: JsonArray,
        levelIds: List<String> = emptyList(),
    ): Resource<String> = request {
        val body = JsonObject().apply {
            addProperty("branch_id", branchId)
            addProperty("month_id", monthId)
            addProperty("salary_sheet_type", sheetType)
            // Web SalarySheetGenerate.tsx:945-952 (no department on generate).
            add("level_ids", levelIdArray(levelIds))
            add("employees", employees)
        }
        val response = api.post("hrms/salary-generate", body)
        parseMessage(response, fallback = "Salary generated successfully")
    }

    /** A year of salary, bonus and loan per employee, added up by the server. */
    suspend fun salarySheetYearly(
        branchId: Long,
        yearId: Int,
    ): Resource<List<YearEmployee>> = request {
        val body = JsonObject().apply {
            addProperty("branch_id", branchId)
            addProperty("year_id", yearId.toString())
        }
        val response = api.post("hrms/salary-sheet-yearly", body)
        parseEnvelope(response) { payload ->
            // Months arrive keyed 1..12 — or as an empty array when there are none.
            fun <T> byMonth(row: JsonObject, key: String, read: (JsonObject) -> T): Map<Int, T> {
                val element = row.get(key)
                val entries: List<Pair<Int, JsonElement>> = when {
                    element == null -> emptyList()
                    element.isJsonObject -> element.asJsonObject.entrySet()
                        .mapNotNull { (month, value) -> month.toIntOrNull()?.let { it - 1 to value } }
                    element.isJsonArray -> element.asJsonArray.mapIndexed { index, value -> index - 1 to value }
                    else -> emptyList()
                }
                return entries.mapNotNull { (month, value) ->
                    value.asObjectOrNull()?.let { month to read(it) }
                }.toMap()
            }
            rowsOf(payload).mapNotNull { row ->
                val obj = row.asObjectOrNull() ?: return@mapNotNull null
                YearEmployee(
                    key = obj.text("key").orEmpty(),
                    name = obj.text("name").orEmpty(),
                    nameLocal = obj.text("nameLocal").orEmpty(),
                    designation = obj.text("designation").orEmpty(),
                    department = obj.text("department").orEmpty(),
                    cardNo = obj.text("cardNo").orEmpty(),
                    mobile = obj.text("mobile").orEmpty(),
                    address = obj.text("address").orEmpty(),
                    months = byMonth(obj, "months") {
                        YearMonth(
                            gross = it.number("gross"),
                            overtime = it.number("overtime"),
                            loan = it.number("loan"),
                            attendance = it.number("attendance"),
                            net = it.number("net"),
                            paid = it.number("paid"),
                        )
                    },
                    bonus = byMonth(obj, "bonus") { YearBonus(it.number("amount"), it.number("paid")) },
                    loanOpening = obj.number("loanOpening"),
                    loans = byMonth(obj, "loans") { YearLoan(it.number("taken"), it.number("recovered")) },
                )
            }
        }
    }

    /** The salary sheet list — one row per generated voucher/month. */
    suspend fun salarySheetRows(
        branchId: Long,
        yearId: Int,
    ): Resource<List<SalarySheetSummary>> = request {
        val body = JsonObject().apply {
            addProperty("branch_id", branchId)
            addProperty("year_id", yearId.toString())
        }
        val response = api.post("hrms/salary-sheet", body)
        parseEnvelope(response) { payload ->
            rowsOf(payload).mapNotNull { row ->
                val obj = row.asObjectOrNull() ?: return@mapNotNull null
                SalarySheetSummary(
                    serial = obj.text("serial_no")?.toDoubleOrNull()?.toInt() ?: 0,
                    paymentMonth = obj.text("payment_month").orEmpty(),
                    branchName = obj.get("main_trx")?.takeIf { it.isJsonObject }?.asJsonObject
                        ?.get("branch")?.takeIf { it.isJsonObject }?.asJsonObject
                        ?.text("name").orEmpty(),
                    employees = obj.number("total_employee").toInt(),
                    gross = obj.number("gross_salary"),
                    net = obj.number("net_salary"),
                    loanDeduction = obj.number("total_deduction"),
                    payment = obj.number("payment_amount"),
                    raw = obj,
                )
            }
        }
    }

    /**
     * A sheet's per-employee detail (the web's month-link print view). The row
     * goes back whole; the response is RAW json — `{data, meta, vr_no, vr_date}`
     * with no success envelope — and each line's identity lives in a `history`
     * JSON string, exactly as the web parses it.
     */
    suspend fun salarySheetDetail(row: JsonObject): Resource<SalarySheetDetail> = request {
        val response = api.post("hrms/salary-sheet-print", row)
        checkHttp(response)?.let { return@request it }
        val root = response.body()?.asObjectOrNull()
            ?: return@request Resource.Error("Invalid response from server.")
        root.get("error")?.takeUnless { it.isJsonNull }?.takeIf { it.isJsonPrimitive }?.let {
            return@request Resource.Error(it.asString)
        }

        // meta may arrive as an object or a "meta {...}"-prefixed JSON string.
        val meta = root.get("meta")?.takeUnless { it.isJsonNull }?.let { element ->
            when {
                element.isJsonObject -> element.asJsonObject
                element.isJsonPrimitive -> runCatching {
                    com.google.gson.JsonParser.parseString(
                        element.asString.trim().replace(Regex("^meta\\s*", RegexOption.IGNORE_CASE), ""),
                    ).asJsonObject
                }.getOrNull()
                else -> null
            }
        }

        val rows = root.get("data")?.takeIf { it.isJsonArray }?.asJsonArray?.toList().orEmpty()
            .mapNotNull { element ->
                val obj = element.asObjectOrNull() ?: return@mapNotNull null
                // Per-line identity snapshot, stored as a JSON string.
                val history = obj.get("history")?.takeUnless { it.isJsonNull }?.let { h ->
                    when {
                        h.isJsonObject -> h.asJsonObject
                        h.isJsonPrimitive -> runCatching {
                            com.google.gson.JsonParser.parseString(h.asString).asJsonObject
                        }.getOrNull()
                        else -> null
                    }
                }
                fun hText(key: String): String = history?.text(key).orEmpty()
                fun hNumber(key: String): Double =
                    history?.text(key)?.replace(",", "")?.toDoubleOrNull() ?: 0.0

                // Month days: row → history → derived from the payment month.
                val paymentMonth = obj.text("payment_month")
                    ?: meta?.text("month_id").orEmpty()
                val monthDays = obj.number("month_days").takeIf { it > 0 }
                    ?: hNumber("month_days").takeIf { it > 0 }
                    ?: daysInPaymentMonth(paymentMonth)

                // Monthly basic: saved value, else back-derived from the paid
                // basic over the worked days (the web's fallback).
                val paidBasic = obj.number("basic_salary")
                val workingDays = hNumber("working_days")
                val monthlyBasic = obj.number("monthly_basic_salary").takeIf { it > 0 }
                    ?: hNumber("monthly_basic_salary").takeIf { it > 0 }
                    ?: if (paidBasic > 0 && workingDays > 0 && monthDays > 0 && workingDays < monthDays) {
                        kotlin.math.ceil(paidBasic / workingDays * monthDays)
                    } else {
                        paidBasic
                    }

                SalaryDetailRow(
                    sl = hText("serial_no").ifBlank { obj.text("serial_no").orEmpty() },
                    name = hText("name").ifBlank { "-" },
                    designation = hText("designation_name"),
                    monthDays = monthDays.compactCount(),
                    workingDays = workingDays.takeIf { it > 0 }?.compactCount().orEmpty(),
                    monthlyBasic = monthlyBasic,
                    salary = paidBasic,
                    mobileAllowance = obj.number("others_allowance"),
                    total = obj.number("gross_salary"),
                    loanDeduction = obj.number("loan_deduction"),
                    attendanceDeduction = obj.number("attendance_deduction_amount"),
                    netSalary = obj.number("net_salary"),
                    payment = obj.number("payment_amount"),
                    vrNo = obj.text("vr_no").orEmpty(),
                )
            }

        Resource.Success(
            SalarySheetDetail(
                vrNo = root.text("vr_no").orEmpty(),
                vrDate = root.text("vr_date").orEmpty(),
                monthId = meta?.text("month_id").orEmpty(),
                levelName = meta?.text("level_name").orEmpty(),
                rows = rows,
            )
        )
    }

    /** "MM-YYYY"/"MMYYYY" → that month's day count; 0 when unparseable. */
    private fun daysInPaymentMonth(raw: String): Double {
        val match = Regex("""^(\d{2})-?(\d{4})$""").find(raw.trim()) ?: return 0.0
        val month = match.groupValues[1].toIntOrNull() ?: return 0.0
        val year = match.groupValues[2].toIntOrNull() ?: return 0.0
        if (month !in 1..12) return 0.0
        val calendar = java.util.Calendar.getInstance()
        calendar.set(year, month - 1, 1)
        return calendar.getActualMaximum(java.util.Calendar.DAY_OF_MONTH).toDouble()
    }

    /** 30.0 → "30"; keeps a fraction when one exists. */
    private fun Double.compactCount(): String =
        if (this == toLong().toDouble()) toLong().toString() else toString()

    /**
     * Pays a sheet's full due: the row goes back whole under `data` (its
     * hashed `main_trx.mtmId` included); with no `pay_amount`/selection the
     * server pays everything outstanding. Creates a REAL cash-payment voucher.
     */
    suspend fun salaryPaymentFull(row: JsonObject): Resource<String> = request {
        val body = JsonObject().apply { add("data", row) }
        val response = api.post("hrms/salary-payment-full", body)
        parseMessage(response, fallback = "Salary payment completed successfully")
    }

    // ---- Festival bonus ----

    suspend fun bonusView(
        branchId: Long,
        monthId: String,
        bonusTitle: String,
        levelIds: List<String> = emptyList(),
        departmentId: String = "",
    ): Resource<List<BonusEmployee>> = request {
        val body = JsonObject().apply {
            addProperty("branch_id", branchId)
            addProperty("month_id", monthId)
            addProperty("bonus_title", bonusTitle)
            // Web FestivalBonusGenerate.tsx:150-155.
            add("level_ids", levelIdArray(levelIds))
            addProperty("department_id", departmentId)
        }
        val response = api.post("hrms/festival-bonus-view", body)
        parseEnvelope(response) { payload ->
            rowsOf(payload).mapNotNull { row ->
                val obj = row.asObjectOrNull() ?: return@mapNotNull null
                val id = obj.text("id")?.toLongOrNull() ?: return@mapNotNull null
                BonusEmployee(
                    id = id,
                    name = obj.text("name").orEmpty(),
                    designationName = obj.text("designation_name").orEmpty(),
                    basicSalary = obj.number("basic_salary"),
                )
            }
        }
    }

    suspend fun bonusGenerate(
        branchId: Long,
        monthId: String,
        bonusTitle: String,
        bonusPercent: Double,
        employees: JsonArray,
        levelIds: List<String> = emptyList(),
        departmentId: String = "",
    ): Resource<String> = request {
        val body = JsonObject().apply {
            addProperty("branch_id", branchId)
            addProperty("month_id", monthId)
            addProperty("bonus_title", bonusTitle)
            addProperty("bonus_percent", bonusPercent)
            // Web FestivalBonusGenerate.tsx:235-240.
            add("level_ids", levelIdArray(levelIds))
            addProperty("department_id", departmentId)
            add("employees", employees)
        }
        val response = api.post("hrms/festival-bonus-generate", body)
        parseMessage(response, fallback = "Festival bonus generated successfully")
    }

    // ---- Payroll: filters, component engine, sheet edit/pay, mismatch ----

    private fun levelIdArray(ids: List<String>): JsonArray = JsonArray().apply {
        ids.forEach { id -> id.toLongOrNull()?.let { add(it) } ?: add(id) }
    }

    /** One department (web 2026-12-31); blank = every department. */
    private fun departmentParam(departmentId: String): Map<String, String> =
        if (departmentId.isBlank()) emptyMap() else mapOf("department_id" to departmentId)

    /** Department + designation-level choices from `hrms/employee/settings`. */
    suspend fun payrollFilterOptions(): Resource<com.example.cashbookbd.ui.hrm.payroll.PayrollFilterOptions> = request {
        val response = api.get("hrms/employee/settings", emptyMap())
        parseEnvelope(response) { payload ->
            val obj = payload.asObjectOrNull()
            fun options(key: String) =
                (obj?.get(key)?.takeIf { it.isJsonArray }?.asJsonArray?.toList() ?: emptyList())
                    .mapNotNull { row ->
                        val item = row.asObjectOrNull() ?: return@mapNotNull null
                        val id = item.text("id") ?: return@mapNotNull null
                        com.example.cashbookbd.ui.reports.model.SelectorOption(id, item.text("name").orEmpty())
                    }
            com.example.cashbookbd.ui.hrm.payroll.PayrollFilterOptions(
                departments = options("departments"),
                levels = options("designationLevels"),
            )
        }
    }

    /**
     * Which pay engine the branch runs (`hrms/salary/engine`): "components" or
     * "legacy". Any failure answers "legacy", the path that is always safe
     * (web payrollSlice.tsx:84-105).
     */
    suspend fun payrollEngine(branchId: Long): String = try {
        withContext(ioDispatcher) {
            val response = api.get("hrms/salary/engine", mapOf("branch_id" to branchId.toString()))
            val payload = response.body()?.let { unwrap(it) }?.asObjectOrNull()
            if (response.isSuccessful && payload?.text("engine") == "components") "components" else "legacy"
        }
    } catch (e: Exception) {
        "legacy"
    }

    /** The component engine's priced sheet (`hrms/salary/preview`). */
    suspend fun payrollPreview(body: JsonObject): Resource<List<com.example.cashbookbd.ui.hrm.payroll.ComponentPreviewRow>> = request {
        val response = api.post("hrms/salary/preview", body)
        checkHttp(response)?.let { httpError ->
            val message = bodyOf(response)?.asObjectOrNull()?.text("message")
            return@request if (!message.isNullOrBlank()) Resource.Error(message) else httpError
        }
        val root = response.body() ?: return@request Resource.Error("Invalid response from server.")
        val rootObj = root.asObjectOrNull()
        if (rootObj?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean == false) {
            return@request Resource.Error(rootObj.text("message") ?: "Could not price the salary sheet.")
        }
        val rows = unwrap(root).asObjectOrNull()?.get("rows")?.takeIf { it.isJsonArray }?.asJsonArray
            ?.toList().orEmpty()
        Resource.Success(
            rows.mapNotNull { element ->
                val obj = element.asObjectOrNull() ?: return@mapNotNull null
                val id = obj.text("employee_id")?.toLongOrNull() ?: return@mapNotNull null
                com.example.cashbookbd.ui.hrm.payroll.ComponentPreviewRow(
                    employeeId = id,
                    name = obj.text("employee_name").orEmpty(),
                    designation = obj.text("designation_name").orEmpty(),
                    cardNo = obj.text("card_no").orEmpty(),
                    monthDays = obj.number("month_days"),
                    payableDays = obj.number("payable_days"),
                    isDailyLabour = obj.boolean("is_daily_labour"),
                    gross = obj.number("gross"),
                    attendanceDeduction = obj.number("attendance_deduction"),
                    loanDeduction = obj.number("loan_deduction"),
                    othersDeduction = obj.number("others_deduction"),
                    totalDeduction = obj.number("total_deduction"),
                    attendanceBonusNote = obj.text("attendance_bonus_note").orEmpty(),
                    components = (obj.get("components")?.takeIf { it.isJsonArray }?.asJsonArray?.toList().orEmpty())
                        .mapNotNull { line ->
                            val l = line.asObjectOrNull() ?: return@mapNotNull null
                            com.example.cashbookbd.ui.hrm.payroll.ComponentLine(
                                code = l.text("component_code").orEmpty(),
                                name = l.text("component_name").orEmpty(),
                                type = l.text("component_type").orEmpty(),
                                amount = l.number("amount"),
                                quantity = l.number("quantity"),
                                rate = l.number("rate"),
                                calculationType = l.text("calculation_type").orEmpty(),
                            )
                        },
                )
            },
        )
    }

    /** Generates the month on the component engine (`hrms/salary/generate-v2`). */
    suspend fun payrollGenerate(body: JsonObject): Resource<String> = request {
        parseMessage(api.post("hrms/salary/generate-v2", body), fallback = "Salary generated successfully.")
    }

    /**
     * A generated sheet's raw lines: [path] is `hrms/salary-sheet-print` or
     * `hrms/festival-bonus-sheet-print`, both answering `{data, meta, vr_no,
     * vr_date}` with no envelope; [row] is the list row, sent whole.
     */
    suspend fun sheetLines(path: String, row: JsonObject): Resource<com.example.cashbookbd.ui.hrm.payroll.SheetLines> = request {
        val response = api.post(path, row)
        checkHttp(response)?.let { httpError ->
            val message = bodyOf(response)?.asObjectOrNull()?.let { it.text("error") ?: it.text("message") }
            return@request if (!message.isNullOrBlank()) Resource.Error(message) else httpError
        }
        val root = response.body()?.asObjectOrNull()
            ?: return@request Resource.Error("Invalid response from server.")
        root.text("error")?.let { return@request Resource.Error(it) }
        val meta = root.get("meta")?.takeUnless { it.isJsonNull }?.let { element ->
            when {
                element.isJsonObject -> element.asJsonObject
                element.isJsonPrimitive -> runCatching {
                    com.google.gson.JsonParser.parseString(
                        element.asString.trim().replace(Regex("^meta\\s*", RegexOption.IGNORE_CASE), ""),
                    ).asJsonObject
                }.getOrNull()
                else -> null
            }
        }
        Resource.Success(
            com.example.cashbookbd.ui.hrm.payroll.SheetLines(
                lines = root.get("data")?.takeIf { it.isJsonArray }?.asJsonArray?.toList().orEmpty()
                    .mapNotNull { it.asObjectOrNull() },
                vrNo = root.text("vr_no").orEmpty(),
                vrDate = root.text("vr_date").orEmpty(),
                meta = meta,
            ),
        )
    }

    /**
     * Pays the chosen lines of a sheet, each its own amount: the list row goes
     * back whole under `data` with `<idsKey>` and `payment_rows` [{id,
     * pay_amount}] — `salary_payment_ids` on `hrms/salary-payment-full` (web
     * SalarySheet.tsx:497-527), `bonus_payment_ids` + `pay_amount` on
     * `hrms/festival-bonus-payment` (web FestivalBonus.tsx:189-216).
     */
    suspend fun payLines(
        path: String,
        idsKey: String,
        row: JsonObject,
        payments: List<Pair<Long, Double>>,
        sendTotal: Boolean,
    ): Resource<String> = request {
        val data = row.deepCopy().apply {
            add(idsKey, JsonArray().apply { payments.forEach { add(it.first) } })
            add(
                "payment_rows",
                JsonArray().apply {
                    payments.forEach { (id, amount) ->
                        add(JsonObject().apply { addProperty("id", id); addProperty("pay_amount", amount) })
                    }
                },
            )
            if (sendTotal) addProperty("pay_amount", payments.sumOf { it.second })
        }
        val body = JsonObject().apply { add("data", data) }
        parseMessage(api.post(path, body), fallback = "Payment completed successfully")
    }

    /**
     * Rewrites a generated sheet (`hrms/salary-sheet-update` /
     * `hrms/festival-bonus-sheet-update`): {row, employees[, salary_sheet_type]}.
     * A refusal is `{error}` at 422.
     */
    suspend fun updateSheet(path: String, body: JsonObject): Resource<String> = request {
        parseMessage(api.post(path, body), fallback = "Sheet updated successfully")
    }

    /** Deletes one unpaid line of a salary sheet (`hrms/salary-sheet-row-delete`). */
    suspend fun salarySheetRowDelete(row: JsonObject, salaryPaymentId: Long): Resource<String> = request {
        val body = JsonObject().apply {
            add("row", row)
            addProperty("salary_payment_id", salaryPaymentId)
        }
        parseMessage(api.post("hrms/salary-sheet-row-delete", body), fallback = "Salary row deleted successfully")
    }

    /** The bonus sheet list for a branch and year (`hrms/festival-bonus-sheet`). */
    suspend fun bonusSheetRows(branchId: Long, yearId: Int): Resource<List<JsonObject>> = request {
        val body = JsonObject().apply {
            addProperty("branch_id", branchId)
            addProperty("year_id", yearId.toString())
        }
        parseEnvelope(api.post("hrms/festival-bonus-sheet", body)) { payload ->
            rowsOf(payload).mapNotNull { it.asObjectOrNull() }
        }
    }

    /** Salary Mismatch rows (`reports/hrm-mismatch-payment/data`); dates optional. */
    suspend fun mismatchRows(branchId: Long, startDate: String?, endDate: String?): Resource<List<JsonObject>> = request {
        val params = buildMap {
            put("branch_id", branchId.toString())
            startDate?.let { put("start_date", it) }
            endDate?.let { put("end_date", it) }
        }
        parseEnvelope(api.get("reports/hrm-mismatch-payment/data", params)) { payload ->
            rowsOf(payload).mapNotNull { it.asObjectOrNull() }
        }
    }

    /**
     * Keeps one loan deduction and removes the duplicates for a mismatch row
     * (`reports/hrm-mismatch-payment/delete`; web HrmMismatchPayment.tsx).
     */
    suspend fun mismatchClear(row: JsonObject): Resource<String> = request {
        val body = JsonObject().apply {
            row.get("main_trx_id")?.let { add("main_trx_id", it) }
            row.get("emp_id")?.let { add("emp_id", it) }
            row.get("remarks")?.let { add("remarks", it) }
        }
        parseMessage(api.post("reports/hrm-mismatch-payment/delete", body), fallback = "Duplicate deductions removed")
    }

    /**
     * Puts every active employee of a grade on its salary structure from the
     * 1st of a month (`hrms/grades/{id}/apply-structure`; web AddGrade.tsx:170-185).
     */
    suspend fun gradeApplyStructure(gradeId: String, effectiveFrom: String): Resource<String> = request {
        val body = JsonObject().apply { addProperty("effective_from", effectiveFrom) }
        parseMessage(api.post("hrms/grades/$gradeId/apply-structure", body), fallback = "Structure applied")
    }

    // ---- Shared plumbing ----

    private companion object {
        const val HTTP_UNAUTHORIZED = 401
        const val HTTP_FORBIDDEN = 403

        /** Row-array keys used by the hrms payloads. */
        val ROW_ARRAY_KEYS = listOf("rows", "data", "items", "list")
    }

    /** Runs [block] on IO with the shared error mapping every repository uses. */
    private suspend fun <T> request(block: suspend () -> Resource<T>): Resource<T> =
        withContext(ioDispatcher) {
            try {
                block()
            } catch (e: IOException) {
                Resource.Error("No internet connection. Please check your network and try again.")
            } catch (e: HttpException) {
                when (e.code()) {
                    HTTP_UNAUTHORIZED -> Resource.Error(
                        "Your session has expired. Please log in again.",
                        isUnauthorized = true,
                    )
                    HTTP_FORBIDDEN -> Resource.Error("You do not have permission for this action.")
                    else -> Resource.Error("Server error (${e.code()}). Please try again later.")
                }
            } catch (e: Exception) {
                Resource.Error("Something went wrong. Please try again.")
            }
        }

    /**
     * Standard read parse: HTTP errors first, then the success flag (a blank
     * not-found message means "no rows"), then [transform] on the unwrapped
     * payload.
     */
    private fun <T> parseEnvelope(
        response: Response<JsonElement>,
        transform: (JsonElement) -> T,
    ): Resource<T> {
        checkHttp(response)?.let { return it }
        val root = response.body() ?: return Resource.Error("Invalid response from server.")
        if (root.isJsonObject) {
            val obj = root.asJsonObject
            val success = obj.get("success")?.takeUnless { it.isJsonNull }?.asBoolean
            // The backend's notFound() helper marks an empty result set the same
            // way as a real failure ("No employees found", HTTP 200/201), so on a
            // read a false success simply means "no rows".
            if (success == false) return Resource.Success(transform(JsonArray()))
        }
        return Resource.Success(transform(unwrap(root)))
    }

    /**
     * Write parse: the salary/bonus routes mix `foundData` envelopes with raw
     * `{success|error, message}` bodies and meaningful non-2xx statuses, so read
     * the message from wherever it is and let the HTTP code decide the outcome.
     */
    private fun parseMessage(
        response: Response<JsonElement>,
        fallback: String,
        root: JsonElement? = bodyOf(response),
    ): Resource<String> {
        val obj = root?.takeIf { it.isJsonObject }?.asJsonObject
        val message = obj?.text("message")
            ?: obj?.get("error")?.takeIf { it.isJsonPrimitive }?.asString
            ?: obj?.getAsJsonObject("error")?.text("message")

        checkHttp(response)?.let { httpError ->
            // Prefer the server's own reason (e.g. "Salary already generated…").
            return if (!message.isNullOrBlank()) Resource.Error(message) else httpError
        }

        val success = obj?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean
        return if (success == false) {
            Resource.Error(message ?: "Something went wrong. Please try again.")
        } else {
            Resource.Success(message?.takeIf { it.isNotBlank() } ?: fallback)
        }
    }

    /** The JSON body, or the error body on a non-2xx (readable once only). */
    private fun bodyOf(response: Response<JsonElement>): JsonElement? =
        response.body() ?: response.errorBody()?.charStream()?.let { reader ->
            runCatching { com.google.gson.JsonParser.parseReader(reader) }.getOrNull()
        }

    /** Maps 401/403/5xx to a [Resource.Error]; null when the status is fine. */
    private fun checkHttp(response: Response<JsonElement>): Resource.Error? = when {
        response.code() == HTTP_UNAUTHORIZED -> Resource.Error(
            "Your session has expired. Please log in again.",
            isUnauthorized = true,
        )
        response.code() == HTTP_FORBIDDEN ->
            Resource.Error("You do not have permission for this action.")
        !response.isSuccessful ->
            Resource.Error("Server error (${response.code()}). Please try again later.")
        else -> null
    }

    /** Peels the `data` / `data.data` envelope produced by the backend helpers. */
    private fun unwrap(root: JsonElement): JsonElement {
        if (!root.isJsonObject) return root
        val data = root.asJsonObject.get("data")?.takeUnless { it.isJsonNull } ?: return root
        if (data.isJsonObject) {
            val inner = data.asJsonObject.get("data")?.takeUnless { it.isJsonNull }
            if (inner != null) return inner
        }
        return data
    }

    /** The row array of [payload]: itself, or under a known key (paginators too). */
    private fun rowsOf(payload: JsonElement): List<JsonElement> {
        if (payload.isJsonArray) return payload.asJsonArray.toList()
        if (payload.isJsonObject) {
            val obj = payload.asJsonObject
            for (key in ROW_ARRAY_KEYS) {
                val value = obj.get(key)?.takeUnless { it.isJsonNull }
                if (value != null && value.isJsonArray) return value.asJsonArray.toList()
            }
        }
        return emptyList()
    }

    private fun JsonElement.asObjectOrNull(): JsonObject? =
        takeIf { it.isJsonObject }?.asJsonObject

    private fun JsonObject.text(key: String): String? =
        get(key)?.takeUnless { it.isJsonNull }?.takeIf { it.isJsonPrimitive }?.asString

    private fun JsonObject.number(key: String): Double =
        text(key)?.replace(",", "")?.toDoubleOrNull() ?: 0.0

    private fun JsonObject.numberOrNull(key: String): Double? =
        text(key)?.replace(",", "")?.toDoubleOrNull()

    /** A flag the API may send as true/false, 1/0 or "1"/"0". */
    private fun JsonObject.boolean(key: String): Boolean {
        val raw = get(key)?.takeUnless { it.isJsonNull }?.takeIf { it.isJsonPrimitive } ?: return false
        return if (raw.asJsonPrimitive.isBoolean) raw.asBoolean
        else raw.asString.trim().let { it == "1" || it.equals("true", ignoreCase = true) }
    }

    private fun JsonObject.addNullable(key: String, value: String?) {
        if (value.isNullOrBlank()) add(key, com.google.gson.JsonNull.INSTANCE)
        else addProperty(key, value)
    }
}

/** Mutable accumulator behind [HrmRepository.overtimeMatrix]. */
private class OvertimeAgg(val id: String) {
    var serial: String = ""
    var name: String = ""
    val hours: LinkedHashMap<String, Double> = LinkedHashMap()
}

/** Mutable accumulator behind [HrmRepository.branchAttendanceRows]. */
private class BranchAgg(val id: String) {
    var name: String = ""
    var employeeCount: Int = 0
    var workingDays: Double = 0.0
    var presentDays: Double = 0.0
    var paidLeaveDays: Double = 0.0
    var unpaidLeaveDays: Double = 0.0
    var absentDays: Double = 0.0
    var lateCount: Double = 0.0
    var earlyOutCount: Double = 0.0
    var halfDays: Double = 0.0
    var payableDays: Double = 0.0
    var deductionDays: Double = 0.0

    fun toRow(): BranchAttendanceRow = BranchAttendanceRow(
        branchId = id,
        branchName = name,
        employeeCount = employeeCount,
        workingDays = workingDays,
        presentDays = presentDays,
        paidLeaveDays = paidLeaveDays,
        unpaidLeaveDays = unpaidLeaveDays,
        absentDays = absentDays,
        lateCount = lateCount,
        earlyOutCount = earlyOutCount,
        halfDays = halfDays,
        payableDays = payableDays,
        deductionDays = deductionDays,
    )
}
