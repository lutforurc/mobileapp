package com.example.cashbookbd.data.repository

import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.remote.ReportApiService
import com.example.cashbookbd.data.remote.TransactionApiService
import com.example.cashbookbd.ui.reports.model.BranchOption
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/** A product picked from the requisition-item search, with its unit and rate. */
data class InventoryProduct(
    val id: String,
    val name: String,
    /** Unit name (`label_3`), shown as a Qty suffix. */
    val unit: String,
    /** Purchase price (`label_4`) — display-only on the transfer forms, never sent. */
    val purchasePrice: Double?,
    /** The product's own code; blank when it has none. */
    val code: String = "",
) {
    /** "CODE - NAME" when a code exists, the bare name otherwise. */
    val label: String get() = com.example.cashbookbd.core.ProductLabel.of(code, name)
}

/** One pending line of a Branch Issue / Branch Receive batch. */
data class BranchTransferLine(
    val product: InventoryProduct,
    val qty: Double,
    val damagedQty: Double,
    val shortQty: Double,
) {
    val rate: Double get() = product.purchasePrice ?: 0.0
    val amount: Double get() = qty * rate
}

/** One pending line of a Material Issue batch. */
data class MaterialIssueLine(
    val product: InventoryProduct,
    val qty: Double,
    val building: String,
    val workItem: String,
    val note: String,
)

/**
 * The transfer header both `warehouse/transfer/issue` and `.../receive` take.
 * [fromBranchId] is null for Branch Receive's "Self Branch" option.
 */
data class BranchTransferHeader(
    val fromBranchId: Long?,
    val toBranchId: Long,
    val challanNumber: String,
    /** yyyy-MM-dd, or null when unset. */
    val challanDate: String?,
    val receiverName: String,
    val receiverMobile: String,
    val note: String,
    // The web's one Transport input became Driver Name + Driver Mobile
    // (2026-08-02); the server keeps `transport` only for old vouchers.
    val driverName: String,
    val driverMobile: String,
)

/**
 * One challan of the branch transfer registers (`warehouse/transfer/list` /
 * `warehouse/received/list`). transfer_status 1 = in transit (still
 * receivable), 3 = fully received.
 */
data class TransferChallan(
    val id: Long,
    val vrNo: String,
    val challanNumber: String,
    val date: String,
    val fromBranch: String,
    val toBranch: String,
    val status: Int,
    /** On a receive: the issue voucher it was made against (web 2026-12-21). */
    val issueVrNo: String = "",
    /** On a receive: what arrived does not agree with what was sent. */
    val isMismatch: Boolean = false,
    /** Sending branch id (`from_branch`); 0 when absent. */
    val fromBranchId: Long = 0,
    /** Destination branch id (`to_branch`); 0 when absent. */
    val toBranchId: Long = 0,
)

/** One product line of a saved transfer (`warehouse/transfer/details/{id}`). */
data class TransferDetailLine(
    val productId: String,
    val productName: String,
    /** `issued_qty`, falling back to `stock_out` (web WarehouseTransfer.tsx:230). */
    val issuedQty: Double,
    val damagedQty: Double,
    val shortQty: Double,
    /** The cost the goods stand on; null when several rates or none. */
    val rate: Double?,
)

/** A saved transfer's header and lines, as the edit and receive forms read it. */
data class TransferDetails(
    val id: Long,
    /** 1 = issue, 2 = receive. */
    val transferType: Int,
    val vrNo: String,
    val fromBranchId: String,
    val toBranchId: String,
    val challanNumber: String,
    /** yyyy-MM-dd or blank. */
    val challanDate: String,
    val receiverName: String,
    val receiverMobile: String,
    val driverName: String,
    val driverMobile: String,
    val note: String,
    val lines: List<TransferDetailLine>,
)

/** One line of a saved Material Issue (`material-issue/details/{id}`). */
data class MaterialIssueDetailLine(
    val productId: String,
    val productName: String,
    val unit: String,
    val quantity: Double,
    val building: String,
    val workItem: String,
    val note: String,
)

/** A saved Material Issue, read back into the form for editing. */
data class MaterialIssueDetails(
    val id: Long,
    val issueNo: String,
    /** yyyy-MM-dd or blank. */
    val issueDate: String,
    val warehouseId: String,
    val projectId: String,
    val receivedBy: String,
    val note: String,
    val lines: List<MaterialIssueDetailLine>,
)

/** One price a consignment's goods stand on: [qty] units at [rate]. */
data class CostLayer(
    val qty: Double,
    val rate: Double,
    val amount: Double,
)

/** One product's figures on the issued-vs-received comparison. */
data class ComparisonRow(
    val productName: String,
    val issuedQty: Double,
    val receivedQty: Double,
    val damagedQty: Double,
    val shortQty: Double,
    val difference: Double,
    /**
     * The price, where there is one. A consignment that came in at several
     * rates has none — the API sends null rather than their average, because
     * an average is a figure nothing was bought at.
     */
    val rate: Double? = null,
    /** What the line cost in total — real money whatever the rates. */
    val amount: Double = 0.0,
    /** The prices behind [amount], one entry per rate the goods stand on. */
    val costLayers: List<CostLayer> = emptyList(),
)

/**
 * What was sent against what arrived, for one challan. Given a receive, the
 * server answers about the issue behind it — the question is always "against
 * what was sent", whichever end you happen to be looking at.
 */
data class TransferComparison(
    val rows: List<ComparisonRow>,
    val totals: ComparisonRow?,
    /** False while nothing has been received against this challan yet. */
    val isReceived: Boolean,
    /** Which voucher is which: the issue, and every live receive made on it. */
    val issueVrNo: String = "",
    val receiveVrNos: List<String> = emptyList(),
)

/**
 * A transfer submit that reached the server: either it saved a voucher, or it
 * bounced with a stock-shortage list awaiting the user's "transfer anyway".
 */
sealed interface BranchTransferOutcome {
    data class Saved(val vrNo: String, val message: String?) : BranchTransferOutcome

    data class StockShortage(val warning: StockShortageWarning) : BranchTransferOutcome
}

/**
 * Backs the inventory-movement entry forms (Branch Issue / Branch Receive /
 * Material Issue). Loads their pickers and POSTs the store bodies with real
 * JSON number types, branching on the response's `success` field — the backend
 * answers errors as HTTP 201 with `success:false`, so the HTTP status is never
 * the verdict. A 401 sets [Resource.Error.isUnauthorized].
 */
class InventoryMovementRepository(
    private val reportApi: ReportApiService,
    private val transactionApi: TransactionApiService,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    companion object {
        private const val HTTP_UNAUTHORIZED = 401
        private const val HTTP_FORBIDDEN = 403
    }

    /**
     * The transfer's "other side" list (`branch/ddl/all-branch`). Asked for
     * with `own_company=1`: stock cannot move between two companies' books, and
     * for a privileged user the unscoped list is every company's branches.
     */
    suspend fun getAllBranches(): Resource<List<BranchOption>> = withContext(ioDispatcher) {
        safeCall {
            val response = reportApi.get("branch/ddl/all-branch", mapOf("own_company" to "1"))
            response.unauthorizedOrNull()?.let { return@safeCall it }
            if (!response.isSuccessful) {
                return@safeCall Resource.Error("Server error (${response.code()}). Please try again later.")
            }
            val array = unwrap(response.body())?.takeIf { it.isJsonArray }?.asJsonArray
                ?: return@safeCall Resource.Success(emptyList())
            Resource.Success(
                array.mapNotNull { el ->
                    val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                    val id = o.str("id")?.toLongOrNull() ?: return@mapNotNull null
                    BranchOption(id = id, name = com.example.cashbookbd.core.KnownLabels.localOr(o.str("name") ?: "Branch $id", o.str("name_local")))
                }
            )
        }
    }

    /**
     * The challan register: issues (`warehouse/transfer/list`, transfer_type 1)
     * or receives (`warehouse/received/list`). The server scopes to the
     * caller's company and — outside the Head Office — to the branches the
     * caller is party to; it caps the answer at the newest 200 rows.
     */
    suspend fun fetchChallans(
        received: Boolean,
        search: String = "",
        /** Issues: the transfer_status number; receives: `received` or `mismatch`. */
        statusFilter: String = "",
    ): Resource<List<TransferChallan>> =
        withContext(ioDispatcher) {
            safeCall {
                val endpoint = if (received) "warehouse/received/list" else "warehouse/transfer/list"
                val params = buildMap {
                    put("limit", "200")
                    // The issue register would otherwise list receives too —
                    // they live in the same table, told apart by type.
                    if (!received) put("transfer_type", "1")
                    if (search.isNotBlank()) put("search", search.trim())
                    if (statusFilter.isNotBlank()) {
                        put(if (received) "status_filter" else "transfer_status", statusFilter)
                    }
                }
                val response = reportApi.get(endpoint, params)
                response.unauthorizedOrNull()?.let { return@safeCall it }
                if (!response.isSuccessful) {
                    return@safeCall Resource.Error("Server error (${response.code()}). Please try again later.")
                }
                val array = unwrap(response.body())?.takeIf { it.isJsonArray }?.asJsonArray
                    ?: return@safeCall Resource.Success(emptyList())
                Resource.Success(
                    array.mapNotNull { el ->
                        val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                        val id = o.str("id")?.toLongOrNull() ?: return@mapNotNull null
                        TransferChallan(
                            id = id,
                            vrNo = o.str("vr_no").orEmpty(),
                            challanNumber = o.str("challan_number").orEmpty(),
                            date = asDisplayDate(
                                o.str("challan_date")?.ifBlank { null }
                                    ?: o.str("vr_date").orEmpty()
                            ),
                            fromBranch = o.str("from_branch_name").orEmpty(),
                            toBranch = o.str("to_branch_name").orEmpty(),
                            status = o.str("transfer_status")?.toDoubleOrNull()?.toInt() ?: 0,
                            issueVrNo = o.str("issue_vr_no").orEmpty(),
                            isMismatch = o.get("is_mismatch")?.takeUnless { it.isJsonNull }?.asBoolean == true,
                            fromBranchId = (o.str("from_branch") ?: o.str("from_branch_id"))
                                ?.toDoubleOrNull()?.toLong() ?: 0L,
                            toBranchId = (o.str("to_branch") ?: o.str("to_branch_id"))
                                ?.toDoubleOrNull()?.toLong() ?: 0L,
                        )
                    }
                )
            }
        }

    /**
     * `GET warehouse/transfer/details/{id}` — one challan's header and lines,
     * as the web's getBranchTransferDetails reads them
     * (warehouseTransferSlice.tsx:113-125). Feeds the Branch Issue edit
     * (WarehouseTransfer.tsx:190-249) and the receive-against-an-issue prefill
     * (WarehouseReceived.tsx:117-152).
     */
    suspend fun fetchTransferDetails(id: Long): Resource<TransferDetails> = withContext(ioDispatcher) {
        safeCall {
            val response = reportApi.get("warehouse/transfer/details/$id", emptyMap())
            response.unauthorizedOrNull()?.let { return@safeCall it }
            if (!response.isSuccessful) {
                return@safeCall Resource.Error("Server error (${response.code()}). Please try again later.")
            }
            val root = response.body()?.takeIf { it.isJsonObject }?.asJsonObject
            if (root?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean == false) {
                return@safeCall Resource.Error(errorMessageOf(root) ?: "The transfer could not be loaded.")
            }
            val payload = unwrap(root)?.takeIf { it.isJsonObject }?.asJsonObject
            val master = payload?.get("master")?.takeIf { it.isJsonObject }?.asJsonObject
                ?: return@safeCall Resource.Error("The transfer could not be loaded.")
            val lines = payload.get("details")?.takeIf { it.isJsonArray }?.asJsonArray
                ?.mapNotNull { el ->
                    val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                    val productId = o.str("product_id") ?: return@mapNotNull null
                    TransferDetailLine(
                        productId = productId,
                        productName = o.str("product_name").orEmpty(),
                        issuedQty = (o.str("issued_qty") ?: o.str("stock_out"))?.toDoubleOrNull() ?: 0.0,
                        damagedQty = o.str("damaged_qty")?.toDoubleOrNull() ?: 0.0,
                        shortQty = o.str("short_qty")?.toDoubleOrNull() ?: 0.0,
                        rate = o.str("rate")?.toDoubleOrNull(),
                    )
                }.orEmpty()
            Resource.Success(
                TransferDetails(
                    id = master.str("id")?.toLongOrNull() ?: id,
                    transferType = master.str("transfer_type")?.toDoubleOrNull()?.toInt() ?: 0,
                    vrNo = master.str("vr_no").orEmpty(),
                    fromBranchId = master.str("from_branch").orEmpty(),
                    toBranchId = master.str("to_branch").orEmpty(),
                    challanNumber = master.str("challan_number").orEmpty(),
                    challanDate = master.str("challan_date").orEmpty().take(10),
                    receiverName = master.str("receiver_name").orEmpty(),
                    receiverMobile = master.str("receiver_mobile_number").orEmpty(),
                    // A challan raised before the driver split kept it in `reference`.
                    driverName = master.str("driver_name") ?: master.str("reference").orEmpty(),
                    driverMobile = master.str("driver_mobile").orEmpty(),
                    note = master.str("notes").orEmpty(),
                    lines = lines,
                )
            )
        }
    }

    /**
     * `POST warehouse/transfer/destroy/{id}` — the Transfer List's Delete
     * (web TransferList.tsx:117-145). The server refuses one already received
     * or another branch's voucher, and its reason is returned as the error.
     *
     * ⚠️ Deletes a REAL voucher — only after the user confirms.
     */
    suspend fun destroyTransfer(id: Long): Resource<String> = withContext(ioDispatcher) {
        safeCall {
            val response = transactionApi.postObject("warehouse/transfer/destroy/$id", JsonObject())
            response.unauthorizedOrNull()?.let { return@safeCall it }
            if (response.code() == HTTP_FORBIDDEN) {
                return@safeCall Resource.Error("You do not have permission for this action.")
            }
            // A refusal may ride a non-2xx status with the envelope in the error body.
            val root = response.body() ?: runCatching {
                response.errorBody()?.string()?.let(com.google.gson.JsonParser::parseString)
            }.getOrNull()
            val obj = root?.takeIf { it.isJsonObject }?.asJsonObject
                ?: return@safeCall Resource.Error("Server error (${response.code()}). Please try again later.")
            if (obj.get("success")?.takeUnless { it.isJsonNull }?.asBoolean != true) {
                return@safeCall Resource.Error(errorMessageOf(obj) ?: "The transfer could not be deleted.")
            }
            Resource.Success(errorMessageOf(obj) ?: "Transfer deleted.")
        }
    }

    /**
     * `GET material-issue/details/{id}` — one issue read back into the form
     * for editing (web materialIssueSlice.tsx:121-128, MaterialIssue.tsx:114-153).
     */
    suspend fun fetchMaterialIssueDetails(id: Long): Resource<MaterialIssueDetails> = withContext(ioDispatcher) {
        safeCall {
            val response = reportApi.get("material-issue/details/$id", emptyMap())
            response.unauthorizedOrNull()?.let { return@safeCall it }
            if (!response.isSuccessful) {
                return@safeCall Resource.Error("Server error (${response.code()}). Please try again later.")
            }
            val root = response.body()?.takeIf { it.isJsonObject }?.asJsonObject
            if (root?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean == false) {
                return@safeCall Resource.Error(errorMessageOf(root) ?: "The material issue could not be loaded.")
            }
            val payload = unwrap(root)?.takeIf { it.isJsonObject }?.asJsonObject
            val master = payload?.get("master")?.takeIf { it.isJsonObject }?.asJsonObject
                ?: return@safeCall Resource.Error("The material issue could not be loaded.")
            val lines = payload.get("details")?.takeIf { it.isJsonArray }?.asJsonArray
                ?.mapNotNull { el ->
                    val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                    val productId = o.str("product_id") ?: return@mapNotNull null
                    MaterialIssueDetailLine(
                        productId = productId,
                        productName = o.str("product_name").orEmpty(),
                        unit = o.str("unit_name").orEmpty(),
                        quantity = o.str("quantity")?.toDoubleOrNull() ?: 0.0,
                        building = o.str("building").orEmpty(),
                        workItem = o.str("work_item").orEmpty(),
                        note = o.str("note").orEmpty(),
                    )
                }.orEmpty()
            Resource.Success(
                MaterialIssueDetails(
                    id = master.str("id")?.toLongOrNull() ?: id,
                    issueNo = master.str("issue_no").orEmpty(),
                    issueDate = master.str("issue_date").orEmpty().take(10),
                    warehouseId = (master.str("from_warehouse_id") ?: master.str("warehouse_id")).orEmpty(),
                    projectId = master.str("project_id").orEmpty(),
                    receivedBy = master.str("received_by").orEmpty(),
                    note = master.str("note").orEmpty(),
                    lines = lines,
                )
            )
        }
    }

    /** The envelope's own words: `message`, else `error.message`. */
    private fun errorMessageOf(obj: JsonObject): String? =
        obj.str("message")
            ?: obj.get("error")?.takeIf { it.isJsonObject }?.asJsonObject?.str("message")

    /**
     * `GET warehouse/transfer/comparison/{id}` — what was sent against what
     * arrived, product by product. Works from either end: handed a receive, it
     * answers about the issue behind it.
     */
    suspend fun fetchComparison(challanId: Long): Resource<TransferComparison> =
        withContext(ioDispatcher) {
            safeCall {
                val response = reportApi.get("warehouse/transfer/comparison/$challanId", emptyMap())
                response.unauthorizedOrNull()?.let { return@safeCall it }
                if (!response.isSuccessful) {
                    return@safeCall Resource.Error("Server error (${response.code()}). Please try again later.")
                }
                val payload = unwrap(response.body())?.takeIf { it.isJsonObject }?.asJsonObject
                    ?: return@safeCall Resource.Error("Could not load the issued versus received figures.")

                fun JsonObject.toComparisonRow() = ComparisonRow(
                    productName = str("product_name").orEmpty(),
                    issuedQty = str("issued_qty")?.toDoubleOrNull() ?: 0.0,
                    receivedQty = str("received_qty")?.toDoubleOrNull() ?: 0.0,
                    damagedQty = str("damaged_qty")?.toDoubleOrNull() ?: 0.0,
                    shortQty = str("short_qty")?.toDoubleOrNull() ?: 0.0,
                    difference = str("difference")?.toDoubleOrNull() ?: 0.0,
                    // The cost the goods stand on (2026-08-18). Absent on
                    // challans raised before transfers carried their cost.
                    rate = str("rate")?.toDoubleOrNull(),
                    amount = str("amount")?.toDoubleOrNull() ?: 0.0,
                    costLayers = get("cost_layers")?.takeIf { it.isJsonArray }?.asJsonArray
                        ?.mapNotNull { el ->
                            val o = el.takeIf { it.isJsonObject }?.asJsonObject
                                ?: return@mapNotNull null
                            CostLayer(
                                qty = o.str("qty")?.toDoubleOrNull() ?: 0.0,
                                rate = o.str("rate")?.toDoubleOrNull() ?: 0.0,
                                amount = o.str("amount")?.toDoubleOrNull() ?: 0.0,
                            )
                        }
                        .orEmpty(),
                )

                Resource.Success(
                    TransferComparison(
                        rows = payload.get("rows")?.takeIf { it.isJsonArray }?.asJsonArray
                            ?.mapNotNull { el ->
                                el.takeIf { it.isJsonObject }?.asJsonObject?.toComparisonRow()
                            }
                            .orEmpty(),
                        totals = payload.get("totals")?.takeIf { it.isJsonObject }
                            ?.asJsonObject?.toComparisonRow(),
                        isReceived = payload.get("is_received")
                            ?.takeUnless { it.isJsonNull }?.asBoolean == true,
                        issueVrNo = payload.get("issue_voucher")?.takeIf { it.isJsonObject }
                            ?.asJsonObject?.str("vr_no").orEmpty(),
                        receiveVrNos = payload.get("receive_vouchers")?.takeIf { it.isJsonArray }
                            ?.asJsonArray
                            ?.mapNotNull { it.takeIf { e -> e.isJsonObject }?.asJsonObject?.str("vr_no") }
                            .orEmpty(),
                    )
                )
            }
        }

    /**
     * Product search for the line editor (`requisition/items?q=`). Each option
     * carries its unit (`label_3`) and purchase price (`label_4`). Blank queries
     * short-circuit to empty (the endpoint expects a keyword).
     */
    suspend fun searchProducts(query: String): Resource<List<InventoryProduct>> =
        withContext(ioDispatcher) {
            val q = query.trim()
            if (q.isEmpty()) return@withContext Resource.Success(emptyList())
            safeCall {
                val response = reportApi.get("requisition/items", mapOf("q" to q))
                response.unauthorizedOrNull()?.let { return@safeCall it }
                // notFound() maps "no match" to a 404/201 — that's an empty result.
                if (response.code() == 404 || response.code() == 201) {
                    return@safeCall Resource.Success(emptyList())
                }
                if (!response.isSuccessful) {
                    return@safeCall Resource.Error("Server error (${response.code()}). Please try again later.")
                }
                val array = unwrap(response.body())?.takeIf { it.isJsonArray }?.asJsonArray
                    ?: return@safeCall Resource.Success(emptyList())
                Resource.Success(
                    array.mapNotNull { el ->
                        val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                        val id = o.str("value") ?: return@mapNotNull null
                        InventoryProduct(
                            id = id,
                            name = o.str("label") ?: id,
                            unit = o.str("label_3").orEmpty(),
                            purchasePrice = o.str("label_4")?.replace(",", "")?.toDoubleOrNull(),
                            code = o.str("code").orEmpty(),
                        )
                    }
                )
            }
        }

    /**
     * The issuing branch's stock of the chosen product
     * (`warehouse/transfer/available-stock`) — the same figure the save's
     * shortage check reads. Shown inside the Quantity box (web 67e6364f); a
     * failed read simply leaves the box without its suffix.
     */
    suspend fun fetchAvailableStock(branchId: String, productId: String): Resource<Double> =
        withContext(ioDispatcher) {
            safeCall {
                val response = reportApi.get(
                    "warehouse/transfer/available-stock",
                    mapOf("branch_id" to branchId, "product_id" to productId),
                )
                response.unauthorizedOrNull()?.let { return@safeCall it }
                if (!response.isSuccessful) {
                    return@safeCall Resource.Error("Server error (${response.code()}).")
                }
                val data = unwrap(response.body())
                    ?.takeIf { it.isJsonObject }?.asJsonObject
                    ?: return@safeCall Resource.Error("The stock could not be read.")
                Resource.Success(
                    data.str("available")?.replace(",", "")?.toDoubleOrNull() ?: 0.0,
                )
            }
        }

    /** Project/site dropdown (`real-estate/projects/ddl`) — value=id, label=name. */
    suspend fun getProjects(): Resource<List<SelectorOption>> = withContext(ioDispatcher) {
        safeCall {
            val response = reportApi.get("real-estate/projects/ddl", emptyMap())
            response.unauthorizedOrNull()?.let { return@safeCall it }
            if (response.code() == 404 || response.code() == 201) {
                return@safeCall Resource.Success(emptyList())
            }
            if (!response.isSuccessful) {
                return@safeCall Resource.Error("Server error (${response.code()}). Please try again later.")
            }
            val array = unwrap(response.body())?.takeIf { it.isJsonArray }?.asJsonArray
                ?: return@safeCall Resource.Success(emptyList())
            Resource.Success(
                array.mapNotNull { el ->
                    val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                    val id = o.str("value") ?: return@mapNotNull null
                    SelectorOption(id = id, label = o.str("label") ?: id, sublabel = o.str("label_2"))
                }
            )
        }
    }

    /**
     * Branch Issue / Branch Receive store (`warehouse/transfer/issue|receive`,
     * chosen via [endpoint]). [allowNegative] is the "transfer anyway" re-post
     * after the server reported a stock shortage.
     *
     * ⚠️ Posts a REAL transfer voucher server-side — never auto-retry.
     */
    suspend fun submitBranchTransfer(
        endpoint: String,
        header: BranchTransferHeader,
        lines: List<BranchTransferLine>,
        allowNegative: Boolean = false,
        /**
         * A receive made against an issue (web WarehouseReceived.tsx:425-429):
         * the server checks it against the issued quantities and marks the
         * issue received.
         */
        sourceTransferId: Long? = null,
    ): Resource<BranchTransferOutcome> = withContext(ioDispatcher) {
        safeCall {
            val body = JsonObject().apply {
                addProperty("to_branch_id", header.toBranchId)
                header.fromBranchId?.let { addProperty("from_branch_id", it) }
                    ?: add("from_branch_id", JsonNull.INSTANCE)
                addNullableString("challan_number", header.challanNumber)
                addNullableString("challan_date", header.challanDate.orEmpty())
                addNullableString("receiver_name", header.receiverName)
                addNullableString("receiver_mobile_number", header.receiverMobile)
                addNullableString("note", header.note)
                addNullableString("driver_name", header.driverName)
                addNullableString("driver_mobile", header.driverMobile)
                add("table_data", JsonArray().apply {
                    lines.forEach { line ->
                        add(JsonObject().apply {
                            // The server keys each row by the product id as `code`.
                            line.product.id.toIntOrNull()?.let { addProperty("code", it) }
                                ?: addProperty("code", line.product.id)
                            addProperty("qty", line.qty)
                            addProperty("damaged_qty", line.damagedQty)
                            addProperty("short_qty", line.shortQty)
                        })
                    }
                })
                if (allowNegative) addProperty("allow_negative", true)
                sourceTransferId?.let { addProperty("source_transfer_id", it) }
            }

            val response = transactionApi.postObject(endpoint, body)
            response.unauthorizedOrNull()?.let { return@safeCall it }
            if (response.code() == HTTP_FORBIDDEN) {
                return@safeCall Resource.Error("You do not have permission for this action.")
            }

            val obj = response.body()?.takeIf { it.isJsonObject }?.asJsonObject
                ?: return@safeCall Resource.Error("Invalid response from server.")
            val success = obj.get("success")?.takeUnless { it.isJsonNull }
                ?.takeIf { it.isJsonPrimitive }?.asBoolean
            val message = obj.get("message")?.takeUnless { it.isJsonNull }
                ?.takeIf { it.isJsonPrimitive }?.asString?.ifBlank { null }

            if (success == false) {
                // The shared shortage shape — figures per product, plus the
                // pre-worded lines, so the screen can put the question the same
                // way a sale does.
                parseStockShortage(obj)?.let {
                    return@safeCall Resource.Success(BranchTransferOutcome.StockShortage(it))
                }
                return@safeCall Resource.Error(message ?: "The transfer could not be saved.")
            }

            // Success payload is double-nested: data.data.{transfer_id, vr_no, …}.
            val data = obj.getAsJsonObject("data")
                ?.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
            Resource.Success(
                BranchTransferOutcome.Saved(vrNo = data?.str("vr_no").orEmpty(), message = message)
            )
        }
    }

    /**
     * Material Issue store (`material-issue/store`). Returns the user-facing
     * confirmation built from the returned issue/voucher numbers.
     *
     * ⚠️ Posts a REAL voucher server-side — never auto-retry.
     */
    suspend fun submitMaterialIssue(
        endpoint: String,
        issueDate: String,
        fromWarehouseId: Long?,
        projectId: Long? = null,
        /** A hotel names a building instead of a project — §6.6. */
        hotelBuildingId: Long? = null,
        /** The event the issue fed, if any — §6.7. Optional even for a hotel. */
        hotelBookingId: Long? = null,
        receivedBy: String,
        note: String,
        lines: List<MaterialIssueLine>,
    ): Resource<String> = withContext(ioDispatcher) {
        safeCall {
            val body = JsonObject().apply {
                addProperty("issue_date", issueDate)
                fromWarehouseId?.let { addProperty("from_warehouse_id", it) }
                    ?: add("from_warehouse_id", JsonNull.INSTANCE)
                projectId?.let { addProperty("project_id", it) }
                hotelBuildingId?.let { addProperty("hotel_building_id", it) }
                hotelBookingId?.let { addProperty("hotel_booking_id", it) }
                addNullableString("received_by", receivedBy)
                addNullableString("note", note)
                add("items", JsonArray().apply {
                    lines.forEach { line ->
                        add(JsonObject().apply {
                            line.product.id.toIntOrNull()?.let { addProperty("product_id", it) }
                                ?: addProperty("product_id", line.product.id)
                            addProperty("quantity", line.qty)
                            addNullableString("building", line.building)
                            addNullableString("work_item", line.workItem)
                            addNullableString("note", line.note)
                        })
                    }
                })
            }

            val response = transactionApi.postObject(endpoint, body)
            response.unauthorizedOrNull()?.let { return@safeCall it }
            if (response.code() == HTTP_FORBIDDEN) {
                return@safeCall Resource.Error("You do not have permission for this action.")
            }

            val obj = response.body()?.takeIf { it.isJsonObject }?.asJsonObject
                ?: return@safeCall Resource.Error("Invalid response from server.")
            val success = obj.get("success")?.takeUnless { it.isJsonNull }
                ?.takeIf { it.isJsonPrimitive }?.asBoolean
            val message = obj.get("message")?.takeUnless { it.isJsonNull }
                ?.takeIf { it.isJsonPrimitive }?.asString?.ifBlank { null }
            if (success == false) {
                return@safeCall Resource.Error(message ?: "The material issue could not be saved.")
            }

            val data = obj.getAsJsonObject("data")
                ?.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
            val issueNo = data?.str("issue_no")
            val vrNo = data?.str("vr_no")
            Resource.Success(
                when {
                    issueNo != null && vrNo != null -> "Issue No: $issueNo (Voucher $vrNo)"
                    issueNo != null -> "Issue No: $issueNo"
                    else -> message ?: "Material issue saved successfully."
                }
            )
        }
    }

    /**
     * The date as the rest of the app writes it: 15/08/2026, not 2026-08-15.
     * The API sends the day on its own in some rows and with a time attached
     * in others, so the time part is dropped before parsing; anything
     * unparseable passes through untouched rather than becoming a blank.
     */
    private fun asDisplayDate(raw: String): String {
        if (raw.isBlank()) return raw
        val dayPart = raw.substringBefore(' ').substringBefore('T')
        return SimpleDate.fromApi(dayPart)?.toDisplay() ?: raw
    }

    /** Empty strings must go over the wire as null, per the store validators. */
    private fun JsonObject.addNullableString(key: String, value: String) {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) add(key, JsonNull.INSTANCE) else addProperty(key, trimmed)
    }

    /** Peels the `data` / `data.data` envelope produced by `foundData()`. */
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

    /** The primitive at [key] as trimmed text; null when absent/null/non-primitive. */
    private fun JsonObject.str(key: String): String? =
        get(key)?.takeUnless { it.isJsonNull }?.takeIf { it.isJsonPrimitive }
            ?.asString?.trim()?.ifBlank { null }

    /** Shared 401 check for a Retrofit [Response]. */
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
