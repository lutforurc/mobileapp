package com.example.cashbookbd.report

import com.example.cashbookbd.session.Permission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Locks the Reports menu to the web app's rules (`Sidebar/index.tsx`).
 *
 * Regression guard for the bug where Profit Loss, Balance Sheet and both Trial
 * Balances also accepted `cashbook.view`, so any user who could open the
 * cashbook could read the company's P&L — reports the web correctly hid.
 */
class ReportMenuPermissionTest {

    private fun perms(vararg names: String) = names.map { Permission(name = it) }

    /**
     * The web's Sidebar guards every cashbook-family report with its own
     * permission (since the d58f1f6 gate alignment): `cashbook.view` opens the
     * Cashbook alone — Bank Book answers to `bank.book`, the summary to
     * `cash.bank.summery`, the collection reports to `collection.sheet` /
     * `monthly.report`. No financial statement accepts any of them. Cash & Bank
     * Book and the Daily Account Book have their own keys too (web tabGroups).
     */
    @Test
    fun `cashbook_view unlocks only the cashbook`() {
        val titles = ReportMenu.visible(perms("cashbook.view")).map { it.title }

        assertEquals(listOf("Cash Book"), titles)
    }

    /** Each sibling report opens on its own gate, exactly as the web sidebar does. */
    @Test
    fun `the cashbook family reports each answer to their own permission`() {
        val gates = mapOf(
            "Bank Book" to "bank.book",
            "Cash & Bank Summary" to "cash.bank.summery",
            "Collection Sheet" to "collection.sheet",
            "Monthly Report" to "monthly.report",
            "Cash & Bank Book" to "bankbook.view",
            "Daily Account Book" to "daily.accounts.book",
            "Purchase Return" to "purchase.return.ledger",
            "Sales Return" to "sales.return.ledger",
            "Customer Sales" to "customer.sales.report",
            "Delivery Report" to "delivery.report.view",
            "Cat-wise In/Out" to "product.in.out.catwise",
            "Date-wise In/Out" to "product.in.out.datewise",
            "Due Installments" to "installment.due.view",
            "Employee Installments" to "installment.employee.view",
        )

        gates.forEach { (title, permission) ->
            val titles = ReportMenu.visible(perms(permission)).map { it.title }
            assertEquals("'$permission' must unlock exactly [$title]", listOf(title), titles)
        }
    }

    @Test
    fun `financial statements need their own permission`() {
        val guarded = mapOf(
            "Profit Loss" to "profit.loss",
            "Balance Sheet" to "balancesheet.view",
            "Trial Balance Group" to "trial.balance.l3",
            "Trial Balance" to "trial.balance",
            "Trial Balance Details" to "trial.balance.l4",
            "Cash Flow Statement" to "cash.flow.statement",
            "General Ledger" to "general.ledger",
            "Invoice Wise Profit" to "invoice.wise.profit",
        )

        guarded.forEach { (title, permission) ->
            val withoutIt = ReportMenu.visible(perms("cashbook.view")).map { it.title }
            assertFalse("$title must stay hidden without '$permission'", title in withoutIt)

            val withIt = ReportMenu.visible(perms(permission)).map { it.title }
            assertTrue("$title must appear with '$permission'", title in withIt)
        }
    }

    /** The web guards Product In Out with `product.in.out` only. */
    @Test
    fun `product in out is not unlocked by ledger permissions`() {
        val titles = ReportMenu.visible(perms("ledger.view", "ledger.customer")).map { it.title }

        assertFalse("Product In Out" in titles)
    }

    /** Every route gate must read its rule from the registry, never a copy. */
    @Test
    fun `permissionsFor matches the registry and fails closed on a typo`() {
        assertEquals(listOf("profit.loss"), ReportMenu.permissionsFor("profitLoss"))
        assertFalse(ReportMenu.permissionsFor("noSuchReport").any { it in setOf("cashbook.view") })
        assertFalse(ReportMenu.hasParentAccess(perms("nothing.at.all")))
    }
}
