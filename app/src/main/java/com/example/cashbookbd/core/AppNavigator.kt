package com.example.cashbookbd.core

/**
 * The one way for code with no NavController of its own -- a popup shared by
 * every screen -- to open a route. AppNavigation sets [navigate] once its
 * controller exists; until then, and after it leaves, a call does nothing.
 */
object AppNavigator {
    @Volatile
    var navigate: ((String) -> Unit)? = null

    fun open(route: String) {
        navigate?.invoke(route)
    }
}
