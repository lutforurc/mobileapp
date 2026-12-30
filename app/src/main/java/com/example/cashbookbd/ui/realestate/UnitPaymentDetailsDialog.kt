package com.example.cashbookbd.ui.realestate

import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.cashbookbd.R
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.DateFormat
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonObject

/**
 * One unit-sale payment, read only -- the Receive Register's eye button
 * (web UnitSalePaymentList, a6bdc3f1 + 559bd9ae). The header is drawn in the
 * theme's button colour with the amount, receipt no and a status badge; empty
 * facts are left out, and the note sits in its own section.
 */
@Composable
fun UnitPaymentDetailsDialog(row: JsonObject, onDismiss: () -> Unit) {
    fun text(key: String): String =
        row.get(key)?.takeUnless { it.isJsonNull }?.asString?.trim().orEmpty()

    val collected = text("status") == "CONFIRMED"
    val status = if (collected) stringResource(R.string.unit_payment_collected) else humanizeEnum(text("cheque_collect_status"))
    val facts = listOf(
        stringResource(R.string.unit_payment_date) to DateFormat.dayMonthYearLocal(text("payment_date"), ""),
        stringResource(R.string.unit_payment_for) to humanizeEnum(text("payment_type")),
        stringResource(R.string.unit_payment_mode) to humanizeEnum(text("payment_mode")),
        stringResource(R.string.unit_payment_ref_no) to text("reference_no"),
        stringResource(R.string.unit_payment_bank_name) to text("bank_name"),
        stringResource(R.string.unit_payment_branch_name) to text("branch_name"),
        stringResource(R.string.unit_payment_collect_date) to DateFormat.dayMonthYearLocal(text("cheque_collect_date"), ""),
    ).filter { (_, v) -> v.isNotBlank() && v != "-" }
    val note = text("note")
    val onHeader = MaterialTheme.appColors.onAction

    // The screen's full width, square, like every pop-up (owner, 30 Dec 2026).
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RectangleShape, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.appColors.buttonFill)
                        .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(Modifier.weight(1f).padding(top = 4.dp)) {
                        Text(
                            stringResource(R.string.unit_payment_details),
                            style = MaterialTheme.typography.labelSmall,
                            color = onHeader.copy(alpha = 0.75f),
                        )
                        Text(
                            "৳ " + AmountFormat.format(text("amount").toDoubleOrNull() ?: 0.0),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = AppFontWeight.Bold,
                            color = onHeader,
                        )
                        Text(
                            text("receipt_no").ifBlank { "-" },
                            style = MaterialTheme.typography.bodySmall,
                            color = onHeader.copy(alpha = 0.75f),
                            maxLines = 1,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.unit_payment_close), tint = onHeader)
                        }
                        if (status.isNotBlank()) {
                            Text(
                                status,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = AppFontWeight.Bold,
                                color = if (collected) Color(0xFF047857) else Color(0xFFB45309),
                                modifier = Modifier
                                    .background(Color.White, RoundedCornerShape(50))
                                    .padding(horizontal = 10.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                // Two facts a line, as the web's two-column grid.
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    facts.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            pair.forEach { (label, value) -> Fact(label, value, Modifier.weight(1f)) }
                            if (pair.size == 1) Column(Modifier.weight(1f)) {}
                        }
                    }
                }
                if (note.isNotBlank()) {
                    HorizontalDivider()
                    Fact(stringResource(R.string.unit_payment_note), note, Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
                }
            }
        }
    }
}

@Composable
private fun Fact(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = AppFontWeight.SemiBold)
    }
}

/** "PENDING_COLLECTION" -> "Pending Collection", the web's humanizeEnumText. */
private fun humanizeEnum(value: String): String =
    value.split('_', ' ').filter { it.isNotBlank() }
        .joinToString(" ") { w -> w.lowercase().replaceFirstChar { it.uppercase() } }
