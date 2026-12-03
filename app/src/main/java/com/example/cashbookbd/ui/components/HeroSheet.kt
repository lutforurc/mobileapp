package com.example.cashbookbd.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import kotlin.math.roundToInt
import androidx.compose.ui.draw.clip
import com.example.cashbookbd.ui.theme.SheetShape
import com.example.cashbookbd.ui.theme.appColors

/**
 * Design C's screen frame: a solid blue zone holding [hero] (one big figure, or
 * a subtitle under the top bar's title), then the white sheet with [SheetShape]
 * top corners filling the rest with [content].
 *
 * The shell's top bar is the same `heroZone` colour, so the hero continues it
 * with no seam. Call it as the screen's outermost element, edge to edge — no
 * padding around it. The shell already puts every screen on a sheet; this one
 * paints its blue zone square over that sheet's top, where the shell's rounded
 * corners are blue on blue and so invisible, then draws the one visible sheet
 * below the hero. Padding inside [hero] and [content] is the caller's.
 *
 * The hero collapses: scrolling the content up first slides the blue zone away
 * so the sheet takes the whole screen, and scrolling back to the top brings it
 * down again (owner's request 2026-12-03 — with the hero fixed, too little of
 * the data fitted). It needs nothing from the caller: any `verticalScroll` or
 * lazy list inside [content] drives it through nested scrolling.
 */
@Composable
fun HeroSheet(
    modifier: Modifier = Modifier,
    hero: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.appColors
    // How far the hero has slid up, in px: 0 (fully shown) down to -heroHeight.
    var offset by remember { mutableFloatStateOf(0f) }
    var heroHeight by remember { mutableFloatStateOf(0f) }
    val connection = remember {
        object : NestedScrollConnection {
            // Finger moving up: the hero leaves before the content scrolls.
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y >= 0f) return Offset.Zero
                val next = (offset + available.y).coerceIn(-heroHeight, 0f)
                val used = next - offset
                offset = next
                return Offset(0f, used)
            }

            // Finger moving down: the hero returns only once the content is at its top.
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y <= 0f) return Offset.Zero
                val next = (offset + available.y).coerceIn(-heroHeight, 0f)
                val used = next - offset
                offset = next
                return Offset(0f, used)
            }
        }
    }
    Layout(
        modifier = modifier
            .fillMaxSize()
            .background(colors.heroZone)
            .clipToBounds()
            .nestedScroll(connection),
        content = {
            CompositionLocalProvider(LocalContentColor provides colors.onHeroZone) {
                Column(modifier = Modifier.fillMaxWidth(), content = hero)
            }
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(SheetShape)
                        .background(MaterialTheme.colorScheme.surface),
                    content = content,
                )
            }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val heroPlaceable = measurables[0].measure(loose)
        heroHeight = heroPlaceable.height.toFloat()
        val shift = offset.coerceIn(-heroHeight, 0f).roundToInt()
        val sheetTop = (heroPlaceable.height + shift).coerceAtLeast(0)
        val sheetHeight = (constraints.maxHeight - sheetTop).coerceAtLeast(0)
        val sheetPlaceable = measurables[1].measure(
            constraints.copy(minHeight = sheetHeight, maxHeight = sheetHeight),
        )
        layout(constraints.maxWidth, constraints.maxHeight) {
            heroPlaceable.place(0, shift)
            sheetPlaceable.place(0, sheetTop)
        }
    }
}
