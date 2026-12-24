package com.example.cashbookbd.ui.inventory

import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.muted
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.AppFontWeight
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import com.example.cashbookbd.ui.components.Card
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
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.data.repository.BranchTransferLine
import com.example.cashbookbd.data.repository.MaterialIssueLine
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.FieldButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SearchableSelectDropdown
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.StockShortageDialog
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate

/**
 * One screen for the three inventory-movement entry forms (Branch Issue, Branch
 * Receive, Material Issue), parameterized by [formKey] into
 * [com.example.cashbookbd.inventory.InventoryForms]. Ports the web's Branch
 * Transfer / Warehouse Received / Material Issue pages: a header, a product
 * line editor collecting a pending batch, and one Save that posts the batch as
 * a real voucher.
 *
 * [editId] reopens a saved Branch Issue or Material Issue for correction (Save
 * becomes Update and posts to the update URL); [sourceTransferId] makes a
 * Branch Receive against that issue, its lines prefilled.
 */
@Composable
fun InventoryMovementScreen(
    formKey: String,
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    editId: Long? = null,
    sourceTransferId: Long? = null,
    viewModel: InventoryMovementViewModel = viewModel(
        key = "$formKey-${editId ?: ""}-${sourceTransferId ?: ""}",
        factory = InventoryMovementViewModel.provideFactory(
            LocalContext.current,
            formKey,
            editId = editId,
            sourceTransferId = sourceTransferId,
        )
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // A corrected voucher is read back where it was opened from (web
    // WarehouseTransfer.tsx:481-483, MaterialIssue.tsx:339-342).
    LaunchedEffect(state.closeAfterSave) {
        if (state.closeAfterSave) {
            state.message?.let {
                navController.previousBackStackEntry?.savedStateHandle?.set(Routes.CREATED_MESSAGE, it)
            }
            navController.popBackStack()
        }
    }

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    // Branch Issue's stock-shortage confirm: the server listed what's short and
    // waits for an explicit "transfer anyway" (re-posted with allow_negative).
    // The same dialog the sales forms ask with, so every screen asks the same
    // way and it is worded in one place.
    state.shortages?.let { warning ->
        StockShortageDialog(
            warning = warning,
            action = "transfer",
            onCancel = viewModel::dismissShortage,
            onContinue = viewModel::confirmShortage,
        )
    }

    AuthenticatedShell(
        title = if (state.isEditMode) "Edit ${state.title}" else state.title,
        // These forms live in the Invoice section of the drawer.
        currentRoute = Routes.INVOICES,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        if (!state.isSupported) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = "This form isn't available in the mobile app yet.",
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
            verticalArrangement = Arrangement.spacedBy(Spacing.field),
        ) {
            // Says which voucher is on screen — a form that looks blank but saves
            // over an existing one is how the wrong voucher gets rewritten.
            if (state.isEditMode) {
                Text(
                    text = "Editing ${state.editNo.ifBlank { "#${state.editId}" }}" +
                        if (state.isLoadingRecord) " — Loading…" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = AppFontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else if (state.sourceTransferId != null) {
                Text(
                    text = if (state.isLoadingRecord) "Loading the issue…"
                    else "Receiving against ${state.editNo.ifBlank { "#${state.sourceTransferId}" }}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = AppFontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            state.recordError?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }

            FieldButton(
                text = "${state.dateLabel}: ${state.date.toDisplay()}",
                onClick = { showDatePicker(context, state.date, viewModel::onDateChange) },
                icon = Icons.Filled.DateRange,
                modifier = Modifier.fillMaxWidth(),
            )

            if (state.isMaterial) {
                MaterialIssueHeader(state, viewModel)
            } else {
                BranchTransferHeaderFields(state, viewModel)
            }

            LineEntry(state, viewModel)

            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                SecondaryButton(
                    text = "Add Item",
                    onClick = viewModel::addLine,
                    enabled = state.canAdd,
                    icon = Icons.Filled.Add,
                    modifier = Modifier.weight(1f),
                )
                PrimaryButton(
                    text = if (state.isEditMode) "Update" else "Save",
                    onClick = viewModel::submit,
                    enabled = state.canSave,
                    isLoading = state.isSubmitting,
                    modifier = Modifier.weight(1f),
                )
            }

            state.message?.let { message ->
                Text(
                    text = message,
                    color = if (state.isError) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (state.transferLines.isNotEmpty()) {
                TransferLinesList(
                    lines = state.transferLines,
                    total = state.total,
                    onEdit = viewModel::editLine,
                    onRemove = viewModel::removeLine,
                )
            }
            if (state.materialLines.isNotEmpty()) {
                MaterialLinesList(
                    lines = state.materialLines,
                    onEdit = viewModel::editLine,
                    onRemove = viewModel::removeLine,
                )
            }
        }
    }
}

/** Branch Issue / Receive header: the two branch pickers and challan details. */
@Composable
private fun BranchTransferHeaderFields(
    state: InventoryMovementUiState,
    viewModel: InventoryMovementViewModel,
) {
    AppSelectDropdown(
        label = state.fromLabel,
        options = state.fromOptions,
        selected = state.fromBranch,
        onSelected = viewModel::onFromBranchSelected,
        modifier = Modifier.fillMaxWidth(),
        // Fixed once the issue exists (web WarehouseTransfer.tsx:626-636).
        enabled = !state.isEditMode,
        placeholder = if (state.isBranchesLoading) "Loading branches…" else state.fromLabel,
    )
    AppSelectDropdown(
        label = state.toLabel,
        options = state.toOptions,
        selected = state.toBranch,
        onSelected = viewModel::onToBranchSelected,
        modifier = Modifier.fillMaxWidth(),
        placeholder = if (state.isBranchesLoading) "Loading branches…" else state.toLabel,
    )
    state.branchesError?.let {
        Text(it, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodySmall)
    }
    if (!state.isSelfFrom && state.fromBranch != null && state.fromBranch.id == state.toBranch?.id) {
        Text(
            text = "${state.fromLabel} and ${state.toLabel} must be different.",
            color = MaterialTheme.appColors.dangerText,
            style = MaterialTheme.typography.bodySmall,
        )
    }

    AppTextField(
        value = state.challanNumber,
        onValueChange = viewModel::onChallanNumberChange,
        label = "Challan Number (optional)",
        modifier = Modifier.fillMaxWidth(),
    )
    AppTextField(
        value = state.receiverName,
        onValueChange = viewModel::onReceiverNameChange,
        label = "Receiver Name (optional)",
        modifier = Modifier.fillMaxWidth(),
    )
    AppTextField(
        value = state.receiverMobile,
        onValueChange = viewModel::onReceiverMobileChange,
        label = "Receiver Mobile (optional)",
        keyboardType = KeyboardType.Number,
        modifier = Modifier.fillMaxWidth(),
    )
    if (!state.mobileOk) {
        Text(
            text = "Receiver mobile must be 6–32 digits.",
            color = MaterialTheme.appColors.dangerText,
            style = MaterialTheme.typography.bodySmall,
        )
    }
    // Driver Name and Driver Mobile — the web split the one Transport input,
    // since who drives and how to reach them are what the office actually asks.
    AppTextField(
        value = state.driverName,
        onValueChange = viewModel::onDriverNameChange,
        label = "Driver Name (optional)",
        modifier = Modifier.fillMaxWidth(),
    )
    AppTextField(
        value = state.driverMobile,
        onValueChange = viewModel::onDriverMobileChange,
        label = "Driver Mobile (optional)",
        keyboardType = KeyboardType.Phone,
        modifier = Modifier.fillMaxWidth(),
    )
    AppTextField(
        value = state.note,
        onValueChange = viewModel::onNoteChange,
        label = "Note (optional)",
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Material Issue header: warehouse (optional), project (required), receiver, note. */
@Composable
private fun MaterialIssueHeader(
    state: InventoryMovementUiState,
    viewModel: InventoryMovementViewModel,
) {
    AppSelectDropdown(
        label = "From Warehouse (Optional)",
        options = state.warehouses,
        selected = state.selectedWarehouse,
        onSelected = viewModel::onWarehouseSelected,
        modifier = Modifier.fillMaxWidth(),
        placeholder = "Not Applicable",
    )
    AppSelectDropdown(
        label = "Project / Site",
        options = state.projects,
        selected = state.selectedProject,
        onSelected = viewModel::onProjectSelected,
        modifier = Modifier.fillMaxWidth(),
        placeholder = if (state.projects.isEmpty()) "Loading projects…" else "Select Project / Site",
    )
    AppTextField(
        value = state.receivedBy,
        onValueChange = viewModel::onReceivedByChange,
        label = "Received By (optional)",
        modifier = Modifier.fillMaxWidth(),
    )
    AppTextField(
        value = state.note,
        onValueChange = viewModel::onNoteChange,
        label = "Note (optional)",
        modifier = Modifier.fillMaxWidth(),
    )
}

/** The shared product line editor; extra fields depend on the variant. */
@Composable
private fun LineEntry(
    state: InventoryMovementUiState,
    viewModel: InventoryMovementViewModel,
) {
    Text("Add Item", style = MaterialTheme.typography.titleSmall, fontWeight = AppFontWeight.SemiBold)

    SearchableSelectDropdown(
        selected = state.product?.let { SelectorOption(it.id, it.label, it.unit) },
        onSelected = viewModel::onProductSelected,
        search = viewModel::searchProducts,
        label = "Select Product",
        placeholder = "Type 3+ chars to search…",
        emptyText = "No product found",
    )

    val qtyLabel = "Qty" + state.product?.unit?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()

    if (state.isMaterial) {
        AppTextField(
            value = state.qty,
            onValueChange = viewModel::onQtyChange,
            label = qtyLabel,
            keyboardType = KeyboardType.Decimal,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
            AppTextField(
                value = state.building,
                onValueChange = viewModel::onBuildingChange,
                label = "Building/Floor",
                modifier = Modifier.weight(1f),
            )
            AppTextField(
                value = state.workItem,
                onValueChange = viewModel::onWorkItemChange,
                label = "Work Item",
                modifier = Modifier.weight(1f),
            )
        }
        AppTextField(
            value = state.lineNote,
            onValueChange = viewModel::onLineNoteChange,
            label = "Line Note (optional)",
            modifier = Modifier.fillMaxWidth(),
        )
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
            val available = state.availableStock
            AppTextField(
                value = state.qty,
                onValueChange = viewModel::onQtyChange,
                label = qtyLabel,
                keyboardType = KeyboardType.Decimal,
                // The issuing branch's stock, inside the box the way the web
                // draws it (67e6364f) — what there is to issue, before saving.
                trailingIcon = if (available != null) {
                    {
                        Text(
                            text = AmountFormat.format(available),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.appColors.textMuted,
                        )
                    }
                } else {
                    null
                },
                modifier = Modifier.weight(1f),
            )
            // Rate comes with the picked product and is never sent — shown only
            // so the pending rows' amounts have a visible source.
            AppTextField(
                value = state.product?.purchasePrice?.let { AmountFormat.format(it) }.orEmpty(),
                onValueChange = {},
                label = "Rate (auto)",
                enabled = false,
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
            AppTextField(
                value = state.damagedQty,
                onValueChange = viewModel::onDamagedQtyChange,
                label = "Damaged Qty",
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.weight(1f),
            )
            AppTextField(
                value = state.shortQty,
                onValueChange = viewModel::onShortQtyChange,
                label = "Short Qty",
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** The pending transfer batch: qty/damaged/short/rate per row plus the total. */
@Composable
private fun TransferLinesList(
    lines: List<BranchTransferLine>,
    total: Double,
    onEdit: (Int) -> Unit,
    onRemove: (Int) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            lines.forEachIndexed { index, line ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.appColors.divider)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(com.example.cashbookbd.core.ProductLabel.shown(line.product.code, line.product.name), style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                        val details = buildList {
                            add("Qty ${AmountFormat.format(line.qty)}" +
                                line.product.unit.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty())
                            if (line.damagedQty > 0.0) add("Damaged ${AmountFormat.format(line.damagedQty)}")
                            if (line.shortQty > 0.0) add("Short ${AmountFormat.format(line.shortQty)}")
                            add("Rate ${AmountFormat.format(line.rate)}")
                        }
                        Text(
                            text = details.joinToString("  •  "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = AmountFormat.format(line.amount),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = AppFontWeight.SemiBold,
                    )
                    IconButton(onClick = { onEdit(index) }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit line", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { onRemove(index) }) {
                        Icon(Icons.Filled.Close, contentDescription = "Remove line", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
            HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.outline)
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total", fontWeight = AppFontWeight.Bold)
                Text(AmountFormat.format(total), fontWeight = AppFontWeight.Bold)
            }
        }
    }
}

/** The pending material-issue batch: qty plus building/work-item/note per row. */
@Composable
private fun MaterialLinesList(
    lines: List<MaterialIssueLine>,
    onEdit: (Int) -> Unit,
    onRemove: (Int) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            lines.forEachIndexed { index, line ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.appColors.divider)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(com.example.cashbookbd.core.ProductLabel.shown(line.product.code, line.product.name), style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                        Text(
                            text = "Qty ${AmountFormat.format(line.qty)}" +
                                line.product.unit.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val extras = buildList {
                            if (line.building.isNotBlank()) add(line.building)
                            if (line.workItem.isNotBlank()) add(line.workItem)
                            if (line.note.isNotBlank()) add(line.note)
                        }
                        if (extras.isNotEmpty()) {
                            Text(
                                text = extras.joinToString("  •  "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                            )
                        }
                    }
                    IconButton(onClick = { onEdit(index) }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit line", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { onRemove(index) }) {
                        Icon(Icons.Filled.Close, contentDescription = "Remove line", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

private fun showDatePicker(
    context: Context,
    current: SimpleDate,
    onPicked: (SimpleDate) -> Unit,
) = com.example.cashbookbd.ui.components.showDatePicker(context, current, onPicked)
