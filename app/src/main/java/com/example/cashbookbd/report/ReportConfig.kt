package com.example.cashbookbd.report

import com.example.cashbookbd.session.Permission
import com.example.cashbookbd.session.Permissions
import com.example.cashbookbd.session.WILDCARD_PERMISSION

enum class ReportMethod { GET, POST }

/**
 * How the generic parser should extract rows from a report's payload. Most
 * reports are [NORMAL] (an array under a known key, or a top-level array); a few
 * legacy endpoints return unusual shapes and opt into a dedicated mode.
 */
enum class ReportResponseShape {
    /** Array under a known key, or a top-level array (the default). */
    NORMAL,

    /**
     * An object of `{ "1": scalar, "2": scalar, … }` (IMEI Stock) — each entry
     * becomes a one-cell row. `[]` when empty.
     */
    KEYED_SCALARS,

    /**
     * A nested `{ group: { subgroup: [rows] } }` map with dynamic string keys
     * (Labour Ledger) — flattened into the underlying rows.
     */
    NESTED_GROUPS,

    /**
     * An object of `{ "<id>": {row}, … }` keyed by a dynamic id (Requisition
     * Comparison) — each entry's object becomes one row. `[]` when empty.
     */
    KEYED_OBJECTS,
}

/** Date wire format expected by a report's API. */
enum class ReportDateStyle {
    /** `yyyy-MM-dd` (newer endpoints). */
    API,

    /** `dd/MM/yyyy` (legacy endpoints). */
    DISPLAY,
}

/**
 * The filter UX a report needs. Only a subset is wired into the generic engine
 * today (see [ReportConfig.isGenericSupported]); the rest are listed so the
 * registry is complete and the menu renders correctly, and can be built out
 * incrementally.
 */
enum class ReportFilterType {
    BRANCH_DATE_RANGE,
    BRANCH_END_DATE,
    /** Branch picker only, no dates (e.g. HRM Loan Balance). */
    BRANCH_ONLY,
    /** Branch + month + year sent as separate params (HRM monthly summaries). */
    BRANCH_MONTH_YEAR,
    /** Branch + year only (HRM salary sheet). */
    BRANCH_YEAR,
    BRANCH_LEDGER_DATE_RANGE,
    BRANCH_PRODUCT_DATE_RANGE,
    BRANCH_PRODUCT_ONLY,
    BRANCH_CATEGORY_DATE_RANGE,
    BRANCH_BRAND_CATEGORY_PRODUCT_DATE_RANGE,
    BRANCH_REPORT_TYPE_END_DATE,
    BRANCH_DATE_RANGE_WITH_OPTIONAL_PRODUCT,
    BRANCH_EMPLOYEE_INSTALLMENT,
    BRANCH_CUSTOMER_INSTALLMENT,
    COLLECTION_SHEET,
    GROUP_REPORT,
}

/** One selectable option in a report's single-select choice dropdown. */
data class ReportChoice(
    val label: String,
    val value: String,
)

/**
 * Where a report's rows carry their voucher attachments. [imageKey] holds the
 * pipe-separated file names (`main_trx_master.voucher_image`); the branch
 * context comes from [branchPadKey] (already zero-padded, Cash Book style) or,
 * failing that, [branchIdKey] (a raw id the client pads to 4). The raw keys are
 * hidden from the text table — the thumbnails column replaces them, gated on
 * the branch's `show_voucher_image` switch like the web.
 */
data class ReportVoucherImages(
    val imageKey: String = "voucher_image",
    val branchIdKey: String? = "branch_id",
    val branchPadKey: String? = null,
)

/**
 * Two adjacent data columns rendered as ONE stacked cell — the [topKey] value on
 * top, the [bottomKey] value beneath — mirroring the web's combined column (e.g.
 * the Loan Ledger's "Vr No & Date": the voucher number over its date). The merged
 * column takes the [topKey]'s position and [header]; the [bottomKey] column drops.
 */
data class ReportStackedColumn(
    val header: String,
    val topKey: String,
    val bottomKey: String,
    /** Reformat the bottom value from a yyyy-MM-dd wire date to dd/MM/yyyy. */
    val bottomIsDate: Boolean = false,
)

/**
 * A client-computed running-balance column, the web's Product In Out "Stock":
 * seeded from the payload's sibling `opening` object (first non-blank of
 * [openingKeys]), then per detail row `+= Σ addKeys − Σ subtractKeys`. A
 * synthetic Opening row leads the table — the web renders that row even when
 * no opening exists — carrying the word "Opening" in [labelCellKey]'s column.
 */
data class ReportRunningBalance(
    val openingKeys: List<String>,
    val addKeys: List<String>,
    val subtractKeys: List<String>,
    /** The computed column's row key. */
    val columnKey: String = "stock",
    /** The opening figure's own column (dash on every detail row). */
    val openingColumnKey: String = "opening",
    /** Which column carries the word "Opening" on the synthetic first row. */
    val labelCellKey: String = "vr_no",
)

/**
 * A row appended under the report's rows from a number at [path] (a dot path
 * into the payload), shown only when that number is not nought: [label] in
 * [labelColumn], the number in [valueColumn]. Product Profit Summary's
 * "Discount & other adjustments", which brings the total onto the P&L's
 * Gross Profit.
 */
data class ReportExtraRow(
    val path: String,
    val labelColumn: String,
    val label: String,
    val valueColumn: String,
)

/**
 * A single-select dropdown filter some reports need (e.g. Bank Information's
 * balance/loan type). The chosen [ReportChoice.value] is sent under [paramKey].
 */
/**
 * Columns that open a screen for their row, like the lists' cell link:
 * [routePrefix] is followed by the row's [idKey] and [labelKey], URL-encoded.
 */
data class ReportCellLink(
    val columns: List<String>,
    val routePrefix: String,
    val idKey: String,
    val labelKey: String,
    /** Adds `?<this>=<the report's end date, yyyy-MM-dd>` to the route (Area-wise Balance's As-of). */
    val endDateQuery: String? = null,
)

data class ReportChoiceParam(
    val paramKey: String,
    val label: String,
    val options: List<ReportChoice>,
)

/**
 * One entry in the Reports menu, mirroring the web app's `REPORT_MENU`.
 *
 * The date/branch parameter names differ across the legacy PHP endpoints, so
 * each report declares its own [branchParam], [startParam], [endParam],
 * [dateStyle] and any [extraParams]. This lets a single generic repository build
 * the correct request for every report in the date-range family without a
 * per-report code path.
 *
 * [native] reports are handed to a hand-built screen instead of the generic
 * engine (Cash Book, Ledger).
 */
data class ReportConfig(
    val key: String,
    val title: String,
    val routeName: String,
    val webPath: String,
    val anyOf: List<String>,
    val endpointKey: String,
    val method: ReportMethod,
    val filterType: ReportFilterType,
    val native: Boolean = false,
    /** Null = no branch is sent (the Material Issue reports read the whole company, like the web). */
    val branchParam: String? = "branch_id",
    val startParam: String? = "start_date",
    val endParam: String? = "end_date",
    /** Optional second date-key pair some endpoints expect alongside the first. */
    val altStartParam: String? = null,
    val altEndParam: String? = null,
    val dateStyle: ReportDateStyle = ReportDateStyle.API,
    val extraParams: Map<String, String> = emptyMap(),
    /**
     * When set, the filter shows a searchable ledger/party picker and sends the
     * chosen id under this key (e.g. "ledger_id", "party_id"). Enables the
     * ledger/party report family in the generic engine.
     */
    val ledgerParam: String? = null,
    /** False when the ledger picker is optional (report runs branch-wide without it). */
    val ledgerRequired: Boolean = true,
    /**
     * When set, the filter shows a single-select dropdown (e.g. report type) and
     * sends the chosen value under [ReportChoiceParam.paramKey].
     */
    val choiceParam: ReportChoiceParam? = null,
    /**
     * Extra remote dropdown filters (category, brand, product, somity, labour)
     * this report needs beyond branch/date/ledger/choice.
     */
    val selectors: List<ReportSelector> = emptyList(),
    /**
     * When set, the filter shows a month/year picker and sends `MM/yyyy` under
     * this key (Collection Sheet's `month_year`).
     */
    val monthYearParam: String? = null,
    /** Separator [monthYearParam] uses between month and year ("-" = `MM-yyyy`). */
    val monthYearSeparator: String = "/",
    /** Send the month as `yyyy-MM` (Collection Date) instead of `MM<sep>yyyy`. */
    val monthYearIso: Boolean = false,
    /**
     * When set (with [yearParam]), the month/year picker sends the month number
     * ("1".."12") under this key and the year under [yearParam] — the HRM
     * monthly-summary endpoints take them as two separate params.
     */
    val monthParam: String? = null,
    /**
     * Year param key. With [monthParam] it pairs with the month/year picker;
     * alone it shows a year-only picker (HRM salary sheet's `year_id`).
     */
    val yearParam: String? = null,
    /**
     * Which parent section lists this report. The Reports home shows only
     * [SECTION_REPORTS]; HRM report screens live in the HRM section but reuse
     * this registry and the generic engine.
     */
    val section: String = SECTION_REPORTS,
    /** What the Start Date opens on: the business date, or a wider window. */
    val startDateDefault: StartDateDefault = StartDateDefault.TRANSACTION_DATE,
    /** How the generic parser should read this report's payload. */
    val responseShape: ReportResponseShape = ReportResponseShape.NORMAL,
    /** Column header for a [ReportResponseShape.KEYED_SCALARS] report (e.g. "IMEI"). */
    val scalarLabel: String = "Value",
    /**
     * Raw API row keys to drop from the rendered table (case-insensitive), e.g.
     * internal id columns the user doesn't need to see.
     */
    val hiddenColumns: List<String> = emptyList(),
    /**
     * Overrides a column's header text, keyed by the raw API row key
     * (case-insensitive). Without an entry the header is derived from the key
     * ("unit_sale_rate" -> "Unit Sale Rate"); use this to shorten headers that
     * are too wide for a phone ("unit_sale_rate" -> "Sale Rate").
     */
    val columnLabels: Map<String, String> = emptyMap(),
    /**
     * Column substitutions, keyed by the target raw API row key (case-insensitive):
     * when the row's paired source key is non-blank, its value replaces the target
     * cell's text. Mirrors the web's "show X in place of Y" cases — Ledger Details'
     * Description (`transaction_name`) showing the voucher's `cash_transaction_type`
     * ("Cash Received" / "Cash Payment") instead (web 81b824c0).
     */
    val replaceLabels: Map<String, String> = emptyMap(),
    /**
     * Exact cell-text substitutions applied to the finished cells, keyed by the
     * text as it arrived. The web's shortened voucher labels ("Cash Received" →
     * "Received", "Cash Payment" → "Payment" — web c28dc0e1).
     */
    val replaceValues: Map<String, String> = emptyMap(),
    /**
     * Ledger Details' own computed money column (web 333f6a6e / d3d4eaff): the
     * settlement leg of an invoice voucher, signed (purchase cash −, sale cash
     * +), with the Debit/Credit cells left blank on those rows. Set to the raw
     * key the cell should take (e.g. "inv_amt").
     */
    val invoiceAmountColumn: String? = null,
    /**
     * Raw API row keys in the order the WEB table shows its columns
     * (case-insensitive). Without this the columns follow the server's key
     * order; keys not listed here trail behind the listed ones, still in
     * server order.
     */
    val columnOrder: List<String> = emptyList(),
    /**
     * Raw API row keys summed into a bold footer Total row (case-insensitive),
     * mirroring the web tables' tfoot. Empty = no footer.
     */
    val totalColumns: List<String> = emptyList(),
    /** The footer row's left label ("Total", "Grand Total", "Summary"…). */
    val totalRowLabel: String = "Total",
    /**
     * The Ledger Details footer, rebuilt the web's way (2026-11): Opening ·
     * Pur. Qty · Sal. Qty · Pur. Amt · Sal. Amt · Inv. Amt · Debit · Credit ·
     * Closing, computed from the table's own rows and the summary, in one
     * right-aligned line instead of a figure under each column.
     */
    val ledgerFooter: Boolean = false,
    /**
     * A free-text Search box over the returned rows (product name or code), the
     * way the web's Stock Details narrows its list in the browser. Applied when
     * Apply is pressed, never per keystroke.
     */
    val searchFilter: Boolean = false,
    /** The Search box's hint; ignored when [searchFilter] is false. */
    val searchFilterHint: String = "Search product name or code…",
    /**
     * When set, the Search box's text is ALSO sent to the endpoint under this
     * key, so the server narrows — the web's Product Stock posts `product_name:
     * search` (475c6ce5). Null keeps the box browsing-only, filtering the rows
     * already in hand (Closing Stock / Stock Details).
     */
    val searchParam: String? = null,
    /**
     * The cell that should read "CODE - NAME" (e.g. `product_name`). The code
     * columns below are folded into it and hidden, so no separate Code column
     * appears. Null leaves product cells as the server sends them.
     */
    val productLabelColumn: String? = null,
    /** Where the code may be found; tried in order, case-insensitive. */
    val productCodeColumns: List<String> = listOf("code", "product_code"),
    /** Raw keys whose column should be drawn wide (long names, descriptions). */
    val wideColumns: List<String> = emptyList(),
    /** Raw keys whose column should be drawn narrow (unit, a short flag). */
    val narrowColumns: List<String> = emptyList(),
    /** Exact column widths in dp, by raw key (wins over wide/narrow). */
    val columnWidths: Map<String, Int> = emptyMap(),
    /**
     * Raw keys always drawn left-aligned, even when their values begin with a
     * number (a product name like "1 PPR pipe" would otherwise read as numeric
     * and be right-aligned).
     */
    val leftAlignColumns: List<String> = emptyList(),
    /**
     * Raw API row keys (case-insensitive) whose zero value should render as "-"
     * instead of "0" — e.g. Product Stock's opening/in/out/balance amounts. Their
     * non-zero values also carry the [unitColumn] suffix when one is set.
     */
    val zeroDashColumns: List<String> = emptyList(),
    /**
     * Raw API row key holding a per-row unit (e.g. "nos", "kg"). When set, the
     * unit is appended to each [zeroDashColumns] amount ("1 nos") and its own
     * column is not shown separately.
     */
    val unitColumn: String? = null,
    /**
     * Raw API row keys (case-insensitive) rendered verbatim — no numeric
     * formatting. For digit-only codes that are labels, not amounts (e.g. an
     * employee serial "007", which must not become "7").
     */
    val textColumns: List<String> = emptyList(),
    /**
     * Raw API row keys (case-insensitive) holding a vehicle number — printed in
     * capitals through the shared formatter (web 515b1071), display only.
     */
    val vehicleColumns: List<String> = emptyList(),
    /**
     * Raw API row keys (case-insensitive) holding a party's mobile number —
     * grouped by the branch's `mobile_number_format` pattern for display
     * (dc17c5a). Put them in [textColumns] too, or the number formats as an
     * amount first.
     */
    val phoneColumns: List<String> = emptyList(),
    /**
     * Raw API row keys (case-insensitive) holding a month code ("MMYYYY" or
     * "MM-YYYY"), rendered as "Sep 2025". Falls back to the raw text when the
     * value doesn't match either pattern.
     */
    val monthColumns: List<String> = emptyList(),
    /**
     * Raw API row keys (case-insensitive) holding a `yyyy-MM-dd` (or ISO
     * datetime) date, rendered as `dd/MM/yyyy` the way the web reformats its
     * date cells. Anything that does not parse passes through verbatim.
     */
    val dateColumns: List<String> = emptyList(),
    /** A client-computed running balance (Product In Out's Stock column). */
    val runningBalance: ReportRunningBalance? = null,
    /**
     * Highlight rules (the "phrase → coloured border" list): ordered fallback
     * dot-paths into the raw row JSON whose first non-blank value is the text
     * the rules match against. Numeric segments index arrays, e.g.
     * "acc_transaction_master.0.acc_transaction_details.0.remarks".
     */
    val highlightPaths: List<String> = emptyList(),
    /**
     * Closure Stock / Stock Details / Product Stock: the report follows the
     * login's own branch, so no Branch box is drawn (web 475c6ce5). The request
     * still carries the branch id — it comes from the session, not a picker.
     */
    val hideBranchField: Boolean = false,
    /**
     * A picked Product is a STRICT narrowing, not a hint (web 475c6ce5): the
     * answer is narrowed to that one product before grouping, so the band
     * headings, group totals and Grand Total all follow it. The id decides
     * whenever a row carries one; the picked label is the fallback for a
     * payload that arrives without ids.
     */
    val strictProductNarrowing: Boolean = false,
    /**
     * Raw row key of the column that shows the matched text and receives the
     * coloured box. When a row lacks this key but a [highlightPaths] value
     * exists (Purchase Ledger's nested notes), a cell is appended so the text
     * is visible. Also rendered verbatim, like [textColumns].
     */
    val highlightColumn: String? = null,
    /**
     * When set, the rows' voucher attachments become a tappable thumbnail
     * column (shown only while the branch's `show_voucher_image` is on).
     */
    val voucherImages: ReportVoucherImages? = null,
    /** Rows carry an ACTION column whose pencil opens the voucher's own screen. */
    val voucherEdit: Boolean = false,
    /**
     * Adjacent column pairs to render as ONE stacked cell (top value over bottom),
     * e.g. the Loan Ledger's "Vr No & Date". Empty = no merging.
     */
    val stackedColumns: List<ReportStackedColumn> = emptyList(),
    /**
     * Bands the rows by this column, falling back to "Others" where it is
     * blank (Closing Stock's category grouping — web 717ef8c9). Sorted, not
     * a real section header: the column stays visible so the group reads
     * without a second table-rendering mode. Null = no banding.
     */
    val groupByColumn: String? = null,
    /**
     * Closing Stock / Stock Details: one "{band} Total Tk." row under each
     * [groupByColumn] band carrying its quantity, weighted rate and value.
     */
    val stockGroupSummary: Boolean = false,
    /**
     * The summary tiles to show, raw summary key → label, in this order.
     * Empty = every scalar the payload's summary carries.
     */
    val summaryLabels: Map<String, String> = emptyMap(),
    /** No summary tiles when the rows hold more than one value in this column (kilos and pieces don't add). */
    val summaryOneUnitColumn: String? = null,
    /** A last row read from the payload: the web's adjustment line under the rows. */
    val extraRow: ReportExtraRow? = null,
    /** Columns whose cells open a screen for the row (LC Status → the file's stages). */
    val cellLink: ReportCellLink? = null,
    /**
     * Adds figures the web works out in the browser (a percentage, a grade) to
     * each raw row before it is rendered. Runs on a copy, NORMAL shape only.
     */
    val rowAugment: ((com.google.gson.JsonObject) -> Unit)? = null,
) {
    /** True when the generic filter → result flow can run this report today. */
    val isGenericSupported: Boolean
        get() = !native && (
            filterType in GENERIC_FILTER_TYPES ||
                ledgerParam != null ||
                selectors.isNotEmpty() ||
                monthYearParam != null ||
                monthParam != null ||
                yearParam != null
            )

    /** True when this report needs the searchable ledger/party picker. */
    val usesLedger: Boolean get() = ledgerParam != null

    /** True when this report needs the single-select choice dropdown. */
    val usesChoice: Boolean get() = choiceParam != null

    /** True when this report needs the month/year picker (single or split params). */
    val usesMonthYear: Boolean get() = monthYearParam != null || monthParam != null

    /** True when this report needs only a year picker (no month). */
    val usesYearOnly: Boolean get() = yearParam != null && monthParam == null

    companion object {
        /** [section] of reports listed under the Reports parent menu. */
        const val SECTION_REPORTS = "reports"

        /** [section] of reports listed under the HRM parent menu. */
        const val SECTION_HRM = "hrm"

        /** [section] of reports listed under the Requisition parent menu. */
        const val SECTION_REQUISITION = "requisition"

        /** Listed by the Branch Transfer section, not the Reports home. */
        const val SECTION_BRANCH_TRANSFER = "branch_transfer"

        private val GENERIC_FILTER_TYPES = setOf(
            ReportFilterType.BRANCH_DATE_RANGE,
            ReportFilterType.BRANCH_END_DATE,
            ReportFilterType.BRANCH_ONLY,
            ReportFilterType.BRANCH_REPORT_TYPE_END_DATE,
            ReportFilterType.GROUP_REPORT,
        )
    }

    /** What the Start Date field opens on, before the clerk touches it. */
    enum class StartDateDefault {
        /** The backend's business date — a one-day window (the default). */
        TRANSACTION_DATE,

        /** The 1st of the business date's month — "the month so far". */
        MONTH_FIRST,

        /** January 1st of the business date's year — "the year so far". */
        YEAR_FIRST,
    }
}

/** Attendance status filter shared by the HRM attendance reports. */
private val HRM_STATUS_CHOICES = listOf(
    ReportChoice("All Status", ""),
    ReportChoice("Present", "present"),
    ReportChoice("Absent", "absent"),
    ReportChoice("Half Day", "half_day"),
    ReportChoice("Leave", "leave"),
    ReportChoice("Holiday", "holiday"),
    ReportChoice("Weekly Holiday", "weekly_holiday"),
    ReportChoice("Late", "late"),
    ReportChoice("Early Out", "early_out"),
    ReportChoice("Pending", "pending"),
)

/** Internal id/flag columns dropped from the attendance-entry report tables. */
private val HRM_ATTENDANCE_HIDDEN = listOf(
    "id", "company_id", "employee_id", "branch_id", "shift_id", "attendance_policy_id",
    "default_shift_id", "attendance_shift_id", "roster_id", "roster_shift_id",
    "leave_date_id", "leave_pay_status", "is_leave_day", "is_manual", "is_night_shift",
    "requires_approval", "attendance_source", "approved_by", "approved_at",
    "rejected_by", "rejected_at", "approval_remarks", "rejection_reason",
    "overtime_eligible", "daily_wage", "ot_rate", "standard_work_minutes",
    "grace_minutes", "shift_start_time", "shift_end_time", "late_minutes",
    "early_out_minutes", "created_by", "updated_by", "created_at", "updated_at",
)

/**
 * The Daily Attendance Report also drops ID (employee_serial) and Branch, which
 * the user does not want in that table — branch is redundant once filtered, and
 * the serial adds noise. Scoped to this report so the other HRM tables keep them.
 */
private val HRM_ATTENDANCE_REPORT_HIDDEN =
    HRM_ATTENDANCE_HIDDEN + listOf(
        "employee_serial", "branch_name",
        // The web's daily table never shows these; they belong to the
        // overtime report (which keeps its own hidden list).
        "overtime_minutes", "overtime_amount", "remarks",
        "employment_type", "is_other_branch", "leave_type_name",
    )

/** Header overrides for the attendance-entry report tables. */
private val HRM_ATTENDANCE_LABELS = mapOf(
    "attendance_date" to "Date",
    "employee_serial" to "ID",
    "employee_name" to "Employee",
    "branch_name" to "Branch",
    "shift_name" to "Shift",
    "in_time" to "In",
    "out_time" to "Out",
    "work_minutes" to "Minutes",
    "overtime_minutes" to "OT Min",
    "overtime_amount" to "OT Amount",
    "approval_status" to "Approval",
)

/**
 * The web ClosingStockReport's visible columns. `category` stays visible —
 * banded by it (717ef8c9) — but `brand` is still internal-only: it is read
 * as the fallback group name where a product has no category, never shown
 * as its own column.
 */
private val CLOSING_STOCK_HIDDEN = listOf(
    "id", "vr_no", "brand", "prodct_detls_id", "purchase_pct",
)

private val CLOSING_STOCK_LABELS = mapOf(
    "category" to "Category",
    "product_name" to "Product Details",
    "stock" to "Stock Qty",
    "rate" to "Rate (Tk.)",
    "total_stock" to "Total (Tk.)",
)

/** The web daily-attendance table's column order (ID/Branch stay hidden here). */
private val HRM_ATTENDANCE_WEB_ORDER = listOf(
    "attendance_date", "employee_name", "shift_name",
    "in_time", "out_time", "work_minutes", "status", "approval_status",
)

/** Status filter shared by the two installment reports (blank = all statuses). */
private val INSTALLMENT_STATUS_CHOICE = ReportChoiceParam(
    paramKey = "status",
    label = "Select Status",
    options = listOf(
        ReportChoice("All", ""),
        ReportChoice("Overdue", "overdue"),
        ReportChoice("Pending", "pending"),
        ReportChoice("Upcoming", "upcoming"),
        ReportChoice("Partial", "partial"),
    ),
)

/** The Import Register's status filter (web IMPORT_STATUSES; blank = all). */
private val IMPORT_STATUS_CHOICE = ReportChoiceParam(
    paramKey = "status",
    label = "Status",
    options = listOf(ReportChoice("All statuses", "")) +
        com.example.cashbookbd.importmgmt.ImportMenu.STATUS_LABELS.map { (code, label) -> ReportChoice(label, code) },
)

/**
 * The Reports menu registry and its permission rules. Mirrors the web app's
 * `reportMenu.ts` and `REPORTS_PARENT_PERMISSIONS`.
 */
object ReportMenu {

    /**
     * Any of these grants access to the Reports parent section (the route gate):
     * the web's reports parent list, kept once in MenuPermissions.map["reports"].
     */
    val PARENT_PERMISSIONS: List<String> =
        com.example.cashbookbd.session.MenuPermissions.map["reports"].orEmpty()

    val all: List<ReportConfig> = listOf(

        // The two accounts reports the web lists at the top of Reports
        // (acd3d4f5). Both are bespoke screens under ui/accounts: the ageing
        // buckets and the editable credit terms, and the audit trail's
        // per-field change list, do not fit the generic table.
        ReportConfig(
            key = "ageing",
            title = "Ageing",
            routeName = "ReportAgeing",
            webPath = "/reports/ageing",
            anyOf = listOf("ageing.report.view"),
            endpointKey = "ageing",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_END_DATE,
            native = true,
        ),
        ReportConfig(
            key = "auditTrail",
            title = "Audit Trail",
            routeName = "ReportAuditTrail",
            webPath = "/reports/audit-trail",
            anyOf = listOf("audit.trail.view"),
            endpointKey = "auditTrail",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            native = true,
        ),

        ReportConfig(
            key = "cashbook",
            title = "Cash Book",
            routeName = "ReportCashbook",
            webPath = "/reports/cashbook",
            anyOf = listOf("cashbook.view"),
            endpointKey = "cashbook",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            native = true,
        ),
        ReportConfig(
            key = "cashBankBook",
            title = "Cash & Bank Book",
            routeName = "ReportCashBankBook",
            webPath = "/reports/cash-book-two-column",
            // Web 8724f001: the same money as Cashbook, arranged with a bank
            // column beside the cash one. Its own key since web 588f649c.
            anyOf = listOf("bankbook.view"),
            endpointKey = "cashBankBook",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            native = true,
        ),

        // The two product-tracking memo reports — bespoke screens: summary
        // cards, running balances and the unmapped-transactions notice don't
        // fit the generic table.
        // Product Statement / Product Receivable-Payable moved out to the
        // Product Tracking drawer section, next to the settings screen that
        // decides what they report on (web db96532).

        ReportConfig(
            key = "bankbook",
            title = "Bank Book",
            routeName = "ReportBankBook",
            webPath = "/reports/bankbook",
            // The web sidebar gates Bank Book on `bank.book` (not cashbook.view).
            anyOf = listOf("bank.book"),
            endpointKey = "bankbook",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            // Rendered by the bespoke BankBookScreen: the payload mixes an
            // opening row, transactions and three appended summary rows that
            // the generic table would render as ordinary data.
            native = true,
        ),

        ReportConfig(
            key = "ledger",
            title = "Ledger",
            routeName = "ReportLedger",
            webPath = "/reports/ledger",
            anyOf = listOf("ledger.customer"),
            endpointKey = "ledger",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_LEDGER_DATE_RANGE,
            native = true,
        ),


        ReportConfig(
            key = "cashBankReceivedPayment",
            title = "Cash & Bank Summary",
            routeName = "ReportCashBankReceivedPayment",
            webPath = "/reports/cash-bank-received-payment",
            // The web sidebar gates this on its own `cash.bank.summery`.
            anyOf = listOf("cash.bank.summery"),
            endpointKey = "cashBankReceivedPayment",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            dateStyle = ReportDateStyle.DISPLAY,
            // Rendered by the bespoke CashBankScreen. The endpoint answers with
            // two sibling arrays and no `success` envelope, so the generic
            // parser — which keeps a single array — would drop `bank_details`.
            native = true,
        ),
        ReportConfig(
            key = "dateWiseTotal",
            title = "Datewise Cash Total",
            routeName = "ReportDateWiseTotal",
            webPath = "/reports/date-wise-total-data",
            anyOf = listOf("date.wise.total"),
            endpointKey = "dateWiseTotal",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            // A day-by-day total is read for the month so far, not one day.
            startDateDefault = ReportConfig.StartDateDefault.MONTH_FIRST,
            // The web's abbreviated cumulative headers.
            columnLabels = mapOf(
                "cumulative_debit" to "Cum. Debit",
                "cumulative_credit" to "Cum. Credit",
            ),
        ),
        ReportConfig(
            key = "profitLoss",
            title = "Profit Loss",
            routeName = "ReportProfitLoss",
            webPath = "/reports/profit-loss",
            anyOf = listOf("profit.loss"),
            endpointKey = "profitLoss",
            method = ReportMethod.POST,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            // Rendered by the bespoke ProfitLossReportScreen (grouped sections), not the generic flow.
            native = true,
        ),
        ReportConfig(
            key = "balanceSheet",
            title = "Balance Sheet",
            routeName = "ReportBalanceSheet",
            webPath = "/reports/balance-sheet",
            anyOf = listOf("balancesheet.view"),
            endpointKey = "balanceSheet",
            method = ReportMethod.POST,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            branchParam = "branchId",
            startParam = "startDate",
            endParam = "endDate",
            // Rendered by the bespoke BalanceSheetReportScreen (structured sections).
            native = true,
        ),
        ReportConfig(
            key = "trialBalanceLevel3",
            title = "Trial Balance Group",
            routeName = "ReportTrialBalanceLevel3",
            webPath = "/reports/trialbalance-level3",
            anyOf = listOf("trial.balance.l3"),
            endpointKey = "trialBalanceLevel3",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            // Rendered by the bespoke TrialBalanceScreen (grouped OPENING/MOVEMENT/
            // CLOSING header + Grand Total), sharing the Level-4 table.
            native = true,
        ),
        ReportConfig(
            key = "trialBalanceLevel4",
            title = "Trial Balance Details",
            routeName = "ReportTrialBalanceLevel4",
            webPath = "/reports/trialbalance-level4",
            anyOf = listOf("trial.balance.l4"),
            endpointKey = "trialBalanceLevel4",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            // Rendered by the bespoke TrialBalanceScreen (real table), not the generic flow.
            native = true,
        ),
        // Web FIN_TRIAL_BALANCE_TABS: "Trial Balance" is the Level-4 screen again
        // under its own permission, so a role may hold either without the other.
        ReportConfig(
            key = "trialBalance",
            title = "Trial Balance",
            routeName = "ReportTrialBalance",
            webPath = "/reports/trialbalance",
            anyOf = listOf("trial.balance"),
            endpointKey = "trialBalanceLevel4",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            native = true,
        ),
        // The two statements the web lists below Trial Balance Details
        // (react 08ca7cf4). Both are bespoke screens: the General Ledger's
        // per-head running balance and the Cash Flow's sectioned statement
        // cannot ride the flat generic table.
        ReportConfig(
            key = "cashFlowStatement",
            title = "Cash Flow Statement",
            routeName = "ReportCashFlowStatement",
            webPath = "/reports/cash-flow-statement",
            anyOf = listOf("cash.flow.statement"),
            endpointKey = "cashFlowStatement",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            native = true,
            startDateDefault = ReportConfig.StartDateDefault.YEAR_FIRST,
        ),
        ReportConfig(
            key = "generalLedger",
            title = "General Ledger",
            routeName = "ReportGeneralLedger",
            webPath = "/reports/general-ledger",
            anyOf = listOf("general.ledger"),
            endpointKey = "generalLedger",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            native = true,
            startDateDefault = ReportConfig.StartDateDefault.YEAR_FIRST,
        ),
        // Financial Statement → Invoice Wise Profit (react f0028a3b /
        // c59b2cfb). A bespoke screen: the server pages the sorted invoice
        // list and foots the whole filtered set, which the flat generic table
        // cannot show.
        ReportConfig(
            key = "invoiceWiseProfit",
            title = "Invoice Wise Profit",
            routeName = "ReportInvoiceWiseProfit",
            webPath = "/reports/invoice-wise-profit",
            anyOf = listOf("invoice.wise.profit"),
            endpointKey = "invoiceWiseProfit",
            method = ReportMethod.POST,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            native = true,
            startParam = "startDate",
            endParam = "endDate",
        ),
        ReportConfig(
            key = "expenseReport",
            title = "Expense Report",
            routeName = "ReportExpense",
            webPath = "/reports/expense-report",
            anyOf = listOf("expense.report"),
            endpointKey = "expenseReport",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            // The bespoke ExpenseReportScreen: Trial Balance Group's layout
            // narrowed to expense heads, with tap-to-open detail rows.
            native = true,
        ),
        ReportConfig(
            key = "voucherRegister",
            title = "Voucher Register",
            routeName = "ReportVoucherRegister",
            webPath = "/reports/voucher-register",
            anyOf = listOf("voucher.register"),
            endpointKey = "voucherRegister",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            // Tally-style: one row per month, expanding to the vouchers
            // behind it. The bespoke VoucherRegisterScreen.
            native = true,
        ),
        // The day's receipts and payments on one page (web 1d7af0f7), under
        // the cash book it is a second reading of.
        ReportConfig(
            key = "dailyAccountBook",
            title = "Daily Account Book",
            routeName = "ReportDailyAccountBook",
            webPath = "/reports/daily-account-book",
            anyOf = listOf("daily.accounts.book"),
            endpointKey = "dailyAccountBook",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            native = true,
        ),
        // The web's "Referer": the bills somebody brought, per referrer.
        ReportConfig(
            key = "salesReferrer",
            title = "Referer",
            routeName = "ReportSalesReferrer",
            webPath = "/reports/sales-referrer",
            anyOf = listOf("sales.referrer"),
            endpointKey = "salesReferrer",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            native = true,
        ),

        ReportConfig(
            key = "bankInformation",
            title = "Bank Information",
            routeName = "ReportBankInformation",
            webPath = "/reports/bank-information",
            anyOf = listOf("bank.information"),
            endpointKey = "bankInformation",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_REPORT_TYPE_END_DATE,
            // End date only (no start), sent as dd/MM/yyyy under `enddate`.
            startParam = null,
            endParam = "enddate",
            dateStyle = ReportDateStyle.DISPLAY,
            choiceParam = ReportChoiceParam(
                paramKey = "report_type_id",
                label = "Report Type",
                options = listOf(
                    ReportChoice("Bank Balance", "1"),
                    ReportChoice("Bank Loan", "2"),
                ),
            ),
            // Web 2f6bf3e0..7134d028: Opening/Movement/Closing, not just a
            // closing balance. `closing` is the same figure dr_bal/cr_bal
            // split in two (the server keeps both for compatibility, per
            // its own comment that "nothing reads them now") — shown once,
            // signed, rather than as a redundant second pair of columns.
            hiddenColumns = listOf("coa4_id", "debit", "credit", "dr_bal", "cr_bal", "movement"),
            columnLabels = mapOf(
                "bank_name" to "Bank",
                "opening" to "Opening",
                "movement_debit" to "Received",
                "movement_credit" to "Payment",
                "closing" to "Closing",
            ),
            totalColumns = listOf("opening", "movement_debit", "movement_credit", "closing"),
        ),
        ReportConfig(
            key = "connectedMember",
            title = "Connected Member",
            routeName = "ReportConnectedMember",
            webPath = "/reports/connected-member",
            anyOf = listOf("connected.member.view"),
            endpointKey = "connectedMember",
            method = ReportMethod.POST,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            native = true,
            startParam = "startdate",
            endParam = "enddate",
            dateStyle = ReportDateStyle.DISPLAY,
        ),
        ReportConfig(
            key = "productProfitLoss",
            title = "Product Profit Loss",
            routeName = "ReportProductProfitLoss",
            webPath = "/reports/product-profit-loss",
            anyOf = listOf("productwise.profit"),
            endpointKey = "productProfitLoss",
            method = ReportMethod.POST,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            dateColumns = listOf("vr_date"),
            // Internal ids, the opening/closing stock pair and the invoice
            // count/detail columns aren't useful on a phone-width table; the
            // profit figures are what the report is for.
            hiddenColumns = listOf(
                "mid",
                "product_id",
                "opening_qty",
                "opening_amount",
                "closing_qty",
                "closing_amount",
                "warning",
                "purchase_invoices",
                "purchase_details",
                "period_in_amount",
                "period_in_qty",
            ),
            // The product cell reads "CODE - NAME" when the row carries a code,
            // the bare name otherwise; no separate Code column.
            productLabelColumn = "product_name",
            // The web's column order: product first, the two invoices, then
            // the qty/rate/total pairs, ending on Effect.
            columnOrder = listOf(
                "product_name", "purchase_invoice", "vr_no", "vr_date", "sold_qty",
                "unit_purchase_rate", "purchase_total", "unit_sale_rate", "sale_total", "profit",
            ),
            // The two invoice columns are reference numbers, not prose: narrow.
            // Vr. Date is a fixed dd/MM/yyyy, so it needs even less.
            columnWidths = mapOf(
                "purchase_invoice" to 105,
                "vr_no" to 105,
                "vr_date" to 96,
                // The product name carries its code, so it needs room.
                "product_name" to 292,
            ),
            leftAlignColumns = listOf("product_name"),
            // The web's headers.
            columnLabels = mapOf(
                "purchase_invoice" to "Pur. Invoice",
                "vr_no" to "Sal. Invoice",
                "unit_purchase_rate" to "Unit Purchase",
                "unit_sale_rate" to "Unit Sale",
                "profit" to "Effect",
            ),
            // The web's Summary row also totals Effect (its "Net Profit/Loss");
            // here it is the plain signed sum.
            totalColumns = listOf("sold_qty", "purchase_total", "sale_total", "profit"),
            totalRowLabel = "Summary",
        ),
        // Financial Statement → Profit Analysis: one row per product, sales
        // less the cost of what was sold. Unfiltered, the gap to the P&L's
        // Gross Profit is its own last row, so the Grand Total is that figure.
        ReportConfig(
            key = "productProfitSummary",
            title = "Product Profit Summary",
            routeName = "ReportProductProfitSummary",
            webPath = "/reports/product-profit-summary",
            anyOf = listOf("productwise.profit.summary"),
            endpointKey = "productProfitSummary",
            method = ReportMethod.POST,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            startParam = "startDate",
            endParam = "endDate",
            // The month so far: the server refuses a run over 31 days.
            startDateDefault = ReportConfig.StartDateDefault.MONTH_FIRST,
            selectors = listOf(
                ReportSelector("category_id", "Category", ReportSelectorSource.CATEGORY, required = false),
                ReportSelector("brand_id", "Brand", ReportSelectorSource.BRAND, required = false),
                ReportSelector("group_id", "Group", ReportSelectorSource.PRODUCT_GROUP, required = false),
            ),
            hiddenColumns = listOf("product_id", "category_name", "brand_name", "group_name"),
            productLabelColumn = "product_name",
            leftAlignColumns = listOf("product_name"),
            columnWidths = mapOf("product_name" to 260),
            columnOrder = listOf("product_name", "unit", "sales_qty", "sales_amount", "cost_amount", "profit"),
            columnLabels = mapOf(
                "product_name" to "Code - Product Name",
                "sales_qty" to "Qty",
                "profit" to "Profit Amount",
            ),
            totalColumns = listOf("sales_qty", "sales_amount", "cost_amount", "profit"),
            totalRowLabel = "Grand Total",
            summaryLabels = linkedMapOf(
                "total_qty" to "Qty.",
                "total_sales" to "Sales",
                "total_cost" to "Cost",
                "total_profit" to "Profit / Loss",
            ),
            extraRow = ReportExtraRow(
                path = "summary.adjustment",
                labelColumn = "product_name",
                label = "Discount & other adjustments",
                valueColumn = "profit",
            ),
        ),
        // Financial Statement → Periodic Statements / Final Accounts: bespoke
        // screens (ui/reports/PeriodicStatementScreens.kt); listed here so the
        // menu and the route gate find them.
        ReportConfig(
            key = "profitLossDateWise",
            title = "Profit Loss (Date Wise)",
            routeName = "ReportProfitLossDateWise",
            webPath = "/reports/profit-loss-date-wise",
            anyOf = listOf("profit.loss.date.wise"),
            endpointKey = "profitLossDateWise",
            method = ReportMethod.POST,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            native = true,
        ),
        ReportConfig(
            key = "monthlyStatement",
            title = "Monthly Statement",
            routeName = "ReportMonthlyStatement",
            webPath = "/reports/monthly-statement",
            anyOf = listOf("monthly.statement"),
            endpointKey = "monthlyStatement",
            method = ReportMethod.POST,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            native = true,
        ),
        ReportConfig(
            key = "businessSummary",
            title = "Business Summary",
            routeName = "ReportBusinessSummary",
            webPath = "/reports/business-summary",
            anyOf = listOf("business.summary"),
            endpointKey = "businessSummary",
            method = ReportMethod.POST,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            native = true,
        ),
        // Branch Transfer → Product Out: the two Material Issue reports (web
        // dec6cb64). Neither sends a branch — the web asks company-wide.
        ReportConfig(
            key = "materialIssueProductWise",
            title = "Product-wise Report",
            routeName = "ReportMaterialIssueProductWise",
            webPath = "/inventory/material-issue/report/product-wise",
            section = ReportConfig.SECTION_BRANCH_TRANSFER,
            anyOf = listOf("material.issue.create"),
            endpointKey = "materialIssueProductWise",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            branchParam = null,
            hideBranchField = true,
            startParam = "from_date",
            endParam = "to_date",
            startDateDefault = ReportConfig.StartDateDefault.MONTH_FIRST,
            selectors = listOf(
                ReportSelector("from_warehouse_id", "Warehouse", ReportSelectorSource.WAREHOUSE, required = false),
                // The web searches requisition items; product ids are what the
                // endpoint takes, so the product search is used here.
                ReportSelector("product_id", "Material", ReportSelectorSource.PRODUCT),
            ),
            // `description` is the server's "Purchase with …" / "Issue …" line.
            hiddenColumns = listOf("kind", "detail"),
            dateColumns = listOf("date"),
            columnOrder = listOf("date", "description", "unit_name", "total_qty", "issue_qty", "remaining", "note"),
            columnLabels = mapOf(
                "unit_name" to "Unit",
                "issue_qty" to "Issue Qty",
                "remaining" to "Remaining",
                "note" to "Notes",
            ),
            wideColumns = listOf("description"),
            // The web's foot line: Total · Issued · Remaining (a running
            // balance, so never a column sum).
            summaryLabels = linkedMapOf("total_qty" to "Total", "issue_qty" to "Issued", "remaining" to "Remaining"),
        ),
        ReportConfig(
            key = "materialIssueSummary",
            title = "Summary Report",
            routeName = "ReportMaterialIssueSummary",
            webPath = "/inventory/material-issue/report/summary",
            section = ReportConfig.SECTION_BRANCH_TRANSFER,
            anyOf = listOf("material.issue.create"),
            endpointKey = "materialIssueSummary",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            branchParam = null,
            hideBranchField = true,
            startParam = "from_date",
            endParam = "to_date",
            startDateDefault = ReportConfig.StartDateDefault.MONTH_FIRST,
            selectors = listOf(
                ReportSelector("from_warehouse_id", "Warehouse", ReportSelectorSource.WAREHOUSE, required = false),
            ),
            // The web dropped the Notes column.
            hiddenColumns = listOf("product_id", "note"),
            leftAlignColumns = listOf("product_name"),
            columnLabels = mapOf(
                "product_name" to "Materials Name",
                "unit_name" to "Unit",
                "issue_qty" to "Issue Qty",
                "remaining" to "Remaining",
            ),
            summaryLabels = linkedMapOf("total_qty" to "Total", "issue_qty" to "Issued", "remaining" to "Remaining"),
            // Kilos and pieces do not add up: no grand total over mixed units.
            summaryOneUnitColumn = "unit_name",
        ),
        ReportConfig(
            key = "customerSupplierStatement",
            title = "Ledger Details",
            routeName = "ReportCustomerSupplierStatement",
            webPath = "/reports/ledger-with-product",
            // The web sidebar's "Ledger Details" item is gated on `ledger.details`.
            anyOf = listOf("ledger.details"),
            endpointKey = "customerSupplierStatement",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_LEDGER_DATE_RANGE,
            // Opens on the first of the business date's month.
            startDateDefault = ReportConfig.StartDateDefault.MONTH_FIRST,
            ledgerParam = "party_id",
            // The web's Select Product box (sent as item_id) and its Search box
            // over the rows already on screen.
            selectors = listOf(
                ReportSelector("item_id", "Select Product (optional)", ReportSelectorSource.PRODUCT, required = false),
            ),
            searchFilter = true,
            searchFilterHint = "Search voucher, order, vehicle or rate…",
            // The web draws a transaction-type selector here; its values are
            // the voucher prefix kinds. All Transactions is selectable, not a
            // disabled placeholder (web c28dc0e1), and the cash pair reads
            // Received / Payment rather than Cash Received / Cash Payment.
            choiceParam = ReportChoiceParam(
                paramKey = "transaction_type",
                label = "Transaction Type",
                options = listOf(
                    ReportChoice("All Transactions", ""),
                    ReportChoice("Received", "1"),
                    ReportChoice("Payment", "2"),
                    ReportChoice("Sales", "3"),
                    ReportChoice("Purchase", "4"),
                ),
            ),
            highlightPaths = listOf("remarks"),
            highlightColumn = "transaction_name",
            // The web's twelve columns; the raw voucher internals stay hidden.
            hiddenColumns = listOf(
                "voucher_type", "trx_type", "product_name", "quantity", "total",
                "received", "payment", "party_name", "mtmid", "is_approved",
                // The cash label folds into the Description instead of a column.
                "cash_transaction_type",
                // Tiles and Sanitary: the server's "CODE - NAME" item list.
                "sales_item_label",
            ),
            // A 1-/2- voucher's Description shows its cash kind, not the account;
            // the item names give way to the coded list when the server sends it.
            replaceLabels = mapOf(
                "transaction_name" to "cash_transaction_type",
                "sales_item_name" to "sales_item_label",
            ),
            // ...and the kind is shortened the way the web reads it.
            replaceValues = mapOf(
                "Cash Received" to "Received",
                "Cash Payment" to "Payment",
            ),
            // Inv. Amt sits between Sal. Total and Debit, and the Debit/Credit
            // cells empty on invoice rows (the settlement leg moves here).
            invoiceAmountColumn = "inv_amt",
            // The web's order: Sl, Vr No & Date, Description, Vehicle No, the
            // two quantities, then the money.
            columnOrder = listOf(
                "sl_number", "vr_no", "vr_date", "transaction_name", "truck_no",
                "purchase_qty", "sales_qty", "rate", "purchase_total",
                "sales_total", "inv_amt", "debit", "credit", "balance",
            ),
            columnLabels = mapOf(
                "sl_number" to "Sl. No",
                "transaction_name" to "Description",
                "truck_no" to "Vehicle No",
                "purchase_total" to "Pur. Total",
                "sales_total" to "Sal. Total",
                "inv_amt" to "Inv. Amt",
            ),
            // One Description cell, as on the web: kind, items, remarks, order.
            stackedColumns = listOf(
                ReportStackedColumn("Vr No & Date", "vr_no", "vr_date", bottomIsDate = true),
                ReportStackedColumn("Description", "transaction_name", "sales_item_name"),
                ReportStackedColumn("Description", "transaction_name", "remarks"),
                ReportStackedColumn("Description", "transaction_name", "order_number"),
            ),
            vehicleColumns = listOf("truck_no"),
            // The web's footer: Debit/Credit stay the full ledger movement and
            // Inv. Amt is the net cash across invoices. The footer itself is one
            // summary line (Opening … Closing), built from the table's columns.
            ledgerFooter = true,
            // The web's Action column (7d8f76da): each kind's own edit permission.
            voucherEdit = true,
        ),
        ReportConfig(
            key = "dueInstallments",
            title = "Due Installments",
            routeName = "ReportDueInstallments",
            webPath = "/reports/due-installments",
            anyOf = listOf("installment.due.view"),
            endpointKey = "dueInstallments",
            method = ReportMethod.POST,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            // Rendered by the bespoke DueInstallmentsScreen (web-style customer
            // rows + per-row Receive); the params live in its repository call.
            native = true,
            startParam = "startDate",
            endParam = "endDate",
            choiceParam = INSTALLMENT_STATUS_CHOICE,
        ),
        ReportConfig(
            key = "employeeInstallments",
            title = "Employee Installments",
            routeName = "ReportEmployeeInstallments",
            webPath = "/reports/employee-installment",
            anyOf = listOf("installment.employee.view"),
            endpointKey = "employeeInstallments",
            method = ReportMethod.POST,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            startParam = "startDate",
            endParam = "endDate",
            choiceParam = INSTALLMENT_STATUS_CHOICE,
            selectors = listOf(
                ReportSelector(
                    paramKey = "employee_id",
                    label = "Select Field Officer (optional)",
                    source = ReportSelectorSource.EMPLOYEE,
                    required = false,
                ),
            ),
            // "1" not "true"; no upcoming_day — see dueInstallments above.
            extraParams = mapOf("due_only" to "1"),
            hiddenColumns = listOf(
                "installment_id", "payments",
                // Web shows none of these as columns.
                "invoice_no", "coa4_id", "area_id", "area_name", "received_date",
            ),
            // The web's order: the customer block first, then the schedule.
            columnOrder = listOf(
                "customer_name", "father", "customer_address", "customer_mobile",
                "employee", "installment_no", "due_date", "amount", "due_amount",
                "paid_amount", "status",
            ),
            // A number is a label, not an amount ("01712…" must not grow
            // commas), and it groups by the branch's pattern (dc17c5a).
            textColumns = listOf("customer_mobile"),
            phoneColumns = listOf("customer_mobile"),
            columnLabels = mapOf(
                "installment_no" to "Inst No",
                "amount" to "Inst. Amount",
                "paid_amount" to "Rcv Amount",
            ),
            // The web's "Total due amount" line under the table.
            totalColumns = listOf("due_amount"),
            totalRowLabel = "Total due amount",
        ),
        ReportConfig(
            key = "dueList",
            title = "Due List",
            routeName = "ReportDueList",
            webPath = "/reports/due-list",
            // The web sidebar gates Due List on its own `due.list`.
            anyOf = listOf("due.list"),
            endpointKey = "dueList",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_END_DATE,
            startParam = null,
            endParam = "enddate",
            dateStyle = ReportDateStyle.DISPLAY,
            // Rendered by the bespoke DueListScreen (nested data.data.original parser).
            native = true,
        ),

        ReportConfig(
            key = "productInOut",
            title = "Product In Out",
            routeName = "ReportProductInOut",
            webPath = "/reports/product-ledger-data",
            anyOf = listOf("product.in.out"),
            endpointKey = "productLedgerData",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_PRODUCT_DATE_RANGE,
            startParam = "startdate",
            endParam = "enddate",
            ledgerParam = "ledger_id",
            dateStyle = ReportDateStyle.DISPLAY,
            // Internal ids the web never shows.
            hiddenColumns = listOf("mtmid", "product_id"),
            columnLabels = mapOf(
                "vr_no" to "Invoice No.",
                "vr_date" to "Vr. Date",
                "opening" to "Opening",
                "stock" to "Stock",
                "reason" to "Reason",
            ),
            dateColumns = listOf("vr_date"),
            // The web computes the Stock column client-side: opening stock,
            // then + purchase + sales_return − sales − purchase_return per row,
            // with a synthetic Opening row leading the table.
            runningBalance = ReportRunningBalance(
                openingKeys = listOf("stock", "opening", "opening_qty"),
                addKeys = listOf("purchase", "sales_return"),
                subtractKeys = listOf("sales", "purchase_return"),
            ),
            columnOrder = listOf(
                "vr_no", "vr_date", "opening",
                "purchase", "sales_return", "sales", "purchase_return", "stock", "reason",
            ),
            totalColumns = listOf("purchase", "sales_return", "sales", "purchase_return"),
        ),
        ReportConfig(
            key = "labourLedger",
            title = "Labour Ledger",
            routeName = "ReportLabourLedger",
            webPath = "/reports/labour/ledger",
            anyOf = listOf("ledger.labour"),
            endpointKey = "labourLedger",
            method = ReportMethod.POST,
            filterType = ReportFilterType.BRANCH_PRODUCT_DATE_RANGE,
            // camelCase params; nested {branch:{labour:[rows]}} payload.
            branchParam = "branchId",
            startParam = "startDate",
            endParam = "endDate",
            ledgerParam = "ledgerId",
            ledgerRequired = false,
            selectors = listOf(
                ReportSelector(
                    paramKey = "labourId",
                    label = "Select Labour (optional)",
                    source = ReportSelectorSource.LABOUR,
                    required = false,
                ),
            ),
            responseShape = ReportResponseShape.NESTED_GROUPS,
            // The web shows SL | VR No | Date | Description | Qty | Rate |
            // Total; every grouping/id helper stays internal.
            hiddenColumns = listOf(
                "is_approved", "group_key", "branch_id", "branch_name",
                "labour_id", "labour_name", "payment_this_invoice", "labour_item",
            ),
            columnOrder = listOf("vr_no", "vr_date", "coa4_name", "note", "qty", "rate", "total"),
            columnLabels = mapOf(
                "vr_date" to "Date",
                "coa4_name" to "Description",
            ),
            // The web totals only the amount, not the quantity.
            totalColumns = listOf("total"),
        ),
        ReportConfig(
            key = "purchaseLedger",
            title = "Purchase Ledger",
            routeName = "ReportPurchaseLedger",
            webPath = "/reports/purchase-ledger",
            anyOf = listOf("purchase.ledger"),
            endpointKey = "purchaseLedger",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_LEDGER_DATE_RANGE,
            startParam = "startdate",
            endParam = "enddate",
            ledgerParam = "ledger_id",
            // The API runs branch-wide when no supplier is chosen.
            ledgerRequired = false,
            extraParams = mapOf("delay" to "1"),
            // Rendered by the bespoke TradeLedgerScreen: the web's one-row-per-
            // voucher table with stacked product lines cannot ride the flat
            // generic table.
            native = true,
        ),
        ReportConfig(
            key = "salesLedger",
            title = "Sales Ledger",
            routeName = "ReportSalesLedger",
            webPath = "/reports/sales-ledger",
            anyOf = listOf("sales.ledger"),
            endpointKey = "salesLedger",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_LEDGER_DATE_RANGE,
            startParam = "startdate",
            endParam = "enddate",
            ledgerParam = "ledger_id",
            // The API runs branch-wide when no customer is chosen.
            ledgerRequired = false,
            extraParams = mapOf("delay" to "1"),
            // Rendered by the bespoke TradeLedgerScreen — see purchaseLedger.
            native = true,
        ),
        // The two returns, under the ledger they are read against and gated by
        // its permission (web a8178c41) — TradeLedgerScreen's return kinds.
        ReportConfig(
            key = "purchaseReturnLedger",
            title = "Purchase Return",
            routeName = "ReportPurchaseReturnLedger",
            webPath = "/reports/purchase-return-ledger",
            anyOf = listOf("purchase.return.ledger"),
            endpointKey = "purchaseReturnLedger",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_LEDGER_DATE_RANGE,
            native = true,
        ),
        ReportConfig(
            key = "salesReturnLedger",
            title = "Sales Return",
            routeName = "ReportSalesReturnLedger",
            webPath = "/reports/sales-return-ledger",
            anyOf = listOf("sales.return.ledger"),
            endpointKey = "salesReturnLedger",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_LEDGER_DATE_RANGE,
            native = true,
        ),
        ReportConfig(
            key = "deliveryReport",
            title = "Delivery Report",
            routeName = "ReportDelivery",
            webPath = "/reports/delivery",
            anyOf = listOf("delivery.report.view"),
            endpointKey = "deliveryReport",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            native = true,
        ),
        // Every line of every sales invoice, Customer → Invoice → product
        // (web b3d99a2e / dab86fb2).
        ReportConfig(
            key = "customerSales",
            title = "Customer Sales",
            routeName = "ReportCustomerSales",
            webPath = "/reports/customer-sales",
            anyOf = listOf("customer.sales.report"),
            endpointKey = "customerSales",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            native = true,
        ),
        // The Tiles Purchase sheet (web reports/tiles-purchase): a month's
        // purchase invoices, each line under its "Invoice No · Date · Supplier"
        // band, figured by the API (TilesPurchaseReportController ports the
        // web's tilesPurchaseCalc). An invoice whose company measurement or
        // commissions are not set comes back with its figures blank and the
        // Missing column naming them -- the web stops such an invoice too.
        ReportConfig(
            key = "tilesPurchase",
            title = "Tiles Purchase",
            routeName = "ReportTilesPurchase",
            webPath = "/reports/tiles-purchase",
            anyOf = listOf("tiles.purchase.report"),
            endpointKey = "tilesPurchase",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_ONLY,
            startParam = null,
            endParam = null,
            // `month=yyyy-MM`, as the web's month picker sends it.
            monthYearParam = "month",
            monthYearIso = true,
            groupByColumn = "invoice",
            columnOrder = listOf(
                "invoice", "code", "product_name", "size", "box", "company_measurement", "sft",
                "rate", "without_measurement", "monthly", "monthly_total", "broken",
                "broken_total", "quarterly", "quarterly_total", "offer", "offer_total",
                "invoice_amount", "actual_per_sft", "actual_per_pcs", "quantity", "total",
                "missing",
            ),
            columnLabels = mapOf(
                "invoice" to "Invoice",
                "code" to "Code",
                "product_name" to "Product",
                "size" to "Size",
                "box" to "Box",
                "company_measurement" to "Co. Measurement",
                "sft" to "SFT",
                "rate" to "Rate",
                "without_measurement" to "Without Measurement",
                "monthly" to "Monthly SFT",
                "monthly_total" to "Monthly Total",
                "broken" to "Broken SFT",
                "broken_total" to "Broken Total",
                "quarterly" to "Quarterly SFT",
                "quarterly_total" to "Quarterly Total",
                "offer" to "Offer SFT",
                "offer_total" to "Offer Total",
                "invoice_amount" to "Invoice Amt",
                "actual_per_sft" to "Actual Price/SFT",
                "actual_per_pcs" to "Actual Price/pcs",
                "quantity" to "Quaty",
                "total" to "Total",
                "missing" to "Missing",
            ),
            textColumns = listOf("invoice", "code", "product_name", "size", "missing"),
            leftAlignColumns = listOf("invoice", "code", "product_name", "missing"),
            wideColumns = listOf("invoice", "product_name", "missing"),
            // The columns the web's Total row foots.
            totalColumns = listOf(
                "box", "sft", "monthly_total", "broken_total", "quarterly_total",
                "offer_total", "invoice_amount", "quantity", "total",
            ),
            summaryLabels = mapOf(
                "invoice_count" to "Invoices",
                "held_invoice_count" to "Settings missing",
                "invoice" to "Invoice Amt",
                "total" to "Total",
            ),
        ),
        ReportConfig(
            key = "mitchMatch",
            title = "Mismatch",
            routeName = "ReportMitchMatch",
            webPath = "/reports/mitch-match",
            anyOf = listOf("mitch.match"),
            endpointKey = "mitchMatch",
            method = ReportMethod.GET,
            // Only branch_id + delay=1; no dates.
            filterType = ReportFilterType.BRANCH_END_DATE,
            startParam = null,
            endParam = null,
            extraParams = mapOf("delay" to "1"),
            columnLabels = mapOf(
                "total_debit" to "Debit (Tk)",
                "total_credit" to "Credit (Tk)",
            ),
            dateColumns = listOf("vr_date"),
        ),
        ReportConfig(
            key = "groupReport",
            title = "Group Report",
            routeName = "ReportGroup",
            webPath = "/reports/group-report",
            anyOf = listOf("group.report"),
            endpointKey = "groupReport",
            method = ReportMethod.POST,
            filterType = ReportFilterType.GROUP_REPORT,
            native = true,
            startParam = "startdate",
            endParam = "enddate",
            dateStyle = ReportDateStyle.DISPLAY,
        ),
        ReportConfig(
            key = "collectionSheet",
            title = "Collection Sheet",
            routeName = "ReportCollectionSheet",
            webPath = "/somity-report/collection-sheet",
            // The web sidebar gates Collection Sheet on its own `collection.sheet`.
            anyOf = listOf("collection.sheet"),
            endpointKey = "collectionSheet",
            method = ReportMethod.POST,
            filterType = ReportFilterType.COLLECTION_SHEET,
            // No date range: a month/year (sent MM/yyyy) plus a somity picker. The
            // server prepends "01/" to month_year, so MM/yyyy is what it expects.
            startParam = null,
            endParam = null,
            monthYearParam = "month_year",
            selectors = listOf(
                ReportSelector(
                    paramKey = "somity_id",
                    label = "Select Somity",
                    source = ReportSelectorSource.SOMITY,
                    required = true,
                ),
            ),
            choiceParam = ReportChoiceParam(
                paramKey = "type_id",
                // The web's wording and default: Status, Opening first.
                label = "Status",
                options = listOf(
                    ReportChoice("Opening", "1"),
                    ReportChoice("Closing", "2"),
                ),
            ),
            responseShape = ReportResponseShape.NORMAL,
            // The web's member sheet: the id/relation and the four server-side
            // Bangla-rendering helpers stay internal.
            hiddenColumns = listOf(
                "coa4_id", "relation", "bangla_font_family", "bangla_font_url",
                "bangla_html", "father_bangla_html",
            ),
            columnOrder = listOf(
                "bangla", "name", "idfr_code", "father_bangla", "mobile",
                "sales", "down_payment", "previous_collection", "installment",
                "this_month_collection",
            ),
            columnLabels = mapOf(
                "sales" to "Total Sales",
                "previous_collection" to "Prv. Coll.",
                "this_month_collection" to "This Month",
            ),
            totalColumns = listOf(
                "sales", "down_payment", "previous_collection", "this_month_collection",
            ),
            totalRowLabel = "Grand Total",
        ),
        ReportConfig(
            key = "monthlyReport",
            title = "Monthly Report",
            routeName = "ReportMonthly",
            webPath = "/somity-report/monthly-report",
            // The web sidebar gates Monthly Report on its own `monthly.report`.
            anyOf = listOf("monthly.report"),
            endpointKey = "monthlyReport",
            method = ReportMethod.POST,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            startParam = "startdate",
            endParam = "enddate",
            dateStyle = ReportDateStyle.DISPLAY,
            // The payload is an object keyed by date — the NORMAL shape found
            // no rows at all, so this report rendered empty until now.
            responseShape = ReportResponseShape.KEYED_OBJECTS,
            // The web's fixed order and Bengali headers (the API emits keys in
            // an unstable order, first-nonzero first).
            columnOrder = listOf(
                "selected_date", "sales", "downpayment", "kistyaday",
                "cashsales", "expenditure", "comments",
            ),
            columnLabels = mapOf(
                "selected_date" to "তারিখ",
                "sales" to "বিতরণ",
                "downpayment" to "ডাউন পেমেন্ট",
                "kistyaday" to "কিস্তি আদায়",
                "cashsales" to "নগদ বিক্রয়",
                "expenditure" to "খরচ",
                "comments" to "মন্তব্য",
            ),
            // The web sums the five money columns over every row (its tfoot is
            // computed client-side from the same rows, not from a server total).
            totalColumns = listOf(
                "sales", "downpayment", "kistyaday", "cashsales", "expenditure",
            ),
            totalRowLabel = "Grand Total",
        ),
        ReportConfig(
            key = "employeeCollection",
            title = "Employwise Coll.",
            routeName = "ReportEmployeeCollection",
            webPath = "/somity-report/emp-wise-aday",
            // Blade gates it on nothing; the web rides on Monthly Report's key.
            anyOf = listOf("monthly.report"),
            endpointKey = "employeeCollection",
            method = ReportMethod.POST,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            startParam = "startdate",
            endParam = "enddate",
            dateStyle = ReportDateStyle.DISPLAY,
            // One line per field officer. Coll %, Coll Grade and Sal. Grade are
            // worked out here, as the web does in the browser.
            rowAugment = ::augmentEmployeeCollectionRow,
            hiddenColumns = listOf("id"),
            columnOrder = listOf(
                "asign_officer", "collection", "coll_percent", "coll_grade",
                "sales", "sales_grade", "downpayment", "cur_bal",
            ),
            columnLabels = mapOf(
                "asign_officer" to "Name",
                "collection" to "Collection",
                "coll_percent" to "Coll (%)",
                "coll_grade" to "Coll Grade",
                "sales" to "Sales",
                "sales_grade" to "Sal. Grade",
                "downpayment" to "D. Payment",
                "cur_bal" to "Outstanding",
            ),
            textColumns = listOf("asign_officer", "coll_percent", "coll_grade", "sales_grade"),
            leftAlignColumns = listOf("asign_officer"),
            wideColumns = listOf("asign_officer"),
            zeroDashColumns = listOf("collection", "sales", "downpayment", "cur_bal"),
            totalColumns = listOf("collection", "sales", "downpayment", "cur_bal"),
            totalRowLabel = "Total",
        ),
        // Somity / Area (web 29f9581d): three Customers tabs on the web, gated on
        // cs.view and the branch's somity_module (see MODULE_OF).
        ReportConfig(
            key = "areaBalance",
            title = "Area-wise Balance",
            routeName = "ReportAreaBalance",
            webPath = "/customer/area-balance",
            anyOf = listOf("cs.view"),
            endpointKey = "areaBalance",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_END_DATE,
            branchParam = null,
            startParam = null,
            endParam = "as_of",
            // The somity's name opens its members (web: a click on the row).
            cellLink = ReportCellLink(
                columns = listOf("name"),
                routePrefix = com.example.cashbookbd.navigation.Routes.AREA_MEMBERS,
                idKey = "id",
                labelKey = "name",
                endDateQuery = "as_of",
            ),
            hiddenColumns = listOf(
                "id", "bangla", "collection_date", "officer_id", "officer_name", "thana_id", "thana_name",
                "thana_name_local", "district_id", "district_name", "district_name_local",
                "division_id", "division_name", "division_name_local",
            ),
            columnOrder = listOf("name", "members", "somity_id", "debit_bal", "credit_bal"),
            columnLabels = mapOf(
                "name" to "Somity", "members" to "Members", "somity_id" to "Somity No",
                "debit_bal" to "Dr", "credit_bal" to "Cr",
            ),
            textColumns = listOf("name", "somity_id"),
            leftAlignColumns = listOf("name"),
            wideColumns = listOf("name"),
            totalColumns = listOf("debit_bal", "credit_bal"),
        ),
        ReportConfig(
            key = "areaCollection",
            title = "Somity-wise Collection",
            routeName = "ReportAreaCollection",
            webPath = "/customer/area-collection",
            anyOf = listOf("cs.view"),
            endpointKey = "areaCollection",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            branchParam = null,
            hiddenColumns = listOf("id", "bangla", "collection_date"),
            columnOrder = listOf("name", "somity_id", "members", "received", "paid"),
            columnLabels = mapOf(
                "name" to "Somity", "somity_id" to "Somity No", "members" to "Members",
                "received" to "Received", "paid" to "Paid",
            ),
            textColumns = listOf("name", "somity_id"),
            leftAlignColumns = listOf("name"),
            wideColumns = listOf("name"),
            totalColumns = listOf("members", "received", "paid"),
        ),
        ReportConfig(
            key = "areaCollectionDate",
            title = "Collection Date",
            routeName = "ReportAreaCollectionDate",
            webPath = "/customer/area-collection-date",
            anyOf = listOf("cs.view"),
            endpointKey = "areaCollectionDate",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_ONLY,
            branchParam = null,
            startParam = null,
            endParam = null,
            monthYearParam = "month",
            monthYearIso = true,
            hiddenColumns = listOf("id", "bangla", "collection_day"),
            columnOrder = listOf("collection_date", "name", "somity_id", "due", "be_collect", "received", "status"),
            columnLabels = mapOf(
                "collection_date" to "Date", "name" to "Somity", "somity_id" to "Somity No",
                "due" to "Due", "be_collect" to "To Collect", "received" to "Received", "status" to "Status",
            ),
            replaceValues = mapOf("collected" to "Collected", "today" to "Today", "due" to "Due"),
            textColumns = listOf("collection_date", "name", "somity_id", "status"),
            leftAlignColumns = listOf("name"),
            wideColumns = listOf("name"),
            totalColumns = listOf("due", "be_collect", "received"),
        ),
        ReportConfig(
            key = "closingStock",
            title = "Closing Stock",
            routeName = "ReportClosingStock",
            webPath = "/reports/closing-stock",
            // The web has no Closing Stock sidebar item; gate it like the detailed
            // stock report so it no longer leaks to plain product.stock.view roles.
            anyOf = listOf("product.stock.details"),
            endpointKey = "closingStock",
            method = ReportMethod.POST,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            // The web sends both the new and legacy date keys.
            startParam = "start_date",
            endParam = "end_date",
            altStartParam = "startdate",
            altEndParam = "enddate",
            // The web's own filter row: Brand, Group, Category, Product, Search
            // (product name or code), then the dates (web 475c6ce5). The search
            // runs over the returned rows in the browser, so it is the same
            // here; the Product box narrows strictly.
            selectors = listOf(
                ReportSelector("brand_id", "Select Brand (optional)", ReportSelectorSource.BRAND, required = false),
                ReportSelector("group_id", "Select Group (optional)", ReportSelectorSource.PRODUCT_GROUP, required = false),
                ReportSelector("category_id", "Select Category (optional)", ReportSelectorSource.CATEGORY, required = false),
                // The one product the stocktake may be narrowed to; sent as
                // product_id and enforced again over the answer.
                ReportSelector("product_id", "Select Product (optional)", ReportSelectorSource.PRODUCT, required = false),
            ),
            // The Branch box is gone: the stocktake follows the login's branch.
            hideBranchField = true,
            strictProductNarrowing = true,
            searchFilter = true,
            // The product cell reads "CODE - NAME"; the code has no column of
            // its own. Same wording as every product search in the app.
            productLabelColumn = "product_name",
            // The payload is a brand-keyed map of row arrays — the NORMAL shape
            // found no rows, so this report rendered empty until now.
            responseShape = ReportResponseShape.NESTED_GROUPS,
            hiddenColumns = CLOSING_STOCK_HIDDEN,
            columnLabels = CLOSING_STOCK_LABELS,
            // Grand Total carries Stock Qty too (web d3c2631c).
            totalColumns = listOf("stock", "total_stock"),
            totalRowLabel = "Grand Total",
            groupByColumn = "category",
            stockGroupSummary = true,
        ),
        ReportConfig(
            key = "stockDetails",
            title = "Stock Details",
            routeName = "ReportStockDetails",
            webPath = "/somity-report/stock-details",
            // The web sidebar gates Stock Details on `product.stock.details`.
            anyOf = listOf("product.stock.details"),
            endpointKey = "closingStock",
            method = ReportMethod.POST,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            startParam = "start_date",
            endParam = "end_date",
            altStartParam = "startdate",
            altEndParam = "enddate",
            // Same page and the same filter row as Closing Stock (web route
            // /somity-report/stock-details reuses ClosingStockReport).
            selectors = listOf(
                ReportSelector("brand_id", "Select Brand (optional)", ReportSelectorSource.BRAND, required = false),
                ReportSelector("group_id", "Select Group (optional)", ReportSelectorSource.PRODUCT_GROUP, required = false),
                ReportSelector("category_id", "Select Category (optional)", ReportSelectorSource.CATEGORY, required = false),
                ReportSelector("product_id", "Select Product (optional)", ReportSelectorSource.PRODUCT, required = false),
            ),
            hideBranchField = true,
            strictProductNarrowing = true,
            searchFilter = true,
            // The product cell reads "CODE - NAME"; the code has no column of
            // its own. Same wording as every product search in the app.
            productLabelColumn = "product_name",
            // The web's table reads Code, then Product Details, then the money.
            // Same page as Closing Stock on the web — same shape fix.
            responseShape = ReportResponseShape.NESTED_GROUPS,
            // Category and group are headings on the web, never columns here.
            hiddenColumns = CLOSING_STOCK_HIDDEN + listOf(
                "category", "category_id", "cat_name",
                "group", "group_id", "group_name",
            ),
            // The product name needs room; the unit is one short word.
            wideColumns = listOf("product_name"),
            narrowColumns = listOf("unit"),
            leftAlignColumns = listOf("product_name"),
            columnLabels = CLOSING_STOCK_LABELS,
            totalColumns = listOf("stock", "total_stock"),
            totalRowLabel = "Grand Total",
        ),
        ReportConfig(
            key = "productStock",
            title = "Product Stock",
            routeName = "ReportProductStock",
            webPath = "/reports/product/stock",
            anyOf = listOf("product.stock.view"),
            endpointKey = "productStock",
            method = ReportMethod.POST,
            filterType = ReportFilterType.BRANCH_BRAND_CATEGORY_PRODUCT_DATE_RANGE,
            startParam = "startdate",
            endParam = "enddate",
            // Internal ids + the standalone unit column (unit is shown inline on
            // each amount instead). The web shows category only as a group
            // header and folds the brand into the product cell, so neither is
            // its own column.
            hiddenColumns = listOf(
                "product_id", "brand_id", "brand", "category_id", "unit",
                "cat_name", "brand_name",
                // The web folds the group into the product cell; no Group Id or
                // Group Name column is drawn.
                "group", "group_id", "group_name",
            ),
            // Show "-" for 0, and suffix the unit ("1 nos") for the stock amounts.
            zeroDashColumns = listOf("opening", "stock_in", "stock_out", "balance"),
            unitColumn = "unit",
            // The product cell reads "CODE - NAME"; there is no Code column.
            productLabelColumn = "product_name",
            // The product name is the widest thing on this table: 1.7× the
            // default 172dp text column.
            columnWidths = mapOf("product_name" to 292),
            // Left-aligned: a name like "1 PPR pipe" must not read as a number.
            leftAlignColumns = listOf("product_name"),
            // The web's Grand Total row over the four stock amounts.
            totalColumns = listOf("opening", "stock_in", "stock_out", "balance"),
            totalRowLabel = "Grand Total",
            // The Branch box is gone: the report follows the login's branch, and
            // a picked Product narrows strictly (web 475c6ce5).
            hideBranchField = true,
            strictProductNarrowing = true,
            // The web posts its Search box as product_name and lets the server
            // narrow, then also narrows what came back.
            searchFilter = true,
            searchParam = "product_name",
            selectors = listOf(
                ReportSelector(
                    paramKey = "brand_id",
                    label = "Select Brand (optional)",
                    source = ReportSelectorSource.BRAND,
                    required = false,
                ),
                ReportSelector(
                    paramKey = "category_id",
                    label = "Select Category (optional)",
                    source = ReportSelectorSource.CATEGORY,
                    required = false,
                ),
                // The endpoint takes the product's id (web 475c6ce5 moved it off
                // the name so a duplicate name cannot answer with another item).
                ReportSelector(
                    paramKey = "product_id",
                    label = "Select Product (optional)",
                    source = ReportSelectorSource.PRODUCT,
                    required = false,
                ),
            ),
        ),
        ReportConfig(
            key = "imeiStock",
            title = "IMEI Stock",
            routeName = "ReportImeiStock",
            webPath = "/reports/stock-imei",
            // The web sidebar gates IMEI Stock on its own `imei.stock`.
            anyOf = listOf("imei.stock"),
            endpointKey = "imeiStock",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_PRODUCT_ONLY,
            // No date range — just a product (item_id). Payload is an object keyed
            // "1","2",… of IMEI strings, or [] when empty.
            startParam = null,
            endParam = null,
            selectors = listOf(
                ReportSelector(
                    paramKey = "item_id",
                    label = "Select Product",
                    source = ReportSelectorSource.PRODUCT,
                    required = true,
                ),
            ),
            responseShape = ReportResponseShape.KEYED_SCALARS,
            scalarLabel = "IMEI / Serial",
        ),
        // The app's own: scan one IMEI, see its purchase, buyer and dues.
        ReportConfig(
            key = "imeiHistory",
            title = "IMEI History",
            routeName = "ReportImeiHistory",
            webPath = "/reports/imei-history",
            anyOf = listOf("imei.stock"),
            endpointKey = "imeiHistory",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_PRODUCT_ONLY,
            native = true,
        ),
        ReportConfig(
            key = "godownStock",
            title = "Godown Stock",
            routeName = "ReportGodownStock",
            webPath = "/reports/godown-stock",
            // Its own permission, not product.stock.view — that one is held by
            // almost everybody, so the report would open for people the menu
            // had already decided not to offer it to (web 55ffca9).
            anyOf = listOf("godown.stock"),
            endpointKey = "godownStock",
            method = ReportMethod.GET,
            // Stock held per warehouse as of a date — an end date only, sent
            // dd/MM/yyyy under `enddate` like the web.
            filterType = ReportFilterType.BRANCH_END_DATE,
            startParam = null,
            endParam = "enddate",
            dateStyle = ReportDateStyle.DISPLAY,
            selectors = listOf(
                ReportSelector(
                    // No warehouse chosen is a choice of its own — every
                    // warehouse — which the server reads as godown_id 0.
                    paramKey = "godown_id",
                    label = "Select Warehouse (optional)",
                    source = ReportSelectorSource.WAREHOUSE,
                    required = false,
                ),
            ),
            // One branch is already the filter; the unit rides each stock
            // figure ("5 nos") because a warehouse holds bags beside pieces
            // and the two must never be added together — hence no Total row.
            hiddenColumns = listOf("branch_name", "unit"),
            unitColumn = "unit",
            zeroDashColumns = listOf("stock_qty"),
            columnOrder = listOf("warehouse", "product_name", "stock_qty"),
            columnLabels = mapOf(
                "product_name" to "Product",
                "stock_qty" to "Stock (Qty)",
            ),
        ),
        ReportConfig(
            key = "categoryWiseInOut",
            title = "Cat-wise In/Out",
            routeName = "ReportCategoryWiseInOut",
            webPath = "/reports/cat-wise/in-out",
            anyOf = listOf("product.in.out.catwise"),
            endpointKey = "categoryWiseInOut",
            method = ReportMethod.POST,
            filterType = ReportFilterType.BRANCH_CATEGORY_DATE_RANGE,
            startParam = "startdate",
            endParam = "enddate",
            choiceParam = ReportChoiceParam(
                paramKey = "reportType",
                label = "Report Type",
                options = listOf(
                    ReportChoice("Purchase", "1"),
                    ReportChoice("Sales", "2"),
                ),
            ),
            // The web shows Sl | Product | Brand/Manufacturer | Quantity, with
            // the unit riding the quantity figure.
            hiddenColumns = listOf("id", "unit"),
            unitColumn = "unit",
            zeroDashColumns = listOf("quantity"),
            columnOrder = listOf("cat_name", "product_name", "manufacturer_name", "quantity"),
            columnLabels = mapOf("manufacturer_name" to "Brand Name / Manufacturer"),
            totalColumns = listOf("quantity"),
            totalRowLabel = "Grand Total",
            selectors = listOf(
                ReportSelector(
                    paramKey = "category_id",
                    label = "Select Category (optional)",
                    source = ReportSelectorSource.CATEGORY,
                    required = false,
                ),
            ),
        ),
        ReportConfig(
            key = "branchTransferReport",
            // The web's 08-18 naming pass: Issue Report — the product-wise
            // stock report, told apart from the voucher list.
            title = "Issue Report",
            routeName = "ReportBranchTransfer",
            webPath = "/reports/branch-transfer",
            section = ReportConfig.SECTION_BRANCH_TRANSFER,
            // The web sidebar gates this item on branch.transfer.create.
            anyOf = listOf("branch.transfer.create"),
            // The web opens on the month so far.
            startDateDefault = ReportConfig.StartDateDefault.MONTH_FIRST,
            totalColumns = listOf("opening", "issued", "balance"),
            endpointKey = "branchTransferReport",
            method = ReportMethod.POST,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            startParam = "startdate",
            endParam = "enddate",
            hiddenColumns = listOf("product_id"),
            columnLabels = mapOf(
                "sl_number" to "Sl",
                "product_name" to "Product",
                // The web's Available column.
                "balance" to "Available",
            ),
        ),
        ReportConfig(
            key = "branchReceiveReport",
            title = "Receive Report",
            routeName = "ReportBranchReceive",
            webPath = "/reports/branch-receive",
            section = ReportConfig.SECTION_BRANCH_TRANSFER,
            anyOf = listOf("branch.received.create"),
            startDateDefault = ReportConfig.StartDateDefault.MONTH_FIRST,
            totalColumns = listOf("opening", "received", "damaged", "shortage", "balance"),
            endpointKey = "branchReceiveReport",
            method = ReportMethod.POST,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            startParam = "startdate",
            endParam = "enddate",
            hiddenColumns = listOf("product_id"),
            columnLabels = mapOf(
                "sl_number" to "Sl",
                "product_name" to "Product",
                "shortage" to "Short",
                "balance" to "Available",
            ),
        ),
        ReportConfig(
            key = "branchStockReport",
            title = "Branch Stock",
            routeName = "ReportBranchStock",
            webPath = "/reports/branch-stock",
            section = ReportConfig.SECTION_BRANCH_TRANSFER,
            anyOf = listOf("product.stock.view"),
            startDateDefault = ReportConfig.StartDateDefault.MONTH_FIRST,
            totalColumns = listOf("opening", "total", "damaged", "shortage"),
            endpointKey = "branchStockReport",
            method = ReportMethod.POST,
            filterType = ReportFilterType.BRANCH_BRAND_CATEGORY_PRODUCT_DATE_RANGE,
            startParam = "startdate",
            endParam = "enddate",
            selectors = listOf(
                ReportSelector(
                    paramKey = "brand_id",
                    label = "Select Brand (optional)",
                    source = ReportSelectorSource.BRAND,
                    required = false,
                ),
                ReportSelector(
                    paramKey = "category_id",
                    label = "Select Category (optional)",
                    source = ReportSelectorSource.CATEGORY,
                    required = false,
                ),
            ),
            // Rows sit under data.data.rows; the sibling `branches` legend and
            // the per-row `branches` qty map are the web's dynamic per-branch
            // columns — with the filter fixed to one branch, `total` already is
            // that branch's stock, so the map is hidden here.
            hiddenColumns = listOf("product_id", "cat_name", "brand_name", "branches"),
            columnLabels = mapOf(
                "sl_number" to "Sl",
                "product_name" to "Product",
                "shortage" to "Short",
            ),
        ),
        ReportConfig(
            key = "dateWiseInOut",
            title = "Date-wise In/Out",
            routeName = "ReportDateWiseInOut",
            webPath = "/reports/in-out/date-wise",
            anyOf = listOf("product.in.out.datewise"),
            endpointKey = "dateWiseInOut",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE_WITH_OPTIONAL_PRODUCT,
            startParam = "startdate",
            endParam = "enddate",
            ledgerParam = "ledger_id",
            ledgerRequired = false,
            dateStyle = ReportDateStyle.DISPLAY,
            // The web's seven columns: the raw wire date, the ids and the two
            // server-rendered styling helpers stay internal.
            hiddenColumns = listOf(
                "vr_date", "branch", "product_id", "product_name",
                "stock_tone", "stock_html",
            ),
            columnLabels = mapOf(
                "date_display" to "Date",
                "stock" to "Balance",
            ),
            // The web also totals the running Balance (stock) column.
            totalColumns = listOf("in_qty", "out_qty", "damage", "over", "stock"),
        ),

        // ---- HRM section (listed by HrmMenu, not the Reports home) ----
        // These ride the same generic engine; endpoints/params mirror the web's
        // hrms pages exactly (see the React module + Laravel Hrms controllers).
        ReportConfig(
            key = "hrmAttendanceReport",
            title = "Attendance Report",
            routeName = "HrmAttendanceReport",
            webPath = "/hrms/attendance/report",
            anyOf = listOf("hrm.attendance.report.view"),
            endpointKey = "hrmAttendanceReport",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            startParam = "date_from",
            endParam = "date_to",
            choiceParam = ReportChoiceParam(
                paramKey = "status",
                label = "Select Status",
                options = HRM_STATUS_CHOICES,
            ),
            section = ReportConfig.SECTION_HRM,
            hiddenColumns = HRM_ATTENDANCE_REPORT_HIDDEN,
            columnLabels = HRM_ATTENDANCE_LABELS,
            columnOrder = HRM_ATTENDANCE_WEB_ORDER,
            textColumns = listOf("employee_serial"),
        ),
        // Overtime Report is NOT here: it needs the web's employee × day
        // matrix — see ui/hrm/OvertimeMatrixScreen, reached via the HRM form route.
        ReportConfig(
            key = "hrmAuditHistory",
            title = "Audit History",
            routeName = "HrmAuditHistory",
            webPath = "/hrms/attendance/audit-history",
            anyOf = listOf("hrm.attendance.audit.view"),
            endpointKey = "hrmAuditHistory",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            startParam = "date_from",
            endParam = "date_to",
            choiceParam = ReportChoiceParam(
                paramKey = "action",
                label = "Select Action",
                options = listOf(
                    ReportChoice("All Actions", ""),
                    ReportChoice("Submitted", "submitted"),
                    ReportChoice("Corrected", "corrected"),
                    ReportChoice("Approved", "approved"),
                    ReportChoice("Rejected", "rejected"),
                    ReportChoice("Cleared/Cancelled", "cancelled"),
                ),
            ),
            selectors = listOf(
                ReportSelector(
                    paramKey = "employee_id",
                    label = "Select Employee (optional)",
                    source = ReportSelectorSource.EMPLOYEE,
                    required = false,
                ),
            ),
            extraParams = mapOf("per_page" to "100"),
            section = ReportConfig.SECTION_HRM,
            hiddenColumns = listOf(
                "id", "attendance_entry_id", "employee_id", "branch_id", "action_by", "created_at",
                // Raw before/after JSON; the server's "change" says it in words.
                "previous_data", "new_data",
            ),
            columnLabels = mapOf(
                "employee_serial" to "ID",
                "employee_name" to "Employee",
                "branch_name" to "Branch",
                "attendance_date" to "Date",
                "attendance_status" to "Status",
                "approval_status" to "Approval",
                "action_by_name" to "Action By",
                "action_at" to "Action Time",
                "change" to "Change",
            ),
            textColumns = listOf("employee_serial"),
        ),
        // Monthly Attendance is NOT here: it needs the web's two-tab layout
        // (summary + day-by-day matrix), so it has a native screen — see
        // ui/hrm/MonthlyAttendanceScreen, reached via the HRM form route.
        ReportConfig(
            key = "hrmAttendanceAlerts",
            title = "Attendance Alerts",
            routeName = "HrmAttendanceAlerts",
            webPath = "/hrms/attendance/exception-reports",
            anyOf = listOf("hrm.attendance.exception.view"),
            endpointKey = "hrmAttendanceReport",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            startParam = "date_from",
            endParam = "date_to",
            choiceParam = ReportChoiceParam(
                paramKey = "status",
                label = "Alert Type",
                options = listOf(
                    ReportChoice("Absent", "absent"),
                    ReportChoice("Late", "late"),
                    ReportChoice("Early Out", "early_out"),
                ),
            ),
            section = ReportConfig.SECTION_HRM,
            hiddenColumns = HRM_ATTENDANCE_HIDDEN,
            columnLabels = HRM_ATTENDANCE_LABELS,
            textColumns = listOf("employee_serial"),
        ),
        ReportConfig(
            key = "hrmEmployeeAttendance",
            title = "Employee Attendance",
            routeName = "HrmEmployeeAttendance",
            webPath = "/hrms/attendance/employee-report",
            anyOf = listOf("hrm.attendance.employee.view"),
            endpointKey = "hrmAttendanceReport",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            startParam = "date_from",
            endParam = "date_to",
            choiceParam = ReportChoiceParam(
                paramKey = "status",
                label = "Select Status",
                options = HRM_STATUS_CHOICES,
            ),
            selectors = listOf(
                ReportSelector(
                    paramKey = "employee_id",
                    label = "Select Employee",
                    source = ReportSelectorSource.EMPLOYEE,
                    required = true,
                ),
            ),
            section = ReportConfig.SECTION_HRM,
            hiddenColumns = HRM_ATTENDANCE_HIDDEN,
            columnLabels = HRM_ATTENDANCE_LABELS,
            textColumns = listOf("employee_serial"),
        ),
        // Branch Attendance and Holiday Calendar are NOT here: they need the
        // web's branch aggregation table and calendar grid — see
        // ui/hrm/BranchAttendanceScreen and ui/hrm/HolidayCalendarScreen,
        // reached via the HRM form route.
        ReportConfig(
            key = "hrmLoanBalance",
            title = "Loan Balance",
            routeName = "HrmLoanBalance",
            webPath = "/accounts/employee-loan/balance",
            anyOf = listOf("employee.loan.balance.view"),
            endpointKey = "hrmLoanBalance",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_ONLY,
            startParam = null,
            endParam = null,
            section = ReportConfig.SECTION_HRM,
            // installment: the open loans' monthly installment (web 799169a8).
            hiddenColumns = listOf("emp_id", "received_amt", "payment_amt"),
            columnLabels = mapOf(
                "employee_name" to "Employee Name",
                "installment" to "Installment",
                "total_senction" to "Total Sanction",
                "total_payment" to "Total Payment",
            ),
            // The web's "Total Balance" box under the table.
            totalColumns = listOf("balance"),
            totalRowLabel = "Total Balance",
        ),
        ReportConfig(
            key = "hrmLoanLedger",
            title = "Loan Ledger",
            routeName = "HrmLoanLedger",
            webPath = "/accounts/employee-loan/ledger",
            anyOf = listOf("employee.loan.ledger.view"),
            endpointKey = "hrmLoanLedger",
            method = ReportMethod.POST,
            filterType = ReportFilterType.BRANCH_LEDGER_DATE_RANGE,
            branchParam = "branchId",
            startParam = "startDate",
            endParam = "endDate",
            selectors = listOf(
                ReportSelector(
                    paramKey = "ledgerId",
                    label = "Select Employee",
                    source = ReportSelectorSource.EMPLOYEE,
                    // Optional: empty runs the whole branch (every employee), a
                    // choice narrows it to one — the backend keys off ledgerId.
                    required = false,
                ),
            ),
            section = ReportConfig.SECTION_HRM,
            hiddenColumns = listOf(
                // branch_name is hidden too: the report is always scoped to one
                // selected branch, so the column is redundant — like the web, which
                // shows the branch under Remarks rather than as its own column.
                // balance leaks off the Opening/Balance rows; web has no such column.
                "id", "loan_detail_id", "branch_id", "branch_name", "branch_pad", "voucher_image",
                "balance",
            ),
            // The web's order: the voucher pair first, then Remarks.
            columnOrder = listOf("vr_no", "vr_date", "remarks", "received_amt", "payment_amt", "installment"),
            columnLabels = mapOf(
                "employee_name" to "Employee",
                "installment" to "Installment",
                "received_amt" to "Received",
                "payment_amt" to "Payment",
            ),
            // vr_no over vr_date in a single "Vr No & Date" column, like the web.
            stackedColumns = listOf(
                ReportStackedColumn(
                    header = "Vr No & Date",
                    topKey = "vr_no",
                    bottomKey = "vr_date",
                    bottomIsDate = true,
                ),
            ),
            // Loan rows arrive with the branch already padded (`branch_pad`); the
            // thumbnail column trails the data, like the web ledger.
            voucherImages = ReportVoucherImages(branchPadKey = "branch_pad"),
        ),
        ReportConfig(
            key = "hrmSalaryMismatch",
            title = "Salary Mismatch",
            routeName = "HrmSalaryMismatch",
            webPath = "/reports/hrm-mismatch-payment",
            anyOf = listOf("hrm.mismatch.payment.view"),
            endpointKey = "hrmMismatchPayment",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            // The date filter is optional server-side (applies only when both
            // are sent); the defaults from the branch transaction date are fine.
            startParam = "start_date",
            endParam = "end_date",
            section = ReportConfig.SECTION_HRM,
            dateColumns = listOf("vr_date"),
            // serial_number is appended LAST server-side, so it landed as a
            // trailing Sl column — the engine's own # column already numbers.
            hiddenColumns = listOf("main_trx_id", "emp_id", "serial_number"),
            columnLabels = mapOf(
                "vr_no" to "Vr No.",
                "vr_date" to "Vr Date",
                "employee_name" to "Employee",
                "remarks" to "Month",
                "dup_count" to "Times",
                "total_deducted" to "Total Deducted (Tk)",
            ),
            // vr_no and the comma-joined amounts are labels, not amounts.
            textColumns = listOf("vr_no", "amounts", "remarks"),
            // Web route gate App.tsx:2097. The web's per-row "Clear" needs a row
            // action the generic engine lacks (HrmRepository.mismatchClear is ready).
        ),
        ReportConfig(
            key = "hrmBonusReports",
            title = "Bonus Reports",
            routeName = "HrmBonusReports",
            webPath = "/hrms/festival-bonus",
            anyOf = listOf("festival.bonus.view"),
            endpointKey = "hrmBonusSheet",
            method = ReportMethod.POST,
            filterType = ReportFilterType.BRANCH_YEAR,
            startParam = null,
            endParam = null,
            yearParam = "year_id",
            section = ReportConfig.SECTION_HRM,
            // main_trx is a nested relation object; payment_year duplicates the
            // year filter; serial_no is appended last server-side (the engine's
            // own # column numbers). Web route gate App.tsx:2094. The Update and
            // Payment row actions need a native screen (HrmRepository has the calls).
            hiddenColumns = listOf("main_trx_id", "main_trx", "payment_year", "serial_no"),
            monthColumns = listOf("payment_month"),
            // The web's order: title before month.
            columnOrder = listOf(
                "bonus_title", "payment_month", "total_employee",
                "bonus_amount", "payment_amount", "due",
            ),
            columnLabels = mapOf(
                "bonus_title" to "Bonus Title",
                "payment_month" to "Month",
                "total_employee" to "Employees",
                "bonus_amount" to "Bonus Amount",
                "payment_amount" to "Paid",
                "due" to "Due",
            ),
            // The web's Due column (FestivalBonus.tsx:262-274): bonus minus paid.
            rowAugment = ::augmentBonusDueRow,
        ),
        // The web's LeaveBalance (Attendance tab): per employee per leave type,
        // the year's quota, taken and remaining. GET year/branch_id/employee_id,
        // rows at data.data.rows. Web route gate hrm.leave.view. The web's
        // "All Branches" choice is not offered by the generic branch picker.
        ReportConfig(
            key = "hrmLeaveBalance",
            title = "Leave Balance",
            routeName = "HrmLeaveBalance",
            webPath = "/hrms/attendance/leave-balance",
            anyOf = listOf("hrm.leave.view"),
            endpointKey = "hrmLeaveBalance",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_YEAR,
            startParam = null,
            endParam = null,
            yearParam = "year",
            selectors = listOf(
                ReportSelector(
                    paramKey = "employee_id",
                    label = "All Employees",
                    source = ReportSelectorSource.EMPLOYEE,
                    required = false,
                ),
            ),
            section = ReportConfig.SECTION_HRM,
            // The card number leads, as the web's Leave Balance (2026-12-31); the serial stays out.
            hiddenColumns = listOf("employee_id", "leave_type_id", "employee_serial", "employee_name_local"),
            columnOrder = listOf(
                "card_no", "employee_name", "leave_type_name", "quota", "taken", "remaining",
            ),
            columnLabels = mapOf(
                "card_no" to "Card No",
                "employee_serial" to "ID",
                "employee_name" to "Employee",
                "leave_type_name" to "Leave Type",
                "quota" to "Quota",
                "taken" to "Taken",
                "remaining" to "Remaining",
            ),
            textColumns = listOf("employee_serial", "card_no"),
        ),
        // The web's DepartmentSalaryCost: one month's live monthly + overtime
        // sheets per department. GET month_id "MM-YYYY" (server regex), branch
        // optional; rows at data.data. No server-side permission — the web tab
        // gates it on salary.sheet.view.
        ReportConfig(
            key = "hrmDepartmentSalaryCost",
            title = "Department Salary Cost",
            routeName = "HrmDepartmentSalaryCost",
            webPath = "/hrms/salary-department-cost",
            anyOf = listOf("salary.sheet.view"),
            endpointKey = "hrmDepartmentSalaryCost",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_ONLY,
            startParam = null,
            endParam = null,
            monthYearParam = "month_id",
            monthYearSeparator = "-",
            section = ReportConfig.SECTION_HRM,
            hiddenColumns = listOf("department_id", "department_name_local"),
            columnOrder = listOf(
                "department_name", "employees", "gross", "deduction", "net", "overtime", "total_cost",
            ),
            columnLabels = mapOf(
                "department_name" to "Department",
                "employees" to "Employees",
                "gross" to "Total",
                "deduction" to "Deduction",
                "net" to "Net Salary",
                "overtime" to "Overtime",
                "total_cost" to "Total Cost",
            ),
            totalColumns = listOf("employees", "gross", "deduction", "net", "overtime", "total_cost"),
            totalRowLabel = "Grand Total",
            zeroDashColumns = listOf("gross", "deduction", "net", "overtime", "total_cost"),
            // Only the no-department line has a blank cell (its name) — the web
            // prints "No Department" there.
            replaceValues = mapOf("" to "No Department"),
        ),

        // The web's DailyCostVsProduction (HRM > Salary Reports): each day's
        // payroll cost, accrued from attendance, beside that day's posted
        // Production Entry batches. GET from_date / to_date (Y-m-d, at most 93
        // days), department and product optional; rows at data.days, totals at
        // data.totals. Quantity and per-unit cost come only for one product.
        // The web's day detail and chart stay on the web.
        ReportConfig(
            key = "hrmDailyCostVsProduction",
            title = "Daily Cost vs Production",
            routeName = "HrmDailyCostVsProduction",
            webPath = "/hrms/daily-cost-vs-production",
            anyOf = listOf("salary.sheet.view"),
            endpointKey = "hrmDailyCostVsProduction",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            startParam = "from_date",
            endParam = "to_date",
            dateStyle = ReportDateStyle.API,
            startDateDefault = ReportConfig.StartDateDefault.MONTH_FIRST,
            selectors = listOf(
                ReportSelector("department_id", "All Department", ReportSelectorSource.DEPARTMENT, required = false),
                ReportSelector("product_id", "Product (optional)", ReportSelectorSource.PRODUCT, required = false),
            ),
            section = ReportConfig.SECTION_HRM,
            hiddenColumns = listOf("leave", "holiday"),
            columnOrder = listOf(
                "date", "present", "absent", "salary", "overtime", "absence_cut", "labour_cost",
                "batches", "material_cost", "allocated_cost", "production_cost", "total_cost",
                "output_qty", "unit_cost", "labour_per_unit", "labour_pct",
            ),
            columnLabels = mapOf(
                "date" to "Date",
                "present" to "Present",
                "absent" to "Absent",
                "salary" to "Salary",
                "overtime" to "Overtime",
                "absence_cut" to "Absence Cut",
                "labour_cost" to "Labour Cost",
                "batches" to "Batches",
                "material_cost" to "Material",
                "allocated_cost" to "Other (allocated)",
                "production_cost" to "Production Cost",
                "total_cost" to "Total Cost",
                "output_qty" to "Produced",
                "unit_cost" to "Cost per Unit",
                "labour_per_unit" to "Labour per Unit",
                "labour_pct" to "Labour %",
            ),
            dateColumns = listOf("date"),
            totalColumns = listOf(
                "salary", "overtime", "absence_cut", "labour_cost", "batches",
                "material_cost", "allocated_cost", "production_cost", "total_cost", "output_qty",
            ),
            totalRowLabel = "Grand Total",
            // A zero count reads as "-", as on the web.
            zeroDashColumns = listOf("present", "absent", "batches"),
        ),

        // The web's Monthly Wage Sheet (the Jibika paper, web WageSheet.tsx; API
        // WageSheetController): one row per worker for a month, read live from
        // attendance. Drawn by its own screen (ui/hrm/payroll/WageSheetScreen: the
        // comparison, lock and voucher), which takes the columns from here. The
        // full 30-column paper and its print stay on the web.
        ReportConfig(
            key = "hrmWageSheet",
            title = "Monthly Wage Sheet",
            routeName = "HrmWageSheet",
            webPath = "/hrms/salary-wage-sheet",
            anyOf = listOf("salary.sheet.view"),
            endpointKey = "hrmWageSheet",
            method = ReportMethod.POST,
            filterType = ReportFilterType.BRANCH_ONLY,
            startParam = null,
            endParam = null,
            monthYearParam = "month_id",
            monthYearSeparator = "-",
            section = ReportConfig.SECTION_HRM,
            columnOrder = listOf(
                "name", "card_no", "designation", "total_salary", "working_days", "present_days",
                "absent_days", "ot_hours", "ot_amount", "total_earning", "absence_deduction",
                "advance", "revenue_stamp", "payable",
            ),
            columnLabels = mapOf(
                "name" to "Name",
                "card_no" to "Card No",
                "designation" to "Designation",
                "total_salary" to "Total Salary",
                "working_days" to "Working Days",
                "present_days" to "Present",
                "absent_days" to "Absent",
                "ot_hours" to "OT Hours",
                "ot_amount" to "OT Amount",
                "total_earning" to "Earning",
                "absence_deduction" to "Absence Ded.",
                "advance" to "Advance",
                "revenue_stamp" to "Stamp",
                "payable" to "Payable",
            ),
            textColumns = listOf("name", "card_no", "designation"),
        ),

        // ---- Requisition section (listed by RequisitionMenu) ----
        ReportConfig(
            key = "requisitionComparison",
            title = "Comparison",
            routeName = "RequisitionComparison",
            webPath = "/requisition/comparison",
            anyOf = listOf("requisition.comparison"),
            endpointKey = "requisitionComparison",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            // The only requisition endpoint with real Laravel validation:
            // branch_id + start_date + end_date, yyyy-MM-dd.
            startParam = "start_date",
            endParam = "end_date",
            section = ReportConfig.SECTION_REQUISITION,
            // data.data is `{ "<productId>": {row} }` — a map, not an array.
            responseShape = ReportResponseShape.KEYED_OBJECTS,
            hiddenColumns = listOf(
                "product_id", "requisition_item_total", "requisition_direct_qty",
                "requisition_direct_total", "direct_expense_qty",
                "direct_expense_total", "total_expenditure",
            ),
            columnLabels = mapOf(
                "serial_no" to "Sl",
                "product_name" to "Product",
                "requisition_qty" to "Req. Qty",
                "purchase_qty" to "Pur. Qty",
                "requisition_total" to "Requisition",
                "approved_amt" to "Approved",
                "purchase_total" to "Total Expense",
                "difference" to "Balance",
            ),
        ),
        // ---- Import section (listed by ImportMenu; web 62b0b2a3) ----
        // The server scopes every import report to the caller's company and
        // branches itself, so no Branch box. The web opens with no dates (all
        // files); here the range opens on the year so far.
        ReportConfig(
            key = "importRegister",
            title = "Import Register",
            routeName = "ImportRegister",
            webPath = "/import/report/register",
            section = com.example.cashbookbd.importmgmt.ImportMenu.REPORT_SECTION,
            anyOf = listOf(com.example.cashbookbd.importmgmt.ImportMenu.PERM_REPORT),
            endpointKey = "importRegister",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            startParam = "from_date",
            endParam = "to_date",
            startDateDefault = ReportConfig.StartDateDefault.YEAR_FIRST,
            hideBranchField = true,
            choiceParam = IMPORT_STATUS_CHOICE,
            ledgerParam = "supplier_id",
            ledgerRequired = false,
            hiddenColumns = listOf("file_id"),
            // File No opens the file's stages, top to bottom.
            cellLink = ReportCellLink(
                columns = listOf("file_no"),
                routePrefix = com.example.cashbookbd.importmgmt.ImportMenu.ROUTE_FILE_STAGES,
                idKey = "file_id",
                labelKey = "file_no",
            ),
            columnOrder = listOf(
                "file_no", "pi_date", "pi_no", "supplier_name", "status", "currency",
                "total_foreign", "total_bdt", "landed_cost_bdt", "landed_bdt",
                "purchase_vr_no", "posted_at", "paid_foreign", "due_foreign",
            ),
            columnLabels = mapOf(
                "file_no" to "File No", "pi_date" to "PI Date", "pi_no" to "PI No",
                "supplier_name" to "Supplier", "total_foreign" to "Total (Foreign)",
                "total_bdt" to "Total (BDT)", "landed_cost_bdt" to "Landed Cost",
                "landed_bdt" to "Landed (BDT)", "purchase_vr_no" to "Purchase Voucher",
                "posted_at" to "Posted On", "paid_foreign" to "Paid (Foreign)",
                "due_foreign" to "Due (Foreign)",
            ),
            textColumns = listOf("file_no", "pi_no", "purchase_vr_no"),
            dateColumns = listOf("pi_date", "posted_at"),
            zeroDashColumns = listOf(
                "total_foreign", "total_bdt", "landed_cost_bdt", "landed_bdt", "paid_foreign", "due_foreign",
            ),
            replaceValues = com.example.cashbookbd.importmgmt.ImportMenu.STATUS_LABELS,
        ),
        ReportConfig(
            key = "importSupplierDue",
            title = "Supplier Due",
            routeName = "ImportSupplierDue",
            webPath = "/import/report/due",
            section = com.example.cashbookbd.importmgmt.ImportMenu.REPORT_SECTION,
            anyOf = listOf(com.example.cashbookbd.importmgmt.ImportMenu.PERM_REPORT),
            endpointKey = "importSupplierDue",
            method = ReportMethod.GET,
            // "As of": days left are counted from this date.
            filterType = ReportFilterType.BRANCH_END_DATE,
            startParam = null,
            endParam = "as_of",
            hideBranchField = true,
            ledgerParam = "supplier_id",
            ledgerRequired = false,
            hiddenColumns = listOf("file_id"),
            // File No opens the file's stages, top to bottom.
            cellLink = ReportCellLink(
                columns = listOf("file_no"),
                routePrefix = com.example.cashbookbd.importmgmt.ImportMenu.ROUTE_FILE_STAGES,
                idKey = "file_id",
                labelKey = "file_no",
            ),
            columnLabels = mapOf(
                "file_no" to "File No", "supplier_name" to "Supplier",
                "total_foreign" to "Total (Foreign)", "paid_foreign" to "Paid (Foreign)",
                "due_foreign" to "Due (Foreign)", "file_rate" to "FX Rate",
                "due_bdt" to "Due (BDT)", "payment_terms" to "Payment Terms",
                "due_date" to "Due Date", "days_left" to "Days Left",
            ),
            textColumns = listOf("file_no"),
            dateColumns = listOf("due_date"),
            zeroDashColumns = listOf("total_foreign", "paid_foreign", "due_foreign", "due_bdt"),
            replaceValues = com.example.cashbookbd.importmgmt.ImportMenu.PAYMENT_TERMS_LABELS,
        ),
        ReportConfig(
            key = "importLcStatus",
            title = "LC Status",
            routeName = "ImportLcStatus",
            webPath = "/import/report/lc-status",
            section = com.example.cashbookbd.importmgmt.ImportMenu.REPORT_SECTION,
            anyOf = listOf(com.example.cashbookbd.importmgmt.ImportMenu.PERM_REPORT),
            endpointKey = "importLcStatus",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_ONLY,
            hideBranchField = true,
            // The web's Open LCs / All LCs switch; the server reads blank as open.
            choiceParam = ReportChoiceParam(
                paramKey = "status",
                label = "Show",
                options = listOf(ReportChoice("Open LCs", "open"), ReportChoice("All LCs", "all")),
            ),
            hiddenColumns = listOf("file_id"),
            columnLabels = mapOf(
                "file_no" to "File No", "lc_no" to "LC No", "lc_bank_name" to "LC Bank",
                "lc_date" to "LC Date", "lc_expiry_date" to "LC Expiry",
                "last_shipment_date" to "Last Shipment", "days_to_expiry" to "Days to Expiry",
                "lc_margin_percent" to "Margin %", "margin_held_bdt" to "Margin Held",
                "total_foreign" to "Total (Foreign)", "paid_foreign" to "Paid (Foreign)",
            ),
            textColumns = listOf("file_no", "lc_no"),
            // File No and LC No open the file's stages, top to bottom.
            cellLink = ReportCellLink(
                columns = listOf("file_no", "lc_no"),
                routePrefix = com.example.cashbookbd.importmgmt.ImportMenu.ROUTE_FILE_STAGES,
                idKey = "file_id",
                labelKey = "file_no",
            ),
            dateColumns = listOf("lc_date", "lc_expiry_date", "last_shipment_date"),
            totalColumns = listOf("margin_held_bdt", "total_foreign", "paid_foreign"),
            zeroDashColumns = listOf("lc_margin_percent", "margin_held_bdt", "total_foreign", "paid_foreign"),
            replaceValues = com.example.cashbookbd.importmgmt.ImportMenu.STATUS_LABELS,
        ),
        ReportConfig(
            key = "importProductHistory",
            title = "Product Import History",
            routeName = "ImportProductHistory",
            webPath = "/import/report/product-history",
            section = com.example.cashbookbd.importmgmt.ImportMenu.REPORT_SECTION,
            anyOf = listOf(com.example.cashbookbd.importmgmt.ImportMenu.PERM_REPORT),
            endpointKey = "importProductHistory",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_ONLY,
            hideBranchField = true,
            selectors = listOf(
                ReportSelector(paramKey = "product_id", label = "Select Product", source = ReportSelectorSource.PRODUCT),
            ),
            hiddenColumns = listOf("file_id"),
            // File No opens the file's stages, top to bottom.
            cellLink = ReportCellLink(
                columns = listOf("file_no"),
                routePrefix = com.example.cashbookbd.importmgmt.ImportMenu.ROUTE_FILE_STAGES,
                idKey = "file_id",
                labelKey = "file_no",
            ),
            columnLabels = mapOf(
                "file_no" to "File No", "supplier_name" to "Supplier",
                "unit_price_foreign" to "Unit Price (Foreign)", "fx_rate" to "FX Rate",
                "unit_price_bdt" to "Unit Price (BDT)", "landed_unit_cost" to "Landed Unit Cost",
            ),
            textColumns = listOf("file_no"),
            dateColumns = listOf("date"),
            totalColumns = listOf("qty"),
            zeroDashColumns = listOf("qty", "unit_price_foreign", "unit_price_bdt", "landed_unit_cost"),
            replaceValues = com.example.cashbookbd.importmgmt.ImportMenu.STATUS_LABELS,
        ),
        ReportConfig(
            key = "importLeadTime",
            title = "Supplier Lead Time",
            routeName = "ImportLeadTime",
            webPath = "/import/report/supplier-lead-time",
            section = com.example.cashbookbd.importmgmt.ImportMenu.REPORT_SECTION,
            anyOf = listOf(com.example.cashbookbd.importmgmt.ImportMenu.PERM_REPORT),
            endpointKey = "importLeadTime",
            method = ReportMethod.GET,
            filterType = ReportFilterType.BRANCH_DATE_RANGE,
            startParam = "from_date",
            endParam = "to_date",
            startDateDefault = ReportConfig.StartDateDefault.YEAR_FIRST,
            hideBranchField = true,
            columnLabels = mapOf(
                "supplier_name" to "Supplier",
                "avg_pi_to_shipment" to "PI → Shipment (avg days)",
                "avg_pi_to_arrival" to "PI → Arrival (avg days)",
                "avg_arrival_to_cleared" to "Arrival → Cleared (avg days)",
                "min_pi_to_arrival" to "Fastest (days)",
                "max_pi_to_arrival" to "Slowest (days)",
            ),
            totalColumns = listOf("files"),
        ),
        // Salary Reports is NOT here: it needs the web's Paid/Due action column
        // and payment flow, so it has a native screen — see
        // ui/hrm/SalarySheetScreen, reached via the HRM form route.
    )

    private val byKey: Map<String, ReportConfig> = all.associateBy { it.key }

    fun byKey(key: String?): ReportConfig? = key?.let { byKey[it] }

    /** Reports that close with a Branch Settings → Modules switch: key → menu id. */
    val MODULE_OF: Map<String, String> = mapOf(
        "labourLedger" to "labour_items",
        "deliveryReport" to "invoice",
        "hrmLoanBalance" to "hrm",
        "hrmLoanLedger" to "hrm",
        // Web 01cfec14: Collection Sheet and Monthly Report close with Somity / Area.
        "collectionSheet" to "somity",
        "monthlyReport" to "somity",
        "employeeCollection" to "somity",
        "areaBalance" to "somity",
        "areaCollection" to "somity",
        "areaCollectionDate" to "somity",
    )

    /** True when the user can see the Reports parent section at all. */
    fun hasParentAccess(permissions: List<Permission>?): Boolean =
        Permissions.hasAny(permissions, PARENT_PERMISSIONS)

    /** Reports-section reports the user is allowed to open, in registry order. */
    fun visible(permissions: List<Permission>?): List<ReportConfig> =
        all.filter {
            it.section == ReportConfig.SECTION_REPORTS &&
                Permissions.hasAny(permissions, it.anyOf)
        }

    /**
     * The permissions guarding the report [key], for route-level gates. Routes
     * MUST use this rather than repeating the list, so a rule change here can
     * never leave the menu and the route disagreeing (a stale route gate would
     * let a hidden report open via deep link).
     *
     * An unknown key falls back to the full-access wildcard — fail closed, since
     * a gate that silently allows everyone is the worse failure.
     */
    fun permissionsFor(key: String): List<String> =
        byKey(key)?.anyOf ?: listOf(WILDCARD_PERMISSION)
}

/**
 * Employwise Coll. (web EmployeeCollectionPrint): Coll % is collection over
 * outstanding, "-" when nothing is outstanding. Collection over 13% is grade A,
 * over 7% B, else C; sales over 4,00,000 A, from 2,00,000 B, else C.
 */
/** Web FestivalBonus.tsx:262-274: Due = bonus_amount - payment_amount, "-" when none. */
internal fun augmentBonusDueRow(row: com.google.gson.JsonObject) {
    fun num(key: String): Double =
        row.get(key)?.takeIf { it.isJsonPrimitive }?.asString?.replace(",", "")?.toDoubleOrNull() ?: 0.0
    val due = num("bonus_amount") - num("payment_amount")
    if (due > 0) row.addProperty("due", due) else row.addProperty("due", "-")
}

internal fun augmentEmployeeCollectionRow(row: com.google.gson.JsonObject) {
    fun num(key: String): Double =
        row.get(key)?.takeIf { it.isJsonPrimitive }?.asString?.replace(",", "")?.toDoubleOrNull() ?: 0.0

    val outstanding = num("cur_bal")
    val percent = if (outstanding > 0) num("collection") / outstanding * 100 else null
    row.addProperty("coll_percent", percent?.let { String.format(java.util.Locale.US, "%.2f%%", it) } ?: "-")
    row.addProperty(
        "coll_grade",
        when {
            percent == null -> "-"
            kotlin.math.ceil(percent) > 13 -> "A"
            kotlin.math.ceil(percent) > 7 -> "B"
            else -> "C"
        },
    )
    val sales = num("sales")
    row.addProperty("sales_grade", if (sales > 400000) "A" else if (sales >= 200000) "B" else "C")
}
