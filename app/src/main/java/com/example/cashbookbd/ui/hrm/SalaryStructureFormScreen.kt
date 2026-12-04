package com.example.cashbookbd.ui.hrm

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.HrmRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppLoader
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

/** Routes of the salary-structure builder (the list's +Add and pencil). */
object SalaryStructureForm {
    const val ADD_ROUTE = "hrm/salary-structure/add"
    const val EDIT_BASE = "hrm/salary-structure/edit"
    const val ID_ARG = "structureId"
    const val EDIT_ROUTE = "$EDIT_BASE/{$ID_ARG}"
    val ANY_OF = listOf("salary.structure.manage")
}

/** One pay head on the structure, as the web builder holds it. */
data class StructureLine(
    val componentId: Long,
    val code: String,
    val name: String,
    val componentType: String,
    val amount: String,
    /** Not shown on the web either — carried from the pay head / saved line. */
    val percent: String,
    val prorate: Boolean,
    val required: Boolean,
)

data class SalaryStructureUiState(
    val isEdit: Boolean = false,
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val name: String = "",
    val code: String = "",
    val description: String = "",
    val isDefault: String = "0",
    val status: String = "1",
    /** Bangla name/description: not editable here, round-tripped so an update never clears them. */
    val nameLocal: String = "",
    val descriptionLocal: String = "",
    val lines: List<StructureLine> = emptyList(),
    /** Active pay heads (`hrms/salary/components/ddl`), whole rows. */
    val components: List<JsonObject> = emptyList(),
    val isSaving: Boolean = false,
    val saveError: String? = null,
    val savedMessage: String? = null,
    val sessionExpired: Boolean = false,
) {
    /** Pay heads that are not already on the structure (web: availableComponents). */
    val available: List<JsonObject>
        get() {
            val chosen = lines.map { it.componentId }.toSet()
            return components.filter {
                it.str("status") != "0" && it.str("id").toLongOrNull() !in chosen
            }
        }
}

private fun JsonObject.str(key: String): String =
    get(key)?.takeUnless { it.isJsonNull }?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()

/** "1500.00" → "1500", "12.50" → "12.5"; blank stays blank. */
private fun plainNumber(raw: String): String =
    raw.toBigDecimalOrNull()?.stripTrailingZeros()?.toPlainString() ?: raw

class SalaryStructureViewModel(
    private val structureId: String?,
    private val repository: HrmRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SalaryStructureUiState(isEdit = structureId != null))
    val uiState: StateFlow<SalaryStructureUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            (repository.getDdlRows("hrms/salary/components/ddl") as? Resource.Success)?.let { result ->
                _uiState.update { it.copy(components = result.data) }
            }
            if (structureId == null) {
                _uiState.update { it.copy(isLoading = false) }
                return@launch
            }
            when (
                val row = repository.fetchCrudRow(
                    editPath = "hrms/salary/structures/edit",
                    listPath = "hrms/salary/structures",
                    id = structureId,
                )
            ) {
                is Resource.Success -> _uiState.update { state ->
                    val data = row.data
                    state.copy(
                        isLoading = false,
                        name = data.str("name"),
                        code = data.str("code"),
                        description = data.str("description"),
                        nameLocal = data.str("name_local"),
                        descriptionLocal = data.str("description_local"),
                        isDefault = data.str("is_default").ifBlank { "0" },
                        status = data.str("status").ifBlank { "1" },
                        lines = data.getAsJsonArray("components")?.mapNotNull { element ->
                            val line = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                            val prorate = line.str("prorate").ifBlank { line.str("master_prorate") }
                            StructureLine(
                                componentId = line.str("component_id").toLongOrNull() ?: return@mapNotNull null,
                                code = line.str("code"),
                                name = line.str("name"),
                                componentType = line.str("component_type"),
                                amount = plainNumber(line.str("amount")),
                                percent = plainNumber(line.str("percent")),
                                prorate = prorate == "1",
                                required = line.str("is_required") == "1",
                            )
                        }.orEmpty(),
                    )
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isLoading = false, loadError = row.message, sessionExpired = row.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun update(transform: (SalaryStructureUiState) -> SalaryStructureUiState) =
        _uiState.update { transform(it).copy(saveError = null) }

    fun addLine(component: JsonObject) = update { state ->
        val id = component.str("id").toLongOrNull() ?: return@update state
        state.copy(
            lines = state.lines + StructureLine(
                componentId = id,
                code = component.str("code"),
                name = component.str("name"),
                componentType = component.str("component_type"),
                amount = plainNumber(component.str("default_amount")),
                percent = plainNumber(component.str("default_percent")),
                prorate = component.str("prorate") == "1",
                required = false,
            ),
        )
    }

    fun updateLine(index: Int, transform: (StructureLine) -> StructureLine) = update { state ->
        state.copy(lines = state.lines.mapIndexed { i, line -> if (i == index) transform(line) else line })
    }

    fun removeLine(index: Int) = update { state ->
        state.copy(lines = state.lines.filterIndexed { i, _ -> i != index })
    }

    fun moveLine(index: Int, direction: Int) = update { state ->
        val target = index + direction
        if (target !in state.lines.indices) return@update state
        val next = state.lines.toMutableList()
        next.add(target, next.removeAt(index))
        state.copy(lines = next)
    }

    /** The web form's validate(), message for message. */
    private fun validationError(state: SalaryStructureUiState): String? = when {
        state.name.isBlank() -> "Please enter the structure name."
        !state.isEdit && state.code.isBlank() -> "Please enter a code."
        !state.isEdit && !Regex("^[a-z0-9_]+$").matches(state.code.trim()) ->
            "The code may hold lowercase letters, digits and underscores only."
        state.lines.isEmpty() -> "Add at least one pay head to the structure."
        else -> null
    }

    fun save() {
        val state = _uiState.value
        if (state.isSaving) return
        validationError(state)?.let { message ->
            _uiState.update { it.copy(saveError = message) }
            return
        }
        _uiState.update { it.copy(isSaving = true, saveError = null) }
        val body = JsonObject().apply {
            addProperty("name", state.name)
            addProperty("name_local", state.nameLocal)
            addProperty("code", state.code.trim().lowercase(Locale.US))
            addProperty("description", state.description)
            addProperty("description_local", state.descriptionLocal)
            addProperty("is_default", if (state.isDefault == "1") 1 else 0)
            addProperty("status", if (state.status == "1") 1 else 0)
            add(
                "components",
                JsonArray().apply {
                    state.lines.forEachIndexed { index, line ->
                        add(
                            JsonObject().apply {
                                addProperty("component_id", line.componentId)
                                // Blank → null, like the web's `=== '' ? null`.
                                line.amount.takeIf { it.isNotBlank() }?.let { addProperty("amount", it) }
                                    ?: add("amount", com.google.gson.JsonNull.INSTANCE)
                                line.percent.takeIf { it.isNotBlank() }?.let { addProperty("percent", it) }
                                    ?: add("percent", com.google.gson.JsonNull.INSTANCE)
                                addProperty("prorate", if (line.prorate) 1 else 0)
                                addProperty("sort_order", (index + 1) * 10)
                                addProperty("is_required", if (line.required) 1 else 0)
                            },
                        )
                    }
                },
            )
        }
        viewModelScope.launch {
            val path = structureId?.let { "hrms/salary/structures/update/$it" } ?: "hrms/salary/structures/store"
            when (val result = repository.submitCrud(path, body, "Salary structure saved successfully")) {
                is Resource.Success -> _uiState.update { it.copy(isSaving = false, savedMessage = result.data) }
                is Resource.Error -> _uiState.update {
                    it.copy(isSaving = false, saveError = result.message, sessionExpired = result.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context, structureId: String?) = viewModelFactory {
            initializer {
                SalaryStructureViewModel(
                    structureId = structureId,
                    repository = ServiceLocator.provideHrmRepository(context.applicationContext),
                )
            }
        }
    }
}

private val YES_NO = listOf(SelectorOption("1", "Yes"), SelectorOption("0", "No"))
private val ACTIVE = listOf(SelectorOption("1", "Active"), SelectorOption("0", "Inactive"))

/**
 * The web's SalaryStructureForm: header fields, then the pay-head builder —
 * pick from the active pay heads, set each line's amount, prorate and
 * required flags, order them. The update replaces every line server-side.
 */
@Composable
fun SalaryStructureFormScreen(
    structureId: String?,
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val viewModel: SalaryStructureViewModel = viewModel(
        factory = SalaryStructureViewModel.provideFactory(context, structureId),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.sessionExpired) {
        LaunchedEffect(Unit) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }
    LaunchedEffect(state.savedMessage) {
        val message = state.savedMessage ?: return@LaunchedEffect
        navController.previousBackStackEntry?.savedStateHandle?.set(Routes.CREATED_MESSAGE, message)
        navController.popBackStack()
    }

    AuthenticatedShell(
        title = if (state.isEdit) "Edit Salary Structure" else "Add Salary Structure",
        currentRoute = Routes.HRM,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        when {
            state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AppLoader(color = MaterialTheme.colorScheme.onBackground)
            }
            state.loadError != null -> Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(state.loadError.orEmpty(), color = MaterialTheme.colorScheme.onBackground)
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppTextField(
                            value = state.name,
                            onValueChange = { v -> viewModel.update { it.copy(name = v) } },
                            label = "Structure Name *",
                        )
                        AppTextField(
                            value = state.code,
                            onValueChange = { v -> viewModel.update { it.copy(code = v) } },
                            label = "Code *",
                            // "The code never changes once saved."
                            enabled = !state.isEdit,
                        )
                        AppTextField(
                            value = state.description,
                            onValueChange = { v -> viewModel.update { it.copy(description = v) } },
                            label = "Description",
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppSelectDropdown(
                                label = "Default",
                                options = YES_NO,
                                selected = YES_NO.firstOrNull { it.id == state.isDefault },
                                onSelected = { o -> viewModel.update { it.copy(isDefault = o.id) } },
                                modifier = Modifier.weight(1f),
                            )
                            AppSelectDropdown(
                                label = "Status",
                                options = ACTIVE,
                                selected = ACTIVE.firstOrNull { it.id == state.status },
                                onSelected = { o -> viewModel.update { it.copy(status = o.id) } },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                item { SectionTitle("On this structure") }
                if (state.lines.isEmpty()) {
                    item { MutedText("Pick pay heads from below. A structure needs at least one.") }
                }
                itemsIndexed(state.lines, key = { _, line -> "line-${line.componentId}" }) { index, line ->
                    StructureLineCard(
                        line = line,
                        isFirst = index == 0,
                        isLast = index == state.lines.lastIndex,
                        onAmount = { v -> viewModel.updateLine(index) { it.copy(amount = v.filter { c -> c.isDigit() || c == '.' }) } },
                        onProrate = { v -> viewModel.updateLine(index) { it.copy(prorate = v) } },
                        onRequired = { v -> viewModel.updateLine(index) { it.copy(required = v) } },
                        onMove = { d -> viewModel.moveLine(index, d) },
                        onRemove = { viewModel.removeLine(index) },
                    )
                }
                item {
                    MutedText(
                        "Amount is what a new employee on this structure starts with. " +
                            "Changing a structure does not change anybody's existing salary.",
                    )
                }

                item { SectionTitle("Available pay heads") }
                val available = state.available
                if (available.isEmpty()) {
                    item { MutedText("Every active pay head is already on this structure.") }
                }
                items(available, key = { "avail-${it.str("id")}" }) { component ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                                Text(component.str("name"), fontWeight = FontWeight.Medium)
                                MutedText("${component.str("code")} · ${component.str("component_type")}")
                            }
                            IconButton(onClick = { viewModel.addLine(component) }) {
                                Icon(Icons.Filled.Add, contentDescription = "Add ${component.str("name")}")
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(4.dp))
                    PrimaryButton(
                        text = if (state.isEdit) "Update" else "Save",
                        onClick = viewModel::save,
                        isLoading = state.isSaving,
                        enabled = !state.isSaving,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    state.saveError?.let {
                        Spacer(Modifier.height(10.dp))
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) =
    Text(text, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)

@Composable
private fun MutedText(text: String) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun StructureLineCard(
    line: StructureLine,
    isFirst: Boolean,
    isLast: Boolean,
    onAmount: (String) -> Unit,
    onProrate: (Boolean) -> Unit,
    onRequired: (Boolean) -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(line.name, fontWeight = FontWeight.Medium)
                    val tags = buildList {
                        add(line.code)
                        if (line.componentType == "deduction") add("deduction")
                        if (line.code == "overtime") add("OT rate per hour")
                    }
                    MutedText(tags.joinToString(" · "))
                }
                IconButton(onClick = { onMove(-1) }, enabled = !isFirst) {
                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Move up")
                }
                IconButton(onClick = { onMove(1) }, enabled = !isLast) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Move down")
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Remove ${line.name}",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
            AppTextField(
                value = line.amount,
                onValueChange = onAmount,
                label = "Amount / %",
                keyboardType = KeyboardType.Decimal,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = line.prorate, onCheckedChange = onProrate)
                Text("Prorate")
                Spacer(Modifier.width(16.dp))
                Checkbox(checked = line.required, onCheckedChange = onRequired)
                Text("Required")
            }
        }
    }
}
