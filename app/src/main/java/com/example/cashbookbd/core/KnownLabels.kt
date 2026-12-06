package com.example.cashbookbd.core

/**
 * Bangla for the app's own fixed business/office names.
 *
 * A branch carries `business_type` as English text, and the seeded types have
 * no `name_local` row until somebody types one. The web already maps the
 * standard names through its dictionary; this is the same fallback for the
 * screens that print the type as a heading. A row's own local name always wins
 * where the API sends one.
 */
object KnownLabels {

    private val BANGLA = mapOf(
        "General Business" to "সাধারণ ব্যবসা",
        "LP Gas Business" to "এলপি গ্যাস ব্যবসা",
        "Manufacturing Business" to "উৎপাদন ব্যবসা",
        "Computer and Accessories" to "কম্পিউটার ও এক্সেসরিজ",
        "Tourism" to "পর্যটন",
        "Commission Agent" to "কমিশন এজেন্ট",
        "Construction" to "নির্মাণ",
        "Trading Business" to "ট্রেডিং ব্যবসা",
        "Real Estate" to "রিয়েল এস্টেট",
        "Head Offices" to "প্রধান কার্যালয়",
        "Project Office" to "প্রকল্প অফিস",
        "Sales Outlet" to "বিক্রয় কেন্দ্র",
        "Factory" to "কারখানা",
        "Branch Office" to "শাখা অফিস",
    )

    /**
     * A row's Bangla name when the app is drawing in Bangla and one is filled,
     * else its English name -- the web's BranchDropdown `optionLabel` rule,
     * used wherever a branch name is listed.
     */
    fun localOr(name: String, local: String?): String =
        local?.trim()?.takeIf { LocalDigits.isBangla && it.isNotEmpty() } ?: name

    fun of(text: String?): String {
        val value = text.orEmpty()
        if (!LocalDigits.isBangla || value.isBlank()) return value
        val hit = BANGLA.entries.firstOrNull { it.key.equals(value.trim(), ignoreCase = true) }
        return hit?.value ?: value
    }
}
