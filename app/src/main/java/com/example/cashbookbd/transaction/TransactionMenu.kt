package com.example.cashbookbd.transaction

import com.example.cashbookbd.session.MenuPermissions
import com.example.cashbookbd.session.Permission
import com.example.cashbookbd.session.Permissions
import com.example.cashbookbd.session.Settings

/**
 * One entry in the Transaction menu, mirroring the web sidebar's "Transaction"
 * group. Each item is gated by its own create permission; the parent section is
 * shown when the user holds any transaction child permission.
 */
data class TransactionItem(
    val key: String,
    val title: String,
    val anyOf: List<String>,
    /** Branch Settings → Modules menu id that must also be on (MenuPermissions.branchModules). */
    val module: String? = null,
    /** Extra web Sidebar condition on the company/branch settings (Forms Setup, Year Closing switch). */
    val shownFor: (Settings) -> Boolean = { true },
)

// Branch Setup → Forms Setup (web separateEntriesShown / unifiedEntryShown):
// "" Automatic offers both ways; "unified" hides the separate cash/bank pair,
// "separate" hides the unified entry. Received and payment sides are independent.
private val separateReceived: (Settings) -> Boolean = { it.receivedEntryMode != "unified" }
private val separatePayment: (Settings) -> Boolean = { it.paymentEntryMode != "unified" }
private val unifiedReceived: (Settings) -> Boolean = { it.receivedEntryMode != "separate" }
private val unifiedPayment: (Settings) -> Boolean = { it.paymentEntryMode != "separate" }

/** The Transaction menu registry and its permission rules. */
object TransactionMenu {

    // The web sidebar's order (2026-08-04): the cash/bank pairs first,
    // Installments after them.
    val all: List<TransactionItem> = listOf(
        // The four accounts screens the web hangs at the top of Transaction
        // (acd3d4f5) — each on its own view/run permission, the keys the
        // controllers themselves check. Screens live under ui/accounts.
        TransactionItem("bankReconciliation", "Bank Reconciliation", listOf("bank.reconciliation.view")),
        TransactionItem("chequeRegister", "Cheque Register", listOf("cheque.register.view")),
        // Only for a company that closes years (web: company.year_closing_enabled === 1).
        TransactionItem("yearClosing", "Year Closing", listOf("year.closing.run"), shownFor = { it.yearClosingEnabled }),
        TransactionItem("budget", "Budget", listOf("budget.view")),
        TransactionItem("cashReceived", "Cash Received", listOf("cash.received.create"), shownFor = separateReceived),
        // Head office takes money from branches, not customers.
        TransactionItem("dueCollection", "Due Collection", listOf("due.collection"), shownFor = { it.businessTypeId != 1 }),
        TransactionItem("cashPayment", "Cash Payment", listOf("cash.payment.create"), shownFor = separatePayment),
        TransactionItem("bankReceived", "Bank Received", listOf("bank.received.create"), shownFor = separateReceived),
        TransactionItem("bankPayment", "Bank Payment", listOf("bank.payment.create"), shownFor = separatePayment),
        TransactionItem("installments", "Installments", listOf("installment.create")),
        TransactionItem("employeeLoan", "Employee Loan", listOf("hrm.loan.create"), module = "hrm"),
        // Money handed to staff to buy goods with — its own view/create keys
        // (web `purchase.advance.view` / `.create`).
        TransactionItem("purchaseAdvance", "Advance for Purchase", listOf("purchase.advance.view")),
        // Moved out of Hotel into "Journal & Others" (web); the keys keep their
        // hotel names so a saved arrangement still finds them. Each on the web's
        // own key, no Hotel permission asked.
        TransactionItem("hotelReceivedEntry", "Received Entry", listOf("received.entry.create"), shownFor = unifiedReceived),
        TransactionItem("hotelPaymentEntry", "Payment Entry", listOf("payment.entry.create"), shownFor = unifiedPayment),
        TransactionItem("journal", "Journal", listOf("journal.create")),
        // Watch / receive / reverse money sent between branches (web InterBranchTransfers).
        TransactionItem("interBranchTransfers", "Inter-Branch Transfers", listOf("interbranch.transfer.view")),
        // Moved from Hotel (web 2026-11-14); the key keeps its hotel name so a
        // saved arrangement still finds it.
        TransactionItem("hotelAssetPurchase", "Asset & Inventory Purchase", listOf("hotel.accounts.transaction.create")),
    )

    private val byKey: Map<String, TransactionItem> = all.associateBy { it.key }

    fun byKey(key: String?): TransactionItem? = key?.let { byKey[it] }

    /** True when the user can see the Transaction parent section at all. */
    // The web rule: a menu opens exactly when one of its entries does.
    fun hasParentAccess(permissions: List<Permission>?, settings: Settings? = null): Boolean =
        visible(permissions, settings).isNotEmpty()

    /** Transaction entries the user is allowed to open, in registry order. */
    // No [settings] (not loaded) = module off, as MenuPermissions.isModuleOn; the
    // Forms Setup reads as Automatic and Year Closing as off, as the web before load.
    fun visible(permissions: List<Permission>?, settings: Settings? = null): List<TransactionItem> =
        all.filter {
            Permissions.hasAny(permissions, it.anyOf) &&
                (it.module == null || MenuPermissions.isModuleOn(settings, it.module)) &&
                it.shownFor(settings ?: Settings())
        }
}
