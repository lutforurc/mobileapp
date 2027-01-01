package com.example.cashbookbd.core

/**
 * Bangla for the drawer's section names and the sub-menu labels inside each
 * section-home screen.
 *
 * Those labels are declared in code (`DrawerEntry("dashboard", "Dashboard", …)`,
 * `InvoiceItem("sales", "Sales", …)`, `MenuGroups` headings) so there are no
 * string resources behind them; on a Bangla screen they stayed English beside an
 * otherwise Bangla header. This maps the fixed names at draw time only — ids,
 * routes, permissions and the user's saved order are untouched. A label not in
 * the map is drawn exactly as declared.
 */
object NavigationLabels {

    private val BANGLA = mapOf(
        // Drawer destinations.
        "Dashboard" to "ড্যাশবোর্ড",
        "Delivery System" to "ডেলিভারি সিস্টেম",
        "LPG Dashboard" to "এলপিজি ড্যাশবোর্ড",
        "Import Dashboard" to "ইমপোর্ট ড্যাশবোর্ড",
        "Reseller Dashboard" to "রিসেলার ড্যাশবোর্ড",
        "Business Insights" to "ব্যবসার চিত্র",
        "Transaction" to "লেনদেন",
        "Invoice" to "ইনভয়েস",
        "Branch Transfer" to "শাখা ট্রান্সফার",
        "Reports" to "রিপোর্ট",
        "IMEI History" to "IMEI ইতিহাস",
        "Home" to "হোম",
        "More" to "আরও",
        "New entry" to "নতুন এন্ট্রি",
        "Closing balance" to "সমাপনী ব্যালেন্স",
        "Closing cash" to "সমাপনী নগদ",
        // Date dialog preset (the shared table only has "This Month").
        "This month" to "এই মাস",
        "Financial Report" to "আর্থিক রিপোর্ট",
        "Product Tracking" to "পণ্য ট্র্যাকিং",
        "Company Scheme" to "কোম্পানি স্কিম",
        "Requisition" to "রিকুইজিশন",
        "Production" to "উৎপাদন",
        // Import menu + Help (web locales/bn menuLabel).
        "Import" to "আমদানি",
        "Import Files" to "আমদানি ফাইল",
        "HS Codes" to "HS কোড",
        "Import Settings" to "ইমপোর্ট সেটিংস",
        "Import Register" to "আমদানি রেজিস্টার",
        "Landed Cost Sheet" to "ল্যান্ডেড কস্ট শিট",
        "Supplier Due" to "সাপ্লায়ারের বাকি",
        "LC Status" to "LC অবস্থা",
        "File Stages" to "ফাইলের ধাপ",
        "Estimate vs Actual" to "আনুমানিক বনাম প্রকৃত",
        "Product Import History" to "পণ্যের আমদানি ইতিহাস",
        "Supplier Lead Time" to "সাপ্লায়ারের সময়",
        "Help" to "সহায়তা",
        "Real Estate" to "রিয়েল এস্টেট",
        "Hotel" to "হোটেল",
        "Assets" to "সম্পদ",
        "Products" to "পণ্য",
        "Labour Items" to "শ্রম আইটেম",
        "Admin" to "অ্যাডমিন",
        "VR Settings" to "ভাউচার সেটিংস",
        "HRM" to "এইচআরএম",
        "Customers" to "গ্রাহক",
        "Analytics" to "বিশ্লেষণ",
        "Old Software" to "পুরনো সফটওয়্যার",
        "Subscription" to "সাবস্ক্রিপশন",

        // Invoice section headings and entries.
        "Sales" to "বিক্রয়",
        "Purchase" to "ক্রয়",
        "Other" to "অন্যান্য",
        "Sales Import" to "বিক্রয় আমদানি",
        "Purchase Import" to "ক্রয় আমদানি",
        "Sales Return" to "বিক্রয় ফেরত",
        "Purchase Return" to "ক্রয় ফেরত",
        "Delivery" to "ডেলিভারি",
        "Combined Invoice" to "সমন্বিত ইনভয়েস",
        "Labour Invoice" to "শ্রম বিল",
        "Sales Invoice" to "বিক্রয় ইনভয়েস",
        "Purchase Invoice" to "ক্রয় ইনভয়েস",
        "Coming soon" to "শীঘ্রই আসছে",
        "You don't have access to any invoices." to "কোনো ইনভয়েসে আপনার অনুমতি নেই।",

        // Section headings on the other section-home screens (MenuGroups).
        "Cash & Bank" to "নগদ ও ব্যাংক",
        "Ledger & Due" to "খতিয়ান ও বাকি",
        "Purchase & Sales" to "ক্রয় ও বিক্রয়",
        "Stock" to "স্টক",
        "Installment & Somity" to "কিস্তি ও সমিতি",
        "Audit" to "অডিট",
        // Financial Statement headings (web FIN_*_TABS entries) and the web's tab
        // wording for its rows (tabLabel, not the report pages' reportLabel).
        "Profit Analysis" to "লাভ বিশ্লেষণ",
        "Periodic Statements" to "সময়ভিত্তিক বিবরণী",
        "Trial Balance" to "রেওয়ামিল",
        "Final Accounts" to "চূড়ান্ত হিসাব",
        "Trial Balance Group" to "রেওয়ামিল গ্রুপ",
        "Trial Balance Details" to "রেওয়ামিল বিস্তারিত",
        // Reports and VR Settings → Audit rows renamed to the web's tab labels.
        "Cash Book" to "নগদ বই",
        "Datewise Cash Total" to "তারিখ অনুযায়ী নগদ মোট",
        "Ledger Details" to "খতিয়ান বিস্তারিত",
        "Referer" to "রেফারার",
        "Date-wise In/Out" to "তারিখ অনুযায়ী আগমন/বহির্গমন",
        "Cat-wise In/Out" to "ক্যাটাগরি অনুযায়ী আগমন/বহির্গমন",
        "Mismatch" to "অমিল",
        "Audit Trail" to "অডিট ট্রেইল",
        "Cash" to "নগদ",
        "Bank" to "ব্যাংক",
        "Journal & Others" to "জার্নাল ও অন্যান্য",
        "Period End" to "সময়কাল শেষ",
        "Transfer" to "ট্রান্সফার",
        "Transfer Reports" to "ট্রান্সফার রিপোর্ট",
        "Product Out" to "পণ্য বের",
        "Product In" to "পণ্য প্রবেশ",
        "Material" to "উপকরণ",
        "Classification" to "শ্রেণিবিন্যাস",
        "Stock Alerts" to "স্টক সতর্কতা",
        "Daily Control" to "দৈনিক নিয়ন্ত্রণ",
        "Orders" to "অর্ডার",
        "Uploads" to "আপলোড",
        "Company & Branch" to "কোম্পানি ও শাখা",
        "Users" to "ব্যবহারকারী",
        "Roles & Permissions" to "ভূমিকা ও অনুমতি",
        "Company Settings" to "কোম্পানি সেটিংস",
        "Branch Settings" to "শাখা সেটিংস",
        "Settings" to "সেটিংস",
        "Platform" to "প্ল্যাটফর্ম",
        "SMS" to "এসএমএস",
        "Employees" to "কর্মচারী",
        "Attendance" to "হাজিরা",
        "Salary & Bonus" to "বেতন ও বোনাস",
        "Loan" to "ঋণ",
        "Attendance Reports" to "হাজিরা রিপোর্ট",
        // HRM tab-group entries and tabs (web locales/bn).
        "Structure" to "কাঠামো",
        "Attendance Settings" to "হাজিরা সেটিংস",
        "Salary & Bonus Generate" to "বেতন ও বোনাস তৈরি",
        "Salary Reports" to "বেতন রিপোর্ট",
        "Monthly Wage Sheet" to "মাসিক বেতন শীট",
        "Attendance Register" to "হাজিরা খাতা",
        "Attendance Entry" to "হাজিরা এন্ট্রি",
        "Daily" to "দৈনিক",
        "Monthly" to "মাসিক",
        "Overtime" to "ওভারটাইম",
        "Employee" to "কর্মচারী",
        "Branch" to "শাখা",
        "Alerts" to "সতর্কতা",
        "Audit History" to "অডিট ইতিহাস",
        "Setup" to "সেটআপ",
        "Project Entry" to "প্রকল্প এন্ট্রি",
        "Floors" to "তলা",
        "Units" to "ইউনিট",
        "Cash Expense" to "নগদ খরচ",
        "Bank Expense" to "ব্যাংক খরচ",
        "Buyer Dues" to "ক্রেতার বাকি",
        "Unit Handover" to "ইউনিট হস্তান্তর",
        "Project Cost" to "প্রকল্প ব্যয়",
        "Categories & Register" to "ক্যাটাগরি ও রেজিস্টার",
        "Project Reports" to "প্রকল্প রিপোর্ট",
        "Bookings" to "বুকিং",
        "Incoming" to "আগত",
        "Outgoing" to "বহির্গামী",
        "Operations" to "পরিচালনা",
        "Reports & Setup" to "রিপোর্ট ও সেটআপ",
        "Parties" to "পক্ষ",
        "Chart of Accounts" to "হিসাব তালিকা",
        "Corrections" to "সংশোধন",

        // Design C: hero figures, the ledger footer and the two-column book.
        "Closing bank" to "সমাপনী ব্যাংক",
        "Balance Receivable" to "প্রাপ্য ব্যালেন্স",
        "Balance Payable" to "প্রদেয় ব্যালেন্স",
        "Range Total" to "সময়কালের মোট",
        "All Banks" to "সব ব্যাংক",
        "Dr Cash" to "ডেবিট নগদ",
        "Dr Bank" to "ডেবিট ব্যাংক",
        "Cr Cash" to "ক্রেডিট নগদ",
        "Cr Bank" to "ক্রেডিট ব্যাংক",
        "Nothing moved in this range." to "এই সময়কালে কোনো লেনদেন হয়নি।",
        "Choose a branch and ledger, pick a date range, then tap Apply." to
            "শাখা ও খতিয়ান নির্বাচন করুন, তারিখের পরিসীমা দিন, তারপর প্রয়োগ চাপুন।",

        // Pickers: the empty rows under a search box.
        "No ledger found" to "কোনো খতিয়ান পাওয়া যায়নি",
        "No match found" to "কোনো মিল পাওয়া যায়নি",
        "No product found" to "কোনো পণ্য পাওয়া যায়নি",
        "No order found" to "কোনো অর্ডার পাওয়া যায়নি",
        "No labour item found" to "কোনো শ্রম আইটেম পাওয়া যায়নি",
        "No employee found" to "কোনো কর্মচারী পাওয়া যায়নি",
        "No accounts head found" to "কোনো হিসাব খাত পাওয়া যায়নি",

        // The form's bottom bar: its figure label and Save button.
        "Purchase Tk." to "ক্রয় টাকা",
        "Sales Tk." to "বিক্রয় টাকা",
        "Save Combined Invoice" to "সমন্বিত ইনভয়েস সেভ করুন",
        "Update Combined Invoice" to "সমন্বিত ইনভয়েস আপডেট করুন",
        // The shared table misspells this one word; the bar shows it large.
        "Supplier" to "সরবরাহকারী",
        "Select Supplier" to "সরবরাহকারী নির্বাচন করুন",

        // Sign-in and dialogs.
        "Not now" to "এখন নয়",
        "Change server" to "সার্ভার পরিবর্তন",
        "Forgot Password" to "পাসওয়ার্ড ভুলে গেছেন",
        "Send OTP" to "ওটিপি পাঠান",
        "Full Screen" to "ফুল স্ক্রিন",
        "The server took too long to answer, so it is not known whether this was saved. Check the list before trying again." to
            "সার্ভার উত্তর দিতে অনেক সময় নিয়েছে, তাই এটি সেভ হয়েছে কিনা জানা যায়নি। আবার সেভ করার আগে লিস্টে দেখে নিন।",
        "Copied as a new Draft version: check the code and name, then Save." to
            "নতুন Draft ভার্সন হিসেবে কপি হয়েছে: কোড ও নাম মিলিয়ে নিয়ে Save চাপুন।",

        // HRM: fixed labels the HRM screens declare outside a composable
        // (option lists, column headers, tiles, form validation). Wording
        // follows the web's hrm* namespaces. Text with values is in strings.xml (hrm_*).
        "Monthly Employee" to "মাসিক কর্মচারী",
        "Daily Labour" to "দৈনিক শ্রমিক",
        "Shift Based Employee" to "শিফটভিত্তিক কর্মচারী",
        "Not Payable" to "প্রদেয় নয়",
        "Salary Payable" to "বেতন প্রদেয়?",
        "Personal Information" to "ব্যক্তিগত তথ্য",
        "Employment & Attendance" to "চাকরি ও হাজিরা",
        "Salary & Payroll" to "বেতন ও পে-রোল",
        "Project / Branch" to "প্রকল্প / শাখা",
        "Employment Type" to "চাকরির ধরন",
        "Std. Work Minutes" to "নির্ধারিত কাজের মিনিট",
        "Salary Sl No" to "বেতন শিটে ক্রমিক নম্বর",
        "Please enter name" to "নাম লিখুন",
        "Please enter father name" to "পিতার নাম লিখুন",
        "Please enter mobile number" to "মোবাইল নম্বর লিখুন",
        "Please enter date of birth" to "জন্মতারিখ দিন",
        "Please enter date of joining" to "যোগদানের তারিখ দিন",
        "Please select gender" to "লিঙ্গ নির্বাচন করুন",
        "Please select branch" to "শাখা নির্বাচন করুন",
        "Please select designation" to "পদবি নির্বাচন করুন",
        "Save Personal Information first." to "আগে ব্যক্তিগত তথ্য সেভ করুন।",
        "Saved. Next step." to "সেভ হয়েছে। পরের ধাপ।",
        "Save & Next" to "সেভ ও পরের ধাপ",
        "Update & Next" to "আপডেট ও পরের ধাপ",
        "Sunday" to "রবিবার",
        "Monday" to "সোমবার",
        "Tuesday" to "মঙ্গলবার",
        "Wednesday" to "বুধবার",
        "Thursday" to "বৃহস্পতিবার",
        "Friday" to "শুক্রবার",
        "Saturday" to "শনিবার",
        "Government" to "সরকারি",
        "Festival" to "উৎসব",
        "Completed" to "সম্পন্ন",
        "Post Sequence" to "পদের ক্রম",
        "Shift Roster" to "শিফট রোস্টার",
        "Department Name" to "ডিপার্টমেন্টের নাম",
        "Department Name (Bangla)" to "ডিপার্টমেন্টের নাম (বাংলা)",
        "Description (Bangla)" to "বিবরণ (বাংলা)",
        "Grade Name" to "গ্রেডের নাম",
        "Grade Name (Bangla)" to "গ্রেডের নাম (বাংলা)",
        "Salary Structure" to "বেতন কাঠামো",
        "Salary Component" to "পে-হেড",
        "Earning" to "আয়",
        "Allowance" to "ভাতা",
        "Benefit" to "সুবিধা",
        "Statutory" to "বিধিবদ্ধ",
        "Fixed amount" to "নির্দিষ্ট পরিমাণ",
        "Percent of Basic / Gross" to "মূল / মোট বেতনের শতাংশ",
        "Per day (present days × rate)" to "দৈনিক (উপস্থিত দিন × হার)",
        "Default Amount / Per-day Rate" to "ডিফল্ট পরিমাণ / দৈনিক হার",
        "No rounding" to "রাউন্ড হবে না",
        "Nearest 1" to "নিকটতম ১",
        "Nearest 10" to "নিকটতম ১০",
        "Up to 10" to "ঊর্ধ্বে ১০",
        "Monthly + Overtime" to "মাসিক + ওভারটাইম",
        "Device" to "মেশিন",
        "Serial Number (on the device)" to "সিরিয়াল নম্বর (মেশিনে লেখা)",
        "Biometric / Face" to "বায়োমেট্রিক / ফেস",
        "Web" to "ওয়েব",
        "GPS" to "জিপিএস",
        "Daily Attendance Report" to "দৈনিক হাজিরা রিপোর্ট",
        "Absent Report" to "অনুপস্থিতি রিপোর্ট",
        "Late Report" to "দেরিতে আসার রিপোর্ট",
        "Early Out Report" to "আগে বের হওয়ার রিপোর্ট",
        "All Status" to "সব অবস্থা",
        "All Approval" to "সব অনুমোদন",
        "Present" to "উপস্থিত",
        "Absent" to "অনুপস্থিত",
        "Half Day" to "অর্ধদিবস",
        "Leave" to "ছুটি",
        "Late" to "দেরি",
        "Early Out" to "আগে চলে যাওয়া",
        "Failed to fetch attendance report" to "হাজিরা রিপোর্ট আনা যায়নি",
        "Active Employee" to "সক্রিয় কর্মচারী",
        "Absent/Missing" to "অনুপস্থিত/হাজিরা নেই",
        "Late Deduction Days" to "দেরির জন্য কর্তন দিন",
        "Early Out Deduction Days" to "আগে চলে যাওয়ার জন্য কর্তন দিন",
        // Report column headers are drawn in capitals.
        "IN" to "প্রবেশ",
        "MINUTES" to "মিনিট",
        "WORKING" to "কর্মদিবস",
        "PRESENT" to "উপস্থিত",
        "PAID LEAVE" to "সবেতন ছুটি",
        "UNPAID LEAVE" to "বিনা বেতনে ছুটি",
        "ABSENT" to "অনুপস্থিত",
        "LATE" to "দেরি",
        "EARLY OUT" to "আগে চলে যাওয়া",
        "HALF DAY" to "অর্ধদিবস",
        "DEVICE" to "ডিভাইস",
        "PUNCHES" to "পাঞ্চ",
        "FIRST PUNCH" to "প্রথম পাঞ্চ",
        "LAST PUNCH" to "শেষ পাঞ্চ",
        "Durga-puja Bonus" to "দুর্গাপূজা বোনাস",
        "Eid-ul-Fitr Bonus" to "ঈদুল ফিতর বোনাস",
        "Eid-ul-Adha Bonus" to "ঈদুল আজহা বোনাস",
        "Pohela Boishakh Bonus" to "পহেলা বৈশাখ বোনাস",
        "Special Festival Bonus" to "বিশেষ উৎসব বোনাস",
        "Generate bonus?" to "বোনাস তৈরি করবেন?",
        "No eligible employees for this bonus." to "এই বোনাসের জন্য কোনো যোগ্য কর্মচারী নেই।",
        "Total Bonus" to "মোট বোনাস",
        "Choose your filters, then tap Load." to "ফিল্টার নির্বাচন করুন, তারপর লোড চাপুন।",
        "Default weekly holiday" to "সাধারণ সাপ্তাহিক ছুটি",
        "Total Days" to "মোট দিন",
        "Unknown form." to "অজানা ফর্ম।",
        "This screen is not available yet." to "এই স্ক্রিনটি এখনও চালু হয়নি।",
        "Working shifts and timings" to "কাজের শিফট ও সময়",
        "Rules per employment type" to "চাকরির ধরন অনুযায়ী নিয়ম",
        "Per-day shift assignments" to "দিনভিত্তিক শিফট বণ্টন",
        "Weekly off-day policies" to "সাপ্তাহিক ছুটির নিয়ম",
        "Holiday calendar entries" to "ছুটির ক্যালেন্ডারের তারিখ",
        "Leave categories and quotas" to "ছুটির ধরন ও কোটা",
        "You don't have access to any HRM screens." to "আপনার কোনো এইচআরএম স্ক্রিনে প্রবেশাধিকার নেই।",
        "No leave applications in this period." to "এই সময়ে কোনো ছুটির আবেদন নেই।",
        "The last day cannot be before the first." to "শেষ দিন প্রথম দিনের আগে হতে পারে না।",
        "Select the first and the last day of the range." to "পরিসরের প্রথম ও শেষ দিন নির্বাচন করুন।",
        "No pending attendance found in this range." to "এই পরিসরে কোনো অপেক্ষমাণ হাজিরা পাওয়া যায়নি।",
        "Attendance already exists" to "হাজিরা আগেই আছে",
        "Yes, replace" to "হ্যাঁ, বদলে দিন",
        "Save Single" to "একক সেভ",
        "Saving bulk attendance…" to "বাল্ক হাজিরা সেভ হচ্ছে…",
        "No attendance entries in this range." to "এই পরিসরে কোনো হাজিরা নেই।",
        "Filter & Approval" to "ফিল্টার ও অনুমোদন",
        "Load entries and approve in bulk" to "হাজিরা লোড করুন এবং একসাথে অনুমোদন করুন",
        "Monthly Attendance" to "মাসিক হাজিরা",
        "Month Matrix" to "মাসিক ছক",
        "No attendance summary for this month." to "এই মাসের কোনো হাজিরা সারসংক্ষেপ নেই।",
        "No attendance entries for this month." to "এই মাসের কোনো হাজিরা নেই।",
        "Paid Lv" to "সবেতন ছুটি",
        "Unpaid Lv" to "বিনা বেতনে ছুটি",
        "✓ Present   ! Late   ✕ Absent   L Leave   ○ Holiday   ½ Half Day" to
            "✓ উপস্থিত   ! দেরি   ✕ অনুপস্থিত   L ছুটি   ○ ছুটির দিন   ½ অর্ধদিবস",
        "Overtime Report" to "ওভারটাইম রিপোর্ট",
        "This only takes the employee off this sheet. Nothing is deleted until the sheet is generated." to
            "এটি শুধু কর্মচারীকে এই শিট থেকে সরায়। শিট তৈরি না করা পর্যন্ত কিছুই মোছা হয় না।",
        "Generate salary?" to "বেতন তৈরি করবেন?",
        "Sheet Type" to "শিটের ধরন",
        "No eligible employees for this month." to "এই মাসে কোনো যোগ্য কর্মচারী নেই।",
        "OT Amt" to "ওটি টাকা",
        "Att. Ded." to "হাজিরা কর্তন",
        "Pay salary?" to "বেতন পরিশোধ করবেন?",
        "No salary sheets for this year." to "এই বছরের কোনো বেতন শিট নেই।",
        "No salary lines in this sheet." to "এই শিটে কোনো বেতনের লাইন নেই।",
        "← Back" to "← ফিরে যান",
        "Select ▾" to "নির্বাচন ▾",
        "Update (web only)" to "আপডেট (শুধু ওয়েবে)",
        "Excel (web only)" to "এক্সেল (শুধু ওয়েবে)",
        "Please enter the structure name." to "কাঠামোর নাম লিখুন।",
        "Please enter a code." to "একটি কোড লিখুন।",
        "The code may hold lowercase letters, digits and underscores only." to
            "কোডে শুধু ছোট হাতের ইংরেজি অক্ষর, অঙ্ক ও আন্ডারস্কোর চলবে।",
        "Add at least one pay head to the structure." to "কাঠামোতে অন্তত একটি পে-হেড যোগ করুন।",
        "Salary structure saved successfully" to "বেতন কাঠামো সেভ হয়েছে",
        "Default" to "ডিফল্ট",
        "On this structure" to "এই কাঠামোতে",
        "Pick pay heads from below. A structure needs at least one." to
            "নিচ থেকে পে-হেড নির্বাচন করুন। একটি কাঠামোতে অন্তত একটি লাগবে।",
        "Amount is what a new employee on this structure starts with. Changing a structure does not change anybody's existing salary." to
            "এই কাঠামোর নতুন কর্মচারী এই টাকা দিয়ে শুরু করেন। কাঠামো বদলালে কারও বর্তমান বেতন বদলায় না।",
        "Available pay heads" to "যোগ করা যায় এমন পে-হেড",
        "Every active pay head is already on this structure." to "প্রতিটি সক্রিয় পে-হেড ইতিমধ্যে এই কাঠামোতে আছে।",
        "These codes are on a terminal but not on any employee. The punches are kept until they are claimed — mapping a code rebuilds every day it ever sent." to
            "এই কোডগুলো ডিভাইসে আছে কিন্তু কোনো কর্মচারীর সাথে যুক্ত নয়। কেউ দাবি না করা পর্যন্ত পাঞ্চগুলো রাখা থাকে — কোড মিলালে সেটির পাঠানো সব দিন আবার তৈরি হয়।",
        "Unmatched Codes" to "অমিল কোড",
        "Punches Waiting" to "অপেক্ষমাণ পাঞ্চ",
        "Every code on every terminal belongs to an employee" to "সব ডিভাইসের সব কোড কোনো না কোনো কর্মচারীর সাথে যুক্ত",
        "Match To Employee" to "কর্মচারীর সাথে মিলান",
    )

    private fun lookup(text: String): String? = BANGLA[text] ?: UiDictionary.of(text)

    /** "Loading..." vs "Loading…" — both spellings appear in the source. */
    private fun variant(text: String): String? = when {
        text.contains("...") -> lookup(text.replace("...", "…"))
        text.contains("…") -> lookup(text.replace("…", "..."))
        else -> null
    }

    // Compiled once: [of] runs for every text drawn on a Bangla screen.
    private val SELECT = Regex("^Select\\s+(.+)$")
    private val PICK = Regex("^Pick\\s+(.+)$")
    private val ENTER = Regex("^Enter\\s+(.+)$")
    private val ADD = Regex("^Add\\s+(.+)$")
    private val EDIT = Regex("^Edit\\s+(.+)$")
    // Lazy: a greedy (.+) kept the space before "(optional)" and never matched.
    private val OPTIONAL = Regex("^(.+?)\\s*\\(optional\\)$", RegexOption.IGNORE_CASE)
    private val REQUIRED = Regex("^(.+?)\\s*\\*$")
    private val TYPE_AT_LEAST = Regex("^Type at least (\\d+) characters$")

    /** "Closing bank: 1,200" — a known label, then whatever the screen appended. */
    private val LABEL_VALUE = Regex("^([^:\\n]{2,40}): (.+)$", RegexOption.DOT_MATCHES_ALL)

    private const val CACHE_SIZE = 512

    /**
     * Answers already worked out, misses included (a name or an amount is
     * redrawn on every recomposition and would walk every rule again). Only
     * ever holds Bangla answers; guarded by its own lock.
     */
    private val cache = object : LinkedHashMap<String, String>(CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?) = size > CACHE_SIZE
    }

    fun of(text: String): String {
        if (!LocalDigits.isBangla) return text
        // The local map exists for headings the shared table words differently
        // ("Sales" the menu group vs. the dictionary's own entry); the shipped
        // dictionary covers everything else the web already knows.
        BANGLA[text]?.let { return it }
        synchronized(cache) { cache[text] }?.let { return it }
        val result = translate(text)
        // Nothing is kept until the dictionary is in: an answer worked out
        // without it would stay English for good.
        if (UiDictionary.isLoaded) synchronized(cache) { cache[text] = result }
        return result
    }

    private fun translate(text: String): String {
        UiDictionary.of(text)?.let { return it }

        // The same word-order rules the web translator uses: one glossary noun
        // covers the endless "Select X" / "Enter X" / "Add X" forms.
        SELECT.find(text)?.let { m ->
            lookup(m.groupValues[1])?.let { return "$it নির্বাচন করুন" }
        }
        PICK.find(text)?.let { m ->
            lookup(m.groupValues[1])?.let { return "$it নির্বাচন করুন" }
        }
        ENTER.find(text)?.let { m ->
            lookup(m.groupValues[1])?.let { return "$it লিখুন" }
        }
        ADD.find(text)?.let { m ->
            lookup(m.groupValues[1])?.let { return "$it যোগ করুন" }
        }
        EDIT.find(text)?.let { m ->
            lookup(m.groupValues[1])?.let { return "$it সম্পাদনা" }
        }
        // Cheap test first: the pattern itself backtracks over a long text.
        if (text.endsWith(")")) {
            OPTIONAL.find(text)?.let { m ->
                lookup(m.groupValues[1])?.let { return "$it (ঐচ্ছিক)" }
            }
        }
        // "Structure Name *": a required field's label.
        if (text.endsWith("*")) {
            REQUIRED.find(text)?.let { m ->
                lookup(m.groupValues[1])?.let { return "$it *" }
            }
        }
        TYPE_AT_LEAST.find(text)?.let { m ->
            return "কমপক্ষে ${m.groupValues[1]} অক্ষর লিখুন"
        }

        variant(text)?.let { return it }

        if (text.contains(": ")) {
            LABEL_VALUE.find(text)?.let { m ->
                lookup(m.groupValues[1])?.let { return "$it: ${m.groupValues[2]}" }
            }
        }
        return text
    }
}
