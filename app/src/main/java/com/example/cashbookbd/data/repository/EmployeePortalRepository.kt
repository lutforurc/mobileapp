package com.example.cashbookbd.data.repository

import com.example.cashbookbd.core.ServerConfig
import com.example.cashbookbd.core.jArr
import com.example.cashbookbd.core.jAsObj
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jLong
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjects
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.local.TokenManager
import com.example.cashbookbd.data.remote.CustomerPortalApi
import com.example.cashbookbd.data.remote.WebApi
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.Response
import java.io.IOException

/** The server's paths (EmployeePortalController). The calls go through CustomerPortalApi's address-taking methods. */
object EmployeePortalPaths {
    const val PREFIX = "employee-portal/"
    const val LOGIN = PREFIX + "login"
    const val ME = PREFIX + "me"
    const val LOGOUT = PREFIX + "logout"
    const val CHANGE_PASSWORD = PREFIX + "change-password"
    const val ATTENDANCE = PREFIX + "attendance"
    const val PAYSLIPS = PREFIX + "payslips"
    const val LEAVE = PREFIX + "leave"
}

data class EmployeeCard(
    val name: String,
    val nameLocal: String,
    val cardNo: String,
    val designation: String,
    val company: String,
    val joiningDate: String,
)

data class EmployeeMe(val mustChange: Boolean, val card: EmployeeCard)

data class EmployeeDay(
    val date: String,
    val status: String,
    val inTime: String,
    val outTime: String,
    val late: Boolean,
    val lateMinutes: Int,
    val overtimeMinutes: Int,
)

data class EmployeeAttendance(
    val month: String,
    val days: List<EmployeeDay>,
    val present: Int,
    val late: Int,
    val absent: Int,
    val leave: Int,
)

data class EmployeePayLine(val name: String, val isDeduction: Boolean, val amount: Double)

data class EmployeePayslip(
    val month: String,
    val workingDays: String,
    val gross: Double,
    val deduction: Double,
    val net: Double,
    val paid: Boolean,
    val lines: List<EmployeePayLine>,
)

data class EmployeeLeaveType(val id: Long, val name: String, val quota: Double, val taken: Double, val remaining: Double)

data class EmployeeLeaveApplication(
    val type: String,
    val from: String,
    val to: String,
    val days: Double,
    val status: String,
    val reason: String,
)

data class EmployeeLeave(val year: Int, val types: List<EmployeeLeaveType>, val applications: List<EmployeeLeaveApplication>)

/**
 * The employee's own session (owner, 30 Dec 2026): card no. or mobile + password,
 * switched on by HR. Its token sits in its own encrypted file, apart from the
 * staff and the customer ones, so no session can borrow another's.
 */
class EmployeePortalRepository(
    private val api: CustomerPortalApi,
    private val tokens: TokenManager,
) {
    private val revokeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun isLoggedIn(): Boolean = tokens.isLoggedIn()

    /** The same number in two companies of one server answers 409: the form then asks for the company number. */
    sealed interface LoginOutcome {
        data object Ok : LoginOutcome
        data class NeedsCompany(val message: String) : LoginOutcome
        data class Failed(val result: PortalResult<*>) : LoginOutcome
    }

    suspend fun login(baseUrl: String, login: String, password: String, companyCode: String?): LoginOutcome {
        val body = buildMap {
            put("login", login)
            put("password", password)
            put("device", "android")
            companyCode?.takeIf { it.isNotBlank() }?.let { put("company_code", it) }
        }
        val (code, result) = call(signedIn = false) { api.login(baseUrl + EmployeePortalPaths.LOGIN, "1", body) }
        if (code == 409 && result is PortalResult.Refused) return LoginOutcome.NeedsCompany(result.message)
        if (result !is PortalResult.Ok) return LoginOutcome.Failed(result)
        val token = result.data.jObj("data")?.jObj("data")?.jStr("token").orEmpty()
        if (token.isBlank()) return LoginOutcome.Failed(PortalResult.BadAnswer)
        ServerConfig.set(baseUrl)
        ServerConfig.markSignedIn()
        tokens.saveToken(token, rememberMe = true)
        return LoginOutcome.Ok
    }

    fun logout() {
        val token = tokens.getToken()
        tokens.clear()
        if (token.isNullOrBlank()) return
        val url = ServerConfig.currentBaseUrl + EmployeePortalPaths.LOGOUT
        revokeScope.launch { runCatching { api.post(url, "Bearer $token", "1", JsonObject()) } }
    }

    suspend fun me(): PortalResult<EmployeeMe> = read(EmployeePortalPaths.ME) {
        val e = it.jObj("employee") ?: JsonObject()
        EmployeeMe(
            mustChange = it.jBool("must_change"),
            card = EmployeeCard(
                name = e.jStr("name"),
                nameLocal = e.jStr("name_local"),
                cardNo = e.jStr("card_no"),
                designation = e.jStr("designation_local").ifBlank { e.jStr("designation") },
                company = e.jStr("company"),
                joiningDate = e.jStr("joining_date"),
            ),
        )
    }

    /** [month] is yyyy-MM. */
    suspend fun attendance(month: String): PortalResult<EmployeeAttendance> = read(EmployeePortalPaths.ATTENDANCE, mapOf("month" to month)) {
        val c = it.jObj("counts") ?: JsonObject()
        EmployeeAttendance(
            month = it.jStr("month"),
            days = it.jObjs("days").map { d ->
                EmployeeDay(
                    date = d.jStr("date"),
                    status = d.jStr("status"),
                    inTime = d.jStr("in_time"),
                    outTime = d.jStr("out_time"),
                    late = d.jBool("late"),
                    lateMinutes = d.jInt("late_minutes") ?: 0,
                    overtimeMinutes = d.jInt("overtime_minutes") ?: 0,
                )
            },
            present = c.jInt("present") ?: 0,
            late = c.jInt("late") ?: 0,
            absent = c.jInt("absent") ?: 0,
            leave = c.jInt("leave") ?: 0,
        )
    }

    suspend fun payslips(): PortalResult<List<EmployeePayslip>> {
        val (_, result) = call { get(EmployeePortalPaths.PAYSLIPS, it, emptyMap()) }
        if (result !is PortalResult.Ok) return result.failure()
        val rows = result.data.jObj("data")?.jArr("data")?.jObjects() ?: return PortalResult.Ok(emptyList())
        return PortalResult.Ok(rows.map { r ->
            EmployeePayslip(
                month = r.jStr("payment_month"),
                workingDays = r.jStr("working_days"),
                gross = r.jNum("gross"),
                deduction = r.jNum("deduction"),
                net = r.jNum("net"),
                paid = r.jBool("paid"),
                lines = r.jObjs("lines").map { l ->
                    EmployeePayLine(l.jStr("name"), l.jStr("type").equals("deduction", ignoreCase = true), l.jNum("amount"))
                },
            )
        })
    }

    suspend fun leave(): PortalResult<EmployeeLeave> = read(EmployeePortalPaths.LEAVE) {
        EmployeeLeave(
            year = it.jInt("year") ?: 0,
            types = it.jObjs("types").mapNotNull { t ->
                t.jLong("id")?.let { id -> EmployeeLeaveType(id, t.jStr("name"), t.jNum("quota"), t.jNum("taken"), t.jNum("remaining")) }
            },
            applications = it.jObjs("applications").map { a ->
                EmployeeLeaveApplication(
                    type = a.jStr("type"),
                    from = a.jStr("from_date"),
                    to = a.jStr("to_date"),
                    days = a.jNum("requested_days"),
                    status = a.jStr("approval_status"),
                    reason = a.jStr("reason"),
                )
            },
        )
    }

    suspend fun applyLeave(typeId: Long, from: String, to: String, reason: String): PortalResult<Unit> {
        val body = JsonObject().apply {
            addProperty("leave_type_id", typeId)
            addProperty("from_date", from)
            addProperty("to_date", to)
            addProperty("reason", reason)
        }
        val (_, result) = call { api.post(EmployeePortalPaths.LEAVE, it, null, body) }
        return if (result is PortalResult.Ok) PortalResult.Ok(Unit) else result.failure()
    }

    /** [current] is null on the first login, where the server does not ask for it. */
    suspend fun changePassword(current: String?, new: String, confirm: String): PortalResult<Unit> {
        val body = JsonObject().apply {
            current?.let { addProperty("current", it) }
            addProperty("new", new)
            addProperty("new_confirmation", confirm)
        }
        val (_, result) = call { api.post(EmployeePortalPaths.CHANGE_PASSWORD, it, null, body) }
        return if (result is PortalResult.Ok) PortalResult.Ok(Unit) else result.failure()
    }

    private suspend fun get(path: String, bearer: String, params: Map<String, String>): Response<JsonElement> =
        // One retry: Android drops a backgrounded app's kept connections. A read is safe to resend.
        try { api.get(path, bearer, params) } catch (_: java.net.SocketException) { api.get(path, bearer, params) }

    /** foundData wraps the payload twice: `{data: {data: …}}`. */
    private suspend fun <T> read(path: String, params: Map<String, String> = emptyMap(), parse: (JsonObject) -> T): PortalResult<T> {
        val (_, result) = call { get(path, it, params) }
        if (result !is PortalResult.Ok) return result.failure()
        val data = result.data.jObj("data")?.jObj("data") ?: return PortalResult.BadAnswer
        return PortalResult.Ok(parse(data))
    }

    @Suppress("UNCHECKED_CAST") // Every result but Ok is a PortalResult<Nothing>.
    private fun <T> PortalResult<*>.failure(): PortalResult<T> = this as PortalResult<T>

    /** The HTTP code beside the result, for the login's 409. */
    private suspend fun call(
        signedIn: Boolean = true,
        block: suspend (bearer: String) -> Response<JsonElement>,
    ): Pair<Int, PortalResult<JsonObject>> = withContext(Dispatchers.IO) {
        val token = tokens.getToken()
        if (signedIn && token.isNullOrBlank()) return@withContext 0 to PortalResult.Expired
        try {
            val response = block("Bearer $token")
            val code = response.code()
            // 401 is a lapsed token; 403 here is HR switching the login off.
            if (signedIn && (code == 401 || code == 403)) {
                if (tokens.getToken() == token) tokens.clear()
                return@withContext code to PortalResult.Expired
            }
            val body = response.body().jAsObj()
                ?: response.errorBody()?.string()?.let { runCatching { JsonParser.parseString(it).jAsObj() }.getOrNull() }
                ?: return@withContext code to PortalResult.BadAnswer
            code to if (response.isSuccessful && body.jBool("success")) PortalResult.Ok(body)
            else WebApi.messageOf(body).ifBlank { null }?.let { PortalResult.Refused(it) } ?: PortalResult.BadAnswer
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            0 to if (e is com.google.gson.stream.MalformedJsonException) PortalResult.BadAnswer else PortalResult.NoNetwork
        } catch (e: Exception) {
            0 to PortalResult.BadAnswer
        }
    }
}
