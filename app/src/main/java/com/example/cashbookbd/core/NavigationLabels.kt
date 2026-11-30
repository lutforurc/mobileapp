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
        "Financial Statement" to "আর্থিক বিবরণী",
        "Product Tracking" to "পণ্য ট্র্যাকিং",
        "Company Scheme" to "কোম্পানি স্কিম",
        "Requisition" to "রিকুইজিশন",
        "Production" to "উৎপাদন",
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
        "Statements" to "বিবরণী",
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
        "Users & Access" to "ব্যবহারকারী ও অ্যাক্সেস",
        "Settings" to "সেটিংস",
        "Platform" to "প্ল্যাটফর্ম",
        "SMS" to "এসএমএস",
        "Employees" to "কর্মচারী",
        "Attendance" to "হাজিরা",
        "Salary & Bonus" to "বেতন ও বোনাস",
        "Loan" to "ঋণ",
        "Attendance Reports" to "হাজিরা রিপোর্ট",
        "Setup" to "সেটআপ",
        "Project Accounts" to "প্রকল্প হিসাব",
        "Project Reports" to "প্রকল্প রিপোর্ট",
        "Bookings" to "বুকিং",
        "Operations" to "পরিচালনা",
        "Reports & Setup" to "রিপোর্ট ও সেটআপ",
        "Parties" to "পক্ষ",
        "Chart of Accounts" to "হিসাব তালিকা",
        "Corrections" to "সংশোধন",
    )

    private fun lookup(text: String): String? = BANGLA[text] ?: UiDictionary.of(text)

    /** "Loading..." vs "Loading…" — both spellings appear in the source. */
    private fun variant(text: String): String? = when {
        text.contains("...") -> lookup(text.replace("...", "…"))
        text.contains("…") -> lookup(text.replace("…", "..."))
        else -> null
    }

    fun of(text: String): String {
        if (!LocalDigits.isBangla) return text
        // The local map exists for headings the shared table words differently
        // ("Sales" the menu group vs. the dictionary's own entry); the shipped
        // dictionary covers everything else the web already knows.
        BANGLA[text]?.let { return it }
        UiDictionary.of(text)?.let { return it }

        // The same word-order rules the web translator uses: one glossary noun
        // covers the endless "Select X" / "Enter X" / "Add X" forms.
        Regex("^Select\\s+(.+)$").find(text)?.let { m ->
            lookup(m.groupValues[1])?.let { return "$it নির্বাচন করুন" }
        }
        Regex("^Pick\\s+(.+)$").find(text)?.let { m ->
            lookup(m.groupValues[1])?.let { return "$it বাছুন" }
        }
        Regex("^Enter\\s+(.+)$").find(text)?.let { m ->
            lookup(m.groupValues[1])?.let { return "$it লিখুন" }
        }
        Regex("^Add\\s+(.+)$").find(text)?.let { m ->
            lookup(m.groupValues[1])?.let { return "$it যোগ করুন" }
        }
        Regex("^Edit\\s+(.+)$").find(text)?.let { m ->
            lookup(m.groupValues[1])?.let { return "$it সম্পাদনা" }
        }
        Regex("^(.+)\\s*\\(optional\\)$", RegexOption.IGNORE_CASE).find(text)?.let { m ->
            lookup(m.groupValues[1])?.let { return "$it (ঐচ্ছিক)" }
        }

        variant(text)?.let { return it }
        return text
    }
}
