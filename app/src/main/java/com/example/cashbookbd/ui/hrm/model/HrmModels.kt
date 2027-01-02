package com.example.cashbookbd.ui.hrm.model

/** One id + name pair from an hrms lookup (shift, leave type). */
data class HrmOption(
    val id: String,
    val name: String,
)

/** One manual-attendance entry row (branch + date list under the form). */
data class AttendanceEntry(
    /** Attendance-entry id; blank for a roster row the employee has no entry for yet. */
    val id: String,
    /** Employee id — always present, so it keys roster rows that have no entry id. */
    val employeeId: String,
    val date: String,
    val employeeName: String,
    val employeeSerial: String,
    val employmentType: String,
    val shiftName: String,
    val inTime: String,
    val outTime: String,
    val status: String,
    val approvalStatus: String,
    val remarks: String,
    val overtimeMinutes: Double,
    /**
     * A leave day carries no attendance to approve (web skips it): marked by the
     * API's `is_leave_day`, absent on most rows.
     */
    val isLeaveDay: Boolean = false,
    /** Where the row came from: "biometric" (face device), "manual", or blank for a roster row. */
    val source: String = "",
    /** The last hand correction ('corrected' log line): when and by whom; blank when none. */
    val correctedAt: String = "",
    val correctedBy: String = "",
    /** What the terminal recorded before the first hand edit: "In 08:12 · Out 17:05", blank when unknown. */
    val machineTimes: String = "",
    /** An In, no Out, and the shift long over (api `missing_out`, web "No Out" badge). */
    val missingOut: Boolean = false,
) {
    val isPendingApproval: Boolean get() = approvalStatus.equals("pending", ignoreCase = true)

    val isApproved: Boolean get() = approvalStatus.equals("approved", ignoreCase = true)
}

/** One leave application row. */
data class LeaveApplication(
    val id: String,
    val fromDate: String,
    val toDate: String,
    val employeeName: String,
    val leaveTypeName: String,
    val requestedDays: String,
    val approvalStatus: String,
    val reason: String,
) {
    val isPendingApproval: Boolean get() = approvalStatus.equals("pending", ignoreCase = true)
}

/** One eligible employee as returned by `hrms/salary-view`. */
data class SalaryViewEmployee(
    val id: Long,
    val name: String,
    val designationName: String,
    val employmentType: String,
    val basicSalary: Double,
    val othersAllowance: Double,
    val loanBalance: Double,
    val othersDeduction: Double,
    val otRate: Double,
)

/** One employee's month figures from `hrms/attendance/monthly-summary`. */
data class AttendanceSummary(
    /** Null when the server didn't send it — the caller derives from deduction. */
    val payableDays: Double?,
    val deductionDays: Double,
    val absentDays: Double,
    val unpaidLeaveDays: Double,
    val halfDays: Double,
    val lateCount: Double,
    val lateDeductionDays: Double,
    val earlyOutCount: Double,
    val earlyOutDeductionDays: Double,
    val overtimeMinutes: Double,
    val overtimeAmount: Double,
)

/** One eligible employee as returned by `hrms/festival-bonus-view`. */
data class BonusEmployee(
    val id: Long,
    val name: String,
    val designationName: String,
    val basicSalary: Double,
)

/** One employee's month totals from `hrms/attendance/monthly-summary` (with names). */
data class MonthlySummaryRow(
    val employeeId: Long,
    val employeeName: String,
    val employeeSerial: String,
    val presentDays: Double,
    val paidLeaveDays: Double,
    val unpaidLeaveDays: Double,
    val absentDays: Double,
    val lateCount: Double,
    val earlyOutCount: Double,
    val halfDays: Double,
    val payableDays: Double,
    val deductionDays: Double,
)

/** One employee row of the overtime matrix: date ("YYYY-MM-DD") → OT hours. */
data class OvertimeMatrixRow(
    val employeeId: String,
    val employeeSerial: String,
    val employeeName: String,
    val hoursByDate: Map<String, Double>,
) {
    val totalHours: Double get() = hoursByDate.values.sum()
}

/** The overtime report: matrix rows plus the month's OT totals. */
data class OvertimeMatrixData(
    val rows: List<OvertimeMatrixRow>,
    val totalOtMinutes: Double,
    val totalOtAmount: Double,
)

/** One stored holiday row from `hrms/attendance/holidays`. */
data class HolidayRecord(
    val id: String,
    val branchId: String,
    val holidayDate: String,
    val holidayName: String,
    val holidayType: String,
    val isPaid: Boolean,
    val isOptional: Boolean,
    val remarks: String,
)

/** One weekly-holiday policy row from `hrms/attendance/weekly-holidays`. */
data class WeeklyHolidayPolicy(
    val id: String,
    val branchId: String,
    /** 0 = Sunday … 6 = Saturday, as stored. */
    val dayOfWeek: Int,
    val isEnabled: Boolean,
    val effectiveFrom: String,
    val effectiveTo: String,
    val remarks: String,
)

/** One calendar entry (a stored holiday, or one expanded weekly-holiday day). */
data class HolidayEvent(
    val id: String,
    val calendarDate: String,
    val title: String,
    /** "Holiday" | "Weekly Holiday" — the web's type strings, verbatim. */
    val type: String,
    val subType: String,
    val branchName: String,
    val paid: Boolean,
    val optional: Boolean,
    val remarks: String,
) {
    val isHoliday: Boolean get() = type == "Holiday"
    val isWeekly: Boolean get() = type == "Weekly Holiday"
}

/** One branch's rolled-up month figures (client-side, like the web's branchRows). */
data class BranchAttendanceRow(
    val branchId: String,
    val branchName: String,
    val employeeCount: Int,
    /**
     * The web sums `working_days`, a key the API never sends, so this is always
     * zero on both clients — kept for column parity, not information.
     */
    val workingDays: Double,
    val presentDays: Double,
    val paidLeaveDays: Double,
    val unpaidLeaveDays: Double,
    val absentDays: Double,
    val lateCount: Double,
    val earlyOutCount: Double,
    val halfDays: Double,
    val payableDays: Double,
    val deductionDays: Double,
)

/** One (employee, day) attendance cell from the month's entry report. */
data class AttendanceDayRow(
    val employeeId: Long,
    val employeeName: String,
    val employeeSerial: String,
    /** Day of month, 1-based. */
    val day: Int,
    val status: String,
    val approvalStatus: String,
    /**
     * The branch this day was marked at, when that is not the branch reading
     * the sheet — otherwise "". Staff lent to another site keep drawing their
     * pay here, so their days there belong on this sheet; naming the site is
     * what stops the reader taking them for days worked at home.
     */
    val otherBranchName: String = "",
    /** A manual day: who entered it and when, who last changed it (web 72ba1150); null otherwise. */
    val manual: ManualEntryNote? = null,
)

/** Who entered a manual attendance day and who last changed it, with the server's timestamps. */
data class ManualEntryNote(
    val enteredBy: String,
    val enteredAt: String,
    val changedBy: String = "",
    val changedAt: String = "",
    /** A face-device day someone changed by hand: changedBy/changedAt say who and when. */
    val corrected: Boolean = false,
    /** For a corrected day: the terminal's times ("In 08:12 · Out 17:05", blank when unknown) and the day's times now. */
    val machineTimes: String = "",
    val nowTimes: String = "",
)

/**
 * One voucher-level row of the salary sheet list (`hrms/salary-sheet`). [raw]
 * keeps the server row untouched — the payment call posts it back whole, with
 * its hashed `main_trx.mtmId`, exactly as the web does.
 */
data class SalarySheetSummary(
    val serial: Int,
    /** Raw `payment_month` ("MMYYYY"). */
    val paymentMonth: String,
    /** Branch name from the row's main_trx relation (blank when own-branch). */
    val branchName: String,
    val employees: Int,
    val gross: Double,
    val net: Double,
    val loanDeduction: Double,
    val payment: Double,
    val raw: com.google.gson.JsonObject,
) {
    val due: Double get() = net - payment

    /** The web shows the Paid badge when nothing is due. */
    val isPaid: Boolean get() = due <= 0.005
}

/** One employee line of a salary sheet's detail (the web's print view). */
data class SalaryDetailRow(
    val sl: String,
    val name: String,
    val designation: String,
    val monthDays: String,
    val workingDays: String,
    val monthlyBasic: Double,
    val salary: Double,
    val mobileAllowance: Double,
    val total: Double,
    val loanDeduction: Double,
    val attendanceDeduction: Double,
    val netSalary: Double,
    val payment: Double,
    val vrNo: String,
)

/** A salary sheet's detail: header info + per-employee rows + grand totals. */
data class SalarySheetDetail(
    val vrNo: String,
    val vrDate: String,
    /** Raw month id ("MM-YYYY" / "MMYYYY") from the meta. */
    val monthId: String,
    val levelName: String,
    val rows: List<SalaryDetailRow>,
) {
    val totalMonthlyBasic: Double get() = rows.sumOf { it.monthlyBasic }
    val totalSalary: Double get() = rows.sumOf { it.salary }
    val totalMobile: Double get() = rows.sumOf { it.mobileAllowance }
    val totalGross: Double get() = rows.sumOf { it.total }
    val totalLoan: Double get() = rows.sumOf { it.loanDeduction }
    val totalAttendance: Double get() = rows.sumOf { it.attendanceDeduction }
    val totalNet: Double get() = rows.sumOf { it.netSalary }
    val totalPayment: Double get() = rows.sumOf { it.payment }
}

/** The employee form's lookup bundle from `hrms/employee/settings`. */
data class EmployeeSettings(
    val branches: List<HrmOption>,
    val designations: List<HrmOption>,
    val sexes: List<HrmOption>,
)

/**
 * One employee's editable record from `hrms/employee/edit/{id}`. Everything is
 * kept as the raw string so the form can round-trip values it doesn't touch.
 */
data class EmployeeDetail(
    val name: String,
    val fatherName: String,
    val nid: String,
    val mobile: String,
    val dateOfBirth: String,
    val joiningDate: String,
    val designationId: String,
    val qualification: String,
    val status: String,
    val sexId: String,
    val projectId: String,
    /** The employee's own branch name (its id may be outside the user's list). */
    val branchName: String,
    val presentAddress: String,
    val permanentAddress: String,
    val basicSalary: String,
    val houseRent: String,
    val medicalAllowance: String,
    val othersAllowance: String,
    val loanDeduction: String,
    val othersDeduction: String,
    val salaryPayable: String,
    val employmentType: String,
    val attendancePolicyId: String,
    val defaultShiftId: String,
    val overtimeEligible: String,
    val dailyWage: String,
    val otRate: String,
    val standardWorkMinutes: String,
    val employeeSerial: String,
)

/** The day already on file when a single manual store is refused (entry_exists). */
data class ExistingAttendance(
    val employeeName: String,
    val date: String,
    val inTime: String?,
    val outTime: String?,
    val approvalStatus: String,
)

/** A single manual store either saved, or found the day already has an entry. */
sealed interface AttendanceSaveResult {
    data class Saved(val message: String) : AttendanceSaveResult
    data class Exists(val existing: ExistingAttendance) : AttendanceSaveResult
    /** 422 `approved_entry`: the day is approved; re-send with confirm_approved. */
    data class ApprovedEntry(val message: String) : AttendanceSaveResult
}

/** One month of an employee's salary in the yearly report. */
data class YearMonth(
    val gross: Double = 0.0,
    val overtime: Double = 0.0,
    val loan: Double = 0.0,
    val attendance: Double = 0.0,
    val net: Double = 0.0,
    val paid: Double = 0.0,
)

data class YearBonus(val amount: Double, val paid: Double)

data class YearLoan(val taken: Double, val recovered: Double)

/** A line of `hrms/salary-sheet-yearly`; the maps are keyed 0 (January) to 11. */
data class YearEmployee(
    val key: String,
    val name: String,
    val nameLocal: String,
    val designation: String,
    val department: String,
    val cardNo: String,
    val mobile: String,
    val address: String,
    val months: Map<Int, YearMonth>,
    val bonus: Map<Int, YearBonus>,
    val loanOpening: Double,
    val loans: Map<Int, YearLoan>,
)

/**
 * A correction snapshot (the server's machine_data / previous_data JSON:
 * in_time, out_time, status) as "In 08:12 · Out 17:05"; blank when absent.
 */
fun snapshotTimes(json: String?): String {
    if (json.isNullOrBlank()) return ""
    val obj = runCatching { com.google.gson.JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return ""
    fun clock(key: String): String {
        val v = obj.get(key)?.takeIf { !it.isJsonNull }?.asString.orEmpty()
        return Regex("""(\d{1,2}:\d{2})""").find(v)?.groupValues?.get(1)?.padStart(5, '0') ?: "-"
    }
    val L = com.example.cashbookbd.core.NavigationLabels::of
    return "${L("In")} ${clock("in_time")} · ${L("Out")} ${clock("out_time")}"
}

/** The day's own times, in the same words. */
fun dayTimes(inTime: String, outTime: String): String {
    fun clock(v: String) = Regex("""(\d{1,2}:\d{2})""").find(v)?.groupValues?.get(1)?.padStart(5, '0') ?: "-"
    val L = com.example.cashbookbd.core.NavigationLabels::of
    return "${L("In")} ${clock(inTime)} · ${L("Out")} ${clock(outTime)}"
}
