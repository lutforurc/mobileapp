package com.example.cashbookbd.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.cashbookbd.halkhata.HalkhataMenu
import com.example.cashbookbd.ui.common.PermissionGate
import com.example.cashbookbd.ui.halkhata.HalkhataFormScreen
import com.example.cashbookbd.ui.halkhata.HalkhataHomeScreen
import com.example.cashbookbd.ui.halkhata.HalkhataInviteScreen
import com.example.cashbookbd.ui.halkhata.HalkhataListScreen
import com.example.cashbookbd.ui.halkhata.HalkhataReportScreen

/**
 * Digital Halkhata (web 2026-12-28). Each destination is gated on the
 * permission its web route checks (App.tsx: view for the list and report,
 * manage for the form, send for the invitations) and on the branch's
 * Halkhata module switch.
 */
fun NavGraphBuilder.halkhataGraph(navController: NavHostController, backToLogin: () -> Unit) {
    val module = "halkhata"
    val id = listOf(navArgument(HalkhataMenu.ARG_ID) { type = NavType.LongType })

    composable(HalkhataMenu.ROUTE_HOME) {
        PermissionGate(module = module, anyOf = HalkhataMenu.PARENT_PERMISSIONS) { HalkhataHomeScreen(navController, backToLogin) }
    }
    composable(HalkhataMenu.ROUTE_LIST) {
        PermissionGate(module = module, anyOf = listOf(HalkhataMenu.PERM_VIEW)) { HalkhataListScreen(navController, backToLogin) }
    }
    composable(HalkhataMenu.ROUTE_NEW) {
        PermissionGate(module = module, anyOf = listOf(HalkhataMenu.PERM_MANAGE)) { HalkhataFormScreen(navController, null) }
    }
    composable(HalkhataMenu.ROUTE_EDIT, arguments = id) { entry ->
        PermissionGate(module = module, anyOf = listOf(HalkhataMenu.PERM_MANAGE)) {
            HalkhataFormScreen(navController, entry.arguments?.getLong(HalkhataMenu.ARG_ID))
        }
    }
    composable(HalkhataMenu.ROUTE_INVITE, arguments = id) { entry ->
        PermissionGate(module = module, anyOf = listOf(HalkhataMenu.PERM_SEND)) {
            HalkhataInviteScreen(navController, backToLogin, entry.arguments?.getLong(HalkhataMenu.ARG_ID) ?: 0L)
        }
    }
    composable(HalkhataMenu.ROUTE_REPORT, arguments = id) { entry ->
        PermissionGate(module = module, anyOf = listOf(HalkhataMenu.PERM_VIEW)) {
            HalkhataReportScreen(navController, backToLogin, entry.arguments?.getLong(HalkhataMenu.ARG_ID) ?: 0L)
        }
    }
}
