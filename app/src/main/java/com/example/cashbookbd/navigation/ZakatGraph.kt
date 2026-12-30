package com.example.cashbookbd.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.example.cashbookbd.ui.common.PermissionGate
import com.example.cashbookbd.ui.zakat.ZakatScreen
import com.example.cashbookbd.zakat.ZakatMenu

/** Zakat (web 2026-12-29): one screen, behind zakat.view and the branch's Zakat module switch. */
fun NavGraphBuilder.zakatGraph(navController: NavHostController, backToLogin: () -> Unit) {
    composable(ZakatMenu.ROUTE_REPORT) {
        PermissionGate(module = "zakat", anyOf = listOf(ZakatMenu.PERM_VIEW)) { ZakatScreen(navController, backToLogin) }
    }
}
