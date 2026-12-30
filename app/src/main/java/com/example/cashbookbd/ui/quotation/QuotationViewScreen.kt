package com.example.cashbookbd.ui.quotation

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.HorizontalDivider
import com.example.cashbookbd.ui.components.Card
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import com.example.cashbookbd.ui.components.IconBadge
import com.example.cashbookbd.ui.theme.SmallShape
import com.example.cashbookbd.ui.theme.asTint
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.example.cashbookbd.R
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jLong
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jNumOrNull
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.quotation.QuotationMenu
import com.example.cashbookbd.session.Permissions
import com.example.cashbookbd.ui.components.AppAlertDialog
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PaperDialog
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.StatusChip
import com.example.cashbookbd.ui.components.StatusTone
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.LogoutOnExpiry
import com.example.cashbookbd.ui.reports.ReportColWidth
import com.example.cashbookbd.ui.reports.ReportColumn
import com.example.cashbookbd.ui.reports.ReportError
import com.example.cashbookbd.ui.reports.ReportFooterCell
import com.example.cashbookbd.ui.reports.ReportLoading
import com.example.cashbookbd.ui.reports.ReportTable
import com.example.cashbookbd.ui.reports.SnackOnMessage
import com.example.cashbookbd.ui.reports.cellText
import com.example.cashbookbd.ui.reports.kitMoneyDash
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonObject
import kotlinx.coroutines.launch

/*
 * Quotation (web f8c08eab): the read-only view, plus the row actions the web's
 * quotationShared draws on both the list and the view. Where the web prints the
 * quotation, the app's View shows the same paper in a popup (no printing).
 */

internal fun qDmy(value: String): String = SimpleDate.fromApi(value.take(10))?.toDisplay() ?: value.ifBlank { "-" }

/** quotation_no, with " Rev n" once revised (web quotationNo). */
internal fun quotationRef(row: JsonObject): String {
    val rev = row.jInt("revision") ?: 0
    return row.jStr("quotation_no") + if (rev > 0) " Rev $rev" else ""
}

private fun toneOf(status: Int): StatusTone = when (status) {
    2 -> StatusTone.Info
    3 -> StatusTone.Success
    4 -> StatusTone.Danger
    5 -> StatusTone.Primary
    7 -> StatusTone.Warning
    else -> StatusTone.Neutral // draft, superseded
}

@Composable
internal fun QuotationStatusChip(status: Int) =
    StatusChip(QuotationMenu.statusLabel(status), tone = toneOf(status), compact = true)

@Composable
internal fun ExpiredChip() = StatusChip("Expired", tone = StatusTone.Warning, compact = true)

/** A number the web prints with Number(x): 0 → "-". */
private fun qty(v: Double): String = when {
    v == 0.0 -> "-"
    v == v.toLong().toDouble() -> v.toLong().toString()
    else -> v.toString()
}

private enum class Confirm { REVISE, REJECT, EXPIRED_INVOICE, DELETE }

private class QAction(@StringRes val label: Int, val icon: ImageVector, val tone: Color, val show: Boolean, val onClick: () -> Unit)

/** A small tinted icon tile with its name for TalkBack; [filled] draws the main action solid. */
@Composable
private fun RowIconAction(icon: ImageVector, label: String, tone: Color, enabled: Boolean, filled: Boolean = false, onClick: () -> Unit) {
    IconBadge(
        icon = icon,
        color = tone,
        size = 32.dp,
        background = if (filled) MaterialTheme.appColors.action else tone.asTint(),
        tint = if (filled) MaterialTheme.appColors.onAction else tone,
        contentDescription = label,
        modifier = Modifier
            .clip(SmallShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.5f),
    )
}

/**
 * Every action a quotation offers, decided by status and permission exactly as
 * the web's QuotationActions. [onChanged] gets the server's fresh payload after
 * a status change (null when the caller should just reload).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuotationActions(
    row: JsonObject,
    navController: NavHostController,
    onMessage: (String) -> Unit,
    onExpired: () -> Unit,
    onChanged: (JsonObject?) -> Unit,
    showView: Boolean = true,
    /** Icons only, for the list's one-line rows; the view keeps the words. */
    compact: Boolean = false,
) {
    val context = LocalContext.current
    val api = remember { ServiceLocator.provideWebApi(context) }
    val session by remember { ServiceLocator.provideSessionManager(context) }.state.collectAsStateWithLifecycle()
    val can: (String) -> Boolean = { Permissions.has(session.permissions, it) }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Confirm?>(null) }
    var paper by remember { mutableStateOf<QuotationPaper?>(null) }
    val status = row.jInt("status") ?: 1
    val id = row.jLong("id") ?: 0L

    fun post(path: String, body: JsonObject, ok: String, then: (JsonObject) -> Unit) {
        busy = true
        scope.launch {
            when (val r = api.post(path, body)) {
                is Resource.Success -> { onMessage(ok); then(r.data.jPayload()) }
                is Resource.Error -> { onMessage(r.message); if (r.isUnauthorized) onExpired() }
                Resource.Loading -> Unit
            }
            busy = false
            confirm = null
        }
    }
    val setStatus: (Int) -> Unit = { next ->
        post("quotation/status/$id", JsonObject().apply { addProperty("status", next) }, "Status updated.") { onChanged(it) }
    }
    // Revise and Copy both land on the new quotation's edit form, as on the web.
    val openNew: (JsonObject) -> Unit = { data ->
        data.jLong("id")?.let { navController.navigate(QuotationMenu.edit(it)) } ?: onChanged(null)
    }
    val toInvoice = { navController.navigate(QuotationMenu.createInvoice(id)) }

    val deletedMessage = stringResource(R.string.quotation_deleted)
    val colors = MaterialTheme.appColors
    val canEdit = can(QuotationMenu.PERM_EDIT)
    // Every action the row offers: label, icon, tone (web QuotationActions), whether shown, what it does.
    val actions = listOf(
        QAction(R.string.quotation_action_view, Icons.Filled.Visibility, colors.action, showView && can(QuotationMenu.PERM_VIEW)) { navController.navigate(QuotationMenu.view(id)) },
        QAction(R.string.quotation_action_edit, Icons.Filled.Edit, colors.warning, QuotationMenu.isEditable(status) && canEdit) { navController.navigate(QuotationMenu.edit(id)) },
        QAction(R.string.quotation_action_revise, Icons.Filled.Refresh, colors.action, status in 1..4 && canEdit) { confirm = Confirm.REVISE },
        QAction(R.string.quotation_action_copy, Icons.Filled.ContentCopy, colors.textMuted, can(QuotationMenu.PERM_CREATE)) {
            post("quotation/copy/$id", JsonObject(), "Copied as a new quotation.", openNew)
        },
        QAction(R.string.quotation_action_mark_sent, Icons.AutoMirrored.Filled.Send, colors.action, status == 1 && canEdit) { setStatus(2) },
        QAction(R.string.quotation_action_mark_accepted, Icons.Filled.Check, colors.success, status in listOf(1, 2, 4) && canEdit) { setStatus(3) },
        QAction(R.string.quotation_action_mark_rejected, Icons.Filled.Close, colors.danger, status in 1..3 && canEdit) { confirm = Confirm.REJECT },
        // Web QuotationPrintButton (quotation.view): the quotation's paper, shown in a popup.
        QAction(R.string.quotation_action_view, Icons.AutoMirrored.Filled.ReceiptLong, colors.action, can(QuotationMenu.PERM_VIEW)) {
            busy = true
            scope.launch {
                when (val r = loadQuotationPaper(api, id, sessionBranchId(context))) {
                    is Resource.Success -> paper = r.data
                    is Resource.Error -> {
                        onMessage("Could not load the quotation. Please try again.")
                        if (r.isUnauthorized) onExpired()
                    }
                    Resource.Loading -> Unit
                }
                busy = false
            }
        },
        // Only a rejected or an expired quotation may be removed for good; the server refuses an invoiced one.
        QAction(R.string.quotation_action_delete, Icons.Filled.Delete, colors.danger, (status == 4 || row.jBool("is_expired")) && (row.jLong("converted_sales_id") ?: 0L) == 0L && canEdit) { confirm = Confirm.DELETE },
    ).filter { it.show }
    val canInvoice = status in listOf(1, 2, 3, 7) && can(QuotationMenu.PERM_CONVERT)
    val invoiceClick = { if (row.jBool("is_expired")) confirm = Confirm.EXPIRED_INVOICE else toInvoice() }

    if (compact) {
        // The list: tinted icons so a row stays one line; Create Invoice stays filled so it stands out.
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            actions.forEach { a ->
                RowIconAction(a.icon, stringResource(a.label), a.tone, enabled = !busy, onClick = a.onClick)
            }
            if (canInvoice) {
                RowIconAction(
                    Icons.Filled.Description, stringResource(R.string.quotation_action_create_invoice), colors.action,
                    enabled = !busy, filled = true, onClick = invoiceClick,
                )
            }
        }
    } else {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            actions.forEach { a -> SecondaryButton(stringResource(a.label), a.onClick, enabled = !busy, compact = true) }
            if (canInvoice) {
                PrimaryButton(stringResource(R.string.quotation_action_create_invoice), invoiceClick, enabled = !busy, compact = true)
            }
        }
    }

    paper?.let { p -> PaperDialog(title = p.title, kind = p.kind, dataJson = p.dataJson, onDismiss = { paper = null }) }

    val no = quotationRef(row)
    when (confirm) {
        Confirm.REVISE -> AppAlertDialog(
            title = "Revise quotation?",
            message = "A new revision of $no will be made as a Draft, and this one will be kept as Superseded. Continue?",
            confirmText = "Revise",
            onConfirm = { post("quotation/revise/$id", JsonObject(), "New revision created. Edit it and send it again.", openNew) },
            onDismiss = { confirm = null },
            isLoading = busy,
        )
        Confirm.REJECT -> AppAlertDialog(
            title = "Mark as rejected?",
            message = "Quotation $no will be marked Rejected. It can be reopened later by marking it Accepted.",
            confirmText = "Mark Rejected",
            onConfirm = { setStatus(4) },
            onDismiss = { confirm = null },
            destructive = true,
            isLoading = busy,
        )
        Confirm.EXPIRED_INVOICE -> AppAlertDialog(
            title = "Quotation expired",
            message = "Quotation $no was valid until ${qDmy(row.jStr("valid_until"))}. Prices may have changed. Create the invoice anyway?",
            confirmText = "Create Invoice",
            onConfirm = { confirm = null; toInvoice() },
            onDismiss = { confirm = null },
        )
        Confirm.DELETE -> AppAlertDialog(
            title = "Delete quotation permanently?",
            message = "Quotation $no and its lines will be removed from the database for good. This cannot be undone.",
            confirmText = "Delete Permanently",
            onConfirm = {
                post("quotation/delete/$id", JsonObject(), deletedMessage) {
                    // The list reloads in place; the view has nothing left to show.
                    if (compact) onChanged(null) else {
                        Toast.makeText(context, com.example.cashbookbd.core.NavigationLabels.of("${deletedMessage}"), Toast.LENGTH_SHORT).show()
                        navController.popBackStack()
                        navController.navigate(QuotationMenu.ROUTE_LIST) { launchSingleTop = true }
                    }
                }
            },
            onDismiss = { confirm = null },
            destructive = true,
            isLoading = busy,
        )
        null -> Unit
    }
}

/** One quotation, read-only: items, totals, revisions and the invoices made from it (web QuotationView). */
@Composable
fun QuotationViewScreen(navController: NavHostController, onLogout: () -> Unit, quotationId: Long) {
    val context = LocalContext.current
    val api = remember { ServiceLocator.provideWebApi(context) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var q by remember { mutableStateOf<JsonObject?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var expired by remember { mutableStateOf(false) }
    LogoutOnExpiry(expired, { expired = false }, onLogout)
    SnackOnMessage(message, snackbar) { message = null }

    val load: () -> Unit = {
        scope.launch {
            error = null
            when (val r = api.get("quotation/show/$quotationId")) {
                is Resource.Success -> q = r.data.jPayload()
                is Resource.Error -> { error = r.message; expired = r.isUnauthorized }
                Resource.Loading -> Unit
            }
        }
    }
    LaunchedEffect(quotationId) { load() }

    val title = q?.let { "Quotation " + quotationRef(it) } ?: "Quotation"
    AuthenticatedShell(title = title, currentRoute = QuotationMenu.ROUTE_HOME, navController = navController, onLogout = onLogout) {
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val data = q
                when {
                    error != null && data == null -> ReportError(error!!, load)
                    data == null -> ReportLoading()
                    else -> QuotationBody(
                        q = data,
                        navController = navController,
                        onMessage = { message = it },
                        onExpired = { expired = true },
                        onChanged = { fresh -> if (fresh != null && fresh.has("id")) q = fresh else load() },
                    )
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun QuotationBody(
    q: JsonObject,
    navController: NavHostController,
    onMessage: (String) -> Unit,
    onExpired: () -> Unit,
    onChanged: (JsonObject?) -> Unit,
) {
    val muted = MaterialTheme.appColors.textOnScreenMuted
    val ink = MaterialTheme.appColors.textOnScreen

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(quotationRef(q), style = MaterialTheme.typography.titleMedium, fontWeight = AppFontWeight.SemiBold, color = ink)
        QuotationStatusChip(q.jInt("status") ?: 1)
        if (q.jBool("is_expired")) ExpiredChip()
    }
    QuotationActions(q, navController, onMessage, onExpired, onChanged, showView = false)

    // Customer, or the prospect who is not a customer yet.
    val customer = q.jObj("customer")
    val who = if (customer != null) {
        listOf(customer.jStr("name"), customer.jStr("mobile"), customer.jStr("address"))
    } else {
        listOf(q.jStr("prospect_name"), q.jStr("prospect_mobile"), q.jStr("prospect_address"))
    }.filter { it.isNotBlank() }
    // One card: who the quotation is for, then its dates side by side.
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBadge(icon = Icons.Filled.Person, color = MaterialTheme.appColors.action, size = 36.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        if (customer != null) "Customer" else "Prospect (not a customer yet)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.appColors.textMuted,
                    )
                    who.forEachIndexed { i, line ->
                        Text(
                            line,
                            style = if (i == 0) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
                            fontWeight = if (i == 0) AppFontWeight.SemiBold else null,
                            color = if (i == 0) MaterialTheme.appColors.text else MaterialTheme.appColors.textMuted,
                        )
                    }
                }
            }
            val facts = listOf(
                "Quotation Date" to qDmy(q.jStr("quotation_date")),
                "Valid Until" to qDmy(q.jStr("valid_until")),
                "Created by" to q.jStr("created_by_name"),
            ).filter { it.second.isNotBlank() }
            if (facts.isNotEmpty()) {
                HorizontalDivider()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    facts.forEach { (k, v) ->
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(k, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted)
                            Text(
                                v,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = AppFontWeight.SemiBold,
                                // A date that has run out reads as one.
                                color = if (k == "Valid Until" && q.jBool("is_expired")) MaterialTheme.appColors.dangerText else MaterialTheme.appColors.text,
                            )
                        }
                    }
                }
            }
        }
    }

    val items = q.jObjs("items")
    val end = TextAlign.End
    ReportTable(
        columns = listOf(
            ReportColumn<JsonObject>("#", ReportColWidth.Fixed(32.dp)) { _, i -> cellText((i + 1).toString()) },
            ReportColumn<JsonObject>("PRODUCT", ReportColWidth.Fixed(180.dp)) { r, _ ->
                val name = listOf(r.jStr("product_code"), r.jStr("product_name")).filter { it.isNotBlank() }.joinToString(" - ")
                val desc = r.jStr("description")
                cellText(if (desc.isBlank()) name else "$name\n$desc", maxLines = 3)
            },
            ReportColumn<JsonObject>("QTY", ReportColWidth.Fixed(80.dp), end) { r, _ ->
                cellText(listOf(qty(r.jNum("qty")), r.jStr("unit_name")).filter { it.isNotBlank() }.joinToString(" "))
            },
            ReportColumn<JsonObject>("RATE", ReportColWidth.Fixed(90.dp), end) { r, _ -> cellText(kitMoneyDash(r.jNum("rate"))) },
            ReportColumn<JsonObject>("LINE TOTAL", ReportColWidth.Fixed(100.dp), end) { r, _ ->
                cellText(kitMoneyDash(r.jNumOrNull("line_total") ?: (r.jNum("qty") * r.jNum("rate"))), bold = true)
            },
            ReportColumn<JsonObject>("INV. QTY", ReportColWidth.Fixed(90.dp), end) { r, _ -> cellText(qty(r.jNum("invoiced_qty"))) },
        ),
        data = items,
        scrollable = false,
        noDataMessage = "No items.",
        footerRows = listOf(
            "Subtotal" to q.jNum("subtotal"),
            withPercent(stringResource(R.string.quotation_vat), q.jNumOrNull("vat_percent")) to q.jNum("vat"),
            withPercent(stringResource(R.string.quotation_discount), q.jNumOrNull("discount_percent")) to q.jNum("discount"),
            "Total" to q.jNum("total"),
        ).map { (label, v) ->
            listOf(
                ReportFooterCell(cellText(label, bold = true), colSpan = 4),
                ReportFooterCell(cellText(kitMoneyDash(v), bold = true)),
                ReportFooterCell(cellText("")),
            )
        },
    )

    // The three sections under the table are cards, so their ink is the card's.
    val colors = MaterialTheme.appColors
    val body = MaterialTheme.typography.bodyMedium
    val small = MaterialTheme.typography.bodySmall

    Section("Terms & Conditions", Icons.Filled.Description, colors.action) {
        Text(q.jStr("terms").ifBlank { "-" }, style = body, color = colors.text)
    }
    if (q.jStr("notes").isNotBlank()) {
        Section("Notes", Icons.AutoMirrored.Filled.Notes, colors.warning) {
            Text(q.jStr("notes"), style = body, color = colors.text)
        }
    }

    val thisId = q.jLong("id")
    val revisions = q.jObjs("revisions")
    Section("Revisions", Icons.Filled.History, colors.info, count = revisions.size) {
        if (revisions.isEmpty()) Text("-", style = small, color = colors.textMuted)
        revisions.forEachIndexed { i, rev ->
            if (i > 0) HorizontalDivider(color = colors.divider)
            val label = "Rev ${rev.jInt("revision") ?: 0}"
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val revId = rev.jLong("id")
                    if (revId == thisId || revId == null) {
                        Text(label, style = body, fontWeight = AppFontWeight.SemiBold, color = colors.text)
                    } else {
                        LinkButton(text = label, onClick = { navController.navigate(QuotationMenu.view(revId)) })
                    }
                    Text(qDmy(rev.jStr("quotation_date")), style = small, color = colors.textMuted)
                }
                QuotationStatusChip(rev.jInt("status") ?: 1)
            }
        }
    }

    val invoices = q.jObjs("invoices")
    Section("Invoices from this quotation", Icons.Filled.Receipt, colors.success, count = invoices.size) {
        if (invoices.isEmpty()) Text("No invoice yet.", style = small, color = colors.textMuted)
        invoices.forEachIndexed { i, inv ->
            if (i > 0) HorizontalDivider(color = colors.divider)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(inv.jStr("vr_no"), style = body, fontWeight = AppFontWeight.SemiBold, color = colors.text)
                    Text(qDmy(inv.jStr("vr_date")), style = small, color = colors.textMuted)
                }
                Text(kitMoneyDash(inv.jNum("total")), style = body, fontWeight = AppFontWeight.SemiBold, color = colors.text)
            }
        }
    }
}

/**
 * One block under the items table: a card headed by a tinted icon tile and its
 * title, with [count] (revisions, invoices) as a quiet chip on the right.
 */
@Composable
private fun Section(
    title: String,
    icon: ImageVector,
    tone: Color,
    count: Int = 0,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBadge(icon = icon, color = tone, size = 28.dp)
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = AppFontWeight.SemiBold,
                    color = MaterialTheme.appColors.text,
                    modifier = Modifier.weight(1f),
                )
                if (count > 0) StatusChip(count.toString(), tone = StatusTone.Neutral, compact = true)
            }
            content()
        }
    }
}
