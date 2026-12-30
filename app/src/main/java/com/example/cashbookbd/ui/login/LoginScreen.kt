package com.example.cashbookbd.ui.login

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import com.example.cashbookbd.ui.components.LightStatusBarIcons
import androidx.compose.foundation.Image
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.runtime.key
import com.example.cashbookbd.core.ServerConfig
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAddAlt1
import androidx.compose.material3.HorizontalDivider
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.AppLoader
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.cashbookbd.BuildConfig
import com.example.cashbookbd.R
import com.example.cashbookbd.data.repository.DeviceLimitBlock
import com.example.cashbookbd.data.repository.LoginDevice
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PasswordToggle
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.AppShape
import com.example.cashbookbd.ui.theme.SmallCornerRadius
import com.example.cashbookbd.ui.theme.SmallShape
import com.example.cashbookbd.ui.theme.accents
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.asStripe
import com.example.cashbookbd.ui.theme.asTint
import com.example.cashbookbd.ui.theme.faint
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    onRegisterClick: () -> Unit,
    onForgotPasswordClick: () -> Unit = {},
    onCustomerLoginClick: () -> Unit = {},
    onEmployeeLoginClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: LoginViewModel = viewModel(
        factory = LoginViewModel.provideFactory(LocalContext.current)
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current

    // The hidden Change server gesture on the logo (see the logo below).
    var showServerDialog by remember { mutableStateOf(false) }

    // Navigate away once, when login succeeds.
    LaunchedEffect(uiState.isLoginSuccessful) {
        if (uiState.isLoginSuccessful) onLoginSuccess()
    }

    // Surface errors in a snackbar.
    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { message ->
            scope.launch {
                snackbarHostState.showSnackbar(message)
                viewModel.onErrorShown()
            }
        }
    }

    // Rebuilt when the server changes, so Google and New Company follow it.
    var server by remember { mutableStateOf(ServerConfig.currentBaseUrl) }
    if (showServerDialog) {
        ServerSelectorDialog(
            onClose = { showServerDialog = false },
            onServerChanged = {
                server = ServerConfig.currentBaseUrl
                viewModel.loadDemoCards()
            },
        )
    }

    // The whole screen is the brand zone with its bars; the form is a band
    // floating in the middle of it (see AuthScaffold).
    key(server) {
    AuthScaffold(
        snackbarHostState = snackbarHostState,
        modifier = modifier,
        heroFills = true,
        backdrop = { LoginBars(Modifier.matchParentSize()) },
        hero = {
            // ⚠️ THE LOGO IS ALSO THE HIDDEN DOOR TO "Change server". Five quick
            // taps, or a long press, open the dialog -- the way Android's
            // Developer options open. There is no visible link: ordinary users
            // never need to change server, and the admins who do are told the
            // gesture. No ripple and no countdown toast, so nothing gives it away.
            LoginBrand(
                logoModifier = Modifier.hiddenServerDoor { showServerDialog = true },
            )
        },
    ) {
        // The card's own heading (owner, 2026-12-04): a short title, so the form reads as a card rather than loose fields.
        Text(
            text = stringResource(R.string.login_welcome_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = AppFontWeight.Bold,
        )
        Spacer(Modifier.height(16.dp))

        AuthCardFields {
        Column {
        // Identifier: email / phone / username
        AppTextField(
            value = uiState.identifier,
            onValueChange = viewModel::onIdentifierChange,
            label = stringResource(R.string.login_identifier_label),
            caption = stringResource(R.string.login_identifier_caption),
            enabled = !uiState.isLoading,
            leadingIcon = Icons.Filled.Person,
            imeAction = ImeAction.Next,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(12.dp))

        // Password
        AppTextField(
            value = uiState.password,
            onValueChange = viewModel::onPasswordChange,
            label = stringResource(R.string.login_password_label),
            caption = stringResource(R.string.login_password_caption),
            enabled = !uiState.isLoading,
            leadingIcon = Icons.Filled.Lock,
            trailingIcon = {
                PasswordToggle(uiState.isPasswordVisible, viewModel::togglePasswordVisibility)
            },
            visualTransformation = if (uiState.isPasswordVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
            keyboardActions = KeyboardActions(
                onDone = {
                    keyboardController?.hide()
                    viewModel.login()
                }
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        }
        }

        Spacer(Modifier.height(8.dp))

        // Remember me on the left, Forgot password on the right:
        // one row instead of two stacked lines.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // When off, the session is dropped on the next cold start.
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(enabled = !uiState.isLoading) {
                        viewModel.onRememberMeChange(!uiState.rememberMe)
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Drawn at 3/4 size, anchored on its left edge so it
                // still lines up with the fields above.
                Switch(
                    checked = uiState.rememberMe,
                    onCheckedChange = { viewModel.onRememberMeChange(it) },
                    enabled = !uiState.isLoading,
                    modifier = Modifier.graphicsLayer(
                        scaleX = 0.75f,
                        scaleY = 0.75f,
                        transformOrigin = TransformOrigin(0f, 0.5f),
                    ),
                )
                Text(
                    text = stringResource(R.string.login_remember_me),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // Password reset by OTP, like the web sign-in's link.
            LinkButton(
                text = stringResource(R.string.login_forgot_password),
                onClick = onForgotPasswordClick,
                enabled = !uiState.isLoading,
            )
        }

        // Plan device limit reached: sign a device out here, then
        // retry -- a port of the web sign-in's DeviceLimitNotice.
        uiState.deviceLimit?.let { block ->
            Spacer(Modifier.height(8.dp))
            DeviceLimitPanel(
                block = block,
                releasingId = uiState.releasingDeviceId,
                error = uiState.deviceLimitError,
                onSignOut = viewModel::releaseDevice,
                onDismiss = viewModel::dismissDeviceLimit,
            )
        }

        Spacer(Modifier.height(12.dp))

        PrimaryButton(
            text = stringResource(R.string.login_button),
            onClick = {
                keyboardController?.hide()
                viewModel.login()
            },
            icon = Icons.AutoMirrored.Filled.Login,
            // Always the solid action (the pale disabled fill looked broken);
            // login() itself ignores a tap while a field is empty.
            isLoading = uiState.isLoading,
            modifier = Modifier.fillMaxWidth(),
        )

        // Staging shows no Google / New Company, nor the "or continue with"
        // line (web 66ed1d6f).
        if (!ServerConfig.isStaging) {
        Spacer(Modifier.height(12.dp))

        // The web sign-in's "or continue with" rule, then its two buttons.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.appColors.divider)
            Text(
                text = stringResource(R.string.login_or_continue_with),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.appColors.divider)
        }

        // Google is missing where the server has no client id: New Company then fills the row.
        GoogleSignInButton(
            snackbarHostState = snackbarHostState,
            onSignedIn = onLoginSuccess,
            enabled = !uiState.isLoading,
            rememberMe = uiState.rememberMe,
            text = "Google",
        ) {
            // Companies are created only on the central server (the web shows
            // this only on app.cashbookbd.com), so a company's own server hides it.
            // A phone that has signed in once already has its company.
            if (ServerConfig.isCentral && !ServerConfig.hasSignedIn) {
                SecondaryButton(
                    text = stringResource(R.string.login_new_company),
                    onClick = onRegisterClick,
                    enabled = !uiState.isLoading,
                    icon = Icons.Filled.PersonAddAlt1,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        }

        // The company's customers have a door of their own (the web's /customer).
        Spacer(Modifier.height(12.dp))
        SecondaryButton(
            text = stringResource(R.string.portal_customer_login),
            onClick = onCustomerLoginClick,
            enabled = !uiState.isLoading,
            icon = Icons.Filled.Person,
            modifier = Modifier.fillMaxWidth(),
        )
        // And the company's employees too: their own attendance, payslips and leave.
        Spacer(Modifier.height(8.dp))
        SecondaryButton(
            text = stringResource(R.string.emp_login_title),
            onClick = onEmployeeLoginClick,
            enabled = !uiState.isLoading,
            icon = Icons.Filled.Badge,
            modifier = Modifier.fillMaxWidth(),
        )

        // Staging demo businesses (web DemoLoginAccounts): the server lists them only on staging.
        val demoCards by viewModel.demoCards.collectAsStateWithLifecycle()
        if (demoCards.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.login_demo_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = AppFontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.login_demo_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            demoCards.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { card ->
                        SecondaryButton(
                            text = demoCardName(card.key, card.name),
                            onClick = { keyboardController?.hide(); viewModel.demoLogin(card.key) },
                            enabled = !uiState.isLoading,
                            trailingIcon = Icons.AutoMirrored.Filled.Login,
                            compact = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
    }
}

/** The web's demoLogin.cards names, in the app's language; an unknown key keeps the server's name. */
@Composable
private fun demoCardName(key: String, fallback: String): String = when (key) {
    "tiles" -> stringResource(R.string.login_demo_tiles)
    "electronics" -> stringResource(R.string.login_demo_electronics)
    "lpg" -> stringResource(R.string.login_demo_lpg)
    "realestate" -> stringResource(R.string.login_demo_realestate)
    "hotel" -> stringResource(R.string.login_demo_hotel)
    "manufacturing" -> stringResource(R.string.login_demo_manufacturing)
    "hrm" -> stringResource(R.string.login_demo_hrm)
    "trading" -> stringResource(R.string.login_demo_trading)
    "general" -> stringResource(R.string.login_demo_general)
    "construction" -> stringResource(R.string.login_demo_construction)
    "resort" -> stringResource(R.string.login_demo_resort)
    "import" -> stringResource(R.string.login_demo_import)
    "rodcement" -> stringResource(R.string.login_demo_rodcement)
    else -> fallback
}

/** The outlined logo alone: the sign-in page's mark, and the customer sign-in's. */
@Composable
internal fun LogoMark(logoModifier: Modifier = Modifier) {
    val whiteInk = BuildConfig.LOGO_HAS_WHITE_INK
    val outline = MaterialTheme.appColors.onHeroZone
    Box(
        modifier = Modifier
            .clip(SmallShape)
            .then(
                if (whiteInk) Modifier.border(1.5.dp, outline, SmallShape)
                else Modifier.background(outline)
            )
            .padding(10.dp),
    ) {
        Image(
            painter = painterResource(if (whiteInk) R.drawable.logo_dark else R.drawable.logo),
            contentDescription = stringResource(R.string.app_name),
            modifier = logoModifier.height(LogoHeight),
        )
    }
}

/**
 * The hidden door to "Change server" on the logo: five quick taps, or a long
 * press, the way Android's Developer options open. Nothing on the page shows it.
 */
@Composable
internal fun Modifier.hiddenServerDoor(onOpen: () -> Unit): Modifier {
    var taps by remember { mutableIntStateOf(0) }
    var lastTap by remember { mutableLongStateOf(0L) }
    return pointerInput(Unit) {
        detectTapGestures(
            onLongPress = { onOpen() },
            onTap = {
                val now = System.currentTimeMillis()
                taps = if (now - lastTap <= LOGO_TAP_GAP_MS) taps + 1 else 1
                lastTap = now
                if (taps >= LOGO_TAPS_TO_OPEN) {
                    taps = 0
                    onOpen()
                }
            },
        )
    }
}

/**
 * The logo, the app's name and its line, in the zone's inks -- the top of the
 * sign-in page, and the whole of [LoginBackdrop].
 *
 * The tenant's logo sits inside a white outline, bare on the blue zone (owner,
 * 2026-12-03: no white tile behind it). That needs the mark in white ink,
 * logo_dark -- and the default set's logo_dark is inherited by every tenant, so
 * BuildConfig.LOGO_HAS_WHITE_INK (app/build.gradle.kts) says whether it is
 * really this tenant's. If not, the tenant's full-colour logo.png keeps a white
 * plate: it was drawn for a light background.
 */
@Composable
private fun LoginBrand(modifier: Modifier = Modifier, logoModifier: Modifier = Modifier) {
    val outline = MaterialTheme.appColors.onHeroZone
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        LogoMark(logoModifier)
        // The app's name under the mark (owner, 2026-12-04). No welcome title
        // here (owner, 2026-12-03): it made the zone taller, and with the
        // keyboard up that pushed the fields out of sight.
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = AppFontWeight.Bold,
            color = outline,
        )
        Text(
            text = stringResource(R.string.login_tagline),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.appColors.onHeroZoneMuted,
        )
    }
}

/**
 * The sign-in page without its card (owner, 2026-12-04): the blue, the brand
 * and the bars. The app's opening screen while it checks the session, so a
 * cold start runs straight into the login page instead of a white flash.
 * [content] goes under the brand -- the loader, or a boot error.
 */
@Composable
fun LoginBackdrop(modifier: Modifier = Modifier, content: @Composable () -> Unit = {}) {
    LightStatusBarIcons()
    Box(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.appColors.heroZone),
    ) {
        LoginBars(Modifier.matchParentSize())
        Column(
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LoginBrand()
            Spacer(Modifier.height(32.dp))
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.appColors.onHeroZone) {
                content()
            }
        }
    }
}

/** The logo's drawn height inside its outline -- with the 10dp padding, a 68dp tile. */
private val LogoHeight = 48.dp

/** A bar is square at the foot, where it stands on the screen's bottom edge. */
private val BarShape = RoundedCornerShape(topStart = SmallCornerRadius, topEnd = SmallCornerRadius)

/**
 * The screen's one decoration: the logo's three rising bars, standing on the
 * bottom edge at the right and running the whole height of the page (owner,
 * 2026-12-04): the first a little short, the next taller, the teal one from top
 * to bottom. Behind the sign-in card they are simply covered by it.
 */
@Composable
private fun LoginBars(modifier: Modifier = Modifier) {
    val step = MaterialTheme.appColors.onHeroZone.asStripe()
    val teal = MaterialTheme.colorScheme.tertiary
    Row(
        modifier = modifier.padding(end = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
        verticalAlignment = Alignment.Bottom,
    ) {
        BarHeights.forEachIndexed { index, fraction ->
            Box(
                Modifier
                    .width(34.dp)
                    .fillMaxHeight(fraction)
                    .background(if (index == BarHeights.lastIndex) teal else step, BarShape),
            )
        }
    }
}

/** Each bar's share of the page's height, left to right. */
private val BarHeights = listOf(0.74f, 0.84f, 0.94f)

/** Taps on the logo that open Change server, and the longest pause between two of them. */
private const val LOGO_TAPS_TO_OPEN = 5
private const val LOGO_TAP_GAP_MS = 800L

@Composable
internal fun DeviceLimitPanel(
    block: DeviceLimitBlock,
    releasingId: Long?,
    error: String?,
    onSignOut: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val amber = MaterialTheme.accents.amber
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShape)
            .border(1.dp, amber.faint(), AppShape)
            .background(amber.asTint())
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = stringResource(R.string.login_device_limit_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = AppFontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.login_dismiss),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        val limitSuffix = block.deviceLimit?.let {
            " " + pluralStringResource(R.plurals.login_device_limit_suffix, it, it)
        }.orEmpty()
        Text(
            text = block.message + limitSuffix,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(Modifier.height(12.dp))
        block.devices.forEach { device ->
            DeviceRow(
                device = device,
                releasing = releasingId == device.id,
                enabled = releasingId == null,
                onSignOut = { onSignOut(device.id) },
            )
            Spacer(Modifier.height(8.dp))
        }
        Text(
            text = stringResource(R.string.login_device_limit_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DeviceRow(
    device: LoginDevice,
    releasing: Boolean,
    enabled: Boolean,
    onSignOut: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, AppShape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = device.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = AppFontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = deviceSubtitle(device),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        if (releasing) {
            AppLoader(modifier = Modifier.size(20.dp))
        } else {
            LinkButton(
                text = stringResource(R.string.login_sign_out),
                onClick = onSignOut,
                enabled = enabled,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun deviceSubtitle(device: LoginDevice): String {
    val prefix = device.ip?.takeIf { it.isNotBlank() }?.let { "$it · " }.orEmpty()
    val used = device.lastUsed?.takeIf { it.isNotBlank() }
    return if (used == null) {
        prefix + stringResource(R.string.login_never_used)
    } else {
        prefix + stringResource(R.string.login_last_used, used)
    }
}
