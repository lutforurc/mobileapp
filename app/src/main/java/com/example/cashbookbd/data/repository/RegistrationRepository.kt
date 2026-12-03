package com.example.cashbookbd.data.repository

import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.local.DashboardCache
import com.example.cashbookbd.data.local.TokenManager
import com.example.cashbookbd.data.remote.ApiService
import com.example.cashbookbd.data.remote.dto.RegisterOtpRequest
import com.example.cashbookbd.data.remote.dto.RequestOtpResponse
import com.example.cashbookbd.data.remote.dto.SignupOtpRequest
import com.example.cashbookbd.data.remote.dto.SignupVerifyRequest
import com.example.cashbookbd.data.remote.dto.VerifyOtpRequest
import com.google.gson.Gson
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/** What `auth/otp/request` hands back: the session to verify against, and how long before another code may be asked for. */
data class SignupOtpSession(val otpSessionId: String, val resendAfterSeconds: Int)

/**
 * Public company sign-up. Talks to the request-otp / verify-otp endpoints and
 * maps every outcome to a [Resource], the same way [AuthRepository] does, so the
 * ViewModel never sees Retrofit types.
 *
 * verify-otp is the final registration call: on success it returns an auth token,
 * which this saves via [TokenManager] exactly as login does — the caller then
 * refreshes the session and enters the app.
 */
class RegistrationRepository(
    private val api: ApiService,
    private val tokenManager: TokenManager,
    private val dashboardCache: DashboardCache,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    /** Step 1: request an OTP. Returns the `otp_session_id` to carry into [verifyOtp]. */
    suspend fun requestOtp(request: RegisterOtpRequest): Resource<String> =
        withContext(ioDispatcher) {
            call {
                val response = api.requestRegistrationOtp(request)
                val body = response.body() ?: return@call Resource.Error(serverError(response))
                when {
                    !body.success -> Resource.Error(reason(response, body.error?.message, body.message))
                    body.data?.otpSessionId.isNullOrBlank() ->
                        Resource.Error("Couldn't start verification. Please try again.")
                    else -> Resource.Success(body.data!!.otpSessionId!!)
                }
            }
        }

    /**
     * Step 2: verify the OTP. On success the account is created and a token
     * returned; this saves it (registration is always "remembered") and clears
     * any stale dashboard cache, mirroring a fresh login.
     */
    suspend fun verifyOtp(otpSessionId: String, mobile: String, otp: String): Resource<Unit> =
        withContext(ioDispatcher) {
            call {
                val response = api.verifyRegistrationOtp(
                    VerifyOtpRequest(otpSessionId = otpSessionId, mobile = mobile, otp = otp.trim()),
                )
                val body = response.body() ?: return@call Resource.Error(serverError(response))
                when {
                    !body.success -> Resource.Error(reason(response, body.error?.message, body.message))
                    body.data?.token.isNullOrBlank() ->
                        Resource.Error("Registration succeeded but sign-in failed. Please log in.")
                    else -> {
                        tokenManager.saveToken(body.data!!.token!!, rememberMe = true)
                        dashboardCache.clear()
                        Resource.Success(Unit)
                    }
                }
            }
        }

    // ---- The new sign-up: account first (mobile + password + SMS code), business after ----

    /** Whether this server offers the new short sign-up (`self_signup_enabled`). */
    suspend fun signupConfig(): Resource<Boolean> =
        withContext(ioDispatcher) {
            call {
                val response = api.signupConfig()
                val body = response.body() ?: return@call Resource.Error(serverError(response))
                if (!body.success) Resource.Error(reason(response, body.error?.message, null))
                else Resource.Success(body.data?.selfSignupEnabled == true)
            }
        }

    /** New sign-up, stage 1: one SMS code to [mobile] (digits only), sent only if the number has no account. */
    suspend fun requestSignupOtp(mobile: String): Resource<SignupOtpSession> =
        withContext(ioDispatcher) {
            call {
                val response = api.requestSignupOtp(SignupOtpRequest(mobile = mobile))
                val body = response.body() ?: return@call Resource.Error(errorReason(response))
                when {
                    !body.success -> Resource.Error(reason(response, body.error?.message, body.message))
                    body.data?.otpSessionId.isNullOrBlank() ->
                        Resource.Error("Couldn't start verification. Please try again.")
                    else -> Resource.Success(
                        SignupOtpSession(
                            otpSessionId = body.data!!.otpSessionId!!,
                            resendAfterSeconds = body.data.resendAfterSeconds?.takeIf { it > 0 }
                                ?: DEFAULT_RESEND_SECONDS,
                        ),
                    )
                }
            }
        }

    /**
     * New sign-up, stage 2: the code plus the chosen password make the account.
     * The answer is a login's, so the token is saved exactly as [verifyOtp] does.
     * The account has no company yet (`needs_business`); the app's own guard
     * opens the business form once the caller enters the app.
     */
    suspend fun verifySignupOtp(otpSessionId: String, otp: String, password: String): Resource<Unit> =
        withContext(ioDispatcher) {
            call {
                val response = api.verifySignupOtp(
                    SignupVerifyRequest(otpSessionId = otpSessionId, otp = otp.trim(), password = password),
                )
                val body = response.body() ?: return@call Resource.Error(errorReason(response))
                when {
                    !body.success -> Resource.Error(reason(response, body.error?.message, body.message))
                    body.data?.token.isNullOrBlank() ->
                        Resource.Error("Registration succeeded but sign-in failed. Please log in.")
                    else -> {
                        tokenManager.saveToken(body.data!!.token!!, rememberMe = true)
                        dashboardCache.clear()
                        Resource.Success(Unit)
                    }
                }
            }
        }

    /**
     * A non-2xx reply (the new endpoints refuse with a real 422) lands in
     * `errorBody()`, not `body()`; its `error.message` is the reason to show.
     */
    private fun errorReason(response: Response<*>): String {
        val body = response.errorBody()?.string()?.let {
            runCatching { Gson().fromJson(it, RequestOtpResponse::class.java) }.getOrNull()
        }
        return reason(response, body?.error?.message, body?.message)
    }

    /**
     * The reason to show: a validation 422 carries it in the body's `error.message`
     * or top-level `message`; otherwise fall back to the HTTP code.
     */
    private fun reason(response: Response<*>, errorMessage: String?, message: String?): String =
        errorMessage?.takeIf { it.isNotBlank() }
            ?: message?.takeIf { it.isNotBlank() }
            ?: serverError(response)

    private fun serverError(response: Response<*>): String =
        "Server error (${response.code()}). Please try again later."

    /** Runs [block], turning connectivity and unexpected failures into [Resource.Error]. */
    private inline fun <T> call(block: () -> Resource<T>): Resource<T> = try {
        block()
    } catch (e: IOException) {
        Resource.Error("No internet connection. Please check your network and try again.")
    } catch (e: HttpException) {
        Resource.Error("Server error (${e.code()}). Please try again later.")
    } catch (e: Exception) {
        Resource.Error("Something went wrong. Please try again.")
    }

    private companion object {
        const val DEFAULT_RESEND_SECONDS = 60
    }
}
