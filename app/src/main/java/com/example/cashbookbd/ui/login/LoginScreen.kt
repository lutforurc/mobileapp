package com.example.cashbookbd.ui.login

import androidx.compose.foundation.Image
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

    if (showServerDialog) {
        ServerSelectorDialog(onClose = { showServerDialog = false })
    }

    // Design C: the top half is the brand, nothing to tap; the
    // form is a sheet at the bottom, so every input and the button sit in the
    // thumb half.
    AuthScaffold(
        snackbarHostState = snackbarHostState,
        modifier = modifier,
        heroFills = true,
        backdrop = { LoginBars(Modifier.matchParentSize()) },
        hero = {
            // The tenant's logo inside a white outline, bare on the blue zone
            // (owner, 2026-12-03: no white tile behind it). That needs the mark
            // in white ink, logo_dark -- and the default set's logo_dark is
            // inherited by every tenant, so BuildConfig.LOGO_HAS_WHITE_INK
            // (app/build.gradle.kts) says whether it is really this tenant's.
            // If not, the tenant's full-colour logo.png keeps a white plate:
            // it was drawn for a light background.
            //
            // ⚠️ ALSO THE HIDDEN DOOR TO "Change server". Five quick taps, or a
            // long press, open the dialog -- the way Android's Developer
            // options open. There is no visible link: ordinary users never
            // need to change server, and the admins who do are told the
            // gesture. No ripple and no countdown toast, so nothing gives it away.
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
                    modifier = Modifier
                        .height(LogoHeight)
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
            // No welcome title here (owner, 2026-12-03): it only made the zone taller,
            // and with the keyboard up that pushed the fields out of sight.
        },
    ) {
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
            enabled = uiState.isSubmitEnabled,
            isLoading = uiState.isLoading,
            modifier = Modifier.fillMaxWidth(),
        )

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

/** The logo's drawn height inside its outline -- with the 10dp padding, a 68dp tile. */
private val LogoHeight = 48.dp

/** A bar is square at the foot, where it stands on the sheet. */
private val BarShape = RoundedCornerShape(topStart = SmallCornerRadius, topEnd = SmallCornerRadius)

/**
 * The logo's three rising bars as large solid blocks, standing on the sheet's
 * edge at the right of the zone -- the screen's one decoration. Two in a step
 * up from the zone's blue, the tallest in the brand teal; heights follow the
 * zone, so they keep their proportion on a short phone.
 */
@Composable
private fun LoginBars(modifier: Modifier = Modifier) {
    val step = MaterialTheme.appColors.onHeroZone.asStripe()
    val bars = listOf(
        0.27f to step,
        0.43f to step,
        0.60f to MaterialTheme.colorScheme.tertiary,
    )
    Row(
        modifier = modifier.padding(end = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
        verticalAlignment = Alignment.Bottom,
    ) {
        bars.forEach { (fraction, color) ->
            Box(
                Modifier
                    .width(34.dp)
                    .fillMaxHeight(fraction)
                    .background(color, BarShape),
            )
        }
    }
}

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
