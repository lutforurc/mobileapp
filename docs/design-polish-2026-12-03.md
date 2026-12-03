# ডিজাইন পলিশ — ২০২৬-১২-০৩

শাখা `runtime-server-url`, ভিত্তি commit `f6727ea`। পুরো অ্যাপ চারটি অংশে ভাগ করে পড়া হয়েছে (ফরম ২ ভাগ, অন-স্ক্রিন রিপোর্ট, shell ও শেয়ার্ড কম্পোনেন্ট)। কাগজের (print/PDF) রিপোর্ট এই কাজের বাইরে।

এই ফাইলের দুটি অংশ: যা করা হয়েছে, আর যা বাকি। বাকি অংশ ক্রম অনুযায়ী সাজানো — উপরেরটি আগে।

## ১. যা করা হয়েছে (সবই শেয়ার্ড স্তরে, commit হয়নি)

| # | পরিবর্তন | ফাইল | প্রভাব |
|---|---|---|---|
| 1 | Status bar-এর আইকন অ্যাপের থিম অনুসরণ করে | `MainActivity.kt` | ডার্ক-মোড ফোনে লাইট থিমে ঘড়ি/ব্যাটারি অদৃশ্য ছিল |
| 2 | টাইপ স্কেল: অক্ষরের ফাঁক কমানো, শিরোনাম semi-bold, top bar শিরোনাম 20sp | `ui/theme/Type.kt` | সব স্ক্রিন |
| 3 | অ্যাপের নিজস্ব `Card` — সাদা fill, সূক্ষ্ম border; ৯৩টি ফাইলের import এদিকে ঘোরানো | `ui/components/AppCard.kt`, `ui/theme/AppColors.kt` (`cardBorder`) | সব কার্ড; আগে ধূসর স্ল্যাব ছিল |
| 4 | কোণের ব্যাসার্ধ 2dp → 8dp | `ui/theme/Shape.kt` | ফিল্ড, বোতাম, কার্ড, ডায়ালগ, মেনু |
| 5 | caption ছাড়া `AppTextField` নিজের নাম border-এ দেখায় (search বক্স বাদ) | `ui/components/AppTextField.kt` | ~২৫০ ফিল্ড; নাম আর হারায় না, পাশাপাশি ফিল্ড এক লাইনে |
| 6 | ফিল্ডে focus হলে border primary রঙ নেয়; লম্বা লেবেল ellipsis | `ui/components/FieldFrame.kt` | সব ইনপুট |
| 7 | Disabled বোতামের border হালকা; `LinkButton` action রঙে | `ui/components/AppButtons.kt` | সব বোতাম |
| 8 | রিপোর্ট টেবিল: header `labelMedium`, জোড়-বিজোড় সারিতে হালকা stripe, footer `secondaryContainer` ব্যান্ডে, খালি বার্তা `bodyMedium` | `ui/reports/ReportTable.kt` | `ReportTable` ব্যবহার করা সব রিপোর্ট |
| 9 | রিপোর্ট ফিল্টারের পাশের ফাঁক 28dp → `ScreenGutter` | `GenericReportScreen`, `CashBookScreen`, `BankBookScreen`, `LedgerScreen` | ফরম আর রিপোর্ট এক সীমারেখায় |
| 10 | Modern মেনুর টাইলের রঙ অবস্থান অনুযায়ী (পাশাপাশি এক রঙ আর হয় না); grid-এর gutter `ScreenGutter` | `MenuGridTile.kt`, `SectionMenuList.kt` | সব section মেনু |
| 11 | Divider ফিল্ড-border ধূসরের বদলে `appColors.divider` | ৩৮টি ফাইল | কার্ডের ভেতরের ভারী রেখা |
| 12 | `SummaryTile` সাদা fill + border (আগে পটভূমির সাথে মিশে যেত) | `ui/components/SummaryTile.kt` | রিপোর্টের উপরের অঙ্কের টাইল |
| 13 | জোর করে বড় হাতের লেবেল বাদ | `KpiTile.kt`, `SectionMenuList.kt`, `strings.xml` (ড্যাশবোর্ডের ৪টি) | বাংলায় case নেই, তাই অর্থহীন ছিল |
| 14 | `colorScheme.error` থিমের নিজস্ব লাল | `ui/theme/Theme.kt` | ডার্ক থিমে দুই রকম লাল ছিল |
| 15 | ড্রয়ারের sheet-এর নিজস্ব inset বন্ধ | `navigation/AuthenticatedShell.kt` | দ্বিগুণ inset-এর ঝুঁকি দূর; ইমুলেটরে দৃশ্যমান পার্থক্য নেই |

| 16 | লগইন স্ক্রিন নতুন করে: উপরে ব্র্যান্ড gradient (Blue Deep → Teal, বাঁকা নিচের কিনারা, হালকা বৃত্ত), সাদা ব্যাজে লোগো, gradient-এর উপর ভাসমান কার্ডে "Welcome back" + ফিল্ড, Remember me ও Forgot password এক সারিতে, Log in 50dp (ফিল্ডের সমান), কার্ড fade+slide-এ ওঠে, এই স্ক্রিনে status bar আইকন সাদা | `ui/login/LoginScreen.kt`, `strings.xml` (`login_welcome_*`) | লগইন; ডার্ক থিমে দেখা হয়নি |
| 17 | পাসওয়ার্ডের eye আইকন 12dp ডানে — বাঁয়ের তালার সাথে দুপাশ সমান | `ui/components/PasswordToggle.kt` | অ্যাপের সব পাসওয়ার্ড ফিল্ড |

### যাচাই

- `gradlew installDebug` সফল; `com.cashbookbd.app` Pixel_Stable ইমুলেটরে চালু।
- চোখে দেখা হয়েছে (লাইট থিম, ইংরেজি): ড্যাশবোর্ড, ড্রয়ার, Invoice / Reports / Transaction মেনু, Sales ফরম, Cash Book রিপোর্ট।
- **দেখা হয়নি:** ডার্ক থিম, বাংলা ভাষা, টেবিলের stripe ও footer ব্যান্ড (পরীক্ষার তারিখে ডেটা ছিল না), ডায়ালগ, বাকি স্ক্রিনগুলো।

### একটি সিদ্ধান্ত মালিকের

কোণ 2dp → 8dp আমার প্রস্তাব। আগের 2dp ইচ্ছাকৃত হয়ে থাকলে `Shape.kt`-এর `AppCornerRadius` এক লাইনে ফেরানো যায়।

## ২. যা বাকি — স্ক্রিন ধরে ধরে

এগুলো এক জায়গায় ঠিক হয় না; প্রতিটি স্ক্রিনে হাত দিতে হবে। পথ সব `app/src/main/java/com/example/cashbookbd/ui/` থেকে।

### ধাপ ১ — তারিখ ফিল্ড
তারিখ কোথাও বোতাম ("Invoice Date: 03/12/2026"), কোথাও disabled টেক্সট ফিল্ড। সব `AppDateField` হবে।
`invoice/InvoiceFormScreen.kt:162,334,360` · `invoice/LabourInvoiceScreen.kt:117` · `orders/AddOrderScreen.kt:211,217` · `requisition/RequisitionFormScreen.kt:106,112` · `inventory/InventoryMovementScreen.kt:126` · `customer/AddCustomerScreen.kt:165` · `customer/EditCustomerScreen.kt:576` · `customer/CustomerPartyPanels.kt:137` · `hrm/EmployeeFormScreen.kt:641-673` · `accounts/ChequeRegisterScreen.kt:776-797` · `admin/AdminNotificationsScreen.kt:459-484`

তারিখ picker নিজেই প্ল্যাটফর্মের (`android.app.DatePickerDialog`, ~৫০ জায়গা) — সবসময় লাইট, অ্যাপের রঙ নেয় না। `AppDateField.kt:74`-এ থিম overlay দিলে শেয়ার্ডগুলো ঠিক হয়; বাকি কপিগুলো `showDatePicker` দিয়ে যেতে হবে।

### ধাপ ২ — লোডিং / খালি / ত্রুটি অবস্থা
`LoadingState` / `EmptyState` / `ErrorState` থাকা সত্ত্বেও ~৯০টি স্ক্রিন নিজে আঁকে; spinner-এর রঙ, padding (12–48dp) আর Retry বোতামের ধরন স্ক্রিনভেদে আলাদা, ত্রুটির লেখা সাধারণ কালিতে। রিপোর্টে ১২টি ফাইলে private `CenterBox`। সব শেয়ার্ড তিনটিতে যাবে।

### ধাপ ৩ — ডায়ালগ
`AppAlertDialog` প্রায় অব্যবহৃত; raw `AlertDialog` ~১২০ জায়গায়। ফল: দুই বোতাম একই রকম link, মুছে ফেলার বোতাম লাল নয়, শিরোনামের ওজন নেই, "Cancel/OK/Save" ইংরেজিতে আটকে (~১৩৭টি)। `AppAlertDialog`-এ content-slot overload যোগ করে সবগুলো সেখানে নিতে হবে। শিরোনাম `headlineSmall` থেকে `titleMedium` হওয়া উচিত।

### ধাপ ৪ — সংরক্ষণের বার্তা ও ফিল্ডের ত্রুটি
সফল/ব্যর্থ বার্তা সাদা লেখা হিসেবে আঁকা (~৩০ জায়গা) → `FormMessage`। ফিল্ডের নিচের ত্রুটি ও hint → `FieldHint`।

### ধাপ ৫ — spacing টোকেন
ফিল্ডের ফাঁক 8/10/12/14dp মিশ্র, কিছু স্ক্রিনের পাশের ফাঁক 20 বা 24dp (HRM-এর ৬টি, `account/AccountParityScreens`, `subscription/SubscriptionBlockedScreen`)। সব `Spacing.md` ও `ScreenGutter`। রিপোর্টের জন্য একটি শেয়ার্ড `ReportFilterColumn` দরকার — এখন প্রতিটি রিপোর্ট নিজের ফিল্টার কলাম লেখে।

### ধাপ ৬ — হাতে-বানানো টেবিল (রিপোর্ট)
এগুলো `ReportTable` ব্যবহার করে না, তাই বাকিদের থেকে আলাদা দেখায়:
`producttracking/ProductTrackingReports.kt` · `reports/CashBankBookScreen.kt` · `reports/VoucherRegisterScreen.kt` · `reports/SalesReferrerScreen.kt` · `production/ProductionReports.kt`

### ধাপ ৭ — শূন্য = "-"
`stockslip/StockSlipReports.kt` · `reports/CustomerSalesScreen.kt` · `reports/GeneralLedgerScreen.kt:274-276` · `hotel/HotelOpsShared.kt:330` · `reports/DailyAccountBookScreen.kt:238` · `reports/SalesReferrerScreen.kt:412-413`। সাথে "—" (em dash) ব্যবহার হয়েছে `VoucherRegisterScreen` ও `HotelReportsScreen`-এ; সব "-" হবে।

### ধাপ ৮ — নকল কম্পোনেন্ট এক করা
- স্ট্যাটাস pill-এর ৭+ কপি → `StatusChip`
- section শিরোনামের ১০+ রূপ → একটি `SectionHeading`
- "pending lines" কার্ডের ৭ কপি (invoice, transaction, orders, inventory) → একটি শেয়ার্ড কম্পোনেন্ট
- Switch সারির ৪ রূপ → `SettingsRow`
- pagination-এর ২ রূপ, `BranchDropdown`-এর ৯ কপি, অঙ্কের টাইলের ৪ রূপ

### ধাপ ৯ — আলাদা করে নজর দেওয়ার স্ক্রিন
- `purchaseadvance/PurchaseAdvanceScreen.kt` — সিস্টেম থেকে সবচেয়ে দূরে (literal shape ৪টি, alpha wash, হাতে-আঁকা কার্ড)
- `invoice/TilesInvoiceScreen.kt:935-1013` — নিজস্ব inline-label ফিল্ড
- `update/AppUpdateGate.kt` — 24dp ব্যাসার্ধ, 8dp elevation, literal ওজন
- `register/RegisterScreen.kt:346-352` — OTP সারি 360dp ফোনে 4dp উপচে পড়ে (কোড থেকে হিসাব, ডিভাইসে যাচাই হয়নি)
- `transaction/InstallmentsScreen.kt:396` — লেখায় ভাঙা অক্ষর `â€”` (হওয়া উচিত `—`)
- ড্যাশবোর্ড: শিরোনাম "Dashboard" দু'বার, location আইকন বোতামের মতো দেখায় কিন্তু চাপা যায় না, কার্ডের শিরোনামের মাপ তিন রকম

### মালিকের সিদ্ধান্ত লাগবে
- বোতামের উচ্চতা 32dp, ফিল্ড 36dp — Login-এ মূল বোতাম ইনপুটের চেয়ে খাটো। দুটো এক করা হবে কি?
- ড্রয়ারের উপরে লোগো + ব্যবহারকারীর নাম সহ ছোট header ফিরবে কি? (আগে ইচ্ছা করে বাদ দেওয়া হয়েছিল)
- ড্রয়ারের নির্বাচিত আইটেম এখন গাঢ় নীল ব্লক; হালকা tint করা যায়।
