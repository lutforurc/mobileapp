package com.example.cashbookbd.data.remote

import com.example.cashbookbd.data.remote.dto.BranchListResponse
import com.example.cashbookbd.data.remote.dto.BankBookResponse
import com.example.cashbookbd.data.remote.dto.CashBookResponse
import com.example.cashbookbd.data.remote.dto.DashboardResponse
import com.example.cashbookbd.data.remote.dto.DevicesResponse
import com.example.cashbookbd.data.remote.dto.HighlightRuleWriteRequest
import com.example.cashbookbd.data.remote.dto.HighlightRuleWriteResponse
import com.example.cashbookbd.data.remote.dto.HighlightRulesResponse
import com.example.cashbookbd.data.remote.dto.InAppMessageEventRequest
import com.example.cashbookbd.data.remote.dto.InAppMessageEventResponse
import com.example.cashbookbd.data.remote.dto.InAppMessageSyncResponse
import com.example.cashbookbd.data.remote.dto.MonthlyTopProductsResponse
import com.example.cashbookbd.data.remote.dto.LoginRequest
import com.example.cashbookbd.data.remote.dto.LoginResponse
import com.example.cashbookbd.data.remote.dto.NotificationDismissResponse
import com.example.cashbookbd.data.remote.dto.NotificationSummaryResponse
import com.example.cashbookbd.data.remote.dto.ReceiveRequest
import com.example.cashbookbd.data.remote.dto.ReceiveResponse
import com.example.cashbookbd.data.remote.dto.ReleaseDeviceRequest
import com.example.cashbookbd.data.remote.dto.RegisterOtpRequest
import com.example.cashbookbd.data.remote.dto.RequestOtpResponse
import com.example.cashbookbd.data.remote.dto.ResellerCompaniesResponse
import com.example.cashbookbd.data.remote.dto.ResellerLedgersResponse
import com.example.cashbookbd.data.remote.dto.ResellerOverviewResponse
import com.example.cashbookbd.data.remote.dto.ResellerPaymentsResponse
import com.example.cashbookbd.data.remote.dto.RevokeDeviceResponse
import com.example.cashbookbd.data.remote.dto.SettingsResponse
import com.example.cashbookbd.data.remote.dto.VerifyOtpRequest
import com.example.cashbookbd.data.remote.dto.VerifyOtpResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Url

interface ApiService {

    /**
     * POST {BASE_URL}/login
     *
     * Returns [Response] so the repository can inspect the HTTP status code
     * (server errors, etc.) in addition to the parsed body.
     */
    @POST("login")
    suspend fun login(@Body request: LoginRequest): Response<LoginResponse>

    /** GET {BASE_URL}/demo/cards -- public; the staging demo businesses, empty off staging. */
    @GET("demo/cards")
    suspend fun demoCards(): Response<com.example.cashbookbd.data.remote.dto.DemoCardsResponse>

    /** POST {BASE_URL}/demo/login -- public; `{demo: key}` in, a login's answer out (the server holds the password). */
    @POST("demo/login")
    suspend fun demoLogin(@Body body: Map<String, String>): Response<LoginResponse>

    /**
     * POST {BASE_URL}/login/release-device — signs a device out from the login
     * screen (pre-auth) when the plan's device limit is full. Credentials are
     * re-verified server-side; returns a plain success/message envelope.
     */
    @POST("login/release-device")
    suspend fun releaseDeviceAtLogin(@Body request: ReleaseDeviceRequest): Response<RevokeDeviceResponse>

    /**
     * POST {BASE_URL}/register/request-otp — public company sign-up, step 1.
     *
     * Parks the whole form server-side and texts a 6-digit code, returning an
     * `otp_session_id` to carry into [verifyRegistrationOtp]. Public (no token).
     * Rate-limited server-side (6/min); a 422 carries validation errors.
     */
    @POST("register/request-otp")
    suspend fun requestRegistrationOtp(@Body request: RegisterOtpRequest): Response<RequestOtpResponse>

    /**
     * POST {BASE_URL}/register/verify-otp — public company sign-up, step 2.
     *
     * Checks the code and, on success, creates the company + user and returns an
     * auth token (HTTP 201) — so the app saves it and enters like a fresh login.
     */
    @POST("register/verify-otp")
    suspend fun verifyRegistrationOtp(@Body request: VerifyOtpRequest): Response<VerifyOtpResponse>

    /** GET {BASE_URL}/register/business-types -- public; whether the new sign-up is on here, and the trades. */
    @GET("register/business-types")
    suspend fun signupConfig(): Response<com.example.cashbookbd.data.remote.dto.SignupConfigResponse>

    /** POST {BASE_URL}/auth/otp/request -- public; one code to a number that has no account yet. */
    @POST("auth/otp/request")
    suspend fun requestSignupOtp(@Body request: com.example.cashbookbd.data.remote.dto.SignupOtpRequest): Response<RequestOtpResponse>

    /** POST {BASE_URL}/auth/otp/verify -- public; makes the account and answers like a login (needs_business = true). */
    @POST("auth/otp/verify")
    suspend fun verifySignupOtp(@Body request: com.example.cashbookbd.data.remote.dto.SignupVerifyRequest): Response<LoginResponse>

    /** POST {BASE_URL}/onboarding/business -- signed in, no company yet: sets the company up (201). */
    @POST("onboarding/business")
    suspend fun createBusiness(@Body request: com.example.cashbookbd.data.remote.dto.OnboardingBusinessRequest): Response<com.example.cashbookbd.data.remote.dto.OnboardingBusinessResponse>

    /** GET {BASE_URL}/auth/google/config -- public; the Google client id, or null where Google sign-in is off. */
    @GET("auth/google/config")
    suspend fun googleConfig(): Response<com.example.cashbookbd.data.remote.dto.GoogleConfigResponse>

    /** POST {BASE_URL}/auth/google -- public; a Google id token in, a login's answer out. 422: 10047/10048/10049/10050; 403: 10010. */
    @POST("auth/google")
    suspend fun googleLogin(@Body request: com.example.cashbookbd.data.remote.dto.GoogleLoginRequest): Response<LoginResponse>

    /** POST {BASE_URL}/onboarding/mobile/request-otp -- signed in, no company, no phone: one SMS code to the number. */
    @POST("onboarding/mobile/request-otp")
    suspend fun requestOnboardingMobileOtp(@Body request: com.example.cashbookbd.data.remote.dto.SignupOtpRequest): Response<RequestOtpResponse>

    /** POST {BASE_URL}/onboarding/mobile/verify-otp -- the code back: the number goes onto the account. */
    @POST("onboarding/mobile/verify-otp")
    suspend fun verifyOnboardingMobileOtp(@Body request: com.example.cashbookbd.data.remote.dto.OnboardingMobileVerifyRequest): Response<com.example.cashbookbd.data.remote.dto.OnboardingBusinessResponse>

    /** GET {BASE_URL}/me -- the signed-in user (top-level columns) + needs_business; answers even with no company. */
    @GET("me")
    suspend fun me(): Response<com.example.cashbookbd.data.repository.MeResponse>

    /**
     * Public (no token): is this build still current? Always asked of the one
     * central list -- [ServerConfig.VERSION_CHECK_URL] -- never the company's own
     * server, so [pinned] must be sent to keep ServerRewriteInterceptor off it.
     */
    @POST
    suspend fun checkAppVersion(
        @Url url: String,
        @Header(NetworkModule.PINNED_SERVER_HEADER) pinned: String,
        @Body request: com.example.cashbookbd.data.remote.dto.AppVersionCheckRequest,
    ): Response<com.example.cashbookbd.data.remote.dto.AppVersionCheckResponse>

    /**
     * GET {BASE_URL}/dashboard/data
     *
     * Requires `Authorization: Bearer <token>` (added by AuthInterceptor).
     * Returns [Response] so the repository can detect a 401 and force re-login.
     */
    @GET("dashboard/data")
    suspend fun getDashboard(): Response<DashboardResponse>

    /**
     * GET {BASE_URL}/dashboard/branch/monthly-purchase-sales
     *
     * Source of the Top Sales / Top Purchase lists on the non-construction
     * dashboards (the web's ComputerAccessories variant).
     */
    @GET("dashboard/branch/monthly-purchase-sales")
    suspend fun getMonthlyTopProducts(): Response<MonthlyTopProductsResponse>

    /**
     * The KPI tiles / receivable ageing / low stock / sparkline payload — no
     * params, the server reads the branch off the token. Parsed by hand: the
     * kpis object is a map, which a fixed DTO can't carry.
     */
    @GET("dashboard/summary")
    suspend fun getDashboardSummary(): Response<com.google.gson.JsonElement>

    /**
     * Reseller SELF-SERVICE dashboard (the `reseller/` route prefix self-scopes to
     * the caller's own reseller_id server-side). These four back the web
     * ResellerDashboard: KPI overview, assigned companies, client payments, and
     * the commission ledger. Payloads sit DIRECTLY under `data` (no foundData()
     * double-nesting); the ledger call omits `per_page` so it returns a plain array.
     */
    @GET("reseller/dashboard")
    suspend fun getResellerOverview(): Response<ResellerOverviewResponse>

    @GET("reseller/companies")
    suspend fun getResellerCompanies(): Response<ResellerCompaniesResponse>

    @GET("reseller/payments")
    suspend fun getResellerPayments(): Response<ResellerPaymentsResponse>

    @GET("reseller/commission-ledgers")
    suspend fun getResellerCommissionLedgers(): Response<ResellerLedgersResponse>

    /**
     * GET {BASE_URL}/branch/ddl/protected-branch — branches for the report filter,
     * scoped to what the logged-in user may see. `own_company=1` narrows the list
     * to the caller's own company even for a privileged user — the branch
     * transfer forms ask for it, since stock cannot move between companies.
     */
    @GET("branch/ddl/protected-branch")
    suspend fun getBranches(
        @retrofit2.http.Query("own_company") ownCompany: String? = null,
    ): Response<BranchListResponse>

    /**
     * POST {BASE_URL}/settings/get-settings — the current user's app settings,
     * including the permission list that drives client-side gating. Requires
     * `Authorization: Bearer <token>`; a 401 means the token expired.
     *
     * The backend expects a JSON body; an empty object (`{}`) is sufficient.
     */
    @POST("settings/get-settings")
    suspend fun getSettings(@Body body: Map<String, String>): Response<SettingsResponse>

    /**
     * GET {BASE_URL}/reports/cashbook?branch_id=&start_date=&end_date=
     *
     * Dates must be `yyyy-MM-dd`. Requires `Authorization: Bearer <token>`.
     */
    @GET("reports/cashbook")
    suspend fun getCashBook(
        @Query("branch_id") branchId: Long,
        @Query("start_date") startDate: String,
        @Query("end_date") endDate: String,
    ): Response<CashBookResponse>

    /**
     * GET {BASE_URL}/reports/bankbook?branch_id=&start_date=&end_date=
     *
     * The bank-side twin of the cash book. Dates must be `yyyy-MM-dd` — note
     * the rows come back with `vr_date` as `dd/MM/yyyy`.
     */
    @GET("reports/bankbook")
    suspend fun getBankBook(
        @Query("branch_id") branchId: Long,
        @Query("start_date") startDate: String,
        @Query("end_date") endDate: String,
    ): Response<BankBookResponse>

    /**
     * GET {BASE_URL}/highlight-rules/active — the company's active "phrase →
     * coloured border" rules, sorted priority DESC, id ASC. Company scoping is
     * done server-side from the auth token.
     */
    @GET("highlight-rules/active")
    suspend fun getActiveHighlightRules(): Response<HighlightRulesResponse>

    /** GET {BASE_URL}/admin/highlight-rules — every rule (any status), for the admin screen. */
    @GET("admin/highlight-rules")
    suspend fun getHighlightRules(): Response<HighlightRulesResponse>

    /** POST {BASE_URL}/admin/highlight-rules — create a rule (HTTP 201; a 422 carries the validation message). */
    @POST("admin/highlight-rules")
    suspend fun createHighlightRule(@Body body: HighlightRuleWriteRequest): Response<HighlightRuleWriteResponse>

    /** PUT {BASE_URL}/admin/highlight-rules/{id} — update one of the company's rules. */
    @PUT("admin/highlight-rules/{id}")
    suspend fun updateHighlightRule(
        @Path("id") id: Long,
        @Body body: HighlightRuleWriteRequest,
    ): Response<HighlightRuleWriteResponse>

    /** DELETE {BASE_URL}/admin/highlight-rules/{id} — remove one of the company's rules. */
    @DELETE("admin/highlight-rules/{id}")
    suspend fun deleteHighlightRule(@Path("id") id: Long): Response<HighlightRuleWriteResponse>

    /**
     * POST {BASE_URL}/accounts/payment/specific-item — confirms ("receives") one
     * head-office remittance, creating an accounting voucher server-side.
     *
     * ⚠️ NON-IDEMPOTENT with no server-side duplicate guard: posting the same
     * `mtm_id` twice debits cash twice, silently. NEVER auto-retry this call
     * (no OkHttp retry, no backoff, no WorkManager). Success is the body's
     * `success` flag — a failure returns HTTP 201.
     */
    @POST("accounts/payment/specific-item")
    suspend fun receiveSpecificItem(@Body request: ReceiveRequest): Response<ReceiveResponse>

    /**
     * GET {BASE_URL}/notifications/summary — the notification center's items.
     *
     * No params: the backend defaults branch/date to the authenticated user's,
     * which is what the app wants. Returns derived business alerts (low stock,
     * due installments, …) and, once merged server-side, admin broadcasts too.
     */
    @GET("notifications/summary")
    suspend fun getNotificationSummary(): Response<NotificationSummaryResponse>

    /**
     * POST {BASE_URL}/notifications/dismiss — marks one notification read/dismissed
     * for the current user. Body: `notification_key` (required), `notification_id`.
     * branch_id is omitted so the backend uses the user's branch, matching summary.
     */
    @POST("notifications/dismiss")
    suspend fun dismissNotification(@Body body: Map<String, String>): Response<NotificationDismissResponse>

    /**
     * GET {BASE_URL}/in-app-messages/sync — admin-authored pop-up campaigns this
     * user should see right now. Audience, schedule and frequency are all decided
     * server-side, so whatever comes back is ready to show.
     *
     * `trigger` is deliberately not sent: on a phone, process start is both the
     * app open and the start of the session, so both trigger kinds apply.
     */
    @GET("in-app-messages/sync")
    suspend fun getInAppMessages(
        @Query("platform") platform: String = "android",
        @Query("device_id") deviceId: String? = null,
        @Query("app_version") appVersion: String? = null,
    ): Response<InAppMessageSyncResponse>

    /**
     * POST {BASE_URL}/in-app-messages/events — impressions, clicks, dismissals
     * and acknowledgements, in one batch so a queue built offline can be flushed
     * at once. The frequency cap is computed from these rows.
     */
    @POST("in-app-messages/events")
    suspend fun postInAppMessageEvents(
        @Body body: InAppMessageEventRequest,
    ): Response<InAppMessageEventResponse>

    /** GET {BASE_URL}/devices — the user's active sessions and their plan's device limit. */
    @GET("devices")
    suspend fun getDevices(): Response<DevicesResponse>

    /**
     * DELETE {BASE_URL}/devices/{tokenId} — signs one device out, freeing a slot
     * against the plan's device limit. Returns 404 when the token is already gone.
     */
    @DELETE("devices/{tokenId}")
    suspend fun revokeDevice(@Path("tokenId") tokenId: Long): Response<RevokeDeviceResponse>

    /**
     * POST <server>/logout — deletes this phone's token on the server, freeing
     * its device slot. The token is passed explicitly: logout clears it on the
     * phone first, so AuthInterceptor has nothing to attach by the time this runs.
     *
     * ⚠️ [url] is the FULL logout URL of the server that issued the token, and
     * [pinned] must be sent: the call runs after logout returns, and by then the
     * user may have switched servers -- without the pin ServerRewriteInterceptor
     * would carry the old token to the new server and leave it alive on the old.
     */
    @POST
    suspend fun logout(
        @Url url: String,
        @Header("Authorization") bearer: String,
        @Header(NetworkModule.PINNED_SERVER_HEADER) pinned: String,
    ): Response<okhttp3.ResponseBody>
}
