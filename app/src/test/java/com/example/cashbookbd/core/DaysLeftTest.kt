package com.example.cashbookbd.core

import com.example.cashbookbd.ui.subscription.model.CurrentSubscription
import com.example.cashbookbd.ui.subscription.subscriptionDaysLeft
import java.util.GregorianCalendar
import org.junit.Assert.assertEquals
import org.junit.Test

class DaysLeftTest {
    private fun plan(status: String, end: String, trialEnd: String = "") = CurrentSubscription(
        planName = "Basic", status = status, accessStatus = "active",
        startDate = "", endDate = end, trialEndAt = trialEnd, nextBillingDate = "", features = emptyList(),
    )
    private val today = GregorianCalendar(2026, 11, 13)

    @Test
    fun trialAlwaysCountsAndPaidOnlyItsLastWeek() {
        assertEquals(30, subscriptionDaysLeft(plan("trialing", "", "2027-01-12 00:00:00"), today))
        assertEquals(6, subscriptionDaysLeft(plan("active", "2026-12-19"), today))
        assertEquals(null, subscriptionDaysLeft(plan("active", "2026-12-25"), today))
        assertEquals(null, subscriptionDaysLeft(plan("active", "2026-12-12"), today))
    }
}
