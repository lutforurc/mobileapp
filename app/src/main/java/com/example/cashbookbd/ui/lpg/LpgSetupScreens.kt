package com.example.cashbookbd.ui.lpg

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PropaneTank
import androidx.compose.ui.graphics.Color
import com.example.cashbookbd.ui.components.IconBadge
import com.example.cashbookbd.ui.components.StatusChip
import com.example.cashbookbd.ui.components.StatusTone
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.example.cashbookbd.R
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jLong
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jRows
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.lpg.LpgMenu
import com.example.cashbookbd.navigation.WebMenuIds
import com.example.cashbookbd.ui.components.AddButton
import com.example.cashbookbd.ui.components.AppAlertDialog
import com.example.cashbookbd.ui.components.AppDialog
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.KpiTile
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.MenuListRow
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SectionHeading
import com.example.cashbookbd.ui.components.SectionMenuList
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.ReportError
import com.example.cashbookbd.ui.reports.ReportLoading
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.launch
import androidx.lifecycle.repeatOnLifecycle

// ---- Home ---------------------------------------------------------------------

/** The LPG Business section's menu, in the web sidebar's order and dividers. */
@Composable
fun LpgHomeScreen(navController: NavHostController, onLogout: () -> Unit) {
    val context = LocalContext.current
    val session by remember { ServiceLocator.provideSessionManager(context) }.state.collectAsStateWithLifecycle()
    val menuPrefs = remember { ServiceLocator.provideMenuPreferencesRepository(context) }
    val subPrefs by menuPrefs.subState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { menuPrefs.refreshSub() }
    val items = WebMenuIds.arrange("lpg", LpgMenu.visible(session.permissions), subPrefs) { it.key }
    val ui = remember { LpgUiState() }

    LpgShell(stringResource(R.string.lpg_title), navController, onLogout, ui) {
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.lpg_no_access), color = MaterialTheme.appColors.textOnScreenMuted, textAlign = TextAlign.Center)
            }
            return@LpgShell
        }
        SectionMenuList(menuId = "lpg", items = items, keyOf = { it.key }, arranged = WebMenuIds.isArranged("lpg", subPrefs)) { item ->
            MenuListRow(title = item.title, onClick = { navController.navigate(item.route) })
        }
    }
}

// ---- Dashboard ----------------------------------------------------------------

/** The last figures per branch, so coming back shows them at once (web cbbf14a1). */
private var lastDashboard: Pair<Long?, JsonObject>? = null

/**
 * LPG Dashboard (GET lpg/dashboard): today / this month, stock and owed tiles,
 * low stock and five charts. Live: re-fetched every 30 seconds while the screen
 * is in view, quietly -- a failed refresh keeps the last figures (web 7c40a13e).
 */
@Composable
fun LpgDashboardScreen(navController: NavHostController, onLogout: () -> Unit) {
    val api = rememberWebApi()
    val ui = remember { LpgUiState() }
    val context = LocalContext.current
    val branchId = remember { ServiceLocator.provideSessionManager(context) }.state.collectAsStateWithLifecycle().value.settings?.branchId
    var data by remember { mutableStateOf(lastDashboard?.takeIf { it.first == branchId }?.second) }
    var error by remember { mutableStateOf<String?>(null) }
    var updatedAt by remember { mutableStateOf<String?>(null) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(branchId) {
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            while (true) {
                when (val r = api.get("lpg/dashboard")) {
                    is Resource.Success -> {
                        val fresh = r.data.jPayload()
                        lastDashboard = branchId to fresh
                        data = fresh
                        error = null
                        updatedAt = java.text.SimpleDateFormat("hh:mm:ss a", java.util.Locale.US).format(java.util.Date())
                    }
                    // Only the first load reports a failure; a quiet refresh keeps what is shown.
                    is Resource.Error -> { if (data == null) error = r.message; ui.expired = r.isUnauthorized }
                    Resource.Loading -> Unit
                }
                kotlinx.coroutines.delay(30_000)
            }
        }
    }
    LpgShell(stringResource(R.string.lpg_dash_title), navController, onLogout, ui, LpgMenu.ROUTE_DASHBOARD) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val d = data
            when {
                d == null && error != null -> ReportError(error!!)
                d == null -> ReportLoading()
                else -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(d.jStr("date"), color = MaterialTheme.appColors.textOnScreenMuted, modifier = Modifier.weight(1f))
                        updatedAt?.let { t ->
                            Box(Modifier.size(8.dp).background(MaterialTheme.appColors.success, CircleShape))
                            Text(" " + stringResource(R.string.lpg_live), color = MaterialTheme.appColors.success, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                            Text(" · " + stringResource(R.string.lpg_updated_at, com.example.cashbookbd.core.LocalDigits.of(t)), color = MaterialTheme.appColors.textOnScreenMuted, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    listOf(R.string.lpg_today to d.jObj("today"), R.string.lpg_this_month to d.jObj("month")).forEach { (title, p) ->
                        SectionHeading(stringResource(title))
                        TileRow(
                            stringResource(R.string.lpg_vouchers) to lpgQty(p?.jNum("vouchers") ?: 0.0),
                            stringResource(R.string.lpg_cylinders_sold) to lpgQty(p?.jNum("cylinders") ?: 0.0),
                        )
                        TileRow(
                            stringResource(R.string.lpg_gas) to lpgMoney(p?.jNum("gas") ?: 0.0),
                            stringResource(R.string.lpg_cylinder) to lpgMoney(p?.jNum("cylinder") ?: 0.0),
                        )
                        TileRow(
                            stringResource(R.string.lpg_exchange_charge) to lpgMoney(p?.jNum("charge") ?: 0.0),
                            stringResource(R.string.lpg_total) to lpgMoney(p?.jNum("total") ?: 0.0),
                        )
                    }
                    SectionHeading(stringResource(R.string.lpg_cylinders_heading))
                    TileRow(
                        stringResource(R.string.lpg_full_stock) to lpgQty(d.jNum("full_stock")),
                        stringResource(R.string.lpg_empty_stock) to lpgQty(d.jNum("empty_stock")),
                    )
                    TileRow(
                        stringResource(R.string.lpg_other_brand_empties) to lpgQty(d.jNum("other_brand_empties")),
                        stringResource(R.string.lpg_at_customers) to lpgQty(d.jNum("at_customers")),
                    )
                    TileRow(stringResource(R.string.lpg_at_company) to lpgQty(d.jNum("at_company")))
                    val low = d.jObjs("low_stock")
                    if (low.isNotEmpty()) LowStockCard(low)
                    d.jObj("charts")?.let { LpgDashboardCharts(it) }
                }
            }
        }
    }
}

/** The Running low summary: how many, how many are out; a tap opens the full list. */
@Composable
private fun LowStockCard(low: List<JsonObject>) {
    val c = MaterialTheme.appColors
    var open by remember { mutableStateOf(false) }
    val out = low.count { it.jNum("full") <= 0 }
    Card(Modifier.fillMaxWidth().clickable { open = true }) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(40.dp).background(c.dangerTint, CircleShape), contentAlignment = Alignment.Center) {
                Text("!", color = c.danger, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.lpg_low_stock), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.lpg_low_count, low.size), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (out > 0) LowPill(stringResource(R.string.lpg_out_of_stock) + ": $out", c.danger, c.dangerTint)
                    if (low.size > out) LowPill(stringResource(R.string.lpg_low) + ": ${low.size - out}", c.warning, c.warningTint)
                }
            }
            Text(stringResource(R.string.lpg_view_list) + " ›", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
    }
    if (open) LowStockDialog(low) { open = false }
}

@Composable
private fun LowPill(text: String, ink: androidx.compose.ui.graphics.Color, fill: androidx.compose.ui.graphics.Color) {
    Text(text, color = ink, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.background(fill, RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 2.dp))
}

/** The full low list: by brand, low-but-not-zero first, then out of stock; a search box on top. */
@Composable
private fun LowStockDialog(low: List<JsonObject>, onClose: () -> Unit) {
    val c = MaterialTheme.appColors
    var search by remember { mutableStateOf("") }
    val groups = low
        .filter { r -> lpgWordsMatch("${r.jStr("brand_name")} ${r.jStr("size_name")}", search) }
        .sortedWith(compareBy<JsonObject>({ it.jNum("full") <= 0 }, { it.jStr("brand_name") }, { it.jStr("size_name").filter { ch -> ch.isDigit() || ch == '.' }.toDoubleOrNull() ?: 0.0 }))
        .groupBy { it.jStr("brand_name").ifBlank { "-" } }
    AppDialog(
        title = stringResource(R.string.lpg_low_stock),
        confirmText = stringResource(R.string.common_close),
        onConfirm = onClose,
        onDismiss = onClose,
        showDismiss = false,
    ) {
        Column(Modifier.heightIn(max = 480.dp)) {
            AppTextField(search, { search = it }, stringResource(R.string.lpg_search_cylinder), Modifier.fillMaxWidth())
            Column(Modifier.padding(top = 8.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (groups.isEmpty()) Text(stringResource(R.string.lpg_no_match), color = MaterialTheme.colorScheme.onSurfaceVariant)
                groups.forEach { (brand, rows) ->
                    Column(Modifier.fillMaxWidth().border(1.dp, c.cardBorder, RoundedCornerShape(10.dp))) {
                        Row(Modifier.fillMaxWidth().background(c.cardMuted, RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(brand, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("${rows.size}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                        }
                        rows.forEachIndexed { i, r ->
                            val isOut = r.jNum("full") <= 0
                            Row(
                                Modifier.fillMaxWidth().background(if (i % 2 == 1) c.cardMuted.copy(alpha = 0.4f) else androidx.compose.ui.graphics.Color.Transparent).padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(r.jStr("size_name"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.border(1.dp, c.cardBorder, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 2.dp))
                                Text(stringResource(R.string.lpg_alert_at, lpgQty(r.jNum("low_stock_at").takeIf { it > 0 } ?: 5.0)),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                                LowPill(lpgQty(r.jNum("full"), dash = false) + " " + stringResource(R.string.lpg_full), if (isOut) c.danger else c.warning, if (isOut) c.dangerTint else c.warningTint)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TileRow(vararg tiles: Pair<String, String>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        tiles.forEach { (label, value) -> Card(Modifier.weight(1f)) { KpiTile(label, value) } }
        if (tiles.size == 1) Box(Modifier.weight(1f))
    }
}

@Composable
internal fun rememberWebApi() = LocalContext.current.let { c -> remember { ServiceLocator.provideWebApi(c) } }

// ---- Cylinders ----------------------------------------------------------------

/** Cylinders (GET/POST lpg/cylinders): brand × size with its four prices. */
@Composable
fun LpgCylindersScreen(navController: NavHostController, onLogout: () -> Unit) {
    val api = rememberWebApi()
    val scope = rememberCoroutineScope()
    val ui = remember { LpgUiState() }
    var rows by remember { mutableStateOf<List<LpgCyl>?>(null) }
    var editing by remember { mutableStateOf<LpgCyl?>(null) }
    var adding by remember { mutableStateOf(false) }
    // About 110 rows once the default set is in: search and an on/off filter.
    var search by remember { mutableStateOf("") }
    var show by remember { mutableStateOf("all") }
    var sizeFilter by remember { mutableStateOf("") }
    var brandFilter by remember { mutableStateOf("") }
    var askSeed by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<LpgCyl?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun load() = scope.launch {
        when (val r = api.get("lpg/cylinders")) {
            is Resource.Success -> rows = r.data.jRows().map { it.toLpgCyl() }
            is Resource.Error -> { ui.fail(r); rows = rows ?: emptyList() }
            Resource.Loading -> Unit
        }
    }
    LaunchedEffect(Unit) { load() }
    val savedText = stringResource(R.string.lpg_saved)
    val seedDoneFmt = stringResource(R.string.lpg_cyl_add_defaults_done)
    val deletedText = stringResource(R.string.lpg_cyl_deleted)
    val showOptions = listOf(
        SelectorOption("all", stringResource(R.string.lpg_all)),
        SelectorOption("on", stringResource(R.string.lpg_cyl_show_on)),
        SelectorOption("off", stringResource(R.string.lpg_cyl_show_off)),
    )

    LpgShell(stringResource(R.string.lpg_cyl_title), navController, onLogout, ui) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AddButton(stringResource(R.string.lpg_cyl_add), onClick = { adding = true }, modifier = Modifier.fillMaxWidth())
            LinkButton(text = stringResource(R.string.lpg_cyl_add_defaults), onClick = { askSeed = true })
            AppTextField(search, { search = it }, stringResource(R.string.lpg_search), caption = stringResource(R.string.lpg_cyl_search_hint))
            AppSelectDropdown(stringResource(R.string.lpg_cyl_show), showOptions, showOptions.first { it.id == show }, { show = it.id })
            val all = rows
            // Sizes present in the list, smallest first ("5.5 Kg" before "12 Kg").
            val sizeOptions = listOf(SelectorOption("", stringResource(R.string.lpg_cyl_all_sizes))) +
                (all ?: emptyList()).map { it.size }.filter { it.isNotBlank() }.distinct()
                    .sortedWith(compareBy<String> { it.trim().split(" ").first().toDoubleOrNull() ?: 0.0 }.thenBy { it })
                    .map { SelectorOption(it, it) }
            val brandOptions = listOf(SelectorOption("", stringResource(R.string.lpg_cyl_all_brands))) +
                (all ?: emptyList()).map { it.brand }.filter { it.isNotBlank() }.distinct().sorted().map { SelectorOption(it, it) }
            AppSelectDropdown(stringResource(R.string.lpg_cyl_brand_filter), brandOptions, brandOptions.firstOrNull { it.id == brandFilter } ?: brandOptions.first(), { brandFilter = it.id })
            AppSelectDropdown(stringResource(R.string.lpg_cyl_size_filter), sizeOptions, sizeOptions.firstOrNull { it.id == sizeFilter } ?: sizeOptions.first(), { sizeFilter = it.id })
            val list = all?.filter { c ->
                (show == "all" || (show == "on") == c.active) &&
                    (sizeFilter.isEmpty() || c.size == sizeFilter) &&
                    (brandFilter.isEmpty() || c.brand == brandFilter) &&
                    lpgWordsMatch(c.searchText, search)
            }
            if (all != null && all.isNotEmpty()) {
                Text(stringResource(R.string.lpg_cyl_count, list?.size ?: 0, all.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textOnScreenMuted)
            }
            when {
                list == null -> ReportLoading()
                all.isNullOrEmpty() -> Text(stringResource(R.string.lpg_cyl_none), color = MaterialTheme.appColors.textOnScreenMuted)
                else -> list.forEach { c ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(c.name, fontWeight = FontWeight.SemiBold)
                                    if (c.bangla.isNotBlank()) Text(c.bangla, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textOnScreenMuted)
                                }
                                Text(
                                    stringResource(if (c.active) R.string.lpg_active else R.string.lpg_inactive) +
                                        if (!c.sellsGas) " · " + stringResource(R.string.lpg_empties_only) else "",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.appColors.textOnScreenMuted,
                                )
                            }
                            Text(
                                stringResource(R.string.lpg_prices_line, lpgMoney(c.gasPurchase), lpgMoney(c.gasSale), lpgMoney(c.cylCost), lpgMoney(c.cylSale)),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(stringResource(R.string.lpg_stock_line, lpgQty(c.full, dash = false), lpgQty(c.empty, dash = false)), style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                LinkButton(text = stringResource(R.string.lpg_edit), onClick = { editing = c })
                                LinkButton(
                                    text = stringResource(if (c.active) R.string.lpg_deactivate else R.string.lpg_activate),
                                    onClick = {
                                        scope.launch {
                                            val body = JsonObject().apply { addProperty("status", if (c.active) 0 else 1) }
                                            when (val r = api.post("lpg/cylinders/${c.id}/status", body)) {
                                                is Resource.Success -> { ui.message = savedText; load() }
                                                is Resource.Error -> ui.fail(r)
                                                Resource.Loading -> Unit
                                            }
                                        }
                                    },
                                )
                                LinkButton(text = stringResource(R.string.lpg_cyl_delete), onClick = { toDelete = c })
                            }
                        }
                    }
                }
            }
        }
    }
    if (askSeed) {
        AppAlertDialog(
            title = stringResource(R.string.lpg_cyl_add_defaults_title),
            message = stringResource(R.string.lpg_cyl_add_defaults_msg),
            confirmText = stringResource(R.string.lpg_cyl_add_defaults),
            isLoading = busy,
            onDismiss = { askSeed = false },
            onConfirm = {
                busy = true
                scope.launch {
                    when (val r = api.post("lpg/cylinders/seed-defaults")) {
                        is Resource.Success -> {
                            val p = r.data.jPayload()
                            ui.message = String.format(seedDoneFmt, p.jNum("added").toInt(), p.jNum("skipped").toInt())
                            load()
                        }
                        is Resource.Error -> ui.fail(r)
                        Resource.Loading -> Unit
                    }
                    busy = false
                    askSeed = false
                }
            },
        )
    }
    toDelete?.let { c ->
        AppAlertDialog(
            title = stringResource(R.string.lpg_cyl_delete_title),
            message = stringResource(R.string.lpg_cyl_delete_msg, c.name),
            confirmText = stringResource(R.string.lpg_cyl_delete),
            destructive = true,
            isLoading = busy,
            onDismiss = { toDelete = null },
            onConfirm = {
                busy = true
                scope.launch {
                    when (val r = api.post("lpg/cylinders/${c.id}/delete")) {
                        is Resource.Success -> { ui.message = deletedText; load() }
                        is Resource.Error -> ui.fail(r)
                        Resource.Loading -> Unit
                    }
                    busy = false
                    toDelete = null
                }
            },
        )
    }
    if (adding || editing != null) {
        CylinderDialog(
            existing = editing,
            onDismiss = { adding = false; editing = null },
            onSaved = { adding = false; editing = null; ui.message = savedText; load() },
            onError = { ui.message = it },
        )
    }
}

@Composable
private fun CylinderDialog(existing: LpgCyl?, onDismiss: () -> Unit, onSaved: () -> Unit, onError: (String) -> Unit) {
    val api = rememberWebApi()
    val scope = rememberCoroutineScope()
    var brands by remember { mutableStateOf<List<SelectorOption>>(emptyList()) }
    var sizes by remember { mutableStateOf<List<SelectorOption>>(emptyList()) }
    var brand by remember { mutableStateOf<SelectorOption?>(null) }
    var size by remember { mutableStateOf<SelectorOption?>(null) }
    var brandName by remember { mutableStateOf("") }
    var sizeName by remember { mutableStateOf("") }
    var gasBuy by remember { mutableStateOf(existing?.gasPurchase?.let(::numText).orEmpty()) }
    var gasSell by remember { mutableStateOf(existing?.gasSale?.let(::numText).orEmpty()) }
    var cylCost by remember { mutableStateOf(existing?.cylCost?.let(::numText).orEmpty()) }
    var cylSell by remember { mutableStateOf(existing?.cylSale?.let(::numText).orEmpty()) }
    var sellsGas by remember { mutableStateOf(existing?.sellsGas ?: true) }
    var lowAt by remember { mutableStateOf(existing?.lowStockAt?.takeIf { it > 0 }?.let(::numText).orEmpty()) }
    // null = not typed yet: the brand's Bangla name + the size in Bangla.
    var bangla by remember { mutableStateOf(existing?.bangla) }
    var brandLocal by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var saving by remember { mutableStateOf(false) }
    val newBrand = SelectorOption("new", stringResource(R.string.lpg_new_brand))
    val newSize = SelectorOption("new", stringResource(R.string.lpg_new_size))
    val needBrand = stringResource(R.string.lpg_need_brand)
    val needSize = stringResource(R.string.lpg_need_size)
    // Brand without a Bangla name: left blank, the server fills its default.
    val sizeText = if (size?.id == "new") sizeName else size?.label.orEmpty()
    val autoBangla = brand?.id?.let { brandLocal[it] }.orEmpty().let { b -> if (b.isNotBlank() && sizeText.isNotBlank()) "$b ${lpgSizeBangla(sizeText)}" else "" }
    val banglaValue = bangla ?: autoBangla

    LaunchedEffect(Unit) {
        if (existing != null) return@LaunchedEffect
        (api.get("lpg/brands") as? Resource.Success)?.let { r ->
            val rows = r.data.jRows()
            brands = rows.map { SelectorOption(it.jStr("id"), it.jStr("name")) }
            brandLocal = rows.associate { it.jStr("id") to it.jStr("name_local") }
        }
        (api.get("lpg/sizes") as? Resource.Success)?.let { r -> sizes = r.data.jRows().map { SelectorOption(it.jStr("id"), it.jStr("name")) } }
    }

    val save: () -> Unit = save@{
        val body = JsonObject()
        if (existing == null) {
            when {
                brand == null || (brand?.id == "new" && brandName.isBlank()) -> { onError(needBrand); return@save }
                brand?.id == "new" -> body.addProperty("brand_name", brandName.trim())
                else -> body.addProperty("manufacture_id", brand!!.id.toLong())
            }
            when {
                size == null || (size?.id == "new" && sizeName.isBlank()) -> { onError(needSize); return@save }
                size?.id == "new" -> body.addProperty("size_name", sizeName.trim())
                else -> body.addProperty("pack_size_id", size!!.id.toLong())
            }
        }
        body.addProperty("gas_purchase_price", gasBuy.num())
        body.addProperty("gas_sale_price", gasSell.num())
        body.addProperty("cylinder_cost", cylCost.num())
        body.addProperty("cylinder_sale_price", cylSell.num())
        body.addProperty("sells_gas", if (sellsGas) 1 else 0)
        body.addProperty("bangla_name", banglaValue.trim())
        // Saved into the Full item's reorder level; blank = the default of 5.
        body.addProperty("low_stock_at", lowAt.num().toLong().coerceAtLeast(0))
        saving = true
        scope.launch {
            when (val r = api.post(if (existing == null) "lpg/cylinders" else "lpg/cylinders/${existing.id}", body)) {
                is Resource.Success -> onSaved()
                is Resource.Error -> onError(r.message)
                Resource.Loading -> Unit
            }
            saving = false
        }
    }

    AppDialog(
        title = if (existing == null) stringResource(R.string.lpg_cyl_add_title) else stringResource(R.string.lpg_cyl_edit_title) + ": " + existing.name,
        confirmText = stringResource(R.string.lpg_save),
        onConfirm = save,
        onDismiss = onDismiss,
        dismissText = stringResource(R.string.lpg_cancel),
        isLoading = saving,
        dismissOnOutside = false,
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (existing == null) {
                AppSelectDropdown(stringResource(R.string.lpg_brand), brands + newBrand, brand, { brand = it }, placeholder = stringResource(R.string.lpg_pick_brand))
                if (brand?.id == "new") AppTextField(brandName, { brandName = it }, stringResource(R.string.lpg_brand_name))
                AppSelectDropdown(stringResource(R.string.lpg_size), sizes + newSize, size, { size = it }, placeholder = stringResource(R.string.lpg_pick_size))
                if (size?.id == "new") AppTextField(sizeName, { sizeName = it }, stringResource(R.string.lpg_size_name))
            }
            AppTextField(banglaValue, { bangla = it }, stringResource(R.string.lpg_bangla_name), caption = stringResource(R.string.lpg_bangla_name_hint))
            LpgNumField(gasBuy, { gasBuy = it }, stringResource(R.string.lpg_gas_purchase_price))
            LpgNumField(gasSell, { gasSell = it }, stringResource(R.string.lpg_gas_sale_price))
            LpgNumField(cylCost, { cylCost = it }, stringResource(R.string.lpg_cylinder_cost))
            LpgNumField(cylSell, { cylSell = it }, stringResource(R.string.lpg_cylinder_sale_price))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.lpg_sells_gas), modifier = Modifier.weight(1f))
                Switch(checked = sellsGas, onCheckedChange = { sellsGas = it })
            }
            Text(stringResource(R.string.lpg_sells_gas_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textOnScreenMuted)
            LpgNumField(lowAt, { lowAt = it }, stringResource(R.string.lpg_low_stock_at))
            Text(stringResource(R.string.lpg_low_stock_at_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textOnScreenMuted)
        }
    }
}

// ---- Exchange Settings ----------------------------------------------------------

private class RuleRow(val id: Long, val name: String, val sellsGas: Boolean, accept: Boolean, charge: String) {
    var accept by mutableStateOf(accept)
    var charge by mutableStateOf(charge)
}

/** Exchange Settings (GET/POST lpg/exchange-rules): which other brand's empty a refill takes, and its charge. */
@Composable
fun LpgExchangeSettingsScreen(navController: NavHostController, onLogout: () -> Unit) {
    val api = rememberWebApi()
    val scope = rememberCoroutineScope()
    val ui = remember { LpgUiState() }
    val rows = remember { mutableStateListOf<RuleRow>() }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    val savedText = stringResource(R.string.lpg_saved)

    fun fill(list: List<JsonObject>) {
        rows.clear()
        rows += list.map {
            RuleRow(
                it.jLong("lpg_cylinder_id") ?: 0L, "${it.jStr("brand_name")} ${it.jStr("size_name")}",
                it.jBool("sells_gas"), it.jBool("accept"), numText(it.jNum("charge")).takeIf { c -> c != "0" }.orEmpty(),
            )
        }
    }
    LaunchedEffect(Unit) {
        when (val r = api.get("lpg/exchange-rules")) {
            is Resource.Success -> fill(r.data.jRows())
            is Resource.Error -> ui.fail(r)
            Resource.Loading -> Unit
        }
        loading = false
    }

    LpgShell(stringResource(R.string.lpg_exchange_title), navController, onLogout, ui) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.lpg_exchange_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textOnScreenMuted)
            if (loading) ReportLoading()
            rows.forEach { row ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(row.name, fontWeight = FontWeight.SemiBold)
                                if (!row.sellsGas) Text(stringResource(R.string.lpg_empties_only), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textOnScreenMuted)
                            }
                            Text(stringResource(R.string.lpg_accept), style = MaterialTheme.typography.labelMedium)
                            Switch(checked = row.accept, onCheckedChange = { row.accept = it }, modifier = Modifier.padding(start = 8.dp))
                        }
                        if (row.accept) LpgNumField(row.charge, { row.charge = it }, stringResource(R.string.lpg_charge), end = true)
                    }
                }
            }
            PrimaryButton(
                text = stringResource(R.string.lpg_save),
                isLoading = saving,
                enabled = !saving && !loading && rows.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    saving = true
                    scope.launch {
                        val body = JsonObject().apply {
                            add("rules", JsonArray().apply {
                                rows.forEach { r ->
                                    add(JsonObject().apply {
                                        addProperty("lpg_cylinder_id", r.id)
                                        addProperty("accept", if (r.accept) 1 else 0)
                                        addProperty("charge", r.charge.num())
                                    })
                                }
                            })
                        }
                        when (val r = api.post("lpg/exchange-rules", body)) {
                            is Resource.Success -> { fill(r.data.jRows()); ui.message = savedText }
                            is Resource.Error -> ui.fail(r)
                            Resource.Loading -> Unit
                        }
                        saving = false
                    }
                },
            )
        }
    }
}

// ---- Opening Stock ------------------------------------------------------------

/** A field under a bar of its own colour, one share of the row: which box is which, at a glance. */
@Composable
private fun RowScope.ToneField(tone: Color, field: @Composable () -> Unit) {
    Column(Modifier.weight(1f)) {
        Box(Modifier.fillMaxWidth().height(3.dp).background(tone))
        field()
    }
}

private class OpeningRow(val id: Long, val name: String, val fullRate: Double, val emptyRate: Double, val fullStock: Double, val emptyStock: Double, full: String, empty: String, damaged: String) {
    var full by mutableStateOf(full)
    var empty by mutableStateOf(empty)
    var damaged by mutableStateOf(damaged)
}

/** Opening Stock (GET/POST lpg/opening-stock): full / empty / damaged on the first day. */
@Composable
fun LpgOpeningStockScreen(navController: NavHostController, onLogout: () -> Unit) {
    val api = rememberWebApi()
    val scope = rememberCoroutineScope()
    val ui = remember { LpgUiState() }
    val rows = remember { mutableStateListOf<OpeningRow>() }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    val savedText = stringResource(R.string.lpg_saved)

    fun blank(v: Double) = if (v == 0.0) "" else numText(v)
    fun fill(list: List<JsonObject>) {
        rows.clear()
        rows += list.map {
            OpeningRow(
                it.jLong("lpg_cylinder_id") ?: 0L, "${it.jStr("brand_name")} ${it.jStr("size_name")}",
                it.jNum("full_rate"), it.jNum("empty_rate"),
                it.jNum("full_stock"), it.jNum("empty_stock"),
                blank(it.jNum("full_opening")), blank(it.jNum("empty_opening")), blank(it.jNum("damaged_opening")),
            )
        }
    }
    LaunchedEffect(Unit) {
        when (val r = api.get("lpg/opening-stock")) {
            is Resource.Success -> fill(r.data.jRows())
            is Resource.Error -> ui.fail(r)
            Resource.Loading -> Unit
        }
        loading = false
    }

    LpgShell(stringResource(R.string.lpg_opening_title), navController, onLogout, ui) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.lpg_opening_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textOnScreenMuted)
            if (loading) ReportLoading()
            rows.forEach { row ->
                // One cylinder: its mark and value, what is in stock now as chips,
                // then the three opening boxes, each under its own colour --
                // full green, empty orange, damaged red (owner, 2026-12-07).
                val colors = MaterialTheme.appColors
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(icon = Icons.Rounded.PropaneTank, color = colors.action, size = 36.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(row.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = colors.text)
                                Text(
                                    stringResource(R.string.lpg_opening_rates, lpgMoney(row.fullRate), lpgMoney(row.emptyRate)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textMuted,
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusChip("${stringResource(R.string.lpg_full)} ${lpgQty(row.fullStock)}", tone = StatusTone.Success, compact = true)
                            StatusChip("${stringResource(R.string.lpg_empty)} ${lpgQty(row.emptyStock)}", tone = StatusTone.Warning, compact = true)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ToneField(colors.success) { LpgNumField(row.full, { row.full = it }, stringResource(R.string.lpg_full), Modifier.fillMaxWidth(), end = true) }
                            ToneField(colors.warning) { LpgNumField(row.empty, { row.empty = it }, stringResource(R.string.lpg_empty), Modifier.fillMaxWidth(), end = true) }
                            ToneField(colors.danger) { LpgNumField(row.damaged, { row.damaged = it }, stringResource(R.string.lpg_damaged), Modifier.fillMaxWidth(), end = true) }
                        }
                    }
                }
            }
            PrimaryButton(
                text = stringResource(R.string.lpg_save),
                isLoading = saving,
                enabled = !saving && !loading && rows.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    saving = true
                    scope.launch {
                        val body = JsonObject().apply {
                            add("rows", JsonArray().apply {
                                rows.forEach { r ->
                                    add(JsonObject().apply {
                                        addProperty("lpg_cylinder_id", r.id)
                                        addProperty("full_qty", r.full.num())
                                        addProperty("empty_qty", r.empty.num())
                                        addProperty("damaged_qty", r.damaged.num())
                                    })
                                }
                            })
                        }
                        when (val r = api.post("lpg/opening-stock", body)) {
                            is Resource.Success -> { fill(r.data.jRows()); ui.message = savedText }
                            is Resource.Error -> ui.fail(r)
                            Resource.Loading -> Unit
                        }
                        saving = false
                    }
                },
            )
        }
    }
}

// ---- Owed Opening -------------------------------------------------------------

/** Owed Opening (GET/POST lpg/owed-opening): cylinders owed on the first day, per party and size. */
@Composable
fun LpgOwedOpeningScreen(navController: NavHostController, onLogout: () -> Unit) {
    val api = rememberWebApi()
    val scope = rememberCoroutineScope()
    val ui = remember { LpgUiState() }
    var cylinders by remember { mutableStateOf<List<LpgCyl>>(emptyList()) }
    var list by remember { mutableStateOf<List<JsonObject>?>(null) }
    var editId by remember { mutableStateOf<Long?>(null) }
    var party by remember { mutableStateOf<LedgerDropdownItem?>(null) }
    var cyl by remember { mutableStateOf<Long?>(null) }
    var qty by remember { mutableStateOf("") }
    var weOwe by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    val savedText = stringResource(R.string.lpg_saved)
    val needParty = stringResource(R.string.lpg_need_party)
    val needCyl = stringResource(R.string.lpg_need_cylinder)
    val needQty = stringResource(R.string.lpg_need_qty)

    fun reset() { editId = null; party = null; cyl = null; qty = ""; weOwe = false; note = "" }
    fun load() = scope.launch {
        when (val r = api.get("lpg/owed-opening")) {
            is Resource.Success -> list = r.data.jRows()
            is Resource.Error -> { ui.fail(r); list = list ?: emptyList() }
            Resource.Loading -> Unit
        }
    }
    LaunchedEffect(Unit) {
        when (val r = api.get("lpg/cylinders")) {
            is Resource.Success -> cylinders = r.data.jRows().map { it.toLpgCyl() }
            is Resource.Error -> ui.fail(r)
            Resource.Loading -> Unit
        }
        load()
    }

    val save: () -> Unit = save@{
        if (party == null) { ui.message = needParty; return@save }
        if (cyl == null) { ui.message = needCyl; return@save }
        if (qty.num() <= 0) { ui.message = needQty; return@save }
        saving = true
        scope.launch {
            val body = JsonObject().apply {
                editId?.let { addProperty("id", it) }
                addProperty("party_id", party!!.id)
                addProperty("lpg_cylinder_id", cyl)
                addProperty("qty", qty.num())
                addProperty("direction", if (weOwe) "we_owe" else "party_owes")
                if (note.isNotBlank()) addProperty("note", note.trim())
            }
            when (val r = api.post("lpg/owed-opening", body)) {
                is Resource.Success -> { ui.message = savedText; reset(); load() }
                is Resource.Error -> ui.fail(r)
                Resource.Loading -> Unit
            }
            saving = false
        }
    }

    LpgShell(stringResource(R.string.lpg_owed_title), navController, onLogout, ui) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.lpg_owed_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textOnScreenMuted)
            LpgPartyPicker(party, { party = it }, stringResource(R.string.lpg_party))
            LpgCylPicker(cylinders, cyl, { cyl = it }, stringResource(R.string.lpg_cylinder), withStock = false)
            LpgNumField(qty, { qty = it }, stringResource(R.string.lpg_qty))
            val owes = SelectorOption("party_owes", stringResource(R.string.lpg_party_owes))
            val owe = SelectorOption("we_owe", stringResource(R.string.lpg_we_owe))
            AppSelectDropdown(stringResource(R.string.lpg_direction), listOf(owes, owe), if (weOwe) owe else owes, { weOwe = it.id == "we_owe" })
            AppTextField(note, { note = it }, stringResource(R.string.lpg_note))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(text = stringResource(R.string.lpg_save), onClick = save, isLoading = saving, enabled = !saving, modifier = Modifier.weight(1f))
                if (editId != null) LinkButton(text = stringResource(R.string.lpg_new_entry), onClick = { reset() })
            }
            SectionHeading(stringResource(R.string.lpg_owed_saved_list))
            val rows = list
            when {
                rows == null -> ReportLoading()
                rows.isEmpty() -> Text(stringResource(R.string.lpg_none), color = MaterialTheme.appColors.textOnScreenMuted)
                else -> rows.forEach { r ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(r.jStr("party_name"), fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${r.jStr("brand_name")} ${r.jStr("size_name")} · ${lpgQty(r.jNum("qty"))} · " +
                                        stringResource(if (r.jStr("direction") == "we_owe") R.string.lpg_we_owe else R.string.lpg_party_owes),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Text("${r.jStr("vr_no")}  ${r.jStr("vr_date")}  ${r.jStr("note")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textOnScreenMuted)
                            }
                            LinkButton(text = stringResource(R.string.lpg_edit), onClick = {
                                editId = r.jLong("id")
                                party = r.lpgParty("party_id", "party_name")
                                cyl = r.jLong("lpg_cylinder_id")
                                qty = numText(r.jNum("qty"))
                                weOwe = r.jStr("direction") == "we_owe"
                                note = r.jStr("note")
                            })
                        }
                    }
                }
            }
        }
    }
}
