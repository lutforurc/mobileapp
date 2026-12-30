package com.example.cashbookbd.data.remote

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.QueryMap
import retrofit2.http.Url

/**
 * The customer portal (`customer/…`, the web's /customer pages). Every call
 * names its own token: a customer is not a staff user, and AuthInterceptor
 * leaves a request that already carries an Authorization header alone, so the
 * two sessions can never borrow each other's token.
 */
interface CustomerPortalApi {

    /** [url] is the full address: the company typed on the form, which is not the app's server until this succeeds. */
    @POST
    suspend fun login(
        @Url url: String,
        @Header(NetworkModule.PINNED_SERVER_HEADER) pinned: String,
        @Body body: Map<String, String>,
    ): Response<JsonElement>

    @GET
    suspend fun get(
        @Url path: String,
        @Header("Authorization") bearer: String,
        @QueryMap params: Map<String, String>,
    ): Response<JsonElement>

    @POST
    suspend fun post(
        @Url url: String,
        @Header("Authorization") bearer: String,
        @Header(NetworkModule.PINNED_SERVER_HEADER) pinned: String?,
        @Body body: JsonObject,
    ): Response<JsonElement>

    companion object {
        const val LOGIN = "customer/login"
        const val ME = "customer/me"
        const val SUMMARY = "customer/summary"
        const val STATEMENT = "customer/statement"
        const val VOUCHER = "customer/voucher/"
        const val CHANGE_PASSWORD = "customer/change-password"
        const val LOGOUT = "customer/logout"

        /** True for the portal's own paths (staff screens also live under `customer/`). */
        fun owns(path: String): Boolean =
            path in setOf(LOGIN, ME, SUMMARY, STATEMENT, CHANGE_PASSWORD, LOGOUT) || path.startsWith(VOUCHER) ||
                // The employee app's own session, likewise not a staff one.
                path.startsWith("employee-portal/")
    }
}
