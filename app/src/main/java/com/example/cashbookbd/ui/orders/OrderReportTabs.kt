package com.example.cashbookbd.ui.orders

import com.example.cashbookbd.ui.components.AppTab
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.cashbookbd.navigation.Routes

/**
 * The five Order screens as one page's tabs, mirroring the web's `ORDER_TABS`
 * (Orders / Order With Transaction / Average Price / Undelivery / Delivery
 * History). Each is still its own route, so a back press, a deep link and the
 * drawer highlight behave the way they always did.
 */
enum class OrderReportTab(val label: String, val route: String) {
    ORDERS("Orders", Routes.appListView("orders")),
    WITH_TRANSACTION("Transaction", Routes.ORDER_WITH_TRANSACTION),
    AVERAGE_PRICE("Avg. Price", Routes.AVERAGE_PRICE),
    UNDELIVERY("Pending Deliveries", Routes.ORDER_UNDELIVERY),
    DELIVERY_HISTORY("Delivery History", Routes.ORDER_DELIVERY_HISTORY),
}

@Composable
fun OrderReportTabs(
    navController: NavHostController,
    selected: OrderReportTab,
) {
    val tabs = OrderReportTab.entries
    PrimaryScrollableTabRow(
        selectedTabIndex = tabs.indexOf(selected),
        edgePadding = 8.dp,
    ) {
        tabs.forEach { tab ->
            AppTab(
                selected = tab == selected,
                onClick = {
                    if (tab != selected) {
                        navController.navigate(tab.route) {
                            popUpTo(selected.route) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                },
                text = { Text(tab.label) },
            )
        }
    }
}
