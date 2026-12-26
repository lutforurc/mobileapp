package com.example.cashbookbd.ui.hrm.attendance

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.core.LocalDigits
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.components.drawQuarterGrid
import com.example.cashbookbd.ui.components.drawSmoothLine
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors

/**
 * The Analytics tab's charts (web AttendanceDeviceAnalytics.tsx:117-198), drawn
 * on a Canvas as Business Insights draws its own.
 */
class ChartLine(val label: String, val color: Color, val values: List<Int>)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChartLegend(lines: List<Pair<String, Color>>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        lines.forEach { (label, color) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(10.dp).background(color, CircleShape))
                Text(label, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/**
 * One smooth line per series, nothing filled under it. The curve is monotone (Fritsch-Carlson, as ApexCharts'
 * "monotoneCubic"), so it never rises above a real count or dips below zero
 * between points. Tap a point to read every series' figure there.
 */
@Composable
fun SmoothLineChart(labels: List<String>, lines: List<ChartLine>, height: Dp = 180.dp) {
    val grid = MaterialTheme.appColors.gridLine
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val n = labels.size
    val max = lines.flatMap { it.values }.maxOrNull()?.takeIf { it > 0 } ?: 1
    // A nice top for the scale: 1, 2, 5 × 10^k at or above the highest count.
    val top = niceTop(max)
    var picked by remember(labels, lines) { mutableStateOf<Int?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (lines.size > 1) ChartLegend(lines.map { it.label to it.color })
        Row(Modifier.fillMaxWidth()) {
            Text(LocalDigits.of(top.toString()), style = MaterialTheme.typography.labelSmall, color = muted, modifier = Modifier.weight(1f))
            picked?.let { i ->
                Text(
                    LocalDigits.of(labels.getOrElse(i) { "" } + ": " + lines.joinToString(" · ") { l ->
                        (if (lines.size > 1) l.label + " " else "") + l.values.getOrElse(i) { 0 }
                    }),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = AppFontWeight.SemiBold,
                )
            }
        }
        Canvas(
            Modifier.fillMaxWidth().height(height).pointerInput(labels, lines) {
                detectTapGestures { pos ->
                    if (n > 0) {
                        val step = if (n > 1) size.width.toFloat() / (n - 1) else 0f
                        val i = if (n > 1) Math.round(pos.x / step).coerceIn(0, n - 1) else 0
                        picked = if (picked == i) null else i
                    }
                }
            },
        ) {
            val w = size.width
            val h = size.height
            drawQuarterGrid(grid)
            if (n == 0) return@Canvas
            val step = if (n > 1) w / (n - 1) else 0f
            fun x(i: Int) = if (n > 1) step * i else w / 2
            fun y(v: Int) = h - (v.toFloat() / top) * h
            picked?.let { i -> drawLine(grid, Offset(x(i), 0f), Offset(x(i), h), strokeWidth = 2f) }
            lines.forEach { line ->
                val pts = (0 until n).map { i -> Offset(x(i), y(line.values.getOrElse(i) { 0 })) }
                drawSmoothLine(pts, line.color)
                picked?.let { i -> pts.getOrNull(i)?.let { drawCircle(line.color, 4.dp.toPx(), it) } }
            }
        }
        // First, middle and last label under the chart.
        if (n > 0) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(0, n / 2, n - 1).distinct().forEach { i ->
                    Text(LocalDigits.of(labels[i]), style = MaterialTheme.typography.labelSmall, color = muted)
                }
            }
        }
    }
}

private fun niceTop(max: Int): Int {
    var unit = 1
    while (true) {
        for (m in intArrayOf(1, 2, 5)) if (m * unit >= max) return m * unit
        unit *= 10
    }
}

/**
 * The week's commands as solid slices with a gap between them, the total in the
 * middle and each count beside its name (web AttendanceDeviceAnalytics.tsx:158-198).
 */
@Composable
fun CommandDonut(parts: List<Triple<String, Color, Int>>, totalLabel: String) {
    val total = parts.sumOf { it.third }
    val gap = MaterialTheme.colorScheme.surface
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.size(140.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(140.dp)) {
                val stroke = 24.dp.toPx()
                val d = size.minDimension - stroke
                val topLeft = Offset((size.width - d) / 2, (size.height - d) / 2)
                var start = -90f
                parts.forEach { (_, color, v) ->
                    if (total <= 0 || v <= 0) return@forEach
                    val sweep = v.toFloat() / total * 360f
                    drawArc(color, start, sweep, useCenter = false, topLeft = topLeft, size = Size(d, d), style = Stroke(width = stroke))
                    if (parts.count { it.third > 0 } > 1) {
                        drawArc(gap, start + sweep - 1.5f, 1.5f, useCenter = false, topLeft = topLeft, size = Size(d, d), style = Stroke(width = stroke))
                    }
                    start += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(LocalDigits.of(total.toString()), style = MaterialTheme.typography.titleLarge, fontWeight = AppFontWeight.SemiBold)
                Text(totalLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            parts.forEach { (label, color, v) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(10.dp).background(color, CircleShape))
                    Text(label, style = MaterialTheme.typography.bodySmall)
                    Text(LocalDigits.of(v.toString()), style = MaterialTheme.typography.bodySmall, fontWeight = AppFontWeight.SemiBold)
                }
            }
        }
    }
}

/** Present against active, as the web's thin bar (web AttendanceDeviceAnalytics.tsx:399-405). */
@Composable
fun PresentBar(present: Int, active: Int) {
    val part = if (active > 0) (present.toFloat() / active).coerceIn(0f, 1f) else 0f
    val track = MaterialTheme.appColors.gridLine
    val fill = MaterialTheme.appColors.success
    Canvas(Modifier.fillMaxWidth().height(10.dp)) {
        val r = androidx.compose.ui.geometry.CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = r)
        if (part > 0f) drawRoundRect(fill, size = Size(size.width * part, size.height), cornerRadius = r)
    }
}
