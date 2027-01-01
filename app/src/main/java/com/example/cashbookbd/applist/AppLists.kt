package com.example.cashbookbd.applist

import com.example.cashbookbd.navigation.Routes
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.SettingsBackupRestore

/** HTTP method used to fetch a list. */
enum class ListMethod { GET, POST }

/**
 * Special cell renderings a column can ask for, beyond numeric/valueMap.
 * The web's Slow Moving list added both (2026-08-15, react 0ff285a).
 */
enum class CellFormat {
    /**
     * dd/MM/yyyy whichever way round the date arrives — the API sends
     * "2023-02-18" into a report where every other date is day-first. Four
     * digit year on purpose: on a row saying a product has not moved in three
     * years, 18/02/23 invites the reader to wonder which century.
     */
    DATE_DMY,

    /**
     * A day count said the way people say it: 1274 → "3 Year 5 Month 29 Day".
     * Converted from the count (365/30), never from the two dates, so it
     * always agrees with the figure the report worked out. Empty parts drop.
     */
    DAY_SPAN,

    /**
     * The Orders list's money column (web d1d38e06 / 925b7c4a): the row's
     * `balance_amount` — what the order still owes — set on the side its
     * `order_type` says (1 = purchase, 2 = sales), with the other side nought
     * and the net beneath. Printed as magnitudes: the column reads
     * OUTSTANDING; direction is the order type, not a minus sign.
     */
    ORDER_OUTSTANDING,

    /** Minutes said as days, hours, minutes: 13312 -> "9d 5h 52m" (web 9981da2e). */
    MINUTE_SPAN,

    /**
     * Login History's duration (web LoginLogReport duration()): fractional
     * minutes as "45m", "7h 25m" or "2h", two decimals at most.
     */
    LOGIN_DURATION,

    /**
     * Login History's Logged Out cell (web 21100e30): "-" on a refused
     * attempt, "Not signed out" with no out time, and the time with
     * "Last active · logged in again" / "Last active · device removed" under
     * it when the row's `out_reason` is not a logout.
     */
    SESSION_END,

    /**
     * The column's number times the row's [AppListColumn.factorKey] — the web's
     * RE Units "Total Price" (size × rate), worked out on the page as there.
     */
    PRODUCT,

    /** A rate as "15%"; nought reads "0%", not a dash (the web's VAT column). */
    PERCENT,

    /**
     * An array of objects, one "label: value" line each — the web's Warehouse
     * Difference warehouses list ([AppListColumn.itemLabelKey] /
     * [AppListColumn.itemValueKey]). An empty array falls back to
     * [AppListColumn.fallbackKey].
     */
    ITEM_LIST,
}

/**
 * One figure in the list's summary strip, derived from the payload's
 * `summary` object: Σ[plus] − Σ[minus]. The Orders list's nine totals are all
 * of this shape ("PO Trx Bal Qty" = purchase_quantity − purchase_trx_quantity).
 * A missing key counts as nought — server-only figures must never be re-summed
 * from the page, which would silently be the wrong scope.
 */
data class ListSummaryTile(
    val label: String,
    val plus: List<String>,
    val minus: List<String> = emptyList(),
    /** Drawn in the attention tone, like the web's amber tiles. */
    val highlight: Boolean = false,
)

/** One column of a list table. [key] supports dot paths for nested fields. */
/** Active / inactive as a glyph (web StatusIcon, owner 1 Jan 2027). */
val STATUS_ICON = mapOf("1" to "✓", "0" to "⊖")

data class AppListColumn(
    val key: String,
    val label: String,
    val numeric: Boolean = false,
    /**
     * Maps a raw cell value to a display label ("1" -> "Active", "4" -> "Sold").
     * A value with no entry falls through to the normal formatting.
     */
    val valueMap: Map<String, String> = emptyMap(),
    /**
     * A second field stacked under the first in the same cell (the web's
     * phone-under-email). Blank sublines simply don't render.
     */
    val sublineKey: String? = null,
    /** A special rendering (date normalisation, day span) — see [CellFormat]. */
    val format: CellFormat? = null,
    /**
     * The server's field name to sort this column by, when it is sortable (the
     * web's `sortKey`). Null = the header is inert.
     */
    val sortKey: String? = null,
    /**
     * For a product-name column: the row key of the product's code. On a Tiles
     * and Sanitary branch the cell then reads "CODE - NAME" (ProductLabel.shown).
     */
    val productCodeKey: String? = null,
    /**
     * A row key whose value replaces this column's when the server sends it
     * (the Tiles and Sanitary "CODE - NAME" list the API builds for an order).
     */
    val preferKey: String? = null,
    /** [CellFormat.PRODUCT]: the row key this column's number is multiplied by. */
    val factorKey: String? = null,
    /** Shown instead of a dash when the cell is empty (the web's "Hotel Other Income"). */
    val emptyText: String? = null,
    /** Every row reads this, whatever the payload says (Online Users' "Online"). */
    val fixedText: String? = null,
    /** [CellFormat.ITEM_LIST]: the keys of each item's label and value, and the row key used when the list is empty. */
    val itemLabelKey: String? = null,
    val itemValueKey: String? = null,
    val fallbackKey: String? = null,
)

/**
 * One extra icon in a row's Action column that opens another screen.
 * [route] builds the destination from the payload row; null hides the icon on
 * that row. [allOf] gates it on every listed permission.
 */
data class ListRowAction(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val allOf: List<String> = emptyList(),
    /** Offered only on a branch whose sales form can be held to an order: Tiles and Trading. */
    val needsOrderForm: Boolean = false,
    val route: (com.google.gson.JsonObject) -> String?,
)

/**
 * A column that opens a screen for its row, the way the web's Orders list makes
 * its Order No. a link. [routePrefix] is followed by the row's [idKey] and
 * [labelKey], URL-encoded — e.g. `orders/delivery-history/{id}/{order_number}`.
 */
data class ListCellLink(
    val columnKey: String,
    val routePrefix: String,
    val idKey: String = "id",
    val labelKey: String = "order_number",
    /** Other columns of the same row that open another screen: column key → its route prefix. */
    val alsoColumns: Map<String, String> = emptyMap(),
) {
    companion object {
        /**
         * Not a route: the screen opens the voucher popup for the number in
         * the cell (web handleVoucherPrint): [labelKey] names that number and
         * [idKey] the voucher's own id.
         */
        const val VOUCHER_POPUP = "voucher-popup"
    }
}

/**
 * The list toolbar's "+ Add" button: [label] opens [route]. Declaring it here
 * keeps the toolbar config-driven — no per-list branching in the screen.
 */
data class ListAddAction(
    val label: String,
    val route: String,
    /**
     * Permissions gating the button (any one suffices) — the web hides New
     * behind e.g. labour.category.edit while the list itself needs only .view.
     * Empty = shown to whoever can see the list.
     */
    val anyOf: List<String> = emptyList(),
)

/**
 * A per-row status switch, shown in a trailing "Action" column. Flipping it posts
 * `{id: <row [idKey]>, status: 0|1}` to [endpoint], mirroring the web list's
 * Action toggle.
 */
data class ListStatusToggle(
    val endpoint: String,
    /** Row field holding the id the server expects back. */
    val idKey: String = "id",
    /** Row field holding the current status (1 = on). */
    val statusKey: String = "status",
    /**
     * When true the id rides the path — POST `{endpoint}/{id}` with
     * `{status: 0|1}` alone in the body (the labour-setup status endpoints,
     * whose update route validates fields a row switch has nothing to send).
     */
    val idInPath: Boolean = false,
    /** Permissions gating the switch (any one) — empty = ungated. */
    val anyOf: List<String> = emptyList(),
)

/**
 * A per-row edit pencil, shown in the trailing "Action" column. Tapping it opens
 * [route] with the row's [idKey] appended.
 *
 * [idKey] defaults to the hashed `branch_id`-style key rather than `id` because
 * the edit and update endpoints resolve a hashed id, while the status toggle
 * posts the raw one — the same row carries both.
 */
data class ListEditAction(
    /** Followed by "/{id}", or with `{id}` in it, filled in place (`coa-l4/form?id={id}`). */
    val route: String,
    val idKey: String,
    /** Permissions gating the pencil (any one) — empty = ungated. */
    val anyOf: List<String> = emptyList(),
    /** When set, rows it answers false for carry no pencil at all (CoA L4's shared heads). */
    val showIf: ((com.google.gson.JsonObject) -> Boolean)? = null,
)

/**
 * A per-row action that POSTs to the server, behind a confirm (the Recycle
 * Bin's Restore, the Orders close/reopen) or straight away when [confirmTitle]
 * is null (the hotel charge type's Reset). [body] builds the request from the
 * payload row; null hides the button on that row. `{key}` placeholders in
 * [endpoint] are filled from the row. With an [input] the dialog asks for one
 * value first, sent under its key.
 */
data class ListConfirmAction(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val endpoint: String,
    val body: (com.google.gson.JsonObject) -> Map<String, Any>?,
    val confirmTitle: String? = null,
    val confirmMessage: (com.google.gson.JsonObject) -> String = { "" },
    val confirmText: String = "Confirm",
    val destructive: Boolean = false,
    /** Permissions gating the button (any one) — empty = ungated. */
    val anyOf: List<String> = emptyList(),
    /** Offered only to the global super admin (user id 1), like the web's key icon. */
    val superAdminOnly: Boolean = false,
    val input: ListActionInput? = null,
    /** A dot path in the response whose value is shown in a dialog afterwards (a temporary password). */
    val resultPath: String? = null,
    val resultTitle: String = "",
    /** Said when the server sends no message of its own. */
    val successMessage: String = "Done.",
)

/** The one value a [ListConfirmAction] asks for: a text box, or a select when [options] is set. */
data class ListActionInput(
    val key: String,
    val label: String,
    /** The row key that fills the box when the dialog opens. */
    val initialKey: String? = null,
    val numeric: Boolean = false,
    val options: ListRemoteOptions? = null,
    /** A first option meaning "none", sent as its id (Set Department's "No Department" = 0). */
    val noneOption: com.example.cashbookbd.ui.reports.model.SelectorOption? = null,
)

/**
 * Options read from an endpoint rather than a selector source: [arrayPath]
 * (a dot path inside the unwrapped payload; blank = the rows found the way the
 * list finds its own) holding objects with [idKey] / [labelKey]. With
 * [dependsOn], the named filter's value is sent too, under its own key, and
 * no options exist until it has one (CoA L2 under the chosen L1).
 */
data class ListRemoteOptions(
    val endpoint: String,
    val params: Map<String, String> = emptyMap(),
    val arrayPath: String = "",
    val idKey: String = "id",
    val labelKey: String = "name",
    val dependsOn: String? = null,
)

/** The control a [ListSelectorFilter] draws. */
enum class ListFilterKind {
    /** A dropdown of options from a source, a list or an endpoint. */
    SELECT,

    /** A type-to-search box over a searchable [ListSelectorFilter.source] (products). */
    SEARCH_SELECT,

    /** A type-to-search account box (the web's DdlMultiline). */
    LEDGER,

    /** A date, sent yyyy-MM-dd. */
    DATE,

    /** A number box, applied on the keyboard's done key. */
    NUMBER,

    /** A tick box sending "1" while ticked. */
    CHECK,
}

/**
 * A per-row delete bin, shown in the trailing "Action" column. Confirming posts
 * an empty body to `{endpointBase}/{row [idKey]}` — the Real Estate module's
 * POST-style delete endpoints. The server refuses deletes with dependants
 * (e.g. an area that still has projects); its message is surfaced as-is.
 */
data class ListDeleteAction(
    val endpointBase: String,
    val idKey: String = "id",
    /**
     * When set, the delete POSTs `{bodyKey: id}` to [endpointBase] instead of
     * appending the id to the path — for ids like the product hash, which is
     * base64 and can carry "/" or "+" that a route path would mangle.
     */
    val bodyKey: String? = null,
    /** Permissions gating the bin (any one) — empty = ungated. */
    val anyOf: List<String> = emptyList(),
)

/** Which branch switch shows a list's second, deeper delete. */
enum class DeepDeleteGate { DELETE_WITH_OPENING_INVOICE }

/**
 * A second delete beside the plain one — the Product List's "Delete with
 * opening invoice" (web b3fa5bf2), shown only while [gate] is on for the
 * branch. The server refuses unless its own conditions all hold.
 */
data class ListDeepDeleteAction(
    val action: ListDeleteAction,
    val gate: DeepDeleteGate,
    val title: String,
    val confirmTitle: String,
)

/**
 * A per-row "what happened to this record" — a clock icon opening
 * [ChangeLogDialog][com.example.cashbookbd.ui.components.ChangeLogDialog]
 * on `GET {endpointBase}/{row [idKey]}`. [subjectKey] names the response's
 * one nested subject object ("customer", "product", …); [subtitleKey] is
 * the field shown under its name (mobile, code, …).
 */
data class ListHistoryAction(
    val endpointBase: String,
    val idKey: String,
    val subjectKey: String,
    val subtitleKey: String = "",
    /** Permissions gating the icon (any one) — empty = ungated. */
    val anyOf: List<String> = emptyList(),
)

/**
 * A list screen: fetch [endpoint] (with [params]) and render the returned rows as
 * a table of [columns]. The row array is located defensively (top-level array,
 * `data.data`, or a paginator's `data.data.data`). Read-only unless it declares a
 * [statusToggle].
 */
data class AppListSpec(
    val key: String,
    val title: String,
    val endpoint: String,
    val method: ListMethod,
    val params: Map<String, String> = emptyMap(),
    val columns: List<AppListColumn>,
    val anyOf: List<String> = emptyList(),
    /** Server-side paginated (sends `page`/`per_page`, response is a paginator). */
    val paginated: Boolean = false,
    val perPage: Int = 25,
    /** When set, each row gets an Action column with a status switch. */
    val statusToggle: ListStatusToggle? = null,
    /** When set, the toolbar shows a "+ Add" button opening the create screen. */
    val addAction: ListAddAction? = null,
    /**
     * The screen's key in the `tutorial_videos` table. Shown as a play button
     * in the app bar while the branch's `need_demo_tutorial` setting is on and
     * an operator has recorded a video against that key — the web's own gate.
     * The URL is not compiled in; see
     * [com.example.cashbookbd.ui.components.TutorialScreens].
     */
    val tutorialScreen: String? = null,
    /** When set, each row gets an edit pencil in the Action column. */
    val editAction: ListEditAction? = null,
    /** When set, each row gets a delete bin (with confirm) in the Action column. */
    val deleteAction: ListDeleteAction? = null,
    /** A second, deeper delete gated on a branch switch (see [ListDeepDeleteAction]). */
    val deepDeleteAction: ListDeepDeleteAction? = null,
    /** When set, each row gets a clock icon opening its change log in the Action column. */
    val historyAction: ListHistoryAction? = null,
    /** Pagination key overrides — the check-register endpoint reads `perPage`. */
    val pageParam: String = "page",
    val perPageParam: String = "per_page",
    /**
     * Product List only: while the branch's "Opening ongoing" flag is on, each
     * row gets an opening stock entry (IMEI/qty/rate → `product/update-qty-rate`),
     * mirroring the web's inline columns. Rows must carry `product_id`,
     * `openingbalance` and `purchase` for the dialog to pre-fill.
     */
    val openingStock: Boolean = false,
    /**
     * Figures drawn in a strip above the table from the payload's `summary`
     * object (beside the paginator). Computed server-side over EVERY row the
     * filter matched, so a page turn does not move them.
     */
    val summaryTiles: List<ListSummaryTile> = emptyList(),
    /**
     * One extra dropdown in the toolbar, sent as `{filterKey: value}` alongside
     * `search` — the Login Log's Result filter (Everything/Success/Failed).
     * The first option is the "no filter" value (sent as "", or simply omitted).
     */
    val filterKey: String? = null,
    val filterLabel: String = "Filter",
    val filterOptions: List<com.example.cashbookbd.ui.reports.model.SelectorOption> = emptyList(),
    /** A search box sent as `search`, applied on the keyboard's search key (web 681144ed). */
    val searchable: Boolean = false,
    /** Server-side dropdown filters whose options come from a selector source (web b0e11824). */
    val selectorFilters: List<ListSelectorFilter> = emptyList(),
    /**
     * Server-side column sorting (web e07fd750): the parameter a chosen column's
     * [AppListColumn.sortKey] is sent under, and the one its direction ("asc"/
     * "desc") rides. Null = this list has no sortable headers.
     */
    val sortParam: String? = null,
    val dirParam: String? = null,
    /** When set, that column's cell is a link opening another screen for the row. */
    val cellLink: ListCellLink? = null,
    /** Each row gets an eye button opening the unit-payment details (Receive Register, web a6bdc3f1). */
    val paymentView: Boolean = false,
    /** A row icon opening another screen (see [ListRowAction]). */
    val rowActions: List<ListRowAction> = emptyList(),
    /** The name the search box's text is sent under (the Real Estate lists read `q`). */
    val searchParam: String = "search",
    /** Row actions that post to the server, each behind its confirm (see [ListConfirmAction]). */
    val confirmActions: List<ListConfirmAction> = emptyList(),
)

/**
 * One server-side filter: `{paramKey: value}`, blank = all. Its options come
 * from [source], a fixed [options] list, or an endpoint ([remote]); [kind]
 * says which control draws it.
 */
data class ListSelectorFilter(
    val paramKey: String,
    val label: String,
    val source: com.example.cashbookbd.report.ReportSelectorSource? = null,
    /** The "no filter" option's label; null = the list has no such option (Orders' status). */
    val allLabel: String? = "All",
    val kind: ListFilterKind = ListFilterKind.SELECT,
    val options: List<com.example.cashbookbd.ui.reports.model.SelectorOption> = emptyList(),
    val remote: ListRemoteOptions? = null,
    val defaultValue: String = "",
    /** Opens on the signed-in branch, as the web's Employees list does. */
    val defaultToBranch: Boolean = false,
    /** The "all" option only on a head office branch (branch type 1), like the web's project picker. */
    val allOnlyForHeadOffice: Boolean = false,
    /** Sent in place of a blank (or nought) value — Slow Moving's days fall back to 90. */
    val blankValue: String? = null,
    /** Leave the param out while blank, rather than sending "". */
    val omitBlank: Boolean = false,
    /** Offered only while the company keeps a local language (the "name missing" tick). */
    val needsLocalLanguage: Boolean = false,
)

/** A row field as text ("" when absent or not a plain value). */
private fun com.google.gson.JsonObject.text(key: String): String =
    get(key)?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()

/** A row field as a number, when it is one. */
private fun com.google.gson.JsonObject.number(key: String): Double? =
    get(key)?.takeIf { it.isJsonPrimitive }?.asString?.toDoubleOrNull()

/** Read as true the way the web's `Boolean(...)` / `row.x ?` would (1, "1", true). */
private fun com.google.gson.JsonObject.truthy(key: String): Boolean {
    val v = get(key)?.takeIf { it.isJsonPrimitive }?.asString ?: return false
    return v.equals("true", ignoreCase = true) || (v.toDoubleOrNull()?.let { it != 0.0 } == true)
}

/**
 * The CoA lists' filters (web CoaL2/L3/L4.tsx): the level-1 head from the L1
 * list itself (per_page 500, as the web asks), the level 2 under it, and the
 * "name missing" tick — each riding on the list call as coal1_id / coal2_id /
 * missing_local.
 */
private val COA_L1_FILTER = ListSelectorFilter(
    "coal1_id", "CoA L1", allLabel = "All Chart of Accounts L1",
    remote = ListRemoteOptions(
        endpoint = "coal1/coal1-list",
        params = mapOf("page" to "1", "per_page" to "500", "search" to ""),
    ),
)
private val COA_L2_FILTER = ListSelectorFilter(
    "coal2_id", "CoA L2", allLabel = "All CoA L2",
    remote = ListRemoteOptions(
        endpoint = "coal2/coal2-list",
        params = mapOf("page" to "1", "per_page" to "500", "search" to ""),
        dependsOn = "coal1_id",
    ),
)
private val MISSING_LOCAL_FILTER = ListSelectorFilter(
    "missing_local", "Local name missing", kind = ListFilterKind.CHECK, needsLocalLanguage = true,
)

/** The stock alerts' filters (web StockAlertProducts.tsx 409-470 / LowStockProducts.tsx 106-108). */
private val STOCK_ALERT_FILTERS = listOf(
    ListSelectorFilter("category_id", "Category", com.example.cashbookbd.report.ReportSelectorSource.CATEGORY, "All Categories"),
    ListSelectorFilter("brand_id", "Brand", com.example.cashbookbd.report.ReportSelectorSource.BRAND, "All Brands"),
)

/**
 * Attendance Setup rows (web 2026-12-31): a bin only on a row the API says
 * nothing uses (`in_use: false`); the server refuses one in use all the same.
 */
private fun setupDelete(path: String, nameKey: String) = ListConfirmAction(
    label = "Delete",
    icon = androidx.compose.material.icons.Icons.Rounded.DeleteForever,
    endpoint = "hrms/attendance/$path/delete/{id}",
    body = { row ->
        val inUse = row.get("in_use")?.takeIf { it.isJsonPrimitive }?.asBoolean
        if (inUse == false && row.text("id").isNotBlank()) emptyMap() else null
    },
    confirmTitle = "Delete permanently?",
    confirmMessage = { row -> row.text(nameKey) },
    confirmText = "Delete",
    destructive = true,
    successMessage = "Deleted",
)

/** The employee settings payload (`hrms/employee/settings`) the Employees filters read their options from. */
private fun employeeSettings(arrayPath: String) =
    ListRemoteOptions(endpoint = "hrms/employee/settings", arrayPath = arrayPath)

/**
 * One Employees-row button filling a detail the API lists in the row's
 * `missing_info` (web fb59c685), saved through `update/ui/{id}`.
 */
private fun missingInfoAction(key: String, label: String, numeric: Boolean = false) = ListConfirmAction(
    label = label,
    icon = androidx.compose.material.icons.Icons.Rounded.EditNote,
    endpoint = "hrms/employee/update/ui/{id}",
    body = { row ->
        val missing = row.get("missing_info")?.takeIf { it.isJsonArray }?.asJsonArray
            ?.any { it.isJsonPrimitive && it.asString == key } == true
        if (missing && row.text("id").isNotBlank()) emptyMap() else null
    },
    confirmTitle = label,
    confirmMessage = { row -> row.text("name") },
    confirmText = "Save",
    input = ListActionInput(key = key, label = label, numeric = numeric),
    successMessage = "Updated",
)

/**
 * Registry of the read-only list screens shared by the VR Settings and Admin
 * sections. Keyed by the same item key their menus use.
 */
object AppLists {

    val all: List<AppListSpec> = listOf(
        // ---- VR Settings ----
        AppListSpec(
            key = "recycleBin",
            title = "Recycle Bin",
            endpoint = "voucher-settings/recyclebin",
            method = ListMethod.POST,
            columns = listOf(
                AppListColumn("vr_no", "Voucher No"),
                AppListColumn("vr_date", "Date"),
                AppListColumn("coal_name", "Name"),
                AppListColumn("delete_by", "Deleted By"),
                AppListColumn("delete_at", "Deleted At"),
                AppListColumn("debit", "Debit", numeric = true),
                AppListColumn("credit", "Credit", numeric = true),
            ),
            // The number opens the deleted voucher in the popup, as the web
            // Recycle Bin opens it (VoucherPrintRegistry).
            cellLink = ListCellLink(
                columnKey = "vr_no",
                routePrefix = ListCellLink.VOUCHER_POPUP,
                idKey = "mtm_id",
                labelKey = "vr_no",
            ),
            anyOf = listOf("voucher.recycle"),
            paginated = true,
            // The web row's Restore and Delete (Recyclebin.tsx 257-258), each
            // behind its confirm; both post `{id}` (a string, as the API
            // validates it) to voucher-settings.
            confirmActions = listOf(
                ListConfirmAction(
                    label = "Restore",
                    icon = androidx.compose.material.icons.Icons.Rounded.RestoreFromTrash,
                    endpoint = "voucher-settings/restore-recyclebin",
                    body = { row -> row.text("id").takeIf { it.isNotBlank() }?.let { mapOf("id" to it) } },
                    confirmTitle = "Confirm Restore",
                    confirmMessage = { row -> "Restore this voucher?\n" + row.text("vr_no").ifBlank { row.text("id") } },
                    confirmText = "Restore",
                    anyOf = listOf("voucher.delete"),
                    successMessage = "Voucher restored successfully",
                ),
                ListConfirmAction(
                    label = "Delete permanently",
                    icon = androidx.compose.material.icons.Icons.Rounded.DeleteForever,
                    endpoint = "voucher-settings/remove-recyclebin",
                    body = { row -> row.text("id").takeIf { it.isNotBlank() }?.let { mapOf("id" to it) } },
                    confirmTitle = "Confirm Deletion",
                    confirmMessage = { row -> "Delete this item permanently?\n" + row.text("vr_no").ifBlank { row.text("id") } },
                    confirmText = "Delete",
                    destructive = true,
                    anyOf = listOf("voucher.delete"),
                    successMessage = "Voucher deleted successfully",
                ),
            ),
        ),
        AppListSpec(
            key = "logChanges",
            title = "Log Changes",
            endpoint = "history/log-activities",
            method = ListMethod.POST,
            columns = listOf(
                AppListColumn("main_transaction.vr_no", "Vr No"),
                AppListColumn("main_transaction.vr_date", "Vr Date"),
                AppListColumn("action", "Action"),
                AppListColumn("created_at", "Action Time"),
                AppListColumn("action_by_user.name", "Action By"),
                AppListColumn("branch.name", "Branch"),
                AppListColumn("status_label", "Status"),
            ),
            anyOf = listOf("log.changes"),
            paginated = true,
        ),

        // ---- Admin ----

        AppListSpec(
            key = "companyList",
            title = "Company Settings",
            endpoint = "company/company-list",
            method = ListMethod.GET,
            params = mapOf("search" to ""),
            columns = listOf(
                AppListColumn("name", "Company"),
                AppListColumn("contact_person", "Contact Person"),
                AppListColumn("phone", "Phone"),
                AppListColumn("mobile", "Mobile"),
            ),
            tutorialScreen = com.example.cashbookbd.ui.components.TutorialScreens.COMPANY_LIST,
            // Company List is gated on company.view in the web sidebar, matching
            // its Admin menu entry (not branch.view).
            anyOf = listOf("company.view"),
            paginated = true,
            // Row pencil → the company edit form (name/contact/notes; the
            // update endpoint accepts the raw id as well as the hashed one).
            editAction = ListEditAction(route = Routes.COMPANY_EDIT, idKey = "id"),
        ),

        AppListSpec(
            key = "branchList",
            title = "Branch Settings",
            endpoint = "branch/branch-list",
            method = ListMethod.GET,
            params = mapOf("search" to ""),
            columns = listOf(
                AppListColumn("name", "Branch Name"),
                AppListColumn("contact_person", "Contact Person"),
                AppListColumn("business_type", "Business Type"),
                AppListColumn("phone", "Phone"),
                // No Status column — the Action toggle already shows it.
            ),
            tutorialScreen = com.example.cashbookbd.ui.components.TutorialScreens.BRANCH_LIST,
            anyOf = listOf("branch.view"),
            paginated = true,
            statusToggle = ListStatusToggle(endpoint = "branch/branch-status"),
            // The web shows Add Branch only to holders of branch.create.
            addAction = ListAddAction(label = "Add Branch", route = Routes.BRANCH_ADD, anyOf = listOf("branch.create")),
            editAction = ListEditAction(route = Routes.BRANCH_EDIT, idKey = "branch_id"),
        ),
        
        AppListSpec(
            key = "userList",
            title = "User List",
            endpoint = "user/user-list",
            method = ListMethod.GET,
            params = mapOf("search" to "", "owners_only" to "0"),
            columns = listOf(
                AppListColumn("name", "User Name"),
                AppListColumn("branch", "Branch"),
                AppListColumn("email", "Email"),
                AppListColumn("role_name", "Role"),
            ),
            anyOf = listOf("all.user.view", "user.view"),
            paginated = true,
            addAction = ListAddAction(label = "Add User", route = Routes.USER_ADD),
        ),
        AppListSpec(
            key = "companyUser",
            title = "Company User",
            endpoint = "user/user-list",
            method = ListMethod.GET,
            params = mapOf("search" to "", "owners_only" to "1"),
            columns = listOf(
                AppListColumn("name", "User Name"),
                AppListColumn("company", "Company"),
                AppListColumn("branch", "Branch"),
                // The web stacks the phone under the email in the same column.
                AppListColumn("email", "Email", sublineKey = "phone"),
                // Last Transaction Date (web c4fd4cf2; API ce368d2e).
                AppListColumn("last_transaction_date", "LTD", format = CellFormat.DATE_DMY),
                // The user's primary role (web CompanyUsers.tsx 440-451).
                AppListColumn("role_name", "Role"),
            ),
            // Company User is gated on company.user in the web sidebar, matching
            // its Admin menu entry.
            anyOf = listOf("company.user", "user.view"),
            paginated = true,
            // The row pencil (web CompanyUsers.tsx 462): the user edit screen,
            // on the hashed user_id. Gated like that screen's own route here.
            editAction = ListEditAction(
                route = Routes.USER_EDIT,
                idKey = "user_id",
                anyOf = listOf("all.user.view", "user.view"),
            ),
            // The key icon (web 464-466): owner list only, which the app reads
            // as the global super admin (user id 1).
            confirmActions = listOf(
                ListConfirmAction(
                    label = "Generate temporary password",
                    icon = androidx.compose.material.icons.Icons.Rounded.Key,
                    endpoint = "user/temporary-password/{user_id}",
                    body = { row -> if (row.text("user_id").isNotBlank()) emptyMap() else null },
                    superAdminOnly = true,
                    resultPath = "data.data.temporary_password",
                    resultTitle = "Temporary password",
                    successMessage = "Temporary password generated successfully.",
                ),
            ),
        ),
        AppListSpec(
            key = "onlineUsers",
            title = "Online Users",
            endpoint = "user/online-users",
            method = ListMethod.GET,
            // Web OnlineUsers.tsx 66-100: Status (always Online — the endpoint
            // lists only who is), then name, branch, email, role, last seen.
            columns = listOf(
                AppListColumn("status", "Status", fixedText = "Online"),
                AppListColumn("name", "User Name"),
                AppListColumn("branch", "Branch"),
                AppListColumn("email", "Email"),
                AppListColumn("role", "Role"),
                AppListColumn("last_seen_at", "Last Seen"),
            ),
            // Online Users is gated on online.users alone, as the web's route is
            // (App.tsx 731).
            anyOf = listOf("online.users"),
        ),
        AppListSpec(
            key = "loginHistory",
            title = "Login History",
            endpoint = "user/login-log",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("serial", "Sl"),
                AppListColumn(
                    "result", "Result",
                    valueMap = mapOf("success" to "Success", "failed" to "Refused"),
                ),
                AppListColumn("user_name", "User"),
                // Only a refused attempt carries this — the raw text typed when
                // no user could be resolved from it at all.
                AppListColumn("login_input", "Typed Input"),
                AppListColumn("reason", "Reason"),
                AppListColumn("company", "Company"),
                AppListColumn("branch", "Branch"),
                AppListColumn("in_time", "Logged In"),
                // A session never signed out of has an empty out time and no
                // duration — the log cannot tell someone still working from
                // someone who closed the tab, so it claims neither.
                AppListColumn("out_time", "Logged Out", format = CellFormat.SESSION_END),
                AppListColumn("duration_minutes", "Duration", format = CellFormat.LOGIN_DURATION),
                AppListColumn("ip_address", "IP Address"),
                AppListColumn("computer_name", "Device"),
            ),
            anyOf = listOf("user.login.log"),
            filterKey = "result",
            filterLabel = "Result",
            filterOptions = listOf(
                com.example.cashbookbd.ui.reports.model.SelectorOption("", "Everything"),
                com.example.cashbookbd.ui.reports.model.SelectorOption("success", "Success"),
                com.example.cashbookbd.ui.reports.model.SelectorOption("failed", "Refused"),
            ),
            paginated = true,
            perPage = 20,
        ),
        AppListSpec(
            key = "orders",
            title = "Orders",
            endpoint = "invoice/order/list",
            method = ListMethod.GET,
            // The status rides as a filter now (Active by default, as on the web).
            searchable = true,
            // Web Orders.tsx 1535-1615 / ordersSlice.tsx 107-109: type, status,
            // account, product and the two dates, sent under the list's own keys.
            selectorFilters = listOf(
                ListSelectorFilter(
                    "order_type", "Order Type", allLabel = "All Order Types",
                    options = listOf(
                        com.example.cashbookbd.ui.reports.model.SelectorOption("1", "Purchase"),
                        com.example.cashbookbd.ui.reports.model.SelectorOption("2", "Sales"),
                        com.example.cashbookbd.ui.reports.model.SelectorOption("3", "Stock"),
                    ),
                ),
                ListSelectorFilter(
                    "status", "Order Status", allLabel = null, defaultValue = "1",
                    options = listOf(
                        com.example.cashbookbd.ui.reports.model.SelectorOption("1", "Active"),
                        com.example.cashbookbd.ui.reports.model.SelectorOption("2", "Inactive"),
                    ),
                ),
                ListSelectorFilter("order_for", "Account", kind = ListFilterKind.LEDGER),
                ListSelectorFilter(
                    "product_id", "Product",
                    source = com.example.cashbookbd.report.ReportSelectorSource.PRODUCT,
                    kind = ListFilterKind.SEARCH_SELECT,
                ),
                ListSelectorFilter("start_date", "Order Start Date", kind = ListFilterKind.DATE),
                ListSelectorFilter("end_date", "Order End Date", kind = ListFilterKind.DATE),
            ),
            // The row pencil (web Orders.tsx 1083) → the order form in edit mode.
            editAction = ListEditAction(route = "orders/edit/{id}", idKey = "id"),
            // The web's toggle (Orders.tsx 1127-1170 / 1952-1963): status 1
            // closes to 2, anything else reopens to 1, each behind its confirm.
            confirmActions = listOf(
                ListConfirmAction(
                    label = "Close",
                    icon = androidx.compose.material.icons.Icons.Rounded.Lock,
                    endpoint = "invoice/order/status",
                    body = { row ->
                        val id = row.number("id")?.toLong()
                        if (id != null && row.number("status")?.toInt() == 1) mapOf("id" to id, "status" to 2) else null
                    },
                    confirmTitle = "Confirm Action",
                    confirmMessage = { row -> "Are you sure you want to close the order ${row.text("order_number")}?" },
                    confirmText = "Close",
                    destructive = true,
                    successMessage = "Order inactivated successfully.",
                ),
                ListConfirmAction(
                    label = "Reopen",
                    icon = androidx.compose.material.icons.Icons.Rounded.LockOpen,
                    endpoint = "invoice/order/status",
                    body = { row ->
                        val id = row.number("id")?.toLong()
                        if (id != null && row.number("status")?.toInt() != 1) mapOf("id" to id, "status" to 1) else null
                    },
                    confirmTitle = "Confirm Action",
                    confirmMessage = { row -> "Are you sure you want to reopen the order ${row.text("order_number")}?" },
                    confirmText = "Reopen",
                    successMessage = "Order activated successfully.",
                ),
            ),
            columns = listOf(
                AppListColumn("order_number", "Order No"),
                AppListColumn("order_date", "Date"),
                AppListColumn("order_for", "Order For"),
                AppListColumn("product_name", "Product", preferKey = "product_label"),
                AppListColumn("order_rate", "Rate", numeric = true),
                AppListColumn("total_order", "Order Qty", numeric = true),
                AppListColumn("trx_quantity", "Trx Qty", numeric = true),
                // The web's three-line money column: PO Trx Bal Amt / DO Trx
                // Bal Amt / Balance Amount (react d1d38e06, api df9232ad).
                AppListColumn(
                    "balance_amount", "Bal. Amt (PO / DO / Net)",
                    numeric = true, format = CellFormat.ORDER_OUTSTANDING,
                ),
            ),
            anyOf = listOf("order.view"),
            paginated = true,
            addAction = ListAddAction(label = "Create Order", route = Routes.ORDER_ADD),
            // The Order No. opens that order's delivery history, as the web's
            // order number does. The id and the number both travel, so the
            // screen opens on the right order without a second pick.
            cellLink = ListCellLink(
                columnKey = "order_number",
                routePrefix = Routes.ORDER_DELIVERY_HISTORY,
            ),
            // Bag icon (web): a purchase order with something still to come
            // opens Project Purchase filled from it.
            rowActions = listOf(ListRowAction(
                label = "Create Project Purchase",
                icon = androidx.compose.material.icons.Icons.Rounded.ShoppingBag,
                allOf = listOf("order.project.purchase.create", "real.estate.project.purchase.view"),
                route = { row ->
                    fun num(key: String) = row.get(key)?.takeIf { it.isJsonPrimitive }?.asString?.toDoubleOrNull()
                    val id = row.get("id")?.takeIf { it.isJsonPrimitive }?.asString
                    val isPurchase = (num("order_type") ?: num("type_id"))?.toInt() == 1
                    val remaining = (num("total_order") ?: 0.0) - (num("trx_quantity") ?: 0.0)
                    if (id != null && isPurchase && remaining > 0) "${Routes.PROJECT_PURCHASE_FROM_ORDER}/$id" else null
                },
            ), ListRowAction(
                // Green button (web): a sales order with something still to
                // deliver opens the Tiles sale filled from it.
                label = "Create Invoice",
                icon = androidx.compose.material.icons.Icons.Rounded.Description,
                allOf = listOf("sales.create"),
                needsOrderForm = true,
                route = { row ->
                    fun num(key: String) = row.get(key)?.takeIf { it.isJsonPrimitive }?.asString?.toDoubleOrNull()
                    fun text(key: String) = row.get(key)?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                    val isSale = (num("order_type") ?: num("type_id"))?.toInt() == 2
                    val remaining = (num("total_order") ?: 0.0) - (num("trx_quantity") ?: 0.0)
                    if (text("id").isNotBlank() && isSale && remaining > 0) {
                        val no = android.net.Uri.encode(text("order_number").ifBlank { text("id") })
                        "${com.example.cashbookbd.navigation.ParityRoutes.SALES_FROM_ORDER}/${text("id")}/$no"
                    } else null
                },
            )),
            // The nine totals, always all nine in this order whatever the
            // order-type filter says (react bb088adf / 7fd5edbc): filtered to
            // purchases, the DO tiles simply read nought.
            summaryTiles = listOf(
                ListSummaryTile("Total Trx Qty", plus = listOf("trx_quantity")),
                ListSummaryTile("PO Trx Qty", plus = listOf("purchase_trx_quantity")),
                ListSummaryTile("DO Trx Qty", plus = listOf("sales_trx_quantity")),
                ListSummaryTile(
                    "PO Trx. Bal. Qty",
                    plus = listOf("purchase_quantity"), minus = listOf("purchase_trx_quantity"),
                    highlight = true,
                ),
                ListSummaryTile(
                    "DO Trx. Bal. Qty",
                    plus = listOf("sales_quantity"), minus = listOf("sales_trx_quantity"),
                    highlight = true,
                ),
                ListSummaryTile(
                    "Trx. Def. Qty",
                    plus = listOf("purchase_quantity", "sales_trx_quantity"),
                    minus = listOf("purchase_trx_quantity", "sales_quantity"),
                    highlight = true,
                ),
                ListSummaryTile(
                    "PO Trx Bal Amt",
                    plus = listOf("purchase_amount"), minus = listOf("purchase_trx_amount"),
                ),
                ListSummaryTile(
                    "DO Trx Bal Amt",
                    plus = listOf("sales_amount"), minus = listOf("sales_trx_amount"),
                ),
                ListSummaryTile(
                    "Balance Amount",
                    plus = listOf("purchase_amount", "sales_trx_amount"),
                    minus = listOf("purchase_trx_amount", "sales_amount"),
                    highlight = true,
                ),
            ),
        ),
        AppListSpec(
            key = "smsTemplates",
            title = "SMS Templates",
            endpoint = "admin/sms/templates",
            method = ListMethod.GET,
            params = mapOf("search" to ""),
            columns = listOf(
                AppListColumn("name", "Template"),
                AppListColumn("code", "Key"),
                AppListColumn("body", "Message"),
                AppListColumn(
                    "status", "Status",
                    valueMap = mapOf("1" to "Active", "0" to "Inactive"),
                ),
            ),
            anyOf = listOf("sms.templates"),
            paginated = true,
            // Reading what the messages say and rewriting them are separate
            // trusts (web 70a2dca / api 04be826b): what is saved here is texted
            // to customers over the branch's name, unattended. The store/update
            // endpoints 403 without sms.template.edit; these gates keep the
            // buttons honest about it.
            addAction = ListAddAction(
                label = "New Template",
                route = Routes.SMS_TEMPLATE_ADD,
                anyOf = listOf("sms.template.edit"),
            ),
            editAction = ListEditAction(
                route = Routes.SMS_TEMPLATE_EDIT,
                idKey = "id",
                anyOf = listOf("sms.template.edit"),
            ),
            // Deleting is one step past rewriting — a deleted code stops that
            // SMS going out at all, silently. Its own permission; the server
            // checks it again and answers 403 with the reason.
            deleteAction = ListDeleteAction(
                endpointBase = "admin/sms/templates/delete",
                anyOf = listOf("sms.template.delete"),
            ),
        ),
        AppListSpec(
            key = "roles",
            title = "Roles",
            endpoint = "role/role-list",
            method = ListMethod.GET,
            columns = listOf(AppListColumn("name", "Role")),
            anyOf = listOf("roles.view"),
        ),

        // ---- Customers ----
        AppListSpec(
            key = "customers",
            title = "Customers",
            endpoint = "contact/details",
            method = ListMethod.POST,
            params = mapOf("search" to ""),
            columns = listOf(
                AppListColumn("name", "Name"),
                AppListColumn("national_id", "National ID"),
                AppListColumn("openingbalance", "Opening", numeric = true),
                AppListColumn("manual_address", "Address"),
                AppListColumn("ledger_page", "Ledger Page"),
                AppListColumn("mobile", "Mobile"),
            ),
            anyOf = listOf("cs.view"),
            paginated = true,
            addAction = ListAddAction(label = "Add Customer", route = Routes.CUSTOMER_ADD),
            // Row pencil → set the customer's opening balance / ledger page.
            editAction = ListEditAction(route = Routes.CUSTOMER_EDIT, idKey = "id"),
        ),
        AppListSpec(
            key = "coaL1",
            title = "CoA L1",
            endpoint = "coal1/coal1-list",
            method = ListMethod.GET,
            params = mapOf("search" to ""),
            columns = listOf(
                AppListColumn("serial", "Sl"),
                AppListColumn("name", "Chart of Account L1"),
            ),
            anyOf = listOf("coa.l1.view"),
            paginated = true,
        ),
        AppListSpec(
            key = "coaL2",
            title = "CoA L2",
            endpoint = "coal2/coal2-list",
            method = ListMethod.GET,
            params = mapOf("search" to ""),
            columns = listOf(
                AppListColumn("serial", "Sl"),
                AppListColumn("name", "Chart of Account L2"),
                AppListColumn("l1_name", "CoA L1"),
            ),
            anyOf = listOf("coa.l2.view"),
            paginated = true,
            // coal2Sliders.tsx 23: coal1_id and missing_local.
            selectorFilters = listOf(COA_L1_FILTER, MISSING_LOCAL_FILTER),
        ),
        AppListSpec(
            key = "coaL3",
            title = "CoA L3",
            endpoint = "coal3/coal3-list",
            method = ListMethod.GET,
            params = mapOf("search" to ""),
            columns = listOf(
                AppListColumn("serial", "Sl"),
                AppListColumn("name", "Chart of Account L3"),
                AppListColumn("l2_name", "CoA L2"),
                AppListColumn("source_name", "Source"),
            ),
            anyOf = listOf("coa.l3.view"),
            paginated = true,
            // coal3Sliders.tsx 48: coal1_id, coal2_id and missing_local.
            selectorFilters = listOf(COA_L1_FILTER, COA_L2_FILTER, MISSING_LOCAL_FILTER),
            addAction = ListAddAction(label = "New COA L3", route = Routes.COA_L3_ADD),
            editAction = ListEditAction(route = Routes.COA_L3_EDIT, idKey = "id"),
        ),
        AppListSpec(
            key = "coaL4",
            title = "CoA L4",
            endpoint = "coal4/coal4-list",
            method = ListMethod.GET,
            params = mapOf("search" to ""),
            columns = listOf(
                AppListColumn("name", "Chart of Account L4"),
                AppListColumn("l3_name", "CoA L3"),
                AppListColumn("l2_name", "CoA L2"),
            ),
            anyOf = listOf("coa.l4.view"),
            paginated = true,
            // coal4Sliders.tsx 58: coal1_id, coal2_id and missing_local.
            selectorFilters = listOf(COA_L1_FILTER, COA_L2_FILTER, MISSING_LOCAL_FILTER),
            // Web CoaL4.tsx 326 "New Head Entry" and 226 the row pencil — the
            // one form, blank id for a new head. No pencil on a shared head
            // (no company on it), as the web hides it there.
            addAction = ListAddAction(label = "New Head Entry", route = "coa-l4/form?id="),
            editAction = ListEditAction(
                route = "coa-l4/form?id={id}",
                idKey = "id",
                showIf = { row -> !(if (row.has("is_global")) row.truthy("is_global") else !row.truthy("company_id")) },
            ),
        ),

        // ---- Products (master lists) ----
        AppListSpec(
            key = "brandList",
            title = "Brand",
            endpoint = "product/brand/list",
            method = ListMethod.GET,
            params = mapOf("search" to ""),
            columns = listOf(
                AppListColumn("name", "Brand"),
                AppListColumn("contacts", "Contact"),
                AppListColumn("email", "Email"),
                AppListColumn("address", "Address"),
            ),
            anyOf = listOf("brand.list"),
            paginated = true,
            addAction = ListAddAction(label = "New Brand", route = Routes.BRAND_ADD),
            // Web Brands.tsx 212-213: the pencil (the brand form, built
            // separately) and the bin, POST product/brand/delete/{id}.
            editAction = ListEditAction(route = "products/brand/edit/{id}", idKey = "id"),
            deleteAction = ListDeleteAction(endpointBase = "product/brand/delete"),
        ),
        AppListSpec(
            key = "categoryList",
            title = "Category",
            endpoint = "category/category-list",
            method = ListMethod.GET,
            params = mapOf("search" to ""),
            columns = listOf(
                AppListColumn("name", "Category"),
                AppListColumn("products", "Products", numeric = true),
                AppListColumn("description", "Description"),
            ),
            anyOf = listOf("category.view"),
            paginated = true,
            addAction = ListAddAction(label = "New Category", route = Routes.CATEGORY_ADD),
            // Web Category.tsx 191-192: the pencil and the bin, POST
            // category/delete/{id}; a refusal comes back as the message.
            editAction = ListEditAction(route = "products/category/edit/{id}", idKey = "id"),
            deleteAction = ListDeleteAction(endpointBase = "category/delete"),
        ),
        AppListSpec(
            key = "productList",
            title = "Product List",
            endpoint = "product/product-list",
            method = ListMethod.GET,
            params = mapOf("search" to ""),
            columns = listOf(
                AppListColumn("name", "Product", sortKey = "name", productCodeKey = "code"),
                AppListColumn("category", "Category", sortKey = "category"),
                AppListColumn("brand", "Brand"),
                AppListColumn("unit", "Unit", sortKey = "unit"),
                AppListColumn("purchase", "Purchase", numeric = true, sortKey = "purchase"),
                AppListColumn("sales", "Sales", numeric = true, sortKey = "sales"),
            ),
            anyOf = listOf("products.view"),
            paginated = true,
            // The order is the API's to apply (the list is paged there), so the
            // headers ask it to re-sort rather than sort the page in hand.
            sortParam = "sort",
            dirParam = "dir",
            addAction = ListAddAction(label = "New Product", route = Routes.PRODUCT_ADD),
            // The web row's pencil and bin: the full Edit Product form, and a
            // delete the server refuses once the product has moved on a voucher.
            editAction = ListEditAction(route = Routes.PRODUCT_EDIT, idKey = "product_id"),
            deleteAction = ListDeleteAction(
                endpointBase = "product/delete",
                idKey = "product_id",
                bodyKey = "product_id",
            ),
            // The product AND the one old opening invoice that brought it in.
            deepDeleteAction = ListDeepDeleteAction(
                action = ListDeleteAction(
                    endpointBase = "product/delete-with-purchase",
                    idKey = "product_id",
                    bodyKey = "product_id",
                ),
                gate = DeepDeleteGate.DELETE_WITH_OPENING_INVOICE,
                title = "Delete with opening invoice",
                confirmTitle = "Delete Product with Opening Invoice",
            ),
            historyAction = ListHistoryAction(
                endpointBase = "product/history",
                idKey = "product_id",
                subjectKey = "product",
                subtitleKey = "code",
            ),
            openingStock = true,
            searchable = true,
            selectorFilters = listOf(
                ListSelectorFilter("brand_id", "Brand", com.example.cashbookbd.report.ReportSelectorSource.BRAND, "All Brands"),
                ListSelectorFilter("category_id", "Category", com.example.cashbookbd.report.ReportSelectorSource.CATEGORY, "All Categories"),
                ListSelectorFilter("group_id", "Group", com.example.cashbookbd.report.ReportSelectorSource.PRODUCT_GROUP, "All Groups"),
            ),
        ),
        AppListSpec(
            key = "productGroupList",
            title = "Product Group List",
            endpoint = "product-group/product-group-list",
            method = ListMethod.GET,
            params = mapOf("search" to ""),
            columns = listOf(
                AppListColumn("name", "Product Group"),
                AppListColumn("description", "Description"),
                AppListColumn("products", "Products", numeric = true),
            ),
            anyOf = listOf("product_group.view"),
            paginated = true,
            addAction = ListAddAction(label = "New Product Group", route = Routes.PRODUCT_GROUP_ADD),
            editAction = ListEditAction(route = Routes.PRODUCT_GROUP_EDIT, idKey = "id", anyOf = listOf("product_group.update")),
            // The server refuses a group still holding products, with the reason.
            deleteAction = ListDeleteAction(endpointBase = "product-group/delete", anyOf = listOf("product_group.delete")),
        ),
        AppListSpec(
            key = "packSizeList",
            title = "Pack Size List",
            endpoint = "pack-size/pack-size-list",
            method = ListMethod.GET,
            params = mapOf("search" to ""),
            columns = listOf(
                AppListColumn("name", "Pack Size"),
                AppListColumn("description", "Description"),
                AppListColumn("products", "Products", numeric = true),
            ),
            anyOf = listOf("package.size.view"),
            paginated = true,
            addAction = ListAddAction(label = "New Pack Size", route = Routes.PACK_SIZE_ADD),
            editAction = ListEditAction(route = Routes.PACK_SIZE_EDIT, idKey = "id", anyOf = listOf("package.size.update")),
            // The server refuses a pack size still holding products, with the reason.
            deleteAction = ListDeleteAction(endpointBase = "pack-size/delete", anyOf = listOf("package.size.delete")),
        ),
        AppListSpec(
            key = "productUnit",
            title = "Product Unit",
            endpoint = "product/unit/list",
            method = ListMethod.GET,
            params = mapOf("search" to ""),
            // Unit aliases: `name` = full name, `short_name` = the short code.
            columns = listOf(
                AppListColumn("name", "Unit Name"),
                AppListColumn("short_name", "Short Name"),
                AppListColumn("description", "Description"),
            ),
            anyOf = listOf("product.unit"),
            paginated = true,
            addAction = ListAddAction(label = "New Unit", route = Routes.UNIT_ADD),
            // Web ProductUnits.tsx 114: the row pencil (no delete there).
            editAction = ListEditAction(route = "products/unit/edit/{id}", idKey = "id"),
        ),

        // ---- Products (stock alert reports; server-scoped to the user's own
        // branch — the endpoints take no branch param) ----
        AppListSpec(
            key = "lowStock",
            title = "Low Stock",
            endpoint = "product/low-stock",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("name", "Product", productCodeKey = "code"),
                AppListColumn("category", "Category"),
                AppListColumn("brand", "Brand"),
                AppListColumn("unit", "Unit"),
                AppListColumn("order_level", "Min Stock", numeric = true),
                AppListColumn("stock_in", "Stock In", numeric = true),
                AppListColumn("stock_out", "Stock Out", numeric = true),
                AppListColumn("current_stock", "Current", numeric = true),
            ),
            // Web sidebar gates each stock alert on its own permission.
            anyOf = listOf("low.stock"),
            paginated = true,
            searchable = true,
            selectorFilters = STOCK_ALERT_FILTERS,
        ),
        AppListSpec(
            key = "negativeStock",
            title = "Negative Stock",
            endpoint = "product/negative-stock",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("name", "Product", productCodeKey = "code"),
                AppListColumn("category", "Category"),
                AppListColumn("brand", "Brand"),
                AppListColumn("unit", "Unit"),
                AppListColumn("stock_in", "Stock In", numeric = true),
                AppListColumn("stock_out", "Stock Out", numeric = true),
                AppListColumn("current_stock", "Current", numeric = true),
            ),
            anyOf = listOf("negative.stock"),
            paginated = true,
            searchable = true,
            selectorFilters = STOCK_ALERT_FILTERS,
        ),
        AppListSpec(
            key = "slowMoving",
            title = "Slow Moving",
            endpoint = "product/slow-moving",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("name", "Product", productCodeKey = "code"),
                AppListColumn("category", "Category"),
                AppListColumn("brand", "Brand"),
                AppListColumn("unit", "Unit"),
                AppListColumn("current_stock", "Current", numeric = true),
                // dd/MM/yyyy and "3 Year 5 Month 29 Day", like the web
                // (react 0ff285a): 1,274 days idle converts in nobody's head.
                AppListColumn("last_movement_date", "Last Movement", format = CellFormat.DATE_DMY),
                AppListColumn("days_without_movement", "Days Idle", format = CellFormat.DAY_SPAN),
            ),
            anyOf = listOf("slow.moving"),
            paginated = true,
            searchable = true,
            // The idle window: 90 by default, and back to 90 when cleared or
            // nought (web StockAlertProducts.tsx 159 / 436-446).
            selectorFilters = STOCK_ALERT_FILTERS + ListSelectorFilter(
                "days", "Days", kind = ListFilterKind.NUMBER, defaultValue = "90", blankValue = "90",
            ),
        ),
        AppListSpec(
            key = "warehouseDifference",
            title = "Warehouse Difference",
            endpoint = "product/warehouse-difference",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("name", "Product", productCodeKey = "code"),
                AppListColumn("category", "Category"),
                AppListColumn("brand", "Brand"),
                AppListColumn("unit", "Unit"),
                // Each warehouse with its stock (web StockAlertProducts.tsx 114-133).
                AppListColumn(
                    "warehouses", "Warehouses", format = CellFormat.ITEM_LIST,
                    itemLabelKey = "warehouse_name", itemValueKey = "current_stock", fallbackKey = "warehouse_name",
                ),
                AppListColumn("min_stock", "Min", numeric = true),
                AppListColumn("max_stock", "Max", numeric = true),
                AppListColumn("stock_difference", "Difference", numeric = true),
            ),
            anyOf = listOf("warehouse.difference"),
            paginated = true,
            searchable = true,
            selectorFilters = STOCK_ALERT_FILTERS,
        ),

        // ---- Real Estate (master data; every delete is refused server-side
        // while dependants exist, and the message is shown verbatim) ----
        AppListSpec(
            key = "reAreas",
            title = "Location",
            endpoint = "real-estate/area/list",
            method = ListMethod.GET,
            // Plain root array — not paginated, no params.
            columns = listOf(
                AppListColumn("name", "Area Name"),
                AppListColumn("branch.name", "Branch"),
                AppListColumn("description", "Description"),
            ),
            anyOf = listOf("real.estate.view"),
            addAction = ListAddAction(label = "New Location", route = Routes.reCrudAdd("reAreas")),
            editAction = ListEditAction(route = Routes.reCrudEditBase("reAreas"), idKey = "id"),
            deleteAction = ListDeleteAction(endpointBase = "real-estate/area/delete"),
        ),
        AppListSpec(
            key = "reProjects",
            title = "Projects",
            endpoint = "real-estate/projects/list",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("name", "Project"),
                AppListColumn("area_sqft", "Area (Sft)", numeric = true),
                AppListColumn("area.name", "Location"),
                AppListColumn("area.branch.name", "Branch"),
            ),
            anyOf = listOf("real.estate.view"),
            paginated = true,
            addAction = ListAddAction(label = "New Project", route = Routes.reCrudAdd("reProjects")),
            editAction = ListEditAction(route = Routes.reCrudEditBase("reProjects"), idKey = "id"),
            deleteAction = ListDeleteAction(endpointBase = "real-estate/projects/delete"),
        ),
        AppListSpec(
            key = "reBuildings",
            title = "Buildings",
            endpoint = "real-estate/buildings/list",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("name", "Building"),
                AppListColumn("project.name", "Project"),
                AppListColumn("project.area.name", "Location"),
                AppListColumn("floors_count", "Floors", numeric = true),
            ),
            anyOf = listOf("real.estate.view"),
            paginated = true,
            addAction = ListAddAction(label = "New Building", route = Routes.reCrudAdd("reBuildings")),
            editAction = ListEditAction(route = Routes.reCrudEditBase("reBuildings"), idKey = "id"),
            deleteAction = ListDeleteAction(endpointBase = "real-estate/buildings/delete"),
        ),
        AppListSpec(
            key = "reFloors",
            title = "Floors",
            endpoint = "real-estate/flats/list",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("floor_no", "Floor"),
                AppListColumn("flat_name", "Flat Name"),
                AppListColumn("building.name", "Building"),
                AppListColumn("building.project.area.name", "Location"),
                AppListColumn("total_units", "Units", numeric = true),
                AppListColumn(
                    "status", "Status",
                    valueMap = mapOf("1" to "Active", "0" to "Inactive"),
                ),
            ),
            anyOf = listOf("real.estate.view"),
            paginated = true,
            addAction = ListAddAction(label = "New Floor", route = Routes.reCrudAdd("reFloors")),
            editAction = ListEditAction(route = Routes.reCrudEditBase("reFloors"), idKey = "id"),
            deleteAction = ListDeleteAction(endpointBase = "real-estate/flats/delete"),
        ),
        AppListSpec(
            key = "reUnits",
            title = "Units",
            endpoint = "real-estate/units/list",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("unit_no", "Unit No"),
                AppListColumn(
                    "unit_type", "Type",
                    valueMap = mapOf("unit" to "Unit", "parking" to "Parking"),
                ),
                AppListColumn("flat.flat_name", "Flat"),
                AppListColumn("flat.building.name", "Building"),
                AppListColumn("size_sqft", "Size (Sft)", numeric = true),
                AppListColumn("sale_price", "Rate", numeric = true),
                // Size x rate, worked out on the page as the web does (BuildingUnitsList.tsx 208-217).
                AppListColumn("size_sqft", "Total Price", numeric = true, format = CellFormat.PRODUCT, factorKey = "sale_price"),
                AppListColumn(
                    "status", "Status",
                    valueMap = mapOf(
                        "0" to "Inactive",
                        "1" to "Available",
                        "2" to "Under Dev",
                        "3" to "Completed",
                        "4" to "Sold",
                    ),
                ),
            ),
            anyOf = listOf("real.estate.view"),
            paginated = true,
            addAction = ListAddAction(label = "New Unit", route = Routes.reCrudAdd("reUnits")),
            editAction = ListEditAction(route = Routes.reCrudEditBase("reUnits"), idKey = "id"),
            // The server refuses sold/allocated units with a clear message.
            deleteAction = ListDeleteAction(endpointBase = "real-estate/units/delete"),
        ),
        AppListSpec(
            key = "reChargeTypes",
            title = "Charges",
            endpoint = "real-estate/units/unit-charge-types/list",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("name", "Charge Type"),
                AppListColumn(
                    "effect", "Effect",
                    valueMap = mapOf("+" to "(+) Add", "-" to "(-) Subtract"),
                ),
                AppListColumn("notes", "Notes"),
                AppListColumn(
                    "is_active", "Status",
                    valueMap = mapOf("true" to "Active", "false" to "Inactive"),
                ),
                AppListColumn("sort_order", "Sort", numeric = true),
            ),
            anyOf = listOf("real.estate.view"),
            paginated = true,
            // The search box, sent as q (web ChargeTypeList.tsx 63).
            searchable = true,
            searchParam = "q",
            addAction = ListAddAction(label = "New Charge Type", route = Routes.reCrudAdd("reChargeTypes")),
            editAction = ListEditAction(route = Routes.reCrudEditBase("reChargeTypes"), idKey = "id"),
            // The backend has no charge-type delete endpoint.
        ),
        AppListSpec(
            key = "reCheckRegister",
            title = "Check Register",
            endpoint = "real-estate/unit-sale/payments-list",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("payment_date", "Date"),
                AppListColumn("receipt_no", "Receipt"),
                AppListColumn("booking.payload.unit.label", "Unit"),
                AppListColumn("booking.payload.customer.label", "Customer"),
                AppListColumn("payment_mode", "Mode"),
                AppListColumn("reference_no", "Ref No"),
                AppListColumn("amount", "Amount", numeric = true),
                AppListColumn("status", "Status"),
                AppListColumn("cheque_collect_status", "Cheque"),
            ),
            anyOf = listOf("check.register.view"),
            paginated = true,
            // This endpoint reads camelCase `perPage` (and ignores per_page).
            perPageParam = "perPage",
            paymentView = true,
            // Web UnitSalePaymentList.tsx 116-128 / 394-465: payment mode,
            // cheque status, the q search and the two dates. A blank is left
            // out: the API validates each against its list of codes.
            searchable = true,
            searchParam = "q",
            selectorFilters = listOf(
                ListSelectorFilter(
                    "payment_mode", "Payment Mode", allLabel = "All Payment Modes", omitBlank = true,
                    options = listOf(
                        "CASH" to "Cash", "BKASH" to "bKash", "NAGAD" to "Nagad", "ROCKET" to "Rocket",
                        "UPAY" to "Upay", "BANK_TRANSFER" to "Bank Transfer", "CHEQUE" to "Cheque",
                        "POS_CARD" to "POS Card", "MOBILE_BANKING" to "Mobile Banking", "OTHERS" to "Others",
                    ).map { (id, label) -> com.example.cashbookbd.ui.reports.model.SelectorOption(id, label) },
                ),
                ListSelectorFilter(
                    "cheque_collect_status", "Cheque Status", allLabel = "All Cheque Statuses", omitBlank = true,
                    options = listOf(
                        "PENDING" to "Pending", "COLLECTED" to "Collected",
                        "BOUNCED" to "Bounced", "CANCELLED" to "Cancelled",
                    ).map { (id, label) -> com.example.cashbookbd.ui.reports.model.SelectorOption(id, label) },
                ),
                ListSelectorFilter("date_from", "Date From", kind = ListFilterKind.DATE),
                ListSelectorFilter("date_to", "Date To", kind = ListFilterKind.DATE),
            ),
            addAction = ListAddAction(label = "Add Payment", route = Routes.UNIT_PAYMENT_ADD),
            editAction = ListEditAction(route = Routes.UNIT_PAYMENT_EDIT, idKey = "id"),
        ),

        // ---- Requisition ----
        AppListSpec(
            key = "requisitions",
            title = "Requisitions",
            endpoint = "requisition/list",
            method = ListMethod.POST,
            params = mapOf("search" to ""),
            columns = listOf(
                AppListColumn("req_no", "Req No"),
                AppListColumn("vr_date", "Req Date"),
                AppListColumn("requisition_start_date", "Start"),
                AppListColumn("requisition_end_date", "End"),
                AppListColumn("project", "Project"),
                AppListColumn("notes", "Note"),
                AppListColumn("req_total", "Req Amount", numeric = true),
                AppListColumn("approved_total", "Approved", numeric = true),
            ),
            anyOf = listOf("requisition.view"),
            paginated = true,
        ),

        // ---- Subscription ----
        AppListSpec(
            key = "subscriptionBilling",
            title = "Billing History",
            endpoint = "subscription/payments",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("paid_at", "Date"),
                AppListColumn("plan_name", "Plan"),
                AppListColumn("payment_method", "Method"),
                AppListColumn("amount", "Amount", numeric = true),
                AppListColumn("billing_months", "Months", numeric = true),
                AppListColumn("transaction_id", "Transaction ID"),
                AppListColumn("payment_status", "Status"),
            ),
        ),
        AppListSpec(
            key = "subscriptionAdminPlans",
            title = "Subscription Plans",
            endpoint = "admin/subscription/plans",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("name", "Plan"),
                AppListColumn("billing_interval", "Billing"),
                AppListColumn("price", "Price", numeric = true),
                AppListColumn("trial_days", "Trial", numeric = true),
                AppListColumn("max_users", "Max Users", numeric = true),
                AppListColumn("status_label", "Status"),
            ),
            anyOf = listOf("subscription.plans"),
            addAction = ListAddAction(label = "New Plan", route = Routes.PLAN_ADD),
            editAction = ListEditAction(route = Routes.PLAN_EDIT, idKey = "id"),
        ),

        // ---- HRM ----
        AppListSpec(
            key = "hrmEmployees",
            title = "Employees",
            endpoint = "hrms/employees",
            method = ListMethod.GET,
            // No Sl/Sal. Sl columns — the table's own # column already numbers
            // rows, and the duplicates crowded the phone screen.
            columns = listOf(
                AppListColumn("name", "Employee Name"),
                AppListColumn("designation_name", "Designation"),
                // Web Employees.tsx 339-352.
                AppListColumn("department_name", "Department"),
                AppListColumn("grade_name", "Grade"),
                AppListColumn("mobile", "Mobile"),
                AppListColumn("branch_name", "Project"),
            ),
            anyOf = listOf("employee.view"),
            paginated = true,
            // Web 2026-12-31: name, Bangla name, Sal. Sl No, mobile or card no.
            searchable = true,
            // The name opens the employee's profile, as on the web (2026-12-30).
            cellLink = ListCellLink(columnKey = "name", routePrefix = com.example.cashbookbd.ui.hrm.plus.HrmPlusRoutes.PROFILE_PREFIX, idKey = "id", labelKey = "name"),
            statusToggle = ListStatusToggle(endpoint = "hrms/employee/status"),
            // Web Employees.tsx 495-545 / employeeSlice.tsx 184-193: project
            // (opening on the user's own, "All" only on a head office),
            // department, designation level and designation. The web's level
            // box is a multi-pick; here one level, sent as level_ids[].
            selectorFilters = listOf(
                ListSelectorFilter(
                    "branch_id", "Project", allLabel = "All Projects",
                    remote = ListRemoteOptions(endpoint = "branch/ddl/protected-branch"),
                    defaultToBranch = true, allOnlyForHeadOffice = true,
                ),
                ListSelectorFilter("department_id", "Department", allLabel = "All Department", remote = employeeSettings("departments")),
                ListSelectorFilter("level_ids[]", "Designation Level", allLabel = "All levels", remote = employeeSettings("designationLevels"), omitBlank = true),
                ListSelectorFilter("designation_id", "Designation", allLabel = "All Designations", remote = employeeSettings("designation")),
                // Web 6ab9f273 / b3428d86: a turned-off employee leaves the main
                // list for its own tab; "Information incomplete" keeps those an
                // import saved without a father's name, mobile or date of birth.
                ListSelectorFilter(
                    "status", "Status", allLabel = null, defaultValue = "1",
                    options = listOf(
                        com.example.cashbookbd.ui.reports.model.SelectorOption("1", "Active"),
                        com.example.cashbookbd.ui.reports.model.SelectorOption("0", "Turned off"),
                    ),
                ),
                ListSelectorFilter("incomplete", "Information incomplete", kind = ListFilterKind.CHECK, omitBlank = true),
            ),
            // The web's inline Sal. Sl No box (Employees.tsx 263-293, saved on
            // blur to update/ui/{id}) and the Set Department bar (205-230,
            // assign-department) — here one row at a time, in a dialog.
            confirmActions = listOf(
                ListConfirmAction(
                    label = "Sal. Sl No",
                    icon = androidx.compose.material.icons.Icons.Rounded.FormatListNumbered,
                    endpoint = "hrms/employee/update/ui/{id}",
                    body = { row -> if (row.text("id").isNotBlank()) emptyMap() else null },
                    confirmTitle = "Sal. Sl No",
                    confirmMessage = { row -> row.text("name") },
                    confirmText = "Save",
                    input = ListActionInput(key = "employee_serial", label = "Sal. Sl No", initialKey = "employee_serial", numeric = true),
                    successMessage = "Updated",
                ),
                // Web fb59c685: fill a missing detail in place, one per dialog;
                // the button shows only while the API's missing_info names it.
                missingInfoAction("father_name", "Father's name"),
                missingInfoAction("father_name_local", "Father's name (Bangla)"),
                missingInfoAction("mobile", "Mobile", numeric = true),
                missingInfoAction("date_of_birth", "Date of birth (yyyy-mm-dd)"),
                ListConfirmAction(
                    label = "Set Department",
                    icon = androidx.compose.material.icons.Icons.Rounded.Apartment,
                    endpoint = "hrms/employee/assign-department",
                    body = { row -> row.number("id")?.toLong()?.let { mapOf("employee_ids" to listOf(it)) } },
                    confirmTitle = "Set Department",
                    confirmMessage = { row -> row.text("name") },
                    confirmText = "Set Department",
                    input = ListActionInput(
                        key = "department_id", label = "Department", initialKey = "department_id",
                        options = employeeSettings("departments"),
                        noneOption = com.example.cashbookbd.ui.reports.model.SelectorOption("0", "No Department"),
                    ),
                    successMessage = "Updated",
                ),
            ),
            addAction = ListAddAction(label = "Add Employee", route = Routes.EMPLOYEE_ADD),
            // The employee edit/update endpoints resolve the RAW id (unlike
            // branches, whose edit route takes the hashed key).
            editAction = ListEditAction(route = Routes.EMPLOYEE_EDIT, idKey = "id"),
        ),
        // ---- Labour Items (react b1cfc84 / api fa976d28, 2026-08-16) ----
        // The category and item lists a labour bill is built from — their own
        // drawer section, like the web's own menu: master data, not a corner
        // of Invoice. Lists ride this engine; the forms ride the HRM CRUD
        // engine (HrmCrudForms keys labourCategories/labourItems).
        // Server contract: foundData paginator (page/per_page), status via
        // POST status/{id} {status}, delete via POST delete/{id} (refusals =
        // success:false at HTTP 422 with the reason — items under a category,
        // bills under an item). Permissions per action, exactly the web's:
        // .view sees the list, .edit adds/edits/switches, .delete deletes.
        // ---- Import (web 62b0b2a3) ----
        // Every import file of the branch. The file itself (items, costs,
        // shipments, papers, payments, posting) is edited on the web; here the
        // File No opens its Landed Cost Sheet. foundData plain array, no paging.
        AppListSpec(
            key = com.example.cashbookbd.importmgmt.ImportMenu.FILES_KEY,
            title = "Import Files",
            endpoint = "import/file/list",
            method = ListMethod.GET,
            anyOf = listOf(com.example.cashbookbd.importmgmt.ImportMenu.PERM_VIEW),
            searchable = true,
            filterKey = "status",
            filterLabel = "Status",
            filterOptions = listOf(com.example.cashbookbd.ui.reports.model.SelectorOption("", "All statuses")) +
                com.example.cashbookbd.importmgmt.ImportMenu.STATUS_LABELS.map { (code, label) ->
                    com.example.cashbookbd.ui.reports.model.SelectorOption(code, label)
                },
            columns = listOf(
                AppListColumn("file_no", "File No"),
                AppListColumn("pi_date", "Date", format = CellFormat.DATE_DMY),
                AppListColumn("supplier_name", "Supplier"),
                AppListColumn("pi_no", "PI No"),
                AppListColumn("lc_no", "LC No"),
                AppListColumn("lc_expiry_date", "LC Expiry", format = CellFormat.DATE_DMY),
                AppListColumn("status", "Status", valueMap = com.example.cashbookbd.importmgmt.ImportMenu.STATUS_LABELS),
                AppListColumn("item_count", "Items", numeric = true),
                AppListColumn("total_foreign", "Total (Foreign)", numeric = true),
                AppListColumn("total_bdt", "Total (BDT)", numeric = true),
                AppListColumn("cost_bdt", "Cost (BDT)", numeric = true),
                AppListColumn("landed_bdt", "Landed (BDT)", numeric = true),
            ),
            cellLink = ListCellLink(
                columnKey = "file_no",
                routePrefix = com.example.cashbookbd.importmgmt.ImportMenu.ROUTE_LANDED_COST,
                idKey = "id",
                labelKey = "file_no",
                // The LC No opens the file's stages, as it does on LC Status.
                alsoColumns = mapOf("lc_no" to com.example.cashbookbd.importmgmt.ImportMenu.ROUTE_FILE_STAGES),
            ),
        ),
        // The company's HS code master. Save is one upsert endpoint taking
        // {rows:[…]} (HrmCrudForms importHsCodes); delete POST destroy/{id}.
        AppListSpec(
            key = com.example.cashbookbd.importmgmt.ImportMenu.HS_CODES_KEY,
            title = "HS Codes",
            endpoint = "import/hs-code/list",
            method = ListMethod.GET,
            anyOf = listOf(com.example.cashbookbd.importmgmt.ImportMenu.PERM_VIEW),
            searchable = true,
            columns = listOf(
                AppListColumn("code", "HS Code"),
                AppListColumn("description", "Description"),
                AppListColumn("cd", "CD %", numeric = true),
                AppListColumn("rd", "RD %", numeric = true),
                AppListColumn("sd", "SD %", numeric = true),
                AppListColumn("vat", "VAT %", numeric = true),
                AppListColumn("ait", "AIT %", numeric = true),
                AppListColumn("at", "AT %", numeric = true),
                AppListColumn("effective_from", "Effective From", format = CellFormat.DATE_DMY),
            ),
            addAction = ListAddAction(
                label = "Add Code",
                route = Routes.hrmCrudAdd(com.example.cashbookbd.importmgmt.ImportMenu.HS_CODES_KEY),
                anyOf = listOf(com.example.cashbookbd.importmgmt.ImportMenu.PERM_SETUP),
            ),
            editAction = ListEditAction(
                route = Routes.hrmCrudEditBase(com.example.cashbookbd.importmgmt.ImportMenu.HS_CODES_KEY),
                idKey = "id",
                anyOf = listOf(com.example.cashbookbd.importmgmt.ImportMenu.PERM_SETUP),
            ),
            deleteAction = ListDeleteAction(
                endpointBase = "import/hs-code/destroy",
                anyOf = listOf(com.example.cashbookbd.importmgmt.ImportMenu.PERM_SETUP),
            ),
        ),
        AppListSpec(
            key = "labourCategories",
            title = "Labour Categories",
            endpoint = "labour-setup/categories",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("name", "Category Name"),
                AppListColumn("description", "Description"),
            ),
            anyOf = listOf("labour.category.view"),
            paginated = true,
            perPage = 10,
            statusToggle = ListStatusToggle(
                endpoint = "labour-setup/categories/status",
                idInPath = true,
                anyOf = listOf("labour.category.edit"),
            ),
            addAction = ListAddAction(
                label = "New Category",
                route = Routes.hrmCrudAdd("labourCategories"),
                anyOf = listOf("labour.category.edit"),
            ),
            editAction = ListEditAction(
                route = Routes.hrmCrudEditBase("labourCategories"),
                idKey = "id",
                anyOf = listOf("labour.category.edit"),
            ),
            deleteAction = ListDeleteAction(
                endpointBase = "labour-setup/categories/delete",
                anyOf = listOf("labour.category.delete"),
            ),
        ),
        AppListSpec(
            key = "labourItems",
            title = "Labour Items",
            endpoint = "labour-setup/items",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("category_name", "Category"),
                AppListColumn("name", "Item Name"),
                AppListColumn("description", "Description"),
                AppListColumn("unit_name", "Unit"),
                AppListColumn("purchase_price", "Rate", numeric = true),
            ),
            anyOf = listOf("labour.item.view"),
            paginated = true,
            perPage = 10,
            statusToggle = ListStatusToggle(
                endpoint = "labour-setup/items/status",
                idInPath = true,
                anyOf = listOf("labour.item.edit"),
            ),
            addAction = ListAddAction(
                label = "New Item",
                route = Routes.hrmCrudAdd("labourItems"),
                anyOf = listOf("labour.item.edit"),
            ),
            editAction = ListEditAction(
                route = Routes.hrmCrudEditBase("labourItems"),
                idKey = "id",
                anyOf = listOf("labour.item.edit"),
            ),
            deleteAction = ListDeleteAction(
                endpointBase = "labour-setup/items/delete",
                anyOf = listOf("labour.item.delete"),
            ),
        ),

        AppListSpec(
            key = "hrmDesignationLevels",
            title = "Designation Levels",
            endpoint = "hrms/designation-levels/list",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("serial_no", "Sl"),
                AppListColumn("name", "Level Name"),
                AppListColumn("description", "Description"),
            ),
            // The web's route and tab gate (App.tsx 1979, tabGroups.ts 62).
            anyOf = listOf("hrm.designation.level.view"),
            paginated = true,
            addAction = ListAddAction(label = "Add Level", route = Routes.hrmCrudAdd("hrmDesignationLevels")),
            editAction = ListEditAction(route = Routes.hrmCrudEditBase("hrmDesignationLevels"), idKey = "id"),
        ),
        AppListSpec(
            key = "hrmDesignations",
            title = "Designations",
            endpoint = "hrms/designations/list",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("serial_no", "Sl"),
                AppListColumn("name", "Designation"),
                AppListColumn("level_name", "Level"),
                AppListColumn("post_sequence", "Sequence"),
                AppListColumn("description", "Description"),
            ),
            // The web's route and tab gate (App.tsx 1976, tabGroups.ts 61).
            anyOf = listOf("hrm.designation.view"),
            paginated = true,
            addAction = ListAddAction(label = "Add Designation", route = Routes.hrmCrudAdd("hrmDesignations")),
            editAction = ListEditAction(route = Routes.hrmCrudEditBase("hrmDesignations"), idKey = "id"),
        ),
        // Departments / Grades (web Departments.tsx / Grades.tsx): company-wide,
        // search + paginator (foundData; empty = notFound success:false), delete
        // POST delete/{id} — refused with a message while employees sit in it.
        // The web gates the page, New, Edit and Delete on .view alone.
        AppListSpec(
            key = "hrmDepartments",
            title = "Departments",
            endpoint = "hrms/departments/list",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("serial_no", "Sl"),
                AppListColumn("name", "Department Name"),
                AppListColumn("description", "Description"),
                AppListColumn("head_name", "Department Head"),
                AppListColumn("employee_count", "Employees"),
                // An icon, as on the web (StatusIcon): ✓ active, ⊖ inactive.
                AppListColumn("status", "Status", valueMap = STATUS_ICON),
            ),
            anyOf = listOf("hrm.department.view"),
            paginated = true,
            perPage = 10,
            // Totals over every matched row, not the page (web 64375b5e: total row).
            summaryTiles = listOf(ListSummaryTile("Departments", listOf("total")), ListSummaryTile("Employees", listOf("total_employees"))),
            searchable = true,
            addAction = ListAddAction(label = "New Department", route = Routes.hrmCrudAdd("hrmDepartments")),
            editAction = ListEditAction(route = Routes.hrmCrudEditBase("hrmDepartments"), idKey = "id"),
            deleteAction = ListDeleteAction(endpointBase = "hrms/departments/delete"),
        ),
        AppListSpec(
            key = "hrmGrades",
            title = "Grades",
            endpoint = "hrms/grades/list",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("serial_no", "Sl"),
                AppListColumn("name", "Grade Name"),
                AppListColumn("description", "Description"),
                AppListColumn("structure_name", "Salary Structure"),
                AppListColumn("employee_count", "Employees"),
                // An icon, as on the web (StatusIcon): ✓ active, ⊖ inactive.
                AppListColumn("status", "Status", valueMap = STATUS_ICON),
            ),
            anyOf = listOf("hrm.grade.view"),
            paginated = true,
            perPage = 10,
            // Totals over every matched row, not the page (web 64375b5e: total row).
            summaryTiles = listOf(ListSummaryTile("Grades", listOf("total")), ListSummaryTile("Employees", listOf("total_employees"))),
            searchable = true,
            addAction = ListAddAction(label = "New Grade", route = Routes.hrmCrudAdd("hrmGrades")),
            editAction = ListEditAction(route = Routes.hrmCrudEditBase("hrmGrades"), idKey = "id"),
            deleteAction = ListDeleteAction(endpointBase = "hrms/grades/delete"),
        ),

        // ---- HRM: Salary Setup (web SalaryComponents / SalaryStructures) ----
        // Company-wide, search + paginator at data.data.data; empty = notFound
        // success:false. Nothing is deleted — the switch disables (POST
        // status/{id} {status}). The server itself denies without the
        // .manage permission, so list, form and switch share it.
        AppListSpec(
            key = "hrmSalaryComponents",
            title = "Salary Components",
            endpoint = "hrms/salary/components",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("serial_no", "Sl"),
                AppListColumn("name", "Pay Head", sublineKey = "short_name"),
                AppListColumn("code", "Code"),
                AppListColumn(
                    "component_type", "Type",
                    valueMap = mapOf("earning" to "Earning", "deduction" to "Deduction", "employer_contribution" to "Employer"),
                ),
                AppListColumn(
                    "calculation_type", "Calculation",
                    valueMap = mapOf(
                        "fixed" to "Fixed", "percent" to "Percent", "per_day" to "Per day",
                        "formula" to "Formula", "system" to "System",
                    ),
                ),
                AppListColumn("prorate", "Prorate", valueMap = mapOf("1" to "Yes", "0" to "-")),
                AppListColumn("sort_order", "Order", numeric = true),
                // An icon, as on the web (StatusIcon): ✓ active, ⊖ inactive.
                AppListColumn("status", "Status", valueMap = STATUS_ICON),
            ),
            anyOf = listOf("salary.component.manage"),
            paginated = true,
            perPage = 10,
            searchable = true,
            statusToggle = ListStatusToggle(endpoint = "hrms/salary/components/status", idInPath = true),
            addAction = ListAddAction(label = "New Pay Head", route = Routes.hrmCrudAdd("hrmSalaryComponents")),
            editAction = ListEditAction(route = Routes.hrmCrudEditBase("hrmSalaryComponents"), idKey = "id"),
        ),
        AppListSpec(
            key = "hrmSalaryStructures",
            title = "Salary Structures",
            endpoint = "hrms/salary/structures",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("serial_no", "Sl"),
                AppListColumn("name", "Structure", sublineKey = "code"),
                AppListColumn("is_default", "Default", valueMap = mapOf("1" to "Default", "0" to "-")),
                AppListColumn("description", "Description"),
                AppListColumn("component_count", "Pay Heads", numeric = true),
                AppListColumn("status", "Status", valueMap = mapOf("1" to "Active", "0" to "Inactive")),
            ),
            anyOf = listOf("salary.structure.manage"),
            paginated = true,
            perPage = 10,
            searchable = true,
            statusToggle = ListStatusToggle(endpoint = "hrms/salary/structures/status", idInPath = true),
            addAction = ListAddAction(
                label = "New Structure",
                route = com.example.cashbookbd.ui.hrm.SalaryStructureForm.ADD_ROUTE,
            ),
            editAction = ListEditAction(route = com.example.cashbookbd.ui.hrm.SalaryStructureForm.EDIT_BASE, idKey = "id"),
        ),
        // ---- HRM: Attendance Devices (web AttendanceDevices register) ----
        // Plain array at data.data (no paginator); the device is never
        // deleted, only switched off. Mapping/commands/punches/analytics and
        // the device settings panel stay web-only.
        AppListSpec(
            key = "hrmAttendanceDevices",
            title = "Attendance Devices",
            endpoint = "hrms/attendance/devices",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("device_name", "Device", sublineKey = "device_code"),
                AppListColumn("serial_no", "Serial No."),
                AppListColumn(
                    "device_type", "Type",
                    valueMap = mapOf(
                        "biometric" to "Biometric / Face", "mobile" to "Mobile", "web" to "Web",
                        "gps" to "GPS", "other" to "Other",
                    ),
                ),
                AppListColumn("branch_name", "Branch"),
                AppListColumn("mapped_employees", "Employees", numeric = true),
                AppListColumn("punch_total", "Punches", numeric = true),
                AppListColumn("last_seen_at", "Last Contact"),
                AppListColumn("minutes_since_seen", "Offline For", format = CellFormat.MINUTE_SPAN),
                AppListColumn("status", "Status", valueMap = mapOf("1" to "On", "0" to "Off")),
            ),
            anyOf = listOf("hrm.attendance.device.manage"),
            statusToggle = ListStatusToggle(endpoint = "hrms/attendance/devices/status", idInPath = true),
            addAction = ListAddAction(label = "Register a Device", route = Routes.hrmCrudAdd("hrmAttendanceDevices")),
            editAction = ListEditAction(route = Routes.hrmCrudEditBase("hrmAttendanceDevices"), idKey = "id"),
        ),
        // ---- HRM: Attendance Setup (read-only views of the web's setup tabs) ----
        // All six on the Attendance Setup page's one gate (App.tsx 2038,
        // tabGroups.ts 31).
        AppListSpec(
            key = "hrmShifts",
            title = "Shifts",
            endpoint = "hrms/attendance/shifts",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("name", "Shift"),
                AppListColumn("code", "Code"),
                AppListColumn("start_time", "Start"),
                AppListColumn("end_time", "End"),
                AppListColumn("grace_minutes", "Grace Min"),
            ),
            anyOf = listOf("hrm.attendance.setup.view"),
            paginated = true,
            addAction = ListAddAction(label = "Add Shift", route = Routes.hrmCrudAdd("hrmShifts")),
            editAction = ListEditAction(route = Routes.hrmCrudEditBase("hrmShifts"), idKey = "id"),
            confirmActions = listOf(setupDelete("shifts", "name")),
        ),
        AppListSpec(
            key = "hrmPolicies",
            title = "Attendance Policies",
            endpoint = "hrms/attendance/policies",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("name", "Policy"),
                AppListColumn("employment_type", "Type"),
                AppListColumn("shift_name", "Shift"),
                AppListColumn("standard_work_minutes", "Work Min"),
                AppListColumn("overtime_enabled", "OT"),
            ),
            anyOf = listOf("hrm.attendance.setup.view"),
            paginated = true,
            addAction = ListAddAction(label = "Add Policy", route = Routes.hrmCrudAdd("hrmPolicies")),
            editAction = ListEditAction(route = Routes.hrmCrudEditBase("hrmPolicies"), idKey = "id"),
            confirmActions = listOf(setupDelete("policies", "name")),
        ),
        AppListSpec(
            key = "hrmRosters",
            title = "Shift Rosters",
            endpoint = "hrms/attendance/shift-rosters",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("duty_date", "Date"),
                AppListColumn("employee_name", "Employee"),
                AppListColumn("shift_name", "Shift"),
                AppListColumn("branch_name", "Branch"),
                AppListColumn("status", "Status"),
            ),
            anyOf = listOf("hrm.attendance.setup.view"),
            paginated = true,
            addAction = ListAddAction(label = "Add Roster", route = Routes.hrmCrudAdd("hrmRosters")),
            editAction = ListEditAction(route = Routes.hrmCrudEditBase("hrmRosters"), idKey = "id"),
            confirmActions = listOf(setupDelete("shift-rosters", "employee_name")),
        ),
        AppListSpec(
            key = "hrmWeeklyHolidays",
            title = "Weekly Holidays",
            endpoint = "hrms/attendance/weekly-holidays",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("day_of_week", "Day"),
                AppListColumn("is_enabled", "Enabled"),
                AppListColumn("effective_from", "From"),
                AppListColumn("effective_to", "To"),
                AppListColumn("remarks", "Remarks"),
            ),
            anyOf = listOf("hrm.attendance.setup.view"),
            paginated = true,
            addAction = ListAddAction(label = "Add Weekly Holiday", route = Routes.hrmCrudAdd("hrmWeeklyHolidays")),
            editAction = ListEditAction(route = Routes.hrmCrudEditBase("hrmWeeklyHolidays"), idKey = "id"),
            confirmActions = listOf(setupDelete("weekly-holidays", "day_of_week")),
        ),
        AppListSpec(
            key = "hrmHolidaysList",
            title = "Holidays",
            endpoint = "hrms/attendance/holidays",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("holiday_date", "Date"),
                AppListColumn("holiday_name", "Holiday"),
                AppListColumn("holiday_type", "Type"),
                AppListColumn("is_paid", "Paid"),
                AppListColumn("remarks", "Remarks"),
            ),
            anyOf = listOf("hrm.attendance.setup.view"),
            paginated = true,
            addAction = ListAddAction(label = "Add Holiday", route = Routes.hrmCrudAdd("hrmHolidaysList")),
            editAction = ListEditAction(route = Routes.hrmCrudEditBase("hrmHolidaysList"), idKey = "id"),
            confirmActions = listOf(setupDelete("holidays", "holiday_name")),
        ),
        AppListSpec(
            key = "hrmLeaveTypes",
            title = "Leave Types",
            endpoint = "hrms/attendance/leave-types",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("name", "Leave Type"),
                AppListColumn("code", "Code"),
                AppListColumn("yearly_quota", "Quota", numeric = true),
                AppListColumn("is_paid", "Paid"),
            ),
            anyOf = listOf("hrm.attendance.setup.view"),
            paginated = true,
            addAction = ListAddAction(label = "Add Leave Type", route = Routes.hrmCrudAdd("hrmLeaveTypes")),
            editAction = ListEditAction(route = Routes.hrmCrudEditBase("hrmLeaveTypes"), idKey = "id"),
            confirmActions = listOf(setupDelete("leave-types", "name")),
        ),

        // ---- Hotel setup (the master data the booking screens hang off:
        // buildings hold floors, a floor holds rooms, a room is of a type, and
        // a charge type says what may go on a bill). Every delete is refused
        // server-side while something depends on the row, and the refusal is
        // shown verbatim. ----
        AppListSpec(
            key = "hotelBuildings",
            title = "Buildings",
            endpoint = "hotel-setup/buildings",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("name", "Building", sublineKey = "address"),
                AppListColumn("code", "Code"),
                AppListColumn("floors_count", "Floors", numeric = true),
                AppListColumn("rooms_count", "Rooms", numeric = true),
            ),
            anyOf = listOf("hotel.building.view"),
            paginated = true,
            addAction = ListAddAction(
                label = "Add Building",
                route = Routes.hrmCrudAdd("hotelBuildings"),
                anyOf = listOf("hotel.building.view"),
            ),
            editAction = ListEditAction(
                route = Routes.hrmCrudEditBase("hotelBuildings"), idKey = "id",
                anyOf = listOf("hotel.building.view"),
            ),
            deleteAction = ListDeleteAction(
                endpointBase = "hotel-setup/buildings/delete",
                anyOf = listOf("hotel.building.view"),
            ),
        ),
        AppListSpec(
            key = "hotelFloors",
            title = "Floors",
            endpoint = "hotel-setup/floors",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("name", "Floor", sublineKey = "building.name"),
                AppListColumn("floor_no", "No", numeric = true),
                AppListColumn("rooms_count", "Rooms", numeric = true),
            ),
            anyOf = listOf("hotel.floor.view"),
            paginated = true,
            addAction = ListAddAction(
                label = "Add Floor",
                route = Routes.hrmCrudAdd("hotelFloors"),
                anyOf = listOf("hotel.floor.view"),
            ),
            editAction = ListEditAction(
                route = Routes.hrmCrudEditBase("hotelFloors"), idKey = "id",
                anyOf = listOf("hotel.floor.view"),
            ),
            deleteAction = ListDeleteAction(
                endpointBase = "hotel-setup/floors/delete",
                anyOf = listOf("hotel.floor.view"),
            ),
        ),
        AppListSpec(
            key = "hotelRoomTypes",
            title = "Room Types",
            endpoint = "hotel-setup/room-types",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("name", "Room Type", sublineKey = "code"),
                AppListColumn(
                    "default_sale_mode", "Sold As",
                    valueMap = mapOf(
                        "whole" to "Whole room",
                        "seat" to "By the seat",
                        "both" to "Either",
                    ),
                ),
                AppListColumn("capacity", "Capacity", numeric = true),
                AppListColumn("default_whole_rent", "Room Rent", numeric = true),
                AppListColumn("default_seat_rent", "Seat Rent", numeric = true),
            ),
            anyOf = listOf("hotel.room.type.view"),
            paginated = true,
            addAction = ListAddAction(
                label = "Add Room Type",
                route = Routes.hrmCrudAdd("hotelRoomTypes"),
                anyOf = listOf("hotel.room.type.view"),
            ),
            editAction = ListEditAction(
                route = Routes.hrmCrudEditBase("hotelRoomTypes"), idKey = "id",
                anyOf = listOf("hotel.room.type.view"),
            ),
            deleteAction = ListDeleteAction(
                endpointBase = "hotel-setup/room-types/delete",
                anyOf = listOf("hotel.room.type.view"),
            ),
        ),
        AppListSpec(
            key = "hotelFacilities",
            title = "Facilities",
            endpoint = "hotel-setup/facilities",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("name", "Facility", sublineKey = "code"),
                // Which kind of thing it may be offered on. "Either" is the
                // common answer — air conditioning, Wi-Fi, a lift.
                AppListColumn(
                    "applies_to", "Offered On",
                    valueMap = mapOf(
                        "both" to "Either",
                        "room" to "Rooms only",
                        "hall" to "Halls only",
                    ),
                ),
                // How many rooms have it — what makes deleting one a decision.
                AppListColumn("rooms_count", "Rooms", numeric = true),
                AppListColumn("sort_order", "Order", numeric = true),
                AppListColumn(
                    "status", "Status",
                    valueMap = mapOf("1" to "Active", "0" to "Inactive"),
                ),
            ),
            // The company's list, not the property's — shared by every hotel
            // the company runs, so it sits under the rooms' own permission.
            anyOf = listOf("hotel.resource.view"),
            paginated = true,
            addAction = ListAddAction(
                label = "Add Facility",
                route = Routes.hrmCrudAdd("hotelFacilities"),
                anyOf = listOf("hotel.resource.view"),
            ),
            editAction = ListEditAction(
                route = Routes.hrmCrudEditBase("hotelFacilities"), idKey = "id",
                anyOf = listOf("hotel.resource.view"),
            ),
            deleteAction = ListDeleteAction(
                endpointBase = "hotel-setup/facilities/delete",
                anyOf = listOf("hotel.resource.view"),
            ),
        ),
        AppListSpec(
            key = "hotelSlots",
            title = "Shift",
            endpoint = "hotel-setup/slots",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("name", "Shift", sublineKey = "code"),
                // The hours, start over end. A sitting that runs past
                // midnight says so in the next column rather than by an end
                // time that reads as earlier than its start.
                AppListColumn("start_time", "Hours", sublineKey = "end_time"),
                AppListColumn(
                    "ends_next_day", "Next Day",
                    valueMap = mapOf("1" to "Yes", "0" to "No", "true" to "Yes", "false" to "No"),
                ),
                AppListColumn("sort_order", "Order", numeric = true),
                AppListColumn(
                    "status", "Status",
                    valueMap = mapOf("1" to "Active", "0" to "Inactive"),
                ),
            ),
            // Shares the rooms' permission: whoever may create the hall
            // decides how it is sold.
            anyOf = listOf("hotel.resource.view"),
            paginated = true,
            addAction = ListAddAction(
                label = "Add Shift",
                route = Routes.hrmCrudAdd("hotelSlots"),
                anyOf = listOf("hotel.resource.view"),
            ),
            editAction = ListEditAction(
                route = Routes.hrmCrudEditBase("hotelSlots"), idKey = "id",
                anyOf = listOf("hotel.resource.view"),
            ),
            // Refused server-side once the sitting has been sold; the
            // sentence says to set it inactive instead.
            deleteAction = ListDeleteAction(
                endpointBase = "hotel-setup/slots/delete",
                anyOf = listOf("hotel.resource.view"),
            ),
        ),
        AppListSpec(
            key = "hotelChargeTypes",
            title = "Charge Types",
            endpoint = "hotel-setup/charge-types",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("name", "Charge", sublineKey = "code"),
                // Web ChargeTypesTab.tsx 140-171: the income head (blank = the
                // working default, named), then the rate and the VAT.
                AppListColumn("head_name", "Earns into", emptyText = "Hotel Other Income"),
                AppListColumn("default_rate", "Default Rate", numeric = true),
                AppListColumn("vat_rate", "VAT", numeric = true, format = CellFormat.PERCENT),
                AppListColumn(
                    "by_hand", "Added By Hand",
                    valueMap = mapOf("1" to "Yes", "0" to "No", "true" to "Yes", "false" to "No"),
                ),
            ),
            anyOf = listOf("hotel.charge.type.view"),
            // Not paginated: this endpoint answers the whole list under `rows`,
            // beside the income heads and the note the web shows.
            paginated = false,
            addAction = ListAddAction(
                label = "Add Charge Type",
                route = Routes.hrmCrudAdd("hotelChargeTypes"),
                anyOf = listOf("hotel.charge.type.view"),
            ),
            editAction = ListEditAction(
                route = Routes.hrmCrudEditBase("hotelChargeTypes"), idKey = "id",
                anyOf = listOf("hotel.charge.type.view"),
            ),
            // Reset (web ChargeTypesTab.tsx 112-124 / 222-235): only on a row
            // this company overrode; deletes its own version, the shipped one
            // comes back. No confirm, as on the web.
            confirmActions = listOf(
                ListConfirmAction(
                    label = "Put the shipped version back",
                    icon = androidx.compose.material.icons.Icons.Rounded.SettingsBackupRestore,
                    endpoint = "hotel-setup/charge-types/delete/{id}",
                    body = { row -> if (row.truthy("is_overridden") && row.text("id").isNotBlank()) emptyMap() else null },
                    destructive = true,
                    anyOf = listOf("hotel.charge.type.view"),
                    successMessage = "Put back",
                ),
            ),
        ),
        // Branch Transfer → Product Out → Issue List (web fee766da): the
        // issued challans on their own, on the list endpoint's permission.
        // Print stays on the web.
        AppListSpec(
            key = "materialIssueList",
            title = "Issue List",
            endpoint = "material-issue/list",
            method = ListMethod.GET,
            columns = listOf(
                AppListColumn("issue_no", "Issue No"),
                AppListColumn("issue_date", "Date", format = CellFormat.DATE_DMY),
                AppListColumn("project_name", "Project / Site"),
                AppListColumn("warehouse_name", "Warehouse"),
                AppListColumn("received_by", "Received By"),
                AppListColumn("item_count", "Items", numeric = true),
                AppListColumn("total_qty", "Total Qty", numeric = true),
            ),
            anyOf = listOf("asset.issue.view"),
            paginated = true,
            perPage = 10,
            // The endpoint reads camelCase `perPage`.
            perPageParam = "perPage",
            // Issue No, project, receiver, and the lines' product / work item.
            searchable = true,
            // The row pencil (web MaterialIssueList.tsx 38 / 168-177), on the
            // same permission as the bin.
            editAction = ListEditAction(
                route = "material-issue/edit/{id}",
                idKey = "id",
                anyOf = listOf("material.issue.create"),
            ),
            // To the recycle bin; a refusal (closed year, another branch) comes back as the message.
            deleteAction = ListDeleteAction(
                endpointBase = "material-issue/destroy",
                anyOf = listOf("material.issue.create"),
            ),
        ),
    )

    private val byKey: Map<String, AppListSpec> = all.associateBy { it.key }

    fun byKey(key: String?): AppListSpec? = key?.let { byKey[it] }
}
