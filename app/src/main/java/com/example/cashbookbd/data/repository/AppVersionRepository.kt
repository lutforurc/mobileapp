package com.example.cashbookbd.data.repository

import android.content.Context
import com.example.cashbookbd.BuildConfig
import com.example.cashbookbd.core.ServerConfig
import com.example.cashbookbd.data.remote.ApiService
import com.example.cashbookbd.data.remote.dto.AppVersionCheckRequest
import com.example.cashbookbd.data.remote.dto.AppVersionInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** What the version check tells the UI to show. */
sealed interface UpdatePrompt {
    data object None : UpdatePrompt
    data class Optional(val info: AppVersionInfo) : UpdatePrompt
    data class Mandatory(val info: AppVersionInfo) : UpdatePrompt
}

/**
 * The server's answer → the UI state. [laterCode] is the latest_version_code the
 * user already answered "Later" to; a mandatory update ignores it.
 */
fun decideUpdatePrompt(info: AppVersionInfo?, installedCode: Int, laterCode: Int): UpdatePrompt {
    val latest = info?.latestVersionCode ?: return UpdatePrompt.None
    if (info.updateAvailable != true || installedCode >= latest) return UpdatePrompt.None
    if (info.updateType == "mandatory") return UpdatePrompt.Mandatory(info)
    return if (laterCode >= latest) UpdatePrompt.None else UpdatePrompt.Optional(info)
}

/**
 * First check of the process always runs; then on a resume at least 15 minutes
 * after the last answer (a day was too long: a version made mandatory on the
 * web went unseen by an app left open), or every time while one is pending.
 */
fun isCheckDue(now: Long, lastCheckAt: Long, mandatoryPending: Boolean): Boolean =
    mandatoryPending || lastCheckAt == 0L || now - lastCheckAt >= 15 * 60 * 1000L

/**
 * Public `POST app-version/check`, on my.cashbookbd.com whatever server the user is on. Any failure — no network, slow server, non-200,
 * odd body — returns null and the app simply carries on.
 */
class AppVersionRepository(private val api: ApiService, context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("cashbookbd.app_version", Context.MODE_PRIVATE)

    /** The latest_version_code the user said "Later" to (0 = never). */
    var laterCode: Int
        get() = prefs.getInt("later_code", 0)
        set(value) = prefs.edit().putInt("later_code", value).apply()

    suspend fun check(): AppVersionInfo? = withContext(Dispatchers.IO) {
        try {
            // 15s: a cold start (new DNS + TLS while the app loads) took over 5s and lost the check.
            withTimeoutOrNull(15_000) {
                val response = api.checkAppVersion(
                    ServerConfig.VERSION_CHECK_URL,
                    "1",
                    AppVersionCheckRequest("android", BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME),
                )
                response.body()?.takeIf { response.isSuccessful && it.success }?.data?.data
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }
}
