package com.example.cashbookbd.data.repository

import com.example.cashbookbd.core.KnownLabels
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

/** The dropdown choices the Add/Edit CoA Level 3 form needs. */
data class CoaL3FormOptions(
    /** CoA Level 2 heads (`coal2/coal2-list`). */
    val l2Options: List<SelectorOption>,
    /** Business sources; empty when the tenant has none (the select is hidden). */
    val sources: List<SelectorOption>,
)

/** The stored CoA Level 3 fields the edit form prefills (`coal3/{id}`). */
data class CoaL3Details(
    val l2Id: String,
    val sourceId: String?,
    val name: String,
    /** The Bangla name (`name_local`); kept on update so an edit never erases it. */
    val nameLocal: String = "",
)

/** The stored CoA Level 4 fields the edit form prefills (`coal4/{id}`). */
data class CoaL4Details(
    /** The Accounts Group Head (CoA L3), labelled in the app language. */
    val l3: SelectorOption?,
    val reportingToId: String?,
    val name: String,
    val nameLocal: String,
    /** A shared master head (no company): the server refuses its edit. */
    val isGlobal: Boolean,
)

/**
 * Backs the Add/Edit CoA Level 3 form — a port of the web's /coal3/add-coal3
 * and /coal3/edit-coal3/:id screens.
 */
class CoaRepository(
    private val api: ReportApiService,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    companion object {
        private const val HTTP_UNAUTHORIZED = 401
        private const val SESSION_EXPIRED = "Your session has expired. Please log in again."
        private const val NO_NETWORK = "No internet connection. Please check your network and try again."
    }

    /**
     * Loads the form's dropdowns: the L2 heads from `coal2/coal2-list` and the
     * sources that ride on the `coal3/coal3-list` payload. Sources are
     * best-effort — a failure just hides the Source select.
     */
    suspend fun loadFormOptions(): Resource<CoaL3FormOptions> = withContext(ioDispatcher) {
        try {
            val l2Resp = api.get(
                "coal2/coal2-list",
                mapOf("page" to "1", "per_page" to "500", "search" to ""),
            )
            if (l2Resp.code() == HTTP_UNAUTHORIZED) {
                return@withContext Resource.Error(SESSION_EXPIRED, isUnauthorized = true)
            }
            val l2Json = l2Resp.jsonBody()
            val rejected = l2Json?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean == false ||
                (!l2Resp.isSuccessful && l2Resp.code() != 201)
            if (rejected) {
                return@withContext Resource.Error(
                    l2Json?.message() ?: "Server error (${l2Resp.code()}). Please try again later."
                )
            }
            // Paginator at data.data; the rows ({serial, id, name}) at data.data.data.
            val l2Options = l2Json?.getAsJsonObject("data")
                ?.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
                ?.get("data")?.takeIf { it.isJsonArray }?.asJsonArray
                ?.toOptions().orEmpty()

            // The CoA L3 list payload carries an extra "sources" array.
            val sources = runCatching {
                val resp = api.get(
                    "coal3/coal3-list",
                    mapOf("page" to "1", "per_page" to "1", "search" to ""),
                )
                val data = resp.jsonBody()?.getAsJsonObject("data")
                val inner = data?.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
                (inner?.get("sources") ?: data?.get("sources"))
                    ?.takeIf { it.isJsonArray }?.asJsonArray?.toOptions().orEmpty()
            }.getOrDefault(emptyList())

            Resource.Success(CoaL3FormOptions(l2Options = l2Options, sources = sources))
        } catch (e: IOException) {
            Resource.Error(NO_NETWORK)
        } catch (e: HttpException) {
            Resource.Error("Server error (${e.code()}). Please try again later.")
        } catch (e: Exception) {
            Resource.Error("Something went wrong. Please try again.")
        }
    }

    /** The stored model for the edit prefill (`coal3/{id}` → data.data). */
    suspend fun loadCoaL3(id: String): Resource<CoaL3Details> = withContext(ioDispatcher) {
        try {
            val response = api.get("coal3/$id", emptyMap())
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
            val model = json?.getAsJsonObject("data")
                ?.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
                ?: return@withContext Resource.Error("CoA Level 3 not found.")
            val l2Id = model.str("acc_coa_level2_id")
                ?: return@withContext Resource.Error("CoA Level 3 not found.")
            Resource.Success(
                CoaL3Details(
                    l2Id = l2Id,
                    sourceId = model.str("acc_source_id"),
                    name = model.str("name").orEmpty(),
                    nameLocal = model.str("name_local").orEmpty(),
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
     * Creates (`coal3/store`) or updates (`coal3/update/{id}`) a CoA Level 3.
     * The controller reads the L2 and source under two names each, so both
     * aliases are sent; `code` mirrors `name`, as on the web. A null [sourceId]
     * is simply omitted, which Laravel reads as null.
     */
    suspend fun saveCoaL3(
        coaId: String?,
        l2Id: String,
        sourceId: String?,
        name: String,
        nameLocal: String = "",
    ): Resource<String> = withContext(ioDispatcher) {
        val trimmed = name.trim()
        val body = buildMap {
            put("coal2_id", l2Id)
            put("l2_id", l2Id)
            sourceId?.takeIf { it.isNotBlank() }?.let {
                put("source_id", it)
                put("acc_source_id", it)
            }
            put("code", trimmed)
            put("name", trimmed)
            // Always sent, as the web does (AddCoaL3.tsx:166): the update sets
            // name_local from the request, so leaving it out erased the Bangla name.
            put("name_local", nameLocal.trim())
        }
        val path = if (coaId == null) "coal3/store" else "coal3/update/$coaId"
        try {
            val response = api.post(path, body)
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
            Resource.Success(json?.message()?.takeIf { it.isNotBlank() } ?: "CoA Level 3 saved successfully")
        } catch (e: IOException) {
            Resource.Error(NO_NETWORK)
        } catch (e: HttpException) {
            Resource.Error("Server error (${e.code()}). Please try again later.")
        } catch (e: Exception) {
            Resource.Error("Something went wrong. Please try again.")
        }
    }

    // ---- CoA Level 4 (web AddCoaL4.tsx) ----

    /**
     * The Reporting To choices: the `reporttos` array on the `coal4/coal4-list`
     * payload (AddCoaL4.tsx:52-66). Best-effort, like the web: a failure is an
     * empty list.
     */
    suspend fun loadL4ReportTos(): List<SelectorOption> = withContext(ioDispatcher) {
        runCatching {
            val resp = api.get(
                "coal4/coal4-list",
                mapOf("page" to "1", "per_page" to "1", "search" to ""),
            )
            val data = resp.jsonBody()?.getAsJsonObject("data")
            val inner = data?.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
            (inner?.get("reporttos") ?: data?.get("reporttos"))
                ?.takeIf { it.isJsonArray }?.asJsonArray?.toOptions().orEmpty()
        }.getOrDefault(emptyList())
    }

    /**
     * The Accounts Group Head search (`chart_of_accounts/ddl/l3-list?searchName=`),
     * the web's ChartOfAccountsL3 box. The label follows the app language.
     */
    suspend fun searchL3(keyword: String): Resource<List<SelectorOption>> = withContext(ioDispatcher) {
        try {
            val response = api.get(
                "chart_of_accounts/ddl/l3-list",
                mapOf("searchName" to keyword, "acType" to "L3"),
            )
            if (response.code() == HTTP_UNAUTHORIZED) {
                return@withContext Resource.Error(SESSION_EXPIRED, isUnauthorized = true)
            }
            // No match comes back as success:false ("not found"); a blank search as [].
            val body = response.body()
            val rows = when {
                body == null -> null
                body.isJsonArray -> body.asJsonArray
                body.isJsonObject -> body.asJsonObject.get("data")?.takeIf { it.isJsonArray }?.asJsonArray
                else -> null
            }
            Resource.Success(
                rows?.mapNotNull { element ->
                    val obj = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                    val id = obj.str("id") ?: return@mapNotNull null
                    val name = obj.str("name") ?: id
                    SelectorOption(id, KnownLabels.localOr(name, obj.str("name_local")))
                }.orEmpty()
            )
        } catch (e: IOException) {
            Resource.Error(NO_NETWORK)
        } catch (e: HttpException) {
            Resource.Error("Server error (${e.code()}). Please try again later.")
        } catch (e: Exception) {
            Resource.Error("Something went wrong. Please try again.")
        }
    }

    /** The stored CoA Level 4 for the edit prefill (`coal4/{id}` -> data.data). */
    suspend fun loadCoaL4(id: String): Resource<CoaL4Details> = withContext(ioDispatcher) {
        try {
            val response = api.get("coal4/$id", emptyMap())
            if (response.code() == HTTP_UNAUTHORIZED) {
                return@withContext Resource.Error(SESSION_EXPIRED, isUnauthorized = true)
            }
            val json = response.jsonBody()
            val rejected = json?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean == false ||
                (!response.isSuccessful && response.code() != 201)
            if (rejected) {
                return@withContext Resource.Error(json?.message() ?: "CoA Level 4 not found.")
            }
            val data = json?.getAsJsonObject("data")
            val model = data?.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
                ?: data
                ?: return@withContext Resource.Error("CoA Level 4 not found.")
            val coa3 = model.get("coa3s")?.takeIf { it.isJsonObject }?.asJsonObject
            val isGlobal = model.get("is_global")?.takeUnless { it.isJsonNull }
                ?.let { runCatching { it.asBoolean }.getOrNull() }
                ?: (model.str("company_id") == null)
            Resource.Success(
                CoaL4Details(
                    l3 = model.str("acc_coa_level3_id")?.let { l3Id ->
                        val l3Name = coa3?.str("name") ?: model.str("l3_name") ?: l3Id
                        val l3Local = coa3?.str("name_local") ?: model.str("l3_name_local")
                        SelectorOption(l3Id, KnownLabels.localOr(l3Name, l3Local))
                    },
                    reportingToId = model.str("acc_reporting_to_id"),
                    name = model.str("name").orEmpty(),
                    nameLocal = model.str("name_local").orEmpty(),
                    // AddCoaL4.tsx:88-95: a shared head (no company) cannot be edited.
                    isGlobal = isGlobal,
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
     * Creates (`coal4/store`) or updates (`coal4/update/{id}`) a CoA Level 4,
     * with the web's payload (AddCoaL4.tsx:201-208): coal3_id and its l3_id
     * alias, reporting_to, code = name, name and name_local.
     */
    suspend fun saveCoaL4(
        coaId: String?,
        l3Id: String,
        reportingToId: String?,
        name: String,
        nameLocal: String,
    ): Resource<String> = withContext(ioDispatcher) {
        val trimmed = name.trim()
        val body = buildMap {
            put("coal3_id", l3Id)
            put("l3_id", l3Id)
            reportingToId?.takeIf { it.isNotBlank() }?.let { put("reporting_to", it) }
            put("code", trimmed)
            put("name", trimmed)
            put("name_local", nameLocal.trim())
        }
        val path = if (coaId == null) "coal4/store" else "coal4/update/$coaId"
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
            // store/update answer with the saved row (foundData), so the message is the app's own.
            Resource.Success(
                if (coaId == null) "CoA Level 4 created successfully" else "CoA Level 4 updated successfully"
            )
        } catch (e: IOException) {
            Resource.Error(NO_NETWORK)
        } catch (e: HttpException) {
            Resource.Error("Server error (${e.code()}). Please try again later.")
        } catch (e: Exception) {
            Resource.Error("Something went wrong. Please try again.")
        }
    }

    /** Maps an array of `{id, name}` rows to [SelectorOption]s. */
    private fun JsonArray.toOptions(): List<SelectorOption> = mapNotNull { element ->
        val obj = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
        val id = obj.str("id") ?: return@mapNotNull null
        SelectorOption(id, obj.str("name") ?: id)
    }

    private fun JsonObject.str(key: String): String? =
        get(key)?.takeUnless { it.isJsonNull }?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }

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
