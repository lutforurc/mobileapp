package com.example.cashbookbd.data.repository

import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.remote.ReportApiService
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.google.gson.JsonElement
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/** The pickers the Add Branch form needs, from `settings/get-branch-settings`. */
data class BranchFormOptions(
    val branchTypes: List<SelectorOption>,
    val businessTypes: List<SelectorOption>,
    val paperSizes: List<SelectorOption>,
    /** Which purchase/sales screens the branch works with (fixed ids: 1 general, 2 electronics, 3 construction, 4 trading). */
    val inventorySystems: List<SelectorOption>,
)

/**
 * A branch loaded for editing: [fields] is every scalar the server sent back for
 * it, kept verbatim so an update can return the ones this form does not show.
 */
data class BranchEditData(
    val fields: Map<String, String>,
    val branchTypes: List<SelectorOption>,
    val businessTypes: List<SelectorOption>,
    val paperSizes: List<SelectorOption>,
)

/** One branch's Language Settings (`GET/POST settings/language`). */
data class BranchLanguageSettings(
    /** "" while the company does not run a local language; otherwise its code ("bn"). */
    val localLanguage: String,
    /** The local language's own name ("বাংলা"). */
    val localLabel: String,
    val uiLanguage: String,
    val printLanguage: String,
    val digitStyle: String,
    /** Echoed back on save so the panel does not reset a value it does not edit. */
    val fontScale: Double?,
)

/** One branch's face-terminal choices (`hrm/attendance/devices/settings`). */
data class BranchFaceSettings(
    val autoApprove: Boolean,
    val retentionDays: Int,
    /** Attendance may be entered ahead of today, up to the month's end (web AddBranch.tsx:3911-3927). */
    val allowAdvance: Boolean = false,
    /** Absent on ONE side of a holiday run: none | weekly | all (api c32f0f46). */
    val sandwichOneSide: String = "none",
)

/**
 * Branch create/update and their picker sources.
 *
 * Both take the form's values keyed by API name, so the wizard's configuration
 * in `BranchForm` is the only place field names are written down.
 */
class BranchRepository(
    private val api: ReportApiService,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    companion object {
        private const val HTTP_UNAUTHORIZED = 401
        private const val HTTP_FORBIDDEN = 403
    }

    /** Loads the branch-type, business-type and paper-size pickers. */
    suspend fun loadFormOptions(): Resource<BranchFormOptions> = withContext(ioDispatcher) {
        call("settings/get-branch-settings", emptyMap()) { body ->
            // foundData nests the payload under data.data.
            val payload = body?.getAsJsonObject("data")?.getAsJsonObject("data")
            BranchFormOptions(
                branchTypes = payload.options("branchType"),
                businessTypes = payload.options("businessType"),
                paperSizes = payload.options("paperSize"),
                inventorySystems = payload.options("inventorySystem"),
            )
        }
    }

    /** Creates a branch from the wizard's values. Returns the server's message. */
    suspend fun store(
        values: Map<String, String>,
        padHeader: okhttp3.MultipartBody.Part? = null,
    ): Resource<String> = withContext(ioDispatcher) {
        save("branch/branch-store", values.trimmed(), padHeader) { responseBody ->
            responseBody?.get("message")?.takeUnless { it.isJsonNull }?.asString
                ?.takeIf { it.isNotBlank() }
                ?: "Branch saved successfully"
        }
    }.also { com.example.cashbookbd.data.repository.ReportRepository.clearBranchCache() }

    /**
     * The plan's branch seats: (limit, used) when the plan caps branches and
     * every seat is taken, else null. The web's RequireBranchQuota: `max_branches`
     * from `subscription/current` (null or 0 = unlimited), the count from
     * `branch/branch-list`'s total. A failed read lets the form open; the
     * server's own check still refuses the save.
     */
    suspend fun branchQuotaFull(): Pair<Int, Int>? = quotaFull("max_branches", "branch/branch-list")

    /**
     * The plan's user seats, as [branchQuotaFull]: the web's RequireUserQuota,
     * `max_users` against `user/user-list`'s total.
     */
    suspend fun userQuotaFull(): Pair<Int, Int>? = quotaFull("max_users", "user/user-list")

    private suspend fun quotaFull(limitKey: String, listPath: String): Pair<Int, Int>? = withContext(ioDispatcher) {
        fun JsonElement?.obj() = this?.takeIf { it.isJsonObject }?.asJsonObject
        fun JsonObject?.num(key: String) = this?.get(key)?.takeUnless { it.isJsonNull }
            ?.takeIf { it.isJsonPrimitive }?.asString?.toDoubleOrNull()?.toInt()
        runCatching {
            val sub = api.get("subscription/current", emptyMap()).body().obj()?.get("data").obj()
            val limit = sub.num(limitKey)?.takeIf { it > 0 } ?: return@runCatching null
            val list = api.get(listPath, mapOf("page" to "1", "per_page" to "1", "search" to "")).body().obj()
            val data = list?.get("data").obj()
            val total = data?.get("data").obj().num("total") ?: data.num("total") ?: list.num("total") ?: 0
            if (total >= limit) limit to total else null
        }.getOrNull()
    }

    /** Loads one branch's current values plus the two pickers, for editing. */
    suspend fun loadForEdit(branchId: String): Resource<BranchEditData> = withContext(ioDispatcher) {
        get("branch/branch-edit/$branchId") { body ->
            val payload = body?.getAsJsonObject("data")?.getAsJsonObject("data")
            val branch = payload?.get("branch")?.takeIf { it.isJsonObject }?.asJsonObject
            BranchEditData(
                fields = branch.scalars(),
                branchTypes = payload.options("branchType"),
                businessTypes = payload.options("businessType"),
                paperSizes = payload.options("paperSize"),
            )
        }
    }

    /**
     * Updates a branch.
     *
     * `branch/branch-update` rewrites every column and meta row from the request,
     * defaulting anything absent to 0/null — so a partial payload silently wipes
     * settings this form never shows. [existing] is therefore posted back whole,
     * with only the edited fields overwritten. `branch_id` (the hashed id the
     * endpoint resolves on) rides along inside [existing].
     */
    suspend fun update(
        existing: Map<String, String>,
        values: Map<String, String>,
        padHeader: okhttp3.MultipartBody.Part? = null,
    ): Resource<String> = withContext(ioDispatcher) {
        save("branch/branch-update", (existing + values).trimmed(), padHeader) { responseBody ->
            responseBody?.get("message")?.takeUnless { it.isJsonNull }?.asString
                ?.takeIf { it.isNotBlank() }
                ?: "Branch updated successfully"
        }
    }.also { com.example.cashbookbd.data.repository.ReportRepository.clearBranchCache() }

    /**
     * Puts a branch's opening balances back to zero so they can be keyed again.
     *
     * An opening balance is written once and then refuses to change, which
     * leaves a branch that mistyped one with nowhere to go. This clears the two
     * columns holding the figure -- products and customers/suppliers -- and only
     * those two: the journal and stock entries an opening also raised are left
     * alone, because a product's opening is recorded as an ordinary inventory
     * purchase and nothing could tell it from a real one.
     *
     * Needs the `branch.opening.clear` permission; refused with 403 otherwise.
     */
    suspend fun clearOpening(branchId: String): Resource<String> = withContext(ioDispatcher) {
        call("branch/clear-opening", mapOf("branch_id" to branchId)) { responseBody ->
            responseBody?.get("message")?.takeUnless { it.isJsonNull }?.asString
                ?.takeIf { it.isNotBlank() }
                ?: "Opening cleared"
        }
    }

    /**
     * Withdraws every voucher the branch holds from the books in one stroke.
     *
     * Only `main_trx_master.status` is written — nothing is deleted. Every
     * report, ledger and balance reaches a voucher through that table and asks
     * for status = 1, so a zero takes it out of the accounts while the entry
     * stays on record for anyone who has to answer for the clear.
     *
     * Needs the `branch.transaction.clear` permission; refused with 403 otherwise.
     */
    suspend fun clearTransactions(branchId: String): Resource<String> = withContext(ioDispatcher) {
        call("branch/clear-transaction", mapOf("branch_id" to branchId)) { responseBody ->
            responseBody?.get("message")?.takeUnless { it.isJsonNull }?.asString
                ?.takeIf { it.isNotBlank() }
                ?: "Transactions cleared"
        }
    }

    /** Loads this branch's language settings (`GET settings/language`). */
    suspend fun loadLanguageSettings(branchId: String): Resource<BranchLanguageSettings> =
        withContext(ioDispatcher) {
            get("settings/language", mapOf("branch_id" to branchId)) { body ->
                val payload = body?.getAsJsonObject("data")?.getAsJsonObject("data")
                val languages = payload?.get("languages")?.takeIf { it.isJsonArray }?.asJsonArray
                val label = languages?.mapNotNull { element ->
                    val obj = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                    val code = obj.get("code")?.takeUnless { it.isJsonNull }?.asString.orEmpty()
                    if (code.isNotBlank() && code != "en") {
                        obj.get("native_name")?.takeUnless { it.isJsonNull }?.asString
                            ?.takeIf { it.isNotBlank() }
                    } else {
                        null
                    }
                }?.firstOrNull().orEmpty().ifBlank { "বাংলা" }
                BranchLanguageSettings(
                    localLanguage = payload?.get("local_language")?.takeUnless { it.isJsonNull }
                        ?.asString.orEmpty(),
                    localLabel = label,
                    uiLanguage = choiceOf(payload?.get("ui_language")?.takeUnless { it.isJsonNull }?.asString),
                    printLanguage = choiceOf(payload?.get("print_language")?.takeUnless { it.isJsonNull }?.asString),
                    digitStyle = payload?.get("digit_style")?.takeUnless { it.isJsonNull }?.asString
                        ?.takeIf { it == "latin" || it == "native" } ?: "auto",
                    fontScale = payload?.get("font_scale")?.takeUnless { it.isJsonNull }
                        ?.asString?.toDoubleOrNull(),
                )
            }
        }

    /**
     * Saves this branch's language settings (`POST settings/language`,
     * permission `language.settings`). `local_language` travels as an explicit
     * null to turn the company's local language off, exactly as the web sends it.
     */
    suspend fun saveLanguageSettings(
        branchId: String,
        localLanguage: String,
        uiLanguage: String,
        printLanguage: String,
        digitStyle: String,
        fontScale: Double?,
    ): Resource<String> = withContext(ioDispatcher) {
        val body = JsonObject().apply {
            add(
                "local_language",
                if (localLanguage.isBlank()) JsonNull.INSTANCE else JsonPrimitive(localLanguage),
            )
            addNumberOrText("branch_id", branchId)
            fontScale?.let { addProperty("font_scale", it) }
            if (localLanguage.isNotBlank()) {
                addProperty("ui_language", uiLanguage)
                addProperty("print_language", printLanguage)
                addProperty("digit_style", digitStyle)
            }
        }
        postJson("settings/language", body) { responseBody ->
            responseBody?.get("message")?.takeUnless { it.isJsonNull }?.asString
                ?.takeIf { it.isNotBlank() } ?: "Language settings saved"
        }
    }

    /** Loads this branch's face-terminal choices. */
    suspend fun loadFaceSettings(branchId: String): Resource<BranchFaceSettings> =
        withContext(ioDispatcher) {
            get("hrms/attendance/devices/settings", mapOf("branch_id" to branchId)) { body ->
                val payload = body?.getAsJsonObject("data")?.getAsJsonObject("data")
                    ?.getAsJsonObject("data")
                BranchFaceSettings(
                    autoApprove = payload?.get("auto_approve")?.let(::truthy) == true,
                    retentionDays = payload?.get("retention_days")?.takeUnless { it.isJsonNull }
                        ?.asString?.toIntOrNull() ?: 0,
                    allowAdvance = payload?.get("allow_advance")?.let(::truthy) == true,
                    sandwichOneSide = payload?.get("sandwich_one_side")?.takeUnless { it.isJsonNull }?.asString
                        ?.takeIf { it in listOf("none", "weekly", "all") } ?: "none",
                )
            }
        }

    /** Saves this branch's face-terminal choices (`POST hrm/attendance/devices/settings`). */
    suspend fun saveFaceSettings(
        branchId: String,
        autoApprove: Boolean,
        retentionDays: Int,
        allowAdvance: Boolean,
        sandwichOneSide: String = "none",
    ): Resource<String> = withContext(ioDispatcher) {
        val body = JsonObject().apply {
            addNumberOrText("branch_id", branchId)
            addProperty("auto_approve", if (autoApprove) 1 else 0)
            addProperty("retention_days", retentionDays)
            addProperty("allow_advance", if (allowAdvance) 1 else 0)
            addProperty("sandwich_one_side", sandwichOneSide)
        }
        postJson("hrms/attendance/devices/settings", body) { responseBody ->
            responseBody?.get("message")?.takeUnless { it.isJsonNull }?.asString
                ?.takeIf { it.isNotBlank() } ?: "Face terminal settings saved"
        }
    }

    /** "local" or "en" — the only two choices the language endpoint stores. */
    private fun choiceOf(value: String?): String = if (value == "local") "local" else "en"

    private fun truthy(value: JsonElement): Boolean {
        if (!value.isJsonPrimitive) return false
        val prim = value.asJsonPrimitive
        if (prim.isBoolean) return prim.asBoolean
        val text = prim.asString.trim()
        return text == "1" || text.equals("true", ignoreCase = true)
    }

    private fun JsonObject.addNumberOrText(key: String, value: String) {
        value.trim().toIntOrNull()?.let { addProperty(key, it) } ?: addProperty(key, value)
    }

    private fun Map<String, String>.trimmed(): Map<String, String> =
        mapValues { (_, value) -> value.trim() }

    /**
     * Every scalar field of a JSON object as strings. Nested objects and arrays
     * are dropped: they are relations the update endpoint does not read, and a
     * form-encoded body cannot carry them anyway.
     */
    private fun JsonObject?.scalars(): Map<String, String> {
        val obj = this ?: return emptyMap()
        return obj.entrySet().mapNotNull { (key, value) ->
            when {
                value == null || value.isJsonNull -> key to ""
                value.isJsonPrimitive -> key to value.asString
                else -> null
            }
        }.toMap()
    }

    /** GETs and maps the body via [onSuccess]. */
    private suspend fun <T> get(
        path: String,
        onSuccess: (JsonObject?) -> T,
    ): Resource<T> = request(onSuccess) { api.get(path, emptyMap()) }

    /** GETs with query parameters (the language and terminal settings). */
    private suspend fun <T> get(
        path: String,
        params: Map<String, String>,
        onSuccess: (JsonObject?) -> T,
    ): Resource<T> = request(onSuccess) { api.get(path, params) }

    /** POSTs a JSON object, preserving an explicit null (turning local off). */
    private suspend fun <T> postJson(
        path: String,
        body: JsonObject,
        onSuccess: (JsonObject?) -> T,
    ): Resource<T> = request(onSuccess) { api.postObjectRaw(path, body) }

    /**
     * POSTs and maps the body via [onSuccess].
     *
     * Failures are read from the JSON `success` field rather than the HTTP
     * status: the API's `notFound()` helper answers **201** with
     * `success: false` (a validation error arrives that way), so status alone
     * would read as a success.
     */
    private suspend fun <T> call(
        path: String,
        body: Map<String, String>,
        onSuccess: (JsonObject?) -> T,
    ): Resource<T> = request(onSuccess) { api.post(path, body) }

    /**
     * A branch save. With a newly picked letterhead image the whole form goes
     * as multipart, as the web's buildBranchFormData sends it -- every field a
     * text part, the stored image path left out, the file as pad_header_image.
     */
    private suspend fun <T> save(
        path: String,
        body: Map<String, String>,
        padHeader: okhttp3.MultipartBody.Part?,
        onSuccess: (JsonObject?) -> T,
    ): Resource<T> = if (padHeader == null) {
        call(path, body, onSuccess)
    } else {
        request(onSuccess) {
            api.postMultipart(
                path,
                (body - "pad_header_image").mapValues { com.example.cashbookbd.core.UriParts.text(it.value) },
                listOf(padHeader),
            )
        }
    }

    private suspend fun <T> request(
        onSuccess: (JsonObject?) -> T,
        send: suspend () -> Response<JsonElement>,
    ): Resource<T> = try {
        val response = send()
        when {
            response.code() == HTTP_UNAUTHORIZED ->
                Resource.Error("Your session has expired. Please log in again.", isUnauthorized = true)

            response.code() == HTTP_FORBIDDEN -> {
                // The body may say more than "no" — clearing transactions, for
                // one, refuses with who to call and severity: "info" so the
                // refusal reads as a notice, not a fault. Carry both through
                // instead of flattening every 403 to the generic line.
                val json = response.jsonBody()
                Resource.Error(
                    message = json?.get("message")?.takeUnless { it.isJsonNull }?.asString
                        ?.takeIf { it.isNotBlank() }
                        ?: "You do not have permission to do this.",
                    severity = json?.get("severity")?.takeUnless { it.isJsonNull }?.asString,
                )
            }

            else -> {
                val json = response.jsonBody()
                val success = json?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean
                if (success == false) {
                    // Most refusals carry a top-level `message`; the subscription
                    // quota guards (branch/transaction limits) nest theirs at
                    // `error.message` instead — checked here so "Branch quota
                    // reached (3/3)" reaches the user instead of a generic line.
                    val message = json.get("message")?.takeUnless { it.isJsonNull }?.asString
                        ?.takeIf { it.isNotBlank() }
                        ?: json.get("error")?.takeIf { it.isJsonObject }?.asJsonObject
                            ?.get("message")?.takeUnless { it.isJsonNull }?.asString
                            ?.takeIf { it.isNotBlank() }
                    Resource.Error(message ?: "The server rejected the request.")
                } else if (!response.isSuccessful && response.code() != 201) {
                    Resource.Error("Server error (${response.code()}). Please try again later.")
                } else {
                    Resource.Success(onSuccess(json))
                }
            }
        }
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

    /**
     * The response's JSON, from wherever Retrofit put it: a non-2xx reply lands
     * in `errorBody()`, not `body()`, and that is where its reason lives.
     */
    private fun Response<JsonElement>.jsonBody(): JsonObject? {
        body()?.takeIf { it.isJsonObject }?.let { return it.asJsonObject }
        val raw = errorBody()?.string()?.takeIf { it.isNotBlank() } ?: return null
        return runCatching { JsonParser.parseString(raw) }.getOrNull()
            ?.takeIf { it.isJsonObject }?.asJsonObject
    }

    /** Reads a `[{id, name}]` list into picker options. */
    private fun JsonObject?.options(key: String): List<SelectorOption> {
        val array = this?.get(key)?.takeIf { it.isJsonArray }?.asJsonArray ?: return emptyList()
        return array.mapNotNull { element: JsonElement ->
            val obj = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val id = obj.get("id")?.takeUnless { it.isJsonNull }?.asString ?: return@mapNotNull null
            val name = obj.get("name")?.takeUnless { it.isJsonNull }?.asString.orEmpty()
            SelectorOption(id = id, label = name)
        }
    }
}
