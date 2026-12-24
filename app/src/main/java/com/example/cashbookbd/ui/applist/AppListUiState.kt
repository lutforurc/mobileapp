package com.example.cashbookbd.ui.applist

import com.example.cashbookbd.applist.AppListColumn
import com.example.cashbookbd.applist.ListAddAction
import com.example.cashbookbd.applist.ListDeleteAction
import com.example.cashbookbd.applist.ListEditAction
import com.example.cashbookbd.applist.ListHistoryAction
import com.example.cashbookbd.data.repository.AppListRow
import com.example.cashbookbd.data.repository.ChangeLogView
import com.example.cashbookbd.ui.reports.model.SelectorOption

/**
 * Page sizes offered by the list toolbar. The web also offers "All", which is
 * left out here: the shared table renders every row eagerly, so an unpaged fetch
 * of a few hundred rows would stall the screen.
 */
val PER_PAGE_OPTIONS: List<Int> = listOf(10, 25, 50, 100)

data class AppListUiState(
    val title: String = "",
    val isSupported: Boolean = true,
    val columns: List<AppListColumn> = emptyList(),
    val isLoading: Boolean = false,
    /**
     * A page turn (or page-size change) in flight while rows are already on
     * screen. Kept apart from [isLoading] so the table stays put — the body
     * shows a thin LinearProgressIndicator above it instead of swapping the
     * whole table for a spinner, which made the layout jump on every Next.
     */
    val isPageLoading: Boolean = false,
    val error: String? = null,
    val rows: List<AppListRow> = emptyList(),
    /** The summary strip above the table (the Orders list's nine totals). */
    val summary: List<com.example.cashbookbd.data.repository.AppListSummaryValue> = emptyList(),
    val isPaginated: Boolean = false,
    /** Rows requested per page; user-selectable from [PER_PAGE_OPTIONS]. */
    val perPage: Int = 25,
    val currentPage: Int = 1,
    val lastPage: Int = 1,
    val total: Int = 0,
    val sessionExpired: Boolean = false,
    /** True when the spec declares a status toggle — adds the Action column. */
    val hasStatusToggle: Boolean = false,
    /** The toolbar's "+ Add" button, when this list has a create screen. */
    val addAction: ListAddAction? = null,
    /** The per-row edit pencil, when this list has an edit screen. */
    val editAction: ListEditAction? = null,
    /** The per-row delete bin (with confirm), when this list allows deletes. */
    val deleteAction: ListDeleteAction? = null,
    /** The per-row change-log icon, when this list declares one. */
    val historyAction: ListHistoryAction? = null,
    /** The per-row eye opening the unit-payment details. */
    val paymentView: Boolean = false,
    /** The spec's extra row icon, when the user holds all its permissions. */
    val rowActions: List<com.example.cashbookbd.applist.ListRowAction> = emptyList(),
    /** The row whose change log dialog is open; null when closed. */
    val historyRow: AppListRow? = null,
    val isHistoryLoading: Boolean = false,
    val historyError: String? = null,
    val history: ChangeLogView? = null,
    /** The row awaiting delete confirmation; null when no dialog is open. */
    val pendingDelete: AppListRow? = null,
    /** The second, deeper delete, when the branch switch shows it. */
    val deepDeleteAction: com.example.cashbookbd.applist.ListDeepDeleteAction? = null,
    /** Its cutoff, for the confirm's wording ("dated before …"). */
    val deepDeleteCutoff: String = "",
    val pendingDeepDelete: AppListRow? = null,
    /** Product List with "Editable Measurement on Product List?" on. */
    val measureEnabled: Boolean = false,
    val measureEdit: AppListRow? = null,
    val measureFields: com.example.cashbookbd.ui.products.MeasurementFields =
        com.example.cashbookbd.ui.products.MeasurementFields(),
    val units: List<com.example.cashbookbd.ui.reports.model.SelectorOption> = emptyList(),
    val isSavingMeasure: Boolean = false,
    /** True while a confirmed delete is in flight. */
    val isDeleting: Boolean = false,
    /** Row ids whose status change is still in flight; their switch is disabled. */
    val togglingIds: Set<String> = emptySet(),
    /** One-shot message for a status change (success or failure). */
    val actionMessage: String? = null,
    /**
     * True when this list offers the per-row opening stock entry — the spec
     * declares it AND the branch's "Opening ongoing" flag is on (the same
     * `is_opening == 1` gate the web's inline columns use).
     */
    val openingEnabled: Boolean = false,
    /** The row whose opening stock dialog is open; null when closed. */
    val openingEdit: AppListRow? = null,
    /** Dialog fields: IMEI/serial lines, quantity and rate. */
    val openingSerial: String = "",
    val openingQty: String = "",
    val openingRate: String = "",
    val openingSaving: Boolean = false,
    /**
     * True when the user may delete an opening stock voucher — voucher.delete,
     * the permission the API itself checks.
     */
    val canDeleteVoucher: Boolean = false,
    /** The row whose opening-stock delete awaits confirmation; null when closed. */
    val openingDeletePending: AppListRow? = null,
    /** True while a confirmed opening delete is in flight. */
    val openingDeleting: Boolean = false,
    /** The toolbar's one extra filter dropdown (the Login Log's Result), when the spec declares one. */
    val filterKey: String? = null,
    val filterLabel: String = "",
    val filterOptions: List<SelectorOption> = emptyList(),
    val filterValue: String = "",
    /** The search box: what is typed, and what was last applied. */
    val searchable: Boolean = false,
    val searchText: String = "",
    val appliedSearch: String = "",
    val selectorFilters: List<com.example.cashbookbd.applist.ListSelectorFilter> = emptyList(),
    /** Per filter param key, its options (the "all" option first) and the picked id. */
    val selectorOptions: Map<String, List<SelectorOption>> = emptyMap(),
    val selectorValues: Map<String, String> = emptyMap(),
    /**
     * Server-side sort (web e07fd750): the chosen column's sort key and its
     * direction ("asc"/"desc"). Blank key = the list's own order.
     */
    val sortKey: String = "",
    val sortDir: String = "",
    /** When set, that column's cell is a link opening another screen for the row. */
    val cellLink: com.example.cashbookbd.applist.ListCellLink? = null,
    /** The picked option of a type-to-search filter, so its box can show the name. */
    val selectorPicked: Map<String, SelectorOption> = emptyMap(),
    /** A number filter's text while typed, before the keyboard's done key applies it. */
    val filterDrafts: Map<String, String> = emptyMap(),
    /** The row actions this user may use (see [com.example.cashbookbd.applist.ListConfirmAction]). */
    val confirmActions: List<com.example.cashbookbd.applist.ListConfirmAction> = emptyList(),
    /** The row action whose confirm (or input) dialog is open; null when none is. */
    val pendingAction: PendingRowAction? = null,
    /** True while a row action's request is in flight. */
    val isActionRunning: Boolean = false,
    /** A row action's result to show in a dialog (title, value) — the temporary password. */
    val actionResult: Pair<String, String>? = null,
) {
    val canPrev: Boolean get() = isPaginated && currentPage > 1 && !isLoading && !isPageLoading
    val canNext: Boolean get() = isPaginated && currentPage < lastPage && !isLoading && !isPageLoading
    val showPagination: Boolean get() = isPaginated && lastPage > 1
}

/** A row action awaiting its confirm: which one, on which row, and its one input. */
data class PendingRowAction(
    val actionIndex: Int,
    val row: com.google.gson.JsonObject,
    val input: String = "",
    val inputOptions: List<SelectorOption> = emptyList(),
)
