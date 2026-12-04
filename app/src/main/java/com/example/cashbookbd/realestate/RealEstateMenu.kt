package com.example.cashbookbd.realestate

import com.example.cashbookbd.session.Permission
import com.example.cashbookbd.session.Permissions
import com.example.cashbookbd.session.WILDCARD_PERMISSION

/**
 * One entry in the Real Estate menu, mirroring the web sidebar's "Real Estate"
 * group. The whole section is shown only to business type 9 (Real Estate)
 * branches, like the web — see [visibleForBranch].
 */
data class RealEstateItem(
    val key: String,
    val title: String,
    val anyOf: List<String>,
)

/** The Real Estate menu registry and its permission rules. */
object RealEstateMenu {

    /** The web sidebar shows the whole section on this single permission. */

    /** Branches of this business type get the section (web sidebar condition). */
    const val BUSINESS_TYPE_ID = 9

    // Native screen keys (the rest resolve in AppLists).
    const val UNIT_SALES_KEY = "unitSales"
    const val SOLD_UNITS_KEY = "soldUnits"
    const val INSTALLMENT_CREATE_KEY = "reInstallmentCreate"
    const val FLAT_LAYOUT_KEY = "flatLayout"
    const val PROJECT_EXPENSE_KEY = "projectExpense"
    const val PROJECT_PURCHASE_KEY = "projectPurchase"
    const val PROJECT_LABOUR_KEY = "projectLabour"
    const val PROJECT_INCOME_KEY = "projectIncome"
    const val PROJECT_SUMMARY_KEY = "reProjectSummary"
    const val PROJECT_COST_REPORT_KEY = "projectCostReport"
    const val PROJECT_INCOME_REPORT_KEY = "projectIncomeReport"
    const val SALES_SUMMARY_KEY = "reSalesSummary"
    const val BANK_EXPENSE_KEY = "projectBankExpense"
    const val BUYER_DUES_KEY = "reBuyerDues"
    const val UNIT_HANDOVER_KEY = "reUnitHandover"
    const val FITTING_TEMPLATES_KEY = "reFittingTemplates"
    const val UNIT_FITTINGS_KEY = "reUnitFittings"

    val all: List<RealEstateItem> = listOf(
        // Each screen answers to a permission of its own since api 758e5b79 /
        // react fac73c8a — the menu used to be gated as a whole, so whoever
        // could open it could open every screen in it. The migration SQL
        // grants each new permission to exactly the roles that already hold
        // real.estate.view, so nobody gains or loses access on the day it
        // runs; what changes is that a screen can now be taken away alone.
        // Order and labels: the web's four tab groups (RE_*_TABS in tabGroups.ts).
        // Setup
        RealEstateItem("reAreas", "Location", listOf("real.estate.area.view")),
        RealEstateItem("reProjects", "Projects", listOf("real.estate.project.view")),
        RealEstateItem("reBuildings", "Buildings", listOf("real.estate.building.view")),
        RealEstateItem("reFloors", "Floors", listOf("real.estate.floor.view")),
        RealEstateItem("reUnits", "Units", listOf("real.estate.unit.view")),
        RealEstateItem("reChargeTypes", "Charges", listOf("real.estate.charge.view")),
        RealEstateItem(FLAT_LAYOUT_KEY, "Layout", listOf("real.estate.layout.view")),
        RealEstateItem(FITTING_TEMPLATES_KEY, "Fitting Templates", listOf("real.estate.fittings.view")),
        // Sales
        RealEstateItem(UNIT_SALES_KEY, "Unit Sales", listOf("real.estate.unit.sale.view")),
        RealEstateItem(SOLD_UNITS_KEY, "Sold Units", listOf("real.estate.sold.unit.view")),
        // The web gates Buyer Dues on the Sold Units permission.
        RealEstateItem(BUYER_DUES_KEY, "Buyer Dues", listOf("real.estate.sold.unit.view")),
        RealEstateItem(INSTALLMENT_CREATE_KEY, "Installment Create", listOf("real.estate.installment.create")),
        // Check Register carries its own permission on the web route.
        RealEstateItem("reCheckRegister", "Check Register", listOf("check.register.view")),
        // The sales book of a project read end to end — its own permission, so
        // reading what every buyer paid is not handed out with the right to
        // enter a sale.
        RealEstateItem(SALES_SUMMARY_KEY, "Sales Summary", listOf("real.estate.sales.summary")),
        RealEstateItem(UNIT_HANDOVER_KEY, "Unit Handover", listOf("real.estate.unit.handover.view")),
        RealEstateItem(UNIT_FITTINGS_KEY, "Unit Fittings", listOf("real.estate.fittings.view")),
        // Project Entry. Income has an entry of its own rather than taking over
        // Cash Received the way Project Expense took over Cash Payment: most of
        // what a real-estate branch takes in is a unit sale.
        RealEstateItem(PROJECT_EXPENSE_KEY, "Cash Expense", listOf("real.estate.project.expense.view")),
        RealEstateItem(BANK_EXPENSE_KEY, "Bank Expense", listOf("real.estate.project.expense.view")),
        RealEstateItem(PROJECT_INCOME_KEY, "Project Income", listOf("real.estate.project.income.view")),
        RealEstateItem(PROJECT_PURCHASE_KEY, "Project Purchase", listOf("real.estate.project.purchase.view")),
        RealEstateItem(PROJECT_LABOUR_KEY, "Project Labour", listOf("real.estate.project.labour.view")),
        // Project Reports
        RealEstateItem(PROJECT_SUMMARY_KEY, "Project Summary", listOf("real.estate.project.summary.view")),
        RealEstateItem(PROJECT_COST_REPORT_KEY, "Project Cost", listOf("real.estate.project.cost.view")),
        RealEstateItem(PROJECT_INCOME_REPORT_KEY, "Project Income Report", listOf("real.estate.project.income.report.view")),
    )

    private val byKey: Map<String, RealEstateItem> = all.associateBy { it.key }

    fun byKey(key: String?): RealEstateItem? = key?.let { byKey[it] }

    /**
     * True when the user can see the Real Estate parent section at all — any
     * child permission suffices (the web's menuPermissions real_estate union,
     * fac73c8a), so a role granted only one screen still gets the menu it
     * lives in. real.estate.view stays in the union: it is what opened the
     * whole module before the screens had permissions of their own.
     */
    // The web rule: a menu opens exactly when one of its entries does.
    fun hasParentAccess(permissions: List<Permission>?): Boolean =
        visible(permissions).isNotEmpty()

    /** True when this branch's business type gets the section (web: type 9 only). */
    fun visibleForBranch(businessTypeId: Int?): Boolean = businessTypeId == BUSINESS_TYPE_ID

    /** Real Estate entries the user is allowed to open, in registry order. */
    fun visible(permissions: List<Permission>?): List<RealEstateItem> =
        all.filter { Permissions.hasAny(permissions, it.anyOf) }

    /**
     * The permissions guarding item [key], for route-level gates. An unknown key
     * falls back to the full-access wildcard — fail closed, like ReportMenu.
     */
    fun permissionsFor(key: String): List<String> =
        byKey(key)?.anyOf ?: listOf(WILDCARD_PERMISSION)
}
