# Modern Menu — design

## Intent
Users choose how a section's submenu page looks. "Normal Menu" keeps today's
list. "Modern Menu" shows each group as a card holding a grid of
icon + label tiles, inspired by a reference app's screenshot. The page is
inspired by that app, not copied from it. The drawer itself does not change.
Menus do not become tabs.

## Goals
- A Normal/Modern choice in the top-bar account menu, next to Language.
- Default is Normal. The choice is saved on the phone only and applies right away.
- Every drawer section's submenu page honours it, all 20 of them.

## Non-goals
- No change to the drawer, to menu permissions, to ordering, or to Arrange Menu.
- No server sync of the choice. The web has no such setting.
- No hand-drawn illustration icons.

## Approaches considered
1. A first letter in a coloured circle. Needs no dependency but looks plain.
2. **Picked:** a Material icon chosen by keyword from the item's title. Uses
   material-icons-extended. Falls back to the first letter when no keyword matches.
3. Bespoke illustration icons per item. Ruled out because there are about 200 items.

## Design
- **Setting:** a `MenuStyle { NORMAL, MODERN }` value is stored in
  SharedPreferences and exposed as a StateFlow. The account menu gets a row with
  a two-option switcher, the same shape as `LanguageSwitcher`.
- **Rendering:** `SectionMenuList` reads the style.
  - NORMAL: today's LazyColumn, unchanged.
  - MODERN: each heading group (`MenuGroups.rows`) becomes a rounded card with
    the heading at its top-left and a 4-column grid of tiles inside it. Items
    before the first heading, or a user-arranged flat list, go in one card with
    no heading.
- **Tile:** a soft-tinted rounded square with an icon, and a 2-line centered
  label under it. The label goes through `NavigationLabels.of`, so it is in
  Bangla when the app is in Bangla. A disabled ("Coming soon") item is dimmed.
  The tint rotates through theme container colours (`theme-single-source`),
  never a literal colour.
- **Tile API:** today `itemContent` draws a `MenuListRow`, which is a full-width
  row. `SectionMenuList` gains a `tileOf: (T) -> MenuTile(title, enabled, onClick)`
  mapping. In MODERN it draws `MenuGridTile` from that mapping. In NORMAL it keeps
  calling `itemContent`. All 13 current callers get `tileOf`.
- **Icons:** one `MenuIcons.forTitle(title)` performs an ordered keyword lookup on
  the English title (report, ledger, bank, cash, customer, supplier, product,
  stock, invoice, sale, purchase, salary, employee, attendance, setting, user,
  role, sms, print, transfer, room, booking, asset, …). When nothing matches it
  returns null, and the tile then shows the first letter. The lookup is a single
  table, so a bad match is fixed in one line.
- **The other 7 section pages** (Assets, Labour, Production, Requisition,
  Product Tracking, Subscription, Company Scheme) move onto `SectionMenuList`,
  so they pick up both styles.

## Check
One unit test asserts that `MenuIcons.forTitle` picks the expected icon for a
few titles and returns null for an unknown title.

## Left to the builder
The exact keyword table, the tile size, and the column count on very narrow
screens (3 columns under 360dp).
