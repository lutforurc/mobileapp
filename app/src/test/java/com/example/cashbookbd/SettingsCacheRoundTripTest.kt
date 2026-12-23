package com.example.cashbookbd

import com.example.cashbookbd.session.Permission
import com.example.cashbookbd.session.Settings
import com.example.cashbookbd.session.UserThemeMode
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Test

/** The cold-start settings cache is Gson JSON of [Settings]; it must come back equal. */
class SettingsCacheRoundTripTest {
    @Test
    fun settingsSurviveTheCache() {
        val settings = Settings(
            permissions = listOf(Permission(1, "cash.received.create", "Transaction"), Permission(name = "x")),
            userId = 7,
            serverLanguage = "bn",
            userThemeDark = UserThemeMode(primary = "#112233"),
            tutorialVideos = mapOf("ledger" to "https://example.com/v"),
            decimalPlaces = 2,
            fyStartMonth = 1,
            ledgerShowProductDetails = false,
            showSalesReference = false,
            dashboardCards = mapOf("hotel" to listOf("nights"), "normal" to emptyList()),
            canManageDashboardCards = true,
        )
        val gson = Gson()
        assertEquals(settings, gson.fromJson(gson.toJson(settings), Settings::class.java))
        // Fields a cache lacks fall back to the class defaults, not to null/0.
        assertEquals(Settings(), gson.fromJson("{}", Settings::class.java))
    }
}
