package com.example.cashbookbd.ui.branch

import com.example.cashbookbd.ui.reports.model.SelectorOption

/**
 * The branch wizard's state.
 *
 * Field values live in [values], keyed by the API name from [BranchForm], rather
 * than as forty named properties: the form is driven by configuration, and the
 * payload is a map of exactly these keys, so a map is what the state should be.
 */
data class AddBranchUiState(
    /** The branch being edited, or null when creating. */
    val branchId: String? = null,
    /**
     * Every field the server returned for this branch. Posted back with the
     * edits merged over it, so settings the form does not show survive.
     */
    val existingFields: Map<String, String> = emptyMap(),
    /**
     * Add Branch only: (plan limit, branches used) once every branch seat is
     * taken -- the web's RequireBranchQuota, which keeps the form shut.
     */
    val branchQuotaFull: Pair<Int, Int>? = null,
    /** Current form values, keyed by API name. */
    val values: Map<String, String> = emptyMap(),
    val currentStep: Int = 0,
    val branchTypes: List<SelectorOption> = emptyList(),
    val businessTypes: List<SelectorOption> = emptyList(),
    val inventorySystems: List<SelectorOption> = emptyList(),
    val paperSizes: List<SelectorOption> = emptyList(),
    /** True while the pickers (and, when editing, the branch) are being fetched. */
    val isLoadingOptions: Boolean = false,
    val optionsError: String? = null,
    val isSaving: Boolean = false,
    /** Failure reason from the last save attempt. */
    val error: String? = null,
    /** Set once the branch is saved; the screen navigates back. */
    val savedMessage: String? = null,
    val sessionExpired: Boolean = false,
    /**
     * Clearing this branch's opening balances. Offered only to those holding
     * `branch.opening.clear`, and only when editing -- a branch being created
     * has no openings to clear.
     */
    val canClearOpening: Boolean = false,
    val confirmClearOpening: Boolean = false,
    val isClearingOpening: Boolean = false,
    /** The server's count of what was cleared, shown until the screen leaves. */
    val clearedOpeningMessage: String? = null,
    /**
     * Withdrawing every voucher the branch holds from the books. Carries a
     * permission of its own (`branch.transaction.clear`) rather than riding
     * along on the one that clears openings.
     */
    val canClearTransactions: Boolean = false,
    val confirmClearTransactions: Boolean = false,
    val isClearingTransactions: Boolean = false,
    val clearedTransactionsMessage: String? = null,
    /**
     * A refusal the server marked severity "info" — a normal answer naming who
     * to call, not a fault. Shown inline in the notice voice, never as the red
     * snackbar error, and never both.
     */
    val clearNotice: String? = null,
    /**
     * The wizard for this user — [BranchForm.stepsFor]. The SaaS step is absent
     * for anyone who cannot reach anything on it.
     */
    val roleSteps: List<BranchStep> = BranchForm.steps,
    /** Super Administrator or Administrator: every step, whatever the business type. */
    val isAdministrator: Boolean = false,
    /** The company runs a local language, so its Bangla boxes are shown. */
    val localLanguageEnabled: Boolean = false,
    /** Language Settings: the company switch and this branch's defaults. */
    val language: BranchLanguageUiState = BranchLanguageUiState(),
    /** Face Attendance: this branch's terminal options. */
    val faceAttendance: BranchFaceUiState = BranchFaceUiState(),
    /** Payroll's "Salary from Pay Heads?" — its own endpoint, saved at once. */
    val salaryEngine: SalaryEngineUiState = SalaryEngineUiState(),
    /** A letterhead image picked on this phone, sent with the next save. */
    val padHeaderUri: android.net.Uri? = null,
    val padHeaderName: String? = null,
) {
    val isEditing: Boolean get() = branchId != null

    /** The two steps whose saves have endpoints of their own. */
    /** The wizard as drawn: [roleSteps] narrowed by the business type on Basic Info. */
    val steps: List<BranchStep> get() = BranchForm.forBusinessType(roleSteps, values["business_type_id"], isAdministrator)

    val hasLanguageStep: Boolean get() = steps.any { it.title == "Language Settings" }
    val hasFaceStep: Boolean get() = steps.any { it.title == "Attendance" }

    /**
     * Both clears show under the same two conditions: the permission, and a
     * branch still marked "Opening ongoing?". Past that point the branch is
     * trading for real and a wholesale clear is no longer a correction.
     */
    val showClearOpening: Boolean get() = canClearOpening && isEditing && flag("is_opening")

    val showClearTransactions: Boolean get() = canClearTransactions && isEditing && flag("is_opening")

    /** Either clear in flight disables both buttons. */
    val clearInFlight: Boolean get() = isClearingOpening || isClearingTransactions

    val screenTitle: String get() = if (isEditing) "Edit Branch" else "Add Branch"

    val saveLabel: String get() = if (isEditing) "Update Branch" else "Save Branch"

    val step: BranchStep get() = steps[currentStep.coerceIn(steps.indices)]

    val isFirstStep: Boolean get() = currentStep == 0

    val isLastStep: Boolean get() = currentStep == steps.lastIndex

    /**
     * False when the company has no Guest Receivable head, so Income at
     * Settlement cannot be chosen (web AddBranch.tsx:1269, 1599). Unknown
     * (a new branch) counts as ready, as the web's `!== false`.
     */
    val hotelGuestReceivableReady: Boolean
        get() = existingFields["hotel_guest_receivable_ready"].let { it != "false" && it != "0" }

    fun text(key: String): String = values[key].orEmpty()

    fun flag(key: String): Boolean = values[key].isOn()

    fun option(key: String, from: List<SelectorOption>): SelectorOption? =
        from.firstOrNull { it.id == values[key].orEmpty() }

    fun options(source: BranchOptions): List<SelectorOption> = when (source) {
        BranchOptions.BRANCH_TYPE -> branchTypes
        BranchOptions.BUSINESS_TYPE -> businessTypes
        BranchOptions.INVENTORY_SYSTEM -> inventorySystems
        BranchOptions.PAPER_SIZE -> paperSizes
        BranchOptions.STATUS -> BranchForm.statusOptions
        BranchOptions.PAD_HEADING -> BranchForm.padHeadingOptions
        BranchOptions.PRINT_SIZE -> BranchForm.printSizeOptions
        BranchOptions.MONEY_FORMAT -> BranchForm.moneyFormatOptions
        BranchOptions.PAD_PRINT_MODE -> BranchForm.padPrintModeOptions
        BranchOptions.DOWN_PAYMENT_BASE -> BranchForm.downPaymentBaseOptions
        BranchOptions.DDL_LINES -> BranchForm.ddlLineOptions
        BranchOptions.HOTEL_VAT_MODE -> BranchForm.hotelVatModeOptions
        BranchOptions.HOTEL_DUE_MODE -> BranchForm.hotelDueModeOptions
        // Settlement leaves the list while it cannot be chosen, unless it is already saved.
        BranchOptions.HOTEL_INCOME_MODE -> BranchForm.hotelIncomeModeOptions.filter {
            it.id != "settlement" || hotelGuestReceivableReady || text("hotel_income_mode") == "settlement"
        }
        BranchOptions.INVOICE_VARIANT_PURCHASE -> BranchForm.invoiceVariantPurchaseOptions
        BranchOptions.INVOICE_VARIANT_SALES -> BranchForm.invoiceVariantSalesOptions
        BranchOptions.INVOICE_VARIANT_PURCHASE_RETURN -> BranchForm.invoiceVariantPurchaseReturnOptions
        BranchOptions.INVOICE_VARIANT_SALES_RETURN -> BranchForm.invoiceVariantSalesReturnOptions
        BranchOptions.INVOICE_VARIANT_COMBINED -> BranchForm.invoiceVariantCombinedOptions
        BranchOptions.FORM_VARIANT_CASH_RECEIVED -> BranchForm.formVariantCashReceivedOptions
        BranchOptions.FORM_VARIANT_CASH_PAYMENT -> BranchForm.formVariantCashReceivedOptions
        BranchOptions.FORM_VARIANT_BANK_RECEIVED -> BranchForm.formVariantBankReceivedOptions
        BranchOptions.FORM_VARIANT_BANK_PAYMENT -> BranchForm.formVariantBankReceivedOptions
        BranchOptions.RECEIVED_ENTRY_MODE -> BranchForm.receivedEntryModeOptions
        BranchOptions.PAYMENT_ENTRY_MODE -> BranchForm.paymentEntryModeOptions
        BranchOptions.PAD_LOGO_POSITION -> BranchForm.padLogoPositionOptions
        BranchOptions.LEDGER_DISCOUNT_SPLIT -> BranchForm.ledgerDiscountSplitOptions
        BranchOptions.SCHEME_DUE_WEEKDAY -> BranchForm.schemeDueWeekdayOptions
        BranchOptions.DATE_FORMAT -> BranchForm.dateFormatOptions
        BranchOptions.ROUNDING_MODE -> BranchForm.roundingModeOptions
    }

    /**
     * Required fields are spread across steps, so saving is gated on all of
     * them — not just the ones on the page in view. [missingLabel] names the
     * first gap so the screen can say which.
     */
    val missingKey: String? get() = BranchForm.requiredKeys.firstOrNull { values[it].isNullOrBlank() }

    val missingLabel: String?
        get() = when {
            // The web requires the Bangla name too while the company runs Bangla.
            localLanguageEnabled && text("name_local").isBlank() -> "Branch Name (Bangla)"
            else -> missingKey?.let { key ->
                steps.flatMap { it.fields }.firstOrNull { it.key == key }?.label ?: key
            }
        }

    val canSave: Boolean
        get() = !isSaving && missingKey == null &&
            (!localLanguageEnabled || text("name_local").isNotBlank())
}

/** Language Settings: the company's local-language switch and one branch's defaults. */
data class BranchLanguageUiState(
    val isLoaded: Boolean = false,
    val isLoading: Boolean = false,
    /** "" while the company does not run a local language; otherwise its code ("bn"). */
    val localLanguage: String = "",
    /** The company's local language as it should be written ("বাংলা"). */
    val localLabel: String = "বাংলা",
    /** "en" or "local" — the web stores a choice, not a code. */
    val uiLanguage: String = "en",
    val printLanguage: String = "en",
    /** "auto", "latin" or "native". */
    val digitStyle: String = "auto",
    /** Echoed back on save so the panel does not reset a size it does not edit. */
    val fontScale: Double? = null,
    val isSaving: Boolean = false,
    val error: String? = null,
) {
    val localEnabled: Boolean get() = localLanguage.isNotBlank()
}

/** Face Attendance: this branch's terminal options (hrm_attendance_settings). */
/** Shown only to `salary.engine.manage`, and only once the branch exists. */
data class SalaryEngineUiState(
    val canManage: Boolean = false,
    val on: Boolean = false,
    val saving: Boolean = false,
)

data class BranchFaceUiState(
    val isLoaded: Boolean = false,
    val isLoading: Boolean = false,
    val autoApprove: Boolean = false,
    val retentionDays: String = "0",
    val allowAdvance: Boolean = false,
    val sandwichOneSide: String = "none",
    val isSaving: Boolean = false,
    val error: String? = null,
    val message: String? = null,
)

/** Reads a flag that may arrive as 1/0, "1"/"0" or true/false. */
internal fun String?.isOn(): Boolean {
    val text = this?.trim().orEmpty()
    return text.equals("true", ignoreCase = true) || text.toDoubleOrNull()?.let { it != 0.0 } == true
}
