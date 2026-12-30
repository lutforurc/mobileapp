package com.example.cashbookbd.ui.account

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import com.example.cashbookbd.R
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jArr
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.remote.WebApi
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.ParityRoutes
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.hrm.HrmTimeField
import com.example.cashbookbd.ui.reports.LogoutOnExpiry
import com.example.cashbookbd.ui.reports.ReportError
import com.example.cashbookbd.ui.reports.ReportLoading
import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OfficeHoursUiState(
    val loading: Boolean = true,
    /** The hours could not be read: the form stays closed, so a save cannot wipe what is set. */
    val loadError: String? = null,
    /** "HH:mm"; a blank start switches the check off. */
    val start: String = "",
    val end: String = "",
    /** Closed weekdays, 0 = Sunday ... 6 = Saturday. */
    val off: Set<Int> = emptySet(),
    val isSaving: Boolean = false,
    val saveError: String? = null,
    val saved: Boolean = false,
    val sessionExpired: Boolean = false,
) {
    val endMissing: Boolean get() = start.isNotBlank() && end.isBlank()
}

/**
 * The company's office hours (web OfficeHours.tsx, `settings/office-hours`,
 * user.edit). Admins are notified of a voucher saved outside them; nothing is
 * assumed for a company that sets none.
 */
class OfficeHoursViewModel(private val api: WebApi) : ViewModel() {
    private val _uiState = MutableStateFlow(OfficeHoursUiState())
    val uiState: StateFlow<OfficeHoursUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        _uiState.update { it.copy(loading = true, loadError = null) }
        viewModelScope.launch {
            when (val r = api.get("settings/office-hours")) {
                is Resource.Success -> {
                    val hours = r.data.jObj("data")?.jObj("data") ?: JsonObject()
                    _uiState.update {
                        it.copy(
                            loading = false,
                            start = hours.jStr("start"),
                            end = hours.jStr("end"),
                            off = hours.jArr("off").mapNotNull { d -> d.asString.toIntOrNull() }.toSet(),
                        )
                    }
                }
                is Resource.Error -> _uiState.update {
                    it.copy(loading = false, loadError = r.message, sessionExpired = r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onStart(value: String) = _uiState.update { it.copy(start = value, saveError = null) }
    fun onEnd(value: String) = _uiState.update { it.copy(end = value, saveError = null) }
    fun onClear() = _uiState.update { it.copy(start = "", end = "", saveError = null) }
    fun onDay(day: Int, closed: Boolean) =
        _uiState.update { it.copy(off = if (closed) it.off + day else it.off - day, saveError = null) }

    fun save() {
        val s = _uiState.value
        if (s.isSaving || s.endMissing) return
        _uiState.update { it.copy(isSaving = true, saveError = null) }
        viewModelScope.launch {
            // No start in the body = the server removes the hours.
            val body = JsonObject().apply {
                if (s.start.isNotBlank()) {
                    addProperty("start", s.start)
                    addProperty("end", s.end)
                }
                add("off", JsonArray().apply { s.off.sorted().forEach { add(it) } })
            }
            when (val r = api.post("settings/office-hours", body)) {
                is Resource.Success -> _uiState.update { it.copy(isSaving = false, saved = true) }
                is Resource.Error -> _uiState.update {
                    it.copy(isSaving = false, saveError = r.message, sessionExpired = r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onSavedShown() = _uiState.update { it.copy(saved = false) }
    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer { OfficeHoursViewModel(ServiceLocator.provideWebApi(context.applicationContext)) }
        }
    }
}

@Composable
fun OfficeHoursScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    viewModel: OfficeHoursViewModel = viewModel(factory = OfficeHoursViewModel.provideFactory(LocalContext.current)),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val savedText = stringResource(R.string.branch_ctl_hours_saved)
    LogoutOnExpiry(state.sessionExpired, viewModel::onSessionExpiredHandled, onLogout)
    LaunchedEffect(state.saved) {
        if (state.saved) {
            snackbar.showSnackbar(savedText)
            viewModel.onSavedShown()
        }
    }

    AuthenticatedShell(
        title = stringResource(R.string.branch_ctl_office_hours),
        currentRoute = ParityRoutes.OFFICE_HOURS,
        navController = navController,
        onLogout = onLogout,
    ) {
        Box(Modifier.fillMaxSize()) {
            val loadError = state.loadError
            when {
                state.loading -> ReportLoading()
                loadError != null -> ReportError(loadError, onRetry = viewModel::load)
                else -> OfficeHoursForm(state, viewModel)
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun OfficeHoursForm(state: OfficeHoursUiState, viewModel: OfficeHoursViewModel) {
    val context = LocalContext.current
    val muted = MaterialTheme.appColors.textOnScreenMuted
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.field),
    ) {
        Text(stringResource(R.string.branch_ctl_hours_note), style = MaterialTheme.typography.bodyMedium, color = muted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HrmTimeField(stringResource(R.string.branch_ctl_start), state.start, context, viewModel::onStart, Modifier.weight(1f))
            HrmTimeField(stringResource(R.string.branch_ctl_end), state.end, context, viewModel::onEnd, Modifier.weight(1f))
        }
        if (state.start.isNotBlank() || state.end.isNotBlank()) {
            LinkButton(stringResource(R.string.branch_ctl_clear), onClick = viewModel::onClear)
        }
        Text(stringResource(R.string.branch_ctl_closed_days), style = MaterialTheme.typography.titleSmall)
        Column {
            stringArrayResource(R.array.branch_ctl_days).forEachIndexed { day, name ->
                CheckRow(name, day in state.off) { viewModel.onDay(day, it) }
            }
        }
        val problem = state.saveError ?: if (state.endMissing) stringResource(R.string.branch_ctl_end_missing) else null
        problem?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.dangerText) }
        PrimaryButton(
            text = stringResource(R.string.branch_ctl_save),
            onClick = viewModel::save,
            isLoading = state.isSaving,
            enabled = !state.isSaving && !state.endMissing,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** A tick box whose whole line answers the tap. */
@Composable
internal fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
    }
}
