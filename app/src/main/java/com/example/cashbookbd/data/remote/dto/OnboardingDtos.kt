package com.example.cashbookbd.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * The new registration (web: /register with self sign-up on, then
 * /onboarding/business): account first, business after.
 *
 *  1. `GET register/business-types` -- says whether this server offers the new
 *     sign-up at all ([SignupConfigData.selfSignupEnabled]) and lists the trades.
 *  2. `POST auth/otp/request` {mobile} -- one SMS code, only to a number that
 *     has no account. Answers with [RequestOtpResponse].
 *  3. `POST auth/otp/verify` {otp_session_id, otp, password} -- makes the
 *     account and answers like a login ([LoginResponse], `needs_business = true`).
 *  4. `POST onboarding/business` -- the signed-in account sets up its company.
 *
 * A code is sent at step 2 and nowhere else: signing in is always by password.
 */

data class SignupConfigResponse(
    @SerializedName("success") val success: Boolean = false,
    @SerializedName("data") val data: SignupConfigData? = null,
    @SerializedName("error") val error: ApiError? = null,
)

data class SignupConfigData(
    @SerializedName("business_types") val businessTypes: List<BusinessTypeOption>? = null,
    @SerializedName("self_signup_enabled") val selfSignupEnabled: Boolean = false,
)

data class BusinessTypeOption(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("name") val name: String? = null,
    @SerializedName("name_local") val nameLocal: String? = null,
)

/** Body of `POST auth/otp/request`. 422 codes: 10021 bad number, 10042 sign-up closed, 10046 number already has an account, 10025 asked again too soon, 10041 daily limit. */
data class SignupOtpRequest(
    @SerializedName("mobile") val mobile: String,
)

/** Body of `POST auth/otp/verify`. The password (min 8) is the one the person chose on the first screen. */
data class SignupVerifyRequest(
    @SerializedName("otp_session_id") val otpSessionId: String,
    @SerializedName("otp") val otp: String,
    @SerializedName("password") val password: String,
)

/**
 * Body of `POST onboarding/business`. [userName] is required by the server only
 * while the account's name is still its phone number (a fresh mobile sign-up);
 * null is left out of the JSON.
 */
data class OnboardingBusinessRequest(
    @SerializedName("user_name") val userName: String?,
    @SerializedName("company_name") val companyName: String,
    @SerializedName("address") val address: String,
    @SerializedName("business_type_id") val businessTypeId: Long,
)

/** 201 on success. 409/10044: the account already has a business. 403/10042: sign-up closed here. 422/10043: no mobile number on the account. */
data class OnboardingBusinessResponse(
    @SerializedName("success") val success: Boolean = false,
    @SerializedName("message") val message: String? = null,
    @SerializedName("error") val error: ApiError? = null,
)

/** Body of `POST onboarding/mobile/verify-otp` (request-otp takes [SignupOtpRequest]). Answers like [OnboardingBusinessResponse]. */
data class OnboardingMobileVerifyRequest(
    @SerializedName("otp_session_id") val otpSessionId: String,
    @SerializedName("otp") val otp: String,
)
