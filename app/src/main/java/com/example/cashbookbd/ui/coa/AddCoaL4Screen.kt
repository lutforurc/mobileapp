package com.example.cashbookbd.ui.coa

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.example.cashbookbd.data.repository.CoaRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SearchableSelectDropdown
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.appColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The Name field's server-side limit for the Bangla name (`name_local` max:100). */
private const val COA_L4_LOCAL_MAX = 100

/** The Name field's server-side limit (`name` max:255). */
private const val COA_L4_NAME_MAX = 255

/** AddCoaL4.tsx:30 — a new head reports to id 3 until changed. */
private const val DEFAULT_REPORTING_TO_ID = "3"

data class AddCoaL4UiState(
    val isEdit: Boolean = false,
    val isFormLoading: Boolean = true,
    /** Prefill failure, or a shared head that cannot be edited: full screen, with Back. */
    val formError: String? = null,
    val reportTos: List<SelectorOption> = emptyList(),
    val selectedL3: SelectorOption? = null,
    val reportingToId: String = DEFAULT_REPORTING_TO_ID,
    val name: String = "",
    val nameLocal: String = "",
    /** Language Setup runs a local language: the Bangla box shows and is required. */
    val localLanguageEnabled: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val savedMessage: String? = null,
    val sessionExpired: Boolean = false,
) {
    val selectedReportTo: SelectorOption?
        get() = reportTos.firstOrNull { it.id == reportingToId }

    /** AddCoaL4.tsx:179-196: group head, reporting to and name; Bangla too with a local language. */
    val canSave: Boolean
        get() = !isSaving && !isFormLoading && formError == null &&
            selectedL3 != null &&
            reportingToId.isNotBlank() &&
            name.isNotBlank() &&
            (!localLanguageEnabled || nameLocal.isNotBlank())
}

/**
 * Backs the Add/Edit CoA Level 4 form: the Reporting To list from the L4 list
 * payload, the stored head on edit (`coal4/{id}`), and save via store/update.
 */
class AddCoaL4ViewModel(
    private val coaId: String?,
    private val repository: CoaRepository,
    localLanguageEnabled: Boolean,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AddCoaL4UiState(isEdit = coaId != null, localLanguageEnabled = localLanguageEnabled)
    )
    val uiState: StateFlow<AddCoaL4UiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        _uiState.update { it.copy(isFormLoading = true, formError = null) }
        viewModelScope.launch {
            val reportTos = repository.loadL4ReportTos()
            _uiState.update { it.copy(reportTos = reportTos) }
            if (coaId == null) {
                _uiState.update { it.copy(isFormLoading = false) }
                return@launch
            }
            when (val details = repository.loadCoaL4(coaId)) {
                is Resource.Success -> _uiState.update { state ->
                    val d = details.data
                    if (d.isGlobal) {
                        state.copy(isFormLoading = false, formError = "This is a shared account and cannot be edited.")
                    } else {
                        state.copy(
                            isFormLoading = false,
                            selectedL3 = d.l3,
                            reportingToId = d.reportingToId ?: DEFAULT_REPORTING_TO_ID,
                            name = d.name.take(COA_L4_NAME_MAX),
                            nameLocal = d.nameLocal.take(COA_L4_LOCAL_MAX),
                        )
                    }
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isFormLoading = false,
                        formError = details.message,
                        sessionExpired = it.sessionExpired || details.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    suspend fun searchL3(keyword: String): Resource<List<SelectorOption>> = repository.searchL3(keyword)

    fun onL3Selected(option: SelectorOption) = _uiState.update { it.copy(selectedL3 = option) }
    fun onL3Cleared() = _uiState.update { it.copy(selectedL3 = null) }
    fun onReportToSelected(option: SelectorOption) = _uiState.update { it.copy(reportingToId = option.id) }
    fun onName(value: String) = _uiState.update { it.copy(name = value.take(COA_L4_NAME_MAX)) }
    fun onNameLocal(value: String) = _uiState.update { it.copy(nameLocal = value.take(COA_L4_LOCAL_MAX)) }

    fun save() {
        val state = _uiState.value
        if (!state.canSave) return
        val l3 = state.selectedL3 ?: return
        _uiState.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            val result = repository.saveCoaL4(
                coaId = coaId,
                l3Id = l3.id,
                reportingToId = state.reportingToId,
                name = state.name,
                nameLocal = state.nameLocal,
            )
            when (result) {
                is Resource.Success -> _uiState.update { it.copy(isSaving = false, savedMessage = result.data) }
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
        fun provideFactory(context: Context, coaId: String?) = viewModelFactory {
            initializer {
                val app = context.applicationContext
                AddCoaL4ViewModel(
                    coaId = coaId,
                    repository = ServiceLocator.provideCoaRepository(app),
                    localLanguageEnabled = ServiceLocator.provideSessionManager(app)
                        .state.value.settings?.companyLocalLanguage != null,
                )
            }
        }
    }
}

/**
 * Adds or edits a CoA Level 4 (Accounts Head) — a port of the web's
 * /coal4/add-coal4 and /coal4/edit-coal4/:id (AddCoaL4.tsx): Accounts Group
 * Head search, Reporting To, Name and, with a local language, Name (Bangla).
 * [coaId] null means create; set means edit, prefilled from `coal4/{id}`.
 */
@Composable
fun AddCoaL4Screen(
    navController: NavHostController,
    onLogout: () -> Unit,
    coaId: String? = null,
    modifier: Modifier = Modifier,
) {
    val viewModel: AddCoaL4ViewModel = viewModel(
        key = coaId?.let { "edit-coal4-$it" } ?: "add-coal4",
        factory = AddCoaL4ViewModel.provideFactory(LocalContext.current, coaId),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }
    LaunchedEffect(state.error) {
        val message = state.error ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.onErrorShown()
    }
    // Saved: hand the confirmation to the list, which reloads and shows it.
    LaunchedEffect(state.savedMessage) {
        val message = state.savedMessage ?: return@LaunchedEffect
        navController.previousBackStackEntry?.savedStateHandle?.set(Routes.CREATED_MESSAGE, message)
        navController.popBackStack()
    }

    AuthenticatedShell(
        title = if (state.isEdit) "Edit Accounts Head" else "New Accounts Head",
        currentRoute = Routes.CUSTOMERS,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                state.isFormLoading -> Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingState()
                }

                state.formError != null -> Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = state.formError.orEmpty(),
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(16.dp))
                        PrimaryButton(text = "Retry", onClick = viewModel::load, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        SecondaryButton(text = "Back", onClick = { navController.popBackStack() }, modifier = Modifier.fillMaxWidth())
                    }
                }

                else -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = ScreenGutter, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(Spacing.field),
                ) {
                    SearchableSelectDropdown(
                        selected = state.selectedL3,
                        onSelected = viewModel::onL3Selected,
                        search = viewModel::searchL3,
                        label = "Accounts Group Head",
                        placeholder = "Search for a Reference",
                        onCleared = viewModel::onL3Cleared,
                    )
                    AppSelectDropdown(
                        label = "Reporting To",
                        options = state.reportTos,
                        selected = state.selectedReportTo,
                        onSelected = viewModel::onReportToSelected,
                        placeholder = "Select Reporting To",
                    )
                    AppTextField(
                        value = state.name,
                        onValueChange = viewModel::onName,
                        label = "Accounts Head",
                        caption = "Accounts Head Name",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (state.localLanguageEnabled) {
                        AppTextField(
                            value = state.nameLocal,
                            onValueChange = viewModel::onNameLocal,
                            label = "Accounts Head",
                            caption = "Accounts Head Name (Bangla)",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (!state.canSave && !state.isSaving) {
                        Text(
                            text = if (state.localLanguageEnabled) {
                                "Accounts Group Head, Reporting To, Accounts Head Name and its Bangla name are required."
                            } else {
                                "Accounts Group Head, Reporting To and Accounts Head Name are required."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.appColors.textOnScreenMuted,
                        )
                    }
                    PrimaryButton(
                        text = if (state.isEdit) "Update" else "Save",
                        onClick = viewModel::save,
                        enabled = state.canSave,
                        isLoading = state.isSaving,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    SecondaryButton(
                        text = "Back",
                        onClick = { navController.popBackStack() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
        }
    }
}
