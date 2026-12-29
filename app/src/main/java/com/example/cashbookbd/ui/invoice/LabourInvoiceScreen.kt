package com.example.cashbookbd.ui.invoice

import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.appColors
import androidx.compose.ui.text.style.TextAlign
import com.example.cashbookbd.ui.components.UnsavedChangesGuard
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.AppFontWeight
import android.content.Context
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.data.repository.TxnSelection
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.FieldButton
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.FormBarFigure
import com.example.cashbookbd.ui.components.FormBottomBar
import com.example.cashbookbd.ui.components.FormHeroFigure
import com.example.cashbookbd.ui.components.FormMessage
import com.example.cashbookbd.ui.components.HeroSheet
import androidx.compose.ui.text.input.ImeAction
import com.example.cashbookbd.ui.components.SearchableLedgerDropdown
import com.example.cashbookbd.ui.components.SearchableSelectDropdown
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.invoice.model.LabourLine
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate

/**
 * The Construction Labour Invoice — a port of the web's
 * ConstructionLabourInvoice (/invoice/labour-invoice): a supplier, optional
 * notes/bill number/bill date, a running list of labour item lines, and the
 * auto-computed payment amount (forced for the Cash supplier). The server books
 * a payment voucher — or, at payment 0, a credit (journal) voucher — itself.
 */
@Composable
fun LabourInvoiceScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LabourInvoiceViewModel = viewModel(
        factory = LabourInvoiceViewModel.provideFactory(LocalContext.current)
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    UnsavedChangesGuard(dirty = !state.isSubmitting && (state.lines.isNotEmpty() || state.notes.isNotBlank()))

    AuthenticatedShell(
        title = "Labour Invoice",
        currentRoute = Routes.INVOICES,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        // Design C: one figure in the blue zone, the fields on the sheet,
        // Save pinned in the bar below them.
        HeroSheet(
            modifier = Modifier.fillMaxSize(),
            hero = { FormHeroFigure(figure = AmountFormat.format(state.total), caption = "Total Tk.") },
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ScreenGutter, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.field),
            ) {
                SearchableLedgerDropdown(
                    selectedLedger = state.supplier?.let { LedgerDropdownItem(it.id.toIntOrNull() ?: 0, it.name, null) },
                    onLedgerSelected = { viewModel.onSupplierSelected(TxnSelection(it.id.toString(), it.name)) },
                    searchLedgers = viewModel::searchAccounts,
                    label = "Select Supplier",
                )

                AppTextField(
                    value = state.notes,
                    onValueChange = viewModel::onNotesChange,
                    label = "Notes",
                    imeAction = ImeAction.Next,
                    modifier = Modifier.fillMaxWidth(),
                )

                AppTextField(
                    value = state.billNo,
                    onValueChange = viewModel::onBillNoChange,
                    label = "Bill Number",
                    imeAction = ImeAction.Done,
                    modifier = Modifier.fillMaxWidth(),
                )

                FieldButton(
                    text = "Bill Date: ${state.billDate?.toDisplay() ?: "—"}",
                    onClick = { showDatePicker(context, state.billDate ?: SimpleDate.today(), viewModel::onBillDateChange) },
                    icon = Icons.Filled.DateRange,
                    modifier = Modifier.fillMaxWidth(),
                )

                HorizontalDivider(color = MaterialTheme.appColors.divider)
                ItemEntry(state = state, viewModel = viewModel)

                if (state.lines.isNotEmpty()) {
                    LabourLinesList(
                        lines = state.lines,
                        editingIndex = state.editingIndex,
                        total = state.total,
                        onEdit = viewModel::editLine,
                        onRemove = viewModel::removeLine,
                    )
                }

                HorizontalDivider(color = MaterialTheme.appColors.divider)
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                    AppTextField(
                        value = state.paymentAmt,
                        onValueChange = viewModel::onPaymentChange,
                        label = "0",
                        textAlign = TextAlign.End,
                        imeAction = ImeAction.Next,
                        caption = "Payment Amount",
                        // The Cash supplier (account 17) always pays the computed amount.
                        enabled = !state.isCashSupplier,
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.weight(1f),
                    )
                    AppTextField(
                        value = state.discount,
                        onValueChange = viewModel::onDiscountChange,
                        label = "0",
                        textAlign = TextAlign.End,
                        imeAction = ImeAction.Done,
                        caption = "Discount",
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Outside the scroll, so the result of a save is never off-screen.
            FormMessage(
                text = state.message,
                isError = state.isError,
                modifier = Modifier.padding(horizontal = ScreenGutter, vertical = 8.dp),
            )

            FormBottomBar(
                summary = {
                    // While Save is off, the bar names what it is waiting for.
                    val missing = state.saveBlocker()
                    if (missing != null) {
                        FormBarFigure(label = missing, value = "")
                    } else {
                        val due = state.total - (state.discount.toDoubleOrNull() ?: 0.0) -
                            (state.paymentAmt.toDoubleOrNull() ?: 0.0)
                        FormBarFigure(label = "Due", value = AmountFormat.format(due.coerceAtLeast(0.0)))
                    }
                },
            ) {
                PrimaryButton(
                    text = "Save Invoice",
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
 * What [LabourInvoiceUiState.canSubmit] is still waiting for, named by the
 * field's own label; null when nothing is missing. Mirrors that rule, adds none.
 */
private fun LabourInvoiceUiState.saveBlocker(): String? = when {
    canSubmit || isSubmitting -> null
    supplier == null -> "Select Supplier"
    lines.isEmpty() -> "Add Labour Item"
    (discount.toDoubleOrNull() ?: 0.0) < 0.0 -> "Discount Amount"
    else -> null
}

/** Labour item picker + Quantity (unit suffix) / Price + Add New. */
@Composable
private fun ItemEntry(state: LabourInvoiceUiState, viewModel: LabourInvoiceViewModel) {
    Text(
        text = "Add Labour Item",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = AppFontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
    )
    SearchableSelectDropdown(
        selected = state.selectedItem?.let { SelectorOption(it.id, it.name, it.category.ifBlank { it.unit }) },
        onSelected = viewModel::onItemSelected,
        search = viewModel::searchLabourItems,
        label = "Select Labour Item",
        placeholder = "Type 3+ chars to search…",
        emptyText = "No labour item found",
    )
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
        AppTextField(
            value = state.qty,
            onValueChange = viewModel::onQtyChange,
            label = "Quantity" + state.selectedItem?.unit?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty(),
            imeAction = ImeAction.Next,
            keyboardType = KeyboardType.Decimal,
            modifier = Modifier.weight(1f),
        )
        AppTextField(
            value = state.price,
            onValueChange = viewModel::onPriceChange,
            label = "Price",
            imeAction = ImeAction.Done,
            keyboardType = KeyboardType.Decimal,
            modifier = Modifier.weight(1f),
        )
    }
    SecondaryButton(
        text = if (state.editingIndex != null) "Update Item" else "Add New",
        onClick = viewModel::addLine,
        enabled = state.canAddLine,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** The pending lines: Item / Qty (+unit) / Rate / Total, with edit + delete. */
@Composable
private fun LabourLinesList(
    lines: List<LabourLine>,
    editingIndex: Int?,
    total: Double,
    onEdit: (Int) -> Unit,
    onRemove: (Int) -> Unit,
) {
    // The foot sums the Quantity column beside the money (web 182ed65e).
    val totalQty = lines.sumOf { it.qtyValue }
    Column(modifier = Modifier.fillMaxWidth()) {
        lines.forEachIndexed { index, line ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.appColors.divider)
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = line.item.name,
                        style = MaterialTheme.typography.bodyMedium,
                        // The row being edited is called out in primary ink.
                        color = if (index == editingIndex) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                    )
                    Text(
                        text = "${AmountFormat.format(line.qtyValue)}" +
                            line.item.unit.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty() +
                            " × ${AmountFormat.format(line.priceValue)} = ${AmountFormat.format(line.amount)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { onEdit(index) }) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = { onRemove(index) }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
        HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.outline)
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Total Tk.", fontWeight = AppFontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = "Qty ${AmountFormat.format(totalQty)}",
                    fontWeight = AppFontWeight.Bold,
                )
                Text(AmountFormat.format(total), fontWeight = AppFontWeight.Bold)
            }
        }
    }
}

private fun showDatePicker(
    context: Context,
    current: SimpleDate,
    onPicked: (SimpleDate) -> Unit,
) = com.example.cashbookbd.ui.components.showDatePicker(context, current, onPicked)
