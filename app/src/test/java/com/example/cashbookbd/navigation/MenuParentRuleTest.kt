package com.example.cashbookbd.navigation

import com.example.cashbookbd.admin.AdminMenu
import com.example.cashbookbd.hrm.HrmMenu
import com.example.cashbookbd.session.Permission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The web's rule: a menu opens exactly when one of its entries does, and each entry has its own key. */
class MenuParentRuleTest {
    private fun perms(vararg names: String) = names.map { Permission(name = it) }

    @Test fun `no permission, no admin menu`() = assertFalse(AdminMenu.hasParentAccess(perms()))

    @Test fun `one entry key opens its menu with only that entry`() {
        assertTrue(HrmMenu.hasParentAccess(perms("hrm.leave.view")))
        // Web ATTENDANCE_TABS: Leave Applications and Leave Balance share hrm.leave.view.
        assertEquals(listOf("Leave Applications", "Leave Balance"), HrmMenu.visible(perms("hrm.leave.view")).map { it.title })
    }

    @Test fun `a borrowed key no longer opens platform screens`() =
        assertEquals(emptyList<String>(), AdminMenu.visible(perms("subscription.view", "user.view")).map { it.title })
}
