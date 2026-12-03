package com.example.cashbookbd.data.repository

import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.ServerConfig
import com.example.cashbookbd.data.remote.ApiService
import com.example.cashbookbd.ui.reports.model.BankBookReport
import com.example.cashbookbd.ui.reports.model.BranchList
import com.example.cashbookbd.ui.reports.model.CashBookReport
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.reports.model.toBankBookRow
import com.example.cashbookbd.ui.reports.model.toBranchOption
import com.example.cashbookbd.ui.reports.model.toCashBookRow
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Backs the report screens. Maps every outcome to a [Resource] and flags a 401
 * via [Resource.Error.isUnauthorized] so the UI can force re-login.
 */
class ReportRepository(
    private val api: ApiService,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    /** The signed-in user's own branch — listed first, so it is every picker's default. */
    private val ownBranchId: () -> Long? = { null },
    /**
     * The signed-in user's branch type (`branch_types_id`; 1 = Head Office),
     * or null while settings are still loading.
     */
    private val ownBranchTypeId: () -> Int? = { null },
) {

    companion object {
        private const val HTTP_UNAUTHORIZED = 401

        /** `branch_types_id` of a Head Office branch. */
        const val HEAD_OFFICE_BRANCH_TYPE = 1

        /**
         * How long a branch list is reused. Short on purpose: the list carries
         * the server's business date, which another user's day close moves.
         */
        private const val BRANCH_CACHE_TTL_NANOS = 2 * 60 * 1_000_000_000L

        private data class BranchKey(
            val server: String,
            val ownBranchId: Long,
            val ownBranchTypeId: Int?,
            val ownCompany: Boolean,
        )

        private class BranchEntry(val at: Long, val list: BranchList)

        private val branchCache = ConcurrentHashMap<BranchKey, BranchEntry>()

        /** Bumped by [clearBranchCache] so a request already in flight cannot refill it. */
        private val branchCacheGeneration = AtomicInteger()

        /**
         * Forgets every cached branch list. Call on logout, on a successful
         * login, after a day close and after a branch is added or edited.
         */
        @JvmStatic
        fun clearBranchCache() {
            branchCacheGeneration.incrementAndGet()
            branchCache.clear()
        }
    }

    /**
     * @param ownCompany keeps the list inside the caller's own company even for
     * a privileged user. Reports ask for it by default: a user must only be
     * offered the branches of the company they are working in, so a branch
     * picker can never list another company's branches (see the report "Select
     * Branch" dropdown). The transfer forms ask for the same narrower list.
     */
    suspend fun getBranches(ownCompany: Boolean = true): Resource<BranchList> = withContext(ioDispatcher) {
        // Dozens of screens ask for this list on open; it is reused briefly
        // instead of hitting the network each time. The key holds the server and
        // the signed-in user's own branch, and nothing is cached while that is
        // unknown (signed out / settings loading), so a list never crosses to
        // another server or branch. Sign-out must still call [clearBranchCache]:
        // two users of the same branch can be sent different lists.
        val key = ownBranchId()?.let {
            BranchKey(ServerConfig.currentBaseUrl, it, ownBranchTypeId(), ownCompany)
        }
        val generation = branchCacheGeneration.get()
        if (key != null) {
            branchCache[key]?.let { hit ->
                if (System.nanoTime() - hit.at < BRANCH_CACHE_TTL_NANOS) {
                    return@withContext Resource.Success(hit.list)
                }
            }
        }
        val result = fetchBranches(ownCompany)
        if (key != null && result is Resource.Success && generation == branchCacheGeneration.get()) {
            branchCache[key] = BranchEntry(System.nanoTime(), result.data)
            // A clear that landed between the check and the put wins.
            if (generation != branchCacheGeneration.get()) branchCache.remove(key)
        }
        result
    }

    private suspend fun fetchBranches(ownCompany: Boolean): Resource<BranchList> =
        safeCall {
            val response = api.getBranches(if (ownCompany) "1" else null)
            response.unauthorizedOrNull()?.let { return@safeCall it }

            if (!response.isSuccessful) {
                return@safeCall Resource.Error("Server error (${response.code()}). Please try again later.")
            }
            val body = response.body()
                ?: return@safeCall Resource.Error("Invalid response from server.")
            if (!body.success) {
                return@safeCall Resource.Error(body.message?.ifBlank { null } ?: "Couldn't load branches.")
            }

            val payload = body.data?.payload
            // The server already narrows the list (all branches for Head Office,
            // only the user's own otherwise). The user's own branch goes first,
            // so every screen that preselects the first branch defaults to it,
            // as the web does with setBranchId(user.branch_id).
            val own = ownBranchId()
            val all = payload?.items.orEmpty().mapNotNull { it.toBranchOption() }
            // Branch dropdown rule: a Head Office user picks from every branch
            // of the company; anyone else sees only their own branch. The API
            // applies the same rule, but it also widens the list for Super
            // Admins and older servers may not narrow it at all, so the phone
            // holds the line itself. Skipped while the branch type is unknown
            // (settings not loaded) or the own branch is missing from the
            // list, so a picker is never left empty.
            val headOffice = ownBranchTypeId()?.let { it == HEAD_OFFICE_BRANCH_TYPE }
            val scoped = if (headOffice == false && own != null && all.any { it.id == own }) {
                all.filter { it.id == own }
            } else {
                all
            }
            val branches = scoped.sortedByDescending { it.id == own }
            // Backend's current business date (dd/MM/yyyy) — used as the default range.
            val transactionDate = SimpleDate.fromDisplay(payload?.transactionDate)
            Resource.Success(BranchList(branches = branches, transactionDate = transactionDate))
        }

    suspend fun getCashBook(
        branchId: Long,
        startDate: String,
        endDate: String,
    ): Resource<CashBookReport> = withContext(ioDispatcher) {
        safeCall {
            val response = api.getCashBook(branchId, startDate, endDate)
            response.unauthorizedOrNull()?.let { return@safeCall it }

            // The backend returns notFound() (success=false) when there are no
            // rows — surface that as an empty report rather than an error.
            if (response.code() == 404) {
                return@safeCall Resource.Success(CashBookReport(emptyList()))
            }
            if (!response.isSuccessful) {
                return@safeCall Resource.Error("Server error (${response.code()}). Please try again later.")
            }
            val body = response.body()
                ?: return@safeCall Resource.Error("Invalid response from server.")
            if (!body.success) {
                return@safeCall Resource.Success(CashBookReport(emptyList()))
            }

            val rows = body.data?.rows.orEmpty().map { it.toCashBookRow() }
            Resource.Success(CashBookReport(rows))
        }
    }

    /** The bank-side twin of [getCashBook]; [startDate]/[endDate] are yyyy-MM-dd. */
    suspend fun getBankBook(
        branchId: Long,
        startDate: String,
        endDate: String,
    ): Resource<BankBookReport> = withContext(ioDispatcher) {
        safeCall {
            val response = api.getBankBook(branchId, startDate, endDate)
            response.unauthorizedOrNull()?.let { return@safeCall it }

            // notFound() answers 200 with success=false when the period is
            // empty, so both it and a real 404 mean "no rows", not an error.
            if (response.code() == 404) {
                return@safeCall Resource.Success(BankBookReport(emptyList()))
            }
            if (!response.isSuccessful) {
                return@safeCall Resource.Error("Server error (${response.code()}). Please try again later.")
            }
            val body = response.body()
                ?: return@safeCall Resource.Error("Invalid response from server.")
            if (!body.success) {
                return@safeCall Resource.Success(BankBookReport(emptyList()))
            }

            val rows = body.data?.rows.orEmpty().map { it.toBankBookRow() }
            Resource.Success(BankBookReport(rows))
        }
    }

    /** Shared 401 check for a Retrofit [retrofit2.Response]. */
    private fun retrofit2.Response<*>.unauthorizedOrNull(): Resource.Error? =
        if (code() == HTTP_UNAUTHORIZED) {
            Resource.Error("Your session has expired. Please log in again.", isUnauthorized = true)
        } else {
            null
        }

    private inline fun <T> safeCall(block: () -> Resource<T>): Resource<T> = try {
        block()
    } catch (e: IOException) {
        Resource.Error("No internet connection. Please check your network and try again.")
    } catch (e: HttpException) {
        if (e.code() == HTTP_UNAUTHORIZED) {
            Resource.Error("Your session has expired. Please log in again.", isUnauthorized = true)
        } else {
            Resource.Error("Server error (${e.code()}). Please try again later.")
        }
    } catch (e: Exception) {
        Resource.Error("Something went wrong. Please try again.")
    }
}
