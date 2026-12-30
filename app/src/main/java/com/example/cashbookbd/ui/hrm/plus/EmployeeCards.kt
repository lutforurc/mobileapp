package com.example.cashbookbd.ui.hrm.plus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.core.DateFormat
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.ui.components.AppAlertDialog
import com.example.cashbookbd.ui.components.AppDateField
import com.example.cashbookbd.ui.components.AppDialogFrame
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.StatusChip
import com.example.cashbookbd.ui.components.StatusTone
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.PillShape
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonObject

/* ---------------- Career history (CareerSection.tsx) ---------------- */

private val CAREER_TYPES = listOf("promotion", "increment", "transfer", "redesignation", "probation", "confirmation")

private val TYPE_LABEL = mapOf(
    "promotion" to "Promotion", "increment" to "Increment", "transfer" to "Transfer",
    "redesignation" to "Change of designation", "probation" to "Probation", "confirmation" to "Confirmed (permanent)",
)

/** Which fields each kind offers, as on the web. */
private val FIELDS_FOR = mapOf(
    "promotion" to listOf("designation", "grade_id", "basic_salary"),
    "increment" to listOf("basic_salary", "grade_id"),
    "transfer" to listOf("branch_id", "department_id"),
    "redesignation" to listOf("designation", "department_id", "grade_id"),
)

private val FIELD_LABEL = mapOf(
    "designation" to "New designation", "department_id" to "New department", "grade_id" to "New grade",
    "branch_id" to "New branch", "basic_salary" to "New basic salary",
)

private val FIELD_NAME = mapOf(
    "designation" to "Designation", "department_id" to "Department", "grade_id" to "Grade",
    "branch_id" to "Branch", "basic_salary" to "Basic salary",
)

@Composable
internal fun CareerCard(employeeId: Long, employee: JsonObject, probation: JsonObject?, onLogout: () -> Unit, onChanged: () -> Unit) {
    val bangla = isBangla()
    val actions = rememberActions(onLogout)
    val (load, reload) = rememberLoad(employeeId, onLogout = onLogout) { get("hrms/employee/career/$employeeId") }
    var adding by remember { mutableStateOf<String?>(null) }
    var undoing by remember { mutableStateOf(false) }
    val events = load.data?.list("events").orEmpty()
    val after = { reload(); onChanged() }

    Section("Career history", trailing = {
        TextButton(onClick = { adding = "promotion" }) { Text("Add entry") }
    }) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (probation?.jBool("on_probation") == true) {
                SecondaryButton("Confirm (make permanent)", onClick = { adding = "confirmation" }, compact = true)
            } else if (probation?.jStr("confirmed_on").isNullOrBlank()) {
                SecondaryButton("Set probation", onClick = { adding = "probation" }, compact = true)
            }
        }
        if (events.isEmpty()) Muted("No entries yet. Promotions, increments, transfers and probation appear here.")
        events.reversed().forEach { ev -> EventRow(ev, bangla) }
        if (events.isNotEmpty()) LinkButton("Undo last entry", onClick = { undoing = true }, enabled = !actions.busy)
    }

    adding?.let { type ->
        CareerEntryDialog(
            initialType = type,
            joiningDate = employee.jStr("joining_date"),
            busy = actions.busy,
            onLogout = onLogout,
            onClose = { adding = null },
            onSave = { body ->
                actions.run({ post("hrms/employee/career/$employeeId", body) }) { adding = null; after() }
            },
        )
    }
    if (undoing) {
        AppAlertDialog(
            title = "Undo last entry",
            message = "Remove the latest entry and put back what it changed?",
            confirmText = "Undo last entry",
            destructive = true,
            isLoading = actions.busy,
            onConfirm = { actions.run({ post("hrms/employee/career/$employeeId/undo") }) { undoing = false; after() } },
            onDismiss = { undoing = false },
        )
    }
}

@Composable
private fun EventRow(ev: JsonObject, bangla: Boolean) {
    val colors = MaterialTheme.appColors
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(TYPE_LABEL[ev.jStr("type")] ?: ev.jStr("type"), Modifier.weight(1f), fontWeight = AppFontWeight.Bold)
            Muted(DateFormat.branch(ev.jStr("effective_date")))
        }
        val from = ev.jObj("from")
        val to = ev.jObj("to") ?: JsonObject()
        to.entrySet().forEach { (field, value) ->
            val describe = { o: JsonObject? ->
                when {
                    o == null -> "—"
                    field == "basic_salary" -> money(o.jNum("value"))
                    else -> o.local("name", bangla).ifBlank { "—" }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Muted((FIELD_NAME[field] ?: field) + ":")
                Text(describe(from?.jObj(field)), color = colors.textMuted, textDecoration = TextDecoration.LineThrough)
                Text("→ " + describe(value.takeIf { it.isJsonObject }?.asJsonObject), fontWeight = AppFontWeight.SemiBold)
            }
        }
        ev.jStr("note").takeIf { it.isNotBlank() }?.let { Muted(it) }
    }
}

@Composable
private fun CareerEntryDialog(
    initialType: String,
    joiningDate: String,
    busy: Boolean,
    onLogout: () -> Unit,
    onClose: () -> Unit,
    onSave: (JsonObject) -> Unit,
) {
    val bangla = isBangla()
    val (settings, _) = rememberLoad("settings", onLogout = onLogout) { get("hrms/employee/settings") }
    val s = settings.data
    val lists = remember(s) {
        mapOf(
            "designation" to options(s?.list("designation").orEmpty(), bangla),
            "department_id" to options(s?.list("departments").orEmpty(), bangla),
            "grade_id" to options(s?.list("grades").orEmpty(), bangla),
            "branch_id" to options(s?.list("branchs").orEmpty(), bangla),
        )
    }
    var type by remember { mutableStateOf(initialType) }
    var date by remember {
        mutableStateOf(
            if (initialType == "probation") parseDate(joiningDate)?.plusMonths(6) ?: SimpleDate.today() else SimpleDate.today(),
        )
    }
    val picks = remember { mutableStateOf(mapOf<String, String>()) }
    var note by remember { mutableStateOf("") }
    val fields = FIELDS_FOR[type].orEmpty()
    val typeOptions = CAREER_TYPES.map { SelectorOption(it, TYPE_LABEL[it] ?: it) }

    AppDialogFrame(
        title = "New entry",
        onDismiss = onClose,
        dismissOnOutside = !busy,
        confirmButton = {
            PrimaryButton("Save", isLoading = busy, onClick = {
                val body = JsonObject().apply {
                    addProperty("type", type)
                    addProperty("effective_date", date.toApi())
                    if (note.isNotBlank()) addProperty("note", note)
                    fields.forEach { f -> picks.value[f]?.takeIf { it.isNotBlank() }?.let { addProperty(f, it) } }
                }
                onSave(body)
            })
        },
        dismissButton = { LinkButton("Close", onClick = onClose, enabled = !busy) },
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AppSelectDropdown("Kind", typeOptions, typeOptions.firstOrNull { it.id == type }, { type = it.id })
            AppDateField(if (type == "probation") "Probation ends" else "Effective date", date, { date = it })
            fields.forEach { f ->
                if (f == "basic_salary") {
                    AppTextField(
                        value = picks.value[f].orEmpty(),
                        onValueChange = { v -> picks.value = picks.value + (f to v.filter { it.isDigit() || it == '.' }) },
                        label = "", caption = FIELD_LABEL[f].orEmpty(),
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    val opts = listOf(SelectorOption("", "— no change —")) + lists[f].orEmpty()
                    AppSelectDropdown(FIELD_LABEL[f].orEmpty(), opts, opts.firstOrNull { it.id == picks.value[f].orEmpty() }, { picks.value = picks.value + (f to it.id) })
                }
            }
            AppTextField(value = note, onValueChange = { note = it.take(300) }, label = "", caption = "Note (order no., reason)", modifier = Modifier.fillMaxWidth())
            if (type == "probation") {
                Muted("The Act's usual probation is six months for clerical work and three for other workers, extendable by three months for skilled work (s.4).")
            }
        }
    }
}

internal fun parseDate(value: String): SimpleDate? =
    Regex("""(\d{4})-(\d{2})-(\d{2})""").find(value)?.destructured?.let { (y, m, d) -> SimpleDate(y.toInt(), m.toInt(), d.toInt()) }

private fun SimpleDate.plusMonths(n: Int): SimpleDate {
    val c = java.util.Calendar.getInstance().apply { clear(); set(year, month - 1, day); add(java.util.Calendar.MONTH, n) }
    return SimpleDate(c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH) + 1, c.get(java.util.Calendar.DAY_OF_MONTH))
}

/* ---------------- How pay is taken (PayAccountCard.tsx) ---------------- */

private val METHOD_LABEL = mapOf("cash" to "Cash", "bank" to "Bank account", "mobile" to "Mobile banking")

@Composable
internal fun PayAccountCard(employeeId: Long, onLogout: () -> Unit) {
    val actions = rememberActions(onLogout)
    val (load, reload) = rememberLoad(employeeId, onLogout = onLogout) { get("hrms/employee/pay-account/$employeeId") }
    var editing by remember { mutableStateOf(false) }
    val a = load.data
    Section("How pay is taken", trailing = { if (a != null) TextButton(onClick = { editing = true }) { Text("Change") } }) {
        if (a == null) Muted(load.error ?: "…") else {
            val method = a.jStr("method").ifBlank { "cash" }
            Line("Paid by", METHOD_LABEL[method] ?: method)
            if (method != "cash") {
                Line(if (method == "bank") "Bank" else "Wallet", a.jStr("provider"))
                Line(if (method == "bank") "Account number" else "Wallet number", a.jStr("account_no"))
                if (a.jStr("account_name").isNotBlank()) Line("Account name (if not the employee's)", a.jStr("account_name"))
                if (method == "bank") {
                    Line("Bank branch", a.jStr("bank_branch"))
                    Line("Routing number", a.jStr("routing_no"))
                }
            }
        }
    }
    if (editing && a != null) {
        val form = remember { mutableStateOf(listOf("method", "provider", "account_no", "account_name", "bank_branch", "routing_no").associateWith { a.jStr(it) }.toMutableMap().also { if (it["method"].isNullOrBlank()) it["method"] = "cash" }.toMap()) }
        val set = { k: String, v: String -> form.value = form.value + (k to v) }
        val method = form.value["method"].orEmpty()
        val methods = METHOD_LABEL.map { (id, label) -> SelectorOption(id, label) }
        AppDialogFrame(
            title = "How pay is taken",
            onDismiss = { editing = false },
            confirmButton = {
                PrimaryButton("Save", isLoading = actions.busy, onClick = {
                    actions.run({ postMap("hrms/employee/pay-account/$employeeId", form.value.filterValues { it.isNotBlank() }) }) { editing = false; reload() }
                })
            },
            dismissButton = { LinkButton("Cancel", onClick = { editing = false }, enabled = !actions.busy) },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppSelectDropdown("Paid by", methods, methods.firstOrNull { it.id == method }, { set("method", it.id) })
                if (method != "cash") {
                    AppTextField(form.value["provider"].orEmpty(), { set("provider", it) }, label = "", caption = if (method == "bank") "Bank" else "Wallet", modifier = Modifier.fillMaxWidth())
                    AppTextField(form.value["account_no"].orEmpty(), { set("account_no", it) }, label = "", caption = if (method == "bank") "Account number" else "Wallet number", keyboardType = KeyboardType.Number, modifier = Modifier.fillMaxWidth())
                    AppTextField(form.value["account_name"].orEmpty(), { set("account_name", it) }, label = "", caption = "Account name (if not the employee's)", modifier = Modifier.fillMaxWidth())
                }
                if (method == "bank") {
                    AppTextField(form.value["bank_branch"].orEmpty(), { set("bank_branch", it) }, label = "", caption = "Bank branch", modifier = Modifier.fillMaxWidth())
                    AppTextField(form.value["routing_no"].orEmpty(), { set("routing_no", it) }, label = "", caption = "Routing number", keyboardType = KeyboardType.Number, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/* ---------------- App login (PortalAccessCard.tsx) ---------------- */

@Composable
internal fun PortalAccessCard(employeeId: Long, onLogout: () -> Unit) {
    val actions = rememberActions(onLogout)
    val (load, reload) = rememberLoad(employeeId, onLogout = onLogout) { get("hrms/employee/portal/$employeeId") }
    var temporary by remember { mutableStateOf("") }
    var confirmOff by remember { mutableStateOf(false) }
    val info = load.data ?: return
    val enabled = info.jBool("enabled")
    val ids = info.get("login_ids")?.takeIf { it.isJsonArray }?.asJsonArray?.map { it.asString }.orEmpty()
    val act = { action: String ->
        actions.run({ postMap("hrms/employee/portal/$employeeId", mapOf("action" to action)) }) { body ->
            temporary = body.payload()?.jStr("temporary_password").orEmpty()
            confirmOff = false
            reload()
        }
    }

    Section("App login", trailing = { StatusChip(if (enabled) "On" else "Off", tone = if (enabled) StatusTone.Success else StatusTone.Neutral, compact = true) }) {
        Line("Signs in with", ids.joinToString(" / ").ifBlank { "no card or mobile number yet" })
        Line("Company code", info.jStr("company_code"))
        if (temporary.isNotBlank()) {
            Column(
                Modifier.fillMaxWidth().background(MaterialTheme.appColors.warning.copy(alpha = 0.12f), PillShape).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Muted("Temporary password — give it to the employee now; it is not shown again. They change it on first login.")
                Text(temporary, style = MaterialTheme.typography.headlineSmall, fontWeight = AppFontWeight.Bold)
            }
        }
        if (!enabled) {
            PrimaryButton("Let into the app", onClick = { act("enable") }, icon = Icons.Filled.PhoneAndroid, isLoading = actions.busy, enabled = ids.isNotEmpty())
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("New password", onClick = { act("reset") }, icon = Icons.Filled.Key, compact = true, enabled = !actions.busy)
                SecondaryButton("Switch off", onClick = { confirmOff = true }, compact = true, enabled = !actions.busy)
            }
        }
        info.jStr("last_login_at").takeIf { it.isNotBlank() }?.let { Muted(DateFormat.auto(it) ?: it) }
    }
    if (confirmOff) {
        AppAlertDialog(
            title = "Switch off",
            message = "Switch off this employee's app login? They are signed out on every phone.",
            confirmText = "Switch off",
            destructive = true,
            isLoading = actions.busy,
            onConfirm = { act("disable") },
            onDismiss = { confirmOff = false },
        )
    }
}

/* ---------------- Maternity benefit (MaternityCard.tsx) ---------------- */

@Composable
internal fun MaternityCard(employeeId: Long, onLogout: () -> Unit) {
    val (load, _) = rememberLoad(employeeId, onLogout = onLogout) { get("hrms/leave/maternity/$employeeId") }
    val m = load.data ?: return
    Section("Maternity benefit") {
        val eligible = m.jBool("eligible")
        StatusChip(if (eligible) "Qualifies" else "Not yet", tone = if (eligible) StatusTone.Success else StatusTone.Warning, compact = true)
        Line("Service", "${m.jInt("service_months") ?: 0} / ${m.jInt("min_months") ?: 0}")
        Line("Leave", "${m.jInt("days") ?: 0}")
        Line("Daily wage", money(m.jNum("daily_wage")))
        Line("Estimated benefit", money(m.jNum("benefit")), bold = true)
        if (!m.jBool("has_type")) Muted("Add the Maternity Leave type in Leave Balance to apply for it.")
    }
}
