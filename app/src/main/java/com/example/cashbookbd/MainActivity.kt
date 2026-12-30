package com.example.cashbookbd

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cashbookbd.core.withAppLanguage
import com.example.cashbookbd.core.syncServerLanguage
import com.example.cashbookbd.core.LocalDigits
import com.example.cashbookbd.core.UiDictionary
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AppNavigation
import com.example.cashbookbd.ui.subscription.SubscriptionBlockGate
import com.example.cashbookbd.ui.theme.CashBookbdTheme
import com.example.cashbookbd.ui.theme.ThemeMode

class MainActivity : ComponentActivity() {

    // Read in onWindowFocusChanged too, which can fire outside composition, so it
    // needs to be reachable from the activity rather than only from setContent.
    private val fullScreenManager by lazy {
        ServiceLocator.provideFullScreenManager(applicationContext)
    }

    // The chosen UI language goes onto the base context before anything reads a
    // string, so the first frame is already in that language (no English flash
    // that flips to Bangla once a state arrives).
    override fun attachBaseContext(newBase: Context) {
        val wrapped = newBase.withAppLanguage()
        // Set before the first frame: amounts and dates format through
        // AmountFormat/DateFormat, which read this flag.
        LocalDigits.setBangla(wrapped.resources.configuration.locales.get(0).language == "bn")
        super.attachBaseContext(wrapped)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.example.cashbookbd.core.ServerConfig.init(this)
        // The shared English → Bangla label table (the web's dictionary, shipped
        // as an asset). Loaded before the first frame so no screen flashes English.
        UiDictionary.preload(applicationContext)
        // Honour the last login's "Remember me" choice before any UI reads the
        // stored token: if it was off, this cold start drops the session.
        ServiceLocator.provideAuthRepository(applicationContext).enforceRememberMePolicy()
        // Cached-first cold start: put the last session's settings (permissions,
        // colours, language) in memory before the first frame, so the app opens
        // at once instead of waiting on get-settings. AFTER the policy above —
        // a dropped token takes its cache with it. AppNavigation refreshes.
        ServiceLocator.provideSessionRepository(applicationContext).restoreCached()
        enableEdgeToEdge()
        // Apply the stored choice before the first frame so a full-screen user
        // never sees the bars flash in on launch.
        applySystemBars(fullScreenManager.enabled.value)
        setContent {
            val context = LocalContext.current
            val themeManager = remember { ServiceLocator.provideThemeManager(context) }
            val themeMode by themeManager.mode.collectAsStateWithLifecycle()
            val fullScreen by fullScreenManager.enabled.collectAsStateWithLifecycle()
            LaunchedEffect(fullScreen) { applySystemBars(fullScreen) }
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT, ThemeMode.MODERN -> false
                ThemeMode.DARK -> true
            }
            // Modern is drawn on the brand navy (ModernPalette), so the bar
            // icons and the user's own colours follow the dark set.
            val darkSurfaces = darkTheme || themeMode == ThemeMode.MODERN

            // The bar icons follow the APP's theme, not the device's:
            // enableEdgeToEdge() picks them from the system setting, so a
            // dark-mode phone running the (default) light theme drew white
            // clock and battery icons on the white canvas.
            //
            // v2: a screen drawn on the brand gradient under the status bar
            // (the sign-in hero, the shell's top bar) asks for white icons
            // through LightStatusBarIcons; the decision is made HERE, once, so
            // two screens crossfading in and out cannot overwrite each other.
            val overGradient = com.example.cashbookbd.ui.components.StatusBarOverGradient.active
            LaunchedEffect(darkSurfaces, overGradient) {
                WindowInsetsControllerCompat(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkSurfaces && !overGradient
                    isAppearanceLightNavigationBars = !darkSurfaces
                }
            }

            // The colours this user picked for themselves, one set per mode
            // (the web applies the same ones as CSS variables). They arrive on
            // the session's get-settings payload, so a fresh login or a
            // settings refresh recolours the running app without a restart.
            val sessionState by remember { ServiceLocator.provideSessionManager(context) }
                .state.collectAsStateWithLifecycle()
            val userTheme = sessionState.settings?.let {
                if (darkSurfaces) it.userThemeDark else it.userThemeLight
            }

            // Follow the language the SERVER resolved for this user — the same
            // rule the web applies (users.lang -> branch ui_language -> company
            // local_language). A choice made with the in-app switch wins; when
            // there is none, this recreates the activity once if the language
            // differs, so Settings -> Language reaches the app.
            val serverLanguage = sessionState.settings?.serverLanguage
            LaunchedEffect(serverLanguage) {
                syncServerLanguage(context, serverLanguage)
            }

            // The account menu's Text size, on top of the phone's own Font size.
            val textScale by com.example.cashbookbd.core.TextSizePref.scale(context)
                .collectAsStateWithLifecycle()
            val density = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides
                    androidx.compose.ui.unit.Density(density.density, density.fontScale * textScale),
            ) {
            CashBookbdTheme(
                darkTheme = darkTheme,
                classic = themeMode == ThemeMode.LIGHT,
                userTheme = userTheme,
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    // ⚠️ ABOVE AppNavigation, not inside it. Once a company's
                    // grace period is over the API refuses every call, so a
                    // block drawn per screen would be the same message on every
                    // screen in turn with nothing working in between. One gate
                    // at the top, and the app simply is not there.
                    // Outermost: a mandatory app update blocks even login.
                    com.example.cashbookbd.ui.update.AppUpdateGate {
                    SubscriptionBlockGate {
                        // Signed in but no company yet: the business form, and
                        // never the shell (the server refuses its every call).
                        com.example.cashbookbd.ui.onboarding.BusinessRequiredGate {
                            com.example.cashbookbd.ui.whyfailed.WhyFailedHost {
                                AppNavigation()
                            }
                        }
                    }
                    }
                }
            }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // A transient swipe, or returning from another app, brings the bars back.
        // Re-assert the stored choice — reading it here rather than always hiding
        // is what stops full screen creeping back on after the user turns it off.
        if (hasFocus) applySystemBars(fullScreenManager.enabled.value)
    }

    /**
     * Shows or hides the status and navigation bars.
     *
     * When hidden, the bars still slide in temporarily on an edge swipe and hide
     * themselves again, which keeps back/home reachable without leaving a
     * permanent gap. Either way the window stays edge-to-edge, so turning this
     * off simply restores the insets that Scaffold already pads for.
     */
    private fun applySystemBars(fullScreen: Boolean) {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            if (fullScreen) {
                systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            } else {
                show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
}
