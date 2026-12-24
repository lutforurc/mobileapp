package com.example.cashbookbd.data.repository

import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jAsObj
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jNumOrNull
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jPath
import com.example.cashbookbd.core.jPayload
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

    suspend fun load(voucherNo: String): Resource<VoucherView> {
        val body = JsonObject().apply { addProperty("voucher_no", voucherNo) }
        return when (val result = api.post(PATH, body)) {
            is Resource.Success -> {
                val data = result.data.jPayload()
                val view = parse(data)
                Resource.Success(if (view.lines.isEmpty()) withStockSlipLines(view, data) else view)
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
        val details = (result as? Resource.Success)?.data?.jPayload()?.jObjs("details").orEmpty()
        if (details.isEmpty()) return view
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
        return view.copy(lines = lines, total = lines.sumOf { it.amount })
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
        val entries = accMasters.flatMap { it.jObjs("acc_transaction_details") }.map { leg ->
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
            manualNo = d.jStr("manual_voucher_no"),
            lines = lines,
            total = m?.jNumOrNull("total"),
            discount = m?.jNum("discount") ?: 0.0,
            entries = entries,
            notes = notes,
            preparedBy = d.jPath("user.name"),
            approvedBy = d.jPath("approved_user.name").takeIf { d.jStr("is_approved") == "1" }.orEmpty(),
        )
    }

    private companion object {
        const val PATH = "electronics/sales/invoice-print"
        val MASTERS = listOf("sales_master", "purchase_master", "sales_return_master", "purchase_return_master")
        val PRICE_KEYS = listOf("sales_price", "purchase_price", "return_price", "price", "rate")
    }
}

/** What the voucher popup shows. */
data class VoucherView(
    val number: String,
    val date: String,
    val branch: String,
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
