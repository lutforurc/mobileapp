package com.example.cashbookbd.ui.realestate

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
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
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jNumOrNull
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jRows
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.remote.WebApi
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppAlertDialog
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SearchableSelectDropdown
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.DateField
import com.example.cashbookbd.ui.reports.LogoutOnExpiry
import com.example.cashbookbd.ui.reports.ReportColWidth
import com.example.cashbookbd.ui.reports.ReportColumn
import com.example.cashbookbd.ui.reports.ReportNote
import com.example.cashbookbd.ui.reports.ReportTable
import com.example.cashbookbd.ui.reports.ReportTableCell
import com.example.cashbookbd.ui.reports.SnackOnMessage
import com.example.cashbookbd.ui.reports.cellText
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.AppShape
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
 * Real estate step 8 (web 1f7882c9): Fitting Templates (Setup) and Unit
 * Fittings (Sales). Endpoints `real-estate/fittings/...`; the server gates them
 * itself (`real.estate.fittings.view` reads, `.create` writes — a refusal is a
 * 403 with its message). Saving a unit's changes posts the change charge to the
 * buyer's ledger as a REAL journal — never smoke-test it. Prints are web-only.
 */

/** A Product List pick as a fittings line wants it: rate = sales price, else purchase price. */
data class FitProduct(val id: String, val name: String, val unit: String, val brand: String, val rate: Double)

/** `product/ddl/list?q=` — the same search the web's ProductDropdown runs. */
private class FitProductSearch(private val api: WebApi) {
    private val seen = mutableMapOf<String, FitProduct>()
    fun picked(id: String) = seen[id]
    suspend fun search(q: String): Resource<List<SelectorOption>> {
        if (q.trim().length < 3) return Resource.Success(emptyList())
        return when (val r = api.get("product/ddl/list", mapOf("q" to q.trim()))) {
            is Resource.Success -> Resource.Success(
                r.data.jRows().map { o ->
                    val sales = o.jNum("label_4")
                    val p = FitProduct(
                        id = o.jStr("value"), name = o.jStr("label"), unit = o.jStr("label_5"),
                        brand = o.jStr("brand"), rate = if (sales > 0) sales else o.jNum("label_3"),
                    )
                    seen[p.id] = p
                    SelectorOption(p.id, p.name)
                },
            )
            is Resource.Error -> r
            Resource.Loading -> Resource.Loading
        }
    }
}

/** The web's lineCharge — the server works it out again on save. */
fun fittingLineCharge(qty: Double, rate: Double, newQty: Double?, newRate: Double?): Double {
    val nq = newQty ?: qty
    val nr = newRate ?: rate
    return Math.round((maxOf(0.0, nr - rate) * minOf(nq, qty) + maxOf(0.0, nq - qty) * nr) * 100) / 100.0
}

private fun numText(v: Double) = if (v == Math.floor(v)) v.toLong().toString() else v.toString()
private fun JsonObject.putNullable(key: String, v: String?) =
    if (v.isNullOrBlank()) add(key, JsonNull.INSTANCE) else addProperty(key, v)

/** Brands as the web stores them: names joined with ", ". The picker appends one. */
@Composable
private fun BrandsField(brands: List<String>, value: String, onChange: (String) -> Unit) {
    AppTextField(value = value, onValueChange = onChange, label = "Brands", modifier = Modifier.fillMaxWidth())
    if (brands.isNotEmpty()) {
        AppSelectDropdown(
            label = "Add brand",
            options = brands.map { SelectorOption(it, it) },
            selected = null,
            onSelected = { pick ->
                val names = value.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                if (pick.id !in names) onChange((names + pick.id).joinToString(", "))
            },
            placeholder = "Select brands",
        )
    }
}

private suspend fun loadBrands(api: WebApi): List<String> =
    (api.get("real-estate/fittings/catalogue") as? Resource.Success)?.data
        ?.jObj("data")?.jObj("data")?.jObjs("brands")?.map { it.jStr("name") }.orEmpty()

// ---------------------------------------------------------------------------
// Fitting Templates
// ---------------------------------------------------------------------------

data class TemplateLine(
    val productId: String = "", val productName: String = "", val brands: String = "",
    val unit: String = "", val qty: String = "", val rate: String = "",
)

data class TemplateDraft(val id: Int = 0, val name: String = "", val notes: String = "", val lines: List<TemplateLine> = listOf(TemplateLine()))

data class FittingTemplatesUiState(
    val templates: List<JsonObject> = emptyList(),
    val brands: List<String> = emptyList(),
    val draft: TemplateDraft? = null,
    val confirmDelete: JsonObject? = null,
    val busy: Boolean = false,
    val message: String? = null,
    val sessionExpired: Boolean = false,
)

class FittingTemplatesViewModel(private val api: WebApi) : ViewModel() {
    private val _uiState = MutableStateFlow(FittingTemplatesUiState())
    val uiState: StateFlow<FittingTemplatesUiState> = _uiState.asStateFlow()
    private val products = FitProductSearch(api)

    init {
        load()
        viewModelScope.launch { _uiState.update { it.copy(brands = loadBrands(api)) } }
    }

    private fun load() = viewModelScope.launch {
        when (val r = api.get("real-estate/fittings/templates")) {
            is Resource.Success -> _uiState.update { it.copy(templates = r.data.jRows()) }
            is Resource.Error -> _uiState.update { it.copy(message = r.message, sessionExpired = r.isUnauthorized) }
            Resource.Loading -> Unit
        }
    }

    suspend fun searchProducts(q: String) = products.search(q)

    fun newTemplate() = _uiState.update { it.copy(draft = TemplateDraft()) }
    fun cancel() = _uiState.update { it.copy(draft = null) }
    fun edit(t: JsonObject) = _uiState.update {
        it.copy(
            draft = TemplateDraft(
                id = t.jInt("id") ?: 0, name = t.jStr("name"), notes = t.jStr("notes"),
                lines = t.jObjs("lines").map { l ->
                    TemplateLine(l.jStr("product_id"), l.jStr("product_name"), l.jStr("brands"), l.jStr("unit_name"), numText(l.jNum("qty")), numText(l.jNum("rate")))
                },
            ),
        )
    }

    fun onDraft(transform: (TemplateDraft) -> TemplateDraft) = _uiState.update { s -> s.copy(draft = s.draft?.let(transform)) }
    fun setLine(index: Int, transform: (TemplateLine) -> TemplateLine) =
        onDraft { d -> d.copy(lines = d.lines.mapIndexed { i, l -> if (i == index) transform(l) else l }) }

    /** Picking a product fills its unit, rate and brand; each stays editable. */
    fun pickProduct(index: Int, option: SelectorOption) {
        val p = products.picked(option.id) ?: return
        setLine(index) { it.copy(productId = p.id, productName = p.name, unit = p.unit, rate = numText(p.rate), brands = it.brands.ifBlank { p.brand }) }
    }

    fun save() {
        val d = _uiState.value.draft ?: return
        val lines = d.lines.filter { it.productId.isNotBlank() }
        if (d.name.isBlank() || lines.isEmpty() || lines.any { (it.qty.toDoubleOrNull() ?: 0.0) <= 0 || it.rate.isBlank() }) {
            _uiState.update { it.copy(message = "Give the template a name and at least one line with an item, a quantity and a rate.") }
            return
        }
        val body = JsonObject().apply {
            if (d.id > 0) addProperty("id", d.id) else add("id", JsonNull.INSTANCE)
            addProperty("name", d.name)
            addProperty("notes", d.notes)
            add("lines", JsonArray().apply {
                lines.forEach { l ->
                    add(JsonObject().apply {
                        addProperty("product_id", l.productId.toInt())
                        addProperty("product_name", l.productName)
                        addProperty("brands", l.brands)
                        addProperty("unit_name", l.unit)
                        addProperty("qty", l.qty)
                        addProperty("rate", l.rate)
                    })
                }
            })
        }
        write("real-estate/fittings/templates/save", body) { _uiState.update { it.copy(draft = null) } }
    }

    fun askDelete(t: JsonObject?) = _uiState.update { it.copy(confirmDelete = t) }
    fun delete() {
        val id = _uiState.value.confirmDelete?.jInt("id") ?: return
        write("real-estate/fittings/templates/delete", JsonObject().apply { addProperty("id", id) }) {
            _uiState.update { it.copy(confirmDelete = null) }
        }
    }

    private fun write(path: String, body: JsonObject, after: () -> Unit) {
        if (_uiState.value.busy) return
        _uiState.update { it.copy(busy = true) }
        viewModelScope.launch {
            when (val r = api.post(path, body)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(busy = false, message = r.data.jStr("message").ifBlank { "Saved." }) }
                    after()
                    load()
                }
                is Resource.Error -> _uiState.update { it.copy(busy = false, message = r.message, sessionExpired = r.isUnauthorized) }
                Resource.Loading -> Unit
            }
        }
    }

    fun onMessageShown() = _uiState.update { it.copy(message = null) }
    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer { FittingTemplatesViewModel(ServiceLocator.provideWebApi(context.applicationContext)) }
        }
    }
}

private fun templateValue(lines: List<Pair<Double, Double>>) = lines.sumOf { (q, r) -> q * r }

@Composable
fun FittingTemplatesScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    viewModel: FittingTemplatesViewModel = viewModel(factory = FittingTemplatesViewModel.provideFactory(LocalContext.current)),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LogoutOnExpiry(state.sessionExpired, viewModel::onSessionExpiredHandled, onLogout)
    SnackOnMessage(state.message, snackbar, viewModel::onMessageShown)
    val muted = MaterialTheme.appColors.textMuted

    AuthenticatedShell(title = "Fitting Templates", currentRoute = Routes.REAL_ESTATE, navController = navController, onLogout = onLogout) {
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Products come from the Product List and brands from the Brand list. Picking a product fills its unit and rate; both can be changed on the line.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textOnScreenMuted,
                )
                val draft = state.draft
                if (draft == null) {
                    PrimaryButton("New template", onClick = viewModel::newTemplate)
                    if (state.templates.isEmpty()) ReportNote("No templates yet.")
                    state.templates.forEach { t ->
                        val lines = t.jObjs("lines")
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(t.jStr("name"), fontWeight = AppFontWeight.SemiBold)
                                        Text(
                                            "Lines: ${lines.size} · ${AmountFormat.format(templateValue(lines.map { it.jNum("qty") to it.jNum("rate") }))}",
                                            style = MaterialTheme.typography.labelSmall, color = muted,
                                        )
                                    }
                                    IconButton(onClick = { viewModel.edit(t) }) { Icon(Icons.Filled.Edit, contentDescription = "Edit") }
                                    IconButton(onClick = { viewModel.askDelete(t) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.appColors.danger)
                                    }
                                }
                                Text(
                                    lines.joinToString(" · ") { l ->
                                        l.jStr("product_name") + l.jStr("brands").takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty() +
                                            " — ${numText(l.jNum("qty"))} ${l.jStr("unit_name")}"
                                    },
                                    style = MaterialTheme.typography.labelSmall, color = muted,
                                )
                            }
                        }
                    }
                } else {
                    AppTextField(draft.name, { v -> viewModel.onDraft { it.copy(name = v) } }, "Template name", Modifier.fillMaxWidth())
                    AppTextField(draft.notes, { v -> viewModel.onDraft { it.copy(notes = v) } }, "Notes", Modifier.fillMaxWidth())
                    draft.lines.forEachIndexed { index, line ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Line ${index + 1}", fontWeight = AppFontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    IconButton(onClick = { viewModel.onDraft { d -> d.copy(lines = d.lines.filterIndexed { i, _ -> i != index }) } }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Remove line", tint = MaterialTheme.appColors.danger)
                                    }
                                }
                                SearchableSelectDropdown(
                                    selected = line.productId.takeIf { it.isNotBlank() }?.let { SelectorOption(it, line.productName) },
                                    onSelected = { viewModel.pickProduct(index, it) },
                                    search = viewModel::searchProducts,
                                    label = "Product",
                                    placeholder = "Type 3+ chars to search…",
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                BrandsField(state.brands, line.brands) { v -> viewModel.setLine(index) { it.copy(brands = v) } }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AppTextField(line.unit, { v -> viewModel.setLine(index) { it.copy(unit = v) } }, "Unit", Modifier.weight(1f))
                                    AppTextField(line.qty, { v -> viewModel.setLine(index) { it.copy(qty = v) } }, "Qty", Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
                                    AppTextField(line.rate, { v -> viewModel.setLine(index) { it.copy(rate = v) } }, "Rate", Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
                                }
                            }
                        }
                    }
                    SecondaryButton("Add line", onClick = { viewModel.onDraft { it.copy(lines = it.lines + TemplateLine()) } })
                    Text(
                        "Value: ${AmountFormat.format(templateValue(draft.lines.map { (it.qty.toDoubleOrNull() ?: 0.0) to (it.rate.toDoubleOrNull() ?: 0.0) }))}",
                        fontWeight = AppFontWeight.SemiBold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton("Cancel", onClick = viewModel::cancel, modifier = Modifier.weight(1f))
                        PrimaryButton("Save", onClick = viewModel::save, isLoading = state.busy, modifier = Modifier.weight(1f))
                    }
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }

    state.confirmDelete?.let { t ->
        AppAlertDialog(
            title = "Delete",
            message = "Delete \"${t.jStr("name")}\"?",
            confirmText = "Delete",
            onConfirm = viewModel::delete,
            onDismiss = { viewModel.askDelete(null) },
            dismissText = "Cancel",
            destructive = true,
            isLoading = state.busy,
        )
    }
}

// ---------------------------------------------------------------------------
// Unit Fittings
// ---------------------------------------------------------------------------

data class UnitFitLine(
    val productId: String, val productName: String, val brands: String, val unit: String,
    val qty: String, val rate: String,
    val newProductId: String = "", val newProductName: String = "", val newBrands: String = "",
    val newUnit: String = "", val newQty: String = "", val newRate: String = "",
) {
    private val q get() = qty.toDoubleOrNull() ?: 0.0
    private val r get() = rate.toDoubleOrNull() ?: 0.0
    val changed: Boolean get() = newProductId.isNotBlank() ||
        (newQty.isNotBlank() && newQty.toDoubleOrNull() != q) ||
        (newRate.isNotBlank() && newRate.toDoubleOrNull() != r)
    val charge: Double get() = if (changed) fittingLineCharge(q, r, newQty.toDoubleOrNull(), newRate.toDoubleOrNull()) else 0.0
}

data class OpenUnit(
    val unitId: Int, val title: String, val customer: String,
    val lines: List<UnitFitLine>, val notes: String,
    val vrNo: String, val chargeDate: String, val approved: Boolean,
    /** What was loaded, to tell an unsaved edit. */
    val snapshot: Pair<List<UnitFitLine>, String>,
) {
    val dirty: Boolean get() = (lines to notes) != snapshot
}

data class UnitFittingsUiState(
    val buildings: List<SelectorOption> = emptyList(),
    val templates: List<SelectorOption> = emptyList(),
    val brands: List<String> = emptyList(),
    val building: SelectorOption? = null,
    val template: SelectorOption? = null,
    /** Blank = all sizes. */
    val size: String = "",
    val rows: List<JsonObject> = emptyList(),
    val open: OpenUnit? = null,
    val date: SimpleDate = SimpleDate.today(),
    val confirmClear: Boolean = false,
    val confirmDiscard: Boolean = false,
    val busy: String = "",
    val message: String? = null,
    val sessionExpired: Boolean = false,
) {
    val sizes: List<Double> get() = rows.map { it.jNum("size_sqft") }.filter { it > 0 }.distinct().sorted()
    val withList: Int get() = rows.count { it.jStr("fitting_id").isNotBlank() }
}

class UnitFittingsViewModel(private val api: WebApi) : ViewModel() {
    private val _uiState = MutableStateFlow(UnitFittingsUiState())
    val uiState: StateFlow<UnitFittingsUiState> = _uiState.asStateFlow()
    private val products = FitProductSearch(api)

    init {
        viewModelScope.launch {
            val b = api.get("real-estate/fittings/buildings")
            val t = api.get("real-estate/fittings/templates")
            _uiState.update {
                it.copy(
                    buildings = (b as? Resource.Success)?.data?.jRows().orEmpty()
                        .map { o -> SelectorOption(o.jStr("id"), "${o.jStr("project_name")} — ${o.jStr("name")}") },
                    templates = (t as? Resource.Success)?.data?.jRows().orEmpty().map { o -> SelectorOption(o.jStr("id"), o.jStr("name")) },
                    message = (b as? Resource.Error)?.message,
                    sessionExpired = (b as? Resource.Error)?.isUnauthorized == true,
                )
            }
            _uiState.update { it.copy(brands = loadBrands(api)) }
        }
    }

    suspend fun searchProducts(q: String) = products.search(q)

    fun onBuilding(o: SelectorOption) {
        _uiState.update { it.copy(building = o, size = "", open = null, rows = emptyList()) }
        loadUnits()
    }

    fun onTemplate(o: SelectorOption) = _uiState.update { it.copy(template = o) }
    fun onSize(o: SelectorOption) = _uiState.update { it.copy(size = o.id) }
    fun onDate(d: SimpleDate) = _uiState.update { it.copy(date = d) }

    private fun loadUnits() {
        val id = _uiState.value.building?.id ?: return
        viewModelScope.launch {
            when (val r = api.get("real-estate/fittings/units", mapOf("building_id" to id))) {
                is Resource.Success -> _uiState.update { it.copy(rows = r.data.jRows()) }
                is Resource.Error -> fail(r)
                Resource.Loading -> Unit
            }
        }
    }

    private fun fail(r: Resource.Error) = _uiState.update { it.copy(busy = "", message = r.message, sessionExpired = r.isUnauthorized) }

    private fun sizeBody(body: JsonObject) = body.apply {
        _uiState.value.size.toDoubleOrNull()?.let { addProperty("size_sqft", it) } ?: add("size_sqft", JsonNull.INSTANCE)
    }

    fun apply() {
        val s = _uiState.value
        val buildingId = s.building?.id?.toIntOrNull() ?: return
        val templateId = s.template?.id?.toIntOrNull()
        if (templateId == null) {
            _uiState.update { it.copy(message = "Select a template") }
            return
        }
        bulk("apply", "real-estate/fittings/apply", sizeBody(JsonObject().apply {
            addProperty("building_id", buildingId)
            addProperty("template_id", templateId)
        })) { d -> "Set on ${d.jStr("applied").ifBlank { "0" }} unit(s); ${d.jStr("skipped").ifBlank { "0" }} already had a list and were left as they were." }
    }

    fun askClear(show: Boolean) = _uiState.update { it.copy(confirmClear = show) }

    /** Flats with a buyer's change are kept by the server. */
    fun clear() {
        val buildingId = _uiState.value.building?.id?.toIntOrNull() ?: return
        bulk("clear", "real-estate/fittings/clear", sizeBody(JsonObject().apply { addProperty("building_id", buildingId) })) { d ->
            _uiState.update { it.copy(open = null, confirmClear = false) }
            "Cleared ${d.jStr("cleared").ifBlank { "0" }} unit(s); ${d.jStr("kept").ifBlank { "0" }} with a buyer's change were kept."
        }
    }

    private fun bulk(key: String, path: String, body: JsonObject, said: (JsonObject) -> String) {
        if (_uiState.value.busy.isNotEmpty()) return
        _uiState.update { it.copy(busy = key) }
        viewModelScope.launch {
            when (val r = api.post(path, body)) {
                is Resource.Success -> {
                    val text = said(r.data.jObj("data")?.jObj("data") ?: JsonObject())
                    _uiState.update { it.copy(busy = "", message = text, confirmClear = false) }
                    loadUnits()
                }
                is Resource.Error -> { fail(r); _uiState.update { it.copy(confirmClear = false) } }
                Resource.Loading -> Unit
            }
        }
    }

    fun openUnit(unitId: Int) {
        if (_uiState.value.open?.dirty == true) {
            _uiState.update { it.copy(confirmDiscard = true) }
            return
        }
        _uiState.update { it.copy(busy = "u$unitId") }
        viewModelScope.launch {
            when (val r = api.get("real-estate/fittings/unit", mapOf("unit_id" to unitId.toString()))) {
                is Resource.Success -> {
                    val d = r.data.jObj("data")?.jObj("data") ?: JsonObject()
                    val unit = d.jObj("unit") ?: JsonObject()
                    val fitting = d.jObj("fitting")
                    fun opt(o: JsonObject, k: String) = o.jNumOrNull(k)?.let(::numText).orEmpty()
                    val lines = d.jObjs("lines").map { l ->
                        UnitFitLine(
                            productId = l.jStr("product_id"), productName = l.jStr("product_name"), brands = l.jStr("brands"),
                            unit = l.jStr("unit_name"), qty = numText(l.jNum("qty")), rate = numText(l.jNum("rate")),
                            newProductId = l.jStr("new_product_id"), newProductName = l.jStr("new_product_name"),
                            newBrands = l.jStr("new_brands"), newUnit = l.jStr("new_unit_name"),
                            newQty = opt(l, "new_qty"), newRate = opt(l, "new_rate"),
                        )
                    }
                    val notes = fitting?.jStr("notes").orEmpty()
                    val chargeDate = fitting?.jStr("charge_date").orEmpty()
                    _uiState.update {
                        it.copy(
                            busy = "",
                            date = SimpleDate.fromApi(chargeDate.take(10)) ?: SimpleDate.today(),
                            open = OpenUnit(
                                unitId = unitId,
                                title = unit.jStr("unit_no") + unit.jStr("floor").takeIf { f -> f.isNotBlank() }?.let { f -> " ($f)" }.orEmpty(),
                                customer = d.jStr("customer"),
                                lines = lines, notes = notes,
                                vrNo = fitting?.jStr("vr_no").orEmpty(), chargeDate = chargeDate,
                                approved = fitting?.jBool("approved") == true,
                                snapshot = lines to notes,
                            ),
                        )
                    }
                }
                is Resource.Error -> fail(r)
                Resource.Loading -> Unit
            }
        }
    }

    fun close() {
        if (_uiState.value.open?.dirty == true) _uiState.update { it.copy(confirmDiscard = true) }
        else _uiState.update { it.copy(open = null) }
    }

    fun keepEditing() = _uiState.update { it.copy(confirmDiscard = false) }
    fun discard() = _uiState.update { it.copy(confirmDiscard = false, open = null) }

    private fun onOpen(transform: (OpenUnit) -> OpenUnit) = _uiState.update { s -> s.copy(open = s.open?.let(transform)) }
    fun onNotes(v: String) = onOpen { it.copy(notes = v) }
    fun setLine(index: Int, transform: (UnitFitLine) -> UnitFitLine) =
        onOpen { o -> o.copy(lines = o.lines.mapIndexed { i, l -> if (i == index) transform(l) else l }) }

    /** Picking what the buyer took fills its unit, brand and rate from the Product List. */
    fun pickNew(index: Int, option: SelectorOption?) {
        val p = option?.let { products.picked(it.id) }
        setLine(index) { l ->
            if (p == null) l.copy(newProductId = "", newProductName = "", newBrands = "", newUnit = "", newQty = "", newRate = "")
            else l.copy(newProductId = p.id, newProductName = p.name, newBrands = p.brand, newUnit = p.unit.ifBlank { l.unit }, newRate = numText(p.rate))
        }
    }

    fun save() {
        val o = _uiState.value.open ?: return
        if (_uiState.value.busy.isNotEmpty()) return
        val body = JsonObject().apply {
            addProperty("unit_id", o.unitId)
            addProperty("charge_date", _uiState.value.date.toApi())
            addProperty("notes", o.notes)
            add("lines", JsonArray().apply {
                o.lines.forEach { l ->
                    add(JsonObject().apply {
                        addProperty("product_id", l.productId.toInt())
                        addProperty("brands", l.brands)
                        addProperty("unit_name", l.unit)
                        addProperty("qty", l.qty)
                        addProperty("rate", l.rate)
                        l.newProductId.toIntOrNull()?.let { addProperty("new_product_id", it) } ?: add("new_product_id", JsonNull.INSTANCE)
                        putNullable("new_brands", l.newBrands)
                        putNullable("new_unit_name", l.newUnit)
                        putNullable("new_qty", l.newQty)
                        putNullable("new_rate", l.newRate)
                    })
                }
            })
        }
        _uiState.update { it.copy(busy = "save") }
        viewModelScope.launch {
            when (val r = api.post("real-estate/fittings/unit/save", body)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(busy = "", message = r.data.jStr("message").ifBlank { "Saved." }, open = it.open?.let { o2 -> o2.copy(snapshot = o2.lines to o2.notes) }) }
                    openUnit(o.unitId)
                    loadUnits()
                }
                is Resource.Error -> fail(r)
                Resource.Loading -> Unit
            }
        }
    }

    fun onMessageShown() = _uiState.update { it.copy(message = null) }
    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer { UnitFittingsViewModel(ServiceLocator.provideWebApi(context.applicationContext)) }
        }
    }
}

@Composable
fun UnitFittingsScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    viewModel: UnitFittingsViewModel = viewModel(factory = UnitFittingsViewModel.provideFactory(LocalContext.current)),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LogoutOnExpiry(state.sessionExpired, viewModel::onSessionExpiredHandled, onLogout)
    SnackOnMessage(state.message, snackbar, viewModel::onMessageShown)
    val colors = MaterialTheme.appColors

    AuthenticatedShell(title = "Unit Fittings", currentRoute = Routes.REAL_ESTATE, navController = navController, onLogout = onLogout) {
        Box(Modifier.fillMaxSize()) {
            val open = state.open
            if (open != null) {
                UnitFittingEditor(open, state, viewModel)
            } else {
                val columns = listOf<ReportColumn<JsonObject>>(
                    ReportColumn("SL", ReportColWidth.Fixed(36.dp), TextAlign.Center) { _, i -> cellText("${i + 1}") },
                    ReportColumn("Unit", ReportColWidth.Fixed(100.dp)) { r, _ ->
                        cellText(r.jStr("unit_no") + r.jStr("floor").takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty(), bold = true, maxLines = 2)
                    },
                    ReportColumn("Size", ReportColWidth.Fixed(60.dp), TextAlign.End) { r, _ ->
                        cellText(r.jNum("size_sqft").takeIf { it > 0 }?.let(::numText) ?: "-")
                    },
                    ReportColumn("Buyer", ReportColWidth.Fixed(130.dp)) { r, _ ->
                        cellText(r.jStr("customer").ifBlank { "Not sold" }, color = if (r.jStr("customer").isBlank()) colors.textMuted else androidx.compose.ui.graphics.Color.Unspecified, maxLines = 2)
                    },
                    ReportColumn("Template", ReportColWidth.Fixed(110.dp)) { r, _ ->
                        if (r.jStr("fitting_id").isNotBlank()) cellText(r.jStr("template_name").ifBlank { "Own list" }, maxLines = 2)
                        else cellText("No list", color = colors.textMuted)
                    },
                    ReportColumn("Charge", ReportColWidth.Fixed(90.dp), TextAlign.End) { r, _ -> cellText(AmountFormat.formatOrDash(r.jNum("charge_total"))) },
                    ReportColumn("Voucher", ReportColWidth.Fixed(90.dp)) { r, _ -> cellText(r.jStr("vr_no").ifBlank { "-" }) },
                    ReportColumn("", ReportColWidth.Fixed(80.dp)) { r, _ ->
                        ReportTableCell.Slot {
                            val id = r.jInt("unit_id") ?: 0
                            Box(Modifier.padding(4.dp)) {
                                SecondaryButton("Open", onClick = { viewModel.openUnit(id) }, compact = true, isLoading = state.busy == "u$id")
                            }
                        }
                    },
                )
                ReportTable(
                    columns = columns,
                    data = state.rows,
                    rowKey = { r, _ -> r.jStr("unit_id") },
                    showTable = state.building != null,
                    noDataMessage = "No units in this building.",
                    above = {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppSelectDropdown("Building", state.buildings, state.building, viewModel::onBuilding, placeholder = "Select a building")
                            if (state.building == null) return@Column
                            AppSelectDropdown("Template", state.templates, state.template, viewModel::onTemplate, placeholder = "Select a template")
                            val sizes = listOf(SelectorOption("", "All sizes")) + state.sizes.map { SelectorOption(numText(it), "${numText(it)} sft") }
                            AppSelectDropdown("Size", sizes, sizes.firstOrNull { it.id == state.size }, viewModel::onSize)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PrimaryButton("Set on all units", onClick = viewModel::apply, isLoading = state.busy == "apply", modifier = Modifier.weight(1f))
                                SecondaryButton(
                                    "Clear all", onClick = { viewModel.askClear(true) }, enabled = state.withList > 0,
                                    isLoading = state.busy == "clear", modifier = Modifier.weight(1f),
                                )
                            }
                            Text("${state.rows.size} units, ${state.withList} with a list", style = MaterialTheme.typography.bodySmall, color = colors.textOnScreenMuted)
                        }
                    },
                )
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }

    if (state.confirmClear) {
        val count = state.size.toDoubleOrNull()?.let { s -> state.rows.count { it.jStr("fitting_id").isNotBlank() && it.jNum("size_sqft") == s } } ?: state.withList
        AppAlertDialog(
            title = "Clear all",
            message = "Take the fittings list off $count unit(s)? Units with a buyer's change or a charge voucher are kept.",
            confirmText = "Clear all",
            onConfirm = viewModel::clear,
            onDismiss = { viewModel.askClear(false) },
            dismissText = "Cancel",
            destructive = true,
            isLoading = state.busy == "clear",
        )
    }
    if (state.confirmDiscard) {
        AppAlertDialog(
            title = "Unsaved changes",
            message = "This unit has unsaved changes. Leave without saving?",
            confirmText = "Discard",
            onConfirm = viewModel::discard,
            onDismiss = viewModel::keepEditing,
            dismissText = "Keep editing",
        )
    }
}

@Composable
private fun UnitFittingEditor(open: OpenUnit, state: UnitFittingsUiState, viewModel: UnitFittingsViewModel) {
    val colors = MaterialTheme.appColors
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(open.title, style = MaterialTheme.typography.titleMedium, fontWeight = AppFontWeight.SemiBold)
                Text(open.customer.ifBlank { "Not sold" }, style = MaterialTheme.typography.bodySmall, color = colors.textOnScreenMuted)
            }
            IconButton(onClick = viewModel::close) { Icon(Icons.Filled.Close, contentDescription = "Close") }
        }
        if (open.vrNo.isNotBlank()) {
            Text("Voucher: ${open.vrNo} · ${reDmy(open.chargeDate)}", style = MaterialTheme.typography.labelSmall, color = colors.textOnScreenMuted)
        }
        if (open.lines.isEmpty()) ReportNote("This unit has no list yet. Set a template on it first.")
        open.lines.forEachIndexed { index, l ->
            Card(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth()
                        .then(if (l.changed) Modifier.background(colors.warningTint, AppShape) else Modifier)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(l.productName, fontWeight = AppFontWeight.SemiBold)
                    if (l.brands.isNotBlank()) Text(l.brands, style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                    Text(
                        "Qty ${l.qty} ${l.unit} · Default Rate ${AmountFormat.format(l.rate.toDoubleOrNull() ?: 0.0)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SearchableSelectDropdown(
                            selected = l.newProductId.takeIf { it.isNotBlank() }?.let { SelectorOption(it, l.newProductName) },
                            onSelected = { viewModel.pickNew(index, it) },
                            search = viewModel::searchProducts,
                            label = "Taken instead",
                            placeholder = "No change",
                            modifier = Modifier.weight(1f),
                        )
                        if (l.newProductId.isNotBlank()) {
                            IconButton(onClick = { viewModel.pickNew(index, null) }) {
                                Icon(Icons.Filled.Close, contentDescription = "No change", tint = colors.danger)
                            }
                        }
                    }
                    BrandsField(state.brands, l.newBrands) { v -> viewModel.setLine(index) { it.copy(newBrands = v) } }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppTextField(l.newQty, { v -> viewModel.setLine(index) { it.copy(newQty = v) } }, "New qty", Modifier.weight(1f), caption = l.qty, keyboardType = KeyboardType.Decimal)
                        AppTextField(l.newRate, { v -> viewModel.setLine(index) { it.copy(newRate = v) } }, "New Rate", Modifier.weight(1f), caption = l.rate, keyboardType = KeyboardType.Decimal)
                    }
                    Text(
                        "Charge ${AmountFormat.format(l.charge)}",
                        fontWeight = if (l.charge > 0) AppFontWeight.SemiBold else null,
                        color = if (l.charge > 0) colors.dangerText else colors.textMuted,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End,
                    )
                }
            }
        }
        if (open.lines.isNotEmpty()) {
            Text("Total change charge: ${AmountFormat.format(open.lines.sumOf { it.charge })}", fontWeight = AppFontWeight.SemiBold)
        }
        Text(
            "Only a changed line is charged: (new rate − default rate) × qty, plus the full new rate for any extra quantity. " +
                "A cheaper item or a smaller quantity is charged 0. The total is posted to the buyer's ledger against Fittings Upgrade Charge.",
            style = MaterialTheme.typography.labelSmall, color = colors.textOnScreenMuted,
        )
        if (open.vrNo.isBlank()) DateField("Date", state.date, viewModel::onDate, Modifier.fillMaxWidth())
        AppTextField(open.notes, viewModel::onNotes, "Notes", Modifier.fillMaxWidth())
        PrimaryButton(
            "Save", onClick = viewModel::save, isLoading = state.busy == "save",
            enabled = open.lines.isNotEmpty() && !open.approved, modifier = Modifier.fillMaxWidth(),
        )
    }
}
