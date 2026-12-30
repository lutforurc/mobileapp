package com.example.cashbookbd.ui.lpg

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
import com.example.cashbookbd.ui.components.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.navigation.NavHostController
import com.example.cashbookbd.R
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jLong
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jRows
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.remote.WebApi
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.lpg.LpgMenu
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.components.SearchableLedgerDropdown
import com.example.cashbookbd.ui.reports.LogoutOnExpiry
import com.example.cashbookbd.ui.reports.SnackOnMessage
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.google.gson.JsonObject

/** Cash in hand: a sale to it is paid in full and may not owe cylinders. */
internal const val LPG_CASH = 17

/** One brand × size of the branch (GET lpg/stock or lpg/cylinders). */
internal data class LpgCyl(
    val id: Long,
    val brandId: Long,
    val sizeId: Long,
    val brand: String,
    val size: String,
    val sellsGas: Boolean,
    val active: Boolean,
    val full: Double,
    val empty: Double,
    val gasPurchase: Double,
    val gasSale: Double,
    val cylCost: Double,
    val cylSale: Double,
    val accept: Boolean,
    val charge: Double,
    /** The Full item's reorder level; 0 = the dashboard default of 5. */
    val lowStockAt: Double = 0.0,
    /** Bangla name (the Full product's name_local without "ভরা"); "" when none. */
    val bangla: String = "",
) {
    val name: String get() = "$brand $size".trim()
    /** One name in the screen's language: the Bangla name on a Bangla screen (when set), else English. */
    val label: String get() = if (com.example.cashbookbd.core.LocalDigits.isBangla && bangla.isNotBlank()) bangla else name
    /** Both names, so typing either language finds it whichever one is shown. */
    val searchText: String get() = "$name $bangla"
}

/** "12 Kg" -> "১২ কেজি", as the server makes it. */
internal fun lpgSizeBangla(size: String): String =
    size.trim().replace(Regex("\\s*kgs?\\b",RegexOption.IGNORE_CASE), " কেজি")
        .map { if (it in '0'..'9') "০১২৩৪৫৬৭৮৯"[it - '0'] else it }.joinToString("")

/** Brand A-Z, then size by its number (5.5 Kg before 12 Kg). */
internal val lpgBrandThenSize: Comparator<LpgCyl> =
    compareBy<LpgCyl, String>(String.CASE_INSENSITIVE_ORDER) { it.brand }
        .thenBy { it.size.replace(Regex("[^\\d.]"), "").toDoubleOrNull() ?: 0.0 }

internal fun JsonObject.toLpgCyl(): LpgCyl {
    // lpg/stock nests the rule under `exchange`; lpg/cylinders flattens it.
    val ex = jObj("exchange")
    return LpgCyl(
        id = jLong("id") ?: jLong("lpg_cylinder_id") ?: 0L,
        brandId = jLong("manufacture_id") ?: 0L,
        sizeId = jLong("pack_size_id") ?: 0L,
        brand = jStr("brand_name"),
        size = jStr("size_name"),
        sellsGas = jStr("sells_gas").let { it.isEmpty() || jBool("sells_gas") },
        active = jStr("status").let { it.isEmpty() || jBool("status") },
        full = jNumOrZero("full", "full_stock"),
        empty = jNumOrZero("empty", "empty_stock"),
        gasPurchase = jNum("gas_purchase_price"),
        gasSale = jNum("gas_sale_price"),
        cylCost = jNum("cylinder_cost"),
        cylSale = jNum("cylinder_sale_price"),
        accept = ex?.jBool("accept") ?: jBool("exchange_accept"),
        charge = ex?.jNum("charge") ?: jNum("exchange_charge"),
        lowStockAt = jNum("low_stock_at"),
        bangla = jStr("bangla_name"),
    )
}

private fun JsonObject.jNumOrZero(a: String, b: String): Double = if (has(a)) jNum(a) else jNum(b)

/** The branch's cylinders with full / empty stock and exchange rule (GET lpg/stock). */
internal suspend fun WebApi.lpgStock(): Resource<List<LpgCyl>> = when (val r = get("lpg/stock")) {
    is Resource.Success -> Resource.Success(r.data.jRows().map { it.toLpgCyl() })
    is Resource.Error -> r
    Resource.Loading -> Resource.Loading
}

/**
 * Empties a refill may take back for [cyl]: its own brand (no charge), or another
 * brand of the same size whose exchange rule accepts it (that rule's charge).
 */
internal fun acceptedEmpties(cyl: LpgCyl?, all: List<LpgCyl>): List<Pair<LpgCyl, Double>> {
    if (cyl == null) return emptyList()
    return all.filter { it.sizeId == cyl.sizeId }.mapNotNull {
        when {
            it.brandId == cyl.brandId -> it to 0.0
            it.accept -> it to it.charge
            else -> null
        }
    }
}

internal fun lpgMoney(v: Double): String = AmountFormat.format(v)

/** A count or rate as typed text: 12, not 12.0. */
internal fun numText(v: Double): String = if (v == Math.floor(v)) v.toLong().toString() else v.toString()

/** A count for display: grouped (1,250), whole counts without decimals, "-" for zero unless [dash] is off. */
internal fun lpgQty(v: Double, dash: Boolean = true): String = when {
    v == 0.0 -> if (dash) "-" else "0"
    v == Math.floor(v) -> AmountFormat.format(v, 0)
    else -> AmountFormat.format(v)
}

/** Lowercase with Bangla digits ০-৯ read as 0-9, so "12" finds "১২ কেজি" and back (web searchText.ts). */
internal fun foldSearch(s: String): String = s.map { if (it in '০'..'৯') '0' + (it - '০') else it }.joinToString("").lowercase()

/** True when every typed word (any order) is inside [text], ignoring case and Bangla/Latin digits; "12kg" finds "12 Kg". */
internal fun lpgWordsMatch(text: String, query: String): Boolean {
    val t = foldSearch(text)
    val joined = t.replace(Regex("\\s+"), "")
    return foldSearch(query).split(Regex("\\s+")).filter { it.isNotEmpty() }.all { it in t || it in joined }
}

internal fun String.num(): Double = trim().replace(",", "").toDoubleOrNull() ?: 0.0

/** Screen-level message / session-expiry state, shared by every LPG screen. */
internal class LpgUiState {
    var message by mutableStateOf<String?>(null)
    var expired by mutableStateOf(false)

    fun fail(e: Resource.Error) {
        message = e.message
        expired = e.isUnauthorized
    }
}

/** AuthenticatedShell + snackbar + logout-on-expiry, the frame of every LPG screen. */
@Composable
internal fun LpgShell(
    title: String,
    navController: NavHostController,
    onLogout: () -> Unit,
    ui: LpgUiState,
    currentRoute: String = LpgMenu.ROUTE_HOME,
    content: @Composable () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    LogoutOnExpiry(ui.expired, { ui.expired = false }, onLogout)
    SnackOnMessage(ui.message, snackbar) { ui.message = null }
    AuthenticatedShell(title = title, currentRoute = currentRoute, navController = navController, onLogout = onLogout) {
        Box(Modifier.fillMaxSize()) {
            content()
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }
}

/** A number box (qty, rate, money); [end] right-aligns the figure. */
@Composable
internal fun LpgNumField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, enabled: Boolean = true, end: Boolean = false) {
    AppTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() || it == '.' }) },
        label = label,
        modifier = modifier,
        keyboardType = KeyboardType.Decimal,
        enabled = enabled,
        textAlign = if (end) androidx.compose.ui.text.style.TextAlign.End else null,
    )
}

/** Customer / supplier picker: the same ledger search the web's DdlMultiline (acType 3) runs. */
@Composable
internal fun LpgPartyPicker(
    selected: LedgerDropdownItem?,
    onSelected: (LedgerDropdownItem?) -> Unit,
    label: String,
    placeholder: String = stringResource(R.string.lpg_pick_party),
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val ledgers = remember { ServiceLocator.provideLedgerRepository(context) }
    SearchableLedgerDropdown(
        selectedLedger = selected,
        onLedgerSelected = { onSelected(it) },
        searchLedgers = { q -> ledgers.searchLedgers(q, "3") },
        label = label,
        placeholder = placeholder,
        onCleared = { onSelected(null) },
        modifier = modifier,
    )
}

/**
 * Brand × size picker over [cylinders]; [withStock] adds "(full n, empty n)".
 * Tapping opens the list with a search box: words in any order, English or
 * Bangla (web 33482d46).
 */
@Composable
internal fun LpgCylPicker(
    cylinders: List<LpgCyl>,
    selectedId: Long?,
    onSelected: (Long) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    withStock: Boolean = true,
    gasOnly: Boolean = false,
) {
    val stockFmt = stringResource(R.string.lpg_cyl_stock)
    var open by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    // About 110 once the default set is in: brand then size, and the list scrolls.
    val shown = cylinders
        .filter { (it.active && (!gasOnly || it.sellsGas)) || it.id == selectedId }
        .sortedWith(lpgBrandThenSize)
    fun text(c: LpgCyl) = if (withStock) String.format(stockFmt, c.label, lpgQty(c.full, dash = false), lpgQty(c.empty, dash = false)) else c.label
    val selected = shown.firstOrNull { it.id == selectedId }
    com.example.cashbookbd.ui.components.DropdownAnchorField(
        label = label,
        valueText = selected?.let(::text),
        placeholder = stringResource(R.string.lpg_pick_cylinder),
        onClick = { if (shown.isNotEmpty()) { search = ""; open = true } },
        modifier = modifier.fillMaxWidth(),
    )
    if (open) {
        val matches = shown.filter { lpgWordsMatch(it.searchText, search) }
        com.example.cashbookbd.ui.components.AppDialog(
            title = label,
            confirmText = stringResource(R.string.lpg_cancel),
            onConfirm = { open = false },
            onDismiss = { open = false },
            showDismiss = false,
        ) {
            Column {
                AppTextField(search, { search = it }, stringResource(R.string.lpg_search_cylinder), Modifier.fillMaxWidth())
                androidx.compose.foundation.lazy.LazyColumn(Modifier.padding(top = 8.dp).heightIn(max = 420.dp)) {
                    if (matches.isEmpty()) item { com.example.cashbookbd.ui.components.Text(stringResource(R.string.lpg_no_match)) }
                    items(matches.size) { i ->
                        val c = matches[i]
                        com.example.cashbookbd.ui.components.AppMenuOption(
                            label = text(c),
                            selected = c.id == selectedId,
                            showDivider = i < matches.lastIndex,
                            onClick = { onSelected(c.id); open = false },
                        )
                    }
                }
            }
        }
    }
}

/** The `data.data` object of a save / show answer. */
internal fun JsonObject.lpgPayload(): JsonObject = jPayload()

/** Party of a saved voucher as a picker item. */
internal fun JsonObject.lpgParty(idKey: String = "party_coa4_id", nameKey: String = "party_name"): LedgerDropdownItem? =
    jInt(idKey)?.takeIf { it > 0 }?.let { LedgerDropdownItem(it, jStr(nameKey).ifBlank { "#$it" }, null) }

// ---- Accessories (contract §5a): burners, stoves, regulators on the same bill --

/** One accessory line: any ordinary product, `{kind:'item', product_id, qty, rate}`. */
internal class LpgItemLine(productId: String? = null, name: String = "", qty: String = "1", rate: String = "") {
    var productId by mutableStateOf(productId)
    var name by mutableStateOf(name)
    var qty by mutableStateOf(qty)
    var rate by mutableStateOf(rate)
    val amount get() = qty.num() * rate.num()
}

/** The API lines of [items] (blank picks skipped). */
internal fun lpgItemJson(items: List<LpgItemLine>): List<JsonObject> = items.filter { it.productId != null && it.qty.num() > 0 }.map { l ->
    JsonObject().apply {
        addProperty("kind", "item")
        addProperty("lpg_cylinder_id", 0)
        addProperty("product_id", l.productId!!.toLongOrNull() ?: 0L)
        addProperty("qty", l.qty.num())
        addProperty("rate", l.rate.num())
    }
}

/** Saved `item` lines back into form lines. */
internal fun lpgItemsOf(lines: List<JsonObject>): List<LpgItemLine> = lines.filter { it.jStr("kind") == "item" }.map { l ->
    LpgItemLine(
        l.jStr("product_id").ifBlank { null },
        lpgItemName(l),
        numText(l.jNum("qty")),
        numText(l.jNum("rate").takeIf { it != 0.0 } ?: l.jNum("gas_rate")),
    )
}

/** A saved item line's product name, whichever key the API used. */
internal fun lpgItemName(l: JsonObject): String =
    listOf("product_name", "item_name", "name").map { l.jStr(it) }.firstOrNull { it.isNotBlank() } ?: ("#" + l.jStr("product_id"))

/**
 * The Accessories section of LPG Sale / Refill Purchase: the app's normal
 * product search, qty, rate (the product's sale or purchase price, editable)
 * and amount per line.
 */
@Composable
internal fun LpgItemsSection(items: androidx.compose.runtime.snapshots.SnapshotStateList<LpgItemLine>, sale: Boolean) {
    val context = LocalContext.current
    val repo = remember { ServiceLocator.provideInvoiceRepository(context) }
    // The last search's products, so a pick can read its price.
    var cache by remember { mutableStateOf<Map<String, com.example.cashbookbd.ui.invoice.model.InvoiceProduct>>(emptyMap()) }
    com.example.cashbookbd.ui.components.SectionHeading(stringResource(R.string.lpg_accessories))
    items.forEachIndexed { index, l ->
        com.example.cashbookbd.ui.components.Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    com.example.cashbookbd.ui.components.Text("${index + 1}.", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    com.example.cashbookbd.ui.components.LinkButton(text = stringResource(R.string.lpg_remove_line), onClick = { items.remove(l) })
                }
                com.example.cashbookbd.ui.components.SearchableSelectDropdown(
                    selected = l.productId?.let { SelectorOption(it, l.name) },
                    onSelected = { o ->
                        l.productId = o.id
                        val p = cache[o.id]
                        l.name = p?.rowLabel ?: o.label
                        val price = if (sale) p?.salesPrice else p?.purchasePrice
                        l.rate = price?.let(::numText).orEmpty()
                    },
                    search = { q ->
                        when (val r = repo.searchProducts(q)) {
                            is Resource.Success -> {
                                cache = r.data.associateBy { it.id }
                                Resource.Success(r.data.map { SelectorOption(it.id, it.dropdownLabel, it.unit) })
                            }
                            is Resource.Error -> r
                            Resource.Loading -> Resource.Loading
                        }
                    },
                    label = stringResource(R.string.lpg_product),
                    placeholder = stringResource(R.string.lpg_pick_product),
                    onCleared = { l.productId = null; l.name = "" },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LpgNumField(l.qty, { l.qty = it }, stringResource(R.string.lpg_qty), Modifier.weight(1f))
                    LpgNumField(l.rate, { l.rate = it }, stringResource(R.string.lpg_rate), Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth()) {
                    com.example.cashbookbd.ui.components.Text(stringResource(R.string.lpg_amount), modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    com.example.cashbookbd.ui.components.Text(lpgMoney(l.amount), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
    com.example.cashbookbd.ui.components.SecondaryButton(
        text = stringResource(R.string.lpg_add_accessory), onClick = { items += LpgItemLine() }, modifier = Modifier.fillMaxWidth(),
    )
}
