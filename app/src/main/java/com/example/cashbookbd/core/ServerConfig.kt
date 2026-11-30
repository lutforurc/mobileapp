package com.example.cashbookbd.core

import android.content.Context
import android.content.SharedPreferences
import com.example.cashbookbd.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * The server the app talks to. Defaults to [BuildConfig.BASE_URL]; the user
 * can override it at runtime (login screen → Change server). Every place that
 * needs the server reads [currentBaseUrl], never BuildConfig directly.
 */
object ServerConfig {
    private const val PREFS = "cashbookbd.server"
    private const val KEY_URL = "base_url"

    private var prefs: SharedPreferences? = null

    @Volatile
    var currentBaseUrl: String = BuildConfig.BASE_URL
        private set

    val isDefault: Boolean get() = currentBaseUrl == BuildConfig.BASE_URL

    /** "https://my.cashbookbd.com/api/" → "https://my.cashbookbd.com" (web/image origin). */
    val webOrigin: String get() = currentBaseUrl.trimEnd('/').removeSuffix("/api")

    val host: String get() = currentBaseUrl.toHttpUrlOrNull()?.host.orEmpty()

    /** Call once at process start, before any network use. */
    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        currentBaseUrl = p.getString(KEY_URL, null) ?: BuildConfig.BASE_URL
    }

    /** Saves an already-normalized URL. Returns true when the server actually changed. */
    fun set(url: String): Boolean {
        if (url == currentBaseUrl) return false
        currentBaseUrl = url
        prefs?.edit()?.apply {
            if (url == BuildConfig.BASE_URL) remove(KEY_URL) else putString(KEY_URL, url)
        }?.apply()
        return true
    }

    fun resetToDefault(): Boolean = set(BuildConfig.BASE_URL)

    /**
     * "aft" → https://aft.cashbookbd.com/api/; a full URL is trimmed, its host
     * lowercased and its path forced to /api/. Null when unusable. http is only
     * accepted in debug builds (local `cashbook_api.test`).
     */
    fun normalize(input: String): String? {
        val raw = input.trim()
        if (raw.isEmpty()) return null
        val withScheme = when {
            raw.contains("://") -> raw
            Regex("^[A-Za-z0-9-]+$").matches(raw) -> "https://${raw.lowercase()}.cashbookbd.com"
            else -> "https://$raw"
        }
        val url = withScheme.toHttpUrlOrNull() ?: return null
        if (url.scheme != "https" && !(BuildConfig.DEBUG && url.scheme == "http")) return null
        return HttpUrl.Builder()
            .scheme(url.scheme)
            .host(url.host.lowercase())
            .port(url.port)
            .encodedPath("/api/")
            .build()
            .toString()
    }

    /**
     * True when [baseUrl] answers like the Cashbook API: any HTTP status is fine
     * (GET on the POST-only login route gives 405), but it must be JSON —
     * an HTML page or a DNS/SSL/connection error means wrong server.
     */
    suspend fun isReachable(baseUrl: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val client = OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .build()
            val req = Request.Builder().url(baseUrl + "login")
                .header("Accept", "application/json").build()
            client.newCall(req).execute().use { resp ->
                resp.header("Content-Type").orEmpty().contains("json")
            }
        }.getOrDefault(false)
    }
}
