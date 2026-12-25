package com.example.cashbookbd.ui.dashboard

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.data.remote.dto.ReceiveRequest
import com.example.cashbookbd.data.repository.DashboardRepository
import com.example.cashbookbd.invoice.CONSTRUCTION_BUSINESS_TYPE_ID
import com.example.cashbookbd.session.SessionManager
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.dashboard.model.ReceivedFromHo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DashboardViewModel(
    private val repository: DashboardRepository,
    sessionManager: SessionManager,
    private val prefsRepository: com.example.cashbookbd.data.repository.DashboardPreferencesRepository? = null,
    private val webApi: com.example.cashbookbd.data.remote.WebApi? = null,
    appContext: Context? = null,
) : ViewModel() {

    /**
     * Construction branches get the web's ConstructionDashboard layout (Top
     * Purchase from `dashboard/data` plus the H/O receive panel); every other
     * business type gets the ComputerAccessories one (Top Sales + Top Purchase
     * from `dashboard/branch/monthly-purchase-sales`, no receive panel).
     */
    private val isConstruction: Boolean =
        sessionManager.state.value.settings?.businessTypeId == CONSTRUCTION_BUSINESS_TYPE_ID

    /** The web's dashboard-preferences keys — the record is per-user-per-branch. */
    private val dashboardKey: String = if (isConstruction) "construction" else "normal"
    private val branchId: Long? = sessionManager.state.value.settings?.branchId

    /**
     * The layout record in use: the web saves Trading and Real Estate under
     * their own keys, so it moves there once current-branch says which it is.
     */
    private var prefsKey: String = dashboardKey

    /** The user's layout: widget order, hidden ids, density. */
    val widgetPrefs = prefsRepository?.state

    private val _uiState = MutableStateFlow(
        DashboardUiState(
            isConstruction = isConstruction,
            cardsKey = dashboardKey,
            extras = DashboardExtras(
                canSeeInterBranch = com.example.cashbookbd.session.Permissions.hasAll(
                    sessionManager.state.value.settings?.permissions,
                    listOf("interbranch.transfer.view", "interbranch.transfer.dashboard"),
                ),
            ),
        ),
    )
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        prefsRepository?.load(dashboardKey, branchId)
        start()
        loadHeading()
    }

    /** current-branch failed (offline): the heading is fetched again on refresh or reconnect. */
    private var headingMissing = false

    private val connectivity = appContext?.getSystemService(android.net.ConnectivityManager::class.java)

    /** The phone came back online: reload whatever failed while it was offline. */
    private val networkCallback = object : android.net.ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: android.net.Network) {
            viewModelScope.launch {
                // DNS often lags the link by a moment (seen on the emulator).
                kotlinx.coroutines.delay(1500)
                if (_uiState.value.errorMessage != null) refresh()
                if (headingMissing) loadHeading()
            }
        }
    }

    // After the fields above: an init block runs in declaration order.
    init {
        runCatching { connectivity?.registerDefaultNetworkCallback(networkCallback) }
    }

    override fun onCleared() {
        runCatching { connectivity?.unregisterNetworkCallback(networkCallback) }
    }

    /**
     * The web's businessTypeName(branch, fallback): the branch's business type
     * from `user/current-branch`, else its name, else the page's own word.
     */
    private fun loadHeading() {
        val api = webApi ?: return
        viewModelScope.launch {
            val branch = (api.get("user/current-branch") as? Resource.Success)?.data?.jPayload()
            headingMissing = branch == null
            if (branch == null) return@launch
            val type = branch?.get("business_type")?.let { el ->
                when {
                    el.isJsonPrimitive -> el.asString
                    el.isJsonObject -> el.asJsonObject.jStr("name")
                    else -> ""
                }
            }.orEmpty()
            val local = branch?.jStr("business_type_local")?.takeIf { it.isNotBlank() }
                ?: branch?.jStr("name_local")?.takeIf { it.isNotBlank() }
            // Both are kept raw: the screen picks one by the language it is
            // drawing in, so switching languages cannot leave a stale heading.
            val english = type.ifBlank { branch?.jStr("name").orEmpty() }
            val lodging = branch?.jBool("is_lodging") == true
            // The web's DashboardIndex order: real estate, then trading, before the id map.
            val cardsKey = when {
                branch.jBool("is_real_estate") -> "real-estate"
                branch.jBool("is_trading") -> "trading"
                else -> dashboardKey
            }
            _uiState.update {
                it.copy(
                    heading = english, headingLocal = local, isLodging = lodging, cardsKey = cardsKey,
                    extras = it.extras.copy(isHeadOffice = branch.jStr("branch_types_id").toDoubleOrNull()?.toInt() == 1),
                )
            }
            if (cardsKey != prefsKey && (cardsKey == "trading" || cardsKey == "real-estate")) {
                prefsKey = cardsKey
                prefsRepository?.load(prefsKey, branchId)
            }
            if (!lodging) loadExtras()
        }
    }

    /** Picks the page's date range (web DashboardRangeBar) and re-reads what it ranges. */
    fun setRange(range: DashboardRange) {
        _uiState.update { it.copy(extras = it.extras.copy(range = range)) }
        loadExtras()
    }

    private var extrasJob: kotlinx.coroutines.Job? = null

    /**
     * The cards fed by their own endpoints, each failure leaving its card out
     * (the web's rule). Same parameters as the web: branch_id, from/to for
     * the ranged ones, month/year for the inter-branch card.
     */
    private fun loadExtras() {
        val api = webApi ?: return
        val branch = branchId?.toString() ?: return
        extrasJob?.cancel()
        extrasJob = viewModelScope.launch {
            val state = _uiState.value
            val ex = state.extras
            val ranged = mapOf("from" to ex.range.from, "to" to ex.range.to, "branch_id" to branch)
            suspend fun read(path: String, params: Map<String, String>) =
                (api.get(path, params) as? Resource.Success)?.data?.jPayload()
            when (state.cardsKey) {
                "trading" -> {
                    val p = read("trading/reports/dashboard", ranged)
                    _uiState.update { it.copy(extras = it.extras.copy(trading = p, settled = true)) }
                }
                "real-estate" -> {
                    val p = read("real-estate/reports/dashboard", ranged)
                    _uiState.update { it.copy(extras = it.extras.copy(realEstate = p, settled = true)) }
                }
            }
            loadCharts(state, ex, branch) { path, params -> read(path, params) }
            val cash = read("dashboard/cash-book", ranged)
            _uiState.update { it.copy(extras = it.extras.copy(cash = cash)) }
            if (ex.isHeadOffice) {
                val branches = read("dashboard/branches", emptyMap())
                _uiState.update { it.copy(extras = it.extras.copy(branches = branches)) }
            }
            if (ex.canSeeInterBranch) {
                val now = java.util.Calendar.getInstance()
                val inter = read(
                    "dashboard/inter-branch-transfers",
                    mapOf(
                        "branch_id" to branch,
                        "month" to (now.get(java.util.Calendar.MONTH) + 1).toString(),
                        "year" to now.get(java.util.Calendar.YEAR).toString(),
                    ),
                )
                _uiState.update { it.copy(extras = it.extras.copy(interBranch = inter)) }
            }
        }
    }

    /**
     * The chart cards' payloads, as the web asks for them. Shop dashboards
     * read `dashboard/branch/monthly-purchase-sales` with the page's range
     * (the two daily charts follow it) and the branch; construction reads the
     * head office's payment chart or the branch's own, 12 months each.
     */
    private suspend fun loadCharts(
        state: DashboardUiState,
        ex: DashboardExtras,
        branch: String,
        read: suspend (String, Map<String, String>) -> com.google.gson.JsonObject?,
    ) {
        val charts = when {
            state.cardsKey == "real-estate" -> return
            state.cardsKey == "construction" -> if (ex.isHeadOffice) {
                DashboardChartData(
                    transaction = read("dashboard/head-office/payment/transaction-chart-data", mapOf("month" to "12", "branch" to "")),
                    transactionIsHeadOffice = true,
                )
            } else {
                DashboardChartData(
                    transaction = read("dashboard/branch/transaction-chart-data", mapOf("month" to "12", "branch" to branch)),
                )
            }
            else -> DashboardChartData(
                purchaseSales = read(
                    "dashboard/branch/monthly-purchase-sales",
                    mapOf("from" to ex.range.from, "to" to ex.range.to, "branch_id" to branch),
                ),
            )
        }
        _uiState.update { it.copy(extras = it.extras.copy(charts = charts)) }
    }

    /** The widget ids this dashboard can arrange, chart cards included. */
    fun declaredWidgets(): List<String> = declaredFor(_uiState.value)

    /** The web's widget lists per dashboard, less what this user cannot be shown. */
    internal fun declaredFor(state: DashboardUiState): List<String> {
        val all = when {
            state.cardsKey == "trading" -> DashboardExtraWidgets.trading
            state.cardsKey == "real-estate" -> DashboardExtraWidgets.realEstate
            // The KPI band is arrangeable here too now that construction has its
            // own two tiles — the web put it at the head of its list (863f16b).
            isConstruction -> listOf("all-branches", "kpi-row", "summary", "summary-range", "inter-branch-transfers", "top-purchase", "receive-details", "charts")
            else -> listOf(
                "all-branches", "kpi-row", "summary", "summary-range", "inter-branch-transfers", "due-aging",
                "payable-aging", "low-stock", "stock-value", "installments", "top-sales", "top-purchase",
                "daily-sales", "daily-purchase", "monthly-purchase-sales",
            )
        }
        return all.filter {
            (it != "all-branches" || state.extras.isHeadOffice) &&
                (it != "inter-branch-transfers" || state.extras.canSeeInterBranch)
        }
    }

    private fun currentPrefs() =
        prefsRepository?.state?.value ?: com.example.cashbookbd.data.repository.DashboardPrefs()

    fun toggleWidget(id: String) {
        val current = currentPrefs()
        val hidden = if (id in current.hidden) current.hidden - id else current.hidden + id
        prefsRepository?.update(prefsKey, branchId, current.copy(hidden = hidden))
    }

    fun moveWidget(id: String, up: Boolean) {
        val current = currentPrefs()
        val ids = com.example.cashbookbd.data.repository
            .applyMenuOrder(declaredWidgets(), current.order).toMutableList()
        val from = ids.indexOf(id)
        val to = if (up) from - 1 else from + 1
        if (from < 0 || to < 0 || to >= ids.size) return
        ids[from] = ids[to].also { ids[to] = ids[from] }
        prefsRepository?.update(prefsKey, branchId, current.copy(order = ids))
    }

    fun setDensity(compact: Boolean) {
        val current = currentPrefs()
        prefsRepository?.update(
            prefsKey, branchId,
            current.copy(
                density = if (compact) {
                    com.example.cashbookbd.data.repository.DashboardPrefs.DENSITY_COMPACT
                } else {
                    com.example.cashbookbd.data.repository.DashboardPrefs.DENSITY_COMFORTABLE
                },
            ),
        )
    }

    fun resetLayout() = prefsRepository?.update(
        prefsKey, branchId, com.example.cashbookbd.data.repository.DashboardPrefs(),
    ) ?: Unit

    /** Folds the month's top sold/purchased products into the loaded dashboard. */
    private suspend fun loadMonthlyTopProducts() {
        val top = repository.getMonthlyTopProducts() ?: return
        _uiState.update { state ->
            val current = state.dashboard ?: return@update state
            state.copy(
                dashboard = current.copy(
                    topSales = top.sales,
                    topPurchases = top.purchases,
                    topPurchaseDays = top.days.takeIf { it > 0 } ?: current.topPurchaseDays,
                )
            )
        }
    }

    /**
     * First open: show the cached dashboard instantly (if any) and then refresh
     * from the network in the background. With no cache, fall back to a normal
     * full-screen load.
     */
    private fun start() {
        viewModelScope.launch {
            val cached = repository.getCachedDashboard()
            if (cached != null) {
                _uiState.update { it.copy(dashboard = cached, isLoading = false) }
            }
            fetch(isRefresh = cached != null)
        }
    }

    /** Full-screen load (retry after error). */
    fun load() = fetch(isRefresh = false)

    /** Pull-to-refresh: keep the current content visible while re-fetching. */
    fun refresh() {
        fetch(isRefresh = true)
        if (headingMissing) loadHeading() else loadExtras()
    }

    private fun fetch(isRefresh: Boolean) {
        if (_uiState.value.isLoading || _uiState.value.isRefreshing) return

        _uiState.update {
            it.copy(
                isLoading = !isRefresh,
                isRefreshing = isRefresh,
                errorMessage = null,
            )
        }

        viewModelScope.launch {
            when (val result = repository.getDashboard()) {
                is Resource.Success -> {
                    autoRetries = 0
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            dashboard = result.data,
                            errorMessage = null,
                        )
                    }
                    // Non-construction dashboards take their top-product lists
                    // from a second endpoint; fold them in once they arrive.
                    // The KPI/ageing/low-stock summary rides beside them (the
                    // web loads it only on the ComputerAccessories layout).
                    if (!isConstruction) {
                        loadMonthlyTopProducts()
                        _uiState.update { it.copy(summary = repository.getDashboardSummary()) }
                    }
                }

                is Resource.Error -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }.also { if (!result.isUnauthorized) retryLater() }

                Resource.Loading -> Unit
            }
        }
    }

    /**
     * Offline at launch (or DNS not up yet): try again by itself, 3s, 6s, 12s,
     * 24s, 48s. The network callback covers a phone offline for longer.
     */
    private var autoRetries = 0

    private fun retryLater() {
        if (autoRetries >= 5) return
        val wait = 3_000L shl autoRetries++
        viewModelScope.launch {
            kotlinx.coroutines.delay(wait)
            if (_uiState.value.errorMessage != null) refresh()
        }
    }

    /**
     * Confirms ("receives") one head-office remittance for [row].
     *
     * Enforces API contract RULE 2 (non-idempotent, no retry):
     *  - Ignores the tap if the row is already received, already processed this
     *    session, or a request is already in flight (the button is disabled too).
     *  - Sends exactly one POST; never retries.
     *  - On success, flips the row locally (no full refetch just for this).
     *  - On an ambiguous failure (timeout/lost connection) it does NOT re-post;
     *    it re-fetches the dashboard to learn whether the POST actually landed.
     */
    fun onReceive(row: ReceivedFromHo) {
        val mtmId = row.mtmId
        val current = _uiState.value.rowAction(mtmId)
        if (row.confirmed || current.processedLocally || current.inFlight) return

        setRowAction(mtmId) { it.copy(inFlight = true) }

        viewModelScope.launch {
            val result = repository.receiveSpecificItem(
                ReceiveRequest(
                    mtmId = row.mtmId,
                    branchId = row.branchId,
                    remarks = row.remarks,
                    amount = row.amount,
                )
            )
            when (result) {
                is Resource.Success -> {
                    setRowAction(mtmId) { it.copy(inFlight = false, processedLocally = true) }
                    _uiState.update {
                        it.copy(snackbar = DashboardSnackbar(result.data, isError = false))
                    }
                }

                is Resource.Error -> {
                    // Re-enable the row; NEVER auto-retry the POST.
                    setRowAction(mtmId) { it.copy(inFlight = false) }
                    _uiState.update {
                        it.copy(
                            snackbar = DashboardSnackbar(result.message, isError = true),
                            sessionExpired = it.sessionExpired || result.isUnauthorized,
                        )
                    }
                    // Ambiguous outcome: reconcile from the server instead of re-posting.
                    if (result.isAmbiguous) fetch(isRefresh = true)
                }

                Resource.Loading -> Unit
            }
        }
    }

    private fun setRowAction(mtmId: Int, transform: (RowActionState) -> RowActionState) {
        _uiState.update { state ->
            val updated = transform(state.rowAction(mtmId))
            state.copy(rowActions = state.rowActions + (mtmId to updated))
        }
    }

    /** Consume the one-shot snackbar once the UI has shown it. */
    fun onSnackbarShown() {
        _uiState.update { it.copy(snackbar = null) }
    }

    /** Consume the one-shot session-expired signal once the UI has navigated away. */
    fun onSessionExpiredHandled() {
        _uiState.update { it.copy(sessionExpired = false) }
    }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer {
                val app = context.applicationContext
                DashboardViewModel(
                    repository = ServiceLocator.provideDashboardRepository(app),
                    sessionManager = ServiceLocator.provideSessionManager(app),
                    prefsRepository = ServiceLocator.provideDashboardPreferencesRepository(app),
                    webApi = ServiceLocator.provideWebApi(app),
                    appContext = app,
                )
            }
        }
    }
}