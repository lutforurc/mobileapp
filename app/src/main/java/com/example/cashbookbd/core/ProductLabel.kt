package com.example.cashbookbd.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/**
 * The one wording for a product in a search box: "CODE - NAME" when the
 * product has a code, the bare name when it does not.
 *
 * Several products may share a name and differ only by code, so the code has to
 * be visible before one is picked. Every product search in the app goes through
 * here — the invoice and tiles forms, production, reports, requisitions, stock
 * slips, transfers and the hotel amenity screens — so the same product reads the
 * same way wherever it is found.
 */
object ProductLabel {
    /**
     * True while the signed-in branch is a Tiles and Sanitary shop. There a
     * product is told apart by its code, so wherever a product is SHOWN (a
     * report row, an invoice line, a dashboard list) it reads "CODE - NAME"
     * (owner, 2026-12-07). Set by the session with the branch's settings.
     */
    val codeFirst: Boolean get() = settingsSayTiles || branchSaysTiles

    /*
     * The trade is told by two calls, and either may be the one that knows:
     * get-settings (the session sets this) and user/current-branch (its cache
     * sets that). Compose state, so a list already on screen redraws with the
     * codes when the answer lands.
     */
    var settingsSayTiles: Boolean by androidx.compose.runtime.mutableStateOf(false)
    var branchSaysTiles: Boolean by androidx.compose.runtime.mutableStateOf(false)

    /**
     * A product as a row, a line or a list shows it: "CODE - NAME" on a Tiles
     * and Sanitary branch, the bare name everywhere else. A product with no
     * code reads as its name alone. Search boxes use [of] on every branch.
     */
    fun shown(code: String?, name: String?): String =
        if (codeFirst) of(code, name) else name.orEmpty().trim()

    fun of(code: String?, name: String?): String {
        val bareName = name.orEmpty().trim()
        val bareCode = code.orEmpty().trim()
        return when {
            bareCode.isBlank() -> bareName
            bareName.isBlank() -> bareCode
            else -> "$bareCode - $bareName"
        }
    }
}
