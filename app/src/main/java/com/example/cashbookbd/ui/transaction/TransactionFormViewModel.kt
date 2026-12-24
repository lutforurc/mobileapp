package com.example.cashbookbd.ui.transaction

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.repository.LedgerRepository
import com.example.cashbookbd.data.repository.SelectorRepository
import com.example.cashbookbd.data.repository.TransactionRepository
import com.example.cashbookbd.data.repository.TxnSelection
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.VoucherEdit
import com.example.cashbookbd.navigation.VoucherEditTarget
import com.example.cashbookbd.report.ReportSelectorSource
import com.example.cashbookbd.transaction.TransactionForms
import com.example.cashbookbd.transaction.TxnPicker
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.reports.model.SelectorOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Drives a single transaction entry form (resolved from [txnKey]). Collects the
 * account selections, amount and remarks, and submits via [TransactionRepository];
 * loads the bank-account dropdown when the form needs one.
 */
class TransactionFormViewModel(
    txnKey: String,
    private val transactionRepository: TransactionRepository,
    private val ledgerRepository: LedgerRepository,
    private val selectorRepository: SelectorRepository,
    private val webApi: com.example.cashbookbd.data.remote.WebApi? = null,
    /** The session settings — read for the branch's Tiles trade signal. */
    private val settings: com.example.cashbookbd.session.Settings? = null,
    /** The order search for the bank forms' "Select Order (Optional)". */
    private val invoiceRepository: com.example.cashbookbd.data.repository.InvoiceRepository? = null,
) : ViewModel() {

    private val spec = TransactionForms.byKey(txnKey)

    /** Product-tracking context — the bank forms mirror the web's field. */
    private val trackedContext: String? = when (spec?.kind) {
        com.example.cashbookbd.transaction.TxnKind.BANK_RECEIVED -> "received"
        com.example.cashbookbd.transaction.TxnKind.BANK_PAYMENT -> "payment"
        else -> null
    }

    private val _uiState = MutableStateFlow(
        TransactionFormUiState(
            title = spec?.title ?: "Transaction",
            isSupported = spec != null,
            fields = spec?.fields.orEmpty(),
            remarksLabel = spec?.remarksLabel ?: "Remarks",
            amountLabel = spec?.amountLabel ?: "Amount (Tk.)",
            showManualVoucherNo = spec?.manualVoucherNo == true,
            showInstallment = spec?.kind == com.example.cashbookbd.transaction.TxnKind.EMPLOYEE_LOAN,
            isBankBatch = trackedContext != null,
            batchTotalLabel = if (trackedContext == "received") "Received Total" else "Payment Total",
        )
    )
    val uiState: StateFlow<TransactionFormUiState> = _uiState.asStateFlow()

    init {
        if (spec?.fields?.any { it.picker == TxnPicker.BANK } == true) loadBankAccounts()
        // With no party picked yet, the every-party products come back.
        if (trackedContext != null) loadTrackedProducts(coa4Id = null)
        // A Tiles and Sanitary branch gets its own Bank screen, both Received
        // and Payment now (web 2e55deb1; the corner reads the current branch's flag).
        val api = webApi
        viewModelScope.launch {
            // Branch Setup -> Forms Setup first: Elegant is the tiles screen,
            // Standard the generic one; Automatic asks the branch (web
            // BankReceivedIndex.tsx:30-44, BankPaymentIndex.tsx:33-41).
            val preferred = bankPreferredVariant()
            if (trackedContext != null && preferred == "tiles") {
                _uiState.update { it.copy(isTiles = true) }
            } else if (trackedContext != null && preferred.isEmpty() && api != null) {
                val branch = com.example.cashbookbd.ui.invoice.CurrentBranchCache.load(api)
                if (com.example.cashbookbd.ui.invoice.TilesBranch.isTiles(settings, branch)) {
                    _uiState.update { it.copy(isTiles = true) }
                }
            }
            // The order box: the generic bank screen on a Trading branch only
            // (web useOrderFieldEnabled.ts branchUsesOrderField); the tiles
            // screens have none.
            if (trackedContext != null && !_uiState.value.isTiles && branchUsesOrderField()) {
                _uiState.update { it.copy(showOrder = true) }
            }
            // Opened from a report's Edit (after the Tiles question, which
            // decides whether the voucher's discount shows).
            val target = when (spec?.kind) {
                com.example.cashbookbd.transaction.TxnKind.BANK_RECEIVED -> VoucherEditTarget.BANK_RECEIVED
                com.example.cashbookbd.transaction.TxnKind.BANK_PAYMENT -> VoucherEditTarget.BANK_PAYMENT
                com.example.cashbookbd.transaction.TxnKind.EMPLOYEE_LOAN -> VoucherEditTarget.EMPLOYEE_LOAN
                com.example.cashbookbd.transaction.TxnKind.JOURNAL -> VoucherEditTarget.JOURNAL
                else -> null
            }
            if (target == VoucherEditTarget.JOURNAL) {
                // A journal edits by its id (web Journal.tsx:58-63), handed over with the number.
                val handedId = VoucherEdit.takeId(target)
                VoucherEdit.take(target)?.let { loadJournalForEdit(it, handedId) }
            } else {
                target?.let { VoucherEdit.take(it) }?.let { loadForEdit(it) }
            }
        }
    }

    /** The Forms Setup choice for this bank screen: "tiles", "general" or "" (Automatic). */
    private fun bankPreferredVariant(): String {
        val received = when (spec?.kind) {
            com.example.cashbookbd.transaction.TxnKind.BANK_RECEIVED -> true
            com.example.cashbookbd.transaction.TxnKind.BANK_PAYMENT -> false
            else -> return ""
        }
        val mode = if (received) settings?.receivedEntryMode else settings?.paymentEntryMode
        if (mode == "unified") return ""
        val choice = if (received) settings?.formVariantBankReceived else settings?.formVariantBankPayment
        return choice.orEmpty().takeIf { it == "tiles" || it == "general" }.orEmpty()
    }

    /**
     * web branchUsesOrderField: not head office (business type 1 or branch
     * type 1), not a real-estate project branch (business type 9), and a
     * Trading inventory system (4).
     */
    private fun branchUsesOrderField(): Boolean {
        val s = settings ?: return false
        if (s.businessTypeId == 1 || s.branchTypesId == 1 || s.businessTypeId == 9) return false
        return s.inventorySystemId == 4
    }

    // ---- Bank "Select Order (Optional)" (web BankReceived.tsx:185-230) ----

    /** Last order search results, so a picked option maps back to its full row. */
    private var orderCache: Map<String, com.example.cashbookbd.ui.invoice.model.OrderOption> = emptyMap()

    /**
     * Received answers to a sale order (2), payment to a purchase (1) or stock
     * (3) order (web BankReceived.tsx:690, BankPayment.tsx:675).
     */
    suspend fun searchOrders(query: String): Resource<List<SelectorOption>> {
        val repo = invoiceRepository ?: return Resource.Success(emptyList())
        return when (
            val result = repo.searchOrders(query, orderType = if (trackedContext == "received") "2" else "1,3")
        ) {
            is Resource.Success -> {
                orderCache = result.data.associateBy { it.id }
                Resource.Success(
                    result.data.map { SelectorOption(id = it.id, label = it.orderNumber, sublabel = it.customerName) }
                )
            }
            is Resource.Error -> result
            Resource.Loading -> Resource.Loading
        }
    }

    /**
     * Picking an order also says who the money is for: the account fills with
     * the order's party, by id, or by an exact name match (web resolveOrderParty).
     */
    fun onOrderSelected(option: SelectorOption) {
        val order = orderCache[option.id] ?: return
        _uiState.update { it.copy(order = order) }
        val partyId = order.partyId.trim()
        if (partyId.isNotBlank()) {
            onFieldSelected("account", TxnSelection(partyId, order.customerName))
            return
        }
        val wanted = order.customerName.trim()
        if (wanted.isEmpty()) return
        viewModelScope.launch {
            val result = ledgerRepository.searchLedgers(wanted)
            if (result is Resource.Success) {
                result.data.firstOrNull { it.name.trim().equals(wanted, ignoreCase = true) }
                    ?.let { onFieldSelected("account", TxnSelection(it.id.toString(), it.name)) }
            }
        }
    }

    /** Clearing the order leaves the account alone: it may have been chosen on purpose. */
    fun onOrderCleared() = _uiState.update { it.copy(order = null) }

    /**
     * A fresh bank voucher that answers to an order: the repository's body
     * plus the voucher-level `purchaseOrderNumber` (web BankReceived.tsx:526-535),
     * read back the same way (the voucher text at data.data).
     */
    private suspend fun postNewBankVoucherWithOrder(
        received: Boolean,
        endpoint: String,
        bank: TxnSelection,
        lines: List<com.example.cashbookbd.data.repository.CashVoucherLine>,
        orderId: String,
    ): Resource<String> {
        val api = webApi ?: return Resource.Error("Something went wrong. Please try again.")
        val tempId = System.currentTimeMillis()
        val body = com.google.gson.JsonObject().apply {
            addProperty("mtmId", "")
            addProperty(if (received) "bankReceivedAccount" else "bankPaymentAccount", bank.id)
            addProperty(if (received) "bankReceivedAccountName" else "bankPaymentAccountName", bank.name)
            add("transactions", com.google.gson.JsonArray().apply {
                lines.forEachIndexed { index, line ->
                    add(com.google.gson.JsonObject().apply {
                        addProperty("id", tempId + index)
                        addProperty("mtmId", "")
                        addProperty("account", line.account.id)
                        addProperty("accountName", line.account.name)
                        addProperty("remarks", line.remarks)
                        addProperty("amount", line.amount)
                        line.trackedProductId.toLongOrNull()?.let { addProperty("trackedProductId", it) }
                    })
                }
            })
            addProperty("purchaseOrderNumber", orderId)
        }
        return when (val r = api.post(endpoint, body)) {
            is Resource.Success -> {
                val voucher = r.data.get("data")?.takeIf { it.isJsonObject }?.asJsonObject?.get("data")?.let { d ->
                    when {
                        d.isJsonPrimitive -> d.asString
                        d.isJsonArray && d.asJsonArray.size() > 0 -> d.asJsonArray[0].takeIf { it.isJsonPrimitive }?.asString
                        else -> null
                    }
                }
                val message = r.data.jStr("message").takeIf { it.isNotBlank() && it.toDoubleOrNull() == null }
                Resource.Success(voucher ?: message ?: "Transaction saved successfully.")
            }
            is Resource.Error -> r
            Resource.Loading -> Resource.Error("Something went wrong. Please try again.")
        }
    }

    /** The bank voucher / loan being rewritten; null on a fresh entry. */
    private var bankEdit: com.example.cashbookbd.data.repository.BankVoucherEdit? = null
    private var loanEdit: com.example.cashbookbd.data.repository.EmployeeLoanEdit? = null

    /** Loads [vrNo] into the form; Save then rewrites it in place. */
    private suspend fun loadForEdit(vrNo: String) {
        _uiState.update { it.copy(editLoading = true, savedVoucherNo = null) }
        if (spec?.kind == com.example.cashbookbd.transaction.TxnKind.EMPLOYEE_LOAN) {
            when (val r = transactionRepository.loadEmployeeLoan(vrNo)) {
                is Resource.Success -> {
                    val loan = r.data
                    loanEdit = loan
                    _uiState.update {
                        it.copy(
                            editLoading = false,
                            editingVrNo = loan.vrNo.ifBlank { vrNo },
                            selections = it.selections + ("account" to loan.employee),
                            remarks = loan.remarks,
                            amount = loan.amount.plain(),
                            manualVoucherNo = loan.manualVoucherNo,
                            installment = if (loan.installment > 0) loan.installment.plain() else "",
                        )
                    }
                }
                is Resource.Error -> _uiState.update {
                    it.copy(editLoading = false, message = r.message, isError = true, sessionExpired = r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
            return
        }
        val received = spec?.kind == com.example.cashbookbd.transaction.TxnKind.BANK_RECEIVED
        when (val r = transactionRepository.loadBankVoucher(received, vrNo)) {
            is Resource.Success -> {
                val v = r.data
                bankEdit = v
                _uiState.update {
                    it.copy(
                        editLoading = false,
                        editingVrNo = vrNo,
                        selections = v.bank?.let { b -> mapOf("bank" to b) } ?: it.selections,
                        lines = v.lines,
                        // The order it answers to stays on it (web BankReceived.tsx:323-324).
                        order = v.orderNumber.takeIf { o -> it.showOrder && o.isNotBlank() }?.let { o ->
                            com.example.cashbookbd.ui.invoice.model.OrderOption(
                                id = o, orderNumber = o, customerName = "",
                                productName = "", rate = null, remainingQty = null,
                            )
                        },
                        discount = if (it.isTiles && v.discount > 0) v.discount.plain() else "",
                        instrumentNo = if (it.isTiles) v.manualVoucherNo else "",
                    )
                }
            }
            is Resource.Error -> _uiState.update {
                it.copy(editLoading = false, message = r.message, isError = true, sessionExpired = r.isUnauthorized)
            }
            Resource.Loading -> Unit
        }
    }

    /** The journal being rewritten (its `main_trx_master` id); null on a fresh entry. */
    private var journalEditId: Long? = null

    /**
     * Loads a journal for edit (web Journal.tsx:66-101): by the id the report
     * row handed over, else the id the voucher lookup names for [vrNo].
     */
    private suspend fun loadJournalForEdit(vrNo: String, handedId: Long?) {
        val api = webApi ?: return
        _uiState.update { it.copy(editLoading = true, savedVoucherNo = null) }
        val id = handedId?.takeIf { it > 0 } ?: run {
            val body = com.google.gson.JsonObject().apply { addProperty("voucher_no", vrNo) }
            (api.post("electronics/sales/invoice-print", body) as? Resource.Success)
                ?.data?.jPayload()?.jStr("id")?.toLongOrNull()
        }
        if (id == null || id <= 0) {
            _uiState.update {
                it.copy(editLoading = false, message = "Open this journal from the Ledger to edit it.", isError = true)
            }
            return
        }
        when (val r = api.get("accounts/journal/edit/$id")) {
            is Resource.Success -> {
                val d = r.data.jPayload()
                val payer = d.jStr("payer_code")
                val receiver = d.jStr("receiver_code")
                if (payer.isBlank() || receiver.isBlank()) {
                    _uiState.update { it.copy(editLoading = false, message = "Could not load the journal.", isError = true) }
                    return
                }
                journalEditId = id
                val amount = d.jNum("amount")
                _uiState.update {
                    it.copy(
                        editLoading = false,
                        editingVrNo = d.jStr("vr_no").ifBlank { vrNo },
                        selections = mapOf(
                            "payer" to TxnSelection(payer, d.jStr("payer_label").ifBlank { payer }),
                            "receiver" to TxnSelection(receiver, d.jStr("receiver_label").ifBlank { receiver }),
                        ),
                        amount = amount.plain(),
                        remarks = d.jStr("note"),
                    )
                }
            }
            is Resource.Error -> _uiState.update {
                it.copy(editLoading = false, message = r.message, isError = true, sessionExpired = r.isUnauthorized)
            }
            Resource.Loading -> Unit
        }
    }

    /** accounts/journal/update/{id}: the web's payload (Journal.tsx:180-195). */
    private suspend fun updateJournal(id: Long, state: TransactionFormUiState): Resource<String> {
        val api = webApi ?: return Resource.Error("Something went wrong. Please try again.")
        val body = com.google.gson.JsonObject().apply {
            addProperty("payer_code", state.selections.getValue("payer").id)
            addProperty("receiver_code", state.selections.getValue("receiver").id)
            addProperty("amount", state.amount.toDoubleOrNull() ?: 0.0)
            addProperty("note", state.remarks.trim())
        }
        return when (val r = api.post("accounts/journal/update/$id", body)) {
            is Resource.Success -> Resource.Success(
                r.data.jStr("message").ifBlank { "Journal updated successfully." }
            )
            is Resource.Error -> r
            Resource.Loading -> Resource.Error("Something went wrong. Please try again.")
        }
    }

    private fun Double.plain(): String = if (this % 1.0 == 0.0) toLong().toString() else toString()

    /** Tiles: the party's balance with its sign; pre-fills Amount only when owing. */
    private fun loadPreviousBalance(accountId: String) {
        val api = webApi ?: return
        viewModelScope.launch {
            val r = api.get("trading/cash/received/previous-balance", mapOf("account" to accountId, "allow_negative" to "1"))
            val balance = (r as? Resource.Success)?.data?.let { body ->
                body.get("data")?.takeIf { it.isJsonObject }?.asJsonObject?.let { d ->
                    (d.get("data")?.takeIf { it.isJsonObject }?.asJsonObject ?: d).get("balance")
                }?.takeIf { it.isJsonPrimitive }?.asString?.toDoubleOrNull()
            } ?: 0.0
            _uiState.update {
                if (it.selections["account"]?.id != accountId) it
                else it.copy(
                    previousBalance = balance,
                    amount = if (balance > 0) (if (balance % 1.0 == 0.0) balance.toLong().toString() else balance.toString()) else "",
                )
            }
        }
    }

    fun onDiscountChange(value: String) = _uiState.update {
        it.copy(discount = value.filterIndexed { i, c -> c.isDigit() || (c == '.' && !value.take(i).contains('.')) })
    }

    fun onInstrumentNoChange(value: String) = _uiState.update { it.copy(instrumentNo = value) }

    /**
     * The party-scoped tracked products, like the web's useTrackedProducts:
     * refetched for the picked transaction account; an empty answer hides the
     * dropdown. A stale selection no longer in the list is dropped.
     */
    private fun loadTrackedProducts(coa4Id: String?) {
        val context = trackedContext ?: return
        viewModelScope.launch {
            val products = transactionRepository.fetchTrackedProducts(context, coa4Id)
                .map { (id, name) -> SelectorOption(id, name) }
            _uiState.update { state ->
                val stillValid = state.trackedProduct?.let { sel -> products.any { it.id == sel.id } } == true
                state.copy(
                    trackedProducts = products,
                    trackedProduct = if (stillValid) state.trackedProduct else null,
                )
            }
        }
    }

    fun onTrackedProductSelected(option: SelectorOption) {
        _uiState.update { it.copy(trackedProduct = option) }
    }

    // ---- Bank multi-row batch (the web's Add New table) --------------------

    /** Adds the typed row to the batch; the bank account stays put. */
    fun addLine() {
        val state = _uiState.value
        val account = state.selections["account"] ?: return
        val amount = state.amount.toDoubleOrNull() ?: return
        if (amount <= 0) return
        _uiState.update {
            it.copy(
                lines = it.lines + com.example.cashbookbd.data.repository.CashVoucherLine(
                    account = account,
                    remarks = it.remarks.trim(),
                    amount = amount,
                    trackedProductId = it.trackedProduct?.id.orEmpty(),
                    trackedProductName = it.trackedProduct?.label.orEmpty(),
                ),
                // The web clears the whole in-form row after Add — account,
                // remarks, amount and the picked product; the bank stays.
                selections = it.selections - "account",
                remarks = "",
                amount = "",
                trackedProduct = null,
            )
        }
        // Back to the every-party product list for the next row.
        if (trackedContext != null) loadTrackedProducts(coa4Id = null)
    }

    /** Loads a pending row back into the form (and removes it from the batch). */
    fun editLine(index: Int) {
        _uiState.update { state ->
            val line = state.lines.getOrNull(index) ?: return@update state
            state.copy(
                selections = state.selections + ("account" to line.account),
                remarks = line.remarks,
                amount = if (line.amount % 1.0 == 0.0) {
                    line.amount.toLong().toString()
                } else {
                    line.amount.toString()
                },
                trackedProduct = line.trackedProductId.takeIf { it.isNotBlank() }
                    ?.let { SelectorOption(id = it, label = line.trackedProductName) },
                lines = state.lines.filterIndexed { i, _ -> i != index },
            )
        }
        // The loaded row's party scopes the product list again.
        if (trackedContext != null) {
            loadTrackedProducts(coa4Id = _uiState.value.selections["account"]?.id)
        }
    }

    fun removeLine(index: Int) {
        _uiState.update {
            if (index !in it.lines.indices) it
            else it.copy(lines = it.lines.filterIndexed { i, _ -> i != index })
        }
    }

    private fun loadBankAccounts() {
        _uiState.update { it.copy(isBankLoading = true, bankError = null) }
        viewModelScope.launch {
            when (val result = transactionRepository.fetchBankAccounts()) {
                is Resource.Success -> _uiState.update {
                    it.copy(isBankLoading = false, bankAccounts = result.data)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isBankLoading = false,
                        bankError = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onFieldSelected(key: String, selection: TxnSelection) {
        val accountChanged = key == "account" &&
            _uiState.value.selections[key]?.id != selection.id
        _uiState.update { it.copy(selections = it.selections + (key to selection)) }
        // A new party means a new product list — the web clears the picked
        // product on an account change (isSameAccount) and refetches.
        if (accountChanged && trackedContext != null) {
            _uiState.update { it.copy(trackedProduct = null) }
            loadTrackedProducts(coa4Id = selection.id)
        }
        if (key == "account" && _uiState.value.isTiles) loadPreviousBalance(selection.id)
    }

    fun onAmountChange(value: String) {
        // Keep digits and a single decimal point only.
        val cleaned = value.filterIndexed { i, c -> c.isDigit() || (c == '.' && !value.take(i).contains('.')) }
        _uiState.update { it.copy(amount = cleaned) }
    }

    fun onRemarksChange(value: String) {
        _uiState.update { it.copy(remarks = value) }
    }

    fun onInstallmentChange(value: String) {
        // Digits and one decimal point: never negative.
        val cleaned = value.filterIndexed { i, c -> c.isDigit() || (c == '.' && !value.take(i).contains('.')) }
        _uiState.update { it.copy(installment = cleaned) }
    }

    fun onManualVoucherNoChange(value: String) {
        _uiState.update { it.copy(manualVoucherNo = value) }
    }

    suspend fun searchLedgers(query: String): Resource<List<LedgerDropdownItem>> =
        ledgerRepository.searchLedgers(query)

    suspend fun searchEmployees(query: String): Resource<List<SelectorOption>> =
        selectorRepository.fetch(source = ReportSelectorSource.EMPLOYEE, query = query)

    fun submit() {
        val currentSpec = spec ?: return
        val state = _uiState.value
        if (!state.canSubmit) return

        _uiState.update { it.copy(isSubmitting = true, message = null, isError = false, savedVoucherNo = null) }
        viewModelScope.launch {
            val loan = loanEdit
            val journalId = journalEditId
            val result = if (journalId != null) {
                updateJournal(journalId, state)
            } else if (state.isBankBatch) {
                // The order box's value, sent on every save from it, empty included:
                // an absent order is how an update takes one off (web BankReceived.tsx:606-609).
                val orderId = if (state.showOrder) state.order?.id.orEmpty() else null
                val edit = bankEdit
                if (edit == null && !orderId.isNullOrBlank()) {
                    postNewBankVoucherWithOrder(
                        received = currentSpec.kind == com.example.cashbookbd.transaction.TxnKind.BANK_RECEIVED,
                        endpoint = currentSpec.endpoint,
                        bank = state.selections.getValue("bank"),
                        lines = state.lines,
                        orderId = orderId,
                    )
                } else {
                    transactionRepository.submitBankVoucher(
                        spec = currentSpec,
                        bank = state.selections.getValue("bank"),
                        lines = state.lines,
                        tilesDiscount = if (state.isTiles) state.discount.toDoubleOrNull() ?: 0.0 else null,
                        tilesInstrumentNo = if (state.isTiles) state.instrumentNo else null,
                        edit = if (orderId != null) edit?.copy(orderNumber = orderId) else edit,
                    )
                }
            } else if (loan != null) {
                transactionRepository.updateEmployeeLoan(
                    loan = loan,
                    employee = state.selections.getValue("account"),
                    remarks = state.remarks.trim(),
                    amount = state.amount.toDoubleOrNull() ?: 0.0,
                    manualVoucherNo = state.manualVoucherNo.trim(),
                    installment = state.installment.toDoubleOrNull() ?: 0.0,
                )
            } else {
                transactionRepository.submit(
                    spec = currentSpec,
                    selections = state.selections,
                    amount = state.amount.toDoubleOrNull() ?: 0.0,
                    remarks = state.remarks.trim(),
                    trackedProductId = state.trackedProduct?.id.orEmpty(),
                    manualVoucherNo = state.manualVoucherNo.trim(),
                    installment = state.installment.toDoubleOrNull() ?: 0.0,
                )
            }
            if (result is Resource.Success) {
                // An update ends the edit; the next save is a fresh voucher.
                bankEdit = null
                loanEdit = null
                journalEditId = null
            }
            when (result) {
                is Resource.Success -> _uiState.update {
                    // Clear the form for the next entry on success. The bank
                    // batch keeps the bank account, like the web.
                    it.copy(
                        editingVrNo = null,
                        isSubmitting = false,
                        message = result.data,
                        isError = false,
                        // The voucher just written, for the View voucher popup.
                        // An Employee Loan is a voucher too: its reply names it ("Vr. No. X").
                        savedVoucherNo = com.example.cashbookbd.data.repository.savedVoucherNo(result.data),
                        selections = if (it.isBankBatch) {
                            it.selections.filterKeys { k -> k == "bank" }
                        } else {
                            emptyMap()
                        },
                        amount = "",
                        remarks = "",
                        manualVoucherNo = "",
                        installment = "",
                        previousBalance = 0.0,
                        discount = "",
                        instrumentNo = "",
                        trackedProduct = null,
                        order = null,
                        lines = emptyList(),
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
    }

    fun onMessageShown() {
        _uiState.update { it.copy(message = null) }
    }

    fun onSessionExpiredHandled() {
        _uiState.update { it.copy(sessionExpired = false) }
    }

    companion object {
        fun provideFactory(context: Context, txnKey: String) = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                TransactionFormViewModel(
                    txnKey = txnKey,
                    transactionRepository = ServiceLocator.provideTransactionRepository(appContext),
                    ledgerRepository = ServiceLocator.provideLedgerRepository(appContext),
                    selectorRepository = ServiceLocator.provideSelectorRepository(appContext),
                    webApi = ServiceLocator.provideWebApi(appContext),
                    settings = ServiceLocator.provideSessionManager(appContext).state.value.settings,
                    invoiceRepository = ServiceLocator.provideInvoiceRepository(appContext),
                )
            }
        }
    }
}
