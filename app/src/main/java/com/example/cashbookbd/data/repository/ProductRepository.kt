package com.example.cashbookbd.data.repository

import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.remote.ReportApiService
import com.example.cashbookbd.ui.reports.model.SelectorOption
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

/** The fields the Add Brand form collects (web's "New Brand"). */
data class NewBrand(
    val name: String,
    val address: String,
    val contacts: String,
    /** Optional — the server treats a blank email as null. */
    val email: String,
)

/** The fields the Add Category form collects (web's "New Category"). */
data class NewCategory(
    val name: String,
    val description: String,
)

/** The fields the Add Unit form collects (web's "New Unit"). */
data class NewUnit(
    /** The full unit name — stored server-side as `full_name`. */
    val name: String,
    val shortName: String,
    val description: String,
)

/** The dropdown choices the Add Product form needs, loaded from the DDLs. */
data class ProductFormOptions(
    val categories: List<SelectorOption>,
    val units: List<SelectorOption>,
    val productTypes: List<SelectorOption>,
    val brands: List<SelectorOption>,
)

/**
 * A product as `product/product-edit/{id}` returns it, for the Edit form.
 * [warrantyType]/[warrantyDays] are unpacked from the server's `warranty_days`
 * blob — `{ "<type>": "<label>", "day": <days> }` — like the web's parser.
 */
data class ProductEditData(
    /** The hashed product_id the update endpoint resolves. */
    val productId: String,
    val name: String,
    val description: String,
    val categoryId: String,
    val productType: String,
    val unitId: String,
    val purchasePrice: String,
    val salesPrice: String,
    val orderLevel: String,
    /** Brand id; "0" or blank means none. Echoed back — the server always writes it. */
    val manufactureId: String,
    /** "0" not applicable, "1" warranty, "2" guarantee, "3" custom. */
    val warrantyType: String,
    val warrantyDays: String,
    /** Branch's "Need Code?" — the business's own product code; blank means none. */
    val code: String = "",
    /** Branch's "Need Product Group?" — group id; blank means none. */
    val groupId: String = "",
    /** Branch's "Need Package?" — pack size id; blank means none. */
    val packSizeId: String = "",
    /** Measurement and packaging; blank where the product has none. */
    val measurement: String = "",
    val measurementUnitId: String = "",
    val packageSize: String = "",
    val packageUnitId: String = "",
)

/** The fields the Edit Product form posts back (`product/update`). */
data class ProductUpdate(
    val productId: String,
    val name: String,
    val description: String,
    val categoryId: String,
    val productType: String,
    val unitId: String,
    val purchasePrice: String,
    val salesPrice: String,
    val orderLevel: String,
    val manufactureId: String,
    /** Sent only when the branch's warranty_controll is on, like the web. */
    val warrantyType: String? = null,
    val warrantyDays: String? = null,
    /** Sent only when the branch's need_code/need_product_group/need_package are on. */
    val code: String? = null,
    val groupId: String? = null,
    val packSizeId: String? = null,
    /** Always sent, like the web's formData spread; blank is read as NULL. */
    val measurement: String = "",
    val measurementUnitId: String = "",
    val packageSize: String = "",
    val packageUnitId: String = "",
)

/** The fields the Add Product form collects (web's "New Product"). */
data class NewProduct(
    val categoryId: String,
    val productType: String,
    val name: String,
    val description: String,
    val purchasePrice: String,
    val salesPrice: String,
    val unitId: String,
    /** Brand (manufacturer) — optional; blank means none. */
    val brandId: String,
    /**
     * Opening stock, taken only while the branch is keying openings.
     *
     * Sent, the server receives the stock exactly as the product list does: the
     * quantity, an inventory purchase, the journal voucher and the accounting
     * behind it. A refused opening rolls the product back with it, so there is
     * never a product left behind without the stock it was created for.
     *
     * With serials the quantity is counted from them and [openingQty] is
     * ignored; without them the quantity is required. A blank rate falls back
     * to the purchase price.
     */
    val openingQty: String = "",
    val openingRate: String = "",
    /** One IMEI/serial per line — the server splits on newlines and commas. */
    val openingSerialNo: String = "",
    /** Sent only when the branch's need_code is on — blank means none. */
    val code: String = "",
    /** Sent only when the branch's need_product_group is on — blank means none. */
    val groupId: String = "",
    /** Sent only when the branch's need_package is on — blank means none. */
    val packSizeId: String = "",
    val orderLevel: String = "",
    /** Sent only when the branch's warranty_controll is on, like the web. */
    val warrantyType: String? = null,
    val warrantyDays: String? = null,
    val measurement: String = "",
    val measurementUnitId: String = "",
    val packageSize: String = "",
    val packageUnitId: String = "",
)

/**
 * Writes for the Products master lists. Currently the Brand create
 * (`product/brand/store`), a port of the web's storeBrand.
 */
class ProductRepository(
    private val api: ReportApiService,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    companion object {
        private const val HTTP_UNAUTHORIZED = 401
        private const val SESSION_EXPIRED = "Your session has expired. Please log in again."
        private const val NO_NETWORK = "No internet connection. Please check your network and try again."
    }

    /** Creates a brand (`product/brand/store`). Email is sent only when non-blank. */
    suspend fun storeBrand(brand: NewBrand): Resource<String> = withContext(ioDispatcher) {
        val body = buildMap {
            put("name", brand.name.trim())
            put("address", brand.address.trim())
            put("contacts", brand.contacts.trim())
            brand.email.trim().takeIf { it.isNotEmpty() }?.let { put("email", it) }
        }
        try {
            val response = api.post("product/brand/store", body)
            if (response.code() == HTTP_UNAUTHORIZED) {
                return@withContext Resource.Error(SESSION_EXPIRED, isUnauthorized = true)
            }
            val json = response.jsonBody()
            // A validation failure arrives as notFound() — success:false at 201.
            val rejected = json?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean == false ||
                (!response.isSuccessful && response.code() != 201)
            if (rejected) {
                return@withContext Resource.Error(
                    json?.message() ?: "Server error (${response.code()}). Please try again later."
                )
            }
            Resource.Success(json?.message()?.takeIf { it.isNotBlank() } ?: "Brand saved successfully")
        } catch (e: IOException) {
            Resource.Error(NO_NETWORK)
        } catch (e: HttpException) {
            Resource.Error("Server error (${e.code()}). Please try again later.")
        } catch (e: Exception) {
            Resource.Error("Something went wrong. Please try again.")
        }
    }

    /** Creates a category (`category/api-store`). Both fields are required. */
    suspend fun storeCategory(category: NewCategory): Resource<String> = withContext(ioDispatcher) {
        val body = mapOf(
            // The server expects `category_name`, not `name`.
            "category_name" to category.name.trim(),
            "description" to category.description.trim(),
        )
        try {
            val response = api.post("category/api-store", body)
            if (response.code() == HTTP_UNAUTHORIZED) {
                return@withContext Resource.Error(SESSION_EXPIRED, isUnauthorized = true)
            }
            val json = response.jsonBody()
            // A duplicate name / validation failure arrives as success:false.
            val rejected = json?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean == false ||
                (!response.isSuccessful && response.code() != 201)
            if (rejected) {
                return@withContext Resource.Error(
                    json?.message() ?: "Server error (${response.code()}). Please try again later."
                )
            }
            Resource.Success(json?.message()?.takeIf { it.isNotBlank() } ?: "Category saved successfully")
        } catch (e: IOException) {
            Resource.Error(NO_NETWORK)
        } catch (e: HttpException) {
            Resource.Error("Server error (${e.code()}). Please try again later.")
        } catch (e: Exception) {
            Resource.Error("Something went wrong. Please try again.")
        }
    }

    /** Creates a product unit (`product/unit/store`). All three fields are required. */
    suspend fun storeUnit(unit: NewUnit): Resource<String> = withContext(ioDispatcher) {
        val body = mapOf(
            // `name` is the full unit name; `short_name` the code.
            "name" to unit.name.trim(),
            "short_name" to unit.shortName.trim(),
            "description" to unit.description.trim(),
        )
        try {
            val response = api.post("product/unit/store", body)
            if (response.code() == HTTP_UNAUTHORIZED) {
                return@withContext Resource.Error(SESSION_EXPIRED, isUnauthorized = true)
            }
            val json = response.jsonBody()
            // A duplicate name / validation failure arrives as success:false.
            val rejected = json?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean == false ||
                (!response.isSuccessful && response.code() != 201)
            if (rejected) {
                return@withContext Resource.Error(
                    json?.message() ?: "Server error (${response.code()}). Please try again later."
                )
            }
            Resource.Success(json?.message()?.takeIf { it.isNotBlank() } ?: "Unit saved successfully")
        } catch (e: IOException) {
            Resource.Error(NO_NETWORK)
        } catch (e: HttpException) {
            Resource.Error("Server error (${e.code()}). Please try again later.")
        } catch (e: Exception) {
            Resource.Error("Something went wrong. Please try again.")
        }
    }

    // ---- Edit modes for Brand / Category / Unit (reusing the Add forms) ----

    /** One brand for its edit form (`product/brand/edit/{id}`, web brandSlice.tsx:93-99). */
    suspend fun fetchBrand(id: String): Resource<NewBrand> = readRecord("product/brand/edit/$id") { o ->
        NewBrand(
            name = o.text("name"),
            address = o.text("address"),
            contacts = o.text("contacts"),
            email = o.text("email"),
        )
    }

    /**
     * Saves an edited brand (`product/brand/update` with `id`, web
     * brandSlice.tsx:104-108 / AddBranding.tsx:140). The local-language name is
     * not sent, so the server keeps whatever it holds.
     */
    suspend fun updateBrand(id: String, brand: NewBrand): Resource<String> =
        writeRecord(
            path = "product/brand/update",
            body = buildMap {
                put("id", id)
                put("name", brand.name.trim())
                put("address", brand.address.trim())
                put("contacts", brand.contacts.trim())
                brand.email.trim().takeIf { it.isNotEmpty() }?.let { put("email", it) }
            },
            fallback = "Brand updated successfully.",
        )

    /**
     * One category for its edit form. The API has no single-category read —
     * the web edits from the list row (Category.tsx:89-97) — so the row is
     * found in `category/category-list`.
     */
    suspend fun fetchCategory(id: String): Resource<NewCategory> = withContext(ioDispatcher) {
        try {
            val response = api.get("category/category-list", mapOf("page" to "1", "per_page" to "5000"))
            if (response.code() == HTTP_UNAUTHORIZED) {
                return@withContext Resource.Error(SESSION_EXPIRED, isUnauthorized = true)
            }
            val json = response.jsonBody()
            if (!response.isSuccessful || json?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean == false) {
                return@withContext Resource.Error(
                    json?.message() ?: "Server error (${response.code()}). Please try again later."
                )
            }
            val row = json?.let { firstArray(it) }
                ?.mapNotNull { it.takeIf { e -> e.isJsonObject }?.asJsonObject }
                ?.firstOrNull { it.text("id") == id }
                ?: return@withContext Resource.Error("Category not found.")
            Resource.Success(NewCategory(name = row.text("name"), description = row.text("description")))
        } catch (e: IOException) {
            Resource.Error(NO_NETWORK)
        } catch (e: HttpException) {
            Resource.Error("Server error (${e.code()}). Please try again later.")
        } catch (e: Exception) {
            Resource.Error("Something went wrong. Please try again.")
        }
    }

    /**
     * Saves an edited category: the web posts the same store URL with `id`
     * (Category.tsx:131, categorySlice.tsx:94), which the API treats as an update.
     */
    suspend fun updateCategory(id: String, category: NewCategory): Resource<String> =
        writeRecord(
            path = "category/api-store",
            body = mapOf(
                "id" to id,
                "category_name" to category.name.trim(),
                "description" to category.description.trim(),
            ),
            fallback = "Category updated successfully.",
        )

    /** One unit for its edit form (`product/unit/edit/{id}`, web unitSlice.tsx:80). */
    suspend fun fetchUnit(id: String): Resource<NewUnit> = readRecord("product/unit/edit/$id") { o ->
        // The API answers name = full name, short_name = the code.
        NewUnit(name = o.text("name"), shortName = o.text("short_name"), description = o.text("description"))
    }

    /** Saves an edited unit (`product/unit/update` with `id`, web unitSlice.tsx:95). */
    suspend fun updateUnit(id: String, unit: NewUnit): Resource<String> =
        writeRecord(
            path = "product/unit/update",
            body = mapOf(
                "id" to id,
                "name" to unit.name.trim(),
                "short_name" to unit.shortName.trim(),
                "description" to unit.description.trim(),
            ),
            fallback = "Unit updated successfully.",
        )

    /** GET one record and map its `data` / `data.data` object. */
    private suspend fun <T> readRecord(path: String, map: (JsonObject) -> T): Resource<T> =
        withContext(ioDispatcher) {
            try {
                val response = api.get(path, emptyMap())
                if (response.code() == HTTP_UNAUTHORIZED) {
                    return@withContext Resource.Error(SESSION_EXPIRED, isUnauthorized = true)
                }
                val json = response.jsonBody()
                if (!response.isSuccessful || json?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean == false) {
                    return@withContext Resource.Error(
                        json?.message() ?: "Server error (${response.code()}). Please try again later."
                    )
                }
                var data: JsonObject? = json?.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
                data?.get("data")?.takeIf { it.isJsonObject }?.asJsonObject?.let { data = it }
                val record = data ?: return@withContext Resource.Error("Invalid response from server.")
                Resource.Success(map(record))
            } catch (e: IOException) {
                Resource.Error(NO_NETWORK)
            } catch (e: HttpException) {
                Resource.Error("Server error (${e.code()}). Please try again later.")
            } catch (e: Exception) {
                Resource.Error("Something went wrong. Please try again.")
            }
        }

    /** POST an update; success:false (often at 201) is a refusal with the server's reason. */
    private suspend fun writeRecord(path: String, body: Map<String, String>, fallback: String): Resource<String> =
        withContext(ioDispatcher) {
            try {
                val response = api.post(path, body)
                if (response.code() == HTTP_UNAUTHORIZED) {
                    return@withContext Resource.Error(SESSION_EXPIRED, isUnauthorized = true)
                }
                val json = response.jsonBody()
                val rejected = json?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean == false ||
                    (!response.isSuccessful && response.code() != 201)
                if (rejected) {
                    return@withContext Resource.Error(
                        json?.message() ?: "Server error (${response.code()}). Please try again later."
                    )
                }
                Resource.Success(json?.message()?.takeIf { it.isNotBlank() } ?: fallback)
            } catch (e: IOException) {
                Resource.Error(NO_NETWORK)
            } catch (e: HttpException) {
                Resource.Error("Server error (${e.code()}). Please try again later.")
            } catch (e: Exception) {
                Resource.Error("Something went wrong. Please try again.")
            }
        }

    /** The first array down the `data` chain (a paginator nests it as data.data.data). */
    private fun firstArray(root: JsonObject): JsonArray? {
        var node: JsonElement? = root
        repeat(4) {
            val obj = node?.takeIf { it.isJsonObject }?.asJsonObject ?: return null
            val next = obj.get("data")?.takeUnless { it.isJsonNull } ?: return null
            if (next.isJsonArray) return next.asJsonArray
            node = next
        }
        return null
    }

    /** The primitive at [key] as text; "" when absent or null. */
    private fun JsonObject.text(key: String): String =
        get(key)?.takeUnless { it.isJsonNull }?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()

    /**
     * Loads the Add Product dropdowns: category, unit and product-type from the
     * category DDL (which bundles all three), and brands from the brand DDL.
     * Brands are best-effort — the product's brand is optional, so a brand-DDL
     * failure still yields a usable form.
     */
    suspend fun loadProductFormOptions(): Resource<ProductFormOptions> = withContext(ioDispatcher) {
        try {
            val ddl = api.get("category/category-ddl", emptyMap())
            if (ddl.code() == HTTP_UNAUTHORIZED) {
                return@withContext Resource.Error(SESSION_EXPIRED, isUnauthorized = true)
            }
            val ddlJson = ddl.jsonBody()
            if (ddlJson?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean == false ||
                (!ddl.isSuccessful && ddl.code() != 201)
            ) {
                return@withContext Resource.Error(
                    ddlJson?.message() ?: "Server error (${ddl.code()}). Please try again later."
                )
            }
            val payload = ddlJson?.getAsJsonObject("data")?.getAsJsonObject("data")
            val categories = payload.optionsAt("category")
            val units = payload.optionsAt("unit")
            val productTypes = payload.optionsAt("product_type")

            // Brands: separate DDL, whose payload is an array at data.data.
            val brands = runCatching {
                val brandResp = api.get("product/brand/ddl", emptyMap())
                brandResp.jsonBody()?.getAsJsonObject("data")?.get("data")
                    ?.takeIf { it.isJsonArray }?.asJsonArray?.toOptions().orEmpty()
            }.getOrDefault(emptyList())

            Resource.Success(ProductFormOptions(categories, units, productTypes, brands))
        } catch (e: IOException) {
            Resource.Error(NO_NETWORK)
        } catch (e: HttpException) {
            Resource.Error("Server error (${e.code()}). Please try again later.")
        } catch (e: Exception) {
            Resource.Error("Something went wrong. Please try again.")
        }
    }

    /**
     * Product Group and Pack Size share this exact shape (id, name, description,
     * upsert-by-id) — one pair of methods serves both master lists' add/edit form.
     * There is no GET-by-id edit endpoint; the DDL (an unpaginated full list) already
     * carries name+description, so it doubles as the edit form's prefill source.
     */
    suspend fun fetchMasterEntry(ddlEndpoint: String, id: String): Resource<Pair<String, String>> =
        withContext(ioDispatcher) {
            try {
                val response = api.get(ddlEndpoint, emptyMap())
                if (response.code() == HTTP_UNAUTHORIZED) {
                    return@withContext Resource.Error(SESSION_EXPIRED, isUnauthorized = true)
                }
                val json = response.jsonBody()
                if (json?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean == false) {
                    return@withContext Resource.Error(json.message() ?: "Not found")
                }
                val rows = json?.getAsJsonObject("data")?.get("data")
                    ?.takeIf { it.isJsonArray }?.asJsonArray
                val row = rows?.firstOrNull {
                    it.takeIf { e -> e.isJsonObject }?.asJsonObject
                        ?.get("id")?.takeUnless { e -> e.isJsonNull }?.asString == id
                }?.takeIf { it.isJsonObject }?.asJsonObject
                    ?: return@withContext Resource.Error("Not found")
                val name = row.get("name")?.takeUnless { it.isJsonNull }?.asString.orEmpty()
                val description = row.get("description")?.takeUnless { it.isJsonNull }?.asString.orEmpty()
                Resource.Success(name to description)
            } catch (e: IOException) {
                Resource.Error(NO_NETWORK)
            } catch (e: HttpException) {
                Resource.Error("Server error (${e.code()}). Please try again later.")
            } catch (e: Exception) {
                Resource.Error("Something went wrong. Please try again.")
            }
        }

    /** Upserts a Product Group / Pack Size row (`id` present = update). */
    suspend fun saveMasterEntry(
        storeEndpoint: String,
        nameField: String,
        id: String?,
        name: String,
        description: String,
    ): Resource<String> = withContext(ioDispatcher) {
        val body = buildMap {
            put(nameField, name.trim())
            put("description", description.trim())
            id?.let { put("id", it) }
        }
        try {
            val response = api.post(storeEndpoint, body)
            if (response.code() == HTTP_UNAUTHORIZED) {
                return@withContext Resource.Error(SESSION_EXPIRED, isUnauthorized = true)
            }
            val json = response.jsonBody()
            val rejected = json?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean == false ||
                (!response.isSuccessful && response.code() != 201)
            if (rejected) {
                return@withContext Resource.Error(
                    json?.message() ?: "Server error (${response.code()}). Please try again later."
                )
            }
            Resource.Success(json?.message()?.takeIf { it.isNotBlank() } ?: "Saved successfully")
        } catch (e: IOException) {
            Resource.Error(NO_NETWORK)
        } catch (e: HttpException) {
            Resource.Error("Server error (${e.code()}). Please try again later.")
        } catch (e: Exception) {
            Resource.Error("Something went wrong. Please try again.")
        }
    }

    /** Creates a product (`product/store`). Brand and description are optional. */
    suspend fun storeProduct(product: NewProduct): Resource<String> = withContext(ioDispatcher) {
        val body = buildMap {
            put("category_id", product.categoryId)
            put("product_type", product.productType)
            put("name", product.name.trim())
            put("purchase_price", product.purchasePrice.trim())
            put("sales_price", product.salesPrice.trim())
            put("unit_id", product.unitId)
            product.description.trim().takeIf { it.isNotEmpty() }?.let { put("description", it) }
            product.brandId.takeIf { it.isNotBlank() }?.let { put("manufacture_id", it) }
            // Left out when blank. The server decides there is an opening to
            // receive by these keys being present at all, so sending empty ones
            // would ask it to stock nothing.
            product.openingQty.trim().takeIf { it.isNotEmpty() }?.let { put("opening_qty", it) }
            product.openingRate.trim().takeIf { it.isNotEmpty() }?.let { put("opening_rate", it) }
            product.openingSerialNo.trim().takeIf { it.isNotEmpty() }
                ?.let { put("opening_serial_no", it) }
            product.code.trim().takeIf { it.isNotEmpty() }?.let { put("code", it) }
            product.groupId.takeIf { it.isNotBlank() }?.let { put("group_id", it) }
            product.packSizeId.takeIf { it.isNotBlank() }?.let { put("pack_size_id", it) }
            put("order_level", product.orderLevel.trim())
            product.warrantyType?.let { put("warranty_type", it) }
            product.warrantyDays?.let { put("warranty_days", it.trim()) }
            put("measurement", product.measurement)
            put("measurement_unit_id", product.measurementUnitId)
            put("package_size", product.packageSize)
            put("package_unit_id", product.packageUnitId)
        }
        try {
            val response = api.post("product/store", body)
            if (response.code() == HTTP_UNAUTHORIZED) {
                return@withContext Resource.Error(SESSION_EXPIRED, isUnauthorized = true)
            }
            val json = response.jsonBody()
            // A duplicate name / validation failure arrives as success:false.
            val rejected = json?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean == false ||
                (!response.isSuccessful && response.code() != 201)
            if (rejected) {
                return@withContext Resource.Error(
                    json?.message() ?: "Server error (${response.code()}). Please try again later."
                )
            }
            Resource.Success(json?.message()?.takeIf { it.isNotBlank() } ?: "Product saved successfully")
        } catch (e: IOException) {
            Resource.Error(NO_NETWORK)
        } catch (e: HttpException) {
            Resource.Error("Server error (${e.code()}). Please try again later.")
        } catch (e: Exception) {
            Resource.Error("Something went wrong. Please try again.")
        }
    }

    /** Product Group dropdown (`product-group/product-group-ddl`). Best-effort — optional field. */
    suspend fun loadProductGroups(): Resource<List<SelectorOption>> = withContext(ioDispatcher) {
        runCatching {
            val response = api.get("product-group/product-group-ddl", emptyMap())
            if (response.code() == HTTP_UNAUTHORIZED) {
                return@withContext Resource.Error(SESSION_EXPIRED, isUnauthorized = true)
            }
            val options = response.jsonBody()?.getAsJsonObject("data")?.get("data")
                ?.takeIf { it.isJsonArray }?.asJsonArray?.toOptions().orEmpty()
            Resource.Success(options)
        }.getOrDefault(Resource.Success(emptyList()))
    }

    /** Pack Size dropdown (`pack-size/pack-size-ddl`). Best-effort — optional field. */
    suspend fun loadPackSizes(): Resource<List<SelectorOption>> = withContext(ioDispatcher) {
        runCatching {
            val response = api.get("pack-size/pack-size-ddl", emptyMap())
            if (response.code() == HTTP_UNAUTHORIZED) {
                return@withContext Resource.Error(SESSION_EXPIRED, isUnauthorized = true)
            }
            val options = response.jsonBody()?.getAsJsonObject("data")?.get("data")
                ?.takeIf { it.isJsonArray }?.asJsonArray?.toOptions().orEmpty()
            Resource.Success(options)
        }.getOrDefault(Resource.Success(emptyList()))
    }

    /**
     * Posts a product's opening stock from the Product List's per-row entry
     * (`product/update-qty-rate`), a port of the web's inline IMEI/qty/rate save.
     * Books a REAL opening purchase voucher and sets the item's opening balance.
     * [productId] is the hashed `product_id` the list returns; when [serialNo]
     * has IMEI/serial lines the server counts them as the qty.
     */
    suspend fun updateOpeningStock(
        productId: String,
        branchId: String,
        qty: String,
        rate: String,
        serialNo: String,
    ): Resource<String> = withContext(ioDispatcher) {
        val body = mapOf(
            "product_id" to productId,
            "branch_id" to branchId,
            "qty" to qty,
            "rate" to rate,
            "serial_no" to serialNo,
        )
        try {
            val response = api.post("product/update-qty-rate", body)
            if (response.code() == HTTP_UNAUTHORIZED) {
                return@withContext Resource.Error(SESSION_EXPIRED, isUnauthorized = true)
            }
            val json = response.jsonBody()
            // Missing qty / lookup failures arrive as notFound() — success:false.
            val rejected = json?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean == false ||
                (!response.isSuccessful && response.code() != 201)
            if (rejected) {
                return@withContext Resource.Error(
                    json?.message() ?: "Server error (${response.code()}). Please try again later."
                )
            }
            Resource.Success(json?.message()?.takeIf { it.isNotBlank() } ?: "Opening stock saved successfully")
        } catch (e: IOException) {
            Resource.Error(NO_NETWORK)
        } catch (e: HttpException) {
            Resource.Error("Server error (${e.code()}). Please try again later.")
        } catch (e: Exception) {
            Resource.Error("Something went wrong. Please try again.")
        }
    }

    /**
     * The Product List's measurement save (web f6f7ff4f): the four fields on
     * the same `product/update-qty-rate` endpoint. A payload with no quantity
     * never touches an opening voucher.
     */
    suspend fun saveInlineMeasurement(
        productId: String,
        measurement: String,
        measurementUnitId: String,
        packageSize: String,
        packageUnitId: String,
    ): Resource<String> = withContext(ioDispatcher) {
        val body = mapOf(
            "product_id" to productId,
            "measurement" to measurement,
            "measurement_unit_id" to measurementUnitId,
            "package_size" to packageSize,
            "package_unit_id" to packageUnitId,
        )
        try {
            val response = api.post("product/update-qty-rate", body)
            if (response.code() == HTTP_UNAUTHORIZED) {
                return@withContext Resource.Error(SESSION_EXPIRED, isUnauthorized = true)
            }
            val json = response.jsonBody()
            val rejected = json?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean == false ||
                (!response.isSuccessful && response.code() != 201)
            if (rejected) {
                return@withContext Resource.Error(json?.message() ?: "Could not save the measurement.")
            }
            Resource.Success(json?.message()?.takeIf { it.isNotBlank() } ?: "Product updated successfully.")
        } catch (e: IOException) {
            Resource.Error(NO_NETWORK)
        } catch (e: HttpException) {
            Resource.Error("Server error (${e.code()}). Please try again later.")
        } catch (e: Exception) {
            Resource.Error("Something went wrong. Please try again.")
        }
    }

    /**
     * The product for the Edit form (`GET product/product-edit/{id}`, hashed id
     * in the path exactly as the web sends it). The payload sits at data.data.
     */
    suspend fun fetchProductEdit(productId: String): Resource<ProductEditData> =
        withContext(ioDispatcher) {
            try {
                val response = api.get("product/product-edit/$productId", emptyMap())
                if (response.code() == HTTP_UNAUTHORIZED) {
                    return@withContext Resource.Error(SESSION_EXPIRED, isUnauthorized = true)
                }
                val json = response.jsonBody()
                if (json?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean == false) {
                    return@withContext Resource.Error(json.message() ?: "Product not found")
                }
                val item = json?.getAsJsonObject("data")?.get("data")
                    ?.takeIf { it.isJsonObject }?.asJsonObject
                    ?: return@withContext Resource.Error("Product not found")

                fun str(key: String): String =
                    item.get(key)?.takeUnless { it.isJsonNull }
                        ?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()

                // The web's parseWarrantyDetails: warranty_days is either the
                // stored blob { "<type>": label, "day": days } or a bare value.
                var warrantyType = "0"
                var warrantyDays = ""
                val blob = item.get("warranty_days")?.takeUnless { it.isJsonNull }
                if (blob != null && blob.isJsonObject) {
                    val obj = blob.asJsonObject
                    warrantyType = obj.keySet().firstOrNull { it.toIntOrNull() != null } ?: "0"
                    warrantyDays = obj.get("day")?.takeUnless { it.isJsonNull }
                        ?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                } else if (blob != null && blob.isJsonPrimitive) {
                    warrantyDays = blob.asString
                }

                Resource.Success(
                    ProductEditData(
                        productId = str("product_id").ifBlank { productId },
                        name = str("name"),
                        description = str("description"),
                        categoryId = str("category_id"),
                        productType = str("product_type"),
                        unitId = str("unit_id"),
                        purchasePrice = str("purchase_price"),
                        salesPrice = str("sales_price"),
                        orderLevel = str("order_level"),
                        manufactureId = str("manufacture_id"),
                        warrantyType = warrantyType,
                        warrantyDays = warrantyDays,
                        code = str("code"),
                        groupId = str("group_id"),
                        packSizeId = str("pack_size_id"),
                        measurement = str("measurement"),
                        measurementUnitId = str("measurement_unit_id"),
                        packageSize = str("package_size"),
                        packageUnitId = str("package_unit_id"),
                    )
                )
            } catch (e: IOException) {
                Resource.Error(NO_NETWORK)
            } catch (e: HttpException) {
                Resource.Error("Server error (${e.code()}). Please try again later.")
            } catch (e: Exception) {
                Resource.Error("Something went wrong. Please try again.")
            }
        }

    /**
     * Updates a product (`product/update`). The brand is always echoed —
     * the server writes `manufacture_id` unconditionally, so omitting it would
     * clear the brand. Warranty fields travel only when the branch collects
     * them; the server recomposes its `warranty_days` blob from the pair.
     */
    suspend fun updateProduct(update: ProductUpdate): Resource<String> = withContext(ioDispatcher) {
        val body = buildMap {
            put("product_id", update.productId)
            put("category_id", update.categoryId)
            put("product_type", update.productType)
            put("name", update.name.trim())
            put("description", update.description.trim())
            put("unit_id", update.unitId)
            put("purchase_price", update.purchasePrice.trim())
            put("sales_price", update.salesPrice.trim())
            put("order_level", update.orderLevel.trim())
            put("manufacture_id", update.manufactureId.ifBlank { "0" })
            update.warrantyType?.let { put("warranty_type", it) }
            update.warrantyDays?.let { put("warranty_days", it.trim()) }
            update.code?.trim()?.let { put("code", it) }
            update.groupId?.let { put("group_id", it) }
            update.packSizeId?.let { put("pack_size_id", it) }
            put("measurement", update.measurement)
            put("measurement_unit_id", update.measurementUnitId)
            put("package_size", update.packageSize)
            put("package_unit_id", update.packageUnitId)
        }
        try {
            val response = api.post("product/update", body)
            if (response.code() == HTTP_UNAUTHORIZED) {
                return@withContext Resource.Error(SESSION_EXPIRED, isUnauthorized = true)
            }
            val json = response.jsonBody()
            val rejected = json?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean == false ||
                (!response.isSuccessful && response.code() != 201)
            if (rejected) {
                return@withContext Resource.Error(
                    json?.message() ?: "Server error (${response.code()}). Please try again later."
                )
            }
            Resource.Success(
                json?.message()?.takeIf { it.isNotBlank() } ?: "Product updated successfully."
            )
        } catch (e: IOException) {
            Resource.Error(NO_NETWORK)
        } catch (e: HttpException) {
            Resource.Error("Server error (${e.code()}). Please try again later.")
        } catch (e: Exception) {
            Resource.Error("Something went wrong. Please try again.")
        }
    }

    /**
     * Removes a product's opening stock and sends its voucher to the trash
     * (`product/opening/delete`, hashed `product_id` in the body). The product
     * stays. Refusals — approved voucher, another branch, stock already drawn
     * on — arrive as notFound() (success:false) with the reason in `message`.
     */
    suspend fun deleteProductOpening(productId: String): Resource<String> = withContext(ioDispatcher) {
        try {
            val response = api.post("product/opening/delete", mapOf("product_id" to productId))
            if (response.code() == HTTP_UNAUTHORIZED) {
                return@withContext Resource.Error(SESSION_EXPIRED, isUnauthorized = true)
            }
            val json = response.jsonBody()
            val rejected = json?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean == false ||
                (!response.isSuccessful && response.code() != 201)
            if (rejected) {
                return@withContext Resource.Error(
                    json?.message() ?: "Opening stock could not be deleted."
                )
            }
            Resource.Success(
                json?.message()?.takeIf { it.isNotBlank() } ?: "Opening stock deleted."
            )
        } catch (e: IOException) {
            Resource.Error(NO_NETWORK)
        } catch (e: HttpException) {
            Resource.Error("Server error (${e.code()}). Please try again later.")
        } catch (e: Exception) {
            Resource.Error("Something went wrong. Please try again.")
        }
    }

    /** Maps the `[key]` array of a DDL payload to dropdown options ({id, name}). */
    private fun JsonObject?.optionsAt(key: String): List<SelectorOption> =
        this?.get(key)?.takeIf { it.isJsonArray }?.asJsonArray?.toOptions().orEmpty()

    /** Maps a DDL array of `{id, name}` rows to [SelectorOption]s. */
    private fun JsonArray.toOptions(): List<SelectorOption> = mapNotNull { element ->
        val obj = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
        val id = obj.get("id")?.takeUnless { it.isJsonNull }?.asString ?: return@mapNotNull null
        val label = obj.get("name")?.takeUnless { it.isJsonNull }?.asString?.takeIf { it.isNotBlank() } ?: id
        SelectorOption(id, label)
    }

    /** The response JSON, from body() or a non-2xx errorBody(). */
    private fun Response<JsonElement>.jsonBody(): JsonObject? {
        body()?.takeIf { it.isJsonObject }?.let { return it.asJsonObject }
        val raw = errorBody()?.string()?.takeIf { it.isNotBlank() } ?: return null
        return runCatching { JsonParser.parseString(raw) }.getOrNull()
            ?.takeIf { it.isJsonObject }?.asJsonObject
    }

    /** The reason a write was rejected: `message`, `error.message`, or a field error. */
    private fun JsonObject.message(): String? =
        get("message")?.takeUnless { it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
            ?: getAsJsonObject("error")?.get("message")?.takeUnless { it.isJsonNull }?.asString
                ?.takeIf { it.isNotBlank() }
            ?: firstFieldError()

    /** Reads `errors: {field: ["reason", …]}` — Laravel's per-field validation. */
    private fun JsonObject.firstFieldError(): String? {
        val errors = getAsJsonObject("errors") ?: return null
        return errors.keySet()
            .asSequence()
            .mapNotNull { key -> errors.get(key)?.takeIf { it.isJsonArray }?.asJsonArray }
            .mapNotNull { array -> array.firstOrNull()?.takeIf { it.isJsonPrimitive }?.asString }
            .firstOrNull { it.isNotBlank() }
    }
}
