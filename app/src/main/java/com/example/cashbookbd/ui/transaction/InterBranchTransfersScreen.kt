package com.example.cashbookbd.ui.transaction

import com.example.cashbookbd.ui.components.AppTab
import com.example.cashbookbd.ui.components.LoadingState
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.DateFormat
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jLong
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jRows
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.remote.WebApi
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.session.Permissions
import com.example.cashbookbd.ui.components.AppDateField
import com.example.cashbookbd.ui.components.AppDialog
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.FormMessage
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.accents
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/*
 * Inter-Branch Transfers — a port of the web's InterBranchTransfers page.
 *
 * Nothing is SENT here: a transfer is opened by an Inter-Branch line on a cash
 * or bank payment. This is where both ends watch it, the destination receives
 * it (a real receipt voucher, server-posted) and either end reverses it.
 * API: GET inter-branch/transfer/incoming|outgoing (foundData paginator,
 * camelCase perPage), GET .../accounts, POST .../receive and .../reverse —
 * refusals are notFound() (success:false).
 */

const val INTER_BRANCH_ROUTE = "transactions/inter-branch"

private val STATUS_FILTERS = listOf(
    SelectorOption("", "All"),
    SelectorOption("1", "Pending Receive"),
    SelectorOption("2", "Received"),
)

private val STATUS_LABELS = mapOf(1 to "Pending Receive", 2 to "Received", 3 to "Cancelled", 4 to "Reversed")

data class InterBranchTransfer(
    val id: Long,
    val reference: String,
    val amount: Double,
    val status: Int,
    val statusLabel: String,
    val note: String,
    val fromBranch: String,
    val toBranch: String,
    val paymentDate: String,
    val paymentVrNo: String,
    val receiptVrNo: String,
    val receiptDate: String,
    val receivedBy: String,
    val receivedAt: String,
    val paymentApproved: Boolean,
    val receiptApproved: Boolean,
    val reversalReason: String,
    val reversedBy: String,
    val reversedAt: String,
    /** "Receipt reversed …" line for a pending transfer whose receipt was undone. */
    val lastReceiptReversal: String,
)

private fun JsonObject.toTransfer(): InterBranchTransfer {
    val event = jObj("last_event")
    val reversal = event?.takeIf { it.jStr("event") == "receipt_reversed" }?.let { e ->
        buildString {
            append("Receipt reversed ${DateFormat.dayMonthYear(e.jStr("at"))}")
            e.jStr("user_name").takeIf { it.isNotBlank() }?.let { append(" by $it") }
            e.jStr("branch_name").takeIf { it.isNotBlank() }?.let { append(" ($it)") }
            e.jStr("reason").takeIf { it.isNotBlank() }?.let { append(" — $it") }
        }
    }.orEmpty()
    return InterBranchTransfer(
        id = jLong("id") ?: 0L,
        reference = jStr("reference"),
        amount = jNum("amount"),
        status = jInt("status") ?: 0,
        statusLabel = jStr("status_label"),
        note = jStr("note"),
        fromBranch = jStr("from_branch_name"),
        toBranch = jStr("to_branch_name"),
        paymentDate = jStr("payment_date"),
        paymentVrNo = jStr("payment_vr_no"),
        receiptVrNo = jStr("receipt_vr_no"),
        receiptDate = jStr("receipt_date"),
        receivedBy = jStr("received_by_name"),
        receivedAt = jStr("received_at"),
        paymentApproved = jBool("payment_is_approved"),
        receiptApproved = jBool("receipt_is_approved"),
        reversalReason = jStr("reversal_reason"),
        reversedBy = jStr("reversed_by_name"),
        reversedAt = jStr("reversed_at"),
        lastReceiptReversal = reversal,
    )
}

data class InterBranchUiState(
    /** 0 = Incoming, 1 = Outgoing. */
    val tab: Int = 0,
    val status: SelectorOption = STATUS_FILTERS.first(),
    val reference: String = "",
    val from: SimpleDate? = null,
    val to: SimpleDate? = null,
    val page: Int = 1,
    val lastPage: Int = 1,
    val isLoading: Boolean = false,
    val error: String? = null,
    val rows: List<InterBranchTransfer> = emptyList(),

    // Receive dialog
    val receiving: InterBranchTransfer? = null,
    val accounts: List<SelectorOption> = emptyList(),
    val accountsLoading: Boolean = false,
    val account: SelectorOption? = null,

    // Reverse dialog ("full" from the sender, "receipt" from the destination)
    val reversing: InterBranchTransfer? = null,
    val reason: String = "",

    val saving: Boolean = false,
    val dialogError: String? = null,
    val message: String? = null,
    val sessionExpired: Boolean = false,
)

class InterBranchTransfersViewModel(private val api: WebApi) : ViewModel() {

    private val _uiState = MutableStateFlow(InterBranchUiState())
    val uiState: StateFlow<InterBranchUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun onTab(tab: Int) {
        if (tab == _uiState.value.tab) return
        _uiState.update { it.copy(tab = tab, page = 1, rows = emptyList()) }
        load()
    }

    fun onStatus(o: SelectorOption) {
        _uiState.update { it.copy(status = o, page = 1) }
        load()
    }

    fun onReference(v: String) = _uiState.update { it.copy(reference = v) }
    fun onFrom(d: SimpleDate) = _uiState.update { it.copy(from = d) }
    fun onTo(d: SimpleDate) = _uiState.update { it.copy(to = d) }

    fun apply() {
        _uiState.update { it.copy(page = 1) }
        load()
    }

    fun reset() {
        _uiState.update { it.copy(status = STATUS_FILTERS.first(), reference = "", from = null, to = null, page = 1) }
        load()
    }

    fun goToPage(page: Int) {
        _uiState.update { it.copy(page = page) }
        load()
    }

    fun load() {
        val s = _uiState.value
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val params = buildMap {
                put("page", s.page.toString())
                put("perPage", "15")
                if (s.status.id.isNotBlank()) put("status", s.status.id)
                if (s.reference.isNotBlank()) put("reference", s.reference.trim())
                s.from?.let { put("from_date", it.toApi()) }
                s.to?.let { put("to_date", it.toApi()) }
            }
            val path = if (s.tab == 0) "inter-branch/transfer/incoming" else "inter-branch/transfer/outgoing"
            when (val r = api.get(path, params, emptyOnNotFound = true)) {
                is Resource.Success -> {
                    val pager = r.data.jPayload()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            rows = r.data.jRows().map { o -> o.toTransfer() },
                            lastPage = (pager.jInt("last_page") ?: 1).coerceAtLeast(1),
                        )
                    }
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isLoading = false, rows = emptyList(), error = r.message, sessionExpired = it.sessionExpired || r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    // ---- Receive -------------------------------------------------------------

    fun openReceive(t: InterBranchTransfer) {
        _uiState.update { it.copy(receiving = t, account = null, dialogError = null, accountsLoading = true) }
        viewModelScope.launch {
            val r = api.get("inter-branch/transfer/accounts")
            _uiState.update {
                when (r) {
                    is Resource.Success -> it.copy(
                        accountsLoading = false,
                        accounts = r.data.jRows().map { a -> SelectorOption(a.jStr("id"), "${a.jStr("group")} — ${a.jStr("name")}") },
                    )
                    is Resource.Error -> it.copy(accountsLoading = false, dialogError = r.message, sessionExpired = it.sessionExpired || r.isUnauthorized)
                    Resource.Loading -> it
                }
            }
        }
    }

    fun onAccount(o: SelectorOption) = _uiState.update { it.copy(account = o) }

    /** Posts a REAL receipt voucher on the server. */
    fun receive() {
        val s = _uiState.value
        val t = s.receiving ?: return
        val account = s.account?.id?.toLongOrNull()
        if (account == null) {
            _uiState.update { it.copy(dialogError = "Select the cash or bank account the money is received into.") }
            return
        }
        _uiState.update { it.copy(saving = true, dialogError = null) }
        viewModelScope.launch {
            val body = JsonObject().apply {
                addProperty("transfer_id", t.id)
                addProperty("receive_coa4_id", account)
            }
            when (val r = api.post("inter-branch/transfer/receive", body)) {
                is Resource.Success -> {
                    val d = r.data.jPayload()
                    val msg = if (d.jBool("already_received")) "This transfer was already received."
                    else "Received. Receipt ${d.jStr("vr_no")}".trim() + "."
                    _uiState.update { it.copy(saving = false, receiving = null, message = msg) }
                    load()
                }
                is Resource.Error -> _uiState.update {
                    it.copy(saving = false, dialogError = r.message, sessionExpired = it.sessionExpired || r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    // ---- Reverse -------------------------------------------------------------

    fun openReverse(t: InterBranchTransfer) =
        _uiState.update { it.copy(reversing = t, reason = "", dialogError = null) }

    fun onReason(v: String) = _uiState.update { it.copy(reason = v) }

    /** Posts the mirror journals on the server. */
    fun reverse() {
        val s = _uiState.value
        val t = s.reversing ?: return
        if (s.reason.trim().length < 3) {
            _uiState.update { it.copy(dialogError = "Enter a reason for the reversal.") }
            return
        }
        val scope = if (s.tab == 1) "full" else "receipt"
        _uiState.update { it.copy(saving = true, dialogError = null) }
        viewModelScope.launch {
            val body = JsonObject().apply {
                addProperty("transfer_id", t.id)
                addProperty("reason", s.reason.trim())
                addProperty("scope", scope)
            }
            when (val r = api.post("inter-branch/transfer/reverse", body)) {
                is Resource.Success -> {
                    val msg = if (scope == "receipt") "Receipt for ${t.reference} reversed. It is pending receive again."
                    else "Transfer ${t.reference} reversed."
                    _uiState.update { it.copy(saving = false, reversing = null, message = msg) }
                    load()
                }
                is Resource.Error -> _uiState.update {
                    it.copy(saving = false, dialogError = r.message, sessionExpired = it.sessionExpired || r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun closeDialogs() = _uiState.update { if (it.saving) it else it.copy(receiving = null, reversing = null, dialogError = null) }
    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer { InterBranchTransfersViewModel(ServiceLocator.provideWebApi(context.applicationContext)) }
        }
    }
}

@Composable
fun InterBranchTransfersScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: InterBranchTransfersViewModel = viewModel(
        factory = InterBranchTransfersViewModel.provideFactory(LocalContext.current),
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val sessionManager = androidx.compose.runtime.remember { ServiceLocator.provideSessionManager(context) }
    val session by sessionManager.state.collectAsStateWithLifecycle()
    val canReceive = Permissions.has(session.permissions, "interbranch.transfer.receive")
    val canReverse = Permissions.has(session.permissions, "interbranch.transfer.reverse")
    // The receipt-only reversal has its own key; receiving does not imply it.
    val canReverseReceipt = Permissions.has(session.permissions, "inter_branch.receipt.reverse")

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    AuthenticatedShell(
        title = "Inter-Branch Transfers",
        currentRoute = Routes.TRANSACTIONS,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxSize()) {
            TabRow(selectedTabIndex = state.tab) {
                AppTab(selected = state.tab == 0, onClick = { viewModel.onTab(0) }, text = { Text("Incoming") })
                AppTab(selected = state.tab == 1, onClick = { viewModel.onTab(1) }, text = { Text("Outgoing") })
            }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppSelectDropdown("Status", STATUS_FILTERS, state.status, viewModel::onStatus, Modifier.weight(1f))
                    AppTextField(state.reference, viewModel::onReference, label = "Reference", modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppDateField("From", state.from, viewModel::onFrom, Modifier.weight(1f), placeholder = "dd/mm/yyyy")
                    AppDateField("To", state.to, viewModel::onTo, Modifier.weight(1f), placeholder = "dd/mm/yyyy")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton("Apply", viewModel::apply, Modifier.weight(1f), isLoading = state.isLoading)
                    SecondaryButton("Reset", viewModel::reset, Modifier.weight(1f))
                }
                FormMessage(text = state.message, isError = false)
            }

            Box(Modifier.fillMaxSize()) {
                when {
                    state.isLoading && state.rows.isEmpty() ->
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingState() }
                    state.error != null -> Column(
                        Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(state.error!!, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center)
                        LinkButton(text = "Retry", onClick = viewModel::load)
                    }
                    state.rows.isEmpty() -> Text(
                        text = if (state.tab == 0) {
                            "No incoming inter-branch transfers. When another branch sends money to yours, it appears here."
                        } else {
                            "No outgoing inter-branch transfers. Pay a branch through its Inter-Branch account head on the Cash/Bank Payment screen and it appears here."
                        },
                        color = MaterialTheme.appColors.textOnScreenMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                    )
                    else -> LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(state.rows, key = { it.id }) { t ->
                            val outgoing = state.tab == 1
                            val received = t.status == 2
                            // An approved voucher is final (the API refuses it too).
                            val approved = if (outgoing) t.paymentApproved || t.receiptApproved else t.receiptApproved
                            TransferCard(
                                t = t,
                                outgoing = outgoing,
                                showReceive = !outgoing && t.status == 1 && canReceive,
                                showReverse = received && !approved && (if (outgoing) canReverse else canReverseReceipt),
                                showApproved = received && approved,
                                onReceive = { viewModel.openReceive(t) },
                                onReverse = { viewModel.openReverse(t) },
                            )
                        }
                        if (state.lastPage > 1) item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                LinkButton("Previous", { viewModel.goToPage(state.page - 1) }, enabled = state.page > 1 && !state.isLoading)
                                Text("${state.page} / ${state.lastPage}", style = MaterialTheme.typography.bodySmall)
                                LinkButton("Next", { viewModel.goToPage(state.page + 1) }, enabled = state.page < state.lastPage && !state.isLoading)
                            }
                        }
                    }
                }
            }
        }
    }

    state.receiving?.let { t ->
        AppDialog(
            title = "Receive Inter-Branch Transfer",
            confirmText = "Receive",
            onConfirm = viewModel::receive,
            onDismiss = viewModel::closeDialogs,
            isLoading = state.saving,
            confirmEnabled = !state.accountsLoading,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                InfoLine("From", t.fromBranch.ifBlank { "-" })
                InfoLine("Reference", t.reference)
                InfoLine("Payment Date", DateFormat.dayMonthYear(t.paymentDate))
                InfoLine("Amount", AmountFormat.format(t.amount))
                if (t.note.isNotBlank()) Text(t.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textMuted)
                AppSelectDropdown(
                    label = "Receive Into (Cash / Bank)",
                    options = state.accounts,
                    selected = state.account,
                    onSelected = viewModel::onAccount,
                    enabled = !state.accountsLoading,
                    placeholder = if (state.accountsLoading) "Loading…" else "Select account",
                )
                FormMessage(text = state.dialogError, isError = true)
            }
        }
    }

    state.reversing?.let { t ->
        val receipt = state.tab == 0
        AppDialog(
            title = if (receipt) "Reverse Receipt" else "Reverse Transfer",
            confirmText = if (receipt) "Reverse Receipt" else "Reverse Transfer",
            onConfirm = viewModel::reverse,
            onDismiss = viewModel::closeDialogs,
            isLoading = state.saving,
            destructive = true,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                InfoLine("Reference", t.reference)
                InfoLine("Amount", AmountFormat.format(t.amount))
                InfoLine("From → To", "${t.fromBranch} → ${t.toBranch}")
                InfoLine("Received", DateFormat.dayMonthYear(t.receiptDate) + (t.receivedBy.takeIf { it.isNotBlank() }?.let { " by $it" } ?: ""))
                Text(
                    text = if (receipt) {
                        "Undoes only this branch's receipt. The sender's payment stands and the transfer returns to Pending."
                    } else {
                        "Undoes both sides. The transfer becomes Reversed and the sender enters a fresh payment."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.appColors.textMuted,
                )
                AppTextField(state.reason, viewModel::onReason, label = "Reason", multiline = true)
                FormMessage(text = state.dialogError, isError = true)
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textMuted)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = AppFontWeight.SemiBold, textAlign = TextAlign.End)
    }
}

@Composable
private fun TransferCard(
    t: InterBranchTransfer,
    outgoing: Boolean,
    showReceive: Boolean,
    showReverse: Boolean,
    showApproved: Boolean,
    onReceive: () -> Unit,
    onReverse: () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.appColors.textMuted
    val statusColor = when (t.status) {
        2 -> MaterialTheme.appColors.success
        3 -> muted
        4 -> MaterialTheme.appColors.danger
        else -> MaterialTheme.accents.amber
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = (if (outgoing) t.toBranch else t.fromBranch).ifBlank { "-" },
                    fontWeight = AppFontWeight.SemiBold,
                    color = ink,
                    modifier = Modifier.weight(1f),
                )
                Text(AmountFormat.format(t.amount), fontWeight = AppFontWeight.Bold, color = ink)
            }
            Text(
                "${t.reference}  ·  ${DateFormat.dayMonthYear(t.paymentDate)}",
                style = MaterialTheme.typography.bodySmall,
                color = muted,
            )
            if (t.note.isNotBlank()) Text(t.note, style = MaterialTheme.typography.bodySmall, color = muted)
            if (outgoing) {
                if (t.receivedBy.isNotBlank() || t.receivedAt.isNotBlank()) {
                    Text(
                        "Received by ${t.receivedBy.ifBlank { "-" }}, ${DateFormat.dayMonthYearLocal(t.receivedAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = muted,
                    )
                }
                if (t.paymentVrNo.isNotBlank()) {
                    Text(
                        t.paymentVrNo + (t.receiptVrNo.takeIf { it.isNotBlank() }?.let { " → $it" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = muted,
                    )
                }
            }
            Text(
                t.statusLabel.ifBlank { STATUS_LABELS[t.status] ?: "-" },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = AppFontWeight.SemiBold,
                color = statusColor,
            )
            if (t.status == 4 && t.reversalReason.isNotBlank()) {
                Text(
                    t.reversalReason +
                        (t.reversedBy.takeIf { it.isNotBlank() }?.let { " — $it" } ?: "") +
                        (t.reversedAt.takeIf { it.isNotBlank() }?.let { ", ${DateFormat.dayMonthYear(it)}" } ?: ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = muted,
                )
            }
            if (t.status == 1 && t.lastReceiptReversal.isNotBlank()) {
                Text(t.lastReceiptReversal, style = MaterialTheme.typography.labelSmall, color = muted)
            }
            if (showReceive || showReverse || showApproved) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (showApproved) {
                        Text("Approved", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.appColors.success)
                    }
                    if (showReceive) LinkButton("Receive", onReceive)
                    if (showReverse) {
                        LinkButton(
                            if (outgoing) "Reverse Transfer" else "Reverse Receipt",
                            onReverse,
                            color = MaterialTheme.appColors.danger,
                        )
                    }
                }
            }
        }
    }
}
