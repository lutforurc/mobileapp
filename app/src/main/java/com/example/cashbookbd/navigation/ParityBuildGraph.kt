package com.example.cashbookbd.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.cashbookbd.inventory.InventoryForms
import com.example.cashbookbd.ui.common.PermissionGate
import com.example.cashbookbd.ui.inventory.BRANCH_ISSUE_EDIT_ROUTE
import com.example.cashbookbd.ui.inventory.BRANCH_RECEIVE_AGAINST_ROUTE
import com.example.cashbookbd.ui.inventory.InventoryMovementScreen
import com.example.cashbookbd.ui.orders.AddOrderScreen
import com.example.cashbookbd.ui.products.AddBrandScreen
import com.example.cashbookbd.ui.products.AddCategoryScreen
import com.example.cashbookbd.ui.products.AddUnitScreen
import com.example.cashbookbd.ui.reports.openReport

/**
 * Routes of the 2026-12 web parity build: the edit modes of forms that only
 * created before, and the Company Scheme sale form. Each gate is the one the
 * web route (or its Add twin) checks.
 */
fun NavGraphBuilder.parityBuildGraph(
    navController: NavHostController,
    backToLogin: () -> Unit,
) {
    composable("company-scheme/sale?vrNo={vrNo}", arguments = listOf(navArgument("vrNo") {
        type = NavType.StringType
        nullable = true
        defaultValue = null
    })) { entry ->
        PermissionGate(module = "company_scheme", anyOf = listOf("sales.create", "sales.edit")) {
            com.example.cashbookbd.ui.companyscheme.CompanySchemeSaleScreen(
                navController = navController,
                onLogout = backToLogin,
                vrNo = entry.arguments?.getString("vrNo")?.ifBlank { null },
            )
        }
    }
    composable("orders/edit/{id}") { entry ->
        PermissionGate(anyOf = listOf("order.view")) {
            AddOrderScreen(navController = navController, onLogout = backToLogin, orderId = entry.arguments?.getString("id"))
        }
    }
    composable("material-issue/edit/{id}") { entry ->
        PermissionGate(module = "branch-transfer", anyOf = listOf("material.issue.create")) {
            InventoryMovementScreen(
                formKey = InventoryForms.materialIssue.key, navController = navController, onLogout = backToLogin,
                editId = entry.arguments?.getString("id")?.toLongOrNull(),
            )
        }
    }
    composable("$BRANCH_ISSUE_EDIT_ROUTE/{id}") { entry ->
        PermissionGate(module = "branch-transfer", anyOf = listOf("branch.issue.create")) {
            InventoryMovementScreen(
                formKey = InventoryForms.branchIssue.key, navController = navController, onLogout = backToLogin,
                editId = entry.arguments?.getString("id")?.toLongOrNull(),
            )
        }
    }
    composable("$BRANCH_RECEIVE_AGAINST_ROUTE/{id}") { entry ->
        PermissionGate(module = "branch-transfer", anyOf = listOf("branch.received.create")) {
            InventoryMovementScreen(
                formKey = InventoryForms.branchReceive.key, navController = navController, onLogout = backToLogin,
                sourceTransferId = entry.arguments?.getString("id")?.toLongOrNull(),
            )
        }
    }
    composable("products/brand/edit/{id}") { entry ->
        PermissionGate(anyOf = listOf("brand.list")) {
            AddBrandScreen(navController = navController, onLogout = backToLogin, brandId = entry.arguments?.getString("id"))
        }
    }
    composable("products/category/edit/{id}") { entry ->
        PermissionGate(anyOf = listOf("category.view")) {
            AddCategoryScreen(navController = navController, onLogout = backToLogin, categoryId = entry.arguments?.getString("id"))
        }
    }
    composable("products/unit/edit/{id}") { entry ->
        PermissionGate(anyOf = listOf("product.unit")) {
            AddUnitScreen(navController = navController, onLogout = backToLogin, unitId = entry.arguments?.getString("id"))
        }
    }
    composable("coa-l4/form?id={id}", arguments = listOf(navArgument("id") {
        type = NavType.StringType
        nullable = true
        defaultValue = null
    })) { entry ->
        PermissionGate(anyOf = listOf("coa.l4.view")) {
            com.example.cashbookbd.ui.coa.AddCoaL4Screen(
                navController = navController,
                onLogout = backToLogin,
                coaId = entry.arguments?.getString("id")?.takeIf { it.isNotBlank() },
            )
        }
    }
    composable(com.example.cashbookbd.ui.search.ROUTE_GLOBAL_SEARCH) {
        com.example.cashbookbd.ui.search.GlobalSearchScreen(
            navController = navController,
            onLogout = backToLogin,
            openReport = { report -> navController.openReport(report) },
        )
    }
    // MORE_ROUTES
}
