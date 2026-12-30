package com.example.cashbookbd.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.example.cashbookbd.R
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.invoice.InvoiceMenu
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.navigation.quickEntryRoute
import com.example.cashbookbd.session.Permissions
import com.example.cashbookbd.transaction.TransactionMenu
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.invoice.CurrentBranchCache
import com.example.cashbookbd.ui.invoice.TilesBranch

/**
 * The web's QuickActions: cash received / payment, sales, purchase and new
 * customer, one tap from the dashboard. Each button follows its menu entry's
 * own rule (InvoiceMenu / TransactionMenu.visible: permission + Forms Setup),
 * and opens the route the "New entry" sheet opens.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuickActions(navController: NavHostController) {
    val context = LocalContext.current
    val state by remember { ServiceLocator.provideSessionManager(context) }
        .state.collectAsStateWithLifecycle()
    var branchInfo by remember { mutableStateOf(CurrentBranchCache.value) }
    androidx.compose.runtime.LaunchedEffect(state.settings?.branchId) {
        branchInfo = CurrentBranchCache.load(ServiceLocator.provideWebApi(context.applicationContext))
    }
    val isTiles = TilesBranch.isTiles(state.settings, branchInfo)

    val txn = TransactionMenu.visible(state.permissions, state.settings).map { it.key }
    val inv = InvoiceMenu.visible(
        state.permissions,
        businessTypeId = state.settings?.businessTypeId,
        deductStockOnDelivery = state.settings?.deductStockOnDelivery == true,
        settings = state.settings,
    ).map { it.key }
    // Separate screen where the branch shows it, else the unified entry (web order).
    fun cash(separate: String, unified: String) = listOf(separate, unified).firstOrNull { it in txn }

    val received = cash("cashReceived", com.example.cashbookbd.hotel.HotelMenu.RECEIVED_ENTRY_KEY)
    val payment = cash("cashPayment", com.example.cashbookbd.hotel.HotelMenu.PAYMENT_ENTRY_KEY)
    val actions = listOfNotNull(
        received?.let { stringResource(R.string.dashboard_qa_cash_received) to quickEntryRoute(it, isTiles) },
        payment?.let { stringResource(R.string.dashboard_qa_cash_payment) to quickEntryRoute(it, isTiles) },
        if ("sales" in inv) stringResource(R.string.dashboard_qa_sales) to quickEntryRoute("sales", isTiles) else null,
        if ("purchase" in inv) stringResource(R.string.dashboard_qa_purchase) to quickEntryRoute("purchase", isTiles) else null,
        if (Permissions.hasAny(state.permissions, listOf("cs.view"))) {
            stringResource(R.string.dashboard_qa_new_customer) to Routes.CUSTOMER_ADD
        } else null,
    )
    if (actions.isEmpty()) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        actions.forEach { (label, route) ->
            // Each button in its own colour: money in green, money out red,
            // the rest the brand blue (the dashboard's dashTone rule, by route).
            val tone = dashTone(route)
            OutlinedButton(
                onClick = { navController.navigate(route) },
                border = BorderStroke(1.dp, tone.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = tone.copy(alpha = 0.10f),
                    contentColor = tone,
                ),
            ) { Text(label, color = tone, fontWeight = FontWeight.SemiBold) }
        }
    }
}
