package com.example.cashbookbd.ui.orders

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.DeliveryHistory
import com.example.cashbookbd.data.repository.OrderDeliveryRepository
import com.example.cashbookbd.data.repository.OrderReportsRepository
import com.example.cashbookbd.data.repository.UndeliveryLine
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * State for the two delivery reports: the Undelivery Report (every order's
 * outstanding lines) and the Delivery History (one order's deliveries).
 */
data class OrderDeliveryUiState(
    // Filters — Undelivery
    val orderType: String = "",
    val status: String = "1",
    val search: String = "",
    /**
     * Order Start / End Date (web OrdersUndelivery.tsx:198-199, 417-447):
     * blank by default, so every date is read; sent as start_date / end_date.
     */
    val startDate: SimpleDate? = null,
    val endDate: SimpleDate? = null,
    /** False lists every line, delivered ones included; true is the report's default. */
    val onlyUndelivered: Boolean = true,

    // Undelivery results
    val isUndeliveryLoading: Boolean = false,
    val undeliveryError: String? = null,
    val lines: List<UndeliveryLine> = emptyList(),

    // Delivery History
    val selectedOrder: SelectorOption? = null,
    val isHistoryLoading: Boolean = false,
    val historyError: String? = null,
    val history: DeliveryHistory? = null,

    val sessionExpired: Boolean = false,
) {
    val totalOrderQty: Double get() = lines.sumOf { it.orderQty }
    val totalContractQty: Double get() = lines.sumOf { it.contractQty ?: 0.0 }
    val totalDeliveredQty: Double get() = lines.sumOf { it.deliveredQty }
    val totalRemainingQty: Double get() = lines.sumOf { it.remainingQty }
    val totalRemainingAmount: Double get() = lines.sumOf { it.remainingAmount }
}

/**
 * Drives both delivery reports. The undelivered set is read from
 * `invoice/order/list` (its per-line `remaining_qty`), and one order's
 * deliveries from `invoice/order/transaction/{id}` — see
 * [OrderDeliveryRepository].
 */
class OrderDeliveryViewModel(
    private val repository: OrderDeliveryRepository,
    /** The order type-ahead, shared with Order With Transaction. */
    private val orderSearchRepository: OrderReportsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(OrderDeliveryUiState())
    val uiState: StateFlow<OrderDeliveryUiState> = _uiState.asStateFlow()

    init {
        loadUndelivered()
    }

    // ------------------------------------------------------------------
    // Undelivery
    // ------------------------------------------------------------------

    fun onOrderType(value: String) = _uiState.update { it.copy(orderType = value) }

    fun onStatus(value: String) = _uiState.update { it.copy(status = value) }

    fun onSearch(value: String) = _uiState.update { it.copy(search = value) }

    fun onStartDate(value: SimpleDate) = _uiState.update { it.copy(startDate = value) }

    fun onEndDate(value: SimpleDate) = _uiState.update { it.copy(endDate = value) }

    /** The start field's calendar can pick a whole range, like the web's onRange. */
    fun onDateRange(start: SimpleDate, end: SimpleDate) =
        _uiState.update { it.copy(startDate = start, endDate = end) }

    /**
     * Switches between "only undelivered" and "every line". It re-reads, since
     * the undelivered filter is applied while the answer is being parsed —
     * nothing is refetched from the server.
     */
    fun onOnlyUndelivered(value: Boolean) {
        _uiState.update { it.copy(onlyUndelivered = value) }
        loadUndelivered()
    }

    fun loadUndelivered() {
        val state = _uiState.value
        if (state.isUndeliveryLoading) return
        _uiState.update { it.copy(isUndeliveryLoading = true, undeliveryError = null) }

        viewModelScope.launch {
            when (val result = repository.fetchUndelivered(
                orderType = state.orderType,
                status = state.status,
                startDate = state.startDate?.toApi().orEmpty(),
                endDate = state.endDate?.toApi().orEmpty(),
                search = state.search,
                onlyUndelivered = state.onlyUndelivered,
            )) {
                is Resource.Success -> _uiState.update {
                    it.copy(isUndeliveryLoading = false, lines = result.data, undeliveryError = null)
                }

                is Resource.Error -> _uiState.update {
                    it.copy(
                        isUndeliveryLoading = false,
                        lines = emptyList(),
                        undeliveryError = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }

                Resource.Loading -> Unit
            }
        }
    }

    fun resetUndelivery() {
        _uiState.update { it.copy(orderType = "", status = "1", search = "", startDate = null, endDate = null, onlyUndelivered = true) }
        loadUndelivered()
    }

    // ------------------------------------------------------------------
    // Delivery History
    // ------------------------------------------------------------------

    fun onOrderSelected(option: SelectorOption) =
        _uiState.update { it.copy(selectedOrder = option) }

    /** The order type-ahead; the dropdown owns its own debounce. */
    suspend fun searchOrders(query: String): Resource<List<SelectorOption>> =
        orderSearchRepository.searchOrders(query)

    /**
     * Loads one order's deliveries. Opened from the Orders list with an id
     * already in hand, so it accepts the id directly as well as the picked
     * option.
     */
    fun loadHistory(orderId: Int? = null, orderLabel: String? = null) {
        val state = _uiState.value
        val id = orderId
            ?: state.selectedOrder?.id?.toIntOrNull()
            ?: return
        if (state.isHistoryLoading) return

        val label = orderLabel ?: state.selectedOrder?.label.orEmpty()
        if (state.selectedOrder?.id != id.toString()) {
            _uiState.update {
                it.copy(selectedOrder = SelectorOption(id = id.toString(), label = label.ifBlank { id.toString() }))
            }
        }

        _uiState.update { it.copy(isHistoryLoading = true, historyError = null) }
        viewModelScope.launch {
            when (val result = repository.fetchDeliveryHistory(id)) {
                is Resource.Success -> _uiState.update {
                    it.copy(isHistoryLoading = false, history = result.data, historyError = null)
                }

                is Resource.Error -> _uiState.update {
                    it.copy(
                        isHistoryLoading = false,
                        history = null,
                        historyError = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }

                Resource.Loading -> Unit
            }
        }
    }

    fun resetHistory() = _uiState.update {
        it.copy(selectedOrder = null, history = null, historyError = null)
    }

    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                OrderDeliveryViewModel(
                    repository = ServiceLocator.provideOrderDeliveryRepository(appContext),
                    orderSearchRepository = ServiceLocator.provideOrderReportsRepository(appContext),
                )
            }
        }
    }
}
