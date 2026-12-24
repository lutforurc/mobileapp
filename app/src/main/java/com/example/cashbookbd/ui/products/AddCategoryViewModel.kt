package com.example.cashbookbd.ui.products

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.NewCategory
import com.example.cashbookbd.data.repository.ProductRepository
import com.example.cashbookbd.di.ServiceLocator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Backs the Add Category form: collects the fields and saves them. */
class AddCategoryViewModel(
    private val repository: ProductRepository,
    /** Non-null for the edit route: loads that category and Save updates it. */
    editId: String? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddCategoryUiState(editId = editId, isLoading = editId != null))
    val uiState: StateFlow<AddCategoryUiState> = _uiState.asStateFlow()

    init {
        editId?.let { load(it) }
    }

    private fun load(id: String) {
        viewModelScope.launch {
            when (val result = repository.fetchCategory(id)) {
                is Resource.Success -> _uiState.update {
                    val record = result.data
                    it.copy(
                        isLoading = false,
                        name = record.name,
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
    fun onDescription(value: String) = _uiState.update { it.copy(description = value) }

    fun save() {
        val state = _uiState.value
        if (!state.canSave) return
        _uiState.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            val record = NewCategory(
                name = state.name,
                description = state.description,
            )
            val result = state.editId?.let { repository.updateCategory(it, record) }
                ?: repository.storeCategory(record)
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
                AddCategoryViewModel(
                    ServiceLocator.provideProductRepository(context.applicationContext),
                    editId = editId?.takeIf { it.isNotBlank() },
                )
            }
        }
    }
}
