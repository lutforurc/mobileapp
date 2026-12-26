package com.example.cashbookbd.ui.reports

import com.example.cashbookbd.ui.components.HeroSheet
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import com.example.cashbookbd.ui.components.BranchDropdown
import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.muted
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.showDatePicker
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.example.cashbookbd.ui.components.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.cashbookbd.ui.components.HighlightedText
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.highlightBorderColor
import com.example.cashbookbd.ui.components.rememberHighlightRules
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.navigation.VoucherEditRow
import com.example.cashbookbd.report.HighlightRule
import com.example.cashbookbd.report.matchHighlightRule
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.components.SearchableLedgerDropdown
import com.example.cashbookbd.ui.reports.model.BranchOption
import com.example.cashbookbd.ui.reports.model.LedgerStatement
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.VoucherAttachment
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.VoucherAttachmentsCell
import com.example.cashbookbd.ui.components.VoucherImageViewerDialog
import com.example.cashbookbd.ui.components.openVoucherAttachment

@Composable
fun LedgerScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    /** A preselected account (the deep link behind an opening-balance voucher). */
    initialAccountId: String = "",
    initialAccountName: String = "",
    viewModel: LedgerViewModel = viewModel(
        factory = LedgerViewModel.provideFactory(LocalContext.current)
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Arrived from somewhere that already knows which account to look at — the
    // report runs itself once the branch list is in, as on the web.
    LaunchedEffect(initialAccountId) {
        if (initialAccountId.isNotBlank()) {
            viewModel.presetLedger(initialAccountId, initialAccountName)
        }
    }

    LaunchedEffect(uiState.sessionExpired) {
        if (uiState.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    val editor = com.example.cashbookbd.ui.components.rememberVoucherRowEditor(navController)

    AuthenticatedShell(
        title = "Ledger",
        currentRoute = Routes.LEDGER,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        HeroSheet(
            hero = {
                // The last figure stays while it reloads, so nothing moves; above
                // an error the old statement is not this selection's balance.
                val statement = uiState.statement
                    ?.takeIf { uiState.reportError == null }
                ReportHero(
                    figure = statement?.let { AmountFormat.format(kotlin.math.abs(it.balance)) },
                    label = ledgerBalanceLabel(statement?.balance ?: 0.0),
                    placeholder = kitRangeText(uiState.startDate, uiState.endDate),
                )
            },
        ) {
            // One lazy list: the filters (and the loading / empty / error
            // state) are the table's `above` slot, the rows compose on demand.
            LedgerTable(
                statement = uiState.statement.takeIf { uiState.showsTable },
                showBranchNames = uiState.appliedAllBranches,
                reloading = uiState.isReportLoading && uiState.statement != null,
                editor = editor,
                descending = uiState.descending,
                onReload = viewModel::apply,
            ) {
                CompactFields {
                    LedgerFilterForm(
                        state = uiState,
                        onBranchSelected = viewModel::onBranchSelected,
                        searchLedgers = viewModel::searchLedgers,
                        onLedgerSelected = viewModel::onLedgerSelected,
                        onStartDate = viewModel::onStartDateSelected,
                        onEndDate = viewModel::onEndDateSelected,
                        onApply = viewModel::apply,
                        onDescendingChanged = viewModel::onDescendingChanged,
                    )
                }

                LedgerResults(state = uiState, onRetry = viewModel::apply)
            }
        }
    }
}

@Composable
private fun LedgerFilterForm(
    state: LedgerUiState,
    onBranchSelected: (BranchOption) -> Unit,
    searchLedgers: suspend (String) -> Resource<List<LedgerDropdownItem>>,
    onLedgerSelected: (LedgerDropdownItem) -> Unit,
    onStartDate: (SimpleDate) -> Unit,
    onEndDate: (SimpleDate) -> Unit,
    onApply: () -> Unit,
    onDescendingChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenGutter, vertical = Spacing.md),
    ) {
        // The layout switch (web Ledger.tsx:838-844, beside the heading there):
        // newest voucher first. Only the layout changes; nothing is re-asked.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onDescendingChanged(!state.descending) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
        ) {
            Text(
                text = "Descending",
                color = MaterialTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.width(8.dp))
            androidx.compose.material3.Switch(
                checked = state.descending,
                onCheckedChange = onDescendingChanged,
            )
        }
        Spacer(Modifier.height(8.dp))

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

        SearchableLedgerDropdown(
            selectedLedger = state.selectedLedger,
            onLedgerSelected = onLedgerSelected,
            searchLedgers = searchLedgers,
            modifier = Modifier.fillMaxWidth(),
        )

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

/** A read-only text field whose taps are forwarded to [onClick]. */
// ---------------------------------------------------------------------------
// Results (ledger statement from /reports/api-ledger)
// ---------------------------------------------------------------------------

/**
 * True once there is a statement to draw; every other state is drawn by [LedgerResults].
 * A reload keeps the last statement up (the loader floats over it).
 */
private val LedgerUiState.showsTable: Boolean
    get() = reportError == null && statement != null

/** The first-load / error / empty states; draws nothing once the table shows. */
@Composable
private fun LedgerResults(state: LedgerUiState, onRetry: () -> Unit) {
    when {
        state.isReportLoading && state.statement == null -> LoadingState()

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

        state.statement == null -> CenterBox {
            Text(
                text = "Choose a branch and ledger, pick a date range, then tap Apply.",
                color = MaterialTheme.appColors.textOnScreenMuted,
                textAlign = TextAlign.Center,
            )
        }

        else -> Unit // the rows: LedgerTable
    }
}

// Columns for the horizontally-scrollable ledger table.
// Order: SL. NO | VR DATE | VR NO | DESCRIPTION | DEBIT | CREDIT | BALANCE
private val COL_SL = 56.dp
private val COL_DATE = 96.dp
private val COL_VR = 116.dp
private val COL_DESCRIPTION = 220.dp
// Wide enough for a bold 9-digit amount with lakh grouping in Bangla digits
// (99,99,99,999.00); the running balance gets room for a minus sign too.
private val COL_DEBIT = 124.dp
private val COL_CREDIT = 124.dp
private val COL_BALANCE = 136.dp

/** The trailing thumbnail column's context, captured outside the render lambdas. */
private data class LedgerVoucherColumn(
    val isLocalEnv: Boolean,
    val onOpen: (VoucherAttachment) -> Unit,
)

// [summaryColor] inks the opening-balance / summary rows, which draw on a pale
// secondaryContainer band where the body's on-teal ink washes out.
private fun ledgerColumns(
    rules: List<HighlightRule>,
    summaryColor: Color,
    voucherColumn: LedgerVoucherColumn? = null,
    showBranchNames: Boolean = false,
    editor: com.example.cashbookbd.ui.components.VoucherRowEditor? = null,
    actions: VoucherRowActions? = null,
    onOpenVoucher: (com.example.cashbookbd.ui.components.VoucherRef) -> Unit = {},
) = listOf(
    ReportColumn<LedgerDisplayRow>("#", ReportColWidth.Fixed(COL_SL), TextAlign.Center) { r, _ ->
        cellText(r.sl, bold = r.isSummary, align = TextAlign.Center, color = r.summaryInk(summaryColor))
    },
    ReportColumn<LedgerDisplayRow>("VR DATE", ReportColWidth.Fixed(COL_DATE)) { r, _ ->
        cellText(r.date, bold = r.isSummary, color = r.summaryInk(summaryColor))
    },
    // Tapping the number opens the voucher in a popup, as the web click does.
    ReportColumn<LedgerDisplayRow>("VR NO", ReportColWidth.Fixed(COL_VR)) { r, _ ->
        if (r.isSummary || r.voucherNo.isBlank()) {
            cellText(r.voucherNo, bold = r.isSummary, color = r.summaryInk(summaryColor))
        } else {
            cellLink(r.voucherNo, maxLines = 1) { onOpenVoucher(com.example.cashbookbd.ui.components.VoucherRef(r.voucherNo, r.voucherId)) }
        }
    },
    ReportColumn<LedgerDisplayRow>("DESCRIPTION", ReportColWidth.Fixed(COL_DESCRIPTION)) { r, _ ->
        val branchLine = showBranchNames && r.branchName.isNotBlank()
        if (r.remarks.isBlank() && !branchLine) {
            cellText(r.description, bold = r.isSummary, maxLines = 2, color = r.summaryInk(summaryColor))
        } else {
            ReportTableCell.Slot {
                LedgerDescriptionCell(
                    row = r,
                    rule = matchHighlightRule(r.remarks, rules),
                    showBranchName = branchLine,
                )
            }
        }
    },
    ReportColumn<LedgerDisplayRow>("DEBIT", ReportColWidth.Fixed(COL_DEBIT), TextAlign.End) { r, _ ->
        cellText(r.debit, align = TextAlign.End, bold = r.isSummary, color = r.summaryInk(summaryColor))
    },
    ReportColumn<LedgerDisplayRow>("CREDIT", ReportColWidth.Fixed(COL_CREDIT), TextAlign.End) { r, _ ->
        cellText(r.credit, align = TextAlign.End, bold = r.isSummary, color = r.summaryInk(summaryColor))
    },
    ReportColumn<LedgerDisplayRow>("BALANCE", ReportColWidth.Fixed(COL_BALANCE), TextAlign.End) { r, _ ->
        cellText(r.balance, align = TextAlign.End, bold = r.isSummary, color = r.summaryInk(summaryColor))
    },
) + listOfNotNull(
    voucherColumn?.let { vc ->
        ReportColumn<LedgerDisplayRow>("VOUCHER", ReportColWidth.Fixed(96.dp), TextAlign.Center) { r, _ ->
            if (r.attachments.isEmpty()) {
                ReportTableCell.Empty
            } else {
                ReportTableCell.Slot {
                    VoucherAttachmentsCell(
                        attachments = r.attachments,
                        isLocalEnv = vc.isLocalEnv,
                        onOpen = vc.onOpen,
                    )
                }
            }
        }
    },
    // The web ACTION column (Ledger.tsx:578-610): approve, remove approval and
    // Edit. An approved voucher, a kind with no update endpoint, or a kind the
    // user may not edit gets no pencil (web canShowEditAction).
    if (editor == null && actions == null) null else
        ReportColumn<LedgerDisplayRow>("ACTION", ReportColWidth.Fixed(VOUCHER_ACTION_COLUMN_WIDTH), TextAlign.Center) { r, _ ->
            val edit = r.edit
            if (r.isSummary || r.voucherNo.isBlank()) {
                ReportTableCell.Empty
            } else if (actions == null) {
                val row = edit?.takeIf { editor != null && editor.canEdit(it) }
                if (row == null || editor == null) {
                    ReportTableCell.Empty
                } else {
                    ReportTableCell.Slot { com.example.cashbookbd.ui.components.VoucherEditButton(row, editor) }
                }
            } else {
                // The row's own edit right, approval aside (web mayEditRow).
                val mayEdit = edit != null && editor != null && editor.canEdit(edit.copy(isApproved = false))
                ReportTableCell.Slot {
                    VoucherActionIcons(
                        row = VoucherActionRow(r.voucherId, r.voucherNo, r.isApproved, edit),
                        actions = actions,
                        canEditVoucher = mayEdit,
                        showEdit = mayEdit && !r.isApproved,
                        onEdit = { editor?.onEdit?.invoke(it) },
                    )
                }
            }
        },
)

/** Summary rows take the band's on-colour; normal rows keep the default ink. */
private fun LedgerDisplayRow.summaryInk(summaryColor: Color): Color =
    if (isSummary) summaryColor else Color.Unspecified

/**
 * Description plus the voucher's free-text remarks beneath it (as on the web
 * report), the remarks boxed in a highlight rule's colour when one matches.
 * When the remarks ARE the description (blank `name`), the single line is boxed.
 * In All Branch mode the row's branch name is shown as a final line, mirroring
 * the web's per-row branch tag.
 */
@Composable
private fun LedgerDescriptionCell(
    row: LedgerDisplayRow,
    rule: HighlightRule?,
    showBranchName: Boolean = false,
) {
    val remarksOnly = row.description == row.remarks
    // Normal rows draw on the screen backdrop (light on-teal ink); summary rows
    // draw on the pale secondaryContainer band and need its dark on-colour, or
    // the on-teal ink washes out. onSurfaceVariant is unreadable on the teal.
    val onScreen = if (row.isSummary) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onBackground
    }
    Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp)) {
        if (!remarksOnly && row.description.isNotBlank()) {
            Text(
                text = row.description,
                style = MaterialTheme.typography.bodySmall,
                color = onScreen,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
        }
        if (row.remarks.isNotBlank()) {
            HighlightedText(
                text = row.remarks,
                borderColor = highlightBorderColor(rule),
                color = if (remarksOnly) onScreen else onScreen.muted(),
                maxLines = 2,
            )
        }
        if (showBranchName && row.branchName.isNotBlank()) {
            Text(
                text = row.branchName,
                style = MaterialTheme.typography.bodySmall,
                color = onScreen.muted(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** One rendered line of the report (the opening-balance line, or a transaction). */
private data class LedgerDisplayRow(
    val sl: String,
    val date: String,
    val voucherNo: String,
    val description: String,
    val remarks: String,
    val debit: String,
    val credit: String,
    /** The running Balance column; footer-style rows show "-". */
    val balance: String,
    val isSummary: Boolean,
    /** The voucher's branch — a final description line in All Branch mode. */
    val branchName: String = "",
    /** The voucher's attachments — the flag-gated VOUCHER column. */
    val attachments: List<VoucherAttachment> = emptyList(),
    /** The facts the ACTION column's Edit reads; null on the opening line. */
    val edit: VoucherEditRow? = null,
    /** main_trx_master id the approve pair keys on; 0 on the opening/summary lines. */
    val voucherId: Long = 0L,
    val isApproved: Boolean = false,
)

/**
 * Opening line first (netted, as on the web: only one side non-zero, the
 * Balance cell seeded from it), then the transaction rows numbered from 1 with
 * their cumulative running balance.
 *
 * [descending] (web generateTableData): the vouchers newest first, numbered in
 * the order shown, Opening left at the very end. The running balance stays the
 * balance after each voucher, walked oldest first.
 */
private fun LedgerStatement.toDisplayRows(descending: Boolean = false): List<LedgerDisplayRow> {
    val list = ArrayList<LedgerDisplayRow>(rows.size + 1)
    val opening = LedgerDisplayRow(
        sl = "-",
        date = "",
        voucherNo = "",
        description = "Opening",
        remarks = "",
        debit = amountOrDash(openingNetDebit),
        credit = amountOrDash(openingNetCredit),
        balance = amountOrDash(openingRunning),
        isSummary = true,
    )
    if (!descending) list += opening
    val shown = if (descending) rows.asReversed() else rows
    shown.forEachIndexed { index, r ->
        list += LedgerDisplayRow(
            sl = (index + 1).toString(),
            date = formatVrDate(r.date),
            voucherNo = r.voucherNo,
            description = r.description,
            remarks = r.remarks,
            debit = amountOrDash(r.debit),
            credit = amountOrDash(r.credit),
            balance = amountOrDash(r.runningBalance),
            isSummary = false,
            branchName = r.branchName,
            attachments = r.attachments,
            edit = r.edit,
            voucherId = r.voucherId,
            isApproved = r.isApproved,
        )
    }
    if (descending) list += opening
    return list
}

/**
 * Descending's head: the three summary lines stood on their head with the
 * rest — Balance first, then Total, then Range Total — above the vouchers
 * (web generateTableData:199-201). Ascending keeps them in the footer.
 */
private fun LedgerStatement.descendingSummaryRows(): List<LedgerDisplayRow> {
    val net = balance
    fun line(label: String, debit: Double, credit: Double) = LedgerDisplayRow(
        sl = "",
        date = "",
        voucherNo = "",
        description = label,
        remarks = "",
        debit = amountOrDash(debit),
        credit = amountOrDash(credit),
        balance = "-",
        isSummary = true,
    )
    return listOf(
        line(ledgerBalanceLabel(net), if (net > 0.0) net else 0.0, if (net < 0.0) -net else 0.0),
        line("Total", totalDebit, totalCredit),
        line("Range Total", rangeDebit, rangeCredit),
    )
}

/** [statement] is null until a report is in: only [above] (filters + state) is drawn then. */
@Composable
private fun LedgerTable(
    statement: LedgerStatement?,
    showBranchNames: Boolean,
    reloading: Boolean,
    editor: com.example.cashbookbd.ui.components.VoucherRowEditor,
    descending: Boolean,
    onReload: () -> Unit,
    above: @Composable () -> Unit,
) {
    val rules = rememberHighlightRules()
    // The web approve pair (Ledger.tsx:144-145): cashbook.approved / remove.approval.
    val actions = rememberVoucherRowActions(onChanged = onReload)
    val summaryBg = MaterialTheme.colorScheme.secondaryContainer
    val summaryInk = MaterialTheme.colorScheme.onSecondaryContainer

    // The voucher-image column, behind the same branch switch as the web.
    val context = LocalContext.current
    val settings = remember { ServiceLocator.provideSessionManager(context).state.value.settings }
    val showVouchers = settings?.showVoucherImage == true &&
        statement?.rows?.any { it.attachments.isNotEmpty() } == true
    val isLocalEnv = settings?.isLocalEnv == true
    var viewing by remember { mutableStateOf<VoucherAttachment?>(null) }
    var openVoucher by remember { mutableStateOf<com.example.cashbookbd.ui.components.VoucherRef?>(null) }

    // The column shows only when some row can actually be edited.
    val showEdit = statement?.rows?.any { r -> r.edit?.let(editor.canEdit) == true } == true
    val showApproval = actions.anyAction && statement?.rows?.any { it.voucherId > 0 } == true
    val columns = remember(rules, summaryInk, showVouchers, isLocalEnv, showBranchNames, showEdit, showApproval, editor) {
        ledgerColumns(
            rules = rules,
            summaryColor = summaryInk,
            voucherColumn = if (showVouchers) {
                LedgerVoucherColumn(isLocalEnv = isLocalEnv) { attachment ->
                    if (attachment.isImage) {
                        viewing = attachment
                    } else {
                        openVoucherAttachment(context, attachment, isLocalEnv)
                    }
                }
            } else {
                null
            },
            showBranchNames = showBranchNames,
            // With the approve pair on, Edit rides in the same cell (and the
            // lock shows on an approved row the user could otherwise edit).
            editor = if (showEdit || showApproval) editor else null,
            actions = if (showApproval) actions else null,
            onOpenVoucher = { openVoucher = it },
        )
    }
    val displayRows = remember(statement, descending) {
        statement?.let { s ->
            if (descending) s.descendingSummaryRows() + s.toDisplayRows(descending = true) else s.toDisplayRows()
        }.orEmpty()
    }
    // Descending carries its summaries on top, so the foot stays empty.
    val footerRows = remember(statement, descending) {
        if (descending) emptyList() else statement?.let(::ledgerFooterRows).orEmpty()
    }
    ReportTable(
        columns = columns,
        data = displayRows,
        footerRows = footerRows,
        // The Opening Balance line is styled like the summary rows.
        rowBackground = { row, _ -> if (row.isSummary) summaryBg else null },
        above = above,
        showTable = statement != null,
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

/** The web's getLedgerRowName: the label follows the side the balance is on. */
private fun ledgerBalanceLabel(balance: Double): String = when {
    balance > 0.0 -> "Balance Receivable"
    balance < 0.0 -> "Balance Payable"
    else -> "Balance"
}

/** Range Total, Total, and the net Balance line — each label sits under DESCRIPTION. */
private fun ledgerFooterRows(statement: LedgerStatement): List<List<ReportFooterCell>> {
    val balance = statement.balance
    val balanceLabel = ledgerBalanceLabel(balance)
    return listOf(
        ledgerFooterRow("Range Total", statement.rangeDebit, statement.rangeCredit),
        ledgerFooterRow("Total", statement.totalDebit, statement.totalCredit),
        ledgerFooterRow(
            balanceLabel,
            // Net balance sits on its side: receivable => debit, payable => credit.
            if (balance > 0.0) balance else 0.0,
            if (balance < 0.0) -balance else 0.0,
        ),
    )
}

private fun ledgerFooterRow(label: String, debit: Double, credit: Double): List<ReportFooterCell> =
    listOf(
        // Blank SL / VR DATE / VR NO under one span; the label sits under DESCRIPTION.
        ReportFooterCell(ReportTableCell.Empty, colSpan = 3),
        ReportFooterCell(cellText(label, bold = true)),
        ReportFooterCell(cellText(amountOrDash(debit), align = TextAlign.End, bold = true)),
        ReportFooterCell(cellText(amountOrDash(credit), align = TextAlign.End, bold = true)),
        // Footer rows carry no running balance — a "-" under BALANCE, as on the web.
        ReportFooterCell(cellText("-", align = TextAlign.End, bold = true)),
    )

/** Debit/Credit cells show "-" for zero/empty, else the branch-formatted amount. */
private fun amountOrDash(value: Double): String = AmountFormat.formatOrDash(value)

/** The API sends `vr_date` as yyyy-MM-dd; the report shows dd/MM/yyyy. */
private fun formatVrDate(raw: String): String {
    val m = Regex("""^(\d{4})-(\d{2})-(\d{2})""").find(raw) ?: return raw
    val (year, month, day) = m.destructured
    return "$day/$month/$year"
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
