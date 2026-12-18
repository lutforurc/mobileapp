package com.example.cashbookbd.ui.admin

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jNumOrNull
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.ui.components.AppAlertDialog
import com.example.cashbookbd.ui.components.AppDialog
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.google.gson.JsonObject
import java.text.NumberFormat
import java.util.Locale

/** Billing, as the web's Billing page: who is paid up, who runs out, who has sent money. */

/** Hands text to any app (WhatsApp, mail, Drive...): the phone's way of "download". */
internal fun smShare(context: Context, subject: String, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, subject))
}

/** CSV Excel opens: every scalar field of the rows, one column each. A leading = + - @ is quoted as text. */
internal fun smCsv(rows: List<JsonObject>): String {
    val keys = rows.flatMap { r -> r.keySet().filter { r.get(it).isJsonPrimitive } }.distinct()
    fun cell(v: String): String {
        val t = if (v.isNotEmpty() && v[0] in "=+-@") "'$v" else v
        return "\"" + t.replace("\"", "\"\"") + "\""
    }
    return (listOf(keys.joinToString(",") { cell(it) }) + rows.map { r -> keys.joinToString(",") { cell(r.jStr(it)) } })
        .joinToString("\r\n")
}

private val money = NumberFormat.getNumberInstance(Locale("en", "IN"))
private fun amount(v: Double) = money.format(v)

private fun state(r: JsonObject) = when {
    r.jBool("due") -> "Lapsed"
    r.jBool("ending_soon") -> "Ending soon"
    r.jStr("plan").isNotBlank() -> "Running"
    else -> "No plan"
}

private fun left(r: JsonObject): String {
    val d = r.jInt("days_left") ?: return "-"
    return when { d < 0 -> "${-d} days over"; d == 0 -> "today"; else -> "$d days" }
}

private fun receipt(p: JsonObject): String = listOf(
    "CashBookBD — Money receipt",
    "Receipt no: ${p.jStr("client").uppercase()}-${p.jStr("id")}",
    "Date: ${smDay(p.jStr("paid_on"))}",
    "Received from: ${p.jStr("company")}",
    "Phone: ${p.jStr("phone")}",
    "Plan: ${p.jStr("plan")}",
    "Months: ${p.jStr("billing_months")}",
    "Method: ${p.jStr("payment_method")}",
    "Reference: ${p.jStr("transaction_id")}",
    "Amount: ${amount(p.jNum("amount"))} ${p.jStr("currency").ifBlank { "BDT" }}",
).joinToString("\n")

@Composable
fun BillingSection(activity: JsonObject?, onRefreshActivity: () -> Unit, onLogout: () -> Unit) {
    if (activity == null) { LoadingState(); return }
    SmPage("admin/support/tenant-payments", onLogout) { s, vm ->
        val ctx = LocalContext.current
        val companies = activity.jObjs("companies")
        val payments = s.data?.jObjs("payments").orEmpty()
        val soon = companies.filter { it.jBool("ending_soon") }
        val due = companies.filter { it.jBool("due") }
        val pending = companies.filter { (it.jInt("pending_count") ?: 0) > 0 }
        val running = companies.filter { it.jStr("plan").isNotBlank() && !it.jBool("due") }
        val months = payments.groupBy { it.jStr("paid_on").take(7) }
            .map { (m, list) ->
                JsonObject().apply {
                    addProperty("month", m.split('-').reversed().joinToString("/"))
                    addProperty("raw", m); addProperty("count", list.size); addProperty("total", list.sumOf { it.jNum("amount") })
                }
            }.sortedByDescending { it.jStr("raw") }
        val thisMonth = java.text.SimpleDateFormat("MM/yyyy", Locale.US).format(java.util.Date())

        val tabNames = listOf("All", "Ending soon", "Lapsed", "Payments", "History", "Monthly")
        var tab by rememberSaveable { mutableStateOf("All") }
        var search by rememberSaveable { mutableStateOf("") }
        var planFor by remember { mutableStateOf<JsonObject?>(null) }

        val (rows, note) = when (tab) {
            "Ending soon" -> soon to "Ends within ${activity.jStr("soon_days")} days."
            "Lapsed" -> due to "End date passed, or the subscription is not active."
            "Payments" -> pending to "Sent by the company, waiting for your approval."
            "History" -> payments to "Approved and hand-recorded payments."
            "Monthly" -> months to ""
            else -> companies to ""
        }
        val needle = search.trim().lowercase()
        val shown = if (needle.isEmpty()) rows else rows.filter { it.toString().lowercase().contains(needle) }

        val cards = listOf(
            Triple("Companies", companies.size.toString(), SmGradients.Cyan),
            Triple("Running", running.size.toString(), SmGradients.Emerald),
            Triple("Ending soon", soon.size.toString(), SmGradients.Amber),
            Triple("Lapsed", due.size.toString(), SmGradients.Rose),
            Triple("Waiting payments", pending.size.toString(), SmGradients.Violet),
            Triple("Received this month", amount(months.firstOrNull { it.jStr("month") == thisMonth }?.jNum("total") ?: 0.0), SmGradients.Blue),
        )
        val target = mapOf(
            "Companies" to "All", "Running" to "All", "Ending soon" to "Ending soon", "Lapsed" to "Lapsed",
            "Waiting payments" to "Payments", "Received this month" to "History",
        )

        val companyCols = listOf(
            SmCol("Company", 220.dp) { SmPerson(it.jStr("name"), it.jStr("phone")) },
            SmCol("Client", 110.dp) { SmBadge(it.jStr("client")) },
            SmCol("Plan", 130.dp) { Text(it.jStr("plan").ifBlank { "-" }, fontSize = 13.sp) },
            SmCol("State", 120.dp) { r ->
                val st = state(r)
                SmPill(st, when (st) { "Lapsed" -> SmBad; "Ending soon" -> SmWarn; "Running" -> SmGood; else -> SmInfo })
            },
            SmCol("Ends", 130.dp) { r -> Column { Text(smDay(r.jStr("end_date")), fontWeight = FontWeight.Medium, fontSize = 13.sp); SmMuted(left(r), 11) } },
            SmCol("Waiting payment", 150.dp) { r ->
                if ((r.jInt("pending_count") ?: 0) > 0) SmPill("${r.jStr("pending_amount")} (${r.jStr("pending_count")})", SmWarn) else SmMuted("-")
            },
            SmCol("Contact", 100.dp) { r -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { SmContactIcons(r.jStr("phone")) } },
            SmCol("Action", 90.dp) { r -> SmAction("Plan", SmInfo) { planFor = r } },
        )
        val historyCols = listOf(
            SmCol("Paid on", 100.dp) { Text(smDay(it.jStr("paid_on")), fontSize = 13.sp) },
            SmCol("Company", 220.dp) { SmPerson(it.jStr("company"), it.jStr("phone")) },
            SmCol("Client", 110.dp) { SmBadge(it.jStr("client")) },
            SmCol("Plan", 130.dp) { Text(it.jStr("plan").ifBlank { "-" }, fontSize = 13.sp) },
            SmCol("Amount", 110.dp) { Text(amount(it.jNum("amount")), fontWeight = FontWeight.Bold, fontSize = 13.sp) },
            SmCol("Method", 100.dp) { SmPill(it.jStr("payment_method").ifBlank { "-" }, SmInfo) },
            SmCol("Reference", 140.dp) { SmMuted(it.jStr("transaction_id").ifBlank { "-" }, 12) },
            SmCol("Receipt", 170.dp) { r ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmAction("Print", SmInfo) { smPrintHtml(ctx, "Receipt ${r.jStr("client").uppercase()}-${r.jStr("id")}", receiptHtml(r)) }
                    SmAction("Share", SmGood) { smShare(ctx, "Receipt ${r.jStr("client").uppercase()}-${r.jStr("id")}", receipt(r)) }
                }
            },
        )
        val monthCols = listOf(
            SmCol("Month", 110.dp) { Text(it.jStr("month"), fontWeight = FontWeight.Bold, fontSize = 13.sp) },
            SmCol("Payments", 100.dp) { Text(it.jStr("count"), fontSize = 13.sp) },
            SmCol("Total", 140.dp) { Text(amount(it.jNum("total")), fontWeight = FontWeight.Bold, fontSize = 13.sp) },
        )
        val cols = when (tab) { "History" -> historyCols; "Monthly" -> monthCols; else -> companyCols }

        LazyColumn(Modifier.fillMaxSize(), contentPadding = pagePadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { SmCardGrid(cards) { label -> target[label]?.let { tab = it } } }
            item { SmTabs(tabNames, tab) { tab = it } }
            item {
                AppTextField(value = search, onValueChange = { search = it }, label = "Search…", leadingIcon = Icons.Rounded.Search, modifier = Modifier.fillMaxWidth())
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    SmMuted("${shown.size} of ${rows.size}")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (shown.isNotEmpty()) SmAction("Share Excel", SmGood) { smShare(ctx, "Billing $tab", smCsv(shown)) }
                        SmAction("Refresh", SmInfo) { onRefreshActivity(); vm.load() }
                    }
                }
            }
            if (note.isNotBlank()) item { SmMuted(note) }
            if (shown.isEmpty()) item { SmMuted("Nothing to show.", 14) } else item { SmPaged(cols, shown, tab + search) }
            item { ReminderCard() }
        }

        planFor?.let { r ->
            PlanDialog(
                tenantId = r.jStr("tenant_id"), domain = r.jStr("domain"), companyId = r.jStr("company_id"),
                onClose = { planFor = null; onRefreshActivity(); vm.load() },
            )
        }
    }
}

// ———————————————————————————— Expiry SMS ————————————————————————————

@Composable
private fun ReminderCard() {
    val path = "admin/support/tenant-reminders"
    val ctx = LocalContext.current
    val vm: SmPageVm = viewModel(key = path, factory = SmPageVm.factory(ctx, path))
    val s by vm.state.collectAsStateWithLifecycle()
    val d = s.data ?: return
    var message by remember(d) { mutableStateOf(d.jStr("message")) }
    var confirmOn by remember { mutableStateOf(false) }
    val enabled = d.jBool("enabled")
    val due = d.jObjs("due")

    fun save(on: Boolean) {
        val body = JsonObject().apply { addProperty("enabled", on); addProperty("message", message) }
        vm.post(path, body, "Saved.")
    }

    SmCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SmHeading("Expiry SMS")
                SmPill(if (enabled) "ON" else "OFF", if (enabled) SmGood else SmBad)
            }
            SmAction(if (enabled) "Switch off" else "Switch on", if (enabled) SmBad else SmGood) {
                if (enabled) save(false) else confirmOn = true
            }
        }
        SmMuted("Sent daily at 10:00, 7 days before, 1 day before and on the end date. {company}, {date} and {days} are filled in. Each message costs SMS balance.", 11)
        AppTextField(value = message, onValueChange = { message = it.take(500) }, label = "Message", multiline = true, modifier = Modifier.fillMaxWidth())
        SmMuted("Due today: ${due.size}${if (due.isNotEmpty()) " (" + due.joinToString(", ") { it.jStr("name") } + ")" else ""}", 13)
        PrimaryButton(text = "Save message", onClick = { save(enabled) }, enabled = !s.busy, isLoading = s.busy, modifier = Modifier.fillMaxWidth())
    }
    if (confirmOn) {
        AppAlertDialog(
            title = "Switch on expiry SMS?",
            message = "Companies will be texted 7 days before, 1 day before and on the end date.",
            confirmText = "Switch on",
            onConfirm = { confirmOn = false; save(true) },
            onDismiss = { confirmOn = false },
        )
    }
}

// ———————————————————————————— Plan ————————————————————————————

private val ACCESS = mapOf(
    "active" to "full", "trialing" to "full", "pending_payment" to "billing_only",
    "expired" to "blocked", "suspended" to "blocked", "cancelled" to "blocked",
)

/** One client's plans and waiting payments, changed from the admin host. */
@Composable
internal fun PlanDialog(tenantId: String, domain: String, companyId: String, onClose: () -> Unit) {
    val path = "admin/support/tenants/$tenantId/plans"
    val ctx = LocalContext.current
    val vm: SmPageVm = viewModel(key = path, factory = SmPageVm.factory(ctx, path))
    val s by vm.state.collectAsStateWithLifecycle()
    val d = s.data
    var company by remember { mutableStateOf(companyId) }
    var planId by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("active") }
    var start by remember { mutableStateOf("") }
    var end by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var paid by remember { mutableStateOf("") }
    var method by remember { mutableStateOf("cash") }
    var reference by remember { mutableStateOf("") }
    var decide by remember { mutableStateOf<Pair<JsonObject, String>?>(null) }

    val companies = d?.jObjs("companies").orEmpty()
    val plans = d?.jObjs("plans").orEmpty()
    val subs = d?.jObjs("subscriptions").orEmpty()
    val current = subs.firstOrNull { it.jStr("company_id") == company }

    // The form starts from what the company has now.
    LaunchedEffect(company, d) {
        planId = current?.jStr("plan_id").orEmpty()
        status = current?.jStr("status")?.takeIf { it.isNotBlank() } ?: "active"
        start = current?.jStr("start_date").orEmpty().take(10)
        end = current?.jStr("end_date").orEmpty().take(10)
        notes = current?.jStr("notes").orEmpty()
    }
    LaunchedEffect(d) { if (d != null && companies.none { it.jStr("id") == company }) company = companies.firstOrNull()?.jStr("id").orEmpty() }

    fun opt(r: JsonObject, label: String = "name") = SelectorOption(r.jStr("id"), r.jStr(label))

    AppDialog(
        title = "Plan — $domain",
        confirmText = "Save plan",
        dismissText = "Close",
        confirmEnabled = d != null && planId.isNotBlank() && end.isNotBlank() && !s.busy,
        isLoading = s.busy,
        onConfirm = {
            val body = JsonObject().apply {
                addProperty("company_id", company.toIntOrNull() ?: 0)
                addProperty("plan_id", planId.toIntOrNull() ?: 0)
                addProperty("status", status)
                addProperty("access_status", ACCESS[status] ?: "blocked")
                addProperty("start_date", start.ifBlank { null })
                addProperty("end_date", end)
                addProperty("trial_end_at", if (status == "trialing") end else null)
                addProperty("notes", notes.ifBlank { null })
                if ((paid.toDoubleOrNull() ?: 0.0) > 0) {
                    addProperty("paid_amount", paid.toDouble()); addProperty("paid_method", method); addProperty("paid_reference", reference)
                }
            }
            vm.post(path, body, "Saved.") { paid = ""; reference = "" }
        },
        onDismiss = onClose,
    ) {
        if (d == null) { LoadingState(); return@AppDialog }
        Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppSelectDropdown("Company", companies.map { opt(it) }, companies.firstOrNull { it.jStr("id") == company }?.let { opt(it) }, { company = it.id })
            SmMuted("Now: " + (current?.let { "${it.jStr("plan_name").ifBlank { "no plan" }}, ${it.jStr("status")}, until ${smDay(it.jStr("end_date"))}" } ?: "no subscription"))
            AppSelectDropdown("Plan", plans.map { opt(it) }, plans.firstOrNull { it.jStr("id") == planId }?.let { opt(it) }, { planId = it.id }, placeholder = "Choose")
            AppSelectDropdown("Status", ACCESS.keys.map { SelectorOption(it, it.replace('_', ' ')) }, SelectorOption(status, status.replace('_', ' ')), { status = it.id })
            AppTextField(value = start, onValueChange = { start = it.take(10) }, label = "Start date (yyyy-mm-dd)", modifier = Modifier.fillMaxWidth())
            AppTextField(value = end, onValueChange = { end = it.take(10) }, label = "End date (yyyy-mm-dd)", modifier = Modifier.fillMaxWidth())
            AppTextField(value = notes, onValueChange = { notes = it }, label = "Note", modifier = Modifier.fillMaxWidth())
            AppTextField(value = paid, onValueChange = { paid = it }, label = "Money received (optional)", keyboardType = KeyboardType.Number, modifier = Modifier.fillMaxWidth())
            AppSelectDropdown("Method", listOf("cash", "bkash", "nagad", "bank").map { SelectorOption(it, it) }, SelectorOption(method, method), { method = it.id })
            AppTextField(value = reference, onValueChange = { reference = it }, label = "Reference (Trx ID)", modifier = Modifier.fillMaxWidth())

            SmHeading("Waiting payments")
            val waiting = d.jObjs("payments")
            if (waiting.isEmpty()) SmMuted("None.")
            waiting.forEach { p ->
                SmRowCard {
                    Text("${p.jStr("company_name")}: ${p.jStr("amount")} ${p.jStr("currency")}", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                    SmMuted(
                        listOf(p.jStr("plan_name"), "${p.jStr("billing_months")} month(s)", p.jStr("payment_method"), p.jStr("transaction_id"), p.jStr("sender_number"))
                            .filter { it.isNotBlank() }.joinToString(" · "), 11,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmAction("Approve", SmGood) { decide = p to "approve" }
                        SmAction("Reject", SmBad) { decide = p to "reject" }
                    }
                }
            }
        }
    }

    decide?.let { (p, what) ->
        val word = if (what == "approve") "Approve" else "Reject"
        AppAlertDialog(
            title = "$word payment?",
            message = "$word ${p.jStr("amount")} ${p.jStr("currency")} from ${p.jStr("company_name")}?",
            confirmText = word,
            destructive = what == "reject",
            onConfirm = {
                decide = null
                vm.post("admin/support/tenants/$tenantId/payments/${p.jStr("id")}/$what", JsonObject(), "Done.") { if (what == "approve") onClose() }
            },
            onDismiss = { decide = null },
        )
    }
}

private var printing: android.webkit.WebView? = null

/** Opens Android's print sheet for a page of HTML; "Save as PDF" there makes the PDF. */
internal fun smPrintHtml(context: Context, name: String, html: String) {
    val web = android.webkit.WebView(context)
    printing = web // kept until the print sheet has read the page
    web.webViewClient = object : android.webkit.WebViewClient() {
        override fun onPageFinished(view: android.webkit.WebView, url: String?) {
            val pm = context.getSystemService(Context.PRINT_SERVICE) as android.print.PrintManager
            pm.print(name, view.createPrintDocumentAdapter(name), android.print.PrintAttributes.Builder().build())
        }
    }
    web.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
}

private fun esc(v: String) = v.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

/** The web's money receipt, as a page. */
private fun receiptHtml(p: JsonObject): String {
    val lines = listOf(
        "Receipt no" to "${p.jStr("client").uppercase()}-${p.jStr("id")}",
        "Date" to smDay(p.jStr("paid_on")),
        "Received from" to p.jStr("company"),
        "Phone" to p.jStr("phone"),
        "Plan" to p.jStr("plan"),
        "Months" to p.jStr("billing_months"),
        "Method" to p.jStr("payment_method"),
        "Reference" to p.jStr("transaction_id"),
        "Amount" to "${amount(p.jNum("amount"))} ${p.jStr("currency").ifBlank { "BDT" }}",
    )
    return "<!doctype html><meta charset=\"utf-8\"><style>body{font:14px sans-serif;padding:24px}h1{margin:0}" +
        "table{width:100%;border-collapse:collapse;margin-top:20px}td{border:1px solid #ccc;padding:8px}td:first-child{width:35%;color:#555}</style>" +
        "<h1>CashBookBD</h1><p>Money receipt</p><table>" +
        lines.joinToString("") { (k, v) -> "<tr><td>${esc(k)}</td><td><b>${esc(v.ifBlank { "-" })}</b></td></tr>" } + "</table>"
}
