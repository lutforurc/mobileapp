package com.example.cashbookbd.ui.lpg

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bangla digits fold to Latin on both sides; every word, any order (web searchText.ts). */
class LpgWordsMatchTest {
    @Test fun latinQueryFindsBanglaDigits() = assertTrue(lpgWordsMatch("বসুন্ধরা ১২ কেজি", "12"))
    @Test fun banglaQueryFindsLatinDigits() = assertTrue(lpgWordsMatch("Bashundhara 12 kg", "১২"))
    @Test fun wordsInAnyOrder() = assertTrue(lpgWordsMatch("Bashundhara 12 Kg", "kg BASH"))
    @Test fun wordAcrossSpaces() = assertTrue(lpgWordsMatch("Omera 12 Kg", "12kg"))
    @Test fun everyWordMustMatch() = assertFalse(lpgWordsMatch("Omera 12 Kg", "12 totalgas"))
    @Test fun blankQueryMatches() = assertTrue(lpgWordsMatch("Omera 12 Kg", "  "))
}
