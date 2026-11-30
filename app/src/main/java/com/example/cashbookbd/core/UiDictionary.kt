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

    /** Called once, before the first frame. Safe to call again. */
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
            exact = byExact
            lower = byLower
        }
    }

    fun of(text: String): String? {
        val byExact = exact ?: return null
        byExact[text]?.let { return it }
        return lower?.get(text.lowercase())
    }
}
