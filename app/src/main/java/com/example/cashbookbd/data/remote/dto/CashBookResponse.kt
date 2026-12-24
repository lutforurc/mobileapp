package com.example.cashbookbd.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * `GET /reports/cashbook`, wrapped by `foundData()` so the row list lives at
 * `data.data`. Money columns (`debit`/`credit`/`balance`) arrive as numbers for
 * the pushed summary rows and as decimal strings for real rows, so they're typed
 * as [String] here (Gson coerces both) and parsed in the mapping layer.
 */
data class CashBookResponse(
    @SerializedName("success") val success: Boolean = false,
    @SerializedName("message") val message: String? = null,
    @SerializedName("data") val data: CashBookEnvelope? = null,
    @SerializedName("error") val error: ApiError? = null,
)

data class CashBookEnvelope(
    @SerializedName("data") val rows: List<CashBookRowDto>? = null,
    @SerializedName("transaction_date") val transactionDate: String? = null,
)

data class CashBookRowDto(
    @SerializedName("mtm_id") val mtmId: Long? = null,
    @SerializedName("vr_no") val vrNo: String? = null,
    @SerializedName("combined_number") val combinedNumber: String? = null,
    @SerializedName("nam") val particulars: String? = null,
    /**
     * The plain fields the 2026-08-19 security pass added: the account the row
     * is against (also carrying the summary labels "…Total"/"Balance"), and
     * the party the voucher was raised with, or null. Text, no markup — `nam`
     * above is the legacy composed fragment, kept only until every client
     * reads these.
     */
    @SerializedName("account_name") val accountName: String? = null,
    @SerializedName("party_name") val partyName: String? = null,
    @SerializedName("vr_date") val vrDate: String? = null,
    @SerializedName("remarks") val remarks: String? = null,
    @SerializedName("pay_branch_name") val payBranchName: String? = null,
    @SerializedName("debit") val debit: String? = null,
    @SerializedName("credit") val credit: String? = null,
    @SerializedName("balance") val balance: String? = null,
    /** Pipe-separated voucher attachment file names, or null. */
    @SerializedName("voucher_image") val voucherImage: String? = null,
    /** The branch id already zero-padded to 4 by the endpoint ("0007"). */
    @SerializedName("branchPad") val branchPad: String? = null,
    // The row ACTION column's facts (web CashBook.tsx:573-590). Raw elements:
    // the server sends 1/0, "1"/"0" or null depending on the query.
    @SerializedName("is_approved") val isApproved: com.google.gson.JsonElement? = null,
    /** A screen the number cannot name (`employee_loan`). */
    @SerializedName("edit_screen") val editScreen: String? = null,
    /** The invoice form that wrote the voucher ("order" / "tiles"); null on older ones. */
    @SerializedName("invoice_workflow") val invoiceWorkflow: String? = null,
    @SerializedName("edit_vr_no") val editVrNo: String? = null,
)
