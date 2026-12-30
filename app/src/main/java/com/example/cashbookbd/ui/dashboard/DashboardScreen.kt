package com.example.cashbookbd.ui.dashboard

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import com.example.cashbookbd.ui.components.AppLoader
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.example.cashbookbd.R
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.KnownLabels
import com.example.cashbookbd.core.LocalDigits
import com.example.cashbookbd.core.RelativeTime
import com.example.cashbookbd.data.repository.DashboardSummary
import com.example.cashbookbd.data.repository.DueAging
import com.example.cashbookbd.data.repository.LowStock
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.session.allowsCard
import com.example.cashbookbd.ui.components.HeroSheet
import com.example.cashbookbd.ui.components.KpiTile
import com.example.cashbookbd.ui.components.LoadingOverlay
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.Sparkline
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.dashboard.model.Dashboard
import com.example.cashbookbd.ui.dashboard.model.ReceivedBranchGroup
import com.example.cashbookbd.ui.dashboard.model.ReceivedFromHo
import com.example.cashbookbd.ui.dashboard.model.TopProduct
import com.example.cashbookbd.ui.dashboard.model.previewDashboard
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.CashBookbdTheme
import com.example.cashbookbd.ui.theme.PillShape
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.accents
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.brand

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
    // The web's DashboardIndex: a lodging branch's Dashboard is the hotel's own
    // (Hotel has no Dashboard row on the web, so this is how it is reached).
    if (uiState.isLodging) {
        com.example.cashbookbd.ui.hotel.HotelDashboardScreen(navController = navController, onLogout = onLogout)
        return
    }
    // The hero greets the signed-in user by name.
    val dashContext = LocalContext.current
    val sessionSettings = remember { com.example.cashbookbd.di.ServiceLocator.provideSessionManager(dashContext) }
        .state.collectAsStateWithLifecycle().value.settings
    val userName = sessionSettings?.userName
    // Roles → Dashboard Cards: a card the role may not see is not drawn, nor offered in Customize.
    val allows: (String) -> Boolean = { DashboardCardIds.allows(sessionSettings, uiState.cardsKey, it) }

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
                // The KPI band is a group; its tiles are filtered one by one.
                widgets = viewModel.declaredWidgets().filter { it == "kpi-row" || allows(it) },
                prefs = widgetPrefs,
                onToggle = viewModel::toggleWidget,
                onMove = viewModel::moveWidget,
                onDensity = viewModel::setDensity,
                onReset = viewModel::resetLayout,
                onDismiss = { showCustomize = false },
            )
        }
        Box(modifier = Modifier.fillMaxSize()) {
            // Design C: the blue zone carries the branch and its one figure, the
            // Balance; everything else sits on the white sheet below it.
            val dashboard = uiState.dashboard
            val heading = (
                if (LocalDigits.isBangla) {
                    uiState.headingLocal?.takeIf { it.isNotBlank() }
                        ?: uiState.heading?.let { KnownLabels.of(it) }
                            ?.takeIf { it.isNotBlank() }
                } else {
                    uiState.heading?.takeIf { it.isNotBlank() }
                }
                ) ?: stringResource(R.string.dashboard_title)
            HeroSheet(
                hero = {
                    if (dashboard != null) {
                        DashboardHero(
                            userName = userName,
                            branchName = dashboard.branchName,
                            businessType = heading,
                            transactionDate = dashboard.transactionDate,
                            balance = dashboard.balance,
                            balanceSpark = uiState.summary?.kpis?.get("balance")?.spark,
                            // The Balance belongs to the web's Balance Summary card.
                            showBalance = allows("summary"),
                        )
                    }
                },
                content = {
                    when {
                        // First load with nothing to show yet.
                        uiState.isLoading && dashboard == null -> LoadingState()

                        // Hard error with no cached content.
                        dashboard == null && uiState.errorMessage != null ->
                            ErrorState(message = uiState.errorMessage!!, onRetry = viewModel::load)

                        dashboard != null ->
                            DashboardContent(
                                dashboard = dashboard,
                                summary = uiState.summary,
                                prefs = widgetPrefs,
                                isConstruction = uiState.isConstruction,
                                rowActions = uiState.rowActions,
                                onReceive = viewModel::onReceive,
                                allows = allows,
                                navController = navController,
                                cardsKey = uiState.cardsKey,
                                extras = uiState.extras,
                                declared = viewModel.declaredFor(uiState).filter { it != "kpi-row" },
                                onRange = viewModel::setRange,
                                allowsWeb = { id -> sessionSettings.allowsCard(uiState.cardsKey, id) },
                            )
                    }
                },
            )

            // Over the dashboard, not in it: the figures stay put while it refreshes.
            LoadingOverlay(uiState.isRefreshing && dashboard != null)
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
        com.example.cashbookbd.ui.components.LoadingState()
    }
}

@Composable
private fun ErrorState(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        PrimaryButton(text = stringResource(R.string.common_retry), onClick = onRetry)
    }
}

/**
 * The blue zone: greeting, branch, its business type (the heading the web puts
 * on every dashboard, e49e28c9), then the one hero figure — the Balance — with
 * the transaction date beside its label and its 14-day curve beneath.
 */
@Composable
private fun DashboardHero(
    userName: String?,
    branchName: String,
    businessType: String?,
    transactionDate: String,
    balance: Double,
    balanceSpark: List<Double>?,
    showBalance: Boolean = true,
) {
    val ink = MaterialTheme.appColors.onHeroZone
    val muted = MaterialTheme.appColors.onHeroZoneMuted
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = ScreenGutter, end = ScreenGutter, bottom = Spacing.lg),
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
                style = MaterialTheme.typography.bodySmall,
                color = muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = branchName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = AppFontWeight.SemiBold,
            color = ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        businessType?.takeIf { it.isNotBlank() && it != branchName }?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = muted,
            )
        }
        Spacer(Modifier.height(Spacing.md))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (showBalance) stringResource(R.string.dashboard_balance) else "",
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
                modifier = Modifier.weight(1f),
            )
            if (transactionDate.isNotBlank()) {
                Icon(
                    Icons.Filled.DateRange,
                    contentDescription = null,
                    tint = ink,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                // In the card's full ink and bold: the open date is read at a glance (owner, 2026-12-04).
                Text(
                    text = stringResource(R.string.account_trx_date, LocalDigits.of(transactionDate)),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = AppFontWeight.ExtraBold,
                    color = ink,
                )
            }
        }
        if (showBalance) Text(
            text = formatMoney(balance),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = AppFontWeight.Bold,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (showBalance && balanceSpark != null && balanceSpark.size > 1) {
            Spacer(Modifier.height(Spacing.sm))
            Sparkline(
                values = balanceSpark,
                color = muted,
                modifier = Modifier.fillMaxWidth().height(32.dp),
            )
        }
    }
}

@Composable
private fun DashboardContent(
    dashboard: Dashboard,
    summary: DashboardSummary?,
    prefs: com.example.cashbookbd.data.repository.DashboardPrefs,
    isConstruction: Boolean,
    rowActions: Map<Int, RowActionState>,
    onReceive: (ReceivedFromHo) -> Unit,
    /** Roles → Dashboard Cards, by the app's card id (see [DashboardCardIds]). */
    allows: (String) -> Boolean = { true },
    navController: NavHostController? = null,
    /** "normal", "construction", "trading" or "real-estate" (the web's DashboardIndex choice). */
    cardsKey: String = if (isConstruction) "construction" else "normal",
    extras: DashboardExtras = DashboardExtras(),
    /** The widget ids in the web's order (DashboardViewModel.declaredFor), the KPI band aside. */
    declared: List<String> = if (isConstruction) {
        listOf("summary", "top-purchase", "receive-details")
    } else {
        listOf("summary", "due-aging", "low-stock", "top-sales", "top-purchase")
    },
    onRange: (DashboardRange) -> Unit = {},
    /** Roles -> Dashboard Cards by the web's own id, for the cards the app names as the web does. */
    allowsWeb: (String) -> Boolean = { true },
) {
    // The user's saved order over the widgets this dashboard has; the web's
    // Compact density tightens the gaps.
    val ordered = com.example.cashbookbd.data.repository.applyMenuOrder(
        declared, prefs.order.filter { it != "kpi-row" },
    )
    val compact = prefs.density == com.example.cashbookbd.data.repository.DashboardPrefs.DENSITY_COMPACT

    // One flat column on the sheet: sections are a title over hairline-divided
    // rows, set apart by space alone — no cards, no shadows.
    LazyColumn(
        // A faint wash of the brand colour behind the cards, so each white card
        // stands off the page (owner, 30 Dec 2026: the dashboard eye-catching).
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)),
        contentPadding = PaddingValues(
            start = ScreenGutter, end = ScreenGutter, top = Spacing.lg, bottom = Spacing.xl,
        ),
        verticalArrangement = Arrangement.spacedBy(if (compact) Spacing.md else Spacing.xl),
    ) {
        // The web's QuickActions strip, above everything else.
        if (navController != null) item { QuickActions(navController) }

        // Who to collect from today, one tap from opening the app.
        if (navController != null && allows("installments") && "installments" !in prefs.hidden) {
            summary?.installments?.takeIf { hasCollection(it) }?.let {
                item { TodayCollectionCard(it) { navController.navigate(Routes.TODAY_COLLECTION) } }
            }
        }

        // The page's date range: what the Cash Book (Range) card and the
        // Trading / Real Estate bands read over (web DashboardRangeBar).
        item { DashboardRangeBar(extras.range, onRange) }

        // The web's KPI row sits above the widget grid — only its hidden flag
        // counts, its saved order position is ignored. Real Estate has none;
        // Trading shows today's sales, purchase, received and payment.
        if (summary != null && "kpi-row" !in prefs.hidden && cardsKey != "real-estate") {
            item { KpiStrip(summary, isConstruction = isConstruction, allows = allows, trading = cardsKey == "trading") }
        }

        val isTrading = cardsKey == "trading"
        val isRealEstate = cardsKey == "real-estate"
        ordered.forEach { id ->
            if (id in prefs.hidden) return@forEach
            // The cards every dashboard shares, fed by their own endpoints.
            when (id) {
                "all-branches" -> {
                    extras.branches?.takeIf { allowsWeb(id) }?.let { item { DashCard { BranchRollCallSection(it) }} }
                    return@forEach
                }
                "summary-range", "dues-balance-range", "balance-range" -> {
                    extras.cash?.takeIf { allowsWeb(id) }?.let { item { DashCard { RangeCashSection(it) }} }
                    return@forEach
                }
                "inter-branch-transfers" -> {
                    extras.interBranch?.takeIf { allowsWeb(id) && hasInterBranchActivity(it) }?.let {
                        val now = java.util.Calendar.getInstance()
                        val label = monthLabel(now.get(java.util.Calendar.MONTH) + 1, now.get(java.util.Calendar.YEAR))
                        item { DashCard { InterBranchSection(it, label) }}
                    }
                    return@forEach
                }
                // The chart cards, on the shop, Trading and construction dashboards.
                in DashboardChartWidgets.all -> {
                    if (allowsWeb(id)) {
                        chartWidget(id, extras.charts, dashboard.branchName)?.let { item(key = id) { DashCard { it() }} }
                    }
                    return@forEach
                }
                // The Balance Summary card under its Trading and Real Estate ids.
                "dues-balance", "balance" -> {
                    if (allowsWeb(id)) item { DashCard { SummarySection(dashboard, summary) }}
                    return@forEach
                }
            }
            if (isTrading || isRealEstate) {
                if (!allowsWeb(id)) return@forEach
                val content = if (isTrading) {
                    tradingWidget(id, extras.trading)
                } else {
                    realEstateWidget(
                        id, extras.realEstate,
                        onSalesSummary = navController?.let { nav -> { nav.navigate(Routes.SALES_SUMMARY) } },
                        onDueList = navController?.let { nav -> { nav.navigate(Routes.DUE_INSTALLMENTS) } },
                    )
                }
                content?.let { item(key = id) { DashCard { it() }} }
                return@forEach
            }
            if (!allows(id)) return@forEach
            when (id) {
                "payable-aging" -> summary?.payableAging?.let {
                    item { DashCard { DueAgingSection(it, title = "Payable Ageing", advanceLabel = "Advance paid") }}
                }

                "stock-value" -> summary?.stock?.let { item { DashCard { StockValueSection(it) }} }

                "installments" -> summary?.installments?.takeIf { hasInstallmentsDue(it) }?.let {
                    item { DashCard {
                        InstallmentsDueSection(
                            it,
                            onDueList = navController?.let { nav -> { nav.navigate(Routes.DUE_INSTALLMENTS) } },
                        )
                    }}
                }

                "summary" -> item { DashCard { SummarySection(dashboard, summary) }}

                "due-aging" -> summary?.dueAging?.let { item { DashCard { DueAgingSection(it) }} }

                "low-stock" -> summary?.lowStock?.let { item { DashCard { LowStockSection(it) }} }

                "top-sales" -> if (dashboard.topSales.isNotEmpty()) {
                    item { DashCard {
                        TopProductsSection(
                            title = stringResource(R.string.dashboard_top_sales),
                            products = dashboard.topSales,
                            showTotal = true,
                            tone = MaterialTheme.appColors.success,
                            periodLabel = periodLabel(dashboard.topPurchaseDays, lastPrefix = false),
                        )
                    }}
                }

                "top-purchase" -> if (dashboard.topPurchases.isNotEmpty()) {
                    item { DashCard {
                        TopProductsSection(
                            title = stringResource(R.string.dashboard_top_purchase),
                            products = dashboard.topPurchases,
                            // Construction shows it without a Total, "Last N days".
                            showTotal = !isConstruction,
                            periodLabel = periodLabel(dashboard.topPurchaseDays, lastPrefix = isConstruction),
                        )
                    }}
                }

                "receive-details" -> if (dashboard.receivedGroups.any { it.rows.isNotEmpty() }) {
                    item { DashCard {
                        ReceivedFromHoSection(
                            title = dashboard.receiveDetailsTitle,
                            total = dashboard.receivedTotal,
                            groups = dashboard.receivedGroups,
                            rowActions = rowActions,
                            onReceive = onReceive,
                        )
                    }}
                }
            }
        }

        // Said once at the foot rather than as an error on every band (web).
        if (isTrading && extras.settled) {
            if (extras.trading == null) {
                item { Text(TRADING_NOTHING_READ, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted) }
            } else if (extras.trading.has("profit")) {
                item { Text(TRADING_PROFIT_NOTE, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted) }
            }
        }
        if (isRealEstate && extras.settled && extras.realEstate == null) {
            item { Text(REAL_ESTATE_NOTHING_READ, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted) }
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
    else -> DashboardExtraWidgets.title(id) ?: id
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
    com.example.cashbookbd.ui.components.AppDialog(
        title = stringResource(R.string.dashboard_customize_title),
        confirmText = stringResource(R.string.dashboard_done),
        onConfirm = onDismiss,
        onDismiss = onDismiss,
        showDismiss = false,
    ) {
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
    }
}

/** A section's heading on the sheet, with an optional muted note at the end. */
@Composable
internal fun SectionTitle(title: String, trailing: String? = null) {
    // The section's own colour (sales green, payments red, dues amber, the rest
    // the brand blue) on a short bar and on the words beside it.
    val tone = dashTone(title)
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 4.dp, height = 18.dp)
                .background(tone, RoundedCornerShape(2.dp)),
        )
        Spacer(Modifier.width(Spacing.sm))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = AppFontWeight.Bold,
            color = tone,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun Hairline() = HorizontalDivider(color = MaterialTheme.appColors.divider)

/** A dashboard section on its own white card: square corners (owner, 30 Dec 2026), a soft shadow, room inside. */
@Composable
internal fun DashCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RectangleShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        tonalElevation = 0.dp,
    ) {
        Box(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) { content() }
    }
}

/**
 * Today's received and payment, each with its 14-day curve, and the "last
 * updated" note. The branch, transaction date and balance moved up into the
 * hero.
 */
@Composable
private fun SummarySection(dashboard: Dashboard, summary: DashboardSummary? = null) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(stringResource(R.string.dashboard_widget_summary))
        SummaryStatRow(
            iconRes = R.drawable.ic_stat_received,
            tint = MaterialTheme.appColors.success,
            label = stringResource(R.string.dashboard_today_received),
            value = formatMoney(dashboard.todayReceived),
            spark = summary?.kpis?.get("received")?.spark,
        )
        Hairline()
        SummaryStatRow(
            iconRes = R.drawable.ic_stat_payment,
            tint = MaterialTheme.accents.red,
            label = stringResource(R.string.dashboard_today_payment),
            value = formatMoney(dashboard.todayPayment),
            spark = summary?.kpis?.get("payment")?.spark,
        )
        Hairline()
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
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
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * The web's Today band as one divided number strip: the figures side by side
 * with hairlines between, no boxes. Deltas compare with the previous day as
 * ▲/▼ in muted ink — deliberately no green/red: a purchase going up is not
 * "good" or "bad".
 */
@Composable
private fun KpiStrip(
    summary: DashboardSummary,
    isConstruction: Boolean = false,
    allows: (String) -> Boolean = { true },
    /** Web TRADING_TILES: today's sales, purchase, received and payment. */
    trading: Boolean = false,
) {
    // A construction site buys and pays; it does not sell, and it registers no
    // customers of its own — those two figures would print a permanent zero
    // (web 863f16b).
    val specs = if (trading) {
        listOf(
            KpiSpec(stringResource(R.string.dashboard_today_sales), "sales", money = true),
            KpiSpec(stringResource(R.string.dashboard_today_purchase), "purchase", money = true),
            KpiSpec(stringResource(R.string.dashboard_today_received), "received", money = true),
            KpiSpec(stringResource(R.string.dashboard_today_payment), "payment", money = true),
        )
    } else if (isConstruction) {
        listOf(
            KpiSpec(stringResource(R.string.dashboard_today_purchase), "purchase", money = true),
            KpiSpec(stringResource(R.string.dashboard_today_vouchers), "vouchers", money = false),
            KpiSpec(stringResource(R.string.dashboard_month_sales), "monthSales", money = true, monthly = true),
            KpiSpec(stringResource(R.string.dashboard_month_purchase), "monthPurchase", money = true, monthly = true),
        )
    } else {
        listOf(
            KpiSpec(stringResource(R.string.dashboard_today_sales), "sales", money = true),
            KpiSpec(stringResource(R.string.dashboard_today_purchase), "purchase", money = true),
            KpiSpec(stringResource(R.string.dashboard_new_customers), "newCustomers", money = false),
            KpiSpec(stringResource(R.string.dashboard_today_vouchers), "vouchers", money = false),
            KpiSpec(stringResource(R.string.dashboard_month_sales), "monthSales", money = true, monthly = true),
            KpiSpec(stringResource(R.string.dashboard_month_purchase), "monthPurchase", money = true, monthly = true),
        )
    }
    // The web's tile ids are "kpi-" + the summary key ("kpi-sales", "kpi-newCustomers", …).
    val tiles = specs.filter { allows("kpi-${it.key}") }
        .mapNotNull { spec -> summary.kpis[spec.key]?.let { spec to it } }
    if (tiles.isEmpty()) return
    // Two per row: four money figures side by side do not fit a 360dp phone.
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) { tiles.chunked(2).forEachIndexed { _, rowTiles ->
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        rowTiles.forEachIndexed { _, (spec, kpi) ->
            // Each figure in a soft wash of its own colour.
            val tone = dashTone(spec.key)
            // The web's delta: previous == 0 answers "—", never ∞; the glyph
            // says the direction.
            val delta = if (kpi.previous == 0.0) null
            else (kpi.value - kpi.previous) / kotlin.math.abs(kpi.previous) * 100
            KpiTile(
                label = spec.label,
                value = kpiValue(kpi.value, spec.money),
                accent = tone,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(tone.copy(alpha = 0.10f), RectangleShape),
                caption = LocalDigits.of(
                    when {
                        delta == null -> "—"
                        delta > 0 -> "▲ ${kotlin.math.abs(delta).toInt()}%"
                        delta < 0 -> "▼ ${kotlin.math.abs(delta).toInt()}%"
                        else -> "—"
                    },
                ),
                sparkline = kpi.spark,
                secondary = if (spec.monthly) {
                    stringResource(R.string.dashboard_last_month_same_days) + ": " + kpiValue(kpi.previous, spec.money)
                } else null,
            )
        }
    }
    } }
}

private data class KpiSpec(
    val label: String,
    val key: String,
    val money: Boolean,
    /** Month tiles also print last month's figure up to the same day. */
    val monthly: Boolean = false,
)

/** KPI figures round first; a rounded zero prints "-" (owner 2026-12-07: a nought is a dash). */
private fun kpiValue(value: Double, money: Boolean): String {
    val rounded = Math.round(value)
    return LocalDigits.of(
        when {
            rounded == 0L -> "-"
            money -> formatMoney(rounded.toDouble())
            else -> rounded.toString()
        },
    )
}

/** Ageing/stock money: rounded, lakh-grouped, zero as "-" (the web's rule). */
internal fun dashMoney(value: Double): String {
    val rounded = Math.round(value)
    return if (rounded == 0L) "-" else formatMoney(rounded.toDouble())
}

/**
 * Receivable ageing: the outstanding total, one bar split by bucket, a legend
 * row per bucket, and the advance line.
 */
@Composable
internal fun DueAgingSection(
    aging: DueAging,
    /** The payable twin's own words (web DueAgingCard title / advanceLabel). */
    title: String? = null,
    advanceLabel: String? = null,
) {
    // The ageing ramp: navy, teal, orange, red -- see BrandPalette.ageing.
    val ramp = MaterialTheme.brand.ageing
    val owed = aging.buckets.sumOf { it.amount.coerceAtLeast(0.0) }
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(
            title = title ?: stringResource(R.string.dashboard_receivable_ageing),
            trailing = dashMoney(aging.total),
        )
        Text(
            text = stringResource(R.string.dashboard_outstanding) + " · " +
                pluralStringResource(R.plurals.dashboard_across_parties, aging.parties, aging.parties),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.sm))
        // One rounded bar, the buckets touching edge to edge (owner, 2026-12-03:
        // no gaps between them).
        Row(modifier = Modifier.fillMaxWidth().height(14.dp).clip(PillShape)) {
            aging.buckets.forEachIndexed { index, bucket ->
                if (bucket.amount > 0.0) {
                    Box(
                        modifier = Modifier
                            // Its share of the total; a non-zero bucket keeps a
                            // 4% floor so it never disappears.
                            .weight((bucket.amount / owed).toFloat().coerceAtLeast(0.04f))
                            .fillMaxHeight()
                            .background(ramp[index % ramp.size]),
                    )
                }
            }
        }
        Spacer(Modifier.height(Spacing.xs))
        aging.buckets.forEachIndexed { index, bucket ->
            if (index > 0) Hairline()
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 32.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(ramp[index % ramp.size], PillShape),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.dashboard_days_label, bucket.label),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = pluralStringResource(
                        R.plurals.dashboard_party_count,
                        bucket.parties,
                        bucket.parties,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = dashMoney(bucket.amount),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = AppFontWeight.SemiBold,
                    // The bucket's own colour, the same as its dot and its share of the bar.
                    color = ramp[index % ramp.size],
                )
            }
        }
        if (aging.advance > 0) {
            Hairline()
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 32.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = advanceLabel ?: stringResource(R.string.dashboard_advance_received),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = dashMoney(aging.advance),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = AppFontWeight.SemiBold,
                    color = MaterialTheme.accents.amber,
                )
            }
        }
    }
}

/** The web's low-stock list: reorder candidates, or the lowest stock instead. */
@Composable
private fun LowStockSection(lowStock: LowStock) {
    val orderLevelMode = lowStock.mode == "order_level"
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(
            stringResource(
                if (orderLevelMode) R.string.dashboard_reorder_now else R.string.dashboard_lowest_stock,
            ),
        )
        if (lowStock.items.isEmpty()) {
            Text(
                text = stringResource(R.string.dashboard_nothing_below_reorder),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                textAlign = TextAlign.Center,
            )
        } else {
            lowStock.items.forEach { item ->
                Hairline()
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = com.example.cashbookbd.core.ProductLabel.shown(item.code, item.name),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (item.stock < 0) {
                        // Issued more than received — check entries.
                        Text(
                            text = "⚠",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.accents.red,
                            modifier = Modifier.padding(end = 4.dp),
                        )
                    }
                    Text(
                        text = dashMoney(item.stock),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = AppFontWeight.SemiBold,
                        color = if (item.stock < 0) MaterialTheme.accents.red else Color.Unspecified,
                    )
                    if (orderLevelMode) {
                        Text(
                            text = " / ${formatAmount(item.orderLevel)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (!orderLevelMode) {
                Hairline()
                Text(
                    text = stringResource(R.string.dashboard_no_reorder_levels),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.sm),
                )
            }
        }
    }
}

/**
 * One metric row: its glyph, the label over its value, and the curve.
 *
 * The icon is a drawable rather than a Material ImageVector because these are
 * a drawn set (`res/drawable/ic_stat_*`) — Material's stock arrows and a text
 * glyph never matched each other's weight. The accent stays on the glyph and
 * the curve; the figure is plain ink.
 */
@Composable
private fun SummaryStatRow(
    @DrawableRes iconRes: Int,
    tint: Color,
    label: String,
    value: String,
    /** The row's last-14-days series; drawn beside the figure when present. */
    spark: List<Double>? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(Spacing.md))
        Column(modifier = if (spark != null && spark.size > 1) Modifier else Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = AppFontWeight.Bold,
                color = tint,
            )
        }
        if (spark != null && spark.size > 1) {
            Spacer(Modifier.width(Spacing.md))
            // The curve takes the leftover width, in the row's own colour.
            Sparkline(
                values = spark,
                color = tint,
                modifier = Modifier.weight(1f).height(40.dp),
            )
        }
    }
}

/**
 * A top-products list: title with its period, then a numbered row per product.
 *
 * Callers only render this when [products] has something in it — an empty list
 * is just a heading over a blank space — so there is no empty state here.
 */
@Composable
private fun TopProductsSection(
    title: String,
    products: List<TopProduct>,
    /** Web's ComputerAccessories lists end with a Total row; Construction's doesn't. */
    showTotal: Boolean,
    /** "Today", "7 Days", or "Last 7 Days" on Construction. */
    periodLabel: String,
    /** The figures' colour: sales green, purchase blue. */
    tone: Color = MaterialTheme.colorScheme.primary,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(title = title, trailing = periodLabel)
        products.forEachIndexed { index, product ->
            Hairline()
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = (index + 1).toString().padStart(2, '0'),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(32.dp),
                )
                Text(
                    text = com.example.cashbookbd.core.ProductLabel.shown(product.code, product.name),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = formatAmount(product.quantity),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = AppFontWeight.SemiBold,
                    color = tone,
                )
            }
        }
        if (showTotal) {
            HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.outline)
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                verticalAlignment = Alignment.CenterVertically,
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
                    color = tone,
                )
            }
        }
    }
}

/**
 * "Received Details from H/O": the total beside the title, then every branch's
 * rows listed under it with a confirmation action per row. Mirrors the web
 * `card-received-ho` panel.
 */
@Composable
private fun ReceivedFromHoSection(
    title: String,
    total: Double,
    groups: List<ReceivedBranchGroup>,
    rowActions: Map<Int, RowActionState>,
    onReceive: (ReceivedFromHo) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(
            title = title,
            trailing = stringResource(R.string.dashboard_tk_amount, formatMoney(total)),
        )
        // The section is only rendered when it has rows (see DashboardContent).
        groups.forEach { group ->
            // No per-branch subtotal strip — the title already carries the total.
            group.rows.forEachIndexed { index, row ->
                val action = rowActions[row.mtmId] ?: RowActionState()
                Hairline()
                ReceivedRow(
                    serial = index + 1,
                    row = row,
                    // Effective status = server's initial flag OR confirmed this session.
                    processed = row.confirmed || action.processedLocally,
                    inFlight = action.inFlight,
                    onReceive = { onReceive(row) },
                )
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
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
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
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            text = formatMoney(row.amount),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = AppFontWeight.Bold,
            modifier = Modifier.padding(end = Spacing.xs),
        )
        // Trailing action slot, a full 48dp target: processed = check,
        // in-flight = spinner, else = the receive button.
        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            when {
                processed -> Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = stringResource(R.string.dashboard_received),
                    tint = MaterialTheme.appColors.success,
                    modifier = Modifier.size(22.dp),
                )

                inFlight -> AppLoader(
                    modifier = Modifier.size(20.dp),
                    color = accents.red,
                )

                // Mirrors the web's "receive remittance" submit action.
                else -> IconButton(onClick = onReceive, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = stringResource(R.string.dashboard_receive_remittance),
                        tint = accents.red,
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
    if (whole == "0") return "-"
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
            isConstruction = false,
            rowActions = emptyMap(),
            onReceive = {},
        )
    }
}