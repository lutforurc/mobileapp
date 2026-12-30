package com.example.cashbookbd.ui.hrm.plus

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.DateFormat
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jLong
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.report.ReportSelectorSource
import com.example.cashbookbd.ui.components.AppAlertDialog
import com.example.cashbookbd.ui.components.AppDateField
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.ErrorState
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SearchableSelectDropdown
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.StatusChip
import com.example.cashbookbd.ui.components.StatusTone
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonArray
import com.google.gson.JsonObject

private val SEPARATION_TYPES = listOf("resignation", "termination", "discharge", "dismissal", "retirement", "death", "absence")

private val SEPARATION_LABEL = mapOf(
    "resignation" to "Resignation", "termination" to "Termination by employer", "discharge" to "Discharge (ill health)",
    "dismissal" to "Dismissal (misconduct)", "retirement" to "Retirement", "death" to "Death", "absence" to "Absent without leave",
)

/** A suggested line keeps its key as its label, so it reads in either language later. */
private val LINE_LABEL = mapOf(
    "salary" to "Salary for days worked this month",
    "notice_pay" to "Notice pay (notice not given by employer)",
    "notice_deduction" to "Short notice (deducted)",
    "earned_leave" to "Unused earned leave",
    "service_benefit" to "Service benefit",
    "loan" to "Loan outstanding",
)

/** The web's Separation list (Separations.tsx). */
@Composable
fun SeparationListScreen(navController: NavHostController, onLogout: () -> Unit) {
    val bangla = isBangla()
    val actions = rememberActions(onLogout)
    val (load, reload) = rememberLoad("list", onLogout = onLogout) { get("hrms/separations") }
    var deleting by remember { mutableStateOf<JsonObject?>(null) }
    val rows = load.body?.payloadList().orEmpty()

    AuthenticatedShell(
        title = "Separation",
        currentRoute = HrmPlusRoutes.SEPARATIONS,
        navController = navController,
        onLogout = onLogout,
        actions = { IconButton(onClick = { navController.navigate(HrmPlusRoutes.separation()) }) { Icon(Icons.Filled.Add, "New separation") } },
    ) {
        when {
            load.body != null -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(ScreenGutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { PrimaryButton("New separation", onClick = { navController.navigate(HrmPlusRoutes.separation()) }, icon = Icons.Filled.Add, modifier = Modifier.fillMaxWidth()) }
                if (rows.isEmpty()) item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No one has left yet.", fontWeight = AppFontWeight.Bold)
                        Muted("Open an employee's profile and press Leave job, or press New separation.")
                    }
                }
                items(rows) { r ->
                    val final = r.jStr("status") == "final"
                    Card(Modifier.fillMaxWidth().clickable { r.jLong("id")?.let { navController.navigate(HrmPlusRoutes.separation(id = it)) } }) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(r.local("name", bangla), Modifier.weight(1f), fontWeight = AppFontWeight.Bold)
                                StatusChip(if (final) "Final" else "Draft", tone = if (final) StatusTone.Success else StatusTone.Warning, compact = true)
                            }
                            Muted((SEPARATION_LABEL[r.jStr("type")] ?: r.jStr("type")) + " · " + DateFormat.branch(r.jStr("last_working_date")))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Line("Net payable", money(r.jNum("net_payable")), bold = true)
                            }
                            if (!final) TextButton(onClick = { deleting = r }) {
                                Icon(Icons.Filled.Delete, null)
                                Text("Delete draft", Modifier.padding(start = 4.dp))
                            }
                        }
                    }
                }
            }
            load.loading -> LoadingState()
            else -> ErrorState(load.error.orEmpty(), onRetry = reload)
        }
    }
    deleting?.let { r ->
        AppAlertDialog(
            title = "Delete draft",
            message = r.local("name", bangla),
            confirmText = "Delete draft",
            destructive = true,
            isLoading = actions.busy,
            onConfirm = { actions.run({ post("hrms/separations/delete/${r.jStr("id")}") }) { deleting = null; reload() } },
            onDismiss = { deleting = null },
        )
    }
}

private class SepLine(key: String?, label: String, kind: String, amount: String, val note: String) {
    var key by mutableStateOf(key)
    var label by mutableStateOf(label)
    var kind by mutableStateOf(kind)
    var amount by mutableStateOf(amount)
}

/** The web's Separation and final settlement (SeparationForm.tsx). */
@Composable
fun SeparationFormScreen(separationId: Long?, employeeId: Long?, navController: NavHostController, onLogout: () -> Unit) {
    val bangla = isBangla()
    val context = LocalContext.current
    val selector = remember { ServiceLocator.provideSelectorRepository(context) }
    val actions = rememberActions(onLogout)
    var id by remember { mutableStateOf(separationId) }
    var employee by remember { mutableStateOf<SelectorOption?>(employeeId?.let { SelectorOption(it.toString(), "#$it") }) }
    var type by remember { mutableStateOf("resignation") }
    var noticeDate by remember { mutableStateOf<SimpleDate?>(null) }
    var lastDay by remember { mutableStateOf(SimpleDate.today()) }
    var reason by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("draft") }
    var card by remember { mutableStateOf<JsonObject?>(null) }
    val lines = remember { mutableStateListOf<SepLine>() }
    var confirmFinal by remember { mutableStateOf(false) }
    val final = status == "final"

    // An existing settlement, or the employee's name when opened from a profile.
    val (existing, _) = rememberLoad(separationId, employeeId, onLogout = onLogout) {
        when {
            separationId != null -> get("hrms/separations/$separationId")
            employeeId != null -> get("hrms/employee/profile/$employeeId")
            else -> com.example.cashbookbd.core.Resource.Success(JsonObject())
        }
    }
    LaunchedEffect(existing.body) {
        val d = existing.data ?: return@LaunchedEffect
        if (separationId != null) {
            type = d.jStr("type").ifBlank { type }
            noticeDate = parseDate(d.jStr("notice_date"))
            lastDay = parseDate(d.jStr("last_working_date")) ?: lastDay
            reason = d.jStr("reason")
            status = d.jStr("status").ifBlank { "draft" }
            card = d.jObj("employee")
            employee = SelectorOption(d.jStr("employee_id"), d.jObj("employee")?.local("name", bangla).orEmpty())
            lines.clear()
            d.list("lines").forEach { lines += SepLine(it.jStr("key").ifBlank { null }, it.jStr("label"), it.jStr("kind"), String.format(java.util.Locale.US, "%.2f", it.jNum("amount")), it.jStr("note")) }
        } else {
            d.jObj("employee")?.let { e -> employee = SelectorOption(e.jStr("id"), e.local("name", bangla)) }
        }
    }

    val earning = lines.filter { it.kind == "earning" }.sumOf { it.amount.toDoubleOrNull() ?: 0.0 }
    val deduction = lines.filter { it.kind == "deduction" }.sumOf { it.amount.toDoubleOrNull() ?: 0.0 }

    val workOut = {
        employee?.let { emp ->
            actions.run({
                get("hrms/separations/preview", buildMap {
                    put("employee_id", emp.id); put("type", type); put("last_working_date", lastDay.toApi())
                    noticeDate?.let { put("notice_date", it.toApi()) }
                })
            }, quiet = true) { body ->
                val d = body.payload() ?: return@run
                card = d.jObj("employee")
                lines.clear()
                d.list("lines").forEach { lines += SepLine(it.jStr("key"), it.jStr("label"), it.jStr("kind"), String.format(java.util.Locale.US, "%.2f", it.jNum("amount")), it.jStr("note")) }
            }
        } ?: actions.toast("Choose an employee")
    }
    val save = { finalize: Boolean ->
        employee?.let { emp ->
            val body = JsonObject().apply {
                id?.let { addProperty("id", it) }
                addProperty("employee_id", emp.id.toLong())
                addProperty("type", type)
                noticeDate?.let { addProperty("notice_date", it.toApi()) }
                addProperty("last_working_date", lastDay.toApi())
                addProperty("reason", reason)
                addProperty("finalize", finalize)
                add("lines", JsonArray().apply {
                    lines.forEach { l ->
                        add(JsonObject().apply {
                            l.key?.let { addProperty("key", it) }
                            addProperty("label", l.label.ifBlank { l.key ?: "-" })
                            addProperty("kind", l.kind)
                            addProperty("amount", l.amount.toDoubleOrNull() ?: 0.0)
                            if (l.note.isNotBlank()) addProperty("note", l.note)
                        })
                    }
                })
            }
            actions.run({ post("hrms/separations/save", body) }) { res ->
                res.payload()?.let { d ->
                    id = d.jLong("id") ?: id
                    status = d.jStr("status").ifBlank { status }
                }
                confirmFinal = false
            }
        } ?: actions.toast("Choose an employee")
    }

    AuthenticatedShell(title = "Separation and final settlement", currentRoute = HrmPlusRoutes.SEPARATION_FORM, navController = navController, onLogout = onLogout) {
        if (existing.loading && existing.body == null) { LoadingState(); return@AuthenticatedShell }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenGutter), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (final) StatusChip("Final", tone = StatusTone.Success)
            Section("Employee") {
                if (separationId == null && !final) {
                    SearchableSelectDropdown(
                        selected = employee,
                        onSelected = { employee = it; card = null; lines.clear() },
                        search = { q -> selector.fetch(ReportSelectorSource.EMPLOYEE, query = q) },
                        label = "Employee",
                    )
                } else {
                    Text(employee?.label.orEmpty(), fontWeight = AppFontWeight.Bold)
                }
                val typeOptions = SEPARATION_TYPES.map { SelectorOption(it, SEPARATION_LABEL[it] ?: it) }
                AppSelectDropdown("Reason for leaving", typeOptions, typeOptions.firstOrNull { it.id == type }, { type = it.id }, enabled = !final)
                AppDateField("Notice date", noticeDate, { noticeDate = it }, enabled = !final)
                AppDateField("Last working day", lastDay, { lastDay = it }, enabled = !final)
                AppTextField(reason, { reason = it.take(2000) }, label = "", caption = "Details", enabled = !final, modifier = Modifier.fillMaxWidth())
                if (!final) SecondaryButton("Work it out", onClick = workOut, isLoading = actions.busy, modifier = Modifier.fillMaxWidth())
            }
            card?.let { c ->
                Section(c.local("name", bangla)) {
                    Line("Designation", c.local("designation", bangla))
                    Line("Department", c.local("department", bangla))
                    Line("Joined", DateFormat.branch(c.jStr("joining_date")))
                    Line("Basic", money(c.jNum("basic")))
                    Line("Gross", money(c.jNum("gross")))
                }
            }
            Section("Final settlement", trailing = {
                if (!final) TextButton(onClick = { lines += SepLine(null, "", "earning", "0", "") }) { Text("Add a line") }
            }) {
                if (lines.isEmpty()) Muted("Press Work it out to fill the settlement from the employee's record.")
                lines.toList().forEachIndexed { i, l ->
                    LineEditor(l, final, onRemove = { lines.removeAt(i) })
                }
                Line("Total payable", money(earning))
                Line("Total deduction", money(deduction))
                val net = earning - deduction
                Line(if (net >= 0) "Net payable" else "Employee owes", money(kotlin.math.abs(net)), if (net >= 0) MaterialTheme.appColors.success else MaterialTheme.appColors.dangerText, bold = true)
                Muted("Suggested under the Bangladesh Labour Act 2006 (sections 11, 19, 22, 23, 26, 27, 28). Check each line and change it if your policy or the facts differ. Nothing is posted to the accounts: pay with a Cash Payment voucher.")
            }
            if (!final) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton("Save draft", onClick = { save(false) }, enabled = !actions.busy, modifier = Modifier.weight(1f))
                    PrimaryButton("Make final", onClick = { confirmFinal = true }, enabled = !actions.busy && lines.isNotEmpty(), modifier = Modifier.weight(1f))
                }
            }
        }
    }
    if (confirmFinal) {
        AppAlertDialog(
            title = "Make this settlement final?",
            message = (employee?.label.orEmpty() + ": ") + "A final settlement cannot be changed.",
            confirmText = "Make final",
            destructive = true,
            isLoading = actions.busy,
            onConfirm = { save(true) },
            onDismiss = { confirmFinal = false },
        )
    }
}

@Composable
private fun LineEditor(l: SepLine, final: Boolean, onRemove: () -> Unit) {
    val colors = MaterialTheme.appColors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val shown = if (l.key != null && l.key == l.label) LINE_LABEL[l.key] ?: l.label else l.label
        if (l.key != null && l.key == l.label || final) {
            Text(shown, fontWeight = AppFontWeight.SemiBold)
        } else {
            AppTextField(l.label, { l.label = it; l.key = null }, label = "", caption = "Item", modifier = Modifier.fillMaxWidth())
        }
        if (l.note.isNotBlank()) Muted(l.note)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val kinds = listOf(SelectorOption("earning", "Payable"), SelectorOption("deduction", "Deduction"))
            AppSelectDropdown("Type", kinds, kinds.first { it.id == l.kind }, { l.kind = it.id }, modifier = Modifier.weight(1f), enabled = !final)
            AppTextField(
                l.amount, { v -> l.amount = v.filter { it.isDigit() || it == '.' } },
                label = "", caption = "Amount", enabled = !final, keyboardType = KeyboardType.Decimal,
                modifier = Modifier.width(130.dp),
            )
            if (!final) IconButton(onClick = onRemove) { Icon(Icons.Filled.Close, "Remove line", tint = colors.dangerText) }
        }
    }
}
