package com.example.cashbookbd.ui.products

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.NewUnit
import com.example.cashbookbd.data.repository.ProductRepository
import com.example.cashbookbd.di.ServiceLocator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Backs the Add Unit form: collects the fields and saves them. */
class AddUnitViewModel(
    private val repository: ProductRepository,
    /** Non-null for the edit route: loads that unit and Save updates it. */
    editId: String? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddUnitUiState(editId = editId, isLoading = editId != null))
    val uiState: StateFlow<AddUnitUiState> = _uiState.asStateFlow()

    init {
        editId?.let { load(it) }
    }

    private fun load(id: String) {
        viewModelScope.launch {
            when (val result = repository.fetchUnit(id)) {
                is Resource.Success -> _uiState.update {
                    val record = result.data
                    it.copy(
                        isLoading = false,
                        name = record.name,
                        shortName = record.shortName,
                        description = record.description,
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

    fun onName(value: String) = _uiState.update { it.copy(name = value) }
    fun onShortName(value: String) = _uiState.update { it.copy(shortName = value) }
    fun onDescription(value: String) = _uiState.update { it.copy(description = value) }

    fun save() {
        val state = _uiState.value
        if (!state.canSave) return
        _uiState.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            val record = NewUnit(
                name = state.name,
                shortName = state.shortName,
                description = state.description,
            )
            val result = state.editId?.let { repository.updateUnit(it, record) }
                ?: repository.storeUnit(record)
            when (result) {
                is Resource.Success -> _uiState.update {
                    it.copy(isSaving = false, savedMessage = result.data)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isSaving = false,
                        error = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onErrorShown() = _uiState.update { it.copy(error = null) }
    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context, editId: String? = null) = viewModelFactory {
            initializer {
                AddUnitViewModel(
                    ServiceLocator.provideProductRepository(context.applicationContext),
                    editId = editId?.takeIf { it.isNotBlank() },
                )
            }
        }
    }
}
