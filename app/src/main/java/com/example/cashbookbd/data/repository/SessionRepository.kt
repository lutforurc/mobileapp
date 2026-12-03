package com.example.cashbookbd.data.repository

import com.example.cashbookbd.BuildConfig
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.local.TokenManager
import com.example.cashbookbd.session.Permission
import com.example.cashbookbd.session.SessionManager
import com.example.cashbookbd.session.Settings
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.withContext

/**
 * Coordinates loading the authenticated user's settings into the shared
 * [SessionManager]. Call [refresh] right after login and again during boot when
 * a stored token exists, so the app always has an up-to-date permission set
 * before gating menus and screens.
 *
 * Cold start is cached-first: every successful [refresh] also stores the
 * settings beside the token ([TokenManager.saveSettingsCache]) and
 * [restoreCached] puts that copy back in memory at launch, so the app can open
 * before the network answers. The cache is a convenience, never an authority:
 * the server still checks every call, and the boot refresh replaces it.
 */
class SessionRepository(
    private val settingsRepository: SettingsRepository,
    private val sessionManager: SessionManager,
    private val tokenManager: TokenManager,
) {

    private val gson = Gson()

    companion object {
        const val UNCONFIRMED_DATE_MESSAGE =
            "Could not confirm the branch's transaction date. Check your connection and try again."
    }

    /**
     * Loads the settings cached for the stored token into the [SessionManager].
     * True when the session now has settings (cached, or already in memory).
     *
     * False — and nothing is loaded — without a token, without a cache, or when
     * the cache was written by another build of the app (the [Settings] shape
     * may have changed) or cannot be read; the caller then waits on [refresh]
     * exactly as before the cache existed.
     */
    fun restoreCached(): Boolean {
        if (sessionManager.state.value.settings != null) return true
        if (!tokenManager.isLoggedIn()) return false
        val settings = runCatching {
            gson.fromJson(tokenManager.getSettingsCache(), CachedSettings::class.java)
                ?.takeIf { it.appVersion == BuildConfig.VERSION_CODE }
                ?.settings
                // Gson does not honour Kotlin's non-null types; refuse a copy
                // whose permission list did not come back whole.
                ?.takeIf { cached ->
                    @Suppress("USELESS_CAST")
                    (cached.permissions as List<Permission?>?)
                        ?.all { it?.name != null } == true
                }
        }.getOrNull()
        if (settings == null) {
            tokenManager.clearSettingsCache()
            return false
        }
        sessionManager.setSettings(settings, fromCache = true)
        return true
    }

    /** The branch's transaction date (dd/MM/yyyy) as the session has it now. */
    val transactionDate: String?
        get() = sessionManager.state.value.settings?.transactionDate

    /** [transactionDate] now, and again each time a refresh changes it. */
    val transactionDates: Flow<String> =
        sessionManager.state.mapNotNull { it.settings?.transactionDate }.distinctUntilChanged()

    /**
     * True once the settings in memory are the server's own. While they are
     * still the cached copy this asks the server now, and is true only if it
     * answered — so a caller that must not act on a stale value (see
     * [com.example.cashbookbd.session.SeededDate]) is held back offline too.
     */
    suspend fun confirmFresh(): Boolean =
        !sessionManager.state.value.isFromCache || refresh() is Resource.Success

    /**
     * Fetches settings and populates the [SessionManager]. Returns
     * [Resource.Success] with `Unit` on success; on failure the manager keeps
     * what it had and the caller receives the underlying [Resource.Error]
     * (whose `isUnauthorized` flag signals an expired token).
     *
     * The cached copy follows the server's word: rewritten on success, dropped
     * on any failure the server actually answered with (401, 403, 5xx, a
     * refusal), kept only when no answer came at all (`isAmbiguous`).
     */
    suspend fun refresh(): Resource<Unit> {
        val token = tokenManager.getToken()
        sessionManager.setLoading(true)
        val result = settingsRepository.getSettings()
        // Signed out, or signed in as someone else, while the call was in
        // flight: the answer belongs to a session that is gone. Applying it
        // would hand the last user's permissions to the next one. Reported as
        // "no answer" so no caller acts on it (never as a 401 — that would log
        // the NEW session out).
        if (tokenManager.getToken() != token) {
            sessionManager.setLoading(false)
            return Resource.Error("The session changed. Please try again.", isAmbiguous = true)
        }
        return when (result) {
            is Resource.Success -> {
                sessionManager.setSettings(result.data)
                withContext(Dispatchers.IO) {
                    // Best effort: a keystore hiccup must not fail the refresh.
                    runCatching {
                        tokenManager.saveSettingsCache(
                            gson.toJson(CachedSettings(BuildConfig.VERSION_CODE, result.data)),
                            forToken = token,
                        )
                    }
                }
                Resource.Success(Unit)
            }
            is Resource.Error -> {
                sessionManager.setLoading(false)
                if (!result.isAmbiguous) runCatching { tokenManager.clearSettingsCache() }
                result
            }
            Resource.Loading -> {
                sessionManager.setLoading(false)
                Resource.Loading
            }
        }
    }
}

/** What is stored: the settings, stamped with the build that wrote them. */
private class CachedSettings(
    val appVersion: Int,
    val settings: Settings,
)
