package com.example.cashbookbd.ui.realestate

import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.components.AppDialog
import com.example.cashbookbd.ui.components.LoadingOverlay
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.showDatePicker
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.PillShape
import com.example.cashbookbd.ui.theme.muted
import com.example.cashbookbd.ui.theme.AppFontWeight
import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import com.example.cashbookbd.ui.components.AppLoader
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import com.example.cashbookbd.R
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.FirstRowEarlyPayload
import com.example.cashbookbd.data.repository.RealEstateSalesRepository
import com.example.cashbookbd.data.repository.SaleOption
import com.example.cashbookbd.data.repository.SaleSummary
import com.example.cashbookbd.data.repository.SavedInstallmentRow
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.InstallmentStatusPill
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.SummaryTile
import com.example.cashbookbd.ui.reports.PickerField
import com.example.cashbookbd.ui.reports.ReportColWidth
import com.example.cashbookbd.ui.reports.ReportColumn
import com.example.cashbookbd.ui.reports.ReportFooterCell
import com.example.cashbookbd.ui.reports.ReportTable
import com.example.cashbookbd.ui.reports.ReportTableCell
import com.example.cashbookbd.ui.reports.cellText
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.components.PaperDialog
import com.google.gson.JsonArray
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max

/**
 * Real Estate → Installment Create — a port of the web page: pick a unit sale,
 * see its money summary (booking / down payment / installment base), define the
 * schedule (amount, count, start date, optional early-payment discount), preview
 * the computed rows, and create. When a schedule already exists for the sale the
 * form locks ("Already Created") and the saved rows render with a per-row Edit
 * that rebalances the following installment against the installment base.
 */

/** Max installments the form accepts, matching the web's validation. */
private const val MAX_INSTALLMENTS = 240

/** Amount differences below this are treated as equal (the web's epsilon). */
private const val BALANCE_EPSILON = 0.01

/** The web's prefixes for the statement's unit and parking labels. */
private val UNIT_PREFIX = Regex("^unit\\s*#?\\s*[:.-]?\\s*", RegexOption.IGNORE_CASE)
private val PARKING_PREFIX = Regex("^p(?:arking)?\\s*#?\\s*[:.-]?\\s*", RegexOption.IGNORE_CASE)

/** One computed row of the pre-create preview table. */
data class InstallmentPreviewRow(
    val installmentNo: Int,
    val dueDate: SimpleDate,
    val amount: Double,
)

data class InstallmentCreateUiState(
    // Sale picker
    val saleQuery: String = "",
    val saleOptions: List<SaleOption> = emptyList(),
    val isSalesLoading: Boolean = false,
    val salesError: String? = null,
    val selectedSale: SaleOption? = null,

    // Summary
    val summary: SaleSummary? = null,
    val isSummaryLoading: Boolean = false,
    val summaryError: String? = null,

    // Schedule form
    val amountInput: String = "",
    val countInput: String = "",
    val startDate: SimpleDate = SimpleDate.today().plusMonths(1),
    val earlyPayment: Boolean = false,
    val earlyDiscountInput: String = "",
    val earlyPaymentDate: SimpleDate? = null,
    val isCreating: Boolean = false,

    // Saved schedule
    val savedRows: List<SavedInstallmentRow> = emptyList(),
    val isSavedLoading: Boolean = false,

    // Row-edit dialog
    val editTarget: SavedInstallmentRow? = null,
    val editDate: SimpleDate? = null,
    val editAmountInput: String = "",
    val editEarlyDate: SimpleDate? = null,
    val editEarlyDiscountInput: String = "",
    val isSavingEdit: Boolean = false,

    // Installment statement popup: buildStatementPlan's input plus the layout.
    val isStatementLoading: Boolean = false,
    val statementJson: String? = null,

    /** Server text, shown as it came. */
    val message: String? = null,
    /** The app's own message, as a string id; wins over [message] when set. */
    @StringRes val messageRes: Int? = null,
    val isError: Boolean = false,
    val sessionExpired: Boolean = false,
) {
    val hasSavedSchedule: Boolean get() = savedRows.isNotEmpty()

    /**
     * The exact client math the web previews with: required = ⌈base ∕ amount⌉,
     * count = min(entered, required); the last row absorbs the remainder; rows
     * that fall to 0 are dropped; due dates step one month from the start date.
     */
    val previewRows: List<InstallmentPreviewRow>
        get() {
            val base = summary?.scheduleBase ?: return emptyList()
            val amount = amountInput.toDoubleOrNull() ?: return emptyList()
            val n = countInput.toIntOrNull() ?: return emptyList()
            if (base <= 0.0 || amount <= 0.0 || n <= 0) return emptyList()
            val requiredCount = ceil(base / amount).toInt()
            val count = minOf(n, requiredCount)
            return (0 until count).mapNotNull { i ->
                val isLast = i == count - 1
                val rowAmount = if (isLast) max(base - amount * i, 0.0) else amount
                if (rowAmount > 0.0) {
                    InstallmentPreviewRow(
                        installmentNo = i + 1,
                        dueDate = startDate.plusMonths(i),
                        amount = rowAmount,
                    )
                } else {
                    null
                }
            }
        }

    val canCreate: Boolean
        get() {
            val amount = amountInput.toDoubleOrNull() ?: 0.0
            val count = countInput.toIntOrNull() ?: 0
            val discount = earlyDiscountInput.toDoubleOrNull() ?: 0.0
            val earlyOk = !earlyPayment || discount <= 0.0 || earlyPaymentDate != null
            return summary != null && !hasSavedSchedule && !isCreating && !isSummaryLoading &&
                amount > 0.0 && count in 1..MAX_INSTALLMENTS && earlyOk
        }
}

class InstallmentCreateViewModel(
    private val repository: RealEstateSalesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(InstallmentCreateUiState())
    val uiState: StateFlow<InstallmentCreateUiState> = _uiState.asStateFlow()

    init {
        loadSales()
    }

    // ---- Sale picker ------------------------------------------------------

    fun onSaleQueryChange(value: String) = _uiState.update { it.copy(saleQuery = value) }

    fun loadSales() {
        if (_uiState.value.isSalesLoading) return
        _uiState.update { it.copy(isSalesLoading = true, salesError = null) }
        viewModelScope.launch {
            when (val result = repository.searchSales(_uiState.value.saleQuery)) {
                is Resource.Success -> _uiState.update {
                    it.copy(isSalesLoading = false, saleOptions = result.data)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isSalesLoading = false,
                        salesError = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onSaleSelected(option: SelectorOption) {
        val sale = _uiState.value.saleOptions.firstOrNull { it.id.toString() == option.id } ?: return
        _uiState.update {
            it.copy(
                selectedSale = sale,
                summary = null,
                summaryError = null,
                savedRows = emptyList(),
                statementJson = null,
                message = null,
                messageRes = null,
                isError = false,
            )
        }
        loadSummary(sale.id)
    }

    private fun loadSummary(saleId: Long) {
        _uiState.update { it.copy(isSummaryLoading = true, summaryError = null) }
        viewModelScope.launch {
            when (val result = repository.fetchSaleSummary(saleId)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isSummaryLoading = false, summary = result.data) }
                    refreshSavedSchedule(result.data)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isSummaryLoading = false,
                        summaryError = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    // ---- Saved schedule ---------------------------------------------------

    private fun refreshSavedSchedule(summary: SaleSummary) {
        _uiState.update { it.copy(isSavedLoading = true) }
        viewModelScope.launch {
            val result = repository.fetchSavedSchedule(
                customerId = summary.customerId,
                receiptNo = summary.receiptNo,
            )
            when (result) {
                is Resource.Success -> _uiState.update {
                    it.copy(isSavedLoading = false, savedRows = result.data)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isSavedLoading = false,
                        message = result.message,
                        messageRes = null,
                        isError = true,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    // ---- Schedule form ----------------------------------------------------

    fun onAmountChange(value: String) =
        _uiState.update { it.copy(amountInput = value.decimalOnly()) }

    fun onCountChange(value: String) =
        _uiState.update { it.copy(countInput = value.filter(Char::isDigit)) }

    fun onStartDateSelected(date: SimpleDate) = _uiState.update { it.copy(startDate = date) }

    fun onEarlyPaymentToggle(checked: Boolean) = _uiState.update {
        if (checked) {
            it.copy(earlyPayment = true)
        } else {
            it.copy(earlyPayment = false, earlyDiscountInput = "", earlyPaymentDate = null)
        }
    }

    fun onEarlyDiscountChange(value: String) =
        _uiState.update { it.copy(earlyDiscountInput = value.decimalOnly()) }

    fun onEarlyPaymentDateSelected(date: SimpleDate) =
        _uiState.update { it.copy(earlyPaymentDate = date) }

    fun create() {
        val state = _uiState.value
        val summary = state.summary ?: return
        val sale = state.selectedSale ?: return
        if (!state.canCreate) return
        val amount = state.amountInput.toDoubleOrNull() ?: return
        val count = state.countInput.toIntOrNull() ?: return
        val discount = if (state.earlyPayment) state.earlyDiscountInput.toDoubleOrNull() ?: 0.0 else 0.0
        if (state.earlyPayment && discount > 0.0 && state.earlyPaymentDate == null) {
            _uiState.update {
                it.copy(message = null, messageRes = R.string.re_installment_need_early_date, isError = true)
            }
            return
        }
        _uiState.update { it.copy(isCreating = true, message = null, messageRes = null, isError = false) }
        viewModelScope.launch {
            val result = repository.createSchedule(
                bookingId = sale.id,
                amount = amount,
                startDate = state.startDate.toApi(),
                numberOfInstallments = count,
                earlyPayment = state.earlyPayment,
                earlyDiscount = discount,
                earlyPaymentDate = if (state.earlyPayment) state.earlyPaymentDate?.toApi() else null,
            )
            when (result) {
                is Resource.Success -> {
                    _uiState.update {
                        it.copy(isCreating = false, message = result.data.message, messageRes = null, isError = false)
                    }
                    refreshSavedSchedule(summary)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isCreating = false,
                        message = result.message,
                        messageRes = null,
                        isError = true,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    // ---- Row edit ---------------------------------------------------------

    fun onEditRequested(row: SavedInstallmentRow) = _uiState.update {
        it.copy(
            editTarget = row,
            editDate = parseAnyDate(row.dueDate),
            editAmountInput = row.amount.toPlainAmount(),
            editEarlyDate = parseAnyDate(row.earlyPaymentDate),
            editEarlyDiscountInput =
                if (row.earlyPaymentDiscount > 0.0) row.earlyPaymentDiscount.toPlainAmount() else "",
            message = null,
            messageRes = null,
            isError = false,
        )
    }

    fun onEditDismiss() = _uiState.update { it.copy(editTarget = null) }

    fun onEditDateSelected(date: SimpleDate) = _uiState.update { it.copy(editDate = date) }

    fun onEditAmountChange(value: String) =
        _uiState.update { it.copy(editAmountInput = value.decimalOnly()) }

    fun onEditEarlyDateSelected(date: SimpleDate) =
        _uiState.update { it.copy(editEarlyDate = date) }

    fun onEditEarlyDiscountChange(value: String) =
        _uiState.update { it.copy(editEarlyDiscountInput = value.decimalOnly()) }

    /**
     * Saves the row and rebalances the schedule against the installment base:
     * any amount difference is pushed onto the next installment (which must stay
     * above 0); with no following row the edit must not change the schedule
     * total — the web's balancing-create path is server-rejected.
     */
    fun saveEdit() {
        val state = _uiState.value
        val target = state.editTarget ?: return
        val summary = state.summary ?: return
        if (state.isSavingEdit) return

        val newAmount = state.editAmountInput.toDoubleOrNull()
        if (newAmount == null || newAmount <= 0.0) {
            _uiState.update { it.copy(message = null, messageRes = R.string.re_installment_amount_positive, isError = true) }
            return
        }
        val dueApi = (state.editDate ?: parseAnyDate(target.dueDate))?.toApi()
        if (dueApi == null) {
            _uiState.update { it.copy(message = null, messageRes = R.string.re_installment_need_due_date, isError = true) }
            return
        }

        // Rebalancing (validated before any request goes out).
        var nextRowUpdate: Pair<SavedInstallmentRow, Double>? = null
        val amountChanged = abs(newAmount - target.amount) >= BALANCE_EPSILON
        if (amountChanged) {
            val withEdit = state.savedRows.map {
                if (it.installmentId == target.installmentId) it.copy(amount = newAmount) else it
            }
            val balance = summary.scheduleBase - withEdit.sumOf { it.amount }
            if (abs(balance) >= BALANCE_EPSILON) {
                val index = state.savedRows.indexOfFirst { it.installmentId == target.installmentId }
                val next = state.savedRows.getOrNull(index + 1)
                when {
                    next != null -> {
                        val nextAmount = next.amount + balance
                        if (nextAmount <= 0.0) {
                            _uiState.update {
                                it.copy(
                                    message = null,
                                    messageRes = R.string.re_installment_next_positive,
                                    isError = true,
                                )
                            }
                            return
                        }
                        nextRowUpdate = next to nextAmount
                    }
                    balance < 0 -> {
                        _uiState.update {
                            it.copy(
                                message = null,
                                messageRes = R.string.re_installment_total_exceeds_base,
                                isError = true,
                            )
                        }
                        return
                    }
                    else -> {
                        _uiState.update {
                            it.copy(
                                message = null,
                                messageRes = R.string.re_installment_no_following,
                                isError = true,
                            )
                        }
                        return
                    }
                }
            }
        }

        _uiState.update { it.copy(isSavingEdit = true, message = null, messageRes = null, isError = false) }
        viewModelScope.launch {
            val early = if (target.installmentNo == 1) {
                FirstRowEarlyPayload(
                    earlyPaymentDate = state.editEarlyDate?.toApi(),
                    earlyDiscount = state.editEarlyDiscountInput.toDoubleOrNull() ?: 0.0,
                )
            } else {
                null
            }
            val first = repository.updateInstallment(
                installmentId = target.installmentId,
                dueDate = dueApi,
                amount = newAmount,
                firstRowEarly = early,
            )
            if (first is Resource.Error) {
                _uiState.update {
                    it.copy(
                        isSavingEdit = false,
                        message = first.message,
                        messageRes = null,
                        isError = true,
                        sessionExpired = it.sessionExpired || first.isUnauthorized,
                    )
                }
                return@launch
            }

            var balanceError: String? = null
            nextRowUpdate?.let { (next, nextAmount) ->
                val nextDue = parseAnyDate(next.dueDate)?.toApi() ?: next.dueDate
                val second = repository.updateInstallment(
                    installmentId = next.installmentId,
                    dueDate = nextDue,
                    amount = nextAmount,
                )
                if (second is Resource.Error) balanceError = second.message
            }

            _uiState.update {
                it.copy(
                    isSavingEdit = false,
                    editTarget = null,
                    message = balanceError,
                    messageRes = if (balanceError == null) R.string.re_installment_updated else null,
                    isError = balanceError != null,
                )
            }
            // The first update went through even if the balancing one failed, so
            // the list must be re-fetched either way.
            refreshSavedSchedule(summary)
        }
    }

    // ---- Installment statement ---------------------------------------------

    /**
     * The web's `startPrintStatement`: built from the schedule already loaded
     * for this sale, so the statement can only be the picked customer's own
     * plan. The address comes from the summary, else the sold-units report;
     * the branch's saved layout, else null (the statement's own sheet).
     */
    fun openStatement() {
        val state = _uiState.value
        if (state.isStatementLoading) return
        if (!state.hasSavedSchedule) {
            _uiState.update { it.copy(message = null, messageRes = R.string.re_installment_load_plan_first, isError = true) }
            return
        }
        val summary = state.summary ?: return
        val rows = state.savedRows
        _uiState.update { it.copy(isStatementLoading = true) }
        viewModelScope.launch {
            val customerId = summary.statementCustomerId
            val address = summary.customerAddress.ifBlank { repository.fetchCustomerAddress(customerId) }
            val layout = repository.fetchStatementLayout()
            val parkingLabel = summary.parkingLabel.trim()
            val data = JsonObject().apply {
                add("rows", JsonArray().apply { rows.forEach { add(it.toStatementRow()) } })
                addProperty("customerName", summary.customerName)
                if (customerId.isNotBlank()) addProperty("customerId", customerId) else add("customerId", JsonNull.INSTANCE)
                addProperty("customerAddress", address)
                addProperty("unitNo", summary.unitLabel.stripLabelPrefix(UNIT_PREFIX))
                addProperty(
                    "parkingNo",
                    if (parkingLabel.isNotEmpty() && parkingLabel != "-") parkingLabel.stripLabelPrefix(PARKING_PREFIX) else "",
                )
                addProperty("saleDate", summary.saleDate)
                add("layout", layout ?: JsonNull.INSTANCE)
            }
            _uiState.update { it.copy(isStatementLoading = false, statementJson = data.toString()) }
        }
    }

    fun onStatementDismiss() = _uiState.update { it.copy(statementJson = null) }

    /** The fields `StatementSourceRow` reads, under the web's own names. */
    private fun SavedInstallmentRow.toStatementRow(): JsonObject = JsonObject().apply {
        addProperty("installment_no", installmentNo)
        addProperty("due_date", dueDate)
        addProperty("amount", amount)
        addProperty("paid_amount", paidAmount)
        addProperty("due_amount", dueAmount)
        if (payments != null) add("payments", payments) else add("payments", JsonNull.INSTANCE)
    }

    /**
     * "Unit# ", "P# " and the like are added by the statement itself, so a
     * label that already carries one is stripped first (web `stripLabelPrefix`).
     */
    private fun String.stripLabelPrefix(pattern: Regex): String = trim().replace(pattern, "").trim()

    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    private fun String.decimalOnly(): String =
        filterIndexed { i, c -> c.isDigit() || (c == '.' && !take(i).contains('.')) }

    private fun Double.toPlainAmount(): String =
        if (this % 1.0 == 0.0) toLong().toString() else toString()

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                InstallmentCreateViewModel(
                    repository = ServiceLocator.provideRealEstateSalesRepository(appContext),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Screen
// ---------------------------------------------------------------------------

@Composable
fun InstallmentCreateScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: InstallmentCreateViewModel = viewModel(
        factory = InstallmentCreateViewModel.provideFactory(LocalContext.current)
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

    AuthenticatedShell(
        title = stringResource(R.string.re_installment_title),
        currentRoute = Routes.REAL_ESTATE,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        val onScreen = MaterialTheme.colorScheme.onBackground
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ScreenGutter, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.field),
            ) {
                // ---- Statement ------------------------------------------------
                // Where the web's header has Print Installment Statement: here it
                // opens the paper in a popup, once a saved plan is loaded.
                SecondaryButton(
                    text = stringResource(R.string.re_installment_view_statement),
                    onClick = viewModel::openStatement,
                    enabled = state.hasSavedSchedule && !state.isSavedLoading && !state.isSummaryLoading,
                    isLoading = state.isStatementLoading,
                    modifier = Modifier.fillMaxWidth(),
                )

                // ---- Sale picker ----------------------------------------------
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.field),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    AppTextField(
                        value = state.saleQuery,
                        onValueChange = viewModel::onSaleQueryChange,
                        label = stringResource(R.string.re_installment_search_sale_hint),
                        caption = stringResource(R.string.re_installment_search_sale),
                        modifier = Modifier.weight(1f),
                    )
                    PrimaryButton(
                        text = stringResource(R.string.re_installment_load),
                        onClick = viewModel::loadSales,
                        isLoading = state.isSalesLoading,
                    )
                }
                state.salesError?.let {
                    Text(it, color = onScreen, style = MaterialTheme.typography.bodySmall)
                }
                AppSelectDropdown(
                    label = stringResource(R.string.re_installment_select_sale),
                    options = state.saleOptions.map { SelectorOption(id = it.id.toString(), label = it.label) },
                    selected = state.selectedSale?.let { SelectorOption(id = it.id.toString(), label = it.label) },
                    onSelected = viewModel::onSaleSelected,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = if (state.isSalesLoading) stringResource(R.string.re_installment_loading_sales) else stringResource(R.string.re_installment_select_sale),
                )

                // ---- Summary --------------------------------------------------
                when {
                    state.isSummaryLoading -> Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppLoader(color = onScreen)
                    }

                    state.summaryError != null -> Text(
                        text = state.summaryError!!,
                        color = onScreen,
                        style = MaterialTheme.typography.bodyMedium,
                    )

                    state.summary != null -> SaleSummaryPanel(
                        summary = state.summary!!,
                        alreadyCreated = state.hasSavedSchedule,
                    )

                    else -> Text(
                        text = stringResource(R.string.re_installment_pick_sale),
                        color = onScreen.muted(),
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                }

                // ---- Schedule form --------------------------------------------
                if (state.summary != null) {
                    ScheduleForm(state = state, viewModel = viewModel, context = context)
                }

                (state.messageRes?.let { stringResource(it) } ?: state.message)?.let { message ->
                    Text(
                        text = message,
                        color = if (state.isError) onScreen else MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // ---- Preview --------------------------------------------------
                if (state.summary != null && !state.hasSavedSchedule && state.previewRows.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.re_installment_preview),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = AppFontWeight.Bold,
                        color = onScreen,
                    )
                    ReportTable(
                        columns = previewColumns(state),
                        data = state.previewRows,
                        scrollable = false,
                    )
                }

                // ---- Saved schedule -------------------------------------------
                // First load only: after an edit the saved schedule stays up under the overlay.
                if (state.isSavedLoading && !state.hasSavedSchedule) {
                    LoadingState()
                } else if (state.hasSavedSchedule) {
                    Text(
                        text = stringResource(R.string.re_installment_saved_schedule),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = AppFontWeight.Bold,
                        color = onScreen,
                    )
                    ReportTable(
                        columns = savedColumns(viewModel),
                        data = state.savedRows,
                        footerRows = savedFooterRows(state.savedRows, stringResource(R.string.re_installment_total)),
                        scrollable = false,
                    )
                }
            }
            // Over the schedule, not in it: the saved rows stay put while they reload.
            LoadingOverlay(state.isSavedLoading && state.hasSavedSchedule)
        }
    }

    EditInstallmentDialog(state = state, viewModel = viewModel, context = context)

    state.statementJson?.let { json ->
        PaperDialog(
            title = stringResource(R.string.re_installment_statement),
            kind = "installment_statement",
            dataJson = json,
            onDismiss = viewModel::onStatementDismiss,
        )
    }
}

// ---------------------------------------------------------------------------
// Summary panel
// ---------------------------------------------------------------------------

/** Read-only money panel for the picked sale, plus the "Already Created" badge. */
@Composable
private fun SaleSummaryPanel(summary: SaleSummary, alreadyCreated: Boolean) {
    SummaryTile(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.re_installment_sale_summary),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (alreadyCreated) AlreadyCreatedBadge()
        }
        Spacer(Modifier.height(4.dp))
        SummaryLine(
            stringResource(R.string.unit_sale_customer),
            listOf(summary.customerName, summary.customerMobile)
                .filter { it.isNotBlank() }
                .joinToString(" — ")
                .ifBlank { "-" },
        )
        SummaryLine(
            stringResource(R.string.unit_sale_unit),
            listOf(summary.unitLabel, summary.parkingLabel)
                .filter { it.isNotBlank() }
                .joinToString(" / ")
                .ifBlank { "-" },
        )
        SummaryLine(stringResource(R.string.re_installment_total_sale), AmountFormat.format(summary.totalAmount))
        SummaryLine(stringResource(R.string.re_installment_booking_money), AmountFormat.format(summary.effectiveBookingAmount))
        SummaryLine(stringResource(R.string.re_installment_down_payment), AmountFormat.format(summary.effectiveDownPayment))
        SummaryLine(stringResource(R.string.re_installment_base), AmountFormat.format(summary.scheduleBase), bold = true)
    }
}

@Composable
private fun SummaryLine(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) AppFontWeight.Bold else AppFontWeight.SemiBold,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun AlreadyCreatedBadge() {
    Text(
        text = stringResource(R.string.re_installment_already_created),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = AppFontWeight.Bold,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier
            .clip(PillShape)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

// ---------------------------------------------------------------------------
// Schedule form
// ---------------------------------------------------------------------------

@Composable
private fun ScheduleForm(
    state: InstallmentCreateUiState,
    viewModel: InstallmentCreateViewModel,
    context: Context,
) {
    val onScreen = MaterialTheme.colorScheme.onBackground
    // A saved schedule locks the whole form; only the per-row Edit remains.
    val locked = state.hasSavedSchedule

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.field)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
            AppTextField(
                value = state.amountInput,
                onValueChange = viewModel::onAmountChange,
                label = stringResource(R.string.re_installment_amount),
                caption = stringResource(R.string.re_installment_amount_required),
                enabled = !locked,
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.weight(1f),
            )
            AppTextField(
                value = state.countInput,
                onValueChange = viewModel::onCountChange,
                label = stringResource(R.string.re_installment_max, MAX_INSTALLMENTS),
                caption = stringResource(R.string.re_installment_count_required),
                enabled = !locked,
                keyboardType = KeyboardType.Number,
                modifier = Modifier.weight(1f),
            )
        }

        PickerField(
            label = stringResource(R.string.re_installment_start_date),
            value = state.startDate.toDisplay(),
            trailingIcon = Icons.Filled.DateRange,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                if (!locked) {
                    showInstallmentDatePicker(context, state.startDate, viewModel::onStartDateSelected)
                }
            },
        )

        // A switch, not a tick box: this turns a feature on for the whole
        // schedule, which is what a switch says (web 54be937).
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(
                checked = state.earlyPayment,
                onCheckedChange = viewModel::onEarlyPaymentToggle,
                enabled = !locked,
            )
            Text(
                text = stringResource(R.string.re_installment_early_toggle),
                style = MaterialTheme.typography.bodyMedium,
                color = onScreen,
                modifier = Modifier.padding(start = 10.dp),
            )
        }

        if (state.earlyPayment) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                AppTextField(
                    value = state.earlyDiscountInput,
                    onValueChange = viewModel::onEarlyDiscountChange,
                    label = "0",
                    caption = stringResource(R.string.re_installment_early_discount),
                    enabled = !locked,
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
                PickerField(
                    label = stringResource(R.string.re_installment_early_date),
                    value = state.earlyPaymentDate?.toDisplay() ?: "",
                    placeholder = stringResource(R.string.re_installment_pick_date),
                    trailingIcon = Icons.Filled.DateRange,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (!locked) {
                            showInstallmentDatePicker(
                                context,
                                state.earlyPaymentDate ?: SimpleDate.today(),
                                viewModel::onEarlyPaymentDateSelected,
                            )
                        }
                    },
                )
            }
        }

        if (!locked) {
            PrimaryButton(
                text = stringResource(R.string.re_installment_create),
                onClick = viewModel::create,
                enabled = state.canCreate,
                isLoading = state.isCreating,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Tables
// ---------------------------------------------------------------------------

/** Inst No | Due Date | Amount | Early Pay Date | Early Discount. */
@Composable
private fun previewColumns(
    state: InstallmentCreateUiState,
): List<ReportColumn<InstallmentPreviewRow>> {
    val onScreen = MaterialTheme.colorScheme.onBackground
    val earlyDate = if (state.earlyPayment) state.earlyPaymentDate?.toDisplay() else null
    val earlyDiscount = if (state.earlyPayment) state.earlyDiscountInput.toDoubleOrNull() ?: 0.0 else 0.0
    return listOf(
        ReportColumn(stringResource(R.string.re_installment_col_no), ReportColWidth.Fixed(64.dp), TextAlign.Center) { r, _ ->
            cellText(r.installmentNo.toString(), align = TextAlign.Center, color = onScreen)
        },
        ReportColumn(stringResource(R.string.re_installment_due_date), ReportColWidth.Fixed(96.dp)) { r, _ ->
            cellText(r.dueDate.toShortDisplay(), color = onScreen)
        },
        ReportColumn(stringResource(R.string.unit_sale_col_amount), ReportColWidth.Fixed(104.dp), TextAlign.End) { r, _ ->
            cellText(AmountFormat.formatOrDash(r.amount), align = TextAlign.End, color = onScreen)
        },
        // The early-payment terms belong to the first installment only.
        ReportColumn(stringResource(R.string.re_installment_col_early_date), ReportColWidth.Fixed(110.dp)) { r, _ ->
            val value = if (r.installmentNo == 1) earlyDate ?: "-" else "-"
            cellText(value, color = onScreen)
        },
        ReportColumn(stringResource(R.string.re_installment_early_discount), ReportColWidth.Fixed(110.dp), TextAlign.End) { r, _ ->
            val value = if (r.installmentNo == 1) AmountFormat.formatOrDash(earlyDiscount) else "-"
            cellText(value, align = TextAlign.End, color = onScreen)
        },
    )
}

/** Inst No | Due Date | Amount | Paid | Due | Status | Edit. */
@Composable
private fun savedColumns(
    viewModel: InstallmentCreateViewModel,
): List<ReportColumn<SavedInstallmentRow>> {
    val onScreen = MaterialTheme.colorScheme.onBackground
    return listOf(
        ReportColumn(stringResource(R.string.re_installment_col_no), ReportColWidth.Fixed(60.dp), TextAlign.Center) { r, _ ->
            cellText(r.installmentNo.toString(), align = TextAlign.Center, color = onScreen)
        },
        ReportColumn(stringResource(R.string.re_installment_due_date), ReportColWidth.Fixed(94.dp)) { r, _ ->
            cellText(r.dueDate.asShortDate().ifBlank { "-" }, color = onScreen)
        },
        ReportColumn(stringResource(R.string.unit_sale_col_amount), ReportColWidth.Fixed(100.dp), TextAlign.End) { r, _ ->
            cellText(AmountFormat.formatOrDash(r.amount), align = TextAlign.End, color = onScreen)
        },
        ReportColumn(stringResource(R.string.re_installment_col_paid), ReportColWidth.Fixed(94.dp), TextAlign.End) { r, _ ->
            cellText(AmountFormat.formatOrDash(r.paidAmount), align = TextAlign.End, color = onScreen)
        },
        ReportColumn(stringResource(R.string.unit_sale_due), ReportColWidth.Fixed(94.dp), TextAlign.End) { r, _ ->
            cellText(AmountFormat.formatOrDash(r.dueAmount), align = TextAlign.End, color = onScreen)
        },
        ReportColumn(stringResource(R.string.re_installment_col_status), ReportColWidth.Fixed(132.dp), TextAlign.Center) { r, _ ->
            if (r.status.isBlank()) {
                cellText("-", align = TextAlign.Center, color = onScreen)
            } else {
                ReportTableCell.Slot { InstallmentStatusPill(r.status) }
            }
        },
        ReportColumn(stringResource(R.string.unit_sale_col_action), ReportColWidth.Fixed(84.dp), TextAlign.Center) { r, _ ->
            ReportTableCell.Slot {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    SecondaryButton(
                        text = stringResource(R.string.re_installment_edit),
                        onClick = { viewModel.onEditRequested(r) },
                        compact = true,
                    )
                }
            }
        },
    )
}

/** A bold Total row under the saved table (amount / paid / due). */
private fun savedFooterRows(
    rows: List<SavedInstallmentRow>,
    totalLabel: String,
): List<List<ReportFooterCell>> = listOf(
    listOf(
        ReportFooterCell(cellText(totalLabel, bold = true), colSpan = 2),
        ReportFooterCell(
            cellText(AmountFormat.formatOrDash(rows.sumOf { it.amount }), align = TextAlign.End, bold = true)
        ),
        ReportFooterCell(
            cellText(AmountFormat.formatOrDash(rows.sumOf { it.paidAmount }), align = TextAlign.End, bold = true)
        ),
        ReportFooterCell(
            cellText(AmountFormat.formatOrDash(rows.sumOf { it.dueAmount }), align = TextAlign.End, bold = true)
        ),
        ReportFooterCell(ReportTableCell.Empty, colSpan = 2),
    ),
)

// ---------------------------------------------------------------------------
// Edit dialog
// ---------------------------------------------------------------------------

/** Inline due-date/amount edit; early-payment inputs appear for row 1 only. */
@Composable
private fun EditInstallmentDialog(
    state: InstallmentCreateUiState,
    viewModel: InstallmentCreateViewModel,
    context: Context,
) {
    val target = state.editTarget ?: return
    AppDialog(
        title = stringResource(R.string.re_installment_edit_title, target.installmentNo),
        confirmText = stringResource(R.string.unit_sale_save),
        onConfirm = viewModel::saveEdit,
        onDismiss = viewModel::onEditDismiss,
        isLoading = state.isSavingEdit,
        dismissEnabled = true,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.field)) {
                PickerField(
                    label = stringResource(R.string.re_installment_due_date),
                    value = state.editDate?.toDisplay() ?: "",
                    placeholder = stringResource(R.string.re_installment_pick_date),
                    trailingIcon = Icons.Filled.DateRange,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        showInstallmentDatePicker(
                            context,
                            state.editDate ?: SimpleDate.today(),
                            viewModel::onEditDateSelected,
                        )
                    },
                )
                AppTextField(
                    value = state.editAmountInput,
                    onValueChange = viewModel::onEditAmountChange,
                    label = stringResource(R.string.unit_sale_col_amount),
                    caption = stringResource(R.string.unit_sale_col_amount),
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (target.installmentNo == 1) {
                    PickerField(
                        label = stringResource(R.string.re_installment_early_date),
                        value = state.editEarlyDate?.toDisplay() ?: "",
                        placeholder = stringResource(R.string.re_installment_pick_date),
                        trailingIcon = Icons.Filled.DateRange,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            showInstallmentDatePicker(
                                context,
                                state.editEarlyDate ?: SimpleDate.today(),
                                viewModel::onEditEarlyDateSelected,
                            )
                        },
                    )
                    AppTextField(
                        value = state.editEarlyDiscountInput,
                        onValueChange = viewModel::onEditEarlyDiscountChange,
                        label = "0",
                        caption = stringResource(R.string.re_installment_early_discount),
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
    )
}

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

/** [SimpleDate] shifted by whole months (Calendar clamps the day when needed). */
private fun SimpleDate.plusMonths(months: Int): SimpleDate {
    val c = Calendar.getInstance().apply {
        clear()
        set(year, month - 1, day)
        add(Calendar.MONTH, months)
    }
    return SimpleDate(
        year = c.get(Calendar.YEAR),
        month = c.get(Calendar.MONTH) + 1,
        day = c.get(Calendar.DAY_OF_MONTH),
    )
}

/** Dates arrive as dd/MM/yyyy in reports and yyyy-MM-dd on the wire; try both. */
private fun parseAnyDate(value: String?): SimpleDate? =
    SimpleDate.fromDisplay(value) ?: SimpleDate.fromApi(value)

/**
 * dd/MM/yyyy (how the API sends a row's due date) -> dd/MM/yy for the tight
 * Due Date cells. The stored value keeps its four-digit form so an Edit reads
 * back the same day (web dd0b10ad).
 */
private fun String.asShortDate(): String =
    parseAnyDate(this)?.toShortDisplay() ?: this

private fun showInstallmentDatePicker(
    context: Context,
    initial: SimpleDate,
    onPicked: (SimpleDate) -> Unit,
) {
    showDatePicker(context, initial, onPicked)
}
