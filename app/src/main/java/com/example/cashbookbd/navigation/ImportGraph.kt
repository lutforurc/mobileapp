package com.example.cashbookbd.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.cashbookbd.importmgmt.ImportMenu
import com.example.cashbookbd.ui.common.PermissionGate
import com.example.cashbookbd.ui.help.HELP_ROUTE
import com.example.cashbookbd.ui.help.HelpScreen
import com.example.cashbookbd.ui.importmgmt.EstimateVsActualScreen
import com.example.cashbookbd.ui.importmgmt.ImportDashboardScreen
import com.example.cashbookbd.ui.importmgmt.ImportFileStagesScreen
import com.example.cashbookbd.ui.importmgmt.ImportHomeScreen
import com.example.cashbookbd.ui.importmgmt.ImportSettingsScreen
import com.example.cashbookbd.ui.importmgmt.LandedCostSheetScreen

/**
 * Import Management (web 62b0b2a3) and Help. Lists and the five generic
 * reports use the shared list/report routes; each destination here is gated
 * on the permission its web route checks.
 */
fun NavGraphBuilder.importGraph(navController: NavHostController, backToLogin: () -> Unit) {
    composable(ImportMenu.ROUTE_HOME) {
        PermissionGate(module = "import", anyOf = ImportMenu.PARENT_PERMISSIONS) { ImportHomeScreen(navController, backToLogin) }
    }
    composable(ImportMenu.ROUTE_DASHBOARD) {
        PermissionGate(module = "import", anyOf = listOf(ImportMenu.PERM_VIEW)) { ImportDashboardScreen(navController, backToLogin) }
    }
    composable(ImportMenu.ROUTE_SETTINGS) {
        PermissionGate(module = "import", anyOf = listOf(ImportMenu.PERM_SETUP)) { ImportSettingsScreen(navController, backToLogin) }
    }
    composable(ImportMenu.ROUTE_ESTIMATE) {
        PermissionGate(module = "import", anyOf = listOf(ImportMenu.PERM_REPORT)) { EstimateVsActualScreen(navController, backToLogin) }
    }
    composable(ImportMenu.ROUTE_LANDED_COST) {
        PermissionGate(module = "import", anyOf = listOf(ImportMenu.PERM_REPORT)) { LandedCostSheetScreen(navController, backToLogin) }
    }
    composable(
        ImportMenu.ROUTE_LANDED_COST_FILE,
        arguments = listOf(
            navArgument(ImportMenu.ARG_FILE_ID) { type = NavType.StringType },
            navArgument(ImportMenu.ARG_FILE_NO) { type = NavType.StringType },
        ),
    ) { entry ->
        PermissionGate(module = "import", anyOf = listOf(ImportMenu.PERM_REPORT)) {
            LandedCostSheetScreen(
                navController, backToLogin,
                initialFileId = entry.arguments?.getString(ImportMenu.ARG_FILE_ID)?.toLongOrNull(),
                initialFileNo = entry.arguments?.getString(ImportMenu.ARG_FILE_NO).orEmpty(),
            )
        }
    }
    composable(
        ImportMenu.ROUTE_FILE_STAGES_FILE,
        arguments = listOf(
            navArgument(ImportMenu.ARG_FILE_ID) { type = NavType.StringType },
            navArgument(ImportMenu.ARG_FILE_NO) { type = NavType.StringType },
        ),
    ) { entry ->
        PermissionGate(module = "import", anyOf = listOf(ImportMenu.PERM_REPORT, ImportMenu.PERM_VIEW)) {
            ImportFileStagesScreen(
                navController, backToLogin,
                fileId = entry.arguments?.getString(ImportMenu.ARG_FILE_ID)?.toLongOrNull() ?: 0L,
                fileNo = entry.arguments?.getString(ImportMenu.ARG_FILE_NO).orEmpty(),
            )
        }
    }
    // Help: help.view (web 2026-11-11, seeded onto every role).
    composable(HELP_ROUTE) {
        PermissionGate(module = "help", anyOf = listOf("help.view")) { HelpScreen(navController, backToLogin) }
    }
}
