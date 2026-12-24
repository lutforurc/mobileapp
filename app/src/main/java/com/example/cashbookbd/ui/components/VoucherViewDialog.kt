package com.example.cashbookbd.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.R
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.DateFormat
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.VoucherView
import com.example.cashbookbd.data.repository.VoucherViewRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors

/**
 * The voucher behind a VR NO, in a popup -- what the web's VR NO click opens
 * (VoucherPrintRegistry). The web hands it to the print preview; here it is
 * read on screen and closed.
 *
 * The voucher is drawn as the web's paper (VoucherPaperView) -- the branch's
 * saved Paper Layout, or the default -- whenever the web has one for its type
 * (owner, 2026-12-24: the popup matches the Paper Layout module). Anything the
 * paper cannot draw, or a paper that fails, keeps the app's own list view.
 *
 * A material issue (MI- or 7-) has no voucher paper on the web either: its
 * challan lives on the Material Issue screen, and the popup says so instead of
 * fetching a purchase that shares the number's prefix.
 */
@Composable
fun VoucherViewDialog(voucherNo: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val repository = remember { VoucherViewRepository(ServiceLocator.provideWebApi(context)) }
    val materialIssue = isMaterialIssue(voucherNo)
    var voucher by remember(voucherNo) { mutableStateOf<VoucherView?>(null) }
    var problem by remember(voucherNo) { mutableStateOf<String?>(null) }
    var paperSettings by remember(voucherNo) { mutableStateOf<String?>(null) }
    var paperDrawn by remember(voucherNo) { mutableStateOf(false) }
    var paperFailed by remember(voucherNo) { mutableStateOf(false) }
    val language = remember {
        com.example.cashbookbd.core.LanguagePreference.get(context).tag
            .ifBlank { java.util.Locale.getDefault().language }
    }
    val paperHeight = (LocalConfiguration.current.screenHeightDp * 0.68f).dp

    LaunchedEffect(voucherNo) {
        if (materialIssue) return@LaunchedEffect
        // An LPG voucher on an LPG branch opens on its LPG view, as on the web.
        val settings = ServiceLocator.provideSessionManager(context).state.value.settings
        if (settings != null && com.example.cashbookbd.session.MenuPermissions.isModuleOn(settings, "lpg")) {
            repository.lpgVoucherId(voucherNo)?.let { id ->
                onDismiss()
                com.example.cashbookbd.core.AppNavigator.open(com.example.cashbookbd.lpg.LpgMenu.view(id))
                return@LaunchedEffect
            }
        }
        when (val result = repository.load(voucherNo)) {
            is Resource.Success -> {
                if (result.data.paperKind != null) paperSettings = repository.paperSettings()
                voucher = result.data
            }
            is Resource.Error -> problem = result.message
            Resource.Loading -> Unit
        }
    }

    // A paper that never reports back (a script error before it draws)
    // falls back to the app's own view rather than a blank page.
    LaunchedEffect(voucher, paperSettings) {
        if (voucher?.paperKind == null || paperSettings == null) return@LaunchedEffect
        kotlinx.coroutines.delay(10_000)
        if (!paperDrawn) paperFailed = true
    }

    AppDialogFrame(
        title = voucher?.number?.ifBlank { null } ?: voucherNo,
        onDismiss = onDismiss,
        confirmButton = { PrimaryButton(stringResource(R.string.common_close), onClick = onDismiss) },
    ) {
        when {
            materialIssue -> FormMessage(stringResource(R.string.voucher_view_material_issue, voucherNo), isError = false)
            problem != null -> FormMessage(problem, isError = true)
            voucher == null -> LoadingState(Modifier.height(160.dp))
            voucher!!.paperKind != null && !paperFailed && paperSettings != null -> Box(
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
            else -> VoucherBody(voucher!!)
        }
    }
}

private fun isMaterialIssue(voucherNo: String): Boolean {
    val no = voucherNo.trim()
    return no.startsWith("MI-", ignoreCase = true) || no.substringBefore('-').trim().toIntOrNull() == 7
}

@Composable
private fun VoucherBody(v: VoucherView) {
    Column(
        Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        InfoLine(stringResource(R.string.voucher_view_date), DateFormat.branch(v.date))
        if (v.branch.isNotBlank()) InfoLine(stringResource(R.string.voucher_view_branch), v.branch)
        if (v.manualNo.isNotBlank()) InfoLine(stringResource(R.string.voucher_view_manual_no), v.manualNo)

        if (v.lines.isNotEmpty()) {
            SectionTitle(stringResource(R.string.voucher_view_items))
            v.lines.forEach { line ->
                InfoLine(line.name, figure(line.amount), strong = true)
                val detail = listOf(
                    figure(line.quantity) + (if (line.unit.isNotBlank()) " " + line.unit else "") + " × " + figure(line.price),
                    line.serial,
                    if (line.free) stringResource(R.string.voucher_view_free) else "",
                ).filter { it.isNotBlank() }.joinToString("\n")
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textMuted)
                Divider()
            }
            v.total?.let { InfoLine(stringResource(R.string.voucher_view_total), figure(it), strong = true) }
            if (v.discount > 0) InfoLine(stringResource(R.string.voucher_view_discount), "− " + figure(v.discount))
        }

        if (v.entries.isNotEmpty()) {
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

        if (v.notes.isNotBlank()) {
            Text(v.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textMuted)
        }
        if (v.preparedBy.isNotBlank()) InfoLine(stringResource(R.string.voucher_view_prepared_by), v.preparedBy)
        if (v.approvedBy.isNotBlank()) InfoLine(stringResource(R.string.voucher_view_approved_by), v.approvedBy)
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

@Composable
private fun InfoLine(label: String, value: String, strong: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            color = if (strong) MaterialTheme.appColors.text else MaterialTheme.appColors.textMuted,
            fontWeight = if (strong) AppFontWeight.Bold else null,
        )
        Text(value, fontWeight = if (strong) AppFontWeight.Bold else null)
    }
}

@Composable
private fun Divider() = HorizontalDivider(color = MaterialTheme.appColors.divider)

private fun figure(value: Double): String = AmountFormat.format(value).let { if (it == "-") "0" else it }

private fun dash(value: Double): String = AmountFormat.formatOrDash(value)
