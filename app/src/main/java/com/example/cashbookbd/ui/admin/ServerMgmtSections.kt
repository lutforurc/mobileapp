package com.example.cashbookbd.ui.admin

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jNumOrNull
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.remote.WebApi
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.AppAlertDialog
import com.example.cashbookbd.ui.components.AppDialog
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.Sparkline
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The other Server Management pages, each one the web page's twin: the same
 * endpoint, the same fields, the same colours. Nothing here is typed in by
 * hand -- the server's answer is the only source.
 */

data class SmPageState(
    val loading: Boolean = true,
    val error: String? = null,
    val data: JsonObject? = null,
    val message: String? = null,
    val busy: Boolean = false,
    val expired: Boolean = false,
)

/** One page's data and its writes. [path] is relative to the API base. */
class SmPageVm(private val api: WebApi, private val path: String) : ViewModel() {
    private val _state = MutableStateFlow(SmPageState())
    val state = _state.asStateFlow()

    init { load() }

    fun load(params: Map<String, String> = emptyMap()) {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            when (val r = api.get(path, params)) {
                is Resource.Success -> _state.update { it.copy(loading = false, data = r.data.jPayload()) }
                is Resource.Error -> _state.update { it.copy(loading = false, error = r.message, expired = r.isUnauthorized) }
                Resource.Loading -> Unit
            }
        }
    }

    private fun write(done: String, call: suspend () -> Resource<JsonObject>, onOk: () -> Unit) {
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            when (val r = call()) {
                is Resource.Success -> {
                    _state.update { it.copy(busy = false, message = r.data.jStr("message").ifBlank { done }) }
                    onOk()
                    load()
                }
                is Resource.Error -> _state.update { it.copy(busy = false, message = r.message, expired = r.isUnauthorized) }
                Resource.Loading -> Unit
            }
        }
    }

    fun post(to: String, body: JsonObject, done: String, onOk: () -> Unit = {}) =
        write(done, { api.post(to, body) }, onOk)

    fun patch(to: String, body: Map<String, Any>, done: String) =
        write(done, { api.patch(to, body) }, {})

    fun messageShown() = _state.update { it.copy(message = null) }
    fun expiredHandled() = _state.update { it.copy(expired = false) }

    companion object {
        fun factory(context: Context, path: String) = viewModelFactory {
            initializer { SmPageVm(ServiceLocator.provideWebApi(context.applicationContext), path) }
        }
    }
}

/** Loading, the error with a retry, the snackbar, a lapsed session: shared by every page. */
@Composable
internal fun SmPage(path: String, onLogout: () -> Unit, content: @Composable (SmPageState, SmPageVm) -> Unit) {
    val ctx = LocalContext.current
    val vm: SmPageVm = viewModel(key = path, factory = SmPageVm.factory(ctx, path))
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.expired) { if (state.expired) { vm.expiredHandled(); onLogout() } }
    LaunchedEffect(state.message) { state.message?.let { snackbar.showSnackbar(it); vm.messageShown() } }
    Box(Modifier.fillMaxSize()) {
        when {
            state.data != null -> content(state, vm)
            state.loading -> LoadingState()
            else -> Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(state.error ?: "Could not load.", color = SmBad)
                PrimaryButton(text = "Retry", onClick = { vm.load() })
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

internal val pagePadding = PaddingValues(12.dp)

@Composable
internal fun SmCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.appColors.card).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
internal fun SmHeading(text: String) = Text(text, fontWeight = FontWeight.Bold, fontSize = 17.sp)

/** A bar for a share of something. */
@Composable
internal fun SmBar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Box(modifier.height(8.dp).clip(PillShapeBar).background(color.copy(alpha = 0.18f))) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0.02f, 1f)).height(8.dp).clip(PillShapeBar).background(color))
    }
}

private val PillShapeBar = RoundedCornerShape(50)

// ———————————————————————————— Announcements ————————————————————————————

private val TONES = listOf("info" to SmInfo, "success" to SmGood, "warning" to SmWarn, "danger" to SmBad)

/** One message into every client's notification bell. */
@Composable
fun AnnouncementsSection(onLogout: () -> Unit) = SmPage("admin/support/tenant-announcements", onLogout) { s, vm ->
    var title by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var tone by rememberSaveable { mutableStateOf("info") }
    var expires by rememberSaveable { mutableStateOf("") }
    var confirmSend by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<JsonObject?>(null) }
    val rows = s.data?.jObjs("announcements").orEmpty()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = pagePadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            SmCard {
                SmHeading("New announcement")
                AppTextField(value = title, onValueChange = { title = it.take(200) }, label = "Title", modifier = Modifier.fillMaxWidth())
                AppTextField(value = message, onValueChange = { message = it.take(2000) }, label = "Message", multiline = true, modifier = Modifier.fillMaxWidth())
                SmMuted("Colour")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TONES.forEach { (name, color) ->
                        val on = tone == name
                        Text(
                            name,
                            color = if (on) Color.White else color,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (on) color else color.copy(alpha = 0.14f))
                                .clickable { tone = name }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
                AppTextField(value = expires, onValueChange = { expires = it.take(10) }, label = "Show until, yyyy-mm-dd (optional)", modifier = Modifier.fillMaxWidth())
                PrimaryButton(
                    text = "Send to all",
                    onClick = { confirmSend = true },
                    enabled = title.isNotBlank() && message.isNotBlank() && !s.busy,
                    isLoading = s.busy,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        item { SmHeading("Sent") }
        if (rows.isEmpty()) item { SmMuted("Nothing sent yet.", 14) }
        items(rows) { r ->
            val color = TONES.firstOrNull { it.first == r.jStr("tone") }?.second ?: SmInfo
            SmRowCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmPill(r.jStr("tone"), color)
                    Text(r.jStr("title"), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                }
                Text(r.jStr("message"), fontSize = 14.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    SmMuted("${smWhen(r.jStr("created_at"))} · ${r.jStr("clients")} client(s)", 11)
                    SmAction("Remove", SmBad) { removing = r }
                }
            }
        }
    }

    if (confirmSend) {
        AppAlertDialog(
            title = "Send to everyone?",
            message = "Send \"$title\" to every user of every client?",
            confirmText = "Send",
            onConfirm = {
                confirmSend = false
                val body = JsonObject().apply {
                    addProperty("title", title); addProperty("message", message); addProperty("tone", tone)
                    addProperty("expires_at", expires.ifBlank { null })
                }
                vm.post("admin/support/tenant-announcements", body, "Sent.") { title = ""; message = ""; expires = "" }
            },
            onDismiss = { confirmSend = false },
        )
    }
    removing?.let { r ->
        AppAlertDialog(
            title = "Remove announcement?",
            message = "Remove \"${r.jStr("title")}\" from every client?",
            confirmText = "Remove",
            destructive = true,
            onConfirm = {
                removing = null
                val body = JsonObject().apply { addProperty("title", r.jStr("title")); addProperty("created_at", r.jStr("created_at")) }
                vm.post("admin/support/tenant-announcements/remove", body, "Removed.")
            },
            onDismiss = { removing = null },
        )
    }
}


// ———————————————————————————— Client sizes ————————————————————————————

private fun size(bytes: Double): String =
    if (bytes >= 1024.0 * 1024 * 1024) "%.2f GB".format(bytes / (1024.0 * 1024 * 1024)) else "%.1f MB".format(bytes / (1024.0 * 1024))

/** How much room each client takes. */
@Composable
fun ClientSizesSection(onLogout: () -> Unit) = SmPage("admin/support/tenant-sizes", onLogout) { s, vm ->
    val rows = s.data?.jObjs("clients").orEmpty()
    val most = rows.maxOfOrNull { it.jNum("database") + it.jNum("files") }?.coerceAtLeast(1.0) ?: 1.0
    val total = rows.sumOf { it.jNum("database") + it.jNum("files") }
    val db = rows.sumOf { it.jNum("database") }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = pagePadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            SmCardGrid(
                listOf(
                    Triple("Total used", size(total), SmGradients.Violet),
                    Triple("Clients", rows.size.toString(), SmGradients.Cyan),
                    Triple("Databases", size(db), SmGradients.Blue),
                    Triple("Files", size(total - db), SmGradients.Amber),
                ),
            ) {}
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                SmMuted("Read at ${smWhen(s.data?.jStr("read_at").orEmpty())}")
                SmAction("Read again", SmInfo) { vm.load(mapOf("fresh" to "1")) }
            }
        }
        item {
            SmTable(
                listOf(
                    SmCol("Client", 120.dp) { SmBadge(it.jStr("client")) },
                    SmCol("Database", 110.dp) { Text(size(it.jNum("database")), fontSize = 13.sp) },
                    SmCol("Files", 110.dp) { Text(size(it.jNum("files")), fontSize = 13.sp) },
                    SmCol("Total", 110.dp) { Text(size(it.jNum("database") + it.jNum("files")), fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                    SmCol("Share", 160.dp) { r ->
                        SmBar(((r.jNum("database") + r.jNum("files")) / most).toFloat(), smHue(r.jStr("client")), Modifier.width(130.dp))
                    },
                ),
                rows,
            )
        }
    }
}

// ———————————————————————————— Server health ————————————————————————————

private fun bytes(n: Double?): String {
    if (n == null) return "-"
    val units = listOf("B", "KB", "MB", "GB", "TB")
    var v = n; var i = 0
    while (v >= 1024 && i < units.size - 1) { v /= 1024; i++ }
    return "%.${if (i > 1) 1 else 0}f %s".format(v, units[i])
}

private fun levelGradient(status: String) = when (status) {
    "ok" -> SmGradients.Emerald
    "warn" -> SmGradients.Amber
    "bad" -> SmGradients.Rose
    else -> SmGradient(Color(0xFF94A3B8), Color(0xFF475569))
}

@Composable
private fun HealthCard(title: String, m: JsonObject?, modifier: Modifier, percent: Double? = null, body: @Composable (JsonObject) -> Unit) {
    val status = m?.jStr("status")?.takeIf { it in listOf("ok", "warn", "bad") } ?: "unknown"
    val g = levelGradient(status)
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(g.from, g.to))).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title.uppercase(), color = Color.White.copy(alpha = 0.9f), fontWeight = FontWeight.Bold, fontSize = 11.sp)
            Text(status.uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        }
        if (m != null && m.jBool("available")) {
            body(m)
            if (percent != null) SmBar((percent / 100.0).toFloat(), Color.White)
        } else {
            Text("Not available", color = Color.White, fontSize = 13.sp)
            m?.jStr("note")?.takeIf { it.isNotBlank() }?.let { Text(it, color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp) }
        }
    }
}

@Composable
private fun White(text: String, size: Int = 13, bold: Boolean = false) =
    Text(text, color = Color.White, fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)

@Composable
private fun TrendCard(title: String, values: List<Double>, latest: String, color: Color) {
    SmCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(latest, color = color, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        if (values.size < 2) SmMuted("No data yet.") else Sparkline(values, color, Modifier.height(70.dp))
    }
}

/** Disk, memory, load, the database server, history and every database. */
@Composable
fun ServerHealthSection(onLogout: () -> Unit) {
    var days by rememberSaveable { mutableStateOf(7) }
    SmPage("admin/support/server-health", onLogout) { s, vm ->
        val d = s.data ?: return@SmPage
        val points = d.jObj("history")?.jObjs("points").orEmpty()
        var sortKey by rememberSaveable { mutableStateOf("size_mb") }
        var desc by rememberSaveable { mutableStateOf(true) }
        val sortKeys = mapOf("Size" to "size_mb", "Tables" to "table_count", "Last write" to "last_write_at", "Change 7d" to "growth_mb_7d")
        fun sortVal(r: JsonObject): Double = if (sortKey == "last_write_at") (r.jStr(sortKey).replace("[^0-9]".toRegex(), "").toDoubleOrNull() ?: -1.0) else (r.jNumOrNull(sortKey) ?: -1e18)
        val dbs = d.jObj("databases")?.jObjs("items").orEmpty().let { l -> if (desc) l.sortedByDescending(::sortVal) else l.sortedBy(::sortVal) }
        val totalMb = d.jObj("databases")?.jNum("total_mb") ?: 0.0
        val top = d.jObj("refusals_today")?.jObjs("top").orEmpty()
        fun series(key: String, f: (Double) -> Double = { it }) = points.mapNotNull { it.jNumOrNull(key)?.let(f) }
        fun last(v: List<Double>, unit: String) = v.lastOrNull()?.let { "%.1f%s".format(it, unit) } ?: "-"
        val disk = series("disk"); val mem = series("mem_avail") { 100 - it }; val swap = series("swap")
        val load = series("load100") { it / 100 }; val cpu = series("cpu")

        LazyColumn(Modifier.fillMaxSize(), contentPadding = pagePadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                SmMuted(d.jStr("generated_at").takeIf { it.isNotBlank() }?.let { "Read at $it" } ?: "")
            }
            item {
                val disk0 = d.jObj("disk"); val memory = d.jObj("memory"); val swap0 = d.jObj("swap")
                val load0 = d.jObj("load"); val db0 = d.jObj("database_server"); val jobs = d.jObj("failed_jobs")
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HealthCard("Disk", disk0, Modifier.weight(1f), disk0?.jNumOrNull("used_percent")) {
                            White("${bytes(it.jNumOrNull("free_bytes"))} free of ${bytes(it.jNumOrNull("total_bytes"))}")
                        }
                        HealthCard("Memory", memory, Modifier.weight(1f), memory?.jNumOrNull("used_percent")) {
                            White("${bytes(it.jNumOrNull("used_bytes"))} of ${bytes(it.jNumOrNull("total_bytes"))}")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HealthCard("Swap", swap0, Modifier.weight(1f), swap0?.jNumOrNull("used_percent")) {
                            White("${bytes(it.jNumOrNull("used_bytes"))} of ${bytes(it.jNumOrNull("total_bytes"))}")
                        }
                        HealthCard("Load", load0, Modifier.weight(1f)) {
                            White("${it.jStr("load1")} / ${it.jStr("load5")} / ${it.jStr("load15")}", bold = true)
                            if (it.jStr("per_cpu").isNotBlank()) White("${it.jStr("per_cpu")} per CPU (${it.jStr("cpu_count")} CPUs)", 11)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HealthCard("Database", db0, Modifier.weight(1f)) {
                            White(it.jStr("version"), bold = true)
                            White("Connections ${it.jStr("threads_connected")}/${it.jStr("max_connections")} (peak ${it.jStr("max_used_connections")})", 11)
                            White("Slow queries ${it.jStr("slow_queries")}", 11)
                        }
                        HealthCard("Failed jobs", jobs, Modifier.weight(1f)) {
                            White("${it.jStr("count")} failed", 18, true)
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    SmHeading("History")
                }
            }
            item {
                SmTabs(listOf("1 day", "3 days", "7 days", "14 days"), "$days ${if (days == 1) "day" else "days"}") {
                    days = it.substringBefore(' ').toInt(); vm.load(mapOf("days" to days.toString()))
                }
            }
            if (points.size < 2) {
                item { SmMuted(d.jObj("history")?.jStr("note").orEmpty().ifBlank { "No history yet." }, 13) }
            } else {
                item { TrendCard("Disk used", disk, last(disk, "%"), SmWarn) }
                item { TrendCard("Memory used", mem, last(mem, "%"), SmInfo) }
                item { TrendCard("Swap used", swap, last(swap, "%"), SmBad) }
                item { TrendCard("Load", load, last(load, ""), SmGood) }
                item { TrendCard("CPU", cpu, last(cpu, "%"), Color(0xFF7C3AED)) }
            }
            item { SmHeading("Databases${if (totalMb > 0) " · ${"%.0f".format(totalMb)} MB" else ""}") }
            item {
                val names = sortKeys.keys.map { n -> if (sortKeys[n] == sortKey) n + (if (desc) " ▼" else " ▲") else n }
                SmTabs(names, names.first { it.startsWith(sortKeys.entries.first { e -> e.value == sortKey }.key) }) { picked ->
                    val key = sortKeys[picked.substringBefore(" ▼").substringBefore(" ▲")] ?: "size_mb"
                    if (key == sortKey) desc = !desc else { sortKey = key; desc = true }
                }
            }
            item {
                SmTable(
                    listOf(
                        SmCol("Database", 190.dp) { r ->
                            Column {
                                Text(r.jStr("name"), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                if (r.jBool("current")) SmPill("CURRENT", SmInfo)
                            }
                        },
                        SmCol("Size MB", 90.dp) { Text(it.jStr("size_mb"), fontSize = 13.sp) },
                        SmCol("Tables", 80.dp) { Text(it.jStr("table_count").ifBlank { "—" }, fontSize = 13.sp) },
                        SmCol("Last write", 130.dp) { r -> val w = r.jStr("last_write_at"); if (w.isBlank()) SmMuted("—") else SmMuted(smAgo(w).ifBlank { "—" }, 13) },
                        SmCol("Change 7d", 110.dp) { r ->
                            val g = r.jNumOrNull("growth_mb_7d")
                            when {
                                g == null -> SmMuted("—")
                                g == 0.0 -> SmMuted("0")
                                else -> Text("${if (g > 0) "+" else "−"}${"%.1f".format(kotlin.math.abs(g))} MB", color = if (g > 0 && g > 0.1 * r.jNum("size_mb")) SmWarn else Color.Unspecified, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        },
                        SmCol("Share", 150.dp) { r ->
                            val share = if (totalMb > 0) r.jNum("size_mb") / totalMb else 0.0
                            Column { SmMuted("%.1f%%".format(share * 100), 11); SmBar(share.toFloat(), SmGood, Modifier.width(120.dp)) }
                        },
                    ),
                    dbs,
                )
            }
            item {
                val ref = d.jObj("refusals_today")
                SmHeading("Refusals today${ref?.jStr("total_hits")?.takeIf { it.isNotBlank() }?.let { " · $it hits" } ?: ""}")
            }
            if (top.isEmpty()) item { SmMuted("No refusals today.", 13) } else item {
                SmTable(
                    listOf(
                        SmCol("Message", 260.dp) { Text(it.jStr("message"), fontSize = 12.sp, maxLines = 3) },
                        SmCol("Route", 200.dp) { SmMuted(it.jStr("route").ifBlank { "-" }, 12) },
                        SmCol("Hits", 70.dp) { SmPill(it.jStr("hits"), SmBad) },
                    ),
                    top,
                )
            }
        }
    }
}

// ———————————————————————————— Tenants ————————————————————————————

/** Which address opens which client database. No delete: a client is switched off. */
@Composable
fun TenantsSection(onLogout: () -> Unit) = SmPage("admin/support/tenants", onLogout) { s, vm ->
    val rows = s.data?.jObjs("tenants").orEmpty()
    val adminHost = s.data?.jStr("admin_host").orEmpty()
    var editing by remember { mutableStateOf<JsonObject?>(null) }
    var offTarget by remember { mutableStateOf<JsonObject?>(null) }
    var planFor by remember { mutableStateOf<JsonObject?>(null) }
    var domain by remember { mutableStateOf("") }
    var db by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    fun open(r: JsonObject?) {
        domain = r?.jStr("domain").orEmpty(); db = r?.jStr("db_name").orEmpty(); note = r?.jStr("note").orEmpty()
        editing = r ?: JsonObject()
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = pagePadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            SmCardGrid(
                listOf(
                    Triple("Tenants", rows.size.toString(), SmGradients.Blue),
                    Triple("On", rows.count { it.jBool("is_active") }.toString(), SmGradients.Emerald),
                    Triple("Off", rows.count { !it.jBool("is_active") }.toString(), SmGradients.Rose),
                    Triple("Databases", rows.map { it.jStr("db_name") }.distinct().size.toString(), SmGradients.Violet),
                ),
            ) {}
        }
        item { PrimaryButton(text = "Add tenant", onClick = { open(null) }, modifier = Modifier.fillMaxWidth()) }
        item {
            SmTable(
                listOf(
                    SmCol("Domain", 270.dp) { r ->
                        val d = r.jStr("domain")
                        val (label, color, icon) = when {
                            d == adminHost -> Triple("Admin", SmWarn, Icons.Rounded.AdminPanelSettings)
                            d.startsWith("accounts") -> Triple("Web", SmInfo, Icons.Rounded.Language)
                            else -> Triple("Mobile API", SmGood, Icons.Rounded.Smartphone)
                        }
                        Column {
                            Text(d, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                            SmPill(label, color, icon)
                        }
                    },
                    SmCol("Database", 150.dp) { r -> SmPill(r.jStr("db_name"), smHue(r.jStr("db_name")), Icons.Rounded.Dns) },
                    SmCol("Note", 170.dp) { SmMuted(it.jStr("note").ifBlank { "-" }, 13) },
                    SmCol("Status", 130.dp) { r ->
                        val on = r.jBool("is_active")
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (r.jStr("domain") != adminHost) {
                                Switch(checked = on, onCheckedChange = { want ->
                                    if (want) vm.patch("admin/support/tenants/${r.jStr("id")}/toggle", mapOf("is_active" to 1), "Switched on.")
                                    else offTarget = r
                                })
                            }
                            SmPill(if (on) "On" else "Off", if (on) SmGood else SmBad)
                        }
                    },
                    SmCol("Action", 170.dp) { r ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            SmIconButton(Icons.Rounded.Edit, SmInfo, "Edit") { open(r) }
                            if (r.jStr("domain") != adminHost) SmAction("Plan", SmGood) { planFor = r }
                        }
                    },
                ),
                rows,
            )
        }
    }

    planFor?.let { r -> PlanDialog(tenantId = r.jStr("id"), domain = r.jStr("domain"), companyId = "", onClose = { planFor = null; vm.load() }) }
    offTarget?.let { r ->
        AppAlertDialog(
            title = "Switch off tenant",
            message = "Switch off ${r.jStr("domain")}? Its users will not be able to sign in.",
            confirmText = "Switch off",
            destructive = true,
            onConfirm = {
                offTarget = null
                vm.patch("admin/support/tenants/${r.jStr("id")}/toggle", mapOf("is_active" to 0), "Switched off.")
            },
            onDismiss = { offTarget = null },
        )
    }
    editing?.let { r ->
        val isEdit = (r.jInt("id") ?: 0) > 0
        AppDialog(
            title = if (isEdit) "Edit tenant" else "Add tenant",
            confirmText = if (isEdit) "Update" else "Add",
            confirmEnabled = domain.isNotBlank() && db.isNotBlank() && !s.busy,
            isLoading = s.busy,
            onConfirm = {
                val body = JsonObject().apply {
                    addProperty("id", r.jInt("id") ?: 0)
                    addProperty("domain", domain.trim()); addProperty("db_name", db.trim()); addProperty("note", note.trim())
                }
                vm.post("admin/support/tenants", body, "Saved.") { editing = null }
            },
            onDismiss = { editing = null },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTextField(value = domain, onValueChange = { domain = it }, label = "Domain", caption = "accounts-abc.cashbookbd.com", modifier = Modifier.fillMaxWidth())
                AppTextField(value = db, onValueChange = { db = it }, label = "Database name", caption = "abctenant", modifier = Modifier.fillMaxWidth())
                AppTextField(value = note, onValueChange = { note = it }, label = "Note", caption = "Client name", modifier = Modifier.fillMaxWidth())
                SmMuted("Create the database first. DNS, nginx and SSL are not set up here.")
            }
        }
    }
}

// ———————————————————————————— Refusal counts ————————————————————————————

/** Which refusals fire most (the web's Refusal Counts page). */
@Composable
fun RefusalCountsSection(onLogout: () -> Unit) {
    var days by rememberSaveable { mutableStateOf("All") }
    var search by rememberSaveable { mutableStateOf("") }
    SmPage("admin/support/refusal-stats", onLogout) { s, vm ->
        val rows = s.data?.jObjs("refusals").orEmpty()
        val needle = search.trim().lowercase()
        val shown = if (needle.isEmpty()) rows else rows.filter { it.toString().lowercase().contains(needle) }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = pagePadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                SmCardGrid(
                    listOf(
                        Triple("Messages", rows.size.toString(), SmGradients.Violet),
                        Triple("Total hits", "%.0f".format(rows.sumOf { it.jNum("hits") }), SmGradients.Rose),
                    ),
                ) {}
            }
            item {
                SmTabs(listOf("All", "1 day", "7 days", "30 days"), days) {
                    days = it
                    vm.load(if (it == "All") emptyMap() else mapOf("days" to it.substringBefore(' ')))
                }
            }
            item { AppTextField(value = search, onValueChange = { search = it }, label = "Search…", leadingIcon = Icons.Rounded.Search, modifier = Modifier.fillMaxWidth()) }
            item { SmMuted("${shown.size} of ${rows.size}") }
            if (shown.isEmpty()) item { SmMuted("Nothing to show.", 14) } else item {
                SmPaged(
                    listOf(
                        SmCol("Message", 260.dp) { Text(it.jStr("message"), fontSize = 12.sp, maxLines = 3) },
                        SmCol("Route", 200.dp) { SmMuted(it.jStr("route").ifBlank { "-" }, 12) },
                        SmCol("Hits", 80.dp) { SmPill(it.jStr("hits"), SmBad) },
                        SmCol("First seen", 150.dp) { SmSeen(it.jStr("first_seen")) },
                        SmCol("Last seen", 150.dp) { SmSeen(it.jStr("last_seen")) },
                    ),
                    shown, days + search,
                )
            }
        }
    }
}
