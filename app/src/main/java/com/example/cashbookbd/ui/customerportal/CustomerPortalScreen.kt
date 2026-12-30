package com.example.cashbookbd.ui.customerportal

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.cashbookbd.R
import com.example.cashbookbd.core.AppLanguage
import com.example.cashbookbd.core.applyLanguageChoice
import com.example.cashbookbd.data.repository.PortalProfile
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.ErrorState
import com.example.cashbookbd.ui.components.LightStatusBarIcons
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.LocalPageBounds
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.ThemeMode
import com.example.cashbookbd.ui.theme.appColors

/** The portal's five menus, in the web's order. */
internal enum class PortalTab(@param:StringRes val label: Int, val icon: ImageVector) {
    OVERVIEW(R.string.portal_tab_overview, Icons.Filled.Dashboard),
    STATEMENT(R.string.portal_tab_statement, Icons.AutoMirrored.Filled.ReceiptLong),
    DUE(R.string.portal_tab_due, Icons.Filled.Schedule),
    INSTALLMENTS(R.string.portal_tab_installments, Icons.Filled.CalendarMonth),
    PAYMENTS(R.string.portal_tab_payments, Icons.Filled.Payments),
}

/** The signed-in customer's side of the app: their dashboard and five menus, and nothing of the staff's. */
@Composable
fun CustomerPortalScreen(
    onSignedOut: () -> Unit,
    viewModel: CustomerPortalViewModel = viewModel(factory = CustomerPortalViewModel.provideFactory(LocalContext.current)),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Opened from an installment reminder: straight to the installments.
    val fromReminder = LocalActivity.current?.intent?.getBooleanExtra(InstallmentReminder.EXTRA_OPEN_INSTALLMENTS, false) == true
    var tab by rememberSaveable { mutableStateOf(if (fromReminder) PortalTab.INSTALLMENTS else PortalTab.OVERVIEW) }
    var changingPassword by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.signedOut) {
        if (state.signedOut) {
            InstallmentReminder.stop(context)
            onSignedOut()
        }
    }
    LaunchedEffect(tab) {
        if (tab == PortalTab.STATEMENT && state.statement == null && !state.isStatementLoading) viewModel.loadStatement()
    }
    val savedText = stringResource(R.string.portal_password_saved)
    LaunchedEffect(state.passwordSaved) {
        if (state.passwordSaved) {
            Toast.makeText(context, com.example.cashbookbd.core.NavigationLabels.of("${savedText}"), Toast.LENGTH_LONG).show()
            changingPassword = false
            viewModel.onPasswordFormClosed()
        }
    }

    val account = state.account
    val forced = account?.mustChangePassword == true
    if (forced || changingPassword) {
        CustomerPasswordScreen(
            forced = forced,
            isBusy = state.isSavingPassword,
            serverProblem = state.passwordProblem,
            onSave = viewModel::changePassword,
            onLeave = {
                if (forced) viewModel.logout() else {
                    changingPassword = false
                    viewModel.onPasswordFormClosed()
                }
            },
        )
        return
    }

    // Android asks at most twice, then never again; without a yes the job stays quiet.
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val owesInstallments = account?.installments?.isNotEmpty() == true
    LaunchedEffect(owesInstallments) {
        if (!owesInstallments) return@LaunchedEffect
        InstallmentReminder.start(context.applicationContext)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    BackHandler(enabled = tab != PortalTab.OVERVIEW) { tab = PortalTab.OVERVIEW }
    LightStatusBarIcons()
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = { PortalMenuBar(tab) { tab = it } },
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner)) {
            PortalHeader(
                profile = account?.profile,
                title = if (tab == PortalTab.OVERVIEW) null else stringResource(tab.label),
                isBusy = state.isLoading,
                onRefresh = viewModel::refresh,
                onChangePassword = { changingPassword = true },
                onLogout = viewModel::logout,
            )
            // The page's place in the window: the loader stands in its middle, as in the staff shell.
            val pageBounds = remember { mutableStateOf(Rect.Zero) }
            CompositionLocalProvider(LocalPageBounds provides pageBounds) {
            Box(Modifier.fillMaxSize().onGloballyPositioned { pageBounds.value = it.boundsInWindow() }) {
                val totals = state.totals
                when {
                    account != null && totals != null -> when (tab) {
                        PortalTab.OVERVIEW -> PortalOverview(account, totals, state.problem?.asText()) { tab = it }
                        PortalTab.STATEMENT -> PortalStatementTab(state, viewModel)
                        PortalTab.DUE -> PortalDueTab(account)
                        PortalTab.INSTALLMENTS -> PortalInstallmentsTab(account)
                        PortalTab.PAYMENTS -> PortalPaymentsTab(account)
                    }
                    state.isLoading -> LoadingState()
                    else -> ErrorState(state.problem?.asText().orEmpty(), onRetry = viewModel::refresh)
                }
            }
            }
        }
    }

    if (state.voucherOpen) PortalVoucherDialog(state.voucher, state.voucherProblem?.asText(), viewModel::closeVoucher)
}

@Composable
private fun PortalMenuBar(selected: PortalTab, onSelect: (PortalTab) -> Unit) {
    val colors = MaterialTheme.appColors
    NavigationBar(containerColor = colors.card, tonalElevation = 0.dp) {
        PortalTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                icon = { Icon(tab.icon, contentDescription = null) },
                label = {
                    Text(
                        stringResource(tab.label),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (tab == selected) AppFontWeight.Bold else null,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = colors.onAction,
                    indicatorColor = colors.action,
                    selectedTextColor = colors.action,
                    unselectedIconColor = colors.textMuted,
                    unselectedTextColor = colors.textMuted,
                ),
            )
        }
    }
}

/** The blue band: who is signed in on the dashboard, the menu's name elsewhere. */
@Composable
private fun PortalHeader(
    profile: PortalProfile?,
    title: String?,
    isBusy: Boolean,
    onRefresh: () -> Unit,
    onChangePassword: () -> Unit,
    onLogout: () -> Unit,
) {
    val colors = MaterialTheme.appColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.heroZone)
            .statusBarsPadding()
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (profile != null) PortalAvatar(profile)
        Column(Modifier.weight(1f)) {
            if (title == null) {
                Text(stringResource(R.string.login_welcome_title), color = colors.onHeroZoneMuted, style = MaterialTheme.typography.bodySmall)
            }
            Text(
                text = title ?: profile?.name.orEmpty(),
                color = colors.onHeroZone,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = AppFontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row {
            IconButton(onClick = onRefresh, enabled = !isBusy) {
                Icon(
                    Icons.Filled.Refresh,
                    stringResource(R.string.portal_refresh),
                    tint = if (isBusy) colors.onHeroZoneMuted.copy(alpha = 0.5f) else colors.onHeroZone,
                )
            }
            PortalMenu(onChangePassword, onLogout)
        }
    }
}

@Composable
private fun PortalAvatar(profile: PortalProfile) {
    val colors = MaterialTheme.appColors
    Box(Modifier.size(44.dp).clip(CircleShape).background(colors.onHeroZone), contentAlignment = Alignment.Center) {
        val initials = profile.name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() }
        Text(initials, color = colors.heroZone, style = MaterialTheme.typography.titleMedium, fontWeight = AppFontWeight.Bold)
        // Over the initials, so a photo that will not load leaves them showing.
        profile.photoUrl?.let {
            AsyncImage(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun PortalMenu(onChangePassword: () -> Unit, onLogout: () -> Unit) {
    val context = LocalContext.current
    val isBangla = LocalConfiguration.current.locales.get(0).language == "bn"
    val themes = remember { ServiceLocator.provideThemeManager(context) }
    val mode by themes.mode.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf(false) }

    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Filled.MoreVert, stringResource(R.string.portal_more), tint = MaterialTheme.appColors.onHeroZone)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            // Named in the language it leads to, so it can be found from the other one.
            MenuRow(if (isBangla) "English" else "বাংলা", Icons.Filled.Language) {
                open = false
                applyLanguageChoice(context, if (isBangla) AppLanguage.ENGLISH else AppLanguage.BANGLA)
            }
            val dark = mode == ThemeMode.DARK
            MenuRow(stringResource(if (dark) R.string.portal_light_mode else R.string.portal_dark_mode), Icons.Filled.Contrast) {
                open = false
                themes.setMode(if (dark) ThemeMode.MODERN else ThemeMode.DARK)
            }
            MenuRow(stringResource(R.string.portal_change_password), Icons.Filled.Lock) { open = false; onChangePassword() }
            MenuRow(stringResource(R.string.login_sign_out), Icons.AutoMirrored.Filled.Logout) { open = false; onLogout() }
        }
    }
}

@Composable
private fun MenuRow(text: String, icon: ImageVector, onClick: () -> Unit) = DropdownMenuItem(
    text = { Text(text) },
    leadingIcon = { Icon(icon, contentDescription = null) },
    onClick = onClick,
)
