package com.example.cashbookbd.ui.admin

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.ServerConfig
import com.example.cashbookbd.data.remote.ReportApiService
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppDateField
import com.example.cashbookbd.ui.components.AppDialog
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.FilterChip
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.accents
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One row of `app-version/list`, and the form's draft of one (strings, as typed). */
data class AppVersionRow(
    val id: Long = 0,
    val platform: String = "android",
    val versionCode: String = "",
    val versionName: String = "",
    val updateType: String = "optional",
    val status: String = "draft",
    val releaseDate: String = "",
    val notesBn: String = "",
    val notesEn: String = "",
    val storeUrl: String = "",
    val createdBy: String = "",
)

data class AppVersionsUiState(
    val isLoading: Boolean = false,
    val rows: List<AppVersionRow> = emptyList(),
    val listError: String? = null,
    /** The New / Edit form while open; id 0 = new. */
    val form: AppVersionRow? = null,
    val isSaving: Boolean = false,
    val message: String? = null,
    val sessionExpired: Boolean = false,
)

/**
 * Admin -> Platform -> App Versions, a port of the web's AppVersions page.
 * The app's version check reads this list on my.cashbookbd.com only
 * ([ServerConfig.VERSION_CHECK_URL]); the server lets only the platform admin
 * in (`platform.admin` + `app.version.manage`). A version is never deleted:
 * it is retired with status `deprecated`.
 */
class AppVersionsViewModel(private val api: ReportApiService) : ViewModel() {

    private val _uiState = MutableStateFlow(AppVersionsUiState())
    val uiState = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        _uiState.update { it.copy(isLoading = true, listError = null) }
        viewModelScope.launch {
            when (val result = call { api.get("app-version/list", emptyMap()) }) {
                is Resource.Success -> {
                    val rows = result.data?.takeIf { it.isJsonArray }?.asJsonArray
                        ?.mapNotNull { el -> el.takeIf { it.isJsonObject }?.asJsonObject?.toRow() }
                        .orEmpty()
                    _uiState.update { it.copy(isLoading = false, rows = rows) }
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isLoading = false, listError = result.message, sessionExpired = result.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun openNew() = _uiState.update { it.copy(form = AppVersionRow()) }
    fun openEdit(row: AppVersionRow) = _uiState.update { it.copy(form = row) }

    /**
     * Copy: a NEW Draft row from this one -- same platform, type, notes and
     * store link, the next free code and name (as the web's Copy). Draft, so
     * nothing reaches a phone until it is released on purpose.
     */
    fun openCopy(row: AppVersionRow) = _uiState.update { s ->
        val top = s.rows.filter { it.platform == row.platform }
            .maxByOrNull { it.versionCode.toLongOrNull() ?: 0L } ?: row
        val next = (top.versionCode.toLongOrNull() ?: 0L) + 1
        val name = Regex("""(\d+)(?!.*\d)""").replace(top.versionName) { (it.value.toLong() + 1).toString() }
        s.copy(
            form = AppVersionRow(
                platform = row.platform,
                versionCode = next.toString(),
                versionName = name,
                updateType = row.updateType,
                notesBn = row.notesBn,
                notesEn = row.notesEn,
                storeUrl = row.storeUrl,
            ),
            message = "Copied as a new Draft version: check the code and name, then Save.",
        )
    }
    fun closeForm() = _uiState.update { it.copy(form = null) }
    fun edit(transform: (AppVersionRow) -> AppVersionRow) =
        _uiState.update { s -> s.copy(form = s.form?.let(transform)) }

    fun save() {
        val form = _uiState.value.form ?: return
        if (_uiState.value.isSaving) return
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val body = mutableMapOf<String, Any>(
                "platform" to form.platform,
                "version_code" to (form.versionCode.toLongOrNull() ?: 0L),
                "version_name" to form.versionName.trim(),
                "update_type" to form.updateType,
                "status" to form.status,
                "notes_bn" to form.notesBn,
                "notes_en" to form.notesEn,
                "store_url" to form.storeUrl.trim(),
            ).apply { if (form.releaseDate.isNotBlank()) put("release_date", form.releaseDate) }
            val path = if (form.id == 0L) "app-version/store" else "app-version/update/${form.id}"
            when (val result = call { api.postAny(path, body) }) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isSaving = false, form = null, message = "Version saved.") }
                    load()
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isSaving = false, message = result.message, sessionExpired = result.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onMessageShown() = _uiState.update { it.copy(message = null) }
    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    /** Runs the request and unwraps foundData's `data.data`; refusals become readable errors. */
    private suspend fun call(
        request: suspend () -> retrofit2.Response<JsonElement>,
    ): Resource<JsonElement?> = withContext(Dispatchers.IO) {
        try {
            val response = request()
            if (response.code() == 401) {
                return@withContext Resource.Error("Your session has expired. Please log in again.", isUnauthorized = true)
            }
            if (response.code() == 403) {
                return@withContext Resource.Error("Only the platform administrator can manage app versions.")
            }
            val body = (response.body() ?: response.errorBody()?.let {
                runCatching { com.google.gson.JsonParser.parseString(it.string()) }.getOrNull()
            })?.takeIf { it.isJsonObject }?.asJsonObject
            val success = body?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean
            val message = body?.get("message")?.takeUnless { it.isJsonNull }?.asString?.ifBlank { null }
            when {
                success == false -> Resource.Error(message ?: "The request was refused.")
                !response.isSuccessful -> Resource.Error(message ?: "Server error (${response.code()}). Please try again later.")
                else -> {
                    val data = body?.get("data")
                    Resource.Success(data?.takeIf { it.isJsonObject }?.asJsonObject?.get("data") ?: data)
                }
            }
        } catch (e: java.io.IOException) {
            Resource.Error("No internet connection. Please check your network and try again.")
        } catch (e: Exception) {
            Resource.Error("Something went wrong. Please try again.")
        }
    }

    private fun JsonObject.text(key: String): String =
        get(key)?.takeUnless { it.isJsonNull }?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()

    private fun JsonObject.toRow(): AppVersionRow? {
        val id = text("id").toDoubleOrNull()?.toLong() ?: return null
        return AppVersionRow(
        id = id,
        platform = text("platform").ifBlank { "android" },
        versionCode = text("version_code").substringBefore('.'),
        versionName = text("version_name"),
        updateType = text("update_type").ifBlank { "optional" },
        status = text("status").ifBlank { "draft" },
        releaseDate = text("release_date").take(10),
        notesBn = text("notes_bn"),
        notesEn = text("notes_en"),
        storeUrl = text("store_url"),
        createdBy = text("created_by_name"),
        )
    }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer { AppVersionsViewModel(ServiceLocator.provideReportApiService(context.applicationContext)) }
        }
    }
}

private val PLATFORMS = listOf(SelectorOption("android", "Android"), SelectorOption("ios", "iOS"))
private val TYPES = listOf(SelectorOption("optional", "Optional"), SelectorOption("mandatory", "Mandatory"))
private val STATUSES = listOf(
    SelectorOption("draft", "Draft"),
    SelectorOption("released", "Released"),
    SelectorOption("deprecated", "Deprecated"),
)

private fun labelOf(options: List<SelectorOption>, id: String) = options.firstOrNull { it.id == id }?.label ?: id

@Composable
fun AppVersionsScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AppVersionsViewModel = viewModel(factory = AppVersionsViewModel.provideFactory(LocalContext.current)),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableStateOf("") }
    var search by rememberSaveable { mutableStateOf("") }
    val needle = search.trim().lowercase()
    val shown = state.rows.filter { r ->
        (tab.isEmpty() || r.platform == tab) &&
            (needle.isEmpty() || "${r.versionName} ${r.versionCode}".lowercase().contains(needle))
    }

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.onMessageShown()
    }

    AuthenticatedShell(
        title = "App Versions",
        currentRoute = Routes.ADMIN,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Every company's app reads the list on my.cashbookbd.com alone.
                if (ServerConfig.VERSION_CHECK_URL.substringAfter("://").substringBefore('/') != ServerConfig.host) {
                    item(key = "warn") {
                        Text(
                            text = "The app reads versions from my.cashbookbd.com only. " +
                                "Versions saved on this server (${ServerConfig.host}) are not seen by any app.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.accents.red,
                        )
                    }
                }
                item(key = "new") {
                    PrimaryButton(text = "New Version", onClick = viewModel::openNew, modifier = Modifier.fillMaxWidth())
                }
                // The platform pills ('' = All) and the search box (web AppVersions.tsx:135-137, 252-256, 388-417).
                item(key = "filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (tab.isEmpty()) "Mobile app versions" else "${labelOf(PLATFORMS, tab)} versions",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = AppFontWeight.SemiBold,
                        )
                        AppTextField(
                            value = search,
                            onValueChange = { search = it },
                            label = "Search versions",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (listOf(SelectorOption("", "All")) + PLATFORMS).forEach { p ->
                                FilterChip(selected = tab == p.id, onClick = { tab = p.id }, label = { Text(p.label) })
                            }
                        }
                    }
                }
                when {
                    state.isLoading && state.rows.isEmpty() -> item(key = "loading") {
                        LoadingState()
                    }
                    state.listError != null -> item(key = "error") {
                        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(state.listError!!, color = MaterialTheme.colorScheme.onBackground)
                            LinkButton(text = "Retry", onClick = viewModel::load)
                        }
                    }
                    state.rows.isEmpty() -> item(key = "empty") {
                        Text("No versions yet.", color = MaterialTheme.appColors.textMuted, modifier = Modifier.padding(16.dp))
                    }
                    shown.isEmpty() -> item(key = "nomatch") {
                        Text("No version matches.", color = MaterialTheme.appColors.textMuted, modifier = Modifier.padding(16.dp))
                    }
                    else -> items(shown, key = { it.id }) { row ->
                        VersionCard(row = row, onEdit = { viewModel.openEdit(row) }, onCopy = { viewModel.openCopy(row) })
                    }
                }
            }
            SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter))
        }
    }

    state.form?.let { form ->
        // The highest released code on the form's platform, this row aside.
        val latest = state.rows
            .filter { it.platform == form.platform && it.status == "released" && it.id != form.id }
            .maxOfOrNull { it.versionCode.toLongOrNull() ?: 0L } ?: 0L
        val code = form.versionCode.toLongOrNull()
        AppDialog(
            title = if (form.id == 0L) "New Version" else "Edit Version",
            confirmText = "Save",
            onConfirm = viewModel::save,
            onDismiss = viewModel::closeForm,
            isLoading = state.isSaving,
            confirmEnabled = (code ?: 0L) > 0L && form.versionName.isNotBlank(),
            dismissOnOutside = false,
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppSelectDropdown("Platform", PLATFORMS, PLATFORMS.first { it.id == form.platform }, { o -> viewModel.edit { it.copy(platform = o.id) } })
                AppTextField(
                    value = form.versionCode,
                    onValueChange = { v -> viewModel.edit { it.copy(versionCode = v.filter(Char::isDigit)) } },
                    label = "Version Code",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.fillMaxWidth(),
                )
                AppTextField(
                    value = form.versionName,
                    onValueChange = { v -> viewModel.edit { it.copy(versionName = v.take(30)) } },
                    label = "Version Name",
                    modifier = Modifier.fillMaxWidth(),
                )
                AppSelectDropdown("Update Type", TYPES, TYPES.first { it.id == form.updateType }, { o -> viewModel.edit { it.copy(updateType = o.id) } })
                AppSelectDropdown("Status", STATUSES, STATUSES.first { it.id == form.status }, { o -> viewModel.edit { it.copy(status = o.id) } })
                AppDateField(
                    label = "Release Date",
                    date = form.releaseDate.split('-').takeIf { it.size == 3 }
                        ?.let { (y, m, d) -> SimpleDate(y.toInt(), m.toInt(), d.toInt()) },
                    onPicked = { d -> viewModel.edit { it.copy(releaseDate = d.toApi()) } },
                    modifier = Modifier.fillMaxWidth(),
                )
                AppTextField(
                    value = form.storeUrl,
                    onValueChange = { v -> viewModel.edit { it.copy(storeUrl = v) } },
                    label = "Store URL",
                    keyboardType = KeyboardType.Uri,
                    modifier = Modifier.fillMaxWidth(),
                )
                AppTextField(
                    value = form.notesBn,
                    onValueChange = { v -> viewModel.edit { it.copy(notesBn = v) } },
                    label = "Notes (Bangla)",
                    multiline = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                AppTextField(
                    value = form.notesEn,
                    onValueChange = { v -> viewModel.edit { it.copy(notesEn = v) } },
                    label = "Notes (English)",
                    multiline = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (form.updateType == "mandatory" && form.status == "released") {
                    Text(
                        "Mandatory + Released: every older app is blocked until it updates. " +
                            "Release it only once the build is live on the store.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.accents.red,
                    )
                }
                if (code != null && code < latest) {
                    Text(
                        "Version code is below the latest released ($latest).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.accents.amber,
                    )
                }
            }
        }
    }
}

@Composable
private fun VersionCard(row: AppVersionRow, onEdit: () -> Unit, onCopy: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${row.versionName}  (${row.versionCode})",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = AppFontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                LinkButton(text = "Copy", onClick = onCopy)
                LinkButton(text = "Edit", onClick = onEdit)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    labelOf(TYPES, row.updateType),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = AppFontWeight.SemiBold,
                    color = if (row.updateType == "mandatory") MaterialTheme.accents.red else MaterialTheme.appColors.textMuted,
                )
                Text(
                    labelOf(STATUSES, row.status),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = AppFontWeight.SemiBold,
                    color = when (row.status) {
                        "released" -> MaterialTheme.accents.green
                        "draft" -> MaterialTheme.accents.amber
                        else -> MaterialTheme.appColors.textMuted
                    },
                )
                Text(labelOf(PLATFORMS, row.platform), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.appColors.textMuted)
            }
            Text(
                text = listOfNotNull(
                    row.releaseDate.split('-').takeIf { it.size == 3 }
                        ?.let { (y, m, d) -> "Release date $d/$m/$y" },
                    row.createdBy.takeIf { it.isNotBlank() }?.let { "by $it" },
                ).joinToString(" · ").ifBlank { "—" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.appColors.textMuted,
            )
        }
    }
}
