package com.example.cashbookbd.ui.importmgmt

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.StatusChip
import com.example.cashbookbd.ui.components.StatusTone
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.kitMoneyDash
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonObject

/*
 * An import file's payments and the vouchers it posted, read-only (web
 * ImportPaymentsTab / ImportVouchersSection). Both ride the file's
 * `import/file/details/{id}` answer (`payments`, `vouchers`). A voucher
 * number opens the voucher popup. Adding a payment and cancelling one are in
 * ImportPaymentForm.kt; [onCancel] puts a Cancel on each active payment.
 */

private val PAYMENT_TYPES = mapOf(
    "lc_payment" to "LC Payment",
    "tt" to "TT",
    "margin" to "LC Margin",
    "margin_adjust" to "Margin Adjust",
    "bank_charge" to "Bank Charge",
)

/** These settle the supplier at the file's rate, so the rate gap is an exchange gain or loss. */
private val FX_PAYMENT_TYPES = setOf("lc_payment", "tt", "margin_adjust")

private val VOUCHER_ROLES = mapOf(
    "purchase" to "Purchase",
    "cost" to "Cost Journal",
    "late_cost" to "Late Cost",
    "reverse" to "Reversal",
    "payment" to "Payment",
)

private fun ledgerDay(value: String): String =
    SimpleDate.fromApi(value.take(10))?.toDisplay() ?: value.ifBlank { "-" }

/** A rate as the web prints it: up to four places, no trailing zeros; 0 → "-". */
private fun rate(v: Double): String =
    if (v == 0.0) "-" else java.math.BigDecimal.valueOf(v).setScale(4, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

@Composable
private fun VoucherLink(vrNo: String, mainTrxId: Long, onVoucher: (com.example.cashbookbd.ui.components.VoucherRef) -> Unit) {
    if (vrNo.isBlank()) {
        Text("-", style = MaterialTheme.typography.bodySmall)
        return
    }
    Text(
        vrNo,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary,
        textDecoration = TextDecoration.Underline,
        fontWeight = AppFontWeight.SemiBold,
        modifier = Modifier.clickable { onVoucher(com.example.cashbookbd.ui.components.VoucherRef(vrNo, mainTrxId)) },
    )
}

@Composable
private fun LabelValue(label: String, value: String, modifier: Modifier = Modifier, valueColor: androidx.compose.ui.graphics.Color? = null) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted)
        Text(value, style = MaterialTheme.typography.bodySmall, color = valueColor ?: MaterialTheme.appColors.text)
    }
}

/** The file's payments: type, date, amount, rate, BDT, exchange gain or loss, head, voucher, status. */
@Composable
internal fun ImportPaymentsList(payments: List<JsonObject>, onVoucher: (com.example.cashbookbd.ui.components.VoucherRef) -> Unit, onCancel: ((JsonObject) -> Unit)? = null) {
    val colors = MaterialTheme.appColors
    if (payments.isEmpty()) {
        Text("No payment yet", style = MaterialTheme.typography.bodySmall, color = colors.textMuted, modifier = Modifier.padding(8.dp))
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        payments.forEach { p ->
            val cancelled = p.jStr("status") == "cancelled"
            val type = p.jStr("payment_type")
            val strike = if (cancelled) TextDecoration.LineThrough else null
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusChip(text = PAYMENT_TYPES[type] ?: type.ifBlank { "-" }, tone = StatusTone.Primary, compact = true)
                        Text(ledgerDay(p.jStr("payment_date")), style = MaterialTheme.typography.labelSmall, color = colors.textMuted, modifier = Modifier.weight(1f))
                        StatusChip(
                            text = if (cancelled) "Cancelled" else "Active",
                            tone = if (cancelled) StatusTone.Danger else StatusTone.Success,
                            compact = true,
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Amount", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                            Text(
                                "${kitMoneyDash(p.jNum("amount_foreign"))} ${p.jStr("currency")}".trim(),
                                style = MaterialTheme.typography.bodySmall,
                                textDecoration = strike,
                            )
                        }
                        LabelValue("Payment Rate", rate(p.jNum("payment_rate")), Modifier.weight(1f))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Amount (BDT)", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                            Text(kitMoneyDash(p.jNum("amount_bdt")), style = MaterialTheme.typography.bodySmall, textDecoration = strike)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Above the file's rate is a loss, below it a gain (web fxTone).
                        val diff = p.jNum("payment_rate") - p.jNum("file_rate")
                        val fxAmount = p.jNum("fx_diff_bdt")
                        val (fxText, fxColor) = when {
                            type !in FX_PAYMENT_TYPES || kotlin.math.abs(diff) < 0.00005 || fxAmount == 0.0 -> "-" to null
                            diff > 0 -> "Loss ${kitMoneyDash(kotlin.math.abs(fxAmount))}" to colors.danger
                            else -> "Gain ${kitMoneyDash(kotlin.math.abs(fxAmount))}" to colors.success
                        }
                        LabelValue("Exchange Gain/Loss", fxText, Modifier.weight(1f), fxColor)
                        val head = p.jStr("source_head_name").ifBlank {
                            p.jStr("source_coa4_id").takeIf { it.isNotBlank() }?.let { "#$it" } ?: "-"
                        }
                        LabelValue("Paid From (Head)", head, Modifier.weight(1f))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Vr. No.", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                            VoucherLink(p.jStr("vr_no"), p.jStr("main_trx_id").toLongOrNull() ?: 0L, onVoucher)
                        }
                    }
                    val reason = p.jStr("cancel_reason")
                    if (cancelled && reason.isNotBlank()) {
                        Text(reason, style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                    }
                    if (!cancelled && onCancel != null) {
                        com.example.cashbookbd.ui.components.LinkButton(
                            text = "Cancel",
                            onClick = { onCancel(p) },
                            color = colors.danger,
                            modifier = Modifier.align(Alignment.End),
                        )
                    }
                }
            }
        }
    }
}

/** The vouchers the file wrote: role, number, date, amount. */
@Composable
internal fun ImportVouchersList(vouchers: List<JsonObject>, onVoucher: (com.example.cashbookbd.ui.components.VoucherRef) -> Unit) {
    val colors = MaterialTheme.appColors
    if (vouchers.isEmpty()) {
        Text("No voucher yet", style = MaterialTheme.typography.bodySmall, color = colors.textMuted, modifier = Modifier.padding(8.dp))
        return
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            vouchers.forEach { v ->
                val role = v.jStr("role")
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(VOUCHER_ROLES[role] ?: role.ifBlank { "-" }, style = MaterialTheme.typography.bodySmall, fontWeight = AppFontWeight.SemiBold)
                        Text(ledgerDay(v.jStr("vr_date")), style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                    }
                    Column(modifier = Modifier.weight(1f)) { VoucherLink(v.jStr("vr_no"), v.jStr("main_trx_id").toLongOrNull() ?: 0L, onVoucher) }
                    Text(kitMoneyDash(v.jNum("amount")), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
