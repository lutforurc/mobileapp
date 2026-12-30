package com.example.cashbookbd.ui.customer

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import com.example.cashbookbd.data.remote.ReportApiService
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppDialog
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.brand
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.Response

/*
 * Customers → Area Information (web AreaInformation.tsx, 29f9581d): the
 * somity list with search, and an add/edit form (Division → District →
 * Upazila, Somity No, Field Officer, Name, Bangla name, Collection Day 1–28).
 * Endpoints: GET area/list, GET area/address-ddl, POST area/store,
 * area/update/{id}, area/delete/{id}. Gated on cs.view and somity_module.
 */

private class AreaAddress(
    val id: String,
    val name: String,
    val parentId: String?,
)

data class AreaForm(
    val id: String? = null,
    val division: SelectorOption? = null,
    val district: SelectorOption? = null,
    val thana: SelectorOption? = null,
    val officer: SelectorOption? = null,
    val somityCode: String = "",
    val name: String = "",
    val bangla: String = "",
    val collectionDay: String = "",
)

data class AreaInfoUiState(
    val loading: Boolean = true,
    val rows: List<JsonObject> = emptyList(),
    val search: String = "",
    /** Non-null while the add/edit form is open. */
    val form: AreaForm? = null,
    val saving: Boolean = false,
    val deleting: JsonObject? = null,
    val message: String? = null,
    val sessionExpired: Boolean = false,
)

class AreaInformationViewModel(private val api: ReportApiService) : ViewModel() {
    private val _state = MutableStateFlow(AreaInfoUiState())
    val state = _state.asStateFlow()

    private var divisions: List<AreaAddress> = emptyList()
    private var districts: List<AreaAddress> = emptyList()
    private var thanas: List<AreaAddress> = emptyList()
    var officers: List<SelectorOption> = emptyList()
        private set

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loading = true) }
        viewModelScope.launch {
            val result = call { api.get("area/list", emptyMap()) }
            val rows = result?.get("data")?.let(::rowsOf).orEmpty()
            _state.update { it.copy(loading = false, rows = rows) }
            if (divisions.isEmpty()) loadAddresses()
        }
    }

    private suspend fun loadAddresses() {
        val data = call { api.get("area/address-ddl", emptyMap()) }
            ?.get("data")?.takeIf { it.isJsonObject }?.asJsonObject ?: return
        val inner = data.get("data")?.takeIf { it.isJsonObject }?.asJsonObject ?: data
        fun list(key: String, parent: String?) = inner.get(key)?.takeIf { it.isJsonArray }?.asJsonArray
            ?.mapNotNull { e ->
                val o = e.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                val id = o.s("id") ?: return@mapNotNull null
                AreaAddress(id, o.s("name").orEmpty(), parent?.let { o.s(it) })
            }.orEmpty()
        divisions = list("divisions", null)
        districts = list("districts", "division_id")
        thanas = list("thanas", "district_id")
        officers = list("employees", null).map { SelectorOption(it.id, it.name) }
    }

    fun divisionOptions() = divisions.map { SelectorOption(it.id, it.name) }
    fun districtOptions(division: String?) =
        districts.filter { it.parentId == division }.map { SelectorOption(it.id, it.name) }
    fun thanaOptions(district: String?) =
        thanas.filter { it.parentId == district }.map { SelectorOption(it.id, it.name) }

    fun onSearch(text: String) = _state.update { it.copy(search = text) }

    fun openNew() = _state.update { it.copy(form = AreaForm()) }

    fun openEdit(row: JsonObject) {
        fun opt(id: String?, name: String?) = id?.let { SelectorOption(it, name ?: it) }
        _state.update {
            it.copy(
                form = AreaForm(
                    id = row.s("id"),
                    division = opt(row.s("division_id"), row.s("division_name")),
                    district = opt(row.s("district_id"), row.s("district_name")),
                    thana = opt(row.s("thana_id"), row.s("thana_name")),
                    officer = opt(row.s("officer_id"), row.s("officer_name")),
                    somityCode = row.s("somity_id").orEmpty(),
                    name = row.s("name").orEmpty(),
                    bangla = row.s("bangla").orEmpty(),
                    collectionDay = row.s("collection_date").orEmpty(),
                ),
            )
        }
    }

    fun closeForm() = _state.update { it.copy(form = null) }

    fun edit(change: (AreaForm) -> AreaForm) = _state.update { s -> s.copy(form = s.form?.let(change)) }

    fun save() {
        val f = _state.value.form ?: return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val body = mapOf(
                "name" to f.name.trim(),
                "bangla" to f.bangla.trim(),
                "somity_code" to f.somityCode.trim(),
                "officer_id" to f.officer?.id.orEmpty(),
                "collection_date" to f.collectionDay.trim(),
                "thana_id" to f.thana?.id.orEmpty(),
            )
            val path = if (f.id == null) "area/store" else "area/update/${f.id}"
            val json = call { api.post(path, body) }
            val ok = json?.get("success")?.takeIf { it.isJsonPrimitive }?.asBoolean == true
            _state.update {
                it.copy(saving = false, message = json?.msg() ?: it.message, form = if (ok) null else it.form)
            }
            if (ok) load()
        }
    }

    fun askDelete(row: JsonObject?) = _state.update { it.copy(deleting = row) }

    fun confirmDelete() {
        val id = _state.value.deleting?.s("id") ?: return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val json = call { api.post("area/delete/$id", emptyMap()) }
            _state.update { it.copy(saving = false, deleting = null, message = json?.msg() ?: it.message) }
            load()
        }
    }

    fun onMessageShown() = _state.update { it.copy(message = null) }
    fun onSessionHandled() = _state.update { it.copy(sessionExpired = false) }

    /** The response JSON, or null with a message set. */
    private suspend fun call(block: suspend () -> Response<JsonElement>): JsonObject? = try {
        val r = block()
        if (r.code() == 401) {
            _state.update { it.copy(sessionExpired = true) }
            null
        } else {
            val json = r.body()?.takeIf { it.isJsonObject }?.asJsonObject
                ?: r.errorBody()?.string()?.let { raw ->
                    runCatching { JsonParser.parseString(raw).asJsonObject }.getOrNull()
                }
            if (json == null || json.get("success")?.takeIf { it.isJsonPrimitive }?.asBoolean == false) {
                _state.update { it.copy(message = json?.msg() ?: "Server error (${r.code()}).") }
            }
            json
        }
    } catch (e: Exception) {
        _state.update { it.copy(message = "No internet connection or server error. Please try again.") }
        null
    }

    companion object {
        fun factory(context: Context) = viewModelFactory {
            initializer { AreaInformationViewModel(ServiceLocator.provideReportApiService(context.applicationContext)) }
        }
    }
}

private fun rowsOf(data: JsonElement): List<JsonObject>? {
    val arr = when {
        data.isJsonArray -> data.asJsonArray
        data.isJsonObject -> data.asJsonObject.get("data")?.takeIf { it.isJsonArray }?.asJsonArray
        else -> null
    } ?: return null
    return arr.mapNotNull { it.takeIf { e -> e.isJsonObject }?.asJsonObject }
}

private fun JsonObject.s(key: String): String? =
    get(key)?.takeUnless { it.isJsonNull }?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }

private fun JsonObject.msg(): String? =
    s("message") ?: getAsJsonObject("error")?.s("message")
        ?: getAsJsonObject("errors")?.entrySet()?.firstOrNull()?.value
            ?.takeIf { it.isJsonArray }?.asJsonArray?.firstOrNull()?.asString

@Composable
fun AreaInformationScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val vm: AreaInformationViewModel = viewModel(factory = AreaInformationViewModel.factory(LocalContext.current))
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            vm.onSessionHandled()
            onLogout()
        }
    }
    LaunchedEffect(state.message) {
        val m = state.message ?: return@LaunchedEffect
        snackbar.showSnackbar(m)
        vm.onMessageShown()
    }

    val form = state.form
    AuthenticatedShell(
        title = when {
            form == null -> "Area Information"
            form.id == null -> "New Area"
            else -> "Edit Area"
        },
        currentRoute = Routes.CUSTOMERS,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        Box(Modifier.fillMaxSize()) {
            when {
                form != null -> AreaFormPane(form, vm, state.saving)
                state.loading && state.rows.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) { LoadingState() }
                else -> AreaListPane(state, vm)
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }

    state.deleting?.let { row ->
        AppDialog(
            title = "Delete Area",
            confirmText = "Delete",
            onConfirm = vm::confirmDelete,
            onDismiss = { vm.askDelete(null) },
            destructive = true,
            isLoading = state.saving,
        ) {
            Text("Delete \"${row.s("name").orEmpty()}\"? An area with customers cannot be deleted.")
        }
    }
}

@Composable
private fun AreaListPane(state: AreaInfoUiState, vm: AreaInformationViewModel) {
    val query = state.search.trim().lowercase()
    val rows = if (query.isEmpty()) state.rows else state.rows.filter { r ->
        listOf("name", "bangla", "somity_id", "officer_name", "thana_name", "district_name")
            .any { r.s(it)?.lowercase()?.contains(query) == true }
    }
    val cycle = MaterialTheme.brand.customerCycle
    Column(Modifier.fillMaxSize().padding(horizontal = ScreenGutter, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTextField(
                value = state.search,
                onValueChange = vm::onSearch,
                label = "Search somity, officer or upazila",
                modifier = Modifier.weight(1f),
            )
            PrimaryButton(text = "New", onClick = vm::openNew, icon = Icons.Rounded.Add)
        }
        if (rows.isEmpty()) {
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                Text("No area found.", color = MaterialTheme.appColors.textOnScreenMuted)
            }
            return@Column
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(rows, key = { i, r -> r.s("id") ?: i }) { i, r ->
                Card(Modifier.fillMaxWidth().clickable { vm.openEdit(r) }) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${r.s("somity_id")?.let { "$it · " }.orEmpty()}${r.s("name").orEmpty()}",
                                fontWeight = FontWeight.Bold,
                                color = cycle[i % cycle.size],
                            )
                            r.s("bangla")?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            Text(
                                text = listOfNotNull(
                                    r.s("thana_name"), r.s("district_name"),
                                    r.s("officer_name")?.let { "Officer: $it" },
                                    r.s("collection_date")?.let { "Day $it" },
                                    r.s("members")?.let { "$it members" },
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.appColors.textOnScreenMuted,
                            )
                        }
                        IconButton(onClick = { vm.openEdit(r) }) { Icon(Icons.Rounded.Edit, "Edit") }
                        IconButton(onClick = { vm.askDelete(r) }) {
                            Icon(Icons.Rounded.Delete, "Delete", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AreaFormPane(form: AreaForm, vm: AreaInformationViewModel, saving: Boolean) {
    val canSave = !saving && form.thana != null && form.somityCode.isNotBlank() &&
        form.name.isNotBlank() && form.bangla.isNotBlank() &&
        form.collectionDay.toIntOrNull()?.let { it in 1..28 } == true
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = ScreenGutter, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.field),
    ) {
        AppSelectDropdown(
            label = "Division",
            options = vm.divisionOptions(),
            selected = form.division,
            onSelected = { o -> vm.edit { it.copy(division = o, district = null, thana = null) } },
            placeholder = "Select Division",
        )
        AppSelectDropdown(
            label = "District",
            options = vm.districtOptions(form.division?.id),
            selected = form.district,
            onSelected = { o -> vm.edit { it.copy(district = o, thana = null) } },
            placeholder = "Select District",
        )
        AppSelectDropdown(
            label = "Upazila",
            options = vm.thanaOptions(form.district?.id),
            selected = form.thana,
            onSelected = { o -> vm.edit { it.copy(thana = o) } },
            placeholder = "Select Upazila",
        )
        AppTextField(
            value = form.somityCode,
            onValueChange = { v -> vm.edit { it.copy(somityCode = v.take(50)) } },
            label = "Somity No",
            caption = "Somity No",
            modifier = Modifier.fillMaxWidth(),
        )
        AppSelectDropdown(
            label = "Field Officer",
            options = vm.officers,
            selected = form.officer,
            onSelected = { o -> vm.edit { it.copy(officer = o) } },
            placeholder = "Select Field Officer",
        )
        AppTextField(
            value = form.name,
            onValueChange = { v -> vm.edit { it.copy(name = v.take(191)) } },
            label = "Area Name",
            caption = "Area Name",
            modifier = Modifier.fillMaxWidth(),
        )
        AppTextField(
            value = form.bangla,
            onValueChange = { v -> vm.edit { it.copy(bangla = v.take(191)) } },
            label = "Bangla Name",
            caption = "Bangla Name",
            modifier = Modifier.fillMaxWidth(),
        )
        AppTextField(
            value = form.collectionDay,
            onValueChange = { v -> vm.edit { it.copy(collectionDay = v.filter(Char::isDigit).take(2)) } },
            label = "Collection Day (1-28)",
            caption = "Collection Day (1-28)",
            keyboardType = KeyboardType.Number,
            modifier = Modifier.fillMaxWidth(),
        )
        if (!canSave && !saving) {
            Text(
                "Upazila, Somity No, Area Name, Bangla Name and a Collection Day from 1 to 28 are required.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.appColors.textOnScreenMuted,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton(text = "Cancel", onClick = vm::closeForm, modifier = Modifier.weight(1f))
            PrimaryButton(
                text = if (form.id == null) "Save" else "Update",
                onClick = vm::save,
                enabled = canSave,
                isLoading = saving,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * Area-wise Balance → tap a somity: its members with a balance, Dr / Cr, as
 * of the report's As-of date (web AreaBalance's member popup; GET area/members/{id}).
 */
@Composable
fun AreaMembersScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    areaId: String,
    areaName: String,
    /** The report's As-of date (yyyy-MM-dd); blank = today. */
    asOf: String = "",
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val api = remember { ServiceLocator.provideReportApiService(context.applicationContext) }
    var rows by remember { androidx.compose.runtime.mutableStateOf<List<JsonObject>?>(null) }
    var error by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }

    LaunchedEffect(areaId) {
        try {
            val r = api.get("area/members/$areaId", if (asOf.isBlank()) emptyMap() else mapOf("as_of" to asOf))
            if (r.code() == 401) {
                onLogout()
                return@LaunchedEffect
            }
            val json = r.body()?.takeIf { it.isJsonObject }?.asJsonObject
            if (json?.get("success")?.takeIf { it.isJsonPrimitive }?.asBoolean == false) error = json.msg()
            rows = json?.get("data")?.let(::rowsOf).orEmpty()
        } catch (e: Exception) {
            error = "No internet connection or server error. Please try again."
            rows = emptyList()
        }
    }

    fun num(o: JsonObject, k: String) = o.s(k)?.replace(",", "")?.toDoubleOrNull() ?: 0.0
    fun money(v: Double) = String.format(java.util.Locale.US, "%,.2f", v)

    AuthenticatedShell(
        title = areaName.ifBlank { "Members" },
        currentRoute = Routes.REPORTS,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        val list = rows
        when {
            list == null -> Box(Modifier.fillMaxSize(), Alignment.Center) { LoadingState() }
            list.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
                Text(error ?: "No member with a balance.", color = MaterialTheme.appColors.textOnScreenMuted)
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = ScreenGutter, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Text(
                        "${list.size} members · balance as of ${asOf.ifBlank { "today" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.appColors.textOnScreenMuted,
                    )
                }
                itemsIndexed(list) { i, r ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${i + 1}. ${r.s("name").orEmpty()}", fontWeight = FontWeight.Bold)
                                r.s("mobile")?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textOnScreenMuted)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Dr ${money(num(r, "debit_bal"))}")
                                Text("Cr ${money(num(r, "credit_bal"))}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                item {
                    Text(
                        "Total  Dr ${money(list.sumOf { num(it, "debit_bal") })}  ·  Cr ${money(list.sumOf { num(it, "credit_bal") })}",
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
        }
    }
}
