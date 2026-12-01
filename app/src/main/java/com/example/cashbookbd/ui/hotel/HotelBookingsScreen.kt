package com.example.cashbookbd.ui.hotel

import android.app.DatePickerDialog
import android.content.Context
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Card
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.core.DateFormat
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.HotelBookingRow
import com.example.cashbookbd.data.repository.HotelRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.hotel.HotelMenu
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.session.Permissions
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.reports.PickerField
import com.example.cashbookbd.ui.reports.ReportColWidth
import com.example.cashbookbd.ui.reports.ReportColumn
import com.example.cashbookbd.ui.reports.ReportTable
import com.example.cashbookbd.ui.reports.ReportTableCell
import com.example.cashbookbd.ui.reports.cellText
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the list is of: stays, the walk-in meals, or everything sold. */
private val KINDS = listOf(
    "stay" to "Stays",
    "walk_in" to "Walk-in meals",
    "all" to "Everything",
)

/** The status filter, in the order the desk thinks about them. */
private val STATUSES = listOf(
    "" to "All",
    "hold" to "Hold",
    "confirmed" to "Confirmed",
    "checked_in" to "In House",
    "checked_out" to "Checked Out",
    "cancelled" to "Cancelled",
    "no_show" to "No-show",
)

data class HotelBookingsUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val rows: List<HotelBookingRow> = emptyList(),
    val status: String = "",
    val search: String = "",
    /**
     * The arrival range. Cut by ARRIVAL rather than by overlap: the question
     * this list is asked is who is coming between two days, not which stays
     * happen to touch them. Either end alone is a real filter, so both start
     * empty and either may be set on its own.
     */
    val dateFrom: SimpleDate? = null,
    val dateTo: SimpleDate? = null,
    /** stay (rooms and halls) / walk_in (the meals alone) / all. */
    val kind: String = "stay",
    val currentPage: Int = 1,
    val lastPage: Int = 1,
    val total: Int = 0,
    val sessionExpired: Boolean = false,
)

class HotelBookingsViewModel(
    private val repository: HotelRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HotelBookingsUiState())
    val uiState: StateFlow<HotelBookingsUiState> = _uiState.asStateFlow()

    init {
        load(page = 1)
    }

    fun onStatus(value: String) {
        _uiState.update { it.copy(status = value) }
        load(page = 1)
    }

    fun onSearchChange(value: String) = _uiState.update { it.copy(search = value) }

    fun onDateFrom(date: SimpleDate?) {
        _uiState.update { it.copy(dateFrom = date) }
        load(page = 1)
    }

    fun onDateTo(date: SimpleDate?) {
        _uiState.update { it.copy(dateTo = date) }
        load(page = 1)
    }

    fun onKind(value: String) {
        _uiState.update { it.copy(kind = value) }
        load(page = 1)
    }

    fun clearDates() {
        _uiState.update { it.copy(dateFrom = null, dateTo = null) }
        load(page = 1)
    }

    fun search() = load(page = 1)

    fun goToPage(page: Int) = load(page)

    private fun load(page: Int) {
        val state = _uiState.value
        if (state.isLoading) return
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val result = repository.fetchBookings(
                status = state.status.takeIf { it.isNotBlank() },
                search = state.search,
                page = page,
                dateFrom = state.dateFrom?.toApi(),
                dateTo = state.dateTo?.toApi(),
                kind = state.kind,
            )
            when (result) {
                is Resource.Success -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        rows = result.data.rows,
                        currentPage = result.data.currentPage,
                        lastPage = result.data.lastPage,
                        total = result.data.total,
                    )
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer {
                HotelBookingsViewModel(
                    repository = ServiceLocator.provideHotelRepository(context.applicationContext),
                )
            }
        }
    }
}

/**
 * The bookings list — the screen the front desk opens every day.
 *
 * What this answers is the question asked at the counter twenty times a day —
 * who is coming, who is in, and which hold is about to lapse — and each row
 * opens onto the acts that follow: the arrival, the bill, check-out, cancel.
 */
@Composable
fun HotelBookingsScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HotelBookingsViewModel = viewModel(
        factory = HotelBookingsViewModel.provideFactory(LocalContext.current),
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val sessionManager = remember { ServiceLocator.provideSessionManager(context) }
    val sessionState by sessionManager.state.collectAsStateWithLifecycle()
    // Recording an arrival is its own permission: the booking is taken by
    // whoever answers the telephone, the arrival by whoever is at the desk.
    val canAllot = Permissions.has(sessionState.permissions, "hotel.booking.allot")
    // Ending a stay and calling one off are each their own permission too.
    val canCheckOut = Permissions.has(sessionState.permissions, "hotel.booking.checkout")
    val canCancel = Permissions.has(sessionState.permissions, "hotel.booking.cancel")
    // The hold column counts down, so it is recomputed once a minute — the
    // words change ("45 min left"), and a list nobody refreshes would still
    // say an hour when the beds had gone back.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            now = System.currentTimeMillis()
        }
    }

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    AuthenticatedShell(
        title = "Bookings",
        currentRoute = Routes.HOTEL,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                STATUSES.forEach { (value, label) ->
                    FilterChip(
                        selected = state.status == value,
                        onClick = { viewModel.onStatus(value) },
                        label = { Text(label) },
                    )
                }
            }
            AppTextField(
                value = state.search,
                onValueChange = viewModel::onSearchChange,
                label = "Booking no, name or mobile",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PrimaryButton(
                    text = "Search",
                    onClick = viewModel::search,
                    isLoading = state.isLoading,
                    modifier = Modifier.weight(1f),
                )
                SecondaryButton(
                    text = "New",
                    onClick = { navController.navigate(Routes.HOTEL_NEW_BOOKING) },
                    modifier = Modifier.weight(1f),
                )
                // A meal sold to somebody who is not staying: no room, no
                // nights — a bill to put charges on.
                SecondaryButton(
                    text = "Walk-in",
                    onClick = { navController.navigate(HotelMenu.ROUTE_WALK_IN) },
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PickerField(
                    label = "Arriving from",
                    value = state.dateFrom?.toDisplay().orEmpty(),
                    trailingIcon = Icons.Filled.DateRange,
                    placeholder = "Any",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        pickBookingDate(context, state.dateFrom, viewModel::onDateFrom)
                    },
                )
                PickerField(
                    label = "to",
                    value = state.dateTo?.toDisplay().orEmpty(),
                    trailingIcon = Icons.Filled.DateRange,
                    placeholder = "Any",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        pickBookingDate(context, state.dateTo, viewModel::onDateTo)
                    },
                )
                if (state.dateFrom != null || state.dateTo != null) {
                    LinkButton(text = "Clear", onClick = viewModel::clearDates)
                }
            }
            // Meals sold to somebody who is not staying are off this list
            // unless asked for: a restaurant serves more people in a fortnight
            // than the rooms take in a year, and the desk would be paging past
            // lunches to find who is arriving tonight.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                KINDS.forEach { (value, label) ->
                    FilterChip(
                        selected = state.kind == value,
                        onClick = { viewModel.onKind(value) },
                        label = { Text(label) },
                    )
                }
            }

            when {
                state.error != null -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = state.error!!,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    LinkButton(text = "Retry", onClick = viewModel::search)
                }

                state.isLoading && state.rows.isEmpty() -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }

                else -> Box(modifier = Modifier.weight(1f)) {
                    if (state.rows.isEmpty()) {
                        Text(
                            "No booking found",
                            color = MaterialTheme.appColors.textOnScreenMuted,
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                            textAlign = TextAlign.Center,
                        )
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(state.rows, key = { it.id }) { r ->
                            BookingCard(
                                r = r,
                                now = now,
                                canAllot = canAllot,
                                canCheckOut = canCheckOut,
                                canCancel = canCancel,
                                onEdit = { navController.navigate(HotelMenu.edit(r.id)) },
                                onAllot = { navController.navigate(Routes.hotelAllotment(r.id)) },
                                onBill = { navController.navigate(HotelMenu.folio(r.id)) },
                                onCheckOut = { navController.navigate(HotelMenu.checkOut(r.id)) },
                                onCancel = { navController.navigate(HotelMenu.cancel(r.id)) },
                                onNoShow = { navController.navigate(HotelMenu.noShow(r.id)) },
                                onMove = { navController.navigate(HotelMenu.moveRoom(r.id)) },
                                onHistory = { navController.navigate(HotelMenu.guestProfile("", r.bookerMobile)) },
                            )
                        }
                    }
                    // The table stays put while the next page loads — a list
                    // that vanishes on every page turn is a list nobody trusts.
                    if (state.isLoading) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) { CircularProgressIndicator() }
                    }
                }
            }

            if (state.lastPage > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LinkButton(
                        text = "Previous",
                        onClick = { viewModel.goToPage(state.currentPage - 1) },
                        enabled = state.currentPage > 1 && !state.isLoading,
                    )
                    Text(
                        text = "Page ${state.currentPage} of ${state.lastPage} · ${state.total} bookings",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.appColors.textOnScreenMuted,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                    )
                    LinkButton(
                        text = "Next",
                        onClick = { viewModel.goToPage(state.currentPage + 1) },
                        enabled = state.currentPage < state.lastPage && !state.isLoading,
                    )
                }
            }
        }
    }
}

/**
 * One booking as a card: who and the status on top, the stay and the party
 * under it, a hold's countdown where there is one, and the desk's actions as
 * a wrapping row at the foot. Fits any width — nothing scrolls sideways.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BookingCard(
    r: HotelBookingRow,
    now: Long,
    canAllot: Boolean,
    canCheckOut: Boolean,
    canCancel: Boolean,
    onEdit: () -> Unit,
    onAllot: () -> Unit,
    onBill: () -> Unit,
    onCheckOut: () -> Unit,
    onCancel: () -> Unit,
    onNoShow: () -> Unit,
    onMove: () -> Unit,
    onHistory: () -> Unit,
) {
    val muted = MaterialTheme.appColors.textMuted
    val danger = MaterialTheme.appColors.danger
    val warning = MaterialTheme.appColors.warning
    val walkIn = r.bookingType == "walk_in"
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            // The web's columns, top to bottom: # and Booking, Status beside
            // them; then Booking Information and Holds side by side.
            Row(verticalAlignment = Alignment.Top) {
                if (r.serialNo > 0) {
                    Text(
                        "${r.serialNo}",
                        style = MaterialTheme.typography.labelSmall,
                        color = muted,
                        modifier = Modifier.padding(end = 8.dp, top = 2.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    // The number reads as a link, as on the web; it opens the booking.
                    Text(
                        r.bookingNo,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = AppFontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                        maxLines = 1,
                        modifier = Modifier.clickable(onClick = onEdit),
                    )
                    // The name opens the guest's history where there is a mobile to find them by.
                    Text(
                        r.bookerName.ifBlank { "-" },
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        modifier = if (r.bookerMobile.isNotBlank()) Modifier.clickable(onClick = onHistory) else Modifier,
                    )
                }
                // Status: the chip, then what it is waiting for, then a free stay.
                Column(horizontalAlignment = Alignment.End) {
                    HotelStatusChip(status = r.status, guestsCount = r.guestsCount)
                    if (r.status == "hold") {
                        val words = holdCountdown(r.holdUntil, now)
                        Text(
                            words.text,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = AppFontWeight.Bold,
                            color = when (words.tone) {
                                HoldTone.LAPSED -> danger
                                HoldTone.URGENT -> warning
                                else -> muted
                            },
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    if (r.stayKind.isNotBlank() && r.stayKind != "paid") {
                        Text(
                            if (r.stayKind == "house_use") "House use" else "Complimentary",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = AppFontWeight.SemiBold,
                            color = warning,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.appColors.divider)

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Booking Information", style = MaterialTheme.typography.labelSmall, color = muted)
                    if (walkIn) {
                        // A meal, not a stay: the day it was served, and no room.
                        Text(DateFormat.dayMonthYear(r.checkInDate), style = MaterialTheme.typography.bodySmall)
                        Text("Walk-in, no room", style = MaterialTheme.typography.labelSmall, color = muted)
                    } else {
                        Text(
                            "${DateFormat.dayMonthYear(r.checkInDate)} → ${DateFormat.dayMonthYear(r.checkOutDate)}",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                        )
                        Text(
                            buildString {
                                append(if (r.nights == 1) "1 night" else "${r.nights} nights")
                                if (r.bookingDate.isNotBlank()) append(" (Booked on: ${DateFormat.dayMonthYear(r.bookingDate)})")
                            },
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                // Holds: rooms and hall sittings said separately, guests under
                // the rooms, a hall's seats under the hall.
                Column(horizontalAlignment = Alignment.End) {
                    Text("Holds", style = MaterialTheme.typography.labelSmall, color = muted)
                    val rooms = r.roomsHeld
                    val sittings = r.sittingsHeld
                    if (rooms > 0) {
                        Text("$rooms ${if (rooms == 1) "Room" else "Rooms"}", style = MaterialTheme.typography.bodySmall)
                        if (r.statedAdults > 0) {
                            Text(
                                "${r.statedAdults}${if (r.statedChildren > 0) " + ${r.statedChildren}" else ""} Guest",
                                style = MaterialTheme.typography.labelSmall,
                                color = muted,
                            )
                        }
                    }
                    if (sittings > 0) {
                        Text(
                            "$sittings ${if (sittings == 1) "Hall Room" else "Hall Rooms"}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = AppFontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (r.hallSeats > 0) {
                            Text("${r.hallSeats} Seats", style = MaterialTheme.typography.labelSmall, color = muted)
                        }
                    }
                    if (rooms == 0 && sittings == 0) Text("-", style = MaterialTheme.typography.bodySmall)
                }
            }

            // The doors off a booking, in the order the desk uses them; Cancel
            // last because nobody wants it pressed by accident. A closed one has none.
            val closed = r.status == "cancelled" || r.status == "expired" || r.status == "no_show"
            if (!closed) {
                val open = r.status == "hold" || r.status == "confirmed" || r.status == "checked_in"
                // The web's row of icon buttons, folded into one menu: the same
                // icons, each with its word, in the order the desk uses them.
                val actions = buildList {
                    if (r.status != "checked_out") add(BookingAction("Edit", Icons.Filled.Edit, onEdit))
                    if (canAllot && open && !walkIn) {
                        if (r.status == "checked_in") add(BookingAction("Guests", Icons.Filled.People, onAllot))
                        else add(BookingAction("Check in", Icons.AutoMirrored.Filled.Login, onAllot))
                    }
                    add(BookingAction("Bill", Icons.Filled.Description, onBill))
                    if (canCheckOut && r.status == "checked_in") add(BookingAction("Check out", Icons.AutoMirrored.Filled.Logout, onCheckOut))
                    if (open && !walkIn) add(BookingAction("Move", Icons.Filled.OpenWith, onMove))
                    if (r.bookerMobile.isNotBlank()) add(BookingAction("History", Icons.Filled.History, onHistory))
                    // Offered only where the server would accept it: confirmed,
                    // not a walk-in, nobody recorded, the arrival night over.
                    if (canCancel && r.status == "confirmed" && !walkIn &&
                        r.guestsCount == 0 && r.checkInDate.take(10) < SimpleDate.today().toApi()
                    ) {
                        add(BookingAction("No-show", Icons.Filled.PersonOff, onNoShow, warning))
                    }
                    // Last, so nobody presses it by accident.
                    if (canCancel && r.status != "checked_out") add(BookingAction("Cancel", Icons.Filled.Cancel, onCancel, danger))
                }
                var menuOpen by remember { mutableStateOf(false) }
                Box(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.CenterEnd) {
                    SecondaryButton(text = "Actions ▾", onClick = { menuOpen = true })
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        actions.forEach { a ->
                            DropdownMenuItem(
                                text = { Text(a.label, color = a.tint ?: MaterialTheme.colorScheme.onSurface) },
                                leadingIcon = {
                                    Icon(a.icon, contentDescription = null, tint = a.tint ?: MaterialTheme.colorScheme.primary)
                                },
                                onClick = {
                                    menuOpen = false
                                    a.onClick()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The range pickers, which may also be cleared — hence the nullable initial. */
private fun pickBookingDate(
    context: Context,
    initial: SimpleDate?,
    onPicked: (SimpleDate) -> Unit,
) {
    val start = initial ?: SimpleDate.today()
    DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            onPicked(SimpleDate(year = year, month = month + 1, day = dayOfMonth))
        },
        start.year,
        start.month - 1,
        start.day,
    ).show()
}

private data class BookingAction(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val onClick: () -> Unit,
    val tint: androidx.compose.ui.graphics.Color? = null,
)
