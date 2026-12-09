package com.example.cashbookbd.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * `GET /chart_of_accounts/ddl/l4-list?searchName=&acType=` — the searchable
 * "Select Ledger" source (COA level-4 accounts unioned with customer/party rows).
 *
 * Wrapped by `foundData()`, so the rows sit at `data.data`. When `searchName` is
 * blank the backend returns a bare `[]` (not this envelope), so callers must
 * avoid searching on an empty query.
 */
data class LedgerSearchResponse(
    @SerializedName("success") val success: Boolean = false,
    @SerializedName("message") val message: String? = null,
    @SerializedName("data") val data: LedgerSearchEnvelope? = null,
    @SerializedName("error") val error: ApiError? = null,
)

data class LedgerSearchEnvelope(
    @SerializedName("data") val items: List<LedgerSearchItemDto>? = null,
    @SerializedName("transaction_date") val transactionDate: String? = null,
)

/**
 * One ledger/account option. `value` is the ledger/account id to send as
 * `ledger_id`; `label` is the display name. The numbered labels are the party
 * details the web's `DdlMultiline` prints under that name: `label_2` mobile,
 * `label_3` address, `label_4` code, `label_5` the relation's name — and
 * [relation] says what that name is to the party ('father', 'husband'…).
 *
 * The chart half of the list sends a single space in each party column as a
 * UNION placeholder, so every one of them arrives blank-ish and is trimmed.
 */
data class LedgerSearchItemDto(
    @SerializedName("value") val value: Long? = null,
    @SerializedName("label") val label: String? = null,
    @SerializedName("label_2") val mobile: String? = null,
    @SerializedName("label_3") val address: String? = null,
    @SerializedName("label_4") val code: String? = null,
    @SerializedName("label_5") val father: String? = null,
    @SerializedName("relation") val relation: String? = null,
    @SerializedName("bangla") val bangla: String? = null,
)
