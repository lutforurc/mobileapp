package com.example.cashbookbd.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The owner's design-system sheet, verbatim. These are the only raw hex values
 * in the app — every palette below is written in terms of them, so a change to
 * the brand sheet is a change to this object alone.
 */
object BrandSheet {
    // Brand · Teal & Blue
    val TealPrimary = Color(0xFF1BAFB3)
    val TealDeep = Color(0xFF178A9E)
    val BlueDeep = Color(0xFF1D5379)

    /**
     * The action teal — the colour every button carries, in both themes. A tone
     * below [TealDeep] so white sits on it legibly; it is what the dark theme
     * already used, and the owner asked for that same button colour in light.
     */
    val TealAction = Color(0xFF178090)

    // Accents & Semantic
    val Orange = Color(0xFFE56A35)
    val Coral = Color(0xFFFF8B7B)
    val PinkTint = Color(0xFFFCEFEE)
    val TealTint = Color(0xFFE1EEEE)
    val Success = Color(0xFF4BAE4F)
    val Danger = Color(0xFFEA4335)

    /**
     * The success green every theme shares — paid amounts, the Paid pill, a
     * present/approved status. Deeper and more saturated than [Success], which
     * was too pale to read as text on the light theme's white page (2.8:1);
     * this clears 4.5:1 on the dark card and carries far better on white, and
     * it is the green the web already uses for the same states.
     */
    val SuccessStrong = Color(0xFF16A34A)

    // Ink & Neutrals
    val Ink = Color(0xFF1F2935)
    val Ink500 = Color(0xFF5A6470)
    val Gray400 = Color(0xFFBDBDBD)
    val Line = Color(0xFFE6E6E6)
    val Cloud = Color(0xFFF3F3F3)
    val Canvas = Color(0xFFF8F9FB)

    val White = Color(0xFFFFFFFF)
}

/**
 * The sticky-note palette of My Tasks. Deliberately outside [BrandPalette]:
 * a note is a slip of paper, and paper does not darken with the app's theme —
 * the fallback pastel and its ink stay the same in light and dark, so a note
 * reads the same whichever theme is on. These are the only raw colours allowed
 * outside the palette, named here so the screen writes a token, not a hex.
 */
object StickyNote {
    /** The paper colour when a note carries no colour of its own. */
    val PaperFallback = Color(0xFFFFE5B4)

    /** Ink on a pastel note — dark in both themes, because the paper stays put. */
    val Ink = Color(0xFF1F2935)
}

/**
 * One theme's colours, named by role rather than by shade.
 *
 * This is the single place a colour decision is made: [card] is *the* card
 * colour, [screen] is *the* colour behind the cards, and so on. Both themes are
 * instances of this same class ([LightPalette], [DarkPalette]), and
 * `Theme.kt` maps one instance onto Material's ColorScheme — including the
 * `surfaceContainer*` roles Cards actually draw with. So changing [card] here
 * changes every card, dialog, menu and field in the app at once; no screen ever
 * names a colour of its own.
 */
@Immutable
data class BrandPalette(
    /** Behind the cards — the app's backdrop. */
    val screen: Color,
    /** Text and icons drawn directly on [screen]. */
    val onScreen: Color,
    /** Cards, dialogs, menus, sheets and form fields. */
    val card: Color,
    /** A step up from [card] — table rows and stripes inside a card. */
    val cardRow: Color,
    /** A step above [cardRow] — chips, inputs and selected states on a card. */
    val cardRaised: Color,
    /** Primary text on a [card]. */
    val onCard: Color,
    /** Captions, placeholders and secondary text on a [card]. */
    val onCardMuted: Color,
    /** A quieter fill on a [card] — chips, icon tiles, disabled buttons. */
    val cardMuted: Color,
    /** Filled buttons, table headers, the selected drawer item. Sits on a [card]. */
    val primary: Color,
    /** Text and icons on [primary]. */
    val onPrimary: Color,
    /** A soft [primary]-tinted fill — badges, highlighted rows. */
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    /** The brand's second voice — the deep blue of the signature gradient. */
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    /** The brand's third voice — the light teal of the signature gradient. */
    val tertiary: Color,
    val onTertiary: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    /** Borders that must be noticed. */
    val outline: Color,
    /** Dividers and field borders — quiet. */
    val outlineVariant: Color,
    /** The sheet's signature gradient (teal → blue), for the drawer header. */
    val gradient: List<Color>,
    /** Text and icons drawn on [gradient]. */
    val onGradient: Color,
    /**
     * The top bar's gradient, deep blue into teal (v2 redesign, as on the
     * sign-in screen). Separate from [gradient], which runs the other way and
     * still paints the update gate. Ink on it is [onGradient].
     */
    val headerGradient: List<Color>,
    /** Status and category colours, chosen to be legible on [card]. */
    val accents: AppAccents,
    /**
     * Border colours for the highlight rules ("phrase → coloured box" on report
     * remarks), keyed by the API's palette key. Both themes carry the full set;
     * red stays the pure #FF0000 the owner asked for in either mode.
     */
    val highlight: Map<String, Color>,
    /**
     * Cycling outline colours for per-customer blocks in grouped reports (Sold
     * Units): each buyer's rows read as one coloured group, colour by position —
     * the web report's CUSTOMER_COLORS cycle.
     */
    val customerCycle: List<Color>,
    /**
     * The Building Layout's unit-tile gradients by status (1 Available emerald,
     * 2 Under Dev amber, 3 Completed sky, 4 Sold violet, 0 unknown slate) —
     * the web viewer's tile colours, identical in both themes; tiles always
     * carry [onGradient] ink.
     */
    val unitStatus: Map<Int, List<Color>>,
    /**
     * Drawer section glyph colours by web menu id, copied from the web
     * sidebar's per-menu Tailwind classes (web 0840ff52). Tailwind 500/600
     * reads on both the light and the dark drawer, so both themes share it.
     */
    val menuIcon: Map<String, Color>,
    /**
     * The receivable-ageing bucket ramp (current → watch → chase → overdue):
     * the header navy, the brand teal, the brand orange, then red. It used to
     * be three muted greys and one real colour (the web's `--c-age-*`); the
     * owner found the grey bar dull (2026-12-03), so the scale now runs through
     * the brand's own colours. Each theme has its own steps for its surfaces.
     */
    val ageing: List<Color>,
    /**
     * The categorical chart set (`--c-chart-1…8`), ordered so the first few
     * are the furthest apart — what a two-series chart needs. One deliberate
     * set rather than whatever each chart reached for; identical in both
     * themes, only the chrome around a chart changes.
     */
    val chartSeries: List<Color>,
    /** The dashboard's "Today at a glance" tile hues — the web KpiRow's own. */
    val glance: GlanceHues,

    // ——— Design C (2026-12-03): solid zones and soft fills, no gradients ———
    /** The solid blue zone on top — the top bar and the hero under it. */
    val heroZone: Color,
    /** Ink on [heroZone]. */
    val onHeroZone: Color,
    /** Secondary ink on [heroZone] — captions under the hero figure. */
    val onHeroZoneMuted: Color,
    /** A form field's borderless fill. */
    val fieldFill: Color,
    /** A disabled primary button's fill — light teal, never a grey slab. */
    /** Fill of the primary button: the header blue, so a screen has one heavy colour (owner, 2026-12-03). */
    val buttonFill: Color,
    /** A disabled primary button: [buttonSoft] fill with [onButtonSoft] ink. */
    val buttonSoft: Color,
    val onButtonSoft: Color,
    val actionSoft: Color,
    /** Ink on [actionSoft]. */
    val onActionSoft: Color,
    /**
     * Danger as small text. The accent red is for shapes and icons; as text on
     * a white sheet it is too light, so text takes this deeper tone.
     */
    val dangerText: Color,
    /**
     * The form sheet of the signed-out screens. Light: a pale tint of the
     * header blue rather than pure white (owner, 2026-12-03); dark: the card.
     */
    val authSheet: Color,
    /** A field's fill on [authSheet] -- [fieldFill] would vanish into the tint. */
    val authFieldFill: Color,
    /**
     * How strongly a report table's grid lines show (the ink at this alpha).
     * On the navy of Modern the usual 0.3 drew a bright white mesh over every
     * table, so that palette asks for less.
     */
    val gridLineAlpha: Float = 0.3f,
    /** Secondary ink on the page is the page ink at this alpha; 1 means no grey. */
    val mutedInkAlpha: Float = 0.8f,
    /**
     * The dashboard's red -- money going out, a loss, a negative stock -- when a
     * palette wants something other than its accent red there. Null: the red.
     */
    val dashboardOut: Color? = null,
)

/**
 * The four KPI tiles' sparkline hues (the web's teal-500 / amber-500 /
 * cyan-500, and the body grey for vouchers). One value in both modes, exactly
 * as the web's tokens hold them.
 */
@Immutable
data class GlanceHues(
    val sales: Color,
    val purchase: Color,
    val customers: Color,
    val vouchers: Color,
)

/** Shared by both palettes — the web keeps these constant across modes. */
private val GlanceHueSet = GlanceHues(
    sales = Color(0xFF14B8A6),
    purchase = Color(0xFFF59E0B),
    customers = Color(0xFF06B6D4),
    vouchers = Color(0xFF59636F),
)

/** The web's categorical chart colours, constant across modes. */
private val ChartSeriesColors = listOf(
    Color(0xFF2B5FD9),
    Color(0xFF12A66E),
    Color(0xFFE08A0C),
    Color(0xFFCB3A4C),
    Color(0xFF7C5CE0),
    Color(0xFF12A2C4),
    Color(0xFFD9527E),
    Color(0xFF6E7885),
)

/**
 * The chart lines a step lighter for the dark and navy cards, where the shared
 * blue #2B5FD9 all but disappears.
 */
val ChartSeriesOnDark = listOf(
    Color(0xFF7FB2FF),
    Color(0xFF3DD68C),
    Color(0xFFFFB547),
    Color(0xFFFF7A8A),
    Color(0xFFB79CFF),
    Color(0xFF4FD6F0),
    Color(0xFFFF8FB5),
    Color(0xFFB8C4D0),
)

/** The web FlatLayout's tile gradients, shared by both palettes. */
private val MenuIconColors: Map<String, Color> = mapOf(
    "dashboard" to Color(0xFF0EA5E9),           // sky-500
    "delivery_dashboard" to Color(0xFF0EA5E9),  // sky-500, part of the web's Dashboard group
    "reseller" to Color(0xFFF59E0B),            // amber-500
    "transaction" to Color(0xFF10B981),         // emerald-500
    "invoice" to Color(0xFF8B5CF6),             // violet-500
    "branch-transfer" to Color(0xFF06B6D4),     // cyan-500
    "reports" to Color(0xFF3B82F6),             // blue-500
    "financial_statement" to Color(0xFFD946EF), // fuchsia-500
    "product_tracking" to Color(0xFFF97316),    // orange-500
    "company_scheme" to Color(0xFFEAB308),      // yellow-500
    "quotation" to Color(0xFF0D9488),           // teal-600, the web's FiFileText
    "lpg" to Color(0xFFF97316),                 // orange-500, the web's FaFire
    "requisition" to Color(0xFF14B8A6),         // teal-500
    "production" to Color(0xFF0891B2),          // cyan-600
    "import" to Color(0xFF0284C7),              // sky-600, the web's FaShip
    "help" to Color(0xFFD97706),                // amber-600, the web's FiHelpCircle
    "real-estate" to Color(0xFFF43F5E),         // rose-500
    "hotel" to Color(0xFFEC4899),               // pink-500
    "asset" to Color(0xFF6366F1),               // indigo-500
    "products" to Color(0xFF65A30D),            // lime-600
    "labour_items" to Color(0xFFEA580C),        // orange-600
    "admin" to Color(0xFFEF4444),               // red-500
    "vr_settings" to Color(0xFF6366F1),         // indigo-500
    "hrm" to Color(0xFF22C55E),                 // green-500
    "customer-supplier" to Color(0xFFA855F7),   // purple-500
    "al-charts" to Color(0xFFE11D48),           // rose-600
    "legacy" to Color(0xFF64748B),              // slate-500 (mobile-only)
    "subscription" to Color(0xFFD97706),        // amber-600, the web's help/header slot
)

private val UnitStatusGradients: Map<Int, List<Color>> = mapOf(
    1 to listOf(Color(0xFF34D399), Color(0xFF10B981), Color(0xFF0F766E)),
    2 to listOf(Color(0xFFFBBF24), Color(0xFFF59E0B), Color(0xFFB45309)),
    3 to listOf(Color(0xFF38BDF8), Color(0xFF0EA5E9), Color(0xFF1D4ED8)),
    4 to listOf(Color(0xFFA78BFA), Color(0xFF7C3AED), Color(0xFF4C1D95)),
    0 to listOf(Color(0xFF94A3B8), Color(0xFF64748B), Color(0xFF334155)),
)

/**
 * Light: a white-canvas theme — near-white backdrop, white cards and fields
 * with quiet grey outlines, Ink text, and the brand colours kept to accents
 * (labels, buttons, headers) rather than painted across the screen.
 */
val LightPalette = BrandPalette(
    // Canvas, not pure white: cards and fields are white, so the barely-grey
    // backdrop is what lets them read as raised at all.
    screen = BrandSheet.Canvas,
    onScreen = BrandSheet.Ink,
    card = BrandSheet.White,
    cardRow = BrandSheet.Canvas,
    cardRaised = BrandSheet.Cloud,
    onCard = BrandSheet.Ink,
    onCardMuted = BrandSheet.Ink500,
    cardMuted = BrandSheet.Cloud,
    // Blue·deep, not a teal: filled buttons and table headers carry white text,
    // and the teals are too light for that (white on Teal·primary is 2.7:1).
    // The blue end of the signature gradient is the accent that reads on white.
    primary = BrandSheet.BlueDeep,
    onPrimary = BrandSheet.White,
    primaryContainer = BrandSheet.TealTint,
    onPrimaryContainer = Color(0xFF05343C),
    secondary = BrandSheet.TealDeep,
    onSecondary = BrandSheet.White,
    secondaryContainer = Color(0xFFD4E4EF),
    onSecondaryContainer = Color(0xFF0C1D27),
    tertiary = BrandSheet.TealPrimary,
    onTertiary = BrandSheet.White,
    tertiaryContainer = Color(0xFFC5EDEE),
    onTertiaryContainer = Color(0xFF003436),
    outline = Color(0xFF8B939C),
    outlineVariant = BrandSheet.Gray400,
    gradient = listOf(BrandSheet.TealPrimary, BrandSheet.BlueDeep),
    onGradient = BrandSheet.White,
    headerGradient = listOf(BrandSheet.BlueDeep, BrandSheet.TealDeep, BrandSheet.TealPrimary),
    accents = AppAccents(
        blue = BrandSheet.BlueDeep,
        green = BrandSheet.Success,
        red = BrandSheet.Danger,
        purple = Color(0xFF7048E8),
        amber = BrandSheet.Orange,
        rose = Color(0xFFC94F3E),
    ),
    highlight = mapOf(
        "red" to Color(0xFFFF0000),
        "amber" to Color(0xFFF59E0B),
        "green" to Color(0xFF22C55E),
        "blue" to Color(0xFF3B82F6),
        "purple" to Color(0xFFA855F7),
        "pink" to Color(0xFFEC4899),
        "gray" to Color(0xFF6B7280),
    ),
    // The web report's cycle verbatim: blue, emerald, amber, violet, pink,
    // cyan, lime, rose.
    customerCycle = listOf(
        Color(0xFF2563EB),
        Color(0xFF059669),
        Color(0xFFD97706),
        Color(0xFF7C3AED),
        Color(0xFFDB2777),
        Color(0xFF0891B2),
        Color(0xFF65A30D),
        Color(0xFFE11D48),
    ),
    unitStatus = UnitStatusGradients,
    menuIcon = MenuIconColors,
    ageing = listOf(
        Color(0xFF1D5379),
        Color(0xFF1BAFB3),
        Color(0xFFE56A35),
        Color(0xFFD8394B),
    ),
    chartSeries = ChartSeriesColors,
    glance = GlanceHueSet,
    heroZone = BrandSheet.BlueDeep,
    onHeroZone = BrandSheet.White,
    onHeroZoneMuted = Color(0xFFC9D9E6),
    fieldFill = Color(0xFFEEF1F5),
    buttonFill = BrandSheet.BlueDeep,
    buttonSoft = Color(0xFFDCE8F1),
    onButtonSoft = BrandSheet.BlueDeep,
    actionSoft = Color(0xFFD5ECEE),
    onActionSoft = Color(0xFF0F5F6B),
    dangerText = Color(0xFFC5281C),
    // White fields on the tint: 1.13:1, the same step fieldFill has on white.
    authSheet = Color(0xFFEDF2F7),
    authFieldFill = BrandSheet.White,
)

/**
 * Classic Light: the "Light" of the Light | Dark | Modern control, taking the
 * neutrals of the web's classic design (`:root` in its theme/tokens.css) — the
 * page, the ink, the lines.
 *
 * ⚠️ THE BRAND COLOURS DO NOT MOVE WITH THE MODE (owner, 2026-12-07): the top
 * zone, the buttons and `primary` are the same navy in Light, Dark and Modern.
 * The first Light painted them the web's classic blue (#2B5FD9) and the owner
 * turned it down on sight. So nothing here may restate heroZone, buttonFill,
 * primary, secondary or the gradient.
 */
val ClassicLightPalette = LightPalette.copy(
    screen = Color(0xFFF4F7FA),         // --c-whiten
    onScreen = Color(0xFF1A2029),       // --c-black
    onCard = Color(0xFF1A2029),
    onCardMuted = Color(0xFF59636F),    // --c-body
    cardRow = Color(0xFFF7F9FB),        // gray-50
    cardRaised = Color(0xFFEEF2F6),     // gray-100
    cardMuted = Color(0xFFEEF2F6),
    outline = Color(0xFF8590A0),        // --c-bodydark2
    outlineVariant = Color(0xFFCBD3DE), // gray-300
    accents = LightPalette.accents.copy(red = Color(0xFFCB3A4C)), // --c-danger
    fieldFill = Color(0xFFEEF2F6),
)

/**
 * Dark: neutral graphite surfaces with the brand teal kept for emphasis.
 *
 * The mistake worth not repeating: the first dark theme painted every backdrop
 * and card in deep teal, so the whole app read as one blue-green wash. Here the
 * surfaces are a barely-blue near-black behind slate cards — screen → card →
 * row → chip step in lightness alone — and the brand teal comes back only where
 * it means something: [primary], buttons, headers, links and the signature
 * gradient. This is the palette that was trialled as "Dark V2" on the Dashboard
 * and is now the app's one dark theme. Contrast on the card: body text 13.4:1,
 * captions 6.9:1.
 */
val DarkPalette = BrandPalette(
    screen = Color(0xFF0D1117),
    onScreen = Color(0xFFE6EDF3),
    card = Color(0xFF161D24),
    cardRow = Color(0xFF1D252E),
    cardRaised = Color(0xFF242E39),
    onCard = Color(0xFFE6EDF3),
    onCardMuted = Color(0xFF9AA7B4),
    cardMuted = Color(0xFF1D252E),
    primary = Color(0xFF178090),
    onPrimary = BrandSheet.White,
    primaryContainer = Color(0xFF173C46),
    onPrimaryContainer = BrandSheet.TealTint,
    secondary = Color(0xFF8FB8D6),
    onSecondary = Color(0xFF0E2C42),
    secondaryContainer = Color(0xFF25384C),
    onSecondaryContainer = Color(0xFFD9E6F2),
    tertiary = Color(0xFF6FD3D6),
    onTertiary = Color(0xFF00393B),
    tertiaryContainer = Color(0xFF124A4D),
    onTertiaryContainer = Color(0xFFC5EDEE),
    outline = Color(0xFF465361),
    outlineVariant = Color(0xFF2B3540),
    gradient = listOf(Color(0xFF17808F), BrandSheet.BlueDeep),
    onGradient = BrandSheet.White,
    // A step darker than light's, so the bar does not glare over a dark page.
    headerGradient = listOf(BrandSheet.BlueDeep, Color(0xFF17808F), BrandSheet.TealDeep),
    accents = AppAccents(
        blue = Color(0xFF5AA9E6),
        green = Color(0xFF5FCB72),
        red = Color(0xFFFF7A6B),
        purple = Color(0xFFB58BE8),
        amber = Color(0xFFF0A050),
        rose = Color(0xFFF58BAE),
    ),
    highlight = mapOf(
        "red" to Color(0xFFFF0000),
        "amber" to Color(0xFFFBBF24),
        "green" to Color(0xFF4ADE80),
        "blue" to Color(0xFF60A5FA),
        "purple" to Color(0xFFC084FC),
        "pink" to Color(0xFFF472B6),
        "gray" to Color(0xFF9CA3AF),
    ),
    // The same cycle, one step lighter so the outlines carry on dark surfaces.
    customerCycle = listOf(
        Color(0xFF60A5FA),
        Color(0xFF34D399),
        Color(0xFFFBBF24),
        Color(0xFFA78BFA),
        Color(0xFFF472B6),
        Color(0xFF22D3EE),
        Color(0xFFA3E635),
        Color(0xFFFB7185),
    ),
    unitStatus = UnitStatusGradients,
    menuIcon = MenuIconColors,
    // The web's dark-mode `--c-age-*` overrides: a colour that reads as muted
    // on white is still bright against a dark card, so the ramp dims with it.
    ageing = listOf(
        Color(0xFF5A9BCB),
        Color(0xFF3CC3C7),
        Color(0xFFF08A5B),
        Color(0xFFEF6B77),
    ),
    chartSeries = ChartSeriesOnDark,
    glance = GlanceHueSet,
    // The same navy as every other mode (owner, 2026-12-07: the zone's colour
    // does not change with the mode). It was a step darker, #17405E, before.
    heroZone = BrandSheet.BlueDeep,
    onHeroZone = BrandSheet.White,
    onHeroZoneMuted = Color(0xFFC9D9E6),
    // The chip/input step: lighter than both the card and the screen, so a
    // borderless field still reads as a box on either.
    fieldFill = Color(0xFF242E39),
    // Dark: the header blue sinks into the page, so the button is a step brighter.
    buttonFill = Color(0xFF2F6E9E),
    buttonSoft = Color(0xFF1B3345),
    onButtonSoft = Color(0xFFA9C7DE),
    actionSoft = Color(0xFF173C46),
    onActionSoft = Color(0xFF9FD8DE),
    // The dark accent red already reads as text on dark surfaces.
    dangerText = Color(0xFFFF7A6B),
    // Dark was never white: the sheet stays the card, fields keep their fill.
    authSheet = Color(0xFF161D24),
    authFieldFill = Color(0xFF242E39),
)

/**
 * Brand accent colours used by the dashboard cards and status text. These sit
 * outside the M3 [androidx.compose.material3.ColorScheme], so each
 * [BrandPalette] carries its own set, picked to stay legible on that palette's
 * card colour.
 *
 * Provided via [LocalAppAccents] from `CashBookbdTheme`; read as
 * `MaterialTheme.accents`.
 */
@Immutable
data class AppAccents(
    val blue: Color,
    val green: Color,
    val red: Color,
    val purple: Color,
    val amber: Color,
    /** H/O panel title. */
    val rose: Color,
)

val LocalBrandPalette = staticCompositionLocalOf { LightPalette }

/**
 * The current theme's [BrandPalette] — for the few things Material's
 * ColorScheme has no role for (the signature gradient, the row/chip steps).
 * Everything else should keep reading `MaterialTheme.colorScheme`.
 */
val MaterialTheme.brand: BrandPalette
    @Composable
    @ReadOnlyComposable
    get() = LocalBrandPalette.current

/** Brand accents for the current theme. */
val MaterialTheme.accents: AppAccents
    @Composable
    @ReadOnlyComposable
    get() = LocalBrandPalette.current.accents

/** "#RRGGBB" (or anything android.graphics.Color reads) → Color; junk → null. */
private fun parseUserColor(hex: String?): Color? =
    hex?.trim()?.takeIf { it.isNotEmpty() }?.let { value ->
        runCatching { Color(android.graphics.Color.parseColor(value)) }.getOrNull()
    }

/**
 * This palette with the user's own colours laid over it (api a7484e3e — the
 * web writes the same choices onto its CSS variables). Only the roles that
 * translate cleanly are moved; everything derived stays derived, so the
 * palette remains the app's single source of colour — screens still read the
 * palette, the palette just starts from the user's picks. A colour the user
 * never chose, or one that does not parse, keeps the shipped value.
 */
fun BrandPalette.withUserColors(mode: com.example.cashbookbd.session.UserThemeMode?): BrandPalette {
    if (mode == null || mode.isEmpty) return this

    val primary = parseUserColor(mode.primary)
    val secondary = parseUserColor(mode.secondary)
    val success = parseUserColor(mode.success)
    val danger = parseUserColor(mode.danger)
    val warning = parseUserColor(mode.warning)
    val info = parseUserColor(mode.info)
    val screen = parseUserColor(mode.screen)
    val card = parseUserColor(mode.card)
    val border = parseUserColor(mode.border)
    val tableBody = parseUserColor(mode.tableBody)

    return copy(
        // Owner's decision 2026-12-03: the brand colours (primary, secondary,
        // the blue top zone) are the same on every page as on the login screen,
        // for every company. A company's own primary/secondary no longer moves
        // them; its surface, border, table and status colours below still apply.
        screen = screen ?: this.screen,
        card = card ?: this.card,
        // Both border weights, like the web (410f2045): once a user names a
        // border colour they mean all of them — the noticed ones and the
        // quiet ones alike — rather than their pick standing beside grey.
        outline = border ?: this.outline,
        outlineVariant = border ?: this.outlineVariant,
        // The web's table_body — the rows under the header band.
        cardRow = tableBody ?: this.cardRow,
        accents = accents.copy(
            green = success ?: accents.green,
            red = danger ?: accents.red,
            amber = warning ?: accents.amber,
            blue = info ?: accents.blue,
        ),
    )
}

/**
 * Modern: the app in the navy family of the brand blue #1D5379 (owner, 30 Dec
 * 2026: "Modern and Light look the same -- build Modern around this colour",
 * and, after a light trial, "bring the navy back"). The bright accents of
 * [DarkPalette] carry the meaning colours (in green, out red, due amber).
 */
val ModernPalette = DarkPalette.copy(
    // Reworked (owner, 30 Dec 2026: "text and background don't go together,
    // it glares"). The mid navy #1D5379 as the page and cards made every
    // coloured word -- green in, red out, light-blue headings -- and the
    // near-white ink fight a saturated blue. Now the surfaces are a deep,
    // quieter navy that steps up in lightness alone (page -> card -> row ->
    // field) and the ink is a soft off-white. On the card: text 11.1:1,
    // the red and blue accents 5.3:1.
    screen = Color(0xFF0F2436),
    onScreen = Color(0xFFE3EAF1),
    card = Color(0xFF15304A),
    cardRow = Color(0xFF1A3956),
    cardRaised = Color(0xFF204363),
    onCard = Color(0xFFE3EAF1),
    // No grey ink in Modern (owner, 30 Dec 2026: "make the grey ones white"):
    // captions, addresses and phone numbers take the same soft white as the
    // rest; size and weight, not a grey, set them apart.
    onCardMuted = Color(0xFFE3EAF1),
    cardMuted = Color(0xFF1A3956),
    primary = Color(0xFF7CC8E8),
    onPrimary = Color(0xFF0B2A40),
    primaryContainer = Color(0xFF204363),
    onPrimaryContainer = Color(0xFFE3F2FA),
    secondary = Color(0xFFA9D2EC),
    secondaryContainer = Color(0xFF204363),
    outline = Color(0xFF4F7392),
    outlineVariant = Color(0xFF2A4A68),
    // The top zone a step above the cards rather than the bright brand blue:
    // a bright band over a deep page was the loudest thing on every screen
    // (the web's dark Modern does the same -- "a navy band on a dark page is
    // two darks arguing"). Still unmistakably the navy, white ink 11:1.
    heroZone = Color(0xFF183A58),
    onHeroZoneMuted = Color(0xFFC3D3E1),
    fieldFill = Color(0xFF204363),
    buttonFill = Color(0xFF2F6E9E),
    buttonSoft = Color(0xFF204363),
    onButtonSoft = Color(0xFFE3F2FA),
    // The picked drawer item, dropdown row, step and pill: a blue lift of the
    // navy with light-blue ink. Dark's teal-green pair read as a green slab
    // on the navy (30 Dec 2026). Ink 8:1 on it.
    actionSoft = Color(0xFF1E4A68),
    onActionSoft = Color(0xFFBFE6F5),
    authSheet = Color(0xFF15304A),
    authFieldFill = Color(0xFF204363),
    chartSeries = ChartSeriesOnDark,
    gridLineAlpha = 0.14f,
    mutedInkAlpha = 1f,
    // The dashboard's reds a soft rose instead (owner, 30 Dec 2026: "the red
    // text on the dashboard another colour, only in Modern"): the bright red
    // shouted from the navy. Still reads as "out", 7.2:1 on the card.
    dashboardOut = Color(0xFFF5A9B8),
)

