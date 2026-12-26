package com.example.cashbookbd.ui.reports

import com.example.cashbookbd.ui.components.HeroSheet
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import com.example.cashbookbd.ui.components.BranchDropdown
import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.muted
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.AppFontWeight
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
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.report.HighlightRule
import com.example.cashbookbd.report.matchHighlightRule
import com.example.cashbookbd.ui.reports.model.BranchOption
import com.example.cashbookbd.ui.reports.model.CashBookRow
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.VoucherAttachment
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.VoucherAttachmentsCell
import com.example.cashbookbd.ui.components.VoucherImageViewerDialog
import com.example.cashbookbd.ui.components.openVoucherAttachment

@Composable
fun CashBookScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CashBookViewModel = viewModel(
        factory = CashBookViewModel.provideFactory(LocalContext.current)
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Expired/rejected token -> clear session and return to login.
    LaunchedEffect(uiState.sessionExpired) {
        if (uiState.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    AuthenticatedShell(
        title = "Cash Book",
        currentRoute = Routes.CASHBOOK,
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
            CashBookTable(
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

                CashBookResults(state = uiState, onRetry = viewModel::apply)
            }
        }
    }
}

@Composable
private fun FilterCard(
    state: CashBookUiState,
    onBranchSelected: (BranchOption) -> Unit,
    onStartDate: (SimpleDate) -> Unit,
    onEndDate: (SimpleDate) -> Unit,
    onApply: () -> Unit,
) {
    val context = LocalContext.current

    // No card background — the form sits directly on the screen. Tight vertical
    // padding keeps the gap above the branch field and below the Apply button small.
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
            Text(it, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodySmall)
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

/**
 * A read-only text field for the filter form. It's not directly editable — a
 * transparent overlay forwards taps to [onClick] (dropdown / date picker).
 */
// ---------------------------------------------------------------------------
// Results
// ---------------------------------------------------------------------------

/**
 * True once there are rows to draw; every other state is drawn by [CashBookResults].
 * A reload keeps the last rows up (the loader floats over them).
 */
private val CashBookUiState.showsTable: Boolean
    get() = reportError == null && report != null && !isEmptyResult

/** The first-load / error / empty states; draws nothing once the table shows. */
@Composable
private fun CashBookResults(state: CashBookUiState, onRetry: () -> Unit) {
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

        else -> Unit // the rows: CashBookTable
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

/** The trailing thumbnail column's context, captured outside the render lambdas. */
private data class CashBookVoucherColumn(
    val isLocalEnv: Boolean,
    val onOpen: (VoucherAttachment) -> Unit,
)

/** Wide enough for a bold 9-digit amount with lakh grouping in Bangla digits (99,99,99,999.00). */
private val COL_AMOUNT = 124.dp

// Columns for the horizontally-scrollable table.
// Order: Date | VR No | Description | Received (credit) | Payment (debit)
// [+ Voucher thumbnails while the branch's show_voucher_image switch is on]
//
// [summaryColor] is the ink for the total/balance rows, which draw on a pale
// secondaryContainer band — the body's on-teal ink washes out there, so summary
// cells take the band's own on-colour (normal rows keep the backdrop default).
private fun cashBookColumns(
    rules: List<HighlightRule>,
    summaryColor: Color,
    voucherColumn: CashBookVoucherColumn? = null,
    actionColumn: CashBookActionColumn? = null,
    onOpenVoucher: (com.example.cashbookbd.ui.components.VoucherRef) -> Unit = {},
) = listOf(
    ReportColumn<CashBookRow>("Date", ReportColWidth.Fixed(96.dp)) { r, _ ->
        cellText(r.date, bold = r.isSummary, color = r.summaryInk(summaryColor))
    },
    // Tapping the number opens the voucher in a popup, as the web click does.
    ReportColumn<CashBookRow>("VR No", ReportColWidth.Fixed(100.dp)) { r, _ ->
        if (r.opensVoucher) {
            cellLink(r.voucherNo, maxLines = 1) { onOpenVoucher(com.example.cashbookbd.ui.components.VoucherRef(r.voucherNo, r.voucherId)) }
        } else {
            cellText(r.voucherNo, bold = r.isSummary, color = r.summaryInk(summaryColor))
        }
    },
    ReportColumn<CashBookRow>("Description", ReportColWidth.Fixed(210.dp)) { r, _ ->
        if (r.remarks.isBlank()) {
            cellText(r.particulars, bold = r.isSummary, maxLines = 2, color = r.summaryInk(summaryColor))
        } else {
            ReportTableCell.Slot {
                CashBookDescriptionCell(row = r, rule = matchHighlightRule(r.remarks, rules))
            }
        }
    },
    ReportColumn<CashBookRow>("Received", ReportColWidth.Fixed(COL_AMOUNT), TextAlign.End) { r, _ ->
        cellText(amountOrDash(r.credit), align = TextAlign.End, bold = r.isSummary, color = r.summaryInk(summaryColor))
    },
    ReportColumn<CashBookRow>("Payment", ReportColWidth.Fixed(COL_AMOUNT), TextAlign.End) { r, _ ->
        cellText(amountOrDash(r.debit), align = TextAlign.End, bold = r.isSummary, color = r.summaryInk(summaryColor))
    },
) + listOfNotNull(
    voucherColumn?.let { vc ->
        ReportColumn<CashBookRow>("Voucher", ReportColWidth.Fixed(96.dp), TextAlign.Center) { r, _ ->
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
    // The web ACTION column (CashBook.tsx:566-592): approve, remove approval
    // and Edit, each behind its own permission.
    actionColumn?.let { ac ->
        ReportColumn<CashBookRow>("Action", ReportColWidth.Fixed(VOUCHER_ACTION_COLUMN_WIDTH), TextAlign.Center) { r, _ ->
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
private data class CashBookActionColumn(
    val actions: VoucherRowActions,
    val canEditVoucher: Boolean,
    val onEdit: (com.example.cashbookbd.navigation.VoucherEditRow) -> Unit,
)

/** A real voucher's number, not a total/balance row or a blank, dash or opening line. */
private val CashBookRow.opensVoucher: Boolean
    get() = !isSummary && voucherNo.isNotBlank() && voucherNo.trim() != "-" &&
        !voucherNo.trim().equals("Opening", ignoreCase = true)

/** Summary rows take the band's on-colour; normal rows keep the default ink. */
private fun CashBookRow.summaryInk(summaryColor: Color): Color =
    if (isSummary) summaryColor else Color.Unspecified

/**
 * Description plus the voucher's free-text remarks beneath it (as on the web
 * report), the remarks boxed in a highlight rule's colour when one matches.
 */
@Composable
private fun CashBookDescriptionCell(row: CashBookRow, rule: HighlightRule?) {
    // Normal rows draw on the screen backdrop (light on-teal ink); summary rows
    // draw on the pale secondaryContainer band and need its dark on-colour, or
    // the on-teal ink washes out. onSurfaceVariant is unreadable on the teal.
    val onScreen = if (row.isSummary) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onBackground
    }
    Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp)) {
        if (row.particulars.isNotBlank()) {
            Text(
                text = row.particulars,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (row.isSummary) AppFontWeight.Bold else AppFontWeight.Normal,
                color = onScreen,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
        }
        HighlightedText(
            text = row.remarks,
            borderColor = highlightBorderColor(rule),
            color = onScreen.muted(),
            maxLines = 2,
        )
    }
}

@Composable
private fun CashBookTable(
    rows: List<CashBookRow>,
    showTable: Boolean,
    reloading: Boolean,
    navController: NavHostController,
    onReload: () -> Unit,
    above: @Composable () -> Unit,
) {
    val rules = rememberHighlightRules()
    // The web row actions: approve pair + Edit (CashBook.tsx:120-127).
    val actions = rememberVoucherRowActions(onChanged = onReload)
    val canEditVoucher = rememberHasAnyPermission(BOOK_EDIT_PERMISSIONS)
    val editor = com.example.cashbookbd.ui.components.rememberVoucherRowEditor(navController)
    val showActions = actions.anyAction || canEditVoucher
    val summaryBg = MaterialTheme.colorScheme.secondaryContainer
    val summaryInk = MaterialTheme.colorScheme.onSecondaryContainer

    // The voucher-image column, behind the same branch switch as the web.
    val context = LocalContext.current
    val settings = remember { ServiceLocator.provideSessionManager(context).state.value.settings }
    val showVouchers = settings?.showVoucherImage == true && rows.any { it.attachments.isNotEmpty() }
    val isLocalEnv = settings?.isLocalEnv == true
    var viewing by remember { mutableStateOf<VoucherAttachment?>(null) }
    var openVoucher by remember { mutableStateOf<com.example.cashbookbd.ui.components.VoucherRef?>(null) }

    val columns = remember(rules, summaryInk, showVouchers, isLocalEnv, showActions, editor) {
        cashBookColumns(
            rules = rules,
            summaryColor = summaryInk,
            actionColumn = if (showActions) {
                CashBookActionColumn(actions, canEditVoucher, editor.onEdit)
            } else {
                null
            },
            onOpenVoucher = { openVoucher = it },
            voucherColumn = if (showVouchers) {
                CashBookVoucherColumn(isLocalEnv = isLocalEnv) { attachment ->
                    if (attachment.isImage) {
                        viewing = attachment
                    } else {
                        openVoucherAttachment(context, attachment, isLocalEnv)
                    }
                }
            } else {
                null
            },
        )
    }
    ReportTable(
        columns = columns,
        data = rows,
        rowBackground = { row, _ -> if (row.isSummary) summaryBg else null },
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

/**
 * The hero figure: the server's own Balance row, never recomputed. THE SIDE IS
 * THE SIGN — the API sends credit = max(received − paid, 0) and
 * debit = max(paid − received, 0), so a balance sitting under Payment (debit)
 * is a till that paid out more than it took in: negative.
 */
private fun List<CashBookRow>.closingBalance(): String? =
    lastOrNull { it.isSummary && it.particulars.equals("Balance", ignoreCase = true) }
        ?.let { AmountFormat.format(it.credit - it.debit) }

/** Received/Payment cells read cleaner when zeros show as a dash. */
private fun amountOrDash(value: Double): String = AmountFormat.formatOrDash(value)
