package com.example.cashbookbd.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

/**
 * Maps one [BrandPalette] onto Material's ColorScheme.
 *
 * Every surface role is filled in from the palette — including the
 * `surfaceContainer*` family, which is what `Card`, `DropdownMenu` and
 * `AlertDialog` actually draw with. Left unset they fall back to M3's baseline
 * (a purple-tinted grey), which is how a card can end up ignoring the brand.
 *
 * The light and dark builders differ only in the few roles not set here
 * (scrims, inverse colours), so both themes are the same mapping applied to a
 * different [BrandPalette].
 */
private fun schemeOf(p: BrandPalette, dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = p.primary,
        onPrimary = p.onPrimary,
        primaryContainer = p.primaryContainer,
        onPrimaryContainer = p.onPrimaryContainer,
        secondary = p.secondary,
        onSecondary = p.onSecondary,
        secondaryContainer = p.secondaryContainer,
        onSecondaryContainer = p.onSecondaryContainer,
        tertiary = p.tertiary,
        onTertiary = p.onTertiary,
        tertiaryContainer = p.tertiaryContainer,
        onTertiaryContainer = p.onTertiaryContainer,
        background = p.screen,
        onBackground = p.onScreen,
        surface = p.card,
        onSurface = p.onCard,
        surfaceVariant = p.cardMuted,
        onSurfaceVariant = p.onCardMuted,
        surfaceTint = p.primary,
        outline = p.outline,
        outlineVariant = p.outlineVariant,
        error = p.accents.red,
        onError = BrandSheet.White,
        // The surfaces Cards and menus actually paint with, stepping up in
        // lightness so nested surfaces (card > row > chip) read without borders.
        surfaceContainerLowest = p.card,
        surfaceContainerLow = p.card,
        surfaceContainer = p.card,
        surfaceContainerHigh = p.cardRow,
        surfaceContainerHighest = p.cardRaised,
        surfaceBright = p.cardRaised,
        surfaceDim = p.screen,
        // The inverse roles paint snackbars ("Saved", a server's refusal and its
        // "Why did this fail?"). Left to M3 they were its lavender with a purple
        // link on every theme -- on the navy of Modern a pale slab from another
        // app. Dark themes: the raised card with the card's ink and the
        // palette's link colour; light: the brand ink with white on it.
        inverseSurface = if (dark) p.cardRaised else BrandSheet.Ink,
        inverseOnSurface = if (dark) p.onCard else BrandSheet.White,
        inversePrimary = if (dark) p.primary else BrandSheet.TealTint,
    )
}

/** One look, built once so reading a token costs nothing at recomposition. */
private class Look(val palette: BrandPalette, dark: Boolean) {
    val scheme = schemeOf(palette, dark)
    val colors = appColorsOf(palette)
}

private val ModernLook = Look(ModernPalette, dark = true)
private val ClassicLook = Look(ClassicLightPalette, dark = false)
private val DarkLook = Look(DarkPalette, dark = true)

/**
 * The app's theme. Android 12+ dynamic colour is deliberately not offered: the
 * brand colours are fixed, and letting the system derive them from the
 * wallpaper is what once turned the buttons and headers blue.
 */
@Composable
fun CashBookbdTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    /** Light rather than Modern: the web's classic neutrals; dark has one form. */
    classic: Boolean = false,
    /**
     * The user's own colours for the mode on screen (api a7484e3e), laid over
     * the shipped palette — null or empty leaves the palette exactly as built,
     * on the pre-computed fast path. Passed in rather than read here, so the
     * theme layer stays free of session plumbing (previews pass nothing).
     */
    userTheme: com.example.cashbookbd.session.UserThemeMode? = null,
    content: @Composable () -> Unit
) {
    val custom = userTheme?.takeUnless { it.isEmpty }
    val look = when {
        darkTheme -> DarkLook
        classic -> ClassicLook
        else -> ModernLook
    }
    val palette = if (custom == null) {
        look.palette
    } else {
        androidx.compose.runtime.remember(look, custom) { look.palette.withUserColors(custom) }
    }
    val colors = if (custom == null) {
        look.colors
    } else {
        androidx.compose.runtime.remember(palette) { appColorsOf(palette) }
    }
    val scheme = if (custom == null) {
        look.scheme
    } else {
        androidx.compose.runtime.remember(palette, darkTheme, classic) { schemeOf(palette, darkTheme || !classic) }
    }

    CompositionLocalProvider(
        LocalBrandPalette provides palette,
        LocalAppColors provides colors,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = Typography,
            // Every Material component (cards, menus, dialogs, date pickers,
            // sheets) draws from these slots — mapping them all to [AppShape]
            // is what gives the whole app the single shared corner radius.
            shapes = Shapes(
                // Menus -- a dropdown's open list -- draw from extraSmall:
                // design C's small corner (SmallShape in Shape.kt).
                extraSmall = SmallShape,
                small = AppShape,
                medium = AppShape,
                large = AppShape,
                extraLarge = AppShape,
            ),
            content = content,
        )
    }
}
