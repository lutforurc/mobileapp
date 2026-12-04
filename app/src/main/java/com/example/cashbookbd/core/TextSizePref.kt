package com.example.cashbookbd.core

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The app's text size on this phone, as a share of the normal size (1.0 =
 * [DEFAULT], the size the app always had). Chosen in the account menu; each
 * phone keeps its own, unlike the web's per-branch font size (owner,
 * 2026-12-04). It multiplies the phone's own Font size setting.
 */
object TextSizePref {
    const val DEFAULT = 1.0f
    const val MIN = 0.8f
    const val MAX = 1.5f

    private const val FILE = "text_size"
    private const val KEY = "scale"
    private var state: MutableStateFlow<Float>? = null

    private fun flow(context: Context): MutableStateFlow<Float> =
        state ?: MutableStateFlow(
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getFloat(KEY, DEFAULT).coerceIn(MIN, MAX),
        ).also { state = it }

    fun scale(context: Context): StateFlow<Float> = flow(context)

    fun set(context: Context, scale: Float) {
        val value = scale.coerceIn(MIN, MAX)
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putFloat(KEY, value).apply()
        flow(context).value = value
    }
}
