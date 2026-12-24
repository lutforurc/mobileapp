package com.example.cashbookbd.ui.transaction

import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.components.UnsavedChangesGuard
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.muted
import com.example.cashbookbd.ui.theme.appColors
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import com.example.cashbookbd.ui.components.AppLoader
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.data.repository.CashVoucherLine
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.FormBarFigure
import com.example.cashbookbd.ui.components.FormBottomBar
import com.example.cashbookbd.ui.components.FormHeroFigure
import com.example.cashbookbd.ui.components.FormMessage
import com.example.cashbookbd.ui.components.HeroSheet
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.layout.RowScope
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.DropdownAnchorField
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.TxnSelection
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.transaction.TxnField
import com.example.cashbookbd.transaction.TxnPicker
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.components.SearchableLedgerDropdown
import com.example.cashbookbd.ui.components.SearchableSelectDropdown
import com.example.cashbookbd.ui.reports.model.SelectorOption

/**
 * A single transaction entry form (Cash/Bank Received & Payment, Journal, Employee
 * Loan). Renders the form's account pickers, a remarks and an amount field, and
 * submits to the server (which derives the date, cash/bank contra leg and voucher
 * number). Shows the returned voucher message on success.
 */
@Composable
fun TransactionFormScreen(
    txnKey: String,
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TransactionFormViewModel = viewModel(
        factory = TransactionFormViewModel.provideFactory(LocalContext.current, txnKey)
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var openVoucher by remember { mutableStateOf<String?>(null) }
    openVoucher?.let { vrNo ->
        com.example.cashbookbd.ui.components.VoucherViewDialog(voucherNo = vrNo, onDismiss = { openVoucher = null })
    }

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    UnsavedChangesGuard(dirty = !state.isSubmitting && (state.amount.isNotBlank() || state.remarks.isNotBlank() || state.lines.isNotEmpty()))

    AuthenticatedShell(
        title = state.title,
        currentRoute = Routes.TRANSACTIONS,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
        actions = {
            // Only Bank Payment has a walkthrough on file; the rest find
            // nothing and show no link, which is the point of looking it up.
            if (txnKey == "bankPayment") {
                com.example.cashbookbd.ui.components.TutorialVideoLink(
                    screenKey = com.example.cashbookbd.ui.components.TutorialScreens.BANK_PAYMENT,
                )
            }
        },
    ) {
        if (!state.isSupported) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = "This form isn't available in the mobile app yet.",
                    color = MaterialTheme.appColors.textMuted,
                    textAlign = TextAlign.Center,
                )
            }
            return@AuthenticatedShell
        }

        // Design C: one figure in the blue zone, the fields on the sheet,
        // Save pinned in the bar below them.
        HeroSheet(
            modifier = Modifier.fillMaxSize(),
            hero = {
                FormHeroFigure(
                    figure = AmountFormat.format(if (state.isBankBatch) state.linesTotal else state.amount.toDoubleOrNull() ?: 0.0),
                    caption = if (state.isBankBatch) state.batchTotalLabel else state.amountLabel,
                )
            },
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ScreenGutter, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.field),
            ) {
                if (state.editLoading) {
                    com.example.cashbookbd.ui.components.FieldHint(text = "Loading the voucher…")
                }
                state.editingVrNo?.let { vrNo ->
                    com.example.cashbookbd.ui.components.FieldHint(text = com.example.cashbookbd.navigation.VoucherEdit.note(vrNo))
                }
                state.fields.forEach { field ->
                    // Bank on a Trading branch: the voucher's order, above the
                    // transaction account it fills (web BankReceived.tsx:685-708).
                    if (field.key == "account" && state.showOrder) {
                        SearchableSelectDropdown(
                            selected = state.order?.let { SelectorOption(it.id, it.orderNumber, it.customerName) },
                            onSelected = viewModel::onOrderSelected,
                            search = viewModel::searchOrders,
                            label = "Select Order (Optional)",
                            placeholder = "Type 3+ chars to search…",
                            emptyText = "No order found",
                            onCleared = viewModel::onOrderCleared,
                        )
                    }
                    AccountField(
                        field = field,
                        state = state,
                        onSelected = viewModel::onFieldSelected,
                        searchLedgers = viewModel::searchLedgers,
                        searchEmployees = viewModel::searchEmployees,
                    )
                    if (field.key == "account" && state.accountLockedByOrder) {
                        com.example.cashbookbd.ui.components.FieldHint(
                            text = "The order sets the account. Clear the order to change it.",
                        )
                    }
                    // The web's TrackedProductField rides under the transaction
                    // account and hides itself when the branch tracks nothing.
                    if (field.key == "account" && state.trackedProducts.isNotEmpty()) {
                        TrackedProductDropdown(
                            options = state.trackedProducts,
                            selected = state.trackedProduct,
                            onSelected = viewModel::onTrackedProductSelected,
                        )
                    }
                }

                AppTextField(
                    value = state.remarks,
                    onValueChange = viewModel::onRemarksChange,
                    label = state.remarksLabel,
                    imeAction = ImeAction.Next,
                    modifier = Modifier.fillMaxWidth(),
                )

                AppTextField(
                    value = state.amount,
                    onValueChange = viewModel::onAmountChange,
                    label = state.amountLabel,
                    imeAction = if (state.isTiles || state.showManualVoucherNo) ImeAction.Next else ImeAction.Done,
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (state.showInstallment) {
                    // Employee Loan (web 799169a8): blank = deduct the whole balance.
                    AppTextField(
                        value = state.installment,
                        onValueChange = viewModel::onInstallmentChange,
                        label = androidx.compose.ui.res.stringResource(com.example.cashbookbd.R.string.hrm_loan_installment),
                        imeAction = ImeAction.Next,
                        keyboardType = KeyboardType.Decimal,
                        isError = state.installmentTooBig,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        androidx.compose.ui.res.stringResource(
                            if (state.installmentTooBig) com.example.cashbookbd.R.string.hrm_loan_installment_too_big
                            else com.example.cashbookbd.R.string.hrm_loan_installment_hint,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.installmentTooBig) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (state.isTiles) {
                    // `!= 0`: a party in advance stands negative and is still shown.
                    if (state.previousBalance != 0.0) {
                        val amt = state.amount.toDoubleOrNull() ?: 0.0
                        val disc = state.discount.toDoubleOrNull() ?: 0.0
                        fun fmt(v: Double) = com.example.cashbookbd.core.AmountFormat.format(v)
                        Text(
                            "Previous Balance: ${fmt(state.previousBalance)}\n" +
                                "Current Balance = Previous Balance − Amount (Tk.) − Discount (Tk.)\n" +
                                "${fmt(state.previousBalance)} − ${fmt(amt)} − ${fmt(disc)} = ${fmt(state.previousBalance - amt - disc)}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    AppTextField(
                        value = state.discount,
                        onValueChange = viewModel::onDiscountChange,
                        label = "Discount (Tk.)",
                        imeAction = ImeAction.Next,
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    AppTextField(
                        value = state.instrumentNo,
                        onValueChange = viewModel::onInstrumentNoChange,
                        label = "Cheque / Instrument No",
                        imeAction = if (state.showManualVoucherNo) ImeAction.Next else ImeAction.Done,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (state.showManualVoucherNo) {
                    AppTextField(
                        value = state.manualVoucherNo,
                        onValueChange = viewModel::onManualVoucherNoChange,
                        label = "Manual Voucher Number",
                        imeAction = ImeAction.Done,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (state.isBankBatch) {
                    // The web's multi-row voucher: Add New collects rows into the
                    // batch below; Save (in the bar) posts them all as one voucher.
                    SecondaryButton(
                        text = "Add New",
                        onClick = viewModel::addLine,
                        enabled = state.canAddLine && !state.isSubmitting,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (state.lines.isNotEmpty()) {
                        BankLinesList(
                            lines = state.lines,
                            totalLabel = state.batchTotalLabel,
                            total = state.linesTotal,
                            onEdit = viewModel::editLine,
                            onRemove = viewModel::removeLine,
                        )
                    }
                }
            }

            // Outside the scroll, so the result of a save is never off-screen.
            FormMessage(
                text = state.message,
                isError = state.isError,
                modifier = Modifier.padding(horizontal = ScreenGutter, vertical = 8.dp),
            )

            // The web prints the voucher it just saved; here the saved voucher
            // opens in a popup, until the next save or edit starts.
            state.savedVoucherNo?.let { vrNo ->
                SecondaryButton(
                    text = "${androidx.compose.ui.res.stringResource(com.example.cashbookbd.R.string.voucher_view_open)} — $vrNo",
                    onClick = { openVoucher = vrNo },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ScreenGutter),
                )
            }

            // While Save is off, the bar names what it is waiting for.
            val missing = state.saveBlocker()
            val summary: (@Composable RowScope.() -> Unit)? = when {
                missing != null -> { { FormBarFigure(label = missing, value = "") } }
                state.isBankBatch -> { { FormBarFigure(label = state.batchTotalLabel, value = AmountFormat.format(state.linesTotal)) } }
                else -> null
            }
            FormBottomBar(summary = summary) {
                PrimaryButton(
                    text = if (state.editingVrNo != null) "Update" else "Save",
                    onClick = viewModel::submit,
                    enabled = state.canSubmit,
                    isLoading = state.isSubmitting,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * What [TransactionFormUiState.canSubmit] is still waiting for, named by the
 * field's own label; null when nothing is missing. Mirrors that rule, adds none.
 */
private fun TransactionFormUiState.saveBlocker(): String? = when {
    canSubmit || !isSupported || isSubmitting || editLoading -> null
    isBankBatch && selections["bank"] == null -> fields.firstOrNull { it.key == "bank" }?.label
    isBankBatch -> "Add New"
    // The red line under the installment field already says why.
    installmentTooBig -> null
    else -> fields.firstOrNull { selections[it.key] == null }?.label ?: amountLabel
}

@Composable
private fun AccountField(
    field: TxnField,
    state: TransactionFormUiState,
    onSelected: (String, TxnSelection) -> Unit,
    searchLedgers: suspend (String) -> Resource<List<LedgerDropdownItem>>,
    searchEmployees: suspend (String) -> Resource<List<SelectorOption>>,
) {
    val selection = state.selections[field.key]
    when (field.picker) {
        TxnPicker.LEDGER -> SearchableLedgerDropdown(
            selectedLedger = selection?.let { LedgerDropdownItem(it.id.toIntOrNull() ?: 0, it.name, null) },
            onLedgerSelected = { onSelected(field.key, TxnSelection(it.id.toString(), it.name)) },
            searchLedgers = searchLedgers,
            label = field.label,
            enabled = !(field.key == "account" && state.accountLockedByOrder),
        )

        TxnPicker.EMPLOYEE -> SearchableSelectDropdown(
            selected = selection?.let { SelectorOption(it.id, it.name) },
            onSelected = { onSelected(field.key, TxnSelection(it.id, it.label)) },
            search = searchEmployees,
            label = field.label,
            emptyText = "No employee found",
        )

        TxnPicker.BANK -> BankDropdown(
            label = field.label,
            options = state.bankAccounts,
            selected = selection,
            isLoading = state.isBankLoading,
            error = state.bankError,
            onSelected = { onSelected(field.key, TxnSelection(it.id, it.label)) },
        )
    }
}

/** The pending bank batch: one row per line, edit/remove, and the running total. */
@Composable
private fun BankLinesList(
    lines: List<CashVoucherLine>,
    totalLabel: String,
    total: Double,
    onEdit: (Int) -> Unit,
    onRemove: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        lines.forEachIndexed { index, line ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.appColors.divider)
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(line.account.name, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                    if (line.remarks.isNotBlank()) {
                        Text(
                            text = line.remarks,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                        )
                    }
                    if (line.trackedProductName.isNotBlank()) {
                        Text(
                            text = "Product: ${line.trackedProductName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = AmountFormat.format(line.amount),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = AppFontWeight.SemiBold,
                )
                IconButton(onClick = { onEdit(index) }) {
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = "Edit line",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(onClick = { onRemove(index) }) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Remove line",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.appColors.divider)
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = totalLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = AppFontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = AmountFormat.format(total),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = AppFontWeight.Bold,
            )
        }
    }
}

/** The optional product-tracking picker (bank forms), shown only with options. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrackedProductDropdown(
    options: List<SelectorOption>,
    selected: SelectorOption?,
    onSelected: (SelectorOption) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        DropdownAnchorField(
            label = "Select Product (Optional)",
            valueText = selected?.label,
            onClick = { expanded = true },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = {
                        onSelected(option)
                        expanded = false
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
        }
    }
}

/** Load-once bank-account dropdown. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BankDropdown(
    label: String,
    options: List<SelectorOption>,
    selected: TxnSelection?,
    isLoading: Boolean,
    error: String?,
    onSelected: (SelectorOption) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth()) {
            DropdownAnchorField(
                label = label,
                valueText = selected?.name,
                placeholder = if (isLoading) "Loading…" else "",
                onClick = { if (options.isNotEmpty()) expanded = true },
                trailingIcon = if (isLoading) {
                    { AppLoader(modifier = Modifier.size(20.dp)) }
                } else {
                    null
                },
            )
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        onClick = {
                            onSelected(option)
                            expanded = false
                        },
                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                    )
                }
            }
        }
        error?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 4.dp, top = 3.dp),
            )
        }
    }
}
