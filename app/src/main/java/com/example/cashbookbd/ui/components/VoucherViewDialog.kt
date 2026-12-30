package com.example.cashbookbd.ui.components

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.R
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.DateFormat
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.TakaInWords
import com.example.cashbookbd.data.repository.InvoiceSummary
import com.example.cashbookbd.data.repository.VoucherView
import com.example.cashbookbd.data.repository.VoucherViewRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors
import kotlinx.coroutines.launch

/**
 * The voucher behind a VR NO, in a popup -- what the web's VR NO click opens
 * (VoucherPrintRegistry). The web hands it to the print preview; here it is
 * read on screen and closed.
 *
 * A plain popup as tall as its content, carrying what the web's paper says
 * (owner, 2026-12-26: not the A4 paper shrunk to the phone). Only a delivery
 * challan and a credit note, whose lines this payload lacks, still draw the
 * paper (VoucherPaperView).
 *
 * A material issue (MI- or 7-) has no voucher paper on the web either: its
 * challan lives on the Material Issue screen, and the popup says so instead of
 * fetching a purchase that shares the number's prefix.
 */
@Composable
fun VoucherViewDialog(voucher: VoucherRef, onDismiss: () -> Unit) =
    VoucherViewDialog(voucherNo = voucher.no, onDismiss = onDismiss, voucherId = voucher.id)

/**
 * A tapped voucher. ⚠️ Branches number their vouchers alike, so the number alone
 * can open another branch's voucher: give [id] (main_trx_master.id) whenever
 * the row carries it. 0 = unknown.
 */
data class VoucherRef(val no: String, val id: Long = 0L)

@Composable
fun VoucherViewDialog(voucherNo: String, onDismiss: () -> Unit, voucherId: Long = 0L) {
    val context = LocalContext.current
    val repository = remember { VoucherViewRepository(ServiceLocator.provideWebApi(context)) }
    val materialIssue = isMaterialIssue(voucherNo)
    var voucher by remember(voucherNo, voucherId) { mutableStateOf<VoucherView?>(null) }
    var problem by remember(voucherNo, voucherId) { mutableStateOf<String?>(null) }
    var paperSettings by remember(voucherNo, voucherId) { mutableStateOf<String?>(null) }
    var paperDrawn by remember(voucherNo, voucherId) { mutableStateOf(false) }
    var paperFailed by remember(voucherNo, voucherId) { mutableStateOf(false) }
    val language = remember {
        com.example.cashbookbd.core.LanguagePreference.get(context).tag
            .ifBlank { java.util.Locale.getDefault().language }
    }
    val picture = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    var sharing by remember { mutableStateOf(false) }
    val surface = MaterialTheme.colorScheme.surface
    val colors = MaterialTheme.appColors
    val paperHeight = (LocalConfiguration.current.screenHeightDp * 0.68f).dp

    LaunchedEffect(voucherNo, voucherId) {
        if (materialIssue) return@LaunchedEffect
        // An LPG voucher on an LPG branch opens on its LPG view, as on the web.
        val settings = ServiceLocator.provideSessionManager(context).state.value.settings
        if (settings != null && com.example.cashbookbd.session.MenuPermissions.isModuleOn(settings, "lpg")) {
            repository.lpgVoucherId(voucherNo, voucherId)?.let { id ->
                onDismiss()
                com.example.cashbookbd.core.AppNavigator.open(com.example.cashbookbd.lpg.LpgMenu.view(id))
                return@LaunchedEffect
            }
        }
        when (val result = repository.load(voucherNo, voucherId)) {
            is Resource.Success -> {
                if (result.data.needsPaper) paperSettings = repository.paperSettings()
                voucher = result.data
                // Whose voucher it is: a shared one goes to a customer, who knows the shop, not the number.
                if (result.data.branch.isBlank() && result.data.branchId != null) {
                    val branches = (ServiceLocator.provideReportRepository(context).getBranches() as? Resource.Success)?.data?.branches
                    branches?.firstOrNull { it.id == result.data.branchId }?.let { voucher = result.data.copy(branch = it.name) }
                }
            }
            is Resource.Error -> problem = result.message
            Resource.Loading -> Unit
        }
    }

    // A paper that never reports back (a script error before it draws)
    // falls back to the app's own view rather than a blank page.
    LaunchedEffect(voucher, paperSettings) {
        if (voucher?.needsPaper != true || paperSettings == null) return@LaunchedEffect
        kotlinx.coroutines.delay(10_000)
        if (!paperDrawn) paperFailed = true
    }

    AppDialogFrame(
        title = voucher?.number?.ifBlank { null } ?: voucherNo,
        onDismiss = onDismiss,
        fullWidth = true,
        confirmButton = { PrimaryButton(stringResource(R.string.common_close), onClick = onDismiss) },
        // The challan and credit note papers are web pages, not drawn here: nothing to send yet.
        dismissButton = voucher?.takeIf { !it.needsPaper || paperFailed || paperSettings == null }?.let { v ->
            {
                LinkButton(
                    stringResource(R.string.voucher_view_share),
                    onClick = {
                        scope.launch {
                            sharing = true
                            runCatching {
                                shareImage(
                                    context, v.number.ifBlank { voucherNo }, picture.toImageBitmap(),
                                    background = surface, zone = colors.heroZone, onZone = colors.onHeroZone,
                                )
                            }.onFailure {
                                if (it is kotlinx.coroutines.CancellationException) throw it
                                android.widget.Toast.makeText(context, R.string.voucher_view_share_failed, android.widget.Toast.LENGTH_LONG).show()
                            }
                            sharing = false
                        }
                    },
                    enabled = !sharing,
                    icon = Icons.Rounded.Share,
                )
            }
        },
    ) {
        when {
            materialIssue -> FormMessage(stringResource(R.string.voucher_view_material_issue, voucherNo), isError = false)
            problem != null -> FormMessage(problem, isError = true)
            voucher == null -> LoadingState(Modifier.height(160.dp))
            voucher!!.needsPaper && !paperFailed && paperSettings != null -> Box(
                Modifier.fillMaxWidth().height(paperHeight),
            ) {
                VoucherPaperView(
                    kind = voucher!!.paperKind!!,
                    dataJson = voucher!!.paperJson,
                    settingsJson = paperSettings!!,
                    language = language,
                    modifier = Modifier.fillMaxWidth().height(paperHeight),
                    onRendered = { paperDrawn = true },
                    onFailed = { paperFailed = true },
                )
                if (!paperDrawn) LoadingState(Modifier.fillMaxWidth().height(160.dp))
            }
            else -> VoucherBody(voucher!!, picture)
        }
    }
}

private val VoucherView.needsPaper get() = paperKind == "delivery" || paperKind == "credit_note"

private fun isMaterialIssue(voucherNo: String): Boolean {
    val no = voucherNo.trim()
    return no.startsWith("MI-", ignoreCase = true) || no.substringBefore('-').trim().toIntOrNull() == 7
}

@Composable
private fun VoucherBody(v: VoucherView, picture: GraphicsLayer) {
    Column(
        // Recorded inside the scroll, so [picture] holds the whole voucher, not the visible part.
        Modifier.verticalScroll(rememberScrollState()).drawWithContent {
            picture.record { this@drawWithContent.drawContent() }
            drawLayer(picture)
        },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        TextLine(stringResource(R.string.voucher_view_date), DateFormat.branch(v.date))
        if (v.branch.isNotBlank()) TextLine(stringResource(R.string.voucher_view_branch), v.branch)
        if (v.manualNo.isNotBlank()) TextLine(stringResource(R.string.voucher_view_manual_no), v.manualNo)

        v.party?.let { p ->
            TextLine(stringResource(R.string.voucher_view_name), p.name)
            if (p.mobile.isNotBlank()) TextLine(stringResource(R.string.voucher_view_mobile), p.mobile)
            if (p.address.isNotBlank()) TextLine(stringResource(R.string.voucher_view_address), p.address)
        }

        if (v.lines.isNotEmpty()) {
            SectionTitle(stringResource(R.string.voucher_view_items))
            // A faint rule under the heading, so the first item does not run
            // straight into it (owner, 30 Dec 2026).
            Divider()
            v.lines.forEach { line ->
                InfoLine(line.name, figure(line.amount), strong = true)
                val detail = listOf(
                    figure(line.quantity) + (if (line.unit.isNotBlank()) " " + line.unit else "") + " × " + unitPrice(line.price),
                    line.serial,
                    if (line.free) stringResource(R.string.voucher_view_free) else "",
                ).filter { it.isNotBlank() }.joinToString("\n")
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textMuted)
                Divider()
            }
            if (v.summary == null) {
                v.total?.let { InfoLine(stringResource(R.string.voucher_view_total), figure(it), strong = true) }
                if (v.discount > 0) InfoLine(stringResource(R.string.voucher_view_discount), "− " + figure(v.discount))
            }
        }
        v.summary?.let { SummaryBlock(it) }
        if (v.accountLines.isNotEmpty()) AccountLines(v)
        if (v.installments.isNotEmpty()) {
            SectionTitle(stringResource(R.string.voucher_view_installments))
            v.installments.forEachIndexed { i, (due, amount) -> InfoLine("${i + 1}.  ${DateFormat.branch(due)}", figure(amount)) }
        }
        (v.summary?.net ?: v.accountLines.sumOf { it.amount }).takeIf { it > 0 }?.let {
            Text(stringResource(R.string.voucher_view_in_word, TakaInWords.of(it)), style = MaterialTheme.typography.bodySmall)
        }

        // An invoice closes on its summary, as the web's paper does; the
        // accounting legs are for vouchers that have nothing else to show.
        if (v.summary == null && v.accountLines.isEmpty() && v.entries.isNotEmpty()) {
            SectionTitle(stringResource(R.string.voucher_view_entries))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeaderText(stringResource(R.string.voucher_view_account), Modifier.weight(1f), TextAlign.Start)
                HeaderText(stringResource(R.string.voucher_view_debit), Modifier.weight(0.55f), TextAlign.End)
                HeaderText(stringResource(R.string.voucher_view_credit), Modifier.weight(0.55f), TextAlign.End)
            }
            Divider()
            v.entries.forEach { e ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(e.account, style = MaterialTheme.typography.bodyMedium)
                        if (e.remarks.isNotBlank()) {
                            Text(e.remarks, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textMuted)
                        }
                    }
                    Text(dash(e.debit), Modifier.weight(0.55f), textAlign = TextAlign.End, style = MaterialTheme.typography.bodyMedium)
                    Text(dash(e.credit), Modifier.weight(0.55f), textAlign = TextAlign.End, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Divider()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.voucher_view_total), Modifier.weight(1f), fontWeight = AppFontWeight.Bold)
                Text(dash(v.entries.sumOf { it.debit }), Modifier.weight(0.55f), textAlign = TextAlign.End, fontWeight = AppFontWeight.Bold)
                Text(dash(v.entries.sumOf { it.credit }), Modifier.weight(0.55f), textAlign = TextAlign.End, fontWeight = AppFontWeight.Bold)
            }
        }

        // A cash voucher's note repeats its line's remarks.
        if (v.notes.isNotBlank() && v.accountLines.none { v.notes in it.details }) {
            Text(v.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textMuted)
        }
        if (v.preparedBy.isNotBlank()) TextLine(stringResource(R.string.voucher_view_prepared_by), v.preparedBy)
        if (v.approvedBy.isNotBlank()) TextLine(stringResource(R.string.voucher_view_approved_by), v.approvedBy)
    }
}

/** A cash or bank voucher: each head with its party and remarks, then the total. */
@Composable
private fun AccountLines(v: VoucherView) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        HeaderText(stringResource(R.string.voucher_view_head), Modifier.weight(1f), TextAlign.Start)
        HeaderText(stringResource(R.string.voucher_view_amount), Modifier, TextAlign.End)
    }
    Divider()
    v.accountLines.forEach { line ->
        InfoLine(line.head, figure(line.amount), strong = true)
        line.details.forEach {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textMuted)
        }
        Divider()
    }
    val paid = v.accountLines.sumOf { it.amount }
    // The lines are the money that moved; a discount written off with it is on top.
    InfoLine(stringResource(R.string.voucher_view_total_amount), figure(paid + v.receiptDiscount), strong = true)
    if (v.receiptDiscount > 0) {
        InfoLine(stringResource(R.string.voucher_view_discount), figure(v.receiptDiscount))
        InfoLine(stringResource(R.string.voucher_view_net_taka), figure(paid), strong = true)
    }
}

/** The foot of the web's invoice: label, colon, figure, with a rule over Net and Due. */
@Composable
private fun SummaryBlock(s: InvoiceSummary) {
    SummaryLine(stringResource(R.string.voucher_view_total_taka), s.total)
    s.charges.forEach { (name, amount) -> SummaryLine(stringResource(R.string.voucher_view_charge_tk, name), amount) }
    if (s.discount != 0.0) SummaryLine(stringResource(R.string.voucher_view_discount_taka), s.discount)
    HorizontalDivider(color = MaterialTheme.appColors.text)
    SummaryLine(stringResource(R.string.voucher_view_net_taka), s.net)
    SummaryLine(stringResource(if (s.isSale) R.string.voucher_view_received_taka else R.string.voucher_view_paid_taka), s.paid)
    HorizontalDivider(color = MaterialTheme.appColors.text)
    SummaryLine(stringResource(R.string.voucher_view_due_taka), s.due)
}

@Composable
private fun SummaryLine(label: String, value: Double) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), textAlign = TextAlign.End, fontWeight = AppFontWeight.Bold)
        Text(":", fontWeight = AppFontWeight.Bold)
        Text(dash(value), Modifier.weight(0.5f), textAlign = TextAlign.End, fontWeight = AppFontWeight.Bold)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        modifier = Modifier.padding(top = 8.dp),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = AppFontWeight.Bold,
    )
}

@Composable
private fun HeaderText(text: String, modifier: Modifier, align: TextAlign) {
    Text(
        text,
        modifier = modifier,
        textAlign = align,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.appColors.textMuted,
    )
}

/**
 * A label and its words, both from the left; figures go in [InfoLine]. The
 * label keeps a fixed narrow column so the words start near it rather than a
 * third of the way across (owner, 29 Dec 2026).
 */
@Composable
private fun TextLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, modifier = Modifier.width(88.dp), color = MaterialTheme.appColors.textMuted)
        Text(value, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun InfoLine(label: String, value: String, strong: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            color = if (strong) MaterialTheme.appColors.text else MaterialTheme.appColors.textMuted,
            fontWeight = if (strong) AppFontWeight.Bold else null,
        )
        Text(
            value,
            modifier = if (strong) Modifier else Modifier.weight(1.6f),
            textAlign = TextAlign.End,
            fontWeight = if (strong) AppFontWeight.Bold else null,
        )
    }
}

@Composable
private fun Divider() = HorizontalDivider(color = MaterialTheme.appColors.divider)

private fun figure(value: Double): String = AmountFormat.format(value).let { if (it == "-") "0" else it }

/** A price keeps its paisa whatever the branch rounds amounts to: 1,000 × 0.75, not × 0. */
private fun unitPrice(value: Double): String =
    if (value % 1.0 == 0.0) figure(value) else AmountFormat.format(value, maxOf(AmountFormat.current, 2))

private fun dash(value: Double): String = AmountFormat.formatOrDash(value)
