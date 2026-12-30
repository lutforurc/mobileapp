package com.example.cashbookbd.ui.delivery

import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.components.AppAlertDialog
import com.example.cashbookbd.ui.components.AppDialog
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.alpha
import android.content.Context
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import com.example.cashbookbd.ui.components.Card
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.example.cashbookbd.R
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jPath
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jRows
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.remote.WebApi
import com.example.cashbookbd.data.repository.StockShortageWarning
import com.example.cashbookbd.data.repository.parseStockShortage
import com.example.cashbookbd.data.repository.SessionRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.ParityRoutes
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.session.Permissions
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.FilterActions
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.StockShortageDialog
import com.example.cashbookbd.ui.reports.DateRangeFields
import com.example.cashbookbd.ui.reports.LogoutOnExpiry
import com.example.cashbookbd.ui.reports.ReportColWidth
import com.example.cashbookbd.ui.reports.ReportColumn
import com.example.cashbookbd.ui.reports.ReportFooterCell
import com.example.cashbookbd.ui.reports.ReportLoading
import com.example.cashbookbd.ui.reports.ReportNote
import com.example.cashbookbd.ui.reports.ReportTable
import com.example.cashbookbd.ui.reports.ReportTableCell
import com.example.cashbookbd.ui.reports.SnackOnMessage
import com.example.cashbookbd.ui.reports.cellText
import com.example.cashbookbd.ui.reports.kitMoney
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/*
 * Delivery for Tiles and Sanitary (web a6e09291 … 4912e5bd): the voucher that
 * takes the stock out when the shop sends the goods, rather than when it
 * bills; the report of which invoices have gone out; and the dashboard a
 * dispatcher works from. The delivery slip's paper stays on the web.
 */

// ---- Shared ---------------------------------------------------------------

/** One invoice of `delivery/report`. */
data class DeliveryInvoiceRow(
    val mtmId: String,
    val vrNo: String,
    val vrDate: String,
    val customer: String,
    val ordered: Double,
    val delivered: Double,
    val pending: Double,
    val status: String,
    /** Closed by Cancel Undelivered Quantity; already out of [pending]. */
    val cancelled: Double = 0.0,
)

/** The words the web's print and screen share. */
@Composable
fun deliveryStatusLabel(status: String): String = when (status) {
    "complete" -> "Complete"
    "partial" -> "Partial"
    "none" -> "Not delivered"
    // Nothing left to send and some of it cancelled (Cancel Undelivered Quantity).
    "closed" -> stringResource(R.string.delivery_status_closed)
    else -> "Invoice (stock taken)"
}

@Composable
private fun statusColor(status: String): Color = when (status) {
    "complete" -> MaterialTheme.appColors.success
    "partial" -> MaterialTheme.appColors.warning
    "none" -> MaterialTheme.appColors.danger
    "closed" -> MaterialTheme.appColors.text
    else -> MaterialTheme.appColors.textMuted
}

/** A date in the branch's Date Format (web formatAppDate). */
private fun deliveryDate(value: String): String = com.example.cashbookbd.core.DateFormat.branch(value)

/** A quantity, not money. */
private fun qty(v: Double): String = kitMoney(v)

private suspend fun WebApi.deliveryReport(from: String?, to: String?, status: String?, mode: String): Resource<List<DeliveryInvoiceRow>> {
    val body = JsonObject().apply {
        from?.takeIf { it.isNotBlank() }?.let { addProperty("from", it) }
        to?.takeIf { it.isNotBlank() }?.let { addProperty("to", it) }
        status?.takeIf { it.isNotBlank() }?.let { addProperty("status", it) }
        addProperty("mode", mode)
    }
    return when (val r = post("delivery/report", body)) {
        is Resource.Success -> Resource.Success(
            r.data.jRows().map { o ->
                DeliveryInvoiceRow(
                    mtmId = o.jStr("mtm_id"),
                    vrNo = o.jStr("vr_no"),
                    vrDate = o.jStr("vr_date"),
                    customer = o.jStr("customer_name"),
                    ordered = o.jNum("ordered"),
                    delivered = o.jNum("delivered"),
                    pending = o.jNum("pending"),
                    status = o.jStr("status"),
                    cancelled = o.jNum("cancelled"),
                )
            },
        )
        is Resource.Error -> r
        Resource.Loading -> Resource.Loading
    }
}

@Composable
private fun DeliveryInvoiceTable(
    rows: List<DeliveryInvoiceRow>,
    emptyText: String,
    footerLabel: String?,
    onOpenInvoice: ((DeliveryInvoiceRow) -> Unit)? = null,
    pendingOnly: Boolean = false,
    pendingColor: Color? = null,
    showCancelled: Boolean = false,
) {
    val cancelledHeader = stringResource(R.string.delivery_col_cancelled).uppercase()
    val columns = listOfNotNull(
        ReportColumn<DeliveryInvoiceRow>("SL. NO", ReportColWidth.Fixed(52.dp), TextAlign.Center) { _, i -> cellText((i + 1).toString()) },
        ReportColumn<DeliveryInvoiceRow>("INVOICE NO", ReportColWidth.Fixed(120.dp), TextAlign.Center) { r, _ ->
            if (onOpenInvoice != null && r.vrNo.isNotBlank()) {
                ReportTableCell.Slot {
                    Text(
                        r.vrNo,
                        modifier = Modifier.clickable { onOpenInvoice(r) }.padding(8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = AppFontWeight.SemiBold,
                        color = MaterialTheme.appColors.textLink,
                    )
                }
            } else cellText(r.vrNo)
        },
        ReportColumn<DeliveryInvoiceRow>("DATE", ReportColWidth.Fixed(96.dp), TextAlign.Center) { r, _ -> cellText(deliveryDate(r.vrDate)) },
        ReportColumn<DeliveryInvoiceRow>("CUSTOMER", ReportColWidth.Fixed(170.dp)) { r, _ -> cellText(r.customer.ifBlank { "-" }, maxLines = 2) },
        ReportColumn<DeliveryInvoiceRow>("ORDERED", ReportColWidth.Fixed(90.dp), TextAlign.End) { r, _ -> cellText(qty(r.ordered)) },
        ReportColumn<DeliveryInvoiceRow>("DELIVERED", ReportColWidth.Fixed(90.dp), TextAlign.End) { r, _ -> cellText(qty(r.delivered)) },
        if (showCancelled) ReportColumn<DeliveryInvoiceRow>(cancelledHeader, ReportColWidth.Fixed(90.dp), TextAlign.End) { r, _ -> cellText(qty(r.cancelled)) } else null,
        ReportColumn<DeliveryInvoiceRow>("PENDING", ReportColWidth.Fixed(90.dp), TextAlign.End) { r, _ ->
            cellText(qty(r.pending), bold = pendingColor != null, color = pendingColor ?: Color.Unspecified)
        },
        ReportColumn<DeliveryInvoiceRow>("STATUS", ReportColWidth.Fixed(140.dp), TextAlign.Center) { r, _ ->
            ReportTableCell.Slot {
                Text(
                    deliveryStatusLabel(r.status),
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = AppFontWeight.SemiBold,
                    color = statusColor(r.status),
                )
            }
        },
    )
    val footer = when {
        rows.isEmpty() || footerLabel == null -> emptyList()
        pendingOnly -> listOf(
            listOf(
                ReportFooterCell(cellText(footerLabel, align = TextAlign.End), colSpan = if (showCancelled) 7 else 6),
                ReportFooterCell(cellText(qty(rows.sumOf { it.pending }), bold = true, color = pendingColor ?: Color.Unspecified)),
                ReportFooterCell(ReportTableCell.Empty),
            ),
        )
        else -> listOf(
            listOfNotNull(
                ReportFooterCell(cellText(footerLabel, align = TextAlign.End, bold = true), colSpan = 4),
                ReportFooterCell(cellText(qty(rows.sumOf { it.ordered }), bold = true)),
                ReportFooterCell(cellText(qty(rows.sumOf { it.delivered }), bold = true)),
                if (showCancelled) ReportFooterCell(cellText(qty(rows.sumOf { it.cancelled }), bold = true)) else null,
                ReportFooterCell(cellText(qty(rows.sumOf { it.pending }), bold = true)),
                ReportFooterCell(ReportTableCell.Empty),
            ),
        )
    }
    ReportTable(columns = columns, data = rows, scrollable = false, footerRows = footer, noDataMessage = emptyText)
}

// ---- Delivery Report --------------------------------------------------------

private val STATUS_OPTIONS = listOf(
    SelectorOption("", "All"),
    SelectorOption("complete", "Complete"),
    SelectorOption("partial", "Partial"),
    SelectorOption("none", "Not delivered"),
    SelectorOption("closed", "Closed (rest cancelled)"),
)
private val MODE_OPTIONS = listOf(
    SelectorOption("delivery", "Delivery invoices"),
    SelectorOption("all", "All invoices"),
)

data class DeliveryReportUiState(
    val from: SimpleDate? = null,
    val to: SimpleDate? = null,
    val status: SelectorOption = STATUS_OPTIONS.first(),
    val mode: SelectorOption = MODE_OPTIONS.first(),
    val isLoading: Boolean = false,
    val rows: List<DeliveryInvoiceRow> = emptyList(),
    val message: String? = null,
    val sessionExpired: Boolean = false,
)

/**
 * Which invoices are fully delivered, which are partial, and which have not
 * gone out — one row per invoice. Only invoices that actually deliver are
 * listed by default: one that took its own stock can never be "delivered".
 */
class DeliveryReportViewModel(private val api: WebApi, from: String?, to: String?) : ViewModel() {
    private val _uiState = MutableStateFlow(
        DeliveryReportUiState(from = SimpleDate.fromApi(from), to = SimpleDate.fromApi(to)),
    )
    val uiState: StateFlow<DeliveryReportUiState> = _uiState.asStateFlow()

    init { search() }

    fun onFrom(d: SimpleDate) = _uiState.update { it.copy(from = d) }
    fun onTo(d: SimpleDate) = _uiState.update { it.copy(to = d) }
    fun onStatus(o: SelectorOption) = _uiState.update { it.copy(status = o) }
    fun onMode(o: SelectorOption) = _uiState.update { it.copy(mode = o) }

    fun reset() {
        _uiState.update { it.copy(from = null, to = null, status = STATUS_OPTIONS.first(), mode = MODE_OPTIONS.first()) }
        search()
    }

    fun search() {
        val s = _uiState.value
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            when (val r = api.deliveryReport(s.from?.toApi(), s.to?.toApi(), s.status.id, s.mode.id)) {
                is Resource.Success -> _uiState.update { it.copy(isLoading = false, rows = r.data) }
                is Resource.Error -> _uiState.update {
                    it.copy(isLoading = false, rows = emptyList(), message = r.message, sessionExpired = r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onMessageShown() = _uiState.update { it.copy(message = null) }
    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context, from: String?, to: String?) = viewModelFactory {
            initializer { DeliveryReportViewModel(ServiceLocator.provideWebApi(context.applicationContext), from, to) }
        }
    }
}

@Composable
fun DeliveryReportScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    from: String? = null,
    to: String? = null,
    viewModel: DeliveryReportViewModel = viewModel(factory = DeliveryReportViewModel.provideFactory(LocalContext.current, from, to)),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LogoutOnExpiry(state.sessionExpired, viewModel::onSessionExpiredHandled, onLogout)
    SnackOnMessage(state.message, snackbar, viewModel::onMessageShown)

    AuthenticatedShell(title = "Delivery Report", currentRoute = Routes.REPORTS, navController = navController, onLogout = onLogout) {
        Box(Modifier.fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { DateRangeFields(state.from, state.to, viewModel::onFrom, viewModel::onTo, "From", "To") }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val closedLabel = stringResource(R.string.delivery_status_closed)
                        val localize = { o: SelectorOption -> if (o.id == "closed") o.copy(label = closedLabel) else o }
                        AppSelectDropdown("Status", STATUS_OPTIONS.map(localize), localize(state.status), viewModel::onStatus, Modifier.weight(1f))
                        AppSelectDropdown("Invoices", MODE_OPTIONS, state.mode, viewModel::onMode, Modifier.weight(1f))
                    }
                }
                item {
                    FilterActions(
                        onApply = viewModel::search, onReset = viewModel::reset, isLoading = state.isLoading,
                        applyText = "Search", modifier = Modifier.fillMaxWidth(),
                    )
                }
                item { StatusCounts(state.rows) }
                item {
                    DeliveryInvoiceTable(
                        rows = state.rows,
                        emptyText = if (state.isLoading) "Loading..." else "No invoices found.",
                        footerLabel = "Total",
                        showCancelled = true,
                    )
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun StatusCounts(rows: List<DeliveryInvoiceRow>) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
        Text("Complete: ${rows.count { it.status == "complete" }}", color = MaterialTheme.appColors.success, style = MaterialTheme.typography.bodySmall)
        Text("Partial: ${rows.count { it.status == "partial" }}", color = MaterialTheme.appColors.warning, style = MaterialTheme.typography.bodySmall)
        Text("Not delivered: ${rows.count { it.status == "none" }}", color = MaterialTheme.appColors.dangerText, style = MaterialTheme.typography.bodySmall)
        val closed = rows.count { it.status == "closed" }
        if (closed > 0) {
            Text("${stringResource(R.string.delivery_status_closed)}: $closed", color = MaterialTheme.appColors.text, style = MaterialTheme.typography.bodySmall)
        }
    }
}

// ---- Delivery dashboard -------------------------------------------------------

enum class DashRange(val label: String) { THIS_MONTH("This Month"), LAST_MONTH("Last Month"), CUSTOM("Custom") }

data class DeliveryDashboardUiState(
    /** The branch's transaction date (the phone's day if none): "this month" is its month. */
    val today: SimpleDate = SimpleDate.today(),
    val range: DashRange = DashRange.THIS_MONTH,
    val customFrom: SimpleDate? = null,
    val customTo: SimpleDate? = null,
    val isLoading: Boolean = false,
    val settled: Boolean = false,
    val rows: List<DeliveryInvoiceRow> = emptyList(),
    val refreshedAt: String = "",
    val sessionExpired: Boolean = false,
) {
    /** The window the page reads: this month so far, last month, or the boxes. */
    val window: Pair<SimpleDate, SimpleDate>
        get() {
            val monthStart = SimpleDate(today.year, today.month, 1)
            return when {
                range == DashRange.LAST_MONTH -> {
                    val lastDay = monthStart.plusDays(-1)
                    SimpleDate(lastDay.year, lastDay.month, 1) to lastDay
                }
                range == DashRange.CUSTOM && customFrom != null && customTo != null -> customFrom to customTo
                // Custom with a box still empty keeps reading this month.
                else -> monthStart to today
            }
        }
}

/**
 * The delivery system at a glance (DeliveryDashboard.tsx): one read of the
 * delivery report, the counts, and the two lists a dispatcher works from —
 * Partial (the next trip is planned against them) and Due for Delivery
 * (nothing has gone out yet). Re-reads every five minutes and on demand.
 */
class DeliveryDashboardViewModel(private val api: WebApi, session: SessionRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(
        DeliveryDashboardUiState(today = SimpleDate.fromDisplay(session.transactionDate) ?: SimpleDate.today()),
    )
    val uiState: StateFlow<DeliveryDashboardUiState> = _uiState.asStateFlow()

    init {
        // A cold start seeds from cached settings; follow the fresh date.
        viewModelScope.launch {
            session.transactionDates.collect { date ->
                val fresh = SimpleDate.fromDisplay(date) ?: return@collect
                if (fresh != _uiState.value.today) {
                    _uiState.update { it.copy(today = fresh) }
                    refresh()
                }
            }
        }
        viewModelScope.launch {
            while (true) {
                refresh()
                delay(5 * 60 * 1000L)
            }
        }
    }

    fun onRange(o: SelectorOption) {
        _uiState.update { it.copy(range = DashRange.valueOf(o.id)) }
        refresh()
    }

    fun onFrom(d: SimpleDate) { _uiState.update { it.copy(customFrom = d) }; refresh() }
    fun onTo(d: SimpleDate) { _uiState.update { it.copy(customTo = d) }; refresh() }

    fun refresh() {
        val (from, to) = _uiState.value.window
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            when (val r = api.deliveryReport(from.toApi(), to.toApi(), null, "delivery")) {
                is Resource.Success -> _uiState.update {
                    val now = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.US).format(java.util.Date())
                    it.copy(isLoading = false, settled = true, rows = r.data, refreshedAt = now)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isLoading = false, settled = true, rows = emptyList(), sessionExpired = r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer {
                val app = context.applicationContext
                DeliveryDashboardViewModel(ServiceLocator.provideWebApi(app), ServiceLocator.provideSessionRepository(app))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeliveryDashboardScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    viewModel: DeliveryDashboardViewModel = viewModel(factory = DeliveryDashboardViewModel.provideFactory(LocalContext.current)),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LogoutOnExpiry(state.sessionExpired, viewModel::onSessionExpiredHandled, onLogout)
    val rows = state.rows
    val (from, to) = state.window
    // The longest wait first.
    val partial = rows.filter { it.delivered > 0 && it.pending > 0 }.sortedByDescending { it.pending }
    val due = rows.filter { it.delivered <= 0 && it.pending > 0 }.sortedByDescending { it.pending }
    val openInvoice: (DeliveryInvoiceRow) -> Unit = { navController.navigate(ParityRoutes.delivery(it.vrNo)) }

    AuthenticatedShell(title = "Delivery System", currentRoute = Routes.HOME, navController = navController, onLogout = onLogout) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(Spacing.field)) {
            item {
                Text(
                    "${deliveryDate(from.toApi())} – ${deliveryDate(to.toApi())}" + if (state.refreshedAt.isNotBlank()) " · updated ${state.refreshedAt}" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.appColors.textOnScreenMuted,
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    AppSelectDropdown(
                        "Range",
                        DashRange.entries.map { SelectorOption(it.name, it.label) },
                        SelectorOption(state.range.name, state.range.label),
                        viewModel::onRange,
                        Modifier.weight(1f),
                    )
                    SecondaryButton(text = "Refresh", onClick = viewModel::refresh, isLoading = state.isLoading)
                }
            }
            if (state.range == DashRange.CUSTOM) {
                item { DateRangeFields(state.customFrom, state.customTo, viewModel::onFrom, viewModel::onTo, "From", "To") }
            }
            item {
                PrimaryButton(
                    text = "Open Delivery",
                    onClick = { navController.navigate(ParityRoutes.delivery(null)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                val dim = if (state.settled) 1f else 0.6f
                // Two to a row, the row as wide as the screen and its cards one height;
                // an odd last card takes the whole row (owner, 2026-12-07).
                val tiles = buildList<@Composable (Modifier) -> Unit> {
                    add { m -> StatTile("Invoices", AmountFormat.count(rows.size), "delivery invoices in this window", dim = dim, modifier = m) }
                    add { m -> StatTile("Complete", AmountFormat.count(rows.count { it.status == "complete" }), "everything ordered has gone out", MaterialTheme.appColors.success, dim, modifier = m) }
                    add { m -> StatTile("Partial", AmountFormat.count(rows.count { it.status == "partial" }), "some lines still to send", MaterialTheme.appColors.warning, dim, modifier = m) }
                    add { m -> StatTile("Not delivered", AmountFormat.count(rows.count { it.status == "none" }), "nothing has gone out yet", MaterialTheme.appColors.danger, dim, modifier = m) }
                    // Closed (rest cancelled) is counted in Invoices: its own tile, so the status tiles add up.
                    val closed = rows.count { it.status == "closed" }
                    if (closed > 0) {
                        add { m -> StatTile(stringResource(R.string.delivery_status_closed), AmountFormat.count(closed), stringResource(R.string.delivery_tile_closed_hint), MaterialTheme.appColors.text, dim, modifier = m) }
                    }
                    add { m -> StatTile("Ordered", qty(rows.sumOf { it.ordered }), "quantity billed across these invoices", dim = dim, modifier = m) }
                    add { m -> StatTile("Delivered", qty(rows.sumOf { it.delivered }), "quantity already dispatched", MaterialTheme.colorScheme.primary, dim, modifier = m) }
                    // Closed, never to be sent -- only once something was cancelled.
                    val cancelled = rows.sumOf { it.cancelled }
                    if (cancelled > 0) {
                        add { m -> StatTile(stringResource(R.string.delivery_col_cancelled), qty(cancelled), stringResource(R.string.delivery_tile_cancelled_hint), MaterialTheme.appColors.textMuted, dim, modifier = m) }
                    }
                    // The server's pending: ordered - delivered - cancelled.
                    val pending = rows.sumOf { it.pending }
                    add { m -> StatTile("Pending", qty(pending), "quantity still to load", if (pending > 0) MaterialTheme.appColors.warning else null, dim, modifier = m) }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    tiles.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { tile -> tile(Modifier.weight(1f).fillMaxHeight()) }
                        }
                    }
                }
            }
            item {
                DashListHeader("Partial Deliveries", partial.size) {
                    navController.navigate(ParityRoutes.deliveryReport(from.toApi(), to.toApi()))
                }
            }
            item {
                DeliveryInvoiceTable(
                    rows = partial,
                    emptyText = if (state.isLoading) "Loading…" else "No partially delivered invoices in this window.",
                    footerLabel = "Still to send across these invoices",
                    onOpenInvoice = openInvoice,
                    pendingOnly = true,
                    pendingColor = MaterialTheme.appColors.warning,
                )
            }
            item {
                DashListHeader("Due for Delivery", due.size) {
                    navController.navigate(ParityRoutes.deliveryReport(from.toApi(), to.toApi()))
                }
            }
            item {
                DeliveryInvoiceTable(
                    rows = due,
                    emptyText = if (state.isLoading) "Loading…" else "Nothing due — every invoice in this window has gone out.",
                    footerLabel = "Still to send across these invoices",
                    onOpenInvoice = openInvoice,
                    pendingOnly = true,
                    pendingColor = MaterialTheme.appColors.danger,
                )
            }
        }
    }
}

@Composable
private fun DashListHeader(title: String, count: Int, onOpenReport: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            modifier = Modifier.clickable(onClick = onOpenReport),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = AppFontWeight.Bold,
            color = MaterialTheme.appColors.textOnScreen,
        )
        Text("$count invoice${if (count == 1) "" else "s"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textOnScreenMuted)
    }
}

/** A dashboard tile: label, figure, and what the figure means. */
@Composable
fun StatTile(label: String, value: String, working: String, tone: Color? = null, dim: Float = 1f, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.appColors.textMuted.copy(alpha = dim))
            Text(
                value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = AppFontWeight.Bold,
                color = (tone ?: MaterialTheme.appColors.text).copy(alpha = dim),
            )
            Text(working, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textMuted.copy(alpha = dim))
        }
    }
}

// ---- Delivery (the voucher) -------------------------------------------------

/**
 * One invoice line. While a delivery is being edited, [delivered] holds what
 * the OTHER deliveries (and cancellations) took and [pending] the most this
 * delivery may carry -- the server's `others` / `max`.
 */
data class DeliveryLine(
    val uid: String,
    val label: String,
    val ordered: Double,
    val delivered: Double,
    val pending: Double,
    val qty: String,
    /** Closed by Cancel Undelivered Quantity; already out of [pending]. */
    val cancelled: Double = 0.0,
    /** What one cancelled unit is worth, before the invoice discount's share. */
    val netRate: Double = 0.0,
)

/** The delivery open in the form for editing: its handle, number and date. */
data class DeliveryEditing(val id: String, val vrNo: String, val date: String)

/** One line of the Cancel Undelivered Quantity dialog. */
data class CancelLine(val uid: String, val label: String, val pending: Double, val netRate: Double, val qty: String)

data class CreditNoteLine(val name: String, val quantity: Double, val rate: Double, val amount: Double)

/** One Cancel Undelivered Quantity on the loaded invoice (its credit note). */
data class CreditNoteRow(
    val idHashed: String,
    val vrNo: String,
    val date: String,
    val reason: String,
    val total: Double,
    val discount: Double,
    val net: Double,
    val live: Boolean,
    val createdBy: String,
    val lines: List<CreditNoteLine>,
)

/** A message the screen words from strings.xml (the view model has no locale). */
data class ResMsg(val id: Int, val args: List<Any> = emptyList())

/** Money to two places, the way the server rounds the credit note. */
private fun round2(v: Double): Double = Math.round(v * 100) / 100.0

/** What is wrong with one typed quantity (web qtyProblem). */
enum class QtyProblem { NOT_NUMBER, TOO_SMALL, OVER }

/**
 * Said under the box as it is typed; null = nothing wrong (blank is 0). The
 * server stores two decimals, so a figure that rounds to 0.00 is refused.
 * The box takes no '-', so a negative can only come from a paste: one message.
 */
internal fun deliveryQtyProblem(raw: String, max: Double): QtyProblem? {
    val text = raw.trim()
    if (text.isEmpty()) return null
    val q = text.toDoubleOrNull() ?: return QtyProblem.NOT_NUMBER
    if (q < 0 || q.isNaN() || q.isInfinite()) return QtyProblem.NOT_NUMBER
    if (q > 0 && round2(q) == 0.0) return QtyProblem.TOO_SMALL
    if (q > max + 0.0001) return QtyProblem.OVER
    return null
}

/** A cancel line's amount, or null while its figure is wrong: it adds nothing to the credit. */
internal fun cancelLineAmount(raw: String, pending: Double, netRate: Double): Double? =
    if (deliveryQtyProblem(raw, pending) != null) null
    else round2((raw.trim().toDoubleOrNull() ?: 0.0) * netRate)

/** Rows per page of the Recent Deliveries list (web LIST_PAGE_SIZE). */
private const val LIST_PAGE_SIZE = 15

private fun listPages(rows: Int): Int = maxOf(1, (rows + LIST_PAGE_SIZE - 1) / LIST_PAGE_SIZE)

data class DeliveryListRow(
    val idHashed: String,
    val vrNo: String,
    val date: String,
    val customer: String,
    val challanNo: String,
    val vehicleNo: String,
    val active: Boolean,
)

data class DeliveryHeader(
    val challanNo: String = "",
    val vehicleNo: String = "",
    val driverName: String = "",
    val driverMobile: String = "",
    val receiverName: String = "",
    val receiverMobile: String = "",
    val notes: String = "",
)

data class DeliveryUiState(
    val canCreate: Boolean = false,
    val canCancel: Boolean = false,
    val canEdit: Boolean = false,
    val canCancelRemaining: Boolean = false,
    /** Non-null while a saved delivery is open in the form. */
    val editing: DeliveryEditing? = null,
    val discountRatio: Double = 0.0,
    /** The walk-in Cash customer: no Cancel Undelivered Quantity. */
    val cashCustomer: Boolean = false,
    val cancellations: List<CreditNoteRow> = emptyList(),
    /** The Cancel Undelivered dialog's lines; null = closed. */
    val cancelLines: List<CancelLine>? = null,
    val cancelReason: String = "",
    val cancelKey: String = "",
    val cancelSaving: Boolean = false,
    // Shown inside the cancel dialog: a snackbar would sit behind it, unseen.
    val cancelProblem: ResMsg? = null,
    val cancelProblemText: String? = null,
    val confirmReverse: CreditNoteRow? = null,
    /** The credit note shown on screen (its paper prints from the web). */
    val showCreditNote: CreditNoteRow? = null,
    val resMessage: ResMsg? = null,
    val trxDate: String = "",
    val searchInvoice: String = "",
    val isLoadingInvoice: Boolean = false,
    val invoiceId: String = "",
    val lines: List<DeliveryLine> = emptyList(),
    val returned: Double = 0.0,
    /** 1 = the invoice took its own stock; nothing to deliver. Null until loaded. */
    val deductsOnInvoice: Int? = null,
    /** The loaded invoice is not approved yet: shown, never delivered (the server refuses). */
    val notApproved: Boolean = false,
    /** Every line of the loaded invoice has gone out or been cancelled. */
    val nothingPending: Boolean = false,
    val header: DeliveryHeader = DeliveryHeader(),
    val idempotencyKey: String = "",
    val isSaving: Boolean = false,
    val stockWarning: StockShortageWarning? = null,
    val pendingPayload: JsonObject? = null,
    val list: List<DeliveryListRow> = emptyList(),
    /** Recent Deliveries page, 15 rows each (web LIST_PAGE_SIZE). */
    val listPage: Int = 1,
    val isLoadingList: Boolean = false,
    val confirmCancel: DeliveryListRow? = null,
    val message: String? = null,
    val sessionExpired: Boolean = false,
) {
    val totalGoingOut: Double get() = lines.sumOf { it.qty.toDoubleOrNull() ?: 0.0 }

    val showCancelRemaining: Boolean
        get() = editing == null && deductsOnInvoice != 1 && canCancelRemaining && lines.any { it.pending > 0 }

    val cancelGoods: Double get() = round2(cancelLines.orEmpty().sumOf { cancelLineAmount(it.qty, it.pending, it.netRate) ?: 0.0 })
    val cancelShare: Double get() = round2(cancelGoods * discountRatio)
}

/**
 * Load an invoice by its number, see what is still pending, enter what goes
 * out on this trip, save; underneath, the deliveries already made, each
 * cancellable. A delivery is always dated on the branch's transaction date —
 * shown, not chosen (the server ignores any date sent).
 */
class DeliveryViewModel(
    private val api: WebApi,
    canCreate: Boolean,
    canCancel: Boolean,
    canEdit: Boolean,
    canCancelRemaining: Boolean,
    private val session: SessionRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        DeliveryUiState(
            canCreate = canCreate, canCancel = canCancel, canEdit = canEdit, canCancelRemaining = canCancelRemaining,
            trxDate = session.transactionDate.orEmpty(),
        ),
    )
    val uiState: StateFlow<DeliveryUiState> = _uiState.asStateFlow()

    private var autoLoaded = ""

    init {
        loadList()
        // The date shown is the session's: a cold start seeds it from cached
        // settings, so follow the fresh one when the refresh lands.
        viewModelScope.launch {
            session.transactionDates.collect { date -> _uiState.update { it.copy(trxDate = date) } }
        }
    }

    /** Opened from the dashboard with an invoice: load it, once. */
    fun autoLoad(invoiceNo: String?) {
        val no = invoiceNo?.trim().orEmpty()
        if (no.isEmpty() || autoLoaded == no) return
        autoLoaded = no
        _uiState.update { it.copy(searchInvoice = no) }
        loadInvoice(no)
    }

    fun onSearch(v: String) = _uiState.update { it.copy(searchInvoice = v) }
    fun onHeader(h: DeliveryHeader) = _uiState.update { it.copy(header = h) }
    fun onQty(uid: String, v: String) = _uiState.update { s ->
        s.copy(lines = s.lines.map { if (it.uid == uid) it.copy(qty = v.filter { c -> c.isDigit() || c == '.' }) else it })
    }

    fun load() {
        val no = _uiState.value.searchInvoice.trim()
        if (no.isEmpty()) {
            _uiState.update { it.copy(message = "Enter an invoice number") }
            return
        }
        loadInvoice(no)
    }

    /** [quiet]: a refresh after a cancel/reverse keeps that answer on screen. */
    private fun loadInvoice(no: String, quiet: Boolean = false) {
        _uiState.update { it.copy(isLoadingInvoice = true) }
        viewModelScope.launch {
            when (val r = api.post("delivery/pending", JsonObject().apply { addProperty("invoice_no", no) })) {
                is Resource.Success -> {
                    val d = r.data.jPayload()
                    val deducts = d.jStr("deducts_on_invoice").toDoubleOrNull()?.toInt()
                    // An older API sends neither flag: approved, and "nothing
                    // pending" worked out of the lines themselves.
                    val approved = d.get("is_approved")?.takeUnless { it.isJsonNull } == null || d.jBool("is_approved")
                    val loaded = d.jObjs("lines")
                    val allSent = d.jBool("nothing_pending") || (loaded.isNotEmpty() && loaded.all { l -> l.jNum("pending") <= 0 })
                    // The message says what the box on the page says: an invoice that
                    // took its own stock, or has nothing left, has nothing to approve for.
                    val loadMsg = when {
                        deducts == 1 -> ResMsg(R.string.delivery_stock_on_invoice)
                        allSent -> ResMsg(R.string.delivery_nothing_pending)
                        !approved -> ResMsg(R.string.delivery_not_approved)
                        else -> ResMsg(R.string.delivery_invoice_loaded)
                    }
                    _uiState.update {
                        it.copy(
                            isLoadingInvoice = false,
                            notApproved = !approved,
                            nothingPending = allSent,
                            invoiceId = d.jStr("mtmId"),
                            returned = d.jNum("returned"),
                            deductsOnInvoice = deducts,
                            lines = loaded.map { l ->
                                val pending = l.jNum("pending")
                                DeliveryLine(
                                    uid = l.jStr("sales_line_uid"),
                                    label = productLabel(l),
                                    ordered = l.jNum("ordered"),
                                    delivered = l.jNum("delivered"),
                                    pending = pending,
                                    qty = if (pending > 0) trimZero(pending) else "0",
                                    cancelled = l.jNum("cancelled"),
                                    netRate = l.jNum("net_rate"),
                                )
                            },
                            discountRatio = d.jNum("discount_ratio"),
                            cashCustomer = d.jStr("cash_customer").let { c -> c == "1" || c == "true" },
                            cancellations = d.jObjs("cancellations").map(::creditNoteRow),
                            idempotencyKey = UUID.randomUUID().toString(),
                            message = if (quiet) it.message else null,
                            resMessage = if (quiet) it.resMessage else loadMsg,
                        )
                    }
                }
                is Resource.Error -> _uiState.update {
                    // All of it, so a save cannot go out against the invoice loaded before.
                    clearedForm(it).copy(searchInvoice = it.searchInvoice, isLoadingInvoice = false, message = r.message, sessionExpired = r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    /** "code - name", the code only when there is one. */
    private fun productLabel(l: JsonObject): String {
        val code = l.jStr("product_code").ifBlank { l.jPath("product.code") }.ifBlank { l.jStr("code") }
        val name = l.jStr("product_name").ifBlank { l.jPath("product.name") }
        return listOf(code, name).filter { it.isNotBlank() }.joinToString(" - ").ifBlank { l.jStr("product_id").ifBlank { "-" } }
    }

    private fun creditNoteRow(o: JsonObject) = CreditNoteRow(
        idHashed = o.jStr("id_hashed"),
        vrNo = o.jStr("vr_no"),
        date = o.jStr("cancel_date"),
        reason = o.jStr("reason"),
        total = o.jNum("total"),
        discount = o.jNum("discount"),
        net = o.jNum("net"),
        live = o.jStr("status") == "1",
        createdBy = o.jStr("created_by"),
        lines = o.jObjs("lines").map { l ->
            CreditNoteLine(l.jStr("product_name").ifBlank { "-" }, l.jNum("quantity"), l.jNum("rate"), l.jNum("amount"))
        },
    )

    private fun trimZero(v: Double): String = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()

    private fun say(id: Int, vararg args: Any) = _uiState.update { it.copy(resMessage = ResMsg(id, args.toList())) }

    /**
     * Open a saved delivery in the form. Each line's box holds what this
     * delivery carries; "pending" becomes the most it may carry.
     */
    fun startEdit(row: DeliveryListRow) {
        viewModelScope.launch {
            when (val r = api.post("delivery/edit", JsonObject().apply { addProperty("id", row.idHashed) })) {
                is Resource.Success -> {
                    val d = r.data.jPayload()
                    val id = d.jStr("id_hashed").ifBlank { row.idHashed }
                    _uiState.update {
                        it.copy(
                            editing = DeliveryEditing(id, d.jStr("vr_no").ifBlank { row.vrNo }, d.jStr("delivery_date").ifBlank { row.date }),
                            invoiceId = id,
                            searchInvoice = d.jStr("invoice_no"),
                            deductsOnInvoice = 0,
                            notApproved = false,
                            nothingPending = false,
                            returned = 0.0,
                            lines = d.jObjs("edit_lines").map { l ->
                                val mine = l.jNum("quantity")
                                DeliveryLine(
                                    uid = l.jStr("sales_line_uid"),
                                    label = productLabel(l),
                                    ordered = l.jNum("ordered"),
                                    delivered = l.jNum("others"),
                                    pending = l.jNum("max"),
                                    qty = if (mine > 0) trimZero(mine) else "",
                                )
                            },
                            header = DeliveryHeader(
                                challanNo = d.jStr("challan_no"), vehicleNo = d.jStr("vehicle_no"),
                                driverName = d.jStr("driver_name"), driverMobile = d.jStr("driver_mobile"),
                                receiverName = d.jStr("receiver_name"), receiverMobile = d.jStr("receiver_mobile"),
                                notes = d.jStr("notes"),
                            ),
                            idempotencyKey = "", pendingPayload = null,
                            discountRatio = 0.0, cashCustomer = false, cancellations = emptyList(), cancelLines = null,
                        )
                    }
                }
                is Resource.Error -> _uiState.update {
                    if (r.message.isBlank()) it.copy(resMessage = ResMsg(R.string.delivery_edit_load_failed))
                    else it.copy(message = r.message, sessionExpired = r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    /** Leave the edit without saving: the form goes back to a new delivery. */
    fun stopEdit() = _uiState.update { clearedForm(it) }

    private fun clearedForm(s: DeliveryUiState) = s.copy(
        editing = null, searchInvoice = "", invoiceId = "", lines = emptyList(), returned = 0.0,
        deductsOnInvoice = null, notApproved = false, nothingPending = false, header = DeliveryHeader(), idempotencyKey = "", pendingPayload = null,
        discountRatio = 0.0, cashCustomer = false, cancellations = emptyList(), cancelLines = null,
    )

    fun save() {
        val s = _uiState.value
        if (s.invoiceId.isBlank()) {
            _uiState.update { it.copy(message = "Load an invoice first") }
            return
        }
        if (s.editing == null && s.nothingPending) return say(R.string.delivery_nothing_pending)
        if (s.editing == null && s.notApproved) return say(R.string.delivery_not_approved)
        // Every line checked before anything is sent: a blank box is 0, but a
        // bad figure or more than may go is named back, not dropped.
        for (l in s.lines) {
            val raw = l.qty.trim()
            if (raw.isEmpty()) continue
            val q = raw.toDoubleOrNull()
            if (q == null || q < 0) return say(R.string.delivery_qty_invalid, l.label)
            if (q > 0 && round2(q) == 0.0) return say(R.string.delivery_qty_too_small_for, l.label)
            if (q > l.pending + 0.0001) {
                return say(if (s.editing != null) R.string.delivery_qty_over_max else R.string.delivery_qty_over_pending, l.label, trimZero(l.pending), raw)
            }
        }
        val lines = JsonArray()
        s.lines.filter { (it.qty.toDoubleOrNull() ?: 0.0) > 0 }.forEach { l ->
            lines.add(JsonObject().apply {
                addProperty("sales_line_uid", l.uid)
                addProperty("quantity", l.qty.toDouble())
            })
        }
        if (lines.size() == 0) {
            if (s.editing != null) return say(R.string.delivery_edit_all_zero)
            _uiState.update { it.copy(message = "Enter a quantity to deliver") }
            return
        }
        val h = s.header
        val payload = JsonObject().apply {
            if (s.editing != null) {
                addProperty("id", s.editing.id)
            } else {
                addProperty("mtmId", s.invoiceId)
                addProperty("idempotency_key", s.idempotencyKey)
            }
            addProperty("challan_no", h.challanNo)
            addProperty("vehicle_no", h.vehicleNo)
            addProperty("driver_name", h.driverName)
            addProperty("driver_mobile", h.driverMobile)
            addProperty("receiver_name", h.receiverName)
            addProperty("receiver_mobile", h.receiverMobile)
            addProperty("notes", h.notes)
            add("lines", lines)
        }
        send(payload, allowNegative = false)
    }

    /** Sent again, with allow_negative, once the dispatcher says to go on. */
    fun continueDespiteShortage() {
        val payload = _uiState.value.pendingPayload ?: return
        _uiState.update { it.copy(stockWarning = null) }
        send(payload, allowNegative = true)
    }

    fun dismissShortage() = _uiState.update { it.copy(stockWarning = null, pendingPayload = null) }

    private fun send(payload: JsonObject, allowNegative: Boolean) {
        if (_uiState.value.isSaving) return
        _uiState.update { it.copy(isSaving = true) }
        val body = payload.deepCopy().apply { if (allowNegative) addProperty("allow_negative", true) }
        val editing = _uiState.value.editing != null
        viewModelScope.launch {
            // The server dates the delivery itself, but the user must not send
            // one while the date on screen is still the unconfirmed cached one.
            // An edit keeps its own date, so it has none to check.
            val shown = _uiState.value.trxDate
            val problem = when {
                editing -> null
                !session.confirmFresh() -> SessionRepository.UNCONFIRMED_DATE_MESSAGE
                session.transactionDate.orEmpty() != shown -> {
                    _uiState.update { it.copy(trxDate = session.transactionDate.orEmpty()) }
                    "The transaction date is now ${session.transactionDate.orEmpty()}. Check and save again."
                }
                else -> null
            }
            if (problem != null) {
                _uiState.update { it.copy(isSaving = false, message = problem) }
                return@launch
            }
            when (val r = api.postEnvelope(if (editing) "delivery/update" else "delivery/store", body)) {
                is Resource.Success -> {
                    val obj = r.data
                    val shortage = parseStockShortage(obj)
                    val ok = obj.get("success")?.takeIf { it.isJsonPrimitive }?.asBoolean == true
                    when {
                        // Not enough stock on the book: nothing saved, nothing wrong.
                        shortage != null -> _uiState.update {
                            it.copy(isSaving = false, stockWarning = shortage, pendingPayload = payload)
                        }
                        // Judged by what came back, not by whether a message did.
                        !ok -> _uiState.update {
                            it.copy(isSaving = false, message = WebApi.messageOf(obj).ifBlank { "Failed to save the delivery" })
                        }
                        else -> {
                            _uiState.update {
                                clearedForm(it).copy(isSaving = false, message = obj.jStr("message").ifBlank { "Delivery saved" })
                            }
                            loadList()
                        }
                    }
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isSaving = false, message = r.message, sessionExpired = r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun loadList() {
        _uiState.update { it.copy(isLoadingList = true) }
        viewModelScope.launch {
            when (val r = api.post("delivery/list")) {
                is Resource.Success -> _uiState.update {
                    it.copy(
                        isLoadingList = false,
                        listPage = 1,
                        list = r.data.jRows().map { o ->
                            DeliveryListRow(
                                idHashed = o.jStr("id_hashed"),
                                vrNo = o.jPath("main_transaction.vr_no"),
                                date = o.jStr("delivery_date"),
                                customer = o.jPath("customer.name"),
                                challanNo = o.jStr("challan_no"),
                                vehicleNo = o.jStr("vehicle_no"),
                                active = o.jStr("status") == "1",
                            )
                        },
                    )
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isLoadingList = false, message = r.message, sessionExpired = r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onListPage(page: Int) = _uiState.update { it.copy(listPage = page.coerceIn(1, listPages(it.list.size))) }

    fun askCancel(row: DeliveryListRow) = _uiState.update { it.copy(confirmCancel = row) }
    fun dismissCancel() = _uiState.update { it.copy(confirmCancel = null) }

    fun confirmCancel() {
        val row = _uiState.value.confirmCancel ?: return
        _uiState.update { it.copy(confirmCancel = null) }
        viewModelScope.launch {
            when (val r = api.post("delivery/cancel", JsonObject().apply { addProperty("id", row.idHashed) })) {
                is Resource.Success -> {
                    _uiState.update { it.copy(message = "Delivery cancelled") }
                    loadList()
                }
                is Resource.Error -> _uiState.update { it.copy(message = r.message, sessionExpired = r.isUnauthorized) }
                Resource.Loading -> Unit
            }
        }
    }

    // ---- Cancel Undelivered Quantity ----

    /** Open the dialog with every pending line, each defaulting to all of it. */
    fun openCancelRemaining() = _uiState.update { s ->
        s.copy(
            cancelLines = s.lines.filter { it.pending > 0 }.map { CancelLine(it.uid, it.label, it.pending, it.netRate, trimZero(it.pending)) },
            cancelReason = "",
            cancelKey = UUID.randomUUID().toString(),
            cancelProblem = null,
            cancelProblemText = null,
        )
    }

    fun dismissCancelRemaining() = _uiState.update { if (it.cancelSaving) it else it.copy(cancelLines = null) }
    fun onCancelReason(v: String) = _uiState.update { it.copy(cancelReason = v, cancelProblem = null, cancelProblemText = null) }
    fun onCancelQty(uid: String, v: String) = _uiState.update { s ->
        s.copy(
            cancelLines = s.cancelLines?.map { if (it.uid == uid) it.copy(qty = v.filter { c -> c.isDigit() || c == '.' }) else it },
            cancelProblem = null,
            cancelProblemText = null,
        )
    }

    private fun sayCancel(id: Int, vararg args: Any) = _uiState.update { it.copy(cancelProblem = ResMsg(id, args.toList())) }

    fun confirmCancelRemaining() {
        val s = _uiState.value
        val cancelLines = s.cancelLines ?: return
        if (s.cancelSaving) return
        for (l in cancelLines) {
            val raw = l.qty.trim()
            if (raw.isEmpty()) continue
            val q = raw.toDoubleOrNull()
            if (q == null || q < 0) return sayCancel(R.string.delivery_qty_invalid, l.label)
            if (q > 0 && round2(q) == 0.0) return sayCancel(R.string.delivery_qty_too_small_for, l.label)
            if (q > l.pending + 0.0001) return sayCancel(R.string.delivery_cr_qty_over, l.label, trimZero(l.pending), raw)
        }
        val lines = JsonArray()
        cancelLines.filter { (it.qty.toDoubleOrNull() ?: 0.0) > 0 }.forEach { l ->
            lines.add(JsonObject().apply {
                addProperty("sales_line_uid", l.uid)
                addProperty("quantity", l.qty.toDouble())
            })
        }
        if (lines.size() == 0) return sayCancel(R.string.delivery_cr_enter_qty)
        if (s.cancelReason.isBlank()) return sayCancel(R.string.delivery_cr_reason_required)
        val body = JsonObject().apply {
            addProperty("mtmId", s.invoiceId)
            addProperty("reason", s.cancelReason.trim())
            // Same key on a retry, so a timed-out first try is not posted twice.
            addProperty("idempotency_key", s.cancelKey)
            add("lines", lines)
        }
        _uiState.update { it.copy(cancelSaving = true) }
        viewModelScope.launch {
            when (val r = api.post("delivery/cancel-remaining", body)) {
                is Resource.Success -> {
                    val msg = r.data.jStr("message")
                    _uiState.update {
                        it.copy(cancelSaving = false, cancelLines = null, message = msg.ifBlank { null },
                            resMessage = if (msg.isBlank()) ResMsg(R.string.delivery_cr_done) else null)
                    }
                    reloadInvoice()
                }
                // The server's refusal, as it words it.
                is Resource.Error -> _uiState.update {
                    it.copy(cancelSaving = false, cancelProblemText = r.message, sessionExpired = r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun askReverse(row: CreditNoteRow) = _uiState.update { it.copy(confirmReverse = row) }
    fun dismissReverse() = _uiState.update { it.copy(confirmReverse = null) }

    /** Administrators only -- the server refuses anyone else, and says so. */
    fun confirmReverse() {
        val row = _uiState.value.confirmReverse ?: return
        _uiState.update { it.copy(confirmReverse = null) }
        viewModelScope.launch {
            when (val r = api.post("delivery/cancel-remaining/reverse", JsonObject().apply { addProperty("id", row.idHashed) })) {
                is Resource.Success -> {
                    val msg = r.data.jStr("message")
                    _uiState.update {
                        it.copy(message = msg.ifBlank { null }, resMessage = if (msg.isBlank()) ResMsg(R.string.delivery_cr_reversed) else null)
                    }
                    reloadInvoice()
                }
                is Resource.Error -> _uiState.update { it.copy(message = r.message, sessionExpired = r.isUnauthorized) }
                Resource.Loading -> Unit
            }
        }
    }

    fun showCreditNote(row: CreditNoteRow?) = _uiState.update { it.copy(showCreditNote = row) }

    private fun reloadInvoice() {
        val no = _uiState.value.searchInvoice.trim()
        if (no.isNotEmpty()) loadInvoice(no, quiet = true)
    }

    fun onMessageShown() = _uiState.update { it.copy(message = null, resMessage = null) }
    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer {
                val app = context.applicationContext
                val settings = ServiceLocator.provideSessionManager(app).state.value.settings
                DeliveryViewModel(
                    api = ServiceLocator.provideWebApi(app),
                    canCreate = Permissions.has(settings?.permissions, "delivery.create"),
                    canCancel = Permissions.has(settings?.permissions, "delivery.cancel"),
                    canEdit = Permissions.has(settings?.permissions, "delivery.edit"),
                    canCancelRemaining = Permissions.has(settings?.permissions, "delivery.cancel_remaining"),
                    session = ServiceLocator.provideSessionRepository(app),
                )
            }
        }
    }
}

@Composable
fun DeliveryScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    invoiceNo: String? = null,
    viewModel: DeliveryViewModel = viewModel(factory = DeliveryViewModel.provideFactory(LocalContext.current)),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LogoutOnExpiry(state.sessionExpired, viewModel::onSessionExpiredHandled, onLogout)
    val resMessage = state.resMessage?.let { stringResource(it.id, *it.args.toTypedArray()) }
    SnackOnMessage(state.message ?: resMessage, snackbar, viewModel::onMessageShown)
    LaunchedEffect(invoiceNo) { viewModel.autoLoad(invoiceNo) }
    val listState = rememberLazyListState()
    val editing = state.editing
    // Opening a delivery for edit brings the form into view, as the web scrolls up.
    LaunchedEffect(editing) { if (editing != null) listState.animateScrollToItem(0) }

    AuthenticatedShell(title = "Delivery", currentRoute = Routes.INVOICES, navController = navController, onLogout = onLogout) {
        Box(Modifier.fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.canCreate || editing != null) {
                    if (editing != null) item {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                stringResource(R.string.delivery_editing_note, editing.vrNo, state.searchInvoice.ifBlank { "-" }),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            SecondaryButton(text = stringResource(R.string.delivery_cancel_edit), onClick = viewModel::stopEdit, enabled = !state.isSaving)
                        }
                    } else item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                            AppTextField(
                                value = state.searchInvoice,
                                onValueChange = viewModel::onSearch,
                                label = "Search invoice number",
                                caption = "Invoice No.",
                                imeAction = ImeAction.Search,
                                keyboardActions = KeyboardActions(onSearch = { viewModel.load() }),
                                modifier = Modifier.weight(1f),
                            )
                            PrimaryButton(text = "Load", onClick = viewModel::load, isLoading = state.isLoadingInvoice)
                        }
                    }
                    if (state.lines.isNotEmpty() && state.deductsOnInvoice == 1) {
                        item {
                            Notice(stringResource(R.string.delivery_stock_on_invoice), MaterialTheme.appColors.warning)
                        }
                    }
                    if (state.lines.isNotEmpty() && state.deductsOnInvoice != 1 && editing == null) {
                        // Nothing pending wins: never the approve-first box beside it.
                        if (state.nothingPending) item { Notice(stringResource(R.string.delivery_nothing_pending), MaterialTheme.appColors.textOnScreenMuted) }
                        else if (state.notApproved) item { Notice(stringResource(R.string.delivery_not_approved), MaterialTheme.appColors.warning) }
                    }
                    if (state.lines.isNotEmpty() && state.deductsOnInvoice != 1) {
                        items(state.lines, key = { it.uid }) { line -> PendingLineCard(line, state.lines.indexOf(line) + 1, editing != null, viewModel::onQty) }
                        if (state.returned > 0) {
                            item {
                                Text(
                                    "Returned against this invoice: ${kitMoney(state.returned)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.appColors.textOnScreenMuted,
                                )
                            }
                        }
                        if (editing == null && state.cancellations.isNotEmpty()) {
                            item {
                                Text(
                                    stringResource(R.string.delivery_cr_history).uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = AppFontWeight.SemiBold,
                                    color = MaterialTheme.appColors.textOnScreenMuted,
                                )
                            }
                            items(state.cancellations, key = { "cn-" + it.idHashed.ifBlank { it.vrNo } }) { row ->
                                CreditNoteCard(row, state.canCancelRemaining, viewModel::showCreditNote, viewModel::askReverse)
                            }
                        }
                        item { DeliveryHeaderFields(deliveryDate(editing?.date ?: state.trxDate), state.header, viewModel::onHeader) }
                        if (state.showCancelRemaining) {
                            item {
                                if (state.cashCustomer) {
                                    Text(
                                        stringResource(R.string.delivery_cr_cash_customer),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.appColors.textOnScreenMuted,
                                    )
                                } else {
                                    SecondaryButton(
                                        text = stringResource(R.string.delivery_cr_button),
                                        onClick = viewModel::openCancelRemaining,
                                        enabled = !state.isSaving,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Total going out: ${kitMoney(state.totalGoingOut)}", fontWeight = AppFontWeight.SemiBold)
                                PrimaryButton(
                                    text = if (state.isSaving) "Saving..." else if (editing != null) stringResource(R.string.delivery_update) else "Save Delivery",
                                    onClick = viewModel::save,
                                    isLoading = state.isSaving,
                                    enabled = !state.isSaving && (editing != null || (!state.notApproved && !state.nothingPending)),
                                )
                            }
                        }
                    }
                }
                item {
                    Text(
                        "RECENT DELIVERIES",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = AppFontWeight.SemiBold,
                        color = MaterialTheme.appColors.textOnScreenMuted,
                    )
                }
                when {
                    state.isLoadingList && state.list.isEmpty() -> item { ReportLoading() }
                    state.list.isEmpty() -> item { ReportNote("No deliveries yet.") }
                    else -> {
                        val pages = listPages(state.list.size)
                        val page = state.listPage.coerceIn(1, pages)
                        val shown = state.list.drop((page - 1) * LIST_PAGE_SIZE).take(LIST_PAGE_SIZE)
                        items(shown, key = { it.idHashed.ifBlank { it.vrNo } }) { row ->
                            DeliveryListCard(row, state.canCancel, state.canEdit, viewModel::askCancel, viewModel::startEdit)
                        }
                        if (pages > 1) item { ListPager(page, pages, state.list.size, viewModel::onListPage) }
                    }
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }

    state.stockWarning?.let { warning ->
        StockShortageDialog(
            warning = warning,
            action = "deliver",
            blockedAction = "delivering",
            onCancel = viewModel::dismissShortage,
            onContinue = viewModel::continueDespiteShortage,
        )
    }
    state.confirmCancel?.let {
        AppAlertDialog(
            title = "Cancel delivery?",
            message = "Cancel this delivery? The stock will go back to the godown.",
            confirmText = "Cancel Delivery",
            onConfirm = viewModel::confirmCancel,
            onDismiss = viewModel::dismissCancel,
            dismissText = "Keep",
            destructive = true,
        )
    }
    state.cancelLines?.let { lines -> CancelRemainingDialog(state, lines, viewModel) }
    state.confirmReverse?.let {
        AppAlertDialog(
            title = stringResource(R.string.delivery_cr_reverse_title),
            message = stringResource(R.string.delivery_cr_reverse_confirm),
            confirmText = stringResource(R.string.delivery_cr_reverse),
            onConfirm = viewModel::confirmReverse,
            onDismiss = viewModel::dismissReverse,
            destructive = true,
        )
    }
    state.showCreditNote?.let { CreditNoteDialog(it, state.searchInvoice) { viewModel.showCreditNote(null) } }
}

@Composable
private fun CancelRemainingDialog(state: DeliveryUiState, lines: List<CancelLine>, viewModel: DeliveryViewModel) {
    AppDialog(
        title = stringResource(R.string.delivery_cr_title),
        confirmText = stringResource(R.string.delivery_cr_confirm),
        onConfirm = viewModel::confirmCancelRemaining,
        onDismiss = viewModel::dismissCancelRemaining,
        dismissText = stringResource(R.string.delivery_cr_close),
        destructive = true,
        isLoading = state.cancelSaving,
        dismissOnOutside = false,
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.delivery_cr_intro), style = MaterialTheme.typography.bodySmall)
            val problem = state.cancelProblemText ?: state.cancelProblem?.let { stringResource(it.id, *it.args.toTypedArray()) }
            if (!problem.isNullOrBlank()) {
                Text(problem, color = MaterialTheme.appColors.danger, style = MaterialTheme.typography.bodySmall, fontWeight = AppFontWeight.SemiBold)
            }
            lines.forEach { l ->
                val amount = cancelLineAmount(l.qty, l.pending, l.netRate)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(l.label, fontWeight = AppFontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                    Text(
                        stringResource(R.string.delivery_cr_line_info, qty(l.pending), kitMoney(l.netRate), amount?.let(::kitMoney) ?: "-"),
                        style = MaterialTheme.typography.labelSmall,
                    )
                    AppTextField(
                        value = l.qty,
                        onValueChange = { viewModel.onCancelQty(l.uid, it) },
                        label = "0",
                        caption = stringResource(R.string.delivery_cr_cancel_qty),
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    QtyProblemText(deliveryQtyProblem(l.qty, l.pending), l.pending)
                }
            }
            AppTextField(
                value = state.cancelReason,
                onValueChange = viewModel::onCancelReason,
                label = stringResource(R.string.delivery_cr_reason_placeholder),
                caption = stringResource(R.string.delivery_cr_reason),
                modifier = Modifier.fillMaxWidth(),
            )
            AmountRow(stringResource(R.string.delivery_cr_total), state.cancelGoods)
            AmountRow(stringResource(R.string.delivery_cr_discount_share), state.cancelShare)
            AmountRow(stringResource(R.string.delivery_cr_net), round2(state.cancelGoods - state.cancelShare), bold = true)
        }
    }
}

@Composable
private fun AmountRow(label: String, value: Double, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        val weight = if (bold) AppFontWeight.SemiBold else null
        Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = weight)
        Text(kitMoney(value), style = MaterialTheme.typography.bodySmall, fontWeight = weight)
    }
}

@Composable
private fun CreditNoteCard(row: CreditNoteRow, canReverse: Boolean, onShow: (CreditNoteRow) -> Unit, onReverse: (CreditNoteRow) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).alpha(if (row.live) 1f else 0.6f)) {
                Text(
                    listOf(row.vrNo.ifBlank { "-" }, deliveryDate(row.date).takeUnless { it == "-" }.orEmpty()).filter { it.isNotBlank() }.joinToString(" · "),
                    fontWeight = AppFontWeight.SemiBold,
                    style = MaterialTheme.typography.bodySmall,
                )
                row.lines.forEach { l ->
                    Text("${l.name} × ${qty(l.quantity)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted)
                }
                Text(
                    "${stringResource(R.string.delivery_cr_net)}: ${kitMoney(row.net)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = AppFontWeight.SemiBold,
                )
                if (row.reason.isNotBlank()) {
                    Text(stringResource(R.string.delivery_cr_reason_value, row.reason), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted)
                }
                if (row.createdBy.isNotBlank()) {
                    Text(stringResource(R.string.delivery_cr_by, row.createdBy), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted)
                }
                Text(
                    stringResource(if (row.live) R.string.delivery_status_active else R.string.delivery_cr_reversed_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (row.live) MaterialTheme.appColors.success else MaterialTheme.appColors.textMuted,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                LinkButton(text = stringResource(R.string.delivery_cr_print), onClick = { onShow(row) })
                if (row.live && canReverse) {
                    LinkButton(text = stringResource(R.string.delivery_cr_reverse), onClick = { onReverse(row) }, color = MaterialTheme.appColors.dangerText)
                }
            }
        }
    }
}

/**
 * The credit note, on screen: the app has no paper for it (the delivery
 * challan prints from the web too), so the figures are shown instead.
 */
@Composable
private fun CreditNoteDialog(row: CreditNoteRow, invoiceNo: String, onClose: () -> Unit) {
    AppDialog(
        title = stringResource(R.string.delivery_cr_credit_note),
        confirmText = stringResource(R.string.delivery_cr_close),
        onConfirm = onClose,
        onDismiss = onClose,
        showDismiss = false,
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.delivery_cr_vr_no, row.vrNo.ifBlank { "-" }), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.delivery_cr_date, deliveryDate(row.date)), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.delivery_cr_invoice, invoiceNo.ifBlank { "-" }), style = MaterialTheme.typography.bodySmall)
            if (row.reason.isNotBlank()) Text(stringResource(R.string.delivery_cr_reason_value, row.reason), style = MaterialTheme.typography.bodySmall)
            row.lines.forEach { l ->
                Text(
                    "${l.name}: ${qty(l.quantity)} × ${kitMoney(l.rate)} = ${kitMoney(l.amount)}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            AmountRow(stringResource(R.string.delivery_cr_total), row.total)
            AmountRow(stringResource(R.string.delivery_cr_discount_share), row.discount)
            AmountRow(stringResource(R.string.delivery_cr_net), row.net, bold = true)
            Text(stringResource(R.string.delivery_cr_print_note), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted)
            Text(stringResource(R.string.delivery_cr_screen_only), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PendingLineCard(line: DeliveryLine, sl: Int, editing: Boolean, onQty: (String, String) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("$sl. ${line.label}", fontWeight = AppFontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                Text("Ordered: ${kitMoney(line.ordered)}", style = MaterialTheme.typography.labelSmall)
                if (editing) {
                    // While editing: what the other deliveries took, and the most this one may carry.
                    Text(stringResource(R.string.delivery_line_other_deliveries, kitMoney(line.delivered)), style = MaterialTheme.typography.labelSmall)
                    Text(stringResource(R.string.delivery_line_max_on_this, kitMoney(line.pending)), style = MaterialTheme.typography.labelSmall, fontWeight = AppFontWeight.SemiBold)
                } else {
                    Text("Delivered: ${kitMoney(line.delivered)}", style = MaterialTheme.typography.labelSmall)
                    Text(stringResource(R.string.delivery_line_cancelled, kitMoney(line.cancelled)), style = MaterialTheme.typography.labelSmall)
                    Text("Pending: ${kitMoney(line.pending)}", style = MaterialTheme.typography.labelSmall, fontWeight = AppFontWeight.SemiBold)
                }
            }
            AppTextField(
                value = line.qty,
                onValueChange = { onQty(line.uid, it) },
                label = "0",
                caption = if (editing) stringResource(R.string.delivery_line_this_delivery) else "Deliver Now",
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.fillMaxWidth(),
            )
            QtyProblemText(deliveryQtyProblem(line.qty, line.pending), line.pending)
        }
    }
}

@Composable
private fun DeliveryHeaderFields(trxDate: String, h: DeliveryHeader, onChange: (DeliveryHeader) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Shown, not chosen: the server dates a delivery itself.
        AppTextField(value = trxDate, onValueChange = {}, label = "", caption = "Delivery Date", enabled = false, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTextField(h.challanNo, { onChange(h.copy(challanNo = it)) }, label = "Challan No", caption = "Challan No", modifier = Modifier.weight(1f))
            AppTextField(h.vehicleNo, { onChange(h.copy(vehicleNo = it)) }, label = "Vehicle No", caption = "Vehicle No", modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTextField(h.driverName, { onChange(h.copy(driverName = it)) }, label = "Driver Name", caption = "Driver Name", modifier = Modifier.weight(1f))
            AppTextField(h.driverMobile, { onChange(h.copy(driverMobile = it)) }, label = "Driver Mobile", caption = "Driver Mobile", keyboardType = KeyboardType.Phone, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTextField(h.receiverName, { onChange(h.copy(receiverName = it)) }, label = "Receiver Name", caption = "Receiver Name", modifier = Modifier.weight(1f))
            AppTextField(h.receiverMobile, { onChange(h.copy(receiverMobile = it)) }, label = "Receiver Mobile", caption = "Receiver Mobile", keyboardType = KeyboardType.Phone, modifier = Modifier.weight(1f))
        }
        AppTextField(h.notes, { onChange(h.copy(notes = it)) }, label = "Notes", caption = "Notes", modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun DeliveryListCard(
    row: DeliveryListRow,
    canCancel: Boolean,
    canEdit: Boolean,
    onCancel: (DeliveryListRow) -> Unit,
    onEdit: (DeliveryListRow) -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(row.vrNo.ifBlank { "-" }, fontWeight = AppFontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                Text(
                    listOf(deliveryDate(row.date).takeUnless { it == "-" }.orEmpty(), row.customer).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "-" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.appColors.textMuted,
                )
                Text(
                    "Challan: ${row.challanNo.ifBlank { "-" }} · Vehicle: ${row.vehicleNo.ifBlank { "-" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.appColors.textMuted,
                )
                Text(
                    if (row.active) "Active" else "Cancelled",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (row.active) MaterialTheme.appColors.success else MaterialTheme.appColors.danger,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                if (canEdit && row.active) {
                    LinkButton(text = stringResource(R.string.delivery_edit), onClick = { onEdit(row) })
                }
                if (canCancel && row.active) {
                    LinkButton(text = "Cancel", onClick = { onCancel(row) }, color = MaterialTheme.appColors.dangerText)
                }
            }
        }
    }
}

/** A boxed note above the lines: stock taken on the invoice, nothing pending, not approved. */
@Composable
private fun Notice(text: String, tone: Color) {
    Text(
        text,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, tone, MaterialTheme.shapes.small)
            .padding(12.dp),
        style = MaterialTheme.typography.bodySmall,
        color = tone,
    )
}

/** The quantity box's problem, under it, as it is typed. */
@Composable
private fun QtyProblemText(problem: QtyProblem?, max: Double) {
    problem ?: return
    val text = when (problem) {
        QtyProblem.NOT_NUMBER -> stringResource(R.string.delivery_qty_not_number)
        QtyProblem.TOO_SMALL -> stringResource(R.string.delivery_qty_too_small)
        QtyProblem.OVER -> stringResource(R.string.delivery_qty_over_inline, qty(max))
    }
    Text(text, color = MaterialTheme.appColors.dangerText, style = MaterialTheme.typography.labelSmall)
}

/** Previous / Next under Recent Deliveries. */
@Composable
internal fun ListPager(page: Int, pages: Int, total: Int, onPage: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        LinkButton(text = stringResource(R.string.delivery_page_prev), onClick = { onPage(page - 1) }, enabled = page > 1)
        Text(stringResource(R.string.delivery_page_of, page, pages, total), style = MaterialTheme.typography.bodySmall)
        LinkButton(text = stringResource(R.string.delivery_page_next), onClick = { onPage(page + 1) }, enabled = page < pages)
    }
}
