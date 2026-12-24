package com.example.cashbookbd.ui.customer

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.reports.model.SelectorOption

/** The Bangla box's caption per local column (web BilingualInput's "<label> (Bangla)"). */
private val CUSTOMER_LOCAL_CAPTIONS = mapOf(
    "name_local" to "Name (Bangla)",
    "address_local" to "Address (Bangla)",
    "father_local" to "Relation's Name (Bangla)",
    "mother_name_local" to "Mother's Name (Bangla)",
    "occupation_local" to "Occupation (Bangla)",
    "contact_person_local" to "Contact Person (Bangla)",
    "permanent_address_local" to "Permanent Address (Bangla)",
)

/**
 * With "Enable Bangla" on (web AddCustomerSupplier.tsx:181-186), the Bangla
 * name and Bangla address are required alongside their English twins.
 */
fun customerLocalsComplete(enabled: Boolean, locals: Map<String, String>): Boolean =
    !enabled || (locals["name_local"].orEmpty().isNotBlank() && locals["address_local"].orEmpty().isNotBlank())

/**
 * One local-language box under its English field, the web's BilingualInput on
 * a phone: drawn only while the company runs a local language.
 */
@Composable
fun CustomerLocalBox(
    key: String,
    enabled: Boolean,
    locals: Map<String, String>,
    onChange: (String, String) -> Unit,
) {
    if (!enabled) return
    val caption = CUSTOMER_LOCAL_CAPTIONS[key] ?: return
    AppTextField(
        value = locals[key].orEmpty(),
        onValueChange = { onChange(key, it) },
        label = caption,
        caption = caption,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** "" = nobody; the picker's first choice, as the web's blank option. */
val NO_HANDLE_BY_EMPLOYEE = SelectorOption("", "Select Employee")

/**
 * Who looks after this customer (web AddCustomerSupplier.tsx:640-659): only
 * where the branch asks (need_customer_handle_by_employee) and only for a
 * Customer or a Supplier & Customer (type 1 or 3).
 */
@Composable
fun HandleByEmployeeField(
    employees: List<SelectorOption>,
    selectedId: String,
    onSelected: (SelectorOption) -> Unit,
) {
    val options = listOf(NO_HANDLE_BY_EMPLOYEE) + employees
    AppSelectDropdown(
        label = "Handle By Employee",
        options = options,
        selected = options.firstOrNull { it.id == selectedId } ?: NO_HANDLE_BY_EMPLOYEE,
        onSelected = onSelected,
        placeholder = "Select Employee",
        modifier = Modifier.fillMaxWidth(),
    )
}

/** web: showHandleByEmployee = the branch switch and type 1 or 3. */
fun handleByEmployeeShown(branchOn: Boolean, typeId: String?): Boolean =
    branchOn && typeId in setOf("1", "3")
