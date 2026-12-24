package com.example.cashbookbd.ui.realestate

import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.components.AppDialog
import com.example.cashbookbd.ui.components.LoadingOverlay
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.asTint
import com.example.cashbookbd.ui.theme.muted
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.AppCornerRadius
import com.example.cashbookbd.ui.theme.AppShape
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import com.example.cashbookbd.ui.components.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import com.example.cashbookbd.data.repository.BuildingLayout
import com.example.cashbookbd.data.repository.BuildingUnit
import com.example.cashbookbd.data.repository.LayoutFloor
import com.example.cashbookbd.data.repository.UnitSaleRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.SearchableSelectDropdown
import com.example.cashbookbd.ui.components.SummaryTile
import com.example.cashbookbd.ui.theme.accents
import com.example.cashbookbd.ui.theme.brand
import com.example.cashbookbd.ui.reports.model.SelectorOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Building Layout — the phone-sized port of the web's FlatLayout viewer. Pick a
 * building, get its floors top-down with a chip per unit coloured by status,
 * and tap a chip for the unit's read-only details (status, size, price, buyer).
 */

/** 1 Available, 2 Under Dev, 3 Completed, 4 Sold — the web's STATUS_LABELS. */
private fun statusLabel(status: Int): String = when (status) {
    1 -> "Available"
    2 -> "Under Dev"
    3 -> "Completed"
    4 -> "Sold"
    else -> "Unknown"
}

/** Client-side tallies for the summary tiles, like the web's layoutSummary. */
data class LayoutSummary(
    val floors: Int = 0,
    val units: Int = 0,
    val available: Int = 0,
    val sold: Int = 0,
    val underDev: Int = 0,
    val completed: Int = 0,
)

/** The web's Building/Grid switch — building elevation vs per-floor cards. */
enum class LayoutViewMode { BUILDING, GRID }

data class FlatLayoutUiState(
    val building: SelectorOption? = null,
    val layout: BuildingLayout? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val selectedUnit: BuildingUnit? = null,
    /** A sold unit's Paid / Due, from its sale's summary (web loadUnitPaymentSummary). */
    val unitPaymentLoading: Boolean = false,
    val unitPaid: Double? = null,
    val unitDue: Double? = null,
    /** The sale found for the selected unit; Payment Entry opens on it. */
    val unitSaleId: Long? = null,
    val viewMode: LayoutViewMode = LayoutViewMode.BUILDING,
    /** The floor tab strip's pick; null = All Floors. */
    val selectedFloor: Int? = null,
    val sessionExpired: Boolean = false,
) {
    /** Floors top-down: highest floor first, ground (1) last — like a building. */
    val sortedFloors: List<LayoutFloor>
        get() = layout?.floors.orEmpty().sortedByDescending { it.floorNo }

    /** The floors the tab strip lets through. */
    val floorsToShow: List<LayoutFloor>
        get() = sortedFloors.filter { selectedFloor == null || it.floorNo == selectedFloor }

    val summary: LayoutSummary
        get() {
            val floors = layout?.floors.orEmpty()
            val units = floors.flatMap { f -> f.flats.flatMap { it.units } }
            return LayoutSummary(
                floors = floors.size,
                units = units.size,
                available = units.count { it.status == 1 },
                sold = units.count { it.status == 4 },
                underDev = units.count { it.status == 2 },
                completed = units.count { it.status == 3 },
            )
        }
}

class FlatLayoutViewModel(
    private val repository: UnitSaleRepository,
    private val salesRepository: com.example.cashbookbd.data.repository.RealEstateSalesRepository? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FlatLayoutUiState())
    val uiState: StateFlow<FlatLayoutUiState> = _uiState.asStateFlow()

    suspend fun searchBuildings(query: String): Resource<List<SelectorOption>> =
        when (val result = repository.searchBuildings(query)) {
            is Resource.Success -> Resource.Success(
                result.data.map {
                    SelectorOption(
                        id = it.id.toString(),
                        label = it.label,
                        // buildings/ddl: label_2 = area, label_3 = branch.
                        sublabel = listOfNotNull(it.flatName, it.buildingName)
                            .filter { s -> s.isNotBlank() }
                            .joinToString(" • ")
                            .ifBlank { null },
                    )
                }
            )
            is Resource.Error -> result
            Resource.Loading -> Resource.Loading
        }

    fun onBuildingSelected(option: SelectorOption) {
        val id = option.id.toIntOrNull() ?: return
        if (_uiState.value.building?.id == option.id) return
        // The last building's layout (and its floor tab) stays on screen until
        // the new one lands, so nothing vanishes while it loads.
        _uiState.update {
            it.copy(building = option, error = null, selectedUnit = null, isLoading = true)
        }
        viewModelScope.launch {
            when (val result = repository.getBuildingLayout(id)) {
                is Resource.Success -> _uiState.update {
                    it.copy(layout = result.data, selectedFloor = null, isLoading = false, error = null)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        layout = null,
                        selectedFloor = null,
                        isLoading = false,
                        error = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onUnitClicked(unit: BuildingUnit) {
        _uiState.update {
            it.copy(
                selectedUnit = unit,
                unitPaid = unit.paidAmount,
                unitDue = unit.dueAmount,
                unitSaleId = unit.saleId,
                unitPaymentLoading = false,
            )
        }
        loadUnitPaymentSummary(unit)
    }

    /**
     * A sold unit's Paid / Due (web FlatLayout.tsx:411-433): find its sale,
     * then read the sale's summary. Only for status 4; a miss leaves the
     * layout's own figures (or "-").
     */
    private fun loadUnitPaymentSummary(unit: BuildingUnit) {
        val repo = salesRepository ?: return
        if (unit.status != 4) return
        _uiState.update { it.copy(unitPaymentLoading = true) }
        viewModelScope.launch {
            val saleId = repo.findSaleIdForUnit(
                knownSaleId = unit.saleId,
                unitId = unit.id,
                unitNo = unit.unitNo,
                isParking = unit.isParking,
                searchText = unit.customerMobile?.takeIf { it.isNotBlank() }
                    ?: unit.customerName?.takeIf { it.isNotBlank() }
                    ?: unit.unitNo,
            )
            val (paid, due) = if (saleId != null) repo.fetchPaidDue(saleId) else null to null
            _uiState.update {
                if (it.selectedUnit?.id != unit.id) it else it.copy(
                    unitPaymentLoading = false,
                    unitSaleId = saleId ?: it.unitSaleId,
                    unitPaid = paid ?: it.unitPaid,
                    unitDue = due ?: it.unitDue,
                )
            }
        }
    }

    fun onUnitDialogDismissed() = _uiState.update {
        it.copy(selectedUnit = null, unitPaid = null, unitDue = null, unitSaleId = null, unitPaymentLoading = false)
    }
    fun onViewModeChange(mode: LayoutViewMode) = _uiState.update { it.copy(viewMode = mode) }
    fun onFloorSelected(floorNo: Int?) = _uiState.update { it.copy(selectedFloor = floorNo) }
    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                FlatLayoutViewModel(
                    repository = ServiceLocator.provideUnitSaleRepository(appContext),
                    salesRepository = ServiceLocator.provideRealEstateSalesRepository(appContext),
                )
            }
        }
    }
}

@Composable
fun FlatLayoutScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FlatLayoutViewModel = viewModel(
        factory = FlatLayoutViewModel.provideFactory(LocalContext.current)
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    AuthenticatedShell(
        title = state.layout?.building ?: "Building Layout",
        currentRoute = Routes.REAL_ESTATE,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ScreenGutter, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.field),
            ) {
                SearchableSelectDropdown(
                    selected = state.building,
                    onSelected = viewModel::onBuildingSelected,
                    search = viewModel::searchBuildings,
                    label = "Select Building",
                    placeholder = "Type 2+ chars to search…",
                    emptyText = "No buildings found",
                    minSearchChars = UnitSaleRepository.DDL_MIN_CHARS,
                )

                when {
                    // First load only: a reload keeps the last layout up under the overlay.
                    state.isLoading && state.layout == null -> LoadingState()

                    state.error != null -> Text(
                        text = state.error!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    )

                    state.layout == null -> Text(
                        text = "Please select a building to view floors & units.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    )

                    else -> {
                        SummaryTiles(state.summary)
                        FloorTabStrip(
                            floors = state.sortedFloors,
                            totalUnits = state.summary.units,
                            selectedFloor = state.selectedFloor,
                            onFloorSelected = viewModel::onFloorSelected,
                        )
                        ViewModeToggle(mode = state.viewMode, onChange = viewModel::onViewModeChange)
                        when (state.viewMode) {
                            LayoutViewMode.BUILDING -> BuildingElevation(
                                buildingName = state.layout?.building.orEmpty(),
                                floors = state.floorsToShow,
                                onUnitClick = viewModel::onUnitClicked,
                            )
                            LayoutViewMode.GRID ->
                                state.floorsToShow.forEach { floor -> FloorCard(floor, viewModel::onUnitClicked) }
                        }
                    }
                }
            }
            // Over the layout, not in it: the floors stay put while the next building loads.
            LoadingOverlay(state.isLoading && state.layout != null)
        }
    }

    state.selectedUnit?.let { unit ->
        UnitDetailsDialog(
            unit = unit,
            paid = state.unitPaid,
            due = state.unitDue,
            paymentLoading = state.unitPaymentLoading,
            onDismiss = viewModel::onUnitDialogDismissed,
            // The web popup's four buttons (FlatLayout.tsx:1071-1111).
            onSale = {
                viewModel.onUnitDialogDismissed()
                // The unit rides along, so the form opens on it (web FlatLayout.tsx:469-474).
                navController.navigate(
                    Routes.UNIT_SALE + "?unitId=" + unit.id + "&unitNo=" + android.net.Uri.encode(unit.unitNo),
                )
            },
            onPaymentEntry = {
                // The sale the popup resolved, preselected (web FlatLayout.tsx:476-495).
                val saleId = state.unitSaleId ?: unit.saleId
                viewModel.onUnitDialogDismissed()
                navController.navigate(
                    if (saleId != null) Routes.UNIT_PAYMENT_ADD + "?saleId=" + saleId else Routes.UNIT_PAYMENT_ADD,
                )
            },
            onEditUnit = {
                viewModel.onUnitDialogDismissed()
                navController.navigate(Routes.reCrudEditBase("reUnits") + "/" + unit.id)
            },
            onUnitList = {
                viewModel.onUnitDialogDismissed()
                navController.navigate(Routes.appListView("reUnits"))
            },
        )
    }
}

/**
 * Floors / Total Units / Available / Sold / Under Dev / Completed — the web's
 * six stat cards, each figure in its own accent colour.
 */
@Composable
private fun SummaryTiles(summary: LayoutSummary) {
    val accents = MaterialTheme.accents
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CountTile("Floors", summary.floors, accents.purple, Modifier.weight(1f))
            CountTile("Total Units", summary.units, accents.blue, Modifier.weight(1f))
            CountTile("Available", summary.available, MaterialTheme.appColors.success, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CountTile("Sold", summary.sold, accents.red, Modifier.weight(1f))
            CountTile("Under Dev", summary.underDev, accents.amber, Modifier.weight(1f))
            CountTile("Completed", summary.completed, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
        }
    }
}

@Composable
private fun CountTile(
    label: String,
    count: Int,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    SummaryTile(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = AmountFormat.count(count),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = AppFontWeight.Bold,
            color = tint,
        )
    }
}

/**
 * The web's floor tab strip: "All Floors" plus one pill per floor, each with a
 * unit-count badge; scrolls sideways on a phone.
 */
@Composable
private fun FloorTabStrip(
    floors: List<LayoutFloor>,
    totalUnits: Int,
    selectedFloor: Int?,
    onFloorSelected: (Int?) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FloorTab(
            label = "All Floors",
            count = totalUnits,
            selected = selectedFloor == null,
            onClick = { onFloorSelected(null) },
        )
        // Tabs run ground-up like the web strip.
        floors.sortedBy { it.floorNo }.forEach { floor ->
            FloorTab(
                label = "Floor ${floor.floorNo}",
                count = floor.flats.sumOf { it.units.size },
                selected = selectedFloor == floor.floorNo,
                onClick = { onFloorSelected(floor.floorNo) },
            )
        }
    }
}

@Composable
private fun FloorTab(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = AppShape,
        color = if (selected) scheme.primary else scheme.surfaceContainerHigh,
        contentColor = if (selected) scheme.onPrimary else scheme.onSurface,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = AppFontWeight.SemiBold,
                maxLines = 1,
            )
            Surface(
                shape = AppShape,
                color = LocalContentColorFraction(),
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = AppFontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
        }
    }
}

/** The count badge's soft backdrop, derived from the pill's own ink. */
@Composable
private fun LocalContentColorFraction() =
    androidx.compose.material3.LocalContentColor.current.asTint()

/** The web's Building / Grid segmented switch, right-aligned. */
@Composable
private fun ViewModeToggle(mode: LayoutViewMode, onChange: (LayoutViewMode) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        Surface(
            shape = AppShape,
            color = scheme.surfaceContainerHigh,
        ) {
            Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                ViewModeSegment("Building", mode == LayoutViewMode.BUILDING) {
                    onChange(LayoutViewMode.BUILDING)
                }
                ViewModeSegment("Grid", mode == LayoutViewMode.GRID) {
                    onChange(LayoutViewMode.GRID)
                }
            }
        }
    }
}

@Composable
private fun ViewModeSegment(label: String, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = AppShape,
        color = if (selected) scheme.primary else scheme.surfaceContainerHigh,
        contentColor = if (selected) scheme.onPrimary else scheme.onSurface,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = AppFontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}

// ---------------------------------------------------------------------------
// Building view — the web's elevation: nameplate, rooftop, floors stacked
// top-down, each with its numbered left rail and gradient unit tiles.
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuildingElevation(
    buildingName: String,
    floors: List<LayoutFloor>,
    onUnitClick: (BuildingUnit) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Nameplate + rooftop.
            if (buildingName.isNotBlank()) {
                Surface(
                    shape = AppShape,
                    color = scheme.secondaryContainer,
                    contentColor = scheme.onSecondaryContainer,
                ) {
                    Text(
                        text = buildingName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = AppFontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                    )
                }
                Spacer(Modifier.height(6.dp))
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.8f)
                    .height(10.dp)
                    .clip(RoundedCornerShape(topStart = AppCornerRadius, topEnd = AppCornerRadius))
                    .background(scheme.surfaceContainerHighest),
            )

            floors.forEachIndexed { index, floor ->
                if (index > 0) {
                    HorizontalDivider(
                        color = scheme.outlineVariant,
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }
                FloorRow(floor = floor, onUnitClick = onUnitClick)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FloorRow(floor: LayoutFloor, onUnitClick: (BuildingUnit) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val units = floor.flats.flatMap { it.units }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The numbered left rail: floor circle, caption and unit-count badge.
        Column(
            modifier = Modifier.width(56.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(shape = CircleShape, color = scheme.surfaceContainerHighest) {
                Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = floor.floorNo.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = AppFontWeight.Bold,
                    )
                }
            }
            Text(
                text = if (floor.floorNo == 1) "GROUND" else "FLOOR",
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
            )
            Surface(shape = CircleShape, color = MaterialTheme.appColors.success) {
                Text(
                    text = units.size.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = AppFontWeight.Bold,
                    color = MaterialTheme.brand.onGradient,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f),
        ) {
            units.forEach { unit -> GradientUnitTile(unit, onUnitClick) }
        }
    }
}

/**
 * A gradient unit tile — the web viewer's status colours from
 * [com.example.cashbookbd.ui.theme.BrandPalette.unitStatus], always with the
 * on-gradient ink; parking swaps the status caption for "Parking".
 */
@Composable
private fun GradientUnitTile(unit: BuildingUnit, onClick: (BuildingUnit) -> Unit) {
    val brand = MaterialTheme.brand
    val colors = brand.unitStatus[unit.status] ?: brand.unitStatus.getValue(0)
    Column(
        modifier = Modifier
            .clip(AppShape)
            .background(Brush.verticalGradient(colors))
            .clickable { onClick(unit) }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = unit.unitNo,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = AppFontWeight.Bold,
            color = brand.onGradient,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = if (unit.isParking) "Parking" else statusLabel(unit.status),
            style = MaterialTheme.typography.labelSmall,
            color = brand.onGradient.muted(),
            maxLines = 1,
        )
    }
}

/**
 * One floor: named after its single flat when it has one, "Ground" for
 * floor_no 1, otherwise "Floor {n}" — with a chip per unit.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FloorCard(floor: LayoutFloor, onUnitClick: (BuildingUnit) -> Unit) {
    val singleFlatName = floor.flats.singleOrNull()?.flatName?.takeIf { it.isNotBlank() }
    val title = singleFlatName
        ?: if (floor.floorNo == 1) "Ground" else "Floor ${floor.floorNo}"
    val units = floor.flats.flatMap { it.units }
    val unitCount = units.count { !it.isParking }
    val parkingCount = units.count { it.isParking }
    val countsText = listOfNotNull(
        unitCount.takeIf { it > 0 }?.let { "$it Unit" + if (it > 1) "s" else "" },
        parkingCount.takeIf { it > 0 }?.let { "$it Parking" },
    ).joinToString(", ").ifBlank { "No units" }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = AppFontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = countsText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
            floor.flats.forEachIndexed { index, flat ->
                if (index > 0) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
                // A flat header only helps once there is more than one flat.
                if (floor.flats.size > 1 && flat.flatName.isNotBlank()) {
                    Text(
                        text = flat.flatName,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
                if (flat.units.isEmpty()) {
                    Text(
                        text = "No units",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        flat.units.forEach { unit -> UnitChip(unit, onUnitClick) }
                    }
                }
            }
        }
    }
}

/**
 * A unit chip coloured by status — all colours theme-derived: Available →
 * primaryContainer, Under Dev → secondaryContainer, Completed → surfaceVariant,
 * Sold → tertiaryContainer, unknown → outlined surface. Parking shows a "P".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnitChip(unit: BuildingUnit, onClick: (BuildingUnit) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val (container, content) = when (unit.status) {
        1 -> scheme.primaryContainer to scheme.onPrimaryContainer
        2 -> scheme.secondaryContainer to scheme.onSecondaryContainer
        3 -> scheme.surfaceVariant to scheme.onSurfaceVariant
        4 -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        else -> scheme.surfaceContainerHigh to scheme.onSurface
    }
    val border: BorderStroke? =
        if (unit.status !in 1..4) BorderStroke(1.dp, scheme.outline) else null

    Surface(
        onClick = { onClick(unit) },
        shape = AppShape,
        color = container,
        contentColor = content,
        border = border,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = unit.unitNo,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = AppFontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (unit.isParking) {
                    Spacer(Modifier.size(4.dp))
                    Surface(
                        shape = AppShape,
                        color = content.asTint(),
                        contentColor = content,
                    ) {
                        Text(
                            text = "P",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = AppFontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    }
                }
            }
            Text(
                text = statusLabel(unit.status),
                style = MaterialTheme.typography.labelSmall,
                color = content.muted(),
            )
        }
    }
}

/**
 * The web's Unit Details modal: the unit, its customer, Paid / Due from the
 * sale's summary, and the four actions — Sale / Booking on an available unit,
 * Payment Entry on a sold one, Edit Unit and Unit List always.
 */
@Composable
private fun UnitDetailsDialog(
    unit: BuildingUnit,
    paid: Double?,
    due: Double?,
    paymentLoading: Boolean,
    onDismiss: () -> Unit,
    onSale: () -> Unit,
    onPaymentEntry: () -> Unit,
    onEditUnit: () -> Unit,
    onUnitList: () -> Unit,
) {
    AppDialog(
        title = unit.unitNo,
        confirmText = "Close",
        onConfirm = onDismiss,
        onDismiss = onDismiss,
        showDismiss = false,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DetailRow("Status", statusLabel(unit.status))
                DetailRow("Type", if (unit.isParking) "Parking" else "Unit")
                DetailRow(
                    "Size",
                    if (unit.sizeSqft > 0) "${AmountFormat.format(unit.sizeSqft, 0)} sqft" else "-",
                )
                DetailRow(
                    "Rate",
                    if (unit.salePrice > 0) AmountFormat.format(unit.salePrice, 0) else "-",
                )
                DetailRow(
                    "Total Price",
                    unit.totalPrice?.let { AmountFormat.format(it, 0) } ?: "-",
                )
                if (!unit.customerName.isNullOrBlank() || !unit.customerMobile.isNullOrBlank()) {
                    HorizontalDivider(color = MaterialTheme.appColors.divider)
                    DetailRow("Customer", unit.customerName ?: "-")
                    // Grouped by the branch's pattern (dc17c5a); display only.
                    val mobileFormat = com.example.cashbookbd.di.ServiceLocator
                        .provideSessionManager(androidx.compose.ui.platform.LocalContext.current)
                        .state.collectAsStateWithLifecycle().value.settings?.mobileNumberFormat.orEmpty()
                    DetailRow(
                        "Mobile",
                        unit.customerMobile
                            ?.let { com.example.cashbookbd.core.MobileFormat.format(it, mobileFormat) }
                            ?: "-",
                    )
                }
                HorizontalDivider(color = MaterialTheme.appColors.divider)
                DetailRow("Paid", if (paymentLoading) "Loading…" else paid?.let { AmountFormat.format(it) } ?: "-")
                DetailRow("Due", if (paymentLoading) "Loading…" else due?.let { AmountFormat.format(it) } ?: "-")
                Spacer(Modifier.size(4.dp))
                // Full-width buttons, one per line (phone layout rules).
                if (unit.status == 1) {
                    com.example.cashbookbd.ui.components.PrimaryButton(
                        text = "Sale / Booking",
                        onClick = onSale,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (unit.status == 4) {
                    com.example.cashbookbd.ui.components.PrimaryButton(
                        text = "Payment Entry",
                        onClick = onPaymentEntry,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                com.example.cashbookbd.ui.components.SecondaryButton(
                    text = "Edit Unit",
                    onClick = onEditUnit,
                    modifier = Modifier.fillMaxWidth(),
                )
                com.example.cashbookbd.ui.components.SecondaryButton(
                    text = "Unit List",
                    onClick = onUnitList,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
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
            textAlign = TextAlign.End,
        )
    }
}
