package com.example.cashbookbd.ui.customerportal

import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Timelapse
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import com.example.cashbookbd.data.repository.PortalPayment
import com.example.cashbookbd.ui.components.statusToneColor
import com.example.cashbookbd.ui.theme.asTint
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.R
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.DateFormat
import com.example.cashbookbd.data.repository.PortalAccount
import com.example.cashbookbd.data.repository.PortalCounts
import com.example.cashbookbd.data.repository.PortalInstallment
import com.example.cashbookbd.data.repository.PortalStatementRow
import com.example.cashbookbd.data.repository.PortalTotals
import com.example.cashbookbd.data.repository.PortalVoucher
import com.example.cashbookbd.ui.components.AppDateField
import com.example.cashbookbd.ui.components.AppDialogFrame
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.FigureCard
import com.example.cashbookbd.ui.components.FigureGrid
import com.example.cashbookbd.ui.components.FormMessage
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.StatusChip
import com.example.cashbookbd.ui.components.StatusTone
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.PillShape
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.appColors

/** A dash reads as "missing" beside a balance; nothing owed is a real 0. */
internal fun figure(value: Double): String = AmountFormat.format(value).let { if (it == "-") "0" else it }

internal fun money(value: Double) = "Tk. " + figure(value)

/* ---------- Overview: the dashboard ---------- */

@Composable
internal fun PortalOverview(
    account: PortalAccount,
    totals: PortalTotals,
    problem: String?,
    onOpen: (PortalTab) -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        BalancePanel(account, totals)
        Column(Modifier.padding(ScreenGutter), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FormMessage(problem, isError = true)
            FormMessage(account.earlyPaymentMessage, isError = false)
            // A customer who never bought on installments has no use for four zeros.
            if (account.counts.total > 0) {
                SectionTitle(stringResource(R.string.portal_installment_summary))
                InstallmentCounts(account.counts)
            }
            account.installments.firstOrNull()?.let { next ->
                SectionTitle(stringResource(R.string.portal_next_installment))
                InstallmentRow(next, amount = next.due, onClick = { onOpen(PortalTab.DUE) })
            }
            if (account.payments.isNotEmpty()) {
                SectionTitle(stringResource(R.string.portal_recent_payments))
                account.payments.take(3).forEach { PaymentRow(it) }
                LinkButton(stringResource(R.string.portal_all_payments), onClick = { onOpen(PortalTab.PAYMENTS) })
            }
        }
    }
}

/** What is owed, and how much of what was taken has been paid. */
@Composable
private fun BalancePanel(account: PortalAccount, totals: PortalTotals) {
    val colors = MaterialTheme.appColors
    Column(
        Modifier.fillMaxWidth().background(colors.heroZone).padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ContactLine(Icons.Filled.Phone, account.profile.phone)
        ContactLine(Icons.Filled.Place, account.profile.address)
        Text(
            stringResource(if (totals.balance > 0) R.string.portal_balance_due else R.string.portal_balance),
            color = colors.onHeroZoneMuted,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 10.dp),
        )
        Text(
            money(totals.balance),
            color = colors.onHeroZone,
            style = MaterialTheme.typography.displaySmall,
            fontWeight = AppFontWeight.Bold,
        )
        // The whole bar is what was received; the filled part is what has been paid.
        Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(10.dp).clip(PillShape).background(colors.onHeroZone.copy(alpha = 0.25f))) {
            Box(Modifier.fillMaxWidth(totals.paidPercent / 100f).fillMaxHeight().background(PAID_ON_BLUE))
        }
        Text(
            stringResource(R.string.portal_paid_share, totals.paidPercent),
            color = PAID_ON_BLUE,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = AppFontWeight.Bold,
        )
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            HeroFigure(stringResource(R.string.portal_total_payment), totals.paid)
            HeroFigure(stringResource(R.string.portal_total_received), totals.received, Alignment.End)
        }
    }
}

/** A light green that reads on the blue zone, which is dark in every theme. */
private val PAID_ON_BLUE = Color(0xFF6EE7B7)

@Composable
private fun ContactLine(icon: ImageVector, text: String) {
    if (text.isBlank()) return
    val ink = MaterialTheme.appColors.onHeroZoneMuted
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.padding(top = 2.dp).size(15.dp))
        Text(text, color = ink, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun HeroFigure(label: String, value: Double, align: Alignment.Horizontal = Alignment.Start) {
    val colors = MaterialTheme.appColors
    Column(horizontalAlignment = align) {
        Text(label, color = colors.onHeroZoneMuted, style = MaterialTheme.typography.bodySmall)
        Text(figure(value), color = colors.onHeroZone, style = MaterialTheme.typography.titleMedium, fontWeight = AppFontWeight.Bold)
    }
}

@Composable
private fun InstallmentCounts(counts: PortalCounts) {
    val colors = MaterialTheme.appColors
    val tiles = listOf(
        Triple(R.string.portal_count_total, counts.total, colors.info),
        Triple(R.string.portal_count_paid, counts.paid, colors.success),
        Triple(R.string.portal_count_due, counts.due, colors.warning),
        Triple(R.string.portal_count_overdue, counts.overdue, colors.danger),
    )
    FigureGrid(tiles, columns = 2) { (label, count, tone) ->
        FigureCard(stringResource(label), count.toString(), Modifier.weight(1f), tone = tone)
    }
}

/* ---------- Statement ---------- */

@Composable
internal fun PortalStatementTab(state: CustomerPortalUiState, viewModel: CustomerPortalViewModel) {
    val colors = MaterialTheme.appColors
    val statement = state.statement
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(ScreenGutter),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppDateField(
                        stringResource(R.string.portal_from), state.from,
                        onPicked = { viewModel.onRange(it, state.to) },
                        modifier = Modifier.weight(1f),
                        onRangePicked = viewModel::onRange,
                    )
                    AppDateField(
                        stringResource(R.string.portal_to), state.to,
                        onPicked = { viewModel.onRange(state.from, it) },
                        modifier = Modifier.weight(1f),
                        onRangePicked = viewModel::onRange,
                    )
                }
                // Only a customer who has dealt with more than one branch has a choice to make.
                if (statement != null && statement.branches.size > 1) {
                    val options = listOf(SelectorOption("", stringResource(R.string.portal_all_branches))) +
                        statement.branches.map { SelectorOption(it.id.toString(), it.name) }
                    AppSelectDropdown(
                        label = stringResource(R.string.portal_branch),
                        options = options,
                        selected = options.find { it.id == state.branchId?.toString().orEmpty() },
                        onSelected = { viewModel.onBranch(it.id.toLongOrNull()) },
                    )
                }
                PrimaryButton(
                    stringResource(R.string.portal_show),
                    onClick = viewModel::loadStatement,
                    icon = Icons.Filled.Search,
                    isLoading = state.isStatementLoading,
                    modifier = Modifier.fillMaxWidth(),
                )
                FormMessage(state.statementProblem?.asText(), isError = true)
                if (statement != null) {
                    // Opening + debit - credit = closing, laid out as the sum it is.
                    val sum = listOf(
                        Triple(R.string.portal_opening, statement.opening, colors.info),
                        Triple(R.string.portal_debit, statement.debit, colors.warning),
                        Triple(R.string.portal_credit, statement.credit, colors.success),
                        Triple(R.string.portal_closing, statement.closing, colors.action),
                    )
                    FigureGrid(sum, columns = 2) { (label, value, tone) ->
                        FigureCard(
                            stringResource(label), money(value), Modifier.weight(1f),
                            tone = tone, lead = label == R.string.portal_closing,
                        )
                    }
                }
            }
        }
        if (statement == null) {
            if (state.isStatementLoading) item { LoadingState() }
        } else if (statement.rows.isEmpty()) {
            item { NothingHere(stringResource(R.string.portal_no_transactions), stringResource(R.string.portal_no_transactions_hint)) }
        } else {
            item { SectionTitle(stringResource(R.string.portal_transactions)) }
            items(statement.rows) { row -> StatementRow(row) { viewModel.openVoucher(row.id) } }
        }
    }
}

@Composable
private fun StatementRow(row: PortalStatementRow, onClick: () -> Unit) {
    val colors = MaterialTheme.appColors
    // Debit is what was taken and adds to the debt; credit is what was paid.
    val taken = row.debit > 0
    EntryCard(
        icon = if (taken) Icons.Filled.ShoppingBag else Icons.Filled.Payments,
        tone = if (taken) colors.warning else colors.success,
        title = row.title,
        subtitle = DateFormat.branch(row.date),
        subtitleIcon = Icons.Filled.Event,
        amount = if (taken) "+ " + figure(row.debit) else "− " + figure(row.credit),
        extra = row.remarks.takeIf { it.isNotBlank() && it != row.title },
        detail = row.voucherNo,
        detailIcon = Icons.AutoMirrored.Filled.ReceiptLong,
        onClick = onClick,
        onClickLabel = stringResource(R.string.portal_open_voucher),
    ) {
        Text(
            stringResource(R.string.portal_balance) + "  " + figure(row.balance),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = AppFontWeight.SemiBold,
        )
    }
}

/* ---------- Due, Installments, Payments ---------- */

@Composable
internal fun PortalDueTab(account: PortalAccount) = ListTab(account.installments, R.string.portal_no_dues, header = {
    if (account.installments.isNotEmpty()) {
        FigureCard(
            stringResource(R.string.portal_total_due),
            money(account.installments.sumOf { it.due }),
            Modifier.fillMaxWidth(),
            tone = MaterialTheme.appColors.danger,
            lead = true,
        )
    }
    if (account.counts.total > 0) InstallmentCounts(account.counts)
}) { InstallmentRow(it, amount = it.due) }

@Composable
internal fun PortalInstallmentsTab(account: PortalAccount) = ListTab(account.installments, R.string.portal_no_dues, header = {
    if (account.counts.total > 0) InstallmentCounts(account.counts)
}) { InstallmentRow(it, amount = it.amount) }

@Composable
internal fun PortalPaymentsTab(account: PortalAccount) = ListTab(account.payments, R.string.portal_no_payments, header = {
    if (account.payments.isNotEmpty()) {
        FigureCard(
            stringResource(R.string.portal_installments_paid),
            money(account.payments.sumOf { it.amount }),
            Modifier.fillMaxWidth(),
            tone = MaterialTheme.appColors.success,
            lead = true,
        )
    }
}) { PaymentRow(it) }

@Composable
private fun <T> ListTab(
    items: List<T>,
    emptyText: Int,
    header: (@Composable ColumnScope.() -> Unit)? = null,
    row: @Composable (T) -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(ScreenGutter),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (header != null) item { Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = header) }
        if (items.isEmpty()) item { NothingHere(stringResource(emptyText)) }
        items(items) { row(it) }
    }
}

@Composable
private fun InstallmentRow(item: PortalInstallment, amount: Double, onClick: (() -> Unit)? = null) {
    val status = statusOf(item.status)
    EntryCard(
        icon = status.icon,
        tone = statusToneColor(status.tone),
        title = stringResource(R.string.portal_installment_no, item.number),
        subtitle = item.invoiceNo.ifBlank { null },
        subtitleIcon = Icons.AutoMirrored.Filled.ReceiptLong,
        amount = figure(amount),
        amountColor = MaterialTheme.appColors.text,
        detail = stringResource(R.string.portal_due_on, DateFormat.branch(item.dueDate)),
        detailIcon = Icons.Filled.Event,
        onClick = onClick,
        middle = if (item.paid > 0) ({ PartPaid(item) }) else null,
    ) {
        StatusChip(status.label?.let { stringResource(it) } ?: item.status, tone = status.tone, compact = true)
    }
}

/** How much of a part-paid installment is in, as a bar with its two figures. */
@Composable
private fun PartPaid(item: PortalInstallment) {
    val colors = MaterialTheme.appColors
    val share = if (item.amount > 0) (item.paid / item.amount).toFloat().coerceIn(0f, 1f) else 0f
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.fillMaxWidth().height(8.dp).clip(PillShape).background(colors.warning.asTint())) {
            Box(Modifier.fillMaxWidth(share).fillMaxHeight().background(colors.success))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.portal_paid_part, figure(item.paid)), style = MaterialTheme.typography.bodySmall, color = colors.success, fontWeight = AppFontWeight.SemiBold)
            Text(stringResource(R.string.portal_left_part, figure(item.due)), style = MaterialTheme.typography.bodySmall, color = colors.dangerText, fontWeight = AppFontWeight.SemiBold)
        }
    }
}

/** One of the server's status words (InstallmentDetailsService), as this app shows it. */
private class InstallmentStatus(val label: Int?, val tone: StatusTone, val icon: ImageVector)

private fun statusOf(status: String): InstallmentStatus = when (status.lowercase()) {
    "overdue" -> InstallmentStatus(R.string.portal_status_overdue, StatusTone.Danger, Icons.Filled.Warning)
    "due today" -> InstallmentStatus(R.string.portal_status_today, StatusTone.Warning, Icons.Filled.NotificationsActive)
    "upcoming" -> InstallmentStatus(R.string.portal_status_upcoming, StatusTone.Warning, Icons.Filled.Schedule)
    "partial" -> InstallmentStatus(R.string.portal_status_partial, StatusTone.Warning, Icons.Filled.Timelapse)
    "paid" -> InstallmentStatus(R.string.portal_count_paid, StatusTone.Success, Icons.Filled.CheckCircle)
    "pending" -> InstallmentStatus(R.string.portal_status_pending, StatusTone.Info, Icons.Filled.CalendarMonth)
    else -> InstallmentStatus(null, StatusTone.Info, Icons.Filled.CalendarMonth)
}

@Composable
private fun PaymentRow(payment: PortalPayment) = EntryCard(
    icon = Icons.Filled.CheckCircle,
    tone = MaterialTheme.appColors.success,
    title = DateFormat.branch(payment.date),
    amount = figure(payment.amount),
    detail = payment.voucherNo,
    detailIcon = Icons.AutoMirrored.Filled.ReceiptLong,
) {
    if (payment.installmentNo.isNotBlank()) {
        Text(
            stringResource(R.string.portal_installment_no, payment.installmentNo),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = AppFontWeight.SemiBold,
        )
    }
}

/* ---------- Voucher ---------- */

@Composable
internal fun PortalVoucherDialog(voucher: PortalVoucher?, problem: String?, onClose: () -> Unit) {
    AppDialogFrame(
        title = voucher?.number ?: stringResource(R.string.portal_voucher),
        onDismiss = onClose,
        confirmButton = { PrimaryButton(stringResource(R.string.portal_close), onClick = onClose) },
    ) {
        when {
            problem != null -> FormMessage(problem, isError = true)
            voucher == null -> LoadingState(Modifier.height(160.dp))
            else -> Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(voucher.company, style = MaterialTheme.typography.titleMedium, fontWeight = AppFontWeight.Bold)
                SumLine(stringResource(R.string.portal_date), DateFormat.branch(voucher.date))
                RowDivider()
                voucher.items.forEach { item ->
                    SumLine(item.name, figure(item.total), strong = true)
                    Text(
                        listOf(figure(item.quantity) + " " + item.unit + " × " + figure(item.price), item.serial)
                            .filter { it.isNotBlank() }.joinToString("\n"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.appColors.textMuted,
                    )
                    RowDivider()
                }
                if (voucher.discount > 0) SumLine(stringResource(R.string.portal_discount), "− " + figure(voucher.discount))
                if (voucher.otherCharges > 0) SumLine(stringResource(R.string.portal_other_charges), "+ " + figure(voucher.otherCharges))
                SumLine(stringResource(R.string.portal_total), money(voucher.amount), strong = true)
                if (voucher.paidNow > 0) SumLine(stringResource(R.string.portal_paid_now), money(voucher.paidNow))
                if (voucher.remarks.isNotBlank()) {
                    Text(voucher.remarks, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textMuted)
                }
            }
        }
    }
}

@Composable
private fun SumLine(label: String, value: String, strong: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, modifier = Modifier.weight(1f), color = if (strong) MaterialTheme.appColors.text else MaterialTheme.appColors.textMuted, fontWeight = if (strong) AppFontWeight.Bold else null)
        Text(value, fontWeight = if (strong) AppFontWeight.Bold else null)
    }
}

/* ---------- Shared pieces ---------- */

/**
 * One entry of any list here, as a card: a coloured mark for what kind it is,
 * what it is, and the money. [detail] and [note] share the line under a rule;
 * [extra] is the free text, which may run long.
 */
@Composable
internal fun EntryCard(
    icon: ImageVector,
    tone: Color,
    title: String,
    amount: String,
    detail: String,
    detailIcon: ImageVector,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleIcon: ImageVector? = null,
    extra: String? = null,
    middle: (@Composable () -> Unit)? = null,
    amountColor: Color = tone,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    note: @Composable () -> Unit = {},
) {
    val colors = MaterialTheme.appColors
    Card(
        modifier.fillMaxWidth().then(
            if (onClick != null) Modifier.clickable(onClickLabel = onClickLabel, onClick = onClick) else Modifier,
        ),
    ) {
        Column(
            Modifier
                .drawBehind { drawRect(tone, size = Size(4.dp.toPx(), size.height)) }
                .padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(tone.asTint()), contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = tone, modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = AppFontWeight.Bold)
                    if (subtitle != null) SmallLine(subtitle, subtitleIcon)
                }
                Text(amount, style = MaterialTheme.typography.titleLarge, fontWeight = AppFontWeight.Bold, color = amountColor)
            }
            if (extra != null) Text(extra, style = MaterialTheme.typography.bodyMedium, color = colors.text)
            middle?.invoke()
            RowDivider()
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SmallLine(detail, detailIcon, Modifier.weight(1f))
                note()
            }
        }
    }
}

@Composable
private fun SmallLine(text: String, icon: ImageVector?, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.appColors.textMuted
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        if (icon != null) Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(14.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = ink)
    }
}

@Composable
private fun RowDivider() = HorizontalDivider(color = MaterialTheme.appColors.divider)

@Composable
private fun SectionTitle(text: String) =
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = AppFontWeight.Bold)

@Composable
internal fun NothingHere(text: String, hint: String? = null) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Filled.Inbox, contentDescription = null, tint = MaterialTheme.appColors.actionInk, modifier = Modifier.size(36.dp))
        Text(text, fontWeight = AppFontWeight.SemiBold, textAlign = TextAlign.Center)
        if (hint != null) {
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textMuted, textAlign = TextAlign.Center)
        }
    }
}
