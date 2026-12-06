package com.example.cashbookbd.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.cashbookbd.lpg.LpgMenu
import com.example.cashbookbd.ui.common.PermissionGate
import com.example.cashbookbd.ui.lpg.LpgAdjustFormScreen
import com.example.cashbookbd.ui.lpg.LpgCylindersScreen
import com.example.cashbookbd.ui.lpg.LpgDashboardScreen
import com.example.cashbookbd.ui.lpg.LpgExchangeSettingsScreen
import com.example.cashbookbd.ui.lpg.LpgHomeScreen
import com.example.cashbookbd.ui.lpg.LpgOpeningStockScreen
import com.example.cashbookbd.ui.lpg.LpgOwedOpeningScreen
import com.example.cashbookbd.ui.lpg.LpgPurchaseFormScreen
import com.example.cashbookbd.ui.lpg.LpgReportScreen
import com.example.cashbookbd.ui.lpg.LpgSaleFormScreen
import com.example.cashbookbd.ui.lpg.LpgVoucherListScreen
import com.example.cashbookbd.ui.lpg.LpgVoucherViewScreen

/**
 * LPG Business (web 2026-12-06). Each destination is gated on the permission
 * its web route checks and on the branch's LPG Business module switch.
 */
fun NavGraphBuilder.lpgGraph(navController: NavHostController, backToLogin: () -> Unit) {
    val module = "lpg"
    val id = navArgument(LpgMenu.ARG_ID) { type = NavType.LongType }
    val kind = navArgument(LpgMenu.ARG_KIND) { type = NavType.StringType }

    composable(LpgMenu.ROUTE_HOME) {
        PermissionGate(module = module, anyOf = LpgMenu.PARENT_PERMISSIONS) { LpgHomeScreen(navController, backToLogin) }
    }
    composable(LpgMenu.ROUTE_DASHBOARD) { LpgGate(LpgMenu.PERM_VIEW) { LpgDashboardScreen(navController, backToLogin) } }
    composable(LpgMenu.ROUTE_CYLINDERS) { LpgGate(LpgMenu.PERM_SETUP) { LpgCylindersScreen(navController, backToLogin) } }
    composable(LpgMenu.ROUTE_EXCHANGE) { LpgGate(LpgMenu.PERM_SETUP) { LpgExchangeSettingsScreen(navController, backToLogin) } }
    composable(LpgMenu.ROUTE_OPENING) { LpgGate(LpgMenu.PERM_SETUP) { LpgOpeningStockScreen(navController, backToLogin) } }
    composable(LpgMenu.ROUTE_OWED_OPENING) { LpgGate(LpgMenu.PERM_ADJUST) { LpgOwedOpeningScreen(navController, backToLogin) } }
    composable(LpgMenu.ROUTE_SALE) { LpgGate(LpgMenu.PERM_SALE) { LpgSaleFormScreen(navController, backToLogin, null) } }
    composable(LpgMenu.ROUTE_SALE_EDIT, arguments = listOf(id)) { e ->
        LpgGate(LpgMenu.PERM_SALE) { LpgSaleFormScreen(navController, backToLogin, e.arguments?.getLong(LpgMenu.ARG_ID)) }
    }
    composable(LpgMenu.ROUTE_PURCHASE) { LpgGate(LpgMenu.PERM_PURCHASE) { LpgPurchaseFormScreen(navController, backToLogin, null) } }
    composable(LpgMenu.ROUTE_PURCHASE_EDIT, arguments = listOf(id)) { e ->
        LpgGate(LpgMenu.PERM_PURCHASE) { LpgPurchaseFormScreen(navController, backToLogin, e.arguments?.getLong(LpgMenu.ARG_ID)) }
    }
    composable(LpgMenu.ROUTE_ADJUST, arguments = listOf(kind)) { e ->
        LpgGate(LpgMenu.PERM_ADJUST) { LpgAdjustFormScreen(navController, backToLogin, e.arguments?.getString(LpgMenu.ARG_KIND).orEmpty(), null) }
    }
    composable(LpgMenu.ROUTE_ADJUST_EDIT, arguments = listOf(kind, id)) { e ->
        LpgGate(LpgMenu.PERM_ADJUST) {
            LpgAdjustFormScreen(navController, backToLogin, e.arguments?.getString(LpgMenu.ARG_KIND).orEmpty(), e.arguments?.getLong(LpgMenu.ARG_ID))
        }
    }
    composable(LpgMenu.ROUTE_VOUCHERS) { LpgGate(LpgMenu.PERM_VIEW) { LpgVoucherListScreen(navController, backToLogin) } }
    composable(LpgMenu.ROUTE_VOUCHER_VIEW, arguments = listOf(id)) { e ->
        LpgGate(LpgMenu.PERM_VIEW) { LpgVoucherViewScreen(navController, backToLogin, e.arguments?.getLong(LpgMenu.ARG_ID) ?: 0L) }
    }
    composable(LpgMenu.ROUTE_REPORT, arguments = listOf(kind)) { e ->
        LpgGate(LpgMenu.PERM_REPORT) { LpgReportScreen(navController, backToLogin, e.arguments?.getString(LpgMenu.ARG_KIND).orEmpty()) }
    }
}

@androidx.compose.runtime.Composable
private fun LpgGate(perm: String, content: @androidx.compose.runtime.Composable () -> Unit) =
    PermissionGate(module = "lpg", anyOf = listOf(perm), content = content)
