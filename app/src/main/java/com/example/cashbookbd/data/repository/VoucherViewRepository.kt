package com.example.cashbookbd.data.repository

import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jAsObj
import com.example.cashbookbd.core.jLong
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jNumOrNull
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jPath
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jRows
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.remote.WebApi
import com.google.gson.JsonObject

/**
 * One voucher as the web's VR NO click shows it: `POST
 * electronics/sales/invoice-print`, the call the web's VoucherPrintRegistry
 * makes for every voucher it prints.
 *
 * ⚠️ ONE CALL, EVERY TYPE. The server loads the sale, purchase, both returns,
 * the hotel's item-purchase lines AND the accounting legs on every call, and
 * never asks what type the voucher is (see salesPrintData). So the popup reads
 * whichever of those came back instead of switching on the number's prefix:
 * a cash voucher or a journal has only legs, a sale has lines and legs.
 */
class VoucherViewRepository(private val api: WebApi) {

    /**
     * By [voucherId] (`mt`) when the row carries it, as the web asks: given a
     * number, the server answers with the first voucher of ANY branch that has
     * it. An id that turns out to be some other voucher's is not believed.
     */
    suspend fun load(voucherNo: String, voucherId: Long = 0L): Resource<VoucherView> {
        val byId = if (voucherId > 0) {
            api.post(PATH, JsonObject().apply { addProperty("mt", voucherId) })
                .takeIf { it is Resource.Success && it.data.jPayload().jStr("vr_no").trim() == voucherNo.trim() }
        } else {
            null
        }
        val answer = byId ?: api.post(PATH, JsonObject().apply { addProperty("voucher_no", voucherNo) })
        return when (val result = answer) {
            is Resource.Success -> {
                val data = result.data.jPayload()
                val view = parse(data).let { it.copy(paperKind = paperKind(it.number, data), paperJson = data.toString()) }
                val withLines = if (view.lines.isEmpty()) withStockSlipLines(view, data) else view
                Resource.Success(if (withLines.paperKind == null) withNamedPaper(withLines, data) else withLines)
            }
            is Resource.Error -> result
            Resource.Loading -> Resource.Loading
        }
    }

    /**
     * Product In (25-) and Product Out (26-) keep their lines in their own
     * tables, which invoice-print never loads. The web prints their slips from
     * `product-in/details/{id}?by=trx` / `product-out/details/{id}?by=trx`
     * (VoucherPrintRegistry.printStockSlip), the id being the voucher's own,
     * which invoice-print has just handed back. A failure there leaves the
     * popup with the accounting entries alone, as before.
     */
    private suspend fun withStockSlipLines(view: VoucherView, data: JsonObject): VoucherView {
        val prefix = view.number.substringBefore('-').trim().toIntOrNull()
        val path = when (prefix) {
            25 -> "product-in/details"
            26 -> "product-out/details"
            else -> return view
        }
        val id = data.jStr("id").takeIf { it.isNotBlank() } ?: return view
        val result = api.get("$path/$id", mapOf("by" to "trx"))
        val slip = (result as? Resource.Success)?.data?.jPayload()
        val details = slip?.jObjs("details").orEmpty()
        if (details.isEmpty()) return view.copy(paperKind = null)
        val lines = details.map { line ->
            val quantity = line.jNum("quantity")
            // Product In names its rate and line value; Product Out only the
            // line's cost, which FIFO decided when it was posted.
            val amount = line.jNumOrNull("value") ?: line.jNum("cost")
            val price = line.jNumOrNull("rate") ?: if (quantity != 0.0) amount / quantity else 0.0
            VoucherLine(
                name = line.jStr("product_name"),
                unit = line.jStr("unit_name"),
                quantity = quantity,
                price = price,
                amount = amount,
                serial = line.jStr("note"),
            )
        }
        // The slip paper reads this payload as it came, master and all.
        val paper = if (slip?.jObj("master") != null) slip.toString() else null
        return view.copy(
            lines = lines,
            total = lines.sumOf { it.amount },
            paperKind = if (paper != null) (if (prefix == 25) "product_in" else "product_out") else null,
            paperJson = paper ?: "",
        )
    }

    /**
     * The Delivery and Credit Note vouchers number by a per-database prefix,
     * so the web matches them by the voucher type's NAME (settings/voucher-types)
     * and draws them from their own print data, keyed by the voucher's id --
     * VoucherPrintRegistry.printDeliverySlip / printCreditNote. Any failure
     * keeps the app's own view.
     */
    private suspend fun withNamedPaper(view: VoucherView, data: JsonObject): VoucherView {
        val prefix = view.number.substringBefore('-').trim()
        if (prefix.toIntOrNull() in setOf(1, 2, 3, 4, 5, 7, 9, 10, 12, 13, 25, 26)) return view
        val id = data.jStr("id").toLongOrNull() ?: return view
        val (kind, path) = when (voucherTypeName(prefix)) {
            "delivery" -> "delivery" to "delivery/print-data"
            "credit note" -> "credit_note" to "delivery/cancel-remaining/print-data"
            else -> return view
        }
        val body = JsonObject().apply { addProperty("main_trx_id", id) }
        val paper = (api.post(path, body) as? Resource.Success)?.data?.jPayload() ?: return view
        if (paper.entrySet().isEmpty()) return view
        return view.copy(paperKind = kind, paperJson = paper.toString())
    }

    /** settings/voucher-types: prefix → lower-case name, read once per server. */
    private suspend fun voucherTypeName(prefix: String): String {
        val server = com.example.cashbookbd.core.ServerConfig.currentBaseUrl
        val names = cachedTypeNames?.takeIf { it.first == server }?.second ?: run {
            val result = api.post(TYPES_PATH, JsonObject())
            val payload = (result as? Resource.Success)?.data ?: return ""
            // data.data is the list; jPayload would stop at an array.
            val list = payload.jObj("data")?.get("data")?.takeIf { it.isJsonArray }?.asJsonArray
                ?: payload.get("data")?.takeIf { it.isJsonArray }?.asJsonArray
                ?: return ""
            val map = list.mapNotNull { it.jAsObj() }
                .filter { it.jStr("id").isNotBlank() }
                .associate { it.jStr("id") to it.jStr("name").trim().lowercase() }
            cachedTypeNames = server to map
            map
        }
        return names[prefix.toIntOrNull()?.toString() ?: prefix].orEmpty()
    }

    /**
     * Which of the web's papers draws this voucher -- VoucherPrintRegistry's
     * switch on the number's prefix, read the same way. Null keeps the app's
     * own popup: a voucher the web has no paper for here (delivery, credit
     * note, LPG, a production batch), or one whose payload lacks what its
     * paper needs.
     */
    private fun paperKind(number: String, d: JsonObject): String? {
        val has = { key: String -> d.get(key).jAsObj() != null }
        return when (number.substringBefore('-').trim().toIntOrNull()) {
            3, 10 -> "sales".takeIf { has("sales_master") }
            // The hotel's Accounts Transaction bill numbers in the purchase
            // series but has no purchase master; its lines pick its own paper.
            4, 9 -> if (d.jObjs("item_purchase_lines").isNotEmpty()) "item_purchase"
                else "purchase".takeIf { has("purchase_master") }
            13 -> "sales_return".takeIf { has("sales_return_master") }
            12 -> "purchase_return".takeIf { has("purchase_return_master") }
            1 -> "cash_received"
            2 -> "cash_payment"
            5 -> "journal"
            25, 26 -> null // set by withStockSlipLines once the slip has loaded
            // Production Sales / Return / Purchase number by a per-database
            // prefix and write the ordinary tables, so their master names the paper.
            else -> when {
                has("sales_master") -> "sales"
                has("sales_return_master") -> "sales_return"
                has("purchase_master") -> "purchase"
                else -> null
            }
        }
    }

    /**
     * The LPG voucher behind a voucher number, or null when it is not one --
     * the web's lpgVoucherIdFor (GET lpg/vouchers?q=). On an LPG branch the
     * web opens such a voucher on its LPG view, not a paper; the popup does too.
     */
    suspend fun lpgVoucherId(voucherNo: String, voucherId: Long = 0L): Long? {
        val prefix = voucherNo.substringBefore('-').trim().toIntOrNull()?.toString() ?: return null
        if (prefix !in LPG_PREFIXES) return null
        val result = api.get("lpg/vouchers", mapOf("q" to voucherNo, "per_page" to "10"))
        val rows = (result as? Resource.Success)?.data?.jRows().orEmpty()
        return rows.firstOrNull {
            it.jStr("vr_no") == voucherNo && (voucherId <= 0 || it.jStr("mtm_id").toLongOrNull().let { id -> id == null || id == voucherId })
        }?.jStr("id")?.toLongOrNull()
    }

    /**
     * The get-settings payload the papers' letterhead and footer read (the
     * web store's settings.data). Kept per server for the session: it is the
     * same for every voucher, and a paper without it still draws.
     */
    suspend fun paperSettings(): String {
        val server = com.example.cashbookbd.core.ServerConfig.currentBaseUrl
        cachedSettings?.let { (forServer, json) -> if (forServer == server) return json }
        val result = api.post(SETTINGS_PATH, JsonObject())
        val json = (result as? Resource.Success)?.data?.jPayload()?.toString() ?: return "null"
        cachedSettings = server to json
        return json
    }

    private fun parse(d: JsonObject): VoucherView {
        // Whichever item master this voucher has; at most one comes back.
        val master = MASTERS.firstNotNullOfOrNull { key -> d.get(key).jAsObj()?.let { key to it } }
        val lines = master?.second?.jObjs("details").orEmpty().map { line ->
            val quantity = line.jNum("quantity")
            val price = PRICE_KEYS.firstNotNullOfOrNull { line.jNumOrNull(it) } ?: 0.0
            VoucherLine(
                name = line.jPath("product.name").ifBlank { line.jStr("product_name") },
                unit = line.jPath("product.unit.name"),
                quantity = quantity,
                price = price,
                amount = quantity * price,
                serial = line.jStr("serial_no"),
                free = line.jStr("is_free").let { it == "1" || it.equals("true", true) },
            )
        }.ifEmpty {
            // The hotel's Accounts Transaction bill: no purchase master, its
            // lines in item_purchase_lines (web ItemPurchasePrint).
            d.jObjs("item_purchase_lines").map { line ->
                VoucherLine(
                    name = line.jStr("item_name").ifBlank { line.jStr("head_name") },
                    unit = line.jStr("unit_name"),
                    quantity = line.jNum("quantity"),
                    price = line.jNum("rate"),
                    amount = line.jNum("amount"),
                )
            }
        }

        // acc_transaction_master arrives as a list (hasMany) or an object.
        val accMasters = d.get("acc_transaction_master")?.let { el ->
            when {
                el.isJsonArray -> el.asJsonArray.mapNotNull { it.jAsObj() }
                el.isJsonObject -> listOf(el.asJsonObject)
                else -> emptyList()
            }
        }.orEmpty()
        val legs = accMasters.flatMap { it.jObjs("acc_transaction_details") }
        val entries = legs.map { leg ->
            VoucherEntry(
                account = leg.jPath("coa_l4.name"),
                remarks = leg.jStr("remarks"),
                debit = leg.jNum("debit"),
                credit = leg.jNum("credit"),
            )
        }

        val m = master?.second
        val notes = listOfNotNull(
            m?.jStr("notes"),
            accMasters.firstOrNull()?.jStr("note"),
        ).firstOrNull { it.isNotBlank() }.orEmpty()

        return VoucherView(
            number = d.jStr("vr_no"),
            date = d.jStr("vr_date"),
            branch = d.jPath("branch.name"),
            branchId = d.jLong("branch_id"),
            manualNo = d.jStr("manual_voucher_no"),
            lines = lines,
            total = m?.jNumOrNull("total"),
            discount = m?.jNum("discount") ?: 0.0,
            entries = entries,
            summary = invoiceSummary(master?.first, lines, m, legs),
            party = m?.let { partyOf(it, legs) },
            accountLines = accountLines(d.jStr("vr_no"), legs),
            receiptDiscount = d.jNum("discount"),
            installments = d.jObjs("installments").map { it.jStr("due_date") to it.jNum("amount") },
            notes = notes,
            preparedBy = d.jPath("user.name"),
            approvedBy = d.jPath("approved_user.name").takeIf { d.jStr("is_approved") == "1" }.orEmpty(),
        )
    }

    private companion object {
        const val PATH = "electronics/sales/invoice-print"
        const val SETTINGS_PATH = "settings/get-settings"
        const val TYPES_PATH = "settings/voucher-types"
        /** web LPG_VOUCHER_PREFIXES: sale 3/10, purchase 4/9, cylinder 14, damaged 26, swap money 1/2/5. */
        val LPG_PREFIXES = setOf("1", "2", "3", "4", "5", "9", "10", "14", "26")

        @Volatile
        var cachedTypeNames: Pair<String, Map<String, String>>? = null

        @Volatile
        var cachedSettings: Pair<String, String>? = null
        val MASTERS = listOf("sales_master", "purchase_master", "sales_return_master", "purchase_return_master")
        val PRICE_KEYS = listOf("sales_price", "purchase_price", "return_price", "price", "rate")
    }
}

/**
 * An invoice's closing figures, worked out from the accounting legs exactly as
 * the web's papers do (salesInvoiceDocumentData.ts, purchaseInvoiceDocumentData.ts).
 * Null for anything but a sale or a purchase.
 */
internal fun invoiceSummary(
    masterKey: String?,
    lines: List<VoucherLine>,
    master: JsonObject?,
    legs: List<JsonObject>,
): InvoiceSummary? {
    val sale = when (masterKey) {
        "sales_master" -> true
        "purchase_master" -> false
        else -> return null
    }
    fun on(head: Int) = legs.filter { it.jNum("coa4_id") == head.toDouble() }
    fun charge(vararg heads: Int): Pair<String, Double>? {
        val leg = heads.toList().firstNotNullOfOrNull { on(it).firstOrNull() } ?: return null
        val amount = if (sale) leg.jNum("credit") else leg.jNum("debit").takeIf { it != 0.0 } ?: leg.jNum("credit")
        return (leg.jPath("coa_l4.name") to amount).takeIf { amount != 0.0 }
    }
    val lineTotal = lines.sumOf { it.amount }
    val total = if (sale || lineTotal != 0.0) lineTotal else master?.jNum("total") ?: 0.0
    val charges = listOfNotNull(charge(41), charge(42), if (sale) charge(198) else charge(197, 198))
    val discount = if (sale) {
        on(23).firstOrNull()?.jNum("debit") ?: 0.0
    } else {
        on(40).sumOf { it.jNum("credit") }.takeIf { it != 0.0 } ?: master?.jNum("discount") ?: 0.0
    }
    val net = total + charges.sumOf { it.second } - discount
    val paid = if (sale) on(17).firstOrNull()?.jNum("debit") ?: 0.0 else on(17).sumOf { it.jNum("credit") }
    val due = if (sale) net - paid else maxOf(net - paid, 0.0)
    return InvoiceSummary(sale, total, charges, discount, net, paid, due)
}

/** Who the invoice is with: the bill's own name first, then the party's ledger, as the web's papers read it. */
private fun partyOf(master: JsonObject, legs: List<JsonObject>): VoucherParty? {
    val id = master.jStr("customer_id").ifBlank { master.jStr("supplier_id") }
    val leg = legs.firstOrNull { id.isNotBlank() && it.jStr("coa4_id") == id }
    val info = "coa_l4.cust_party_infos"
    fun first(vararg values: String?) = values.firstOrNull { !it.isNullOrBlank() }.orEmpty()
    val name = first(master.jStr("name"), leg?.jPath("$info.name"), leg?.jPath("coa_l4.name"))
    if (name.isBlank()) return null
    return VoucherParty(
        name = name,
        mobile = first(master.jStr("mobile"), leg?.jPath("$info.mobile")),
        address = first(leg?.jPath("$info.manual_address"), master.jStr("manual_address"), leg?.jPath("$info.address"), master.jStr("address")),
    )
}

/**
 * A cash or bank voucher as the web's paper lists it (getCashVoucherData): only
 * the side it is about -- a payment's debits, a receipt's credits -- each head
 * with its party and remarks. Empty for any other voucher.
 */
internal fun accountLines(number: String, legs: List<JsonObject>): List<VoucherAccountLine> {
    val side = when (number.substringBefore('-').trim().toIntOrNull()) {
        1 -> "credit"
        2 -> "debit"
        else -> return emptyList()
    }
    return legs.filter { it.jNum(side) > 0 }.map { leg ->
        val info = "coa_l4.cust_party_infos"
        VoucherAccountLine(
            head = leg.jPath("coa_l4.name"),
            details = listOf(
                leg.jPath("$info.manual_address").ifBlank { leg.jPath("$info.address") },
                leg.jPath("$info.mobile"),
                leg.jStr("remarks"),
            ).filter { it.isNotBlank() },
            amount = leg.jNum(side),
        )
    }
}

data class VoucherParty(val name: String, val mobile: String, val address: String)

data class VoucherAccountLine(val head: String, val details: List<String>, val amount: Double)

/** Total, charges, discount, net, received (or paid) and due -- the foot of the web's invoice. */
data class InvoiceSummary(
    val isSale: Boolean,
    val total: Double,
    /** Each extra charge under its own account's name ("Installment Charge"). */
    val charges: List<Pair<String, Double>>,
    val discount: Double,
    val net: Double,
    val paid: Double,
    val due: Double,
)

/** What the voucher popup shows. */
data class VoucherView(
    val number: String,
    val date: String,
    val branch: String,
    /** The answer carries the branch's id, seldom its name. */
    val branchId: Long?,
    val manualNo: String,
    /** Product lines: a sale, purchase, return or item-purchase bill. Empty for a cash voucher or journal. */
    val lines: List<VoucherLine>,
    /** The item master's own total, when there is one. */
    val total: Double?,
    val discount: Double,
    /** The accounting legs: every voucher has them, and they carry payments, discounts and charges. */
    val entries: List<VoucherEntry>,
    val notes: String,
    val preparedBy: String,
    val approvedBy: String,
    /** The web paper that draws this voucher (VoucherPaperView kind), or null for the app's own view. */
    val paperKind: String? = null,
    /** That paper's payload, as JSON. */
    val paperJson: String = "",
    /** A sale's or purchase's closing figures; null for any other voucher. */
    val summary: InvoiceSummary? = null,
    val party: VoucherParty? = null,
    /** A cash or bank voucher's heads; empty for any other voucher. */
    val accountLines: List<VoucherAccountLine> = emptyList(),
    /** Written off at collection (a Tiles receipt); 0 otherwise. */
    val receiptDiscount: Double = 0.0,
    /** Due date to amount. */
    val installments: List<Pair<String, Double>> = emptyList(),
)

data class VoucherLine(
    val name: String,
    val unit: String,
    val quantity: Double,
    val price: Double,
    val amount: Double,
    val serial: String = "",
    val free: Boolean = false,
)

data class VoucherEntry(
    val account: String,
    val remarks: String,
    val debit: Double,
    val credit: Double,
)

/**
 * The main_trx_master id in a save's reply, 0 when it names none (the updates
 * answer with a hashed id or nothing; the popup then goes by the number).
 */
internal fun JsonObject?.savedVoucherId(): Long =
    listOf("main_trx_id", "mtm_id", "id").firstNotNullOfOrNull { this?.jLong(it)?.takeIf { id -> id > 0 } } ?: 0L
