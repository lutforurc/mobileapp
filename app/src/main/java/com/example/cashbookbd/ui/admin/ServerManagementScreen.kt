package com.example.cashbookbd.ui.admin

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.remote.WebApi
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppAlertDialog
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Server Management for the owner's admin host: the web's
 * server-management pages. Every number is the server's own
 * (the admin/support endpoints); PlatformAdmin decides who may ask.
 */

private typealias Row = JsonObject

data class ServerMgmtState(
    val loading: Boolean = false,
    val error: String? = null,
    /** `admin/support/tenant-activity` payload; null until it arrives. */
    val activity: JsonObject? = null,
    val message: String? = null,
    val sessionExpired: Boolean = false,
)

class ServerMgmtViewModel(private val api: WebApi) : ViewModel() {
    private val _state = MutableStateFlow(ServerMgmtState())
    val state = _state.asStateFlow()

    init { load() }

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            when (val r = api.get("admin/support/tenant-activity")) {
                is Resource.Success -> _state.update { it.copy(loading = false, activity = r.data.jPayload()) }
                is Resource.Error -> _state.update {
                    it.copy(loading = false, error = r.message, sessionExpired = r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    /** Signs the user out of every device, on their own client's database. */
    fun logout(row: Row) {
        viewModelScope.launch {
            val path = "admin/support/tenant-activity/${row.jStr("tenant_id")}/logout/${row.jStr("id")}"
            when (val r = api.post(path)) {
                is Resource.Success -> {
                    _state.update { it.copy(message = r.data.jStr("message").ifBlank { "Signed out." }) }
                    load()
                }
                is Resource.Error -> _state.update { it.copy(message = r.message, sessionExpired = r.isUnauthorized) }
                Resource.Loading -> Unit
            }
        }
    }

    fun messageShown() = _state.update { it.copy(message = null) }
    fun sessionHandled() = _state.update { it.copy(sessionExpired = false) }

    companion object {
        fun factory(context: Context) = viewModelFactory {
            initializer { ServerMgmtViewModel(ServiceLocator.provideWebApi(context.applicationContext)) }
        }
    }
}

@Composable
fun ServerManagementScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    viewModel: ServerMgmtViewModel = viewModel(factory = ServerMgmtViewModel.factory(LocalContext.current)),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) { viewModel.sessionHandled(); onLogout() }
    }
    LaunchedEffect(state.message) {
        state.message?.let { snackbar.showSnackbar(it); viewModel.messageShown() }
    }

    AuthenticatedShell(
        title = "Server Management",
        currentRoute = com.example.cashbookbd.navigation.ParityRoutes.SERVER_MANAGEMENT,
        navController = navController,
        onLogout = onLogout,
        actions = {
            IconButton(onClick = viewModel::load) { Icon(Icons.Default.Refresh, contentDescription = "Refresh") }
        },
    ) {
        Column(Modifier.fillMaxSize()) {
            val sections = listOf("User Activity", "Billing", "Announcements", "Client sizes", "Server health", "Refusal counts", "Tenants")
            var section by rememberSaveable { mutableStateOf(sections[0]) }
            Box(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 2.dp)) {
                SmTabs(sections, section) { section = it }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (section) {
                    "User Activity" -> {
                        val data = state.activity
                        when {
                            data != null -> UserActivity(data, viewModel)
                            state.loading -> LoadingState()
                            else -> Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(state.error ?: "Could not load.", color = SmBad)
                                PrimaryButton(text = "Retry", onClick = viewModel::load)
                            }
                        }
                    }
                    "Billing" -> BillingSection(state.activity, viewModel::load, onLogout)
                    "Announcements" -> AnnouncementsSection(onLogout)
                    "Client sizes" -> ClientSizesSection(onLogout)
                    "Server health" -> ServerHealthSection(onLogout)
                    "Refusal counts" -> RefusalCountsSection(onLogout)
                    else -> TenantsSection(onLogout)
                }
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

private val FROM = mapOf(
    "app" to Triple("Mobile app", SmGood, Icons.Rounded.Smartphone),
    "web" to Triple("Web", SmInfo, Icons.Rounded.DesktopWindows),
    "web-phone" to Triple("Web (phone)", SmWarn, Icons.Rounded.Language),
)

private fun status(r: Row) = when {
    !r.jBool("active") -> "Inactive"
    r.jBool("idle") -> "No entry"
    else -> "Active"
}

@Composable
private fun UserActivity(data: JsonObject, vm: ServerMgmtViewModel) {
    val users = data.jObjs("users")
    val companies = data.jObjs("companies")
    val clients = data.jObjs("clients")
    val logins = data.jObjs("logins")
    val suspicious = data.jObjs("suspicious")
    val idle = companies.filter { it.jBool("idle") }
    val falling = companies.filter { it.jBool("falling") }
    val today = smToday()
    val activeToday = users.filter { it.jStr("last_seen_at").startsWith(today) }
    fun onToday(vararg ways: String) = activeToday.filter { it.jStr("from") in ways }
    val app = onToday("app")
    val web = onToday("web", "web-phone")
    fun sum(key: String) = clients.sumOf { it.jInt(key) ?: 0 }

    val tabNames = listOf(
        "Live", "Active today", "Users", "Mobile app today", "Web today", "Login log",
        "Clients", "Companies", "Idle", "Falling", "Suspicious",
    )
    var tab by rememberSaveable { mutableStateOf(tabNames[0]) }
    var search by rememberSaveable { mutableStateOf("") }
    var confirm by remember { mutableStateOf<Row?>(null) }

    val (rows, note) = when (tab) {
        "Live" -> users.filter { it.jBool("live") } to "Active in the last ${data.jStr("live_minutes")} minutes."
        "Active today" -> activeToday to ""
        "Users" -> users to ""
        "Mobile app today" -> app to ""
        "Web today" -> web to ""
        "Login log" -> logins to ""
        "Clients" -> clients to ""
        "Companies" -> companies to ""
        "Idle" -> idle to "Inactive, or no voucher entry in the last ${data.jStr("idle_days")} days."
        "Falling" -> falling to "Fewer than half the entries of the 30 days before. Call them before they stop."
        else -> suspicious to "5 or more failed sign-ins from one name and address in 24 hours."
    }
    val needle = search.trim().lowercase()
    val shown = if (needle.isEmpty()) rows else rows.filter { it.toString().lowercase().contains(needle) }

    val cards = listOf(
        Triple("Live now", sum("live").toString(), SmGradients.Emerald),
        Triple("Active today", activeToday.size.toString(), SmGradients.Amber),
        Triple("Total users", sum("users").toString(), SmGradients.Blue),
        Triple("Clients", clients.size.toString(), SmGradients.Violet),
        Triple("Companies", companies.size.toString(), SmGradients.Cyan),
        Triple("Idle companies", idle.size.toString(), SmGradients.Rose),
        Triple("On mobile app today", app.size.toString(), SmGradients.Lime),
        Triple("On web today", web.size.toString(), SmGradients.Sky),
    )
    val cardTarget = mapOf(
        "Live now" to "Live", "Active today" to "Active today", "Total users" to "Users", "Clients" to "Clients",
        "Companies" to "Companies", "Idle companies" to "Idle",
        "On mobile app today" to "Mobile app today", "On web today" to "Web today",
    )

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { SmCardGrid(cards) { label -> cardTarget[label]?.let { tab = it } } }
        item { SmTabs(tabNames, tab) { tab = it } }
        item {
            AppTextField(
                value = search, onValueChange = { search = it }, label = "Search…",
                leadingIcon = Icons.Default.Search, modifier = Modifier.fillMaxWidth(),
            )
        }
        if (note.isNotBlank()) item { SmMuted(note) }
        item {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                SmMuted("${shown.size} of ${rows.size}")
                if (shown.isNotEmpty()) SmAction("Share Excel", SmGood) { smShare(ctx, "User Activity $tab", smCsv(shown)) }
            }
        }
        if (shown.isEmpty()) item { SmMuted("Nothing to show.", 14) }
        if (shown.isNotEmpty()) item { SmPaged(columnsFor(tab) { confirm = it }, shown, tab + search) }
    }

    confirm?.let { r ->
        AppAlertDialog(
            title = "Log out?",
            message = "Sign ${r.jStr("name")} (${r.jStr("client")}) out of every device?",
            confirmText = "Log out",
            onConfirm = { vm.logout(r); confirm = null },
            onDismiss = { confirm = null },
            destructive = true,
        )
    }
}

@Composable
private fun FromBadge(way: String) {
    FROM[way]?.let { (label, color, icon) -> SmPill(label, color, icon) } ?: SmMuted("-")
}

private fun clientCol() = SmCol("Client", 110.dp) { SmBadge(it.jStr("client")) }
private fun fromCol() = SmCol("From", 130.dp) { FromBadge(it.jStr("from")) }

private fun userCols(onLogout: (Row) -> Unit) = listOf(
    SmCol("User", 210.dp) { SmPerson(it.jStr("name"), it.jStr("phone").ifBlank { it.jStr("email") }, live = it.jBool("live")) },
    clientCol(),
    SmCol("Company", 200.dp) { SmMuted(it.jStr("company").ifBlank { "-" }, 13) },
    SmCol("Branch", 200.dp) { SmMuted(it.jStr("branch").ifBlank { "-" }, 13) },
    fromCol(),
    SmCol("Last activity", 150.dp) { SmSeen(it.jStr("last_seen_at")) },
    SmCol("Action", 130.dp) { r ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SmContactIcons(r.jStr("phone"))
            SmIconButton(Icons.AutoMirrored.Rounded.Logout, SmBad, "Log out") { onLogout(r) }
        }
    },
)

private fun companyCols() = listOf(
    SmCol("Company", 220.dp) { SmPerson(it.jStr("name"), it.jStr("phone")) },
    clientCol(),
    SmCol("Status", 110.dp) { r ->
        val st = status(r)
        SmPill(st, when (st) { "Inactive" -> SmBad; "No entry" -> SmWarn; else -> SmGood })
    },
    SmCol("Entries (30 days)", 130.dp) { SmCount(it.jStr("recent_entries"), SmInfo) },
    SmCol("30 days before", 120.dp) { SmCount(it.jStr("previous_entries"), SmInfo) },
    SmCol("Last entry", 150.dp) { r ->
        val last = r.jStr("last_entry_at")
        if (last.isBlank()) SmMuted("never", 13) else SmSeen(last)
    },
    SmCol("Contact", 100.dp) { r -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { SmContactIcons(r.jStr("phone")) } },
)

private fun loginCols() = listOf(
    SmCol("User", 200.dp) { SmPerson(it.jStr("name").ifBlank { it.jStr("login_input") }, it.jStr("ip_address")) },
    clientCol(),
    fromCol(),
    SmCol("Result", 100.dp) { r ->
        SmPill(r.jStr("result").ifBlank { "-" }, if (r.jStr("result") == "success") SmGood else SmBad)
    },
    SmCol("Time", 150.dp) { SmSeen(it.jStr("in_time")) },
    SmCol("IP", 130.dp) { SmMuted(it.jStr("ip_address").ifBlank { "-" }, 13) },
    SmCol("Device", 240.dp) { SmMuted(it.jStr("computer_name").ifBlank { "-" }, 12) },
)

private fun clientCols() = listOf(
    SmCol("Client", 170.dp) { SmPerson(it.jStr("client"), live = (it.jInt("live") ?: 0) > 0) },
    SmCol("Users", 80.dp) { SmCount(it.jStr("users"), SmInfo) },
    SmCol("Live now", 90.dp) { SmCount(it.jStr("live"), SmGood) },
    SmCol("Active today", 110.dp) { SmCount(it.jStr("today"), SmWarn) },
    SmCol("Last activity", 200.dp) { r ->
        val error = r.jStr("error")
        if (error.isNotBlank()) Text(error, color = SmBad, fontWeight = FontWeight.SemiBold, fontSize = 13.sp) else SmSeen(r.jStr("last_seen_at"))
    },
)

private fun suspiciousCols() = listOf(
    SmCol("Name tried", 200.dp) { SmPerson(it.jStr("login_input"), "") },
    clientCol(),
    SmCol("IP", 140.dp) { SmMuted(it.jStr("ip_address").ifBlank { "-" }, 13) },
    SmCol("Tries", 80.dp) { SmCount(it.jStr("tries"), SmBad) },
    SmCol("Last try", 160.dp) { SmSeen(it.jStr("last_try")) },
)

/** Each tab's own columns, as the web's userColumns / companyColumns. */
private fun columnsFor(tab: String, onLogout: (Row) -> Unit): List<SmCol> = when (tab) {
    "Live", "Active today", "Users", "Mobile app today", "Web today" -> userCols(onLogout)
    "Login log" -> loginCols()
    "Clients" -> clientCols()
    "Suspicious" -> suspiciousCols()
    else -> companyCols()
}
