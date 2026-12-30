package com.example.cashbookbd.ui.invoice

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import com.example.cashbookbd.R
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jLong
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.remote.WebApi
import com.example.cashbookbd.data.repository.InvoiceRepository
import com.example.cashbookbd.data.repository.LedgerRepository
import com.example.cashbookbd.data.repository.StockShortageWarning
import com.example.cashbookbd.data.repository.TxnSelection
import com.example.cashbookbd.data.repository.parseStockShortage
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.ParityRoutes
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.navigation.VoucherEdit
import com.example.cashbookbd.navigation.VoucherEditTarget
import com.example.cashbookbd.ui.components.AppDateField
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.FieldHint
import com.example.cashbookbd.ui.components.FormBarFigure
import com.example.cashbookbd.ui.components.FormBottomBar
import com.example.cashbookbd.ui.components.FormHeroFigure
import com.example.cashbookbd.ui.components.FormMessage
import com.example.cashbookbd.ui.components.HeroSheet
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SearchableLedgerDropdown
import com.example.cashbookbd.ui.components.SearchableSelectDropdown
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.StockShortageDialog
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.components.UnsavedChangesGuard
import com.example.cashbookbd.ui.invoice.model.InvoiceProduct
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonArray
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/*
 * The Combined Invoice of a Tiles and Sanitary shop — a port of the web's
 * TilesCombinedEntry. Same endpoints as Trading's combined form
 * (trading/combined/api-store|api-edit|api-update); the server tells the two
 * apart by the branch (invoice_variant_combined, else the tiles trade) and
 * here expects TWO money boxes — paymentAmount (paid to the supplier) and
 * receivedAmount (taken from the customer) — instead of one amount + flag.
 * No orders, bag, variance, vehicle or tracked product; adds the two legs'
 * memo/challan figures and the running previous balance of each party.
 * Posts REAL purchase + sales vouchers — never smoke-test.
 */

private const val CASH_HEAD = "17"

/** A figure as a text box holds it: no grouping, no trailing ".0". */
private fun plainNumber(v: Double): String = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()

data class TilesCombinedLine(
    val product: InvoiceProduct,
    val qty: Double,
    val purchasePrice: Double,
    val salesPrice: Double,
    val warehouseId: String,
)

private val NOTES_APPLY = listOf(
    SelectorOption("both", "Both"),
    SelectorOption("purchase", "Purchase"),
    SelectorOption("sales", "Sales"),
    SelectorOption("separate", "Separate"),
)

data class TilesCombinedUiState(
    val branch: CurrentBranchInfo? = null,
    val warehouses: List<TilesWarehouse> = emptyList(),
    val warehouse: TilesWarehouse? = null,
    val showNotesApplyTo: Boolean = false,

    val supplier: TxnSelection? = null,
    val customer: TxnSelection? = null,
    val paymentAmount: String = "",
    val receivedAmount: String = "",
    val invoiceDate: SimpleDate? = null,
    val purchaseDiscount: String = "",
    val salesDiscount: String = "",
    val notes: String = "",
    val purchaseNotes: String = "",
    val salesNotes: String = "",
    val notesApplyTo: String = "both",

    val purchaseMemoNo: String = "",
    val purchaseMemoDate: SimpleDate? = null,
    val purchaseChallanNo: String = "",
    val purchaseChallanDate: SimpleDate? = null,
    val salesMemoNo: String = "",
    val salesMemoDate: SimpleDate? = null,
    val salesChallanNo: String = "",
    val salesChallanDate: SimpleDate? = null,

    val purchasePreviousPayable: Double = 0.0,
    val salesPreviousBalance: Double = 0.0,

    val product: InvoiceProduct? = null,
    val qty: String = "",
    val purchaseRate: String = "",
    val salesRate: String = "",
    /** Index of the line being edited, null while adding. */
    val editingLine: Int? = null,
    val lines: List<TilesCombinedLine> = emptyList(),

    val editingNumber: String? = null,
    val editLoading: Boolean = false,
    val redirect: Pair<VoucherEditTarget, String>? = null,

    val shortage: StockShortageWarning? = null,
    /** The two vouchers the last Save wrote: each offers "View voucher" until the next entry starts. */
    val savedPurchaseVoucher: com.example.cashbookbd.ui.components.VoucherRef? = null,
    val savedSalesVoucher: com.example.cashbookbd.ui.components.VoucherRef? = null,
    val isSubmitting: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false,
    val sessionExpired: Boolean = false,
) {
    /** A Tiles branch without "Have Warehouse" keeps one godown, picked for it. */
    val singleWarehouse: Boolean get() = branch?.isTilesBranch == true && !branch.haveWarehouse

    val purchaseTotal: Double get() = AmountFormat.branchMoney(lines.sumOf { it.qty * it.purchasePrice })
    val salesTotal: Double get() = AmountFormat.branchMoney(lines.sumOf { it.qty * it.salesPrice })

    private fun n(v: String) = v.toDoubleOrNull() ?: 0.0

    // Purchase: Previous Payable + Current Purchase − Discount − Payment Amount
    val purchaseTotalTk: Double get() = purchasePreviousPayable + purchaseTotal - n(purchaseDiscount) - n(paymentAmount)
    // Sales:    Previous Balance + Current Invoice − Discount − Received Amount
    val salesTotalTk: Double get() = salesPreviousBalance + salesTotal - n(salesDiscount) - n(receivedAmount)

    val canAddLine: Boolean
        get() = product != null && n(qty) > 0.0 &&
            (purchaseRate.toDoubleOrNull() ?: -1.0) >= 0.0 && (salesRate.toDoubleOrNull() ?: -1.0) >= 0.0

    val canSubmit: Boolean
        get() = supplier != null && customer != null && lines.isNotEmpty() && !isSubmitting && !editLoading
}

class TilesCombinedInvoiceViewModel(
    private val api: WebApi,
    private val invoices: InvoiceRepository,
    private val ledgers: LedgerRepository,
    combinedInvoiceNote: Boolean,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TilesCombinedUiState(showNotesApplyTo = combinedInvoiceNote))
    val uiState: StateFlow<TilesCombinedUiState> = _uiState.asStateFlow()
    private var productCache: Map<String, InvoiceProduct> = emptyMap()

    init {
        viewModelScope.launch {
            val branch = CurrentBranchCache.load(api)
            val warehouses = loadTilesWarehouses(api)
            _uiState.update { s ->
                val mine = warehouses.filter { it.branchId == branch?.id }
                s.copy(branch = branch, warehouses = warehouses, warehouse = mine.firstOrNull { it.isDefault } ?: mine.firstOrNull())
            }
            VoucherEdit.take(VoucherEditTarget.COMBINED)?.let { loadForEdit(it) }
        }
    }

    private fun date(raw: String): SimpleDate? =
        raw.takeIf { it.isNotBlank() }?.let { SimpleDate.fromApi(it.take(10)) ?: SimpleDate.fromDisplay(it) }

    private suspend fun loadForEdit(number: String) {
        _uiState.update { it.copy(editLoading = true) }
        val d = when (val r = invoices.loadCombined(number)) {
            is Resource.Success -> r.data
            is Resource.Error -> {
                _uiState.update { it.copy(editLoading = false, message = r.message, isError = true, sessionExpired = r.isUnauthorized) }
                return
            }
            Resource.Loading -> return
        }
        // One leg approved: the other opens on its own Tiles screen (web getCombinedVoucherOpenState).
        fun approved(vararg keys: String) = keys.any { d.jBool(it) }
        val purchaseApproved = approved("purchase_is_approved", "purchaseIsApproved", "is_purchase_approved", "purchase_approved")
        val salesApproved = approved("sales_is_approved", "salesIsApproved", "is_sales_approved", "sales_approved")
        if (purchaseApproved || salesApproved) {
            val purchaseVr = d.jStr("purchase_vr_no").ifBlank { d.jStr("purchaseVrNo") }
            val salesVr = d.jStr("sales_vr_no").ifBlank { d.jStr("salesVrNo") }
            val other = when {
                purchaseApproved && !salesApproved && salesVr.isNotBlank() -> VoucherEditTarget.SALES to salesVr
                salesApproved && !purchaseApproved && purchaseVr.isNotBlank() -> VoucherEditTarget.PURCHASE to purchaseVr
                else -> null
            }
            _uiState.update {
                if (other == null) it.copy(editLoading = false, message = "Approved voucher cannot be opened.", isError = true)
                else it.copy(editLoading = false, redirect = other)
            }
            return
        }
        val supplier = TxnSelection(d.jStr("supplierAccount"), d.jStr("supplierName"))
        val customer = TxnSelection(d.jStr("customerAccount"), d.jStr("customerName"))
        _uiState.update { s ->
            s.copy(
                editLoading = false,
                editingNumber = d.jStr("combined_number"),
                supplier = supplier,
                customer = customer,
                invoiceDate = date(d.jStr("invoice_date")),
                paymentAmount = d.jStr("payment_amount"),
                receivedAmount = d.jStr("received_amount"),
                purchaseDiscount = d.jStr("purchaseDiscountAmt"),
                salesDiscount = d.jStr("salesDiscountAmt"),
                notes = d.jStr("notes"),
                purchaseNotes = d.jStr("purchaseNotes"),
                salesNotes = d.jStr("salesNotes"),
                notesApplyTo = d.jStr("notesApplyTo").ifBlank { d.jStr("notes_apply_to") }.ifBlank { "both" },
                purchaseMemoNo = d.jStr("purchase_manual_voucher_no"),
                purchaseMemoDate = date(d.jStr("purchase_manual_voucher_date")),
                purchaseChallanNo = d.jStr("purchase_manual_challan_no"),
                purchaseChallanDate = date(d.jStr("purchase_manual_challan_date")),
                salesMemoNo = d.jStr("manual_voucher_no"),
                salesMemoDate = date(d.jStr("manual_voucher_date")),
                salesChallanNo = d.jStr("manual_challan_no"),
                salesChallanDate = date(d.jStr("manual_challan_date")),
                lines = d.jObjs("products").map { l ->
                    TilesCombinedLine(
                        product = InvoiceProduct(
                            id = l.jStr("product"), name = l.jStr("product_name"), unit = l.jStr("unit"),
                            purchasePrice = l.jNum("purchase_price"), salesPrice = l.jNum("sales_price"),
                        ),
                        qty = l.jNum("qty"),
                        purchasePrice = l.jNum("purchase_price"),
                        salesPrice = l.jNum("sales_price"),
                        warehouseId = l.jStr("warehouse"),
                    )
                },
            )
        }
        // The bill being edited sits inside its own previous figure, so each leg's id is left out.
        loadPurchasePrevious(supplier.id, d.jStr("purchase_mtm_id"))
        loadSalesPrevious(customer.id, d.jStr("sales_mtm_id"))
    }

    fun onRedirectHandled() = _uiState.update { it.copy(redirect = null) }

    // ---- Previous balances (the cash head is the drawer, not a due) ---------

    private fun loadPurchasePrevious(account: String, excludeMtmId: String = "") {
        if (account.isBlank() || account == CASH_HEAD) {
            _uiState.update { it.copy(purchasePreviousPayable = 0.0) }
            return
        }
        viewModelScope.launch {
            val r = api.get(
                "trading/cash/received/previous-balance",
                mapOf("account" to account, "exclude_mtm_id" to excludeMtmId, "payable" to "1", "allow_negative" to "1"),
            )
            val bal = (r as? Resource.Success)?.data?.jPayload()?.jNum("balance") ?: 0.0
            _uiState.update { if (it.supplier?.id == account) it.copy(purchasePreviousPayable = bal) else it }
        }
    }

    private fun loadSalesPrevious(account: String, excludeMtmId: String = "") {
        if (account.isBlank() || account == CASH_HEAD) {
            _uiState.update { it.copy(salesPreviousBalance = 0.0) }
            return
        }
        viewModelScope.launch {
            val r = api.get(
                "trading/cash/received/previous-balance",
                mapOf("account" to account, "exclude_mtm_id" to excludeMtmId, "allow_negative" to "1"),
            )
            val bal = (r as? Resource.Success)?.data?.jPayload()?.jNum("balance") ?: 0.0
            _uiState.update { if (it.customer?.id == account) it.copy(salesPreviousBalance = bal) else it }
        }
    }

    // ---- Header ----------------------------------------------------------------

    suspend fun searchAccounts(query: String): Resource<List<LedgerDropdownItem>> = ledgers.searchLedgers(query, acType = "3")

    fun onSupplier(p: TxnSelection) {
        // A credit purchase has paid nothing yet; the box is kept only for the cash party.
        _uiState.update { it.copy(supplier = p, paymentAmount = if (p.id == CASH_HEAD) it.paymentAmount else "") }
        loadPurchasePrevious(p.id)
    }

    fun onCustomer(p: TxnSelection) {
        _uiState.update { it.copy(customer = p, receivedAmount = if (p.id == CASH_HEAD) it.receivedAmount else "") }
        loadSalesPrevious(p.id)
    }

    fun onPayment(v: String) = _uiState.update { it.copy(paymentAmount = v.decimalOnly()) }
    fun onReceived(v: String) = _uiState.update { it.copy(receivedAmount = v.decimalOnly()) }
    fun onInvoiceDate(d: SimpleDate) = _uiState.update { it.copy(invoiceDate = d) }
    fun onPurchaseDiscount(v: String) = _uiState.update { it.copy(purchaseDiscount = v.decimalOnly()) }
    fun onSalesDiscount(v: String) = _uiState.update { it.copy(salesDiscount = v.decimalOnly()) }
    fun onNotes(v: String) = _uiState.update { it.copy(notes = v) }
    fun onPurchaseNotes(v: String) = _uiState.update { it.copy(purchaseNotes = v) }
    fun onSalesNotes(v: String) = _uiState.update { it.copy(salesNotes = v) }

    /** Into "separate" the one note seeds both; out of it the Purchase note is kept (web). */
    fun onNotesApplyTo(o: SelectorOption) = _uiState.update { s ->
        when {
            o.id == "separate" && s.notesApplyTo != "separate" ->
                s.copy(notesApplyTo = "separate", purchaseNotes = s.notes, salesNotes = s.notes)
            o.id != "separate" && s.notesApplyTo == "separate" ->
                s.copy(notesApplyTo = o.id, notes = s.purchaseNotes.trim().ifBlank { s.salesNotes.trim() }, purchaseNotes = "", salesNotes = "")
            else -> s.copy(notesApplyTo = o.id)
        }
    }

    fun onPurchaseMemoNo(v: String) = _uiState.update { it.copy(purchaseMemoNo = v) }
    fun onPurchaseMemoDate(d: SimpleDate) = _uiState.update { it.copy(purchaseMemoDate = d) }
    fun onPurchaseChallanNo(v: String) = _uiState.update { it.copy(purchaseChallanNo = v) }
    fun onPurchaseChallanDate(d: SimpleDate) = _uiState.update { it.copy(purchaseChallanDate = d) }
    fun onSalesMemoNo(v: String) = _uiState.update { it.copy(salesMemoNo = v) }
    fun onSalesMemoDate(d: SimpleDate) = _uiState.update { it.copy(salesMemoDate = d) }
    fun onSalesChallanNo(v: String) = _uiState.update { it.copy(salesChallanNo = v) }
    fun onSalesChallanDate(d: SimpleDate) = _uiState.update { it.copy(salesChallanDate = d) }

    // ---- Lines -----------------------------------------------------------------

    suspend fun searchProducts(query: String): Resource<List<SelectorOption>> =
        when (val r = invoices.searchProducts(query)) {
            is Resource.Success -> {
                productCache = r.data.associateBy { it.id }
                Resource.Success(r.data.map { SelectorOption(it.id, it.dropdownLabel, it.unit, it.name) })
            }
            is Resource.Error -> r
            Resource.Loading -> Resource.Loading
        }

    fun onProduct(o: SelectorOption) {
        val p = productCache[o.id] ?: return
        _uiState.update {
            it.copy(
                product = p,
                purchaseRate = p.purchasePrice?.let { v -> plainNumber(v) } ?: "",
                salesRate = p.salesPrice?.let { v -> plainNumber(v) } ?: "",
            )
        }
    }

    fun onWarehouse(o: SelectorOption) = _uiState.update { s -> s.copy(warehouse = s.warehouses.firstOrNull { it.id == o.id }) }
    fun onQty(v: String) = _uiState.update { it.copy(qty = v.decimalOnly()) }
    fun onPurchaseRate(v: String) = _uiState.update { it.copy(purchaseRate = v.decimalOnly()) }
    fun onSalesRate(v: String) = _uiState.update { it.copy(salesRate = v.decimalOnly()) }

    fun addLine() {
        val s = _uiState.value
        val p = s.product ?: return
        if (!s.canAddLine) return
        // One line per product — a second line is a typing slip, not a second sale.
        if (s.lines.withIndex().any { (i, l) -> i != s.editingLine && l.product.id == p.id }) {
            _uiState.update { it.copy(message = "This product is already added.", isError = true) }
            return
        }
        val line = TilesCombinedLine(
            product = p,
            qty = s.qty.toDouble(),
            purchasePrice = s.purchaseRate.toDouble(),
            salesPrice = s.salesRate.toDouble(),
            warehouseId = s.warehouse?.id.orEmpty(),
        )
        _uiState.update {
            it.copy(
                lines = it.editingLine?.let { i -> it.lines.mapIndexed { j, l -> if (j == i) line else l } } ?: (it.lines + line),
                editingLine = null,
                qty = "",
                message = null,
                savedPurchaseVoucher = null,
                savedSalesVoucher = null,
            )
        }
    }

    fun editLine(index: Int) = _uiState.update { s ->
        val l = s.lines.getOrNull(index) ?: return@update s
        s.copy(
            editingLine = index,
            product = l.product,
            qty = plainNumber(l.qty),
            purchaseRate = plainNumber(l.purchasePrice),
            salesRate = plainNumber(l.salesPrice),
            warehouse = s.warehouses.firstOrNull { it.id == l.warehouseId } ?: s.warehouse,
        )
    }

    fun removeLine(index: Int) = _uiState.update { s ->
        s.copy(
            lines = s.lines.filterIndexed { i, _ -> i != index },
            editingLine = if (s.editingLine == index) null else s.editingLine?.let { if (it > index) it - 1 else it },
        )
    }

    // ---- Save ------------------------------------------------------------------

    fun submit(allowNegative: Boolean = false) {
        val s = _uiState.value
        if (!s.canSubmit) return
        val supplier = s.supplier!!
        val customer = s.customer!!
        _uiState.update { it.copy(isSubmitting = true, shortage = null, message = null, isError = false) }
        viewModelScope.launch {
            val applyTo = if (s.showNotesApplyTo) s.notesApplyTo else "both"
            val (purchaseNote, salesNote) = if (applyTo == "separate") s.purchaseNotes to s.salesNotes
            else (if (applyTo != "sales") s.notes else "") to (if (applyTo != "purchase") s.notes else "")
            val body = JsonObject().apply {
                addProperty("supplierAccount", supplier.id)
                addProperty("supplierName", supplier.name)
                addProperty("customerAccount", customer.id)
                addProperty("customerName", customer.name)
                add("invoice_no", JsonNull.INSTANCE)
                text("invoice_date", s.invoiceDate?.toApi())
                addProperty("paymentAmount", s.paymentAmount.toDoubleOrNull() ?: 0.0)
                addProperty("receivedAmount", s.receivedAmount.toDoubleOrNull() ?: 0.0)
                addProperty("purchaseDiscountAmt", s.purchaseDiscount.toDoubleOrNull() ?: 0.0)
                addProperty("salesDiscountAmt", s.salesDiscount.toDoubleOrNull() ?: 0.0)
                text("notes", s.notes)
                addProperty("notesApplyTo", applyTo)
                text("purchaseNotes", purchaseNote)
                text("salesNotes", salesNote)
                text("purchase_manual_voucher_no", s.purchaseMemoNo)
                text("purchase_manual_voucher_date", s.purchaseMemoDate?.toApi())
                text("purchase_manual_challan_no", s.purchaseChallanNo)
                text("purchase_manual_challan_date", s.purchaseChallanDate?.toApi())
                text("manual_voucher_no", s.salesMemoNo)
                text("manual_voucher_date", s.salesMemoDate?.toApi())
                text("manual_challan_no", s.salesChallanNo)
                text("manual_challan_date", s.salesChallanDate?.toApi())
                add("products", JsonArray().apply {
                    s.lines.forEachIndexed { i, l ->
                        add(JsonObject().apply {
                            addProperty("id", System.currentTimeMillis() + i)
                            l.product.id.toLongOrNull()?.let { addProperty("product", it) } ?: addProperty("product", l.product.id)
                            addProperty("product_name", l.product.name)
                            addProperty("product_code", l.product.code)
                            addProperty("unit", l.product.unit)
                            addProperty("qty", l.qty)
                            addProperty("purchase_price", l.purchasePrice)
                            addProperty("sales_price", l.salesPrice)
                            addProperty("warehouse", l.warehouseId)
                        })
                    }
                })
                s.editingNumber?.let { addProperty("combined_number", it) }
                if (allowNegative) addProperty("allow_negative", true)
            }
            val path = if (s.editingNumber != null) "trading/combined/api-update" else "trading/combined/api-store"
            when (val r = api.postEnvelope(path, body)) {
                is Resource.Success -> {
                    val res = r.data
                    val shortage = parseStockShortage(res)
                    when {
                        shortage != null -> _uiState.update { it.copy(isSubmitting = false, shortage = shortage) }
                        res.get("success")?.let { it.isJsonPrimitive && it.asBoolean } != true -> _uiState.update {
                            it.copy(isSubmitting = false, isError = true, message = WebApi.messageOf(res).ifBlank { "Failed to save combined entry." })
                        }
                        else -> {
                            val d = res.jPayload()
                            val purchaseVr = d.jStr("purchase_vr_no").ifBlank { null }
                                ?.let { com.example.cashbookbd.ui.components.VoucherRef(it, d.jLong("purchase_mtm_id") ?: 0L) }
                            val salesVr = d.jStr("sales_vr_no").ifBlank { null }
                                ?.let { com.example.cashbookbd.ui.components.VoucherRef(it, d.jLong("sales_mtm_id") ?: 0L) }
                            val vrs = listOfNotNull(
                                d.jStr("purchase_vr_no").takeIf { it.isNotBlank() }?.let { "Purchase: $it" },
                                d.jStr("sales_vr_no").takeIf { it.isNotBlank() }?.let { "Sales: $it" },
                            ).joinToString(" | ")
                            // Parties, product and notes mode stay for the next bill (web resetForm).
                            _uiState.update {
                                TilesCombinedUiState(
                                    branch = it.branch, warehouses = it.warehouses, warehouse = it.warehouse,
                                    showNotesApplyTo = it.showNotesApplyTo,
                                    supplier = it.supplier, customer = it.customer,
                                    notesApplyTo = it.notesApplyTo,
                                    product = it.product, purchaseRate = it.purchaseRate, salesRate = it.salesRate,
                                    message = vrs.ifBlank { WebApi.messageOf(res).ifBlank { "Saved successfully." } },
                                    savedPurchaseVoucher = purchaseVr,
                                    savedSalesVoucher = salesVr,
                                )
                            }
                            // The bill just saved now sits inside both running balances.
                            loadPurchasePrevious(supplier.id)
                            loadSalesPrevious(customer.id)
                        }
                    }
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isSubmitting = false, isError = true, message = r.message, sessionExpired = it.sessionExpired || r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun dismissShortage() = _uiState.update { it.copy(shortage = null) }
    fun confirmShortage() = submit(allowNegative = true)
    fun dismissSavedVouchers() = _uiState.update { it.copy(savedPurchaseVoucher = null, savedSalesVoucher = null) }
    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    private fun JsonObject.text(key: String, value: String?) {
        if (value.isNullOrBlank()) add(key, JsonNull.INSTANCE) else addProperty(key, value.trim())
    }

    private fun String.decimalOnly(): String =
        filterIndexed { i, c -> c.isDigit() || (c == '.' && !take(i).contains('.')) }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer {
                val app = context.applicationContext
                TilesCombinedInvoiceViewModel(
                    api = ServiceLocator.provideWebApi(app),
                    invoices = ServiceLocator.provideInvoiceRepository(app),
                    ledgers = ServiceLocator.provideLedgerRepository(app),
                    combinedInvoiceNote = ServiceLocator.provideSessionManager(app).state.value.settings?.combinedInvoiceNote == true,
                )
            }
        }
    }
}

@Composable
fun TilesCombinedInvoiceScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TilesCombinedInvoiceViewModel = viewModel(
        factory = TilesCombinedInvoiceViewModel.provideFactory(LocalContext.current),
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }
    LaunchedEffect(state.redirect) {
        val (target, vrNo) = state.redirect ?: return@LaunchedEffect
        viewModel.onRedirectHandled()
        VoucherEdit.handOff(target, vrNo)
        navController.navigate(VoucherEdit.route(target, isTiles = true)) {
            popUpTo(ParityRoutes.TILES_COMBINED) { inclusive = true }
        }
    }

    UnsavedChangesGuard(dirty = !state.isSubmitting && state.lines.isNotEmpty())

    var openVoucher by remember { mutableStateOf<com.example.cashbookbd.ui.components.VoucherRef?>(null) }
    openVoucher?.let { voucher ->
        com.example.cashbookbd.ui.components.VoucherViewDialog(voucher = voucher, onDismiss = { openVoucher = null })
    }

    state.shortage?.let {
        StockShortageDialog(warning = it, action = "sell", onCancel = viewModel::dismissShortage, onContinue = viewModel::confirmShortage)
    }

    val branch = state.branch
    fun label(key: String, fallback: String) = branch?.label(key, fallback) ?: fallback

    AuthenticatedShell(
        title = if (state.editingNumber != null) "Edit Combined Invoice" else "Combined Invoice",
        currentRoute = Routes.INVOICES,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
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
                if (state.editLoading) FieldHint(text = "Loading the voucher…")
                state.editingNumber?.let { FieldHint(text = VoucherEdit.note(it)) }

                // A new party added on the spot (web QuickCustomerModal).
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                        SearchableLedgerDropdown(
                            selectedLedger = state.supplier?.let { LedgerDropdownItem(it.id.toIntOrNull() ?: 0, it.name, null) },
                            onLedgerSelected = { viewModel.onSupplier(TxnSelection(it.id.toString(), it.name)) },
                            searchLedgers = viewModel::searchAccounts,
                            label = "Select Supplier",
                        )
                    }
                    QuickAddPartyButton(supplier = true, onSaved = viewModel::onSupplier)
                }
                // A new party added on the spot (web QuickCustomerModal).
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                        SearchableLedgerDropdown(
                            selectedLedger = state.customer?.let { LedgerDropdownItem(it.id.toIntOrNull() ?: 0, it.name, null) },
                            onLedgerSelected = { viewModel.onCustomer(TxnSelection(it.id.toString(), it.name)) },
                            searchLedgers = viewModel::searchAccounts,
                            label = "Select Customer",
                        )
                    }
                    QuickAddPartyButton(supplier = false, onSaved = viewModel::onCustomer)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                    AppTextField(
                        state.paymentAmount, viewModel::onPayment, label = "Payment Tk.",
                        keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next,
                        enabled = state.supplier?.id != CASH_HEAD, modifier = Modifier.weight(1f),
                    )
                    AppTextField(
                        state.receivedAmount, viewModel::onReceived, label = "Received Tk.",
                        keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next,
                        enabled = state.customer?.id != CASH_HEAD, modifier = Modifier.weight(1f),
                    )
                }
                AppDateField("Date", state.invoiceDate, viewModel::onInvoiceDate, Modifier.fillMaxWidth(), placeholder = "dd/mm/yyyy")
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                    AppTextField(
                        state.purchaseDiscount, viewModel::onPurchaseDiscount, label = "Purchase Discount",
                        keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next, modifier = Modifier.weight(1f),
                    )
                    AppTextField(
                        state.salesDiscount, viewModel::onSalesDiscount, label = "Sales Discount",
                        keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next, modifier = Modifier.weight(1f),
                    )
                }
                if (state.showNotesApplyTo) {
                    AppSelectDropdown("Notes apply to", NOTES_APPLY, NOTES_APPLY.firstOrNull { it.id == state.notesApplyTo }, viewModel::onNotesApplyTo)
                }
                if (state.showNotesApplyTo && state.notesApplyTo == "separate") {
                    AppTextField(state.purchaseNotes, viewModel::onPurchaseNotes, label = "Purchase Notes", modifier = Modifier.fillMaxWidth())
                    AppTextField(state.salesNotes, viewModel::onSalesNotes, label = "Sales Notes", modifier = Modifier.fillMaxWidth())
                } else {
                    // The notes written before (web TilesCombinedEntry datalist).
                    SuggestTextField(
                        value = state.notes,
                        onValueChange = viewModel::onNotes,
                        label = "Notes",
                        path = com.example.cashbookbd.data.repository.SUGGESTIONS_COMBINED,
                        field = "notes",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Text("Purchase", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.appColors.textMuted)
                MemoChallanRows(
                    memoNo = state.purchaseMemoNo, onMemoNo = viewModel::onPurchaseMemoNo,
                    memoDate = state.purchaseMemoDate, onMemoDate = viewModel::onPurchaseMemoDate,
                    challanNo = state.purchaseChallanNo, onChallanNo = viewModel::onPurchaseChallanNo,
                    challanDate = state.purchaseChallanDate, onChallanDate = viewModel::onPurchaseChallanDate,
                    label = ::label,
                )
                Text("Sales", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.appColors.textMuted)
                MemoChallanRows(
                    memoNo = state.salesMemoNo, onMemoNo = viewModel::onSalesMemoNo,
                    memoDate = state.salesMemoDate, onMemoDate = viewModel::onSalesMemoDate,
                    challanNo = state.salesChallanNo, onChallanNo = viewModel::onSalesChallanNo,
                    challanDate = state.salesChallanDate, onChallanDate = viewModel::onSalesChallanDate,
                    label = ::label,
                )

                HorizontalDivider(color = MaterialTheme.appColors.divider)
                SearchableSelectDropdown(
                    selected = state.product?.let { SelectorOption(it.id, it.dropdownLabel, it.unit, it.name) },
                    onSelected = viewModel::onProduct,
                    search = viewModel::searchProducts,
                    label = "Select Product",
                    placeholder = "Type to search…",
                    emptyText = "No product found",
                )
                if (!state.singleWarehouse && state.warehouses.isNotEmpty()) {
                    val options = state.warehouses.map { SelectorOption(it.id, it.name) }
                    AppSelectDropdown("Select Warehouse", options, state.warehouse?.let { SelectorOption(it.id, it.name) }, viewModel::onWarehouse)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                    AppTextField(
                        state.qty, viewModel::onQty, label = "Quantity", caption = state.product?.unit.orEmpty(),
                        keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next, modifier = Modifier.weight(1f),
                    )
                    AppTextField(
                        state.purchaseRate, viewModel::onPurchaseRate, label = "Purchase Rate",
                        keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next, modifier = Modifier.weight(1f),
                    )
                    AppTextField(
                        state.salesRate, viewModel::onSalesRate, label = "Sales Rate",
                        keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done, modifier = Modifier.weight(1f),
                    )
                }
                SecondaryButton(
                    text = if (state.editingLine != null) "Update Item" else "Add New",
                    onClick = viewModel::addLine,
                    enabled = state.canAddLine,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (state.lines.isNotEmpty()) {
                    LinesList(state, viewModel::editLine, viewModel::removeLine)
                }

                // Purchase: Previous Payable + Current Purchase − Discount − Payment Amount
                Text("Purchase", style = MaterialTheme.typography.labelMedium, fontWeight = AppFontWeight.Bold)
                TilesTotalPanel(
                    terms = listOf(
                        "Previous Payable" to state.purchasePreviousPayable,
                        "Current Purchase" to state.purchaseTotal,
                        "Discount" to (state.purchaseDiscount.toDoubleOrNull() ?: 0.0),
                        "Payment Amount Tk." to (state.paymentAmount.toDoubleOrNull() ?: 0.0),
                    ),
                    total = state.purchaseTotalTk,
                )
                // Sales: Previous Balance + Current Invoice − Discount − Received Amount
                Text("Sales", style = MaterialTheme.typography.labelMedium, fontWeight = AppFontWeight.Bold)
                TilesTotalPanel(
                    terms = listOf(
                        "Previous Balance" to state.salesPreviousBalance,
                        "Current Invoice" to state.salesTotal,
                        "Discount" to (state.salesDiscount.toDoubleOrNull() ?: 0.0),
                        "Rcvd Amt Tk." to (state.receivedAmount.toDoubleOrNull() ?: 0.0),
                    ),
                    total = state.salesTotalTk,
                )
            }

            FormMessage(
                text = state.message,
                isError = state.isError,
                modifier = Modifier.padding(horizontal = ScreenGutter, vertical = 8.dp),
            )
            // One button per voucher the save wrote, each opening its own.
            if (state.savedPurchaseVoucher != null || state.savedSalesVoucher != null) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = ScreenGutter, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOfNotNull(state.savedPurchaseVoucher, state.savedSalesVoucher).forEach { voucher ->
                            SecondaryButton(
                                text = "${stringResource(R.string.voucher_view_open)} ${voucher.no}",
                                onClick = { openVoucher = voucher },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    LinkButton(text = stringResource(R.string.common_close), onClick = viewModel::dismissSavedVouchers)
                }
            }
            FormBottomBar(
                summary = { FormBarFigure(label = "Purchase Tk.", value = AmountFormat.format(state.purchaseTotal)) },
            ) {
                PrimaryButton(
                    text = when {
                        state.isSubmitting -> "Saving..."
                        state.editingNumber != null -> "Update"
                        else -> "Save"
                    },
                    onClick = { viewModel.submit() },
                    enabled = state.canSubmit,
                    isLoading = state.isSubmitting,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** One leg's four hand-written figures, named by the branch's own labels. */
@Composable
private fun MemoChallanRows(
    memoNo: String, onMemoNo: (String) -> Unit,
    memoDate: SimpleDate?, onMemoDate: (SimpleDate) -> Unit,
    challanNo: String, onChallanNo: (String) -> Unit,
    challanDate: SimpleDate?, onChallanDate: (SimpleDate) -> Unit,
    label: (String, String) -> String,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
        AppTextField(memoNo, onMemoNo, label = label("manual_voucher_no_label", "Memo No."), imeAction = ImeAction.Next, modifier = Modifier.weight(1f))
        AppDateField(label("manual_voucher_date_label", "Memo Date"), memoDate, onMemoDate, Modifier.weight(1f), placeholder = "dd/mm/yyyy")
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
        AppTextField(challanNo, onChallanNo, label = label("manual_challan_no_label", "Challan No"), imeAction = ImeAction.Next, modifier = Modifier.weight(1f))
        AppDateField(label("manual_challan_date_label", "Challan Date"), challanDate, onChallanDate, Modifier.weight(1f), placeholder = "dd/mm/yyyy")
    }
}

@Composable
private fun LinesList(state: TilesCombinedUiState, onEdit: (Int) -> Unit, onRemove: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        state.lines.forEachIndexed { index, line ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.appColors.divider)
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(line.product.rowLabel, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                    val wh = state.warehouses.firstOrNull { it.id == line.warehouseId }?.name
                    Text(
                        "Qty ${AmountFormat.format(line.qty)} ${line.product.unit}".trim() +
                            (wh?.takeIf { !state.singleWarehouse }?.let { "  •  $it" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.appColors.textMuted,
                    )
                    Text(
                        "Pur ${AmountFormat.format(line.purchasePrice)} → ${AmountFormat.format(line.qty * line.purchasePrice)}   •   " +
                            "Sale ${AmountFormat.format(line.salesPrice)} → ${AmountFormat.format(line.qty * line.salesPrice)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.appColors.textMuted,
                    )
                }
                IconButton(onClick = { onEdit(index) }) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit", tint = MaterialTheme.appColors.actionInk)
                }
                IconButton(onClick = { onRemove(index) }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
        HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.outline)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Total", fontWeight = AppFontWeight.Bold)
            Text("Qty ${AmountFormat.format(state.lines.sumOf { it.qty })}", fontWeight = AppFontWeight.Bold)
        }
    }
}
