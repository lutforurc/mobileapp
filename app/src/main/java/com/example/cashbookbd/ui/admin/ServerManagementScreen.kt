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
import com.example.cashbookbd.ui.components.SnackbarHost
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
    /** User Activity's From/To (web 66fe6f55); null = open. */
    val dateFrom: com.example.cashbookbd.ui.reports.model.SimpleDate? = null,
    val dateTo: com.example.cashbookbd.ui.reports.model.SimpleDate? = null,
)

class ServerMgmtViewModel(private val api: WebApi) : ViewModel() {
    private val _state = MutableStateFlow(ServerMgmtState())
    val state = _state.asStateFlow()

    init { load() }

    /** A new From/To asks the server once; picking the same span again asks nothing. */
    fun setDates(
        from: com.example.cashbookbd.ui.reports.model.SimpleDate?,
        to: com.example.cashbookbd.ui.reports.model.SimpleDate?,
    ) {
        val st = _state.value
        if (st.dateFrom == from && st.dateTo == to) return
        _state.update { it.copy(dateFrom = from, dateTo = to) }
        load()
    }

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            // from/to reach the server's sign-in logs, which otherwise hold only the latest.
            val st = _state.value
            val params = buildMap {
                st.dateFrom?.let { put("from", it.toApi()) }
                st.dateTo?.let { put("to", it.toApi()) }
            }
            when (val r = api.get("admin/support/tenant-activity", params)) {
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

    /** Signs a portal customer out of every device (the web's signOutCustomer). */
    fun logoutCustomer(row: Row) {
        viewModelScope.launch {
            val path = "admin/support/tenant-activity/${row.jStr("tenant_id")}/customer-logout/${row.jStr("id")}"
            when (val r = api.post(path)) {
                is Resource.Success -> {
                    _state.update { it.copy(message = r.data.jStr("message").ifBlank { "Signed out." }) }
                    load()
                }
                is Resource.Error -> _state.update {
                    it.copy(message = r.message.ifBlank { "Could not sign out." }, sessionExpired = r.isUnauthorized)
                }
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
                            data != null -> UserActivity(data, viewModel, state.dateFrom, state.dateTo)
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
private fun UserActivity(
    data: JsonObject,
    vm: ServerMgmtViewModel,
    dateFrom: com.example.cashbookbd.ui.reports.model.SimpleDate?,
    dateTo: com.example.cashbookbd.ui.reports.model.SimpleDate?,
) {
    val fromIso = dateFrom?.toApi().orEmpty()
    val toIso = dateTo?.toApi().orEmpty()
    val dated = fromIso.isNotEmpty() || toIso.isNotEmpty()
    /** A row's day (YYYY-MM-DD) inside From/To; no dates = every row. */
    fun inDates(r: Row, field: String): Boolean {
        if (!dated) return true
        val day = r.jStr(field).take(10)
        return (fromIso.isEmpty() || day >= fromIso) && (toIso.isEmpty() || (day.isNotEmpty() && day <= toIso))
    }
    val users = data.jObjs("users")
    val companies = data.jObjs("companies")
    val clients = data.jObjs("clients")
    val logins = data.jObjs("logins")
    val suspicious = data.jObjs("suspicious")
    val idle = companies.filter { it.jBool("idle") }
    val falling = companies.filter { it.jBool("falling") }
    val today = smToday()
    // With dates, the "today" tabs show the chosen span instead (web 66fe6f55).
    val activeToday = if (dated) users.filter { inDates(it, "last_seen_at") }
    else users.filter { it.jStr("last_seen_at").startsWith(today) }
    fun onToday(vararg ways: String) = activeToday.filter { it.jStr("from") in ways }
    val app = onToday("app")
    val web = onToday("web", "web-phone")
    fun sum(key: String) = clients.sumOf { it.jInt(key) ?: 0 }
    val customers = data.jObjs("customers")
    // Today's, and anyone live even if their last stamp fell before midnight; live ones first.
    val customersToday = customers
        .filter { if (dated) inDates(it, "last_seen_at") else it.jBool("live") || it.jStr("last_seen_at").startsWith(today) }
        .sortedByDescending { it.jBool("live") }
    val customersLive = customersToday.count { it.jBool("live") }
    val liveMinutes = data.jStr("live_minutes")

    val tabNames = listOf(
        "Live", "Active today", "Users", "Mobile app today", "Web today", "Login log",
        "Customers today", "Customers", "Customer logins",
        "Clients", "Companies", "Idle", "Falling", "Suspicious",
    )
    var tab by rememberSaveable { mutableStateOf(tabNames[0]) }
    var search by rememberSaveable { mutableStateOf("") }
    var confirm by remember { mutableStateOf<Row?>(null) }
    var confirmCustomer by remember { mutableStateOf<Row?>(null) }

    val (rows, note) = when (tab) {
        "Live" -> users.filter { it.jBool("live") } to "Active in the last ${data.jStr("live_minutes")} minutes."
        "Active today" -> activeToday to ""
        "Users" -> users.filter { inDates(it, "last_seen_at") } to ""
        "Mobile app today" -> app to ""
        "Web today" -> web to ""
        "Login log" -> logins.filter { inDates(it, "in_time") } to ""
        "Customers today" -> customersToday to
            "Customers active today. The $customersLive live now (active in the last $liveMinutes minutes) are at the top."
        "Customers" -> customers.filter { inDates(it, "last_seen_at") } to
            "Customers who have signed in to the customer portal. A green dot means active in the last $liveMinutes minutes."
        "Customer logins" -> data.jObjs("customer_logins").filter { inDates(it, "in_time") } to "Every customer portal sign-in, and every refused one."
        "Clients" -> clients to ""
        "Companies" -> companies.filter { inDates(it, "last_entry_at") } to ""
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
        Triple("Customers today", customersToday.size.toString(), OrangeAmber),
    )
    val cardTarget = mapOf(
        "Live now" to "Live", "Active today" to "Active today", "Total users" to "Users", "Clients" to "Clients",
        "Companies" to "Companies", "Idle companies" to "Idle",
        "On mobile app today" to "Mobile app today", "On web today" to "Web today",
        "Customers today" to "Customers today",
    )

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { SmCardGrid(cards) { label -> cardTarget[label]?.let { tab = it } } }
        item { SmTabs(tabNames, tab) { tab = it } }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                com.example.cashbookbd.ui.components.AppDateField("From", dateFrom, { vm.setDates(it, dateTo) }, Modifier.weight(1f))
                com.example.cashbookbd.ui.components.AppDateField("To", dateTo, { vm.setDates(dateFrom, it) }, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val t = com.example.cashbookbd.ui.reports.model.SimpleDate.today()
                com.example.cashbookbd.ui.components.LinkButton(text = "Today", onClick = { vm.setDates(t, t) })
                com.example.cashbookbd.ui.components.LinkButton(
                    text = "This Month",
                    onClick = { vm.setDates(com.example.cashbookbd.ui.reports.model.SimpleDate(t.year, t.month, 1), t) },
                )
                if (dated) com.example.cashbookbd.ui.components.LinkButton(text = "Clear", onClick = { vm.setDates(null, null) })
            }
        }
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
        if (shown.isNotEmpty()) item {
            SmPaged(columnsFor(tab, onLogout = { confirm = it }, onCustomerLogout = { confirmCustomer = it }), shown, tab + search)
        }
    }

    confirmCustomer?.let { r ->
        AppAlertDialog(
            title = "Log out?",
            message = "Sign ${r.jStr("name")} (${r.jStr("client")}) out of the customer portal on every device?",
            confirmText = "Log out",
            onConfirm = { vm.logoutCustomer(r); confirmCustomer = null },
            onDismiss = { confirmCustomer = null },
            destructive = true,
        )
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
    SmCol("Login", 100.dp) { r ->
        if (r.jStr("kind") == "customer") SmPill("Customer", SmWarn) else SmPill("Staff", SmInfo)
    },
    SmCol("IP", 140.dp) { SmMuted(it.jStr("ip_address").ifBlank { "-" }, 13) },
    SmCol("Tries", 80.dp) { SmCount(it.jStr("tries"), SmBad) },
    SmCol("Last try", 160.dp) { SmSeen(it.jStr("last_try")) },
)

/** The "Customers today" card: the web's from-orange-500 to-amber-600. */
private val OrangeAmber = SmGradient(androidx.compose.ui.graphics.Color(0xFFF97316), androidx.compose.ui.graphics.Color(0xFFD97706))

/** The web's userActivity.reason / outReason labels; an unknown one shows as sent. */
private val CUSTOMER_REASON = mapOf(
    "unknown customer" to "No such customer",
    "wrong password" to "Wrong password",
    "portal off" to "Portal off",
)
private val CUSTOMER_OUT_REASON = mapOf(
    "logout" to "Logged out",
    "forced" to "Signed out by owner",
    "access removed" to "Access removed",
)

/** Portal customers: who, and whether they are signed in still (the web's customerColumns). */
private fun customerCols(onLogout: (Row) -> Unit) = listOf(
    SmCol("Customer", 210.dp) { SmPerson(it.jStr("name").ifBlank { "-" }, it.jStr("phone"), live = it.jBool("live")) },
    clientCol(),
    SmCol("Company", 200.dp) { SmMuted(it.jStr("company").ifBlank { "-" }, 13) },
    SmCol("From", 170.dp) { r ->
        Column {
            FromBadge(r.jStr("from"))
            val device = r.jStr("device")
            if (device.isNotBlank()) {
                Text(
                    device, color = androidx.compose.material3.MaterialTheme.appColors.textMuted, fontSize = 11.sp,
                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    },
    SmCol("Signed in", 120.dp) { r ->
        val count = r.jInt("signed_in") ?: 0
        when {
            !r.jBool("portal_on") -> SmPill("Portal off", SmBad)
            count > 0 -> SmPill(if (count == 1) "1 device" else "$count devices", SmGood)
            else -> SmPill("Signed out", SmWarn)
        }
    },
    SmCol("Last login", 150.dp) { SmSeen(it.jStr("last_login_at")) },
    SmCol("Last activity", 150.dp) { SmSeen(it.jStr("last_seen_at")) },
    SmCol("Logins (30 days)", 120.dp) { SmCount(it.jStr("recent_logins"), SmInfo) },
    SmCol("Phone", 100.dp) { r -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { SmContactIcons(r.jStr("phone")) } },
    SmCol("Action", 90.dp) { r ->
        if ((r.jInt("signed_in") ?: 0) > 0) SmIconButton(Icons.AutoMirrored.Rounded.Logout, SmBad, "Log out") { onLogout(r) }
        else SmMuted("-", 13)
    },
)

/** Every portal sign-in attempt (the web's customerLoginColumns). */
private fun customerLoginCols() = listOf(
    SmCol("Customer", 200.dp) { r ->
        val input = r.jStr("login_input")
        SmPerson(r.jStr("name").ifBlank { input }.ifBlank { "-" }, input)
    },
    clientCol(),
    fromCol(),
    SmCol("Result", 150.dp) { r ->
        val ok = r.jStr("result") == "success"
        Column {
            SmPill(if (ok) "Success" else "Failed", if (ok) SmGood else SmBad)
            val reason = r.jStr("reason")
            if (reason.isNotBlank()) SmMuted(CUSTOMER_REASON[reason] ?: reason, 11)
        }
    },
    SmCol("Time", 150.dp) { SmSeen(it.jStr("in_time")) },
    SmCol("Left", 160.dp) { r ->
        val out = r.jStr("out_time")
        when {
            r.jStr("result") != "success" -> SmMuted("-", 13)
            out.isNotBlank() -> Column {
                SmSeen(out)
                val why = r.jStr("out_reason")
                if (why.isNotBlank()) SmMuted(CUSTOMER_OUT_REASON[why] ?: why, 11)
            }
            else -> Text("Still signed in", color = SmGood, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        }
    },
    SmCol("IP", 130.dp) { SmMuted(it.jStr("ip_address").ifBlank { "-" }, 13) },
    SmCol("Device", 240.dp) { SmMuted(it.jStr("computer_name").ifBlank { "-" }, 12) },
)

/** Each tab's own columns, as the web's userColumns / companyColumns. */
private fun columnsFor(tab: String, onLogout: (Row) -> Unit, onCustomerLogout: (Row) -> Unit): List<SmCol> = when (tab) {
    "Live", "Active today", "Users", "Mobile app today", "Web today" -> userCols(onLogout)
    "Login log" -> loginCols()
    "Customers today", "Customers" -> customerCols(onCustomerLogout)
    "Customer logins" -> customerLoginCols()
    "Clients" -> clientCols()
    "Suspicious" -> suspiciousCols()
    else -> companyCols()
}
