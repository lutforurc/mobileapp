package com.example.cashbookbd.customer

import com.example.cashbookbd.session.Permission
import com.example.cashbookbd.session.Permissions

/** One entry in the Customers menu, mirroring the web sidebar's "Customers" group. */
data class CustomerItem(
    val key: String,
    val title: String,
    val anyOf: List<String>,
)

/** The Customers menu registry and its permission rules. */
object CustomerMenu {

    // Each entry on its web tab's own key (tabGroups.ts PARTY_TABS / COA_TABS).
    val all: List<CustomerItem> = listOf(
        CustomerItem("customers", "Customers", listOf("cs.view")),
        // Customer opening balances from an Excel sheet (web 874b9447).
        CustomerItem("customerOpeningImport", "Opening Import", listOf("party.opening.edit")),
        // Somity / Area (web 29f9581d); also needs the branch's somity_module.
        CustomerItem("areaInformation", "Area Information", listOf("cs.view")),
        CustomerItem("coaL1", "CoA L1", listOf("coa.l1.view")),
        CustomerItem("coaL2", "CoA L2", listOf("coa.l2.view")),
        CustomerItem("coaL3", "CoA L3", listOf("coa.l3.view")),
        CustomerItem("coaL4", "Accounts Head List", listOf("coa.l4.view")),
        // Kept out of the CoA L4 list itself: most of that chart is expense and
        // sales heads, which open at nothing. Its own permission too — reading
        // the chart and opening a bank account with a figure are not the same
        // trust, and the second one writes a journal voucher.
        CustomerItem("bankOpening", "Bank Opening", listOf("bank.opening.view")),
    )

    private val byKey: Map<String, CustomerItem> = all.associateBy { it.key }

    fun byKey(key: String?): CustomerItem? = key?.let { byKey[it] }

    /** True when the user can see the Customers parent section at all. */
    // The web rule: a menu opens exactly when one of its entries does.
    fun hasParentAccess(permissions: List<Permission>?): Boolean =
        visible(permissions).isNotEmpty()

    /** Customers entries the user is allowed to open, in registry order. */
    fun visible(permissions: List<Permission>?): List<CustomerItem> =
        all.filter { Permissions.hasAny(permissions, it.anyOf) }
}
