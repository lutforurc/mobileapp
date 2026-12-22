package com.example.cashbookbd.ui.customerportal

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cashbookbd.data.repository.CustomerPortalRepository
import com.example.cashbookbd.data.repository.PortalAccount
import com.example.cashbookbd.data.repository.PortalResult
import com.example.cashbookbd.data.repository.PortalStatement
import com.example.cashbookbd.data.repository.PortalTotals
import com.example.cashbookbd.data.repository.PortalVoucher
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.reports.model.SimpleDate
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CustomerPortalUiState(
    val isLoading: Boolean = true,
    val problem: PortalMessage? = null,
    /** The session is over; the screen leaves for the sign-in. */
    val signedOut: Boolean = false,
    val account: PortalAccount? = null,
    val totals: PortalTotals? = null,
    // This month so far, like the web's statement.
    val from: SimpleDate = SimpleDate.today().copy(day = 1),
    val to: SimpleDate = SimpleDate.today(),
    val branchId: Long? = null,
    val statement: PortalStatement? = null,
    val isStatementLoading: Boolean = false,
    val statementProblem: PortalMessage? = null,
    val voucherOpen: Boolean = false,
    val voucher: PortalVoucher? = null,
    val voucherProblem: PortalMessage? = null,
    val isSavingPassword: Boolean = false,
    val passwordProblem: PortalMessage? = null,
    /** The password was changed: the form closes and says so. */
    val passwordSaved: Boolean = false,
)

class CustomerPortalViewModel(private val repository: CustomerPortalRepository) : ViewModel() {

    private val _state = MutableStateFlow(CustomerPortalUiState())
    val state: StateFlow<CustomerPortalUiState> = _state.asStateFlow()

    private var statementJob: Job? = null
    private var voucherJob: Job? = null

    init { refresh() }

    fun refresh() {
        _state.update { it.copy(isLoading = true, problem = null) }
        viewModelScope.launch {
            val account = async { repository.account() }
            val totals = async { repository.totals() }
            val a = account.await()
            val t = totals.await()
            if (expired(a) || expired(t)) return@launch
            _state.update {
                it.copy(
                    isLoading = false,
                    account = (a as? PortalResult.Ok)?.data ?: it.account,
                    totals = (t as? PortalResult.Ok)?.data ?: it.totals,
                    problem = a.problem() ?: t.problem(),
                )
            }
        }
        if (_state.value.statement != null) loadStatement()
    }

    fun onRange(from: SimpleDate, to: SimpleDate) = _state.update { it.copy(from = from, to = to) }

    fun onBranch(id: Long?) {
        _state.update { it.copy(branchId = id) }
        loadStatement()
    }

    fun loadStatement() {
        // The last question asked is the one answered.
        statementJob?.cancel()
        _state.update { it.copy(isStatementLoading = true, statementProblem = null) }
        statementJob = viewModelScope.launch {
            val s = _state.value
            val result = repository.statement(s.from.toApi(), s.to.toApi(), s.branchId)
            if (expired(result)) return@launch
            _state.update {
                it.copy(
                    isStatementLoading = false,
                    statement = (result as? PortalResult.Ok)?.data ?: it.statement,
                    statementProblem = result.problem(),
                )
            }
        }
    }

    fun openVoucher(id: Long) {
        voucherJob?.cancel()
        _state.update { it.copy(voucherOpen = true, voucher = null, voucherProblem = null) }
        voucherJob = viewModelScope.launch {
            val result = repository.voucher(id, _state.value.account?.profile?.coa4Id)
            if (expired(result)) return@launch
            _state.update { it.copy(voucher = (result as? PortalResult.Ok)?.data, voucherProblem = result.problem()) }
        }
    }

    fun closeVoucher() {
        voucherJob?.cancel()
        _state.update { it.copy(voucherOpen = false) }
    }

    fun changePassword(current: String?, new: String, confirm: String) {
        if (_state.value.isSavingPassword) return
        _state.update { it.copy(isSavingPassword = true, passwordProblem = null) }
        viewModelScope.launch {
            val result = repository.changePassword(current, new, confirm)
            if (expired(result)) return@launch
            _state.update {
                it.copy(
                    isSavingPassword = false,
                    passwordProblem = result.problem(),
                    passwordSaved = result is PortalResult.Ok,
                    account = if (result is PortalResult.Ok) it.account?.copy(mustChangePassword = false) else it.account,
                )
            }
        }
    }

    fun onPasswordFormClosed() = _state.update { it.copy(passwordSaved = false, passwordProblem = null) }

    fun logout() {
        repository.logout()
        _state.update { it.copy(signedOut = true) }
    }

    private fun expired(result: PortalResult<*>): Boolean {
        if (result !is PortalResult.Expired) return false
        _state.update { it.copy(signedOut = true) }
        return true
    }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer { CustomerPortalViewModel(ServiceLocator.provideCustomerPortalRepository(context.applicationContext)) }
        }
    }
}
