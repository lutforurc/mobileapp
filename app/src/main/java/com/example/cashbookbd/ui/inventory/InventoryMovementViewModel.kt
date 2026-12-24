package com.example.cashbookbd.ui.inventory

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.BranchTransferHeader
import com.example.cashbookbd.data.repository.BranchTransferLine
import com.example.cashbookbd.data.repository.BranchTransferOutcome
import com.example.cashbookbd.data.repository.InventoryMovementRepository
import com.example.cashbookbd.data.repository.InventoryProduct
import com.example.cashbookbd.data.repository.MaterialIssueDetails
import com.example.cashbookbd.data.repository.MaterialIssueLine
import com.example.cashbookbd.data.repository.TransferDetails
import com.example.cashbookbd.data.repository.ReportRepository
import com.example.cashbookbd.data.repository.SelectorRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.inventory.InventoryFormKind
import com.example.cashbookbd.inventory.InventoryForms
import com.example.cashbookbd.report.ReportSelectorSource
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Drives one inventory-movement form (resolved from [formKey]): the transfer/
 * issue header, a running batch of product lines, and the store POST via
 * [InventoryMovementRepository]. The Branch Issue variant also owns the
 * stock-shortage confirm → `allow_negative` re-post flow.
 */
class InventoryMovementViewModel(
    formKey: String,
    private val inventoryMovementRepository: InventoryMovementRepository,
    private val reportRepository: ReportRepository,
    private val selectorRepository: SelectorRepository,
    /** The signed-in user's branch: Branch Issue starts from it (web 2026-12-21). */
    private val userBranchId: String? = null,
    /** Branch Issue / Material Issue: the saved voucher to load and update. */
    private val editId: Long? = null,
    /** Branch Receive: the issue being received against. */
    private val sourceTransferId: Long? = null,
) : ViewModel() {

    private val spec = InventoryForms.byKey(formKey)

    /** Last product search results, so a picked option maps back to its unit/rate. */
    private var productCache: Map<String, InventoryProduct> = emptyMap()

    /** The in-flight available-stock read; cancelled when the pick moves on. */
    private var stockJob: Job? = null

    // A loaded record's picks, applied whichever load (record or picker list)
    // lands last.
    private var pendingFromId: String? = null
    private var pendingToId: String? = null
    private var pendingWarehouseId: String? = null
    private var pendingProjectId: String? = null

    private val _uiState = MutableStateFlow(
        InventoryMovementUiState(
            title = spec?.title ?: "Inventory",
            kind = spec?.kind ?: InventoryFormKind.BRANCH_ISSUE,
            isSupported = spec != null,
            dateLabel = spec?.dateLabel ?: "Date",
            fromLabel = spec?.fromLabel?.ifBlank { null } ?: "From Branch",
            toLabel = spec?.toLabel?.ifBlank { null } ?: "To Branch",
            // Edit applies to Branch Issue and Material Issue; the source id
            // only to Branch Receive (web TransferList.tsx:383-428).
            editId = editId.takeIf {
                spec?.kind == InventoryFormKind.BRANCH_ISSUE || spec?.kind == InventoryFormKind.MATERIAL_ISSUE
            },
            sourceTransferId = sourceTransferId.takeIf { spec?.kind == InventoryFormKind.BRANCH_RECEIVE },
        )
    )
    val uiState: StateFlow<InventoryMovementUiState> = _uiState.asStateFlow()

    init {
        when (spec?.kind) {
            InventoryFormKind.BRANCH_ISSUE, InventoryFormKind.BRANCH_RECEIVE -> loadBranches()
            InventoryFormKind.MATERIAL_ISSUE -> {
                loadWarehouses()
                loadProjects()
            }
            null -> Unit
        }
        val state = _uiState.value
        when {
            state.editId != null && state.isMaterial -> loadMaterialIssue(state.editId)
            state.editId != null -> loadTransfer(state.editId, asReceive = false)
            state.sourceTransferId != null -> loadTransfer(state.sourceTransferId, asReceive = true)
        }
    }

    /**
     * Reads a saved transfer into the form: the issue being edited (web
     * WarehouseTransfer.tsx:190-249), or the issue a receive is made against
     * (web WarehouseReceived.tsx:117-152 — quantities default to what was
     * issued, damage and shortage start at 0).
     */
    private fun loadTransfer(id: Long, asReceive: Boolean) {
        _uiState.update { it.copy(isLoadingRecord = true, recordError = null) }
        viewModelScope.launch {
            when (val result = inventoryMovementRepository.fetchTransferDetails(id)) {
                is Resource.Success -> applyTransfer(result.data, asReceive)
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isLoadingRecord = false,
                        recordError = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    private fun applyTransfer(details: TransferDetails, asReceive: Boolean) {
        // A receive is corrected from its own screen; this one edits issues.
        if (!asReceive && details.transferType != 1) {
            _uiState.update {
                it.copy(isLoadingRecord = false, recordError = "Only an issue can be edited here.")
            }
            return
        }
        pendingFromId = details.fromBranchId.ifBlank { null }
        pendingToId = details.toBranchId.ifBlank { null }
        val lines = details.lines.map { line ->
            BranchTransferLine(
                product = InventoryProduct(
                    id = line.productId,
                    name = line.productName,
                    unit = "",
                    purchasePrice = if (asReceive) null else line.rate,
                ),
                qty = line.issuedQty,
                damagedQty = if (asReceive) 0.0 else line.damagedQty,
                shortQty = if (asReceive) 0.0 else line.shortQty,
            )
        }
        _uiState.update { state ->
            state.copy(
                isLoadingRecord = false,
                editNo = details.vrNo,
                date = if (asReceive) state.date else SimpleDate.fromApi(details.challanDate) ?: state.date,
                fromBranch = state.fromOptions.firstOrNull { it.id == pendingFromId } ?: state.fromBranch,
                toBranch = state.toOptions.firstOrNull { it.id == pendingToId } ?: state.toBranch,
                challanNumber = details.challanNumber,
                receiverName = details.receiverName,
                receiverMobile = details.receiverMobile.filter(Char::isDigit).take(32),
                driverName = details.driverName,
                driverMobile = details.driverMobile,
                note = details.note,
                transferLines = lines,
            )
        }
    }

    /** Reads a saved Material Issue into the form (web MaterialIssue.tsx:114-153). */
    private fun loadMaterialIssue(id: Long) {
        _uiState.update { it.copy(isLoadingRecord = true, recordError = null) }
        viewModelScope.launch {
            when (val result = inventoryMovementRepository.fetchMaterialIssueDetails(id)) {
                is Resource.Success -> applyMaterialIssue(result.data)
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isLoadingRecord = false,
                        recordError = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    private fun applyMaterialIssue(details: MaterialIssueDetails) {
        pendingWarehouseId = details.warehouseId
        pendingProjectId = details.projectId.ifBlank { null }
        _uiState.update { state ->
            state.copy(
                isLoadingRecord = false,
                editNo = details.issueNo,
                date = SimpleDate.fromApi(details.issueDate) ?: state.date,
                selectedWarehouse = state.warehouses.firstOrNull { it.id == pendingWarehouseId }
                    ?: state.selectedWarehouse,
                selectedProject = state.projects.firstOrNull { it.id == pendingProjectId }
                    ?: state.selectedProject,
                receivedBy = details.receivedBy,
                note = details.note,
                materialLines = details.lines.map { line ->
                    MaterialIssueLine(
                        product = InventoryProduct(
                            id = line.productId,
                            name = line.productName,
                            unit = line.unit,
                            purchasePrice = null,
                        ),
                        qty = line.quantity,
                        building = line.building,
                        workItem = line.workItem,
                        note = line.note,
                    )
                },
            )
        }
    }

    /**
     * Loads both branch lists: the user's protected branches (this side of the
     * transfer) and every branch (the other side). Issue also takes its default
     * Challan Date from the protected DDL's business transaction date.
     */
    private fun loadBranches() {
        val kind = spec?.kind ?: return
        _uiState.update { it.copy(isBranchesLoading = true, branchesError = null) }
        viewModelScope.launch {
            // Own company only: a transfer between two companies' branches is
            // not a transfer, and offering one is how it gets posted by mistake.
            val protectedResult = reportRepository.getBranches(ownCompany = true)
            if (protectedResult is Resource.Error) {
                _uiState.update {
                    it.copy(
                        isBranchesLoading = false,
                        branchesError = protectedResult.message,
                        sessionExpired = it.sessionExpired || protectedResult.isUnauthorized,
                    )
                }
                return@launch
            }
            val allResult = inventoryMovementRepository.getAllBranches()
            if (allResult is Resource.Error) {
                _uiState.update {
                    it.copy(
                        isBranchesLoading = false,
                        branchesError = allResult.message,
                        sessionExpired = it.sessionExpired || allResult.isUnauthorized,
                    )
                }
                return@launch
            }

            val branchList = (protectedResult as Resource.Success).data
            val protectedOptions = branchList.branches
                .map { SelectorOption(id = it.id.toString(), label = it.name) }
            val allOptions = (allResult as Resource.Success).data
                .map { SelectorOption(id = it.id.toString(), label = it.name) }

            _uiState.update { state ->
                when (kind) {
                    InventoryFormKind.BRANCH_RECEIVE -> {
                        // Receive Branch = protected; From = Self Branch + every branch.
                        val fromOptions = listOf(SELF_BRANCH_OPTION) + allOptions
                        state.copy(
                            isBranchesLoading = false,
                            fromOptions = fromOptions,
                            toOptions = protectedOptions,
                            fromBranch = fromOptions.firstOrNull { it.id == pendingFromId }
                                ?: state.fromBranch ?: fromOptions.firstOrNull(),
                            toBranch = protectedOptions.firstOrNull { it.id == pendingToId }
                                ?: state.toBranch ?: protectedOptions.firstOrNull(),
                        )
                    }
                    else -> {
                        // Issue: From = protected; To = every branch, defaulting to
                        // the first that isn't the From side.
                        val from = protectedOptions.firstOrNull { it.id == pendingFromId }
                            ?: state.fromBranch
                            ?: protectedOptions.firstOrNull { it.id == userBranchId }
                            ?: protectedOptions.firstOrNull()
                        state.copy(
                            isBranchesLoading = false,
                            fromOptions = protectedOptions,
                            toOptions = allOptions,
                            fromBranch = from,
                            toBranch = allOptions.firstOrNull { it.id == pendingToId }
                                ?: state.toBranch
                                ?: allOptions.firstOrNull { it.id != from?.id }
                                ?: allOptions.firstOrNull(),
                            // The backend's current business date is the default
                            // Challan Date, like the web form.
                            // An issue being edited keeps its own challan date.
                            date = if (state.isEditMode) state.date
                            else branchList.transactionDate ?: state.date,
                        )
                    }
                }
            }
        }
    }

    private fun loadWarehouses() {
        viewModelScope.launch {
            val result = selectorRepository.fetch(ReportSelectorSource.WAREHOUSE)
            if (result is Resource.Success) {
                // Prepend "Not Applicable" (empty id) so the optional warehouse
                // can stay/become unset, as on the web.
                val options = listOf(SelectorOption(id = "", label = "Not Applicable")) + result.data
                _uiState.update {
                    it.copy(
                        warehouses = options,
                        selectedWarehouse = options.firstOrNull { o -> o.id == pendingWarehouseId }
                            ?: it.selectedWarehouse,
                    )
                }
            }
        }
    }

    private fun loadProjects() {
        viewModelScope.launch {
            when (val result = inventoryMovementRepository.getProjects()) {
                is Resource.Success -> _uiState.update {
                    it.copy(
                        projects = result.data,
                        selectedProject = result.data.firstOrNull { o -> o.id == pendingProjectId }
                            ?: it.selectedProject,
                    )
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        message = result.message,
                        isError = true,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    // ---- Header ----

    fun onDateChange(date: SimpleDate) = _uiState.update { it.copy(date = date) }

    fun onFromBranchSelected(option: SelectorOption) {
        // Fixed once the issue exists: it lives in the sending branch's book
        // (web WarehouseTransfer.tsx:626-636 disables the box).
        if (_uiState.value.isEditMode) return
        _uiState.update { it.copy(fromBranch = option) }
        refreshAvailableStock()
    }

    fun onToBranchSelected(option: SelectorOption) = _uiState.update { it.copy(toBranch = option) }

    fun onChallanNumberChange(value: String) = _uiState.update { it.copy(challanNumber = value) }

    fun onReceiverNameChange(value: String) = _uiState.update { it.copy(receiverName = value) }

    /** Digits only, capped at the validator's 32-character limit. */
    fun onReceiverMobileChange(value: String) =
        _uiState.update { it.copy(receiverMobile = value.filter(Char::isDigit).take(32)) }

    fun onDriverNameChange(value: String) = _uiState.update { it.copy(driverName = value) }
    fun onDriverMobileChange(value: String) = _uiState.update { it.copy(driverMobile = value) }

    fun onNoteChange(value: String) = _uiState.update { it.copy(note = value) }

    fun onWarehouseSelected(option: SelectorOption) = _uiState.update { it.copy(selectedWarehouse = option) }

    fun onProjectSelected(option: SelectorOption) = _uiState.update { it.copy(selectedProject = option) }

    fun onReceivedByChange(value: String) = _uiState.update { it.copy(receivedBy = value) }

    // ---- Line entry ----

    /** Product search that caches the full rows so a pick can read unit/rate. */
    suspend fun searchProducts(query: String): Resource<List<SelectorOption>> =
        when (val result = inventoryMovementRepository.searchProducts(query)) {
            is Resource.Success -> {
                productCache = result.data.associateBy { it.id }
                Resource.Success(
                    result.data.map { SelectorOption(id = it.id, label = it.label, sublabel = it.unit) }
                )
            }
            is Resource.Error -> result
            Resource.Loading -> Resource.Loading
        }

    fun onProductSelected(option: SelectorOption) {
        val product = productCache[option.id] ?: return
        _uiState.update { it.copy(product = product, availableStock = null) }
        refreshAvailableStock()
    }

    /**
     * Asks the issuing branch what it holds of the chosen product, so the
     * Quantity box says what there is to issue (web 67e6364f). Only the issue
     * form asks; a stale answer is dropped when the pick has moved on.
     */
    private fun refreshAvailableStock() {
        if (spec?.kind != InventoryFormKind.BRANCH_ISSUE) return
        val state = _uiState.value
        val productId = state.product?.id
        val branchId = state.fromBranch?.id
        stockJob?.cancel()
        if (productId == null || branchId.isNullOrBlank()) {
            _uiState.update { it.copy(availableStock = null) }
            return
        }
        stockJob = viewModelScope.launch {
            val result = inventoryMovementRepository.fetchAvailableStock(branchId, productId)
            if (result is Resource.Success &&
                _uiState.value.product?.id == productId &&
                _uiState.value.fromBranch?.id == branchId
            ) {
                _uiState.update { it.copy(availableStock = result.data) }
            }
        }
    }

    fun onQtyChange(value: String) = _uiState.update { it.copy(qty = value.decimalOnly()) }

    fun onDamagedQtyChange(value: String) = _uiState.update { it.copy(damagedQty = value.decimalOnly()) }

    fun onShortQtyChange(value: String) = _uiState.update { it.copy(shortQty = value.decimalOnly()) }

    fun onBuildingChange(value: String) = _uiState.update { it.copy(building = value) }

    fun onWorkItemChange(value: String) = _uiState.update { it.copy(workItem = value) }

    fun onLineNoteChange(value: String) = _uiState.update { it.copy(lineNote = value) }

    /** Adds the current entry as a pending line and clears the entry fields. */
    fun addLine() {
        val state = _uiState.value
        val product = state.product ?: return
        val qty = state.qty.toDoubleOrNull() ?: return
        if (qty <= 0) return
        _uiState.update {
            if (it.isMaterial) {
                it.copy(
                    materialLines = it.materialLines + MaterialIssueLine(
                        product = product,
                        qty = qty,
                        building = it.building.trim(),
                        workItem = it.workItem.trim(),
                        note = it.lineNote.trim(),
                    ),
                    product = null,
                    qty = "",
                    building = "",
                    workItem = "",
                    lineNote = "",
                )
            } else {
                it.copy(
                    transferLines = it.transferLines + BranchTransferLine(
                        product = product,
                        qty = qty,
                        damagedQty = it.damagedQty.toDoubleOrNull() ?: 0.0,
                        shortQty = it.shortQty.toDoubleOrNull() ?: 0.0,
                    ),
                    product = null,
                    qty = "",
                    damagedQty = "",
                    shortQty = "",
                )
            }
        }
        refreshAvailableStock()
    }

    /** Loads a pending line back into the entry (and removes it from the batch). */
    fun editLine(index: Int) {
        _uiState.update { state ->
            if (state.isMaterial) {
                val line = state.materialLines.getOrNull(index) ?: return@update state
                productCache = productCache + (line.product.id to line.product)
                state.copy(
                    product = line.product,
                    qty = line.qty.toPlainAmount(),
                    building = line.building,
                    workItem = line.workItem,
                    lineNote = line.note,
                    materialLines = state.materialLines.filterIndexed { i, _ -> i != index },
                )
            } else {
                val line = state.transferLines.getOrNull(index) ?: return@update state
                productCache = productCache + (line.product.id to line.product)
                state.copy(
                    product = line.product,
                    qty = line.qty.toPlainAmount(),
                    damagedQty = if (line.damagedQty > 0.0) line.damagedQty.toPlainAmount() else "",
                    shortQty = if (line.shortQty > 0.0) line.shortQty.toPlainAmount() else "",
                    transferLines = state.transferLines.filterIndexed { i, _ -> i != index },
                )
            }
        }
        refreshAvailableStock()
    }

    fun removeLine(index: Int) {
        _uiState.update {
            if (it.isMaterial) {
                if (index !in it.materialLines.indices) it
                else it.copy(materialLines = it.materialLines.filterIndexed { i, _ -> i != index })
            } else {
                if (index !in it.transferLines.indices) it
                else it.copy(transferLines = it.transferLines.filterIndexed { i, _ -> i != index })
            }
        }
    }

    // ---- Save ----

    fun submit() = doSubmit(allowNegative = false)

    /** "Transfer anyway" after a stock shortage: re-posts with `allow_negative`. */
    fun confirmShortage() {
        _uiState.update { it.copy(shortages = null) }
        doSubmit(allowNegative = true)
    }

    fun dismissShortage() = _uiState.update { it.copy(shortages = null) }

    private fun doSubmit(allowNegative: Boolean) {
        val currentSpec = spec ?: return
        val state = _uiState.value
        if (!state.canSave) return
        _uiState.update { it.copy(isSubmitting = true, message = null, isError = false) }
        viewModelScope.launch {
            // An edit posts to the update URL (web warehouseTransferSlice.tsx:145-147,
            // materialIssueSlice.tsx:156-158); a new voucher to the store.
            val endpoint = when {
                state.editId == null -> currentSpec.endpoint
                state.isMaterial -> "material-issue/update/${state.editId}"
                else -> "warehouse/transfer/update/${state.editId}"
            }
            if (state.isMaterial) {
                submitMaterialIssue(endpoint, state)
            } else {
                submitBranchTransfer(endpoint, state, allowNegative)
            }
        }
    }

    private suspend fun submitBranchTransfer(
        endpoint: String,
        state: InventoryMovementUiState,
        allowNegative: Boolean,
    ) {
        val toBranchId = state.toBranch?.id?.toLongOrNull()
        if (toBranchId == null) {
            _uiState.update { it.copy(isSubmitting = false, message = "Select a branch.", isError = true) }
            return
        }
        val result = inventoryMovementRepository.submitBranchTransfer(
            endpoint = endpoint,
            header = BranchTransferHeader(
                // "Self Branch" has an empty id → null from_branch_id.
                fromBranchId = state.fromBranch?.id?.toLongOrNull(),
                toBranchId = toBranchId,
                challanNumber = state.challanNumber.trim(),
                challanDate = state.date.toApi(),
                receiverName = state.receiverName.trim(),
                receiverMobile = state.receiverMobile.trim(),
                note = state.note.trim(),
                driverName = state.driverName.trim(),
                driverMobile = state.driverMobile.trim(),
            ),
            lines = state.transferLines,
            allowNegative = allowNegative,
            sourceTransferId = state.sourceTransferId,
        )
        when (result) {
            is Resource.Success -> when (val outcome = result.data) {
                is BranchTransferOutcome.Saved -> _uiState.update {
                    // The batch clears; the header selections stay for the next one.
                    it.copy(
                        isSubmitting = false,
                        message = outcome.vrNo.takeIf { vr -> vr.isNotBlank() }
                            ?.let { vr -> "Voucher: $vr" }
                            ?: outcome.message
                            ?: "Transfer saved successfully.",
                        isError = false,
                        transferLines = emptyList(),
                        product = null,
                        qty = "",
                        damagedQty = "",
                        shortQty = "",
                        // A receive is made against one issue only; the next is a fresh one.
                        sourceTransferId = null,
                        closeAfterSave = it.isEditMode,
                    )
                }
                is BranchTransferOutcome.StockShortage -> _uiState.update {
                    it.copy(isSubmitting = false, shortages = outcome.warning)
                }
            }
            is Resource.Error -> _uiState.update {
                it.copy(
                    isSubmitting = false,
                    message = result.message,
                    isError = true,
                    sessionExpired = it.sessionExpired || result.isUnauthorized,
                )
            }
            Resource.Loading -> Unit
        }
    }

    private suspend fun submitMaterialIssue(endpoint: String, state: InventoryMovementUiState) {
        val projectId = state.selectedProject?.id?.toLongOrNull()
        if (projectId == null) {
            _uiState.update { it.copy(isSubmitting = false, message = "Select a project.", isError = true) }
            return
        }
        val result = inventoryMovementRepository.submitMaterialIssue(
            endpoint = endpoint,
            issueDate = state.date.toApi(),
            fromWarehouseId = state.selectedWarehouse?.id?.toLongOrNull(),
            projectId = projectId,
            receivedBy = state.receivedBy.trim(),
            note = state.note.trim(),
            lines = state.materialLines,
        )
        when (result) {
            is Resource.Success -> _uiState.update {
                it.copy(
                    isSubmitting = false,
                    message = result.data,
                    isError = false,
                    materialLines = emptyList(),
                    product = null,
                    qty = "",
                    building = "",
                    workItem = "",
                    lineNote = "",
                    closeAfterSave = it.isEditMode,
                )
            }
            is Resource.Error -> _uiState.update {
                it.copy(
                    isSubmitting = false,
                    message = result.message,
                    isError = true,
                    sessionExpired = it.sessionExpired || result.isUnauthorized,
                )
            }
            Resource.Loading -> Unit
        }
    }

    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    private fun String.decimalOnly(): String =
        filterIndexed { i, c -> c.isDigit() || (c == '.' && !take(i).contains('.')) }

    /** "12.0" → "12", "12.5" stays — for refilling the qty fields on edit. */
    private fun Double.toPlainAmount(): String =
        if (this % 1.0 == 0.0) toLong().toString() else toString()

    companion object {
        fun provideFactory(
            context: Context,
            formKey: String,
            editId: Long? = null,
            sourceTransferId: Long? = null,
        ) = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                InventoryMovementViewModel(
                    formKey = formKey,
                    inventoryMovementRepository = ServiceLocator.provideInventoryMovementRepository(appContext),
                    reportRepository = ServiceLocator.provideReportRepository(appContext),
                    selectorRepository = ServiceLocator.provideSelectorRepository(appContext),
                    userBranchId = ServiceLocator.provideSessionManager(appContext)
                        .state.value.settings?.branchId?.toString(),
                    editId = editId,
                    sourceTransferId = sourceTransferId,
                )
            }
        }
    }
}
