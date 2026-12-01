package com.example.cashbookbd.hrm

import com.example.cashbookbd.session.MenuPermissions
import com.example.cashbookbd.session.Permission
import com.example.cashbookbd.session.Permissions

/**
 * One entry in the HRM menu, mirroring the web sidebar's "HRM" group. Item keys
 * double as registry keys: a key found in [com.example.cashbookbd.applist.AppLists]
 * opens that list, one found in [com.example.cashbookbd.report.ReportMenu] opens
 * that report, and the rest route to the HRM form screens.
 */
data class HrmItem(
    val key: String,
    val title: String,
    val anyOf: List<String>,
)

/** The HRM menu registry and its permission rules. */
object HrmMenu {

    val all: List<HrmItem> = listOf(
        HrmItem("hrmEmployees", "Employees", listOf("employee.view")),
        HrmItem("hrmDesignationLevels", "Designation Levels", listOf("hrm.designation.level.view")),
        HrmItem("hrmDesignations", "Designations", listOf("hrm.designation.view")),
        HrmItem("manualAttendance", "Manual Attendance", listOf("hrm.attendance.view")),
        HrmItem("hrmAttendanceReport", "Attendance Report", listOf("hrm.attendance.report.view")),
        HrmItem("hrmAuditHistory", "Audit History", listOf("hrm.attendance.audit.view")),
        HrmItem("hrmOvertimeReport", "Overtime Report", listOf("hrm.overtime.report.view")),
        HrmItem("hrmMonthlyAttendance", "Monthly Attendance", listOf("hrm.attendance.monthly.view")),
        HrmItem("hrmAttendanceAlerts", "Attendance Alerts", listOf("hrm.attendance.exception.view")),
        HrmItem("hrmEmployeeAttendance", "Employee Attendance", listOf("hrm.attendance.employee.view")),
        HrmItem("hrmBranchAttendance", "Branch Attendance", listOf("hrm.attendance.branch.summary.view")),
        HrmItem("hrmHolidayCalendar", "Holiday Calendar", listOf("hrm.holiday.calendar.view")),
        HrmItem(
            "leaveApplications",
            "Leave Applications",
            listOf("hrm.leave.view"),
        ),
        HrmItem("attendanceSetup", "Attendance Setup", listOf("hrm.attendance.setup.view")),
        HrmItem("salaryGenerate", "Salary Generate", listOf("salary.generate")),
        HrmItem("bonusGenerate", "Bonus Generate", listOf("festival.bonus.generate")),
        HrmItem("hrmLoanBalance", "Loan Balance", listOf("employee.loan.balance.view")),
        HrmItem("hrmLoanLedger", "Loan Ledger", listOf("employee.loan.ledger.view")),
        HrmItem("hrmSalarySheet", "Salary Reports", listOf("salary.sheet.view")),
        // Generic reports (keys resolve in ReportMenu): duplicate loan-deduction
        // detector and the festival bonus sheet list.
        HrmItem("hrmSalaryMismatch", "Salary Mismatch", listOf("hrm.mismatch.payment.view")),
        HrmItem("hrmBonusReports", "Bonus Reports", listOf("festival.bonus.view")),
    )

    private val byKey: Map<String, HrmItem> = all.associateBy { it.key }

    fun byKey(key: String?): HrmItem? = key?.let { byKey[it] }

    /** True when the user can see the HRM parent section at all. */
    // The web rule: a menu opens exactly when one of its entries does.
    fun hasParentAccess(permissions: List<Permission>?): Boolean =
        visible(permissions).isNotEmpty()

    /** HRM entries the user is allowed to open, in registry order. */
    fun visible(permissions: List<Permission>?): List<HrmItem> =
        all.filter { Permissions.hasAny(permissions, it.anyOf) }
}
