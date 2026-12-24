package com.example.cashbookbd.ui.dashboard

import com.example.cashbookbd.session.allowsCard
import com.example.cashbookbd.ui.dashboard.model.Dashboard

/**
 * Immutable UI state for the dashboard screen.
 *
 * @param sessionExpired one-shot signal that the token was rejected (401); the
 * screen observes it to navigate back to login, then calls [DashboardViewModel]
 * to keep it from firing twice.
 */
data class DashboardUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val dashboard: Dashboard? = null,
    /** The page heading: the branch's business type ("Trade Business", …). */
    val heading: String? = null,
    /** The same heading's local name, when the API sends one; drawn only in Bangla. */
    val headingLocal: String? = null,
    /** `user/current-branch`'s is_lodging: the web's Dashboard is the hotel's own for such a branch. */
    val isLodging: Boolean = false,
    /**
     * Which web dashboard this branch opens, for Roles → Dashboard Cards:
     * "real-estate", "trading", "construction" or "normal" (the API's
     * DashboardCards::dashboardOf). The app draws the shop layout for the
     * first two; [DashboardCardIds] maps its cards onto theirs.
     */
    val cardsKey: String = "normal",
    /**
     * The KPI/ageing/low-stock payload — loaded beside the dashboard, null
     * until it arrives (or on failure); its cards simply don't render then.
     */
    val summary: com.example.cashbookbd.data.repository.DashboardSummary? = null,
    /** The cards fed by their own endpoints, and the Trading / Real Estate payloads (DashboardExtras.kt). */
    val extras: DashboardExtras = DashboardExtras(),
    val errorMessage: String? = null,
    val sessionExpired: Boolean = false,
    /** Construction branches get the H/O receive panel and no Top Sales list. */
    val isConstruction: Boolean = false,
    /**
     * Receive-action state per row, keyed by `mtm_id` (NOT list index, so it
     * survives re-ordering and refreshes). Absent = idle.
     */
    val rowActions: Map<Int, RowActionState> = emptyMap(),
    /** One-shot snackbar message; cleared via [DashboardViewModel.onSnackbarShown]. */
    val snackbar: DashboardSnackbar? = null,
) {
    fun rowAction(mtmId: Int): RowActionState = rowActions[mtmId] ?: RowActionState()
}

/** Per-row state for the receive action. */
data class RowActionState(
    /** Request in flight — show a spinner, disable the button. */
    val inFlight: Boolean = false,
    /** Locally confirmed this session (independent of the server's initial flag). */
    val processedLocally: Boolean = false,
)

data class DashboardSnackbar(
    val message: String,
    val isError: Boolean,
)

/**
 * The app's dashboard cards by the web's id (config/dashboard_cards.php), so
 * Roles → Dashboard Cards hides the same card here as on the web.
 *
 * "normal" and "construction" share the app's own ids, which are the web's.
 * Trading and real-estate branches get the app's shop layout, so its cards
 * are mapped onto those dashboards' ids by meaning; a card with no match
 * there is always shown.
 */
internal object DashboardCardIds {
    private val mapped = mapOf(
        "trading" to mapOf(
            "kpi-sales" to "kpi-sales",
            "kpi-purchase" to "kpi-purchase",
            "summary" to "dues-balance",
            "due-aging" to "dues-receivable",
            "top-sales" to "top-sales",
            "top-purchase" to "top-purchase",
        ),
        "real-estate" to mapOf("summary" to "balance"),
    )

    fun allows(settings: com.example.cashbookbd.session.Settings?, dashboard: String, appCard: String): Boolean {
        val webId = if (dashboard in mapped) mapped.getValue(dashboard)[appCard] else appCard
        return webId == null || settings.allowsCard(dashboard, webId)
    }
}
