package com.example.cashbookbd

import com.example.cashbookbd.data.remote.dto.AppVersionInfo
import com.example.cashbookbd.data.repository.UpdatePrompt
import com.example.cashbookbd.data.repository.decideUpdatePrompt
import com.example.cashbookbd.data.repository.isCheckDue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionDecisionTest {

    private fun info(type: String, latest: Int = 43) =
        AppVersionInfo(updateAvailable = true, updateType = type, latestVersionCode = latest)

    @Test
    fun decides_the_prompt() {
        assertEquals(UpdatePrompt.None, decideUpdatePrompt(null, 41, 0))
        assertEquals(UpdatePrompt.None, decideUpdatePrompt(AppVersionInfo(updateAvailable = false), 41, 0))
        assertTrue(decideUpdatePrompt(info("optional"), 41, 0) is UpdatePrompt.Optional)
        assertTrue(decideUpdatePrompt(info("mandatory"), 41, 0) is UpdatePrompt.Mandatory)
        // "Later" to 43 silences 43, but not 44; never a mandatory one.
        assertEquals(UpdatePrompt.None, decideUpdatePrompt(info("optional"), 41, 43))
        assertTrue(decideUpdatePrompt(info("optional", 44), 41, 43) is UpdatePrompt.Optional)
        assertTrue(decideUpdatePrompt(info("mandatory"), 41, 43) is UpdatePrompt.Mandatory)
        // Installed build already at or past latest: the block clears.
        assertEquals(UpdatePrompt.None, decideUpdatePrompt(info("mandatory"), 43, 0))
    }

    @Test
    fun check_frequency() {
        val day = 24 * 60 * 60 * 1000L
        assertTrue(isCheckDue(1_000, 0, false))
        assertFalse(isCheckDue(day, 1, false))
        assertTrue(isCheckDue(day + 1, 1, false))
        assertTrue(isCheckDue(2, 1, true))
    }
}
