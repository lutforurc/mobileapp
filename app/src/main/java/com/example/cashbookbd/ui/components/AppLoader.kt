package com.example.cashbookbd.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.ui.theme.BrandSheet
import kotlin.math.min

/*
 * ⚠️ THE APP'S ONLY SPINNER (owner, 2026-12-03). `scripts/design-check` fails
 * on a raw Material `CircularProgressIndicator(` anywhere else.
 *
 * It is the logo in motion. The logo is a ring of eight places round an empty
 * centre: seven ledger cells and, in the C's mouth, the coin. The coin is the
 * ONLY thing that travels: steadily clockwise round the ring (down the right,
 * right-to-left along the bottom, up the left, LEFT-TO-RIGHT along the top).
 * The cell in its way shrinks out ahead of it and grows back in the place the
 * coin has just left -- so one cell after another takes its neighbour's place,
 * without ever sliding backwards against the coin. (Owner, 2026-12-03: a cell
 * sliding back read as the whole mark turning the wrong way.)
 * The start-up splash (src/brandmark/res/drawable/splash_mark.xml, written by
 * docs/design/logo/make_splash.py) moves the same way: change both together.
 */

/** The ring's eight places, clockwise from the top-left, as (column, row) of a 3x3 grid. */
private val Ring = listOf(0 to 0, 1 to 0, 2 to 0, 2 to 1, 2 to 2, 1 to 2, 0 to 2, 0 to 1)

/** Where the coin rests in the logo: the C's mouth. */
private const val CoinHome = 3

/**
 * "Something is loading." Sized by [modifier] (40dp when it says nothing, the
 * size Material's spinner had), so it drops in wherever that one was -- a
 * screen's centre, a button, the end of a field.
 *
 * @param color the cells' ink; pass the ink of whatever it sits on. The coin
 *   stays the brand orange.
 */
@Composable
fun AppLoader(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val transition = rememberInfiniteTransition(label = "loader")
    // Eight steps a round, 200ms each, at a steady speed: in step s the coin
    // goes one place on, clockwise. In the first half of the step the cell ahead
    // of it shrinks away; in the second half it grows back behind the coin.
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = Ring.size.toFloat(),
        animationSpec = infiniteRepeatable(tween(Ring.size * 200, easing = LinearEasing)),
        label = "phase",
    )
    Canvas(
        modifier
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }
            .size(40.dp),
    ) {
        val side = min(size.width, size.height)
        val unit = side / 56f // the mark spans 4..60 of the logo's 64 grid
        val left = (size.width - side) / 2f
        val top = (size.height - side) / 2f
        val cell = 16f * unit
        fun place(index: Int): Offset {
            val (col, row) = Ring[((index % Ring.size) + Ring.size) % Ring.size]
            return Offset(left + col * 20f * unit, top + row * 20f * unit)
        }
        val step = phase.toInt().coerceAtMost(Ring.size - 1)
        val t = (phase - step).coerceIn(0f, 1f)
        val coinFrom = CoinHome + step
        val coinTo = coinFrom + 1
        fun drawCell(at: Offset, scale: Float = 1f) {
            val inset = cell * (1f - scale) / 2f
            drawRoundRect(
                color,
                Offset(at.x + inset, at.y + inset),
                Size(cell * scale, cell * scale),
                CornerRadius(4f * unit * scale),
            )
        }
        // The six cells that stay put this step, then the one changing places.
        for (i in 2 until Ring.size) drawCell(place(coinFrom + i))
        if (t < 0.5f) drawCell(place(coinTo), 1f - 2f * t) else drawCell(place(coinFrom), 2f * t - 1f)
        val a = place(coinFrom)
        val b = place(coinTo)
        drawCircle(
            BrandSheet.Orange,
            radius = 8.5f * unit,
            center = Offset(a.x + (b.x - a.x) * t + cell / 2f, a.y + (b.y - a.y) * t + cell / 2f),
        )
    }
}
