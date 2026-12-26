package com.example.cashbookbd.ui.companyscheme

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.CompanySchemeSaleRepository
import com.example.cashbookbd.data.repository.InvoiceRepository
import com.example.cashbookbd.data.repository.LedgerRepository
import com.example.cashbookbd.data.repository.SchemeDueRule
import com.example.cashbookbd.data.repository.SchemeImeiConflict
import com.example.cashbookbd.data.repository.SchemeSaleInput
import com.example.cashbookbd.data.repository.SchemeSaleLine
import com.example.cashbookbd.data.repository.SchemeSaveOutcome
import com.example.cashbookbd.data.repository.StockShortageWarning
import com.example.cashbookbd.data.repository.TxnSelection
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.invoice.model.InvoiceProduct
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

/** The fixed Cash chart-of-accounts id; a scheme sale may never be on it. */
private const val CASH_ACCOUNT_ID = "17"

/** IMEIs in a serial box: spaces, new lines and commas all separate them, as on the server. */
internal fun splitSerials(value: String): List<String> =
    value.trim().split(Regex("[,\\s]+")).filter { it.isNotBlank() }

data class SchemeSaleUiState(
    /** The brand's scheme account. */
    val party: TxnSelection? = null,
    // The end buyer -- text on the invoice, not a ledger party.
    val name: String = "",
    val mobile: String = "",
    val address: String = "",
    /** Shown, not edited: Branch Setup's rule decides it, the server computes it. */
    val dueDate: SimpleDate? = null,

    // The line being entered (or edited, when [editingLine] is set).
    val selectedProduct: InvoiceProduct? = null,
    val serialNo: String = "",
    val qty: String = "",
    val price: String = "",
    val editingLine: Int? = null,

    val lines: List<SchemeSaleLine> = emptyList(),

    val receivedAmt: String = "",
    val discountAmt: String = "",
    val notes: String = "",
    val serviceCharge: String = "",
    val tdsAmount: String = "",
    val transportationAmt: String = "",

    /** Opened for editing: the invoice being rewritten (Save → Update). */
    val editingVrNo: String? = null,
    val editLoading: Boolean = false,

    val isSubmitting: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false,
    /** The voucher the last save stored: shows "View voucher" until the next entry starts. */
    val savedVoucher: com.example.cashbookbd.ui.components.VoucherRef? = null,
    /** Non-null puts the IMEI question (web CompanySchemeImeiModal). */
    val imeiConflicts: List<SchemeImeiConflict>? = null,
    /** Non-null puts the stock-shortage question. */
    val stockShortage: StockShortageWarning? = null,
    val sessionExpired: Boolean = false,
) {
    /** The lines' sum, rounded the branch's way (web branchMoney). */
    val linesTotal: Double get() = AmountFormat.branchMoney(lines.sumOf { it.amount })

    /** Lines, plus charges, less discount: the figure inside the Received / Total Amount box. */
    val invoiceTotal: Double
        get() = linesTotal +
            (serviceCharge.toDoubleOrNull() ?: 0.0) +
            (tdsAmount.toDoubleOrNull() ?: 0.0) +
            (transportationAmt.toDoubleOrNull() ?: 0.0) -
            (discountAmt.toDoubleOrNull() ?: 0.0)

    /** The entry line's own total (web: the Enter Price box's suffix). */
    val lineTotal: Double get() = (qty.toDoubleOrNull() ?: 0.0) * (price.toDoubleOrNull() ?: 0.0)

    val canAddLine: Boolean
        get() = selectedProduct != null &&
            (qty.toDoubleOrNull() ?: 0.0) > 0.0 &&
            (price.toDoubleOrNull() ?: 0.0) > 0.0

    val busy: Boolean get() = isSubmitting || editLoading

    val dirty: Boolean get() = lines.isNotEmpty() || notes.isNotBlank() || name.isNotBlank()
}

/**
 * Drives the Company Scheme sale form (web CompanySchemeSales.tsx with its
 * Company Scheme switch on): the brand's scheme account, the buyer's name,
 * mobile and address, the due date Branch Setup gives, IMEI lines, and the
 * Electronics charges -- saved through `company-scheme/sale/store` or, for an
 * invoice opened by [vrNo], `company-scheme/sale/update`.
 */
class CompanySchemeSaleViewModel(
    private val vrNo: String?,
    private val repository: CompanySchemeSaleRepository,
    private val invoiceRepository: InvoiceRepository,
    private val ledgerRepository: LedgerRepository,
    /** The day's transaction date from the stored settings (dd/MM/yyyy), the fallback for the rule's. */
    private val storedTrxDate: String?,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SchemeSaleUiState())
    val uiState: StateFlow<SchemeSaleUiState> = _uiState.asStateFlow()

    /** The invoice being rewritten (its hashed id); blank on a fresh entry. */
    private var editMtmId: String = ""

    /** Branch Setup's due rule, read once; null until it lands. */
    private var dueRule: SchemeDueRule? = null

    private var productCache: Map<String, InvoiceProduct> = emptyMap()

    /** The sale held while a question is open, so Continue sends exactly what was asked about. */
    private var held: SchemeSaleInput? = null
    private var heldAllowNegative = false
    private var heldAllowDuplicateImei = false

    init {
        viewModelScope.launch {
            (repository.dueRule() as? Resource.Success)?.data?.let { dueRule = it }
            if (!vrNo.isNullOrBlank()) {
                load(vrNo)
            } else {
                _uiState.update { it.copy(dueDate = defaultDueDate()) }
            }
        }
    }

    /**
     * Web handleCompanySchemeChange(true): the first Scheme Due Weekday strictly
     * after the LATER of the transaction date and today when a weekday is set,
     * else the transaction date plus Scheme Due Days (server
     * CompanySchemeService::defaultDueDate does the same).
     */
    private fun defaultDueDate(): SimpleDate {
        val rule = dueRule
        val trxDate = SimpleDate.fromDisplay(rule?.trxDate?.ifBlank { null } ?: storedTrxDate)
            ?: SimpleDate.fromApi(rule?.trxDate?.take(10))
            ?: SimpleDate.today()
        val today = SimpleDate.today()
        val weekday = rule?.weekday
        val byWeekday = weekday != null && weekday in 0..6
        val base = if (byWeekday && today.toApi() > trxDate.toApi()) today else trxDate
        val ahead = if (byWeekday) {
            ((7 + weekday!! - base.dayOfWeek()) % 7).let { if (it == 0) 7 else it }
        } else {
            rule?.days ?: 30
        }
        return base.plusDays(ahead)
    }

    /** 0 Sunday .. 6 Saturday, as JavaScript's getDay(). */
    private fun SimpleDate.dayOfWeek(): Int = Calendar.getInstance().run {
        clear()
        set(year, month - 1, day)
        get(Calendar.DAY_OF_WEEK) - 1
    }

    private suspend fun load(number: String) {
        _uiState.update { it.copy(editLoading = true, savedVoucher = null, message = null) }
        when (val r = repository.load(number)) {
            is Resource.Success -> {
                val e = r.data
                editMtmId = e.mtmId
                _uiState.update {
                    it.copy(
                        editLoading = false,
                        editingVrNo = number,
                        party = TxnSelection(e.partyId, e.partyName),
                        lines = e.lines,
                        receivedAmt = if (e.received != 0.0) e.received.plain() else "",
                        discountAmt = if (e.discount > 0) e.discount.plain() else "",
                        notes = e.notes,
                        serviceCharge = if (e.serviceCharge > 0) e.serviceCharge.plain() else "",
                        tdsAmount = if (e.tdsAmount > 0) e.tdsAmount.plain() else "",
                        transportationAmt = if (e.transportationAmt > 0) e.transportationAmt.plain() else "",
                        name = e.name,
                        mobile = e.mobile,
                        address = e.address,
                        dueDate = SimpleDate.fromApi(e.dueDate.take(10)) ?: SimpleDate.fromDisplay(e.dueDate),
                    )
                }
            }
            is Resource.Error -> _uiState.update {
                it.copy(
                    editLoading = false,
                    message = r.message,
                    isError = true,
                    sessionExpired = r.isUnauthorized,
                    dueDate = defaultDueDate(),
                )
            }
            Resource.Loading -> Unit
        }
    }

    // ---- Who ----

    suspend fun searchAccounts(query: String): Resource<List<LedgerDropdownItem>> =
        ledgerRepository.searchLedgers(query, acType = "3")

    fun onPartySelected(item: LedgerDropdownItem) = _uiState.update {
        it.copy(party = TxnSelection(item.id.toString(), item.name), savedVoucher = null)
    }

    fun onNameChange(v: String) = _uiState.update { it.copy(name = v) }
    fun onMobileChange(v: String) = _uiState.update { it.copy(mobile = v) }
    fun onAddressChange(v: String) = _uiState.update { it.copy(address = v) }

    // ---- Lines ----

    suspend fun searchProducts(query: String): Resource<List<SelectorOption>> =
        when (val result = invoiceRepository.searchProducts(query)) {
            is Resource.Success -> {
                productCache = result.data.associateBy { it.id }
                Resource.Success(result.data.map { SelectorOption(id = it.id, label = it.dropdownLabel, sublabel = it.unit) })
            }
            is Resource.Error -> result
            Resource.Loading -> Resource.Loading
        }

    /** Web productSelectHandler: the product's sale price (label_4) fills Enter Price. */
    fun onProductSelected(option: SelectorOption) {
        val product = productCache[option.id] ?: return
        _uiState.update {
            it.copy(
                selectedProduct = product,
                price = product.salesPrice?.takeIf { p -> p > 0 }?.plain() ?: it.price,
            )
        }
    }

    /** Web handleProductSerialNumberChange: the quantity follows the IMEIs typed. */
    fun onSerialNoChange(v: String) = _uiState.update {
        val count = splitSerials(v).size
        it.copy(serialNo = v, qty = if (count > 0) count.toString() else "")
    }

    fun onQtyChange(v: String) = _uiState.update { it.copy(qty = v.decimalOnly()) }
    fun onPriceChange(v: String) = _uiState.update { it.copy(price = v.decimalOnly()) }

    /** Add New, or Update when a line was opened for editing (web addProduct / editProduct). */
    fun addOrUpdateLine() {
        val s = _uiState.value
        val product = s.selectedProduct ?: return
        val qty = s.qty.toDoubleOrNull()?.takeIf { it > 0 } ?: return
        val price = s.price.toDoubleOrNull()?.takeIf { it > 0 } ?: return
        val editing = s.editingLine
        _uiState.update {
            val old = editing?.let { i -> it.lines.getOrNull(i) }
            val line = SchemeSaleLine(
                product = product,
                qty = qty,
                price = price,
                serialNo = it.serialNo,
                // A line loaded for editing keeps its warehouse and snapshot.
                warehouseId = old?.takeIf { o -> o.product.id == product.id }?.warehouseId.orEmpty(),
                snapshot = old?.takeIf { o -> o.product.id == product.id }?.snapshot,
            )
            it.copy(
                lines = if (old != null) it.lines.mapIndexed { i, l -> if (i == editing) line else l } else it.lines + line,
                selectedProduct = null,
                serialNo = "",
                qty = "",
                price = "",
                editingLine = null,
                message = null,
                savedVoucher = null,
            )
        }
    }

    /** Web editProductItem: the line goes back into the entry boxes. */
    fun editLine(index: Int) = _uiState.update {
        val line = it.lines.getOrNull(index) ?: return@update it
        productCache = productCache + (line.product.id to line.product)
        it.copy(
            selectedProduct = line.product,
            serialNo = line.serialNo,
            qty = line.qty.plain(),
            price = line.price.plain(),
            editingLine = index,
        )
    }

    fun removeLine(index: Int) = _uiState.update {
        val editing = it.editingLine
        if (index !in it.lines.indices) it
        else it.copy(
            lines = it.lines.filterIndexed { i, _ -> i != index },
            editingLine = when {
                editing == null || editing == index -> null
                editing > index -> editing - 1
                else -> editing
            },
            // The line being edited went: its entry boxes go with it.
            selectedProduct = if (editing == index) null else it.selectedProduct,
            serialNo = if (editing == index) "" else it.serialNo,
            qty = if (editing == index) "" else it.qty,
            price = if (editing == index) "" else it.price,
        )
    }

    // ---- Money ----

    fun onReceivedChange(v: String) = _uiState.update { it.copy(receivedAmt = v.decimalOnly()) }
    fun onDiscountChange(v: String) = _uiState.update { it.copy(discountAmt = v.decimalOnly()) }
    fun onNotesChange(v: String) = _uiState.update { it.copy(notes = v) }
    fun onServiceChargeChange(v: String) = _uiState.update { it.copy(serviceCharge = v.decimalOnly()) }
    fun onTdsChange(v: String) = _uiState.update { it.copy(tdsAmount = v.decimalOnly()) }
    fun onTransportationChange(v: String) = _uiState.update { it.copy(transportationAmt = v.decimalOnly()) }

    // ---- Save ----

    /** The web's checks, in its order (validateForm, then companySchemeProblem). */
    private fun problem(s: SchemeSaleUiState): String? = when {
        s.party == null || s.party.id.isBlank() -> "Please select an account."
        (s.discountAmt.toDoubleOrNull() ?: 0.0) < 0 -> "Discount amount must be 0 or greater."
        s.lines.isEmpty() -> if (s.editingVrNo != null) "Please add products information!" else "Please add some products."
        s.party?.id == CASH_ACCOUNT_ID ->"Select the brand's scheme account, not Cash."
        s.name.isBlank() || s.mobile.isBlank() -> "Enter the buyer's name and mobile number."
        s.lines.any { splitSerials(it.serialNo).isEmpty() } -> "Every line of a Company Scheme sale needs its IMEI / serial number."
        else -> null
    }

    fun submit() {
        val s = _uiState.value
        if (s.busy) return
        problem(s)?.let { msg ->
            _uiState.update { it.copy(message = msg, isError = true) }
            return
        }
        val input = SchemeSaleInput(
            mtmId = editMtmId,
            party = s.party!!,
            lines = s.lines,
            receivedAmt = s.receivedAmt,
            discountAmt = s.discountAmt,
            serviceCharge = s.serviceCharge,
            tdsAmount = s.tdsAmount,
            transportationAmt = s.transportationAmt,
            notes = s.notes,
            name = s.name,
            mobile = s.mobile,
            address = s.address,
        )
        send(input, allowNegative = false, allowDuplicateImei = false)
    }

    /** Continue on the IMEI question: the held sale again, with allow_duplicate_imei (and any earlier answer). */
    fun confirmImei() {
        val input = held ?: return
        _uiState.update { it.copy(imeiConflicts = null) }
        send(input, allowNegative = heldAllowNegative, allowDuplicateImei = true)
    }

    /** Continue on the stock question: the held sale again, with allow_negative (and any earlier answer). */
    fun confirmShortage() {
        val input = held ?: return
        _uiState.update { it.copy(stockShortage = null) }
        send(input, allowNegative = true, allowDuplicateImei = heldAllowDuplicateImei)
    }

    fun dismissQuestion() {
        held = null
        _uiState.update { it.copy(imeiConflicts = null, stockShortage = null) }
    }

    private fun send(input: SchemeSaleInput, allowNegative: Boolean, allowDuplicateImei: Boolean) {
        _uiState.update { it.copy(isSubmitting = true, message = null, isError = false, savedVoucher = null) }
        viewModelScope.launch {
            when (val r = repository.save(input, allowNegative, allowDuplicateImei)) {
                is Resource.Success -> when (val outcome = r.data) {
                    is SchemeSaveOutcome.ImeiQuestion -> {
                        held = input
                        heldAllowNegative = allowNegative
                        heldAllowDuplicateImei = allowDuplicateImei
                        _uiState.update { it.copy(isSubmitting = false, imeiConflicts = outcome.conflicts) }
                    }
                    is SchemeSaveOutcome.StockQuestion -> {
                        held = input
                        heldAllowNegative = allowNegative
                        heldAllowDuplicateImei = allowDuplicateImei
                        _uiState.update { it.copy(isSubmitting = false, stockShortage = outcome.warning) }
                    }
                    is SchemeSaveOutcome.Saved -> {
                        held = null
                        editMtmId = ""
                        // Scheme sales come one after another: a fresh form, with a fresh due date.
                        _uiState.value = SchemeSaleUiState(
                            dueDate = defaultDueDate(),
                            message = outcome.message,
                            isError = false,
                            savedVoucher = outcome.vrNo.ifBlank { null }?.let { com.example.cashbookbd.ui.components.VoucherRef(it, outcome.voucherId) },
                        )
                    }
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        message = r.message,
                        isError = true,
                        sessionExpired = it.sessionExpired || r.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    /** Web resetProducts: everything goes; the due date starts again from the rule. */
    fun reset() {
        if (_uiState.value.busy) return
        editMtmId = ""
        held = null
        _uiState.value = SchemeSaleUiState(dueDate = defaultDueDate())
    }

    fun onMessageShown() = _uiState.update { it.copy(message = null) }
    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    private fun Double.plain(): String = if (this % 1.0 == 0.0) toLong().toString() else toString()

    private fun String.decimalOnly(): String =
        filterIndexed { i, c -> c.isDigit() || (c == '.' && !take(i).contains('.')) }

    companion object {
        fun provideFactory(context: Context, vrNo: String?) = viewModelFactory {
            initializer {
                val app = context.applicationContext
                CompanySchemeSaleViewModel(
                    vrNo = vrNo,
                    repository = CompanySchemeSaleRepository(ServiceLocator.provideWebApi(app)),
                    invoiceRepository = ServiceLocator.provideInvoiceRepository(app),
                    ledgerRepository = ServiceLocator.provideLedgerRepository(app),
                    storedTrxDate = ServiceLocator.provideSessionManager(app).state.value.settings?.transactionDate,
                )
            }
        }
    }
}
