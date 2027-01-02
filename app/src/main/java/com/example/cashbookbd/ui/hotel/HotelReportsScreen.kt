package com.example.cashbookbd.ui.hotel

import com.example.cashbookbd.ui.components.AppTab
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.ui.theme.Spacing
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.HotelBookingDue
import com.example.cashbookbd.data.repository.HotelBookingDueRow
import com.example.cashbookbd.data.repository.HotelCollection
import com.example.cashbookbd.hotel.HotelMenu
import androidx.compose.foundation.clickable
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.data.repository.HotelCollectionRow
import com.example.cashbookbd.data.repository.HotelNamedAmount
import com.example.cashbookbd.data.repository.HotelOpsRepository
import com.example.cashbookbd.data.repository.HotelPerformance
import com.example.cashbookbd.data.repository.HotelPerformanceDay
import com.example.cashbookbd.data.repository.HotelPerformanceRoomType
import com.example.cashbookbd.data.repository.HotelRegister
import com.example.cashbookbd.data.repository.HotelRegisterRow
import com.example.cashbookbd.data.repository.HotelVatBandAmount
import com.example.cashbookbd.data.repository.HotelVatSummary
import com.example.cashbookbd.data.repository.ReportRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.reports.PickerField
import com.example.cashbookbd.ui.reports.ReportColWidth
import com.example.cashbookbd.ui.reports.ReportColumn
import com.example.cashbookbd.ui.reports.ReportFooterCell
import com.example.cashbookbd.ui.reports.ReportTable
import com.example.cashbookbd.ui.reports.ReportTableCell
import com.example.cashbookbd.ui.reports.cellLink
import com.example.cashbookbd.ui.reports.cellText
import com.example.cashbookbd.session.Permissions
import com.example.cashbookbd.ui.reports.model.BranchOption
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
import kotlin.math.abs

private val TABS = listOf("Register", "Money taken", "Performance", "Due", "VAT by rate", "Amenity & issues", "Room chart")

/** The tab index of "Booking-wise due" (bill-wise due). */
private const val TAB_DUE = 3

/** The tab index of VAT by rate (the VAT return's own question). */
private const val TAB_VAT = 4

/** The tab index of the kits against the issues (web HotelReports.tsx:782, tab 'amenity'). */
private const val TAB_AMENITY = 5

/** The month's room chart, a mark per room per night (web 1f719f7b, tab 'roomChart'). */
private const val TAB_ROOM_CHART = 6

/** The three questions the register answers, in the order the morning asks them. */
private val MODES = listOf(
    SelectorOption("in_house", "In the building"),
    SelectorOption("arrivals", "Arriving"),
    SelectorOption("departures", "Leaving"),
)

private val METHODS = listOf(
    SelectorOption("", "Every method"),
    SelectorOption("cash", "Cash"),
    SelectorOption("bank", "Bank"),
    SelectorOption("card", "Card"),
    SelectorOption("mobile", "Mobile"),
    SelectorOption("adjustment", "Adjustment"),
)

/** How long a typed search waits before it is sent — long enough to finish a word. */
private const val SEARCH_DEBOUNCE_MS = 400L

data class HotelReportsUiState(
    val tab: Int = 0,
    val branches: List<BranchOption> = emptyList(),
    val branch: BranchOption? = null,
    // Register
    val date: SimpleDate = SimpleDate.today(),
    val mode: SelectorOption = MODES[0],
    val query: String = "",
    val register: HotelRegister? = null,
    val registerLoading: Boolean = false,
    val registerError: String? = null,
    // Collection
    val from: SimpleDate = HotelOpsDates.monthStart(SimpleDate.today()),
    val to: SimpleDate = SimpleDate.today(),
    val method: SelectorOption = METHODS[0],
    val collection: HotelCollection? = null,
    val collectionLoading: Boolean = false,
    val collectionError: String? = null,
    // Performance
    val perfFrom: SimpleDate = HotelOpsDates.monthStart(SimpleDate.today()),
    val perfTo: SimpleDate = SimpleDate.today(),
    val performance: HotelPerformance? = null,
    val performanceLoading: Boolean = false,
    val performanceError: String? = null,
    /** The server's sentence when this branch lets no rooms — the tab shows it and nothing else. */
    val notLodging: String? = null,
    // Booking-wise due
    val due: HotelBookingDue? = null,
    val dueLoading: Boolean = false,
    val dueError: String? = null,
    // VAT by rate
    val vatFrom: SimpleDate = HotelOpsDates.monthStart(SimpleDate.today()),
    val vatTo: SimpleDate = SimpleDate.today(),
    val vat: HotelVatSummary? = null,
    val vatLoading: Boolean = false,
    val vatError: String? = null,
    // Amenity & issues
    val amenityFrom: SimpleDate = HotelOpsDates.monthStart(SimpleDate.today()),
    val amenityTo: SimpleDate = SimpleDate.today(),
    val amenity: com.example.cashbookbd.data.repository.HotelAmenityVariance? = null,
    val amenityLoading: Boolean = false,
    val amenityError: String? = null,
    // Room chart: always one whole month
    val chartMonth: SimpleDate = HotelOpsDates.monthStart(SimpleDate.today()),
    val roomChart: com.example.cashbookbd.data.repository.HotelRoomChart? = null,
    val roomChartLoading: Boolean = false,
    val roomChartError: String? = null,
    val sessionExpired: Boolean = false,
)

class HotelReportsViewModel(
    private val repository: HotelOpsRepository,
    private val reportRepository: ReportRepository,
    private val ownBranchId: Long?,
    initialTab: Int = 0,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HotelReportsUiState(tab = initialTab, registerLoading = initialTab == 0))
    val uiState: StateFlow<HotelReportsUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            val branches = hotelOpsLoadBranches(reportRepository, ownBranchId)
            if (branches.unauthorized) {
                _uiState.update { it.copy(registerLoading = false, sessionExpired = true) }
                return@launch
            }
            _uiState.update { it.copy(branches = branches.branches, branch = branches.selected) }
            loadTab(force = true)
        }
    }

    /** Each tab reads when first shown and keeps its answer until an input changes. */
    private fun loadTab(force: Boolean) {
        val state = _uiState.value
        when (state.tab) {
            0 -> if (force || state.register == null) loadRegister()
            1 -> if (force || state.collection == null) loadCollection()
            TAB_DUE -> if (force || state.due == null) loadDue()
            TAB_VAT -> if (force || state.vat == null) loadVat()
            TAB_AMENITY -> if (force || state.amenity == null) loadAmenity()
            TAB_ROOM_CHART -> if (force || state.roomChart == null) loadRoomChart()
            else -> if (force || (state.performance == null && state.notLodging == null)) loadPerformance()
        }
    }

    fun onTab(index: Int) {
        _uiState.update { it.copy(tab = index) }
        loadTab(force = false)
    }

    fun onBranch(branch: BranchOption) {
        _uiState.update {
            val cleared = it.copy(
                branch = branch,
                register = null, registerError = null,
                collection = null, collectionError = null,
                performance = null, performanceError = null, notLodging = null,
                due = null, dueError = null,
                vat = null, vatError = null,
                amenity = null, amenityError = null,
                roomChart = null, roomChartError = null,
            )
            // The tab on screen keeps its last answer (dimmed) while the new
            // branch loads; the hidden tabs are dropped, to read when opened.
            when (it.tab) {
                0 -> cleared.copy(register = it.register)
                1 -> cleared.copy(collection = it.collection)
                TAB_DUE -> cleared.copy(due = it.due)
                TAB_VAT -> cleared.copy(vat = it.vat)
                TAB_AMENITY -> cleared.copy(amenity = it.amenity)
                TAB_ROOM_CHART -> cleared.copy(roomChart = it.roomChart)
                else -> cleared.copy(performance = it.performance)
            }
        }
        loadTab(force = true)
    }

    // ---- Booking-wise due ----

    fun loadDue() {
        val state = _uiState.value
        _uiState.update { it.copy(dueLoading = true, dueError = null) }
        viewModelScope.launch {
            when (val result = repository.fetchBookingDue(state.branch?.id)) {
                is Resource.Success -> _uiState.update { it.copy(dueLoading = false, due = result.data) }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        dueLoading = false,
                        dueError = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    // ---- Register ----

    fun onDate(date: SimpleDate) {
        _uiState.update { it.copy(date = date) }
        loadRegister()
    }

    fun onMode(mode: SelectorOption) {
        _uiState.update { it.copy(mode = mode) }
        loadRegister()
    }

    fun onQuery(value: String) {
        _uiState.update { it.copy(query = value) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            loadRegister()
        }
    }

    fun loadRegister() {
        val state = _uiState.value
        _uiState.update { it.copy(registerLoading = true, registerError = null) }
        viewModelScope.launch {
            val result = repository.fetchRegister(
                date = state.date.toApi(),
                mode = state.mode.id,
                branchId = state.branch?.id,
                query = state.query,
            )
            when (result) {
                is Resource.Success -> _uiState.update { it.copy(registerLoading = false, register = result.data) }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        registerLoading = false,
                        registerError = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    // ---- Collection ----

    fun onFrom(date: SimpleDate) {
        _uiState.update { it.copy(from = date) }
        loadCollection()
    }

    fun onTo(date: SimpleDate) {
        _uiState.update { it.copy(to = date) }
        loadCollection()
    }

    fun onMethod(method: SelectorOption) {
        _uiState.update { it.copy(method = method) }
        loadCollection()
    }

    fun loadCollection() {
        val state = _uiState.value
        _uiState.update { it.copy(collectionLoading = true, collectionError = null) }
        viewModelScope.launch {
            val result = repository.fetchCollection(
                from = state.from.toApi(),
                to = state.to.toApi(),
                branchId = state.branch?.id,
                method = state.method.id,
            )
            when (result) {
                is Resource.Success -> _uiState.update { it.copy(collectionLoading = false, collection = result.data) }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        collectionLoading = false,
                        collection = null,
                        collectionError = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    // ---- Performance ----

    fun onPerfFrom(date: SimpleDate) {
        _uiState.update { it.copy(perfFrom = date) }
        loadPerformance()
    }

    fun onPerfTo(date: SimpleDate) {
        _uiState.update { it.copy(perfTo = date) }
        loadPerformance()
    }

    /**
     * A branch that lets no rooms is refused with a sentence rather than
     * answered with noughts — nought occupancy is indistinguishable from a bad
     * month. That refusal hides the tab's content; every other error is shown
     * with a way to retry.
     */
    fun loadPerformance() {
        val state = _uiState.value
        _uiState.update { it.copy(performanceLoading = true, performanceError = null) }
        viewModelScope.launch {
            val result = repository.fetchPerformance(
                from = state.perfFrom.toApi(),
                to = state.perfTo.toApi(),
                branchId = state.branch?.id,
            )
            when (result) {
                is Resource.Success -> _uiState.update {
                    it.copy(performanceLoading = false, performance = result.data, notLodging = null)
                }
                is Resource.Error -> _uiState.update {
                    if (HotelOpsRepository.isNotLodgingRefusal(result.message)) {
                        it.copy(performanceLoading = false, performance = null, notLodging = result.message)
                    } else {
                        it.copy(
                            performanceLoading = false,
                            performance = null,
                            performanceError = result.message,
                            sessionExpired = it.sessionExpired || result.isUnauthorized,
                        )
                    }
                }
                Resource.Loading -> Unit
            }
        }
    }

    // ---- VAT by rate ----

    fun onVatFrom(date: SimpleDate) {
        _uiState.update { it.copy(vatFrom = date) }
        loadVat()
    }

    fun onVatTo(date: SimpleDate) {
        _uiState.update { it.copy(vatTo = date) }
        loadVat()
    }

    /** The VAT return's question: what VAT was collected at each rate. */
    fun loadVat() {
        val state = _uiState.value
        _uiState.update { it.copy(vatLoading = true, vatError = null) }
        viewModelScope.launch {
            val result = repository.fetchVatSummary(
                from = state.vatFrom.toApi(),
                to = state.vatTo.toApi(),
                branchId = state.branch?.id,
            )
            when (result) {
                is Resource.Success -> _uiState.update {
                    it.copy(vatLoading = false, vat = result.data)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        vatLoading = false,
                        vat = null,
                        vatError = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    // ---- Amenity & issues ----

    fun onAmenityFrom(date: SimpleDate) { _uiState.update { it.copy(amenityFrom = date) }; loadAmenity() }
    fun onAmenityTo(date: SimpleDate) { _uiState.update { it.copy(amenityTo = date) }; loadAmenity() }

    fun loadAmenity() {
        val state = _uiState.value
        _uiState.update { it.copy(amenityLoading = true, amenityError = null) }
        viewModelScope.launch {
            when (val result = repository.fetchAmenityVariance(state.amenityFrom.toApi(), state.amenityTo.toApi(), state.branch?.id)) {
                is Resource.Success -> _uiState.update { it.copy(amenityLoading = false, amenity = result.data) }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        amenityLoading = false,
                        amenity = null,
                        amenityError = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    // ---- Room chart ----

    fun onChartMonth(by: Int) {
        _uiState.update { it.copy(chartMonth = HotelOpsDates.shiftMonth(it.chartMonth, by)) }
        loadRoomChart()
    }

    fun loadRoomChart() {
        val state = _uiState.value
        _uiState.update { it.copy(roomChartLoading = true, roomChartError = null) }
        viewModelScope.launch {
            val month = "%04d-%02d".format(state.chartMonth.year, state.chartMonth.month)
            when (val result = repository.fetchRoomChart(month, state.branch?.id)) {
                is Resource.Success -> _uiState.update { it.copy(roomChartLoading = false, roomChart = result.data) }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        roomChartLoading = false,
                        roomChart = null,
                        roomChartError = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context, initialTab: Int = 0) = viewModelFactory {
            initializer {
                val app = context.applicationContext
                HotelReportsViewModel(
                    repository = HotelOpsRepository.get(app),
                    reportRepository = ServiceLocator.provideReportRepository(app),
                    ownBranchId = ServiceLocator.provideSessionManager(app).state.value.settings?.branchId,
                    initialTab = initialTab,
                )
            }
        }
    }
}

/**
 * Reading the property back — who was here, what came in, and how the month
 * did. Three reports on one screen because they are asked in the same breath
 * at the same moment of the morning, and three screens would be three places
 * to pick a branch and a date.
 *
 * The register says who SLEPT here, not who booked to: check-out deletes the
 * nights a guest did not sleep, and the server reads the nights. The
 * collection report is NETTED — a refund is stored positive and the direction
 * lives in the purpose, so every total here reads the server's signed figure.
 */
@Composable
fun HotelReportsScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * The web's own "Booking-wise Due" menu entry (hotel.booking.due.view):
     * this screen pinned to its Due tab, the tab bar hidden.
     */
    dueOnly: Boolean = false,
    viewModel: HotelReportsViewModel = viewModel(
        key = if (dueOnly) "hotel-booking-due" else "hotel-reports",
        factory = HotelReportsViewModel.provideFactory(LocalContext.current, if (dueOnly) TAB_DUE else 0),
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val session by remember { ServiceLocator.provideSessionManager(context) }.state.collectAsStateWithLifecycle()
    // The bill and the receipt are the folio's papers, on the folio's permission.
    val canPrintPaper = Permissions.has(session.permissions, "hotel.folio.view")
    // The web's own bill and receipt (useHotelPaper), in a popup.
    val webPaper = rememberHotelWebPaper(onLogout)

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    AuthenticatedShell(
        title = if (dueOnly) "Booking-wise Due" else "Hotel Reports",
        currentRoute = Routes.HOTEL,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!dueOnly) PrimaryScrollableTabRow(
                selectedTabIndex = state.tab,
                edgePadding = 8.dp,
            ) {
                TABS.forEachIndexed { index, title ->
                    AppTab(
                        selected = state.tab == index,
                        onClick = { viewModel.onTab(index) },
                        text = { Text(title, maxLines = 1) },
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.field),
            ) {
                HotelOpsBranchPicker(
                    branches = state.branches,
                    selected = state.branch,
                    onSelected = viewModel::onBranch,
                )
                when (state.tab) {
                    0 -> RegisterTab(
                        state = state,
                        onDate = { hotelOpsPickDate(context, state.date, viewModel::onDate) },
                        onMode = viewModel::onMode,
                        onQuery = viewModel::onQuery,
                        onRetry = viewModel::loadRegister,
                    )
                    1 -> CollectionTab(
                        state = state,
                        onFrom = { hotelOpsPickDate(context, state.from, viewModel::onFrom) },
                        onTo = { hotelOpsPickDate(context, state.to, viewModel::onTo) },
                        onMethod = viewModel::onMethod,
                        onPaper = if (canPrintPaper) {
                            { bookingId, paymentId -> navController.navigate(HotelMenu.billPaper(bookingId, paymentId)) }
                        } else {
                            null
                        },
                        webPaper = if (canPrintPaper) webPaper else null,
                        onRetry = viewModel::loadCollection,
                    )
                    TAB_DUE -> DueTab(
                        state = state,
                        onOpen = { id -> navController.navigate(HotelMenu.folio(id)) },
                        onRetry = viewModel::loadDue,
                    )
                    TAB_VAT -> VatTab(
                        state = state,
                        onFrom = { hotelOpsPickDate(context, state.vatFrom, viewModel::onVatFrom) },
                        onTo = { hotelOpsPickDate(context, state.vatTo, viewModel::onVatTo) },
                        onRetry = viewModel::loadVat,
                    )
                    TAB_AMENITY -> AmenityTab(
                        state = state,
                        onFrom = { hotelOpsPickDate(context, state.amenityFrom, viewModel::onAmenityFrom) },
                        onTo = { hotelOpsPickDate(context, state.amenityTo, viewModel::onAmenityTo) },
                        onRetry = viewModel::loadAmenity,
                    )
                    TAB_ROOM_CHART -> RoomChartTab(
                        state = state,
                        onShift = viewModel::onChartMonth,
                        onRetry = viewModel::loadRoomChart,
                    )
                    else -> PerformanceTab(
                        state = state,
                        onFrom = { hotelOpsPickDate(context, state.perfFrom, viewModel::onPerfFrom) },
                        onTo = { hotelOpsPickDate(context, state.perfTo, viewModel::onPerfTo) },
                        onRetry = viewModel::loadPerformance,
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
    HotelWebPaperPopup(webPaper)
}

// ---------------------------------------------------------------------------
//  Register
// ---------------------------------------------------------------------------

@Composable
private fun RegisterTab(
    state: HotelReportsUiState,
    onDate: () -> Unit,
    onMode: (SelectorOption) -> Unit,
    onQuery: (String) -> Unit,
    onRetry: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        PickerField(
            label = "Night",
            value = state.date.toDisplay(),
            trailingIcon = Icons.Filled.DateRange,
            modifier = Modifier.weight(1f),
            onClick = onDate,
        )
        AppSelectDropdown(
            label = "Who",
            options = MODES,
            selected = state.mode,
            onSelected = onMode,
            modifier = Modifier.weight(1f),
        )
    }
    AppTextField(
        value = state.query,
        onValueChange = onQuery,
        label = "Name, mobile, NID, room or booking",
    )

    state.register?.counts?.let { counts ->
        val tiles = listOf(
            "In the building" to counts.inHouse,
            "Arriving" to counts.arrivals,
            "Leaving" to counts.departures,
        )
        HotelOpsGrid(items = tiles, columns = 3) { (label, value) ->
            HotelOpsFigure(label = label, value = AmountFormat.count(value), modifier = Modifier.weight(1f))
        }
    }

    when {
        state.registerError != null -> HotelOpsProblem(text = state.registerError, onRetry = onRetry)
        state.registerLoading && state.register == null -> HotelOpsLoading()
        state.register != null -> ReportTable(
            columns = registerColumns(),
            data = state.register.rows,
            noDataMessage = "Nobody on this list for that night.",
            scrollable = false,
            modifier = Modifier.alpha(if (state.registerLoading) 0.6f else 1f),
        )
    }
}

@Composable
private fun registerColumns(): List<ReportColumn<HotelRegisterRow>> {
    val warning = MaterialTheme.appColors.warning
    return listOf(
        ReportColumn("#", ReportColWidth.Fixed(40.dp), TextAlign.Center) { r, _ ->
            cellText(r.serialNo.toString())
        },
        ReportColumn("GUEST", ReportColWidth.Fixed(170.dp)) { r, _ ->
            ReportTableCell.Slot {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                    Text(
                        text = r.name.ifBlank { "—" } + if (r.isPrimary) " (main)" else "",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                    )
                    // The booker stands in only where nobody was named, and
                    // is marked as such: a register that printed the person
                    // who telephoned as the person who slept there would be
                    // wrong about the one fact it exists to record.
                    if (!r.named) {
                        Text(
                            text = "nobody named yet — this is the booker",
                            style = MaterialTheme.typography.labelSmall,
                            color = warning,
                            maxLines = 2,
                        )
                    }
                }
            }
        },
        ReportColumn("ROOM", ReportColWidth.Fixed(110.dp)) { r, _ -> cellText(r.room.ifBlank { "—" }, maxLines = 2) },
        ReportColumn("MOBILE", ReportColWidth.Fixed(110.dp)) { r, _ -> cellText(r.mobile.ifBlank { "—" }) },
        ReportColumn("NID", ReportColWidth.Fixed(120.dp)) { r, _ -> cellText(r.nationalId.ifBlank { "—" }) },
        ReportColumn("STAY", ReportColWidth.Fixed(190.dp)) { r, _ ->
            cellText("${HotelOpsDates.display(r.checkInDate)} → ${HotelOpsDates.display(r.checkOutDate)}")
        },
        ReportColumn("BOOKING", ReportColWidth.Fixed(130.dp)) { r, _ -> cellText(r.bookingNo.ifBlank { "—" }) },
    )
}

// ---------------------------------------------------------------------------
//  Collection — "Money taken"
// ---------------------------------------------------------------------------

@Composable
private fun CollectionTab(
    state: HotelReportsUiState,
    onFrom: () -> Unit,
    onTo: () -> Unit,
    onMethod: (SelectorOption) -> Unit,
    /** Opens the bill, or with a payment id its receipt; null without the permission. */
    onPaper: ((bookingId: Long, paymentId: Long?) -> Unit)?,
    /** The web's own bill and receipt in a popup; null without the permission. */
    webPaper: HotelWebPaper?,
    onRetry: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PickerField(
            label = "From",
            value = state.from.toDisplay(),
            trailingIcon = Icons.Filled.DateRange,
            modifier = Modifier.weight(1f),
            onClick = onFrom,
        )
        PickerField(
            label = "To",
            value = state.to.toDisplay(),
            trailingIcon = Icons.Filled.DateRange,
            modifier = Modifier.weight(1f),
            onClick = onTo,
        )
    }
    AppSelectDropdown(
        label = "How",
        options = METHODS,
        selected = state.method,
        onSelected = onMethod,
    )

    when {
        state.collectionError != null -> HotelOpsProblem(text = state.collectionError, onRetry = onRetry)
        state.collectionLoading && state.collection == null -> HotelOpsLoading()
        state.collection != null -> CollectionBody(
            collection = state.collection,
            dimmed = state.collectionLoading,
            onPaper = onPaper,
            webPaper = webPaper,
        )
    }
}

@Composable
private fun CollectionBody(
    collection: HotelCollection,
    dimmed: Boolean,
    onPaper: ((bookingId: Long, paymentId: Long?) -> Unit)?,
    webPaper: HotelWebPaper?,
) {
    val totals = collection.totals
    val danger = MaterialTheme.appColors.danger
    val primary = MaterialTheme.colorScheme.primary
    // The VOUCHER number shows the voucher, as the web's print link does.
    var openVoucher by remember { mutableStateOf<String?>(null) }
    Column(
        modifier = Modifier.alpha(if (dimmed) 0.6f else 1f),
        verticalArrangement = Arrangement.spacedBy(Spacing.field),
    ) {
        HotelOpsFigureRow {
            HotelOpsFigure("Receipts", AmountFormat.count(totals.count), modifier = Modifier.weight(1f))
            HotelOpsFigure("Taken", hotelOpsMoney(totals.received), modifier = Modifier.weight(1f))
        }
        HotelOpsFigureRow {
            HotelOpsFigure(
                "Given back",
                hotelOpsMoney(totals.refunded),
                tone = if (totals.refunded > 0.0) danger else null,
                modifier = Modifier.weight(1f),
            )
            HotelOpsFigure(
                "In hand",
                hotelOpsMoney(totals.net),
                tone = primary,
                lead = true,
                modifier = Modifier.weight(1f),
            )
        }
        if (totals.byMethod.isNotEmpty() || totals.byAccount.isNotEmpty()) {
            // By METHOD for the person counting the drawer, by ACCOUNT for
            // the person reconciling the cash book — different people asking
            // different questions of the same rows.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NamedAmounts(title = "By method", rows = totals.byMethod, modifier = Modifier.weight(1f))
                NamedAmounts(title = "By account", rows = totals.byAccount, modifier = Modifier.weight(1f))
            }
        }
        if (collection.unposted > 0) {
            HotelOpsNote(
                text = "${collection.unposted} ${if (collection.unposted == 1) "receipt is" else "receipts are"} not in the ledger.",
                color = MaterialTheme.appColors.warning,
            )
        }
        ReportTable(
            columns = collectionColumns(onPaper, webPaper, onVoucher = { openVoucher = it }),
            data = collection.rows,
            noDataMessage = "No money taken in that range.",
            scrollable = false,
        )
    }
    openVoucher?.let { com.example.cashbookbd.ui.components.VoucherViewDialog(voucherNo = it, onDismiss = { openVoucher = null }) }
}

// ---------------------------------------------------------------------------
//  Room chart — the sheet the desk kept by hand (web RoomChartPrint.tsx; no print on the phone)
// ---------------------------------------------------------------------------

/** One line of the chart: a night, or one of the four foot rows. */
private data class RoomChartLine(val label: String, val cells: Map<Long, String>, val total: String, val end: String, val foot: Boolean)

@Composable
private fun RoomChartTab(state: HotelReportsUiState, onShift: (Int) -> Unit, onRetry: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onShift(-1) }, enabled = !state.roomChartLoading) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "The month before", tint = MaterialTheme.appColors.actionInk)
        }
        Text(
            text = HotelOpsDates.monthTitle(state.chartMonth),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = AppFontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { onShift(1) }, enabled = !state.roomChartLoading) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "The month after", tint = MaterialTheme.appColors.actionInk)
        }
    }
    val chart = state.roomChart
    when {
        state.roomChartError != null -> HotelOpsProblem(text = state.roomChartError, onRetry = onRetry)
        state.roomChartLoading && chart == null -> HotelOpsLoading()
        chart != null -> Column(
            modifier = Modifier.alpha(if (state.roomChartLoading) 0.6f else 1f),
            verticalArrangement = Arrangement.spacedBy(Spacing.field),
        ) {
            Text(
                "AC rooms: ${chart.acRooms} · Non AC rooms: ${chart.nonAcRooms} · AC booked: ${chart.acBooked} · Non AC booked: ${chart.nonAcBooked}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.appColors.textOnScreenMuted,
            )
            if (chart.rooms.isEmpty()) {
                Text("This branch has no rooms to chart.", style = MaterialTheme.typography.bodySmall)
            } else {
                // A nought is a dash on this chart, as on the paper it replaces.
                fun dash(n: Int) = if (n == 0) "-" else n.toString()
                val lines = chart.nights.map { n ->
                    RoomChartLine(n.day.toString(), chart.rooms.associate { it.id to if (it.id in n.rooms) "1" else "" }, dash(n.total), dash(n.use), false)
                } + listOf(
                    RoomChartLine("Total", chart.rooms.associate { it.id to dash(it.nights) }, dash(chart.booked), if (chart.use == 0) "-" else "${chart.use}%", true),
                    RoomChartLine("Use %", chart.rooms.associate { it.id to dash(it.use) }, "", "", true),
                    RoomChartLine("Rent", chart.rooms.associate { it.id to AmountFormat.format(it.rent, 0) }, AmountFormat.format(chart.rent, 0), "", true),
                    RoomChartLine("Bed", chart.rooms.associate { it.id to dash(it.beds) }, dash(chart.beds), "", true),
                )
                val columns = listOf(
                    ReportColumn<RoomChartLine>("Day", ReportColWidth.Fixed(56.dp), TextAlign.Center) { l, _ -> cellText(l.label, bold = true) },
                ) + chart.rooms.map { room ->
                    ReportColumn<RoomChartLine>(room.code + "\n" + (if (room.ac) "AC" else "Non AC"), ReportColWidth.Fixed(52.dp), TextAlign.Center) { l, _ ->
                        cellText(l.cells[room.id].orEmpty(), bold = l.foot)
                    }
                } + listOf(
                    ReportColumn<RoomChartLine>("Total", ReportColWidth.Fixed(56.dp), TextAlign.Center) { l, _ -> cellText(l.total, bold = true) },
                    ReportColumn<RoomChartLine>("Use %", ReportColWidth.Fixed(56.dp), TextAlign.Center) { l, _ -> cellText(l.end, bold = l.foot) },
                )
                val footBand = MaterialTheme.appColors.infoTint
                ReportTable(
                    columns = columns,
                    data = lines,
                    rowBackground = { l, _ -> if (l.foot) footBand else null },
                    scrollable = false,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
//  VAT by rate — the VAT return's own question
// ---------------------------------------------------------------------------

@Composable
private fun VatTab(
    state: HotelReportsUiState,
    onFrom: () -> Unit,
    onTo: () -> Unit,
    onRetry: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PickerField(
            label = "From",
            value = state.vatFrom.toDisplay(),
            trailingIcon = Icons.Filled.DateRange,
            modifier = Modifier.weight(1f),
            onClick = onFrom,
        )
        PickerField(
            label = "To",
            value = state.vatTo.toDisplay(),
            trailingIcon = Icons.Filled.DateRange,
            modifier = Modifier.weight(1f),
            onClick = onTo,
        )
    }

    when {
        state.vatError != null -> HotelOpsProblem(text = state.vatError, onRetry = onRetry)
        state.vatLoading && state.vat == null -> HotelOpsLoading()
        state.vat != null -> VatBody(summary = state.vat, dimmed = state.vatLoading)
    }
}

/**
 * One row per rate recorded on the bills of the period, and the grand total in
 * the table's own foot — the figure the person filling in the VAT return has
 * to account for, not only a tile.
 */
@Composable
private fun VatBody(summary: HotelVatSummary, dimmed: Boolean) {
    Column(
        modifier = Modifier.alpha(if (dimmed) 0.6f else 1f),
        verticalArrangement = Arrangement.spacedBy(Spacing.field),
    ) {
        HotelOpsFigureRow {
            HotelOpsFigure(
                label = "VAT collected · ${summary.rateCount} " +
                    if (summary.rateCount == 1) "rate" else "rates",
                value = hotelOpsMoney(summary.totalVat),
                lead = true,
                modifier = Modifier.weight(1f),
            )
        }
        ReportTable(
            columns = vatColumns(),
            data = summary.rows,
            footerRows = listOf(
                listOf(
                    ReportFooterCell(cellText("Grand Total", bold = true, align = TextAlign.End)),
                    ReportFooterCell(
                        cellText(
                            hotelOpsMoney(summary.totalVat),
                            align = TextAlign.End,
                            bold = true,
                        ),
                    ),
                ),
            ),
            noDataMessage = "No VAT was charged in that range.",
            scrollable = false,
        )
        if (summary.note.isNotBlank()) HotelOpsNote(text = summary.note)
    }
}

/** Expected against issued, and what each event ate (web HotelReports.tsx:894-977). */
@Composable
private fun AmenityTab(
    state: HotelReportsUiState,
    onFrom: () -> Unit,
    onTo: () -> Unit,
    onRetry: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PickerField(
            label = "From",
            value = state.amenityFrom.toDisplay(),
            trailingIcon = Icons.Filled.DateRange,
            modifier = Modifier.weight(1f),
            onClick = onFrom,
        )
        PickerField(
            label = "To",
            value = state.amenityTo.toDisplay(),
            trailingIcon = Icons.Filled.DateRange,
            modifier = Modifier.weight(1f),
            onClick = onTo,
        )
    }
    val a = state.amenity
    when {
        state.amenityError != null && a == null -> HotelOpsProblem(text = state.amenityError, onRetry = onRetry)
        state.amenityLoading && a == null -> HotelOpsLoading()
        a != null -> Column(
            modifier = Modifier.alpha(if (state.amenityLoading) 0.6f else 1f),
            verticalArrangement = Arrangement.spacedBy(Spacing.field),
        ) {
            HotelOpsFigureRow {
                HotelOpsFigure(
                    label = "Room-nights",
                    value = a.roomNights.toString(),
                    working = "${a.guestNights} guest-nights, over ${a.days} night(s)",
                    modifier = Modifier.weight(1f),
                )
                HotelOpsFigure(
                    label = "Kits",
                    value = a.kits.toString(),
                    working = "room types with a standard",
                    modifier = Modifier.weight(1f),
                )
            }
            HotelOpsFigureRow {
                HotelOpsFigure(
                    label = "Issued this range",
                    value = hotelOpsMoney(a.issuesValue),
                    working = "${a.issuesCount} issue(s), at the average price paid",
                    modifier = Modifier.weight(1f),
                )
                HotelOpsFigure(
                    label = "Tagged to an event",
                    value = "${hotelRate(a.taggedPct)}%",
                    working = "${hotelOpsMoney(a.taggedValue)} of ${hotelOpsMoney(a.issuesValue)}",
                    lead = true,
                    modifier = Modifier.weight(1f),
                )
            }
            a.caveats.forEach { HotelOpsNote(text = it, color = MaterialTheme.appColors.warning) }
            Text("Expected against issued", style = MaterialTheme.typography.titleSmall, fontWeight = AppFontWeight.SemiBold)
            ReportTable(
                columns = amenityColumns(),
                data = a.rows,
                noDataMessage = "No kits are set up for this property yet — there is nothing to measure the issues against. " +
                    "Hotel Setup → Amenity Kits.",
                scrollable = false,
            )
            HotelOpsNote(
                text = "Expected is per night: per-room lines once for each room-night, per-guest lines for every person in the room " +
                    "that night — from the guest register where the desk has filled it in, and from the beds held where it has not. " +
                    "Issued is every Amenity Issue of those items from this property in the range, whoever it went to. Amenities are " +
                    "issued in batches, so a month issued on the 1st reads over on the 1st and under afterwards — only the range as a " +
                    "whole means anything. An item on no kit is not counted here at all.",
            )
            Text("What each event ate", style = MaterialTheme.typography.titleSmall, fontWeight = AppFontWeight.SemiBold)
            ReportTable(
                columns = amenityEventColumns(),
                data = a.byBooking,
                noDataMessage = "No issue in this range names a booking. Nothing is wrong — staff meals and general use have none — " +
                    "but per-event cost cannot be worked out for the ones that do.",
                scrollable = false,
            )
            if (a.issuesNote.isNotBlank()) HotelOpsNote(text = a.issuesNote)
        }
    }
}

private fun amenityQty(v: Double): String =
    if (v == v.toLong().toDouble()) v.toLong().toString() else (Math.round(v * 1000.0) / 1000.0).toString()

@Composable
private fun amenityColumns(): List<ReportColumn<com.example.cashbookbd.data.repository.HotelAmenityVarianceRow>> {
    val over = MaterialTheme.appColors.warning
    return listOf(
    ReportColumn("Item", ReportColWidth.Weight(1.4f)) { row, _ ->
        cellText(row.itemName + when (row.basis) {
            "guest" -> " · per guest"
            "room" -> " · per room"
            else -> ""
        })
    },
    ReportColumn("Expected", ReportColWidth.Weight(1f), TextAlign.End) { row, _ ->
        cellText("${amenityQty(row.expected)} ${row.unitName}".trim(), align = TextAlign.End)
    },
    ReportColumn("Issued", ReportColWidth.Weight(1f), TextAlign.End) { row, _ ->
        cellText("${amenityQty(row.issued)} ${row.unitName}".trim(), align = TextAlign.End)
    },
    // Over is amber (worth asking about); under is plain: a batch not yet out looks the same.
    ReportColumn("Gap", ReportColWidth.Weight(1f), TextAlign.End) { row, _ ->
        val sign = if (row.variance > 0) "+" else ""
        cellText(
            sign + amenityQty(row.variance) + (row.variancePct?.let { " ($sign${hotelRate(it)}%)" } ?: ""),
            align = TextAlign.End,
            color = if (row.variance > 0) over else androidx.compose.ui.graphics.Color.Unspecified,
        )
    },
    )
}

@Composable
private fun amenityEventColumns(): List<ReportColumn<com.example.cashbookbd.data.repository.HotelAmenityEventRow>> = listOf(
    ReportColumn("Booking", ReportColWidth.Weight(1f)) { row, _ ->
        cellText(row.bookingNo + if (row.bookerName.isNotBlank()) "\n${row.bookerName}" else "", maxLines = 2)
    },
    ReportColumn("From", ReportColWidth.Weight(1f)) { row, _ ->
        cellText(if (row.date.isNotBlank()) hotelDate(row.date) else "—")
    },
    ReportColumn("Issues", ReportColWidth.Weight(0.7f), TextAlign.End) { row, _ ->
        cellText(row.issues.toString(), align = TextAlign.End)
    },
    ReportColumn("Material cost", ReportColWidth.Weight(1f), TextAlign.End) { row, _ ->
        cellText(hotelOpsMoney(row.value), align = TextAlign.End)
    },
)

@Composable
private fun vatColumns(): List<ReportColumn<HotelVatBandAmount>> = listOf(
    ReportColumn("VAT Rate", ReportColWidth.Weight(1f)) { row, _ ->
        cellText("${hotelRate(row.rate)}%")
    },
    ReportColumn("VAT Collected", ReportColWidth.Weight(1f), TextAlign.End) { row, _ ->
        cellText(hotelOpsMoney(row.vat), align = TextAlign.End)
    },
)

@Composable
private fun NamedAmounts(title: String, rows: List<HotelNamedAmount>, modifier: Modifier = Modifier) {
    HotelOpsSection(title = title, modifier = modifier) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            if (rows.isEmpty()) {
                Text("—", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textMuted)
            }
            rows.forEach { row ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = row.name,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                    )
                    Text(
                        text = hotelOpsMoney(row.amount),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = AppFontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun purposeLabel(purpose: String): String = when (purpose) {
    "advance" -> "Advance"
    "settlement" -> "Settlement"
    "refund" -> "Refund"
    else -> purpose.ifBlank { "—" }
}

private fun methodLabel(method: String): String =
    method.replaceFirstChar { it.uppercase() }.ifBlank { "—" }

@Composable
private fun collectionColumns(
    onPaper: ((bookingId: Long, paymentId: Long?) -> Unit)?,
    webPaper: HotelWebPaper?,
    onVoucher: (vrNo: String) -> Unit,
): List<ReportColumn<HotelCollectionRow>> {
    val link = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.appColors.textMuted
    val warning = MaterialTheme.appColors.warning
    val danger = MaterialTheme.appColors.danger
    return listOf(
        ReportColumn("#", ReportColWidth.Fixed(40.dp), TextAlign.Center) { r, _ -> cellText(r.serialNo.toString()) },
        ReportColumn("RECEIPT", ReportColWidth.Fixed(130.dp)) { r, _ ->
            if (webPaper != null && r.bookingId != null && r.paymentNo.isNotBlank()) {
                // The app's own receipt on the number, as before; the web's
                // money receipt (the web's PrintLink) on View beside it.
                ReportTableCell.Slot {
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                        Text(
                            r.paymentNo,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (onPaper != null) link else Color.Unspecified,
                            textDecoration = if (onPaper != null) TextDecoration.Underline else null,
                            maxLines = 2,
                            modifier = if (onPaper != null) Modifier.clickable { onPaper(r.bookingId, r.id) } else Modifier,
                        )
                        LinkButton(
                            text = "View",
                            onClick = { webPaper.openReceipt(r.bookingId, r.id, r.paymentNo) },
                            enabled = !webPaper.isFetching,
                        )
                    }
                }
            } else if (onPaper != null && r.bookingId != null && r.paymentNo.isNotBlank()) {
                cellLink(r.paymentNo) { onPaper(r.bookingId, r.id) }
            } else {
                cellText(r.paymentNo.ifBlank { "—" })
            }
        },
        ReportColumn("DATE", ReportColWidth.Fixed(96.dp)) { r, _ -> cellText(HotelOpsDates.display(r.paymentDate)) },
        ReportColumn("BOOKING", ReportColWidth.Fixed(160.dp)) { r, _ ->
            val canOpen = onPaper != null && r.bookingId != null && r.bookingNo.isNotBlank()
            ReportTableCell.Slot {
                Column(
                    modifier = Modifier
                        .then(if (canOpen) Modifier.clickable { onPaper!!(r.bookingId!!, null) } else Modifier)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    Text(
                        r.bookingNo.ifBlank { "—" },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (canOpen) link else Color.Unspecified,
                        textDecoration = if (canOpen) TextDecoration.Underline else null,
                        maxLines = 1,
                    )
                    if (r.bookerName.isNotBlank()) {
                        Text(r.bookerName, style = MaterialTheme.typography.labelSmall, color = muted, maxLines = 1)
                    }
                    // The web's Print Bill paper (walk-in rows as the walk-in bill).
                    if (webPaper != null && r.bookingId != null && r.bookingNo.isNotBlank()) {
                        LinkButton(
                            text = "View",
                            onClick = { webPaper.openBill(r.bookingId, r.bookingNo, r.bookingType == "walk_in") },
                            enabled = !webPaper.isFetching,
                        )
                    }
                }
            }
        },
        ReportColumn("FOR", ReportColWidth.Fixed(96.dp)) { r, _ -> cellText(purposeLabel(r.purpose)) },
        ReportColumn("HOW", ReportColWidth.Fixed(90.dp)) { r, _ -> cellText(methodLabel(r.method)) },
        ReportColumn("ACCOUNT", ReportColWidth.Fixed(140.dp)) { r, _ ->
            // Rows with no account are from before one was required — named
            // rather than dashed, so the breakdown still adds up to the net.
            if (r.account.isBlank()) cellText("not recorded", color = warning) else cellText(r.account, maxLines = 2)
        },
        ReportColumn("AMOUNT", ReportColWidth.Fixed(110.dp), TextAlign.End) { r, _ ->
            if (r.signed < 0.0) {
                cellText("− ${hotelOpsMoney(abs(r.signed))}", color = danger)
            } else {
                cellText(hotelOpsMoney(r.signed))
            }
        },
        ReportColumn("VOUCHER", ReportColWidth.Fixed(110.dp)) { r, _ ->
            // Never a dash: a receipt with no voucher is a number somebody
            // has to account for, and a dash would let it pass as nothing.
            if (r.vrNo.isBlank()) cellText("not posted", color = warning) else cellLink(r.vrNo, maxLines = 1) { onVoucher(r.vrNo) }
        },
    )
}

// ---------------------------------------------------------------------------
//  Booking-wise due — ended stays that still owe
// ---------------------------------------------------------------------------

/**
 * The real picture of Advance Against Booking: that head nets one guest's
 * advance against another's balance, so the two figures are set side by side.
 * A row opens the folio, where the money is taken, billed on or written off.
 */
@Composable
private fun DueTab(state: HotelReportsUiState, onOpen: (Long) -> Unit, onRetry: () -> Unit) {
    when {
        state.dueError != null -> HotelOpsProblem(text = state.dueError, onRetry = onRetry)
        state.dueLoading && state.due == null -> HotelOpsLoading()
        state.due != null -> {
            val due = state.due
            Column(
                modifier = Modifier.alpha(if (state.dueLoading) 0.6f else 1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.field),
            ) {
                HotelOpsFigureRow {
                    HotelOpsFigure(
                        "Total due (${due.rows.size})",
                        hotelOpsMoney(due.due),
                        tone = MaterialTheme.appColors.danger,
                        lead = true,
                        modifier = Modifier.weight(1f),
                    )
                    HotelOpsFigure("Advance held on open bookings", hotelOpsMoney(due.advanceHeld), modifier = Modifier.weight(1f))
                }
                ReportTable(
                    columns = dueColumns(onOpen),
                    data = due.rows,
                    noDataMessage = "Nothing is owing on any checked-out booking.",
                    scrollable = false,
                )
                if (due.note.isNotBlank()) HotelOpsNote(text = due.note, color = MaterialTheme.appColors.textMuted)
            }
        }
    }
}

@Composable
private fun dueColumns(onOpen: (Long) -> Unit): List<ReportColumn<HotelBookingDueRow>> {
    val muted = MaterialTheme.appColors.textMuted
    val danger = MaterialTheme.appColors.danger
    val primary = MaterialTheme.colorScheme.primary
    return listOf(
        ReportColumn("BOOKING", ReportColWidth.Fixed(160.dp)) { r, _ ->
            ReportTableCell.Slot {
                Column(
                    modifier = Modifier
                        .clickable { onOpen(r.bookingId) }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    Text(r.bookingNo.ifBlank { "#${r.bookingId}" }, style = MaterialTheme.typography.bodySmall, color = primary, maxLines = 1)
                    if (r.guest.isNotBlank()) Text(r.guest, style = MaterialTheme.typography.labelSmall, color = muted, maxLines = 1)
                }
            }
        },
        ReportColumn("MOBILE", ReportColWidth.Fixed(120.dp)) { r, _ -> cellText(r.mobile.ifBlank { "—" }) },
        ReportColumn("LEFT", ReportColWidth.Fixed(96.dp)) { r, _ -> cellText(HotelOpsDates.display(r.checkoutDate)) },
        ReportColumn("BILLED", ReportColWidth.Fixed(100.dp), TextAlign.End) { r, _ -> cellText(hotelOpsMoney(r.billed)) },
        ReportColumn("PAID", ReportColWidth.Fixed(100.dp), TextAlign.End) { r, _ -> cellText(hotelOpsMoney(r.paid)) },
        ReportColumn("WRITTEN OFF", ReportColWidth.Fixed(100.dp), TextAlign.End) { r, _ ->
            cellText(if (r.writtenOff > 0.0) hotelOpsMoney(r.writtenOff) else "—")
        },
        ReportColumn("DUE", ReportColWidth.Fixed(100.dp), TextAlign.End) { r, _ -> cellText(hotelOpsMoney(r.due), color = danger) },
        ReportColumn("DAYS", ReportColWidth.Fixed(60.dp), TextAlign.End) { r, _ -> cellText(AmountFormat.count(r.daysOverdue)) },
        ReportColumn("BY", ReportColWidth.Fixed(110.dp)) { r, _ -> cellText(r.checkedOutBy.ifBlank { "—" }) },
        ReportColumn("REASON", ReportColWidth.Fixed(160.dp)) { r, _ -> cellText(r.reason.ifBlank { "—" }, maxLines = 2) },
    )
}

// ---------------------------------------------------------------------------
//  Performance
// ---------------------------------------------------------------------------

@Composable
private fun PerformanceTab(
    state: HotelReportsUiState,
    onFrom: () -> Unit,
    onTo: () -> Unit,
    onRetry: () -> Unit,
) {
    // The tab exists only on a property that lets rooms: the refusal replaces
    // everything, filters included, so nobody re-picks dates hoping for numbers.
    state.notLodging?.let { sentence ->
        HotelOpsProblem(text = sentence)
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PickerField(
            label = "From",
            value = state.perfFrom.toDisplay(),
            trailingIcon = Icons.Filled.DateRange,
            modifier = Modifier.weight(1f),
            onClick = onFrom,
        )
        PickerField(
            label = "To",
            value = state.perfTo.toDisplay(),
            trailingIcon = Icons.Filled.DateRange,
            modifier = Modifier.weight(1f),
            onClick = onTo,
        )
    }
    when {
        state.performanceError != null -> HotelOpsProblem(text = state.performanceError, onRetry = onRetry)
        state.performanceLoading && state.performance == null -> HotelOpsLoading()
        state.performance != null -> PerformanceBody(
            run = state.performance,
            dimmed = state.performanceLoading,
        )
    }
}

@Composable
private fun PerformanceBody(run: HotelPerformance, dimmed: Boolean) {
    val totals = run.totals
    Column(
        modifier = Modifier.alpha(if (dimmed) 0.6f else 1f),
        verticalArrangement = Arrangement.spacedBy(Spacing.field),
    ) {
        HotelOpsFigureRow {
            HotelOpsFigure(
                label = "Occupancy",
                value = hotelOpsPercent(totals.occupancy, 2),
                working = "${totals.roomNightsSold} of ${totals.roomNightsAvailable} room-nights",
                modifier = Modifier.weight(1f),
            )
            // Web ee25542a: no ADR/RevPAR tiles; the tables below keep their columns.
            HotelOpsFigure(
                label = "Room revenue",
                value = hotelOpsMoney(totals.revenue),
                working = "${run.rooms} rooms over ${run.days} nights",
                modifier = Modifier.weight(1f),
            )
        }
        // The dormitory's own answer, kept small: on a property let by the bed
        // the room figure understates how full the building was.
        HotelOpsNote(
            "Beds: ${run.beds} · ${totals.bedNightsSold} of ${totals.bedNightsAvailable} bed-nights " +
                "(${hotelOpsPercent(totals.bedOccupancy, 2)})",
        )
        if (totals.heldRoomNights > 0) {
            HotelOpsNote(
                text = "${totals.heldRoomNights} room-nights are on hold and are not in any figure " +
                    "above — a hold is a telephone call that expires on its own.",
                color = MaterialTheme.appColors.warning,
            )
        }
        HotelOpsNote(
            "Rooms only — halls and community centres are let by the shift, not the night, and " +
                "counting them would push occupancy past 100%. Confirmed, checked-in and checked-out " +
                "stays count; holds do not. Rent is the full tariff: a room let at 6,000 with 600 off " +
                "is a 6,000 room and a 600 discount, so a discount lowers the takings and never the " +
                "ADR. Measured against the ${run.rooms} rooms this property has today — a floor " +
                "opened last week makes last month read low.",
        )

        Text("By room type", style = MaterialTheme.typography.titleSmall, fontWeight = AppFontWeight.Bold)
        ReportTable(
            columns = roomTypeColumns(),
            data = run.byRoomType,
            noDataMessage = "No rooms set up for this property.",
            scrollable = false,
        )

        Text("Night by night", style = MaterialTheme.typography.titleSmall, fontWeight = AppFontWeight.Bold)
        ReportTable(
            columns = dailyColumns(),
            data = run.daily,
            noDataMessage = "No nights in that range.",
            scrollable = false,
        )
    }
}

/** Occupancy as a thin bar beside its number — the bar to scan by, the number to quote. */
@Composable
private fun OccupancyCell(occupancy: Double) {
    Row(
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        HotelOpsBar(fraction = (occupancy / 100.0).toFloat(), modifier = Modifier.weight(1f))
        Text(
            text = hotelOpsPercent(occupancy, 2),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            modifier = Modifier.width(56.dp),
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun dailyColumns(): List<ReportColumn<HotelPerformanceDay>> = listOf(
    ReportColumn("NIGHT", ReportColWidth.Fixed(96.dp)) { r, _ -> cellText(HotelOpsDates.display(r.date)) },
    ReportColumn("ROOMS SOLD", ReportColWidth.Fixed(96.dp), TextAlign.Center) { r, _ ->
        cellText("${r.sold} / ${r.roomNightsAvailable}")
    },
    ReportColumn("OCCUPANCY", ReportColWidth.Fixed(150.dp)) { r, _ ->
        ReportTableCell.Slot { OccupancyCell(r.occupancy) }
    },
    ReportColumn("ROOM REVENUE", ReportColWidth.Fixed(120.dp), TextAlign.End) { r, _ -> cellText(hotelOpsMoney(r.revenue)) },
    ReportColumn("ADR", ReportColWidth.Fixed(100.dp), TextAlign.End) { r, _ ->
        cellText(if (r.sold > 0) hotelOpsMoney(r.adr) else "—")
    },
    ReportColumn("RevPAR", ReportColWidth.Fixed(100.dp), TextAlign.End) { r, _ -> cellText(hotelOpsMoney(r.revpar)) },
)

@Composable
private fun roomTypeColumns(): List<ReportColumn<HotelPerformanceRoomType>> = listOf(
    ReportColumn("ROOM TYPE", ReportColWidth.Fixed(140.dp)) { r, _ -> cellText(r.name.ifBlank { "—" }, maxLines = 2) },
    ReportColumn("ROOMS", ReportColWidth.Fixed(64.dp), TextAlign.Center) { r, _ -> cellText(AmountFormat.count(r.rooms)) },
    ReportColumn("ROOM-NIGHTS SOLD", ReportColWidth.Fixed(120.dp), TextAlign.Center) { r, _ ->
        cellText("${r.sold} / ${r.roomNightsAvailable}")
    },
    ReportColumn("OCCUPANCY", ReportColWidth.Fixed(150.dp)) { r, _ ->
        ReportTableCell.Slot { OccupancyCell(r.occupancy) }
    },
    ReportColumn("ROOM REVENUE", ReportColWidth.Fixed(120.dp), TextAlign.End) { r, _ -> cellText(hotelOpsMoney(r.revenue)) },
    ReportColumn("ADR", ReportColWidth.Fixed(100.dp), TextAlign.End) { r, _ ->
        cellText(if (r.sold > 0) hotelOpsMoney(r.adr) else "—")
    },
    ReportColumn("RevPAR", ReportColWidth.Fixed(100.dp), TextAlign.End) { r, _ -> cellText(hotelOpsMoney(r.revpar)) },
)
