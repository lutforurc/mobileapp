package com.example.cashbookbd.ui.login

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.cashbookbd.ui.theme.BrandSheet
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.components.PasswordToggle
import com.example.cashbookbd.ui.theme.faint
import com.example.cashbookbd.ui.theme.asTint
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.AppShape
import com.example.cashbookbd.ui.components.AppTextField
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Switch
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.IconButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import com.example.cashbookbd.R
import androidx.compose.ui.graphics.graphicsLayer
import com.example.cashbookbd.data.repository.DeviceLimitBlock
import com.example.cashbookbd.data.repository.LoginDevice
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.theme.accents
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    onRegisterClick: () -> Unit,
    onForgotPasswordClick: () -> Unit = {},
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
    var logoTaps by remember { mutableIntStateOf(0) }
    var lastLogoTap by remember { mutableLongStateOf(0L) }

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

    // The hero is a dark brand gradient running up under the status bar; the
    // theme's dark status-bar icons would vanish on it.
    LightStatusBarIcons()

    // The card rises into place once, on first show -- not on every recomposition.
    val entered = remember { MutableTransitionState(false).apply { targetState = true } }
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        // The app-wide background is the brand teal; below the hero this screen
        // keeps the neutral surface, which the card and links are drawn for.
        containerColor = MaterialTheme.colorScheme.surface,
        // The hero runs under the status bar; the content insets itself below.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // The band grows with the screen, so a tall phone does not leave the
            // card stranded at the top over an empty lower half. The gap above
            // the badge is worked back from it: the card's top edge should sit
            // [CardOverlap] inside the band whatever the height.
            val heroHeight = (maxHeight * HeroFraction).coerceAtLeast(MinHeroHeight)
            val topGap = (heroHeight - statusBarTop - CardOverlap - BadgeHeight - BadgeToCard)
                .coerceAtLeast(16.dp)

            LoginHero(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .imePadding()
                    .padding(start = 20.dp, end = 20.dp, top = topGap, bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // The tenant's own logo (src/tenants/<key>/res/drawable/logo.png),
                // on a white badge: the mark's ink is dark, and the badge keeps it
                // legible on the gradient in both themes. Not logo_dark: only the
                // default tenant ships one, so another tenant in dark mode would
                // show CashBookBD's mark instead of its own.
                //
                // ⚠️ ALSO THE HIDDEN DOOR TO "Change server". Five quick taps, or a
                // long press, open the dialog -- the way Android's Developer
                // options open. There is no visible link: ordinary users never
                // need to change server, and the admins who do are told the
                // gesture. No ripple and no countdown toast, so nothing gives it away.
                Box(
                    modifier = Modifier
                        .shadow(18.dp, BadgeShape, spotColor = BrandSheet.BlueDeep)
                        .clip(BadgeShape)
                        .background(BrandSheet.White)
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                ) {
                    androidx.compose.foundation.Image(
                        painter = androidx.compose.ui.res.painterResource(R.drawable.logo),
                        contentDescription = stringResource(R.string.app_name),
                        modifier = Modifier
                            .width(148.dp)
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onLongPress = { showServerDialog = true },
                                    onTap = {
                                        val now = System.currentTimeMillis()
                                        logoTaps = if (now - lastLogoTap <= LOGO_TAP_GAP_MS) logoTaps + 1 else 1
                                        lastLogoTap = now
                                        if (logoTaps >= LOGO_TAPS_TO_OPEN) {
                                            logoTaps = 0
                                            showServerDialog = true
                                        }
                                    },
                                )
                            },
                    )
                }
                if (showServerDialog) {
                    ServerSelectorDialog(onClose = { showServerDialog = false })
                }

                Spacer(Modifier.height(BadgeToCard))

                AnimatedVisibility(
                    visibleState = entered,
                    enter = fadeIn(tween(EnterMillis)) +
                        slideInVertically(tween(EnterMillis)) { it / 10 },
                ) {
                    // The sign-in card, floating over the lower edge of the hero.
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(
                                elevation = 20.dp,
                                shape = CardShape,
                                ambientColor = BrandSheet.BlueDeep,
                                spotColor = BrandSheet.BlueDeep,
                            )
                            .clip(CardShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.appColors.cardBorder, CardShape)
                            .padding(horizontal = 20.dp, vertical = 24.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.login_welcome_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = AppFontWeight.Bold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.login_welcome_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Spacer(Modifier.height(24.dp))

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

                        Spacer(Modifier.height(16.dp))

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

                        Spacer(Modifier.height(8.dp))

                        // Remember me on the left, Forgot password on the right:
                        // one row instead of two stacked lines.
                        Row(
                            modifier = Modifier.fillMaxWidth(),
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
                                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f),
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
                            Spacer(Modifier.height(16.dp))
                            DeviceLimitPanel(
                                block = block,
                                releasingId = uiState.releasingDeviceId,
                                error = uiState.deviceLimitError,
                                onSignOut = viewModel::releaseDevice,
                                onDismiss = viewModel::dismissDeviceLimit,
                            )
                        }

                        Spacer(Modifier.height(20.dp))

                        // Taller than the form default: the one action on this
                        // screen, and the height of the fields above it.
                        PrimaryButton(
                            text = stringResource(R.string.login_button),
                            onClick = {
                                keyboardController?.hide()
                                viewModel.login()
                            },
                            enabled = uiState.isSubmitEnabled,
                            isLoading = uiState.isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(LoginButtonHeight),
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                // Mirrors the web sign-in's "Register your company" affordance.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.login_new_here),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LinkButton(
                        text = stringResource(R.string.login_register_company),
                        onClick = onRegisterClick,
                        enabled = !uiState.isLoading,
                    )
                }
            }
        }
    }
}

/** The gradient band's share of the screen height, and its floor on short screens. */
private const val HeroFraction = 0.45f
private val MinHeroHeight = 300.dp

/** How far the card's top edge reaches up into the band. */
private val CardOverlap = 72.dp

/** The logo badge's drawn height (148dp-wide logo plus its padding), and the gap below it. */
private val BadgeHeight = 146.dp
private val BadgeToCard = 28.dp

private val LoginButtonHeight = 50.dp
private val CardShape = RoundedCornerShape(24.dp)
private val BadgeShape = RoundedCornerShape(22.dp)
private const val EnterMillis = 450

/**
 * The brand band at the top of the sign-in screen: Blue Deep into Teal, a
 * curved lower edge, and two faint rings for depth. Brand colours only, so it
 * reads the same in light and dark -- the card below carries the theme.
 */
@Composable
private fun LoginHero(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val curve = size.height * 0.16f
        val band = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width, size.height - curve)
            quadraticTo(size.width / 2f, size.height + curve, 0f, size.height - curve)
            close()
        }
        drawPath(
            path = band,
            brush = Brush.linearGradient(
                colors = listOf(BrandSheet.BlueDeep, BrandSheet.TealDeep, BrandSheet.TealPrimary),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height),
            ),
        )
        clipPath(band) {
            drawCircle(
                color = BrandSheet.White.copy(alpha = 0.08f),
                radius = size.width * 0.42f,
                center = Offset(size.width * 0.95f, size.height * 0.05f),
            )
            drawCircle(
                color = BrandSheet.White.copy(alpha = 0.06f),
                radius = size.width * 0.28f,
                center = Offset(size.width * 0.02f, size.height * 0.78f),
            )
            drawCircle(
                color = BrandSheet.White.copy(alpha = 0.10f),
                radius = size.width * 0.05f,
                center = Offset(size.width * 0.18f, size.height * 0.22f),
            )
        }
    }
}

/**
 * Light status-bar icons while the sign-in screen is shown; the theme's own
 * choice again once it leaves.
 *
 * ⚠️ Applied AFTER the first frame. MainActivity sets the icons from the theme
 * in a LaunchedEffect of its own, which runs after this screen's effects are
 * set up -- set here straight away, it was simply overwritten.
 */
@Composable
private fun LightStatusBarIcons() {
    val view = LocalView.current
    if (view.isInEditMode) return
    val lightTheme = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val controller = remember(view) {
        (view.context as? android.app.Activity)?.window?.let { WindowCompat.getInsetsController(it, view) }
    }
    LaunchedEffect(controller, lightTheme) {
        withFrameNanos { }
        controller?.isAppearanceLightStatusBars = false
    }
    DisposableEffect(controller, lightTheme) {
        onDispose { controller?.isAppearanceLightStatusBars = lightTheme }
    }
}

/** Taps on the logo that open Change server, and the longest pause between two of them. */
private const val LOGO_TAPS_TO_OPEN = 5
private const val LOGO_TAP_GAP_MS = 800L

@Composable
private fun DeviceLimitPanel(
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
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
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
