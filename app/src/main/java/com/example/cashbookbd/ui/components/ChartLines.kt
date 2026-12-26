package com.example.cashbookbd.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/*
 * How every line chart in the app is drawn, as on the web: a smooth, round-ended
 * line with nothing filled under it, over a dashed grid.
 */

/** One series through [pts]; a lone point is a dot, as it has no line. */
internal fun DrawScope.drawSmoothLine(pts: List<Offset>, color: Color) {
    if (pts.size == 1) drawCircle(color, 3.dp.toPx(), pts[0])
    else drawPath(
        monotonePath(pts),
        color,
        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

/** A dashed level line across the plot, from [left] to the right edge. */
internal fun DrawScope.drawGridLine(color: Color, y: Float, left: Float = 0f) = drawLine(
    color, Offset(left, y), Offset(size.width, y), strokeWidth = 1.dp.toPx(),
    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
)

/** The plain four-band grid of a chart whose scale is written above it. */
internal fun DrawScope.drawQuarterGrid(color: Color) {
    for (i in 0..4) drawGridLine(color, size.height * i / 4f)
}

/** Round figures for a money axis, 0 up to at least [max]: 0, 2,00,000 … 10,00,000. */
internal fun chartTicks(max: Double): List<Double> {
    if (max <= 0) return listOf(0.0, 1.0)
    val rough = max / 5
    val unit = 10.0.pow(floor(log10(rough)))
    val step = listOf(1.0, 2.0, 5.0, 10.0).first { it * unit >= rough * 0.999999 } * unit
    return (0..ceil(max / step - 1e-6).toInt()).map { it * step }
}

/** A smooth path through [pts] that never overshoots between them (Fritsch-Carlson). */
internal fun monotonePath(pts: List<Offset>): Path {
    val path = Path()
    if (pts.isEmpty()) return path
    path.moveTo(pts[0].x, pts[0].y)
    if (pts.size == 1) return path
    val n = pts.size
    val dx = FloatArray(n - 1) { pts[it + 1].x - pts[it].x }
    val slope = FloatArray(n - 1) { if (dx[it] == 0f) 0f else (pts[it + 1].y - pts[it].y) / dx[it] }
    val tangent = FloatArray(n)
    tangent[0] = slope[0]
    tangent[n - 1] = slope[n - 2]
    for (i in 1 until n - 1) {
        tangent[i] = if (slope[i - 1] * slope[i] <= 0f) 0f else (slope[i - 1] + slope[i]) / 2f
    }
    for (i in 0 until n - 1) {
        if (slope[i] == 0f) {
            tangent[i] = 0f
            tangent[i + 1] = 0f
        } else {
            val a = tangent[i] / slope[i]
            val b = tangent[i + 1] / slope[i]
            val s = a * a + b * b
            if (s > 9f) {
                val t = 3f / kotlin.math.sqrt(s)
                tangent[i] = t * a * slope[i]
                tangent[i + 1] = t * b * slope[i]
            }
        }
    }
    for (i in 0 until n - 1) {
        val third = dx[i] / 3f
        path.cubicTo(
            pts[i].x + third, pts[i].y + tangent[i] * third,
            pts[i + 1].x - third, pts[i + 1].y - tangent[i + 1] * third,
            pts[i + 1].x, pts[i + 1].y,
        )
    }
    return path
}
