package com.example.cashbookbd.session

import com.example.cashbookbd.ui.dashboard.DashboardCardIds
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Roles → Dashboard Cards: nothing set = every card; a list = only its ids. */
class DashboardCardsTest {
    @Test
    fun nothingSetShowsEveryCard() {
        assertTrue((null as Settings?).allowsCard("hotel", "nights"))
        assertTrue(Settings().allowsCard("hotel", "nights"))
    }

    @Test
    fun missingKeyShowsEveryCard() {
        val s = Settings(dashboardCards = mapOf("trading" to listOf("kpi-sales")))
        assertTrue(s.allowsCard("hotel", "nights"))
    }

    @Test
    fun presentKeyShowsOnlyItsCards() {
        val s = Settings(dashboardCards = mapOf("hotel" to listOf("nights"), "normal" to emptyList()))
        assertTrue(s.allowsCard("hotel", "nights"))
        assertFalse(s.allowsCard("hotel", "takings"))
        assertFalse(s.allowsCard("normal", "summary"))
    }

    @Test
    fun shopLayoutMapsOntoTheBranchDashboard() {
        val s = Settings(dashboardCards = mapOf("trading" to listOf("dues-balance"), "real-estate" to emptyList()))
        assertTrue(DashboardCardIds.allows(s, "trading", "summary")) // → dues-balance
        assertFalse(DashboardCardIds.allows(s, "trading", "top-sales"))
        assertTrue(DashboardCardIds.allows(s, "trading", "low-stock")) // no web match: always shown
        assertFalse(DashboardCardIds.allows(s, "real-estate", "summary")) // → balance
    }
}
