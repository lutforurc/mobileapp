package com.example.cashbookbd.ui.realestate

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.remote.WebApi
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.StatusChip
import com.example.cashbookbd.ui.components.StatusTone
import com.example.cashbookbd.ui.components.SummaryTile
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.DateField
import com.example.cashbookbd.ui.reports.LogoutOnExpiry
import com.example.cashbookbd.ui.reports.ReportColWidth
import com.example.cashbookbd.ui.reports.ReportColumn
import com.example.cashbookbd.ui.reports.ReportFooterCell
import com.example.cashbookbd.ui.reports.ReportLoading
import com.example.cashbookbd.ui.reports.ReportTable
import com.example.cashbookbd.ui.reports.ReportTableCell
import com.example.cashbookbd.ui.reports.SnackOnMessage
import com.example.cashbookbd.ui.reports.cellText
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BuyerDuesUiState(
    val asOf: SimpleDate = SimpleDate.today(),
    val isLoading: Boolean = true,
    val rows: List<JsonObject> = emptyList(),
    val message: String? = null,
    val sessionExpired: Boolean = false,
)

/**
 * Buyer Dues & Installments (web BuyerDuesReport.tsx): one row per live unit
 * sale as at a date — received/due from the buyer's ledger, the installment
 * schedule's next installment and what is overdue. GET
 * `real-estate/reports/buyer-dues?as_of=yyyy-mm-dd`, rows at data.data.rows,
 * already ordered overdue-first by the server.
 */
class BuyerDuesViewModel(private val api: WebApi) : ViewModel() {
    private val _uiState = MutableStateFlow(BuyerDuesUiState())
    val uiState: StateFlow<BuyerDuesUiState> = _uiState.asStateFlow()

    init { load() }

    fun onAsOf(date: SimpleDate) {
        _uiState.update { it.copy(asOf = date) }
        load()
    }

    fun load() {
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            when (val r = api.get("real-estate/reports/buyer-dues", mapOf("as_of" to _uiState.value.asOf.toApi()))) {
                is Resource.Success -> _uiState.update {
                    it.copy(isLoading = false, rows = r.data.jObj("data")?.jObj("data")?.jObjs("rows").orEmpty())
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isLoading = false, message = r.message, sessionExpired = r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onMessageShown() = _uiState.update { it.copy(message = null) }
    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer { BuyerDuesViewModel(ServiceLocator.provideWebApi(context.applicationContext)) }
        }
    }
}

/** yyyy-mm-dd → dd/MM/yyyy, as stored text when it does not parse. */
internal fun reDmy(v: String): String = SimpleDate.fromApi(v.take(10))?.toDisplay() ?: v

@Composable
fun BuyerDuesScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    viewModel: BuyerDuesViewModel = viewModel(factory = BuyerDuesViewModel.provideFactory(LocalContext.current)),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LogoutOnExpiry(state.sessionExpired, viewModel::onSessionExpiredHandled, onLogout)
    SnackOnMessage(state.message, snackbar, viewModel::onMessageShown)

    val rows = state.rows
    fun sum(key: String) = rows.sumOf { it.jNum(key) }
    val overdueBuyers = rows.count { it.jNum("overdue_amount") > 0 }
    val noSchedule = rows.count { it.jNum("inst_count") == 0.0 }
    val muted = MaterialTheme.appColors.textMuted
    val danger = MaterialTheme.appColors.dangerText
    val overdueTint = MaterialTheme.appColors.dangerTint
    val success = MaterialTheme.appColors.success
    val money = { v: Double -> AmountFormat.formatOrDash(v) }

    val columns = listOf<ReportColumn<JsonObject>>(
        ReportColumn("#", ReportColWidth.Fixed(36.dp), TextAlign.Center) { _, i -> cellText("${i + 1}") },
        ReportColumn("Unit", ReportColWidth.Fixed(130.dp)) { r, _ ->
            ReportTableCell.Slot {
                Column(Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                    val parking = r.jStr("parking_no")
                    Text(r.jStr("unit_no") + if (parking.isNotBlank()) " + $parking" else "", style = MaterialTheme.typography.bodySmall, fontWeight = AppFontWeight.SemiBold)
                    Text(r.jStr("building_name"), style = MaterialTheme.typography.labelSmall, color = muted)
                }
            }
        },
        ReportColumn("Customer", ReportColWidth.Fixed(150.dp)) { r, _ ->
            ReportTableCell.Slot {
                Column(Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                    Text(r.jStr("customer"), style = MaterialTheme.typography.bodySmall, maxLines = 2)
                    if (r.jStr("mobile").isNotBlank()) Text(r.jStr("mobile"), style = MaterialTheme.typography.labelSmall, color = muted)
                }
            }
        },
        ReportColumn("Total", ReportColWidth.Fixed(100.dp), TextAlign.End) { r, _ -> cellText(money(r.jNum("total"))) },
        ReportColumn("Received", ReportColWidth.Fixed(100.dp), TextAlign.End) { r, _ -> cellText(money(r.jNum("received")), color = success) },
        ReportColumn("Due", ReportColWidth.Fixed(100.dp), TextAlign.End) { r, _ -> cellText(money(r.jNum("due"))) },
        ReportColumn("Installments", ReportColWidth.Fixed(96.dp), TextAlign.Center) { r, _ ->
            if (r.jNum("inst_count") == 0.0) {
                ReportTableCell.Slot {
                    Box(Modifier.fillMaxWidth().padding(4.dp), contentAlignment = Alignment.Center) {
                        StatusChip("No schedule", tone = StatusTone.Info, compact = true)
                    }
                }
            } else {
                cellText("${r.jStr("paid_count")} / ${r.jStr("inst_count")}")
            }
        },
        ReportColumn("Next", ReportColWidth.Fixed(150.dp)) { r, _ ->
            cellText(
                when {
                    r.jStr("next_due_date").isNotBlank() -> "${reDmy(r.jStr("next_due_date"))} · ${money(r.jNum("next_due_amount"))}"
                    r.jNum("inst_count") == 0.0 -> "-"
                    else -> "All paid"
                },
            )
        },
        ReportColumn("Overdue", ReportColWidth.Fixed(120.dp), TextAlign.End) { r, _ ->
            val overdue = r.jNum("overdue_amount")
            if (overdue > 0) cellText("${money(overdue)} (${r.jStr("overdue_count")})", bold = true, color = danger) else cellText("-")
        },
    )

    AuthenticatedShell(title = "Buyer Dues", currentRoute = Routes.REAL_ESTATE, navController = navController, onLogout = onLogout) {
        Box(Modifier.fillMaxSize()) {
            ReportTable(
                columns = columns,
                data = rows,
                rowKey = { r, _ -> r.jStr("sale_id") },
                showTable = rows.isNotEmpty() || !state.isLoading,
                reloading = state.isLoading && rows.isNotEmpty(),
                noDataMessage = "No live unit sale in this branch.",
                // Overdue rows tinted, as on the web.
                rowBackground = { r, _ -> if (r.jNum("overdue_amount") > 0) overdueTint else null },
                footerRows = if (rows.isEmpty()) emptyList() else listOf(
                    listOf(
                        ReportFooterCell(cellText("Total", bold = true), colSpan = 3),
                        ReportFooterCell(cellText(money(sum("total")), bold = true)),
                        ReportFooterCell(cellText(money(sum("received")), bold = true)),
                        ReportFooterCell(cellText(money(sum("due")), bold = true)),
                        ReportFooterCell(ReportTableCell.Empty, colSpan = 2),
                        ReportFooterCell(cellText(money(sum("overdue_amount")), bold = true)),
                    ),
                ),
                above = {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DateField("As of", state.asOf, viewModel::onAsOf, Modifier.fillMaxWidth())
                        Row(Modifier.fillMaxWidth()) {
                            BuyerDuesTile("Total", money(sum("total")), Modifier.weight(1f))
                            BuyerDuesTile("Received", money(sum("received")), Modifier.weight(1f))
                            BuyerDuesTile("Due", money(sum("due")), Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth()) {
                            BuyerDuesTile("Overdue", "${money(sum("overdue_amount"))} ($overdueBuyers)", Modifier.weight(2f))
                            BuyerDuesTile("No schedule", AmountFormat.count(noSchedule), Modifier.weight(1f))
                        }
                        if (state.isLoading && rows.isEmpty()) ReportLoading()
                    }
                },
            )
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun BuyerDuesTile(label: String, value: String, modifier: Modifier) {
    SummaryTile(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = AppFontWeight.SemiBold)
    }
}
