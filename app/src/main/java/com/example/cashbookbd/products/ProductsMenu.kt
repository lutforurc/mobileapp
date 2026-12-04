package com.example.cashbookbd.products

import com.example.cashbookbd.session.MenuPermissions
import com.example.cashbookbd.session.Permission
import com.example.cashbookbd.session.Permissions

/** One entry in the Products menu, mirroring the web sidebar's "Products" group. */
data class ProductItem(
    val key: String,
    val title: String,
    val anyOf: List<String>,
)

/**
 * The Products menu registry — the master-data lists (Brand, Category, Product,
 * Unit). Each is a read-only [com.example.cashbookbd.applist.AppLists] table.
 */
object ProductsMenu {

    const val OPENING_IMPORT_KEY = "productOpeningImport"
    const val STOCK_STATEMENT_KEY = "productStockStatement"
    /** The web's PRODUCT_TABS gate for Product Statement; the route uses it too. */
    val STOCK_STATEMENT_PERMISSIONS = listOf("product.statement.view")

    val all: List<ProductItem> = listOf(
        // The web's order: PRODUCT_TABS, CLASSIFICATION_TABS, STOCK_ALERT_TABS.
        ProductItem("productList", "Product List", listOf("products.view")),
        // The stock statement per product (web 87782eb7), on the web tab's permission.
        ProductItem(STOCK_STATEMENT_KEY, "Product Statement", STOCK_STATEMENT_PERMISSIONS),
        // Opening stock from an Excel sheet (web 98cc067c).
        ProductItem(OPENING_IMPORT_KEY, "Opening Import", listOf("product.opening.edit", "products.edit")),
        ProductItem("categoryList", "Category", listOf("category.view")),
        ProductItem("brandList", "Brand", listOf("brand.list")),
        ProductItem("productGroupList", "Product Group", listOf("product_group.view")),
        ProductItem("packSizeList", "Pack Size", listOf("package.size.view")),
        ProductItem("productUnit", "Product Unit", listOf("product.unit")),
        // The stock alert reports, each on its own web-sidebar permission. The
        // endpoints are scoped to the signed-in user's branch server-side.
        ProductItem("lowStock", "Low Stock", listOf("low.stock")),
        ProductItem("negativeStock", "Negative Stock", listOf("negative.stock")),
        ProductItem("slowMoving", "Slow Moving", listOf("slow.moving")),
        ProductItem("warehouseDifference", "Warehouse Difference", listOf("warehouse.difference")),
    )

    private val byKey: Map<String, ProductItem> = all.associateBy { it.key }

    fun byKey(key: String?): ProductItem? = key?.let { byKey[it] }

    /** True when the user can see the Products parent section at all. */
    // The web rule: a menu opens exactly when one of its entries does.
    fun hasParentAccess(permissions: List<Permission>?): Boolean =
        visible(permissions).isNotEmpty()

    /** Products entries the user is allowed to open, in registry order. */
    fun visible(permissions: List<Permission>?): List<ProductItem> =
        all.filter { Permissions.hasAny(permissions, it.anyOf) }
}
