package com.example.cashbookbd.data.repository

import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.remote.ReportApiService
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/**
 * One product line of an order with something still to deliver.
 *
 * The Order list's own `items[]` already carries what has gone out against a
 * line (`delivered_qty`) and what has not (`remaining_qty`), worked out
 * server-side from the vouchers posted against the order. This report adds no
 * arithmetic of its own -- it only keeps the lines whose remainder is above
 * nought, so it cannot disagree with the list it is read off.
 */
data class UndeliveryLine(
    val orderId: String,
    val orderNumber: String,
    val orderDate: String,
    val orderFor: String,
    val productName: String,
    val unit: String,
    val orderQty: Double,
    /** Null when the order carries no contract quantity (most do not). */
    val contractQty: Double?,
    val deliveredQty: Double,
    val remainingQty: Double,
    val orderRate: Double,
    /** "1" Purchase, "2" Sales, "3" Stock -- splits the closing totals (web e0e2b6a6). */
    val orderType: String = "",
) {
    val remainingAmount: Double get() = remainingQty * orderRate

    /** The web's orderKindOf: the type first, else the number's PO-/DO- prefix. */
    val orderKind: String
        get() = when (orderType.trim()) {
            "1" -> "po"
            "2" -> "do"
            "3" -> "stock"
            else -> if (orderNumber.trim().uppercase().startsWith("PO")) "po" else "do"
        }
}

/**
 * One delivery voucher against an order -- a row of the Order With Transaction
 * table that moved goods (a quantity, a rate or an amount).
 */
data class DeliveryLine(
    val voucherNo: String,
    val date: String,
    val vehicleNo: String,
    val remarks: String,
    val qty: Double,
    val unit: String,
    val rate: Double,
    val amount: Double,
    val freight: Double,
    val dueAmount: Double,
)

/** One order's delivery history: the header facts and every delivery line. */
data class DeliveryHistory(
    val orderNumber: String,
    /** "1" Purchase / "2" Sales / "3" Stock. */
    val orderType: String,
    val orderFor: String,
    val productName: String,
    val unit: String,
    val orderDate: String,
    val contractQty: Double?,
    val orderQty: Double,
    val deliveredQty: Double,
    val lines: List<DeliveryLine>,
) {
    val remainingQty: Double get() = orderQty - deliveredQty
    val deliveryCount: Int get() = lines.size
    val orderTypeLabel: String
        get() = when (orderType) {
            "1" -> "Purchase"
            "2" -> "Sales"
            "3" -> "Stock"
            else -> "Order"
        }
}

/**
 * Backs the two delivery reports the Orders list's red column used to hold in
 * one cell: the **Undelivery Report** (what is still owed, every order) and the
 * **Delivery History** (one order, every delivery, and what was left).
 *
 * Both read endpoints that already exist -- no backend change:
 *  - `invoice/order/list` for the undelivered lines (`items[].delivered_qty`
 *    and `items[].remaining_qty`), and
 *  - `invoice/order/transaction/{id}` for one order's delivery vouchers.
 *
 * A 401 sets [Resource.Error.isUnauthorized]; the API's `success:false`
 * envelope is the verdict on every other failure, never the HTTP status.
 */
class OrderDeliveryRepository(
    private val api: ReportApiService,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    companion object {
        private const val HTTP_UNAUTHORIZED = 401
        private const val HTTP_FORBIDDEN = 403

        /**
         * How many orders are asked for per call while the undelivered set is
         * gathered. The endpoint pages server-side; a remainder read off one
         * page of ten would be a different number on every page turn.
         */
        private const val PAGE_SIZE = 500

        /** A guard against a paging loop that never ends on a bad `last_page`. */
        private const val MAX_PAGES = 100
    }

    /**
     * Every product line with something still to deliver, across every order
     * the filter matches.
     *
     * @param orderType "1" Purchase / "2" Sales / "3" Stock; blank = all.
     * @param status "1" Active / "2" Inactive.
     * @param startDate/endDate yyyy-MM-dd, both optional.
     */
    suspend fun fetchUndelivered(
        orderType: String = "",
        status: String = "1",
        startDate: String = "",
        endDate: String = "",
        search: String = "",
        /**
         * True keeps only lines with a remainder — the report's own question.
         * False keeps every line, which is how a reader checks that a sale
         * against the order was seen at all.
         */
        onlyUndelivered: Boolean = true,
    ): Resource<List<UndeliveryLine>> = withContext(ioDispatcher) {
        safeCall {
            val collected = mutableListOf<UndeliveryLine>()

            var page = 1
            while (page <= MAX_PAGES) {
                val response = api.get(
                    "invoice/order/list",
                    mapOf(
                        "page" to page.toString(),
                        "per_page" to PAGE_SIZE.toString(),
                        "search" to search,
                        "order_type" to orderType,
                        "order_for" to "",
                        "product_id" to "",
                        "start_date" to startDate,
                        "end_date" to endDate,
                        "status" to status,
                    ),
                )
                response.unauthorizedOrNull()?.let { return@safeCall it }
                if (response.code() == 404 || response.code() == 201) {
                    // The backend's "no data found" rides a 404/201 -- an empty
                    // report, not a failure.
                    break
                }
                if (!response.isSuccessful) {
                    return@safeCall Resource.Error(
                        "Server error (${response.code()}). Please try again later."
                    )
                }

                val paginator = unwrap(response.body())
                    ?.takeIf { it.isJsonObject }?.asJsonObject ?: break
                val rows = paginator.arrayAt("data")
                rows.forEach { el ->
                    val order = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
                    collected += undeliveredLines(order, onlyUndelivered)
                }

                val lastPage = paginator.num("last_page").toInt().coerceAtLeast(1)
                if (rows.size() == 0 || page >= lastPage) break
                page += 1
            }

            Resource.Success(collected)
        }
    }

    /**
     * One order's delivery history -- `invoice/order/transaction/{id}`.
     *
     * The endpoint answers every voucher posted against the order, receipts and
     * payments included. Only the rows that moved goods (a quantity, a rate or
     * an amount) are deliveries; the rest belong to Order With Transaction.
     */
    suspend fun fetchDeliveryHistory(orderId: Int): Resource<DeliveryHistory> =
        withContext(ioDispatcher) {
            safeCall {
                val response = api.get("invoice/order/transaction/$orderId", emptyMap())
                response.unauthorizedOrNull()?.let { return@safeCall it }
                if (response.code() == HTTP_FORBIDDEN) {
                    return@safeCall Resource.Error("You do not have permission for this action.")
                }
                val envelope = readEnvelope(response)
                    ?: return@safeCall Resource.Error(
                        "Server error (${response.code()}). Please try again later."
                    )
                if (envelope.success != true) {
                    return@safeCall Resource.Error(
                        envelope.message ?: "Couldn't load this order's deliveries."
                    )
                }
                val root = envelope.data?.takeIf { it.isJsonObject }?.asJsonObject
                    ?: return@safeCall Resource.Error("Invalid response from server.")

                Resource.Success(parseHistory(root))
            }
        }

    // ------------------------------------------------------------------
    // Parsing
    // ------------------------------------------------------------------

    /**
     * The undelivered lines of one order row.
     *
     * A multi-product order lists one line per product, each with its own
     * delivered and remaining figures. An order saved by an older client has no
     * `items` at all, and the flat quantities beside it are the same truth.
     */
    private fun undeliveredLines(order: JsonObject, onlyUndelivered: Boolean): List<UndeliveryLine> {
        val orderId = order.str("id").orEmpty()
        val orderNumber = order.str("order_number") ?: "-"
        val orderDate = order.str("order_date") ?: "-"
        val orderFor = order.str("order_for") ?: "-"
        val items = order.arrayAt("items")

        fun line(
            productName: String,
            unit: String,
            ordered: Double,
            contract: Double?,
            delivered: Double,
            remaining: Double,
            rate: Double,
        ): UndeliveryLine? {
            if (onlyUndelivered && remaining <= 0.0) return null
            return UndeliveryLine(
                orderId = orderId,
                orderNumber = orderNumber,
                orderDate = orderDate,
                orderFor = orderFor,
                productName = productName.ifBlank { "-" },
                unit = unit,
                orderQty = ordered,
                contractQty = contract,
                deliveredQty = delivered,
                remainingQty = remaining,
                orderRate = rate,
                orderType = order.str("order_type").orEmpty(),
            )
        }

        if (items.size() == 0) {
            val ordered = order.num("total_order")
            val delivered = order.num("trx_quantity")
            val remaining = order.optNum("remaining_quantity") ?: (ordered - delivered)
            return listOfNotNull(
                line(
                    productName = order.str("product_name") ?: "-",
                    unit = "",
                    ordered = ordered,
                    contract = order.optNum("contract_order_qty"),
                    delivered = delivered,
                    remaining = remaining,
                    rate = order.num("order_rate"),
                )
            )
        }

        val out = mutableListOf<UndeliveryLine>()
        items.forEach { el ->
            val item = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
            val ordered = item.num("total_order")
            val delivered = item.num("delivered_qty")
            val remaining = item.optNum("remaining_qty") ?: (ordered - delivered)
            line(
                productName = item.str("product_name") ?: "-",
                unit = "",
                ordered = ordered,
                contract = item.optNum("contract_order_qty"),
                delivered = delivered,
                remaining = remaining,
                rate = item.num("order_rate"),
            )?.let(out::add)
        }
        return out
    }

    private fun parseHistory(root: JsonObject): DeliveryHistory {
        val order = root.obj("order")
        val orderFor = root.obj("orderFor")
        val transactions = root.arrayAt("transactions")

        val lines = transactions.mapNotNull { el ->
            val row = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            // A receipt or a payment carries no goods; it belongs to the other
            // report. Freight on its own is not a delivery either.
            val qty = row.num("weight")
            val rate = row.num("rate")
            val amount = row.num("amount")
            if (qty == 0.0 && rate == 0.0 && amount == 0.0) return@mapNotNull null

            DeliveryLine(
                voucherNo = row.str("vr_no") ?: "-",
                date = row.str("date") ?: "-",
                vehicleNo = row.str("vehicle_no").orEmpty(),
                remarks = row.str("remarks").orEmpty(),
                qty = qty,
                unit = row.str("unit").orEmpty(),
                rate = rate,
                amount = amount,
                freight = row.num("freight_charge"),
                dueAmount = row.num("due_amount"),
            )
        }

        val orderQty = order?.num("total_order") ?: 0.0
        val delivered = order?.optNum("trx_quantity") ?: lines.sumOf { it.qty }

        return DeliveryHistory(
            orderNumber = order?.str("order_number") ?: "-",
            orderType = order?.str("order_type").orEmpty(),
            orderFor = order?.str("order_for") ?: orderFor?.str("name") ?: "-",
            productName = order?.str("product_name") ?: "-",
            unit = order?.str("unit").orEmpty(),
            orderDate = order?.str("order_date") ?: "-",
            contractQty = order?.optNum("contract_order_qty"),
            orderQty = orderQty,
            deliveredQty = delivered,
            lines = lines,
        )
    }

    // ------------------------------------------------------------------
    // Envelope & JSON helpers
    // ------------------------------------------------------------------

    private data class Envelope(
        val success: Boolean?,
        val message: String?,
        val data: JsonElement?,
    )

    /** Reads the envelope from whichever side of the response carries it. */
    private fun readEnvelope(response: Response<JsonElement>): Envelope? {
        val root: JsonElement? = if (response.isSuccessful) {
            response.body()
        } else {
            runCatching {
                response.errorBody()?.string()?.let(JsonParser::parseString)
            }.getOrNull()
        }
        val obj = root?.takeIf { it.isJsonObject }?.asJsonObject ?: return null
        val success = obj.get("success")?.takeUnless { it.isJsonNull }
            ?.takeIf { it.isJsonPrimitive }?.asBoolean
        val message = obj.str("message")
        val data = obj.get("data")?.takeUnless { it.isJsonNull }
        val payload = if (data != null && data.isJsonObject) {
            data.asJsonObject.get("data")?.takeUnless { it.isJsonNull } ?: data
        } else {
            data
        }
        return Envelope(success = success, message = message, data = payload)
    }

    /** Peels the `data` / `data.data` wrapper `foundData()` produces. */
    private fun unwrap(root: JsonElement?): JsonElement? {
        if (root == null) return null
        if (!root.isJsonObject) return root
        val obj = root.asJsonObject
        val success = obj.get("success")?.takeUnless { it.isJsonNull }
            ?.takeIf { it.isJsonPrimitive }?.asBoolean
        if (success == false) return null
        val data = obj.get("data")?.takeUnless { it.isJsonNull } ?: return root
        if (data.isJsonObject) {
            val inner = data.asJsonObject.get("data")?.takeUnless { it.isJsonNull }
            if (inner != null) return inner
        }
        return data
    }

    private fun JsonObject.str(key: String): String? =
        get(key)?.takeUnless { it.isJsonNull }?.takeIf { it.isJsonPrimitive }
            ?.asString?.trim()?.ifBlank { null }

    private fun JsonObject.num(key: String): Double = optNum(key) ?: 0.0

    /** The number at [key], or null when absent, null or not numeric. */
    private fun JsonObject.optNum(key: String): Double? =
        get(key)?.takeUnless { it.isJsonNull }?.takeIf { it.isJsonPrimitive }
            ?.asString?.trim()?.toDoubleOrNull()

    private fun JsonObject.obj(key: String): JsonObject? =
        get(key)?.takeUnless { it.isJsonNull }?.takeIf { it.isJsonObject }?.asJsonObject

    private fun JsonObject.arrayAt(key: String): JsonArray =
        get(key)?.takeUnless { it.isJsonNull }?.takeIf { it.isJsonArray }?.asJsonArray ?: JsonArray()

    private fun Response<*>.unauthorizedOrNull(): Resource.Error? =
        if (code() == HTTP_UNAUTHORIZED) {
            Resource.Error("Your session has expired. Please log in again.", isUnauthorized = true)
        } else {
            null
        }

    private inline fun <T> safeCall(block: () -> Resource<T>): Resource<T> = try {
        block()
    } catch (e: IOException) {
        Resource.Error("No internet connection. Please check your network and try again.")
    } catch (e: HttpException) {
        if (e.code() == HTTP_UNAUTHORIZED) {
            Resource.Error("Your session has expired. Please log in again.", isUnauthorized = true)
        } else {
            Resource.Error("Server error (${e.code()}). Please try again later.")
        }
    } catch (e: Exception) {
        Resource.Error("Something went wrong. Please try again.")
    }
}
