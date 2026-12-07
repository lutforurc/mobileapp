package com.example.cashbookbd.data.repository

import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.local.DashboardCache
import com.example.cashbookbd.data.local.TokenManager
import com.example.cashbookbd.data.remote.ApiService
import com.example.cashbookbd.data.remote.dto.GoogleLoginRequest
import com.example.cashbookbd.data.remote.dto.GoogleRefusalBody
import com.example.cashbookbd.data.remote.dto.LoginData
import com.example.cashbookbd.data.remote.dto.LoginDeviceLimitBody
import com.example.cashbookbd.data.remote.dto.LoginRequest
import com.example.cashbookbd.data.remote.dto.ReleaseDeviceRequest
import com.example.cashbookbd.data.remote.dto.RevokeDeviceResponse
import com.example.cashbookbd.session.SessionManager
import com.google.gson.Gson
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException

/** One active device shown on the login "device limit reached" panel. */
data class LoginDevice(
    val id: Long,
    val name: String,
    val ip: String?,
    val lastUsed: String?,
)

/** Login was blocked because the plan's device limit is full. */
data class DeviceLimitBlock(
    val message: String,
    val deviceLimit: Int?,
    val devices: List<LoginDevice>,
)

/** The outcome of a login attempt: success, blocked on the device limit, or a plain failure. */
sealed interface LoginResult {
    data class Success(val data: LoginData) : LoginResult
    data class Blocked(val block: DeviceLimitBlock) : LoginResult
    data class Failure(val message: String) : LoginResult

    /**
     * Google sign-in only: an account with this email exists but the email was
     * never confirmed, so its password is asked once (10047, carries [email]);
     * [error] is set when the password sent was wrong (10048).
     */
    data class PasswordRequired(val email: String?, val error: String?) : LoginResult
}

/**
 * Single source of truth for authentication. Talks to [ApiService], persists
 * the token via [TokenManager], and maps every outcome (including network and
 * server failures) to a [Resource] so the ViewModel never touches Retrofit types.
 */
class AuthRepository(
    private val api: ApiService,
    private val tokenManager: TokenManager,
    private val dashboardCache: DashboardCache,
    private val sessionManager: SessionManager,
    /** Drops per-user state kept on the phone (the menu arrangement) when the user changes. */
    private val clearUserState: () -> Unit = {},
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    private val revokeScope = CoroutineScope(SupervisorJob() + ioDispatcher)

    fun isLoggedIn(): Boolean = tokenManager.isLoggedIn()

    /**
     * Enforces the "Remember me" choice exactly once per process: if the last
     * login opted out, the stored token is dropped so a cold start returns to
     * the login screen. Guarded so it runs only at process start and never logs
     * out a user who signed in during this session (e.g. after a config change).
     */
    fun enforceRememberMePolicy() {
        if (policyApplied) return
        policyApplied = true
        // A full logout, not just dropping it here: the token is revoked on
        // the server too, so a copy of it stops working.
        if (tokenManager.isLoggedIn() && !tokenManager.isRememberMeEnabled()) logout()
    }

    fun logout() {
        val token = tokenManager.getToken()
        // A session from before the flag existed counts as a sign-in too.
        if (token != null) com.example.cashbookbd.core.ServerConfig.markSignedIn()
        tokenManager.clear()
        // Revoke the token on the server too, so a copied token stops working and
        // the plan's device slot is freed. Fire-and-forget: logging out on the
        // phone must never wait on (or fail with) the network.
        if (!token.isNullOrBlank()) {
            // The server is read NOW, before the launch: the request itself runs
            // later, after a Change server may already have switched it.
            val revokeAt = com.example.cashbookbd.core.ServerConfig.currentBaseUrl + "logout"
            revokeScope.launch { runCatching { api.logout(revokeAt, "Bearer $token", "1") } }
        }
        com.example.cashbookbd.data.remote.SessionExpiredSignal.clear()
        com.example.cashbookbd.navigation.ShellCounts.clear()
        // Don't let the next user (or the login screen) see the previous session's data.
        dashboardCache.clear(); com.example.cashbookbd.data.repository.ReportRepository.clearBranchCache()
        // Drop the previous user's permissions so nothing leaks across sessions.
        sessionManager.clear()
        // And the branch the last session read from: the tile/invoice screens
        // pick their form from it, so a stale one would choose the previous
        // company's form on the next sign-in.
        com.example.cashbookbd.ui.invoice.CurrentBranchCache.clear()
        // The next company to sign in on this phone has nothing to do with the
        // last one's bill -- without this, a lapsed tenant's block screen would
        // still be over the top of a paid-up tenant's session.
        com.example.cashbookbd.data.remote.SubscriptionBlockSignal.clear()
        // Nor with the last account's missing business (this is also what takes
        // the business form down when it is the one logging out).
        com.example.cashbookbd.data.remote.BusinessRequiredSignal.clear()
        clearUserState()
    }

    suspend fun login(
        identifier: String,
        password: String,
        rememberMe: Boolean,
    ): LoginResult = answer(rememberMe) { api.login(LoginRequest(login = identifier.trim(), password = password)) }

    /**
     * The staging demo businesses for the sign-in page; empty anywhere else.
     * Null when the server could not be asked (no network, a DNS blip, a 5xx):
     * that is not "no demos", and the caller asks again.
     */
    suspend fun demoCards(): List<com.example.cashbookbd.data.remote.dto.DemoCard>? = withContext(ioDispatcher) {
        runCatching {
            val response = api.demoCards()
            if (!response.isSuccessful) null
            else response.body()?.data.orEmpty().filter { it.key.isNotBlank() }
        }.getOrNull()
    }

    /** Signs in as a staging demo business; answers like [login]. */
    suspend fun demoLogin(key: String, rememberMe: Boolean): LoginResult =
        answer(rememberMe) { api.demoLogin(mapOf("demo" to key)) }

    private suspend fun answer(
        rememberMe: Boolean,
        call: suspend () -> retrofit2.Response<com.example.cashbookbd.data.remote.dto.LoginResponse>,
    ): LoginResult =
        withContext(ioDispatcher) {
            try {
                val response = call()

                if (!response.isSuccessful) {
                    // 403 with error.code 10010 means the plan's device limit is
                    // full; surface the active devices so the user can sign one out.
                    if (response.code() == HTTP_FORBIDDEN) {
                        parseDeviceLimit(response.errorBody()?.string())
                            ?.let { return@withContext LoginResult.Blocked(it) }
                    }
                    return@withContext LoginResult.Failure(
                        "Server error (${response.code()}). Please try again later."
                    )
                }

                val body = response.body()
                    ?: return@withContext LoginResult.Failure("Invalid response from server.")

                when {
                    // Backend signalled failure — surface error.message as required.
                    !body.success -> LoginResult.Failure(
                        body.error?.message ?: "Invalid username or password!"
                    )

                    // Success but no token means we can't authenticate future calls.
                    body.data?.token.isNullOrBlank() -> LoginResult.Failure(
                        "Invalid response from server."
                    )

                    else -> signedIn(body.data!!, rememberMe)
                }
            } catch (e: IOException) {
                // No connectivity, DNS failure, timeout, etc.
                LoginResult.Failure("No internet connection. Please check your network and try again.")
            } catch (e: HttpException) {
                LoginResult.Failure("Server error (${e.code()}). Please try again later.")
            } catch (e: Exception) {
                LoginResult.Failure("Something went wrong. Please try again.")
            }
        }

    /** What every successful sign-in does with the server's answer (password or Google). */
    private fun signedIn(data: LoginData, rememberMe: Boolean): LoginResult {
        tokenManager.saveToken(data.token!!, rememberMe)
        com.example.cashbookbd.core.ServerConfig.markSignedIn()
        // A sign-in without a logout before it (an expired token) must not
        // inherit the last account's hidden menus either.
        clearUserState()
        // Fresh session — drop any dashboard cached for a prior user.
        dashboardCache.clear(); com.example.cashbookbd.data.repository.ReportRepository.clearBranchCache()
        // ...and any branch cached for a prior user/company.
        com.example.cashbookbd.ui.invoice.CurrentBranchCache.clear()
        // And any subscription block left over from the last one.
        // A renewed company signing back in must not meet the
        // screen its lapse put up an hour ago.
        com.example.cashbookbd.data.remote.SubscriptionBlockSignal.clear()
        // An account with no company yet sees the business form
        // and nothing else (BusinessRequiredGate); any other
        // account must not inherit the last one's form.
        com.example.cashbookbd.data.remote.BusinessRequiredSignal.run {
            if (data.needsBusiness) raise() else clear()
        }
        return LoginResult.Success(data)
    }

    /**
     * The Google client id this server signs in with (`GET auth/google/config`),
     * or null: Google sign-in is off here, or the question failed -- either way
     * no button. An answer is kept per server; a failure is asked again next time.
     */
    suspend fun googleClientId(): String? = withContext(ioDispatcher) {
        val server = com.example.cashbookbd.core.ServerConfig.currentBaseUrl
        googleConfig?.takeIf { it.first == server }?.let { return@withContext it.second }
        runCatching {
            val body = api.googleConfig().body()?.takeIf { it.success } ?: return@runCatching null
            body.data?.clientId?.takeIf { it.isNotBlank() }.also { googleConfig = server to it }
        }.getOrNull()
    }

    /**
     * "Continue with Google": hands the id token to `POST auth/google`, which
     * answers exactly like [login]. [password] only after [LoginResult.PasswordRequired];
     * [releaseTokenId] signs a device out first, after [LoginResult.Blocked].
     */
    suspend fun googleLogin(
        idToken: String,
        password: String?,
        releaseTokenId: Long?,
        rememberMe: Boolean,
    ): LoginResult = withContext(ioDispatcher) {
        try {
            val response = api.googleLogin(GoogleLoginRequest(idToken, password, releaseTokenId))

            if (!response.isSuccessful) {
                // One read: an error body can only be consumed once.
                val raw = response.errorBody()?.string()
                parseDeviceLimit(raw)?.let { return@withContext LoginResult.Blocked(it) }
                val refusal = raw?.takeIf { it.isNotBlank() }
                    ?.let { runCatching { gson.fromJson(it, GoogleRefusalBody::class.java) }.getOrNull() }
                val message = refusal?.error?.message?.takeIf { it.isNotBlank() }
                return@withContext when (refusal?.error?.code) {
                    GOOGLE_PASSWORD_REQUIRED -> LoginResult.PasswordRequired(refusal.data?.email, error = null)
                    GOOGLE_PASSWORD_WRONG -> LoginResult.PasswordRequired(email = null, error = message ?: "The password is incorrect.")
                    else -> LoginResult.Failure(message ?: "Server error (${response.code()}). Please try again later.")
                }
            }

            val body = response.body()
            when {
                // A disabled account answers 200 with success:false.
                body == null || body.data?.token.isNullOrBlank() || !body.success ->
                    LoginResult.Failure(body?.error?.message ?: "Invalid response from server.")
                else -> signedIn(body.data!!, rememberMe)
            }
        } catch (e: IOException) {
            LoginResult.Failure("No internet connection. Please check your network and try again.")
        } catch (e: HttpException) {
            LoginResult.Failure("Server error (${e.code()}). Please try again later.")
        } catch (e: Exception) {
            LoginResult.Failure("Something went wrong. Please try again.")
        }
    }

    /**
     * Frees a device slot from the login screen (the user has no token yet, so
     * credentials are re-verified server-side). On success the caller retries login.
     */
    suspend fun releaseDeviceAtLogin(
        identifier: String,
        password: String,
        tokenId: Long,
    ): Resource<String> = withContext(ioDispatcher) {
        try {
            val response = api.releaseDeviceAtLogin(
                ReleaseDeviceRequest(login = identifier.trim(), password = password, tokenId = tokenId)
            )
            val body = response.body()
                ?: response.errorBody()?.string()?.let {
                    runCatching { gson.fromJson(it, RevokeDeviceResponse::class.java) }.getOrNull()
                }
            if (response.isSuccessful && body?.success == true) {
                Resource.Success(body.message?.takeIf { it.isNotBlank() } ?: "Device signed out.")
            } else {
                Resource.Error(body?.error?.message ?: "Couldn't sign that device out. Please try again.")
            }
        } catch (e: IOException) {
            Resource.Error("No internet connection. Please check your network and try again.")
        } catch (e: HttpException) {
            Resource.Error("Server error (${e.code()}). Please try again later.")
        } catch (e: Exception) {
            Resource.Error("Something went wrong. Please try again.")
        }
    }

    /** Parses the 403 device-limit body into a [DeviceLimitBlock], or null if it isn't one. */
    private fun parseDeviceLimit(raw: String?): DeviceLimitBlock? {
        val body = raw?.takeIf { it.isNotBlank() }
            ?.let { runCatching { gson.fromJson(it, LoginDeviceLimitBody::class.java) }.getOrNull() }
            ?: return null
        if (body.error?.code != DEVICE_LIMIT_CODE) return null
        val devices = body.data?.devices.orEmpty().mapNotNull { dto ->
            val id = dto.id ?: return@mapNotNull null
            LoginDevice(
                id = id,
                name = dto.name?.takeIf { it.isNotBlank() } ?: "Unknown device",
                ip = dto.ip,
                lastUsed = dto.lastUsedAt,
            )
        }
        return DeviceLimitBlock(
            message = body.error.message ?: "Device limit reached for your plan.",
            deviceLimit = body.data?.deviceLimit,
            devices = devices,
        )
    }

    private val gson = Gson()

    private companion object {
        private const val HTTP_FORBIDDEN = 403

        /** Server error code for "plan device limit reached". */
        private const val DEVICE_LIMIT_CODE = 10010

        /** `auth/google` refusals (HTTP 422): the account's password is wanted once / it was wrong. */
        private const val GOOGLE_PASSWORD_REQUIRED = 10047
        private const val GOOGLE_PASSWORD_WRONG = 10048

        /** Server base URL -> its Google client id (null = off there). */
        @Volatile
        private var googleConfig: Pair<String, String?>? = null

        // Process-wide latch so the remember-me policy is applied only at cold
        // start, not on every Activity re-creation.
        @Volatile
        private var policyApplied = false
    }
}
