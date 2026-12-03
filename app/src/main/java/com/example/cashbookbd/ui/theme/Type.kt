package com.example.cashbookbd.ui.theme

import android.os.Build
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.example.cashbookbd.R

/**
 * The app's type scale — one bundled face, Material's sizes, Bangla-safe
 * line heights and no tracking.
 *
 * **Face.** Noto Sans Bengali (variable, OFL — docs/licenses) is bundled in
 * `res/font`, so Bangla looks the same on every phone instead of whatever the
 * manufacturer shipped. The same file carries Latin and ৳, and its digits are
 * tabular in both scripts (every Bangla digit one width, every Latin digit one
 * width), so amounts line up in columns and a hero figure does not jitter as it
 * changes — no font feature needed. The four weights the app uses are real
 * instances of the variable font, not synthesised bold. Variable fonts need
 * API 26; on 24–25 the system face is used.
 *
 * **Line height.** The face's natural line is 1.32em — Bangla needs the room
 * for its headline (matra) above and conjuncts and vowel signs below. Every
 * style is at least that, or stacked lines clip each other.
 *
 * **Tracking.** Zero everywhere. Bangla and English share these styles, and
 * letter spacing — negative or positive — pulls Bangla conjuncts and the
 * headline apart.
 *
 * **Sizes.** Material's, with two exceptions: the top-bar title is 20sp, and
 * nothing is under 12sp (labelSmall is 12, not Material's 11). Hero figures:
 * [Typography.displaySmall] (36/48); for a 40sp hero copy it with
 * `fontSize = 40.sp, lineHeight = 54.sp`. Any `.copy(fontSize = …)` must carry
 * a line height of at least 1.32x with it.
 *
 * Titles are semi-bold, so a screen title, a card title and a section title
 * carry the page without help from colour.
 */
private val AppFontFamily: FontFamily =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        FontFamily(
            listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { weight ->
                Font(
                    resId = R.font.noto_sans_bengali,
                    weight = weight,
                    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
                )
            },
        )
    } else {
        FontFamily.Default
    }

private val Base = Typography()

/** The shared face, no tracking, and the given line height (kept if not given). */
private fun TextStyle.app(lineHeight: TextUnit = this.lineHeight) =
    copy(fontFamily = AppFontFamily, letterSpacing = 0.sp, lineHeight = lineHeight)

private fun TextStyle.title() = app().copy(fontWeight = AppFontWeight.SemiBold)

val Typography = Typography(
    // The large styles: Material's line heights (1.12–1.29x) are too tight for
    // Bangla, so they are opened to 1.32x or more.
    displayLarge = Base.displayLarge.app(lineHeight = 76.sp),      // 57
    displayMedium = Base.displayMedium.app(lineHeight = 60.sp),    // 45
    displaySmall = Base.displaySmall.app(lineHeight = 48.sp),      // 36 — the hero figure
    headlineLarge = Base.headlineLarge.app(lineHeight = 44.sp),    // 32
    headlineMedium = Base.headlineMedium.app(lineHeight = 38.sp),  // 28
    headlineSmall = Base.headlineSmall.app(),                      // 24/32
    // The top bar's title: a step down from Material's 22sp and semi-bold, so
    // it reads as a title rather than as large body text.
    titleLarge = Base.titleLarge.title().copy(fontSize = 20.sp, lineHeight = 28.sp),
    titleMedium = Base.titleMedium.title(),                        // 16/24
    titleSmall = Base.titleSmall.title(),                          // 14/20
    bodyLarge = Base.bodyLarge.app(),                              // 16/24
    bodyMedium = Base.bodyMedium.app(),                            // 14/20
    bodySmall = Base.bodySmall.app(),                              // 12/16
    labelLarge = Base.labelLarge.app(),                            // 14/20
    labelMedium = Base.labelMedium.app(),                          // 12/16
    // Material's 11sp is too small for Bangla; 12 is the floor.
    labelSmall = Base.labelSmall.app().copy(fontSize = 12.sp),     // 12/16
)
