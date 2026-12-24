package com.example.cashbookbd.data.repository

import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.remote.ReportApiService
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException
import kotlin.math.floor

/**
 * Which trade ledger — the screens share everything but the arithmetic.
 *
 * The two returns (web a8178c41, ReturnLedger.tsx) are the ledgers' own shape
 * on purpose: same columns, same filters, same foot. A return's money sits on
 * the opposite side to the invoice's — a purchase return takes cash back in
 * (17 debit) and reverses its discount against head 40 debit; a sales return
 * pays cash out (17 credit) against head 23 credit — and the balance is the
 * invoice's own formula on those sides: total − discount − cash.
 */
enum class TradeLedgerKind {
    PURCHASE, SALES, PURCHASE_RETURN, SALES_RETURN;

    val isReturn: Boolean get() = this == PURCHASE_RETURN || this == SALES_RETURN
}

/** One product line of a voucher (index-aligned across the stacked cells). */
data class TradeLedgerLine(
    /** "Category Product" when the branch groups stock; else just the name. */
    val productLabel: String,
    val unitName: String,
    val quantity: Double,
    val rate: Double,
    /** rate×qty; Sales floors it to whole taka, as the web does. */
    val total: Double,
)

/** One voucher row of the Purchase/Sales Ledger. */
data class TradeLedgerRow(
    val slNumber: Int,
    val challanNo: String,
    /** Arrives pre-formatted dd/mm/yyyy — shown verbatim, never re-parsed. */
    val challanDate: String,
    /** The party (supplier/customer) resolved from the voucher's accounts. */
    val partyName: String,
    val note: String,
    val vehicleNo: String,
    val orderNumber: String,
    val deliveryLocation: String,
    val lines: List<TradeLedgerLine>,
    /** Purchase: first coa4 40 credit (absent → null, shown blank).
     *  Sales: Σ coa4 23 debit (0 → dash). */
    val discount: Double?,
    /** Purchase: first coa4 17 credit. Sales: Σ coa4 17 debit. */
    val payment: Double,
    val balance: Double,
    /**
     * What the supplier billed for this voucher — `purchase_master.total`,
     * which carries the bill's charges (carriage, the tax head, service
     * charge) that the detail lines do not (web b8321400). Falls back to the
     * detail sum for a payload without a master total or a goods-only bill.
     */
    val billTotal: Double = 0.0,
    /**
     * The bill's three charges, read back by the server from the ledger lines
     * the purchase posted (api 2d10a00d): service charge, carriage (head 197)
     * and TDS / VAT. Sales rows carry them once sales post them; until then 0.
     */
    val serviceCharge: Double = 0.0,
    val transportation: Double = 0.0,
    val tdsVat: Double = 0.0,
    /**
     * Purchase only: the charges that are NOT already inside [billTotal]
     * (web purchaseExtraCharges, 2384e3bb). A Project Purchase stores the goods
     * alone in the master total and posts the charges beside it; a Tiles bill
     * stores them inside the total, so they are not added twice.
     */
    val extraCharges: Double = 0.0,
    val branchId: String,
    val voucherImage: String,
    val remarks: String,
    /** The main_trx id the approve endpoints key on (0 = row not actionable). */
    val voucherId: Long,
    val isApproved: Boolean,
    // What the Sales Ledger's challan dialog opens with (api cf5e0808). All ""
    // until somebody prints a challan for this sale — which is exactly what
    // tells the dialog to open with empty boxes. Purchase rows stay "".
    val driverName: String = "",
    val driverMobile: String = "",
    /** Which account the goods are billed to — the challan's "হিসাব হবে" line. */
    val accName: String = "",
    /** What the lorry is being paid. Text: "" (nothing agreed) is not "0". */
    val truckFare: String = "",
    /** Returns only: the bill the return is against, when it says. */
    val refInvoiceNo: String = "",
    /**
     * Sales only: a Credit Note (Cancel Undelivered Quantity) the server sends
     * as a sale with its signs flipped, so every money column is already the
     * reduction. It names the invoice it credits and why; no challan is raised
     * against it.
     */
    val isCreditNote: Boolean = false,
    val creditNoteInvoiceNo: String = "",
    val creditNoteReason: String = "",
    // What the row's Edit reads (web voucherEditNavigation): a combined
    // invoice opens by its combined number, an invoice on the form that
    // wrote it, a tiles discount journal on its receipt.
    val combinedNumber: String = "",
    val invoiceWorkflow: String = "",
    val editVrNo: String = "",
)

/** The bold summary strip under the table (the web calculators' figures). */
data class TradeLedgerTotals(
    val quantity: Double,
    val total: Double,
    val discount: Double,
    val payment: Double,
    val balance: Double,
    val serviceCharge: Double = 0.0,
    val transportation: Double = 0.0,
    val tdsVat: Double = 0.0,
)

/**
 * One column of the branch's saved ledger paper (web Print Designer), which
 * the screen follows for order, headings and which columns show (web
 * ledgerPaperColumns.ts). [pattern] is the composed column's own pattern,
 * blank when it uses the paper's default.
 */
data class TradeLedgerPaperColumn(
    val field: String,
    val label: String,
    val pattern: String,
)

data class TradeLedgerReport(
    val rows: List<TradeLedgerRow>,
    val totals: TradeLedgerTotals,
)

// The fixed chart-of-accounts ids the web's cell rules key on.
private const val COA_STOCK = 15L
private const val COA_CASH = 17L
private const val COA_SALES_DISCOUNT = 23L
private const val COA_PURCHASE_DISCOUNT = 40L

/**
 * The Purchase/Sales Ledger reports, parsed to the web's own cell rules: one
 * row per voucher, the product lines stacked inside it, discount/payment read
 * off the fixed CoA ids, and the balance formulas kept deliberately different
 * (Sales trusts `sales_master.total`; Purchase recomputes from lines).
 */
class TradeLedgerRepository(
    private val api: ReportApiService,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    suspend fun fetch(
        kind: TradeLedgerKind,
        branchId: String,
        ledgerId: String?,
        productId: String?,
        startDate: String,
        endDate: String,
        search: String,
        groupByCategory: Boolean,
    ): Resource<TradeLedgerReport> = withContext(ioDispatcher) {
        try {
            val endpoint = when (kind) {
                TradeLedgerKind.PURCHASE -> "reports/purchase/ledger"
                TradeLedgerKind.SALES -> "reports/sales/ledger"
                TradeLedgerKind.PURCHASE_RETURN -> "reports/purchase/return-ledger"
                TradeLedgerKind.SALES_RETURN -> "reports/sales/return-ledger"
            }
            val params = buildMap {
                put("branch_id", branchId)
                // Absent params read as unset server-side (the web sends the
                // literal "null", which the server also treats as absent).
                ledgerId?.takeIf { it.isNotBlank() }?.let { put("ledger_id", it) }
                productId?.takeIf { it.isNotBlank() }?.let { put("item_id", it) }
                put("startdate", startDate)
                put("enddate", endDate)
                search.trim().takeIf { it.isNotEmpty() }?.let { put("search", it) }
                put("delay", "1")
            }
            val response = api.get(endpoint, params)
            if (response.code() == 401) {
                return@withContext Resource.Error(
                    "Your session has expired. Please log in again.", isUnauthorized = true,
                )
            }
            val body = response.body()?.takeIf { it.isJsonObject }?.asJsonObject
                ?: return@withContext Resource.Error("Server error (${response.code()}). Please try again later.")
            // An empty period answers success:false with error 404 — that is a
            // result, not a failure.
            val rows = body.obj("data")?.get("data")?.takeIf { it.isJsonArray }?.asJsonArray
                ?: JsonArray()
            val parsed = rows.mapNotNull { el ->
                el.takeIf { it.isJsonObject }?.asJsonObject?.toRow(kind, groupByCategory)
            }
            Resource.Success(TradeLedgerReport(rows = parsed, totals = parsed.totals(kind)))
        } catch (e: IOException) {
            Resource.Error("No internet connection. Please check your network and try again.")
        } catch (e: HttpException) {
            Resource.Error("Server error (${e.code()}). Please try again later.")
        } catch (e: Exception) {
            Resource.Error("Something went wrong. Please try again.")
        }
    }

    /**
     * The branch's saved Sales/Purchase Ledger paper's table columns
     * (`GET print-templates/{sales_ledger|purchase_ledger}?branch_id=`), which
     * the screen follows (web 2384e3bb / 76504ede). No saved layout, a layout
     * with no table, a return ledger, or any failure: null, and the screen
     * keeps its own columns — the report is what they came for.
     */
    suspend fun fetchPaperColumns(kind: TradeLedgerKind, branchId: String): List<TradeLedgerPaperColumn>? =
        withContext(ioDispatcher) {
            val docType = when (kind) {
                TradeLedgerKind.SALES -> "sales_ledger"
                TradeLedgerKind.PURCHASE -> "purchase_ledger"
                else -> return@withContext null
            }
            try {
                val response = api.get("print-templates/$docType", mapOf("branch_id" to branchId))
                val layout = response.body()?.takeIf { it.isJsonObject }?.asJsonObject
                    ?.obj("data")?.obj("data")?.obj("layout")
                    ?: return@withContext null
                val table = layout.get("bands")?.takeIf { it.isJsonArray }?.asJsonArray
                    ?.mapNotNull { it.takeIf { e -> e.isJsonObject }?.asJsonObject }
                    ?.firstOrNull { it.text("type") == "table" }
                    ?: return@withContext null
                val columns = table.get("columns")?.takeIf { it.isJsonArray }?.asJsonArray
                    ?.mapNotNull { el ->
                        val c = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                        val field = c.text("field").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        // A layout saved with a `parts` list means one token per line.
                        val parts = c.get("parts")?.takeIf { it.isJsonArray }?.asJsonArray
                            ?.mapNotNull { p -> p.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() } }
                            .orEmpty()
                        val pattern = c.text("pattern").takeIf { it.isNotBlank() }
                            ?: parts.joinToString("\n") { "{$it}" }
                        TradeLedgerPaperColumn(field = field, label = c.text("label"), pattern = pattern)
                    }
                    .orEmpty()
                columns.takeIf { it.isNotEmpty() }
            } catch (e: Exception) {
                null
            }
        }

    // ---- Row actions -------------------------------------------------------

    /**
     * Approves one voucher (`POST accounts/voucher/approved/{id}`) — the web
     * row icon's own endpoint. The 2026-08-19 security pass turned the route
     * POST (a GET that changes a voucher was the audit's 1.1), put it behind
     * `cashbook.approved`, scoped it to the caller's branches, and made it
     * answer the ordinary foundData envelope instead of a bare "1"/"2".
     * The old "1"/"2" strings are still read, for a server the API deploy has
     * not reached yet — though on such a server this POST 405s anyway.
     *
     * ⚠️ Approval locks the voucher against editing — only confirmed taps.
     */
    suspend fun approveVoucher(voucherId: Long): Resource<String> = withContext(ioDispatcher) {
        try {
            val response = api.post("accounts/voucher/approved/$voucherId", emptyMap())
            if (response.code() == 401) {
                return@withContext Resource.Error(
                    "Your session has expired. Please log in again.", isUnauthorized = true,
                )
            }
            if (response.code() == 403) {
                return@withContext Resource.Error("You do not have permission to approve vouchers.")
            }
            if (response.code() == 405) {
                // Old client assumption meeting an old server, or vice versa.
                return@withContext Resource.Error("The server refused the request. Please update the app and try again.")
            }
            val body = response.body()
            val primitive = body?.takeIf { it.isJsonPrimitive }?.asString?.trim()
            val obj = body?.takeIf { it.isJsonObject }?.asJsonObject
            val success = obj?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean
            val message = obj?.get("message")?.takeUnless { it.isJsonNull }?.asString?.ifBlank { null }
            when {
                primitive == "1" || success == true -> Resource.Success("Voucher approved.")
                primitive == "2" -> Resource.Error("Voucher not found.")
                // notFound() carries the reason ("Transaction Not Found" — also
                // what an out-of-reach branch answers, deliberately).
                success == false -> Resource.Error(message ?: "The voucher could not be approved.")
                else -> Resource.Error("The voucher could not be approved.")
            }
        } catch (e: IOException) {
            Resource.Error("No internet connection. Please check your network and try again.")
        } catch (e: Exception) {
            Resource.Error("Something went wrong. Please try again.")
        }
    }

    /**
     * Withdraws one voucher's approval (`POST admin/voucher/remove/approval`,
     * body `{id, mtm_id, remove_for_approval}`) — again the row icon's own
     * endpoint, not the bulk Approval Remove form's.
     */
    suspend fun removeApproval(voucherId: Long, vrNo: String): Resource<String> =
        withContext(ioDispatcher) {
            try {
                val response = api.postAny(
                    "admin/voucher/remove/approval",
                    mapOf(
                        "id" to voucherId,
                        "mtm_id" to voucherId,
                        "remove_for_approval" to vrNo,
                    ),
                )
                if (response.code() == 401) {
                    return@withContext Resource.Error(
                        "Your session has expired. Please log in again.", isUnauthorized = true,
                    )
                }
                val body = response.body()?.takeIf { it.isJsonObject }?.asJsonObject
                val success = body?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean
                val message = body?.get("message")?.takeUnless { it.isJsonNull }?.asString?.ifBlank { null }
                if (success == false) {
                    Resource.Error(message ?: "The approval could not be removed.")
                } else {
                    Resource.Success(message ?: "Approval removed.")
                }
            } catch (e: IOException) {
                Resource.Error("No internet connection. Please check your network and try again.")
            } catch (e: Exception) {
                Resource.Error("Something went wrong. Please try again.")
            }
        }

    /**
     * Records the challan details on the sale, on the way to printing it
     * (`POST sales/challan-driver`, api cf5e0808). Blank is a real answer:
     * clearing a box clears the column and the challan prints without it,
     * exactly as it did before the columns existed — so nothing is required.
     * The fare travels as null-or-number: "nobody agreed a fare" and "the
     * fare was nothing" are different facts the paper prints differently.
     */
    suspend fun saveChallanDriver(
        voucherId: Long,
        driverName: String,
        driverMobile: String,
        accName: String,
        truckFare: String,
    ): Resource<String> = withContext(ioDispatcher) {
        try {
            val body = JsonObject().apply {
                addProperty("main_trx_id", voucherId)
                addProperty("driver_name", driverName.trim())
                addProperty("driver_mobile", driverMobile.trim())
                addProperty("acc_name", accName.trim())
                truckFare.trim().toDoubleOrNull()
                    ?.let { addProperty("truck_fare", it) }
                    ?: add("truck_fare", com.google.gson.JsonNull.INSTANCE)
            }
            val response = api.postObjectRaw("sales/challan-driver", body)
            if (response.code() == 401) {
                return@withContext Resource.Error(
                    "Your session has expired. Please log in again.", isUnauthorized = true,
                )
            }
            val respBody = response.body()?.takeIf { it.isJsonObject }?.asJsonObject
            val success = respBody?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean
            val message = respBody?.get("message")?.takeUnless { it.isJsonNull }?.asString?.ifBlank { null }
            when {
                success == false -> Resource.Error(message ?: "The challan details could not be saved.")
                !response.isSuccessful -> Resource.Error("Server error (${response.code()}). Please try again later.")
                else -> Resource.Success(message ?: "Challan details saved.")
            }
        } catch (e: IOException) {
            Resource.Error("No internet connection. Please check your network and try again.")
        } catch (e: Exception) {
            Resource.Error("Something went wrong. Please try again.")
        }
    }

    /**
     * The delivery challan itself, as ready-to-render HTML
     * (`GET sales/challan/{id}`, api cf5e0808 — the token-authenticated door
     * built exactly so a client like this one can open the paper; the web's
     * cookie route would land on the login page). A refusal comes back as the
     * ordinary JSON envelope, which is told apart from the paper by its shape.
     */
    suspend fun fetchChallanHtml(voucherId: Long): Resource<String> = withContext(ioDispatcher) {
        try {
            val response = api.getRaw("sales/challan/$voucherId")
            if (response.code() == 401) {
                return@withContext Resource.Error(
                    "Your session has expired. Please log in again.", isUnauthorized = true,
                )
            }
            val text = response.body()?.string().orEmpty()
            // notFound() answers success:false as JSON (HTTP 200/201/404 alike).
            val trimmed = text.trimStart()
            if (trimmed.startsWith("{")) {
                val json = runCatching {
                    com.google.gson.JsonParser.parseString(trimmed).takeIf { it.isJsonObject }?.asJsonObject
                }.getOrNull()
                val message = json?.get("message")?.takeUnless { it.isJsonNull }?.asString?.ifBlank { null }
                return@withContext Resource.Error(message ?: "Challan not found.")
            }
            if (!response.isSuccessful || trimmed.isEmpty()) {
                return@withContext Resource.Error("Server error (${response.code()}). Please try again later.")
            }
            Resource.Success(text)
        } catch (e: IOException) {
            Resource.Error("No internet connection. Please check your network and try again.")
        } catch (e: Exception) {
            Resource.Error("Something went wrong. Please try again.")
        }
    }

    // ---- Row parsing -------------------------------------------------------

    private fun JsonObject.toRow(kind: TradeLedgerKind, groupByCategory: Boolean): TradeLedgerRow? {
        if (kind.isReturn) return toReturnRow(kind, groupByCategory)
        val master = obj(if (kind == TradeLedgerKind.PURCHASE) "purchase_master" else "sales_master")
        val order = master?.obj(if (kind == TradeLedgerKind.PURCHASE) "purchase_order" else "sales_order")
        val rateKey = if (kind == TradeLedgerKind.PURCHASE) "purchase_price" else "sales_price"

        val lines = master?.get("details")?.takeIf { it.isJsonArray }?.asJsonArray
            ?.mapNotNull { el ->
                val d = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                val product = d.obj("product")
                val qty = d.dbl("quantity")
                val rate = d.dbl(rateKey)
                TradeLedgerLine(
                    productLabel = ledgerProductLabel(product, groupByCategory),
                    unitName = product?.obj("unit")?.text("name").orEmpty(),
                    quantity = qty,
                    rate = rate,
                    // Sales floors each line to whole taka; Purchase does not.
                    total = if (kind == TradeLedgerKind.SALES) floor(qty * rate) else qty * rate,
                )
            }
            .orEmpty()

        // Every account movement of the voucher, flattened across its masters.
        val accDetails: List<JsonObject> =
            get("acc_transaction_master")?.takeIf { it.isJsonArray }?.asJsonArray
                ?.mapNotNull { it.takeIf { e -> e.isJsonObject }?.asJsonObject }
                ?.flatMap { m ->
                    m.get("acc_transaction_details")?.takeIf { it.isJsonArray }?.asJsonArray
                        ?.mapNotNull { it.takeIf { e -> e.isJsonObject }?.asJsonObject }
                        .orEmpty()
                }
                .orEmpty()

        // The party: the first account that is neither stock nor cash; the
        // cash account's own name failing that.
        val partyName = accDetails.firstOrNull {
            it.long("coa4_id") !in setOf(COA_STOCK, COA_CASH)
        }?.obj("coa_l4")?.text("name")
            ?: accDetails.firstOrNull { it.long("coa4_id") == COA_CASH }
                ?.obj("coa_l4")?.text("name")
            ?: ""

        val detailTotal = lines.sumOf { it.total }
        // The bill's own total, charges included — see purchaseInvoiceTotal on
        // the web (b8321400). A master with no total, or a goods-only bill,
        // reads exactly as the detail sum did.
        val masterTotal = master?.dbl("total") ?: 0.0
        val billTotal = if (masterTotal != 0.0 && !masterTotal.isNaN() && !masterTotal.isInfinite()) {
            masterTotal
        } else {
            detailTotal
        }

        // The bill's charges, on the record itself (api 2d10a00d).
        val serviceCharge = dbl("service_charge")
        val transportation = dbl("transportation")
        val tdsVat = dbl("tds_vat")
        val charges = serviceCharge + transportation + tdsVat
        // purchaseExtraCharges: only when the master total is the goods alone
        // are the charges outside it and owed on top.
        val extraCharges = if (
            kind == TradeLedgerKind.PURCHASE && charges > 0 &&
            kotlin.math.abs(masterTotal - detailTotal) < 0.5
        ) charges else 0.0

        val discount: Double?
        val payment: Double
        val balance: Double
        if (kind == TradeLedgerKind.PURCHASE) {
            discount = accDetails.firstOrNull { it.long("coa4_id") == COA_PURCHASE_DISCOUNT }?.dbl("credit")
            payment = accDetails.firstOrNull { it.long("coa4_id") == COA_CASH }?.dbl("credit") ?: 0.0
            // The bill paid in full must read a nought balance: the charges live
            // in the master total, not in the details — or, on a Project
            // Purchase, beside it (extraCharges).
            balance = billTotal + extraCharges -
                accDetails.filter { it.long("coa4_id") == COA_CASH }.sumOf { it.dbl("credit") } -
                accDetails.filter { it.long("coa4_id") == COA_PURCHASE_DISCOUNT }.sumOf { it.dbl("credit") }
        } else {
            discount = accDetails.filter { it.long("coa4_id") == COA_SALES_DISCOUNT }.sumOf { it.dbl("debit") }
            payment = accDetails.filter { it.long("coa4_id") == COA_CASH }.sumOf { it.dbl("debit") }
            // Sales trusts the server total (it carries header-level discount).
            balance = (master?.dbl("total") ?: 0.0) - payment - discount
        }

        val note = if (kind == TradeLedgerKind.PURCHASE) {
            master?.text("notes").orEmpty()
        } else {
            master?.text("notes")?.takeIf { it.isNotBlank() }
                ?: text("notes").takeIf { it.isNotBlank() }
                ?: accDetails.firstOrNull()?.text("remarks").orEmpty()
        }

        return TradeLedgerRow(
            slNumber = long("sl_number")?.toInt() ?: 0,
            challanNo = text("challan_no"),
            challanDate = text("challan_date"),
            partyName = partyName,
            note = note,
            vehicleNo = formatVehicleNo(master?.text("vehicle_no").orEmpty()),
            orderNumber = order?.text("order_number").orEmpty(),
            deliveryLocation = order?.text("delivery_location").orEmpty(),
            lines = lines,
            discount = discount,
            payment = payment,
            balance = balance,
            billTotal = billTotal,
            serviceCharge = serviceCharge,
            transportation = transportation,
            tdsVat = tdsVat,
            extraCharges = extraCharges,
            branchId = text("branch_id"),
            voucherImage = text("voucher_image"),
            remarks = text("remarks"),
            // The web's fallback chain for the voucher id, in its order.
            voucherId = long("mtm_id") ?: long("smtm_id") ?: long("mtmid") ?: long("id") ?: 0L,
            isApproved = long("is_approved") == 1L,
            // On the sales_master row where its columns exist; the ledger also
            // flattens the driver pair onto the record itself (api cf5e0808).
            // An unpatched server simply has no keys, and "" opens the dialog
            // with empty boxes.
            driverName = master?.text("driver_name")?.takeIf { it.isNotBlank() } ?: text("driver_name"),
            driverMobile = master?.text("driver_mobile")?.takeIf { it.isNotBlank() } ?: text("driver_mobile"),
            accName = master?.text("acc_name").orEmpty(),
            truckFare = master?.text("truck_fare").orEmpty(),
            isCreditNote = long("is_credit_note") == 1L,
            creditNoteInvoiceNo = text("credit_note_invoice_no"),
            creditNoteReason = text("credit_note_reason"),
            combinedNumber = text("combined_number").ifBlank { master?.text("combined_number").orEmpty() },
            invoiceWorkflow = text("invoice_workflow").ifBlank { master?.text("invoice_workflow").orEmpty() },
            editVrNo = text("edit_vr_no"),
        )
    }

    /**
     * A Purchase Return / Sales Return row (returnLedgerTotals.ts): the lines
     * from the return's own master, the discount and cash READ OFF THE VOUCHER'S
     * LEGS rather than the master row (the two have disagreed before), and the
     * balance total − discount − cash.
     */
    private fun JsonObject.toReturnRow(kind: TradeLedgerKind, groupByCategory: Boolean): TradeLedgerRow {
        val purchase = kind == TradeLedgerKind.PURCHASE_RETURN
        val master = obj(if (purchase) "purchase_return_master" else "sales_return_master")
        val lines = master?.get("details")?.takeIf { it.isJsonArray }?.asJsonArray
            ?.mapNotNull { el ->
                val d = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                val product = d.obj("product")
                val qty = d.dbl("quantity")
                val rate = d.dbl("return_price")
                TradeLedgerLine(
                    productLabel = ledgerProductLabel(product, groupByCategory),
                    unitName = product?.obj("unit")?.text("name").orEmpty(),
                    quantity = qty,
                    rate = rate,
                    total = qty * rate,
                )
            }
            .orEmpty()

        val accDetails: List<JsonObject> = accLegs()
        fun legSum(coa: Long, side: String) =
            accDetails.filter { it.long("coa4_id") == coa }.sumOf { it.dbl(side) }

        val discount = if (purchase) legSum(COA_PURCHASE_DISCOUNT, "debit") else legSum(COA_SALES_DISCOUNT, "credit")
        val cash = if (purchase) legSum(COA_CASH, "debit") else legSum(COA_CASH, "credit")
        val total = lines.sumOf { it.total }

        return TradeLedgerRow(
            slNumber = long("sl_number")?.toInt() ?: 0,
            challanNo = text("challan_no"),
            challanDate = text("challan_date"),
            partyName = partyNameOf(accDetails),
            note = master?.text("notes").orEmpty(),
            // Off the bill the return is against: the return screen never asks
            // for a vehicle, so blank is the honest answer and a common one.
            vehicleNo = formatVehicleNo(text("vehicle_no")),
            orderNumber = "",
            deliveryLocation = "",
            lines = lines,
            discount = discount,
            payment = cash,
            balance = total - discount - cash,
            billTotal = total,
            branchId = text("branch_id"),
            voucherImage = text("voucher_image"),
            remarks = text("remarks"),
            voucherId = long("mtmid") ?: long("smtm_id") ?: long("mtm_id") ?: 0L,
            isApproved = long("is_approved") == 1L,
            refInvoiceNo = text("ref_invoice_no"),
            editVrNo = text("edit_vr_no"),
        )
    }

    /** Every posting line of the voucher, whichever journal it was written in. */
    private fun JsonObject.accLegs(): List<JsonObject> {
        val masters = get("acc_transaction_master")
        val list = when {
            masters == null || masters.isJsonNull -> emptyList()
            masters.isJsonArray -> masters.asJsonArray.mapNotNull { it.takeIf { e -> e.isJsonObject }?.asJsonObject }
            masters.isJsonObject -> listOf(masters.asJsonObject)
            else -> emptyList()
        }
        return list.flatMap { m ->
            m.get("acc_transaction_details")?.takeIf { it.isJsonArray }?.asJsonArray
                ?.mapNotNull { it.takeIf { e -> e.isJsonObject }?.asJsonObject }
                .orEmpty()
        }
    }

    /** getRelevantCoaName: the first head that is neither stock nor cash, else cash. */
    private fun partyNameOf(legs: List<JsonObject>): String =
        legs.firstOrNull { it.long("coa4_id") !in setOf(COA_STOCK, COA_CASH) }?.obj("coa_l4")?.text("name")
            ?: legs.firstOrNull { it.long("coa4_id") == COA_CASH }?.obj("coa_l4")?.text("name")
            ?: ""

    /**
     * ledgerProductLabel.ts: when the branch leads each line with its category,
     * the prefix is only drawn if the product's own name does not already say
     * it ("Carrying (Cement)" under "Carrying" is not printed twice), and the
     * product's code sits between them.
     */
    private fun ledgerProductLabel(product: JsonObject?, showCategory: Boolean): String {
        val name = product?.text("name")?.trim().orEmpty()
        val category = product?.obj("category")?.text("name")?.trim().orEmpty()
        val code = product?.text("code")?.trim().orEmpty()
        if (!showCategory || category.isEmpty()) return com.example.cashbookbd.core.ProductLabel.shown(code, name)
        val carried = name.lowercase().contains(category.lowercase())
        return buildString {
            if (!carried) append(category).append(' ')
            if (code.isNotEmpty()) append(code).append(" - ")
            append(name)
        }.trim()
    }

    /** The web calculators: first-matching-account sums, per row. */
    private fun List<TradeLedgerRow>.totals(kind: TradeLedgerKind): TradeLedgerTotals {
        val quantity = sumOf { row -> row.lines.sumOf { it.quantity } }
        // Purchase's Total column reads the bill's own figure (charges
        // included, web b8321400); Sales keeps the sum of its lines.
        val total = if (kind == TradeLedgerKind.PURCHASE) {
            sumOf { it.billTotal }
        } else {
            sumOf { row -> row.lines.sumOf { it.total } }
        }
        val discount = sumOf { it.discount ?: 0.0 }
        val payment = sumOf { it.payment }
        val balance = if (kind == TradeLedgerKind.PURCHASE) {
            // A Project Purchase's charges sit beside its total (web 2384e3bb).
            total + sumOf { it.extraCharges } - payment - discount
        } else {
            sumOf { it.balance }
        }
        return TradeLedgerTotals(
            quantity = quantity,
            total = total,
            discount = discount,
            payment = payment,
            balance = balance,
            serviceCharge = sumOf { it.serviceCharge },
            transportation = sumOf { it.transportation },
            tdsVat = sumOf { it.tdsVat },
        )
    }

    /** The web's formatTransportationNumber — capitals on every path (515b1071). */
    private fun formatVehicleNo(raw: String): String =
        com.example.cashbookbd.core.VehicleFormat.format(raw)

    // ---- JSON helpers ------------------------------------------------------

    private fun JsonObject.obj(key: String): JsonObject? =
        get(key)?.takeIf { it.isJsonObject }?.asJsonObject

    private fun JsonObject.text(key: String): String =
        get(key)?.takeUnless { it.isJsonNull }?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()

    private fun JsonObject.long(key: String): Long? =
        get(key)?.takeUnless { it.isJsonNull }?.takeIf { it.isJsonPrimitive }?.asString?.toDoubleOrNull()?.toLong()

    private fun JsonObject.dbl(key: String): Double =
        get(key)?.takeUnless { it.isJsonNull }?.takeIf { it.isJsonPrimitive }?.asString
            ?.replace(",", "")?.toDoubleOrNull() ?: 0.0
}
