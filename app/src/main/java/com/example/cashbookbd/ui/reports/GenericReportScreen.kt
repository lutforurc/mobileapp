package com.example.cashbookbd.ui.reports

import com.example.cashbookbd.ui.components.HeroSheet
import androidx.compose.runtime.setValue
import com.example.cashbookbd.ui.components.BranchDropdown
import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.muted
import com.example.cashbookbd.ui.theme.KpiColors
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.AppShape
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.showDatePicker
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.example.cashbookbd.ui.components.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.example.cashbookbd.ui.components.AppDialog
import com.example.cashbookbd.ui.components.CompactFields
import com.example.cashbookbd.ui.components.FilterActions
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.VoucherAttachment
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.VoucherAttachmentsCell
import com.example.cashbookbd.ui.components.VoucherImageViewerDialog
import com.example.cashbookbd.ui.components.openVoucherAttachment
import com.example.cashbookbd.report.ReportCell
import com.example.cashbookbd.report.ReportRow
import com.example.cashbookbd.report.ReportResult
import com.example.cashbookbd.report.ReportSelectorSource
import com.example.cashbookbd.report.matchHighlightRule
import com.example.cashbookbd.ui.components.highlightColor
import com.example.cashbookbd.ui.components.rememberHighlightRules
import com.example.cashbookbd.ui.theme.brand
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.components.SearchableLedgerDropdown
import com.example.cashbookbd.ui.components.SearchableSelectDropdown
import com.example.cashbookbd.ui.components.SummaryTile
import com.example.cashbookbd.ui.reports.model.BranchOption
import com.example.cashbookbd.ui.reports.model.MonthYear
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate

/**
 * Generic filter → result screen for any report the [com.example.cashbookbd.report.ReportMenu]
 * marks as generic-supported. Renders a branch + date-range filter and shows the
 * parsed rows as label/value cards, which tolerate the backend's varied shapes.
 */
@Composable
fun GenericReportScreen(
    reportKey: String,
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GenericReportViewModel = viewModel(
        factory = GenericReportViewModel.provideFactory(LocalContext.current, reportKey)
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val editor = if (com.example.cashbookbd.report.ReportMenu.byKey(reportKey)?.voucherEdit == true) {
        com.example.cashbookbd.ui.components.rememberVoucherRowEditor(navController)
    } else null

    LaunchedEffect(uiState.sessionExpired) {
        if (uiState.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    AuthenticatedShell(
        title = uiState.title,
        currentRoute = Routes.REPORTS,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        if (!uiState.isSupported) {
            CenterBox {
                Text(
                    text = "This report isn't available in the mobile app yet.",
                    color = MaterialTheme.appColors.textOnScreenMuted,
                    textAlign = TextAlign.Center,
                )
            }
            return@AuthenticatedShell
        }

        HeroSheet(
            hero = {
                // No one closing figure fits every generic report, so the blue
                // zone carries the period the filters are set to (or the title).
                ReportHero(
                    figure = null,
                    label = "",
                    placeholder = kitRangeText(
                        uiState.startDate.takeIf { uiState.showStartDate },
                        uiState.endDate.takeIf { uiState.showEndDate },
                    ).ifBlank { uiState.title },
                )
            },
        ) {
            // One lazy list: the filters (and the loading / empty / error
            // state, and the summary tiles) are the table's `above` slot, the
            // rows compose on demand.
            ReportRowList(uiState, editor, onLink = { navController.navigate(it) }, onReload = viewModel::apply) {
                CompactFields {
                    FilterCard(
                        state = uiState,
                        onBranchSelected = viewModel::onBranchSelected,
                        onLedgerSelected = viewModel::onLedgerSelected,
                        searchLedgers = viewModel::searchLedgers,
                        onChoiceSelected = viewModel::onChoiceSelected,
                        onSelectorSelected = viewModel::onSelectorSelected,
                        searchSelector = viewModel::searchSelector,
                        onMonthYear = viewModel::onMonthYearSelected,
                        onStartDate = viewModel::onStartDateSelected,
                        onEndDate = viewModel::onEndDateSelected,
                        onSearch = viewModel::onSearchChanged,
                        onApply = viewModel::apply,
                    )
                }
                ReportResults(state = uiState, onRetry = viewModel::apply)
            }
        }
    }
}

@Composable
private fun FilterCard(
    state: GenericReportUiState,
    onBranchSelected: (BranchOption) -> Unit,
    onLedgerSelected: (LedgerDropdownItem) -> Unit,
    searchLedgers: suspend (String) -> Resource<List<LedgerDropdownItem>>,
    onChoiceSelected: (com.example.cashbookbd.report.ReportChoice) -> Unit,
    onSelectorSelected: (String, SelectorOption) -> Unit,
    searchSelector: suspend (ReportSelectorSource, String) -> Resource<List<SelectorOption>>,
    onMonthYear: (MonthYear) -> Unit,
    onStartDate: (SimpleDate) -> Unit,
    onEndDate: (SimpleDate) -> Unit,
    onSearch: (String) -> Unit,
    onApply: () -> Unit,
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenGutter, vertical = Spacing.md),
    ) {
        // The Branch box is drawn only when the report wants a picker. Closing
        // Stock / Stock Details / Product Stock follow the login's own branch
        // (web 475c6ce5), so the box is not drawn — those reports take their
        // branch from the session.
        if (!state.hideBranchField) {
            BranchDropdown(
                branches = state.branches,
                selected = state.selectedBranch,
                isLoading = state.isBranchesLoading,
                onSelected = onBranchSelected,
            )
            state.branchesError?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodySmall)
            }
        }

        if (state.showChoice) {
            Spacer(Modifier.height(12.dp))
            ChoiceDropdown(
                label = state.choiceLabel,
                options = state.choiceOptions,
                selected = state.selectedChoice,
                onSelected = onChoiceSelected,
            )
        }

        if (state.showLedger) {
            Spacer(Modifier.height(12.dp))
            SearchableLedgerDropdown(
                selectedLedger = state.selectedLedger,
                onLedgerSelected = onLedgerSelected,
                searchLedgers = searchLedgers,
                label = if (state.ledgerRequired) "Select Ledger" else "Select Ledger (optional)",
            )
        }

        state.selectors.forEach { field ->
            Spacer(Modifier.height(12.dp))
            if (field.config.source.searchable) {
                SearchableSelectDropdown(
                    selected = field.selected,
                    onSelected = { onSelectorSelected(field.config.paramKey, it) },
                    search = { query -> searchSelector(field.config.source, query) },
                    label = field.config.label,
                )
            } else {
                StaticSelectDropdown(
                    label = field.config.label,
                    options = field.options,
                    selected = field.selected,
                    isLoading = field.isLoading,
                    error = field.error,
                    onSelected = { onSelectorSelected(field.config.paramKey, it) },
                )
            }
        }

        if (state.showSearch) {
            Spacer(Modifier.height(12.dp))
            AppTextField(
                value = state.searchQuery,
                onValueChange = onSearch,
                label = state.searchFilterHint,
                caption = "Search",
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (state.showMonthYear) {
            Spacer(Modifier.height(12.dp))
            MonthYearField(value = state.monthYear, onSelected = onMonthYear)
        }

        if (state.showYearOnly) {
            Spacer(Modifier.height(12.dp))
            YearField(value = state.monthYear, onSelected = onMonthYear)
        }

        if (state.showStartDate || state.showEndDate) {
            Spacer(Modifier.height(12.dp))
            if (state.showStartDate && state.showEndDate) {
                DateRangeFields(state.startDate, state.endDate, onStartDate, onEndDate)
            } else Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                if (state.showStartDate) {
                    PickerField(
                        label = "Start Date",
                        value = state.startDate.toDisplay(),
                        trailingIcon = Icons.Filled.DateRange,
                        modifier = Modifier.weight(1f),
                        onClick = { showDatePicker(context, state.startDate, onStartDate) },
                    )
                }
                if (state.showEndDate) {
                    PickerField(
                        label = "End Date",
                        value = state.endDate.toDisplay(),
                        trailingIcon = Icons.Filled.DateRange,
                        modifier = Modifier.weight(1f),
                        onClick = { showDatePicker(context, state.endDate, onEndDate) },
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        FilterActions(
            onApply = onApply,
            canApply = state.canApply,
            isLoading = state.isReportLoading,
        )
    }
}

@Composable
private fun ChoiceDropdown(
    label: String,
    options: List<com.example.cashbookbd.report.ReportChoice>,
    selected: com.example.cashbookbd.report.ReportChoice?,
    onSelected: (com.example.cashbookbd.report.ReportChoice) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        PickerField(
            label = label,
            value = selected?.label ?: "",
            placeholder = label,
            trailingIcon = Icons.Filled.ArrowDropDown,
            modifier = Modifier.fillMaxWidth(),
            onClick = { if (options.isNotEmpty()) expanded = true },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = {
                        onSelected(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

/** A load-once remote dropdown (category, brand, somity). */
@Composable
private fun StaticSelectDropdown(
    label: String,
    options: List<SelectorOption>,
    selected: SelectorOption?,
    isLoading: Boolean,
    error: String?,
    onSelected: (SelectorOption) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Column {
        Box {
            PickerField(
                label = label,
                value = selected?.label ?: if (isLoading) "Loading…" else "",
                placeholder = if (isLoading) "Loading…" else "Select",
                trailingIcon = Icons.Filled.ArrowDropDown,
                modifier = Modifier.fillMaxWidth(),
                onClick = { if (options.isNotEmpty()) expanded = true },
            )
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        onClick = {
                            onSelected(option)
                            expanded = false
                        },
                    )
                }
            }
        }
        error?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Field + dialog for a month/year selection (Collection Sheet, Business Summary). */
@Composable
internal fun MonthYearField(
    value: MonthYear,
    onSelected: (MonthYear) -> Unit,
    label: String = "Month / Year",
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    var showDialog by remember { mutableStateOf(false) }

    PickerField(
        label = label,
        value = value.toDisplay(),
        trailingIcon = Icons.Filled.DateRange,
        modifier = modifier,
        onClick = { showDialog = true },
    )

    if (showDialog) {
        MonthYearPickerDialog(
            initial = value,
            onDismiss = { showDialog = false },
            onConfirm = {
                onSelected(it)
                showDialog = false
            },
        )
    }
}

/** Field + dialog for a year-only selection (HRM salary sheet). */
@Composable
private fun YearField(value: MonthYear, onSelected: (MonthYear) -> Unit) {
    var showDialog by remember { mutableStateOf(false) }

    PickerField(
        label = "Year",
        value = value.year.toString(),
        trailingIcon = Icons.Filled.DateRange,
        modifier = Modifier.fillMaxWidth(),
        onClick = { showDialog = true },
    )

    if (showDialog) {
        var year by remember { mutableStateOf(value.year) }
        AppDialog(
            title = "Select Year",
            confirmText = "OK",
            onConfirm = {
                onSelected(value.copy(year = year))
                showDialog = false
            },
            onDismiss = { showDialog = false },
            dismissText = "Cancel",
            content = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { year-- }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous year")
                    }
                    Text(
                        text = year.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = AppFontWeight.Bold,
                    )
                    IconButton(onClick = { year++ }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next year")
                    }
                }
            },
        )
    }
}

private val MONTH_LABELS = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
)

@Composable
private fun MonthYearPickerDialog(
    initial: MonthYear,
    onDismiss: () -> Unit,
    onConfirm: (MonthYear) -> Unit,
) {
    var year by remember { mutableStateOf(initial.year) }
    var month by remember { mutableStateOf(initial.month) }

    AppDialog(
        title = "Select Month & Year",
        confirmText = "OK",
        onConfirm = { onConfirm(MonthYear(year = year, month = month)) },
        onDismiss = onDismiss,
        dismissText = "Cancel",
        content = {
            Column {
                // Year stepper.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { year-- }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous year")
                    }
                    Text(
                        text = year.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = AppFontWeight.Bold,
                    )
                    IconButton(onClick = { year++ }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next year")
                    }
                }
                Spacer(Modifier.height(12.dp))
                // 12-month grid, 3 per row.
                for (rowStart in 0 until 12 step 3) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (offset in 0 until 3) {
                            val m = rowStart + offset + 1
                            val isSelected = m == month
                            Box(modifier = Modifier.weight(1f)) {
                                // Selected reads as the primary style, the rest outlined.
                                if (isSelected) {
                                    PrimaryButton(
                                        text = MONTH_LABELS[m - 1],
                                        onClick = { month = m },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    SecondaryButton(
                                        text = MONTH_LABELS[m - 1],
                                        onClick = { month = m },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        },
    )
}

/**
 * True once there is a result with rows; every other state is drawn by [ReportResults].
 * A reload keeps the last result up (the loader floats over it).
 */
private val GenericReportUiState.showsResult: Boolean
    get() = reportError == null && result != null && !isEmptyResult

/** The first-load / error / empty states; draws nothing once the result shows. */
@Composable
private fun ReportResults(
    state: GenericReportUiState,
    onRetry: () -> Unit,
) {
    when {
        state.isReportLoading && state.result == null -> LoadingState()

        state.reportError != null -> CenterBox {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = state.reportError,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                PrimaryButton(text = "Retry", onClick = onRetry)
            }
        }

        state.result == null -> CenterBox {
            Text(
                text = "Choose your filters, then tap Apply.",
                color = MaterialTheme.appColors.textOnScreenMuted,
                textAlign = TextAlign.Center,
            )
        }

        state.isEmptyResult -> CenterBox {
            Text(
                text = "No records found for this selection.",
                color = MaterialTheme.appColors.textOnScreenMuted,
                textAlign = TextAlign.Center,
            )
        }

        else -> Unit // the result: ReportRowList
    }
}

/**
 * The whole sheet as one lazy table. [above] is the filter form and the state;
 * until a result with rows is in, only that is drawn.
 */
@Composable
private fun ReportRowList(
    state: GenericReportUiState,
    editor: com.example.cashbookbd.ui.components.VoucherRowEditor? = null,
    onLink: (String) -> Unit = {},
    onReload: () -> Unit = {},
    above: @Composable () -> Unit,
) {
    val result = state.result?.takeIf { state.showsResult }
    // The Search box narrows the rows in place — name or code, case-insensitive —
    // the same way the web's Stock Details filters in the browser. The Product
    // box narrows too, but strictly and BEFORE grouping: that happens in the
    // repository, so the band headings, group totals and Grand Total all follow
    // the picked product (web 475c6ce5).
    val shownRows = remember(result, state.appliedSearch, state.ledgerFooter) {
        val rows = result?.rows.orEmpty()
        val needle = state.appliedSearch.trim()
        if (needle.isBlank()) {
            rows
        } else if (state.ledgerFooter) {
            // Ledger Details: the web's columns only, and the rows left are
            // numbered again from one.
            rows.filter { row ->
                com.example.cashbookbd.report.ledgerSearchMatches(
                    row.cells.associate { it.key.orEmpty() to it.value }, needle,
                )
            }.mapIndexed { index, row ->
                row.copy(cells = row.cells.map {
                    if (it.key == "sl_number") it.copy(value = (index + 1).toString()) else it
                })
            }
        } else {
            rows.filter { row ->
                row.cells.any { cell ->
                    cell.value.contains(needle, ignoreCase = true) ||
                        cell.label.contains(needle, ignoreCase = true)
                }
            }
        }
    }
    val table = remember(
        shownRows, state.totalColumns, state.ledgerFooter, state.totalRowLabel, state.title,
        state.wideColumns, state.narrowColumns, state.columnWidths, state.leftAlignColumns,
    ) {
        buildTable(
            shownRows,
            // The Ledger Details footer is one summary line, not a figure under
            // each column, so the per-column totals are suppressed for it.
            totalColumns = if (state.ledgerFooter) emptyList() else state.totalColumns,
            totalRowLabel = state.totalRowLabel,
            wideColumns = state.wideColumns,
            narrowColumns = state.narrowColumns,
            columnWidths = state.columnWidths,
            leftAlignColumns = state.leftAlignColumns,
            voucherLinks = state.title in VOUCHER_LINK_REPORTS,
        )
    }

    val ledgerFooter = remember(result, shownRows, state.ledgerFooter) {
        if (result != null && state.ledgerFooter) ledgerFooterLine(result, shownRows) else null
    }
    GenericReportTable(
        table = table,
        editor = editor,
        onLink = onLink,
        onReload = onReload,
        ledgerFooterLine = ledgerFooter,
        showTable = result != null && table.columns.isNotEmpty(),
        reloading = state.isReportLoading && state.result != null,
    ) {
        above()
        if (result != null) {
            if (result.summary.isNotEmpty()) {
                SummaryBoxes(result.summary)
            }
            if (table.columns.isEmpty()) {
                CenterBox {
                    Text(
                        text = "No tabular data to display.",
                        color = MaterialTheme.appColors.textOnScreenMuted,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** Colour + display label for a known KPI summary field. */
private data class KpiStyle(val label: String, val accent: Color)

/**
 * The attendance report's KPI cards, in the web's order and wording (Daily
 * Attendance Report). Keyed by the backend summary field, so the same
 * colours/labels apply wherever those fields appear. Insertion order is the
 * display order; a card is shown only when its field is in the summary.
 *
 * The colours come from the theme's [KpiColors] — every colour decision in the
 * app lives there, not in a screen.
 */
private val KPI_STYLES: Map<String, KpiStyle> = linkedMapOf(
    "active_employees" to KpiStyle("Active Employee", KpiColors.getValue("active_employees")),
    "total_entries" to KpiStyle("Attendance Entry", KpiColors.getValue("total_entries")),
    "absent" to KpiStyle("Absent/Missing", KpiColors.getValue("absent")),
    "present" to KpiStyle("Present", KpiColors.getValue("present")),
    "half_day" to KpiStyle("Half Day", KpiColors.getValue("half_day")),
    "leave" to KpiStyle("Leave", KpiColors.getValue("leave")),
    "late" to KpiStyle("Late", KpiColors.getValue("late")),
    "early_out" to KpiStyle("Early Out", KpiColors.getValue("early_out")),
    "pending_approval" to KpiStyle("Pending Approval", KpiColors.getValue("pending_approval")),
    "approved" to KpiStyle("Approved", KpiColors.getValue("approved")),
    "rejected" to KpiStyle("Rejected", KpiColors.getValue("rejected")),
)

@Composable
private fun SummaryBoxes(cells: List<ReportCell>) {
    // Known KPIs (attendance report) become coloured cards in the web's order;
    // any other report keeps the generic monochrome tiles.
    val kpis = KPI_STYLES.mapNotNull { (key, style) ->
        cells.firstOrNull { it.key == key }?.let { style to it.value }
    }
    if (kpis.isNotEmpty()) {
        KpiCardGrid(kpis)
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(Spacing.field),
        ) {
            cells.forEach { cell ->
                SummaryTile {
                    Text(
                        text = cell.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = cell.value,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = AppFontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Two-column grid of coloured KPI cards, mirroring the web's card layout. */
@Composable
private fun KpiCardGrid(items: List<Pair<KpiStyle, String>>) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.chunked(2).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowItems.forEach { (style, value) ->
                    KpiCard(style, value, Modifier.weight(1f))
                }
                // Keep a lone last card at half width, like the grid's other rows.
                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** One KPI card: an accent left-bar, a matching dot + label, and a bold value. */
@Composable
private fun KpiCard(style: KpiStyle, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .height(IntrinsicSize.Min)
            .clip(com.example.cashbookbd.ui.theme.CardShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .fillMaxHeight()
                .background(style.accent),
        )
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(style.accent))
                Text(
                    text = style.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = AppFontWeight.Bold,
                color = style.accent,
                maxLines = 1,
            )
        }
    }
}

/**
 * Renders the report through the shared [ReportTable]. Columns are derived from
 * the API row keys (numeric → right-aligned, narrower; text → left-aligned), with
 * a leading "Sl. No." column the table numbers itself. Reports that carry
 * voucher attachments also get a trailing tappable thumbnail column while the
 * branch's `show_voucher_image` switch is on, like the web ledgers.
 */
@Composable
private fun GenericReportTable(
    table: TableModel,
    editor: com.example.cashbookbd.ui.components.VoucherRowEditor? = null,
    onLink: (String) -> Unit = {},
    /** Re-runs the report after an approve / remove approval. */
    onReload: () -> Unit = {},
    /** The Ledger Details one-line footer (Opening … Closing); null elsewhere. */
    ledgerFooterLine: String? = null,
    showTable: Boolean = true,
    reloading: Boolean = false,
    above: @Composable () -> Unit,
) {
    val rules = rememberHighlightRules()
    val brand = MaterialTheme.brand
    val context = LocalContext.current
    val settings = remember { ServiceLocator.provideSessionManager(context).state.value.settings }
    // One matched border colour per row (null = no box), resolved up front so
    // the (non-composable) column render lambdas only look it up.
    val rowHighlights = remember(table, rules, brand) {
        if (table.highlightCol < 0 || rules.isEmpty()) {
            emptyList()
        } else {
            table.highlightTexts.map { text -> brand.highlightColor(matchHighlightRule(text, rules)) }
        }
    }

    val showVouchers = settings?.showVoucherImage == true &&
        table.attachments.any { it.isNotEmpty() }
    val isLocalEnv = settings?.isLocalEnv == true
    var viewing by remember { mutableStateOf<VoucherAttachment?>(null) }
    // A tapped VR NO: the voucher popup, as the web's handleVoucherPrint.
    var openVoucher by remember { mutableStateOf<com.example.cashbookbd.ui.components.VoucherRef?>(null) }
    val onOpenAttachment: (VoucherAttachment) -> Unit = { attachment ->
        if (attachment.isImage) {
            viewing = attachment
        } else {
            openVoucherAttachment(context, attachment, isLocalEnv)
        }
    }

    // The web approve pair (LedgerWithProduct.tsx:217-220), on the reports
    // that offer Edit (Ledger Details): cashbook.approved / remove.approval.
    val actions = rememberVoucherRowActions(onChanged = onReload)
    val approvable = editor != null && actions.anyAction && table.voucherIds.any { it > 0 }
    // The ACTION column shows only when some row can actually be edited or approved.
    val editable = editor?.takeIf { ed -> approvable || table.edits.any { it != null && ed.canEdit(it) } }
    val columns = remember(table, rowHighlights, showVouchers, isLocalEnv, editable, approvable) {
        buildGenericColumns(
            table = table,
            rowHighlights = rowHighlights,
            voucherColumn = if (showVouchers) {
                VoucherColumn(isLocalEnv = isLocalEnv, onOpen = onOpenAttachment)
            } else {
                null
            },
            editor = editable,
            actions = if (approvable) actions else null,
            onLink = onLink,
            onOpenVoucher = { openVoucher = it },
        )
    }
    val footerRows = remember(table, ledgerFooterLine, showVouchers, editable) { when {
        ledgerFooterLine != null -> listOf(
            listOf(
                ReportFooterCell(
                    cell = cellText(
                        text = ledgerFooterLine,
                        align = TextAlign.End,
                        bold = true,
                        maxLines = 4,
                    ),
                    colSpan = 1 + table.columns.size +
                        (if (showVouchers) 1 else 0) +
                        (if (editable != null) 1 else 0),
                )
            )
        )
        else -> table.footer?.let { footer ->
            listOf(
                buildList {
                    // The label sits in the table's own Sl column.
                    add(ReportFooterCell(cellText(table.footerLabel, bold = true)))
                    footer.forEachIndexed { ci, value ->
                        add(
                            if (value.isEmpty()) {
                                ReportFooterCell(ReportTableCell.Empty)
                            } else {
                                ReportFooterCell(cellText(value, bold = true, align = TextAlign.End))
                            }
                        )
                    }
                    if (showVouchers) add(ReportFooterCell(ReportTableCell.Empty))
                    if (editable != null) add(ReportFooterCell(ReportTableCell.Empty))
                }
            )
        }.orEmpty()
    } }

    ReportTable(
        columns = columns,
        data = table.rows,
        footerRows = footerRows,
        // The filters travel up out of the way as the list's first item.
        above = above,
        showTable = showTable,
        reloading = reloading,
    )

    VoucherApprovalDialogs(actions)

    viewing?.let { attachment ->
        VoucherImageViewerDialog(
            attachment = attachment,
            isLocalEnv = isLocalEnv,
            onDismiss = { viewing = null },
        )
    }
    openVoucher?.let { voucher ->
        com.example.cashbookbd.ui.components.VoucherViewDialog(
            voucher = voucher,
            onDismiss = { openVoucher = null },
        )
    }
}

private val COL_VOUCHER = 96.dp

/** The trailing thumbnail column's context, captured outside the render lambdas. */
private data class VoucherColumn(
    val isLocalEnv: Boolean,
    val onOpen: (VoucherAttachment) -> Unit,
)

private fun buildGenericColumns(
    table: TableModel,
    rowHighlights: List<Color?>,
    voucherColumn: VoucherColumn? = null,
    editor: com.example.cashbookbd.ui.components.VoucherRowEditor? = null,
    actions: VoucherRowActions? = null,
    onLink: (String) -> Unit = {},
    onOpenVoucher: (com.example.cashbookbd.ui.components.VoucherRef) -> Unit = {},
): List<ReportColumn<List<String>>> = buildList {
    add(
        // The table itself narrows a serial column to its longest number.
        ReportColumn("#", ReportColWidth.Fixed(24.dp), TextAlign.Center) { _, index ->
            cellText(table.serials.getOrNull(index) ?: (index + 1).toString(), align = TextAlign.Center)
        },
    )
    table.columns.forEachIndexed { ci, label ->
        val numeric = table.numeric[ci]
        val align = if (numeric) TextAlign.End else TextAlign.Start
        add(
            ReportColumn(
                header = label,
                width = ReportColWidth.Fixed(
                    table.widths.getOrNull(ci) ?: if (numeric) 124.dp else 172.dp
                ),
                align = align,
            ) { row, index ->
                // A cell the report makes a link (LC Status: File No, LC No).
                table.links.getOrNull(index)?.getOrNull(ci)?.let { route ->
                    return@ReportColumn cellLink(row.getOrNull(ci).orEmpty()) { onLink(route) }
                }
                // The VR NO cell opens its voucher (the number is the cell's first line).
                if (ci == table.voucherCol) {
                    table.voucherNos.getOrNull(index)?.let { no ->
                        return@ReportColumn cellLink(row.getOrNull(ci).orEmpty()) {
                            onOpenVoucher(com.example.cashbookbd.ui.components.VoucherRef(no, table.voucherIds.getOrNull(index) ?: 0L))
                        }
                    }
                }
                // Product Profit Loss's Pur. Invoice cell: each purchase number
                // opens its own voucher, one per line (web getPurchaseInvoiceEntries).
                if (ci == table.purchaseInvoiceCol) {
                    val nos = table.purchaseInvoiceNos.getOrNull(index).orEmpty()
                    if (nos.size == 1) {
                        return@ReportColumn cellLink(nos.first().no) { onOpenVoucher(nos.first()) }
                    }
                    if (nos.size > 1) {
                        return@ReportColumn ReportTableCell.Slot {
                            // The same padding cellLink gives (ReportTable's CellPadH/V).
                            Column(modifier = Modifier.padding(vertical = 3.dp)) {
                                nos.forEach { no ->
                                    Text(
                                        text = no.no,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .clickable { onOpenVoucher(no) }
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                cellText(
                    row.getOrNull(ci).orEmpty(),
                    align = align,
                    bold = table.summaryRows.getOrNull(index) == true,
                    maxLines = 2,
                    highlight = if (ci == table.highlightCol) rowHighlights.getOrNull(index) else null,
                )
            },
        )
    }
    if (voucherColumn != null) {
        add(
            ReportColumn("Voucher", ReportColWidth.Fixed(COL_VOUCHER), TextAlign.Center) { _, index ->
                val attachments = table.attachments.getOrNull(index).orEmpty()
                if (attachments.isEmpty()) {
                    ReportTableCell.Empty
                } else {
                    ReportTableCell.Slot {
                        // Centre the thumbnail(s) within the column width.
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            VoucherAttachmentsCell(
                                attachments = attachments,
                                isLocalEnv = voucherColumn.isLocalEnv,
                                onOpen = voucherColumn.onOpen,
                            )
                        }
                    }
                }
            },
        )
    }
    if (editor != null && actions != null) {
        // The web ACTION column (LedgerWithProduct.tsx:1150-1178): approve,
        // remove approval and Edit; the row's own edit right decides the pencil.
        add(
            ReportColumn("Action", ReportColWidth.Fixed(VOUCHER_ACTION_COLUMN_WIDTH), TextAlign.Center) { _, index ->
                val edit = table.edits.getOrNull(index)
                if (edit == null || table.summaryRows.getOrNull(index) == true) {
                    ReportTableCell.Empty
                } else {
                    val mayEdit = editor.canEdit(edit.copy(isApproved = false))
                    ReportTableCell.Slot {
                        VoucherActionIcons(
                            row = VoucherActionRow(table.voucherIds.getOrNull(index) ?: 0L, edit.vrNo, edit.isApproved, edit),
                            actions = actions,
                            canEditVoucher = mayEdit,
                            showEdit = mayEdit && !edit.isApproved,
                            onEdit = editor.onEdit,
                        )
                    }
                }
            },
        )
    } else if (editor != null) {
        // An approved voucher, a kind with no update endpoint, or one the user
        // may not edit gets no pencil (web canShowEditAction).
        add(
            ReportColumn("Action", ReportColWidth.Fixed(64.dp), TextAlign.Center) { _, index ->
                val row = table.edits.getOrNull(index)?.takeIf { editor.canEdit(it) }
                if (row == null) {
                    ReportTableCell.Empty
                } else {
                    ReportTableCell.Slot { com.example.cashbookbd.ui.components.VoucherEditButton(row, editor) }
                }
            },
        )
    }
}

/**
 * True when a cell reads as a number for layout purposes: a plain number, the "-"
 * zero placeholder, or a number carrying a unit suffix ("1 nos"). Such columns
 * stay compact and right-aligned.
 */
private fun isNumericCell(value: String): Boolean {
    if (value == "-") return true
    val head = value.substringBefore(' ').replace(",", "")
    return head.toDoubleOrNull() != null
}

/** True for an API column that is just a serial/SL number (hidden — the table adds its own). */
private fun isSerialColumn(label: String): Boolean {
    val normalized = label.lowercase().replace(".", "").replace(Regex("\\s+"), " ").trim()
    return normalized in setOf(
        "sl", "slno", "sl no", "sl number", "serial", "serial no", "serial number",
    )
}

/** Column model derived once from the parsed rows. */
private data class TableModel(
    val columns: List<String>,
    val numeric: List<Boolean>,
    val rows: List<List<String>>,
    /** Per row, the raw text the highlight rules match against ("" = none). */
    val highlightTexts: List<String> = emptyList(),
    /** Index in [columns] of the cell that gets the coloured box; -1 = none. */
    val highlightCol: Int = -1,
    /** Per row, the voucher attachments for the flag-gated thumbnail column. */
    val attachments: List<List<VoucherAttachment>> = emptyList(),
    /** Per-column footer totals ("" = blank cell); null = no footer row. */
    val footer: List<String>? = null,
    val footerLabel: String = "Total",
    /** Per row, whether it is a band's own total line (bold, unnumbered). */
    val summaryRows: List<Boolean> = emptyList(),
    /** Per row, the Sl text; restarts after each band summary. */
    val serials: List<String> = emptyList(),
    /** Per row, its voucher for the ACTION column (null = none). */
    val edits: List<com.example.cashbookbd.navigation.VoucherEditRow?> = emptyList(),
    /** Per row, its main_trx_master id for the approve pair (0 = none). */
    val voucherIds: List<Long> = emptyList(),
    /** Per column, a width the report asked for; null = the default by type. */
    val widths: List<Dp?> = emptyList(),
    /** Per row, per column: the route the cell opens (null = plain text); empty = no links. */
    val links: List<List<String?>> = emptyList(),
    /** Index in [columns] of the vr_no cell that opens the voucher; -1 = none. */
    val voucherCol: Int = -1,
    /** Per row, the voucher number its VR NO cell opens (null = plain text). */
    val voucherNos: List<String?> = emptyList(),
    /** Index in [columns] of the purchase_invoice cell whose numbers open vouchers; -1 = none. */
    val purchaseInvoiceCol: Int = -1,
    /** Per row, the purchase vouchers its Pur. Invoice cell opens (empty = plain text). */
    val purchaseInvoiceNos: List<List<com.example.cashbookbd.ui.components.VoucherRef>> = emptyList(),
)

/**
 * The generic reports whose web screen opens the voucher when its number is
 * clicked (handleVoucherPrint): Ledger Details (ledger-with-product), Product In
 * Out (product-ledger-data) and Product Profit Loss. Keyed by the config title.
 */
private val VOUCHER_LINK_REPORTS = setOf("Ledger Details", "Product In Out", "Product Profit Loss")

/** A real voucher number: no spaces, carries a digit; not blank, "-" or "Opening". */
private fun voucherNoOrNull(cell: String): String? {
    val no = cell.lineSequence().firstOrNull()?.trim().orEmpty()
    if (no.isEmpty() || no == "-" || no.equals("opening", ignoreCase = true)) return null
    if (no.any { it.isWhitespace() } || no.none { it.isDigit() }) return null
    return no
}

/** The purchase numbers of a Pur. Invoice cell (the API joins them with ", "). */
private fun purchaseInvoiceNos(cell: String): List<String> =
    cell.split(',', '\n').mapNotNull { voucherNoOrNull(it) }.distinct()

/**
 * Builds a table from the parsed rows: columns are the union of cell labels (in
 * first-seen order); a column is numeric when every non-blank value parses as a
 * number (so amount columns right-align but dates/text don't).
 */
private fun buildTable(
    rows: List<ReportRow>,
    totalColumns: List<String> = emptyList(),
    totalRowLabel: String = "Total",
    wideColumns: List<String> = emptyList(),
    narrowColumns: List<String> = emptyList(),
    columnWidths: Map<String, Int> = emptyMap(),
    leftAlignColumns: List<String> = emptyList(),
    voucherLinks: Boolean = false,
): TableModel {
    val columnOrder = LinkedHashSet<String>()
    rows.forEach { row -> row.cells.forEach { columnOrder.add(it.label) } }
    // Drop any serial/SL column the API sends — the table renders its own "Sl. No.".
    val columns = columnOrder.filterNot { isSerialColumn(it) }

    // A column's raw key, from the first row that carries one (the header is the
    // display label, so the key has to be read through this map).
    val keyByLabel = buildMap {
        rows.forEach { row ->
            row.cells.forEach { cell ->
                if (cell.key.isNotBlank()) putIfAbsent(cell.label, cell.key)
            }
        }
    }

    val matrix = rows.map { row ->
        val byLabel = row.cells.associate { it.label to it.value }
        columns.map { byLabel[it].orEmpty() }
    }

    val numeric = columns.indices.map { col ->
        val values = matrix.mapNotNull { it[col].takeIf { v -> v.isNotBlank() } }
        val looksNumeric = values.isNotEmpty() && values.all { isNumericCell(it) }
        looksNumeric && keyByLabel[columns[col]] !in leftAlignColumns
    }

    val widths = columns.map { label ->
        val key = keyByLabel[label]
        when {
            key != null && columnWidths.containsKey(key) -> columnWidths.getValue(key).dp
            key in wideColumns -> 320.dp
            key in narrowColumns -> 64.dp
            else -> null
        }
    }

    // The web tfoot: the configured raw keys, summed down the column. The
    // cells are already formatted, so the sum reads the leading number back
    // ("1,234 nos" → 1234, "-" → 0).
    val footer: List<String>? = if (totalColumns.isEmpty() || rows.isEmpty()) {
        null
    } else {
        columns.map { label ->
            if (keyByLabel[label] !in totalColumns) {
                ""
            } else {
                val col = columns.indexOf(label)
                // A band's summary line already totals the rows above it.
                val sum = matrix.indices.filterNot { rows[it].isSummary }
                    .sumOf { parseCellNumber(matrix[it][col]) }
                if (sum == 0.0) "-" else AmountFormat.format(sum)
            }
        }.takeIf { it.any { v -> v.isNotEmpty() } }
    }

    val highlightLabel = rows.firstNotNullOfOrNull { it.highlightLabel }
    val voucherCol = if (!voucherLinks) -1 else columns.indexOfFirst { keyByLabel[it] == "vr_no" }
    // Only Product Profit Loss carries a purchase_invoice column among the linked reports.
    val purchaseInvoiceCol = if (!voucherLinks) -1 else columns.indexOfFirst { keyByLabel[it] == "purchase_invoice" }
    return TableModel(
        columns = columns,
        numeric = numeric,
        rows = matrix,
        highlightTexts = rows.map { it.highlightText },
        highlightCol = highlightLabel?.let { columns.indexOf(it) } ?: -1,
        attachments = rows.map { it.voucherAttachments },
        edits = rows.map { it.voucherEdit },
        voucherIds = rows.map { it.voucherId },
        footer = footer,
        footerLabel = totalRowLabel,
        summaryRows = rows.map { it.isSummary },
        widths = widths,
        serials = run {
            // Numbered within each band; the summary line takes no number.
            var n = 0
            rows.map { if (it.isSummary) { n = 0; "" } else (++n).toString() }
        },
        links = if (rows.none { r -> r.cells.any { it.link != null } }) emptyList() else rows.map { row ->
            val byLabel = row.cells.associate { it.label to it.link }
            columns.map { byLabel[it] }
        },
        voucherCol = voucherCol,
        voucherNos = if (voucherCol < 0) emptyList() else rows.mapIndexed { ri, row ->
            if (row.isSummary) null else voucherNoOrNull(matrix[ri][voucherCol])
        },
        purchaseInvoiceCol = purchaseInvoiceCol,
        purchaseInvoiceNos = if (purchaseInvoiceCol < 0) emptyList() else rows.mapIndexed { ri, row ->
            if (row.isSummary) emptyList() else purchaseInvoiceNos(matrix[ri][purchaseInvoiceCol])
                .map { com.example.cashbookbd.ui.components.VoucherRef(it, row.purchaseVoucherIds[it] ?: 0L) }
        },
    )
}

/** "1,234.50 nos" → 1234.5; "-", "" and non-numbers → 0. */
private fun parseCellNumber(value: String): Double =
    value.trim().substringBefore(' ').replace(",", "").toDoubleOrNull() ?: 0.0

/**
 * The Ledger Details footer, the web's rule (ledgerWithProductUtils
 * `getFooterTotals`): Opening, the two quantity and amount pairs when they are
 * not nothing, Inv. Amt, Debit, Credit, and
 * `Closing = Opening + Sal. Amt − Pur. Amt − Inv. Amt + Debit − Credit`.
 *
 * ⚠️ THE OPENING ROW IS A ROW OF THE TABLE, so it counts inside the Debit and
 * Credit totals — the desk reads the footer as the column totals (web a45d4862).
 * A statement filtered by product carries no opening row (the API only pushes
 * one for an unfiltered statement), so there the opening is added by hand and
 * the row is not counted a second time.
 */
private fun ledgerFooterLine(result: ReportResult, shownRows: List<ReportRow>): String {
    val summary = result.summary.associate { it.key.lowercase(java.util.Locale.US) to it.value }
    fun summaryNum(vararg keys: String): Double? = keys.firstNotNullOfOrNull { key ->
        summary[key]?.let { parseCellNumber(it) }
    }
    // The opening row is drawn inside the Debit (or Credit) column, so it is
    // counted in those totals; the synthetic band summaries are still left out.
    // Every sum is of the rows on screen, as the web's is; the server's own
    // summary quantities and amounts do not agree with its rows.
    fun rowSum(key: String, rows: List<ReportRow> = shownRows): Double = rows
        .filterNot { it.isSummary }
        .sumOf { row ->
            row.cells.firstOrNull { it.key.equals(key, ignoreCase = true) }
                ?.value?.let { parseCellNumber(it) } ?: 0.0
        }

    // The opening row, exactly as LedgerMoney.isOpeningRow reads it: the
    // voucher number reads "opening", or the remarks name an opening balance.
    val hasOpeningRow = result.rows.any { row ->
        // Both cells are stacked: the number is the first line of its cell and
        // the remarks sit inside the Description.
        row.cells.firstOrNull { it.key == "vr_no" }?.value?.lineSequence()?.first()?.trim()
            ?.equals("opening", ignoreCase = true) == true ||
            row.cells.firstOrNull { it.key == "transaction_name" }?.value
                ?.contains("opening balance", ignoreCase = true) == true
    }
    val opening = if (hasOpeningRow) 0.0 else summaryNum("opening_balance", "opening") ?: 0.0
    val purchaseQty = rowSum("purchase_qty")
    val salesQty = rowSum("sales_qty")
    val purchaseAmt = rowSum("purchase_total")
    val salesAmt = rowSum("sales_total")
    val invAmt = rowSum("inv_amt")
    val debit = rowSum("debit")
    val credit = rowSum("credit")
    // The closing is the statement's own: a search never changes it.
    fun all(key: String) = rowSum(key, result.rows)
    val closing = Math.round(
        (opening + all("sales_total") - all("purchase_total") - all("inv_amt") +
            all("debit") - all("credit")) * 100.0,
    ) / 100.0
    // The footer's Opening figure is still the statement's own opening, whether
    // or not the row counted towards the columns.
    val openingShown = summaryNum("opening_balance", "opening") ?: 0.0

    return buildList {
        add("Opening: " + if (openingShown == 0.0) "-" else AmountFormat.format(openingShown))
        if (purchaseQty > 0) add("Pur. Qty: " + AmountFormat.format(purchaseQty))
        if (salesQty > 0) add("Sal. Qty: " + AmountFormat.format(salesQty))
        if (purchaseAmt > 0) add("Pur. Amt: " + AmountFormat.format(purchaseAmt))
        if (salesAmt > 0) add("Sal. Amt: " + AmountFormat.format(salesAmt))
        add("Inv. Amt: " + AmountFormat.format(invAmt))
        add("Debit: " + AmountFormat.format(debit))
        add("Credit: " + AmountFormat.format(credit))
        add("Closing: " + AmountFormat.format(closing))
    }.joinToString("   ·   ")
}

@Composable
private fun CenterBox(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            // Inside a scrolling page, so it takes its own content height rather
            // than filling an unmeasured screen.
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}
