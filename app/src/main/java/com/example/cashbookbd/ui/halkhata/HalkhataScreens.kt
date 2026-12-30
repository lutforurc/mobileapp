package com.example.cashbookbd.ui.halkhata

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jLong
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jRows
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.halkhata.HalkhataMenu
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.session.Permissions
import com.example.cashbookbd.ui.common.ReloadOnResume
import com.example.cashbookbd.ui.components.AppAlertDialog
import com.example.cashbookbd.ui.components.AppDateField
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.FigureCard
import com.example.cashbookbd.ui.components.MenuListRow
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.RowIconButton
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.SectionMenuList
import com.example.cashbookbd.ui.components.SnackbarHost
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.components.openWhatsApp
import com.example.cashbookbd.ui.reports.LogoutOnExpiry
import com.example.cashbookbd.ui.reports.ReportColWidth
import com.example.cashbookbd.ui.reports.ReportColumn
import com.example.cashbookbd.ui.reports.ReportError
import com.example.cashbookbd.ui.reports.ReportFooterCell
import com.example.cashbookbd.ui.reports.ReportLoading
import com.example.cashbookbd.ui.reports.ReportTable
import com.example.cashbookbd.ui.reports.ReportTableCell
import com.example.cashbookbd.ui.reports.SnackOnMessage
import com.example.cashbookbd.ui.reports.cellText
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.launch

/** dd/MM/yyyy from the server's date (web `day`); blank stays blank. */
private fun hkDay(value: String): String = SimpleDate.fromApi(value.take(10))?.toDisplay() ?: value

/** [en] on an English screen, [bn] on a Bangla one: for sentences that carry a figure, which the word table cannot match. */
private fun say(en: String, bn: String): String = if (com.example.cashbookbd.core.LocalDigits.isBangla) bn else en

/** The web's `money`: two decimals, the app's grouping. */
private fun hkMoney(value: Double): String = AmountFormat.format(value)

// ---- Home ---------------------------------------------------------------------

/** The Halkhata section's menu: Halkhata List and New Halkhata, as the web sidebar. */
@Composable
fun HalkhataHomeScreen(navController: NavHostController, onLogout: () -> Unit) {
    val context = LocalContext.current
    val session by remember { ServiceLocator.provideSessionManager(context) }.state.collectAsStateWithLifecycle()
    val menuPrefs = remember { ServiceLocator.provideMenuPreferencesRepository(context) }
    val subPrefs by menuPrefs.subState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { menuPrefs.refreshSub() }
    val items = com.example.cashbookbd.navigation.WebMenuIds.arrange(
        "halkhata", HalkhataMenu.visible(session.permissions), subPrefs,
    ) { it.key }

    AuthenticatedShell(title = "Halkhata", currentRoute = HalkhataMenu.ROUTE_HOME, navController = navController, onLogout = onLogout) {
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = "You don't have access to any halkhata screen.",
                    color = MaterialTheme.appColors.textOnScreenMuted,
                    textAlign = TextAlign.Center,
                )
            }
            return@AuthenticatedShell
        }
        SectionMenuList(
            menuId = "halkhata",
            items = items,
            keyOf = { it.key },
            arranged = com.example.cashbookbd.navigation.WebMenuIds.isArranged("halkhata", subPrefs),
        ) { item ->
            MenuListRow(title = item.title, onClick = { navController.navigate(item.route) })
        }
    }
}

// ---- List ---------------------------------------------------------------------

/** Halkhata List: every halkhata of the branch, latest event first (web HalkhataList). */
@Composable
fun HalkhataListScreen(navController: NavHostController, onLogout: () -> Unit) {
    val context = LocalContext.current
    val api = remember { ServiceLocator.provideWebApi(context) }
    val session by remember { ServiceLocator.provideSessionManager(context) }.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var rows by remember { mutableStateOf<List<JsonObject>?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var expired by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<JsonObject?>(null) }
    var deleteBusy by remember { mutableStateOf(false) }
    LogoutOnExpiry(expired, { expired = false }, onLogout)
    SnackOnMessage(message, snackbar) { message = null }

    val canManage = Permissions.has(session.permissions, HalkhataMenu.PERM_MANAGE)
    val canSend = Permissions.has(session.permissions, HalkhataMenu.PERM_SEND)

    fun load() {
        loading = true
        scope.launch {
            when (val r = api.get("halkhata/list")) {
                is Resource.Success -> { rows = r.data.jRows(); error = null }
                is Resource.Error -> { error = r.message; expired = r.isUnauthorized }
                Resource.Loading -> Unit
            }
            loading = false
        }
    }
    // Opens on the list and comes back to it after a form: one call each time.
    ReloadOnResume { load() }

    val end = TextAlign.End
    val actionsCount = 1 + (if (canSend) 1 else 0) + (if (canManage) 2 else 0)
    val columns = listOf(
        ReportColumn<JsonObject>("#", ReportColWidth.Fixed(36.dp), end) { _, i -> cellText("${i + 1}") },
        ReportColumn<JsonObject>("HALKHATA", ReportColWidth.Fixed(170.dp)) { r, _ ->
            val venue = r.jStr("venue")
            cellText(if (venue.isBlank()) r.jStr("title") else "${r.jStr("title")}\n$venue", bold = true, maxLines = 2)
        },
        ReportColumn<JsonObject>("EVENT DATE", ReportColWidth.Fixed(96.dp)) { r, _ -> cellText(hkDay(r.jStr("event_date"))) },
        ReportColumn<JsonObject>("COLLECTION WINDOW", ReportColWidth.Fixed(110.dp)) { r, _ ->
            cellText("${hkDay(r.jStr("collect_from"))} –\n${hkDay(r.jStr("collect_to"))}", maxLines = 2)
        },
        ReportColumn<JsonObject>("INVITED", ReportColWidth.Fixed(70.dp), end) { r, _ -> cellText("${r.jInt("invited") ?: 0}") },
        ReportColumn<JsonObject>("DUE WHEN INVITED", ReportColWidth.Fixed(120.dp), end) { r, _ -> cellText(hkMoney(r.jNum("due_at_invite"))) },
        ReportColumn<JsonObject>("ACTIONS", ReportColWidth.Fixed((actionsCount * 40 + 8).dp)) { r, _ ->
            ReportTableCell.Slot {
                val id = r.jLong("id") ?: return@Slot
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (canSend) RowIconButton(Icons.AutoMirrored.Filled.Send, "Invite") { navController.navigate(HalkhataMenu.invite(id)) }
                    RowIconButton(Icons.Filled.BarChart, "Report") { navController.navigate(HalkhataMenu.report(id)) }
                    if (canManage) {
                        RowIconButton(Icons.Filled.Edit, "Edit") { navController.navigate(HalkhataMenu.edit(id)) }
                        RowIconButton(Icons.Filled.Delete, "Delete", tone = MaterialTheme.appColors.danger) { deleting = r }
                    }
                }
            }
        },
    )

    AuthenticatedShell(title = "Halkhata List", currentRoute = HalkhataMenu.ROUTE_HOME, navController = navController, onLogout = onLogout) {
        Box(Modifier.fillMaxSize()) {
            ReportTable(
                columns = columns,
                data = rows.orEmpty(),
                rowKey = { r, i -> r.jLong("id") ?: i.toLong() },
                noDataMessage = "No halkhata yet.",
                showTable = rows != null,
                reloading = loading && rows != null,
                above = {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (canManage) {
                            PrimaryButton(text = "New Halkhata", onClick = { navController.navigate(HalkhataMenu.ROUTE_NEW) }, modifier = Modifier.fillMaxWidth())
                        }
                        rows?.takeIf { it.isNotEmpty() }?.let {
                            Text(say("${it.size} halkhata", "মোট ${it.size}টি হালখাতা"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.appColors.textOnScreenMuted)
                        }
                        when {
                            error != null && rows == null -> ReportError(error!!, { load() })
                            rows == null -> ReportLoading()
                        }
                    }
                },
            )
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }

    deleting?.let { row ->
        AppAlertDialog(
            title = "Delete",
            message = say(
                "Delete \"${row.jStr("title")}\" and its invitation list? No voucher is touched.",
                "\"${row.jStr("title")}\" আর এর দাওয়াতের তালিকা মুছে ফেলবেন? কোনো ভাউচার বদলাবে না।",
            ),
            confirmText = "Delete",
            destructive = true,
            isLoading = deleteBusy,
            onDismiss = { if (!deleteBusy) deleting = null },
            onConfirm = {
                deleteBusy = true
                scope.launch {
                    when (val r = api.post("halkhata/delete/${row.jLong("id")}")) {
                        is Resource.Success -> { message = say("Halkhata deleted.", "হালখাতা মুছে ফেলা হয়েছে।"); load() }
                        is Resource.Error -> { message = r.message; expired = r.isUnauthorized }
                        Resource.Loading -> Unit
                    }
                    deleteBusy = false
                    deleting = null
                }
            },
        )
    }
}

// ---- New / Edit -----------------------------------------------------------------

/** New / Edit Halkhata: the event, its collection window and its message (web HalkhataForm). */
@Composable
fun HalkhataFormScreen(navController: NavHostController, id: Long?) {
    val context = LocalContext.current
    val api = remember { ServiceLocator.provideWebApi(context) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var title by remember { mutableStateOf("") }
    var venue by remember { mutableStateOf("") }
    var eventDate by remember { mutableStateOf<SimpleDate?>(null) }
    var collectFrom by remember { mutableStateOf<SimpleDate?>(null) }
    var collectTo by remember { mutableStateOf<SimpleDate?>(null) }
    var minDue by remember { mutableStateOf("1") }
    var body by remember { mutableStateOf(HalkhataMenu.DEFAULT_MESSAGE) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    SnackOnMessage(message, snackbar) { message = null }

    LaunchedEffect(id) {
        if (id == null) return@LaunchedEffect
        when (val r = api.get("halkhata/show/$id")) {
            is Resource.Success -> {
                val c = r.data.jPayload()
                title = c.jStr("title")
                venue = c.jStr("venue")
                eventDate = SimpleDate.fromApi(c.jStr("event_date").take(10))
                collectFrom = SimpleDate.fromApi(c.jStr("collect_from").take(10))
                collectTo = SimpleDate.fromApi(c.jStr("collect_to").take(10))
                minDue = c.jNum("min_due").let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() }
                body = c.jStr("message").ifBlank { HalkhataMenu.DEFAULT_MESSAGE }
            }
            is Resource.Error -> message = r.message
            Resource.Loading -> Unit
        }
    }

    val preview = HalkhataMenu.renderMessage(
        body,
        mapOf(
            "party_name" to say("Rahim Traders", "রহিম ট্রেডার্স"),
            "due" to "12,500",
            "event_date" to (eventDate?.toDisplay() ?: "14/04/2027"),
            "venue" to venue,
        ),
    )

    fun save() {
        val e = eventDate
        val f = collectFrom
        val t = collectTo
        if (title.isBlank() || e == null || f == null || t == null || body.isBlank()) {
            message = say("Title, event date, collection window and message are required.", "নাম, অনুষ্ঠানের তারিখ, আদায়ের সময়সীমা আর বার্তা দিতে হবে।")
            return
        }
        if (t.toApi() < f.toApi()) {
            message = say("The collection window must end on or after its start.", "আদায়ের শেষ তারিখ শুরুর তারিখের আগে হতে পারে না।")
            return
        }
        saving = true
        scope.launch {
            val payload = JsonObject().apply {
                addProperty("title", title.trim())
                addProperty("event_date", e.toApi())
                if (venue.isBlank()) add("venue", com.google.gson.JsonNull.INSTANCE) else addProperty("venue", venue.trim())
                addProperty("collect_from", f.toApi())
                addProperty("collect_to", t.toApi())
                addProperty("min_due", minDue.toDoubleOrNull() ?: 0.0)
                addProperty("message", body.trim())
            }
            when (val r = api.post(if (id != null) "halkhata/update/$id" else "halkhata/store", payload)) {
                is Resource.Success -> {
                    // A new halkhata goes straight to its invitation list, as on the web.
                    val newId = r.data.jPayload().jLong("id")
                    if (id == null && newId != null) {
                        navController.navigate(HalkhataMenu.invite(newId)) {
                            popUpTo(HalkhataMenu.ROUTE_NEW) { inclusive = true }
                        }
                    } else {
                        navController.popBackStack()
                    }
                }
                is Resource.Error -> message = r.message
                Resource.Loading -> Unit
            }
            saving = false
        }
    }

    AuthenticatedShell(
        title = if (id != null) "Edit Halkhata" else "New Halkhata",
        currentRoute = HalkhataMenu.ROUTE_HOME,
        navController = navController,
        onLogout = { navController.popBackStack() },
    ) {
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppTextField(value = title, onValueChange = { title = it }, label = "Title", caption = "e.g. Halkhata 1434")
                AppTextField(value = venue, onValueChange = { venue = it }, label = "Venue")
                AppDateField("Event date", eventDate, { eventDate = it }, Modifier.fillMaxWidth())
                AppTextField(
                    value = minDue,
                    onValueChange = { minDue = it },
                    label = "Minimum due",
                    caption = "Only parties owing at least this are listed for invitation.",
                    keyboardType = KeyboardType.Decimal,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppDateField("Collection from", collectFrom, { collectFrom = it }, Modifier.weight(1f))
                    AppDateField("Collection to", collectTo, { collectTo = it }, Modifier.weight(1f))
                }
                Text(
                    "Money received from an invited party between these two dates counts as halkhata collection.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.appColors.textOnScreenMuted,
                )
                AppTextField(value = body, onValueChange = { body = it }, label = "Message (SMS / WhatsApp)", multiline = true)
                Text(
                    say(
                        "Placeholders: {{party_name}} {{due}} {{event_date}} {{venue}}. Wrap an optional part in [[ ]] — it is left out when its value is empty.",
                        "ব্যবহার করা যাবে: {{party_name}} {{due}} {{event_date}} {{venue}}। ঐচ্ছিক অংশ [[ ]]-এর মধ্যে রাখুন — মান খালি থাকলে অংশটা বাদ যাবে।",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.appColors.textOnScreenMuted,
                )
                FigureCard(
                    label = "Preview (the branch name is added at the end of every SMS)",
                    value = preview,
                    working = say(
                        "${preview.length} characters · ${HalkhataMenu.smsParts(preview)} SMS part(s) per party",
                        "${preview.length} অক্ষর · প্রতি জনে ${HalkhataMenu.smsParts(preview)}টি এসএমএস ভাগ",
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                PrimaryButton(text = "Save", onClick = { save() }, isLoading = saving, modifier = Modifier.fillMaxWidth())
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }
}

// ---- Invite ---------------------------------------------------------------------

/** Invite: everyone owing at least the halkhata's minimum, to pick and send to (web HalkhataInvite). */
@Composable
fun HalkhataInviteScreen(navController: NavHostController, onLogout: () -> Unit, id: Long) {
    val context = LocalContext.current
    val api = remember { ServiceLocator.provideWebApi(context) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var campaign by remember { mutableStateOf<JsonObject?>(null) }
    var rows by remember { mutableStateOf<List<JsonObject>?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var expired by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var onlyNew by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var confirmSend by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var whatsappBusy by remember { mutableStateOf<Long?>(null) }
    LogoutOnExpiry(expired, { expired = false }, onLogout)
    SnackOnMessage(message, snackbar) { message = null }

    fun load() {
        loading = true
        scope.launch {
            val c = api.get("halkhata/show/$id")
            val list = api.get("halkhata/$id/candidates")
            if (c is Resource.Success) campaign = c.data.jPayload()
            when (list) {
                is Resource.Success -> { rows = list.data.jRows(); error = null }
                is Resource.Error -> { error = list.message; expired = list.isUnauthorized }
                Resource.Loading -> Unit
            }
            if (c is Resource.Error) { error = c.message; expired = c.isUnauthorized }
            loading = false
        }
    }
    LaunchedEffect(id) { load() }

    val all = rows.orEmpty()
    val q = search.trim().lowercase()
    val filtered = all.filter { r ->
        (!onlyNew || !r.jBool("invited")) &&
            (q.isEmpty() || r.jStr("party_name").lowercase().contains(q) || r.jStr("mobile").contains(q))
    }

    fun sample(row: JsonObject): String = HalkhataMenu.renderMessage(
        campaign?.jStr("message").orEmpty(),
        mapOf(
            "party_name" to row.jStr("party_name"),
            "due" to hkMoney(row.jNum("due")).removeSuffix(".00"),
            "event_date" to hkDay(campaign?.jStr("event_date").orEmpty()),
            "venue" to campaign?.jStr("venue").orEmpty(),
        ),
    )

    val chosen = all.filter { (it.jLong("coa4_id") ?: -1) in selected }
    val withMobile = chosen.filter { it.jStr("mobile").isNotBlank() }
    val totalParts = withMobile.sumOf { HalkhataMenu.smsParts(sample(it)) }
    val allChosen = filtered.isNotEmpty() && filtered.all { (it.jLong("coa4_id") ?: -1) in selected }

    fun toggle(coa4: Long) {
        selected = if (coa4 in selected) selected - coa4 else selected + coa4
    }

    fun sendSms() {
        val ids = withMobile.mapNotNull { it.jLong("coa4_id") }
        var sent = 0
        progress = 0 to ids.size
        scope.launch {
            var failed: String? = null
            for (chunk in ids.chunked(HalkhataMenu.BATCH)) {
                val payload = JsonObject().apply {
                    addProperty("channel", "sms")
                    add("coa4_ids", JsonArray().apply { chunk.forEach { add(it) } })
                }
                when (val r = api.post("halkhata/$id/invite", payload)) {
                    is Resource.Success -> {
                        sent += resultRows(r.data).count { it.jStr("status") == "sent" }
                        progress = (progress?.first ?: 0) + chunk.size to ids.size
                    }
                    is Resource.Error -> { failed = r.message; expired = r.isUnauthorized }
                    Resource.Loading -> Unit
                }
                if (failed != null) break
            }
            message = failed ?: say("$sent SMS sent. They are in SMS Logs.", "${sent}টি এসএমএস পাঠানো হয়েছে। এসএমএস লগে দেখা যাবে।")
            if (failed == null) selected = emptySet()
            progress = null
            load()
        }
    }

    fun whatsapp(row: JsonObject) {
        val coa4 = row.jLong("coa4_id") ?: return
        whatsappBusy = coa4
        scope.launch {
            val payload = JsonObject().apply {
                addProperty("channel", "whatsapp")
                add("coa4_ids", JsonArray().apply { add(coa4) })
            }
            when (val r = api.post("halkhata/$id/invite", payload)) {
                is Resource.Success -> {
                    val text = resultRows(r.data).firstOrNull()?.jStr("message").orEmpty().ifBlank { sample(row) }
                    openWhatsApp(context, row.jStr("mobile"), text)
                    // Marked here as the web does; the next load brings the server's own mark.
                    rows = rows?.map { if (it.jLong("coa4_id") == coa4) it.deepCopy().apply { addProperty("invited", true); addProperty("whatsapp_at", "now") } else it }
                }
                is Resource.Error -> { message = r.message; expired = r.isUnauthorized }
                Resource.Loading -> Unit
            }
            whatsappBusy = null
        }
    }

    val end = TextAlign.End
    val colors = MaterialTheme.appColors
    val columns = listOf(
        ReportColumn<JsonObject>("", ReportColWidth.Fixed(44.dp)) { r, _ ->
            ReportTableCell.Slot {
                val coa4 = r.jLong("coa4_id") ?: return@Slot
                Checkbox(checked = coa4 in selected, onCheckedChange = { toggle(coa4) })
            }
        },
        ReportColumn<JsonObject>("#", ReportColWidth.Fixed(36.dp), end) { _, i -> cellText("${i + 1}") },
        ReportColumn<JsonObject>("PARTY", ReportColWidth.Fixed(170.dp)) { r, _ -> cellText(r.jStr("party_name"), maxLines = 2) },
        ReportColumn<JsonObject>("MOBILE", ReportColWidth.Fixed(110.dp)) { r, _ ->
            val mobile = r.jStr("mobile")
            if (mobile.isBlank()) cellText("No mobile", color = colors.danger) else cellText(mobile)
        },
        ReportColumn<JsonObject>("DUE TODAY", ReportColWidth.Fixed(110.dp), end) { r, _ -> cellText(hkMoney(r.jNum("due"))) },
        ReportColumn<JsonObject>("INVITATION", ReportColWidth.Fixed(120.dp)) { r, _ ->
            if (!r.jBool("invited")) {
                cellText("Not invited", color = colors.textOnScreenMuted)
            } else {
                val parts = buildList {
                    val sms = r.jInt("sms_count") ?: 0
                    if (sms > 0) add("SMS × $sms")
                    if (r.jStr("whatsapp_at").isNotBlank()) add(say("WhatsApp opened", "হোয়াটসঅ্যাপ খোলা হয়েছে"))
                }
                cellText(parts.joinToString("\n"), maxLines = 2)
            }
        },
        ReportColumn<JsonObject>("WHATSAPP", ReportColWidth.Fixed(84.dp)) { r, _ ->
            ReportTableCell.Slot {
                if (r.jStr("mobile").isNotBlank()) {
                    RowIconButton(
                        Icons.Filled.Chat,
                        "Open in WhatsApp",
                        tone = colors.success,
                        isLoading = whatsappBusy == r.jLong("coa4_id"),
                    ) { whatsapp(r) }
                }
            }
        },
    )

    AuthenticatedShell(title = "Halkhata Invitations", currentRoute = HalkhataMenu.ROUTE_HOME, navController = navController, onLogout = onLogout) {
        Box(Modifier.fillMaxSize()) {
            ReportTable(
                columns = columns,
                data = filtered,
                rowKey = { r, i -> r.jLong("coa4_id") ?: i.toLong() },
                noDataMessage = "Nobody owes at least the minimum due.",
                showTable = rows != null,
                reloading = loading && rows != null,
                above = {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        campaign?.let { c ->
                            Text(
                                listOf(c.jStr("title"), hkDay(c.jStr("event_date")), c.jStr("venue")).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textOnScreen,
                            )
                            Text(
                                say(
                                    "Everyone owing at least ${hkMoney(c.jNum("min_due"))} today. What each owes is frozen at the first invitation.",
                                    "আজ যাদের বাকি কমপক্ষে ${hkMoney(c.jNum("min_due"))}। প্রথম দাওয়াতের সময় কার কত বাকি ছিল তা সংরক্ষিত থাকে।",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textOnScreenMuted,
                            )
                        }
                        AppTextField(value = search, onValueChange = { search = it }, label = "Search name or mobile")
                        CheckLine("Only not yet invited", onlyNew) { onlyNew = !onlyNew }
                        CheckLine("Select all", allChosen) {
                            val ids = filtered.mapNotNull { it.jLong("coa4_id") }
                            selected = if (allChosen) selected - ids.toSet() else selected + ids
                        }
                        val p = progress
                        PrimaryButton(
                            text = if (p != null) {
                                say("Sending ${p.first} / ${p.second}...", "পাঠানো হচ্ছে ${p.first} / ${p.second}...")
                            } else {
                                say("Send SMS (${withMobile.size} · $totalParts parts)", "এসএমএস পাঠান (${withMobile.size} জন · $totalParts ভাগ)")
                            },
                            onClick = {
                                if (withMobile.isEmpty()) message = say("None of the chosen parties has a mobile number.", "বাছাই করা কারো মোবাইল নম্বর নেই।") else confirmSend = true
                            },
                            enabled = chosen.isNotEmpty() && p == null,
                            isLoading = p != null,
                            icon = Icons.AutoMirrored.Filled.Send,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (rows != null) {
                            Text(
                                say("${filtered.size} parties · ${chosen.size} chosen", "মোট ${filtered.size} জন · ${chosen.size} জন বাছাই করা"),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textOnScreenMuted,
                            )
                        }
                        when {
                            error != null && rows == null -> ReportError(error!!, { load() })
                            rows == null -> ReportLoading()
                        }
                    }
                },
            )
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }

    if (confirmSend) {
        AppAlertDialog(
            title = "Send SMS",
            message = say(
                "Send the halkhata SMS to ${withMobile.size} parties? That is about $totalParts SMS parts on your balance. " +
                    "${chosen.size - withMobile.size} chosen without a mobile number are skipped.",
                "${withMobile.size} জনকে হালখাতার এসএমএস পাঠাবেন? এতে আনুমানিক ${totalParts}টি এসএমএস ভাগ খরচ হবে। " +
                    "মোবাইল নম্বর নেই এমন ${chosen.size - withMobile.size} জন বাদ যাবে।",
            ),
            confirmText = "Send",
            onDismiss = { confirmSend = false },
            onConfirm = { confirmSend = false; sendSms() },
        )
    }
}

/** The invite answer's per-party results: a top-level array, or under `data`. */
private fun resultRows(body: JsonObject): List<JsonObject> = body.jRows().ifEmpty { body.jObjs("data") }

/** A checkbox with its label; the whole line toggles. */
@Composable
private fun CheckLine(label: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = { onToggle() })
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.appColors.textOnScreen)
    }
}

// ---- Report ---------------------------------------------------------------------

/** Halkhata Report: what each invited party owed then, paid in the window, and owes now (web HalkhataReport). */
@Composable
fun HalkhataReportScreen(navController: NavHostController, onLogout: () -> Unit, id: Long) {
    val context = LocalContext.current
    val api = remember { ServiceLocator.provideWebApi(context) }
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<JsonObject?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var expired by remember { mutableStateOf(false) }
    LogoutOnExpiry(expired, { expired = false }, onLogout)

    fun load() {
        loading = true
        scope.launch {
            when (val r = api.get("halkhata/$id/report")) {
                is Resource.Success -> { data = r.data.jPayload(); error = null }
                is Resource.Error -> { error = r.message; expired = r.isUnauthorized }
                Resource.Loading -> Unit
            }
            loading = false
        }
    }
    LaunchedEffect(id) { load() }

    val c = data?.jObj("campaign")
    val s = data?.jObj("summary")
    val rows = data?.jObjs("rows").orEmpty()
    val colors = MaterialTheme.appColors
    val end = TextAlign.End
    val columns = listOf(
        ReportColumn<JsonObject>("#", ReportColWidth.Fixed(36.dp), end) { _, i -> cellText("${i + 1}") },
        ReportColumn<JsonObject>("PARTY", ReportColWidth.Fixed(170.dp)) { r, _ ->
            if (r.jBool("settled")) cellText("${r.jStr("party_name")}\n${say("Settled", "শোধ")}", maxLines = 2, color = colors.success)
            else cellText(r.jStr("party_name"), maxLines = 2)
        },
        ReportColumn<JsonObject>("MOBILE", ReportColWidth.Fixed(110.dp)) { r, _ -> cellText(r.jStr("mobile")) },
        ReportColumn<JsonObject>("DUE WHEN INVITED", ReportColWidth.Fixed(120.dp), end) { r, _ -> cellText(hkMoney(r.jNum("due_at_invite"))) },
        ReportColumn<JsonObject>("COLLECTED", ReportColWidth.Fixed(110.dp), end) { r, _ -> cellText(hkMoney(r.jNum("collected"))) },
        ReportColumn<JsonObject>("DUE NOW", ReportColWidth.Fixed(110.dp), end) { r, _ -> cellText(hkMoney(r.jNum("due_now"))) },
        ReportColumn<JsonObject>("%", ReportColWidth.Fixed(60.dp), end) { r, _ -> cellText("${r.jStr("percent").ifBlank { "0" }}%") },
    )
    val footer = if (s != null && rows.isNotEmpty()) listOf(
        listOf(
            ReportFooterCell(cellText("Total", bold = true), colSpan = 3),
            ReportFooterCell(cellText(hkMoney(s.jNum("due_at_invite")), end, bold = true)),
            ReportFooterCell(cellText(hkMoney(s.jNum("collected")), end, bold = true)),
            ReportFooterCell(cellText(hkMoney(s.jNum("due_now")), end, bold = true)),
            ReportFooterCell(cellText("${s.jStr("percent").ifBlank { "0" }}%", end, bold = true)),
        ),
    ) else emptyList()

    AuthenticatedShell(title = "Halkhata Report", currentRoute = HalkhataMenu.ROUTE_HOME, navController = navController, onLogout = onLogout) {
        ReportTable(
            columns = columns,
            data = rows,
            footerRows = footer,
            rowKey = { r, i -> r.jLong("coa4_id") ?: i.toLong() },
            noDataMessage = "Nobody has been invited yet.",
            showTable = data != null,
            reloading = loading && data != null,
            above = {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    c?.let {
                        Text(
                            listOf(it.jStr("title"), hkDay(it.jStr("event_date"))).filter { t -> t.isNotBlank() }.joinToString(" · "),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textOnScreen,
                        )
                        Text(
                            say(
                                "Collection ${hkDay(it.jStr("collect_from"))} – ${hkDay(it.jStr("collect_to"))}",
                                "আদায় ${hkDay(it.jStr("collect_from"))} – ${hkDay(it.jStr("collect_to"))}",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textOnScreenMuted,
                        )
                    }
                    s?.let {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FigureCard("Invited", "${it.jInt("invited") ?: 0}", Modifier.weight(1f))
                            FigureCard("Paid / settled parties", "${it.jInt("paid_parties") ?: 0} / ${it.jInt("settled_parties") ?: 0}", Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FigureCard("Due when invited", hkMoney(it.jNum("due_at_invite")), Modifier.weight(1f))
                            FigureCard(
                                "Collected",
                                hkMoney(it.jNum("collected")),
                                Modifier.weight(1f),
                                working = "${it.jStr("percent").ifBlank { "0" }}%",
                                tone = colors.success,
                            )
                        }
                    }
                    when {
                        error != null && data == null -> ReportError(error!!, { load() })
                        data == null -> ReportLoading()
                    }
                }
            },
            below = {
                if (data != null) {
                    Text(
                        "Collected = received vouchers crediting the party inside the collection window. The % counts at most what each party owed when invited.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textOnScreenMuted,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            },
        )
    }
}
