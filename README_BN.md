# SpeakUS — কীভাবে অ্যাপ (APK) বানাবেন (GitHub দিয়ে, সম্পূর্ণ ফ্রি)

## ধাপ ১: GitHub-এ আপলোড
1. github.com-এ লগইন করে **New repository** চাপুন। নাম দিন `SpeakUS`, **Public** বা Private, তারপর Create।
2. **uploading an existing file** লিংকে চাপুন। এই জিপ ফাইল আনজিপ করে **ভেতরের সব ফাইল ও ফোল্ডার** (app, build.gradle.kts, settings.gradle.kts, gradle.properties, .github ইত্যাদি) টেনে এনে ছেড়ে দিন। Commit changes চাপুন।
3. **গুরুত্বপূর্ণ:** `.github` ফোল্ডার (লুকানো ফোল্ডার) আপলোড না হলে: Add file → Create new file → নামের ঘরে লিখুন `.github/workflows/build.yml` → জিপের ভেতরের `.github/workflows/build.yml` ফাইলের লেখা কপি করে বসান → Commit।

## ধাপ ২: APK তৈরি
1. রিপোজিটরির **Actions** ট্যাবে যান। "Build APK" নামে একটি কাজ নিজে থেকে চলতে থাকবে (৫-১০ মিনিট)। না চললে বাঁ পাশে Build APK → **Run workflow**।
2. সবুজ টিক চিহ্ন এলে ওই রান-এ ক্লিক করুন। নিচে **Artifacts** অংশে `SpeakUS-debug-apk` ডাউনলোড করুন, আনজিপ করলে `app-debug.apk` পাবেন।
3. লাল ক্রস এলে রান খুলে ব্যর্থ ধাপের লেখাটি কপি করে আমাকে পাঠান। আমি ঠিক করে দেব।

## ধাপ ৩: ফোনে ইনস্টল
`app-debug.apk` ফোনে পাঠান, খুলুন, অজানা উৎস (Install unknown apps) অনুমতি দিন, ইনস্টল করুন।

## ধাপ ৪: অফলাইনে কথা শোনার জন্য (একবার)
ফোনে Google অ্যাপের সেটিংস → Voice → **Offline speech recognition** → **English (US)** ডাউনলোড করুন (মেনুর নাম ফোনভেদে আলাদা হতে পারে)। এটা না থাকলে অ্যাপ ইন্টারনেট থাকলেই শুধু আপনার কথা বুঝবে।

## গোপনীয়তা ও ট্র্যাকিং
- অ্যাপ শুধু ফোনে গুনে রাখে কোন ধ্বনি/শব্দ কঠিন লাগছে। ভয়েস, বলা কথা, নাম, নম্বর, অবস্থান কিছুই রাখে না।
- কেন্দ্রে পাঠানো **বন্ধ**, এবং Settings-এ ইউজার নিজে সম্মতি না দিলে চালু হবে না। আপলোডের ঠিকানা (`Tracker.kt`-এর `Uploader.ENDPOINT`) এখন ফাঁকা।
- ডেভেলপার দেখার উপায়: Settings-এর নিচে "SpeakUS v0.1" লেখায় ৭ বার চাপুন।
- Google Play-তে দিতে চাইলে Data safety ফর্মে এটা ঘোষণা করতে হবে এবং একটি Privacy Policy পেজ লাগবে।

## বিজ্ঞাপন (পরে)
`Ads.kt`-এ `AdConfig.ENABLED = false`। ইউজার বাড়লে AdMob যোগ করে এটা চালু করা যাবে। Home স্ক্রিনের নিচে জায়গা রাখা আছে।
