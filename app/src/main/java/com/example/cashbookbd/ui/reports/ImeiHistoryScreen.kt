package com.example.cashbookbd.ui.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.cashbookbd.R
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.DateFormat
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jLong
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.FormMessage
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.RowIconButton
import com.example.cashbookbd.ui.components.ScanSerialButton
import com.example.cashbookbd.ui.components.StatusChip
import com.example.cashbookbd.ui.components.StatusTone
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.components.VoucherRef
import com.example.cashbookbd.ui.components.VoucherViewDialog
import com.example.cashbookbd.ui.components.dialPhone
import com.example.cashbookbd.ui.components.openWhatsApp
import com.example.cashbookbd.ui.components.phoneDigits
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonObject
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** A server without the endpoint yet answers Laravel's "route … could not be found", or a bare 404. */
internal fun isMissingEndpoint(message: String): Boolean =
    message.contains("could not be found", ignoreCase = true) || message.contains("(404)")

/**
 * Scan or type one IMEI: the voucher that brought the phone in, who bought it,
 * and what their installments still owe (`reports/imei-history`). A return
 * keeps no IMEI, so the customer's later returns of the same product are
 * listed to be checked, never claimed to be this phone.
 */
@Composable
fun ImeiHistoryScreen(navController: NavHostController, onLogout: () -> Unit) {
    val context = LocalContext.current
    val api = remember { ServiceLocator.provideWebApi(context.applicationContext) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var imei by rememberSaveable { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var found by remember { mutableStateOf<JsonObject?>(null) }
    var voucher by remember { mutableStateOf<VoucherRef?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    val notOnServer = stringResource(R.string.imei_not_on_server)

    fun search() {
        val asked = imei.trim()
        if (asked.length < 4) return
        focus.clearFocus()
        job?.cancel()
        loading = true
        problem = null
        found = null
        job = scope.launch {
            when (val r = api.get("reports/imei-history", mapOf("imei" to asked))) {
                is Resource.Success -> found = r.data.jPayload()
                is Resource.Error -> if (r.isUnauthorized) onLogout() else {
                    problem = if (isMissingEndpoint(r.message)) notOnServer else r.message
                }
                Resource.Loading -> Unit
            }
            loading = false
        }
    }

    AuthenticatedShell(
        title = "IMEI History",
        currentRoute = Routes.REPORTS,
        navController = navController,
        onLogout = onLogout,
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = ScreenGutter, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.field),
        ) {
            AppTextField(
                value = imei,
                onValueChange = { v -> imei = v.filterNot { it.isWhitespace() || it == ',' } },
                label = stringResource(R.string.imei_label),
                modifier = Modifier.fillMaxWidth(),
                imeAction = ImeAction.Search,
                keyboardActions = KeyboardActions(onSearch = { search() }),
                trailingIcon = {
                    ScanSerialButton { scanned ->
                        imei = scanned
                        search()
                    }
                },
            )
            PrimaryButton(
                text = stringResource(R.string.imei_search),
                onClick = { search() },
                enabled = imei.length >= 4 && !loading,
                modifier = Modifier.fillMaxWidth(),
            )
            problem?.let { FormMessage(it, isError = true) }
            if (loading) LoadingState()
            found?.let { data ->
                val sales = data.jObjs("sales")
                val purchases = data.jObjs("purchases")
                when {
                    sales.isNotEmpty() -> StatusChip(stringResource(R.string.imei_sold), tone = StatusTone.Info)
                    purchases.isNotEmpty() -> StatusChip(stringResource(R.string.imei_in_stock), tone = StatusTone.Success)
                    else -> FormMessage(stringResource(R.string.imei_none), isError = false)
                }
                sales.forEach { ImeiCard(stringResource(R.string.imei_sale), it, contact = true) { v -> voucher = v } }
                purchases.forEach { ImeiCard(stringResource(R.string.imei_purchase), it, contact = false) { v -> voucher = v } }
            }
        }
    }
    voucher?.let { VoucherViewDialog(it, onDismiss = { voucher = null }) }
}

/** One voucher the IMEI is on; [contact] adds the buyer's phone, their dues and returns to check. */
@Composable
private fun ImeiCard(title: String, row: JsonObject, contact: Boolean, onVoucher: (VoucherRef) -> Unit) {
    val context = LocalContext.current
    val mobile = row.jStr("mobile")
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "$title · ${DateFormat.branch(row.jStr("vr_date"))}",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = AppFontWeight.Bold,
                )
                VoucherLink(row, onVoucher)
            }
            Text(row.jStr("product"), fontWeight = AppFontWeight.SemiBold)
            if (row.jStr("party").isNotBlank()) Text(row.jStr("party"))
            if (contact && phoneDigits(mobile).isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(mobile, Modifier.weight(1f))
                    RowIconButton(Icons.Rounded.Call, stringResource(R.string.installment_call)) { dialPhone(context, mobile) }
                    RowIconButton(Icons.Rounded.Chat, stringResource(R.string.installment_whatsapp)) { openWhatsApp(context, mobile) }
                }
            }
            if (row.jStr("branch").isNotBlank()) {
                Text(row.jStr("branch"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textMuted)
            }
            row.jObj("installments")?.let { i ->
                val due = i.jNum("due")
                Text(
                    if (due > 0) {
                        stringResource(R.string.imei_installments_due, i.jInt("due_count") ?: 0, i.jInt("count") ?: 0, AmountFormat.format(due))
                    } else {
                        stringResource(R.string.imei_installments_cleared)
                    },
                    fontWeight = AppFontWeight.SemiBold,
                    color = if (due > 0) MaterialTheme.appColors.dangerText else MaterialTheme.appColors.success,
                )
            }
            val returns = row.jObjs("returns")
            if (returns.isNotEmpty()) {
                Text(stringResource(R.string.imei_check_returns), style = MaterialTheme.typography.bodySmall)
                returns.forEach { r ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(DateFormat.branch(r.jStr("vr_date")), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        VoucherLink(r, onVoucher)
                    }
                }
            }
        }
    }
}

@Composable
private fun VoucherLink(row: JsonObject, onVoucher: (VoucherRef) -> Unit) =
    LinkButton(row.jStr("vr_no"), onClick = { onVoucher(VoucherRef(row.jStr("vr_no"), row.jLong("mtm_id") ?: 0L)) })
