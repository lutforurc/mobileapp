package com.example.cashbookbd.hrm

import com.example.cashbookbd.ui.reports.model.SelectorOption

/** What a CRUD form field is and how it renders/serializes. */
enum class CrudFieldKind {
    TEXT,
    NUMBER,
    /** yyyy-MM-dd, optional unless required. */
    DATE,
    /** HH:mm. */
    TIME,
    /** Static single-select from [CrudField.choices]. */
    CHOICE,
    /** Protected-branch dropdown (optional "Select Branch" blank entry). */
    BRANCH,
    /** Shift dropdown (`hrms/attendance/shifts`). */
    SHIFT,
    /** Designation-level dropdown (`hrms/designation-levels/ddl`). */
    LEVEL,
    /** Employee typeahead (`hrms/employee/ddl/list`). */
    EMPLOYEE,
    /**
     * Generic dropdown loaded once from [CrudField.sourcePath] — a GET whose
     * foundData rows carry id/name (or value/label). For the option lists no
     * dedicated kind exists for (labour categories, product units).
     */
    DDL,
}

/** One field of a CRUD form, in web-form order. */
data class CrudField(
    val key: String,
    val label: String,
    val kind: CrudFieldKind,
    val required: Boolean = false,
    /** Initial value (choice id, number text, "HH:mm" …), as on the web form. */
    val default: String = "",
    val choices: List<SelectorOption> = emptyList(),
    /** [CrudFieldKind.DDL] only: the GET path its options come from. */
    val sourcePath: String? = null,
    /** Read-only on an edit (a pay head's code "never changes once saved"). */
    val lockedOnEdit: Boolean = false,
    /** [CrudFieldKind.EMPLOYEE] only: the row key holding the picked name (default `<key minus _id>_name`). */
    val displayKey: String? = null,
    /** Shown on edit only (the web's Active tick); the default still rides along on create. */
    val editOnly: Boolean = false,
)

/** Where the update call carries the row id. */
enum class CrudUpdateStyle {
    /** POST `updatePath/{id}` (the attendance-setup endpoints). */
    PATH_ID,

    /** POST `updatePath` with `id` in the body (designations/levels). */
    BODY_ID,
}

/** How an edit form gets its current values. */
enum class CrudEditFetch {
    /** GET `editPath/{id}` (designations/levels have real edit endpoints). */
    ENDPOINT,

    /** Find the row in the list response — the setup tabs prefill from the row. */
    FROM_LIST,
}

/**
 * One add/edit form over an [com.example.cashbookbd.applist.AppLists] list,
 * mirroring the web's HRM pages exactly: same fields, same visible subset, same
 * payload keys. Values the web form keeps but doesn't show (e.g. a shift's
 * minimum_work_minutes) ride along via [hiddenDefaults] on create and are
 * round-tripped from the fetched row on edit.
 */
data class HrmCrudSpec(
    /** Matches the AppLists key, so the list's +Add/pencil route here. */
    val key: String,
    /** Singular title — "Shift" renders as "Add Shift" / "Edit Shift". */
    val title: String,
    val anyOf: List<String>,
    val listPath: String,
    val storePath: String,
    val updatePath: String,
    val updateStyle: CrudUpdateStyle,
    val editFetch: CrudEditFetch,
    /** ENDPOINT only: GET `editPath/{id}`. */
    val editPath: String? = null,
    val fields: List<CrudField>,
    /** Keys the web form holds but doesn't display, sent with these defaults. */
    val hiddenDefaults: Map<String, String> = emptyMap(),
    /**
     * When set, the one row is posted as a one-element list under this key —
     * `{rows: [{…}]}` for the Import HS codes' batch upsert (create and update
     * share [storePath]; the id rides inside the row).
     */
    val bodyListKey: String? = null,
)

private val YES_NO = listOf(
    SelectorOption("0", "No"),
    SelectorOption("1", "Yes"),
)

/** The web forms' Active switch, as the dropdown this engine renders. */
private val ACTIVE_INACTIVE = listOf(
    SelectorOption("1", "Active"),
    SelectorOption("0", "Inactive"),
)

private val SETUP_ANY = listOf("hrm.attendance.setup.view")

/** Registry of the HRM add/edit forms (only the ones the web actually has). */
object HrmCrudForms {

    val all: List<HrmCrudSpec> = listOf(
        HrmCrudSpec(
            key = "hrmDesignationLevels",
            title = "Designation Level",
            anyOf = listOf("hrm.designation.level.view"),
            listPath = "hrms/designation-levels/list",
            storePath = "hrms/designation-levels/store",
            updatePath = "hrms/designation-levels/update",
            updateStyle = CrudUpdateStyle.BODY_ID,
            editFetch = CrudEditFetch.ENDPOINT,
            editPath = "hrms/designation-levels/edit",
            fields = listOf(
                CrudField("name", "Level Name", CrudFieldKind.TEXT, required = true),
                // Web d40711f5 / api a5ef5984: the Bangla twins.
                CrudField("name_local", "Level Name (Bangla)", CrudFieldKind.TEXT),
                CrudField("description", "Description", CrudFieldKind.TEXT),
                CrudField("description_local", "Description (Bangla)", CrudFieldKind.TEXT),
            ),
        ),
        HrmCrudSpec(
            key = "hrmDesignations",
            title = "Designation",
            anyOf = listOf("hrm.designation.view"),
            listPath = "hrms/designations/list",
            storePath = "hrms/designations/store",
            updatePath = "hrms/designations/update",
            updateStyle = CrudUpdateStyle.BODY_ID,
            editFetch = CrudEditFetch.ENDPOINT,
            editPath = "hrms/designations/edit",
            fields = listOf(
                CrudField("level_id", "Designation Level", CrudFieldKind.LEVEL, required = true),
                CrudField("name", "Designation", CrudFieldKind.TEXT, required = true),
                CrudField("post_sequence", "Post Sequence", CrudFieldKind.NUMBER, required = true),
                CrudField("description", "Description", CrudFieldKind.TEXT),
            ),
        ),
        HrmCrudSpec(
            key = "hrmShifts",
            title = "Shift",
            anyOf = SETUP_ANY,
            listPath = "hrms/attendance/shifts",
            storePath = "hrms/attendance/shifts/store",
            updatePath = "hrms/attendance/shifts/update",
            updateStyle = CrudUpdateStyle.PATH_ID,
            editFetch = CrudEditFetch.FROM_LIST,
            fields = listOf(
                CrudField("name", "Shift Name", CrudFieldKind.TEXT, required = true),
                CrudField("code", "Code", CrudFieldKind.TEXT),
                CrudField("start_time", "Start Time", CrudFieldKind.TIME, required = true, default = "09:00"),
                CrudField("end_time", "End Time", CrudFieldKind.TIME, required = true, default = "17:00"),
                CrudField("grace_minutes", "Grace Minutes", CrudFieldKind.NUMBER, default = "15"),
                CrudField("half_day_minutes", "Half Day Minutes", CrudFieldKind.NUMBER, default = "240"),
                CrudField("early_out_minutes", "Early Out Minutes", CrudFieldKind.NUMBER, default = "60"),
                CrudField("is_night_shift", "Night Shift", CrudFieldKind.CHOICE, default = "0", choices = YES_NO),
                // Web AttendanceSetup.tsx:573-575 (blank cut-off = off).
                CrudField("night_cutoff_minutes", "After-midnight Cut-off (min)", CrudFieldKind.NUMBER),
                CrudField("break_start", "Break Start (lunch)", CrudFieldKind.TIME),
                CrudField("break_end", "Break End", CrudFieldKind.TIME),
            ),
            hiddenDefaults = mapOf(
                "minimum_work_minutes" to "240",
                "late_deduction_after_count" to "3",
                "early_out_deduction_after_count" to "3",
                "status" to "1",
            ),
        ),
        HrmCrudSpec(
            key = "hrmPolicies",
            title = "Attendance Policy",
            anyOf = SETUP_ANY,
            listPath = "hrms/attendance/policies",
            storePath = "hrms/attendance/policies/store",
            updatePath = "hrms/attendance/policies/update",
            updateStyle = CrudUpdateStyle.PATH_ID,
            editFetch = CrudEditFetch.FROM_LIST,
            fields = listOf(
                CrudField("name", "Policy Name", CrudFieldKind.TEXT, required = true),
                CrudField(
                    "employment_type", "Employee Type", CrudFieldKind.CHOICE,
                    required = true, default = "monthly",
                    choices = listOf(
                        SelectorOption("monthly", "Monthly Employee"),
                        SelectorOption("daily", "Daily Labour"),
                        SelectorOption("shifting", "Shift Based Employee"),
                    ),
                ),
                CrudField("branch_id", "Branch", CrudFieldKind.BRANCH),
                CrudField("default_shift_id", "Default Shift", CrudFieldKind.SHIFT),
                CrudField("standard_work_minutes", "Standard Work Minutes", CrudFieldKind.NUMBER, default = "480"),
                CrudField("minimum_work_minutes", "Minimum Work Minutes", CrudFieldKind.NUMBER, default = "240"),
                CrudField("half_day_minutes", "Half Day Minutes", CrudFieldKind.NUMBER, default = "240"),
                CrudField("grace_minutes", "Grace Minutes", CrudFieldKind.NUMBER, default = "15"),
                CrudField("early_out_minutes", "Early Out Minutes", CrudFieldKind.NUMBER, default = "60"),
                CrudField("overtime_enabled", "Overtime", CrudFieldKind.CHOICE, default = "0", choices = YES_NO),
                CrudField("overtime_after_minutes", "OT After Minutes", CrudFieldKind.NUMBER, default = "480"),
                CrudField("late_deduction_after_count", "Late Deduction Count", CrudFieldKind.NUMBER, default = "3"),
                CrudField("early_out_deduction_after_count", "Early Out Deduction Count", CrudFieldKind.NUMBER, default = "3"),
                CrudField("status", "Status", CrudFieldKind.CHOICE, default = "1", choices = YES_NO),
            ),
        ),
        HrmCrudSpec(
            key = "hrmRosters",
            title = "Shift Roster",
            anyOf = SETUP_ANY,
            listPath = "hrms/attendance/shift-rosters",
            storePath = "hrms/attendance/shift-rosters/store",
            updatePath = "hrms/attendance/shift-rosters/update",
            updateStyle = CrudUpdateStyle.PATH_ID,
            editFetch = CrudEditFetch.FROM_LIST,
            fields = listOf(
                CrudField("employee_id", "Employee", CrudFieldKind.EMPLOYEE, required = true),
                CrudField("branch_id", "Branch", CrudFieldKind.BRANCH),
                CrudField("shift_id", "Shift", CrudFieldKind.SHIFT, required = true),
                CrudField("duty_date", "Duty Date", CrudFieldKind.DATE, required = true),
                CrudField(
                    "status", "Status", CrudFieldKind.CHOICE, default = "scheduled",
                    choices = listOf(
                        SelectorOption("scheduled", "Scheduled"),
                        SelectorOption("completed", "Completed"),
                        SelectorOption("cancelled", "Cancelled"),
                    ),
                ),
                CrudField("remarks", "Remarks", CrudFieldKind.TEXT),
            ),
        ),
        HrmCrudSpec(
            key = "hrmWeeklyHolidays",
            title = "Weekly Holiday",
            anyOf = SETUP_ANY,
            listPath = "hrms/attendance/weekly-holidays",
            storePath = "hrms/attendance/weekly-holidays/store",
            updatePath = "hrms/attendance/weekly-holidays/update",
            updateStyle = CrudUpdateStyle.PATH_ID,
            editFetch = CrudEditFetch.FROM_LIST,
            fields = listOf(
                CrudField("branch_id", "Branch", CrudFieldKind.BRANCH),
                CrudField(
                    "day_of_week", "Day", CrudFieldKind.CHOICE, required = true,
                    choices = listOf(
                        SelectorOption("0", "Sunday"),
                        SelectorOption("1", "Monday"),
                        SelectorOption("2", "Tuesday"),
                        SelectorOption("3", "Wednesday"),
                        SelectorOption("4", "Thursday"),
                        SelectorOption("5", "Friday"),
                        SelectorOption("6", "Saturday"),
                    ),
                ),
                CrudField("is_enabled", "Enabled", CrudFieldKind.CHOICE, default = "1", choices = YES_NO),
                CrudField("effective_from", "Effective From", CrudFieldKind.DATE),
                CrudField("effective_to", "Effective To", CrudFieldKind.DATE),
                CrudField("remarks", "Remarks", CrudFieldKind.TEXT),
            ),
        ),
        HrmCrudSpec(
            key = "hrmHolidaysList",
            title = "Holiday",
            anyOf = SETUP_ANY,
            listPath = "hrms/attendance/holidays",
            storePath = "hrms/attendance/holidays/store",
            updatePath = "hrms/attendance/holidays/update",
            updateStyle = CrudUpdateStyle.PATH_ID,
            editFetch = CrudEditFetch.FROM_LIST,
            fields = listOf(
                CrudField("branch_id", "Branch", CrudFieldKind.BRANCH),
                CrudField("holiday_date", "Holiday Date", CrudFieldKind.DATE, required = true),
                CrudField("holiday_name", "Holiday Name", CrudFieldKind.TEXT, required = true),
                CrudField(
                    "holiday_type", "Holiday Type", CrudFieldKind.CHOICE,
                    required = true, default = "company",
                    choices = listOf(
                        SelectorOption("government", "Government"),
                        SelectorOption("festival", "Festival"),
                        SelectorOption("company", "Company"),
                        SelectorOption("optional", "Optional"),
                        SelectorOption("project", "Project"),
                        SelectorOption("weekly", "Weekly"),
                        SelectorOption("other", "Other"),
                        // Not a day off: the office closed early (web
                        // AttendanceSetup.tsx:70-72).
                        SelectorOption("half_day", "Declared Half Day (working day)"),
                    ),
                ),
                CrudField("is_paid", "Paid", CrudFieldKind.CHOICE, default = "1", choices = YES_NO),
                CrudField("is_optional", "Optional", CrudFieldKind.CHOICE, default = "0", choices = YES_NO),
                CrudField("remarks", "Remarks", CrudFieldKind.TEXT),
            ),
            hiddenDefaults = mapOf("status" to "1"),
        ),
        HrmCrudSpec(
            key = "hrmLeaveTypes",
            title = "Leave Type",
            anyOf = SETUP_ANY,
            listPath = "hrms/attendance/leave-types",
            storePath = "hrms/attendance/leave-types/store",
            updatePath = "hrms/attendance/leave-types/update",
            updateStyle = CrudUpdateStyle.PATH_ID,
            editFetch = CrudEditFetch.FROM_LIST,
            fields = listOf(
                CrudField("name", "Leave Type", CrudFieldKind.TEXT, required = true),
                CrudField("code", "Code", CrudFieldKind.TEXT, required = true),
                CrudField("yearly_quota", "Yearly Quota", CrudFieldKind.NUMBER, default = "0"),
                CrudField("sort_order", "Sort Order", CrudFieldKind.NUMBER, default = "0"),
                CrudField("is_paid", "Paid", CrudFieldKind.CHOICE, default = "1", choices = YES_NO),
                CrudField("allow_half_day", "Allow Half Day", CrudFieldKind.CHOICE, default = "1", choices = YES_NO),
                CrudField("allow_backdated", "Allow Backdated", CrudFieldKind.CHOICE, default = "1", choices = YES_NO),
                CrudField("requires_attachment", "Attachment", CrudFieldKind.CHOICE, default = "0", choices = YES_NO),
            ),
            hiddenDefaults = mapOf("status" to "1"),
        ),
        // ---- Structure: Departments / Grades (web AddDepartment/AddGrade) ----
        // Company-wide lists. Update = id in the body; edit has a real endpoint.
        // Refusals (duplicate name) are notFound() = success:false at HTTP 201.
        // Status is the web's edit-only Active tick; create sends status 1.
        HrmCrudSpec(
            key = "hrmDepartments",
            title = "Department",
            anyOf = listOf("hrm.department.view"),
            listPath = "hrms/departments/list",
            storePath = "hrms/departments/store",
            updatePath = "hrms/departments/update",
            updateStyle = CrudUpdateStyle.BODY_ID,
            editFetch = CrudEditFetch.ENDPOINT,
            editPath = "hrms/departments/edit",
            fields = listOf(
                CrudField("name", "Department Name", CrudFieldKind.TEXT, required = true),
                CrudField("name_local", "Department Name (Bangla)", CrudFieldKind.TEXT),
                CrudField("description", "Description", CrudFieldKind.TEXT),
                CrudField("description_local", "Description (Bangla)", CrudFieldKind.TEXT),
                CrudField(
                    "head_employee_id", "Department Head", CrudFieldKind.EMPLOYEE,
                    displayKey = "head_name",
                ),
                CrudField(
                    "status", "Status", CrudFieldKind.CHOICE, default = "1",
                    choices = ACTIVE_INACTIVE, editOnly = true,
                ),
            ),
        ),
        // The web form's "apply structure to this grade's employees" panel
        // (POST hrms/grades/{id}/apply-structure) is drawn by HrmCrudFormScreen
        // (ui/hrm/payroll/GradeApplyStructurePanel) on edit with a structure set.
        HrmCrudSpec(
            key = "hrmGrades",
            title = "Grade",
            anyOf = listOf("hrm.grade.view"),
            listPath = "hrms/grades/list",
            storePath = "hrms/grades/store",
            updatePath = "hrms/grades/update",
            updateStyle = CrudUpdateStyle.BODY_ID,
            editFetch = CrudEditFetch.ENDPOINT,
            editPath = "hrms/grades/edit",
            fields = listOf(
                CrudField("name", "Grade Name", CrudFieldKind.TEXT, required = true),
                CrudField("name_local", "Grade Name (Bangla)", CrudFieldKind.TEXT),
                CrudField("description", "Description", CrudFieldKind.TEXT),
                CrudField("description_local", "Description (Bangla)", CrudFieldKind.TEXT),
                // Options need salary.structure.manage or salary.revision.manage
                // server-side; without either the list is simply empty.
                CrudField(
                    "structure_id", "Salary Structure", CrudFieldKind.DDL,
                    sourcePath = "hrms/salary/structures/ddl",
                ),
                CrudField(
                    "status", "Status", CrudFieldKind.CHOICE, default = "1",
                    choices = ACTIVE_INACTIVE, editOnly = true,
                ),
            ),
        ),
        // The web's SalaryComponentForm (pay heads). Refusals (duplicate
        // name/code, a system pay head's code/type) are success:false with the
        // reason. The web swaps Percent Of/Percentage in for the amount when
        // Calculation is "percent"; this engine shows all three — the server
        // keeps percent_base only on a percent pay head. The Bangla name is the
        // web's BilingualInput name_local (SalaryComponentForm.tsx:205,258-267);
        // prefilled on edit, so a save round-trips it.
        HrmCrudSpec(
            key = "hrmSalaryComponents",
            title = "Salary Component",
            anyOf = listOf("salary.component.manage"),
            listPath = "hrms/salary/components",
            storePath = "hrms/salary/components/store",
            updatePath = "hrms/salary/components/update",
            updateStyle = CrudUpdateStyle.PATH_ID,
            editFetch = CrudEditFetch.ENDPOINT,
            editPath = "hrms/salary/components/edit",
            fields = listOf(
                CrudField("name", "Pay Head Name", CrudFieldKind.TEXT, required = true),
                CrudField("name_local", "Pay Head Name (Bangla)", CrudFieldKind.TEXT),
                CrudField("short_name", "Short Name", CrudFieldKind.TEXT),
                CrudField("code", "Code", CrudFieldKind.TEXT, required = true, lockedOnEdit = true),
                CrudField(
                    "component_type", "Type", CrudFieldKind.CHOICE, required = true, default = "earning",
                    choices = listOf(SelectorOption("earning", "Earning"), SelectorOption("deduction", "Deduction")),
                ),
                CrudField(
                    "category", "Category", CrudFieldKind.CHOICE, default = "allowance",
                    choices = listOf(
                        SelectorOption("basic", "Basic"),
                        SelectorOption("allowance", "Allowance"),
                        SelectorOption("bonus", "Bonus"),
                        SelectorOption("benefit", "Benefit"),
                        SelectorOption("overtime", "Overtime"),
                        SelectorOption("statutory", "Statutory"),
                        SelectorOption("loan", "Loan"),
                        SelectorOption("other", "Other"),
                    ),
                ),
                CrudField(
                    "calculation_type", "Calculation", CrudFieldKind.CHOICE, default = "fixed",
                    choices = listOf(
                        SelectorOption("fixed", "Fixed amount"),
                        SelectorOption("percent", "Percent of Basic / Gross"),
                        SelectorOption("per_day", "Per day (present days × rate)"),
                    ),
                ),
                CrudField(
                    "percent_base", "Percent Of", CrudFieldKind.CHOICE, default = "basic",
                    choices = listOf(SelectorOption("basic", "Basic"), SelectorOption("gross", "Gross")),
                ),
                CrudField("default_percent", "Percentage", CrudFieldKind.NUMBER),
                CrudField("default_amount", "Default Amount / Per-day Rate", CrudFieldKind.NUMBER),
                CrudField(
                    "rounding", "Rounding", CrudFieldKind.CHOICE, default = "none",
                    choices = listOf(
                        SelectorOption("none", "No rounding"),
                        SelectorOption("nearest_1", "Nearest 1"),
                        SelectorOption("nearest_10", "Nearest 10"),
                        SelectorOption("up_10", "Up to 10"),
                    ),
                ),
                CrudField("prorate", "Prorate by payable days", CrudFieldKind.CHOICE, default = "1", choices = YES_NO),
                CrudField("include_in_gross", "Include in Gross", CrudFieldKind.CHOICE, default = "1", choices = YES_NO),
                CrudField(
                    "include_in_deduction_base", "In attendance-deduction base", CrudFieldKind.CHOICE,
                    default = "0", choices = YES_NO,
                ),
                // Deductions only: the server saves 0 on an earning.
                CrudField(
                    "is_provident_fund", "Provident Fund (posts to PF Payable)", CrudFieldKind.CHOICE,
                    default = "0", choices = YES_NO,
                ),
                CrudField(
                    "salary_sheet_types", "Appears On", CrudFieldKind.CHOICE, default = "monthly",
                    choices = listOf(
                        SelectorOption("monthly", "Monthly"),
                        SelectorOption("monthly,overtime", "Monthly + Overtime"),
                        SelectorOption("overtime", "Overtime"),
                    ),
                ),
                CrudField("sort_order", "Order", CrudFieldKind.NUMBER, default = "0"),
            ),
        ),
        // The web's AttendanceDevices register form (no edit endpoint — the
        // web prefills from the list row). The serial is what the terminal
        // identifies itself by; a duplicate is refused with success:false.
        HrmCrudSpec(
            key = "hrmAttendanceDevices",
            title = "Device",
            anyOf = listOf("hrm.attendance.device.manage"),
            listPath = "hrms/attendance/devices",
            storePath = "hrms/attendance/devices/store",
            updatePath = "hrms/attendance/devices/update",
            updateStyle = CrudUpdateStyle.PATH_ID,
            editFetch = CrudEditFetch.FROM_LIST,
            fields = listOf(
                CrudField("device_name", "Device Name", CrudFieldKind.TEXT, required = true),
                CrudField("serial_no", "Serial Number (on the device)", CrudFieldKind.TEXT, required = true),
                CrudField("device_code", "Device Code (optional)", CrudFieldKind.TEXT),
                CrudField(
                    "device_type", "Type", CrudFieldKind.CHOICE, default = "biometric",
                    choices = listOf(
                        SelectorOption("biometric", "Biometric / Face"),
                        SelectorOption("mobile", "Mobile"),
                        SelectorOption("web", "Web"),
                        SelectorOption("gps", "GPS"),
                        SelectorOption("other", "Other"),
                    ),
                ),
                CrudField("branch_id", "Branch", CrudFieldKind.BRANCH),
                CrudField("ip_address", "Local IP (optional)", CrudFieldKind.TEXT),
                CrudField("comm_key", "Comm Key (optional)", CrudFieldKind.TEXT),
                // The office's public IP(s), comma-separated (a CIDR range too);
                // once set, the server refuses this serial from anywhere else.
                // The web's AttendanceDevices "Allowed public IP" (react ebca50f3).
                CrudField("allowed_ips", "Allowed public IP (optional)", CrudFieldKind.TEXT),
                CrudField(
                    "status", "Status", CrudFieldKind.CHOICE, default = "1",
                    choices = listOf(SelectorOption("1", "On"), SelectorOption("0", "Off")),
                ),
            ),
        ),
        // ---- Labour Items (not HRM, but the same engine) ----
        // The web's LabourCategoryAdd/LabourItemAdd (react b1cfc84): one page
        // for New and Edit, prefilled from the list row — the API has no edit
        // endpoint, exactly the FROM_LIST setup tabs' shape. Duplicate names
        // and refused deletes come back as success:false at HTTP 422 with the
        // reason. Units come from the product unit list rather than a second
        // list of the same units.
        // Import → HS Codes: one upsert endpoint for add and edit, the row
        // posted as {rows:[{id?, code, description, cd…at, effective_from}]};
        // rates are percents. Refusals (a duplicate code) come back as 422.
        HrmCrudSpec(
            key = com.example.cashbookbd.importmgmt.ImportMenu.HS_CODES_KEY,
            title = "HS Code",
            anyOf = listOf(com.example.cashbookbd.importmgmt.ImportMenu.PERM_SETUP),
            listPath = "import/hs-code/list",
            storePath = "import/hs-code/save",
            updatePath = "import/hs-code/save",
            updateStyle = CrudUpdateStyle.BODY_ID,
            editFetch = CrudEditFetch.FROM_LIST,
            bodyListKey = "rows",
            fields = listOf(
                CrudField("code", "HS Code", CrudFieldKind.TEXT, required = true),
                CrudField("description", "Description", CrudFieldKind.TEXT),
                CrudField("cd", "CD %", CrudFieldKind.NUMBER, default = "0"),
                CrudField("rd", "RD %", CrudFieldKind.NUMBER, default = "0"),
                CrudField("sd", "SD %", CrudFieldKind.NUMBER, default = "0"),
                CrudField("vat", "VAT %", CrudFieldKind.NUMBER, default = "0"),
                CrudField("ait", "AIT %", CrudFieldKind.NUMBER, default = "0"),
                CrudField("at", "AT %", CrudFieldKind.NUMBER, default = "0"),
                CrudField("effective_from", "Effective From", CrudFieldKind.DATE),
            ),
        ),
        HrmCrudSpec(
            key = "labourCategories",
            title = "Labour Category",
            anyOf = listOf("labour.category.edit"),
            listPath = "labour-setup/categories",
            storePath = "labour-setup/categories/store",
            updatePath = "labour-setup/categories/update",
            updateStyle = CrudUpdateStyle.PATH_ID,
            editFetch = CrudEditFetch.FROM_LIST,
            fields = listOf(
                CrudField("name", "Category Name", CrudFieldKind.TEXT, required = true),
                CrudField("description", "Category Description", CrudFieldKind.TEXT),
                CrudField("status", "Status", CrudFieldKind.CHOICE, default = "1", choices = ACTIVE_INACTIVE),
            ),
        ),
        HrmCrudSpec(
            key = "labourItems",
            title = "Labour Item",
            anyOf = listOf("labour.item.edit"),
            listPath = "labour-setup/items",
            storePath = "labour-setup/items/store",
            updatePath = "labour-setup/items/update",
            updateStyle = CrudUpdateStyle.PATH_ID,
            editFetch = CrudEditFetch.FROM_LIST,
            fields = listOf(
                // Category first, like the web form — the item belongs to it.
                CrudField(
                    "lab_cat_id", "Category", CrudFieldKind.DDL, required = true,
                    sourcePath = "labour-setup/categories/ddl",
                ),
                CrudField("name", "Item Name", CrudFieldKind.TEXT, required = true),
                CrudField("description", "Item Description", CrudFieldKind.TEXT),
                CrudField(
                    "unit_id", "Unit", CrudFieldKind.DDL, required = true,
                    sourcePath = "product/unit/ddl",
                ),
                CrudField("purchase_price", "Rate", CrudFieldKind.NUMBER),
                CrudField("status", "Status", CrudFieldKind.CHOICE, default = "1", choices = ACTIVE_INACTIVE),
            ),
        ),

        // ---- Hotel setup ----------------------------------------------------
        // The master data the booking screens hang off. Kept on this engine
        // rather than a hotel one of its own: the four forms are plain fields
        // over plain endpoints, which is exactly what it is for.
        HrmCrudSpec(
            key = "hotelBuildings",
            title = "Building",
            anyOf = listOf("hotel.building.view"),
            listPath = "hotel-setup/buildings",
            storePath = "hotel-setup/buildings/store",
            updatePath = "hotel-setup/buildings/update",
            updateStyle = CrudUpdateStyle.PATH_ID,
            editFetch = CrudEditFetch.ENDPOINT,
            editPath = "hotel-setup/buildings/edit",
            fields = listOf(
                CrudField("name", "Building Name", CrudFieldKind.TEXT, required = true),
                CrudField("code", "Code", CrudFieldKind.TEXT),
                CrudField("address", "Address", CrudFieldKind.TEXT),
                CrudField("notes", "Notes", CrudFieldKind.TEXT),
                CrudField("sort_order", "Sort Order", CrudFieldKind.NUMBER, default = "1"),
                CrudField("status", "Status", CrudFieldKind.CHOICE, default = "1", choices = ACTIVE_INACTIVE),
            ),
        ),
        HrmCrudSpec(
            key = "hotelFloors",
            title = "Floor",
            anyOf = listOf("hotel.floor.view"),
            listPath = "hotel-setup/floors",
            storePath = "hotel-setup/floors/store",
            updatePath = "hotel-setup/floors/update",
            updateStyle = CrudUpdateStyle.PATH_ID,
            editFetch = CrudEditFetch.ENDPOINT,
            editPath = "hotel-setup/floors/edit",
            fields = listOf(
                // The building a floor sits in cannot be changed after the fact
                // — the update endpoint does not accept it — but it has to be
                // asked on the way in, so the field stands and the server
                // simply ignores it on an edit.
                CrudField(
                    "building_id", "Building", CrudFieldKind.DDL, required = true,
                    sourcePath = "hotel-setup/buildings/ddl",
                ),
                CrudField("name", "Floor Name", CrudFieldKind.TEXT, required = true),
                CrudField("floor_no", "Floor Number", CrudFieldKind.NUMBER),
                CrudField("notes", "Notes", CrudFieldKind.TEXT),
                CrudField("status", "Status", CrudFieldKind.CHOICE, default = "1", choices = ACTIVE_INACTIVE),
            ),
        ),
        HrmCrudSpec(
            key = "hotelRoomTypes",
            title = "Room Type",
            anyOf = listOf("hotel.room.type.view"),
            listPath = "hotel-setup/room-types",
            storePath = "hotel-setup/room-types/store",
            updatePath = "hotel-setup/room-types/update",
            updateStyle = CrudUpdateStyle.PATH_ID,
            editFetch = CrudEditFetch.ENDPOINT,
            editPath = "hotel-setup/room-types/edit",
            fields = listOf(
                CrudField("name", "Room Type Name", CrudFieldKind.TEXT, required = true),
                CrudField("code", "Code", CrudFieldKind.TEXT),
                // What a room of this type is sold as. "Both" leaves the choice
                // to the booking; a dormitory is sold by the seat.
                CrudField(
                    "default_sale_mode", "Sold As", CrudFieldKind.CHOICE, default = "whole",
                    choices = listOf(
                        SelectorOption("whole", "Whole room"),
                        SelectorOption("seat", "By the seat"),
                        SelectorOption("both", "Either"),
                    ),
                ),
                CrudField("capacity", "Capacity (guests)", CrudFieldKind.NUMBER),
                CrudField("default_seat_count", "Seats Per Room", CrudFieldKind.NUMBER),
                CrudField("default_whole_rent", "Whole Room Rent", CrudFieldKind.NUMBER),
                CrudField("default_seat_rent", "Per Seat Rent", CrudFieldKind.NUMBER),
                // Read at billing time. update() writes `vat_rate ?? 0`, so a
                // form without it zeroes the rate on every save (web
                // RoomTypesTab.tsx:306-318).
                CrudField("vat_rate", "VAT %", CrudFieldKind.NUMBER),
                CrudField("description", "Description", CrudFieldKind.TEXT),
                CrudField("sort_order", "Sort Order", CrudFieldKind.NUMBER, default = "1"),
                CrudField("status", "Status", CrudFieldKind.CHOICE, default = "1", choices = ACTIVE_INACTIVE),
            ),
        ),
        HrmCrudSpec(
            key = "hotelFacilities",
            title = "Facility",
            anyOf = listOf("hotel.resource.view"),
            listPath = "hotel-setup/facilities",
            storePath = "hotel-setup/facilities/store",
            updatePath = "hotel-setup/facilities/update",
            updateStyle = CrudUpdateStyle.PATH_ID,
            editFetch = CrudEditFetch.ENDPOINT,
            editPath = "hotel-setup/facilities/edit",
            fields = listOf(
                CrudField("name", "Facility", CrudFieldKind.TEXT, required = true),
                // Slugged from the name when left blank; it is what the
                // standard-list seed matches on, so "Wi-Fi" and "wi_fi" are
                // one code, not two.
                CrudField("code", "Short Code", CrudFieldKind.TEXT),
                // "Either" first: most facilities are neither a bedroom's nor
                // a hall's alone.
                CrudField(
                    "applies_to", "Offered On", CrudFieldKind.CHOICE, default = "both",
                    choices = listOf(
                        SelectorOption("both", "Either — a room or a hall"),
                        SelectorOption("room", "Rooms only"),
                        SelectorOption("hall", "Halls only"),
                    ),
                ),
                CrudField("sort_order", "Order", CrudFieldKind.NUMBER, default = "0"),
                CrudField("status", "Status", CrudFieldKind.CHOICE, default = "1", choices = ACTIVE_INACTIVE),
            ),
        ),
        HrmCrudSpec(
            key = "hotelSlots",
            title = "Shift",
            anyOf = listOf("hotel.resource.view"),
            listPath = "hotel-setup/slots",
            storePath = "hotel-setup/slots/store",
            updatePath = "hotel-setup/slots/update",
            updateStyle = CrudUpdateStyle.PATH_ID,
            editFetch = CrudEditFetch.ENDPOINT,
            editPath = "hotel-setup/slots/edit",
            fields = listOf(
                CrudField("name", "Shift", CrudFieldKind.TEXT, required = true),
                // Lower-cased by the server; two of one name are two rows a
                // clerk cannot tell apart on a dropdown.
                CrudField("code", "Code", CrudFieldKind.TEXT, required = true),
                // An evening sitting by default — the one every community
                // centre sells first, and a form that opens on 00:00-00:00 is
                // one nobody can save.
                CrudField("start_time", "Starts", CrudFieldKind.TIME, required = true, default = "18:00"),
                CrudField("end_time", "Ends", CrudFieldKind.TIME, required = true, default = "23:00"),
                // A sitting that runs past midnight ends after it starts only
                // with this ticked; the server says so in its own words.
                CrudField(
                    "ends_next_day", "Ends Next Day", CrudFieldKind.CHOICE, default = "0",
                    choices = YES_NO,
                ),
                CrudField("sort_order", "Order", CrudFieldKind.NUMBER, default = "0"),
                CrudField("status", "Status", CrudFieldKind.CHOICE, default = "1", choices = ACTIVE_INACTIVE),
            ),
        ),
        HrmCrudSpec(
            key = "hotelChargeTypes",
            title = "Charge Type",
            anyOf = listOf("hotel.charge.type.view"),
            listPath = "hotel-setup/charge-types",
            // UPSERT on the code: there is no update endpoint, and store()
            // matches on (company, code) — so editing a shipped type writes
            // this company's own row over it, exactly as on the web.
            storePath = "hotel-setup/charge-types/store",
            updatePath = "hotel-setup/charge-types/store",
            updateStyle = CrudUpdateStyle.BODY_ID,
            editFetch = CrudEditFetch.FROM_LIST,
            fields = listOf(
                CrudField("name", "Charge Name", CrudFieldKind.TEXT, required = true),
                // Normalised server-side into a slug, because this string is
                // what a folio line and a tax rate are matched on. Locked on an
                // existing type, as on the web (ChargeTypesTab codeLocked): store()
                // upserts on the code, so a changed code wrote a second type
                // instead of editing this one.
                CrudField("code", "Code", CrudFieldKind.TEXT, required = true, lockedOnEdit = true),
                // The income head it earns into. store() writes `coa4_id ?: null`
                // and `vat_rate ?? 0` on every save, so leaving either off the
                // form wiped them. The heads ride inside the charge-type list
                // response as `heads` ("#heads" = read that key, see
                // HrmRepository.getDdlOptions); blank = Hotel Other Income.
                // Web ChargeTypesTab.tsx:77-98, 289-324.
                CrudField(
                    "coa4_id", "Earns into", CrudFieldKind.DDL,
                    sourcePath = "hotel-setup/charge-types#heads",
                ),
                CrudField("default_rate", "Default Rate", CrudFieldKind.NUMBER),
                CrudField("vat_rate", "VAT %", CrudFieldKind.NUMBER),
                CrudField(
                    "by_hand", "Can Be Added By Hand", CrudFieldKind.CHOICE, default = "1",
                    choices = YES_NO,
                ),
                CrudField("sort_order", "Sort Order", CrudFieldKind.NUMBER, default = "50"),
                CrudField("status", "Status", CrudFieldKind.CHOICE, default = "1", choices = ACTIVE_INACTIVE),
            ),
        ),
    )

    private val byKey: Map<String, HrmCrudSpec> = all.associateBy { it.key }

    fun byKey(key: String?): HrmCrudSpec? = key?.let { byKey[it] }
}
