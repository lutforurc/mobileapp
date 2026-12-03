package com.example.cashbookbd.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * The app's type scale — Material's sizes and line heights, re-tracked.
 *
 * Material's baseline spreads its small styles wide (0.4–0.5sp on body and
 * labels). On a screen that is mostly figures, labels and table cells that
 * reads as loose and airy, and it pulls Bangla conjuncts apart. So body text is
 * set solid (0sp), labels keep a hair of tracking, and the large styles close
 * up slightly, the way large type should. Titles are semi-bold, so a screen
 * title, a card title and a section title carry the page without help from
 * colour.
 *
 * Sizes and line heights are untouched on purpose: the fixed-height controls
 * (buttons, fields, table rows) are measured around them.
 */
private val Base = Typography()

private fun TextStyle.tracked(spacing: TextUnit) = copy(letterSpacing = spacing)

private fun TextStyle.title(spacing: TextUnit = 0.sp) =
    copy(fontWeight = AppFontWeight.SemiBold, letterSpacing = spacing)

val Typography = Typography(
    displayLarge = Base.displayLarge.tracked((-0.5).sp),
    displayMedium = Base.displayMedium.tracked((-0.5).sp),
    displaySmall = Base.displaySmall.tracked((-0.25).sp),
    headlineLarge = Base.headlineLarge.tracked((-0.25).sp),
    headlineMedium = Base.headlineMedium.tracked((-0.25).sp),
    headlineSmall = Base.headlineSmall.tracked((-0.2).sp),
    // The top bar's title: a step down from Material's 22sp and semi-bold, so
    // it reads as a title rather than as large body text.
    titleLarge = Base.titleLarge.title((-0.2).sp).copy(fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = Base.titleMedium.title(),
    titleSmall = Base.titleSmall.title(),
    bodyLarge = Base.bodyLarge.tracked(0.sp),
    bodyMedium = Base.bodyMedium.tracked(0.sp),
    bodySmall = Base.bodySmall.tracked(0.sp),
    labelLarge = Base.labelLarge.tracked(0.sp),
    labelMedium = Base.labelMedium.tracked(0.1.sp),
    labelSmall = Base.labelSmall.tracked(0.2.sp),
)
