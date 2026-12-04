package com.example.cashbookbd.ui.orders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import com.example.cashbookbd.ui.components.AppLoader
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.DeliveryHistory
import com.example.cashbookbd.data.repository.DeliveryLine
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.FilterActions
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SearchableSelectDropdown
import com.example.cashbookbd.ui.components.SummaryTile
import com.example.cashbookbd.ui.reports.ReportColWidth
import com.example.cashbookbd.ui.reports.ReportColumn
import com.example.cashbookbd.ui.reports.ReportFooterCell
import com.example.cashbookbd.ui.reports.ReportTable
import com.example.cashbookbd.ui.reports.cellText
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.muted
import com.example.cashbookbd.ui.components.LoadingOverlay

/**
 * Delivery History (web `/orders/delivery-history`).
 *
 * One order, every delivery made against it, and what was left at the end —
 * the other half of the Undelivery Report's question. Opened either from its
 * own tab or straight from the Orders list's Order No., which passes the id in
 * [initialOrderId] so the screen loads without a second tap.
 */
@Composable
fun DeliveryHistoryScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    initialOrderId: String? = null,
    initialOrderLabel: String? = null,
    viewModel: OrderDeliveryViewModel = viewModel(
        factory = OrderDeliveryViewModel.provideFactory(LocalContext.current)
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.sessionExpired) {
        if (uiState.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    // Arrived from the Orders list: the order is already known, so it is
    // loaded straight away rather than left for a second tap.
    LaunchedEffect(initialOrderId) {
        val id = initialOrderId?.toIntOrNull() ?: return@LaunchedEffect
        viewModel.loadHistory(orderId = id, orderLabel = initialOrderLabel)
    }

    AuthenticatedShell(
        title = "Orders",
        currentRoute = Routes.ADMIN,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            OrderReportTabs(
                navController = navController,
                selected = OrderReportTab.DELIVERY_HISTORY,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ScreenGutter, vertical = 12.dp),
            ) {
                SearchableSelectDropdown(
                    selected = uiState.selectedOrder,
                    onSelected = viewModel::onOrderSelected,
                    search = viewModel::searchOrders,
                    label = "Select Order",
                    placeholder = "Type an order number…",
                    emptyText = "No order found",
                    minSearchChars = 2,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(14.dp))
                FilterActions(
                    onApply = { viewModel.loadHistory() },
                    onReset = viewModel::resetHistory,
                    canApply = uiState.selectedOrder != null,
                    isLoading = uiState.isHistoryLoading,
                )
            }

            HorizontalDivider(color = MaterialTheme.appColors.divider)
            Box(modifier = Modifier.weight(1f)) {
                HistoryResults(state = uiState, onRetry = { viewModel.loadHistory() })
                // Over the result, not in it: the last one stays put while it reloads.
                LoadingOverlay(uiState.isHistoryLoading && uiState.history != null)
            }
        }
    }
}

@Composable
private fun HistoryResults(state: OrderDeliveryUiState, onRetry: () -> Unit) {
    when {
        state.isHistoryLoading && state.history == null -> CenterBox {
            AppLoader(color = MaterialTheme.colorScheme.onBackground)
        }

        state.historyError != null -> CenterBox {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = state.historyError!!,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                PrimaryButton(text = "Retry", onClick = onRetry)
            }
        }

        state.history == null -> CenterBox {
            Text(
                text = "Pick an order, then tap Apply to see every delivery against it.",
                color = MaterialTheme.appColors.textOnScreenMuted,
                textAlign = TextAlign.Center,
            )
        }

        else -> HistoryContent(history = state.history)
    }
}

@Composable
private fun HistoryContent(history: DeliveryHistory) {
    Column(modifier = Modifier.fillMaxSize()) {
        HistorySummary(history)
        Spacer(Modifier.height(10.dp))
        Text(
            text = buildString {
                append(history.productName)
                append("  ·  ")
                append(history.orderTypeLabel)
                append(" order  ·  ordered ")
                append(AmountFormat.formatOrDash(history.orderQty))
                history.contractQty?.let {
                    append(" (contract ")
                    append(AmountFormat.formatOrDash(it))
                    append(")")
                }
                append(", delivered in ")
                append(history.deliveryCount)
                append(if (history.deliveryCount == 1) " delivery" else " deliveries")
                append(", ")
                append(AmountFormat.formatOrDash(history.remainingQty))
                append(" still to come.")
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.appColors.textOnScreenMuted,
            modifier = Modifier.padding(horizontal = ScreenGutter),
        )
        Spacer(Modifier.height(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            ReportTable(
                columns = historyColumns,
                data = history.lines,
                footerRows = historyFooter(history),
                noDataMessage = "No delivery has been made against this order yet.",
            )
        }
    }
}

/** Order Qty / Contract Qty / Delivered / Deliveries / Remaining. */
@Composable
private fun HistorySummary(history: DeliveryHistory) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenGutter, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryBox("Order No", history.orderNumber, Modifier.weight(1.2f))
            SummaryBox("Order For", history.orderFor, Modifier.weight(1.3f))
            SummaryBox("Type", history.orderTypeLabel, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryBox("Order Qty", qty(history.orderQty, history.unit), Modifier.weight(1f))
            SummaryBox(
                "Contract Qty",
                history.contractQty?.let { AmountFormat.formatOrDash(it) } ?: "-",
                Modifier.weight(1f),
            )
            SummaryBox("Delivered", qty(history.deliveredQty, history.unit), Modifier.weight(1f))
            SummaryBox("Deliveries", history.deliveryCount.toString(), Modifier.weight(1f))
            SummaryBox(
                "Remaining",
                qty(history.remainingQty, history.unit),
                Modifier.weight(1f),
                highlight = true,
            )
        }
    }
}

private fun qty(value: Double, unit: String): String =
    listOf(AmountFormat.formatOrDash(value), unit).filter { it.isNotBlank() }.joinToString(" ")

@Composable
private fun SummaryBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
) {
    SummaryTile(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = if (highlight) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val COL_SL = 44.dp
private val COL_VOUCHER = 128.dp
private val COL_REMARKS = 150.dp
private val COL_QTY = 100.dp
private val COL_RATE = 88.dp
private val COL_AMOUNT = 108.dp
private val COL_DUE = 110.dp

private val historyColumns = listOf(
    ReportColumn<DeliveryLine>("#", ReportColWidth.Fixed(COL_SL), TextAlign.Center) { _, i ->
        cellText((i + 1).toString(), align = TextAlign.Center)
    },
    ReportColumn<DeliveryLine>("CHAL. NO. & DATE", ReportColWidth.Fixed(COL_VOUCHER)) { r, _ ->
        cellText("${r.voucherNo}\n${orderDisplayDate(r.date)}", maxLines = 2)
    },
    ReportColumn<DeliveryLine>("VEHICLE / REMARKS", ReportColWidth.Fixed(COL_REMARKS)) { r, _ ->
        val text = listOf(r.vehicleNo, r.remarks).filter { it.isNotBlank() }.joinToString("\n")
        cellText(text.ifBlank { "-" }, maxLines = 2)
    },
    ReportColumn<DeliveryLine>("DELIVERY QTY", ReportColWidth.Fixed(COL_QTY), TextAlign.End) { r, _ ->
        cellText(qty(r.qty, r.unit), align = TextAlign.End, bold = true)
    },
    ReportColumn<DeliveryLine>("RATE", ReportColWidth.Fixed(COL_RATE), TextAlign.End) { r, _ ->
        cellText(AmountFormat.formatOrDash(r.rate), align = TextAlign.End)
    },
    ReportColumn<DeliveryLine>("AMOUNT", ReportColWidth.Fixed(COL_AMOUNT), TextAlign.End) { r, _ ->
        cellText(AmountFormat.formatOrDash(r.amount), align = TextAlign.End)
    },
    ReportColumn<DeliveryLine>("FREIGHT", ReportColWidth.Fixed(COL_RATE), TextAlign.End) { r, _ ->
        cellText(AmountFormat.formatOrDash(r.freight), align = TextAlign.End)
    },
    ReportColumn<DeliveryLine>("DUE AMOUNT", ReportColWidth.Fixed(COL_DUE), TextAlign.End) { r, _ ->
        cellText(AmountFormat.formatOrDash(r.dueAmount), align = TextAlign.End)
    },
)

private fun historyFooter(history: DeliveryHistory): List<List<ReportFooterCell>> {
    if (history.lines.isEmpty()) return emptyList()
    val totalQty = history.lines.sumOf { it.qty }
    val totalAmount = history.lines.sumOf { it.amount }
    val totalFreight = history.lines.sumOf { it.freight }
    return listOf(
        listOf(
            ReportFooterCell(
                cellText(
                    "Total (${history.deliveryCount} deliver${if (history.deliveryCount == 1) "y" else "ies"})",
                    align = TextAlign.End,
                    bold = true,
                ),
                colSpan = 3,
            ),
            ReportFooterCell(cellText(qty(totalQty, history.unit), align = TextAlign.End, bold = true)),
            ReportFooterCell(ReportTableCellEmpty),
            ReportFooterCell(cellText(AmountFormat.formatOrDash(totalAmount), align = TextAlign.End, bold = true)),
            ReportFooterCell(cellText(AmountFormat.formatOrDash(totalFreight), align = TextAlign.End, bold = true)),
            ReportFooterCell(ReportTableCellEmpty),
        ),
    )
}

/** A blank cell that keeps the footer's columns lined up. */
private val ReportTableCellEmpty = com.example.cashbookbd.ui.reports.ReportTableCell.Empty

@Composable
private fun CenterBox(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}
