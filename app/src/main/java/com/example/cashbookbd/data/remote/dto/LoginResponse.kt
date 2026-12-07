package com.example.cashbookbd.data.remote.dto

import com.google.gson.annotations.SerializedName

/**
 * Mirrors the Laravel login response.
 *
 * Success:
 * {
 *   "success": true,
 *   "message": "Successfully logged in!",
 *   "data": { "user": {...}, "token": "...", "company": 1, "branch": "Head Office" }
 * }
 *
 * Failure (note: HTTP status is still 200, so we must read `success`):
 * {
 *   "success": false,
 *   "error": { "code": 10001, "message": "Invalid username or password!" }
 * }
 */
data class LoginResponse(
    @SerializedName("success") val success: Boolean = false,
    @SerializedName("message") val message: String? = null,
    @SerializedName("data") val data: LoginData? = null,
    @SerializedName("error") val error: ApiError? = null,
)

data class LoginData(
    @SerializedName("user") val user: UserDto? = null,
    @SerializedName("token") val token: String? = null,
    @SerializedName("company") val company: Long? = null,
    @SerializedName("branch") val branch: String? = null,
    /** True for an account with no company yet: open the business form and nothing else. */
    @SerializedName("needs_business") val needsBusiness: Boolean = false,
)

data class UserDto(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("email") val email: String? = null,
    @SerializedName("phone") val phone: String? = null,
    @SerializedName("branch_id") val branchId: Long? = null,
    @SerializedName("company_id") val companyId: Long? = null,
)

data class ApiError(
    @SerializedName("code") val code: Int? = null,
    @SerializedName("message") val message: String? = null,
)

/** Body of `POST /login/release-device` — frees a device slot pre-auth. */
data class ReleaseDeviceRequest(
    @SerializedName("login") val login: String,
    @SerializedName("password") val password: String,
    @SerializedName("token_id") val tokenId: Long,
)

/**
 * The 403 body login returns when the plan's device limit is full
 * (`error.code` 10010): it carries the active devices under `data` (reusing
 * [DevicesPayload]) so the user can sign one out and retry.
 */
data class LoginDeviceLimitBody(
    @SerializedName("message") val message: String? = null,
    @SerializedName("data") val data: DevicesPayload? = null,
    @SerializedName("error") val error: ApiError? = null,
)

/** `GET auth/google/config`: `client_id` null means Google sign-in is off on this server. */
data class GoogleConfigResponse(
    @SerializedName("success") val success: Boolean = false,
    @SerializedName("data") val data: GoogleConfigData? = null,
)

data class GoogleConfigData(
    @SerializedName("client_id") val clientId: String? = null,
)

/** Body of `POST auth/google`; nulls are left out of the JSON. Answers with [LoginResponse]. */
data class GoogleLoginRequest(
    @SerializedName("id_token") val idToken: String,
    @SerializedName("password") val password: String? = null,
    @SerializedName("release_token_id") val releaseTokenId: Long? = null,
)

/** A 422 from `auth/google`. 10047 carries the account's email under `data`. */
data class GoogleRefusalBody(
    @SerializedName("error") val error: ApiError? = null,
    @SerializedName("data") val data: GoogleRefusalData? = null,
)

data class GoogleRefusalData(
    @SerializedName("email") val email: String? = null,
)

/** One built staging demo business (`GET demo/cards`); production answers an empty list. */
data class DemoCard(
    @SerializedName("key") val key: String = "",
    @SerializedName("name") val name: String = "",
)

data class DemoCardsResponse(
    @SerializedName("success") val success: Boolean = false,
    @SerializedName("data") val data: List<DemoCard>? = null,
)
