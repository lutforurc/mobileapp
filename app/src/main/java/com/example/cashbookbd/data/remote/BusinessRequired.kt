package com.example.cashbookbd.data.remote

import com.google.gson.JsonParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Interceptor
import okhttp3.Response

/**
 * "This account is signed in but has no company yet" -- the server then refuses
 * every call but me / logout / devices / onboarding with 409 + error.code 10040.
 * Read once at the top of the UI (BusinessRequiredGate), which shows the
 * business form in place of the whole app. Same shape as [SubscriptionBlockSignal].
 *
 * Raised by login when the answer says `needs_business`, and by
 * [BusinessRequiredInterceptor] on the first 10040 (app start, registration, or
 * anything else). In memory only: a cold start finds out again from the
 * get-settings call. Cleared on logout and once the business exists.
 */
object BusinessRequiredSignal {

    private val _required = MutableStateFlow(false)

    val required: StateFlow<Boolean> = _required.asStateFlow()

    fun raise() {
        _required.value = true
    }

    fun clear() {
        _required.value = false
    }
}

/**
 * Raises [BusinessRequiredSignal] on a 409 whose body carries error.code 10040.
 *
 * ⚠️ Like SubscriptionBlockInterceptor it never alters the response (peekBody
 * copies, it does not consume) and ignores calls that carried no token. A
 * refusal for a token that is no longer the phone's (the user logged out while
 * the call was in flight) is ignored too, or the form would cover the login screen.
 */
class BusinessRequiredInterceptor(
    private val tokenProvider: () -> String?,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())

        if (response.code != HTTP_CONFLICT) return response
        val sent = chain.request().header("Authorization") ?: return response
        if (sent != "Bearer ${tokenProvider()}") return response

        runCatching {
            val raw = response.peekBody(PEEK_LIMIT).string()
            if (!raw.contains(ERROR_CODE.toString())) return@runCatching
            val code = JsonParser.parseString(raw).takeIf { it.isJsonObject }?.asJsonObject
                ?.get("error")?.takeIf { it.isJsonObject }?.asJsonObject
                ?.get("code")?.takeUnless { it.isJsonNull }?.asInt
            if (code == ERROR_CODE) BusinessRequiredSignal.raise()
        }

        return response
    }

    private companion object {
        const val HTTP_CONFLICT = 409

        /** Kept in step with the server's EnsureBusiness (key BUSINESS_REQUIRED). */
        const val ERROR_CODE = 10040

        const val PEEK_LIMIT = 4096L
    }
}
