package com.example.cashbookbd.data.repository

import com.example.cashbookbd.core.ServerConfig
import com.example.cashbookbd.core.jArr
import com.example.cashbookbd.core.jAsObj
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jLong
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jObjects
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
import java.net.SocketException

/** What a portal call came to. The screen words everything but the server's own [Refused] sentence. */
sealed interface PortalResult<out T> {
    data class Ok<T>(val data: T) : PortalResult<T>
    data class Refused(val message: String) : PortalResult<Nothing>
    /** The token is no longer accepted: back to the customer sign-in. */
    data object Expired : PortalResult<Nothing>
    data object NoNetwork : PortalResult<Nothing>
    /** Something answered, but not a Cashbook server. */
    data object BadAnswer : PortalResult<Nothing>
}

data class PortalProfile(val name: String, val phone: String, val address: String, val photoUrl: String?, val coa4Id: Long?)

data class PortalInstallment(
    val invoiceNo: String,
    val number: String,
    val dueDate: String,
    val amount: Double,
    val paid: Double,
    val due: Double,
    val status: String,
)

data class PortalPayment(val voucherNo: String, val date: String, val amount: Double, val installmentNo: String)

data class PortalCounts(val total: Int = 0, val paid: Int = 0, val due: Int = 0, val overdue: Int = 0)

data class PortalAccount(
    val profile: PortalProfile,
    val mustChangePassword: Boolean,
    val counts: PortalCounts,
    val earlyPaymentMessage: String,
    /** The ones still owed; the server leaves the settled ones out. */
    val installments: List<PortalInstallment>,
    val payments: List<PortalPayment>,
)

/** [received] is what the customer took from the company, [paid] what they have paid for it. */
data class PortalTotals(val received: Double, val paid: Double) {
    val balance: Double get() = received - paid

    /** Rounded down, so it never says 100% while something is still owed. */
    val paidPercent: Int
        get() = if (received > 0) (paid / received * 100).toInt().coerceIn(0, 100) else if (balance > 0) 0 else 100
}

data class PortalStatementRow(
    val id: Long,
    val voucherNo: String,
    val date: String,
    val title: String,
    val remarks: String,
    val debit: Double,
    val credit: Double,
    val balance: Double,
)

data class PortalBranch(val id: Long, val name: String)

data class PortalStatement(
    val rows: List<PortalStatementRow>,
    val branches: List<PortalBranch>,
    val opening: Double,
    val debit: Double,
    val credit: Double,
    val closing: Double,
)

data class PortalVoucherItem(val name: String, val serial: String, val quantity: Double, val unit: String, val price: Double) {
    val total: Double get() = quantity * price
}

data class PortalVoucher(
    val company: String,
    val number: String,
    val date: String,
    val remarks: String,
    /** The voucher's amount; for an invoice, what it put on the customer's account. */
    val amount: Double,
    val items: List<PortalVoucherItem>,
    val discount: Double,
    /** Billed over and above goods less discount: installment charge, fare and the like. */
    val otherCharges: Double,
    val paidNow: Double,
)

/** The customer's own session and data. Its token sits in its own encrypted file, apart from the staff one. */
class CustomerPortalRepository(
    private val api: CustomerPortalApi,
    private val tokens: TokenManager,
) {
    private val revokeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun isLoggedIn(): Boolean = tokens.isLoggedIn()

    /**
     * Signs in at [baseUrl]. The app moves to that server only once it has
     * accepted the customer, so a mistyped company code changes nothing.
     */
    suspend fun login(baseUrl: String, mobile: String, password: String): PortalResult<Unit> {
        val body = mapOf("mobile" to mobile, "password" to password)
        val result = call(signedIn = false) { api.login(baseUrl + CustomerPortalApi.LOGIN, "1", body) }
        if (result !is PortalResult.Ok) return result.failure()
        val token = result.data.jObj("data")?.jStr("token").orEmpty()
        if (token.isBlank()) return PortalResult.BadAnswer
        ServerConfig.set(baseUrl)
        ServerConfig.markSignedIn()
        tokens.saveToken(token, rememberMe = true)
        return PortalResult.Ok(Unit)
    }

    fun logout() {
        val token = tokens.getToken()
        tokens.clear()
        if (token.isNullOrBlank()) return
        // Read now: the request runs later, maybe after the server was changed.
        val url = ServerConfig.currentBaseUrl + CustomerPortalApi.LOGOUT
        revokeScope.launch { runCatching { api.post(url, "Bearer $token", "1", JsonObject()) } }
    }

    suspend fun account(): PortalResult<PortalAccount> = read(CustomerPortalApi.ME, ::parseAccount)

    suspend fun totals(): PortalResult<PortalTotals> =
        read(CustomerPortalApi.SUMMARY) { PortalTotals(it.jNum("total_debit"), it.jNum("total_credit")) }

    suspend fun statement(from: String, to: String, branchId: Long?): PortalResult<PortalStatement> {
        val params = buildMap {
            put("start_date", from)
            put("end_date", to)
            branchId?.let { put("branch_id", it.toString()) }
        }
        return read(CustomerPortalApi.STATEMENT, params, ::parseStatement)
    }

    suspend fun voucher(id: Long, customerAccount: Long?): PortalResult<PortalVoucher> =
        read(CustomerPortalApi.VOUCHER + id) { parseVoucher(it, customerAccount) }

    /** [current] is asked for only once the customer has a password of their own. */
    suspend fun changePassword(current: String?, new: String, confirm: String): PortalResult<Unit> {
        val body = JsonObject().apply {
            current?.let { addProperty("current_password", it) }
            addProperty("password", new)
            addProperty("password_confirmation", confirm)
        }
        val result = call { api.post(CustomerPortalApi.CHANGE_PASSWORD, it, null, body) }
        return if (result is PortalResult.Ok) PortalResult.Ok(Unit) else result.failure()
    }

    /**
     * Android cuts the kept connections of an app in the background, and the
     * first calls after coming back (a tapped reminder) then fail at once. A
     * read is safe to send again; a POST never is.
     */
    private suspend fun get(path: String, bearer: String, params: Map<String, String>): Response<JsonElement> {
        repeat(2) {
            try {
                return api.get(path, bearer, params)
            } catch (_: SocketException) {
            }
        }
        return api.get(path, bearer, params)
    }

    private suspend fun <T> read(
        path: String,
        params: Map<String, String>,
        parse: (JsonObject) -> T,
    ): PortalResult<T> {
        val result = call { get(path, it, params) }
        if (result !is PortalResult.Ok) return result.failure()
        val data = result.data.jObj("data") ?: return PortalResult.BadAnswer
        return PortalResult.Ok(parse(data))
    }

    private suspend fun <T> read(path: String, parse: (JsonObject) -> T): PortalResult<T> = read(path, emptyMap(), parse)

    @Suppress("UNCHECKED_CAST") // Every result but Ok is a PortalResult<Nothing>.
    private fun <T> PortalResult<*>.failure(): PortalResult<T> = this as PortalResult<T>

    private suspend fun call(
        signedIn: Boolean = true,
        block: suspend (bearer: String) -> Response<JsonElement>,
    ): PortalResult<JsonObject> = withContext(Dispatchers.IO) {
        val token = tokens.getToken()
        if (signedIn && token.isNullOrBlank()) return@withContext PortalResult.Expired
        try {
            val response = block("Bearer $token")
            if (signedIn && response.code() == 401) {
                if (tokens.getToken() == token) tokens.clear()
                return@withContext PortalResult.Expired
            }
            val body = response.body().jAsObj()
                ?: response.errorBody()?.string()?.let { runCatching { JsonParser.parseString(it).jAsObj() }.getOrNull() }
                ?: return@withContext PortalResult.BadAnswer
            if (response.isSuccessful && body.jBool("success")) PortalResult.Ok(body)
            else WebApi.messageOf(body).ifBlank { null }?.let { PortalResult.Refused(it) } ?: PortalResult.BadAnswer
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            // Gson's MalformedJsonException is an IOException too: a page, not an API.
            if (e is com.google.gson.stream.MalformedJsonException) PortalResult.BadAnswer else PortalResult.NoNetwork
        } catch (e: Exception) {
            PortalResult.BadAnswer
        }
    }
}

/** The customer payload nests whole responses: `{original: {data: {data: …}}}`. */
private fun JsonObject.nested(key: String): JsonObject? = jObj(key)?.jObj("original")?.jObj("data")

internal fun parseAccount(data: JsonObject): PortalAccount {
    val user = data.jObj("user") ?: JsonObject()
    val paid = data.nested("payments")?.jObj("data") ?: JsonObject()
    val counts = paid.jObj("summary") ?: JsonObject()
    return PortalAccount(
        profile = PortalProfile(
            name = user.jStr("name"),
            phone = user.jStr("mobile"),
            address = user.jStr("manual_address").ifBlank { user.jStr("address") },
            photoUrl = data.jStr("photo_url").ifBlank { null },
            coa4Id = user.jLong("coa4_id"),
        ),
        mustChangePassword = data.jBool("must_change_password"),
        counts = PortalCounts(
            total = counts.jInt("total_installments") ?: 0,
            paid = counts.jInt("paid_installments") ?: 0,
            due = counts.jInt("due_installments") ?: 0,
            overdue = counts.jInt("overdue_installments") ?: 0,
        ),
        earlyPaymentMessage = counts.jStr("early_discount_message"),
        installments = data.nested("installments")?.jArr("data")?.jObjects().orEmpty().map {
            PortalInstallment(
                invoiceNo = it.jStr("invoice_no"),
                number = it.jStr("installment_no"),
                dueDate = it.jStr("due_date"),
                amount = it.jNum("amount"),
                paid = it.jNum("paid_amount"),
                due = it.jNum("due_amount"),
                status = it.jStr("status"),
            )
        },
        // Newest first: the last payment is the one a customer looks for.
        payments = paid.jObjs("payments").map {
            PortalPayment(
                voucherNo = it.jObj("main_transaction")?.jStr("vr_no").orEmpty(),
                date = it.jStr("paid_at"),
                amount = it.jNum("amount"),
                installmentNo = it.jObj("installment")?.jStr("installment_no").orEmpty(),
            )
        }.sortedByDescending { it.date },
    )
}

internal fun parseStatement(data: JsonObject): PortalStatement {
    val sum = data.jObj("summary") ?: JsonObject()
    return PortalStatement(
        rows = data.jObjs("rows").map {
            PortalStatementRow(
                id = it.jLong("mtm_id") ?: 0,
                voucherNo = it.jStr("vr_no"),
                date = it.jStr("vr_date"),
                title = it.jStr("ledger_name"),
                remarks = it.jStr("remarks"),
                debit = it.jNum("debit"),
                credit = it.jNum("credit"),
                balance = it.jNum("balance"),
            )
        },
        branches = data.jObjs("branches").mapNotNull { b -> b.jLong("id")?.let { PortalBranch(it, b.jStr("name")) } },
        opening = sum.jNum("opening_balance"),
        debit = sum.jNum("total_debit"),
        credit = sum.jNum("total_credit"),
        closing = sum.jNum("closing_balance"),
    )
}

internal fun parseVoucher(data: JsonObject, customerAccount: Long?): PortalVoucher {
    val voucher = data.jObj("voucher") ?: JsonObject()
    val head = data.jObj("head") ?: JsonObject()
    val invoice = data.jObj("invoice")
    val isPurchase = invoice?.jStr("type") == "purchase"
    val master = invoice?.jObj("data")?.jObj(if (isPurchase) "purchase_master" else "sales_master")
    val items = master?.jObjs("details").orEmpty().map {
        val product = it.jObj("product")
        PortalVoucherItem(
            name = product?.jStr("name").orEmpty(),
            serial = it.jStr("serial_no"),
            quantity = it.jNum("quantity"),
            unit = product?.jObj("unit")?.jStr("name").orEmpty(),
            price = it.jNum(if (isPurchase) "purchase_price" else "sales_price"),
        )
    }
    // The customer's own side of the voucher says what it did to their account.
    val own = data.jObjs("lines").filter { customerAccount != null && it.jLong("coa4_id") == customerAccount }
    val debit = own.sumOf { it.jNum("debit") }
    val credit = own.sumOf { it.jNum("credit") }
    val billed = if (isPurchase) credit else debit
    val discount = master?.jNum("discount") ?: 0.0
    val goods = items.sumOf { it.total } - discount
    return PortalVoucher(
        company = data.jObj("company")?.jStr("name").orEmpty(),
        number = voucher.jStr("vr_no"),
        date = voucher.jStr("vr_date"),
        remarks = if (master != null) master.jStr("notes") else head.jStr("remarks"),
        amount = if (master != null) billed.takeIf { it > 0 } ?: goods else maxOf(debit, credit).takeIf { it > 0 } ?: head.jNum("amount"),
        items = items,
        discount = discount,
        otherCharges = if (master != null && billed > 0) (billed - goods).takeIf { it >= 0.01 } ?: 0.0 else 0.0,
        paidNow = if (master != null) (if (isPurchase) debit else credit) else 0.0,
    )
}
