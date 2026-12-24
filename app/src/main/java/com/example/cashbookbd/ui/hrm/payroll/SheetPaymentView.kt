package com.example.cashbookbd.ui.hrm.payroll

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.FieldFrame
import com.example.cashbookbd.ui.components.FieldTextInput
import com.example.cashbookbd.ui.components.FormMessage
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.RowIconButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors

/** One payable line of a generated sheet: what it pays and what is still due. */
data class PayLine(
    val id: Long,
    val serial: String,
    val name: String,
    val designation: String,
    val days: String,
    val amount: Double,
    val paid: Double,
) {
    val due: Double get() = maxOf(amount - paid, 0.0)
}

/**
 * The web's payment selection (SalaryPaymentSelectionModal.tsx /
 * FestivalBonusPaymentSelectionModal.tsx): tick the employees to pay, each
 * line's amount prefilled with its due and editable down to a part payment.
 * A line with nothing due cannot be ticked; an amount over the due blocks the
 * Pay button, exactly as the web's invalid-selection check.
 */
@Composable
fun SheetPaymentView(
    title: String,
    subtitle: String,
    amountLabel: String,
    lines: List<PayLine>,
    isPaying: Boolean,
    message: String?,
    error: String?,
    onBack: () -> Unit,
    onPay: (List<Pair<Long, Double>>) -> Unit,
) {
    val selected = remember(lines) { mutableStateListOf<Long>() }
    val amounts = remember(lines) {
        mutableStateMapOf<Long, String>().apply { lines.forEach { put(it.id, it.due.compactNumber()) } }
    }
    val payable = lines.filter { it.due > 0 }
    val allSelected = payable.isNotEmpty() && payable.all { it.id in selected }
    val chosen = selected.mapNotNull { id -> lines.firstOrNull { it.id == id } }
    val invalid = chosen.any { line ->
        val pay = amounts[line.id]?.toDoubleOrNull() ?: 0.0
        pay <= 0.0 || pay > line.due + 0.0001
    }
    val selectedTotal = chosen.sumOf { (amounts[it.id]?.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RowIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack)
            Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = AppFontWeight.SemiBold)
                if (subtitle.isNotBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textOnScreenMuted)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = allSelected,
                onCheckedChange = { on ->
                    selected.clear()
                    if (on) selected.addAll(payable.map { it.id })
                },
                enabled = payable.isNotEmpty(),
            )
            Text(
                "Select all payable (${payable.size})",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            Text(
                "Selected: ${chosen.size} | Amount: ${AmountFormat.format(selectedTotal)}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = AppFontWeight.SemiBold,
            )
        }
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            if (invalid) {
                FormMessage(
                    text = "Each selected employee needs a pay amount above 0 and not more than the due.",
                    isError = true,
                )
                Spacer(Modifier.height(6.dp))
            }
            FormMessage(text = error, isError = true)
            FormMessage(text = message, isError = false)
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(lines, key = { it.id }) { line ->
                val checked = line.id in selected
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable(enabled = line.due > 0) {
                                if (checked) selected.remove(line.id) else selected.add(line.id)
                            },
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { on ->
                                    if (on) selected.add(line.id) else selected.remove(line.id)
                                },
                                enabled = line.due > 0,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    listOf(line.serial, line.name.ifBlank { "-" }).filter { it.isNotBlank() }.joinToString(". "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = AppFontWeight.SemiBold,
                                )
                                val sub = listOf(line.designation, line.days.takeIf { it.isNotBlank() }?.let { "Days $it" })
                                    .filterNot { it.isNullOrBlank() }.joinToString("  •  ")
                                if (sub.isNotBlank()) {
                                    Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(start = 12.dp)) {
                            Figure(amountLabel, AmountFormat.format(line.amount), Modifier.weight(1f))
                            Figure("Paid", AmountFormat.format(line.paid), Modifier.weight(1f))
                            Figure("Due", AmountFormat.format(line.due), Modifier.weight(1f), bold = line.due > 0)
                            Column(modifier = Modifier.width(110.dp)) {
                                FieldFrame(label = "Pay Amount") {
                                    FieldTextInput(
                                        value = amounts[line.id].orEmpty(),
                                        onValueChange = { text ->
                                            if (line.due > 0) amounts[line.id] = text.filter { it.isDigit() || it == '.' }
                                        },
                                        placeholder = "0",
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        PrimaryButton(
            text = "Pay Selected",
            onClick = {
                onPay(
                    chosen.mapNotNull { line ->
                        val pay = amounts[line.id]?.toDoubleOrNull() ?: return@mapNotNull null
                        if (pay <= 0.0 || pay > line.due + 0.0001) null else line.id to pay
                    },
                )
            },
            enabled = chosen.isNotEmpty() && !invalid && !isPaying,
            isLoading = isPaying,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun Figure(label: String, value: String, modifier: Modifier, bold: Boolean = false) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = if (bold) AppFontWeight.Bold else AppFontWeight.Normal)
    }
}
