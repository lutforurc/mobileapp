package com.example.cashbookbd.ui.transaction

import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.AppFontWeight
import android.content.Context
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import com.example.cashbookbd.ui.components.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.cashbookbd.data.repository.CashVoucherLine
import com.example.cashbookbd.data.repository.InvoiceRepository
import com.example.cashbookbd.data.repository.LedgerRepository
import com.example.cashbookbd.data.repository.ReportRepository
import com.example.cashbookbd.data.repository.TransactionRepository
import com.example.cashbookbd.data.repository.TxnSelection
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.session.SessionManager
import com.example.cashbookbd.session.Settings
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
import com.example.cashbookbd.ui.components.SearchableLedgerDropdown
import com.example.cashbookbd.ui.components.SearchableSelectDropdown
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.invoice.model.OrderOption
import com.example.cashbookbd.ui.reports.model.BranchOption
import com.example.cashbookbd.ui.reports.model.SelectorOption
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The Cash Received / Cash Payment entry form — one screen for both, a port of
 * the web's `CashReceivedIndex`/`CashPaymentIndex`. The branch picks the
 * variant —
 *
 *  - Head Office (received: `business_type_id` 1; payment: `branch_types_id` 1,
 *    each the web index's own rule): a branch dropdown; the batch posts wrapped in branch/project
 *    meta to `accounts/received|payment`.
 *  - Trading (inventory system 4): a "Select Order (Optional)" picker; each
 *    line carries the linked order; posts to `trading/cash/received|payment`.
 *  - Everything else (electronics/construction/general inventory systems):
 *    the same trading endpoint, no extras.
 *
 * All variants are multi-line: "Add New" collects lines into the batch below
 * (with a running total) and Save posts them as one voucher.
 */

private const val HEAD_OFFICE_BUSINESS_TYPE_ID = 1
private const val HEAD_OFFICE_BRANCH_TYPES_ID = 1
private const val TRADING_INVENTORY_SYSTEM_ID = 4

enum class CashVoucherVariant { GENERAL, TRADING, HEAD_OFFICE }

/** One cash-voucher kind's fixed wiring (titles + the two store endpoints). */
data class CashVoucherSpec(
    val key: String,
    val title: String,
    val totalLabel: String,
    /** General/Trading store — takes the bare rows array. */
    val rowsEndpoint: String,
    /** Head Office store — takes the branch/project-wrapped payload. */
    val headOfficeEndpoint: String,
    /**
     * Payment keys Head Office off `branch_types_id` (true); received keys it
     * off `business_type_id` (false) — each index applies only its own rule.
     */
    val branchTypeForcesHeadOffice: Boolean,
    // The voucher Search → Edit → Update flow's four endpoints.
    val rowsEditEndpoint: String,
    val rowsUpdateEndpoint: String,
    val headOfficeEditEndpoint: String,
    val headOfficeUpdateEndpoint: String,
    /** Gates the Trading/General search box (the web's own gating). */
    val editPermission: String,
)

/** The two cash voucher forms, keyed by their TransactionMenu keys. */
object CashVoucherForms {

    val received = CashVoucherSpec(
        key = "cashReceived",
        title = "Cash Received",
        totalLabel = "Received Total",
        rowsEndpoint = "trading/cash/received",
        headOfficeEndpoint = "accounts/received",
        branchTypeForcesHeadOffice = false,
        rowsEditEndpoint = "trading/cash/received/api-edit",
        rowsUpdateEndpoint = "trading/cash/received/api-update",
        headOfficeEditEndpoint = "accounts/received/api-edit",
        headOfficeUpdateEndpoint = "accounts/received/api-update",
        editPermission = "cash.received.edit",
    )

    val payment = CashVoucherSpec(
        key = "cashPayment",
        title = "Cash Payment",
        totalLabel = "Payment Total",
        rowsEndpoint = "trading/cash/payment",
        headOfficeEndpoint = "accounts/payment",
        branchTypeForcesHeadOffice = true,
        rowsEditEndpoint = "trading/cash/payment/api-edit",
        rowsUpdateEndpoint = "trading/cash/payment/api-update",
        headOfficeEditEndpoint = "accounts/payment/api-edit",
        headOfficeUpdateEndpoint = "accounts/payment/api-update",
        editPermission = "cash.payment.edit",
    )

    fun byKey(key: String?): CashVoucherSpec? = when (key) {
        received.key -> received
        payment.key -> payment
        else -> null
    }
}

/**
 * How the current branch's settings pick this form's variant (web index logic).
 * The two indexes key Head Office differently — CashPaymentIndex on the branch
 * *type* only, CashReceivedIndex on the *business* type only — so each spec
 * applies exactly its own web rule, never both.
 */
fun cashVoucherVariant(spec: CashVoucherSpec, settings: Settings?): CashVoucherVariant = when {
    // Branch Setup -> Forms Setup wins over everything below (web
    // CashReceivedIndex.tsx:32-37, CashPaymentIndex.tsx:28-33). Elegant is the
    // General screen with the tiles figures, set once the tiles check runs.
    cashVoucherPreferredVariant(spec, settings) == "trading" -> CashVoucherVariant.TRADING
    cashVoucherPreferredVariant(spec, settings) in setOf("general", "tiles") -> CashVoucherVariant.GENERAL
    // Head Office is a branch role, not an inventory system, so it wins over
    // the inventory-system map below. Each index keys it its own way, as on
    // the web: CashReceivedIndex on business_type_id, CashPaymentIndex on
    // branch_types_id.
    spec.branchTypeForcesHeadOffice && settings?.branchTypesId == HEAD_OFFICE_BRANCH_TYPES_ID ->
        CashVoucherVariant.HEAD_OFFICE
    !spec.branchTypeForcesHeadOffice && settings?.businessTypeId == HEAD_OFFICE_BUSINESS_TYPE_ID ->
        CashVoucherVariant.HEAD_OFFICE
    // The web indexes pick Trading from the branch's *inventory system* (4);
    // electronics (2) / construction (3) fall through to General.
    settings?.inventorySystemId == TRADING_INVENTORY_SYSTEM_ID -> CashVoucherVariant.TRADING
    else -> CashVoucherVariant.GENERAL
}

/**
 * The branch's Forms Setup choice for this cash screen: "tiles", "trading",
 * "general", or "" for Automatic. Under the unified Received/Payment Entry mode
 * the saved choice is ignored, as on the web (branchFormVariant).
 */
fun cashVoucherPreferredVariant(spec: CashVoucherSpec, settings: Settings?): String {
    val received = spec.key == CashVoucherForms.received.key
    val mode = if (received) settings?.receivedEntryMode else settings?.paymentEntryMode
    if (mode == "unified") return ""
    val choice = if (received) settings?.formVariantCashReceived else settings?.formVariantCashPayment
    return choice.orEmpty().takeIf { it in setOf("tiles", "trading", "general") }.orEmpty()
}

data class CashVoucherUiState(
    val title: String = "",
    val totalLabel: String = "Total",
    val variant: CashVoucherVariant = CashVoucherVariant.GENERAL,

    // Entry fields. All of them clear on Add New, so the next line starts empty.
    val account: TxnSelection? = null,
    val order: OrderOption? = null,
    val remarks: String = "",
    val amount: String = "",
    val remarkSuggestions: List<String> = emptyList(),

    // Product tracking: which product this money was for. The list is
    // party-scoped and empty where the branch tracks nothing — the dropdown
    // then hides itself and the form stays exactly as it was.
    val trackedProducts: List<SelectorOption> = emptyList(),
    val trackedProduct: SelectorOption? = null,
    /**
     * The branch's own "Product Tracking?" switch (web 16d8de07): on, the
     * product box stays on the form for every party — empty where a party has
     * nothing tracked — rather than appearing and vanishing as the account
     * changes. A field that moves is a field people stop trusting.
     */
    val alwaysShowProductField: Boolean = false,

    // Head Office: the branch the money moves against.
    val branches: List<BranchOption> = emptyList(),
    val selectedBranch: BranchOption? = null,
    val isBranchesLoading: Boolean = false,
    val branchesError: String? = null,

    val lines: List<CashVoucherLine> = emptyList(),

    // The voucher Search → Edit → Update flow (web parity).
    val showSearch: Boolean = false,
    val search: String = "",
    val isSearching: Boolean = false,
    val isEditMode: Boolean = false,
    /** The loaded voucher's hashed id — every row must carry it on update. */
    val editingMtmId: String = "",

    /**
     * Tiles and Sanitary's Cash Received (web 91635f9b): the party's Previous
     * Balance (pre-filling Amount), a Discount written off at collection and
     * the shop's own Manual Voucher Number.
     */
    val isTiles: Boolean = false,
    val previousBalance: Double = 0.0,
    val discount: String = "",
    val manualVoucherNo: String = "",

    val isSubmitting: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false,
    /**
     * The voucher the last save wrote (read from the save's answer), for the
     * "View voucher" popup; cleared when the next save or a search starts.
     */
    val savedVoucherNo: String? = null,
    val sessionExpired: Boolean = false,
) {
    val total: Double get() = lines.sumOf { it.amount }

    val canAdd: Boolean
        get() = account != null && (amount.toDoubleOrNull() ?: 0.0) > 0.0

    val canSave: Boolean
        get() = lines.isNotEmpty() &&
            // A row still in the entry fields (typed, or taken out by Edit)
            // must be added first, or Save would silently drop it.
            !canAdd &&
            !isSubmitting &&
            (variant != CashVoucherVariant.HEAD_OFFICE || selectedBranch != null)
}

class CashVoucherViewModel(
    private val spec: CashVoucherSpec,
    private val transactionRepository: TransactionRepository,
    private val ledgerRepository: LedgerRepository,
    private val invoiceRepository: InvoiceRepository,
    private val reportRepository: ReportRepository,
    private val sessionManager: SessionManager,
    private val sessionRepository: com.example.cashbookbd.data.repository.SessionRepository? = null,
    private val webApi: com.example.cashbookbd.data.remote.WebApi? = null,
) : ViewModel() {

    private var variant: CashVoucherVariant =
        cashVoucherVariant(spec, sessionManager.state.value.settings)

    /** The user's own branch — the Head Office variant's default selection. */
    private val homeBranchId: Long? = sessionManager.state.value.settings?.branchId

    /** Last order search results, so a picked option maps back to its full row. */
    private var orderCache: Map<String, OrderOption> = emptyMap()

    private var suggestionsJob: Job? = null

    /**
     * The web's own gating: Head Office and General payment always show the
     * search; Trading/General otherwise need the edit permission.
     */
    private fun searchVisible(current: CashVoucherVariant): Boolean = when {
        current == CashVoucherVariant.HEAD_OFFICE -> true
        current == CashVoucherVariant.GENERAL && spec.branchTypeForcesHeadOffice -> true
        else -> com.example.cashbookbd.session.Permissions.has(
            sessionManager.state.value.settings?.permissions, spec.editPermission,
        )
    }

    private val _uiState = MutableStateFlow(
        CashVoucherUiState(
            title = spec.title,
            totalLabel = spec.totalLabel,
            variant = variant,
            showSearch = searchVisible(variant),
            alwaysShowProductField = sessionManager.state.value.settings?.productTracking == true,
        )
    )
    val uiState: StateFlow<CashVoucherUiState> = _uiState.asStateFlow()

    init {
        if (variant == CashVoucherVariant.HEAD_OFFICE) loadBranches()
        // With no account yet, only the every-party products come back.
        loadTrackedProducts(coa4Id = null)
        // The branch's type/inventory system may have changed since login —
        // the web index refetches the current branch on every mount, so mirror
        // it: refresh settings and re-derive the variant when they land.
        viewModelScope.launch {
            if (sessionRepository?.refresh() is Resource.Success) {
                val fresh = cashVoucherVariant(spec, sessionManager.state.value.settings)
                if (fresh != variant) {
                    variant = fresh
                    _uiState.update { it.copy(variant = fresh, showSearch = searchVisible(fresh)) }
                    if (fresh == CashVoucherVariant.HEAD_OFFICE) loadBranches()
                }
                // The branch's Product Tracking switch may have flipped too.
                _uiState.update {
                    it.copy(alwaysShowProductField = sessionManager.state.value.settings?.productTracking == true)
                }
            }
            // After Head Office and before the inventory-system map, as the
            // web's CashReceivedIndex asks: a tiles branch runs Trading's id 4
            // but gets the General screen with its own three figures.
            val api = webApi
            // Both cash forms have a tiles flavour now: the web's CashReceived
            // index had one, and CashPaymentIndex gained one (web 2e55deb1). A
            // tiles branch runs Trading's id 4 but gets the General screen with
            // its own three figures, so this is asked before the inventory map.
            // Forms Setup: Elegant opens the tiles screen outright; Essential or
            // Standard skips the tiles question (web CashReceivedIndex.tsx:32-37).
            val preferred = cashVoucherPreferredVariant(spec, sessionManager.state.value.settings)
            if ((spec.key == CashVoucherForms.received.key || spec.key == CashVoucherForms.payment.key) &&
                variant != CashVoucherVariant.HEAD_OFFICE && (preferred == "tiles" || (preferred.isEmpty() && api != null))
            ) {
                if (preferred == "tiles" || (api != null && com.example.cashbookbd.ui.invoice.TilesBranch.isTiles(
                        sessionManager.state.value.settings,
                        com.example.cashbookbd.ui.invoice.CurrentBranchCache.load(api),
                    ))
                ) {
                    variant = CashVoucherVariant.GENERAL
                    // The tiles screen carries the three figures and no order or
                    // search box (web 2e55deb1); received keeps what it had.
                    val showSearch = spec.key == CashVoucherForms.received.key &&
                        searchVisible(CashVoucherVariant.GENERAL)
                    _uiState.update {
                        it.copy(variant = CashVoucherVariant.GENERAL, isTiles = true, showSearch = showSearch)
                    }
                }
            }
            // Opened from a report's Edit: load that voucher, now that the
            // variant (and so the edit endpoint) is settled.
            val target = if (spec.key == CashVoucherForms.received.key) {
                com.example.cashbookbd.navigation.VoucherEditTarget.CASH_RECEIVED
            } else {
                com.example.cashbookbd.navigation.VoucherEditTarget.CASH_PAYMENT
            }
            com.example.cashbookbd.navigation.VoucherEdit.take(target)?.let { vrNo ->
                _uiState.update { it.copy(search = vrNo) }
                searchVoucher()
            }
        }
    }

    /**
     * Tiles: the party's due as at the branch's day, WITH its sign (a party in
     * advance stands negative and is shown so). It pre-fills Amount only when
     * something is owing; the desk types what was actually handed over.
     */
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
                if (it.account?.id != accountId) it
                else it.copy(previousBalance = balance, amount = if (balance > 0) balance.toPlainAmount() else "")
            }
        }
    }

    fun onDiscountChange(value: String) = _uiState.update { it.copy(discount = value.decimalOnly()) }
    fun onManualVoucherNoChange(value: String) = _uiState.update { it.copy(manualVoucherNo = value) }

    /** "received"/"payment" — what product-tracking/products calls this form. */
    private val trackingContext: String =
        if (spec.rowsEndpoint.endsWith("received")) "received" else "payment"

    /**
     * Refreshes the party-scoped product list. Empty (tracking off, no
     * permission, nothing configured) hides the dropdown — the form must never
     * break for a branch that has not heard of product tracking.
     */
    private fun loadTrackedProducts(coa4Id: String?) {
        viewModelScope.launch {
            val products = transactionRepository.fetchTrackedProducts(trackingContext, coa4Id)
            _uiState.update { state ->
                val options = products.map { (id, name) -> SelectorOption(id = id, label = name) }
                state.copy(
                    trackedProducts = options,
                    // A pick that survived an account change may no longer be
                    // offered for the new party; drop it rather than post it.
                    trackedProduct = state.trackedProduct
                        ?.takeIf { picked -> options.any { it.id == picked.id } },
                )
            }
        }
    }

    private fun loadBranches() {
        _uiState.update { it.copy(isBranchesLoading = true, branchesError = null) }
        viewModelScope.launch {
            // The web's Head Office form asks for the protected-branch list
            // without the own-company scope (getDdlProtectedBranch()).
            when (val result = reportRepository.getBranches(ownCompany = false)) {
                is Resource.Success -> _uiState.update { state ->
                    state.copy(
                        isBranchesLoading = false,
                        branches = result.data.branches,
                        selectedBranch = state.selectedBranch
                            ?: result.data.branches.firstOrNull { it.id == homeBranchId }
                            ?: result.data.branches.firstOrNull(),
                    )
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isBranchesLoading = false,
                        branchesError = result.message,
                        sessionExpired = result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onBranchSelected(option: SelectorOption) {
        val branch = _uiState.value.branches.firstOrNull { it.id.toString() == option.id } ?: return
        _uiState.update { it.copy(selectedBranch = branch) }
    }

    fun onAccountSelected(account: TxnSelection) {
        _uiState.update { it.copy(account = account) }
        // Tracking is party-wise: the product list follows the account.
        loadTrackedProducts(coa4Id = account.id)
        if (_uiState.value.isTiles) loadPreviousBalance(account.id)
    }

    fun onTrackedProductSelected(option: SelectorOption) =
        _uiState.update { it.copy(trackedProduct = option.takeIf { o -> o.id.isNotBlank() }) }

    suspend fun searchAccounts(query: String): Resource<List<LedgerDropdownItem>> =
        ledgerRepository.searchLedgers(query)

    /**
     * Order search, narrowed by direction like the web (a3e1377b): money paid
     * out answers to a purchase (1) or stock (3) order, money taken in to a
     * sale (2) — offering all three is offering the two that cannot be right.
     * The endpoint reads "1,3" as a list (api 9f8c733f).
     */
    suspend fun searchOrders(query: String): Resource<List<SelectorOption>> =
        when (
            val result = invoiceRepository.searchOrders(
                query,
                orderType = if (trackingContext == "received") "2" else "1,3",
            )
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

    fun onOrderSelected(option: SelectorOption) {
        val order = orderCache[option.id] ?: return
        _uiState.update { it.copy(order = order) }
        // The order names its party, so the account fills itself (web
        // a3e1377b): by id when the order carries one — a name is not an
        // answer, two parties can share one — and by an EXACT name match
        // otherwise. A near miss leaves the field as it was: an empty box gets
        // filled by someone reading it, a plausible wrong name does not.
        val partyId = order.partyId.trim()
        if (partyId.isNotBlank()) {
            onAccountSelected(TxnSelection(partyId, order.customerName))
            return
        }
        val wanted = order.customerName.trim()
        if (wanted.isEmpty()) return
        viewModelScope.launch {
            val result = ledgerRepository.searchLedgers(wanted)
            if (result is Resource.Success) {
                result.data.firstOrNull { it.name.trim().equals(wanted, ignoreCase = true) }
                    ?.let { onAccountSelected(TxnSelection(it.id.toString(), it.name)) }
            }
        }
    }

    fun onRemarksChange(value: String) {
        _uiState.update { it.copy(remarks = value) }
        suggestionsJob?.cancel()
        if (value.isBlank()) {
            _uiState.update { it.copy(remarkSuggestions = emptyList()) }
            return
        }
        suggestionsJob = viewModelScope.launch {
            delay(250) // Debounce, matching the web's suggestion fetch.
            val suggestions = transactionRepository.fetchRemarkSuggestions(value)
            _uiState.update { state ->
                // Only apply if the field still holds the query we searched for.
                if (state.remarks == value) state.copy(remarkSuggestions = suggestions) else state
            }
        }
    }

    fun onSuggestionPicked(value: String) {
        suggestionsJob?.cancel()
        _uiState.update { it.copy(remarks = value, remarkSuggestions = emptyList()) }
    }

    fun onAmountChange(value: String) =
        _uiState.update { it.copy(amount = value.decimalOnly()) }

    fun onSearchChange(value: String) = _uiState.update { it.copy(search = value) }

    /**
     * Loads an existing voucher's rows for editing (the web's Search box).
     * Found, the batch becomes the voucher and Save becomes Update; the HO
     * variant also flips the branch selection to the voucher's own.
     */
    fun searchVoucher() {
        val state = _uiState.value
        if (state.isSearching) return
        if (state.search.isBlank()) {
            _uiState.update { it.copy(message = "Please enter a search value.", isError = true) }
            return
        }
        _uiState.update { it.copy(isSearching = true, savedVoucherNo = null) }
        viewModelScope.launch {
            val endpoint = if (variant == CashVoucherVariant.HEAD_OFFICE) {
                spec.headOfficeEditEndpoint
            } else {
                spec.rowsEditEndpoint
            }
            when (val result = transactionRepository.searchCashVoucher(endpoint, state.search)) {
                is Resource.Success -> _uiState.update { current ->
                    val rows = result.data.lines
                    current.copy(
                        isSearching = false,
                        lines = rows,
                        isEditMode = true,
                        editingMtmId = rows.firstOrNull()?.mtmId.orEmpty(),
                        // A tiles receipt's voucher-level figures ride on row 0.
                        discount = if (current.isTiles && result.data.discount > 0) {
                            result.data.discount.toPlainAmount()
                        } else current.discount,
                        manualVoucherNo = if (current.isTiles) result.data.manualVoucherNo else current.manualVoucherNo,
                        selectedBranch = rows.firstOrNull()?.branchId?.toLongOrNull()
                            ?.let { id -> current.branches.firstOrNull { b -> b.id == id } }
                            ?: current.selectedBranch,
                    )
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isSearching = false,
                        message = result.message,
                        isError = true,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    /** Adds the entry as a pending line; the form then starts empty for the next. */
    fun addLine() {
        val state = _uiState.value
        val account = state.account ?: return
        val amount = state.amount.toDoubleOrNull() ?: return
        if (amount <= 0) return
        suggestionsJob?.cancel()
        _uiState.update {
            it.copy(
                lines = it.lines + CashVoucherLine(
                    account = account,
                    remarks = it.remarks.trim(),
                    amount = amount,
                    orderNumber = if (variant == CashVoucherVariant.TRADING) it.order?.id.orEmpty() else "",
                    orderText = if (variant == CashVoucherVariant.TRADING) it.order?.orderNumber.orEmpty() else "",
                    trackedProductId = it.trackedProduct?.id.orEmpty(),
                    trackedProductName = it.trackedProduct?.label.orEmpty(),
                    // HO rows keep the branch they were added under, so one
                    // batch can carry different branches — like the web.
                    branchId = if (variant == CashVoucherVariant.HEAD_OFFICE) {
                        it.selectedBranch?.id?.toString().orEmpty()
                    } else "",
                    branchName = if (variant == CashVoucherVariant.HEAD_OFFICE) {
                        it.selectedBranch?.name.orEmpty()
                    } else "",
                    // Every row of an edited voucher must share its hashed id.
                    mtmId = if (it.isEditMode) it.editingMtmId else "",
                ),
                // The next line starts empty: a fresh customer/supplier, and
                // the order and tracked products that belonged to this one.
                account = null,
                order = null,
                trackedProducts = emptyList(),
                previousBalance = 0.0,
                remarks = "",
                amount = "",
                // The product belongs to the row just added, not to the next
                // one — the web clears it per row too.
                trackedProduct = null,
                remarkSuggestions = emptyList(),
            )
        }
    }

    /** Loads a pending line back into the form (and removes it from the batch). */
    fun editLine(index: Int) {
        _uiState.update { state ->
            val line = state.lines.getOrNull(index) ?: return@update state
            state.copy(
                account = line.account,
                remarks = line.remarks,
                amount = line.amount.toPlainAmount(),
                trackedProduct = line.trackedProductId.takeIf { it.isNotBlank() }
                    ?.let { SelectorOption(id = it, label = line.trackedProductName) },
                order = when {
                    line.orderNumber.isBlank() -> state.order
                    else -> OrderOption(
                        id = line.orderNumber,
                        orderNumber = line.orderText,
                        customerName = "",
                        productName = "",
                        rate = null,
                        remainingQty = null,
                    )
                },
                lines = state.lines.filterIndexed { i, _ -> i != index },
            )
        }
    }

    fun removeLine(index: Int) {
        _uiState.update {
            if (index !in it.lines.indices) it
            else it.copy(lines = it.lines.filterIndexed { i, _ -> i != index })
        }
    }

    fun submit() {
        val state = _uiState.value
        if (!state.canSave) return
        _uiState.update { it.copy(isSubmitting = true, message = null, isError = false, savedVoucherNo = null) }
        viewModelScope.launch {
            val result = when (state.variant) {
                CashVoucherVariant.HEAD_OFFICE -> {
                    val branch = state.selectedBranch!!
                    transactionRepository.submitHeadOfficeCashVoucher(
                        // Editing posts the same wrapped payload to api-update,
                        // carrying the voucher's hashed id.
                        endpoint = if (state.isEditMode) spec.headOfficeUpdateEndpoint else spec.headOfficeEndpoint,
                        branch = TxnSelection(branch.id.toString(), branch.name),
                        lines = state.lines,
                        mtmId = if (state.isEditMode) state.editingMtmId else "",
                    )
                }
                else -> transactionRepository.submitCashVoucherRows(
                    endpoint = if (state.isEditMode) spec.rowsUpdateEndpoint else spec.rowsEndpoint,
                    lines = state.lines,
                    trading = state.variant == CashVoucherVariant.TRADING,
                    firstRowExtras = if (state.isTiles) {
                        mapOf(
                            "discount" to (state.discount.toDoubleOrNull() ?: 0.0).toPlainAmount(),
                            "manual_voucher_no" to state.manualVoucherNo,
                        )
                    } else {
                        emptyMap()
                    },
                )
            }
            when (result) {
                is Resource.Success -> _uiState.update {
                    // The batch clears, and so does the picked account (and the
                    // Trading order that hangs off it): a saved voucher ends the
                    // matter, and the next entry starts from a fresh search
                    // rather than silently posting to whoever was left selected.
                    // Only the branch survives — it is the operator's own desk,
                    // not a per-voucher choice.
                    it.copy(
                        isSubmitting = false,
                        message = result.data,
                        isError = false,
                        // The voucher just written, for the View voucher popup.
                        savedVoucherNo = com.example.cashbookbd.data.repository.savedVoucherNo(result.data),
                        lines = emptyList(),
                        // Head Office keeps the account and the branch for
                        // the next voucher, as the web's form does; the
                        // other variants start from a fresh search.
                        account = if (state.variant == CashVoucherVariant.HEAD_OFFICE) it.account else null,
                        order = null,
                        trackedProduct = null,
                        remarks = "",
                        amount = "",
                        remarkSuggestions = emptyList(),
                        previousBalance = 0.0,
                        discount = "",
                        manualVoucherNo = "",
                        // An update ends the edit session too.
                        isEditMode = false,
                        editingMtmId = "",
                        search = "",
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

    /** "1200.0" → "1200", "1200.5" stays — for refilling the amount field. */
    private fun Double.toPlainAmount(): String =
        if (this % 1.0 == 0.0) toLong().toString() else toString()

    companion object {
        fun provideFactory(context: Context, spec: CashVoucherSpec) = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                CashVoucherViewModel(
                    spec = spec,
                    transactionRepository = ServiceLocator.provideTransactionRepository(appContext),
                    ledgerRepository = ServiceLocator.provideLedgerRepository(appContext),
                    invoiceRepository = ServiceLocator.provideInvoiceRepository(appContext),
                    reportRepository = ServiceLocator.provideReportRepository(appContext),
                    sessionManager = ServiceLocator.provideSessionManager(appContext),
                    sessionRepository = ServiceLocator.provideSessionRepository(appContext),
                    webApi = ServiceLocator.provideWebApi(appContext),
                )
            }
        }
    }
}

/**
 * The walkthrough key for one cash form, by kind and variant. The table keeps
 * a row per variant because they are different screens on the web, and a
 * clerk on a head-office branch should not be shown the trading video.
 */
private fun cashVoucherTutorialKey(spec: CashVoucherSpec, variant: CashVoucherVariant): String =
    if (spec.key == CashVoucherForms.payment.key) {
        when (variant) {
            CashVoucherVariant.TRADING -> com.example.cashbookbd.ui.components.TutorialScreens.CASH_PAYMENT_TRADING
            CashVoucherVariant.HEAD_OFFICE -> com.example.cashbookbd.ui.components.TutorialScreens.CASH_PAYMENT_HEAD_OFFICE
            CashVoucherVariant.GENERAL -> com.example.cashbookbd.ui.components.TutorialScreens.CASH_PAYMENT_GENERAL
        }
    } else {
        when (variant) {
            CashVoucherVariant.TRADING -> com.example.cashbookbd.ui.components.TutorialScreens.CASH_RECEIVED_TRADING
            CashVoucherVariant.HEAD_OFFICE -> com.example.cashbookbd.ui.components.TutorialScreens.CASH_RECEIVED_HEAD_OFFICE
            CashVoucherVariant.GENERAL -> com.example.cashbookbd.ui.components.TutorialScreens.CASH_RECEIVED_GENERAL
        }
    }

@Composable
fun CashVoucherScreen(
    spec: CashVoucherSpec,
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CashVoucherViewModel = viewModel(
        key = spec.key,
        factory = CashVoucherViewModel.provideFactory(LocalContext.current, spec)
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var openVoucher by remember { mutableStateOf<String?>(null) }
    openVoucher?.let { vrNo ->
        com.example.cashbookbd.ui.components.VoucherViewDialog(voucherNo = vrNo, onDismiss = { openVoucher = null })
    }

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    AuthenticatedShell(
        title = state.title,
        currentRoute = Routes.TRANSACTIONS,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
        // One route, four forms — so the key names the variant, as the web's
        // own pinned keys do.
        actions = {
            com.example.cashbookbd.ui.components.TutorialVideoLink(
                screenKey = cashVoucherTutorialKey(spec, state.variant),
            )
        },
    ) {
        // Design C: one figure in the blue zone, the fields on the sheet,
        // Save pinned in the bar below them.
        HeroSheet(
            modifier = Modifier.fillMaxSize(),
            hero = { FormHeroFigure(figure = com.example.cashbookbd.core.AmountFormat.format(state.total), caption = state.totalLabel) },
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ScreenGutter, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.field),
            ) {
                // The search row is gone (web b2135a8d): a voucher arrives from a
                // report's Edit, and this note says which one is open.
                if (state.isSearching) {
                    com.example.cashbookbd.ui.components.FieldHint(text = "Loading the voucher…")
                }
                if (state.isEditMode) {
                    com.example.cashbookbd.ui.components.FieldHint(
                        text = com.example.cashbookbd.navigation.VoucherEdit.note(state.search),
                    )
                }

                if (state.variant == CashVoucherVariant.HEAD_OFFICE) {
                    AppSelectDropdown(
                        label = "Select Branch",
                        options = state.branches.map { SelectorOption(id = it.id.toString(), label = it.name) },
                        selected = state.selectedBranch?.let { SelectorOption(id = it.id.toString(), label = it.name) },
                        onSelected = viewModel::onBranchSelected,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = if (state.isBranchesLoading) "Loading branches…" else "Select Branch",
                    )
                    state.branchesError?.let {
                        Text(it, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodySmall)
                    }
                }

                if (state.variant == CashVoucherVariant.TRADING) {
                    SearchableSelectDropdown(
                        selected = state.order?.let { SelectorOption(it.id, it.orderNumber, it.customerName) },
                        onSelected = viewModel::onOrderSelected,
                        search = viewModel::searchOrders,
                        label = "Select Order (Optional)",
                        placeholder = "Type 3+ chars to search…",
                        emptyText = "No order found",
                    )
                }

                SearchableLedgerDropdown(
                    selectedLedger = state.account?.let { LedgerDropdownItem(it.id.toIntOrNull() ?: 0, it.name, null) },
                    onLedgerSelected = { viewModel.onAccountSelected(TxnSelection(it.id.toString(), it.name)) },
                    searchLedgers = viewModel::searchAccounts,
                    label = "Select Account",
                )

                // `!= 0`, not `> 0`: a party in advance stands negative and must
                // still be seen — no line at all reads as owing nothing.
                if (state.isTiles && state.previousBalance != 0.0) {
                    Row(Modifier.fillMaxWidth()) {
                        Text("Previous Balance", fontWeight = AppFontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(com.example.cashbookbd.core.AmountFormat.format(state.previousBalance), fontWeight = AppFontWeight.SemiBold)
                    }
                }

                // Product tracking: where the branch runs tracking at all, the box
                // stays put for every party — "No Product" where this party has
                // nothing tracked (web 16d8de07). On a branch that has not heard
                // of tracking the list is always empty and the form never changes.
                if (state.trackedProducts.isNotEmpty() || state.alwaysShowProductField) {
                    AppSelectDropdown(
                        label = "Select Product (Optional)",
                        options = if (state.trackedProducts.isEmpty()) {
                            listOf(SelectorOption(id = "", label = "-- No Product --"))
                        } else {
                            listOf(SelectorOption(id = "", label = "None")) + state.trackedProducts
                        },
                        selected = state.trackedProduct,
                        onSelected = viewModel::onTrackedProductSelected,
                        placeholder = if (state.trackedProducts.isEmpty()) "-- No Product --" else "None",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                AppTextField(
                    value = state.remarks,
                    onValueChange = viewModel::onRemarksChange,
                    label = "Enter Remarks",
                    imeAction = ImeAction.Next,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (state.remarkSuggestions.isNotEmpty()) {
                    RemarkSuggestions(
                        suggestions = state.remarkSuggestions,
                        onPicked = viewModel::onSuggestionPicked,
                    )
                }

                AppTextField(
                    value = state.amount,
                    onValueChange = viewModel::onAmountChange,
                    label = "Amount (Tk.)",
                    imeAction = if (state.isTiles) ImeAction.Next else ImeAction.Done,
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (state.isTiles) {
                    AppTextField(
                        value = state.discount,
                        onValueChange = viewModel::onDiscountChange,
                        label = "Discount (Tk.)",
                        imeAction = ImeAction.Next,
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    // The arithmetic the desk does in its head.
                    if (state.previousBalance != 0.0) {
                        val amt = state.amount.toDoubleOrNull() ?: 0.0
                        val disc = state.discount.toDoubleOrNull() ?: 0.0
                        fun fmt(v: Double) = com.example.cashbookbd.core.AmountFormat.format(v)
                        Text(
                            "Current Balance = Previous Balance − Amount (Tk.) − Discount (Tk.)\n" +
                                "${fmt(state.previousBalance)} − ${fmt(amt)} − ${fmt(disc)} = ${fmt(state.previousBalance - amt - disc)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    AppTextField(
                        value = state.manualVoucherNo,
                        onValueChange = viewModel::onManualVoucherNoChange,
                        label = "Manual Voucher Number",
                        imeAction = ImeAction.Done,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                SecondaryButton(
                    text = "Add New",
                    onClick = viewModel::addLine,
                    enabled = state.canAdd,
                    icon = Icons.Filled.Add,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (state.lines.isNotEmpty()) {
                    VoucherLinesList(
                        lines = state.lines,
                        totalLabel = state.totalLabel,
                        onEdit = viewModel::editLine,
                        onRemove = viewModel::removeLine,
                        total = state.total,
                    )
                }
            }

            // Outside the scroll, so the result of a save is never off-screen.
            FormMessage(
                text = state.message,
                isError = state.isError,
                modifier = Modifier.padding(horizontal = ScreenGutter, vertical = 8.dp),
            )

            // The web prints the voucher it just saved; here the saved voucher
            // opens in a popup, until the next save or voucher search starts.
            state.savedVoucherNo?.let { vrNo ->
                SecondaryButton(
                    text = "${androidx.compose.ui.res.stringResource(com.example.cashbookbd.R.string.voucher_view_open)} — $vrNo",
                    onClick = { openVoucher = vrNo },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ScreenGutter),
                )
            }

            FormBottomBar(
                summary = {
                    // While Save is off, the bar names what it is waiting for.
                    val missing = state.saveBlocker()
                    if (missing != null) {
                        FormBarFigure(label = missing, value = "")
                    } else {
                        FormBarFigure(label = state.totalLabel, value = com.example.cashbookbd.core.AmountFormat.format(state.total))
                    }
                },
            ) {
                PrimaryButton(
                    text = if (state.isEditMode) "Update" else "Save",
                    onClick = viewModel::submit,
                    enabled = state.canSave,
                    isLoading = state.isSubmitting,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * What [CashVoucherUiState.canSave] is still waiting for, named by the
 * control's own label; null when nothing is missing. Mirrors that rule, adds none.
 */
private fun CashVoucherUiState.saveBlocker(): String? = when {
    canSave || isSubmitting -> null
    variant == CashVoucherVariant.HEAD_OFFICE && selectedBranch == null -> "Select Branch"
    lines.isEmpty() || canAdd -> "Add New"
    else -> null
}

/** Server remark suggestions under the field; tapping one fills it in. */
@Composable
private fun RemarkSuggestions(suggestions: List<String>, onPicked: (String) -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
            suggestions.take(5).forEachIndexed { index, suggestion ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.appColors.divider)
                Text(
                    text = suggestion,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPicked(suggestion) }
                        .padding(vertical = 8.dp),
                )
            }
        }
    }
}

/** The pending batch: one row per line, with edit/remove, and the running total. */
@Composable
private fun VoucherLinesList(
    lines: List<CashVoucherLine>,
    totalLabel: String,
    onEdit: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    total: Double,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        lines.forEachIndexed { index, line ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.appColors.divider)
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(line.account.name, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                    if (line.remarks.isNotBlank()) {
                        Text(
                            text = line.remarks,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                        )
                    }
                    if (line.orderText.isNotBlank()) {
                        Text(
                            text = "Order: ${line.orderText}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (line.trackedProductName.isNotBlank()) {
                        Text(
                            text = "Product: ${line.trackedProductName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    // The web's Project / Branch column on Head Office rows.
                    if (line.branchName.isNotBlank()) {
                        Text(
                            text = "Branch: ${line.branchName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = AmountFormat.format(line.amount),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = AppFontWeight.SemiBold,
                )
                IconButton(onClick = { onEdit(index) }) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit line", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = { onRemove(index) }) {
                    Icon(Icons.Filled.Close, contentDescription = "Remove line", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
        HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.outline)
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(totalLabel, fontWeight = AppFontWeight.Bold)
            Text(AmountFormat.format(total), fontWeight = AppFontWeight.Bold)
        }
    }
}
