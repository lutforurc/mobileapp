package com.example.cashbookbd.ui.reports

import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.components.HeroSheet
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.Alignment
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
import com.example.cashbookbd.ui.accounts.pickAccountsDate
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.PrimaryButton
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

private val ALL_BANKS = SelectorOption("", "All Banks")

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
    val uiState: StateFlow<CashBankBookUiState> = _uiState.asStateFlow()

    init {
        loadBranches()
    }

    private fun loadBranches() {
        _uiState.update { it.copy(isBranchesLoading = true) }
        viewModelScope.launch {
            when (val result = reportRepository.getBranches()) {
                is Resource.Success -> _uiState.update {
                    it.copy(
                        isBranchesLoading = false,
                        branches = result.data.branches,
                        selectedBranch = it.selectedBranch ?: result.data.branches.firstOrNull(),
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CashBankBookScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CashBankBookViewModel = viewModel(factory = CashBankBookViewModel.provideFactory(LocalContext.current)),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var openVoucher by remember { mutableStateOf<com.example.cashbookbd.ui.components.VoucherRef?>(null) }
    // The web row actions: approve pair + Edit (CashBookTwoColumn.tsx:163-170).
    val actions = rememberVoucherRowActions(onChanged = viewModel::apply)
    val canEditVoucher = rememberHasAnyPermission(BOOK_EDIT_PERMISSIONS)
    val editor = com.example.cashbookbd.ui.components.rememberVoucherRowEditor(navController)

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    AuthenticatedShell(
        title = "Cash & Bank Book",
        currentRoute = Routes.HOTEL,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        HeroSheet(
            hero = {
                val closing = state.report?.closing
                ReportHero(
                    figure = closing?.let { AmountFormat.format(it.cash) },
                    label = "Closing cash",
                    placeholder = kitRangeText(state.startDate, state.endDate),
                    note = closing?.let { "Closing bank: " + AmountFormat.format(it.bank) },
                )
            },
        ) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.field),
            ) {
                item {
                    AppSelectDropdown(
                        label = "Branch",
                        options = state.branches.map { SelectorOption(it.id.toString(), it.name) },
                        selected = state.selectedBranch?.let { SelectorOption(it.id.toString(), it.name) },
                        onSelected = { option ->
                            state.branches.firstOrNull { it.id.toString() == option.id }?.let(viewModel::onBranch)
                        },
                        placeholder = if (state.isBranchesLoading) "Loading branches…" else "Pick a branch",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PickerField(
                            label = "From",
                            value = state.startDate.toDisplay(),
                            trailingIcon = Icons.Filled.DateRange,
                            modifier = Modifier.weight(1f),
                            onClick = { pickAccountsDate(context, state.startDate, viewModel::onStartDate) },
                        )
                        PickerField(
                            label = "To",
                            value = state.endDate.toDisplay(),
                            trailingIcon = Icons.Filled.DateRange,
                            modifier = Modifier.weight(1f),
                            onClick = { pickAccountsDate(context, state.endDate, viewModel::onEndDate) },
                        )
                    }
                }
                if (state.report != null || state.hasApplied) {
                    item {
                        AppSelectDropdown(
                            label = "Bank Account",
                            options = listOf(ALL_BANKS) + state.report?.banks.orEmpty(),
                            selected = state.selectedBank,
                            onSelected = viewModel::onBank,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                item {
                    PrimaryButton(
                        text = "Apply",
                        onClick = viewModel::apply,
                        enabled = state.selectedBranch != null && !state.isLoading,
                        isLoading = state.isLoading,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (state.error != null && state.report == null) {
                    item {
                        Text(state.error!!, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    }
                }

                state.report?.let { report ->
                    if (!report.isBalanced) {
                        item {
                            Text(
                                text = "This book does not foot — read it with care. " +
                                    (if (!report.cashBalanced) "Cash column is off. " else "") +
                                    (if (!report.bankBalanced) "Bank column is off." else ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.appColors.danger,
                            )
                        }
                    }
                    item {
                        CashBankMoneyRow(
                            label = "Balance B/D",
                            debitCash = report.opening.cashDebit,
                            debitBank = report.opening.bankDebit,
                            creditCash = report.opening.cashCredit,
                            creditBank = report.opening.bankCredit,
                            bold = true,
                        )
                    }
                    if (report.rows.isEmpty()) {
                        item {
                            Text(
                                "Nothing moved in this range.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.appColors.textOnScreenMuted,
                            )
                        }
                    }
                    items(report.rows.size, key = { report.rows[it].rowKey }) { index ->
                        CashBankVoucherRow(
                            report.rows[index],
                            onOpenVoucher = { openVoucher = it },
                            actions = actions.takeIf { it.anyAction || canEditVoucher },
                            canEditVoucher = canEditVoucher,
                            onEdit = editor.onEdit,
                        )
                    }
                    item { HorizontalDivider(thickness = 2.dp, color = MaterialTheme.appColors.borderStrong) }
                    item {
                        CashBankMoneyRow(
                            label = "Balance C/D",
                            debitCash = report.closing.cashDebit,
                            debitBank = report.closing.bankDebit,
                            creditCash = report.closing.cashCredit,
                            creditBank = report.closing.bankCredit,
                            bold = true,
                        )
                    }
                    item {
                        CashBankMoneyRow(
                            label = "Total",
                            debitCash = report.totals.debitCash,
                            debitBank = report.totals.debitBank,
                            creditCash = report.totals.creditCash,
                            creditBank = report.totals.creditBank,
                            bold = true,
                        )
                    }
                }
            }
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

@Composable
private fun CashBankVoucherRow(
    row: CashBankRow,
    onOpenVoucher: (com.example.cashbookbd.ui.components.VoucherRef) -> Unit,
    /** Null: the session can neither approve nor edit — no icons. */
    actions: VoucherRowActions? = null,
    canEditVoucher: Boolean = false,
    onEdit: (com.example.cashbookbd.navigation.VoucherEditRow) -> Unit = {},
) {
    val muted = MaterialTheme.appColors.textMuted
    // A ruled row on the sheet, not a card (design C: no card lists).
    Column(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = SimpleDate.fromApi(row.vrDate)?.toDisplay() ?: row.vrDate,
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                )
                // Tapping the number opens the voucher in a popup, as the web click does.
                val vrNo = row.vrNo.trim()
                if (vrNo.isNotBlank() && vrNo != "-" && !vrNo.equals("Opening", ignoreCase = true)) {
                    Text(
                        text = row.vrNo,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = AppFontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier.clickable { onOpenVoucher(com.example.cashbookbd.ui.components.VoucherRef(vrNo, row.mtmId)) },
                    )
                } else {
                    Text(row.vrNo, style = MaterialTheme.typography.bodySmall, fontWeight = AppFontWeight.SemiBold)
                }
                if (row.isContra) {
                    Text("(C)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.info)
                }
            }
            Text(
                text = listOfNotNull(
                    row.description.takeIf { it.isNotBlank() },
                    row.bankName.takeIf { it.isNotBlank() }?.let { "→ ($it)" },
                ).joinToString(" "),
                style = MaterialTheme.typography.bodySmall,
            )
            if (row.note.isNotBlank() && row.note != "Contra") {
                Text(row.note, style = MaterialTheme.typography.bodySmall, color = muted)
            }
            CashBankMoneyLine(row.debitCash, row.debitBank, row.creditCash, row.creditBank)
            if (actions != null) {
                VoucherActionIcons(
                    row = row.actionRow(),
                    actions = actions,
                    canEditVoucher = canEditVoucher,
                    showEdit = canEditVoucher && !row.isApproved,
                    onEdit = onEdit,
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.appColors.divider)
    }
}

@Composable
private fun CashBankMoneyRow(
    label: String,
    debitCash: Double,
    debitBank: Double,
    creditCash: Double,
    creditBank: Double,
    bold: Boolean,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) AppFontWeight.Bold else AppFontWeight.SemiBold,
        )
        CashBankMoneyLine(debitCash, debitBank, creditCash, creditBank, bold = bold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CashBankMoneyLine(
    debitCash: Double,
    debitBank: Double,
    creditCash: Double,
    creditBank: Double,
    bold: Boolean = false,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.field), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (debitCash != 0.0) MoneyTag("Dr Cash", debitCash, bold)
        if (debitBank != 0.0) MoneyTag("Dr Bank", debitBank, bold)
        if (creditCash != 0.0) MoneyTag("Cr Cash", creditCash, bold)
        if (creditBank != 0.0) MoneyTag("Cr Bank", creditBank, bold)
    }
}

@Composable
private fun MoneyTag(label: String, value: Double, bold: Boolean) {
    Row {
        Text("$label: ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textMuted)
        Text(
            AmountFormat.format(value),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) AppFontWeight.SemiBold else null,
        )
    }
}
