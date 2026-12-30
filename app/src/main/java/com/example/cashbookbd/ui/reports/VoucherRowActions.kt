package com.example.cashbookbd.ui.reports

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.TradeLedgerRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.VoucherEditRow
import com.example.cashbookbd.session.Permissions
import com.example.cashbookbd.ui.components.AppAlertDialog
import com.example.cashbookbd.ui.components.AppLoader
import com.example.cashbookbd.ui.theme.accents
import com.example.cashbookbd.ui.theme.appColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** One report row's voucher, as the web ACTION column (VoucherActionButtons) reads it. */
data class VoucherActionRow(
    /** main_trx_master id the approve endpoints key on; 0 = nothing to act on. */
    val voucherId: Long,
    val vrNo: String,
    val isApproved: Boolean,
    /** What Edit needs to find the voucher's screen; null = no Edit. */
    val edit: VoucherEditRow? = null,
)

/**
 * The broad edit gate the web's Cash Book, Bank Book, Cash & Bank Book and
 * Purchase Ledger use (CashBook.tsx:122-127): any one of these opens Edit.
 */
val BOOK_EDIT_PERMISSIONS = listOf("purchase.edit", "sales.edit", "cash.received.edit", "cash.payment.edit")

/**
 * The approve / remove-approval pair of a report's ACTION column, the same
 * endpoints the web rows post to (`accounts/voucher/approved/{id}` and
 * `admin/voucher/remove/approval`, via [TradeLedgerRepository]). Both ask
 * first; on success the report is re-run so the icons say what is now true.
 */
@Stable
class VoucherRowActions internal constructor(
    val canApprove: Boolean,
    val canRemoveApproval: Boolean,
    private val scope: CoroutineScope,
    private val repository: TradeLedgerRepository,
    private val context: Context,
    private val onChanged: () -> Unit,
    private val onUnauthorized: () -> Unit,
) {
    var busyId by mutableStateOf<Long?>(null)
        private set
    var pendingApprove by mutableStateOf<VoucherActionRow?>(null)
        private set
    var pendingRemove by mutableStateOf<VoucherActionRow?>(null)
        private set

    val anyAction: Boolean get() = canApprove || canRemoveApproval

    /** Web canShowApproveAction: the permission, a voucher number and an id. */
    fun showsApprove(row: VoucherActionRow): Boolean =
        canApprove && row.vrNo.isNotBlank() && row.voucherId > 0

    /** Web canShowRemoveApprovalAction: the same, on an approved voucher. */
    fun showsRemove(row: VoucherActionRow): Boolean =
        canRemoveApproval && row.vrNo.isNotBlank() && row.voucherId > 0 && row.isApproved

    fun requestApprove(row: VoucherActionRow) {
        if (busyId == null && !row.isApproved) pendingApprove = row
    }

    fun requestRemove(row: VoucherActionRow) {
        if (busyId == null) pendingRemove = row
    }

    fun cancel() {
        pendingApprove = null
        pendingRemove = null
    }

    fun confirmApprove() {
        val row = pendingApprove ?: return
        run(row) { repository.approveVoucher(row.voucherId) }
    }

    fun confirmRemove() {
        val row = pendingRemove ?: return
        run(row) { repository.removeApproval(row.voucherId, row.vrNo) }
    }

    private fun run(row: VoucherActionRow, action: suspend () -> Resource<String>) {
        if (busyId != null) return
        cancel()
        busyId = row.voucherId
        scope.launch {
            val result = action()
            busyId = null
            when (result) {
                is Resource.Success -> {
                    Toast.makeText(context, com.example.cashbookbd.core.NavigationLabels.of("${result.data}"), Toast.LENGTH_SHORT).show()
                    onChanged()
                }
                is Resource.Error -> {
                    Toast.makeText(context, com.example.cashbookbd.core.NavigationLabels.of("${result.message}"), Toast.LENGTH_SHORT).show()
                    if (result.isUnauthorized) onUnauthorized()
                }
                Resource.Loading -> Unit
            }
        }
    }
}

/** The session's approve pair: `cashbook.approved` and `remove.approval`, as on the web. */
@Composable
fun rememberVoucherRowActions(
    onChanged: () -> Unit,
    onUnauthorized: () -> Unit = {},
): VoucherRowActions {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val changed by rememberUpdatedState(onChanged)
    val unauthorized by rememberUpdatedState(onUnauthorized)
    return remember(context, scope) {
        val app = context.applicationContext
        val permissions = ServiceLocator.provideSessionManager(app).state.value.settings?.permissions
        VoucherRowActions(
            canApprove = Permissions.has(permissions, "cashbook.approved"),
            canRemoveApproval = Permissions.has(permissions, "remove.approval"),
            scope = scope,
            repository = ServiceLocator.provideTradeLedgerRepository(app),
            context = app,
            onChanged = { changed() },
            onUnauthorized = { unauthorized() },
        )
    }
}

/** Whether the session holds any of [anyOf] (the web's hasAnyPermission). */
@Composable
fun rememberHasAnyPermission(anyOf: Collection<String>): Boolean {
    val context = LocalContext.current
    return remember(anyOf) {
        Permissions.hasAny(
            ServiceLocator.provideSessionManager(context.applicationContext).state.value.settings?.permissions,
            anyOf,
        )
    }
}

/** The two confirms. Approval locks the voucher against editing, so both ask first. */
@Composable
fun VoucherApprovalDialogs(actions: VoucherRowActions) {
    actions.pendingApprove?.let { row ->
        AppAlertDialog(
            title = "Approve voucher?",
            message = "Approve ${row.vrNo}? An approved voucher can no longer be edited.",
            confirmText = "Approve",
            onConfirm = actions::confirmApprove,
            onDismiss = actions::cancel,
        )
    }
    actions.pendingRemove?.let { row ->
        AppAlertDialog(
            title = "Remove approval?",
            message = "Withdraw the approval on ${row.vrNo}? The voucher becomes editable again.",
            confirmText = "Remove",
            onConfirm = actions::confirmRemove,
            onDismiss = actions::cancel,
            destructive = true,
        )
    }
}

/** Fits approve/approved, remove approval and edit (or the lock) side by side. */
val VOUCHER_ACTION_COLUMN_WIDTH = 112.dp

/**
 * The web VoucherActionButtons, for one row: approve (red tick; green circle
 * once approved), remove approval (amber cross), Edit (pencil) — or, on an
 * approved row the user could otherwise edit, the amber lock in place of the
 * green circle (web showApprovedLock).
 *
 * [canEditVoucher] is the screen's edit permission; [showEdit] whether this
 * row offers Edit (usually [canEditVoucher] and not approved).
 */
@Composable
fun VoucherActionIcons(
    row: VoucherActionRow,
    actions: VoucherRowActions,
    canEditVoucher: Boolean,
    showEdit: Boolean,
    onEdit: (VoucherEditRow) -> Unit,
) {
    if (row.vrNo.isBlank()) return
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (actions.busyId != null && actions.busyId == row.voucherId) {
            AppLoader(modifier = Modifier.size(18.dp))
            return@Row
        }
        val edit = row.edit
        val showApprovedLock = canEditVoucher && row.isApproved && !showEdit
        if (actions.showsApprove(row) && !showApprovedLock) {
            if (row.isApproved) {
                ActionIcon(Icons.Filled.CheckCircle, "Approved", MaterialTheme.appColors.success, null)
            } else {
                ActionIcon(Icons.Filled.Check, "Approve voucher", MaterialTheme.colorScheme.error) {
                    actions.requestApprove(row)
                }
            }
        }
        if (actions.showsRemove(row)) {
            ActionIcon(Icons.Filled.Close, "Remove approval", MaterialTheme.accents.amber) {
                actions.requestRemove(row)
            }
        }
        if (showEdit && edit != null) {
            ActionIcon(Icons.Filled.Edit, "Edit", MaterialTheme.accents.blue) { onEdit(edit) }
        }
        if (showApprovedLock) {
            ActionIcon(Icons.Filled.Lock, "Approved — locked for editing", MaterialTheme.accents.amber, null)
        }
    }
}

@Composable
private fun ActionIcon(
    icon: ImageVector,
    description: String,
    tint: Color,
    onClick: (() -> Unit)?,
) {
    Icon(
        imageVector = icon,
        contentDescription = description,
        tint = tint,
        modifier = Modifier
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(4.dp)
            .size(20.dp),
    )
}
