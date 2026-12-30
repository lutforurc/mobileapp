package com.example.cashbookbd.ui.hrm.plus

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.ui.components.AppAlertDialog
import com.example.cashbookbd.ui.components.AppDialogFrame
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.ErrorState
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.google.gson.JsonObject
import java.io.File

/** The web's Earned leave panel (EarnedLeavePanel.tsx, Labour Act s.117), for the user's branch. */
@Composable
fun EarnedLeaveScreen(navController: NavHostController, onLogout: () -> Unit) {
    val bangla = isBangla()
    val actions = rememberActions(onLogout)
    val thisYear = SimpleDate.today().year
    var year by remember { mutableStateOf(thisYear) }
    var confirm by remember { mutableStateOf(false) }
    val (load, reload) = rememberLoad(year, onLogout = onLogout) { get("hrms/leave/earned", mapOf("year" to year.toString())) }
    val rows = load.data?.list("rows").orEmpty()
    val eligible = rows.count { it.jBool("eligible") }

    AuthenticatedShell(title = "Earned Leave", currentRoute = HrmPlusRoutes.EARNED_LEAVE, navController = navController, onLogout = onLogout) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(ScreenGutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val years = (thisYear + 1 downTo thisYear - 3).map { SelectorOption(it.toString(), it.toString()) }
                    AppSelectDropdown("Year", years, years.firstOrNull { it.id == year.toString() }, { year = it.id.toInt() })
                    Muted("One day for every 18 days worked last year, for those with a year's service; unused days carry forward; at most 40.")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton("Add Labour Act leave types", onClick = { actions.run({ post("hrms/leave/labour-types") }) }, enabled = !actions.busy, modifier = Modifier.weight(1f))
                        PrimaryButton("Apply", onClick = { confirm = true }, enabled = eligible > 0 && !actions.busy, modifier = Modifier.weight(1f))
                    }
                }
            }
            when {
                load.loading && load.body == null -> item { LoadingState() }
                load.error != null && load.body == null -> item { ErrorState(load.error, onRetry = reload) }
                rows.isEmpty() -> item { Muted("No active employees in this branch.") }
            }
            items(rows) { r ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(r.local("name", bangla), fontWeight = AppFontWeight.Bold)
                        if (!r.jBool("eligible")) Muted("under one year") else {
                            Line("Days worked", "${r.jInt("worked_days") ?: 0}")
                            Line("Carried forward", money(r.jNum("carried")))
                            Line("Earned", money(r.jNum("earned")))
                            Line("Total", money(r.jNum("total")), bold = true)
                        }
                    }
                }
            }
        }
    }
    if (confirm) {
        AppAlertDialog(
            title = "Apply",
            message = "Employees: $eligible",
            confirmText = "Apply",
            isLoading = actions.busy,
            onConfirm = { actions.run({ postMap("hrms/leave/earned", mapOf("year" to year)) }) { confirm = false; reload() } },
            onDismiss = { confirm = false },
        )
    }
}

/* ---------------- Salary sheet: payslip SMS and the bank / mobile file ---------------- */

/** The web's Payslip by SMS dialog (PayslipSmsDialog.tsx) for one sheet. */
@Composable
fun PayslipSmsDialog(mtmId: String, onLogout: () -> Unit, onClose: () -> Unit) {
    val actions = rememberActions(onLogout)
    var lang by remember { mutableStateOf("bn") }
    var again by remember { mutableStateOf(false) }
    val (load, _) = rememberLoad(lang, onLogout = onLogout) { post("hrms/salary/payslip-sms", JsonObject().apply { addProperty("mtmId", mtmId); addProperty("lang", lang); addProperty("send", 0) }) }
    val d = load.data
    val withMobile = d?.jInt("with_mobile") ?: 0
    val sentBefore = d?.jObj("sent_before")
    AppDialogFrame(
        title = "Payslip by SMS",
        onDismiss = onClose,
        dismissOnOutside = !actions.busy,
        confirmButton = {
            PrimaryButton("Send", isLoading = actions.busy, enabled = withMobile > 0 && (sentBefore == null || again), onClick = {
                actions.run({
                    post("hrms/salary/payslip-sms", JsonObject().apply {
                        addProperty("mtmId", mtmId); addProperty("lang", lang); addProperty("send", 1); addProperty("again", if (again) 1 else 0)
                    })
                }) { onClose() }
            })
        },
        dismissButton = { LinkButton("Cancel", onClick = onClose, enabled = !actions.busy) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val langs = listOf(SelectorOption("bn", "বাংলা"), SelectorOption("en", "English"))
            AppSelectDropdown("Language", langs, langs.first { it.id == lang }, { lang = it.id })
            when {
                d == null -> if (load.loading) Muted("…") else Muted(load.error ?: "Could not prepare the SMS.")
                else -> {
                    Line("Employees", "${d.jInt("employees") ?: 0}")
                    Line("Mobile", "$withMobile")
                    if (withMobile == 0) Muted("No employee on this sheet has a mobile number yet. Add them in Edit Employee.")
                    Muted("What one of them will get:")
                    Card(Modifier.fillMaxWidth()) { Text(d.jStr("sample"), Modifier.padding(10.dp)) }
                    if (sentBefore != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = again, onCheckedChange = { again = it })
                            Muted(sentBefore.jStr("at") + " · " + (sentBefore.jInt("sent") ?: 0))
                        }
                    }
                    Muted("Each SMS is charged by your SMS provider.")
                }
            }
        }
    }
}

/**
 * The web's Bank / mobile file: one CSV per payment way (bank, wallet, cash,
 * no account yet), shared through the system sheet so it can go to the bank
 * by mail, Drive or WhatsApp.
 */
internal fun sharePayFile(context: Context, actions: HrmActions, mtmId: String) {
    actions.run({ post("hrms/salary/pay-file", JsonObject().apply { addProperty("mtmId", mtmId) }) }, quiet = true) { body ->
        val d = body.payload() ?: return@run
        val groups = d.list("groups")
        if (groups.isEmpty()) {
            actions.toast("Nothing is still owed on this sheet.")
            return@run
        }
        val csv = buildString {
            append('\uFEFF') // Excel reads the Bangla names as UTF-8 only with the mark.
            groups.forEach { g ->
                val method = g.jStr("method")
                appendLine(listOf(method, g.jStr("provider"), money(g.jNum("total"))).filter { it.isNotBlank() }.joinToString(" - "))
                appendLine("Sl,Card No,Name,Account name,Account / wallet no,Bank branch,Routing,Mobile,Amount")
                g.list("rows").forEach { r ->
                    appendLine(listOf(r.jStr("serial"), r.jStr("card_no"), r.jStr("name"), r.jStr("account_name"), r.jStr("account_no"), r.jStr("bank_branch"), r.jStr("routing_no"), r.jStr("mobile"), String.format(java.util.Locale.US, "%.2f", r.jNum("amount")))
                        .joinToString(",") { "\"" + it.replace("\"", "\"\"") + "\"" })
                }
                appendLine()
            }
        }
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "pay-file-${d.jStr("payment_month").ifBlank { "sheet" }}.csv").apply { writeText(csv) }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val send = Intent(Intent.ACTION_SEND).setType("text/csv").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, file.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
