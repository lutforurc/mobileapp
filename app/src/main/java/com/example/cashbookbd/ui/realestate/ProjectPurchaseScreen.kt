package com.example.cashbookbd.ui.realestate

import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.components.showDatePicker
import android.content.Context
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
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.example.cashbookbd.data.repository.ProjectPurchaseLine
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SearchableLedgerDropdown
import com.example.cashbookbd.ui.components.SearchableSelectDropdown
import com.example.cashbookbd.ui.components.TutorialScreens
import com.example.cashbookbd.ui.components.TutorialVideoLink
import com.example.cashbookbd.ui.components.VoucherSearchRow
import com.example.cashbookbd.ui.reports.PickerField
import com.example.cashbookbd.ui.reports.ReportColWidth
import com.example.cashbookbd.ui.reports.ReportColumn
import com.example.cashbookbd.ui.reports.ReportTable
import com.example.cashbookbd.ui.reports.ReportTableCell
import com.example.cashbookbd.ui.reports.cellText
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors

/**
 * Project Purchase — the construction purchase invoice with Building in place
 * of Warehouse (this branch has no warehouses, and two location dropdowns side
 * by side would blur). Every product row carries its project and building; the
 * server writes one Purchase ledger line per building, keeps the stock, and
 * picks the voucher shape (cash / credit / partial) itself.
 */
@Composable
fun ProjectPurchaseScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    /** Set when opened from the Orders list's bag icon. */
    orderId: String? = null,
    viewModel: ProjectPurchaseViewModel = viewModel(
        factory = ProjectPurchaseViewModel.provideFactory(androidx.compose.ui.platform.LocalContext.current, orderId),
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val ledgerRepository = remember { ServiceLocator.provideLedgerRepository(context.applicationContext) }

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }
    LaunchedEffect(state.actionMessage) {
        val message = state.actionMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.onActionMessageShown()
    }

    AuthenticatedShell(
        title = "Project Purchase",
        currentRoute = Routes.REAL_ESTATE,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
        actions = { TutorialVideoLink(screenKey = TutorialScreens.PROJECT_PURCHASE) },
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(
                    text = "A purchase invoice whose every product row says which project — " +
                        "and building — the material is for. The ledger, stock and payment " +
                        "shapes are the server's business.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.appColors.textOnScreenMuted,
                )
                Spacer(Modifier.height(10.dp))

                VoucherSearchRow(
                    query = state.searchQuery,
                    onQuery = viewModel::onSearchQuery,
                    onSearch = viewModel::onSearch,
                    isSearching = state.isSearching,
                )
                state.editingVrNo?.let { vrNo ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Editing voucher $vrNo — Save becomes Update and rewrites it in place.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.appColors.textOnScreenMuted,
                    )
                }

                Spacer(Modifier.height(12.dp))
                state.ddlError?.let { error ->
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.onBackground,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    LinkButton(text = "Retry", onClick = viewModel::loadDdls)
                    Spacer(Modifier.height(8.dp))
                }

                // ---- Invoice header ----
                SearchableLedgerDropdown(
                    selectedLedger = state.supplier,
                    onLedgerSelected = viewModel::onSupplierSelected,
                    searchLedgers = { query -> ledgerRepository.searchLedgers(query, acType = "3") },
                    label = "Supplier",
                    placeholder = "Type to search supplier…",
                    modifier = Modifier.fillMaxWidth(),
                )
                if (state.orderId.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Purchase Order: ${state.orderNumber}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = AppFontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Spacer(Modifier.height(10.dp))
                // Notes finishes the supplier's row; the invoice's own number
                // and date then start the next one together, which is the order
                // they are read off the supplier's bill in (web 234df22).
                AppTextField(
                    value = state.notes,
                    onValueChange = viewModel::onNotes,
                    label = "Notes",
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                    AppTextField(
                        value = state.invoiceNo,
                        onValueChange = viewModel::onInvoiceNo,
                        label = "Invoice No",
                        modifier = Modifier.weight(1f),
                    )
                    PickerField(
                        label = "Invoice Date",
                        value = SimpleDate.fromApi(state.invoiceDate)?.toDisplay().orEmpty(),
                        trailingIcon = Icons.Filled.DateRange,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            showInvoiceDatePicker(context, state.invoiceDate) { picked ->
                                viewModel.onInvoiceDate(picked)
                            }
                        },
                    )
                }
                Spacer(Modifier.height(10.dp))
                AppTextField(
                    value = state.vehicleNo,
                    onValueChange = viewModel::onVehicleNo,
                    label = "Vehicle No",
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                    AppTextField(
                        value = state.discount,
                        onValueChange = viewModel::onDiscount,
                        label = "Discount",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                    AppTextField(
                        value = state.paid,
                        onValueChange = viewModel::onPaid,
                        label = "Paid",
                        caption = if (state.isCashSupplier) "A cash purchase is paid in full." else "",
                        enabled = !state.isCashSupplier,
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(6.dp))
                // Two figures of the same weight, not a total with the due in
                // small print beside it — what is still owed is read as often
                // as what the invoice came to (web dbcf0fc).
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Total Tk.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.appColors.textOnScreenMuted,
                        )
                        Text(
                            text = AmountFormat.format(state.total),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = AppFontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Due Tk.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.appColors.textOnScreenMuted,
                        )
                        Text(
                            text = AmountFormat.format(state.due),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = AppFontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // ---- Product line ----
                AppSelectDropdown(
                    label = "Project",
                    options = state.projects,
                    selected = state.projects.firstOrNull { it.id == state.projectId },
                    onSelected = viewModel::onProjectSelected,
                    placeholder = if (state.isLoadingDdls) "Loading…" else "Select project",
                )
                Spacer(Modifier.height(10.dp))
                AppSelectDropdown(
                    label = "Building",
                    options = purchaseBuildingOptions(state.buildings),
                    selected = purchaseBuildingOptions(state.buildings).firstOrNull { it.id == state.buildingId },
                    onSelected = viewModel::onBuildingSelected,
                    enabled = state.projectId.isNotBlank(),
                    placeholder = "Whole project (no single building)",
                )
                Spacer(Modifier.height(10.dp))
                SearchableSelectDropdown(
                    selected = state.productId.takeIf { it.isNotBlank() }
                        ?.let { SelectorOption(id = it, label = state.productName) },
                    onSelected = viewModel::onProductSelected,
                    search = viewModel::searchProducts,
                    label = "Product",
                    placeholder = "Type to search product…",
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                    AppTextField(
                        value = state.qty,
                        onValueChange = viewModel::onQty,
                        label = "Quantity",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                    AppTextField(
                        value = state.price,
                        onValueChange = viewModel::onPrice,
                        label = "Price",
                        caption = "Filled from the last purchase; change it if today differs.",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                    PrimaryButton(
                        text = if (state.isRowEditing) "Save Line" else "Add New",
                        onClick = viewModel::saveLine,
                        compact = true,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.isRowEditing) {
                        LinkButton(
                            text = "Cancel",
                            onClick = viewModel::cancelRowEdit,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        PrimaryButton(
                            text = when {
                                state.isSaving -> "Saving…"
                                state.editingVrNo != null -> "Update"
                                else -> "Save"
                            },
                            onClick = viewModel::save,
                            enabled = !state.isSaving,
                            isLoading = state.isSaving,
                            compact = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    LinkButton(
                        text = "Reset",
                        onClick = viewModel::resetAll,
                        modifier = Modifier.weight(0.7f),
                    )
                }

                if (state.hasLinesWithoutProject) {
                    // Order lines arrive with no project: pick Project / Building
                    // in the line form above, then put it on every line.
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Project / Building for all lines",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = AppFontWeight.SemiBold,
                        color = MaterialTheme.appColors.warning,
                    )
                    Text(
                        text = "Some lines have no project yet. Choose the project and building above, then press Apply to all lines.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.appColors.textOnScreenMuted,
                    )
                    Spacer(Modifier.height(6.dp))
                    PrimaryButton(
                        text = "Apply to all lines",
                        onClick = viewModel::applyProjectToAllLines,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Spacer(Modifier.height(16.dp))
                // Captured here: table render lambdas are not composable scopes.
                val editingTint = MaterialTheme.appColors.infoTint
                ReportTable(
                    columns = purchaseColumns(
                        editingRowKey = state.editingRowKey,
                        onEdit = viewModel::editRow,
                        onRemove = viewModel::removeRow,
                    ),
                    data = state.rows,
                    noDataMessage = "No products yet — Add New puts the form above into the invoice.",
                    rowBackground = { row, _ ->
                        if (row.key == state.editingRowKey) editingTint else null
                    },
                    scrollable = false,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Invoice Total",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = AppFontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = AmountFormat.format(state.total),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = AppFontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
            SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun purchaseBuildingOptions(buildings: List<SelectorOption>): List<SelectorOption> =
    remember(buildings) {
        listOf(SelectorOption(id = "", label = "Whole project (no single building)")) + buildings
    }

@Composable
private fun purchaseColumns(
    editingRowKey: String?,
    onEdit: (String) -> Unit,
    onRemove: (String) -> Unit,
): List<ReportColumn<ProjectPurchaseLine>> {
    val onScreen = MaterialTheme.colorScheme.onBackground
    // The tinted (row-under-edit) band is pale, where the on-teal ink washes out.
    val editingInk = MaterialTheme.colorScheme.onSurface
    fun ink(isEditing: Boolean) = if (isEditing) editingInk else onScreen
    return listOf(
        ReportColumn("Product", ReportColWidth.Weight(1f)) { row, _ ->
            ReportTableCell.Slot {
                Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp)) {
                    Text(
                        text = row.productName.ifBlank { "-" },
                        style = MaterialTheme.typography.bodySmall,
                        color = ink(row.key == editingRowKey),
                        maxLines = 2,
                    )
                    Text(
                        text = listOf(
                            row.projectName.ifBlank { "—" },
                            row.buildingName.ifBlank { "Whole project" },
                        ).joinToString(" / "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                }
            }
        },
        ReportColumn("Qty", ReportColWidth.Fixed(64.dp), TextAlign.End) { row, _ ->
            cellText(row.qty.ifBlank { "-" }, align = TextAlign.End, color = ink(row.key == editingRowKey))
        },
        ReportColumn("Rate", ReportColWidth.Fixed(76.dp), TextAlign.End) { row, _ ->
            cellText(
                AmountFormat.format(row.price.toDoubleOrNull() ?: 0.0),
                align = TextAlign.End,
                color = ink(row.key == editingRowKey),
            )
        },
        ReportColumn("Total", ReportColWidth.Fixed(92.dp), TextAlign.End) { row, _ ->
            val total = (row.qty.toDoubleOrNull() ?: 0.0) * (row.price.toDoubleOrNull() ?: 0.0)
            cellText(
                AmountFormat.format(total),
                align = TextAlign.End,
                color = ink(row.key == editingRowKey),
            )
        },
        ReportColumn("Action", ReportColWidth.Fixed(88.dp), TextAlign.Center) { row, _ ->
            ReportTableCell.Slot {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { onEdit(row.key) }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Edit this line",
                            tint = ink(row.key == editingRowKey),
                        )
                    }
                    IconButton(onClick = { onRemove(row.key) }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Remove this line",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
    )
}

/** Opens the platform date dialog on the held `YYYY-MM-DD` value (or today). */
private fun showInvoiceDatePicker(context: Context, current: String, onPicked: (String) -> Unit) {
    val initial = SimpleDate.fromApi(current) ?: SimpleDate.today()
    showDatePicker(context, initial) { onPicked(it.toApi()) }
}
