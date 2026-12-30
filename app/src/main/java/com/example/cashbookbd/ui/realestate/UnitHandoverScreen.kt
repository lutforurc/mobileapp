package com.example.cashbookbd.ui.realestate

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jNumOrNull
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jRows
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.remote.WebApi
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppDialog
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.RowIconButton
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.StatusChip
import com.example.cashbookbd.ui.components.StatusTone
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.DateField
import com.example.cashbookbd.ui.reports.LogoutOnExpiry
import com.example.cashbookbd.ui.reports.ReportColWidth
import com.example.cashbookbd.ui.reports.ReportColumn
import com.example.cashbookbd.ui.reports.ReportFooterCell
import com.example.cashbookbd.ui.reports.ReportNote
import com.example.cashbookbd.ui.reports.ReportTable
import com.example.cashbookbd.ui.reports.ReportTableCell
import com.example.cashbookbd.ui.reports.SnackOnMessage
import com.example.cashbookbd.ui.reports.cellText
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.CardShape
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

/** The four unit states, in the web's legend order. */
private enum class HandoverState(val label: String, val tone: StatusTone) {
    HANDED("Handed over", StatusTone.Primary),
    SOLD("Sold", StatusTone.Warning),
    LANDOWNER("Landowner share", StatusTone.Info),
    UNSOLD("Unsold", StatusTone.Success),
}

private fun stateOf(row: JsonObject): HandoverState = when {
    row.jObj("handover") != null -> HandoverState.HANDED
    row.jStr("sale_id").isNotBlank() -> HandoverState.SOLD
    row.jBool("is_landowner_share") -> HandoverState.LANDOWNER
    else -> HandoverState.UNSOLD
}

data class UnitHandoverUiState(
    val buildings: List<SelectorOption> = emptyList(),
    val building: SelectorOption? = null,
    val date: SimpleDate = SimpleDate.today(),
    val data: JsonObject? = null,
    /** Which action is in flight: "c" complete, "t" true-up, "r" reverse, "h{id}", "l{id}". */
    val busy: String = "",
    val owing: JsonObject? = null,
    val reversing: JsonObject? = null,
    val trueUp: JsonObject? = null,
    val message: String? = null,
    val sessionExpired: Boolean = false,
)

/**
 * Unit Handover (web UnitHandover.tsx). Mark a building's construction
 * complete, mark landowner flats, hand a sold flat over (one journal: price to
 * income, its cost share out of WIP — a REAL voucher), reverse a handover with
 * a reason, and true the cost up after completion. All under
 * `real-estate/unit-handover/...`; refusals are success:false at HTTP 200/201,
 * ids raw ints. The Handover Letter is a PDF stream — web-only.
 */
class UnitHandoverViewModel(private val api: WebApi) : ViewModel() {
    private val _uiState = MutableStateFlow(UnitHandoverUiState())
    val uiState: StateFlow<UnitHandoverUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            when (val r = api.get("real-estate/unit-handover/buildings")) {
                is Resource.Success -> _uiState.update {
                    it.copy(buildings = r.data.jRows().map { b -> SelectorOption(b.jStr("id"), "${b.jStr("project_name")} — ${b.jStr("name")}") })
                }
                is Resource.Error -> fail(r)
                Resource.Loading -> Unit
            }
        }
    }

    private fun fail(r: Resource.Error) = _uiState.update { it.copy(busy = "", message = r.message, sessionExpired = r.isUnauthorized) }

    private val buildingId: Int? get() = _uiState.value.building?.id?.toIntOrNull()

    fun onBuilding(option: SelectorOption) {
        _uiState.update { it.copy(building = option, data = null) }
        load()
    }

    fun onDate(date: SimpleDate) = _uiState.update { it.copy(date = date) }

    private fun load() {
        val id = buildingId ?: return
        viewModelScope.launch {
            when (val r = api.get("real-estate/unit-handover/units", mapOf("building_id" to id.toString()))) {
                is Resource.Success -> _uiState.update { it.copy(data = r.data.jObj("data")?.jObj("data")) }
                is Resource.Error -> { _uiState.update { it.copy(data = null) }; fail(r) }
                Resource.Loading -> Unit
            }
        }
    }

    /** One write, then the building reloads — the web's `post()`. */
    private fun post(key: String, path: String, body: JsonObject, after: () -> Unit = {}) {
        if (_uiState.value.busy.isNotEmpty()) return
        _uiState.update { it.copy(busy = key) }
        viewModelScope.launch {
            when (val r = api.post(path, body)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(busy = "", message = r.data.jStr("message").ifBlank { "Saved." }) }
                    after()
                    load()
                }
                is Resource.Error -> fail(r)
                Resource.Loading -> Unit
            }
        }
    }

    fun markComplete(complete: Boolean) {
        val id = buildingId ?: return
        post("c", "real-estate/unit-handover/complete", JsonObject().apply {
            addProperty("building_id", id)
            if (complete) addProperty("completed_on", _uiState.value.date.toApi()) else add("completed_on", JsonNull.INSTANCE)
        })
    }

    fun toggleLandowner(row: JsonObject) {
        val unitId = row.jInt("unit_id") ?: return
        post("l$unitId", "real-estate/unit-handover/landowner", JsonObject().apply {
            addProperty("unit_id", unitId)
            addProperty("on", !row.jBool("is_landowner_share"))
        })
    }

    /** A buyer still owing is warned, never stopped. */
    fun handOver(row: JsonObject) {
        if (row.jNum("due") > 0 && _uiState.value.owing == null) {
            _uiState.update { it.copy(owing = row) }
            return
        }
        val unitId = row.jInt("unit_id") ?: return
        post("h$unitId", "real-estate/unit-handover/store", JsonObject().apply {
            addProperty("unit_id", unitId)
            addProperty("handover_date", _uiState.value.date.toApi())
        }) { _uiState.update { it.copy(owing = null) } }
    }

    fun askReverse(row: JsonObject?) = _uiState.update { it.copy(reversing = row) }
    fun dismissOwing() = _uiState.update { it.copy(owing = null) }

    fun reverse(reason: String) {
        val handoverId = _uiState.value.reversing?.jObj("handover")?.jInt("id") ?: return
        if (reason.trim().length < 3) {
            _uiState.update { it.copy(message = "Write the reason (at least 3 characters).") }
            return
        }
        post("r", "real-estate/unit-handover/reverse", JsonObject().apply {
            addProperty("handover_id", handoverId)
            addProperty("reverse_date", _uiState.value.date.toApi())
            addProperty("reason", reason.trim())
        }) { _uiState.update { it.copy(reversing = null) } }
    }

    /** Preview first (no `post`), then post on confirm. */
    fun openTrueUp() {
        val id = buildingId ?: return
        _uiState.update { it.copy(busy = "t") }
        viewModelScope.launch {
            when (val r = api.post("real-estate/unit-handover/true-up", JsonObject().apply { addProperty("building_id", id) })) {
                is Resource.Success -> _uiState.update { it.copy(busy = "", trueUp = r.data.jObj("data")?.jObj("data")) }
                is Resource.Error -> fail(r)
                Resource.Loading -> Unit
            }
        }
    }

    fun confirmTrueUp() {
        val id = buildingId ?: return
        post("t", "real-estate/unit-handover/true-up", JsonObject().apply {
            addProperty("building_id", id)
            addProperty("post", 1)
            addProperty("date", _uiState.value.date.toApi())
        }) { _uiState.update { it.copy(trueUp = null) } }
    }

    fun dismissTrueUp() = _uiState.update { it.copy(trueUp = null) }
    fun onMessageShown() = _uiState.update { it.copy(message = null) }
    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer { UnitHandoverViewModel(ServiceLocator.provideWebApi(context.applicationContext)) }
        }
    }
}

private fun pct(share: Double) = String.format(Locale.US, "%.2f%%", share * 100).let { if (it.none { c -> c in '1'..'9' }) "-" else it }
/** How much of the sale price is still owed. */
private fun duePct(due: Double, sale: Double) = if (sale > 0) String.format(Locale.US, "%.2f%%", due / sale * 100) else "-"
private fun money(v: Double?) = if (v == null) "-" else AmountFormat.formatOrDash(v)

@Composable
fun UnitHandoverScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    viewModel: UnitHandoverViewModel = viewModel(factory = UnitHandoverViewModel.provideFactory(LocalContext.current)),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LogoutOnExpiry(state.sessionExpired, viewModel::onSessionExpiredHandled, onLogout)
    SnackOnMessage(state.message, snackbar, viewModel::onMessageShown)

    val data = state.data
    val rows = data?.jObjs("rows").orEmpty()
    val completedOn = data?.jObj("building")?.jStr("completed_on").orEmpty()
    val cost = data?.jObj("cost")
    val colors = MaterialTheme.appColors
    val costOf = { r: JsonObject -> r.jObj("handover")?.jNum("cost") ?: r.jNum("cost") }

    val columns = listOf<ReportColumn<JsonObject>>(
        ReportColumn("SL", ReportColWidth.Fixed(36.dp), TextAlign.Center) { _, i -> cellText("${i + 1}") },
        ReportColumn("Unit", ReportColWidth.Fixed(100.dp)) { r, _ ->
            val parking = r.jStr("parking_no")
            cellText(r.jStr("unit_no") + if (parking.isNotBlank()) " + $parking" else "", bold = true, maxLines = 2)
        },
        ReportColumn("Customer", ReportColWidth.Fixed(140.dp)) { r, _ ->
            cellText(if (r.jBool("is_landowner_share")) "Landowner" else r.jStr("customer").ifBlank { "-" }, maxLines = 2)
        },
        ReportColumn("Sale Price", ReportColWidth.Fixed(100.dp), TextAlign.End) { r, _ -> cellText(money(r.jNumOrNull("sale_total"))) },
        ReportColumn("Received", ReportColWidth.Fixed(100.dp), TextAlign.End) { r, _ -> cellText(money(r.jNumOrNull("received")), color = colors.success) },
        ReportColumn("Due", ReportColWidth.Fixed(100.dp), TextAlign.End) { r, _ ->
            val due = r.jNumOrNull("due")
            cellText(money(due), bold = (due ?: 0.0) > 0, color = if ((due ?: 0.0) > 0) colors.dangerText else androidx.compose.ui.graphics.Color.Unspecified)
        },
        ReportColumn("Due %", ReportColWidth.Fixed(70.dp), TextAlign.End) { r, _ ->
            val owes = r.jNum("due") > 0
            cellText(duePct(r.jNum("due"), r.jNum("sale_total")), bold = owes, color = if (owes) colors.dangerText else androidx.compose.ui.graphics.Color.Unspecified)
        },
        ReportColumn("Share", ReportColWidth.Fixed(70.dp), TextAlign.End) { r, _ -> cellText(pct(r.jNum("share"))) },
        ReportColumn("Cost", ReportColWidth.Fixed(100.dp), TextAlign.End) { r, _ -> cellText(money(costOf(r))) },
        ReportColumn("State", ReportColWidth.Fixed(130.dp)) { r, _ ->
            ReportTableCell.Slot {
                Column(Modifier.padding(6.dp)) {
                    val s = stateOf(r)
                    StatusChip(s.label, tone = s.tone, compact = true)
                    r.jObj("handover")?.let { h ->
                        Text(
                            reDmy(h.jStr("date")) + h.jStr("vr_no").takeIf { it.isNotBlank() }?.let { ", $it" }.orEmpty(),
                            style = MaterialTheme.typography.labelSmall, color = colors.textMuted,
                        )
                    }
                }
            }
        },
        ReportColumn("", ReportColWidth.Fixed(88.dp)) { r, _ ->
            ReportTableCell.Slot {
                val unitId = r.jStr("unit_id")
                val handover = r.jObj("handover")
                val sold = r.jStr("sale_id").isNotBlank()
                val idle = state.busy.isEmpty()
                Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (handover == null && (sold || r.jBool("is_landowner_share")) && completedOn.isNotBlank()) {
                        RowIconButton(Icons.Rounded.Key, "Hand over", enabled = idle, isLoading = state.busy == "h$unitId") { viewModel.handOver(r) }
                    }
                    if (handover != null) {
                        RowIconButton(Icons.AutoMirrored.Rounded.Undo, "Reverse", colors.danger, enabled = idle) { viewModel.askReverse(r) }
                    }
                    if (handover == null && !sold) {
                        val landowner = r.jBool("is_landowner_share")
                        RowIconButton(
                            if (landowner) Icons.Rounded.PersonOff else Icons.Rounded.Person,
                            if (landowner) "Unmark landowner" else "Mark landowner",
                            if (landowner) colors.warning else colors.action,
                            enabled = idle, isLoading = state.busy == "l$unitId",
                        ) { viewModel.toggleLandowner(r) }
                    }
                }
            }
        },
    )

    AuthenticatedShell(title = "Unit Handover", currentRoute = Routes.REAL_ESTATE, navController = navController, onLogout = onLogout) {
        Box(Modifier.fillMaxSize()) {
            ReportTable(
                columns = columns,
                data = rows,
                rowKey = { r, _ -> r.jStr("unit_id") },
                showTable = data != null,
                footerRows = if (rows.isEmpty()) emptyList() else listOf(
                    listOf(
                        ReportFooterCell(cellText("Total", bold = true), colSpan = 3),
                        ReportFooterCell(cellText(money(rows.sumOf { it.jNum("sale_total") }), bold = true)),
                        ReportFooterCell(cellText(money(rows.sumOf { it.jNum("received") }), bold = true)),
                        ReportFooterCell(cellText(money(rows.sumOf { it.jNum("due") }), bold = true)),
                        ReportFooterCell(cellText(duePct(rows.sumOf { it.jNum("due") }, rows.sumOf { it.jNum("sale_total") }), bold = true)),
                        ReportFooterCell(cellText(pct(rows.sumOf { it.jNum("share") }), bold = true)),
                        ReportFooterCell(cellText(money(rows.sumOf(costOf)), bold = true)),
                        ReportFooterCell(ReportTableCell.Empty, colSpan = 2),
                    ),
                ),
                above = {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppSelectDropdown(
                            label = "Building",
                            options = state.buildings,
                            selected = state.building,
                            onSelected = viewModel::onBuilding,
                            placeholder = "Select a building",
                        )
                        DateField("Date", state.date, viewModel::onDate, Modifier.fillMaxWidth())
                        if (data == null) {
                            ReportNote("Pick a building to see its flats and hand them over.")
                            return@Column
                        }
                        Text(
                            "This date is used to mark completion, hand over and reverse: ${state.date.toDisplay()}.",
                            style = MaterialTheme.typography.labelSmall, color = colors.textOnScreenMuted,
                        )
                        // The building's cost: what every share below is a part of.
                        Column(Modifier.fillMaxWidth().background(colors.infoTint, CardShape).padding(12.dp)) {
                            Text("Building cost", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                            Text(money(cost?.jNum("total")), style = MaterialTheme.typography.titleMedium, fontWeight = AppFontWeight.SemiBold)
                            Text(
                                "Direct ${money(cost?.jNum("direct"))} + common share ${money(cost?.jNum("common_share"))}",
                                style = MaterialTheme.typography.labelSmall, color = colors.textMuted,
                            )
                        }
                        // Construction: the gate every handover waits on.
                        Column(
                            Modifier.fillMaxWidth()
                                .background(if (completedOn.isNotBlank()) colors.successTint else colors.warningTint, CardShape)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("Construction", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                            if (completedOn.isNotBlank()) {
                                Text("Completed on ${reDmy(completedOn)}", fontWeight = AppFontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (rows.any { it.jObj("handover") != null && it.jStr("sale_id").isNotBlank() }) {
                                        SecondaryButton("True up cost", onClick = viewModel::openTrueUp, compact = true, isLoading = state.busy == "t")
                                    }
                                    SecondaryButton("Undo completion", onClick = { viewModel.markComplete(false) }, compact = true, isLoading = state.busy == "c")
                                }
                            } else {
                                Text(
                                    "Construction is not marked complete. Flats can be handed over once it is.",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                PrimaryButton("Mark complete", onClick = { viewModel.markComplete(true) }, compact = true, isLoading = state.busy == "c")
                            }
                        }
                        // The legend with counts (the web's state strip, as figures).
                        val counts = rows.groupingBy(::stateOf).eachCount()
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            HandoverState.entries.forEach { s -> StatusChip("${s.label} ${counts[s] ?: 0}", tone = s.tone, compact = true) }
                        }
                    }
                },
            )
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }

    state.owing?.let { row ->
        AppDialog(
            title = "Buyer still owes",
            confirmText = "Hand over",
            onConfirm = { viewModel.handOver(row) },
            onDismiss = viewModel::dismissOwing,
            dismissText = "Cancel",
            isLoading = state.busy.startsWith("h"),
        ) {
            Text("This buyer still owes ${money(row.jNum("due"))}. Hand the flat over anyway?")
        }
    }

    state.reversing?.let { row ->
        var reason by remember(row) { mutableStateOf("") }
        AppDialog(
            title = "Reverse handover",
            confirmText = "Reverse",
            onConfirm = { viewModel.reverse(reason) },
            onDismiss = { viewModel.askReverse(null) },
            dismissText = "Cancel",
            destructive = true,
            isLoading = state.busy == "r",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Unit ${row.jStr("unit_no")} goes back to sold on ${state.date.toDisplay()}; a voucher undoes the handover's.")
                row.jObj("handover")?.jStr("vr_no")?.takeIf { it.isNotBlank() }?.let {
                    Text("Voucher being reversed: $it", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                }
                AppTextField(value = reason, onValueChange = { reason = it.take(191) }, label = "Reason", multiline = true)
            }
        }
    }

    state.trueUp?.let { t ->
        val net = t.jNum("net")
        AppDialog(
            title = "True up the cost",
            confirmText = "Post",
            onConfirm = viewModel::confirmTrueUp,
            onDismiss = viewModel::dismissTrueUp,
            dismissText = "Cancel",
            isLoading = state.busy == "t",
            confirmEnabled = kotlin.math.abs(net) >= 0.01,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "The building's cost is now ${money(t.jNum("building_cost"))}. Each handed-over flat's share is set to that, posted on ${state.date.toDisplay()}.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Row { listOf("Unit", "Carried", "Target", "Difference").forEach { TrueUpCell(it, bold = true) } }
                t.jObjs("rows").forEach { r ->
                    Row {
                        TrueUpCell(r.jStr("unit_no"))
                        TrueUpCell(money(r.jNum("carried")))
                        TrueUpCell(money(r.jNum("target")))
                        TrueUpCell(money(r.jNum("difference")), bold = true)
                    }
                }
                Row { TrueUpCell("Total", bold = true); TrueUpCell(""); TrueUpCell(""); TrueUpCell(money(net), bold = true) }
                if (kotlin.math.abs(net) < 0.01) Text("Nothing to true up.", color = colors.success, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun TrueUpCell(text: String, bold: Boolean = false) {
    Text(
        text,
        modifier = Modifier.width(72.dp),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = if (bold) AppFontWeight.SemiBold else null,
        textAlign = TextAlign.End,
    )
}
