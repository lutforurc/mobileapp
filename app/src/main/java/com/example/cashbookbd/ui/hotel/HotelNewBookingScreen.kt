package com.example.cashbookbd.ui.hotel

import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.PillShape
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.showDatePicker
import com.example.cashbookbd.ui.theme.AppShape
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import com.example.cashbookbd.ui.theme.asTint
import com.example.cashbookbd.ui.theme.muted
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import com.example.cashbookbd.ui.components.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.hotel.HotelMenu
import com.example.cashbookbd.session.Permissions
import com.example.cashbookbd.data.repository.HotelAvailability
import com.example.cashbookbd.data.repository.HotelParty
import com.example.cashbookbd.data.repository.HotelReturningGuest
import com.example.cashbookbd.data.repository.HotelRepository
import com.example.cashbookbd.data.repository.HotelRoom
import com.example.cashbookbd.data.repository.HotelSeat
import com.example.cashbookbd.data.repository.HallAvailability
import com.example.cashbookbd.data.repository.HallRow
import com.example.cashbookbd.data.repository.HallSitting
import com.example.cashbookbd.data.repository.HallSittingPick
import com.example.cashbookbd.data.repository.HotelSetupRepository
import com.example.cashbookbd.data.repository.ReportRepository
import com.example.cashbookbd.ui.reports.model.BranchOption
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.LoadingOverlay
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.reports.PickerField
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val BOOKING_TYPES = listOf(
    SelectorOption("individual", "Individual"),
    SelectorOption("group", "Group"),
    // Corporate means the bill goes to a company and the money comes later.
    // The server refuses one without a party — with nobody named there is
    // nobody for the ageing report to chase — so picking it opens the company
    // box below rather than being left out of the list.
    SelectorOption("corporate", "Corporate"),
)

private val BOOKING_STATUSES = listOf(
    SelectorOption("hold", "Hold (tentative)"),
    SelectorOption("confirmed", "Confirmed"),
)

private val STAY_KINDS = listOf(
    SelectorOption("paid", "Paid — the ordinary stay"),
    SelectorOption("complimentary", "Complimentary — a guest given the room"),
    SelectorOption("house_use", "House use — the property's own people"),
)

/** How an advance was paid; each narrows the account list that follows. */
private val ADVANCE_METHODS = listOf(
    SelectorOption("cash", "Cash"),
    SelectorOption("bank", "Bank"),
    SelectorOption("card", "Card"),
    SelectorOption("mobile", "Mobile"),
)

data class HotelNewBookingUiState(
    val checkIn: SimpleDate = SimpleDate.today(),
    val checkOut: SimpleDate = SimpleDate.today().plusDays(1),

    /** The property (branch) the booking is for — web BookingFormScreen.tsx:226-235, 1290-1306. */
    val branches: List<BranchOption> = emptyList(),
    val branch: BranchOption? = null,

    /**
     * The hall sittings inside the stay, Arrival to Departure both included
     * (web BookingFormScreen.tsx:747-770). Null: the property has no halls or
     * no sittings — the section is simply not drawn.
     */
    val halls: HallAvailability? = null,
    /** Sittings taken: one hall, one day, one part of it. Never multiplied by the nights. */
    val pickedSittings: List<HallPick> = emptyList(),

    val isLoadingRooms: Boolean = false,
    val roomsError: String? = null,
    val availability: HotelAvailability? = null,

    /** Whole rooms picked, and beds picked — two lists, as the server wants. */
    val pickedRooms: Set<Long> = emptySet(),
    val pickedSeats: Set<Long> = emptySet(),

    val bookerName: String = "",
    val bookerMobile: String = "",
    val adults: String = "",
    val children: String = "",
    val bookingType: String = "individual",
    val status: String = "hold",
    val notes: String = "",

    /** paid / complimentary / house_use — behind hotel.booking.complimentary. */
    val stayKind: String = "paid",
    val stayKindReason: String = "",

    /** Corporate only: the company the bill is made out to, typed (web c5ea476f). */
    val companyName: String = "",

    /** What the property already knows about the mobile being typed. */
    val returning: HotelReturningGuest? = null,

    /**
     * May this person take money while booking? The same permission as
     * Folio → Receive (hotel.folio.bill), because an advance taken here is that
     * same receipt and voucher.
     */
    val canTakeMoney: Boolean = false,
    /** The company's cash and bank heads (`folio/tills`), loaded when first needed. */
    val tills: List<com.example.cashbookbd.data.repository.HotelTill> = emptyList(),

    // Money taken while booking — an ADVANCE, the same receipt Folio > Receive
    // writes. Empty amount means none.
    val advanceAmount: String = "",
    val advanceMethod: String = "cash",
    val advanceTillId: Long? = null,
    val advanceReference: String = "",

    val isSaving: Boolean = false,
    val message: String? = null,
    val saved: Boolean = false,
    val sessionExpired: Boolean = false,
) {
    val hasPicked: Boolean
        get() = pickedRooms.isNotEmpty() || pickedSeats.isNotEmpty() || pickedSittings.isNotEmpty()

    /** Arriving and leaving on the same date: a day booking — halls only (web BookingFormScreen.tsx:264-267). */
    val dayOnly: Boolean get() = checkIn.toApi() == checkOut.toApi()

    val chosenSittings: Set<String> get() = pickedSittings.map { it.key }.toSet()

    val isCorporate: Boolean get() = bookingType == "corporate"

    /**
     * ⚠️ An advance only with a new, charged booking. A complimentary or
     * house-use stay has nothing to take an advance against, and no room picked
     * means there is nothing to charge for.
     */
    val canTakeAdvance: Boolean
        get() = canTakeMoney && hasPicked && stayKind == "paid"

    val advance: Double get() = advanceAmount.trim().toDoubleOrNull() ?: 0.0

    /** Which accounts "How" offers: cash → cash heads, bank/card → bank, mobile → both. */
    val advanceSide: String?
        get() = when (advanceMethod) {
            "cash" -> "cash"
            "bank", "card" -> "bank"
            else -> null
        }

    val tillOptions: List<com.example.cashbookbd.data.repository.HotelTill>
        get() = tills.filter { advanceSide == null || it.side == advanceSide }

    /** The chosen till, or the first of the list while none has been picked. */
    val advanceTill: Long?
        get() = advanceTillId?.takeIf { id -> tillOptions.any { it.id == id } }
            ?: tillOptions.firstOrNull()?.id

    val canSave: Boolean
        get() = hasPicked && bookerName.isNotBlank() && !isSaving && !isLoadingRooms &&
            // Refused server-side anyway; said here so the button explains
            // itself rather than the save coming back with a sentence.
            (!isCorporate || companyName.isNotBlank()) &&
            (stayKind == "paid" || stayKindReason.isNotBlank()) &&
            (advance <= 0 || advanceTill != null)
}

class HotelNewBookingViewModel(
    private val repository: HotelRepository,
    private val canTakeMoney: Boolean = false,
    /** The same till list Folio → Receive reads; null when the caller cannot take money. */
    private val tillRepository: com.example.cashbookbd.data.repository.HotelFolioRepository? = null,
    private val hallRepository: HotelSetupRepository? = null,
    private val reportRepository: ReportRepository? = null,
    private val ownBranchId: Long? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HotelNewBookingUiState(canTakeMoney = canTakeMoney))
    val uiState: StateFlow<HotelNewBookingUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            // The user's own property, else the only/first one (web BookingFormScreen.tsx:329-335).
            reportRepository?.let { reports ->
                val loaded = hotelOpsLoadBranches(reports, ownBranchId)
                _uiState.update { it.copy(branches = loaded.branches, branch = loaded.selected) }
            }
            loadAvailability()
        }
        loadTills()
    }

    /** Another property: its rooms and halls are different ones, so the picks go. */
    fun onBranch(branch: BranchOption) {
        _uiState.update { it.copy(branch = branch, pickedSittings = emptyList()) }
        loadAvailability()
    }

    fun onCheckIn(date: SimpleDate) {
        _uiState.update { state ->
            // The stay has to be at least one night; pushing arrival past
            // departure moves departure rather than refusing the tap.
            // The same date twice is a day booking (halls only), so equal is kept.
            val out = if (date.toApi() > state.checkOut.toApi()) date.plusDays(1) else state.checkOut
            state.copy(checkIn = date, checkOut = out)
        }
        loadAvailability()
    }

    fun onCheckOut(date: SimpleDate) {
        _uiState.update { state ->
            if (date.toApi() < state.checkIn.toApi()) state else state.copy(checkOut = date)
        }
        loadAvailability()
    }

    fun loadAvailability() {
        val state = _uiState.value
        val from = state.checkIn.toApi()
        val to = state.checkOut.toApi()
        _uiState.update {
            // A new range invalidates what was picked under the old one — a
            // room free last week may be taken this week, and carrying the
            // tick over would post a booking the server has to refuse.
            it.copy(
                isLoadingRooms = !state.dayOnly,
                roomsError = null,
                pickedRooms = emptySet(),
                pickedSeats = emptySet(),
                // A sitting outside the new dates is no longer part of the stay.
                pickedSittings = it.pickedSittings.filter { p -> p.date in from..to },
                availability = if (state.dayOnly) null else it.availability,
            )
        }
        loadHalls(from, to)
        // A day booking: a room still needs a night, so the room read is not made.
        if (state.dayOnly) return
        viewModelScope.launch {
            val result = repository.fetchAvailability(from, to, branchId = state.branch?.id)
            when (result) {
                is Resource.Success -> _uiState.update {
                    it.copy(isLoadingRooms = false, availability = result.data)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isLoadingRooms = false,
                        roomsError = result.message,
                        availability = null,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    /**
     * The halls inside the same dates, in one read. Its failure is not the
     * room screen's: a property with no hall answers with a sentence, which is
     * swallowed, and the section is not drawn (web BookingFormScreen.tsx:747-770).
     */
    private fun loadHalls(from: String, to: String) {
        val repo = hallRepository ?: return
        val branchId = _uiState.value.branch?.id
        viewModelScope.launch {
            when (val r = repo.fetchHalls(branchId = branchId, date = from, dateTo = to)) {
                is Resource.Success -> _uiState.update { it.copy(halls = r.data) }
                is Resource.Error -> _uiState.update {
                    it.copy(halls = null, sessionExpired = it.sessionExpired || r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    /** One sitting on or off: free, or already ticked (web BookingFormScreen.tsx:886-910). */
    fun toggleSitting(hall: HallRow, cell: HallSitting) {
        _uiState.update { state ->
            val pick = HallPick(
                resourceId = hall.id,
                slotId = cell.slotId,
                date = hall.date,
                hall = hall.displayName,
                sitting = cell.slot,
                rent = hall.rent ?: 0.0,
            )
            when {
                pick.key in state.chosenSittings ->
                    state.copy(pickedSittings = state.pickedSittings.filterNot { it.key == pick.key })
                cell.isFree -> state.copy(pickedSittings = state.pickedSittings + pick)
                else -> state
            }
        }
    }

    fun clearSittings() = _uiState.update { it.copy(pickedSittings = emptyList()) }

    fun toggleRoom(room: HotelRoom) {
        // Rooms on screen during a reload belong to the previous dates.
        if (!room.isFree || _uiState.value.isLoadingRooms) return
        _uiState.update { state ->
            state.copy(
                pickedRooms = if (room.id in state.pickedRooms) {
                    state.pickedRooms - room.id
                } else {
                    state.pickedRooms + room.id
                },
                // Picking the whole room takes its beds with it, so a bed
                // ticked earlier is not bought twice.
                pickedSeats = state.pickedSeats - room.seats.map { it.id }.toSet(),
            )
        }
    }

    fun toggleSeat(room: HotelRoom, seat: HotelSeat) {
        if (!seat.isFree) return
        _uiState.update { state ->
            state.copy(
                pickedSeats = if (seat.id in state.pickedSeats) {
                    state.pickedSeats - seat.id
                } else {
                    state.pickedSeats + seat.id
                },
                pickedRooms = state.pickedRooms - room.id,
            )
        }
    }

    fun onBookerName(v: String) = _uiState.update { it.copy(bookerName = v) }

    private var guestLookup: Job? = null

    /**
     * Looks the number up as it is typed, so a returning guest is not asked
     * for their name again. Debounced, and only once there is enough of a
     * number to mean anything — every keystroke would otherwise be a request.
     */
    fun onBookerMobile(v: String) {
        _uiState.update { it.copy(bookerMobile = v) }
        guestLookup?.cancel()
        val digits = v.filter { it.isDigit() }
        if (digits.length < 6) {
            _uiState.update { it.copy(returning = null) }
            return
        }
        guestLookup = viewModelScope.launch {
            delay(400)
            val result = repository.findReturningGuest(v, _uiState.value.branch?.id)
            if (result is Resource.Success && result.data.found) {
                _uiState.update { state ->
                    state.copy(
                        returning = result.data,
                        // The name only where the clerk has not typed one:
                        // what is known is OFFERED, never written over them.
                        bookerName = state.bookerName.ifBlank { result.data.name },
                    )
                }
            } else {
                _uiState.update { it.copy(returning = null) }
            }
        }
    }

    // ---- The company a corporate bill is made out to --------------------

    fun onCompanyName(v: String) = _uiState.update { it.copy(companyName = v) }

    fun onAdults(v: String) = _uiState.update { it.copy(adults = v.filter { c -> c.isDigit() }) }
    fun onChildren(v: String) = _uiState.update { it.copy(children = v.filter { c -> c.isDigit() }) }
    fun onBookingType(option: SelectorOption) = _uiState.update { it.copy(bookingType = option.id) }
    fun onStatus(option: SelectorOption) = _uiState.update { it.copy(status = option.id) }
    fun onNotes(v: String) = _uiState.update { it.copy(notes = v) }
    fun onStayKind(kind: String) = _uiState.update { it.copy(stayKind = kind) }
    fun onStayKindReason(v: String) = _uiState.update { it.copy(stayKindReason = v.take(255)) }

    fun onAdvanceAmount(v: String) =
        _uiState.update { it.copy(advanceAmount = v.filter { c -> c.isDigit() || c == '.' }) }

    fun onAdvanceMethod(method: String) = _uiState.update {
        // A new way of paying is a new list of accounts: the old choice is
        // dropped, and the first of the new list is taken until one is picked.
        it.copy(advanceMethod = method, advanceTillId = null)
    }

    fun onAdvanceTill(option: SelectorOption) =
        _uiState.update { it.copy(advanceTillId = option.id.toLongOrNull()) }

    fun onAdvanceReference(v: String) = _uiState.update { it.copy(advanceReference = v.take(255)) }

    /**
     * The company's cash and bank heads, read once. Read only where money may
     * be taken — the endpoint is behind hotel.folio.bill.
     */
    private fun loadTills() {
        val repo = tillRepository ?: return
        if (!canTakeMoney) return
        viewModelScope.launch {
            when (val result = repo.fetchTills()) {
                is Resource.Success -> _uiState.update { it.copy(tills = result.data) }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        message = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun save() {
        val state = _uiState.value
        if (!state.canSave) return
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val result = repository.storeBooking(
                roomIds = state.pickedRooms.toList(),
                seatIds = state.pickedSeats.toList(),
                checkIn = state.checkIn.toApi(),
                checkOut = state.checkOut.toApi(),
                bookingType = state.bookingType,
                status = state.status,
                bookerName = state.bookerName,
                bookerMobile = state.bookerMobile,
                statedAdults = state.adults,
                statedChildren = state.children,
                notes = state.notes,
                billName = state.companyName.trim().takeIf { state.isCorporate },
                stayKind = state.stayKind,
                stayKindReason = state.stayKindReason,
                // Money on the booking travels in the booking's own transaction:
                // the booking and its advance stand or fall together. Absent
                // when nothing is taken, which is every booking before this.
                advanceAmount = state.advance.takeIf { it > 0 && state.canTakeAdvance },
                advanceMethod = state.advanceMethod,
                advanceTillId = state.advanceTill.takeIf { state.advance > 0 },
                advanceReference = state.advanceReference,
                branchId = state.branch?.id,
                sittings = state.pickedSittings.map { HallSittingPick(it.resourceId, it.date, it.slotId) },
            )
            when (result) {
                is Resource.Success -> _uiState.update {
                    it.copy(isSaving = false, message = result.data, saved = true)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isSaving = false,
                        message = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onMessageShown() = _uiState.update { it.copy(message = null) }
    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer {
                HotelNewBookingViewModel(
                    repository = ServiceLocator.provideHotelRepository(context.applicationContext),
                    canTakeMoney = Permissions.has(
                        ServiceLocator.provideSessionManager(context.applicationContext).permissions,
                        "hotel.folio.bill",
                    ),
                    tillRepository = com.example.cashbookbd.data.repository.HotelFolioRepository.get(
                        context.applicationContext,
                    ),
                    hallRepository = HotelSetupRepository.get(context.applicationContext),
                    reportRepository = ServiceLocator.provideReportRepository(context.applicationContext),
                    ownBranchId = ServiceLocator.provideSessionManager(context.applicationContext)
                        .state.value.settings?.branchId,
                )
            }
        }
    }
}

/**
 * Taking a booking — the telephone call.
 *
 * Dates first, because everything else depends on them: what is free is a
 * question about a range, not about a room. Then the rooms, drawn as tiles a
 * clerk taps; a room sold by the bed opens its beds instead, because the bed is
 * the inventory and the room is only how the beds are referred to.
 *
 * A tile that cannot be taken says WHY in words rather than merely greying
 * out — "sold by the bed" and "taken until Friday" are different problems with
 * different answers, and a single grey tile would say neither.
 */
@Composable
fun HotelNewBookingScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HotelNewBookingViewModel = viewModel(
        factory = HotelNewBookingViewModel.provideFactory(LocalContext.current),
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val sessionManager = remember { ServiceLocator.provideSessionManager(context) }
    val sessionState by sessionManager.state.collectAsStateWithLifecycle()
    // A free room is a discount by another name — behind its own permission,
    // read-only for a clerk who does not hold it.
    val canComplimentary = Permissions.hasAny(sessionState.permissions, listOf("hotel.booking.complimentary"))

    // The keyboard's Next walks the form the way Enter does on the web
    // (5e2a1d28): Name, Mobile, Adults, Children, then the boxes this booking
    // shows (Company Name, Why, the advance), and Notes last. Notes says Done,
    // which puts the keyboard away with Save Booking in reach. Built from what
    // is drawn, so a hidden box never swallows the step. Plain "move down"
    // would jump from Adults past Children, which sits beside it.
    val focusManager = LocalFocusManager.current
    val nameFocus = remember { FocusRequester() }
    val mobileFocus = remember { FocusRequester() }
    val adultsFocus = remember { FocusRequester() }
    val childrenFocus = remember { FocusRequester() }
    val companyFocus = remember { FocusRequester() }
    val whyFocus = remember { FocusRequester() }
    val advanceFocus = remember { FocusRequester() }
    val referenceFocus = remember { FocusRequester() }
    val notesFocus = remember { FocusRequester() }
    val enterOrder = listOfNotNull(
        nameFocus,
        mobileFocus,
        adultsFocus,
        childrenFocus,
        companyFocus.takeIf { state.isCorporate },
        whyFocus.takeIf { canComplimentary && state.bookingType != "walk_in" && state.stayKind != "paid" },
        advanceFocus.takeIf { state.canTakeAdvance },
        referenceFocus.takeIf { state.canTakeAdvance && state.advance > 0 },
        notesFocus,
    )
    fun walkFrom(from: FocusRequester) = KeyboardActions(onNext = {
        val to = enterOrder.getOrNull(enterOrder.indexOf(from) + 1)
        // A box scrolled out of the list is not composed and cannot take the
        // focus; fall back to the next thing down rather than stopping.
        if (to == null || runCatching { to.requestFocus() }.isFailure) {
            if (!focusManager.moveFocus(FocusDirection.Down)) focusManager.clearFocus()
        }
    })

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.onMessageShown()
        if (state.saved) navController.popBackStack()
    }

    AuthenticatedShell(
        title = "New Booking",
        currentRoute = Routes.HOTEL,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.field),
            ) {
                // Drawn only where there is a choice (web BookingFormScreen.tsx:1290-1306).
                if (state.branches.size > 1) {
                    item {
                        HotelOpsBranchPicker(
                            branches = state.branches,
                            selected = state.branch,
                            onSelected = viewModel::onBranch,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PickerField(
                            label = "Arrival",
                            value = state.checkIn.toDisplay(),
                            trailingIcon = Icons.Filled.DateRange,
                            modifier = Modifier.weight(1f),
                            onClick = { pickHotelDate(context, state.checkIn, viewModel::onCheckIn) },
                        )
                        PickerField(
                            label = "Departure",
                            value = state.checkOut.toDisplay(),
                            trailingIcon = Icons.Filled.DateRange,
                            modifier = Modifier.weight(1f),
                            onClick = { pickHotelDate(context, state.checkOut, viewModel::onCheckOut) },
                        )
                    }
                }

                if (state.dayOnly) {
                    item {
                        Text(
                            text = "Arriving and leaving on the same date — a day booking. Halls are shown below by shift; " +
                                "a room needs at least one night, so set Departure to a later date to book one.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.appColors.textOnScreenMuted,
                        )
                    }
                }

                state.availability?.let { availability ->
                    item {
                        // The night count and the two times together: the count
                        // is only honest while check-out comes before check-in,
                        // and a number that decides whether a room can be sold
                        // twice should not be invisible.
                        Text(
                            text = buildString {
                                append(availability.nights)
                                append(if (availability.nights == 1) " night · " else " nights · ")
                                append("${availability.freeCount} free")
                                if (availability.checkInTime.isNotBlank()) {
                                    append(" · in ${availability.checkInTime}, out ${availability.checkOutTime}")
                                }
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.appColors.textOnScreenMuted,
                        )
                    }
                }

                // First load only: a new date range keeps the rooms up under the overlay.
                if (state.isLoadingRooms && state.availability == null) {
                    item {
                        LoadingState()
                    }
                }

                state.roomsError?.let { error ->
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = error,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center,
                            )
                            LinkButton(text = "Retry", onClick = viewModel::loadAvailability)
                        }
                    }
                }

                val rooms = state.availability?.rooms.orEmpty()
                // The web's PropertyGrid, folded for a phone: each building, then
                // its floors top-down as bands of room blocks. A dormitory's beds
                // open under its floor, not inside a tile the size of a stamp.
                rooms.groupBy { it.buildingName }.forEach { (building, inBuilding) ->
                    if (building.isNotBlank()) {
                        item(key = "b-$building") {
                            Text(
                                text = "$building · ${inBuilding.size} rooms",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = AppFontWeight.Bold,
                                color = MaterialTheme.appColors.textOnScreenMuted,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                    // Top floor first, the way the building stands.
                    inBuilding.groupBy { it.floorName }.entries.reversed().forEach { (floor, list) ->
                        item(key = "f-$building-$floor") {
                            FloorBand(
                                floor = floor,
                                rooms = list,
                                pickedRooms = state.pickedRooms,
                                pickedSeats = state.pickedSeats,
                                onRoomTap = { viewModel.toggleRoom(it) },
                                onSeatTap = { room, seat -> viewModel.toggleSeat(room, seat) },
                            )
                        }
                    }
                }

                // The halls inside the same stay, picked per DAY and per sitting
                // (web BookingFormScreen.tsx:1633-1676). Drawn only where the
                // property has halls and sittings.
                val hallRows = state.halls?.halls.orEmpty()
                if (hallRows.isNotEmpty()) {
                    item(key = "halls-head") {
                        Column(modifier = Modifier.padding(top = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Halls and function spaces",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = AppFontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                if (state.pickedSittings.isNotEmpty()) {
                                    LinkButton(text = "Clear sittings", onClick = viewModel::clearSittings)
                                }
                            }
                            Text(
                                text = "sold by the sitting, not by the night",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.appColors.textOnScreenMuted,
                            )
                        }
                    }
                    items(hallRows.size, key = { i -> "hall-${hallRows[i].id}-${hallRows[i].date}" }) { i ->
                        HallCard(
                            hall = hallRows[i],
                            chosen = state.chosenSittings,
                            onToggle = viewModel::toggleSitting,
                            showDate = true,
                        )
                    }
                    if (state.pickedSittings.isNotEmpty()) {
                        item(key = "halls-picked") {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                state.pickedSittings.forEach { one ->
                                    Text(
                                        text = "${one.hall}, ${one.sitting} · ${onTheDay(one.date)} · ${hotelMoney(one.rent)}",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.hasPicked) {
                    item {
                        Text(
                            text = "Who is booking",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = AppFontWeight.Bold,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                    item {
                        AppTextField(
                            value = state.bookerName,
                            onValueChange = viewModel::onBookerName,
                            label = "Name",
                            keyboardActions = walkFrom(nameFocus),
                            imeAction = ImeAction.Next,
                            modifier = Modifier.fillMaxWidth().focusRequester(nameFocus),
                        )
                    }
                    item {
                        AppTextField(
                            value = state.bookerMobile,
                            onValueChange = viewModel::onBookerMobile,
                            label = "Mobile",
                            keyboardType = KeyboardType.Phone,
                            keyboardActions = walkFrom(mobileFocus),
                            imeAction = ImeAction.Next,
                            modifier = Modifier.fillMaxWidth().focusRequester(mobileFocus),
                        )
                    }
                    state.returning?.let { guest ->
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                // Said, not applied. A clerk who sees "3 stays,
                                // last 12/07/2026, 1 no-show" knows who is on
                                // the telephone, and what to ask for up front.
                                Text(
                                    text = buildString {
                                        append("Been here before — ")
                                        append(guest.stays)
                                        append(if (guest.stays == 1) " stay" else " stays")
                                        if (guest.lastStay.isNotBlank()) {
                                            append(", last ").append(guest.lastStay)
                                        }
                                        if (guest.noShows > 0) {
                                            append(", ").append(guest.noShows)
                                            append(if (guest.noShows == 1) " no-show" else " no-shows")
                                        }
                                        if (guest.owed > 0) {
                                            append(", owes ").append(hotelMoney(guest.owed))
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (guest.noShows > 0 || guest.owed > 0) {
                                        MaterialTheme.appColors.warning
                                    } else {
                                        MaterialTheme.appColors.success
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                LinkButton(
                                    text = "History",
                                    onClick = {
                                        navController.navigate(HotelMenu.guestProfile("", guest.mobile))
                                    },
                                )
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppTextField(
                                value = state.adults,
                                onValueChange = viewModel::onAdults,
                                label = "Adults",
                                keyboardType = KeyboardType.Number,
                                keyboardActions = walkFrom(adultsFocus),
                                imeAction = ImeAction.Next,
                                modifier = Modifier.weight(1f).focusRequester(adultsFocus),
                            )
                            AppTextField(
                                value = state.children,
                                onValueChange = viewModel::onChildren,
                                label = "Children",
                                keyboardType = KeyboardType.Number,
                                keyboardActions = walkFrom(childrenFocus),
                                imeAction = ImeAction.Next,
                                modifier = Modifier.weight(1f).focusRequester(childrenFocus),
                            )
                        }
                    }
                    item {
                        AppSelectDropdown(
                            label = "Booking Type",
                            options = BOOKING_TYPES,
                            selected = BOOKING_TYPES.firstOrNull { it.id == state.bookingType },
                            onSelected = viewModel::onBookingType,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (state.isCorporate) {
                        item {
                            // The bill — and the papers that follow it — are made
                            // out in this company's name, typed rather than picked
                            // (web c5ea476f).
                            AppTextField(
                                value = state.companyName,
                                onValueChange = viewModel::onCompanyName,
                                label = "Company Name",
                                keyboardActions = walkFrom(companyFocus),
                                imeAction = ImeAction.Next,
                                modifier = Modifier.fillMaxWidth().focusRequester(companyFocus),
                            )
                        }
                    }
                    item {
                        AppSelectDropdown(
                            label = "Status",
                            options = BOOKING_STATUSES,
                            selected = BOOKING_STATUSES.firstOrNull { it.id == state.status },
                            onSelected = viewModel::onStatus,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (canComplimentary && state.bookingType != "walk_in") {
                        item {
                            AppSelectDropdown(
                                label = "Stay",
                                options = STAY_KINDS,
                                selected = STAY_KINDS.firstOrNull { it.id == state.stayKind },
                                onSelected = { option -> viewModel.onStayKind(option.id) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (state.stayKind != "paid") {
                            item {
                                AppTextField(
                                    value = state.stayKindReason,
                                    onValueChange = viewModel::onStayKindReason,
                                    label = "Why",
                                    keyboardActions = walkFrom(whyFocus),
                                    imeAction = ImeAction.Next,
                                    modifier = Modifier.fillMaxWidth().focusRequester(whyFocus),
                                    caption = "Who it is for, or on whose word. A free room is a discount, and a discount needs a reason.",
                                )
                            }
                        }
                    }
                    if (state.canTakeAdvance) {
                        item {
                            Text(
                                text = "Advance (optional)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = AppFontWeight.Bold,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                        item {
                            AppTextField(
                                value = state.advanceAmount,
                                onValueChange = viewModel::onAdvanceAmount,
                                label = "0.00",
                                caption = "Advance amount",
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                                keyboardActions = walkFrom(advanceFocus),
                                imeAction = ImeAction.Next,
                                modifier = Modifier.fillMaxWidth().focusRequester(advanceFocus),
                            )
                        }
                        if (state.advance > 0) {
                            item {
                                AppSelectDropdown(
                                    label = "How",
                                    options = ADVANCE_METHODS,
                                    selected = ADVANCE_METHODS.firstOrNull {
                                        it.id == state.advanceMethod
                                    },
                                    onSelected = { viewModel.onAdvanceMethod(it.id) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            item {
                                val tillOptions = state.tillOptions.map {
                                    SelectorOption(it.id.toString(), it.label)
                                }
                                AppSelectDropdown(
                                    label = "Into which account",
                                    options = tillOptions,
                                    selected = state.advanceTill?.let { id ->
                                        tillOptions.firstOrNull { it.id == id.toString() }
                                    },
                                    onSelected = viewModel::onAdvanceTill,
                                    placeholder = if (tillOptions.isEmpty()) {
                                        if (state.advanceSide == "cash") {
                                            "No cash account set up"
                                        } else {
                                            "No bank account set up"
                                        }
                                    } else {
                                        "Pick one"
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            item {
                                AppTextField(
                                    value = state.advanceReference,
                                    onValueChange = viewModel::onAdvanceReference,
                                    label = "bKash TrxID, cheque no…",
                                    caption = "Reference",
                                    keyboardActions = walkFrom(referenceFocus),
                                    imeAction = ImeAction.Next,
                                    modifier = Modifier.fillMaxWidth().focusRequester(referenceFocus),
                                )
                            }
                            item {
                                Text(
                                    text = "Saved with the booking as an advance receipt " +
                                        "(Cash/Bank Dr., Advance Against Booking Cr.) — money " +
                                        "held, not income, until the nights are billed.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.appColors.textOnScreenMuted,
                                )
                            }
                        }
                    }
                    item {
                        AppTextField(
                            value = state.notes,
                            onValueChange = viewModel::onNotes,
                            label = "Notes",
                            imeAction = ImeAction.Done,
                            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                            modifier = Modifier.fillMaxWidth().focusRequester(notesFocus),
                        )
                    }
                    item {
                        PrimaryButton(
                            text = "Save Booking",
                            onClick = viewModel::save,
                            enabled = state.canSave,
                            isLoading = state.isSaving,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            LoadingOverlay(state.isLoadingRooms && state.availability != null)
            SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
        }
    }
}

/** "5th Floor" -> "5F", "Ground Floor" -> "G"; anything else stays as written. */
private fun shortFloor(name: String): String {
    if (name.isBlank()) return "—"
    if ("ground" in name.lowercase()) return "G"
    val digits = Regex("-?\\d+").find(name)?.value ?: return name
    return if (digits.startsWith("-")) "B${digits.drop(1)}" else "${digits}F"
}

/** One floor: its marker on the left, its rooms as blocks wrapping on the right. */
@Composable
private fun FloorBand(
    floor: String,
    rooms: List<HotelRoom>,
    pickedRooms: Set<Long>,
    pickedSeats: Set<Long>,
    onRoomTap: (HotelRoom) -> Unit,
    onSeatTap: (HotelRoom, HotelSeat) -> Unit,
) {
    var openBeds by remember { mutableStateOf<Long?>(null) }
    val accent = MaterialTheme.colorScheme.primary
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.asTint())
            .drawBehind { drawRect(accent, size = androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height)) }
            .padding(start = 9.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier.width(44.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(shortFloor(floor), style = MaterialTheme.typography.titleMedium, fontWeight = AppFontWeight.Bold, color = accent)
                Text(
                    "${rooms.size} ${if (rooms.size == 1) "room" else "rooms"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.appColors.textMuted,
                )
            }
            // Three equal blocks to a line, stretched to the full width; a short
            // last line keeps its blocks the same size as the rest.
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rooms.chunked(3).forEach { line ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        line.forEach { room ->
                            RoomBlock(
                                room = room,
                                picked = room.id in pickedRooms || room.seats.any { it.id in pickedSeats },
                                open = openBeds == room.id,
                                modifier = Modifier.weight(1f),
                                onTap = {
                                    // Sold by the bed: the tile opens its beds instead of
                                    // taking the whole room, which is not on offer.
                                    if (room.sellsSeats) {
                                        openBeds = if (openBeds == room.id) null else room.id
                                    } else if (room.isFree || room.id in pickedRooms) {
                                        onRoomTap(room)
                                    }
                                },
                            )
                        }
                        repeat(3 - line.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        val bedsOf = rooms.firstOrNull { it.id == openBeds }
        if (bedsOf != null) {
            Text(
                "Beds in ${bedsOf.displayName} — pick the ones you want",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.appColors.textMuted,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            )
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                bedsOf.seats.forEach { seat ->
                    SeatChip(seat = seat, picked = seat.id in pickedSeats, onTap = { onSeatTap(bedsOf, seat) })
                }
            }
        }
    }
}

/**
 * One room as a block, as on the web: the number, its state badge, and the
 * beds as pips. Tinted by what the room is doing for these dates; a picked
 * room wears a thick ring and a tick.
 */
@Composable
private fun RoomBlock(room: HotelRoom, picked: Boolean, open: Boolean, onTap: () -> Unit, modifier: Modifier = Modifier) {
    val colour = stateColor(room.state)
    val marked = picked || open
    val ring = if (marked) MaterialTheme.colorScheme.primary else colour
    val ink = MaterialTheme.appColors.text
    Column(
        modifier = modifier
            .clip(AppShape)
            .background(colour.asTint())
            .border(if (marked) 2.dp else 1.dp, ring, AppShape)
            .clickable(onClick = onTap)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                room.code.ifBlank { room.displayName },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = AppFontWeight.Bold,
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (picked) {
                Icon(Icons.Filled.Check, contentDescription = "Picked", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            } else {
                Text(roomBadge(room), style = MaterialTheme.typography.labelSmall, fontWeight = AppFontWeight.Bold, color = ink.muted())
            }
        }
        val beds = room.beds.coerceAtLeast(0)
        if (beds > 8) {
            Text("$beds beds", style = MaterialTheme.typography.labelSmall, color = ink.muted())
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(beds) { Box(Modifier.size(width = 3.dp, height = 8.dp).background(ink.muted(), PillShape)) }
                if (beds == 0) Box(Modifier.height(8.dp))
            }
        }
    }
}

private fun roomBadge(room: HotelRoom): String = when (room.state) {
    "free" -> "FREE"
    "part" -> "PART"
    "booked" -> "BKD"
    "in_house", "checked_in" -> "IN"
    "closed" -> "OFF"
    else -> room.state.take(4)
}

@Composable
private fun SeatChip(seat: HotelSeat, picked: Boolean, onTap: () -> Unit) {
    val background = when {
        picked -> MaterialTheme.appColors.success
        seat.isFree -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.appColors.danger
    }
    Box(
        modifier = Modifier
            .clip(AppShape)
            .background(background)
            .then(if (seat.isFree) Modifier.clickable(onClick = onTap) else Modifier)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = buildString {
                append(seat.label)
                seat.rent?.let { append(" · ").append(it.toLong()) }
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (picked || !seat.isFree) {
                MaterialTheme.appColors.textOnAccent
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

@Composable
private fun stateColor(state: String) = when (state) {
    "free" -> MaterialTheme.appColors.success
    "part" -> MaterialTheme.appColors.warning
    "booked" -> MaterialTheme.appColors.info
    "in_house", "checked_in" -> MaterialTheme.appColors.danger
    else -> MaterialTheme.appColors.textMuted
}

private fun pickHotelDate(context: Context, initial: SimpleDate, onPicked: (SimpleDate) -> Unit) {
    showDatePicker(context, initial, onPicked)
}
