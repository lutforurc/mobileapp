package com.example.cashbookbd.ui.asset

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import com.example.cashbookbd.asset.AssetMenu
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jArr
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.remote.WebApi
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.ui.components.PrimaryButton
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/*
 * Assets → Setup — a port of the web's AssetChartSetupTab: the chart of
 * accounts the module needs, what is already there, and one button that makes
 * only what is missing (never replacing a head somebody chose).
 * GET asset/setup / POST asset/setup/create (both asset.category.view);
 * foundData with the status at data.data and the server's sentence naming
 * what was made.
 */

data class AssetSetupHead(val name: String, val under: String, val status: String, val detail: String)
data class AssetSetupCategory(val name: String, val missing: List<String>)

data class AssetChartSetupUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val loaded: Boolean = false,
    val groups: List<AssetSetupHead> = emptyList(),
    val heads: List<AssetSetupHead> = emptyList(),
    val categories: List<AssetSetupCategory> = emptyList(),
    val missing: Int = 0,
    val ready: Boolean = false,
    val creating: Boolean = false,
    val message: String? = null,
    val messageIsError: Boolean = false,
    val sessionExpired: Boolean = false,
)

class AssetChartSetupViewModel(private val api: WebApi) : ViewModel() {

    private val _uiState = MutableStateFlow(AssetChartSetupUiState())
    val uiState: StateFlow<AssetChartSetupUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    private fun AssetChartSetupUiState.with(d: JsonObject): AssetChartSetupUiState {
        fun heads(key: String) = d.jObjs(key).map {
            AssetSetupHead(it.jStr("name"), it.jStr("under"), it.jStr("status"), it.jStr("detail"))
        }
        return copy(
            loaded = true,
            groups = heads("groups"),
            heads = heads("heads"),
            categories = d.jObjs("categories").map { c ->
                AssetSetupCategory(c.jStr("name"), c.jArr("missing").mapNotNull { m -> m.takeIf { it.isJsonPrimitive }?.asString })
            },
            missing = d.jInt("missing") ?: 0,
            ready = d.jBool("ready"),
        )
    }

    fun load() {
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            when (val r = api.get("asset/setup")) {
                is Resource.Success -> _uiState.update { it.with(r.data.jPayload()).copy(isLoading = false) }
                is Resource.Error -> _uiState.update {
                    it.copy(isLoading = false, error = r.message, sessionExpired = it.sessionExpired || r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    /** Writes chart-of-accounts heads (no voucher) — only the missing ones. */
    fun createMissing() {
        if (_uiState.value.creating) return
        _uiState.update { it.copy(creating = true, message = null) }
        viewModelScope.launch {
            when (val r = api.post("asset/setup/create")) {
                is Resource.Success -> _uiState.update {
                    it.with(r.data.jPayload()).copy(
                        creating = false,
                        message = WebApi.messageOf(r.data).ifBlank { "Done" },
                        messageIsError = false,
                    )
                }
                is Resource.Error -> _uiState.update {
                    it.copy(creating = false, message = r.message, messageIsError = true, sessionExpired = it.sessionExpired || r.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer { AssetChartSetupViewModel(ServiceLocator.provideWebApi(context.applicationContext)) }
        }
    }
}

@Composable
fun AssetChartSetupScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AssetChartSetupViewModel = viewModel(factory = AssetChartSetupViewModel.provideFactory(LocalContext.current)),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    AuthenticatedShell(
        title = "Setup",
        currentRoute = AssetMenu.ROUTE_HOME,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        when {
            state.isLoading && !state.loaded -> AssetLoading()
            state.error != null && !state.loaded -> AssetError(state.error!!, viewModel::load)
            else -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AssetNotice(
                    text = "Fixed assets need four group heads and two heads of their own. The two per-category ones " +
                        "— what a thing cost, and the depreciation written off it — are made for each category; " +
                        "the yearly charge and the gain or loss on a sale are one head for the whole company and " +
                        "are shared. Everything below is made here, under the right parent and on the right side " +
                        "of the accounts. A head somebody has already chosen is never replaced.",
                    tone = AssetTone.Muted,
                )
                PrimaryButton(
                    text = "Create what is missing",
                    onClick = viewModel::createMissing,
                    isLoading = state.creating,
                    modifier = Modifier.fillMaxWidth(),
                )
                AssetNotice(
                    text = if (state.ready) "Everything is in place. Categories can be depreciated."
                    else "${state.missing} thing${if (state.missing == 1) "" else "s"} missing.",
                    tone = if (state.ready) AssetTone.Success else AssetTone.Warning,
                )
                state.message?.let { AssetNotice(it, if (state.messageIsError) AssetTone.Danger else AssetTone.Success) }

                HeadsPanel("Groups on the chart", state.groups)
                HeadsPanel("Heads the company shares", state.heads)
                AssetPanel(title = "Categories") {
                    if (state.categories.isEmpty()) {
                        AssetLine(label = "Every category has its heads.", value = "", divider = false)
                    }
                    state.categories.forEachIndexed { i, c ->
                        AssetLine(
                            label = c.name,
                            value = c.missing.joinToString(", "),
                            valueTone = AssetTone.Warning,
                            divider = i < state.categories.lastIndex,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeadsPanel(title: String, rows: List<AssetSetupHead>) {
    AssetPanel(title = title) {
        rows.forEachIndexed { i, h ->
            AssetLine(
                label = h.name,
                sublabel = "under ${h.under}",
                value = "",
                divider = i < rows.lastIndex,
                valueContent = {
                    when (h.status) {
                        "ok" -> AssetStateBadge("Ready", Icons.Filled.CheckCircle, AssetTone.Success)
                        "missing" -> AssetStateBadge(h.detail.ifBlank { "Will be created" }, Icons.Filled.AddCircle, AssetTone.Warning)
                        else -> AssetStateBadge(h.detail.ifBlank { "Cannot be created from here" }, Icons.Filled.Cancel, AssetTone.Danger)
                    }
                },
            )
        }
    }
}
