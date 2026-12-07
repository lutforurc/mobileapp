package com.example.cashbookbd.ui.theme

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The user's look, one at a time as on the web (theme/look.ts): [MODERN] is the
 * app's own design (design C), [LIGHT] the web's classic neutrals, [DARK] the
 * dark theme; the navy brand colours are the same in all three. [SYSTEM]
 * follows the device: dark, or Modern.
 */
enum class ThemeMode { SYSTEM, LIGHT, DARK, MODERN }

private fun parseMode(name: String?): ThemeMode? =
    name?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }

/**
 * The look to open with. [saved] is today's key; [legacy] is the key written
 * before Modern existed, when "LIGHT" meant the navy design that is now
 * [ThemeMode.MODERN] — so an existing light-theme user keeps the look they had.
 * Nothing stored is Modern too: it is the app's face.
 */
internal fun themeModeOf(saved: String?, legacy: String?): ThemeMode =
    parseMode(saved) ?: when (parseMode(legacy)) {
        ThemeMode.DARK -> ThemeMode.DARK
        ThemeMode.SYSTEM -> ThemeMode.SYSTEM
        else -> ThemeMode.MODERN
    }

/**
 * Persists the chosen [ThemeMode] in SharedPreferences and exposes it as a
 * [StateFlow] so the root composable re-themes the whole app instantly when it
 * changes. A single instance is shared app-wide via
 * [com.example.cashbookbd.di.ServiceLocator].
 *
 * The choice is a plain preference (not a secret), so ordinary SharedPreferences
 * is fine here — unlike the token, which uses EncryptedSharedPreferences.
 */
class ThemeManager(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _mode = MutableStateFlow(readMode())
    val mode: StateFlow<ThemeMode> = _mode.asStateFlow()

    fun setMode(mode: ThemeMode) {
        _mode.value = mode
        prefs.edit().putString(KEY_LOOK, mode.name).apply()
    }

    private fun readMode(): ThemeMode =
        themeModeOf(prefs.getString(KEY_LOOK, null), prefs.getString(KEY_LEGACY_MODE, null))

    private companion object {
        const val PREFS_NAME = "theme_prefs"
        const val KEY_LOOK = "theme_look"
        /** Read only: written before Modern existed (see [themeModeOf]). */
        const val KEY_LEGACY_MODE = "theme_mode"
    }
}
