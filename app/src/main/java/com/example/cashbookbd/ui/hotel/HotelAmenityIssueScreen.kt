package com.example.cashbookbd.ui.hotel

import com.example.cashbookbd.ui.theme.Spacing
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.AppLoader
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import com.example.cashbookbd.ui.components.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.HotelAmenityDue
import com.example.cashbookbd.data.repository.HotelRepository
import com.example.cashbookbd.data.repository.HotelSetupRepository
import com.example.cashbookbd.data.repository.HotelStockBalance
import com.example.cashbookbd.data.repository.HotelStockItem
import com.example.cashbookbd.data.repository.HotelStockLedger
import com.example.cashbookbd.data.repository.HotelStockLineDraft
import com.example.cashbookbd.data.repository.HotelStockMove
import com.example.cashbookbd.data.repository.HotelStockMoveLine
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppDialog
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.FilterChip
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SearchableSelectDropdown
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.reports.PickerField
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/*
 * The hotel's store of expense items -- what went out, and what is left
 * (web AmenityIssue.tsx, AmenityIssueForm.tsx; API hotel-setup/item-stock/…).
 *
 *   Entries        issues (to a building, perhaps an event), openings, counts
 *   Stock Balance  opening, bought, adjusted, issued, closing -- per item, with
 *                  each item's own ledger a tap away
 *
 * The items are Assets -> Items of kind Expense (meat, soap, shampoo), charged to
 * their expense head the day they were bought: everything here is QUANTITY.
 * The old amenity issues (material issues of shop products) are not listed;
 * they stay as history on the Material Issue screens.
 *
 * The form (issue / opening / count adjustment) is drawn inside this screen
 * rather than on a route of its own: Back closes it and returns to the list.
 */

private val KIND_OPTIONS = listOf(
    SelectorOption("", "All types"),
    SelectorOption("issue", "Issue"),
    SelectorOption("opening", "Opening"),
    SelectorOption("adjust", "Count adjustment"),
)

private fun kindLabel(kind: String): String = when (kind) {
    "issue" -> "Issue"
    "opening" -> "Opening"
    "adjust" -> "Count adjustment"
    "purchase" -> "Purchase"
    else -> kind
}

/** Three decimals at most, no trailing zeros — the web's qty(). */
private fun qtyText(value: Double): String {
    val rounded = Math.round(value * 1000.0) / 1000.0
    return if (rounded == rounded.toLong().toDouble()) rounded.toLong().toString() else rounded.toString()
}

/** One line on the form; [quantity] is the count for an adjustment. */
data class StockFormLine(
    val key: Long,
    val itemId: Long,
    val itemName: String,
    val unit: String,
    val quantity: String,
)

data class HotelAmenityIssueUiState(
    /** entries / balance. */
    val tab: String = "entries",

    // ---- Entries ----
    val entriesLoading: Boolean = false,
    val moves: List<HotelStockMove> = emptyList(),
    val page: Int = 1,
    val lastPage: Int = 1,
    val kind: String = "",
    val from: SimpleDate = SimpleDate.today().copy(day = 1),
    val to: SimpleDate = SimpleDate.today(),
    val search: String = "",
    /** The lines of the entries opened by their number. */
    val openLines: Map<Long, List<HotelStockMoveLine>> = emptyMap(),
    val confirmDelete: HotelStockMove? = null,

    // ---- Stock Balance ----
    val balanceLoading: Boolean = false,
    val balance: HotelStockBalance? = null,
    val balanceFrom: SimpleDate = SimpleDate.today().copy(day = 1),
    val balanceTo: SimpleDate = SimpleDate.today(),
    val headId: String = "",
    val balanceSearch: String = "",
    val ledger: HotelStockLedger? = null,

    // ---- The form: null = closed; issue / opening / adjust ----
    val formKind: String? = null,
    val formDate: SimpleDate = SimpleDate.today(),
    val items: List<HotelStockItem> = emptyList(),
    val buildings: List<SelectorOption> = emptyList(),
    val buildingId: String = "",
    val bookings: List<SelectorOption> = emptyList(),
    val bookingId: String = "",
    val receivedBy: String = "",
    val note: String = "",
    val lines: List<StockFormLine> = emptyList(),
    val pick: HotelStockItem? = null,
    val pickQty: String = "",
    /** The month so far, ending YESTERDAY: tonight has not been slept yet. */
    val dueFrom: SimpleDate = SimpleDate.today().copy(day = 1),
    val dueTo: SimpleDate = SimpleDate.today().plusDays(-1),
    val due: HotelAmenityDue? = null,
    val dueLoading: Boolean = false,
    val isSaving: Boolean = false,

    val message: String? = null,
    val sessionExpired: Boolean = false,
) {
    val isIssue: Boolean get() = formKind == "issue"
    val isAdjust: Boolean get() = formKind == "adjust"
    val onHand: Map<Long, Double> get() = items.associate { it.id to it.onHand }
}

class HotelAmenityIssueViewModel(
    private val repository: HotelSetupRepository,
    private val hotelRepository: HotelRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HotelAmenityIssueUiState())
    val uiState: StateFlow<HotelAmenityIssueUiState> = _uiState.asStateFlow()

    /** The newest read wins: an older answer arriving late is dropped (web AmenityIssue.tsx:127-131). */
    private var movesTicket = 0

    init {
        loadMoves()
    }

    fun onTab(tab: String) {
        _uiState.update { it.copy(tab = tab) }
        if (tab == "balance" && _uiState.value.balance == null) loadBalance()
    }

    // ---- Entries ---------------------------------------------------------

    fun loadMoves(page: Int = _uiState.value.page) {
        val s = _uiState.value
        val ticket = ++movesTicket
        _uiState.update { it.copy(entriesLoading = true, page = page) }
        viewModelScope.launch {
            val r = repository.fetchStockMoves(page, s.kind, s.from.toApi(), s.to.toApi(), s.search)
            if (ticket != movesTicket) return@launch
            when (r) {
                is Resource.Success -> _uiState.update {
                    it.copy(entriesLoading = false, moves = r.data.rows, lastPage = r.data.lastPage)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        entriesLoading = false,
                        moves = emptyList(),
                        message = r.message,
                        sessionExpired = it.sessionExpired || r.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    // A filter change starts again from the first page.
    fun onKind(option: SelectorOption) { _uiState.update { it.copy(kind = option.id) }; loadMoves(1) }
    fun onFrom(date: SimpleDate) { _uiState.update { it.copy(from = date) }; loadMoves(1) }
    fun onTo(date: SimpleDate) { _uiState.update { it.copy(to = date) }; loadMoves(1) }
    fun onSearch(v: String) = _uiState.update { it.copy(search = v) }
    fun search() = loadMoves(1)

    /** The number shows the entry's items, or hides them again. */
    fun toggleLines(move: HotelStockMove) {
        if (_uiState.value.openLines.containsKey(move.id)) {
            _uiState.update { it.copy(openLines = it.openLines - move.id) }
            return
        }
        viewModelScope.launch {
            when (val r = repository.fetchStockMoveLines(move.id)) {
                is Resource.Success -> _uiState.update { it.copy(openLines = it.openLines + (move.id to r.data)) }
                is Resource.Error -> _uiState.update {
                    it.copy(message = r.message, sessionExpired = it.sessionExpired || r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun askDelete(move: HotelStockMove) = _uiState.update { it.copy(confirmDelete = move) }
    fun dismissDelete() = _uiState.update { it.copy(confirmDelete = null) }

    fun delete() {
        val move = _uiState.value.confirmDelete ?: return
        _uiState.update { it.copy(confirmDelete = null) }
        viewModelScope.launch {
            when (val r = repository.deleteStockMove(move.id)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(message = r.data) }
                    loadMoves()
                }
                is Resource.Error -> _uiState.update {
                    it.copy(message = r.message, sessionExpired = it.sessionExpired || r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    // ---- Stock Balance ---------------------------------------------------

    fun loadBalance() {
        val s = _uiState.value
        _uiState.update { it.copy(balanceLoading = true) }
        viewModelScope.launch {
            when (val r = repository.fetchStockBalance(s.balanceFrom.toApi(), s.balanceTo.toApi(), s.headId.toLongOrNull())) {
                is Resource.Success -> _uiState.update { it.copy(balanceLoading = false, balance = r.data) }
                is Resource.Error -> _uiState.update {
                    it.copy(balanceLoading = false, message = r.message, sessionExpired = it.sessionExpired || r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onBalanceFrom(date: SimpleDate) { _uiState.update { it.copy(balanceFrom = date) }; loadBalance() }
    fun onBalanceTo(date: SimpleDate) { _uiState.update { it.copy(balanceTo = date) }; loadBalance() }
    fun onHead(option: SelectorOption) { _uiState.update { it.copy(headId = option.id) }; loadBalance() }
    fun onBalanceSearch(v: String) = _uiState.update { it.copy(balanceSearch = v) }

    fun openLedger(itemId: Long) {
        val s = _uiState.value
        viewModelScope.launch {
            when (val r = repository.fetchStockLedger(itemId, s.balanceFrom.toApi(), s.balanceTo.toApi())) {
                is Resource.Success -> _uiState.update { it.copy(ledger = r.data) }
                is Resource.Error -> _uiState.update {
                    it.copy(message = r.message, sessionExpired = it.sessionExpired || r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun closeLedger() = _uiState.update { it.copy(ledger = null) }

    // ---- The form --------------------------------------------------------

    fun openForm(kind: String) {
        _uiState.update {
            it.copy(
                formKind = kind,
                formDate = SimpleDate.today(),
                buildingId = "",
                bookingId = "",
                receivedBy = "",
                note = "",
                lines = emptyList(),
                pick = null,
                pickQty = "",
                due = null,
            )
        }
        loadItems()
        if (kind == "issue") loadIssueLists()
    }

    fun closeForm() = _uiState.update { it.copy(formKind = null) }

    /** The items with what is on hand ON THE ENTRY'S DATE (web AmenityIssueForm.tsx:115-133). */
    private fun loadItems() {
        val asOf = _uiState.value.formDate.toApi()
        viewModelScope.launch {
            when (val r = repository.fetchStockItems(asOf)) {
                is Resource.Success -> _uiState.update { it.copy(items = r.data) }
                is Resource.Error -> _uiState.update {
                    it.copy(items = emptyList(), message = r.message, sessionExpired = it.sessionExpired || r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    /**
     * The buildings, and the bookings an issue may be tagged to. The bookings
     * list answers to hotel.booking.view, which a storekeeper may not hold: a
     * refusal is an empty list, never an error (web AmenityIssueForm.tsx:152-169).
     */
    private fun loadIssueLists() {
        viewModelScope.launch {
            val r = repository.fetchBuildingDdl()
            if (r is Resource.Success) {
                _uiState.update { s ->
                    s.copy(buildings = listOf(SelectorOption("", "Select a building")) +
                        r.data.map { SelectorOption(it.value.toString(), it.label) })
                }
            }
        }
        viewModelScope.launch {
            val r = hotelRepository.fetchBookings(status = null, search = "", page = 1, perPage = 50, kind = "all")
            val rows = (r as? Resource.Success)?.data?.rows.orEmpty()
            _uiState.update { s ->
                s.copy(bookings = listOf(SelectorOption("", "Not for one event")) + rows.map {
                    SelectorOption(it.id.toString(), it.bookingNo + if (it.bookerName.isNotBlank()) " — ${it.bookerName}" else "")
                })
            }
        }
    }

    fun onFormDate(date: SimpleDate) {
        _uiState.update { it.copy(formDate = date) }
        loadItems()
    }

    fun onBuilding(option: SelectorOption) = _uiState.update { it.copy(buildingId = option.id) }
    fun onBooking(option: SelectorOption) = _uiState.update { it.copy(bookingId = option.id) }
    fun onReceivedBy(v: String) = _uiState.update { it.copy(receivedBy = v.take(191)) }
    fun onNote(v: String) = _uiState.update { it.copy(note = v.take(1000)) }
    fun onDueFrom(date: SimpleDate) = _uiState.update { it.copy(dueFrom = date) }
    fun onDueTo(date: SimpleDate) = _uiState.update { it.copy(dueTo = date) }

    /** Name, code and head all match what is typed (web ExpenseItemSelect.tsx:84-88). */
    suspend fun searchItems(query: String): Resource<List<SelectorOption>> {
        val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val found = _uiState.value.items.filter { item ->
            val hay = listOf(item.name, item.code, item.headName).joinToString(" ").lowercase()
            words.all { it in hay }
        }
        return Resource.Success(
            found.map {
                SelectorOption(
                    it.id.toString(),
                    it.name,
                    listOf(it.headName, "${qtyText(it.onHand)} ${it.unitName}".trim()).filter { s -> s.isNotBlank() }.joinToString(" · "),
                )
            }
        )
    }

    fun onPick(option: SelectorOption) =
        _uiState.update { s -> s.copy(pick = s.items.firstOrNull { it.id.toString() == option.id }) }

    fun onPickQty(v: String) = _uiState.update { it.copy(pickQty = v.filter { c -> c.isDigit() || c == '.' }) }

    fun addLine() {
        val s = _uiState.value
        val pick = s.pick ?: return say("Pick an item first")
        val q = s.pickQty.toDoubleOrNull()
        // An adjustment may find nought; anything else needs a quantity.
        if (if (s.isAdjust) (s.pickQty.isBlank() || q == null || q < 0) else (q == null || q <= 0)) {
            return say(if (s.isAdjust) "How many did the count find?" else "How many of them?")
        }
        if (s.lines.any { it.itemId == pick.id }) return say("That item is already on the list")
        _uiState.update {
            it.copy(
                lines = it.lines + StockFormLine(System.nanoTime(), pick.id, pick.name, pick.unitName, s.pickQty),
                pick = null,
                pickQty = "",
            )
        }
    }

    fun onLineQty(key: Long, v: String) = _uiState.update { s ->
        s.copy(lines = s.lines.map { if (it.key == key) it.copy(quantity = v.filter { c -> c.isDigit() || c == '.' }) else it })
    }

    fun removeLine(key: Long) = _uiState.update { s -> s.copy(lines = s.lines.filterNot { it.key == key }) }

    /**
     * Fill the lines in from what the rooms are still owed. Added to what is on
     * the form, never over it: a line typed by hand is a decision (web
     * AmenityIssueForm.tsx:187-236).
     */
    fun loadFromKits() {
        val s = _uiState.value
        _uiState.update { it.copy(dueLoading = true) }
        viewModelScope.launch {
            val r = repository.fetchAmenityDue(s.dueFrom.toApi(), s.dueTo.toApi(), s.buildingId.toLongOrNull())
            when (r) {
                is Resource.Success -> {
                    val data = r.data
                    val already = _uiState.value.lines.map { it.itemId }.toSet()
                    val fresh = data.rows.filter { it.productId !in already }
                    _uiState.update { st ->
                        st.copy(
                            dueLoading = false,
                            due = data,
                            lines = st.lines + fresh.mapIndexed { i, row ->
                                StockFormLine(System.nanoTime() + i, row.productId, row.productName, row.unitName, qtyText(row.due))
                            },
                            note = if (fresh.isNotEmpty()) {
                                st.note.ifBlank { "Room make-up ${s.dueFrom.toApi()} to ${s.dueTo.toApi()}" }
                            } else {
                                st.note
                            },
                            message = when {
                                data.rows.isEmpty() -> data.note.ifBlank { "Nothing is due for those nights." }
                                fresh.isEmpty() -> "Every item due is already on the list."
                                else -> "${fresh.size} line(s) loaded. Change any quantity before saving."
                            },
                        )
                    }
                }
                is Resource.Error -> _uiState.update {
                    it.copy(dueLoading = false, message = r.message, sessionExpired = it.sessionExpired || r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun resetForm() = _uiState.value.formKind?.let { openForm(it) }

    fun save() {
        val s = _uiState.value
        val kind = s.formKind ?: return
        // An issue has to say WHERE it went; the server holds the same rule.
        if (s.isIssue && s.buildingId.isBlank()) return say("Which building is this going to?")
        if (s.lines.isEmpty()) return say("Nothing on the list yet")
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val r = repository.storeStockMove(
                kind = kind,
                moveDate = s.formDate.toApi(),
                buildingId = s.buildingId.toLongOrNull(),
                bookingId = s.bookingId.toLongOrNull(),
                receivedBy = s.receivedBy,
                note = s.note,
                lines = s.lines.map { HotelStockLineDraft(it.itemId, it.quantity.toDoubleOrNull() ?: 0.0) },
            )
            when (r) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isSaving = false, formKind = null, message = r.data, balance = null) }
                    loadMoves(1)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isSaving = false, message = r.message, sessionExpired = it.sessionExpired || r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    private fun say(text: String) = _uiState.update { it.copy(message = text) }
    fun onMessageShown() = _uiState.update { it.copy(message = null) }
    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                HotelAmenityIssueViewModel(
                    repository = HotelSetupRepository.get(appContext),
                    hotelRepository = ServiceLocator.provideHotelRepository(appContext),
                )
            }
        }
    }
}

@Composable
fun HotelAmenityIssueScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HotelAmenityIssueViewModel = viewModel(factory = HotelAmenityIssueViewModel.provideFactory(LocalContext.current)),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
        viewModel.onMessageShown()
    }
    // Back closes the form first, as the web's "Back to the list".
    BackHandler(enabled = state.formKind != null) { viewModel.closeForm() }

    AuthenticatedShell(
        title = when (state.formKind) {
            "issue" -> "New Amenity Issue"
            "opening" -> "Opening Stock"
            "adjust" -> "Count Adjustment"
            else -> "Amenity Issue"
        },
        currentRoute = Routes.HOTEL,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (state.formKind != null) {
                StockForm(state = state, context = context, viewModel = viewModel)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(Spacing.field),
                ) {
                    item {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FilterChip(selected = state.tab == "entries", onClick = { viewModel.onTab("entries") }, label = { Text("Entries") })
                            FilterChip(selected = state.tab == "balance", onClick = { viewModel.onTab("balance") }, label = { Text("Stock Balance") })
                        }
                    }
                    // Issue and Opening share a line; Count Adjustment takes the next one whole.
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PrimaryButton(text = "Issue", onClick = { viewModel.openForm("issue") }, modifier = Modifier.weight(1f))
                                SecondaryButton(text = "Opening", onClick = { viewModel.openForm("opening") }, modifier = Modifier.weight(1f))
                            }
                            SecondaryButton(text = "Count Adjustment", onClick = { viewModel.openForm("adjust") }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    if (state.tab == "entries") entries(state, context, viewModel) else balance(state, context, viewModel)
                }
            }
            SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
        }
    }

    state.confirmDelete?.let { move ->
        AppDialog(
            title = "Delete ${move.moveNo}?",
            confirmText = "Delete",
            onConfirm = viewModel::delete,
            onDismiss = viewModel::dismissDelete,
            destructive = true,
        )
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.entries(
    state: HotelAmenityIssueUiState,
    context: Context,
    viewModel: HotelAmenityIssueViewModel,
) {
    item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTextField(
                value = state.search,
                onValueChange = viewModel::onSearch,
                label = "No, receiver or event",
                caption = "Search",
                modifier = Modifier.fillMaxWidth(),
            )
            AppSelectDropdown(
                label = "Type",
                options = KIND_OPTIONS,
                selected = KIND_OPTIONS.firstOrNull { it.id == state.kind },
                onSelected = viewModel::onKind,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PickerField(
                    label = "From",
                    value = state.from.toDisplay(),
                    trailingIcon = Icons.Filled.DateRange,
                    modifier = Modifier.weight(1f),
                    onClick = { pickMoneyDate(context, state.from, viewModel::onFrom) },
                )
                PickerField(
                    label = "To",
                    value = state.to.toDisplay(),
                    trailingIcon = Icons.Filled.DateRange,
                    modifier = Modifier.weight(1f),
                    onClick = { pickMoneyDate(context, state.to, viewModel::onTo) },
                )
            }
            SecondaryButton(text = "Refresh", onClick = viewModel::search, modifier = Modifier.fillMaxWidth())
        }
    }
    if (state.entriesLoading && state.moves.isEmpty()) {
        item { Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { AppLoader() } }
    } else if (state.moves.isEmpty()) {
        item {
            Text(
                "Nothing in this range. Press Issue, Opening or Count Adjustment to make one.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.appColors.textOnScreenMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            )
        }
    }
    items(state.moves.size, key = { "m-${state.moves[it].id}" }) { index ->
        val move = state.moves[index]
        val muted = MaterialTheme.appColors.textMuted
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        move.moveNo,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = AppFontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                        modifier = Modifier.clickable { viewModel.toggleLines(move) },
                    )
                    HotelPill(
                        text = kindLabel(move.kind),
                        color = when (move.kind) {
                            "opening" -> MaterialTheme.appColors.success
                            "adjust" -> MaterialTheme.appColors.warning
                            else -> MaterialTheme.appColors.info
                        },
                    )
                    Text(hotelDate(move.moveDate), style = MaterialTheme.typography.labelSmall, color = muted, modifier = Modifier.weight(1f))
                    LinkButton(text = "Delete", onClick = { viewModel.askDelete(move) }, color = MaterialTheme.appColors.danger)
                }
                val where = listOf(
                    move.buildingName.takeIf { it.isNotBlank() }?.let { "Building: $it" },
                    move.bookingNo.takeIf { it.isNotBlank() }?.let { "Event: $it" },
                    move.receivedBy.takeIf { it.isNotBlank() }?.let { "Received by: $it" },
                ).filterNotNull()
                if (where.isNotEmpty()) Text(where.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = muted)
                Text(
                    "Items: ${move.itemCount} · Total qty: ${qtyText(move.totalQty)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = muted,
                )
                state.openLines[move.id]?.let { lines ->
                    HorizontalDivider(color = MaterialTheme.appColors.divider)
                    lines.forEach { line ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                line.itemName.ifBlank { "#${line.itemId}" } + if (line.headName.isNotBlank()) "  ${line.headName}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                buildString {
                                    if (move.kind == "adjust") append("counted ${qtyText(line.counted ?: 0.0)}, ")
                                    append(
                                        if (move.kind == "issue") qtyText(-line.quantity)
                                        else (if (line.quantity > 0) "+" else "") + qtyText(line.quantity)
                                    )
                                    if (line.unitName.isNotBlank()) append(" ").append(line.unitName)
                                },
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
    }
    if (state.lastPage > 1) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LinkButton(text = "Previous", onClick = { viewModel.loadMoves(state.page - 1) }, enabled = state.page > 1 && !state.entriesLoading)
                Text(
                    "Page ${state.page} of ${state.lastPage}",
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                LinkButton(text = "Next", onClick = { viewModel.loadMoves(state.page + 1) }, enabled = state.page < state.lastPage && !state.entriesLoading)
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.balance(
    state: HotelAmenityIssueUiState,
    context: Context,
    viewModel: HotelAmenityIssueViewModel,
) {
    val data = state.balance
    val heads = listOf(SelectorOption("", "All heads")) +
        data?.heads.orEmpty().map { SelectorOption(it.value.toString(), it.label) }
    item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTextField(
                value = state.balanceSearch,
                onValueChange = viewModel::onBalanceSearch,
                label = "Item name",
                caption = "Search",
                modifier = Modifier.fillMaxWidth(),
            )
            AppSelectDropdown(
                label = "Head",
                options = heads,
                selected = heads.firstOrNull { it.id == state.headId },
                onSelected = viewModel::onHead,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PickerField(
                    label = "From",
                    value = state.balanceFrom.toDisplay(),
                    trailingIcon = Icons.Filled.DateRange,
                    modifier = Modifier.weight(1f),
                    onClick = { pickMoneyDate(context, state.balanceFrom, viewModel::onBalanceFrom) },
                )
                PickerField(
                    label = "To",
                    value = state.balanceTo.toDisplay(),
                    trailingIcon = Icons.Filled.DateRange,
                    modifier = Modifier.weight(1f),
                    onClick = { pickMoneyDate(context, state.balanceTo, viewModel::onBalanceTo) },
                )
            }
            PrimaryButton(text = "Run", onClick = viewModel::loadBalance, isLoading = state.balanceLoading, modifier = Modifier.fillMaxWidth())
        }
    }
    if (data?.note?.isNotBlank() == true) {
        item { Text(data.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textOnScreenMuted) }
    }
    state.ledger?.let { ledger -> item(key = "ledger") { LedgerCard(ledger, onClose = viewModel::closeLedger) } }
    if (state.balanceLoading && data == null) {
        item { Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { AppLoader() } }
    }
    val words = state.balanceSearch.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val rows = data?.rows.orEmpty().filter { r -> words.all { it in r.itemName.lowercase() } }
    if (data != null && rows.isEmpty()) {
        item {
            Text(
                "No expense items yet. They are set up under Fixed Assets → Items with Kind = Expense.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.appColors.textOnScreenMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            )
        }
    }
    items(rows.size, key = { "b-${rows[it].itemId}" }) { index ->
        val row = rows[index]
        val muted = MaterialTheme.appColors.textMuted
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f).clickable { viewModel.openLedger(row.itemId) }) {
                        Text(
                            "${row.itemName} ${row.unitName}".trim(),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = AppFontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (row.headName.isNotBlank()) Text(row.headName, style = MaterialTheme.typography.labelSmall, color = muted)
                    }
                    Text(
                        qtyText(row.closing),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = AppFontWeight.Bold,
                        color = if (row.closing < 0) MaterialTheme.appColors.danger else MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    "Opening ${qtyText(row.opening)} · Bought (+) ${qtyText(row.bought)} · " +
                        "Opening / Count (±) ${(if (row.adjusted > 0) "+" else "") + qtyText(row.adjusted)} · Issued (−) ${qtyText(row.issued)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = muted,
                )
                Text(
                    "Approx. value: ${if (row.value != 0.0) hotelMoney(row.value) else "—"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = muted,
                )
            }
        }
    }
    if (rows.isNotEmpty()) {
        item {
            Text(
                "Total approximate value: ${hotelMoney(data?.totalValue ?: 0.0)}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = AppFontWeight.SemiBold,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** One item's ledger: in, out and the running balance (web AmenityIssue.tsx:551-621). */
@Composable
private fun LedgerCard(ledger: HotelStockLedger, onClose: () -> Unit) {
    val muted = MaterialTheme.appColors.textMuted
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${ledger.itemName} — ledger",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = AppFontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                LinkButton(text = "Close", onClick = onClose)
            }
            Text(
                "${ledger.headName} · ${hotelDate(ledger.from)} to ${hotelDate(ledger.to)} · " +
                    "opening ${qtyText(ledger.opening)} ${ledger.unitName}, closing ${qtyText(ledger.closing)}",
                style = MaterialTheme.typography.labelSmall,
                color = muted,
            )
            if (ledger.rows.isEmpty()) {
                Text("No movement of this item in the range.", style = MaterialTheme.typography.bodySmall, color = muted)
            }
            ledger.rows.forEach { r ->
                HorizontalDivider(color = MaterialTheme.appColors.divider)
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${hotelDate(r.date)} · ${r.ref} · ${kindLabel(r.kind)}", style = MaterialTheme.typography.bodySmall)
                        if (r.note.isNotBlank()) Text(r.note, style = MaterialTheme.typography.labelSmall, color = muted)
                    }
                    Text(
                        buildString {
                            if (r.qtyIn != 0.0) append("In ").append(qtyText(r.qtyIn)).append("  ")
                            if (r.qtyOut != 0.0) append("Out ").append(qtyText(r.qtyOut)).append("  ")
                            append("Balance ").append(qtyText(r.balance))
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = AppFontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

/** Issue / Opening / Count Adjustment (web AmenityIssueForm.tsx). */
@Composable
private fun StockForm(state: HotelAmenityIssueUiState, context: Context, viewModel: HotelAmenityIssueViewModel) {
    val muted = MaterialTheme.appColors.textMuted
    val onHand = state.onHand
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.field),
    ) {
        item { LinkButton(text = "Back to the list", onClick = viewModel::closeForm) }
        item {
            Text(
                text = when {
                    state.isIssue -> "Nothing leaves the store until you press Save. Quantities loaded from the kits are a suggestion — change any of them first."
                    state.isAdjust -> "Enter what the count found. The difference from the book is saved; an item whose count matches the book is left alone."
                    else -> "What was on the shelf on the day the store started being counted. One opening per item — a later difference is a count adjustment."
                } + " Quantities only — the cost was charged to the expense head when the item was bought.",
                style = MaterialTheme.typography.labelSmall,
                color = muted,
            )
        }
        item {
            PickerField(
                label = "Date",
                value = state.formDate.toDisplay(),
                trailingIcon = Icons.Filled.DateRange,
                modifier = Modifier.fillMaxWidth(),
                onClick = { pickMoneyDate(context, state.formDate, viewModel::onFormDate) },
            )
        }
        if (state.isIssue) {
            item {
                AppSelectDropdown(
                    label = "Building",
                    options = state.buildings,
                    selected = state.buildings.firstOrNull { it.id == state.buildingId },
                    onSelected = viewModel::onBuilding,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "Select a building",
                )
                Text("Housekeeping and the store follow the building, not the floor.", style = MaterialTheme.typography.labelSmall, color = muted)
            }
            item {
                AppSelectDropdown(
                    label = "For which booking / event",
                    options = state.bookings,
                    selected = state.bookings.firstOrNull { it.id == state.bookingId },
                    onSelected = viewModel::onBooking,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "Not for one event",
                )
                Text(
                    "Leave blank for the rooms' own make-up, staff meals and general use. Naming the event is what makes " +
                        "its material cost readable afterwards — and it cannot be added later.",
                    style = MaterialTheme.typography.labelSmall,
                    color = muted,
                )
            }
            item {
                AppTextField(
                    value = state.receivedBy,
                    onValueChange = viewModel::onReceivedBy,
                    label = "Housekeeper / cook",
                    caption = "Received by",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        item {
            AppTextField(
                value = state.note,
                onValueChange = viewModel::onNote,
                label = "Optional",
                caption = "Note",
                modifier = Modifier.fillMaxWidth(),
            )
        }
        // It fills the form in; it issues nothing.
        if (state.isIssue) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PickerField(
                                label = "Nights from",
                                value = state.dueFrom.toDisplay(),
                                trailingIcon = Icons.Filled.DateRange,
                                modifier = Modifier.weight(1f),
                                onClick = { pickMoneyDate(context, state.dueFrom, viewModel::onDueFrom) },
                            )
                            PickerField(
                                label = "To",
                                value = state.dueTo.toDisplay(),
                                trailingIcon = Icons.Filled.DateRange,
                                modifier = Modifier.weight(1f),
                                onClick = { pickMoneyDate(context, state.dueTo, viewModel::onDueTo) },
                            )
                        }
                        PrimaryButton(
                            text = "Load from amenity kits",
                            onClick = viewModel::loadFromKits,
                            isLoading = state.dueLoading,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            state.due?.note?.ifBlank { null }
                                ?: ("Works the quantities out from the kits — rooms sold on those nights, less what has already " +
                                    "been issued against them. Every quantity can be changed before saving."),
                            style = MaterialTheme.typography.labelSmall,
                            color = muted,
                        )
                        val settled = state.due?.settled.orEmpty()
                        if (settled.isNotEmpty()) {
                            Text(
                                "Nothing due on " + settled.joinToString("; ") {
                                    "${it.productName} (${qtyText(it.expected)} expected, ${qtyText(it.issued)} already issued" +
                                        (if (it.unitName.isNotBlank()) " ${it.unitName}" else "") + ")"
                                } + ".",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.appColors.warning,
                            )
                        }
                    }
                }
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SearchableSelectDropdown(
                        selected = state.pick?.let { SelectorOption(it.id.toString(), it.name) },
                        onSelected = viewModel::onPick,
                        search = viewModel::searchItems,
                        modifier = Modifier.fillMaxWidth(),
                        label = "Item",
                        placeholder = "Select item",
                        emptyText = "No item by that name",
                        minSearchChars = 1,
                    )
                    state.pick?.let { p ->
                        Text("On hand: ${qtyText(onHand[p.id] ?: 0.0)} ${p.unitName}", style = MaterialTheme.typography.labelSmall, color = muted)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        AppTextField(
                            value = state.pickQty,
                            onValueChange = viewModel::onPickQty,
                            label = (if (state.isAdjust) "Counted" else "Quantity") +
                                (state.pick?.unitName?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""),
                            keyboardType = KeyboardType.Decimal,
                            modifier = Modifier.weight(1f),
                        )
                        SecondaryButton(text = "Add item", onClick = viewModel::addLine)
                    }
                    if (state.lines.isEmpty()) {
                        Text(
                            if (state.isIssue) {
                                "Nothing on the issue yet — load it from the kits above, or add an item by hand."
                            } else {
                                "Nothing on the list yet — add an item above."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = muted,
                        )
                    }
                    state.lines.forEach { line ->
                        val book = onHand[line.itemId] ?: 0.0
                        HorizontalDivider(color = MaterialTheme.appColors.divider)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(line.itemName, style = MaterialTheme.typography.bodySmall, fontWeight = AppFontWeight.SemiBold)
                                Text("On hand: ${qtyText(book)} ${line.unit}", style = MaterialTheme.typography.labelSmall, color = muted)
                                if (state.isAdjust) {
                                    val diff = Math.round(((line.quantity.toDoubleOrNull() ?: 0.0) - book) * 1000.0) / 1000.0
                                    Text(
                                        "Difference: ${if (diff > 0) "+" else ""}${qtyText(diff)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when {
                                            diff < 0 -> MaterialTheme.appColors.danger
                                            diff > 0 -> MaterialTheme.appColors.success
                                            else -> muted
                                        },
                                    )
                                }
                            }
                            // Editable in place: a loaded quantity is a suggestion.
                            AppTextField(
                                value = line.quantity,
                                onValueChange = { v -> viewModel.onLineQty(line.key, v) },
                                label = if (state.isAdjust) "Counted" else "Quantity",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.width(100.dp),
                            )
                            LinkButton(text = "✕", onClick = { viewModel.removeLine(line.key) }, color = MaterialTheme.appColors.danger)
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(
                    text = "Save",
                    onClick = viewModel::save,
                    isLoading = state.isSaving,
                    enabled = !state.isSaving,
                    modifier = Modifier.weight(1f),
                )
                SecondaryButton(text = "Reset", onClick = viewModel::resetForm, modifier = Modifier.weight(1f))
            }
        }
    }
}
