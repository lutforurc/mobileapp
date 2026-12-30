package com.example.cashbookbd.ui.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.R
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.LocalDigits
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.components.chartTicks
import com.example.cashbookbd.ui.components.drawGridLine
import com.example.cashbookbd.ui.components.drawSmoothLine
import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.brand
import com.google.gson.JsonArray
import com.google.gson.JsonObject

/*
 * The web dashboard's chart cards, drawn with Canvas:
 *
 *  - Shop dashboards (web ComputerAccessories / TradingDashboard), all three
 *    from `dashboard/branch/monthly-purchase-sales`:
 *      daily-sales            -> DailySalesChart.tsx (sales1M, chart-5)
 *      daily-purchase         -> DailyPurchaseChart.tsx (purchase1M, chart-2)
 *      monthly-purchase-sales -> MonthlyPurchaseSalesChart.tsx (purchase chart-2, sales chart-1)
 *    The two daily charts follow the page's date range (from/to); the
 *    12-month chart keeps its own year, as on the web.
 *
 *  - Construction dashboard, card "charts" (web ConstructionDashboard.tsx):
 *    a head office sees HeadOfficePaymentChart.tsx
 *    (`dashboard/head-office/payment/transaction-chart-data`), any other branch
 *    sees TransactionChart.tsx (`dashboard/branch/transaction-chart-data`),
 *    12 months each.
 *
 * Roles -> Dashboard Cards is applied twice, as on the web: the server leaves
 * a hidden card's series out of the payload, and the screen asks allowsWeb()
 * before drawing a card. Tapping a chart shows the figures for that point,
 * which the web shows on hover.
 */

/** The widget ids of the chart cards, by dashboard (the web's ids). */
internal object DashboardChartWidgets {
    val shop = listOf("daily-sales", "daily-purchase", "monthly-purchase-sales")
    const val CONSTRUCTION = "charts"
    val all = shop + CONSTRUCTION
}

/** The chart payloads, each from its own endpoint; null = not read (the card is left out). */
data class DashboardChartData(
    /** `dashboard/branch/monthly-purchase-sales`: purchase, sales, purchase1M, sales1M, dailyFrom, dailyTo. */
    val purchaseSales: JsonObject? = null,
    /** Construction: `labels` and `series` [{name, data}] of the branch or head-office chart. */
    val transaction: JsonObject? = null,
    /** The construction chart is the head office's payment chart. */
    val transactionIsHeadOffice: Boolean = false,
)

private class ChartSeries(val label: String, val color: Color, val values: List<Double>)

/**
 * The months before the first one with any figure are dropped; a quiet month
 * after that stays, drawn as 0 (owner, 30 Dec 2026). With no figure at all the
 * chart is left whole.
 */
private fun trimLeadingEmpty(labels: List<String>, series: List<ChartSeries>): Pair<List<String>, List<ChartSeries>> {
    val first = labels.indices.firstOrNull { i -> series.any { (it.values.getOrNull(i) ?: 0.0) != 0.0 } }
    if (first == null || first == 0) return labels to series
    return labels.drop(first) to series.map { ChartSeries(it.label, it.color, it.values.drop(first)) }
}

/**
 * One chart card by its widget id, or null when its figures are not there
 * (not read, or hidden by Roles -> Dashboard Cards on the server).
 */
internal fun chartWidget(
    id: String,
    charts: DashboardChartData,
    branchName: String,
): (@Composable () -> Unit)? {
    val ps = charts.purchaseSales
    return when (id) {
        "daily-sales" -> ps?.chartMap("sales1M")?.let { map ->
            { DailyChart(map, ps, sales = true) }
        }
        "daily-purchase" -> ps?.chartMap("purchase1M")?.let { map ->
            { DailyChart(map, ps, sales = false) }
        }
        "monthly-purchase-sales" -> {
            val purchase = ps?.chartMap("purchase")
            val sales = ps?.chartMap("sales")
            if (purchase == null || sales == null) null else {
                { MonthlyPurchaseSalesChart(purchase, sales) }
            }
        }
        DashboardChartWidgets.CONSTRUCTION -> charts.transaction
            ?.takeIf { it.get("series")?.isJsonArray == true }
            ?.let { t -> { TransactionChart(t, charts.transactionIsHeadOffice, branchName) } }
        else -> null
    }
}

/**
 * A date-keyed map, or an empty one where PHP sent an empty map as `[]`; null
 * only when the key is absent (not read, or hidden by Dashboard Cards).
 */
private fun JsonObject.chartMap(key: String): JsonObject? = when {
    get(key)?.isJsonObject == true -> getAsJsonObject(key)
    get(key)?.isJsonArray == true -> JsonObject()
    else -> null
}

/** A `{ "2026-12-01": "1200.00", … }` map in key order, as labels and values. */
private fun JsonObject.points(): Pair<List<String>, List<Double>> {
    val keys = keySet().toList()
    val values = keys.map { k ->
        get(k)?.takeIf { it.isJsonPrimitive }?.asString?.toDoubleOrNull() ?: 0.0
    }
    return keys to values
}

@Composable
private fun DailyChart(map: JsonObject, payload: JsonObject, sales: Boolean) {
    val (labels, values) = map.points()
    val from = payload.jStr("dailyFrom")
    val to = payload.jStr("dailyTo")
    // Titled by the window the server drew, when it says which (web).
    val title = if (from.isNotBlank() && to.isNotBlank()) {
        stringResource(
            if (sales) R.string.dashboard_chart_daily_sales_range else R.string.dashboard_chart_daily_purchase_range,
            chartDay(from, withYear = true), chartDay(to, withYear = true),
        )
    } else {
        stringResource(
            if (sales) R.string.dashboard_chart_daily_sales_last_month else R.string.dashboard_chart_daily_purchase_last_month,
        )
    }
    val palette = MaterialTheme.brand.chartSeries
    val series = listOf(
        ChartSeries(
            label = stringResource(if (sales) R.string.dashboard_chart_series_sales else R.string.dashboard_chart_series_purchase),
            // The web's chart-5 for sales, chart-2 for purchase.
            color = if (sales) palette[4 % palette.size] else palette[1 % palette.size],
            values = values,
        ),
    )
    ChartCard(title = title, labels = labels, series = series, labelOf = { chartDay(it, withYear = false) })
}

@Composable
private fun MonthlyPurchaseSalesChart(purchase: JsonObject, sales: JsonObject) {
    // The two series are lined up by the purchase map's month keys (web).
    val (labels, purchaseValues) = purchase.points()
    val salesValues = labels.map { k -> sales.get(k)?.takeIf { it.isJsonPrimitive }?.asString?.toDoubleOrNull() ?: 0.0 }
    val palette = MaterialTheme.brand.chartSeries
    val (shown, series) = trimLeadingEmpty(
        labels,
        listOf(
            ChartSeries(stringResource(R.string.dashboard_chart_series_purchase), palette[1 % palette.size], purchaseValues),
            ChartSeries(stringResource(R.string.dashboard_chart_series_sales), palette[0], salesValues),
        ),
    )
    ChartCard(
        title = stringResource(R.string.dashboard_chart_purchase_sales_12),
        labels = shown,
        series = series,
        labelOf = ::chartMonth,
    )
}

@Composable
private fun TransactionChart(payload: JsonObject, headOffice: Boolean, branchName: String) {
    val labels = (payload.get("labels") as? JsonArray)?.mapNotNull {
        it.takeIf { e -> e.isJsonPrimitive }?.asString
    }.orEmpty()
    val received = stringResource(R.string.dashboard_chart_series_received)
    val payment = stringResource(R.string.dashboard_chart_series_payment)
    val palette = MaterialTheme.brand.chartSeries
    val series = (payload.get("series") as? JsonArray)?.mapIndexedNotNull { i, el ->
        val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapIndexedNotNull null
        val raw = o.jStr("name")
        // The server names the series in English ("Received", "Payment", or
        // "<branch> Payment" on the head office's chart); the words are said
        // in the app's language, a branch's name is left as it is.
        val name = when {
            raw == "Received" -> received
            raw == "Payment" -> payment
            raw.endsWith(" Received") -> raw.removeSuffix(" Received") + " " + received
            raw.endsWith(" Payment") -> raw.removeSuffix(" Payment") + " " + payment
            else -> raw
        }
        val values = (o.get("data") as? JsonArray)?.map {
            it.takeIf { e -> e.isJsonPrimitive }?.asString?.toDoubleOrNull() ?: 0.0
        }.orEmpty()
        // The web's branch chart is chart-2 then chart-1; the head office's
        // takes the palette in order, one colour a branch.
        val color = if (headOffice) palette[i % palette.size] else if (i % 2 == 0) palette[1 % palette.size] else palette[0]
        ChartSeries(name, color, values)
    }.orEmpty()
    val title = if (headOffice) {
        stringResource(R.string.dashboard_chart_ho_payment)
    } else {
        stringResource(R.string.dashboard_chart_received_payment_by, branchName)
    }
    // The labels are month names from the server ("January"); kept as sent.
    val (shown, kept) = trimLeadingEmpty(labels, series)
    ChartCard(title = title, labels = shown, series = kept, labelOf = { it })
}

/**
 * A titled line chart as the web draws it: a legend, smooth lines over a dashed
 * grid, round figures up the side, slanted labels along the foot and, once a
 * point is tapped, that point's figures.
 */
@Composable
private fun ChartCard(
    title: String,
    labels: List<String>,
    series: List<ChartSeries>,
    labelOf: (String) -> String,
) {
    var picked by remember(labels, series.size) { mutableStateOf<Int?>(null) }
    val count = series.maxOfOrNull { it.values.size } ?: 0
    val ticks = chartTicks(series.flatMap { it.values }.maxOrNull() ?: 0.0)
    val max = ticks.last()
    val grid = MaterialTheme.appColors.divider
    val muted = MaterialTheme.appColors.textMuted
    val measurer = rememberTextMeasurer()
    val axisStyle = MaterialTheme.typography.labelSmall.copy(color = muted)
    val yTexts = ticks.map { measurer.measure(chartMoney(it), axisStyle, softWrap = false) }
    // At most a dozen labels fit along the foot: every month, or every few days.
    val every = (labels.size + 11) / 12
    val xTexts = labels.mapIndexedNotNull { i, l ->
        if (i % every == 0) i to measurer.measure(labelOf(l), axisStyle, softWrap = false) else null
    }
    val left = yTexts.maxOf { it.size.width } + with(LocalDensity.current) { 12.dp.toPx() }
    Column(Modifier.fillMaxWidth()) {
        SectionTitle(title)
        if (count == 0 || series.all { s -> s.values.all { it == 0.0 } }) {
            Text(
                stringResource(R.string.dashboard_chart_empty),
                style = MaterialTheme.typography.bodySmall,
                color = muted,
            )
            return@Column
        }
        if (series.size > 1) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = Spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                series.forEach { s ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.size(10.dp).background(s.color, CircleShape))
                        Text(s.label, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(240.dp)
                .pointerInput(count, left) {
                    detectTapGestures { pos ->
                        val step = if (count > 1) (size.width - left - EDGE.toPx()) / (count - 1) else 0f
                        val index = if (step == 0f) 0 else Math.round((pos.x - left) / step).coerceIn(0, count - 1)
                        picked = if (picked == index) null else index
                    }
                },
        ) {
            val top = EDGE.toPx()
            // The labels lean at 45 degrees, so each needs its width and height on the slant.
            val foot = (xTexts.maxOfOrNull { (_, t) -> t.size.width + t.size.height } ?: 0) * 0.71f
            val bottom = size.height - foot - 6.dp.toPx()
            val plotW = size.width - left - EDGE.toPx()
            fun x(i: Int) = left + if (count > 1) plotW / (count - 1) * i else plotW / 2f
            fun y(v: Double) = bottom - (v.coerceAtLeast(0.0) / max * (bottom - top)).toFloat()
            ticks.forEachIndexed { i, v ->
                val t = yTexts[i]
                drawGridLine(grid, y(v), left)
                drawText(t, topLeft = Offset(left - 8.dp.toPx() - t.size.width, y(v) - t.size.height / 2f))
            }
            xTexts.forEach { (i, t) ->
                val end = Offset(x(i), bottom + 6.dp.toPx())
                rotate(-45f, end) { drawText(t, topLeft = Offset(end.x - t.size.width, end.y)) }
            }
            picked?.let { p ->
                drawLine(muted.copy(alpha = 0.6f), Offset(x(p), top), Offset(x(p), bottom), strokeWidth = 1f)
            }
            series.forEach { s ->
                if (s.values.isEmpty()) return@forEach
                val pts = s.values.mapIndexed { i, v -> Offset(x(i), y(v)) }
                drawSmoothLine(pts, s.color)
                picked?.let { p -> pts.getOrNull(p)?.let { drawCircle(s.color, radius = 4.dp.toPx(), center = it) } }
            }
        }
        picked?.let { p ->
            Column(Modifier.fillMaxWidth().padding(top = Spacing.xs)) {
                Text(
                    labels.getOrNull(p)?.let(labelOf).orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                )
                series.forEach { s ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(8.dp).background(s.color, CircleShape))
                        Text(s.label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text(chartMoney(s.values.getOrElse(p) { 0.0 }), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

/** Room at the top and right, so a line at the edge is not cut. */
private val EDGE = 8.dp

private fun chartMoney(v: Double): String = LocalDigits.of(AmountFormat.format(v))

/** yyyy-MM-dd as dd/MM (axis) or dd/MM/yyyy (title), in the app's digits. */
private fun chartDay(iso: String, withYear: Boolean): String {
    val p = iso.take(10).split('-')
    if (p.size != 3) return LocalDigits.of(iso)
    return LocalDigits.of(if (withYear) "${p[2]}/${p[1]}/${p[0]}" else "${p[2]}/${p[1]}")
}

private val CHART_MONTHS_EN = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
private val CHART_MONTHS_BN = listOf(
    "জানু", "ফেব্রু", "মার্চ", "এপ্রিল", "মে", "জুন", "জুলাই", "আগস্ট", "সেপ্টে", "অক্টো", "নভে", "ডিসে",
)

/** '2026-04' as "Apr 2026" (or the Bangla month), the web's chartMonth. */
private fun chartMonth(key: String): String {
    val m = Regex("""^(\d{4})-(\d{2})""").find(key) ?: return key
    val i = m.groupValues[2].toInt() - 1
    val names = if (LocalDigits.isBangla) CHART_MONTHS_BN else CHART_MONTHS_EN
    return LocalDigits.of("${names.getOrElse(i) { key }} ${m.groupValues[1]}")
}
