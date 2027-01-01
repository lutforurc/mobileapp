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
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
    // A figure tapped: the server list name and the card's label (web 64375b5e).
    var tile by remember { mutableStateOf<Pair<String, String>?>(null) }
    // Branch/Project, as on the web: the user's branches, the first one to start.
    val context = androidx.compose.ui.platform.LocalContext.current
    var branches by remember { mutableStateOf<List<com.example.cashbookbd.ui.reports.model.BranchOption>>(emptyList()) }
    var branch by remember { mutableStateOf<com.example.cashbookbd.ui.reports.model.BranchOption?>(null) }
    var branchesLoading by remember { mutableStateOf(true) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        val r = com.example.cashbookbd.di.ServiceLocator.provideReportRepository(context).getBranches()
        if (r is com.example.cashbookbd.core.Resource.Success) {
            branches = r.data.branches
            if (branch == null) branch = r.data.branches.firstOrNull()
        }
        branchesLoading = false
    }
    // What every dashboard call sends: the day and, once chosen, the branch.
    val base = buildMap {
        put("date", date.toApi())
        branch?.let { put("branch_id", "${it.id}") }
    }
    val (load, reload) = rememberLoad(date, branch, onLogout = onLogout) { get("hrms/dashboard", base) }
    // Today's board keeps itself current, every 2 minutes as on the web; a past day does not change.
    androidx.compose.runtime.LaunchedEffect(date, branch) {
        if (date.toApi() != SimpleDate.today().toApi()) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(120_000)
            reload()
        }
    }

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
                com.example.cashbookbd.ui.hrm.HrmBranchDropdown(
                    branches = branches,
                    selected = branch,
                    isLoading = branchesLoading,
                    onSelected = { branch = it },
                )
                AppDateField("Date", date, { date = it })
                if (date.toApi() == SimpleDate.today().toApi()) Muted("Refreshes itself every 2 minutes.")
                val colors = MaterialTheme.appColors
                val t = d.jObj("totals")
                if (t != null) {
                    // Each figure opens the people behind it (web: tile -> side drawer).
                    fun open(list: String, label: String) = Modifier.clickable { tile = list to label }
                    FigureRow {
                        FigureCard("Employees", "${t.jInt("employees") ?: 0}", Modifier.weight(1f).then(open("employees", "Employees")), lead = true)
                        FigureCard("Present", "${t.jInt("in") ?: 0}", Modifier.weight(1f).then(open("in", "Present")), tone = colors.success)
                        FigureCard("Late", "${t.jInt("late") ?: 0}", Modifier.weight(1f).then(open("late", "Late")), tone = colors.warning)
                    }
                    FigureRow {
                        FigureCard("On leave", "${t.jInt("leave") ?: 0}", Modifier.weight(1f).then(open("leave", "On leave")))
                        FigureCard("Not in yet", "${t.jInt("not_in") ?: 0}", Modifier.weight(1f).then(open("not_in", "Not in yet")), tone = colors.warning)
                        FigureCard("Absent", "${t.jInt("absent") ?: 0}", Modifier.weight(1f).then(open("absent", "Absent")), tone = colors.danger)
                    }
                    // Attendance (today): in / employees as a bar (web).
                    val staff = t.jInt("employees") ?: 0
                    val inNow = t.jInt("in") ?: 0
                    val share = if (staff > 0) inNow.toFloat() / staff else 0f
                    Section("Attendance", trailing = {
                        Text("$inNow / $staff · ${(share * 100).toInt()}%", color = colors.success, fontWeight = AppFontWeight.SemiBold)
                    }) {
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { share },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            color = colors.success,
                        )
                    }
                }

                // A terminal gone quiet comes first (web): each name with how long
                // since it last called in; a tap opens Attendance Devices.
                val offline = d.list("devices").filter { it.jBool("on") && it.jBool("offline") }
                if (offline.isNotEmpty()) {
                    androidx.compose.material3.Surface(
                        onClick = { navController.navigate(Routes.hrmView("hrmAttendanceDevices")) },
                        color = colors.dangerText.copy(alpha = 0.12f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.dangerText.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Filled.WifiOff, null, tint = colors.dangerText)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (bangla) "${offline.size}টি ডিভাইস সাড়া দিচ্ছে না:" else "${offline.size} terminal(s) not responding:",
                                    color = colors.dangerText, fontWeight = AppFontWeight.Bold,
                                )
                                Text(
                                    offline.joinToString(", ") { "${it.jStr("name")} (${sinceText(it.jStr("last_seen_at"), bangla)})" },
                                    color = colors.dangerText,
                                )
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colors.dangerText)
                        }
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
                NotInSection(d, base, bangla, navController)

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
                        // Coloured by meaning: faces on the terminal green, still missing red (grey when none).
                        val pendingFaces = f.jInt("pending") ?: 0
                        Line("Face taken", "${f.jInt("taken") ?: 0}", colors.success, labelColor = colors.success)
                        Line(
                            "No face yet", "$pendingFaces",
                            if (pendingFaces > 0) colors.danger else androidx.compose.ui.graphics.Color.Unspecified,
                            labelColor = if (pendingFaces > 0) colors.danger else androidx.compose.ui.graphics.Color.Unspecified,
                        )
                    }
                }

                val incomplete = d.jInt("incomplete_info") ?: 0
                if (incomplete > 0) {
                    Section("Information incomplete") {
                        Line("Employees", "$incomplete", colors.warning, bold = true, labelColor = colors.warning) { navController.navigate(Routes.appListView("hrmEmployees")) }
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
        tile?.let { (list, label) -> TileListSheet(list, label, base, bangla, navController) { tile = null } }
    }
}

/** Each list's own "nobody" line (web HrmDashboard EMPTY_TEXT). */
private val TILE_EMPTY = mapOf(
    "employees" to "No active employees in this branch.",
    "in" to "No one has come in yet.",
    "late" to "Nobody is late.",
    "leave" to "No one is on leave.",
    "not_in" to "Everyone is in.",
    "absent" to "No one is absent.",
)

/**
 * The people behind a dashboard figure, ten at a time (web 64375b5e): the
 * server's `list` + `list_offset`, the next ten when the end scrolls into view.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun TileListSheet(
    list: String,
    label: String,
    base: Map<String, String>,
    bangla: Boolean,
    navController: NavHostController,
    onDismiss: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var people by remember(list) { mutableStateOf<List<com.google.gson.JsonObject>>(emptyList()) }
    var total by remember(list) { mutableStateOf(-1) }
    var busy by remember(list) { mutableStateOf(false) }
    var failed by remember(list) { mutableStateOf(false) }

    suspend fun next() {
        if (busy) return
        busy = true
        val r = com.example.cashbookbd.di.ServiceLocator.provideWebApi(context)
            .get("hrms/dashboard", base + mapOf("list" to list, "list_offset" to "${people.size}"))
        val body = (r as? com.example.cashbookbd.core.Resource.Success)?.data?.payload()
        val rows = body?.takeIf { it.has("people") }?.list("people")
        if (rows == null) {
            failed = true
        } else {
            val have = people.mapNotNull { it.jLong("id") }.toSet()
            val fresh = rows.filter { it.jLong("id") !in have }
            people = people + fresh
            // A batch with nobody new ends the list, so it never asks forever.
            total = if (fresh.isEmpty()) people.size else (body.jInt("total") ?: people.size)
        }
        busy = false
    }

    androidx.compose.runtime.LaunchedEffect(list) { next() }

    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, shape = androidx.compose.ui.graphics.RectangleShape) {
        Text(
            if (total >= 0) "$label ($total)" else label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = AppFontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        when {
            failed && people.isEmpty() -> Muted("Could not load the list.", Modifier.padding(16.dp))
            total == 0 -> Muted(TILE_EMPTY[list] ?: "—", Modifier.padding(16.dp))
            else -> androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                items(people.size) { i ->
                    val p = people[i]
                    // Near the end: fetch the next ten.
                    if (i >= people.size - 2 && people.size < total && !busy && !failed) {
                        androidx.compose.runtime.LaunchedEffect(people.size) { next() }
                    }
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { p.jLong("id")?.let { navController.navigate(HrmPlusRoutes.profile(it)) } }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Muted("${i + 1}.")
                        Column(Modifier.weight(1f)) {
                            Text(p.withCode(bangla), fontWeight = AppFontWeight.SemiBold)
                            Muted(listOf(p.local("designation", bangla), p.local("department", bangla)).filter { it.isNotBlank() }.joinToString(" · "))
                        }
                        when (list) {
                            "in", "late" -> Column(horizontalAlignment = Alignment.End) {
                                Text(clock(p.jStr("in_time")), fontWeight = AppFontWeight.SemiBold)
                                if (list == "late") Text("${p.jInt("late_minutes") ?: 0} min late", color = MaterialTheme.appColors.warning, style = MaterialTheme.typography.bodySmall)
                            }
                            else -> Muted(p.jStr("serial"))
                        }
                    }
                }
                if (busy || people.size < total) item {
                    Muted(if (busy) "Loading more…" else " ", Modifier.fillMaxWidth().padding(12.dp))
                }
            }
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
private fun NotInSection(d: com.google.gson.JsonObject, base: Map<String, String>, bangla: Boolean, navController: NavHostController) {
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
                    .get("hrms/dashboard", base + mapOf("not_in_offset" to "${people.size}"))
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

/** "12 min ago" from the server's "yyyy-MM-dd HH:mm:ss" (web sinceText). */
private fun sinceText(value: String, bangla: Boolean): String {
    // SimpleDateFormat, not java.time: the app still runs on Android 7 (minSdk 24).
    val at = runCatching {
        java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).parse(value.trim().replace('T', ' ').take(19))
    }.getOrNull() ?: return if (bangla) "কখনো নয়" else "never"
    val minutes = maxOf(0L, (System.currentTimeMillis() - at.time) / 60_000)
    return when {
        minutes < 1 -> if (bangla) "এইমাত্র" else "just now"
        minutes < 60 -> if (bangla) "$minutes মিনিট আগে" else "$minutes min ago"
        minutes < 1440 -> if (bangla) "${minutes / 60} ঘণ্টা আগে" else "${minutes / 60} h ago"
        else -> if (bangla) "${minutes / 1440} দিন আগে" else "${minutes / 1440} day(s) ago"
    }
}
