package com.example.cashbookbd.ui

import com.example.cashbookbd.ui.components.addSerial
import com.example.cashbookbd.ui.components.phoneDigits
import com.example.cashbookbd.ui.components.whatsAppNumber
import org.junit.Assert.assertEquals
import org.junit.Test

class SerialAndPhoneTest {
    @Test
    fun whatsAppTakesTheCountryCode() {
        assertEquals("8801711000000", whatsAppNumber("01711-000000"))
        assertEquals("8801711000000", whatsAppNumber("+880 1711 000000"))
        assertEquals("8801711000000", whatsAppNumber("1711000000"))
        assertEquals("8801711000000", whatsAppNumber("০১৭১১০০০০০০"))
        assertEquals("01711000000", phoneDigits("01711000000, 01811000000"))
        assertEquals("", whatsAppNumber(" - "))
    }

    @Test
    fun aScannedSerialGoesOnItsOwnLineOnce() {
        assertEquals("111", addSerial("", " 111 "))
        assertEquals("111\n222", addSerial("111\n", "222"))
        assertEquals("111\n222", addSerial("111\n222", "111"))
        assertEquals("111", addSerial("111", ""))
    }
}
