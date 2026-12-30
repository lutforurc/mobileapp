package com.example.cashbookbd.zakat

import kotlin.math.roundToLong

/**
 * Zakat (web 2026-12-29): its own main menu, right after Halkhata, with one
 * screen — the business's zakatable wealth on a date, read off the Balance
 * Sheet. Needs `zakat.view` and the branch's `zakat_module` switch, as the web
 * sidebar checks; every api/zakat route refuses without the switch.
 */
object ZakatMenu {

    const val PERM_VIEW = "zakat.view"
    const val ROUTE_REPORT = "zakat/report"

    const val RATE = 0.025

    /** Nisab: 7.5 bhori of gold or 52.5 bhori of silver (web NISAB_BHORI). */
    fun nisabBhori(gold: Boolean): Double = if (gold) 7.5 else 52.5

    /** One Balance Sheet group as the server lists it. */
    data class Group(
        val key: String,
        val asset: Boolean,
        val amount: Double,
        val isStock: Boolean,
        val name: String,
        val section: String,
    )

    data class Summary(
        val assets: Double,
        val liabilities: Double,
        val net: Double,
        val nisab: Double,
        val priceMissing: Boolean,
        val reached: Boolean,
        val zakat: Double,
    )

    private fun round2(n: Double) = (n * 100).roundToLong() / 100.0

    /** A group's figure as it counts: a stock group at its typed market value when there is one (web countedAmount). */
    fun counted(group: Group, marketValue: Map<String, String>): Double {
        val typed = if (group.isStock) marketValue[group.key] else null
        return typed?.takeIf { it.isNotBlank() }?.toDoubleOrNull() ?: group.amount
    }

    /** The web's zakatSummary: ticked assets less ticked liabilities; 2.5% once the nisab is reached. */
    fun summary(
        groups: List<Group>,
        included: Map<String, Boolean>,
        marketValue: Map<String, String>,
        gold: Boolean,
        goldPrice: Double,
        silverPrice: Double,
    ): Summary {
        var assets = 0.0
        var liabilities = 0.0
        for (g in groups) {
            if (included[g.key] != true) continue
            val amount = counted(g, marketValue)
            if (g.asset) assets += amount else liabilities += amount
        }
        val net = round2(assets - liabilities)
        val price = if (gold) goldPrice else silverPrice
        val nisab = if (price > 0) round2(price * nisabBhori(gold)) else 0.0
        // No price typed: the nisab is unknown, so nothing is said to be due.
        val reached = nisab > 0 && net >= nisab
        return Summary(
            assets = round2(assets),
            liabilities = round2(liabilities),
            net = net,
            nisab = nisab,
            priceMissing = price <= 0,
            reached = reached,
            zakat = if (reached) round2(net * RATE) else 0.0,
        )
    }
}
