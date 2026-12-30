package com.example.cashbookbd.ui.reports

import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.components.HeroSheet
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import com.example.cashbookbd.data.repository.CashBankBookRepository
import com.example.cashbookbd.data.repository.CashBankBookView
import com.example.cashbookbd.data.repository.CashBankRow
import com.example.cashbookbd.data.repository.ReportRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.reports.model.BranchOption
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.example.cashbookbd.ui.components.BranchDropdown
import com.example.cashbookbd.ui.components.CompactFields
import com.example.cashbookbd.ui.components.FilterActions
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.asTint
import android.content.Context
private val ALL_BANKS = SelectorOption("", "Every bank account")

data class CashBankBookUiState(
    val isBranchesLoading: Boolean = false,
    val branches: List<BranchOption> = emptyList(),
    val selectedBranch: BranchOption? = null,
    val startDate: SimpleDate = SimpleDate.today(),
    val endDate: SimpleDate = SimpleDate.today(),
    val selectedBank: SelectorOption = ALL_BANKS,
    val isLoading: Boolean = false,
    val error: String? = null,
    val report: CashBankBookView? = null,
    val hasApplied: Boolean = false,
    val sessionExpired: Boolean = false,
)

/**
 * The cash book with a bank column beside the cash one — the paper double-
 * column book. The two columns are never added together on screen: a
 * contra fills a cell in each on the same row, marked (C), and each
 * account's own two sides are what have to come to the same figure.
 */
class CashBankBookViewModel(
    private val repository: CashBankBookRepository,
    private val reportRepository: ReportRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CashBankBookUiState())

    /** The branch's transaction date, what Reset goes back to. */
    private var branchDate: SimpleDate? = null
    val uiState: StateFlow<CashBankBookUiState> = _uiState.asStateFlow()

    init {
        loadBranches()
    }

    private fun loadBranches() {
        _uiState.update { it.copy(isBranchesLoading = true) }
        viewModelScope.launch {
            when (val result = reportRepository.getBranches()) {
                is Resource.Success -> _uiState.update {
                    // The branch's own transaction date, as the web opens it
                    // (CashBookTwoColumn.tsx:186), not the phone's today.
                    val onDate = result.data.transactionDate
                    branchDate = onDate
                    it.copy(
                        isBranchesLoading = false,
                        branches = result.data.branches,
                        selectedBranch = it.selectedBranch ?: result.data.branches.firstOrNull(),
                        startDate = onDate ?: it.startDate,
                        endDate = onDate ?: it.endDate,
                    )
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isBranchesLoading = false, sessionExpired = it.sessionExpired || result.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onBranch(branch: BranchOption) = _uiState.update { it.copy(selectedBranch = branch) }
    fun onStartDate(date: SimpleDate) = _uiState.update { it.copy(startDate = date) }
    fun onEndDate(date: SimpleDate) = _uiState.update { it.copy(endDate = date) }
    fun onBank(option: SelectorOption) = _uiState.update { it.copy(selectedBank = option) }

    fun apply() {
        val state = _uiState.value
        val branch = state.selectedBranch ?: return
        if (state.isLoading) return
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val result = repository.fetch(
                branchId = branch.id.toString(),
                from = state.startDate.toApi(),
                to = state.endDate.toApi(),
                bankAccountId = state.selectedBank.id.toLongOrNull(),
            )
            when (result) {
                is Resource.Success -> _uiState.update { it.copy(isLoading = false, hasApplied = true, report = result.data) }
                is Resource.Error -> _uiState.update {
                    it.copy(isLoading = false, error = result.message, sessionExpired = it.sessionExpired || result.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    /** The web's Reset: the transaction date, every bank, and no report. */
    fun reset() = _uiState.update {
        val day = branchDate ?: SimpleDate.today()
        it.copy(
            startDate = day,
            endDate = day,
            selectedBank = ALL_BANKS,
            report = null,
            hasApplied = false,
            error = null,
            selectedBranch = it.branches.firstOrNull() ?: it.selectedBranch,
        )
    }

    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                CashBankBookViewModel(
                    repository = ServiceLocator.provideCashBankBookRepository(appContext),
                    reportRepository = ServiceLocator.provideReportRepository(appContext),
                )
            }
        }
    }
}

/**
 * One line of the book as the table draws it: Balance B/D first, then the
 * vouchers. The opening goes in WITH the rows, as on the web, so it runs
 * through the same columns as everything below it.
 */
private sealed interface BookLine {
    data class Opening(val from: String, val o: com.example.cashbookbd.data.repository.CashBankOpening) : BookLine
    data class Voucher(val row: CashBankRow) : BookLine
}

/** Wide enough for a bold 9-digit amount with lakh grouping (99,99,99,999.00). */
private val COL_MONEY = 124.dp

/** The web's money(): a figure, or nothing at all for a nought -- not a dash. */
private fun money(value: Double): String = if (value == 0.0) "" else AmountFormat.format(value)

/**
 * The Cash & Bank Book, laid out as the web's (CashBookTwoColumn.tsx): the
 * paper double-column cash book. Date | Voucher# | Description, then Receive
 * and Payment, each over a Cash and a Bank column, then Action. Balance B/D
 * opens the book; Balance C/D and Total close it.
 *
 * ⚠️ The Cash and Bank columns are never added together -- a contra fills a
 * cell in each on the same row, marked (C).
 */
@Composable
fun CashBankBookScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CashBankBookViewModel = viewModel(factory = CashBankBookViewModel.provideFactory(LocalContext.current)),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var openVoucher by remember { mutableStateOf<com.example.cashbookbd.ui.components.VoucherRef?>(null) }
    // The web row actions: approve pair + Edit (CashBookTwoColumn.tsx:163-170).
    val actions = rememberVoucherRowActions(onChanged = viewModel::apply)
    val canEditVoucher = rememberHasAnyPermission(BOOK_EDIT_PERMISSIONS)
    val editor = com.example.cashbookbd.ui.components.rememberVoucherRowEditor(navController)
    val showActions = actions.anyAction || canEditVoucher

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    val report = state.report
    val lines: List<BookLine> = remember(report) {
        report?.let { listOf<BookLine>(BookLine.Opening(it.from, it.opening)) + it.rows.map { r -> BookLine.Voucher(r) } }.orEmpty()
    }
    val columns = remember(showActions, actions, canEditVoucher, editor) {
        bookColumns(
            onOpenVoucher = { openVoucher = it },
            action = if (showActions) BookAction(actions, canEditVoucher, editor.onEdit) else null,
        )
    }
    val footer = remember(report, showActions) { report?.let { bookFooter(it, showActions) }.orEmpty() }

    AuthenticatedShell(
        title = "Cash & Bank Book",
        currentRoute = Routes.CASH_BANK_BOOK,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        HeroSheet(
            hero = {
                val closing = report?.closing
                ReportHero(
                    figure = closing?.let { AmountFormat.format(it.cash) },
                    label = "Closing cash",
                    placeholder = kitRangeText(state.startDate, state.endDate),
                    note = closing?.let { "Closing bank: " + AmountFormat.format(it.bank) },
                )
            },
        ) {
            ReportTable(
                columns = columns,
                data = lines,
                headerGroups = listOf(
                    ReportHeaderGroup("", 1),
                    ReportHeaderGroup("", 1),
                    ReportHeaderGroup("", 1),
                    ReportHeaderGroup("Receive", 2),
                    ReportHeaderGroup("Payment", 2),
                ) + if (showActions) listOf(ReportHeaderGroup("", 1)) else emptyList(),
                footerRows = footer,
                showTable = report != null,
                reloading = state.isLoading && report != null,
                rowKey = { line, _ -> if (line is BookLine.Voucher) line.row.rowKey else "__opening" },
                above = {
                    CompactFields {
                        BookFilters(
                            state = state,
                            onBranch = viewModel::onBranch,
                            onStart = viewModel::onStartDate,
                            onEnd = viewModel::onEndDate,
                            onBank = viewModel::onBank,
                            onApply = viewModel::apply,
                            onReset = viewModel::reset,
                        )
                    }
                    when {
                        state.isLoading && report == null -> LoadingState()
                        state.error != null && report == null -> BookNote(state.error!!)
                        report == null -> BookNote("Choose a period and press Apply.")
                    }
                },
                below = {
                    if (report != null) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenGutter, vertical = Spacing.md),
                            verticalArrangement = Arrangement.spacedBy(Spacing.md),
                        ) {
                            if (report.rows.isEmpty()) {
                                Text(
                                    "No cash or bank movement in that period.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.appColors.textOnScreenMuted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (!report.isBalanced) NotFootNote(report)
                        }
                    }
                },
            )
        }
    }

    VoucherApprovalDialogs(actions)

    openVoucher?.let { voucher ->
        com.example.cashbookbd.ui.components.VoucherViewDialog(
            voucher = voucher,
            onDismiss = { openVoucher = null },
        )
    }
}

/** The web's filter bar: branch, the two dates, the bank account, Apply and Reset. */
@Composable
private fun BookFilters(
    state: CashBankBookUiState,
    onBranch: (BranchOption) -> Unit,
    onStart: (SimpleDate) -> Unit,
    onEnd: (SimpleDate) -> Unit,
    onBank: (SelectorOption) -> Unit,
    onApply: () -> Unit,
    onReset: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenGutter, vertical = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BranchDropdown(
            branches = state.branches,
            selected = state.selectedBranch,
            isLoading = state.isBranchesLoading,
            onSelected = onBranch,
        )
        DateRangeFields(state.startDate, state.endDate, onStart, onEnd)
        // ⚠️ Narrows the BANK column only; the cash column is the branch's one
        // till whichever bank is looked at. The list is the report's own banks,
        // so it fills after the first Apply, as on the web.
        AppSelectDropdown(
            label = "Bank Account",
            options = listOf(ALL_BANKS) + state.report?.banks.orEmpty(),
            selected = state.selectedBank,
            onSelected = onBank,
            modifier = Modifier.fillMaxWidth(),
        )
        FilterActions(
            onApply = onApply,
            onReset = onReset,
            canApply = state.selectedBranch != null,
            isLoading = state.isLoading,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun BookNote(text: String) {
    Text(
        text = text,
        color = MaterialTheme.appColors.textOnScreenMuted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
    )
}

/** The web's amber box when a column's two sides disagree (CashBookTwoColumn.tsx:876). */
@Composable
private fun NotFootNote(report: CashBankBookView) {
    val warning = MaterialTheme.appColors.warning
    Text(
        text = when {
            !report.cashBalanced && !report.bankBalanced -> "This book does not foot: the debit and credit totals of the cash and bank columns disagree. Report it rather than working from these figures."
            !report.cashBalanced -> "This book does not foot: the debit and credit totals of the cash column disagree. Report it rather than working from these figures."
            else -> "This book does not foot: the debit and credit totals of the bank column disagree. Report it rather than working from these figures."
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.appColors.text,
        modifier = Modifier
            .fillMaxWidth()
            .background(warning.asTint())
            .border(1.dp, warning.copy(alpha = 0.5f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

/** The ACTION column's context, captured outside the render lambdas. */
private data class BookAction(
    val actions: VoucherRowActions,
    val canEditVoucher: Boolean,
    val onEdit: (com.example.cashbookbd.navigation.VoucherEditRow) -> Unit,
)

private fun bookColumns(
    onOpenVoucher: (com.example.cashbookbd.ui.components.VoucherRef) -> Unit,
    action: BookAction?,
): List<ReportColumn<BookLine>> {
    fun moneyCol(header: String, pick: (Double, Double, Double, Double) -> Double) =
        ReportColumn<BookLine>(header, ReportColWidth.Fixed(COL_MONEY), TextAlign.End) { line, _ ->
            when (line) {
                is BookLine.Opening -> cellText(
                    money(pick(line.o.cashDebit, line.o.bankDebit, line.o.cashCredit, line.o.bankCredit)),
                    align = TextAlign.End, bold = true,
                )
                is BookLine.Voucher -> cellText(
                    money(pick(line.row.debitCash, line.row.debitBank, line.row.creditCash, line.row.creditBank)),
                    align = TextAlign.End,
                )
            }
        }
    return listOf(
        ReportColumn<BookLine>("Date", ReportColWidth.Fixed(96.dp)) { line, _ ->
            val raw = when (line) {
                is BookLine.Opening -> line.from
                is BookLine.Voucher -> line.row.vrDate
            }
            cellText(SimpleDate.fromApi(raw.take(10))?.toDisplay() ?: raw, bold = line is BookLine.Opening)
        },
        // Tapping the number opens the voucher in a popup, as the web click does.
        ReportColumn<BookLine>("Voucher#", ReportColWidth.Fixed(110.dp)) { line, _ ->
            val row = (line as? BookLine.Voucher)?.row
            val vr = row?.vrNo?.trim().orEmpty()
            if (row != null && vr.isNotBlank() && vr != "-") {
                cellLink(vr, maxLines = 1) { onOpenVoucher(com.example.cashbookbd.ui.components.VoucherRef(vr, row.mtmId)) }
            } else {
                ReportTableCell.Empty
            }
        },
        ReportColumn<BookLine>("Description", ReportColWidth.Fixed(230.dp)) { line, _ ->
            when (line) {
                is BookLine.Opening -> cellText("Balance B/D", bold = true)
                is BookLine.Voucher -> ReportTableCell.Slot { DescriptionCell(line.row) }
            }
        },
        moneyCol("Cash") { dc, _, _, _ -> dc },
        moneyCol("Bank") { _, db, _, _ -> db },
        moneyCol("Cash") { _, _, cc, _ -> cc },
        moneyCol("Bank") { _, _, _, cb -> cb },
    ) + listOfNotNull(
        action?.let { ac ->
            ReportColumn<BookLine>("Action", ReportColWidth.Fixed(VOUCHER_ACTION_COLUMN_WIDTH), TextAlign.Center) { line, _ ->
                // Balance B/D is not a voucher: nothing to open, approve or edit.
                val row = (line as? BookLine.Voucher)?.row
                if (row == null || row.vrNo.isBlank()) {
                    ReportTableCell.Empty
                } else {
                    ReportTableCell.Slot {
                        VoucherActionIcons(
                            row = row.actionRow(),
                            actions = ac.actions,
                            canEditVoucher = ac.canEditVoucher,
                            showEdit = ac.canEditVoucher && !row.isApproved,
                            onEdit = ac.onEdit,
                        )
                    }
                }
            }
        },
    )
}

/**
 * The web's description cell: the narrative, which bank the money went
 * through (not for a contra -- it names both heads already), the (C) mark on
 * money that only moved between the till and the bank, and the note beneath.
 */
@Composable
private fun DescriptionCell(row: CashBankRow) {
    val muted = MaterialTheme.appColors.textMuted
    Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp)) {
        Text(
            text = buildAnnotatedString {
                append(row.description)
                if (row.bankName.isNotBlank() && !row.isContra) {
                    withStyle(SpanStyle(color = muted)) { append(" → (${row.bankName})") }
                }
                if (row.isContra) {
                    withStyle(SpanStyle(color = MaterialTheme.appColors.warning, fontWeight = AppFontWeight.SemiBold)) { append(" (C)") }
                }
            },
            style = MaterialTheme.typography.bodySmall,
        )
        if (row.note.isNotBlank() && !row.isContra) {
            Text("(${row.note})", style = MaterialTheme.typography.bodySmall, color = muted)
        }
    }
}

/**
 * Balance C/D then Total (CashBookTwoColumn.tsx:645). The balance is carried
 * down on the side opposite to where it opened -- the API says which cell.
 */
private fun bookFooter(report: CashBankBookView, withAction: Boolean): List<List<ReportFooterCell>> {
    fun row(label: String, dc: Double, db: Double, cc: Double, cb: Double) = listOf(
        ReportFooterCell(cellText(label, align = TextAlign.End, bold = true), colSpan = 3),
        ReportFooterCell(cellText(money(dc), align = TextAlign.End, bold = true)),
        ReportFooterCell(cellText(money(db), align = TextAlign.End, bold = true)),
        ReportFooterCell(cellText(money(cc), align = TextAlign.End, bold = true)),
        ReportFooterCell(cellText(money(cb), align = TextAlign.End, bold = true)),
    ) + if (withAction) listOf(ReportFooterCell(ReportTableCell.Empty)) else emptyList()
    val c = report.closing
    val t = report.totals
    return listOf(
        row("Balance C/D", c.cashDebit, c.bankDebit, c.cashCredit, c.bankCredit),
        row("Total", t.debitCash, t.debitBank, t.creditCash, t.creditBank),
    )
}

/** The row as the ACTION icons read it (web getVoucherId / VoucherActionButtons). */
private fun CashBankRow.actionRow() = VoucherActionRow(
    voucherId = mtmId,
    vrNo = vrNo.trim(),
    isApproved = isApproved,
    edit = vrNo.trim().takeIf { it.isNotBlank() }?.let { vr ->
        com.example.cashbookbd.navigation.VoucherEditRow(
            vrNo = vr,
            editVrNo = editVrNo,
            isBankVoucher = isBankVoucher,
            isApproved = isApproved,
            combinedNumber = combinedNumber,
            editScreen = editScreen,
            invoiceWorkflow = invoiceWorkflow,
        )
    },
)
