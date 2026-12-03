package com.example.cashbookbd.ui.login

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.ui.components.LightStatusBarIcons
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.LocalAppColors
import com.example.cashbookbd.ui.theme.SheetShape
import com.example.cashbookbd.ui.theme.appColors

/**
 * The frame of every signed-out screen (sign in, register, forgot password),
 * design C: a solid `heroZone` on top carrying [hero], and the form ([content])
 * on the `authSheet` with [SheetShape] below it. The whole thing scrolls, and
 * shrinks its viewport for the keyboard, so every field stays reachable.
 *
 * Its own frame rather than the shell's HeroSheet: there is no top bar here, so
 * the zone runs under the status bar, and the screen owns its snackbars.
 *
 * @param heroFills `true` (sign in): the sheet is only as tall as its form and
 *   sits at the bottom -- the thumb half -- while the zone takes what is left.
 *   `false`: the zone is as tall as its title and the sheet fills the rest.
 * @param backdrop drawn in the zone behind [hero]; size it with
 *   `Modifier.matchParentSize()`.
 */
@Composable
fun AuthScaffold(
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    heroFills: Boolean = false,
    backdrop: @Composable BoxScope.() -> Unit = {},
    hero: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.appColors
    // The zone is dark in both themes and runs under the status bar.
    LightStatusBarIcons()

    Scaffold(
        modifier = modifier,
        snackbarHost = {
            SnackbarHost(snackbarHostState, Modifier.navigationBarsPadding().imePadding())
        },
        containerColor = colors.heroZone,
        // The zone runs under the status bar, the sheet under the navigation
        // bar; each insets its own content.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(innerPadding).imePadding()) {
            // Measured inside imePadding: with the keyboard up the zone gives
            // way and the sheet rises above the keys, so the fields being typed
            // into stay in view (owner, 2026-12-03 -- the keyboard hid them).
            val viewport = constraints.maxHeight
            Layout(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                content = {
                    Box(propagateMinConstraints = true) {
                        backdrop()
                        CompositionLocalProvider(LocalContentColor provides colors.onHeroZone) {
                            Column(
                                modifier = Modifier
                                    .statusBarsPadding()
                                    .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 28.dp),
                                content = hero,
                            )
                        }
                    }
                    // authSheet is not a ColorScheme role, so the ink is named.
                    Surface(
                        shape = SheetShape,
                        color = colors.authSheet,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) {
                        // Everything on the sheet that draws a field fill (inputs,
                        // OTP boxes) takes the sheet's own, so no field is restyled
                        // elsewhere. A dialog opened from inside [content] would
                        // inherit it too -- none is today.
                        CompositionLocalProvider(
                            LocalAppColors provides colors.copy(fieldFill = colors.authFieldFill),
                        ) {
                            Column(
                                modifier = Modifier
                                    .navigationBarsPadding()
                                    .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 12.dp),
                                content = content,
                            )
                        }
                    }
                },
            ) { measurables, constraints ->
                // One part takes its natural height; the other fills what is
                // left of the screen (and never less than its own content).
                val width = Constraints.fixedWidth(constraints.maxWidth)
                val natural = measurables[if (heroFills) 1 else 0].measure(width)
                val filling = measurables[if (heroFills) 0 else 1].measure(
                    width.copy(minHeight = (viewport - natural.height).coerceAtLeast(0)),
                )
                val zone = if (heroFills) filling else natural
                val sheet = if (heroFills) natural else filling
                layout(constraints.maxWidth, zone.height + sheet.height) {
                    zone.place(0, 0)
                    sheet.place(0, zone.height)
                }
            }
        }
    }
}

/** The zone's title and the line under it, in the zone's inks. */
@Composable
fun AuthTitle(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = AppFontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.appColors.onHeroZoneMuted,
        )
    }
}
