package com.example.cashbookbd.data.remote

import com.example.cashbookbd.core.WhyFailedCatalogue
import com.google.gson.JsonParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Interceptor
import okhttp3.Response
import okio.Buffer

/**
 * What the app was doing when the server said no -- the web's refusalContext.
 *
 * In memory only. It holds the server's sentence, "METHOD path (HTTP n)" and a
 * voucher number when the request carried one -- never the body, so no amount
 * ever leaves through a report. The overlay in WhyFailedHost offers the
 * "Why did this fail?" button for [FRESH_MS] after a refusal.
 */
data class Refusal(
    val message: String,
    val detail: String,
    val voucherRef: String,
    val at: Long,
)

object RefusalContext {
    const val FRESH_MS = 30_000L

    private val _latest = MutableStateFlow<Refusal?>(null)
    val latest: StateFlow<Refusal?> = _latest.asStateFlow()

    fun note(refusal: Refusal) {
        _latest.value = refusal
    }

    fun clear() {
        _latest.value = null
    }

    /** The refusal still worth explaining, or null once it is stale. */
    fun fresh(now: Long = System.currentTimeMillis()): Refusal? =
        _latest.value?.takeIf { now - it.at < FRESH_MS }

    internal val VOUCHER_KEYS =
        listOf("vr_no", "voucher_no", "voucher_number", "vr_number", "vrNo", "voucherNo", "voucher")

    /** A voucher number out of a JSON request body, or "". */
    internal fun voucherIn(json: String?): String {
        if (json.isNullOrBlank()) return ""
        val obj = runCatching { JsonParser.parseString(json) }.getOrNull()
            ?.takeIf { it.isJsonObject }?.asJsonObject ?: return ""
        for (key in VOUCHER_KEYS) {
            val v = obj.get(key)?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()
            if (v.isNotEmpty()) return v.take(40)
        }
        return ""
    }
}

/**
 * Notes every refusal that carries a sentence (success:false, or 4xx/5xx) for a
 * signed-in call. Never alters the response: bodies are read through peekBody /
 * a copy, as SubscriptionBlockInterceptor does.
 */
class RefusalInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)

        runCatching {
            // Signed-in calls only; a lapsed session and the other app-wide
            // gates (subscription, business form) have their own screens.
            if (request.header("Authorization") == null) return@runCatching
            val code = response.code
            if (code == 401) return@runCatching
            val path = request.url.encodedPath.removePrefix("/").removePrefix("api/")
            if (path.startsWith("support/")) return@runCatching
            // "Why did this fail?" asks the server as staff; a customer cannot.
            if (CustomerPortalApi.owns(path)) return@runCatching

            val raw = response.peekBody(PEEK_LIMIT).string()
            val body = JsonParser.parseString(raw).takeIf { it.isJsonObject }?.asJsonObject
                ?: return@runCatching
            val refused = body.get("success")?.takeIf { it.isJsonPrimitive }?.asString == "false" || code >= 400
            val message = body.get("message")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
            if (!refused || message.isBlank()) return@runCatching
            val errorCode = body.getAsJsonObject("error")?.get("code")?.takeIf { it.isJsonPrimitive }?.asString
            if (errorCode == "10031" || errorCode == "10040") return@runCatching

            val sent = request.body?.takeIf { it.contentLength() in 1..PEEK_LIMIT }?.let { rb ->
                val buf = Buffer()
                rb.writeTo(buf)
                buf.readUtf8()
            }
            val voucher = RefusalContext.voucherIn(sent).ifEmpty {
                RefusalContext.VOUCHER_KEYS.firstNotNullOfOrNull { k -> request.url.queryParameter(k)?.trim()?.takeIf { it.isNotEmpty() } }
                    ?.take(40).orEmpty()
            }
            RefusalContext.note(
                Refusal(
                    message = WhyFailedCatalogue.normaliseMessage(message),
                    detail = "${request.method} /$path (HTTP $code)".take(250),
                    voucherRef = voucher,
                    at = System.currentTimeMillis(),
                ),
            )
        }
        return response
    }

    private companion object {
        const val PEEK_LIMIT = 65_536L
    }
}
