package com.example.cashbookbd.ui.companyscheme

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.example.cashbookbd.R
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.data.repository.SchemeImeiConflict
import com.example.cashbookbd.data.repository.SchemeSaleLine
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.navigation.VoucherEdit
import com.example.cashbookbd.ui.components.AppDialog
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.FieldHint
import com.example.cashbookbd.ui.components.FormBarFigure
import com.example.cashbookbd.ui.components.FormBottomBar
import com.example.cashbookbd.ui.components.FormHeroFigure
import com.example.cashbookbd.ui.components.FormMessage
import com.example.cashbookbd.ui.components.HeroSheet
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SearchableLedgerDropdown
import com.example.cashbookbd.ui.components.SearchableSelectDropdown
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.StockShortageDialog
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.components.UnsavedChangesGuard
import com.example.cashbookbd.ui.components.VoucherViewDialog
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.appColors

/**
 * The Company Scheme sale form -- the web's Sales Invoice on a branch with
 * Branch Setup -> Company Scheme ("Partner") on (CompanySchemeSales.tsx), with
 * its Company Scheme switch on: the brand's scheme account, the buyer's name,
 * mobile and address, the due date Branch Setup gives, IMEI lines and the
 * Electronics charges. Saved through company-scheme/sale/store; opened by
 * [vrNo] it edits that scheme invoice through company-scheme/sale/edit|update.
 *
 * An ordinary or installment sale stays on the Electronics invoice form.
 */
@Composable
fun CompanySchemeSaleScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    vrNo: String? = null,
    modifier: Modifier = Modifier,
    viewModel: CompanySchemeSaleViewModel = viewModel(
        factory = CompanySchemeSaleViewModel.provideFactory(LocalContext.current, vrNo?.ifBlank { null }),
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    state.imeiConflicts?.let { conflicts ->
        ImeiConflictDialog(
            conflicts = conflicts,
            saving = state.isSubmitting,
            onCancel = viewModel::dismissQuestion,
            onContinue = viewModel::confirmImei,
        )
    }
    state.stockShortage?.let { warning ->
        StockShortageDialog(
            warning = warning,
            action = "sell",
            onCancel = viewModel::dismissQuestion,
            onContinue = viewModel::confirmShortage,
        )
    }

    var openVoucher by remember { mutableStateOf<com.example.cashbookbd.ui.components.VoucherRef?>(null) }
    openVoucher?.let { voucher ->
        VoucherViewDialog(voucher = voucher, onDismiss = { openVoucher = null })
    }

    UnsavedChangesGuard(dirty = !state.isSubmitting && state.dirty)

    AuthenticatedShell(
        title = "Sales Invoice",
        currentRoute = Routes.INVOICES,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        HeroSheet(
            modifier = Modifier.fillMaxSize(),
            hero = { FormHeroFigure(figure = AmountFormat.format(state.invoiceTotal), caption = "Invoice total") },
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ScreenGutter, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.field),
            ) {
                if (state.editLoading) FieldHint(text = "Loading the voucher…")
                state.editingVrNo?.let { FieldHint(text = VoucherEdit.note(it)) }

                // ---- Who ----
                SearchableLedgerDropdown(
                    selectedLedger = state.party?.let { LedgerDropdownItem(it.id.toIntOrNull() ?: 0, it.name, null) },
                    onLedgerSelected = viewModel::onPartySelected,
                    searchLedgers = viewModel::searchAccounts,
                    label = "Company (scheme account)",
                    placeholder = "Select Customer",
                )

                // Shown, not edited: Branch Setup's rule decides it, the server
                // computes it (web CompanySchemeSales.tsx:1389).
                AppTextField(
                    value = state.dueDate?.toDisplay().orEmpty(),
                    onValueChange = {},
                    label = "From Branch Setup",
                    caption = "Company Due Date",
                    enabled = false,
                    modifier = Modifier.fillMaxWidth(),
                )
                AppTextField(
                    value = state.name,
                    onValueChange = viewModel::onNameChange,
                    label = "Buyer Name",
                    imeAction = ImeAction.Next,
                    modifier = Modifier.fillMaxWidth(),
                )
                AppTextField(
                    value = state.mobile,
                    onValueChange = viewModel::onMobileChange,
                    label = "Buyer Mobile",
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Next,
                    modifier = Modifier.fillMaxWidth(),
                )
                AppTextField(
                    value = state.address,
                    onValueChange = viewModel::onAddressChange,
                    label = "Buyer Address",
                    imeAction = ImeAction.Next,
                    modifier = Modifier.fillMaxWidth(),
                )

                // ---- What ----
                LineEntry(state = state, viewModel = viewModel)

                if (state.lines.isNotEmpty()) {
                    LinesList(
                        lines = state.lines,
                        total = state.linesTotal,
                        onEdit = viewModel::editLine,
                        onRemove = viewModel::removeLine,
                    )
                }

                // ---- Money ----
                // The invoice's total sits inside the Received box (web 1434).
                AppTextField(
                    value = state.receivedAmt,
                    onValueChange = viewModel::onReceivedChange,
                    label = "0",
                    caption = "Received / Total Amount",
                    textAlign = TextAlign.End,
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Next,
                    trailingIcon = { Suffix(AmountFormat.format(state.invoiceTotal)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                    AppTextField(
                        value = state.discountAmt,
                        onValueChange = viewModel::onDiscountChange,
                        label = "0",
                        caption = "Discount Amount",
                        textAlign = TextAlign.End,
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next,
                        modifier = Modifier.weight(1f),
                    )
                    AppTextField(
                        value = state.serviceCharge,
                        onValueChange = viewModel::onServiceChargeChange,
                        label = "0",
                        caption = "Service Charge",
                        textAlign = TextAlign.End,
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                    AppTextField(
                        value = state.tdsAmount,
                        onValueChange = viewModel::onTdsChange,
                        label = "0",
                        caption = "TDS",
                        textAlign = TextAlign.End,
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next,
                        modifier = Modifier.weight(1f),
                    )
                    AppTextField(
                        value = state.transportationAmt,
                        onValueChange = viewModel::onTransportationChange,
                        label = "0",
                        caption = "Transportation",
                        textAlign = TextAlign.End,
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next,
                        modifier = Modifier.weight(1f),
                    )
                }
                AppTextField(
                    value = state.notes,
                    onValueChange = viewModel::onNotesChange,
                    label = "Notes",
                    imeAction = ImeAction.Done,
                    modifier = Modifier.fillMaxWidth(),
                )

                SecondaryButton(
                    text = "Reset",
                    onClick = viewModel::reset,
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Outside the scroll, so the result of a save is never off-screen.
            FormMessage(
                text = state.message,
                isError = state.isError,
                modifier = Modifier.padding(horizontal = ScreenGutter, vertical = 8.dp),
            )

            // The voucher just saved, shown in the popup until the next entry starts.
            state.savedVoucher?.let { saved ->
                SecondaryButton(
                    text = stringResource(R.string.voucher_view_open),
                    onClick = { openVoucher = saved },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ScreenGutter, vertical = 4.dp),
                )
            }

            FormBottomBar(
                summary = {
                    // What the brand is left to pay: total less the cash received.
                    val due = state.invoiceTotal - (state.receivedAmt.toDoubleOrNull() ?: 0.0)
                    FormBarFigure(label = "Due", value = AmountFormat.format(due.coerceAtLeast(0.0)))
                },
            ) {
                PrimaryButton(
                    text = when {
                        state.isSubmitting && state.editingVrNo != null -> "Updating..."
                        state.isSubmitting -> "Saving..."
                        state.editingVrNo != null -> "Update"
                        else -> "Save"
                    },
                    onClick = viewModel::submit,
                    enabled = !state.busy,
                    isLoading = state.isSubmitting,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun Suffix(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.appColors.textMuted,
        modifier = Modifier.padding(end = 12.dp),
    )
}

/** Select Product, Enter Serial Number (the IMEIs set the quantity), Quantity, Enter Price, Add New / Update. */
@Composable
private fun LineEntry(state: SchemeSaleUiState, viewModel: CompanySchemeSaleViewModel) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.field)) {
        Text("Add Product", style = MaterialTheme.typography.titleSmall, fontWeight = AppFontWeight.SemiBold)
        SearchableSelectDropdown(
            selected = state.selectedProduct?.let { SelectorOption(it.id, it.dropdownLabel, it.unit) },
            onSelected = viewModel::onProductSelected,
            search = viewModel::searchProducts,
            label = "Select Product",
            emptyText = "No product found",
        )
        AppTextField(
            value = state.serialNo,
            onValueChange = viewModel::onSerialNoChange,
            label = "Enter Serial Number",
            multiline = true,
            modifier = Modifier.fillMaxWidth(),
        )
        val unit = state.selectedProduct?.unit?.takeIf { it.isNotBlank() }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
            AppTextField(
                value = state.qty,
                onValueChange = viewModel::onQtyChange,
                label = "Quantity",
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Next,
                trailingIcon = unit?.let { u -> @Composable { Suffix(u) } },
                modifier = Modifier.weight(1f),
            )
            AppTextField(
                value = state.price,
                onValueChange = viewModel::onPriceChange,
                label = "Enter Price",
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done,
                trailingIcon = { Suffix(AmountFormat.format(state.lineTotal)) },
                modifier = Modifier.weight(1f),
            )
        }
        PrimaryButton(
            text = if (state.editingLine != null) "Update" else "Add New",
            onClick = viewModel::addOrUpdateLine,
            enabled = state.canAddLine,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun LinesList(
    lines: List<SchemeSaleLine>,
    total: Double,
    onEdit: (Int) -> Unit,
    onRemove: (Int) -> Unit,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier = Modifier.fillMaxWidth()) {
        lines.forEachIndexed { index, line ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.appColors.divider)
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${index + 1}. ${line.product.rowLabel}", style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                    Text(
                        text = "${AmountFormat.format(line.qty)} ${line.product.unit} × ${AmountFormat.format(line.price)} = ${AmountFormat.format(line.amount)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = muted,
                    )
                    if (line.serialNo.isNotBlank()) {
                        Text(
                            text = "Serial: ${splitSerials(line.serialNo).joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = muted,
                        )
                    }
                }
                IconButton(onClick = { onEdit(index) }) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit", tint = MaterialTheme.appColors.success)
                }
                IconButton(onClick = { onRemove(index) }) {
                    Icon(Icons.Filled.Close, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
        HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.outline)
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Total", fontWeight = AppFontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Qty ${AmountFormat.format(lines.sumOf { it.qty })}", fontWeight = AppFontWeight.Bold)
                Text(AmountFormat.format(total), fontWeight = AppFontWeight.Bold)
            }
        }
    }
}

/**
 * Web CompanySchemeImeiModal: an IMEI on this sale is already on another live
 * scheme invoice. Asked, not refused -- a phone that came back and went out
 * again is a real second sale.
 */
@Composable
private fun ImeiConflictDialog(
    conflicts: List<SchemeImeiConflict>,
    saving: Boolean,
    onCancel: () -> Unit,
    onContinue: () -> Unit,
) {
    AppDialog(
        title = "IMEI Already Sold",
        confirmText = "Continue Save",
        onConfirm = onContinue,
        onDismiss = onCancel,
        isLoading = saving,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Already on another Company Scheme invoice:", style = MaterialTheme.typography.bodyMedium)
            conflicts.forEachIndexed { i, c ->
                val date = com.example.cashbookbd.ui.reports.model.SimpleDate.fromApi(c.vrDate.take(10))?.toDisplay() ?: c.vrDate
                Text(
                    text = buildAnnotatedString {
                        append("${i + 1}. ")
                        withStyle(SpanStyle(fontWeight = AppFontWeight.SemiBold)) { append(c.imei) }
                        append(" — invoice ")
                        withStyle(SpanStyle(fontWeight = AppFontWeight.SemiBold, color = MaterialTheme.appColors.warning)) {
                            append(c.vrNo)
                        }
                        append(" ($date)")
                        append(if (i == conflicts.lastIndex) "." else ";")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Saving again makes the brand owe for the same phone twice. Continue only if it came back and is being sold again.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
