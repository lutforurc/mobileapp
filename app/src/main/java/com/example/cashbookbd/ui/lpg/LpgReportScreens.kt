package com.example.cashbookbd.ui.lpg

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.cashbookbd.R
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
import com.example.cashbookbd.lpg.LpgMenu
import com.example.cashbookbd.ui.components.AppDateField
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.ReportColWidth
import com.example.cashbookbd.ui.reports.ReportColumn
import com.example.cashbookbd.ui.reports.ReportError
import com.example.cashbookbd.ui.reports.ReportFooterCell
import com.example.cashbookbd.ui.reports.ReportLoading
import com.example.cashbookbd.ui.reports.ReportTable
import com.example.cashbookbd.ui.reports.ReportTableCell
import com.example.cashbookbd.ui.reports.cellText
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonObject
import kotlinx.coroutines.launch

/** How a report column draws its value. */
private enum class Fmt { TEXT, QTY, MONEY, YESNO, TYPE, VRNO }

private data class Col(@StringRes val header: Int, val key: String, val fmt: Fmt, val width: Int = 90)

/** One of the six LPG reports: its endpoint, title, columns and which filters it takes. */
private data class Spec(
    @StringRes val title: Int,
    val path: String,
    val cols: List<Col>,
    val dates: Boolean = false,
    val party: Boolean = false,
    val cylinder: Boolean = false,
    /** Load only on Apply (the ledger needs a party or a cylinder). */
    val manual: Boolean = false,
)

private val SPECS: Map<String, Spec> = mapOf(
    "stock" to Spec(
        R.string.lpg_rep_stock, "lpg/reports/stock",
        listOf(
            Col(R.string.lpg_col_brand_size, "name", Fmt.TEXT, 140),
            Col(R.string.lpg_full, "full", Fmt.QTY), Col(R.string.lpg_empty, "empty", Fmt.QTY),
            Col(R.string.lpg_damaged, "damaged", Fmt.QTY), Col(R.string.lpg_col_at_customers, "at_customers", Fmt.QTY),
            Col(R.string.lpg_col_at_company, "at_company", Fmt.QTY), Col(R.string.lpg_col_full_value, "full_value", Fmt.MONEY, 110),
            Col(R.string.lpg_col_empty_value, "empty_value", Fmt.MONEY, 110),
        ),
    ),
    "other-brand-empties" to Spec(
        R.string.lpg_rep_other_brand, "lpg/reports/other-brand-empties",
        listOf(
            Col(R.string.lpg_col_brand_size, "name", Fmt.TEXT, 140), Col(R.string.lpg_col_empty_in_hand, "empty", Fmt.QTY),
            Col(R.string.lpg_col_value_each, "cylinder_cost", Fmt.MONEY), Col(R.string.lpg_col_value, "value", Fmt.MONEY, 110),
            Col(R.string.lpg_accept, "accept", Fmt.YESNO), Col(R.string.lpg_charge, "charge", Fmt.MONEY),
        ),
    ),
    "customer-owed" to Spec(
        R.string.lpg_rep_customer_owed, "lpg/reports/customer-owed",
        listOf(
            Col(R.string.lpg_customer, "party_name", Fmt.TEXT, 160), Col(R.string.lpg_size, "size_name", Fmt.TEXT, 70),
            Col(R.string.lpg_col_fulls_given, "out", Fmt.QTY, 100), Col(R.string.lpg_col_empties_back, "in", Fmt.QTY, 100),
            Col(R.string.lpg_col_owed, "owed", Fmt.QTY),
        ),
        party = true,
    ),
    "company-owed" to Spec(
        R.string.lpg_rep_company_owed, "lpg/reports/company-owed",
        listOf(
            Col(R.string.lpg_supplier, "party_name", Fmt.TEXT, 160), Col(R.string.lpg_size, "size_name", Fmt.TEXT, 70),
            Col(R.string.lpg_col_empties_sent, "out", Fmt.QTY, 100), Col(R.string.lpg_col_fulls_received, "in", Fmt.QTY, 100),
            Col(R.string.lpg_col_owed, "owed", Fmt.QTY),
        ),
        party = true,
    ),
    "daily-sales" to Spec(
        R.string.lpg_rep_daily_sales, "lpg/reports/daily-sales",
        listOf(
            Col(R.string.lpg_date, "date", Fmt.TEXT, 95), Col(R.string.lpg_vouchers, "vouchers", Fmt.QTY, 70),
            Col(R.string.lpg_kind_refill, "refill_qty", Fmt.QTY, 70), Col(R.string.lpg_kind_package, "package_qty", Fmt.QTY, 70),
            Col(R.string.lpg_kind_cylinder_only, "cylinder_only_qty", Fmt.QTY, 90), Col(R.string.lpg_gas, "gas_amount", Fmt.MONEY, 100),
            Col(R.string.lpg_cylinder, "cylinder_amount", Fmt.MONEY, 100), Col(R.string.lpg_exchange_charge, "exchange_charge", Fmt.MONEY, 100),
            Col(R.string.lpg_items_qty, "item_qty", Fmt.QTY, 80), Col(R.string.lpg_items_total, "item_amount", Fmt.MONEY, 100),
            Col(R.string.lpg_discount, "discount", Fmt.MONEY), Col(R.string.lpg_total, "total", Fmt.MONEY, 110),
            Col(R.string.lpg_paid, "paid", Fmt.MONEY, 110),
        ),
        dates = true,
    ),
    "cylinder-ledger" to Spec(
        R.string.lpg_rep_ledger, "lpg/reports/cylinder-ledger",
        listOf(
            Col(R.string.lpg_date, "date", Fmt.TEXT, 95), Col(R.string.lpg_vr_no, "vr_no", Fmt.VRNO, 120),
            Col(R.string.lpg_type, "type", Fmt.TYPE, 110), Col(R.string.lpg_party, "party_name", Fmt.TEXT, 140),
            Col(R.string.lpg_col_brand_size, "name", Fmt.TEXT, 130), Col(R.string.lpg_col_out, "out", Fmt.QTY, 70),
            Col(R.string.lpg_col_in, "in", Fmt.QTY, 70), Col(R.string.lpg_col_balance, "balance", Fmt.QTY, 80),
        ),
        dates = true, party = true, cylinder = true, manual = true,
    ),
)

/** lpg_vouchers.type → its word. */
@StringRes
internal fun lpgTypeLabel(type: Int): Int = when (type) {
    1 -> R.string.lpg_type_purchase
    2 -> R.string.lpg_type_sale
    3 -> R.string.lpg_type_empty_received
    4 -> R.string.lpg_type_empty_returned
    5 -> R.string.lpg_type_damaged
    6 -> R.string.lpg_type_swap
    else -> R.string.lpg_type_owed_opening
}

/** The LPG reports (contract §4 Reports), one screen keyed by the API path word. */
@Composable
fun LpgReportScreen(navController: NavHostController, onLogout: () -> Unit, kind: String) {
    val spec = SPECS[kind] ?: SPECS.getValue("stock")
    val api = rememberWebApi()
    val scope = rememberCoroutineScope()
    val ui = remember { LpgUiState() }
    var from by remember { mutableStateOf<SimpleDate?>(if (spec.dates) SimpleDate.today().copy(day = 1) else null) }
    var to by remember { mutableStateOf<SimpleDate?>(if (spec.dates) SimpleDate.today() else null) }
    var party by remember { mutableStateOf<LedgerDropdownItem?>(null) }
    var cylinders by remember { mutableStateOf<List<LpgCyl>>(emptyList()) }
    var cyl by remember { mutableStateOf<Long?>(null) }
    var data by remember { mutableStateOf<JsonObject?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val needPick = stringResource(R.string.lpg_ledger_need_pick)

    fun load() {
        if (spec.manual && party == null && cyl == null) { ui.message = needPick; return }
        loading = true
        scope.launch {
            val params = buildMap {
                from?.let { put("from", it.toApi()) }
                to?.let { put("to", it.toApi()) }
                party?.let { put("party", it.id.toString()) }
                cyl?.let { put("cylinder", it.toString()) }
            }
            when (val r = api.get(spec.path, params)) {
                is Resource.Success -> { data = r.data.jPayload(); error = null }
                is Resource.Error -> { error = r.message; ui.expired = r.isUnauthorized }
                Resource.Loading -> Unit
            }
            loading = false
        }
    }
    LaunchedEffect(kind) {
        if (spec.cylinder) (api.lpgStock() as? Resource.Success)?.let { cylinders = it.data }
        if (!spec.manual) load()
    }

    val typeWords = (1..7).associateWith { stringResource(lpgTypeLabel(it)) }
    val yes = stringResource(R.string.lpg_yes)
    fun JsonObject.value(c: Col): String = when (c.fmt) {
        Fmt.TEXT -> if (c.key == "name") "${jStr("brand_name")} ${jStr("size_name")}".trim() else jStr(c.key)
        Fmt.QTY -> if (has(c.key)) lpgQty(jNum(c.key)) else ""
        Fmt.MONEY -> if (has(c.key)) lpgMoney(jNum(c.key)) else ""
        Fmt.YESNO -> if (jBool(c.key)) yes else "-"
        Fmt.TYPE -> jInt("type")?.let { typeWords[it] } ?: jStr("type_label")
        Fmt.VRNO -> jStr(c.key)
    }

    val p = data
    // Rows: payload.rows; the ledger adds an opening and a closing line.
    val rows: List<JsonObject> = p?.jObjs("rows") ?: emptyList()
    val totals = p?.jObj("totals")
    val columns = spec.cols.map { c ->
        val align = if (c.fmt == Fmt.QTY || c.fmt == Fmt.MONEY) TextAlign.End else TextAlign.Start
        ReportColumn<JsonObject>(stringResource(c.header).uppercase(), ReportColWidth.Fixed(c.width.dp), align) { r, _ ->
            if (c.fmt == Fmt.VRNO) {
                val id = r.jLong("lpg_voucher_id")
                ReportTableCell.Slot {
                    if (id != null) LinkButton(text = r.jStr("vr_no"), onClick = { navController.navigate(LpgMenu.view(id)) })
                    else Text(r.jStr("vr_no"), style = MaterialTheme.typography.bodySmall)
                }
            } else {
                cellText(r.value(c))
            }
        }
    }
    val footer = if (totals != null) {
        listOf(spec.cols.mapIndexed { i, c ->
            val t = if (i == 0) stringResource(R.string.lpg_total) else if (c.fmt == Fmt.QTY || c.fmt == Fmt.MONEY) totals.value(c) else ""
            ReportFooterCell(cellText(t, bold = true))
        })
    } else emptyList()

    val negativeTint = MaterialTheme.appColors.dangerTint
    LpgShell(stringResource(spec.title), navController, onLogout, ui) {
        ReportTable(
            columns = columns,
            data = rows,
            footerRows = footer,
            // A row with any figure below zero gets a light red tint (web 65f8b537).
            rowBackground = { r, _ ->
                negativeTint.takeIf {
                    spec.cols.any { c -> (c.fmt == Fmt.QTY || c.fmt == Fmt.MONEY) && r.has(c.key) && r.jNum(c.key) < 0 }
                }
            },
            noDataMessage = stringResource(R.string.lpg_none),
            showTable = p != null,
            reloading = loading && p != null,
            above = {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (spec.dates) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppDateField(stringResource(R.string.lpg_from), from, { from = it }, Modifier.weight(1f))
                            AppDateField(stringResource(R.string.lpg_to), to, { to = it }, Modifier.weight(1f))
                        }
                    }
                    if (spec.party) LpgPartyPicker(party, { party = it }, stringResource(R.string.lpg_party), stringResource(R.string.lpg_any_party))
                    if (spec.cylinder) {
                        LpgCylPicker(cylinders, cyl, { cyl = it }, stringResource(R.string.lpg_cylinder), withStock = false)
                        if (cyl != null) LinkButton(text = stringResource(R.string.lpg_all_cylinders), onClick = { cyl = null })
                    }
                    if (spec.dates || spec.party || spec.cylinder) {
                        PrimaryButton(text = stringResource(R.string.lpg_apply), onClick = { load() }, isLoading = loading, modifier = Modifier.fillMaxWidth())
                    }
                    // Owed reports: the count still out, by size.
                    p?.jObjs("totals_by_size")?.takeIf { it.isNotEmpty() }?.let { sizes ->
                        Text(
                            stringResource(R.string.lpg_col_owed) + ": " + sizes.joinToString("   ") { "${it.jStr("size_name")}: ${lpgQty(it.jNum("owed"))}" },
                            color = MaterialTheme.appColors.textOnScreen,
                        )
                    }
                    if (p != null && p.has("opening")) {
                        Text(stringResource(R.string.lpg_opening_balance, lpgQty(p.jNum("opening"), dash = false)), color = MaterialTheme.appColors.textOnScreen)
                    }
                    when {
                        error != null && p == null -> ReportError(error!!, { load() })
                        p == null && loading -> ReportLoading()
                        p == null && spec.manual -> Text(stringResource(R.string.lpg_press_apply), color = MaterialTheme.appColors.textOnScreenMuted)
                    }
                }
            },
            below = {
                if (p != null && p.has("closing")) {
                    Text(
                        stringResource(R.string.lpg_closing_balance, lpgQty(p.jNum("closing"), dash = false)),
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.appColors.textOnScreen,
                    )
                }
            },
        )
    }
}
