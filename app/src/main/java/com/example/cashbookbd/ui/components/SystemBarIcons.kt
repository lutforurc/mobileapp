package com.example.cashbookbd.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/**
 * How many screens on show are drawn on the brand gradient under the status
 * bar. MainActivity reads [active] and makes the status-bar icons white while
 * it is true -- the one place that decides, so screens never fight over it.
 *
 * A count, not a flag: during a navigation crossfade the screen leaving and the
 * one arriving are both composed, and the leaving one must not switch the icons
 * back to dark on its way out while the arriving one still needs them white.
 */
object StatusBarOverGradient {
    private var count by mutableIntStateOf(0)

    val active: Boolean get() = count > 0

    internal fun enter() { count++ }
    internal fun leave() { if (count > 0) count-- }
}

/**
 * Asks for white status-bar icons while the calling screen is composed. For
 * anything drawn on the brand gradient under the status bar -- the sign-in hero
 * and the shell's top bar -- where the light theme's dark icons would vanish.
 */
@Composable
fun LightStatusBarIcons() {
    DisposableEffect(Unit) {
        StatusBarOverGradient.enter()
        onDispose { StatusBarOverGradient.leave() }
    }
}
