package com.example.cashbookbd.ui.applist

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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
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
import androidx.compose.ui.text.style.TextDecoration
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
                    state.selectorFilters.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { f ->
                                val options = state.selectorOptions[f.paramKey].orEmpty()
                                com.example.cashbookbd.ui.components.AppSelectDropdown(
                                    label = f.label,
                                    options = options,
                                    selected = options.firstOrNull { it.id == state.selectorValues[f.paramKey].orEmpty() },
                                    onSelected = { viewModel.onSelectorFilter(f.paramKey, it.id) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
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
                        navController.navigate("${edit.route}/${android.net.Uri.encode(id)}")
                    },
                    onDelete = viewModel::requestDelete,
                    onOpeningEdit = viewModel::startOpeningEdit,
                    onHistory = viewModel::showHistory,
                    onDeepDelete = viewModel::requestDeepDelete,
                    onMeasureEdit = viewModel::startMeasureEdit,
                    onSort = viewModel::onSort,
                    onCellLink = { row ->
                        val link = state.cellLink ?: return@ListBody
                        val id = row.linkId ?: return@ListBody
                        val label = row.linkLabel.orEmpty()
                        navController.navigate(
                            "${link.routePrefix}/${android.net.Uri.encode(id)}/${android.net.Uri.encode(label)}"
                        )
                    },
                )
                // A page turn keeps the table on screen; the only sign the next
                // page is on its way is this spinner floating over it on a
                // small raised disc (so it stays legible on top of table rows).
                if (state.isPageLoading) {
                    Surface(
                        modifier = Modifier.align(Alignment.Center),
                        shape = CircleShape,
                        color = MaterialTheme.appColors.card,
                        shadowElevation = 4.dp,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(10.dp).size(28.dp),
                            strokeWidth = 3.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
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
        AlertDialog(
            onDismissRequest = viewModel::cancelMeasureEdit,
            title = { Text(row.opening?.name?.ifBlank { null } ?: "Measurement") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.example.cashbookbd.ui.products.MeasurementFieldsBlock(
                        state.measureFields, state.units, viewModel::onMeasureFields,
                    )
                    state.measureFields.error?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                PrimaryButton(
                    text = "Save",
                    onClick = viewModel::saveMeasure,
                    enabled = !state.isSavingMeasure && state.measureFields.error == null,
                    isLoading = state.isSavingMeasure,
                    compact = true,
                )
            },
            dismissButton = { LinkButton(text = "Cancel", onClick = viewModel::cancelMeasureEdit) },
        )
    }

    state.pendingDeepDelete?.let { row ->
        val deep = state.deepDeleteAction
        val cutoff = com.example.cashbookbd.ui.reports.model.SimpleDate.fromApi(state.deepDeleteCutoff)?.toDisplay()
        AlertDialog(
            onDismissRequest = viewModel::cancelDeepDelete,
            title = { Text(deep?.confirmTitle ?: "Delete") },
            text = {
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
            confirmButton = {
                PrimaryButton(
                    text = "Delete",
                    onClick = viewModel::confirmDeepDelete,
                    enabled = !state.isDeleting,
                    isLoading = state.isDeleting,
                    compact = true,
                )
            },
            dismissButton = { LinkButton(text = "Cancel", onClick = viewModel::cancelDeepDelete) },
        )
    }

    if (state.pendingDelete != null) {
        AlertDialog(
            onDismissRequest = viewModel::cancelDelete,
            title = { Text("Delete this record?") },
            text = {
                Text(
                    // The first non-blank cell names the row being deleted.
                    state.pendingDelete?.cells?.firstOrNull { it.isNotBlank() && it != "-" }
                        ?.let { "\"$it\" will be deleted. This cannot be undone." }
                        ?: "The record will be deleted. This cannot be undone.",
                )
            },
            confirmButton = {
                PrimaryButton(
                    text = "Delete",
                    onClick = viewModel::confirmDelete,
                    enabled = !state.isDeleting,
                    isLoading = state.isDeleting,
                    compact = true,
                )
            },
            dismissButton = { LinkButton(text = "Cancel", onClick = viewModel::cancelDelete) },
        )
    }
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
    AlertDialog(
        onDismissRequest = viewModel::cancelOpeningEdit,
        title = { Text(opening.name.ifBlank { "Opening stock" }) },
        text = {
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
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            PrimaryButton(
                text = "Save",
                onClick = viewModel::saveOpeningStock,
                enabled = !state.openingSaving,
                isLoading = state.openingSaving,
                compact = true,
            )
        },
        dismissButton = {
            LinkButton(text = "Cancel", onClick = viewModel::cancelOpeningEdit)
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
    AlertDialog(
        onDismissRequest = viewModel::cancelOpeningDelete,
        title = { Text("Delete Opening Stock") },
        text = {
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
        confirmButton = {
            PrimaryButton(
                text = "Delete",
                onClick = viewModel::confirmOpeningDelete,
                enabled = !state.openingDeleting,
                isLoading = state.openingDeleting,
                compact = true,
            )
        },
        dismissButton = {
            LinkButton(text = "Cancel", onClick = viewModel::cancelOpeningDelete)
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
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
    onSort: (com.example.cashbookbd.ui.reports.TableSortChoice?) -> Unit = {},
    onCellLink: (AppListRow) -> Unit = {},
) {
    when {
        state.isLoading -> Center { CircularProgressIndicator(color = MaterialTheme.colorScheme.onBackground) }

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
                state.currentPage, state.perPage, state.cellLink,
            ) {
                buildColumns(state, onToggleStatus, onEdit, onDelete, onOpeningEdit, onHistory, onDeepDelete, onMeasureEdit, onCellLink)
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
 * The web's totals row: every tile, always, in one horizontally scrolling
 * strip. A nought is written as a nought here, not the tables' dash — on a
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
    onCellLink: (AppListRow) -> Unit = {},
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
                val lines = if (col.format == com.example.cashbookbd.applist.CellFormat.ORDER_OUTSTANDING) 3 else 2
                val text = row.cells.getOrNull(ci).orEmpty()
                // A column the spec makes a link (the web's clickable Order No.)
                // draws underlined and hands the tap to the screen's navigator.
                if (state.cellLink?.columnKey == col.key) {
                    ReportTableCell.Slot {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            textDecoration = TextDecoration.Underline,
                            maxLines = lines,
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                                .clickable { onCellLink(row) },
                        )
                    }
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
    if (state.hasStatusToggle || hasEdit || hasDelete || hasHistory || state.openingEnabled || state.measureEnabled) {
        // Two icon buttons (or a button plus the toggle) need the wide column;
        // three or more (Edit + History + Delete) need it wider still.
        val actionCount = listOf(hasEdit, hasDelete, hasHistory, state.hasStatusToggle, state.openingEnabled, hasDeepDelete, state.measureEnabled)
            .count { it }
        val width = when {
            actionCount > 2 -> COL_ACTION_WIDE
            actionCount > 1 -> COL_ACTION_WITH_EDIT
            else -> COL_ACTION
        }
        add(
            ReportColumn("Action", ReportColWidth.Fixed(width), TextAlign.Center) { row, _ ->
                ReportTableCell.Slot {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (hasEdit) {
                            IconButton(
                                onClick = { onEdit(row) },
                                // Without an id there is nothing to open.
                                enabled = row.editId != null,
                                modifier = Modifier.size(EditButtonSize),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Edit",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        if (state.measureEnabled) {
                            // The measurement and packaging, in place of the
                            // web's four inline boxes.
                            IconButton(
                                onClick = { onMeasureEdit(row) },
                                enabled = row.opening != null,
                                modifier = Modifier.size(EditButtonSize),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Edit measurement",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        if (state.openingEnabled) {
                            // Opening stock entry (Product List while the branch
                            // is "Opening ongoing") — opens the IMEI/Qty/Rate dialog.
                            IconButton(
                                onClick = { onOpeningEdit(row) },
                                enabled = row.opening != null,
                                modifier = Modifier.size(EditButtonSize),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Set opening stock",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        if (hasHistory) {
                            IconButton(
                                onClick = { onHistory(row) },
                                enabled = row.historyId != null,
                                modifier = Modifier.size(EditButtonSize),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Info,
                                    contentDescription = "History",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        if (hasDelete) {
                            IconButton(
                                onClick = { onDelete(row) },
                                enabled = row.deleteId != null,
                                modifier = Modifier.size(EditButtonSize),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Delete",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                        if (hasDeepDelete) {
                            // The deeper delete: the product and its one old
                            // opening invoice. The server refuses unless every
                            // one of its conditions holds.
                            IconButton(
                                onClick = { onDeepDelete(row) },
                                enabled = row.deleteId != null,
                                modifier = Modifier.size(EditButtonSize),
                            ) {
                                // The web's second bin, a darker red than the first.
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = state.deepDeleteAction?.title,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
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

private val EditButtonSize = 36.dp

@Composable
private fun Center(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}
