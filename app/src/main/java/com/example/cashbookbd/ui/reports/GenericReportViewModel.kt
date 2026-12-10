package com.example.cashbookbd.ui.reports

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.DashboardRepository
import com.example.cashbookbd.data.repository.GenericReportRepository
import com.example.cashbookbd.data.repository.LedgerRepository
import com.example.cashbookbd.data.repository.ReportRepository
import com.example.cashbookbd.data.repository.SelectorRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.report.ReportChoice
import com.example.cashbookbd.report.ReportConfig
import com.example.cashbookbd.report.ReportMenu
import com.example.cashbookbd.report.ReportSelectorSource
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.reports.model.BranchOption
import com.example.cashbookbd.ui.reports.model.MonthYear
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Drives the generic report screen for a single [ReportConfig] (resolved from
 * [reportKey]). Loads branches and seeds a default date range exactly like
 * [CashBookViewModel], loads any static filter dropdowns (category/brand/somity),
 * and runs the report through [GenericReportRepository].
 */
class GenericReportViewModel(
    private val reportKey: String,
    private val reportRepository: ReportRepository,
    private val dashboardRepository: DashboardRepository,
    private val genericReportRepository: GenericReportRepository,
    private val ledgerRepository: LedgerRepository,
    private val selectorRepository: SelectorRepository,
    /**
     * The login's own branch. A report with no Branch box (Closing Stock,
     * Stock Details, Product Stock — [ReportConfig.hideBranchField]) follows
     * this one rather than the first in the list (web 475c6ce5).
     */
    private val ownBranchId: Long? = null,
) : ViewModel() {

    private val config: ReportConfig? = ReportMenu.byKey(reportKey)

    private val _uiState = MutableStateFlow(
        GenericReportUiState(
            title = config?.title ?: "Report",
            totalColumns = config?.totalColumns.orEmpty().map { it.lowercase(java.util.Locale.US) },
            totalRowLabel = config?.totalRowLabel ?: "Total",
            ledgerFooter = config?.ledgerFooter == true,
            showSearch = config?.searchFilter == true,
            searchFilterHint = config?.searchFilterHint ?: "Search product name or code…",
            hideBranchField = config?.hideBranchField == true,
            strictProductNarrowing = config?.strictProductNarrowing == true,
            wideColumns = config?.wideColumns.orEmpty().map { it.lowercase(java.util.Locale.US) },
            narrowColumns = config?.narrowColumns.orEmpty().map { it.lowercase(java.util.Locale.US) },
            columnWidths = config?.columnWidths.orEmpty()
                .mapKeys { it.key.lowercase(java.util.Locale.US) },
            leftAlignColumns = config?.leftAlignColumns.orEmpty()
                .map { it.lowercase(java.util.Locale.US) },
            isSupported = config?.isGenericSupported == true,
            showStartDate = config?.startParam != null,
            showEndDate = config?.endParam != null,
            showLedger = config?.usesLedger == true,
            ledgerRequired = config?.usesLedger == true && config.ledgerRequired,
            showChoice = config?.usesChoice == true,
            choiceLabel = config?.choiceParam?.label.orEmpty(),
            choiceOptions = config?.choiceParam?.options.orEmpty(),
            // Default to the first option so Apply is usable immediately.
            selectedChoice = config?.choiceParam?.options?.firstOrNull(),
            selectors = config?.selectors.orEmpty().map { SelectorFieldState(config = it) },
            showMonthYear = config?.usesMonthYear == true,
            showYearOnly = config?.usesYearOnly == true,
        )
    )
    val uiState: StateFlow<GenericReportUiState> = _uiState.asStateFlow()

    private var dateDefaulted = false

    init {
        if (config?.isGenericSupported == true) {
            applyDashboardTransactionDate()
            loadBranches()
        }
    }

    /** The report's own Start Date opening, derived from the business date. */
    private fun defaultStart(trDate: SimpleDate): SimpleDate = when (config?.startDateDefault) {
        ReportConfig.StartDateDefault.MONTH_FIRST -> trDate.copy(day = 1)
        ReportConfig.StartDateDefault.YEAR_FIRST -> trDate.copy(month = 1, day = 1)
        else -> trDate
    }

    private fun applyDashboardTransactionDate() {
        viewModelScope.launch {
            val dashboard = dashboardRepository.getCachedDashboard()
                ?: (dashboardRepository.getDashboard() as? Resource.Success)?.data
            val trDate = SimpleDate.fromDisplay(dashboard?.transactionDate) ?: return@launch
            dateDefaulted = true
            _uiState.update { it.copy(startDate = defaultStart(trDate), endDate = trDate) }
        }
    }

    fun loadBranches() {
        _uiState.update { it.copy(isBranchesLoading = true, branchesError = null) }
        viewModelScope.launch {
            when (val result = reportRepository.getBranches()) {
                is Resource.Success -> {
                    _uiState.update {
                        val branchTrDate = result.data.transactionDate
                        val applyBranchDate = !dateDefaulted && branchTrDate != null
                        if (applyBranchDate) dateDefaulted = true
                        it.copy(
                            isBranchesLoading = false,
                            branches = result.data.branches,
                            // A report with no Branch box runs on the login's own
                            // branch (web 475c6ce5); the rest keep the first
                            // branch until the picker says otherwise.
                            selectedBranch = it.selectedBranch ?: config?.let { cfg ->
                                if (cfg.hideBranchField) {
                                    result.data.branches.firstOrNull { b -> b.id == ownBranchId }
                                } else {
                                    null
                                }
                            } ?: result.data.branches.firstOrNull(),
                            startDate = if (applyBranchDate) defaultStart(branchTrDate!!) else it.startDate,
                            endDate = if (applyBranchDate) branchTrDate!! else it.endDate,
                        )
                    }
                    _uiState.value.selectedBranch?.let { loadStaticSelectors(it.id) }
                }

                is Resource.Error -> _uiState.update {
                    it.copy(
                        isBranchesLoading = false,
                        branchesError = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }

                Resource.Loading -> Unit
            }
        }
    }

    /** Loads options for every non-searchable selector (category, brand, somity). */
    private fun loadStaticSelectors(branchId: Long) {
        _uiState.value.selectors
            .filterNot { it.config.source.searchable }
            .forEach { field ->
                val source = field.config.source
                updateSelector(source.name) { it.copy(isLoading = true, error = null) }
                viewModelScope.launch {
                    when (val result = selectorRepository.fetch(source = source, branchId = branchId)) {
                        is Resource.Success -> updateSelector(source.name) {
                            // Drop a stale selection that's no longer in the new list.
                            val stillValid = it.selected?.let { sel -> result.data.any { o -> o.id == sel.id } } == true
                            it.copy(
                                isLoading = false,
                                options = result.data,
                                selected = if (stillValid) it.selected else null,
                            )
                        }

                        is Resource.Error -> {
                            updateSelector(source.name) { it.copy(isLoading = false, error = result.message) }
                            if (result.isUnauthorized) _uiState.update { it.copy(sessionExpired = true) }
                        }

                        Resource.Loading -> Unit
                    }
                }
            }
    }

    /** Updates the selector field whose source matches [sourceName], by copy. */
    private fun updateSelector(sourceName: String, transform: (SelectorFieldState) -> SelectorFieldState) {
        _uiState.update { state ->
            state.copy(
                selectors = state.selectors.map {
                    if (it.config.source.name == sourceName) transform(it) else it
                },
            )
        }
    }

    fun onBranchSelected(branch: BranchOption) {
        val changed = _uiState.value.selectedBranch?.id != branch.id
        _uiState.update { it.copy(selectedBranch = branch) }
        // Branch-scoped dropdowns (e.g. somity) must reload for the new branch.
        if (changed) loadStaticSelectors(branch.id)
    }

    fun onLedgerSelected(ledger: LedgerDropdownItem) {
        _uiState.update { it.copy(selectedLedger = ledger) }
    }

    fun onChoiceSelected(choice: ReportChoice) {
        _uiState.update { it.copy(selectedChoice = choice) }
    }

    fun onSelectorSelected(paramKey: String, option: SelectorOption) {
        _uiState.update { state ->
            state.copy(
                selectors = state.selectors.map {
                    if (it.config.paramKey == paramKey) it.copy(selected = option) else it
                },
            )
        }
    }

    fun onMonthYearSelected(monthYear: MonthYear) {
        _uiState.update { it.copy(monthYear = monthYear) }
    }

    /** Searchable ledger/party source, reused by the shared dropdown component. */
    suspend fun searchLedgers(query: String): Resource<List<LedgerDropdownItem>> =
        ledgerRepository.searchLedgers(query)

    /** Searchable selector source (product, labour), reused by the shared dropdown. */
    suspend fun searchSelector(
        source: ReportSelectorSource,
        query: String,
    ): Resource<List<SelectorOption>> =
        selectorRepository.fetch(
            source = source,
            query = query,
            branchId = _uiState.value.selectedBranch?.id,
        )

    fun onStartDateSelected(date: SimpleDate) {
        _uiState.update { it.copy(startDate = date) }
    }

    fun onEndDateSelected(date: SimpleDate) {
        _uiState.update { it.copy(endDate = date) }
    }

    fun onSearchChanged(value: String) {
        _uiState.update { it.copy(searchQuery = value) }
    }

    fun apply() {
        val cfg = config ?: return
        val state = _uiState.value
        val branch = state.selectedBranch ?: return
        if (state.isReportLoading) return

        // The box takes effect when the report is asked for, like the web's
        // Apply — never per keystroke, which would move rows under the eye.
        // The Product box is the same: the answer is narrowed by the product it
        // was ASKED for, so picking another without Apply leaves the table alone.
        val productFieldId = if (state.strictProductNarrowing) state.selectors
            .firstOrNull { it.config.source == ReportSelectorSource.PRODUCT && it.config.paramKey == "product_id" }
            ?.selected?.id.orEmpty() else ""
        val productFieldLabel = if (state.strictProductNarrowing) state.selectors
            .firstOrNull { it.config.source == ReportSelectorSource.PRODUCT && it.config.paramKey == "product_id" }
            ?.selected?.let { it.sendValue ?: it.label }.orEmpty() else ""
        _uiState.update {
            it.copy(
                isReportLoading = true, reportError = null,
            )
        }

        // Selected dropdown values, keyed by the endpoint param (id, or label text
        // when the selector is configured to send its label, e.g. product_name).
        val selectorValues = state.selectors
            .mapNotNull { field ->
                val chosen = field.selected ?: return@mapNotNull null
                field.config.paramKey to if (field.config.sendLabel) {
                    chosen.sendValue ?: chosen.label
                } else {
                    chosen.id
                }
            }
            .toMap()

        viewModelScope.launch {
            val result = genericReportRepository.fetch(
                config = cfg,
                branchId = branch.id,
                startDate = if (state.showStartDate) state.startDate else null,
                endDate = if (state.showEndDate) state.endDate else null,
                ledgerId = if (state.showLedger) state.selectedLedger?.id?.toLong() else null,
                choiceValue = if (state.showChoice) state.selectedChoice?.value else null,
                selectorValues = selectorValues,
                monthYear = if (cfg.monthYearParam != null && cfg.monthYearIso) {
                    String.format(java.util.Locale.US, "%04d-%02d", state.monthYear.year, state.monthYear.month)
                } else if (cfg.monthYearParam != null) {
                    state.monthYear.toParam().replace("/", cfg.monthYearSeparator)
                } else {
                    null
                },
                month = if (cfg.monthParam != null) state.monthYear.month.toString() else null,
                year = if (cfg.yearParam != null) state.monthYear.year.toString() else null,
                narrowProductId = productFieldId,
                narrowProductLabel = productFieldLabel,
                // Product Stock's Search box is posted too — the server narrows
                // as the web does, and the answer is narrowed again here.
                searchText = if (cfg.searchParam != null) state.searchQuery else "",
            )
            when (result) {
                is Resource.Success -> _uiState.update {
                    // The applied search/product are committed with the answer they
                    // produced, so a reload or a failed request never re-filters
                    // the rows on screen by a term they weren't drawn for.
                    it.copy(
                        isReportLoading = false, result = result.data, reportError = null,
                        appliedSearch = state.searchQuery,
                        appliedProductId = productFieldId, appliedProductLabel = productFieldLabel,
                    )
                }

                is Resource.Error -> _uiState.update {
                    it.copy(
                        isReportLoading = false,
                        reportError = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }

                Resource.Loading -> Unit
            }
        }
    }

    fun onSessionExpiredHandled() {
        _uiState.update { it.copy(sessionExpired = false) }
    }

    companion object {
        fun provideFactory(context: Context, reportKey: String) = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                GenericReportViewModel(
                    reportKey = reportKey,
                    reportRepository = ServiceLocator.provideReportRepository(appContext),
                    dashboardRepository = ServiceLocator.provideDashboardRepository(appContext),
                    genericReportRepository = ServiceLocator.provideGenericReportRepository(appContext),
                    ledgerRepository = ServiceLocator.provideLedgerRepository(appContext),
                    selectorRepository = ServiceLocator.provideSelectorRepository(appContext),
                    ownBranchId = ServiceLocator.provideSessionManager(appContext).state.value.settings?.branchId,
                )
            }
        }
    }
}
