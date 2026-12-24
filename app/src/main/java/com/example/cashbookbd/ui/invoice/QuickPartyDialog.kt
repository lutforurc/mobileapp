package com.example.cashbookbd.ui.invoice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jAsObj
import com.example.cashbookbd.core.jRows
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.repository.TxnSelection
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.AppDialog
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.FormMessage
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.google.gson.JsonObject
import kotlinx.coroutines.launch

/**
 * The person icon beside an invoice's party box: opens [QuickPartyDialog] and,
 * once the party is saved, picks it on the form (web: the party box's
 * "+ Add New Customer" / "+ Add New Supplier" option).
 *
 * [supplier] names the dialog Supplier and starts it on that type.
 */
@Composable
fun QuickAddPartyButton(
    supplier: Boolean,
    onSaved: (TxnSelection) -> Unit,
    enabled: Boolean = true,
) {
    var open by remember { mutableStateOf(false) }
    val entity = if (supplier) "Supplier" else "Customer"
    IconButton(onClick = { open = true }, enabled = enabled) {
        Icon(
            Icons.Filled.PersonAdd,
            contentDescription = if (supplier) "Add New Supplier" else "Add New Customer",
            tint = MaterialTheme.colorScheme.primary,
        )
    }
    if (open) {
        QuickPartyDialog(
            entityLabel = entity,
            defaultTypeId = if (supplier) "2" else "1",
            onSaved = { party -> open = false; onSaved(party) },
            onDismiss = { open = false },
        )
    }
}

/** Client types the quick form offers (web DataConstant ClientType). */
private val CLIENT_TYPES = listOf(
    SelectorOption("1", "Customer"),
    SelectorOption("2", "Supplier"),
    SelectorOption("3", "Supplier & Customer"),
    SelectorOption("4", "Advance"),
)

/**
 * Web QuickCustomerModal (invoices/sales/QuickCustomerModal.tsx): a new
 * customer or supplier from the invoice itself — type, name, mobile, area and
 * address, plus who handles the customer where Customer Setup asks for it.
 * Saved through `contact/store`; the new party's account comes back as the
 * reply's `data.data`, and failing that is looked up by mobile or name, as on
 * the web, so it can be picked at once.
 */
@Composable
fun QuickPartyDialog(
    entityLabel: String,
    defaultTypeId: String,
    onSaved: (TxnSelection) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val api = remember { ServiceLocator.provideWebApi(context.applicationContext) }
    val customerRepository = remember { ServiceLocator.provideCustomerRepository(context.applicationContext) }
    val ledgerRepository = remember { ServiceLocator.provideLedgerRepository(context.applicationContext) }
    val session by remember { ServiceLocator.provideSessionManager(context.applicationContext) }
        .state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var typeId by remember { mutableStateOf(defaultTypeId) }
    var name by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var area by remember { mutableStateOf<SelectorOption?>(null) }
    var employee by remember { mutableStateOf<SelectorOption?>(null) }
    var areas by remember { mutableStateOf<List<SelectorOption>>(emptyList()) }
    var employees by remember { mutableStateOf<List<SelectorOption>>(emptyList()) }
    var needHandleBy by remember { mutableStateOf(InvoiceVariantCache.value?.needCustomerHandleByEmployee == true) }
    var saving by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    var errors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    LaunchedEffect(Unit) {
        (customerRepository.fetchAreas() as? Resource.Success)?.data?.let { list ->
            areas = list.map { SelectorOption(it.id, it.name, listOf(it.thana, it.district).filter(String::isNotBlank).joinToString(", ")) }
        }
        val branchId = session.settings?.branchId
        needHandleBy = InvoiceVariantCache.load(api, branchId)?.needCustomerHandleByEmployee == true
        if (needHandleBy) {
            // Web getEmployeesDDL: POST hrms/employee/ddl/list {branchId}.
            val body = JsonObject().apply { addProperty("branchId", branchId?.toString().orEmpty()) }
            (api.post("hrms/employee/ddl/list", body) as? Resource.Success)?.data?.let { root ->
                employees = root.jRows().mapNotNull { row ->
                    val id = row.jStr("id").ifBlank { row.jStr("value") }
                    if (id.isBlank()) null else SelectorOption(id, row.jStr("name").ifBlank { row.jStr("label") })
                }
            }
        }
    }

    // Customers only, as on the Customers screen: a supplier has nobody handling them.
    val showHandleBy = needHandleBy && typeId in setOf("1", "3")

    fun save() {
        if (saving) return
        val missing = buildMap {
            if (name.isBlank()) put("name", "Customer name is required")
            if (mobile.isBlank()) put("mobile", "Mobile number is required")
            if (address.isBlank()) put("address", "Address is required")
            if (typeId.isBlank()) put("type", "Customer type is required")
        }
        errors = missing
        if (missing.isNotEmpty()) {
            note = "Please fill the required customer information"
            return
        }
        saving = true
        note = null
        scope.launch {
            val body = JsonObject().apply {
                addProperty("name", name.trim())
                addProperty("mobile", mobile.trim())
                addProperty("manual_address", address.trim())
                addProperty("type_id", typeId)
                addProperty("area_id", area?.id.orEmpty())
                // Left out when nobody was picked: a blank is no employee.
                employee?.id?.takeIf { showHandleBy && it.isNotBlank() }?.let { addProperty("handle_by_employee_id", it) }
            }
            when (val r = api.post("contact/store", body)) {
                is Resource.Success -> {
                    val saved = name.trim()
                    // foundData($coal4, …): the new account id is data.data itself.
                    var id = r.data.get("data").jAsObj()?.get("data")
                        ?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()
                    if (id.isBlank()) {
                        val lookup = (ledgerRepository.searchLedgers(mobile.trim().ifBlank { saved }, acType = "3") as? Resource.Success)?.data
                        id = lookup?.firstOrNull {
                            it.name.trim().equals(saved, ignoreCase = true) || it.mobile?.trim() == mobile.trim()
                        }?.id?.toString().orEmpty()
                    }
                    saving = false
                    if (id.isBlank()) {
                        note = "Customer saved but could not be selected automatically"
                    } else {
                        onSaved(TxnSelection(id, saved))
                    }
                }
                is Resource.Error -> {
                    saving = false
                    note = r.message.ifBlank { "Failed to save customer" }
                }
                Resource.Loading -> Unit
            }
        }
    }

    AppDialog(
        title = "Add New $entityLabel",
        confirmText = if (saving) "Saving..." else "Save $entityLabel",
        onConfirm = { save() },
        onDismiss = onDismiss,
        isLoading = saving,
        // A half-typed party is not lost to a stray tap.
        dismissOnOutside = false,
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "Save $entityLabel and select it instantly for this invoice.",
                style = MaterialTheme.typography.bodySmall,
            )
            AppSelectDropdown(
                label = "Customer Type",
                options = CLIENT_TYPES,
                selected = CLIENT_TYPES.firstOrNull { it.id == typeId },
                onSelected = { typeId = it.id },
            )
            if (showHandleBy) {
                val options = listOf(SelectorOption("", "Select Employee")) + employees
                AppSelectDropdown(
                    label = "Handle By Employee",
                    options = options,
                    selected = options.firstOrNull { it.id == employee?.id.orEmpty() },
                    onSelected = { employee = it.takeIf { o -> o.id.isNotBlank() } },
                )
            }
            AppTextField(
                value = name,
                onValueChange = { name = it; errors = errors - "name" },
                label = "$entityLabel Name",
                isError = "name" in errors,
                imeAction = ImeAction.Next,
                modifier = Modifier.fillMaxWidth(),
            )
            AppTextField(
                value = mobile,
                onValueChange = { mobile = it; errors = errors - "mobile" },
                label = "Mobile Number",
                isError = "mobile" in errors,
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Next,
                modifier = Modifier.fillMaxWidth(),
            )
            AppSelectDropdown(
                label = "Select Area",
                options = areas,
                selected = area,
                onSelected = { area = it },
            )
            AppTextField(
                value = address,
                onValueChange = { address = it; errors = errors - "address" },
                label = "Address",
                isError = "address" in errors,
                multiline = true,
                modifier = Modifier.fillMaxWidth(),
            )
            // The first missing field, then what the server said.
            FormMessage(text = errors.values.firstOrNull() ?: note, isError = true)
        }
    }
}
