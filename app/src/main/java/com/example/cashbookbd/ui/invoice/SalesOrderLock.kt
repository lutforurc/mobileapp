package com.example.cashbookbd.ui.invoice

import com.example.cashbookbd.core.jAsArr
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jObjects
import com.example.cashbookbd.core.jStr
import com.google.gson.JsonObject

/** One line of the sales order an invoice is raised from. */
data class SalesOrderItem(
    val productId: String,
    val name: String,
    val code: String,
    val unit: String,
    val rate: Double,
    val remaining: Double,
)

/**
 * The sales order a Tiles or Trading invoice is raised from (the web forms'
 * lockedOrder): its customer and rates are fixed, and a product sells only up
 * to what the order still has open. The server holds every save to the same.
 */
data class SalesOrderLock(val id: String, val number: String, val items: List<SalesOrderItem>) {
    fun item(productId: String): SalesOrderItem? = items.firstOrNull { it.productId == productId }

    /** The item when [qty] is more than it has left, else null. */
    fun over(productId: String, qty: Double): SalesOrderItem? =
        item(productId)?.takeIf { qty > it.remaining + 0.000001 }
}

/** `items` as both `invoice/order/search` and the invoice edit's `sales_order` send them. */
internal fun parseOrderItems(order: JsonObject): List<SalesOrderItem> =
    order.get("items").jAsArr()?.jObjects().orEmpty().map {
        SalesOrderItem(
            productId = it.jStr("product_id"), name = it.jStr("product_name"), code = it.jStr("product_code"),
            unit = it.jStr("unit"), rate = it.jNum("order_rate"), remaining = it.jNum("remaining_qty"),
        )
    }
