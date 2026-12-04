package com.example.cashbookbd.core

/**
 * Bangla for the drawer's section names and the sub-menu labels inside each
 * section-home screen.
 *
 * Those labels are declared in code (`DrawerEntry("dashboard", "Dashboard", …)`,
 * `InvoiceItem("sales", "Sales", …)`, `MenuGroups` headings) so there are no
 * string resources behind them; on a Bangla screen they stayed English beside an
 * otherwise Bangla header. This maps the fixed names at draw time only — ids,
 * routes, permissions and the user's saved order are untouched. A label not in
 * the map is drawn exactly as declared.
 */
object NavigationLabels {

    private val BANGLA = mapOf(
        // Drawer destinations.
        "Dashboard" to "ড্যাশবোর্ড",
        "Delivery System" to "ডেলিভারি সিস্টেম",
        "Reseller Dashboard" to "রিসেলার ড্যাশবোর্ড",
        "Transaction" to "লেনদেন",
        "Invoice" to "ইনভয়েস",
        "Branch Transfer" to "শাখা ট্রান্সফার",
        "Reports" to "রিপোর্ট",
        "Home" to "হোম",
        "More" to "আরও",
        "New entry" to "নতুন এন্ট্রি",
        "Closing balance" to "সমাপনী ব্যালেন্স",
        "Closing cash" to "সমাপনী নগদ",
        "Financial Statement" to "আর্থিক বিবরণী",
        "Product Tracking" to "পণ্য ট্র্যাকিং",
        "Company Scheme" to "কোম্পানি স্কিম",
        "Requisition" to "রিকুইজিশন",
        "Production" to "উৎপাদন",
        // Import menu + Help (web locales/bn menuLabel).
        "Import" to "আমদানি",
        "Import Files" to "আমদানি ফাইল",
        "HS Codes" to "HS কোড",
        "Import Settings" to "ইমপোর্ট সেটিংস",
        "Import Register" to "আমদানি রেজিস্টার",
        "Landed Cost Sheet" to "ল্যান্ডেড কস্ট শিট",
        "Supplier Due" to "সাপ্লায়ারের বাকি",
        "LC Status" to "LC অবস্থা",
        "Estimate vs Actual" to "আনুমানিক বনাম প্রকৃত",
        "Product Import History" to "পণ্যের আমদানি ইতিহাস",
        "Supplier Lead Time" to "সাপ্লায়ারের সময়",
        "Help" to "সহায়তা",
        "Real Estate" to "রিয়েল এস্টেট",
        "Hotel" to "হোটেল",
        "Assets" to "সম্পদ",
        "Products" to "পণ্য",
        "Labour Items" to "শ্রম আইটেম",
        "Admin" to "অ্যাডমিন",
        "VR Settings" to "ভাউচার সেটিংস",
        "HRM" to "এইচআরএম",
        "Customers" to "গ্রাহক",
        "Analytics" to "বিশ্লেষণ",
        "Old Software" to "পুরনো সফটওয়্যার",
        "Subscription" to "সাবস্ক্রিপশন",

        // Invoice section headings and entries.
        "Sales" to "বিক্রয়",
        "Purchase" to "ক্রয়",
        "Other" to "অন্যান্য",
        "Sales Import" to "বিক্রয় আমদানি",
        "Purchase Import" to "ক্রয় আমদানি",
        "Sales Return" to "বিক্রয় ফেরত",
        "Purchase Return" to "ক্রয় ফেরত",
        "Delivery" to "ডেলিভারি",
        "Combined Invoice" to "সমন্বিত ইনভয়েস",
        "Labour Invoice" to "শ্রম বিল",
        "Sales Invoice" to "বিক্রয় ইনভয়েস",
        "Purchase Invoice" to "ক্রয় ইনভয়েস",
        "Coming soon" to "শীঘ্রই আসছে",
        "You don't have access to any invoices." to "কোনো ইনভয়েসে আপনার অনুমতি নেই।",

        // Section headings on the other section-home screens (MenuGroups).
        "Cash & Bank" to "নগদ ও ব্যাংক",
        "Ledger & Due" to "খতিয়ান ও বাকি",
        "Purchase & Sales" to "ক্রয় ও বিক্রয়",
        "Stock" to "স্টক",
        "Installment & Somity" to "কিস্তি ও সমিতি",
        "Audit" to "অডিট",
        // Financial Statement headings (web FIN_*_TABS entries) and the web's tab
        // wording for its rows (tabLabel, not the report pages' reportLabel).
        "Profit Analysis" to "লাভ বিশ্লেষণ",
        "Periodic Statements" to "সময়ভিত্তিক বিবরণী",
        "Trial Balance" to "রেওয়ামিল",
        "Final Accounts" to "চূড়ান্ত হিসাব",
        "Trial Balance Group" to "রেওয়ামিল গ্রুপ",
        "Trial Balance Details" to "রেওয়ামিল বিস্তারিত",
        // Reports and VR Settings → Audit rows renamed to the web's tab labels.
        "Cash Book" to "নগদ বই",
        "Datewise Cash Total" to "তারিখ অনুযায়ী নগদ মোট",
        "Ledger Details" to "খতিয়ান বিস্তারিত",
        "Referer" to "রেফারার",
        "Date-wise In/Out" to "তারিখ অনুযায়ী আগমন/বহির্গমন",
        "Cat-wise In/Out" to "ক্যাটাগরি অনুযায়ী আগমন/বহির্গমন",
        "Mismatch" to "অমিল",
        "Audit Trail" to "অডিট ট্রেইল",
        "Cash" to "নগদ",
        "Bank" to "ব্যাংক",
        "Journal & Others" to "জার্নাল ও অন্যান্য",
        "Period End" to "সময়কাল শেষ",
        "Transfer" to "ট্রান্সফার",
        "Transfer Reports" to "ট্রান্সফার রিপোর্ট",
        "Product Out" to "পণ্য বের",
        "Product In" to "পণ্য প্রবেশ",
        "Material" to "উপকরণ",
        "Classification" to "শ্রেণিবিন্যাস",
        "Stock Alerts" to "স্টক সতর্কতা",
        "Daily Control" to "দৈনিক নিয়ন্ত্রণ",
        "Orders" to "অর্ডার",
        "Uploads" to "আপলোড",
        "Company & Branch" to "কোম্পানি ও শাখা",
        "Users" to "ব্যবহারকারী",
        "Roles & Permissions" to "ভূমিকা ও অনুমতি",
        "Company Settings" to "কোম্পানি সেটিংস",
        "Branch Settings" to "শাখা সেটিংস",
        "Settings" to "সেটিংস",
        "Platform" to "প্ল্যাটফর্ম",
        "SMS" to "এসএমএস",
        "Employees" to "কর্মচারী",
        "Attendance" to "হাজিরা",
        "Salary & Bonus" to "বেতন ও বোনাস",
        "Loan" to "ঋণ",
        "Attendance Reports" to "হাজিরা রিপোর্ট",
        // HRM tab-group entries and tabs (web locales/bn).
        "Structure" to "কাঠামো",
        "Attendance Settings" to "হাজিরা সেটিংস",
        "Salary & Bonus Generate" to "বেতন ও বোনাস তৈরি",
        "Salary Reports" to "বেতন রিপোর্ট",
        "Attendance Register" to "হাজিরা খাতা",
        "Daily" to "দৈনিক",
        "Monthly" to "মাসিক",
        "Overtime" to "ওভারটাইম",
        "Employee" to "কর্মচারী",
        "Branch" to "শাখা",
        "Alerts" to "সতর্কতা",
        "Audit History" to "অডিট ইতিহাস",
        "Setup" to "সেটআপ",
        "Project Entry" to "প্রকল্প এন্ট্রি",
        "Floors" to "তলা",
        "Units" to "ইউনিট",
        "Cash Expense" to "নগদ খরচ",
        "Bank Expense" to "ব্যাংক খরচ",
        "Buyer Dues" to "ক্রেতার বাকি",
        "Unit Handover" to "ইউনিট হস্তান্তর",
        "Project Cost" to "প্রকল্প ব্যয়",
        "Categories & Register" to "ক্যাটাগরি ও রেজিস্টার",
        "Project Reports" to "প্রকল্প রিপোর্ট",
        "Bookings" to "বুকিং",
        "Incoming" to "আগত",
        "Outgoing" to "বহির্গামী",
        "Operations" to "পরিচালনা",
        "Reports & Setup" to "রিপোর্ট ও সেটআপ",
        "Parties" to "পক্ষ",
        "Chart of Accounts" to "হিসাব তালিকা",
        "Corrections" to "সংশোধন",

        // Design C: hero figures, the ledger footer and the two-column book.
        "Closing bank" to "সমাপনী ব্যাংক",
        "Balance Receivable" to "প্রাপ্য ব্যালেন্স",
        "Balance Payable" to "প্রদেয় ব্যালেন্স",
        "Range Total" to "সময়কালের মোট",
        "All Banks" to "সব ব্যাংক",
        "Dr Cash" to "ডেবিট নগদ",
        "Dr Bank" to "ডেবিট ব্যাংক",
        "Cr Cash" to "ক্রেডিট নগদ",
        "Cr Bank" to "ক্রেডিট ব্যাংক",
        "Nothing moved in this range." to "এই সময়কালে কোনো লেনদেন হয়নি।",
        "Choose a branch and ledger, pick a date range, then tap Apply." to
            "শাখা ও খতিয়ান বাছুন, তারিখের পরিসীমা দিন, তারপর প্রয়োগ চাপুন।",

        // Pickers: the empty rows under a search box.
        "No ledger found" to "কোনো খতিয়ান পাওয়া যায়নি",
        "No match found" to "কোনো মিল পাওয়া যায়নি",
        "No product found" to "কোনো পণ্য পাওয়া যায়নি",
        "No order found" to "কোনো অর্ডার পাওয়া যায়নি",
        "No labour item found" to "কোনো শ্রম আইটেম পাওয়া যায়নি",
        "No employee found" to "কোনো কর্মচারী পাওয়া যায়নি",
        "No accounts head found" to "কোনো হিসাব খাত পাওয়া যায়নি",

        // The form's bottom bar: its figure label and Save button.
        "Purchase Tk." to "ক্রয় টাকা",
        "Sales Tk." to "বিক্রয় টাকা",
        "Save Combined Invoice" to "সমন্বিত ইনভয়েস সেভ করুন",
        "Update Combined Invoice" to "সমন্বিত ইনভয়েস আপডেট করুন",
        // The shared table misspells this one word; the bar shows it large.
        "Supplier" to "সরবরাহকারী",
        "Select Supplier" to "সরবরাহকারী নির্বাচন করুন",

        // Sign-in and dialogs.
        "Not now" to "এখন নয়",
        "Change server" to "সার্ভার পরিবর্তন",
        "Forgot Password" to "পাসওয়ার্ড ভুলে গেছেন",
        "Send OTP" to "ওটিপি পাঠান",
        "Full Screen" to "ফুল স্ক্রিন",
    )

    private fun lookup(text: String): String? = BANGLA[text] ?: UiDictionary.of(text)

    /** "Loading..." vs "Loading…" — both spellings appear in the source. */
    private fun variant(text: String): String? = when {
        text.contains("...") -> lookup(text.replace("...", "…"))
        text.contains("…") -> lookup(text.replace("…", "..."))
        else -> null
    }

    // Compiled once: [of] runs for every text drawn on a Bangla screen.
    private val SELECT = Regex("^Select\\s+(.+)$")
    private val PICK = Regex("^Pick\\s+(.+)$")
    private val ENTER = Regex("^Enter\\s+(.+)$")
    private val ADD = Regex("^Add\\s+(.+)$")
    private val EDIT = Regex("^Edit\\s+(.+)$")
    private val OPTIONAL = Regex("^(.+)\\s*\\(optional\\)$", RegexOption.IGNORE_CASE)
    private val TYPE_AT_LEAST = Regex("^Type at least (\\d+) characters$")

    /** "Closing bank: 1,200" — a known label, then whatever the screen appended. */
    private val LABEL_VALUE = Regex("^([^:\\n]{2,40}): (.+)$", RegexOption.DOT_MATCHES_ALL)

    private const val CACHE_SIZE = 512

    /**
     * Answers already worked out, misses included (a name or an amount is
     * redrawn on every recomposition and would walk every rule again). Only
     * ever holds Bangla answers; guarded by its own lock.
     */
    private val cache = object : LinkedHashMap<String, String>(CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?) = size > CACHE_SIZE
    }

    fun of(text: String): String {
        if (!LocalDigits.isBangla) return text
        // The local map exists for headings the shared table words differently
        // ("Sales" the menu group vs. the dictionary's own entry); the shipped
        // dictionary covers everything else the web already knows.
        BANGLA[text]?.let { return it }
        synchronized(cache) { cache[text] }?.let { return it }
        val result = translate(text)
        // Nothing is kept until the dictionary is in: an answer worked out
        // without it would stay English for good.
        if (UiDictionary.isLoaded) synchronized(cache) { cache[text] = result }
        return result
    }

    private fun translate(text: String): String {
        UiDictionary.of(text)?.let { return it }

        // The same word-order rules the web translator uses: one glossary noun
        // covers the endless "Select X" / "Enter X" / "Add X" forms.
        SELECT.find(text)?.let { m ->
            lookup(m.groupValues[1])?.let { return "$it নির্বাচন করুন" }
        }
        PICK.find(text)?.let { m ->
            lookup(m.groupValues[1])?.let { return "$it বাছুন" }
        }
        ENTER.find(text)?.let { m ->
            lookup(m.groupValues[1])?.let { return "$it লিখুন" }
        }
        ADD.find(text)?.let { m ->
            lookup(m.groupValues[1])?.let { return "$it যোগ করুন" }
        }
        EDIT.find(text)?.let { m ->
            lookup(m.groupValues[1])?.let { return "$it সম্পাদনা" }
        }
        // Cheap test first: the pattern itself backtracks over a long text.
        if (text.endsWith(")")) {
            OPTIONAL.find(text)?.let { m ->
                lookup(m.groupValues[1])?.let { return "$it (ঐচ্ছিক)" }
            }
        }
        TYPE_AT_LEAST.find(text)?.let { m ->
            return "কমপক্ষে ${m.groupValues[1]} অক্ষর লিখুন"
        }

        variant(text)?.let { return it }

        if (text.contains(": ")) {
            LABEL_VALUE.find(text)?.let { m ->
                lookup(m.groupValues[1])?.let { return "$it: ${m.groupValues[2]}" }
            }
        }
        return text
    }
}
