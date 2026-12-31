package com.example.cashbookbd.data.remote

import com.example.cashbookbd.BuildConfig
import com.example.cashbookbd.data.remote.dto.PermissionDto
import com.example.cashbookbd.data.remote.dto.PermissionDtoDeserializer
import com.google.gson.GsonBuilder
import com.example.cashbookbd.core.ServerConfig
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.net.InetAddress
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * Builds the singleton Retrofit/OkHttp stack.
 *
 * The base URL comes from [BuildConfig.BASE_URL] (see app/build.gradle.kts),
 * so the emulator, a physical device and production can each point at a
 * different host without code changes.
 */
object NetworkModule {

    /** Host extracted from [BuildConfig.BASE_URL], e.g. "cashbook_api.test". */
    private val BASE_HOST: String = URI(BuildConfig.BASE_URL).host.orEmpty()

    /** IP to resolve [BASE_HOST] to for local dev (empty => use real DNS). */
    private val LOCAL_HOST_IP: String = BuildConfig.LOCAL_HOST_IP

    private const val TIMEOUT_SECONDS = 30L

    /**
     * Builds the shared Retrofit stack. [tokenProvider] is invoked on every
     * request to fetch the current auth token, so a single instance keeps
     * working across login/logout without rebuilding the stack. Create each
     * service interface (e.g. [ApiService], [LedgerApiService]) from the returned
     * Retrofit so they share one OkHttp client.
     */
    fun retrofit(
        tokenProvider: () -> String?,
        deviceIdProvider: () -> String,
        deviceNameProvider: () -> String,
    ): Retrofit {
        val gson = GsonBuilder()
            .registerTypeAdapterFactory(PhpEmptyArrayAsMapFactory())
            // Permissions arrive as either strings or {id,name,group_name} objects.
            .registerTypeAdapter(PermissionDto::class.java, PermissionDtoDeserializer())
            .create()

        return Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .client(buildOkHttpClient(tokenProvider, deviceIdProvider, deviceNameProvider))
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    private fun buildOkHttpClient(
        tokenProvider: () -> String?,
        deviceIdProvider: () -> String,
        deviceNameProvider: () -> String,
    ): OkHttpClient {
        // Never put a bearer token or a password into logcat: debug logs end up
        // in bug reports. Lines carrying a "password" field are dropped whole.
        val logging = HttpLoggingInterceptor { msg ->
            if (!msg.contains("password", ignoreCase = true)) HttpLoggingInterceptor.Logger.DEFAULT.log(msg)
        }.apply {
            redactHeader("Authorization")
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BODY
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }

        return OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            // The receive action (POST accounts/payment/specific-item) is NOT
            // idempotent — OkHttp must never silently re-send a request whose
            // response was lost, or cash gets debited twice. Disabled globally;
            // GETs recover via the app's explicit refresh instead.
            .retryOnConnectionFailure(false)
            .dns(VhostDns(LOCAL_HOST_IP))
            .addInterceptor(ServerRewriteInterceptor)
            .addInterceptor(AcceptJsonInterceptor)
            .addInterceptor(DeviceHeadersInterceptor(deviceIdProvider, deviceNameProvider))
            .addInterceptor(AuthInterceptor(tokenProvider))
            // After AuthInterceptor, so it sees the response to an authenticated
            // request: the subscription refusal only ever comes back to a call
            // that carried a token.
            .addInterceptor(SubscriptionBlockInterceptor())
            // 409/10040: signed in, no company yet -- the business form takes over.
            .addInterceptor(BusinessRequiredInterceptor(tokenProvider))
            // Remembers the server's refusal sentence for the "Why did this fail?" button.
            .addInterceptor(RefusalInterceptor())
            .addInterceptor(logging)
            .build()
    }

    /**
     * Marks a request whose full URL was chosen on purpose and must not be
     * moved -- logout revoking a token on the server that issued it, after the
     * user may already have switched to another one. Stripped before sending.
     */
    const val PINNED_SERVER_HEADER = "X-Cashbook-Pinned-Server"

    /**
     * Retrofit's baseUrl is fixed at build time; this sends each request bound
     * for the default host to [ServerConfig.currentBaseUrl] instead (path and
     * query kept). Runs before AuthInterceptor, so the token always goes to the
     * server the user is signed in to. A request carrying
     * [PINNED_SERVER_HEADER] goes exactly where it was addressed.
     */
    private object ServerRewriteInterceptor : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val req = chain.request()
            if (req.header(PINNED_SERVER_HEADER) != null) {
                return chain.proceed(req.newBuilder().removeHeader(PINNED_SERVER_HEADER).build())
            }
            val target = ServerConfig.currentBaseUrl.toHttpUrlOrNull()
            if (target == null || !req.url.host.equals(BASE_HOST, ignoreCase = true)) {
                return chain.proceed(req)
            }
            val url = req.url.newBuilder()
                .scheme(target.scheme).host(target.host).port(target.port).build()
            return chain.proceed(req.newBuilder().url(url).build())
        }
    }

    /** Always ask the API for JSON. */
    private object AcceptJsonInterceptor : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request().newBuilder()
                .header("Accept", "application/json")
                // The server answers in the screen's language, as the web asks it to (api f26033bf).
                .header("Accept-Language", if (com.example.cashbookbd.core.LocalDigits.isBangla) "bn" else "en")
                .build()
            return chain.proceed(request)
        }
    }

    /**
     * Identifies this install to the API's per-plan device limit.
     *
     * Must be on every request, not just login: the server stamps the slot at
     * login, but the id is also what lets a re-login reuse this phone's slot
     * instead of consuming another one. The name is sent because a native
     * client has no user agent the server can parse — without it the device
     * shows up as "Unknown device" in My Devices.
     */
    private class DeviceHeadersInterceptor(
        private val deviceIdProvider: () -> String,
        private val deviceNameProvider: () -> String,
    ) : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request().newBuilder()
                .header("X-Device-Id", deviceIdProvider())
                .header("X-Device-Name", asciiHeaderValue(deviceNameProvider()))
                .build()
            return chain.proceed(request)
        }

        /**
         * OkHttp rejects any header value char outside 0x20..0x7e with an
         * IllegalArgumentException that crashes the request, so a device name
         * carrying a "·" separator or a non-Latin brand name would take down
         * every call. Drop those chars and collapse the resulting gaps so the
         * device still gets a clean, readable name in My Devices.
         */
        private fun asciiHeaderValue(raw: String): String =
            raw.map { if (it.code in 0x20..0x7e) it else ' ' }
                .joinToString("")
                .replace(Regex("\\s+"), " ")
                .trim()
    }

    /**
     * Resolves the Valet/Herd `.test` vhost (which has no public DNS entry) to a
     * fixed local IP so the emulator/device can reach it. Every other hostname
     * falls through to the system resolver. When [overrideIp] is blank, this is a
     * no-op and normal DNS applies (production).
     */
    private class VhostDns(private val overrideIp: String) : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            // Any `.test` host, not only the build's own: the server may have been
            // changed to the local one at runtime, and a real domain is never hijacked.
            if (overrideIp.isNotBlank() && hostname.endsWith(".test", ignoreCase = true)) {
                // Keep the original hostname for the Host header, but connect to overrideIp.
                return listOf(InetAddress.getByName(overrideIp))
            }
            return Dns.SYSTEM.lookup(hostname)
        }
    }
}
