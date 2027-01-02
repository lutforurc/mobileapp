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

    /** Web order and labels: sidebar entries, then each entry's tabs (tabGroups.ts). */
    val all: List<HrmItem> = listOf(
        // HRM Dashboard and Separation (web 2026-12-30): screens of their own (ui/hrm/plus).
        HrmItem("hrmDashboard", "HRM Dashboard", listOf("employee.view")),
        HrmItem("hrmEmployees", "Employees", listOf("employee.view")),
        HrmItem("hrmSeparations", "Separation", listOf("employee.view")),
        // Structure
        HrmItem("hrmDesignations", "Designations", listOf("hrm.designation.view")),
        HrmItem("hrmDesignationLevels", "Designation Levels", listOf("hrm.designation.level.view")),
        HrmItem("hrmDepartments", "Departments", listOf("hrm.department.view")),
        HrmItem("hrmGrades", "Grades", listOf("hrm.grade.view")),
        // Attendance
        HrmItem("attendanceEntry", "Attendance Entry", listOf("hrm.attendance.view")),
        HrmItem("manualAttendance", "Attendance Register", listOf("hrm.attendance.view")),
        HrmItem("leaveApplications", "Leave Applications", listOf("hrm.leave.view")),
        HrmItem("hrmLeaveBalance", "Leave Balance", listOf("hrm.leave.view")),
        // The web shows it on the Leave Balance page (EarnedLeavePanel); a screen of its own here.
        HrmItem("hrmEarnedLeave", "Earned Leave", listOf("employee.view")),
        HrmItem("hrmUnmatchedPunches", "Unmatched Punches", listOf("hrm.attendance.view")),
        // Attendance Reports
        HrmItem("hrmAttendanceReport", "Daily", listOf("hrm.attendance.report.view")),
        HrmItem("hrmMonthlyAttendance", "Monthly", listOf("hrm.attendance.monthly.view")),
        HrmItem("hrmOvertimeReport", "Overtime", listOf("hrm.overtime.report.view")),
        HrmItem("hrmEmployeeAttendance", "Employee", listOf("hrm.attendance.employee.view")),
        HrmItem("hrmBranchAttendance", "Branch", listOf("hrm.attendance.branch.summary.view")),
        HrmItem("hrmAttendanceAlerts", "Alerts", listOf("hrm.attendance.exception.view")),
        HrmItem("hrmHolidayCalendar", "Holiday Calendar", listOf("hrm.holiday.calendar.view")),
        // Attendance Settings
        HrmItem("attendanceSetup", "Attendance Setup", listOf("hrm.attendance.setup.view")),
        HrmItem("hrmAttendanceDevices", "Attendance Devices", listOf("hrm.attendance.device.manage")),
        HrmItem("hrmAuditHistory", "Audit History", listOf("hrm.attendance.audit.view")),
        // Salary & Bonus Generate
        HrmItem("salaryGenerate", "Salary Generate", listOf("salary.generate")),
        HrmItem("bonusGenerate", "Bonus Generate", listOf("festival.bonus.generate")),
        // Salary Setup
        HrmItem("hrmSalaryComponents", "Salary Components", listOf("salary.component.manage")),
        HrmItem("hrmSalaryStructures", "Salary Structures", listOf("salary.structure.manage")),
        // Salary Reports. Bonus sheets and the duplicate loan-deduction detector
        // are generic reports (keys resolve in ReportMenu).
        HrmItem("hrmSalarySheet", "Salary Reports", listOf("salary.sheet.view")),
        HrmItem("hrmBonusReports", "Bonus Reports", listOf("festival.bonus.view")),
        HrmItem("hrmDepartmentSalaryCost", "Department Salary Cost", listOf("salary.sheet.view")),
        HrmItem("hrmDailyCostVsProduction", "Daily Cost vs Production", listOf("salary.sheet.view")),
        HrmItem("hrmWageSheet", "Monthly Wage Sheet", listOf("salary.sheet.view")),
        HrmItem("hrmSalaryMismatch", "Salary Mismatch", listOf("hrm.mismatch.payment.view")),
        // Loan
        HrmItem("hrmLoanBalance", "Loan Balance", listOf("employee.loan.balance.view")),
        HrmItem("hrmLoanLedger", "Loan Ledger", listOf("employee.loan.ledger.view")),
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
