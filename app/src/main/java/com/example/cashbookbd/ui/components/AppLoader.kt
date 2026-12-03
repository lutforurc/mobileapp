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
import androidx.compose.animation.core.FastOutSlowInEasing

/*
 * ⚠️ THE APP'S ONLY SPINNER (owner, 2026-12-03). `scripts/design-check` fails
 * on a raw Material `CircularProgressIndicator(` anywhere else.
 *
 * It is the logo in motion. The logo is a ring of eight places round an empty
 * centre: seven ledger cells and, in the C's mouth, the coin. The coin travels
 * clockwise round the ring, and one after another each cell steps into the place the
 * coin has just left -- so every cell in turn moves towards its neighbour.
 * The start-up splash (src/brandmark/res/drawable/splash_mark.xml) moves the
 * same way.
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
    // Eight steps a round, 200ms each: in step s the coin goes one place on,
    // clockwise, and the cell that was there steps back into the coin's old place.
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
        val t = FastOutSlowInEasing.transform((phase - step).coerceIn(0f, 1f))
        val coinFrom = CoinHome + step
        val coinTo = coinFrom + 1
        fun between(a: Offset, b: Offset) = Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
        // The six cells that stay put this step, then the one that is stepping.
        for (i in Ring.indices) {
            val index = coinTo + 1 + i
            if (i >= Ring.size - 2) break
            drawRoundRect(color, place(index), Size(cell, cell), CornerRadius(4f * unit))
        }
        drawRoundRect(color, between(place(coinTo), place(coinFrom)), Size(cell, cell), CornerRadius(4f * unit))
        val coin = between(place(coinFrom), place(coinTo))
        drawCircle(BrandSheet.Orange, radius = 8.5f * unit, center = Offset(coin.x + cell / 2f, coin.y + cell / 2f))
    }
}
