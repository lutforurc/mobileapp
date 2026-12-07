# ডিজাইন প্ল্যান

২০২৬-১২-০৩ তারিখে অ্যাপের নতুন চেহারার জন্য চারটি দিক (A/B/C/D) আঁকা হয়েছিল। মালিক **C** বেছে নিয়েছেন এবং সেটিই এখন অ্যাপে আছে। **A** রাখা হয়েছে ভবিষ্যতে কাজে লাগানোর জন্য।

| দিক | অবস্থা | প্ল্যান | মকআপ (ব্রাউজারে খুলুন) |
|---|---|---|---|
| A — পরিমার্জিত গ্রেডিয়েন্ট শেল | বাস্তবায়িত নয়, সংরক্ষিত | [design-a.md](design-a.md) | [design-a/index.html](design-a/index.html) |
| C — এক হাতে | **চালু** (কমিট `0e405f1` + পরের সংশোধন) | [design-c.md](design-c.md) | [design-c/index.html](design-c/index.html) |

মকআপ দুটি একটি করে HTML ফাইল: ছয়টি ফোন স্ক্রিন (লগইন ইংরেজি ও বাংলা, ড্যাশবোর্ড, ইনভয়েস মেনু, বিক্রয় এন্ট্রি, ক্যাশ বুক) আর নিচে টোকেনের টেবিল। ফন্ট Google Fonts থেকে আসে, তাই ইন্টারনেট ছাড়া খুললে সিস্টেম ফন্টে দেখাবে। মকআপের নাম ও অঙ্কগুলো বানানো নমুনা, আসল তথ্য নয়।

## দুই দিকের পার্থক্য এক নজরে

| বিষয় | A | C |
|---|---|---|
| উপরের অংশ | টিল→নীল গ্রেডিয়েন্ট (#178090 → #1D5379), স্ক্রিনে একবার | নিরেট নীল #1D5379, গ্রেডিয়েন্ট নেই |
| ফিল্ড | ১dp বর্ডার + হালকা fill, ৫২dp, কোণা ১৪ | বর্ডার ছাড়া fill, লেবেল ভেতরে |
| কোণার নিয়ম | ৮ / ১৪ (ট্যাপ করা যায়) / ২০ (ধারক) / ২৮ (শিট) | ১২ / ১৬ / ২৮ — পরে মালিক কন্ট্রোলে ০ করেছেন |
| সেকশন মেনু | ২ কলামের রঙিন টাইল, ৭২dp | পুরো-চওড়া সারি |
| নেভিগেশন | ড্রয়ার, নিচের বার নেই | নিচের বার: Home · Invoice · New entry · Reports · More |
| কার্ড | সাদা, ১dp রেখা, ছায়া নেই | কার্ডের গ্রিড নেই; রঙের ব্লক দিয়ে স্তর |
| ফন্ট (মকআপে) | Figtree + Anek Bangla | Anek Latin + Anek Bangla |

দুই দিকেই একই: শিটের উপরের কোণা ২৮dp, action রঙ #178090, নিষ্ক্রিয় বোতাম হালকা টিল (ধূসর নয়), টাকার অঙ্ক ডান-ঘেঁষা ও বাংলাদেশি কমায়, রিপোর্টে শূন্য = "-", ফর্মের নিচে আটকানো মোট + Save বার।

## নিয়ম (যে দিকই হোক)

- রঙ শুধু `ui/theme/Color.kt`-এর `BrandPalette` থেকে; স্ক্রিনে সরাসরি রঙ লেখা যাবে না।
- কোণা `ui/theme/Shape.kt`, ফাঁক `ui/theme/Spacing.kt`, ফিল্ডের মাপ `ui/components/FieldFrame.kt` থেকে।
- একই UI বারবার এলে একটিই শেয়ার্ড কম্পোনেন্ট (`ui/components`)।
- বাংলা প্রথম শ্রেণির: `.uppercase()` নয়, লেখা ১২sp-এর নিচে নয়।

## এই ফোল্ডারে আর যা রাখা আছে

২০২৬-১২-০৩-এর কাজের সব নকশা ও ফাইল, পরে কাজে লাগানোর জন্য। সেদিনের পুরো খতিয়ান [design-c.md](design-c.md)-এ।

| ফাইল | কী |
|---|---|
| [design-b/index.html](design-b/index.html), [design-d/index.html](design-d/index.html) | বাতিল হওয়া দুই দিক B ও D-র মকআপ (প্ল্যান ফাইল লেখা হয়নি) |
| [design-login/index.html](design-login/index.html) | লগইন পেজের মকআপ |
| [logo/proposals/index.html](logo/proposals/index.html) | লোগোর তিনটি প্রস্তাব; মালিক ১ নম্বর "হিসাবের ঘর" বেছেছেন |
| [logo/cell-options/index.html](logo/cell-options/index.html) | লোগোর ঘরের ভেতরে নকশার বিকল্প — **সিদ্ধান্ত বাকি** |
| [logo/logo.svg](logo/logo.svg), [logo/logo-white.svg](logo/logo-white.svg) | চূড়ান্ত লোগো (রঙিন ও সাদা) |
| [logo/store-icon-512-navy.png](logo/store-icon-512-navy.png), [logo/store-icon-512-white.png](logo/store-icon-512-white.png) | Play Store-এর ৫১২px আইকন |
| [logo/make_logo.py](logo/make_logo.py) | অ্যাপের সব লোগো ও আইকন ফাইল নতুন করে বানায় |
| [logo/make_splash.py](logo/make_splash.py) | অ্যাপ খোলার চলন্ত স্প্ল্যাশ বানায় |
| [loader/splash-frames.png](loader/splash-frames.png) | স্প্ল্যাশের গতি, এমুলেটরের রেকর্ডিং থেকে ফ্রেম ধরে |
| [loader/report-loader-frames.png](loader/report-loader-frames.png) | রিপোর্টে Apply-এর পরের লোডিং, ফ্রেম ধরে |

অ্যাপের স্ক্রিনশটগুলো এখানে রাখা হয়নি, কারণ সেগুলোতে আসল ব্যবসার তথ্য আছে আর এই ফোল্ডার গিটে যায়।

আগের ইতিহাস ও সিদ্ধান্তগুলো: [../app-redesign-v2-plan.md](../app-redesign-v2-plan.md)।
