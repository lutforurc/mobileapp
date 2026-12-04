package com.example.cashbookbd.ui.reports

import androidx.compose.runtime.getValue
import com.example.cashbookbd.ui.components.BranchDropdown
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.muted
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.components.showDatePicker
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import com.example.cashbookbd.ui.components.AppLoader
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.example.cashbookbd.ui.components.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.example.cashbookbd.ui.components.CompactFields
import com.example.cashbookbd.ui.components.FilterActions
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.SummaryTile
import com.example.cashbookbd.data.repository.TrialBalanceRepository
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.reports.model.BranchOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.reports.model.TrialBalanceReport
import com.example.cashbookbd.ui.reports.model.TrialBalanceRow
import com.example.cashbookbd.core.AmountFormat

/**
 * Trial Balance Details (Level 4): a filterable, horizontally-scrollable table
 * report that preserves the web layout — filter area, closing summary boxes, and
 * an 8-column table (SL, Description, Opening/Movement/Closing Dr & Cr).
 */
@Composable
fun TrialBalanceScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Trial Balance Details",
    reportPath: String = TrialBalanceRepository.PATH_LEVEL4,
    viewModel: TrialBalanceViewModel = viewModel(
        factory = TrialBalanceViewModel.provideFactory(LocalContext.current, reportPath)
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
        title = title,
        currentRoute = Routes.REPORTS,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        // One lazy list: the filters, the state and the summary boxes are the
        // table's `above` slot, the notes its `below`; rows compose on demand.
        val showTable = uiState.showsTable
        TrialBalanceTable(
            rows = if (showTable) uiState.report?.rows.orEmpty() else emptyList(),
            showTable = showTable,
            reloading = uiState.isReportLoading && uiState.report != null,
            withNotes = uiState.notes.isNotEmpty(),
            stockNote = uiState.notes.any { it.n == 6 },
            above = {
                CompactFields {
                    FilterCard(
                        state = uiState,
                        onBranchSelected = viewModel::onBranchSelected,
                        onStartDate = viewModel::onStartDateSelected,
                        onEndDate = viewModel::onEndDateSelected,
                        onApply = viewModel::apply,
                        onReset = viewModel::reset,
                    )
                }
                HorizontalDivider(color = MaterialTheme.appColors.divider)
                Results(state = uiState, onRetry = viewModel::apply)
            },
            below = {
                if (showTable) ReportNotesPanel("Notes to the Trial Balance", uiState.notes)
            },
        )
    }
}

// ---------------------------------------------------------------------------
// Filter
// ---------------------------------------------------------------------------

@Composable
private fun FilterCard(
    state: TrialBalanceUiState,
    onBranchSelected: (BranchOption) -> Unit,
    onStartDate: (SimpleDate) -> Unit,
    onEndDate: (SimpleDate) -> Unit,
    onApply: () -> Unit,
    onReset: () -> Unit,
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenGutter, vertical = 16.dp),
    ) {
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

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PickerField(
                label = "Start Date",
                value = state.startDate.toDisplay(),
                trailingIcon = Icons.Filled.DateRange,
                modifier = Modifier.weight(1f),
                onClick = { showDatePicker(context, state.startDate, onStartDate) },
            )
            PickerField(
                label = "End Date",
                value = state.endDate.toDisplay(),
                trailingIcon = Icons.Filled.DateRange,
                modifier = Modifier.weight(1f),
                onClick = { showDatePicker(context, state.endDate, onEndDate) },
            )
        }

        Spacer(Modifier.height(14.dp))
        FilterActions(
            onApply = onApply,
            onReset = onReset,
            canApply = state.canApply,
            isLoading = state.isReportLoading,
        )
    }
}

// ---------------------------------------------------------------------------
// Results
// ---------------------------------------------------------------------------

/**
 * True once there are rows to draw under the summary boxes. A reload keeps the
 * last rows up (the loader floats over them).
 */
private val TrialBalanceUiState.showsTable: Boolean
    get() = reportError == null && report?.isEmpty == false

/** Everything between the filters and the table: a state, or the report's summary. */
@Composable
private fun Results(state: TrialBalanceUiState, onRetry: () -> Unit) {
    when {
        state.isReportLoading && state.report == null -> CenterBox { AppLoader(color = MaterialTheme.colorScheme.onBackground) }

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

        state.report == null -> CenterBox {
            Text(
                text = "Choose a branch and date range, then tap Apply.",
                color = MaterialTheme.appColors.textOnScreenMuted,
                textAlign = TextAlign.Center,
            )
        }

        else -> ReportContent(
            report = state.report,
            range = state.appliedRange,
            notes = state.notes,
        )
    }
}

@Composable
private fun ReportContent(
    report: TrialBalanceReport,
    range: String?,
    notes: List<ReportNoteItem> = emptyList(),
) {
    val withNotes = notes.isNotEmpty()
    Column(modifier = Modifier.fillMaxWidth()) {
        // Summary boxes
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SummaryBox(
                label = "Closing Debit",
                value = formatAmount(report.closingDebit),
                accent = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            SummaryBox(
                label = "Closing Credit",
                value = formatAmount(report.closingCredit),
                accent = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.weight(1f),
            )
            SummaryBox(
                label = "Difference",
                value = formatAmount(report.difference),
                accent = MaterialTheme.appColors.dangerText,
                modifier = Modifier.weight(1f),
            )
        }

        // Reporting date range (no section title / branch name).
        if (!range.isNullOrBlank()) {
            Text(
                // [1], the basis, belongs to no row: it hangs on the report itself.
                text = "Reporting date: $range" + if (withNotes) noteRef(1) else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.appColors.textOnScreenMuted,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Spacer(Modifier.height(8.dp))
        }

        if (report.isEmpty) {
            CenterBox {
                Text(
                    text = "No trial balance data for this selection.",
                    color = MaterialTheme.appColors.textOnScreenMuted,
                    textAlign = TextAlign.Center,
                )
            }
        }
        // The rows and the notes follow in the lazy list: TrialBalanceTable.
    }
}

@Composable
private fun SummaryBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    SummaryTile(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = AppFontWeight.Bold,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ---------------------------------------------------------------------------
// Table
// ---------------------------------------------------------------------------

private val COL_SL = 44.dp
private val COL_DESC = 190.dp
// Wide enough for a bold 9-digit total with lakh grouping in Bangla digits.
private val COL_NUM = 124.dp

/**
 * Grouped layout shared by both trial balance reports: a "#" serial (centered),
 * Description, then Dr/Cr pairs whose group name (OPENING/MOVEMENT/CLOSING) sits
 * in the [trialBalanceHeaderGroups] top row.
 */
private fun trialBalanceGroupedColumns(descriptionHeader: String) = listOf(
    ReportColumn<TrialBalanceRow>("#", ReportColWidth.Fixed(COL_SL), TextAlign.Center) { _, i ->
        cellText((i + 1).toString(), align = TextAlign.Center)
    },
    ReportColumn<TrialBalanceRow>(descriptionHeader, ReportColWidth.Fixed(COL_DESC)) { r, _ ->
        cellText(r.description, maxLines = 2)
    },
    ReportColumn<TrialBalanceRow>("DR", ReportColWidth.Fixed(COL_NUM), TextAlign.End) { r, _ ->
        cellText(formatCell(r.openingDebit), align = TextAlign.End)
    },
    ReportColumn<TrialBalanceRow>("CR", ReportColWidth.Fixed(COL_NUM), TextAlign.End) { r, _ ->
        cellText(formatCell(r.openingCredit), align = TextAlign.End)
    },
    ReportColumn<TrialBalanceRow>("DR", ReportColWidth.Fixed(COL_NUM), TextAlign.End) { r, _ ->
        cellText(formatCell(r.movementDebit), align = TextAlign.End)
    },
    ReportColumn<TrialBalanceRow>("CR", ReportColWidth.Fixed(COL_NUM), TextAlign.End) { r, _ ->
        cellText(formatCell(r.movementCredit), align = TextAlign.End)
    },
    ReportColumn<TrialBalanceRow>("DR", ReportColWidth.Fixed(COL_NUM), TextAlign.End) { r, _ ->
        cellText(formatCell(r.closingDebit), align = TextAlign.End)
    },
    ReportColumn<TrialBalanceRow>("CR", ReportColWidth.Fixed(COL_NUM), TextAlign.End) { r, _ ->
        cellText(formatCell(r.closingCredit), align = TextAlign.End)
    },
)

private fun trialBalanceHeaderGroups(movementHeader: String) = listOf(
    ReportHeaderGroup("", 1),          // # (serial)
    ReportHeaderGroup("", 1),          // Description
    ReportHeaderGroup("OPENING", 2),
    ReportHeaderGroup(movementHeader, 2),
    ReportHeaderGroup("CLOSING", 2),
)

/**
 * [withNotes] (Trial Balance Group) points the Description at note 3, the
 * Movement at note 2 and the Grand Total at 4 and 5 — and 6 when the period
 * moved stock outside the ledger.
 */
@Composable
private fun TrialBalanceTable(
    rows: List<TrialBalanceRow>,
    showTable: Boolean,
    reloading: Boolean,
    withNotes: Boolean = false,
    stockNote: Boolean = false,
    above: @Composable () -> Unit,
    below: @Composable () -> Unit,
) {
    // Grand Total footer: label across #/Description, then each column's sum.
    val footerRows = remember(rows, withNotes, stockNote) {
        val totalLabel = "Grand Total" +
            if (withNotes) noteRef(4) + noteRef(5) + (if (stockNote) noteRef(6) else "") else ""
        listOf(
            listOf(
                ReportFooterCell(cellText(totalLabel, bold = true, maxLines = 2), colSpan = 2),
                totalCell(rows.sumOf { it.openingDebit }),
                totalCell(rows.sumOf { it.openingCredit }),
                totalCell(rows.sumOf { it.movementDebit }),
                totalCell(rows.sumOf { it.movementCredit }),
                totalCell(rows.sumOf { it.closingDebit }),
                totalCell(rows.sumOf { it.closingCredit }),
            ),
        )
    }
    val columns = remember(withNotes) {
        trialBalanceGroupedColumns("DESCRIPTION" + if (withNotes) noteRef(3) else "")
    }
    val headerGroups = remember(withNotes) {
        trialBalanceHeaderGroups("MOVEMENT" + if (withNotes) noteRef(2) else "")
    }
    ReportTable(
        columns = columns,
        data = rows,
        headerGroups = headerGroups,
        footerRows = footerRows,
        // The filters above and the notes panel below ride in the same lazy list.
        above = above,
        below = below,
        showTable = showTable,
        reloading = reloading,
    )
}

private fun totalCell(value: Double): ReportFooterCell =
    ReportFooterCell(cellText(formatCell(value), align = TextAlign.End, bold = true))

@Composable
private fun CenterBox(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}

private fun formatAmount(value: Double): String = AmountFormat.format(value)

/** Blank out zeros so the numeric columns stay readable, like the web report. */
private fun formatCell(value: Double): String = AmountFormat.formatOrDash(value)
