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

    /** Free text. [keyboard] picks the soft-keyboard layout. */
    data class Text(
        override val key: String,
        override val label: String,
        val keyboard: KeyboardType = KeyboardType.Text,
        /** A taller textarea (the letter signature block). */
        val multiline: Boolean = false,
        override val description: String? = null,
        /** Drawn only while this toggle key is on (a setting's own detail). */
        val visibleWhen: String? = null,
        /** Only user 1 — the account owner — sees and posts it. */
        val ownerOnly: Boolean = false,
        /** A local-language (Bangla) box, shown only while the company runs one. */
        val localOnly: Boolean = false,
    ) : BranchField

    /** Pick one from [source]. */
    data class Choice(
        override val key: String,
        override val label: String,
        val source: BranchOptions,
        override val description: String? = null,
    ) : BranchField

    /** An on/off setting, posted as "1"/"0". */
    data class Toggle(
        override val key: String,
        override val label: String,
        override val description: String? = null,
        /** Only user 1 — the account owner — sees it; the API drops it for anyone else. */
        val ownerOnly: Boolean = false,
    ) : BranchField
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
                BranchField.Choice("pad_print_mode", "Pad Head Printing", BranchOptions.PAD_PRINT_MODE),
                BranchField.Text("preprinted_pad_height", "Blank Space at Top (px)", KeyboardType.Number),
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
                    "decimal_places", "Decimal Places", KeyboardType.Number,
                    description = "How many digits after the point every amount is shown with. 0 rounds to whole Taka.",
                ),
                BranchField.Text(
                    "dashboard_top_sales_days", "Dashboard Top Sales Days", KeyboardType.Number,
                    description = "How many days back the dashboard's top-selling list counts. 1 means today alone; left empty it looks back 7 days.",
                ),
                BranchField.Toggle(
                    "show_spelling_of_money", "Show spelling of money in invoice",
                    description = "Prints the invoice total in words beneath the figure.",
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
                BranchField.Toggle(
                    "have_customer_sl", "Use Customer Serial?",
                    description = "Gives every customer a serial number of its own on the customer form.",
                ),
                BranchField.Toggle(
                    "need_customer_area", "Need Customer Area?",
                    description = "Adds the area field to the customer form, so customers can be grouped by locality.",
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
                // A pattern, not a flag (web dc17c5a): display only — what is
                // stored, dialled and texted stays the digits as typed.
                BranchField.Text(
                    "mobile_number_format", "Mobile Number Format",
                    description = "Groups every customer mobile number on screen. Write # for a digit; anything else is printed as it stands — #####-###### shows 01973-190490. Leave empty to show numbers exactly as entered.",
                ),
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
                BranchField.Toggle(
                    "multi_product_order", "Multi Product Order?",
                    description = "On: one order can carry several products. Off: the original single-product order form.",
                ),
                BranchField.Toggle(
                    "report_zero_bal", "Stock with zero",
                    description = "Keeps items with no balance on the stock report, so what has run out is still visible.",
                ),
                BranchField.Toggle(
                    "stock_report_type", "Stock: Brand → Category → Item",
                    description = "Groups the stock report by brand, then category, then item, instead of listing items straight.",
                ),
                // The web's Stock pair (2026-08-18): whether a sale below stock
                // asks first, and whether it is refused outright.
                BranchField.Toggle(
                    "warn_negative_stock_sale", "Warn On Negative Stock Sale?",
                    description = "Asks before an invoice sells more than the branch holds. Goods often arrive before the supplier's bill does, so the sale still goes through once confirmed — this only makes sure a wrong line is noticed at the time, rather than in a stock report weeks later.",
                ),
                BranchField.Toggle(
                    "block_negative_stock_sale", "Block Negative Stock Sale?",
                    description = "Refuses the invoice outright instead of asking, and nobody can override it. For a branch that only ever sells what it has already entered — turn it off where goods are sold before the supplier's bill arrives, or the sale cannot be made at all.",
                ),
                BranchField.Toggle(
                    "warranty_controll", "Warranty control",
                    description = "Products carry a warranty period, asked for when the product is set up and tracked from the sale.",
                ),
                BranchField.Toggle(
                    "share_product_with_other_branch", "Product share",
                    description = "Products entered anywhere in the company can be picked here. Off, this branch sees only its own.",
                ),
                BranchField.Toggle(
                    "product_tracking", "Product Tracking?",
                    description = "Cash Received and Payment ask which product the money was for, and the Product Statement reports on it. Off, those forms stay exactly as they were.",
                ),
                BranchField.Toggle(
                    "need_code", "Need Code?",
                    description = "Adds a Product Code box to the Add / Edit Product form — a code of your own, unique within the company.",
                ),
                BranchField.Toggle(
                    "need_product_group", "Need Product Group?",
                    description = "Adds a Product Group dropdown above Category on the Add / Edit Product form, for a second grouping level.",
                ),
                BranchField.Toggle(
                    "need_package", "Need Package?",
                    description = "Adds a Pack Size dropdown to the Add / Edit Product form.",
                ),
                // Web f6f7ff4f.
                BranchField.Toggle(
                    "product_list_inline_edit", "Editable Measurement on Product List?",
                    description = "Product List draws Measurement, Measurement Unit, Package Size and Package Type as columns, each saving as soon as its box is left. Off, the list does not show them.",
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
                // What the letter's reference number starts with (year + sale
                // serial are appended, e.g. BST/ALLOT/2026/036).
                BranchField.Text("letter_ref_prefix", "Letter Reference Prefix (e.g. BST/ALLOT)"),
                // Whether the reference reaches the paper at all (api c6eb9f43).
                // A branch that predates the switch reads back on — which is
                // what its letters have always done.
                BranchField.Toggle(
                    "print_letter_ref", "Print Letter Reference?",
                    description = "The allotment letter carries its Ref No line. Off, the letter prints without one, for an office that writes its own number on the sheet.",
                ),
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
                BranchField.Text(
                    "hotel_check_out_time", "Check-out time",
                    description = "When the room has to be given up. Noon almost everywhere. It must come before check-in on the same day, or the same room would be let to two parties on every turnover day.",
                ),
                BranchField.Text(
                    "hotel_check_in_time", "Check-in time",
                    description = "When the next guest may take the room. Two hours later leaves housekeeping a window.",
                ),
                BranchField.Text(
                    "hotel_hold_hours", "Hold lasts (hours)", KeyboardType.Number,
                    description = "How long an unconfirmed booking keeps a room off the market when the desk names no date of its own. 24 hours is one day; 168 is a week.",
                ),
                BranchField.Text(
                    "hotel_hold_max_hours", "Longest hold (hours)", KeyboardType.Number,
                    description = "The most the desk may ask for. Too long and rooms are turned away for guests who are not coming; too short and an enquiry that rang back finds the room sold.",
                ),
                BranchField.Choice(
                    "hotel_vat_mode", "VAT Setup", BranchOptions.HOTEL_VAT_MODE,
                    description = "What a rate means, not what the tax is. Excluding: the rate is the room alone and VAT and service charge come on top (a 3,000 room bills 3,622.50). Including: the rate is the whole price and the parts are worked back out of it (3,000 exactly). Nothing already on file is converted, so a property that means to keep collecting the same money must raise its rate card first.",
                ),
                BranchField.Choice(
                    "hotel_due_mode", "Due Setup", BranchOptions.HOTEL_DUE_MODE,
                    description = "Customer-wise: a balance at check-out must be taken or billed to a party. Bill-wise: with the Check-out With Due permission a guest may leave owing, and the balance stays on the booking until it is collected, billed or written off.",
                ),
                BranchField.Choice(
                    "hotel_income_mode", "Income Setup", BranchOptions.HOTEL_INCOME_MODE,
                    description = "At Bill: income and VAT post when the bill is made, and advance and settlement money go to the advance head. At Settlement: the bill posts with the settlement, so the money goes to income and VAT — it needs a Guest Receivable head. Changing this affects new bills only.",
                ),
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
                    "manufactur_control", "Control manufacture",
                    description = "Opens the production side, so an item can be built from other items instead of only bought and sold.",
                ),
                BranchField.Toggle(
                    "have_warehouse", "Multiple warehouse",
                    description = "Vouchers say which warehouse stock moved in or out of. Off, everything sits in one.",
                ),
                BranchField.Toggle(
                    "is_opening", "Opening ongoing",
                    description = "The branch is still entering its opening figures, so products and parties can take an opening balance. Switch off once the books are settled.",
                ),
                BranchField.Toggle(
                    "need_demo_tutorial", "Need demo tutorial",
                    description = "Offers the guided walkthrough to users of this branch. Turn off once the staff know their way around.",
                ),
                BranchField.Toggle(
                    "sms_service", "SMS service",
                    description = "The master switch for this branch. Off, none of the messages below go out however they are set. What each message says is set on the SMS Template screen, not here.",
                    ownerOnly = true,
                ),
                // Money first, both directions, then the two invoice ones
                // (web f7cc020): Received and Payment are the same question
                // asked of cash in and cash out, so they read as a pair;
                // Sales and Purchase likewise.
                BranchField.Toggle(
                    "received_sms", "Received SMS",
                    description = "Texts the party when money received from them is posted.",
                ),
                BranchField.Toggle(
                    "payment_sms", "Payment SMS",
                    description = "Texts the party when money paid to them is posted.",
                ),
                BranchField.Toggle(
                    "sales_sms", "Sales SMS",
                    description = "Texts the customer when a sale is invoiced to them.",
                ),
                BranchField.Toggle(
                    "purchase_sms", "Purchase SMS",
                    description = "Texts the supplier when a purchase is posted against them.",
                ),
                BranchField.Toggle(
                    "booking_sms", "Hotel Booking SMS",
                    description = "Texts the booker the booking-confirmed message the moment a hotel booking is saved.",
                ),
                BranchField.Toggle(
                    "show_voucher_image", "Show Voucher Image?",
                    description = "Shows the image attached to a voucher in the Cash Book, Sales Ledger and Purchase Ledger.",
                ),
            ),
        ),
        BranchStep(
            title = "Face Attendance",
            summary = "Face terminals: whether their punches are approved as they land, and how long the raw punch log is kept.",
            fields = emptyList(),
            anyOf = listOf("hrm.attendance.device.manage"),
        ),
        // The platform operator's own step. The settings sit on the branch that
        // runs the platform; set on a customer's branch nothing reads them.
        BranchStep(
            title = "SaaS Setup",
            summary = "Platform settings. Only this account sees them.",
            anyOf = listOf("registration.alert.manage"),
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
            ),
        ),
    )

    /**
     * The wizard for one user: steps whose permissions they hold. Built rather
     * than fixed, so the numbering and the "of N" count stay right for everyone
     * who does not see the extra step.
     */
    fun stepsFor(permissions: List<com.example.cashbookbd.session.Permission>?): List<BranchStep> =
        steps.filter { step ->
            step.anyOf.isEmpty() ||
                com.example.cashbookbd.session.Permissions.hasAny(permissions, step.anyOf)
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
}
