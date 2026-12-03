package com.example.cashbookbd.core

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Normal Menu (false, the default -- owner, 2026-12-03) or Modern Menu (true), chosen in the
 * account menu. It is stored on this phone only; the web has no such setting.
 * It is a StateFlow so that pages already open redraw as soon as it changes.
 */
object MenuStylePref {
    private const val FILE = "menu_style"
    private const val KEY = "modern"
    private var state: MutableStateFlow<Boolean>? = null

    private fun flow(context: Context): MutableStateFlow<Boolean> =
        state ?: MutableStateFlow(
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY, false),
        ).also { state = it }

    fun modern(context: Context): StateFlow<Boolean> = flow(context)

    fun set(context: Context, modern: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY, modern).apply()
        flow(context).value = modern
    }
}
