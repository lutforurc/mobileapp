package com.example.cashbookbd.importmgmt

import com.example.cashbookbd.session.Permission
import com.example.cashbookbd.session.Permissions

/** One entry of the Import menu (the web sidebar's `import` group). */
data class ImportItem(val key: String, val title: String, val anyOf: List<String>)

/**
 * The web's Import Management menu (react 62b0b2a3), in its sidebar order:
 * four working pages, then the seven reports under a "Reports" label.
 *
 * Mobile is READ-mostly here: the import file itself (items, costs,
 * shipments, documents, payments, posting) stays on the web — the Import Files
 * list opens a file's Landed Cost Sheet instead. HS codes and the account-head
 * settings are editable, as on the web.
 *
 * The drawer also needs the branch's `import_module` switch, exactly as the
 * web sidebar checks it; every api/import route refuses without it.
 */
object ImportMenu {

    const val PERM_VIEW = "import.file.view"
    const val PERM_SETUP = "import.setup"
    const val PERM_REPORT = "import.report"

    /** [com.example.cashbookbd.report.ReportConfig.section] of the import reports. */
    const val REPORT_SECTION = "import"

    const val DASHBOARD_KEY = "importDashboard"
    const val FILES_KEY = "importFiles"
    const val HS_CODES_KEY = "importHsCodes"
    const val SETTINGS_KEY = "importSettings"
    const val REGISTER_KEY = "importRegister"
    const val LANDED_COST_KEY = "importLandedCost"
    const val SUPPLIER_DUE_KEY = "importSupplierDue"
    const val LC_STATUS_KEY = "importLcStatus"
    const val ESTIMATE_KEY = "importEstimateVsActual"
    const val PRODUCT_HISTORY_KEY = "importProductHistory"
    const val LEAD_TIME_KEY = "importLeadTime"

    const val ROUTE_HOME = "import/home"
    const val ROUTE_DASHBOARD = "import/dashboard"
    const val ROUTE_SETTINGS = "import/settings"
    const val ROUTE_ESTIMATE = "import/estimate-vs-actual"
    const val ROUTE_LANDED_COST = "import/landed-cost"
    const val ARG_FILE_ID = "fileId"
    const val ARG_FILE_NO = "fileNo"

    /** Reached from an Import Files row (the AppList cell link appends `/{id}/{file_no}`). */
    const val ROUTE_LANDED_COST_FILE = "import/landed-cost/{fileId}/{fileNo}"

    /** One file's stages as a step bar, reached from an LC Status row (`/{id}/{file_no}`). */
    const val ROUTE_FILE_STAGES = "import/file-stages"
    const val ROUTE_FILE_STAGES_FILE = "import/file-stages/{fileId}/{fileNo}"

    val all: List<ImportItem> = listOf(
        ImportItem(FILES_KEY, "Import Files", listOf(PERM_VIEW)),
        ImportItem(HS_CODES_KEY, "HS Codes", listOf(PERM_VIEW)),
        ImportItem(SETTINGS_KEY, "Import Settings", listOf(PERM_SETUP)),
        ImportItem(REGISTER_KEY, "Import Register", listOf(PERM_REPORT)),
        ImportItem(LANDED_COST_KEY, "Landed Cost Sheet", listOf(PERM_REPORT)),
        ImportItem(SUPPLIER_DUE_KEY, "Supplier Due", listOf(PERM_REPORT)),
        ImportItem(LC_STATUS_KEY, "LC Status", listOf(PERM_REPORT)),
        ImportItem(ESTIMATE_KEY, "Estimate vs Actual", listOf(PERM_REPORT)),
        ImportItem(PRODUCT_HISTORY_KEY, "Product Import History", listOf(PERM_REPORT)),
        ImportItem(LEAD_TIME_KEY, "Supplier Lead Time", listOf(PERM_REPORT)),
    )

    /** The web's `import` menuPermissions key, verbatim. */
    val PARENT_PERMISSIONS: List<String> = listOf(
        PERM_VIEW, "import.file.create", "import.file.edit", "import.cost.edit",
        PERM_SETUP, "import.stock.post", PERM_REPORT,
    )

    /** The web sidebar: any import key AND the branch's Import Module switch. */
    fun hasParentAccess(permissions: List<Permission>?, importModuleOn: Boolean): Boolean =
        importModuleOn && Permissions.hasAny(permissions, PARENT_PERMISSIONS)

    fun visible(permissions: List<Permission>?): List<ImportItem> =
        all.filter { Permissions.hasAny(permissions, it.anyOf) }

    /** The status words the web prints for the API's status codes. */
    val STATUS_LABELS: Map<String, String> = linkedMapOf(
        "draft" to "Draft",
        "lc_open" to "LC Open",
        "shipped" to "Shipped",
        "arrived" to "Arrived",
        "cleared" to "Cleared",
        "posted" to "Posted",
        "closed" to "Closed",
    )

    val PAYMENT_TERMS_LABELS: Map<String, String> = mapOf(
        "at_sight" to "At Sight",
        "usance" to "Usance",
        "tt" to "TT",
        "cad" to "CAD",
    )

    val COST_TYPE_LABELS: Map<String, String> = mapOf(
        "freight" to "Freight",
        "insurance" to "Insurance",
        "customs_duty" to "Customs Duty",
        "regulatory_duty" to "Regulatory Duty",
        "supplementary_duty" to "Supplementary Duty",
        "clearing" to "Clearing",
        "transport" to "Transport",
        "lc_charge" to "LC Charge",
        "other_landed" to "Other (Landed)",
        "import_vat" to "Import VAT",
        "ait" to "AIT",
        "advance_tax" to "Advance Tax",
        "bank_charge" to "Bank Charge",
        "lc_margin" to "LC Margin",
    )

    fun costTypeLabel(type: String): String = COST_TYPE_LABELS[type] ?: type
}
