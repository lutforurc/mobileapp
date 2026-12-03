package com.example.cashbookbd.ui.invoice

import com.example.cashbookbd.ui.components.UnsavedChangesGuard
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.muted
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.AppFontWeight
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
import android.app.DatePickerDialog
import android.content.Context
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import com.example.cashbookbd.ui.components.Card
import androidx.compose.material3.Switch
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.FieldButton
import com.example.cashbookbd.data.repository.TxnSelection
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.components.SearchableLedgerDropdown
import com.example.cashbookbd.ui.components.SearchableSelectDropdown
import com.example.cashbookbd.ui.components.StockShortageDialog
import com.example.cashbookbd.ui.invoice.model.InvoiceLine
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.core.AmountFormat

/**
 * A Sales/Purchase invoice entry form: a party (customer/supplier), a running
 * list of product lines (product search + qty + price), and the paid/received
 * amount, discount and notes. The server derives the date, contra legs and
 * voucher number. Unsupported invoice types show a "coming soon" message.
 */
@Composable
fun InvoiceFormScreen(
    invoiceKey: String,
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: InvoiceFormViewModel = viewModel(
        factory = InvoiceFormViewModel.provideFactory(LocalContext.current, invoiceKey)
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

    // The stock-shortage question: nothing saved, nothing wrong — the server
    // listed what is short and waits for the seller's answer. Where the branch
    // blocks, the same figures appear with no way to continue.
    state.stockShortage?.let { warning ->
        StockShortageDialog(
            warning = warning,
            action = "sell",
            onCancel = viewModel::dismissShortage,
            onContinue = viewModel::confirmShortage,
        )
    }

    UnsavedChangesGuard(dirty = !state.isSubmitting && (state.lines.isNotEmpty() || state.notes.isNotBlank()))

    AuthenticatedShell(
        title = state.title,
        currentRoute = Routes.INVOICES,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        if (!state.isSupported) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = "This invoice form isn't available in the mobile app yet.",
                    color = MaterialTheme.appColors.textOnScreenMuted,
                    textAlign = TextAlign.Center,
                )
            }
            return@AuthenticatedShell
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenGutter, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.editLoading) {
                com.example.cashbookbd.ui.components.FieldHint(text = "Loading the voucher…")
            }
            state.editingVrNo?.let { vrNo ->
                com.example.cashbookbd.ui.components.FieldHint(text = com.example.cashbookbd.navigation.VoucherEdit.note(vrNo))
            }
            SearchableLedgerDropdown(
                selectedLedger = state.party?.let { LedgerDropdownItem(it.id.toIntOrNull() ?: 0, it.name, null) },
                onLedgerSelected = { viewModel.onPartySelected(TxnSelection(it.id.toString(), it.name)) },
                searchLedgers = viewModel::searchAccounts,
                label = state.partyLabel,
            )

            // Every variant but Electronics sales takes a vehicle number (web).
            if (state.showVehicleNumber) {
                AppTextField(
                    value = state.vehicleNumber,
                    onValueChange = viewModel::onVehicleNumberChange,
                    label = "Vehicle Number",
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (state.isTrading) {
                TradingHeaderFields(state = state, viewModel = viewModel)
            }

            if (state.showInvoiceNo) {
                AppTextField(
                    value = state.invoiceNo,
                    onValueChange = viewModel::onInvoiceNoChange,
                    label = if (state.showInvoiceDate) "Invoice No" else "Supplier Invoice No (optional)",
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (state.showInvoiceDate) {
                FieldButton(
                    text = "Invoice Date: ${state.invoiceDate.toDisplay()}",
                    onClick = { showDatePicker(context, state.invoiceDate, viewModel::onInvoiceDateChange) },
                    icon = Icons.Filled.DateRange,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Electronics sales' extra charges fold into the payable total.
            if (state.showExtraCharges) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppTextField(
                        value = state.serviceCharge,
                        onValueChange = viewModel::onServiceChargeChange,
                        label = "Service Charge",
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.weight(1f),
                    )
                    AppTextField(
                        value = state.tdsAmount,
                        onValueChange = viewModel::onTdsAmountChange,
                        label = "TDS",
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.weight(1f),
                    )
                }
                AppTextField(
                    value = state.transportationAmt,
                    onValueChange = viewModel::onTransportationChange,
                    label = "Transportation",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppTextField(
                    value = state.amount,
                    onValueChange = viewModel::onAmountChange,
                    label = state.amountLabel,
                    // A Cash (17) party locks the auto-computed figure.
                    enabled = !state.amountLocked,
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
                AppTextField(
                    value = state.discount,
                    onValueChange = viewModel::onDiscountChange,
                    label = "Discount",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
            }

            AppTextField(
                value = state.notes,
                onValueChange = viewModel::onNotesChange,
                label = "Notes",
                modifier = Modifier.fillMaxWidth(),
            )

            // Trading's invoice-level tracked product: which product this
            // invoice counts against. Hidden for the cash customer and when
            // the branch tracks nothing — the web's own two rules.
            if (state.isTrading && state.trackedProducts.isNotEmpty() &&
                state.party?.id != "17"
            ) {
                AppSelectDropdown(
                    label = "Select Product (Optional)",
                    options = state.trackedProducts,
                    selected = state.trackedProduct,
                    onSelected = viewModel::onTrackedProductSelected,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (state.showInstallment) {
                InstallmentSection(state = state, viewModel = viewModel)
            }

            PrimaryButton(
                text = if (state.editingVrNo != null) "Update Invoice" else "Save Invoice",
                onClick = viewModel::submit,
                enabled = state.canSubmit,
                isLoading = state.isSubmitting,
                modifier = Modifier.fillMaxWidth(),
            )

            com.example.cashbookbd.ui.components.FormMessage(
                text = state.message,
                isError = state.isError,
                modifier = Modifier.fillMaxWidth(),
            )

            // The product picker sits below the invoice itself: the invoice
            // fields are what the user came for, adding items is the side task.
            ProductEntry(
                state = state,
                viewModel = viewModel,
                onProductSelected = viewModel::onProductSelected,
                searchProducts = viewModel::searchProducts,
                onQtyChange = viewModel::onQtyChange,
                onPriceChange = viewModel::onPriceChange,
                onSerialNoChange = viewModel::onSerialNoChange,
                onAdd = viewModel::addLine,
            )

            if (state.lines.isNotEmpty()) {
                LinesList(lines = state.lines, onRemove = viewModel::removeLine, total = state.total)
            }
        }
    }
}

/**
 * Trading invoice-level extras: vehicle number and the purchase/sales order
 * pickers. Selecting a sales order auto-fills the customer and the entry line.
 */
@Composable
private fun TradingHeaderFields(state: InvoiceFormUiState, viewModel: InvoiceFormViewModel) {
    SearchableSelectDropdown(
        selected = state.purchaseOrder?.let { SelectorOption(it.id, it.orderNumber, it.customerName) },
        onSelected = viewModel::onPurchaseOrderSelected,
        search = viewModel::searchPurchaseOrders,
        label = "Purchase Order",
        placeholder = "Type 3+ chars to search…",
        emptyText = "No order found",
    )
    if (state.showSalesOrderPicker) {
        SearchableSelectDropdown(
            selected = state.salesOrder?.let { SelectorOption(it.id, it.orderNumber, it.customerName) },
            onSelected = viewModel::onSalesOrderSelected,
            search = viewModel::searchSalesOrders,
            label = "Sales Order",
            placeholder = "Type 3+ chars to search…",
            emptyText = "No order found",
        )
    }
}

/**
 * Electronics installment plan: a toggle that reveals amount, count, an optional
 * start date, and an early-payment sub-section. Mirrors the web's Installment
 * Sale popup; the server only requires amount and count.
 */
@Composable
private fun InstallmentSection(state: InvoiceFormUiState, viewModel: InvoiceFormViewModel) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = state.isInstallment, onCheckedChange = viewModel::onInstallmentToggle)
            Text("Installment Sale", style = MaterialTheme.typography.bodyLarge)
        }

        if (state.isInstallment) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTextField(
                    value = state.installmentAmount,
                    onValueChange = viewModel::onInstallmentAmountChange,
                    label = "Installment Amount",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
                AppTextField(
                    value = state.installmentsNo,
                    onValueChange = viewModel::onInstallmentsNoChange,
                    label = "Installments No.",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f),
                )
            }

            FieldButton(
                text = "Start Date: ${state.installmentStartDate?.toDisplay() ?: "Auto (next month)"}",
                onClick = {
                    showDatePicker(
                        context,
                        state.installmentStartDate ?: com.example.cashbookbd.ui.reports.model.SimpleDate.today(),
                        viewModel::onInstallmentStartDate,
                    )
                },
                icon = Icons.Filled.DateRange,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = state.isEarlyPayment, onCheckedChange = viewModel::onEarlyPaymentToggle)
                Text("Early Payment", style = MaterialTheme.typography.bodyLarge)
            }

            if (state.isEarlyPayment) {
                AppTextField(
                    value = state.earlyDiscount,
                    onValueChange = viewModel::onEarlyDiscountChange,
                    label = "Early Discount",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.fillMaxWidth(),
                )
                FieldButton(
                    text = "Early Payment Date: ${state.earlyPaymentDate?.toDisplay() ?: "—"}",
                    onClick = {
                        showDatePicker(
                            context,
                            state.earlyPaymentDate ?: com.example.cashbookbd.ui.reports.model.SimpleDate.today(),
                            viewModel::onEarlyPaymentDate,
                        )
                    },
                    icon = Icons.Filled.DateRange,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ProductEntry(
    state: InvoiceFormUiState,
    viewModel: InvoiceFormViewModel,
    onProductSelected: (SelectorOption) -> Unit,
    searchProducts: suspend (String) -> com.example.cashbookbd.core.Resource<List<SelectorOption>>,
    onQtyChange: (String) -> Unit,
    onPriceChange: (String) -> Unit,
    onSerialNoChange: (String) -> Unit,
    onAdd: () -> Unit,
) {
    // No Card here — the product entry sits directly on the screen background.
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Add Product", style = MaterialTheme.typography.titleSmall, fontWeight = AppFontWeight.SemiBold)

        SearchableSelectDropdown(
            selected = state.selectedProduct?.let {
                SelectorOption(it.id, it.dropdownLabel, it.unit)
            },
            onSelected = onProductSelected,
            search = searchProducts,
            label = "Select Product",
            emptyText = "No product found",
        )

        // Electronics (Computer and Accessories) sales take an optional IMEI/serial.
        if (state.isElectronics) {
            AppTextField(
                value = state.serialNo,
                onValueChange = onSerialNoChange,
                label = "Serial No (optional)",
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Every web variant carries a per-line warehouse (returns post `godown`).
        AppSelectDropdown(
            label = "Warehouse",
            options = state.warehouses,
            selected = state.selectedWarehouse,
            onSelected = viewModel::onWarehouseSelected,
            placeholder = "Not Applicable",
        )

        if (state.isTrading) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTextField(
                    value = state.bag,
                    onValueChange = viewModel::onBagChange,
                    label = "Bag Number",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
                Box(modifier = Modifier.weight(1f)) {
                    AppSelectDropdown(
                        label = "Variance Type",
                        options = VARIANCE_TYPES,
                        selected = state.varianceType,
                        onSelected = viewModel::onVarianceTypeSelected,
                    )
                }
            }
            AppTextField(
                value = state.variance,
                onValueChange = viewModel::onVarianceChange,
                label = "Weight Variance",
                enabled = state.varianceEnabled,
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppTextField(
                value = state.qty,
                onValueChange = onQtyChange,
                label = "Qty" + state.selectedProduct?.unit?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty(),
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.weight(1f),
            )
            AppTextField(
                value = state.price,
                onValueChange = onPriceChange,
                label = "Price",
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.weight(1f),
            )
        }

        PrimaryButton(
            text = "Add Item",
            onClick = onAdd,
            enabled = state.canAddLine,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun LinesList(lines: List<InvoiceLine>, onRemove: (Int) -> Unit, total: Double) {
    // The foot sums the Quantity column beside the money (web 182ed65e).
    val totalQty = lines.sumOf { it.qty }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            lines.forEachIndexed { index, line ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.appColors.divider)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(line.product.rowLabel, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                        Text(
                            text = "${AmountFormat.format(line.qty)} × ${AmountFormat.format(line.price)} = ${AmountFormat.format(line.amount)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (line.serialNo.isNotBlank()) {
                            Text(
                                text = "Serial: ${line.serialNo}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        val lineExtras = buildList {
                            if (line.warehouseName.isNotBlank()) add(line.warehouseName)
                            if (line.bag.isNotBlank()) add("Bag ${line.bag}")
                            if (line.variance.isNotBlank() && line.varianceType.isNotBlank()) {
                                add("Var ${line.varianceType}${line.variance}")
                            }
                        }
                        if (lineExtras.isNotEmpty()) {
                            Text(
                                text = lineExtras.joinToString("  •  "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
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
                    Text(
                        text = "Qty ${AmountFormat.format(totalQty)}",
                        fontWeight = AppFontWeight.Bold,
                    )
                    Text(AmountFormat.format(total), fontWeight = AppFontWeight.Bold)
                }
            }
        }
    }
}

private fun showDatePicker(
    context: Context,
    current: com.example.cashbookbd.ui.reports.model.SimpleDate,
    onPicked: (com.example.cashbookbd.ui.reports.model.SimpleDate) -> Unit,
) = com.example.cashbookbd.ui.components.showDatePicker(context, current, onPicked)
