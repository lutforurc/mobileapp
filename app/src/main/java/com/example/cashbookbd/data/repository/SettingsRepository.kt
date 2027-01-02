package com.example.cashbookbd.data.repository

import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.remote.ApiService
import com.example.cashbookbd.session.Settings
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException

/**
 * Loads the current user's app settings (and, crucially, their permission list)
 * from `POST /settings/get-settings`. Maps every outcome to a [Resource] and
 * flags a 401 via [Resource.Error.isUnauthorized] so callers can force re-login.
 */
class SettingsRepository(
    private val api: ApiService,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    companion object {
        private const val HTTP_UNAUTHORIZED = 401
    }

    suspend fun getSettings(): Resource<Settings> = withContext(ioDispatcher) {
        try {
            val response = api.getSettings(emptyMap())

            if (response.code() == HTTP_UNAUTHORIZED) {
                return@withContext Resource.Error(
                    "Your session has expired. Please log in again.",
                    isUnauthorized = true,
                )
            }
            if (!response.isSuccessful) {
                return@withContext Resource.Error(
                    "Server error (${response.code()}). Please try again later."
                )
            }

            val body = response.body()
                ?: return@withContext Resource.Error("Invalid response from server.")
            if (!body.success) {
                return@withContext Resource.Error(
                    body.error?.message ?: body.message?.ifBlank { null } ?: "Settings load failed."
                )
            }

            val payload = body.data?.payload
            val permissions = payload?.permissions
                .orEmpty()
                .mapNotNull { it.toPermission() }
            Resource.Success(
                Settings(
                    permissions = permissions,
                    userId = payload?.user?.id,
                    // The same choice the web resolves: users.lang -> branch
                    // ui_language -> the company's local_language.
                    serverLanguage = resolveServerLanguage(
                        choice = payload?.user?.lang,
                        branchDefault = payload?.branch?.uiLanguage,
                        companyLocal = payload?.company?.localLanguage,
                    ),
                    // What the master-data forms read to decide whether to show
                    // their Bangla boxes ("en" means the company runs in English).
                    companyLocalLanguage = payload?.company?.localLanguage?.trim()
                        ?.takeIf { it.isNotEmpty() && !it.equals("en", ignoreCase = true) },
                    businessTypeId = payload?.branch?.businessTypeId,
                    // The branch's trade name, for the dashboard's page heading.
                    branchBusinessType = payload?.branch?.businessType?.trim()
                        ?.takeIf { it.isNotEmpty() },
                    // The Tiles trade flag — "1"/"true" on, anything else off.
                    isTilesAndSanitary = payload?.branch?.isTilesAndSanitary?.trim()
                        ?.let { it == "1" || it.equals("true", ignoreCase = true) } == true,
                    // The Production menu's branch switch (manufactur_control).
                    manufacturControl = payload?.branch?.manufacturControl?.trim()
                        ?.toDoubleOrNull() == 1.0,
                    inventorySystemId = payload?.branch?.inventorySystemId,
                    branchId = payload?.branch?.id,
                    branchTypesId = payload?.branch?.branchTypesId,
                    combinedInvoiceNote = payload?.branch?.combinedInvoiceNote?.trim()
                        .let { !it.isNullOrEmpty() && it != "0" },
                    // A meta() string; Gson reads a never-written boolean false as "false".
                    invoiceVariantCombined = payload?.branch?.invoiceVariantCombined?.trim()
                        ?.takeUnless { it == "false" }.orEmpty(),
                    receivedEntryMode = payload?.branch?.receivedEntryMode?.trim().orEmpty(),
                    paymentEntryMode = payload?.branch?.paymentEntryMode?.trim().orEmpty(),
                    // meta() strings; a never-written one can arrive as "false".
                    formVariantCashReceived = payload?.branch?.formVariantCashReceived.formVariant(),
                    formVariantCashPayment = payload?.branch?.formVariantCashPayment.formVariant(),
                    formVariantBankReceived = payload?.branch?.formVariantBankReceived.formVariant(),
                    formVariantBankPayment = payload?.branch?.formVariantBankPayment.formVariant(),
                    needCustomerHandleByEmployee = payload?.branch?.needCustomerHandleByEmployee?.trim() == "1",
                    dayCloseReminder = payload?.dayCloseReminder?.takeIf { it.isJsonPrimitive }?.asString.isOnFlag(),
                    dayCloseAuto = payload?.dayCloseAuto?.takeIf { it.isJsonPrimitive }?.asString.isOnFlag(),
                    serverTimeMs = payload?.serverTime?.takeIf { it.isJsonPrimitive }?.asString?.trim()
                        ?.toDoubleOrNull()?.toLong(),
                    serverTzOffsetMinutes = payload?.serverTzOffset?.takeIf { it.isJsonPrimitive }?.asString?.trim()
                        ?.toDoubleOrNull()?.toInt(),
                    // Web: Number(company.year_closing_enabled) === 1.
                    yearClosingEnabled = payload?.company?.yearClosingEnabled?.trim()?.toDoubleOrNull() == 1.0,
                    userName = payload?.user?.name?.takeIf { it.isNotBlank() },
                    userEmail = payload?.user?.email?.takeIf { it.isNotBlank() },
                    userPhotoUrl = payload?.user?.profilePhoto?.takeIf { it.isNotBlank() },
                    transactionDate = payload?.trxDt?.takeIf { it.isNotBlank() },
                    decimalPlaces = payload?.branch?.decimalPlaces?.trim()?.toIntOrNull(),
                    roundingMode = payload?.branch?.roundingMode?.trim(),
                    dateFormat = payload?.branch?.dateFormat?.trim()?.takeIf { it.isNotEmpty() },
                    // The web gates the Product List's opening columns on == 1.
                    openingOngoing = payload?.branch?.isOpening?.trim()?.toDoubleOrNull() == 1.0,
                    // A branch column (numeric) — the web reads it truthily.
                    warrantyControll = payload?.branch?.warrantyControll?.trim()
                        ?.toDoubleOrNull() == 1.0,
                    // A branch column, not a meta — arrives as a number. The web
                    // reads it loosely (String(x) === '1'), so parse numerically.
                    useBangla = payload?.branch?.useBangla?.trim()?.toDoubleOrNull() == 1.0,
                    stockReportTypeGrouped = payload?.branch?.stockReportType?.trim()
                        ?.toDoubleOrNull() == 1.0,
                    needDemoTutorial = payload?.branch?.needDemoTutorial?.trim() == "1",
                    smsService = payload?.branch?.smsService?.trim().let { it == "true" || it == "1" },
                    // Blank URLs are dropped server-side; drop them again here
                    // so a bad row cannot put a link on a screen that opens
                    // nothing.
                    tutorialVideos = payload?.tutorialVideos
                        ?.filterValues { it.isNotBlank() }.orEmpty(),
                    // The web checks String(x) === '1' on each of these metas.
                    needCustomerArea = payload?.branch?.needCustomerArea?.trim() == "1",
                    needCustomerDateOfBirth = payload?.branch?.needCustomerDateOfBirth?.trim() == "1",
                    needCustomerOccupation = payload?.branch?.needCustomerOccupation?.trim() == "1",
                    needCustomerPermanentAddress = payload?.branch?.needCustomerPermanentAddress?.trim() == "1",
                    needCustomerPhoto = payload?.branch?.needCustomerPhoto?.trim() == "1",
                    needCustomerNationalId = payload?.branch?.needCustomerNationalId?.trim() == "1",
                    needNomineePhoto = payload?.branch?.needNomineePhoto?.trim() == "1",
                    needCustomerMotherName = payload?.branch?.needCustomerMotherName?.trim() == "1",
                    needCustomerContactPerson = payload?.branch?.needCustomerContactPerson?.trim() == "1",
                    needRelationInfo = payload?.branch?.needRelationInfo?.trim() == "1",
                    haveIsGuaranter = payload?.branch?.haveIsGuaranter?.trim() == "1",
                    haveCustomerNominee = payload?.branch?.haveCustomerNominee?.trim() == "1",
                    // A branch column like use_bangla — arrives numeric ("1"/"1.0").
                    haveCustomerSl = payload?.branch?.haveCustomerSl?.trim()?.toDoubleOrNull() == 1.0,
                    needCustomerSex = payload?.branch?.needCustomerSex?.trim() == "1",
                    multiProductOrder = payload?.branch?.multiProductOrder?.trim() == "1",
                    showVoucherImage = payload?.branch?.showVoucherImage?.trim() == "1",
                    // The web's settingOn: true, 1 or "1" (Gson gives "1", "1.0" or "true").
                    dailyBookShowBankBalance = payload?.branch?.dailyBookShowBankBalance.isSettingOn(),
                    dailyBookShowMobileBalance = payload?.branch?.dailyBookShowMobileBalance.isSettingOn(),
                    isLocalEnv = payload?.env?.trim().equals("local", ignoreCase = true),
                    // Text metas arrive as the string, or boolean false when the
                    // branch never wrote them (Gson reads that into "false").
                    mobileNumberFormat = payload?.branch?.mobileNumberFormat?.trim()
                        ?.takeUnless { it.isEmpty() || it == "false" }.orEmpty(),
                    // The user's own colours, one set per mode. "" = never
                    // chosen; kept null here so the theme layer falls back.
                    userThemeLight = com.example.cashbookbd.session.UserThemeMode(
                        primary = payload?.user?.primaryColorLight?.trim()?.takeIf { it.isNotEmpty() },
                        secondary = payload?.user?.secondaryColorLight?.trim()?.takeIf { it.isNotEmpty() },
                        success = payload?.user?.successColorLight?.trim()?.takeIf { it.isNotEmpty() },
                        danger = payload?.user?.dangerColorLight?.trim()?.takeIf { it.isNotEmpty() },
                        warning = payload?.user?.warningColorLight?.trim()?.takeIf { it.isNotEmpty() },
                        info = payload?.user?.infoColorLight?.trim()?.takeIf { it.isNotEmpty() },
                        screen = payload?.user?.pageBgColorLight?.trim()?.takeIf { it.isNotEmpty() },
                        card = payload?.user?.cardColorLight?.trim()?.takeIf { it.isNotEmpty() },
                        border = payload?.user?.borderColorLight?.trim()?.takeIf { it.isNotEmpty() },
                        tableBody = payload?.user?.tableBodyColorLight?.trim()?.takeIf { it.isNotEmpty() },
                    ),
                    userThemeDark = com.example.cashbookbd.session.UserThemeMode(
                        primary = payload?.user?.primaryColorDark?.trim()?.takeIf { it.isNotEmpty() },
                        secondary = payload?.user?.secondaryColorDark?.trim()?.takeIf { it.isNotEmpty() },
                        success = payload?.user?.successColorDark?.trim()?.takeIf { it.isNotEmpty() },
                        danger = payload?.user?.dangerColorDark?.trim()?.takeIf { it.isNotEmpty() },
                        warning = payload?.user?.warningColorDark?.trim()?.takeIf { it.isNotEmpty() },
                        info = payload?.user?.infoColorDark?.trim()?.takeIf { it.isNotEmpty() },
                        screen = payload?.user?.pageBgColorDark?.trim()?.takeIf { it.isNotEmpty() },
                        card = payload?.user?.cardColorDark?.trim()?.takeIf { it.isNotEmpty() },
                        border = payload?.user?.borderColorDark?.trim()?.takeIf { it.isNotEmpty() },
                        tableBody = payload?.user?.tableBodyColorDark?.trim()?.takeIf { it.isNotEmpty() },
                    ),
                    letterRefPrefix = payload?.branch?.letterRefPrefix?.trim()
                        ?.takeUnless { it.isEmpty() || it == "false" },
                    letterRefDate = payload?.branch?.letterRefDate?.trim()
                        ?.takeUnless { it.isEmpty() || it == "false" }
                        // A native date field only holds yyyy-MM-dd; cut like the web.
                        ?.take(10),
                    productTracking = payload?.branch?.productTracking?.trim() == "1",
                    needCode = payload?.branch?.needCode?.trim() == "1",
                    needProductGroup = payload?.branch?.needProductGroup?.trim() == "1",
                    needPackage = payload?.branch?.needPackage?.trim() == "1",
                    showSalesReference = payload?.branch?.showSalesReference?.trim()?.toDoubleOrNull() != 0.0,
                    cashPaymentDiscount = payload?.branch?.cashPaymentDiscount.isOnFlag(),
                    ledgerShowProductDetails = payload?.branch?.ledgerShowProductDetails?.trim() != "0",
                    isPlatformAdmin = payload?.isPlatformAdmin?.takeIf { it.isJsonPrimitive }?.asJsonPrimitive
                        ?.let { p -> if (p.isBoolean) p.asBoolean else p.asString.trim().let { it == "1" || it.equals("true", true) } } == true,
                    isTenantAdmin = payload?.isTenantAdmin?.takeIf { it.isJsonPrimitive }?.asJsonPrimitive
                        ?.let { p -> if (p.isBoolean) p.asBoolean else p.asString.trim().let { it == "1" || it.equals("true", true) } } == true,
                    isAdministrator = payload?.isAdministrator?.takeIf { it.isJsonPrimitive }?.asJsonPrimitive
                        ?.let { p -> if (p.isBoolean) p.asBoolean else p.asString.trim().let { it == "1" || it.equals("true", true) } } == true,
                    canManageDashboardCards = payload?.canManageDashboardCards?.takeIf { it.isJsonPrimitive }?.asJsonPrimitive
                        ?.let { p -> if (p.isBoolean) p.asBoolean else p.asString.trim().let { it == "1" || it.equals("true", true) } } == true,
                    // A key whose value is not a list is no rule, as on the web.
                    dashboardCards = payload?.dashboardCards?.takeIf { it.isJsonObject }?.asJsonObject
                        ?.entrySet()
                        ?.filter { it.value.isJsonArray }
                        ?.associate { (key, ids) ->
                            key to ids.asJsonArray.filter { it.isJsonPrimitive }.map { it.asString }
                        },
                    fyStartMonth = payload?.company?.fyStartMonth?.trim()?.toDoubleOrNull()?.toInt()
                        ?.takeIf { it in 1..12 } ?: 7,
                    // A branch column, numeric; the web reads Number(x) === 1.
                    deductStockOnDelivery = payload?.branch?.deductStockOnDelivery?.trim()
                        ?.toDoubleOrNull() == 1.0,
                    deleteWithOpeningInvoice = payload?.branch?.deleteWithOpeningInvoice.isOnFlag(),
                    deleteWithOpeningInvoiceDate = payload?.branch?.deleteWithOpeningInvoiceDate?.trim()?.take(10).orEmpty(),
                    productListInlineEdit = payload?.branch?.productListInlineEdit.isOnFlag(),
                    modulesOn = payload?.branch.let { b ->
                        com.example.cashbookbd.session.MenuPermissions.modulesOn(
                            mapOf(
                                "import_module" to b?.importModule,
                                "manufactur_control" to b?.manufacturControl,
                                "branch_transfer_module" to b?.branchTransferModule,
                                "labour_module" to b?.labourModule,
                                "hrm_module" to b?.hrmModule,
                                "product_tracking" to b?.productTracking,
                                "company_scheme" to b?.companyScheme,
                                "quotation_module" to b?.quotationModule,
                                "lpg_business_module" to b?.lpgBusinessModule,
                                "halkhata_module" to b?.halkhataModule,
                                "zakat_module" to b?.zakatModule,
                                "requisition_module" to b?.requisitionModule,
                                "somity_module" to b?.somityModule,
                                "asset_module" to b?.assetModule,
                                "help_module" to b?.helpModule,
                                // Absent (older server) = on, as the server's DEFAULT_ON_MODULES.
                                "invoice_module" to (b?.invoiceModule ?: "1"),
                                "reseller_dashboard_module" to (b?.resellerDashboardModule ?: "1"),
                                "old_software_module" to b?.oldSoftwareModule,
                                "business_insights_module" to b?.businessInsightsModule,
                            ),
                        )
                    },
                )
            )
        } catch (e: IOException) {
            // isAmbiguous marks "the server never answered" (offline, timeout):
            // the one failure a cold start may ride out on the cached settings.
            Resource.Error(
                "No internet connection. Please check your network and try again.",
                isAmbiguous = true,
            )
        } catch (e: HttpException) {
            if (e.code() == HTTP_UNAUTHORIZED) {
                Resource.Error("Your session has expired. Please log in again.", isUnauthorized = true)
            } else {
                Resource.Error("Server error (${e.code()}). Please try again later.")
            }
        } catch (e: Exception) {
            Resource.Error("Something went wrong. Please try again.")
        }
    }
}

/**
 * The web's `resolveLanguageCode` (`cashbookbd_react/src/i18n/languages.ts`):
 * the user's choice, else the branch default, decides whether to use the
 * company's local language. Anything else — including an unknown choice — is
 * English.
 */
private fun resolveServerLanguage(
    choice: String?,
    branchDefault: String?,
    companyLocal: String?,
): String {
    val pick = choice?.trim()?.takeIf { it.isNotEmpty() }
        ?: branchDefault?.trim()?.takeIf { it.isNotEmpty() }
    if (pick != "local") return "en"
    val local = companyLocal?.trim()
    return if (!local.isNullOrEmpty() && !local.equals("en", ignoreCase = true)) local else "en"
}

/** A Forms Setup choice: "" (Automatic) for blank or a stray "false". */
private fun String?.formVariant(): String =
    this?.trim()?.lowercase()?.takeUnless { it == "false" || it == "0" }.orEmpty()

/** The web's toBooleanFlag: true / "true" / 1 / "1" are on; anything else is off. */
private fun String?.isOnFlag(): Boolean {
    val v = this?.trim()?.lowercase() ?: return false
    return v == "true" || v.toDoubleOrNull() == 1.0
}

/** The web's settingOn (userFeatureSettings.ts): true, 1 or "1" -- anything else is off. */
private fun String?.isSettingOn(): Boolean {
    val v = this?.trim() ?: return false
    return v == "1" || v == "1.0" || v.equals("true", ignoreCase = true)
}
