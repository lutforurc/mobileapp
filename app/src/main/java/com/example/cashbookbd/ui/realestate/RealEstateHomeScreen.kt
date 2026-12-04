package com.example.cashbookbd.ui.realestate

import com.example.cashbookbd.ui.theme.muted
import com.example.cashbookbd.ui.theme.appColors
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.example.cashbookbd.ui.components.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.example.cashbookbd.applist.AppLists
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.SectionMenuList
import com.example.cashbookbd.realestate.RealEstateItem
import com.example.cashbookbd.realestate.RealEstateMenu

/**
 * The "Real Estate" parent section (business type 9 branches). Lists every
 * screen the user is permitted to open (from [RealEstateMenu.visible]); master
 * lists ride the shared list engine, the sales flow has native screens.
 */
@Composable
fun RealEstateHomeScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val sessionManager = remember { ServiceLocator.provideSessionManager(context) }
    val sessionState by sessionManager.state.collectAsStateWithLifecycle()

    // The user's own inside-the-menu arrangement (the web's sidebar-sub).
    val menuPrefs = remember { ServiceLocator.provideMenuPreferencesRepository(context) }
    val subPrefs by menuPrefs.subState.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(Unit) { menuPrefs.refreshSub() }

    val items = com.example.cashbookbd.navigation.WebMenuIds.arrange(
        "real-estate", RealEstateMenu.visible(sessionState.permissions), subPrefs,
    ) { it.key }

    AuthenticatedShell(
        title = "Real Estate",
        currentRoute = Routes.REAL_ESTATE,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = "You don't have access to any real estate screens.",
                    color = MaterialTheme.appColors.textOnScreenMuted,
                    textAlign = TextAlign.Center,
                )
            }
            return@AuthenticatedShell
        }

        SectionMenuList(
            menuId = "real-estate",
            items = items,
            keyOf = { it.key },
            arranged = com.example.cashbookbd.navigation.WebMenuIds.isArranged("real-estate", subPrefs),
        ) { item ->
            RealEstateRowItem(
                item = item,
                onClick = {
                    val route = when {
                        item.key == RealEstateMenu.UNIT_SALES_KEY -> Routes.UNIT_SALE
                        item.key == RealEstateMenu.SOLD_UNITS_KEY -> Routes.SOLD_UNITS
                        item.key == RealEstateMenu.INSTALLMENT_CREATE_KEY -> Routes.RE_INSTALLMENT_CREATE
                        item.key == RealEstateMenu.FLAT_LAYOUT_KEY -> Routes.FLAT_LAYOUT
                        item.key == RealEstateMenu.PROJECT_EXPENSE_KEY -> Routes.PROJECT_EXPENSE
                        item.key == RealEstateMenu.PROJECT_PURCHASE_KEY -> Routes.PROJECT_PURCHASE
                        item.key == RealEstateMenu.PROJECT_LABOUR_KEY -> Routes.PROJECT_LABOUR
                        item.key == RealEstateMenu.PROJECT_INCOME_KEY -> Routes.PROJECT_INCOME
                        item.key == RealEstateMenu.PROJECT_SUMMARY_KEY -> Routes.PROJECT_SUMMARY
                        item.key == RealEstateMenu.PROJECT_COST_REPORT_KEY -> Routes.PROJECT_COST_REPORT
                        item.key == RealEstateMenu.PROJECT_INCOME_REPORT_KEY -> Routes.PROJECT_INCOME_REPORT
                        item.key == RealEstateMenu.SALES_SUMMARY_KEY -> Routes.SALES_SUMMARY
                        item.key == RealEstateMenu.BANK_EXPENSE_KEY -> Routes.PROJECT_BANK_EXPENSE
                        item.key == RealEstateMenu.BUYER_DUES_KEY -> Routes.BUYER_DUES
                        item.key == RealEstateMenu.UNIT_HANDOVER_KEY -> Routes.UNIT_HANDOVER
                        item.key == RealEstateMenu.FITTING_TEMPLATES_KEY -> Routes.FITTING_TEMPLATES
                        item.key == RealEstateMenu.UNIT_FITTINGS_KEY -> Routes.UNIT_FITTINGS
                        AppLists.byKey(item.key) != null -> Routes.appListView(item.key)
                        else -> return@RealEstateRowItem
                    }
                    navController.navigate(route)
                },
            )
        }
    }
}

@Composable
private fun RealEstateRowItem(item: RealEstateItem, onClick: () -> Unit) {
    com.example.cashbookbd.ui.components.MenuListRow(title = item.title, onClick = onClick)
}
