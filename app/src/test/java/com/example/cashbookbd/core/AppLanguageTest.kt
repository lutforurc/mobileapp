package com.example.cashbookbd.core

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {
    @Test
    fun englishUnlessTheServerSaysBangla() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromServerCode(null))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromServerCode(""))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromServerCode("fr"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromServerCode("en"))
        assertEquals(AppLanguage.BANGLA, AppLanguage.fromServerCode("bn"))
    }
}
