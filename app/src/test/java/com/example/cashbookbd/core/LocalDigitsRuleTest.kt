package com.example.cashbookbd.core

import org.junit.Assert.assertEquals
import org.junit.Test

/** Only what is Bangla gets Bangla digits (owner, 31 Dec 2026). */
class LocalDigitsRuleTest {
    private fun d(s: String) = LocalDigits.banglaDigits(s)

    @Test fun figuresDatesAndTimesTurn() {
        assertEquals("১,২৫০.০০", d("1,250.00"))
        assertEquals("৩১/১২/২০২৬", d("31/12/2026"))
        assertEquals("০৯:০৫ AM", d("09:05 AM"))
        assertEquals("ডিসেম্বর ২০২৬", d("ডিসেম্বর 2026"))
    }

    @Test fun englishKeepsItsDigits() {
        assertEquals("SenseFace 7B - Main Gate", d("SenseFace 7B - Main Gate"))
        assertEquals("VJE42549000073 - FAM Clothing Ltd.", d("VJE42549000073 - FAM Clothing Ltd."))
        assertEquals("GUM-15 - 100ml Solvent Cement A1", d("GUM-15 - 100ml Solvent Cement A1"))
    }

    @Test fun mixedKeepsTheEnglishWord() {
        assertEquals("৩ জন, কোড EMP001", d("3 জন, কোড EMP001"))
    }
}
