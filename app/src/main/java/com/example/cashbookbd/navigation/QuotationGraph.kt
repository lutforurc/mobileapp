package com.example.cashbookbd.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.cashbookbd.quotation.QuotationMenu
import com.example.cashbookbd.ui.common.PermissionGate
import com.example.cashbookbd.ui.quotation.QuotationConversionReportScreen
import com.example.cashbookbd.ui.quotation.QuotationCreateInvoiceScreen
import com.example.cashbookbd.ui.quotation.QuotationExpiringReportScreen
import com.example.cashbookbd.ui.quotation.QuotationFormScreen
import com.example.cashbookbd.ui.quotation.QuotationHomeScreen
import com.example.cashbookbd.ui.quotation.QuotationListScreen
import com.example.cashbookbd.ui.quotation.QuotationRegisterReportScreen
import com.example.cashbookbd.ui.quotation.QuotationSettingsScreen
import com.example.cashbookbd.ui.quotation.QuotationViewScreen

/**
 * Quotation (web f8c08eab). Each destination is gated on the permission its
 * web route checks (App.tsx) and on the branch's Quotation module switch.
 */
fun NavGraphBuilder.quotationGraph(navController: NavHostController, backToLogin: () -> Unit) {
    val module = "quotation"
    val id = listOf(navArgument(QuotationMenu.ARG_ID) { type = NavType.LongType })

    composable(QuotationMenu.ROUTE_HOME) {
        PermissionGate(module = module, anyOf = QuotationMenu.PARENT_PERMISSIONS) { QuotationHomeScreen(navController, backToLogin) }
    }
    composable(QuotationMenu.ROUTE_LIST) {
        PermissionGate(module = module, anyOf = listOf(QuotationMenu.PERM_VIEW)) { QuotationListScreen(navController, backToLogin) }
    }
    composable(QuotationMenu.ROUTE_VIEW, arguments = id) { entry ->
        PermissionGate(module = module, anyOf = listOf(QuotationMenu.PERM_VIEW)) {
            QuotationViewScreen(navController, backToLogin, entry.arguments?.getLong(QuotationMenu.ARG_ID) ?: 0L)
        }
    }
    composable(QuotationMenu.ROUTE_NEW) {
        PermissionGate(module = module, anyOf = listOf(QuotationMenu.PERM_CREATE)) { QuotationFormScreen(navController, null) }
    }
    composable(QuotationMenu.ROUTE_EDIT, arguments = id) { entry ->
        PermissionGate(module = module, anyOf = listOf(QuotationMenu.PERM_EDIT)) {
            QuotationFormScreen(navController, entry.arguments?.getLong(QuotationMenu.ARG_ID))
        }
    }
    composable(QuotationMenu.ROUTE_SETTINGS) {
        PermissionGate(module = module, anyOf = listOf(QuotationMenu.PERM_EDIT)) { QuotationSettingsScreen(navController, backToLogin) }
    }
    composable(QuotationMenu.ROUTE_REPORT_REGISTER) {
        PermissionGate(module = module, anyOf = listOf(QuotationMenu.PERM_REPORT)) { QuotationRegisterReportScreen(navController) }
    }
    composable(QuotationMenu.ROUTE_REPORT_CONVERSION) {
        PermissionGate(module = module, anyOf = listOf(QuotationMenu.PERM_REPORT)) { QuotationConversionReportScreen(navController) }
    }
    composable(QuotationMenu.ROUTE_REPORT_EXPIRING) {
        PermissionGate(module = module, anyOf = listOf(QuotationMenu.PERM_REPORT)) { QuotationExpiringReportScreen(navController) }
    }
    // Web: the button needs quotation.convert (so does the prefill API), and
    // the Sales form it opens needs sales.create behind the Invoice module.
    composable(QuotationMenu.ROUTE_CREATE_INVOICE, arguments = id) { entry ->
        PermissionGate(
            modules = listOf(module, "invoice"),
            allOf = listOf(QuotationMenu.PERM_CONVERT, "sales.create"),
        ) {
            QuotationCreateInvoiceScreen(navController, entry.arguments?.getLong(QuotationMenu.ARG_ID) ?: 0L)
        }
    }
}
