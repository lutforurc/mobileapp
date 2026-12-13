package com.example.cashbookbd.report

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerSearchTest {
    private val row = mapOf(
        "vr_no" to "9-261200054\n08/12/2026",
        "transaction_name" to "Purchase\nRemarks 999\nPO-202612-0497",
        "truck_no" to "DMT 14-6633",
        "rate" to "25.75",
        "balance" to "-11,42,83,133.00",
    )

    @Test
    fun searchesTheWebsColumnsOnly() {
        for (hit in listOf("25.75", "261200054", "0497", "146633", "")) assertTrue(hit, ledgerSearchMatches(row, hit))
        for (miss in listOf("999", "42,83,133", "08/12")) assertFalse(miss, ledgerSearchMatches(row, miss))
    }
}
