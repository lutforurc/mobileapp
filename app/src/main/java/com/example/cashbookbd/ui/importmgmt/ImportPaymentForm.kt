package com.example.cashbookbd.ui.importmgmt

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cashbookbd.R
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jLong
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.session.Permissions
import com.example.cashbookbd.ui.components.AppDateField
import com.example.cashbookbd.ui.components.AppDialog
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.FormMessage
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SearchableLedgerDropdown
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.components.VoucherViewDialog
import com.example.cashbookbd.ui.reports.kitMoney
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.asTint
import com.google.gson.JsonObject
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * Add and cancel an import file's payment (web ImportPaymentsTab's
 * ImportPaymentModal / ImportPaymentCancelModal), behind the web's
 * `import.payment.manage`. The form asks the server what voucher it would
 * write (`import/file/payment-preview/{id}`) once typing pauses; Save
 * (`import/file/payments/{id}`) is offered only on a fresh preview with no
 * blocker. Cancel (`import/payment/cancel/{paymentId}`) needs a reason and
 * keeps the row, struck through. Words are the web's English.
 */

internal const val IMPORT_PAYMENT_PERMISSION = "import.payment.manage"

private val ADD_PAYMENT_TYPES = listOf(
    "lc_payment" to "LC Payment",
    "tt" to "TT",
    "margin" to "LC Margin",
    "margin_adjust" to "Margin Adjust",
    "bank_charge" to "Bank Charge",
)

private val TYPE_HINTS = mapOf(
    "lc_payment" to "Pays the supplier through the LC from a bank.",
    "tt" to "Pays the supplier directly by telegraphic transfer.",
    "margin" to "Money the bank keeps against the LC. It is still yours, not yet a payment to the supplier.",
    "margin_adjust" to "Uses the margin the bank holds to pay the supplier. No bank or cash moves.",
    "bank_charge" to "LC-related bank charges: an expense of the period, not part of the stock cost.",
)

private val BLOCKER_WORDS = mapOf(
    "no_supplier" to "The file has no supplier.",
    "no_rate" to "The file has no exchange rate.",
    "missing_source" to "Select the bank or cash head the money is paid from.",
    "amount_zero" to "Enter an amount above zero.",
    "over_payment" to "This takes the paid amount above the file's total. Check before saving.",
    "period_closed" to "This date falls in a closed year.",
    "settings_missing" to "Import Settings are not complete (LC margin, bank charge or exchange gain/loss head).",
)

/** Types that may be paid in taka as well as in the file's currency. */
private val BDT_ALLOWED = setOf("margin", "bank_charge")

/** A warning the server sends among the blockers; it does not stop the save. */
private val SOFT_BLOCKERS = setOf("over_payment")

/** These settle the supplier at the file's rate, so the rate gap is an exchange gain or loss. */
private val FX_TYPES = setOf("lc_payment", "tt", "margin_adjust")

/**
 * The Payments view of a file: Add Payment (with permission), the saved
 * message with its View voucher button, the list with a Cancel per active
 * payment, and the two dialogs. [onChanged] reloads the file's details.
 */
@Composable
internal fun ImportPaymentsPanel(
    fileId: Long,
    file: JsonObject,
    payments: List<JsonObject>,
    onVoucher: (com.example.cashbookbd.ui.components.VoucherRef) -> Unit,
    onChanged: () -> Unit,
) {
    val context = LocalContext.current
    val sessionManager = remember { ServiceLocator.provideSessionManager(context) }
    val session by sessionManager.state.collectAsStateWithLifecycle()
    val canManage = Permissions.has(session.permissions, IMPORT_PAYMENT_PERMISSION)
    var adding by remember { mutableStateOf(false) }
    var cancelling by remember { mutableStateOf<JsonObject?>(null) }
    var done by remember { mutableStateOf<String?>(null) }
    var savedVoucher by remember { mutableStateOf<String?>(null) }
    var openVoucher by remember { mutableStateOf<com.example.cashbookbd.ui.components.VoucherRef?>(null) }
    openVoucher?.let { VoucherViewDialog(voucher = it, onDismiss = { openVoucher = null }) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (canManage) {
            PrimaryButton(
                text = "Add Payment",
                onClick = { done = null; savedVoucher = null; adding = true },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                "Allowed at every stage, also after posting. The supplier is always settled at the file's exchange rate.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.appColors.textOnScreenMuted,
            )
        }
        done?.let { msg ->
            FormMessage(text = msg, isError = false)
            savedVoucher?.takeIf { it.isNotBlank() }?.let { vr ->
                SecondaryButton(
                    text = "${stringResource(R.string.voucher_view_open)} $vr",
                    onClick = {
                        // The save names only the number; the reloaded list has the voucher's id.
                        val id = payments.firstOrNull { it.jStr("vr_no") == vr }?.jLong("main_trx_id") ?: 0L
                        openVoucher = com.example.cashbookbd.ui.components.VoucherRef(vr, id)
                    },
                    compact = true,
                )
            }
        }
        ImportPaymentsList(
            payments = payments,
            onVoucher = onVoucher,
            onCancel = if (canManage) ({ p -> done = null; savedVoucher = null; cancelling = p }) else null,
        )
    }

    if (adding) {
        ImportAddPaymentDialog(
            fileId = fileId,
            file = file,
            onDismiss = { adding = false },
            onSaved = { vrNo, message ->
                adding = false
                savedVoucher = vrNo
                done = message
                onChanged()
            },
        )
    }
    cancelling?.let { p ->
        ImportCancelPaymentDialog(
            payment = p,
            onDismiss = { cancelling = null },
            onCancelled = { message ->
                cancelling = null
                done = message
                onChanged()
            },
        )
    }
}

/** A number for a field: no trailing zeros ("110.5000" → "110.5"); blank or 0 → "". */
private fun fieldNumber(raw: String): String {
    val v = raw.trim().toBigDecimalOrNull() ?: return ""
    if (v.signum() == 0) return ""
    return v.stripTrailingZeros().toPlainString()
}

/** Add a payment: the voucher it will write is previewed by the server as the form changes. */
@Composable
internal fun ImportAddPaymentDialog(
    fileId: Long,
    file: JsonObject,
    onDismiss: () -> Unit,
    onSaved: (vrNo: String, message: String) -> Unit,
) {
    val context = LocalContext.current
    val api = remember { ServiceLocator.provideWebApi(context) }
    val ledgers = remember { ServiceLocator.provideLedgerRepository(context) }
    val transactions = remember { ServiceLocator.provideTransactionRepository(context) }
    val sessionManager = remember { ServiceLocator.provideSessionManager(context) }
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.appColors

    val fileCurrency = file.jStr("currency").ifBlank { "USD" }
    val fileRate = fieldNumber(file.jStr("fx_rate"))
    val lcBankId = file.jStr("lc_bank_coa4_id")

    var type by remember { mutableStateOf("lc_payment") }
    var date by remember {
        mutableStateOf(SimpleDate.fromDisplay(sessionManager.state.value.settings?.transactionDate) ?: SimpleDate.today())
    }
    var currency by remember { mutableStateOf(fileCurrency) }
    var amount by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf(fileRate) }
    var fromBank by remember { mutableStateOf(true) }
    var bank by remember { mutableStateOf<SelectorOption?>(null) }
    var other by remember { mutableStateOf<LedgerDropdownItem?>(null) }
    var note by remember { mutableStateOf("") }
    var banks by remember { mutableStateOf<List<SelectorOption>>(emptyList()) }

    var preview by remember { mutableStateOf<JsonObject?>(null) }
    var previewKey by remember { mutableStateOf("") }
    var previewing by remember { mutableStateOf(false) }
    var previewError by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }

    // The same bank list the Bank Payment screen offers; the file's LC bank is
    // the usual source, preset once the list holds it.
    LaunchedEffect(Unit) {
        (transactions.fetchBankAccounts() as? Resource.Success)?.data?.let { list ->
            banks = list
            if (bank == null && lcBankId.isNotBlank()) bank = list.firstOrNull { it.id == lcBankId }
        }
    }

    val needsSource = type != "margin_adjust"
    val isBdt = currency == "BDT"
    val sourceId = when {
        !needsSource -> ""
        fromBank -> bank?.id.orEmpty()
        else -> other?.id?.toString().orEmpty()
    }
    val params: Map<String, String> = linkedMapOf(
        "payment_type" to type,
        "payment_date" to date.toApi(),
        "currency" to currency,
        "amount_foreign" to amount.trim(),
        "payment_rate" to if (isBdt) "1" else rate.trim(),
        "source_coa4_id" to sourceId,
        "note" to note,
    )
    val key = params.toString()
    val amountOk = (amount.trim().toDoubleOrNull() ?: 0.0) > 0

    // Ask the server what this payment would post, once typing pauses. A newer
    // key cancels the older wait (and its request) through the effect itself.
    LaunchedEffect(key, fileId) {
        if (!amountOk) {
            preview = null
            previewKey = ""
            previewError = null
            previewing = false
            return@LaunchedEffect
        }
        delay(400)
        previewing = true
        when (val r = api.get("import/file/payment-preview/$fileId", params)) {
            is Resource.Success -> {
                preview = r.data.jPayload()
                previewKey = key
                previewError = null
            }
            is Resource.Error -> previewError = r.message
            Resource.Loading -> Unit
        }
        previewing = false
    }

    val blockers = preview?.jObjs("blockers").orEmpty()
    val hard = blockers.filter { it.jStr("code") !in SOFT_BLOCKERS }
    val soft = blockers.filter { it.jStr("code") in SOFT_BLOCKERS }
    val lines = preview?.jObjs("lines").orEmpty()
    val fresh = preview != null && previewKey == key && !previewing
    val say: (JsonObject) -> String = { b -> BLOCKER_WORDS[b.jStr("code")] ?: b.jStr("message").ifBlank { b.jStr("code") } }

    val confirm: () -> Unit = {
        saving = true
        saveError = null
        scope.launch {
            val body = JsonObject().apply { params.forEach { (k, v) -> addProperty(k, v) } }
            when (val r = api.post("import/file/payments/$fileId", body)) {
                is Resource.Success -> {
                    val vrNo = r.data.jPayload().jStr("vr_no")
                    onSaved(vrNo, if (vrNo.isBlank()) "Payment saved." else "Payment saved. Voucher $vrNo")
                }
                is Resource.Error -> saveError = r.message
                Resource.Loading -> Unit
            }
            saving = false
        }
    }

    AppDialog(
        title = "Add Payment",
        confirmText = "Save Payment",
        onConfirm = confirm,
        onDismiss = onDismiss,
        dismissText = "Close",
        isLoading = saving,
        confirmEnabled = !saving && fresh && hard.isEmpty(),
        dismissOnOutside = false,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val typeOptions = ADD_PAYMENT_TYPES.map { (id, label) -> SelectorOption(id, label) }
            AppSelectDropdown(
                label = "Payment Type",
                options = typeOptions,
                selected = typeOptions.firstOrNull { it.id == type },
                onSelected = { o ->
                    type = o.id
                    // Only margin and bank charge may be in taka.
                    if (o.id !in BDT_ALLOWED && currency == "BDT") {
                        currency = fileCurrency
                        rate = fileRate
                    }
                },
            )
            AppDateField(label = "Date", date = date, onPicked = { date = it })
            val currencies = buildList {
                add(fileCurrency)
                if (type in BDT_ALLOWED && fileCurrency != "BDT") add("BDT")
            }.map { SelectorOption(it, it) }
            AppSelectDropdown(
                label = "Currency",
                options = currencies,
                selected = currencies.firstOrNull { it.id == currency },
                onSelected = { o ->
                    currency = o.id
                    rate = if (o.id == "BDT") "1" else fileRate
                },
            )
            AppTextField(
                value = amount,
                onValueChange = { amount = it },
                label = "Amount",
                keyboardType = KeyboardType.Decimal,
            )
            AppTextField(
                value = if (isBdt) "1" else rate,
                onValueChange = { rate = it },
                label = "Payment Rate",
                enabled = !isBdt,
                keyboardType = KeyboardType.Decimal,
            )
            if (!isBdt) {
                Text("File rate: ${fileRate.ifBlank { "-" }}", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
            }
            if (needsSource) {
                val kinds = listOf(SelectorOption("bank", "Bank"), SelectorOption("other", "Cash or other head"))
                AppSelectDropdown(
                    label = "Pay From",
                    options = kinds,
                    selected = kinds[if (fromBank) 0 else 1],
                    onSelected = { o ->
                        fromBank = o.id == "bank"
                        bank = null
                        other = null
                    },
                )
                if (fromBank) {
                    AppSelectDropdown(
                        label = "Paid From (Head)",
                        options = banks,
                        selected = bank,
                        onSelected = { bank = it },
                        placeholder = "Select bank account",
                    )
                } else {
                    SearchableLedgerDropdown(
                        selectedLedger = other,
                        onLedgerSelected = { other = it },
                        searchLedgers = { q -> ledgers.searchLedgers(q) },
                        label = "Paid From (Head)",
                        onCleared = { other = null },
                    )
                }
            }
            AppTextField(value = note, onValueChange = { note = it }, label = "Note")
            TYPE_HINTS[type]?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = colors.textMuted) }

            Text("Voucher Preview", style = MaterialTheme.typography.titleSmall, fontWeight = AppFontWeight.SemiBold)
            val p = preview
            when {
                !amountOk -> Text("Enter an amount to see the voucher.", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                p == null && previewError != null -> FormMessage(text = previewError, isError = true)
                p == null -> Text("Loading…", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                else -> Column(
                    modifier = Modifier.fillMaxWidth().then(if (fresh) Modifier else Modifier.background(colors.cardMuted.asTint())),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    previewError?.let { FormMessage(text = it, isError = true) }
                    hard.forEach { FormMessage(text = say(it), isError = true) }
                    soft.forEach { b ->
                        Text(
                            say(b),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.text,
                            modifier = Modifier.fillMaxWidth().background(colors.warning.asTint()).padding(horizontal = 10.dp, vertical = 8.dp),
                        )
                    }
                    if (lines.isNotEmpty()) PreviewLines(lines)
                    // Above the file's rate is a loss, below it a gain (web fxTone).
                    val payRate = params["payment_rate"]?.toDoubleOrNull() ?: 0.0
                    val baseRate = fileRate.toDoubleOrNull() ?: 0.0
                    val fxDiff = kotlin.math.abs(p.jNum("fx_diff_bdt"))
                    if (type in FX_TYPES && payRate > 0 && baseRate > 0 && kotlin.math.abs(payRate - baseRate) >= 0.00005 && fxDiff > 0) {
                        val loss = payRate > baseRate
                        Text(
                            "${if (loss) "Exchange loss" else "Exchange gain"}: ${kitMoney(fxDiff)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = AppFontWeight.SemiBold,
                            color = if (loss) colors.danger else colors.success,
                        )
                    }
                    p.jStr("vr_prefix").takeIf { it.isNotBlank() }?.let {
                        Text("Voucher series: $it", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                    }
                }
            }
            saveError?.let { FormMessage(text = it, isError = true) }
        }
    }
}

/** The previewed voucher's legs: head, debit, credit, and the total row. */
@Composable
private fun PreviewLines(lines: List<JsonObject>) {
    val colors = MaterialTheme.appColors
    val money: (Double) -> String = { if (it == 0.0) "" else kitMoney(it) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val row: @Composable (String, String, String, Boolean) -> Unit = { head, dr, cr, bold ->
                val weight = if (bold) AppFontWeight.SemiBold else null
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(head, style = MaterialTheme.typography.bodySmall, fontWeight = weight, modifier = Modifier.weight(1f))
                    Text(dr, style = MaterialTheme.typography.bodySmall, fontWeight = weight, textAlign = TextAlign.End, modifier = Modifier.width(88.dp))
                    Text(cr, style = MaterialTheme.typography.bodySmall, fontWeight = weight, textAlign = TextAlign.End, modifier = Modifier.width(88.dp))
                }
            }
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("Head", style = MaterialTheme.typography.labelSmall, color = colors.textMuted, modifier = Modifier.weight(1f))
                Text("Debit", style = MaterialTheme.typography.labelSmall, color = colors.textMuted, textAlign = TextAlign.End, modifier = Modifier.width(88.dp))
                Text("Credit", style = MaterialTheme.typography.labelSmall, color = colors.textMuted, textAlign = TextAlign.End, modifier = Modifier.width(88.dp))
            }
            lines.forEach { l ->
                row(l.jStr("head_name").ifBlank { "#${l.jStr("coa4_id")}" }, money(l.jNum("debit")), money(l.jNum("credit")), false)
            }
            val dr = Math.round(lines.sumOf { it.jNum("debit") } * 100) / 100.0
            val cr = Math.round(lines.sumOf { it.jNum("credit") } * 100) / 100.0
            row("Total", kitMoney(dr), kitMoney(cr), true)
        }
    }
}

/** Cancel a payment: a reason is required; the voucher is marked cancelled, never removed. */
@Composable
internal fun ImportCancelPaymentDialog(
    payment: JsonObject,
    onDismiss: () -> Unit,
    onCancelled: (message: String) -> Unit,
) {
    val context = LocalContext.current
    val api = remember { ServiceLocator.provideWebApi(context) }
    val scope = rememberCoroutineScope()
    var reason by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val label = payment.jStr("vr_no").ifBlank { "#${payment.jStr("id")}" }

    AppDialog(
        title = "Cancel Payment $label",
        confirmText = "Cancel",
        onConfirm = {
            busy = true
            error = null
            scope.launch {
                val body = JsonObject().apply { addProperty("reason", reason.trim()) }
                when (val r = api.post("import/payment/cancel/${payment.jStr("id")}", body)) {
                    is Resource.Success -> onCancelled(r.data.jStr("message").ifBlank { "Payment cancelled" })
                    is Resource.Error -> error = r.message
                    Resource.Loading -> Unit
                }
                busy = false
            }
        },
        onDismiss = onDismiss,
        dismissText = "Close",
        destructive = true,
        isLoading = busy,
        confirmEnabled = !busy && reason.isNotBlank(),
        dismissOnOutside = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "The voucher is marked cancelled and stays on record; the due goes back up.",
                style = MaterialTheme.typography.bodySmall,
            )
            AppTextField(value = reason, onValueChange = { reason = it }, label = "Reason")
            error?.let { FormMessage(text = it, isError = true) }
        }
    }
}
