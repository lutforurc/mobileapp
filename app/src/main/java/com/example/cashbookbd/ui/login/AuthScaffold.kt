package com.example.cashbookbd.ui.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.example.cashbookbd.ui.components.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.ui.components.LightStatusBarIcons
import com.example.cashbookbd.ui.components.LocalFieldOutlined
import com.example.cashbookbd.ui.components.Text
import androidx.compose.ui.graphics.compositeOver
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.CashBookbdTheme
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
 * @param heroFills `true` (sign in): the zone fills the whole screen and the
 *   form floats on it as a band in the middle, blue above and below (owner's
 *   sketch, 2026-12-04: pinned to the bottom it looked bad); [hero] sits just
 *   above the band and [backdrop] fills the whole page behind it.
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
                    val heroColumn = @Composable {
                        CompositionLocalProvider(LocalContentColor provides colors.onHeroZone) {
                            Column(
                                modifier = Modifier
                                    .statusBarsPadding()
                                    .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 28.dp),
                                content = hero,
                            )
                        }
                    }
                    Box(propagateMinConstraints = true) {
                        backdrop()
                        if (!heroFills) heroColumn()
                    }
                    // authSheet is not a ColorScheme role, so the ink is named.
                    // Floating (sign in): a solid card from edge to edge that
                    // belongs to the page behind it -- the zone's own blue, one
                    // step lighter, with everything on it drawn for a dark
                    // surface (owner, 2026-12-04: a white or grey card did not
                    // sit with the blue). It covers the backdrop where they cross.
                    Surface(
                        shape = SheetShape,
                        color = if (heroFills) {
                            colors.onHeroZone.copy(alpha = CARD_LIFT).compositeOver(colors.heroZone)
                        } else {
                            colors.authSheet
                        },
                        contentColor = if (heroFills) colors.onHeroZone else MaterialTheme.colorScheme.onSurface,
                    ) {
                        // Everything on the sheet that draws a field fill (inputs,
                        // OTP boxes) takes the sheet's own, so no field is restyled
                        // elsewhere. A dialog opened from inside [content] would
                        // inherit it too -- none is today.
                        val body = @Composable {
                            Column {
                                // Floating: a teal edge on top, the tallest bar's colour,
                                // so the card reads as part of the brand.
                                if (heroFills) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(ACCENT_EDGE)
                                            .background(MaterialTheme.colorScheme.tertiary),
                                    )
                                }
                                Column(
                                    modifier = if (heroFills) {
                                        Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 28.dp)
                                    } else {
                                        Modifier
                                            .navigationBarsPadding()
                                            .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 12.dp)
                                    },
                                    content = content,
                                )
                            }
                        }
                        if (heroFills) {
                            // The dark theme's components, on the zone's inks: white
                            // text, see-through fields, the brand teal for the action.
                            val teal = MaterialTheme.colorScheme.tertiary
                            CashBookbdTheme(darkTheme = true) {
                                val onCard = MaterialTheme.appColors.copy(
                                    fieldFill = colors.onHeroZone.copy(alpha = FIELD_LIFT),
                                    action = colors.onHeroZone,
                                    actionInk = colors.onHeroZone,
                                    buttonFill = teal,
                                    text = colors.onHeroZone,
                                    textMuted = colors.onHeroZoneMuted,
                                )
                                // Labels and icons in the zone's ink too: the dark
                                // scheme's greys were dim on this blue.
                                val scheme = MaterialTheme.colorScheme.copy(
                                    onSurface = colors.onHeroZone,
                                    onSurfaceVariant = colors.onHeroZoneMuted,
                                )
                                MaterialTheme(colorScheme = scheme) {
                                    CompositionLocalProvider(
                                        LocalAppColors provides onCard,
                                        LocalContentColor provides colors.onHeroZone,
                                    ) { body() }
                                }
                            }
                        } else {
                            CompositionLocalProvider(
                                LocalAppColors provides colors.copy(fieldFill = colors.authFieldFill),
                            ) { body() }
                        }
                    }
                    // Floating: the hero is its own part, centred in the blue above the band.
                    if (heroFills) heroColumn()
                },
            ) { measurables, constraints ->
                // One part takes its natural height; the other fills what is
                // left of the screen (and never less than its own content).
                val width = Constraints.fixedWidth(constraints.maxWidth)
                if (heroFills) {
                    // The form keeps its own height and sits a little below
                    // centre, never over the logo; the zone is the whole page,
                    // and the logo sits centred across, close above the form
                    // (owner, 2026-12-04).
                    val sheet = measurables[1].measure(width)
                    val logo = measurables[2].measure(Constraints(maxWidth = constraints.maxWidth))
                    val top = maxOf(logo.height, ((viewport - sheet.height) * SHEET_TOP_BIAS).toInt())
                    val total = maxOf(viewport, top + sheet.height)
                    // The zone and its backdrop fill the whole page; the solid
                    // card covers whatever runs behind it.
                    val zone = measurables[0].measure(Constraints.fixed(constraints.maxWidth, total))
                    layout(constraints.maxWidth, total) {
                        zone.place(0, 0)
                        sheet.place(0, top)
                        // Just above the card: only the hero's own bottom padding between them.
                        logo.place((constraints.maxWidth - logo.width) / 2, top - logo.height)
                    }
                } else {
                    val zone = measurables[0].measure(width)
                    val sheet = measurables[1].measure(
                        width.copy(minHeight = (viewport - zone.height).coerceAtLeast(0)),
                    )
                    layout(constraints.maxWidth, zone.height + sheet.height) {
                        zone.place(0, 0)
                        sheet.place(0, zone.height)
                    }
                }
            }
        }
    }
}

/** Share of the free height that goes above the sign-in form (0.5 = dead centre). */
private const val SHEET_TOP_BIAS = 0.5f

/** How far the floating sign-in card is lifted from the zone's blue toward its ink. */
private const val CARD_LIFT = 0.10f

/** The same lift again for a field on that card. */
private const val FIELD_LIFT = 0.12f

/** The floating sign-in card's teal top edge. */
private val ACCENT_EDGE = 4.dp


/**
 * The inputs of the floating sign-in card: on its blue they are drawn as the
 * app's light fields in their outlined look -- a soft tint inside the action ring,
 * dark ink -- like a focused field inside the app (owner's sample, 2026-12-04).
 */
@Composable
fun AuthCardFields(content: @Composable () -> Unit) {
    CashBookbdTheme(darkTheme = false) {
        // The outlined field fills with `card`; here that is the soft sheet tint,
        // because pure white glared on the blue card (owner, 2026-12-04).
        val colors = MaterialTheme.appColors
        CompositionLocalProvider(
            LocalFieldOutlined provides true,
            // Halfway back to white: the full tint read as grey (owner, same day).
            LocalAppColors provides colors.copy(
                card = androidx.compose.ui.graphics.lerp(colors.authSheet, colors.card, 0.5f),
            ),
            content = content,
        )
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
