package com.example.cashbookbd.ui.reports

import android.content.Context
import androidx.compose.ui.res.stringResource
import com.example.cashbookbd.R
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import com.example.cashbookbd.ui.components.AppLoader
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.showDatePicker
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.cashbookbd.core.VoucherAttachment
import com.example.cashbookbd.core.VoucherImages
import com.example.cashbookbd.data.repository.LedgerRepository
import com.example.cashbookbd.data.repository.ReportRepository
import com.example.cashbookbd.data.repository.SelectorRepository
import com.example.cashbookbd.data.repository.TradeLedgerKind
import com.example.cashbookbd.data.repository.TradeLedgerPaperColumn
import com.example.cashbookbd.data.repository.TradeLedgerReport
import com.example.cashbookbd.data.repository.TradeLedgerRow
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.report.ReportSelectorSource
import com.example.cashbookbd.report.matchHighlightRule
import com.example.cashbookbd.session.Settings
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.HighlightedText
import com.example.cashbookbd.ui.components.highlightBorderColor
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SearchableLedgerDropdown
import com.example.cashbookbd.ui.components.SearchableSelectDropdown
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.VoucherAttachmentsCell
import com.example.cashbookbd.ui.components.VoucherImageViewerDialog
import com.example.cashbookbd.ui.components.rememberHighlightRules
import com.example.cashbookbd.ui.reports.model.BranchOption
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.accents
import com.example.cashbookbd.ui.theme.appColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// The web table's columns, sized for a phone's horizontal scroll.
private val COL_SL = 44.dp
private val COL_CHALLAN = 112.dp
private val COL_PRODUCT = 190.dp
private val COL_VEHICLE = 130.dp
private val COL_QTY = 92.dp
private val COL_RATE = 84.dp
private val COL_TOTAL = 92.dp
private val COL_DISCOUNT = 88.dp
private val COL_PAYMENT = 92.dp
private val COL_BALANCE = 92.dp
private val COL_VOUCHER = 96.dp
private val COL_ACTION = 84.dp
private val COL_CHARGE = 96.dp

/** Real Estate's business type: its ledgers always show the three charge columns. */
private const val REAL_ESTATE_BUSINESS_TYPE_ID = 9

/** One screen column under its key, with what the footer writes beneath it. */
private class KeyedColumn(
    val key: String,
    val column: ReportColumn<TradeLedgerRow>,
    /** Null: the column has no total; the leading run of these carries the label. */
    val footer: ReportTableCell? = null,
)

/** Which screen column draws each field the paper can hold (web FIELD_TO_COLUMN). */
private val PAPER_FIELD_TO_COLUMN = mapOf(
    "sl" to "sl_number",
    "challan_no" to "challan_no",
    "challan_date" to "challan_no",
    "coa_name" to "product_name",
    "product_details_lines" to "product_name",
    "product_details_flat" to "product_name",
    "product_details_format" to "product_name",
    "product_lines" to "product_name",
    "qty_lines" to "quantity",
    "qty" to "quantity",
    "rate_lines" to "rate",
    "amount_lines" to "total",
    "amount" to "total",
    "service_charge" to "service_charge",
    "transportation" to "transportation",
    "tds_vat" to "tds_vat",
    "discount" to "discount",
    "received" to "received",
    "balance" to "balance",
    "vehicle_no" to "vehicle_no",
)

/** The ledger block's default pattern (web DEFAULT_LEDGER_PRODUCT_PATTERN). */
private const val DEFAULT_LEDGER_PRODUCT_PATTERN = "{coa_name}\n{products}\n[Vehicle No: {vehicle_no}]\n{notes}"

/**
 * Whether the paper prints the vehicle number inside its Product & Details
 * cell (web paperShowsVehicleInDetails, 76504ede): the ready-made blocks always
 * do; the composed column only where its pattern — its own or the default —
 * names {vehicle_no}. No saved paper: false.
 */
private fun paperShowsVehicleInDetails(paper: List<TradeLedgerPaperColumn>?): Boolean =
    paper?.any { c ->
        if (c.field == "product_details_format") {
            c.pattern.trim().ifEmpty { DEFAULT_LEDGER_PRODUCT_PATTERN }.contains("{vehicle_no}")
        } else {
            c.field in setOf("product_details_lines", "product_details_flat", "product_lines")
        }
    } == true

/**
 * Order and name the screen's columns by the paper (web applyPaperColumns).
 * [pool] is every column the screen can draw, the three charge columns
 * included. Fields with no screen column are skipped; the voucher image and
 * Action stay, last. Nothing matched: the screen's own [columns].
 */
private fun applyPaperColumns(
    columns: List<KeyedColumn>,
    pool: List<KeyedColumn>,
    paper: List<TradeLedgerPaperColumn>?,
): List<KeyedColumn> {
    if (paper == null) return columns
    val byKey = pool.associateBy { it.key }
    val picked = mutableListOf<KeyedColumn>()
    val seen = mutableSetOf<String>()
    for (field in paper) {
        val key = PAPER_FIELD_TO_COLUMN[field.field] ?: continue
        val column = byKey[key] ?: continue
        if (!seen.add(column.key)) continue
        val label = field.label.trim()
        picked += if (label.isNotEmpty()) {
            KeyedColumn(column.key, column.column.copy(header = label), column.footer)
        } else column
    }
    if (picked.isEmpty()) return columns
    return picked + columns.filter { it.key == "voucher_image" || it.key == "action" }
}

data class TradeLedgerUiState(
    val kind: TradeLedgerKind = TradeLedgerKind.PURCHASE,
    val branches: List<BranchOption> = emptyList(),
    val selectedBranch: BranchOption? = null,
    val isBranchesLoading: Boolean = false,
    /** Optional: blank runs branch-wide, the 2026-07-30 web change. */
    val account: LedgerDropdownItem? = null,
    val product: SelectorOption? = null,
    val search: String = "",
    val startDate: SimpleDate = SimpleDate.today(),
    val endDate: SimpleDate = SimpleDate.today(),

    val isLoading: Boolean = false,
    val error: String? = null,
    val hasApplied: Boolean = false,
    val report: TradeLedgerReport? = null,
    /**
     * The branch's saved ledger paper's columns, which the table follows
     * (web ledgerPaperColumns.ts). Null: no saved paper, the screen's own.
     */
    val paperColumns: List<TradeLedgerPaperColumn>? = null,
    /** Which branch [paperColumns] was read for. */
    val paperBranchId: Long? = null,

    // The web ACTION column's two real actions, behind their own permissions.
    val canApprove: Boolean = false,
    val canRemoveApproval: Boolean = false,
    /**
     * Sales only: raise a delivery challan — the dialog that names the driver,
     * then the printed paper (web 3f0ed2f2, behind the same `ledger.details`).
     */
    val canChallan: Boolean = false,
    /**
     * The row pencil, behind each ledger's own gate (SalesLedger.tsx:198-202,
     * PurchaseLedger.tsx:195-200, ReturnLedger.tsx:107,123): any one opens it.
     */
    val canEdit: Boolean = false,
    /** The row awaiting a confirm: the voucher and which action. */
    val pendingApprove: TradeLedgerRow? = null,
    val pendingRemoveApproval: TradeLedgerRow? = null,
    /** The row whose challan dialog is open. */
    val pendingChallan: TradeLedgerRow? = null,
    val isSavingChallan: Boolean = false,
    /** Saved and ready to print — the screen navigates to the paper and clears this. */
    val printChallanId: Long? = null,
    val busyVoucherId: Long? = null,
    val actionMessage: String? = null,

    val sessionExpired: Boolean = false,
) {
    val showActionColumn: Boolean get() = canApprove || canRemoveApproval || canChallan || canEdit

    /**
     * Web canShowEditAction: the permission, an unapproved voucher, and on the
     * Sales Ledger not a Credit Note (SalesLedger.tsx:1183).
     */
    fun showsEdit(row: TradeLedgerRow): Boolean =
        canEdit && !row.isApproved && !(kind == TradeLedgerKind.SALES && row.isCreditNote)

    val title: String
        get() = when (kind) {
            TradeLedgerKind.PURCHASE -> "Purchase Ledger"
            TradeLedgerKind.SALES -> "Sales Ledger"
            TradeLedgerKind.PURCHASE_RETURN -> "Purchase Return"
            TradeLedgerKind.SALES_RETURN -> "Sales Return"
        }

    /** The web's one wording difference in the money columns. */
    val paymentHeader: String
        get() = when (kind) {
            TradeLedgerKind.PURCHASE -> "PAYMENT"
            TradeLedgerKind.SALES -> "RECEIVED"
            TradeLedgerKind.PURCHASE_RETURN -> "PAID BACK"
            TradeLedgerKind.SALES_RETURN -> "REFUNDED"
        }
}

class TradeLedgerViewModel(
    private val kind: TradeLedgerKind,
    private val repository: com.example.cashbookbd.data.repository.TradeLedgerRepository,
    private val reportRepository: ReportRepository,
    private val ledgerRepository: LedgerRepository,
    private val selectorRepository: SelectorRepository,
    val settings: Settings?,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        TradeLedgerUiState(
            kind = kind,
            // The returns offer no approve pair: the return screen owns those
            // (ReturnLedger.tsx keeps print, challan and approve off).
            canApprove = !kind.isReturn && com.example.cashbookbd.session.Permissions.has(
                settings?.permissions, "cashbook.approved",
            ),
            canRemoveApproval = !kind.isReturn && com.example.cashbookbd.session.Permissions.has(
                settings?.permissions, "remove.approval",
            ),
            // The challan lives on the Sales Ledger, behind ledger.details —
            // the same permission the web's Print Challan icon answers to.
            canChallan = kind == TradeLedgerKind.SALES &&
                com.example.cashbookbd.session.Permissions.has(
                    settings?.permissions, "ledger.details",
                ),
            canEdit = com.example.cashbookbd.session.Permissions.hasAny(
                settings?.permissions,
                when (kind) {
                    TradeLedgerKind.SALES -> listOf("sales.edit", "cash.received.edit", "cash.payment.edit")
                    TradeLedgerKind.PURCHASE -> listOf("purchase.edit", "sales.edit", "cash.received.edit", "cash.payment.edit")
                    TradeLedgerKind.PURCHASE_RETURN -> listOf("purchase.create", "purchase.return.view")
                    TradeLedgerKind.SALES_RETURN -> listOf("sales.create", "sales.return")
                },
            ),
        )
    )
    val uiState: StateFlow<TradeLedgerUiState> = _uiState.asStateFlow()

    init {
        loadBranches()
    }

    private fun loadBranches() {
        _uiState.update { it.copy(isBranchesLoading = true) }
        viewModelScope.launch {
            when (val result = reportRepository.getBranches()) {
                is Resource.Success -> _uiState.update { state ->
                    val trDate = result.data.transactionDate
                    state.copy(
                        isBranchesLoading = false,
                        branches = result.data.branches,
                        // The user's own branch first, like the web default.
                        selectedBranch = state.selectedBranch
                            ?: result.data.branches.firstOrNull { it.id == settings?.branchId }
                            ?: result.data.branches.firstOrNull(),
                        startDate = trDate ?: state.startDate,
                        endDate = trDate ?: state.endDate,
                    )
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isBranchesLoading = false,
                        error = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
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

    fun onAccountSelected(account: LedgerDropdownItem?) = _uiState.update { it.copy(account = account) }
    fun onProductSelected(option: SelectorOption) = _uiState.update { it.copy(product = option) }
    fun onSearchChange(value: String) = _uiState.update { it.copy(search = value) }
    fun onStartDate(date: SimpleDate) = _uiState.update { it.copy(startDate = date) }
    fun onEndDate(date: SimpleDate) = _uiState.update { it.copy(endDate = date) }

    /** The web's Reset clears only the two optional pickers — not dates/search. */
    fun reset() = _uiState.update { it.copy(account = null, product = null) }

    suspend fun searchAccounts(query: String): Resource<List<LedgerDropdownItem>> =
        ledgerRepository.searchLedgers(query, acType = "3")

    suspend fun searchProducts(query: String): Resource<List<SelectorOption>> =
        selectorRepository.fetch(ReportSelectorSource.PRODUCT, query)

    fun apply() {
        val state = _uiState.value
        val branch = state.selectedBranch ?: return
        if (state.isLoading) return
        _uiState.update { it.copy(isLoading = true, error = null) }
        if (!kind.isReturn && state.paperBranchId != branch.id) loadPaper(branch.id)
        viewModelScope.launch {
            val result = repository.fetch(
                kind = kind,
                branchId = branch.id.toString(),
                ledgerId = state.account?.id?.toString(),
                productId = state.product?.id,
                startDate = state.startDate.toApi(),
                endDate = state.endDate.toApi(),
                search = state.search,
                groupByCategory = settings?.stockReportTypeGrouped == true,
            )
            when (result) {
                is Resource.Success -> _uiState.update {
                    it.copy(isLoading = false, hasApplied = true, report = result.data)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    /** The branch's saved paper, read once per branch; a failure keeps the screen's own columns. */
    private fun loadPaper(branchId: Long) {
        _uiState.update { it.copy(paperBranchId = branchId, paperColumns = null) }
        viewModelScope.launch {
            val paper = repository.fetchPaperColumns(kind, branchId.toString())
            _uiState.update { if (it.paperBranchId == branchId) it.copy(paperColumns = paper) else it }
        }
    }

    // ---- Row actions (the web ACTION column's approve pair) ---------------

    fun requestApprove(row: TradeLedgerRow) = _uiState.update { it.copy(pendingApprove = row) }
    fun requestRemoveApproval(row: TradeLedgerRow) =
        _uiState.update { it.copy(pendingRemoveApproval = row) }

    fun cancelAction() =
        _uiState.update {
            it.copy(pendingApprove = null, pendingRemoveApproval = null, pendingChallan = null)
        }

    // ---- The challan flow (web 3f0ed2f2 / api cf5e0808) --------------------

    fun requestChallan(row: TradeLedgerRow) = _uiState.update { it.copy(pendingChallan = row) }

    /**
     * Saves the challan details, then hands over to the printed paper.
     *
     * In that order, and only that order, like the web: a challan showing a
     * driver the sale does not hold would be a document nothing in the system
     * can account for afterwards. If the save fails the paper does not print.
     */
    fun confirmChallan(
        driverName: String,
        driverMobile: String,
        accName: String,
        truckFare: String,
    ) {
        val row = _uiState.value.pendingChallan ?: return
        if (_uiState.value.isSavingChallan) return
        _uiState.update { it.copy(isSavingChallan = true) }
        viewModelScope.launch {
            val result = repository.saveChallanDriver(
                voucherId = row.voucherId,
                driverName = driverName,
                driverMobile = driverMobile,
                accName = accName,
                truckFare = truckFare,
            )
            when (result) {
                is Resource.Success -> _uiState.update { state ->
                    // The row remembers what was just typed, so reopening the
                    // dialog shows the saved details without a re-fetch.
                    val updated = row.copy(
                        driverName = driverName.trim(),
                        driverMobile = driverMobile.trim(),
                        accName = accName.trim(),
                        truckFare = truckFare.trim(),
                    )
                    state.copy(
                        isSavingChallan = false,
                        pendingChallan = null,
                        printChallanId = row.voucherId,
                        report = state.report?.let { report ->
                            report.copy(
                                rows = report.rows.map {
                                    if (it.voucherId == row.voucherId) updated else it
                                },
                            )
                        },
                    )
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isSavingChallan = false,
                        actionMessage = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onChallanPrintHandled() = _uiState.update { it.copy(printChallanId = null) }

    /** Approval locks the voucher against editing — reached only via confirm. */
    fun confirmApprove() {
        val row = _uiState.value.pendingApprove ?: return
        runRowAction(row) { repository.approveVoucher(row.voucherId) }
    }

    fun confirmRemoveApproval() {
        val row = _uiState.value.pendingRemoveApproval ?: return
        runRowAction(row) { repository.removeApproval(row.voucherId, row.challanNo) }
    }

    private fun runRowAction(
        row: TradeLedgerRow,
        action: suspend () -> Resource<String>,
    ) {
        if (_uiState.value.busyVoucherId != null) return
        _uiState.update {
            it.copy(pendingApprove = null, pendingRemoveApproval = null, busyVoucherId = row.voucherId)
        }
        viewModelScope.launch {
            val result = action()
            _uiState.update {
                it.copy(
                    busyVoucherId = null,
                    actionMessage = when (result) {
                        is Resource.Success -> result.data
                        is Resource.Error -> result.message
                        Resource.Loading -> null
                    },
                    sessionExpired = it.sessionExpired ||
                        (result as? Resource.Error)?.isUnauthorized == true,
                )
            }
            // Whatever the outcome, re-fetch so the icons say what is now true.
            apply()
        }
    }

    fun onActionMessageShown() = _uiState.update { it.copy(actionMessage = null) }

    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context, kind: TradeLedgerKind) = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                TradeLedgerViewModel(
                    kind = kind,
                    repository = ServiceLocator.provideTradeLedgerRepository(appContext),
                    reportRepository = ServiceLocator.provideReportRepository(appContext),
                    ledgerRepository = ServiceLocator.provideLedgerRepository(appContext),
                    selectorRepository = ServiceLocator.provideSelectorRepository(appContext),
                    settings = ServiceLocator.provideSessionManager(appContext).state.value.settings,
                )
            }
        }
    }
}

/**
 * The web's Purchase/Sales Ledger verbatim: one row per voucher, the product
 * lines stacked inside it with their quantity/rate/total beside them, the
 * discount/payment/balance once per voucher, and the voucher-image chips at
 * the end. The web's Action icons (approve/print/edit) ride flows this app
 * keeps elsewhere, so the column is not drawn.
 */
@Composable
fun TradeLedgerScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    kind: TradeLedgerKind,
    modifier: Modifier = Modifier,
    viewModel: TradeLedgerViewModel = viewModel(
        key = "trade-ledger-$kind",
        factory = TradeLedgerViewModel.provideFactory(LocalContext.current, kind),
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val settings = viewModel.settings
    // Edit opens the voucher on its own screen, as the web row pencil does.
    val editor = com.example.cashbookbd.ui.components.rememberVoucherRowEditor(navController)

    var viewing by remember { mutableStateOf<VoucherAttachment?>(null) }

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }
    LaunchedEffect(state.actionMessage) {
        val message = state.actionMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.onActionMessageShown()
    }
    // Details saved — hand over to the paper.
    LaunchedEffect(state.printChallanId) {
        val id = state.printChallanId ?: return@LaunchedEffect
        viewModel.onChallanPrintHandled()
        navController.navigate(Routes.salesChallanPrint(id))
    }

    AuthenticatedShell(
        title = state.title,
        currentRoute = Routes.REPORTS,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppSelectDropdown(
                        label = "Select Branch",
                        options = state.branches.map { SelectorOption(it.id.toString(), it.name) },
                        selected = state.selectedBranch?.let { SelectorOption(it.id.toString(), it.name) },
                        onSelected = viewModel::onBranchSelected,
                        placeholder = if (state.isBranchesLoading) "Loading…" else "",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    SearchableLedgerDropdown(
                        selectedLedger = state.account,
                        onLedgerSelected = viewModel::onAccountSelected,
                        searchLedgers = viewModel::searchAccounts,
                        label = "Select Account (optional)",
                    )
                    SearchableSelectDropdown(
                        selected = state.product,
                        onSelected = viewModel::onProductSelected,
                        search = viewModel::searchProducts,
                        label = "Select Product (optional)",
                        emptyText = "No product found",
                    )
                    AppTextField(
                        value = state.search,
                        onValueChange = viewModel::onSearchChange,
                        label = "Search (order no or exact rate)",
                        modifier = Modifier.fillMaxWidth(),
                        // Enter runs the same Apply the button does (web e543ab32).
                        imeAction = androidx.compose.ui.text.input.ImeAction.Search,
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                            onSearch = { viewModel.apply() },
                        ),
                    )
                    DateRangeFields(state.startDate, state.endDate, viewModel::onStartDate, viewModel::onEndDate)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryButton(
                            text = "Apply",
                            onClick = viewModel::apply,
                            isLoading = state.isLoading,
                            modifier = Modifier.weight(1f),
                        )
                        SecondaryButton(
                            text = "Reset",
                            onClick = viewModel::reset,
                            enabled = !state.isLoading,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                when {
                    state.error != null -> Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(state.error!!, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center)
                        LinkButton(text = "Retry", onClick = viewModel::apply)
                    }

                    !state.hasApplied -> Box(
                        Modifier.fillMaxWidth().padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Choose your filters, then tap Apply.",
                            color = MaterialTheme.appColors.textOnScreenMuted,
                            textAlign = TextAlign.Center,
                        )
                    }

                    state.isLoading && state.report == null -> LoadingState()

                    state.report != null -> TradeLedgerTable(
                        state = state,
                        report = state.report!!,
                        settings = settings,
                        onOpenAttachment = { viewing = it },
                        onApprove = viewModel::requestApprove,
                        onRemoveApproval = viewModel::requestRemoveApproval,
                        onChallan = viewModel::requestChallan,
                        onEdit = { row -> editor.onEdit(row.editRow()) },
                    )
                }
            }
            SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
        }
    }

    viewing?.let { attachment ->
        VoucherImageViewerDialog(
            attachment = attachment,
            isLocalEnv = settings?.isLocalEnv == true,
            onDismiss = { viewing = null },
        )
    }

    // Approval locks the voucher against editing, so both directions ask
    // first and name the voucher, like the web's inline Yes/No.
    state.pendingApprove?.let { row ->
        com.example.cashbookbd.ui.components.AppAlertDialog(
            title = "Approve voucher?",
            message = "Approve ${row.challanNo}? An approved voucher can no longer be edited.",
            confirmText = "Approve",
            onConfirm = viewModel::confirmApprove,
            onDismiss = viewModel::cancelAction,
        )
    }
    state.pendingRemoveApproval?.let { row ->
        com.example.cashbookbd.ui.components.AppAlertDialog(
            title = "Remove approval?",
            message = "Withdraw the approval on ${row.challanNo}? The voucher becomes editable again.",
            confirmText = "Remove",
            onConfirm = viewModel::confirmRemoveApproval,
            onDismiss = viewModel::cancelAction,
            destructive = true,
        )
    }
    state.pendingChallan?.let { row ->
        ChallanDetailsDialog(
            row = row,
            saving = state.isSavingChallan,
            onCancel = viewModel::cancelAction,
            onConfirm = viewModel::confirmChallan,
        )
    }
}

/**
 * Names the driver on the way to printing a delivery challan (the web's
 * ChallanDriverDialog). It opens every time the challan is asked for, not only
 * when the boxes are empty — a driver's name is mistyped at the gate about as
 * often as it is missing, and the only other way to correct one is the voucher
 * edit screen, which means it never gets corrected. Blank is a real answer:
 * nothing is required, and the button only waits for the save in flight.
 */
@Composable
private fun ChallanDetailsDialog(
    row: TradeLedgerRow,
    saving: Boolean,
    onCancel: () -> Unit,
    onConfirm: (driverName: String, driverMobile: String, accName: String, truckFare: String) -> Unit,
) {
    // Seeded from the row when the dialog opens, then the typist's own.
    var name by remember(row.voucherId) { mutableStateOf(row.driverName) }
    var mobile by remember(row.voucherId) { mutableStateOf(row.driverMobile) }
    var account by remember(row.voucherId) { mutableStateOf(row.accName) }
    var fare by remember(row.voucherId) { mutableStateOf(row.truckFare) }

    com.example.cashbookbd.ui.components.AppDialog(
        title = "Delivery challan ${row.challanNo}".trim(),
        confirmText = "Save & Print",
        onConfirm = { onConfirm(name, mobile, account, fare) },
        onDismiss = onCancel,
        isLoading = saving,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (row.vehicleNo.isNotBlank()) {
                Text(
                    text = "Vehicle: ${row.vehicleNo}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.appColors.textOnScreenMuted,
                )
            }
            AppTextField(
                value = name,
                onValueChange = { name = it },
                label = "Driver Name",
                modifier = Modifier.fillMaxWidth(),
            )
            AppTextField(
                value = mobile,
                onValueChange = { mobile = it },
                label = "Driver Mobile",
                modifier = Modifier.fillMaxWidth(),
            )
            AppTextField(
                value = account,
                onValueChange = { account = it },
                label = "Bill To (হিসাব হবে)",
                modifier = Modifier.fillMaxWidth(),
            )
            // Text, not a number: an emptied box must stay empty. "Nobody
            // agreed a fare" and "the fare was nothing" print differently.
            AppTextField(
                value = fare,
                onValueChange = { v -> fare = v.filter { it.isDigit() || it == '.' } },
                label = "Truck Fare",
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun TradeLedgerTable(
    state: TradeLedgerUiState,
    report: TradeLedgerReport,
    settings: Settings?,
    onOpenAttachment: (VoucherAttachment) -> Unit,
    onApprove: (TradeLedgerRow) -> Unit,
    onRemoveApproval: (TradeLedgerRow) -> Unit,
    onChallan: (TradeLedgerRow) -> Unit,
    onEdit: (TradeLedgerRow) -> Unit,
) {
    val rules = rememberHighlightRules()
    // Branch → Invoice Setup → "Show Product Information in Ledger Details";
    // off, the lines go and Total carries the voucher's own sum (web 37342813).
    val showLines = settings?.ledgerShowProductDetails != false
    val showVoucher = settings?.showVoucherImage == true
    val isLocalEnv = settings?.isLocalEnv == true
    val green = MaterialTheme.appColors.success
    val red = MaterialTheme.appColors.dangerText
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    // A Credit Note's note names the invoice it credits and why (web SalesLedger).
    val creditNoteLabel = stringResource(R.string.creditnote_label)
    fun noteOf(r: TradeLedgerRow): String = if (r.isCreditNote) {
        listOf("$creditNoteLabel: ${r.creditNoteInvoiceNo}", r.creditNoteReason)
            .filter { it.isNotBlank() }.joinToString(" - ")
    } else r.note
    // The voucher whose popup is open, from a tap of its number.
    var openVoucher by remember { mutableStateOf<com.example.cashbookbd.ui.components.VoucherRef?>(null) }
    val opensVoucher = !state.kind.isReturn
    // The saved paper prints the vehicle inside Product & Details: so does the
    // screen (web 76504ede). Its own Vehicle column shows only where the paper
    // keeps one, or where there is no saved paper.
    val paper = if (state.kind.isReturn) null else state.paperColumns
    val vehicleInDetails = paperShowsVehicleInDetails(paper)

    val totals = report.totals
    fun totalCell(value: Double) = cellText(money(value), bold = true, align = TextAlign.End)
    val qtyFooter = totalCell(totals.quantity)
    val totalFooter = totalCell(totals.total)
    val discountFooter = totalCell(totals.discount)
    val paymentFooter = totalCell(totals.payment)
    val balanceFooter = totalCell(totals.balance)

    // The bill's charges (web 2384e3bb). A Real Estate branch always sees the
    // three; any other only the ones some row carries — no empty columns. The
    // returns carry none.
    val allChargeColumns: List<KeyedColumn> = if (state.kind.isReturn) emptyList() else listOf(
        Triple("service_charge", "SERVICE CHARGE", TradeLedgerRow::serviceCharge to totals.serviceCharge),
        Triple("transportation", "TRANSPORTATION", TradeLedgerRow::transportation to totals.transportation),
        Triple("tds_vat", "TDS / VAT", TradeLedgerRow::tdsVat to totals.tdsVat),
    ).map { (key, header, pick) ->
        val (value, total) = pick
        KeyedColumn(
            key,
            ReportColumn<TradeLedgerRow>(header, ReportColWidth.Fixed(COL_CHARGE), TextAlign.End) { r, _ ->
                val v = value(r)
                if (v != 0.0) cellText(AmountFormat.format(v)) else ReportTableCell.Empty
            },
            totalCell(total),
        )
    }
    val realEstate = settings?.businessTypeId == REAL_ESTATE_BUSINESS_TYPE_ID
    val chargeColumns = allChargeColumns.filter { c ->
        realEstate || report.rows.any { r ->
            when (c.key) {
                "service_charge" -> r.serviceCharge > 0
                "transportation" -> r.transportation > 0
                else -> r.tdsVat > 0
            }
        }
    }

    val columns = buildList {
        add(KeyedColumn("sl_number", ReportColumn<TradeLedgerRow>("SL. NO", ReportColWidth.Fixed(COL_SL), TextAlign.Center) { r, _ ->
            cellText(r.slNumber.toString())
        }, null))
        add(KeyedColumn("challan_no", ReportColumn<TradeLedgerRow>("CHAL. NO. & DATE", ReportColWidth.Fixed(COL_CHALLAN)) { r, _ ->
            ReportTableCell.Slot {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                    // Sales and Purchase open the voucher on a tap of its number,
                    // as the web does; the return ledgers' number stays plain there.
                    val no = r.challanNo.trim()
                    if (opensVoucher && no.isNotBlank() && no != "-") {
                        Text(
                            r.challanNo,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { openVoucher = com.example.cashbookbd.ui.components.VoucherRef(no, r.voucherId) },
                        )
                    } else {
                        Text(r.challanNo, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(r.challanDate, style = MaterialTheme.typography.bodySmall, color = muted, maxLines = 1)
                    // A return names the bill it is against, when it says.
                    if (r.refInvoiceNo.isNotBlank()) {
                        Text(r.refInvoiceNo, style = MaterialTheme.typography.labelSmall, color = muted, maxLines = 1)
                    }
                }
            }
        }, null))
        add(KeyedColumn("product_name", ReportColumn<TradeLedgerRow>("PRODUCT & DETAILS", ReportColWidth.Fixed(COL_PRODUCT)) { r, _ ->
            val note = noteOf(r)
            ReportTableCell.Slot {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                    if (r.partyName.isNotBlank()) {
                        Text(
                            text = r.partyName,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = AppFontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (showLines) r.lines.forEachIndexed { index, line ->
                        // A rule under every product line (web 50e5a4da): the
                        // stacked lines would otherwise read as one block beside
                        // the figures. The row's last line keeps its rule when a
                        // note follows, so the note stays part of the stack.
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = line.productLabel.ifBlank { "-" },
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (index < r.lines.lastIndex || note.isNotBlank()) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                )
                            }
                        }
                    }
                    // The vehicle, where the saved paper prints it in this cell.
                    if (vehicleInDetails && r.vehicleNo.isNotBlank()) {
                        Text(
                            text = "Vehicle No: ${r.vehicleNo}",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (note.isNotBlank()) {
                        // The voucher's note, boxed in a highlight rule's colour
                        // when one matches — as on the web.
                        HighlightedText(
                            text = note,
                            borderColor = highlightBorderColor(matchHighlightRule(note, rules)),
                            style = MaterialTheme.typography.labelSmall,
                            color = green,
                            maxLines = 2,
                        )
                    }
                }
            }
        }, null))
        add(KeyedColumn("vehicle_no", ReportColumn<TradeLedgerRow>(if (state.kind.isReturn) "VEHICLE" else "VEHICLE & ORDER", ReportColWidth.Fixed(COL_VEHICLE)) { r, _ ->
            if (r.vehicleNo.isBlank() && r.orderNumber.isBlank() && r.deliveryLocation.isBlank()) {
                ReportTableCell.Empty
            } else {
                ReportTableCell.Slot {
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                        if (r.vehicleNo.isNotBlank()) {
                            Text(r.vehicleNo, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                        }
                        if (r.orderNumber.isNotBlank()) {
                            Text(r.orderNumber, style = MaterialTheme.typography.labelSmall, color = green, maxLines = 1)
                        }
                        if (r.deliveryLocation.isNotBlank()) {
                            Text(r.deliveryLocation, style = MaterialTheme.typography.labelSmall, color = green, maxLines = 1)
                        }
                    }
                }
            }
        }, null))
        add(KeyedColumn("quantity", ReportColumn<TradeLedgerRow>("QUANTITY", ReportColWidth.Fixed(COL_QTY), TextAlign.End) { r, _ ->
            if (!showLines) cellText("-") else stackedCell(r) { line ->
                lineText("${money(line.quantity)} ${line.unitName}".trim())
            }
        }, qtyFooter))
        add(KeyedColumn("rate", ReportColumn<TradeLedgerRow>("RATE", ReportColWidth.Fixed(COL_RATE), TextAlign.End) { r, _ ->
            if (!showLines) cellText("-") else stackedCell(r) { line ->
                // A rate-and-total pair both at zero reads red, as on the web.
                lineText(money(line.rate), color = if (line.rate == 0.0 && line.total == 0.0) red else null)
            }
        }, ReportTableCell.Empty))
        add(KeyedColumn("total", ReportColumn<TradeLedgerRow>("TOTAL", ReportColWidth.Fixed(COL_TOTAL), TextAlign.End) { r, _ ->
            // One summary line per invoice reads the bill's own total (charges
            // included) for a purchase; the stacked per-line view stays the
            // lines themselves (web b8321400).
            if (!showLines) {
                cellText(money(if (state.kind == TradeLedgerKind.PURCHASE) r.billTotal else r.lines.sumOf { it.total }))
            } else stackedCell(r) { line ->
                lineText(money(line.total), color = if (line.rate == 0.0 && line.total == 0.0) red else null)
            }
        }, totalFooter))
        addAll(chargeColumns)
        add(KeyedColumn("discount", ReportColumn<TradeLedgerRow>("DISCOUNT", ReportColWidth.Fixed(COL_DISCOUNT), TextAlign.End) { r, _ ->
            // Purchase leaves an absent discount blank; Sales dashes a zero.
            when {
                r.discount == null -> ReportTableCell.Empty
                else -> cellText(money(r.discount!!))
            }
        }, discountFooter))
        add(KeyedColumn("received", ReportColumn<TradeLedgerRow>(state.paymentHeader, ReportColWidth.Fixed(COL_PAYMENT), TextAlign.End) { r, _ ->
            cellText(money(r.payment))
        }, paymentFooter))
        add(KeyedColumn("balance", ReportColumn<TradeLedgerRow>("BALANCE", ReportColWidth.Fixed(COL_BALANCE), TextAlign.End) { r, _ ->
            cellText(money(r.balance))
        }, balanceFooter))
        if (showVoucher) {
            add(KeyedColumn("voucher_image", ReportColumn<TradeLedgerRow>("VOUCHER", ReportColWidth.Fixed(COL_VOUCHER), TextAlign.Center) { r, _ ->
                val attachments = VoucherImages.attachments(
                    raw = r.voucherImage,
                    branchPad = r.branchId.padStart(4, '0').takeIf { r.branchId.isNotBlank() },
                )
                if (attachments.isEmpty()) {
                    ReportTableCell.Empty
                } else {
                    ReportTableCell.Slot {
                        VoucherAttachmentsCell(
                            attachments = attachments,
                            isLocalEnv = isLocalEnv,
                            onOpen = onOpenAttachment,
                        )
                    }
                }
            }, ReportTableCell.Empty))
        }
        if (state.showActionColumn) {
            add(KeyedColumn("action", ReportColumn<TradeLedgerRow>("ACTION", ReportColWidth.Fixed(COL_ACTION), TextAlign.Center) { r, _ ->
                if (r.challanNo.isBlank() || (r.voucherId <= 0L && !state.showsEdit(r))) {
                    ReportTableCell.Empty
                } else {
                    ReportTableCell.Slot {
                        ActionIcons(
                            row = r,
                            canApprove = state.canApprove,
                            canRemoveApproval = state.canRemoveApproval,
                            // A Credit Note delivers nothing: no challan for it.
                            canChallan = state.canChallan && !r.isCreditNote,
                            isBusy = state.busyVoucherId == r.voucherId,
                            canEdit = state.canEdit,
                            showEdit = state.showsEdit(r),
                            onApprove = onApprove,
                            onRemoveApproval = onRemoveApproval,
                            onChallan = onChallan,
                            onEdit = onEdit,
                        )
                    }
                }
            }, ReportTableCell.Empty))
        }
    }

    // The paper's order and headings, when the branch saved one.
    val shown = applyPaperColumns(columns, columns + allChargeColumns, paper)

    // The label spans the leading columns that carry no figure; every other
    // column writes its own total (or nothing) under itself.
    val footer = buildList {
        val lead = shown.takeWhile { it.footer == null }.size
        val label = cellText(if (state.kind.isReturn) "Grand Total" else "Total", bold = true)
        if (lead > 0) add(ReportFooterCell(label, colSpan = lead))
        shown.drop(lead).forEachIndexed { index, c ->
            // A paper that opens on a figure still names the row, in its first cell.
            val cell = if (lead == 0 && index == 0) label else c.footer ?: ReportTableCell.Empty
            add(ReportFooterCell(cell))
        }
    }

    ReportTable(
        columns = shown.map { it.column },
        data = report.rows,
        footerRows = if (report.rows.isEmpty()) emptyList() else listOf(footer),
        // A return with nothing in the range is a fact, not a failure.
        noDataMessage = if (state.kind.isReturn) "এই সময়ের মধ্যে কোনো রিটার্ন পাওয়া যায়নি।" else "No data found",
        scrollable = false,
    )

    openVoucher?.let { voucher ->
        com.example.cashbookbd.ui.components.VoucherViewDialog(
            voucher = voucher,
            onDismiss = { openVoucher = null },
        )
    }
}

/**
 * The web ACTION column: approve (red tick, green circle once approved),
 * remove-approval (amber ✕, only on approved rows), the challan, and Edit
 * (pencil) — or, on an approved row the user could otherwise edit, the amber
 * lock in place of the green circle (web VoucherActionButtons showApprovedLock).
 * The web's print icon stays on the web.
 */
@Composable
private fun ActionIcons(
    row: TradeLedgerRow,
    canApprove: Boolean,
    canRemoveApproval: Boolean,
    canChallan: Boolean,
    isBusy: Boolean,
    canEdit: Boolean,
    showEdit: Boolean,
    onApprove: (TradeLedgerRow) -> Unit,
    onRemoveApproval: (TradeLedgerRow) -> Unit,
    onChallan: (TradeLedgerRow) -> Unit,
    onEdit: (TradeLedgerRow) -> Unit,
) {
    val showApprovedLock = canEdit && row.isApproved && !showEdit
    Row(
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isBusy) {
            AppLoader(
                modifier = Modifier.size(18.dp),
            )
            return@Row
        }
        if (canApprove && row.voucherId > 0L && !showApprovedLock) {
            if (row.isApproved) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Approved",
                    tint = MaterialTheme.appColors.success,
                    modifier = Modifier.size(20.dp),
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Approve voucher",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .size(20.dp)
                        .clickable { onApprove(row) },
                )
            }
        }
        if (canRemoveApproval && row.isApproved && row.voucherId > 0L) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Remove approval",
                tint = MaterialTheme.accents.amber,
                modifier = Modifier
                    .size(20.dp)
                    .clickable { onRemoveApproval(row) },
            )
        }
        // The web's blue truck: name the driver, then print the paper.
        if (canChallan) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = "Print Challan",
                tint = MaterialTheme.accents.blue,
                modifier = Modifier
                    .size(20.dp)
                    .clickable { onChallan(row) },
            )
        }
        if (showEdit) {
            Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = "Edit",
                tint = MaterialTheme.accents.blue,
                modifier = Modifier
                    .size(20.dp)
                    .clickable { onEdit(row) },
            )
        }
        if (showApprovedLock) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = "Approved — locked for editing",
                tint = MaterialTheme.accents.amber,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** What Edit needs to find the row's voucher screen (web buildVoucherActionRow). */
private fun TradeLedgerRow.editRow() = com.example.cashbookbd.navigation.VoucherEditRow(
    vrNo = challanNo.trim(),
    editVrNo = editVrNo,
    isApproved = isApproved,
    combinedNumber = combinedNumber,
    invoiceWorkflow = invoiceWorkflow,
)

/** A stacked numeric cell: one line per product detail, end-aligned. */
private fun stackedCell(
    row: TradeLedgerRow,
    line: @Composable (com.example.cashbookbd.data.repository.TradeLedgerLine) -> Unit,
): ReportTableCell = if (row.lines.isEmpty()) {
    ReportTableCell.Empty
} else {
    ReportTableCell.Slot {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.End,
        ) {
            row.lines.forEachIndexed { index, detail ->
                line(detail)
                // The same rule as the product cell, so each line's figures
                // sit beside the line they belong to rather than in a block.
                if (index < row.lines.lastIndex) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun lineText(text: String, color: androidx.compose.ui.graphics.Color? = null) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = color ?: androidx.compose.ui.graphics.Color.Unspecified,
        textAlign = TextAlign.End,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** The web's thousandSeparator: separators from AmountFormat, zero as "-". */
private fun money(value: Double): String =
    if (value == 0.0) "-" else AmountFormat.format(value)

private fun pickTradeDate(context: Context, initial: SimpleDate, onPicked: (SimpleDate) -> Unit) {
    showDatePicker(context, initial, onPicked)
}
