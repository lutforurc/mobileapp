# Modern Menu Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Add a Normal/Modern menu-style setting. When it is set to Modern, every section page shows its submenus as icon tiles grouped into cards.
**Architecture:** `MenuListRow` is the one row every section page draws. It reads a `LocalMenuTileMode` CompositionLocal and, when that is true, draws a `MenuGridTile` instead of a row. `SectionMenuList` sets that local in Modern mode and lays the rows out as cards holding a grid. The 13 pages that already use it therefore need no change. The other 7 pages move onto `SectionMenuList`.
**Tech Stack:** Kotlin and Jetpack Compose (Material 3). Adds `material-icons-extended` 1.7.8.
**Spec:** `docs/superpowers/specs/2026-12-01-modern-menu-design.md`

## Global Constraints
- Default is Normal. The choice is stored in SharedPreferences on the phone only. It is not sent to the server.
- No literal colours. Tile tints come from `MaterialTheme.colorScheme` containers.
- Labels go through `NavigationLabels.of`, which `MenuListRow` already does.
- Normal mode must look exactly as it does today.

## Review Focus
- A user-arranged flat list, and items before the first heading, still render in Modern mode as one card with no heading.
- A last grid row that is not full keeps its tiles at the same width as the other rows. Pad the empty cells.
- A "Coming soon" (disabled) item is dimmed and cannot be tapped in tile form either.
- Turning the setting on or off updates pages that are already open. It is backed by a StateFlow.
- Long Bangla labels wrap to 2 lines and are then cut off with an ellipsis, so they do not push the grid out of shape.

---

### Task 1: Icon lookup and test
**Files:** Create `ui/components/MenuIcons.kt`. Test `app/src/test/java/com/example/cashbookbd/MenuIconsTest.kt`. Modify `gradle/libs.versions.toml` and `app/build.gradle.kts` to add icons-extended.
**Produces:** `object MenuIcons { fun forTitle(title: String): ImageVector? }`. It does an ordered, case-insensitive substring match over a keyword→icon table and returns the first hit.
- [ ] Write the test: "Bank Book"→AccountBalance, "Customer List"→People, "Sales Report"→Assessment, "zzz"→null.
- [ ] Add the dependency, implement the lookup, and run `gradlew testDebugUnitTest --tests *MenuIconsTest`. It should pass.

### Task 2: Setting and the account-menu row
**Files:** Create `core/MenuStylePref.kt`. Modify `ui/components/LanguageSwitcher.kt` (add a `firstLabel` parameter, default "English"), `ui/components/AccountMenu.kt`, `navigation/AuthenticatedShell.kt`, and `res/values{,-bn}/strings.xml` (`account_menu_style`, `menu_style_normal`, `menu_style_modern`).
**Produces:** `object MenuStylePref { fun modern(context): StateFlow<Boolean>; fun set(context, modern: Boolean) }`.

### Task 3: Tile and grid
**Files:** Modify `ui/components/MenuListRow.kt` (add `LocalMenuTileMode` and `MenuGridTile`) and `ui/components/SectionMenuList.kt` (Modern layout). Use 4 columns, or 3 when the screen is under 360dp wide.

### Task 4: The seven other pages
**Files:** Asset, Labour, Production, Requisition, ProductTracking and Subscription home screens, plus CompanySchemeHomeScreen. Replace `LazyColumn { items(items) {…} }` with `SectionMenuList(menuId, items, keyOf = { it.title }, arranged = true) {…}`.
- [ ] Run `gradlew compileDebugKotlin testDebugUnitTest`. It should be green.
- [ ] Commit.
