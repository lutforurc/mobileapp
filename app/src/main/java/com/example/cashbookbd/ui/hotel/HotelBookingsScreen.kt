package com.example.cashbookbd.ui.hotel

import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.components.showDatePicker
import android.content.Context
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.example.cashbookbd.ui.theme.asTint
import com.example.cashbookbd.ui.theme.brand
import com.example.cashbookbd.ui.theme.accents
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.filled.Bed
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.MoreVert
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
import com.example.cashbookbd.ui.components.Card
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
import com.example.cashbookbd.ui.components.FilterChip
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
    /** The property — this module's branch (web BookingsScreen.tsx:508, 614-624, 1278-1291). */
    val branches: List<com.example.cashbookbd.ui.reports.model.BranchOption> = emptyList(),
    val branch: com.example.cashbookbd.ui.reports.model.BranchOption? = null,
    /** The row whose Booking Details dialog is open (web BookingsScreen.tsx:593-596). */
    val detailsOf: HotelBookingRow? = null,
    val currentPage: Int = 1,
    val lastPage: Int = 1,
    val total: Int = 0,
    val sessionExpired: Boolean = false,
)

class HotelBookingsViewModel(
    private val repository: HotelRepository,
    settled: Boolean = false,
    private val reportRepository: com.example.cashbookbd.data.repository.ReportRepository? = null,
    private val ownBranchId: Long? = null,
) : ViewModel() {

    // Settled Booking List (web ec32a5d7): checked out with nothing owed. The
    // server keeps those out of every other status and serves them on "settled".
    private val _uiState = MutableStateFlow(HotelBookingsUiState(status = if (settled) "settled" else ""))
    val uiState: StateFlow<HotelBookingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            // The user's own property, else the first (web BookingsScreen.tsx:614-624).
            reportRepository?.let { reports ->
                val loaded = hotelOpsLoadBranches(reports, ownBranchId)
                _uiState.update { it.copy(branches = loaded.branches, branch = loaded.selected) }
            }
            load(page = 1)
        }
    }

    fun onBranch(branch: com.example.cashbookbd.ui.reports.model.BranchOption) {
        _uiState.update { it.copy(branch = branch) }
        load(page = 1)
    }

    fun openDetails(row: HotelBookingRow) = _uiState.update { it.copy(detailsOf = row) }
    fun closeDetails() = _uiState.update { it.copy(detailsOf = null) }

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
                branchId = state.branch?.id,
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
        fun provideFactory(context: Context, settled: Boolean = false) = viewModelFactory {
            initializer {
                HotelBookingsViewModel(
                    repository = ServiceLocator.provideHotelRepository(context.applicationContext),
                    settled = settled,
                    reportRepository = ServiceLocator.provideReportRepository(context.applicationContext),
                    ownBranchId = ServiceLocator.provideSessionManager(context.applicationContext)
                        .state.value.settings?.branchId,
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
    /** The Settled Booking List: the same list, fixed on settled stays. */
    settled: Boolean = false,
    viewModel: HotelBookingsViewModel = viewModel(
        key = if (settled) "hotel-bookings-settled" else "hotel-bookings",
        factory = HotelBookingsViewModel.provideFactory(LocalContext.current, settled),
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
        title = if (settled) "Settled Booking List" else "Bookings",
        currentRoute = Routes.HOTEL,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Property leads the filters, drawn only where there is a choice (web BookingsScreen.tsx:1278-1291).
            HotelOpsBranchPicker(
                branches = state.branches,
                selected = state.branch,
                onSelected = viewModel::onBranch,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            )
            if (!settled) Row(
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
                ) { LoadingState() }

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
                        verticalArrangement = Arrangement.spacedBy(Spacing.field),
                    ) {
                        items(state.rows, key = { it.id }) { r ->
                            BookingCard(
                                r = r,
                                now = now,
                                canAllot = canAllot,
                                canCheckOut = canCheckOut,
                                canCancel = canCancel,
                                onEdit = { navController.navigate(HotelMenu.edit(r.id)) },
                                onDetails = { viewModel.openDetails(r) },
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
                        ) { LoadingState() }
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

    state.detailsOf?.let { row ->
        // The bill button only where the row itself offers Bill (web BookingsScreen.tsx:1533-1544).
        val dead = row.status == "cancelled" || row.status == "expired" || row.status == "no_show"
        HotelBookingDetailsDialog(
            row = row,
            onOpenBill = if (dead) null else ({ navController.navigate(HotelMenu.folio(row.id)) }),
            onDismiss = viewModel::closeDetails,
        )
    }
}

/**
 * One booking as a card, carrying the web list's columns: # and Booking with
 * the Status beside them, then Booking Information and Holds. A stripe down
 * the left in the status colour lets a long list be read by colour; the
 * desk's actions sit behind the ⋮ in the corner, with the web's icons.
 */
@Composable
private fun BookingCard(
    r: HotelBookingRow,
    now: Long,
    canAllot: Boolean,
    canCheckOut: Boolean,
    canCancel: Boolean,
    onEdit: () -> Unit,
    onDetails: () -> Unit,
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
    val stripe = hotelStatusColor(r.status)
    val primary = MaterialTheme.colorScheme.primary

    val closed = r.status == "cancelled" || r.status == "expired" || r.status == "no_show"
    val open = r.status == "hold" || r.status == "confirmed" || r.status == "checked_in"
    // The web's row of icon buttons, folded into one menu: the same icons,
    // each with its word, in the order the desk uses them; Cancel last.
    val actions = if (closed) emptyList() else buildList {
        if (r.status != "checked_out") add(BookingAction("Edit", Icons.Filled.Edit, onEdit))
        if (canAllot && open && !walkIn) {
            if (r.status == "checked_in") add(BookingAction("Guests", Icons.Filled.People, onAllot))
            else add(BookingAction("Check in", Icons.AutoMirrored.Filled.Login, onAllot))
        }
        add(BookingAction("Bill", Icons.Filled.Description, onBill))
        if (canCheckOut && r.status == "checked_in") add(BookingAction("Check out", Icons.AutoMirrored.Filled.Logout, onCheckOut))
        if (open && !walkIn) add(BookingAction("Move", Icons.Filled.OpenWith, onMove))
        if (r.bookerMobile.isNotBlank()) add(BookingAction("History", Icons.Filled.History, onHistory))
        // Offered only where the server would accept it: confirmed, not a
        // walk-in, nobody recorded, the arrival night over.
        if (canCancel && r.status == "confirmed" && !walkIn &&
            r.guestsCount == 0 && r.checkInDate.take(10) < SimpleDate.today().toApi()
        ) {
            add(BookingAction("No-show", Icons.Filled.PersonOff, onNoShow, warning))
        }
        if (canCancel && r.status != "checked_out") add(BookingAction("Cancel", Icons.Filled.Cancel, onCancel, danger))
    }

    val accents = MaterialTheme.accents
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 3.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind { drawRect(stripe, size = androidx.compose.ui.geometry.Size(5.dp.toPx(), size.height)) },
        ) {
            // The header band, washed in the status colour: # · Booking no · status · ⋮
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(stripe.asTint(), Color.Transparent)))
                    .padding(start = 17.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            ) {
                if (r.serialNo > 0) {
                    Text(
                        "${r.serialNo}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = AppFontWeight.Bold,
                        color = MaterialTheme.brand.onGradient,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(22.dp)
                            .background(stripe, CircleShape)
                            .wrapContentHeight(),
                    )
                }
                Text(
                    r.bookingNo,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = AppFontWeight.Bold,
                    color = primary,
                    textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                    maxLines = 1,
                    // The number opens the booking in full, read-only (web BookingsScreen.tsx:838-848).
                    modifier = Modifier.weight(1f).clickable(onClick = onDetails),
                )
                HotelStatusChip(status = r.status, guestsCount = r.guestsCount)
                if (actions.isNotEmpty()) {
                    var menuOpen by remember { mutableStateOf(false) }
                    Box {
                        androidx.compose.material3.IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Actions", tint = primary)
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            actions.forEach { a ->
                                DropdownMenuItem(
                                    text = { Text(a.label, color = a.tint ?: MaterialTheme.colorScheme.onSurface) },
                                    leadingIcon = { Icon(a.icon, contentDescription = null, tint = a.tint ?: primary) },
                                    onClick = {
                                        menuOpen = false
                                        a.onClick()
                                    },
                                )
                            }
                        }
                    }
                } else {
                    Spacer(Modifier.width(12.dp))
                }
            }

            Column(modifier = Modifier.padding(start = 17.dp, end = 14.dp, top = 8.dp, bottom = 12.dp)) {
                // The guest: the name opens their history where there is a mobile.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = if (r.bookerMobile.isNotBlank()) Modifier.clickable(onClick = onHistory) else Modifier,
                ) {
                    IconBadge(Icons.Filled.Person, accents.blue)
                    Column(modifier = Modifier.padding(start = 10.dp)) {
                        Text(
                            r.bookerName.ifBlank { "-" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = AppFontWeight.SemiBold,
                            maxLines = 1,
                        )
                        if (r.bookerMobile.isNotBlank()) {
                            Text(r.bookerMobile, style = MaterialTheme.typography.labelSmall, color = muted, maxLines = 1)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.field),
                ) {
                    // Booking Information: the stay, its nights, when it was taken.
                    Row(modifier = Modifier.weight(1f)) {
                        IconBadge(Icons.Filled.DateRange, accents.purple)
                        Column(modifier = Modifier.padding(start = 10.dp)) {
                            if (walkIn) {
                                // A meal, not a stay: the day it was served, and no room.
                                Text(DateFormat.dayMonthYear(r.checkInDate), style = MaterialTheme.typography.bodySmall, fontWeight = AppFontWeight.SemiBold)
                                HotelPill(text = "Walk-in, no room", color = accents.purple, modifier = Modifier.padding(top = 3.dp))
                            } else {
                                Text(
                                    "${DateFormat.dayMonthYear(r.checkInDate)} → ${DateFormat.dayMonthYear(r.checkOutDate)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = AppFontWeight.SemiBold,
                                    maxLines = 1,
                                )
                                HotelPill(
                                    text = if (r.nights == 1) "1 night" else "${r.nights} nights",
                                    color = accents.purple,
                                    modifier = Modifier.padding(top = 3.dp),
                                )
                                if (r.bookingDate.isNotBlank()) {
                                    Text(
                                        "Booked on ${DateFormat.dayMonthYear(r.bookingDate)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = muted,
                                        modifier = Modifier.padding(top = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                    // Holds: rooms and hall sittings said apart, guests under the rooms.
                    val rooms = r.roomsHeld
                    val sittings = r.sittingsHeld
                    Row {
                        IconBadge(if (sittings > 0 && rooms == 0) Icons.Filled.MeetingRoom else Icons.Filled.Bed, accents.amber)
                        Column(modifier = Modifier.padding(start = 8.dp), horizontalAlignment = Alignment.Start) {
                            if (rooms > 0) {
                                Text(
                                    // Web 8fcb20ee: "MB-207, MB-208 (2)"; the count alone when the server sends no numbers.
                                    if (r.roomNumbers.isNotBlank()) "${r.roomNumbers} ($rooms)"
                                    else "$rooms ${if (rooms == 1) "Room" else "Rooms"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = AppFontWeight.SemiBold,
                                )
                                if (r.statedAdults > 0) {
                                    HotelPill(
                                        text = "${r.statedAdults}${if (r.statedChildren > 0) " + ${r.statedChildren}" else ""} Guest",
                                        color = accents.amber,
                                        modifier = Modifier.padding(top = 3.dp),
                                    )
                                }
                            }
                            if (sittings > 0) {
                                Text(
                                    "$sittings ${if (sittings == 1) "Hall Room" else "Hall Rooms"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = AppFontWeight.SemiBold,
                                    color = accents.rose,
                                )
                                if (r.hallSeats > 0) {
                                    Text("${r.hallSeats} Seats", style = MaterialTheme.typography.labelSmall, color = muted)
                                }
                            }
                            if (rooms == 0 && sittings == 0) Text("-", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

            // What the booking is waiting for, and a free stay, under it all.
            val notes = buildList {
                if (r.status == "hold") {
                    val words = holdCountdown(r.holdUntil, now)
                    add(
                        "Hold · ${words.text}" to when (words.tone) {
                            HoldTone.LAPSED -> danger
                            HoldTone.URGENT -> warning
                            else -> muted
                        },
                    )
                }
                if (r.stayKind.isNotBlank() && r.stayKind != "paid") {
                    add((if (r.stayKind == "house_use") "House use" else "Complimentary") to warning)
                }
            }
            if (notes.isNotEmpty()) {
                Row(modifier = Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    notes.forEach { (text, colour) -> HotelPill(text = text, color = colour) }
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
    showDatePicker(context, start, onPicked)
}

/** A small icon on a soft tinted circle — the card's colour, in one place. */
@Composable
private fun IconBadge(icon: androidx.compose.ui.graphics.vector.ImageVector, colour: Color) {
    Box(
        modifier = Modifier.size(30.dp).background(colour.asTint(), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = colour, modifier = Modifier.size(17.dp))
    }
}

private data class BookingAction(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val onClick: () -> Unit,
    val tint: androidx.compose.ui.graphics.Color? = null,
)
