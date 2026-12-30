package com.example.cashbookbd.ui.zakat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.LocalDigits
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.ui.components.AppDateField
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.FilterChip
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.SnackbarHost
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.LogoutOnExpiry
import com.example.cashbookbd.ui.reports.ReportError
import com.example.cashbookbd.ui.reports.ReportLoading
import com.example.cashbookbd.ui.reports.SnackOnMessage
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.zakat.ZakatMenu
import com.google.gson.JsonObject
import kotlinx.coroutines.launch

private fun say(en: String, bn: String): String = if (LocalDigits.isBangla) bn else en

private fun money(value: Double): String = AmountFormat.format(value)

/** A price as typed: blank when none is saved. */
private fun priceText(value: Double): String =
    if (value <= 0) "" else if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()

private fun bhoriText(gold: Boolean): String = ZakatMenu.nisabBhori(gold).toString()

/**
 * Zakat Calculation (web ZakatReport): the business's zakatable wealth on a
 * date, read off the Balance Sheet. Every group can be ticked in or out, stock
 * can be put at market value, and the nisab is worked from the gold or silver
 * price typed. The ticks, the basis and the prices are saved for the branch.
 */
@Composable
fun ZakatScreen(navController: NavHostController, onLogout: () -> Unit) {
    val context = LocalContext.current
    val api = remember { ServiceLocator.provideWebApi(context) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var date by remember { mutableStateOf<SimpleDate?>(SimpleDate.today()) }
    var groups by remember { mutableStateOf<List<ZakatMenu.Group>?>(null) }
    var included by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var marketValue by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var gold by remember { mutableStateOf(false) }
    var goldPrice by remember { mutableStateOf("") }
    var silverPrice by remember { mutableStateOf("") }
    var asOn by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var expired by remember { mutableStateOf(false) }
    LogoutOnExpiry(expired, { expired = false }, onLogout)
    SnackOnMessage(message, snackbar) { message = null }

    fun load() {
        val d = date ?: return
        loading = true
        scope.launch {
            when (val r = api.get("zakat/report", mapOf("date" to d.toDisplay()))) {
                is Resource.Success -> {
                    val data = r.data.jPayload()
                    val list = data.jObjs("groups").map { g -> g.toGroup() }
                    groups = list
                    included = data.jObjs("groups").associate { it.jStr("key") to it.jBool("included") }
                    marketValue = emptyMap()
                    asOn = data.jStr("as_on")
                    val s: JsonObject? = data.jObj("settings")
                    gold = s?.jStr("basis") == "gold"
                    goldPrice = priceText(s?.jNum("gold_price") ?: 0.0)
                    silverPrice = priceText(s?.jNum("silver_price") ?: 0.0)
                    error = null
                }
                is Resource.Error -> { error = r.message; expired = r.isUnauthorized }
                Resource.Loading -> Unit
            }
            loading = false
        }
    }
    LaunchedEffect(Unit) { load() }

    fun save() {
        saving = true
        scope.launch {
            val body = JsonObject().apply {
                addProperty("basis", if (gold) "gold" else "silver")
                addProperty("gold_price", goldPrice.toDoubleOrNull() ?: 0.0)
                addProperty("silver_price", silverPrice.toDoubleOrNull() ?: 0.0)
                add("groups", JsonObject().apply { included.forEach { (k, v) -> addProperty(k, v) } })
            }
            message = when (val r = api.post("zakat/settings", body)) {
                is Resource.Success -> say("Zakat choices saved.", "যাকাতের পছন্দ সংরক্ষণ হয়েছে।")
                is Resource.Error -> { expired = r.isUnauthorized; r.message }
                Resource.Loading -> null
            }
            saving = false
        }
    }

    val list = groups.orEmpty()
    val summary = ZakatMenu.summary(
        list, included, marketValue, gold,
        goldPrice.toDoubleOrNull() ?: 0.0, silverPrice.toDoubleOrNull() ?: 0.0,
    )
    val colors = MaterialTheme.appColors

    AuthenticatedShell(title = "Zakat Calculation", currentRoute = ZakatMenu.ROUTE_REPORT, navController = navController, onLogout = onLogout) {
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppDateField("Date", date, { date = it }, Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTextField(goldPrice, { goldPrice = it }, "Gold price (per bhori)", Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
                    AppTextField(silverPrice, { silverPrice = it }, "Silver price (per bhori)", Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
                }
                Text("Nisab by", style = MaterialTheme.typography.labelMedium, color = colors.textOnScreenMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !gold,
                        onClick = { gold = false },
                        label = { Text(say("Silver (${bhoriText(false)} bhori)", "রুপা (${bhoriText(false)} ভরি)")) },
                    )
                    FilterChip(
                        selected = gold,
                        onClick = { gold = true },
                        label = { Text(say("Gold (${bhoriText(true)} bhori)", "স্বর্ণ (${bhoriText(true)} ভরি)")) },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(text = "Show", onClick = { load() }, isLoading = loading, modifier = Modifier.weight(1f))
                    SecondaryButton(
                        text = "Save choices",
                        onClick = { save() },
                        isLoading = saving,
                        enabled = list.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                    )
                }
                if (asOn.isNotBlank()) {
                    Text(say("As on $asOn", "$asOn তারিখে"), style = MaterialTheme.typography.bodySmall, color = colors.textOnScreenMuted)
                }
                when {
                    error != null && groups == null -> ReportError(error!!, { load() })
                    groups == null -> ReportLoading()
                    else -> {
                        GroupBlock("Assets", list.filter { it.asset }, included, marketValue, summary.assets,
                            onTick = { k, v -> included = included + (k to v) },
                            onMarket = { k, v -> marketValue = marketValue + (k to v) })
                        GroupBlock("Liabilities (deducted)", list.filter { !it.asset }, included, marketValue, summary.liabilities,
                            onTick = { k, v -> included = included + (k to v) },
                            onMarket = { k, v -> marketValue = marketValue + (k to v) })
                        SummaryBlock(summary, gold)
                    }
                }
                Text(
                    "This is the business's books only. Fixed assets (machinery, land, furniture) are not counted. Add personal gold, cash and other wealth, and consult a scholar for the final decision.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textOnScreenMuted,
                )
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }
}

private fun JsonObject.toGroup() = ZakatMenu.Group(
    key = jStr("key"),
    asset = jStr("side") == "asset",
    amount = jNum("amount"),
    isStock = jBool("is_stock"),
    name = jStr("name"),
    section = jStr("section"),
)

/** One side's groups: tick, name and section, book value, and what counts (stock takes a market value). */
@Composable
private fun GroupBlock(
    title: String,
    list: List<ZakatMenu.Group>,
    included: Map<String, Boolean>,
    marketValue: Map<String, String>,
    total: Double,
    onTick: (String, Boolean) -> Unit,
    onMarket: (String, String) -> Unit,
) {
    val colors = MaterialTheme.appColors
    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.textOnScreen)
    if (list.isEmpty()) {
        Text("Nothing on this date.", style = MaterialTheme.typography.bodySmall, color = colors.textOnScreenMuted)
        return
    }
    list.forEach { g ->
        val on = included[g.key] == true
        val ink = if (on) colors.textOnScreen else colors.textOnScreenMuted
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = on, onCheckedChange = { onTick(g.key, it) })
            Column(Modifier.weight(1f)) {
                Text(if (g.isStock) "Stock in hand" else g.name, style = MaterialTheme.typography.bodyMedium, color = ink)
                Text(
                    "${g.section} · ${say("Book value", "বই মূল্য")} ${money(g.amount)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textOnScreenMuted,
                )
            }
            if (!g.isStock) {
                Text(if (on) money(g.amount) else "-", style = MaterialTheme.typography.bodyMedium, color = ink, textAlign = TextAlign.End)
            }
        }
        if (g.isStock) {
            AppTextField(
                value = marketValue[g.key].orEmpty(),
                onValueChange = { onMarket(g.key, it) },
                label = "Market value",
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.fillMaxWidth().padding(start = 48.dp),
            )
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Text("Total counted", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = colors.textOnScreen)
        Text(money(total), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = colors.textOnScreen)
    }
    HorizontalDivider(color = colors.divider)
}

/** The sum: assets, less liabilities, the net, the nisab, and what is payable. */
@Composable
private fun SummaryBlock(s: ZakatMenu.Summary, gold: Boolean) {
    val colors = MaterialTheme.appColors
    @Composable
    fun line(label: String, value: String, strong: Boolean = false) {
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = if (strong) FontWeight.Bold else null, color = colors.textOnScreen)
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = if (strong) FontWeight.Bold else null, color = colors.textOnScreen)
        }
    }
    Column(Modifier.fillMaxWidth()) {
        line("Zakatable assets", money(s.assets))
        line("Current liabilities", "- ${money(s.liabilities)}")
        line("Net zakatable wealth", money(s.net), strong = true)
        line(
            say("Nisab (price of ${bhoriText(gold)} bhori)", "নিসাব (${bhoriText(gold)} ভরির দাম)"),
            if (s.priceMissing) say("Enter a price", "দাম লিখুন") else money(s.nisab),
        )
        HorizontalDivider(Modifier.padding(vertical = 6.dp), color = colors.divider)
        if (s.priceMissing) {
            Text("Enter the gold or silver price above to work out the nisab.", style = MaterialTheme.typography.bodyMedium, color = colors.warning)
        } else {
            line(if (s.reached) "Zakat payable (2.5%)" else "Nisab not reached: zakat", money(s.zakat), strong = true)
        }
    }
}
