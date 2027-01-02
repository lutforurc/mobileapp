package com.example.cashbookbd.data.repository

import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jAsArr
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jNumOrNull
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjects
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jRows
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.remote.WebApi
import com.google.gson.JsonArray
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import okhttp3.MultipartBody

/**
 * The HRM attendance and employee calls added in the 2026-12 parity pass: the
 * leave list with its paid/unpaid split, approvals with the web's remarks, the
 * register's Fill Range, the OT & Pay Rules, the attendance devices (mapping,
 * punches, commands, rebuild, analytics), the employee form's extra fields and
 * photo, and the employee's salary revisions.
 *
 * Kept apart from [HrmRepository] (another screen set owns that one) and built
 * on [WebApi], so the error mapping is the shared one.
 */
class HrmAttendanceRepository(private val api: WebApi) {

    // ---- Leave applications ------------------------------------------------

    /**
     * The applications of a date range, with the approved paid/unpaid split
     * (web LeaveApplications.tsx:92-94, 145-146). A null branch is "All Branches".
     */
    suspend fun leaveApplications(branchId: Long?, dateFrom: String, dateTo: String): Resource<List<LeaveRow>> =
        api.get(
            "hrms/attendance/leave-applications",
            buildMap {
                branchId?.let { put("branch_id", it.toString()) }
                put("date_from", dateFrom)
                put("date_to", dateTo)
                put("per_page", "100")
            },
            emptyOnNotFound = true,
        ).map { body ->
            body.jRows().map { o ->
                LeaveRow(
                    id = o.jStr("id"),
                    fromDate = o.jStr("from_date"),
                    toDate = o.jStr("to_date"),
                    employeeName = o.jStr("employee_name"),
                    leaveTypeName = o.jStr("leave_type_name"),
                    requestedDays = o.jStr("requested_days"),
                    paidDays = o.jStr("approved_paid_days"),
                    unpaidDays = o.jStr("approved_unpaid_days"),
                    approvalStatus = o.jStr("approval_status"),
                    reason = o.jStr("reason"),
                )
            }
        }

    /** approved / rejected, with the web's remark (web LeaveApplications.tsx:121-135). */
    suspend fun approveLeave(id: String, status: String, remarks: String): Resource<String> =
        api.post(
            "hrms/attendance/leave-applications/approve/$id",
            JsonObject().apply {
                addProperty("approval_status", status)
                addProperty("remarks", remarks)
            },
        ).map { WebApi.messageOf(it).ifBlank { "Leave approval updated" } }

    // ---- Attendance register ------------------------------------------------

    /** One entry approved or rejected, with the web's remark (web AttendanceEntries.tsx:1114-1141). */
    suspend fun approveAttendance(id: String, status: String, remarks: String): Resource<String> =
        api.post(
            "hrms/attendance/entries/approve/$id",
            JsonObject().apply {
                addProperty("approval_status", status)
                addProperty("remarks", remarks)
            },
        ).map { WebApi.messageOf(it).ifBlank { "Attendance approval updated" } }

    /**
     * The web's Fill Range (AttendanceEntries.tsx:665-700): the day's Bulk Entry
     * payload with `date_to` added; a day that already has an entry keeps it.
     */
    suspend fun fillRange(
        branchId: Long,
        shiftId: String?,
        employmentType: String?,
        dateFrom: String,
        dateTo: String,
        inTime: String?,
        outTime: String?,
        status: String,
        remarks: String?,
    ): Resource<String> {
        val body = JsonObject().apply {
            addProperty("branch_id", branchId)
            nullable("shift_id", shiftId)
            nullable("employment_type", employmentType)
            addProperty("attendance_date", dateFrom)
            addProperty("date_to", dateTo)
            nullable("in_time", inTime)
            nullable("out_time", outTime)
            addProperty("status", status)
            nullable("remarks", remarks)
            addProperty("update_existing", false)
        }
        return api.post("hrms/attendance/entries/bulk-store", body).map { r ->
            val result = r.jPayload()
            WebApi.messageOf(r).ifBlank {
                "Range filled. Created: ${result.jInt("created") ?: 0}, Skipped: ${result.jInt("skipped") ?: 0}"
            }
        }
    }

    // ---- OT & Pay Rules -----------------------------------------------------

    /** The branch's rules, defaults filled in by the server (web AttendanceSetup.tsx:305-316). */
    suspend fun attendanceRules(branchId: Long?): Resource<Map<String, String>> =
        api.get("hrms/attendance/rules", branchId?.let { mapOf("branch_id" to it.toString()) } ?: emptyMap())
            .map { body ->
                val rules = body.jPayload()
                RULE_KEYS.associateWith { key ->
                    rules.get(key)?.takeIf { it.isJsonPrimitive }?.asJsonPrimitive?.let { p ->
                        if (p.isBoolean) (if (p.asBoolean) "1" else "0") else p.asString
                    }.orEmpty()
                }.filterValues { it.isNotEmpty() }
            }

    suspend fun saveAttendanceRules(branchId: Long?, values: Map<String, String>): Resource<String> {
        val body = JsonObject().apply {
            if (branchId == null) add("branch_id", JsonNull.INSTANCE) else addProperty("branch_id", branchId)
            RULE_KEYS.forEach { key -> nullable(key, values[key]) }
        }
        return api.post("hrms/attendance/rules", body)
            .map { WebApi.messageOf(it).ifBlank { "Attendance rules saved successfully" } }
    }

    // ---- Attendance devices -------------------------------------------------

    suspend fun devices(branchId: Long?): Resource<List<JsonObject>> =
        api.get(
            "hrms/attendance/devices",
            branchId?.let { mapOf("branch_id" to it.toString()) } ?: emptyMap(),
            emptyOnNotFound = true,
        ).map { it.rowList() }

    suspend fun deviceStatus(deviceId: String, on: Boolean): Resource<String> =
        api.post("hrms/attendance/devices/status/$deviceId", JsonObject().apply { addProperty("status", if (on) 1 else 0) })
            .map { if (on) "Device switched on" else "Device switched off" }

    /** The software's mappings on a device. */
    suspend fun deviceMappings(deviceId: String): Resource<List<JsonObject>> =
        api.get("hrms/attendance/devices/$deviceId/employees", emptyOnNotFound = true).map { it.rowList() }

    /** The terminal's own user list, as it last reported it. */
    suspend fun deviceUsers(deviceId: String): Resource<List<JsonObject>> =
        api.get("hrms/attendance/devices/$deviceId/users", emptyOnNotFound = true).map { it.rowList() }

    /** Branch employees with no code on this device, each with a suggested code. */
    suspend fun deviceUnmapped(deviceId: String): Resource<List<JsonObject>> =
        api.get("hrms/attendance/devices/$deviceId/unmapped", emptyOnNotFound = true).map { it.rowList() }

    /** Maps a code; answers the message and how many earlier days were rebuilt. */
    suspend fun mapEmployee(deviceId: String, code: String, employeeId: String): Resource<Int> =
        api.post(
            "hrms/attendance/devices/$deviceId/map",
            JsonObject().apply {
                addProperty("device_employee_code", code)
                addProperty("employee_id", employeeId.toLongOrNull() ?: 0L)
            },
        ).map { it.jPayload().jInt("days_rebuilt") ?: 0 }

    suspend fun updateMapping(mappingId: String, code: String, employeeId: String): Resource<String> =
        api.post(
            "hrms/attendance/devices/map/update/$mappingId",
            JsonObject().apply {
                addProperty("device_employee_code", code)
                addProperty("employee_id", employeeId.toLongOrNull() ?: 0L)
            },
        ).map { WebApi.messageOf(it) }

    suspend fun copyMapping(mappingId: String, deviceIds: List<Long>): Resource<String> =
        api.post(
            "hrms/attendance/devices/map/copy/$mappingId",
            JsonObject().apply { add("device_ids", JsonArray().apply { deviceIds.forEach(::add) }) },
        ).map { WebApi.messageOf(it).ifBlank { "Copied" } }

    suspend fun deleteMapping(mappingId: String): Resource<String> =
        api.post("hrms/attendance/devices/map/delete/$mappingId").map { "Mapping removed" }

    suspend fun autoMap(deviceId: String): Resource<String> =
        api.post("hrms/attendance/devices/$deviceId/auto-map").map { WebApi.messageOf(it) }

    suspend fun punches(deviceId: String, dateFrom: String, dateTo: String): Resource<List<JsonObject>> =
        api.get(
            "hrms/attendance/devices/$deviceId/punches",
            mapOf("date_from" to dateFrom, "date_to" to dateTo),
            emptyOnNotFound = true,
        ).map { it.rowList() }

    suspend fun commands(deviceId: String): Resource<List<JsonObject>> =
        api.get("hrms/attendance/devices/$deviceId/commands", emptyOnNotFound = true).map { it.rowList() }

    /**
     * Queues a command (web AttendanceDevices.tsx:727-775): the pull carries the
     * date range, a single-user send/delete carries the device code.
     */
    suspend fun queueCommand(
        deviceId: String,
        action: String,
        dateFrom: String? = null,
        dateTo: String? = null,
        deviceEmployeeCode: String? = null,
    ): Resource<String> =
        api.post(
            "hrms/attendance/devices/$deviceId/command",
            JsonObject().apply {
                addProperty("action", action)
                if (action == "pull") {
                    dateFrom?.let { addProperty("date_from", it) }
                    dateTo?.let { addProperty("date_to", it) }
                }
                if (action == "delete_user" || action == "send_user") {
                    deviceEmployeeCode?.let { addProperty("device_employee_code", it) }
                }
            },
        ).map { WebApi.messageOf(it) }

    /** Rewrites the day rows of a range from the punches on file (web AttendanceDevices.tsx:784-807). */
    suspend fun rebuildDays(deviceId: String, dateFrom: String, dateTo: String): Resource<String> =
        api.post(
            "hrms/attendance/punches/rebuild",
            JsonObject().apply {
                addProperty("date_from", dateFrom)
                addProperty("date_to", dateTo)
                addProperty("device_id", deviceId.toLongOrNull() ?: 0L)
            },
        ).map { WebApi.messageOf(it).ifBlank { "Days rebuilt" } }

    /** The branch's device settings ("" / null = the company default), web AttendanceDevices.tsx:570-583. */
    suspend fun deviceSettings(branchId: Long?): Resource<DeviceSettings> =
        api.get(
            "hrms/attendance/devices/settings",
            branchId?.let { mapOf("branch_id" to it.toString()) } ?: emptyMap(),
        ).map { it.jPayload().toDeviceSettings() }

    /** Saves the three choices (web AttendanceDevices.tsx:590-612); answers what the server now holds. */
    suspend fun saveDeviceSettings(branchId: Long?, value: DeviceSettings): Resource<DeviceSettings> =
        api.post(
            "hrms/attendance/devices/settings",
            JsonObject().apply {
                if (branchId == null) add("branch_id", JsonNull.INSTANCE) else addProperty("branch_id", branchId)
                addProperty("auto_approve", if (value.autoApprove) 1 else 0)
                addProperty("retention_days", value.retentionDays)
                addProperty("commands_per_call", value.commandsPerCall.coerceIn(1, 100))
                addProperty("missing_out_approval", if (value.missingOutApproval) 1 else 0)
            },
        ).map { it.jPayload().toDeviceSettings() }

    private fun JsonObject.toDeviceSettings() = DeviceSettings(
        autoApprove = jBool("auto_approve"),
        retentionDays = jInt("retention_days") ?: 0,
        commandsPerCall = jInt("commands_per_call") ?: 10,
        missingOutApproval = jBool("missing_out_approval"),
    )

    /**
     * Every switched-on device of the branch at once (web AttendanceDevices.tsx:655-676):
     * "fetch" asks each for its user list, "send" gives codes and sends. Answers
     * the server's message and, for "send", one line per device.
     */
    suspend fun bulkSync(step: String, branchId: Long?): Resource<Pair<String, List<JsonObject>>> =
        api.post(
            "hrms/attendance/devices/bulk-sync",
            JsonObject().apply {
                addProperty("step", step)
                branchId?.let { addProperty("branch_id", it) }
            },
        ).map { WebApi.messageOf(it) to it.rowList() }

    /** The Analytics tab's figures: `summary` and `devices` (web AttendanceDeviceAnalytics.tsx:64-76). */
    suspend fun deviceAnalytics(branchId: Long?): Resource<JsonObject> =
        api.get(
            "hrms/attendance/devices/analytics",
            branchId?.let { mapOf("branch_id" to it.toString()) } ?: emptyMap(),
        ).map { it.jPayload() }

    // ---- Employee form ------------------------------------------------------

    /** The fields the older detail reader leaves out (card, blood group, department, grade, register, photo). */
    suspend fun employeeExtras(employeeId: String): Resource<EmployeeExtras> =
        api.get("hrms/employee/edit/$employeeId").map { body ->
            val e = body.jPayload()
            EmployeeExtras(
                cardNo = e.jStr("card_no"),
                bloodGroup = e.jStr("blood_group"),
                departmentId = e.jStr("department_id"),
                gradeId = e.jStr("grade_id"),
                manualAttendance = e.jStr("manual_attendance").ifBlank { "1" },
                photoPath = e.jStr("photo_path"),
            )
        }

    /** Departments and grades from the employee settings (web EmployeeEdit.tsx:455, 471). */
    suspend fun departmentsAndGrades(): Resource<Pair<List<IdName>, List<IdName>>> =
        api.get("hrms/employee/settings").map { body ->
            val d = body.jPayload()
            fun list(key: String) = d.jObjs(key).mapNotNull { o ->
                o.jStr("id").takeIf { it.isNotBlank() }?.let { IdName(it, o.jStr("name")) }
            }
            list("departments") to list("grades")
        }

    /**
     * Grade id -> its salary structure, and the branches paid by pay heads
     * (web EmployeeEdit.tsx gradeStructureId): there a graded employee's own
     * pay boxes are not used and the form hides them.
     */
    suspend fun gradePayRule(): Resource<GradePayRule> =
        api.get("hrms/employee/settings").map { body ->
            val d = body.jPayload()
            GradePayRule(
                structureByGrade = d.jObjs("grades").mapNotNull { g ->
                    val id = g.jStr("id"); val structure = g.jStr("structure_id")
                    if (id.isBlank() || structure.isBlank() || structure == "0") null else id to structure
                }.toMap(),
                payheadBranchIds = d.get("payhead_branch_ids").jAsArr()?.mapNotNull { e ->
                    runCatching { e.asString }.getOrNull()?.takeIf { it.isNotBlank() }
                }?.toSet() ?: emptySet(),
                // employee_count per department: the register opens on the smallest.
                departmentCounts = d.jObjs("departments").mapNotNull { o ->
                    o.jStr("id").takeIf { it.isNotBlank() }?.let { it to (o.jInt("employee_count") ?: 0) }
                }.toMap(),
            )
        }

    /** Stores the photo; answers its new `photo_path` (web EmployeePhotoField.tsx:23-31). */
    suspend fun uploadEmployeePhoto(employeeId: String, photo: MultipartBody.Part): Resource<String> =
        api.multipart("hrms/employee/photo/$employeeId", emptyMap(), listOf(photo))
            .map { it.jPayload().jStr("photo_path") }

    // ---- Salary revisions ---------------------------------------------------

    /** The employee's revisions, newest first, and the branch's wage-split rule. */
    suspend fun salaryRevisions(employeeId: String): Resource<SalaryRevisions> =
        api.get("hrms/salary/employees/$employeeId/revisions").map { body ->
            val rows = body.jObj("data")?.get("data").jAsArr()?.jObjects()
                ?: body.get("data").jAsArr()?.jObjects()
                ?: emptyList()
            SalaryRevisions(
                revisions = rows.map { r ->
                    SalaryRevision(
                        id = r.jStr("id"),
                        structureId = r.jStr("structure_id"),
                        structureName = r.jStr("structure_name"),
                        effectiveFrom = r.jStr("effective_from"),
                        effectiveTo = r.jStr("effective_to"),
                        gross = r.jNum("gross_salary"),
                        status = r.jStr("status"),
                        note = r.jStr("note"),
                        editable = r.jBool("editable"),
                        deletable = r.jBool("deletable"),
                        updatedByName = r.jStr("updated_by_name"),
                        updatedAt = r.jStr("updated_at"),
                        lines = r.jObjs("components").mapIndexed { i, c -> c.toPayLine((i + 1) * 10) },
                    )
                },
                wageSplit = body.jObj("wage_split")?.takeIf { it.jBool("enabled") }?.let { w ->
                    WageSplit(
                        medical = w.jNum("medical"),
                        transport = w.jNum("transport"),
                        food = w.jNum("food"),
                        divisor = w.jNumOrNull("divisor")?.takeIf { it > 0 } ?: 1.5,
                        houseRentPercent = w.jNumOrNull("house_rent_percent")?.takeIf { it > 0 } ?: 50.0,
                    )
                },
            )
        }

    suspend fun saveSalaryRevision(employeeId: String, payload: JsonObject): Resource<String> =
        api.post("hrms/salary/employees/$employeeId/revisions", payload)
            .map { WebApi.messageOf(it).ifBlank { "Salary revision saved" } }

    /** Gone for good -- only a revision no salary sheet used (web SalaryTab purgeRevision). */
    suspend fun purgeSalaryRevision(employeeId: String, revisionId: String): Resource<String> =
        api.post("hrms/salary/employees/$employeeId/revisions/$revisionId/purge")
            .map { WebApi.messageOf(it).ifBlank { "Salary revision deleted" } }

    suspend fun deleteSalaryRevision(employeeId: String, revisionId: String): Resource<String> =
        api.post("hrms/salary/employees/$employeeId/revisions/$revisionId/delete")
            .map { WebApi.messageOf(it).ifBlank { "Revision cancelled" } }

    /** Active pay heads for the Available list. */
    suspend fun salaryComponents(): Resource<List<PayLine>> =
        api.get("hrms/salary/components/ddl", emptyOnNotFound = true).map { body ->
            body.rowList().filter { (it.jInt("status") ?: 1) != 0 }.mapIndexed { i, c ->
                PayLine(
                    componentId = c.jStr("id"),
                    code = c.jStr("code"),
                    name = c.jStr("name"),
                    componentType = c.jStr("component_type"),
                    calculationType = c.jStr("calculation_type").ifBlank { "fixed" },
                    amount = c.jNumOrNull("default_amount")?.let(::plain).orEmpty(),
                    percent = c.jNumOrNull("default_percent")?.let(::plain).orEmpty(),
                    prorate = c.jStr("prorate").ifBlank { "0" },
                    sortOrder = (i + 1) * 10,
                )
            }
        }

    suspend fun salaryStructures(): Resource<List<IdName>> =
        api.get("hrms/salary/structures/ddl", emptyOnNotFound = true).map { body ->
            body.rowList().mapNotNull { o -> o.jStr("id").takeIf { it.isNotBlank() }?.let { IdName(it, o.jStr("name")) } }
        }

    /** A structure's pay heads, for the Structure dropdown (web SalaryTab.tsx:238-267). */
    suspend fun structureLines(structureId: String): Resource<List<PayLine>> =
        api.get("hrms/salary/structures/edit/$structureId").map { body ->
            body.jPayload().jObjs("components").mapIndexed { i, c ->
                c.toPayLine((i + 1) * 10, masterFallback = true)
            }
        }

    // ---- helpers ------------------------------------------------------------

    private fun JsonObject.toPayLine(defaultSort: Int, masterFallback: Boolean = false) = PayLine(
        componentId = jStr("component_id"),
        code = jStr("code"),
        name = jStr("name"),
        componentType = jStr("component_type"),
        calculationType = jStr("calculation_type").ifBlank {
            if (masterFallback) jStr("master_calculation_type") else ""
        }.ifBlank { "fixed" },
        amount = jNumOrNull("amount")?.let(::plain).orEmpty(),
        percent = jNumOrNull("percent")?.let(::plain).orEmpty(),
        prorate = jStr("prorate").ifBlank { if (masterFallback) jStr("master_prorate") else "" }.ifBlank { "0" },
        sortOrder = jInt("sort_order")?.takeIf { it > 0 } ?: defaultSort,
    )

    /** Rows wherever the answer puts them: data.data, data, or a paginator (web listFrom). */
    private fun JsonObject.rowList(): List<JsonObject> = jRows()

    private fun JsonObject.nullable(key: String, value: String?) {
        if (value.isNullOrBlank()) add(key, JsonNull.INSTANCE) else addProperty(key, value)
    }

    private inline fun <T, R> Resource<T>.map(transform: (T) -> R): Resource<R> = when (this) {
        is Resource.Success -> Resource.Success(transform(data))
        is Resource.Error -> this
        Resource.Loading -> Resource.Loading
    }

    companion object {
        /** The rule keys `hrms/attendance/rules` reads and writes, in the web's order. */
        val RULE_KEYS = listOf(
            "ot_basis", "ot_count_early_arrival", "ot_rounding", "ot_round_threshold",
            "ot_round_at_threshold", "ot_holiday_all", "ot_holiday_multiplier",
            "pay_late_deduction", "pay_absent_deduction",
            // OT rate from basic (web 64375b5e); an older server ignores them.
            "ot_rate_basis", "ot_hours_divisor", "ot_basic_multiple", "ot_holiday_basic_multiple",
        )

        /** 1500.0 -> "1500", 12.5 -> "12.5". */
        fun plain(value: Double): String =
            if (value == Math.floor(value) && !value.isInfinite()) value.toLong().toString() else value.toString()
    }
}

data class IdName(val id: String, val name: String)

data class GradePayRule(
    val structureByGrade: Map<String, String> = emptyMap(),
    val payheadBranchIds: Set<String> = emptySet(),
    val departmentCounts: Map<String, Int> = emptyMap(),
)

/** The branch-wide device settings (hrms/attendance/devices/settings). */
data class DeviceSettings(
    val autoApprove: Boolean = false,
    val retentionDays: Int = 0,
    val commandsPerCall: Int = 10,
    /** A machine-approved day with an In and no Out goes back to Pending after its shift (api 88040c1e). */
    val missingOutApproval: Boolean = false,
)

/** One leave application with the approved paid/unpaid split. */
data class LeaveRow(
    val id: String,
    val fromDate: String,
    val toDate: String,
    val employeeName: String,
    val leaveTypeName: String,
    val requestedDays: String,
    val paidDays: String,
    val unpaidDays: String,
    val approvalStatus: String,
    val reason: String,
)

data class EmployeeExtras(
    val cardNo: String,
    val bloodGroup: String,
    val departmentId: String,
    val gradeId: String,
    val manualAttendance: String,
    val photoPath: String,
)

/** One pay head on a revision (or a draft of one). Amounts stay text, as typed. */
data class PayLine(
    val componentId: String,
    val code: String,
    val name: String,
    val componentType: String,
    val calculationType: String,
    val amount: String,
    val percent: String,
    val prorate: String,
    val sortOrder: Int,
) {
    val isPercent: Boolean get() = calculationType == "percent"
    val isPerDay: Boolean get() = calculationType == "per_day"
    val isDeduction: Boolean get() = componentType == "deduction"
}

data class SalaryRevision(
    val id: String,
    val structureId: String,
    val structureName: String,
    val effectiveFrom: String,
    val effectiveTo: String,
    val gross: Double,
    val status: String,
    val note: String,
    val editable: Boolean,
    /** No salary sheet used it: it may be deleted for good. */
    val deletable: Boolean = false,
    val updatedByName: String,
    val updatedAt: String,
    val lines: List<PayLine>,
) {
    val isCancelled: Boolean get() = status == "cancelled"
}

/** The branch's rule for splitting one gross wage into pay heads. */
data class WageSplit(
    val medical: Double,
    val transport: Double,
    val food: Double,
    val divisor: Double,
    val houseRentPercent: Double,
)

data class SalaryRevisions(val revisions: List<SalaryRevision>, val wageSplit: WageSplit?)
