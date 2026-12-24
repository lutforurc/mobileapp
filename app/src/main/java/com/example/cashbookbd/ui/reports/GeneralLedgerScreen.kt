package com.example.cashbookbd.ui.reports

import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.appColors
import androidx.compose.material3.HorizontalDivider
import com.example.cashbookbd.ui.components.HeroSheet
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.navigation.VoucherEditRow
import com.example.cashbookbd.ui.components.CompactFields
import com.example.cashbookbd.ui.components.FilterActions
import com.example.cashbookbd.ui.components.KpiTile
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.SearchableSelectDropdown
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.VoucherEditButton
import com.example.cashbookbd.ui.components.VoucherRowEditor
import com.example.cashbookbd.ui.components.rememberVoucherRowEditor
import com.example.cashbookbd.ui.reports.model.GeneralLedgerAccount
import com.example.cashbookbd.ui.reports.model.GeneralLedgerTableRow
import com.example.cashbookbd.ui.reports.model.generalLedgerBalanceText
import com.example.cashbookbd.ui.reports.model.generalLedgerTableRows
import com.example.cashbookbd.ui.theme.AppFontWeight
import kotlin.math.abs

/**
 * General Ledger (react 08ca7cf4): one Accounts Head, or all of them, with its
 * opening balance, every posted entry, and a running balance the server computed
 * in voucher-date order. The screen mirrors the web's summary boxes, one card per
 * Accounts Head, and its page-by-Accounts-Head pagination.
 */
@Composable
fun GeneralLedgerScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GeneralLedgerViewModel = viewModel(
        factory = GeneralLedgerViewModel.provideFactory(LocalContext.current)
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LogoutOnExpiry(state.sessionExpired, viewModel::onSessionExpiredHandled, onLogout)
    val editor = rememberVoucherRowEditor(navController)

    AuthenticatedShell(
        title = "General Ledger",
        currentRoute = Routes.REPORTS,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        // The table shows once a report with rows is in; every other state is
        // drawn in the list's `above` slot, under the filters. A reload keeps
        // the last report up (the loader floats over it).
        val showTable = state.error == null &&
            state.report != null && !state.isEmptyResult
        HeroSheet(
            hero = {
                // One Accounts Head has a closing balance; a page of them does not.
                // The last figure stays while it reloads, so nothing moves; above
                // an error the old report is not this selection's balance.
                val only = state.report
                    ?.takeIf { state.error == null }
                    ?.accounts?.singleOrNull()
                ReportHero(
                    figure = only?.let { generalLedgerBalanceText(it.closingBalance) },
                    label = "Closing balance",
                    placeholder = state.appliedRange ?: kitRangeText(state.startDate, state.endDate),
                )
            },
        ) {
            // One lazy list for the whole page: filters and summary above, every
            // Accounts Head's rows flattened into one table, pagination below.
            GeneralLedgerTable(
                accounts = if (showTable) state.report?.accounts.orEmpty() else emptyList(),
                showTable = showTable,
                reloading = state.isLoading && state.report != null,
                editor = editor,
                above = {
                    CompactFields {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BranchField(state.branch, viewModel::onBranch, label = "Branch")
                            androidx.compose.runtime.key(state.resetKey) {
                                SearchableSelectDropdown(
                                    selected = state.account,
                                    onSelected = viewModel::onAccount,
                                    search = viewModel::searchAccounts,
                                    label = "Accounts Head",
                                    placeholder = "All Accounts",
                                    emptyText = "No accounts head found",
                                    minSearchChars = 1,
                                )
                            }
                            if (state.account != null) {
                                LinkButton(
                                    text = "All Accounts",
                                    onClick = { viewModel.onAccount(null) },
                                )
                            }
                            DateRangeFields(state.startDate, state.endDate, viewModel::onStart, viewModel::onEnd)
                            FilterActions(
                                onApply = viewModel::apply,
                                onReset = viewModel::reset,
                                canApply = state.canApply,
                                isLoading = state.isLoading,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    when {
                        state.error != null -> ReportError(state.error!!, viewModel::apply)
                        state.isLoading && state.report == null -> ReportLoading()
                        state.report == null -> ReportNote(
                            "Select a branch, an Accounts Head (or All Accounts) and a date range, then tap Apply."
                        )
                        state.isEmptyResult -> ReportNote(
                            "No transactions found for ${state.appliedAccountsHead} in " +
                                "${state.appliedBranchName ?: "this branch"} for ${state.appliedRange ?: "this period"}."
                        )
                        else -> GeneralLedgerSummary(state)
                    }
                },
                below = { if (showTable) GeneralLedgerPaging(state, viewModel) },
            )
        }
    }
}

/** The totals tiles and the report's heading, above the table. */
@Composable
private fun GeneralLedgerSummary(state: GeneralLedgerUiState) {
    val report = state.report ?: return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.field),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KpiTile("Total Debit", AmountFormat.format(report.totals.debit), Modifier.weight(1f))
            KpiTile("Total Credit", AmountFormat.format(report.totals.credit), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KpiTile("Closing Debit", AmountFormat.format(report.totals.closingDebit), Modifier.weight(1f))
            KpiTile("Closing Credit", AmountFormat.format(report.totals.closingCredit), Modifier.weight(1f))
        }

        Text(
            text = "${state.appliedAccountsHead} · ${state.appliedBranchName ?: report.branchName}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = AppFontWeight.SemiBold,
        )
        Text(
            text = state.appliedRange.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The page-by-Accounts-Head pagination and the basis note, under the table. */
@Composable
private fun GeneralLedgerPaging(state: GeneralLedgerUiState, viewModel: GeneralLedgerViewModel) {
    val report = state.report ?: return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.field),
    ) {
        if (report.pagination.totalAccounts > 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${report.pagination.totalAccounts} Accounts Head" +
                        (if (report.pagination.totalAccounts == 1) "" else "s") +
                        " · page ${report.pagination.page} of ${report.pagination.lastPage}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton(
                        text = "Previous",
                        onClick = viewModel::previousPage,
                        enabled = state.canGoBack,
                        compact = true,
                    )
                    SecondaryButton(
                        text = "Next",
                        onClick = viewModel::nextPage,
                        enabled = state.canGoForward,
                        compact = true,
                    )
                }
            }
        }

        Text(
            text = "Basis: posted vouchers only, with year-closing entries excluded — the same posted " +
                "ledger Trial Balance Details prints. Opening is the balance before the start date, and " +
                "the closing balance is the two together. Totals cover the full filtered set, not only " +
                "this page.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
    }
}

/**
 * One line of the page's single table. Every Accounts Head used to be its own
 * (fully composed) table; flattened, a page of thousands of entries composes
 * only the lines on screen. A line is the head's title band ([row] and [total]
 * both null), one of its entries ([row]), or one of its two closing lines
 * ([total] = the label).
 */
private class GlLine(
    val account: GeneralLedgerAccount,
    val row: GeneralLedgerTableRow? = null,
    val total: String? = null,
) {
    val isTitle: Boolean get() = row == null && total == null
    val key: String
        get() = when {
            row != null -> row.key
            total != null -> "$total-${account.coa4Id}"
            else -> "head-${account.coa4Id}"
        }
}

private const val GL_TOTAL = "Total"
private const val GL_CLOSING = "Closing Balance"

private fun glLines(accounts: List<GeneralLedgerAccount>): List<GlLine> = buildList {
    accounts.forEach { account ->
        add(GlLine(account))
        generalLedgerTableRows(account).forEach { add(GlLine(account, row = it)) }
        add(GlLine(account, total = GL_TOTAL))
        add(GlLine(account, total = GL_CLOSING))
    }
}

// Wide enough for a bold 9-digit amount with lakh grouping in Bangla digits
// (99,99,99,999.00); the balance also carries its " Dr" / " Cr" side.
private val GL_COL_AMOUNT = 124.dp
private val GL_COL_BALANCE = 152.dp

@Composable
private fun GeneralLedgerTable(
    accounts: List<GeneralLedgerAccount>,
    showTable: Boolean,
    reloading: Boolean,
    editor: VoucherRowEditor,
    above: @Composable () -> Unit,
    below: @Composable () -> Unit,
) {
    val lines = remember(accounts) { glLines(accounts) }
    // The web's Voucher column opens the voucher; the pencil appears only for
    // the kinds this user may edit, exactly like every other report's ACTION cell.
    val editable = remember(lines, editor) {
        lines.any { line -> line.row?.editRow()?.let(editor.canEdit) == true }
    }
    val openingBg = MaterialTheme.colorScheme.surfaceVariant
    val titleBg = MaterialTheme.colorScheme.surface
    val totalBg = MaterialTheme.colorScheme.secondaryContainer
    val totalInk = MaterialTheme.colorScheme.onSecondaryContainer

    val columns = remember(editable, editor, totalInk) {
        buildList<ReportColumn<GlLine>> {
            add(ReportColumn<GlLine>("Date", ReportColWidth.Fixed(84.dp)) { line, _ ->
                cellText(line.row?.dateText.orEmpty())
            })
            add(ReportColumn<GlLine>("Voucher", ReportColWidth.Fixed(104.dp)) { line, _ ->
                cellText(line.row?.voucherNo.orEmpty())
            })
            add(ReportColumn<GlLine>("Narration", ReportColWidth.Fixed(170.dp)) { line, _ ->
                val row = line.row
                if (row != null) {
                    cellText(row.narration, maxLines = 2)
                } else {
                    cellText(line.total.orEmpty(), TextAlign.End, bold = true, color = totalInk)
                }
            })
            add(ReportColumn<GlLine>("Debit", ReportColWidth.Fixed(GL_COL_AMOUNT), TextAlign.End) { line, _ ->
                val row = line.row
                when {
                    row != null -> cellText(if (row.debit != 0.0) AmountFormat.format(row.debit) else "-")
                    line.total == GL_TOTAL ->
                        cellText(AmountFormat.formatOrDash(abs(line.account.debit)), bold = true, color = totalInk)
                    else -> ReportTableCell.Empty
                }
            })
            add(ReportColumn<GlLine>("Credit", ReportColWidth.Fixed(GL_COL_AMOUNT), TextAlign.End) { line, _ ->
                val row = line.row
                when {
                    row != null -> cellText(if (row.credit != 0.0) AmountFormat.format(row.credit) else "-")
                    line.total == GL_TOTAL ->
                        cellText(AmountFormat.formatOrDash(abs(line.account.credit)), bold = true, color = totalInk)
                    else -> ReportTableCell.Empty
                }
            })
            add(ReportColumn<GlLine>("Balance", ReportColWidth.Fixed(GL_COL_BALANCE), TextAlign.End) { line, _ ->
                val row = line.row
                if (row != null) {
                    cellText(generalLedgerBalanceText(row.balance, row.balanceType))
                } else {
                    cellText(generalLedgerBalanceText(line.account.closingBalance), bold = true, color = totalInk)
                }
            })
            if (editable) {
                add(ReportColumn<GlLine>("Edit", ReportColWidth.Fixed(56.dp), TextAlign.Center) { line, _ ->
                    val target = line.row?.editRow()
                    if (target != null && editor.canEdit(target)) {
                        ReportTableCell.Slot { VoucherEditButton(target, editor) }
                    } else {
                        ReportTableCell.Empty
                    }
                })
            }
        }
    }

    ReportTable(
        columns = columns,
        data = lines,
        rowBackground = { line, _ ->
            when {
                line.isTitle -> titleBg
                line.total != null -> totalBg
                line.row?.isOpening == true -> openingBg
                else -> null
            }
        },
        bandRow = { line, _ ->
            if (line.isTitle) {
                val band: @Composable () -> Unit = { AccountTitle(line.account) }
                band
            } else {
                null
            }
        },
        rowKey = { line, _ -> line.key },
        above = above,
        below = below,
        showTable = showTable,
        reloading = reloading,
    )
}

/** An Accounts Head's title band: its name, group trail and closing balance. */
@Composable
private fun AccountTitle(account: GeneralLedgerAccount) {
    Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)) {
        Text(
            text = account.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = AppFontWeight.Bold,
        )
        val trail = listOfNotNull(
            account.groupTrail.takeIf { it.isNotBlank() },
            account.codeLabel.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
        if (trail.isNotBlank()) {
            Text(
                text = trail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = "Closing: ${generalLedgerBalanceText(account.closingBalance)}",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = AppFontWeight.SemiBold,
        )
    }
}

/** The report-row facts the shared voucher editor reads, or null for a non-row. */
private fun GeneralLedgerTableRow.editRow(): VoucherEditRow? {
    if (isOpening || voucherNo.isBlank() || voucherNo == "-") return null
    return VoucherEditRow(
        vrNo = voucherNo,
        isBankVoucher = isBankVoucher,
        isApproved = isApproved,
        invoiceWorkflow = invoiceWorkflow,
    )
}
