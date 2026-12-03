package com.example.cashbookbd.data.repository

import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.remote.ApiService
import com.example.cashbookbd.data.remote.dto.BusinessTypeOption
import com.example.cashbookbd.data.remote.dto.OnboardingBusinessRequest
import com.example.cashbookbd.data.remote.dto.OnboardingMobileVerifyRequest
import com.example.cashbookbd.data.remote.dto.SignupOtpRequest
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/** `GET me`: the user's own columns at the top level, plus `needs_business`. */
data class MeResponse(
    @SerializedName("name") val name: String? = null,
    @SerializedName("email") val email: String? = null,
    @SerializedName("phone") val phone: String? = null,
    @SerializedName("company_id") val companyId: Long? = null,
    @SerializedName("needs_business") val needsBusiness: Boolean? = null,
)

/** What the business form needs before it can be shown. */
data class OnboardingStart(
    /** False: the account has a company after all (set up elsewhere) -- just enter the app. */
    val needsBusiness: Boolean,
    /** The account's name is empty or still its phone number: the server requires `user_name`. */
    val askName: Boolean,
    /** No phone on the account (it came in through Google): a number is verified before the form. */
    val needsMobile: Boolean,
    /** Phone, else email -- for the "Signed in as" line. */
    val signedInAs: String,
    val businessTypes: List<BusinessTypeOption>,
)

/**
 * The step after sign-up: a signed-in account with no company sets its business
 * up (`POST onboarding/business`). Maps every outcome to a [Resource], as
 * [RegistrationRepository] does.
 */
class OnboardingRepository(
    private val api: ApiService,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    /** Who is signed in (`me`) and the Business Type list. */
    suspend fun start(): Resource<OnboardingStart> = withContext(ioDispatcher) {
        call {
            val meResponse = api.me()
            val me = meResponse.body()
                ?: return@call Resource.Error(
                    serverError(meResponse),
                    isUnauthorized = meResponse.code() == 401,
                )
            val name = me.name.orEmpty().trim()
            val phone = me.phone.orEmpty().trim()
            val account = OnboardingStart(
                needsBusiness = me.needsBusiness ?: (me.companyId == null),
                askName = name.isEmpty() || name == phone,
                needsMobile = phone.isEmpty(),
                signedInAs = phone.ifEmpty { me.email.orEmpty().trim() },
                businessTypes = emptyList(),
            )
            if (!account.needsBusiness) return@call Resource.Success(account)

            val typesResponse = api.signupConfig()
            val types = typesResponse.body()?.data?.businessTypes.orEmpty()
            if (types.isEmpty()) {
                return@call Resource.Error(
                    typesResponse.body()?.error?.message?.takeIf { it.isNotBlank() }
                        ?: if (typesResponse.isSuccessful) "No business type found." else serverError(typesResponse),
                )
            }
            Resource.Success(account.copy(businessTypes = types))
        }
    }

    /** Success on 201, and on 409/10044 (the account already has a business). */
    suspend fun createBusiness(request: OnboardingBusinessRequest): Resource<Unit> =
        withContext(ioDispatcher) {
            call {
                val response = api.createBusiness(request)
                val body = response.body()
                if (response.isSuccessful && body?.success == true) return@call Resource.Success(Unit)

                // A refusal: read from the parsed body (HTTP 200, success=false)
                // or from the error body (422 / 409 / 403).
                val raw = response.errorBody()?.string()
                    ?.let { runCatching { JsonParser.parseString(it).asJsonObject }.getOrNull() }
                val code = body?.error?.code ?: raw?.obj("error")?.get("code")
                    ?.takeUnless { it.isJsonNull }?.let { runCatching { it.asInt }.getOrNull() }
                if (code == ALREADY_HAS_BUSINESS) return@call Resource.Success(Unit)

                Resource.Error(
                    body?.error?.message?.takeIf { it.isNotBlank() }
                        ?: raw?.obj("error")?.string("message")
                        // Laravel validation: { message, errors: { field: [..] } } -- the first one.
                        ?: raw?.obj("errors")?.entrySet()?.firstOrNull()?.value
                            ?.let { if (it.isJsonArray) it.asJsonArray.firstOrNull() else it }
                            ?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }
                        ?: body?.message?.takeIf { it.isNotBlank() }
                        ?: raw?.string("message")
                        ?: serverError(response),
                    isUnauthorized = response.code() == 401,
                )
            }
        }

    /** One SMS code to [mobile] (digits only), for an account that has no number yet. */
    suspend fun requestMobileOtp(mobile: String): Resource<SignupOtpSession> = withContext(ioDispatcher) {
        call {
            val response = api.requestOnboardingMobileOtp(SignupOtpRequest(mobile = mobile))
            val data = response.body()?.takeIf { it.success }?.data
            val sessionId = data?.otpSessionId?.takeIf { it.isNotBlank() }
                ?: return@call Resource.Error(refusal(response, response.body()?.error?.message))
            Resource.Success(SignupOtpSession(sessionId, data.resendAfterSeconds?.takeIf { it > 0 } ?: 60))
        }
    }

    /** The code back: the server puts the number on the account. */
    suspend fun verifyMobileOtp(otpSessionId: String, otp: String): Resource<Unit> = withContext(ioDispatcher) {
        call {
            val response = api.verifyOnboardingMobileOtp(OnboardingMobileVerifyRequest(otpSessionId, otp.trim()))
            if (response.body()?.success == true) Resource.Success(Unit)
            else Resource.Error(refusal(response, response.body()?.error?.message))
        }
    }

    /** Why the server said no: the parsed body's message, else the error body's (422), else the HTTP code. */
    private fun refusal(response: Response<*>, parsed: String?): String {
        val raw = response.errorBody()?.string()
            ?.let { runCatching { JsonParser.parseString(it).asJsonObject }.getOrNull() }
        return parsed?.takeIf { it.isNotBlank() }
            ?: raw?.obj("error")?.string("message")
            ?: raw?.string("message")
            ?: serverError(response)
    }

    private fun JsonObject.obj(key: String): JsonObject? =
        get(key)?.takeIf { it.isJsonObject }?.asJsonObject

    private fun JsonObject.string(key: String): String? =
        get(key)?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }

    private fun serverError(response: Response<*>): String =
        "Server error (${response.code()}). Please try again later."

    private inline fun <T> call(block: () -> Resource<T>): Resource<T> = try {
        block()
    } catch (e: IOException) {
        Resource.Error("No internet connection. Please check your network and try again.", isAmbiguous = true)
    } catch (e: HttpException) {
        Resource.Error("Server error (${e.code()}). Please try again later.")
    } catch (e: Exception) {
        Resource.Error("Something went wrong. Please try again.")
    }

    private companion object {
        const val ALREADY_HAS_BUSINESS = 10044
    }
}
