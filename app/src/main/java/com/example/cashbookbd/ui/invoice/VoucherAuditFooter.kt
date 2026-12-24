package com.example.cashbookbd.ui.invoice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.data.repository.VoucherAuditInfo
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Web VoucherAudit, footer variant (utils/others/VoucherAudit.tsx:70-93): under
 * a loaded invoice, who created it and when, and who approved it. Draws
 * nothing when the voucher names nobody.
 */
@Composable
fun VoucherAuditFooter(audit: VoucherAuditInfo?, modifier: Modifier = Modifier) {
    if (audit == null || audit.isEmpty) return
    val muted = MaterialTheme.appColors.textMuted
    val style = MaterialTheme.typography.bodySmall
    Card(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            val stamp = auditTime(audit.createdAt)
            if (audit.createdBy.isNotBlank() || stamp.isNotBlank()) {
                // The label on its own, so it reads in the user's language.
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text = "Created:", style = style, color = muted, fontWeight = AppFontWeight.SemiBold)
                    Text(
                        text = audit.createdBy.ifBlank { "-" } + if (stamp.isNotBlank()) " · $stamp" else "",
                        style = style,
                        color = muted,
                    )
                }
            }
            if (audit.approvedBy.isNotBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text = "Approved:", style = style, color = muted, fontWeight = AppFontWeight.SemiBold)
                    Text(text = audit.approvedBy, style = style, color = muted)
                }
            }
        }
    }
}

/**
 * The creation time in the app's date format and "hh:mm AM" (web formatWhen):
 * Laravel's ISO stamp (UTC, "…Z") turns into this phone's time, a plain
 * "yyyy-MM-dd HH:mm:ss" is shown as written. Anything else is shown raw.
 */
private fun auditTime(raw: String): String {
    val text = raw.trim()
    if (text.isBlank()) return ""
    val iso = text.contains('T')
    val parsed = runCatching {
        val pattern = if (iso) "yyyy-MM-dd'T'HH:mm:ss" else "yyyy-MM-dd HH:mm:ss"
        SimpleDateFormat(pattern, Locale.US).apply {
            if (iso && (text.endsWith("Z") || text.contains("+00:00"))) timeZone = TimeZone.getTimeZone("UTC")
        }.parse(text.take(19))
    }.getOrNull() ?: return text
    val day = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(parsed)
    val time = SimpleDateFormat("hh:mm a", Locale.US).format(parsed)
    val shownDay = SimpleDate.fromApi(day)?.toDisplay() ?: day
    return "$shownDay $time"
}
