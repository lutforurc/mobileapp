package com.example.cashbookbd.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Stores the auth token in an AES-256 encrypted SharedPreferences file backed
 * by a key held in the Android Keystore, so the token is never persisted in
 * plaintext on disk.
 */
class TokenManager(context: Context, private val fileName: String = PREFS_FILE_NAME) {

    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context.applicationContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        EncryptedSharedPreferences.create(
            context.applicationContext,
            fileName,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    /**
     * Persists the token and records whether the user asked to stay signed in.
     * When [rememberMe] is false the token is dropped at the next cold start
     * (see [AuthRepository.enforceRememberMePolicy]), so the session doesn't survive an app
     * restart.
     */
    @Synchronized
    fun saveToken(token: String, rememberMe: Boolean) {
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putBoolean(KEY_REMEMBER_ME, rememberMe)
            // A new token is a new session: the settings cached for the last
            // one (possibly another user's permissions) must not survive it.
            .remove(KEY_SETTINGS_CACHE)
            .apply()
    }

    fun getToken(): String? = prefs.getString(KEY_TOKEN, null)

    fun isLoggedIn(): Boolean = !getToken().isNullOrBlank()

    /**
     * True when the last login opted to be remembered. Defaults to true so a
     * token stored before this flag existed keeps the user signed in.
     */
    fun isRememberMeEnabled(): Boolean = prefs.getBoolean(KEY_REMEMBER_ME, true)

    /**
     * Call once at process start: if the last login opted out of "Remember me",
     * discard the stored token so the user must sign in again.
     */
    /** Drops the token AND the settings cached for it (same file, one edit). */
    @Synchronized
    fun clear() {
        prefs.edit().clear().apply()
    }

    /**
     * The last successful get-settings answer for the CURRENT token, as JSON,
     * so a cold start can draw from it while the fresh copy loads. It lives in
     * this file on purpose: whatever drops or replaces the token ([clear],
     * [saveToken], the remember-me policy) drops it in the same edit, so it can
     * never outlive its session or be read by the next one. No credential is
     * ever written here.
     *
     * Ignored unless [forToken] — the token the request went out with — is
     * still the stored one: an answer that arrives after a logout or a new
     * sign-in belongs to nobody.
     */
    @Synchronized
    fun saveSettingsCache(json: String, forToken: String?) {
        if (forToken.isNullOrBlank() || getToken() != forToken) return
        prefs.edit().putString(KEY_SETTINGS_CACHE, json).apply()
    }

    fun getSettingsCache(): String? = prefs.getString(KEY_SETTINGS_CACHE, null)

    @Synchronized
    fun clearSettingsCache() {
        prefs.edit().remove(KEY_SETTINGS_CACHE).apply()
    }

    companion object {
        private const val PREFS_FILE_NAME = "cashbook_secure_prefs"

        /** The customer portal's token, never mixed with the staff one. Kept out of backups like it (res/xml). */
        const val CUSTOMER_FILE_NAME = "cashbook_customer_secure_prefs"
        const val EMPLOYEE_FILE_NAME = "cashbook_employee_secure_prefs"
        private const val KEY_TOKEN = "auth_token"
        private const val KEY_REMEMBER_ME = "remember_me"
        private const val KEY_SETTINGS_CACHE = "settings_cache"
    }
}
