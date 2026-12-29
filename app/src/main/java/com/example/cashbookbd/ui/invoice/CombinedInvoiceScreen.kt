package com.example.cashbookbd.ui.invoice

import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.components.UnsavedChangesGuard
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.AppFontWeight
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.repository.InvoiceRepository
import com.example.cashbookbd.data.repository.LedgerRepository
import com.example.cashbookbd.data.repository.TransactionRepository
import com.example.cashbookbd.data.repository.TxnSelection
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.session.SessionManager
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.FormBarFigure
import com.example.cashbookbd.ui.components.FormBottomBar
import com.example.cashbookbd.ui.components.FormHeroFigure
import com.example.cashbookbd.ui.components.FormMessage
import com.example.cashbookbd.ui.components.HeroSheet
import androidx.compose.ui.text.input.ImeAction
import com.example.cashbookbd.ui.components.TutorialScreens
import com.example.cashbookbd.ui.components.TutorialVideoLink
import com.example.cashbookbd.ui.components.SearchableLedgerDropdown
import com.example.cashbookbd.ui.components.SearchableSelectDropdown
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.invoice.model.CombinedLine
import com.example.cashbookbd.ui.invoice.model.InvoiceProduct
import com.example.cashbookbd.ui.invoice.model.OrderOption
import com.example.cashbookbd.ui.reports.model.SelectorOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The Combined Invoice — a port of the web's TradingCombinedEntry: one form that
 * books a purchase voucher and a sales voucher together (Trading branches only).
 * Pick a supplier and a customer, optionally link a purchase and a sales order,
 * enter a single cash amount (posted to both sides, or only sales via the
 * Both/Sales toggle), add product lines carrying both a purchase and a sales
 * rate, then Save — the server creates both vouchers under one combined number.
 */

data class CombinedInvoiceUiState(
    val showNotesApplyTo: Boolean = false,

    // Header
    val supplier: TxnSelection? = null,
    val customer: TxnSelection? = null,
    val vehicleNumber: String = "",
    val purchaseOrder: OrderOption? = null,
    val salesOrder: OrderOption? = null,
    val amount: String = "",
    /** false = "Both" (amount hits both sides); true = "Sales" (supplier paid 0). */
    val onlySalesPosting: Boolean = false,
    val discount: String = "",
    val notes: String = "",
    /** "both" | "purchase" | "sales" | "separate" — only meaningful when [showNotesApplyTo]. */
    val notesApplyTo: String = "both",
    /** Separate: each voucher its own note (web TradingCombinedEntry purchaseNotes / salesNotes). */
    val purchaseNotes: String = "",
    val salesNotes: String = "",
    /** The Separate Notes popup is open. */
    val editingSeparateNotes: Boolean = false,

    // Product tracking: which product this entry counts against. Both parties'
    // lists are offered together — tracking is configured per party, and the
    // server decides which leg (purchase, sales, or both) each product tags.
    val trackedProducts: List<SelectorOption> = emptyList(),
    val trackedProduct: SelectorOption? = null,

    // Current line entry
    val selectedProduct: InvoiceProduct? = null,
    val bag: String = "",
    val variance: String = "",
    val varianceType: SelectorOption = VARIANCE_TYPES.first(),
    val qty: String = "",
    val purchaseRate: String = "",
    val salesRate: String = "",

    val lines: List<CombinedLine> = emptyList(),

    /** Opened from a report's Edit: the combined number being rewritten. */
    val editingNumber: String? = null,
    val editLoading: Boolean = false,
    /**
     * One leg is approved and locked: the other leg opens on its own screen
     * instead (web getCombinedVoucherOpenState). The screen navigates on it.
     */
    val redirect: Pair<com.example.cashbookbd.navigation.VoucherEditTarget, String>? = null,

    val isSubmitting: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false,
    val sessionExpired: Boolean = false,
    /** The last save's two vouchers, each opened in the voucher popup (blank = none). */
    val savedPurchaseVoucher: com.example.cashbookbd.ui.components.VoucherRef? = null,
    val savedSalesVoucher: com.example.cashbookbd.ui.components.VoucherRef? = null,
) {
    val purchaseTotal: Double get() = AmountFormat.branchMoney(lines.sumOf { it.purchaseTotal })
    val salesTotal: Double get() = AmountFormat.branchMoney(lines.sumOf { it.salesTotal })

    val varianceEnabled: Boolean get() = varianceType.id.isNotEmpty()

    val canAddLine: Boolean
        get() = selectedProduct != null &&
            (qty.toDoubleOrNull() ?: 0.0) > 0.0 &&
            (purchaseRate.toDoubleOrNull() ?: -1.0) >= 0.0 &&
            (salesRate.toDoubleOrNull() ?: -1.0) >= 0.0

    val canSubmit: Boolean
        get() = supplier != null &&
            customer != null &&
            (amount.toDoubleOrNull() ?: -1.0) >= 0.0 &&
            lines.isNotEmpty() &&
            !isSubmitting &&
            !editLoading
}

class CombinedInvoiceViewModel(
    private val invoiceRepository: InvoiceRepository,
    private val ledgerRepository: LedgerRepository,
    private val transactionRepository: TransactionRepository,
    sessionManager: SessionManager,
) : ViewModel() {

    private var productCache: Map<String, InvoiceProduct> = emptyMap()
    private var orderCache: Map<String, OrderOption> = emptyMap()

    /** The two parties' tracked-product lists, kept apart so either can reload. */
    private var supplierProducts: List<SelectorOption> = emptyList()
    private var customerProducts: List<SelectorOption> = emptyList()

    private val _uiState = MutableStateFlow(
        CombinedInvoiceUiState(
            showNotesApplyTo = sessionManager.state.value.settings?.combinedInvoiceNote == true,
        )
    )
    val uiState: StateFlow<CombinedInvoiceUiState> = _uiState.asStateFlow()

    /** Where the notes strip stood before Separate was chosen, for a Cancel that leaves both boxes empty. */
    private var notesModeBeforeSeparate: String = "both"

    init {
        com.example.cashbookbd.navigation.VoucherEdit.take(
            com.example.cashbookbd.navigation.VoucherEditTarget.COMBINED,
        )?.let { number -> viewModelScope.launch { loadForEdit(number) } }
    }

    /** The web's fetchCombinedEntry: the entry, or the editable leg when one is approved. */
    private suspend fun loadForEdit(number: String) {
        _uiState.update { it.copy(editLoading = true) }
        val d = when (val r = invoiceRepository.loadCombined(number)) {
            is Resource.Success -> r.data
            is Resource.Error -> {
                _uiState.update { it.copy(editLoading = false, message = r.message, isError = true, sessionExpired = r.isUnauthorized) }
                return
            }
            Resource.Loading -> return
        }
        fun approved(vararg keys: String) = keys.any { d.jBool(it) }
        val purchaseApproved = approved("purchase_is_approved", "purchaseIsApproved", "is_purchase_approved", "purchase_approved")
        val salesApproved = approved("sales_is_approved", "salesIsApproved", "is_sales_approved", "sales_approved")
        if (purchaseApproved || salesApproved) {
            val purchaseVr = d.jStr("purchase_vr_no").ifBlank { d.jStr("purchaseVrNo") }
            val salesVr = d.jStr("sales_vr_no").ifBlank { d.jStr("salesVrNo") }
            val other = when {
                purchaseApproved && !salesApproved && salesVr.isNotBlank() ->
                    com.example.cashbookbd.navigation.VoucherEditTarget.SALES to salesVr
                salesApproved && !purchaseApproved && purchaseVr.isNotBlank() ->
                    com.example.cashbookbd.navigation.VoucherEditTarget.PURCHASE to purchaseVr
                else -> null
            }
            _uiState.update {
                if (other == null) it.copy(editLoading = false, message = "Approved voucher cannot be opened.", isError = true)
                else it.copy(editLoading = false, redirect = other)
            }
            return
        }
        val notesApplyTo = d.jStr("notesApplyTo").ifBlank { d.jStr("notes_apply_to") }.ifBlank { "both" }
        fun order(id: String, text: String) = id.takeIf { it.isNotBlank() }?.let {
            OrderOption(id = it, orderNumber = text, customerName = "", productName = "", rate = null, remainingQty = null)
        }
        val supplier = TxnSelection(d.jStr("supplierAccount"), d.jStr("supplierName"))
        val customer = TxnSelection(d.jStr("customerAccount"), d.jStr("customerName"))
        val amount = d.jNum("amount")
        _uiState.update { s ->
            s.copy(
                editLoading = false,
                editingNumber = d.jStr("combined_number"),
                supplier = supplier,
                customer = customer,
                purchaseOrder = order(d.jStr("purchaseOrderNumber"), d.jStr("purchaseOrderText")),
                salesOrder = order(d.jStr("salesOrderNumber"), d.jStr("salesOrderText")),
                amount = d.jStr("amount"),
                onlySalesPosting = amount > 0 && d.jBool("onlySalesPosting"),
                discount = d.jStr("salesDiscountAmt"),
                vehicleNumber = d.jStr("vehicleNumber"),
                notes = d.jStr("notes"),
                notesApplyTo = notesApplyTo,
                purchaseNotes = if (notesApplyTo == "separate") d.jStr("purchaseNotes") else "",
                salesNotes = if (notesApplyTo == "separate") d.jStr("salesNotes") else "",
                trackedProduct = d.jStr("trackedProductId").takeIf { it.isNotBlank() }?.let { SelectorOption(it, "Product $it") },
                lines = d.jObjs("products").map { l ->
                    CombinedLine(
                        product = InvoiceProduct(
                            id = l.jStr("product"),
                            name = l.jStr("product_name"),
                            unit = l.jStr("unit"),
                            purchasePrice = l.jNum("purchase_price"),
                            salesPrice = l.jNum("sales_price"),
                        ),
                        qty = l.jNum("qty"),
                        purchasePrice = l.jNum("purchase_price"),
                        salesPrice = l.jNum("sales_price"),
                        bag = l.jStr("bag"),
                        variance = l.jStr("variance"),
                        varianceType = l.jStr("variance_type"),
                    )
                },
            )
        }
        loadTrackedProducts(supplier, customer)
    }

    fun onRedirectHandled() = _uiState.update { it.copy(redirect = null) }

    // ---- Parties -----------------------------------------------------------

    fun onSupplierSelected(party: TxnSelection) {
        _uiState.update { it.copy(supplier = party) }
        loadTrackedProducts(supplier = party, customer = _uiState.value.customer)
    }

    fun onCustomerSelected(party: TxnSelection) {
        _uiState.update { it.copy(customer = party) }
        loadTrackedProducts(supplier = _uiState.value.supplier, customer = party)
    }

    /**
     * The products this entry may be counted against: the supplier's
     * purchase-tracked ones and the customer's sales-tracked ones, together.
     * Offering one side's list alone would hide the other's products for no
     * reason the clerk could see — the server sorts out which leg each tags.
     */
    private fun loadTrackedProducts(supplier: TxnSelection?, customer: TxnSelection?) {
        viewModelScope.launch {
            supplier?.let {
                supplierProducts = transactionRepository.fetchTrackedProducts("purchase", it.id)
                    .map { (id, name) -> SelectorOption(id, name) }
            }
            customer?.let {
                customerProducts = transactionRepository.fetchTrackedProducts("sales", it.id)
                    .map { (id, name) -> SelectorOption(id, name) }
            }
            val merged = (supplierProducts + customerProducts).distinctBy { it.id }
            _uiState.update { state ->
                state.copy(
                    trackedProducts = merged,
                    // A product the new parties do not track cannot stay picked.
                    trackedProduct = state.trackedProduct?.takeIf { sel -> merged.any { it.id == sel.id } },
                )
            }
        }
    }

    fun onTrackedProductSelected(option: SelectorOption) =
        _uiState.update { it.copy(trackedProduct = option) }

    /** Party accounts (suppliers/customers) — COA level-4 with acType=3. */
    suspend fun searchAccounts(query: String): Resource<List<LedgerDropdownItem>> =
        ledgerRepository.searchLedgers(query, acType = "3")

    // ---- Orders ------------------------------------------------------------

    suspend fun searchPurchaseOrders(query: String): Resource<List<SelectorOption>> =
        invoiceRepository.searchOrders(query, orderType = "1").mapOrders()

    suspend fun searchSalesOrders(query: String): Resource<List<SelectorOption>> =
        invoiceRepository.searchOrders(query, orderType = "2").mapOrders()

    private fun Resource<List<OrderOption>>.mapOrders(): Resource<List<SelectorOption>> = when (this) {
        is Resource.Success -> {
            orderCache = orderCache + data.associateBy { it.id }
            Resource.Success(data.map { SelectorOption(it.id, it.orderNumber, it.customerName) })
        }
        is Resource.Error -> this
        Resource.Loading -> Resource.Loading
    }

    /** A purchase order resolves the supplier and pre-fills the purchase rate. */
    fun onPurchaseOrderSelected(option: SelectorOption) {
        val order = orderCache[option.id] ?: return
        _uiState.update {
            it.copy(
                purchaseOrder = order,
                purchaseRate = order.rate?.takeIf { r -> r > 0 }?.toString() ?: it.purchaseRate,
            )
        }
        resolveParty(order, ::onSupplierSelected)
    }

    /** A sales order resolves the customer and pre-fills the sales rate. */
    fun onSalesOrderSelected(option: SelectorOption) {
        val order = orderCache[option.id] ?: return
        _uiState.update {
            it.copy(
                salesOrder = order,
                salesRate = order.rate?.takeIf { r -> r > 0 }?.toString() ?: it.salesRate,
            )
        }
        resolveParty(order, ::onCustomerSelected)
    }

    /**
     * The order's party, by id when the server names one — the name search
     * matches on substrings and keeps the first hit ("Trade Link" also finds
     * "N S Trade Link"), so it stays only as the fallback (web ea40a1d).
     */
    private fun resolveParty(order: OrderOption, apply: (TxnSelection) -> Unit) {
        if (order.partyId.isNotBlank()) {
            apply(TxnSelection(order.partyId, order.customerName))
            return
        }
        if (order.customerName.isBlank()) return
        viewModelScope.launch {
            (ledgerRepository.searchLedgers(order.customerName, acType = "3") as? Resource.Success)
                ?.data?.firstOrNull()
                ?.let { apply(TxnSelection(it.id.toString(), it.name)) }
        }
    }

    // ---- Header fields -----------------------------------------------------

    fun onVehicleNumberChange(value: String) = _uiState.update { it.copy(vehicleNumber = value) }
    fun onAmountChange(value: String) = _uiState.update { it.copy(amount = value.decimalOnly()) }
    fun onDiscountChange(value: String) = _uiState.update { it.copy(discount = value.decimalOnly()) }
    fun onNotesChange(value: String) = _uiState.update { it.copy(notes = value) }

    fun onOnlySalesToggle(checked: Boolean) = _uiState.update { it.copy(onlySalesPosting = checked) }

    /**
     * Web TradingCombinedEntry handleNotesApplyToChange: Separate starts both
     * boxes from the one note and opens the popup; leaving Separate keeps the
     * Purchase note (else the Sales one), and says so when a different Sales
     * note is dropped.
     */
    fun onNotesApplyToSelected(value: String) {
        val s = _uiState.value
        if (value == "separate") {
            if (s.notesApplyTo != "separate") notesModeBeforeSeparate = s.notesApplyTo
            _uiState.update {
                it.copy(
                    notesApplyTo = "separate",
                    purchaseNotes = if (it.notesApplyTo == "separate") it.purchaseNotes else it.notes,
                    salesNotes = if (it.notesApplyTo == "separate") it.salesNotes else it.notes,
                    editingSeparateNotes = true,
                )
            }
            return
        }
        if (s.notesApplyTo == "separate") {
            val purchase = s.purchaseNotes.trim()
            val sales = s.salesNotes.trim()
            val dropped = purchase.isNotEmpty() && sales.isNotEmpty() && purchase != sales
            _uiState.update {
                it.copy(
                    notesApplyTo = value,
                    notes = purchase.ifEmpty { sales },
                    purchaseNotes = "",
                    salesNotes = "",
                    message = if (dropped) "Kept the Purchase note; the Sales note (\"$sales\") was dropped." else it.message,
                    isError = if (dropped) false else it.isError,
                )
            }
            return
        }
        _uiState.update { it.copy(notesApplyTo = value) }
    }

    fun onEditSeparateNotes() = _uiState.update { it.copy(editingSeparateNotes = true) }

    fun onSeparateNotesSaved(purchase: String, sales: String) = _uiState.update {
        it.copy(purchaseNotes = purchase.trim(), salesNotes = sales.trim(), editingSeparateNotes = false)
    }

    /** Cancel with nothing written on either leg: Separate was not meant, go back. */
    fun onSeparateNotesCancelled() = _uiState.update {
        if (it.purchaseNotes.isBlank() && it.salesNotes.isBlank()) {
            it.copy(editingSeparateNotes = false, notesApplyTo = notesModeBeforeSeparate)
        } else {
            it.copy(editingSeparateNotes = false)
        }
    }

    // ---- Line entry --------------------------------------------------------

    suspend fun searchProducts(query: String): Resource<List<SelectorOption>> =
        when (val result = invoiceRepository.searchProducts(query)) {
            is Resource.Success -> {
                productCache = result.data.associateBy { it.id }
                Resource.Success(result.data.map { SelectorOption(it.id, it.dropdownLabel, it.unit, it.name) })
            }
            is Resource.Error -> result
            Resource.Loading -> Resource.Loading
        }

    fun onProductSelected(option: SelectorOption) {
        val product = productCache[option.id] ?: return
        _uiState.update {
            it.copy(
                selectedProduct = product,
                // Pre-fill both rates from the product, like the web picker.
                purchaseRate = product.purchasePrice?.takeIf { p -> p > 0 }?.toString() ?: it.purchaseRate,
                salesRate = product.salesPrice?.takeIf { p -> p > 0 }?.toString() ?: it.salesRate,
            )
        }
    }

    fun onBagChange(value: String) = _uiState.update { it.copy(bag = value.decimalOnly()) }
    fun onVarianceChange(value: String) = _uiState.update { it.copy(variance = value.decimalOnly()) }
    fun onQtyChange(value: String) = _uiState.update { it.copy(qty = value.decimalOnly()) }
    fun onPurchaseRateChange(value: String) = _uiState.update { it.copy(purchaseRate = value.decimalOnly()) }
    fun onSalesRateChange(value: String) = _uiState.update { it.copy(salesRate = value.decimalOnly()) }

    fun onVarianceTypeSelected(option: SelectorOption) = _uiState.update {
        if (option.id.isEmpty()) it.copy(varianceType = option, variance = "")
        else it.copy(varianceType = option)
    }

    fun addLine() {
        val state = _uiState.value
        val product = state.selectedProduct ?: return
        val qty = state.qty.toDoubleOrNull() ?: return
        val purchaseRate = state.purchaseRate.toDoubleOrNull() ?: return
        val salesRate = state.salesRate.toDoubleOrNull() ?: return
        if (qty <= 0 || purchaseRate < 0 || salesRate < 0) return
        _uiState.update {
            it.copy(
                lines = it.lines + CombinedLine(
                    product = product,
                    qty = qty,
                    purchasePrice = purchaseRate,
                    salesPrice = salesRate,
                    bag = it.bag.trim(),
                    variance = if (it.varianceEnabled) it.variance.trim() else "",
                    varianceType = it.varianceType.id,
                ),
                selectedProduct = null,
                bag = "",
                variance = "",
                varianceType = VARIANCE_TYPES.first(),
                qty = "",
                purchaseRate = "",
                salesRate = "",
            )
        }
    }

    fun removeLine(index: Int) = _uiState.update {
        if (index !in it.lines.indices) it
        else it.copy(lines = it.lines.filterIndexed { i, _ -> i != index })
    }

    fun submit() {
        val state = _uiState.value
        if (!state.canSubmit) return
        // Web TradingCombinedEntry.tsx:1192-1199: each leg's own note, which is
        // what the server writes. Without the strip a Separate entry (loaded)
        // keeps its two notes as they came.
        val separate = state.notesApplyTo == "separate"
        val notesApplyTo = when {
            state.showNotesApplyTo -> state.notesApplyTo
            else -> "both"
        }
        val legNotes = when {
            separate -> state.purchaseNotes.trim() to state.salesNotes.trim()
            else -> (if (notesApplyTo != "sales") state.notes.trim() else "") to
                (if (notesApplyTo != "purchase") state.notes.trim() else "")
        }
        _uiState.update { it.copy(isSubmitting = true, message = null, isError = false, savedPurchaseVoucher = null, savedSalesVoucher = null) }
        viewModelScope.launch {
            val result = invoiceRepository.submitCombined(
                supplier = state.supplier!!,
                customer = state.customer!!,
                purchaseOrderNumber = state.purchaseOrder?.id.orEmpty(),
                salesOrderNumber = state.salesOrder?.id.orEmpty(),
                amount = state.amount.toDoubleOrNull() ?: 0.0,
                onlySalesPosting = state.onlySalesPosting,
                salesDiscount = state.discount.toDoubleOrNull() ?: 0.0,
                vehicleNumber = state.vehicleNumber.trim(),
                notes = state.notes.trim(),
                notesApplyTo = notesApplyTo,
                trackedProductId = state.trackedProduct?.id.orEmpty(),
                lines = state.lines,
                combinedNumber = state.editingNumber,
                legNotes = legNotes,
            )
            when (result) {
                is Resource.Success -> _uiState.update {
                    CombinedInvoiceUiState(
                        showNotesApplyTo = it.showNotesApplyTo,
                        // Keep the parties for the next entry, like the cash forms.
                        supplier = it.supplier,
                        customer = it.customer,
                        // Their product lists go with them; the pick does not.
                        trackedProducts = it.trackedProducts,
                        message = result.data.message,
                        isError = false,
                        savedPurchaseVoucher = result.data.purchaseVrNo.ifBlank { null }
                            ?.let { no -> com.example.cashbookbd.ui.components.VoucherRef(no, result.data.purchaseVoucherId) },
                        savedSalesVoucher = result.data.salesVrNo.ifBlank { null }
                            ?.let { no -> com.example.cashbookbd.ui.components.VoucherRef(no, result.data.salesVoucherId) },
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

    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    private fun String.decimalOnly(): String =
        filterIndexed { i, c -> c.isDigit() || (c == '.' && !take(i).contains('.')) }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                CombinedInvoiceViewModel(
                    invoiceRepository = ServiceLocator.provideInvoiceRepository(appContext),
                    ledgerRepository = ServiceLocator.provideLedgerRepository(appContext),
                    transactionRepository = ServiceLocator.provideTransactionRepository(appContext),
                    sessionManager = ServiceLocator.provideSessionManager(appContext),
                )
            }
        }
    }
}

@Composable
fun CombinedInvoiceScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CombinedInvoiceViewModel = viewModel(
        factory = CombinedInvoiceViewModel.provideFactory(LocalContext.current)
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    // One leg is approved: the other opens on its own invoice screen instead.
    LaunchedEffect(state.redirect) {
        val (target, vrNo) = state.redirect ?: return@LaunchedEffect
        viewModel.onRedirectHandled()
        com.example.cashbookbd.navigation.VoucherEdit.handOff(target, vrNo)
        navController.navigate(com.example.cashbookbd.navigation.VoucherEdit.route(target, isTiles = false)) {
            popUpTo(Routes.COMBINED_INVOICE) { inclusive = true }
        }
    }

    UnsavedChangesGuard(dirty = !state.isSubmitting && (state.lines.isNotEmpty() || state.notes.isNotBlank()))

    AuthenticatedShell(
        title = "Combined Invoice",
        currentRoute = Routes.INVOICES,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
        actions = { TutorialVideoLink(screenKey = TutorialScreens.COMBINED_ENTRY_TRADING) },
    ) {
        // Design C: one figure in the blue zone, the fields on the sheet,
        // Save pinned in the bar below them.
        HeroSheet(
            modifier = Modifier.fillMaxSize(),
            hero = { FormHeroFigure(figure = AmountFormat.format(state.salesTotal), caption = "Sales Tk.") },
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ScreenGutter, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.field),
            ) {
                if (state.editLoading) {
                    com.example.cashbookbd.ui.components.FieldHint(text = "Loading the voucher…")
                }
                state.editingNumber?.let { number ->
                    com.example.cashbookbd.ui.components.FieldHint(text = com.example.cashbookbd.navigation.VoucherEdit.note(number))
                }
                // Each party box adds a new one on the spot (web QuickCustomerModal).
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                        SearchableLedgerDropdown(
                            selectedLedger = state.supplier?.let { LedgerDropdownItem(it.id.toIntOrNull() ?: 0, it.name, null) },
                            onLedgerSelected = { viewModel.onSupplierSelected(TxnSelection(it.id.toString(), it.name)) },
                            searchLedgers = viewModel::searchAccounts,
                            label = "Select Supplier",
                        )
                    }
                    QuickAddPartyButton(supplier = true, onSaved = viewModel::onSupplierSelected)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                        SearchableLedgerDropdown(
                            selectedLedger = state.customer?.let { LedgerDropdownItem(it.id.toIntOrNull() ?: 0, it.name, null) },
                            onLedgerSelected = { viewModel.onCustomerSelected(TxnSelection(it.id.toString(), it.name)) },
                            searchLedgers = viewModel::searchAccounts,
                            label = "Select Customer",
                        )
                    }
                    QuickAddPartyButton(supplier = false, onSaved = viewModel::onCustomerSelected)
                }
                SuggestTextField(
                    value = state.vehicleNumber,
                    onValueChange = viewModel::onVehicleNumberChange,
                    label = "Vehicle Number",
                    path = com.example.cashbookbd.data.repository.SUGGESTIONS_COMBINED,
                    field = "vehicle_no",
                    modifier = Modifier.fillMaxWidth(),
                )
                SearchableSelectDropdown(
                    selected = state.purchaseOrder?.let { SelectorOption(it.id, it.orderNumber, it.customerName) },
                    onSelected = viewModel::onPurchaseOrderSelected,
                    search = viewModel::searchPurchaseOrders,
                    label = "Select Purchase Order",
                    placeholder = "Type 3+ chars to search…",
                    emptyText = "No order found",
                )
                SearchableSelectDropdown(
                    selected = state.salesOrder?.let { SelectorOption(it.id, it.orderNumber, it.customerName) },
                    onSelected = viewModel::onSalesOrderSelected,
                    search = viewModel::searchSalesOrders,
                    label = "Select Sales Order",
                    placeholder = "Type 3+ chars to search…",
                    emptyText = "No order found",
                )

                HorizontalDivider(color = MaterialTheme.appColors.divider)
                ProductEntry(state = state, viewModel = viewModel)

                if (state.lines.isNotEmpty()) {
                    CombinedLinesList(
                        lines = state.lines,
                        purchaseTotal = state.purchaseTotal,
                        salesTotal = state.salesTotal,
                        onRemove = viewModel::removeLine,
                    )
                }

                HorizontalDivider(color = MaterialTheme.appColors.divider)
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                    AppTextField(
                        value = state.amount,
                        onValueChange = viewModel::onAmountChange,
                        label = "Transaction Amount",
                        imeAction = ImeAction.Next,
                        caption = "Amount Tk.",
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.weight(1f),
                    )
                    AppTextField(
                        value = state.discount,
                        onValueChange = viewModel::onDiscountChange,
                        label = "Discount Amount",
                        imeAction = ImeAction.Next,
                        caption = "Discount",
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.weight(1f),
                    )
                }

                // The Both/Sales posting toggle — Sales pays the supplier 0.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = state.onlySalesPosting,
                        onCheckedChange = viewModel::onOnlySalesToggle,
                        enabled = (state.amount.toDoubleOrNull() ?: 0.0) > 0.0,
                    )
                    Text(
                        text = if (state.onlySalesPosting) "Post amount: Sales only" else "Post amount: Both sides",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }

                if (state.notesApplyTo == "separate") {
                    // Both notes in one line, read here and edited in the popup (web).
                    com.example.cashbookbd.ui.components.FieldButton(
                        text = "P: ${state.purchaseNotes.ifBlank { "-" }} | S: ${state.salesNotes.ifBlank { "-" }}",
                        onClick = viewModel::onEditSeparateNotes,
                        icon = Icons.Filled.Edit,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    SuggestTextField(
                        value = state.notes,
                        onValueChange = viewModel::onNotesChange,
                        label = "Notes",
                        path = com.example.cashbookbd.data.repository.SUGGESTIONS_COMBINED,
                        field = "notes",
                        imeAction = ImeAction.Done,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (state.editingSeparateNotes) {
                    SeparateNotesDialog(
                        purchaseNotes = state.purchaseNotes,
                        salesNotes = state.salesNotes,
                        onSave = viewModel::onSeparateNotesSaved,
                        onCancel = viewModel::onSeparateNotesCancelled,
                    )
                }
                if (state.showNotesApplyTo) {
                    AppSelectDropdown(
                        label = "Notes apply to",
                        options = NOTES_APPLY_OPTIONS,
                        selected = NOTES_APPLY_OPTIONS.firstOrNull { it.id == state.notesApplyTo },
                        onSelected = { viewModel.onNotesApplyToSelected(it.id) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // After the lines and before Save, like the Purchase Invoice it
                // borrows this from: it is not part of entering a line, it says
                // what the whole entry counts against. Hidden where neither party
                // tracks anything.
                if (state.trackedProducts.isNotEmpty()) {
                    AppSelectDropdown(
                        label = "Select Product (Optional)",
                        options = state.trackedProducts,
                        selected = state.trackedProduct,
                        onSelected = viewModel::onTrackedProductSelected,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Outside the scroll, so the result of a save is never off-screen.
            FormMessage(
                text = state.message,
                isError = state.isError,
                modifier = Modifier.padding(horizontal = ScreenGutter, vertical = 8.dp),
            )

            // The saved vouchers, each in the voucher popup (web: the numbers in
            // the saved message). One button per voucher, its number beside it.
            var openVoucher by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<com.example.cashbookbd.ui.components.VoucherRef?>(null) }
            listOfNotNull(state.savedPurchaseVoucher, state.savedSalesVoucher).forEach { voucher ->
                SecondaryButton(
                    text = androidx.compose.ui.res.stringResource(com.example.cashbookbd.R.string.voucher_view_open) + " " + voucher.no,
                    onClick = { openVoucher = voucher },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ScreenGutter, vertical = 4.dp),
                )
            }
            openVoucher?.let {
                com.example.cashbookbd.ui.components.VoucherViewDialog(voucher = it, onDismiss = { openVoucher = null })
            }

            FormBottomBar(
                summary = {
                    // While Save is off, the bar names what it is waiting for.
                    val missing = state.saveBlocker()
                    if (missing != null) {
                        FormBarFigure(label = missing, value = "")
                    } else {
                        FormBarFigure(label = "Purchase Tk.", value = AmountFormat.format(state.purchaseTotal))
                    }
                },
            ) {
                PrimaryButton(
                    text = if (state.editingNumber != null) "Update Combined Invoice" else "Save Combined Invoice",
                    onClick = viewModel::submit,
                    enabled = state.canSubmit,
                    isLoading = state.isSubmitting,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * What [CombinedInvoiceUiState.canSubmit] is still waiting for, named by the
 * field's own label; null when nothing is missing. Mirrors that rule, adds none.
 */
private fun CombinedInvoiceUiState.saveBlocker(): String? = when {
    canSubmit || isSubmitting || editLoading -> null
    supplier == null -> "Select Supplier"
    customer == null -> "Select Customer"
    lines.isEmpty() -> "Add Item"
    (amount.toDoubleOrNull() ?: -1.0) < 0.0 -> "Transaction Amount"
    else -> null
}

/** Product picker + Bag/Variance/Qty/Purchase Rate/Sales Rate + Add. */
@Composable
private fun ProductEntry(state: CombinedInvoiceUiState, viewModel: CombinedInvoiceViewModel) {
    SearchableSelectDropdown(
        selected = state.selectedProduct?.let { SelectorOption(it.id, it.dropdownLabel, it.unit, it.name) },
        onSelected = viewModel::onProductSelected,
        search = viewModel::searchProducts,
        label = "Select Product",
        placeholder = "Type to search…",
        emptyText = "No product found",
    )
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
        AppTextField(
            value = state.bag,
            onValueChange = viewModel::onBagChange,
            label = "Bag Number",
            imeAction = ImeAction.Next,
            caption = "Bag",
            keyboardType = KeyboardType.Decimal,
            modifier = Modifier.weight(1f),
        )
        AppSelectDropdown(
            label = "Variance Type",
            options = VARIANCE_TYPES,
            selected = state.varianceType,
            onSelected = viewModel::onVarianceTypeSelected,
            modifier = Modifier.weight(1f),
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
        AppTextField(
            value = state.variance,
            onValueChange = viewModel::onVarianceChange,
            label = "Weight Variance",
            imeAction = ImeAction.Next,
            caption = "Weight Variance",
            enabled = state.varianceEnabled,
            keyboardType = KeyboardType.Decimal,
            modifier = Modifier.weight(1f),
        )
        AppTextField(
            value = state.qty,
            onValueChange = viewModel::onQtyChange,
            label = "Quantity",
            imeAction = ImeAction.Next,
            caption = "Quantity",
            keyboardType = KeyboardType.Decimal,
            modifier = Modifier.weight(1f),
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
        AppTextField(
            value = state.purchaseRate,
            onValueChange = viewModel::onPurchaseRateChange,
            label = "Purchase Rate",
            imeAction = ImeAction.Next,
            caption = "Purchase Rate",
            keyboardType = KeyboardType.Decimal,
            modifier = Modifier.weight(1f),
        )
        AppTextField(
            value = state.salesRate,
            onValueChange = viewModel::onSalesRateChange,
            label = "Sales Rate",
            imeAction = ImeAction.Done,
            caption = "Sales Rate",
            keyboardType = KeyboardType.Decimal,
            modifier = Modifier.weight(1f),
        )
    }
    SecondaryButton(
        text = "Add Item",
        onClick = viewModel::addLine,
        enabled = state.canAddLine,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** The pending lines, with the web's Purchase Tk. / Sales Tk. totals. */
@Composable
private fun CombinedLinesList(
    lines: List<CombinedLine>,
    purchaseTotal: Double,
    salesTotal: Double,
    onRemove: (Int) -> Unit,
) {
    // The foot sums the Quantity column beside the money (web 182ed65e).
    val totalQty = lines.sumOf { it.qty }
    Column(modifier = Modifier.fillMaxWidth()) {
        lines.forEachIndexed { index, line ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.appColors.divider)
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(line.product.rowLabel, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                    Text(
                        text = "Qty ${AmountFormat.format(line.qty)}${line.product.unit.takeIf { it.isNotBlank() }?.let { " $it" } ?: ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Pur ${AmountFormat.format(line.purchasePrice)} → ${AmountFormat.format(line.purchaseTotal)}   •   " +
                            "Sale ${AmountFormat.format(line.salesPrice)} → ${AmountFormat.format(line.salesTotal)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (line.variance.isNotBlank() && line.varianceType.isNotBlank()) {
                        Text(
                            text = "Variance ${line.varianceType}${line.variance}" +
                                (line.bag.takeIf { it.isNotBlank() }?.let { "   •   Bag $it" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = { onRemove(index) }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
        HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.outline)
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Total", fontWeight = AppFontWeight.Bold)
            Text("Qty ${AmountFormat.format(totalQty)}", fontWeight = AppFontWeight.Bold)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Purchase Tk.", fontWeight = AppFontWeight.Bold)
            Text(AmountFormat.format(purchaseTotal), fontWeight = AppFontWeight.Bold)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Sales Tk.", fontWeight = AppFontWeight.Bold)
            Text(AmountFormat.format(salesTotal), fontWeight = AppFontWeight.Bold)
        }
    }
}

/** The notes apply-to options, matching the web's Both/Purchase/Sales/Separate strip (NotesApplyToStrip.tsx). */
private val NOTES_APPLY_OPTIONS = listOf(
    SelectorOption(id = "both", label = "Both"),
    SelectorOption(id = "purchase", label = "Purchase"),
    SelectorOption(id = "sales", label = "Sales"),
    SelectorOption(id = "separate", label = "Separate"),
)

/**
 * Web SeparateNotesModal: one note for the Purchase voucher, another for the
 * Sales voucher, each with the Notes box's suggestions.
 */
@Composable
private fun SeparateNotesDialog(
    purchaseNotes: String,
    salesNotes: String,
    onSave: (String, String) -> Unit,
    onCancel: () -> Unit,
) {
    var purchase by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(purchaseNotes) }
    var sales by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(salesNotes) }
    com.example.cashbookbd.ui.components.AppDialog(
        title = "Separate Notes",
        confirmText = "Save",
        onConfirm = { onSave(purchase, sales) },
        onDismiss = onCancel,
        dismissOnOutside = false,
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Spacing.field),
        ) {
            Text(
                text = "One note on the Purchase voucher, another on the Sales voucher.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.appColors.textMuted,
            )
            SuggestTextField(
                value = purchase,
                onValueChange = { purchase = it },
                label = "Purchase Note",
                path = com.example.cashbookbd.data.repository.SUGGESTIONS_COMBINED,
                field = "notes",
                modifier = Modifier.fillMaxWidth(),
            )
            SuggestTextField(
                value = sales,
                onValueChange = { sales = it },
                label = "Sales Note",
                path = com.example.cashbookbd.data.repository.SUGGESTIONS_COMBINED,
                field = "notes",
                imeAction = ImeAction.Done,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
