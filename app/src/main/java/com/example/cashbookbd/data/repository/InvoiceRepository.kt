package com.example.cashbookbd.data.repository

import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jAsObj
import com.example.cashbookbd.core.jLong
import com.example.cashbookbd.data.remote.ReportApiService
import com.example.cashbookbd.data.remote.TransactionApiService
import com.example.cashbookbd.invoice.InvoiceKind
import com.example.cashbookbd.invoice.InvoiceSpec
import com.example.cashbookbd.ui.invoice.model.CombinedLine
import com.example.cashbookbd.ui.invoice.model.InstallmentInput
import com.example.cashbookbd.ui.invoice.model.InvoiceLine
import com.example.cashbookbd.ui.invoice.model.OrderOption
import com.example.cashbookbd.ui.invoice.model.InvoiceProduct
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException
import java.io.InterruptedIOException

/**
 * An invoice submit that reached the server: either it saved a voucher, or it
 * bounced with the stock-shortage question awaiting the seller's answer —
 * the same two-step the branch transfer's guard uses.
 */
sealed interface InvoiceOutcome {
    /** [vrNo]: the saved voucher's number, blank when the reply named none. */
    data class Saved(val message: String, val vrNo: String = "", val voucherId: Long = 0L) : InvoiceOutcome
    data class StockShortage(val warning: StockShortageWarning) : InvoiceOutcome
}

/** The Trading sales form's invoice-level extras (vehicle + linked orders). */
/** What an update carries beyond the store's body (see [InvoiceRepository.submit]). */
data class InvoiceEditRef(
    val mtmId: String,
    val vrNo: String,
    /** Electronics sales' saved schedule (empty elsewhere). */
    val installments: JsonArray = JsonArray(),
    /** Voucher columns the form does not show, sent back as loaded (manual numbers). */
    val passthrough: Map<String, String> = emptyMap(),
)

data class TradingExtras(
    val vehicleNumber: String = "",
    val salesOrderNumber: String = "",
    val salesOrderText: String = "",
    val purchaseOrderNumber: String = "",
    val purchaseOrderText: String = "",
)

/**
 * Backs the invoice (Sales/Purchase) entry forms: searches the product dropdown
 * and submits the filled-in invoice. The server derives the date, cash/party
 * legs and voucher number, so the body only carries the party account, product
 * lines, paid/received amount, discount and notes.
 */
class InvoiceRepository(
    private val reportApi: ReportApiService,
    private val transactionApi: TransactionApiService,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    companion object {
        private const val HTTP_UNAUTHORIZED = 401
        private const val HTTP_FORBIDDEN = 403
    }

    /** Searches products (`product/ddl/list?q=`); blank/short queries return empty. */
    suspend fun searchProducts(query: String): Resource<List<InvoiceProduct>> = withContext(ioDispatcher) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext Resource.Success(emptyList())
        try {
            val response = reportApi.get("product/ddl/list", mapOf("q" to q))
            if (response.code() == HTTP_UNAUTHORIZED) {
                return@withContext Resource.Error(
                    "Your session has expired. Please log in again.", isUnauthorized = true,
                )
            }
            if (response.code() == 404 || response.code() == 201) {
                return@withContext Resource.Success(emptyList())
            }
            if (!response.isSuccessful) {
                return@withContext Resource.Error("Couldn't search products (${response.code()}).")
            }
            Resource.Success(parseProducts(response.body()))
        } catch (e: IOException) {
            Resource.Error("No internet connection. Please check your network and try again.")
        } catch (e: HttpException) {
            if (e.code() == HTTP_UNAUTHORIZED) {
                Resource.Error("Your session has expired. Please log in again.", isUnauthorized = true)
            } else {
                Resource.Error("Server error (${e.code()}). Please try again later.")
            }
        } catch (e: Exception) {
            Resource.Error("Couldn't search products.")
        }
    }

    /**
     * Searches purchase ([orderType] "1") or sales ("2") orders — or, when
     * [orderType] is null, every order (the Cash Received picker) — via
     * `invoice/order/search`. Blank/short (<3-char) queries return empty,
     * matching the web picker.
     */
    suspend fun searchOrders(query: String, orderType: String? = null, minChars: Int = 3): Resource<List<OrderOption>> =
        withContext(ioDispatcher) {
            val q = query.trim()
            if (q.length < minChars) return@withContext Resource.Success(emptyList())
            try {
                val response = reportApi.get(
                    "invoice/order/search",
                    buildMap {
                        put("q", q)
                        orderType?.let { put("order_type", it) }
                    },
                )
                if (response.code() == HTTP_UNAUTHORIZED) {
                    return@withContext Resource.Error(
                        "Your session has expired. Please log in again.", isUnauthorized = true,
                    )
                }
                if (response.code() == 404 || response.code() == 201) {
                    return@withContext Resource.Success(emptyList())
                }
                if (!response.isSuccessful) {
                    return@withContext Resource.Error("Couldn't search orders (${response.code()}).")
                }
                Resource.Success(parseOrders(response.body()))
            } catch (e: IOException) {
                Resource.Error("No internet connection. Please check your network and try again.")
            } catch (e: HttpException) {
                if (e.code() == HTTP_UNAUTHORIZED) {
                    Resource.Error("Your session has expired. Please log in again.", isUnauthorized = true)
                } else {
                    Resource.Error("Server error (${e.code()}). Please try again later.")
                }
            } catch (e: Exception) {
                Resource.Error("Couldn't search orders.")
            }
        }

    /**
     * Submits the invoice; returns the server's voucher/success message.
     *
     * [electronics] routes a sales invoice to the Electronics (Computer and
     * Accessories) endpoint and adds `serial_no` to each product line, mirroring
     * the web's business-type-specific sales form.
     *
     * [allowNegative] is the seller's "Continue" after the server put the
     * stock-shortage question: the very same invoice, re-posted with
     * `allow_negative`. A branch that blocks ignores it server-side.
     *
     * ⚠️ Posts a REAL voucher server-side — never auto-retry.
     */
    /**
     * Loads a saved Sales/Purchase invoice for editing through the variant's
     * own edit endpoint — the web's searchInvoice. A credit sale (10-) or
     * credit purchase (9-) was booked as a journal and is looked up as one.
     */
    /**
     * Who wrote and approved the invoice the last [loadForEdit] read (web
     * VoucherAudit footer); null before a load, or when the reply named nobody.
     */
    @Volatile
    var lastEditAudit: VoucherAuditInfo? = null
        private set

    suspend fun loadForEdit(
        spec: InvoiceSpec,
        vrNo: String,
        electronics: Boolean,
        trading: Boolean,
    ): Resource<InvoiceEdit> = withContext(ioDispatcher) {
        val sales = spec.kind == InvoiceKind.SALES
        lastEditAudit = null
        val endpoint = when {
            sales && electronics -> "electronics/sales/edit"
            sales -> "trading/sales/api-edit"
            electronics -> "electronics/purchase/edit"
            trading -> "trading/purchase/api-edit"
            else -> "construction/purchase/api-edit"
        }
        val body = JsonObject().apply {
            addProperty("invoiceNo", vrNo.trim())
            if (sales) {
                addProperty("salesType", com.example.cashbookbd.navigation.VoucherEdit.salesType(vrNo))
            } else {
                addProperty("purchaseType", com.example.cashbookbd.navigation.VoucherEdit.purchaseType(vrNo))
            }
        }
        try {
            val response = transactionApi.postObject(endpoint, body)
            if (response.code() == HTTP_UNAUTHORIZED) {
                return@withContext Resource.Error("Your session has expired. Please log in again.", isUnauthorized = true)
            }
            val root = response.body()?.takeIf { it.isJsonObject }?.asJsonObject
                ?: return@withContext Resource.Error("Server error (${response.code()}). Please try again later.")
            lastEditAudit = parseVoucherAudit(root)
            parseInvoiceEdit(root, sales)
        } catch (e: IOException) {
            Resource.Error("No internet connection. Please check your network and try again.")
        } catch (e: Exception) {
            Resource.Error("Something went wrong. Please try again.")
        }
    }

    /**
     * The party's signed balance before the bill being written (web
     * usePreviousBalance, SalesBalanceSummary.tsx:26-61): `trading/cash/received/
     * previous-balance`, with [excludeMtmId] keeping a bill under edit from
     * counting itself. The cash head (17) and an empty party carry nothing; a
     * figure that cannot be read is nought, as on the web.
     */
    suspend fun fetchPreviousBalance(account: String, excludeMtmId: String = ""): Double = withContext(ioDispatcher) {
        if (account.isBlank() || account == "17") return@withContext 0.0
        try {
            val response = reportApi.get(
                "trading/cash/received/previous-balance",
                mapOf("account" to account, "exclude_mtm_id" to excludeMtmId, "allow_negative" to "1"),
            )
            val root = response.body()?.takeIf { it.isJsonObject }?.asJsonObject ?: return@withContext 0.0
            val data = root.get("data").jAsObj()
            val payload = data?.get("data").jAsObj() ?: data ?: root
            payload.get("balance")?.takeIf { it.isJsonPrimitive }?.asString?.replace(",", "")?.trim()?.toDoubleOrNull() ?: 0.0
        } catch (e: Exception) {
            0.0
        }
    }

    /**
     * What was typed before in this box (the web's datalists): `field` is
     * `vehicle_no` or `notes`, [path] one of [SUGGESTIONS_SALES],
     * [SUGGESTIONS_PURCHASE], [SUGGESTIONS_COMBINED]. Decorative: a failure is
     * an empty list. Trimmed, blanks and repeats dropped (web normalizeSuggestionItems).
     */
    suspend fun fetchSuggestions(path: String, field: String, query: String): List<String> = withContext(ioDispatcher) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext emptyList()
        try {
            val response = reportApi.get(path, mapOf("field" to field, "q" to q))
            val root = response.body()?.takeIf { it.isJsonObject }?.asJsonObject ?: return@withContext emptyList()
            val array = root.get("data").jAsObj()?.get("data")?.takeIf { it.isJsonArray }?.asJsonArray
                ?: return@withContext emptyList()
            array.mapNotNull { el ->
                el.takeIf { it.isJsonPrimitive }?.asString?.trim()?.ifBlank { null }
            }.distinct()
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun submit(
        spec: InvoiceSpec,
        party: TxnSelection,
        lines: List<InvoiceLine>,
        amount: String,
        discount: Double,
        notes: String,
        invoiceNo: String,
        invoiceDate: String = "",
        electronics: Boolean = false,
        installment: InstallmentInput? = null,
        trading: TradingExtras? = null,
        vehicleNumber: String = "",
        serviceCharge: Double = 0.0,
        tdsAmount: Double = 0.0,
        transportationAmt: Double = 0.0,
        trackedProductId: String = "",
        allowNegative: Boolean = false,
        /** The invoice being rewritten; null posts a fresh one. */
        edit: InvoiceEditRef? = null,
        /**
         * Which form wrote a new invoice (`invoice_workflow`, "order"/"tiles"),
         * stored beside the voucher so a report's Edit reopens that form when the
         * branch runs both. Sent on a new invoice only; null sends nothing.
         */
        invoiceWorkflow: String? = null,
    ): Resource<InvoiceOutcome> = withContext(ioDispatcher) {
        val useElectronics = electronics && spec.electronicsEndpoint != null
        val body = if (spec.isReturn) {
            returnBody(spec, party, lines, amount, discount, notes, invoiceNo, invoiceDate, vehicleNumber)
        } else {
            invoiceBody(
                spec, party, lines, amount, discount, notes, invoiceNo, invoiceDate,
                useElectronics, installment, trading, vehicleNumber,
                serviceCharge, tdsAmount, transportationAmt, trackedProductId,
            )
        }
        if (allowNegative) body.addProperty("allow_negative", true)
        if (edit == null && !invoiceWorkflow.isNullOrBlank()) body.addProperty("invoice_workflow", invoiceWorkflow)
        if (edit != null) {
            // The update reads the store's own body plus the voucher's hashed
            // id and the number it was opened by (web: formData.searchInvoice).
            body.addProperty("mtmId", edit.mtmId)
            body.addProperty("searchInvoice", edit.vrNo)
            edit.passthrough.forEach { (k, v) -> body.addProperty(k, v) }
            if (edit.installments.size() > 0) {
                // A saved schedule is rewritten row for row, not raised again.
                body.add("installments", edit.installments)
                body.addProperty("isInstallment", false)
                body.add("installmentData", com.google.gson.JsonNull.INSTANCE)
            }
        }
        // Variant → store endpoint, as the web's PurchaseIndex/SalesIndex resolve
        // it: Electronics has its own store for both kinds; Trading only for
        // Purchase (Trading/General sales share spec.endpoint); the spec default
        // covers everyone else (Construction purchase, General sales, returns).
        val endpoint = when {
            edit != null -> when {
                spec.kind == InvoiceKind.SALES && useElectronics -> "electronics/sales/update"
                spec.kind == InvoiceKind.SALES -> "trading/sales/api-update"
                useElectronics -> "electronics/purchase/update"
                trading != null && spec.tradingEndpoint != null -> "trading/purchase/api-update"
                else -> "construction/purchase/api-update"
            }
            useElectronics -> spec.electronicsEndpoint!!
            trading != null && spec.tradingEndpoint != null -> spec.tradingEndpoint
            else -> spec.endpoint
        }

        try {
            val response = transactionApi.postObject(endpoint, body)
            when (response.code()) {
                HTTP_UNAUTHORIZED -> return@withContext Resource.Error(
                    "Your session has expired. Please log in again.", isUnauthorized = true,
                )
                HTTP_FORBIDDEN -> return@withContext Resource.Error(
                    "You do not have permission for this action."
                )
            }
            parseResult(response.answer(), editedVrNo = edit?.vrNo.orEmpty())
        } catch (e: InterruptedIOException) {
            Resource.Error(SAVE_TIMED_OUT, isAmbiguous = true)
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

    /**
     * The Combined (purchase + sales) invoice — POSTs the web's
     * TradingCombinedEntry payload to `trading/combined/api-store`, which
     * creates a purchase voucher and a sales voucher under one combined number.
     *
     * The single [amount] is posted to BOTH sides unless [onlySalesPosting],
     * which pays the supplier 0. The visible discount is the sales side's;
     * the purchase discount is always 0, exactly like the web.
     */
    suspend fun submitCombined(
        supplier: TxnSelection,
        customer: TxnSelection,
        purchaseOrderNumber: String,
        salesOrderNumber: String,
        amount: Double,
        onlySalesPosting: Boolean,
        salesDiscount: Double,
        vehicleNumber: String,
        notes: String,
        notesApplyTo: String,
        trackedProductId: String,
        lines: List<CombinedLine>,
        /** The entry being rewritten (`trading/combined/api-update`); null stores a new one. */
        combinedNumber: String? = null,
        /** A "separate" entry's own two notes, sent back as loaded. */
        legNotes: Pair<String, String>? = null,
    ): Resource<CombinedSaved> = withContext(ioDispatcher) {
        val body = JsonObject().apply {
            combinedNumber?.let { addProperty("combined_number", it) }
            legNotes?.let { (purchase, sales) ->
                addBlankAsNull("purchaseNotes", purchase)
                addBlankAsNull("salesNotes", sales)
            }
            addProperty("supplierAccount", supplier.id)
            addProperty("supplierName", supplier.name)
            addProperty("customerAccount", customer.id)
            addProperty("customerName", customer.name)
            addBlankAsNull("purchaseOrderNumber", purchaseOrderNumber)
            addBlankAsNull("salesOrderNumber", salesOrderNumber)
            add("invoice_no", JsonNull.INSTANCE)
            add("invoice_date", JsonNull.INSTANCE)
            addProperty("amount", amount)
            // Forced off at 0 like the web — a zero amount has no side to skip.
            addProperty("onlySalesPosting", amount > 0 && onlySalesPosting)
            addProperty("purchaseDiscountAmt", 0)
            addProperty("salesDiscountAmt", salesDiscount)
            addBlankAsNull("vehicleNumber", vehicleNumber)
            addBlankAsNull("notes", notes)
            addProperty("notesApplyTo", notesApplyTo)
            // One product for the whole entry; the server decides which leg it
            // belongs to and clears a leg the product is not mappable for.
            trackedProductId.toLongOrNull()
                ?.let { addProperty("trackedProductId", it) }
                ?: add("trackedProductId", JsonNull.INSTANCE)
            add("products", JsonArray().apply {
                lines.forEachIndexed { index, line -> add(combinedLineJson(line, index)) }
            })
        }
        try {
            val response = transactionApi.postObject(
                if (combinedNumber != null) "trading/combined/api-update" else "trading/combined/api-store",
                body,
            )
            when (response.code()) {
                HTTP_UNAUTHORIZED -> return@withContext Resource.Error(
                    "Your session has expired. Please log in again.", isUnauthorized = true,
                )
                HTTP_FORBIDDEN -> return@withContext Resource.Error(
                    "You do not have permission for this action."
                )
            }
            parseCombinedResult(response.answer())
        } catch (e: InterruptedIOException) {
            Resource.Error(SAVE_TIMED_OUT, isAmbiguous = true)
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

    /**
     * Loads a combined entry by its combined number (`trading/combined/api-edit`):
     * the payload at data.data, refused when it names no combined number.
     */
    suspend fun loadCombined(combinedNumber: String): Resource<JsonObject> = withContext(ioDispatcher) {
        try {
            val response = transactionApi.postObject(
                "trading/combined/api-edit",
                JsonObject().apply { addProperty("combined_number", combinedNumber.trim()) },
            )
            if (response.code() == HTTP_UNAUTHORIZED) {
                return@withContext Resource.Error("Your session has expired. Please log in again.", isUnauthorized = true)
            }
            val root = response.body()?.takeIf { it.isJsonObject }?.asJsonObject
            val data = root?.getAsJsonObject("data")?.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
            val ok = root?.get("success")?.takeIf { it.isJsonPrimitive }?.asBoolean == true
            if (!ok || data == null || data.str("combined_number").isNullOrBlank()) {
                return@withContext Resource.Error(root?.str("message") ?: "Combined entry not found.")
            }
            Resource.Success(data)
        } catch (e: IOException) {
            Resource.Error("No internet connection. Please check your network and try again.")
        } catch (e: Exception) {
            Resource.Error("Something went wrong. Please try again.")
        }
    }

    private fun JsonObject.addBlankAsNull(key: String, value: String) {
        if (value.isBlank()) add(key, JsonNull.INSTANCE) else addProperty(key, value)
    }

    private fun combinedLineJson(line: CombinedLine, index: Int): JsonObject = JsonObject().apply {
        addProperty("id", System.currentTimeMillis() + index)
        line.product.id.toIntOrNull()?.let { addProperty("product", it) }
            ?: addProperty("product", line.product.id)
        addProperty("product_name", line.product.name)
        addProperty("unit", line.product.unit)
        addProperty("qty", line.qty)
        addProperty("purchase_price", line.purchasePrice)
        addProperty("sales_price", line.salesPrice)
        addProperty("bag", line.bag)
        addProperty("warehouse", "")
        addProperty("variance", line.variance)
        addProperty("variance_type", line.varianceType)
    }

    /** Success carries both voucher numbers at `data.data`; surface them together. */
    private fun parseCombinedResult(root: JsonElement?): Resource<CombinedSaved> {
        val obj = root?.takeIf { it.isJsonObject }?.asJsonObject
            ?: return Resource.Error("Invalid response from server.")
        val success = obj.get("success")?.takeUnless { it.isJsonNull }?.asBoolean
        val message = obj.get("message")?.takeUnless { it.isJsonNull }?.asString?.ifBlank { null }
        val errorMessage = obj.getAsJsonObject("error")
            ?.get("message")?.takeUnless { it.isJsonNull }?.asString?.ifBlank { null }
        if (success == false) {
            return Resource.Error(errorMessage ?: message ?: "The combined invoice could not be saved.")
        }
        val data = obj.getAsJsonObject("data")?.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
        val purchaseVr = data?.get("purchase_vr_no")?.takeUnless { it.isJsonNull }?.asString
        val salesVr = data?.get("sales_vr_no")?.takeUnless { it.isJsonNull }?.asString
        val vouchers = listOfNotNull(
            purchaseVr?.let { "Purchase Vr: $it" },
            salesVr?.let { "Sales Vr: $it" },
        ).joinToString("  •  ")
        return Resource.Success(
            CombinedSaved(
                message = vouchers.ifBlank { message ?: "Combined invoice saved successfully." },
                purchaseVrNo = purchaseVr?.trim().orEmpty(),
                salesVrNo = salesVr?.trim().orEmpty(),
                purchaseVoucherId = data?.jLong("purchase_mtm_id") ?: 0L,
                salesVoucherId = data?.jLong("sales_mtm_id") ?: 0L,
            ),
        )
    }

    /** Normal Sales/Purchase invoice body (`products` array). */
    private fun invoiceBody(
        spec: InvoiceSpec,
        party: TxnSelection,
        lines: List<InvoiceLine>,
        amount: String,
        discount: Double,
        notes: String,
        invoiceNo: String,
        invoiceDate: String,
        electronics: Boolean,
        installment: InstallmentInput?,
        trading: TradingExtras?,
        vehicleNumber: String,
        serviceCharge: Double,
        tdsAmount: Double,
        transportationAmt: Double,
        trackedProductId: String,
    ): JsonObject = JsonObject().apply {
        addProperty("mtmId", "")
        addProperty("account", party.id)
        addProperty("accountName", party.name)
        addProperty(spec.amountKey, amount)
        addProperty("discountAmt", discount)
        // Electronics SALES is the one variant with no vehicle field; every other
        // form sends the typed value (the server reads it unconditionally on
        // sales, optionally on purchases).
        if (!(electronics && spec.kind == InvoiceKind.SALES)) {
            addProperty("vehicleNumber", vehicleNumber)
        }
        // Electronics sales' extra charges — separate credit legs server-side
        // (coa4 42 service, 41 TDS, 198 transportation), absent = 0.
        if (electronics && spec.kind == InvoiceKind.SALES) {
            addProperty("serviceCharge", serviceCharge)
            addProperty("tdsAmount", tdsAmount)
            addProperty("transportationAmt", transportationAmt)
        }
        addProperty("notes", notes)
        if (spec.showInvoiceNo) {
            addProperty("invoice_no", invoiceNo)
            addProperty("invoice_date", invoiceDate)
        }
        if (trading != null) {
            // A Trading purchase links a purchase order only; sales sends both.
            if (spec.kind == InvoiceKind.SALES) {
                addProperty("salesOrderNumber", trading.salesOrderNumber)
                addProperty("salesOrderText", trading.salesOrderText)
            }
            addProperty("purchaseOrderNumber", trading.purchaseOrderNumber)
            addProperty("purchaseOrderText", trading.purchaseOrderText)
            // The invoice-level tracked product; the web always sends the key
            // (null when unset), and the server maps the whole invoice to it.
            trackedProductId.toLongOrNull()
                ?.let { addProperty("trackedProductId", it) }
                ?: add("trackedProductId", com.google.gson.JsonNull.INSTANCE)
        }
        add("products", JsonArray().apply { lines.forEach { add(productJson(it, electronics, trading != null)) } })
        if (electronics && spec.kind == InvoiceKind.SALES) {
            // The web always sends isInstallment; installmentData is null when
            // off. Purchases have no installment plan at all.
            addProperty("isInstallment", installment != null)
            if (installment != null) add("installmentData", installmentJson(installment))
        }
    }

    /** The electronics `installmentData` object; blank dates go as empty strings. */
    private fun installmentJson(plan: InstallmentInput): JsonObject = JsonObject().apply {
        addProperty("amount", plan.amount)
        addProperty("numberOfInstallments", plan.numberOfInstallments)
        addProperty("startDate", plan.startDate)
        addProperty("isEarlyPayment", plan.isEarlyPayment)
        addProperty("earlyDiscount", plan.earlyDiscount)
        addProperty("earlyPaymentDate", plan.earlyPaymentDate)
    }

    /** Sales/Purchase Return body (`table_data` + supplier_id + netpayment + total). */
    private fun returnBody(
        spec: InvoiceSpec,
        party: TxnSelection,
        lines: List<InvoiceLine>,
        amount: String,
        discount: Double,
        notes: String,
        invoiceNo: String,
        invoiceDate: String,
        vehicleNumber: String,
    ): JsonObject = JsonObject().apply {
        val prefix = spec.returnPrefix ?: "sales"
        addProperty("supplier_id", party.id)
        addProperty("${prefix}_invoice_number", invoiceNo)
        addProperty("${prefix}_invoice_date", invoiceDate)
        addProperty("total", lines.sumOf { it.amount })
        addProperty("discount", discount)
        addProperty("netpayment", amount)
        addProperty("notes", notes)
        addProperty("vehicle_no", vehicleNumber)
        add("table_data", JsonArray().apply { lines.forEach { add(returnLineJson(it)) } })
    }

    private fun productJson(line: InvoiceLine, electronics: Boolean, trading: Boolean): JsonObject = JsonObject().apply {
        addProperty("id", System.currentTimeMillis())
        // product id as a number when possible (the server casts to int).
        line.product.id.toIntOrNull()?.let { addProperty("product", it) } ?: addProperty("product", line.product.id)
        addProperty("product_name", line.product.name)
        // Electronics lines carry a serial/IMEI; the web sends it between name and unit.
        if (electronics) addProperty("serial_no", line.serialNo)
        addProperty("unit", line.product.unit)
        addProperty("qty", line.qty)
        addProperty("price", line.price)
        addProperty("warehouse", line.warehouseId)
        // Trading lines add bag + weight variance; the server reads them optionally.
        if (trading) {
            addProperty("bag", line.bag)
            addProperty("variance", line.variance)
            addProperty("variance_type", line.varianceType)
        }
    }

    /** A return line: `{code, qty, price, godown}`. */
    private fun returnLineJson(line: InvoiceLine): JsonObject = JsonObject().apply {
        line.product.id.toIntOrNull()?.let { addProperty("code", it) } ?: addProperty("code", line.product.id)
        addProperty("qty", line.qty)
        addProperty("price", line.price)
        // The picked warehouse; blank lets the server default (godown 1).
        addProperty("godown", line.warehouseId)
    }

    private fun parseOrders(root: JsonElement?): List<OrderOption> {
        val array = locateArray(root) ?: return emptyList()
        return array.mapNotNull { el ->
            val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val id = o.str("value") ?: return@mapNotNull null
            OrderOption(
                id = id,
                orderNumber = o.str("label") ?: id,
                customerName = o.str("label_2").orEmpty(),
                // The order's party by id — label_2 is only its display name.
                partyId = o.str("party_id").orEmpty(),
                productName = o.str("label_3").orEmpty(),
                rate = o.str("label_5")?.replace(",", "")?.toDoubleOrNull(),
                remainingQty = o.str("label_8")?.replace(",", "")?.toDoubleOrNull(),
                items = com.example.cashbookbd.ui.invoice.parseOrderItems(o),
            )
        }
    }

    /** Locates the row array under `foundData`'s `data.data` envelope. */
    private fun locateArray(root: JsonElement?): JsonArray? {
        if (root == null) return null
        if (root.isJsonObject) {
            val success = root.asJsonObject.get("success")?.takeUnless { it.isJsonNull }?.asBoolean
            if (success == false) return null
        }
        var payload: JsonElement = root
        repeat(2) {
            val inner = payload.takeIf { it.isJsonObject }?.asJsonObject?.get("data")?.takeUnless { it.isJsonNull }
            if (inner != null) payload = inner
        }
        return payload.takeIf { it.isJsonArray }?.asJsonArray
    }

    private fun parseProducts(root: JsonElement?): List<InvoiceProduct> {
        if (root == null) return emptyList()
        if (root.isJsonObject) {
            val success = root.asJsonObject.get("success")?.takeUnless { it.isJsonNull }?.asBoolean
            if (success == false) return emptyList()
        }
        var payload: JsonElement = root
        repeat(2) {
            val inner = payload.takeIf { it.isJsonObject }?.asJsonObject?.get("data")?.takeUnless { it.isJsonNull }
            if (inner != null) payload = inner
        }
        val array = payload.takeIf { it.isJsonArray }?.asJsonArray ?: return emptyList()
        return array.mapNotNull { el ->
            val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val id = o.str("value") ?: return@mapNotNull null
            InvoiceProduct(
                id = id,
                name = o.str("label") ?: id,
                unit = o.str("label_5").orEmpty(),
                purchasePrice = o.str("label_3")?.replace(",", "")?.toDoubleOrNull(),
                salesPrice = o.str("label_4")?.replace(",", "")?.toDoubleOrNull(),
                code = o.str("code").orEmpty(),
            )
        }
    }

    /** Reads a voucher/success message; a false `success` (or error message) fails. */
    /**
     * [editedVrNo] is the number an update was opened by: the updates answer
     * `foundData([])` with no number, so the saved voucher is that one — unless
     * the reply names a new number (a paid-off credit voucher is renumbered).
     */
    private fun parseResult(root: JsonElement?, editedVrNo: String = ""): Resource<InvoiceOutcome> {
        val obj = root?.takeIf { it.isJsonObject }?.asJsonObject
            ?: return Resource.Error("Invalid response from server.")

        val success = obj.get("success")?.takeUnless { it.isJsonNull }?.asBoolean
        val message = obj.get("message")?.takeUnless { it.isJsonNull }?.asString?.ifBlank { null }
        val errorMessage = obj.getAsJsonObject("error")
            ?.get("message")?.takeUnless { it.isJsonNull }?.asString?.ifBlank { null }

        if (success == false) {
            // Not enough stock: nothing saved, nothing wrong — the server is
            // putting a question, and only the body can tell it from a failure.
            parseStockShortage(obj)?.let {
                return Resource.Success(InvoiceOutcome.StockShortage(it))
            }
            return Resource.Error(errorMessage ?: message ?: "The invoice could not be saved.")
        }

        // The updates answer `foundData([])`: data.data is an array, not an object.
        val saved = obj.get("data").jAsObj()?.get("data").jAsObj()
        val vrNo = saved?.get("vr_no")?.takeUnless { it.isJsonNull }?.asString
        return Resource.Success(
            InvoiceOutcome.Saved(
                when {
                    !vrNo.isNullOrBlank() -> "Voucher No.: $vrNo"
                    message != null -> message
                    else -> "Invoice saved successfully."
                },
                vrNo = vrNo?.trim()?.ifBlank { null } ?: editedVrNo.trim(),
                voucherId = saved.savedVoucherId(),
            )
        )
    }

    private fun JsonObject.str(key: String): String? {
        val el = get(key)?.takeUnless { it.isJsonNull } ?: return null
        if (!el.isJsonPrimitive) return null
        return el.asString.trim().ifBlank { null }
    }
}

/** A saved combined invoice: the banner text and its two voucher numbers (blank when not sent). */
data class CombinedSaved(
    val message: String,
    val purchaseVrNo: String = "",
    val salesVrNo: String = "",
    val purchaseVoucherId: Long = 0L,
    val salesVoucherId: Long = 0L,
)

/** The three suggestion lists the invoice forms read (web apiRoutes.tsx:751,755,773). */
const val SUGGESTIONS_SALES = "trading/sales/suggestions"
const val SUGGESTIONS_PURCHASE = "trading/purchase/suggestions"
const val SUGGESTIONS_COMBINED = "trading/combined/suggestions"

/**
 * Who wrote and approved a loaded invoice (web VoucherAudit "footer"): the
 * author's name, the creation time as the server sent it, and the approver.
 */
data class VoucherAuditInfo(
    val createdBy: String,
    val createdAt: String,
    val approvedBy: String,
) {
    val isEmpty: Boolean get() = createdBy.isBlank() && createdAt.isBlank() && approvedBy.isBlank()
}

/**
 * Reads [VoucherAuditInfo] off an edit reply's `data.data.transaction` (else
 * `data.data`), the fields the web's createdByOf / createdAtOf and the invoice
 * forms' approver line look at, in the same order.
 */
fun parseVoucherAudit(root: JsonObject): VoucherAuditInfo? {
    val data = root.get("data").jAsObj()?.get("data").jAsObj() ?: return null
    val row = data.get("transaction").jAsObj() ?: data
    fun text(el: JsonElement?): String =
        el?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()
    fun nameOf(key: String): String = text(row.get(key).jAsObj()?.get("name"))
    val createdBy = text(row.get("created_by_name")).ifBlank { nameOf("created_by") }
        .ifBlank { nameOf("user") }.ifBlank { nameOf("createdBy") }
        .ifBlank { text(row.get("entry_by_name")) }.ifBlank { nameOf("entry_by") }
    val createdAt = text(row.get("created_at")).ifBlank { text(row.get("createdAt")) }
        .ifBlank { text(row.get("entry_at")) }
    // An unapproved voucher may carry approved_by = 0: nobody, not a name.
    val approvedBy = nameOf("approved_user").ifBlank { text(row.get("approved_by")).takeUnless { it == "0" }.orEmpty() }
    return VoucherAuditInfo(createdBy, createdAt, approvedBy).takeUnless { it.isEmpty }
}
