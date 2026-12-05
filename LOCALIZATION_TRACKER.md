# Localization tracker (English + Bangla)

The app's own UI is being moved from hardcoded English to Android string
resources, with Bangla in `values-bn/` and an in-app language switch. This file
records the approach, what is done, and where to resume.

## How it works

- **English** lives in `app/src/main/res/values/strings.xml` (the default).
- **Bangla** lives in `app/src/main/res/values-bn/strings.xml`.
- Screens read strings with `stringResource(R.string.…)` — never a hardcoded
  English literal in a composable.
- `core/AppLanguage.kt` stores the choice (`SYSTEM` / `ENGLISH` / `BANGLA`).
  `MainActivity.attachBaseContext` applies it to the activity's configuration,
  so every screen, dialog and system string follows.
- Switching saves the choice and recreates the activity. The switch is the
  account menu's language row (globe glyph), below **Full Screen**.
- The default is **SYSTEM**: a Bangla phone opens in Bangla with no choice made.
  Flipping the switch pins English or Bangla.
- **The server's choice wins too.** The web stores a CHOICE (`users.lang` =
  `en` / `local`), not a code, and resolves it as
  `user.lang` → `branch.ui_language` → `company.local_language`. The app now
  does the same: `SettingsRepository.resolveServerLanguage` resolves the code,
  `Settings.serverLanguage` carries it, and `MainActivity.syncServerLanguage`
  applies it (recreating once if it differs). So **Settings → Language reaches
  the app** without touching the in-app switch.
- The in-app switch writes the same choice back to the server
  (`POST user/language`, `local` for Bangla), so the web and the app agree.

## Conventions

- Key names: `<area>_<thing>`, lower snake case (`login_welcome`,
  `account_my_devices`).
- Placeholders: `%1$s` / `%1$d`, positional. Plurals use `<plurals>`.
- Add every key to **both** files in the same change. A missing Bangla string
  falls back to English, but it must exist so the gap is visible.
- Quick key-set check: compare `name="…"` on `<string>` and `<plurals>` in the
  two files (both must have the same count and names).

## Done (2026-11-27 pass)

Infrastructure and the first slice:

| Area | What was localized |
|---|---|
| Infrastructure | `core/AppLanguage.kt` (preference, locale wrapper, recreate), `MainActivity.attachBaseContext` |
| Resources | `values/strings.xml` + `values-bn/strings.xml` (91 keys each) |
| Dashboard | Title, header actions, KPI tiles, summary rows, ageing, low-stock, top-products, received panel, the whole Customize dialog, refresh hint, and the heading fallback |
| Account menu | Every label, the header (signed-in / transaction date), and a new language switch with a globe glyph |
| Account list | `accountMenuItems` is now `@Composable` and resolves its eight labels |
| Login | Welcome, subtitle, both fields, Show/Hide, Remember me, Log in, Forgot password, Register, the device-limit panel (title, count, hint, Sign out, last-used line) |
| Shared components | `FilterActions` (Apply / Reset), `AppAlertDialog` (Cancel), `ErrorState` (Retry) |
| Server language | `user.lang` → `branch.ui_language` → `company.local_language` resolved in `SettingsRepository` and applied by `MainActivity.syncServerLanguage`; the in-app switch saves `POST user/language` (`local` for Bangla) |

Verified: `.\gradlew.bat :app:compileDebugKotlin` and
`:app:testDebugUnitTest` — **BUILD SUCCESSFUL**.
English and Bangla key sets both have 91 entries, no missing keys.
Device: with the server's `lang=local` / `local_language=bn` / `ui_language=local`,
the app stored `server_language=bn`; the account menu and the whole Dashboard
(KPI tiles, summary rows, ageing, top products, customize dialog) render in
Bangla. Branch/Company edit labels are still English — next.

## Done (2026-12-06): HRM screens + the "বাছুন" rule

Two routes, matching how the HRM screens are written:

- **Fixed English text** (option lists, report column headers, tiles,
  ViewModel validation messages, CRUD spec labels in `hrm/HrmCrudForms.kt`)
  stays an English literal and is drawn in Bangla by the shared `Text` through
  `NavigationLabels`: a new **HRM block** in its map (~170 entries), worded from
  the web's `hrmSetup`, `hrmAttReport`, `hrmEmployeeForm`, `hrmSalary*`,
  `hrmBonus`, `hrmUnmatched`, `attendanceEntry` namespaces. These sit outside a
  composable, so `stringResource` cannot reach them without restructuring.
- **Text with values** (confirm dialogs, "Attendance for the Month of %s",
  "+%d more", Save/Update %s, Map code %s, entry counts) moved to resources:
  15 `hrm_*` strings + 2 `hrm_*` plurals in both `values/` and `values-bn/`,
  read with `stringResource` / `pluralStringResource`.
- Translator fixes in `NavigationLabels`: the `(optional)` rule never matched
  (greedy group kept the space) — now lazy; new `"Label *"` rule for required
  fields; the `Pick X` rule now says "X নির্বাচন করুন".
- `node scripts/sync-i18n.mjs` re-run: the web table no longer says "বাছুন"
  (26 gone from `i18n_bn.json`). The sync dropped 13 English-keyed entries the
  web moved into camelCase namespaces; the app ones (employee form steps and
  validation, server-timeout and copy-draft messages) are kept in the map.
- **"বাছুন" (owner's rule):** none left in strings, Kotlin or the dictionary;
  `help/settings.json` fixed too. Bare word → "নির্বাচন", in a phrase →
  "নির্বাচন করুন". ("বাছাই" in help files is a different word, untouched.)
- New Bangla uses precomposed য় ড় ঢ় (no U+09BC).

**Still English, on purpose:** server messages and data (names, codes);
templated messages built in ViewModels (`ManualAttendanceViewModel` range
approval results "Approved N entries…", `OvertimeMatrix` report title,
holiday "<Day> Weekly Holiday" event titles, `"<title> saved successfully"`
fallback); date patterns and placeholders (`01XXXXXXXXX`); accessibility
content descriptions with a name; the hotel / labour / HS-code specs that
share `HrmCrudForms.kt` (not HRM).

## Next (in rough order)

1. **Branch & Company edit** — the form labels, descriptions and buttons (the
   Bangla data boxes themselves are done). Dashboard is complete.
2. **Auth extras** — Forgot password, registration, OTP, customer login.
3. **Shell and drawer** — `AuthenticatedShell` "Open menu", drawer section
   titles and divider labels (`DrawerMenus`, `MenuGroups`).
4. **Section homes** — `MenuListRow` titles. Most come from the menu registries,
   so localize the registry titles as resources rather than one screen at a time.
5. **Forms** — invoices, vouchers, customer/product, hotel, real estate.
6. **Reports** — `ReportConfig` titles/filters and `GenericReportScreen`; the
   largest group.
7. Delete each hardcoded English literal as its screen is touched.

## Deliberately not covered

- **Server-supplied text** (API messages, permission-gated menu names coming
  from settings) stays exactly as the server sends it.
- **Number and date formatting** is not driven by the UI language. The locale
  wrapper deliberately does **not** call `Locale.setDefault` (a Bangla default
  renders Bengali digits), and the money/date code pins `Locale.US`. Two
  display-only `DecimalFormat` instances (Dashboard, Pricing) still use the
  device default — unchanged by this pass.
- **Tenant branding** (`src/tenants/*`) is untouched; `app_name` is shared.
