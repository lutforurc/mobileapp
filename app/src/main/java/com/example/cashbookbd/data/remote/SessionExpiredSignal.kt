package com.example.cashbookbd.data.remote

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * "The server no longer accepts this phone's token" — raised once by
 * [AuthInterceptor] on any 401, and handled once in AppNavigation (log out, go
 * to LOGIN). Same idea as [SubscriptionBlockSignal]: a screen that forgets to
 * plumb `sessionExpired` through its state still sends the user to login.
 *
 * The per-screen `isUnauthorized` handling stays as it was; both paths end in
 * the same logout, so whichever fires first wins and the other is a no-op.
 */
object SessionExpiredSignal {

    private val _expired = MutableStateFlow(false)

    val expired: StateFlow<Boolean> = _expired.asStateFlow()

    fun raise() {
        _expired.value = true
    }

    fun clear() {
        _expired.value = false
    }
}
