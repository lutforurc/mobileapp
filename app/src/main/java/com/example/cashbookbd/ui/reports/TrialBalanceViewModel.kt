package com.example.cashbookbd.ui.reports

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.data.remote.WebApi
import com.example.cashbookbd.data.repository.DashboardRepository
import com.example.cashbookbd.data.repository.ReportRepository
import com.example.cashbookbd.data.repository.TrialBalanceRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.reports.model.BranchOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Drives the Trial Balance Details (Level 4) screen: loads branches, seeds a
 * default date range from the backend's business date (like [CashBookViewModel]),
 * and runs `GET /reports/trialbalance-level4` via [TrialBalanceRepository].
 */
class TrialBalanceViewModel(
    private val reportRepository: ReportRepository,
    private val dashboardRepository: DashboardRepository,
    private val trialBalanceRepository: TrialBalanceRepository,
    private val reportPath: String = TrialBalanceRepository.PATH_LEVEL4,
    private val webApi: WebApi? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TrialBalanceUiState())
    val uiState: StateFlow<TrialBalanceUiState> = _uiState.asStateFlow()

    /** The seeded default date, so Reset can return to it. */
    private var defaultDate: SimpleDate = SimpleDate.today()
    private var dateDefaulted = false

    init {
        applyDashboardTransactionDate()
        loadBranches()
    }

    private fun applyDashboardTransactionDate() {
        viewModelScope.launch {
            val dashboard = dashboardRepository.getCachedDashboard()
                ?: (dashboardRepository.getDashboard() as? Resource.Success)?.data
            val trDate = SimpleDate.fromDisplay(dashboard?.transactionDate) ?: return@launch
            dateDefaulted = true
            defaultDate = trDate
            // A trial balance is read for the year so far: Start opens on
            // January 1st of the business date's year, End on the date itself.
            _uiState.update { it.copy(startDate = trDate.copy(month = 1, day = 1), endDate = trDate) }
        }
    }

    fun loadBranches() {
        _uiState.update { it.copy(isBranchesLoading = true, branchesError = null) }
        viewModelScope.launch {
            when (val result = reportRepository.getBranches()) {
                is Resource.Success -> _uiState.update {
                    val branchTrDate = result.data.transactionDate
                    val applyBranchDate = !dateDefaulted && branchTrDate != null
                    if (applyBranchDate) {
                        dateDefaulted = true
                        defaultDate = branchTrDate!!
                    }
                    it.copy(
                        isBranchesLoading = false,
                        branches = result.data.branches,
                        selectedBranch = it.selectedBranch ?: result.data.branches.firstOrNull(),
                        startDate = if (applyBranchDate) branchTrDate!!.copy(month = 1, day = 1) else it.startDate,
                        endDate = if (applyBranchDate) branchTrDate!! else it.endDate,
                    )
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

    fun onBranchSelected(branch: BranchOption) {
        _uiState.update { it.copy(selectedBranch = branch) }
    }

    fun onStartDateSelected(date: SimpleDate) {
        _uiState.update { it.copy(startDate = date) }
    }

    fun onEndDateSelected(date: SimpleDate) {
        _uiState.update { it.copy(endDate = date) }
    }

    /** Clears the result and returns the date range to its seeded default. */
    fun reset() {
        _uiState.update {
            it.copy(
                startDate = defaultDate.copy(month = 1, day = 1),
                endDate = defaultDate,
                report = null,
                reportError = null,
                appliedBranchName = null,
                appliedRange = null,
                notes = emptyList(),
            )
        }
    }

    fun apply() {
        val state = _uiState.value
        val branch = state.selectedBranch ?: return
        if (state.isReportLoading) return

        _uiState.update { it.copy(isReportLoading = true, reportError = null) }

        viewModelScope.launch {
            val result = trialBalanceRepository.fetch(
                branchId = branch.id,
                startDate = state.startDate.toApi(),
                endDate = state.endDate.toApi(),
                path = reportPath,
            )
            when (result) {
                is Resource.Success -> {
                    _uiState.update {
                        it.copy(
                            isReportLoading = false,
                            report = result.data,
                            reportError = null,
                            appliedBranchName = branch.name,
                            appliedRange = "${state.startDate.toDisplay()} — ${state.endDate.toDisplay()}",
                            // Notes 1-5 for THIS filter at once; note 6 (stock
                            // movement) joins when loadNotes lands, so no note
                            // ever shows another branch's or period's figures.
                            notes = if (reportPath != TrialBalanceRepository.PATH_LEVEL3) emptyList() else buildTrialBalanceNotes(
                                branch.name, state.startDate.toDisplay(), state.endDate.toDisplay(), 0.0, 0.0,
                            ),
                        )
                    }
                    if (reportPath == TrialBalanceRepository.PATH_LEVEL3) loadNotes(branch, state.startDate, state.endDate)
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

    /**
     * Trial Balance (Group): note 6's figures — write-offs out and Product In
     * receipts, both directions — from their own endpoint. A failure only
     * leaves note 6 out; the report itself has already loaded.
     */
    private suspend fun loadNotes(branch: BranchOption, start: SimpleDate, end: SimpleDate) {
        val params = mapOf("branch_id" to branch.id.toString(), "start_date" to start.toApi(), "end_date" to end.toApi())
        val figures = (webApi?.get("reports/trialbalance-level3-write-off", params) as? Resource.Success)
            ?.data?.jPayload()
        val productOut = figures?.jNum("product_out") ?: 0.0
        val productIn = figures?.jNum("product_in") ?: 0.0
        _uiState.update {
            it.copy(notes = buildTrialBalanceNotes(branch.name, start.toDisplay(), end.toDisplay(), productOut, productIn))
        }
    }

    fun onSessionExpiredHandled() {
        _uiState.update { it.copy(sessionExpired = false) }
    }

    companion object {
        fun provideFactory(
            context: Context,
            reportPath: String = TrialBalanceRepository.PATH_LEVEL4,
        ) = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                TrialBalanceViewModel(
                    reportRepository = ServiceLocator.provideReportRepository(appContext),
                    dashboardRepository = ServiceLocator.provideDashboardRepository(appContext),
                    trialBalanceRepository = ServiceLocator.provideTrialBalanceRepository(appContext),
                    reportPath = reportPath,
                    webApi = ServiceLocator.provideWebApi(appContext),
                )
            }
        }
    }
}
