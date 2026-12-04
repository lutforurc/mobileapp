package com.example.cashbookbd.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pins the web's Branch Settings → Modules table (branchModules.ts) and its gate. */
class MenuModuleGateTest {

    @Test
    fun tableMatchesWeb() {
        assertEquals(
            mapOf(
                "import" to "import_module",
                "production" to "manufactur_control",
                "branch-transfer" to "branch_transfer_module",
                "labour_items" to "labour_module",
                "hrm" to "hrm_module",
                "product_tracking" to "product_tracking",
                "company_scheme" to "company_scheme",
                "requisition" to "requisition_module",
                "asset" to "asset_module",
                "help" to "help_module",
                "legacy" to "old_software_module",
            ),
            MenuPermissions.branchModules,
        )
    }

    @Test
    fun onlyOneReadsOn() {
        val on = MenuPermissions.modulesOn(
            mapOf(
                "hrm_module" to "1",
                "manufactur_control" to "1",
                "requisition_module" to "0",
                "branch_transfer_module" to "",
                "product_tracking" to "false",
                "company_scheme" to null,
            ),
        )
        assertEquals(setOf("hrm", "production"), on)
    }

    @Test
    fun moduleOffHidesSection() {
        val settings = Settings(modulesOn = setOf("hrm"))
        assertTrue(MenuPermissions.isModuleOn(settings, "hrm"))
        assertFalse(MenuPermissions.isModuleOn(settings, "requisition"))
        assertFalse(MenuPermissions.isModuleOn(settings, "branch-transfer"))
        assertFalse(MenuPermissions.isModuleOn(settings, "help"))
        // Not a module: only the permission decides.
        assertTrue(MenuPermissions.isModuleOn(settings, "reports"))
        // No settings yet: every module reads off, as on the web.
        assertFalse(MenuPermissions.isModuleOn(null, "hrm"))
    }

    @Test
    fun permissionStillRequired() {
        val perms = listOf(Permission(name = "company.scheme.receipts.view"))
        assertTrue(MenuPermissions.hasMenu(perms, "company_scheme"))
        assertFalse(MenuPermissions.hasMenu(emptyList(), "company_scheme"))
    }
}
