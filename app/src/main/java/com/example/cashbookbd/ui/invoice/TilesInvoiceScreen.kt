package com.example.cashbookbd.ui.invoice

import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import com.example.cashbookbd.ui.components.RowIconButton

import androidx.compose.ui.res.stringResource
import com.example.cashbookbd.R
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.ui.theme.Spacing
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material3.HorizontalDivider
import com.example.cashbookbd.ui.components.UnsavedChangesGuard
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import com.example.cashbookbd.ui.components.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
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
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jAsArr
import com.example.cashbookbd.core.jAsObj
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jObjects
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.repository.savedVoucherId
import com.example.cashbookbd.data.remote.WebApi
import com.example.cashbookbd.data.repository.LedgerRepository
import com.example.cashbookbd.data.repository.StockShortageWarning
import com.example.cashbookbd.data.repository.TransactionRepository
import com.example.cashbookbd.data.repository.parseInvoiceEdit
import com.example.cashbookbd.data.repository.parseStockShortage
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.navigation.VoucherEdit
import com.example.cashbookbd.navigation.VoucherEditTarget
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.AppDateField
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.FormBottomBar
import com.example.cashbookbd.ui.components.FormHeroFigure
import com.example.cashbookbd.ui.components.HeroSheet
import com.example.cashbookbd.ui.components.SearchableLedgerDropdown
import com.example.cashbookbd.ui.components.SearchableSelectDropdown
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.StockShortageDialog
import com.example.cashbookbd.ui.reports.DateField
import com.example.cashbookbd.ui.reports.LogoutOnExpiry
import com.example.cashbookbd.ui.reports.SnackOnMessage
import com.example.cashbookbd.ui.reports.kitMoney
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.AppShape
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonArray
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The cash head: a cash sale is settled in full and carries no balance. */
private const val CASH_HEAD = "17"

/** Tiles and Sanitary's own Sales and Purchase invoices (web 6db6ffe6 / 2c8b7254). */
enum class TilesInvoiceKind(
    val title: String,
    val endpoint: String,
    val partyLabel: String,
    val amountLabel: String,
    /** A sale or a purchase return: the party ends up owing more. */
    val partyOwes: Boolean,
    /** Lines are filled with the sales price (else the cost). */
    val salesPriced: Boolean,
    val isReturn: Boolean = false,
    /** A return names the invoice it reverses ("sales"/"purchase"). */
    val returnPrefix: String = "",
) {
    // A tiles sale posts through the Electronics store; the purchase through Trading's.
    SALES("Sales Invoice", "electronics/sales/store", "Select Customer", "Received Amount", partyOwes = true, salesPriced = true),
    PURCHASE("Purchase Invoice", "trading/purchase/api-store", "Select Supplier", "Payment Amount", partyOwes = false, salesPriced = false),
    // Web bbe848f7: the two returns of the tiles shop, with the four manual figures.
    SALES_RETURN("Sales Return", "sales-return/api-store", "Select Customer", "Payment Amount", partyOwes = false, salesPriced = true, isReturn = true, returnPrefix = "sales"),
    PURCHASE_RETURN("Purchase Return", "purchase-return/api-store", "Select Supplier", "Received Amount", partyOwes = true, salesPriced = false, isReturn = true, returnPrefix = "purchase"),
}

/** One product as the dropdown carries it (label_3 cost, label_4 sale, label_5 unit). */
data class TilesProduct(
    val id: String,
    val name: String,
    val code: String,
    val unit: String,
    val purchasePrice: Double,
    val salesPrice: Double,
    val measurement: String,
    val measurementUnit: String,
    val packageSize: String,
    val packageUnit: String,
) {
    /** The search wording: "CODE — NAME", or the bare name when there is no code. */
    val dropdownLabel: String
        get() = com.example.cashbookbd.core.ProductLabel.of(code, name)
}

data class TilesLine(
    val product: TilesProduct,
    val qty: Double,
    val price: Double,
    val warehouseId: String,
    val warehouseName: String,
) {
    /** "CODE - NAME" when the product has a code, the bare name when not — the paper's shape. */
    val label: String get() = if (product.code.isNotBlank()) "${product.code} - ${product.name}" else product.name
}

data class TilesInvoiceUiState(
    val kind: TilesInvoiceKind = TilesInvoiceKind.SALES,
    val branch: CurrentBranchInfo? = null,
    val party: LedgerDropdownItem? = null,
    val previousBalance: Double = 0.0,
    val amount: String = "",
    val amountManual: Boolean = false,
    val discount: String = "",
    val notes: String = "",
    val serviceCharge: String = "",
    val tdsAmount: String = "",
    val transportationAmt: String = "",
    /** A purchase's Carrying Inward (coa4 197/198, the mirror of Carrying Outward). */
    val carryingInwardAmt: String = "",
    val serviceLabels: Map<Int, String> = emptyMap(),
    val manualVoucherNo: String = "",
    val manualVoucherDate: SimpleDate? = null,
    val manualChallanNo: String = "",
    val manualChallanDate: SimpleDate? = null,
    /** "1" this invoice takes the stock; "0" a delivery will. */
    val deductsStock: String = "1",
    val referrerId: String = "",
    /** A return's original invoice number and date. */
    val invoiceNo: String = "",
    val invoiceDate: SimpleDate? = null,
    val trackedProducts: List<SelectorOption> = emptyList(),
    val trackedProduct: SelectorOption? = null,
    val warehouses: List<TilesWarehouse> = emptyList(),
    // The line being written.
    val product: TilesProduct? = null,
    val qty: String = "",
    val price: String = "",
    val warehouse: TilesWarehouse? = null,
    val editIndex: Int? = null,
    val lines: List<TilesLine> = emptyList(),
    /** Opened from a report's Edit: the voucher being rewritten (Save → Update). */
    val editingVrNo: String? = null,
    val editLoading: Boolean = false,
    /** A quotation being turned into this sale (web ?quotation=<id>); its id rides the save. */
    val quotation: com.example.cashbookbd.ui.quotation.QuotationPrefill? = null,
    /** Set once an invoice from a quotation is saved: offers the way back to it. */
    val savedQuotationId: Long? = null,
    /** The voucher the last Save wrote: offers "View voucher" until the next entry starts. */
    val savedVoucher: com.example.cashbookbd.ui.components.VoucherRef? = null,
    /** The sales order this sale is raised from: customer, products and rates are its own. */
    val order: SalesOrderLock? = null,
    val isSaving: Boolean = false,
    val shortage: StockShortageWarning? = null,
    val message: String? = null,
    val sessionExpired: Boolean = false,
) {
    val isSales: Boolean get() = kind == TilesInvoiceKind.SALES
    val isCash: Boolean get() = party?.id?.toString() == CASH_HEAD

    /** A tiles branch without "Have Warehouse" keeps one godown, picked for it. */
    val singleWarehouse: Boolean get() = branch?.isTilesBranch == true && branch.haveWarehouse.not()

    /** The server rounds sales and purchase totals, not returns. */
    val linesTotal: Double
        get() = lines.sumOf { it.qty * it.price }.let {
            if (kind == TilesInvoiceKind.SALES || kind == TilesInvoiceKind.PURCHASE) AmountFormat.branchMoney(it) else it
        }

    private fun n(s: String) = s.toDoubleOrNull() ?: 0.0

    /** Sales: the lines plus service charge, TDS and transport. Purchase: the
     *  lines plus Carrying Inward, the TDS/VAT head and Service Charge — the
     *  same three the tiles sale carries on the way out. A return carries no
     *  charges, as on the web. */
    val billAmount: Double
        get() = linesTotal + when (kind) {
            TilesInvoiceKind.SALES -> n(serviceCharge) + n(tdsAmount) + n(transportationAmt)
            TilesInvoiceKind.PURCHASE -> n(carryingInwardAmt) + n(tdsAmount) + n(serviceCharge)
            else -> 0.0
        }

    /** What a cash party settles: the bill net of discount, never below nought. */
    val payable: String get() = Math.max(0.0, billAmount - n(discount)).let { Math.round(it).toString() }

    /**
     * Sales, Purchase Return:  Total Tk. = Previous Balance + Current Invoice − Discount − Amount
     * Purchase, Sales Return:  Total Tk. = Previous Balance − Current Invoice + Discount + Amount
     * (the party's ledger term by term, debit − credit; a supplier we owe stands negative).
     */
    val totalTk: Double
        get() = if (kind.partyOwes) previousBalance + billAmount - n(discount) - n(amount)
        else previousBalance - billAmount + n(discount) + n(amount)
}

class TilesInvoiceViewModel(
    private val kind: TilesInvoiceKind,
    private val api: WebApi,
    private val ledgers: LedgerRepository,
    private val transactions: TransactionRepository,
    /** Set when opened from the Orders list: the sales order's id and its number. */
    private val orderId: String = "",
    private val orderNo: String = "",
) : ViewModel() {

    private val _uiState = MutableStateFlow(TilesInvoiceUiState(kind = kind))
    val uiState: StateFlow<TilesInvoiceUiState> = _uiState.asStateFlow()
    private var productCache: Map<String, TilesProduct> = emptyMap()

    init {
        viewModelScope.launch {
            val branch = CurrentBranchCache.load(api)
            val warehouses = loadTilesWarehouses(api)
            val mine = warehouses.filter { it.branchId == branch?.id }
            val default = mine.firstOrNull { it.isDefault } ?: mine.firstOrNull()
            _uiState.update { s ->
                s.copy(branch = branch, warehouses = warehouses, warehouse = if (s.copy(branch = branch).singleWarehouse) default else s.warehouse)
            }
            // Opened from a report's Edit (after the warehouses, which name the lines).
            val target = when (kind) {
                TilesInvoiceKind.SALES -> VoucherEditTarget.SALES
                TilesInvoiceKind.PURCHASE -> VoucherEditTarget.PURCHASE
                TilesInvoiceKind.SALES_RETURN -> VoucherEditTarget.SALES_RETURN
                TilesInvoiceKind.PURCHASE_RETURN -> VoucherEditTarget.PURCHASE_RETURN
            }
            VoucherEdit.take(target)?.let { loadForEdit(it) }
            if (kind == TilesInvoiceKind.SALES) {
                com.example.cashbookbd.ui.quotation.QuotationInvoice.take()?.let { applyQuotation(it, default?.id) }
                if (orderId.isNotBlank()) loadOrder(default?.id.orEmpty())
            }
        }
        if (kind == TilesInvoiceKind.SALES || kind == TilesInvoiceKind.PURCHASE) {
            viewModelScope.launch {
                // The charge heads' own names (coa4 42 / 41 / 197-198 / 198),
                // named by the account each posts to rather than by a word here.
                val body = (api.post("settings/service-list", JsonObject()) as? Resource.Success)?.data
                val list = body?.get("data").jAsArr() ?: body?.get("data").jAsObj()?.get("data").jAsArr()
                val labels = list?.jObjects().orEmpty().mapNotNull { o -> o.jStr("id").toIntOrNull()?.let { it to o.jStr("name") } }.toMap()
                _uiState.update { it.copy(serviceLabels = labels) }
            }
        }
    }

    /**
     * Web TilesBusinessSales' quotation effect: the remaining lines land as if
     * typed, the branch's own godown on each; the quote's one discount and one
     * VAT land on Discount and TDS / VAT (the server sends both only before the
     * first invoice). The customer is the one the confirm step picked, if any.
     */
    private fun applyQuotation(q: com.example.cashbookbd.ui.quotation.QuotationPrefill, godownId: String?) {
        // The web waits for the branch godown; a branch with none never fills.
        if (godownId.isNullOrBlank()) {
            _uiState.update { it.copy(message = "This branch has no godown, so the quotation's lines could not be filled.") }
            return
        }
        val lines = q.items.map { i -> lineOf(i.productId, i.productName, i.productCode, "", i.qty, i.rate, godownId) }
        _uiState.update { s ->
            s.copy(
                quotation = q,
                lines = lines,
                discount = if (q.discount != 0.0) plain(q.discount) else "",
                tdsAmount = if (q.vat > 0) plain(q.vat) else s.tdsAmount,
                notes = q.notes.ifBlank { s.notes },
            )
        }
        q.customer?.let { onParty(it) } ?: syncCashAmount()
    }

    /**
     * Web TilesBusinessSales' order effect: the order's party becomes the
     * customer and every line still open lands at the ordered rate, out of the
     * branch's own godown.
     */
    private suspend fun loadOrder(godownId: String) {
        val r = api.get("invoice/order/search", mapOf("q" to orderNo.ifBlank { orderId }, "order_type" to "2"))
        val body = (r as? Resource.Success)?.data
        val rows = body?.get("data").jAsArr() ?: body?.get("data").jAsObj()?.get("data").jAsArr()
        val o = rows?.jObjects().orEmpty().firstOrNull { it.jStr("value") == orderId }
        val partyId = o?.jStr("party_id")?.toIntOrNull()
        if (o == null || partyId == null) {
            _uiState.update { it.copy(message = "Could not load that order.", sessionExpired = (r as? Resource.Error)?.isUnauthorized == true) }
            return
        }
        val order = SalesOrderLock(orderId, o.jStr("label").ifBlank { orderNo }, parseOrderItems(o))
        _uiState.update { s ->
            s.copy(
                order = order,
                lines = order.items.filter { it.remaining > 0 }
                    .map { lineOf(it.productId, it.name, it.code, it.unit, it.remaining, it.rate, godownId) },
            )
        }
        onParty(LedgerDropdownItem(partyId, o.jStr("label_2"), null))
    }

    /** The voucher being rewritten: its hashed id, and what the form does not show. */
    private var editMtmId: String = ""
    private var editVrNo: String = ""
    private var editOrderId: String = ""
    private var editOrderText: String = ""
    private var editInvoiceNo: String = ""
    private var editInvoiceDate: String = ""

    private fun lineOf(id: String, name: String, code: String, unit: String, qty: Double, price: Double,
                       warehouseId: String, measurement: String = "", measurementUnit: String = "",
                       packageSize: String = "", packageUnit: String = ""): TilesLine {
        val product = TilesProduct(id, name, code, unit, 0.0, 0.0, measurement, measurementUnit, packageSize, packageUnit)
        val warehouseName = _uiState.value.warehouses.firstOrNull { it.id == warehouseId }?.name.orEmpty()
        return TilesLine(product, qty, price, warehouseId, warehouseName)
    }

    private fun editDate(raw: String): SimpleDate? =
        SimpleDate.fromApi(raw.take(10)) ?: SimpleDate.fromDisplay(raw)

    /**
     * Loads a saved voucher the way the web's Tiles screens search: a sale on
     * the Electronics edit, a purchase on Trading's, a return on its own.
     */
    private suspend fun loadForEdit(vrNo: String) {
        _uiState.update { it.copy(editLoading = true) }
        if (kind.isReturn) {
            val r = api.postEnvelope("${kind.returnPrefix}-return/api-edit", JsonObject().apply { addProperty("invoiceNo", vrNo) })
            val p = (r as? Resource.Success)?.data?.jPayload()
            if (p == null || p.jStr("vr_no").isBlank()) {
                val msg = (r as? Resource.Error)?.message ?: (r as? Resource.Success)?.data?.let { WebApi.messageOf(it) }
                _uiState.update { it.copy(editLoading = false, message = msg?.ifBlank { null } ?: "Return not found.", sessionExpired = (r as? Resource.Error)?.isUnauthorized == true) }
                return
            }
            editMtmId = p.jStr("mtmId")
            editVrNo = p.jStr("vr_no")
            _uiState.update { s ->
                s.copy(
                    editLoading = false,
                    editingVrNo = editVrNo,
                    party = LedgerDropdownItem(p.jStr("account").toIntOrNull() ?: 0, p.jStr("accountName"), null),
                    amount = p.jStr("netpayment"),
                    amountManual = true,
                    discount = p.jNum("discount").takeIf { it > 0 }?.let(::plain).orEmpty(),
                    invoiceNo = p.jStr("invoice_no"),
                    invoiceDate = editDate(p.jStr("invoice_date")),
                    notes = p.jStr("notes"),
                    manualVoucherNo = p.jStr("manual_voucher_no"),
                    manualVoucherDate = editDate(p.jStr("manual_voucher_date")),
                    manualChallanNo = p.jStr("manual_challan_no"),
                    manualChallanDate = editDate(p.jStr("manual_challan_date")),
                    lines = p.get("products").jAsArr()?.jObjects().orEmpty().map { l ->
                        lineOf(l.jStr("product"), l.jStr("product_name"), l.jStr("product_code"), l.jStr("unit"),
                            l.jNum("qty"), l.jNum("price"), "")
                    },
                )
            }
            loadEditBalance(p.jStr("account"))
            return
        }
        val sales = kind == TilesInvoiceKind.SALES
        val body = JsonObject().apply {
            addProperty("invoiceNo", vrNo)
            if (sales) addProperty("salesType", VoucherEdit.salesType(vrNo))
            else addProperty("purchaseType", VoucherEdit.purchaseType(vrNo))
        }
        val endpoint = if (sales) "electronics/sales/edit" else "trading/purchase/api-edit"
        val parsed = when (val r = api.postEnvelope(endpoint, body)) {
            is Resource.Success -> parseInvoiceEdit(r.data, sales)
            is Resource.Error -> r
            Resource.Loading -> return
        }
        val e = (parsed as? Resource.Success)?.data
        if (e == null) {
            _uiState.update { it.copy(editLoading = false, message = (parsed as? Resource.Error)?.message, sessionExpired = (parsed as? Resource.Error)?.isUnauthorized == true) }
            return
        }
        editMtmId = e.mtmId
        editVrNo = vrNo
        editOrderId = e.purchaseOrderId
        editOrderText = e.purchaseOrderText
        editInvoiceNo = e.invoiceNo
        editInvoiceDate = e.invoiceDate
        _uiState.update { s ->
            s.copy(
                editLoading = false,
                editingVrNo = vrNo,
                party = LedgerDropdownItem(e.partyId.toIntOrNull() ?: 0, e.partyName, null),
                // A sale reloads the cash debited; a purchase its netpayment (web).
                amount = if (sales) plain(e.cashDebit) else e.netPayment,
                amountManual = true,
                discount = if (e.discount > 0) plain(e.discount) else "",
                notes = e.notes,
                serviceCharge = if (e.serviceCharge > 0) plain(e.serviceCharge) else "",
                tdsAmount = if (e.tdsAmount > 0) plain(e.tdsAmount) else "",
                transportationAmt = if (e.transportationAmt > 0) plain(e.transportationAmt) else "",
                carryingInwardAmt = if (e.carryingInwardAmt > 0) plain(e.carryingInwardAmt) else "",
                manualVoucherNo = e.manualVoucherNo,
                manualVoucherDate = editDate(e.manualVoucherDate),
                manualChallanNo = e.manualChallanNo,
                manualChallanDate = editDate(e.manualChallanDate),
                deductsStock = e.deductsStock,
                referrerId = e.referrerId,
                order = e.salesOrder,
                trackedProduct = e.trackedProductId.takeIf { it.isNotBlank() }?.let { SelectorOption(it, "Product $it") },
                lines = e.lines.map { l ->
                    lineOf(l.productId, l.name, l.code, l.unit, l.qty, l.price, l.warehouseId,
                        l.measurement, l.measurementUnit, l.packageSize, l.packageUnit)
                },
            )
        }
        loadEditBalance(e.partyId)
    }

    /** The party's balance without this voucher in it (`exclude_mtm_id`), as the web asks. */
    private suspend fun loadEditBalance(partyId: String) {
        if (partyId.isBlank() || partyId == CASH_HEAD) return
        val r = api.get("trading/cash/received/previous-balance", mapOf("account" to partyId, "exclude_mtm_id" to editMtmId, "allow_negative" to "1"))
        val bal = (r as? Resource.Success)?.data?.jPayload()?.jNum("balance") ?: 0.0
        _uiState.update { it.copy(previousBalance = bal) }
        if (kind == TilesInvoiceKind.PURCHASE) {
            val products = transactions.fetchTrackedProducts("purchase", partyId).map { (pid, name) -> SelectorOption(pid, name) }
            _uiState.update { s ->
                s.copy(
                    trackedProducts = products,
                    trackedProduct = s.trackedProduct?.let { t -> products.firstOrNull { it.id == t.id } ?: t },
                )
            }
        }
    }

    suspend fun searchParties(q: String) = ledgers.searchLedgers(q, acType = "3")

    suspend fun searchProducts(q: String): Resource<List<SelectorOption>> {
        if (q.isBlank()) return Resource.Success(emptyList())
        return when (val r = api.get("product/ddl/list", mapOf("q" to q.trim()), emptyOnNotFound = true)) {
            is Resource.Success -> {
                val body = r.data
                val arr = body.get("data").jAsArr() ?: body.get("data").jAsObj()?.get("data").jAsArr()
                val products = arr?.jObjects().orEmpty().map { o ->
                    TilesProduct(
                        id = o.jStr("value"), name = o.jStr("label"), code = o.jStr("code"), unit = o.jStr("label_5"),
                        purchasePrice = o.jNum("label_3"), salesPrice = o.jNum("label_4"),
                        measurement = o.jStr("measurement"), measurementUnit = o.jStr("measurement_unit"),
                        packageSize = o.jStr("package_size"), packageUnit = o.jStr("package_unit"),
                    )
                }
                productCache = products.associateBy { it.id }
                Resource.Success(products.map { SelectorOption(it.id, it.dropdownLabel, it.unit) })
            }
            is Resource.Error -> r
            Resource.Loading -> Resource.Loading
        }
    }

    fun onParty(item: LedgerDropdownItem?) {
        _uiState.update {
            it.copy(
                party = item, previousBalance = 0.0, amountManual = false,
                // Cleared for anyone but cash: a credit bill has taken nothing yet.
                amount = "", trackedProduct = null,
            )
        }
        syncCashAmount()
        val id = item?.id?.toString() ?: return
        if (id != CASH_HEAD) {
            viewModelScope.launch {
                // The party's own balance WITH its sign (debit − credit).
                val r = api.get("trading/cash/received/previous-balance", mapOf("account" to id, "exclude_mtm_id" to "", "allow_negative" to "1"))
                val bal = (r as? Resource.Success)?.data?.jPayload()?.jNum("balance") ?: 0.0
                _uiState.update { s -> if (s.party?.id?.toString() == id) s.copy(previousBalance = bal) else s }
            }
            if (kind == TilesInvoiceKind.PURCHASE) {
                viewModelScope.launch {
                    val products = transactions.fetchTrackedProducts("purchase", id).map { (pid, name) -> SelectorOption(pid, name) }
                    _uiState.update { it.copy(trackedProducts = products) }
                }
            }
        }
    }

    /** A cash party's amount is forced onto the payable and the box is shut. */
    private fun syncCashAmount() = _uiState.update { s -> if (s.isCash) s.copy(amount = s.payable) else s }

    fun onAmount(v: String) = _uiState.update { if (it.isCash) it else it.copy(amount = v.decimalOnly(), amountManual = true) }
    fun onDiscount(v: String) { _uiState.update { it.copy(discount = v.decimalOnly()) }; syncCashAmount() }
    fun onNotes(v: String) = _uiState.update { it.copy(notes = v) }
    fun onServiceCharge(v: String) { _uiState.update { it.copy(serviceCharge = v.decimalOnly()) }; syncCashAmount() }
    fun onTds(v: String) { _uiState.update { it.copy(tdsAmount = v.decimalOnly()) }; syncCashAmount() }
    fun onTransport(v: String) { _uiState.update { it.copy(transportationAmt = v.decimalOnly()) }; syncCashAmount() }
    fun onCarryingInward(v: String) { _uiState.update { it.copy(carryingInwardAmt = v.decimalOnly()) }; syncCashAmount() }
    fun onManualVoucherNo(v: String) = _uiState.update { it.copy(manualVoucherNo = v) }
    fun onManualVoucherDate(d: SimpleDate) = _uiState.update { it.copy(manualVoucherDate = d) }
    fun onManualChallanNo(v: String) = _uiState.update { it.copy(manualChallanNo = v) }
    fun onManualChallanDate(d: SimpleDate) = _uiState.update { it.copy(manualChallanDate = d) }
    fun onDeductOnDelivery(on: Boolean) = _uiState.update { it.copy(deductsStock = if (on) "0" else "1") }
    fun onReferrer(id: String) = _uiState.update { it.copy(referrerId = id) }
    fun onInvoiceNo(v: String) = _uiState.update { it.copy(invoiceNo = v) }
    fun onInvoiceDate(d: SimpleDate) = _uiState.update { it.copy(invoiceDate = d) }
    fun onTracked(o: SelectorOption) = _uiState.update { it.copy(trackedProduct = o.takeIf { t -> t.id.isNotBlank() }) }

    fun onProduct(option: SelectorOption) {
        val p = productCache[option.id] ?: return
        // A sale (and its return) fills the sales price; a purchase the cost.
        // A product with no price yet leaves the box empty, not 0.
        val price = if (kind.salesPriced) p.salesPrice else p.purchasePrice
        _uiState.update { it.copy(product = p, price = if (price > 0) plain(price) else "") }
    }

    /** One of the order's own products: what it has open, at its rate. */
    fun onOrderProduct(option: SelectorOption) = _uiState.update { s ->
        val i = s.order?.item(option.id) ?: return@update s
        s.copy(
            product = TilesProduct(i.productId, i.name, i.code, i.unit, 0.0, 0.0, "", "", "", ""),
            qty = if (i.remaining > 0) plain(i.remaining) else "", price = plain(i.rate),
        )
    }

    fun onQty(v: String) = _uiState.update { it.copy(qty = v.decimalOnly()) }
    fun onPrice(v: String) = _uiState.update { it.copy(price = v.decimalOnly()) }
    fun onWarehouse(o: SelectorOption) = _uiState.update { s -> s.copy(warehouse = s.warehouses.firstOrNull { it.id == o.id }) }

    /**
     * One line per product (a second line of it is a slip at the counter), and
     * on a sale nothing goes out under what it cost.
     */
    fun addOrUpdateLine() {
        val s = _uiState.value
        val p = s.product
        val qty = s.qty.toDoubleOrNull() ?: 0.0
        val price = s.price.toDoubleOrNull() ?: 0.0
        val problem = when {
            p == null -> "Please select a product."
            qty <= 0 -> "Please enter a valid quantity."
            price <= 0 -> "Please enter a valid price."
            s.lines.withIndex().any { (i, l) -> i != s.editIndex && l.product.id == p.id } -> "This product is already added."
            s.order?.over(p.id, qty) != null -> s.order.over(p.id, qty)?.let { "${it.name}: only ${plain(it.remaining)} left on this order." }
            s.isSales && p.purchasePrice > 0 && price < p.purchasePrice ->
                "Sales price cannot be below the purchase price (${plain(p.purchasePrice)})."
            else -> null
        }
        if (problem != null || p == null) {
            _uiState.update { it.copy(message = problem) }
            return
        }
        val line = TilesLine(p, qty, price, s.warehouse?.id.orEmpty(), s.warehouse?.name.orEmpty())
        _uiState.update {
            it.copy(
                lines = if (it.editIndex != null) it.lines.mapIndexed { i, l -> if (i == it.editIndex) line else l } else it.lines + line,
                product = null, qty = "", price = "", editIndex = null, savedVoucher = null,
            )
        }
        syncCashAmount()
    }

    fun editLine(index: Int) = _uiState.update { s ->
        val l = s.lines.getOrNull(index) ?: return@update s
        s.copy(product = l.product, qty = plain(l.qty), price = plain(l.price), editIndex = index,
            warehouse = s.warehouses.firstOrNull { it.id == l.warehouseId } ?: s.warehouse)
    }

    fun removeLine(index: Int) {
        _uiState.update { it.copy(lines = it.lines.filterIndexed { i, _ -> i != index }, editIndex = null) }
        syncCashAmount()
    }

    fun reset() = _uiState.update {
        editMtmId = ""; editVrNo = ""; editOrderId = ""; editOrderText = ""; editInvoiceNo = ""; editInvoiceDate = ""
        TilesInvoiceUiState(
            kind = kind, branch = it.branch, warehouses = it.warehouses, serviceLabels = it.serviceLabels,
            // One store all day: the warehouse stays between bills.
            warehouse = it.warehouse,
        )
    }

    fun save(allowNegative: Boolean = false) {
        val s = _uiState.value
        // A double tap (or the shortage dialog's Continue) must not post twice.
        if (s.isSaving) return
        val party = s.party
        val problem = when {
            party == null -> "Please select an account."
            (s.discount.toDoubleOrNull() ?: 0.0) < 0 -> "Discount amount must be 0 or greater."
            s.lines.isEmpty() -> if (s.isSales) "Please add some products." else "Please add products information!"
            else -> null
        }
        if (problem != null || party == null) {
            _uiState.update { it.copy(message = problem) }
            return
        }
        _uiState.update { it.copy(isSaving = true, shortage = null) }
        viewModelScope.launch {
            val editing = editMtmId.isNotBlank()
            val editedVrNo = editVrNo
            val endpoint = when {
                !editing -> kind.endpoint
                kind.isReturn -> "${kind.returnPrefix}-return/api-update"
                kind == TilesInvoiceKind.SALES -> "electronics/sales/update"
                else -> "trading/purchase/api-update"
            }
            val payload = buildPayload(s, party, allowNegative).apply {
                if (editing) {
                    addProperty("mtmId", editMtmId)
                    if (!kind.isReturn) addProperty("searchInvoice", editVrNo)
                    if (kind == TilesInvoiceKind.PURCHASE) {
                        // The purchase screen shows no order or bill box; what
                        // the voucher had goes back as it came.
                        addProperty("purchaseOrderNumber", editOrderId)
                        addProperty("purchaseOrderText", editOrderText)
                        addProperty("invoice_no", editInvoiceNo)
                        addProperty("invoice_date", editInvoiceDate)
                    }
                }
            }
            when (val r = api.postEnvelope(endpoint, payload)) {
                is Resource.Success -> {
                    val body = r.data
                    val shortage = parseStockShortage(body)
                    when {
                        shortage != null -> _uiState.update { it.copy(isSaving = false, shortage = shortage) }
                        body.get("success")?.let { it.isJsonPrimitive && !it.asBoolean } == true ->
                            _uiState.update { it.copy(isSaving = false, message = WebApi.messageOf(body).ifBlank { "The invoice could not be saved." }) }
                        else -> {
                            val vr = body.jPayload().jStr("vr_no")
                            val quotationId = s.quotation?.quotationId
                            // An update may answer without vr_no: the voucher is the one being edited.
                            val savedVr = vr.ifBlank { if (editing) editedVrNo else "" }.ifBlank { null }
                                ?.let { com.example.cashbookbd.ui.components.VoucherRef(it, body.jPayload().savedVoucherId()) }
                            reset()
                            _uiState.update {
                                it.copy(isSaving = false, savedQuotationId = quotationId, savedVoucher = savedVr, message = if (vr.isNotBlank()) "Voucher No.: $vr" else body.jStr("message").ifBlank { "Invoice saved." })
                            }
                        }
                    }
                }
                is Resource.Error -> _uiState.update { it.copy(isSaving = false, message = r.message, sessionExpired = r.isUnauthorized) }
                Resource.Loading -> Unit
            }
        }
    }

    private fun buildPayload(s: TilesInvoiceUiState, party: LedgerDropdownItem, allowNegative: Boolean): JsonObject =
        if (kind.isReturn) returnPayload(s, party) else invoicePayload(s, party, allowNegative)

    /** The return writers' body: table_data of {code, qty, price, godown}. */
    private fun returnPayload(s: TilesInvoiceUiState, party: LedgerDropdownItem) = JsonObject().apply {
        addProperty("supplier_id", party.id.toString())
        addProperty("${kind.returnPrefix}_invoice_number", s.invoiceNo)
        addProperty("${kind.returnPrefix}_invoice_date", s.invoiceDate?.toApi().orEmpty())
        addProperty("total", s.linesTotal)
        addProperty("discount", s.discount.toDoubleOrNull() ?: 0.0)
        // A whole return on credit is normal: an untouched box saves as 0.
        addProperty("netpayment", s.amount.ifBlank { "0" })
        addProperty("notes", s.notes)
        addProperty("manual_voucher_no", s.manualVoucherNo)
        addProperty("manual_voucher_date", s.manualVoucherDate?.toApi().orEmpty())
        addProperty("manual_challan_no", s.manualChallanNo)
        addProperty("manual_challan_date", s.manualChallanDate?.toApi().orEmpty())
        add(
            "table_data",
            JsonArray().apply {
                s.lines.forEach { l ->
                    add(
                        JsonObject().apply {
                            l.product.id.toLongOrNull()?.let { addProperty("code", it) } ?: addProperty("code", l.product.id)
                            addProperty("qty", l.qty)
                            addProperty("price", l.price)
                            addProperty("godown", l.warehouseId)
                        },
                    )
                }
            },
        )
    }

    private fun invoicePayload(s: TilesInvoiceUiState, party: LedgerDropdownItem, allowNegative: Boolean) = JsonObject().apply {
        addProperty("mtmId", "")
        addProperty("account", party.id.toString())
        addProperty("accountName", party.name)
        // An untouched amount saves as 0: a whole bill on credit is normal here.
        val amount = s.amount.ifBlank { "0" }
        if (s.isSales) {
            addProperty("receivedAmt", amount)
            addProperty("discountAmt", s.discount.toDoubleOrNull() ?: 0.0)
            addProperty("serviceCharge", s.serviceCharge.toDoubleOrNull() ?: 0.0)
            addProperty("tdsAmount", s.tdsAmount.toDoubleOrNull() ?: 0.0)
            addProperty("transportationAmt", s.transportationAmt.toDoubleOrNull() ?: 0.0)
            addProperty("invoice_deducts_stock", s.deductsStock)
            addProperty("referrer_id", s.referrerId)
            // Absent on an edit, the server keeps the order the invoice has.
            s.order?.let {
                addProperty("salesOrderNumber", it.id)
                // An edit keeps the form it was written on, so only a new one says.
                if (editMtmId.isBlank()) addProperty("invoice_workflow", "tiles")
            }
            // Sent only when converting a quotation; absent leaves an edit's link as it was.
            s.quotation?.let { addProperty("quotation_id", it.quotationId) }
        } else {
            addProperty("paymentAmt", amount)
            addProperty("discountAmt", s.discount.toDoubleOrNull() ?: 0.0)
            // The three charges a tiles purchase bill can carry, on the same
            // heads the sale uses on the way out (web 5bfe8ab8).
            addProperty("carryingInwardAmt", s.carryingInwardAmt.toDoubleOrNull() ?: 0.0)
            addProperty("tdsAmount", s.tdsAmount.toDoubleOrNull() ?: 0.0)
            addProperty("serviceCharge", s.serviceCharge.toDoubleOrNull() ?: 0.0)
            addProperty("purchaseOrderNumber", "")
            addProperty("purchaseOrderText", "")
            addProperty("invoice_no", "")
            addProperty("invoice_date", "")
            s.trackedProduct?.id?.toLongOrNull()?.let { addProperty("trackedProductId", it) } ?: add("trackedProductId", JsonNull.INSTANCE)
        }
        addProperty("notes", s.notes)
        addProperty("manual_voucher_no", s.manualVoucherNo)
        addProperty("manual_voucher_date", s.manualVoucherDate?.toApi().orEmpty())
        addProperty("manual_challan_no", s.manualChallanNo)
        addProperty("manual_challan_date", s.manualChallanDate?.toApi().orEmpty())
        if (allowNegative) addProperty("allow_negative", true)
        add(
            "products",
            JsonArray().apply {
                s.lines.forEachIndexed { i, l ->
                    add(
                        JsonObject().apply {
                            addProperty("id", System.currentTimeMillis() + i)
                            l.product.id.toLongOrNull()?.let { addProperty("product", it) } ?: addProperty("product", l.product.id)
                            addProperty("product_name", l.product.name)
                            addProperty("product_code", l.product.code)
                            addProperty("serial_no", "")
                            addProperty("unit", l.product.unit)
                            addProperty("qty", l.qty)
                            addProperty("price", l.price)
                            addProperty("warehouse", l.warehouseId)
                            if (s.isSales) {
                                l.product.measurement.takeIf { it.isNotBlank() }?.let { addProperty("measurement", it) }
                                l.product.measurementUnit.takeIf { it.isNotBlank() }?.let { addProperty("measurement_unit", it) }
                                l.product.packageSize.takeIf { it.isNotBlank() }?.let { addProperty("package_size", it) }
                                l.product.packageUnit.takeIf { it.isNotBlank() }?.let { addProperty("package_unit", it) }
                            }
                        },
                    )
                }
            },
        )
    }

    fun dismissShortage() = _uiState.update { it.copy(shortage = null) }
    fun confirmShortage() = save(allowNegative = true)
    fun onMessageShown() = _uiState.update { it.copy(message = null) }
    fun dismissSavedVoucher() = _uiState.update { it.copy(savedVoucher = null) }
    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context, kind: TilesInvoiceKind, orderId: String = "", orderNo: String = "") = viewModelFactory {
            initializer {
                val app = context.applicationContext
                TilesInvoiceViewModel(
                    kind, ServiceLocator.provideWebApi(app), ServiceLocator.provideLedgerRepository(app),
                    ServiceLocator.provideTransactionRepository(app), orderId, orderNo,
                )
            }
        }
    }
}

private fun String.decimalOnly(): String = filterIndexed { i, c -> c.isDigit() || (c == '.' && !take(i).contains('.')) }
private fun plain(v: Double): String = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()

@Composable
fun TilesInvoiceScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    kind: TilesInvoiceKind,
    orderId: String = "",
    orderNo: String = "",
    viewModel: TilesInvoiceViewModel = viewModel(
        key = "tiles-${kind.name}",
        factory = TilesInvoiceViewModel.provideFactory(LocalContext.current, kind, orderId, orderNo),
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val sessionContext = LocalContext.current
    val session by remember { ServiceLocator.provideSessionManager(sessionContext.applicationContext) }.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var showReferrer by remember { mutableStateOf(false) }
    var openVoucher by remember { mutableStateOf<com.example.cashbookbd.ui.components.VoucherRef?>(null) }
    LogoutOnExpiry(state.sessionExpired, viewModel::onSessionExpiredHandled, onLogout)
    openVoucher?.let { voucher ->
        com.example.cashbookbd.ui.components.VoucherViewDialog(voucher = voucher, onDismiss = { openVoucher = null })
    }
    SnackOnMessage(state.message, snackbar, viewModel::onMessageShown)

    state.shortage?.let {
        StockShortageDialog(warning = it, action = "sell", onCancel = viewModel::dismissShortage, onContinue = viewModel::confirmShortage)
    }
    if (showReferrer) {
        ReferrerPickerDialog(state.referrerId, viewModel::onReferrer) { showReferrer = false }
    }

    UnsavedChangesGuard(dirty = !state.isSaving && (state.lines.isNotEmpty() || state.notes.isNotBlank()))

    AuthenticatedShell(title = kind.title, currentRoute = Routes.INVOICES, navController = navController, onLogout = onLogout) {
        Box(Modifier.fillMaxSize()) {
            // Design C: the bill in the blue zone, the fields on the sheet,
            // Save and Reset pinned in the bar below them.
            HeroSheet(
                modifier = Modifier.fillMaxSize(),
                hero = { FormHeroFigure(figure = kitMoney(state.billAmount), caption = "Current Invoice") },
            ) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = ScreenGutter, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.field),
            ) {
                // Forms Setup "Both": this is the Tiles & Sanitary form; the row
                // swaps to Order Management. Returns, and a sale raised from an
                // order or a quotation, have none.
                if (kind == TilesInvoiceKind.SALES || kind == TilesInvoiceKind.PURCHASE) {
                    InvoiceWorkflowSwitchRow(
                        sales = kind == TilesInvoiceKind.SALES,
                        current = InvoiceWorkflow.TILES,
                        hidden = state.editingVrNo != null || state.editLoading ||
                            orderId.isNotBlank() || state.order != null || state.quotation != null,
                        navController = navController,
                    )
                }
                if (state.editLoading) {
                    com.example.cashbookbd.ui.components.FieldHint(text = "Loading the voucher…")
                }
                state.editingVrNo?.let { vrNo ->
                    com.example.cashbookbd.ui.components.FieldHint(text = VoucherEdit.note(vrNo))
                }
                state.order?.let { SalesOrderBanner(it) }
                state.quotation?.let { q ->
                    Text("From quotation ${q.quotationNo} Rev ${q.revision}", fontWeight = AppFontWeight.SemiBold)
                    if (q.isExpired) {
                        val until = SimpleDate.fromApi(q.validUntil.take(10))?.toDisplay().orEmpty()
                        Text("Expired (valid until $until)", color = MaterialTheme.appColors.dangerText, fontWeight = AppFontWeight.SemiBold)
                    }
                    if (state.party == null) {
                        com.example.cashbookbd.ui.components.FieldHint(text = "Confirm the customer of this quotation before saving.")
                    }
                }
                state.savedQuotationId?.let { qid ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Invoice saved from the quotation.", modifier = Modifier.weight(1f))
                        LinkButton(text = "Back to quotation", onClick = { navController.navigate(com.example.cashbookbd.quotation.QuotationMenu.view(qid)) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        SearchableLedgerDropdown(
                            selectedLedger = state.party,
                            onLedgerSelected = viewModel::onParty,
                            searchLedgers = viewModel::searchParties,
                            label = kind.partyLabel,
                            // The customer belongs to the order that brought them in.
                            enabled = state.order == null,
                        )
                    }
                    // Web QuickCustomerModal: a new customer / supplier, picked at once.
                    QuickAddPartyButton(
                        supplier = kind == TilesInvoiceKind.PURCHASE || kind == TilesInvoiceKind.PURCHASE_RETURN,
                        onSaved = { p -> viewModel.onParty(LedgerDropdownItem(p.id.toIntOrNull() ?: 0, p.name, null)) },
                        enabled = state.order == null,
                    )
                    // Who recommended the sale: the switch alone, uncaptioned —
                    // the name lives in the popup. It always opens the popup.
                    // Branch → Invoice Setup may leave it out; a saved reference still goes back.
                    if (state.isSales && session.settings?.showSalesReference != false) {
                        Switch(checked = state.referrerId.isNotBlank(), onCheckedChange = { showReferrer = true }, modifier = Modifier.padding(start = 8.dp))
                    }
                }

                val branch = state.branch
                if (kind.isReturn) {
                    val which = if (kind.returnPrefix == "sales") "Sales" else "Purchase"
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppTextField(state.invoiceNo, viewModel::onInvoiceNo, label = "$which Invoice Number", imeAction = ImeAction.Next, modifier = Modifier.weight(1f))
                        DateField("$which Invoice Date", state.invoiceDate, viewModel::onInvoiceDate, Modifier.weight(1f))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // The shared fields keep their name on the border once a
                    // value is in, so these rows need no private field of their own.
                    AppTextField(
                        value = state.manualVoucherNo,
                        onValueChange = viewModel::onManualVoucherNo,
                        label = branch?.label("manual_voucher_no_label", "Memo No.") ?: "Memo No.",
                        imeAction = ImeAction.Next, modifier = Modifier.weight(1f),
                    )
                    AppDateField(
                        placeholder = "dd/mm/yyyy",
                        label = branch?.label("manual_voucher_date_label", "Memo Date") ?: "Memo Date",
                        date = state.manualVoucherDate,
                        onPicked = viewModel::onManualVoucherDate,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTextField(
                        value = state.manualChallanNo,
                        onValueChange = viewModel::onManualChallanNo,
                        label = branch?.label("manual_challan_no_label", "Challan No") ?: "Challan No",
                        imeAction = ImeAction.Next, modifier = Modifier.weight(1f),
                    )
                    AppDateField(
                        placeholder = "dd/mm/yyyy",
                        label = branch?.label("manual_challan_date_label", "Challan Date") ?: "Challan Date",
                        date = state.manualChallanDate,
                        onPicked = viewModel::onManualChallanDate,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTextField(
                        state.amount, viewModel::onAmount, label = kind.amountLabel, keyboardType = KeyboardType.Decimal,
                        enabled = !state.isCash, imeAction = ImeAction.Next, modifier = Modifier.weight(1f),
                    )
                    AppTextField(state.discount, viewModel::onDiscount, label = "Discount Amount", keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next, modifier = Modifier.weight(1f))
                }
                // The notes written before (web TilesBusiness* datalist).
                SuggestTextField(
                    value = state.notes,
                    onValueChange = viewModel::onNotes,
                    label = "Notes",
                    path = if (kind == TilesInvoiceKind.SALES || kind == TilesInvoiceKind.SALES_RETURN) {
                        com.example.cashbookbd.data.repository.SUGGESTIONS_SALES
                    } else {
                        com.example.cashbookbd.data.repository.SUGGESTIONS_PURCHASE
                    },
                    field = "notes",
                    modifier = Modifier.fillMaxWidth(),
                )

                if (state.isSales) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppTextField(state.serviceCharge, viewModel::onServiceCharge, label = state.serviceLabels[42] ?: "Service Charge", keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next, modifier = Modifier.weight(1f))
                        AppTextField(state.tdsAmount, viewModel::onTds, label = state.serviceLabels[41] ?: "TDS", keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next, modifier = Modifier.weight(1f))
                    }
                    AppTextField(state.transportationAmt, viewModel::onTransport, label = state.serviceLabels[198] ?: "Transportation", keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next, modifier = Modifier.fillMaxWidth())
                    // Offered only where the branch deducts stock on delivery.
                    if (branch?.deductStockOnDelivery == true || state.deductsStock == "0") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Deduct stock on delivery", fontWeight = AppFontWeight.SemiBold)
                                Text(
                                    "On: the stock leaves the godown when the delivery is posted. Off: this invoice takes the stock now, as it always has.",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textMuted,
                                )
                            }
                            Switch(checked = state.deductsStock == "0", onCheckedChange = viewModel::onDeductOnDelivery)
                        }
                    }
                } else if (kind == TilesInvoiceKind.PURCHASE) {
                    // The three charges a tiles purchase bill carries, the same
                    // heads the sale uses on the way out (web 5bfe8ab8), each
                    // named by the account it posts to.
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppTextField(state.carryingInwardAmt, viewModel::onCarryingInward, label = state.serviceLabels[197] ?: "Carrying Inward", keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next, modifier = Modifier.weight(1f))
                        AppTextField(state.tdsAmount, viewModel::onTds, label = state.serviceLabels[41] ?: "TDS / VAT", keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next, modifier = Modifier.weight(1f))
                    }
                    AppTextField(state.serviceCharge, viewModel::onServiceCharge, label = state.serviceLabels[42] ?: "Service Charge", keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next, modifier = Modifier.fillMaxWidth())
                }
                if (!state.isSales && kind == TilesInvoiceKind.PURCHASE && !state.isCash && state.trackedProducts.isNotEmpty()) {
                    AppSelectDropdown(
                        "Product (optional)", listOf(SelectorOption("", "Not applicable")) + state.trackedProducts,
                        state.trackedProduct, viewModel::onTracked,
                    )
                }

                // ---- The line being written ----
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val order = state.order
                        if (order != null) {
                            // Only this order's products, each with what is left of it.
                            val options = order.items.map {
                                SelectorOption(it.productId, "${com.example.cashbookbd.core.ProductLabel.of(it.code, it.name)} (${plain(it.remaining)} ${it.unit})")
                            }
                            AppSelectDropdown("Select Product", options, options.firstOrNull { it.id == state.product?.id }, viewModel::onOrderProduct)
                        } else {
                            SearchableSelectDropdown(
                                selected = state.product?.let {
                                    SelectorOption(it.id, it.dropdownLabel, it.unit)
                                },
                                onSelected = viewModel::onProduct,
                                search = viewModel::searchProducts,
                                label = "Select Product",
                                placeholder = "Search product",
                                emptyText = "No product found",
                            )
                        }
                        if (!state.singleWarehouse) {
                            val options = state.warehouses.map { SelectorOption(it.id, it.name) }
                            AppSelectDropdown("Select Warehouse", options, state.warehouse?.let { SelectorOption(it.id, it.name) }, viewModel::onWarehouse)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppTextField(state.qty, viewModel::onQty, label = "Quantity" + (state.product?.unit?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""), keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next, modifier = Modifier.weight(1f))
                            AppTextField(state.price, viewModel::onPrice, label = if (state.isSales) "Enter Price" else "Price", keyboardType = KeyboardType.Decimal, enabled = order == null, imeAction = ImeAction.Done, modifier = Modifier.weight(1f))
                        }
                        if (order != null) {
                            com.example.cashbookbd.ui.components.FieldHint(text = stringResource(R.string.tiles_rate_fixed_by_order))
                        }
                        val lineTotal = (state.qty.toDoubleOrNull() ?: 0.0) * (state.price.toDoubleOrNull() ?: 0.0)
                        Text("Line total: ${kitMoney(lineTotal)}", style = MaterialTheme.typography.labelSmall)
                        SecondaryButton(text = if (state.editIndex != null) "Update" else "Add New", onClick = viewModel::addOrUpdateLine)
                    }
                }

                // ---- The lines ----
                state.lines.forEachIndexed { i, l ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.appColors.divider)
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${i + 1}. ${l.label}", fontWeight = AppFontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                            if (l.product.measurement.isNotBlank()) {
                                Text(
                                    listOf(l.product.measurement, l.product.measurementUnit).filter { it.isNotBlank() }.joinToString(" ") +
                                        (if (l.product.packageSize.isNotBlank()) " · ${l.product.packageSize} ${l.product.packageUnit}".trimEnd() else ""),
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted,
                                )
                            }
                            Text(
                                "${plain(l.qty)} ${l.product.unit} × ${plain(l.price)} = ${kitMoney(l.qty * l.price)}" +
                                    (if (l.warehouseName.isNotBlank() && !state.singleWarehouse) " · ${l.warehouseName}" else ""),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        RowIconButton(androidx.compose.material.icons.Icons.Rounded.Edit, "Edit") { viewModel.editLine(i) }
                        RowIconButton(androidx.compose.material.icons.Icons.Rounded.Delete, "Delete", MaterialTheme.appColors.dangerText) { viewModel.removeLine(i) }
                    }
                }

                if (state.lines.isNotEmpty()) {
                    // The foot sums the Quantity column beside the money (web 182ed65e).
                    Text(
                        text = "Total   Qty ${plain(state.lines.sumOf { it.qty })}",
                        fontWeight = AppFontWeight.Bold,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                // The purchase reads nought until a supplier is picked: a running
                // balance needs someone to run against.
                val has = state.isSales || state.party != null
                TilesTotalPanel(
                    terms = listOf(
                        "Previous Balance" to if (has) state.previousBalance else 0.0,
                        "Current Invoice" to if (has) state.billAmount else 0.0,
                        "Discount" to if (has) (state.discount.toDoubleOrNull() ?: 0.0) else 0.0,
                        kind.amountLabel to if (has) (state.amount.toDoubleOrNull() ?: 0.0) else 0.0,
                    ),
                    total = if (has) state.totalTk else 0.0,
                )
            }
            // Outside the scroll, so the voucher just saved is never off-screen.
            state.savedVoucher?.let { voucher ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = ScreenGutter, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SecondaryButton(text = stringResource(R.string.voucher_view_open), onClick = { openVoucher = voucher }, modifier = Modifier.weight(1f))
                    LinkButton(text = stringResource(R.string.common_close), onClick = viewModel::dismissSavedVoucher)
                }
            }
            FormBottomBar {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(text = when { state.isSaving -> "Saving..."; state.editingVrNo != null -> "Update"; else -> "Save" }, onClick = { viewModel.save() }, isLoading = state.isSaving, modifier = Modifier.weight(1f))
                    SecondaryButton(text = "Reset", onClick = viewModel::reset, modifier = Modifier.weight(1f))
                }
            }
            }
            // Lifted clear of the bar, so a message never sits on Save.
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 88.dp))
        }
    }
}


/** Says the invoice is held to an order, coloured apart from every other line, in the theme's own green. */
@Composable
internal fun SalesOrderBanner(order: SalesOrderLock) {
    Text(
        stringResource(R.string.tiles_order_locked_note, order.number),
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.appColors.successTint, AppShape)
            .border(1.dp, MaterialTheme.appColors.success, AppShape).padding(horizontal = 12.dp, vertical = 8.dp),
        color = MaterialTheme.appColors.success, fontWeight = AppFontWeight.Bold,
    )
}
