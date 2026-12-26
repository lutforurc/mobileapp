package com.example.cashbookbd.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * The web dashboard's sparkline, drawn natively: a monotone cubic spline
 * (Fritsch–Carlson tangents — zero at direction changes, clamped to 3× the
 * smaller neighbouring slope) so spiky series don't overshoot, and a dot on
 * the last point — a bare line, no fill (design C has no gradients). A flat series
 * parks on the centre line; fewer than two points draws nothing.
 */
@Composable
fun Sparkline(
    values: List<Double>,
    color: Color,
    modifier: Modifier = Modifier,
) {
    if (values.size < 2) return
    // Unsized callers still get a visible curve; a caller's own width/height wins.
    Canvas(modifier = modifier.fillMaxWidth().defaultMinSize(minHeight = 24.dp)) {
        val w = size.width
        val h = size.height
        // The web pads 3 of its 28 viewBox units top and bottom.
        val pad = h * (3f / 28f)
        val min = values.min()
        val max = values.max()
        val range = max - min
        val n = values.size

        val xs = FloatArray(n) { i -> i * (w / (n - 1)) }
        val ys = FloatArray(n) { i ->
            if (range == 0.0) h / 2f
            else pad + (1f - ((values[i] - min) / range).toFloat()) * (h - 2 * pad)
        }

        drawPath(
            path = monotonePath(List(n) { Offset(xs[it], ys[it]) }),
            color = color,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawCircle(color = color, radius = 2.5.dp.toPx(), center = Offset(xs[n - 1], ys[n - 1]))
    }
}
