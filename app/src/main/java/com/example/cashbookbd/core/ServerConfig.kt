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
    private const val KEY_SIGNED_IN = "signed_in_once"

    private var prefs: SharedPreferences? = null

    @Volatile
    var currentBaseUrl: String = BuildConfig.BASE_URL
        private set

    val isDefault: Boolean get() = currentBaseUrl == BuildConfig.BASE_URL

    /** The central server, the only one where a company can be created. */
    val isCentral: Boolean get() = host.equals("my.$DOMAIN", ignoreCase = true)

    /** "https://my.cashbookbd.com/api/" → "https://my.cashbookbd.com" (web/image origin). */
    val webOrigin: String get() = currentBaseUrl.trimEnd('/').removeSuffix("/api")

    val host: String get() = currentBaseUrl.toHttpUrlOrNull()?.host.orEmpty()

    /** A staging server -- the API's own rule (DemoService: host contains "staging"). */
    val isStaging: Boolean get() = host.contains("staging", ignoreCase = true)

    /**
     * True once anybody has signed in on this phone. It then belongs to a
     * company, so the login screen stops offering "New Company" (owner,
     * 2026-12-04). Survives logout; only clearing the app's data resets it.
     */
    val hasSignedIn: Boolean get() = prefs?.getBoolean(KEY_SIGNED_IN, false) == true

    fun markSignedIn() {
        prefs?.edit()?.putBoolean(KEY_SIGNED_IN, true)?.apply()
    }

    private const val DOMAIN = "cashbookbd.com"

    /**
     * The app's version list lives on this one server only (owner's rule): every
     * company's app asks here, so optional/mandatory is set once, in one place.
     */
    const val VERSION_CHECK_URL = "https://my.$DOMAIN/api/app-version/check"

    /** A DNS label: lowercase letters, digits and '-', not at either end, at most 63. */
    private val CODE = Regex("^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?$")

    /** "https://krf.cashbookbd.com/api/" → "krf"; null for a host outside cashbookbd.com. */
    fun codeOf(address: String): String? {
        val withScheme = if (address.contains("://")) address else "https://$address"
        val host = withScheme.toHttpUrlOrNull()?.host?.lowercase() ?: return null
        val code = host.removeSuffix(".$DOMAIN")
        return if (code != host && CODE.matches(code)) code else null
    }

    /**
     * What the Change server field shows: the company code of the current
     * server, never an address (owner, 2026-12-04). A non-cashbookbd server
     * (only possible in debug, or saved by an older version of the app) has no
     * code, so the field starts empty; the dialog names the server under it.
     */
    val currentCode: String get() = codeOf(currentBaseUrl).orEmpty()

    /**
     * Keeps the field to a company code while it is typed: uppercase is
     * lowered, anything a code cannot hold is dropped, and a pasted
     * cashbookbd address shrinks to its code. A pasted http(s) address on any
     * other host is cleared in a release build -- squeezing it into letters
     * would only produce a code that points nowhere. A stray '.' typed after a
     * code is just dropped. Debug builds leave anything address-like alone,
     * so `http://cashbook_api.test` can still be typed.
     */
    fun cleanCode(input: String): String {
        val raw = input.trim()
        if (raw.contains('.') || raw.contains("://")) codeOf(raw)?.let { return it }
        if (BuildConfig.DEBUG && (raw.contains('.') || raw.contains(':') || raw.contains('/'))) return raw
        if (raw.contains("://")) return ""
        return raw.lowercase().filter { it in 'a'..'z' || it in '0'..'9' || it == '-' }.take(63)
    }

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

    /** The build's own server, which "Reset to default" returns to. */
    val defaultBaseUrl: String get() = BuildConfig.BASE_URL

    fun resetToDefault(): Boolean = set(BuildConfig.BASE_URL)

    /**
     * "aft" → https://aft.cashbookbd.com/api/. Null when unusable.
     *
     * ⚠️ A RELEASE BUILD ONLY EVER TALKS TO cashbookbd.com. The field used to
     * take any https address, which let somebody talk a user into pointing the
     * app at a look-alike server and typing their password into it. Now a code
     * -- or a pasted cashbookbd address, reduced to its code -- is all it takes.
     * Debug builds still accept a full URL (and http) for local
     * `cashbook_api.test`.
     */
    fun normalize(input: String): String? {
        val raw = input.trim()
        if (raw.isEmpty()) return null
        val lower = raw.lowercase()
        if (CODE.matches(lower)) return "https://$lower.$DOMAIN/api/"
        codeOf(raw)?.let { return "https://$it.$DOMAIN/api/" }
        if (!BuildConfig.DEBUG) return null
        val withScheme = if (raw.contains("://")) raw else "https://$raw"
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
