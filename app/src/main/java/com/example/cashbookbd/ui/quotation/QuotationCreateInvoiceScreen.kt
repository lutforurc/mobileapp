package com.example.cashbookbd.ui.quotation

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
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
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.remote.WebApi
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.ParityRoutes
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.quotation.QuotationMenu
import com.example.cashbookbd.ui.common.ReloadOnResume
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.FieldHint
import com.example.cashbookbd.ui.components.FormBottomBar
import com.example.cashbookbd.ui.components.IconBadge
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.StatusChip
import com.example.cashbookbd.ui.components.StatusTone
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.invoice.CurrentBranchCache
import com.example.cashbookbd.ui.invoice.TilesBranch
import com.example.cashbookbd.ui.reports.LogoutOnExpiry
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.appColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One line of quotation/prefill/{id}: qty is what is still left to invoice. */
data class QuotationPrefillItem(
    val productId: String,
    val productName: String,
    val productCode: String,
    val qty: Double,
    val rate: Double,
)

/** The web's QuotationPrefill, plus the customer the confirm step chose (null = Later). */
data class QuotationPrefill(
    val quotationId: Long,
    val quotationNo: String,
    val revision: Int,
    val isExpired: Boolean,
    val validUntil: String,
    val customerId: Int?,
    val prospectName: String,
    val prospectMobile: String,
    val prospectAddress: String,
    /** The quote's one discount / VAT amount; the server sends 0 after its first invoice. */
    val discount: Double,
    val vat: Double,
    val notes: String,
    val items: List<QuotationPrefillItem>,
    val customer: LedgerDropdownItem? = null,
)

/**
 * The quotation the Tiles sales form is opened to convert — the web's
 * `?quotation=<id>`, carried one-shot like VoucherEdit.handOff.
 */
object QuotationInvoice {
    @Volatile
    private var pending: QuotationPrefill? = null

    fun handOff(prefill: QuotationPrefill) {
        pending = prefill
    }

    fun take(): QuotationPrefill? = synchronized(this) { pending.also { pending = null } }
}

internal fun parsePrefill(p: com.google.gson.JsonObject): QuotationPrefill? {
    val id = p.jNum("quotation_id").toLong().takeIf { it > 0 } ?: return null
    val prospect = p.jObj("prospect")
    return QuotationPrefill(
        quotationId = id,
        quotationNo = p.jStr("quotation_no"),
        revision = p.jInt("revision") ?: 0,
        isExpired = p.jBool("is_expired"),
        validUntil = p.jStr("valid_until"),
        customerId = p.jInt("customer_id"),
        prospectName = prospect?.jStr("name").orEmpty(),
        prospectMobile = prospect?.jStr("mobile").orEmpty(),
        prospectAddress = prospect?.jStr("address").orEmpty(),
        discount = p.jNum("discount"),
        vat = p.jNum("vat"),
        notes = p.jStr("notes"),
        items = p.jObjs("items").map { i ->
            QuotationPrefillItem(i.jStr("product_id"), i.jStr("product_name"), i.jStr("product_code"), i.jNum("qty"), i.jNum("rate"))
        },
    )
}

data class QuotationConvertUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val prefill: QuotationPrefill? = null,
    val candidatesLoading: Boolean = false,
    val candidates: List<CustomerMatch> = emptyList(),
    val sessionExpired: Boolean = false,
)

class QuotationConvertViewModel(private val quotationId: Long, private val api: WebApi) : ViewModel() {
    private val _uiState = MutableStateFlow(QuotationConvertUiState())
    val uiState: StateFlow<QuotationConvertUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            when (val r = api.get("quotation/prefill/$quotationId")) {
                is Resource.Success -> {
                    val prefill = parsePrefill(r.data.jPayload())
                    _uiState.update {
                        it.copy(loading = false, prefill = prefill, error = if (prefill == null) "The quotation could not be loaded." else null)
                    }
                    if (prefill != null) loadCandidates()
                }
                is Resource.Error -> _uiState.update {
                    it.copy(loading = false, error = "The quotation could not be loaded. ${r.message}".trim(), sessionExpired = r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    /**
     * Web QuotationCustomerConfirm: the customer the quote names (its mobile
     * may have been wrong, so it is re-read), then whoever matches by mobile or name.
     */
    fun loadCandidates() {
        val q = _uiState.value.prefill ?: return
        _uiState.update { it.copy(candidatesLoading = true) }
        viewModelScope.launch {
            val own: CustomerMatch? = if (q.customerId == null) null else {
                val c = (api.get("quotation/show/${q.quotationId}") as? Resource.Success)?.data?.jPayload()?.jObj("customer")
                val id = c?.jInt("id")
                if (c == null || id == null) null
                else CustomerMatch(id, c.jStr("name"), c.jStr("mobile"), c.jStr("address"), "", onQuotation = true)
            }
            val params = mapOf(
                "mobile" to (own?.mobile?.ifBlank { null } ?: q.prospectMobile),
                "name" to (own?.name?.ifBlank { null } ?: q.prospectName),
            )
            val matches = (api.get("quotation/customer-match", params) as? Resource.Success)?.data?.let(::parseMatches).orEmpty()
            val first = own
            _uiState.update {
                it.copy(
                    candidatesLoading = false,
                    candidates = if (first != null) listOf(first) + matches.filter { m -> m.id != first.id } else matches,
                )
            }
        }
    }

    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context, quotationId: Long) = viewModelFactory {
            initializer { QuotationConvertViewModel(quotationId, ServiceLocator.provideWebApi(context.applicationContext)) }
        }
    }
}

/**
 * The web's Create Invoice: the quotation's prefill, the accountant's customer
 * check, then the Tiles sales form with the remaining lines, the TDS / VAT and
 * the discount on it. The web converts on the Tiles form only; any other branch
 * gets the notice and the ordinary sales form, empty.
 */
@Composable
fun QuotationCreateInvoiceScreen(navController: NavController, quotationId: Long) {
    val context = LocalContext.current
    val viewModel: QuotationConvertViewModel = viewModel(
        key = "quotation-convert-$quotationId",
        factory = QuotationConvertViewModel.provideFactory(context, quotationId),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val onLogout = rememberQuotationLogout(navController)
    LogoutOnExpiry(state.sessionExpired, viewModel::onSessionExpiredHandled, onLogout)
    // Back from Add Customer: the new customer now matches by mobile or name.
    ReloadOnResume { viewModel.loadCandidates() }

    val sessionManager = remember { ServiceLocator.provideSessionManager(context) }
    val session by sessionManager.state.collectAsStateWithLifecycle()
    val api = remember { ServiceLocator.provideWebApi(context.applicationContext) }
    var branch by remember { mutableStateOf(CurrentBranchCache.value) }
    LaunchedEffect(Unit) { branch = CurrentBranchCache.load(api) }
    val isTiles = TilesBranch.isTiles(session.settings, branch)

    val openTiles: (LedgerDropdownItem?) -> Unit = { customer ->
        state.prefill?.let { QuotationInvoice.handOff(it.copy(customer = customer)) }
        navController.popBackStack()
        navController.navigate(ParityRoutes.TILES_SALES)
    }

    AuthenticatedShell(title = "Confirm customer", currentRoute = QuotationMenu.ROUTE_HOME, navController = navController as NavHostController, onLogout = onLogout) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = ScreenGutter, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(Spacing.field),
                ) {
                    val q = state.prefill
                    when {
                        state.loading -> FieldHint(text = "Loading quotation…")
                        state.error != null -> FieldHint(text = state.error.orEmpty(), isError = true)
                        !isTiles -> {
                            FieldHint(text = "Converting a quotation is available on Tiles sales branches only for now. This form opened empty.", isError = true)
                            PrimaryButton(text = "Open Sales Invoice", onClick = { navController.navigate(Routes.invoiceView("sales")) })
                        }
                        q != null -> ConfirmBody(q, state, onPick = openTiles)
                    }
                }
                if (isTiles && state.prefill != null) {
                    FormBottomBar {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Later: the form opens with the lines; picking a customer there confirms it.
                            SecondaryButton(text = "Later", onClick = { openTiles(null) }, modifier = Modifier.weight(1f))
                            PrimaryButton(text = "Add as customer", onClick = { navController.navigate(Routes.CUSTOMER_ADD) }, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfirmBody(
    q: QuotationPrefill,
    state: QuotationConvertUiState,
    onPick: (LedgerDropdownItem) -> Unit,
) {
    val colors = MaterialTheme.appColors
    val small = MaterialTheme.typography.bodySmall

    // Which quotation the invoice comes from.
    InfoCard(Icons.Filled.Description, colors.action, trailing = { if (q.isExpired) ExpiredChip() }) {
        Text("From quotation", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
        Text("${q.quotationNo} Rev ${q.revision}", style = MaterialTheme.typography.titleSmall, fontWeight = AppFontWeight.SemiBold, color = colors.text)
        if (q.isExpired) {
            val until = SimpleDate.fromApi(q.validUntil.take(10))?.toDisplay().orEmpty()
            Text("Valid until $until", style = small, color = colors.dangerText)
        }
    }
    if (q.customerId == null && (q.prospectName.isNotBlank() || q.prospectMobile.isNotBlank())) {
        InfoCard(Icons.Filled.Person, colors.warning) {
            Text("Name on the quotation", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
            Text(q.prospectName.ifBlank { "-" }, style = MaterialTheme.typography.titleSmall, fontWeight = AppFontWeight.SemiBold, color = colors.text)
            val contact = listOf(q.prospectMobile, q.prospectAddress).filter { it.isNotBlank() }.joinToString(" · ")
            if (contact.isNotEmpty()) Text(contact, style = small, color = colors.textMuted)
        }
    }

    Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("Choose the customer", style = MaterialTheme.typography.titleSmall, fontWeight = AppFontWeight.SemiBold, color = colors.textOnScreen)
        Text("Pick the customer for this invoice, or add the person as a new customer.", style = small, color = colors.textOnScreenMuted)
    }
    if (state.candidatesLoading) FieldHint(text = "Loading quotation…")
    if (!state.candidatesLoading && state.candidates.isEmpty()) FieldHint(text = "No matching customer found.")
    state.candidates.forEach { c ->
        InfoCard(
            Icons.Filled.Person,
            colors.info,
            trailing = {
                SecondaryButton(text = "Select", onClick = { onPick(LedgerDropdownItem(c.id, c.name, c.mobile.ifBlank { null })) }, compact = true)
            },
        ) {
            Text(c.name, style = MaterialTheme.typography.titleSmall, fontWeight = AppFontWeight.SemiBold, color = colors.text)
            val contact = listOf(c.mobile, c.address).filter { it.isNotBlank() }.joinToString(" · ")
            if (contact.isNotEmpty()) Text(contact, style = small, color = colors.textMuted)
            // Why this customer is offered: the quote names them, or they match it.
            when {
                c.onQuotation -> StatusChip("On the quotation", tone = StatusTone.Primary, compact = true)
                c.match == "mobile" -> StatusChip("Mobile matches", tone = StatusTone.Success, compact = true)
                c.match.isNotBlank() -> StatusChip("Name matches", tone = StatusTone.Neutral, compact = true)
            }
        }
    }
}

/** One card of this screen: a tinted icon tile, the lines beside it, and what sits at the right edge. */
@Composable
private fun InfoCard(
    icon: ImageVector,
    tone: Color,
    trailing: @Composable () -> Unit = {},
    lines: @Composable ColumnScope.() -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBadge(icon = icon, color = tone, size = 36.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp), content = lines)
            trailing()
        }
    }
}
