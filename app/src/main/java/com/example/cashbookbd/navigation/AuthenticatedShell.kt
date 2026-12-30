package com.example.cashbookbd.navigation

import com.example.cashbookbd.ui.theme.AppFontWeight
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.layout.boundsInWindow
import com.example.cashbookbd.ui.components.LocalPageBounds
import androidx.compose.ui.geometry.Rect
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.filled.DirectionsBoat
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.HelpCenter
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.example.cashbookbd.admin.AdminMenu
import com.example.cashbookbd.customer.CustomerMenu
import com.example.cashbookbd.hotel.HotelMenu
import com.example.cashbookbd.hrm.HrmMenu
import com.example.cashbookbd.products.ProductsMenu
import com.example.cashbookbd.core.jRows
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.core.AppLanguage
import com.example.cashbookbd.core.NavigationLabels
import com.example.cashbookbd.core.applyLanguageChoice
import com.example.cashbookbd.data.repository.applyMenuOrder
import com.example.cashbookbd.data.repository.isMenuDivider
import com.example.cashbookbd.data.repository.menuDividerLabel
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.invoice.InvoiceMenu
import com.example.cashbookbd.realestate.RealEstateMenu
import com.example.cashbookbd.requisition.RequisitionMenu
import com.example.cashbookbd.report.ReportMenu
import com.example.cashbookbd.transaction.TransactionMenu
import com.example.cashbookbd.vrsettings.VrSettingsMenu
import com.example.cashbookbd.ui.theme.SheetShape
import com.example.cashbookbd.ui.theme.ControlShape
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.asTint
import com.example.cashbookbd.ui.components.MenuIconWell
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.outlined.AddCircle
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalDensity
import com.example.cashbookbd.ui.components.AccountMenu
import com.example.cashbookbd.ui.components.InAppMessageOverlay
import com.example.cashbookbd.ui.components.NotificationBell
import com.example.cashbookbd.R
import com.example.cashbookbd.ui.components.accountMenuItems
import com.example.cashbookbd.ui.theme.ThemeMode
import com.example.cashbookbd.ui.theme.brand
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.layout.size
import kotlinx.coroutines.launch

/**
 * Maps a notification's web target path to a mobile route, or null when the app
 * has no screen for it (the item then just opens/reads without navigating). More
 * mappings can be added as those screens land on mobile.
 */
private fun notificationRoute(to: String): String? = when {
    to.startsWith("/reports/due-installments") -> Routes.reportView("dueInstallments")
    to.startsWith("/subscription/my-plan") -> Routes.SUBSCRIPTION_MY_PLAN
    else -> null
}

/**
 * Shared chrome for every authenticated screen: a navigation drawer plus a top
 * bar with a hamburger button, screen [title] and optional [actions]. Each
 * screen supplies its own [currentRoute] (for drawer highlighting) and body via
 * [content].
 */
@Composable
fun AuthenticatedShell(
    title: String,
    currentRoute: String,
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable () -> Unit,
) {
    val drawerState = androidx.compose.material3.rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val context = LocalContext.current
    val sessionManager = remember { ServiceLocator.provideSessionManager(context) }
    val sessionState by sessionManager.state.collectAsStateWithLifecycle()

    // The in-app notification center, shared app-wide so the badge is consistent
    // on every screen. Loads once, then refreshes when the bell is opened.
    val notificationCenter = remember { ServiceLocator.provideNotificationCenter(context) }
    val notificationState by notificationCenter.state.collectAsStateWithLifecycle()
    LaunchedEffect(sessionState.permissions) {
        notificationCenter.ensureLoaded(sessionState.permissions)
    }

    // Admin-authored pop-up campaigns. Fetched once per process — on a phone the
    // app opening and the session starting are the same moment — then played one
    // at a time over whatever screen is on top.
    val inAppMessages = remember { ServiceLocator.provideInAppMessageManager(context) }
    val inAppState by inAppMessages.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { inAppMessages.ensureLoaded() }
    // The branch's own facts (one read per session, cached): they say whether
    // this is a Tiles and Sanitary shop, where products read "CODE - NAME".
    LaunchedEffect(Unit) {
        com.example.cashbookbd.ui.invoice.CurrentBranchCache.load(ServiceLocator.provideWebApi(context))
    }

    // The single "Reports" section: any report its own menu lists.
    val canReports = com.example.cashbookbd.ui.reports.reportsMenuItems(sessionState.permissions, sessionState.settings?.businessTypeId, sessionState.settings).isNotEmpty()
    // The web's separate Financial Statement menu.
    val canFinancial = com.example.cashbookbd.session.Permissions.hasAny(
        sessionState.permissions,
        com.example.cashbookbd.ui.reports.FINANCIAL_PARENT_PERMISSIONS,
    )
    // The "Transaction" section is shown when the user has any transaction permission.
    val canTransactions = TransactionMenu.hasParentAccess(sessionState.permissions, sessionState.settings)
    // The "Invoice" section is shown when the user has any invoice permission.
    val canInvoices = InvoiceMenu.hasParentAccess(sessionState.permissions, sessionState.settings) &&
        com.example.cashbookbd.session.MenuPermissions.isModuleOn(sessionState.settings, "invoice")
    // The "VR Settings" section is shown when the user has any voucher-settings permission.
    val canVrSettings = VrSettingsMenu.hasParentAccess(sessionState.permissions)
    // The "Admin" section is shown when the user has any admin permission.
    val canAdmin = AdminMenu.hasParentAccess(sessionState.permissions)
    // Server Management: the owner's admin host only (server verdict).
    val canServerManagement = sessionState.settings?.isTenantAdmin == true
    // The "HRM" section is shown when the user has any HRM permission.
    val canHrm = HrmMenu.hasParentAccess(sessionState.permissions) && com.example.cashbookbd.session.MenuPermissions.isModuleOn(sessionState.settings, "hrm")
    // The "Requisition" section is shown when the user has any requisition permission.
    val canRequisition = RequisitionMenu.hasParentAccess(sessionState.permissions) && com.example.cashbookbd.session.MenuPermissions.isModuleOn(sessionState.settings, "requisition")
    // "Production" needs both doors open: a production.* key AND the branch's
    // Manufacture switch, exactly as the web sidebar checks them.
    val canProduction = com.example.cashbookbd.production.ProductionMenu
        .hasParentAccess(sessionState.permissions) &&
        com.example.cashbookbd.session.MenuPermissions.isModuleOn(sessionState.settings, "production")
    // "Real Estate" shows only for business type 9 branches with the section
    // permission — the same condition as the web sidebar.
    val canRealEstate = RealEstateMenu.hasParentAccess(sessionState.permissions) &&
        RealEstateMenu.visibleForBranch(sessionState.settings?.businessTypeId)
    // The "Customers" section is shown when the user has any customer permission.
    val canCustomers = CustomerMenu.hasParentAccess(sessionState.permissions)
    // The "Products" section is shown when the user has any products-list permission.
    val canProducts = ProductsMenu.hasParentAccess(sessionState.permissions)
    // "Old Software" — the read-only archived-ERP screens (legacy.record.view / legacy.old.record.view).
    val canLegacy = com.example.cashbookbd.session.MenuPermissions.hasMenu(sessionState.permissions, "legacy") &&
        com.example.cashbookbd.session.MenuPermissions.isModuleOn(sessionState.settings, "legacy")
    // The Delivery System dashboard: delivery.dashboard.view on a deliver-to-deduct branch (web Sidebar + App.tsx).
    val canDeliveryDashboard = sessionState.settings?.deductStockOnDelivery == true &&
        com.example.cashbookbd.session.MenuPermissions.isModuleOn(sessionState.settings, "invoice") &&
        com.example.cashbookbd.session.Permissions.has(sessionState.permissions, "delivery.dashboard.view")
    // "Company Scheme" — the IMEI-wise receivable lists (web 3b830761).
    val canCompanyScheme = com.example.cashbookbd.session.MenuPermissions.hasMenu(sessionState.permissions, "company_scheme") &&
        com.example.cashbookbd.session.MenuPermissions.isModuleOn(sessionState.settings, "company_scheme")
    // "Quotation" — any quotation.* key AND the branch's Quotation module switch (web f8c08eab).
    val canQuotation = com.example.cashbookbd.session.MenuPermissions.hasMenu(sessionState.permissions, "quotation") &&
        com.example.cashbookbd.session.MenuPermissions.isModuleOn(sessionState.settings, "quotation")
    // "LPG Business" — any lpg.* key AND the branch's LPG Business module switch (web 2026-12-06).
    val canLpg = com.example.cashbookbd.session.MenuPermissions.hasMenu(sessionState.permissions, "lpg") &&
        com.example.cashbookbd.session.MenuPermissions.isModuleOn(sessionState.settings, "lpg")
    // "Halkhata" — any halkhata.* key AND the branch's Halkhata module switch (web 2026-12-28).
    val canHalkhata = com.example.cashbookbd.session.MenuPermissions.hasMenu(sessionState.permissions, "halkhata") &&
        com.example.cashbookbd.session.MenuPermissions.isModuleOn(sessionState.settings, "halkhata")
    // "Zakat" — zakat.view AND the branch's Zakat module switch (web 2026-12-29).
    val canZakat = com.example.cashbookbd.session.MenuPermissions.hasMenu(sessionState.permissions, "zakat") &&
        com.example.cashbookbd.session.MenuPermissions.isModuleOn(sessionState.settings, "zakat")
    // "Reseller Dashboard" shows only for reseller accounts (reseller.dashboard.view),
    // mirroring the web's top-level Reseller Dashboard sidebar link.
    val canReseller = com.example.cashbookbd.session.MenuPermissions
        .hasMenu(sessionState.permissions, "reseller") &&
        com.example.cashbookbd.session.MenuPermissions.isModuleOn(sessionState.settings, "reseller")
    // "Business Insights" — business.insights.view AND the branch's switch (web 2026-12-11).
    val canInsights = com.example.cashbookbd.session.MenuPermissions
        .hasMenu(sessionState.permissions, "insights") &&
        com.example.cashbookbd.session.MenuPermissions.isModuleOn(sessionState.settings, "insights")
    // "Analytics" holds one screen (the item comparison chart), like the web.
    val canAnalytics = com.example.cashbookbd.session.Permissions
        .has(sessionState.permissions, "analytics.comparison")
    // "Branch Transfer" — the web's own group for stock crossing a branch line.
    val canBranchTransfer = com.example.cashbookbd.inventory.BranchTransferMenu
        .hasParentAccess(sessionState.permissions) && com.example.cashbookbd.session.MenuPermissions.isModuleOn(sessionState.settings, "branch-transfer")
    // "Labour Items" — the web's master-data group for labour categories/items.
    val canLabourItems = com.example.cashbookbd.labour.LabourMenu
        .hasParentAccess(sessionState.permissions) && com.example.cashbookbd.session.MenuPermissions.isModuleOn(sessionState.settings, "labour_items")

    // Tasks newly handed to this user, for the account menu's badge — the
    // web sidebar's own count (user-todos/summary). Fetched once per screen,
    // best-effort: a failed count shows no badge, never an error.
    var myTasksNewCount by remember { androidx.compose.runtime.mutableStateOf(ShellCounts.tasksNew ?: 0) }
    LaunchedEffect(Unit) {
        if (!ShellCounts.tasksStale()) return@LaunchedEffect
        (ServiceLocator.provideUserTodoRepository(context)
            .summary() as? com.example.cashbookbd.core.Resource.Success)
            ?.let { ShellCounts.setTasks(it.data.assignedNew); myTasksNewCount = it.data.assignedNew }
    }
    // "Switch Branch" only matters when the user's own company has more than
    // one branch (web DropdownUser). Hidden until the count says so; a failed
    // fetch keeps it hidden.
    var branchCount by remember { androidx.compose.runtime.mutableStateOf(ShellCounts.branchCount ?: 0) }
    LaunchedEffect(Unit) {
        if (ShellCounts.branchCount != null) return@LaunchedEffect
        (ServiceLocator.provideWebApi(context)
            .get("branch/ddl/all-branch", mapOf("own_company" to "1"))
            as? com.example.cashbookbd.core.Resource.Success)
            ?.let { branchCount = it.data.jRows().size; ShellCounts.branchCount = branchCount }
    }
    // switch.branch since 22 Dec 2026 (web e411824e): the server refuses the rest.
    val canSwitchBranch = branchCount > 1 && com.example.cashbookbd.session.Permissions.has(sessionState.permissions, "switch.branch")
    // The usual branch, only while this login works in another one (web e5aac85f).
    var away by remember { androidx.compose.runtime.mutableStateOf(ShellCounts.away) }
    LaunchedEffect(Unit) {
        if (ShellCounts.away != null) return@LaunchedEffect
        (ServiceLocator.provideWebApi(context).get("me") as? com.example.cashbookbd.core.Resource.Success)
            ?.let { away = AwayBranch(it.data.jStr("branch"), it.data.jStr("away_from")); ShellCounts.away = away }
    }
    // "Product Tracking" — the web's group for the settings + two reports.
    val canProductTracking = com.example.cashbookbd.producttracking.ProductTrackingMenu
        .hasParentAccess(sessionState.permissions) && com.example.cashbookbd.session.MenuPermissions.isModuleOn(sessionState.settings, "product_tracking")
    // "Hotel" — permission alone, never a business type: the Real Estate check
    // reads an auto-increment id that differs per tenant, and the hotel
    // permissions are granted to nobody until a property is actually set up.
    val canHotel = HotelMenu.hasParentAccess(sessionState.permissions)
    // "Assets" — the fixed-asset register; permission alone, like the hotel,
    // and granted to nobody until --asset-grant is run.
    val canAssets = com.example.cashbookbd.asset.AssetMenu.hasParentAccess(sessionState.permissions) &&
        com.example.cashbookbd.session.MenuPermissions.isModuleOn(sessionState.settings, "asset")
    // "Import" — any import.* key AND the branch's Import Module switch (web 62b0b2a3).
    val canImport = com.example.cashbookbd.importmgmt.ImportMenu.hasParentAccess(
        sessionState.permissions,
        com.example.cashbookbd.session.MenuPermissions.isModuleOn(sessionState.settings, "import"),
    )
    // Module dashboards live in the Dashboard group (owner, 6 Dec 2026; web a2360149).
    val canLpgDashboard = canLpg &&
        com.example.cashbookbd.session.Permissions.has(sessionState.permissions, com.example.cashbookbd.lpg.LpgMenu.PERM_VIEW)
    val canImportDashboard = canImport &&
        com.example.cashbookbd.session.Permissions.has(sessionState.permissions, com.example.cashbookbd.importmgmt.ImportMenu.PERM_VIEW)
    // "Help" — help.view AND the branch's Help Module switch, last on the web.
    val canHelp = com.example.cashbookbd.session.Permissions.has(sessionState.permissions, "help.view") &&
        com.example.cashbookbd.session.MenuPermissions.isModuleOn(sessionState.settings, "help")

    val themeManager = remember { ServiceLocator.provideThemeManager(context) }
    val themeMode by themeManager.mode.collectAsStateWithLifecycle()
    val fullScreenManager = remember { ServiceLocator.provideFullScreenManager(context) }
    val isFullScreen by fullScreenManager.enabled.collectAsStateWithLifecycle()
    // The look in force, for the Light | Dark | Modern control: SYSTEM is
    // whichever of dark and Modern the phone is asking for.
    val look = when {
        themeMode != ThemeMode.SYSTEM -> themeMode
        isSystemInDarkTheme() -> ThemeMode.DARK
        else -> ThemeMode.MODERN
    }

    // The language the activity is actually drawing in — the saved choice, or
    // the phone's own when the choice is "system". Changing it persists the
    // choice and recreates the activity, so this is read fresh afterwards.
    val isBangla = LocalConfiguration.current.locales.get(0).language == "bn"

    // English | বাংলা sits in the account menu only while the company runs a
    // local language (`company.local_language`), as on the web.
    val localLanguageEnabled = sessionState.settings?.companyLocalLanguage != null

    // Shared by the drawer and the account menu so both navigate identically.
    // Compare against the ACTUAL current destination, not the drawer-highlight
    // label: report detail screens report currentRoute = REPORTS, so tapping
    // "Reports" from one must still navigate back to the Reports list.
    val navigateTo: (String) -> Unit = { route ->
        if (route != navController.currentDestination?.route) {
            navController.navigate(route) {
                // Keep the dashboard as the single base of the stack.
                popUpTo(Routes.HOME) { inclusive = false }
                launchSingleTop = true
            }
        }
    }

    ModalNavigationDrawer(
        modifier = modifier,
        drawerState = drawerState,
        drawerContent = {
            AppDrawerContent(
                currentRoute = currentRoute,
                canReports = canReports,
                canFinancial = canFinancial,
                canTransactions = canTransactions,
                canInvoices = canInvoices,
                canVrSettings = canVrSettings,
                canRequisition = canRequisition,
                canProduction = canProduction,
                canRealEstate = canRealEstate,
                canAdmin = canAdmin,
                canServerManagement = canServerManagement,
                canHrm = canHrm,
                canCustomers = canCustomers,
                canProducts = canProducts,
                canLegacy = canLegacy,
            canDeliveryDashboard = canDeliveryDashboard,
            canLpgDashboard = canLpgDashboard,
            canImportDashboard = canImportDashboard,
            canCompanyScheme = canCompanyScheme,
            canQuotation = canQuotation,
            canLpg = canLpg,
            canHalkhata = canHalkhata,
            canZakat = canZakat,
                canReseller = canReseller,
                canInsights = canInsights,
                canAnalytics = canAnalytics,
                canBranchTransfer = canBranchTransfer,
                canLabourItems = canLabourItems,
                canProductTracking = canProductTracking,
                canHotel = canHotel,
                canAssets = canAssets,
                canImport = canImport,
                canHelp = canHelp,
                onDestinationClick = { route ->
                    scope.launch { drawerState.close() }
                    navigateTo(route)
                },
                userName = sessionState.settings?.userName,
                userEmail = sessionState.settings?.userEmail,
                transactionDate = sessionState.settings?.transactionDate,
                onSwitchBranch = if (canSwitchBranch) {
                    {
                        scope.launch { drawerState.close() }
                        navigateTo(ParityRoutes.SWITCH_BRANCH)
                    }
                } else {
                    null
                },
            )
        },
    ) {
        // Design C: the top bar is the solid blue hero zone, run up under the
        // status bar, so the status-bar icons go white with it in both themes.
        com.example.cashbookbd.ui.components.LightStatusBarIcons()
        val onBar = MaterialTheme.appColors.onHeroZone
        val heroZone = MaterialTheme.appColors.heroZone

        // The bottom bar belongs to the section homes only: a form brings its
        // own sticky bar, a report needs the height. Decided from THIS screen's
        // own back-stack entry (NavHost hands it out as the lifecycle owner),
        // so the screen leaving during a transition keeps its own answer.
        val ownRoute = (androidx.lifecycle.compose.LocalLifecycleOwner.current
            as? androidx.navigation.NavBackStackEntry)?.destination?.route
            ?: navController.currentDestination?.route
        val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        val showBottomBar = ownRoute in BottomBarRoutes && !keyboardOpen

        // The same two doors the drawer checks: the permission, and the user's
        // own "hidden" list from the Arrange Menu page.
        val menuPrefsRepository = remember { ServiceLocator.provideMenuPreferencesRepository(context) }
        val hiddenMenus = menuPrefsRepository.state.collectAsStateWithLifecycle().value.hidden
        val subPrefs by menuPrefsRepository.subState.collectAsStateWithLifecycle()
        val invoiceTab = canInvoices && "invoice" !in hiddenMenus
        val reportsTab = canReports && "reports" !in hiddenMenus
        // "New entry": the four everyday vouchers, each only if its own section
        // screen would list it (permission, branch rules, the user's hidden set).
        val quickInvoices = if (!invoiceTab) emptyList() else WebMenuIds.arrange(
            "invoice",
            InvoiceMenu.visible(
                sessionState.permissions,
                businessTypeId = sessionState.settings?.businessTypeId,
                deductStockOnDelivery = sessionState.settings?.deductStockOnDelivery == true,
                settings = sessionState.settings,
            ),
            subPrefs,
        ) { it.key }.filter { it.key in QuickInvoiceKeys }
        val quickTransactions = if (!canTransactions || "transaction" in hiddenMenus) emptyList() else WebMenuIds.arrange(
            "transaction", TransactionMenu.visible(sessionState.permissions, sessionState.settings), subPrefs,
        ) { it.key }.filter { it.key in QuickTransactionKeys }.let { list ->
            // Forms Setup (TransactionMenu.visible) decides which way is on offer;
            // the unified entry stands in only where its cash entry is hidden.
            val keys = list.map { it.key }
            list.filterNot { QuickUnifiedFallback[it.key] in keys }
        }
        var showNewEntry by remember { androidx.compose.runtime.mutableStateOf(false) }

        // The top bar pads itself for the status bar and the bottom of the
        // screen for the navigation bar; the Scaffold keeps only the side insets.
        Scaffold(
            contentWindowInsets = WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal),
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.material3.LocalContentColor provides onBar,
                ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(heroZone)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(start = 4.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // One button, never two: a page with somewhere to go back to shows
                    // the back arrow; the first page shows the menu. The drawer still
                    // opens from the left-edge swipe on every page.
                    if (currentRoute != Routes.HOME && navController.previousBackStackEntry != null) {
                        // Same path as system Back, so a screen's BackHandler (the
                        // unsaved-form guard) sees the arrow too.
                        val backDispatcher = androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
                        com.example.cashbookbd.ui.components.BackButton(
                            onClick = { backDispatcher?.onBackPressed() ?: navController.popBackStack() },
                            tint = onBar,
                        )
                    } else {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Filled.Menu, contentDescription = com.example.cashbookbd.ui.dashboard.bn("Open menu", "মেনু খুলুন"))
                        }
                    }
                    Text(
                        text = NavigationLabels.of(title),
                        style = MaterialTheme.typography.titleLarge,
                        color = onBar,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    actions()
                    // Global search (web Header GlobalSearch): screens, and a voucher number.
                    if (currentRoute != com.example.cashbookbd.ui.search.ROUTE_GLOBAL_SEARCH) {
                        IconButton(onClick = { navigateTo(com.example.cashbookbd.ui.search.ROUTE_GLOBAL_SEARCH) }) {
                            Icon(Icons.Filled.Search, contentDescription = com.example.cashbookbd.ui.dashboard.bn("Search", "খুঁজুন"))
                        }
                    }
                    // The in-app notification center (web's DropdownNotification),
                    // to the left of the account menu.
                    NotificationBell(
                        state = notificationState,
                        onRefresh = { notificationCenter.refresh(sessionState.permissions) },
                        onOpen = { item ->
                            notificationRoute(item.to)?.let { navigateTo(it) }
                            // Admin broadcasts are read once opened; derived alerts
                            // stay until the situation clears or the user dismisses.
                            if (item.id.startsWith("admin")) notificationCenter.dismiss(item)
                        },
                        onDismiss = { notificationCenter.dismiss(it) },
                        iconTint = onBar,
                    )
                    // Right-hand account menu, matching the web's DropdownUser:
                    // the drawer stays module navigation, this stays "me".
                    AccountMenu(
                        userName = sessionState.settings?.userName,
                        transactionDate = sessionState.settings?.transactionDate,
                        photoUrl = sessionState.settings?.userPhotoUrl,
                        themeMode = look,
                        onThemeChange = themeManager::setMode,
                        isFullScreen = isFullScreen,
                        onFullScreenChange = fullScreenManager::setEnabled,
                        items = accountMenuItems(
                            onDashboard = { navigateTo(Routes.HOME) },
                            onProfile = { navigateTo(Routes.PROFILE) },
                            onMyTasks = { navigateTo(Routes.MY_TASKS) },
                            myTasksNewCount = myTasksNewCount,
                            onSwitchBranch = if (canSwitchBranch) {
                                { navigateTo(ParityRoutes.SWITCH_BRANCH) }
                            } else {
                                null
                            },
                            onOfficeHours = if (
                                com.example.cashbookbd.session.Permissions.has(sessionState.permissions, "user.edit")
                            ) {
                                { navigateTo(ParityRoutes.OFFICE_HOURS) }
                            } else {
                                null
                            },
                            onChangePassword = { navigateTo(ParityRoutes.CHANGE_PASSWORD) },
                            onAccountDeletion = if (
                                com.example.cashbookbd.session.Permissions.has(sessionState.permissions, "account.deletion.request")
                            ) {
                                { navigateTo(Routes.ACCOUNT_DELETION) }
                            } else {
                                null
                            },

                            onMyDevices = { navigateTo(Routes.MY_DEVICES) },
                            // The web user dropdown: Subscription for every user,
                            // History and Plans on their own permissions.
                            onSubscription = { navigateTo(Routes.SUBSCRIPTION) },
                            onSubscriptionHistory = if (
                                com.example.cashbookbd.session.Permissions.has(sessionState.permissions, "subscription.history")
                            ) {
                                { navigateTo(Routes.SUBSCRIPTION_ADMIN) }
                            } else {
                                null
                            },
                            onSubscriptionPlans = if (
                                com.example.cashbookbd.session.Permissions.has(sessionState.permissions, "subscription.plans")
                            ) {
                                { navigateTo(Routes.appListView("subscriptionAdminPlans")) }
                            } else {
                                null
                            },
                        ),
                        onLogout = onLogout,
                        // Always shown in the app (unlike the web, which needs a company local language).
                        showLanguage = true,
                        isBangla = isBangla,
                        localLanguageLabel = stringResource(R.string.account_language_bangla),
                        isModernMenu = com.example.cashbookbd.core.MenuStylePref.modern(context)
                            .collectAsStateWithLifecycle().value,
                        onMenuStyleChange = { com.example.cashbookbd.core.MenuStylePref.set(context, it) },
                        onLanguageChange = { bangla ->
                            applyLanguageChoice(
                                context,
                                if (bangla) AppLanguage.BANGLA else AppLanguage.ENGLISH,
                            )
                            // Without a company local language the server can't store "local"; keep it on the phone only.
                            if (localLanguageEnabled) scope.launch {
                                ServiceLocator.provideWebApi(context).postMap(
                                    "user/language",
                                    mapOf("lang" to if (bangla) "local" else "en"),
                                )
                            }
                        },
                        avatarTint = onBar,
                    )
                }
                }

                val pageBounds = remember { mutableStateOf(Rect.Zero) }
                Box(modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Every screen rises as a sheet from under the blue bar:
                        // the blue shows only in the two rounded corners. A
                        // screen using HeroSheet paints its own blue zone over
                        // these corners, so there is never a second sheet.
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                // The spacer below already clears the nav bar.
                                .consumeWindowInsets(WindowInsets.navigationBars)
                                // The window no longer pans for the keyboard (adjustResize in
                                // the manifest): every screen shrinks above it instead, so a
                                // scrolling form brings the focused field into view.
                                .imePadding()
                                .background(heroZone)
                                // Shaped fill, not a clip: an anti-aliased clip left a
                                // faint arc showing through a HeroSheet's blue zone.
                                .background(MaterialTheme.colorScheme.background, SheetShape)
                                // The page's place in the window, for a loader that centres on it.
                                .onGloballyPositioned { pageBounds.value = it.boundsInWindow() },
                        ) {
                            CompositionLocalProvider(LocalPageBounds provides pageBounds) {
                                Column {
                                    // Said before the plan runs out, on Home only.
                                    if (currentRoute == Routes.HOME) com.example.cashbookbd.ui.subscription.SubscriptionDaysLeft()
                                    // The money forms, as the web's /accounts pages: a voucher belongs to the working branch.
                                    if (currentRoute == Routes.TRANSACTIONS) away?.takeIf { it.usual.isNotBlank() }?.let { AwayBranchBar(it) }
                                    // Day Close falling behind, on every page as the web shows it.
                                    com.example.cashbookbd.ui.dayclose.DayCloseReminder(onOpenDayClose = { navigateTo(Routes.adminView("dayClose")) })
                                    content()
                                }
                            }
                        }
                        if (showBottomBar) Spacer(Modifier.height(BottomBarHeight))
                        Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                    }

                    if (showBottomBar) {
                        ShellBottomBar(
                            modifier = Modifier.align(Alignment.BottomCenter),
                            currentRoute = currentRoute,
                            showInvoice = invoiceTab,
                            showNewEntry = quickInvoices.isNotEmpty() || quickTransactions.isNotEmpty(),
                            showReports = reportsTab,
                            onNavigate = navigateTo,
                            onNewEntry = { showNewEntry = true },
                            onMore = { scope.launch { drawerState.open() } },
                        )
                    }

                    // Drawn last so a banner sits above the screen's own content.
                    inAppState.current?.let { message ->
                        InAppMessageOverlay(
                            message = message,
                            onShown = inAppMessages::onShown,
                            onPrimary = { shown ->
                                inAppMessages.onPrimary(shown)
                                openInAppAction(context, shown.primaryAction)
                            },
                            onSecondary = { shown ->
                                inAppMessages.onSecondary(shown)
                                openInAppAction(context, shown.secondaryAction)
                            },
                            onDismiss = inAppMessages::onDismiss,
                        )
                    }
                }
            }
        }

        if (showNewEntry) {
            NewEntrySheet(
                invoices = quickInvoices,
                transactions = quickTransactions,
                onDismiss = { showNewEntry = false },
                // Pushed like a tap inside the section's own menu, so Back
                // returns to wherever the user opened the sheet from.
                onOpen = { route ->
                    showNewEntry = false
                    navController.navigate(route)
                },
            )
        }
    }
}

private val BottomBarHeight = 72.dp

/**
 * Where the bottom bar shows: the dashboards and the section homes the drawer
 * opens — never a form (it has its own sticky bar) and never a report.
 */
private val BottomBarRoutes = setOf(
    Routes.HOME,
    Routes.RESELLER_DASHBOARD,
    Routes.TRANSACTIONS,
    Routes.INVOICES,
    Routes.BRANCH_TRANSFER,
    Routes.REPORTS,
    ParityRoutes.FINANCIAL_STATEMENT,
    Routes.PRODUCT_TRACKING,
    ParityRoutes.COMPANY_SCHEME,
    com.example.cashbookbd.quotation.QuotationMenu.ROUTE_HOME,
    com.example.cashbookbd.lpg.LpgMenu.ROUTE_HOME,
    com.example.cashbookbd.halkhata.HalkhataMenu.ROUTE_HOME,
    com.example.cashbookbd.zakat.ZakatMenu.ROUTE_REPORT,
    Routes.REQUISITIONS,
    com.example.cashbookbd.production.ProductionMenu.ROUTE_HOME,
    com.example.cashbookbd.importmgmt.ImportMenu.ROUTE_HOME,
    Routes.REAL_ESTATE,
    Routes.HOTEL,
    com.example.cashbookbd.asset.AssetMenu.ROUTE_HOME,
    Routes.PRODUCTS,
    Routes.LABOUR_ITEMS,
    Routes.ADMIN,
    ParityRoutes.SERVER_MANAGEMENT,
    Routes.VR_SETTINGS,
    Routes.HRM,
    Routes.CUSTOMERS,
    Routes.LEGACY_HOME,
    Routes.SUBSCRIPTION,
)

/** The "New entry" sheet's vouchers, by their section-menu keys. */
private val QuickInvoiceKeys = setOf("sales", "purchase")
private val QuickTransactionKeys = setOf(
    "cashReceived", "cashPayment",
    com.example.cashbookbd.hotel.HotelMenu.RECEIVED_ENTRY_KEY, com.example.cashbookbd.hotel.HotelMenu.PAYMENT_ENTRY_KEY,
)

/** Unified entry → the cash entry it gives way to when both are offered (Automatic). */
private val QuickUnifiedFallback = mapOf(
    com.example.cashbookbd.hotel.HotelMenu.RECEIVED_ENTRY_KEY to "cashReceived",
    com.example.cashbookbd.hotel.HotelMenu.PAYMENT_ENTRY_KEY to "cashPayment",
)

/** The route a "New entry" voucher opens (shared by the sheet and the dashboard's quick actions). */
internal fun quickEntryRoute(key: String, isTiles: Boolean): String = when {
    key == "sales" && isTiles -> ParityRoutes.TILES_SALES
    key == "purchase" && isTiles -> ParityRoutes.TILES_PURCHASE
    key == com.example.cashbookbd.hotel.HotelMenu.RECEIVED_ENTRY_KEY -> com.example.cashbookbd.hotel.HotelMenu.ROUTE_RECEIVED_ENTRY
    key == com.example.cashbookbd.hotel.HotelMenu.PAYMENT_ENTRY_KEY -> com.example.cashbookbd.hotel.HotelMenu.ROUTE_PAYMENT_ENTRY
    key == "sales" || key == "purchase" -> Routes.invoiceView(key)
    else -> Routes.txnView(key)
}

/**
 * The bottom navigation: Home, Invoice, New entry, Reports and More (the
 * drawer) — five equal items. A destination the user may not open is left out
 * rather than shown dead. Its surface runs down under the system navigation
 * bar.
 *
 * It magnifies like the macOS Dock: the pointer's x across the bar (a hovering
 * mouse, or a finger held down) is tracked here and every item scales by its
 * distance to it. Draw-only, so nothing moves in layout.
 */
@Composable
private fun ShellBottomBar(
    currentRoute: String,
    showInvoice: Boolean,
    showNewEntry: Boolean,
    showReports: Boolean,
    onNavigate: (String) -> Unit,
    onNewEntry: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.appColors
    val context = LocalContext.current
    // "Remove animations" in the system settings switches the magnification off.
    val reduceMotion = remember {
        android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }
    // The pointer's x inside the row; NaN while nothing hovers or presses.
    var pointerX by remember { androidx.compose.runtime.mutableStateOf(Float.NaN) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        HorizontalDivider(color = colors.divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(BottomBarHeight)
                .then(
                    if (reduceMotion) Modifier else Modifier.pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                // Initial pass: only watched, never consumed —
                                // the items still get their own clicks.
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull()
                                // A finger counts only while down; a mouse or
                                // stylus counts while it hovers too.
                                pointerX = if (
                                    change != null &&
                                    event.type != PointerEventType.Exit &&
                                    (change.pressed || change.type != PointerType.Touch)
                                ) change.position.x else Float.NaN
                            }
                        }
                    },
                ),
        ) {
            // Each item wears its menu's own colour, as its row does in the drawer
            // (owner, 2026-12-03: grey and all-navy both looked dull).
            val menuIcon = MaterialTheme.brand.menuIcon
            BottomBarItem("Home", Icons.Filled.Home, menuIcon["dashboard"], pointerX, currentRoute == Routes.HOME) { onNavigate(Routes.HOME) }
            if (showInvoice) {
                BottomBarItem("Invoice", InvoiceIcon, menuIcon["invoice"], pointerX, currentRoute == Routes.INVOICES) { onNavigate(Routes.INVOICES) }
            }
            if (showNewEntry) {
                // An action, not a destination: told apart by its glyph alone.
                BottomBarItem(
                    "New entry", Icons.Outlined.AddCircle, menuIcon["transaction"], pointerX,
                    selected = false, isAction = true, onClick = onNewEntry,
                )
            }
            if (showReports) {
                BottomBarItem("Reports", ReportsIcon, menuIcon["reports"], pointerX, currentRoute == Routes.REPORTS) { onNavigate(Routes.REPORTS) }
            }
            BottomBarItem("More", Icons.Filled.Menu, menuIcon["product_tracking"], pointerX, selected = false, onClick = onMore)
        }
        Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
    }
}

/** The Dock's magnification: full under the pointer, fading out over [DockReach] item widths. */
private const val DockMaxScale = 1.35f
private const val DockReach = 1.65f

/** 1.35x under the pointer, about 1.12x one item away, 1x beyond [DockReach] items (cosine falloff). */
private fun dockScale(pointerX: Float, centerX: Float, itemWidth: Float): Float {
    if (pointerX.isNaN() || itemWidth <= 0f) return 1f
    // Owner's request 2026-12-03: only the item under the pointer grows, never its neighbours.
    return if (kotlin.math.abs(pointerX - centerX) <= itemWidth / 2f) DockMaxScale else 1f
}

/**
 * One bottom-bar item: a glyph over its label, a full 72dp-high target.
 * [pointerX] is the bar's pointer position (NaN for none), which sets how far
 * the glyph and label are magnified.
 */
@Composable
private fun RowScope.BottomBarItem(
    label: String,
    icon: ImageVector,
    /** The menu's colour from `brand.menuIcon`; null falls back to the header navy. */
    color: Color?,
    pointerX: Float,
    selected: Boolean,
    isAction: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.appColors
    // The glyph wears the item's own colour, as its row does in the drawer; the
    // selected item is told by its bold label. Labels stay in the page ink:
    // these hues are too light to read as 12sp text.
    val hue = color ?: colors.onButtonSoft
    val ink = MaterialTheme.colorScheme.onSurface
    // This item's centre and width inside the row, for its distance to the pointer.
    var centerX by remember { androidx.compose.runtime.mutableStateOf(0f) }
    var itemWidth by remember { androidx.compose.runtime.mutableStateOf(0f) }
    val target = dockScale(pointerX, centerX, itemWidth)
    val scale = animateFloatAsState(
        targetValue = target,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "dockScale",
    )
    Column(
        modifier = Modifier
            .weight(1f)
            .height(BottomBarHeight)
            // The most magnified item draws over its neighbours.
            .zIndex(target)
            .onGloballyPositioned {
                itemWidth = it.size.width.toFloat()
                centerX = it.positionInParent().x + itemWidth / 2f
            }
            .then(
                if (isAction) Modifier.clickable(role = Role.Button, onClick = onClick)
                else Modifier.selectable(selected = selected, role = Role.Tab, onClick = onClick),
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Draw-only growth, upward from the bottom edge: layout and the touch
        // target stay put, and nothing clips it above the bar.
        Column(
            modifier = Modifier.graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                transformOrigin = TransformOrigin(0.5f, 1f)
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Just the glyph in its colour, no well behind it (owner, 2026-12-03).
            Icon(icon, contentDescription = null, tint = hue, modifier = Modifier.size(26.dp))
            Spacer(Modifier.height(2.dp))
            Text(
                text = NavigationLabels.of(label),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) AppFontWeight.SemiBold else AppFontWeight.Normal,
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * "New entry": the everyday vouchers one tap away. The lists arrive already
 * filtered exactly as the Invoice and Transaction menus filter them, and each
 * row opens the same route its menu row does.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun NewEntrySheet(
    invoices: List<com.example.cashbookbd.invoice.InvoiceItem>,
    transactions: List<com.example.cashbookbd.transaction.TransactionItem>,
    onDismiss: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val context = LocalContext.current
    val sessionState by remember { ServiceLocator.provideSessionManager(context) }
        .state.collectAsStateWithLifecycle()
    // A Tiles and Sanitary branch has its own Sales/Purchase screens — the
    // same test InvoiceHomeScreen makes before it routes.
    var branchInfo by remember {
        androidx.compose.runtime.mutableStateOf(com.example.cashbookbd.ui.invoice.CurrentBranchCache.value)
    }
    LaunchedEffect(sessionState.settings?.branchId) {
        branchInfo = com.example.cashbookbd.ui.invoice.CurrentBranchCache
            .load(ServiceLocator.provideWebApi(context.applicationContext))
    }
    val isTiles = com.example.cashbookbd.ui.invoice.TilesBranch.isTiles(sessionState.settings, branchInfo)

    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = SheetShape,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
            Text(
                text = NavigationLabels.of("New entry"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = AppFontWeight.SemiBold,
                color = MaterialTheme.appColors.text,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            invoices.forEach { item ->
                com.example.cashbookbd.ui.components.MenuListRow(
                    title = item.title,
                    onClick = {
                        onOpen(quickEntryRoute(item.key, isTiles))
                    },
                )
            }
            transactions.forEach { item ->
                com.example.cashbookbd.ui.components.MenuListRow(
                    title = item.title,
                    onClick = {
                        onOpen(quickEntryRoute(item.key, isTiles))
                    },
                )
            }
        }
    }
}

/**
 * Follows a campaign button's action.
 *
 * Campaign actions are authored once for every client, so they may carry a web
 * path ("/dashboard") as well as a link. Only real links are actionable on the
 * phone; a web path is ignored rather than guessing at a mobile route for it.
 */
private fun openInAppAction(context: Context, action: String?) {
    val target = action?.trim().orEmpty()
    if (!target.startsWith("http://", true) && !target.startsWith("https://", true)) return

    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(target)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }
}

@Composable
private fun AppDrawerContent(
    currentRoute: String,
    canReports: Boolean,
    canFinancial: Boolean,
    canTransactions: Boolean,
    canInvoices: Boolean,
    canVrSettings: Boolean,
    canRequisition: Boolean,
    canProduction: Boolean,
    canRealEstate: Boolean,
    canAdmin: Boolean,
    canServerManagement: Boolean,
    canHrm: Boolean,
    canCustomers: Boolean,
    canProducts: Boolean,
    canLegacy: Boolean,
    canDeliveryDashboard: Boolean = false,
    canLpgDashboard: Boolean = false,
    canImportDashboard: Boolean = false,
    canCompanyScheme: Boolean = false,
    canQuotation: Boolean = false,
    canLpg: Boolean = false,
    canHalkhata: Boolean = false,
    canZakat: Boolean = false,
    canReseller: Boolean,
    canInsights: Boolean = false,
    canAnalytics: Boolean,
    canBranchTransfer: Boolean,
    canLabourItems: Boolean,
    canProductTracking: Boolean,
    canHotel: Boolean,
    canAssets: Boolean,
    canImport: Boolean = false,
    canHelp: Boolean = false,
    onDestinationClick: (String) -> Unit,
    userName: String? = null,
    userEmail: String? = null,
    transactionDate: String? = null,
    /** Null hides the chip: a company with one branch has nothing to switch to. */
    onSwitchBranch: (() -> Unit)? = null,
) {
    ModalDrawerSheet(
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        // The sheet's own inset is switched off: the spacer below clears the
        // status bar, and the two together left a blank band above the menu.
        windowInsets = WindowInsets(0, 0, 0, 0),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            // v2: a gradient header with the signed-in user, run up under the
            // status bar like the top bar beside it.
            DrawerHeader(
                userName = userName,
                userEmail = userEmail,
                transactionDate = transactionDate,
                onSwitchBranch = onSwitchBranch,
            )
            Spacer(Modifier.height(8.dp))

            // Each section is one DrawerItem — child screens live inside the
            // section's own home screen, filtered by permission. Declared in
            // the web sidebar's order under the web's menu ids, then arranged
            // by the user's own saved preferences (the Arrange Menu page),
            // which the web sidebar shares.
            // Every section gets a distinct icon, mirroring the web sidebar's
            // one-icon-per-menu set (web af330122). Material-icons-core ships a
            // small curated set, so the nearest sensible glyph stands in.
            val permitted = buildList {
                // The web's Dashboard group: the main page, then every module's
                // own dashboard (owner, 6 Dec 2026) -- never inside the module's menu.
                val lpgDash = com.example.cashbookbd.lpg.LpgMenu.ROUTE_DASHBOARD
                val importDash = com.example.cashbookbd.importmgmt.ImportMenu.ROUTE_DASHBOARD
                add(
                    DrawerEntry(
                        "dashboard", "Dashboard", Icons.Filled.Home,
                        currentRoute in setOf(Routes.HOME, ParityRoutes.DELIVERY_DASHBOARD, lpgDash, importDash, Routes.RESELLER_DASHBOARD, Routes.BUSINESS_INSIGHTS), Routes.HOME,
                        children = buildList {
                            add(DrawerChild("dashboard", "Dashboard", currentRoute == Routes.HOME, Routes.HOME))
                            if (canDeliveryDashboard) add(
                                DrawerChild(
                                    "delivery_dashboard", "Delivery System",
                                    currentRoute == ParityRoutes.DELIVERY_DASHBOARD, ParityRoutes.DELIVERY_DASHBOARD,
                                )
                            )
                            if (canLpgDashboard) add(DrawerChild("lpg_dashboard", "LPG Dashboard", currentRoute == lpgDash, lpgDash))
                            if (canImportDashboard) add(DrawerChild("import_dashboard", "Import Dashboard", currentRoute == importDash, importDash))
                            if (canReseller) add(DrawerChild("reseller", "Reseller Dashboard", currentRoute == Routes.RESELLER_DASHBOARD, Routes.RESELLER_DASHBOARD))
                            if (canInsights) add(DrawerChild("insights", "Business Insights", currentRoute == Routes.BUSINESS_INSIGHTS, Routes.BUSINESS_INSIGHTS))
                        },
                    )
                )
                if (canTransactions) add(DrawerEntry("transaction", "Transaction", TransactionIcon, currentRoute == Routes.TRANSACTIONS, Routes.TRANSACTIONS))
                if (canInvoices) add(DrawerEntry("invoice", "Invoice", InvoiceIcon, currentRoute == Routes.INVOICES, Routes.INVOICES))
                if (canBranchTransfer) add(DrawerEntry("branch-transfer", "Branch Transfer", BranchTransferIcon, currentRoute == Routes.BRANCH_TRANSFER, Routes.BRANCH_TRANSFER))
                if (canReports) add(
                    DrawerEntry(
                        "reports", "Reports", ReportsIcon,
                        currentRoute == Routes.REPORTS ||
                            currentRoute == Routes.CASHBOOK ||
                            currentRoute == Routes.BANKBOOK ||
                            currentRoute == Routes.LEDGER,
                        Routes.REPORTS,
                    )
                )
                // The web's own top-level statements menu, right after Reports.
                if (canFinancial) add(
                    DrawerEntry(
                        "financial_statement", "Financial Report", FinancialIcon,
                        currentRoute == com.example.cashbookbd.navigation.ParityRoutes.FINANCIAL_STATEMENT,
                        com.example.cashbookbd.navigation.ParityRoutes.FINANCIAL_STATEMENT,
                    )
                )
                // The web's Product Tracking group sits right after Reports.
                if (canProductTracking) add(DrawerEntry("product_tracking", "Product Tracking", ProductTrackingIcon, currentRoute == Routes.PRODUCT_TRACKING, Routes.PRODUCT_TRACKING))
                // Then the Company Scheme receivable lists, as on the web.
                if (canCompanyScheme) add(DrawerEntry("company_scheme", "Company Scheme", CompanySchemeIcon, currentRoute == ParityRoutes.COMPANY_SCHEME, ParityRoutes.COMPANY_SCHEME))
                // The web's own Quotation menu, between Company Scheme and Requisition.
                if (canQuotation) {
                    val quotationHome = com.example.cashbookbd.quotation.QuotationMenu.ROUTE_HOME
                    add(DrawerEntry("quotation", "Quotation", Icons.Filled.RequestQuote, currentRoute == quotationHome, quotationHome))
                }
                // LPG Business, right after Quotation as on the web (FaFire).
                if (canLpg) {
                    val lpgHome = com.example.cashbookbd.lpg.LpgMenu.ROUTE_HOME
                    add(DrawerEntry("lpg", "LPG Business", Icons.Filled.LocalFireDepartment, currentRoute == lpgHome, lpgHome))
                }
                // Digital Halkhata, right after LPG Business as on the web (FiBookOpen).
                if (canHalkhata) {
                    val halkhataHome = com.example.cashbookbd.halkhata.HalkhataMenu.ROUTE_HOME
                    add(DrawerEntry("halkhata", "Halkhata", Icons.AutoMirrored.Filled.MenuBook, currentRoute == halkhataHome, halkhataHome))
                }
                // Zakat, right after Halkhata as on the web (FiPercent): its one screen opens directly.
                if (canZakat) {
                    val zakat = com.example.cashbookbd.zakat.ZakatMenu.ROUTE_REPORT
                    add(DrawerEntry("zakat", "Zakat", Icons.Filled.Percent, currentRoute == zakat, zakat))
                }
                if (canRequisition) add(DrawerEntry("requisition", "Requisition", Icons.Filled.MailOutline, currentRoute == Routes.REQUISITIONS, Routes.REQUISITIONS))
                // The web puts Production between Requisition and Real Estate.
                if (canProduction) add(
                    DrawerEntry(
                        "production", "Production", Icons.AutoMirrored.Filled.List,
                        currentRoute == com.example.cashbookbd.production.ProductionMenu.ROUTE_HOME,
                        com.example.cashbookbd.production.ProductionMenu.ROUTE_HOME,
                    )
                )
                // The web puts Import between Production and Real Estate (web FaShip).
                if (canImport) {
                    val importHome = com.example.cashbookbd.importmgmt.ImportMenu.ROUTE_HOME
                    add(DrawerEntry("import", "Import", Icons.Filled.DirectionsBoat, currentRoute == importHome, importHome))
                }
                if (canRealEstate) add(DrawerEntry("real-estate", "Real Estate", Icons.Filled.Apartment, currentRoute == Routes.REAL_ESTATE, Routes.REAL_ESTATE))
                // Beside Real Estate: the other property module, and the web
                // sidebar keeps them together for the same reason.
                if (canHotel) add(DrawerEntry("hotel", "Hotel", HotelIcon, currentRoute == Routes.HOTEL, Routes.HOTEL))
                // Between Hotel and Products, where the web sidebar puts it.
                if (canAssets) {
                    val assetHome = com.example.cashbookbd.asset.AssetMenu.ROUTE_HOME
                    add(DrawerEntry("asset", "Assets", AssetsIcon, currentRoute == assetHome, assetHome))
                }
                if (canProducts) add(DrawerEntry("products", "Products", ProductsIcon, currentRoute == Routes.PRODUCTS, Routes.PRODUCTS))
                // Down here with Products rather than up among the daily
                // entries (web 7895207): master data, set up once and opened
                // rarely — the menus near the top are the ones reached daily.
                if (canLabourItems) add(DrawerEntry("labour_items", "Labour Items", LabourItemsIcon, currentRoute == Routes.LABOUR_ITEMS, Routes.LABOUR_ITEMS))
                if (canAdmin) add(DrawerEntry("admin", "Admin", AdminIcon, currentRoute == Routes.ADMIN, Routes.ADMIN))
                // The owner's own menu, on the admin host only (server says so: is_tenant_admin).
                if (canServerManagement) add(DrawerEntry("server-management", "Server Management", Icons.Rounded.Dns, currentRoute == ParityRoutes.SERVER_MANAGEMENT, ParityRoutes.SERVER_MANAGEMENT))
                if (canVrSettings) add(DrawerEntry("vr_settings", "VR Settings", VrSettingsIcon, currentRoute == Routes.VR_SETTINGS, Routes.VR_SETTINGS))
                if (canHrm) add(DrawerEntry("hrm", "HRM", HrmIcon, currentRoute == Routes.HRM, Routes.HRM))
                if (canCustomers) add(DrawerEntry("customer-supplier", "Customers", Icons.Filled.Person, currentRoute == Routes.CUSTOMERS, Routes.CUSTOMERS))
                // The web's Analytics group, with its one entry.
                if (canAnalytics) add(
                    DrawerEntry(
                        "al-charts", "Analytics", Icons.Filled.Info,
                        currentRoute == Routes.ANALYTICS_COMPARISON, Routes.ANALYTICS_COMPARISON,
                        children = listOf(
                            DrawerChild(
                                "item/item-chart", "Comparison",
                                currentRoute == Routes.ANALYTICS_COMPARISON, Routes.ANALYTICS_COMPARISON,
                            ),
                        ),
                    )
                )
                // "Old Software" — an archived old ERP's own read-only records; nothing here posts to the books.
                if (canLegacy) add(DrawerEntry("legacy", "Old Software", Icons.Filled.Info, currentRoute == Routes.LEGACY_HOME, Routes.LEGACY_HOME))
                // The user manual — last on the web sidebar.
                if (canHelp) add(
                    DrawerEntry(
                        "help", "Help", Icons.Filled.HelpCenter,
                        currentRoute == com.example.cashbookbd.ui.help.HELP_ROUTE, com.example.cashbookbd.ui.help.HELP_ROUTE,
                    )
                )
            }

            val context = LocalContext.current
            val menuPrefsRepository = remember { ServiceLocator.provideMenuPreferencesRepository(context) }
            val menuPrefs by menuPrefsRepository.state.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { menuPrefsRepository.refresh() }

            // A group's own entries follow the user's inside-the-menu order (sidebar-sub).
            val subPrefs by menuPrefsRepository.subState.collectAsStateWithLifecycle()
            // One group open at a time, as on the web; the current page's group starts open.
            var openGroup by rememberSaveable { mutableStateOf(permitted.firstOrNull { e -> e.children.any { it.selected } }?.id) }

            val byId = permitted.associateBy { it.id }
            applyMenuOrder(permitted.map { it.id }, menuPrefs.order).forEach { id ->
                if (id in menuPrefs.hidden) return@forEach
                if (isMenuDivider(id)) {
                    DrawerSectionDivider(menuDividerLabel(id))
                } else {
                    byId[id]?.let { entry ->
                        if (entry.children.isEmpty()) {
                            DrawerItem(NavigationLabels.of(entry.label), entry.icon, entry.selected, MaterialTheme.brand.menuIcon[entry.id]) {
                                onDestinationClick(entry.route)
                            }
                        } else {
                            val children = WebMenuIds.arrange(entry.id, entry.children, subPrefs) { it.id }
                            if (children.isEmpty()) return@let
                            val open = openGroup == entry.id
                            DrawerItem(
                                NavigationLabels.of(entry.label), entry.icon, entry.selected, MaterialTheme.brand.menuIcon[entry.id],
                                expanded = open,
                            ) { openGroup = if (open) null else entry.id }
                            androidx.compose.animation.AnimatedVisibility(visible = open) {
                                Column {
                                    children.forEach { child ->
                                        DrawerSubItem(NavigationLabels.of(child.label), child.selected) {
                                            onDestinationClick(child.route)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Dark mode and Log Out deliberately live in the top-bar account
            // menu only (as on the web), so the drawer stays pure navigation.
            Spacer(Modifier.height(12.dp))
        }
    }
}

/**
 * The drawer's "Transaction" glyph: two documents with opposing arrows across
 * them — the transfer/exchange idea, so the section no longer reads as
 * "compose" (the stock Create pencil it used to carry). Drawn here because the
 * core icon set ships no such glyph; stroked and colourless, so the drawer
 * tints it with the item's own content colour.
 */
private val TransactionIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Transaction",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.7f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            // The back page — only the edges the front page doesn't cover.
            moveTo(8.5f, 8f)
            verticalLineTo(5f)
            quadTo(8.5f, 3f, 10.5f, 3f)
            horizontalLineTo(18f)
            quadTo(20f, 3f, 20f, 5f)
            verticalLineTo(13f)
            quadTo(20f, 15f, 18f, 15f)
            horizontalLineTo(15.5f)
            // The front page.
            moveTo(6f, 8f)
            horizontalLineTo(14f)
            quadTo(16f, 8f, 16f, 10f)
            verticalLineTo(18f)
            quadTo(16f, 20f, 14f, 20f)
            horizontalLineTo(6f)
            quadTo(4f, 20f, 4f, 18f)
            verticalLineTo(10f)
            quadTo(4f, 8f, 6f, 8f)
            close()
            // The two opposing arrows: one to the right, one to the left.
            moveTo(6.6f, 12.4f)
            horizontalLineTo(12.6f)
            moveTo(10.9f, 10.8f)
            lineTo(12.6f, 12.4f)
            lineTo(10.9f, 14f)
            moveTo(13.4f, 16.4f)
            horizontalLineTo(7.4f)
            moveTo(9.1f, 14.8f)
            lineTo(7.4f, 16.4f)
            lineTo(9.1f, 18f)
        }
    }.build()
}

/**
 * The drawer's "Hotel" glyph: a concierge service bell — the desk bell a guest
 * rings for service. One dome, one base and a small button, so it stays legible
 * at 24dp and does not repeat the building shape used elsewhere. Stroked and
 * colourless, so the drawer tints it like every item.
 */
private val HotelIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Hotel",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.6f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            // The dome.
            moveTo(5f, 16.2f)
            quadTo(5f, 8.3f, 12f, 8.3f)
            quadTo(19f, 8.3f, 19f, 16.2f)
            // The bell's button, on its short stem.
            moveTo(12f, 8.3f)
            verticalLineTo(6.9f)
            moveTo(10.9f, 5.9f)
            arcToRelative(1.1f, 1.1f, 0f, true, true, 2.2f, 0f)
            arcToRelative(1.1f, 1.1f, 0f, true, true, -2.2f, 0f)
            close()
        }
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
        ) {
            // Two stacked base plates.
            moveTo(4.2f, 16.4f)
            horizontalLineTo(19.8f)
            moveTo(3f, 19.2f)
            horizontalLineTo(21f)
        }
    }.build()
}

/**
 * The drawer's "VR Settings" glyph: a gear with a sliders panel over its
 * lower-left — the settings idea, rather than the stock Edit pencil it used to
 * carry. Drawn here because the core icon set ships no such glyph; stroked and
 * colourless, so the drawer tints it like every item.
 */
private val VrSettingsIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "VrSettings",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.6f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            // The gear: its hub ring, then eight teeth around it.
            moveTo(19.3f, 7.4f)
            arcToRelative(3.8f, 3.8f, 0f, false, true, -7.6f, 0f)
            arcToRelative(3.8f, 3.8f, 0f, false, true, 7.6f, 0f)
            close()
            moveTo(19.5f, 7.4f)
            horizontalLineTo(20.9f)
            moveTo(18.33f, 10.23f)
            lineTo(19.33f, 11.23f)
            moveTo(15.5f, 11.4f)
            verticalLineTo(12.8f)
            moveTo(12.67f, 10.23f)
            lineTo(11.67f, 11.23f)
            moveTo(11.5f, 7.4f)
            horizontalLineTo(10.1f)
            moveTo(12.67f, 4.57f)
            lineTo(11.67f, 3.57f)
            moveTo(15.5f, 3.4f)
            verticalLineTo(2f)
            moveTo(18.33f, 4.57f)
            lineTo(19.33f, 3.57f)
        }
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.6f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            // The settings panel over the gear's lower-left.
            moveTo(4.8f, 12f)
            horizontalLineTo(10.2f)
            quadTo(13f, 12f, 13f, 14.8f)
            verticalLineTo(19f)
            quadTo(13f, 21.8f, 10.2f, 21.8f)
            horizontalLineTo(4.8f)
            quadTo(2f, 21.8f, 2f, 19f)
            verticalLineTo(14.8f)
            quadTo(2f, 12f, 4.8f, 12f)
            close()
        }
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.4f,
            strokeLineCap = StrokeCap.Round,
        ) {
            // The two slider tracks.
            moveTo(3.8f, 15.7f)
            horizontalLineTo(11.2f)
            moveTo(3.8f, 18.5f)
            horizontalLineTo(11.2f)
        }
        path(fill = SolidColor(Color.Black)) {
            // The slider knobs.
            moveTo(6.2f, 15.7f)
            arcToRelative(1.6f, 1.6f, 0f, true, true, 3.2f, 0f)
            arcToRelative(1.6f, 1.6f, 0f, true, true, -3.2f, 0f)
            close()
            moveTo(4f, 18.5f)
            arcToRelative(1.6f, 1.6f, 0f, true, true, 3.2f, 0f)
            arcToRelative(1.6f, 1.6f, 0f, true, true, -3.2f, 0f)
            close()
        }
    }.build()
}

/**
 * The drawer's "Reports" glyph: a rounded sheet carrying three ascending bars
 * over an axis — the plainest "figures to read" mark there is. The old drawing
 * paired a document with a large magnifier, which at 24dp read as two unrelated
 * shapes crowding each other. Stroked and colourless, so the drawer tints it.
 */
private val ReportsIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Reports",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        // The rounded report sheet.
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.7f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(5f, 3f)
            horizontalLineTo(19f)
            quadTo(21f, 3f, 21f, 5f)
            verticalLineTo(19f)
            quadTo(21f, 21f, 19f, 21f)
            horizontalLineTo(5f)
            quadTo(3f, 21f, 3f, 19f)
            verticalLineTo(5f)
            quadTo(3f, 3f, 5f, 3f)
            close()
        }
        // Three bars, tallest last, sitting on one baseline.
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
        ) {
            moveTo(6.9f, 17f)
            horizontalLineTo(17.1f)
            moveTo(8.1f, 17f)
            verticalLineTo(13.2f)
            moveTo(12f, 17f)
            verticalLineTo(9.9f)
            moveTo(15.9f, 17f)
            verticalLineTo(7.1f)
        }
    }.build()
}

/**
 * The drawer's "Financial Statement" glyph: a pie chart — the statements read
 * the year's figures as shares of one whole. Stroked and colourless like the
 * rest, so the drawer tints it.
 */
private val FinancialIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "FinancialStatement",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.7f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(3f, 12f)
            arcToRelative(9f, 9f, 0f, true, true, 18f, 0f)
            arcToRelative(9f, 9f, 0f, true, true, -18f, 0f)
            close()
            moveTo(12f, 12f)
            lineTo(12f, 4f)
            moveTo(12f, 12f)
            lineTo(19f, 15f)
        }
    }.build()
}

/**
 * The drawer's "Branch Transfer" glyph: two branch blocks with a two-headed
 * arrow running between them — stock moving both ways across a branch line,
 * rather than the stock Send paper-plane it used to carry. Drawn here because
 * the core icon set ships no such glyph; stroked and colourless, so the drawer
 * tints it like every item.
 */
private val BranchTransferIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "BranchTransfer",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.7f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            // The two branches.
            moveTo(4f, 8f)
            horizontalLineTo(7f)
            quadTo(8.5f, 8f, 8.5f, 9.5f)
            verticalLineTo(14.5f)
            quadTo(8.5f, 16f, 7f, 16f)
            horizontalLineTo(4f)
            quadTo(2.5f, 16f, 2.5f, 14.5f)
            verticalLineTo(9.5f)
            quadTo(2.5f, 8f, 4f, 8f)
            close()
            moveTo(17f, 8f)
            horizontalLineTo(20f)
            quadTo(21.5f, 8f, 21.5f, 9.5f)
            verticalLineTo(14.5f)
            quadTo(21.5f, 16f, 20f, 16f)
            horizontalLineTo(17f)
            quadTo(15.5f, 16f, 15.5f, 14.5f)
            verticalLineTo(9.5f)
            quadTo(15.5f, 8f, 17f, 8f)
            close()
            // The two-headed transfer arrow between them.
            moveTo(9.6f, 12f)
            horizontalLineTo(14.4f)
            moveTo(11.3f, 10.3f)
            lineTo(9.6f, 12f)
            lineTo(11.3f, 13.7f)
            moveTo(12.7f, 10.3f)
            lineTo(14.4f, 12f)
            lineTo(12.7f, 13.7f)
        }
    }.build()
}

/** The drawer's "Product Tracking" glyph: a parcel with a location pin over it. */
private val ProductTrackingIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "ProductTracking",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.7f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            // The parcel.
            moveTo(5f, 9f)
            horizontalLineTo(14f)
            quadTo(15.5f, 9f, 15.5f, 10.5f)
            verticalLineTo(19f)
            quadTo(15.5f, 20.5f, 14f, 20.5f)
            horizontalLineTo(5f)
            quadTo(3.5f, 20.5f, 3.5f, 19f)
            verticalLineTo(10.5f)
            quadTo(3.5f, 9f, 5f, 9f)
            close()
            moveTo(3.5f, 13.6f)
            horizontalLineTo(15.5f)
            // The location pin.
            moveTo(21f, 6.6f)
            arcToRelative(2.4f, 2.4f, 0f, false, true, -4.8f, 0f)
            arcToRelative(2.4f, 2.4f, 0f, false, true, 4.8f, 0f)
            close()
            moveTo(16.8f, 8.2f)
            lineTo(18.6f, 10.6f)
            lineTo(20.4f, 8.2f)
        }
    }.build()
}

/** The drawer's "Company Scheme" glyph: a rosette badge with ribbon tails. */
private val CompanySchemeIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "CompanyScheme",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.7f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            // The badge disc.
            moveTo(16.4f, 8.8f)
            arcToRelative(4.4f, 4.4f, 0f, false, true, -8.8f, 0f)
            arcToRelative(4.4f, 4.4f, 0f, false, true, 8.8f, 0f)
            close()
            // The ribbon tails.
            moveTo(9.5f, 12.4f)
            lineTo(8.1f, 20.6f)
            lineTo(12f, 18.4f)
            lineTo(15.9f, 20.6f)
            lineTo(14.5f, 12.4f)
        }
    }.build()
}

/** The drawer's "Assets" glyph: a safe with a dial and handle. */
private val AssetsIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Assets",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.7f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            // The safe, standing on two short feet.
            moveTo(6f, 4f)
            horizontalLineTo(18f)
            quadTo(20f, 4f, 20f, 6f)
            verticalLineTo(16f)
            quadTo(20f, 18f, 18f, 18f)
            horizontalLineTo(6f)
            quadTo(4f, 18f, 4f, 16f)
            verticalLineTo(6f)
            quadTo(4f, 4f, 6f, 4f)
            close()
            moveTo(7.5f, 18f)
            verticalLineTo(20.4f)
            moveTo(16.5f, 18f)
            verticalLineTo(20.4f)
            // The dial and the handle.
            moveTo(13.4f, 11f)
            arcToRelative(2.9f, 2.9f, 0f, false, true, -5.8f, 0f)
            arcToRelative(2.9f, 2.9f, 0f, false, true, 5.8f, 0f)
            close()
            moveTo(16.6f, 9f)
            verticalLineTo(13f)
        }
    }.build()
}

/** The drawer's "Products" glyph: an isometric parcel box. */
private val ProductsIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Products",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.7f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            // The top, front and side faces of the box.
            moveTo(4f, 9.6f)
            lineTo(9.6f, 6f)
            lineTo(20f, 6f)
            lineTo(14.4f, 9.6f)
            close()
            moveTo(4f, 9.6f)
            lineTo(14.4f, 9.6f)
            lineTo(14.4f, 20f)
            lineTo(4f, 20f)
            close()
            moveTo(14.4f, 9.6f)
            lineTo(20f, 6f)
            lineTo(20f, 16.4f)
            lineTo(14.4f, 20f)
        }
    }.build()
}

/** The drawer's "Labour Items" glyph: a hard hat. */
private val LabourItemsIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "LabourItems",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.7f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            // The dome.
            moveTo(5.6f, 15f)
            quadTo(5.6f, 7.6f, 12f, 7.6f)
            quadTo(18.4f, 7.6f, 18.4f, 15f)
        }
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.2f,
            strokeLineCap = StrokeCap.Round,
        ) {
            // The brim.
            moveTo(3.2f, 15.2f)
            horizontalLineTo(20.8f)
        }
    }.build()
}

/** The drawer's "HRM" glyph: two people over a shared shoulder line. */
private val HrmIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Hrm",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.7f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            // The two heads.
            moveTo(10.7f, 8.4f)
            arcToRelative(2.2f, 2.2f, 0f, false, true, -4.4f, 0f)
            arcToRelative(2.2f, 2.2f, 0f, false, true, 4.4f, 0f)
            close()
            moveTo(17.7f, 8.4f)
            arcToRelative(2.2f, 2.2f, 0f, false, true, -4.4f, 0f)
            arcToRelative(2.2f, 2.2f, 0f, false, true, 4.4f, 0f)
            close()
            // Their shared shoulders.
            moveTo(3.8f, 16.8f)
            arcToRelative(8.2f, 4.2f, 0f, false, true, 16.4f, 0f)
        }
    }.build()
}

/** The drawer's "Admin" glyph: a shield with a tick inside it. */
private val AdminIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Admin",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.7f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            // The shield.
            moveTo(12f, 3f)
            lineTo(18.8f, 5.8f)
            verticalLineTo(11.5f)
            quadTo(18.8f, 17.2f, 12f, 20.8f)
            quadTo(5.2f, 17.2f, 5.2f, 11.5f)
            verticalLineTo(5.8f)
            close()
            // The tick.
            moveTo(9.4f, 11.6f)
            lineTo(11.4f, 13.6f)
            lineTo(15.2f, 9.6f)
        }
    }.build()
}

/** The drawer's "Invoice" glyph: a receipt with a torn edge and line items. */
private val InvoiceIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Invoice",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.7f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            // The receipt, its bottom torn into a zig-zag.
            moveTo(7f, 3f)
            horizontalLineTo(17f)
            quadTo(18.5f, 3f, 18.5f, 4.5f)
            verticalLineTo(19.8f)
            lineTo(15.25f, 18.3f)
            lineTo(12f, 19.8f)
            lineTo(8.75f, 18.3f)
            lineTo(5.5f, 19.8f)
            verticalLineTo(4.5f)
            quadTo(5.5f, 3f, 7f, 3f)
            close()
            // The line items.
            moveTo(8.5f, 7.6f)
            horizontalLineTo(15.5f)
            moveTo(8.5f, 10.6f)
            horizontalLineTo(15.5f)
            moveTo(8.5f, 13.6f)
            horizontalLineTo(12.5f)
        }
    }.build()
}

/**
 * One drawer destination as data, so the user's saved order can place it.
 * With [children] it is a web sidebar group: tapping it opens its submenu.
 */
private data class DrawerEntry(
    val id: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val selected: Boolean,
    val route: String,
    val children: List<DrawerChild> = emptyList(),
)

/** A group's entry, under the web's sidebar-sub id ([id]). */
private data class DrawerChild(val id: String, val label: String, val selected: Boolean, val route: String)

/**
 * The drawer's v2 header: the signed-in user on the brand gradient -- initials,
 * name, email -- with the transaction date and, when the company has more than
 * one branch, a Switch Branch chip. Runs up under the status bar.
 */
@Composable
private fun DrawerHeader(
    userName: String?,
    userEmail: String?,
    transactionDate: String?,
    onSwitchBranch: (() -> Unit)?,
) {
    val ink = MaterialTheme.appColors.onHeroZone
    val heroZone = MaterialTheme.appColors.heroZone
    // On navy white-at-18% read as grey chips; the brand's light blue keeps
    // them in the family. Light looks keep the white wash.
    val chipFill = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
    } else {
        ink.copy(alpha = 0.18f)
    }
    val chipShape = com.example.cashbookbd.ui.theme.PillShape
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(heroZone)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 18.dp),
    ) {
        val initials = userName.orEmpty().trim().split(Regex("\\s+"))
            .filter { it.isNotEmpty() }.take(2).joinToString("") { it.take(1).uppercase() }
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(ink),
            contentAlignment = Alignment.Center,
        ) {
            if (initials.isNotEmpty()) {
                Text(
                    initials,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = AppFontWeight.SemiBold,
                    color = heroZone,
                )
            } else {
                Icon(
                    Icons.Filled.AccountCircle,
                    contentDescription = null,
                    tint = heroZone,
                    modifier = Modifier.size(40.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            userName?.takeIf { it.isNotBlank() } ?: stringResource(R.string.account_signed_in),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = AppFontWeight.SemiBold,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        userEmail?.takeIf { it.isNotBlank() }?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.appColors.onHeroZoneMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            transactionDate?.takeIf { it.isNotBlank() }?.let { date ->
                Text(
                    stringResource(R.string.account_trx_date, date),
                    style = MaterialTheme.typography.labelMedium,
                    color = ink,
                    modifier = Modifier
                        .clip(chipShape)
                        .background(chipFill)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            onSwitchBranch?.let { switch ->
                Text(
                    stringResource(R.string.account_switch_branch),
                    style = MaterialTheme.typography.labelMedium,
                    color = ink,
                    modifier = Modifier
                        .clip(chipShape)
                        .background(chipFill)
                        .clickable(onClick = switch)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/**
 * A divider the user placed between menus on the Arrange Menu page: a plain
 * rule when unnamed, a small uppercase heading when named — as on the web.
 */
@Composable
private fun DrawerSectionDivider(label: String) {
    if (label.isBlank()) {
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.padding(horizontal = 28.dp, vertical = 6.dp),
        )
    } else {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = AppFontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 10.dp, bottom = 2.dp),
        )
    }
}

/**
 * One drawer destination with the brand colours: the selected item sits on a
 * soft primary wash with its icon badge drawn solid; unselected items stay quiet.
 */
@Composable
private fun DrawerItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    /** The web sidebar's per-menu glyph colour; null keeps the quiet default. */
    iconTint: Color?,
    /** Non-null for a group: draws the chevron, turned down while open. */
    expanded: Boolean? = null,
    onClick: () -> Unit,
) {
    // Design C: every glyph sits in a tinted well in its own colour; the
    // selected row is the soft action fill with the well in its dark teal ink.
    val tint = if (selected) {
        MaterialTheme.appColors.onActionSoft
    } else {
        iconTint ?: MaterialTheme.colorScheme.onSurfaceVariant
    }
    NavigationDrawerItem(
        label = {
            Text(label, fontWeight = if (selected) AppFontWeight.SemiBold else AppFontWeight.Normal)
        },
        icon = { MenuIconWell(title = label, tint = tint, icon = icon) },
        badge = expanded?.let { open ->
            {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.rotate(if (open) 90f else 0f),
                )
            }
        },
        // A group is "selected" only while shut: open, its entry carries the mark.
        selected = selected && expanded != true,
        onClick = onClick,
        // M3's default drawer item is a full pill, the one shape the theme's
        // `shapes` mapping can't reach — pin it square, like the controls
        // (owner, 2026-12-07).
        shape = ControlShape,
        colors = NavigationDrawerItemDefaults.colors(
            selectedContainerColor = MaterialTheme.appColors.actionSoft,
            selectedIconColor = MaterialTheme.appColors.onActionSoft,
            selectedTextColor = MaterialTheme.appColors.onActionSoft,
            unselectedContainerColor = Color.Transparent,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurface,
        ),
        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
    )
}

/** A group's entry in the drawer: indented under its group, no icon well (the web's submenu). */
@Composable
private fun DrawerSubItem(label: String, selected: Boolean, onClick: () -> Unit) {
    NavigationDrawerItem(
        label = {
            Text(label, fontWeight = if (selected) AppFontWeight.SemiBold else AppFontWeight.Normal)
        },
        selected = selected,
        onClick = onClick,
        shape = ControlShape,
        colors = NavigationDrawerItemDefaults.colors(
            selectedContainerColor = MaterialTheme.appColors.actionSoft,
            selectedTextColor = MaterialTheme.appColors.onActionSoft,
            unselectedContainerColor = Color.Transparent,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding).padding(start = 40.dp),
    )
}

/** The branch this login works in now, and its usual one while that is another (else blank). */
data class AwayBranch(val working: String, val usual: String)

@Composable
private fun AwayBranchBar(away: AwayBranch) {
    // On a dark page bold amber on an amber wash read as a grey slab with
    // orange shouting from it (owner, 30 Dec 2026). There the words take the
    // page's own ink and the amber stays as the wash and a stripe at the
    // start; on a light page the amber words still read best.
    val colors = MaterialTheme.appColors
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            // On navy a see-through amber over the page reads as a warm navy;
            // the solid tint read as a grey slab (owner, 30 Dec 2026).
            .background(if (dark) colors.warning.copy(alpha = 0.13f) else colors.warning.asTint()),
    ) {
        if (dark) Box(Modifier.width(3.dp).fillMaxHeight().background(colors.warning))
        Text(
            stringResource(R.string.shell_away_branch, away.working, away.usual),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (dark) AppFontWeight.Normal else AppFontWeight.SemiBold,
            color = if (dark) colors.textOnScreen else colors.warning,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

/**
 * The shell's two header counts, kept for the session instead of re-fetched by
 * every screen's shell. The branch count does not change mid-session; the task
 * badge is re-read at most once a minute. Cleared on logout.
 */
object ShellCounts {
    @Volatile var branchCount: Int? = null
    @Volatile var away: AwayBranch? = null
    @Volatile var tasksNew: Int? = null
    @Volatile private var tasksAt = 0L

    fun tasksStale(): Boolean = System.currentTimeMillis() - tasksAt > TASKS_TTL_MS

    fun setTasks(count: Int) {
        tasksNew = count
        tasksAt = System.currentTimeMillis()
    }

    fun clear() {
        branchCount = null
        away = null
        tasksNew = null
        tasksAt = 0L
    }

    private const val TASKS_TTL_MS = 60_000L
}
