package com.example.cashbookbd.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/**
 * The app's one corner radius. Inputs, buttons, menus, cards, dialogs, tiles,
 * thumbnails — every rectangular element draws with [AppShape], and Material's
 * own components get it through the `shapes` mapping in `Theme.kt`. Change the
 * number here and the whole app's corners change together.
 *
 * Deliberately round things (badges, pills, avatars) are the one exception —
 * they use `RoundedCornerShape(50)`/`CircleShape` because being round is their
 * meaning, not a styling choice.
 */
// Owner, 2026-12-07: square, like the controls and the cards. Dialogs keep [SheetCornerRadius].
val AppCornerRadius = 0.dp

/** The shape every rectangular element clips, fills and borders with. */
val AppShape = RoundedCornerShape(AppCornerRadius)

/**
 * The exception: things whose meaning is "round" — status pills, count badges,
 * progress bars, avatars. Named here so even the exception is one decision
 * rather than a `RoundedCornerShape(50)` written from memory in each screen.
 */
val PillShape = RoundedCornerShape(percent = 50)

/**
 * ⚠️ ONE CORNER FOR INPUTS, DROPDOWNS, CARDS AND BUTTONS (owner, 2026-12-03).
 * Change this number and all four change together, everywhere in the app:
 *  - inputs and dropdown fields  -> [com.example.cashbookbd.ui.components.FormFieldShape]
 *  - a dropdown's open list      -> Material's `extraSmall` slot (Theme.kt)
 *  - cards                       -> were here; square since 2026-12-07, see [CardShape]
 *  - buttons                     -> AppButtons
 * 16dp: design C ("thumb-first", owner's choice 2026-12-03) replaced the
 * earlier square (radius 0) decision. Everything else (dialogs, chips, tiles,
 * badges) keeps [AppCornerRadius] or [SmallCornerRadius].
 */
val BoxCornerRadius = 16.dp
val BoxShape = RoundedCornerShape(BoxCornerRadius)

/**
 * Inputs, dropdowns and buttons: square. Owner's decision 2026-12-03, after
 * seeing design C on the device -- the controls lose their rounding, while
 * the sheet and dialogs keep theirs (cards followed on 2026-12-07). Change it here and every control
 * follows.
 */
val ControlCornerRadius = 0.dp
val ControlShape = RoundedCornerShape(ControlCornerRadius)

/**
 * Cards: square, like the controls. Owner's decision 2026-12-07 ("no card
 * keeps a radius above 0"), replacing design C's 16dp card corner. Every card
 * -- the shared `Card` and the few drawn by hand -- takes [CardShape], so the
 * number here is the only place a card's corner is decided.
 */
val CardCornerRadius = 0.dp
val CardShape = RoundedCornerShape(CardCornerRadius)

/** Chips, icon tiles, a dropdown's open list: square too since 2026-12-07 (was design C's 12dp). */
val SmallCornerRadius = 0.dp
val SmallShape = RoundedCornerShape(SmallCornerRadius)

/**
 * Design C: the white sheet rising from below the blue zone. Top corners only
 * -- its bottom edge runs off the screen.
 */
val SheetCornerRadius = 28.dp
// Owner, 2026-12-03: the blue zone meets the sheet in a straight line, no rounded top corners.
// SheetCornerRadius still rounds the dialogs.
val SheetShape = RoundedCornerShape(0.dp)
