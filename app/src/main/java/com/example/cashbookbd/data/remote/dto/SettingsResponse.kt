package com.example.cashbookbd.data.remote.dto

import com.example.cashbookbd.session.Permission
import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName
import java.lang.reflect.Type

/**
 * Mirrors `POST /settings/get-settings`, which the backend wraps with the same
 * `foundData()` helper as the dashboard (see [DashboardResponse]) — so the
 * payload is double-nested under `data.data`:
 *
 * {
 *   "success": true,
 *   "data": {
 *     "data": { "permissions": [ ... ] },   <-- [SettingsPayload]
 *     "transaction_date": ""
 *   },
 *   "error": { "code": 0 }
 * }
 */
data class SettingsResponse(
    @SerializedName("success") val success: Boolean = false,
    @SerializedName("message") val message: String? = null,
    @SerializedName("data") val data: SettingsEnvelope? = null,
    @SerializedName("error") val error: ApiError? = null,
)

data class SettingsEnvelope(
    @SerializedName("data") val payload: SettingsPayload? = null,
    @SerializedName("transaction_date") val transactionDate: String? = null,
)

data class SettingsPayload(
    @SerializedName("permissions") val permissions: List<PermissionDto>? = null,
    @SerializedName("branch") val branch: SettingsBranchDto? = null,
    @SerializedName("user") val user: SettingsUserDto? = null,
    /**
     * The branch's current transaction date, already formatted dd/MM/yyyy by the
     * backend (`us_to_bd_date`). Shown as "Trx. Dt." in the account menu, exactly
     * as the web's DropdownUser reads `settings.data.trx_dt`.
     */
    @SerializedName("trx_dt") val trxDt: String? = null,
    /**
     * The server's APP_ENV ("local"/"production"). The voucher-image URLs skip
     * the `/public` prefix on a local server, exactly like the web's ImagePopup.
     */
    @SerializedName("env") val env: String? = null,
    /**
     * `screen_key -> walkthrough URL`, for every screen an operator has
     * recorded one against **for this app**. Rides along with the settings
     * payload rather than having an endpoint of its own — there is no read
     * route for ordinary users. Rows without a URL are dropped server-side, so
     * a key that is missing here simply has no video yet.
     *
     * The payload carries the browser's links too, under `tutorial_videos`, and
     * this deliberately does not read them: one table holds a row per screen
     * with a column per platform, because a web walkthrough shows a mouse
     * moving around a page the app does not have.
     */
    @SerializedName("tutorial_videos_mobile") val tutorialVideos: Map<String, String>? = null,
    /** The signed-in user's company — only what the screens read. */
    @SerializedName("company") val company: SettingsCompanyDto? = null,
    /** Platform admin (company 1): opens Website Templates. true/1, either. */
    /** The owner's admin host (web `is_tenant_admin`): opens Server Management. true/1, either. */
    @SerializedName("is_tenant_admin") val isTenantAdmin: com.google.gson.JsonElement? = null,
    @SerializedName("is_platform_admin") val isPlatformAdmin: com.google.gson.JsonElement? = null,
    /** Super Administrator or Administrator: Branch Settings shows every step. true/1, either. */
    @SerializedName("is_administrator") val isAdministrator: com.google.gson.JsonElement? = null,
    /** Roles → Dashboard Cards: null, or `{ dashboardKey: [cardId, ...] }`. */
    @SerializedName("dashboard_cards") val dashboardCards: com.google.gson.JsonElement? = null,
    /** Owner or administrator: Roles shows the Dashboard Cards button. true/1, either. */
    @SerializedName("can_manage_dashboard_cards") val canManageDashboardCards: com.google.gson.JsonElement? = null,
    /** Branch switch: warn once the calendar passes trx_dt. true/1, either. */
    @SerializedName("day_close_reminder") val dayCloseReminder: com.google.gson.JsonElement? = null,
    /** Branch switch: the server moves trx_dt to today at midnight. true/1, either. */
    @SerializedName("day_close_auto") val dayCloseAuto: com.google.gson.JsonElement? = null,
    /** The server's clock (epoch ms) and its UTC offset (minutes). */
    @SerializedName("server_time") val serverTime: com.google.gson.JsonElement? = null,
    @SerializedName("server_tz_offset") val serverTzOffset: com.google.gson.JsonElement? = null,
)

/** `settings.data.company`: the financial year's first month (spec §41). */
data class SettingsCompanyDto(
    /** 1–12; 7 (July, Bangladesh's year) when the company never chose. */
    @SerializedName("fy_start_month") val fyStartMonth: String? = null,
    /** The company's local language code ("bn", "ar", …); "en" when none. */
    @SerializedName("local_language") val localLanguage: String? = null,
    /** 1 = the company closes years (web Sidebar: Year Closing shows only then). */
    @SerializedName("year_closing_enabled") val yearClosingEnabled: String? = null,
)

/** The signed-in user, from `settings/get-settings`. Only the fields the app reads. */
data class SettingsUserDto(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("email") val email: String? = null,
    /**
     * The user's language CHOICE — "en" or "local" (local = the company's local
     * language), never a code. The web resolves it with the branch's
     * `ui_language` and the company's `local_language`.
     */
    @SerializedName("lang") val lang: String? = null,
    /**
     * Absolute URL of the user's photo, or null when they never uploaded one.
     * The backend stores the whole URL (built with `asset()` at upload time), so
     * there is no base path to prepend — the web's DropdownUser likewise drops
     * `profile_photo` straight into an `<img src>`.
     */
    @SerializedName("profile_photo") val profilePhoto: String? = null,
    /**
     * The user's own colours (api a7484e3e): `user_theme_settings` flattened
     * onto the session user, one value per mode, "" when never chosen. Only
     * the roles this app maps are read; the web-furniture ones stay web-only.
     *
     * The payload keys carry the `theme_` prefix — they are the exact
     * `UserThemeSetting::fieldMap()` request keys, prefix included. The first
     * cut of this port read them bare and so never saw a single colour.
     */
    @SerializedName("theme_primary_color_light") val primaryColorLight: String? = null,
    @SerializedName("theme_primary_color_dark") val primaryColorDark: String? = null,
    @SerializedName("theme_secondary_color_light") val secondaryColorLight: String? = null,
    @SerializedName("theme_secondary_color_dark") val secondaryColorDark: String? = null,
    @SerializedName("theme_success_color_light") val successColorLight: String? = null,
    @SerializedName("theme_success_color_dark") val successColorDark: String? = null,
    @SerializedName("theme_danger_color_light") val dangerColorLight: String? = null,
    @SerializedName("theme_danger_color_dark") val dangerColorDark: String? = null,
    @SerializedName("theme_warning_color_light") val warningColorLight: String? = null,
    @SerializedName("theme_warning_color_dark") val warningColorDark: String? = null,
    @SerializedName("theme_info_color_light") val infoColorLight: String? = null,
    @SerializedName("theme_info_color_dark") val infoColorDark: String? = null,
    @SerializedName("theme_page_bg_color_light") val pageBgColorLight: String? = null,
    @SerializedName("theme_page_bg_color_dark") val pageBgColorDark: String? = null,
    @SerializedName("theme_card_color_light") val cardColorLight: String? = null,
    @SerializedName("theme_card_color_dark") val cardColorDark: String? = null,
    /** The line around things — cards, rules, table cells (api d20ce33a). */
    @SerializedName("theme_border_color_light") val borderColorLight: String? = null,
    @SerializedName("theme_border_color_dark") val borderColorDark: String? = null,
    /** The rows under a table's header band (api d20ce33a). */
    @SerializedName("theme_table_body_color_light") val tableBodyColorLight: String? = null,
    @SerializedName("theme_table_body_color_dark") val tableBodyColorDark: String? = null,
)

/** The current branch, from `settings/get-settings`. Only the fields the app reads. */
data class SettingsBranchDto(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("business_type_id") val businessTypeId: Int? = null,
    /**
     * The branch's trade NAME ("Trading", "Real Estate", …), the web's
     * `branch.business_type`. Its dashboards head each page with it, falling
     * back to the branch name when a record predates the field (web e49e28c9).
     */
    @SerializedName("business_type") val businessType: String? = null,
    /**
     * The branch's default language CHOICE ("en"/"local"), which applies when
     * the user has none of their own — the web's `branch.ui_language`.
     */
    @SerializedName("ui_language") val uiLanguage: String? = null,
    /**
     * The branch's "Tiles and Sanitary" trade flag. The web reads it off
     * `user/current-branch`; it rides the same `Branch::find()` row this
     * settings payload carries, so it is available here too — and without a
     * second request that the four Tiles screens could miss.
     */
    @SerializedName("is_tiles_and_sanitary") val isTilesAndSanitary: String? = null,
    /**
     * Branch column `manufactur_control` — the Production menu's branch-side
     * gate (web sidebar: permission AND this switch). Read leniently, like the
     * other branch flags: "" and "0" both mean off.
     */
    @SerializedName("manufactur_control") val manufacturControl: String? = null,
    /** Branch Settings → Modules: "1" shows the Import menu (web isModuleOn). */
    @SerializedName("import_module") val importModule: String? = null,
    /** Branch Settings → Modules: "1" shows the Help menu (the server settles unset as "1"). */
    @SerializedName("help_module") val helpModule: String? = null,
    /**
     * Which inventory system the branch runs (1 general, 2 electronics,
     * 3 construction, 4 trading) — the key the invoice variants switch on.
     * The settings `branch` is the same `Branch::find()` row the web reads via
     * `user/current-branch`, so no separate call is needed.
     */
    @SerializedName("inventory_system_id") val inventorySystemId: Int? = null,
    /** Branch category: 1 = head office — forces the Head Office cash payment variant. */
    @SerializedName("branch_types_id") val branchTypesId: Int? = null,
    /**
     * Branch meta flag: shows the Combined Invoice's Both/Purchase/Sales notes
     * switch. A meta() string — "" when never set; the mapper derives a Boolean.
     */
    @SerializedName("combined_invoice_note") val combinedInvoiceNote: String? = null,
    /** Branch Setup -> Invoice Setup: "" Automatic, "trading", "tiles" or "not_applicable". */
    @SerializedName("invoice_variant_combined") val invoiceVariantCombined: String? = null,
    /** Branch Setup -> Forms Setup: "" Automatic, "unified" or "separate". */
    @SerializedName("received_entry_mode") val receivedEntryMode: String? = null,
    @SerializedName("payment_entry_mode") val paymentEntryMode: String? = null,
    /** Branch Setup -> Forms Setup, per screen: "" Automatic, "tiles", "trading" or "general". */
    @SerializedName("form_variant_cash_received") val formVariantCashReceived: String? = null,
    @SerializedName("form_variant_cash_payment") val formVariantCashPayment: String? = null,
    @SerializedName("form_variant_bank_received") val formVariantBankReceived: String? = null,
    @SerializedName("form_variant_bank_payment") val formVariantBankPayment: String? = null,
    /**
     * Read as a string, not an Int: it comes from `meta()`, which returns "" for
     * a branch that never set it, and an empty string coerced to Int would fail
     * the whole settings parse. The mapper turns it into an Int or null.
     */
    @SerializedName("decimal_places") val decimalPlaces: String? = null,
    /** Branch Settings -> Rounding: "normal", "up" or "down". */
    @SerializedName("rounding_mode") val roundingMode: String? = null,
    /** Branch Settings -> Date Format ("dd/mm/yyyy", ...); the server sends the default when unset. */
    @SerializedName("date_format") val dateFormat: String? = null,
    /**
     * "Opening ongoing" branch flag — 1 while the business is still entering
     * opening balances. Kept a string for the same lenient-parse reason as
     * [decimalPlaces]; the mapper derives a Boolean.
     */
    @SerializedName("is_opening") val isOpening: String? = null,
    /** Branch column: the product forms carry the warranty/guarantee fields. */
    @SerializedName("warranty_controll") val warrantyControll: String? = null,
    /**
     * "Use Bangla" — the customer form asks for a Bangla name too. A column on
     * the branch rather than a meta, so it arrives as a number, never "1".
     */
    @SerializedName("use_bangla") val useBangla: String? = null,
    /** Branch column: the stock report (and ledger product cells) group by
     *  Brand → Category → Item, so product names carry their category prefix. */
    @SerializedName("stock_report_type") val stockReportType: String? = null,
    /**
     * "1" shows the tutorial-video links on the list screens (web gates its
     * YouTube icons on this). New branches default to on server-side.
     */
    @SerializedName("need_demo_tutorial") val needDemoTutorial: String? = null,
    /** Branch SMS Service switch, sent as true/false (api 690f9a05). */
    @SerializedName("sms_service") val smsService: String? = null,
    // The 2026-07 branch metas. Each arrives as "1"/"0", or the boolean `false`
    // when the meta row was never written (Gson reads that into "false") — the
    // mapper treats only "1" as on.
    /** Customer form shows the Select Area field. */
    @SerializedName("need_customer_area") val needCustomerArea: String? = null,
    /** Customer form shows the Sex field. */
    @SerializedName("need_customer_sex") val needCustomerSex: String? = null,
    /** A meta() string: "1" shows Handle By Employee on the customer forms and list. */
    @SerializedName("need_customer_handle_by_employee") val needCustomerHandleByEmployee: String? = null,
    /** Customer form shows Date of Birth. */
    @SerializedName("need_customer_date_of_birth") val needCustomerDateOfBirth: String? = null,
    /** Customer form shows Occupation. */
    @SerializedName("need_customer_occupation") val needCustomerOccupation: String? = null,
    /** Customer form shows Permanent Address. */
    @SerializedName("need_customer_permanent_address") val needCustomerPermanentAddress: String? = null,
    /** Customer form shows the Photo field. */
    @SerializedName("need_customer_photo") val needCustomerPhoto: String? = null,
    /** Customer form shows the National ID field. */
    @SerializedName("need_customer_national_id") val needCustomerNationalId: String? = null,
    /** A nominee row also carries a photo. */
    @SerializedName("need_nominee_photo") val needNomineePhoto: String? = null,
    /** Customer form shows Mother's Name. */
    @SerializedName("need_customer_mother_name") val needCustomerMotherName: String? = null,
    /** Customer form shows Contact Person + Contact Number. */
    @SerializedName("need_customer_contact_person") val needCustomerContactPerson: String? = null,
    /** Customer form shows Relation + Relation's Name. */
    @SerializedName("need_relation_info") val needRelationInfo: String? = null,
    /** Customer form carries the Guarantor panel. */
    @SerializedName("have_is_guaranter") val haveIsGuaranter: String? = null,
    /** Customer form carries the Nominee panel. */
    @SerializedName("have_customer_nominee") val haveCustomerNominee: String? = null,
    /** Branch COLUMN (numeric, like use_bangla): shows Customer Number. */
    @SerializedName("have_customer_sl") val haveCustomerSl: String? = null,
    /** One order may carry several products (the multi-product order grid). */
    @SerializedName("multi_product_order") val multiProductOrder: String? = null,
    /** Ledger/cashbook reports show the voucher image column. */
    @SerializedName("show_voucher_image") val showVoucherImage: String? = null,
    /** Branch Settings → "Show Closing Bank Balance?": the Daily Account Book's bank table. */
    @SerializedName("daily_book_show_bank_balance") val dailyBookShowBankBalance: String? = null,
    /** Branch Settings → "Show Mobile Bank Balance?": the Daily Account Book's mobile-bank table. */
    @SerializedName("daily_book_show_mobile_balance") val dailyBookShowMobileBalance: String? = null,
    /** How mobile numbers are grouped on screen ("#####-######"); text meta. */
    @SerializedName("mobile_number_format") val mobileNumberFormat: String? = null,
    /** Allotment-letter reference prefix (e.g. "BST/ALLOT"); text meta. */
    @SerializedName("letter_ref_prefix") val letterRefPrefix: String? = null,
    /** The date the branch's letters carry (yyyy-MM-dd); text meta. */
    @SerializedName("letter_ref_date") val letterRefDate: String? = null,
    /**
     * Branch Setup → Product Setup → "Product Tracking?". On, the cash
     * received/payment product box stays on the form for every party (api
     * 0b17783f); the web's cash screens read the same flag.
     */
    @SerializedName("product_tracking") val productTracking: String? = null,
    /** Branch meta: the product form shows the Product Code box (own, company-unique code). */
    @SerializedName("need_code") val needCode: String? = null,
    /** Branch meta: the product form shows the Product Group dropdown, above Category. */
    @SerializedName("need_product_group") val needProductGroup: String? = null,
    /** Branch meta: the product form shows the Pack Size dropdown. */
    @SerializedName("need_package") val needPackage: String? = null,
    /**
     * Branch → Invoice Setup → "Show Product Information in Ledger Details"
     * (web 37342813). Unset reads as on: only an explicit "0" hides the lines.
     */
    @SerializedName("ledger_show_product_details") val ledgerShowProductDetails: String? = null,
    /** Branch → Invoice Setup → "Show Reference in Sales Invoice?". Only an explicit "0" hides it. */
    @SerializedName("show_sales_reference") val showSalesReference: String? = null,
    /** Branch → "Cash Payment Discount?": real-estate Cash Payment shows Previous Balance and Discount (web 2384e3bb). "1" = on. */
    @SerializedName("cash_payment_discount") val cashPaymentDiscount: String? = null,
    /** Branch meta: stock leaves on a delivery, not on the invoice (web 760144c6). */
    @SerializedName("deduct_stock_on_delivery") val deductStockOnDelivery: String? = null,
    /** Product List's second delete: product + its one old opening invoice (web 4244e4d1). */
    @SerializedName("delete_with_opening_invoice") val deleteWithOpeningInvoice: String? = null,
    @SerializedName("delete_with_opening_invoice_date") val deleteWithOpeningInvoiceDate: String? = null,
    /** "Editable Measurement on Product List?" (web f6f7ff4f). */
    @SerializedName("product_list_inline_edit") val productListInlineEdit: String? = null,
    // Branch Settings → Modules switches (api SettingsController settles them to "1"/"0").
    // import_module / help_module are declared above, beside manufactur_control.
    @SerializedName("branch_transfer_module") val branchTransferModule: String? = null,
    @SerializedName("labour_module") val labourModule: String? = null,
    @SerializedName("hrm_module") val hrmModule: String? = null,
    @SerializedName("company_scheme") val companyScheme: String? = null,
    @SerializedName("quotation_module") val quotationModule: String? = null,
    @SerializedName("lpg_business_module") val lpgBusinessModule: String? = null,
    @SerializedName("halkhata_module") val halkhataModule: String? = null,
    @SerializedName("zakat_module") val zakatModule: String? = null,
    @SerializedName("somity_module") val somityModule: String? = null,
    @SerializedName("requisition_module") val requisitionModule: String? = null,
    @SerializedName("asset_module") val assetModule: String? = null,
    @SerializedName("old_software_module") val oldSoftwareModule: String? = null,
    // Business Insights page (web 2026-12-11): off until switched on.
    @SerializedName("business_insights_module") val businessInsightsModule: String? = null,
    // Older servers never send these two; SettingsRepository reads absent as on.
    @SerializedName("invoice_module") val invoiceModule: String? = null,
    @SerializedName("reseller_dashboard_module") val resellerDashboardModule: String? = null,)

/**
 * A permission as sent by the backend. It may arrive as an object
 * (`{ id, name, group_name }`) or as a bare string (`"cash.received.create"`);
 * [PermissionDtoDeserializer] normalizes both into this shape.
 */
data class PermissionDto(
    val id: Long? = null,
    val name: String? = null,
    val groupName: String? = null,
) {
    /** Maps to the domain [Permission], dropping entries without a usable name. */
    fun toPermission(): Permission? =
        name?.takeIf { it.isNotBlank() }?.let { Permission(id = id, name = it, groupName = groupName) }
}

/**
 * Accepts either a JSON string or a `{ id, name, group_name }` object for a
 * permission, matching the web helper's dual-shape support. Registered on the
 * shared Gson in [com.example.cashbookbd.data.remote.NetworkModule].
 */
class PermissionDtoDeserializer : JsonDeserializer<PermissionDto> {
    override fun deserialize(
        json: JsonElement,
        typeOfT: Type,
        context: JsonDeserializationContext,
    ): PermissionDto = when {
        json.isJsonPrimitive -> PermissionDto(name = json.asString)
        json.isJsonObject -> {
            val obj = json.asJsonObject
            fun field(key: String): JsonElement? = obj.get(key)?.takeUnless { it.isJsonNull }
            PermissionDto(
                id = field("id")?.asLong,
                name = field("name")?.asString,
                groupName = field("group_name")?.asString,
            )
        }
        else -> PermissionDto()
    }
}