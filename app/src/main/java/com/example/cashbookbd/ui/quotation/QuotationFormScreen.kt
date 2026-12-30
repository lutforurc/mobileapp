package com.example.cashbookbd.ui.quotation

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.example.cashbookbd.R
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jAsArr
import com.example.cashbookbd.core.jAsObj
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jLong
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jNumOrNull
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjects
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.remote.WebApi
import com.example.cashbookbd.data.repository.LedgerRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.quotation.QuotationMenu
import com.example.cashbookbd.ui.components.AddButton
import com.example.cashbookbd.ui.components.AppDateField
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.FieldHint
import com.example.cashbookbd.ui.components.FormBottomBar
import com.example.cashbookbd.ui.components.FormHeroFigure
import com.example.cashbookbd.ui.components.HeroSheet
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SearchableLedgerDropdown
import com.example.cashbookbd.ui.components.SearchableSelectDropdown
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.components.UnsavedChangesGuard
import com.example.cashbookbd.ui.reports.LogoutOnExpiry
import com.example.cashbookbd.ui.reports.SnackOnMessage
import com.example.cashbookbd.ui.reports.kitMoney
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonArray
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

// ---------------------------------------------------------------------------
//  Shared with the Create Invoice step (web quotationShared.tsx)
// ---------------------------------------------------------------------------

/** "Q-0001 Rev 2", the revision left off while it is the first (web quotationNo). */
internal fun quotationNo(no: String, revision: Int) = no + if (revision > 0) " Rev $revision" else ""

/** A customer that may be the person quoted (quotation/customer-match). */
data class CustomerMatch(
    val id: Int,
    val name: String,
    val mobile: String,
    val address: String,
    /** "mobile" | "name"; blank for the quotation's own customer. */
    val match: String,
    val onQuotation: Boolean = false,
)

internal fun parseMatches(body: JsonObject): List<CustomerMatch> =
    (body.jObj("data")?.get("data").jAsArr() ?: body.get("data").jAsArr())?.jObjects().orEmpty().mapNotNull { o ->
        o.jInt("id")?.let { CustomerMatch(it, o.jStr("name"), o.jStr("mobile"), o.jStr("address"), o.jStr("match")) }
    }

/** The web's backToLogin, for entry points that are not handed one. */
@Composable
internal fun rememberQuotationLogout(navController: NavController): () -> Unit {
    val context = LocalContext.current
    return remember(navController) {
        {
            ServiceLocator.provideAuthRepository(context).logout()
            navController.navigate(Routes.LOGIN) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }
}

internal fun plainNumber(v: Double): String = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
internal fun String.decimalOnly(): String = filterIndexed { i, c -> c.isDigit() || (c == '.' && !take(i).contains('.')) }

/** Contract line math (web lineTotal): no line discount, like the sales invoice. */
internal fun quoteLineTotal(qty: String, rate: String): Double = (qty.toDoubleOrNull() ?: 0.0) * (rate.toDoubleOrNull() ?: 0.0)

data class QuotationTotals(val subtotal: Double, val vat: Double, val discount: Double, val total: Double)

/** Web quotationTotals: VAT and discount are one header amount each. The server recomputes. */
internal fun quotationTotals(
    lines: List<Pair<String, String>>,
    discount: String,
    vat: String,
    discountIsPercent: Boolean = false,
    vatIsPercent: Boolean = false,
): QuotationTotals {
    val subtotal = lines.sumOf { (qty, rate) -> quoteLineTotal(qty, rate) }
    val v = if (vatIsPercent) percentOf(subtotal, vat) else vat.toDoubleOrNull() ?: 0.0
    val d = if (discountIsPercent) percentOf(subtotal, discount) else discount.toDoubleOrNull() ?: 0.0
    return QuotationTotals(subtotal, v, d, subtotal + v - d)
}

/** A percent of the subtotal, rounded to 2 decimals as the server rounds it (web percentOf). */
internal fun percentOf(base: Double, percent: String): Double =
    java.math.BigDecimal.valueOf(base).multiply(java.math.BigDecimal.valueOf(percent.toDoubleOrNull() ?: 0.0))
        .divide(java.math.BigDecimal(100)).setScale(2, java.math.RoundingMode.HALF_UP).toDouble()

/** Web valueRow cap: 100 for a percentage, the subtotal for a fixed amount. */
internal fun overCap(value: String, isPercent: Boolean, subtotal: Double): Boolean =
    (value.toDoubleOrNull() ?: 0.0) > (if (isPercent) 100.0 else Math.round(subtotal * 100) / 100.0) + 0.005

/** "TDS / VAT (5%)" when the quotation's figure was typed as a percent; the label alone when Fixed (web withPercent). */
internal fun withPercent(label: String, percent: Double?): String = if (percent == null) label else "$label (${plainNumber(percent)}%)"

// ---------------------------------------------------------------------------
//  Form state
// ---------------------------------------------------------------------------

private val nextKey = AtomicLong(1)

data class QuoteLine(
    val key: Long = nextKey.getAndIncrement(),
    val productId: String = "",
    val productName: String = "",
    /** The product's own code — shown before the name on a Tiles and Sanitary branch; never posted. */
    val productCode: String = "",
    val unitId: String = "",
    val unitName: String = "",
    val description: String = "",
    val qty: String = "",
    val rate: String = "",
)

data class QuotationFormUiState(
    val editing: Boolean = false,
    val loading: Boolean = false,
    /** "" | "draft" | "sent" — which save button is spinning. */
    val saving: String = "",
    val status: Int = 0,
    val quotationNo: String = "",
    /** The saved quote can no longer be edited (Rejected, Converted, Superseded, Partly Invoiced). */
    val editRefused: Boolean = false,
    val customer: LedgerDropdownItem? = null,
    val prospectName: String = "",
    val prospectMobile: String = "",
    val prospectAddress: String = "",
    val quotationDate: SimpleDate? = SimpleDate.today(),
    val validUntil: SimpleDate? = null,
    /** The amount when Fixed, the percent when [discountIsPercent]. */
    val discount: String = "",
    val discountIsPercent: Boolean = false,
    /** The amount when Fixed, the percent when [vatIsPercent]. */
    val vat: String = "",
    val vatIsPercent: Boolean = false,
    val terms: String = "",
    val notes: String = "",
    val lines: List<QuoteLine> = listOf(QuoteLine()),
    val matches: List<CustomerMatch> = emptyList(),
    val matchDismissed: String = "",
    val message: String? = null,
    val savedId: Long? = null,
    val sessionExpired: Boolean = false,
) {
    val totals: QuotationTotals get() = quotationTotals(lines.map { it.qty to it.rate }, discount, vat, discountIsPercent, vatIsPercent)

    /** Web: the mobile's digits and the lower-cased name, the key "keep as new" remembers. */
    val probe: String get() = "${prospectMobile.filter(Char::isDigit)}|${prospectName.trim().lowercase()}"
}

private class ProductHit(val name: String, val salesPrice: String, val unit: String, val code: String)

class QuotationFormViewModel(
    private val quotationId: Long?,
    private val api: WebApi,
    private val ledgers: LedgerRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(QuotationFormUiState(editing = quotationId != null))
    val uiState: StateFlow<QuotationFormUiState> = _uiState.asStateFlow()
    private var productCache: Map<String, ProductHit> = emptyMap()
    private var matchJob: Job? = null

    init {
        load()
    }

    /** New: validity and terms from the branch's Quotation Settings. Edit: the saved quotation. */
    private fun load() = viewModelScope.launch {
        _uiState.update { it.copy(loading = true) }
        val r = api.get(if (quotationId != null) "quotation/show/$quotationId" else "quotation/settings")
        when (r) {
            is Resource.Success -> {
                val p = r.data.jPayload()
                if (quotationId != null) applyLoaded(p) else _uiState.update {
                    val days = p.jInt("validity_days")?.takeIf { d -> d != 0 } ?: 15
                    it.copy(loading = false, validUntil = SimpleDate.today().plusDays(days), terms = p.jStr("terms"))
                }
            }
            is Resource.Error -> _uiState.update {
                it.copy(
                    loading = false,
                    message = r.message.ifBlank { "Could not load the quotation." },
                    sessionExpired = r.isUnauthorized,
                    validUntil = if (quotationId == null) SimpleDate.today().plusDays(15) else it.validUntil,
                )
            }
            Resource.Loading -> Unit
        }
    }

    private fun applyLoaded(q: JsonObject) {
        val status = q.jInt("status") ?: 0
        val customerId = q.jInt("customer_id")
        val items = q.jObjs("items").map { i ->
            QuoteLine(
                productId = i.jStr("product_id"),
                productName = i.jStr("product_name"),
                productCode = i.jStr("product_code"),
                unitId = i.jStr("unit_id"),
                unitName = i.jStr("unit_name"),
                description = i.jStr("description"),
                qty = i.jStr("qty"),
                rate = i.jStr("rate"),
            )
        }
        // NULL percent = a Fixed amount; a number = the percent typed (edit, revise and copy reopen it).
        val discountPct = q.jNumOrNull("discount_percent")
        val vatPct = q.jNumOrNull("vat_percent")
        _uiState.update {
            it.copy(
                loading = false,
                status = status,
                quotationNo = quotationNo(q.jStr("quotation_no"), q.jInt("revision") ?: 0),
                editRefused = status !in 1..3,
                customer = customerId?.let { id ->
                    LedgerDropdownItem(id, q.jObj("customer")?.jStr("name")?.ifBlank { null } ?: q.jStr("customer_name").ifBlank { "#$id" }, null)
                },
                prospectName = q.jStr("prospect_name"),
                prospectMobile = q.jStr("prospect_mobile"),
                prospectAddress = q.jStr("prospect_address"),
                quotationDate = SimpleDate.fromApi(q.jStr("quotation_date").take(10)),
                validUntil = SimpleDate.fromApi(q.jStr("valid_until").take(10)),
                discount = discountPct?.let(::plainNumber) ?: q.jNum("discount").takeIf { d -> d != 0.0 }?.let { _ -> q.jStr("discount") }.orEmpty(),
                discountIsPercent = discountPct != null,
                vat = vatPct?.let(::plainNumber) ?: q.jNum("vat").takeIf { v -> v != 0.0 }?.let { _ -> q.jStr("vat") }.orEmpty(),
                vatIsPercent = vatPct != null,
                terms = q.jStr("terms"),
                notes = q.jStr("notes"),
                lines = items.ifEmpty { listOf(QuoteLine()) },
            )
        }
        // The web's lookup effect runs on the loaded prospect too.
        refreshMatches()
    }

    suspend fun searchCustomers(q: String) = ledgers.searchLedgers(q, acType = "3")

    fun onCustomer(item: LedgerDropdownItem?) {
        _uiState.update { it.copy(customer = item, matches = emptyList()) }
        refreshMatches()
    }

    fun onProspectName(v: String) { _uiState.update { it.copy(prospectName = v) }; refreshMatches() }
    fun onProspectMobile(v: String) { _uiState.update { it.copy(prospectMobile = v) }; refreshMatches() }
    fun onProspectAddress(v: String) = _uiState.update { it.copy(prospectAddress = v) }
    fun onQuotationDate(d: SimpleDate) = _uiState.update { it.copy(quotationDate = d) }
    fun onValidUntil(d: SimpleDate?) = _uiState.update { it.copy(validUntil = d) }
    fun onDiscount(v: String) = _uiState.update { it.copy(discount = v.decimalOnly()) }
    fun onVat(v: String) = _uiState.update { it.copy(vat = v.decimalOnly()) }
    fun onDiscountIsPercent(on: Boolean) = _uiState.update { it.copy(discountIsPercent = on) }
    fun onVatIsPercent(on: Boolean) = _uiState.update { it.copy(vatIsPercent = on) }
    fun onTerms(v: String) = _uiState.update { it.copy(terms = v) }
    fun onNotes(v: String) = _uiState.update { it.copy(notes = v) }

    /**
     * Typing a prospect's mobile or name looks the company's customers up, so
     * the same person is not quoted twice under two names (600 ms, as the web).
     */
    private fun refreshMatches() {
        matchJob?.cancel()
        val s = _uiState.value
        val mobile = s.prospectMobile.filter(Char::isDigit)
        val name = s.prospectName.trim()
        if (s.customer != null || (mobile.length < 6 && name.length < 3) || s.probe == s.matchDismissed) {
            _uiState.update { it.copy(matches = emptyList()) }
            return
        }
        matchJob = viewModelScope.launch {
            delay(600)
            val params = buildMap {
                if (mobile.isNotEmpty()) put("mobile", mobile)
                if (name.isNotEmpty()) put("name", name)
            }
            val found = (api.get("quotation/customer-match", params) as? Resource.Success)?.data?.let(::parseMatches).orEmpty()
            _uiState.update { it.copy(matches = found) }
        }
    }

    fun pickMatch(m: CustomerMatch) {
        matchJob?.cancel()
        _uiState.update { it.copy(customer = LedgerDropdownItem(m.id, m.name, m.mobile.ifBlank { null }), matches = emptyList()) }
    }

    fun keepNew() {
        matchJob?.cancel()
        _uiState.update { it.copy(matchDismissed = it.probe, matches = emptyList()) }
    }

    // ---- Lines ----

    suspend fun searchProducts(q: String): Resource<List<SelectorOption>> {
        if (q.isBlank()) return Resource.Success(emptyList())
        return when (val r = api.get("product/ddl/list", mapOf("q" to q.trim()), emptyOnNotFound = true)) {
            is Resource.Success -> {
                val arr = r.data.get("data").jAsArr() ?: r.data.get("data").jAsObj()?.get("data").jAsArr()
                val rows = arr?.jObjects().orEmpty()
                productCache = productCache + rows.associate { o ->
                    o.jStr("value") to ProductHit(o.jStr("label"), o.jStr("label_4"), o.jStr("label_5"), o.jStr("code"))
                }
                Resource.Success(
                    rows.map { o ->
                        SelectorOption(o.jStr("value"), com.example.cashbookbd.core.ProductLabel.of(o.jStr("code"), o.jStr("label")), o.jStr("label_5").ifBlank { null })
                    },
                )
            }
            is Resource.Error -> r
            Resource.Loading -> Resource.Loading
        }
    }

    private fun setLine(key: Long, change: (QuoteLine) -> QuoteLine) =
        _uiState.update { s -> s.copy(lines = s.lines.map { if (it.key == key) change(it) else it }) }

    fun onProduct(key: Long, option: SelectorOption) {
        val hit = productCache[option.id]
        setLine(key) { line ->
            line.copy(
                productId = option.id,
                productName = hit?.name ?: option.label,
                productCode = hit?.code.orEmpty(),
                unitName = hit?.unit.orEmpty(),
                unitId = "",
                // The sales price fills an empty rate only; a typed rate stays.
                rate = if ((line.rate.toDoubleOrNull() ?: 0.0) != 0.0) line.rate
                else hit?.salesPrice?.takeIf { it.isNotBlank() }?.toDoubleOrNull()?.let(::plainNumber).orEmpty(),
            )
        }
    }

    fun onProductCleared(key: Long) = setLine(key) { it.copy(productId = "", productName = "", productCode = "", unitName = "", unitId = "") }
    fun onDescription(key: Long, v: String) = setLine(key) { it.copy(description = v) }
    fun onQty(key: Long, v: String) = setLine(key) { it.copy(qty = v.decimalOnly()) }
    fun onRate(key: Long, v: String) = setLine(key) { it.copy(rate = v.decimalOnly()) }
    fun addLine() = _uiState.update { it.copy(lines = it.lines + QuoteLine()) }

    fun removeLine(key: Long) = _uiState.update { s ->
        s.copy(lines = if (s.lines.size > 1) s.lines.filter { it.key != key } else listOf(QuoteLine()))
    }

    fun moveLine(index: Int, by: Int) = _uiState.update { s ->
        val target = index + by
        if (target !in s.lines.indices) return@update s
        val next = s.lines.toMutableList()
        next[index] = s.lines[target]
        next[target] = s.lines[index]
        s.copy(lines = next)
    }

    // ---- Save ----

    /** "draft" keeps the status it has (Draft when new); "sent" saves it as Sent. */
    fun save(mode: String, percentOverMessage: String, overSubtotalMessage: String) {
        val s = _uiState.value
        if (s.saving.isNotEmpty() || s.loading) return
        val items = s.lines.filter { it.productId.isNotBlank() }
        val problem = when {
            s.customer == null && s.prospectName.isBlank() -> "Select a customer, or type the prospect's name."
            s.quotationDate == null -> "Give the quotation date."
            items.isEmpty() || items.any { (it.qty.toDoubleOrNull() ?: 0.0) <= 0.0 } -> "Add at least one product with a quantity above zero."
            (s.vatIsPercent && (s.vat.toDoubleOrNull() ?: 0.0) > 100) ||
                (s.discountIsPercent && (s.discount.toDoubleOrNull() ?: 0.0) > 100) -> percentOverMessage
            // Fixed or percent, neither amount may be more than the subtotal.
            (!s.vatIsPercent && overCap(s.vat, false, s.totals.subtotal)) ||
                (!s.discountIsPercent && overCap(s.discount, false, s.totals.subtotal)) -> overSubtotalMessage
            else -> null
        }
        if (problem != null) {
            _uiState.update { it.copy(message = problem) }
            return
        }
        val c = s.customer
        fun JsonObject.textOrNull(key: String, v: String) =
            if (c != null || v.isBlank()) add(key, JsonNull.INSTANCE) else addProperty(key, v.trim())
        val body = JsonObject().apply {
            if (c != null) addProperty("customer_id", c.id) else add("customer_id", JsonNull.INSTANCE)
            textOrNull("prospect_name", s.prospectName)
            textOrNull("prospect_mobile", s.prospectMobile)
            textOrNull("prospect_address", s.prospectAddress)
            addProperty("quotation_date", s.quotationDate!!.toApi())
            s.validUntil?.let { addProperty("valid_until", it.toApi()) } ?: add("valid_until", JsonNull.INSTANCE)
            // The server works the amount out again from the percent; NULL percent = Fixed.
            val t = s.totals
            addProperty("discount", t.discount)
            if (s.discountIsPercent) addProperty("discount_percent", s.discount.toDoubleOrNull() ?: 0.0) else add("discount_percent", JsonNull.INSTANCE)
            addProperty("vat", t.vat)
            if (s.vatIsPercent) addProperty("vat_percent", s.vat.toDoubleOrNull() ?: 0.0) else add("vat_percent", JsonNull.INSTANCE)
            addProperty("terms", s.terms)
            addProperty("notes", s.notes)
            when {
                mode == "sent" -> addProperty("status", 2)
                !s.editing -> addProperty("status", 1)
            }
            add(
                "items",
                JsonArray().apply {
                    items.forEach { l ->
                        add(
                            JsonObject().apply {
                                addProperty("product_id", l.productId.toLongOrNull() ?: 0L)
                                if (l.description.isBlank()) add("description", JsonNull.INSTANCE) else addProperty("description", l.description)
                                addProperty("qty", l.qty.toDoubleOrNull() ?: 0.0)
                                l.unitId.toLongOrNull()?.let { addProperty("unit_id", it) } ?: add("unit_id", JsonNull.INSTANCE)
                                addProperty("rate", l.rate.toDoubleOrNull() ?: 0.0)
                            },
                        )
                    }
                },
            )
        }
        _uiState.update { it.copy(saving = mode) }
        viewModelScope.launch {
            val path = if (quotationId != null) "quotation/update/$quotationId" else "quotation/store"
            when (val r = api.post(path, body)) {
                is Resource.Success -> {
                    val saved = r.data.jPayload()
                    val target = saved.jLong("id") ?: quotationId
                    _uiState.update {
                        it.copy(
                            saving = "",
                            savedId = target,
                            message = "Quotation ${quotationNo(saved.jStr("quotation_no"), saved.jInt("revision") ?: 0)} saved.",
                        )
                    }
                }
                is Resource.Error -> _uiState.update {
                    it.copy(saving = "", message = r.message.ifBlank { "Could not save the quotation." }, sessionExpired = r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onMessageShown() = _uiState.update { it.copy(message = null) }
    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context, quotationId: Long?) = viewModelFactory {
            initializer {
                val app = context.applicationContext
                QuotationFormViewModel(quotationId, ServiceLocator.provideWebApi(app), ServiceLocator.provideLedgerRepository(app))
            }
        }
    }
}

// ---------------------------------------------------------------------------
//  Screen
// ---------------------------------------------------------------------------

/** New (null) and Edit Quotation, web QuotationForm.tsx. On save it opens the quotation's view. */
@Composable
fun QuotationFormScreen(navController: NavController, quotationId: Long?) {
    val viewModel: QuotationFormViewModel = viewModel(
        key = "quotation-form-${quotationId ?: "new"}",
        factory = QuotationFormViewModel.provideFactory(LocalContext.current, quotationId),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val onLogout = rememberQuotationLogout(navController)
    LogoutOnExpiry(state.sessionExpired, viewModel::onSessionExpiredHandled, onLogout)
    SnackOnMessage(state.message, snackbar, viewModel::onMessageShown)

    // Saved: go to the view, the form popped (web navigates to quotation_view).
    LaunchedEffect(state.savedId) {
        val id = state.savedId ?: return@LaunchedEffect
        navController.popBackStack()
        navController.navigate(QuotationMenu.view(id))
    }

    UnsavedChangesGuard(dirty = state.saving.isEmpty() && state.savedId == null && !state.editRefused && state.lines.any { it.productId.isNotBlank() })

    val title = if (state.editing) "Edit Quotation ${state.quotationNo}".trim() else "New Quotation"
    AuthenticatedShell(title = title, currentRoute = QuotationMenu.ROUTE_HOME, navController = navController as NavHostController, onLogout = onLogout) {
        Box(Modifier.fillMaxSize()) {
            if (state.editRefused) {
                Column(Modifier.fillMaxWidth().padding(ScreenGutter), verticalArrangement = Arrangement.spacedBy(Spacing.field)) {
                    FieldHint(
                        text = "This quotation can no longer be edited: it is rejected, invoiced or replaced by a newer revision. Use Revise or Copy to make a new one.",
                        isError = true,
                    )
                    quotationId?.let { id ->
                        PrimaryButton(text = "View Quotation", onClick = {
                            navController.popBackStack()
                            navController.navigate(QuotationMenu.view(id))
                        })
                    }
                }
            } else {
                QuotationFormBody(state, viewModel)
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 88.dp))
        }
    }
}

@Composable
private fun QuotationFormBody(state: QuotationFormUiState, viewModel: QuotationFormViewModel) {
    val colors = MaterialTheme.appColors
    HeroSheet(
        modifier = Modifier.fillMaxSize(),
        hero = { FormHeroFigure(figure = kitMoney(state.totals.total), caption = "Total") },
    ) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = ScreenGutter, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.field),
        ) {
            if (state.loading) FieldHint(text = "Loading...")

            // ---- Customer, or a prospect ----
            SearchableLedgerDropdown(
                selectedLedger = state.customer,
                onLedgerSelected = viewModel::onCustomer,
                searchLedgers = viewModel::searchCustomers,
                label = "Customer",
                placeholder = "Select an existing customer",
                onCleared = { viewModel.onCustomer(null) },
            )
            if (state.customer == null) {
                FieldHint(text = "Or, for someone who is not a customer yet, type their name and mobile:")
                AppTextField(state.prospectName, viewModel::onProspectName, label = "Name", imeAction = ImeAction.Next, modifier = Modifier.fillMaxWidth())
                AppTextField(state.prospectMobile, viewModel::onProspectMobile, label = "Mobile", keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next, modifier = Modifier.fillMaxWidth())
                AppTextField(state.prospectAddress, viewModel::onProspectAddress, label = "Address", imeAction = ImeAction.Next, modifier = Modifier.fillMaxWidth())
                if (state.matches.isNotEmpty()) {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("This customer already exists — use it?", fontWeight = AppFontWeight.SemiBold, color = colors.warning, modifier = Modifier.weight(1f))
                                LinkButton(text = "No, keep as new", onClick = viewModel::keepNew)
                            }
                            state.matches.forEach { m ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        listOf(m.name, m.mobile, m.address).filter { it.isNotBlank() }.joinToString(" · ") +
                                            when (m.match) { "mobile" -> " (same mobile)"; "name" -> " (similar name)"; "" -> ""; else -> " (${m.match})" },
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    LinkButton(text = "Use this customer", onClick = { viewModel.pickMatch(m) })
                                }
                            }
                        }
                    }
                }
            }

            // ---- Dates ----
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppDateField(label = "Quotation Date", date = state.quotationDate, onPicked = viewModel::onQuotationDate, placeholder = "dd/mm/yyyy", modifier = Modifier.weight(1f))
                AppDateField(label = "Valid Until", date = state.validUntil, onPicked = viewModel::onValidUntil, placeholder = "dd/mm/yyyy", modifier = Modifier.weight(1f))
            }
            if (state.validUntil != null) {
                LinkButton(text = "Clear Valid Until", onClick = { viewModel.onValidUntil(null) })
            }

            // ---- Lines ----
            // One empty line is enough: Add Line goes to the one already waiting (web).
            val emptyKey = state.lines.firstOrNull { it.productId.isBlank() }?.key
            val emptyFocus = remember { FocusRequester() }
            state.lines.forEachIndexed { index, line ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${index + 1}.", fontWeight = AppFontWeight.SemiBold)
                        SearchableSelectDropdown(
                            modifier = if (line.key == emptyKey) Modifier.focusRequester(emptyFocus) else Modifier,
                            selected = line.productId.takeIf { it.isNotBlank() }?.let { SelectorOption(it, com.example.cashbookbd.core.ProductLabel.shown(line.productCode, line.productName), line.unitName.ifBlank { null }) },
                            onSelected = { viewModel.onProduct(line.key, it) },
                            search = viewModel::searchProducts,
                            label = "Product",
                            placeholder = "Search product",
                            emptyText = "No product found",
                            onCleared = { viewModel.onProductCleared(line.key) },
                        )
                        AppTextField(line.description, { viewModel.onDescription(line.key, it) }, label = "Description", imeAction = ImeAction.Next, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppTextField(
                                line.qty, { viewModel.onQty(line.key, it) },
                                label = "Qty" + (line.unitName.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""),
                                keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next, modifier = Modifier.weight(1f),
                            )
                            AppTextField(line.rate, { viewModel.onRate(line.key, it) }, label = "Rate", keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next, modifier = Modifier.weight(1f))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Line Total: ${kitMoney(quoteLineTotal(line.qty, line.rate))}", fontWeight = AppFontWeight.SemiBold, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            LinkButton(text = "Up", onClick = { viewModel.moveLine(index, -1) }, enabled = index > 0)
                            LinkButton(text = "Down", onClick = { viewModel.moveLine(index, 1) }, enabled = index < state.lines.lastIndex)
                            LinkButton(text = "Remove", onClick = { viewModel.removeLine(line.key) }, color = colors.dangerText)
                        }
                    }
                }
            }
            AddButton(text = "Add Line", onClick = { if (emptyKey != null) emptyFocus.requestFocus() else viewModel.addLine() })

            // ---- Terms and notes ----
            AppTextField(state.terms, viewModel::onTerms, label = "Terms & Conditions", multiline = true, modifier = Modifier.fillMaxWidth())
            AppTextField(state.notes, viewModel::onNotes, label = "Notes", multiline = true, modifier = Modifier.fillMaxWidth())

            // ---- Totals ----
            val t = state.totals
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row {
                        Text("Subtotal", modifier = Modifier.weight(1f))
                        Text(kitMoney(t.subtotal))
                    }
                    ValueRow(stringResource(R.string.quotation_vat), state.vatIsPercent, viewModel::onVatIsPercent, state.vat, viewModel::onVat, t.vat, t.subtotal, ImeAction.Next)
                    ValueRow(stringResource(R.string.quotation_discount), state.discountIsPercent, viewModel::onDiscountIsPercent, state.discount, viewModel::onDiscount, t.discount, t.subtotal, ImeAction.Done)
                    Row {
                        Text("Total", fontWeight = AppFontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(kitMoney(t.total), fontWeight = AppFontWeight.Bold)
                    }
                }
            }
        }
        FormBottomBar {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val percentOver = stringResource(R.string.quotation_percent_over)
                val overSubtotal = stringResource(R.string.quotation_over_subtotal)
                val busy = state.saving.isNotEmpty() || state.loading
                PrimaryButton(
                    text = if (state.editing) "Save" else "Save as Draft",
                    onClick = { viewModel.save("draft", percentOver, overSubtotal) },
                    isLoading = state.saving == "draft",
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                )
                // Offered while new, or while the saved quote is still a Draft.
                if (!state.editing || state.status == 1) {
                    SecondaryButton(
                        text = "Save & Mark Sent",
                        onClick = { viewModel.save("sent", percentOver, overSubtotal) },
                        isLoading = state.saving == "sent",
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** One totals row (web valueRow): Fixed / Percentage (%), the value, and the worked-out amount when %. */
@Composable
private fun ValueRow(
    label: String,
    isPercent: Boolean,
    onIsPercent: (Boolean) -> Unit,
    value: String,
    onValue: (String) -> Unit,
    amount: Double,
    subtotal: Double,
    imeAction: ImeAction,
) {
    val fixed = SelectorOption("fixed", stringResource(R.string.quotation_fixed))
    val percent = SelectorOption("percent", stringResource(R.string.quotation_percent))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        AppSelectDropdown(
            label = stringResource(R.string.quotation_type),
            options = listOf(fixed, percent),
            selected = if (isPercent) percent else fixed,
            onSelected = { onIsPercent(it.id == "percent") },
            modifier = Modifier.weight(1f),
        )
        AppTextField(
            value, onValue,
            label = if (isPercent) "$label (%)" else label,
            keyboardType = KeyboardType.Decimal, imeAction = imeAction, modifier = Modifier.weight(1f),
        )
    }
    if (isPercent) FieldHint(text = stringResource(R.string.quotation_percent_amount, kitMoney(amount)))
    if (overCap(value, isPercent, subtotal)) FieldHint(text = stringResource(R.string.quotation_over_subtotal), isError = true)
}
