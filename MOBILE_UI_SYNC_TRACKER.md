# Mobile UI sync tracker

Read this file first in any future session. It records the web revision the
Android app was last compared against, which screens were ported, and the exact
place to resume.

## Checkpoint

| | |
|---|---|
| **Web UI reviewed** | `cashbookbd_react` branch `Reseller-ui` @ `e8a3025e` (2027-01-02). Previous: `5c83ae14` (2027-01-01, the HRM passes tagged `parity-2026-12-31` … `parity-2027-01-01c` and commit `0cd0b2c`), `b371a24e` (2026-12-30), `76504ede` (2026-12-24), `af3f7070` (2026-12-23), `245035d9` (2026-12-22), `e7528fbc` (2026-12-21), `0faefd64` (2026-12-19; the same content is on `react-staging` @ `e685cc14` and `react-live` @ `19f041ea`). Previous checkpoints: `441e1228` (2026-12-17), `475c6ce5` (2026-11-19) |
| **API reviewed** | `cashbook_api` branch `Reseller` @ `37642ef8` (2027-01-02). Previous: `2fcdb221` (2027-01-01), `b5bc5fd2` (2026-12-30), `77c6f00e` (2026-12-23), `efa1ffd4` (2026-12-23), `86824a7f` (2026-12-22), `618c153f` (2026-12-22), `295c7665` (2026-12-21), `edda8aa0` (2026-12-19), `a8eee657` |
| **Android baseline** | working tree on `Lutfor-Rahman` (1.0.8) plus the 2026-11-19 pass: Tiles purchase charges, Product Stock/Stock Details/Closing Stock strict Product filter, Purchase Ledger bill total, Ledger Details footer opening row, Attendance Approve Range, Customer list page size + Enter-to-search, Hotel folio "Generate Bill", Advance Payment wording |
| **Pass date** | 2027-01-02 (git tag `parity-2027-01-02`, on the Android commit of this pass) |
| **Last verified on a device** | 2026-12-22 pass: see the end of its section. Before that: nothing from the 2026-11-19 or 2026-11-17 passes has been tapped through. The last device checks remain the 2026-11-14 rows 16–19 (Tiles labels, product search, account menu, My Devices dates) |
| **Work in progress** | **None half-finished.** All 20 web commits in `9698fc1b..475c6ce5` that carry mobile behaviour are ported; the rest are print-designer or web-layout only (see rows 36–40) |
| **Next step** | Device pass: Tiles **Purchase** invoice (the three charge boxes and the counter's auto payment), Product Stock / Stock Details / Closing Stock (no Branch box, Product narrows), Purchase Ledger (a charged bill reads a nought balance), Ledger Details footer, Manual Attendance → Approve Range, Customers → Rows: All. Also tap through the two new delivery reports (rows 41–42) |

### Web catch-up to 2027-01-02

**This is the flag to resume from.** To catch up next time, list the web commits after `e8a3025e` (`git log --no-merges e8a3025e..Reseller-ui` in `cashbookbd_react`) and the API commits after `37642ef8` (`git log --no-merges 37642ef8..Reseller` in `cashbook_api`), port what carries mobile behaviour, then move this checkpoint and the tag `parity-<date>` forward.

The 2026-12-31 … 2027-01-01 HRM passes (tags `parity-2026-12-31`, `-31b`, `parity-2027-01-01`, `-01b`, `-01c`, then `0cd0b2c`, 1.0.24) did not write a section here; they carried the web to `5c83ae14` and the API to `2fcdb221`. This pass read web `5c83ae14..e8a3025e` (14 non-merge commits) and API `2fcdb221..37642ef8` (7).

| Web / API change | Android |
|---|---|
| **"No Out" badge and filter** (web `53a4fd00` AttendanceEntries.tsx; API `88040c1e` `missing_out` per row, `missing_out=1` filter) | **Ported.** Attendance Register: the Out cell reads an amber "No Out" chip (tap: the hint); a "No Out only" button beside Advanced lists just those days, pressed again every day (`ManualAttendanceScreen.kt`, `AttendanceEntry.missingOut`, `getAttendanceEntries(missingOut)`) |
| **"No Out needs approval"** (web AttendanceDevices.tsx settings; API `missing_out_approval`, off by default) | **Ported.** Attendance Devices → Settings: Yes/No card, saved with the other settings (`DeviceSettings.missingOutApproval`) |
| Hourly `hrm:missing-out-pending` and the hold on each register load (API) | Server only |
| **Hotel → Reports: Room chart** (web `1f719f7b`, `ee25542a`; API `e94b85e6` `hotel-setup/reports/room-chart?month=`) | **Ported.** New last tab "Room chart": ‹ › month, AC / Non AC counts, a row per night and a column per room ("1" where let), Total and Use % at the right, Total / Use % / Rent / Bed foot rows; a nought reads "-" (`fetchRoomChart`, `RoomChartTab`). No print (the app has none) |
| **ADR and RevPAR tiles gone** (web `36689255` dashboard, `ee25542a` reports) | **Ported.** Hotel dashboard month band and Reports → Performance show Occupancy and Room revenue; the tables keep their ADR/RevPAR columns; the calendar keeps its figures, as on the web |
| **Folio "Receive Money" → "Receive / Refund"** (web `46c0f945`) | **Ported.** The folio button, its dialog title and the still-owing banner; help `hotel.json` |
| **Bookings list room numbers** (web `8fcb20ee`, `281cb0a4`; API `32f453f9`, `37642ef8` `room_numbers`) | **Ported.** The card reads "MB-207, MB-208 (2)", the count alone on an older server |
| Bookings list status as an icon, narrower columns (web `e8a3025e`) | Not carried: web-table width only; the app's card already shows a status chip in its colours |
| **Delete Hotel Data** (web `68ed7b01`, `47a8a6a3`, `dbcd4176`; API `54aac2ee`, `d5d6ceb6`, `2872673c` `branch/hotel-reset/preview|run`) | **Skipped:** platform-owner-only permanent delete from the SaaS Setup step; kept on the web like the HRM data delete (`b3428d86`), so nothing that wipes a branch can be done from a phone |
| Attendance correction tooltip as a table (web `adf29ad1`), holiday-swap plan doc (`f6ca6da5`), `vite.config.js` (`12b978df`) | Web look / docs / build only |
| Help topics `manual-attendance`, `attendance-devices`, `hotel-reports` | The new steps, in the app's own wording |

Bangla: `i18n_bn.json` resynced (+ the No Out hint in `scripts/i18n_app_extra.json`). Version 25 / 1.0.25. Built with `assembleDebug`. **Not opened on a device or emulator.**

### Web catch-up to 2026-12-23

Previous flag (superseded by the sections above and row 67).

| Web / API change | Android |
|---|---|
| **Tiles sale from a sales order** (web `TilesBusinessSales.tsx`, `Orders.tsx`; API `SalesOrderInvoice.php`) | **Ported.** Orders list: "Create Invoice" on a sales order with something left, with `sales.create`. The form carries the order's number, locks the customer and the rate, offers only the order's products and refuses more than is left (`SalesOrderLock.kt`, test `SalesOrderLockTest`). An edit reads the order from `sales_order` and keeps to it |
| **Trading sale from a sales order** (web `TradingBusinessSales.tsx`; API `TradingSalesController.php` edit reply gains `sales_order`) | **Ported.** The same button on a Trading branch opens `InvoiceFormScreen`; both forms share the route `invoice/sales/order/{id}/{no}`, `SalesOrderLock.kt` and `SalesOrderBanner`. Picking a Sales Order on the form locks it the same way, clearing it releases it. An edit now sends its order back (before this it took the invoice off its order) and is held to it. The API's Trading **update** does not itself check the limit, on web or phone |
| **"Show Reference in Sales Invoice?"** (web `AddBranch.tsx` Invoice Setup, `TilesBusinessSales.tsx`; API meta `show_sales_reference`, unset = on) | **Ported.** The switch is on the branch form's Invoice Setup step, and the Tiles sale draws its Reference switch by it |
| An edit that names no order keeps the invoice's order (API) | Server only: older installed apps no longer take an invoice off its order |
| Part-cash edit posts its sale lines on the journal (API `AccountService.php`) | Server only |
| Customer portal: a sale with several entries opens its voucher (API `86824a7f`) | Server only |
| Help topics `sales-tiles`, `sales-trading`, `order-list` | The new sections, in the app's own wording |

Built with `assembleDebug`; all 134 JVM unit tests pass. **Not opened on a device or emulator**, and no save was tried from the app.

### Web catch-up to 2026-12-22

Previous flag. Tag `parity-2026-12-22` marks the Android commit of that pass.

Read web `Reseller-ui` `e7528fbc..245035d9` (23 non-merge commits) and API `Reseller` `295c7665..618c153f` (14).

| Web / API change | Android |
|---|---|
| **Customer login and dashboard** (web `0570847d`, `245035d9`) | **New on the phone**: "Customer login" on the sign-in page opens a portal with five tabs (`ui/customerportal/`, `CustomerPortalApi`, `CustomerPortalRepository`); test `CustomerPortalTest`. The company code is not on its sign-in page (owner, 2026-12-22): five taps on the logo open the same Change server dialog as on the staff page |
| Switch Branch only with `switch.branch`, and not for a user with one branch (web `e411824e`, `4456bcc0`) | **Ported** in `AuthenticatedShell` (`canSwitchBranch`), `ParityGraph`, `AccountParityScreens` |
| Request Account Deletion only with `account.deletion.request` (web `c93c6572`) | **Ported** in the account menu and `AppNavigation`. Google Play asks for a way to delete an account inside the app: check before a store release |
| Off-branch voucher warning (web `e5aac85f`, `away_from` on `GET me`) | **Ported**: `AwayBranchBar` on the voucher entry screen |
| Allowed Branches per user (web `e5aac85f`) | **Ported** in Edit User; the list is sent back only if the server gave it |
| Office Hours (web `e5aac85f`, `settings/office-hours`, `user.edit`) | **Ported**: `ui/account/OfficeHoursScreen.kt`, from the account menu |
| Invoice amounts: an empty box with a right-aligned `0`, blank saved as 0 (web `6c4d793f`) | **Ported** in the invoice, labour invoice and production sale forms; `FieldFrame` now aligns the placeholder as the value |
| Voucher search box removed from Cash Payment and Bank Received, kept on Bank Expense (web `d881cb98`) | **Ported** in `ProjectExpenseScreen` (the real-estate Cash Payment / Bank Expense form) |
| User Activity: Active today lists only today's users (web `c2c5bb52`) | **Ported** in `ServerManagementScreen` |
| Hotel Collection: receipt and booking numbers open the paper (web `76c92850`, API `9e396a18`) | **Ported**, on `hotel.folio.view`. The voucher number is not a link: the app has no general voucher view by number. `booking_type` is not read; the bill screen loads it |
| Fixed Assets badges, count buttons and voucher summary (web `93388c1b`) | **Ported** in the Setup, Verification and Depreciation screens |
| Help topics and Bangla words | **Carried over**: `assets/help/*`, `i18n_bn.json` |
| Header badge, header search icons, narrow Billing tabs, asset purchase box colour (web `a11f39ba`, `2319007e`, `86893f32`, `bb16d361`, `922d6949`, `cf5bee48`, `e0f19d98`, `6f6d341c`) | Web look only |
| One message per refusal, a negative number names its field (web `a2b55c7d`) | Web toasts only |
| SMS timing and date, demo, htaccess, throttling, security alerts, platform refusal text (API) | Server only |

**Phone only, not on the web** (owner, 2026-12-22): the customer's installment reminder, `ui/customerportal/InstallmentReminder.kt`. A periodic Android job (every 6 hours, needs a network) reads `customer/me` and notifies 3 days before, the day before and on the due date, once each; no Firebase and no API change. It starts when a customer with installments owed opens the portal and ends on sign-out. Test `InstallmentReminderTest`. Portal reads are sent again when Android has cut a kept connection (`CustomerPortalRepository.get`).

Left over from the 2026-12-21 list: Project Cost's one-line "recorded cost(s) the reports above cannot show" notice is already on the phone. Charging a salary sheet to a real-estate project (web `2565194e`) is **not ported**: the phone has no salary sheet generation.

Built with `assembleDebug`; all 130 JVM unit tests pass. **Opened on an emulator** against the real API code on local data: account menu, Office Hours (not saved), Allowed Branches (not saved), the voucher warning, Sales amounts, Asset Setup / Verification / Depreciation, Hotel Collection with its receipt and bill. **Not opened**: the Active today tab (owner's host only), a user with one branch, Labour Invoice, the production sale and the real-estate Cash Payment form. **No save was tried** on any of these screens.

### Web catch-up to 2026-12-21

Previous flag. Tag `parity-2026-12-21` marks the Android commit of that pass.

Read web `Reseller-ui` `0faefd64..e7528fbc` (27 non-merge commits) and API `Reseller` `edda8aa0..295c7665` (16).

| Web / API change | Android |
|---|---|
| **Transfer List / Receive List**: Status pills renamed and coloured (🚚 In Transit amber, ⚠ Mismatch Found red, ✔ Fully Received green); a receive shows `against <issue voucher>` and a mismatch flag (API `is_mismatch`, `issue_vr_no` on `warehouse/received/list`); Status dropdown filter (issues: `transfer_status` 1/2/3, receives: `status_filter` received/mismatch); the Receive List search now works server-side | **Ported** in `TransferListScreen.kt` and `InventoryMovementRepository.fetchChallans(search, statusFilter)`: search box (Search key runs it) and a Status dropdown above the list; the dropdown resets when the tab changes |
| **Issued vs Received** panel: `Issue: <no> → Receive: <no>` line (API `issue_voucher`, `receive_vouchers` on `warehouse/transfer/comparison`) and a red Mismatch banner when the totals differ | **Ported** in `ComparisonTable` |
| Challan multi-rate line reads `@ 32,755` instead of `at 32,755` | **Ported** in the comparison cost lines. The printed challan on the phone (`ChallanPrintScreen`) was not changed — check it if it prints per-rate lines |
| **Edit a received transfer** (sender edits the issue, receiver edits the receive; permission `branch.transfer.edit_received`, reason required; `POST warehouse/transfer/update-with-receive/{id}`) | **Not ported**: web-only for now. A correction of a received voucher is deliberately gated and wants a reason box and the stock-shortage confirm; not worth a phone screen yet |
| Branch Issue: From Branch defaults to the logged-in branch | **Ported**: `InventoryMovementViewModel` picks the signed-in user's branch (`settings.branchId`) from the From options, else the first, as before |
| **Product In Out** Reason column (API `reason`) | **Ported**: `reason` added to the `productInOut` column order and labels |
| Product Stock: rows with a negative balance tinted red | **Not ported**: the generic report table has no row tint (only the phrase-highlight border), so it needs a table feature; do it with the next table work |
| Orders: confirm before close / reopen | **Nothing to port**: the phone has no close / reopen on orders |
| Customers: Active / Inactive switch and print filter (API `is_active`, `apiSetCustomerActive`) | **Not ported**: it only drives the web's List Customers print |
| Wage Sheet: Excel / PDF download, month comparison, head count in the Total row label (print paper) | Web-only (downloads and print paper) |
| HR salary sheet charged to a real-estate project; Project Cost "recorded costs the reports cannot show" | **Not checked** against the phone's salary and Project Cost screens: look at these first next time |
| Server Health: compare tenants, make them match a reference, create a tenant database, schema-sync options (API `SchemaSync`, `ServerHealthController`); "Read live at" in the branch date format | **Not ported**: administrator tooling that changes databases; kept on the web. The phone's Server Health screen was not re-checked for the date format |

Built with `compileDebugKotlin` and `testDebugUnitTest` (both pass offline). **Not tapped through on a device**: the new search box, Status dropdown and pills on Transfer / Receive List have not been opened against a real server from the phone.

### Web catch-up to 2026-12-19

Previous flag. Tag `parity-2026-12-19` marks the Android commit of that pass.

Read web `Reseller-ui` `441e1228..0faefd64` and API `Reseller` `a8eee657..edda8aa0` (2026-12-18 → 2026-12-19).

| Web / API change | Android |
|---|---|
| **Monthly Wage Sheet** (web `WageSheet.tsx`, API `WageSheetController`, `POST hrms/salary-wage-sheet`, branch + month `MM-YYYY`) | **Ported** as the generic report `hrmWageSheet` under HRM → Salary Reports (`ReportConfig.kt`, `ReportEndpoints.kt`, `HrmMenu`, `MenuGroups`, `WebMenuIds`, Bangla name in `NavigationLabels`). Gate `salary.sheet.view`. Phone columns: name, card no, designation, total salary, working / present / absent days, OT hours and amount, earning, absence deduction, advance, stamp, payable, with a Total row. Not on the phone: the 30-column paper, department-wise sheets, the attendance-gap and voucher-check notes, **Lock / Unlock / Post voucher**, print and the Paper Layout papers (web-only for now) |
| Wage sheet overtime rate by the revision in force at the month's end (API `edda8aa0`) | Server only; the phone shows whatever the server sends |
| Attendance: a branch that pays early can enter days up to the month's end (web `f2a2ddc8`, API `f6bd1ad2`) | **Nothing to port**: the Single Employee tab reads `future` from `entries/employee-days`, which the server now decides. Not checked: the range / bulk entry date pickers, which may still stop at today on the phone |
| Bangla digits while typing in the employee form, date and month pickers (Bangla digits kept while the box is clicked into), Paper Layout paper names and descriptions in Bangla, Bangla pay head names, header date in Bangla digits, ID card dialog (web `6b44ccf0`, `c6c3a06c`, `93443fb5`, `cbce4e16`, `4d3dcebe`) | Web presentation only |
| Attendance hand note (docx) | Documentation only |
| Server Management polish after `441e1228`: User Activity cards open only the web or only the mobile app's users (web `91eea761`, `7dade728`), Server Health databases serial number (`b7ea0165`) | **Not checked** against the app's Server Management screens; look at these first next time |

Built with `assembleDebug` and the JVM unit tests (result in the commit message). **Not tapped through on a device**, and the Monthly Wage Sheet screen has not been opened against a real server from the phone.

### Web catch-up to 2026-12-18

Read web `Reseller-ui` `467c969b..441e1228` (36 non-merge commits, 2026-12-10 → 2026-12-17). **Nothing to port.** Checked against `src` diff (31 files); the app code is unchanged.

| Web change | Android |
|---|---|
| Server Management (Tenants, Plan popup, Billing, Client Sizes, User Activity, Announcements, receipts, expiry SMS switch), centralize-tenants runbooks, staging/live deploy | Owner-only platform screens, web-only on purpose (same rule as Server Health / Problem Reports) |
| `330783b8` native `alert`/`confirm` → `ConfirmModal` / toast (Delivery, Production Entry/Scheme, Unit Sale, Profile, Import, Print designer, Website templates…) | Web look only: the app already uses its own dialogs and snackbars; no wording or flow changed |
| `bbe175be`, `a345161a`, `a0179fad` Plan popup / Log out button styling | Web-only |

Ported from web `Reseller-ui` @ `467c969b` (API `Reseller` @ `a8eee657`). Clean build (`assembleDebug`) and all 122 JVM unit tests green; **not tapped through on a device**.

| Item | Android |
|---|---|
| **Why did this fail?** (web `6b682c4b`, API `ProblemReportController`) | A refusal on a signed-in call (`success:false` or 4xx/5xx with a message; not 401, subscription 10031, business-form 10040, `support/*`) is noted by `RefusalInterceptor` (`data/remote/RefusalContext.kt`: sentence, "METHOD /path (HTTP n)", voucher number if the request carried one, never the body, kept 30 s). `ui/whyfailed/WhyFailedHost.kt`, wrapped around `AppNavigation()` in `MainActivity`, shows a bar for 8 s with a "Why did this fail?" button; the dialog gives the reason and the way out in the current language from `core/WhyFailedCatalogue.kt` (75 rules generated from the web `catalogue.ts`, first match wins) or says the cause is unknown. "Report to owner" = `POST support/problem-report` (screen = "Android app <version>"), "See my reports" = `GET support/my-reports`. Strings in `strings_support.xml`; test `WhyFailedCatalogueTest`. Not ported: help link, owner-side report screens. The bar appears on every refusal, not only where a screen shows the message (the app has 116 separate snackbar hosts) |
| Dashboard (web `27a7b4db`, `ed114d3a`; API `74befd5b`) | KPI strip gains "This Month's Sales / Purchase" with the delta against last month's same days (hidden when the server does not send `kpis.monthSales` / `monthPurchase`); a quick-action strip (`ui/dashboard/QuickActions.kt`) above it: Cash Received, Cash Payment, Sales, Purchase, New Customer, each following `TransactionMenu.visible` / `InvoiceMenu.visible`, with the route chosen by the shared `quickEntryRoute` (also used by the "New entry" sheet). Strings in `strings_dashboard.xml` |
| Date presets (web `47fe7f63`, `9e9076de`) | The shared date dialog (`AppDateField.kt`) offers Today, Yesterday, This month, Last month and **This financial year** (`settings.fyStartMonth`, as the web). Cash Book, Bank Book, Ledger, Trade Ledger, Balance Sheet and the generic report screens moved to `DateRangeFields`. Strings in `strings_reports_sync.xml`; test `DatePresetsTest`. Lone `AppDateField` pairs (LPG, Quotation list, Purchase Advance, Production reports, Inter-branch transfers) still have no presets |
| Attendance Devices (web `9981da2e`) | "Offline For" column printed as "9d 5h 52m" (`core/MinutesSpan.kt`, `CellFormat.MINUTE_SPAN`; test `MinutesSpanTest`). Shown for every device, the web shows it only for offline ones; label and units are English only |
| Company User list (web `c4fd4cf2`, API `ce368d2e`) | "LTD" (Last Transaction Date) column from `last_transaction_date`, day-first; empty when the server lacks the field |
| Bangla letters | The three letter + nukta pairs in `BusinessInsightsScreen.kt` and `values-bn/strings.xml` are now the single letters য়, ড়, ঢ় |
| Not applicable / not ported | Web-only layout (Cash Book row numbers and sticky totals, preset button layout, customer-form tab placement), login-page business-type list, Chart of Accounts tabbed screen (the app has none), User List "All companies" drill-down (needs a new nested screen). **Server Health and Problem Reports owner screens are web-only on purpose** (owner only); a mobile Server Health was started and cancelled by the owner on 2026-12-15, nothing of it is in the tree. Not checked: subscription banner grace days against `fce8917d` / API `636a8676` (the app's `49aef35`/`b3ea073` cover subscription) |

### Web catch-up to 2026-12-13

Ported from web `Reseller-ui` @ `efe54d56` (API `Reseller` @ `ebd41f9c`). Clean build and unit tests green; not tapped through on a device.

| Item | Android |
|---|---|
| Quotation form | New line qty empty; VAT / discount capped at the subtotal; a second empty line refused |
| Quotation delete | Permanent delete for Rejected / Expired, not converted (`quotation.edit`), from list and view |
| Unit Fittings / Templates | Sample templates, size and list filters, per-unit set / delete, in-use templates protected, extra items, paging |
| Unit Handover | Due % column |
| Branch Settings | Rounding choice; invoice totals shown rounded; step renamed Attendance |
| Pay head | Provident Fund flag |
| Not ported | Printing of fittings / template sheets; Employee ID Card settings (the app has no ID card); Filter panel layout; messages with runtime figures stay English |

### Business Insights (2026-12-11)

Ported from web `Reseller-ui` @ `59387e35` (API `Reseller` @ `307de0e8`). Not tapped through on a device.

| Item | Android |
|---|---|
| **Business Insights Module?** switch | Edit Branch → Modules, key `business_insights_module`, off until switched on; `MenuPermissions.branchModules["insights"]` |
| Gating | `MenuPermissions.map["insights"]` = `business.insights.view`, and the switch |
| Menu | Drawer → Dashboard → **Business Insights** (route `insights`), after the module dashboards |
| **Screen** | `ui/insights/BusinessInsightsScreen.kt`: graphs only, one call per band (`GET reports/insights/{customers,invoices,salesmix,cash,dues,stock,expenses,growth,compare}`), each shown as it lands; empty cards and sections hidden; 3D bar loader; NikoshBAN (`res/font/nikosh_ban.ttf`); Bangla month names; last 3 / 6 / 12 months; the session's branch only |
| Not ported | Custom From–To range; tap-a-graph to open its report; the hover box (a phone has none -- the scale's top figure and each ranked bar's figure are printed instead) |

### Somity / Area module (2026-12-10)

Ported from web `Reseller-ui` @ `37f16a75`. Compiles, unit tests green; not tapped through on a device.

| Item | Android |
|---|---|
| **Somity / Area Module?** switch | Edit Branch → Modules, key `somity_module`; `MenuPermissions.branchModules["somity"]` |
| Gating | `ReportMenu.MODULE_OF`: Collection Sheet, Monthly Report, Employwise Coll. and the three area reports close with it |
| **Area-wise Balance / Somity-wise Collection / Collection Date** | Generic reports `areaBalance` (`GET area/list?as_of`), `areaCollection` (`GET area/collection`), `areaCollectionDate` (`GET area/collection-date?month=yyyy-MM`, new `monthYearIso`) under Installment & Somity, gated on `cs.view` |
| **Area Information** | `ui/customer/AreaInformationScreen.kt`: list + search, add/edit form (Division → District → Upazila, Somity No, Field Officer, names, Collection Day), delete; Customers menu, route `customers/area-information` |
| Area-wise Balance members | Tap a somity's name → `AreaMembersScreen` (`GET area/members/{id}?as_of`), at the report's As-of date (ReportCellLink.endDateQuery) |
| Edit Branch | Every toggle's name drawn in the theme's colour cycle (`customerCycle`), bold |

### Employwise Coll. and Customer Number (2026-12-10)

Ported from web `react-staging` @ `17c605fd` (API `apistaging` @ `e7d623bb`). Compiles; not yet tapped through on a device.

| Item | Android |
|---|---|
| **Employwise Coll.** (`/somity-report/emp-wise-aday`) | Generic report `employeeCollection` under Installment & Somity, `POST somity-report/emp-wise-aday/data`, gated on `monthly.report`. Coll %, Coll Grade and Sal. Grade are computed per row by the new `ReportConfig.rowAugment` hook (`augmentEmployeeCollectionRow`) |
| **Customer Number auto-fill** | Add Customer fills Customer Number from `GET contact/next-customer-number` when the branch has `have_customer_sl` on, unless the user typed first |
| Collection Date thousand separators | Web only: the area screens are not on Android |

### The two delivery reports (2026-11-25)

The Orders list's red column held four figures in one cell — Order Qty,
Contract Qty, Delivered Qty and Remaining Qty — and the owner asked for them
split into two reports. Both are built on **both platforms**, and neither
needed a backend change:

| Report | Reads | Answers |
|---|---|---|
| **Undelivery** | `GET invoice/order/list` → `items[].delivered_qty` / `items[].remaining_qty` | Every product line still to come, across every order, with value at its own rate |
| **Delivery History** | `GET invoice/order/transaction/{id}` → rows carrying a qty/rate/amount | One order: ordered, contract, every delivery, how many, and what was left |

Web: `OrdersUndelivery.tsx` and `OrdersDeliveryHistory.tsx`, two tabs in
`ORDER_TABS`, routes `/orders/undelivery` and `/orders/delivery-history`, and
the Orders list's **Order No. is now a link** that opens that order's history
(`?order=<id>&order_no=<number>`).

Android: `OrderDeliveryRepository.kt` (both endpoints, one paging walk for the
undelivered set), `OrderDeliveryViewModel.kt`, `UndeliveryReportScreen.kt`,
`DeliveryHistoryScreen.kt`, a shared `OrderReportTabs.kt` strip, routes
`orders/undelivery` and `orders/delivery-history` (+ the deep link
`orders/delivery-history/{orderId}/{orderNo}`), and a new config-driven
`ListCellLink` on `AppListSpec` so the Orders list's Order No. opens the
history the same way the web's does.

Both are **not device-verified**; `compileDebugKotlin`, `testDebugUnitTest`
(55 cases, 3 new), `lintDebug` and `assembleDebug` are green, and the web
`vite build`, `help:check` and `i18n:check` all pass.

The same red column's other half — linked orders and their quantities — is
untouched.

### Known gap: no Bangla name fields on Product (and other master data)

**Phase 6 is now implemented for Product** (2026-11-24) — `Add New Product` has
"Name (Bangla)" and "Description (Bangla)" boxes, both save, both read back on
edit, and the list prints the Bangla name under the English one. The remaining
master-data tables (Category, Brand, Unit, Group) have the columns, but their
own forms do not show the boxes yet.

Design + verified file/line references:
`cashbookbd_react/docs/mult-language/multi-language-phase-6-master-data.md`.

Two things worth knowing:

1. `product_items` already carries **Bijoy-encoded** `bangla` and
   `description_bangla`, written by `apiItem()` and read by the product print
   and every `item` select. Those two are left exactly as they are: the new
   `name_local` / `description_local` are Unicode and sit beside them. The old
   data's conversion is `--bangla-convert`'s job, not this phase's.
2. `ItemController::update()` line 2206 has a latent bug (`has('bangla')` then
   writes `$item->description`). Untouched — separate ticket.

Both repos above are the **live demo branches and are to be treated as
read-only**; no file in either was modified by the 2026-11-10 pass or by this
one.

### 2026-11-27: Branch and Company edit forms

Both were behind the web's new language work.

**Branch edit** now carries all **13 steps** the web shows (was 10):
- **Language Settings** (step 3, `language.settings`): the company local-language
  switch plus this branch's screen/print language and digit style, on
  `settings/language`; turning local off sends an explicit null.
- **Forms Setup** (step 5): the five invoice-variant selectors, the
  received/payment mode selectors and the four cash/bank form selectors.
- **Face Attendance** (step 12, `hrm.attendance.device.manage`): auto-approve
  and raw-punch retention days on `hrm/attendance/devices/settings`.
- Files: `ui/branch/BranchForm.kt`, `AddBranchUiState.kt`,
  `AddBranchViewModel.kt`, `AddBranchScreen.kt`,
  `data/repository/BranchRepository.kt`.

**Company edit** now has the web's bilingual boxes — Name, Contact Person,
Address and Notes in Bangla (`name_local`, `contact_person_local`,
`address_local`, `notes_local`) — shown when the company's `local_language` is
set, with the Bangla name required as the web requires it. Loaded and posted in
both the JSON and multipart update paths.
Files: `ui/admin/EditCompanyScreen.kt`, `data/repository/CompanyRepository.kt`;
`Settings.companyLocalLanguage` is the flag the form reads.

Verified on `Pixel_Stable`: Edit Branch shows steps 3, 5, 12 and 13 and the
Language/Face panels load; Edit Company shows the four Bangla boxes and the
required-name notice. `compileDebugKotlin` and `testDebugUnitTest` green.

### Verification done this pass

```
2026-11-14 pass:
  cashbookbd_react @ 47d24903  (28 commits past 91062fef, static review)
  mobileapp        @ f2eff00 + uncommitted Invoice Wise Profit, Production
                     Register/Costing and Tiles date-label work
  compileDebugKotlin, testDebugUnitTest and lintDebug all ran (see below).
  Emulator booted and the APK installed; login blocked (see below).
```

The only tap-through was the Tiles invoice label check (row 16), which passed.
No report was verified: the signed-in role cannot see Invoice Wise Profit. The
app is installed on the running emulator, left on that invoice form.

### Device verification attempt (2026-11-14)

- **Emulator:** `Pixel_Stable` AVD, Android 16 / API 36.1 (Google APIs Play
  Store), 1080×1920 at 480 dpi. The AVD's configured skin `pixel_10_pro` is
  missing; it boots with an explicit `-skin 1280x2856` override.
- **APK:** `:app:assembleDebug` built and installed cleanly
  (`com.cashbookbd.app`); an older copy with a different signing key had to be
  uninstalled first.
- **Login:** a fresh install opened **Login** with the username prefilled and
  the password empty; no `dev.login.*` password is present in
  `local.properties`. A later reinstall kept the app data, and a persisted
  session reached the dashboard (Tiles and Sanitary branch, transaction date
  13/11/2026).
- **Blocker (report entry):** opened **Reports** and walked the full list. It
  contains the other statements (Profit Loss etc.) and ends at Closing Stock,
  but **Invoice Wise Profit is absent** — the signed-in role does not hold
  `invoice.wise.profit`. The web agrees: that key is granted to nobody by
  default. Granting it is a permission/settings write on the live demo account,
  so it was **not** done.
- **Not checked on device:** report entry/permission, branch/date filters,
  invoice search, 10 rows per page, newest-first order, Customer/Received
  columns, full-set totals across pages, Edit navigation, amount comparison
  with React.

To finish the P11 device pass: grant **Invoice Wise Profit** (`invoice.wise.profit`)
to the role on a safe/staging account (or use an account that already holds it),
sign in, open **Reports → Financial Statements → Invoice Wise Profit**, and
compare against React at the same branch/date filters. A fresh emulator install
also needs `dev.login.password` in `local.properties`.

```
2026-11-10 (not re-run):
.\gradlew.bat :app:compileDebugKotlin   -> BUILD SUCCESSFUL
.\gradlew.bat :app:testDebugUnitTest    -> BUILD SUCCESSFUL (45 tests, incl. 4 new Cash Flow / General Ledger cases)
.\gradlew.bat :app:assembleDebug        -> BUILD SUCCESSFUL
.\gradlew.bat :app:lintDebug            -> BUILD SUCCESSFUL
```

```
2026-11-14 (Invoice Wise Profit, P11 / row 13):
.\gradlew.bat :app:compileDebugKotlin   -> BUILD SUCCESSFUL
.\gradlew.bat :app:testDebugUnitTest    -> BUILD SUCCESSFUL
.\gradlew.bat :app:lintDebug            -> BUILD SUCCESSFUL
.\gradlew.bat :app:assembleDebug        -> BUILD SUCCESSFUL
```

```
2026-11-14 (Production Register/Costing, P2 / row 15; Tiles labels, row 16):
.\gradlew.bat :app:compileDebugKotlin   -> BUILD SUCCESSFUL
.\gradlew.bat :app:testDebugUnitTest    -> BUILD SUCCESSFUL
.\gradlew.bat :app:lintDebug            -> BUILD SUCCESSFUL
```

```
2026-11-14 (product search labels, row 17):
.\gradlew.bat :app:testDebugUnitTest    -> BUILD SUCCESSFUL
.\gradlew.bat :app:lintDebug            -> BUILD SUCCESSFUL
.\gradlew.bat :app:assembleDebug        -> BUILD SUCCESSFUL
```

```
2026-11-14 (account menu order, row 18; My Devices dates, row 19):
.\gradlew.bat :app:testDebugUnitTest    -> BUILD SUCCESSFUL
.\gradlew.bat :app:assembleDebug        -> BUILD SUCCESSFUL
```

```
2026-11-17 (rows 20-30: Production suite, Advance for Purchase, Branch steps,
Hotel booking advance, Ledger footer, Monthly Report):
.\gradlew.bat :app:compileDebugKotlin   -> BUILD SUCCESSFUL
.\gradlew.bat :app:testDebugUnitTest    -> BUILD SUCCESSFUL
.\gradlew.bat :app:lintDebug            -> BUILD SUCCESSFUL
.\gradlew.bat :app:assembleDebug        -> BUILD SUCCESSFUL
```

```
2026-11-19 (rows 31-40: Tiles purchase charges, strict Product filter on the
three stock reports, Purchase Ledger bill total, Ledger Details footer opening
row, Attendance Approve Range, Customer list page size, Enter-to-search,
Generate Bill, Advance Payment):
.\gradlew.bat :app:compileDebugKotlin   -> BUILD SUCCESSFUL
.\gradlew.bat :app:testDebugUnitTest    -> BUILD SUCCESSFUL (52 tests, 0
                                            failures, incl. 3 new cases: strict
                                            product narrowing, purchase charges
                                            on the bill, the attendance range's
                                            day walk)
.\gradlew.bat :app:lintDebug            -> BUILD SUCCESSFUL
.\gradlew.bat :app:assembleDebug        -> BUILD SUCCESSFUL
```

Machine note: `local.properties` was pointing at a stale SDK path
(`C:\Users\lutfo\AppData\Local\Android\Sdk`, missing on this machine). It now
points at the installed SDK, `D:\Local\Android\Sdk`, so Gradle can build.

## Status key

- **Complete** — the Android code implements the React behaviour; confirmed by
  reading the current source at `f2eff00`. Unless it also says **Verified**, it
  has not been tapped through on a device.
- **Partial** — part of it is implemented; the exact gap and file paths are in
  the notes.
- **Pending** — identified, not started.
- **Blocked** — cannot proceed; the blocker is named in the notes.
- **Web-only** — deliberately not ported, with the reason.
- **Verified** — checked on a running build (device/emulator) by a human or
  agent. Do not use this status without an actual tap-through.

The 2026-11-10 pass used "Implemented" for code-complete work; those rows are
now **Complete** (still not device-verified). The old section is kept below so
its history survives.

## Implemented in the 2026-11-10 pass (re-checked in code 2026-11-14)

| # | Web change (repo @ rev) | Screen / workflow | Status | Verification notes |
|---|---|---|---|---|
| 1 | `a62592b3` Cash & Bank Book: one row per head | Reports → Cash & Bank Book | Complete | Sends `split_heads=1`; rows keyed by `row_key ?? mtm_id` so a voucher spanning heads does not repeat its key. Files: `CashBankBookRepository.kt`, `CashBankBookScreen.kt`. Code present at `f2eff00`; build/test green in the 2026-11-10 pass. |
| 2 | `c28dc0e1` + `333f6a6e` + `d3d4eaff` + `c38e7899` Ledger Details | Reports → Customer Supplier Statement ("Ledger Details") | Complete | Transaction-type selector offers **All Transactions / Received / Payment / Sales / Purchase** (3 and 4 included). Cash labels shorten to Received/Payment. New **Inv. Amt** column between Sal. Total and Debit, computed per the web's `getInvoiceAmountValue` (purchase cash negative, sale cash positive); Debit/Credit blank on invoice rows; footer totals Debit, Credit and Inv. Amt. The arithmetic is a pure helper (`report/LedgerMoney.kt`) with four unit cases in `ParitySmokeTest`; the repository only maps JSON and lays out cells. Files: `report/ReportConfig.kt`, `report/LedgerMoney.kt`, `data/repository/GenericReportRepository.kt`. Build, tests and lint green in the 2026-11-10 pass. |
| 3 | `50e5a4da` Sales & Purchase Ledger: rule under every product line | Reports → Sales Ledger / Purchase Ledger (and the return ledgers) | Complete | A hairline rule under each stacked product line in Product & Details, Quantity, Rate and Total; the last line keeps its rule when a note follows. File: `ui/reports/TradeLedgerScreen.kt`. |
| 4 | `c705bb46` + `b9b85802` Sold Units: installment money | Real Estate → Sold Units | Complete | `installment_received` parsed on sale/customer/totals; the Received cell prints an extra "Installment" line when non-zero; the floored grand/report totals add booking receipts **and** installment money. Files: `data/repository/RealEstateSalesRepository.kt`, `ui/realestate/SoldUnitsScreen.kt`. The web's per-receipt date list inside Due is still unported. |
| 5 | `dd0b10ad` / `74eb8d57` Installment Create due dates | Real Estate → Installment Create | Complete | Due Date prints `dd/MM/yy` in the preview and saved rows; the stored/edited value stays `dd/MM/yyyy`. Android already parsed day-first, so no parsing change was needed. File: `ui/realestate/InstallmentCreateScreen.kt`. |
| 6 | `67e6364f` Branch Issue: issuing branch's stock | Branch Transfer → Branch Issue | Complete | Calls `warehouse/transfer/available-stock?branch_id=&product_id=` when a product is picked (or the from-branch changes) and shows the figure inside the Quantity box; stale answers are dropped. Files: `InventoryMovementRepository.kt`, `InventoryMovementUiState.kt`, `InventoryMovementViewModel.kt`, `InventoryMovementScreen.kt`. |
| 7 | `cee049a7` Hotel bill: discount before VAT, VAT once | Hotel → a booking's folio (bill strip) | Complete | A discounted bill reads: Charges (VAT incl.) `gross` → less discount → net → = rent (excl. VAT) + each VAT band. Undiscounted bills keep the old strip. No arithmetic is done locally; the server's totals are printed. File: `ui/hotel/HotelFolioScreen.kt` (`WorkingLine`). |
| 8 | `fd4c4e3d` Hotel reports: VAT collection by rate | Hotel → Reports | Complete | New **VAT by rate** tab: From/To inclusive, a tile with "VAT collected · N rate(s)", a table (VAT Rate / VAT Collected), a Grand Total footer and the server's note. Reads `hotel-setup/reports/vat-summary`. The tab strip is `PrimaryScrollableTabRow` so five labels fit a phone. Files: `HotelOpsRepository.kt`, `ui/hotel/HotelReportsScreen.kt`. |
| 9 | `fb6c2836` Real Estate: keep project/building after save | Real Estate → Project Expense / Project Income | Complete | Picking an account no longer clears the project/building; both survive a saved line and a saved voucher. The project box stays open until an account is picked; building follows the project. A line that is not an expense/income head still saves untracked. Files: `ProjectExpenseViewModel.kt`, `ProjectExpenseScreen.kt`, `ProjectIncomeViewModel.kt`, `ProjectIncomeScreen.kt`. |
| 10 | `609fa5f6` Sales Summary: total every filtered record | Real Estate → Sales Summary | Complete (no code change needed) | The Android screen already prints the server's `totals` block rather than re-adding visible rows. The server includes installment receipts, so Received/Due agree with Sold Units. `ui/realestate/SalesSummaryScreen.kt`. |
| 11 | `08ca7cf4` Cash Flow Statement (indirect method) | Reports → Financial Statements → Cash Flow Statement | Complete | New bespoke screen under the two Trial Balances, gated on `cash.flow.statement`. Filter: branch + date range, opened year-to-date from the branch's business date. Reads `reports/cash-flow-statement` (GET, `branch_id`/`start_date`/`end_date`, `yyyy-MM-dd`). Row wording and order ported rule-for-rule from `cashFlowStatementRows.ts` (`ui/reports/CashFlowRows.kt`): operating → non-cash → working capital → subtotals, investing, financing, optional "Other movements not classified", net increase/decrease, opening/closing cash, and the two ledger-difference rows when the server says it does not reconcile. Four summary tiles and the web's basis sentences. Files: `data/repository/CashFlowStatementRepository.kt`, `ui/reports/model/CashFlowStatement.kt`, `ui/reports/CashFlowRows.kt`, `CashFlowStatementUiState.kt`, `CashFlowStatementViewModel.kt`, `CashFlowStatementScreen.kt`. No print/Excel export — print stays web-only by the existing policy. |
| 12 | `08ca7cf4` General Ledger | Reports → Financial Statements → General Ledger | Complete | New bespoke screen gated on `general.ledger`. Filter: branch, optional searchable **Accounts Head** (`reports/general-ledger/accounts?search=`; blank = All Accounts), start/end dates opened year-to-date. Reads `reports/general-ledger` (GET) page by Accounts Head at the web's 25 per page; four total tiles summed over the full filtered set; one card per head with its group trail and code, a leading Opening Balance row, every posted entry, the server's per-row running balance, a Total footer and a Closing Balance footer; Previous/Next pager. The web's Voucher-cell link is carried as an ACTION pencil through the existing `VoucherEdit` permissions. Files: `data/repository/GeneralLedgerRepository.kt`, `ui/reports/model/GeneralLedger.kt`, `GeneralLedgerUiState.kt`, `GeneralLedgerViewModel.kt`, `GeneralLedgerScreen.kt`. |
| 13 | `f0028a3b` + `c59b2cfb` Invoice Wise Profit | Reports → Financial Statements → Invoice Wise Profit | Complete | New bespoke screen gated on `invoice.wise.profit`. Filter: branch, **Search Invoice** (invoice number; blank = all), start/end dates opened on the branch's month so far (`trx date` day 1 → trx date). Reads `POST reports/invoice-wise-profit` with `branch_id`, `startDate`, `endDate`, `search`, `page`, `per_page` (`yyyy-MM-dd`). Columns: #, Inv. No., Date, Customer, Inv. Amount, Received, Discount, Profit; footer totals from the server's whole-filtered-set `summary`, not the page; Previous/Next pager. Amounts follow the web: zero prints "-" except **Received**, which prints "0.00" at a minimum of two decimals; negative profit is red (the web's `formatReceivedAmount` and `thousandSeparator`). The row's Edit pencil uses the existing `VoucherEdit` permissions, and paging re-asks with the applied filters. Print stays web-only by policy. Files: `data/repository/InvoiceWiseProfitRepository.kt`, `ui/reports/model/InvoiceWiseProfit.kt`, `InvoiceWiseProfitUiState.kt`, `InvoiceWiseProfitViewModel.kt`, `InvoiceWiseProfitScreen.kt`, plus registry/routes in `report/ReportConfig.kt`, `report/ReportEndpoints.kt`, `navigation/MenuGroups.kt`, `navigation/ParityGraph.kt`, `ui/reports/ReportsHomeScreen.kt`, and `di/ServiceLocator.kt`. Compile, unit tests (incl. 1 new formatting case) and lint green 2026-11-14; not device-verified. |

## Implemented 2026-11-14

| # | Web change | Screen / workflow | Status | Verification notes |
|---|---|---|---|---|
| 13 | `f0028a3b` + `c59b2cfb` Invoice Wise Profit | Reports → Financial Statements → Invoice Wise Profit | Complete | Implemented this session; see the row 13 note above for the full description and file list. `compileDebugKotlin`, `testDebugUnitTest`, `lintDebug` and `assembleDebug` all BUILD SUCCESSFUL on 2026-11-14. Device pass attempted: emulator booted, APK installed, signed-in role's Reports list does not contain the report because `invoice.wise.profit` is not granted, so **not Verified** — see "Device verification attempt". |
| 15 | `9f3c02bd` + `ae19ca1e` + `47d24903` Production Register and Batch Costing | Production → Production Register / Batch Costing | Partial | First P2 slice. New `production/ProductionMenu.kt` (menu requires a `production.*` key **and** `manufactur_control`), `ui/production/ProductionHomeScreen.kt`, `ProductionRegisterScreen.kt` (From/To month-to-date, four summary tiles: Net sales, Cost with allocated, True gross profit, Abnormal loss; 14-column batch table with multi-output lines, expiry, loss/abnormal, recipe, variance, source-changed flag and Detail link), `ProductionCostingScreen.kt` (master facts; recipe variance; Inputs; consumed purchase layers; allocated expense lines; output layers), plus `data/repository/ProductionRepository.kt`, models, UI state/VM and route gates. Reads `production/report/register?from_date&to_date` and `production/report/costing/{id}`. Print stays web-only. Remaining P2 screens: Entry, Recipe, Sales, Sales Return, Purchase, Scheme, Free Goods, Near Expiry. Files also touched: `session/Settings.kt`, `data/remote/dto/SettingsResponse.kt`, `data/repository/SettingsRepository.kt`, `navigation/{AuthenticatedShell,ParityGraph,DrawerMenus,MenuGroups}.kt`, `di/ServiceLocator.kt`. Compile/test/lint green; not device-verified — the signed-in branch's drawer showed no Production entry, consistent with `manufactur_control` being off (and/or no `production.*` grant), so the screens were not opened. |
| 16 | Mobile-only fix (owner report, 2026-11-14) | Invoice → Tiles Sales/Purchase → Memo/Challan rows | Verified | All four labels are now **persistent** inside their boxes: a small label line above the value in each field, never a placeholder that vanishes on typing. Both date boxes also carry `dd/mm/yyyy` until a date is picked. The shared 52dp frame needed a fixed 16dp label line so the input could not squeeze it away. File: `ui/invoice/TilesInvoiceScreen.kt` (`InlineLabelTextField`, `InlineLabelDateField`). Verified on `Pixel_Stable`: opened Invoice → Sales, all four labels visible; typed `123` into Memo No. and its label stayed; cleared the test value. Test/lint/assemble green. |
| 17 | Mobile-only fix (owner report, 2026-11-14) | Invoice → Sales / Purchase (standard and Tiles) → product search | Complete | Results and the selected value now read **"Product Code — Product Name"**; a product with no code shows only its name. Added `InvoiceProduct.dropdownLabel` and `TilesProduct.dropdownLabel`, used by `InvoiceFormViewModel.searchProducts`, `InvoiceFormScreen.ProductEntry`, `TilesInvoiceScreen.searchProducts` and its selected-product field. Selection stays keyed on the product **id** (`productCache[option.id]`), so two products sharing a name (with different codes) remain distinct. Unit test covers the label and distinct ids. Device: on `Pixel_Stable` Sales Invoice, searched and selected a result; the line added was `GVSTRM-26602 - 10.31" X 24"- Homogenious Stair` at 50 Pcs × 210, i.e. the right product. The popup's own label text could not be captured by UIAutomator (separate window); it is unit-tested. Test/lint/assemble green; form reset afterwards. |
| 18 | Mobile-only fix (owner report, 2026-11-14) | Account menu order | Verified | Reordered to the owner's numbered sequence: Dashboard, Profile, My Tasks, (Switch Branch when offered), My Devices, Subscription, Light, Full Screen, Change Password, Request Account Deletion, then Log Out. The two security/destructive actions carry `afterToggles = true` so they render below the theme/full-screen switches instead of above them. File: `ui/components/AccountMenu.kt` (`AccountMenuItem.afterToggles`, `AccountMenuEntry`, `accountMenuItems`). Verified on `Pixel_Stable` with the menu open; test/assemble green (lint not re-run for this UI-only order change). |
| 19 | Mobile-only fix (owner report, 2026-11-14) | My Devices → Last used / Signed in | Verified | Timestamps now read `dd/mm/yy HH:mm:ss` instead of the raw `yyyy-mm-dd HH:mm:ss`. Added `DateFormat.dayMonthYearShort` (compact year, keeps the clock; normalises a `T`/`Z` timestamp); `MyDevicesScreen` uses it for both rows. Unit test covers ISO, `T…Z`, day-first and blank inputs. Verified on `Pixel_Stable`: `14/11/26 10:39:05`, `14/11/26 08:44:56`, `13/11/26 12:06:55`, `13/11/26 11:10:30`. Test/assemble green. |

## Implemented 2026-11-17 (React `47d24903..9698fc1b`)

| # | Web change | Screen / workflow | Status | Verification notes |
|---|---|---|---|---|
| 20 | Production module (web `ProductionEntry.tsx`, `ProductionSales.tsx`, `ProductionPurchase.tsx`, `ProductionSalesReturn.tsx`, `ProductionScheme.tsx`, `Recipe.tsx`) | Production menu | Complete | `production/ProductionMenu.kt` now lists Entry, Sales, Purchase, Sales Return, Scheme, Recipe, Register, Free Goods and Near Expiry; every screen is gated on its own permission and the drawer still requires `manufactur_control`. Routes live in `navigation/ParityGraph.kt`. |
| 21 | `ProductionEntry.tsx` | Production → Production Entry | Complete | Four steps (Materials in / Products out / Waste & Labour / Recent batches). Recipe fill and re-fill at a make quantity, stock-on-the-date check, outputs with sales price + typed share (auto share by sales value), loss tolerance/basis/reason, allocatable expense lines, draft save/update, Post / Reverse / Delete, Edit draft. Files: `data/repository/ProductionRepository.kt` (`production/list`, `allocatable-expenses`, `available-stock`, `details/{id}`, `store|update`, `post|reverse|destroy/{id}`), `ui/production/ProductionEntryViewModel.kt`, `ProductionEntryScreen.kt`, models in `ui/production/model/Production.kt`. Deviation: no warehouse picker (godown sent null) and no package-unit entry; both noted under P2. |
| 22 | `ProductionSales.tsx`, `ProductionPurchase.tsx`, `ProductionSalesReturn.tsx` | Production → Sales / Purchase / Sales Return | Complete | One shared form (`ProductionInvoiceScreen.kt` + `ProductionInvoiceViewModel.kt`): find a voucher by Vr. No., party search (`chart_of_accounts/ddl/l4-list`, acType 3), bill no/date, note, discount, paid/received/refund with the cash party (17) locked, free line at price 0, scheme free row added automatically on a sale (`production/schemes/match`), stock-shortage question with Continue Save on a sale. Payloads match the web: purchase `paymentAmt`, sale `receivedAmt`, return `supplier_id`/`sales_invoice_number`/`sales_invoice_date`/`netpayment`. Edit endpoints are POST `{invoiceNo}`. Printing stays web-only. |
| 23 | `ProductionScheme.tsx` | Production → Scheme | Complete | Buy-X-get-Y form with same-product switch, threshold/free qty, from/to, repeatable (Bengali wording), list with edit and retire (retire never deletes). Files: `ProductionSchemeScreen.kt`, `ProductionRepository.fetchSchemes/saveScheme/retireScheme`. |
| 24 | `Recipe.tsx` | Production → Recipe | Complete | Recipe tab + Recipe List tab, header Save/New version/Clear, materials editor (kind material/packaging, note), version copy with a confirmation, retire/remove. Files: `RecipeRepository.kt`, `RecipeViewModel.kt`, `RecipeScreen.kt`, `model/Recipe.kt`. |
| 25 | `FreeGoodsReport.tsx`, `ExpiryReport.tsx` | Production → Free Goods / Near Expiry | Complete | Free Goods: from/to, per-row qty × unit cost = value, Total qty/cost and the Bangla note. Near Expiry: as-of + days, days left (expired in red), batch made vs product on hand, row opens Batch Costing. Files: `ProductionReports.kt`, `ProductionRepository.fetchFreeGoods/fetchExpiry`. |
| 26 | `purchase-advance/*` (new module) | Transaction → Advance for Purchase | Complete | List with In-hands / Owed / Entries-dated tiles, head-vs-rows integrity banner, Give Payment / Advance Settlement (employee, amount, cash/bank, bank account, note), Show-everyone switch + Refresh, and the employee ledger dialog with From/To, opening, goods under each bill, totals and closing. Files: `data/repository/PurchaseAdvanceRepository.kt`, `ui/purchaseadvance/PurchaseAdvanceViewModel.kt`, `PurchaseAdvanceScreen.kt`. Menu/permission `purchase.advance.view` (+ `.create` for entry), Transaction group, `Route.PURCHASE_ADVANCE`. Print and the bill-paper viewer stay web-only. |
| 27 | `AddBranch.tsx` (2026-11-14 + `booking_sms`) | Branch → Dropdown / Hotel Setup steps | Complete | Two new wizard steps: **Dropdown** (party/product search line counts and the show-code/mobile/address/father, category/brand/group/name/prices/unit/balance switches) and **Hotel Setup** (check-in/out times, hold hours, VAT/Due/Income modes with the web's wording, registration-card terms). Feature Controls gained **Hotel Booking SMS**; `sms_service` is now owner-only, as on the web. Files: `ui/branch/BranchForm.kt`, `AddBranchUiState.kt`, `AddBranchViewModel.kt`. |
| 28 | `BookingFormScreen.tsx` (booking advance) | Hotel → New Booking | Complete | An **Advance (optional)** block on a new paid booking: amount, How (Cash/Bank/Card/Mobile), the till filtered by side, Reference, and the advance-receipt note. Sent as `advance_amount`/`advance_method`/`advance_coa4_id`/`advance_reference` inside the booking's own store call; tills come from `hotel-setup/bookings/folio/tills`. Files: `HotelNewBookingScreen.kt`, `HotelRepository.storeBooking`. |
| 29 | `ledgerWithProductUtils.ts` / `LedgerWithProduct.tsx` (footer) | Reports → Ledger Details footer | Complete | The footer is now one right-aligned line: Opening · Pur. Qty · Sal. Qty · Pur. Amt · Sal. Amt · Inv. Amt · Debit · Credit · Closing, with `Closing = Opening + Sal. Amt − Pur. Amt − Inv. Amt + Debit − Credit` and the opening row excluded. Files: `ReportConfig.ledgerFooter`, `GenericReportScreen.ledgerFooterLine`. |
| 30 | `MonthlyReport.tsx` | Reports → Monthly Report | Complete | The five money columns now total in a **Grand Total** row (the web computes its tfoot from the same rows). File: `report/ReportConfig.kt`. |

## Implemented 2026-11-19 (React `9698fc1b..475c6ce5`, 20 commits)

| # | Web change | Screen / workflow | Status | Verification notes |
|---|---|---|---|---|
| 31 | `5bfe8ab8` + `05e57518` Purchase Invoice charges | Invoice → Purchase (Tiles) | Complete | A Tiles purchase bill now carries the same three heads the sale carries on the way out: **Carrying Inward** (coa4 197, or 198 on an older chart), the tax head the branch names **TDS/VAT** (41) and **Service Charge** (42). All three are folded into Current Invoice, into the cash counter's auto payment, and posted in the save body. Each box is named by the account it posts to — `settings/service-list` is now loaded for a purchase too, as the sale already did. Reopening a bill reads the three back off the voucher's own ledger legs, either side of the book (`findCoaAmount`: debit then credit, across every leg). Files: `ui/invoice/TilesInvoiceScreen.kt` (`carryingInwardAmt`, `onCarryingInward`, `billAmount`, `invoicePayload`), `data/repository/InvoiceEdit.kt` (`InvoiceEdit.carryingInwardAmt`, `amountOf`). Unit test added for the bill total and the return's exemption. |
| 32 | `475c6ce5` Product Stock, Stock Details, Closing Stock: Branch out, Product in | Reports → Product Stock / Stock Details / Closing Stock | Complete | The Branch box is gone from all three — each follows the **login's own branch** (`GenericReportViewModel.ownBranchId`). A matching **Product** box sits beside Category and narrows **strictly**: the request carries `product_id`, and the answer is narrowed again **before grouping**, so the Brand/Group/Category headings, group totals and Grand Total all follow the picked product. The id decides whenever a row carries one; the picked name is the fallback for a closing-stock answer that arrives without ids (`report/ProductNarrowing.kt`, unit-tested). The narrowing reads the product the rows were **asked for**, so picking another without Apply leaves the table standing. Product Stock now also posts its Search box as `product_name` (`ReportConfig.searchParam`), as the web does. Files: `report/ReportConfig.kt` (`hideBranchField`, `strictProductNarrowing`, `searchParam`), `GenericReportUiState.kt`, `GenericReportViewModel.kt`, `GenericReportRepository.kt`, `GenericReportScreen.kt`. |
| 33 | `b8321400` Purchase Ledger: the bill's total carries its charges | Reports → Purchase Ledger | Complete | The Total column and the footer now read `purchase_master.total` (which holds the bill's carriage, tax and service charge) instead of summing the goods lines, and the Balance is worked from it — so a bill paid in full reads a nought balance rather than −1,800. Falls back to the detail sum for a payload with no master total or a goods-only bill; Sales is untouched. Files: `data/repository/TradeLedgerRepository.kt` (`TradeLedgerRow.billTotal`, balance, `totals()`), `ui/reports/TradeLedgerScreen.kt`. |
| 34 | `a45d4862` Ledger Details: the footer's Debit and Credit are the column totals | Reports → Customer Supplier Statement (Ledger Details) | Complete | The opening row is a row of the table, so its figure now counts inside the Debit (or Credit) column total, and the closing is worked from those same totals. A statement filtered by product carries no opening row, so there the opening is still added by hand — otherwise the closing would lose it. File: `ui/reports/GenericReportScreen.kt` (`ledgerFooterLine`). |
| 35 | `d236bd59` Attendance list: Approve Range | HRM → Manual Attendance | Complete | An **Approve Range** button beside Load takes the Fill From/To days, reads each day one at a time (the path the daily list already uses), approves what came back still pending in ten-entry groups, and then **reads the touched days back** so the message reports what actually changed rather than what the server accepted. Leave days and already-approved rows are skipped; the range is capped at 31 days. Files: `ui/hrm/ManualAttendanceScreen.kt` (`approveRange`, `attendanceRangeDays` — unit-tested), `ui/hrm/model/HrmModels.kt` (`isLeaveDay`), `data/repository/HrmRepository.kt`. |
| 36 | `ecc4602d` Customer list: All turns the page size into every row | Customers → list | Complete | A **Rows** selector with the web's choices (10/20/30/50/100/All). "All" is `per_page=0`, which the API answers with every matched row; it is a real choice, not the ten-row default, so the select shows it and the row numbering starts at 1. Files: `ui/customer/CustomerListUiState.kt` (`CUSTOMER_PAGE_SIZES`, `perPageValue`), `CustomerListViewModel.kt` (`onPageSize`), `CustomerListScreen.kt`. |
| 37 | `e543ab32` Search runs on Enter | Customers → search box; Sales/Purchase Return Ledger → search box | Complete | Enter in the search box now runs that screen's own Search/Apply — the same handler, filters and page reset a button click uses. Files: `ui/customer/CustomerListScreen.kt`, `ui/reports/TradeLedgerScreen.kt` (`imeAction = Search`, `KeyboardActions`). The web's Add-Customer Ctrl+S has no equivalent on a touch device. |
| 38 | `b57c609b` Hotel folio: the bill button says Generate Bill | Hotel → a booking's folio | Complete | The bill action, its confirmation dialog and the charge panel's hint now say **Generate Bill** / **Bill Generated**, as the web does. Files: `ui/hotel/HotelFolioScreen.kt`. |
| 39 | `ec1d961c` Purchase Advance: "Advance Payment" | Transaction → Advance for Purchase | Complete | The first segment and its submit button now read **Advance Payment**, the web's wording. Files: `ui/purchaseadvance/PurchaseAdvanceScreen.kt`, `PurchaseAdvanceViewModel.kt` (`submitLabel`). |
| 40 | `72f1cf52`, `c68be285`, `1cb2f321`, `cbe6651d`, `1e30e6bf`, `ca894d5b`, `837e27e5`, `58c46257`, `cbc35c43` | Print designer, report filter layout, sidebar icon | Web-only | The amount/due-in-words template fields, the branch Money Format wording in print, the Ledger Details print sheet and its totals band, the Business Summary / Product Profit Summary / Trial Balance filter-line layout, and the Hotel sidebar icon are all web surfaces this app does not have (print stays web-only by policy; the financial statements in those layout commits — Business Summary, Product Profit Summary — are still unported on Android, see P1). |
| 41 | Delivery (Reseller-ui, uncommitted 2026-12-06): closed status, Edit, Cancel Undelivered Quantity | Delivery / Delivery Report / Delivery System dashboard | Complete (not tapped on a device) | Report: status `closed` reads **Closed (rest cancelled)**, a Cancelled column and total, a Closed filter and count. Dashboard: a Cancelled tile when anything was cancelled; pending is the API's; "This Month" counts from the branch transaction date (phone day as fallback). Delivery: per-line Cancelled; **Edit** (`delivery.edit`) via `delivery/edit` + `delivery/update` (Other deliveries / Most on This / This Delivery, editAllZero, qtyOverMax, shortage dialog reused); **Cancel Undelivered** (`delivery.cancel_remaining`, hidden for the cash customer) with idempotency key, history with Reverse (server decides Administrator) and the credit note shown on screen (no paper in the app). Files: `ui/delivery/DeliveryScreens.kt`, `values*/strings.xml` (`delivery_*`). |
| 42 | `799169a8` Quotation VAT/discount Fixed or %, Discount wording, icon row actions (API `90f59a34`) | Quotation → New/Edit, View, List | Complete (not tapped on a device) | Form: TDS / VAT and Discount each have a Type (Fixed / Percentage (%)); % works the amount out from the subtotal (2 decimals, shown under the row), refuses over 100, and sends `vat_percent` / `discount_percent` (null = Fixed) with the amounts; edit/revise/copy reopen with the stored percent. "Extra Discount" is now **Discount**. View: "TDS / VAT (5%)" / "Discount (10%)" when a percent was used. List: row actions are tinted 32dp icon tiles (`IconBadge`, TalkBack names), Create Invoice filled; the View page keeps worded buttons. Server refusals were already shown in the server's words (`WebApi.messageOf`). Web-only: list Reset button, Enter navigation, print paper tokens. Files: `ui/quotation/QuotationFormScreen.kt`, `QuotationViewScreen.kt`, `QuotationListScreen.kt`, `values*/strings.xml` (`quotation_*`). |
| 43 | `799169a8` HRM fixes (API `90f59a34`): loan installment, approved-day confirm, joining-date refusal, Range Approve paging, Employee List load, refusal messages | Transaction → Employee Loan; HRM → Loan Balance / Loan Ledger; HRM → Attendance Register | Complete (not tapped on a device) | **Loan:** optional Monthly Installment box (blank = whole balance; red line + Save off when above the loan; digits only so never negative); sent as `installment` (null when blank) on save and `hrms/loan/update`; edit reloads it from `hrms/loan/search`. Loan Balance shows the `installment` column; Loan Ledger adds it last. **Attendance:** pencil on an approved row asks first (`hrm_att_approved_edit_*`), then Save sends `update_existing` + `confirm_approved=1`; the replace-existing dialog adds the re-approval note and sends `confirm_approved` when the day is approved; a 422 `code=approved_entry` shows the server's message as the same confirm. Joining-date refusals and the bulk `before_joining` sentence show as the server words them (the store now reads the 422 error body once, `HrmRepository.bodyOf`). `getAttendanceEntries` pages `per_page=100` until a short page (Range Approve + the list). Already held, no change: Employee List loads on open and its pager keeps filters (AppList engine); salary/bonus generate + payment refusals already show the server `message`/`error` (`parseMessage`); bonus amounts already round as the server does. Not on mobile: range fill (bulk is single-day), festival bonus payment screen, salary voucher heads (PF Payable change needs nothing). Files: `data/repository/HrmRepository.kt`, `data/repository/TransactionRepository.kt`, `ui/hrm/ManualAttendanceScreen.kt`, `ui/hrm/model/HrmModels.kt`, `ui/transaction/TransactionForm{UiState,ViewModel,Screen}.kt`, `report/ReportConfig.kt`, `values*/strings.xml` (`hrm_att_approved_*`, `hrm_loan_installment*`). |
| 44 | LPG Business module (Reseller-ui, uncommitted 2026-12-06; contract `docs/LPG/2026-12-06-lpg-business-plan.md`) — menu, switch, Setup | Drawer → LPG Business (one entry, orange, fire icon) → Dashboard; Setup: Cylinders, Exchange Settings, Opening Stock, Owed Opening | Verified on emulator (local API) | Hidden unless branch `lpg_business_module` is on (`MenuPermissions.branchModules` "lpg"; `SettingsResponse.lpgBusinessModule`; switch added to Branch form so a branch save keeps it). Permissions `lpg.view/setup/purchase/sale/adjust/report`. Cylinders: add/edit (new brand/size inline), on/off; Exchange rules; Opening full/empty/damaged; Owed opening add/edit. Files: `lpg/LpgMenu.kt`, `navigation/LpgGraph.kt`, `ui/lpg/LpgShared.kt`, `LpgSetupScreens.kt`; wiring in DrawerMenus, AppNavigation, AuthenticatedShell, MenuGroups, WebMenuIds, MenuIcons, Color.kt, BranchForm; `values*/strings.xml` (`lpg_*`), `assets/i18n_bn.json` (17 menu labels). |
| 45 | LPG Business — Reports and Dashboard | Dashboard tiles; Stock, Other-brand Empties, Customer Owed, Company Owed, Daily Sales, Cylinder Ledger | Verified on emulator | `ui/lpg/LpgReportScreens.kt`. Ledger needs a party or cylinder; voucher numbers open the voucher view. Daily Sales API also returns `item_qty`/`item_amount` — not shown as a column yet. |
| 46 | LPG Business — Transactions incl. accessories (contract §5a) | LPG Sale, Refill Purchase, Empty Received/Returned, Damaged, Brand Swap, Voucher List, Voucher View (Edit/Delete) | Verified on emulator | `ui/lpg/LpgTrxScreens.kt`. Sale: owed now/after, exchange charge from rules, stock-shortage confirm (resend `allow_negative`). Accessories section on Sale and Purchase: product search (`InvoiceRepository.searchProducts`), qty, rate from sale/purchase price (editable), amount, **Items** total; sent as `{kind:'item', product_id, qty, rate}`; items-only bills allowed; view shows item lines + Items row (`item_amount`). Not built: print/share of an LPG voucher, in-app help topic. |
| 47 | LPG Business — web follow-ups to React `c9a87912` (2026-12-06) | LPG Dashboard, LPG Sale, cylinder pickers, Voucher View, Voucher List, Opening Stock, Exchange Settings, reports | Builds; not tapped on a device | Dashboard: five Canvas charts (30-day sales area, today's cylinders by brand, this month's gas/cylinder/exchange-charge donut, stock by brand full vs empty, this month by size refill vs package stacked) from `charts`; live refresh every 30 s while RESUMED (quiet, a failed refresh keeps the figures) with a green "Live · updated" line; last figures per branch shown at once on return. Voucher View (sale + refill purchase): one table # / Description / Kind / Qty / Rate / Amount, empties under their refill, other-brand exchange charge as its own line. LPG Sale: "+ Add New Customer" quick dialog (name, mobile, address → `contact/store`, then picked by mobile/name). Cylinder picker: dialog with word search (any order, English or Bangla); cylinder name in the screen's language. Counts grouped with '-' for zero (`lpgQty`). Voucher List: Search first. Opening Stock / Exchange charge boxes right-aligned (`AppTextField.textAlign`). Not mirrored: print / Back to Dashboard buttons (no LPG print on mobile; system back), sticky headers on card lists (reports and Voucher List already use `ReportTable` sticky header). Files: `ui/lpg/*`, `LpgDashboardCharts.kt`. |
| 48 | `a6bdc3f1` + `559bd9ae` Cheque / Receive Register: View popup | Real Estate → Check Register | Complete (not tapped on a device) | Eye chip opens the payment details: header in the button colour (amount, receipt no, Collected/cheque-status badge), facts grid with empty ones hidden (Payment Date/For/Mode, Check/Ref No, Bank, Branch, Collect Date), Note section. AppList engine got `paymentView` (row keeps its raw JSON). Files: `applist/AppLists.kt`, `data/repository/AppListRepository.kt`, `ui/applist/AppList{Screen,UiState,ViewModel}.kt`, `ui/realestate/UnitPaymentDetailsDialog.kt`. |
| 49 | `ba7dd515`, `2db448b3`, `251f1966` row action icon chips | Every AppList list (Category, Brand, Product Group, Pack Size, Unit, users, companies…) and Bank Opening | Complete | Actions are bordered 36dp chips 8dp apart (`ui/components/RowIconChip.kt`). Bespoke (non-AppList) report/hotel/HRM screens were not restyled. |
| 50 | Subscription block (web RequireSubscription / 10031 / DefaultLayout) | Subscription Expired gate | Complete (not tapped on a device) | The block screen now offers "Choose a plan and submit payment": the shared payment form (`PaymentSubmitContent`) with only a back arrow, no drawer/menu. Plans, current and manual-payment are all under `api/subscription/` (always allowed), so submitting never re-raises the block; the server's answer shows on the block screen. Block screen strings in en/bn. Files: `ui/subscription/SubscriptionBlockGate.kt`, `SubscriptionBlockedScreen.kt`, `PaymentSubmitScreen.kt`. |
| 51 | `7c40a13e` opening-off notices translated | Bank Opening; Customer / Product opening import | Complete | `opening_off_accounts/customers/stock` in en/bn. |
| 52 | `66ed1d6f` Monthly attendance opens on the month grid; staging login | HRM → Monthly Attendance; Login | Complete | Month Matrix is the first and default tab. Login hides Google, New Company and the "or continue with" line when the server host contains "staging" (`ServerConfig.isStaging`, the API's DemoService rule). |
| 53 | Branch `name_local` | Every branch dropdown (ReportRepository list, transfer list, user branch list, asset branches, Switch Branch) | Complete | `KnownLabels.localOr(name, name_local)` — Bangla name when the app is in Bangla and one is filled (web BranchDropdown). The app has no branch header/pad (prints are web-only); the dashboard heading already used `name_local`. |
| 54 | `ae715c70` Approval Center voucher link; `e0e2b6a6` Pending Deliveries DO/PO totals | Admin → Approval Center; Orders → Pending Deliveries | Complete | Voucher number underlined and opens its own form through `VoucherEdit` (bank pair from `is_bank_voucher`). Pending Deliveries footer adds DO Total, PO Total and (when any) Stock Order Total under Total; kind from `order_type`, else PO-/DO- prefix. |
| 55 | `7bfb276f` Attendance: Single Employee entry | HRM → Attendance Register → Single Employee tab | Complete (not tapped on a device) | Whole month or one day from `hrms/attendance/entries/employee-days`; per-day card (status, in/out, remarks), quick Present/Absent for blank working days, approved-day confirm, read-only reasons (before joining, future, locked, leave), Save (n) through `entries/store` one day at a time with per-day failure reasons. File: `ui/hrm/SingleEmployeeAttendance.kt`. |
| 56 | Not carried (2026-12-06) | — | Web-only / N/A | `09deacb2` Add Customer placement (mobile list is stacked, no misalignment); `54f4e70e` undelivery print; `1c1ab268`/`a64ddadf`/`12104c23`/`89214d0b`/`1c1ab268` demo cards and Demo Data (staging demo tooling); docs-only commits. |
| 57 | `484fdd3c` LPG Dashboard Go to row; `6da5184b` Cylinder Ledger searchable cylinder; `61ddc0cd` Bangla digit search; `65f8b537` LPG negative-row tint | LPG → Dashboard, Cylinder Ledger, Cylinders, Low stock list, every cylinder picker, all LPG reports | Complete (not tapped on a device) | Dashboard: N/A, the app never had the Go to row. Cylinder Ledger: `LpgCylPicker` was already a search dialog over name + Bangla name; nothing new. Search: `lpgWordsMatch` (LpgShared.kt) folds ০-৯ to 0-9, lowercases, every word any order, a word may span spaces ("12kg" finds "12 Kg"); Cylinders list and Low stock dialog now use it too; `LpgWordsMatchTest`. Reports: `rowBackground` = `appColors.dangerTint` when any qty/money cell is below zero (light and dark). Web-only: `61ddc0cd`'s Asset / Hotel / HRM / referrer / tracked-product screens (no local text filter on those mobile screens), `36b8a31d` print column widths, Paper Layout commits `fea10df2`..`129485e2`, and `65f8b537`'s Paper Layout papers (prints are web-only). |
| 58 | `79d59b0d` Customer list balance-range presets | Customers → ▾ at the search box's end | Builds; not tapped on a device | Ranges from `GET contact/balance-ranges` (defaults when empty: All due, 0–1,000, 1,000–10,000, 10,000–1 lakh, Over 1 lakh, Advance / payable); picking one types `> from and < to` and searches. A saved row equal to a default (limits + name in either language) shows in the app's language. "Arrange list…" (cs.edit): name/from/to rows, add/delete/move, reset, client-side validation as the server's, `POST contact/balance-ranges` (defaults as they stand save as `[]`). Files: `ui/customer/BalanceRanges.kt` (logic, `BalanceRangesTest`), `BalanceRangeUi.kt`, `CustomerListScreen/ViewModel/UiState.kt`, `CustomerRepository.kt`. Not carried: the web print's "Balance: {name}" line (no customer-list print on mobile). |
| 59 | `79d59b0d` Delivery smoke-test fixes (API `19ae255f`) | Delivery / Delivery Report / Delivery System dashboard | Builds; not tapped on a device | Quantity boxes (deliver and Cancel Undelivered) say under the box as it is typed: more than pending (N) / at least 0.01 / enter a number; Save and Cancel Quantity refuse a figure that rounds to 0.00. Cancel dialog: a wrong line shows `-` and adds nothing to the credit. Load: stock-on-invoice, then nothing pending, then not approved (box + message, Save off); the approve-first box never shows beside nothing-pending. Dashboard: **Closed (rest cancelled)** tile when any, so status tiles sum to Invoices. Dates on all delivery screens follow the branch **Date Format** (`date_format` now read into Settings → `DateFormat.branch`; other screens still dd/MM/yyyy). Recent Deliveries: 15 per page, Previous/Next. Not carried: challan total row and Tiles box/piece packaging (the app has no challan print), sticky table header, Esc. Files: `ui/delivery/DeliveryScreens.kt`, `core/DateFormat.kt`, settings DTO/repository/`Settings`/`SessionManager`, `values*/strings.xml`, test `ui/delivery/DeliveryQtyTest.kt`. |
| 60 | Web staging demo login cards (DemoLoginAccounts) | Sign-in page, under the form | Builds; not tapped on a device | `GET demo/cards` lists the built demo businesses (empty off staging, so nothing shows); a card signs in through `POST demo/login` `{demo: key}` and follows the normal sign-in path (device limit, error message). Names for the 13 recipe keys in both languages; an unknown key keeps the server's name. Files: `ui/login/LoginScreen.kt`, `LoginViewModel.kt`, `AuthRepository.kt`, `ApiService.kt`, `dto/LoginResponse.kt`, `values*/strings.xml`. |
| 61 | `b07ecc8c` + `6d3b8267` Production card redesign and menu regroup | Production → home, Sales / Purchase / Sales Return, Scheme, Recipe, Production Entry | Complete (not built or tapped; coordinator builds) | Look only — no VM, payload or calculation change. Home: `navigation/MenuGroups.kt` PRODUCTION is now **Transactions** (Entry, Sales, Purchase, Sales Return) / **Setup** (Recipe, Scheme) / **Reports** (Register, Free Goods, Near Expiry) headings, the LPG pattern; the web turned these into three route-tab bars, the app keeps one grouped home. Shared pieces in new `ui/production/ProductionCards.kt` (numbered square step card, summary row with dot, coloured Due band, Edit chip with Cancel edit, stat chip, step tile). Invoice form (`ProductionInvoiceScreen.kt`): cards 1 party/bill (+ Vr. No. finder at the top of card 1), 2 items, 3 payment; sum card Total / Discount / Net / Received·Paid / **Due** band (red owed, green settled) beside Save; a return shows **Refund total** as the band and Cash Payment under it; number boxes say "0". Scheme: three cards (Scheme and product / The rule / Validity · Optional) and a live rule line (Buy N + product → Get N free + free item, Once per invoice / Free on every multiple · dates or Runs until retired) beside Save. Recipe: Recipe details / Materials cards, chips (Materials, Packaging, Yield, Normal loss of basis), Version placeholder "Auto". Entry: batch card + recipe card, a 2×2 step strip (1 Materials in, 2 Waste and labour, 3 Products out, Recent batches) with summaries and a tick once filled, the open step in one card, and a sticky Start over / Save draft bar (hidden on Recent batches). 44 `production_*` strings + 3 plurals in `values/` and `values-bn/`. Web-only: print buttons, the desktop two-column split. |
| 62 | `d9b3beca` + `9adb7894` + `9758490d` + `e1951043` Unit Sales redesign, real-estate words | Real Estate → Unit Sale; Sold Units | Complete (built 2026-12-08, not tapped) | Look only. Unit Sale: three numbered cards (buyer and unit / extra charges, optional / booking payment, or sale date and note on edit), price-lines table, totals card with Grand Total, Booking/Received and a Due band (red owed, green paid, neutral empty) with Save inside; "0" hints. Sold Units: the 7 summary-card labels are string resources. Help `realestate-unit-sale` updated. Files: `ui/realestate/UnitSaleScreen.kt`, `ui/realestate/SoldUnitsScreen.kt`, `values*/strings.xml`, `assets/help/real-estate.json`. |
| 63 | `47bed604`, `e1951043`, `03ad13ec`, `91e4fe6e`, `28ca8425`, `0eeecfde`, `d9ae3068` app-wide look and language | Whole app | Complete (built 2026-12-08, not tapped) | Lighter placeholders: `AppColors.placeholder` (#A0A8B3 light/Modern, #707A88 dark) used by `fieldPlaceholderTextStyle()` and the login/register fields. Shared `SegmentedPill` (language, Menu Style, Light/Dark/Modern) now slides its lit chip. `i18n_bn.json` re-synced (+173 words) and `This month` added to `NavigationLabels`. Already held: Bangla digits (`core/LocalDigits.kt`), Modern as default. Not on mobile: date-picker month/year selects (Material DatePicker has no dark header), bilingual-input switch (no such field). Production web menu ids in `navigation/WebMenuIds.kt` now map to the three web tab-group entries. |
| 64 | Voucher number opens the voucher in a popup (web VoucherPrintRegistry / handleVoucherPrint) | Ledger; Cash Book; Bank Book; Cash & Bank Book (two column); Daily Account Book; Sales Ledger; Purchase Ledger; Voucher Register; Invoice Wise Profit; Ledger Details, Product In Out and Product Profit Loss (generic reports); Approval Center (Vouchers); Hotel Reports (Collection); Company Scheme Receivable and Receipts; Recycle Bin | Builds (2026-12-24); not tapped on a device | A voucher number is a link; a tap opens the shared `VoucherViewDialog`, closed by Close or a tap outside. One call for every type, `POST electronics/sales/invoice-print` `{voucher_no}`: product lines (qty × rate), master total and discount, then the accounting entries (account, remarks, debit, credit, total), notes, prepared/approved by. MI-/7- says it is a material issue. Blank, "-", Opening and summary rows stay plain. Approval Center: the number used to open the edit form and now opens the read-only voucher, as the web (owner rule 2026-12-07). Invoice Wise Profit: the web opens it from the row Print icon; the app puts it on the number. Daily Account Book: the number at the end of the description is the link, as on the web. Recycle Bin: `ListCellLink.VOUCHER_POPUP` on the spec; the server finds a deleted voucher by number (no status scope). Not carried: the designed print paper; LPG vouchers to the LPG view; Product In/Out, delivery and credit-note slips show accounting entries only; Sales/Purchase Return ledgers (the web number is plain there); Labour/Loan Ledger and Salary Mismatch (no web link); Product Profit Loss purchase_invoice column; Company Scheme "Print last receipt" button. Files: `data/repository/VoucherViewRepository.kt`, `ui/components/VoucherViewDialog.kt`, the screens above, `applist/AppLists.kt`, `ui/applist/AppListScreen.kt`, `values*/strings.xml`, help (cash-book, reports, hotel, settings, system). |
| 65 | Saved voucher in a popup after Save (web prints it; owner 2026-12-24: the app has no print, popup only) | Sales / Purchase / both Returns (General, Trading, Electronics, Construction); Tiles Sales, Purchase and Returns; Tiles and Trading Combined; Cash/Bank Received, Cash/Bank Payment, Journal (Transaction form and Cash Voucher, incl. Tiles and Head Office); Production Sales, Purchase, Sales Return; Hotel Payment/Received Entry and Asset Purchase; Order with Transaction (CHAL. NO. link) | Builds (2026-12-24); not tapped on a device | After a save or update, a **View voucher** button (`voucher_view_open`) under the saved message opens `VoucherViewDialog` for the saved number; a combined invoice gets one button per voucher, the number beside the label. Number from the save reply (`data.data.vr_no`; combined `purchase_vr_no`/`sales_vr_no` via new `InvoiceRepository.CombinedSaved`; the cash forms send it only in the message text, read with the web extractVoucherNo pattern in `TransactionRepository.savedVoucherNo`), or the edited voucher's own number when an update names none. The button goes when the next save, edit or search starts. Shared dialog: Product In (25-) / Product Out (26-) now list their lines from `product-in/details/{id}?by=trx` / `product-out/details/{id}?by=trx`. Whole-report papers need nothing (the screen is the report). Not carried: Employee Loan disbursement (the dialog does not read loans), Import payments and posted vouchers (no such list in the app), Quotation, delivery challan and hotel bill (already shown on their own screens), the designed print paper. |
| 66 | Web-parity sweep to `76504ede` (2026-12-24) | User Activity (Admin → Server Management); every numeric field; Real Estate Cash Payment; Hotel New Booking, Hall Booking, Layout; Company Scheme Receivable; Product Profit Loss; route and form permissions; Login History; Import File Stages; Sales/Purchase Ledger; Branch Setup; Invoice home and forms; Employee Loan | Builds (2026-12-24); not tapped on a device | **User Activity:** Customers and Customer logins tabs, Customers today card and tab (live first), device under From (Web / Mobile app / Web (phone)), customer logout, Login column on Suspicious. **P8:** `allowNegative` on `AppTextField`/`FieldTextInput`; a typed minus is refused unless the field allows it (opening balances do). **Real Estate Cash Payment:** Previous Balance (`trading/cash/received/previous-balance`) and Discount (Tk.) with project/building, behind the new branch switch **Cash Payment Discount?** (`cash_payment_discount`, Feature Controls). **Hotel P4/P5:** Enter walks New Booking; hall sittings wrap; Layout fits up to seven rooms a line. **Company Scheme Receivable:** View voucher after Receive. **Product Profit Loss:** purchase invoice numbers open the popup. **P17:** route gates in AppNavigation/ParityGraph and HRM setup forms (`HrmCrudForms.kt`) use the web's one-permission keys (delivery report, approval center/audit, imports, tiles sales return, HRM attendance reports, Real Estate add/edit, designation/level, attendance setup). **P18:** Login History session end and duration. **Import File Stages:** Payments and Vouchers lists from `import/file/details/{id}`, Add Payment with the server preview (`import/file/payment-preview/{id}`, `import/file/payments/{id}`) and Cancel with reason (`import/payment/cancel/{id}`), both behind `import.payment.manage`. **Sales/Purchase Ledger:** Service Charge, Transportation, TDS / VAT; purchase balance includes them; the saved Paper Layout (`print-templates/{sales_ledger|purchase_ledger}`) sets column order, headings and the vehicle line on screen. **P16:** branch Forms Setup Both; the invoice home asks which form; Edit opens the form that wrote the invoice (`invoice_workflow` from General Ledger, Invoice Wise Profit, Ledger Details); in-form Invoice Form switch. **Employee Loan:** View voucher after Save. Not carried: Tiles Purchase report (no endpoint; the web uses demo data); Ledger rows (`reports/api-ledger` sends no `invoice_workflow`, API change needed); print and Paper Layout designer (web-only by policy); raw OutlinedTextField/BasicTextField fields outside the P8 guard; Hotel Layout floor room count. |
| 67 | Web-parity sweep to `b371a24e` (2026-12-30) | Digital Halkhata; Zakat; Salary Generate; User Activity; Branch Settings (attendance); Branch Transfer List; Subscription Payment; Notification bell | Builds and unit tests pass (2026-12-30); Halkhata and Zakat not tapped (branch module switches off on the test company) | **Halkhata** (web 2026-12-28): list, new/edit, invite (SMS in batches of 50, WhatsApp per party), report; `halkhata.view/manage/send` behind `halkhata_module`. **Zakat** (web 2026-12-29): `zakat/report` + `zakat/settings`, tick groups in or out, stock at market value, nisab by gold or silver; `zakat.view` behind `zakat_module`. **Salary Generate** (be68170a): `hrms/salary-attendance-gaps` warning on both engines and in the confirm; the loan taken is capped at what the pay can carry. **User Activity** (66fe6f55): From/To, Today, This Month; the server gets `from`/`to`; the today tabs show the span. **Branch Settings** (ac807c2a / api c32f0f46): Sandwich one-sided rule (none | weekly | all) with the face-terminal options. **Transfer List** (04576fac): In Transit pill receives for the destination branch. **Pay Online** (e7643d08): `subscription/pay-online` returns the SSLCommerz page, opened in the browser; payment details are typed only there. **Notices** (820eef20): paragraphs, "quoted" words bold, title wraps. Already in: Ledger Edit `invoice_workflow` (api 00d96038, mapped in Ledger.kt); Users admin-only tabs (b0a0548b). Not carried: User List company expander and `platform_view` (no expander on mobile); row-actions dots and column widths (web-table only); Tiles Purchase report screen; Voucher Type Change, Problem Reports, print layout designers, menu arrangement, demo data. |
| 67 | Popups draw the web's paper (owner 2026-12-24: "popup paper layout এর মডিউল এর সাথে মিল রেখে"; no print) | Voucher popup (every VR NO link and View voucher button); Hotel Folio and Hotel Reports (bill, money receipt); Quotation list/view and the Expiring Soon / Conversion Summary reports; Real Estate Installment Create (statement) | Builds (2026-12-24); not tapped on a device | The web's own print components (DocumentPrint, VoucherPrintRegistry's papers, quotation, hotel and installment builders) are bundled by the web repo's `vite.paper.config.ts` + `src/paper-bundle/paperEntry.tsx` into `assets/paper/` (paper.js, paper.css, paper.html) and drawn in a WebView (`ui/components/VoucherPaperView.kt`, `PaperDialog`) served under the API's origin so the letterhead logo resolves; the branch's saved layout comes with the payload or `print-templates/{docType}`, else the default. Voucher kinds by prefix as the web: 3/10 sales, 4/9 purchase (hotel item bill), 13/12 returns, 1/2 cash, 5 journal, 25/26 stock slips, production by master; Delivery and Credit Note by voucher-type name (`settings/voucher-types`) with `delivery/print-data` / `delivery/cancel-remaining/print-data`. Employee Loan is a 2- cash payment voucher, so it shows on that paper. Anything else, or a paper that fails or takes over 10 s, keeps the native popup. Rebuild: `PAPER_OUT=<app>/app/src/main/assets/paper npx vite build --config vite.paper.config.ts`. Not carried: LPG vouchers (web opens the LPG screen), bank vouchers and other prefixes with no web paper, the Quotation Register's own sheet when no layout is saved, print font/row overrides. |
| 68 | Ledger Edit by form; Tiles Purchase report; Installment Create strings | Reports → Ledger (row Edit); Reports → Purchase & Sales → Tiles Purchase; Real Estate → Installment Create | Builds (2026-12-24); needs the API change below before it works; not tapped on a device | **Ledger:** `reports/api-ledger` (ReportsController::checkEloquentQuery) now selects `invoice_workflow` (NULL where the column is missing); the app passes it to `VoucherEditRow`, so Edit opens the form that wrote the invoice. **Tiles Purchase:** new `GET reports/tiles-purchase?month=YYYY-MM` (TilesPurchaseReportController, permission `tiles.purchase.report`) with the web sheet's columns; the app shows it on the generic report screen (`ReportConfig.tilesPurchase`, `ReportEndpoints`, MenuGroups, MenuPermissions). Company measurement, Monthly, Quarterly, Offer and Broken % are stored nowhere yet, so every invoice reads Missing until the owner decides where they live (`settingsFor()` is the one place to change); tile size is not stored either. **Installment Create:** every word from strings (43 `re_installment_*` keys, English and Bengali). Both API changes are uncommitted in the worktree `D:\www\cashbook_api_parity_wt`. The web Tiles Purchase screen still shows its demo list. |
| 69 | Whole-app parity scan and build (2026-12-25; owner: "যেগুলো বাকি আছে সেগুলোকে তৈরী করে দাও") | Accounts, Customers, CoA, Invoices, Orders, Inventory, Products, HRM, Hotel, Reports, Real Estate, LPG, Dashboard, Admin, Branch, Subscription, sign-in | Builds (2026-12-25); not tapped on a device | **Data-loss fixes:** CoA L3 edit sends `name_local`; hotel Room Type / Charge Type send `vat_rate` and `coa4_id`; Salary Generate follows the component engine (`salary/preview`, `generate-v2`); Amenity Kits save `item_id`. **Accounts:** CoA L4 add/edit (`coa-l4/form`), Journal (5-) edit, bank Select Order, Forms Setup cash/bank variants, customer row Delete / recent transactions / guarantors / nominees, Handle By Employee, Bangla boxes, Day Close strip on every page. **Invoices:** Forms Setup sales/purchase/return variants, Company Scheme sale form (`company-scheme/sale`), Balance Summary, quick add party, vehicle/notes suggestions, audit footer, Separate notes. **Orders/Inventory/Products:** order edit and Transaction Account, Pending Deliveries dates, Material Issue edit, transfer Edit/Delete/Receive, Brand/Category/Unit edit. **Lists:** filters, confirm row actions and `{id}` edit routes (Orders, Recycle Bin Restore/Remove, CoA, stock alerts, Employees, Company User, Online Users, Charge Types, RE lists, HRM gates). **HRM:** salary sheet Update/row delete/part payment/OT, Department/Level filters, Bonus Reports Update/Payment/Due, Salary Mismatch Clear, Grade apply-structure, report gates, leave/attendance approve gates and reversal, Fill Range, OT & Pay Rules, Attendance Devices (mapping, punches, analytics charts, settings, bulk sync), employee Card/Blood/Photo/Department/Grade and Salary tab. **Hotel:** halls in booking, settled bill Reopen, Booking Details, Property picker, Amenity Issue, Amenity tab, voucher List, Advance mode, Child, same-day note, cash card. **Reports:** Cash/Bank/Cash & Bank Book row Approve/Remove/Edit, Ledger approve and Descending, trade ledger Edit, Delivery Report gate; LPG voucher columns and Edit/Delete; LPG vouchers in the popup open the LPG view. **Real Estate:** layout popup Paid/Due and buttons with unit/sale prefill, Unit Sale nominees. **Dashboard/Admin:** Trading and Real Estate dashboards, new cards, Global Search (top-bar icon), Profile edit with OTP, Branch switches, plan seat limit on Add Branch/Add User, Subscription Assign, App Versions pills. **Words:** `scripts/sync-i18n.mjs` now takes every web leaf (8,560 pairs) plus app-only words in `scripts/i18n_app_extra.json`; Forgot Password / Registration on string resources. **Help:** 35 web topics copied, 13 merged. Not carried (owner to decide): Excel exports, Demo Data, website builder, per-screen help links, Import File editor, Head Office cash, area report placement, Tiles Purchase settings, dashboard chart cards, Onboarding Incomplete / Account Deletions screens. |
| 70 | Head Office cash form and dashboard chart cards (2026-12-25; owner picked these two from the open list) | Cash Received / Cash Payment, Dashboard | Builds (2026-12-25); not tapped on a device | **Head Office cash form:** `cashVoucherVariant` now opens the HEAD_OFFICE variant as the web indexes do: Cash Received on `business_type_id` 1, Cash Payment on `branch_types_id` 1, after the Forms Setup choice and before the inventory-system map. It posts the branch/project-wrapped batch to `accounts/received|payment` (Update to `…/api-update`, Search to `…/api-edit`); every row keeps its own branch. The branch list is `branch/ddl/protected-branch` without `own_company`, as on the web. After Save the batch clears, the account and branch stay, and View voucher opens the saved voucher. **Chart cards** (`ui/dashboard/DashboardCharts.kt`): Daily Sales, Daily Purchase and Monthly Purchase Sales, last on the normal and Trading dashboards, from `dashboard/branch/monthly-purchase-sales` (from/to/branch_id; the daily two follow the page range). Construction `charts`: the branch transaction chart, or the head-office payment chart on a head office (month=12). Canvas area charts; tap a point for its figures. Gated by Roles → Dashboard Cards on the server and through `allowsWeb`. Not ported: the construction Item Comparison chart (CompareSingleItem), which the app has as its own Comparison screen. Help: cash-received, cash-payment, dashboard. |

## Pending and partial (verified against React 475c6ce5)

| # | Web change | What is owed on Android | Status | Notes / next step |
|---|---|---|---|---|
| P1 | `ac5af26f` (Monthly Statement), `649f9f81` (P&L Date Wise), `74921537` (Business Summary), `6d3edbbb` (Product Profit Summary), `87782eb7` (Product Statement), `b3d99a2e` (Customer Sales Report), `eaac018d` (Tiles Purchase), plus `f0028a3b` / `c59b2cfb` (Invoice Wise Profit) | The rest of the **Financial Statement** report group | Done (2026-12-25; see rows 13, 68, 69) | **Done:** Cash Flow and General Ledger (rows 11–12); **Customer Sales** is native (`ui/reports/CustomerSalesScreen.kt`, `report/ReportConfig.kt:1199`, `reports/customer-sales`); **Product Statement** exists but under the wrong group/permission — Android route `reports/product-statement` → `ui/products/ProductStockStatementScreen.kt`, gated `product.tracking.report.view`, while React now serves `/product/product-statement` under Products on `product.statement.view`. **Done since this row was written:** Invoice Wise Profit (row 13 / P11) — `POST reports/invoice-wise-profit`, `invoice.wise.profit`. **Missing entirely** from `report/ReportConfig.kt` and `report/ReportEndpoints.kt`: Monthly Statement (`reports/monthly-statement`), P&L Date Wise (`reports/profit-loss-date-wise`), Business Summary + detail (`reports/business-summary`, `reports/business-summary-detail`), Product Profit Summary (`reports/product-profit-summary`), Tiles Purchase (`/reports/tiles-purchase`, `tiles.purchase.report`). The Financial Statements group in `navigation/MenuGroups.kt` also lacks these entries, and React's `financial_statement` permission list (Sidebar `menuPermissions.ts`) now has a separate key per statement. |
| P2 | `9f3c02bd`, `bf4a31d7`, `e88c85f0`, `41895d37`, `a40a8003`, `615f5b80`, `ae19ca1e`, `8a607df7`, `d323b45f`, `47d24903`, `c12fe267` (Production / Manufacturing) | A Production / Manufacturing module | Partial | **Done (row 15):** Production menu + branch-switch/permission gate, Production Register and Batch Costing, with repository/models/routes. **Remaining:** Production Entry, Recipe, Production Sales, Production Sales Return, Production Purchase, Scheme, Free Goods, Near Expiry. React now has **nine screens** — Production Entry, Production Sales, Production Purchase, Production Sales Return, Scheme, Recipe, Production Register, Free Goods, Near Expiry — plus Batch Costing (`/production/costing/:id`). Routes in `cashbookbd_react/src/components/services/appRoutes.tsx:103-114`; API endpoints in `apiRoutes.tsx:344-402` (`production/list`, `voucher-types`, `details`, `allocatable-expenses`, `available-stock`, `input-units`, `store|update|post|reverse|destroy`, `report/register`, `report/costing`, `report/free-goods`, `report/expiry`, `sales/*`, `sales-return/*`, `purchase/*`, `schemes*`, `recipes*`). Phases 1–4 are complete on the web (`docs/Manufacturing/v4-manufacturing-production-plan.md`): free rows at price 0, old voucher numbers (`3-/10-/4-/9-/13-`) with `main_trx_master.invoice_workflow = production`, optional expiry per output, package-unit conversion, and `denyUnlessVoucherEditable()` refusing edits from the old forms. Menu/help changes (`c12fe267`, "menu stays open") are **web-only**. Also needs `production.*` permissions **and** `manufactur_control`; Accountant is read-only (`production.view`, `production.report.view`). **2026-11-17 update:** every listed screen is now implemented on Android (rows 20–25): Entry, Sales, Purchase, Sales Return, Scheme, Recipe, Register, Costing, Free Goods, Near Expiry. What is deliberately not carried: the web's validation/error wording (the server's message is shown instead), batch-field validation for `production/voucher-types`, and the print papers. Still owed as layout work: a warehouse picker on Entry (godown travels as null), package-unit entry (`production/input-units`; quantities are typed in the stock unit), and lifting the shared Production voucher print. |
| P3 | `2acca618` Hotel Setup: Income Setup | Branch Hotel Setup step | Complete | **2026-11-17:** the Hotel Setup step now exists on Android (`BranchForm.kt`) with check-in/out times, hold/max hours, VAT mode, due mode, income mode and registration-card terms, plus the Booking SMS switch under Feature Controls (row 27 in the 2026-11-17 table). Forms Setup remains the one wizard step still not carried — see P16. |
| P4 | `5e2a1d28` Hotel booking: two-column screens, folding floors, Enter walks the form | Hotel → New Booking / booking screens | Complete (builds 2026-12-24); row 66 | A desktop-layout change. Android is one-column (`ui/hotel/HotelNewBookingScreen.kt`) and groups rooms by building/floor in a `LazyColumn` (`:451`) rather than folding them. The one-column layout is already the right phone form; check keyboard order (`imeAction`) and floor grouping against the React change before doing anything. Low priority, layout adaptation only. |
| P5 | `efeb7fb5` Hotel Layout: full-width buildings, seven rooms to a line | Hotel → Layout | Complete (builds 2026-12-24); row 66 | Web drawing change. `ui/hotel/HotelLayoutScreen.kt` draws its own mobile grid; decide whether the room-per-line count needs adapting to phone width rather than copying seven. |
| P6 | `fb6c2836` DdlMultiline relation label | Party dropdown labels | Web-only | Android's party/account dropdowns do not print a relation label at all. `label_5` exists in Android but is the product **unit** in the product dropdown (`data/repository/InvoiceRepository.kt:575,614`; `ui/invoice/TilesInvoiceScreen.kt:106,377`), not a party relation. Nothing to port unless the multiline party row is added later. |
| P7 | `66c1f7e4` / `3ec373d9` Real Estate customer-wise installment statement | Print sheet | Blocked | The print-designer / bespoke print engine is web-only in this app (documented policy). The screen-side data is already on Installment Create. |
| P8 | `823ca96d` No negative numbers: one rule for every numeric field (2026-10-30) | Every numeric entry field | Complete (builds 2026-12-24); row 66 | Audited this pass. React has one rule in `cashbookbd_react/src/components/utils/utils-functions/nonNegative.ts` (`isNegativeNumeric`, `NEGATIVE_VALUE_MESSAGE`, `findNegativePath`) and enforces it in `utils/fields/InputElement.tsx:117,210`, with an explicit `allowNegative` exception for party/money opening balances. Android's shared field `ui/components/AppTextField.kt` has **no negative guard**, and amount fields use `KeyboardType.Decimal` (which accepts `-`), e.g. `ui/invoice/InvoiceFormScreen.kt:174-459`. Add one shared guard to `AppTextField`/`FieldTextInput` (and a payload check before submit), with the opening-balance exception. Also audit `ui/imports/OpeningImportScreen.kt` and `ui/realestate` amount boxes. |
| P9 | `a62fc7df`, `164b152a`, `ceedbfef`, `6efdff2c`, `8430b545`, `2d0d2762`, `cb489067` (sidebar/account-menu furniture) | Drawer / account menu | Web-only | These restyle the web sidebar and account dropdown to match the mobile app's own icons and grouping; the Android drawer is the source those changes were copied from. No port. |
| P10 | `8b3a8934` Help topic browser, `44a3f869` hotel help | Help | Web-only | The help JSON browser is a web surface this app does not have. |
| P11 | `f0028a3b` + `c59b2cfb` Invoice Wise Profit | Reports → Financial Statements → Invoice Wise Profit | Complete | Implemented 2026-11-14 — see row 13. Registry entry, endpoint, menu group, route and screen all wired; `invoice.wise.profit` gates the menu and the deep link. Compile, unit tests and lint green; not device-verified. |
| P12 | `380ec256` Fixed Assets: the register posts its own journal | Assets → Register → add/edit asset | Complete 2026-12-18 (compiles, unit tests run; not tapped on a device). API contract confirmed in `cashbook_api` `AssetRegisterController` (`post_to_books`, `counter_coa4_id`, `in_books` on `asset/register/edit`). Form: **Post this to the books** switch (unposted, uncharged rows only), searchable counter account excluding level-1 ids 3/4/5 (`chart_of_accounts/ddl/l4-list?acType[]=`, new `LedgerApiService.searchLedgersExcluding`), the Dr/Cr preview, an "in the books" note on a posted row. Files: `ui/asset/AssetRegisterFormScreen.kt`, `data/repository/AssetRepository.kt`, `LedgerRepository.kt`, `LedgerApiService.kt`. Original gap text follows | React (`AssetRegisterForm.tsx`) adds a "Post this to the books" toggle (unposted rows only), a counter-account searchable dropdown whose `acType` excludes income/expense/manufacturing (`['3','4','5']`), a journal preview (`Dr <category> cost · Cr Accumulated Depreciation opening · Cr <counter> net`), and re-posts on edit until a year is charged ("old voucher withdrawn, new number issued"). Verified absent on Android: `data/repository/AssetRepository.kt:137-154` (`saveAsset`) sends only branch/category/code/name/serial/location/purchase_date/cost/opening_accum_dep/opening_as_on/notes — no `post_to_books`, no `counter_coa4_id`; `ui/asset/AssetRegisterFormScreen.kt:235-404` still states "Nothing is posted from this box". Needs API confirmation (`asset/register/store` fields) before wiring the form. |
| P13 | `380ec256` + `b5c70985` Fixed Assets: Setup (chart) tab and tab order | Assets → Setup / chart of accounts | Complete (found already built 2026-12-18: `ui/asset/AssetChartSetupScreen.kt`, route `asset/setup`; tab order not re-checked) | React `AssetChartSetupTab.tsx` reads `GET asset/setup` and posts `asset/setup/create`, listing the four group heads, the two shared heads and every category's gaps, and making only what is missing. Android has **no** `asset/setup` call, screen, route or menu entry (`asset/AssetMenu.kt:100-113` lists Categories, Items, Register, Under construction, Depreciation, Schedule, Handovers, Verification). Add a Setup screen plus `AssetMenu` item. React's tab order (b5c70985) is Items → Register → Handovers → Verification → Categories → Depreciation → Schedule → Under construction → Setup; Android's list order differs. The "kept-mounted / never blank tab" part is a web tab-mounting fix and does **not** apply to Android's one-screen-per-tab navigation. |
| P14 | `380ec256` Fixed Assets: category heads made on save | Assets → Categories → new/edit | Complete 2026-12-18 (heads hidden on a new category with the web's note, button reads Update on an edit; `AssetCategoryFormScreen.kt`; compiles, not tapped on a device) | React `AssetCategoryForm.tsx` hides the four head pickers on a **new** category (server creates them), labels the empty option "Made on save", and shows the button as "Update" on an edit. Android `ui/asset/AssetCategoryFormScreen.kt` always shows the four head boxes (`:315-340`) with the old "Not chosen yet" semantics and the button reads "Save" (`:365`). Change the form to hide heads when `form.id` is null, update the help text, and switch the label for an existing category. |
| P15 | `380ec256` Fixed Assets: Accounts Transaction moves from Hotel into Assets | Assets → Accounts Transaction (asset purchase) | Done (2026-12-25; see rows 13, 68, 69) | The screen exists but in the wrong place and on the wrong permission. Android: `ui/hotel/HotelAssetPurchaseScreen.kt`, menu key `hotelAssetPurchase` under Hotel Operations (`hotel/HotelMenu.kt:35,81`), `navigation/MenuGroups.kt:163`, gated on the hotel parent list (`hotel.building/floor/room.type/resource/booking.view`). React: the entry is under the **Assets** menu, labelled "Accounts Transaction", gated on its own key `hotel.accounts.transaction.create` (the id/permission keep the `hotel_` spelling on purpose). Move the menu entry and change the gate; the route and screen can stay. |
| P16 | `7a72b0f0` Order Management and Tiles & Sanitary invoices in one branch | Invoice → Sales / Purchase, and report Edit links | Complete (builds 2026-12-24); row 66 | Android can render both forms (`ui/invoice/TilesInvoiceScreen.kt`, `ui/invoice/InvoiceFormScreen.kt`) but chooses one **solely from the branch flag**: `ui/invoice/TilesCommon.kt` (`TilesBranch.isTiles`), `ui/invoice/InvoiceHomeScreen.kt:61,111-114`, `navigation/VoucherEdit.kt:103-128`, `ui/components/VoucherEditAction.kt:53`. React adds: a "Both — choose per invoice" option in Branch Setup → Forms Setup (`AddBranch.tsx:323-345`), a switch on the invoice screen (`InvoiceWorkflowSwitch.tsx` + `invoiceWorkflow.ts`), storage of the writing form in `main_trx_master.invoice_workflow` (`order` \| `tiles`, and now `production`), `?workflow=` handling with an `auto` pin for legacy invoices, and report Edit links that reopen the stored form. Android's branch form (`ui/branch/BranchForm.kt:180-237`) had **no Forms Setup step or invoice-variant selector at all**, and no code reads `invoice_workflow`. **2026-11-27:** the branch's Forms Setup step is now implemented (`BranchForm.kt`, step 5) with all eleven selectors. **Still owed:** the per-invoice workflow switch on the invoice screen and reading `invoice_workflow` from saved vouchers in `VoucherEdit`. |
| P17 | `21100e30` One permission per menu; `a4f04bbc` Admin Notifications; `c1d9c2ab` Inventory Systems / Business Types; `588f649c` own permissions for five screens | Menu, route and screen permission keys | Complete (builds 2026-12-24); row 66 | React now gives every menu entry its own key (Sidebar `menuPermissions.ts`, "one rule" comment). Android still reuses older/broader keys in several places. Confirmed mismatches: **Admin Notifications** — React `admin.notifications.view` vs Android `reseller.view`/`subscription.view`/`all.user.view` (`admin/AdminMenu.kt:63-66`). **Inventory Systems** — `inventory.systems.view` vs the same trio (`AdminMenu.kt:78-81`). **Business Types** — `business.create` vs the same trio (`AdminMenu.kt:74-77`). **Cash & Bank Book** — `bankbook.view` vs `cashbook.view` (`report/ReportConfig.kt:598-605`). **Daily Account Book** — `daily.accounts.book` vs `cashbook.view` (`report/ReportConfig.kt` `dailyAccountBook`). **Received/Payment Entry** — `received.entry.create` / `payment.entry.create` vs the hotel parent list (`hotel/HotelMenu.kt:82-83`). **Trading/Tiles combined invoice** — `trading.combined.create` / `tiles.combined.create` vs the old `purchase.create` + `sales.create` pair (`invoice/InvoiceMenu.kt`). **HRM** — React `hrm.attendance.view`, `hrm.leave.view`, `festival.bonus.generate`, `employee.loan.balance.view`, `festival.bonus.view`, etc. vs Android `attendance.view`, `leave.view`, `salary.generate` (`hrm/HrmMenu.kt`). **Real Estate** — React `real.estate.area.view` and `real.estate.installment.create` vs Android `real.estate.view` (`realestate/RealEstateMenu.kt`). **Hotel** — React `hotel.calendar.view`, `hotel.amenity.issue.view`, `hotel.booking.due.view` vs `hotel.booking.view`/`hotel.housekeeping.view` (`hotel/HotelMenu.kt`). **Products** — `product.statement.view` (see P1). **Product Tracking summary** — `product.tracking.summary.view`. **Delivery** — split delivery keys. Before changing any key, read `cashbook_api` `config/route_permissions.php`: the API repo was not available this pass, and the server may still create the old names. |
| P18 | `21100e30` Login History shows how a session ended | Admin → Login History | Complete (builds 2026-12-24); row 66 | Android renders Login History from the generic list (`applist/AppLists.kt:398-435`) with `result`, `reason`, `login_input`, `company`, `branch`, `in_time`, `out_time`, `duration_minutes`, `ip_address`, `computer_name`, plus the Result filter. It does **not** use `out_reason` (React shows "Last active · logged in again" / "Last active · device removed" under the out time) and prints duration as raw minutes where React writes "7h 25m". Add an `out_reason`-aware cell and word the duration. |
| P19 | `588f649c` Hotel Bookings: hall rooms and seats in the Holds column | Hotel → Bookings list | Done (2026-12-25; see rows 13, 68, 69) | The booking forms and repository already support seats and hall sittings (`ui/hotel/HotelNewBookingScreen.kt`, `HotelHallBookingScreen.kt`, `HotelRoomFormScreen.kt`, `data/repository/HotelRepository.kt`). The **list** does not show them: `ui/hotel/HotelBookingsScreen.kt:507-530` prints only "N rooms, G guests" in the PARTY column. React's Holds cell prints "N Hall Room" plus `hall_seats` Seats, and guests only under rooms. Add sittings/seats to the list row (and hide guests for a hall-only booking). |

## Deliberately not re-audited this pass

The previous parity document (`WEB_PARITY_2026_08_01.md`) records the app as
matched through react `1e7644af` / api `f4f87e2f`, and the Android history shows
parity passes on 2026-10-26 and 2026-10-30 (design-system refresh, ledger edit,
account deletion). The 2026-11-10 pass read the gap forward from the
**2026-11-05** icon commit (`587361b`) — the 2026-11-05 → 2026-11-10 web window
plus the immediately preceding report/production additions — and then ported
`08ca7cf4`'s two statements (rows 11–12).

This pass (2026-11-14) read `cashbookbd_react` `91062fef..47d24903` (28 commits)
against the Android tree at `f2eff00` and: re-checked rows 1–12, re-opened
P1–P10, and added P11–P19 for the new React work (Invoice Wise Profit; Fixed
Assets register journal, Setup tab and category/Accounts-Transaction movement;
invoice workflow "Both"; the one-key-per-menu permission pass; Login History
session-end; hall rooms/seats on Bookings). It then implemented **Invoice Wise
Profit** (row 13 / P11), the first **Production** slice — menu, Register and
Batch Costing (row 15) — and the Tiles memo/challan date-label fix (row 16) on
Android. It did **not** read `cashbook_api` (not present locally); the API
revision above is therefore still the 2026-11-10 one. Older 2026-10 items (delivery, product in/out, tiles, daily account book,
customer opening import, product catalogue download) were **not** re-opened;
treat `WEB_PARITY_2026_08_01.md` as their record until a dedicated audit says
otherwise.

This pass (2026-11-19) read `cashbookbd_react` `9698fc1b..475c6ce5` (20 commits)
against the working tree and ported every commit that carries behaviour a phone
can show: the Tiles **purchase** charges (rows 31), the **strict Product** box
and no Branch box on Product Stock / Stock Details / Closing Stock (row 32), the
Purchase Ledger's bill total (row 33), the Ledger Details footer's opening row
(row 34), **Approve Range** on Manual Attendance (row 35), the Customers page-
size selector (row 36), Search-on-Enter (row 37), and the two wording changes
(rows 38–39). The other nine commits are print-designer or web-layout only
(row 40). P1–P19 were **not** re-opened; only the rows this pass touched were
re-read. `cashbook_api` is still not present locally, so the API revision above
is still the 2026-11-10 one — in particular `reports/product-stock` and
`reports/closing-stock` now need to accept `product_id`, and
`trading/purchase/api-store` / `api-update` need to accept `carryingInwardAmt`,
`tdsAmount` and `serviceCharge`, before rows 31–32 can be device-verified.

One unresolved question for the API: `475c6ce5` adds `product_id` to both
`productStockData()` and `apiClosingStockItems()` in the web's `temp/` mirror of
the controller, i.e. it assumes a matching `cashbook_api` change. If the
deployed API does not yet read it, the Product box still narrows correctly on
device — the narrowing happens over the answer before grouping — but the request
would carry a parameter the server ignores.

One thing to re-check when the API repo is available: `TradeLedgerRepository`
now trusts `purchase_master.total` for a purchase bill (row 33). For a bill that
stores goods only, that field should be the detail sum; if some older payload
stores a stale or nought `total` while carrying goods, the fallback
(`masterTotal == 0`) keeps the old reading.

## How to resume

1. Read the Checkpoint table and the "Pending and partial" table above.
2. For anything newer than this pass, run
   `git -C F:\All_Database\cashbookbd_react log --oneline 475c6ce5..HEAD`
   (branch `Reseller-ui`) and the same in `cashbook_api` (branch `Reseller`)
   once that repo is available; add rows for whatever is new. **`cashbook_api`
   is now the bigger unknown**: rows 31–32 depend on its acceptance of the new
   fields noted above.
3. Pick the first item to implement. **P2 Production is implemented** — the
   next work there is layout/print (warehouse picker, package-unit entry) and
   the device pass. The next screen-level gaps are **P16 Forms Setup**, the
   remaining **P1** statements, and **P13 Fixed Assets Setup** (the smallest
   unrelated item; P12 needs the API contract confirmed).
4. Device pass for this session's rows: Tiles Purchase (three charge boxes),
   the three stock reports (no Branch box, Product narrows), Purchase Ledger
   (charged bill → nought balance), Ledger Details footer, Manual Attendance →
   Approve Range, Customers → Rows: All.
5. To finish the P11 device pass, add `dev.login.password` to
   `local.properties`, rebuild/reinstall and sign in.
6. Build and test the touched code:
   `.\gradlew.bat :app:compileDebugKotlin` then
   `.\gradlew.bat :app:testDebugUnitTest` (and `:app:lintDebug` for report or
   permission changes).
7. Only change a row to **Verified** after tapping through the built app.
8. Before stopping, update the Checkpoint's "Last verified on a device",
   "Work in progress" and "Next step", and move completed rows to the
   implemented table with the web revision that introduced them.
