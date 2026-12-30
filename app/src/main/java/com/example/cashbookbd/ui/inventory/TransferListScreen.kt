package com.example.cashbookbd.ui.inventory

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import com.example.cashbookbd.ui.components.AppTab
import com.example.cashbookbd.ui.components.LoadingState
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.LoadingOverlay
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.cashbookbd.data.repository.ComparisonRow
import com.example.cashbookbd.data.repository.InventoryMovementRepository
import com.example.cashbookbd.data.repository.TransferChallan
import com.example.cashbookbd.data.repository.TransferComparison
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppAlertDialog
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.accents
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.muted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// transfer_status meanings, as the web's TRANSFER_STATUS constant reads them.
private const val STATUS_IN_TRANSIT = 1
private const val STATUS_RECEIVED = 3
private const val STATUS_MISMATCH = 2

private const val KEY_IN_TRANSIT = "inTransit"
private const val KEY_MISMATCH = "mismatch"
private const val KEY_RECEIVED = "received"

/**
 * The routes the row actions open (wired in AppNavigation): the Branch Issue
 * form in edit mode, and the Branch Receive form against an issue.
 */
const val BRANCH_ISSUE_EDIT_ROUTE = "branch-transfer/edit"
const val BRANCH_RECEIVE_AGAINST_ROUTE = "branch-transfer/receive"

/** The status dropdown, named as the web names it. Receives have no in-transit. */
private fun statusOptions(received: Boolean): List<SelectorOption> = buildList {
    add(SelectorOption("", "All Status"))
    if (!received) add(SelectorOption(KEY_IN_TRANSIT, "\uD83D\uDE9A In Transit"))
    add(SelectorOption(KEY_MISMATCH, "\u26A0 Mismatch Found"))
    add(SelectorOption(KEY_RECEIVED, "\u2714 Fully Received"))
}

data class TransferListUiState(
    /** 0 = Issued challans, 1 = Received challans. */
    val tab: Int = 0,
    val isLoading: Boolean = false,
    val error: String? = null,
    val challans: List<TransferChallan> = emptyList(),

    // Same two filters as the web lists: free-text search (voucher, challan,
    // product, date, and the issue a receive is against) and a status.
    val search: String = "",
    /** "" = all; otherwise one of the keys in [statusOptions]. */
    val statusKey: String = "",

    // One challan compared at a time — two open at once and it stops being
    // clear which set of figures belongs to which voucher.
    val comparedId: Long? = null,
    val comparingId: Long? = null,
    val comparison: TransferComparison? = null,

    /** The signed-in user's branch: decides who may edit, delete or receive. */
    val myBranchId: Long? = null,
    /** Non-null shows the delete confirmation for that challan. */
    val pendingDelete: TransferChallan? = null,
    val deletingId: Long? = null,
    /** A one-off toast (delete done / refused). */
    val notice: String? = null,

    val sessionExpired: Boolean = false,
) {
    /**
     * The voucher belongs to the branch that raised it — on the issue list,
     * the sending branch (web TransferList.tsx:372-377).
     */
    fun isOwnVoucher(challan: TransferChallan): Boolean =
        tab == 0 && myBranchId != null && challan.fromBranchId == myBranchId

    /** Edit only while nothing has been received (web TransferList.tsx:379-383). */
    fun canEdit(challan: TransferChallan): Boolean =
        isOwnVoucher(challan) && challan.status == STATUS_IN_TRANSIT

    /** Only the destination branch receives, and only in transit (web TransferList.tsx:365-370). */
    fun canReceive(challan: TransferChallan): Boolean =
        tab == 0 && myBranchId != null && challan.toBranchId == myBranchId &&
            challan.status == STATUS_IN_TRANSIT
}

class TransferListViewModel(
    private val repository: InventoryMovementRepository,
    initialTab: Int = 0,
    myBranchId: Long? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TransferListUiState(tab = initialTab, myBranchId = myBranchId))
    val uiState: StateFlow<TransferListUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun onSearchChange(text: String) = _uiState.update { it.copy(search = text) }

    fun onStatusSelected(key: String) {
        _uiState.update { it.copy(statusKey = key) }
        load()
    }

    fun onTabSelected(tab: Int) {
        if (tab == _uiState.value.tab) return
        // The other tab's list stays on screen until this tab's lands (load()
        // replaces it and closes any open comparison then).
        // A status of one tab means nothing on the other, so it is cleared.
        _uiState.update { it.copy(tab = tab, statusKey = "") }
        load()
    }

    fun load() {
        val received = _uiState.value.tab == 1
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val s = _uiState.value
            // Issues filter on transfer_status (1 / 2 / 3); receives on received / mismatch.
            val statusParam = when {
                s.statusKey.isBlank() -> ""
                received -> if (s.statusKey == KEY_MISMATCH) "mismatch" else "received"
                else -> when (s.statusKey) {
                    KEY_IN_TRANSIT -> "1"
                    KEY_MISMATCH -> "2"
                    else -> "3"
                }
            }
            when (val result = repository.fetchChallans(received, s.search, statusParam)) {
                is Resource.Success -> _uiState.update {
                    it.copy(isLoading = false, challans = result.data, comparedId = null, comparison = null)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    /** Opens what was sent against what arrived, for one challan. */
    fun toggleComparison(challan: TransferChallan) {
        val state = _uiState.value
        if (state.comparedId == challan.id) {
            _uiState.update { it.copy(comparedId = null, comparison = null) }
            return
        }
        if (state.comparingId != null) return
        _uiState.update { it.copy(comparingId = challan.id) }
        viewModelScope.launch {
            when (val result = repository.fetchComparison(challan.id)) {
                is Resource.Success -> _uiState.update {
                    it.copy(comparingId = null, comparedId = challan.id, comparison = result.data)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        comparingId = null,
                        comparedId = null,
                        comparison = null,
                        error = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun askDelete(challan: TransferChallan) = _uiState.update { it.copy(pendingDelete = challan) }

    fun cancelDelete() = _uiState.update { it.copy(pendingDelete = null) }

    /**
     * Deletes the confirmed challan (`warehouse/transfer/destroy/{id}`, web
     * TransferList.tsx:117-145) and reloads. A refusal shows the server's reason.
     */
    fun confirmDelete() {
        val challan = _uiState.value.pendingDelete ?: return
        _uiState.update { it.copy(pendingDelete = null, deletingId = challan.id) }
        viewModelScope.launch {
            when (val result = repository.destroyTransfer(challan.id)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(deletingId = null, notice = result.data) }
                    load()
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        deletingId = null,
                        notice = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onNoticeShown() = _uiState.update { it.copy(notice = null) }

    fun onErrorShown() = _uiState.update { it.copy(error = null) }
    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context, initialTab: Int = 0) = viewModelFactory {
            initializer {
                TransferListViewModel(
                    repository = ServiceLocator.provideInventoryMovementRepository(
                        context.applicationContext,
                    ),
                    initialTab = initialTab,
                    myBranchId = ServiceLocator.provideSessionManager(context.applicationContext)
                        .state.value.settings?.branchId?.toLong(),
                )
            }
        }
    }
}

/**
 * The branch transfer register: issued challans on one tab, received ones on
 * the other, each row opening its issued-vs-received figures product by
 * product. The difference is the column worth reading, so it is the one that
 * carries colour: red where less landed than left, amber where more did, and
 * plain ink where the two agree — which is every line nobody needs to look
 * into.
 */
@Composable
fun TransferListScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * The web split the register into Transfer List and Receive List, each a
     * page of its own (react 2026-10). 0 / 1 pins this screen to one of them
     * and hides the tabs; null keeps the two-tab register.
     */
    fixedTab: Int? = null,
    viewModel: TransferListViewModel = viewModel(
        key = "transfer-list-${fixedTab ?: "both"}",
        factory = TransferListViewModel.provideFactory(LocalContext.current, fixedTab ?: 0),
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
    LaunchedEffect(state.notice) {
        state.notice?.let {
            Toast.makeText(context, com.example.cashbookbd.core.NavigationLabels.of("${it}"), Toast.LENGTH_LONG).show()
            viewModel.onNoticeShown()
        }
    }
    // Back from an edit or a receive: the list reloads, so the change shows.
    val returnedMessage = navController.currentBackStackEntry?.savedStateHandle
        ?.getStateFlow<String?>(Routes.CREATED_MESSAGE, null)
        ?.collectAsStateWithLifecycle()
    LaunchedEffect(returnedMessage?.value) {
        val message = returnedMessage?.value ?: return@LaunchedEffect
        navController.currentBackStackEntry?.savedStateHandle?.set(Routes.CREATED_MESSAGE, null)
        Toast.makeText(context, com.example.cashbookbd.core.NavigationLabels.of("${message}"), Toast.LENGTH_LONG).show()
        viewModel.load()
    }

    state.pendingDelete?.let { challan ->
        AppAlertDialog(
            title = "Delete this transfer?",
            message = if (challan.vrNo.isNotBlank()) "Delete voucher ${challan.vrNo}?" else "Delete this transfer?",
            confirmText = "Delete",
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::cancelDelete,
            destructive = true,
        )
    }

    AuthenticatedShell(
        title = when (fixedTab) {
            0 -> "Transfer List"
            1 -> "Receive List"
            else -> "Branch Transfer List"
        },
        currentRoute = Routes.BRANCH_TRANSFER,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (fixedTab == null) TabRow(selectedTabIndex = state.tab) {
                AppTab(
                    selected = state.tab == 0,
                    onClick = { viewModel.onTabSelected(0) },
                    text = { Text("Issued") },
                )
                AppTab(
                    selected = state.tab == 1,
                    onClick = { viewModel.onTabSelected(1) },
                    text = { Text("Received") },
                )
            }

            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                AppTextField(
                    value = state.search,
                    onValueChange = viewModel::onSearchChange,
                    label = "Search voucher, challan, product or date",
                    imeAction = ImeAction.Search,
                    keyboardActions = KeyboardActions(onSearch = { viewModel.load() }),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                val options = statusOptions(state.tab == 1)
                AppSelectDropdown(
                    label = "Status",
                    options = options,
                    selected = options.firstOrNull { it.id == state.statusKey } ?: options.first(),
                    onSelected = { viewModel.onStatusSelected(it.id) },
                )
            }

            Box(modifier = Modifier.fillMaxSize()) {
                when {
                    // First load only: a tab switch keeps the last list up under the overlay.
                    state.isLoading && state.challans.isEmpty() -> Box(
                        Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) { LoadingState() }

                    state.error != null -> Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // A request that failed is not the same as a period with no
                        // challans, and the list must not read as the second when
                        // it was the first.
                        Text(
                            text = state.error!!,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                        )
                        LinkButton(text = "Retry", onClick = viewModel::load)
                    }

                    state.challans.isEmpty() -> Box(
                        Modifier.fillMaxSize().padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (state.tab == 0) "No challan issued yet." else "No challan received yet.",
                            color = MaterialTheme.appColors.textOnScreenMuted,
                        )
                    }

                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(state.challans, key = { it.id }) { challan ->
                            ChallanCard(
                                challan = challan,
                                isOpen = state.comparedId == challan.id,
                                isComparing = state.comparingId == challan.id,
                                comparison = state.comparison.takeIf { state.comparedId == challan.id },
                                onToggle = { viewModel.toggleComparison(challan) },
                                canEdit = state.canEdit(challan),
                                canDelete = state.isOwnVoucher(challan),
                                canReceive = state.canReceive(challan),
                                isDeleting = state.deletingId == challan.id,
                                onEdit = { navController.navigate("$BRANCH_ISSUE_EDIT_ROUTE/${challan.id}") },
                                onDelete = { viewModel.askDelete(challan) },
                                onReceive = { navController.navigate("$BRANCH_RECEIVE_AGAINST_ROUTE/${challan.id}") },
                            )
                        }
                    }
                }
                // Over the list, not in it: the challans stay put while the tab loads.
                LoadingOverlay(state.isLoading && state.challans.isNotEmpty())
            }
        }
    }
}

@Composable
private fun ChallanCard(
    challan: TransferChallan,
    isOpen: Boolean,
    isComparing: Boolean,
    comparison: TransferComparison?,
    onToggle: () -> Unit,
    canEdit: Boolean = false,
    canDelete: Boolean = false,
    canReceive: Boolean = false,
    isDeleting: Boolean = false,
    onEdit: () -> Unit = {},
    onDelete: () -> Unit = {},
    onReceive: () -> Unit = {},
) {
    val onScreen = MaterialTheme.colorScheme.onBackground

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = challan.vrNo.ifBlank { challan.challanNumber.ifBlank { "#${challan.id}" } },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = AppFontWeight.SemiBold,
                        color = onScreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (challan.issueVrNo.isNotBlank()) {
                        Text(
                            text = "against ${challan.issueVrNo}",
                            style = MaterialTheme.typography.labelSmall,
                            color = onScreen.muted(),
                        )
                    }
                    val info = listOf(challan.date, challan.challanNumber)
                        .filter { it.isNotBlank() }
                        .distinct()
                        .joinToString(" | ")
                    if (info.isNotBlank()) {
                        Text(
                            text = info,
                            style = MaterialTheme.typography.labelSmall,
                            color = onScreen.muted(),
                        )
                    }
                }
                // The destination branch receives by pressing In Transit itself (web 04576fac).
                StatusPill(challan, onClick = if (canReceive) onReceive else null)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${challan.fromBranch.ifBlank { "-" }} → ${challan.toBranch.ifBlank { "-" }}",
                style = MaterialTheme.typography.bodySmall,
                color = onScreen,
            )
            LinkButton(
                text = when {
                    isComparing -> "Loading…"
                    isOpen -> "Hide issued vs received"
                    else -> "Issued vs received"
                },
                onClick = onToggle,
                enabled = !isComparing,
            )
            // The sending branch edits (in transit only) and deletes its own
            // voucher; the destination receives it (web TransferList.tsx:385-430).
            if (canEdit || canDelete || canReceive) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (canEdit) LinkButton(text = "Edit", onClick = onEdit)
                    if (canDelete) LinkButton(
                        text = if (isDeleting) "Deleting…" else "Delete",
                        onClick = onDelete,
                        enabled = !isDeleting,
                    )
                    if (canReceive) LinkButton(text = "Receive", onClick = onReceive)
                }
            }
            if (isOpen && comparison != null) {
                ComparisonTable(comparison)
            }
        }
    }
}

/**
 * In Transit amber, Fully Received green, Mismatch Found red — the web list's
 * status pills. A challan is a mismatch when the issue was only part received
 * (status 2) or, on a receive, when the API says what arrived disagrees with
 * what was sent (more or less).
 */
@Composable
private fun StatusPill(challan: TransferChallan, onClick: (() -> Unit)? = null) {
    val (label, color) = when {
        challan.isMismatch || challan.status == STATUS_MISMATCH ->
            "\u26A0 Mismatch Found" to MaterialTheme.appColors.dangerText
        challan.status == STATUS_IN_TRANSIT -> "\uD83D\uDE9A In Transit" to MaterialTheme.accents.amber
        challan.status == STATUS_RECEIVED -> "\u2714 Fully Received" to MaterialTheme.appColors.success
        else -> return
    }
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = AppFontWeight.SemiBold,
        color = color,
        modifier = if (onClick != null) {
            Modifier
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp))
                .border(1.dp, color.copy(alpha = 0.5f), androidx.compose.foundation.shape.RoundedCornerShape(4.dp))
                .clickable(onClickLabel = "Receive", onClick = onClick)
                .padding(horizontal = 6.dp, vertical = 3.dp)
        } else Modifier,
    )
}

/**
 * The figures product by product. The difference carries the colour: red where
 * less landed than left, amber where more did, plain ink where the two agree.
 *
 * A consignment is rarely one price. Nine freezers can be three bought at
 * 3,500, three at 4,000 and three at 4,500, and the branch receiving them has
 * to know which: that is what its stock is now worth, and what a later sale is
 * measured against. So each line carries its cost, and one with several rates
 * opens to show the layers behind it — the breakdown is behind a tap because
 * most lines do not need it. Where there is more than one price no rate is
 * shown rather than an average: the total is real money and stays, but an
 * average rate is not a price anything was bought at. Challans raised before
 * transfers carried their cost show no cost line at all — a row of dashes on
 * every line is worse than no line.
 */
@Composable
private fun ComparisonTable(comparison: TransferComparison) {
    val onScreen = MaterialTheme.colorScheme.onBackground
    val gridLine = MaterialTheme.appColors.gridLine
    val hasCost = comparison.rows.any { it.amount > 0 }
    var openRows by remember(comparison) { mutableStateOf(emptySet<Int>()) }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Which voucher is which — the web panel's "Issue: … → Receive: …".
        if (comparison.issueVrNo.isNotBlank()) {
            Text(
                text = "Issue: ${comparison.issueVrNo} \u2192 Receive: " +
                    comparison.receiveVrNos.joinToString(", ").ifBlank { "-" },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = AppFontWeight.SemiBold,
                color = onScreen,
            )
            Spacer(Modifier.height(4.dp))
        }
        val totalDiff = comparison.totals?.difference ?: 0.0
        if (comparison.isReceived && totalDiff != 0.0) {
            Text(
                text = "\u26A0 Mismatch: issued ${qty(comparison.totals?.issuedQty ?: 0.0)}, " +
                    "received ${qty(comparison.totals?.receivedQty ?: 0.0)} " +
                    "(difference ${if (totalDiff > 0) "+" else ""}${qty(totalDiff)})",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = AppFontWeight.SemiBold,
                color = MaterialTheme.appColors.dangerText,
            )
            Spacer(Modifier.height(4.dp))
        }
        if (!comparison.isReceived) {
            Text(
                text = "Nothing received against this challan yet.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.appColors.dangerText,
            )
            Spacer(Modifier.height(4.dp))
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            HeaderCell("Product", 2f)
            HeaderCell("Issued", 1f, TextAlign.End)
            HeaderCell("Rcv", 1f, TextAlign.End)
            HeaderCell("Dmg", 1f, TextAlign.End)
            HeaderCell("Short", 1f, TextAlign.End)
            HeaderCell("Diff", 1f, TextAlign.End)
        }
        HorizontalDivider(color = gridLine)
        if (comparison.rows.isEmpty()) {
            Text(
                text = "No product on this challan",
                style = MaterialTheme.typography.bodySmall,
                color = onScreen.muted(),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
        } else {
            comparison.rows.forEachIndexed { index, row ->
                if (index > 0) HorizontalDivider(color = gridLine)
                ComparisonRowLine(row, nameWeight = 2f)
                if (hasCost && row.amount > 0) {
                    CostLine(
                        row = row,
                        isOpen = index in openRows,
                        onToggle = {
                            openRows =
                                if (index in openRows) openRows - index else openRows + index
                        },
                    )
                }
            }
            comparison.totals?.let { totals ->
                HorizontalDivider(color = gridLine)
                ComparisonRowLine(totals.copy(productName = "Total"), nameWeight = 2f, bold = true)
                if (hasCost && totals.amount > 0) {
                    Text(
                        text = "Amount ${AmountFormat.format(totals.amount)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = AppFontWeight.SemiBold,
                        color = onScreen,
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    )
                }
            }
        }
    }
}

/**
 * What a comparison line cost. One price reads "@ 3,500 = 31,500"; several
 * read as a count that opens to the real prices — never their average.
 */
@Composable
private fun CostLine(row: ComparisonRow, isOpen: Boolean, onToggle: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onBackground.muted()
    val canOpen = row.costLayers.size > 1

    Text(
        text = when {
            row.rate != null -> "@ ${AmountFormat.format(row.rate!!)} = ${AmountFormat.format(row.amount)}"
            else -> "${row.costLayers.size} rates = ${AmountFormat.format(row.amount)} ${if (isOpen) "▴" else "▾"}"
        },
        style = MaterialTheme.typography.labelSmall,
        color = if (canOpen) MaterialTheme.colorScheme.primary else muted,
        modifier = Modifier
            .fillMaxWidth()
            .let { if (canOpen) it.clickable(onClick = onToggle) else it }
            .padding(horizontal = 2.dp, vertical = 1.dp),
    )
    if (isOpen && canOpen) {
        row.costLayers.forEach { layer ->
            Text(
                text = "${qty(layer.qty)} @ ${AmountFormat.format(layer.rate)} = ${AmountFormat.format(layer.amount)}",
                style = MaterialTheme.typography.labelSmall,
                color = muted,
                modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 2.dp),
            )
        }
    }
}

@Composable
private fun ComparisonRowLine(row: ComparisonRow, nameWeight: Float, bold: Boolean = false) {
    val onScreen = MaterialTheme.colorScheme.onBackground
    val weight = if (bold) AppFontWeight.SemiBold else null

    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Cell(row.productName, nameWeight, TextAlign.Start, onScreen, weight)
        Cell(qty(row.issuedQty), 1f, TextAlign.End, onScreen, weight)
        Cell(qty(row.receivedQty), 1f, TextAlign.End, onScreen, weight)
        Cell(qty(row.damagedQty), 1f, TextAlign.End, onScreen, weight)
        Cell(qty(row.shortQty), 1f, TextAlign.End, onScreen, weight)
        val diffColor = when {
            row.difference < 0 -> MaterialTheme.appColors.dangerText
            row.difference > 0 -> MaterialTheme.accents.amber
            else -> onScreen
        }
        Cell(
            text = if (row.difference > 0) "+${qty(row.difference)}" else qty(row.difference),
            weight = 1f,
            align = TextAlign.End,
            color = diffColor,
            fontWeight = if (row.difference != 0.0) AppFontWeight.SemiBold else weight,
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.HeaderCell(
    text: String,
    weight: Float,
    align: TextAlign = TextAlign.Start,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = AppFontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = align,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(weight).padding(horizontal = 2.dp),
    )
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Cell(
    text: String,
    weight: Float,
    align: TextAlign,
    color: androidx.compose.ui.graphics.Color,
    fontWeight: androidx.compose.ui.text.font.FontWeight? = null,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = fontWeight,
        color = color,
        textAlign = align,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(weight).padding(horizontal = 2.dp),
    )
}

/** Whole quantities without a trailing .0; zero as "0", as the web shows. */
private fun qty(value: Double): String = AmountFormat.format(value, 0)
