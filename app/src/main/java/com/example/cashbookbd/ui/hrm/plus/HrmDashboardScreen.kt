package com.example.cashbookbd.ui.hrm.plus

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch
import com.example.cashbookbd.core.DateFormat
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jLong
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppDateField
import com.example.cashbookbd.ui.components.ErrorState
import com.example.cashbookbd.ui.components.FigureCard
import com.example.cashbookbd.ui.components.FigureRow
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.StatusChip
import com.example.cashbookbd.ui.components.StatusTone
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.appColors

/** The web's HRM Dashboard (HrmDashboard.tsx): today's attendance, terminals, faces and what needs attention. */
@Composable
fun HrmDashboardScreen(navController: NavHostController, onLogout: () -> Unit) {
    val bangla = isBangla()
    var date by remember { mutableStateOf(SimpleDate.today()) }
    val (load, reload) = rememberLoad(date, onLogout = onLogout) { get("hrms/dashboard", mapOf("date" to date.toApi())) }

    AuthenticatedShell(
        title = "HRM Dashboard",
        currentRoute = HrmPlusRoutes.DASHBOARD,
        navController = navController,
        onLogout = onLogout,
        actions = { IconButton(onClick = reload, enabled = !load.loading) { Icon(Icons.Filled.Refresh, "Refresh") } },
    ) {
        val d = load.data
        when {
            d != null -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenGutter),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AppDateField("Date", date, { date = it })
                val colors = MaterialTheme.appColors
                val t = d.jObj("totals")
                if (t != null) {
                    FigureRow {
                        FigureCard("Employees", "${t.jInt("employees") ?: 0}", Modifier.weight(1f), lead = true)
                        FigureCard("Present", "${t.jInt("in") ?: 0}", Modifier.weight(1f), tone = colors.success)
                        FigureCard("Late", "${t.jInt("late") ?: 0}", Modifier.weight(1f), tone = colors.warning)
                    }
                    FigureRow {
                        FigureCard("On leave", "${t.jInt("leave") ?: 0}", Modifier.weight(1f))
                        FigureCard("Not in yet", "${t.jInt("not_in") ?: 0}", Modifier.weight(1f), tone = colors.warning)
                        FigureCard("Absent", "${t.jInt("absent") ?: 0}", Modifier.weight(1f), tone = colors.danger)
                    }
                }

                val offline = d.list("devices").filter { it.jBool("on") && it.jBool("offline") }
                if (offline.isNotEmpty()) {
                    Section("Offline") {
                        offline.forEach { Text("• " + it.jStr("name"), color = colors.dangerText, fontWeight = AppFontWeight.SemiBold) }
                    }
                }

                Section("By department") {
                    val rows = d.list("by_department")
                    if (rows.isEmpty()) Muted("No active employees in this branch.")
                    rows.forEach { r ->
                        val total = r.jInt("total") ?: 0
                        val share = if (total > 0) ((r.jInt("in") ?: 0) * 100 + total / 2) / total else 0
                        // The web's colours: 80%+ green, 50%+ amber, below that red.
                        val tone = when { share >= 80 -> colors.success; share >= 50 -> colors.warning; else -> colors.danger }
                        Line(r.local("name", bangla).ifBlank { "No department" }, "${r.jInt("in") ?: 0} / $total · $share%", tone, bold = true)
                        // Faces on the terminals, per department (web f1148c23).
                        val taken = r.jInt("face_taken") ?: 0
                        val pending = r.jInt("face_pending") ?: 0
                        if (taken > 0 || pending > 0) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (taken > 0) StatusChip("Face taken: $taken", tone = StatusTone.Success, compact = true)
                            if (pending > 0) StatusChip("No face yet: $pending", tone = StatusTone.Danger, compact = true)
                        }
                    }
                }

                PeopleSection("Late today", d.list("late"), "Nobody is late.", bangla, navController) { p ->
                    "${p.jInt("late_minutes") ?: 0}′ · " + clock(p.jStr("in_time"))
                }
                NotInSection(d, date, bangla, navController)

                Section("Face terminals", trailing = {
                    androidx.compose.material3.TextButton(onClick = { navController.navigate(Routes.hrmView("hrmAttendanceDevices")) }) { Text("Open") }
                }) {
                    val devices = d.list("devices")
                    if (devices.isEmpty()) Muted("No terminal in this branch.")
                    devices.forEach { dev ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(dev.jStr("name"), fontWeight = AppFontWeight.SemiBold)
                                Muted(dev.jStr("last_seen_at").ifBlank { "never" }.let { DateFormat.auto(it) ?: it })
                            }
                            when {
                                !dev.jBool("on") -> StatusChip("Switched off", tone = StatusTone.Neutral, compact = true)
                                dev.jBool("offline") -> StatusChip("Offline", tone = StatusTone.Danger, compact = true)
                                else -> StatusChip("Online", tone = StatusTone.Success, compact = true)
                            }
                        }
                    }
                    d.jObj("faces")?.let { f ->
                        Line("Face taken", "${f.jInt("taken") ?: 0}")
                        Line("No face yet", "${f.jInt("pending") ?: 0}")
                    }
                }

                val incomplete = d.jInt("incomplete_info") ?: 0
                if (incomplete > 0) {
                    Section("Information incomplete") {
                        Line("Employees", "$incomplete", colors.warning, bold = true) { navController.navigate(Routes.appListView("hrmEmployees")) }
                    }
                }

                Section("Probation ending (30 days)") {
                    val rows = d.list("probation_ending")
                    if (rows.isEmpty()) Muted("—")
                    val today = SimpleDate.today().toApi()
                    rows.forEach { r ->
                        val over = r.jStr("ends").take(10) < today
                        Line(r.local("name", bangla), DateFormat.branch(r.jStr("ends")), if (over) colors.dangerText else colors.warning, bold = over) {
                            r.jLong("id")?.let { navController.navigate(HrmPlusRoutes.profile(it)) }
                        }
                    }
                }

                Section("Last salary sheet") {
                    val s = d.jObj("last_salary")
                    if (s == null) Muted("No salary sheet yet.") else {
                        Line("Month", s.jStr("payment_month"))
                        Line("Employees", "${s.jInt("employees") ?: 0}")
                        Line("Gross", money(s.jNum("gross")))
                        Line("Net pay", money(s.jNum("net")), bold = true)
                    }
                }
            }
            load.loading -> LoadingState()
            else -> ErrorState(load.error.orEmpty(), onRetry = reload)
        }
    }
}

@Composable
private fun PeopleSection(
    title: String,
    people: List<com.google.gson.JsonObject>,
    empty: String,
    bangla: Boolean,
    navController: NavHostController,
    detail: (com.google.gson.JsonObject) -> String,
) {
    var all by remember { mutableStateOf(false) }
    Section(title, trailing = { if (people.isNotEmpty()) Text("${people.size}", fontWeight = AppFontWeight.Bold) }) {
        if (people.isEmpty()) Muted(empty)
        (if (all) people else people.take(8)).forEach { p ->
            Row(
                Modifier.fillMaxWidth().clickable { p.jLong("id")?.let { navController.navigate(HrmPlusRoutes.profile(it)) } },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(p.withCode(bangla), fontWeight = AppFontWeight.SemiBold)
                    Muted(p.local("designation", bangla))
                }
                Muted(detail(p))
            }
        }
        if (!all && people.size > 8) androidx.compose.material3.TextButton(onClick = { all = true }) { Text("Show all") }
    }
}

/**
 * Not in yet, in batches of 10 with a row number (web ff340067): the server
 * sends the first 10; More asks for the next 10 with `not_in_offset`.
 */
@Composable
private fun NotInSection(d: com.google.gson.JsonObject, date: SimpleDate, bangla: Boolean, navController: NavHostController) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val first = d.list("not_in")
    var people by remember(d) { mutableStateOf(first) }
    var busy by remember(d) { mutableStateOf(false) }
    // A batch that brings nobody new (an older server) ends the More button.
    var done by remember(d) { mutableStateOf(false) }
    val t = d.jObj("totals")
    val total = (t?.jInt("not_in") ?: 0) + (t?.jInt("absent") ?: 0)
    Section("Not in yet", trailing = { if (total > 0) Text("$total", fontWeight = AppFontWeight.Bold) }) {
        if (people.isEmpty()) Muted("Everyone is in.")
        people.forEachIndexed { i, p ->
            Row(
                Modifier.fillMaxWidth().clickable { p.jLong("id")?.let { navController.navigate(HrmPlusRoutes.profile(it)) } },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Muted("${i + 1}.")
                Column(Modifier.weight(1f)) {
                    Text(p.withCode(bangla), fontWeight = AppFontWeight.SemiBold)
                    Muted(p.local("designation", bangla))
                }
                Muted(p.local("department", bangla))
            }
        }
        if (!done && people.size < total) androidx.compose.material3.TextButton(enabled = !busy, onClick = {
            busy = true
            scope.launch {
                val r = com.example.cashbookbd.di.ServiceLocator.provideWebApi(context)
                    .get("hrms/dashboard", mapOf("date" to date.toApi(), "not_in_offset" to "${people.size}"))
                if (r is com.example.cashbookbd.core.Resource.Success) {
                    val have = people.mapNotNull { it.jLong("id") }.toSet()
                    val fresh = r.data.payload()?.list("not_in").orEmpty().filter { it.jLong("id") !in have }
                    if (fresh.isEmpty()) done = true
                    people = people + fresh
                }
                busy = false
            }
        }) { Text(if (busy) "Loading more…" else "Show more") }
    }
}

/** The name, then the terminal's ID in brackets when it has one (web HrmDashboard personRow). */
private fun com.google.gson.JsonObject.withCode(bangla: Boolean): String {
    val code = jStr("device_code").trim()
    val name = local("name", bangla)
    if (code.isBlank()) return name
    return "$name (${if (bangla) com.example.cashbookbd.core.LocalDigits.banglaDigits(code) else code})"
}

/** "2026-12-30 09:05:00" or "09:05:00" → "09:05". */
internal fun clock(value: String): String = Regex("""(\d{2}:\d{2})""").find(value)?.value.orEmpty()
