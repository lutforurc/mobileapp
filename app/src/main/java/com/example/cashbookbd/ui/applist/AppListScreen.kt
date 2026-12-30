package com.example.cashbookbd.ui.applist

import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Visibility
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.AppDialog
import com.example.cashbookbd.ui.components.RowIconButton
import com.example.cashbookbd.ui.theme.muted
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.AppFontWeight
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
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
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.admin.AdminMenu
import com.example.cashbookbd.customer.CustomerMenu
import com.example.cashbookbd.products.ProductsMenu
import com.example.cashbookbd.realestate.RealEstateMenu
import com.example.cashbookbd.requisition.RequisitionMenu
import com.example.cashbookbd.subscription.SubscriptionMenu
import com.example.cashbookbd.data.repository.AppListRow
import com.example.cashbookbd.ui.components.AddButton
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.reports.ReportColWidth
import com.example.cashbookbd.ui.reports.ReportColumn
import com.example.cashbookbd.ui.reports.ReportTable
import com.example.cashbookbd.ui.reports.ReportTableCell
import com.example.cashbookbd.ui.reports.cellText
import com.example.cashbookbd.ui.components.LoadingOverlay

/**
 * A list screen (Recycle Bin, Log Changes, Branch/User/Order lists, …). Fetches
 * its [AppListViewModel] rows and renders them through the shared table. Lists
 * whose spec declares a status toggle also get a trailing Action column.
 */
@Composable
fun AppListScreen(
    listKey: String,
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AppListViewModel = viewModel(
        factory = AppListViewModel.provideFactory(LocalContext.current, listKey)
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    // The payment opened with the eye button; null when the sheet is closed.
    var viewRow by remember { mutableStateOf<com.google.gson.JsonObject?>(null) }
    viewRow?.let { com.example.cashbookbd.ui.realestate.UnitPaymentDetailsDialog(it) { viewRow = null } }
    // The Recycle Bin voucher number: the voucher in a popup (web Recyclebin).
    var openVoucher by remember { mutableStateOf<com.example.cashbookbd.ui.components.VoucherRef?>(null) }
    openVoucher?.let { com.example.cashbookbd.ui.components.VoucherViewDialog(voucher = it, onDismiss = { openVoucher = null }) }

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    // A failed status change reports why, then clears.
    LaunchedEffect(state.actionMessage) {
        val message = state.actionMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.onActionMessageShown()
    }

    // Keep the right drawer section highlighted.
    val parentRoute = when {
        com.example.cashbookbd.labour.LabourMenu.byKey(listKey) != null -> Routes.LABOUR_ITEMS
        CustomerMenu.byKey(listKey) != null -> Routes.CUSTOMERS
        ProductsMenu.byKey(listKey) != null -> Routes.PRODUCTS
        SubscriptionMenu.byKey(listKey) != null -> Routes.SUBSCRIPTION
        AdminMenu.byKey(listKey) != null -> Routes.ADMIN
        RealEstateMenu.byKey(listKey) != null -> Routes.REAL_ESTATE
        RequisitionMenu.byKey(listKey) != null -> Routes.REQUISITIONS
        else -> Routes.VR_SETTINGS
    }

    // Coming back to this list (from an add/edit screen or elsewhere): always
    // refresh — the saved-message reload below can lose the pop-transition race.
    com.example.cashbookbd.ui.common.ReloadOnResume(onReload = viewModel::reloadCurrent)

    // Coming back from a successful create: reload so the new row shows.
    val savedHandle = navController.currentBackStackEntry?.savedStateHandle
    val savedMessage by savedHandle
        ?.getStateFlow<String?>(Routes.CREATED_MESSAGE, null)
        ?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(null) }

    LaunchedEffect(savedMessage) {
        val message = savedMessage ?: return@LaunchedEffect
        savedHandle?.set(Routes.CREATED_MESSAGE, null)
        viewModel.load(page = 1)
        snackbarHostState.showSnackbar(message)
    }

    // The web's tutorial icon beside the title. The spec names the screen; the
    // URL comes from the settings payload, and the link gates itself.
    val tutorialScreen = com.example.cashbookbd.applist.AppLists.byKey(listKey)?.tutorialScreen

    AuthenticatedShell(
        title = state.title,
        currentRoute = parentRoute,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
        actions = {
            tutorialScreen?.let { screen ->
                com.example.cashbookbd.ui.components.TutorialVideoLink(screenKey = screen)
            }
        },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // No title heading here — the app bar already shows the menu name.
            if (state.isPaginated || state.addAction != null || state.filterKey != null) {
                ListToolbar(
                    state = state,
                    onPerPageChange = viewModel::onPerPageChange,
                    onFilterChange = viewModel::onFilterChange,
                    onAdd = { navController.navigate(it) },
                )
            }
            if (state.searchable || state.selectorFilters.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (state.searchable) {
                        // Applied on the keyboard's search key, as the web's Enter.
                        com.example.cashbookbd.ui.components.AppTextField(
                            value = state.searchText,
                            onValueChange = viewModel::onSearchText,
                            label = "Search",
                            modifier = Modifier.fillMaxWidth(),
                            imeAction = androidx.compose.ui.text.input.ImeAction.Search,
                            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { viewModel.applySearch() }),
                        )
                    }
                    // Type-to-search boxes need the whole width; the rest go two to a line.
                    val wide = setOf(
                        com.example.cashbookbd.applist.ListFilterKind.LEDGER,
                        com.example.cashbookbd.applist.ListFilterKind.SEARCH_SELECT,
                    )
                    val lines = buildList<List<com.example.cashbookbd.applist.ListSelectorFilter>> {
                        var pending = mutableListOf<com.example.cashbookbd.applist.ListSelectorFilter>()
                        state.selectorFilters.forEach { f ->
                            if (f.kind in wide) {
                                if (pending.isNotEmpty()) { add(pending); pending = mutableListOf() }
                                add(listOf(f))
                            } else {
                                pending.add(f)
                                if (pending.size == 2) { add(pending); pending = mutableListOf() }
                            }
                        }
                        if (pending.isNotEmpty()) add(pending)
                    }
                    lines.forEach { line ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            line.forEach { f ->
                                ListFilterField(
                                    filter = f,
                                    state = state,
                                    viewModel = viewModel,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    if (state.selectorFilters.isNotEmpty()) {
                        // The web's Reset: the opening filters and no search.
                        LinkButton(text = "Reset", onClick = viewModel::resetFilters)
                    }
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                ListBody(
                    state = state,
                    onRetry = { viewModel.load() },
                    onToggleStatus = viewModel::onToggleStatus,
                    onEdit = { row ->
                        val edit = state.editAction ?: return@ListBody
                        val id = row.editId ?: return@ListBody
                        // Encoded: a hashed id (the product list's) is base64
                        // and can carry "/" or "+" that would split the route.
                        val encoded = android.net.Uri.encode(id)
                        navController.navigate(
                            if ("{id}" in edit.route) edit.route.replace("{id}", encoded) else "${edit.route}/$encoded"
                        )
                    },
                    onDelete = viewModel::requestDelete,
                    onOpeningEdit = viewModel::startOpeningEdit,
                    onHistory = viewModel::showHistory,
                    onDeepDelete = viewModel::requestDeepDelete,
                    onMeasureEdit = viewModel::startMeasureEdit,
                    onView = { viewRow = it.raw },
                    onSort = viewModel::onSort,
                    onRowAction = { route -> navController.navigate(route) },
                    onConfirmAction = viewModel::requestAction,
                    onCellLink = { row, routePrefix ->
                        if (routePrefix == com.example.cashbookbd.applist.ListCellLink.VOUCHER_POPUP) {
                            openVoucher = row.linkLabel?.let { com.example.cashbookbd.ui.components.VoucherRef(it, row.linkId?.toLongOrNull() ?: 0L) }
                            return@ListBody
                        }
                        val id = row.linkId ?: return@ListBody
                        val label = row.linkLabel.orEmpty()
                        navController.navigate(
                            "$routePrefix/${android.net.Uri.encode(id)}/${android.net.Uri.encode(label)}"
                        )
                    },
                )
                // A page turn, a search or a sort keeps the table on screen; the
                // only sign the new rows are on their way is the shared loader
                // floating over it.
                LoadingOverlay(state.isPageLoading || (state.isLoading && state.rows.isNotEmpty()))
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
            if (state.showPagination) {
                PaginationBar(state = state, onPrev = viewModel::prevPage, onNext = viewModel::nextPage)
            }
        }
    }

    if (state.openingEdit != null) {
        OpeningStockDialog(state = state, viewModel = viewModel)
    }

    if (state.openingDeletePending != null) {
        OpeningDeleteDialog(state = state, viewModel = viewModel)
    }

    state.historyRow?.let { row ->
        com.example.cashbookbd.ui.components.ChangeLogDialog(
            title = "History" + (row.cells.firstOrNull { it.isNotBlank() && it != "-" }?.let { " — $it" } ?: ""),
            isLoading = state.isHistoryLoading,
            error = state.historyError,
            view = state.history,
            onDismiss = viewModel::dismissHistory,
        )
    }

    state.measureEdit?.let { row ->
        AppDialog(
            title = row.opening?.name?.ifBlank { null } ?: "Measurement",
            confirmText = "Save",
            onConfirm = viewModel::saveMeasure,
            onDismiss = viewModel::cancelMeasureEdit,
            isLoading = state.isSavingMeasure,
            confirmEnabled = state.measureFields.error == null,
            dismissEnabled = true,
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.example.cashbookbd.ui.products.MeasurementFieldsBlock(
                        state.measureFields, state.units, viewModel::onMeasureFields,
                    )
                    state.measureFields.error?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.dangerText)
                    }
                }
            },
        )
    }

    state.pendingDeepDelete?.let { row ->
        val deep = state.deepDeleteAction
        val cutoff = com.example.cashbookbd.ui.reports.model.SimpleDate.fromApi(state.deepDeleteCutoff)?.toDisplay()
        AppDialog(
            title = deep?.confirmTitle ?: "Delete",
            confirmText = "Delete",
            onConfirm = viewModel::confirmDeepDelete,
            onDismiss = viewModel::cancelDeepDelete,
            destructive = true,
            isLoading = state.isDeleting,
            dismissEnabled = true,
            content = {
                Column {
                    Text(
                        "Delete ${row.cells.firstOrNull { it.isNotBlank() && it != "-" } ?: "this product"} " +
                            "and the one old opening invoice that brought it in?",
                    )
                    Text(
                        "Only where the product has never been sold, sits in at most one opening invoice " +
                            "with no other product on it, and that invoice is dated before " +
                            "${cutoff ?: "the branch's cutoff date"}. The invoice's stock and ledger voucher go " +
                            "with it. This cannot be undone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.appColors.textOnScreenMuted,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            },
        )
    }

    state.pendingAction?.let { pending ->
        val action = state.confirmActions.getOrNull(pending.actionIndex)
        if (action != null) {
            RowActionDialog(state = state, pending = pending, action = action, viewModel = viewModel)
        }
    }

    state.actionResult?.let { (title, value) ->
        val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
        AppDialog(
            title = title.ifBlank { null },
            confirmText = "Close",
            onConfirm = viewModel::dismissActionResult,
            onDismiss = viewModel::dismissActionResult,
            showDismiss = false,
            neutralText = "Copy",
            onNeutral = { clipboard.setText(androidx.compose.ui.text.AnnotatedString(value)) },
            content = {
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = AppFontWeight.Bold)
                }
            },
        )
    }

    if (state.pendingDelete != null) {
        AppDialog(
            title = "Delete this record?",
            confirmText = "Delete",
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::cancelDelete,
            destructive = true,
            isLoading = state.isDeleting,
            dismissEnabled = true,
            content = {
                Text(
                    // The first non-blank cell names the row being deleted.
                    state.pendingDelete?.cells?.firstOrNull { it.isNotBlank() && it != "-" }
                        ?.let { "\"$it\" will be deleted. This cannot be undone." }
                        ?: "The record will be deleted. This cannot be undone.",
                )
            },
        )
    }
}

/** One toolbar filter, drawn by its kind. */
@Composable
private fun ListFilterField(
    filter: com.example.cashbookbd.applist.ListSelectorFilter,
    state: AppListUiState,
    viewModel: AppListViewModel,
    modifier: Modifier = Modifier,
) {
    val value = state.selectorValues[filter.paramKey].orEmpty()
    when (filter.kind) {
        com.example.cashbookbd.applist.ListFilterKind.SELECT -> {
            val options = state.selectorOptions[filter.paramKey].orEmpty()
            com.example.cashbookbd.ui.components.AppSelectDropdown(
                label = filter.label,
                options = options,
                selected = options.firstOrNull { it.id == value },
                onSelected = { viewModel.onSelectorFilter(filter.paramKey, it.id) },
                modifier = modifier,
                // A dependent filter waits for its parent (CoA L2 under an L1).
                enabled = options.size > 1 || filter.allLabel == null,
            )
        }
        com.example.cashbookbd.applist.ListFilterKind.SEARCH_SELECT,
        com.example.cashbookbd.applist.ListFilterKind.LEDGER -> {
            com.example.cashbookbd.ui.components.SearchableSelectDropdown(
                selected = state.selectorPicked[filter.paramKey],
                onSelected = { viewModel.onSearchPick(filter.paramKey, it) },
                search = { q -> viewModel.searchFilter(filter.paramKey, q) },
                modifier = modifier,
                label = filter.label,
                onCleared = { viewModel.onSearchPick(filter.paramKey, null) },
            )
        }
        com.example.cashbookbd.applist.ListFilterKind.DATE -> {
            com.example.cashbookbd.ui.components.AppDateField(
                label = filter.label,
                date = com.example.cashbookbd.ui.reports.model.SimpleDate.fromApi(value),
                onPicked = { viewModel.onSelectorFilter(filter.paramKey, it.toApi()) },
                modifier = modifier,
            )
        }
        com.example.cashbookbd.applist.ListFilterKind.NUMBER -> {
            AppTextField(
                value = state.filterDrafts[filter.paramKey].orEmpty(),
                onValueChange = { viewModel.onFilterDraft(filter.paramKey, it) },
                label = filter.label,
                keyboardType = KeyboardType.Number,
                imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                    onDone = { viewModel.applyFilterDraft(filter.paramKey) },
                ),
                modifier = modifier,
            )
        }
        com.example.cashbookbd.applist.ListFilterKind.CHECK -> {
            Row(
                modifier = modifier
                    .clickable { viewModel.onSelectorFilter(filter.paramKey, if (value == "1") "" else "1") }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.material3.Checkbox(
                    checked = value == "1",
                    onCheckedChange = { viewModel.onSelectorFilter(filter.paramKey, if (it) "1" else "") },
                )
                Text(filter.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
            }
        }
    }
}

/**
 * A posting row action's dialog: its confirm sentence, and its one input
 * when it asks for one (a text box, or a select of its options).
 */
@Composable
private fun RowActionDialog(
    state: AppListUiState,
    pending: PendingRowAction,
    action: com.example.cashbookbd.applist.ListConfirmAction,
    viewModel: AppListViewModel,
) {
    val input = action.input
    AppDialog(
        title = action.confirmTitle ?: action.label,
        confirmText = action.confirmText,
        onConfirm = viewModel::confirmAction,
        onDismiss = viewModel::cancelAction,
        destructive = action.destructive,
        isLoading = state.isActionRunning,
        dismissEnabled = !state.isActionRunning,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val message = action.confirmMessage(pending.row)
                if (message.isNotBlank()) Text(message)
                if (input != null) {
                    if (input.options != null || input.noneOption != null) {
                        com.example.cashbookbd.ui.components.AppSelectDropdown(
                            label = input.label,
                            options = pending.inputOptions,
                            selected = pending.inputOptions.firstOrNull { it.id == pending.input },
                            onSelected = { viewModel.onActionInput(it.id) },
                        )
                    } else {
                        AppTextField(
                            value = pending.input,
                            onValueChange = viewModel::onActionInput,
                            label = input.label,
                            keyboardType = if (input.numeric) KeyboardType.Number else KeyboardType.Text,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        },
    )
}

/**
 * The Product List's opening stock entry — the web's inline IMEI/Qty/Rate
 * columns as a dialog. Serial lines drive the qty; Save books the opening
 * purchase voucher via `product/update-qty-rate`.
 */
@Composable
private fun OpeningStockDialog(state: AppListUiState, viewModel: AppListViewModel) {
    val opening = state.openingEdit?.opening ?: return
    val hasSerials = state.openingSerial.isNotBlank()
    AppDialog(
        title = opening.name.ifBlank { "Opening stock" },
        confirmText = "Save",
        onConfirm = viewModel::saveOpeningStock,
        onDismiss = viewModel::cancelOpeningEdit,
        isLoading = state.openingSaving,
        dismissEnabled = true,
        content = {
            Column {
                // The voucher the current opening came in on; a re-save trashes
                // it and raises a fresh one, exactly like the web.
                if (opening.vrNo.isNotBlank()) {
                    Text(
                        text = "Voucher ${opening.vrNo}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                }
                DialogLabel("IMEI / Serial (one per line)")
                AppTextField(
                    value = state.openingSerial,
                    onValueChange = viewModel::onOpeningSerial,
                    label = "IMEI Number",
                    multiline = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                DialogLabel("Qty")
                AppTextField(
                    value = state.openingQty,
                    onValueChange = viewModel::onOpeningQty,
                    label = "Qty",
                    // With serials the qty is their count, like the web's recount.
                    enabled = !hasSerials,
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                DialogLabel("Rate")
                AppTextField(
                    value = state.openingRate,
                    onValueChange = viewModel::onOpeningRate,
                    label = "Rate",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.fillMaxWidth(),
                )
                // Only where there is a voucher to delete — a product with no
                // opening stock has nothing to offer here.
                if (opening.vrNo.isNotBlank() && state.canDeleteVoucher) {
                    Spacer(Modifier.height(12.dp))
                    LinkButton(
                        text = "Delete opening stock…",
                        onClick = {
                            state.openingEdit?.let { viewModel.requestOpeningDelete(it) }
                        },
                        color = MaterialTheme.appColors.dangerText,
                    )
                }
            }
        },
    )
}

/**
 * The web's confirm: it names the quantity and the voucher, not just "are you
 * sure" — this takes stock back out of the ledger, and this is the last place
 * to check it is the right product.
 */
@Composable
private fun OpeningDeleteDialog(state: AppListUiState, viewModel: AppListViewModel) {
    val opening = state.openingDeletePending?.opening ?: return
    AppDialog(
        title = "Delete Opening Stock",
        confirmText = "Delete",
        onConfirm = viewModel::confirmOpeningDelete,
        onDismiss = viewModel::cancelOpeningDelete,
        destructive = true,
        isLoading = state.openingDeleting,
        dismissEnabled = true,
        content = {
            Column {
                Text("Delete the opening stock of ${opening.name.ifBlank { "this product" }}?")
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Quantity ${opening.qty}  •  Voucher ${opening.vrNo}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = AppFontWeight.SemiBold,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "The voucher goes to the trash, not away for good. The product " +
                        "is not deleted. Stock already sold on cannot be removed this way.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}

/** A field caption inside the dialog — dark on the dialog surface (the shared
 *  field caption uses the on-teal ink, which is faint here). */
@Composable
private fun DialogLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = AppFontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(start = 4.dp, bottom = 3.dp),
    )
}

/**
 * The web list's toolbar: rows-per-page on the left, the create button (when the
 * list has a create screen) on the right.
 */
@Composable
private fun ListToolbar(
    state: AppListUiState,
    onPerPageChange: (Int) -> Unit,
    onFilterChange: (String) -> Unit,
    onAdd: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var filterExpanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // A hair of space below, so the buttons do not touch the table header.
            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (state.isPaginated) {
                Box {
                    SecondaryButton(
                        text = state.perPage.toString(),
                        onClick = { expanded = true },
                        enabled = !state.isLoading && !state.isPageLoading,
                        trailingIcon = Icons.Filled.ArrowDropDown,
                        trailingIconDescription = "Rows per page",
                        compact = true,
                    )
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        PER_PAGE_OPTIONS.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.toString()) },
                                onClick = {
                                    expanded = false
                                    onPerPageChange(option)
                                },
                            )
                        }
                    }
                }
            }
            if (state.filterKey != null) {
                Box {
                    SecondaryButton(
                        text = state.filterOptions.firstOrNull { it.id == state.filterValue }?.label
                            ?: state.filterLabel,
                        onClick = { filterExpanded = true },
                        enabled = !state.isLoading && !state.isPageLoading,
                        trailingIcon = Icons.Filled.ArrowDropDown,
                        trailingIconDescription = state.filterLabel,
                        compact = true,
                    )
                    DropdownMenu(expanded = filterExpanded, onDismissRequest = { filterExpanded = false }) {
                        state.filterOptions.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                onClick = {
                                    filterExpanded = false
                                    onFilterChange(option.id)
                                },
                            )
                        }
                    }
                }
            }
        }

        state.addAction?.let { add ->
            AddButton(text = add.label, onClick = { onAdd(add.route) }, compact = true)
        }
    }
}

@Composable
private fun PaginationBar(state: AppListUiState, onPrev: () -> Unit, onNext: () -> Unit) {
    HorizontalDivider(color = MaterialTheme.appColors.divider)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        LinkButton(
            text = "Prev",
            onClick = onPrev,
            enabled = state.canPrev,
            icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            iconDescription = "Previous",
        )
        Text(
            text = "Page ${state.currentPage} of ${state.lastPage}  •  ${state.total} total",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.appColors.textOnScreenMuted,
        )
        LinkButton(
            text = "Next",
            onClick = onNext,
            enabled = state.canNext,
            trailingIcon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            iconDescription = "Next",
        )
    }
}

@Composable
private fun ListBody(
    state: AppListUiState,
    onRetry: () -> Unit,
    onToggleStatus: (AppListRow, Boolean) -> Unit,
    onEdit: (AppListRow) -> Unit,
    onDelete: (AppListRow) -> Unit,
    onOpeningEdit: (AppListRow) -> Unit,
    onHistory: (AppListRow) -> Unit,
    onDeepDelete: (AppListRow) -> Unit = {},
    onMeasureEdit: (AppListRow) -> Unit = {},
    onView: (AppListRow) -> Unit = {},
    onSort: (com.example.cashbookbd.ui.reports.TableSortChoice?) -> Unit = {},
    onCellLink: (AppListRow, String) -> Unit = { _, _ -> },
    onRowAction: (String) -> Unit = {},
    onConfirmAction: (Int, AppListRow) -> Unit = { _, _ -> },
) {
    when {
        // First load only: a reload keeps the rows up under the overlay.
        state.isLoading && state.rows.isEmpty() -> Center { LoadingState() }

        state.error != null -> Center {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(state.error!!, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                PrimaryButton(text = "Retry", onClick = onRetry)
            }
        }

        state.rows.isEmpty() -> Center {
            Text(
                text = "No records found.",
                color = MaterialTheme.appColors.textOnScreenMuted,
                textAlign = TextAlign.Center,
            )
        }

        else -> {
            val columns = remember(
                state.columns, state.hasStatusToggle, state.editAction, state.deleteAction,
                state.historyAction, state.togglingIds, state.openingEnabled, state.deepDeleteAction, state.measureEnabled,
                // The serial column bakes in the page offset, so a page turn
                // (or page-size change) must rebuild the columns.
                state.currentPage, state.perPage, state.cellLink, state.paymentView, state.rowActions,
                state.confirmActions, state.isActionRunning,
            ) {
                buildColumns(state, onToggleStatus, onEdit, onDelete, onOpeningEdit, onHistory, onDeepDelete, onMeasureEdit, onCellLink, onView, onRowAction, onConfirmAction)
            }
            Column(modifier = Modifier.fillMaxSize()) {
                if (state.summary.isNotEmpty()) {
                    SummaryStrip(state.summary)
                }
                // Keyed on the page so a fresh page starts reading from the top —
                // the old page (and its scroll) stays up until the new rows land.
                androidx.compose.runtime.key(state.currentPage, state.perPage) {
                    ReportTable(
                        columns = columns,
                        data = state.rows,
                        modifier = Modifier.weight(1f),
                        sort = if (state.sortKey.isNotBlank()) {
                            com.example.cashbookbd.ui.reports.TableSortChoice(
                                key = state.sortKey,
                                ascending = state.sortDir != "desc",
                            )
                        } else {
                            null
                        },
                        // Only a list whose columns declare a sort key gets
                        // tappable headers; every other list is unchanged.
                        onSortChange = if (state.columns.any { it.sortKey != null }) onSort else null,
                    )
                }
            }
        }
    }
}

/**
 * The web's totals row in one horizontally scrolling strip. Tiles that
 * would read nought are dropped upstream (AppListRepository.summaryValues),
 * as the web's Orders list does since a5b4e616. A nought is written as a nought here, not the tables' dash — on a
 * total a dash reads as "not calculated" (react cda71206).
 */
@Composable
private fun SummaryStrip(summary: List<com.example.cashbookbd.data.repository.AppListSummaryValue>) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        summary.forEach { tile ->
            com.example.cashbookbd.ui.components.SummaryTile(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = tile.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (tile.highlight) MaterialTheme.appColors.warning
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    text = com.example.cashbookbd.core.AmountFormat.format(tile.value),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = AppFontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
        }
    }
}

private val COL_SL = 48.dp
private val COL_ACTION = 88.dp
private val COL_ACTION_WITH_EDIT = 132.dp
private val COL_ACTION_WIDE = 176.dp

private fun buildColumns(
    state: AppListUiState,
    onToggleStatus: (AppListRow, Boolean) -> Unit,
    onEdit: (AppListRow) -> Unit,
    onDelete: (AppListRow) -> Unit,
    onOpeningEdit: (AppListRow) -> Unit,
    onHistory: (AppListRow) -> Unit,
    onDeepDelete: (AppListRow) -> Unit = {},
    onMeasureEdit: (AppListRow) -> Unit = {},
    onCellLink: (AppListRow, String) -> Unit = { _, _ -> },
    onView: (AppListRow) -> Unit = {},
    onRowAction: (String) -> Unit = {},
    onConfirmAction: (Int, AppListRow) -> Unit = { _, _ -> },
): List<ReportColumn<AppListRow>> = buildList {
    // Serials continue across pages, as on the web: page 2 of 10 starts at 11.
    // Unpaginated lists sit on page 1, so their offset is zero.
    val slOffset = (state.currentPage - 1) * state.perPage
    add(
        ReportColumn("#", ReportColWidth.Fixed(COL_SL), TextAlign.Center) { _, index ->
            cellText((slOffset + index + 1).toString(), align = TextAlign.Center)
        },
    )
    state.columns.forEachIndexed { ci, col ->
        val align = if (col.numeric) TextAlign.End else TextAlign.Start
        add(
            ReportColumn(
                header = col.label,
                width = ReportColWidth.Fixed(if (col.numeric) 112.dp else 168.dp),
                align = align,
                sortKey = col.sortKey,
            ) { row, _ ->
                // The three-line money cell needs its three lines.
                val lines = when (col.format) {
                    com.example.cashbookbd.applist.CellFormat.ORDER_OUTSTANDING -> 3
                    // One line per warehouse.
                    com.example.cashbookbd.applist.CellFormat.ITEM_LIST -> 8
                    else -> 2
                }
                val text = row.cells.getOrNull(ci).orEmpty()
                // A column the spec makes a link (the web's clickable Order No.)
                // draws underlined and hands the tap to the screen's navigator.
                val linkTo = state.cellLink?.let { if (it.columnKey == col.key) it.routePrefix else it.alsoColumns[col.key] }
                if (linkTo != null && text.isNotBlank() && text != "-") {
                    com.example.cashbookbd.ui.reports.cellLink(text, maxLines = lines) { onCellLink(row, linkTo) }
                } else {
                    cellText(text, align = align, maxLines = lines)
                }
            },
        )
    }
    val hasEdit = state.editAction != null
    val hasDelete = state.deleteAction != null
    val hasHistory = state.historyAction != null
    val hasDeepDelete = state.deepDeleteAction != null
    val hasView = state.paymentView
    val rowActions = state.rowActions
    val confirmActions = state.confirmActions
    if (state.hasStatusToggle || hasEdit || hasDelete || hasHistory || state.openingEnabled || state.measureEnabled || hasView || rowActions.isNotEmpty() || confirmActions.isNotEmpty()) {
        // Two icon buttons (or a button plus the toggle) need the wide column;
        // three or more (Edit + History + Delete) need it wider still.
        val actionCount = listOf(hasView, hasEdit, hasDelete, hasHistory, state.hasStatusToggle, state.openingEnabled, hasDeepDelete, state.measureEnabled, rowActions.isNotEmpty())
            .count { it } + confirmActions.size
        val width = when {
            actionCount > 2 -> COL_ACTION_WIDE
            actionCount > 1 -> COL_ACTION_WITH_EDIT
            else -> COL_ACTION
        }
        add(
            ReportColumn("Action", ReportColWidth.Fixed(width), TextAlign.Center) { row, _ ->
                ReportTableCell.Slot {
                    // Icon chips with a gap between them, not glued together
                    // (web ba7dd515 / 2db448b3).
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (hasView) {
                            RowIconButton(Icons.Rounded.Visibility, androidx.compose.ui.res.stringResource(com.example.cashbookbd.R.string.unit_payment_view), enabled = row.raw != null) { onView(row) }
                        }
                        // A pencil the spec withholds from some rows (CoA L4's shared heads) is not drawn there.
                        if (hasEdit && (row.editId != null || state.editAction?.showIf == null)) {
                            RowIconButton(Icons.Rounded.Edit, "Edit", enabled = row.editId != null) { onEdit(row) }
                        }
                        if (state.measureEnabled) {
                            // The measurement and packaging, in place of the
                            // web's four inline boxes.
                            RowIconButton(Icons.Rounded.Edit, "Edit measurement", enabled = row.opening != null) { onMeasureEdit(row) }
                        }
                        if (state.openingEnabled) {
                            // Opening stock entry (Product List while the branch
                            // is "Opening ongoing") — opens the IMEI/Qty/Rate dialog.
                            RowIconButton(Icons.Rounded.Edit, "Set opening stock", enabled = row.opening != null) { onOpeningEdit(row) }
                        }
                        // At most one of these stands on a row: each asks for its own kind.
                        rowActions.forEach { rowAction ->
                            row.raw?.let(rowAction.route)?.let { route ->
                                RowIconButton(rowAction.icon, rowAction.label) { onRowAction(route) }
                            }
                        }
                        // Posting actions: each only on the rows its body allows.
                        confirmActions.forEachIndexed { i, action ->
                            val raw = row.raw
                            if (raw != null && action.body(raw) != null) {
                                RowIconButton(
                                    action.icon,
                                    action.label,
                                    if (action.destructive) MaterialTheme.appColors.danger else MaterialTheme.appColors.action,
                                    enabled = !state.isActionRunning,
                                ) { onConfirmAction(i, row) }
                            }
                        }
                        if (hasHistory) {
                            RowIconButton(Icons.Rounded.Info, "History", enabled = row.historyId != null) { onHistory(row) }
                        }
                        if (hasDelete) {
                            RowIconButton(Icons.Rounded.Delete, "Delete", MaterialTheme.appColors.danger, enabled = row.deleteId != null) { onDelete(row) }
                        }
                        if (hasDeepDelete) {
                            // The deeper delete: the product and its one old
                            // opening invoice. The server refuses unless every
                            // one of its conditions holds.
                            RowIconButton(Icons.Rounded.Delete, state.deepDeleteAction?.title, MaterialTheme.appColors.dangerText, enabled = row.deleteId != null) { onDeepDelete(row) }
                        }
                        if (state.hasStatusToggle) {
                            Switch(
                                checked = row.statusOn,
                                onCheckedChange = { onToggleStatus(row, it) },
                                // No id means nothing to send; a change already in
                                // flight must land before another is accepted.
                                enabled = row.id != null && row.id !in state.togglingIds,
                            )
                        }
                    }
                }
            },
        )
    }
}


@Composable
private fun Center(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}
