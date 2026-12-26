package com.example.cashbookbd.ui.invoice

import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.invoice.InvoiceForms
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
import android.content.Context
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import com.example.cashbookbd.ui.components.Card
import androidx.compose.material3.Switch
import com.example.cashbookbd.ui.components.AppLoader
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.example.cashbookbd.R
import com.example.cashbookbd.ui.components.SecondaryButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.FormBarFigure
import com.example.cashbookbd.ui.components.FormBottomBar
import com.example.cashbookbd.ui.components.FormHeroFigure
import com.example.cashbookbd.ui.components.HeroSheet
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
    orderId: String = "",
    orderNo: String = "",
    viewModel: InvoiceFormViewModel = viewModel(
        factory = InvoiceFormViewModel.provideFactory(LocalContext.current, invoiceKey, orderId, orderNo)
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

    var openVoucher by remember { mutableStateOf<com.example.cashbookbd.ui.components.VoucherRef?>(null) }
    openVoucher?.let { voucher ->
        com.example.cashbookbd.ui.components.VoucherViewDialog(
            voucher = voucher,
            onDismiss = { openVoucher = null },
        )
    }

    // Forms Setup's Partner: this visit belongs to the Company Scheme sale form.
    LaunchedEffect(state.redirectRoute) {
        val route = state.redirectRoute ?: return@LaunchedEffect
        viewModel.onRedirectHandled()
        navController.navigate(route) {
            popUpTo(Routes.INVOICE_VIEW) { inclusive = true }
        }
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
                    color = MaterialTheme.appColors.textMuted,
                    textAlign = TextAlign.Center,
                )
            }
            return@AuthenticatedShell
        }

        // Design C: the invoice total rides the blue zone, the fields sit on
        // the sheet, and Save is pinned in the bar with what is still due.
        HeroSheet(
            modifier = Modifier.fillMaxSize(),
            hero = { FormHeroFigure(figure = AmountFormat.format(state.total), caption = "Invoice total") },
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ScreenGutter, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.field),
            ) {
                // Forms Setup "Both": this is the Order Management form; the row
                // swaps to the Tiles one. Returns and the order-raised sale have none.
                if (invoiceKey == "sales" || invoiceKey == "purchase") {
                    InvoiceWorkflowSwitchRow(
                        sales = invoiceKey == "sales",
                        current = InvoiceWorkflow.ORDER,
                        hidden = state.editingVrNo != null || state.editLoading ||
                            orderId.isNotBlank() || state.order != null,
                        navController = navController,
                    )
                }
                if (state.editLoading) {
                    com.example.cashbookbd.ui.components.FieldHint(text = "Loading the voucher…")
                }
                state.editingVrNo?.let { vrNo ->
                    com.example.cashbookbd.ui.components.FieldHint(text = com.example.cashbookbd.navigation.VoucherEdit.note(vrNo))
                }

                state.order?.let { SalesOrderBanner(it) }

                // ---- Who and when ----
                val sales = InvoiceForms.byKey(invoiceKey)?.kind == com.example.cashbookbd.invoice.InvoiceKind.SALES
                val suggestPath = if (sales) {
                    com.example.cashbookbd.data.repository.SUGGESTIONS_SALES
                } else {
                    com.example.cashbookbd.data.repository.SUGGESTIONS_PURCHASE
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        SearchableLedgerDropdown(
                            selectedLedger = state.party?.let { LedgerDropdownItem(it.id.toIntOrNull() ?: 0, it.name, null) },
                            onLedgerSelected = { viewModel.onPartySelected(TxnSelection(it.id.toString(), it.name)) },
                            searchLedgers = viewModel::searchAccounts,
                            label = state.partyLabel,
                            // The customer belongs to the order that brought them in.
                            enabled = state.order == null,
                        )
                    }
                    // Web QuickCustomerModal: a new customer / supplier, picked at once.
                    QuickAddPartyButton(
                        supplier = !sales,
                        onSaved = viewModel::onPartySelected,
                        enabled = state.order == null,
                    )
                }

                // Every variant but Electronics sales takes a vehicle number (web).
                // Essential (Trading) offers the numbers typed before (web datalist).
                if (state.showVehicleNumber) {
                    if (state.isTrading) {
                        SuggestTextField(
                            value = state.vehicleNumber,
                            onValueChange = viewModel::onVehicleNumberChange,
                            label = "Vehicle Number",
                            path = suggestPath,
                            field = "vehicle_no",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        AppTextField(
                            value = state.vehicleNumber,
                            onValueChange = viewModel::onVehicleNumberChange,
                            label = "Vehicle Number",
                            imeAction = ImeAction.Next,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                if (state.isTrading) {
                    TradingHeaderFields(state = state, viewModel = viewModel)
                }

                if (state.showInvoiceNo) {
                    AppTextField(
                        value = state.invoiceNo,
                        onValueChange = viewModel::onInvoiceNoChange,
                        label = if (state.showInvoiceDate) "Invoice No" else "Supplier Invoice No (optional)",
                        imeAction = ImeAction.Next,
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

                // ---- What ----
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

                // ---- Payment ----
                // Electronics sales' extra charges fold into the payable total.
                if (state.showExtraCharges) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                        AppTextField(
                            value = state.serviceCharge,
                            onValueChange = viewModel::onServiceChargeChange,
                            label = "Service Charge",
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next,
                            modifier = Modifier.weight(1f),
                        )
                        AppTextField(
                            value = state.tdsAmount,
                            onValueChange = viewModel::onTdsAmountChange,
                            label = "TDS",
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    AppTextField(
                        value = state.transportationAmt,
                        onValueChange = viewModel::onTransportationChange,
                        label = "Transportation",
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                    AppTextField(
                        value = state.amount,
                        onValueChange = viewModel::onAmountChange,
                        label = "0",
                        caption = state.amountLabel,
                        textAlign = TextAlign.End,
                        // A Cash (17) party locks the auto-computed figure.
                        enabled = !state.amountLocked,
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next,
                        modifier = Modifier.weight(1f),
                    )
                    AppTextField(
                        value = state.discount,
                        onValueChange = viewModel::onDiscountChange,
                        label = "0",
                        caption = "Discount",
                        textAlign = TextAlign.End,
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next,
                        modifier = Modifier.weight(1f),
                    )
                }

                // Every variant offers the notes written before (web datalist).
                SuggestTextField(
                    value = state.notes,
                    onValueChange = viewModel::onNotesChange,
                    label = "Notes",
                    path = suggestPath,
                    field = "notes",
                    imeAction = ImeAction.Done,
                    modifier = Modifier.fillMaxWidth(),
                )

                // Web SalesBalanceSummary, behind Branch Edit's switch: the party's
                // balance before this bill, and where it stands after it.
                if (state.showBalanceSummary) {
                    TilesTotalPanel(
                        terms = listOf(
                            "Previous Balance" to state.previousBalance,
                            "Current Invoice" to state.billAmount,
                            "Discount" to (state.discount.toDoubleOrNull() ?: 0.0),
                            (if (sales) "Received Amount" else "Payment Amount") to (state.amount.toDoubleOrNull() ?: 0.0),
                        ),
                        total = state.balanceTotal(sales),
                    )
                }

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

                // Who wrote the loaded invoice, and who approved it (web VoucherAudit).
                if (state.editingVrNo != null) {
                    VoucherAuditFooter(audit = state.audit)
                }
            }

            // Outside the scroll, so the result of a save is never off-screen.
            com.example.cashbookbd.ui.components.FormMessage(
                text = state.message,
                isError = state.isError,
                modifier = Modifier.padding(horizontal = ScreenGutter, vertical = 8.dp),
            )

            // The voucher just saved, shown in the popup until the next entry starts.
            state.savedVoucher?.let { voucher ->
                SecondaryButton(
                    text = stringResource(R.string.voucher_view_open),
                    onClick = { openVoucher = voucher },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ScreenGutter, vertical = 4.dp),
                )
            }

            FormBottomBar(
                summary = {
                    // While Save is off, the bar names what it is waiting for.
                    val missing = state.saveBlocker()
                    if (missing != null) {
                        FormBarFigure(label = missing, value = "")
                    } else if (state.party?.id == "17" || InvoiceForms.byKey(invoiceKey)?.isReturn == true) {
                        // A cash party's amount is rounded by the view model and a return's
                        // amount is a refund: a screen-computed "Due" would be a wrong figure.
                    } else {
                        val due = state.total + state.extraChargesTotal -
                            (state.discount.toDoubleOrNull() ?: 0.0) - (state.amount.toDoubleOrNull() ?: 0.0)
                        FormBarFigure(label = "Due", value = AmountFormat.format(due.coerceAtLeast(0.0)))
                    }
                },
            ) {
                PrimaryButton(
                    text = if (state.editingVrNo != null) "Update Invoice" else "Save Invoice",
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
 * What [InvoiceFormUiState.canSubmit] is still waiting for, named by the
 * field's own label; null when nothing the user can fill is missing. Mirrors
 * that rule, adds none.
 */
private fun InvoiceFormUiState.saveBlocker(): String? = when {
    canSubmit || isSubmitting || editLoading -> null
    party == null -> partyLabel
    lines.isEmpty() -> "Add Product"
    isInstallment && (installmentAmount.toDoubleOrNull() ?: 0.0) <= 0.0 -> "Installment Amount"
    isInstallment && (installmentsNo.toIntOrNull() ?: 0) <= 0 -> "Installments No."
    else -> null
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
    if (state.editingVrNo != null && state.salesOrder != null) {
        // A saved invoice stays on its order.
        AppTextField(
            value = state.salesOrder.orderNumber,
            onValueChange = {},
            label = "Sales Order",
            enabled = false,
            modifier = Modifier.fillMaxWidth(),
        )
    } else if (state.showSalesOrderPicker) {
        SearchableSelectDropdown(
            selected = state.salesOrder?.let { SelectorOption(it.id, it.orderNumber, it.customerName) },
            onSelected = viewModel::onSalesOrderSelected,
            search = viewModel::searchSalesOrders,
            onCleared = viewModel::onSalesOrderCleared,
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
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.field)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Switch(checked = state.isInstallment, onCheckedChange = viewModel::onInstallmentToggle)
            Text("Installment Sale", style = MaterialTheme.typography.bodyLarge)
        }

        if (state.isInstallment) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                AppTextField(
                    value = state.installmentAmount,
                    onValueChange = viewModel::onInstallmentAmountChange,
                    label = "Installment Amount",
                    imeAction = ImeAction.Next,
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
                AppTextField(
                    value = state.installmentsNo,
                    onValueChange = viewModel::onInstallmentsNoChange,
                    label = "Installments No.",
                    imeAction = ImeAction.Done,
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

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Switch(checked = state.isEarlyPayment, onCheckedChange = viewModel::onEarlyPaymentToggle)
                Text("Early Payment", style = MaterialTheme.typography.bodyLarge)
            }

            if (state.isEarlyPayment) {
                AppTextField(
                    value = state.earlyDiscount,
                    onValueChange = viewModel::onEarlyDiscountChange,
                    label = "Early Discount",
                    imeAction = ImeAction.Done,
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
        verticalArrangement = Arrangement.spacedBy(Spacing.field),
    ) {
        Text("Add Product", style = MaterialTheme.typography.titleSmall, fontWeight = AppFontWeight.SemiBold)

        val order = state.order
        if (order != null) {
            // Only this order's products, each with what is left of it.
            val options = order.items.map {
                SelectorOption(it.productId, "${com.example.cashbookbd.core.ProductLabel.of(it.code, it.name)} (${AmountFormat.format(it.remaining)} ${it.unit})")
            }
            AppSelectDropdown(
                label = "Select Product",
                options = options,
                selected = options.firstOrNull { it.id == state.selectedProduct?.id },
                onSelected = viewModel::onOrderProductSelected,
            )
        } else {
            SearchableSelectDropdown(
                selected = state.selectedProduct?.let {
                    SelectorOption(it.id, it.dropdownLabel, it.unit)
                },
                onSelected = onProductSelected,
                search = searchProducts,
                label = "Select Product",
                emptyText = "No product found",
            )
        }

        // Electronics (Computer and Accessories) sales take an optional IMEI/serial.
        if (state.isElectronics) {
            AppTextField(
                value = state.serialNo,
                onValueChange = onSerialNoChange,
                label = "Serial No (optional)",
                imeAction = ImeAction.Next,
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
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                AppTextField(
                    value = state.bag,
                    onValueChange = viewModel::onBagChange,
                    label = "Bag Number",
                    imeAction = ImeAction.Next,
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
                imeAction = ImeAction.Next,
                enabled = state.varianceEnabled,
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
            AppTextField(
                value = state.qty,
                onValueChange = onQtyChange,
                label = "Qty" + state.selectedProduct?.unit?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty(),
                imeAction = ImeAction.Next,
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.weight(1f),
            )
            AppTextField(
                value = state.price,
                onValueChange = onPriceChange,
                label = "Price",
                enabled = order == null,
                imeAction = ImeAction.Done,
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.weight(1f),
            )
        }

        if (order != null) {
            com.example.cashbookbd.ui.components.FieldHint(text = androidx.compose.ui.res.stringResource(com.example.cashbookbd.R.string.tiles_rate_fixed_by_order))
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
    Column(modifier = Modifier.fillMaxWidth()) {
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

/**
 * The web's InvoiceWorkflowSwitch, at the top of Sales / Purchase Invoice when
 * Branch Setup -> Forms Setup is "Both — choose per invoice" for that side:
 * Order Management (this form) or Tiles & Sanitary (TilesInvoiceScreen), the
 * current one lit. Picking the other opens that screen in this one's place, as
 * a fresh invoice. Shown on new invoices only ([hidden] while editing): the
 * server refuses an update sent from the other form.
 */
@Composable
internal fun InvoiceWorkflowSwitchRow(
    sales: Boolean,
    current: String,
    hidden: Boolean,
    navController: NavHostController,
) {
    val context = LocalContext.current
    val api = remember { com.example.cashbookbd.di.ServiceLocator.provideWebApi(context.applicationContext) }
    val session by remember {
        com.example.cashbookbd.di.ServiceLocator.provideSessionManager(context.applicationContext)
    }.state.collectAsStateWithLifecycle()
    var variants by remember { mutableStateOf(InvoiceVariantCache.value) }
    LaunchedEffect(session.settings?.branchId) {
        variants = InvoiceVariantCache.load(api, session.settings?.branchId)
    }
    val both = if (sales) variants?.salesBoth == true else variants?.purchaseBoth == true
    if (hidden || !both) return

    val tilesRoute = if (sales) {
        com.example.cashbookbd.navigation.ParityRoutes.TILES_SALES
    } else {
        com.example.cashbookbd.navigation.ParityRoutes.TILES_PURCHASE
    }
    // The pattern the current screen is registered under, for popUpTo.
    val currentRoute = if (current == InvoiceWorkflow.TILES) tilesRoute else Routes.INVOICE_VIEW
    fun routeOf(workflow: String): String =
        if (workflow == InvoiceWorkflow.TILES) tilesRoute else Routes.invoiceView(if (sales) "sales" else "purchase")

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Invoice Form",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = AppFontWeight.SemiBold,
            color = MaterialTheme.appColors.textMuted,
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(InvoiceWorkflow.ORDER, InvoiceWorkflow.TILES).forEach { workflow ->
                com.example.cashbookbd.ui.components.FilterChip(
                    selected = workflow == current,
                    onClick = {
                        if (workflow != current) {
                            navController.navigate(routeOf(workflow)) {
                                popUpTo(currentRoute) { inclusive = true }
                            }
                        }
                    },
                    label = {
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            Text(
                                text = InvoiceWorkflow.label(workflow),
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                            Text(
                                text = InvoiceWorkflow.variantLabel(workflow),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                            )
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Text(
            text = "Switching starts a new invoice. Edit an existing one from its report.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.appColors.textMuted,
        )
    }
}

private fun showDatePicker(
    context: Context,
    current: com.example.cashbookbd.ui.reports.model.SimpleDate,
    onPicked: (com.example.cashbookbd.ui.reports.model.SimpleDate) -> Unit,
) = com.example.cashbookbd.ui.components.showDatePicker(context, current, onPicked)
