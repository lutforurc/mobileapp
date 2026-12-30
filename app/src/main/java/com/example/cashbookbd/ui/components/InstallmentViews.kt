package com.example.cashbookbd.ui.components

import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.AppFontWeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AssignmentLate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timelapse
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.R
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.ui.transaction.model.InstallmentPayment
import com.example.cashbookbd.ui.transaction.model.InstallmentReceipt

/**
 * The installment UI pieces the Installments screen and the Due Installments
 * report share — the status pill, the Receive dialog and the payments popup —
 * kept in one place so both render identically.
 */

/**
 * The status as the shared chip, with an icon so it reads without its colour.
 * The server's "Paid (bad)" was paid after its due date: shown as "Paid (late)", in amber.
 */
@Composable
fun InstallmentStatusPill(status: String) {
    val key = status.trim().lowercase()
    val (tone, icon) = when {
        key == "overdue" -> StatusTone.Danger to Icons.Filled.Warning
        key == "paid (bad)" -> StatusTone.Warning to Icons.Filled.AssignmentLate
        key.startsWith("paid") -> StatusTone.Success to Icons.Filled.CheckCircle
        key == "partial" -> StatusTone.Warning to Icons.Filled.Timelapse
        key == "due today" -> StatusTone.Warning to Icons.Filled.Today
        key.startsWith("upcoming") -> StatusTone.Info to Icons.Filled.Event
        else -> StatusTone.Info to Icons.Filled.Schedule // pending, due, unpaid
    }
    Box(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        StatusChip(
            text = if (key == "paid (bad)") "Paid (late)" else status.replaceFirstChar { it.uppercase() },
            tone = tone,
            compact = true,
            bordered = true,
            icon = icon,
        )
    }
}

/** The web's InstallmentModal: amount + remarks, then the real receive POST. */
@Composable
fun InstallmentReceiveDialog(
    subtitle: String,
    amount: String,
    remarks: String,
    isSaving: Boolean,
    canSave: Boolean,
    onAmountChange: (String) -> Unit,
    onRemarksChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    AppDialog(
        title = "Received Installment",
        confirmText = "Save",
        onConfirm = onSave,
        onDismiss = onDismiss,
        dismissText = "Cancel",
        isLoading = isSaving,
        confirmEnabled = canSave,
        // Cancel stayed live while saving before the shared dialog; keep that.
        dismissEnabled = true,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.field)) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AppTextField(
                value = amount,
                onValueChange = onAmountChange,
                label = "Amount",
                caption = "Amount",
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.fillMaxWidth(),
            )
            AppTextField(
                value = remarks,
                onValueChange = onRemarksChange,
                label = "Remarks",
                caption = "Remarks",
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * After an installment is received: the receipt as the customer will read it,
 * and WhatsApp with it typed in. Without a mobile number WhatsApp asks whom to
 * send it to. The user presses send.
 */
@Composable
fun InstallmentReceiptDialog(receipt: InstallmentReceipt, branchName: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val message = listOf(
        stringResource(R.string.installment_receipt_greeting, receipt.customerName),
        if (receipt.voucherNo.isBlank()) {
            stringResource(R.string.installment_receipt_received, AmountFormat.format(receipt.amount))
        } else {
            stringResource(R.string.installment_receipt_received_voucher, AmountFormat.format(receipt.amount), receipt.voucherNo)
        },
        when {
            receipt.remaining == null -> ""
            receipt.remaining <= 0.0 -> stringResource(R.string.installment_receipt_cleared)
            else -> stringResource(R.string.installment_receipt_remaining, AmountFormat.format(receipt.remaining))
        },
        stringResource(R.string.installment_receipt_thanks),
        branchName,
    ).filter { it.isNotBlank() }.joinToString("\n")
    AppDialog(
        title = stringResource(R.string.installment_receipt_title),
        confirmText = stringResource(R.string.installment_receipt_send),
        onConfirm = {
            openWhatsApp(context, receipt.customerMobile, message)
            onDismiss()
        },
        onDismiss = onDismiss,
        dismissText = stringResource(R.string.common_close),
    ) {
        Text(message, style = MaterialTheme.typography.bodyMedium)
    }
}

/** The web's PaymentDetailsModal: the receipts already taken (Vr No / Date / Amount). */
@Composable
fun InstallmentPaymentsDialog(
    payments: List<InstallmentPayment>,
    onClose: () -> Unit,
) {
    AppDialog(
        title = "Installment Details",
        confirmText = "Close",
        onConfirm = onClose,
        onDismiss = onClose,
        showDismiss = false,
        // The screen's full width, square-cornered (owner, 30 Dec 2026).
        fullWidth = true,
    ) {
        Column {
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                PaymentsHeaderCell("Vr No", Modifier.weight(1.2f))
                PaymentsHeaderCell("Date", Modifier.weight(1f))
                PaymentsHeaderCell("Amount", Modifier.weight(1f), TextAlign.End)
            }
            HorizontalDivider()
            payments.forEach { payment ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Text(payment.vrNo.ifBlank { "-" }, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1.2f))
                    Text(payment.date.ifBlank { "-" }, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Text(
                        AmountFormat.format(payment.amount),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f),
                    )
                }
                HorizontalDivider(color = MaterialTheme.appColors.divider)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Total amount paid: ${AmountFormat.format(payments.sumOf { it.amount })}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = AppFontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun PaymentsHeaderCell(text: String, modifier: Modifier, align: TextAlign = TextAlign.Start) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = AppFontWeight.Bold,
        textAlign = align,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}
