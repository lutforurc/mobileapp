package com.example.cashbookbd.ui.orders

import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.data.repository.UndeliveryLine
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppDateField
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.FilterActions
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.reports.ReportColWidth
import com.example.cashbookbd.ui.reports.ReportColumn
import com.example.cashbookbd.ui.reports.ReportFooterCell
import com.example.cashbookbd.ui.reports.ReportTable
import com.example.cashbookbd.ui.reports.ReportTableCell
import com.example.cashbookbd.ui.reports.cellText
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.appColors

/**
 * Undelivery Report (web `/orders/undelivery`, perm `order.view`).
 *
 * What is still owed on every order, one row per product line. The red column
 * on the Orders list used to answer this in a single cell beside the contract
 * quantity; this is the same figures with room to read them.
 */
@Composable
fun UndeliveryReportScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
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

    AuthenticatedShell(
        title = "Pending Deliveries Report",
        currentRoute = Routes.ADMIN,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            OrderReportTabs(
                navController = navController,
                selected = OrderReportTab.UNDELIVERY,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ScreenGutter, vertical = 12.dp),
            ) {
                AppSelectDropdown(
                    label = "Order Type",
                    options = listOf(
                        SelectorOption("", "All Types"),
                        SelectorOption("1", "Purchase"),
                        SelectorOption("2", "Sales"),
                        SelectorOption("3", "Stock"),
                    ),
                    selected = SelectorOption(uiState.orderType, ORDER_TYPE_LABELS[uiState.orderType] ?: "All Types"),
                    onSelected = { viewModel.onOrderType(it.id) },
                )

                Spacer(Modifier.height(12.dp))
                AppSelectDropdown(
                    label = "Order Status",
                    options = listOf(
                        SelectorOption("1", "Active"),
                        SelectorOption("2", "Inactive"),
                    ),
                    selected = SelectorOption(uiState.status, if (uiState.status == "2") "Inactive" else "Active"),
                    onSelected = { viewModel.onStatus(it.id) },
                )

                Spacer(Modifier.height(12.dp))
                // Optional order-date window, blank = all dates (web
                // OrdersUndelivery.tsx:417-447).
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppDateField(
                        label = "Order Start Date",
                        date = uiState.startDate,
                        onPicked = viewModel::onStartDate,
                        onRangePicked = viewModel::onDateRange,
                        placeholder = "Order Start Date",
                        modifier = Modifier.weight(1f),
                    )
                    AppDateField(
                        label = "Order End Date",
                        date = uiState.endDate,
                        onPicked = viewModel::onEndDate,
                        placeholder = "Order End Date",
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(12.dp))
                // The report's own question is "what is still owed". This
                // switch keeps every line instead, which is how a reader
                // checks that a sale against the order was seen at all —
                // a fully delivered line has nothing to show otherwise.
                AppSelectDropdown(
                    label = "Show",
                    options = listOf(
                        SelectorOption("undelivered", "Pending Only"),
                        SelectorOption("all", "All Lines"),
                    ),
                    selected = SelectorOption(
                        if (uiState.onlyUndelivered) "undelivered" else "all",
                        if (uiState.onlyUndelivered) "Pending Only" else "All Lines",
                    ),
                    onSelected = { viewModel.onOnlyUndelivered(it.id == "undelivered") },
                )

                Spacer(Modifier.height(12.dp))
                AppTextField(
                    value = uiState.search,
                    onValueChange = viewModel::onSearch,
                    label = "Search",
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(14.dp))
                FilterActions(
                    onApply = viewModel::loadUndelivered,
                    onReset = viewModel::resetUndelivery,
                    canApply = true,
                    isLoading = uiState.isUndeliveryLoading,
                )
            }

            Box(modifier = Modifier.weight(1f)) {
                UndeliveryResults(state = uiState, onRetry = viewModel::loadUndelivered)
            }
        }
    }
}

@Composable
private fun UndeliveryResults(state: OrderDeliveryUiState, onRetry: () -> Unit) {
    when {
        state.isUndeliveryLoading && state.lines.isEmpty() -> CenterBox {
            LoadingState()
        }

        state.undeliveryError != null -> CenterBox {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = state.undeliveryError!!,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                PrimaryButton(text = "Retry", onClick = onRetry)
            }
        }

        else -> Column(modifier = Modifier.fillMaxSize()) {
            UndeliveryTotals(state = state)
            Box(modifier = Modifier.weight(1f)) {
                ReportTable(
                    columns = undeliveryColumns,
                    data = state.lines,
                    footerRows = undeliveryFooter(
                        state,
                        mapOf(
                            "do" to stringResource(R.string.undelivery_do_total),
                            "po" to stringResource(R.string.undelivery_po_total),
                            "stock" to stringResource(R.string.undelivery_stock_total),
                        ),
                    ),
                    noDataMessage = if (state.onlyUndelivered) {
                        "Every ordered product has been delivered."
                    } else {
                        "No order line matched these filters."
                    },
                )
            }
        }
    }
}

private val ORDER_TYPE_LABELS = mapOf(
    "1" to "Purchase",
    "2" to "Sales",
    "3" to "Stock",
)

private val COL_SL = 44.dp
private val COL_ORDER_NO = 120.dp
private val COL_DATE = 92.dp
private val COL_ORDER_FOR = 150.dp
private val COL_PRODUCT = 190.dp
private val COL_QTY = 92.dp
private val COL_RATE = 88.dp
private val COL_AMOUNT = 112.dp

private val undeliveryColumns = listOf(
    ReportColumn<UndeliveryLine>("#", ReportColWidth.Fixed(COL_SL), TextAlign.Center) { _, i ->
        cellText((i + 1).toString(), align = TextAlign.Center)
    },
    ReportColumn<UndeliveryLine>("ORDER NO.", ReportColWidth.Fixed(COL_ORDER_NO)) { r, _ ->
        cellText(r.orderNumber)
    },
    ReportColumn<UndeliveryLine>("ORDER DATE", ReportColWidth.Fixed(COL_DATE)) { r, _ ->
        cellText(orderDisplayDate(r.orderDate))
    },
    ReportColumn<UndeliveryLine>("ORDER FOR", ReportColWidth.Fixed(COL_ORDER_FOR)) { r, _ ->
        cellText(r.orderFor, maxLines = 2)
    },
    ReportColumn<UndeliveryLine>("PRODUCT", ReportColWidth.Fixed(COL_PRODUCT)) { r, _ ->
        cellText(r.productName, maxLines = 2)
    },
    ReportColumn<UndeliveryLine>("ORDER QTY", ReportColWidth.Fixed(COL_QTY), TextAlign.End) { r, _ ->
        cellText(AmountFormat.formatOrDash(r.orderQty), align = TextAlign.End)
    },
    ReportColumn<UndeliveryLine>("CONTRACT QTY", ReportColWidth.Fixed(COL_QTY), TextAlign.End) { r, _ ->
        cellText(
            r.contractQty?.let { AmountFormat.formatOrDash(it) } ?: "-",
            align = TextAlign.End,
        )
    },
    ReportColumn<UndeliveryLine>("DELIVERED QTY", ReportColWidth.Fixed(COL_QTY), TextAlign.End) { r, _ ->
        cellText(AmountFormat.formatOrDash(r.deliveredQty), align = TextAlign.End)
    },
    ReportColumn<UndeliveryLine>("Remaining Qty", ReportColWidth.Fixed(COL_QTY), TextAlign.End) { r, _ ->
        // The figure the report exists for, written bold so it stands out of
        // the columns beside it on a phone's narrow table.
        cellText(
            AmountFormat.formatOrDash(r.remainingQty),
            align = TextAlign.End,
            bold = true,
        )
    },
    ReportColumn<UndeliveryLine>("RATE", ReportColWidth.Fixed(COL_RATE), TextAlign.End) { r, _ ->
        cellText(AmountFormat.formatOrDash(r.orderRate), align = TextAlign.End)
    },
    ReportColumn<UndeliveryLine>("REMAINING AMT", ReportColWidth.Fixed(COL_AMOUNT), TextAlign.End) { r, _ ->
        cellText(AmountFormat.formatOrDash(r.remainingAmount), align = TextAlign.End, bold = true)
    },
)

/**
 * The Total row, then the same figures split by order kind -- DO and PO always,
 * Stock only when a stock order is listed (web undeliveryTotals, e0e2b6a6).
 * The split rows always add up to Total.
 */
private fun undeliveryFooter(state: OrderDeliveryUiState, kindLabels: Map<String, String>): List<List<ReportFooterCell>> {
    if (state.lines.isEmpty()) return emptyList()
    fun row(label: String, lines: List<UndeliveryLine>) = listOf(
        ReportFooterCell(
            cellText(label, align = TextAlign.End, bold = true),
            colSpan = 5,
        ),
        ReportFooterCell(cellText(AmountFormat.formatOrDash(lines.sumOf { it.orderQty }), align = TextAlign.End, bold = true)),
        ReportFooterCell(cellText(AmountFormat.formatOrDash(lines.sumOf { it.contractQty ?: 0.0 }), align = TextAlign.End, bold = true)),
        ReportFooterCell(cellText(AmountFormat.formatOrDash(lines.sumOf { it.deliveredQty }), align = TextAlign.End, bold = true)),
        ReportFooterCell(cellText(AmountFormat.formatOrDash(lines.sumOf { it.remainingQty }), align = TextAlign.End, bold = true)),
        ReportFooterCell(ReportTableCell.Empty),
        ReportFooterCell(cellText(AmountFormat.formatOrDash(lines.sumOf { it.remainingAmount }), align = TextAlign.End, bold = true)),
    )
    val byKind = state.lines.groupBy { it.orderKind }
    return buildList {
        add(row("Total", state.lines))
        // A kind's total row only when it carries a figure: no purchase orders,
        // no PO Total row of dashes (web a5b4e616, undeliveryTotals.ts).
        listOf("do", "po", "stock").forEach { kind ->
            val lines = byKind[kind].orEmpty()
            val carries = lines.any { it.orderQty != 0.0 || it.deliveredQty != 0.0 || it.remainingQty != 0.0 || it.remainingAmount != 0.0 }
            if (carries) {
                add(row(kindLabels[kind].orEmpty(), lines))
            }
        }
    }
}

/** Qty → Contract → Delivered → Remaining → Value, the report's own headline. */
@Composable
private fun UndeliveryTotals(state: OrderDeliveryUiState) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenGutter, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TotalBox("Lines", AmountFormat.count(state.lines.size), Modifier.weight(1f))
        TotalBox("Order Qty", AmountFormat.formatOrDash(state.totalOrderQty), Modifier.weight(1f))
        TotalBox("Delivered", AmountFormat.formatOrDash(state.totalDeliveredQty), Modifier.weight(1f))
        TotalBox(
            "Remaining",
            AmountFormat.formatOrDash(state.totalRemainingQty),
            Modifier.weight(1f),
            highlight = true,
        )
    }
}

@Composable
private fun TotalBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.appColors.textOnScreenMuted,
            maxLines = 1,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = if (highlight) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
        )
    }
}

/** The API sends yyyy-MM-dd; the report shows dd/MM/yyyy. */
internal fun orderDisplayDate(raw: String): String {
    val m = Regex("""^(\d{4})-(\d{2})-(\d{2})""").find(raw) ?: return raw
    val (year, month, day) = m.destructured
    return "$day/$month/$year"
}

@Composable
private fun CenterBox(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}
