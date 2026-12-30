package com.example.cashbookbd.ui.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cashbookbd.R
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.report.ReportMenu
import com.example.cashbookbd.session.Permissions
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.core.LocalDigits
import com.example.cashbookbd.core.jArr
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jNumOrNull
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.ui.components.AppDateField
import com.example.cashbookbd.ui.components.FilterChip
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.PillShape
import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.accents
import com.example.cashbookbd.ui.theme.brand
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonObject
import java.util.Calendar

/*
 * The web's dashboard cards the app did not draw yet, and the Trading and Real
 * Estate dashboards (web components/modules/dashboard/). The chart cards are
 * in DashboardCharts.kt. Plain English literals: the app's Text
 * translates them through assets/i18n_bn.json.
 */

/** The page's date range (web dashboardRange.tsx:77-101); dates are yyyy-MM-dd. */
data class DashboardRange(
    /** "this-month", "last-month" or "custom". */
    val preset: String = PRESET_THIS_MONTH,
    val from: String = thisMonth().first,
    val to: String = thisMonth().second,
) {
    companion object {
        const val PRESET_THIS_MONTH = "this-month"
        const val PRESET_LAST_MONTH = "last-month"
        const val PRESET_CUSTOM = "custom"

        private fun iso(c: Calendar) = SimpleDate(
            c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH),
        ).toApi()

        fun thisMonth(): Pair<String, String> {
            val now = Calendar.getInstance()
            val start = (now.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
            return iso(start) to iso(now)
        }

        fun lastMonth(): Pair<String, String> {
            val start = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, -1) }
            val end = (start.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH)) }
            return iso(start) to iso(end)
        }
    }
}

/** What the extra cards read, each from its own endpoint; null = not read (the card is left out). */
data class DashboardExtras(
    val range: DashboardRange = DashboardRange(),
    /** branch_types_id 1: the All Branches roll call shows (web dashboardRange.tsx:164). */
    val isHeadOffice: Boolean = false,
    /** interbranch.transfer.view + interbranch.transfer.dashboard (web userFeatureSettings.ts:46-57). */
    val canSeeInterBranch: Boolean = false,
    /** `dashboard/cash-book`: from, to, received, payment, balance. */
    val cash: JsonObject? = null,
    /** `dashboard/branches`: rows[], read_at. */
    val branches: JsonObject? = null,
    /** `dashboard/inter-branch-transfers`: summary{}, rows[]. */
    val interBranch: JsonObject? = null,
    /** `trading/reports/dashboard`. */
    val trading: JsonObject? = null,
    /** `real-estate/reports/dashboard`. */
    val realEstate: JsonObject? = null,
    /** The trading / real-estate payload has answered (or failed). */
    val settled: Boolean = false,
    /** The chart cards' payloads (DashboardCharts.kt). */
    val charts: DashboardChartData = DashboardChartData(),
)

/**
 * The widget lists, in the web's order, chart cards included. The ids are the web's,
 * so Roles -> Dashboard Cards and the saved layout read the same here.
 */
internal object DashboardExtraWidgets {
    /** Added to the normal dashboard (web ComputerAccessories.tsx:49-68). */
    val normalExtra = listOf("all-branches", "summary-range", "inter-branch-transfers", "payable-aging", "stock-value", "installments")

    /** Web TradingDashboard.tsx:99-130, the three chart cards last. */
    val trading = listOf(
        "all-branches", "kpi-row", "stock-value", "stock-qty", "stock-lines", "stock-dead", "money-asleep",
        "profit-sales", "profit-cogs", "profit-variance", "profit-gross", "profit-margin",
        "dues-balance", "dues-balance-range", "inter-branch-transfers", "dues-receivable", "dues-payable", "dues-net",
        "top-profit", "top-sales", "top-sales-value", "top-purchase", "top-purchase-value",
        "daily-sales", "daily-purchase", "monthly-purchase-sales",
    )

    /** Web RealEstateDashboard.tsx REAL_ESTATE_DASHBOARD_WIDGETS. */
    val realEstate = listOf(
        "all-branches", "sales-booked", "sales-received", "sales-outstanding", "sales-buyers",
        "books-wip", "books-advance", "books-handover",
        "inventory-units-left", "inventory-units-sold", "inventory-parking-left", "inventory-parking-sold",
        "inventory-withdrawn", "inventory-being-built",
        "projects", "collection", "installments", "balance", "balance-range", "inter-branch-transfers",
    )

    /** The Customize list's names for these ids (the web's widget titles). */
    fun title(id: String): String? = when (id) {
        "all-branches" -> "All Branches"
        "summary-range" -> "Cash Book (Range)"
        "inter-branch-transfers" -> "Inter-Branch Transfers"
        "payable-aging" -> "Payable Ageing"
        "stock-value" -> "Stock on Hand"
        "installments" -> "Installments Due"
        "stock-qty" -> "Quantity on Hand"
        "stock-lines" -> "Lines in Stock"
        "stock-dead" -> "Not Sold Lately"
        "money-asleep" -> "Money Asleep"
        "profit-sales" -> "Sales"
        "profit-cogs" -> "Cost of Goods"
        "profit-variance" -> "Purchase Variance"
        "profit-gross" -> "Gross Profit"
        "profit-margin" -> "Margin"
        "dues-balance" -> "Cash Book"
        "dues-balance-range", "balance-range" -> "Cash Book (Range)"
        "dues-receivable" -> "Receivable Ageing"
        "dues-payable" -> "Payable Ageing"
        "dues-net" -> "Net Position"
        "top-profit" -> "What Made the Money"
        "top-sales" -> "Top Sales by Quantity"
        "top-sales-value" -> "Top Sales by Value"
        "top-purchase" -> "Top Purchase by Quantity"
        "top-purchase-value" -> "Top Purchase by Value"
        "sales-booked" -> "Booked Value"
        "sales-received" -> "Received"
        "sales-outstanding" -> "Outstanding"
        "sales-buyers" -> "Buyers"
        "books-wip" -> "Construction WIP"
        "books-advance" -> "Advance, Not Yet Income"
        "books-handover" -> "Handed Over"
        "inventory-units-left" -> "Units Left"
        "inventory-units-sold" -> "Units Sold"
        "inventory-parking-left" -> "Parking Left"
        "inventory-parking-sold" -> "Parking Sold"
        "inventory-withdrawn" -> "Withdrawn"
        "inventory-being-built" -> "Being Built"
        "projects" -> "Project by Project"
        "collection" -> "Money taken this month"
        "balance" -> "Cash Book"
        "daily-sales" -> "Daily Sales Chart"
        "daily-purchase" -> "Daily Purchase Chart"
        "monthly-purchase-sales" -> "Monthly Purchase Sales Chart"
        "charts" -> "Charts"
        else -> null
    }
}

// ---- Formatting ----------------------------------------------------------

/** A count: whole things, lakh-grouped (web dashboardKit count()). */
private fun count(value: Double): String = LocalDigits.of(groupWhole(Math.round(value)))

private fun count(obj: JsonObject?, key: String): String = count(obj?.jNum(key) ?: 0.0)

/** A quantity keeps up to two decimals (web TradingDashboard qty()). */
private fun qty(value: Double): String {
    val whole = groupWhole(value.toLong())
    val fraction = Math.round(Math.abs(value - value.toLong()) * 100)
    return LocalDigits.of(if (fraction == 0L) whole else "$whole.${fraction.toString().padStart(2, '0')}")
}

private fun groupWhole(n: Long): String {
    val digits = Math.abs(n).toString()
    val grouped = if (digits.length <= 3) digits else {
        val head = digits.dropLast(3)
        head.reversed().chunked(2).joinToString(",").reversed() + "," + digits.takeLast(3)
    }
    return if (n < 0) "-$grouped" else grouped
}

private fun money(value: Double): String = LocalDigits.of(dashMoney(value))

private fun money(obj: JsonObject?, key: String): String = money(obj?.jNum(key) ?: 0.0)

/** yyyy-MM-dd as dd/MM/yyyy. */
private fun day(iso: String): String {
    val p = iso.take(10).split('-')
    return LocalDigits.of(if (p.size == 3) "${p[2]}/${p[1]}/${p[0]}" else iso)
}

// ---- Building blocks -----------------------------------------------------

/** Types a card body as composable, so the widget functions can hand one back. */
private fun card(content: @Composable () -> Unit): @Composable () -> Unit = content

/** The web's Tile: a label, the figure, the working under it. */
@Composable
private fun StatTile(
    label: String,
    value: String,
    working: String? = null,
    tone: Color? = null,
    hint: String? = null,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = AppFontWeight.Bold,
            color = tone ?: dashTone(label),
        )
        working?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        hint?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted)
        }
    }
}

/** A label on the left, the figure on the right. */
@Composable
private fun LineRow(label: String, value: String, tone: Color? = null, bold: Boolean = false, sub: String? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (bold) AppFontWeight.SemiBold else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            sub?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Spacer(Modifier.width(Spacing.sm))
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = AppFontWeight.SemiBold,
            color = tone ?: dashTone(label),
        )
    }
}

@Composable
private fun Foot(text: String) = Text(
    text = text,
    style = MaterialTheme.typography.labelSmall,
    color = MaterialTheme.appColors.textMuted,
    modifier = Modifier.padding(top = Spacing.xs),
)

@Composable
internal fun green() =
    // The strong green reads on white; on the dark and navy cards the palette's
    // brighter green does (the strong one sinks into the navy).
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) MaterialTheme.accents.green else MaterialTheme.appColors.success

/**
 * A dashboard figure's colour from what it is (owner, 30 Dec 2026: the
 * dashboard's figures in colour, not plain ink): money coming in green, money
 * going out red, what is still waiting amber, and everything else -- purchase,
 * stock, a balance, a count -- the brand blue. Read off the English label or
 * key the figure is drawn under; a caller's own tone always wins.
 */
@Composable
internal fun dashTone(name: String): Color {
    // The Bangla words too: a heading given already in Bangla takes the same
    // colour as its English twin (letters decomposed, as the app writes them).
    val n = java.text.Normalizer.normalize(name.lowercase(), java.text.Normalizer.Form.NFD)
    return when {
        Regex("pending|overdue|outstanding|advance|due|waiting|dead|slow|বকেয়া|বাকি|অপেক্ষমাণ|মেয়াদ|অগ্রিম|বিক্রি হয়নি").containsMatchIn(n) -> MaterialTheme.accents.amber
        Regex("payment|paid|expense|reversed|refund|loss|deduct|outgoing|payable|cost|পরিশোধ|প্রদত্ত|খরচ|ব্যয়|ফেরত|প্রদেয়|বহির্গামী|ক্ষতি|কর্তন").containsMatchIn(n) -> outTone()
        Regex("receiv|sales|sale|sold|collect|income|profit|incoming|earn|net sent|বিক্রয়|বিক্রি|প্রাপ্তি|প্রাপ্ত|প্রাপ্য|আদায়|আয়|লাভ|আগত").containsMatchIn(n) -> green()
        // The brand teal is dim on the dark card; the palette's blue reads there.
        else -> if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) MaterialTheme.accents.blue else MaterialTheme.colorScheme.primary
    }
}

@Composable
private fun red() = outTone()

/** The dashboard's red: the palette's own choice for it if it has one, else the accent red. */
@Composable
internal fun outTone(): Color = MaterialTheme.brand.dashboardOut ?: MaterialTheme.accents.red

@Composable
private fun amber() = MaterialTheme.accents.amber

// ---- The range bar ------------------------------------------------------

/** This month / Last month / Custom (web DashboardRangeBar). */
@Composable
internal fun DashboardRangeBar(range: DashboardRange, onRange: (DashboardRange) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = range.preset == DashboardRange.PRESET_THIS_MONTH,
                onClick = {
                    val (f, t) = DashboardRange.thisMonth()
                    onRange(DashboardRange(DashboardRange.PRESET_THIS_MONTH, f, t))
                },
                label = { Text("This month") },
            )
            FilterChip(
                selected = range.preset == DashboardRange.PRESET_LAST_MONTH,
                onClick = {
                    val (f, t) = DashboardRange.lastMonth()
                    onRange(DashboardRange(DashboardRange.PRESET_LAST_MONTH, f, t))
                },
                label = { Text("Last month") },
            )
            FilterChip(
                selected = range.preset == DashboardRange.PRESET_CUSTOM,
                onClick = { onRange(range.copy(preset = DashboardRange.PRESET_CUSTOM)) },
                label = { Text("Custom") },
            )
        }
        if (range.preset == DashboardRange.PRESET_CUSTOM) {
            fun parse(s: String) = s.split('-').takeIf { it.size == 3 }
                ?.let { (y, m, d) -> SimpleDate(y.toInt(), m.toInt(), d.toInt()) }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                AppDateField(
                    label = "From",
                    date = parse(range.from),
                    onPicked = { onRange(range.copy(from = it.toApi())) },
                    modifier = Modifier.weight(1f),
                )
                AppDateField(
                    label = "To",
                    date = parse(range.to),
                    onPicked = { onRange(range.copy(to = it.toApi())) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

// ---- Cards shared by every dashboard -------------------------------------

/** The words for the screen language: [en] in English, [bn] in Bangla (owner, 30 Dec 2026). */
internal fun bn(en: String, bn: String): String = if (LocalDigits.isBangla) bn else en

/** Cash Book · Range (web RangeCashCard.tsx). */
@Composable
internal fun RangeCashSection(cash: JsonObject) {
    val received = cash.jNum("received")
    val payment = cash.jNum("payment")
    val net = received - payment
    Column(Modifier.fillMaxWidth()) {
        SectionTitle("Cash Book · Range")
        LineRow("Range", "${day(cash.jStr("from"))} – ${day(cash.jStr("to"))}")
        Hairline()
        LineRow("Received", money(received), tone = green())
        Hairline()
        LineRow("Payment", money(payment), tone = red())
        Hairline()
        LineRow(bn("Book Balance · ${day(cash.jStr("to"))}", "বই ব্যালেন্স · ${day(cash.jStr("to"))}"), money(cash, "balance"), bold = true)
        Foot(bn("Net ${if (net >= 0) "+" else "−"}${money(kotlin.math.abs(net))} over the range", "এই সময়ে নিট ${if (net >= 0) "+" else "−"}${money(kotlin.math.abs(net))}"))
    }
}

/** All Branches, for a head office (web BranchRollCallCard.tsx); one block per branch. */
@Composable
internal fun BranchRollCallSection(data: JsonObject) {
    val rows = data.jObjs("rows").sortedBy { it.jStr("name").lowercase() }
    Column(Modifier.fillMaxWidth()) {
        SectionTitle("All Branches", trailing = bn("${rows.size} branches", "${count(rows.size.toDouble())}টি শাখা"))
        if (rows.isEmpty()) {
            Foot("No branch could be read.")
            return@Column
        }
        val columns = listOf(
            "sales" to "Today Sales", "purchase" to "Today Purchase",
            "received" to "Today Received", "payment" to "Today Payment",
            "balance" to "Book Balance", "receivable" to "Receivable",
            "overdue" to "60+ Overdue", "payable" to "Payable",
        )
        rows.forEach { row ->
            Hairline()
            Column(Modifier.fillMaxWidth().padding(vertical = Spacing.xs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        row.jStr("name"),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = AppFontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    if (row.jBool("is_head_office")) {
                        Text("H/O", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(Spacing.sm))
                    }
                    Text(day(row.jStr("trx_date")), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                columns.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth()) {
                        pair.forEach { (key, label) ->
                            val v = row.jNum(key)
                            Row(Modifier.weight(1f).padding(end = Spacing.sm)) {
                                Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                                Text(
                                    if (v == 0.0) "—" else money(v),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = AppFontWeight.SemiBold,
                                    color = when {
                                        key == "received" -> green()
                                        key == "payment" -> red()
                                        key == "balance" && v < 0 -> red()
                                        key == "overdue" && v > 0 -> red()
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
        if (rows.size > 1) {
            Hairline()
            columns.forEachIndexed { index, (key, label) ->
                if (index > 0) Hairline()
                LineRow("Total · $label", money(rows.sumOf { it.jNum(key) }))
            }
        }
    }
}

/**
 * Whether the branch has any inter-branch movement to show: a payment, reversal
 * or receipt this month, a transfer still pending (from any month -- it waits to
 * be received or reversed), or a row. With none, the card is left off the
 * dashboard instead of drawing six zeros (owner, 30 Dec 2026).
 */
internal fun hasInterBranchActivity(data: JsonObject): Boolean {
    val s = data.jObj("summary")
    val amounts = listOf("sent_gross_this_month", "sent_this_month", "sent_reversed_this_month", "sent_net_this_month", "received_this_month")
        .any { (s?.jNumOrNull(it) ?: 0.0) != 0.0 }
    val pending = listOf("outgoing_pending", "incoming_pending").any { key ->
        val p = s?.jObj(key)
        (p?.jNumOrNull("amount") ?: 0.0) != 0.0 || (p?.jNumOrNull("count") ?: 0.0) > 0.0
    }
    return amounts || pending || data.jObjs("rows").isNotEmpty()
}

/**
 * Inter-Branch Transfers for this month: the six tiles and the rows (web
 * InterBranchTransfersCard.tsx). Receive and Reverse stay on the
 * Inter-Branch Transfer screens.
 */
@Composable
internal fun InterBranchSection(data: JsonObject, monthLabel: String) {
    val s = data.jObj("summary")
    val rows = data.jObjs("rows")
    Column(Modifier.fillMaxWidth()) {
        SectionTitle("Inter-Branch Transfers", trailing = monthLabel)
        val sent = s?.jNumOrNull("sent_gross_this_month") ?: s?.jNum("sent_this_month") ?: 0.0
        LineRow("Sent (gross)", money(sent), sub = bn("$monthLabel — payments dated this month", "$monthLabel — এই মাসের তারিখের পরিশোধ"))
        Hairline()
        LineRow("Reversed", money(s, "sent_reversed_this_month"), tone = red(), sub = bn("$monthLabel — reversals dated this month", "$monthLabel — এই মাসের তারিখের ফেরত"))
        Hairline()
        LineRow("Net Sent", money(s, "sent_net_this_month"), sub = bn("$monthLabel — this month's payments less those reversed", "$monthLabel — এই মাসের পরিশোধ থেকে ফেরত বাদে"))
        Hairline()
        LineRow("Received", money(s, "received_this_month"), sub = monthLabel)
        Hairline()
        val out = s?.jObj("outgoing_pending")
        LineRow("Outgoing Pending", money(out, "amount"), tone = amber(), sub = bn("${count(out, "count")} transfer(s)", "${count(out, "count")}টি স্থানান্তর"))
        Hairline()
        val inc = s?.jObj("incoming_pending")
        LineRow("Incoming Pending", money(inc, "amount"), tone = amber(), sub = bn("${count(inc, "count")} transfer(s)", "${count(inc, "count")}টি স্থানান্তর"))
        if (rows.isEmpty()) {
            Hairline()
            Foot("No inter-branch transfers this month.")
        }
        rows.forEach { row ->
            Hairline()
            val incoming = row.jStr("direction") == "incoming"
            LineRow(
                label = "${row.jStr("reference")} ${if (incoming) bn("(In)", "(আগত)") else bn("(Out)", "(বহির্গামী)")}",
                value = money(row, "amount"),
                tone = if (incoming) green() else null,
                sub = listOf(
                    day(row.jStr("payment_date")),
                    "${row.jStr("from_branch_name")} → ${row.jStr("to_branch_name")}",
                    row.jStr("status_label"),
                ).filter { it.isNotBlank() }.joinToString(" · "),
            )
        }
        Foot(bn("$monthLabel — payments, receipts and reversals dated in this month.", "$monthLabel — এই মাসের তারিখের পরিশোধ, প্রাপ্তি ও ফেরত।"))
    }
}

/** Stock on Hand (web StockValueCard.tsx). */
@Composable
internal fun StockValueSection(stock: JsonObject) {
    val items = stock.jNum("items")
    val value = stock.jNum("value")
    fun products(n: Double) = bn(if (n == 1.0) "${count(n)} product" else "${count(n)} products", "${count(n)}টি পণ্য")
    Column(Modifier.fillMaxWidth()) {
        SectionTitle("Stock on Hand")
        StatTile(
            label = "Cost of what is in the godown",
            value = money(value),
            working = bn("${products(items)} · ${count(stock, "qty")} on hand", "${products(items)} · মজুদ ${count(stock, "qty")}"),
        )
        val deadItems = stock.jNum("dead_items")
        if (deadItems > 0) {
            Hairline()
            val deadValue = stock.jNum("dead_value")
            LineRow(
                label = bn("Not sold in ${stock.jInt("dead_days") ?: 60} days", "${count((stock.jInt("dead_days") ?: 60).toDouble())} দিনে বিক্রি হয়নি"),
                value = money(deadValue),
                tone = amber(),
                sub = products(deadItems) +
                    if (items > 0 && value > 0) bn(" — ${Math.round(deadValue / value * 100)}% of the godown", " — গুদামের ${LocalDigits.of(Math.round(deadValue / value * 100).toString())}%") else "",
            )
            stock.jObjs("dead").forEach { item ->
                Hairline()
                LineRow(
                    label = item.jStr("name"),
                    value = money(item, "value"),
                    tone = amber(),
                    sub = item.jNumOrNull("idle_days")?.let { bn("${count(it)}d ago", "${count(it)} দিন আগে") } ?: bn("never sold", "কখনও বিক্রি হয়নি"),
                )
            }
        }
    }
}

/** Anything due today or overdue, by the summary's installments band. */
internal fun hasCollection(data: JsonObject): Boolean =
    listOf("today", "overdue").any { (data.jObj(it)?.jNum("count") ?: 0.0) > 0 }

/** Today's and the overdue installments in one line each; a tap opens the list of customers. */
@Composable
internal fun TodayCollectionCard(data: JsonObject, onOpen: () -> Unit) {
    val context = LocalContext.current
    val permissions = remember { ServiceLocator.provideSessionManager(context) }
        .state.collectAsStateWithLifecycle().value.permissions
    if (!Permissions.hasAny(permissions, ReportMenu.permissionsFor("dueInstallments"))) return
    DashCard { Column(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        SectionTitle(stringResource(R.string.collection_title))
        listOf("today" to R.string.collection_today, "overdue" to R.string.collection_overdue).forEachIndexed { index, (key, label) ->
            if (index > 0) Hairline()
            val band = data.jObj(key)
            LineRow(
                label = "${stringResource(label)} (${count(band?.jNum("count") ?: 0.0)})",
                value = money(band, "amount"),
                tone = if (key == "overdue") red() else MaterialTheme.colorScheme.primary,
                bold = true,
            )
        }
        LinkButton(text = stringResource(R.string.collection_open), onClick = onOpen)
    } }
}

/**
 * Whether any installment is overdue, due today or falling due soon -- a count
 * or an amount in any band. With none, the Installments Due card is left off
 * the dashboard instead of three dashes (owner, 30 Dec 2026). Reads both the
 * summary's bands (overdue / today / upcoming) and the real-estate card's flat
 * fields (overdue_* / due_soon_*).
 */
internal fun hasInstallmentsDue(data: JsonObject): Boolean {
    val bands = listOf("overdue", "today", "upcoming").any { key ->
        val b = data.jObj(key)
        (b?.jNumOrNull("count") ?: 0.0) > 0.0 || (b?.jNumOrNull("amount") ?: 0.0) != 0.0
    }
    val flat = listOf("overdue_count", "overdue_amount", "due_soon_count", "due_soon_amount")
        .any { (data.jNumOrNull(it) ?: 0.0) != 0.0 }
    return bands || flat
}

/** Installments Due (web InstallmentDueCard.tsx). */
@Composable
internal fun InstallmentsDueSection(data: JsonObject, onDueList: (() -> Unit)?) {
    val days = data.jInt("days")?.takeIf { it > 0 } ?: 7
    fun hint(n: Double, h: String) = bn(if (n == 1.0) "${count(n)} installment $h" else "${count(n)} installments $h", "${count(n)}টি কিস্তি $h")
    Column(Modifier.fillMaxWidth()) {
        SectionTitle("Installments Due")
        listOf(
            Triple("overdue", "Overdue", bn("past the due date", "মেয়াদ পেরিয়েছে")),
            Triple("today", "Due Today", bn("due today", "আজ দেয়")),
            Triple("upcoming", bn("Next $days days", "আগামী ${count(days.toDouble())} দিন"), bn("falling due inside $days days", "${count(days.toDouble())} দিনের মধ্যে দেয়")),
        ).forEachIndexed { index, (key, label, h) ->
            if (index > 0) Hairline()
            val b = data.jObj(key)
            LineRow(
                label = label,
                value = money(b, "amount"),
                tone = when (key) { "overdue" -> red(); "upcoming" -> amber(); else -> MaterialTheme.colorScheme.primary },
                bold = true,
                sub = hint(b?.jNum("count") ?: 0.0, h),
            )
        }
        Foot(
            bn(
                "What each installment still owes, after early-payment discounts and receipts — the same rule the " +
                    "due list uses, counted on the branch's transaction date rather than today's calendar date.",
                "অগ্রিম পরিশোধের ছাড় ও প্রাপ্তি বাদে প্রতিটি কিস্তির বাকি — বকেয়া তালিকার একই নিয়মে, " +
                    "আজকের ক্যালেন্ডার তারিখ নয়, শাখার লেনদেনের তারিখ ধরে।",
            ),
        )
        onDueList?.let { LinkButton(text = "Due list →", onClick = it) }
    }
}

// ---- Trading dashboard (web TradingDashboard.tsx) ------------------------

/**
 * One trading card's content, or null when it has nothing to draw (the band
 * the server left out, an empty list, a zero variance) -- the web's rule that
 * a band which cannot be read disappears.
 */
internal fun tradingWidget(id: String, p: JsonObject?): (@Composable () -> Unit)? {
    p ?: return null
    val stock = p.jObj("stock")
    val profit = p.jObj("profit")
    val dues = p.jObj("dues")
    val variance = profit?.jNum("variance") ?: 0.0
    val deadDays = stock?.jInt("dead_days") ?: 60
    return when (id) {
        "stock-value" -> stock?.let { s ->
            card {
                StatTile(
                    "Stock value", money(s, "value"), "at what it cost, as at today",
                    tone = MaterialTheme.colorScheme.primary,
                    hint = "Purchase cost of what is still on hand — not what it would sell for",
                )
            }
        }
        "stock-qty" -> stock?.let { s -> card { StatTile("Quantity on hand", qty(s.jNum("qty")), "across every line held") } }
        "stock-lines" -> stock?.let { s -> card { StatTile("Lines in stock", count(s, "items"), "products with something on the floor") } }
        "stock-dead" -> stock?.let { s ->
            card {
                val n = s.jNum("dead_items")
                StatTile(
                    "Not sold in $deadDays days", money(s, "dead_value"),
                    if (n == 1.0) "${count(n)} line sitting still" else "${count(n)} lines sitting still",
                    tone = if (s.jNum("dead_value") > 0) amber() else null,
                )
            }
        }
        "money-asleep" -> stock?.jObjs("dead")?.takeIf { it.isNotEmpty() }?.let { dead ->
            card {
                Column(Modifier.fillMaxWidth()) {
                    SectionTitle("Money Asleep", trailing = "$deadDays+ days")
                    dead.forEach { item ->
                        Hairline()
                        LineRow(
                            label = item.jStr("name"),
                            value = money(item, "value"),
                            tone = amber(),
                            sub = "${qty(item.jNum("qty"))} on hand · " +
                                (item.jNumOrNull("idle_days")?.let { "last sold ${count(it)} days ago" } ?: "never sold"),
                        )
                    }
                    Hairline()
                    val all = stock.jNum("dead_items")
                    LineRow(
                        label = if (dead.size < all) "Worst ${dead.size} of ${count(all)}" else "All of it",
                        value = money(dead.sumOf { it.jNum("value") }),
                        tone = amber(),
                        bold = true,
                    )
                }
            }
        }
        "profit-sales" -> profit?.let { pr ->
            card {
                val n = pr.jNum("invoices")
                StatTile(
                    "Sales", money(pr, "sales"),
                    "${count(n)} ${if (n == 1.0) "invoice" else "invoices"} · ${qty(pr.jNum("sold_qty"))} billed",
                )
            }
        }
        "profit-cogs" -> profit?.let { pr -> card { StatTile("Cost of goods", money(pr, "cogs"), "what the goods that left had cost to buy") } }
        "profit-variance" -> profit?.takeIf { variance != 0.0 }?.let { pr ->
            card {
                StatTile(
                    "Purchase variance", money(variance),
                    if (variance > 0) "short on ${money(pr, "purchase_billed")} billed" else "over on ${money(pr, "purchase_billed")} billed",
                    tone = if (variance > 0) red() else green(),
                    hint = "What this period's purchase bills put on the books, less what the godown took in. Positive means more was paid for than arrived — normal trading, in either direction, and the reason this band's gross profit matches the Profit & Loss report.",
                )
            }
        }
        "profit-gross" -> profit?.let { pr ->
            card {
                StatTile(
                    "Gross profit", money(pr, "gross"),
                    if (variance != 0.0) "sales less cost, less purchase variance" else "sales less cost",
                    tone = if (pr.jNum("gross") < 0) red() else green(),
                )
            }
        }
        "profit-margin" -> profit?.let { pr ->
            card {
                StatTile(
                    "Margin", pr.jNumOrNull("margin")?.let { LocalDigits.of("${it}%") } ?: "—",
                    "before rent, salary and every other expense",
                    hint = "Gross profit as a share of sales. Rent, wages and everything else are not deducted",
                )
            }
        }
        "dues-receivable" -> dues?.let { d -> parseAging(d.jObj("receivable"))?.let { a -> card { DueAgingSection(a) } } }
        "dues-payable" -> dues?.let { d ->
            parseAging(d.jObj("payable"))?.let { a -> card { DueAgingSection(a, title = "Payable Ageing", advanceLabel = "Advance paid") } }
        }
        "dues-net" -> dues?.let { d ->
            card {
                StatTile(
                    "Net position", money(d, "net"), "receivables less payables",
                    tone = if (d.jNum("net") < 0) red() else null,
                    hint = "What customers owe this branch, less what this branch owes its suppliers. Amounts paid ahead are not set against these — a party in credit is a different party, and each side's advance is shown on its own card.",
                )
            }
        }
        "top-profit" -> p.jObjs("top").takeIf { it.isNotEmpty() }?.let { top ->
            card {
                Column(Modifier.fillMaxWidth()) {
                    SectionTitle("What Made the Money", trailing = "by profit")
                    top.forEachIndexed { i, row ->
                        Hairline()
                        val pr = row.jNum("profit")
                        LineRow(
                            label = "${(i + 1).toString().padStart(2, '0')}  ${row.jStr("name")}",
                            value = money(pr),
                            tone = if (pr < 0) red() else green(),
                            sub = "${money(row, "sales")} sold · ${money(row, "cogs")} cost · " +
                                (row.jNumOrNull("margin")?.let { "$it%" } ?: "—"),
                        )
                    }
                    Hairline()
                    val sum = top.sumOf { it.jNum("profit") }
                    val gross = profit?.jNum("gross") ?: 0.0
                    LineRow(
                        label = "Top ${top.size}" + if (gross > 0) " · ${Math.round(sum / gross * 100)}% of gross profit" else "",
                        value = money(sum),
                        tone = if (sum < 0) red() else green(),
                        bold = true,
                    )
                }
            }
        }
        "top-sales" -> rankCard("Top Sales by Quantity", p.jObjs("top_sales"), "qty", p.jInt("top_sales_days") ?: 1)
        "top-sales-value" -> rankCard("Top Sales by Value", p.jObjs("top_sales_value"), "amount", p.jInt("top_sales_days") ?: 1)
        "top-purchase" -> rankCard("Top Purchase by Quantity", p.jObjs("top_purchase"), "qty", p.jInt("top_purchase_days") ?: 1)
        "top-purchase-value" -> rankCard("Top Purchase by Value", p.jObjs("top_purchase_value"), "amount", p.jInt("top_purchase_days") ?: 1)
        else -> null
    }
}

/** A ranked product list (web TradingDashboard productCard). */
private fun rankCard(title: String, rows: List<JsonObject>, metric: String, days: Int): (@Composable () -> Unit)? {
    if (rows.isEmpty()) return null
    val ranked = rows.sortedByDescending { it.jNum(metric) }
    val byQty = metric == "qty"
    fun fmt(v: Double) = if (byQty) qty(v) else money(v)
    return card {
        Column(Modifier.fillMaxWidth()) {
            SectionTitle(title, trailing = if (byQty) "by quantity" else "by value")
            ranked.forEachIndexed { i, row ->
                Hairline()
                LineRow("${(i + 1).toString().padStart(2, '0')}  ${row.jStr("name")}", fmt(row.jNum(metric)))
            }
            Hairline()
            LineRow(
                label = "Top ${ranked.size} · " + if (days == 1) "today" else "last $days days",
                value = fmt(ranked.sumOf { it.jNum(metric) }),
                bold = true,
            )
        }
    }
}

/** The ageing shape the summary and the trading payload share. */
internal fun parseAging(a: JsonObject?): com.example.cashbookbd.data.repository.DueAging? = a?.let {
    com.example.cashbookbd.data.repository.DueAging(
        total = it.jNum("total"),
        parties = it.jNum("parties").toInt(),
        advance = it.jNum("advance"),
        buckets = it.jObjs("buckets").map { b ->
            com.example.cashbookbd.data.repository.AgingBucket(b.jStr("label"), b.jNum("amount"), b.jNum("parties").toInt())
        },
    )
}

/** Said once at the foot when the trading payload could not be read (web nothingReadNote). */
internal const val TRADING_NOTHING_READ =
    "Nothing could be read. These figures are served only to a branch that buys goods and sells them on, and a route cache that has not been cleared since the endpoint was added looks exactly like a branch that does not trade. Nothing here is drawn as nought — a figure this page could not read is left out."

internal const val TRADING_PROFIT_NOTE =
    "Gross profit is worked out from the purchase layers at the moment the page is opened, so it is the same for everyone looking at this branch and it does not write anything. Product Profit/Loss builds its layers afresh each run and can read a little differently on a line received in part units — on those, this page is the closer of the two."

// ---- Real Estate dashboard (web RealEstateDashboard.tsx) -----------------

internal fun realEstateWidget(
    id: String,
    p: JsonObject?,
    onSalesSummary: (() -> Unit)?,
    onDueList: (() -> Unit)?,
): (@Composable () -> Unit)? {
    p ?: return null
    val inventory = p.jObj("inventory")
    val sales = p.jObj("sales")
    val collection = p.jObj("collection")
    val installments = p.jObj("installments")
    val books = p.jObj("books")
    val unit = inventory?.jObj("unit")
    val parking = inventory?.jObj("parking")
    val total = inventory?.jObj("total")
    return when (id) {
        "sales-booked" -> sales?.let { s ->
            card {
                val n = s.jNum("sale_count")
                StatTile("Booked value", money(s, "booked_value"), if (n == 1.0) "${count(n)} live sale, all time" else "${count(n)} live sales, all time")
            }
        }
        "sales-received" -> sales?.let { s -> card { StatTile("Received", money(s, "received"), "confirmed receipts, less refunds", tone = green()) } }
        "sales-outstanding" -> sales?.let { s -> card { StatTile("Outstanding", money(s, "outstanding"), "still to collect", tone = MaterialTheme.colorScheme.primary) } }
        "sales-buyers" -> sales?.let { s ->
            card {
                val parkingOnly = s.jNum("parking_only_sales")
                StatTile(
                    "Buyers", count(s, "buyer_count"),
                    "${count(s, "sale_count")} sales between them" + if (parkingOnly > 0) " · ${count(parkingOnly)} parking only" else "",
                )
            }
        }
        "books-wip" -> books?.let { b -> card { StatTile("Construction WIP", money(b, "wip"), "building cost held until handover") } }
        "books-advance" -> books?.let { b -> card { StatTile("Advance, not yet income", money(b, "advance"), "buyers' money for flats not handed over", tone = amber()) } }
        "books-handover" -> books?.let { b ->
            card {
                StatTile(
                    "Handed over", count(b, "handed_count"),
                    "income ${money(b, "revenue")} · profit ${money(b, "profit")} · landowner ${count(b, "landowner_count")}",
                )
            }
        }
        "inventory-units-left" -> inventory?.let { card { StatTile("Units left", count(unit, "available"), "of ${count(unit, "total")} flats and plots", tone = green()) } }
        "inventory-units-sold" -> inventory?.let { card { StatTile("Units sold", count(unit, "sold"), "of ${count(unit, "total")}") } }
        "inventory-parking-left" -> inventory?.let { card { StatTile("Parking left", count(parking, "available"), "of ${count(parking, "total")} spaces") } }
        "inventory-parking-sold" -> inventory?.let { card { StatTile("Parking sold", count(parking, "sold"), "of ${count(parking, "total")}") } }
        "inventory-withdrawn" -> total?.takeIf { it.jNum("inactive") > 0 }?.let { t ->
            { StatTile("Withdrawn", count(t, "inactive"), "off the market, not for sale", tone = MaterialTheme.appColors.textMuted) }
        }
        "inventory-being-built" -> total?.takeIf { it.jNum("under_development") > 0 }?.let { t ->
            { StatTile("Being built", count(t, "under_development"), "not finished, not yet offered") }
        }
        "projects" -> p.jObjs("by_project").takeIf { it.isNotEmpty() }?.let { projects ->
            card {
                Column(Modifier.fillMaxWidth()) {
                    SectionTitle("Project by project")
                    projects.forEach { pr ->
                        Hairline()
                        val sold = pr.jNum("unit_sold")
                        val unitTotal = pr.jNum("unit_total")
                        val share = if (unitTotal > 0) Math.round(sold / unitTotal * 100).toInt() else 0
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    pr.jStr("project_name").ifBlank { "No project" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = AppFontWeight.SemiBold,
                                )
                                Text(
                                    "${count(sold)} of ${count(unitTotal)} units · ${count(pr, "parking_sold")} of ${count(pr, "parking_total")} parking",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                // The bar measures units only, as the web's.
                                Row(Modifier.padding(top = 4.dp).widthIn(max = 160.dp).fillMaxWidth().height(6.dp).clip(PillShape).background(MaterialTheme.appColors.divider)) {
                                    if (share > 0) Box(Modifier.weight(share.toFloat()).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
                                    if (share < 100) Spacer(Modifier.weight((100 - share).toFloat()))
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    money(pr, "outstanding"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = AppFontWeight.SemiBold,
                                    color = if (pr.jNum("outstanding") > 0) MaterialTheme.colorScheme.primary else MaterialTheme.appColors.textMuted,
                                )
                                Text("of ${money(pr, "booked_value")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(LocalDigits.of("$share%"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted)
                            }
                        }
                    }
                    Foot("What is still owed on each project, against what it was sold for. The schedule behind every one of those sales is on the installment screens, not here.")
                    onSalesSummary?.let { LinkButton(text = "Sales summary →", onClick = it) }
                }
            }
        }
        "collection" -> collection?.let { c ->
            card {
                Column(Modifier.fillMaxWidth()) {
                    SectionTitle("Money taken this month")
                    LineRow("Received", money(c, "received"), tone = green())
                    Hairline()
                    LineRow("Given back", money(c, "refunded"), tone = red())
                    Hairline()
                    LineRow("In net", money(c, "net"), bold = true, tone = MaterialTheme.colorScheme.primary)
                    c.jObjs("by_mode").takeIf { it.isNotEmpty() }?.let { modes ->
                        Foot(modes.joinToString("   ") { "${it.jStr("name")}: ${money(it, "amount")}" })
                    }
                    val n = c.jNum("receipt_count")
                    Foot(
                        "${count(n)} ${if (n == 1.0) "receipt" else "receipts"}, confirmed, in " +
                            "${p.jStr("from").takeIf { it.isNotBlank() }?.let(::day) ?: "—"} to " +
                            "${p.jStr("to").takeIf { it.isNotBlank() }?.let(::day) ?: "—"}",
                    )
                }
            }
        }
        "installments" -> installments?.takeIf { hasInstallmentsDue(it) }?.let { i ->
            card {
                val soon = p.jInt("due_soon_days") ?: 30
                fun hint(n: Double, h: String) = if (n == 1.0) "${count(n)} installment $h" else "${count(n)} installments $h"
                Column(Modifier.fillMaxWidth()) {
                    SectionTitle("Installments")
                    LineRow("Overdue", money(i, "overdue_amount"), tone = red(), bold = true, sub = hint(i.jNum("overdue_count"), "past the due date"))
                    Hairline()
                    LineRow("Due in ${count(soon.toDouble())} days", money(i, "due_soon_amount"), tone = amber(), bold = true, sub = hint(i.jNum("due_soon_count"), "not yet late"))
                    Foot(
                        "What each installment still owes, after early-payment discounts and receipts — the same rule the " +
                            "due list uses, counted on today's calendar date rather than the branch's transaction date.",
                    )
                    onDueList?.let { LinkButton(text = "Due list →", onClick = it) }
                }
            }
        }
        else -> null
    }
}

internal const val REAL_ESTATE_NOTHING_READ =
    "Nothing could be read. These figures need the Real Estate module permission (real.estate.view), and a figure this page cannot read is left out rather than shown as nought. A band that is empty for you is one you are not permitted to see — this page draws no error of its own."

/** "December 2026" for the inter-branch card. */
internal fun monthLabel(month: Int, year: Int): String {
    val names = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )
    return "${names[(month - 1).coerceIn(0, 11)]} ${LocalDigits.of(year.toString())}"
}

