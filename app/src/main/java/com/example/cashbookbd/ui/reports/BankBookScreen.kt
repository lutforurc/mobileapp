package com.example.cashbookbd.ui.reports

import com.example.cashbookbd.ui.components.HeroSheet
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import com.example.cashbookbd.ui.components.BranchDropdown
import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.muted
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.showDatePicker
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.CompactFields
import com.example.cashbookbd.ui.components.FilterActions
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.reports.model.BankBookRow
import com.example.cashbookbd.ui.reports.model.BranchOption
import com.example.cashbookbd.ui.reports.model.SimpleDate

/**
 * Bank Book — the bank-side twin of the Cash Book: same filters and layout,
 * plus the Transaction Bank column, because unlike the drawer there is more
 * than one bank the money could have moved through.
 */
@Composable
fun BankBookScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BankBookViewModel = viewModel(
        factory = BankBookViewModel.provideFactory(LocalContext.current)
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
        title = "Bank Book",
        currentRoute = Routes.BANKBOOK,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        HeroSheet(
            hero = {
                ReportHero(
                    // The last result's figure stays while it reloads, so nothing
                    // moves; above an error it is not this selection's balance.
                    figure = uiState.report
                        ?.takeIf { uiState.reportError == null }
                        ?.rows?.closingBalance(),
                    label = "Closing balance",
                    placeholder = kitRangeText(uiState.startDate, uiState.endDate),
                )
            },
        ) {
            // One lazy list: the filters (and the loading / empty / error
            // state) are the table's `above` slot, the rows compose on demand.
            BankBookTable(
                rows = if (uiState.showsTable) uiState.report?.rows.orEmpty() else emptyList(),
                showTable = uiState.showsTable,
                reloading = uiState.isReportLoading && uiState.report != null,
                navController = navController,
                onReload = viewModel::apply,
            ) {
                CompactFields {
                    FilterCard(
                        state = uiState,
                        onBranchSelected = viewModel::onBranchSelected,
                        onStartDate = viewModel::onStartDateSelected,
                        onEndDate = viewModel::onEndDateSelected,
                        onApply = viewModel::apply,
                    )
                }

                BankBookResults(state = uiState, onRetry = viewModel::apply)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Filter
// ---------------------------------------------------------------------------

@Composable
private fun FilterCard(
    state: BankBookUiState,
    onBranchSelected: (BranchOption) -> Unit,
    onStartDate: (SimpleDate) -> Unit,
    onEndDate: (SimpleDate) -> Unit,
    onApply: () -> Unit,
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenGutter, vertical = Spacing.md),
    ) {
        BranchDropdown(
            branches = state.branches,
            selected = state.selectedBranch,
            isLoading = state.isBranchesLoading,
            onSelected = onBranchSelected,
        )
        state.branchesError?.let {
            Spacer(Modifier.height(6.dp))
            Text(
                text = it,
                color = MaterialTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Spacer(Modifier.height(12.dp))
        DateRangeFields(state.startDate, state.endDate, onStartDate, onEndDate)

        Spacer(Modifier.height(16.dp))
        FilterActions(
            onApply = onApply,
            canApply = state.canApply,
            isLoading = state.isReportLoading,
        )
    }
}

// ---------------------------------------------------------------------------
// Results
// ---------------------------------------------------------------------------

/**
 * True once there are rows to draw; every other state is drawn by [BankBookResults].
 * A reload keeps the last rows up (the loader floats over them).
 */
private val BankBookUiState.showsTable: Boolean
    get() = reportError == null && report != null && !isEmptyResult

/** The first-load / error / empty states; draws nothing once the table shows. */
@Composable
private fun BankBookResults(state: BankBookUiState, onRetry: () -> Unit) {
    when {
        state.isReportLoading && state.report == null -> LoadingState()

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

        state.isEmptyResult -> CenterBox {
            Text(
                text = "No transactions found for this period.",
                color = MaterialTheme.appColors.textOnScreenMuted,
                textAlign = TextAlign.Center,
            )
        }

        else -> Unit // the rows: BankBookTable
    }
}

@Composable
private fun CenterBox(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}

// ---------------------------------------------------------------------------
// Table
// ---------------------------------------------------------------------------

private val COL_SL = 56.dp
private val COL_DATE = 96.dp
private val COL_VR = 100.dp
private val COL_DESC = 210.dp
private val COL_BANK = 150.dp
// Wide enough for a bold 9-digit amount with lakh grouping in Bangla digits.
private val COL_AMOUNT = 124.dp

// [summaryColor] inks the opening-balance and total rows, which draw on a pale
// secondaryContainer band where the body's on-teal ink washes out.
private fun bankBookColumns(
    summaryColor: Color,
    onOpenVoucher: (com.example.cashbookbd.ui.components.VoucherRef) -> Unit = {},
    actionColumn: BankBookActionColumn? = null,
) = listOf(
    ReportColumn<BankBookRow>("Sl. No.", ReportColWidth.Fixed(COL_SL), TextAlign.Center) { r, _ ->
        // The opening row's serial is 0 and the summary rows have none; both
        // read as a dash rather than a meaningless number.
        cellText(r.serial.ifBlank { "-" }, align = TextAlign.Center, bold = r.isSummary, color = r.summaryInk(summaryColor))
    },
    ReportColumn<BankBookRow>("Vr Date", ReportColWidth.Fixed(COL_DATE)) { r, _ ->
        cellText(r.date.ifBlank { "-" }, bold = r.isSummary, color = r.summaryInk(summaryColor))
    },
    // Tapping the number opens the voucher in a popup, as the web click does.
    ReportColumn<BankBookRow>("Vr No", ReportColWidth.Fixed(COL_VR)) { r, _ ->
        if (r.opensVoucher) {
            cellLink(r.voucherNo, maxLines = 1) { onOpenVoucher(com.example.cashbookbd.ui.components.VoucherRef(r.voucherNo, r.voucherId)) }
        } else {
            cellText(r.voucherNo.ifBlank { "-" }, bold = r.isSummary, color = r.summaryInk(summaryColor))
        }
    },
    ReportColumn<BankBookRow>("Description", ReportColWidth.Fixed(COL_DESC)) { r, _ ->
        ReportTableCell.Slot { DescriptionCell(row = r) }
    },
    ReportColumn<BankBookRow>("Transaction Bank", ReportColWidth.Fixed(COL_BANK)) { r, _ ->
        cellText(r.bank.ifBlank { "-" }, bold = r.isSummary, maxLines = 2, color = r.summaryInk(summaryColor))
    },
    ReportColumn<BankBookRow>("Received", ReportColWidth.Fixed(COL_AMOUNT), TextAlign.End) { r, _ ->
        cellText(amountOrDash(r.received), align = TextAlign.End, bold = r.isSummary, color = r.summaryInk(summaryColor))
    },
    ReportColumn<BankBookRow>("Payment", ReportColWidth.Fixed(COL_AMOUNT), TextAlign.End) { r, _ ->
        cellText(amountOrDash(r.payment), align = TextAlign.End, bold = r.isSummary, color = r.summaryInk(summaryColor))
    },
) + listOfNotNull(
    // The web ACTION column (BankBook.tsx:524-553): approve, remove approval
    // and Edit, each behind its own permission.
    actionColumn?.let { ac ->
        ReportColumn<BankBookRow>("Action", ReportColWidth.Fixed(VOUCHER_ACTION_COLUMN_WIDTH), TextAlign.Center) { r, _ ->
            if (r.isSummary || r.voucherNo.isBlank()) {
                ReportTableCell.Empty
            } else {
                ReportTableCell.Slot {
                    VoucherActionIcons(
                        row = VoucherActionRow(r.voucherId, r.voucherNo, r.isApproved, r.edit),
                        actions = ac.actions,
                        canEditVoucher = ac.canEditVoucher,
                        showEdit = ac.canEditVoucher && !r.isApproved,
                        onEdit = ac.onEdit,
                    )
                }
            }
        }
    },
)

/** The ACTION column's context, captured outside the render lambdas. */
private data class BankBookActionColumn(
    val actions: VoucherRowActions,
    val canEditVoucher: Boolean,
    val onEdit: (com.example.cashbookbd.navigation.VoucherEditRow) -> Unit,
)

/** A real voucher's number, not the opening/total rows or a blank, dash or opening line. */
private val BankBookRow.opensVoucher: Boolean
    get() = !isSummary && voucherNo.isNotBlank() && voucherNo.trim() != "-" &&
        !voucherNo.trim().equals("Opening", ignoreCase = true)

/** Summary rows take the band's on-colour; normal rows keep the default ink. */
private fun BankBookRow.summaryInk(summaryColor: Color): Color =
    if (isSummary) summaryColor else Color.Unspecified

/**
 * The name, plus the lines the backend packs around it: the second half of an
 * invoice's `nam`, the remarks, and the order number — each shown only when the
 * row actually carries it.
 */
@Composable
private fun DescriptionCell(row: BankBookRow) {
    // Normal rows draw on the teal backdrop, summary rows on the pale band; take
    // the matching on-colour so the title and the muted sub-lines both stay
    // readable. onSurfaceVariant is a card ink and washes out on the teal.
    val onScreen = if (row.isSummary) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onBackground
    }
    Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp)) {
        Text(
            text = row.title.ifBlank { "-" },
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (row.isSummary) AppFontWeight.Bold else AppFontWeight.Normal,
            color = onScreen,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (row.subtitle.isNotBlank()) {
            Text(
                text = row.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = onScreen.muted(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (row.remarks.isNotBlank()) {
            Text(
                text = row.remarks,
                style = MaterialTheme.typography.bodySmall,
                color = onScreen.muted(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (row.orderNumber.isNotBlank()) {
            Text(
                text = row.orderNumber,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BankBookTable(
    rows: List<BankBookRow>,
    showTable: Boolean,
    reloading: Boolean,
    navController: NavHostController,
    onReload: () -> Unit,
    above: @Composable () -> Unit,
) {
    // The web row actions: approve pair + Edit (BankBook.tsx:122-128).
    val actions = rememberVoucherRowActions(onChanged = onReload)
    val canEditVoucher = rememberHasAnyPermission(BOOK_EDIT_PERMISSIONS)
    val editor = com.example.cashbookbd.ui.components.rememberVoucherRowEditor(navController)
    val showActions = actions.anyAction || canEditVoucher
    // The opening balance and the three appended totals are the server's own
    // rows — never recomputed here — and are tinted so they read apart from the
    // transactions between them.
    val summaryBg = MaterialTheme.colorScheme.secondaryContainer
    val summaryInk = MaterialTheme.colorScheme.onSecondaryContainer
    var openVoucher by remember { mutableStateOf<com.example.cashbookbd.ui.components.VoucherRef?>(null) }
    val columns = remember(summaryInk, showActions, editor) {
        bankBookColumns(
            summaryInk,
            onOpenVoucher = { openVoucher = it },
            actionColumn = if (showActions) BankBookActionColumn(actions, canEditVoucher, editor.onEdit) else null,
        )
    }
    ReportTable(
        columns = columns,
        data = rows,
        rowBackground = { row, _ -> if (row.isSummary) summaryBg else null },
        noDataMessage = "No transactions found for this period.",
        above = above,
        showTable = showTable,
        reloading = reloading,
    )

    VoucherApprovalDialogs(actions)

    openVoucher?.let { voucher ->
        com.example.cashbookbd.ui.components.VoucherViewDialog(
            voucher = voucher,
            onDismiss = { openVoucher = null },
        )
    }
}

/**
 * The hero figure: the server's own Balance row, never recomputed. THE SIDE IS
 * THE SIGN — one of received / payment is zero, and a balance sitting under
 * Payment is an overdrawn account: negative.
 */
private fun List<BankBookRow>.closingBalance(): String? =
    lastOrNull { it.isTotal && it.title.equals("Balance", ignoreCase = true) }
        ?.let { AmountFormat.format(it.received - it.payment) }

/** Received/Payment cells read cleaner when zeros show as a dash. */
private fun amountOrDash(value: Double): String = AmountFormat.formatOrDash(value)
