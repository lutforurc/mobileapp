package com.example.cashbookbd.ui.lpg

import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.cashbookbd.ui.components.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.example.cashbookbd.data.remote.WebApi
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.lpg.LpgMenu
import com.example.cashbookbd.session.Permissions
import com.example.cashbookbd.ui.common.ReloadOnResume
import com.example.cashbookbd.ui.components.AppAlertDialog
import com.example.cashbookbd.ui.components.AppDateField
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.SectionHeading
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.ReportColWidth
import com.example.cashbookbd.ui.reports.ReportColumn
import com.example.cashbookbd.ui.reports.ReportError
import com.example.cashbookbd.ui.reports.ReportLoading
import com.example.cashbookbd.ui.reports.ReportTable
import com.example.cashbookbd.ui.reports.ReportTableCell
import com.example.cashbookbd.ui.reports.cellText
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.launch

/** After a save: replace a new form with the saved voucher's view; an edit goes back to the view it came from (it reloads). */
private fun NavHostController.openSaved(id: Long?, editing: Boolean) {
    popBackStack()
    if (!editing && id != null && id > 0) navigate(LpgMenu.view(id))
}

/** The kind words of a line (lpg_voucher_lines.kind). */
@Composable
private fun kindLabel(kind: String): String = stringResource(
    when (kind) {
        "refill" -> R.string.lpg_kind_refill
        "package" -> R.string.lpg_kind_package
        "cylinder_only" -> R.string.lpg_kind_cylinder_only
        "empty_in" -> R.string.lpg_kind_empty_in
        "empty_out" -> R.string.lpg_kind_empty_out
        "full_in" -> R.string.lpg_kind_full_in
        "full_out" -> R.string.lpg_kind_full_out
        "item" -> R.string.lpg_kind_item
        else -> R.string.lpg_damaged
    },
)

@Composable
private fun MoneyRow(label: String, value: String, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.weight(1f), fontWeight = if (bold) FontWeight.SemiBold else null)
        Text(value, fontWeight = if (bold) FontWeight.SemiBold else null)
    }
}

/** Loads the cylinders (and, editing, the voucher) once for a form. */
@Composable
private fun LoadForm(api: WebApi, id: Long?, ui: LpgUiState, onCylinders: (List<LpgCyl>) -> Unit, onVoucher: (JsonObject) -> Unit) {
    LaunchedEffect(id) {
        when (val r = api.lpgStock()) {
            is Resource.Success -> onCylinders(r.data)
            is Resource.Error -> ui.fail(r)
            Resource.Loading -> Unit
        }
        if (id != null) {
            when (val r = api.get("lpg/vouchers/$id")) {
                is Resource.Success -> onVoucher(r.data.jPayload())
                is Resource.Error -> ui.fail(r)
                Resource.Loading -> Unit
            }
        }
    }
}

// ---- LPG Sale -------------------------------------------------------------------

private class SaleLine(cyl: Long? = null, kind: String = "refill", qty: String = "1") {
    var cyl by mutableStateOf(cyl)
    var kind by mutableStateOf(kind)
    var qty by mutableStateOf(qty)
    var gasRate by mutableStateOf("")
    var cylRate by mutableStateOf("")
    var emptyCyl by mutableStateOf<Long?>(null)
    var emptyQty by mutableStateOf("")
    var charge by mutableStateOf("")
    /** Edit only: the saved line's size, to pair an empty with its refill. */
    var size: Long? = null

    val hasGas get() = kind == "refill" || kind == "package"
    val hasCylinder get() = kind == "package" || kind == "cylinder_only"
    val gas get() = if (hasGas) qty.num() * gasRate.num() else 0.0
    val cylinder get() = if (hasCylinder) qty.num() * cylRate.num() else 0.0
    /** The exchange charge is per empty; an empty-only line's empties are its qty box. */
    val empties get() = when (kind) { "empty_in" -> qty.num(); "refill" -> emptyQty.num(); else -> 0.0 }
    val chargeAmount get() = empties * charge.num()
}

/** LPG Sale (POST lpg/sale): refill, package or cylinder only, with empties back by brand. */
@Composable
fun LpgSaleFormScreen(navController: NavHostController, onLogout: () -> Unit, id: Long?) {
    val api = rememberWebApi()
    val scope = rememberCoroutineScope()
    val ui = remember { LpgUiState() }
    var cylinders by remember { mutableStateOf<List<LpgCyl>>(emptyList()) }
    var party by remember { mutableStateOf<LedgerDropdownItem?>(null) }
    var owed by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    val lines = remember { mutableStateListOf(SaleLine()) }
    val items = remember { mutableStateListOf<LpgItemLine>() }
    var discount by remember { mutableStateOf("") }
    var paid by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    // Edit: this voucher's own owed effect by size id, already inside the party's owed count.
    var ownEffect by remember { mutableStateOf<Map<Long, Double>>(emptyMap()) }
    var shortage by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var newCustomer by remember { mutableStateOf(false) }
    fun byId(id: Long?) = cylinders.firstOrNull { it.id == id }

    LoadForm(api, id, ui, { cylinders = it }) { v ->
        party = v.lpgParty()
        discount = v.jNum("discount").takeIf { it != 0.0 }?.let(::numText).orEmpty()
        paid = numText(v.jNum("paid"))
        note = v.jStr("note")
        val saved = v.jObjs("lines")
        items.clear(); items += lpgItemsOf(saved)
        val form = saved.filter { it.jStr("kind") != "empty_in" && it.jStr("kind") != "item" }.map { l ->
            SaleLine(l.jLong("lpg_cylinder_id"), l.jStr("kind"), numText(l.jNum("qty"))).apply {
                gasRate = numText(l.jNum("gas_rate")); cylRate = numText(l.jNum("cylinder_rate")); size = l.jLong("pack_size_id")
            }
        }.toMutableList()
        saved.filter { it.jStr("kind") == "empty_in" }.forEach { e ->
            val charge = e.jNum("charge").takeIf { it != 0.0 }?.let(::numText).orEmpty()
            val host = form.firstOrNull { it.kind == "refill" && it.emptyCyl == null && it.size == e.jLong("pack_size_id") }
            if (host != null) { host.emptyCyl = e.jLong("lpg_cylinder_id"); host.emptyQty = numText(e.jNum("qty")); host.charge = charge }
            else form += SaleLine(e.jLong("lpg_cylinder_id"), "empty_in", numText(e.jNum("qty"))).apply { this.charge = charge }
        }
        lines.clear(); lines += form.ifEmpty { listOf(SaleLine()) }
        ownEffect = saved.groupBy { it.jLong("pack_size_id") ?: 0L }.mapValues { (_, ls) ->
            ls.sumOf { l -> when (l.jStr("kind")) { "refill" -> l.jNum("qty"); "empty_in" -> -l.jNum("qty"); else -> 0.0 } }
        }
    }
    // The customer's cylinders still out with them, by size.
    LaunchedEffect(party?.id) {
        owed = emptyList()
        val p = party?.id ?: return@LaunchedEffect
        if (p == LPG_CASH) return@LaunchedEffect
        (api.get("lpg/party-owed", mapOf("party" to p.toString())) as? Resource.Success)?.let { owed = it.data.jPayload().jObjs("rows") }
    }

    fun setCyl(l: SaleLine, c: Long) {
        l.cyl = c
        val cy = byId(c)
        l.gasRate = cy?.gasSale?.let(::numText).orEmpty()
        l.cylRate = cy?.cylSale?.let(::numText).orEmpty()
        l.emptyCyl = if (l.kind == "refill") c else null
        l.emptyQty = if (l.kind == "refill") l.qty else ""
        l.charge = ""
    }
    fun ruleCharge(l: SaleLine) {
        val rule = acceptedEmpties(byId(l.cyl), cylinders).firstOrNull { it.first.id == l.emptyCyl }
        l.charge = if (l.kind == "refill" && rule != null && rule.second != 0.0) numText(rule.second) else ""
    }

    val gas = lines.sumOf { it.gas }
    val cylAmt = lines.sumOf { it.cylinder }
    val charge = lines.sumOf { it.chargeAmount }
    val itemAmt = items.sumOf { it.amount }
    val total = gas + cylAmt + charge + itemAmt - discount.num()
    val isCash = party?.id == LPG_CASH
    val paidAmount = if (isCash) total else paid.num()
    // Owed after this bill, by size: what is out now, less this voucher's own effect, plus refills without an empty back.
    val owedAfter: List<Pair<String, Double>> = run {
        val bySize = linkedMapOf<Long, Pair<String, Double>>()
        fun add(size: Long, name: String, q: Double) { bySize[size] = name to ((bySize[size]?.second ?: 0.0) + q) }
        owed.forEach { add(it.jLong("pack_size_id") ?: 0L, it.jStr("size_name"), it.jNum("owed")) }
        ownEffect.forEach { (size, q) -> add(size, cylinders.firstOrNull { it.sizeId == size }?.size.orEmpty(), -q) }
        lines.forEach { l ->
            val c = byId(l.cyl) ?: return@forEach
            if (l.kind == "refill" || l.kind == "empty_in") add(c.sizeId, c.size, (if (l.kind == "refill") l.qty.num() else 0.0) - l.empties)
        }
        bySize.values.filter { it.second != 0.0 }
    }

    val needCustomer = stringResource(R.string.lpg_need_customer)
    val needLines = stringResource(R.string.lpg_need_lines)
    val needEmptyBrand = stringResource(R.string.lpg_need_empty_brand)
    val savedFmt = stringResource(R.string.lpg_saved_no)

    fun save(allowNegative: Boolean = false) {
        val cylLines = lines.filter { it.cyl != null }
        if (party == null) { ui.message = needCustomer; return }
        val accessories = lpgItemJson(items)
        if ((cylLines.isEmpty() && accessories.isEmpty()) || cylLines.any { it.qty.num() <= 0 }) { ui.message = needLines; return }
        if (cylLines.any { it.kind == "refill" && it.emptyQty.num() > 0 && it.emptyCyl == null }) { ui.message = needEmptyBrand; return }
        // The API takes one flat list: each refill's empties ride as their own empty_in line.
        val arr = JsonArray()
        cylLines.forEach { l ->
            if (l.kind == "empty_in") {
                arr.add(JsonObject().apply { addProperty("lpg_cylinder_id", l.cyl); addProperty("kind", "empty_in"); addProperty("qty", l.qty.num()); addProperty("charge", l.charge.num()) })
                return@forEach
            }
            arr.add(JsonObject().apply {
                addProperty("lpg_cylinder_id", l.cyl); addProperty("kind", l.kind); addProperty("qty", l.qty.num())
                if (l.hasGas) addProperty("gas_rate", l.gasRate.num())
                if (l.hasCylinder) addProperty("cylinder_rate", l.cylRate.num())
            })
            if (l.kind == "refill" && l.emptyQty.num() > 0) {
                arr.add(JsonObject().apply { addProperty("lpg_cylinder_id", l.emptyCyl); addProperty("kind", "empty_in"); addProperty("qty", l.emptyQty.num()); addProperty("charge", l.charge.num()) })
            }
        }
        accessories.forEach { arr.add(it) }
        val body = JsonObject().apply {
            addProperty("party", party!!.id)
            addProperty("discount", discount.num())
            addProperty("paid", paidAmount)
            if (note.isNotBlank()) addProperty("notes", note.trim())
            add("lines", arr)
            if (allowNegative) addProperty("allow_negative", 1)
        }
        saving = true
        scope.launch {
            when (val r = api.postEnvelope(if (id == null) "lpg/sale" else "lpg/sale/$id", body)) {
                is Resource.Success -> {
                    val b = r.data
                    when {
                        b.jBool("stock_shortage") && !b.jBool("stock_blocked") -> shortage = b.jStr("message")
                        b.jBool("success") -> {
                            val v = b.jPayload()
                            ui.message = String.format(savedFmt, v.jStr("vr_no"))
                            navController.openSaved(v.jLong("id") ?: id, id != null)
                        }
                        else -> ui.message = WebApi.messageOf(b).ifBlank { "-" }
                    }
                }
                is Resource.Error -> ui.fail(r)
                Resource.Loading -> Unit
            }
            saving = false
        }
    }

    val kinds = listOf(
        SelectorOption("refill", stringResource(R.string.lpg_kind_refill)),
        SelectorOption("package", stringResource(R.string.lpg_kind_package)),
        SelectorOption("cylinder_only", stringResource(R.string.lpg_kind_cylinder_only)),
        SelectorOption("empty_in", stringResource(R.string.lpg_kind_empty_back)),
    )
    val withCharge = stringResource(R.string.lpg_empty_with_charge)

    LpgShell(stringResource(if (id == null) R.string.lpg_sale_title else R.string.lpg_sale_edit_title), navController, onLogout, ui) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LpgPartyPicker(party, { party = it }, stringResource(R.string.lpg_customer), stringResource(R.string.lpg_pick_customer))
            // As on the sales invoice (web 2e6db54a): the saved customer is picked at once.
            LinkButton(text = stringResource(R.string.lpg_add_new_customer), onClick = { newCustomer = true })
            if (party != null && !isCash) {
                Text(
                    stringResource(R.string.lpg_owed_now) + ": " +
                        (owed.joinToString("   ") { "${it.jStr("size_name")}: ${lpgQty(it.jNum("owed"))}" }.ifEmpty { stringResource(R.string.lpg_owed_none) }),
                    color = MaterialTheme.appColors.textOnScreen,
                )
            }
            lines.forEachIndexed { index, l ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${index + 1}.", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            LinkButton(text = stringResource(R.string.lpg_remove_line), onClick = { if (lines.size > 1) lines.remove(l) else { lines.clear(); lines += SaleLine() } })
                        }
                        AppSelectDropdown(stringResource(R.string.lpg_kind), kinds, kinds.firstOrNull { it.id == l.kind }, {
                            l.kind = it.id
                            l.emptyQty = if (it.id == "refill") l.qty else ""
                            if (it.id == "refill" && l.emptyCyl == null) l.emptyCyl = l.cyl
                            ruleCharge(l)
                        })
                        LpgCylPicker(cylinders, l.cyl, { setCyl(l, it); ruleCharge(l) }, stringResource(R.string.lpg_cylinder), gasOnly = l.kind != "empty_in")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LpgNumField(l.qty, { v -> if (l.kind == "refill" && l.emptyQty == l.qty) l.emptyQty = v; l.qty = v }, stringResource(R.string.lpg_qty), Modifier.weight(1f))
                            if (l.hasGas) LpgNumField(l.gasRate, { l.gasRate = it }, stringResource(R.string.lpg_gas_rate), Modifier.weight(1f))
                            if (l.hasCylinder) LpgNumField(l.cylRate, { l.cylRate = it }, stringResource(R.string.lpg_cylinder_rate), Modifier.weight(1f))
                        }
                        if (l.kind == "refill") {
                            val opts = acceptedEmpties(byId(l.cyl), cylinders).map { (c, ch) ->
                                SelectorOption(c.id.toString(), if (ch != 0.0) String.format(withCharge, c.label, lpgMoney(ch)) else c.label)
                            }
                            AppSelectDropdown(
                                stringResource(R.string.lpg_empty_brand), opts, opts.firstOrNull { it.id == l.emptyCyl?.toString() },
                                { l.emptyCyl = it.id.toLong(); ruleCharge(l) }, placeholder = stringResource(R.string.lpg_pick_empty),
                            )
                        }
                        if (l.kind == "refill" || l.kind == "empty_in") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (l.kind == "refill") LpgNumField(l.emptyQty, { l.emptyQty = it }, stringResource(R.string.lpg_empty_qty), Modifier.weight(1f))
                                LpgNumField(l.charge, { l.charge = it }, stringResource(R.string.lpg_charge_per_empty), Modifier.weight(1f))
                            }
                        }
                        MoneyRow(stringResource(R.string.lpg_amount), lpgMoney(l.gas + l.cylinder + l.chargeAmount), bold = true)
                    }
                }
            }
            SecondaryButton(text = stringResource(R.string.lpg_add_line), onClick = { lines += SaleLine() }, modifier = Modifier.fillMaxWidth())
            LpgItemsSection(items, sale = true)
            AppTextField(note, { note = it }, stringResource(R.string.lpg_note))
            if (party != null && !isCash) {
                Text(
                    stringResource(R.string.lpg_owed_after) + ": " +
                        (owedAfter.joinToString("   ") { "${it.first}: ${lpgQty(it.second)}" }.ifEmpty { stringResource(R.string.lpg_owed_none) }),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.appColors.textOnScreen,
                )
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MoneyRow(stringResource(R.string.lpg_gas), lpgMoney(gas))
                    MoneyRow(stringResource(R.string.lpg_cylinder), lpgMoney(cylAmt))
                    MoneyRow(stringResource(R.string.lpg_exchange_charge), lpgMoney(charge))
                    MoneyRow(stringResource(R.string.lpg_items_total), lpgMoney(itemAmt))
                    LpgNumField(discount, { discount = it }, stringResource(R.string.lpg_discount))
                    MoneyRow(stringResource(R.string.lpg_total), lpgMoney(total), bold = true)
                    // A cash customer settles the whole bill on the spot.
                    LpgNumField(if (isCash) numText(total) else paid, { paid = it }, stringResource(R.string.lpg_paid), enabled = !isCash)
                    MoneyRow(stringResource(R.string.lpg_due), lpgMoney(total - paidAmount))
                }
            }
            PrimaryButton(text = stringResource(R.string.lpg_save), onClick = { save() }, isLoading = saving, enabled = !saving, modifier = Modifier.fillMaxWidth())
        }
    }
    if (newCustomer) LpgQuickCustomerDialog(onDismiss = { newCustomer = false }, onSaved = { party = it; newCustomer = false }, ui = ui)
    shortage?.let { msg ->
        AppAlertDialog(
            title = stringResource(R.string.lpg_shortage_title),
            message = msg,
            confirmText = stringResource(R.string.lpg_sell_anyway),
            onConfirm = { shortage = null; save(allowNegative = true) },
            onDismiss = { shortage = null },
            dismissText = stringResource(R.string.lpg_cancel),
        )
    }
}

// ---- Refill Purchase ------------------------------------------------------------

private class BuyLine(cyl: Long? = null) {
    var cyl by mutableStateOf(cyl)
    var emptyOut by mutableStateOf("")
    var fullIn by mutableStateOf("")
    var newQty by mutableStateOf("")
    var gasRate by mutableStateOf("")
    var cylRate by mutableStateOf("")
    /** Gas on every full that comes in, plus the shell price of new cylinders bought. */
    val amount get() = (fullIn.num() + newQty.num()) * gasRate.num() + newQty.num() * cylRate.num()
}

/** Refill Purchase (POST lpg/purchase): empties sent, fulls received, new cylinders bought. */
@Composable
fun LpgPurchaseFormScreen(navController: NavHostController, onLogout: () -> Unit, id: Long?) {
    val api = rememberWebApi()
    val scope = rememberCoroutineScope()
    val ui = remember { LpgUiState() }
    var cylinders by remember { mutableStateOf<List<LpgCyl>>(emptyList()) }
    var party by remember { mutableStateOf<LedgerDropdownItem?>(null) }
    val lines = remember { mutableStateListOf(BuyLine()) }
    val items = remember { mutableStateListOf<LpgItemLine>() }
    var paid by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }

    LoadForm(api, id, ui, { cylinders = it }) { v ->
        party = v.lpgParty()
        paid = numText(v.jNum("paid"))
        note = v.jStr("note")
        // Saved lines (empty_out / refill / package) fold back into one form line per cylinder.
        val byCyl = linkedMapOf<Long, BuyLine>()
        items.clear(); items += lpgItemsOf(v.jObjs("lines"))
        v.jObjs("lines").forEach { l ->
            if (l.jStr("kind") == "item") return@forEach
            val c = l.jLong("lpg_cylinder_id") ?: return@forEach
            val line = byCyl.getOrPut(c) { BuyLine(c) }
            val q = l.jNum("qty")
            when (l.jStr("kind")) {
                "empty_out" -> line.emptyOut = numText(line.emptyOut.num() + q)
                "refill" -> line.fullIn = numText(line.fullIn.num() + q)
                "package" -> { line.newQty = numText(line.newQty.num() + q); line.cylRate = numText(l.jNum("cylinder_rate")) }
            }
            if (l.jStr("kind") != "empty_out") line.gasRate = numText(l.jNum("gas_rate"))
        }
        lines.clear(); lines += byCyl.values.ifEmpty { listOf(BuyLine()) }
    }

    val itemAmt = items.sumOf { it.amount }
    val total = lines.sumOf { it.amount } + itemAmt
    val needSupplier = stringResource(R.string.lpg_need_supplier)
    val needLines = stringResource(R.string.lpg_need_lines)
    val savedFmt = stringResource(R.string.lpg_saved_no)

    val save: () -> Unit = save@{
        val cylLines = lines.filter { it.cyl != null }
        val accessories = lpgItemJson(items)
        if (party == null) { ui.message = needSupplier; return@save }
        if ((cylLines.isEmpty() && accessories.isEmpty()) || cylLines.any { it.emptyOut.num() + it.fullIn.num() + it.newQty.num() <= 0 }) { ui.message = needLines; return@save }
        // One form line is up to three API lines: empties sent, fulls for refill, new cylinders.
        val arr = JsonArray()
        accessories.forEach { arr.add(it) }
        cylLines.forEach { l ->
            if (l.emptyOut.num() > 0) arr.add(JsonObject().apply { addProperty("lpg_cylinder_id", l.cyl); addProperty("kind", "empty_out"); addProperty("qty", l.emptyOut.num()) })
            if (l.fullIn.num() > 0) arr.add(JsonObject().apply { addProperty("lpg_cylinder_id", l.cyl); addProperty("kind", "refill"); addProperty("qty", l.fullIn.num()); addProperty("gas_rate", l.gasRate.num()) })
            if (l.newQty.num() > 0) arr.add(JsonObject().apply {
                addProperty("lpg_cylinder_id", l.cyl); addProperty("kind", "package"); addProperty("qty", l.newQty.num())
                addProperty("gas_rate", l.gasRate.num()); addProperty("cylinder_rate", l.cylRate.num())
            })
        }
        val body = JsonObject().apply {
            addProperty("party", party!!.id)
            addProperty("paid", paid.num())
            if (note.isNotBlank()) addProperty("notes", note.trim())
            add("lines", arr)
        }
        saving = true
        scope.launch {
            when (val r = api.post(if (id == null) "lpg/purchase" else "lpg/purchase/$id", body)) {
                is Resource.Success -> {
                    val v = r.data.jPayload()
                    ui.message = String.format(savedFmt, v.jStr("vr_no"))
                    navController.openSaved(v.jLong("id") ?: id, id != null)
                }
                is Resource.Error -> ui.fail(r)
                Resource.Loading -> Unit
            }
            saving = false
        }
    }

    LpgShell(stringResource(if (id == null) R.string.lpg_purchase_title else R.string.lpg_purchase_edit_title), navController, onLogout, ui) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LpgPartyPicker(party, { party = it }, stringResource(R.string.lpg_supplier), stringResource(R.string.lpg_pick_supplier))
            lines.forEachIndexed { index, l ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${index + 1}.", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            LinkButton(text = stringResource(R.string.lpg_remove_line), onClick = { if (lines.size > 1) lines.remove(l) else { lines.clear(); lines += BuyLine() } })
                        }
                        LpgCylPicker(cylinders, l.cyl, { c ->
                            l.cyl = c
                            cylinders.firstOrNull { it.id == c }?.let { l.gasRate = numText(it.gasPurchase); l.cylRate = numText(it.cylCost) }
                        }, stringResource(R.string.lpg_cylinder), gasOnly = true)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LpgNumField(l.emptyOut, { l.emptyOut = it }, stringResource(R.string.lpg_empties_sent), Modifier.weight(1f))
                            LpgNumField(l.fullIn, { l.fullIn = it }, stringResource(R.string.lpg_fulls_received), Modifier.weight(1f))
                            LpgNumField(l.newQty, { l.newQty = it }, stringResource(R.string.lpg_new_bought), Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LpgNumField(l.gasRate, { l.gasRate = it }, stringResource(R.string.lpg_gas_price), Modifier.weight(1f))
                            LpgNumField(l.cylRate, { l.cylRate = it }, stringResource(R.string.lpg_cylinder_price), Modifier.weight(1f), enabled = l.newQty.num() > 0)
                        }
                        MoneyRow(stringResource(R.string.lpg_amount), lpgMoney(l.amount), bold = true)
                    }
                }
            }
            SecondaryButton(text = stringResource(R.string.lpg_add_line), onClick = { lines += BuyLine() }, modifier = Modifier.fillMaxWidth())
            LpgItemsSection(items, sale = false)
            AppTextField(note, { note = it }, stringResource(R.string.lpg_note))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MoneyRow(stringResource(R.string.lpg_items_total), lpgMoney(itemAmt))
                    MoneyRow(stringResource(R.string.lpg_total), lpgMoney(total), bold = true)
                    LpgNumField(paid, { paid = it }, stringResource(R.string.lpg_paid))
                    MoneyRow(stringResource(R.string.lpg_due), lpgMoney(total - paid.num()))
                }
            }
            PrimaryButton(text = stringResource(R.string.lpg_save), onClick = save, isLoading = saving, enabled = !saving, modifier = Modifier.fillMaxWidth())
        }
    }
}

// ---- Empty Received / Empty Returned / Damaged / Brand Swap ---------------------

/** One cylinder movement each; [kind] is the API path word. */
@Composable
fun LpgAdjustFormScreen(navController: NavHostController, onLogout: () -> Unit, kind: String, id: Long?) {
    val api = rememberWebApi()
    val scope = rememberCoroutineScope()
    val ui = remember { LpgUiState() }
    val swap = kind == "swap"
    val damaged = kind == "damaged"
    val needsParty = kind == "empty-received" || kind == "empty-returned"
    var cylinders by remember { mutableStateOf<List<LpgCyl>>(emptyList()) }
    var party by remember { mutableStateOf<LedgerDropdownItem?>(null) }
    var cyl by remember { mutableStateOf<Long?>(null) }
    var qty by remember { mutableStateOf("") }
    var fullItem by remember { mutableStateOf(false) }
    var getCyl by remember { mutableStateOf<Long?>(null) }
    var getQty by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var wePay by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }

    LoadForm(api, id, ui, { cylinders = it }) { v ->
        party = v.lpgParty()
        note = v.jStr("note")
        val ls = v.jObjs("lines")
        // Swap: the empty going out is the give side, the one coming in the get side.
        val give = if (swap) ls.firstOrNull { it.jStr("kind") == "empty_out" } else ls.firstOrNull()
        val get = ls.firstOrNull { it.jStr("kind") == "empty_in" }
        cyl = give?.jLong("lpg_cylinder_id")
        qty = give?.let { numText(it.jNum("qty")) }.orEmpty()
        if (damaged) fullItem = give?.jStr("note") == "full" || give?.jStr("item") == "full"
        if (swap) {
            getCyl = get?.jLong("lpg_cylinder_id")
            getQty = get?.let { numText(it.jNum("qty")) }.orEmpty()
            v.jObj("money")?.let { m ->
                amount = numText(m.jNum("amount"))
                wePay = m.jStr("direction") == "out"
                // The money's account is the party, unless it went through cash.
                if (m.jInt("account") != LPG_CASH) party = m.lpgParty("account", "account_name")
            }
        }
    }

    val needParty = stringResource(R.string.lpg_need_party)
    val needLines = stringResource(R.string.lpg_need_lines)
    val needPartyForAmount = stringResource(R.string.lpg_need_party_for_amount)
    val savedFmt = stringResource(R.string.lpg_saved_no)

    val save: () -> Unit = save@{
        if (needsParty && party == null) { ui.message = needParty; return@save }
        if (cyl == null || qty.num() <= 0 || (swap && (getCyl == null || getQty.num() <= 0))) { ui.message = needLines; return@save }
        if (swap && amount.num() > 0 && party == null) { ui.message = needPartyForAmount; return@save }
        val lineKind = when (kind) { "empty-received" -> "empty_in"; "damaged" -> "damaged"; else -> "empty_out" }
        val body = JsonObject().apply {
            party?.let { addProperty("party", it.id) }
            if (note.isNotBlank()) addProperty("notes", note.trim())
            add("lines", JsonArray().apply {
                add(JsonObject().apply {
                    addProperty("lpg_cylinder_id", cyl); addProperty("kind", lineKind); addProperty("qty", qty.num())
                    if (damaged) addProperty("item", if (fullItem) "full" else "empty")
                })
                if (swap) add(JsonObject().apply { addProperty("lpg_cylinder_id", getCyl); addProperty("kind", "empty_in"); addProperty("qty", getQty.num()) })
            })
            if (swap && amount.num() > 0) {
                addProperty("money_amount", amount.num())
                addProperty("money_direction", if (wePay) "out" else "in")
                party?.let { addProperty("money_account", it.id) }
            }
        }
        saving = true
        scope.launch {
            when (val r = api.post(if (id == null) "lpg/$kind" else "lpg/$kind/$id", body)) {
                is Resource.Success -> {
                    val v = r.data.jPayload()
                    ui.message = String.format(savedFmt, v.jStr("vr_no"))
                    navController.openSaved(v.jLong("id") ?: id, id != null)
                }
                is Resource.Error -> ui.fail(r)
                Resource.Loading -> Unit
            }
            saving = false
        }
    }

    val (title, hint) = when (kind) {
        "empty-received" -> R.string.lpg_empty_received_title to R.string.lpg_empty_received_hint
        "empty-returned" -> R.string.lpg_empty_returned_title to R.string.lpg_empty_returned_hint
        "damaged" -> R.string.lpg_damaged_title to R.string.lpg_damaged_hint
        else -> R.string.lpg_swap_title to R.string.lpg_swap_hint
    }
    LpgShell(stringResource(title), navController, onLogout, ui) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textOnScreenMuted)
            if (!damaged) {
                LpgPartyPicker(party, { party = it }, stringResource(if (swap) R.string.lpg_party_optional else R.string.lpg_party))
            }
            LpgCylPicker(cylinders, cyl, { cyl = it }, stringResource(if (swap) R.string.lpg_give_cylinder else R.string.lpg_cylinder))
            LpgNumField(qty, { qty = it }, stringResource(if (swap) R.string.lpg_give_qty else R.string.lpg_qty))
            if (damaged) {
                val full = SelectorOption("full", stringResource(R.string.lpg_full))
                val empty = SelectorOption("empty", stringResource(R.string.lpg_empty))
                AppSelectDropdown(stringResource(R.string.lpg_full_or_empty), listOf(empty, full), if (fullItem) full else empty, { fullItem = it.id == "full" })
            }
            if (swap) {
                LpgCylPicker(cylinders, getCyl, { getCyl = it }, stringResource(R.string.lpg_get_cylinder))
                LpgNumField(getQty, { getQty = it }, stringResource(R.string.lpg_get_qty))
                LpgNumField(amount, { amount = it }, stringResource(R.string.lpg_amount_optional))
                val inOpt = SelectorOption("in", stringResource(R.string.lpg_we_receive))
                val outOpt = SelectorOption("out", stringResource(R.string.lpg_we_pay))
                AppSelectDropdown(stringResource(R.string.lpg_money_direction), listOf(inOpt, outOpt), if (wePay) outOpt else inOpt, { wePay = it.id == "out" })
            }
            AppTextField(note, { note = it }, stringResource(R.string.lpg_note))
            PrimaryButton(text = stringResource(R.string.lpg_save), onClick = save, isLoading = saving, enabled = !saving, modifier = Modifier.fillMaxWidth())
        }
    }
}

// ---- Voucher List ---------------------------------------------------------------

/** LPG Voucher List (GET lpg/vouchers): every LPG voucher of the branch, by type. */
@Composable
fun LpgVoucherListScreen(navController: NavHostController, onLogout: () -> Unit) {
    val api = rememberWebApi()
    val scope = rememberCoroutineScope()
    val ui = remember { LpgUiState() }
    var type by remember { mutableIntStateOf(0) }
    var from by remember { mutableStateOf<SimpleDate?>(null) }
    var to by remember { mutableStateOf<SimpleDate?>(null) }
    var party by remember { mutableStateOf<LedgerDropdownItem?>(null) }
    var q by remember { mutableStateOf("") }
    var page by remember { mutableIntStateOf(1) }
    var lastPage by remember { mutableIntStateOf(1) }
    var total by remember { mutableIntStateOf(0) }
    var rows by remember { mutableStateOf<List<JsonObject>?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    // The row Delete (web LpgVoucherList.tsx:78-90, 185-187).
    val context = androidx.compose.ui.platform.LocalContext.current
    val session by remember { ServiceLocator.provideSessionManager(context) }.state.collectAsStateWithLifecycle()
    var toDelete by remember { mutableStateOf<JsonObject?>(null) }
    var deleting by remember { mutableStateOf(false) }

    fun load(next: Int = page) {
        loading = true
        scope.launch {
            val params = buildMap {
                if (type != 0) put("type", type.toString())
                from?.let { put("from", it.toApi()) }
                to?.let { put("to", it.toApi()) }
                party?.let { put("party", it.id.toString()) }
                q.trim().takeIf { it.isNotEmpty() }?.let { put("q", it) }
                put("page", next.toString())
                put("per_page", "20")
            }
            when (val r = api.get("lpg/vouchers", params)) {
                is Resource.Success -> {
                    val p = r.data.jPayload()
                    rows = r.data.jRows(); page = next
                    lastPage = p.jInt("last_page") ?: 1; total = p.jInt("total") ?: 0; error = null
                }
                is Resource.Error -> { error = r.message; ui.expired = r.isUnauthorized }
                Resource.Loading -> Unit
            }
            loading = false
        }
    }
    LaunchedEffect(type) { load(1) }
    ReloadOnResume { load() }

    val typeWords = (1..7).associateWith { stringResource(lpgTypeLabel(it)) }
    val kindWords = listOf("refill", "package", "cylinder_only", "empty_in", "empty_out", "full_in", "full_out", "item", "damaged")
        .associateWith { kindLabel(it) }
    val openingWord = stringResource(R.string.lpg_opening_row)
    val editWord = stringResource(R.string.lpg_edit)
    val deleteWord = stringResource(R.string.lpg_delete)
    // Openings (no mtm_id) and the owed opening (type 7) change only on the
    // Opening screens; the rest behind their type's permission (web :157).
    fun canChange(r: JsonObject): Boolean {
        val type = r.jInt("type") ?: 0
        return r.jLong("mtm_id") != null && type != 7 && Permissions.has(session.permissions, LpgMenu.typePermission(type))
    }
    val end = TextAlign.End
    val columns = listOf(
        ReportColumn<JsonObject>(stringResource(R.string.lpg_vr_no).uppercase(), ReportColWidth.Fixed(130.dp)) { r, _ ->
            // A row with no voucher of its own is an opening (web :164).
            val label = r.jStr("vr_no").ifBlank { if (r.jLong("mtm_id") != null) "#" + r.jStr("id") else openingWord }
            ReportTableCell.Slot { LinkButton(text = label, onClick = { r.jLong("id")?.let { navController.navigate(LpgMenu.view(it)) } }) }
        },
        ReportColumn<JsonObject>(stringResource(R.string.lpg_date).uppercase(), ReportColWidth.Fixed(95.dp)) { r, _ -> cellText(r.jStr("vr_date")) },
        ReportColumn<JsonObject>(stringResource(R.string.lpg_type).uppercase(), ReportColWidth.Fixed(120.dp)) { r, _ -> cellText(typeWords[r.jInt("type") ?: 0] ?: r.jStr("type_label")) },
        ReportColumn<JsonObject>(stringResource(R.string.lpg_party).uppercase(), ReportColWidth.Fixed(160.dp)) { r, _ ->
            cellText(r.jStr("customer_name").ifBlank { r.jStr("party_name") }.ifBlank { "-" })
        },
        // What moved, line by line (web :167-175): brand, size, kind × qty.
        ReportColumn<JsonObject>(stringResource(R.string.lpg_cylinders_heading).uppercase(), ReportColWidth.Fixed(220.dp)) { r, _ ->
            val text = r.jObjs("lines").joinToString(", ") { l ->
                val kind = l.jStr("kind")
                if (kind == "item") "${l.jStr("product_name")} ×${lpgQty(l.jNum("qty"), dash = false)}"
                else listOf(l.jStr("brand_name"), l.jStr("size_name"), kindWords[kind] ?: kind)
                    .filter { it.isNotBlank() }.joinToString(" ") + " ×" + lpgQty(l.jNum("qty"), dash = false)
            }.ifBlank { "-" }
            cellText(text, maxLines = 3)
        },
        ReportColumn<JsonObject>(stringResource(R.string.lpg_total).uppercase(), ReportColWidth.Fixed(100.dp), end) { r, _ ->
            cellText(if (r.jNum("total") != 0.0) lpgMoney(r.jNum("total")) else "-", bold = true)
        },
        ReportColumn<JsonObject>(stringResource(R.string.lpg_actions).uppercase(), ReportColWidth.Fixed(96.dp), TextAlign.Center) { r, _ ->
            val id = r.jLong("id")
            val edit = id?.let { LpgMenu.editRoute(r.jInt("type") ?: 0, it, r.jLong("mtm_id") != null) }
            if (id == null || !canChange(r)) {
                ReportTableCell.Empty
            } else {
                ReportTableCell.Slot {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (edit != null) {
                            androidx.compose.material3.IconButton(onClick = { navController.navigate(edit) }) {
                                androidx.compose.material3.Icon(
                                    androidx.compose.material.icons.Icons.Filled.Edit,
                                    contentDescription = editWord,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        androidx.compose.material3.IconButton(onClick = { toDelete = r }) {
                            androidx.compose.material3.Icon(
                                androidx.compose.material.icons.Icons.Filled.Delete,
                                contentDescription = deleteWord,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        },
    )

    LpgShell(stringResource(R.string.lpg_list_title), navController, onLogout, ui) {
        ReportTable(
            columns = columns,
            data = rows.orEmpty(),
            rowKey = { r, i -> r.jLong("id") ?: i.toLong() },
            noDataMessage = stringResource(R.string.lpg_no_vouchers),
            showTable = rows != null,
            reloading = loading && rows != null,
            above = {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Search first in the filter row (web 3d59980d).
                    AppTextField(q, { q = it }, stringResource(R.string.lpg_search), caption = stringResource(R.string.lpg_search_hint))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = type == 0, onClick = { type = 0 }, label = { Text(stringResource(R.string.lpg_all)) })
                        (1..7).forEach { t -> FilterChip(selected = type == t, onClick = { type = t }, label = { Text(typeWords.getValue(t)) }) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppDateField(stringResource(R.string.lpg_from), from, { from = it }, Modifier.weight(1f))
                        AppDateField(stringResource(R.string.lpg_to), to, { to = it }, Modifier.weight(1f))
                    }
                    LpgPartyPicker(party, { party = it }, stringResource(R.string.lpg_party), stringResource(R.string.lpg_any_party))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryButton(text = stringResource(R.string.lpg_search), onClick = { load(1) }, isLoading = loading, modifier = Modifier.weight(1f))
                        SecondaryButton(text = stringResource(R.string.lpg_reset), onClick = { from = null; to = null; party = null; q = ""; load(1) }, modifier = Modifier.weight(1f))
                    }
                    when {
                        error != null && rows == null -> ReportError(error!!, { load(1) })
                        rows == null -> ReportLoading()
                    }
                }
            },
            below = {
                if (rows != null) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        LinkButton(text = stringResource(R.string.lpg_previous), enabled = page > 1 && !loading, onClick = { load(page - 1) })
                        Text(stringResource(R.string.lpg_page_of, page, lastPage, total), style = MaterialTheme.typography.labelMedium)
                        LinkButton(text = stringResource(R.string.lpg_next), enabled = page < lastPage && !loading, onClick = { load(page + 1) })
                    }
                }
            },
        )
    }

    toDelete?.let { row ->
        val deletedText = stringResource(R.string.lpg_deleted)
        AppAlertDialog(
            title = stringResource(R.string.lpg_delete_title),
            message = stringResource(R.string.lpg_delete_message, row.jStr("vr_no").ifBlank { "#" + row.jStr("id") }),
            confirmText = stringResource(R.string.lpg_delete),
            dismissText = stringResource(R.string.lpg_cancel),
            destructive = true,
            isLoading = deleting,
            onDismiss = { if (!deleting) toDelete = null },
            onConfirm = {
                val id = row.jLong("id") ?: return@AppAlertDialog
                deleting = true
                scope.launch {
                    when (val r = api.post("lpg/vouchers/$id/delete")) {
                        is Resource.Success -> { ui.message = deletedText; toDelete = null; load(page) }
                        is Resource.Error -> { ui.fail(r); toDelete = null }
                        Resource.Loading -> Unit
                    }
                    deleting = false
                }
            },
        )
    }
}

// ---- Voucher View ---------------------------------------------------------------

/** One LPG voucher (GET lpg/vouchers/{id}) with Edit and Delete. */
@Composable
fun LpgVoucherViewScreen(navController: NavHostController, onLogout: () -> Unit, id: Long) {
    val api = rememberWebApi()
    val scope = rememberCoroutineScope()
    val ui = remember { LpgUiState() }
    val context = androidx.compose.ui.platform.LocalContext.current
    val session by remember { ServiceLocator.provideSessionManager(context) }.state.collectAsStateWithLifecycle()
    var v by remember { mutableStateOf<JsonObject?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    fun load() = scope.launch {
        when (val r = api.get("lpg/vouchers/$id")) {
            is Resource.Success -> { v = r.data.jPayload(); error = null }
            is Resource.Error -> { error = r.message; ui.expired = r.isUnauthorized }
            Resource.Loading -> Unit
        }
    }
    LaunchedEffect(id) { load() }
    // Back from Edit: the voucher may have changed.
    ReloadOnResume { load() }

    val voucher = v
    LpgShell(stringResource(R.string.lpg_view_title, voucher?.jStr("vr_no").orEmpty()), navController, onLogout, ui) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when {
                voucher == null && error != null -> ReportError(error!!, { load() })
                voucher == null -> ReportLoading()
                else -> {
                    val type = voucher.jInt("type") ?: 0
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(stringResource(lpgTypeLabel(type)), fontWeight = FontWeight.SemiBold)
                            Text("${voucher.jStr("vr_no")}   ${voucher.jStr("vr_date")}")
                            val customer = voucher.jObj("customer")
                            val name = voucher.jStr("party_name").ifBlank { customer?.jStr("name").orEmpty() }
                            if (name.isNotBlank()) Text(stringResource(R.string.lpg_party) + ": " + name)
                            customer?.jStr("mobile")?.takeIf { it.isNotBlank() }?.let { Text(it) }
                            if (voucher.jBool("is_approved")) Text(stringResource(R.string.lpg_approved), color = MaterialTheme.appColors.textOnScreenMuted)
                            voucher.jStr("note").takeIf { it.isNotBlank() }?.let { Text(stringResource(R.string.lpg_note) + ": " + it) }
                        }
                    }
                    SectionHeading(stringResource(R.string.lpg_lines_heading))
                    if (type == 1 || type == 2) {
                        LpgVoucherTable(voucher.jObjs("lines"), sale = type == 2)
                    } else voucher.jObjs("lines").forEach { l ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                val item = l.jStr("item").ifBlank { if (l.jStr("kind") == "damaged") l.jStr("note") else "" }
                                val itemWord = when (item) { "full" -> " · " + stringResource(R.string.lpg_full); "empty" -> " · " + stringResource(R.string.lpg_empty); else -> "" }
                                val what = if (l.jStr("kind") == "item") lpgItemName(l) else "${l.jStr("brand_name")} ${l.jStr("size_name")}"
                                Text("${kindLabel(l.jStr("kind"))}$itemWord: $what × ${lpgQty(l.jNum("qty"), dash = false)}", fontWeight = FontWeight.SemiBold)
                                val parts = buildList {
                                    if (l.jStr("kind") == "item" && l.jNum("rate") != 0.0) add(stringResource(R.string.lpg_rate) + " " + lpgMoney(l.jNum("rate")))
                                    if (l.jNum("gas_rate") != 0.0) add(stringResource(R.string.lpg_gas_rate) + " " + lpgMoney(l.jNum("gas_rate")))
                                    if (l.jNum("cylinder_rate") != 0.0) add(stringResource(R.string.lpg_cylinder_rate) + " " + lpgMoney(l.jNum("cylinder_rate")))
                                    if (l.jNum("charge") != 0.0) add(stringResource(R.string.lpg_charge_per_empty) + " " + lpgMoney(l.jNum("charge")))
                                }
                                if (parts.isNotEmpty()) Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                                if (l.jNum("amount") != 0.0) MoneyRow(stringResource(R.string.lpg_amount), lpgMoney(l.jNum("amount")))
                            }
                        }
                    }
                    if (type == 1 || type == 2 || type == 6) {
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (type == 2) {
                                    MoneyRow(stringResource(R.string.lpg_gas), lpgMoney(voucher.jNum("gas_amount")))
                                    MoneyRow(stringResource(R.string.lpg_cylinder), lpgMoney(voucher.jNum("cylinder_amount")))
                                    MoneyRow(stringResource(R.string.lpg_exchange_charge), lpgMoney(voucher.jNum("exchange_charge")))
                                    MoneyRow(stringResource(R.string.lpg_discount), lpgMoney(voucher.jNum("discount")))
                                }
                                // Accessories (§5a): the API's item_amount, else the item lines' own amounts.
                                val itemAmt = if (voucher.has("item_amount")) voucher.jNum("item_amount")
                                else voucher.jObjs("lines").filter { it.jStr("kind") == "item" }.sumOf { it.jNum("amount") }
                                if (itemAmt != 0.0) MoneyRow(stringResource(R.string.lpg_items_total), lpgMoney(itemAmt))
                                MoneyRow(stringResource(R.string.lpg_total), lpgMoney(voucher.jNum("total")), bold = true)
                                MoneyRow(stringResource(R.string.lpg_paid), lpgMoney(voucher.jNum("paid")))
                                MoneyRow(stringResource(R.string.lpg_due), lpgMoney(voucher.jNum("due")))
                            }
                        }
                    }
                    val owedNow = voucher.jObjs("owed_now")
                    if (owedNow.isNotEmpty()) {
                        Text(
                            stringResource(R.string.lpg_owed_now) + ": " + owedNow.joinToString("   ") { "${it.jStr("size_name")}: ${lpgQty(it.jNum("owed"))}" },
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    val accounts = voucher.jObjs("accounts")
                    if (accounts.isNotEmpty()) {
                        SectionHeading(stringResource(R.string.lpg_accounts))
                        accounts.forEach { a ->
                            Row(Modifier.fillMaxWidth()) {
                                Text(a.jStr("head_name"), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                Text(if (a.jNum("debit") != 0.0) stringResource(R.string.lpg_dr) + " " + lpgMoney(a.jNum("debit")) else stringResource(R.string.lpg_cr) + " " + lpgMoney(a.jNum("credit")), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    val canChange = Permissions.has(session.permissions, LpgMenu.typePermission(type)) && !voucher.jBool("is_approved")
                    val edit = LpgMenu.editRoute(type, id, voucher.jLong("mtm_id") != null)
                    if (canChange && edit != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryButton(text = stringResource(R.string.lpg_edit), onClick = { navController.navigate(edit) }, modifier = Modifier.weight(1f))
                            SecondaryButton(text = stringResource(R.string.lpg_delete), onClick = { confirmDelete = true }, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
    if (confirmDelete) {
        val deletedText = stringResource(R.string.lpg_deleted)
        AppAlertDialog(
            title = stringResource(R.string.lpg_delete_title),
            message = stringResource(R.string.lpg_delete_message, voucher?.jStr("vr_no").orEmpty()),
            confirmText = stringResource(R.string.lpg_delete),
            dismissText = stringResource(R.string.lpg_cancel),
            destructive = true,
            isLoading = deleting,
            onDismiss = { confirmDelete = false },
            onConfirm = {
                deleting = true
                scope.launch {
                    when (val r = api.post("lpg/vouchers/$id/delete")) {
                        is Resource.Success -> { ui.message = deletedText; confirmDelete = false; navController.popBackStack() }
                        is Resource.Error -> { ui.fail(r); confirmDelete = false }
                        Resource.Loading -> Unit
                    }
                    deleting = false
                }
            },
        )
    }
}

/** One row of the sale / refill purchase table: a voucher line, or an other-brand empty's exchange-charge line. */
private class VoucherRow(val line: JsonObject, val empties: MutableList<JsonObject> = mutableListOf(), val chargeLine: Boolean = false)

/**
 * Sale and Refill Purchase lines as one table (web LpgVoucherView, 6 Dec 2026):
 * # / Description / Kind / Qty / Rate / Amount. A sale's returned empties ride
 * under the refill of their size; an other-brand empty's exchange charge is a
 * line of its own right under it, so the refill's amount is the gas only.
 */
@Composable
private fun LpgVoucherTable(all: List<JsonObject>, sale: Boolean) {
    val lines = all.filter { it.jStr("kind") != "item" }
    val itemLines = all.filter { it.jStr("kind") == "item" }
    fun size(l: JsonObject) = l.jStr("pack_size_id").ifBlank { l.jStr("size_name") }
    fun cylLabel(l: JsonObject) = l.jStr("cylinder_name").ifBlank { "${l.jStr("brand_name")} ${l.jStr("size_name")}".trim() }.ifBlank { "#" + l.jStr("lpg_cylinder_id") }
    val rows = lines.filter { it.jStr("kind") != "empty_in" }.map { VoucherRow(it) }.toMutableList()
    lines.filter { it.jStr("kind") == "empty_in" }.forEach { e ->
        val sameSize = rows.filter { it.line.jStr("kind") == "refill" && size(it.line) == size(e) }
        val host = sameSize.firstOrNull { it.empties.isEmpty() } ?: sameSize.firstOrNull()
        if (host != null) host.empties += e else rows += VoucherRow(e)
    }
    val table = (rows + itemLines.map { VoucherRow(it) }).flatMap { r ->
        listOf(r) + r.empties.filter { it.jNum("amount") != 0.0 }.map { VoucherRow(it, chargeLine = true) }
    }

    val gasWord = stringResource(R.string.lpg_gas)
    val cylWord = stringResource(R.string.lpg_cylinder)
    val chargeWord = stringResource(R.string.lpg_exchange_charge)
    val emptyWord = stringResource(R.string.lpg_empty_received_line)
    val newCylWord = stringResource(R.string.lpg_new_cylinder)
    val kindWords = mapOf(
        "refill" to stringResource(R.string.lpg_kind_refill),
        "cylinder_only" to stringResource(R.string.lpg_kind_cylinder_only),
        "empty_in" to stringResource(if (sale) R.string.lpg_kind_empty_back else R.string.lpg_kind_empty_in),
        "empty_out" to stringResource(R.string.lpg_kind_empty_out),
        "full_in" to stringResource(R.string.lpg_kind_full_in),
        "full_out" to stringResource(R.string.lpg_kind_full_out),
        "item" to stringResource(R.string.lpg_kind_item),
    )
    val end = TextAlign.End
    val columns = listOf(
        ReportColumn<VoucherRow>("#", ReportColWidth.Fixed(32.dp)) { _, i -> cellText("${i + 1}") },
        ReportColumn<VoucherRow>(stringResource(R.string.lpg_description).uppercase(), ReportColWidth.Fixed(190.dp)) { r, _ ->
            val l = r.line
            val title = when {
                r.chargeLine -> chargeWord
                l.jStr("kind") == "item" -> lpgItemName(l)
                else -> cylLabel(l)
            }
            val subs = buildList {
                if (r.chargeLine) add("$emptyWord: ${cylLabel(l)}")
                else if (l.jStr("kind") != "item") {
                    val parts = listOf(gasWord to l.jNum("gas_rate"), cylWord to l.jNum("cylinder_rate"), chargeWord to l.jNum("charge")).filter { it.second != 0.0 }
                    if (parts.size > 1) add(parts.joinToString(" + ") { "${it.first} ${lpgMoney(it.second)}" })
                    r.empties.forEach { e -> add("$emptyWord: ${cylLabel(e)} × ${lpgQty(e.jNum("qty"), dash = false)}") }
                }
            }
            ReportTableCell.Slot {
                Column {
                    Text(title, style = MaterialTheme.typography.bodySmall)
                    subs.forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted) }
                }
            }
        },
        ReportColumn<VoucherRow>(stringResource(R.string.lpg_kind).uppercase(), ReportColWidth.Fixed(110.dp)) { r, _ ->
            val k = r.line.jStr("kind")
            cellText(if (r.chargeLine) chargeWord else if (k == "package") newCylWord else kindWords[k] ?: k, maxLines = 2)
        },
        ReportColumn<VoucherRow>(stringResource(R.string.lpg_qty).uppercase(), ReportColWidth.Fixed(56.dp), end) { r, _ ->
            val unit = r.line.jStr("unit_name").takeIf { r.line.jStr("kind") == "item" && it.isNotBlank() }?.let { " $it" }.orEmpty()
            cellText(lpgQty(r.line.jNum("qty"), dash = false) + unit)
        },
        ReportColumn<VoucherRow>(stringResource(R.string.lpg_rate).uppercase(), ReportColWidth.Fixed(90.dp), end) { r, _ ->
            val l = r.line
            val amount = l.jNum("amount")
            val rate = when {
                r.chargeLine -> amount / (l.jNum("qty").takeIf { it != 0.0 } ?: 1.0)
                l.jStr("kind") == "item" -> l.jNum("rate").takeIf { it != 0.0 } ?: l.jNum("gas_rate")
                else -> l.jNum("gas_rate") + l.jNum("cylinder_rate") + l.jNum("charge")
            }
            cellText(if (amount != 0.0 && rate != 0.0) lpgMoney(rate) else "—")
        },
        ReportColumn<VoucherRow>(stringResource(R.string.lpg_amount).uppercase(), ReportColWidth.Fixed(100.dp), end) { r, _ ->
            val amount = r.line.jNum("amount")
            cellText(if (amount != 0.0) lpgMoney(amount) else "—", bold = true)
        },
    )
    ReportTable(columns = columns, data = table, scrollable = false, noDataMessage = stringResource(R.string.lpg_none))
}

/**
 * The sales invoice's quick customer (web QuickCustomerModal): name, mobile and
 * address, saved as a Customer (type 1); the new ledger is found by mobile or
 * name and handed back so the sale picks it.
 */
@Composable
private fun LpgQuickCustomerDialog(onDismiss: () -> Unit, onSaved: (LedgerDropdownItem) -> Unit, ui: LpgUiState) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val customers = remember { ServiceLocator.provideCustomerRepository(context) }
    val ledgers = remember { ServiceLocator.provideLedgerRepository(context) }
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    val need = stringResource(R.string.lpg_new_customer_need)
    val notFound = stringResource(R.string.lpg_new_customer_not_found)
    com.example.cashbookbd.ui.components.AppDialog(
        title = stringResource(R.string.lpg_new_customer_title),
        confirmText = stringResource(R.string.lpg_save),
        dismissText = stringResource(R.string.lpg_cancel),
        isLoading = saving,
        dismissOnOutside = false,
        onDismiss = onDismiss,
        onConfirm = confirm@{
            if (name.isBlank() || mobile.isBlank() || address.isBlank()) { ui.message = need; return@confirm }
            saving = true
            scope.launch {
                val n = com.example.cashbookbd.data.repository.NewCustomer(
                    typeId = "1", name = name.trim(), address = address.trim(), mobile = mobile.trim(), ledgerPage = "", nationalId = "",
                )
                when (val r = customers.storeCustomer(n)) {
                    is Resource.Success -> {
                        val found = (ledgers.searchLedgers(mobile.trim(), "3") as? Resource.Success)?.data
                            ?.firstOrNull { it.mobile?.trim() == mobile.trim() || it.name.trim().equals(name.trim(), ignoreCase = true) }
                        ui.message = r.data
                        if (found != null) onSaved(found) else { ui.message = notFound; onDismiss() }
                    }
                    is Resource.Error -> ui.fail(r)
                    Resource.Loading -> Unit
                }
                saving = false
            }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTextField(name, { name = it }, stringResource(R.string.lpg_customer_name))
            AppTextField(mobile, { mobile = it }, stringResource(R.string.lpg_mobile), keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone)
            AppTextField(address, { address = it }, stringResource(R.string.lpg_address))
        }
    }
}
