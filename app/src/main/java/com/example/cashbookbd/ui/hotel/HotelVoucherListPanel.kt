package com.example.cashbookbd.ui.hotel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.HotelOpsRepository
import com.example.cashbookbd.data.repository.HotelVoucherListRow
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.PickerField
import com.example.cashbookbd.ui.reports.ReportColWidth
import com.example.cashbookbd.ui.reports.ReportColumn
import com.example.cashbookbd.ui.reports.ReportTable
import com.example.cashbookbd.ui.reports.cellLink
import com.example.cashbookbd.ui.reports.cellText
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors
import java.util.Locale

/** The voucher kinds the hotel-setup/vouchers/{kind} list answers. */
enum class HotelVoucherKind(val api: String, val heading: String) {
    PAYMENT("payment", "Payment vouchers"),
    RECEIVED("received", "Received vouchers"),
    ASSET("asset", "Asset purchase vouchers"),
}

/**
 * The List panel of the three hotel money screens (web
 * hotel/payments/HotelVoucherList.tsx): one month's vouchers of that kind,
 * newest first. A panel on the screen, not a page, so the half-filled form
 * under it is kept. The voucher number opens the voucher (VoucherViewDialog),
 * where the web prints it. A failed read shows the server's sentence, never
 * an empty table.
 */
@Composable
internal fun HotelVoucherListPanel(
    kind: HotelVoucherKind,
    onClose: () -> Unit,
    onOpen: (com.example.cashbookbd.ui.components.VoucherRef) -> Unit,
    onUnauthorized: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val repository = remember { HotelOpsRepository.get(context.applicationContext) }
    var month by remember { mutableStateOf(SimpleDate.today().copy(day = 1)) }
    var rows by remember { mutableStateOf<List<HotelVoucherListRow>>(emptyList()) }
    var total by remember { mutableStateOf(0.0) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(kind, month) {
        loading = true
        failed = null
        val key = String.format(Locale.US, "%04d-%02d", month.year, month.month)
        when (val result = repository.fetchVoucherList(kind.api, key)) {
            is Resource.Success -> {
                rows = result.data.rows
                total = result.data.total
            }
            is Resource.Error -> {
                rows = emptyList()
                total = 0.0
                failed = result.message ?: "Could not read the vouchers."
                if (result.isUnauthorized) onUnauthorized()
            }
            Resource.Loading -> Unit
        }
        loading = false
    }

    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(kind.heading, fontWeight = AppFontWeight.SemiBold, modifier = Modifier.weight(1f))
                SecondaryButton(text = "Close list", onClick = onClose, compact = true)
            }
            PickerField(
                label = "Month",
                value = String.format(Locale.US, "%02d/%04d", month.month, month.year),
                trailingIcon = Icons.Filled.DateRange,
                modifier = Modifier.fillMaxWidth(),
                onClick = { hotelOpsPickDate(context, month) { picked -> month = picked.copy(day = 1) } },
            )
            failed?.let { HotelOpsNote(text = it, color = MaterialTheme.appColors.warning) }
            if (loading && rows.isEmpty()) {
                HotelOpsLoading()
            } else {
                ReportTable(
                    columns = voucherListColumns(onOpen),
                    data = rows,
                    noDataMessage = if (failed != null) "Could not read the vouchers." else "No vouchers in that month.",
                    scrollable = false,
                )
            }
            if (rows.isNotEmpty()) {
                Text(
                    (if (rows.size == 1) "${rows.size} voucher, total" else "${rows.size} vouchers, total") +
                        " " + hotelOpsMoney(total),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private fun voucherListColumns(onOpen: (com.example.cashbookbd.ui.components.VoucherRef) -> Unit): List<ReportColumn<HotelVoucherListRow>> = listOf(
    ReportColumn("Date", ReportColWidth.Weight(0.9f)) { row, _ -> cellText(hotelDate(row.vrDate)) },
    ReportColumn("Voucher No", ReportColWidth.Weight(1.1f)) { row, _ ->
        cellLink(row.vrNo + if (row.manualVoucherNo.isNotBlank()) " (${row.manualVoucherNo})" else "") { onOpen(com.example.cashbookbd.ui.components.VoucherRef(row.vrNo, row.mainTrxId)) }
    },
    ReportColumn("Particulars", ReportColWidth.Weight(1.4f)) { row, _ -> cellText(row.particulars, maxLines = 2) },
    ReportColumn("Amount", ReportColWidth.Weight(1f), TextAlign.End) { row, _ ->
        cellText(hotelOpsMoney(row.amount), align = TextAlign.End)
    },
)
