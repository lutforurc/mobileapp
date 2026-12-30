package com.example.cashbookbd.core

import org.junit.Assert.assertEquals
import org.junit.Test

/** The rules that need no dictionary asset: the local map and the patterns. */
class NavigationLabelsTest {
    @Test fun `local map and pattern rules`() {
        assertEquals("Closing bank", NavigationLabels.of("Closing bank"))
        try {
            LocalDigits.setBangla(true)
            assertEquals("সমাপনী ব্যাংক", NavigationLabels.of("Closing bank"))
            assertEquals("সমাপনী ব্যাংক: 46,75,000", NavigationLabels.of("Closing bank: 46,75,000"))
            assertEquals("সরবরাহকারী নির্বাচন করুন", NavigationLabels.of("Select Supplier"))
            assertEquals("ইনভয়েস নির্বাচন করুন", NavigationLabels.of("Select Invoice"))
            assertEquals("কমপক্ষে 3 অক্ষর লিখুন", NavigationLabels.of("Type at least 3 characters"))
            // Names, amounts and unknown "x: y" texts pass through untouched.
            assertEquals("Rahim Traders", NavigationLabels.of("Rahim Traders"))
            assertEquals("Rahim: 500", NavigationLabels.of("Rahim: 500"))
        } finally {
            LocalDigits.setBangla(false)
        }
    }
}
