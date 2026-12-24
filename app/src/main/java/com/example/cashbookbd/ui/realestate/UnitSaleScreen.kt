package com.example.cashbookbd.ui.realestate

import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.components.AppDialog
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.showDatePicker
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.AppFontWeight
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.res.stringResource
import com.example.cashbookbd.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import com.example.cashbookbd.ui.components.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.cashbookbd.data.repository.ChargeTypeOption
import com.example.cashbookbd.data.repository.CustomerNominee
import com.example.cashbookbd.data.repository.NomineeBookingPick
import com.example.cashbookbd.data.repository.LedgerRepository
import com.example.cashbookbd.data.repository.RealEstateOption
import com.example.cashbookbd.data.repository.SaleEditGuards
import com.example.cashbookbd.data.repository.UnitSaleLine
import com.example.cashbookbd.data.repository.UnitSaleRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.LedgerDropdownItem
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SearchableLedgerDropdown
import com.example.cashbookbd.ui.components.SearchableSelectDropdown
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.reports.PickerField
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import kotlin.math.abs
import kotlin.math.floor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Unit Sales — the port of the web's UnitSalePage pricing builder. Pick a
 * customer and a unit (which auto-prices a locked "Unit Price" line at
 * size × rate), optionally a parking, add custom charges (a "-" charge type
 * subtracts), enter the booking money and payment mode, then Save.
 *
 * ⚠️ Saving posts a REAL sale voucher + cash voucher via
 * `real-estate/unit/sales` — never submit as a test.
 */

private const val TYPE_UNIT_PRICE = "UNIT_PRICE"
private const val TYPE_PARKING = "PARKING"
private const val TYPE_CUSTOM = "CUSTOM"

/** The web's UNIT_SALE_PAYMENT_MODES; CASH is the default. */
private val PAYMENT_MODES = listOf(
    SelectorOption("CASH", "Cash"),
    SelectorOption("BKASH", "bKash"),
    SelectorOption("NAGAD", "Nagad"),
    SelectorOption("ROCKET", "Rocket"),
    SelectorOption("UPAY", "Upay"),
    SelectorOption("BANK_TRANSFER", "Bank Transfer"),
    SelectorOption("CHEQUE", "Cheque"),
    SelectorOption("POS_CARD", "POS Card"),
    SelectorOption("MOBILE_BANKING", "Mobile Banking"),
    SelectorOption("OTHERS", "Others"),
)

/** Why the shares stop a booking (the server's own two rules, said first). */
enum class NomineeShareProblem { OVER_100, NOT_100 }

/**
 * The buyer's nominees as ticks, each ticked one with its share for this
 * property. The list itself is kept on the customer screen.
 */
@Composable
private fun NomineePicker(
    state: UnitSaleUiState,
    onToggle: (CustomerNominee) -> Unit,
    onShare: (Long, String) -> Unit,
) {
    val muted = MaterialTheme.appColors.textMuted
    val picked = state.pickedNominees
    val total = state.nomineeShareTotal
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.unit_sale_nominee_title),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = AppFontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            if (picked.isNotEmpty()) {
                val totalText = if (total > 0) " · " + com.example.cashbookbd.core.AmountFormat.format(total, 0) + "%" else ""
                Text(
                    text = stringResource(R.string.unit_sale_nominee_selected, picked.size) + totalText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (total > 100.0) MaterialTheme.appColors.danger else muted,
                )
            }
        }
        when {
            state.nomineesLoading -> Text(
                text = stringResource(R.string.unit_sale_nominee_loading),
                style = MaterialTheme.typography.bodySmall,
                color = muted,
            )
            state.customerNominees.isEmpty() -> Text(
                text = stringResource(R.string.unit_sale_nominee_none),
                style = MaterialTheme.typography.bodySmall,
                color = muted,
            )
        }
        if (!state.nomineesLoading) {
            state.customerNominees.forEach { nominee ->
                val share = state.nomineePicks[nominee.id]
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(
                        checked = share != null,
                        onCheckedChange = { onToggle(nominee) },
                    )
                    Text(
                        text = nominee.name + if (nominee.relation.isNotBlank()) " (" + nominee.relation.replaceFirstChar { it.uppercase() } + ")" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    // Only for the ticked ones: a share against somebody who
                    // is not a nominee of this flat means nothing.
                    if (share != null) {
                        AppTextField(
                            value = share,
                            onValueChange = { v -> onShare(nominee.id, v.filter { it.isDigit() || it == '.' }) },
                            label = "%",
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                            modifier = Modifier.width(96.dp),
                        )
                    }
                }
            }
        }
        if (picked.size > 1 && total == 0.0) {
            Text(
                text = stringResource(R.string.unit_sale_nominee_joint),
                style = MaterialTheme.typography.bodySmall,
                color = muted,
            )
        }
        state.nomineeShareProblem?.let { problem ->
            val n = com.example.cashbookbd.core.AmountFormat.format(total, 0)
            Text(
                text = when (problem) {
                    NomineeShareProblem.OVER_100 -> stringResource(R.string.unit_sale_nominee_over, n)
                    NomineeShareProblem.NOT_100 -> stringResource(R.string.unit_sale_nominee_not_100, n)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.appColors.danger,
            )
        }
    }
}

data class UnitSaleUiState(
    val customer: LedgerDropdownItem? = null,
    val unit: RealEstateOption? = null,
    val parking: RealEstateOption? = null,

    // ---- Edit mode: correcting a sale already on the books ----
    // The buyer and the flat are printed on papers the buyer already holds, so
    // they arrive as labels and are shown, never sent back. What may move is
    // what the sale is worth: the charge lines, the parking, the date, a note.
    val isEdit: Boolean = false,
    val isLoadingSale: Boolean = false,
    val loadError: String? = null,
    val customerLabel: String = "",
    val unitLabel: String = "",
    val guards: SaleEditGuards? = null,
    val saleDate: SimpleDate? = null,
    val note: String = "",
    /** Non-null after a successful update: handed back to Sold Units, then pop. */
    val updatedMessage: String? = null,

    val chargeTypes: List<ChargeTypeOption> = emptyList(),
    val selectedChargeType: ChargeTypeOption? = null,
    val chargeAmount: String = "",

    val paymentMode: SelectorOption = PAYMENT_MODES.first(),
    val receiptNo: String = "",
    val bookingAmount: String = "",
    val referenceNo: String = "",
    val bankName: String = "",
    val branchName: String = "",

    val lines: List<UnitSaleLine> = emptyList(),
    val editingLineId: Long? = null,
    val editDraft: String = "",
    val confirmParkingRemoval: Boolean = false,

    val isSubmitting: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false,

    // ---- Nominees named at booking (web UnitSalePage.tsx:196-355) ----
    /** The buyer's nominee list; nothing is ticked to begin with. */
    val customerNominees: List<CustomerNominee> = emptyList(),
    val nomineesLoading: Boolean = false,
    /** Ticked nominee id → the share typed for this property ("" = left to law). */
    val nomineePicks: Map<Long, String> = emptyMap(),
    /** Set when Save is refused over the shares; the total they came to. */
    val nomineeShareProblem: NomineeShareProblem? = null,
    val sessionExpired: Boolean = false,
) {
    /** Σ(effect "-" subtracts) — the web's calculateTotal. */
    val total: Double get() = lines.sumOf { it.signedAmount }

    /** Booking money floored to an INT (the DB column is an int), never negative. */
    val bookingAmt: Int
        get() {
            val n = bookingAmount.toDoubleOrNull() ?: 0.0
            return if (n < 0) 0 else floor(n).toInt()
        }

    val due: Double get() = (total - bookingAmt).coerceAtLeast(0.0)

    val showBankFields: Boolean
        get() = paymentMode.id == "CHEQUE" || paymentMode.id == "BANK_TRANSFER"

    val canAddCharge: Boolean
        get() = selectedChargeType != null && (chargeAmount.toDoubleOrNull() ?: 0.0) > 0.0

    val bookingExceedsTotal: Boolean get() = lines.isNotEmpty() && bookingAmt > total

    /** Confirmed money against the sale being edited. */
    val received: Double get() = guards?.received ?: 0.0

    /** What is still owed on the corrected figure. */
    val editDue: Double get() = (total - received).coerceAtLeast(0.0)

    /**
     * Money already taken cannot exceed what the flat is being sold for — said
     * here as well as on the server, while the figure is still in front of the
     * clerk rather than after the save is attempted.
     */
    val totalBelowReceived: Boolean
        get() = isEdit && received > 0 && lines.isNotEmpty() && total < received

    /** The ticked nominees in list order — the order they print in (web pickedNominees). */
    val pickedNominees: List<NomineeBookingPick>
        get() = customerNominees
            .filter { nomineePicks.containsKey(it.id) }
            .mapIndexed { index, n ->
                NomineeBookingPick(
                    nomineeId = n.id,
                    share = nomineePicks[n.id]?.trim()?.takeIf { it.isNotEmpty() }?.toDoubleOrNull(),
                    priority = index + 1,
                )
            }

    /** Only the shares actually filled in; a blank is a nomination, not a zero. */
    val nomineeShareTotal: Double
        get() = pickedNominees.sumOf { it.share ?: 0.0 }

    val canSubmit: Boolean
        get() = if (isEdit) {
            lines.isNotEmpty() && !totalBelowReceived && !isSubmitting && !isLoadingSale
        } else {
            customer != null &&
                unit != null &&
                lines.isNotEmpty() &&
                bookingAmt > 0 &&
                !bookingExceedsTotal &&
                !isSubmitting
        }
}

class UnitSaleViewModel(
    private val unitSaleRepository: UnitSaleRepository,
    private val ledgerRepository: LedgerRepository,
    /** A sale id puts the screen into edit mode — reached from Sold Units. */
    private val editSaleId: Long? = null,
    /** A unit to start on — reached from the layout popup's Sale / Booking. */
    private val preselectUnitId: Int? = null,
    private val preselectUnitNo: String? = null,
) : ViewModel() {

    private var unitCache: Map<String, RealEstateOption> = emptyMap()
    private var parkingCache: Map<String, RealEstateOption> = emptyMap()

    private val _uiState = MutableStateFlow(UnitSaleUiState(isEdit = editSaleId != null))
    val uiState: StateFlow<UnitSaleUiState> = _uiState.asStateFlow()

    init {
        loadChargeTypes()
        if (editSaleId != null) loadSale(editSaleId)
        else if (preselectUnitId != null) preselectUnit(preselectUnitId, preselectUnitNo.orEmpty())
    }

    /**
     * Looks the unit up by its number and selects the full option, since the
     * price line needs its size and rate (web UnitSalePage.tsx:410-445). Not
     * found: the picker stays empty and the unit is picked by hand.
     */
    private fun preselectUnit(unitId: Int, unitNo: String) {
        viewModelScope.launch {
            val found = (unitSaleRepository.searchUnits(unitNo) as? Resource.Success)?.data.orEmpty()
            val match = found.firstOrNull { it.id == unitId } ?: found.firstOrNull { it.label == unitNo }
                ?: return@launch
            unitCache = unitCache + (match.id.toString() to match)
            onUnitSelected(match.toSelectorOption())
        }
    }

    // ---- Edit mode: load the sale being corrected --------------------------

    fun retryLoadSale() {
        editSaleId?.let(::loadSale)
    }

    /**
     * Fills the screen from the sale being corrected: the buyer and unit as
     * read-only labels, the parking as the option it was picked from (so the
     * picker opens showing what is on the sale today), and the charge lines
     * exactly as the report shows them.
     */
    private fun loadSale(saleId: Long) {
        _uiState.update { it.copy(isLoadingSale = true, loadError = null) }
        viewModelScope.launch {
            when (val result = unitSaleRepository.editSale(saleId)) {
                is Resource.Success -> {
                    val data = result.data
                    _uiState.update {
                        it.copy(
                            isLoadingSale = false,
                            customerLabel = data.customerLabel,
                            unitLabel = data.unitLabel,
                            parking = data.parking,
                            lines = data.items,
                            note = data.note.orEmpty(),
                            saleDate = data.saleDate?.let { d -> SimpleDate.fromApi(d) },
                            guards = data.guards,
                        )
                    }
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isLoadingSale = false,
                        loadError = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onNoteChange(value: String) = _uiState.update { it.copy(note = value) }

    fun onSaleDateSelected(date: SimpleDate) = _uiState.update { it.copy(saleDate = date) }

    private fun loadChargeTypes() {
        viewModelScope.launch {
            when (val result = unitSaleRepository.getChargeTypes()) {
                is Resource.Success -> _uiState.update { it.copy(chargeTypes = result.data) }
                is Resource.Error -> _uiState.update {
                    it.copy(sessionExpired = it.sessionExpired || result.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    // ---- Customer ----------------------------------------------------------

    /** Shared coa4 search, all account types — the web's DdlMultiline acType="". */
    suspend fun searchCustomers(query: String): Resource<List<LedgerDropdownItem>> =
        ledgerRepository.searchLedgers(query, acType = "")

    fun onCustomerSelected(customer: LedgerDropdownItem) {
        val changed = _uiState.value.customer?.id != customer.id
        _uiState.update { it.copy(customer = customer) }
        if (changed) loadCustomerNominees(customer.id)
    }

    // ---- Nominees ------------------------------------------------------------

    private var nomineeJob: kotlinx.coroutines.Job? = null

    /**
     * The buyer's nominee list, whenever the buyer changes (not in an edit:
     * nominees are named against the property from Sold Units afterwards).
     * The ticks start empty — the list is an address book, not a decision.
     */
    private fun loadCustomerNominees(coa4Id: Int) {
        if (editSaleId != null) return
        nomineeJob?.cancel()
        _uiState.update {
            it.copy(customerNominees = emptyList(), nomineePicks = emptyMap(), nomineesLoading = true, nomineeShareProblem = null)
        }
        nomineeJob = viewModelScope.launch {
            val list = unitSaleRepository.fetchCustomerNominees(coa4Id)
            _uiState.update { it.copy(customerNominees = list, nomineesLoading = false) }
        }
    }

    /** Ticking starts from the buyer's own default share; unticking drops it. */
    fun onNomineeToggled(nominee: CustomerNominee) = _uiState.update {
        val picks = it.nomineePicks.toMutableMap()
        if (picks.containsKey(nominee.id)) picks.remove(nominee.id) else picks[nominee.id] = nominee.share
        it.copy(nomineePicks = picks, nomineeShareProblem = null)
    }

    fun onNomineeShareChanged(nomineeId: Long, share: String) = _uiState.update {
        if (!it.nomineePicks.containsKey(nomineeId)) it
        else it.copy(nomineePicks = it.nomineePicks + (nomineeId to share), nomineeShareProblem = null)
    }

    // ---- Unit --------------------------------------------------------------

    suspend fun searchUnits(query: String): Resource<List<SelectorOption>> =
        when (val result = unitSaleRepository.searchUnits(query)) {
            is Resource.Success -> {
                unitCache = unitCache + result.data.associateBy { it.id.toString() }
                Resource.Success(result.data.map { it.toSelectorOption() })
            }
            is Resource.Error -> result
            Resource.Loading -> Resource.Loading
        }

    /** Picking a unit adds — or replaces — the locked "Unit Price" line. */
    fun onUnitSelected(option: SelectorOption) {
        val unit = unitCache[option.id] ?: return
        _uiState.update { state ->
            val amount = unit.autoAmount
            val note = "Auto: ${plain(unit.sizeSqft)} × ${plain(unit.ratePerSqft)}"
            val existing = state.lines.firstOrNull { it.type == TYPE_UNIT_PRICE }
            val lines = if (existing != null) {
                state.lines.map {
                    if (it.type == TYPE_UNIT_PRICE) {
                        it.copy(linkedLabel = unit.label, linkedId = unit.id, amount = amount, note = note)
                    } else {
                        it
                    }
                }
            } else {
                state.lines + UnitSaleLine(
                    id = System.currentTimeMillis(),
                    type = TYPE_UNIT_PRICE,
                    title = "Unit Price",
                    effect = "+",
                    linkedKind = "unit",
                    linkedLabel = unit.label,
                    linkedId = unit.id,
                    amount = amount,
                    note = note,
                    editMode = "LOCKED",
                )
            }
            state.copy(unit = unit, lines = lines)
        }
    }

    // ---- Parking -----------------------------------------------------------

    suspend fun searchParking(query: String): Resource<List<SelectorOption>> =
        when (val result = unitSaleRepository.searchParking(query)) {
            is Resource.Success -> {
                parkingCache = parkingCache + result.data.associateBy { it.id.toString() }
                Resource.Success(result.data.map { it.toSelectorOption() })
            }
            is Resource.Error -> result
            Resource.Loading -> Resource.Loading
        }

    /** Picking a parking adds — or replaces — the locked "Parking" line. */
    fun onParkingSelected(option: SelectorOption) {
        val parking = parkingCache[option.id] ?: return
        _uiState.update { state ->
            val amount = parking.autoAmount
            val note = "Auto: ${plain(parking.sizeSqft)} × ${plain(parking.ratePerSqft)}"
            val existing = state.lines.firstOrNull { it.type == TYPE_PARKING }
            val lines = if (existing != null) {
                state.lines.map {
                    if (it.type == TYPE_PARKING) {
                        it.copy(linkedLabel = parking.label, linkedId = parking.id, amount = amount, note = note)
                    } else {
                        it
                    }
                }
            } else {
                state.lines + UnitSaleLine(
                    id = System.currentTimeMillis() + 1,
                    type = TYPE_PARKING,
                    title = "Parking",
                    effect = "+",
                    linkedKind = "parking",
                    linkedLabel = parking.label,
                    linkedId = parking.id,
                    amount = amount,
                    note = note,
                    editMode = "LOCKED",
                )
            }
            state.copy(parking = parking, lines = lines)
        }
    }

    fun requestRemoveParking() = _uiState.update { it.copy(confirmParkingRemoval = true) }
    fun dismissRemoveParking() = _uiState.update { it.copy(confirmParkingRemoval = false) }

    fun confirmRemoveParking() = _uiState.update {
        it.copy(
            parking = null,
            lines = it.lines.filterNot { line -> line.type == TYPE_PARKING },
            confirmParkingRemoval = false,
        )
    }

    // ---- Custom charges ----------------------------------------------------

    fun onChargeTypeSelected(option: SelectorOption) = _uiState.update { state ->
        state.copy(selectedChargeType = state.chargeTypes.firstOrNull { it.id.toString() == option.id })
    }

    fun onChargeAmountChange(value: String) =
        _uiState.update { it.copy(chargeAmount = value.decimalOnly()) }

    /** An existing CUSTOM row with the same title is updated, not duplicated. */
    fun addCharge() {
        val state = _uiState.value
        val chargeType = state.selectedChargeType ?: return
        val amt = state.chargeAmount.toDoubleOrNull() ?: return
        if (amt <= 0) return
        _uiState.update {
            val existing = it.lines.firstOrNull { line ->
                line.type == TYPE_CUSTOM && line.title == chargeType.name
            }
            val lines = if (existing != null) {
                it.lines.map { line ->
                    if (line.id == existing.id) {
                        line.copy(amount = abs(amt), effect = chargeType.effect)
                    } else {
                        line
                    }
                }
            } else {
                it.lines + UnitSaleLine(
                    id = System.currentTimeMillis(),
                    type = TYPE_CUSTOM,
                    title = chargeType.name,
                    effect = chargeType.effect,
                    linkedKind = null,
                    linkedLabel = null,
                    linkedId = null,
                    amount = abs(amt),
                    note = null,
                    editMode = "EDITABLE",
                )
            }
            it.copy(lines = lines, selectedChargeType = null, chargeAmount = "")
        }
    }

    // ---- Inline amount edit (custom rows only) -----------------------------

    fun startEditLine(line: UnitSaleLine) {
        if (line.editMode != "EDITABLE") return
        _uiState.update { it.copy(editingLineId = line.id, editDraft = plain(line.amount)) }
    }

    fun onEditDraftChange(value: String) =
        _uiState.update { it.copy(editDraft = value.decimalOnly()) }

    fun saveEditLine() {
        val state = _uiState.value
        val id = state.editingLineId ?: return
        val value = state.editDraft.toDoubleOrNull() ?: return
        if (value <= 0) return
        _uiState.update {
            it.copy(
                lines = it.lines.map { line -> if (line.id == id) line.copy(amount = abs(value)) else line },
                editingLineId = null,
                editDraft = "",
            )
        }
    }

    fun cancelEditLine() = _uiState.update { it.copy(editingLineId = null, editDraft = "") }

    fun removeLine(line: UnitSaleLine) {
        if (line.editMode != "EDITABLE") return
        _uiState.update { it.copy(lines = it.lines.filterNot { l -> l.id == line.id }) }
    }

    // ---- Payment fields ----------------------------------------------------

    fun onPaymentModeSelected(option: SelectorOption) = _uiState.update {
        val bank = option.id == "CHEQUE" || option.id == "BANK_TRANSFER"
        it.copy(
            paymentMode = option,
            referenceNo = if (bank) it.referenceNo else "",
            bankName = if (bank) it.bankName else "",
            branchName = if (bank) it.branchName else "",
        )
    }

    fun onReceiptNoChange(value: String) = _uiState.update { it.copy(receiptNo = value) }
    fun onBookingAmountChange(value: String) = _uiState.update { it.copy(bookingAmount = value.decimalOnly()) }
    fun onReferenceNoChange(value: String) = _uiState.update { it.copy(referenceNo = value) }
    fun onBankNameChange(value: String) = _uiState.update { it.copy(bankName = value) }
    fun onBranchNameChange(value: String) = _uiState.update { it.copy(branchName = value) }

    // ---- Submit ------------------------------------------------------------

    fun submit() {
        val state = _uiState.value
        if (!state.canSubmit) return
        if (state.isEdit) {
            submitEdit(state)
            return
        }
        // The server's two share rules, said before the voucher is attempted
        // (web UnitSalePage.tsx:705-719). A blank share is allowed.
        val picks = state.pickedNominees
        val shared = picks.filter { it.share != null }
        val shareTotal = state.nomineeShareTotal
        if (shared.isNotEmpty() && shareTotal > 100.0) {
            _uiState.update { it.copy(nomineeShareProblem = NomineeShareProblem.OVER_100) }
            return
        }
        if (shared.isNotEmpty() && shared.size == picks.size && kotlin.math.abs(shareTotal - 100.0) > 0.01) {
            _uiState.update { it.copy(nomineeShareProblem = NomineeShareProblem.NOT_100) }
            return
        }
        _uiState.update { it.copy(isSubmitting = true, message = null, isError = false, nomineeShareProblem = null) }
        viewModelScope.launch {
            val result = unitSaleRepository.submitSale(
                customer = state.customer!!,
                unit = state.unit!!,
                parking = state.parking,
                paymentMode = state.paymentMode.id,
                receiptNo = state.receiptNo.trim().ifBlank { null },
                bookingAmt = state.bookingAmt,
                referenceNo = if (state.showBankFields) state.referenceNo.trim().ifBlank { null } else null,
                bankName = if (state.showBankFields) state.bankName.trim().ifBlank { null } else null,
                branchName = if (state.showBankFields) state.branchName.trim().ifBlank { null } else null,
                items = state.lines,
                total = state.total,
                due = state.due,
                nominees = picks,
            )
            when (result) {
                is Resource.Success -> _uiState.update {
                    // Full reset — the sold unit can't be sold again, so nothing
                    // on the form is worth keeping except the loaded charge types.
                    UnitSaleUiState(
                        chargeTypes = it.chargeTypes,
                        message = result.data,
                        isError = false,
                    )
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        message = result.message,
                        isError = true,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    /**
     * Sends back only what an edit is allowed to move. The buyer and the flat
     * are deliberately absent — the server reads both off the sale — and the
     * booking money is absent from the other side: money that changed hands is
     * corrected where it was taken.
     */
    private fun submitEdit(state: UnitSaleUiState) {
        val saleId = editSaleId ?: return
        _uiState.update { it.copy(isSubmitting = true, message = null, isError = false) }
        viewModelScope.launch {
            val result = unitSaleRepository.updateSale(
                saleId = saleId,
                parking = state.parking,
                items = state.lines,
                total = state.total,
                saleDate = state.saleDate?.toApi(),
                note = state.note.trim().ifBlank { null },
            )
            when (result) {
                is Resource.Success -> _uiState.update {
                    it.copy(isSubmitting = false, updatedMessage = result.data)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        message = result.message,
                        isError = true,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    private fun RealEstateOption.toSelectorOption() = SelectorOption(
        id = id.toString(),
        label = label,
        sublabel = listOfNotNull(flatName, buildingName, branchName)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
            .ifBlank { null },
    )

    /** "1250" for whole numbers, "1250.5" otherwise — the web's template literals. */
    private fun plain(value: Double): String =
        if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()

    private fun String.decimalOnly(): String =
        filterIndexed { i, c -> c.isDigit() || (c == '.' && !take(i).contains('.')) }

    companion object {
        fun provideFactory(
            context: Context,
            editSaleId: Long? = null,
            preselectUnitId: Int? = null,
            preselectUnitNo: String? = null,
        ) = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                UnitSaleViewModel(
                    unitSaleRepository = ServiceLocator.provideUnitSaleRepository(appContext),
                    ledgerRepository = ServiceLocator.provideLedgerRepository(appContext),
                    editSaleId = editSaleId,
                    preselectUnitId = preselectUnitId,
                    preselectUnitNo = preselectUnitNo,
                )
            }
        }
    }
}

@Composable
fun UnitSaleScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    editSaleId: Long? = null,
    /** From the layout popup: the unit to start the booking on. */
    unitId: Int? = null,
    unitNo: String? = null,
    viewModel: UnitSaleViewModel = viewModel(
        factory = UnitSaleViewModel.provideFactory(LocalContext.current, editSaleId, unitId, unitNo)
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

    // A finished correction goes back to where the wrong figure was spotted —
    // the sold-units report — carrying the server's message so the report can
    // say it and refresh itself.
    LaunchedEffect(state.updatedMessage) {
        val message = state.updatedMessage ?: return@LaunchedEffect
        navController.previousBackStackEntry
            ?.savedStateHandle
            ?.set(Routes.UNIT_SALE_UPDATED_RESULT, message)
        navController.popBackStack()
    }

    AuthenticatedShell(
        title = stringResource(if (state.isEdit) R.string.unit_sale_edit_title else R.string.unit_sale_title),
        currentRoute = Routes.REAL_ESTATE,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        when {
            state.isLoadingSale -> LoadingState()

            state.loadError != null -> Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = state.loadError!!,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                PrimaryButton(text = stringResource(R.string.common_retry), onClick = viewModel::retryLoadSale)
            }

            // The web's three numbered step cards, stacked for a phone: buyer
            // and unit, extra charges, then booking payment (or, on an edit,
            // the sale date and note). The price lines follow, and the totals
            // card with its Due band sits beside Save at the bottom.
            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ScreenGutter, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.field),
            ) {
            if (state.isEdit) {
                state.guards?.vrNo?.let {
                    Text(
                        text = stringResource(R.string.unit_sale_vr_no, it),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            StepCard(n = 1, title = stringResource(R.string.unit_sale_sec_buyer)) {
                if (state.isEdit) {
                    // Both are on papers the buyer already holds, so an edit shows
                    // them and leaves them alone. Getting either wrong is a
                    // cancellation, not a correction.
                    AppTextField(
                        value = state.customerLabel,
                        onValueChange = {},
                        label = stringResource(R.string.unit_sale_customer),
                        caption = stringResource(R.string.unit_sale_customer),
                        enabled = false,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    AppTextField(
                        value = state.unitLabel,
                        onValueChange = {},
                        label = stringResource(R.string.unit_sale_unit),
                        caption = stringResource(R.string.unit_sale_unit),
                        enabled = false,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    SearchableLedgerDropdown(
                        selectedLedger = state.customer,
                        onLedgerSelected = viewModel::onCustomerSelected,
                        searchLedgers = viewModel::searchCustomers,
                        label = stringResource(R.string.unit_sale_select_customer),
                    )
                    SearchableSelectDropdown(
                        selected = state.unit?.let { SelectorOption(it.id.toString(), it.label) },
                        onSelected = viewModel::onUnitSelected,
                        search = viewModel::searchUnits,
                        label = stringResource(R.string.unit_sale_select_unit),
                        placeholder = stringResource(R.string.unit_sale_search_hint),
                        emptyText = stringResource(R.string.unit_sale_no_unit),
                        minSearchChars = UnitSaleRepository.DDL_MIN_CHARS,
                    )
                }
                // Editable in both modes: a parking added, dropped or swapped is
                // the correction this screen is most often opened for.
                SearchableSelectDropdown(
                    selected = state.parking?.let { SelectorOption(it.id.toString(), it.label) },
                    onSelected = viewModel::onParkingSelected,
                    search = viewModel::searchParking,
                    label = stringResource(R.string.unit_sale_select_parking),
                    placeholder = stringResource(R.string.unit_sale_search_hint),
                    emptyText = stringResource(R.string.unit_sale_no_parking),
                    minSearchChars = UnitSaleRepository.DDL_MIN_CHARS,
                )
                // Who the flat is left to, named at booking (web
                // UnitSalePage.tsx:1036-1121). Not in an edit: that is done from
                // Sold Units, where it is changed afterwards too.
                if (!state.isEdit && state.customer != null) {
                    NomineePicker(
                        state = state,
                        onToggle = viewModel::onNomineeToggled,
                        onShare = viewModel::onNomineeShareChanged,
                    )
                }
            }

            StepCard(
                n = 2,
                title = stringResource(R.string.unit_sale_sec_charges),
                aside = stringResource(R.string.unit_sale_optional),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                    AppSelectDropdown(
                        label = stringResource(R.string.unit_sale_charge_type),
                        options = state.chargeTypes.map { SelectorOption(it.id.toString(), it.name) },
                        selected = state.selectedChargeType?.let { SelectorOption(it.id.toString(), it.name) },
                        onSelected = viewModel::onChargeTypeSelected,
                        modifier = Modifier.weight(1f),
                    )
                    AppTextField(
                        value = state.chargeAmount,
                        onValueChange = viewModel::onChargeAmountChange,
                        label = "0",
                        caption = stringResource(R.string.unit_sale_amount_tk),
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.weight(1f),
                    )
                }
                SecondaryButton(
                    text = stringResource(R.string.unit_sale_add_charge),
                    onClick = viewModel::addCharge,
                    enabled = state.canAddCharge,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (state.isEdit) {
                // Correcting a sale asks for none of the payment boxes: the
                // booking money is a receipt with its own number, already in
                // the buyer's hands and on the cash book. What an edit needs
                // instead is the date the sale is dated, a note, and the plain
                // facts that decide whether the figure below may move at all.
                StepCard(n = 3, title = stringResource(R.string.unit_sale_sec_edit)) {
                    PickerField(
                        label = stringResource(R.string.unit_sale_sale_date),
                        value = state.saleDate?.toDisplay() ?: "",
                        placeholder = stringResource(R.string.unit_sale_unchanged),
                        trailingIcon = Icons.Filled.DateRange,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            showSaleDatePicker(
                                context,
                                state.saleDate ?: SimpleDate.today(),
                                viewModel::onSaleDateSelected,
                            )
                        },
                    )
                    AppTextField(
                        value = state.note,
                        onValueChange = viewModel::onNoteChange,
                        label = stringResource(R.string.unit_sale_note_hint),
                        caption = stringResource(R.string.unit_sale_note),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    EditGuardsNotes(state.guards)
                    if (state.totalBelowReceived) {
                        Text(
                            text = stringResource(
                                R.string.unit_sale_total_below_received,
                                AmountFormat.format(state.received, 0),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.appColors.dangerText,
                        )
                    }
                }
            } else {
                StepCard(n = 3, title = stringResource(R.string.unit_sale_sec_payment)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                        AppSelectDropdown(
                            label = stringResource(R.string.unit_sale_payment_mode),
                            options = PAYMENT_MODES,
                            selected = state.paymentMode,
                            onSelected = viewModel::onPaymentModeSelected,
                            modifier = Modifier.weight(1f),
                        )
                        AppTextField(
                            value = state.receiptNo,
                            onValueChange = viewModel::onReceiptNoChange,
                            label = stringResource(R.string.unit_sale_receipt_no),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    AppTextField(
                        value = state.bookingAmount,
                        onValueChange = viewModel::onBookingAmountChange,
                        label = "0",
                        caption = stringResource(R.string.unit_sale_booking_tk),
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (state.bookingExceedsTotal) {
                        Text(
                            text = stringResource(R.string.unit_sale_booking_over_total),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.appColors.dangerText,
                        )
                    }

                    if (state.showBankFields) {
                        AppTextField(
                            value = state.referenceNo,
                            onValueChange = viewModel::onReferenceNoChange,
                            label = stringResource(R.string.unit_sale_check_no),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                            AppTextField(
                                value = state.bankName,
                                onValueChange = viewModel::onBankNameChange,
                                label = stringResource(R.string.unit_sale_bank_name),
                                modifier = Modifier.weight(1f),
                            )
                            AppTextField(
                                value = state.branchName,
                                onValueChange = viewModel::onBranchNameChange,
                                label = stringResource(R.string.unit_sale_branch_name),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            LinesTable(state = state, viewModel = viewModel)

            TotalsCard(state = state, onSave = viewModel::submit)

            state.message?.let { message ->
                Text(
                    text = message,
                    color = if (state.isError) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            }
        }
    }

    if (state.confirmParkingRemoval) {
        AppDialog(
            title = stringResource(R.string.unit_sale_remove_parking),
            confirmText = stringResource(R.string.unit_sale_remove),
            onConfirm = viewModel::confirmRemoveParking,
            onDismiss = viewModel::dismissRemoveParking,
            destructive = true,
            content = { Text(stringResource(R.string.unit_sale_remove_parking_confirm)) },
        )
    }
}

/** One numbered step of the sale, as a square card of its own (the web's Step). */
@Composable
private fun StepCard(
    n: Int,
    title: String,
    aside: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.field),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .background(MaterialTheme.appColors.primaryTint, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = n.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = AppFontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = AppFontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                aside?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            content()
        }
    }
}

/**
 * The sum, read top to bottom like a receipt: the total, what has come in, and
 * a large Due band — red while money is owed, green once paid in full — then
 * the button that commits it. On an edit the money is history: what matters is
 * what has come in and what is still owed on the corrected figure.
 */
@Composable
private fun TotalsCard(state: UnitSaleUiState, onSave: () -> Unit) {
    val dueShown = if (state.isEdit) state.editDue else state.due
    val (bandFill, bandInk) = when {
        dueShown > 0 -> MaterialTheme.appColors.dangerTint to MaterialTheme.appColors.dangerText
        state.total > 0 -> MaterialTheme.appColors.successTint to MaterialTheme.appColors.success
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurface
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TotalsRow(stringResource(R.string.unit_sale_grand_total), formatSigned(state.total))
            if (state.isEdit) {
                TotalsRow(stringResource(R.string.unit_sale_received), AmountFormat.format(state.received, 0))
            } else {
                TotalsRow(stringResource(R.string.unit_sale_booking), AmountFormat.format(state.bookingAmt.toDouble(), 0))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .background(bandFill)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.unit_sale_due),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = AppFontWeight.SemiBold,
                    color = bandInk,
                )
                Text(
                    text = formatSigned(dueShown),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = AppFontWeight.Bold,
                    color = bandInk,
                    maxLines = 1,
                )
            }
            PrimaryButton(
                text = stringResource(if (state.isEdit) R.string.unit_sale_update else R.string.unit_sale_save),
                onClick = onSave,
                enabled = state.canSubmit,
                isLoading = state.isSubmitting,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            )
            // A greyed Save says nothing on its own -- say what opens it.
            if (state.lines.isEmpty()) {
                Text(
                    text = stringResource(R.string.unit_sale_save_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun TotalsRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = AppFontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

/**
 * The plain facts that decide whether the figure may move: what has been
 * received, whether the voucher is approved (the one refusal the server
 * enforces), and the papers already issued — said rather than enforced, so the
 * clerk learns them while the figure is still in front of them.
 */
@Composable
private fun EditGuardsNotes(guards: SaleEditGuards?) {
    guards ?: return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(R.string.unit_sale_received_so_far, AmountFormat.format(guards.received, 0)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (guards.isApproved) {
            Text(
                text = stringResource(R.string.unit_sale_approved_warn),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.appColors.dangerText,
            )
        }
        if (guards.letterCount > 0 || guards.bookingFormCount > 0) {
            Text(
                text = stringResource(R.string.unit_sale_papers_issued, guards.letterCount, guards.bookingFormCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
        if (guards.installmentCount > 0) {
            Text(
                text = stringResource(R.string.unit_sale_installments_warn, guards.installmentCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
    }
}

private fun showSaleDatePicker(
    context: Context,
    initial: SimpleDate,
    onPicked: (SimpleDate) -> Unit,
) {
    showDatePicker(context, initial, onPicked)
}

/** The pricing table: Item | Linked | Amount | Action. */
@Composable
private fun LinesTable(state: UnitSaleUiState, viewModel: UnitSaleViewModel) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                HeaderCell(stringResource(R.string.unit_sale_col_item), Modifier.weight(0.26f))
                HeaderCell(stringResource(R.string.unit_sale_col_linked), Modifier.weight(0.32f))
                HeaderCell(stringResource(R.string.unit_sale_col_amount), Modifier.weight(0.26f), TextAlign.End)
                HeaderCell(stringResource(R.string.unit_sale_col_action), Modifier.weight(0.16f), TextAlign.Center)
            }
            HorizontalDivider(color = MaterialTheme.appColors.divider)

            if (state.lines.isEmpty()) {
                Text(
                    text = stringResource(R.string.unit_sale_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                )
            }

            state.lines.forEachIndexed { index, line ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.appColors.divider)
                LineRow(line = line, viewModel = viewModel)
                if (state.editingLineId == line.id) {
                    EditAmountRow(state = state, viewModel = viewModel)
                }
            }

            if (state.lines.isNotEmpty()) {
                HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.outline)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.unit_sale_grand_total), fontWeight = AppFontWeight.Bold)
                    Text(formatSigned(state.total), fontWeight = AppFontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun HeaderCell(text: String, modifier: Modifier, align: TextAlign = TextAlign.Start) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = AppFontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = align,
        modifier = modifier,
    )
}

@Composable
private fun LineRow(line: UnitSaleLine, viewModel: UnitSaleViewModel) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(0.26f)) {
            // The two locked lines are named by their type on screen; the
            // stored title (sent to the server) is left as it is.
            val title = when (line.type) {
                TYPE_UNIT_PRICE -> stringResource(R.string.unit_sale_item_unit_price)
                TYPE_PARKING -> stringResource(R.string.unit_sale_item_parking)
                else -> line.title
            }
            Text(title, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
            line.note?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            text = when (line.linkedKind) {
                "unit" -> stringResource(R.string.unit_sale_linked_unit, line.linkedLabel.orEmpty())
                "parking" -> stringResource(R.string.unit_sale_linked_parking, line.linkedLabel.orEmpty())
                else -> "-"
            },
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.32f),
        )
        Row(
            modifier = Modifier.weight(0.26f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (line.effect == "-") "(-) " else "(+) ",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = AmountFormat.format(abs(line.amount), 0),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = AppFontWeight.SemiBold,
                maxLines = 1,
            )
        }
        Row(
            modifier = Modifier.weight(0.16f),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (line.editMode == "LOCKED") {
                Icon(
                    Icons.Filled.Lock,
                    contentDescription = stringResource(R.string.unit_sale_locked),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(4.dp),
                )
                if (line.type == TYPE_PARKING) {
                    IconButton(onClick = viewModel::requestRemoveParking) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.unit_sale_remove_parking),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            } else {
                IconButton(onClick = { viewModel.startEditLine(line) }) {
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.unit_sale_edit_amount),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(onClick = { viewModel.removeLine(line) }) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.unit_sale_remove),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

/** The inline amount editor shown under the custom row being edited. */
@Composable
private fun EditAmountRow(state: UnitSaleUiState, viewModel: UnitSaleViewModel) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AppTextField(
            value = state.editDraft,
            onValueChange = viewModel::onEditDraftChange,
            label = "0",
            caption = stringResource(R.string.unit_sale_new_amount),
            keyboardType = KeyboardType.Decimal,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = viewModel::saveEditLine) {
            Icon(
                Icons.Filled.Check,
                contentDescription = stringResource(R.string.unit_sale_save_amount),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        IconButton(onClick = viewModel::cancelEditLine) {
            Icon(
                Icons.Filled.Close,
                contentDescription = stringResource(R.string.unit_sale_cancel),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The web's formatAmount: a leading "-" plus the absolute thousands figure. */
private fun formatSigned(value: Double): String =
    (if (value < 0) "-" else "") + AmountFormat.format(abs(value), 0)
