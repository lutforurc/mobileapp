package com.example.cashbookbd.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.ui.graphics.drawscope.rotate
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
 * It is the logo, spinning: the seven ledger cells that form the "C" turn as
 * one, fading from head to tail, and the coin in the C's mouth pulses. The same drawing as
 * docs/design/logo/logo.svg, on its 64-unit grid.
 */

/** The seven cells of the "C" from head to tail: the top of its mouth round to the bottom. */
private val LoaderCells = listOf(2 to 0, 1 to 0, 0 to 0, 0 to 1, 0 to 2, 1 to 2, 2 to 2)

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
    // The whole mark turns, one round every 1.2s (owner, 2026-12-03: a spinner
    // should spin); the coin breathes as it goes.
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing)),
        label = "angle",
    )
    val coin by transition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
        label = "coin",
    )
    Canvas(
        modifier
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }
            .size(40.dp),
    ) {
        // 0.82: a turning square needs a little room at its corners.
        val side = min(size.width, size.height) * 0.82f
        val unit = side / 56f // the mark spans 4..60 of the logo's 64 grid
        val left = (size.width - side) / 2f
        val top = (size.height - side) / 2f
        val cell = 16f * unit
        rotate(angle) {
            LoaderCells.forEachIndexed { i, (col, row) ->
                // A fixed fade along the C, strongest at the leading cell: as the
                // mark turns it reads as a head with a tail, like any spinner.
                drawRoundRect(
                    color = color.copy(alpha = color.alpha * (1f - i * 0.1f)),
                    topLeft = Offset(left + col * 20f * unit, top + row * 20f * unit),
                    size = Size(cell, cell),
                    cornerRadius = CornerRadius(4f * unit),
                )
            }
            drawCircle(
                color = BrandSheet.Orange,
                radius = 9f * unit * coin,
                center = Offset(left + 44f * unit, top + 28f * unit),
            )
        }
    }
}
