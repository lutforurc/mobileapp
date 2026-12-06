package com.example.cashbookbd.ui.lpg

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.R
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.brand
import com.google.gson.JsonObject

/**
 * The LPG dashboard's five charts (web LpgDashboardCharts, 6 Dec 2026), from
 * GET lpg/dashboard's `charts`, drawn natively: the app has no chart library.
 * Bars are horizontal so a brand name reads in full on a phone.
 */
@Composable
internal fun LpgDashboardCharts(charts: JsonObject) {
    val series = MaterialTheme.brand.chartSeries
    val (c1, c2, c3) = Triple(series[0], series[1], series[2])

    val daily = charts.jObjs("daily")
    ChartCard(stringResource(R.string.lpg_chart_daily), daily.none { it.jNum("total") != 0.0 }) {
        AreaChart(daily.map { it.jNum("total") }, c1)
        Row(Modifier.fillMaxWidth()) {
            Text(day(daily.firstOrNull()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted, modifier = Modifier.weight(1f))
            Text(day(daily.lastOrNull()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted)
        }
    }

    val today = charts.jObjs("today_by_brand")
    ChartCard(stringResource(R.string.lpg_chart_today_brand), today.isEmpty()) {
        val max = today.maxOf { it.jNum("qty") }
        today.forEach { r ->
            BarRow(r.jStr("brand"), listOf(r.jNum("qty") to c1), max, "${lpgQty(r.jNum("qty"))} · ${lpgMoney(r.jNum("amount"))}")
        }
    }

    val mix = charts.jObj("month_mix")
    val parts = listOf(
        Triple(stringResource(R.string.lpg_gas), mix?.jNum("gas") ?: 0.0, c1),
        Triple(stringResource(R.string.lpg_cylinder), mix?.jNum("cylinder") ?: 0.0, c2),
        Triple(stringResource(R.string.lpg_exchange_charge), mix?.jNum("charge") ?: 0.0, c3),
    )
    ChartCard(stringResource(R.string.lpg_chart_mix), parts.none { it.second != 0.0 }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(130.dp), contentAlignment = Alignment.Center) {
                Donut(parts.map { it.second to it.third })
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.lpg_total), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted)
                    Text(lpgMoney(parts.sumOf { it.second }), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                parts.forEach { (label, value, color) ->
                    Legend(label, color)
                    Text(lpgMoney(value), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 16.dp))
                }
            }
        }
    }

    val stock = charts.jObjs("stock_by_brand").take(10)
    ChartCard(stringResource(R.string.lpg_chart_stock), stock.isEmpty()) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { Legend(stringResource(R.string.lpg_full), c1); Legend(stringResource(R.string.lpg_empty), c2) }
        val max = stock.maxOf { maxOf(it.jNum("full"), it.jNum("empty")) }
        stock.forEach { r ->
            BarRow(r.jStr("brand"), listOf(r.jNum("full") to c1), max, lpgQty(r.jNum("full")))
            BarRow("", listOf(r.jNum("empty") to c2), max, lpgQty(r.jNum("empty")))
        }
    }

    val bySize = charts.jObjs("month_by_size")
    ChartCard(stringResource(R.string.lpg_chart_by_size), bySize.isEmpty()) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { Legend(stringResource(R.string.lpg_chart_refill), c1); Legend(stringResource(R.string.lpg_chart_package), c2) }
        val max = bySize.maxOf { it.jNum("refill") + it.jNum("package") }
        bySize.forEach { r ->
            // Stacked: refill then package on one bar.
            BarRow(r.jStr("size"), listOf(r.jNum("refill") to c1, r.jNum("package") to c2), max, lpgQty(r.jNum("refill") + r.jNum("package")))
        }
    }
}

private fun day(r: JsonObject?): String =
    r?.jStr("date")?.take(10)?.let { com.example.cashbookbd.ui.reports.model.SimpleDate.fromApi(it)?.toDisplay() ?: it }.orEmpty()

@Composable
private fun ChartCard(title: String, empty: Boolean, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
            if (empty) {
                Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.lpg_none), color = MaterialTheme.appColors.textMuted, style = MaterialTheme.typography.bodySmall)
                }
            } else {
                content()
            }
        }
    }
}

@Composable
private fun Legend(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(10.dp).background(color, CircleShape))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

/** One horizontal bar: label, the [parts] stacked on a track scaled to [max], then [value]. */
@Composable
private fun BarRow(label: String, parts: List<Pair<Double, Color>>, max: Double, value: String) {
    val track = MaterialTheme.appColors.gridLine
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(88.dp))
        Row(Modifier.weight(1f).height(14.dp).background(track.copy(alpha = 0.35f), RoundedCornerShape(4.dp))) {
            parts.forEach { (v, color) ->
                if (v > 0) Box(Modifier.weight(v.toFloat()).fillMaxHeight().background(color, RoundedCornerShape(4.dp)))
            }
            val rest = max - parts.sumOf { it.first.coerceAtLeast(0.0) }
            if (rest > 0) Box(Modifier.weight(rest.toFloat()))
        }
        Text(value, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
    }
}

/** The 30-day sales: a filled line over quarter grid lines, the peak labelled top-left. */
@Composable
private fun AreaChart(values: List<Double>, color: Color) {
    val grid = MaterialTheme.appColors.gridLine
    val max = values.maxOrNull()?.takeIf { it > 0 } ?: 1.0
    Text(lpgMoney(max), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted)
    Canvas(Modifier.fillMaxWidth().height(160.dp)) {
        val w = size.width
        val h = size.height
        for (i in 0..4) drawLine(grid, Offset(0f, h * i / 4f), Offset(w, h * i / 4f), strokeWidth = 1f)
        if (values.size < 2) return@Canvas
        val step = w / (values.size - 1)
        val pts = values.mapIndexed { i, v -> Offset(step * i, h - (v / max * h).toFloat()) }
        val line = Path().apply { moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) } }
        val fill = Path().apply { addPath(line); lineTo(w, h); lineTo(0f, h); close() }
        drawPath(fill, color.copy(alpha = 0.18f))
        drawPath(line, color, style = Stroke(width = 2.dp.toPx()))
    }
}

/** A donut of [parts] (value, colour); zero parts draw nothing. */
@Composable
private fun Donut(parts: List<Pair<Double, Color>>) {
    val total = parts.sumOf { it.first }
    Canvas(Modifier.size(130.dp)) {
        val stroke = 18.dp.toPx()
        val d = size.minDimension - stroke
        val topLeft = Offset((size.width - d) / 2, (size.height - d) / 2)
        var start = -90f
        parts.forEach { (v, color) ->
            if (total <= 0 || v <= 0) return@forEach
            val sweep = (v / total * 360).toFloat()
            drawArc(color, start, sweep, useCenter = false, topLeft = topLeft, size = Size(d, d), style = Stroke(width = stroke))
            start += sweep
        }
    }
}
