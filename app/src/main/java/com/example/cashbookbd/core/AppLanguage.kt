package com.example.cashbookbd.core

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import java.util.Locale

/**
 * The languages the app's own UI is written in. The app opens in English
 * until the server says otherwise; [SYSTEM] (the phone's own language) is no
 * longer chosen by anything.
 *
 * The tag is the resource qualifier: `values-bn/strings.xml` answers [BANGLA].
 */
enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    ENGLISH("en"),
    BANGLA("bn");

    companion object {
        /**
         * A language CODE the server resolved ("bn", "en", …) — not the web's
         * `users.lang` choice, which is `en`/`local` and is resolved against the
         * company's local language before it reaches here.
         *
         * Only English and Bangla ship today. Anything else -- including no
         * answer yet (a fresh install before the first sign-in) -- is English,
         * the app's default language, whatever the phone is set to.
         */
        fun fromServerCode(code: String?): AppLanguage {
            val value = code?.trim()?.lowercase().orEmpty()
            return when {
                value.startsWith("bn") -> BANGLA
                else -> ENGLISH
            }
        }
    }
}

/** Where the language is remembered, between launches. */
object LanguagePreference {
    private const val PREFS = "cashbookbd.language"

    /** The code the UI is built with. */
    private const val KEY_SERVER = "server_language"

    /**
     * The last server payload that was acted on. Kept apart from [KEY_SERVER]
     * so an in-app choice is not undone when the recreated activity sees the
     * singleton session still holding the previous payload.
     */
    private const val KEY_LAST_SERVER = "last_server_language"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /**
     * The language the UI should draw in. The server's resolved code is the
     * source of truth — the same rule the web follows — so Settings → Language
     * reaches the app. Blank means no session has reported one yet: English.
     */
    fun get(context: Context): AppLanguage =
        AppLanguage.fromServerCode(prefs(context).getString(KEY_SERVER, "").orEmpty())

    fun setServer(context: Context, code: String) {
        prefs(context).edit().putString(KEY_SERVER, code).apply()
    }

    /** The last payload acted on, or "" when none has been. */
    fun lastServer(context: Context): String =
        prefs(context).getString(KEY_LAST_SERVER, "").orEmpty()

    fun setLastServer(context: Context, code: String) {
        prefs(context).edit().putString(KEY_LAST_SERVER, code).apply()
    }
}

/**
 * Wraps [this] with the user's language applied to its configuration, so
 * `stringResource` resolves from `values-bn/` when Bangla is chosen.
 *
 * Applied from an activity's `attachBaseContext`, which is the one place that
 * reaches every composable, dialog and system string the activity draws. Under
 * [AppLanguage.SYSTEM] the context is returned untouched and the phone's own
 * language decides.
 */
fun Context.withAppLanguage(): Context {
    val language = LanguagePreference.get(this)
    if (language == AppLanguage.SYSTEM) return this

    val locale = Locale.forLanguageTag(language.tag)
    val configuration = Configuration(resources.configuration)
    configuration.setLocale(locale)
    configuration.setLayoutDirection(locale)
    // Deliberately NOT Locale.setDefault: that would also switch number and date
    // formatting (a Bangla default renders Bengali digits), and this app reads
    // and prints amounts with Locale.US on purpose. Only the resources move.
    return createConfigurationContext(configuration)
}

/**
 * Applies the language the server resolved for this user — the same rule the web
 * uses: `users.lang` (or the branch's `ui_language`) says whether to use the
 * company's local language; otherwise English.
 *
 * When the code differs from the one on screen, the activity is recreated so
 * every screen (and Android's own dialogs) redraws from the new resources.
 * A failed save or a stale payload therefore simply reverts, because the server
 * is always the authority.
 */
fun syncServerLanguage(context: Context, code: String?) {
    val value = code?.trim().orEmpty()
    if (value.isEmpty()) return
    // A recreation re-runs this with the singleton session still holding the
    // previous payload; ignore it instead of undoing an in-app choice.
    if (value == LanguagePreference.lastServer(context)) return

    LanguagePreference.setLastServer(context, value)
    LanguagePreference.setServer(context, value)

    val target = AppLanguage.fromServerCode(value)
    if (target == AppLanguage.SYSTEM) return
    LocalDigits.setBangla(target == AppLanguage.BANGLA)

    val current = context.resources.configuration.locales.get(0).language
    if (target.tag != current) context.findActivity()?.recreate()
}

/**
 * Applies a language chosen with the in-app switch at once, then the caller
 * saves the same choice to the server (`POST user/language`). The switch is an
 * optimistic write of the server's own value, not a separate override, so the
 * web and the app cannot drift apart.
 */
fun applyLanguageChoice(context: Context, language: AppLanguage) {
    if (language == AppLanguage.SYSTEM) return
    LanguagePreference.setServer(context, language.tag)
    LocalDigits.setBangla(language == AppLanguage.BANGLA)
    val current = context.resources.configuration.locales.get(0).language
    if (language.tag != current) context.findActivity()?.recreate()
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
