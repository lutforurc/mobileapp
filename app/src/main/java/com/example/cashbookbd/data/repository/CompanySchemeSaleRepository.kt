package com.example.cashbookbd.data.repository

import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jAsArr
import com.example.cashbookbd.core.jAsObj
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jNumOrNull
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjects
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.remote.WebApi
import com.example.cashbookbd.ui.invoice.model.InvoiceProduct
import com.google.gson.JsonArray
import com.google.gson.JsonNull
import com.google.gson.JsonObject

/** One line of a Company Scheme sale: a product, its IMEIs, quantity and rate. */
data class SchemeSaleLine(
    val product: InvoiceProduct,
    val qty: Double,
    val price: Double,
    /** The IMEIs as typed: spaces, new lines and commas separate them (server's rule). */
    val serialNo: String,
    /** The form has no warehouse; a line loaded for editing keeps the one it was saved with. */
    val warehouseId: String = "",
    /**
     * The measurement snapshot of a line loaded for editing, sent back as the
     * web sends it (measurementFromDetail); null on a new line, so the server
     * takes the product's current values.
     */
    val snapshot: Map<String, String>? = null,
) {
    val amount: Double get() = qty * price
}

/** An IMEI already on another live scheme invoice (web CompanySchemeImeiModal's ImeiConflict). */
data class SchemeImeiConflict(val imei: String, val vrNo: String, val vrDate: String)

/** What a scheme sale's save came back with. */
sealed interface SchemeSaveOutcome {
    data class Saved(val message: String, val vrNo: String, val voucherId: Long = 0L) : SchemeSaveOutcome
    data class ImeiQuestion(val conflicts: List<SchemeImeiConflict>, val message: String) : SchemeSaveOutcome
    data class StockQuestion(val warning: StockShortageWarning) : SchemeSaveOutcome
}

/** A scheme invoice loaded back into the form (`company-scheme/sale/edit`). */
data class SchemeSaleEdit(
    val mtmId: String,
    val partyId: String,
    val partyName: String,
    val lines: List<SchemeSaleLine>,
    val received: Double,
    val discount: Double,
    val notes: String,
    val serviceCharge: Double,
    val tdsAmount: Double,
    val transportationAmt: Double,
    val name: String,
    val mobile: String,
    val address: String,
    /** yyyy-MM-dd (maybe with a time), as company_scheme_receivables holds it. */
    val dueDate: String,
)

/** Branch Setup's due-date rule, from `settings/get-settings` (web settings.data). */
data class SchemeDueRule(
    /** The day's transaction date, dd/MM/yyyy as the settings send it; blank when unknown. */
    val trxDate: String,
    /** company_scheme_due_days; the server answers 30 when unset. */
    val days: Int,
    /** company_scheme_due_weekday, 0 Sunday .. 6 Saturday; null when unset. */
    val weekday: Int?,
)

/** The form's figures, as the scheme sale endpoints read them. */
data class SchemeSaleInput(
    val mtmId: String,
    val party: TxnSelection,
    val lines: List<SchemeSaleLine>,
    val receivedAmt: String,
    val discountAmt: String,
    val serviceCharge: String,
    val tdsAmount: String,
    val transportationAmt: String,
    val notes: String,
    val name: String,
    val mobile: String,
    val address: String,
)

/**
 * The Company Scheme sale form's own endpoints (web CompanySchemeSales.tsx,
 * API CompanySchemeSaleController): `company-scheme/sale/store`, `/edit`,
 * `/update`. A store or update may answer a question instead of saving -- an
 * IMEI already on another scheme invoice (`imei_conflict`), or not enough stock
 * (`stock_shortage`) -- and the form sends the same sale again with
 * `allow_duplicate_imei` / `allow_negative`.
 *
 * ⚠️ Posts a REAL voucher server-side -- never auto-retry.
 */
class CompanySchemeSaleRepository(private val api: WebApi) {

    /** company_scheme_due_days / _due_weekday and trx_dt, from the settings payload. */
    suspend fun dueRule(): Resource<SchemeDueRule> =
        when (val r = api.post("settings/get-settings")) {
            is Resource.Success -> {
                val payload = r.data.jObj("data")?.jObj("data")
                val branch = payload?.jObj("branch")
                Resource.Success(
                    SchemeDueRule(
                        trxDate = payload?.jStr("trx_dt").orEmpty(),
                        days = branch?.jNumOrNull("company_scheme_due_days")?.toInt()?.takeIf { it > 0 } ?: 30,
                        weekday = branch?.jNumOrNull("company_scheme_due_weekday")?.toInt(),
                    )
                )
            }
            is Resource.Error -> r
            Resource.Loading -> Resource.Loading
        }

    /**
     * Opens a scheme invoice by its number. Only a scheme invoice of this
     * branch answers; anything else is the server's own refusal.
     */
    suspend fun load(vrNo: String): Resource<SchemeSaleEdit> {
        val body = JsonObject().apply { addProperty("invoiceNo", vrNo.trim()) }
        val obj = when (val r = api.postEnvelope("company-scheme/sale/edit", body)) {
            is Resource.Success -> r.data
            is Resource.Error -> return r
            Resource.Loading -> return Resource.Loading
        }
        if (obj.get("success")?.takeIf { it.isJsonPrimitive }?.asBoolean != true) {
            return Resource.Error(WebApi.messageOf(obj).ifBlank { "$vrNo is not a Company Scheme invoice of this branch." })
        }
        val edit = when (val parsed = parseInvoiceEdit(obj, sales = true)) {
            is Resource.Success -> parsed.data
            is Resource.Error -> return parsed
            Resource.Loading -> return Resource.Loading
        }
        val data = obj.get("data").jAsObj()?.get("data").jAsObj()
        val master = data?.jObj("transaction")?.jObj("sales_master")
        // The raw details, for the snapshot each loaded line sends back.
        val rawDetails = master?.get("details").jAsArr()?.jObjects().orEmpty()
        return Resource.Success(
            SchemeSaleEdit(
                mtmId = edit.mtmId,
                partyId = edit.partyId,
                partyName = edit.partyName,
                lines = edit.lines.mapIndexed { i, l ->
                    val raw = rawDetails.getOrNull(i)
                    SchemeSaleLine(
                        product = InvoiceProduct(id = l.productId, name = l.name, unit = l.unit, purchasePrice = null, code = l.code),
                        qty = l.qty,
                        price = l.price,
                        serialNo = l.serialNo,
                        warehouseId = l.warehouseId,
                        snapshot = mapOf(
                            "measurement" to l.measurement,
                            "measurement_unit" to l.measurementUnit,
                            "package_size" to l.packageSize,
                            "package_unit" to l.packageUnit,
                            "measurement_qty" to raw?.jStr("measurement_qty").orEmpty(),
                            "packaging_text" to raw?.jStr("packaging_text").orEmpty(),
                        ),
                    )
                },
                received = edit.cashDebit,
                discount = edit.discount,
                notes = edit.notes,
                serviceCharge = edit.serviceCharge,
                tdsAmount = edit.tdsAmount,
                transportationAmt = edit.transportationAmt,
                name = master?.jStr("name").orEmpty(),
                mobile = master?.jStr("mobile").orEmpty(),
                address = master?.jStr("address").orEmpty(),
                dueDate = data?.jStr("due_date").orEmpty(),
            )
        )
    }

    /**
     * Stores a new scheme sale, or updates the one [SchemeSaleInput.mtmId]
     * names (web sendSchemeInvoice). [allowNegative] / [allowDuplicateImei]
     * are the answers already given, sent with the very same sale.
     */
    suspend fun save(
        input: SchemeSaleInput,
        allowNegative: Boolean = false,
        allowDuplicateImei: Boolean = false,
    ): Resource<SchemeSaveOutcome> {
        val isUpdate = input.mtmId.isNotBlank()
        val body = bodyOf(input).apply {
            if (allowNegative) addProperty("allow_negative", true)
            if (allowDuplicateImei) addProperty("allow_duplicate_imei", true)
        }
        val path = if (isUpdate) "company-scheme/sale/update" else "company-scheme/sale/store"
        val obj = when (val r = api.postEnvelope(path, body)) {
            is Resource.Success -> r.data
            is Resource.Error -> return r
            Resource.Loading -> return Resource.Loading
        }
        if (obj.jBool("imei_conflict")) {
            val conflicts = obj.get("conflicts").jAsArr()?.jObjects().orEmpty().map {
                SchemeImeiConflict(imei = it.jStr("imei"), vrNo = it.jStr("vr_no"), vrDate = it.jStr("vr_date"))
            }
            return Resource.Success(SchemeSaveOutcome.ImeiQuestion(conflicts, obj.jStr("message")))
        }
        parseStockShortage(obj)?.let { return Resource.Success(SchemeSaveOutcome.StockQuestion(it)) }
        if (obj.get("success")?.takeIf { it.isJsonPrimitive }?.asBoolean != true) {
            // Web: answer.message || answer.error.message || 'Not saved.'
            return Resource.Error(WebApi.messageOf(obj).ifBlank { "Not saved." })
        }
        val saved = obj.get("data").jAsObj()?.get("data").jAsObj()
        val vrNo = saved?.jStr("vr_no").orEmpty()
        return Resource.Success(
            SchemeSaveOutcome.Saved(
                message = obj.jStr("message").ifBlank { if (vrNo.isNotBlank()) "Vr. No. $vrNo" else "Saved." },
                vrNo = vrNo,
                voucherId = saved.savedVoucherId(),
            )
        )
    }

    /**
     * The web's payload: `{...formData, ...chargePayload(), isInstallment,
     * installmentData, ...companySchemePayload()}` -- an untouched amount box
     * is sent as a nought.
     */
    private fun bodyOf(input: SchemeSaleInput): JsonObject = JsonObject().apply {
        addProperty("mtmId", input.mtmId)
        addProperty("account", input.party.id)
        addProperty("accountName", input.party.name)
        addProperty("receivedAmt", input.receivedAmt.trim().ifBlank { "0" })
        addProperty("discountAmt", input.discountAmt.trim().ifBlank { "0" })
        addProperty("serviceCharge", input.serviceCharge.trim().ifBlank { "0" })
        addProperty("tdsAmount", input.tdsAmount.trim().ifBlank { "0" })
        addProperty("transportationAmt", input.transportationAmt.trim().ifBlank { "0" })
        addProperty("notes", input.notes)
        addProperty("searchInvoice", "")
        addProperty("isInstallment", false)
        add("installmentData", JsonNull.INSTANCE)
        addProperty("isCompanyScheme", true)
        addProperty("name", input.name.trim())
        addProperty("mobile", input.mobile.trim())
        addProperty("address", input.address.trim())
        val stamp = System.currentTimeMillis()
        add("products", JsonArray().apply {
            input.lines.forEachIndexed { i, line ->
                add(JsonObject().apply {
                    addProperty("id", stamp + i)
                    line.product.id.toIntOrNull()?.let { addProperty("product", it) } ?: addProperty("product", line.product.id)
                    addProperty("product_name", line.product.name)
                    addProperty("product_code", line.product.code)
                    addProperty("serial_no", line.serialNo)
                    addProperty("unit", line.product.unit)
                    addProperty("qty", line.qty)
                    addProperty("price", line.price)
                    addProperty("warehouse", line.warehouseId)
                    line.snapshot?.forEach { (k, v) ->
                        if (v.isBlank()) add(k, JsonNull.INSTANCE) else addProperty(k, v)
                    }
                })
            }
        })
    }
}
