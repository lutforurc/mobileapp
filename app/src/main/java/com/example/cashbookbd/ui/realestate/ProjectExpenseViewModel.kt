package com.example.cashbookbd.ui.realestate

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.OrderReportsRepository
import com.example.cashbookbd.data.repository.ProjectCostRepository
import com.example.cashbookbd.data.repository.ProjectExpenseLine
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.reports.model.SelectorOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProjectExpenseUiState(
    val projects: List<SelectorOption> = emptyList(),
    val buildings: List<SelectorOption> = emptyList(),
    val isLoadingDdls: Boolean = false,
    val ddlError: String? = null,

    // The line form. Project and building deliberately survive an Add — most
    // lines of one voucher belong to the same place, and re-picking every time
    // is how people stop picking.
    val projectId: String = "",
    val projectName: String = "",
    /** Blank = "whole project" — a cost no single building carries. */
    val buildingId: String = "",
    val buildingName: String = "",
    val account: String = "",
    val accountName: String = "",
    /** Whether the chosen account is an expense head — only those take a project. */
    val isExpenseAccount: Boolean = false,
    val remarks: String = "",
    val amount: String = "",

    /** Voucher-level note. */
    val note: String = "",
    /**
     * Branch Setup "Cash Payment Discount?": the form shows the chosen party's
     * Previous Balance and a Discount (Tk.) box in place of the voucher note.
     */
    val showPartyBalance: Boolean = false,
    /** The picked account's balance, signed as the ledger signs it; 0 = hidden. */
    val previousBalance: Double = 0.0,
    /** Voucher-level cash discount the party let off, as typed. */
    val discount: String = "",
    /** The order this voucher is against, if any (the web's optional picker). */
    val order: SelectorOption? = null,
    val rows: List<ProjectExpenseLine> = emptyList(),
    /** The table line open in the form, or null. */
    val editingRowKey: String? = null,

    val searchQuery: String = "",
    val isSearching: Boolean = false,
    /** Set while correcting a saved voucher — Save becomes Update. */
    val editingVrNo: String? = null,
    val editingMtmId: String? = null,
    /**
     * Where the loaded voucher's money came from (the credit line). 17 is
     * cash; anything else is a bank, and saving keeps it that way — the
     * banner says so instead of silently converting it.
     */
    val paidFrom: Int? = null,
    val paidFromName: String = "",
    /** Bank Expense tab: the bank accounts it may pay out of (`coal3/l4-list/2`). */
    val banks: List<SelectorOption> = emptyList(),

    val isSaving: Boolean = false,
    val actionMessage: String? = null,
    val sessionExpired: Boolean = false,
) {
    val total: Double get() = rows.sumOf { it.amount.toDoubleOrNull() ?: 0.0 }
    val isRowEditing: Boolean get() = editingRowKey != null
    val paidFromBank: Boolean get() = editingVrNo != null && paidFrom != null &&
        paidFrom != ProjectCostRepository.CASH_COA4_ID
}

/**
 * Backs the real-estate branch's cash payment form. Every line is an ordinary
 * payment line; an expense line may additionally record the project (and
 * optionally the building) the money belongs to, which is what the project cost
 * reports read. A voucher can be pulled up by number and rewritten in place.
 */
class ProjectExpenseViewModel(
    private val repository: ProjectCostRepository,
    private val orderRepository: OrderReportsRepository,
    /** A voucher number handed in by the untagged report's Tag button. */
    private val initialVrNo: String? = null,
    /** The Bank Expense tab: same form, paid out of a bank picked at the top. */
    val bank: Boolean = false,
    private val bankAccounts: (suspend () -> Resource<List<SelectorOption>>)? = null,
    /** The branch's "Cash Payment Discount?" setting. */
    cashPaymentDiscount: Boolean = false,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProjectExpenseUiState(showPartyBalance = cashPaymentDiscount))
    val uiState: StateFlow<ProjectExpenseUiState> = _uiState.asStateFlow()

    private var lineCounter = 0
    private var autoLoaded = false

    /** Whether each account picked so far is an expense head, by its id. */
    private var expenseHeads: Map<String, Boolean> = emptyMap()

    init {
        loadDdls()
        if (bank) viewModelScope.launch {
            (bankAccounts?.invoke() as? Resource.Success)?.let { r -> _uiState.update { it.copy(banks = r.data) } }
        }
    }

    /** Bank tab: the bank the voucher pays out of (web's paid_from box). */
    fun onBankSelected(option: SelectorOption) = _uiState.update {
        it.copy(paidFrom = option.id.toIntOrNull(), paidFromName = option.label)
    }

    fun loadDdls() {
        _uiState.update { it.copy(isLoadingDdls = true, ddlError = null) }
        viewModelScope.launch {
            val projects = repository.projectsDdl()
            _uiState.update {
                it.copy(
                    isLoadingDdls = false,
                    ddlError = (projects as? Resource.Error)?.message,
                    projects = (projects as? Resource.Success)?.data ?: it.projects,
                    sessionExpired = it.sessionExpired ||
                        (projects as? Resource.Error)?.isUnauthorized == true,
                )
            }
            // The untagged report's deep link: load its voucher once, and only
            // after the projects arrive — their names resolve off that list.
            if (!autoLoaded && !initialVrNo.isNullOrBlank() && _uiState.value.projects.isNotEmpty()) {
                autoLoaded = true
                _uiState.update { it.copy(searchQuery = initialVrNo) }
                search(initialVrNo)
            }
        }
    }

    /** A blank id is the picker's "branch expense" option — no project at all. */
    fun onProjectSelected(option: SelectorOption) {
        _uiState.update {
            it.copy(
                projectId = option.id,
                projectName = if (option.id.isBlank()) "" else option.label,
                buildingId = "",
                buildingName = "",
                buildings = emptyList(),
            )
        }
        loadBuildings(option.id.toIntOrNull() ?: return)
    }

    private fun loadBuildings(projectId: Int) {
        viewModelScope.launch {
            when (val result = repository.buildingsDdl(projectId)) {
                is Resource.Success -> _uiState.update { state ->
                    // Only if the project hasn't changed since the request left.
                    if (state.projectId.toIntOrNull() == projectId) state.copy(buildings = result.data) else state
                }
                is Resource.Error -> _uiState.update {
                    it.copy(sessionExpired = it.sessionExpired || result.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onBuildingSelected(option: SelectorOption) = _uiState.update {
        it.copy(buildingId = option.id, buildingName = if (option.id.isBlank()) "" else option.label)
    }

    /**
     * Account type-ahead. The `is_expense` flag each option carries is kept
     * aside — [SelectorOption] has nowhere to hold it — and read back when one
     * of them is picked.
     */
    suspend fun searchAccounts(query: String): Resource<List<SelectorOption>> =
        when (val result = repository.searchAccounts(query)) {
            is Resource.Success -> {
                expenseHeads = expenseHeads + result.data.associate { it.id.toString() to it.isExpense }
                Resource.Success(
                    result.data.map {
                        SelectorOption(
                            id = it.id.toString(),
                            label = it.name,
                            sublabel = it.group.ifBlank { null },
                        )
                    }
                )
            }
            is Resource.Error -> result
            Resource.Loading -> Resource.Loading
        }

    /**
     * Picking a non-expense account drops whatever project was on the form:
     * only an expense line may carry one, and leaving a stale project sitting
     * in a disabled box is how a line gets saved against the wrong place.
     */
    fun onAccountSelected(option: SelectorOption) {
        val isExpense = expenseHeads[option.id] == true
        _uiState.update {
            // Project and building are NOT cleared here: the next expense line
            // is nearly always for the same site, and the row itself drops them
            // when it is not project-tracked (web fb6c2836).
            it.copy(
                account = option.id,
                accountName = option.label,
                isExpenseAccount = isExpense,
                previousBalance = 0.0,
            )
        }
        if (_uiState.value.showPartyBalance) loadPreviousBalance(option.id)
    }

    /** The party's Previous Balance, for the branch that has cash discounts on. */
    private fun loadPreviousBalance(accountId: String) {
        val account = accountId.toIntOrNull() ?: return
        viewModelScope.launch {
            val balance = (repository.partyPreviousBalance(account) as? Resource.Success)?.data ?: 0.0
            // Only if the same account is still picked when the reply lands.
            _uiState.update { if (it.account == accountId) it.copy(previousBalance = balance) else it }
        }
    }

    /** Order type-ahead for the voucher's optional order link. */
    suspend fun searchOrders(query: String): Resource<List<SelectorOption>> =
        orderRepository.searchOrders(query)

    fun onOrderSelected(option: SelectorOption) = _uiState.update { it.copy(order = option) }

    fun onOrderCleared() = _uiState.update { it.copy(order = null) }

    fun onRemarks(value: String) = _uiState.update { it.copy(remarks = value) }
    fun onAmount(value: String) = _uiState.update { it.copy(amount = value) }
    fun onNote(value: String) = _uiState.update { it.copy(note = value) }
    fun onDiscount(value: String) = _uiState.update {
        it.copy(discount = value.filterIndexed { i, c -> c.isDigit() || (c == '.' && !value.take(i).contains('.')) })
    }
    fun onSearchQuery(value: String) = _uiState.update { it.copy(searchQuery = value) }

    /** Adds the form as a new line, or writes it back over the line under edit. */
    fun saveLine() {
        val state = _uiState.value
        val message = when {
            state.account.isBlank() -> "Choose an account."
            (state.amount.trim().toDoubleOrNull() ?: 0.0) <= 0.0 -> "Enter an amount greater than zero."
            else -> null
        }
        if (message != null) {
            _uiState.update { it.copy(actionMessage = message) }
            return
        }
        // The project is optional, and belongs to expense lines alone: without
        // one an expense line is a plain branch expense, and any other account
        // is never project-tracked at all.
        val tagged = state.isExpenseAccount
        val line = ProjectExpenseLine(
            key = state.editingRowKey ?: "new-${lineCounter++}",
            account = state.account.toIntOrNull() ?: return,
            accountName = state.accountName,
            remarks = state.remarks.trim(),
            amount = state.amount.trim(),
            projectId = if (tagged) state.projectId.toIntOrNull() else null,
            projectName = if (tagged) state.projectName else "",
            buildingId = if (tagged) state.buildingId.toIntOrNull() else null,
            buildingName = if (tagged) state.buildingName else "",
            isExpense = tagged,
        )
        _uiState.update {
            it.copy(
                rows = if (it.editingRowKey == null) {
                    it.rows + line
                } else {
                    // In place, keeping the ordinal position — the on-screen
                    // voucher stays whole while a line is being corrected.
                    it.rows.map { row -> if (row.key == it.editingRowKey) line else row }
                },
                editingRowKey = null,
                // Project and building stay for the next line.
                account = "",
                accountName = "",
                isExpenseAccount = false,
                remarks = "",
                amount = "",
            )
        }
    }

    /** Opens a table line in the form. The row stays put, tinted, until saved. */
    fun editRow(key: String) {
        val row = _uiState.value.rows.firstOrNull { it.key == key } ?: return
        _uiState.update {
            it.copy(
                editingRowKey = key,
                projectId = row.projectId?.toString().orEmpty(),
                projectName = row.projectName,
                buildingId = row.buildingId?.toString().orEmpty(),
                buildingName = row.buildingName,
                account = row.account.toString(),
                accountName = row.accountName,
                isExpenseAccount = row.isExpense,
                remarks = row.remarks,
                amount = row.amount,
            )
        }
        row.projectId?.let { loadBuildings(it) }
    }

    fun cancelRowEdit() = _uiState.update {
        it.copy(
            editingRowKey = null,
            account = "",
            accountName = "",
            isExpenseAccount = false,
            remarks = "",
            amount = "",
        )
    }

    fun removeRow(key: String) {
        val wasEditing = _uiState.value.editingRowKey == key
        _uiState.update { it.copy(rows = it.rows.filter { row -> row.key != key }) }
        if (wasEditing) cancelRowEdit()
    }

    /** Saves the voucher — a create, or a rewrite of the one loaded by search. */
    fun save() {
        val state = _uiState.value
        if (state.isSaving) return
        if (state.isRowEditing) {
            _uiState.update { it.copy(actionMessage = "Finish the line you are editing first — Save Line, or Cancel.") }
            return
        }
        // Web: the bank tab refuses to save until a listed bank is picked.
        if (bank && state.banks.none { it.id.toIntOrNull() == state.paidFrom }) {
            _uiState.update { it.copy(actionMessage = "Select a bank account.") }
            return
        }
        if (state.rows.isEmpty()) {
            _uiState.update { it.copy(actionMessage = "Add at least one line before saving.") }
            return
        }
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val result = repository.expenseSave(
                note = state.note.trim(),
                paidFrom = state.paidFrom,
                orderId = state.order?.id.orEmpty(),
                rows = state.rows,
                mtmId = state.editingMtmId,
                // Tagged to the site picked on the form, as the web does.
                discount = if (state.showPartyBalance) state.discount.toDoubleOrNull() ?: 0.0 else 0.0,
                discountProjectId = state.projectId.toIntOrNull(),
                discountBuildingId = state.buildingId.toIntOrNull(),
            )
            when (result) {
                is Resource.Success -> _uiState.update {
                    // A fresh sheet, like the web after its toast.
                    it.copy(
                        isSaving = false,
                        actionMessage = result.data,
                        rows = emptyList(),
                        note = "",
                        discount = "",
                        previousBalance = 0.0,
                        order = null,
                        editingVrNo = null,
                        editingMtmId = null,
                        // The bank tab keeps its bank for the next voucher.
                        paidFrom = if (bank) it.paidFrom else null,
                        paidFromName = if (bank) it.paidFromName else "",
                        editingRowKey = null,
                        account = "",
                        accountName = "",
                        isExpenseAccount = false,
                        remarks = "",
                        amount = "",
                        searchQuery = "",
                    )
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isSaving = false,
                        actionMessage = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onSearch() {
        val vrNo = _uiState.value.searchQuery.trim()
        if (vrNo.isEmpty()) {
            _uiState.update { it.copy(actionMessage = "Type a voucher number to search.") }
            return
        }
        search(vrNo)
    }

    /** Pulls a saved voucher into the form for correction. */
    private fun search(vrNo: String) {
        if (_uiState.value.isSearching) return
        _uiState.update { it.copy(isSearching = true) }
        viewModelScope.launch {
            when (val result = repository.expenseEdit(vrNo)) {
                is Resource.Success -> {
                    val voucher = result.data
                    val projectNames = _uiState.value.projects
                        .mapNotNull { o -> o.id.toIntOrNull()?.let { it to o.label } }.toMap()
                    val buildingNames = buildingNames(
                        voucher.rows.mapNotNull { row -> row.projectId.takeIf { row.buildingId != null } },
                    )
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            rows = voucher.rows.map { row ->
                                row.copy(
                                    projectName = projectNames[row.projectId].orEmpty(),
                                    buildingName = row.buildingId
                                        ?.let { id -> buildingNames[row.projectId]?.get(id) }.orEmpty(),
                                )
                            },
                            note = voucher.note,
                            discount = voucher.discount.takeIf { d -> d > 0 }
                                ?.let { d -> if (d % 1.0 == 0.0) d.toLong().toString() else d.toString() }
                                .orEmpty(),
                            previousBalance = 0.0,
                            order = voucher.orderId.takeIf { id -> id.isNotBlank() }?.let { id ->
                                SelectorOption(id = id, label = voucher.orderText.ifBlank { id })
                            },
                            editingVrNo = voucher.vrNo,
                            editingMtmId = voucher.mtmId,
                            paidFrom = voucher.paidFrom,
                            paidFromName = voucher.paidFromName,
                            editingRowKey = null,
                            actionMessage = "Voucher ${voucher.vrNo} loaded",
                        )
                    }
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isSearching = false,
                        actionMessage = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    /** Building names per project, off the same ddl the picker uses. */
    private suspend fun buildingNames(projectIds: List<Int>): Map<Int, Map<Int, String>> {
        val result = mutableMapOf<Int, Map<Int, String>>()
        projectIds.distinct().forEach { projectId ->
            val ddl = repository.buildingsDdl(projectId)
            if (ddl is Resource.Success) {
                result[projectId] = ddl.data
                    .mapNotNull { o -> o.id.toIntOrNull()?.let { it to o.label } }
                    .toMap()
            }
        }
        return result
    }

    fun onActionMessageShown() = _uiState.update { it.copy(actionMessage = null) }
    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context, initialVrNo: String? = null, bank: Boolean = false) = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                ProjectExpenseViewModel(
                    repository = ServiceLocator.provideProjectCostRepository(appContext),
                    orderRepository = ServiceLocator.provideOrderReportsRepository(appContext),
                    initialVrNo = initialVrNo,
                    bank = bank,
                    bankAccounts = ServiceLocator.provideUnitSalePaymentRepository(appContext)::getBankAccounts,
                    cashPaymentDiscount = ServiceLocator.provideSessionManager(appContext)
                        .state.value.settings?.cashPaymentDiscount == true,
                )
            }
        }
    }
}
