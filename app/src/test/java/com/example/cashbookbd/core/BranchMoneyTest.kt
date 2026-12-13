package com.example.cashbookbd.core

import org.junit.Assert.assertEquals
import org.junit.Test

class BranchMoneyTest {
    @Test
    fun roundsAsTheBranchSays() {
        assertEquals(2001.0, AmountFormat.branchMoney(2000.5, 0, "normal"), 0.0)
        assertEquals(2001.0, AmountFormat.branchMoney(2000.01, 0, "up"), 0.0)
        assertEquals(2000.0, AmountFormat.branchMoney(2000.99, 0, "down"), 0.0)
        // Float noise must not push "up" or "down" off a whole figure.
        assertEquals(0.3, AmountFormat.branchMoney(0.1 + 0.2, 2, "up"), 0.0)
        assertEquals(44000.76, AmountFormat.branchMoney(44000.759999999995, 2, "down"), 0.0)
    }
}
