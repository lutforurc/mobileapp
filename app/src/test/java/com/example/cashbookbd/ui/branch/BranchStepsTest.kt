package com.example.cashbookbd.ui.branch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Branch Settings: which steps each user sees (web AddBranch, 4 Dec 2026). */
class BranchStepsTest {

    private fun titles(type: String?, admin: Boolean) =
        BranchForm.forBusinessType(BranchForm.stepsFor(null, admin), type, admin).map { it.title }

    @Test
    fun administratorSeesEveryStepWhateverTheType() {
        val all = BranchForm.steps.map { it.title }
        for (type in listOf("1", "9", "10", "12", null)) {
            val shown = titles(type, admin = true)
            assertTrue(shown.containsAll(listOf("Real Estate Setup", "Hotel Setup", "Modules", "SaaS Setup")))
            // Only the permission-gated steps (Language, Face) can be missing: null permissions here.
            assertEquals(all.filter { it != "Language Settings" && it != "Face Attendance" }, shown)
        }
    }

    @Test
    fun othersSeeTheStepOfTheirTypeOnly() {
        assertTrue("Real Estate Setup" in titles("9", false))
        assertFalse("Hotel Setup" in titles("9", false))
        for (hotel in listOf("10", "11", "13")) {
            assertTrue("Hotel Setup" in titles(hotel, false))
            assertFalse("Real Estate Setup" in titles(hotel, false))
        }
        for (other in listOf("1", "12", "", null)) {
            assertFalse("Real Estate Setup" in titles(other, false))
            assertFalse("Hotel Setup" in titles(other, false))
        }
        assertFalse("Modules" in titles("9", false))
        assertFalse("SaaS Setup" in titles("9", false))
    }
}
