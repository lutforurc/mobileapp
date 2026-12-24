package com.example.cashbookbd.ui.quotation

import android.content.Context
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.remote.WebApi
import com.example.cashbookbd.di.ServiceLocator
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonNull
import com.google.gson.JsonObject

/*
 * Quotation papers in the app's PaperDialog: the web's own paper code draws
 * them, so the app only fetches what the web's Print buttons fetch and hands
 * it over. There is no printing on the app; the popup only shows the paper.
 */

/** A paper ready for PaperDialog. */
internal data class QuotationPaper(val title: String, val kind: String, val dataJson: String)

/** The signed-in branch, as the web's `settings.data.branch.id`. */
internal fun sessionBranchId(context: Context): String? =
    ServiceLocator.provideSessionManager(context).state.value.settings?.branchId?.toString()

/**
 * The branch's saved layout for [docType] (`GET print-templates/{docType}`,
 * data.data.layout). No layout, or any failure, is null: the paper then uses
 * the designer's default, as the web does.
 */
internal suspend fun paperLayout(api: WebApi, docType: String, branchId: String?): JsonElement {
    val params = if (branchId.isNullOrBlank()) emptyMap() else mapOf("branch_id" to branchId)
    return when (val r = api.get("print-templates/$docType", params)) {
        is Resource.Success -> r.data.jPayload().get("layout")?.takeUnless { it.isJsonNull } ?: JsonNull.INSTANCE
        else -> JsonNull.INSTANCE
    }
}

/**
 * One quotation's paper (web QuotationPrintButton): `GET quotation/show/{id}`,
 * then the branch's 'quotation' layout for the quotation's own branch.
 */
internal suspend fun loadQuotationPaper(api: WebApi, id: Long, fallbackBranchId: String?): Resource<QuotationPaper> {
    val payload = when (val r = api.get("quotation/show/$id")) {
        is Resource.Success -> r.data.jPayload()
        is Resource.Error -> return r
        Resource.Loading -> return Resource.Error("Quotation not found")
    }
    if (payload.size() == 0) return Resource.Error("Quotation not found")
    val layout = paperLayout(api, "quotation", payload.jStr("branch_id").ifBlank { fallbackBranchId.orEmpty() })
    val data = JsonObject().apply {
        add("quotation", payload)
        add("layout", layout)
    }
    return Resource.Success(QuotationPaper(payload.jStr("quotation_no").ifBlank { "Quotation" }, "quotation", data.toString()))
}

/** A whole-report paper drawn as `document` (web useDesignedPrint, no Rows/Font boxes typed). */
internal suspend fun loadReportPaper(
    api: WebApi,
    docType: String,
    title: String,
    branchId: String?,
    basic: JsonObject,
    products: List<JsonObject>,
): QuotationPaper {
    val data = JsonObject().apply {
        addProperty("docType", docType)
        add("layout", paperLayout(api, docType, branchId))
        add("basic", basic)
        add("products", JsonArray().apply { products.forEach { add(it) } })
        add("branch", JsonNull.INSTANCE)
    }
    return QuotationPaper(title, "document", data.toString())
}
