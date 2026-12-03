package com.example.cashbookbd.core

import android.content.Context
import org.json.JSONObject

/**
 * The web client's English → Bangla label table, shipped as an asset so the
 * mobile app translates the same fixed words the web does.
 *
 * The mobile screens declare most of their labels as English literals in code
 * (`"Sales"`, `"Purchase Return"`, `"Cost of goods"`), so there is no resource
 * to switch. Rather than hand-adding a map for every one, this loads the table
 * the web already maintains (its `menuLabel` + `tabLabel` + `uiLabel` +
 * `reportLabel`) and [NavigationLabels] consults it at draw time.
 *
 * Only exact matches are translated, so user-entered data — a customer called
 * "Sales", a product code — is never touched.
 */
object UiDictionary {

    @Volatile
    private var exact: Map<String, String>? = null

    @Volatile
    private var lower: Map<String, String>? = null

    /** Set by [preload]; lets a lookup that arrives first do the load itself. */
    @Volatile
    private var pending: Context? = null

    /** True once the table is in memory. */
    val isLoaded: Boolean get() = exact != null

    /**
     * Starts reading the table on a background thread and returns at once, so
     * the 200 KB parse overlaps the rest of start-up instead of holding the main
     * thread. The first Bangla lookup waits for it (or does it), so no screen
     * flashes English; an English screen never waits.
     */
    fun preload(context: Context) {
        if (exact != null) return
        val app = context.applicationContext
        pending = app
        Thread({ load(app) }, "ui-dictionary").start()
    }

    /** Reads the table now, on the calling thread. Safe from any thread, and to call again. */
    @Synchronized
    fun load(context: Context) {
        if (exact != null) return
        runCatching {
            val text = context.assets.open("i18n_bn.json").bufferedReader().use { it.readText() }
            val json = JSONObject(text)
            val byExact = HashMap<String, String>(json.length() * 2)
            val byLower = HashMap<String, String>(json.length() * 2)
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = json.optString(key)
                if (value.isNotBlank()) {
                    byExact[key] = value
                    byLower[key.lowercase()] = value
                }
            }
            // `exact` last: readers take it as the sign that both are there.
            lower = byLower
            exact = byExact
        }
        // One attempt only, as before: a broken asset must not be re-read per lookup.
        pending = null
    }

    fun of(text: String): String? {
        val byExact = exact ?: run {
            pending?.let { load(it) }
            exact
        } ?: return null
        byExact[text]?.let { return it }
        return lower?.get(text.lowercase())
    }
}
