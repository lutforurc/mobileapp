package com.example.cashbookbd.ui.insights

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.example.cashbookbd.R
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.LocalDigits
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jNumOrNull
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.LogoutOnExpiry
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.brand
import com.google.gson.JsonObject
import java.util.Calendar
import java.util.Locale

/**
 * Business Insights (web /insights, 11 Dec 2026): the whole business in graphs,
 * nothing else on the page.
 *
 * Each band is its own GET reports/insights/{section} and shows the moment its
 * own answer lands; none waits for another. A card whose figures arrived empty
 * is not drawn, and a section with no card left loses its heading too. While a
 * band is on its way its cards show the 3D bar loader. One branch only -- the
 * session's -- and the server refuses an inactive one. Every letter is
 * NikoshBAN, as on the web page. Drawn natively: the app has no chart library.
 */
@Composable
fun BusinessInsightsScreen(navController: NavHostController, onLogout: () -> Unit) {
    val context = LocalContext.current
    val api = remember { ServiceLocator.provideWebApi(context) }
    val branchId = remember { ServiceLocator.provideSessionManager(context) }
        .state.collectAsStateWithLifecycle().value.settings?.branchId
    var months by remember { mutableStateOf(6) }
    var expired by remember { mutableStateOf(false) }
    LogoutOnExpiry(expired, { expired = false }, onLogout)

    val (from, to) = remember(months) { rangeOf(months) }

    // Quick reads first; the Profit & Loss bands (expenses, growth) are slow.
    val bands = SECTIONS.associateWith { section ->
        band(api, section, from, to, branchId) { expired = true }
    }

    AuthenticatedShell(title = "Business Insights", currentRoute = Routes.BUSINESS_INSIGHTS, navController = navController, onLogout = onLogout) {
        NikoshTheme {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PeriodPicker(months) { months = it }
                InsightsBody(bands)
            }
        }
    }
}

private val SECTIONS = listOf("customers", "invoices", "salesmix", "cash", "dues", "stock", "expenses", "growth", "compare")

/** One band's answer: null data while loading. */
private class Band(val loading: Boolean, val error: String?, val data: JsonObject?)

@Composable
private fun band(
    api: com.example.cashbookbd.data.remote.WebApi,
    section: String,
    from: String,
    to: String,
    branchId: Long?,
    onExpired: () -> Unit,
): Band {
    var state by remember(section) { mutableStateOf(Band(true, null, null)) }
    LaunchedEffect(section, from, to, branchId) {
        if (branchId == null) return@LaunchedEffect
        state = Band(true, null, null)
        val params = mapOf("from" to from, "to" to to, "branch_id" to branchId.toString())
        state = when (val r = api.get("reports/insights/$section", params)) {
            is Resource.Success -> Band(false, null, r.data.jPayload())
            is Resource.Error -> {
                if (r.isUnauthorized) onExpired()
                Band(false, r.message, null)
            }
            Resource.Loading -> Band(true, null, null)
        }
    }
    return state
}

/** The first day of the month [months] - 1 months back, and today, as YYYY-MM-DD. */
private fun rangeOf(months: Int): Pair<String, String> {
    val now = Calendar.getInstance()
    val start = (now.clone() as Calendar).apply {
        set(Calendar.DAY_OF_MONTH, 1)
        add(Calendar.MONTH, -(months - 1))
    }
    fun text(c: Calendar) = String.format(Locale.US, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    return text(start) to text(now)
}

// ---- the page -------------------------------------------------------------------

@Composable
private fun InsightsBody(b: Map<String, Band>) {
    val series = MaterialTheme.brand.chartSeries
    fun c(i: Int) = series[i % series.size]

    val growth = b.getValue("growth")
    val gm = growth.data?.jObjs("months").orEmpty()
    val customers = b.getValue("customers")
    val cm = customers.data?.jObjs("months").orEmpty()
    val invoices = b.getValue("invoices")
    val im = invoices.data?.jObjs("months").orEmpty()
    val mix = b.getValue("salesmix")
    val mm = mix.data?.jObjs("months").orEmpty()
    val expenses = b.getValue("expenses")
    val groups = expenses.data?.jObjs("groups").orEmpty()
    val cash = b.getValue("cash")
    val km = cash.data?.jObjs("months").orEmpty()
    val dues = b.getValue("dues")
    val stock = b.getValue("stock")
    val compare = b.getValue("compare")

    fun months(rows: List<JsonObject>) = rows.map { it.jStr("month") }
    fun col(rows: List<JsonObject>, key: String) = rows.map { it.jNum(key) }
    fun empty(vararg lists: List<Double>) = lists.all { l -> l.all { it == 0.0 } }

    // 1. Is the business growing?
    Section(
        "Is the business growing?",
        listOf(
            Chart("Sales, gross profit and net profit", growth, empty(col(gm, "net_sales"), col(gm, "gross_profit"), col(gm, "net_profit"))) {
                LineChart(months(gm), listOf(
                    Series("Net sales", c(0), col(gm, "net_sales")),
                    Series("Gross profit", c(1), col(gm, "gross_profit")),
                    Series("Net profit", c(2), col(gm, "net_profit")),
                ))
            },
            Chart("Sales: this year against last year", growth, empty(col(gm, "net_sales"), col(gm, "last_year_sales"))) {
                BarChart(months(gm), listOf(
                    Series("Same month last year", c(3), col(gm, "last_year_sales")),
                    Series("This year", c(0), col(gm, "net_sales")),
                ))
            },
            Chart("New customers by month", customers, empty(col(cm, "new_customers"))) {
                BarChart(months(cm), listOf(Series("New customers", c(4), col(cm, "new_customers"))), count = true)
            },
            Chart("Sales invoices by month", invoices, empty(col(im, "bills"))) {
                BarChart(months(im), listOf(Series("Invoices", c(6), col(im, "bills"))), count = true)
            },
            Chart("Average bill by month", invoices, empty(col(im, "average"))) {
                LineChart(months(im), listOf(Series("Average bill", c(7), col(im, "average"))))
            },
            Chart("Cash and credit sales by month", mix, empty(col(mm, "cash"), col(mm, "credit"))) {
                BarChart(months(mm), listOf(
                    Series("Cash sales", c(0), col(mm, "cash")),
                    Series("Credit sales", c(1), col(mm, "credit")),
                ), stacked = true)
            },
            Chart("Cash against credit: share of sales", mix, empty(col(mm, "cash"), col(mm, "credit"))) {
                DonutChart(listOf(
                    Series("Cash sales", c(0), listOf(col(mm, "cash").sum())),
                    Series("Credit sales", c(1), listOf(col(mm, "credit").sum())),
                ))
            },
            Chart("Gross margin by month", growth, gm.all { it.jNumOrNull("margin") == null }) {
                LineChart(months(gm), listOf(Series("Gross margin", c(2), gm.map { it.jNumOrNull("margin") ?: 0.0 })), percent = true)
            },
        ),
    )

    // 2. Where does the money go?
    Section(
        "Where does the money go?",
        listOf(
            Chart("Expenses by group", expenses, groups.isEmpty()) {
                RankChart(groups.map { it.jStr("name") to it.jNum("amount") }, c(1))
            },
            Chart("Income against expense", growth, empty(col(gm, "net_sales"), col(gm, "expenses"), col(gm, "cost_of_sales"))) {
                BarChart(months(gm), listOf(
                    Series("Income", c(0), gm.map { it.jNum("net_sales") + it.jNum("other_income") }),
                    Series("Expense", c(1), gm.map { it.jNum("cost_of_sales") + it.jNum("expenses") }),
                ))
            },
        ),
    )

    // 3. Is there money in hand?
    Section(
        "Is there money in hand?",
        listOf(
            Chart("Cash and bank balance", cash, empty(col(km, "cash"), col(km, "bank"))) {
                LineChart(months(km), listOf(Series("Cash in hand", c(0), col(km, "cash")), Series("Bank", c(1), col(km, "bank"))))
            },
            Chart("Money in and out", cash, empty(col(km, "money_in"), col(km, "money_out"))) {
                BarChart(months(km), listOf(Series("Money in", c(0), col(km, "money_in")), Series("Money out", c(1), col(km, "money_out"))))
            },
        ),
    )

    // 4. Who owes what?
    val rec = dues.data?.jObj("receivable")
    val pay = dues.data?.jObj("payable")
    val buckets = rec?.jObjs("buckets").orEmpty()
    Section(
        "Who owes what?",
        listOf(
            Chart("Receivable and payable by age", dues, (rec?.jNum("total") ?: 0.0) == 0.0 && (pay?.jNum("total") ?: 0.0) == 0.0) {
                BarChart(buckets.map { "${it.jStr("label")} days" }, listOf(
                    Series("Receivable", c(0), buckets.map { it.jNum("amount") }),
                    Series("Payable", c(1), pay?.jObjs("buckets").orEmpty().map { it.jNum("amount") }),
                ), monthAxis = false)
            },
            Chart("Top 10 who owe us", dues, dues.data?.jObjs("top_receivable").isNullOrEmpty()) {
                RankChart(dues.data!!.jObjs("top_receivable").map { it.jStr("name") to it.jNum("amount") }, c(0))
            },
            Chart("Top 10 we owe", dues, dues.data?.jObjs("top_payable").isNullOrEmpty()) {
                RankChart(dues.data!!.jObjs("top_payable").map { it.jStr("name") to it.jNum("amount") }, c(1))
            },
        ),
    )

    // 5. How is the stock moving? (only where there is stock)
    val s = stock.data
    if (stock.loading || stock.error != null || s?.get("has_stock")?.asBoolean == true) {
        val value = s?.jObjs("value").orEmpty()
        Section(
            "How is the stock moving?",
            listOf(
                Chart("Top 10 products by sales", stock, s?.jObjs("top_sales").isNullOrEmpty()) {
                    RankChart(s!!.jObjs("top_sales").map { it.jStr("name") to it.jNum("sales") }, c(0))
                },
                Chart("Top 10 products by quantity", stock, s?.jObjs("top_qty").isNullOrEmpty()) {
                    RankChart(s!!.jObjs("top_qty").map { it.jStr("name") to it.jNum("qty") }, c(4), count = true)
                },
                Chart("Top 10 products by profit", stock, s?.jObjs("top_profit").isNullOrEmpty()) {
                    RankChart(s!!.jObjs("top_profit").map { it.jStr("name") to it.jNum("profit") }, c(2))
                },
                // A plain line, as the sales and profit graph (owner, 11 Dec 2026).
                Chart("Stock value at each month end", stock, empty(col(value, "value"))) {
                    LineChart(months(value), listOf(Series("Stock value", c(5), col(value, "value"))))
                },
                Chart("Stock unsold for 90 days", stock, s?.jObjs("idle").isNullOrEmpty()) {
                    RankChart(s!!.jObjs("idle").map { it.jStr("name") to it.jNum("value") }, c(6))
                },
            ),
        )
    }

    // 6. Who is doing well? (this branch only)
    val week = compare.data?.jObjs("weekdays").orEmpty()
    val refs = compare.data?.jObjs("referrers").orEmpty()
    Section(
        "Who is doing well?",
        listOf(
            Chart("Sales by day of the week", compare, empty(col(week, "amount"))) {
                BarChart(week.map { WEEKDAYS[(it.jNum("day").toInt() - 1).coerceIn(0, 6)] }, listOf(Series("Net sales", c(0), col(week, "amount"))), monthAxis = false)
            },
            Chart("Sales by referrer", compare, refs.isEmpty()) {
                RankChart(refs.map { it.jStr("name") to it.jNum("amount") }, c(3))
            },
        ),
    )
}

private val WEEKDAYS = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")

private class Chart(val title: String, val band: Band, val empty: Boolean, val draw: @Composable () -> Unit) {
    /** Shown while loading or on an error; once loaded, only with something in it. */
    val shown: Boolean get() = band.loading || band.error != null || !empty
}

/** A heading and its cards; nothing at all once every card has gone. */
@Composable
private fun Section(title: String, charts: List<Chart>) {
    val shown = charts.filter { it.shown }
    if (shown.isEmpty()) return
    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.appColors.textOnScreen)
    shown.forEach { chart ->
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(chart.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                when {
                    chart.band.loading -> Loader3D()
                    chart.band.error != null -> Text(chart.band.error!!, color = MaterialTheme.appColors.danger, style = MaterialTheme.typography.bodySmall)
                    else -> chart.draw()
                }
            }
        }
    }
}

@Composable
private fun PeriodPicker(months: Int, onPick: (Int) -> Unit) {
    val c = MaterialTheme.appColors
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(3 to "Last 3 months", 6 to "Last 6 months", 12 to "Last 12 months").forEach { (n, label) ->
            val on = n == months
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (on) MaterialTheme.colorScheme.primary else c.gridLine.copy(alpha = 0.35f))
                    .clickable { onPick(n) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = if (on) Color.White else c.textOnScreen)
            }
        }
    }
}

// ---- NikoshBAN for every letter on the page --------------------------------------

private val Nikosh = FontFamily(Font(R.font.nikosh_ban))

@Composable
private fun NikoshTheme(content: @Composable () -> Unit) {
    val t = MaterialTheme.typography
    fun f(s: androidx.compose.ui.text.TextStyle) = s.copy(fontFamily = Nikosh)
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        shapes = MaterialTheme.shapes,
        typography = Typography(
            displayLarge = f(t.displayLarge), displayMedium = f(t.displayMedium), displaySmall = f(t.displaySmall),
            headlineLarge = f(t.headlineLarge), headlineMedium = f(t.headlineMedium), headlineSmall = f(t.headlineSmall),
            titleLarge = f(t.titleLarge), titleMedium = f(t.titleMedium), titleSmall = f(t.titleSmall),
            bodyLarge = f(t.bodyLarge), bodyMedium = f(t.bodyMedium), bodySmall = f(t.bodySmall),
            labelLarge = f(t.labelLarge), labelMedium = f(t.labelMedium), labelSmall = f(t.labelSmall),
        ),
        content = content,
    )
}

// ---- formatting -------------------------------------------------------------------

private val BANGLA_MONTHS = listOf("জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন", "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর")
private val ENGLISH_MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** '2026-07' as "Jul 2026", or "জুলাই ২০২৬" in Bangla (the web mapper's names). */
private fun monthLabel(key: String): String {
    val m = Regex("""^(\d{4})-(\d{2})""").find(key) ?: return key
    val i = m.groupValues[2].toInt() - 1
    val names = if (LocalDigits.isBangla) BANGLA_MONTHS else ENGLISH_MONTHS
    return LocalDigits.of("${names.getOrElse(i) { key }} ${m.groupValues[1]}")
}

private fun money(v: Double) = LocalDigits.of(AmountFormat.format(v))
private fun whole(v: Double) = LocalDigits.of(Math.round(v).toString())

// ---- charts -----------------------------------------------------------------------

private class Series(val label: String, val color: Color, val values: List<Double>)

@Composable
private fun Legend(series: List<Series>) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        series.forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(10.dp).background(s.color, CircleShape))
                Text(s.label, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/** First, middle and last category under a chart. */
@Composable
private fun AxisLabels(labels: List<String>, monthAxis: Boolean) {
    if (labels.isEmpty()) return
    val pick = listOf(labels.first(), labels[labels.size / 2], labels.last()).distinct()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        pick.forEach { Text(if (monthAxis) monthLabel(it) else it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted) }
    }
}

/** Max (top) and min (bottom) of the scale, left of nothing: the grid says the rest. */
@Composable
private fun ScaleCaption(max: Double, min: Double, fmt: (Double) -> String) {
    Row(Modifier.fillMaxWidth()) {
        Text(fmt(max), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted, modifier = Modifier.weight(1f))
        if (min < 0) Text(fmt(min), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted)
    }
}

/** Lines over months, negative values below a zero line; no fill under them. */
@Composable
private fun LineChart(labels: List<String>, series: List<Series>, percent: Boolean = false) {
    val grid = MaterialTheme.appColors.gridLine
    val all = series.flatMap { it.values }
    val max = (all.maxOrNull() ?: 0.0).coerceAtLeast(0.0)
    val min = (all.minOrNull() ?: 0.0).coerceAtMost(0.0)
    val span = (max - min).takeIf { it > 0 } ?: 1.0
    val fmt: (Double) -> String = if (percent) { v -> LocalDigits.of(String.format(Locale.US, "%.1f%%", v)) } else ::money
    if (series.size > 1) Legend(series)
    ScaleCaption(max, min, fmt)
    Canvas(Modifier.fillMaxWidth().height(170.dp)) {
        val w = size.width
        val h = size.height
        fun y(v: Double) = (h - ((v - min) / span) * h).toFloat()
        for (i in 0..4) drawLine(grid, Offset(0f, h * i / 4f), Offset(w, h * i / 4f), strokeWidth = 1f)
        if (min < 0) drawLine(grid, Offset(0f, y(0.0)), Offset(w, y(0.0)), strokeWidth = 2f)
        series.forEach { s ->
            val n = s.values.size
            if (n == 0) return@forEach
            val step = if (n > 1) w / (n - 1) else 0f
            val path = Path()
            s.values.forEachIndexed { i, v -> if (i == 0) path.moveTo(step * i, y(v)) else path.lineTo(step * i, y(v)) }
            drawPath(path, s.color, style = Stroke(width = 2.dp.toPx()))
            if (n == 1) drawCircle(s.color, 3.dp.toPx(), Offset(w / 2, y(s.values[0])))
        }
    }
    AxisLabels(labels, monthAxis = true)
}

/** Vertical bars per category: side by side, or [stacked] one on the other. */
@Composable
private fun BarChart(labels: List<String>, series: List<Series>, stacked: Boolean = false, count: Boolean = false, monthAxis: Boolean = true) {
    val grid = MaterialTheme.appColors.gridLine
    val n = labels.size
    val totals = (0 until n).map { i -> series.sumOf { it.values.getOrElse(i) { 0.0 }.coerceAtLeast(0.0) } }
    val max = (if (stacked) totals.maxOrNull() else series.flatMap { it.values }.maxOrNull())?.takeIf { it > 0 } ?: 1.0
    if (series.size > 1) Legend(series)
    ScaleCaption(max, 0.0, if (count) ::whole else ::money)
    Canvas(Modifier.fillMaxWidth().height(170.dp)) {
        val w = size.width
        val h = size.height
        for (i in 0..4) drawLine(grid, Offset(0f, h * i / 4f), Offset(w, h * i / 4f), strokeWidth = 1f)
        if (n == 0) return@Canvas
        val slot = w / n
        val groupW = slot * 0.7f
        val barW = if (stacked) groupW else groupW / series.size
        for (i in 0 until n) {
            val x0 = slot * i + (slot - groupW) / 2
            var base = h
            series.forEachIndexed { si, s ->
                val v = s.values.getOrElse(i) { 0.0 }.coerceAtLeast(0.0)
                val bh = (v / max * h).toFloat()
                if (bh <= 0f) return@forEachIndexed
                val x = if (stacked) x0 else x0 + barW * si
                val top = if (stacked) base - bh else h - bh
                drawRoundRect(s.color, Offset(x, top), Size(barW, bh), CornerRadius(3.dp.toPx()))
                if (stacked) base -= bh
            }
        }
    }
    AxisLabels(labels, monthAxis)
}

/** Ranked list as horizontal bars: name, bar, figure. Longest first, as the server sends. */
@Composable
private fun RankChart(rows: List<Pair<String, Double>>, color: Color, count: Boolean = false) {
    val track = MaterialTheme.appColors.gridLine
    val max = rows.maxOfOrNull { it.second }?.takeIf { it > 0 } ?: 1.0
    rows.forEach { (name, v) ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(name, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(96.dp))
            Row(Modifier.weight(1f).height(14.dp).background(track.copy(alpha = 0.35f), RoundedCornerShape(4.dp))) {
                val part = (v.coerceAtLeast(0.0) / max).toFloat()
                if (part > 0f) Box(Modifier.weight(part).fillMaxHeight().background(color, RoundedCornerShape(4.dp)))
                if (part < 1f) Box(Modifier.weight(1f - part))
            }
            Text(if (count) whole(v) else money(v), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Share of the period: one ring, each part with its percent beside the legend. */
@Composable
private fun DonutChart(parts: List<Series>) {
    val total = parts.sumOf { it.values.sum() }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Canvas(Modifier.size(130.dp)) {
            val stroke = 20.dp.toPx()
            val d = size.minDimension - stroke
            val topLeft = Offset((size.width - d) / 2, (size.height - d) / 2)
            var start = -90f
            parts.forEach { p ->
                val v = p.values.sum()
                if (total <= 0 || v <= 0) return@forEach
                val sweep = (v / total * 360).toFloat()
                drawArc(p.color, start, sweep, useCenter = false, topLeft = topLeft, size = Size(d, d), style = Stroke(width = stroke))
                start += sweep
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            parts.forEach { p ->
                val v = p.values.sum()
                Legend(listOf(p))
                Text(
                    "${money(v)} · " + LocalDigits.of(String.format(Locale.US, "%.1f%%", if (total > 0) v / total * 100 else 0.0)),
                    style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 14.dp),
                )
            }
        }
    }
}

/**
 * The web's card loader: a sunk track and a raised, striped tube running left
 * to right, teal into sky into indigo (owner, 11 Dec 2026). Says "working",
 * not how far -- the server sends no progress.
 */
@Composable
private fun Loader3D() {
    val run = rememberInfiniteTransition(label = "insights-loader")
    val pos by run.animateFloat(-0.4f, 1.0f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), label = "pos")
    val stripe by run.animateFloat(0f, 1f, infiniteRepeatable(tween(600, easing = LinearEasing), RepeatMode.Restart), label = "stripe")
    val trackTop = MaterialTheme.appColors.gridLine
    val trackBottom = MaterialTheme.colorScheme.surface
    Box(Modifier.fillMaxWidth().height(170.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.width(224.dp).height(14.dp)) {
            val r = CornerRadius(size.height / 2)
            // The sunk track: darker at the top edge, as if the light fell into it.
            drawRoundRect(Brush.verticalGradient(listOf(trackTop, trackBottom)), cornerRadius = r)
            drawRoundRect(Color.Black.copy(alpha = 0.18f), topLeft = Offset(0f, 0f), size = Size(size.width, 2.dp.toPx()), cornerRadius = r)
            val barW = size.width * 0.4f
            val x = size.width * pos
            val tube = Brush.horizontalGradient(listOf(Color(0xFF14B8A6), Color(0xFF0EA5E9), Color(0xFF6366F1)), startX = x, endX = x + barW)
            clipRect(0f, 0f, size.width, size.height) {
                drawRoundRect(tube, topLeft = Offset(x, 0f), size = Size(barW, size.height), cornerRadius = r)
                // Turning diagonal stripes.
                val step = 12.dp.toPx()
                var sx = x - step + stripe * step
                while (sx < x + barW) {
                    val p = Path().apply {
                        moveTo(sx, size.height); lineTo(sx + step / 2, size.height)
                        lineTo(sx + step, 0f); lineTo(sx + step / 2, 0f); close()
                    }
                    clipRect(x, 0f, x + barW, size.height) { drawPath(p, Color.White.copy(alpha = 0.18f)) }
                    sx += step
                }
                // Lit top half, shaded bottom: the tube's roundness.
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.5f), Color.Transparent, Color.Black.copy(alpha = 0.22f))),
                    topLeft = Offset(x, 0f), size = Size(barW, size.height), cornerRadius = r,
                )
            }
        }
    }
}
