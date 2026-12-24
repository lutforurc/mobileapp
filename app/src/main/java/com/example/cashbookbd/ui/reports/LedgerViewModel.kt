package com.example.cashbookbd.ui.reports

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.DashboardRepository
import com.example.cashbookbd.data.repository.LedgerRepository
import com.example.cashbookbd.data.repository.ReportRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.session.SessionManager
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.reports.model.BranchOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LedgerViewModel(
    private val ledgerRepository: LedgerRepository,
    private val reportRepository: ReportRepository,
    private val dashboardRepository: DashboardRepository,
    private val sessionManager: SessionManager,
    /** Where the Descending switch is kept between visits (web saveLedgerFilters). */
    private val prefs: android.content.SharedPreferences? = null,
) : ViewModel() {

    companion object {
        /**
         * The Head Office "Select All Branch" sentinel: branch id 0 is
         * normalised to "no branch filter" by the backend, exactly like the
         * web's empty-string option.
         */
        val ALL_BRANCHES = BranchOption(id = 0L, name = "Select All Branch")

        private const val PREFS_NAME = "ledger_filters"
        private const val KEY_DESCENDING = "descending"

        fun provideFactory(context: Context) = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                LedgerViewModel(
                    ledgerRepository = ServiceLocator.provideLedgerRepository(appContext),
                    reportRepository = ServiceLocator.provideReportRepository(appContext),
                    dashboardRepository = ServiceLocator.provideDashboardRepository(appContext),
                    sessionManager = ServiceLocator.provideSessionManager(appContext),
                    prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
                )
            }
        }
    }

    private val _uiState = MutableStateFlow(
        LedgerUiState(descending = prefs?.getBoolean(KEY_DESCENDING, false) == true),
    )
    val uiState: StateFlow<LedgerUiState> = _uiState.asStateFlow()

    /** True once the default date range has been seeded, so later sources don't override it. */
    private var dateDefaulted = false

    /** True while a deep-linked account is waiting for the branch list to run itself. */
    private var autoSearchPending = false

    /** Guards against the deep link re-applying on every recomposition. */
    private var presetHandled = false

    init {
        applyDashboardTransactionDate()
        loadBranches()
    }

    // ---- Branch + date defaults --------------------------------------------

    /**
     * Seed the dates from the backend's business date: Start on the 1st of
     * that month, End on the date itself — a ledger is usually read for the
     * month so far, not for one day.
     */
    private fun applyDashboardTransactionDate() {
        viewModelScope.launch {
            val dashboard = dashboardRepository.getCachedDashboard()
                ?: (dashboardRepository.getDashboard() as? Resource.Success)?.data
            val trDate = SimpleDate.fromDisplay(dashboard?.transactionDate) ?: return@launch
            dateDefaulted = true
            _uiState.update { it.copy(startDate = trDate.copy(day = 1), endDate = trDate) }
        }
    }

    fun loadBranches() {
        _uiState.update { it.copy(isBranchesLoading = true, branchesError = null) }
        viewModelScope.launch {
            when (val result = reportRepository.getBranches()) {
                is Resource.Success -> _uiState.update {
                    val branchTrDate = result.data.transactionDate
                    val applyBranchDate = !dateDefaulted && branchTrDate != null
                    if (applyBranchDate) dateDefaulted = true
                    // Head Office (branch_types_id == 1) gets the web's
                    // "Select All Branch" option at the top of the dropdown;
                    // the default selection stays on the first real branch.
                    val isHeadOffice =
                        sessionManager.state.value.settings?.branchTypesId == 1
                    val branches = if (isHeadOffice) {
                        listOf(ALL_BRANCHES) + result.data.branches
                    } else {
                        result.data.branches
                    }
                    it.copy(
                        isBranchesLoading = false,
                        branches = branches,
                        selectedBranch = it.selectedBranch ?: result.data.branches.firstOrNull(),
                        // Start from the month's first day, like the seed above.
                        startDate = if (applyBranchDate) branchTrDate!!.copy(day = 1) else it.startDate,
                        endDate = if (applyBranchDate) branchTrDate!! else it.endDate,
                    )
                }.also { maybeAutoSearch() }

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

    fun onBranchSelected(branch: BranchOption) {
        _uiState.update { it.copy(selectedBranch = branch) }
    }

    fun onStartDateSelected(date: SimpleDate) {
        _uiState.update { it.copy(startDate = date) }
    }

    fun onEndDateSelected(date: SimpleDate) {
        _uiState.update { it.copy(endDate = date) }
    }

    // ---- Ledger search -----------------------------------------------------

    /**
     * Search passthrough for [SearchableLedgerDropdown]; the component owns the
     * debounce and loading/empty/error state.
     */
    suspend fun searchLedgers(query: String): Resource<List<LedgerDropdownItem>> =
        ledgerRepository.searchLedgers(query)

    /** Called when the user picks a ledger from the dropdown. */
    fun onLedgerSelected(item: LedgerDropdownItem) {
        _uiState.update { it.copy(selectedLedger = item) }
    }

    /**
     * A deep-linked account (the voucher number beside a customer's opening
     * balance): select it and run the report as soon as a branch is available,
     * like the web's already-searched ledger link.
     */
    fun presetLedger(accountId: String, accountName: String) {
        if (presetHandled) return
        presetHandled = true
        val id = accountId.toIntOrNull() ?: return
        _uiState.update {
            it.copy(
                selectedLedger = LedgerDropdownItem(
                    id = id,
                    name = accountName.ifBlank { "Account $id" },
                    mobile = null,
                ),
            )
        }
        autoSearchPending = true
        maybeAutoSearch()
    }

    /** Runs the deep link's search once both the account and a branch are set. */
    private fun maybeAutoSearch() {
        if (!autoSearchPending) return
        val state = _uiState.value
        if (state.selectedBranch == null || state.selectedLedger == null) return
        autoSearchPending = false
        apply()
    }

    // ---- Report ------------------------------------------------------------

    fun apply() {
        val state = _uiState.value
        val branch = state.selectedBranch ?: return
        val ledger = state.selectedLedger ?: return
        if (state.isReportLoading) return

        _uiState.update { it.copy(isReportLoading = true, reportError = null) }

        viewModelScope.launch {
            val result = ledgerRepository.getLedgerReport(
                branchId = branch.id,
                ledgerId = ledger.id.toLong(),
                startDate = state.startDate.toApi(),
                endDate = state.endDate.toApi(),
            )
            when (result) {
                is Resource.Success -> _uiState.update {
                    it.copy(
                        isReportLoading = false,
                        statement = result.data,
                        reportError = null,
                        appliedAllBranches = branch.id == ALL_BRANCHES.id,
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

    /** The Descending switch: kept with the filters, the rows only laid out again. */
    fun onDescendingChanged(checked: Boolean) {
        _uiState.update { it.copy(descending = checked) }
        prefs?.edit()?.putBoolean(KEY_DESCENDING, checked)?.apply()
    }

    fun onSessionExpiredHandled() {
        _uiState.update { it.copy(sessionExpired = false) }
    }
}
