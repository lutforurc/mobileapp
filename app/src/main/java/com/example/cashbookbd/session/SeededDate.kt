package com.example.cashbookbd.session

import com.example.cashbookbd.data.repository.SessionRepository
import com.example.cashbookbd.ui.reports.model.SimpleDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * A form date that starts on the branch's transaction date.
 *
 * A cold start draws from the CACHED settings while get-settings refreshes, so
 * the date a screen seeds itself with may be yesterday's. This keeps such a
 * date honest:
 *  - [follow] moves the form to the fresh date when it arrives — but only while
 *    the date is still the seeded one ([seeded]); a date the user picked, or one
 *    loaded from a saved record, is never touched;
 *  - [problemBeforeSave] refuses a save until the server has confirmed the
 *    settings, and stops once more if confirming just moved the date, so
 *    nothing is ever posted under a date the user has not seen.
 */
class SeededDate(private val session: SessionRepository) {

    /** The branch's transaction date as last known (the device's day if none). */
    var today: SimpleDate = SimpleDate.fromDisplay(session.transactionDate) ?: SimpleDate.today()
        private set

    /**
     * True while the form's date is the one seeded from [today]. The owner sets
     * it false when the user picks a date or a saved record is loaded, and true
     * again when the form is reset to [today].
     */
    var seeded: Boolean = true

    private var onMoved: (SimpleDate) -> Unit = {}

    /** Start following the session; [onMoved] puts a new date into the form. */
    fun follow(scope: CoroutineScope, onMoved: (SimpleDate) -> Unit) {
        this.onMoved = onMoved
        scope.launch { session.transactionDates.collect { sync() } }
    }

    /** True when the form's date was just moved to a new transaction date. */
    private fun sync(): Boolean {
        val fresh = SimpleDate.fromDisplay(session.transactionDate) ?: return false
        if (fresh == today) return false
        today = fresh
        if (!seeded) return false
        onMoved(fresh)
        return true
    }

    /** Call first in a save. Null = go ahead; otherwise the reason to show, and do not save. */
    suspend fun problemBeforeSave(): String? = when {
        !session.confirmFresh() -> SessionRepository.UNCONFIRMED_DATE_MESSAGE
        sync() -> "The transaction date is now ${today.toDisplay()}. Check the entry and save again."
        else -> null
    }
}
