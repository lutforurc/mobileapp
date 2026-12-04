package com.example.cashbookbd.data.remote

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Attaches `Authorization: Bearer <token>` to every outgoing request when a
 * token is available. The token is read lazily from [tokenProvider] on each call
 * so it always reflects the latest stored value (e.g. right after login).
 *
 * Requests made before login (like `POST /login`) simply go out without the
 * header, which the backend ignores.
 */
class AuthInterceptor(
    private val tokenProvider: () -> String?,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        // A call that names its own token (logout revoking the previous one)
        // keeps it — never swap in whoever has signed in since.
        if (chain.request().header("Authorization") != null) return chain.proceed(chain.request())
        // The token is only for the server the user signed in to: the version
        // check goes to my.cashbookbd.com, which must never see a krf token.
        if (!chain.request().url.host.equals(com.example.cashbookbd.core.ServerConfig.host, ignoreCase = true)) {
            return chain.proceed(chain.request())
        }
        val token = tokenProvider()?.takeIf { it.isNotBlank() }
            ?: return chain.proceed(chain.request())

        val authorized = chain.request().newBuilder()
            .header("Authorization", "Bearer $token")
            .build()
        val response = chain.proceed(authorized)
        // The token this request carried was refused, and it is still the one
        // on the phone: the session is over, wherever the call came from. (A
        // token already replaced or cleared - e.g. by logout - is ignored.)
        if (response.code == 401 && tokenProvider() == token) SessionExpiredSignal.raise()
        return response
    }
}
