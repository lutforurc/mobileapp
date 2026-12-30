package com.example.cashbookbd.ui.branch

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.BranchRepository
import com.example.cashbookbd.di.ServiceLocator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Backs the branch wizard in both modes: with a [branchId] it loads that branch
 * and updates it, without one it loads the pickers and creates a new branch.
 */
class AddBranchViewModel(
    private val repository: BranchRepository,
    private val branchId: String? = null,
    canClearOpening: Boolean = false,
    canClearTransactions: Boolean = false,
    steps: List<BranchStep> = BranchForm.steps,
    isAdministrator: Boolean = false,
    private val sessionRepository: com.example.cashbookbd.data.repository.SessionRepository? = null,
    private val ownBranchId: Long? = null,
    localLanguageEnabled: Boolean = false,
    /** `hrms/salary/engine` — the Payroll switch that saves on its own. */
    private val webApi: com.example.cashbookbd.data.remote.WebApi? = null,
    canManageSalaryEngine: Boolean = false,
    /** Reads the picked letterhead image. */
    private val appContext: Context? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AddBranchUiState(
            branchId = branchId,
            values = defaultValues(),
            canClearOpening = canClearOpening,
            canClearTransactions = canClearTransactions,
            roleSteps = steps,
            isAdministrator = isAdministrator,
            localLanguageEnabled = localLanguageEnabled,
            salaryEngine = SalaryEngineUiState(canManage = canManageSalaryEngine && branchId != null),
        ),
    )
    val uiState: StateFlow<AddBranchUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    /**
     * A new branch starts with every toggle off and an active status, matching
     * the web's initial form state. Without this the toggles would be absent
     * from the payload rather than explicitly "0".
     */
    /**
     * A new branch starts with every toggle off, an active status, and the
     * settings almost every branch turns out to want anyway.
     *
     * Without these the pickers opened empty and had to be answered before the
     * form would save, though the answer was the same one nearly every time.
     * paper_size is not here because its options come from the server; it is
     * filled in once they arrive.
     */
    private fun defaultValues(): Map<String, String> =
        BranchForm.toggleKeys.associateWith { "0" } +
            BranchForm.onWhenUnset.associateWith { "1" } + mapOf(
            "status" to "1",
            "inventory_system_id" to "1",   // General Inventory
            "pad_heading_print" to "1",     // Branch Pad Heading
            "print_size" to "1",            // Normal Printer
            "pad_print_mode" to "software", // Software Generated Pad Head
            "money_format" to "1",          // Taka ... Only
            // Unset means on server-side (flagMeta default true): letters have
            // always carried their reference, so a new branch starts that way.
            "print_letter_ref" to "1",
            // The web's own defaults: two lines in each search box, and the
            // hotel answers every property has billed with so far.
            "party_ddl_lines" to "multiple",
            "product_ddl_lines" to "multiple",
            "hotel_check_in_time" to "14:00",
            "hotel_check_out_time" to "12:00",
            "hotel_hold_hours" to "2",
            "hotel_hold_max_hours" to "24",
            "hotel_vat_mode" to "exclusive",
            "hotel_due_mode" to "customer",
            "hotel_income_mode" to "bill",
            // Web AddBranch.tsx:918-919, 977: on for a new branch.
            "daily_book_show_bank_balance" to "1",
            "daily_book_show_mobile_balance" to "1",
            "self_signup_enabled" to "1",
            "google_client_id" to "",
            // Forms Setup: Automatic for every category, as the web starts.
            "invoice_variant_purchase" to "",
            "invoice_variant_sales" to "",
            "invoice_variant_purchase_return" to "",
            "invoice_variant_sales_return" to "",
            "invoice_variant_combined" to "",
            "received_entry_mode" to "",
            "form_variant_cash_received" to "",
            "form_variant_bank_received" to "",
            "payment_entry_mode" to "",
            "form_variant_cash_payment" to "",
            "form_variant_bank_payment" to "",
            // The web's starting answers for the settings added since.
            "pad_logo_position" to "right",
            "pad_logo_width" to "96",
            "pad_logo_height" to "56",
            "pad_logo_margin_top" to "8",
            "pad_logo_margin_right" to "8",
            "pad_logo_margin_left" to "8",
            "ledger_discount_split" to "",
            "decimal_places" to "0",
            "rounding_mode" to "normal",
            "date_format" to BranchForm.DEFAULT_DATE_FORMAT,
            "due_list_show_area" to "1",
            "company_scheme_due_weekday" to "",
            "wage_split_divisor" to "1.5",
            "wage_split_house_rent_percent" to "50",
            // The local-language boxes: empty until the company runs Bangla.
            "name_local" to "",
            "contact_person_local" to "",
            "address_local" to "",
            "notes_local" to "",
        )

    fun load() {
        _uiState.update { it.copy(isLoadingOptions = true, optionsError = null) }
        viewModelScope.launch {
            if (branchId != null) {
                loadForEdit(branchId)
            } else {
                // The plan's seats first, as the web's route guard: a full plan never opens the form.
                repository.branchQuotaFull()?.let { full ->
                    _uiState.update { it.copy(isLoadingOptions = false, branchQuotaFull = full) }
                    return@launch
                }
                loadOptions()
            }
        }
    }

    private suspend fun loadOptions() {
        when (val result = repository.loadFormOptions()) {
            is Resource.Success -> _uiState.update { state ->
                state.copy(
                    isLoadingOptions = false,
                    branchTypes = result.data.branchTypes,
                    businessTypes = result.data.businessTypes,
                    inventorySystems = result.data.inventorySystems,
                    paperSizes = result.data.paperSizes,
                    // The endpoint sorts is_default first, so the head of the
                    // list is the size this installation prints on. Only filled
                    // when nothing is chosen yet -- reloading the options must
                    // not overwrite a size already picked.
                    values = if (state.values["paper_size"].isNullOrBlank()) {
                        result.data.paperSizes.firstOrNull()
                            ?.let { state.values + ("paper_size" to it.id) }
                            ?: state.values
                    } else {
                        state.values
                    },
                )
            }
            is Resource.Error -> _uiState.update { it.failed(result) }
            Resource.Loading -> Unit
        }
    }

    /**
     * Loads the branch and prefills the form. The pickers arrive in the same
     * response, so this replaces [loadOptions] rather than running alongside it.
     */
    private suspend fun loadForEdit(id: String) {
        // branch/branch-edit returns the branch plus the branch/business type
        // lists, but not the paper sizes — those only come from the settings
        // endpoint, so both are fetched and the settings list wins where present.
        val options = (repository.loadFormOptions() as? Resource.Success)?.data
        when (val result = repository.loadForEdit(id)) {
            is Resource.Success -> {
                val data = result.data
                _uiState.update { state ->
                    state.copy(
                        isLoadingOptions = false,
                        branchTypes = data.branchTypes.ifEmpty { options?.branchTypes.orEmpty() },
                        businessTypes = data.businessTypes.ifEmpty { options?.businessTypes.orEmpty() },
                        // Like the paper sizes, this list only comes from the
                        // settings endpoint — branch-edit does not send it.
                        inventorySystems = options?.inventorySystems.orEmpty(),
                        paperSizes = options?.paperSizes.orEmpty(),
                        existingFields = data.fields,
                        // Normalise the flags: the server sends them as 1/0 but
                        // also as "" or null, and the toggles compare on "1".
                        values = data.fields.mapValues { (key, value) ->
                            if (key in BranchForm.toggleKeys) {
                                if (value.isOn()) "1" else "0"
                            } else {
                                // A meta the branch never wrote arrives as the
                                // boolean false — an unset text field, not the
                                // word "false".
                                if (value == "false") "" else value
                            }
                        } + editFallbacks(data.fields),
                    )
                }
                loadLanguageAndFace(id)
                loadSalaryEngine()
            }
            is Resource.Error -> _uiState.update { it.failed(result) }
            Resource.Loading -> Unit
        }
    }

    /**
     * What the web reads into a setting the branch never saved: the switches
     * that were always on before they existed, and the starting numbers, so an
     * older branch never opens the screen blank or reads an unsaved module as off.
     */
    private fun editFallbacks(fields: Map<String, String>): Map<String, String> {
        fun unset(key: String) = fields[key].let { it.isNullOrBlank() || it == "null" || it == "false" }
        val out = mutableMapOf<String, String>()
        BranchForm.onWhenUnset.forEach { key ->
            val raw = fields[key]
            if (raw.isNullOrBlank() || raw == "null") out[key] = "1"
        }
        mapOf(
            "pad_logo_position" to "right",
            "pad_logo_width" to "96",
            "pad_logo_height" to "56",
            "pad_logo_margin_top" to "8",
            "pad_logo_margin_right" to "8",
            "pad_logo_margin_left" to "8",
            "date_format" to BranchForm.DEFAULT_DATE_FORMAT,
            "wage_split_divisor" to "1.5",
            "wage_split_house_rent_percent" to "50",
            "rounding_mode" to "normal",
        ).forEach { (key, fallback) -> if (unset(key)) out[key] = fallback }
        return out
    }

    private fun AddBranchUiState.failed(result: Resource.Error) = copy(
        isLoadingOptions = false,
        optionsError = result.message,
        sessionExpired = sessionExpired || result.isUnauthorized,
    )

    /**
     * The two steps whose values live on endpoints of their own: Language
     * Settings (`settings/language`) and Face Attendance
     * (`hrm/attendance/devices/settings`). Loaded with the branch so their
     * panels are ready when opened.
     */
    private suspend fun loadLanguageAndFace(id: String) {
        val steps = _uiState.value
        if (steps.hasLanguageStep) {
            _uiState.update { it.copy(language = it.language.copy(isLoading = true, error = null)) }
            when (val result = repository.loadLanguageSettings(id)) {
                is Resource.Success -> _uiState.update {
                    it.copy(
                        language = it.language.copy(
                            isLoaded = true,
                            isLoading = false,
                            localLanguage = result.data.localLanguage,
                            localLabel = result.data.localLabel,
                            uiLanguage = result.data.uiLanguage,
                            printLanguage = result.data.printLanguage,
                            digitStyle = result.data.digitStyle,
                            fontScale = result.data.fontScale,
                        ),
                    )
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        language = it.language.copy(isLoading = false, error = result.message),
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
        if (steps.hasFaceStep) {
            _uiState.update {
                it.copy(faceAttendance = it.faceAttendance.copy(isLoading = true, error = null))
            }
            when (val result = repository.loadFaceSettings(id)) {
                is Resource.Success -> _uiState.update {
                    it.copy(
                        faceAttendance = it.faceAttendance.copy(
                            isLoaded = true,
                            isLoading = false,
                            autoApprove = result.data.autoApprove,
                            retentionDays = result.data.retentionDays.toString(),
                            allowAdvance = result.data.allowAdvance,
                            sandwichOneSide = result.data.sandwichOneSide,
                        ),
                    )
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        faceAttendance = it.faceAttendance.copy(
                            isLoading = false,
                            error = result.message,
                        ),
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    // ---- Language Settings (its own endpoint) ----

    fun onLanguageLocalEnabled(enabled: Boolean) = _uiState.update { state ->
        val language = state.language
        state.copy(
            language = language.copy(
                localLanguage = if (enabled) language.localLanguage.ifBlank { "bn" } else "",
                error = null,
            ),
        )
    }

    fun onLanguageUi(value: String) =
        _uiState.update { it.copy(language = it.language.copy(uiLanguage = value)) }

    fun onLanguagePrint(value: String) =
        _uiState.update { it.copy(language = it.language.copy(printLanguage = value)) }

    fun onLanguageDigits(value: String) =
        _uiState.update { it.copy(language = it.language.copy(digitStyle = value)) }

    fun saveLanguage() {
        val state = _uiState.value
        val id = state.numericBranchId()
        if (!state.isEditing || id.isBlank() || state.language.isSaving) return

        _uiState.update { it.copy(language = it.language.copy(isSaving = true, error = null)) }
        viewModelScope.launch {
            when (val result = repository.saveLanguageSettings(
                branchId = id,
                localLanguage = state.language.localLanguage,
                uiLanguage = state.language.uiLanguage,
                printLanguage = state.language.printLanguage,
                digitStyle = state.language.digitStyle,
                fontScale = state.language.fontScale,
            )) {
                is Resource.Success -> {
                    _uiState.update {
                        it.copy(
                            language = it.language.copy(isSaving = false),
                            // Turning the company's local language on/off changes
                            // whether the Basic Info Bangla boxes show.
                            localLanguageEnabled = it.language.localLanguage.isNotBlank(),
                        )
                    }
                    // The company switch changes what the app itself offers, so
                    // refresh the session settings as the web does.
                    sessionRepository?.refresh()
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        language = it.language.copy(isSaving = false, error = result.message),
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    // ---- Face Attendance (its own endpoint) ----

    fun onFaceAutoApprove(value: Boolean) = _uiState.update {
        it.copy(faceAttendance = it.faceAttendance.copy(autoApprove = value, error = null))
    }

    fun onFaceSandwichOneSide(value: String) = _uiState.update {
        it.copy(faceAttendance = it.faceAttendance.copy(sandwichOneSide = value, error = null))
    }

    fun onFaceAllowAdvance(value: Boolean) = _uiState.update {
        it.copy(faceAttendance = it.faceAttendance.copy(allowAdvance = value, error = null))
    }

    fun onFaceRetention(value: String) = _uiState.update {
        it.copy(
            faceAttendance = it.faceAttendance.copy(
                retentionDays = value.filter { ch -> ch.isDigit() }.take(4),
                error = null,
            ),
        )
    }

    fun saveFace() {
        val state = _uiState.value
        val id = state.numericBranchId()
        if (!state.isEditing || id.isBlank() || state.faceAttendance.isSaving) return

        _uiState.update {
            it.copy(
                faceAttendance = it.faceAttendance.copy(
                    isSaving = true,
                    error = null,
                    message = null,
                ),
            )
        }
        viewModelScope.launch {
            when (val result = repository.saveFaceSettings(
                branchId = id,
                autoApprove = state.faceAttendance.autoApprove,
                retentionDays = state.faceAttendance.retentionDays.toIntOrNull() ?: 0,
                allowAdvance = state.faceAttendance.allowAdvance,
                sandwichOneSide = state.faceAttendance.sandwichOneSide,
            )) {
                is Resource.Success -> _uiState.update {
                    it.copy(
                        faceAttendance = it.faceAttendance.copy(
                            isSaving = false,
                            message = result.data,
                        ),
                    )
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        faceAttendance = it.faceAttendance.copy(
                            isSaving = false,
                            error = result.message,
                        ),
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    // ---- Payroll: Salary from Pay Heads (its own endpoint, saved at once) ----

    private suspend fun loadSalaryEngine() {
        val api = webApi ?: return
        if (!_uiState.value.salaryEngine.canManage) return
        val id = _uiState.value.numericBranchId()
        val result = api.get("hrms/salary/engine", mapOf("branch_id" to id))
        if (result is Resource.Success) {
            val engine = (result.data.get("data") as? com.google.gson.JsonObject)
                ?.let { (it.get("data") as? com.google.gson.JsonObject) ?: it }
                ?.get("engine")?.takeIf { it.isJsonPrimitive }?.asString
            _uiState.update { it.copy(salaryEngine = it.salaryEngine.copy(on = engine == "components")) }
        }
    }

    fun onSalaryEngine(on: Boolean) {
        val api = webApi ?: return
        val id = _uiState.value.numericBranchId()
        _uiState.update { it.copy(salaryEngine = it.salaryEngine.copy(saving = true)) }
        viewModelScope.launch {
            val body = com.google.gson.JsonObject().apply {
                addProperty("branch_id", id)
                addProperty("enabled", if (on) 1 else 0)
            }
            when (val result = api.post("hrms/salary/engine", body)) {
                is Resource.Success -> _uiState.update {
                    it.copy(
                        salaryEngine = it.salaryEngine.copy(on = on, saving = false),
                        error = com.example.cashbookbd.data.remote.WebApi.messageOf(result.data).ifBlank { "Saved." },
                    )
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        salaryEngine = it.salaryEngine.copy(saving = false),
                        error = result.message.ifBlank { "Could not change the salary engine." },
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    /** The API's own numeric branch id (`id`), not the hashed route argument. */
    private fun AddBranchUiState.numericBranchId(): String =
        existingFields["id"].orEmpty().ifBlank { branchId.orEmpty() }

    fun onValue(key: String, value: String) =
        _uiState.update { it.copy(values = it.values + (key to value)) }

    fun onToggle(key: String, on: Boolean) = onValue(key, if (on) "1" else "0")

    /** The letterhead image for "Custom Image Pad"; sent with the next save. */
    fun onPadHeaderPicked(uri: android.net.Uri) = _uiState.update {
        it.copy(
            padHeaderUri = uri,
            padHeaderName = appContext?.let { ctx -> com.example.cashbookbd.core.UriParts.displayName(ctx, uri, "image") },
        )
    }

    fun goToStep(index: Int) = _uiState.update {
        it.copy(currentStep = index.coerceIn(it.steps.indices))
    }

    fun nextStep() = goToStep(_uiState.value.currentStep + 1)

    fun previousStep() = goToStep(_uiState.value.currentStep - 1)

    fun save() {
        val state = _uiState.value
        if (!state.canSave) return

        _uiState.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            val padHeader = state.padHeaderUri?.let { uri ->
                appContext?.let { ctx ->
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        com.example.cashbookbd.core.UriParts.part(ctx, uri, "pad_header_image")
                    }
                }
            }
            val result = if (state.isEditing) {
                repository.update(existing = state.existingFields, values = state.values, padHeader = padHeader)
            } else {
                repository.store(state.values, padHeader)
            }
            when (result) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isSaving = false, savedMessage = result.data) }
                    // Editing the signed-in branch may change its business type /
                    // inventory system — the form variants read those from the
                    // session, so refetch settings like the web does after a
                    // branch update. Other branches don't touch the session.
                    if (state.isEditing && branchId?.toLongOrNull() == ownBranchId) {
                        sessionRepository?.refresh()
                    }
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

    fun onClearOpeningRequested() = _uiState.update { it.copy(confirmClearOpening = true) }
    fun onClearOpeningDismissed() = _uiState.update { it.copy(confirmClearOpening = false) }

    /**
     * Clears this branch's opening balances. Not undoable -- the figures are
     * kept nowhere else -- so it is only reached through the confirmation, and
     * what the server reports having cleared stays on screen afterwards rather
     * than passing by in a snackbar.
     */
    fun clearOpening() {
        val id = _uiState.value.branchId ?: return
        if (_uiState.value.isClearingOpening) return

        _uiState.update {
            it.copy(
                confirmClearOpening = false,
                isClearingOpening = true,
                clearedOpeningMessage = null,
                clearNotice = null,
                error = null,
            )
        }
        viewModelScope.launch {
            when (val result = repository.clearOpening(id)) {
                is Resource.Success -> _uiState.update {
                    it.copy(isClearingOpening = false, clearedOpeningMessage = result.data)
                }
                is Resource.Error -> _uiState.update {
                    // A refusal the server voiced as a notice stays on screen in
                    // that voice; a real fault passes by in the error snackbar.
                    // One register or the other — never the same words twice.
                    if (result.isNotice) {
                        it.copy(isClearingOpening = false, clearNotice = result.message)
                    } else {
                        it.copy(
                            isClearingOpening = false,
                            error = result.message,
                            sessionExpired = it.sessionExpired || result.isUnauthorized,
                        )
                    }
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onClearTransactionsRequested() = _uiState.update { it.copy(confirmClearTransactions = true) }
    fun onClearTransactionsDismissed() = _uiState.update { it.copy(confirmClearTransactions = false) }

    /**
     * Withdraws every voucher this branch holds from the books in one stroke.
     * Nothing is deleted — the server marks the vouchers inactive, so they stop
     * showing in reports, ledgers and balances while the entries stay on record.
     */
    fun clearTransactions() {
        val id = _uiState.value.branchId ?: return
        if (_uiState.value.clearInFlight) return

        _uiState.update {
            it.copy(
                confirmClearTransactions = false,
                isClearingTransactions = true,
                clearedTransactionsMessage = null,
                clearNotice = null,
                error = null,
            )
        }
        viewModelScope.launch {
            when (val result = repository.clearTransactions(id)) {
                is Resource.Success -> _uiState.update {
                    it.copy(isClearingTransactions = false, clearedTransactionsMessage = result.data)
                }
                is Resource.Error -> _uiState.update {
                    // Clearing transactions is owner-gated server-side: even the
                    // permission-holder is refused with who to call, marked
                    // severity "info". That answer belongs inline in the notice
                    // voice, not in red — nothing has gone wrong.
                    if (result.isNotice) {
                        it.copy(isClearingTransactions = false, clearNotice = result.message)
                    } else {
                        it.copy(
                            isClearingTransactions = false,
                            error = result.message,
                            sessionExpired = it.sessionExpired || result.isUnauthorized,
                        )
                    }
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onErrorShown() = _uiState.update { it.copy(error = null) }

    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context, branchId: String? = null) = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                val session = ServiceLocator.provideSessionManager(appContext)
                AddBranchViewModel(
                    repository = ServiceLocator.provideBranchRepository(appContext),
                    branchId = branchId,
                    canClearOpening = com.example.cashbookbd.session.Permissions.has(
                        session.permissions,
                        "branch.opening.clear",
                    ),
                    canClearTransactions = com.example.cashbookbd.session.Permissions.has(
                        session.permissions,
                        "branch.transaction.clear",
                    ),
                    steps = BranchForm.stepsFor(
                        session.permissions,
                        session.state.value.settings?.isAdministrator == true,
                    ),
                    isAdministrator = session.state.value.settings?.isAdministrator == true,
                    sessionRepository = ServiceLocator.provideSessionRepository(appContext),
                    ownBranchId = session.state.value.settings?.branchId,
                    localLanguageEnabled = session.state.value.settings?.companyLocalLanguage != null,
                    webApi = ServiceLocator.provideWebApi(appContext),
                    canManageSalaryEngine = com.example.cashbookbd.session.Permissions.has(
                        session.permissions,
                        "salary.engine.manage",
                    ),
                    appContext = appContext,
                )
            }
        }
    }
}
