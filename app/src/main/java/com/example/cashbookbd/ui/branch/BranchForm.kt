package com.example.cashbookbd.ui.branch

import androidx.compose.ui.text.input.KeyboardType
import com.example.cashbookbd.ui.reports.model.SelectorOption

/**
 * The branch form's shape, mirroring the web's four-step AddBranch wizard.
 *
 * Declared as data rather than laid out by hand: the form carries roughly forty
 * fields, and spelling each one out in the screen would bury the handful of
 * things that are actually per-field. [AddBranchScreen] walks this list, so
 * adding a setting the backend gains is one entry here.
 *
 * Every [BranchField.key] is the exact name `branch/branch-store` and
 * `branch/branch-update` expect, which is what lets the form post as a map.
 */
sealed interface BranchField {
    val key: String
    val label: String

    /**
     * What the setting does, said under the field itself — the web's 2026-08-03
     * change. Null keeps the field bare.
     */
    val description: String?

    /** Drawn only while this toggle key is on (a setting's own detail). */
    val visibleWhen: String? get() = null

    /** Drawn only when editing — the web's `formData.id` sections. */
    val editOnly: Boolean get() = false

    /** Only user 1 — the account owner — sees it; the API drops it for anyone else. */
    val ownerOnly: Boolean get() = false

    /** Free text. [keyboard] picks the soft-keyboard layout. */
    data class Text(
        override val key: String,
        override val label: String,
        val keyboard: KeyboardType = KeyboardType.Text,
        /** A taller textarea (the letter signature block). */
        val multiline: Boolean = false,
        override val description: String? = null,
        override val visibleWhen: String? = null,
        override val ownerOnly: Boolean = false,
        /** A local-language (Bangla) box, shown only while the company runs one. */
        val localOnly: Boolean = false,
        override val editOnly: Boolean = false,
    ) : BranchField

    /** Pick one from [source]. */
    data class Choice(
        override val key: String,
        override val label: String,
        val source: BranchOptions,
        override val description: String? = null,
        override val visibleWhen: String? = null,
    ) : BranchField

    /** An on/off setting, posted as "1"/"0". */
    data class Toggle(
        override val key: String,
        override val label: String,
        override val description: String? = null,
        override val ownerOnly: Boolean = false,
        override val visibleWhen: String? = null,
        override val editOnly: Boolean = false,
    ) : BranchField

    /** A ruled-off heading inside a step — the web's `<h4>` sections. Posts nothing. */
    data class Section(
        override val label: String,
        override val description: String? = null,
        override val editOnly: Boolean = false,
    ) : BranchField {
        override val key: String get() = "section:$label"
    }

    /** A line of plain text, shown while [hiddenWhen] is off. Posts nothing. */
    data class Note(
        override val label: String,
        val hiddenWhen: String,
    ) : BranchField {
        override val key: String get() = "note:$label"
        override val description: String? get() = null
    }

    /**
     * Payroll's "Salary from Pay Heads?" — not a branch setting but its own
     * endpoint (`hrms/salary/engine`), saved the moment it is switched, and only
     * for `salary.engine.manage`. Posts nothing with the branch.
     */
    data object SalaryEngine : BranchField {
        override val key: String get() = "salary_engine"
        override val label: String get() = "Salary from Pay Heads?"
        override val description: String get() = "On, Salary Generate pays each employee from their salary revision, one column per pay head (Basic, Mobile Bill, Lunch Bill...). Off, the old fixed sheet. Saved at once; switch it off to go back."
        override val editOnly: Boolean get() = true
    }

    /** Where Clear Opening / Clear Transactions sit — right under the opening switches, as on the web. */
    data object ClearActions : BranchField {
        override val key: String get() = "clear_actions"
        override val label: String get() = ""
        override val description: String? get() = null
    }
}

/**
 * Where a [BranchField.Choice] gets its options. The first three are fetched
 * from `settings/get-branch-settings`; the rest are fixed lists the web keeps in
 * its DataConstant module and are repeated here so the two stay in step.
 */
enum class BranchOptions {
    BRANCH_TYPE,
    BUSINESS_TYPE,
    INVENTORY_SYSTEM,
    PAPER_SIZE,
    STATUS,
    PAD_HEADING,
    PRINT_SIZE,
    MONEY_FORMAT,
    PAD_PRINT_MODE,
    DOWN_PAYMENT_BASE,
    DDL_LINES,
    HOTEL_VAT_MODE,
    HOTEL_DUE_MODE,
    HOTEL_INCOME_MODE,
    INVOICE_VARIANT_PURCHASE,
    INVOICE_VARIANT_SALES,
    INVOICE_VARIANT_PURCHASE_RETURN,
    INVOICE_VARIANT_SALES_RETURN,
    INVOICE_VARIANT_COMBINED,
    FORM_VARIANT_CASH_RECEIVED,
    FORM_VARIANT_CASH_PAYMENT,
    FORM_VARIANT_BANK_RECEIVED,
    FORM_VARIANT_BANK_PAYMENT,
    RECEIVED_ENTRY_MODE,
    PAYMENT_ENTRY_MODE,
    PAD_LOGO_POSITION,
    LEDGER_DISCOUNT_SPLIT,
    SCHEME_DUE_WEEKDAY,
    DATE_FORMAT,
    ROUNDING_MODE,
}

/**
 * One page of the wizard. A step with [anyOf] permissions is left out of the
 * list entirely for anyone holding none of them, so everyone else keeps the
 * same steps and the same numbering. Hiding it is only tidiness — the server
 * drops those settings from the save for a caller who lacks the permission.
 */
data class BranchStep(
    val title: String,
    val summary: String,
    val fields: List<BranchField>,
    val anyOf: List<String> = emptyList(),
    /** Super Administrator and Administrator only, whatever the permissions (web, 4 Dec 2026). */
    val adminOnly: Boolean = false,
)

object BranchForm {

    /**
     * The step everyone sees. The SaaS step is appended by [stepsFor] only for
     * whoever runs the platform.
     */
    val steps: List<BranchStep> = listOf(
        BranchStep(
            title = "Basic Info",
            summary = "Branch identity, contact details, and status.",
            fields = listOf(
                BranchField.Text(
                    "name", "Branch Name",
                    description = "How the branch is named everywhere it is listed, and on its printed papers.",
                ),
                BranchField.Text(
                    "name_local", "Branch Name (Bangla)",
                    description = "The branch name in the company's local language, printed beside the English one where the paper needs both.",
                    localOnly = true,
                ),
                BranchField.Choice(
                    "branch_types_id", "Branch Type", BranchOptions.BRANCH_TYPE,
                    description = "Head office or an ordinary branch. The head office sees company-wide figures and lists the others do not.",
                ),
                BranchField.Choice(
                    "business_type_id", "Business Type", BranchOptions.BUSINESS_TYPE,
                    description = "The trade the branch is in. It decides which dashboard the branch opens on.",
                ),
                BranchField.Choice(
                    "inventory_system_id", "Inventory System", BranchOptions.INVENTORY_SYSTEM,
                    description = "Which purchase and sales screens the branch works with — electronics, construction or trading.",
                ),
                BranchField.Text(
                    "email", "Email", KeyboardType.Email,
                    description = "The branch's own address, printed on its papers so customers can write back.",
                ),
                BranchField.Text(
                    "phone", "Phone", KeyboardType.Phone,
                    description = "The number printed on invoices and letters from this branch.",
                ),
                BranchField.Text(
                    "contact_person", "Contact Person",
                    description = "Who to ask for at this branch — the manager or whoever answers for it.",
                ),
                BranchField.Text(
                    "contact_person_local", "Contact Person (Bangla)",
                    localOnly = true,
                ),
                BranchField.Text(
                    "address", "Address",
                    description = "Where the branch sits. It goes under the heading on its printed papers.",
                ),
                BranchField.Text(
                    "address_local", "Address (Bangla)", multiline = true,
                    localOnly = true,
                ),
                BranchField.Text(
                    "notes", "Notes",
                    description = "For the office's own remarks about this branch. Nothing here is printed.",
                ),
                BranchField.Text(
                    "notes_local", "Notes (Bangla)", multiline = true,
                    localOnly = true,
                ),
                BranchField.Choice(
                    "status", "Status", BranchOptions.STATUS,
                    description = "An inactive branch stays on record with all its figures, but nobody can work in it.",
                ),
            ),
        ),
        BranchStep(
            title = "Print Setup",
            summary = "Print preferences, page size, and letterhead setup.",
            fields = listOf(
                BranchField.Choice(
                    "pad_heading_print", "Print Heading", BranchOptions.PAD_HEADING,
                    description = "Whose letterhead the software draws at the top — this branch's, the company's, or an uploaded image.",
                ),
                BranchField.Choice(
                    "print_size", "Printer Settings", BranchOptions.PRINT_SIZE,
                    description = "A normal printer prints a full page; a POS printer prints the narrow roll used at a counter.",
                ),
                BranchField.Choice(
                    "paper_size", "Invoice Page Size", BranchOptions.PAPER_SIZE,
                    description = "The paper an invoice is laid out for, so it fills the sheet the branch actually prints on.",
                ),
                // The web's "Pad Head" section: pre-printed pads skip the drawn
                // letterhead and leave a measured blank space at the top.
                BranchField.Section("Pad Head"),
                BranchField.Choice("pad_print_mode", "Pad Head Printing", BranchOptions.PAD_PRINT_MODE),
                BranchField.Text(
                    "preprinted_pad_height", "Blank Space at Top (px)", KeyboardType.Number,
                    description = "How deep the printed pad head is, so nothing prints on top of it. 96 px is about an inch of paper. Used only when Pre-printed Pad is chosen.",
                ),
                BranchField.Section("Pad Logo"),
                BranchField.Toggle(
                    "pad_logo_enabled", "Show Company Logo on Pad",
                    description = "Prints the company's logo on every pad head. Off by default, so the pad prints exactly as it did before. The image is uploaded once on the Company screen -- here only its place, size and margins are set.",
                ),
                BranchField.Choice(
                    "pad_logo_position", "Logo Position", BranchOptions.PAD_LOGO_POSITION,
                    description = "Which part of the pad head the logo takes. Top puts it above the branch name.",
                    visibleWhen = "pad_logo_enabled",
                ),
                BranchField.Text(
                    "pad_logo_width", "Logo Width (px)", KeyboardType.Number,
                    description = "The width of the box the logo is drawn in. The image keeps its own shape inside it.",
                    visibleWhen = "pad_logo_enabled",
                ),
                BranchField.Text(
                    "pad_logo_height", "Logo Height (px)", KeyboardType.Number,
                    description = "The height of that same box. A wide logo leaves blank space above and below, so it is never stretched.",
                    visibleWhen = "pad_logo_enabled",
                ),
                BranchField.Text(
                    "pad_logo_margin_top", "Top Margin (px)", KeyboardType.Phone, // Phone: the one numeric pad with a minus
                    description = "Distance from the top of the pad head to the logo. Read for every position. A minus value pulls the logo up.",
                    visibleWhen = "pad_logo_enabled",
                ),
                BranchField.Text(
                    "pad_logo_margin_right", "Right Margin (px)", KeyboardType.Phone, // Phone: the one numeric pad with a minus
                    description = "Distance from the paper's right edge. Used when the logo sits on the right. A minus value pushes the logo further right.",
                    visibleWhen = "pad_logo_enabled",
                ),
                BranchField.Text(
                    "pad_logo_margin_left", "Left Margin (px)", KeyboardType.Phone, // Phone: the one numeric pad with a minus
                    description = "Distance from the paper's left edge. Used when the logo sits on the left. A minus value pushes the logo further left.",
                    visibleWhen = "pad_logo_enabled",
                ),
                BranchField.Text(
                    "salutation_male", "Salutation (Male)",
                    description = "How a letter greets a male customer. Left blank, the software's own wording is used.",
                ),
                BranchField.Text(
                    "salutation_female", "Salutation (Female)",
                    description = "How a letter greets a female customer. Left blank, the software's own wording is used.",
                ),
                BranchField.Text(
                    "salutation_other", "Salutation (Other / Not Set)",
                    description = "Used when the customer's sex is not recorded, so a letter never goes out addressed wrongly.",
                ),
                // The web edits this with a rich-text editor; the raw HTML is
                // editable here so the block still saves from the phone.
                BranchField.Text("letter_signature", "Letter Signature Block", multiline = true),
            ),
        ),
        BranchStep(
            title = "Language Settings",
            summary = "Whether the software also runs in Bangla, and this branch's default screen and print language.",
            fields = emptyList(),
            anyOf = listOf("language.settings"),
        ),
        BranchStep(
            title = "Invoice Setup",
            summary = "Invoice labels, notes, formatting, and display options.",
            fields = listOf(
                BranchField.Text(
                    "purchase_note", "Purchase Invoice Note",
                    description = "Standing wording printed at the foot of every purchase invoice — terms, conditions, whatever the branch always says.",
                ),
                BranchField.Text(
                    "sales_note", "Sales Invoice Note",
                    description = "The same, printed at the foot of every sales invoice.",
                ),
                BranchField.Choice(
                    "money_format", "Money Format", BranchOptions.MONEY_FORMAT,
                    description = "Where the word Taka sits when the amount is written out — before the words, after them, or wrapped in Only.",
                ),
                BranchField.Text(
                    "invoice_label", "Invoice Label",
                    description = "What the paper calls itself at the top — Invoice, Cash Memo, Bill, whatever the branch issues.",
                ),
                BranchField.Text(
                    "device_identifier_text", "Device Identifier Text",
                    description = "The word printed before a serial number on the invoice, such as IMEI or Engine No. Left blank, the number stands alone.",
                ),
                BranchField.Text(
                    "manual_voucher_no_label", "Memo No.",
                    description = "What the sales invoice calls its handwritten voucher number. Blank shows Memo No.",
                ),
                BranchField.Text(
                    "manual_voucher_date_label", "Memo Date",
                    description = "The same for the voucher's date. Blank shows Memo Date.",
                ),
                BranchField.Text(
                    "manual_challan_no_label", "Challan No",
                    description = "What the sales invoice calls the paper the goods went out on. Blank shows Challan No.",
                ),
                BranchField.Text(
                    "manual_challan_date_label", "Challan Date",
                    description = "The same for the challan's date. Blank shows Challan Date.",
                ),
                BranchField.Choice(
                    "ledger_discount_split", "Ledger: Discounted Bill", BranchOptions.LEDGER_DISCOUNT_SPLIT,
                    description = "As it is now shows the party's line net of the discount -- one line a bill. The other shows the bill at full value with the discount as a line of its own on the opposite side.",
                ),
                BranchField.Toggle(
                    "ledger_show_product_details", "Show Product Information in Ledger Details",
                    description = "Prints each product's name inside the Product & Details column of the Purchase and Sales ledgers. Off, the column still shows the account and the note, and the quantity, rate and total columns are untouched.",
                ),
                BranchField.Toggle(
                    "deduct_stock_on_delivery", "Enable Deduct Stock on Delivery",
                    description = "Makes the 'Deduct stock on delivery' option available on this branch's sales invoices, so the stock leaves the godown when the delivery is posted rather than when the invoice is written. Turning it on does not switch any invoice on by itself -- each invoice still chooses. Off is the historical behaviour: every invoice takes the stock at once.",
                ),
                BranchField.Text(
                    "dashboard_top_sales_days", "Dashboard Top Sales Days", KeyboardType.Number,
                    description = "How many days back the dashboard's top-selling list counts. 1 means today alone; left empty it looks back 7 days.",
                ),
                BranchField.Text(
                    "dashboard_top_purchase_days", "Dashboard Top Purchase Days", KeyboardType.Number,
                    description = "How many days back the dashboard's top-purchase list counts. Left empty it follows the top-sales window above.",
                ),
                BranchField.Text(
                    "dashboard_due_soon_days", "Dashboard Due Soon Days", KeyboardType.Number,
                    description = "How many days ahead the dashboard's installments card looks. Left empty it looks 7 days ahead.",
                ),
                BranchField.Toggle(
                    "show_spelling_of_money", "Show spelling of money in invoice",
                    description = "Prints the invoice total in words beneath the figure.",
                ),
                BranchField.Toggle(
                    "show_sales_balance_summary", "Show Balance Summary in Sales & Purchase Invoice",
                    description = "Shows Previous Balance, Current Invoice, Discount, Received/Payment Amount and Total Tk. on the sales and purchase invoice screens. Off, the block is not drawn.",
                ),
                BranchField.Toggle(
                    "show_instalment_list", "Show instalment list in invoice",
                    description = "Prints the instalment schedule, with its dates and amounts, on an instalment sale.",
                ),
                BranchField.Toggle(
                    "show_description_in_invoice", "Show description in invoice",
                    description = "Prints each item's description line under its name.",
                ),
                BranchField.Toggle(
                    "show_sales_reference", "Show Reference in Sales Invoice?",
                    description = "Shows the Reference switch beside the customer on the tiles sales invoice, where the person who brought the sale is chosen. Off, the switch is not drawn; references already saved stay on their invoices.",
                ),
                BranchField.Toggle(
                    "show_brand_in_invoice", "Show brand in invoice",
                    description = "Prints the brand of each item beside its name.",
                ),
                BranchField.Toggle(
                    "show_category_in_invoice", "Show category in invoice",
                    description = "Prints the category of each item beside its name.",
                ),
                BranchField.Toggle(
                    "combined_invoice_note", "Show combined invoice note",
                    description = "Offers a note box on the combined trading entry, so one remark covers the whole invoice.",
                ),
                BranchField.Section("Stock"),
                BranchField.Toggle(
                    "warn_negative_stock_sale", "Warn On Negative Stock Sale?",
                    description = "Asks before an invoice sells more than the branch holds. Goods often arrive before the supplier's bill does, so the sale still goes through once confirmed -- this only makes sure a wrong line is noticed at the time, rather than in a stock report weeks later.",
                ),
                BranchField.Toggle(
                    "block_negative_stock_sale", "Block Negative Stock Sale?",
                    description = "Refuses the invoice outright instead of asking, and nobody can override it. For a branch that only ever sells what it has already entered -- turn it off where goods are sold before the supplier's bill arrives, or the sale cannot be made at all.",
                ),
                BranchField.Section("Pricing"),
                BranchField.Toggle(
                    "block_below_cost_sale", "Block Sales Below Purchase Price?",
                    description = "On, the tiles sales invoice refuses a line whose rate is below the purchase price listed in the product search. Off, a loss sale is written like any other line -- for a clearance, or stock the market has moved under.",
                ),
            ),
        ),
        // The web's full Customer Setup: every switch that shapes the customer
        // form, in the web's own order. The "Need …" switches all do the same
        // thing — each puts its field on the Add and Edit Customer forms.
        //
        // ⚠️ Keys must match BranchController's meta keys EXACTLY: the server
        // reads `need_customer_mother_name`, `need_customer_contact_person`
        // and `have_customer_nominee` — the shorter names this form once used
        // were dead keys the server silently ignored.
        BranchStep(
            title = "Forms Setup",
            summary = "Which existing form each invoice category opens.",
            fields = listOf(
                BranchField.Section("Invoice Forms"),
                BranchField.Choice(
                    "invoice_variant_purchase", "Purchase Invoice",
                    BranchOptions.INVOICE_VARIANT_PURCHASE,
                    description = "Which purchase invoice form this branch opens.",
                ),
                BranchField.Choice(
                    "invoice_variant_sales", "Sales Invoice",
                    BranchOptions.INVOICE_VARIANT_SALES,
                    description = "Which sales invoice form this branch opens.",
                ),
                BranchField.Choice(
                    "invoice_variant_purchase_return", "Purchase Return",
                    BranchOptions.INVOICE_VARIANT_PURCHASE_RETURN,
                    description = "Which purchase return form this branch opens.",
                ),
                BranchField.Choice(
                    "invoice_variant_sales_return", "Sales Return",
                    BranchOptions.INVOICE_VARIANT_SALES_RETURN,
                    description = "Which sales return form this branch opens.",
                ),
                BranchField.Choice(
                    "invoice_variant_combined", "Combined Invoice",
                    BranchOptions.INVOICE_VARIANT_COMBINED,
                    description = "Which combined invoice form this branch opens.",
                ),
                BranchField.Section("Received Forms"),
                BranchField.Choice(
                    "received_entry_mode", "Received Mode",
                    BranchOptions.RECEIVED_ENTRY_MODE,
                    description = "Automatic offers both ways; Received Entry Form uses the one unified screen; Separate Cash & Bank Forms uses the two beside it.",
                ),
                BranchField.Choice(
                    "form_variant_cash_received", "Cash Received",
                    BranchOptions.FORM_VARIANT_CASH_RECEIVED,
                    description = "Which cash received form this branch opens.",
                ),
                BranchField.Choice(
                    "form_variant_bank_received", "Bank Received",
                    BranchOptions.FORM_VARIANT_BANK_RECEIVED,
                    description = "Which bank received form this branch opens.",
                ),
                BranchField.Section("Payment Forms"),
                BranchField.Choice(
                    "payment_entry_mode", "Payment Mode",
                    BranchOptions.PAYMENT_ENTRY_MODE,
                    description = "Automatic offers both ways; Payment Entry Form uses the one unified screen; Separate Cash & Bank Forms uses the two beside it.",
                ),
                BranchField.Choice(
                    "form_variant_cash_payment", "Cash Payment",
                    BranchOptions.FORM_VARIANT_CASH_PAYMENT,
                    description = "Which cash payment form this branch opens.",
                ),
                BranchField.Choice(
                    "form_variant_bank_payment", "Bank Payment",
                    BranchOptions.FORM_VARIANT_BANK_PAYMENT,
                    description = "Which bank payment form this branch opens.",
                ),
            ),
        ),
        BranchStep(
            title = "Customer Setup",
            summary = "Customer and supplier related options for this branch.",
            fields = listOf(
                BranchField.Section("Customer"),
                BranchField.Toggle(
                    "have_customer_sl", "Use Customer Serial?",
                    description = "Gives every customer a serial number of its own on the customer form.",
                ),
                BranchField.Toggle(
                    "need_customer_area", "Need Customer Area?",
                    description = "Adds the area field to the customer form, so customers can be grouped by locality.",
                ),
                BranchField.Toggle(
                    "need_customer_handle_by_employee", "Customer Handle By Employee?",
                    description = "Asks which member of your staff looks after each customer: a picker on the Add and Edit Customer forms, and a filter and an Employee column on List Customers. The list of names is your HRMS employee list for this branch.",
                ),
                BranchField.Toggle(
                    "share_customer_with_other_branch", "Customer Share with Other branch?",
                    description = "Customers entered anywhere in the company can be picked here. Off, this branch sees only its own.",
                ),
                BranchField.Toggle(
                    "need_relation_info", "Need Relation's Information?",
                    description = "Adds the father's/husband's name and relation fields to the customer form.",
                ),
                BranchField.Toggle(
                    "need_customer_mother_name", "Need Customer Mother's Name?",
                    description = "Adds the mother's name field to the customer form.",
                ),
                BranchField.Toggle(
                    "need_customer_sex", "Need Customer Sex?",
                    description = "Adds the sex field, which also decides which salutation a letter uses for the customer.",
                ),
                BranchField.Toggle(
                    "need_customer_contact_person", "Need Customer Contact Person?",
                    description = "Adds a contact person and their number, for customers reached through someone else.",
                ),
                BranchField.Toggle(
                    "need_customer_date_of_birth", "Need Customer Date of Birth?",
                    description = "Adds the date of birth field to the customer form.",
                ),
                BranchField.Toggle(
                    "need_customer_occupation", "Need Customer Occupation?",
                    description = "Adds the occupation field to the customer form.",
                ),
                BranchField.Toggle(
                    "need_customer_permanent_address", "Need Customer Permanent Address?",
                    description = "Adds a permanent address alongside the present one, as deeds and letters usually want both.",
                ),
                BranchField.Toggle(
                    "need_customer_photo", "Need Customer Photo?",
                    description = "Adds the photo upload to the customer form.",
                ),
                BranchField.Toggle(
                    "need_customer_national_id", "Need Customer National ID?",
                    description = "Adds the national ID field to the customer form.",
                ),
                BranchField.Toggle(
                    "use_bangla", "Use Bangla?",
                    description = "Adds Bangla name fields beside the English ones, for papers that have to carry both.",
                ),
                BranchField.Toggle(
                    "due_list_with_address", "Report Due List with Address?",
                    description = "Prints each party's address and mobile beside the name on the Due List, so the sheet can be worked from in the field.",
                ),
                BranchField.Toggle(
                    "due_list_show_area", "Area Show in Due List?",
                    description = "Shows the Area Code column on the Due List, on screen and on paper.",
                ),
                // A pattern, not a flag (web dc17c5a): display only — what is
                // stored, dialled and texted stays the digits as typed.
                BranchField.Text(
                    "mobile_number_format", "Mobile Number Format",
                    description = "Groups every customer mobile number on screen. Write # for a digit; anything else is printed as it stands — #####-###### shows 01973-190490. Leave empty to show numbers exactly as entered.",
                ),
                BranchField.Section("Transaction Report"),
                BranchField.Text(
                    "default_report_days", "Show Default Report Days", KeyboardType.Number,
                    description = "How far back the transaction button opens on List Customers: the last this many days, up to the branch's transaction date. The range can be changed again inside the report.",
                ),
                BranchField.Section("Nominee & Guarantor"),
                BranchField.Toggle(
                    "have_customer_nominee", "Use Customer Nominee?",
                    description = "Opens the nominee section on the customer form — who inherits the customer's claim.",
                ),
                BranchField.Toggle(
                    "need_nominee_photo", "Need Nominee Photo?",
                    description = "Asks for the nominee's photograph as well as their particulars.",
                ),
                BranchField.Toggle(
                    "have_is_guaranter", "Use Guarantor?",
                    description = "Opens the guarantor section on the customer form — who stands behind the customer's dues.",
                ),
            ),
        ),
        // The web's 2026-08-03 split: order and stock settings on a step of
        // their own, out of Real Estate Setup and Feature Controls.
        BranchStep(
            title = "Product Setup",
            summary = "How products are ordered and priced in this branch.",
            fields = listOf(
                BranchField.Section("Order"),
                BranchField.Toggle(
                    "multi_product_order", "Multi Product Order?",
                    description = "On: one order can carry several products. Off: the original single-product order form.",
                ),
                BranchField.Section("Stock"),
                BranchField.Toggle(
                    "report_zero_bal", "Stock with zero",
                    description = "Keeps items with no balance on the stock report, so what has run out is still visible.",
                ),
                BranchField.Toggle(
                    "need_product_group", "Need Product Group?",
                    description = "Adds a Product Group dropdown above Category on the Add / Edit Product form, for a second grouping level.",
                ),
                BranchField.Toggle(
                    "need_package", "Need Package?",
                    description = "Adds a Pack Size dropdown to the Add / Edit Product form.",
                ),
                BranchField.Toggle(
                    "need_code", "Need Code?",
                    description = "Adds a Product Code box to the Add / Edit Product form — a code of your own, unique within the company.",
                ),
                // Web f6f7ff4f.
                BranchField.Toggle(
                    "product_list_inline_edit", "Editable Measurement on Product List?",
                    description = "Product List draws Measurement, Measurement Unit, Package Size and Package Type as columns, each saving as soon as its box is left. Off, the list does not show them.",
                ),
                BranchField.Toggle(
                    "stock_report_type", "Stock: Brand → Category → Item",
                    description = "Groups the stock report by brand, then category, then item, instead of listing items straight.",
                ),
                BranchField.Toggle(
                    "warranty_controll", "Warranty control",
                    description = "Products carry a warranty period, asked for when the product is set up and tracked from the sale.",
                ),
                BranchField.Toggle(
                    "share_product_with_other_branch", "Product share",
                    description = "Products entered anywhere in the company can be picked here. Off, this branch sees only its own.",
                ),
                // Web 4244e4d1: only user 1 may turn it on.
                BranchField.Toggle(
                    "delete_with_opening_invoice", "Delete With Opening Invoice?",
                    description = "Product List's second delete button removes a product together with the one old opening invoice that brought it in. Off, only the plain delete is shown. Only user 1 can change this.",
                    ownerOnly = true,
                ),
                BranchField.Text(
                    "delete_with_opening_invoice_date", "Opening Invoice Cutoff Date (YYYY-MM-DD)",
                    description = "Only an invoice dated before this day can be deleted with its product. Set it before switching the button on.",
                    visibleWhen = "delete_with_opening_invoice",
                    ownerOnly = true,
                ),
            ),
        ),
        // The web's own step: what the customer/supplier and product search
        // boxes show under each name. Two boxes, one step — they are the same
        // kind of setting, not the same answer.
        BranchStep(
            title = "Dropdown",
            summary = "Which details the customer, supplier and product search boxes show.",
            fields = listOf(
                BranchField.Section("Customer / Supplier Dropdown"),
                BranchField.Choice(
                    "party_ddl_lines", "Customer / Supplier Dropdown Type", BranchOptions.DDL_LINES,
                    description = "How many lines each party takes in the search box. Single Line has room for one or two of the details below; Multiple Line for all of them.",
                ),
                BranchField.Toggle(
                    "party_ddl_show_code", "Show Party Code?",
                    description = "Lists the party's own code beside the name — what tells two parties of the same name apart.",
                ),
                BranchField.Toggle(
                    "party_ddl_show_mobile", "Show Party Mobile?",
                    description = "Lists the party's mobile number under the name.",
                ),
                BranchField.Toggle(
                    "party_ddl_show_address", "Show Party Address?",
                    description = "Lists the party's address under the name.",
                ),
                BranchField.Toggle(
                    "party_ddl_show_father", "Show Father's Name?",
                    description = "Lists the father's name the party was filed under, which the counter often recognises before the party's own name.",
                ),
                BranchField.Section("Product Dropdown"),
                BranchField.Choice(
                    "product_ddl_lines", "Product Dropdown Type", BranchOptions.DDL_LINES,
                    description = "How many lines each product takes. Multiple Line is what the box has always done.",
                ),
                BranchField.Toggle(
                    "product_ddl_show_category", "Show Product Category?",
                    description = "Lists the category under each product's name in the search box.",
                ),
                BranchField.Toggle(
                    "product_ddl_show_brand", "Show Product Brand?",
                    description = "Lists the brand under each product's name. A product with no brand shows none.",
                ),
                BranchField.Toggle(
                    "product_ddl_show_group", "Show Product Group?",
                    description = "Lists the group under each product's name, for a branch that files its products in groups.",
                ),
                BranchField.Toggle(
                    "product_ddl_show_name", "Show Product Name?",
                    description = "The name is the line a product is picked by. Off, only the details under it remain.",
                ),
                BranchField.Toggle(
                    "product_ddl_show_purchase_price", "Show Purchase Price?",
                    description = "Lists what the product cost. Still hidden from a user who may not see purchase prices.",
                ),
                BranchField.Toggle(
                    "product_ddl_show_sales_price", "Show Sales Price?",
                    description = "Lists the price the product sells at.",
                ),
                BranchField.Toggle(
                    "product_ddl_show_unit", "Show Unit?",
                    description = "Lists the unit the product is kept in, such as Kg or Pcs.",
                ),
                BranchField.Toggle(
                    "product_ddl_show_balance", "Show Balance?",
                    description = "Lists what is left in stock on this branch. The only switch here that makes the product search work harder, so it is off by default.",
                ),
            ),
        ),
        BranchStep(
            title = "Real Estate Setup",
            summary = "The allotment letter's payment schedule and references.",
            fields = listOf(
                BranchField.Section("Accounting"),
                BranchField.Toggle(
                    "re_sale_to_advance", "Unit Sale to Advance?",
                    description = "On, a new unit sale credits Advance against Unit Sale (a liability) instead of Sales, so the price becomes income only at handover. Sales already saved keep the head they were saved with. Off is the historical behaviour: the sale is income on the day it is made.",
                ),
                BranchField.Toggle(
                    "re_cost_to_wip", "Construction Cost to WIP?",
                    description = "On, every Project Purchase, Project Expense and Project Labour voucher saved from now on also moves its project cost to Construction WIP (an asset), so building costs wait on the Balance Sheet until handover instead of reducing profit. The cost lines and project cost reports stay as they are. Vouchers saved earlier move only when they are edited and saved again.",
                ),
                BranchField.Section("Allotment Letter"),
                BranchField.Choice(
                    "down_payment_base",
                    "Down Payment Calculated On",
                    BranchOptions.DOWN_PAYMENT_BASE,
                ),
                BranchField.Text("down_payment_percent", "Down Payment (%)", KeyboardType.Number),
                BranchField.Text(
                    "delay_charge_percent",
                    "Delay Charge (% per annum)",
                    KeyboardType.Number,
                ),
                // Whether the reference reaches the paper at all (api c6eb9f43).
                // A branch that predates the switch reads back on — which is
                // what its letters have always done.
                BranchField.Toggle(
                    "print_letter_ref", "Print Letter Reference?",
                    description = "The allotment letter carries its Ref No line. Off, the letter prints without one, for an office that writes its own number on the sheet.",
                ),
                // What the letter's reference number starts with (year + sale
                // serial are appended, e.g. BST/ALLOT/2026/036).
                BranchField.Text("letter_ref_prefix", "Letter Reference Prefix (e.g. BST/ALLOT)"),
                // The date the branch's letters carry, yyyy-MM-dd; blank offers
                // the day the letter is issued.
                BranchField.Text("letter_ref_date", "Letter Reference Date (yyyy-MM-dd)"),
            ),
        ),
        // The hotel step, carried over from the web's AddBranch form. Only a
        // branch that is a hotel uses it; every other branch can leave it alone.
        BranchStep(
            title = "Hotel Setup",
            summary = "When the day turns over at this property, for a branch that is a hotel.",
            fields = listOf(
                BranchField.Section("Check-in and check-out"),
                BranchField.Text(
                    "hotel_check_out_time", "Check-out time",
                    description = "When the room has to be given up. Noon almost everywhere. It must come before check-in on the same day, or the same room would be let to two parties on every turnover day.",
                ),
                BranchField.Text(
                    "hotel_check_in_time", "Check-in time",
                    description = "When the next guest may take the room. Two hours later leaves housekeeping a window.",
                ),
                BranchField.Section("How long a room is held"),
                BranchField.Text(
                    "hotel_hold_hours", "Hold lasts (hours)", KeyboardType.Number,
                    description = "How long an unconfirmed booking keeps a room off the market when the desk names no date of its own. 24 hours is one day; 168 is a week.",
                ),
                BranchField.Text(
                    "hotel_hold_max_hours", "Longest hold (hours)", KeyboardType.Number,
                    description = "The most the desk may ask for. Too long and rooms are turned away for guests who are not coming; too short and an enquiry that rang back finds the room sold.",
                ),
                BranchField.Section("VAT Setup"),
                BranchField.Choice(
                    "hotel_vat_mode", "VAT Setup", BranchOptions.HOTEL_VAT_MODE,
                    description = "What a rate means, not what the tax is. Excluding: the rate is the room alone and VAT and service charge come on top (a 3,000 room bills 3,622.50). Including: the rate is the whole price and the parts are worked back out of it (3,000 exactly). Nothing already on file is converted, so a property that means to keep collecting the same money must raise its rate card first.",
                ),
                BranchField.Section("Due Setup"),
                BranchField.Choice(
                    "hotel_due_mode", "Due Setup", BranchOptions.HOTEL_DUE_MODE,
                    description = "Customer-wise: a balance at check-out must be taken or billed to a party. Bill-wise: with the Check-out With Due permission a guest may leave owing, and the balance stays on the booking until it is collected, billed or written off.",
                ),
                BranchField.Section("Income Setup"),
                BranchField.Choice(
                    "hotel_income_mode", "Income Setup", BranchOptions.HOTEL_INCOME_MODE,
                    description = "At Bill: income and VAT post when the bill is made, and advance and settlement money go to the advance head. At Settlement: the bill posts with the settlement, so the money goes to income and VAT — it needs a Guest Receivable head. Changing this affects new bills only.",
                ),
                BranchField.Section("What the guest signs"),
                BranchField.Text(
                    "hotel_registration_terms", "Registration card terms", multiline = true,
                    description = "Printed under every guest's registration card, above the two signature lines. The property's own words, kept as typed.",
                ),
            ),
        ),
        BranchStep(
            title = "Feature Controls",
            summary = "Operational controls, sharing options, and SMS preferences.",
            fields = listOf(
                BranchField.Toggle(
                    "have_warehouse", "Multiple Warehouse?",
                    description = "Vouchers say which warehouse stock moved in or out of. Off, everything sits in one.",
                ),
                BranchField.Toggle(
                    "is_opening", "Opening ongoing?",
                    description = "The branch is still entering its opening figures, so products and parties can take an opening balance. Switch off once the books are settled.",
                ),
                BranchField.Toggle(
                    "day_close_reminder", "Day Close reminder",
                    description = "After midnight, a strip at the top says the day has not been closed yet.",
                ),
                BranchField.Toggle(
                    "day_close_auto", "Automatic day close",
                    description = "Just after midnight the transaction date moves to today by itself. The Day Close button still works.",
                ),
                // Clear Opening / Clear Transactions sit here, beside the
                // opening switches, as on the web.
                BranchField.ClearActions,
                // Answers only to "Opening ongoing?" (web): a branch that has
                // stopped taking openings has nothing to correct.
                BranchField.Toggle(
                    "multiple_opening_allow", "Multiple opening allow?",
                    visibleWhen = "is_opening",
                ),
                BranchField.Toggle(
                    "cash_payment_discount", "Cash Payment Discount?",
                    description = "Real-estate Cash Payment shows the party's Previous Balance and a Discount field. Off, the screen keeps its Voucher Note.",
                ),
                BranchField.Toggle(
                    "daily_book_show_bank_balance", "Show Closing Bank Balance?",
                    description = "Shows the Closing Bank Balance table on the Daily Account Book, on screen and on paper.",
                ),
                BranchField.Toggle(
                    "daily_book_show_mobile_balance", "Show Mobile Bank Balance?",
                    description = "Shows the Mobile Bank Balance table on the Daily Account Book, on screen and on paper.",
                ),
                BranchField.Toggle(
                    "need_demo_tutorial", "Need Demo Tutorial?",
                    description = "Offers the guided walkthrough to users of this branch. Turn off once the staff know their way around.",
                ),
                BranchField.Toggle(
                    "show_voucher_image", "Show Voucher Image?",
                    description = "Shows the image attached to a voucher in the Cash Book, Sales Ledger and Purchase Ledger.",
                ),
                BranchField.Section(
                    "Date & Number Format",
                    description = "How every date and every amount in this branch reads, on screen and on print.",
                ),
                BranchField.Choice(
                    "date_format", "Show dates as", BranchOptions.DATE_FORMAT,
                    description = "The example beside each choice is today's date. Saved with Update.",
                ),
                BranchField.Text(
                    "decimal_places", "Decimal Places", KeyboardType.Number,
                    description = "How many digits after the point every amount is shown with. 0 rounds to whole Taka.",
                ),
                BranchField.Choice(
                    "rounding_mode", "Rounding", BranchOptions.ROUNDING_MODE,
                    description = "How an invoice total, discount and payment with more digits than Decimal Places is rounded. Saved with Update.",
                ),
                // Payroll: only for a branch that exists (the web's formData.id).
                BranchField.Section(
                    "Payroll",
                    description = "How Salary Generate works out this branch's salaries.",
                    editOnly = true,
                ),
                BranchField.SalaryEngine,
                BranchField.Toggle(
                    "wage_split_enabled", "Split Gross Salary?",
                    description = "On, an employee's salary takes one gross wage and splits it: the fixed allowances come off, Basic is the rest divided by the divisor, House Rent is a share of Basic. Saved with Update.",
                    editOnly = true,
                ),
                BranchField.Toggle(
                    "overtime_with_salary", "Overtime with Monthly Salary?",
                    description = "On, overtime is paid on the monthly salary sheet as its own column and the separate Overtime Salary sheet is closed for this branch. Off, overtime keeps its own sheet. Works only with Salary from Pay Heads. Saved with Update.",
                    editOnly = true,
                ),
                BranchField.Text("wage_split_food", "Food Allowance", KeyboardType.Number, visibleWhen = "wage_split_enabled", editOnly = true),
                BranchField.Text("wage_split_medical", "Medical Allowance", KeyboardType.Number, visibleWhen = "wage_split_enabled", editOnly = true),
                BranchField.Text("wage_split_transport", "Transport Allowance", KeyboardType.Number, visibleWhen = "wage_split_enabled", editOnly = true),
                BranchField.Text(
                    "wage_split_divisor", "Basic Divisor", KeyboardType.Decimal,
                    description = "Basic = (Gross - allowances) / this",
                    visibleWhen = "wage_split_enabled", editOnly = true,
                ),
                BranchField.Text("wage_split_house_rent_percent", "House Rent % of Basic", KeyboardType.Number, visibleWhen = "wage_split_enabled", editOnly = true),
                BranchField.Section(
                    "SMS Services",
                    description = "Which events text the party, and who they go to. What each message says is set on the SMS Template screen, not here.",
                ),
                BranchField.Toggle(
                    "sms_service", "SMS Service",
                    description = "The master switch for this branch. Off, none of the messages below go out however they are set.",
                    ownerOnly = true,
                ),
                BranchField.Note("SMS Service is not active for this branch.", hiddenWhen = "sms_service"),
                // Money first, both directions, then the two invoice ones
                // (web f7cc020): Received and Payment are the same question
                // asked of cash in and cash out, so they read as a pair;
                // Sales and Purchase likewise.
                BranchField.Toggle(
                    "received_sms", "Received SMS",
                    description = "Texts the party when money received from them is posted.",
                    visibleWhen = "sms_service",
                ),
                BranchField.Toggle(
                    "payment_sms", "Payment SMS",
                    description = "Texts the party when money paid to them is posted.",
                    visibleWhen = "sms_service",
                ),
                BranchField.Toggle(
                    "sales_sms", "Sales SMS",
                    description = "Texts the customer when a sale is invoiced to them.",
                    visibleWhen = "sms_service",
                ),
                BranchField.Toggle(
                    "purchase_sms", "Purchase SMS",
                    description = "Texts the supplier when a purchase is posted against them.",
                    visibleWhen = "sms_service",
                ),
                BranchField.Toggle(
                    "booking_sms", "Hotel Booking SMS",
                    description = "Texts the booker the booking-confirmed message the moment a hotel booking is saved.",
                    visibleWhen = "sms_service",
                ),
            ),
        ),
        // Each switch opens one menu group (web branchModules.ts). Off, the
        // group leaves the web's menu -- on top of the role, never instead.
        BranchStep(
            title = "Modules",
            summary = "Which modules this branch uses. A module that is off leaves the menu, even for a role that has its permissions.",
            adminOnly = true,
            fields = listOf(
                BranchField.Toggle(
                    "invoice_module", "Invoice Module?",
                    description = "Shows the Invoice menu: purchase, sales, their returns, delivery, labour invoice and the combined invoice.",
                ),
                BranchField.Toggle(
                    "import_module", "Import Module?",
                    description = "Shows the Import menu: import files from PI and LC to clearing, with landed cost.",
                ),
                BranchField.Toggle(
                    "manufactur_control", "Production Module?",
                    description = "Opens the production side, so an item can be built from other items instead of only bought and sold.",
                ),
                BranchField.Toggle(
                    "branch_transfer_module", "Branch Transfer Module?",
                    description = "Shows the Branch Transfer menu: transfer, receive and their reports, with Product Out and Product In.",
                ),
                BranchField.Toggle(
                    "labour_module", "Labour Items Module?",
                    description = "Shows the Labour Items menu: the labour categories and items a labour bill is made from.",
                ),
                BranchField.Toggle(
                    "hrm_module", "HRM Module?",
                    description = "Shows the HRM menu: employees, attendance, leave, salary and bonus.",
                ),
                BranchField.Toggle(
                    "product_tracking", "Product Tracking Module?",
                    description = "Shows the Product Tracking menu, and Cash Received and Payment ask which product the money was for.",
                ),
                BranchField.Toggle(
                    "company_scheme", "Company Scheme Module?",
                    description = "Shows the Company Scheme menu, and Invoice -> Sales opens the Company Scheme sale form on an electronics branch: the brand pays the balance later, tracked IMEI by IMEI.",
                ),
                BranchField.Toggle(
                    "quotation_module", "Quotation Module?",
                    description = "Shows the Quotation menu: price quotes for customers and prospects, their revisions, and turning an accepted quote into a sales invoice.",
                ),
                BranchField.Toggle(
                    "lpg_business_module", "LPG Business Module?",
                    description = "Shows the LPG Business menu: cylinder setup and prices, LPG sale and refill purchase, empties received and returned, cylinders owed by customers and the company, and the LPG reports.",
                ),
                // Web 925d186e / b9897fc0: the menus are web-only for now; the switch is shared.
                BranchField.Toggle(
                    "halkhata_module", "Digital Halkhata Module?",
                    description = "Shows the Halkhata menu: invite parties who owe money to your halkhata by SMS or WhatsApp, with their dues, and see who paid in the collection window.",
                ),
                BranchField.Toggle(
                    "zakat_module", "Zakat Calculation Module?",
                    description = "Shows the Zakat menu: the business's zakatable wealth from the balance sheet's cash, bank, stock, receivables and debts, the nisab, and the 2.5% zakat.",
                ),
                BranchField.Toggle(
                    "somity_module", "Somity / Area Module?",
                    description = "Shows the four Somity / Area tabs under Customers: Area Information, Area-wise Balance, Somity-wise Collection and Collection Date.",
                ),
                BranchField.Toggle(
                    "requisition_module", "Requisition Module?",
                    description = "Shows the Requisition menu: the requisition list, new requisition and price comparison.",
                ),
                BranchField.Toggle(
                    "asset_module", "Assets Module?",
                    description = "Shows the Assets menu: asset categories and items.",
                ),
                BranchField.Toggle(
                    "help_module", "Help Module?",
                    description = "Shows the Help menu: the user manual of every screen.",
                ),
                BranchField.Toggle(
                    "old_software_module", "Old Software Module?",
                    description = "Shows the Old Software menu: the records and accounts brought over from the old ERP.",
                ),
                BranchField.Toggle(
                    "reseller_dashboard_module", "Reseller Dashboard Module?",
                    description = "Shows the Reseller Dashboard menu: a reseller's own clients, payments and commission.",
                ),
                BranchField.Toggle(
                    "business_insights_module", "Business Insights Module?",
                    description = "Shows the Business Insights page under Dashboard: graphs of sales, profit, cash, dues and stock.",
                ),
                BranchField.Text(
                    "company_scheme_due_days", "Scheme Due Days", KeyboardType.Number,
                    description = "Days after the sale the brand is due to pay. The scheme sale form offers this as its due date; it can still be changed there.",
                    visibleWhen = "company_scheme",
                ),
                BranchField.Choice(
                    "company_scheme_due_weekday", "Scheme Due Weekday", BranchOptions.SCHEME_DUE_WEEKDAY,
                    description = "When the brand pays on a fixed day of the week, the due date becomes the first such day after the sale, and the days above are not used.",
                    visibleWhen = "company_scheme",
                ),
            ),
        ),
        BranchStep(
            title = "Attendance",
            summary = "Face terminals: whether their punches are approved as they land, and how long the raw punch log is kept.",
            fields = emptyList(),
            anyOf = listOf("hrm.attendance.device.manage"),
        ),
        // The platform operator's own step. The settings sit on the branch that
        // runs the platform; set on a customer's branch nothing reads them.
        BranchStep(
            title = "SaaS Setup",
            summary = "Platform settings. Only this account sees them.",
            adminOnly = true,
            fields = listOf(
                BranchField.Toggle(
                    "registration_alert", "Notify on registration?",
                    description = "Puts a notice in this branch's bell, on the web and in the app. Costs nothing and cannot fail.",
                ),
                BranchField.Toggle(
                    "registration_alert_sms", "Also send SMS?",
                    description = "Reaches you without opening anything, and is charged per message.",
                ),
                BranchField.Text(
                    "registration_alert_mobile", "Alert Mobile Number(s)", KeyboardType.Phone,
                    description = "Separate several with commas. Left empty, no SMS is sent however the switch is set.",
                ),
                // Web AddBranch.tsx:4432-4460.
                BranchField.Toggle(
                    "self_signup_enabled", "Open new registration?",
                    description = "On by default. On: the Register page asks for a mobile number and password, sends one code, then the company form. Off (switched off here): the old long form runs, and nobody new can come in through Google.",
                ),
                BranchField.Text(
                    "google_client_id", "Google Client ID",
                    description = "From Google Cloud Console (type: Web application). Left empty, the Continue with Google button is not shown.",
                ),
            ),
        ),
    )

    /**
     * The wizard for one user: steps whose permissions they hold. Built rather
     * than fixed, so the numbering and the "of N" count stay right for everyone
     * who does not see the extra step.
     */
    fun stepsFor(
        permissions: List<com.example.cashbookbd.session.Permission>?,
        isAdministrator: Boolean = false,
    ): List<BranchStep> =
        steps.filter { step ->
            (!step.adminOnly || isAdministrator) &&
                (step.anyOf.isEmpty() ||
                    com.example.cashbookbd.session.Permissions.hasAny(permissions, step.anyOf))
        }

    /** business_type: 9 Real Estate; 10 Hotel & Motel, 11 Resort, 13 Hotel / Motel. */
    private val HOTEL_TYPES = setOf(10, 11, 13)

    /**
     * Real Estate Setup only for a Real Estate branch, Hotel Setup only for a
     * hotel, motel or resort -- by the type chosen on Basic Info, so the list
     * changes the moment the type does. An administrator keeps both (web, 4 Dec 2026).
     */
    fun forBusinessType(steps: List<BranchStep>, businessTypeId: String?, isAdministrator: Boolean): List<BranchStep> {
        if (isAdministrator) return steps
        val type = businessTypeId?.trim()?.toDoubleOrNull()?.toInt()
        return steps.filter { step ->
            when (step.title) {
                "Real Estate Setup" -> type == 9
                "Hotel Setup" -> type in HOTEL_TYPES
                else -> true
            }
        }
    }

    /** Keys the server rejects as blank — the create/update validation rules. */
    val requiredKeys: List<String> = listOf(
        "name", "branch_types_id", "business_type_id",
        "address", "phone", "contact_person",
        "pad_heading_print", "print_size",
    )

    /** Every toggle, so a create can post the full set rather than only the on ones. */
    val toggleKeys: List<String> =
        steps.flatMap { it.fields }.filterIsInstance<BranchField.Toggle>().map { it.key }

    // The web's DataConstant lists, repeated so the two forms offer the same choices.

    val statusOptions = listOf(
        SelectorOption(id = "1", label = "Active"),
        SelectorOption(id = "0", label = "Inactive"),
    )

    val padHeadingOptions = listOf(
        SelectorOption(id = "1", label = "Branch Pad Heading"),
        SelectorOption(id = "2", label = "Company Pad Heading"),
        SelectorOption(id = "3", label = "Custom Image Pad"),
    )

    val printSizeOptions = listOf(
        SelectorOption(id = "1", label = "Normal Printer"),
        SelectorOption(id = "2", label = "POS Printer"),
    )

    val moneyFormatOptions = listOf(
        SelectorOption(id = "1", label = "Taka … Only"),
        SelectorOption(id = "2", label = "… Taka Only"),
        SelectorOption(id = "3", label = "Only … Taka"),
        SelectorOption(id = "4", label = "Only Taka …"),
    )

    val padPrintModeOptions = listOf(
        SelectorOption(id = "software", label = "Software Generated Pad Head"),
        SelectorOption(id = "preprinted", label = "Pre-printed Pad (leave blank space)"),
    )

    val downPaymentBaseOptions = listOf(
        SelectorOption(id = "total", label = "Total Property Value"),
        SelectorOption(id = "net_payable", label = "Net Payable Balance after Booking Money"),
    )

    val ddlLineOptions = listOf(
        SelectorOption(id = "multiple", label = "Multiple Line"),
        SelectorOption(id = "single", label = "Single Line"),
    )

    val hotelVatModeOptions = listOf(
        SelectorOption(id = "exclusive", label = "VAT Excluding"),
        SelectorOption(id = "inclusive", label = "VAT Including"),
    )

    val hotelDueModeOptions = listOf(
        SelectorOption(id = "customer", label = "Customer-wise due"),
        SelectorOption(id = "bill", label = "Bill-wise due"),
    )

    val hotelIncomeModeOptions = listOf(
        SelectorOption(id = "bill", label = "Income at Bill"),
        SelectorOption(id = "settlement", label = "Income at Settlement"),
    )

    // The web's FORM_VARIANT_OPTIONS: which existing form each invoice/cash/
    // bank category opens. "Automatic" leaves the choice to the business type,
    // exactly as it behaved before this setting existed.
    val invoiceVariantPurchaseOptions = listOf(
        SelectorOption(id = "", label = "Automatic"),
        SelectorOption(id = "both", label = "Both — choose per invoice"),
        SelectorOption(id = "tiles", label = "Elegant"),
        SelectorOption(id = "electronics", label = "Smart"),
        SelectorOption(id = "construction", label = "Classic"),
        SelectorOption(id = "trading", label = "Essential"),
    )

    val invoiceVariantSalesOptions = listOf(
        SelectorOption(id = "", label = "Automatic"),
        SelectorOption(id = "both", label = "Both — choose per invoice"),
        SelectorOption(id = "tiles", label = "Elegant"),
        SelectorOption(id = "electronics", label = "Smart"),
        SelectorOption(id = "company_scheme", label = "Partner"),
        SelectorOption(id = "trading", label = "Essential"),
        SelectorOption(id = "general", label = "Standard"),
    )

    val invoiceVariantPurchaseReturnOptions = listOf(
        SelectorOption(id = "", label = "Automatic"),
        SelectorOption(id = "tiles", label = "Elegant"),
        SelectorOption(id = "standard", label = "Standard"),
    )

    val invoiceVariantSalesReturnOptions = listOf(
        SelectorOption(id = "", label = "Automatic"),
        SelectorOption(id = "tiles", label = "Elegant"),
        SelectorOption(id = "general", label = "Standard"),
    )

    val invoiceVariantCombinedOptions = listOf(
        SelectorOption(id = "", label = "Automatic"),
        SelectorOption(id = "not_applicable", label = "Not Applicable"),
        SelectorOption(id = "trading", label = "Essential"),
        SelectorOption(id = "tiles", label = "Elegant"),
    )

    val formVariantCashReceivedOptions = listOf(
        SelectorOption(id = "", label = "Automatic"),
        SelectorOption(id = "tiles", label = "Elegant"),
        SelectorOption(id = "trading", label = "Essential"),
        SelectorOption(id = "general", label = "Standard"),
    )

    val formVariantBankReceivedOptions = listOf(
        SelectorOption(id = "", label = "Automatic"),
        SelectorOption(id = "tiles", label = "Elegant"),
        SelectorOption(id = "general", label = "Standard"),
    )

    val receivedEntryModeOptions = listOf(
        SelectorOption(id = "", label = "Automatic"),
        SelectorOption(id = "unified", label = "Received Entry Form"),
        SelectorOption(id = "separate", label = "Separate Cash & Bank Forms"),
    )

    val paymentEntryModeOptions = listOf(
        SelectorOption(id = "", label = "Automatic"),
        SelectorOption(id = "unified", label = "Payment Entry Form"),
        SelectorOption(id = "separate", label = "Separate Cash & Bank Forms"),
    )

    val padLogoPositionOptions = listOf(
        SelectorOption(id = "right", label = "Right Side"),
        SelectorOption(id = "left", label = "Left Side"),
        SelectorOption(id = "top", label = "Top (above the heading)"),
    )

    val roundingModeOptions = listOf(
        SelectorOption(id = "normal", label = "Normal (.5 and above goes up)"),
        SelectorOption(id = "up", label = "Always up"),
        SelectorOption(id = "down", label = "Always down (drop the fraction)"),
    )

    val ledgerDiscountSplitOptions = listOf(
        SelectorOption(id = "", label = "As it is now"),
        SelectorOption(id = "1", label = "Bill whole + discount line"),
    )

    val schemeDueWeekdayOptions = listOf(
        SelectorOption(id = "", label = "No fixed day (use days)"),
        SelectorOption(id = "0", label = "Sunday"),
        SelectorOption(id = "1", label = "Monday"),
        SelectorOption(id = "2", label = "Tuesday"),
        SelectorOption(id = "3", label = "Wednesday"),
        SelectorOption(id = "4", label = "Thursday"),
        SelectorOption(id = "5", label = "Friday"),
        SelectorOption(id = "6", label = "Saturday"),
    )

    const val DEFAULT_DATE_FORMAT = "dd/mm/yyyy"

    /** The web's DATE_FORMATS (appDateCore.ts) → the Java pattern that prints each. */
    private val dateFormats = com.example.cashbookbd.core.DateFormat.BRANCH_PATTERNS

    /** Each choice carries today's date, as the web's, so the owner sees the result. */
    val dateFormatOptions: List<SelectorOption>
        get() {
            val today = java.util.Date()
            return dateFormats.map { (id, pattern) ->
                val example = java.text.SimpleDateFormat(pattern, java.util.Locale.ENGLISH).format(today)
                SelectorOption(id = id, label = "$id — $example" + if (id == DEFAULT_DATE_FORMAT) " (default)" else "")
            }
        }

    /**
     * Switches that read as ON when the branch never saved them, as the web
     * loads them: six of the modules (SettingsController's default) and three
     * settings that describe what the software always did before they existed.
     */
    val onWhenUnset = listOf(
        "branch_transfer_module", "labour_module", "hrm_module",
        "requisition_module", "asset_module", "help_module",
        "reseller_dashboard_module", "invoice_module",
        "ledger_show_product_details", "block_below_cost_sale", "show_sales_reference",
    )
}
