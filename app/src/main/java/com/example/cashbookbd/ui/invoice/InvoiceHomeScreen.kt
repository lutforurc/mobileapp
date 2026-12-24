package com.example.cashbookbd.ui.invoice

import com.example.cashbookbd.ui.theme.muted
import com.example.cashbookbd.ui.theme.appColors
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.invoice.InvoiceItem
import com.example.cashbookbd.invoice.InvoiceMenu
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.SectionMenuList

/**
 * The "Invoice" parent section. Lists every invoice form the current user is
 * permitted to open (from [InvoiceMenu.visible]); each routes to its entry form.
 */
@Composable
fun InvoiceHomeScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val sessionManager = remember { ServiceLocator.provideSessionManager(context) }
    val sessionState by sessionManager.state.collectAsStateWithLifecycle()

    // A Tiles and Sanitary branch has its own Sales/Purchase screens. The flag
    // comes from `user/current-branch` as on the web, but the choice also reads
    // the branch's trade name from the settings already in hand — so it cannot
    // be missed by that one request (see TilesBranch).
    val branchApi = remember { ServiceLocator.provideWebApi(context.applicationContext) }
    var branchInfo by remember { mutableStateOf(CurrentBranchCache.value) }
    LaunchedEffect(sessionState.settings?.branchId) {
        branchInfo = CurrentBranchCache.load(branchApi, force = true)
    }
    val isTiles = TilesBranch.isTiles(sessionState.settings, branchInfo)

    // Branch Setup -> Forms Setup's Sales / Purchase choice. "Both — choose per
    // invoice" asks which form to open (web InvoiceWorkflowSwitch); Elegant or
    // Essential opens that form; Automatic keeps the trade's choice above.
    var variants by remember { mutableStateOf(InvoiceVariantCache.value) }
    LaunchedEffect(sessionState.settings?.branchId) {
        variants = InvoiceVariantCache.load(branchApi, sessionState.settings?.branchId, force = true)
    }
    // Branch Setup -> Company Scheme, read off get-settings (the session's modules as a fallback).
    val companyScheme = variants?.companyScheme
        ?: (sessionState.settings?.modulesOn?.contains("company_scheme") == true)
    fun opensTiles(preferred: String?): Boolean =
        if (preferred == null) isTiles
        else InvoiceWorkflow.useTiles(preferred, isTiles, sessionState.settings?.inventorySystemId, companyScheme = companyScheme)
    // Partner (web SalesIndex.tsx:131,144): Forms Setup's Partner, or an Electronics
    // branch on Automatic with Company Scheme on, sells on the Company Scheme form.
    fun salesRoute(): String =
        if (!opensTiles(variants?.sales) && InvoiceFormVariant.sales(
                variants?.sales.orEmpty(), isTiles, sessionState.settings?.inventorySystemId, companyScheme,
            ) == InvoiceFormKind.PARTNER
        ) COMPANY_SCHEME_SALE_ROUTE else workflowRoute("sales", opensTiles(variants?.sales))
    // The menu key ("sales" / "purchase") waiting on the workflow choice.
    var choosingFor by remember { mutableStateOf<String?>(null) }

    // The user's own inside-the-menu arrangement (the web's sidebar-sub).
    val menuPrefs = remember { ServiceLocator.provideMenuPreferencesRepository(context) }
    val subPrefs by menuPrefs.subState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { menuPrefs.refreshSub() }

    val items = com.example.cashbookbd.navigation.WebMenuIds.arrange(
        "invoice",
        InvoiceMenu.visible(
            sessionState.permissions,
            businessTypeId = sessionState.settings?.businessTypeId,
            deductStockOnDelivery = sessionState.settings?.deductStockOnDelivery == true,
            // Branch Setup's explicit choice wins; Automatic falls back to the trade (web).
            combinedVariant = sessionState.settings?.invoiceVariantCombined,
            isTiles = isTiles,
            settings = sessionState.settings,
        ),
        subPrefs,
    ) { it.key }

    AuthenticatedShell(
        title = com.example.cashbookbd.core.NavigationLabels.of("Invoice"),
        currentRoute = Routes.INVOICES,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = "You don't have access to any invoices.",
                    color = MaterialTheme.appColors.textMuted,
                    textAlign = TextAlign.Center,
                )
            }
            return@AuthenticatedShell
        }

        SectionMenuList(
            menuId = "invoice",
            items = items,
            keyOf = { it.key },
            arranged = com.example.cashbookbd.navigation.WebMenuIds.isArranged("invoice", subPrefs),
        ) { item ->
            InvoiceRowItem(
                item = item,
                onClick = {
                    val route = when (item.key) {
                        InvoiceMenu.COMBINED_KEY -> Routes.COMBINED_INVOICE
                        InvoiceMenu.TILES_COMBINED_KEY -> com.example.cashbookbd.navigation.ParityRoutes.TILES_COMBINED
                        InvoiceMenu.LABOUR_INVOICE_KEY -> Routes.LABOUR_INVOICE
                        InvoiceMenu.DELIVERY_KEY -> com.example.cashbookbd.navigation.ParityRoutes.delivery(null)
                        "purchaseImport" -> com.example.cashbookbd.navigation.ParityRoutes.PURCHASE_IMPORT
                        "salesImport" -> com.example.cashbookbd.navigation.ParityRoutes.SALES_IMPORT
                        // Both: ask which form (null route), else the one form.
                        "sales" -> if (variants?.salesBoth == true) null else salesRoute()
                        "purchase" -> if (variants?.purchaseBoth == true) null else workflowRoute(item.key, opensTiles(variants?.purchase))
                        // Forms Setup's Sales / Purchase Return: Elegant, or Automatic on a
                        // Tiles branch, opens the Tiles return; Standard the general one.
                        "salesReturn" -> if (variants?.returnOnTiles(sales = true, isTiles) ?: isTiles) com.example.cashbookbd.navigation.ParityRoutes.TILES_SALES_RETURN else Routes.invoiceView(item.key)
                        "purchaseReturn" -> if (variants?.returnOnTiles(sales = false, isTiles) ?: isTiles) com.example.cashbookbd.navigation.ParityRoutes.TILES_PURCHASE_RETURN else Routes.invoiceView(item.key)
                        else -> Routes.invoiceView(item.key)
                    }
                    if (route == null) {
                        choosingFor = item.key
                    } else {
                        navController.navigate(route)
                    }
                },
            )
        }
    }

    choosingFor?.let { key ->
        val preferred = if (key == "purchase") variants?.purchase else variants?.sales
        // The branch's own workflow is offered first (web: the switch opens on it).
        val first = InvoiceWorkflow.own(preferred.orEmpty(), isTiles, sessionState.settings?.inventorySystemId)
            ?: InvoiceWorkflow.forBranch(isTiles)
        InvoiceWorkflowChooser(
            first = first,
            onPick = { workflow ->
                choosingFor = null
                navController.navigate(workflowRoute(key, workflow == InvoiceWorkflow.TILES))
            },
            onDismiss = { choosingFor = null },
        )
    }
}

/** Sales / Purchase on the Tiles screen or on the app's own invoice form. */
private fun workflowRoute(key: String, tiles: Boolean): String = when {
    key == "sales" && tiles -> com.example.cashbookbd.navigation.ParityRoutes.TILES_SALES
    key == "purchase" && tiles -> com.example.cashbookbd.navigation.ParityRoutes.TILES_PURCHASE
    else -> Routes.invoiceView(key)
}

/**
 * The web's InvoiceWorkflowSwitch, asked before the form opens: the two
 * buttons are the two existing screens, unchanged. An existing invoice is
 * edited from its report, which reopens the form that wrote it.
 */
@Composable
private fun InvoiceWorkflowChooser(first: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val order = listOf(first) + listOf(InvoiceWorkflow.ORDER, InvoiceWorkflow.TILES).filter { it != first }
    com.example.cashbookbd.ui.components.AppDialog(
        title = "Invoice Form",
        confirmText = "Cancel",
        onConfirm = onDismiss,
        onDismiss = onDismiss,
        showDismiss = false,
    ) {
        Column {
            order.forEach { workflow ->
                com.example.cashbookbd.ui.components.MenuListRow(
                    title = InvoiceWorkflow.label(workflow),
                    subtitle = InvoiceWorkflow.variantLabel(workflow),
                    onClick = { onPick(workflow) },
                )
            }
            Text(
                text = "Switching starts a new invoice. Edit an existing one from its report.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.appColors.textMuted,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun InvoiceRowItem(item: InvoiceItem, onClick: () -> Unit) {
    com.example.cashbookbd.ui.components.MenuListRow(
        title = item.title,
        onClick = onClick,
        subtitle = if (!item.supported) "Coming soon" else null,
    )
}
