package com.example.cashbookbd.ui.dashboard

import com.example.cashbookbd.ui.theme.PillShape
import com.example.cashbookbd.ui.theme.asTint
import com.example.cashbookbd.ui.theme.muted
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.AppShape
import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.compose.ui.layout.layout
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import com.example.cashbookbd.ui.components.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.example.cashbookbd.R
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.KnownLabels
import com.example.cashbookbd.core.LocalDigits
import com.example.cashbookbd.core.RelativeTime
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.data.repository.DashboardKpi
import com.example.cashbookbd.data.repository.DashboardSummary
import com.example.cashbookbd.data.repository.DueAging
import com.example.cashbookbd.data.repository.LowStock
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.Sparkline
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.dashboard.model.Dashboard
import com.example.cashbookbd.ui.dashboard.model.ReceivedBranchGroup
import com.example.cashbookbd.ui.dashboard.model.ReceivedFromHo
import com.example.cashbookbd.ui.dashboard.model.TopProduct
import com.example.cashbookbd.ui.dashboard.model.previewDashboard
import com.example.cashbookbd.ui.theme.CashBookbdTheme
import com.example.cashbookbd.ui.theme.accents
import com.example.cashbookbd.ui.theme.brand
import java.text.DecimalFormat

@Composable
fun DashboardScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    onSessionExpired: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DashboardViewModel = viewModel(
        factory = DashboardViewModel.provideFactory(LocalContext.current)
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // v2 hero greets the signed-in user by name.
    val dashContext = LocalContext.current
    val userName = remember { com.example.cashbookbd.di.ServiceLocator.provideSessionManager(dashContext) }
        .state.collectAsStateWithLifecycle().value.settings?.userName

    // Expired/rejected token -> back to login (consume the one-shot flag once).
    LaunchedEffect(uiState.sessionExpired) {
        if (uiState.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onSessionExpired()
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.snackbar) {
        val snackbar = uiState.snackbar
        if (snackbar != null) {
            snackbarHostState.showSnackbar(snackbar.message)
            viewModel.onSnackbarShown()
        }
    }

    // The user's dashboard layout (order/hidden/density), live like the web's.
    val widgetPrefs = viewModel.widgetPrefs?.collectAsStateWithLifecycle()?.value
        ?: com.example.cashbookbd.data.repository.DashboardPrefs()
    var showCustomize by remember { androidx.compose.runtime.mutableStateOf(false) }

    AuthenticatedShell(
        title = stringResource(R.string.dashboard_title),
        currentRoute = Routes.HOME,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
        actions = {
            // The web's Customize panel, as a dialog.
            IconButton(onClick = { showCustomize = true }) {
                Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.dashboard_customize))
            }
            IconButton(
                onClick = viewModel::refresh,
                enabled = !uiState.isLoading && !uiState.isRefreshing,
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.dashboard_refresh))
            }
        },
    ) {
        if (showCustomize) {
            CustomizeDialog(
                widgets = viewModel.declaredWidgets(),
                prefs = widgetPrefs,
                onToggle = viewModel::toggleWidget,
                onMove = viewModel::moveWidget,
                onDensity = viewModel::setDensity,
                onReset = viewModel::resetLayout,
                onDismiss = { showCustomize = false },
            )
        }
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                // First load with nothing to show yet.
                uiState.isLoading && uiState.dashboard == null -> LoadingState()

                // Hard error with no cached content.
                uiState.dashboard == null && uiState.errorMessage != null ->
                    ErrorState(message = uiState.errorMessage!!, onRetry = viewModel::load)

                uiState.dashboard != null ->
                    DashboardContent(
                        dashboard = uiState.dashboard!!,
                        summary = uiState.summary,
                        prefs = widgetPrefs,
                        isRefreshing = uiState.isRefreshing,
                        isConstruction = uiState.isConstruction,
                        rowActions = uiState.rowActions,
                        onReceive = viewModel::onReceive,
                        userName = userName,
                        heading = (
                            if (LocalDigits.isBangla) {
                                uiState.headingLocal?.takeIf { it.isNotBlank() }
                                    ?: uiState.heading?.let { KnownLabels.of(it) }
                                        ?.takeIf { it.isNotBlank() }
                            } else {
                                uiState.heading?.takeIf { it.isNotBlank() }
                            }
                            ) ?: stringResource(R.string.dashboard_title),
                    )
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun LoadingState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
private fun ErrorState(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        PrimaryButton(text = stringResource(R.string.common_retry), onClick = onRetry)
    }
}

@Composable
private fun DashboardContent(
    dashboard: Dashboard,
    summary: DashboardSummary?,
    prefs: com.example.cashbookbd.data.repository.DashboardPrefs,
    isRefreshing: Boolean,
    isConstruction: Boolean,
    rowActions: Map<Int, RowActionState>,
    onReceive: (ReceivedFromHo) -> Unit,
    heading: String? = null,
    userName: String? = null,
) {
    // The user's saved order over the widgets this dashboard has; the web's
    // Compact density tightens the gaps.
    val declared = if (isConstruction) {
        listOf("summary", "top-purchase", "receive-details")
    } else {
        listOf("summary", "due-aging", "low-stock", "top-sales", "top-purchase")
    }
    val ordered = com.example.cashbookbd.data.repository.applyMenuOrder(
        declared, prefs.order.filter { it != "kpi-row" },
    )
    val compact = prefs.density == com.example.cashbookbd.data.repository.DashboardPrefs.DENSITY_COMPACT

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        // No top padding: the v2 hero joins the top bar with no seam.
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 0.dp, bottom = 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 12.dp),
    ) {
        // v2 hero (app-redesign-v2-plan.md): the top bar's gradient carried on
        // down with a greeting, the branch, its business type (the heading the
        // web puts on every dashboard, e49e28c9) and the transaction date; the
        // KPI tiles float up over its lower edge, as the sign-in card does.
        val showKpis = summary != null && "kpi-row" !in prefs.hidden
        item {
            DashboardHero(
                userName = userName,
                branchName = dashboard.branchName,
                businessType = heading,
                transactionDate = dashboard.transactionDate,
                roomForKpis = showKpis,
            ) {
                // The web's KPI row sits above the widget grid — only its hidden
                // flag counts, its saved order position is ignored. A
                // construction site sells nothing and registers no customers of
                // its own, so it gets the two figures it does move rather than
                // a band of zeros (web 863f16b).
                if (showKpis) KpiRow(summary!!, isConstruction = isConstruction)
            }
        }

        if (isRefreshing) {
            item {
                LinearRefreshHint()
            }
        }

        ordered.forEach { id ->
            if (id in prefs.hidden) return@forEach
            when (id) {
                "summary" -> item { SummaryCard(dashboard, summary) }

                "due-aging" -> summary?.dueAging?.let { item { DueAgingCard(it) } }

                "low-stock" -> summary?.lowStock?.let { item { LowStockCard(it) } }

                "top-sales" -> if (dashboard.topSales.isNotEmpty()) {
                    item {
                        TopProductsCard(
                            title = stringResource(R.string.dashboard_top_sales),
                            products = dashboard.topSales,
                            accent = MaterialTheme.appColors.success,
                            showTotal = true,
                            periodLabel = periodLabel(dashboard.topPurchaseDays, lastPrefix = false),
                        )
                    }
                }

                "top-purchase" -> if (dashboard.topPurchases.isNotEmpty()) {
                    item {
                        TopProductsCard(
                            title = stringResource(R.string.dashboard_top_purchase),
                            products = dashboard.topPurchases,
                            accent = MaterialTheme.accents.amber,
                            // Construction shows it without a Total, "Last N days".
                            showTotal = !isConstruction,
                            periodLabel = periodLabel(dashboard.topPurchaseDays, lastPrefix = isConstruction),
                        )
                    }
                }

                "receive-details" -> if (dashboard.receivedGroups.any { it.rows.isNotEmpty() }) {
                    item {
                        ReceivedFromHoPanel(
                            title = dashboard.receiveDetailsTitle,
                            total = dashboard.receivedTotal,
                            groups = dashboard.receivedGroups,
                            rowActions = rowActions,
                            onReceive = onReceive,
                        )
                    }
                }
            }
        }
    }
}

/** The web's widget titles, id for id. */
@Composable
private fun widgetTitle(id: String): String = when (id) {
    "kpi-row" -> stringResource(R.string.dashboard_widget_kpi)
    "summary" -> stringResource(R.string.dashboard_widget_summary)
    "due-aging" -> stringResource(R.string.dashboard_widget_due_aging)
    "low-stock" -> stringResource(R.string.dashboard_widget_low_stock)
    "top-sales" -> stringResource(R.string.dashboard_widget_top_sales)
    "top-purchase" -> stringResource(R.string.dashboard_widget_top_purchase)
    "receive-details" -> stringResource(R.string.dashboard_widget_receive_details)
    else -> id
}

/** The top-product badge: "Today", "7 Days", or "Last 7 Days" on Construction. */
@Composable
private fun periodLabel(days: Int, lastPrefix: Boolean): String = when {
    days <= 1 -> stringResource(R.string.dashboard_today)
    lastPrefix -> stringResource(R.string.dashboard_last_days, days)
    else -> stringResource(R.string.dashboard_days, days)
}

/**
 * The web's Customize panel as a dialog: per widget an eye toggle and
 * up/down movers, the Expanded/Compact density pair, and Reset Layout.
 * Every change saves as it is made — there is nothing else to press.
 */
@Composable
private fun CustomizeDialog(
    widgets: List<String>,
    prefs: com.example.cashbookbd.data.repository.DashboardPrefs,
    onToggle: (String) -> Unit,
    onMove: (String, Boolean) -> Unit,
    onDensity: (Boolean) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ordered = com.example.cashbookbd.data.repository.applyMenuOrder(widgets, prefs.order)
    val compact = prefs.density == com.example.cashbookbd.data.repository.DashboardPrefs.DENSITY_COMPACT
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dashboard_customize_title)) },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.dashboard_density),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    com.example.cashbookbd.ui.components.SecondaryButton(
                        text = stringResource(
                            if (compact) R.string.dashboard_compact_selected else R.string.dashboard_compact,
                        ),
                        onClick = { onDensity(!compact) },
                        compact = true,
                    )
                }
                Spacer(Modifier.height(8.dp))
                ordered.forEachIndexed { index, id ->
                    val hidden = id in prefs.hidden
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = widgetTitle(id),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (hidden) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { onMove(id, true) },
                            enabled = index > 0,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                Icons.Filled.KeyboardArrowUp,
                                contentDescription = stringResource(R.string.dashboard_move_up),
                            )
                        }
                        IconButton(
                            onClick = { onMove(id, false) },
                            enabled = index < ordered.lastIndex,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                Icons.Filled.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.dashboard_move_down),
                            )
                        }
                        com.example.cashbookbd.ui.components.LinkButton(
                            text = stringResource(
                                if (hidden) R.string.dashboard_show else R.string.dashboard_hide,
                            ),
                            onClick = { onToggle(id) },
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                com.example.cashbookbd.ui.components.SecondaryButton(
                    text = stringResource(R.string.dashboard_reset_layout),
                    onClick = onReset,
                    compact = true,
                )
            }
        },
        confirmButton = {
            com.example.cashbookbd.ui.components.LinkButton(
                text = stringResource(R.string.dashboard_done),
                onClick = onDismiss,
            )
        },
    )
}

@Composable
private fun LinearRefreshHint() {
    Text(
        text = stringResource(R.string.dashboard_refreshing),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.appColors.textOnScreenMuted,
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Center,
    )
}

/**
 * Branch summary card: header with the branch name, then a stat row per metric
 * (each with a tinted icon chip), and a "last updated" footer strip.
 */
@Composable
private fun SummaryCard(dashboard: Dashboard, summary: DashboardSummary? = null) {
    val accents = MaterialTheme.accents
    Card(modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // A plain marker, not a boxed chip: the box read as a button
                // that did nothing when tapped.
                Icon(
                    Icons.Filled.Place,
                    contentDescription = null,
                    tint = accents.blue,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = dashboard.branchName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = AppFontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
            }
            HorizontalDivider(color = MaterialTheme.appColors.divider)

            SummaryStatRow(
                iconRes = R.drawable.ic_stat_trx_date,
                tint = accents.blue,
                label = stringResource(R.string.dashboard_trx_date),
                value = LocalDigits.of(dashboard.transactionDate),
                valueColor = MaterialTheme.colorScheme.onSurface,
            )
            HorizontalDivider(color = MaterialTheme.appColors.divider)
            SummaryStatRow(
                iconRes = R.drawable.ic_stat_received,
                tint = MaterialTheme.appColors.success,
                label = stringResource(R.string.dashboard_today_received),
                value = formatMoney(dashboard.todayReceived),
                valueColor = MaterialTheme.colorScheme.onSurface,
                spark = summary?.kpis?.get("received")?.spark,
            )
            HorizontalDivider(color = MaterialTheme.appColors.divider)
            SummaryStatRow(
                iconRes = R.drawable.ic_stat_payment,
                tint = accents.red,
                label = stringResource(R.string.dashboard_today_payment),
                value = formatMoney(dashboard.todayPayment),
                valueColor = accents.red,
                spark = summary?.kpis?.get("payment")?.spark,
            )
            HorizontalDivider(color = MaterialTheme.appColors.divider)
            SummaryStatRow(
                iconRes = R.drawable.ic_stat_balance,
                tint = accents.purple,
                label = stringResource(R.string.dashboard_balance),
                value = formatMoney(dashboard.balance),
                valueColor = accents.blue,
                spark = summary?.kpis?.get("balance")?.spark,
            )
            HorizontalDivider(color = MaterialTheme.appColors.divider)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(
                        R.string.dashboard_last_updated,
                        RelativeTime.localize(dashboard.lastUpdate),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * The web's Today band: four KPI tiles in a 2×2 grid (the web's
 * responsive grid collapses to one column on phones; two-by-two keeps the
 * glance on one screen). Deltas compare with the previous day in muted ink —
 * deliberately no green/red. Tile hues are the web's own chart colours.
 */
@Composable
private fun KpiRow(summary: DashboardSummary, isConstruction: Boolean = false) {
    val hues = MaterialTheme.brand.glance
    // A construction site buys and pays; it does not sell, and it registers no
    // customers of its own — those two tiles would print a permanent zero.
    val tiles = if (isConstruction) {
        listOf(
            KpiTileSpec(
                stringResource(R.string.dashboard_today_purchase),
                "purchase", hues.purchase, money = true,
            ),
            KpiTileSpec(
                stringResource(R.string.dashboard_today_vouchers),
                "vouchers", hues.vouchers, money = false,
            ),
        )
    } else {
        listOf(
            KpiTileSpec(
                stringResource(R.string.dashboard_today_sales),
                "sales", hues.sales, money = true,
            ),
            KpiTileSpec(
                stringResource(R.string.dashboard_today_purchase),
                "purchase", hues.purchase, money = true,
            ),
            KpiTileSpec(
                stringResource(R.string.dashboard_new_customers),
                "newCustomers", hues.customers, money = false,
            ),
            KpiTileSpec(
                stringResource(R.string.dashboard_today_vouchers),
                "vouchers", hues.vouchers, money = false,
            ),
        )
    }
    // No heading row over the tiles: the web took the whole "Today at a
    // glance · Trx Date" line off every dashboard (ee529513), legend and all.
    Column {
        tiles.chunked(2).forEachIndexed { rowIndex, pair ->
            if (rowIndex > 0) Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { spec ->
                    Box(modifier = Modifier.weight(1f)) {
                        KpiTile(spec = spec, kpi = summary.kpis[spec.key])
                    }
                }
            }
        }
    }
}

private data class KpiTileSpec(
    val label: String,
    val key: String,
    val hue: Color,
    val money: Boolean,
)

@Composable
private fun KpiTile(spec: KpiTileSpec, kpi: DashboardKpi?) {
    kpi ?: return
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            // v2: each figure carries its glyph on an IconBadge in its own hue.
            com.example.cashbookbd.ui.components.IconBadge(
                icon = kpiIcon(spec.key),
                color = spec.hue,
                size = 32.dp,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = spec.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = kpiValue(kpi.value, spec.money),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = AppFontWeight.Bold,
            )
            // The web's delta: previous == 0 answers "—", never ∞; the glyph
            // says the direction. ⚠️ Still no green/red: a purchase going up is
            // not "good" or "bad" -- the pill wears the tile's own hue instead.
            val delta = if (kpi.previous == 0.0) null
            else (kpi.value - kpi.previous) / kotlin.math.abs(kpi.previous) * 100
            Spacer(Modifier.height(4.dp))
            Text(
                text = LocalDigits.of(
                    when {
                        delta == null -> "—"
                        delta > 0 -> "▲ ${kotlin.math.abs(delta).toInt()}%"
                        delta < 0 -> "▼ ${kotlin.math.abs(delta).toInt()}%"
                        else -> "— 0%"
                    },
                ),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = AppFontWeight.SemiBold,
                color = spec.hue,
                modifier = Modifier
                    .clip(com.example.cashbookbd.ui.theme.PillShape)
                    .background(spec.hue.asTint())
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
            if (kpi.spark.size > 1) {
                Spacer(Modifier.height(6.dp))
                Sparkline(
                    values = kpi.spark,
                    color = spec.hue,
                    modifier = Modifier.fillMaxWidth().height(24.dp),
                )
            }
        }
    }
}

/** The glyph on each KPI tile's badge. */
private fun kpiIcon(key: String): androidx.compose.ui.graphics.vector.ImageVector = when (key) {
    "sales" -> Icons.Filled.PointOfSale
    "purchase" -> Icons.Filled.ShoppingCart
    "newCustomers" -> Icons.Filled.PersonAdd
    else -> Icons.Filled.Receipt
}

/**
 * The v2 dashboard hero: a full-bleed band of the top bar's gradient, rounded
 * at the bottom, with the greeting, branch, business type and transaction
 * date; [kpis] are drawn below and pulled up so they float over its edge.
 */
@Composable
private fun DashboardHero(
    userName: String?,
    branchName: String,
    businessType: String?,
    transactionDate: String,
    roomForKpis: Boolean,
    kpis: @Composable () -> Unit,
) {
    val ink = MaterialTheme.brand.onGradient
    val brush = androidx.compose.ui.graphics.Brush.horizontalGradient(MaterialTheme.brand.headerGradient)
    val overlap = if (roomForKpis) HeroKpiOverlap else 0.dp
    Column(modifier = Modifier.fullBleed(16.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp))
                .background(brush)
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp + overlap),
        ) {
            val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
            val greeting = when (hour) {
                in 5..11 -> R.string.dashboard_greeting_morning
                in 12..16 -> R.string.dashboard_greeting_afternoon
                else -> R.string.dashboard_greeting_evening
            }
            userName?.takeIf { it.isNotBlank() }?.let { name ->
                Text(
                    text = stringResource(greeting, name),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ink.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
            Text(
                text = branchName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = AppFontWeight.Bold,
                color = ink,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            businessType?.takeIf { it.isNotBlank() && it != branchName }?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = ink.copy(alpha = 0.85f),
                )
            }
            if (transactionDate.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .clip(com.example.cashbookbd.ui.theme.PillShape)
                        .background(ink.copy(alpha = 0.18f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.DateRange,
                        contentDescription = null,
                        tint = ink,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.account_trx_date, LocalDigits.of(transactionDate)),
                        style = MaterialTheme.typography.labelMedium,
                        color = ink,
                    )
                }
            }
        }
        if (roomForKpis) {
            Box(modifier = Modifier.padding(horizontal = 16.dp).pullUp(overlap)) { kpis() }
        }
    }
}

/** How far the KPI tiles reach up into the hero band. */
private val HeroKpiOverlap = 44.dp

/** Draws past the LazyColumn's side padding, so the hero spans the screen. */
private fun Modifier.fullBleed(gutter: androidx.compose.ui.unit.Dp) = layout { measurable, constraints ->
    val extra = gutter.roundToPx() * 2
    val placeable = measurable.measure(
        constraints.copy(minWidth = constraints.minWidth + extra, maxWidth = constraints.maxWidth + extra),
    )
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}

/** Draws [by] higher than laid out, and gives that height back to what follows. */
private fun Modifier.pullUp(by: androidx.compose.ui.unit.Dp) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val shift = by.roundToPx()
    layout(placeable.width, (placeable.height - shift).coerceAtLeast(0)) { placeable.place(0, -shift) }
}

/** KPI figures round first; a rounded zero prints "0" (not the dash). */
private fun kpiValue(value: Double, money: Boolean): String {
    val rounded = Math.round(value)
    return LocalDigits.of(
        when {
            rounded == 0L -> "0"
            money -> formatMoney(rounded.toDouble())
            else -> rounded.toString()
        },
    )
}

/** Ageing/stock money: rounded, lakh-grouped, zero as "-" (the web's rule). */
private fun dashMoney(value: Double): String {
    val rounded = Math.round(value)
    return if (rounded == 0L) "-" else formatMoney(rounded.toDouble())
}

/** The web's Receivable Ageing card: outstanding, four buckets, advance strip. */
@Composable
private fun DueAgingCard(aging: DueAging) {
    // The web's ageing ramp: three muted steps and one real colour on
    // "overdue" — the only bucket worth interrupting somebody for.
    val ramp = MaterialTheme.brand.ageing
    val maxBucket = aging.buckets.maxOfOrNull { it.amount } ?: 0.0
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.dashboard_receivable_ageing),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = AppFontWeight.Bold,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.dashboard_outstanding),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = dashMoney(aging.total),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = AppFontWeight.Bold,
            )
            Text(
                text = pluralStringResource(
                    R.plurals.dashboard_across_parties,
                    aging.parties,
                    aging.parties,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            aging.buckets.forEachIndexed { index, bucket ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.dashboard_days_label, bucket.label),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.width(72.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = dashMoney(bucket.amount),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = AppFontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(3.dp))
                        // Scaled to the largest bucket; a non-zero bucket keeps
                        // a 2% floor so it never disappears.
                        val fraction = when {
                            maxBucket <= 0.0 || bucket.amount <= 0.0 -> 0f
                            else -> (bucket.amount / maxBucket).toFloat().coerceAtLeast(0.02f)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh, AppShape),
                        ) {
                            if (fraction > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fraction)
                                        .height(6.dp)
                                        .background(ramp[index % ramp.size], AppShape),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = pluralStringResource(
                            R.plurals.dashboard_party_count,
                            bucket.parties,
                            bucket.parties,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(64.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    )
                }
            }
            if (aging.advance > 0) {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.appColors.divider)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.dashboard_advance_received),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = dashMoney(aging.advance),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = AppFontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

/** The web's low-stock card: reorder candidates, or the lowest stock instead. */
@Composable
private fun LowStockCard(lowStock: LowStock) {
    val orderLevelMode = lowStock.mode == "order_level"
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(
                    if (orderLevelMode) R.string.dashboard_reorder_now else R.string.dashboard_lowest_stock,
                ),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = AppFontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            if (lowStock.items.isEmpty()) {
                Text(
                    text = stringResource(R.string.dashboard_nothing_below_reorder),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            } else {
                lowStock.items.forEachIndexed { index, item ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.appColors.divider)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (item.stock < 0) {
                            // Issued more than received — check entries.
                            Text(
                                text = "⚠",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.accents.red,
                                modifier = Modifier.padding(end = 4.dp),
                            )
                        }
                        Text(
                            text = dashMoney(item.stock),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = AppFontWeight.SemiBold,
                            color = if (item.stock < 0) MaterialTheme.accents.red else Color.Unspecified,
                        )
                        if (orderLevelMode) {
                            Text(
                                text = " / ${formatAmount(item.orderLevel)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (!orderLevelMode) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.dashboard_no_reorder_levels),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * One metric row: a tinted icon chip, an uppercase label and its value.
 *
 * The icon is a drawable rather than a Material [ImageVector] because these
 * four are a drawn set (`res/drawable/ic_stat_*`) — Material's stock arrows and
 * a text glyph never matched each other's weight.
 */
@Composable
private fun SummaryStatRow(
    @DrawableRes iconRes: Int,
    tint: Color,
    label: String,
    value: String,
    valueColor: Color,
    /** The row's last-14-days series; drawn beside the figure when present. */
    spark: List<Double>? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                // A neutral chip with the accent kept on the glyph: a translucent
                // wash of [tint] only works over a light card, and goes muddy on
                // the dark one.
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, AppShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = if (spark != null && spark.size > 1) Modifier else Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = AppFontWeight.Bold,
                color = valueColor,
            )
        }
        if (spark != null && spark.size > 1) {
            Spacer(Modifier.width(12.dp))
            // The web gives the curve the leftover width at 64px tall, in the
            // row's own colour.
            Sparkline(
                values = spark,
                color = tint,
                modifier = Modifier.weight(1f).height(64.dp),
            )
        }
    }
}

/**
 * Top Purchase card: header with a period badge, then a numbered row per product
 * (blue serial, name, amber quantity).
 *
 * Callers only render this when [products] has something in it — an empty card
 * is just a heading over a blank space — so there is no empty state here.
 */
@Composable
private fun TopProductsCard(
    title: String,
    products: List<TopProduct>,
    accent: Color,
    /** Web's ComputerAccessories lists end with a Total row; Construction's doesn't. */
    showTotal: Boolean,
    /** "Today", "7 Days", or "Last 7 Days" on Construction. */
    periodLabel: String,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = AppFontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .background(accent.asTint(), PillShape)
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = periodLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = AppFontWeight.SemiBold,
                        color = accent,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.appColors.divider)

            products.forEachIndexed { index, product ->
                TopProductRow(serial = index + 1, product = product, accent = accent)
                if (index != products.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.appColors.divider)
                }
            }
            if (showTotal) {
                HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.outline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        stringResource(R.string.dashboard_total),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = AppFontWeight.Bold,
                    )
                    Text(
                        text = formatBdAmount(products.sumOf { it.quantity }),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = AppFontWeight.Bold,
                        color = accent,
                    )
                }
            }
        }
    }
}

@Composable
private fun TopProductRow(serial: Int, product: TopProduct, accent: Color) {
    val accents = MaterialTheme.accents
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = serial.toString().padStart(2, '0'),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = AppFontWeight.Bold,
            color = accents.blue,
            modifier = Modifier.width(32.dp),
        )
        Text(
            text = product.name,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = formatAmount(product.quantity),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = AppFontWeight.Bold,
            color = accent,
        )
    }
}

/**
 * The "Received Details from H/O" panel: a single card with a total badge in the
 * header, then every branch's rows listed under it, with a confirmation check
 * per row. Mirrors the web `card-received-ho` panel.
 */
@Composable
private fun ReceivedFromHoPanel(
    title: String,
    total: Double,
    groups: List<ReceivedBranchGroup>,
    rowActions: Map<Int, RowActionState>,
    onReceive: (ReceivedFromHo) -> Unit,
) {
    val accents = MaterialTheme.accents
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = AppFontWeight.Bold,
                    color = accents.rose,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .background(
                            color = accents.blue.asTint(),
                            shape = PillShape,
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.dashboard_tk_amount, formatMoney(total)),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = AppFontWeight.Bold,
                        color = accents.blue,
                    )
                }
            }

            // The panel is only rendered when it has rows (see DashboardContent).
            groups.forEach { group ->
                // No per-branch subtotal strip — the panel header already carries the total.
                group.rows.forEachIndexed { index, row ->
                    val action = rowActions[row.mtmId] ?: RowActionState()
                    ReceivedRow(
                        serial = index + 1,
                        row = row,
                        // Effective status = server's initial flag OR confirmed this session.
                        processed = row.confirmed || action.processedLocally,
                        inFlight = action.inFlight,
                        onReceive = { onReceive(row) },
                    )
                    HorizontalDivider(color = MaterialTheme.appColors.divider)
                }
            }
        }
    }
}

@Composable
private fun ReceivedRow(
    serial: Int,
    row: ReceivedFromHo,
    processed: Boolean,
    inFlight: Boolean,
    onReceive: () -> Unit,
) {
    val accents = MaterialTheme.accents
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = serial.toString(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(24.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = row.voucherNo.ifBlank { "—" },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = AppFontWeight.SemiBold,
            )
            if (row.date.isNotBlank()) {
                Text(
                    text = row.date,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            text = formatMoney(row.amount),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = AppFontWeight.Bold,
            modifier = Modifier.padding(end = 12.dp),
        )
        // Trailing action slot: processed = check, in-flight = spinner, else = receive button.
        Box(
            modifier = Modifier.size(34.dp),
            contentAlignment = Alignment.Center,
        ) {
            when {
                processed -> Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = stringResource(R.string.dashboard_received),
                    tint = MaterialTheme.appColors.success,
                    modifier = Modifier.size(22.dp),
                )

                inFlight -> CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = accents.red,
                )

                // Red framed arrow — the whole box is the tap target (mirrors the
                // web's "receive remittance" submit action).
                else -> Box(
                    modifier = Modifier
                        .clip(AppShape)
                        .border(1.dp, accents.red, AppShape)
                        .clickable(onClick = onReceive)
                        .padding(horizontal = 7.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = stringResource(R.string.dashboard_receive_remittance),
                        tint = accents.red,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

// Quantity, not money — a product count keeps up to two decimals if present and
// never picks up the branch's money decimal places (a count of "3" must not read
// as "3.00").

private fun formatAmount(value: Double): String = com.example.cashbookbd.core.AmountFormat.format(value)

/**
 * A money figure in the dashboard's lakh style. Keeps the Bangladeshi grouping
 * the panel is designed around, but takes the fraction from the branch's
 * decimal_places via [AmountFormat] — so it agrees with every other transaction
 * amount in the app. e.g. decimal_places=2 -> "2,38,807.00", =0 -> "2,38,807".
 */
private fun formatMoney(value: Double): String {
    val western = AmountFormat.format(value)          // truncated + grouped, western
    val negative = western.startsWith("-")
    val body = western.removePrefix("-")
    val dot = body.indexOf('.')
    val intPart = (if (dot >= 0) body.substring(0, dot) else body).replace(",", "")
    val fraction = if (dot >= 0) body.substring(dot) else ""   // keeps the "."
    val grouped = groupLakh(intPart) + fraction
    return if (negative) "-$grouped" else grouped
}

/**
 * Bangladeshi/Indian lakh grouping (e.g. 1540400 -> "15,40,400"): the rightmost
 * three digits, then groups of two. Whole numbers, for the top-products count.
 */
private fun formatBdAmount(value: Double): String {
    val whole = Math.round(Math.abs(value)).toString()
    val grouped = groupLakh(whole)
    return if (value < 0) "-$grouped" else grouped
}

private fun groupLakh(digits: String): String {
    if (digits.length <= 3) return digits
    val last3 = digits.substring(digits.length - 3)
    var rest = digits.substring(0, digits.length - 3)
    val sb = StringBuilder()
    while (rest.length > 2) {
        sb.insert(0, "," + rest.substring(rest.length - 2))
        rest = rest.substring(0, rest.length - 2)
    }
    if (rest.isNotEmpty()) sb.insert(0, rest)
    return "$sb,$last3"
}

@Preview(showBackground = true, name = "Dashboard · Light")
@Composable
private fun DashboardContentPreview() {
    CashBookbdTheme(darkTheme = false) {
        DashboardContent(
            dashboard = previewDashboard,
            summary = null,
            prefs = com.example.cashbookbd.data.repository.DashboardPrefs(),
            isRefreshing = false,
            isConstruction = false,
            rowActions = emptyMap(),
            onReceive = {},
        )
    }
}

@Preview(
    showBackground = true,
    name = "Dashboard · Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun DashboardContentDarkPreview() {
    CashBookbdTheme(darkTheme = true) {
        DashboardContent(
            dashboard = previewDashboard,
            summary = null,
            prefs = com.example.cashbookbd.data.repository.DashboardPrefs(),
            isRefreshing = false,
            isConstruction = false,
            rowActions = emptyMap(),
            onReceive = {},
        )
    }
}