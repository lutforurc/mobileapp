package com.example.cashbookbd.ui.admin

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.remote.WebApi
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.LogoutOnExpiry
import com.example.cashbookbd.ui.reports.ReportLoading
import com.example.cashbookbd.ui.reports.ReportNote
import com.example.cashbookbd.ui.reports.SnackOnMessage
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.asDivider
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One dashboard of the catalogue; [chosen] null = never saved, every card shows. */
data class RoleDashboard(
    val key: String,
    val title: String,
    val cards: List<Pair<String, String>>,
    val chosen: List<String>?,
)

data class RoleDashboardCardsUiState(
    val isLoading: Boolean = true,
    val saving: Boolean = false,
    val roleName: String = "",
    val dashboards: List<RoleDashboard> = emptyList(),
    /** What is ticked now, per dashboard key. */
    val chosen: Map<String, List<String>> = emptyMap(),
    val message: String? = null,
    val sessionExpired: Boolean = false,
)

/**
 * Roles → Dashboard Cards (web RoleDashboardCards.tsx): which cards of each
 * dashboard one role sees, per company. The server refuses anyone but the
 * Owner or an administrator; the screen checks `can_manage_dashboard_cards` too.
 */
class RoleDashboardCardsViewModel(
    private val app: Application,
    private val api: WebApi,
    private val roleId: String,
) : ViewModel() {
    private val _uiState = MutableStateFlow(RoleDashboardCardsUiState())
    val uiState: StateFlow<RoleDashboardCardsUiState> = _uiState.asStateFlow()
    private val url get() = "roles/$roleId/dashboard-cards"

    fun load() {
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            when (val r = api.get(url)) {
                is Resource.Success -> show(r.data)
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        message = r.message.ifBlank { app.getString(R.string.role_dashboard_cards_load_failed) },
                        sessionExpired = r.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    private fun show(body: JsonObject) {
        val data = body.jPayload()
        val list = data.jObjs("dashboards").map { d ->
            val chosen = d.get("chosen")?.takeIf { it.isJsonArray }?.asJsonArray
            RoleDashboard(
                key = d.jStr("key"),
                title = d.jStr("title"),
                cards = d.jObjs("cards").map { it.jStr("id") to it.jStr("title") },
                chosen = chosen?.filter { it.isJsonPrimitive }?.map { it.asString },
            )
        }
        _uiState.update {
            it.copy(
                isLoading = false,
                roleName = data.jStr("role_name"),
                dashboards = list,
                chosen = list.associate { d -> d.key to (d.chosen ?: d.cards.map { c -> c.first }) },
            )
        }
    }

    fun toggle(key: String, cardId: String, on: Boolean) = _uiState.update {
        val ids = it.chosen[key].orEmpty() - cardId
        it.copy(chosen = it.chosen + (key to if (on) ids + cardId else ids))
    }

    fun setAll(dashboard: RoleDashboard, on: Boolean) = _uiState.update {
        it.copy(chosen = it.chosen + (dashboard.key to if (on) dashboard.cards.map { c -> c.first } else emptyList()))
    }

    fun save() {
        if (_uiState.value.saving) return
        _uiState.update { it.copy(saving = true) }
        val cards = JsonObject().apply {
            _uiState.value.chosen.forEach { (key, ids) -> add(key, JsonArray().apply { ids.forEach { add(it) } }) }
        }
        viewModelScope.launch {
            when (val r = api.post(url, JsonObject().apply { add("cards", cards) })) {
                is Resource.Success -> {
                    _uiState.update {
                        it.copy(
                            saving = false,
                            message = WebApi.messageOf(r.data).ifBlank { app.getString(R.string.role_dashboard_cards_saved) },
                        )
                    }
                    show(r.data)
                    // The signed-in user's own dashboard follows at once if this was their role.
                    kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { ServiceLocator.provideSessionRepository(app).refresh() }
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        saving = false,
                        message = r.message.ifBlank { app.getString(R.string.role_dashboard_cards_save_failed) },
                        sessionExpired = r.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onMessageShown() = _uiState.update { it.copy(message = null) }
    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context, roleId: String) = viewModelFactory {
            initializer {
                val app = context.applicationContext as Application
                RoleDashboardCardsViewModel(app, ServiceLocator.provideWebApi(app), roleId)
            }
        }
    }
}

@Composable
fun RoleDashboardCardsScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    roleId: String,
    viewModel: RoleDashboardCardsViewModel = viewModel(
        key = "roleDashboardCards-$roleId",
        factory = RoleDashboardCardsViewModel.provideFactory(LocalContext.current, roleId),
    ),
) {
    val context = LocalContext.current
    val session by remember { ServiceLocator.provideSessionManager(context).state }.collectAsStateWithLifecycle()
    val canManage = session.settings?.canManageDashboardCards == true
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LogoutOnExpiry(state.sessionExpired, viewModel::onSessionExpiredHandled, onLogout)
    SnackOnMessage(state.message, snackbar, viewModel::onMessageShown)
    LaunchedEffect(roleId, canManage) { if (canManage) viewModel.load() }

    val onScreen = MaterialTheme.appColors.textOnScreen
    val muted = MaterialTheme.appColors.textOnScreenMuted
    val back: () -> Unit = {
        if (!navController.popBackStack(Routes.ROLES, inclusive = false)) navController.navigate(Routes.ROLES)
    }
    val title = stringResource(R.string.role_dashboard_cards_title)

    AuthenticatedShell(title = title, currentRoute = Routes.ADMIN, navController = navController, onLogout = onLogout) {
        Box(Modifier.fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!canManage) {
                    item { Text(stringResource(R.string.role_dashboard_cards_not_allowed), color = muted) }
                    item { SecondaryButton(text = stringResource(R.string.role_dashboard_cards_back), onClick = back, compact = true) }
                    return@LazyColumn
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (state.roleName.isNotBlank()) stringResource(R.string.role_dashboard_cards_for_role, state.roleName) else title,
                            style = MaterialTheme.typography.titleMedium, fontWeight = AppFontWeight.SemiBold, color = onScreen,
                        )
                        Text(stringResource(R.string.role_dashboard_cards_hint), style = MaterialTheme.typography.labelSmall, color = muted)
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                        SecondaryButton(text = stringResource(R.string.role_dashboard_cards_back), onClick = back, compact = true)
                        PrimaryButton(
                            text = stringResource(R.string.role_dashboard_cards_save),
                            onClick = viewModel::save,
                            enabled = !state.isLoading && state.dashboards.isNotEmpty(),
                            isLoading = state.saving,
                            compact = true,
                        )
                    }
                }
                when {
                    state.isLoading -> item { ReportLoading() }
                    state.dashboards.isEmpty() -> item { ReportNote(stringResource(R.string.role_dashboard_cards_none)) }
                    else -> items(state.dashboards, key = { it.key }) { dashboard ->
                        DashboardSection(dashboard, state.chosen[dashboard.key].orEmpty(), viewModel)
                    }
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun DashboardSection(dashboard: RoleDashboard, ids: List<String>, viewModel: RoleDashboardCardsViewModel) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(dashboard.title, style = MaterialTheme.typography.titleSmall, fontWeight = AppFontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton(text = stringResource(R.string.role_dashboard_cards_select_all), onClick = { viewModel.setAll(dashboard, true) }, compact = true)
                SecondaryButton(text = stringResource(R.string.role_dashboard_cards_clear_all), onClick = { viewModel.setAll(dashboard, false) }, compact = true)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.asDivider())
            if (dashboard.chosen == null) {
                Text(
                    stringResource(R.string.role_dashboard_cards_not_set),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.warning,
                )
            }
            dashboard.cards.forEach { (id, cardTitle) ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = id in ids, onCheckedChange = { on -> viewModel.toggle(dashboard.key, id, on) })
                    Text(cardTitle, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 10.dp))
                }
            }
        }
    }
}
