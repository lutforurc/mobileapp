package com.example.cashbookbd

import com.example.cashbookbd.ui.theme.ThemeMode
import com.example.cashbookbd.ui.theme.themeModeOf
import org.junit.Assert.assertEquals
import org.junit.Test

/** An update must not change the look a user already had (see [themeModeOf]). */
class ThemeModeTest {
    @Test
    fun oldLightIsModernAndNewChoicesWin() {
        assertEquals(ThemeMode.MODERN, themeModeOf(null, null))
        assertEquals(ThemeMode.MODERN, themeModeOf(null, "LIGHT"))
        assertEquals(ThemeMode.DARK, themeModeOf(null, "DARK"))
        assertEquals(ThemeMode.LIGHT, themeModeOf("LIGHT", "DARK"))
        assertEquals(ThemeMode.MODERN, themeModeOf("junk", "junk"))
    }
}
